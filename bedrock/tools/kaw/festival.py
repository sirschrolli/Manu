"""Schmuck der Dorffeste als Wesen: der Mast (fünf Zaunpfähle hoch, oben Blütenkranz, Laterne oder Kürbislaterne) und die Kette von Mast zu Mast, die
sich nach der Eigenschaft `kingdomsatwar:span` (Blöcke) spannt und durchhängt, mit Wimpeln in den Farben des Fests; zum Lichterfest leuchten Lichter daran.
Baukasten für events.py."""
import re

import numpy as np
from PIL import Image, ImageDraw

from .common import MOD, ROOT

SOURCE = ROOT / "src/main/java/io/github/sirschrolli/kingdomsatwar/festival/Festival.java"
PENNANTS, STRINGS = 10, 12
LIGHTS = [0xFFE9A8, 0xFF5A4A, 0x7CFF8A, 0xFFC640, 0x7AB8FF]


def rgb(value):
    return value >> 16 & 255, value >> 8 & 255, value & 255


def festivals():
    text = SOURCE.read_text(encoding="utf-8")
    found = []
    for m in re.finditer(r'^ {4}[A-Z]+\(Season\.(\w+), "(\w+)", ChatFormatting\.(\w+), new int\[\] \{([^}]*)\}, 0x([0-9A-F]{6})\)', text, re.M):
        found.append({"season": m[1].lower(), "id": m[2], "colors": [int(c, 16) for c in re.findall(r"0x([0-9A-F]{6})", m[4])], "string": int(m[5], 16)})
    assert len(found) == 4, f"{len(found)} Feste gelesen statt 4"
    return found


def garland_texture(ctx, entry):
    """128×32: oben zehn Wimpel zu 12×15, darunter die Schnur und die Lichter."""
    pattern = Image.open(ctx.source(f"assets/{MOD}/textures/entity/festival/garland.png")).convert("RGBA").crop((0, 0, 16, 15))
    out = Image.new("RGBA", (192, 32))
    for i in range(PENNANTS):
        tint = np.array([*rgb(entry["colors"][i % len(entry["colors"])]), 255]) / 255
        part = np.asarray(pattern, float) * tint
        out.paste(Image.fromarray(part.round().astype(np.uint8), "RGBA"), (i * 16, 0))
    draw = ImageDraw.Draw(out)
    draw.rectangle((0, 20, 63, 23), fill=(*rgb(entry["string"]), 255))
    for i in range(PENNANTS + 1):
        draw.rectangle((i * 8, 24, i * 8 + 7, 31), fill=(*rgb(LIGHTS[i % len(LIGHTS)]), 255))
        draw.rectangle((i * 8 + 1, 25, i * 8 + 3, 27), fill=(255, 255, 244, 255))
    return out


def face(u, v, w, h):
    return {"uv": [u, v], "uv_size": [w, h]}


def box(origin, size, faces):
    return {"origin": origin, "size": size, "uv": faces}


