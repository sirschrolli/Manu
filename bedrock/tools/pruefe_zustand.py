"""Sieht jeden Block in jedem seiner Zustände so an, wie das Spiel es tut: Welche Zustandsregeln („permutations“) gelten, welches Modell und welche Bilder kommen dabei heraus? Fehlt
einem Modell ein Bild, zeichnet das Spiel die Flächen mit dem allgemeinen („*“) – der Sud im Kessel sähe aus wie der Kesselboden. Der Server sagt dazu nichts. Aus check.py:
`faults(bp, rp)` gibt die Zeilen zurück. Einzeln: pruefe_zustand.py PAKET"""
import itertools
import json
import re
import sys
from pathlib import Path

SIDES = ["down", "up", "north", "south", "east", "west"]
#: Zustände, die nicht der Block nennt, sondern ein Baustein des Spiels mitbringt
GIVEN = {"minecraft:cardinal_direction": SIDES[2:], "minecraft:facing_direction": SIDES, "minecraft:block_face": SIDES, "minecraft:vertical_half": ["bottom", "top"],
         "minecraft:corner": ["none", "inner_left", "inner_right", "outer_left", "outer_right"], **{f"minecraft:connection_{side}": [False, True] for side in SIDES[2:]}}
SEVERAL = {"minecraft:cardinal_connections": [f"minecraft:connection_{side}" for side in SIDES[2:]], "minecraft:corner_and_cardinal_direction": ["minecraft:corner", "minecraft:cardinal_direction"]}


def states(description: dict) -> dict:
    out = {name: values if isinstance(values, list) else list(range(values["values"]["min"], values["values"]["max"] + 1)) for name, values in description.get("states", {}).items()}
    for trait, more in description.get("traits", {}).items():
        if trait == "minecraft:multi_block":
            out["minecraft:multi_block_part"] = list(range(more.get("parts", 2)))
        for name in more.get("enabled_states", []):
            name = name if ":" in name else f"minecraft:{name}"
            out |= {each: GIVEN[each] for each in SEVERAL.get(name, [name]) if each in GIVEN}
    return out


def readable(condition: str):
    """Die Bedingung einer Zustandsregel als Python: Es kommen nur Vergleiche von Zuständen, Zahlen, „&&“, „||“ und „!“ vor."""
    text = re.sub(r"(?:q|query)\.block_state\('([^']+)'\)", r"S['\1']", condition.replace("&&", " and ").replace("||", " or "))
    text = re.sub(r"\bfalse\b", "False", re.sub(r"\btrue\b", "True", re.sub(r"!(?!=)", " not ", text)))
    return compile(text.strip(), condition, "eval")


def named(shape: dict) -> set:
    """Welche Bilder ein Modell verlangt."""
    out = set()
    for bone in shape.get("bones", []):
        for cube in bone.get("cubes", []):
            uv = cube.get("uv")
            out |= {face.get("material_instance") or "*" for face in uv.values()} if isinstance(uv, dict) else {"*"}
    return out


def faults(bp: Path, rp: Path) -> list:
    shapes = {}
    for file in (rp / "models").rglob("*.json"):
        for shape in json.loads(file.read_text(encoding="utf-8")).get("minecraft:geometry", []):
            shapes[shape["description"]["identifier"]] = named(shape)
    out = {}
    for file in sorted((bp / "blocks").rglob("*.json")):
        block = json.loads(file.read_text(encoding="utf-8"))["minecraft:block"]
        rules, base = [(readable(rule["condition"]), rule["condition"], rule["components"]) for rule in block.get("permutations", [])], block["components"]
        known = {name: values for name, values in states(block["description"]).items() if any(name in text for _, text, _ in rules)}
        for values in itertools.product(*known.values()):
            state = dict(zip(known, values))
            shape, pictures = base.get("minecraft:geometry"), base.get("minecraft:material_instances", {})
            for rule, _, parts in rules:
                if eval(rule, {"S": state}):              # (eigene Dateien, eben gebaut)
                    shape, pictures = parts.get("minecraft:geometry", shape), parts.get("minecraft:material_instances", pictures)
            shape = shape if isinstance(shape, str) else (shape or {}).get("identifier")
            at = f"{block['description']['identifier']}"
            if shape is None:
                out.setdefault(f"{at}: kein Modell", state)
            elif missing := shapes.get(shape, {"*"}) - set(pictures):
                out.setdefault(f"{at}: Modell {shape} verlangt Bilder, die es in diesem Zustand nicht gibt: {' '.join(sorted(missing))}", state)
            if len({picture.get("render_method", "opaque") for picture in pictures.values() if isinstance(picture, dict)}) > 1:
                out.setdefault(f"{at}: mehrere Zeichenarten zugleich", state)
    return [f"Blockzustand: {text} – etwa {state}" for text, state in out.items()]


if __name__ == "__main__":
    pack = Path(sys.argv[1])
    lines = faults(pack / "bp", pack / "rp")
    print(f"{len(lines)} Fehler", *lines, sep="\n")
    sys.exit(1 if lines else 0)
