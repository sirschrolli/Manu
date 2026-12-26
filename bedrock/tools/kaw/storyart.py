"""Bilder der Geschichte: die Zeichenseite E5 (Kästchen, Elemente, Pfeile, Balken), Band und Zierlinie der Kapitelkarte, das Kärtchen für
Fortschritte, die Bilder des Intros und der Kristall der Wegsteine. Die Symbole der Elemente stammen aus der Chronik der Java-Mod, der Rest ist hier gemalt."""
from __future__ import annotations

import math

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

from .common import MOD

GOLD, DARK = (232, 194, 106, 255), (70, 44, 14, 255)
CELL = 16


def polygon(points, color, edge=DARK, size=CELL) -> Image.Image:
    """Eine Fläche mit dunklem Rand, ohne weiche Kanten (Pixel wie im Spiel)."""
    big = Image.new("L", (size * 8, size * 8), 0)
    ImageDraw.Draw(big).polygon([(x * 8, y * 8) for x, y in points], fill=255)
    mask = big.resize((size, size), Image.BOX).point(lambda v: 255 if v > 120 else 0)
    image = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    for y in range(size):
        for x in range(size):
            if mask.getpixel((x, y)):
                image.putpixel((x, y), color)
            elif any(0 <= x + dx < size and 0 <= y + dy < size and mask.getpixel((x + dx, y + dy)) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                image.putpixel((x, y), edge)
    return image


def rows(text: str, colors: dict) -> Image.Image:
    """Ein kleines Bild aus Buchstaben."""
    lines = text.strip("\n").split("\n")
    image = Image.new("RGBA", (max(map(len, lines)), len(lines)), (0, 0, 0, 0))
    for y, line in enumerate(lines):
        for x, letter in enumerate(line):
            if letter in colors:
                image.putpixel((x, y), colors[letter])
    return image


INK = {"#": (58, 36, 20, 255), "r": (200, 60, 40, 255), "R": (240, 110, 80, 255), "g": (232, 194, 106, 255), "G": (255, 230, 150, 255), "w": (240, 236, 224, 255), "s": (170, 164, 150, 255),
       "b": (122, 38, 30, 255), "B": (160, 60, 44, 255), "p": (238, 226, 190, 255)}
PIN = """
...####...
..#rRRr#..
.#rRwwRr#.
.#rRwwRr#.
.#rrRRrr#.
..#rrrr#..
...#rr#...
...#rr#...
....##....
....##....
"""
SKULL = """
...######...
..#wwwwww#..
.#wwwwwwww#.
.#w##ww##w#.
.#w##ww##w#.
.#wwwwwwww#.
..#ww##ww#..
...#wwww#...
...#w#w#w#..
....#####...
"""
COIN = """
...#####...
..#gGGGg#..
.#gGgggGg#.
.#GgGGggG#.
.#GgGgggG#.
.#GgGgggG#.
.#gGgggGg#.
..#gGGGg#..
...#####...
"""
STAR = """
.....#.....
....#G#....
....#G#....
.####G####.
#gGGGGGGGg#
.##gGGGg##.
..#gGGGg#..
.#gGg#gGg#.
.#gg#.#gg#.
..##...##..
"""
HEART = """
..##...##..
.#Rr#.#rr#.
#RRrr#rrrr#
#Rrrrrrrrr#
#rrrrrrrrr#
.#rrrrrrr#.
..#rrrrr#..
...#rrr#...
....#r#....
.....#.....
"""
BROKEN = """
..##...##..
.#Rr#.#rr#.
#RRr#.#rrr#
#Rrrr#.#rr#
#rrr#.#rrr#
.#rrr#.#r#.
..#r#.#r#..
...#r#.#...
....#r#....
.....#.....
"""
CROWN = """
#..#...#..#
#g#g#.#g#g#
#gg#g#g#gg#
#gGgGgGgGg#
#gGGrGrGGg#
#gggggggggg
#GGGGGGGGG#
.#########.
"""
BOOK = """
.#########.
#bBBBBBBBb#
#bBgggggBb#
#bBgBBBgBb#
#bBgBGBgBb#
#bBgBBBgBb#
#bBgggggBb#
#bBBBBBBBb#
#ppppppppp#
.#########.
"""


# Knöpfe im Menü (16×16): Gruppe, Einladung, Nachricht, Intro
BUTTONS = {
    "group": """
................
...####..####...
..#GGGG##RRRR#..
..#gGGg##rRRr#..
..#hhhh##hhhh#..
..#hkhk##khkh#..
..#hhhh##hhhh#..
...#hh#..#hh#...
..##gg####rr##..
.#gGGGg##rRRRr#.
#gGgggGg#RrrrRr#
#gggggggrrrrrrr#
#g#gggggrrrrr#r#
#g#ggg#grr#rr#r#
#g#ggg#grr#rr#r#
################
""",
    "alone": """
................
......####......
.....#GGGG#.....
.....#gGGg#.....
.....#hhhh#.....
.....#khhk#.....
.....#hhhh#.....
......#hh#......
....###gg###....
...#gGGGGGgg#...
..#gGggggggGg#..
..#gggggggggg#..
..#g#gggggg#g#..
..#g#gggggg#g#..
..#g#gggggg#g#..
................
""",
    "letter": """
................
................
.##############.
#pppppppppppppp#
#p#pppppppppp#p#
#pp#pppppppp#pp#
#ppp#pppppp#ppp#
#pppp#pppp#pppp#
#ppppp####ppppp#
#pppp##rr##pppp#
#ppp##rRRr##ppp#
#pp#p#rRRr#p#pp#
#p#ppp#rr#ppp#p#
##pppp####pppp##
.##############.
................
""",
    "speech": """
................
..############..
.#wwwwwwwwwwww#.
#wwwwwwwwwwwwww#
#ww##########ww#
#wwwwwwwwwwwwww#
#ww########wwww#
#wwwwwwwwwwwwww#
#ww######wwwwww#
#wwwwwwwwwwwwww#
.#wwwwwwwwwwww#.
..###wwww#####..
....#www#.......
....#ww#........
....#w#.........
....##..........
""",
    "intro": """
................
.##############.
#ssssssssssssss#
#s#ss#ss#ss#ss##
################
#gggggggggggggg#
#ggg##ggggggGGg#
#ggg#G##ggggGGg#
#ggg#GGG##ggggg#
#ggg#GGGGG#gggg#
#ggg#GGG##ggggg#
#ggg#G##ggggggg#
#ggg##ggggggggg#
#gggggggggggggg#
################
................
""",
}
INK.update(h=(222, 176, 138, 255), k=(58, 36, 20, 255))


#: Zwei Pfeile, geradeaus und schräg nach rechts; die übrigen sechs sind dieselben, gedreht
ARROW = """
....#....
...#G#...
..#Ggg#..
.#Ggggg#.
#Ggggggg#
###Ggg###
..#Ggg#..
..#Ggg#..
..#Ggg#..
..#####..
"""
SLANT = """
..########
..#GGGGGG#
...#ggggg#
....#gggg#
...#Ggggg#
..#Ggg#gg#
.#Ggg#.#g#
#Ggg#...##
.#g#......
..#.......
"""


def glyphs(ctx) -> Image.Image:
    """Die Zeichenseite der Geschichte. Eine Zeile Text ist zehn Punkte hoch und ein Bildpunkt ist ein Punkt: Was höher ist, deckt die Buchstaben darüber und darunter zu."""
    page = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    chronicle = Image.open(ctx.source(f"assets/{MOD}/textures/gui/chronicle.png")).convert("RGBA")

    def put(number: int, image: Image.Image) -> None:
        assert image.height <= 12, f"Zeichen {number:#x} ist {image.height} Punkte hoch"
        x, y = number % 16 * CELL, number // 16 * CELL
        page.alpha_composite(image, (x, y + (CELL - image.height) // 2))

    # erledigt, offen, verschlossen, hier, Haken
    for number, x in enumerate((360, 350, 340, 330, 320)):
        put(number, chronicle.crop((x, 0, x + 9, 9)))
    for number, art in enumerate((PIN, SKULL, COIN, STAR, HEART, CROWN, BOOK, BROKEN), 5):
        put(number, rows(art, INK))
    for i in range(6):
        put(0x10 + i, chronicle.crop((320 + i * 13, 12, 332 + i * 13, 24)))
        put(0x20 + i, chronicle.crop((320 + i * 13, 25, 332 + i * 13, 37)))
    for i in range(8):
        put(0x30 + i, rows(SLANT if i % 2 else ARROW, INK).rotate(-90 * (i // 2), expand=True))
    # Balken: voll, halb, leer – in Gold (Fortschritt), Rot (Leben), Orange (die Zeit läuft) und Grün (Hilfe)
    def cell(number: int, fill: int, color, shine) -> None:
        image = Image.new("RGBA", (8, 10), (0, 0, 0, 0))
        draw = ImageDraw.Draw(image)
        draw.rectangle((0, 1, 7, 8), fill=(40, 26, 14, 255))
        draw.rectangle((1, 2, 6, 7), fill=(92, 72, 50, 255))
        if fill:
            draw.rectangle((1, 2, fill, 7), fill=color)
            draw.line((1, 2, fill, 2), fill=shine)
        put(number, image)

    cell(0x3a, 0, None, None)
    for full, half, color, shine in ((0x38, 0x39, (214, 160, 58, 255), (255, 224, 140, 255)), (0x3b, 0x3c, (196, 44, 40, 255), (255, 132, 110, 255)),
                                     (0x3d, 0x3e, (226, 112, 36, 255), (255, 190, 110, 255)), (0x3f, 0x40, (92, 176, 66, 255), (190, 240, 140, 255))):
        cell(full, 6, color, shine)
        cell(half, 3, color, shine)
    return page


def band() -> Image.Image:
    """Dunkles Band hinter der Kapitelkarte: oben und unten weich."""
    image = Image.new("RGBA", (4, 64))
    for y in range(64):
        edge = min(y, 63 - y) / 14
        for x in range(4):
            image.putpixel((x, y), (8, 5, 12, round(176 * min(1.0, edge) ** 1.4)))
    return image


def line() -> Image.Image:
    """Goldene Zierlinie mit einer Raute in der Mitte."""
    width, height = 220, 9
    image = Image.new("RGBA", (width, height), (0, 0, 0, 0))
    for x in range(width):
        strength = 1 - abs(x - width / 2 + 0.5) / (width / 2)
        for y, share in ((3, 0.45), (4, 1.0), (5, 0.45)):
            image.putpixel((x, y), (232, 194, 106, round(255 * share * min(1.0, strength * 1.6))))
    for y in range(height):
        half = 4 - abs(y - 4)
        for x in range(width // 2 - half - 1, width // 2 + half + 1):
            image.putpixel((x, y), (255, 232, 160, 255) if abs(y - 4) < 2 and half > 2 and abs(x - width // 2 + 0.5) < 2 else (232, 194, 106, 255))
    return image


def card() -> Image.Image:
    """Das Kärtchen für Fortschritte (CARD in anzeigen.py): dunkles Leder mit goldenem Rand, links ein Feld für das Bild (doppelt so fein wie im Spiel)."""
    width, height = 380, 72
    image = Image.new("RGBA", (width, height), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    draw.rounded_rectangle((0, 0, width - 1, height - 1), 6, fill=(20, 12, 8, 235))
    draw.rounded_rectangle((2, 2, width - 3, height - 3), 5, outline=(150, 108, 44, 255), width=2)
    for y in range(4, height - 4):
        share = y / height
        for x in range(4, width - 4):
            grain = ((x * 7919 + y * 104729) >> 4) % 7
            image.putpixel((x, y), (round(58 - 20 * share) + grain, round(34 - 12 * share) + grain // 2, round(26 - 8 * share) + grain // 2, 240))
    draw = ImageDraw.Draw(image)
    draw.rectangle((10, 14, 53, 57), fill=(24, 15, 11, 255), outline=(150, 108, 44, 255), width=2)
    for x, y in ((3, 3), (width - 4, 3), (3, height - 4), (width - 4, height - 4)):
        draw.ellipse((x - 3, y - 3, x + 3, y + 3), fill=(232, 194, 106, 255))
    return image


def edge(ctx) -> Image.Image:
    """Der rote Rand, wenn man am Boden liegt: innen frei, zum Rand hin dichter (das Bild der Java-Mod, weich vergrößert)."""
    return Image.open(ctx.source(f"assets/{MOD}/textures/gui/sprites/group/edge.png")).convert("RGBA").resize((256, 144), Image.BICUBIC)


CRYSTAL = (28, 40, 12)          # Breite, Höhe, Bilder einer Vierteldrehung


def crystal(ctx) -> Image.Image:
    """Der Kristall über dem Wegstein (`WaystoneRenderer`): ein Achtflächner, oben spitzer als unten, in zwölf Bildern um ein Viertel gedreht –
    danach sieht er wieder aus wie am Anfang."""
    with Image.open(ctx.source(f"assets/{MOD}/textures/block/waystone_crystal.png")) as found:
        skin = np.asarray(found.convert("RGBA"), dtype=float)
    width, height, frames = CRYSTAL
    fine, unit = 4, (width / 2 - 2) * 4                     # so viele feine Punkte sind ein Halbmesser
    sheet = Image.new("RGBA", (width * frames, height))
    ys, xs = np.mgrid[0:height * fine, 0:width * fine] + 0.5
    for frame in range(frames):
        image = np.zeros((height * fine, width * fine, 4))
        turn = np.pi / 2 * frame / frames
        ring = [(np.cos(turn + k * np.pi / 2), np.sin(turn + k * np.pi / 2)) for k in range(4)]
        for tip, deep in ((1.75, 0.0), (-1.25, 0.45)):
            for k in range(4):
                (ax, az), (bx, bz) = ring[k], ring[(k + 1) % 4]
                if az + bz <= 0:                             # abgewandt
                    continue
                cx, top = width * fine / 2, 2 * fine + 1.75 * unit
                (px, py), (qx, qy), (rx, ry) = (cx, top - tip * unit), (cx + ax * unit, top), (cx + bx * unit, top)
                area = (qx - px) * (ry - py) - (rx - px) * (qy - py)
                if abs(area) < 1e-6:
                    continue
                q = ((xs - px) * (ry - py) - (rx - px) * (ys - py)) / area
                r = ((qx - px) * (ys - py) - (xs - px) * (qy - py)) / area
                inside = (q >= 0) & (r >= 0) & (q + r <= 1)
                u = np.clip(((1 - q - r) * 0.5 + r) * skin.shape[1], 0, skin.shape[1] - 1).astype(int)
                v = np.clip(((1 - q - r) * deep + q + r) * skin.shape[0], 0, skin.shape[0] - 1).astype(int)
                light = 0.86 + 0.3 * ((ax + bx) * -0.35 + (az + bz) * 0.5) / 1.5
                color = skin[v, u] * [light, light, light, 1]
                image[inside] = np.clip(color, 0, 255)[inside]
        sheet.paste(Image.fromarray(image.astype(np.uint8), "RGBA").resize((width, height), Image.BOX), (width * frame, 0))
    return sheet


def crystal_particle() -> dict:
    """`variable.lit` 1: Der Wegstein ist das Ziel des Kompasses, den man gerade hält – der Kristall kreist schneller und leuchtet heller, mit einem Hauch Gold."""
    width, height, frames = CRYSTAL
    v, lit = "variable.", "variable.lit"
    # (in einer Runde von dreieinhalb Sekunden dreht er sich um ein ganzes oder um vier ganze Viertel: Der nächste setzt genau dort an)
    frame = f"math.mod(math.floor({v}particle_age * {round(frames / 3.5, 4)} * (1 + 3 * {lit})), {frames})"
    pulse = f"(0.5 + 0.5 * math.sin({v}particle_age / 3.5 * 360))"
    return {"format_version": "1.10.0", "particle_effect": {
        "description": {"identifier": f"{MOD}:waystone_crystal", "basic_render_parameters": {"material": "particles_blend", "texture": "textures/kaw/particle/waystone_crystal"}},
        "components": {
            "minecraft:emitter_rate_instant": {"num_particles": 1}, "minecraft:emitter_lifetime_once": {"active_time": 0.05}, "minecraft:emitter_shape_point": {},
            "minecraft:particle_lifetime_expression": {"max_lifetime": 3.52},
            # er schwebt auf und ab und ist nach einer Runde wieder genau dort, wo der nächste beginnt
            "minecraft:particle_motion_parametric": {"relative_position": [0, "0.045 * math.sin(variable.particle_age / 3.5 * 360)", 0]},
            "minecraft:particle_appearance_billboard": {
                "size": [f"0.14 * {v}size", f"0.2 * {v}size"], "facing_camera_mode": "rotate_y",
                "uv": {"texture_width": width * frames, "texture_height": height, "uv": [f"{width} * {frame}", 0], "uv_size": [width, height]}},
            "minecraft:particle_appearance_tinting": {"color": [1, f"1 - 0.015 * {lit}", f"1 - 0.075 * {lit}", f"0.784 + 0.157 * {pulse} * (0.4 + {lit}) + 0.059 * {lit}"]}}}}


#: So viele Zeilen bekommt das Banner des Intros unten dazu (anzeigen.py `intro` kennt sein neues Maß)
BELOW = 22


def title(banner: Image.Image) -> Image.Image:
    """Der große Name am Ende des Intros: das Banner mit weichem Rand. Seine Buchstaben stehen unten fast auf der Kante – in Java nimmt ihnen der Rand die Füße. Hier geht
    das Bild unten in seinen eigenen Farben weiter und verschwindet erst dort."""
    picture = np.asarray(banner.convert("RGB"))
    high, wide = picture.shape[:2]
    # gespiegelt geht die Landschaft ohne Kante weiter; wo dabei das Gold der Buchstaben noch einmal käme, steht der mittlere Farbton der Felsen ringsum
    more = picture[::-1][:BELOW].copy()
    gold = (more[..., 0] > 90) & (more[..., 0].astype(int) - more[..., 2] > 24) & (np.abs(np.arange(wide) - wide * 0.49) < wide * 0.2)
    gold = np.asarray(Image.fromarray(gold.astype(np.uint8) * 255).filter(ImageFilter.MaxFilter(5))) > 0
    tones = np.array([np.median(part.reshape(-1, 3), axis=0) for part in np.array_split(picture[-14:], 13, axis=1)], np.uint8)
    more[gold] = np.asarray(Image.fromarray(tones[None]).resize((wide, BELOW), Image.BICUBIC))[gold]
    more = np.asarray(Image.fromarray(more).filter(ImageFilter.GaussianBlur(1)))
    smooth = lambda a: (lambda v: v * v * (3 - 2 * v))(np.clip(a, 0, 1))  # noqa: E731
    x, y = np.arange(wide), np.arange(high + BELOW)[:, None]
    alpha = smooth(np.minimum(np.minimum(x, wide - 1 - x) / 70, np.minimum(y / 26, (high + BELOW - 1 - y) / BELOW)))
    return Image.fromarray(np.dstack([np.vstack([picture, more]), np.round(alpha * 255).astype(np.uint8)]))


def run(ctx) -> None:
    def save(image: Image.Image, path: str) -> None:
        file = ctx.rp / path
        ctx._make_room(file)
        file.parent.mkdir(parents=True, exist_ok=True)
        image.save(file, optimize=True)

    save(glyphs(ctx), "font/glyph_E5.png")
    save(band(), "textures/kaw/gui/story_band.png")
    save(line(), "textures/kaw/gui/story_line.png")
    save(card(), "textures/kaw/gui/story_toast.png")
    save(edge(ctx), "textures/kaw/gui/story_downed.png")
    save(crystal(ctx), "textures/kaw/particle/waystone_crystal.png")
    ctx.write("rp", "particles/waystone_crystal.particle.json", crystal_particle())
    for name, art in BUTTONS.items():
        save(rows(art, INK).resize((32, 32), Image.NEAREST), f"textures/kaw/gui/story_{name}.png")
    save(title(Image.open(ctx.source("kingdomsatwar_banner.png"))), "textures/kaw/gui/intro_title.png")
    ctx.copy_texture("gui/intro_dragon_warfare", "gui/intro_dragon_warfare")
