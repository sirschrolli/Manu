"""Worauf kann man stehen? Ob ein Block fest ist, verrät Bedrock Scripts nicht. Für die eigenen Blöcke steht es in ihren Dateien: Wer von oben auf die Mitte fiele, bliebe er liegen?
-> bp/scripts/data/firm.js, die Namen der durchlässigen (gelesen von `isFirm` in world/ground.js; nachgemessen in tests/fest.js)."""
import json
import re

from .common import BEDROCK, MOD

STEP = 90        # nach allem, was Blöcke schreibt
#: Womit ein Zustand anfängt, den das Spiel selbst mitbringt (die eigenen: der erste Wert ihrer Liste)
GIVEN = {"minecraft:cardinal_direction": "south", "minecraft:facing_direction": "down", "minecraft:block_face": "down", "minecraft:vertical_half": "bottom", "minecraft:corner": "none",
         "minecraft:multi_block_part": 0, "minecraft:connection_north": False, "minecraft:connection_south": False, "minecraft:connection_east": False, "minecraft:connection_west": False}


def holds(condition: str, states: dict) -> bool:
    """Trifft eine Bedingung aus den Blockdateien auf diese Zustände zu? (Nur `q.block_state('…')`, Vergleiche und `&&`, `||`, `!`.)"""
    text = re.sub(r"q(?:uery)?\.block_state\('([^']+)'\)", lambda m: repr(states.get(m[1])), condition)
    text = re.sub(r"!(?!=)", " not ", text.replace("&&", " and ").replace("||", " or "))
    return bool(eval(re.sub(r"\btrue\b", "True", re.sub(r"\bfalse\b", "False", text)), {"__builtins__": {}}))    # nur eigene, erzeugte Bedingungen


def carries(box) -> bool:
    """Liegt etwas vom Körper unter der Mitte des Blocks?"""
    if box is None or isinstance(box, bool):
        return box is not False
    return any(b["min"][0] <= 8 <= b["max"][0] and b["min"][2] <= 8 <= b["max"][2] and b["max"][1] > b["min"][1] for b in (box if isinstance(box, list) else [box]))


def run(ctx) -> None:
    hollow, count = [], 0
    # (die von Hand geschriebenen kommen erst ganz am Ende ins Paket)
    files = {file.name: file for pack in (ctx.bp, BEDROCK / "bp") for file in (pack / "blocks").rglob("*.json") if not file.name.endswith(".patch.json")}
    for _, file in sorted(files.items()):
        block = json.loads(file.read_text(encoding="utf-8"))["minecraft:block"]
        about = block["description"]
        space, name = about["identifier"].split(":")
        if space != MOD:
            continue
        states = GIVEN | {k: v["values"]["min"] if isinstance(v, dict) else v[0] for k, v in about.get("states", {}).items()}
        box = block.get("components", {}).get("minecraft:collision_box")
        for look in block.get("permutations", []):
            if "minecraft:collision_box" in look["components"] and holds(look["condition"], states):
                box = look["components"]["minecraft:collision_box"]
        count += 1
        if not carries(box):
            hollow.append(name)
    ctx.write("bp", "scripts/data/firm.js", "// Erzeugt von tools/kaw/firm.py: die eigenen Blöcke, durch die man hindurchfällt (in ihrem ersten Zustand, von oben auf die Mitte).\n"
              f"export const HOLLOW = new Set({json.dumps(' '.join(hollow))}.split(\" \"));\n")
    ctx.report(f"{len(hollow)} von {count} eigenen Blöcken tragen niemanden")
