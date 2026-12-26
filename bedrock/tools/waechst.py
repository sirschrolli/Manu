#!/usr/bin/env python3
"""waechst.py PROTOKOLL… – was in einem langen Lauf immer mehr geworden ist (Zeilen von tests/lang/waechst.js) und welche Schritte hängen blieben (langsam.js).

Gewachsen heißt: Der Mittelwert des letzten Drittels liegt deutlich über dem des mittleren, und der über dem des ersten. Was auf und ab geht, zählt nicht."""
import re, sys
from collections import defaultdict

def grew(row):
    """Mittel der drei Drittel, wenn sie steigen – sonst nichts."""
    if len(row) < 6: return None
    n = len(row) // 3; a, b, c = (sum(part) / len(part) for part in (row[:n], row[n:2 * n], row[2 * n:]))
    return (a, b, c) if a < b < c and c > b * 1.08 + 1 and c - a > 3 else None

for path in sys.argv[1:]:
    rows, slow, seconds = defaultdict(list), [], 0
    for line in open(path, encoding="utf-8", errors="replace"):
        m = re.search(r"\[KAW\] ZAEHLT ([\d.]+) (\w+) (.*)", line)
        if m:
            at, what, rest = float(m[1]), m[2], m[3]
            seconds = max(seconds, at * 60)
            if what == "Wesen":
                for name, value in re.findall(r"(\w+) (-?\d+)", "Wesen " + rest): rows[name].append(int(value))
            elif what == "WESEN":
                found = dict(re.findall(r"([~\w:]+)=(\d+)", rest.split("|")[-1]))
                for name in set(found) | {k[6:] for k in rows if k.startswith("Wesen/")}:
                    row = rows["Wesen/" + name]
                    row += [0] * (len(rows["Wesen"]) - 1 - len(row)) + [int(found.get(name, 0))]
            elif what == "BUECHER":
                who, *books = rest.split(" ")
                for book in books:
                    name, _, size = book.rpartition("=")
                    if size.isdigit(): rows[f"Buch/{who}/{name}"].append(int(size))
            continue
        m = re.search(r"\[KAW\] LANGSAM ([\d.]+) s: Tick (\d+) ms; langsam darin: (.*?); gelaufen", line)
        if m and float(m[1]) > 10 and int(m[2]) > 100: slow.append((int(m[2]), float(m[1]), m[3]))
    print(f"== {path}: {seconds / 60:.0f} Minuten")
    for name in ("Wesen", "Gebiete", "Chunks", "Welt", "Spieler"):
        row = rows.get(name)
        if row: print(f"   {name:8s} zuerst {row[0]}, zuletzt {row[-1]}, höchstens {max(row)}{'   WÄCHST' if grew(row) else ''}")
    for name, row in sorted(rows.items()):
        up = grew(row) if "/" in name and not name.startswith("Buch/") else None
        if up: print("   wächst: %s  %.0f -> %.0f -> %.0f" % (name, *up))
    books = {name: row for name, row in rows.items() if name.startswith("Buch/") and len(row) > 1 and row[-1] > row[0] * 1.3 + 200}
    for name, row in sorted(books.items(), key=lambda x: x[1][0] - x[1][-1])[:12]: print(f"   Buch größer: {name[5:]}  {' '.join(map(str, row))}")
    print(f"   Schritte über 100 ms (ohne die ersten 10 s): {len(slow)}")
    for ms, at, why in sorted(slow, reverse=True)[:25]: print(f"      {ms:5d} ms bei {at:.0f} s: {why[:220]}")
