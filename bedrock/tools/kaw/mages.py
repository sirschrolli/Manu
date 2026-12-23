"""Spiegelbilder der Erzmagier (Teil des Schritts „bosses“): In der Java-Mod sieht jedes aus wie sein Meister, durchscheinend und flackernd. Der Export
kennt nur eines – hier bekommt es die Gestalten aller sechs (Eigenschaft kingdomsatwar:look, 0 bis 5) und keinen eigenen Verstand: Was es tut, sagt ihm
bp/scripts/boss/mages/images.js."""
import json

#: Reihenfolge der Elemente (auch in bp/scripts/boss/mages/common.js)
ELEMENTS = ["fire", "ice", "lightning", "nature", "earth", "water"]
NAME = "mage_image"
LOOK = "query.property('kingdomsatwar:look')"


def change(ctx, pack, path, fn) -> bool:
    file = (ctx.bp if pack == "bp" else ctx.rp) / path
    if not file.is_file():
        return False
    value = json.loads(file.read_text(encoding="utf-8"))
    fn(value)
    ctx.from_base.discard(file)
    file.unlink()
    file.write_text(json.dumps(value, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    return True


def body(data):
    entity = data["minecraft:entity"]
    entity["description"].setdefault("properties", {})["kingdomsatwar:look"] = {"type": "int", "range": [0, len(ELEMENTS) - 1], "default": 0, "client_sync": True}
    c = entity["components"]
    for key in list(c):
        if key.startswith(("minecraft:behavior.", "minecraft:navigation.", "minecraft:movement.", "minecraft:jump.")) or key in ("minecraft:loot", "minecraft:experience_reward", "minecraft:ambient_sound_interval"):
            del c[key]
    c["minecraft:physics"] = {"has_gravity": False}
    c["minecraft:knockback_resistance"] = {"value": 1}
    c.pop("minecraft:pushable_by_entity", None)
    c["minecraft:fire_immune"] = {}


def face(data):
    d = data["minecraft:client_entity"]["description"]
    d["materials"] = {"default": "entity_alphablend"}
    d["textures"] = {e: f"textures/kaw/entity/{e}_mage" for e in ELEMENTS}
    d["geometry"] = {e: f"geometry.kaw.{e}_mage" for e in ELEMENTS}
    d["render_controllers"] = [f"controller.render.kaw.{NAME}"]


def run(ctx) -> None:
    if not change(ctx, "bp", f"entities/{NAME}.json", body) or not change(ctx, "rp", f"entity/{NAME}.entity.json", face):
        ctx.warn("Spiegelbild der Magier: kein umgewandeltes Wesen")
        return
    ctx.write("rp", f"render_controllers/{NAME}.render_controllers.json", {"format_version": "1.8.0", "render_controllers": {f"controller.render.kaw.{NAME}": {
        "arrays": {"textures": {"Array.look": [f"Texture.{e}" for e in ELEMENTS]}, "geometries": {"Array.form": [f"Geometry.{e}" for e in ELEMENTS]}},
        "geometry": f"Array.form[{LOOK}]", "materials": [{"*": "Material.default"}], "textures": [f"Array.look[{LOOK}]"],
        "color": {"r": 1.0, "g": 1.0, "b": 1.0, "a": "math.clamp(query.life_time * 2, 0, 1) * (0.55 + 0.12 * math.sin(query.life_time * 458))"}}}})
