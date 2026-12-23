"""Requisiten der Bosse der Welten (bp/scripts/boss/welten/props.js führt sie): Zylinder, Schwerter, Riesenkarten, Lichtkegel, Glieder …

- PUPPETS: umgewandelte Wesen der Java-Mod, die nur ein Script bewegt – ohne Verstand, Schwere und Stoß, nie gespeichert. Dazu, wie sie sich im Client
  regen (dort zeichnete die Java-Mod sie von Hand).
- THINGS: eigene Requisiten, hier gebaut und gemalt.
Was sie gerade tun, sagt die Eigenschaft kingdomsatwar:stage (0, 1, 2 …)."""
import json

import numpy as np
from PIL import Image

STAGE = "query.property('kingdomsatwar:stage')"
LOOK = "query.property('kingdomsatwar:look')"
#: Neigung und Richtung: Die Spitze (−z) folgt dem Blick des Wesens
PITCH = ["query.target_x_rotation", 0, 0]
GROW = "math.min(1, query.life_time * 5)"
ENGINE = "1.26.0"

#: Name -> Abschnitte (stages), Maßstab (scale), Bewegungen {Name: (Bedingung, Knochen)}, Größe des Trefferkastens (size)
PUPPETS = {
    # MissMystik
    "magic_hat": {"stages": 2, "scale": "1.3", "moves": {
        "flug": (f"{STAGE} == 0", {"root": {"rotation": ["query.life_time * -640", 0, 0]}}),
        "sog": (f"{STAGE} == 1", {"root": {"rotation": [180, "query.anim_time * query.anim_time * 420", 0], "scale": "1 + math.min(0.9, query.anim_time * 0.36) + (query.anim_time > 2.3 ? 0.35 : 0)"}})}},
    "magic_sword": {"stages": 1, "scale": f"1.6 * {GROW}", "moves": {
        "ziel": ("1", {"root": {"rotation": ["query.target_x_rotation + math.sin(query.life_time * 1500) * 2", 0, "query.life_time < 1.2 ? math.sin(query.life_time * 900) * 6 : 0"]}})}},
    "light_dove": {"stages": 1, "scale": f"1.25 * {GROW}", "size": [0.5, 0.5], "moves": {
        "flug": ("1", {"root": {"rotation": PITCH, "position": [0, "math.sin(query.life_time * 1300) * -0.8", 0]}, "left_wing": {"rotation": [0, 0, "math.sin(query.life_time * 1300) * 42"]},
                       "right_wing": {"rotation": [0, 0, "math.sin(query.life_time * 1300) * -42"]}, "tail": {"rotation": ["math.sin(query.life_time * 650) * 8", 0, 0]}})}},
    "mystik_image": {"stages": 1},
}
#: Geschosse der Java-Mod, die sich im Flug drehen: Name -> Knochen
SPIN = {"magic_card": {"root": {"rotation": [0, "query.life_time * 1100", 0]}}}


def puppet(name, size, stages=1, look=0, properties=None) -> dict:
    """Der Körper einer Requisite: treffbar, aber ohne Schwere, Stoß und Verstand."""
    own = dict(properties or {})
    if stages > 1:
        own["kingdomsatwar:stage"] = {"type": "int", "range": [0, stages - 1], "default": 0, "client_sync": True}
    if look > 1:
        own["kingdomsatwar:look"] = {"type": "int", "range": [0, look - 1], "default": 0, "client_sync": True}
    return {"format_version": "1.26.50", "minecraft:entity": {
        "description": {"identifier": f"kingdomsatwar:{name}", "is_spawnable": False, "is_summonable": True, **({"properties": own} if own else {})},
        "components": {
            "minecraft:type_family": {"family": ["kaw", name, "inanimate", "kaw_prop"]},
            "minecraft:collision_box": {"width": size[0], "height": size[1]},
            "minecraft:health": {"value": 60, "max": 60},
            "minecraft:knockback_resistance": {"value": 1},
            "minecraft:physics": {"has_gravity": False, "has_collision": False},
            "minecraft:damage_sensor": {"triggers": [{"cause": cause, "deals_damage": "no"} for cause in ("fall", "suffocation", "drowning", "fly_into_wall", "lava", "fire", "fire_tick", "void")]},
            "minecraft:fire_immune": {},
            "minecraft:breathable": {"breathes_water": True, "breathes_lava": True, "breathes_solids": True, "total_supply": 15, "suffocate_time": 0},
            "minecraft:transient": {},
        }}}


