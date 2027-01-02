#!/usr/bin/env python3
"""Berittener Kampf (2.5.2): die Ritterlanze und die Stechpuppe.

  * item/knight_lance          – das Bild im Inventar (schräg wie die Speere von Minecraft): eiserne Kappe, Lederwicklung,
                                 Eisenring, die Brechscheibe als Trichter, der Schaft aus Eschenholz, Tülle und Spitze
  * item/knight_lance_pennant  – die zweite Ebene einer gefärbten Lanze (weiß, nimmt die Farbe an): Spirale und Wimpel
  * item/knight_lance_model    – der Atlas für das 3D-Modell in der Hand (Holz, Leder, Eisen, Stahl der Brechscheibe, Spitze)
  * item/knight_lance_paint    – Spirale (vier Spalten, je Seite des Schafts um eine Viertelwindung versetzt) und Wimpel mit
                                 Schwalbenschwanz für das 3D-Modell (weiß, nimmt die Farbe an)
  * item/quintain              – die Stechpuppe im Inventar
  * entity/quintain/quintain   – die Stechpuppe (128 x 64, Würfel wie QuintainModel)

Aufruf: python3 tools/lance_textures.py [--preview DATEI]
"""
from __future__ import annotations

import math
import os
import random
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import item_style as st  # noqa: E402
from sea_textures import _diagonal_art  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TEX = os.path.join(ROOT, "src/main/resources/assets/kingdomsatwar/textures")
CLEAR = (0, 0, 0, 0)

STEEL = st.ramp("#aab3bf", dark=0.28, light=0.98, cool=255, warm=230, chroma_light=0.3)
WOOD = st.ramp("#b98a55", dark=0.27, light=0.9, cool=40, warm=80)
LEATHER = st.ramp("#7c4a2b", dark=0.2, light=0.72, cool=25, warm=60)
IRON = st.ramp("#6b707a", dark=0.2, light=0.82, cool=250, warm=230, chroma_light=0.3)
CLOTH = st.fixed("#3c3c3c", "#5e5e5e", "#838383", "#ababab", "#d2d2d2", "#efefef", "#ffffff")


def render(art, ramps, prefer=("A", "B", "C", "D", "E", "F")):
    s = st.Spr.art(art) if isinstance(art, str) else art
    return s.outline(prefer=prefer).image(ramps)


def rgb(h, a=255):
    return st.hexc(h, a)


# =============================================================================
# Die Ritterlanze im Inventar
# =============================================================================

def lance_profile(t: float, off: float):
    if t < 0.045:  # eiserne Kappe
        return [(0.95, "s" if off < 0 else "q")]
    if t < 0.19:  # Lederwicklung in Windungen
        band = int(t * 55) % 2 == 0
        return [(0.8, "k" if band else "i")]
    if t < 0.215:  # Eisenring
        return [(0.95, "t" if off < 0 else "q")]
    if t < 0.34:  # die Brechscheibe: ein Trichter, weit zur Hand hin
        w = 3.1 - (t - 0.215) / 0.125 * 2.05
        if abs(off) > w - 0.8:
            return [(w, "3" if off < 0 else "1")]
        return [(w, "5" if off < 0 else "3")]
    if t < 0.80:  # der Schaft, nach vorn schlanker
        w = 0.8 - (t - 0.33) * 0.35
        return [(w, "e" if off < 0 else "c")]
    if t < 0.835:  # Tülle
        return [(0.85, "s" if off < 0 else "q")]
    u = (t - 0.835) / 0.165  # die Spitze
    w = 1.25 * (1.0 - u) ** 0.85 + 0.15
    if abs(off) < 0.45 and u < 0.9:
        return [(w, "6")]
    return [(w, "4" if off < 0 else "2")]


def knight_lance_icon() -> Image.Image:
    return render(_diagonal_art(lance_profile), {"A": STEEL, "B": WOOD, "C": LEATHER, "D": IRON}, prefer=("A", "D", "B", "C"))


def inside(poly, px, py) -> bool:
    hit = False
    n = len(poly)
    for i in range(n):
        x0, y0 = poly[i]
        x1, y1 = poly[(i + 1) % n]
        if (y0 > py) != (y1 > py) and px < x0 + (py - y0) * (x1 - x0) / (y1 - y0):
            hit = not hit
    return hit


