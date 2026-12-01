"""Linux process-tree accounting using procfs."""
import os
from pathlib import Path
from threading import Lock
import time

CLOCK_TICKS = os.sysconf("SC_CLK_TCK")
PROC = Path("/proc")


def processes():
    result = {}
    for path in PROC.iterdir():
        if not path.name.isdecimal():
            continue
        try:
            name, _, fields = (path / "stat").read_text().rpartition(")")
        except (FileNotFoundError, ProcessLookupError, PermissionError):
            continue
        fields = fields.split()
        if len(fields) >= 20:
            result[int(path.name)] = {
                "name": name.split("(", 1)[1], "parent": int(fields[1]),
                "session": int(fields[3]), "ticks": int(fields[11]) + int(fields[12]),
                "waited_ticks": int(fields[13]) + int(fields[14]), "start_ticks": int(fields[19]),
                "state": fields[0],
            }
    return result


def resident(pid):
    try:
        lines = (PROC / str(pid) / "smaps_rollup").read_text().splitlines()
    except (FileNotFoundError, ProcessLookupError):
        return None
    values = {key: int(value.split()[0]) for key, _, value in
              (line.partition(":") for line in lines) if key in ("Rss", "Pss")}
    return (values["Rss"], values["Pss"]) if values else None


def busy_ticks(cpus):
    return sum(sum(values[:3] + values[5:8])
               for name, *fields in (line.split() for line in (PROC / "stat").read_text().splitlines())
               if name in cpus for values in [list(map(int, fields))])


class Tree:
    def __init__(self, root, cpus, marker, optional_name=None):
        self.root = root
        self.cpus = {f"cpu{cpu}" for cpu in cpus}
        self.seen = {}
        self.optional_name = optional_name
        self.marker = f"NISHI_BENCHMARK_TRIAL={marker}".encode()
        self.checked = {}
        self.lock = Lock()

    def members(self):
        with self.lock:
            return self._members()

    def _members(self):
        table = processes()
        members = {pid for pid, info in table.items() if info["session"] == self.root
                   or (pid, info["start_ticks"]) in self.seen}
        for pid, info in table.items():
            identity = pid, info["start_ticks"]
            if pid in members:
                continue
            if identity not in self.checked:
                try:
                    env = PROC / str(pid) / "environ"
                    self.checked[identity] = (env.stat().st_uid == os.getuid()
                                              and self.marker in env.read_bytes().split(b"\0"))
                except (FileNotFoundError, ProcessLookupError, PermissionError):
                    self.checked[identity] = False
            if self.checked[identity]:
                members.add(pid)
        while True:
            children = {pid for pid, info in table.items() if info["parent"] in members}
            if children <= members:
                break
            members.update(children)
        for pid in sorted(members):
            info = table[pid]
            identity = pid, info["start_ticks"]
            classification = "core"
            cursor = pid
            while cursor in members:
                ancestor = table[cursor]
                if (ancestor["name"] == self.optional_name or
                        self.seen.get((cursor, ancestor["start_ticks"])) == "external"):
                    classification = "external"
                    break
                cursor = ancestor["parent"]
            self.seen[identity] = classification
            info["group"] = classification
        return {pid: table[pid] for pid in sorted(members)}

    def sample(self, phase):
        observed = time.monotonic()
        members = self.members()
        memory = []
        for pid, info in members.items():
            sizes = None if info["state"] == "Z" else resident(pid)
            memory.append({"pid": pid, **info, "rss_kib": sizes[0] if sizes else None,
                           "pss_kib": sizes[1] if sizes else None})
        return {"time": observed, "phase": phase, "busy_ticks": busy_ticks(self.cpus),
                "processes": memory}
