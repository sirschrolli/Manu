#!/usr/bin/env python3
"""
Texturen von Kerker und Lösegeld (3.2.4), selbst gezeichnet:

- block/jail_ledger_page: die aufgeschlagenen Seiten des Kerkerbuchs auf dem Pult – Pergament, links und rechts Zeilen in brauner
  Tinte, eine rote Initiale, in der Mitte der Falz (die Seitenkanten nehmen sich die oberen, leeren Reihen).
- block/jail_ledger_cover: der Einband – dunkles, genarbtes Leder.
- item/shackles: zwei eiserne Schellen, dazwischen ein Kettenglied.
- gui/jail_ledger: das Kerkerbuch auf dem Bildschirm – der aufgeschlagene Band wie die Chronik (tools/seal_textures.py), aber in
  schwarzbraunem Leder mit eisernen Ecken.

Aufruf (aus dem Projektordner):  python3 tools/write_textures.py jail_textures
Vorschau:                        python3 tools/jail_textures.py VORSCHAU.png
"""
from __future__ import annotations

import sys
from pathlib import Path
from typing import Callable

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import item_style as st  # noqa: E402

IRON = st.ramp("#6a6973", dark=0.2, light=0.9, cool=265, warm=60)
PAPER = st.ramp("#e6d8b2", dark=0.45, light=0.99, cool=70, warm=85)
INK = st.ramp("#4a2e1a", dark=0.25, light=0.7, cool=30, warm=50)
RED = st.ramp("#9a2a20", dark=0.25, light=0.8, cool=20, warm=40)
COVER = st.ramp("#3a2418", dark=0.2, light=0.8, cool=30, warm=45)


def page() -> Image.Image:
    """Zwei Seiten: Pergament mit Zeilen aus Tinte (links ab Spalte 3, rechts ab Spalte 9), oben eine rote Initiale, der Falz bei 7–8."""
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            n = st.smooth_noise(61, x, y, 3.0)
            c = PAPER[5 if n > 0.35 else 4]
            if x in (7, 8):
                c = PAPER[3]
            img.putpixel((x, y), c)
    # Zeilen in brauner Tinte, ungleich lang (Handschrift), unter den oberen leeren Reihen
    for row, (left, right) in enumerate(((6, 13), (7, 12), (6, 13), (5, 11), (6, 12))):
        y = 5 + row * 2
        for x in range(3, left + 1):
            if st.noise(67, x, y) < 0.8:
                img.putpixel((x, y), INK[2 if st.noise(68, x, y) < 0.5 else 3])
        for x in range(9, right + 1):
            if st.noise(69, x, y) < 0.8:
                img.putpixel((x, y), INK[2 if st.noise(70, x, y) < 0.5 else 3])
    # die Initiale oben links und ein Strich unter der Überschrift rechts
    for x, y in ((3, 3), (4, 3), (3, 4)):
        img.putpixel((x, y), RED[4])
    img.putpixel((4, 4), RED[2])
    for x in range(9, 13):
        img.putpixel((x, 3), INK[3])
    return img


def cover() -> Image.Image:
    """Dunkles Leder mit feiner Narbung."""
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            n = st.smooth_noise(71, x, y, 2.5)
            lvl = 3 if n > 0.5 else 2
            if st.noise(73, x, y) > 0.93:
                lvl = 4
            img.putpixel((x, y), COVER[lvl])
    return img


def shackles() -> st.Spr:
    """Zwei eiserne Schellen (oben links hell, unten rechts dunkel), dazwischen ein Kettenglied."""
    return st.Spr.art("""
................
................
................
.2332......2332.
245542....245542
45..54....45..54
4....4.33.4....4
4....54..45....4
45..54.33.45..54
245542....245542
.2332......2332.
..22........22..
................
................
................
................
""")


def ledger_gui() -> Image.Image:
    """Das Kerkerbuch: der aufgeschlagene Band der Chronik in schwarzbraunem Leder mit eisernen Ecken (320 × 200 in 512 × 256)."""
    import pixelart as pa
    import seal_textures as seal
    old = (seal.LEATHER, seal.GOLD)
    seal.LEATHER = [pa.hexc("#120a06"), pa.hexc("#1d110b"), pa.hexc("#2a1a10"), pa.hexc("#382417"), pa.hexc("#47301f")]
    seal.GOLD = [pa.hexc("#26262c"), pa.hexc("#44444e"), pa.hexc("#6a6a76"), pa.hexc("#9696a2"), pa.hexc("#c6c6d0")]
    try:
        book = seal._book()
    finally:
        seal.LEATHER, seal.GOLD = old
    atlas = Image.new("RGBA", (512, 256), (0, 0, 0, 0))
    atlas.alpha_composite(book, (0, 0))
    return atlas


def build(put: Callable[[str, Image.Image], None]) -> None:
    put("block/jail_ledger_page", page())
    put("block/jail_ledger_cover", cover())
    put("item/shackles", shackles().image({"A": IRON}))
    put("gui/jail_ledger", ledger_gui())


if __name__ == "__main__":
    sheet: dict[str, Image.Image] = {}
    build(lambda key, img: sheet.__setitem__(key.split("/")[-1], img) if img.width == 16 else None)
    st.preview(sheet, sys.argv[1] if len(sys.argv) > 1 else "jail_textures.png", zoom=12, cols=4)