# ---------------------------------------------------------------------------------------------------------------- eigene Requisiten
def quad(origin, size, uv, faces):
    """Eine Fläche oder ein Quader; `uv`: [links, oben, breit, hoch] im Bild, für alle genannten Seiten dasselbe."""
    return {"origin": origin, "size": size, "uv": {f: {"uv": uv[:2], "uv_size": uv[2:]} for f in faces}}


ALL = ("north", "south", "east", "west", "up", "down")


def bone(name, cubes, pivot=(0, 0, 0), parent=None, rotation=None):
    return {"name": name, "pivot": list(pivot), **({"parent": parent} if parent else {}), **({"rotation": list(rotation)} if rotation else {}), "cubes": cubes}


def frame(half, height, thick, uv):
    """Die zwölf Kanten einer Kiste aus Licht (in Pixeln, Mitte am Boden)."""
    t, cubes = thick, []
    for x in (-half, half):
        for z in (-half, half):
            cubes.append(quad([x - t / 2, 0, z - t / 2], [t, height, t], uv, ALL))
    for y in (0, height):
        for s in (-half, half):
            cubes.append(quad([-half, y - t / 2, s - t / 2], [half * 2, t, t], uv, ALL))
            cubes.append(quad([s - t / 2, y - t / 2, -half], [t, t, half * 2], uv, ALL))
    return cubes


def cone(low, high, height, uv, blades=4):
    """Lichtkegel: gekreuzte Flächen, die unten breit und oben schmal gemalt sind (die Form steckt im Bild)."""
    return [bone(f"blatt{i}", [quad([-low, 0, 0], [low * 2, height, 0], uv, ("north", "south"))], (0, 0, 0), "root", (0, 180 * i / blades, 0)) for i in range(blades)]


def beam_image(low, high):
    """Weiches Licht, das von oben (schmal) nach unten (breit) fällt: 64 × 128 Pixel."""
    w, h = 64, 128
    y, x = np.mgrid[0:h, 0:w]
    f = (y + 0.5) / h                                       # 0 oben … 1 unten
    half = high + (low - high) * f
    off = np.abs(x + 0.5 - w / 2) / (w / 2) * low / half
    a = np.clip(1 - off, 0, 1) ** 1.3 * (0.30 + 0.35 * f) * np.clip((1 - f) * 30, 0, 1) * np.clip(f * 6, 0, 1)
    out = np.zeros((h, w, 4), np.uint8)
    out[..., 0], out[..., 1], out[..., 2] = 255, 244, 208
    out[..., 3] = np.clip(a * 255, 0, 255)
    return Image.fromarray(out)


def plain(*colors, size=16):
    """Ein Bild aus einfarbigen Streifen (je 4 Pixel hoch)."""
    image = Image.new("RGBA", (size, size), colors[0])
    for i, color in enumerate(colors):
        image.paste(color, (0, i * 4, size, i * 4 + 4))
    return image


