#!/usr/bin/env python3
"""
Texturen der Ritterturniere (3.0.5), selbst gezeichnet:

- tilt_cloth.png (das Tuch der Turnierschranke): rot und weiß schräg gestreift, mit weichen Falten, oben im Schatten des
  Holms, unten ein goldener Saum mit dunklen Fransen – die Streifen laufen über die Blöcke hinweg weiter (alle 8 Pixel);
- tourney_board.png (die bemalte Tafel, Zeilen 1 bis 11): in dunklem Holzrahmen ein blaues Feld, darauf zwei gekreuzte Lanzen
  mit Wimpeln und davor ein Wappenschild, gespalten in Rot und Silber, mit goldenem Rand.

Aufruf (aus dem Projektordner):  python3 tools/tourney_textures.py [--preview DATEI]
"""
from __future__ import annotations

import math
import random
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/kingdomsatwar/textures/block"

RED = (0xA8, 0x2A, 0x26)
CREAM = (0xE9, 0xDF, 0xC4)
GOLD = (0xD6, 0xAA, 0x3C)
GOLD_DARK = (0xA0, 0x76, 0x22)
FRINGE = (0x7A, 0x52, 0x18)


def _shade(color: tuple[int, int, int], factor: float, jitter: int = 0) -> tuple[int, int, int, int]:
    return tuple(max(0, min(255, round(c * factor) + jitter)) for c in color) + (255,)


def tilt_cloth() -> Image.Image:
    rnd = random.Random(305)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            # Falten: alle 8 Pixel eine weiche Welle (passt über die Blockgrenze)
            fold = 1.0 + 0.07 * math.cos(2.0 * math.pi * (x + 1.5) / 8.0)
            jitter = rnd.randint(-3, 3)
            if y <= 1:
                color = _shade(RED, 0.55)  # unter dem Holm (nicht zu sehen)
            elif y >= 15:
                color = _shade(FRINGE, 1.0 if x % 2 == 0 else 0.8, jitter)
            elif y == 14:
                color = _shade(GOLD if (x // 2) % 2 == 0 else GOLD_DARK, 1.0, jitter)
            else:
                stripe = RED if ((x + y) // 4) % 2 == 0 else CREAM
                shadow = 0.72 if y == 2 else 0.86 if y == 3 else 1.0
                color = _shade(stripe, fold * shadow, jitter)
            img.putpixel((x, y), color)
    return img


BLUE = (0x2C, 0x4C, 0x8E)
BLUE_DARK = (0x22, 0x3C, 0x72)
FRAME = (0x4A, 0x30, 0x1C)
FRAME_LIGHT = (0x6E, 0x4A, 0x2A)
SHAFT = (0xD9, 0xBC, 0x86)
SHAFT_DARK = (0xA8, 0x86, 0x52)
STEEL = (0xD4, 0xD6, 0xDE)
PENNANT = (0xC8, 0x30, 0x2A)
SHIELD_RED = (0xB4, 0x2A, 0x26)
SHIELD_SILVER = (0xE6, 0xE6, 0xEC)


def tourney_board() -> Image.Image:
    rnd = random.Random(1530)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    top, bottom = 1, 11  # die Tafel (Zeilen 1 bis 11)
    for y in range(16):
        for x in range(16):
            if y < top or y > bottom:
                # außerhalb der Tafel: dunkles Holz (nur für Partikel)
                img.putpixel((x, y), _shade(FRAME, 1.0, rnd.randint(-4, 4)))
                continue
            if y in (top, bottom) or x in (0, 15):
                light = y == top or x == 0
                img.putpixel((x, y), _shade(FRAME_LIGHT if light else FRAME, 1.0, rnd.randint(-3, 3)))
                continue
            # das blaue Feld, zur Mitte hin etwas heller
            glow = 1.06 - 0.012 * (abs(x - 7.5) + abs(y - 6))
            img.putpixel((x, y), _shade(BLUE, glow, rnd.randint(-3, 3)))

    def put(x: int, y: int, color: tuple[int, int, int], factor: float = 1.0) -> None:
        if 1 <= x <= 14 and top + 1 <= y <= bottom - 1:
            img.putpixel((x, y), _shade(color, factor))

    # goldene Sterne in den Ecken
    for x, y in [(2, 3), (13, 3)]:
        put(x, y, GOLD)
    # zwei gekreuzte Lanzen: von unten außen nach oben, gekreuzt über dem Schild; Spitzen aus Stahl, darunter rote Wimpel
    for i in range(8):
        put(2 + i, 10 - i, SHAFT if i % 2 else SHAFT_DARK)
        put(13 - i, 10 - i, SHAFT if i % 2 else SHAFT_DARK)
    put(10, 2, STEEL)
    put(5, 2, STEEL)
    for x, y in [(11, 3), (12, 3), (11, 4)]:
        put(x, y, PENNANT)
    for x, y in [(4, 3), (3, 3), (4, 4)]:
        put(x, y, PENNANT)
    # der Wappenschild unten in der Mitte: gespalten Rot und Silber, goldener Rand
    rows = {6: (6, 9), 7: (6, 9), 8: (6, 9), 9: (7, 8)}
    for y, (x0, x1) in rows.items():
        for x in range(x0, x1 + 1):
            if y == 6 or x in (x0, x1) or y == 9:
                color = GOLD if (x + y) % 2 == 0 else GOLD_DARK
            else:
                color = SHIELD_RED if x == 7 else SHIELD_SILVER
            put(x, y, color)
    put(7, 10, GOLD_DARK)
    put(8, 10, GOLD_DARK)
    return img


def main() -> None:
    TEX.mkdir(parents=True, exist_ok=True)
    cloth = tilt_cloth()
    board = tourney_board()
    cloth.save(TEX / "tilt_cloth.png")
    board.save(TEX / "tourney_board.png")
    if "--preview" in sys.argv:
        out = Path(sys.argv[sys.argv.index("--preview") + 1])
        preview = Image.new("RGBA", (16 * 3 * 12 + 12, 16 * 12), (40, 40, 40, 255))
        row = Image.new("RGBA", (48, 16))
        for i in range(3):
            row.paste(cloth, (i * 16, 0))
        preview.paste(row.resize((48 * 12, 16 * 12), Image.NEAREST), (0, 0))
        preview2 = Image.new("RGBA", (48 * 12 + 16 * 12 + 24, 16 * 12), (40, 40, 40, 255))
        preview2.paste(preview, (0, 0))
        preview2.paste(board.resize((16 * 12, 16 * 12), Image.NEAREST), (48 * 12 + 24, 0))
        preview2.save(out)


if __name__ == "__main__":
    main()
