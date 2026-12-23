#!/usr/bin/env python3
"""Prepare fresh paired Forge instances and optionally probe dedicated server discovery."""
import argparse
import hashlib
import json
import os
import shutil
import subprocess
import tomllib
import zipfile
from pathlib import Path

ADDON = "mr_more_modules"
BASE = {"modularrouters", ADDON}
OPTIONAL = {"mekanism", "ars_nouveau", "pneumaticcraft", "curios", "jade", "jei"}


def combinations():
    yield "minimal", set(), set()
    for mod in sorted(OPTIONAL):
        yield "only-" + mod, {mod}, {mod}
    yield "full", OPTIONAL, OPTIONAL
    for mod in sorted(OPTIONAL):
        yield "minus-" + mod, OPTIONAL - {mod}, OPTIONAL - {mod}
    yield "jade-client", {"jade"}, set()
    yield "jade-server", set(), {"jade"}
    yield "missing-router", set(), set()


def index_jars(paths):
    index = {}
    for path in paths:
        with zipfile.ZipFile(path) as z:
            meta = tomllib.loads(z.read("META-INF/mods.toml").decode())
            manifest = z.read("META-INF/MANIFEST.MF").decode().splitlines()
        version = next((s.split(": ", 1)[1] for s in manifest if s.startswith("Implementation-Version: ")), "?")
        digest = hashlib.sha256(path.read_bytes()).hexdigest()
        for item in meta["mods"]:
            key = item["modId"]
            if key in index:
                raise ValueError(f"duplicate mod {key}: {path}")
            required = [d for d in meta.get("dependencies", {}).get(key, [])
                        if d.get("mandatory", True)]
            index[key] = dict(file=path.name, path=path, sha256=digest, required=required,
                              version=item.get("version", version).replace("${file.jarVersion}", version))
    return index


def resolve(index, requested, side):
    queue = list(requested)
    result, missing = {}, set()
    while queue:
        name = queue.pop()
        if name in result or name in {"minecraft", "forge", "java"}:
            continue
        if name not in index:
            missing.add(name)
            continue
        result[name] = index[name]
        queue.extend(d["modId"] for d in index[name]["required"]
                     if d.get("side", "BOTH") in {"BOTH", side.upper()})
    return result, sorted(missing)


def probe(root, args, mods, omitted):
    libraries = args.server_args.resolve().parents[4]
    if libraries.name != "libraries":
        raise ValueError("pass libraries/net/minecraftforge/forge/<version>/unix_args.txt")
    (root / "libraries").symlink_to(libraries, target_is_directory=True)
    log = root / "discovery.log"
    cmd = [args.java, "-Xmx1500m", "@" + str(args.server_args.resolve()), "--initSettings", "nogui"]
    with log.open("wb") as out:
        try:
            code = subprocess.run(cmd, cwd=root, stdout=out, stderr=subprocess.STDOUT, timeout=150).returncode
        except subprocess.TimeoutExpired:
            return "timeout"
    data = log.read_text(errors="replace")
    if omitted:
        return ("missing router detected" if "Missing mandatory dependencies" in data
                and "modularrouters" in data else f"inspect log (exit {code})")
    if code or "ERROR" in data or any(f"({key})" not in data for key in mods):
        return f"inspect log (exit {code})"
    return "discovered only" if "Launching target" in data else "incomplete"


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("deps", type=Path)
    p.add_argument("candidate", type=Path)
    p.add_argument("output", type=Path, help="must not exist")
    p.add_argument("--server-args", type=Path)
    p.add_argument("--java", default="java")
    p.add_argument("--group", action="append", choices=[g for g, *_ in combinations()])
    args = p.parse_args()
    index = index_jars([args.candidate, *sorted(args.deps.glob("*.jar"))])
    if ADDON not in index or index[ADDON]["path"] != args.candidate:
        p.error("candidate must be the MRMM jar")
    args.output.mkdir(parents=True, exist_ok=False)
    java = subprocess.run([args.java, "-version"], capture_output=True, text=True, check=True)
    env = dict(java=(java.stderr or java.stdout).splitlines()[0],
               revision=os.environ.get("GITHUB_SHA", "local"),
               forge=args.server_args.parent.name if args.server_args else "not launched")
    rows = []
    failed = False
    for name, client, server in combinations():
        if args.group and name not in args.group:
            continue
        for side, extra in [("client", client), ("server", server)]:
            root = args.output / name / side
            (root / "mods").mkdir(parents=True)
            omitted = {"modularrouters"} if name == "missing-router" else set()
            available = {key: mod for key, mod in index.items() if key not in omitted}
            mods, missing = resolve(available, (BASE | extra) - omitted, side)
            forced = sorted((mods.keys() & OPTIONAL) - extra)
            for info in mods.values():
                target = root / "mods" / info["file"]
                if not target.exists():
                    try:
                        os.link(info["path"], target)
                    except OSError:
                        shutil.copyfile(info["path"], target)
            report = dict(group=name, side=side, missing=missing, forced=forced, environment=env,
                          intentionally_omitted=sorted(omitted),
                          log=f"{name}/{side}/logs/latest.log",
                          jars={k: {f: v for f, v in val.items() if f != "path"} for k, val in mods.items()},
                          startup="unverified", discovery="not run")
            if set(missing) != omitted:
                failed = True
            elif side == "server" and args.server_args:
                report["discovery"] = probe(root, args, mods, omitted)
                expected = "missing router detected" if omitted else "discovered only"
                failed |= report["discovery"] != expected
            print(name, side, "missing", missing, "forced", forced, report["discovery"], sorted(mods), flush=True)
            (root / "instance.json").write_text(json.dumps(report, indent=2))
            rows.append(report)
    (args.output / "matrix.json").write_text(json.dumps(rows, indent=2))
    raise SystemExit(int(failed))


if __name__ == "__main__":
    main()