def garland(ctx):
    bones = [{"name": "kette", "pivot": [0, 0, 0]}]
    moves = {}
    # Weite, Durchhang und Zahl der Wimpel fragt die Girlande je Bild einmal (`once`), nicht in jeder ihrer 33 Fahnen und Lampen
    span, sag, count = "variable.span", "variable.sag", "variable.pennants"
    once = [f"{span} = query.property('kingdomsatwar:span');", f"{sag} = 0.25 + {span} * 0.08;", f"{count} = math.min({PENNANTS}, math.max(1, math.floor(({span} - 0.3) / 0.6)));"]

    def hang(share):
        # wo die Kette bei diesem Anteil hängt und wie steil sie dort ist
        return ([f"(({share}) - 0.5) * {span} * 16.0", f"-{sag} * 64.0 * ({share}) * (1.0 - ({share}))", 0], f"math.atan2({sag} * 4.0 * (1.0 - 2.0 * ({share})), {span})")

    for i in range(STRINGS):
        at, slope = hang((i + 0.5) / STRINGS)
        bones.append({"name": f"s{i}", "parent": "kette", "pivot": [0, 0, 0], "cubes": [box([-8, -0.4, -0.4], [16, 0.8, 0.8], {side: face(0, 20, 16, 1) for side in ("north", "south", "up", "down")})]})
        moves[f"s{i}"] = {"position": at, "rotation": [0, 0, slope], "scale": [f"{span} / {STRINGS} * 1.04", 1, 1]}
    for k in range(1, PENNANTS + 1):
        at, slope = hang(f"{k} / ({count} + 1)")
        bones.append({"name": f"p{k}", "parent": "kette", "pivot": [0, 0, 0], "cubes": [box([-3.5, -9.2, 0], [7, 9.2, 0], {"north": face(16 * (k - 1), 0, 16, 15), "south": face(16 * k, 0, -16, 15)})]})
        moves[f"p{k}"] = {"position": at, "rotation": [f"math.sin(query.life_time * 126.0 + {k * 52}) * 7.0 + math.sin(query.life_time * 47.0 + {k * 31}) * 4.0", 0, slope]}
    for k in range(PENNANTS + 1):
        at, _ = hang(f"{k + 0.5} / ({count} + 1)")
        side = face(8 * k, 24, 8, 8)
        bones.append({"name": f"l{k}", "parent": "kette", "pivot": [0, 0, 0], "cubes": [box([-1.1, -2.4, -1.1], [2.2, 2.2, 2.2], {s: side for s in ("north", "south", "east", "west", "up", "down")})]})
        moves[f"l{k}"] = {"position": at}
    ctx.write("rp", "models/entity/festival_garland.geo.json", {"format_version": "1.16.0", "minecraft:geometry": [{
        "description": {"identifier": "geometry.kaw.festival_garland", "texture_width": 192, "texture_height": 32, "visible_bounds_width": 12, "visible_bounds_height": 5, "visible_bounds_offset": [0, 0, 0]}, "bones": bones}]})
    ctx.write("rp", "animations/festival_garland.animation.json", {"format_version": "1.8.0", "animations": {"animation.kaw.festival_garland.hang": {"loop": True, "bones": moves}}})
    parts = lambda mark, extra="": [{f"{mark}{k}": f"{k} {'<=' if mark == 'p' else '<='} {count}{extra}"} for k in (range(1, PENNANTS + 1) if mark == "p" else range(PENNANTS + 1))]
    lights = "query.property('kingdomsatwar:festival') == 3"
    pictures = "Array.feste[query.property('kingdomsatwar:festival')]"
    array = {"textures": {"Array.feste": [f"Texture.{f['id']}" for f in festivals()]}}
    ctx.write("rp", "render_controllers/festival_garland.render_controllers.json", {"format_version": "1.8.0", "render_controllers": {
        "controller.render.kaw.festival_garland.wimpel": {"arrays": array, "geometry": "Geometry.default", "materials": [{"*": "Material.default"}], "textures": [pictures],
                                                          "part_visibility": [{"*": True}, {"l*": False}, *parts("p")]},
        "controller.render.kaw.festival_garland.licht": {"arrays": array, "geometry": "Geometry.default", "materials": [{"*": "Material.default"}], "textures": [pictures], "ignore_lighting": True,
                                                         "part_visibility": [{"*": False}, *parts("l", f" && {lights}")]}}})
    for entry in festivals():
        save(ctx, f"entity/festival/garland_{entry['id']}", garland_texture(ctx, entry))
    ctx.write("rp", "entity/festival_garland.entity.json", client("festival_garland", {f["id"]: f"textures/kaw/entity/festival/garland_{f['id']}" for f in festivals()}, ["wimpel", "licht"], "hang", once))


def save(ctx, path, image):
    target = ctx.rp / f"textures/kaw/{path}.png"
    ctx._make_room(target)
    target.parent.mkdir(parents=True, exist_ok=True)
    image.save(target, optimize=True)


def client(name, textures, controllers, animation=None, first=()):
    return {"format_version": "1.10.0", "minecraft:client_entity": {"description": {
        "identifier": f"{MOD}:{name}", "min_engine_version": "1.26.0", "materials": {"default": "entity_alphatest"}, "textures": textures, "geometry": {"default": f"geometry.kaw.{name}"},
        **({"animations": {animation: f"animation.kaw.{name}.{animation}"}, "scripts": {**({"pre_animation": list(first)} if first else {}), "animate": [animation]}} if animation else {}),
        "render_controllers": [f"controller.render.kaw.{name}.{c}" for c in controllers]}}}


