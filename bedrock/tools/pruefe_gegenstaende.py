"""Prüft ein gebautes Paket ohne Spiel: Gibt es jede Kennung in Rezepten, Beute, Kreativ-Gruppen und Tabellen, jedes Bild und jeden Text?

Aufruf: pruefe_gegenstaende.py ZIEL [--vanilla mojang-items.json]   (ZIEL enthält bp und rp; Blöcke dürfen noch fehlen, sie stehen im Export)
Die Kennungen von Minecraft liest es aus Mojangs Beispielen, wenn sie da sind (nur zum Vergleichen)."""
import argparse
import json
import re
import sys
from collections import Counter
from pathlib import Path

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
from kaw.common import MOD, Context  # noqa: E402

SAMPLES = Path("/home/claude/mojang/bedrock-samples/metadata/vanilladata_modules/mojang-items.json")
#: Alte Namen, die Beutetabellen von Minecraft selbst benutzen
OLD = {"minecraft:map"}


def main() -> int:
    p = argparse.ArgumentParser()
    p.add_argument("ziel", type=Path)
    p.add_argument("--vanilla", type=Path, default=SAMPLES)
    a = p.parse_args()
    bp, rp = a.ziel / "bp", a.ziel / "rp"
    read = lambda f: json.loads(f.read_text(encoding="utf-8"))  # noqa: E731
    ctx = Context.__new__(Context)
    items = {read(f)["minecraft:item"]["description"]["identifier"]: read(f)["minecraft:item"] for f in (bp / "items").rglob("*.json")}
    known = set(items) | set(ctx.blocks)
    vanilla = {x["name"] for x in read(a.vanilla)["data_items"]} | OLD if a.vanilla.is_file() else None
    tags = {t for item in items.values() for t in item["components"].get("minecraft:tags", {}).get("tags", [])}
    wrong, seen, places = Counter(), Counter(), {}

    def item(where: str, name: str) -> None:
        name = name if ":" in name else "minecraft:" + name
        seen["Kennungen"] += 1
        if name.startswith("minecraft:potion_type:"):
            return
        if name not in known if name.startswith(MOD) else vanilla is not None and name not in vanilla:
            wrong[f"{name} gibt es nicht"] += 1
            places.setdefault(f"{name} gibt es nicht", where)

    def ingredient(where: str, value) -> None:
        if isinstance(value, dict) and "tag" in value:
            if value["tag"].startswith(MOD) and value["tag"] not in tags:
                wrong[f"{where}: Merkmal {value['tag']} trägt kein Gegenstand"] += 1
        else:
            item(where, value["item"] if isinstance(value, dict) else value)

    shapes = {}
    for f in (bp / "recipes").rglob("*.json"):
        kind, r = next((k, v) for k, v in read(f).items() if k.startswith("minecraft:"))
        where = f"Rezept {f.stem}"
        used = [*r.get("key", {}).values(), *r.get("ingredients", []), *r.get("unlock", []), *(r[k] for k in ("template", "base", "addition", "input", "reagent", "output") if k in r)]
        result = r.get("result", [])
        for value in used + (result if isinstance(result, list) else [result]):
            ingredient(where, value)
        if "pattern" in r and set("".join(r["pattern"])) - {" "} != set(r["key"]):
            wrong[f"{where}: Muster und Zutaten passen nicht zusammen"] += 1
        if kind == "minecraft:recipe_shaped":
            grid = tuple(tuple(json.dumps(r["key"].get(c)) for c in row) for row in r["pattern"])
            shape = min(grid, tuple(row[::-1] for row in grid))
            if shape in shapes:
                wrong[f"{where}: gleiches Muster wie {shapes[shape]}"] += 1
            shapes[shape] = f.stem
        seen["Rezepte"] += 1

    tables = {"loot_tables/" + f.relative_to(bp / "loot_tables").as_posix() for f in (bp / "loot_tables").rglob("*.json")}

    def pools(where: str, found: list) -> None:
        for pool in found:
            if not pool["entries"]:
                wrong[f"{where}: leerer Griff"] += 1
            for entry in pool["entries"]:
                if entry["type"] == "item":
                    item(where, entry["name"])
                elif "pools" in entry:
                    pools(where, entry["pools"])
                elif entry["type"] == "loot_table" and entry["name"] not in tables and not (a.vanilla.parents[2] / "behavior_pack" / entry["name"]).is_file():
                    wrong[f"{where}: Tabelle {entry['name']} gibt es nicht"] += 1

    for name in tables:
        pools(name, read(bp / name)["pools"])
        seen["Beutetabellen"] += 1

    catalog = bp / "item_catalog/crafting_item_catalog.json"
    if catalog.is_file():
        for category in read(catalog)["minecraft:crafting_items_catalog"]["categories"]:
            for group in category["groups"]:
                for name in [*group["items"], group.get("group_identifier", {}).get("icon")]:
                    if name:
                        item("Kreativ-Gruppe " + group.get("group_identifier", {}).get("name", "?"), name)
    for f in (bp / "scripts/data").glob("recipes_*.js"):
        for name in set(re.findall(r'"((?:minecraft|kingdomsatwar):\w+)"', f.read_text(encoding="utf-8"))) - {f"{MOD}:luck", f"{MOD}:glowing"}:
            if name.split(":")[1] not in {e.split(":")[1] for e in (f"{MOD}:garlic_breath",)}:
                item(f.name, name)

    lang = {code: dict(line.split("=", 1) for line in (rp / f"texts/{code}.lang").read_text(encoding="utf-8").splitlines() if "=" in line) for code in ("de_DE", "en_US")}
    atlas = read(rp / "textures/item_texture.json")["texture_data"]
    pictures = [t for file in ("item_texture", "terrain_texture") if (rp / f"textures/{file}.json").is_file()
                for v in read(rp / f"textures/{file}.json")["texture_data"].values() for t in (v["textures"] if isinstance(v["textures"], list) else [v["textures"]])]
    attachables = [read(f)["minecraft:attachable"]["description"] for f in (rp / "attachables").rglob("*.json")] if (rp / "attachables").is_dir() else []
    pictures += [t for d in attachables for t in d.get("textures", {}).values()]
    for path in {t["path"] if isinstance(t, dict) else t for t in pictures}:
        seen["Bilder"] += 1
        if path.startswith("textures/kaw/") and not any((rp / (path + end)).is_file() for end in (".png", ".tga")):
            wrong[f"Bild {path} fehlt"] += 1
    for name, value in items.items():
        c = value["components"]
        for key in c.get("minecraft:icon", {}).get("textures", {}).values():
            if key not in atlas:
                wrong[f"{name}: Bild {key} ist nicht angemeldet"] += 1
        text = c.get("minecraft:display_name", {}).get("value")
        for code, texts in lang.items():
            if text and text not in texts:
                wrong[f"{name}: Text {text} fehlt ({code})"] += 1
        for repair in c.get("minecraft:repairable", {}).get("repair_items", []):
            for i in repair["items"]:
                if isinstance(i, str):
                    item(name, i)
        if converted := c.get("minecraft:food", {}).get("using_converts_to"):
            item(name, converted)
        seen["Gegenstände"] += 1
    geometry = {g["description"]["identifier"]: {b["name"].lower() for b in g["bones"]} for f in (rp / "models").rglob("*.json") for g in read(f).get("minecraft:geometry", [])
                } if (rp / "models").is_dir() else {}
    controllers = {k: json.dumps(v) for f in (rp / "render_controllers").glob("*.json") for k, v in read(f)["render_controllers"].items()} if (rp / "render_controllers").is_dir() else {}
    animations = {k: v for f in (rp / "animations").glob("*.json") for k, v in read(f)["animations"].items()} if (rp / "animations").is_dir() else {}
    for d in attachables:
        seen["Attachables"] += 1
        if d["identifier"].split(".")[0] not in known and not d["identifier"].startswith("minecraft:"):
            wrong[f"Attachable {d['identifier']}: Gegenstand fehlt"] += 1
        for g in d.get("geometry", {}).values():
            if g.startswith("geometry.kaw") and g not in geometry:
                wrong[f"Attachable {d['identifier']}: Modell {g} fehlt"] += 1
        # Was die Steuerung nennt, muss das Attachable haben; was sich bewegt, muss es im Modell geben
        for name in (n for c in d["render_controllers"] for n in ([c] if isinstance(c, str) else c)):
            if name not in controllers:
                if name.startswith("controller.render.kaw"):
                    wrong[f"Attachable {d['identifier']}: Steuerung {name} fehlt"] += 1
                continue
            for kind, group in (("Material", "materials"), ("Texture", "textures"), ("Geometry", "geometry")):
                for key in set(re.findall(rf"\b{kind}\.(\w+)", controllers[name])):
                    if key not in d[group]:
                        wrong[f"Attachable {d['identifier']}: {kind}.{key} fehlt für {name}"] += 1
        bones = set().union(*(geometry.get(g, set()) for g in d.get("geometry", {}).values()))
        for name in d.get("animations", {}).values():
            if name.startswith("animation.kaw") and (name not in animations or not {b.lower() for b in animations[name]["bones"]} <= bones):
                wrong[f"Attachable {d['identifier']}: Bewegung {name} fehlt oder bewegt fremde Knochen"] += 1
        for entry in d.get("scripts", {}).get("animate", []):
            for key in [entry] if isinstance(entry, str) else entry:
                if key not in d.get("animations", {}):
                    wrong[f"Attachable {d['identifier']}: Bewegung {key} ist nicht benannt"] += 1
    print(", ".join(f"{n} {k}" for k, n in seen.items()))
    for text, n in wrong.most_common(60):
        print(f"FEHLER {text}" + (f" (etwa in {places[text]})" if text in places else "") + (f", {n}×" if n > 1 else ""))
    print(f"{len(wrong)} Fehler")
    return 1 if wrong else 0


if __name__ == "__main__":
    sys.exit(main())
