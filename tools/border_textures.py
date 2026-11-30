#!/usr/bin/env python3
"""
Texturen des Grenzsteins (3.0.1), selbst gezeichnet:

- border_stone.png (Seiten): verwitterter, warm-grauer Kalkstein mit feinen Meißelspuren, an den Kanten etwas dunkler (wie
  gefast), unten vom Boden angeschmutzt und bemoost, an den Rändern ein paar gelbgrüne und graue Flechten – die Mitte bleibt
  frei, dort malt das Spiel das Wappen hin;
- border_stone_top.png (oben): derselbe Stein, quer darüber die Weisung – eine gemeißelte Rille, die zeigt, wie die Grenze läuft;
- border_stone_front.png (nur für den Gegenstand): die Seite mit dem gemalten Wappen der Spieler – ein blauer Schild mit goldenem
  Kreuz in dunklem Rand, wie ihn die eigenen Steine zeigen (im Inventar und in der Hand malt das Spiel keine Wappen).

Aufruf (aus dem Projektordner):  python3 tools/border_textures.py [--preview DATEI]
"""
from __future__ import annotations

import random
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/kingdomsatwar/textures/block"

# Kalkstein: dunkel → hell
LIME = [(0x76, 0x71, 0x67), (0x86, 0x81, 0x76), (0x95, 0x90, 0x84), (0xA2, 0x9D, 0x90), (0xAE, 0xA9, 0x9C), (0xBA, 0xB5, 0xA8)]
LICHEN = [(0x9A, 0xA0, 0x4E), (0xB4, 0xAE, 0x58), (0x8E, 0x95, 0x5E)]
GREY_LICHEN = [(0xC6, 0xC6, 0xBC), (0xB0, 0xB2, 0xA8)]
MOSS = [(0x5E, 0x6B, 0x3A), (0x6E, 0x7A, 0x42), (0x52, 0x5C, 0x34)]
SOIL = [(0x6E, 0x62, 0x52), (0x7C, 0x70, 0x5E)]


def _stone(seed: int) -> Image.Image:
    rnd = random.Random(seed)
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            v = rnd.random()
            i = 3 if v < 0.42 else 2 if v < 0.66 else 4 if v < 0.84 else 1 if v < 0.93 else 5
            img.putpixel((x, y), LIME[i] + (255,))
    # Meißelspuren: kurze, schräge hellere Striche
    for _ in range(9):
        x, y = rnd.randrange(1, 14), rnd.randrange(1, 14)
        for k in range(rnd.choice((2, 3))):
            if 0 <= x + k < 16 and 0 <= y + k < 16:
                img.putpixel((x + k, y + k), LIME[4] + (255,))
    # ein paar dunkle Poren
    for _ in range(7):
        x, y = rnd.randrange(16), rnd.randrange(16)
        img.putpixel((x, y), LIME[1] + (255,))
    return img


def _shade(img: Image.Image, x: int, y: int, d: int) -> None:
    r, g, b, a = img.getpixel((x, y))
    img.putpixel((x, y), (max(0, min(255, r + d)), max(0, min(255, g + d)), max(0, min(255, b + d)), a))


def _lichen(img: Image.Image, rnd: random.Random, cx: int, cy: int, size: int, palette) -> None:
    for _ in range(size):
        x = cx + rnd.choice((-1, 0, 0, 1))
        y = cy + rnd.choice((-1, 0, 0, 1))
        if 0 <= x < 16 and 0 <= y < 16:
            img.putpixel((x, y), rnd.choice(palette) + (255,))
        cx, cy = x, y


