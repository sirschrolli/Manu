"""Bilder der Dungeons, die es in Java nur als Zeichenbefehle gibt: die Karte des Segens „Kartograph“ (Zeichenseite EA), die Sanduhr am Bildschirmrand
(client/dungeon/HourglassHud) und der graue Schleier des Fluchs „Verblasste Farben“.

Karte: Je Feld ein Zeichen, weiß mit schwarzen Mauern – die Farbe gibt ihm das Script („§c“ rot: die Halle des Wächters). Die Nummer einer Form ist
Norden, Osten, Süden, Westen zur Basis drei: 0 Mauer, 1 Durchgang, 2 offen (derselbe Raum geht dort weiter)."""
from __future__ import annotations

import itertools
import json

from PIL import Image, ImageDraw

from . import blockmasse
from .common import MOD

STEP = 56
CELL = 16
PAGE = 0xEA00
WHITE, BLACK = (255, 255, 255, 255), (0, 0, 0, 255)
#: So dick ist eine Mauer, so breit ein Durchgang, so breit ein Gang (Bildpunkte)
WALL, DOOR, PATH = 2, 6, 6


def side(draw: ImageDraw.ImageDraw, k: int, state: int) -> None:
    """Mauer, Durchgang oder nichts an einer der vier Seiten."""
    if state == 2:
        return
    last = CELL - 1
    draw.rectangle([(0, 0, last, WALL - 1), (last - WALL + 1, 0, last, last), (0, last - WALL + 1, last, last), (0, 0, WALL - 1, last)][k], fill=BLACK)
    if state == 1:
        a, b = (CELL - DOOR) // 2, (CELL + DOOR) // 2 - 1
        draw.rectangle([(a, 0, b, WALL - 1), (last - WALL + 1, a, last, b), (a, last - WALL + 1, b, last), (0, a, WALL - 1, b)][k], fill=WHITE)


def room(shape) -> Image.Image:
    im = Image.new("RGBA", (CELL, CELL), WHITE)
    draw = ImageDraw.Draw(im)
    for k, state in enumerate(shape):
        side(draw, k, state)
    # (wo zwei offene Seiten zusammenstoßen, steht keine Ecke)
    return im


def passage(shape) -> Image.Image:
    im = Image.new("RGBA", (CELL, CELL), BLACK)
    draw = ImageDraw.Draw(im)
    a, b, last = (CELL - PATH) // 2, (CELL + PATH) // 2 - 1, CELL - 1
    draw.rectangle((a, a, b, b), fill=WHITE)
    for k, state in enumerate(shape):
        if state:
            draw.rectangle([(a, 0, b, a), (b, a, last, b), (a, b, b, last), (0, a, a, b)][k], fill=WHITE)
    return im


def here(im: Image.Image) -> Image.Image:
    """Jemand steht hier: ein Punkt mit dunklem Rand."""
    draw = ImageDraw.Draw(im)
    draw.ellipse((3, 3, 12, 12), fill=BLACK)
    draw.ellipse((5, 5, 10, 10), fill=WHITE)
    return im


def goal(im: Image.Image) -> Image.Image:
    """Das Ziel: ein liegendes X."""
    draw = ImageDraw.Draw(im)
    for dx in (0, 1, 2):
        draw.line((3 + dx, 4, 10 + dx, 11), fill=BLACK)
        draw.line((10 + dx, 4, 3 + dx, 11), fill=BLACK)
    return im


