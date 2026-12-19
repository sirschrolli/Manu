#!/usr/bin/env python3
"""
Bilder der besonderen Dungeonräume (3.3.1), alles selbst gezeichnet (textures/block/, je 16 x 16):

  * sacrifice_altar_side / _top: dunkler Basalt mit eingeschlagenen Runen, die rote Rinnen füllen; oben eine Mulde mit Rand;
  * sacrifice_altar_blood / _blood_dry: frisches Blut, glänzend (trocken: eine braunrote Kruste);
  * wishing_well_water / _dry: tiefes Wasser mit Wellen, auf dem Grund Münzen aus Bronze, Silber und Gold (versiegt: Schlamm).

Die Bibliothek der Tiefe braucht keine eigenen Bilder: Sie nutzt das Drehregal und das lockere Buch der Geheimgänge (3.2.3).

Aufruf (aus dem Projektordner):
    python3 tools/dungeon_room_textures.py              # schreibt alle Bilder
    python3 tools/dungeon_room_textures.py --preview D  # nur eine Vorschau nach D
"""
from __future__ import annotations

import random
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src" / "main" / "resources" / "assets" / "kingdomsatwar" / "textures" / "block"

BASALT = [(22, 20, 24), (34, 31, 36), (46, 42, 48), (60, 55, 62), (76, 70, 78)]
BLOOD = [(58, 0, 8), (96, 4, 14), (138, 10, 24), (178, 22, 36), (220, 60, 70), (250, 140, 140)]
CRUST = [(40, 16, 12), (58, 24, 18), (76, 34, 24), (92, 44, 30)]
WATER = [(10, 26, 58), (16, 40, 86), (24, 58, 118), (40, 84, 150), (90, 140, 200), (170, 210, 240)]
MUD = [(36, 28, 20), (50, 40, 28), (64, 52, 36), (80, 66, 46)]
GOLD = [(160, 108, 22), (214, 160, 44), (255, 228, 128)]
SILVER = [(130, 136, 146), (184, 190, 200), (236, 240, 246)]
BRONZE = [(124, 80, 34), (168, 116, 54), (220, 168, 100)]


def img() -> Image.Image:
    return Image.new("RGBA", (16, 16), (0, 0, 0, 255))


def put(im: Image.Image, x: int, y: int, c) -> None:
    if 0 <= x < 16 and 0 <= y < 16:
        im.putpixel((x, y), tuple(c) + (255,))


def pick(rng: random.Random, pal, base: int) -> tuple[int, int, int]:
    k = base + (1 if rng.random() < 0.3 else 0) - (1 if rng.random() < 0.25 else 0)
    return pal[max(0, min(len(pal) - 1, k))]


def altar_side() -> Image.Image:
    rng = random.Random(3311)
    im = img()
    for y in range(16):
        for x in range(16):
            put(im, x, y, pick(rng, BASALT, 2))
    # die Platte oben (Zeilen 3..5) heller, mit dunkler Fuge darunter
    for x in range(16):
        put(im, x, 3, BASALT[4])
        put(im, x, 6, BASALT[0])
    # Runen: rote Rinnen im Sockel
    rune = ["x.x.xx.x.xx", ".x..x..xx..", "xxx.x..x.x."]
    for j, row in enumerate(rune):
        for i, ch in enumerate(row):
            if ch == "x":
                put(im, 3 + i, 9 + j, BLOOD[2] if j != 1 else BLOOD[1])
    for x in range(16):
        put(im, x, 15, BASALT[0])
    return im


def altar_top() -> Image.Image:
    rng = random.Random(3312)
    im = img()
    for y in range(16):
        for x in range(16):
            c = pick(rng, BASALT, 2)
            if x in (0, 15) or y in (0, 15):
                c = BASALT[3]
            put(im, x, y, c)
    # der Rand der Mulde
    for i in range(3, 13):
        for (x, y) in [(i, 3), (i, 12), (3, i), (12, i)]:
            put(im, x, y, BASALT[0])
    # Blutspritzer am Rand
    for (x, y) in [(2, 6), (13, 9), (6, 13), (9, 2), (1, 12)]:
        put(im, x, y, BLOOD[1])
    return im


def blood(fresh: bool) -> Image.Image:
    rng = random.Random(3313 if fresh else 3314)
    im = img()
    for y in range(16):
        for x in range(16):
            if fresh:
                c = pick(rng, BLOOD, 2 + (1 if (x + 2 * y) % 7 == 0 else 0))
            else:
                c = pick(rng, CRUST, 1 + (1 if (x * 3 + y) % 5 == 0 else 0))
            put(im, x, y, c)
    if fresh:
        for (x, y) in [(4, 4), (5, 4), (10, 7), (7, 11), (12, 12)]:
            put(im, x, y, BLOOD[5])
    else:
        x, y = 2, 3
        for _ in range(16):
            put(im, x, y, CRUST[0])
            x = min(15, x + 1)
            y = max(0, min(15, y + rng.choice((-1, 0, 1))))
    return im


def well(dry: bool) -> Image.Image:
    rng = random.Random(3315 if not dry else 3316)
    im = img()
    for y in range(16):
        for x in range(16):
            if dry:
                put(im, x, y, pick(rng, MUD, 1))
            else:
                wave = (x + y * 2) % 9 == 0 or (x * 2 - y) % 11 == 0
                put(im, x, y, WATER[4] if wave else pick(rng, WATER, 2))
    coins = [(3, 4, GOLD), (11, 3, SILVER), (6, 11, BRONZE), (12, 10, GOLD), (8, 7, BRONZE)]
    for (x, y, pal) in coins:
        shade = 0 if not dry else 0
        put(im, x, y, pal[1 + shade])
        put(im, x + 1, y, pal[2] if not dry else pal[1])
        put(im, x, y + 1, pal[0])
        put(im, x + 1, y + 1, pal[1])
    if not dry:
        for (x, y) in [(2, 9), (9, 1), (14, 6), (5, 14)]:
            put(im, x, y, WATER[5])
    return im


def all_textures() -> dict[str, Image.Image]:
    return {
        "sacrifice_altar_side": altar_side(),
        "sacrifice_altar_top": altar_top(),
        "sacrifice_altar_blood": blood(True),
        "sacrifice_altar_blood_dry": blood(False),
        "wishing_well_water": well(False),
        "wishing_well_dry": well(True),
    }


def main() -> None:
    textures = all_textures()
    if len(sys.argv) > 2 and sys.argv[1] == "--preview":
        out = Path(sys.argv[2])
        out.mkdir(parents=True, exist_ok=True)
        sheet = Image.new("RGBA", (len(textures) * 136, 136), (40, 40, 40, 255))
        for k, (name, im) in enumerate(textures.items()):
            sheet.paste(im.resize((128, 128), Image.NEAREST), (k * 136 + 4, 4))
        sheet.save(out / "rooms_preview.png")
        print(out / "rooms_preview.png")
        return
    for name, im in textures.items():
        im.save(TEX / (name + ".png"))
        print(name)


if __name__ == "__main__":
    main()
