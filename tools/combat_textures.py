#!/usr/bin/env python3
"""
Die Kampfstile (1.0 Beta 8): das Zeichen des Zustands „Zerbeulte Rüstung“ (18 x 18) – ein eiserner Brustpanzer mit einer
eingeschlagenen Delle und einem Riss quer hindurch, wie ihn der Rüstungsbrecher eines Monsters hinterlässt.

Aufruf (aus dem Projektordner):
    python3 tools/combat_textures.py [VORSCHAU.png]     eine Vorschau (zwölffach)
    python3 tools/combat_textures.py --install          schreibt das Zeichen in die Mod (wie generate_textures.py)
"""
from __future__ import annotations

import sys
from pathlib import Path
from typing import Callable

from PIL import Image

CLEAR = (0, 0, 0, 0)

# o Umriss, h Glanz, l hell, m Mitte, d dunkel, k Riss, s Schatten der Delle, w Glanzkante unter der Delle
DENTED_COLORS = {
    "o": (34, 36, 44, 255),
    "h": (236, 240, 246, 255),
    "l": (198, 205, 215, 255),
    "m": (156, 165, 178, 255),
    "d": (108, 116, 130, 255),
    "k": (24, 24, 30, 255),
    "s": (84, 90, 104, 255),
    "w": (250, 252, 255, 255),
}

DENTED = """
..................
..oooo......oooo..
.ohhlmo....ohlmdo.
.ohllmmoooommmmdo.
.ohllllllllllmmdo.
..ohllllllllllmo..
..ohlllkllllllmo..
...ohlllkklllmo...
...ohllllksslmo...
...ohlllklsmwmo...
...ohlllkllwwmo...
...ohllkklllmmo...
...ohlllkllmmdo...
...ohlmmmkmmddo...
....ommmmkmddo....
.....oooooooo.....
..................
..................
"""


def art(rows: list[str], colors: dict[str, tuple[int, int, int, int]]) -> Image.Image:
    img = Image.new("RGBA", (len(rows[0]), len(rows)), CLEAR)
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != ".":
                img.putpixel((x, y), colors[ch])
    return img


def dented() -> Image.Image:
    rows = DENTED[1:].rstrip("\n").split("\n")
    assert len(rows) == 18 and all(len(r) == 18 for r in rows), [len(r) for r in rows]
    return art(rows, DENTED_COLORS)


def build(put: Callable[[str, Image.Image], None]) -> None:
    put("mob_effect/dented_armor", dented())


if __name__ == "__main__":
    images: dict[str, Image.Image] = {}
    build(lambda key, img: images.__setitem__(key, img))
    if "--install" in sys.argv:
        root = Path(__file__).resolve().parent.parent / "src" / "main" / "resources" / "assets" / "kingdomsatwar" / "textures"
        for key, img in images.items():
            target = root / f"{key}.png"
            target.parent.mkdir(parents=True, exist_ok=True)
            img.save(target)
        print(len(images), "Zeichen der Kampfstile geschrieben")
    elif len(sys.argv) > 1:
        zoom = 12
        sheet = Image.new("RGBA", (len(images) * (18 * zoom + 12) + 12, 18 * zoom + 24), (139, 139, 139, 255))
        x = 12
        for img in images.values():
            sheet.alpha_composite(img.resize((img.width * zoom, img.height * zoom), Image.NEAREST), (x, 12))
            x += 18 * zoom + 12
        sheet.save(sys.argv[1])
