#!/usr/bin/env python3
"""Run packaged GUI editors on a private Xvfb display with disjoint CPU affinity."""

import argparse
from contextlib import contextmanager
from datetime import datetime, timezone
from hashlib import file_digest
import itertools
import json
import os
from pathlib import Path
import random
import shlex
import shutil
import signal
import stat
import subprocess
import tempfile
from threading import Event, Thread
import time
from uuid import uuid4
from zipfile import ZipFile

from proc import CLOCK_TICKS, Tree
from report import COMMON, SCENARIOS, THEMES, summarize
from x11 import X11, until

ROOT = Path(__file__).resolve().parents[2]
DOCS = ["amber.txt", "birch.txt", "cedar.txt", "delta.txt", "ember.txt"]
LARGE = "large.txt"
LSP = "settings.json"
SCREEN = "1440x900x24"
SETTLE_SECONDS = 8
IDLE_SECONDS = 4
ACTIVE_SECONDS = 4
SAMPLE_SECONDS = 0.25
ACTION_SECONDS = 0.2
MAX_OTHER_CPU_PCT = 20.0


def output(*command, **kwargs):
    return subprocess.check_output(command, text=True, stderr=subprocess.STDOUT, **kwargs).strip()


def cpus(spec):
    numbers = set()
    for part in spec.split(","):
        endpoints = list(map(int, part.split("-")))
        numbers.update(range(endpoints[0], endpoints[-1] + 1))
    return numbers


def affinity(numbers):
    return ",".join(map(str, sorted(numbers)))


@contextmanager
def private_display(binary):
    read, write = os.pipe()
    try:
        log = tempfile.TemporaryFile()
        server = subprocess.Popen([binary, "-displayfd", str(write), "-screen", "0", SCREEN,
                                   "-nolisten", "tcp", "-noreset"], pass_fds=(write,), stderr=log)
    finally:
        os.close(write)
    try:
        with os.fdopen(read) as stream:
            display = ":" + stream.readline().strip()
        if display == ":":
            log.seek(0, os.SEEK_END)
            log.seek(max(0, log.tell() - 2000))
            raise RuntimeError(log.read().decode(errors="replace"))
        x = X11(display)
        try:
            yield display, x
        finally:
            x.close()
    finally:
        server.terminate()
        server.wait(timeout=10)
        log.close()


def fixture(folder):
    folder.mkdir()
    for name in DOCS:
        (folder / name).write_text("".join(f"Line {i:05d}  The editor benchmark fixture.\n" for i in range(1000)))
    (folder / LARGE).write_text("".join(f"Line {i:05d}  The editor benchmark fixture.\n" for i in range(50_000)))
    (folder / LSP).write_text(json.dumps({f"setting{i:03d}": i for i in range(200)}, indent=2) + "\n")
    for idx in range(12):
        child = folder / f"folder{idx:02}"
        child.mkdir()
        for number in range(20):
            (child / f"note{number:02}.txt").write_text("Workspace fixture\n")


def write_json(path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2) + "\n")


