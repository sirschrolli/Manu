#!/usr/bin/env python3
"""
Texturen für das Fassschloss und das leere verzauberte Buch (1.1) im Vanilla-Stil (siehe tools/item_style.py):

  * item/barrel_lock – ein Zahlenschloss: Bügel und Gehäuse aus Eisen, vorn eine Messingblende mit vier Zahlenrädchen;
  * entity/barrel_lock – dasselbe Schloss, wie es vorn am Fass hängt (ein Texel = ein Pixel des Fasses), aufgeteilt wie die Kästen
    von Minecraft: Gehäuse 4 × 4 × 2 ab (0, 0), Bügel links und rechts 1 × 2 × 1 ab (0, 6) und (4, 6), Bügel oben 3 × 1 × 1 ab (8, 6);
  * item/blank_enchanted_book – ein nachtblauer Band mit Goldrand (er kostet acht Goldmünzen), das Titelschild ist leer. Den Schimmer
    gibt das Spiel dazu.

Aufruf: python3 tools/write_textures.py lock_textures – oder mit --preview DATEI ein Übersichtsbild.
"""
from __future__ import annotations

import sys
from typing import Callable

from PIL import Image

import item_style as st

IRON = st.ramp("#8a929c", dark=0.2, light=0.94, chroma_dark=1.3)
BRASS = st.ramp("#d4a23a", dark=0.2, light=0.97, cool=25, warm=90, hue_dark=24)
IVORY = st.ramp("#ded3b4", dark=0.3, light=0.99, chroma_dark=1.5, cool=60)
NIGHT = st.ramp("#34407f", dark=0.13, light=0.74, cool=285, warm=250, chroma_light=0.7)
GOLD = st.ramp("#d6a838", dark=0.3, light=0.97, cool=30, hue_dark=25, warm=100)
RIBBON = st.ramp("#8a3fc0", dark=0.2, light=0.92, chroma_light=0.6)

# A = Eisen, B = Messing, C = die Rädchen (Elfenbein, dazwischen die dunkle Vertiefung)
BARREL_LOCK = """
................
.....345543.....
....45432443....
....53....32....
....53....32....
....53....32....
....43....21....
..345555555432..
..4ffeeeeeedc2..
..4e0l0l0l0lb2..
..4e0n0n0n0nb2..
..4d0n0n0n0mb2..
..4d0k0k0k0ja1..
..4ccccbbbbba1..
..233333322211..
................
"""

# A = Leder, B = Gold, C = Seiten und Schild, D = Lesebändchen
BLANK_BOOK = """
................
................
..3efffffffeee..
..3f544444443el.
..2f44444443dem.
..de4nnnnnm3del.
..3e4nnnnnm3dcm.
..3e4nnnnml2dcl.
..2e4mllllk2dcm.
..de41111112dcl.
..3e333332222cm.
..2d333222221bl.
..2dcccccccbbbm.
...lmlmlmlmlmlm.
.........p......
.........q......
"""


def barrel_lock_entity() -> Image.Image:
    """Das Schloss am Fass, je Kasten in Minecrafts Aufteilung (oben, unten, dann links, vorn, rechts, hinten)."""
    s = st.Spr()

    def paint(x: int, y: int, rows: tuple[str, ...]) -> None:
        for dy, row in enumerate(rows):
            for dx, ch in enumerate(row):
                s.set(x + dx, y + dy, st.CHAR_TO_PX[ch])

    # Gehäuse: vorn die vier Rädchen über der Messingblende, ringsum Eisen
    paint(2, 0, ("5555", "4444"))                       # oben
    paint(6, 0, ("2222", "1111"))                       # unten
    paint(0, 2, ("44", "33", "ed", "dc"))               # links
    paint(2, 2, ("5554", "njnj", "feed", "ddcb"))       # vorn
    paint(6, 2, ("43", "32", "dc", "cb"))               # rechts
    paint(8, 2, ("3333", "3333", "2222", "2222"))       # hinten
    # Bügel
    for x in (0, 4):
        paint(x + 1, 6, ("5",))
        paint(x + 2, 6, ("2",))
        paint(x, 7, ("4532", "3421"))
    paint(9, 6, ("555",))
    paint(12, 6, ("222",))
    paint(8, 7, ("4", ))
    paint(9, 7, ("554",))
    paint(12, 7, ("3", ))
    paint(13, 7, ("332",))
    return s.image({"A": IRON, "B": BRASS, "C": IVORY})


def build(put: Callable[[str, Image.Image], None]) -> None:
    lock = st.Spr.art(BARREL_LOCK).outline(prefer=("A", "B", "C"))
    put("item/barrel_lock", lock.image({"A": IRON, "B": BRASS, "C": IVORY}))
    put("entity/barrel_lock", barrel_lock_entity())
    book = st.Spr.art(BLANK_BOOK).outline(prefer=("A", "B", "C", "D"))
    put("item/blank_enchanted_book", book.image({"A": NIGHT, "B": GOLD, "C": IVORY, "D": RIBBON}))


if __name__ == "__main__":
    sheet: dict[str, Image.Image] = {}
    build(lambda key, img: sheet.__setitem__(key.replace("/", "_"), img))
    st.preview(sheet, sys.argv[sys.argv.index("--preview") + 1] if "--preview" in sys.argv else "lock_textures.png", zoom=12, cols=3)