# ------------------------------------------------------------------------------------------------ Der Mast
def pole_texture():
    """64×64, selbst gezeichnet: Holz, Blütenkranz, Laterne, Kürbislaterne (je 16×16)."""
    rng = np.random.default_rng(17)
    out = np.zeros((64, 64, 4), np.uint8)

    def fill(x, y, w, h, tone, spread=10):
        jitter = rng.integers(-spread, spread + 1, (h, w, 1))
        out[y:y + h, x:x + w, :3] = np.clip(np.array(tone) + jitter, 0, 255)
        out[y:y + h, x:x + w, 3] = 255

    # Holz: dunkle Fichte mit Maserung
    fill(0, 0, 16, 16, (106, 78, 46), 7)
    for y in (3, 7, 11, 15):
        fill(0, y, 16, 1, (82, 58, 33), 5)
    # Kranz: Laub mit rosa, weißen und gelben Blüten
    fill(16, 0, 16, 16, (74, 122, 48), 20)
    for x, y in ((2, 3), (7, 1), (12, 4), (4, 9), (10, 10), (14, 13), (1, 14), (7, 6)):
        tone = [(236, 122, 178), (250, 244, 246), (250, 212, 90)][(x + y) % 3]
        out[y:y + 2, 16 + x:min(32, 16 + x + 2), :3] = tone
    # Laterne: Eisenrahmen, dahinter Licht
    fill(32, 0, 16, 16, (255, 206, 112), 12)
    fill(36, 5, 8, 7, (255, 240, 190), 6)
    for x, y, w, h in ((32, 0, 16, 2), (32, 14, 16, 2), (32, 0, 2, 16), (46, 0, 2, 16), (39, 0, 2, 16)):
        fill(x, y, w, h, (62, 66, 80), 6)
    fill(48, 0, 16, 16, (70, 74, 90), 8)
    # Kürbis: Seite, Oberseite, Gesicht
    for x in range(0, 16):
        fill(x, 16, 1, 16, (222, 128, 34) if x % 4 else (188, 98, 22), 8)
    fill(16, 16, 16, 16, (206, 116, 30), 8)
    fill(22, 22, 4, 4, (104, 120, 44), 8)
    out[16:32, 32:48] = out[16:32, 0:16]
    glow = (255, 226, 120)
    for x, y, w, h in ((3, 4, 3, 1), (3, 5, 4, 1), (4, 6, 2, 1), (10, 4, 3, 1), (9, 5, 4, 1), (10, 6, 2, 1), (3, 9, 10, 1), (2, 10, 4, 1), (7, 10, 2, 1), (10, 10, 4, 1), (3, 11, 10, 1), (5, 12, 2, 1), (9, 12, 2, 1)):
        out[16 + y:16 + y + h, 32 + x:32 + x + w, :3] = glow
    return Image.fromarray(out, "RGBA")