def prepare(editor, scenario, theme, home, workspace, args, launcher):
    home.mkdir()
    env = {key: os.environ[key] for key in ("LANG", "LC_ALL", "TZ") if key in os.environ}
    env.update(HOME=str(home), XDG_CONFIG_HOME=str(home / "config"), XDG_CACHE_HOME=str(home / "cache"),
               XDG_DATA_HOME=str(home / "data"), PATH="/usr/bin:/bin", SHELL="/bin/bash",
               DISPLAY=args.display, XDG_SESSION_TYPE="x11", SKIKO_RENDER_API="SOFTWARE",
               LIBGL_ALWAYS_SOFTWARE="1", NO_AT_BRIDGE="1")
    for key in ("XDG_CONFIG_HOME", "XDG_CACHE_HOME", "XDG_DATA_HOME"):
        Path(env[key]).mkdir()
    names = {"documents": DOCS, "split": DOCS[:1], "large": [LARGE], "lsp": [LSP]}.get(scenario, [])
    paths = [] if scenario == "empty" else [str(workspace)]
    if editor == "nishi":
        (home / ".nishi").mkdir()
        (home / ".nishi/theme").write_text(theme + "\n")
        env["JAVA_HOME"] = str(args.java.parent.parent)
        env["JAVA_OPTS"] = shlex.join([
            f"-Duser.home={home}", "-Dsun.java2d.opengl=false", "-Dsun.java2d.xrender=false",
        ])
        if scenario == "lsp":
            path = home / "bin"
            path.mkdir()
            wrapper = path / "vscode-json-language-server"
            wrapper.write_text("#!/bin/sh\nexec " + shlex.join([str(args.lsp_wrapper)]) + ' "$@"\n')
            wrapper.chmod(0o755)
            env["PATH"] = f"{path}:{env['PATH']}"
        return [str(launcher), *paths], env, names
    if editor == "code":
        data = home / "profile"
        write_json(data / "User/settings.json", {
            "workbench.colorTheme": "Default Dark Modern" if theme == "night" else "Default Light Modern",
            "workbench.startupEditor": "none", "window.restoreWindows": "none",
            "window.titleBarStyle": "custom", "window.title": "${activeEditorShort}${separator}Visual Studio Code",
            "security.workspace.trust.enabled": False, "telemetry.telemetryLevel": "off",
            "update.mode": "none", "git.enabled": False, "extensions.autoCheckUpdates": False,
            "files.hotExit": "off", "editor.minimap.enabled": False, "workbench.tips.enabled": False, "chat.disableAIFeatures": True,
            "workbench.secondarySideBar.defaultVisibility": "hidden",
            "workbench.editor.enablePreview": False, "workbench.list.openMode": "singleClick",
        })
        write_json(data / "User/keybindings.json", [
            {"key": "f7", "command": "notifications.clearAll"},
        ])
        return [str(args.code), "--disable-gpu", "--disable-extensions", "--skip-welcome", "--skip-release-notes",
                "--user-data-dir", str(data), "--extensions-dir", str(home / "extensions"),
                *args.code_flag, *paths], env, names


def ui_setup(x, window, editor, scenario, names, tree):
    x.resize(window)
    x.focus(window)
    time.sleep(0.65)
    if scenario != "empty":
        until(lambda: "cedar" in x.ocr(48, 60, 230, 670), f"{editor} workspace explorer", poll=0.3)
        first_row, row_height = (488, 32) if editor == "nishi" else (370, 22)
        for name in reversed(names):
            row = (DOCS + [LARGE, LSP]).index(name)
            # The fixed viewport shows the 12 collapsed folders followed by the fixture files.
            x.click(140, first_row + row_height * row)
            until(lambda: name in x.windows().get(window, ""), f"{editor} tab {name}", timeout=8)
    if names:
        x.click(540, 165)
        x.press("Control_L", "Home")
    if editor == "code":
        x.press("F7")
    if scenario == "split":
        if editor == "nishi":
            x.click(1257, 65)
        else:
            x.press("Control_L", "backslash")
        def second_pane_has_text():
            text = x.ocr(820, 90, 440, 260)
            return "editor benchmark" in " ".join(text.split())

        until(second_pane_has_text, f"{editor} right split contents", poll=0.3)
        x.click(930, 165)
        x.press("Control_L", "Home")
    if scenario == "terminal":
        x.click(28, 217)
        until(lambda: any(info["group"] == "external" for info in tree.members().values()),
              "terminal Bash")
        x.type_plain("echo benchmarkready")
        x.press("Return")
        until(lambda: "benchmarkready" in x.ocr(0, 450, 900, 325), "terminal command output", poll=0.3)
    if scenario == "lsp":
        x.press("Control_L", "Shift_L", "k")
        until(lambda: "lsp connected" in x.ocr(850, 755, 430, 45), "LSP connected", poll=0.3)
        if not any(info["group"] == "external" for info in tree.members().values()):
            raise RuntimeError("Rename the language server process to match --lsp-process")


def active_action(x, window, scenario, index):
    if scenario in ("empty", "workspace"):
        x.resize(window, 1240 if index % 2 == 0 else 1280, 780 if index % 2 == 0 else 800)
    elif scenario == "terminal":
        x.type_plain("echo nishi benchmark")
        x.press("Return")
    elif scenario == "lsp":
        x.press("End")
        x.press("space" if index % 2 == 0 else "BackSpace")
    else:
        x.press(("Page_Down", "x", "BackSpace", "Page_Up")[index % 4])


