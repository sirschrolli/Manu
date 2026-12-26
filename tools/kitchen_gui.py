#!/usr/bin/env python3
"""
Grafiken der großen Küche (1.0 Beta 9; eigene Pixelkunst, alles hier gezeichnet). Die Maße stehen auch in
client/kitchen/KitchenArt.java.

  gui/kitchen/book   (512 × 512) das Kochbuch: das Fenster (Rahmen aus Nussbaum mit Messingecken, dunkle Felder für die Liste
                     der Gerichte und das gewählte Gericht), Zeilen (darüber, gewählt, Weltüberschrift), Schieber, Knopf (drei
                     Zustände), die Zeichen der vier Spiele, Haken, Kreuz, Pfeile, Sterne, die Zeichen der Welten und das Band für
                     das Ergebnis
  gui/kitchen/stove  (512 × 512) der Herd: die Herdplatte von oben, der Topf (Rand und Innenwand, innen offen), die Suppe (hell, wird
                     eingefärbt), die Strudel, der Leuchtpunkt (hell und golden), der Kochlöffel, Blasen, Dampf; die Herdfront mit
                     Kacheln (für das Wenden), die Pfanne von der Seite, Flammen, Rauch und die Leiste der Bräune
  gui/kitchen/oven   (512 × 256) der Backofen: die Lehmwand mit dem Feuermaul, Flammen, das Thermometer, der Blasebalg (offen und
                     gedrückt) und der Glutschein
  gui/kitchen/board  (512 × 256) das Schneidebrett: Brett auf dem Tisch, das Messer, Fisch, Wurzel und Lauch, der Salzstreuer und die
                     Leiste des Gewürzes

    python3 tools/kitchen_gui.py            # schreibt nach src/main/resources/assets/kingdomsatwar/textures/gui/kitchen
    python3 tools/kitchen_gui.py ORDNER     # schreibt stattdessen nach ORDNER (zum Ansehen)
"""
from __future__ import annotations

import math
import os
import random
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import pixelart as pa  # noqa: E402
from pixelart import hexc, mix  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "src/main/resources/assets/kingdomsatwar/textures/gui/kitchen")
CLEAR = (0, 0, 0, 0)

PANEL_W, PANEL_H = 316, 222
STAGE_W, STAGE_H = 284, 150


def pal(*values: str):
    return [hexc(v) for v in values]


def h01(*a) -> float:
    h = 2166136261
    for v in a:
        h = ((h ^ (int(v) & 0xFFFFFFFF)) * 16777619) & 0xFFFFFFFF
    h ^= h >> 13
    h = (h * 1274126177) & 0xFFFFFFFF
    return (h & 0xFFFF) / 0xFFFF


def clamp01(v: float) -> float:
    return max(0.0, min(0.999, v))


WALNUT = pal("#1c120b", "#2b1c11", "#3c2817", "#4e351e", "#634427", "#7a5532")
DARK = pal("#120c08", "#1a120c", "#221810", "#2c1f15", "#36271b")
BRASS = pal("#4a3410", "#7a5a1c", "#b08a2c", "#dcb84a", "#f8e08a")
IRON = pal("#101014", "#1a1b20", "#25272e", "#31343c", "#40444e", "#545966", "#6c7280")
BRICK = pal("#5a2216", "#76301e", "#923e26", "#a84e30", "#bc6040", "#cc7452")
MORTAR = pal("#7c6a58", "#9c8a76", "#b8a690")
CLAY = pal("#4e2e1a", "#6a3e22", "#86522e", "#9e6638", "#b57c48", "#c8925a", "#d8a870")
TILE = pal("#5e7a94", "#7c98b0", "#a6bed0", "#d4e0e8", "#eef3f6")
MAPLE = pal("#7a5230", "#946640", "#ae7e50", "#c49462", "#d6aa76", "#e4c08e")
TABLE = pal("#1e140c", "#2a1c12", "#382618", "#48321f")
EMBER = pal("#4a1004", "#8a2008", "#c8400c", "#f07018", "#ffa030", "#ffd060", "#fff4c0")


