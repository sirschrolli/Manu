#!/usr/bin/env python3
"""
Texturen der Herberge (3.2.6), selbst gezeichnet:

- block/inn_register_page: die aufgeschlagenen Seiten des Gästebuchs – helles Papier, Spalten mit Namen und Zahlen in Tinte,
  oben links ein kleines Haus als Zeichen der Herberge, in der Mitte der Falz.
- block/inn_register_cover: der Einband – grünes Leder mit Messingecken.
- block/inn_brass: poliertes Messing (Glocke auf dem Pult).
- item/room_key: ein Messingschlüssel, am Ring ein Holzanhänger mit eingebrannter Nummer.
- mob_effect/well_rested: „Ausgeruht“ – eine Mondsichel, daneben zwei Zs.

Aufruf (aus dem Projektordner):  python3 tools/write_textures.py inn_textures
Vorschau:                        python3 tools/inn_textures.py VORSCHAU.png
"""
from __future__ import annotations

import sys
from pathlib import Path
from typing import Callable

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import item_style as st  # noqa: E402
from relic_textures import icon  # noqa: E402

PAPER = st.ramp("#ece0bf", dark=0.45, light=0.99, cool=70, warm=85)
INK = st.ramp("#3a2a1c", dark=0.2, light=0.7, cool=30, warm=50)
RED = st.ramp("#9a2a20", dark=0.25, light=0.8, cool=20, warm=40)
GREEN = st.ramp("#2f5a34", dark=0.2, light=0.85, cool=200, warm=95)
BRASS = st.ramp("#c89a3a", dark=0.3, light=0.97, cool=40, warm=95)
WOOD = st.ramp("#8a5c32", dark=0.25, light=0.85, cool=30, warm=70)
STRING = st.ramp("#b8a27a", dark=0.35, light=0.9, cool=60, warm=80)


def page() -> Image.Image:
    """Zwei Seiten: Papier, links und rechts Zeilen (ein Name, dahinter eine kurze Zahl), oben links das Haus, der Falz bei 7–8."""
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            n = st.smooth_noise(91, x, y, 3.0)
            c = PAPER[5 if n > 0.35 else 4]
            if x in (7, 8):
                c = PAPER[3]
            img.putpixel((x, y), c)
    # das Haus der Herberge oben links (rote Initiale): Dach und Mauer
    for x, y, lvl in ((3, 3, 4), (2, 4, 4), (3, 4, 3), (4, 4, 4), (2, 5, 2), (4, 5, 2)):
        img.putpixel((x, y), RED[lvl])
    img.putpixel((3, 5), INK[2])
    # eine Überschrift rechts
    for x in range(9, 13):
        img.putpixel((x, 3), INK[3])
    # Zeilen: Name (lang), Lücke, Zahl (kurz) – ungleich wie Handschrift
    rows = ((2, 4, 6), (2, 5, 6), (2, 3, 6), (2, 4, 6))
    for row, (start, name_end, num) in enumerate(rows):
        y = 7 + row * 2
        for x in range(start, name_end + 1):
            if st.noise(93, x, y) < 0.85:
                img.putpixel((x, y), INK[2 if st.noise(94, x, y) < 0.5 else 3])
        img.putpixel((num, y), INK[2])
    for row in range(4):
        y = 5 + row * 2
        end = 12 if row % 2 == 0 else 11
        for x in range(9, end + 1):
            if x == end - 2:
                continue
            if st.noise(95, x, y) < 0.85:
                img.putpixel((x, y), INK[2 if st.noise(96, x, y) < 0.5 else 3])
    return img


def cover() -> Image.Image:
    """Grünes Leder mit feiner Narbung, die Ecken mit Messing beschlagen."""
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            n = st.smooth_noise(97, x, y, 2.5)
            lvl = 4 if n > 0.5 else 3
            if st.noise(98, x, y) > 0.93:
                lvl = 5
            img.putpixel((x, y), GREEN[lvl])
    for cx, cy in ((0, 0), (15, 0), (0, 15), (15, 15)):
        dx = 1 if cx == 0 else -1
        dy = 1 if cy == 0 else -1
        for x, y, lvl in ((cx, cy, 5), (cx + dx, cy, 4), (cx, cy + dy, 4)):
            img.putpixel((x, y), BRASS[lvl])
    return img


def brass() -> Image.Image:
    """Poliertes Messing: oben links hell, unten rechts dunkler, ein paar Glanzpunkte."""
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            t = (x + y) / 30.0
            lvl = 5 if t < 0.3 else 4 if t < 0.65 else 3
            if st.noise(99, x, y) > 0.95:
                lvl = 6
            img.putpixel((x, y), BRASS[lvl])
    return img


def room_key() -> Image.Image:
    """Ein Messingschlüssel (der Ring oben links, der Bart unten rechts), am Ring an einer Schnur ein Holzanhänger mit einer Nummer."""
    art = """
................
...2443.........
..35..54........
..4....5........
..3....4........
..23..445.......
...3443.45......
.........45.....
..........45....
...........45...
............45..
...........3.45.
..........343.4.
...........3.3..
................
................
"""
    key = st.Spr.art(art).image({"A": BRASS})
    tag = st.Spr.art("""
................
................
................
................
................
................
..s.............
..s.............
.bab............
bcccb...........
bcNcb...........
bcNcb...........
bcccb...........
.bbb............
................
................
""", legend={"a": ("W", 1), "b": ("W", 2), "c": ("W", 4), "N": ("W", 0), "s": ("S", 3)}).image(
        {"W": WOOD, "S": STRING})
    out = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    out.alpha_composite(tag)
    out.alpha_composite(key)
    return out


WELL_RESTED = """
..................
......ooooo.......
....oohhcco.......
...ohhcco.........
..ohhco.......oooo
..ohco.........oo.
.ohcbo........oo..
.ohcbo.......oooo.
.ohcbo............
.ocbbo.....ooo....
.ocbbbo.......o...
..obbbbo.....o....
..oabbbboo..ooo...
...oaabbbbbo......
....ooaaaaoo......
......oooo........
..................
..................
"""


def build(put: Callable[[str, Image.Image], None]) -> None:
    put("block/inn_register_page", page())
    put("block/inn_register_cover", cover())
    put("block/inn_brass", brass())
    put("item/room_key", room_key())
    put("mob_effect/well_rested", icon(WELL_RESTED, {"o": "#3a2a10", "a": "#b0782a", "b": "#e0a840", "c": "#f6d27a", "h": "#fff4cc"}))


if __name__ == "__main__":
    sheet: dict[str, Image.Image] = {}
    build(lambda key, img: sheet.__setitem__(key.split("/")[-1], img))
    st.preview(sheet, sys.argv[1] if len(sys.argv) > 1 else "inn_textures.png", zoom=12, cols=5)
