#!/usr/bin/env python3
"""
Texturen der Geheimgänge (3.2.3), selbst gezeichnet:

- block/secret_iron: geschmiedetes Eisen für die Wandleuchter (jedes Teil schneidet sich seinen Ausschnitt heraus, darum
  gleichmäßig: dunkles Eisen mit gehämmerten Flecken, hier und da ein heller Grat).
- block/secret_book: das lockere Buch im Regal – links der Rücken (rotes Leder mit zwei Goldbünden, Spalten 0–1), daneben der
  Deckel (Spalten 4–9) und rechts die Seiten (cremefarben mit Linien, Spalten 10–15).
- item/secret_shelf: das Drehregal im Inventar, schmal und hoch wie eine Tür, mit bunten Buchrücken.
- item/candle_sconce, item/torch_sconce: die Wandleuchter von der Seite – Wandplatte, Arm, Kerze auf der Tropfschale bzw. Fackel
  im Ring, mit Flamme.

Aufruf (aus dem Projektordner):  python3 tools/write_textures.py secret_textures
Vorschau:                        python3 tools/secret_textures.py VORSCHAU.png
"""
from __future__ import annotations

import sys
from pathlib import Path
from typing import Callable

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import item_style as st  # noqa: E402

IRON = st.ramp("#6a6973", dark=0.2, light=0.86, cool=265, warm=60)
LEATHER = st.ramp("#8e2a26", dark=0.2, light=0.8, cool=20, warm=40)
GOLD = st.ramp("#d6a53a", dark=0.3, light=0.97, cool=30, warm=85)
PAPER = st.ramp("#e8dcb8", dark=0.45, light=0.99, cool=70, warm=85)
WOOD = st.ramp("#9c7a48", dark=0.22, light=0.9, cool=40, warm=70)
WAX = st.ramp("#efe6cf", dark=0.45, light=0.99, cool=80, warm=85)
FLAME = st.fixed("#7a2a08", "#b8460c", "#e0700f", "#f59a1a", "#ffc23a", "#ffe27a", "#fffbe0")
TORCH = st.ramp("#7a5630", dark=0.2, light=0.85, cool=40, warm=70)
BLUE = st.ramp("#2f4f8f", dark=0.2, light=0.85)
GREEN = st.ramp("#3d6e33", dark=0.2, light=0.85)
PURPLE = st.ramp("#6a3a7a", dark=0.2, light=0.85)


def iron() -> Image.Image:
    """Dunkles, gehämmertes Eisen: ruhige Wellen, ein paar helle Grate, ein paar dunkle Narben."""
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            n = st.smooth_noise(41, x, y, 3.0)
            lvl = 4 if n > 0.55 else 3
            if n > 0.82:
                lvl = 5
            r = st.noise(43, x, y)
            if r < 0.06:
                lvl = 2
            elif r > 0.96:
                lvl = 6
            img.putpixel((x, y), IRON[lvl])
    return img


def book() -> Image.Image:
    """Rücken (Spalten 0–1, zwei Goldbünde), ein dunkler Falz (2–3), Deckel (4–9) und Seiten (10–15)."""
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            if x <= 1:
                c = GOLD[5 if x == 0 else 3] if y in (3, 12) else LEATHER[4 if x == 0 else 3]
                if y in (2, 4, 11, 13):
                    c = LEATHER[2]
                if y in (7, 8) and x == 0:
                    c = GOLD[4]
            elif x <= 3:
                c = LEATHER[2 if x == 2 else 1]
            elif x <= 9:
                c = LEATHER[3 if st.noise(47, x, y) < 0.8 else 2]
                if x == 4 or y in (0, 15):
                    c = LEATHER[2]
            else:
                c = PAPER[5 if (y % 2 == 0) else 4]
                if x in (10, 15):
                    c = PAPER[3]
            img.putpixel((x, y), c)
    return img


def shelf() -> st.Spr:
    """Das Drehregal: ein schmaler, hoher Rahmen aus Holz mit zwei Böden je Hälfte und bunten Buchrücken dazwischen."""
    return st.Spr.art("""
...5555555555...
...4111111114...
...4hcEOa1cg4...
...4ibFPbqdh4...
...4ibFPbrdh4...
...4333333334...
...4caJ1qgOd4...
...4dbKhrhPc4...
...4dbKirhPd4...
...4333333334...
...4hc1EaqOg4...
...4idqFbrPh4...
...4idrFbrPh4...
...4333333334...
...3222222223...
................
""", legend={"h": ("C", 5), "i": ("C", 3), "c": ("B", 5), "d": ("B", 3), "a": ("B", 4), "b": ("B", 2),
             "g": ("G", 5), "O": ("G", 4), "P": ("G", 2), "q": ("D", 5), "r": ("D", 3),
             "E": ("E", 5), "F": ("E", 3), "J": ("F", 5), "K": ("F", 3)})


def candle_sconce() -> st.Spr:
    """Von der Seite: rechts die Wandplatte, der Arm nach links, die Tropfschale, darauf die Kerze mit Flamme."""
    return st.Spr.art("""
................
.......E........
......EGE.......
......FGF.......
.......1........
......mnl.......
......mnl.......
......mnl.......
......mnl.....43
......lmk.....42
....45555554..42
.....233332...42
.......44.....42
........3444442.
..............2.
................
""", legend={"m": ("B", 5), "n": ("B", 6), "l": ("B", 4), "k": ("B", 3)})


def torch_sconce() -> st.Spr:
    """Von der Seite: rechts die Wandplatte, der Arm, ein Ring – darin schräg die Fackel mit Flamme."""
    return st.Spr.art("""
................
...E............
..EGE...........
..FGF...........
...Fk...........
...hhj..........
....hj..........
.....hj.........
.....4hj4.......
.....34443....43
......233.....42
.......3444444.2
..............42
..............32
...............2
................
""", legend={"h": ("C", 4), "j": ("C", 2), "k": ("C", 1)})


def build(put: Callable[[str, Image.Image], None]) -> None:
    put("block/secret_iron", iron())
    put("block/secret_book", book())
    put("item/secret_shelf", shelf().image({"A": WOOD, "B": LEATHER, "C": BLUE, "D": GREEN, "E": GOLD, "F": PURPLE, "G": PAPER}))
    put("item/candle_sconce", candle_sconce().image({"A": IRON, "B": WAX, "E": FLAME}))
    put("item/torch_sconce", torch_sconce().image({"A": IRON, "C": TORCH, "E": FLAME}))


if __name__ == "__main__":
    sheet: dict[str, Image.Image] = {}
    build(lambda key, img: sheet.__setitem__(key.split("/")[-1], img))
    st.preview(sheet, sys.argv[1] if len(sys.argv) > 1 else "secret_textures.png", zoom=12, cols=5)