def wood(px, x: int, y: int, w: int, h: int, palette, seed: int, base: float = 0.5, vertical: bool = False, amount: float = 0.22) -> None:
    """Holz mit Maserung in einem Rechteck."""
    for yy in range(y, y + h):
        for xx in range(x, x + w):
            if vertical:
                grain = h01(xx * 7 + seed, (yy + int(h01(xx, seed) * 9)) // 7) * amount - amount / 2
            else:
                grain = h01((xx + int(h01(yy, seed) * 9)) // 7, yy * 7 + seed) * amount - amount / 2
            px[xx, yy] = pa.pick_dither(palette, clamp01(base + grain), xx, yy, 0.5)


# =============================================================================================
# Das Kochbuch
# =============================================================================================

def frame(px, x0: int, y0: int, w: int, h: int, seed: int) -> None:
    """Ein Rahmen aus Nussbaum, 5 Pixel breit, mit Kante im Licht (oben links) und im Schatten, Messingecken."""
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            rx, ry = min(x - x0, x0 + w - 1 - x), min(y - y0, y0 + h - 1 - y)
            r = min(rx, ry)
            if r >= 5:
                continue
            if rx + ry < 2:
                px[x, y] = CLEAR
                continue
            if r == 0:
                px[x, y] = hexc("#0a0604")
                continue
            base = 0.62
            if r == 1:
                base = 0.85 if (x - x0 == 1 or y - y0 == 1) else 0.3
            elif r == 4:
                base = 0.2 if (x - x0 == 4 or y - y0 == 4) else 0.75
            vertical = rx < ry
            grain = (h01(x * 7 + seed, (y + int(h01(x, seed) * 9)) // 7) if vertical else h01((x + int(h01(y, seed) * 9)) // 7, y * 7 + seed))
            px[x, y] = pa.pick_dither(WALNUT, clamp01(base + grain * 0.22 - 0.11), x, y, 0.5)
    for ox, oy, sx, sy in ((x0 + 1, y0 + 1, 1, 1), (x0 + w - 2, y0 + 1, -1, 1), (x0 + 1, y0 + h - 2, 1, -1), (x0 + w - 2, y0 + h - 2, -1, -1)):
        for i in range(8):
            for j in range(8 - i):
                if i + j < 1:
                    continue
                c = BRASS[3] if (i == 0 or j == 0) else BRASS[2]
                if i + j == 7:
                    c = BRASS[0]
                px[ox + sx * i, oy + sy * j] = c
        px[ox + sx * 2, oy + sy * 2] = BRASS[4]
        px[ox + sx * 3, oy + sy * 3] = BRASS[1]


def inset(px, x0: int, y0: int, w: int, h: int, seed: int) -> None:
    """Ein vertieftes dunkles Feld (Leder auf Holz): oben links Schatten, unten rechts eine helle Kante."""
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            if x == x0 or y == y0:
                px[x, y] = hexc("#080504")
            elif x == x0 + w - 1 or y == y0 + h - 1:
                px[x, y] = WALNUT[4]
            elif x == x0 + 1 or y == y0 + 1:
                px[x, y] = DARK[0]
            else:
                v = 0.45 + (h01(x // 2 + seed, y // 2) - 0.5) * 0.25
                px[x, y] = pa.pick_dither(DARK, clamp01(v), x, y, 0.4)


def panel(play: bool = False) -> Image.Image:
    """Das Fenster: im Kochbuch zwei Felder (Liste mit Schieber, Rezept), beim Kochen ({@code play}) eines über die ganze Breite."""
    img = Image.new("RGBA", (PANEL_W, PANEL_H), CLEAR)
    px = img.load()
    wood(px, 0, 0, PANEL_W, PANEL_H, WALNUT, 7101, base=0.42)
    frame(px, 0, 0, PANEL_W, PANEL_H, 7102)
    # die Leiste des Titels
    for x in range(8, PANEL_W - 8):
        px[x, 19] = WALNUT[1]
        px[x, 20] = WALNUT[4]
    for x in range(PANEL_W // 2 - 70, PANEL_W // 2 + 70):
        if x % 3 == 0:
            px[x, 4] = BRASS[1]
    if play:
        inset(px, 8, 22, PANEL_W - 16, 190, 7106)
    else:
        inset(px, 8, 22, 128, 180, 7103)
        inset(px, 137, 22, 9, 180, 7104)
        inset(px, 150, 22, 158, 180, 7105)
    # zwei Messingnägel unten
    for x in (12, PANEL_W - 13):
        px[x, PANEL_H - 10] = BRASS[3]
        px[x + 1, PANEL_H - 9] = BRASS[0]
    return img


def row(kind: str) -> Image.Image:
    w, h = 124, 16
    img = Image.new("RGBA", (w, h), CLEAR)
    px = img.load()
    for y in range(h):
        for x in range(w):
            edge = min(x, w - 1 - x)
            if kind == "hover":
                a = 40 if 0 < y < h - 1 else 0
                if edge < 2:
                    a //= 2
                px[x, y] = (255, 236, 200, a)
            elif kind == "selected":
                if y in (0, h - 1):
                    px[x, y] = BRASS[2] if 1 < x < w - 2 else CLEAR
                elif x < 2:
                    px[x, y] = BRASS[3]
                else:
                    t = x / w
                    px[x, y] = mix((200, 150, 60, 110), (200, 150, 60, 40), t)
            else:
                # Überschrift einer Welt: dunkler Streifen mit feinen Goldlinien
                if y in (2, h - 3):
                    px[x, y] = BRASS[1] if 2 < x < w - 3 else CLEAR
                elif 2 < y < h - 3:
                    px[x, y] = (0, 0, 0, 90)
    return img


def knob(hover: bool) -> Image.Image:
    img = Image.new("RGBA", (6, 20), CLEAR)
    px = img.load()
    for y in range(20):
        for x in range(6):
            c = BRASS[3] if (x == 0 or y == 0) else BRASS[0] if (x == 5 or y == 19) else BRASS[2]
            if hover and c == BRASS[2]:
                c = BRASS[3]
            if y in (8, 11) and 1 <= x <= 4:
                c = BRASS[1]
            px[x, y] = c
    return img


def button(state: str) -> Image.Image:
    w, h = 80, 20
    img = Image.new("RGBA", (w, h), CLEAR)
    px = img.load()
    cloth = pal("#3e140c", "#5c1e12", "#7a2a18", "#983820", "#b44a2a") if state != "off" else pal("#2a2420", "#38302a", "#463c34", "#544840", "#62564c")
    lift = 0.12 if state == "hover" else 0.0
    for y in range(h):
        for x in range(w):
            rx, ry = min(x, w - 1 - x), min(y, h - 1 - y)
            if rx + ry < 1:
                continue
            if rx == 0 or ry == 0:
                px[x, y] = hexc("#0a0604")
            elif rx == 1 or ry == 1:
                if state == "off":
                    px[x, y] = cloth[3]
                else:
                    px[x, y] = BRASS[3] if (x == 1 or y == 1) else BRASS[1]
            else:
                v = 0.55 + lift - (y / h - 0.5) * 0.4 + (h01(x // 2, y, 7106) - 0.5) * 0.12
                px[x, y] = pa.pick_dither(cloth, clamp01(v), x, y, 0.5)
    return img


ICONS = {
    # Rühren: ein Kochlöffel schräg in einem Topf
    "stir": (["..........WW....", ".........WWw....", "........WWw.....", ".......WWw......", "......WWw.......",
              "..IIIIWwIIIIII..", ".IiiiSSSSSSiiiI.", ".IiSSSSSSSSSSiI.", ".IiSSSsSSSSSSiI.", ".IiSSSSSSsSSSiI.",
              "..IiSSSSSSSSiI..", "..IiiiiiiiiiiI..", "...IIIIIIIIII...", "................", "................",
              "................"],
             {"W": hexc("#d8a868"), "w": hexc("#8a5a2a"), "I": hexc("#2a2c34"), "i": hexc("#4a4e5a"), "S": hexc("#e0903c"),
              "s": hexc("#fff0b0")}),
    # Hitze halten: eine Flamme
    "heat": (["......F.........", "......FF........", ".....FFF..F.....", ".....FOOF.FF....", "....FFOOFFFF....",
              "....FOOYOOFF....", "...FFOYYYOOF....", "...FOYYWYYOF....", "...FOYWWWYOF....", "...FOYWWWYOF....",
              "....FOYWYYOF....", "....FOOYYOOF....", ".....FFOOFF.....", "......FFFF......", "................",
              "................"],
             {"F": hexc("#b8300c"), "O": hexc("#f07018"), "Y": hexc("#ffc040"), "W": hexc("#fff4c0")}),
    # Wenden: eine Pfanne mit Spiegelei, darüber ein Bogen
    "flip": (["....aaaa........", "...a....a.......", "..a......A......", ".........AA.....", "................",
              "..IIIIIIIIII....", ".IiiiiiiiiiiI...", ".IiWWWWWiiiiIHHH", ".IiWWYYWWiiiIHHH", ".IiiWWWWiiiiI...",
              "..IiiiiiiiiI....", "...IIIIIIII.....", "................", "................", "................",
              "................"],
             {"a": hexc("#e8d8b8"), "A": hexc("#e8d8b8"), "I": hexc("#2a2c34"), "i": hexc("#4a4e5a"), "W": hexc("#f8f6f0"),
              "Y": hexc("#f6b830"), "H": hexc("#5a3a1c")}),
    # Schneiden und Würzen: ein Messer über einer Karotte
    "chop": (["...........HH...", "..........HHH...", ".........HHh....", "........SSh.....", ".......SSS......",
              "......SSs.......", ".....SSs........", "....SSs.........", "...SSs..........", "..Ss............",
              "................", "..CCCC.CCCC.CCg.", ".CccccCccccCccgg", "..CCCC.CCCC.CC..", "................",
              "................"],
             {"H": hexc("#3a2414"), "h": hexc("#5a3a1c"), "S": hexc("#d0d6e0"), "s": hexc("#8a92a0"), "C": hexc("#f08a28"),
              "c": hexc("#c86418"), "g": hexc("#4c9a34")}),
}


def icon(name: str) -> Image.Image:
    rows, colors = ICONS[name]
    img = Image.new("RGBA", (16, 16), CLEAR)
    for y, r in enumerate(rows):
        for x, ch in enumerate(r):
            if ch in colors:
                img.putpixel((x, y), colors[ch])
    return img


def small(rows, colors) -> Image.Image:
    img = Image.new("RGBA", (len(rows[0]), len(rows)), CLEAR)
    for y, r in enumerate(rows):
        for x, ch in enumerate(r):
            if ch in colors:
                img.putpixel((x, y), colors[ch])
    return img


GREEN = {"G": hexc("#6cd060"), "g": hexc("#2a6a24")}
RED = {"R": hexc("#e85a4a"), "r": hexc("#6a1a14")}
GOLD = {"Y": hexc("#ffe27a"), "M": hexc("#e8b02a"), "O": hexc("#6a4a0c"), "o": hexc("#8a7650")}
ARROW = {"A": hexc("#f0dcb4"), "a": hexc("#6a5230")}


def marks() -> list[tuple[int, Image.Image]]:
    check = small(["........g", ".......gG", "......gGg", "g....gGg.", "Gg..gGg..", "gGggGg...", ".gGGg....", "..gg.....", "........."], GREEN)
    cross = small(["rR.....Rr", "RRr...rRR", ".RRr.rRR.", "..RRrRR..", "...RRR...", "..RRrRR..", ".RRr.rRR.", "RRr...rRR", "rR.....Rr"], RED)
    left = small(["....aA.", "...aAA.", "..aAAA.", ".aAAAA.", "aAAAAA.", ".aAAAA.", "..aAAA.", "...aAA.", "....aA."], ARROW)
    right = left.transpose(Image.FLIP_LEFT_RIGHT)
    star = small(["....O....", "...OYO...", "OOOOYOOOO", "OYYYYYMMO", ".OYYYMMO.", "..OYMMO..", ".OYMOMMO.", "OMMO.OMMO", "OO.....OO"], GOLD)
    empty = small(["....o....", "...o.o...", "oooo.oooo", "o.......o", ".o.....o.", "..o...o..", ".o..o..o.", "o..o.o..o", "oo.....oo"], GOLD)
    return [(0, check), (9, cross), (18, left), (25, right), (32, star), (41, empty)]


EMBLEMS = [
    # Oberwelt: ein Grasblock
    (["ggggggggg", "gGgGGgGgg", "dgddgddgd", "ddddddddd", "dDdddDddd", "ddddddddd", "dddDdddDd", "ddddddddd", "ddddddddd"],
     {"g": hexc("#5c9a34"), "G": hexc("#7cbc4c"), "d": hexc("#8a5a34"), "D": hexc("#6a4224")}),
    # Nether: eine Flamme
    (["....F....", "...FF....", "...FOF.F.", "..FOOFFF.", "..FOYOOF.", ".FOYYYOF.", ".FOYWYOF.", ".FOOYOOF.", "..FFFFF.."],
     {"F": hexc("#b8300c"), "O": hexc("#f07018"), "Y": hexc("#ffc040"), "W": hexc("#fff4c0")}),
    # End und Leere: ein Enderauge
    ([".ggggggg.", "gGGGGGGGg", "gGccccGGg", "gGcKKcGGg", "gGcKKcGGg", "gGccccGGg", "gGGGGGGGg", "gGGGGGGGg", ".ggggggg."],
     {"g": hexc("#1e5a4a"), "G": hexc("#3c9a7a"), "c": hexc("#7ce0b0"), "K": hexc("#0a1a14")}),
    # Schattenwelt: eine Mondsichel
    (["...MMMM..", "..MMm....", ".MMm.....", ".MMm.....", ".MMm.....", ".MMm.....", "..MMm....", "...MMMM..", "........."],
     {"M": hexc("#c8b8f0"), "m": hexc("#7a68b0")}),
    # Feenreich: eine Blüte
    (["...PPP...", "..PpPpP..", ".PPpPpPP.", "PpPPYPPpP", "PPPYYYPPP", "PpPPYPPpP", ".PPpPpPP.", "..PpPpP..", "...PPP..."],
     {"P": hexc("#f6a0cc"), "p": hexc("#c8609a"), "Y": hexc("#ffe27a")}),
    # Urmeer: eine Welle
    (["........W", "......WWw", "....WWww.", "...Www...", "..Ww..W..", ".Ww..Www.", "Ww.WWwwW.", "wwwwwwwww", "BBBBBBBBB"],
     {"W": hexc("#e8f8ff"), "w": hexc("#3cb0c8"), "B": hexc("#1e6a8a")}),
    # Abgrund: ein Wirbel
    (["..mmmmm..", ".m.....m.", "m..mmm..m", "m.m...m.m", "m.m.M.m.m", "m.m..m..m", "m..mm...m", ".m......m", "..mmmmmm."],
     {"m": hexc("#c03cae"), "M": hexc("#ff9af0")}),
    # Legende: eine Krone
    (["M...M...M", "MM.MMM.MM", "MYMMYMMYM", "MYYYYYYYM", "MYRYYYRYM", "MYYYYYYYM", "OOOOOOOOO", ".........", "........."],
     {"M": hexc("#b8861c"), "Y": hexc("#ffd84a"), "R": hexc("#e83a4a"), "O": hexc("#6a4a0c")}),
]


def ribbon() -> Image.Image:
    w, h = 200, 40
    img = Image.new("RGBA", (w, h), CLEAR)
    px = img.load()
    # tiefes Nachtblau: darauf lesen sich alle Güten gut (grau, grün, gold, rosa)
    cloth = pal("#0a0d1c", "#11162c", "#19203e", "#222b52", "#2c3866")
    for y in range(h):
        for x in range(w):
            notch = abs(y - (h - 1) / 2) * 0.6
            if x < 12 - notch or x > w - 1 - (12 - notch):
                continue
            fold = math.sin(x / w * math.pi * 4.0) * 0.08
            v = 0.5 + fold - (y / h - 0.5) * 0.35 + (h01(x // 3, y // 2, 7107) - 0.5) * 0.1
            c = pa.pick_dither(cloth, clamp01(v), x, y, 0.6)
            if y in (3, h - 4):
                c = BRASS[3]
            elif y in (4, h - 3):
                c = BRASS[1]
            if y in (0, h - 1):
                c = hexc("#05060e")
            px[x, y] = c
    return img


def book() -> Image.Image:
    img = Image.new("RGBA", (512, 512), CLEAR)
    img.alpha_composite(panel(), (0, 0))
    img.alpha_composite(row("hover"), (320, 0))
    img.alpha_composite(row("selected"), (320, 16))
    img.alpha_composite(row("header"), (320, 32))
    img.alpha_composite(knob(False), (448, 0))
    img.alpha_composite(knob(True), (456, 0))
    img.alpha_composite(button("on"), (320, 48))
    img.alpha_composite(button("hover"), (320, 68))
    img.alpha_composite(button("off"), (320, 88))
    for i, name in enumerate(("stir", "heat", "flip", "chop")):
        img.alpha_composite(icon(name), (400 + i * 16, 48))
    for dx, mark in marks():
        img.alpha_composite(mark, (400 + dx, 64))
    for i, (rows, colors) in enumerate(EMBLEMS):
        img.alpha_composite(small(rows, colors), (400 + i * 9, 80))
    img.alpha_composite(ribbon(), (0, 224))
    img.alpha_composite(panel(True), (0, 270))
    return img


# =============================================================================================
# Der Herd
# =============================================================================================

def disc(px, cx: float, cy: float, r: float, color_at) -> None:
    for y in range(int(cy - r) - 1, int(cy + r) + 2):
        for x in range(int(cx - r) - 1, int(cx + r) + 2):
            d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
            if d <= r:
                c = color_at(x, y, d)
                if c is not None:
                    px[x, y] = c


def stove_top() -> Image.Image:
    """Die Herdplatte von oben: Gusseisen mit Rand und Nieten, unter dem Topf glüht der Kochring; links Kochlöffelablage und
    Knoblauch, rechts ein Schälchen Kräuter."""
    img = Image.new("RGBA", (STAGE_W, STAGE_H), CLEAR)
    px = img.load()
    cx, cy = 142, 76
    for y in range(STAGE_H):
        for x in range(STAGE_W):
            d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
            v = 0.42 + (h01(x // 3, y // 3, 7201) - 0.5) * 0.12 - max(0.0, (d - 90) / 300)
            px[x, y] = pa.pick_dither(IRON, clamp01(v), x, y, 0.5)
    # erhabener Rand
    for x in range(STAGE_W):
        for y in (0, 1, STAGE_H - 2, STAGE_H - 1):
            px[x, y] = IRON[5] if y < 2 else IRON[0]
    for y in range(STAGE_H):
        for x in (0, 1, STAGE_W - 2, STAGE_W - 1):
            px[x, y] = IRON[5] if x < 2 else IRON[0]
    for x, y in ((6, 6), (STAGE_W - 7, 6), (6, STAGE_H - 7), (STAGE_W - 7, STAGE_H - 7)):
        px[x, y] = IRON[6]
        px[x + 1, y + 1] = IRON[1]
    # der glühende Kochring um den Topf
    for y in range(STAGE_H):
        for x in range(STAGE_W):
            d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
            if 56 <= d <= 64:
                t = 1 - abs(d - 60) / 4
                px[x, y] = mix(px[x, y], EMBER[3], 0.25 + 0.4 * t)
            elif 64 < d <= 66:
                px[x, y] = IRON[1]
    # links: zwei Knoblauchzehen und ein Holzbrettchen
    for y in range(40, 110):
        for x in range(16, 54):
            if 18 <= x <= 52 and 42 <= y <= 108:
                rx = min(x - 18, 52 - x)
                ry = min(y - 42, 108 - y)
                if rx + ry < 3:
                    continue
                v = 0.55 + (h01(x // 6, y * 5, 7202) - 0.5) * 0.25
                if rx == 0 or ry == 0:
                    v = 0.2
                px[x, y] = pa.pick_dither(MAPLE, clamp01(v), x, y, 0.5)
    for gx, gy in ((28, 60), (38, 72), (30, 88)):
        disc(px, gx, gy, 5.5, lambda x, y, d: hexc("#f0e8d8") if d < 4.5 else hexc("#b0a490"))
        px[gx, gy - 5] = hexc("#8a7a60")
    # rechts: ein Schälchen mit Kräutern
    disc(px, 238, 76, 18, lambda x, y, d: hexc("#3a2a1a") if d > 16 else None)
    disc(px, 238, 76, 16, lambda x, y, d: pa.pick_dither(pal("#2a6a24", "#3c8a2c", "#5cae3c", "#7cc858"),
                                                         clamp01(0.4 + (h01(x // 2, y // 2, 7203) - 0.5) * 0.8), x, y, 0.6))
    return img


def pot() -> Image.Image:
    """Der Topf von oben: Rand und Innenwand, zwei Henkel, innen (Radius 44) offen – dort sieht man die Suppe."""
    size = 112
    img = Image.new("RGBA", (size, size), CLEAR)
    px = img.load()
    c = size / 2
    for y in range(size):
        for x in range(size):
            dx, dy = x + 0.5 - c, y + 0.5 - c
            d = math.hypot(dx, dy)
            light = -(dx + dy) / (d + 1e-6)   # oben links hell
            if d <= 44:
                continue
            if d <= 50:
                # die Innenwand: nach innen dunkler, die Seite gegenüber dem Licht heller (das Licht fällt hinein)
                t = (50 - d) / 6
                v = 0.35 - t * 0.2 - light * 0.18
                px[x, y] = pa.pick_dither(IRON, clamp01(v), x, y, 0.5)
            elif d <= 55:
                v = 0.55 + light * 0.3 + (0.15 if 51.5 <= d <= 52.5 else 0)
                px[x, y] = pa.pick_dither(IRON, clamp01(v), x, y, 0.5)
            elif d <= 56:
                px[x, y] = IRON[0]
    # die Henkel links und rechts
    for side in (-1, 1):
        for y in range(int(c) - 6, int(c) + 6):
            for x in range(4):
                xx = int(c + side * (54 + x)) if side > 0 else int(c - 55 - x)
                if 0 <= xx < size:
                    v = 0.5 + (0.3 if y < c - 2 else -0.1)
                    if y in (int(c) - 6, int(c) + 5) or x == 3:
                        v = 0.1
                    px[xx, y] = pa.pick_dither(IRON, clamp01(v), xx, y, 0.5)
    return img


def soup_base() -> Image.Image:
    """Die Suppe (hell, wird im Spiel eingefärbt): in der Mitte heller, am Rand dunkler, ein paar Brocken."""
    size = 96
    img = Image.new("RGBA", (size, size), CLEAR)
    px = img.load()
    c = size / 2
    rnd = random.Random(7204)
    for y in range(size):
        for x in range(size):
            d = math.hypot(x + 0.5 - c, y + 0.5 - c)
            if d > 44.5:
                continue
            v = 235 - d * 1.3 + (h01(x // 3, y // 3, 7205) - 0.5) * 18
            v = max(120, min(255, v))
            px[x, y] = (round(v), round(v), round(v), 255)
    for _ in range(26):
        a = rnd.random() * math.tau
        r = rnd.random() * 36
        bx, by = int(c + math.cos(a) * r), int(c + math.sin(a) * r)
        shade = rnd.choice((150, 170, 255))
        for dx, dy in ((0, 0), (1, 0), (0, 1), (1, 1)):
            if rnd.random() < 0.85:
                px[bx + dx, by + dy] = (shade, shade, shade, 255)
        px[bx, by] = (min(255, shade + 40),) * 3 + (255,)
    return img


def swirl() -> Image.Image:
    """Strudel: drei Spiralarme aus hellen Strichen (halb durchsichtig)."""
    size = 96
    img = Image.new("RGBA", (size, size), CLEAR)
    px = img.load()
    c = size / 2
    for y in range(size):
        for x in range(size):
            dx, dy = x + 0.5 - c, y + 0.5 - c
            d = math.hypot(dx, dy)
            if d > 43 or d < 6:
                continue
            a = math.atan2(dy, dx)
            arm = (a * 3 / math.tau * 3 + d / 9) % 3
            if abs(arm - 1.5) < 0.16 + d / 400:
                alpha = round(120 * (1 - d / 46))
                px[x, y] = (255, 255, 255, alpha)
    return img


def marker(gold: bool) -> Image.Image:
    img = Image.new("RGBA", (16, 16), CLEAR)
    px = img.load()
    core = hexc("#fff8d8") if gold else hexc("#f0fcff")
    glow = (255, 200, 60) if gold else (140, 230, 255)
    for y in range(16):
        for x in range(16):
            d = math.hypot(x + 0.5 - 8, y + 0.5 - 8)
            if d <= 2.2:
                px[x, y] = core
            elif d <= 7.5:
                a = round(230 * (1 - (d - 2.2) / 5.3) ** 1.6)
                px[x, y] = glow + (a,)
    if gold:
        for x, y in ((8, 1), (8, 14), (1, 8), (14, 8)):
            px[x, y] = hexc("#fff0a0")
    return img


def spoon() -> Image.Image:
    """Ein hölzerner Kochlöffel von oben: die Kelle (Mitte bei 12, 36), der Stiel nach rechts oben."""
    img = Image.new("RGBA", (48, 48), CLEAR)
    px = img.load()
    for i in range(0, 80):
        t = i / 79
        x = 16 + t * 29
        y = 31 - t * 28
        for w in (-1.4, -0.7, 0, 0.7, 1.4):
            xx, yy = int(x + w), int(y + w)
            if 0 <= xx < 48 and 0 <= yy < 48:
                px[xx, yy] = hexc("#6a4420") if abs(w) > 1.2 else hexc("#e4b678") if w < 0 else hexc("#b88448")
    for y in range(48):
        for x in range(48):
            dx, dy = (x + 0.5 - 12) / 8.5, (y + 0.5 - 36) / 7.5
            d = dx * dx + dy * dy
            if d <= 1.0:
                inner = d < 0.55
                light = (x - 12) + (y - 36) < 0
                c = hexc("#d8a868") if not inner else (hexc("#8a5a2a") if light else hexc("#c08a4e"))
                if d > 0.82:
                    c = hexc("#6a4420")
                px[x, y] = c
    return img


def bubbles() -> Image.Image:
    img = Image.new("RGBA", (24, 8), CLEAR)
    px = img.load()
    for f, r in enumerate((1.6, 2.6, 3.4)):
        for y in range(8):
            for x in range(8):
                d = math.hypot(x + 0.5 - 4, y + 0.5 - 4)
                if f < 2 and d <= r:
                    px[f * 8 + x, y] = (255, 255, 255, 200) if d > r - 1 else (255, 255, 255, 70)
                elif f == 2 and abs(d - r) < 0.6:
                    px[f * 8 + x, y] = (255, 255, 255, 170)
        px[f * 8 + 3, 3] = (255, 255, 255, 255)
    return img


def puffs(count: int = 3) -> Image.Image:
    img = Image.new("RGBA", (16 * count, 16), CLEAR)
    px = img.load()
    for f in range(count):
        r = 3.5 + f * 1.6
        for y in range(16):
            for x in range(16):
                d = math.hypot(x + 0.5 - 8, y + 0.5 - 8 - f * 0.5)
                if d <= r:
                    a = round(200 * (1 - d / r) ** 0.8)
                    px[f * 16 + x, y] = (255, 255, 255, a)
    return img


def stove_front() -> Image.Image:
    """Für das Wenden: die Wand mit hellen Kacheln, ein Bord mit Gläsern, unten die Herdkante und dunkel der Feuerraum."""
    img = Image.new("RGBA", (STAGE_W, STAGE_H), CLEAR)
    px = img.load()
    for y in range(STAGE_H):
        for x in range(STAGE_W):
            if y < 110:
                tx, ty = x % 16, y % 16
                if tx == 15 or ty == 15:
                    px[x, y] = MORTAR[1]
                else:
                    v = 0.55 + (h01(x // 16, y // 16, 7206) - 0.5) * 0.2 + (0.2 if tx + ty < 6 else 0) - (0.15 if tx + ty > 24 else 0)
                    px[x, y] = pa.pick_dither(TILE, clamp01(v), x, y, 0.4)
                    # ein Muster in jeder zweiten Kachel: ein kleines Blau-Ornament
                    if (x // 16 + y // 16) % 2 == 0 and abs(tx - 7) + abs(ty - 7) == 3:
                        px[x, y] = TILE[0]
            elif y < 114:
                px[x, y] = IRON[5] if y == 110 else IRON[3] if y < 113 else IRON[1]
            else:
                v = 0.12 + (h01(x // 4, y // 4, 7207) - 0.5) * 0.08
                px[x, y] = pa.pick_dither(IRON, clamp01(v), x, y, 0.4)
    # das Bord mit drei Gläsern oben rechts
    for x in range(176, 270):
        px[x, 30] = MAPLE[4]
        px[x, 31] = MAPLE[2]
        px[x, 32] = MAPLE[0]
    jars = ((186, hexc("#e8c070")), (212, hexc("#c83a2a")), (238, hexc("#6cbc3c")))
    for jx, fill in jars:
        for y in range(14, 30):
            for x in range(jx, jx + 16):
                edge = x in (jx, jx + 15)
                if y < 17:
                    px[x, y] = hexc("#8a6438") if y < 16 else hexc("#5a3a1c")
                elif edge:
                    px[x, y] = hexc("#a8c8d0")
                else:
                    px[x, y] = mix(fill, hexc("#ffffff"), 0.15 if x < jx + 5 else 0.0)
    # links ein Kupfertopf an einem Haken
    disc(px, 40, 56, 15, lambda x, y, d: mix(hexc("#e08a4a"), hexc("#7a3a1a"), min(1, d / 15 + ((x - 40) + (y - 56)) / 60)) if d < 15 else None)
    for x in range(22, 59):
        for y in (40, 41):
            if 22 <= x <= 58:
                px[x, y] = hexc("#5a2a12") if y == 41 else hexc("#f0aa6a")
    for y in range(18, 40):
        px[40, y] = IRON[4]
    return img


def pan() -> Image.Image:
    """Die gusseiserne Pfanne von der Seite: flacher Leib, oben die helle Kante, rechts der Stiel mit Loch."""
    w, h = 160, 40
    img = Image.new("RGBA", (w, h), CLEAR)
    px = img.load()
    for y in range(8, 24):
        for x in range(4, 116):
            if y == 8:
                px[x, y] = IRON[6]
            elif y == 9:
                px[x, y] = IRON[4]
            else:
                slope = (y - 9) * 0.35
                if x < 4 + slope or x > 115 - slope:
                    continue
                v = 0.45 - (y - 9) / 15 * 0.3 + (0.1 if x < 30 else 0)
                px[x, y] = pa.pick_dither(IRON, clamp01(v), x, y, 0.4)
    # der Stiel
    for y in range(9, 15):
        for x in range(116, 158):
            if y in (9,):
                px[x, y] = IRON[5]
            elif y == 14:
                px[x, y] = IRON[0]
            else:
                px[x, y] = IRON[3]
    for x, y in ((150, 11), (151, 11), (150, 12), (151, 12)):
        px[x, y] = CLEAR
    return img


def flames() -> Image.Image:
    img = Image.new("RGBA", (80, 28), CLEAR)
    px = img.load()
    for f in range(4):
        for y in range(28):
            for x in range(20):
                cx = 10 + math.sin(f * 1.6 + y * 0.35) * (1.6 * (1 - y / 28))
                width = (y / 27) ** 0.7 * 8 + 0.5
                d = abs(x + 0.5 - cx)
                if d <= width:
                    t = d / width
                    if t < 0.35 and y > 10:
                        c = EMBER[5]
                    elif t < 0.65:
                        c = EMBER[4]
                    else:
                        c = EMBER[2]
                    if y < 6:
                        c = EMBER[3] if t < 0.5 else EMBER[2]
                    px[f * 20 + x, y] = c
    return img


def doneness_bar() -> Image.Image:
    """Die Leiste der Bräune: blass – golden – braun – schwarz, in einem Rahmen aus Eisen."""
    w, h = 164, 14
    img = Image.new("RGBA", (w, h), CLEAR)
    px = img.load()
    stops = [(0.0, hexc("#efe2c2")), (0.45, hexc("#e8b860")), (0.7, hexc("#c07830")), (0.86, hexc("#6a3a18")), (1.0, hexc("#1a120c"))]
    for y in range(h):
        for x in range(w):
            if x in (0, w - 1) or y in (0, h - 1):
                px[x, y] = IRON[0]
            elif x in (1, w - 2) or y in (1, 2, h - 2, h - 3):
                px[x, y] = IRON[4] if y in (1, 2) or x == 1 else IRON[2]
            else:
                t = (x - 2) / (w - 5)
                for i in range(len(stops) - 1):
                    if stops[i][0] <= t <= stops[i + 1][0]:
                        u = (t - stops[i][0]) / (stops[i + 1][0] - stops[i][0])
                        px[x, y] = mix(stops[i][1], stops[i + 1][1], u)
                        break
    return img


PAN_FOOD_W, PAN_FOOD_H = 48, 18
# je Zustand (roh, golden, verbrannt): Grund, Licht, Schatten, Sprenkel
PAN_FOOD_RAW = {
    "round": pal("#f2dfa6", "#fff3cc", "#d4bd80", "#e2c88a"),
    "fillet": pal("#efd2c8", "#fbeae4", "#d6aea2", "#f8e2da"),
    "cutlet": pal("#e8d4a8", "#f6e8c8", "#c8b080", "#d6bf8e"),
}
PAN_FOOD_GOLDEN = pal("#d89a3c", "#f2c464", "#a8662a", "#f8d890")
PAN_FOOD_BURNT = pal("#3a2616", "#5a3c22", "#1a100a", "#0c0806")


def pan_food(shape: str, state: str) -> Image.Image:
    """Was in der Pfanne liegt, schräg von oben: oben die Fläche (links oben im Licht, mit Krümeln, Bläschen oder Fasern), darunter
    der Rand. Drei Formen – Fladen (Pfannkuchen, Frikadellen), Filet (Fisch) und Schnitzel – in drei Zuständen."""
    w, h = PAN_FOOD_W, PAN_FOOD_H
    img = Image.new("RGBA", (w, h), CLEAR)
    px = img.load()
    colors = PAN_FOOD_RAW[shape] if state == "raw" else PAN_FOOD_GOLDEN if state == "golden" else PAN_FOOD_BURNT
    base, light, dark, speck = colors
    cx, cy = 24.0, 7.5
    thick = 3 if shape == "round" else 2

    def top(x: float, y: float) -> bool:
        dx, dy = x - cx, y - cy
        if shape == "round":
            return (dx / 20.5) ** 2 + (dy / 6.2) ** 2 <= 1.0
        if shape == "fillet":
            ry = 3.8 + 2.6 * (dx + 21.0) / 42.0
            return abs(dx) <= 21.0 and (dx / 21.0) ** 2 + (dy / ry) ** 2 <= 1.0
        angle = math.atan2(dy * 3.2, dx)
        r = 1.0 + 0.08 * math.sin(3 * angle) + 0.05 * math.sin(5 * angle + 1.0)
        return (dx / (20.5 * r)) ** 2 + (dy / (6.4 * r)) ** 2 <= 1.0

    for y in range(h):
        for x in range(w):
            fx, fy = x + 0.5, y + 0.5
            if top(fx, fy):
                dx, dy = (fx - cx) / 21.0, (fy - cy) / 7.0
                v = 0.5 - dx * 0.18 - dy * 0.35
                c = light if v > 0.72 else base if v > 0.3 else dark
                if not top(fx, fy + 1.2):
                    c = mix(c, dark, 0.5)          # die vordere Kante der Fläche
                # Krümel, Bläschen, Fasern
                if shape == "fillet":
                    if (x + int(fy * 0.6)) % 7 == 0 and state != "burnt":
                        c = speck
                elif h01(x, y, 7311 if shape == "round" else 7312) < (0.16 if shape == "cutlet" else 0.09):
                    c = speck
                if state == "burnt" and h01(x, y, 7313) < 0.22:
                    c = PAN_FOOD_BURNT[3]
                px[x, y] = c
            elif any(top(fx, fy - t) for t in range(1, thick + 1)):
                # der Rand unter der Fläche
                c = mix(dark, base, 0.25) if top(fx, fy - 1) else dark
                if not top(fx, fy - thick) or y == h - 1:
                    c = mix(dark, hexc("#000000"), 0.3)
                px[x, y] = c
    return pa.outline(img, hexc("#2a1a10"))


def pan_foods() -> Image.Image:
    img = Image.new("RGBA", (3 * PAN_FOOD_W, 3 * (PAN_FOOD_H + 2)), CLEAR)
    for row, shape in enumerate(("round", "fillet", "cutlet")):
        for col, state in enumerate(("raw", "golden", "burnt")):
            img.alpha_composite(pan_food(shape, state), (col * PAN_FOOD_W, row * (PAN_FOOD_H + 2)))
    return img


def stove() -> Image.Image:
    img = Image.new("RGBA", (512, 512), CLEAR)
    img.alpha_composite(pan_foods(), (0, 416))
    img.alpha_composite(stove_top(), (0, 0))
    img.alpha_composite(pot(), (0, 152))
    img.alpha_composite(soup_base(), (112, 152))
    img.alpha_composite(swirl(), (208, 152))
    img.alpha_composite(marker(False), (304, 152))
    img.alpha_composite(marker(True), (320, 152))
    img.alpha_composite(spoon(), (336, 152))
    img.alpha_composite(bubbles(), (384, 152))
    img.alpha_composite(puffs(), (408, 152))
    img.alpha_composite(stove_front(), (0, 264))
    img.alpha_composite(pan(), (288, 264))
    img.alpha_composite(flames(), (288, 304))
    img.alpha_composite(puffs(2), (368, 304))
    img.alpha_composite(doneness_bar(), (288, 336))
    return img


# =============================================================================================
# Der Backofen
# =============================================================================================

MOUTH = (118, 80, 48, 128)   # Mitte x, Mitte des Bogens y, Halbmesser, Boden


def in_mouth(x: int, y: int) -> bool:
    cx, cy, r, bottom = MOUTH
    if y > bottom or abs(x + 0.5 - cx) > r:
        return False
    return y >= cy or math.hypot(x + 0.5 - cx, y + 0.5 - cy) <= r


def oven_wall() -> Image.Image:
    img = Image.new("RGBA", (STAGE_W, STAGE_H), CLEAR)
    px = img.load()
    cx, cy, r, bottom = MOUTH
    rnd = random.Random(7301)
    # Lehmziegel in Reihen
    tone = {}
    for y in range(STAGE_H):
        row = y // 10
        offset = (row * 13) % 22
        for x in range(STAGE_W):
            gx = x + offset
            stone = (row, gx // 22)
            if stone not in tone:
                tone[stone] = 0.35 + rnd.random() * 0.35
            ly, lx = y % 10, gx % 22
            if ly == 9 or lx == 21:
                px[x, y] = pa.pick_dither(CLAY, 0.05, x, y, 0.3)
                continue
            v = tone[stone] + (0.12 if ly < 2 else 0) - (0.1 if ly > 7 else 0) + (h01(x, y, 7302) - 0.5) * 0.1
            px[x, y] = pa.pick_dither(CLAY, clamp01(v), x, y, 0.5)
    # das Feuermaul: innen dunkel, unten der Herdboden; außen ein Bogen aus hochkant gestellten Steinen
    for y in range(STAGE_H):
        for x in range(STAGE_W):
            if in_mouth(x, y):
                depth = 0.08 + max(0.0, (y - (cy - r)) / (bottom - cy + r)) * 0.12
                c = pa.pick_dither(DARK, clamp01(depth * 3), x, y, 0.4)
                if y > bottom - 10:
                    c = pa.pick_dither(pal("#2a1e16", "#3a2a1e", "#4a3626", "#5a4430"), clamp01(0.3 + (h01(x // 5, y, 7303) - 0.5) * 0.4),
                                       x, y, 0.4)
                px[x, y] = c
            else:
                d = math.hypot(x + 0.5 - cx, y + 0.5 - cy) if y < cy else abs(x + 0.5 - cx)
                if (y < cy and r < d <= r + 9) or (y >= cy and r < d <= r + 9 and y <= bottom):
                    ang = math.atan2(y + 0.5 - cy, x + 0.5 - cx)
                    seg = int((ang + math.pi) / math.pi * 18) if y < cy else (y // 8)
                    v = 0.5 + (h01(seg, 7304) - 0.5) * 0.3 + (0.15 if d < r + 2 else 0)
                    if (y < cy and abs((ang + math.pi) / math.pi * 18 % 1 - 0.5) > 0.42) or (y >= cy and y % 8 == 7):
                        v = 0.08
                    if d > r + 8:
                        v = 0.12
                    px[x, y] = pa.pick_dither(CLAY, clamp01(v), x, y, 0.5)
    # links gestapeltes Holz
    for i, (lx, ly) in enumerate(((10, 132), (34, 132), (22, 120), (10, 108), (34, 108))):
        disc(px, lx + 10, ly + 6, 9, lambda x, y, d, i=i: pa.pick_dither(pal("#3a2414", "#5a3a1c", "#7a5228", "#a07038", "#c89458"),
                                                                         clamp01(0.3 + (1 - d / 9) * 0.5 if d > 7 else 0.7 - abs(d % 3 - 1.5) * 0.2),
                                                                         x, y, 0.4))
    return img


def big_flames() -> Image.Image:
    img = Image.new("RGBA", (128, 44), CLEAR)
    px = img.load()
    for f in range(4):
        for y in range(44):
            for x in range(32):
                t = y / 43
                cx = 16 + math.sin(f * 1.7 + y * 0.22) * 3.0 * (1 - t)
                width = (t ** 0.6) * 13 + 0.5
                d = abs(x + 0.5 - cx)
                if d > width:
                    continue
                u = d / width
                if u < 0.3 and t > 0.35:
                    c = EMBER[6]
                elif u < 0.55 and t > 0.2:
                    c = EMBER[5]
                elif u < 0.8:
                    c = EMBER[4]
                else:
                    c = EMBER[3]
                if t < 0.15:
                    c = EMBER[3]
                px[f * 32 + x, y] = c
    return img


def thermometer() -> Image.Image:
    """Ein Thermometer auf einem Holzbrett: Glasröhre (innen offen – die Säule zeichnet das Spiel), Teilstriche, unten die Kugel."""
    w, h = 22, 132
    img = Image.new("RGBA", (w, h), CLEAR)
    px = img.load()
    wood(px, 0, 0, w, h, pal("#3a2414", "#5a3a1c", "#7a5228", "#a07038", "#c89458"), 7305, base=0.55, vertical=True)
    for y in range(h):
        px[0, y] = hexc("#1a0e06")
        px[w - 1, y] = hexc("#1a0e06")
    for x in range(w):
        px[x, 0] = hexc("#1a0e06")
        px[x, h - 1] = hexc("#1a0e06")
    # die Röhre: x 8..14 offen von y 6 bis 118
    for y in range(6, 119):
        for x in range(8, 15):
            px[x, y] = CLEAR
        px[7, y] = (200, 230, 240, 255)
        px[15, y] = (110, 140, 160, 255)
    for x in range(8, 15):
        px[x, 5] = (200, 230, 240, 255)
    # die Kugel unten
    for y in range(114, 128):
        for x in range(4, 19):
            d = math.hypot(x + 0.5 - 11.5, y + 0.5 - 121)
            if d <= 6.5:
                px[x, y] = hexc("#b82418") if d < 5 else hexc("#6a1008")
                if (x - 11) + (y - 121) < -4 and d < 5:
                    px[x, y] = hexc("#ff8a6a")
    # Teilstriche links
    for i in range(11):
        y = 112 - i * 10
        for x in range(3, 7 if i % 5 == 0 else 5):
            px[x, y] = hexc("#f0dcb4")
    return img


def bellows(pressed: bool) -> Image.Image:
    w, h = 56, 36
    img = Image.new("RGBA", (w, h), CLEAR)
    px = img.load()
    squeeze = 6 if pressed else 0
    leather = pal("#3a1a0c", "#5a2a14", "#7a3c1c", "#9a5228")
    top = 6 + squeeze
    for y in range(top, 32):
        for x in range(8, 52):
            px[x, y] = pa.pick_dither(leather, clamp01(0.5 + (0.2 if y < top + 3 else 0) - (y - top) / 60 + (h01(x // 3, y // 3, 7306) - 0.5) * 0.2),
                                      x, y, 0.5)
    for x in range(6, 54):
        for y in (top - 2, top - 1):
            px[x, y] = MAPLE[4] if y == top - 2 else MAPLE[2]
        for y in (32, 33):
            px[x, y] = MAPLE[3] if y == 32 else MAPLE[1]
    # Falten
    for i in range(1, 4):
        y = top + i * (26 - squeeze) // 4
        for x in range(10, 50):
            px[x, y] = leather[0]
    # die Düse links
    for y in range(26, 31):
        for x in range(0, 8):
            px[x, y] = IRON[4] if y == 26 else IRON[2]
    # die Griffe rechts
    for y in (top - 4, top - 3):
        for x in range(48, 56):
            px[x, y] = MAPLE[3]
    return img


def glow() -> Image.Image:
    w, h = 96, 40
    img = Image.new("RGBA", (w, h), CLEAR)
    px = img.load()
    for y in range(h):
        for x in range(w):
            d = math.hypot((x + 0.5 - w / 2) / (w / 2), (y + 0.5 - h * 0.75) / (h * 0.75))
            if d < 1:
                a = round(200 * (1 - d) ** 1.4)
                px[x, y] = (255, 150, 50, a)
    return img


def oven() -> Image.Image:
    img = Image.new("RGBA", (512, 256), CLEAR)
    img.alpha_composite(oven_wall(), (0, 0))
    img.alpha_composite(big_flames(), (288, 0))
    img.alpha_composite(thermometer(), (288, 48))
    img.alpha_composite(bellows(False), (312, 48))
    img.alpha_composite(bellows(True), (312, 84))
    img.alpha_composite(glow(), (368, 48))
    return img


# =============================================================================================
# Das Schneidebrett
# =============================================================================================

def board_stage() -> Image.Image:
    img = Image.new("RGBA", (STAGE_W, STAGE_H), CLEAR)
    px = img.load()
    # der Tisch
    wood(px, 0, 0, STAGE_W, STAGE_H, TABLE, 7401, base=0.5)
    # das Brett (mit gerundeten Ecken und einer Saftrinne)
    x0, y0, x1, y1 = 20, 16, 244, 136
    for y in range(y0, y1):
        for x in range(x0, x1):
            rx, ry = min(x - x0, x1 - 1 - x), min(y - y0, y1 - 1 - y)
            if rx * rx + ry * ry < 0 or (rx < 6 and ry < 6 and math.hypot(6 - rx, 6 - ry) > 6):
                continue
            ring = math.sin((y * 0.33 + 3 * math.sin(x * 0.05)) * 1.1)
            v = 0.55 + ring * 0.12 + (h01(x // 9, y, 7402) - 0.5) * 0.1
            if rx == 0 or ry == 0:
                v = 0.12
            elif rx == 1 or ry == 1:
                v = 0.85 if (x - x0 == 1 or y - y0 == 1) else 0.3
            elif rx in (6, 7) or ry in (6, 7):
                # die Saftrinne
                v = 0.3 if (rx == 6 or ry == 6) else 0.7
            px[x, y] = pa.pick_dither(MAPLE, clamp01(v), x, y, 0.5)
    # Kräuter in der Ecke oben links, Knoblauch unten rechts
    for i, (hx, hy) in enumerate(((32, 26), (40, 24), (36, 32), (46, 30))):
        disc(px, hx, hy, 4, lambda x, y, d: hexc("#3c8a2c") if d > 2 else hexc("#6cbc3c"))
    for gx, gy in ((226, 122), (216, 126)):
        disc(px, gx, gy, 5, lambda x, y, d: hexc("#f0e8d8") if d < 4 else hexc("#b0a490"))
    return img


def knife() -> Image.Image:
    """Das Küchenmesser, die Klinge nach unten: oben der Griff aus Holz mit Nieten, die Zwinge, unten die Klinge mit Glanz."""
    w, h = 24, 52
    img = Image.new("RGBA", (w, h), CLEAR)
    px = img.load()
    for y in range(0, 18):
        for x in range(8, 16):
            v = 0.5 + (0.25 if x < 10 else -0.15 if x > 13 else 0)
            px[x, y] = pa.pick_dither(pal("#2a160a", "#3e220e", "#5a3418", "#7a4a24"), clamp01(v), x, y, 0.4)
    for y in (5, 12):
        px[11, y] = hexc("#d8dce4")
        px[12, y] = hexc("#a8acb4")
    for y in range(18, 21):
        for x in range(7, 17):
            px[x, y] = hexc("#c8ccd4") if y == 18 else hexc("#8a8e96")
    for y in range(21, 52):
        t = (y - 21) / 30
        left = 7 + round(t * t * 4)
        for x in range(left, 17):
            c = hexc("#e8ecf2") if x < left + 2 else hexc("#b8bec8") if x < 14 else hexc("#7c828c")
            if x == 16:
                c = hexc("#f8fbff")   # die Schneide
            px[x, y] = c
    return img


def fish_food() -> Image.Image:
    """Ein roher Fisch von der Seite (Kopf links): silberblauer Rücken, heller Bauch, Flossen, Auge."""
    w, h = 128, 40
    img = Image.new("RGBA", (w, h), CLEAR)
    px = img.load()
    for y in range(h):
        for x in range(w):
            t = x / 108
            if x <= 108:
                # vorn rund (der Kopf), nach hinten schmal bis zum Schwanzstiel
                half = 15 * math.sin(min(t, 0.5) * math.pi) ** 0.55 if t < 0.5 else 15 * (1 - (t - 0.5) / 0.5 * 0.8)
                if abs(y + 0.5 - 20) <= half:
                    rel = (y + 0.5 - (20 - half)) / max(1.0, 2 * half)
                    c = mix(hexc("#3c5a7a"), hexc("#a8c0d0"), min(1, rel * 1.8)) if rel < 0.55 else mix(hexc("#d8e4ea"), hexc("#f4f8fa"), rel)
                    if (x + y * 2) % 7 == 0 and rel < 0.5:
                        c = mix(c, hexc("#ffffff"), 0.25)
                    px[x, y] = c
            else:
                # die Schwanzflosse, gegabelt
                spread = (x - 108) * 0.9
                if abs(y + 0.5 - 20) <= 3 + spread and not (abs(y + 0.5 - 20) < (x - 116) * 0.7):
                    px[x, y] = hexc("#5a7a96") if abs(y + 0.5 - 20) > 2 + spread * 0.5 else hexc("#7a9ab4")
    disc(px, 14, 16, 2.6, lambda x, y, d: hexc("#101418") if d < 1.6 else hexc("#e8eef2"))
    for x in range(22, 25):
        for y in range(10, 30):
            if 0 <= y < h and px[x, y][3] and abs(y - 20) > 6:
                px[x, y] = mix(px[x, y], hexc("#2a3a4a"), 0.35)
    pa.outline(img, hexc("#1a2836"))
    return img


def veg(kind: str) -> Image.Image:
    w, h = 128, 32
    img = Image.new("RGBA", (w, h), CLEAR)
    px = img.load()
    if kind == "root":
        body = pal("#8a3a0c", "#c85a14", "#f08a28", "#ffb050")
        for y in range(h):
            for x in range(w):
                t = x / 110
                half = 11 * (1 - t ** 1.4) if x <= 110 else 0
                if half > 0 and abs(y + 0.5 - 16) <= half:
                    rel = (y + 0.5 - (16 - half)) / (2 * half)
                    v = 0.75 - rel * 0.6
                    if (x * 3) % 17 == 0 and 0.2 < rel < 0.8:
                        v -= 0.3
                    px[x, y] = pa.pick_dither(body, clamp01(v), x, y, 0.4)
        # das Grün am dicken Ende (links)
        for i in range(5):
            for j in range(10):
                x = 2 - j // 3
                y = 9 + i * 3 - j // 2
                if 0 <= x < w and 0 <= y < h:
                    px[max(0, x), y] = hexc("#4c9a34")
    else:
        body = pal("#2a6a24", "#3c8a2c", "#5cae3c", "#8ad060")
        for y in range(h):
            for x in range(w):
                half = 10 - (2 if x > 96 else 0)
                if 4 <= x <= 124 and abs(y + 0.5 - 16) <= half:
                    rel = (y + 0.5 - (16 - half)) / (2 * half)
                    v = 0.8 - rel * 0.6 + (0.15 if (y % 5 == 0) else 0)
                    c = pa.pick_dither(body, clamp01(v), x, y, 0.4)
                    if x > 96:
                        c = mix(c, hexc("#f0f4e0"), min(1.0, (x - 96) / 20))
                    px[x, y] = c
    pa.outline(img, hexc("#1a1208"))
    return img


def shaker() -> Image.Image:
    """Ein Salzstreuer: Glas mit Salz, oben der Deckel aus Blech mit Löchern."""
    w, h = 20, 30
    img = Image.new("RGBA", (w, h), CLEAR)
    px = img.load()
    for y in range(0, 8):
        for x in range(4, 16):
            px[x, y] = IRON[5] if y < 2 else IRON[4] if x < 8 else IRON[3]
    for x in (6, 9, 12):
        px[x, 1] = IRON[0]
    for y in range(8, 30):
        for x in range(3, 17):
            edge = x in (3, 16) or y == 29
            c = hexc("#c8dce4") if edge else hexc("#f4f6f8") if y > 12 else hexc("#dfeaf0")
            if x == 5 and y < 26:
                c = hexc("#ffffff")
            px[x, y] = c
    return img


def season_bar() -> Image.Image:
    w, h = 14, 92
    img = Image.new("RGBA", (w, h), CLEAR)
    px = img.load()
    wood(px, 0, 0, w, h, pal("#3a2414", "#5a3a1c", "#7a5228", "#a07038"), 7403, base=0.55, vertical=True)
    for y in range(h):
        for x in range(w):
            if x in (0, w - 1) or y in (0, h - 1):
                px[x, y] = hexc("#1a0e06")
            elif 3 <= x <= w - 4 and 3 <= y <= h - 4:
                px[x, y] = DARK[1]
    return img


def board() -> Image.Image:
    img = Image.new("RGBA", (512, 256), CLEAR)
    img.alpha_composite(board_stage(), (0, 0))
    img.alpha_composite(knife(), (288, 0))
    img.alpha_composite(fish_food(), (320, 0))
    img.alpha_composite(veg("root"), (320, 40))
    img.alpha_composite(veg("green"), (320, 72))
    img.alpha_composite(shaker(), (288, 80))
    img.alpha_composite(season_bar(), (288, 112))
    return img


def main() -> None:
    out = sys.argv[1] if len(sys.argv) > 1 else OUT
    os.makedirs(out, exist_ok=True)
    for name, image in (("book", book()), ("stove", stove()), ("oven", oven()), ("board", board())):
        image.save(os.path.join(out, name + ".png"))
    print("Küchenbilder geschrieben nach", out)


if __name__ == "__main__":
    main()
