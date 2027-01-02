#!/usr/bin/env python3
"""Kennungen, die nie mehr verschwinden dürfen.

Steht in einer Welt ein Block, liegt ein Gegenstand in einer Truhe oder lebt ein Wesen, dessen Kennung es in einer neuen Fassung nicht mehr gibt, ist es dort
unwiederbringlich fort. Darum hält jede ausgelieferte Fassung hier fest, was es gab (tools/kaw/ids.json), und tools/check.py vergleicht jeden späteren Bau damit.

    python3 tools/ids.py ORDNER --festhalten 1.0.0      nach dem Ausliefern einer Fassung: alles Neue aufnehmen (auch die Lostabelle der Bauwerke, tools/kaw/lose.json)
    python3 tools/ids.py ORDNER                          nur vergleichen
"""
import argparse
import json
import re
import sys
from pathlib import Path

STORE = Path(__file__).with_name("kaw") / "ids.json"
#: Was mit Absicht fort ist: Die Krieger der Reiche tragen seit 1.0.16 (Java 2.0) andere Eigenschaften. Die alten sagten nur, wie einer aussieht; das wird neu bestimmt, und in den
#: Büchern der Welt steht davon nichts (geprüft: tests/lang/umzug.js, „die Krieger der Reiche“).
DROPPED = re.compile(r"kingdomsatwar:realm_\w+ kingdomsatwar:(hands|livery|look|poses|rest)")


def load(file):
    return json.loads(file.read_text(encoding="utf-8"))


def values(state):
    """Die erlaubten Werte eines Blockzustands: Liste oder { values: { min, max } }."""
    if isinstance(state, dict):
        span = state.get("values", state)
        return list(range(span["min"], span["max"] + 1))
    return list(state)


def collect(bp: Path) -> dict:
    found = {"items": [], "blocks": {}, "entities": {}, "dimensions": [], "biomes": []}
    for file in sorted((bp / "items").rglob("*.json")):
        found["items"].append(load(file)["minecraft:item"]["description"]["identifier"])
    for file in sorted((bp / "blocks").rglob("*.json")):
        about = load(file)["minecraft:block"]["description"]
        found["blocks"][about["identifier"]] = {**{name: values(state) for name, state in about.get("states", {}).items()},
                                                **{f"trait:{name}": sorted(trait.get("enabled_states", [])) for name, trait in about.get("traits", {}).items()}}
    for file in sorted((bp / "entities").rglob("*.json")):
        about = load(file)["minecraft:entity"]["description"]
        # (das Ei macht das Spiel von selbst, es steht in keiner Gegenstandsdatei – und verschwindet samt allen in Truhen, wenn das Wesen kein Ei mehr hat)
        if about.get("is_spawnable") and about["identifier"].startswith("kingdomsatwar:"):
            found["items"].append(f"{about['identifier']}_spawn_egg")
        found["entities"][about["identifier"]] = {name: p.get("values") if p.get("type") == "enum" else p.get("range") if p.get("type") in ("int", "float") else p.get("type")
                                                  for name, p in about.get("properties", {}).items()}
    for folder, key in (("dimensions", "minecraft:dimension"), ("biomes", "minecraft:biome")):
        for file in sorted((bp / folder).rglob("*.json")):
            found[folder].append(load(file)[key]["description"]["identifier"])
    return found


def missing(bp: Path) -> list:
    """Was eine frühere Fassung kannte und diese nicht mehr."""
    if not STORE.exists():
        return []
    old, new, out = load(STORE), collect(bp), []
    for kind in ("items", "dimensions", "biomes"):
        out += [f"{kind}: {id} gab es in {old['version']}, jetzt nicht mehr" for id in old[kind] if id not in set(new[kind])]
    for id, states in old["blocks"].items():
        if id not in new["blocks"]:
            out.append(f"blocks: {id} gab es in {old['version']}, jetzt nicht mehr")
            continue
        for name, allowed in states.items():
            lost = [v for v in allowed if v not in new["blocks"][id].get(name, [])]
            if lost:
                out.append(f"blocks: {id}: Zustand {name} kennt {lost} nicht mehr (Blöcke in Welten verlören ihn)")
    for id, properties in old["entities"].items():
        if id not in new["entities"]:
            out.append(f"entities: {id} gab es in {old['version']}, jetzt nicht mehr")
            continue
        out += [f"entities: {id}: Eigenschaft {name} fehlt" for name in properties if name not in new["entities"][id] and not DROPPED.fullmatch(f"{id} {name}")]
    return out


def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("ordner")
    p.add_argument("--festhalten", metavar="VERSION")
    a = p.parse_args()
    bp = Path(a.ordner) / "bp"
    lost = missing(bp)
    print("\n".join(lost) or "nichts verloren")
    if a.festhalten:
        if lost:
            sys.exit("erst beheben, dann festhalten")
        found = collect(bp)
        STORE.write_text(json.dumps({"version": a.festhalten, **found}, ensure_ascii=False, separators=(",", ":"), sort_keys=True) + "\n", encoding="utf-8")
        from kaw import puzzle
        print(puzzle.record(bp, a.festhalten))
        print(f"{a.festhalten}: {len(found['items'])} Gegenstände, {len(found['blocks'])} Blöcke, {len(found['entities'])} Wesen, {len(found['dimensions'])} Welten")
    sys.exit(1 if lost else 0)


if __name__ == "__main__":
    main()
