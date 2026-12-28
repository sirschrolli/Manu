#!/usr/bin/env python3
"""verteilen.py TESTORDNER ZAHL PROTOKOLL… – verteilt alle Probendateien auf ZAHL Gruppen, die etwa gleich lang laufen; je Zeile eine Gruppe (Namen mit Komma).

Wie lange eine Datei braucht, steht in den Protokollen früherer Läufe (Zeit von einer Zeile „PROBE …“ zur nächsten); was dort fehlt, zählt nach der erlaubten Dauer.
--nur a,b,c: nur diese Dateien. --zeigt: die Dauern statt der Gruppen. Eine Probe mit „first: true“ braucht eine unberührte Welt: höchstens eine solche Datei je Gruppe."""
import re
import sys
from datetime import datetime
from pathlib import Path

args = [a for a in sys.argv[1:] if not a.startswith("--")]
only = next((a.split("=", 1)[1].split(",") for a in sys.argv[1:] if a.startswith("--nur=")), None)
folder, count, logs = Path(args[0]), int(args[1]), [Path(a) for a in args[2:]]

LINE = re.compile(r"^\[(\d{4}-\d\d-\d\d \d\d:\d\d:\d\d):(\d{3}) \w+\].*?\[KAW\] (.*)")
took = {}
for log in logs:
    before = None
    for line in log.read_text(encoding="utf-8", errors="replace").splitlines():
        found = LINE.match(line)
        if not found:
            continue
        now = datetime.strptime(found[1], "%Y-%m-%d %H:%M:%S").timestamp() + int(found[2]) / 1000
        probe = re.match(r"PROBE (.*): \d+ gut, \d+ schlecht", found[3])
        if probe:
            if before is not None:
                took.setdefault(probe[1], []).append(now - before)
            before = now
        elif before is None:
            before = now


def names(text):
    """Die Namen aller Proben einer Datei als Muster (in `…${was}…` steht irgendetwas)."""
    for quote, name in re.findall(r"\bprobe\(\s*([\"'`])(.*?)\1", text):
        yield re.compile("^" + ".+".join(re.escape(part) for part in re.split(r"\$\{[^}]*\}", name)) + "$") if quote == "`" else re.compile("^" + re.escape(name) + "$")


long, first = {}, set()
for file in sorted(folder.glob("*.js")):
    if only and file.stem not in only:
        continue
    text = file.read_text(encoding="utf-8")
    total, known = 0.0, False
    for pattern in names(text):
        hits = [max(times) for name, times in took.items() if pattern.match(name)]
        if hits:
            known = True
            total += sum(hits)
    if not known:
        total = sum(int(s) for s in re.findall(r"seconds: (\d+)", text)) * 0.6 or 40
    long[file.stem] = total
    if re.search(r"first: true", text):
        first.add(file.stem)

if "--zeigt" in sys.argv:
    for name, seconds in sorted(long.items(), key=lambda pair: -pair[1]):
        print(f"{seconds:7.0f}  {name}")
    print(f"{sum(long.values()):7.0f}  zusammen, {len(long)} Dateien")
    sys.exit()

groups = [[0.0, [], False] for _ in range(count)]
for name in sorted(long, key=lambda n: (n not in first, -long[n])):
    free = [g for g in groups if not (name in first and g[2])] or groups
    best = min(free, key=lambda g: g[0])
    best[0] += long[name]
    best[1].append(name)
    best[2] = best[2] or name in first
for seconds, members, _ in groups:
    if members:
        print(",".join(members))
        print(f"{seconds:6.0f} s, {len(members)} Dateien", file=sys.stderr)
