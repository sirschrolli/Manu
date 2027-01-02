"""Was auf der Theke des Marktstands liegt (in Java client/renderer/MarketStallRenderer): die sechs ersten Waren, jede mit ihrem eigenen Bild, große Stapel als Häufchen, Blöcke
stehend, dazu ein Türmchen aus der größten Münze der Kasse. Ein Block kennt nur ein paar Zustände, der Markt aber vierhundert Waren – darum trägt sie ein unsichtbares Wesen
(kingdomsatwar:market_goods), das in der Theke steht: sechs Eigenschaften sagen, was auf welchem Platz liegt, je Platz zeichnet ein eigener Render-Controller mit der Liste
aller Bilder. Bilder von Minecraft werden nur genannt, nicht mitgeliefert.
Schreibt scripts/data/town_shelf.js: Ware -> Zahl für die Eigenschaft (dazu kommt, wie viele Lagen es sind)."""
from __future__ import annotations

import json
import re

from .common import MOD
from .town import PLACES

STEP = 56          # nach den Bildern der Gegenstände (icons.py)
NAME = "market_goods"
COINS = ("bronze_coin", "silver_coin", "gold_coin")
#: Die Tischplatte, eine liegende Ware (0,3 Blöcke breit), ein stehender Block (0,15 Blöcke) und eine Münze – in Bildpunkten
TOP, FLAT, CUBE, COIN = 12.5, 4.8, 2.4, 2.9


def table(ctx, file: str, name: str) -> dict:
    """Eine Tafel aus einer erzeugten Datei der Scripts."""
    text = (ctx.bp / f"scripts/data/{file}.js").read_text(encoding="utf-8")
    return json.loads(re.search(rf"^export const {name} = (\{{.*\}});$", text, re.M)[1])


def pictures(ctx) -> dict:
    """Ware -> Bild (ohne Endung), wie core/icons.js es findet; was keins hat, fehlt."""
    ours, theirs, found = table(ctx, "icons", "ICONS"), table(ctx, "town_goods", "ICONS"), {}
    for ware in table(ctx, "town_goods", "MARKET"):
        space, name = ware.split(":")
        if space == MOD:
            other = ours.get(name, name)
            path = other[1:] if other.startswith("/") else f"textures/kaw/item/{other}"
            if path.startswith("textures/kaw/") and not any((ctx.rp / f"{path}{end}").is_file() for end in (".png", ".tga")):
                continue
        elif name in theirs:
            path = f"textures/{theirs[name]}"
        else:
            continue
        found[ware] = path
    return found


def quad(x: float, y: float, z: float, wide: float, turn: float) -> list:
    """Ein liegendes Bild; drei dicht übereinander, dann hat es eine Dicke."""
    return [{"origin": [round(x - wide / 2, 3), round(y + lift, 3), round(z - wide / 2, 3)], "size": [wide, 0, wide], "pivot": [round(x, 3), round(y, 3), round(z, 3)], "rotation": [0, round(turn, 1), 0],
             "uv": {"up": {"uv": [0, 0], "uv_size": [16, 16]}}} for lift in (0, 0.13, 0.26)]


def geometry() -> dict:
    bones = []
    for i, (left, front, _) in enumerate(PLACES):
        x, z = 8 - left, front - 8
        faces = {side: {"uv": [0, 0], "uv_size": [16, 16]} for side in ("north", "south", "east", "west", "up", "down")}
        bones.append({"name": f"cube{i}", "pivot": [0, 0, 0], "cubes": [{"origin": [round(x - CUBE / 2, 3), TOP, round(z - CUBE / 2, 3)], "size": [CUBE] * 3, "pivot": [x, TOP, z], "rotation": [0, i * 37 % 30 - 15, 0], "uv": faces}]})
        for layer in range(3):
            bones.append({"name": f"flat{i}_{layer}", "pivot": [0, 0, 0], "cubes": quad(x - layer * 0.32, TOP + 0.06 + layer * 0.42 + i * 0.012, z - layer * 0.24, FLAT, i * 37 % 40 - 20 + layer * 23)})
    for layer in range(4):
        bones.append({"name": f"coin{layer}", "pivot": [0, 0, 0], "cubes": quad(8 - 13.3 - layer % 2 * 0.16, TOP + 0.05 + layer * 0.3, 8.2 - 8, COIN, layer * 41)})
    return {"format_version": "1.12.0", "minecraft:geometry": [{"description": {"identifier": f"geometry.kaw.{NAME}", "texture_width": 16, "texture_height": 16, "visible_bounds_width": 2,
                                                                                "visible_bounds_height": 2, "visible_bounds_offset": [0, 0.8, 0]}, "bones": bones}]}