CARDS = ["textures/kaw/entity/magic_card", "textures/kaw/entity/magic_card_s2", "textures/kaw/entity/magic_card_s3", "textures/kaw/entity/magic_card_s4"]
#: Name -> size (Trefferkasten), stages, look (Gestalten), parts [(Modell, Bilder oder Bild je Gestalt, Auswahl)], images {Name: Bild}, moves, scale, material
THINGS = {
    # MissMystik: „Zieh eine Karte!“ – erst der Rücken, dann dreht sie sich um (stage 1)
    "schaukarte": {
        "size": [1.6, 2.4], "stages": 2, "look": 4, "material": "entity_alphatest", "sheet": [32, 48],
        "parts": [("vorn", [bone("root", []), bone("dreh", [quad([-14, 0, -0.2], [28, 42, 0], [0, 0, 32, 48], ("north",))], (0, 21, 0), "root")], CARDS, LOOK),
                  ("hinten", [bone("root", []), bone("dreh", [quad([-14, 0, 0.2], [28, 42, 0], [0, 0, 32, 48], ("south",))], (0, 21, 0), "root")], ["textures/kaw/entity/magic_card_s1"], None)],
        "scale": GROW, "before": [f"variable.wende = math.clamp(variable.wende + ({STAGE} > 0 ? query.delta_time * 3.4 : 0), 0, 1);"], "first": ["variable.wende = 0;"],
        "moves": {"schweben": ("1", {"dreh": {"rotation": ["math.sin(query.life_time * 90) * 3", "180 - 180 * variable.wende", 0], "position": [0, "math.sin(query.life_time * 140) * 1.4", 0]}})}},
    # MissMystik: Schwerterkiste – violett, kurz vor dem Stoß golden (stage 1)
    "lichtkiste": {
        "size": [0.2, 0.2], "stages": 2, "material": "entity_alphablend", "sheet": [16, 16], "wide": [6, 5],
        "parts": [("kiste", [bone("root", frame(26, 48, 1.4, [1, 1, 2, 2]))], ["@violett", "@gold"], STAGE)],
        "images": {"violett": lambda: plain((206, 140, 255, 225)), "gold": lambda: plain((255, 220, 110, 240))}, "scale": GROW,
        "moves": {"atmen": ("1", {"root": {"scale": "1 + math.sin(query.life_time * 500) * 0.012"}})}},
    # MissMystik: Rampenlicht
    "lichtkegel": {
        "size": [0.2, 0.2], "stages": 2, "material": "entity_alphablend", "sheet": [64, 128], "wide": [6, 28],
        "parts": [("kegel", [bone("root", []), *cone(32, 6, 220, [0, 0, 64, 128])], ["@licht"], None)],
        "images": {"licht": lambda: beam_image(1.0, 0.18)}, "scale": "1",
        "moves": {"drehen": ("1", {"root": {"rotation": [0, "query.life_time * 40", 0], "scale": ["math.min(1, query.life_time * 3)", 1, "math.min(1, query.life_time * 3)"]}})}},
}


def geometry(name, spec) -> dict:
    wide = spec.get("wide", [spec["size"][0] + 1.5, spec["size"][1] + 1.5])
    return {"format_version": "1.12.0", "minecraft:geometry": [{"description": {
        "identifier": f"geometry.kaw.{name}.{part}", "texture_width": spec["sheet"][0], "texture_height": spec["sheet"][1],
        "visible_bounds_width": wide[0], "visible_bounds_height": wide[1], "visible_bounds_offset": [0, wide[1] / 2, 0]}, "bones": bones} for part, bones, _, _ in spec["parts"]]}


def client(name, spec) -> dict:
    textures, controllers = {}, []
    for part, _, images, _ in spec["parts"]:
        for i, image in enumerate(images):
            textures[f"{part}{i}"] = f"textures/kaw/entity/{name}_{image[1:]}" if image.startswith("@") else image
        controllers.append(f"controller.render.kaw.{name}.{part}")
    scripts = {"scale": spec.get("scale", "1"), "animate": [{move: when} if when != "1" else move for move, (when, _) in spec.get("moves", {}).items()]}
    if spec.get("first"):
        scripts["initialize"] = spec["first"]
    if spec.get("before"):
        scripts["pre_animation"] = spec["before"]
    return {"format_version": "1.10.0", "minecraft:client_entity": {"description": {
        "identifier": f"kingdomsatwar:{name}", "min_engine_version": ENGINE, "materials": {"default": spec["material"]}, "textures": textures,
        "geometry": {part: f"geometry.kaw.{name}.{part}" for part, *_ in spec["parts"]}, "animations": {move: f"animation.kaw.{name}.{move}" for move in spec.get("moves", {})},
        "scripts": scripts, "render_controllers": controllers}}}


