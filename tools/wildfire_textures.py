#!/usr/bin/env python3
"""
Der Waldbrand (3.7.4): der Brandboden (oben verkohlte Erde voller Asche mit Kohlestückchen, an den Seiten Erde unter einer schwarzen
Kruste) und das Weidenröschen (ein schlanker Stängel mit schmalen Blättern, oben eine Kerze aus purpurnen Blüten, ganz oben Knospen).

Aufruf (aus dem Projektordner):
    python3 tools/wildfire_textures.py [VORSCHAU.png]     eine Vorschau (achtfach, die Bilder nebeneinander)
    python3 tools/wildfire_textures.py --install          schreibt die Grafiken in die Mod (wie generate_textures.py)
"""
from __future__ import annotations

import sys
from pathlib import Path
from typing import Callable

from PIL import Image

FLOWER_PALETTE = {
    ".": (0, 0, 0, 0),
    "W": (250, 184, 226, 255),  # Blüte, Glanz
    "p": (236, 122, 194, 255),  # Blüte, hell
    "P": (212, 70, 160, 255),   # Blüte
    "M": (164, 44, 124, 255),   # Blüte, Schatten
    "b": (178, 72, 122, 255),   # Knospe
    "B": (132, 36, 86, 255),    # Knospe, dunkel
    "s": (112, 150, 62, 255),   # Stängel, hell
    "S": (74, 108, 44, 255),    # Stängel
    "l": (122, 172, 80, 255),   # Blatt, Licht
    "L": (84, 136, 58, 255),    # Blatt
    "D": (54, 94, 40, 255),     # Blatt, Schatten
}

# Ein Weidenröschen: unten schmale Blätter, die nach oben kleiner werden, oben eine lange Kerze aus Blüten (unten offen, oben
# Knospen), daneben ein zweiter, kürzerer Trieb.
FIREWEED = [
    "........b.......",
    ".......bBb......",
    "........B.......",
    ".......pMb......",
    "......pPBPp.....",
    "......WPsPM.....",
    ".....pPMsMPp....",
    "......PpsPW..b..",
    ".....WPMsMPp.Bb.",
    "......pPsP..pMp.",
    "...l...DsL..PsW.",
    "..lLD.LlsDl..s..",
    "....LDl.SlDL.sD.",
    ".....D..SDL..S..",
    "........S...lS..",
    "........S....S..",
]


def art(rows: list[str], palette: dict) -> Image.Image:
    img = Image.new("RGBA", (len(rows[0]), len(rows)), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            img.putpixel((x, y), palette[ch])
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


def _clamp(c: tuple[int, int, int]) -> tuple[int, int, int, int]:
    return tuple(max(0, min(255, int(v))) for v in c) + (255,)


def _char(x: int, y: int) -> tuple[int, int, int, int]:
    """Ein Pixel verkohlter Erde: dunkles Braungrau, in Flecken hellgraue Asche, dazu schwarze Kohlestückchen (nahtlos kachelbar)."""
    ash = 0.55 * _smooth(x, y, 8, 21) + 0.3 * _smooth(x, y, 4, 23) + 0.15 * _hash(x, y, 25)
    base = 40 + 14 * _smooth(x, y, 4, 27) + 10 * (_hash(x, y, 29) - 0.5)
    r, g, b = base + 8, base + 1, base - 3
    if ash > 0.7:
        # Asche: je dichter, desto heller
        k = min(1.0, (ash - 0.7) * 4.0)
        grey = 96 + 50 * k + 14 * (_hash(x, y, 31) - 0.5)
        r, g, b = grey + 2, grey, grey - 4
    elif ash > 0.64 and _hash(x, y, 37) > 0.5:
        r, g, b = 82, 78, 74          # ein Ascheflöckchen am Rand eines Flecks
    if _hash(x, y, 33) > 0.9:
        r, g, b = 26, 22, 22          # ein Stückchen Holzkohle
    elif _hash(x, y, 35) > 0.965:
        r, g, b = 104, 66, 44         # ein wenig angesengte Erde
    return _clamp((r, g, b))


def burnt_top() -> Image.Image:
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            img.putpixel((x, y), _char(x, y))
    return img


def _dirt(x: int, y: int) -> tuple[int, int, int, int]:
    """Erde: warmes Braun, gefleckt, mit hellen und dunklen Krümeln."""
    v = 0.6 * _smooth(x, y, 4, 41) + 0.4 * _hash(x, y, 43)
    r, g, b = 112 + 40 * v, 78 + 30 * v, 52 + 22 * v
    if _hash(x, y, 45) > 0.9:
        r, g, b = 84, 58, 39
    elif _hash(x, y, 47) > 0.93:
        r, g, b = 168, 122, 84
    return _clamp((r, g, b))


def burnt_side() -> Image.Image:
    """Oben eine schwarze Kruste mit Asche (unregelmäßig zwei bis fünf Pixel tief), darunter Erde, die nach oben dunkler wird."""
    img = Image.new("RGBA", (16, 16))
    for x in range(16):
        depth = 2 + int(_smooth(x, 0, 4, 51) * 3.2 + _hash(x, 0, 53) * 1.2)
        for y in range(16):
            if y < depth:
                # die Kruste: fast schwarz, hier und da ein Ascheflöckchen
                base = 36 + 12 * _hash(x, y, 55)
                if _hash(x, y, 57) > 0.72:
                    base = 92 + 34 * _hash(x, y, 59)
                img.putpixel((x, y), _clamp((base + 4, base, base - 3)))
            else:
                r, g, b, _ = _dirt(x, y)
                # gleich unter der Kruste ist die Erde angesengt
                f = 0.62 if y == depth else 0.82 if y == depth + 1 else 1.0
                img.putpixel((x, y), _clamp((r * f, g * f, b * f)))
    return img


def build(put: Callable[[str, Image.Image], None]) -> None:
    put("block/burnt_soil_top", burnt_top())
    put("block/burnt_soil_side", burnt_side())
    put("block/fireweed", art(FIREWEED, FLOWER_PALETTE))


if __name__ == "__main__":
    images: dict[str, Image.Image] = {}
    build(lambda key, img: images.__setitem__(key, img))
    if "--install" in sys.argv:
        root = Path(__file__).resolve().parent.parent / "src" / "main" / "resources" / "assets" / "kingdomsatwar" / "textures"
        for key, img in images.items():
            target = root / f"{key}.png"
            target.parent.mkdir(parents=True, exist_ok=True)
            img.save(target)
        print(len(images), "Grafiken des Waldbrands geschrieben")
    elif len(sys.argv) > 1:
        sheet = Image.new("RGBA", (16 * 8 * 4 + 48, 16 * 8), (40, 44, 40, 255))
        x = 0
        for key in ("block/fireweed", "block/burnt_soil_top", "block/burnt_soil_side"):
            big = images[key].resize((128, 128), Image.NEAREST)
            sheet.paste(big, (x, 0), big)
            x += 144
        # der Boden gekachelt (zwei mal zwei), damit man die Nähte sieht
        tiled = Image.new("RGBA", (32, 32))
        for i in range(2):
            for j in range(2):
                tiled.paste(images["block/burnt_soil_top"], (i * 16, j * 16))
        sheet.paste(tiled.resize((128, 128), Image.NEAREST), (x, 0))
        sheet.save(sys.argv[1])