def maps(ctx) -> int:
    shapes = list(itertools.product((0, 1, 2), repeat=4))
    plain = [s for s in shapes if 2 not in s]
    sheet, count = Image.new("RGBA", (CELL * 16, CELL * 16), (0, 0, 0, 0)), 0

    def put(im: Image.Image) -> str:
        nonlocal count
        assert count < 256, "Zeichenseite EA ist voll"
        sheet.paste(im, (count % 16 * CELL, count // 16 * CELL))
        count += 1
        return chr(PAGE + count - 1)

    number = lambda s: str(s[0] * 27 + s[1] * 9 + s[2] * 3 + s[3])  # noqa: E731
    # Räume, die über mehrere Felder gehen: höchstens vier mal vier, ein bis vier Seiten offen (alle vier offen nur in den großen)
    signs = {"nothing": put(Image.new("RGBA", (CELL, CELL), BLACK)), "room": {number(s): put(room(s)) for s in shapes}, "passage": {number(s): put(passage(s)) for s in plain},
             "here": {number(s): put(here(room(s))) for s in shapes}, "path": {number(s): put(here(passage(s))) for s in plain}}
    # die Halle des Wächters ist ein bis zwei Felder lang, die des Endgegners zwei mal zwei: höchstens zwei offene Seiten, nie gegenüber
    signs["goal"] = {number(s): put(goal(room(s))) for s in shapes if 1 <= s.count(2) <= 2 and not (s[0] == s[2] == 2 or s[1] == s[3] == 2)}
    path = ctx.rp / "font/glyph_EA.png"
    ctx._make_room(path)
    path.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(path)
    ctx.write("bp", "scripts/dungeon/generated/map.js", "// Erzeugt von tools/kaw/dungeon_art.py: die Zeichen der Karte (rp/font/glyph_EA.png), je Form eines – Norden, Osten, Süden, Westen zur Basis drei\n"
              "// (0 Mauer, 1 Durchgang, 2 derselbe Raum geht weiter). `here`/`path`: In diesem Raum, in diesem Gang steht jemand; `goal`: die Halle des Wächters.\n"
              f"export const SIGNS = {json.dumps(signs)};\n")
    return count


# ---------------------------------------------------------------------------------------------------------------------------------- Sanduhr
W, H = 12, 22
TOP, BOTTOM = (6, 8, 8, 8, 8, 6, 6, 4), (4, 6, 6, 8, 8, 8, 8, 6)
GLASS, GLINT, RIM_LIGHT, RIM_DARK = 0xA0182028, 0xA04E6676, 0xC8B8D0E0, 0xC86E8698
SAND = ((0xFFE6BE62, 0xFFC4943E, 0xFFF6DC96), (0xFFD65A3C, 0xFFA23C28, 0xFFF08A66), (0xFFAAA49C, 0xFF7C766F, 0xFFD0CCC4))
FRAMES = 8


def rgba(argb: int):
    return (argb >> 16 & 255, argb >> 8 & 255, argb & 255, argb >> 24 & 255)


def hourglass(sand, step: int) -> Image.Image:
    """Die Sanduhr mit `step` von acht Teilen Sand oben."""
    im = Image.new("RGBA", (W + 1, H + 1), (0, 0, 0, 0))
    im.paste((0, 0, 0, 0x50), (1, 1, W + 1, H + 1))
    px, share = im.load(), step / FRAMES

    def row(y, width, filled, surface=None):
        start, mid = (W - width) // 2, W // 2
        for x in range(start, start + width):
            grain = filled and not (surface == "funnel" and width >= 6 and x in (mid - 1, mid)) and not (surface == "mound" and width >= 4 and x in (start, start + width - 1))
            px[x, y] = rgba((sand[2] if surface else sand[1] if (x + y) % 4 == 0 else sand[0]) if grain else GLINT if x == start else GLASS)
        px[start - 1, y], px[start + width, y] = rgba(RIM_LIGHT), rgba(RIM_DARK)

    above, below = round(len(TOP) * share), round(len(BOTTOM) * (1 - share))
    for r, width in enumerate(TOP):
        row(2 + r, width, r >= len(TOP) - above, "funnel" if r == len(TOP) - above else None)
    for y in (10, 11):
        row(y, 2, 0 < share < 1)
    for r, width in enumerate(BOTTOM):
        row(12 + r, width, r >= len(BOTTOM) - below, "mound" if r == len(BOTTOM) - below else None)
    if 0 < share < 1:
        for y in range(12, 12 + len(BOTTOM) - below):
            px[5, y], px[6, y] = rgba(sand[2] if y % 3 == 0 else sand[0]), rgba(sand[1])
    for x in range(W):
        for y, color in ((0, 0xFF8E6A40), (1, 0xFF6B4A2B), (H - 2, 0xFF6B4A2B), (H - 1, 0xFF4E341C)):
            px[x, y] = rgba(color)
    for y in range(2, H - 2):
        px[0, y] = px[W - 1, y] = rgba(0xFF5A3D22)
    return im


def hud(ctx) -> None:
    def save(im, name):
        path = ctx.rp / f"textures/kaw/gui/dungeon/{name}.png"
        ctx._make_room(path)
        path.parent.mkdir(parents=True, exist_ok=True)
        im.save(path)

    for kind, sand in enumerate(SAND):
        for step in range(FRAMES + 1):
            save(hourglass(sand, step), f"uhr_{('sand', 'won', 'fall')[kind]}{step}")      # scripts/dungeon/collapse.js
    # Verblasste Farben: Bedrock kann dem Bild die Farbe nicht nehmen – ein grauer Schleier dämpft sie
    save(Image.new("RGBA", (4, 4), (128, 128, 132, 82)), "grau_halb")
    save(Image.new("RGBA", (4, 4), (128, 128, 132, 138)), "grau_ganz")


def chart(ctx) -> None:
    """Die Karte des Kartographen: ein Gegenstand, der zum Dungeon gehört."""
    ctx.write("bp", "items/dungeon_chart.json", {"format_version": "1.26.70", "minecraft:item": {
        "description": {"identifier": f"{MOD}:dungeon_chart", "menu_category": {"category": "none"}},
        "components": {"minecraft:display_name": {"value": f"item.{MOD}:dungeon_chart"}, "minecraft:icon": {"textures": {"default": "kaw.map_dungeon"}}, "minecraft:max_stack_size": 1,
                       "minecraft:allow_off_hand": True, "minecraft:interact_button": "action.kaw.dungeon_chart"}}})


# ---------------------------------------------------------------------------------------------------------------------------------- Fallentempel
def pendulum(ctx) -> None:
    """Das Pendelbeil (client/temple/PendulumRenderer): Bronzelager, Stange mit Bronzebändern, Kragen und eine Sichel aus elf Streifen – je Länge ein Modell.
    Der Fuß des Wesens liegt am Ende der Stange, der Knochen „schwung“ dreht sich um das Lager, 0,2 Blöcke unter dem Deckenstein."""
    ctx.copy_texture("entity/temple/pendulum", "entity/pendulum_blade")
    models = []
    for length in range(2, 8):
        reach, pivot, cubes = length - 0.45, length - 0.2, []

        def box(x0, y0, z0, x1, y1, z1, u0, v0, u1, v1):
            face = {"uv": [u0, v0], "uv_size": [u1 - u0, v1 - v0]}
            cubes.append({"origin": [round(c * 16, 3) for c in (x0, pivot + y0, z0)], "size": [round(c * 16, 3) for c in (x1 - x0, y1 - y0, z1 - z0)],
                          "uv": {side: face for side in ("north", "south", "east", "west", "up", "down")}})

        box(-0.1, -0.1, -0.16, 0.1, 0.1, 0.16, 4, 4, 8, 8)
        box(-0.06, -(reach - 0.05), -0.06, 0.06, 0, 0.06, 0, 0, 4, 16)
        y = 0.9
        while y < reach - 0.4:
            box(-0.085, -y - 0.06, -0.085, 0.085, -y + 0.06, 0.085, 4, 0, 8, 4)
            y += 1
        box(-0.13, -reach + 0.02, -0.1, 0.13, -reach + 0.22, 0.1, 4, 4, 8, 8)
        half, slices = 0.95, 11
        step = 2 * half / slices
        for i in range(slices):
            left = -half + step * i
            t = abs(left + step / 2) / half
            low = -reach - 0.42 + 0.4 * t * t
            high = low + 0.3 * (1 - t ** 1.6) + 0.07
            px = 8 + round((left + half) / (2 * half) * 15)
            box(left, low + 0.06, -0.045, left + step, high, 0.045, px, 0, px + 1, 8)
            box(left, low, -0.022, left + step, low + 0.07, 0.022, px, 8, px + 1, 10)
        models.append({"description": {"identifier": f"geometry.kaw.pendulum_blade_{length}", "texture_width": 32, "texture_height": 32, "visible_bounds_width": 2 * length + 4,
                                       "visible_bounds_height": 2 * length + 2, "visible_bounds_offset": [0, length / 2, 0]},
                       "bones": [{"name": "schwung", "pivot": [0, round(pivot * 16, 3), 0], "cubes": cubes}]})
    ctx.write("rp", "models/entity/pendulum_blade.geo.json", {"format_version": "1.16.0", "minecraft:geometry": models})


#: Wann ein Stück Tor im Boden versunken, eine Platte weggebrochen ist: Dann sieht man es nicht mehr (in Java RenderShape.INVISIBLE)
GONE = {"brittle_tile": "q.block_state('kaw:stage') == 'fallen'", "temple_door": "q.block_state('kaw:row') + q.block_state('kaw:stage') > 3"}


def gone(ctx) -> None:
    ctx.write("rp", "models/blocks/dungeon_nothing.geo.json", {"format_version": "1.21.0", "minecraft:geometry": [{
        "description": {"identifier": "geometry.kaw.block.nothing", "texture_width": 16, "texture_height": 16},
        "bones": [{"name": "nichts", "pivot": [0, 0, 0], "cubes": [blockmasse.hidden()]}]}]})
    empty = {"*": {"render_method": "alpha_test_single_sided", "texture": "kaw.leer"}}          # (das leere Bild legt blocks.py an)
    for name, condition in GONE.items():
        data = json.loads((ctx.bp / f"blocks/{name}.json").read_text(encoding="utf-8"))
        block = data["minecraft:block"]
        block["permutations"] = [p for p in block.get("permutations", []) if p["condition"] != condition] + [{"condition": condition, "components": {
            "minecraft:geometry": {"identifier": "geometry.kaw.block.nothing"}, "minecraft:material_instances": empty, "minecraft:collision_box": False, "minecraft:selection_box": False, "minecraft:light_dampening": 0}}]
        ctx.rewrite("bp", f"blocks/{name}.json", data)
    # eine gedrückte Fallenplatte gibt Strom (der Baustein muss auch in der Grundform stehen, sonst lädt der Block nicht)
    data = json.loads((ctx.bp / "blocks/trap_plate.json").read_text(encoding="utf-8"))
    block, condition = data["minecraft:block"], "q.block_state('kaw:pressed') == true"
    block["components"]["minecraft:redstone_producer"] = {"power": 0}
    block["permutations"] = [p for p in block.get("permutations", []) if p["condition"] != condition] + [{"condition": condition, "components": {"minecraft:redstone_producer": {"power": 15}}}]
    ctx.rewrite("bp", "blocks/trap_plate.json", data)


def run(ctx) -> None:
    pendulum(ctx)
    gone(ctx)
    count = maps(ctx)
    hud(ctx)
    chart(ctx)
    ctx.report(f"{count} Zeichen der Karte, {len(SAND) * (FRAMES + 1)} Bilder der Sanduhr")
