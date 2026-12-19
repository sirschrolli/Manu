#!/usr/bin/env python3
"""
Bilder des Wiederbelebungsschreins (3.3.0), alles selbst gezeichnet (textures/block/revive_shrine_*.png, je 16 x 16):

  * base: polierter dunkler Stein mit feiner Kante (Sockel, Kapitell);
  * side: der Schaft – Stein mit drei Kanneluren und goldenen Bändern oben und unten;
  * front / front_spent: der Schaft vorn mit einem goldenen Herzen, innen glühend rot (erloschen: dunkel);
  * top: das Kapitell von oben – ein goldener Ring, in dem der Kristall steht;
  * crystal / crystal_spent: der Herzkristall in den Farben der Herzkristalle, geschliffen und funkelnd (erloschen: grau, gesprungen).

Aufruf (aus dem Projektordner):
    python3 tools/shrine_textures.py              # schreibt alle Bilder
    python3 tools/shrine_textures.py --preview D  # nur eine Vorschau nach D
"""
from __future__ import annotations

import random
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src" / "main" / "resources" / "assets" / "kingdomsatwar" / "textures" / "block"

STONE = [(24, 24, 31), (35, 35, 44), (48, 48, 59), (62, 62, 75), (78, 78, 94), (98, 98, 116)]
GOLD = [(98, 62, 10), (160, 108, 22), (214, 160, 44), (240, 196, 72), (255, 228, 128), (255, 247, 200)]
HEART = [(43, 0, 18), (81, 0, 36), (125, 0, 52), (170, 4, 66), (212, 42, 79), (254, 141, 139), (255, 237, 234)]

# das Herz vorn (5 x 5, Spalten 6..10, Zeilen 7..11): o = Gold, i = innen
HEART_MAP = [
    ".o.o.",
    "oioio",
    "oiiio",
    ".oio.",
    "..o..",
]


def img() -> Image.Image:
    return Image.new("RGBA", (16, 16), (0, 0, 0, 255))


def put(im: Image.Image, x: int, y: int, c) -> None:
    im.putpixel((x, y), tuple(c) + (255,) if len(c) == 3 else tuple(c))


def stone(rng: random.Random, x: int, y: int, base: int = 2) -> tuple[int, int, int]:
    k = base + (1 if rng.random() < 0.28 else 0) - (1 if rng.random() < 0.22 else 0)
    return STONE[max(0, min(len(STONE) - 1, k))]


def base_tex() -> Image.Image:
    rng = random.Random(3300)
    im = img()
    for y in range(16):
        for x in range(16):
            c = stone(rng, x, y, 2)
            if x == 0 or y == 0:
                c = STONE[3]
            if x == 15 or y == 15:
                c = STONE[1]
            put(im, x, y, c)
    return im


def shaft(front: bool, lit: bool) -> Image.Image:
    rng = random.Random(3301 if front else 3302)
    im = img()
    for y in range(16):
        for x in range(16):
            c = stone(rng, x, y, 2)
            # drei Kanneluren (Rillen), nur an den Seiten
            if not front and x in (5, 8, 11) and 7 <= y <= 11:
                c = STONE[1]
            if not front and x in (6, 9, 12) and 7 <= y <= 11:
                c = STONE[3]
            put(im, x, y, c)
    # goldene Bänder (Schaft: Zeilen 5..13 sichtbar)
    for x in range(16):
        put(im, x, 5, GOLD[3] if x % 3 else GOLD[2])
        put(im, x, 6, GOLD[1])
        put(im, x, 12, GOLD[2] if x % 3 else GOLD[1])
    if front:
        for j, row in enumerate(HEART_MAP):
            for i, ch in enumerate(row):
                x, y = 6 + i, 7 + j
                if ch == "o":
                    put(im, x, y, GOLD[4] if j < 2 else GOLD[3] if j < 4 else GOLD[2])
                elif ch == "i":
                    if lit:
                        put(im, x, y, HEART[5] if (i, j) == (1, 1) else HEART[4] if j < 2 else HEART[3])
                    else:
                        put(im, x, y, STONE[1] if j < 2 else STONE[0])
        # ein feiner Schein ums Herz
        if lit:
            for (x, y) in [(5, 8), (11, 8), (8, 6)]:
                put(im, x, y, (118, 58, 74))
    return im


def top_tex() -> Image.Image:
    rng = random.Random(3303)
    im = base_tex()
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if 3.6 <= d <= 4.6:
                put(im, x, y, GOLD[3] if (x + y) % 3 else GOLD[4])
            elif 4.6 < d <= 5.2:
                put(im, x, y, GOLD[1])
            elif d < 3.6:
                put(im, x, y, stone(rng, x, y, 1))
    return im


def crystal(lit: bool) -> Image.Image:
    rng = random.Random(3304)
    im = img()
    for y in range(16):
        for x in range(16):
            # Facetten: schräge Bänder, nach oben heller
            facet = ((x + y) // 4 + (x - y) // 5) % 3
            if lit:
                k = 2 + facet + (1 if y < 6 else 0)
                c = HEART[max(1, min(5, k))]
            else:
                k = 2 + facet + (1 if y < 6 else 0)
                c = STONE[max(1, min(5, k))]
            put(im, x, y, c)
    if lit:
        for _ in range(9):
            x, y = rng.randrange(16), rng.randrange(16)
            put(im, x, y, HEART[6])
            if x + 1 < 16:
                put(im, x + 1, y, HEART[5])
    else:
        # Sprünge
        x, y = 3, 1
        for _ in range(18):
            put(im, x, y, STONE[0])
            x = max(0, min(15, x + rng.choice((-1, 0, 1, 1))))
            y = min(15, y + 1)
    return im


def all_textures() -> dict[str, Image.Image]:
    return {
        "revive_shrine_base": base_tex(),
        "revive_shrine_side": shaft(False, True),
        "revive_shrine_front": shaft(True, True),
        "revive_shrine_front_spent": shaft(True, False),
        "revive_shrine_top": top_tex(),
        "revive_shrine_crystal": crystal(True),
        "revive_shrine_crystal_spent": crystal(False),
    }


def main() -> None:
    textures = all_textures()
    if len(sys.argv) > 2 and sys.argv[1] == "--preview":
        out = Path(sys.argv[2])
        out.mkdir(parents=True, exist_ok=True)
        sheet = Image.new("RGBA", (len(textures) * 136, 136), (40, 40, 40, 255))
        for k, (name, im) in enumerate(textures.items()):
            sheet.paste(im.resize((128, 128), Image.NEAREST), (k * 136 + 4, 4))
        sheet.save(out / "shrine_preview.png")
        print(out / "shrine_preview.png")
        return
    for name, im in textures.items():
        im.save(TEX / (name + ".png"))
        print(name)


if __name__ == "__main__":
    main()