def run(ctx) -> None:
    if not (ctx.bp / "scripts/data/town_goods.js").is_file() or not (ctx.bp / "scripts/data/icons.js").is_file():
        return
    images = pictures(ctx)
    # erst alles, was als Würfel steht, dann alles, was liegt: Dann genügt den Controllern ein Vergleich (ein Teppich sieht hingelegt richtiger aus als gewürfelt)
    solid = lambda ware: ("/blocks/" in images[ware] or "/kaw/block/" in images[ware]) and not re.search("carpet|sugar_cane|bamboo$", ware)
    wares = sorted(images, key=lambda ware: (not solid(ware),))
    cubes = sum(map(solid, wares))
    value = {ware: 4 * (i + 1) for i, ware in enumerate(wares)}
    arrays = {"textures": {"Array.goods": [f"Texture.w{i}" for i in range(len(wares))]}}
    controllers, order = {}, []
    for i in range(len(PLACES)):
        now = f"query.property('{MOD}:g{i}')"
        index = f"math.floor({now} / 4) - 1"
        name = f"controller.render.kaw.{NAME}.g{i}"
        order.append(name)
        controllers[name] = {"arrays": arrays, "geometry": "Geometry.default", "materials": [{"*": "Material.default"}], "textures": [f"Array.goods[{index}]"],
                             "part_visibility": [{"*": False}, {f"cube{i}": f"{now} > 0 && {now} < {4 * (cubes + 1)}"},
                                                 *({f"flat{i}_{layer}": f"{now} >= {4 * (cubes + 1)} && math.mod({now}, 4) >= {layer}"} for layer in range(3))]}
    till = f"query.property('{MOD}:coins')"
    name = f"controller.render.kaw.{NAME}.coins"
    order.append(name)
    controllers[name] = {"arrays": {"textures": {"Array.coins": [f"Texture.{coin}" for coin in COINS]}}, "geometry": "Geometry.default", "materials": [{"*": "Material.default"}],
                         "textures": [f"Array.coins[math.floor({till} / 4) - 1]"], "part_visibility": [{"*": False}, *({f"coin{layer}": f"{till} > 0 && math.mod({till}, 4) >= {layer}"} for layer in range(4))]}
    ctx.write("rp", f"render_controllers/{NAME}.render_controllers.json", {"format_version": "1.8.0", "render_controllers": controllers})
    ctx.write("rp", f"models/entity/{NAME}.geo.json", geometry())
    ctx.write("rp", f"entity/{NAME}.entity.json", {"format_version": "1.10.0", "minecraft:client_entity": {"description": {
        "identifier": f"{MOD}:{NAME}", "min_engine_version": "1.26.0", "materials": {"default": "entity_alphatest"},
        "textures": {**{f"w{i}": images[ware] for i, ware in enumerate(wares)}, **{coin: f"textures/kaw/item/{coin}" for coin in COINS}},
        "geometry": {"default": f"geometry.kaw.{NAME}"}, "render_controllers": order}}})
    number = lambda most: {"type": "int", "range": [0, most], "default": 0, "client_sync": True}
    ctx.write("bp", f"entities/{NAME}.json", {"format_version": "1.26.50", "minecraft:entity": {
        "description": {"identifier": f"{MOD}:{NAME}", "is_spawnable": False, "is_summonable": True,
                        "properties": {**{f"{MOD}:g{i}": number(4 * len(wares) + 3) for i in range(len(PLACES))}, f"{MOD}:coins": number(15)}},
        "components": {"minecraft:type_family": {"family": ["kaw", "inanimate"]}, "minecraft:collision_box": {"width": 0.1, "height": 0.1}, "minecraft:health": {"value": 20, "max": 20},
                       "minecraft:fire_immune": {}, "minecraft:damage_sensor": {"triggers": [{"cause": "all", "deals_damage": "no"}]}, "minecraft:knockback_resistance": {"value": 1},
                       "minecraft:physics": {"has_gravity": False, "has_collision": False},
                       "minecraft:persistent": {}, "minecraft:conditional_bandwidth_optimization": {}}}})
    ctx.write("bp", "scripts/data/town_shelf.js", "// Erzeugt von tools/kaw/shelf.py: Ware -> Zahl für die Eigenschaften g0 bis g5 des Wesens kingdomsatwar:market_goods (dazu 0 bis 2 für die Lagen) – nicht von Hand ändern.\n"
              f"export const SHELF = {json.dumps(value, separators=(',', ':'))};\n")
    ctx.report(f"{len(wares)} Waren, davon {cubes} als Würfel")