@contextmanager
def setup_samples(tree, samples):
    stopped = Event()
    errors = []

    def collect():
        try:
            while not stopped.is_set():
                samples.append(tree.sample("setup"))
                stopped.wait(SAMPLE_SECONDS)
        except Exception as error:
            errors.append(error)

    worker = Thread(target=collect)
    worker.start()
    try:
        yield
    finally:
        stopped.set()
        worker.join()
        if errors:
            raise errors[0]


def trial(editor, scenario, theme, run, workspace, args, launcher, x, base):
    home = base / "profile"
    command, env, names = prepare(editor, scenario, theme, home, workspace, args, launcher)
    optional_name = {"terminal": "bash", "lsp": args.lsp_process}.get(scenario)
    samples = []
    marker = env["NISHI_BENCHMARK_TRIAL"] = uuid4().hex
    with (base / "application.log").open("wb") as log:
        started = time.monotonic()
        process = subprocess.Popen(["taskset", "-c", affinity(args.app_cpus), *command], env=env,
                                   cwd=base, stdout=log, stderr=log, start_new_session=True)
        tree = Tree(process.pid, args.app_cpus, marker, optional_name)
        try:
            samples.append(tree.sample("startup"))
            deadline = started + 35
            identifier = {"nishi": "nishi", "code": "visual studio code"}[editor]
            next_sample = started + SAMPLE_SECONDS
            while True:
                window = next((wid for wid, title in x.windows().items()
                               if identifier in title.casefold() and x.rect(wid)[2] > 400), None)
                if window:
                    break
                now = time.monotonic()
                if now > deadline or process.poll() not in (None, 0):
                    raise RuntimeError(f"{editor} failed to map its workbench (status {process.poll()}, windows {x.windows()})")
                if now >= next_sample:
                    samples.append(tree.sample("startup"))
                    next_sample += SAMPLE_SECONDS
                time.sleep(0.01)
            startup = time.monotonic() - started
            with setup_samples(tree, samples):
                ui_setup(x, window, editor, scenario, names, tree)
                time.sleep(0.6)
                if run == 1 or args.smoke:
                    (base / "workbench.ppm").write_bytes(x.screenshot())

            def phase(name, duration):
                start = time.monotonic()
                next_sample = next_action = start
                action = 0
                while True:
                    now = time.monotonic()
                    if now >= next_sample or now >= start + duration:
                        samples.append(tree.sample(name))
                        next_sample += SAMPLE_SECONDS
                    if now >= start + duration:
                        return action
                    if name == "active" and now >= next_action:
                        active_action(x, window, scenario, action)
                        action += 1
                        next_action += ACTION_SECONDS
                    time.sleep(max(0, min(next_sample, next_action if name == "active" else float("inf"))
                                   - time.monotonic()))
            phase("settle", 0 if args.smoke else SETTLE_SECONDS)
            phase("idle", 0 if args.smoke else IDLE_SECONDS)
            actions = 0 if args.smoke else phase("active", ACTIVE_SECONDS)
            if not args.smoke and actions != round(ACTIVE_SECONDS / ACTION_SECONDS):
                raise RuntimeError(f"Unexpected input count {actions}")
            first_time = samples[0]["time"]
            for sample in samples:
                sample["time"] = round(sample["time"] - first_time, 6)
            return {"editor": editor, "scenario": scenario, "theme": theme, "run": run,
                    "startup_s": startup, "actions": actions, "samples": samples}
        except BaseException:
            (base / "failure.ppm").write_bytes(x.screenshot())
            raise
        finally:
            for pid in reversed(list(tree.members())):
                if pid != process.pid:
                    try:
                        os.kill(pid, signal.SIGKILL)
                    except ProcessLookupError:
                        pass
            if process.poll() is None:
                process.kill()
            process.wait(timeout=10)


def code_version(binary):
    product = json.loads((binary.parent / "resources/app/product.json").read_text())
    return {key: product[key] for key in ("version", "commit")}


