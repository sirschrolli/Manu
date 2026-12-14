#!/usr/bin/env python3
"""
Der Vulkanausbruch (3.7.1): die frische Asche (ein heller, pudriger Belag, heller als die Asche der Aschelande, damit man ihn auch
auf dunklem Vulkangestein sieht) und die Vulkanasche (ein Häufchen grauer Asche, aus dem ein kleiner Keimling sprießt – sie ist
fruchtbar, ein Dünger wie Knochenmehl).

Aufruf (aus dem Projektordner):
    python3 tools/volcano_textures.py [VORSCHAU.png]     eine Vorschau (achtfach, beide Bilder nebeneinander)
    python3 tools/volcano_textures.py --install          schreibt die Grafiken in die Mod (wie generate_textures.py)
"""
from __future__ import annotations

import sys
from pathlib import Path
from typing import Callable

from PIL import Image

PALETTE = {
    ".": (0, 0, 0, 0),
    "L": (212, 208, 202, 255),  # Asche, Licht
    "l": (186, 182, 176, 255),  # Asche, hell
    "m": (160, 155, 150, 255),  # Asche
    "d": (128, 123, 119, 255),  # Asche, Schatten
    "D": (96, 92, 90, 255),     # Asche, tiefer Schatten
    "k": (66, 62, 62, 255),     # Kohlekrümel
    "g": (124, 184, 70, 255),   # Keimling, Licht
    "G": (80, 138, 46, 255),    # Keimling
    "s": (64, 108, 38, 255),    # Stängel
}

# Ein Häufchen Asche, von links oben beleuchtet, mit ein paar Kohlekrümeln; obenauf ein Keimling mit zwei Blättern.
HEAP = [
    "................",
    "................",
    ".....ggg.GG.....",
    "......ggsG......",
    "........s.......",
    "........s.......",
    "......LLsl......",
    ".....LLllmm.....",
    "....LLlklmmd....",
    "...LllllmmmdD...",
    "..lllmlmmkmddD..",
    ".llklmmmmmdddDD.",
    ".lmmmmmmdmddkdD.",
    "..ddddddddddDD..",
    "................",
    "................",
]


def art(rows: list[str]) -> Image.Image:
    img = Image.new("RGBA", (len(rows[0]), len(rows)), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            img.putpixel((x, y), PALETTE[ch])
    return img


def _hash(x: int, y: int, seed: int) -> float:
    h = (x * 374761393 + y * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    h ^= h >> 16
    return (h & 0xFFFF) / 65535.0


def _smooth(x: int, y: int, cell: int, seed: int) -> float:
    """Wertrauschen, das sich über die Kachelgrenze fortsetzt (16 ist ein Vielfaches jeder Zellgröße)."""
    n = 16 // cell
    gx, gy = x / cell, y / cell
    x0, y0 = int(gx), int(gy)
    fx, fy = gx - x0, gy - y0
    fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)

    def v(i: int, j: int) -> float:
        return _hash(i % n, j % n, seed)

    a = v(x0, y0) + (v(x0 + 1, y0) - v(x0, y0)) * fx
    b = v(x0, y0 + 1) + (v(x0 + 1, y0 + 1) - v(x0, y0 + 1)) * fx
    return a + (b - a) * fy


def fresh_ash() -> Image.Image:
    """
    Frische Asche: ein Hauch, kein Teppich – hellgraue Flocken in weichen Flecken, dazwischen frei (durchsichtig), so dass Gras und
    Gestein darunter durchscheinen; in der Mitte der Flecken heller, am Rand dunkler, dazu vereinzelte Krümel (nahtlos kachelbar).
    """
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            v = 0.45 * _smooth(x, y, 8, 7) + 0.35 * _smooth(x, y, 4, 11) + 0.2 * _smooth(x, y, 2, 13)
            cover = v + (_hash(x, y, 3) - 0.5) * 0.36
            if cover < 0.44:
                if _hash(x, y, 31) > 0.9:   # eine einzelne Flocke in der Lücke
                    base = 170
                else:
                    continue
            else:
                base = 146 + int(min(1.0, (cover - 0.44) * 2.4) * 58)
            if _hash(x, y, 19) > 0.95:      # ein dunkler Krümel
                base -= 46
            r, g, b = base + 2, base - 1, base - 6
            img.putpixel((x, y), (max(0, min(255, r)), max(0, min(255, g)), max(0, min(255, b)), 255))
    return img


def build(put: Callable[[str, Image.Image], None]) -> None:
    put("block/fresh_ash", fresh_ash())
    put("item/volcanic_ash", art(HEAP))


if __name__ == "__main__":
    images: dict[str, Image.Image] = {}
    build(lambda key, img: images.__setitem__(key, img))
    if "--install" in sys.argv:
        root = Path(__file__).resolve().parent.parent / "src" / "main" / "resources" / "assets" / "kingdomsatwar" / "textures"
        for key, img in images.items():
            target = root / f"{key}.png"
            target.parent.mkdir(parents=True, exist_ok=True)
            img.save(target)
        print(len(images), "Grafiken des Vulkans geschrieben")
    elif len(sys.argv) > 1:
        sheet = Image.new("RGBA", (16 * 8 * 3 + 16, 16 * 8), (40, 40, 48, 255))
        sheet.paste(images["item/volcanic_ash"].resize((128, 128), Image.NEAREST), (0, 0), images["item/volcanic_ash"].resize((128, 128), Image.NEAREST))
        tile = images["block/fresh_ash"]
        tiled = Image.new("RGBA", (32, 16))
        for i in range(2):
            tiled.paste(tile, (i * 16, 0))
        sheet.paste(tiled.resize((256, 128), Image.NEAREST), (144, 0))
        sheet.save(sys.argv[1])
