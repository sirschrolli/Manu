#!/usr/bin/env python3
"""speicher.py ORDNER – wie viel Speicher die Skripte halten. Eine Probe lässt den Server das aufschreiben („[KAW] KONSOLE script watchdog exportstats“, siehe
tests/lang/speicher.js); bds.sh ruft dies am Ende auf und zeigt je Aufzeichnung eine Zeile mit allen Zahlen darin. Bei 100 MB warnt der Server („High memory
usage detected“), bei 250 MB speichert er und schließt die Welt."""
import json
import sys
from pathlib import Path


def numbers(node, path=""):
    if isinstance(node, dict):
        for key, value in node.items():
            yield from numbers(value, f"{path}.{key}" if path else key)
    elif isinstance(node, list):
        for i, value in enumerate(node):
            yield from numbers(value, f"{path}[{i}]")
    elif isinstance(node, (int, float)) and not isinstance(node, bool):
        yield path, node


home = Path(sys.argv[1])
since = (home / "server.properties").stat().st_mtime
found = [f for f in home.rglob("*.json") if not {"worlds", "development_behavior_packs", "development_resource_packs", "behavior_packs", "resource_packs"} & set(f.parts) and f.stat().st_mtime > since]
for file in sorted(found, key=lambda f: f.stat().st_mtime):
    try:
        rows = list(numbers(json.loads(file.read_text(encoding="utf-8", errors="replace"))))
    except ValueError as error:
        print(f"SPEICHER {file.name}: {error}")
        continue
    print(f"SPEICHER {file.relative_to(home)}: " + " ".join(f"{path}={value}" for path, value in rows[:90]))