def pole(ctx):
    wood = {side: face(0, 0, 4, 16) for side in ("north", "south", "east", "west")} | {"up": face(0, 0, 4, 4), "down": face(0, 0, 4, 4)}
    posts = [box([-2, 16 * h, -2], [4, 16, 4], wood) for h in range(5)]
    leaf = {s: face(16, 0, 16, 5) for s in ("north", "south", "east", "west")} | {"up": face(16, 0, 16, 16), "down": face(16, 0, 16, 16)}
    bud = {s: face(16, 2, 6, 6) for s in ("north", "south", "east", "west", "up", "down")}
    wreath = [box([-7, 78, -7], [14, 5, 14], leaf), box([-4.5, 83, -4.5], [9, 3.5, 9], leaf), box([-1.5, 86.5, -1.5], [3, 3, 3], bud)]
    lamp = {s: face(32, 0, 16, 16) for s in ("north", "south", "east", "west")} | {"up": face(48, 0, 16, 16), "down": face(48, 0, 16, 16)}
    lantern = [box([-4, 80, -4], [8, 9, 8], lamp), box([-2.5, 89, -2.5], [5, 2, 5], {s: face(48, 0, 16, 16) for s in ("north", "south", "east", "west", "up", "down")})]
    skin = {s: face(0, 16, 16, 16) for s in ("east", "west", "south")} | {"north": face(32, 16, 16, 16), "up": face(16, 16, 16, 16), "down": face(16, 16, 16, 16)}
    pumpkin = [box([-5, 80, -5], [10, 10, 10], skin)]
    ctx.write("rp", "models/entity/festival_pole.geo.json", {"format_version": "1.16.0", "minecraft:geometry": [{
        "description": {"identifier": "geometry.kaw.festival_pole", "texture_width": 64, "texture_height": 64, "visible_bounds_width": 3, "visible_bounds_height": 7, "visible_bounds_offset": [0, 3, 0]},
        "bones": [{"name": "mast", "pivot": [0, 0, 0], "cubes": posts}, {"name": "kranz", "pivot": [0, 78, 0], "cubes": wreath}, {"name": "laterne", "pivot": [0, 80, 0], "cubes": lantern},
                  {"name": "kuerbis", "pivot": [0, 80, 0], "cubes": pumpkin}]}]})
    which = "query.property('kingdomsatwar:festival')"
    ctx.write("rp", "render_controllers/festival_pole.render_controllers.json", {"format_version": "1.8.0", "render_controllers": {
        "controller.render.kaw.festival_pole.mast": {"geometry": "Geometry.default", "materials": [{"*": "Material.default"}], "textures": ["Texture.default"],
                                                     "part_visibility": [{"*": True}, {"kranz": f"{which} == 0"}, {"laterne": False}, {"kuerbis": False}]},
        "controller.render.kaw.festival_pole.licht": {"geometry": "Geometry.default", "materials": [{"*": "Material.default"}], "textures": ["Texture.default"], "ignore_lighting": True,
                                                      "part_visibility": [{"*": False}, {"laterne": f"{which} == 1 || {which} == 3"}, {"kuerbis": f"{which} == 2"}]}}})
    save(ctx, "entity/festival/pole", pole_texture())
    ctx.write("rp", "entity/festival_pole.entity.json", client("festival_pole", {"default": "textures/kaw/entity/festival/pole"}, ["mast", "licht"]))


def server(name, width, height, properties, events=None, **more):
    return {"format_version": "1.26.50", "minecraft:entity": {
        "description": {"identifier": f"{MOD}:{name}", "is_spawnable": False, "is_summonable": True, "properties": properties},
        "components": {"minecraft:type_family": {"family": ["kaw", name, "inanimate"]}, "minecraft:collision_box": {"width": width, "height": height}, "minecraft:health": {"value": 60, "max": 60},
                       "minecraft:damage_sensor": {"triggers": [{"cause": "all", "deals_damage": "no"}]}, "minecraft:physics": {"has_gravity": False, "has_collision": False},
                       "minecraft:fire_immune": {}, "minecraft:persistent": {}, "minecraft:conditional_bandwidth_optimization": {}, **more}, **({"events": events} if events else {})}}


def build(ctx):
    pole(ctx)
    garland(ctx)
    which = {"kingdomsatwar:festival": {"type": "int", "range": [0, 3], "default": 0, "client_sync": True}}
    # ohne diesen Baustein gäbe es am Handy keinen Knopf zum Antippen
    treat = {"interactions": [{"on_interact": {"filters": {"test": "is_family", "subject": "other", "value": "player"}, "event": "kaw:tap", "target": "self"}, "interact_text": "action.kaw.treat"}]}
    ctx.write("bp", "entities/festival_pole.json", server("festival_pole", 0.5, 5.6, which, {"kaw:tap": {}}, **{"minecraft:interact": treat}))
    ctx.write("bp", "entities/festival_garland.json", server("festival_garland", 0.1, 0.1, which | {"kingdomsatwar:span": {"type": "float", "range": [1.0, 12.0], "default": 5.0, "client_sync": True}}))
    return festivals()
