"""Sichtkästen: Liegt der Kasten um ein Wesen (`visible_bounds`) außerhalb des Bildes, zeichnet das Gerät es gar nicht. Bemessen war er nach der Ruhe – wer die Schwingen breitet, sich aufbäumt
oder den Arm streckt, ragte heraus und verschwand am Bildrand, während sein halber Leib noch zu sehen sein müsste (der Ghast bei jedem Blick knapp an ihm vorbei, die Drachenbosse mit
ausgebreiteten Schwingen: bis zwölf Blöcke breiter und dreimal so hoch wie ihr Kasten).

`sichtkasten.json` nennt für alle, denen ihr Kasten zu klein ist, Breite, Höhe und Mitte in Blöcken: gemessen in jeder ihrer Bewegungen mit `tools/wesen_schau.py PAKET --kasten`."""
import json
from pathlib import Path

STEP = 89
TABLE = Path(__file__).with_name("sichtkasten.json")


def run(ctx) -> None:
    done = 0
    for name, (wide, high, middle) in json.loads(TABLE.read_text(encoding="utf-8")).items():
        path = f"models/entity/{name}.geo.json"
        if not (ctx.rp / path).is_file():
            continue
        models = json.loads((ctx.rp / path).read_text(encoding="utf-8"))
        for model in models["minecraft:geometry"]:
            box = model["description"]
            tall, at = box.get("visible_bounds_height", high), box.get("visible_bounds_offset", [0, middle, 0])[1]
            # (nie kleiner als bisher)
            top, bottom = max(middle + high / 2, at + tall / 2), min(middle - high / 2, at - tall / 2)
            box.update({"visible_bounds_width": max(wide, box.get("visible_bounds_width", 0)), "visible_bounds_height": round(top - bottom, 2), "visible_bounds_offset": [0, round((top + bottom) / 2, 2), 0]})
        ctx.rewrite("rp", path, models)
        done += 1
    ctx.report(f"{done} Wesen verschwinden nicht mehr am Bildrand")
