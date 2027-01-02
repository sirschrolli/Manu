"""
Wertet die Spawn-Listen aus, die der Gametest spawn_balance mit -Dkingdomsatwar.spawndump=<Datei> schreibt (seit 1.0 Beta 3).

    python3 tools/spawns/auswerten.py <dump.json> [--biom <teil>] [--wesen <teil>]

Ohne Filter: je Wesen der Mod, in wie vielen Biomen es erscheint, sein größter und mittlerer Anteil am Gewicht seiner Gruppe
(Monster, Tiere, Wasser …), die Gruppengröße und wie es aufgestellt wird. Markiert, was leicht zu oft erscheint:
  * FREI   – darf überall in der Luft erscheinen (NO_RESTRICTIONS): fast jeder Versuch gelingt, anders als auf dem Boden
  * VIEL   – mehr als 35 % des Gewichts seiner Gruppe in einem Biom
  * RUDEL  – große Gruppen (höchstens 6 oder mehr) bei Gewicht über 8
  * DICHTE – hat einen Abstand (spawn cost: Ladung/Budget)
"""
from __future__ import annotations

import json
import sys
from collections import defaultdict


def main():
    args = sys.argv[1:]
    data = json.load(open(args[0], encoding="utf-8"))
    biom = args[args.index("--biom") + 1] if "--biom" in args else None
    wesen = args[args.index("--wesen") + 1] if "--wesen" in args else None
    if biom:
        for name, cats in sorted(data.items()):
            if biom not in name:
                continue
            print(f"== {name}")
            for cat, rows in cats.items():
                total = sum(r[1] for r in rows)
                print(f"   {cat} (Gewicht {total})")
                for r in sorted(rows, key=lambda r: -r[1]):
                    cost = f"  Abstand {r[5]}/{r[6]}" if len(r) > 5 else ""
                    print(f"      {r[0]:38s} {r[1]:4d} ({100 * r[1] / total:3.0f} %)  {r[2]}-{r[3]}  {r[4]}{cost}")
        return
    stats = defaultdict(lambda: {"biomes": 0, "max": 0.0, "sum": 0.0, "cat": set(), "group": (0, 0), "place": "", "cost": False,
                                 "where": "", "weight": 0})
    for name, cats in data.items():
        for cat, rows in cats.items():
            total = sum(r[1] for r in rows) or 1
            for r in rows:
                if not r[0].startswith("kingdomsatwar:"):
                    continue
                s = stats[(r[0], cat)]
                share = r[1] / total
                s["biomes"] += 1
                s["sum"] += share
                if share > s["max"]:
                    s["max"], s["where"], s["weight"] = share, name, r[1]
                s["group"] = (r[2], max(s["group"][1], r[3]))
                s["place"] = r[4]
                s["cost"] = s["cost"] or len(r) > 5
    rows = []
    for (typ, cat), s in stats.items():
        if wesen and wesen not in typ:
            continue
        flags = []
        if s["place"] == "frei":
            flags.append("FREI")
        if s["max"] > 0.35:
            flags.append("VIEL")
        if s["group"][1] >= 6 and s["weight"] > 8:
            flags.append("RUDEL")
        if s["cost"]:
            flags.append("DICHTE")
        rows.append((s["max"], typ, cat, s, flags))
    for share, typ, cat, s, flags in sorted(rows, key=lambda r: -r[0]):
        print(f"{typ[14:]:26s} {cat:15s} Biome {s['biomes']:3d}  max {100 * s['max']:3.0f} % (w {s['weight']:3d}, {s['where'][:34]:34s})"
              f"  Mittel {100 * s['sum'] / s['biomes']:3.0f} %  Gruppe bis {s['group'][1]}  {' '.join(flags)}")


if __name__ == "__main__":
    main()
