"""
Schautafeln der Kriecher: jede Art in ihrer Gegend, mit Namen und einer Zeile dazu.

    python3 tafel.py AUS.jpg [ART …]
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

sys.path.insert(0, str(Path(__file__).resolve().parent))
from ansehen import SCHRIFT, portrait, wiese  # noqa: E402
from gestalt import ecken, netz  # noqa: E402
from kriecher import ARTEN  # noqa: E402

# Art: (eine Zeile, Bodenfarbe, Himmel oben, Himmel unten, Drehung, Licht)
GEGEND = {
    "wald": ("packt dich mit Wurzeln", (84, 112, 52), (74, 110, 128), (158, 186, 168), 28, 1.0),
    "wueste": ("schießt Stacheln", (212, 192, 132), (92, 150, 196), (226, 214, 178), 26, 1.06),
    "schnee": ("Lawinensturm", (226, 236, 246), (112, 150, 190), (206, 222, 236), 30, 1.04),
    "dschungel": ("schleudert Sprengsamen", (66, 118, 42), (52, 104, 92), (140, 186, 140), 28, 1.0),
    "sumpf": ("entzündet Faulgas", (74, 84, 46), (70, 84, 76), (142, 152, 118), 30, 0.96),
    "kueste": ("zieht dich am Tangseil", (222, 206, 152), (74, 148, 200), (176, 214, 226), 28, 1.06),
    "berg": ("rollt dich nieder", (120, 122, 126), (96, 136, 186), (192, 208, 224), 30, 1.0),
    "hoehle": ("blind, hört dich, blendet mit Sporen", (74, 74, 80), (12, 13, 18), (34, 38, 46), 26, 0.80),
    "tiefe": ("Speere aus Kristall", (46, 46, 54), (8, 8, 14), (28, 28, 42), 26, 0.84),
    "glut": ("legt eine Glutspur", (100, 34, 34), (40, 8, 8), (104, 30, 20), 26, 0.86),
    "leere": ("steht plötzlich neben dir", (214, 216, 152), (10, 6, 18), (38, 26, 56), 26, 0.90),
    "riese": ("selten, riesig, eigener Lebensbalken", (84, 112, 52), (72, 88, 138), (238, 176, 118), 30, 1.0),
}


def tafel(aus: str, arten, spalten=3, groesse=(430, 500)) -> None:
    w, h = groesse
    fuss = 78
    zeilen = (len(arten) + spalten - 1) // spalten
    r = 8
    g = Image.new("RGB", (spalten * (w + r) + r, zeilen * (h + fuss + r) + r), (22, 20, 20))
    d = ImageDraw.Draw(g)
    gross, klein = ImageFont.truetype(SCHRIFT.format("Bold"), 31), ImageFont.truetype(SCHRIFT.format("Medium"), 21)
    for i, a in enumerate(arten):
        zeile, boden, oben, unten, yaw, licht = GEGEND[a]
        wesen = ARTEN[a][0]()
        nz = netz(wesen, wesen.info.get("fein", 0.5))
        p = ecken(nz.flaechen)[0].reshape(-1, 3)
        weit = float(np.abs(p[:, 0] * math.cos(math.radians(yaw)) + p[:, 2] * math.sin(math.radians(yaw))).max())                 # so breit steht es im Bild
        dist = max(float(p[:, 1].max()) / 16.0 * 1.62 + 1.3, weit / 16.0 * 3.5 + 1.0)
        im = portrait(nz, groesse, yaw, 9.0, himmel=(oben, unten), boden=wiese(farbe=boden, saat=i + 3), licht=licht, dist=dist)
        x, y = r + (i % spalten) * (w + r), r + (i // spalten) * (h + fuss + r)
        g.paste(im, (x, y))
        d.rectangle((x, y + h, x + w - 1, y + h + fuss - 1), fill=(44, 38, 34))
        d.text((x + 14, y + h + 8), ARTEN[a][1], font=gross, fill=(250, 226, 170))
        d.text((x + 14, y + h + 46), zeile, font=klein, fill=(226, 218, 204))
        print(a, flush=True)
    g.save(aus, quality=90)
    print(aus, g.size)


if __name__ == "__main__":
    tafel(sys.argv[1], sys.argv[2:] or list(GEGEND))