def border_stone_side() -> Image.Image:
    img = _stone(3010)
    rnd = random.Random(3011)
    # die gefasten Kanten (die Seiten des Steins liegen bei u 3 und 13 bzw. 4,5 und 11,5)
    for y in range(16):
        for x in (3, 4, 11, 12):
            _shade(img, x, y, -9 if x in (3, 12) else -4)
    # unten: angeschmutzt vom Boden, ein wenig Moos
    for y in range(13, 16):
        for x in range(16):
            if rnd.random() < (y - 12) * 0.28:
                img.putpixel((x, y), rnd.choice(SOIL + MOSS) + (255,))
            else:
                _shade(img, x, y, -8 * (y - 12))
    # Flechten an den Rändern und am Kopf (die Mitte bleibt dem Wappen)
    _lichen(img, rnd, 4, 5, 5, LICHEN)
    _lichen(img, rnd, 12, 9, 4, LICHEN)
    _lichen(img, rnd, 8, 3, 4, GREY_LICHEN)
    _lichen(img, rnd, 4, 12, 3, GREY_LICHEN)
    _lichen(img, rnd, 11, 3, 3, LICHEN)
    return img


def border_stone_top() -> Image.Image:
    img = _stone(3012)
    rnd = random.Random(3013)
    # die Weisung: eine gemeißelte Rille quer über den Kopf (Zeile 7–8), Grund dunkel, die Kante darunter hell
    for x in range(2, 14):
        img.putpixel((x, 7), (0x5A, 0x55, 0x4C, 255))
        img.putpixel((x, 8), (0x66, 0x61, 0x57, 255))
        _shade(img, x, 6, -12)
        img.putpixel((x, 9), LIME[5] + (255,))
    # an den Enden der Rille je eine kleine Kerbe (wie ein Pfeil der Grenze)
    for x, y in ((2, 6), (2, 9), (13, 6), (13, 9)):
        _shade(img, x, y, -18)
    _lichen(img, rnd, 4, 4, 4, LICHEN)
    _lichen(img, rnd, 11, 11, 4, GREY_LICHEN)
    return img


# das Wappen der Spieler (wie es das Spiel auf die eigenen Steine malt): Rand, Feld blau, Kreuz golden
RIM = (0x2E, 0x2A, 0x26)
BLUE = [(0x2C, 0x33, 0x86), (0x3C, 0x44, 0xAA), (0x51, 0x5A, 0xC2)]
GOLD = [(0xC2, 0x93, 0x2B), (0xF2, 0xC9, 0x4C), (0xFF, 0xE2, 0x7A)]
SHIELD = [
    "RRRRRRRR",
    "RbBYYBBR",
    "RBBYyBBR",
    "RYYYYYyR",
    "RBBYyBdR",
    "RBBYyBdR",
    ".RBYyBR.",
    "..RYyR..",
    "...RR...",
]


def border_stone_front() -> Image.Image:
    """Die Seite des Steins (wie border_stone.png) mit dem gemalten Schild: u 4–11, v 6–14 – dort, wo im Spiel das Wappen sitzt."""
    img = border_stone_side()
    colours = {"R": RIM, "B": BLUE[1], "b": BLUE[2], "d": BLUE[0], "Y": GOLD[1], "y": GOLD[0]}
    for row, line in enumerate(SHIELD):
        for col, key in enumerate(line):
            if key in colours:
                img.putpixel((4 + col, 6 + row), colours[key] + (255,))
    # ein Hauch Licht oben links auf dem Kreuz
    img.putpixel((7, 7), GOLD[2] + (255,))
    return img


def main() -> None:
    out = {"border_stone.png": border_stone_side(), "border_stone_top.png": border_stone_top(),
           "border_stone_front.png": border_stone_front()}
    for name, img in out.items():
        img.save(TEX / name)
        print("geschrieben:", TEX / name)
    if "--preview" in sys.argv:
        path = Path(sys.argv[sys.argv.index("--preview") + 1])
        sheet = Image.new("RGBA", (16 * 2 * 16 + 16, 16 * 16), (40, 40, 40, 255))
        for i, img in enumerate(out.values()):
            sheet.paste(img.resize((256, 256), Image.NEAREST), (i * (256 + 16), 0))
        sheet.save(path)
        print("Vorschau:", path)


if __name__ == "__main__":
    main()
