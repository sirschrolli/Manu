"""Bilder der Geschichte: die Zeichenseite E5 (Kästchen, Elemente, Pfeile, Balken), Band und Zierlinie der Kapitelkarte, das Kärtchen für
Fortschritte und die Bilder des Intros. Die Symbole der Elemente stammen aus der Chronik der Java-Mod, der Rest ist hier gemalt."""
from __future__ import annotations

import math

from PIL import Image, ImageDraw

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


def glyphs(ctx) -> Image.Image:
    page = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    chronicle = Image.open(ctx.source(f"assets/{MOD}/textures/gui/chronicle.png")).convert("RGBA")

    def put(number: int, image: Image.Image) -> None:
        x, y = number % 16 * CELL, number // 16 * CELL
        page.alpha_composite(image, (x, y + (CELL - image.height) // 2))

    big = lambda box: chronicle.crop((box[0], box[1], box[0] + 9, box[1] + 9)).resize((14, 14), Image.NEAREST)
    # erledigt, offen, verschlossen, hier, Haken
    for number, x in enumerate((360, 350, 340, 330, 320)):
        put(number, big((x, 0)))
    for number, art in enumerate((PIN, SKULL, COIN, STAR, HEART, CROWN, BOOK), 5):
        image = rows(art, INK)
        put(number, image.resize((round(image.width * 1.3), round(image.height * 1.3)), Image.NEAREST) if image.height <= 10 else image)
    for i in range(6):
        put(0x10 + i, chronicle.crop((320 + i * 13, 12, 332 + i * 13, 24)).resize((15, 15), Image.NEAREST))
        put(0x20 + i, chronicle.crop((320 + i * 13, 25, 332 + i * 13, 37)).resize((15, 15), Image.NEAREST))
    for i in range(8):
        a = i * math.pi / 4
        shape = [(0, -6.6), (5.2, 0.4), (1.9, 0.4), (1.9, 6.4), (-1.9, 6.4), (-1.9, 0.4), (-5.2, 0.4)]
        put(0x30 + i, polygon([(8 + x * math.cos(a) - y * math.sin(a), 8 + x * math.sin(a) + y * math.cos(a)) for x, y in shape], GOLD))
    # Balken: voll, halb, leer
    for number, fill in ((0x38, 6), (0x39, 3), (0x3a, 0)):
        image = Image.new("RGBA", (8, 10), (0, 0, 0, 0))
        draw = ImageDraw.Draw(image)
        draw.rectangle((0, 1, 7, 8), fill=(40, 26, 14, 255))
        draw.rectangle((1, 2, 6, 7), fill=(92, 72, 50, 255))
        if fill:
            draw.rectangle((1, 2, fill, 7), fill=(214, 160, 58, 255))
            draw.line((1, 2, fill, 2), fill=(255, 224, 140, 255))
        put(number, image)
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
    """Das Kärtchen für Fortschritte: dunkles Leder mit goldenem Rand, links ein Feld für das Bild (doppelt so fein wie im Spiel)."""
    width, height = 320, 64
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
    draw.rectangle((10, 10, 53, 53), fill=(24, 15, 11, 255), outline=(150, 108, 44, 255), width=2)
    for x, y in ((3, 3), (width - 4, 3), (3, height - 4), (width - 4, height - 4)):
        draw.ellipse((x - 3, y - 3, x + 3, y + 3), fill=(232, 194, 106, 255))
    return image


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
    for name in ("intro_title", "intro_dragon_warfare"):
        ctx.copy_texture(f"gui/{name}", f"gui/{name}")