# die zweite Ebene im Inventar (weiß, nimmt die Farbe an): der Wimpel, unter der Tülle angeschlagen, hängend, mit Schwalbenschwanz
PENNANT_ICON = """
................
................
................
................
................
...........#o...
..........##+o..
..........+##+o.
.........o+##+o.
.........o+#+#o.
........o#+o+#o.
........o#o.o+o.
........oo...oo.
................
................
................
"""


def knight_lance_pennant_icon() -> Image.Image:
    colors = {"#": CLOTH[5], "+": CLOTH[4], "o": CLOTH[1]}
    rows = PENNANT_ICON.strip("\n").split("\n")
    img = Image.new("RGBA", (16, 16), CLEAR)
    px = img.load()
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != ".":
                px[x, y] = colors[ch]
    return img


# =============================================================================
# Der Atlas für das 3D-Modell (32 x 32, eine Einheit des Modells = zwei Pixel)
# =============================================================================

def knight_lance_model() -> Image.Image:
    img = Image.new("RGBA", (32, 32), CLEAR)
    px = img.load()
    rnd = random.Random(2502)
    # Eschenholz (u 0..2): vier Spalten von hell nach dunkel – so wirkt jede Seite des Schafts rund; Maserung längs
    wood_cols = [WOOD[5], WOOD[4], WOOD[3], WOOD[2]]
    streak = [0] * 4
    for y in range(32):
        for x in range(4):
            if rnd.random() < 0.18:
                streak[x] = rnd.choice((-1, 0, 0, 1))
            base = 5 - x
            px[x, y] = WOOD[max(1, min(6, base + streak[x]))] if rnd.random() < 0.85 else wood_cols[x]
    # Lederwicklung (u 2..3.5, v 0..3): schräge Windungen
    for y in range(8):
        for x in range(4, 7):
            band = ((x + y) // 2) % 2 == 0
            px[x, y] = LEATHER[4 if band else 2] if x < 6 else LEATHER[3 if band else 1]
    # Eisen (u 2..3.5, v 4..6): Kappe, Ring und Tülle, oben ein Glanzstreif
    for y in range(8, 13):
        for x in range(4, 7):
            lvl = 4 if y in (8, 11) else 3 if y in (9, 12) else 2
            px[x, y] = IRON[lvl + (1 if x == 4 else 0)]
    # Stahl der Brechscheibe, Rand (u 4..9.2, v 0..0.6): ein heller Streif
    for x in range(8, 19):
        px[x, 0] = STEEL[6] if 10 <= x <= 13 else STEEL[5]
        px[x, 1] = STEEL[4]
    # ... und ihre Stirn (u 4..9.2, v 1..6.2): ein Trichter – von oben links beleuchtet, an den Stufen ein dunkler Ring
    cx, cy = 13.2, 7.2
    for y in range(2, 13):
        for x in range(8, 19):
            dx, dy = x + 0.5 - cx, y + 0.5 - cy
            r = math.hypot(dx, dy)
            light = -(dx + dy) / max(0.5, r) if r > 0.01 else 0.0
            lvl = 4 + round(light * 1.2)
            if abs(r - 3.1) < 0.45 or abs(r - 2.0) < 0.45:
                lvl -= 2
            if r < 1.3:
                lvl = 1
            px[x, y] = STEEL[max(0, min(6, lvl))]
    # die Spitze (u 10..11.2, v 0..3.3): blanker Stahl mit Grat in der Mitte
    for y in range(7):
        for x in range(20, 23):
            px[x, y] = STEEL[6] if x == 21 else STEEL[4] if x == 20 else STEEL[3]
    # Hirnholz (u 12..13.6, v 0..1.6): Jahresringe
    for y in range(4):
        for x in range(24, 28):
            r = math.hypot(x - 25.5, y - 1.5)
            px[x, y] = WOOD[5] if r < 0.8 else WOOD[3] if int(r * 1.6) % 2 == 0 else WOOD[4]
    return img


PITCH_PX = 6.4  # eine Windung der Spirale (3,2 Einheiten): genau fünf auf 32 Pixel
# der Wimpel im Atlas: (längs der Lanze r, nach außen) – Umriss wie im Inventarbild, nur größer
PENNANT = [(21.5, 0.42), (17.6, 0.42), (11.0, 2.0), (13.6, 2.75), (11.6, 3.95), (19.6, 3.6)]
PENNANT_IN = 0.42  # so weit vom Schaft beginnt das Tuch (wie LanceModels.PENNANT_IN)


def knight_lance_paint() -> Image.Image:
    img = Image.new("RGBA", (32, 32), CLEAR)
    px = img.load()
    # die Spirale: je Seite eine Spalte (zwei Pixel), um eine Viertelwindung versetzt, quer schräg
    for k in range(4):
        for y in range(32):
            for i in range(2):
                phase = (y + 0.5) / PITCH_PX + (k + (i + 0.5) / 2.0) / 4.0
                if phase % 1.0 < 0.5:
                    px[2 * k + i, y] = (246, 246, 246, 255) if i == 0 else (214, 214, 214, 255)
    # der Wimpel (u 4..7.5, v 0..10.5): Tuch mit Falten und Saum
    mask = set()
    for y in range(21):
        for x in range(8, 15):
            r = 21.5 - (y + 0.5) / 2.0
            out = PENNANT_IN + (x - 8 + 0.5) / 2.0
            if inside(PENNANT, r, out):
                mask.add((x, y))
    for (x, y) in mask:
        edge = any((x + dx, y + dy) not in mask for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        fold = ((x * 2 + y) // 3) % 3
        c = 236 if fold == 0 else 252 if fold == 1 else 222
        if edge:
            c -= 34
        px[x, y] = (c, c, c, 255)
    return img


# =============================================================================
# Die Stechpuppe
# =============================================================================

QWOOD = st.ramp("#8a6a44", dark=0.22, light=0.82, cool=40, warm=75)
QIRON = st.ramp("#5d616a", dark=0.16, light=0.78, cool=250, warm=230, chroma_light=0.3)
QRED = st.ramp("#ac2b2b", dark=0.22, light=0.8, cool=10, warm=40)
QWHITE = st.ramp("#e2dccd", dark=0.45, light=0.99, cool=60, warm=80, chroma_light=0.3)
QSACK = st.ramp("#b69a68", dark=0.3, light=0.88, cool=50, warm=80)
QROPE = st.ramp("#c9b07a", dark=0.35, light=0.92, cool=50, warm=80)

QUINTAIN_ICON = """
.......pq.......
ccccccctrcccccc.
bbbbbbbqqbbbbbb.
HHHHHH.cb....M..
HoohhH.cb....M..
HoohhH.cb...LLL.
HoohhH.cb..LTTTL
HoohhH.cb..LTSSL
HoohhH.cb..LSSSL
.HohH..cb..LSSRL
..HH...cb...LRL.
.......cb.......
.....b.cb.b.....
......bcbb......
..bbbbbbbbbbbbb.
..aaaaaaaaaaaaa.
"""


def quintain_icon_image() -> Image.Image:
    """Die Stechpuppe im Inventar: Querbalken mit Nabe, links der weiß-rote Schild, rechts der Sandsack am Strick, darunter
    Pfosten, Streben und Füße. Holz, das unten oder rechts frei liegt, wird eine Stufe dunkler (wie ein Umriss)."""
    colors = {
        "a": QWOOD[1], "b": QWOOD[3], "c": QWOOD[4],
        "p": QIRON[5], "q": QIRON[3], "r": QIRON[2], "t": QIRON[4],
        "H": QIRON[1], "h": QRED[4], "o": QWHITE[5],
        "M": QROPE[3], "L": QSACK[1], "T": QSACK[5], "S": QSACK[4], "R": QSACK[3],
    }
    rows = QUINTAIN_ICON.strip("\n").split("\n")
    img = Image.new("RGBA", (16, 16), CLEAR)
    px = img.load()
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != ".":
                px[x, y] = colors[ch]
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in "bc":
                free = [(dx, dy) for dx, dy in ((1, 0), (0, 1)) if not (0 <= x + dx < 16 and 0 <= y + dy < 16)
                        or rows[y + dy][x + dx] == "."]
                if free:
                    px[x, y] = QWOOD[2]
    return img


def faces(u0, v0, w, h, d):
    """Die Flächen eines Würfels im Bild (wie ModelPart.Cube): Rechtecke (x0, y0, x1, y1), halboffen, gerundet."""
    def r(a, b, c, e):
        return (int(math.floor(a)), int(math.floor(b)), int(math.ceil(c)), int(math.ceil(e)))
    return {
        "top": r(u0 + d, v0, u0 + d + w, v0 + d),          # im Spiel oben
        "bottom": r(u0 + d + w, v0, u0 + d + 2 * w, v0 + d),  # im Spiel unten
        "west": r(u0, v0 + d, u0 + d, v0 + d + h),
        "north": r(u0 + d, v0 + d, u0 + d + w, v0 + d + h),
        "east": r(u0 + d + w, v0 + d, u0 + 2 * d + w, v0 + d + h),
        "south": r(u0 + 2 * d + w, v0 + d, u0 + 2 * d + 2 * w, v0 + d + h),
    }


def fill(img, rect, fn):
    x0, y0, x1, y1 = rect
    for y in range(y0, y1):
        for x in range(x0, x1):
            c = fn(x - x0, y - y0, x1 - x0, y1 - y0)
            if c is not None and 0 <= x < img.width and 0 <= y < img.height:
                img.putpixel((x, y), c)


def planks(ramp, seed, along="v"):
    """Holz mit Maserung längs (v: senkrecht im Bild, u: waagrecht); hin und wieder ein Ast."""
    rnd = random.Random(seed)
    noise = {}

    def fn(x, y, w, h):
        a, b = (y, x) if along == "v" else (x, y)
        key = (b, a // 3)
        if key not in noise:
            noise[key] = rnd.choice((-1, 0, 0, 0, 1))
        lvl = 3 + noise[key]
        if b == 0:
            lvl += 1
        if rnd.random() < 0.02:
            lvl = 1
        return ramp[max(1, min(5, lvl))]
    return fn


def quintain_texture() -> Image.Image:
    img = Image.new("RGBA", (128, 64), CLEAR)
    # Füße und Streben
    for name, (u0, v0, w, h, d), along in (
            ("foot_a", (0, 0, 18, 2, 3), "u"), ("foot_b", (0, 5, 3, 2, 18), "v"), ("brace", (74, 18, 1.5, 9, 1.5), "v")):
        for side, rect in faces(u0, v0, w, h, d).items():
            grain = along
            if name == "foot_b" and side in ("west", "east"):
                grain = "u"
            fill(img, rect, planks(QWOOD, hash((name, side)) & 0xFFFF, grain))
    # der Pfosten: senkrecht gemasert, oben ein dunkler Rand (Abrieb unter der Nabe), unten verwittert
    post = faces(44, 0, 3, 38, 3)
    for side, rect in post.items():
        base = planks(QWOOD, hash(("post", side)) & 0xFFFF, "v")

        def fn(x, y, w, h, base=base, side=side):
            c = base(x, y, w, h)
            if side not in ("top", "bottom") and y >= h - 3:
                return QWOOD[2]
            return c
        fill(img, rect, fn)
    # die Nabe: Eisen mit Nieten
    for side, rect in faces(58, 18, 4, 4, 4).items():
        fill(img, rect, lambda x, y, w, h: QIRON[5] if (x in (0, w - 1) and y in (0, h - 1)) else QIRON[3] if y == 0 else QIRON[2])
    # der Balken
    for side, rect in faces(58, 0, 26, 2, 2).items():
        fill(img, rect, planks(QWOOD, hash(("beam", side)) & 0xFFFF, "u" if side in ("north", "south", "top", "bottom") else "v"))
    # der Schild (Würfel 10 x 13 x 1 bei 58,4): vorn rot und weiß gespalten mit eisernem Rand, Kerben von Lanzenstößen;
    # hinten Bretter mit zwei Eisenbändern; die Ränder nur, wo der Schild noch nicht spitz zuläuft
    sh = faces(58, 4, 10, 13, 1)

    def heater(x, y, w, h):
        """Liegt (x, y) im Schild? (Wappenschild: oben gerade, unten spitz)"""
        cx = (w - 1) / 2.0
        if y < h * 0.45:
            return True
        k = (y - h * 0.45) / (h * 0.55)
        half = (w / 2.0) * math.sqrt(max(0.0, 1.0 - k * k * 0.98))
        return abs(x - cx) <= half

    def shield_front(x, y, w, h):
        if not heater(x, y, w, h):
            return CLEAR
        rim = not heater(x - 1, y, w, h) or not heater(x + 1, y, w, h) or not heater(x, y + 1, w, h) or y == 0
        if rim:
            return QIRON[2] if y > 0 else QIRON[4]
        left = x < w / 2.0
        c = QWHITE[5] if left else QRED[4]
        # Kerben in der Mitte (dort treffen die Lanzen)
        if (x, y) in ((4, 5), (5, 6), (6, 5), (5, 4), (3, 7)):
            c = QWHITE[3] if left else QRED[2]
        if y == 1:
            c = QWHITE[6] if left else QRED[5]
        return c

    def shield_back(x, y, w, h):
        if not heater(x, y, w, h):
            return CLEAR
        if y in (2, 3) or y in (8, 9):
            return QIRON[3] if y in (2, 8) else QIRON[2]
        return QWOOD[3] if x % 3 else QWOOD[2]

    fill(img, sh["north"], shield_front)
    fill(img, sh["south"], lambda x, y, w, h: shield_back(w - 1 - x, y, w, h))
    fill(img, sh["top"], lambda x, y, w, h: QIRON[4])
    fill(img, sh["bottom"], lambda x, y, w, h: CLEAR)
    for side in ("west", "east"):
        fill(img, sh[side], lambda x, y, w, h: QIRON[2] if y < h * 0.62 else CLEAR)
    # der Strick und sein Knoten
    for side, rect in faces(104, 4, 1, 4, 1).items():
        fill(img, rect, lambda x, y, w, h: QROPE[4] if y % 2 == 0 else QROPE[3])
    for side, rect in faces(108, 4, 3, 1.5, 3).items():
        fill(img, rect, lambda x, y, w, h: QROPE[3] if (x + y) % 2 == 0 else QROPE[2])
    # der Sandsack: grobes Leinen, eine Naht in der Mitte, oben zusammengeschnürt, unten prall und dunkler
    rnd = random.Random(77)
    for side, rect in faces(80, 4, 6, 8, 6).items():
        def sack(x, y, w, h, side=side):
            lvl = 4 if (x + y) % 2 == 0 else 3
            if side == "top":
                r = math.hypot(x - (w - 1) / 2.0, y - (h - 1) / 2.0)
                return QSACK[2] if r < 1.2 else QSACK[4] if r > 2.2 else QSACK[3]
            if side == "bottom":
                return QSACK[2]
            if y >= h - 2:
                lvl -= 1
            if y == 0:
                lvl -= 1
            if side in ("north", "south") and x == w // 2:
                lvl = 1 if y % 2 == 0 else 2
            if rnd.random() < 0.06:
                lvl -= 1
            return QSACK[max(0, lvl)]
        fill(img, rect, sack)
    return img


def main():
    out = {
        "item/knight_lance.png": knight_lance_icon(),
        "item/knight_lance_pennant.png": knight_lance_pennant_icon(),
        "item/knight_lance_model.png": knight_lance_model(),
        "item/knight_lance_paint.png": knight_lance_paint(),
        "item/quintain.png": quintain_icon_image(),
        "entity/quintain/quintain.png": quintain_texture(),
    }
    if "--preview" in sys.argv:
        path = sys.argv[sys.argv.index("--preview") + 1]
        s = 8
        tiles = [img.resize((img.width * s, img.height * s), Image.NEAREST) for img in out.values()]
        # die gefärbte Lanze dazu (rot), wie im Inventar
        lance = out["item/knight_lance.png"].copy()
        tint = Image.new("RGBA", (16, 16))
        for y in range(16):
            for x in range(16):
                r, g, b, a = out["item/knight_lance_pennant.png"].getpixel((x, y))
                tint.putpixel((x, y), (r * 176 // 255, g * 46 // 255, b * 38 // 255, a))
        lance.alpha_composite(tint)
        tiles.append(lance.resize((16 * s, 16 * s), Image.NEAREST))
        width = sum(t.width + 12 for t in tiles) + 12
        height = max(t.height for t in tiles) + 24
        sheet = Image.new("RGBA", (width, height), (70, 90, 72, 255))
        x = 12
        for t in tiles:
            sheet.alpha_composite(t, (x, 12))
            x += t.width + 12
        sheet.save(path)
        print("Vorschau:", path)
        return
    for name, img in out.items():
        path = os.path.join(TEX, name)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        img.save(path)
        print("geschrieben:", name)


if __name__ == "__main__":
    main()