def metadata(args):
    dirty = output("git", "status", "--porcelain", "--untracked-files=no", "--",
                   "desktop", "editor-core", "workspace-io", "*.gradle.kts", "gradle", cwd=ROOT)
    if dirty:
        raise RuntimeError("Build from an unchanged Nishi source tree to record an attributable commit")
    with args.zip.open("rb") as archive:
        digest = file_digest(archive, "sha256").hexdigest()
    return {"schema": 1, "timestamp_utc": datetime.now(timezone.utc).isoformat(),
            "commit": output("git", "rev-parse", "HEAD", cwd=ROOT), "distribution_sha256": digest,
            "hardware": "\n".join(line for line in output("lscpu").splitlines() if "scaling MHz" not in line), "memory": Path("/proc/meminfo").read_text().splitlines()[0],
            "os": Path("/etc/os-release").read_text(), "kernel": output("uname", "-srvm"),
            "java": output(str(args.java), "-version"), "screen": SCREEN,
            "storage": output("lsblk", "-d", "-o", "NAME,MODEL,SIZE,ROTA"),
            "cpu_governors": {str(cpu): governor.read_text().strip()
                              for cpu in args.app_cpus
                              if (governor := Path(f"/sys/devices/system/cpu/cpu{cpu}/cpufreq/scaling_governor")).exists()},
            "editors": {"code": code_version(args.code)} if "code" in args.editors else {},
            "rendering": {"nishi": "Skiko SOFTWARE, Java2D X11 (XRender and OpenGL disabled)",
                          "code": "Electron --disable-gpu"},
            "app_cpus": sorted(args.app_cpus), "driver_cpus": sorted(args.driver_cpus),
            "clock_ticks_per_second": CLOCK_TICKS, "settle_s": SETTLE_SECONDS, "idle_s": IDLE_SECONDS,
            "active_s": ACTIVE_SECONDS, "sample_s": SAMPLE_SECONDS, "action_s": ACTION_SECONDS,
            "code_flags": args.code_flag, "lsp_version": args.lsp_version, "runs_requested": args.runs,
            "order_seed": 4096, "max_other_cpu_pct": MAX_OTHER_CPU_PCT, "startup": "process-cold, persistent OS page cache, mapped main window"}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--zip", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--app-cpus", type=cpus, required=True)
    parser.add_argument("--driver-cpus", type=cpus, required=True)
    parser.add_argument("--xvfb", default="Xvfb")
    parser.add_argument("--java", type=Path, default=Path(shutil.which("java") or "/usr/bin/java"))
    parser.add_argument("--code", type=Path, help="Path to the VS Code GUI binary, rather than bin/code")
    parser.add_argument("--code-flag", action="append", default=[])
    parser.add_argument("--lsp-wrapper", type=Path, help="Executable JSON LSP server accepting --stdio")
    parser.add_argument("--lsp-process", default="code", help="Linux comm of the LSP child")
    parser.add_argument("--lsp-version")
    parser.add_argument("--editors", nargs="+", choices=("nishi", "code"), default=["nishi"])
    parser.add_argument("--scenarios", nargs="+", choices=SCENARIOS, default=SCENARIOS)
    parser.add_argument("--themes", nargs="+", choices=THEMES, default=THEMES)
    parser.add_argument("--runs", type=int, default=5)
    parser.add_argument("--resume", action="store_true", help="Continue an interrupted output directory")
    parser.add_argument("--max-trials", type=int, help="Stop cleanly after accepting this many new trials")
    parser.add_argument("--smoke", action="store_true", help="Allow fewer than five trials for UI verification")
    args = parser.parse_args()
    if args.max_trials is not None and args.max_trials < 1:
        parser.error("--max-trials must be positive")
    if args.runs < (1 if args.smoke else 5):
        parser.error("At least five runs are required outside --smoke")
    if args.app_cpus & args.driver_cpus or not (args.app_cpus | args.driver_cpus) <= os.sched_getaffinity(0):
        parser.error("Provide disjoint CPU sets from the current affinity mask")
    if ("code" in args.editors and not args.code
            or "nishi" in args.editors and "lsp" in args.scenarios and
            not (args.lsp_wrapper and args.lsp_version)):
        parser.error("Selected editors and LSP workloads require their executable paths and LSP version")
    for key in ("java", "code", "zip", "lsp_wrapper", "output"):
        if path := getattr(args, key):
            setattr(args, key, path.resolve())
    os.sched_setaffinity(0, args.driver_cpus)
    args.output.mkdir(parents=True, exist_ok=args.resume)
    info = metadata(args)
    info["smoke"] = args.smoke
    matrix = [(editor, scenario, theme) for editor, scenario, theme in
              itertools.product(args.editors, args.scenarios, args.themes)
              if editor == "nishi" or scenario in COMMON]
    info["matrix"] = [list(row) for row in matrix]
    raw_path = args.output / "runs.jsonl"
    accepted = set()
    if args.resume:
        original = json.loads((args.output / "environment.json").read_text())
        info["timestamp_utc"] = original["timestamp_utc"]
        if original != info:
            raise RuntimeError("Resume requires the same build, settings and machine")
        if raw_path.exists():
            with raw_path.open("rb+") as previous:
                while line := previous.readline():
                    if not line.endswith(b"\n"):
                        previous.truncate(previous.tell() - len(line))
                        break
                    record = json.loads(line)
                    accepted.add(tuple(record[key] for key in ("editor", "scenario", "theme", "run")))
    else:
        write_json(args.output / "environment.json", info)
    shuffle = random.Random(4096)
    with tempfile.TemporaryDirectory(prefix="nishi-benchmark-") as temporary:
        base = Path(temporary)
        with ZipFile(args.zip) as archive:
            launcher = base / next(name for name in archive.namelist() if name.endswith("/bin/desktop"))
            archive.extractall(base)
        launcher.chmod(launcher.stat().st_mode | stat.S_IXUSR)
        workspace = base / "benchmark-workspace"
        fixture(workspace)
        with private_display(args.xvfb) as (args.display, x), raw_path.open("a") as raw:
            failures = []
            completed = 0
            for run in range(1, args.runs + 1):
                shuffle.shuffle(matrix)
                for editor, scenario, theme in matrix:
                    if (editor, scenario, theme, run) in accepted:
                        continue
                    slug = f"{editor}-{scenario}-{theme}-{run:02}"
                    print(slug, flush=True)
                    work = base / slug
                    for attempt in range(1, 6):
                        work.mkdir()
                        try:
                            result = trial(editor, scenario, theme, run, workspace, args, launcher, x, work)
                        except Exception as error:
                            shutil.copytree(work, args.output / slug, dirs_exist_ok=True,
                                            ignore=shutil.ignore_patterns("profile"))
                            if not args.smoke:
                                raise
                            print(f"  {error}", flush=True)
                            failures.append(slug)
                            result = None
                            break
                        if args.smoke:
                            break
                        competition = summarize(result, CLOCK_TICKS)["other_cpu_pct"]
                        if max(competition.values()) <= MAX_OTHER_CPU_PCT:
                            break
                        print(f"  CPU contention on attempt {attempt}: {competition}", flush=True)
                        with (args.output / "rejected.jsonl").open("a") as rejected:
                            rejected.write(json.dumps(result, separators=(",", ":")) + "\n")
                        shutil.rmtree(work)
                        time.sleep(3)
                    else:
                        raise RuntimeError(f"{slug} exceeded the CPU contention threshold five times")
                    if result is None:
                        continue
                    raw.write(json.dumps(result, separators=(",", ":")) + "\n")
                    raw.flush()
                    if run == 1:
                        audit = args.output / "audit"
                        audit.mkdir(exist_ok=True)
                        shutil.move(work / "workbench.ppm", audit / f"{slug}.ppm")
                    shutil.rmtree(work)
                    completed += 1
                    if completed == args.max_trials and not failures:
                        return
            if failures:
                raise RuntimeError(f"Failed smoke trials: {', '.join(failures)}")


def interrupt(signum, frame):
    raise KeyboardInterrupt


if __name__ == "__main__":
    signal.signal(signal.SIGTERM, interrupt)
    main()
