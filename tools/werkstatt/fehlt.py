#!/usr/bin/env python3
"""fehlt.py TESTORDNER LAUF… – welche Probendateien in diesen Läufen (bds/LAUF*.log) nicht bis zum Ende kamen (Serverzeit abgelaufen): Namen mit Komma, für NUR=… gesamt.sh."""
import re
import sys
from pathlib import Path

folder, runs = Path(sys.argv[1]), sys.argv[2:]
seen = set()
for run in runs:
    for log in Path("/home/claude/werk/bds").glob(f"{run}[0-9]*.log"):
        seen |= set(re.findall(r"\[KAW\] PROBE (.*): \d+ gut, \d+ schlecht", log.read_text(encoding="utf-8", errors="replace")))
out = []
for file in sorted(folder.glob("*.js")):
    for quote, name in re.findall(r"\bprobe\(\s*([\"'`])(.*?)\1", file.read_text(encoding="utf-8")):
        pattern = re.compile("^" + ".+".join(re.escape(part) for part in re.split(r"\$\{[^}]*\}", name)) + "$")
        if not any(pattern.match(one) for one in seen):
            out.append(file.stem)
            print(f"  {file.stem}: {name}", file=sys.stderr)
print(",".join(dict.fromkeys(out)))
