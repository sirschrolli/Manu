"""Bogen und Armbrust in der Hand unserer Schützen: Die Sehne spannt sich, der Bolzen liegt auf (Java: assets/minecraft/items/bow.json und crossbow.json).

Sie schießen per Script, das Spiel merkt davon nichts: Sein eigenes Anbauteil richtet sich danach, ob jemand den Gegenstand benutzt, und zeigte ihre Waffe darum immer in
Ruhe. Für sie gilt ein zweites, mit denselben Modellen und Bildern (nur beim Namen genannt, sie gehören dem Spiel), das nach ihren Händen geht: `kingdomsatwar:hands` bei den
Kämpfern (2 Bogen gespannt, 3 Armbrust wird gespannt, 4 geladen und angelegt), die Haltung „aim“ beim Zentauren. Gibt man einem Soldaten einen unserer eigenen Bögen, gilt
dasselbe (equipment.py, `drawn`)."""
import json

from .entity_waves import DRAWS
from .equipment import HANDS

STEP = 54
#: Stufen beim Spannen: Name des Modells und Bilds, ab welcher Sekunde
BENT = {"bow": (("bow_pulling_0", 0), ("bow_pulling_1", 0.65), ("bow_pulling_2", 0.9)),
        "crossbow": (("crossbow_pulling_0", 0), ("crossbow_pulling_1", 0.725), ("crossbow_pulling_2", 1.25))}


def carriers(ctx, weapon) -> list:
    """Wer diese Waffe zur Ausrüstung hat und uns sagt, was seine Hände tun."""
    out = []
    for file in sorted((ctx.bp / "entities").glob("*.json")):
        entity = json.loads(file.read_text(encoding="utf-8"))["minecraft:entity"]
        table = ctx.bp / entity["components"].get("minecraft:equipment", {}).get("table", "-")
        if "kingdomsatwar:hands" in entity["description"].get("properties", {}) and table.is_file() and f'"minecraft:{weapon}"' in table.read_text(encoding="utf-8"):
            out.append(file.stem)
    return out


def weapon(ctx, name, label, owners, draws, loaded=None) -> None:
    """Ein Anbauteil für `owners`: `draws` sagt, ob gespannt wird, `loaded`, ob der Bolzen aufliegt (Molang)."""
    frames = [f"{name}_standby", *(frame for frame, _ in BENT[name]), *([f"{name}_arrow"] if loaded else [])]
    keys = ["default", *frames[1:]]
    _, (_, half), (_, full) = BENT[name]
    stage = f"variable.zug <= 0 ? 0 : (variable.zug < {half} ? 1 : (variable.zug < {full} ? 2 : 3))"
    ctx.write("rp", f"attachables/minecraft/{name}_{label}.json", {"format_version": "1.10.0", "minecraft:attachable": {"description": {
        "identifier": f"minecraft:{name}.{label}", "item": {f"minecraft:{name}": " || ".join(f"query.owner_identifier == 'kingdomsatwar:{owner}'" for owner in owners)},
        "materials": {"default": "entity_alphatest", "enchanted": "entity_alphatest_glint"},
        "textures": {**{key: f"textures/items/{frame}" for key, frame in zip(keys, frames)}, "enchanted": "textures/misc/enchanted_item_glint"},
        "geometry": {key: f"geometry.{frame}" for key, frame in zip(keys, frames)}, "animations": {"wield": f"animation.{name}.wield"},
        "scripts": {"initialize": ["variable.zug = 0;", "variable.bild = 0;"], "animate": ["wield"], "pre_animation": [
            f"variable.zug = {draws} ? variable.zug + query.delta_time : 0;", f"variable.bild = {f'{loaded} ? 4 : ({stage})' if loaded else stage};"]},
        "render_controllers": [f"controller.render.kaw.{name}_{label}"]}}})
    ctx.write("rp", f"render_controllers/kaw_{name}_{label}.render_controllers.json", {"format_version": "1.10.0", "render_controllers": {f"controller.render.kaw.{name}_{label}": {
        "arrays": {"textures": {"Array.looks": [f"Texture.{key}" for key in keys]}, "geometries": {"Array.shapes": [f"Geometry.{key}" for key in keys]}},
        "geometry": "Array.shapes[variable.bild]", "materials": [{"*": "variable.is_enchanted ? Material.enchanted : Material.default"}],
        "textures": ["Array.looks[variable.bild]", "Texture.enchanted"]}}})


def run(ctx) -> None:
    archers, crossbowmen = carriers(ctx, "bow"), carriers(ctx, "crossbow")
    weapon(ctx, "bow", "soldier", archers, f"{HANDS} == 2")
    weapon(ctx, "crossbow", "soldier", crossbowmen, f"{HANDS} == 3", f"{HANDS} == 4")
    weapon(ctx, "bow", "centaur", ["centaur"], f"(query.has_property('kingdomsatwar:poses') ? {DRAWS} : 0.0)")
    # (der Illusionist zielt mit den Künsten des Spiels; wann genau er spannt, sagt es nicht)
    weapon(ctx, "bow", "illusioner", ["illusioner"], "query.has_target")
    ctx.report(f"{len(archers) + len(crossbowmen) + 2} Schützen spannen sichtbar")
