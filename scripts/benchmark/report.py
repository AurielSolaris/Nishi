#!/usr/bin/env python3
"""Build Markdown tables and a JSON summary from accepted benchmark trials."""

from collections import defaultdict
import argparse
import gzip
import json
from pathlib import Path
from statistics import median

SCENARIO_LABELS = {
    "empty": "Empty workbench",
    "workspace": "Loaded workspace",
    "documents": "Five open documents",
    "split": "Split editing",
    "large": "Large file",
    "terminal": "Embedded terminal",
    "lsp": "JSON language server",
}
SCENARIOS = tuple(SCENARIO_LABELS)
COMMON = SCENARIOS[:5]
THEMES = ("night", "day")
EDITOR_LABELS = {"nishi": "Nishi", "code": "VS Code"}


def totals(sample, group, field):
    return sum((process[field] or 0) for process in sample["processes"]
               if group == "tree" or process["group"] == group)


def summarize(run, ticks_per_second):
    samples = run["samples"]
    phases = {phase: [item for item in samples if item["phase"] == phase]
              for phase in ("idle", "active")}

    def cpu(phase, group):
        start, end = phases[phase][0], phases[phase][-1]
        elapsed = end["time"] - start["time"]
        ticks = sum(totals(end, group, field) - totals(start, group, field)
                    for field in ("ticks", "waited_ticks"))
        if ticks < 0:
            raise ValueError(f"Process CPU counters decreased during {phase}")
        return 100 * ticks / (elapsed * ticks_per_second)

    summary = {"editor": run["editor"], "scenario": run["scenario"], "theme": run["theme"],
               "run": run["run"], "startup_ms": run["startup_s"] * 1000}
    groups = ("tree", "core", "external") if run["scenario"] in ("terminal", "lsp") else ("tree",)
    for group in groups:
        summary[group] = {
            **{f"idle_{key}_mib": median(totals(sample, group, key + "_kib")
                                         for sample in phases["idle"]) / 1024 for key in ("rss", "pss")},
            **{f"peak_{key}_mib": max(totals(sample, group, key + "_kib")
                                     for sample in samples) / 1024 for key in ("rss", "pss")},
            **{f"{phase}_cpu_pct": cpu(phase, group) for phase in phases},
        }
    summary["other_cpu_pct"] = {}
    for phase, items in phases.items():
        start, end = items[0], items[-1]
        busy = 100 * (end["busy_ticks"] - start["busy_ticks"]) / (
            (end["time"] - start["time"]) * ticks_per_second)
        summary["other_cpu_pct"][phase] = max(0, busy - summary["tree"][phase + "_cpu_pct"])
    return summary


def pair(values, decimals=1):
    return f"{median(values):.{decimals}f} / {max(values):.{decimals}f}"


def table(rows, optional=False):
    first = "| Scenario | Theme | Processes |" if optional else "| Scenario | Theme | Editor |"
    columns = " Idle RSS MiB | Idle PSS MiB | Idle CPU % | Active CPU % | Peak RSS MiB | Peak PSS MiB |"
    header = first + (" Startup ms |" if not optional else "") + columns
    result = [header, "| " + " | ".join(["---"] * 3 + ["---:"] * (6 if optional else 7)) + " |"]
    for key, trials in sorted(rows.items(), key=lambda row: (
            SCENARIOS.index(row[0][1]), THEMES.index(row[0][2]), list(EDITOR_LABELS).index(row[0][0]))):
        editor, scenario, theme = key
        for group, label in (("core", "Core editor"), ("external", "External child")) if optional else (
                ("tree", EDITOR_LABELS[editor]),):
            theme_label = ({"night": "Dark Modern", "day": "Light Modern"}[theme]
                           if editor == "code" else theme.capitalize())
            cells = [SCENARIO_LABELS[scenario], theme_label, label]
            if not optional:
                cells.append(pair([trial["startup_ms"] for trial in trials], 0))
            for metric in ("idle_rss_mib", "idle_pss_mib", "idle_cpu_pct",
                           "active_cpu_pct", "peak_rss_mib", "peak_pss_mib"):
                cells.append(pair([trial[group][metric] for trial in trials]))
            result.append("| " + " | ".join(cells) + " |")
    return "\n".join(result)


def read_runs(directory):
    raw = directory / "runs.jsonl"
    stream = raw.open() if raw.exists() else gzip.open(raw.with_suffix(".jsonl.gz"), "rt")
    with stream:
        return [json.loads(line) for line in stream]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path)
    parser.add_argument("--section", choices=("tree", "nishi", "comparison", "external", "all"), default="all")
    parser.add_argument("--json", type=Path)
    args = parser.parse_args()
    info = json.loads((args.directory / "environment.json").read_text())
    if info["smoke"]:
        raise ValueError("Smoke runs are excluded from reports")
    rows = defaultdict(list)
    for raw in read_runs(args.directory):
        trial = summarize(raw, info["clock_ticks_per_second"])
        rows[(trial["editor"], trial["scenario"], trial["theme"])].append(trial)
    expected = {tuple(key) for key in info["matrix"]}
    if expected != rows.keys() or any(
            sorted(trial["run"] for trial in trials) != list(range(1, info["runs_requested"] + 1))
            for trials in rows.values()):
        raise ValueError("Missing or duplicate trials")
    sections = {
        "tree": rows,
        "nishi": {key: trials for key, trials in rows.items() if key[0] == "nishi"},
        "comparison": {key: trials for key, trials in rows.items() if key[1] in COMMON
                       and all((editor, *key[1:]) in rows for editor in EDITOR_LABELS)},
        "external": {key: trials for key, trials in rows.items() if key[1] in ("terminal", "lsp")},
    }
    for name, data in sections.items():
        if data and (args.section == name or args.section == "all" and name in ("tree", "external")):
            if args.section == "all":
                print(f"### {name.capitalize()}\n")
            print(table(data, name == "external") + "\n")
    if args.json:
        args.json.write_text(json.dumps([trial for trials in rows.values() for trial in trials], indent=2) + "\n")


if __name__ == "__main__":
    main()
