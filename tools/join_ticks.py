#!/usr/bin/env python3
"""Join TickSampler output with HotSpot unified GC pause logs, one JVM per folder."""
import argparse
import csv
import re
from pathlib import Path

from benchmark import KEYS, read

PAUSE = re.compile(r"^\[\s*(\d+)ms\].*?GC\(\d+\) Pause .*?([\d.]+)ms\s*$")


def combine(folder):
    log = (folder / "gc.log").read_text()
    if not re.search(r"^\[\s*\d+ms\].*?\[gc\s*\]", log, re.M):
        raise ValueError(f"{folder}: expected gc=info with uptimemillis")
    pauses = []
    for line in log.splitlines():
        if " Pause " in line:
            match = PAUSE.match(line)
            if not match:
                raise ValueError(f"{folder}: unsupported pause line {line}")
            pauses.append((int(match[1]), float(match[2])))
    previous = None
    for row in read(folder / "probe.csv", KEYS + "tick mspt wall_ms delivered heap_mib uptime_ms".split()):
        end = int(row.pop("uptime_ms"))
        start = end - float(row["wall_ms"]) if previous is None else previous
        if end < start:
            raise ValueError("non-monotonic JVM clock")
        previous = end
        row["gc_ms"] = sum(max(0, min(end, at) - max(start, at - duration)) for at, duration in pauses)
        yield row


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", type=Path)
    parser.add_argument("folders", nargs="+", type=Path)
    args = parser.parse_args()
    with args.output.open("x", newline="") as out:
        writer = csv.DictWriter(out, KEYS + "tick mspt wall_ms delivered heap_mib gc_ms".split())
        writer.writeheader()
        for folder in args.folders:
            writer.writerows(combine(folder))