def controllers(name, spec) -> dict:
    found = {}
    for part, _, images, choose in spec["parts"]:
        many = len(images) > 1
        found[f"controller.render.kaw.{name}.{part}"] = {
            **({"arrays": {"textures": {"Array.bild": [f"Texture.{part}{i}" for i in range(len(images))]}}} if many else {}),
            "geometry": f"Geometry.{part}", "materials": [{"*": "Material.default"}], "textures": [f"Array.bild[{choose}]" if many else f"Texture.{part}0"], "ignore_lighting": True}
    return {"format_version": "1.8.0", "render_controllers": found}


def movements(name, moves) -> dict:
    return {"format_version": "1.8.0", "animations": {f"animation.kaw.{name}.{move}": {"loop": True, "bones": bones} for move, (_, bones) in moves.items()}}


def run(ctx):
    def change(pack, path, fn):
        file = (ctx.bp if pack == "bp" else ctx.rp) / path
        value = json.loads(file.read_text(encoding="utf-8")) if file.is_file() else None
        if value is None:
            ctx.warn(f"welten: {path} fehlt")
            return
        value = fn(value) or value
        ctx.write(pack, path, value) if file in ctx.from_base else file.write_text(json.dumps(value, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")

    for name, spec in PUPPETS.items():
        def body(data, spec=spec, name=name):
            old = data["minecraft:entity"]
            box = old["components"]["minecraft:collision_box"]
            keep = {k: v for k, v in old["description"].get("properties", {}).items() if k in ("kingdomsatwar:look", "kingdomsatwar:poses")}
            return puppet(name, spec.get("size", [box["width"], box["height"]]), spec.get("stages", 1), 0, keep)
        change("bp", f"entities/{name}.json", body)
        moves = spec.get("moves")
        if not moves:
            continue

        def face(data, spec=spec, name=name, moves=moves):
            description = data["minecraft:client_entity"]["description"]
            scripts = description.setdefault("scripts", {})
            if "scale" in spec:
                scripts["scale"] = spec["scale"]
            description.setdefault("animations", {}).update({f"w_{move}": f"animation.kaw.{name}.w_{move}" for move in moves})
            scripts.setdefault("animate", []).extend({f"w_{move}": when} if when != "1" else f"w_{move}" for move, (when, _) in moves.items())
        change("rp", f"entity/{name}.entity.json", face)
        ctx.write("rp", f"animations/{name}.welten.animation.json", movements(name, {f"w_{move}": value for move, value in moves.items()}))
    for name, bones in SPIN.items():
        def whirl(data, name=name):
            description = data["minecraft:client_entity"]["description"]
            description.setdefault("animations", {})["w_flug"] = f"animation.kaw.{name}.w_flug"
            description.setdefault("scripts", {}).setdefault("animate", []).append("w_flug")
        change("rp", f"entity/{name}.entity.json", whirl)
        ctx.write("rp", f"animations/{name}.welten.animation.json", movements(name, {"w_flug": ("1", bones)}))
    for name, spec in THINGS.items():
        ctx.write("bp", f"entities/{name}.json", puppet(name, spec["size"], spec.get("stages", 1), spec.get("look", 0)))
        ctx.write("rp", f"models/entity/{name}.geo.json", geometry(name, spec))
        ctx.write("rp", f"entity/{name}.entity.json", client(name, spec))
        ctx.write("rp", f"render_controllers/{name}.render_controllers.json", controllers(name, spec))
        if spec.get("moves"):
            ctx.write("rp", f"animations/{name}.animation.json", movements(name, spec["moves"]))
        for image, draw in spec.get("images", {}).items():
            file = ctx.rp / f"textures/kaw/entity/{name}_{image}.png"
            ctx._make_room(file)
            file.parent.mkdir(parents=True, exist_ok=True)
            draw().save(file, optimize=True)
    ctx.report(f"{len(PUPPETS) + len(THINGS)} Requisiten der Weltenbosse")
