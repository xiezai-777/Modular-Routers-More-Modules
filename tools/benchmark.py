#!/usr/bin/env python3
"""Aggregate one row per server tick. Inputs must be independent measured runs."""
import argparse
import csv
import math
import statistics
from collections import defaultdict
from pathlib import Path

KEYS = "version routers load adaptive run".split()
METRICS = "mspt p95_mspt tps delivered_s peak_mib gc_ms".split()


def read(path, columns):
    with path.open(encoding="utf-8-sig", newline="") as stream:
        rows = csv.DictReader(stream)
        missing = set(columns) - set(rows.fieldnames or [])
        if missing:
            raise ValueError(f"{path}: missing {sorted(missing)}")
        yield from rows


def p95(values):
    if not values:
        raise ValueError("empty sample")
    return sorted(values)[math.ceil(.95 * len(values)) - 1]


def number(value):
    n = float(value)
    if not math.isfinite(n) or n < 0:
        raise ValueError(f"invalid sample {value}")
    return n


def summarize(rows, seconds=180):
    seen = set()
    durations, wall, delivered, heap, gc = [], [], [], [], []
    for r in rows:
        tick = int(r["tick"])
        if tick in seen:
            raise ValueError("duplicate tick")
        seen.add(tick)
        for series, name in zip((durations, wall, delivered, heap, gc),
                                ("mspt", "wall_ms", "delivered", "heap_mib", "gc_ms")):
            series.append(number(r[name]))
    elapsed = sum(wall) / 1000
    if not seen or max(seen) - min(seen) + 1 != len(seen) or elapsed <= 0 or elapsed < seconds:
        raise ValueError("incomplete or non-contiguous run")
    return [statistics.mean(durations), p95(durations), len(seen) / elapsed,
            sum(delivered) / elapsed, max(heap), sum(gc)]


def diff(before, after):
    return [after - before, "" if abs(before) < 1e-6 else 100 * (before - after) / before]


def aggregate(path, seconds=180):
    groups = defaultdict(list)
    for r in read(path, KEYS + "tick mspt wall_ms delivered heap_mib gc_ms".split()):
        key = (r["version"], int(r["routers"]), r["load"], r["adaptive"], int(r["run"]))
        groups[key].append(r)
    if not groups:
        raise ValueError("no measurements")
    runs, medians = {}, {}
    for key, rows in groups.items():
        runs[key] = summarize(rows, seconds)
        if key[2] == "full" and runs[key][3] == 0:
            raise ValueError(f"no delivery under load: {key}")
    for key in sorted({k[:-1] for k in groups}):
        if {k[-1] for k in groups if k[:-1] == key} != {1, 2, 3}:
            raise ValueError(f"need runs 1,2,3 for {key}")
        medians[key] = [statistics.median(v) for v in zip(*(runs[key + (i,)] for i in (1, 2, 3)))]
    return runs, medians


def wakeups(path):
    groups = defaultdict(dict)
    for r in read(path, "version routers adaptive trial supply_tick first_delivery_tick".split()):
        key = r["version"], int(r["routers"]), r["adaptive"]
        trial = int(r["trial"])
        delay = int(r["first_delivery_tick"]) - int(r["supply_tick"])
        if delay < 0 or trial in groups[key]:
            raise ValueError("duplicate or invalid wakeup")
        groups[key][trial] = delay
    if not groups or any(len(v) < 20 for v in groups.values()):
        raise ValueError("need at least 20 wakeups per group")
    return [(*k, len(v), statistics.median(v.values()), p95(v.values()), max(v.values())) for k, v in groups.items()]


def comparisons(medians):
    for (version, count, load, mode), result in medians.items():
        pairs = []
        if mode == "on":
            pairs.append(("adaptive", (version, count, load, "off")))
        if version == "candidate":
            pairs.append(("version", ("baseline", count, load, mode)))
        for kind, other in pairs:
            if other not in medians:
                raise ValueError(f"missing control {other}")
            ms, _, _, throughput, *_ = medians[other]
            delta, saving = diff(ms, result[0])
            change, loss = diff(throughput, result[3])
            warn = (saving != "" and saving < -5) or (loss != "" and loss > 5)
            yield (kind, version, count, load, mode, delta, saving, change, loss, result[1] > 50, warn)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("ticks", type=Path)
    parser.add_argument("wake", type=Path)
    parser.add_argument("out", type=Path)
    args = parser.parse_args()
    runs, medians = aggregate(args.ticks)
    delays = wakeups(args.wake)
    expected = {(v, n, load, a) for v in ("baseline", "candidate") for n in (100, 500, 1000)
                for load in ("idle", "full") for a in ("on", "off")}
    expected.update((v, 0, "empty", "off") for v in ("baseline", "candidate"))
    if expected != set(medians):
        raise ValueError(f"invalid matrix: {expected.symmetric_difference(medians.keys())}")
    if {r[:3] for r in delays} != {(v, n, a) for v, n, _, a in expected if n}:
        raise ValueError("missing wakeup group")
    args.out.mkdir(parents=True, exist_ok=False)

    def write(name, fields, data):
        with (args.out / name).open("w", newline="") as stream:
            writer = csv.writer(stream)
            writer.writerow(fields)
            writer.writerows(data)

    write("runs.csv", KEYS + METRICS, ((*k, *v) for k, v in runs.items()))
    write("medians.csv", KEYS[:-1] + METRICS, ((*k, *v) for k, v in medians.items()))
    write("wake.csv", "version routers adaptive n median_ticks p95_ticks max_ticks".split(), delays)
    write("comparison.csv", ["comparison", *KEYS[:-1], "delta_ms", "saving_pct", "delta_delivered_s",
                             "throughput_loss_pct", "spike", "retest"], comparisons(medians))


if __name__ == "__main__":
    main()
