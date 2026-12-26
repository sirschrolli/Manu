#!/usr/bin/env python3
"""
Die kleinen Grafiken der Gruppe (seit 1.0 Beta 17) – Anzeige am linken Bildrand, Gruppenfenster und das Aufhelfen – im dunkelgoldenen Stil
des Heldenfensters (tools/hero_gui_textures.py):

  frame, frame_leader   Rahmen um das Gesicht (20×20, innen 16×16 frei); der des Anführers ist heller, mit einem Rubin
  bar, bar_health, bar_gold, bar_down   Lebensleiste: Fassung (66×7) und ihre Füllungen (64×5): rot, gold (Absorption), blass (am Boden)
  arrow                 Richtungspfeil (11×11, zeigt nach oben; das Spiel dreht ihn)
  crown, broken_heart   Krone des Anführers (9×7), gebrochenes Herz (9×9)
  help_bar, help_fill   Leiste beim Aufhelfen (104×11) und ihre Füllung (100×7)
  edge                  roter Bildrand für den, der am Boden liegt (128×72, wird auf den ganzen Schirm gestreckt)

Aufruf: python3 tools/group_gui.py
"""
from __future__ import annotations

import math
from pathlib import Path

from PIL import Image

OUT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/kingdomsatwar/textures/gui/sprites/group"
CLEAR = (0, 0, 0, 0)
INK = (17, 12, 20, 255)
GOLD = [(74, 47, 18), (122, 82, 30), (176, 128, 44), (226, 178, 74), (255, 224, 142), (255, 246, 214)]


def rgba(c, a=255):
    return (c[0], c[1], c[2], a)


def new(w, h):
    return Image.new("RGBA", (w, h), CLEAR)


def frame(leader: bool) -> Image.Image:
    img = new(20, 20)
    px = img.load()
    for i in range(20):
        for j in range(20):
            d = min(i, j, 19 - i, 19 - j)
            if d == 0:
                # außen dunkel, die Ecken ausgespart
                if (i in (0, 19)) and (j in (0, 19)):
                    continue
                px[i, j] = INK
            elif d == 1:
                lit = (19 - i) + (19 - j)      # Licht von links oben
                level = 2 + (1 if lit > 22 else 0) + (1 if leader else 0)
                if i in (1, 18) and j in (1, 18):
                    level += 1                 # Ziernägel in den Ecken
                elif (i * 3 + j * 5) % 7 == 0:
                    level -= 1                 # gehämmert
                px[i, j] = rgba(GOLD[max(0, min(5, level))])
    if leader:
        for x, y, c in ((9, 0, (255, 120, 120)), (10, 0, (214, 40, 56)), (9, 1, (214, 40, 56)), (10, 1, (142, 16, 34))):
            px[x, y] = rgba(c)
        for x, y in ((8, 0), (11, 0), (8, 1), (11, 1)):
            px[x, y] = rgba(GOLD[4])
    return img


def bar() -> Image.Image:
    img = new(66, 7)
    px = img.load()
    for x in range(66):
        for y in range(7):
            if x in (0, 65) or y in (0, 6):
                if x in (0, 65) and y in (0, 6):
                    continue
                px[x, y] = rgba(GOLD[1] if y == 0 or x == 0 else GOLD[0])
            else:
                px[x, y] = (24, 16, 26, 235) if y > 1 else (12, 8, 14, 245)
    return img


def fill(colors) -> Image.Image:
    img = new(64, 5)
    px = img.load()
    for x in range(64):
        for y in range(5):
            c = colors[y]
            if x % 16 == 15:       # feine Teilstriche: ein Viertel, die Hälfte …
                c = tuple(int(v * 0.72) for v in c)
            elif (x * 7 + y * 3) % 11 == 0 and y in (1, 2):
                c = tuple(min(255, int(v * 1.14)) for v in c)
            px[x, y] = rgba(c)
    return img


def sprite(rows: str, legend: dict[str, tuple]) -> Image.Image:
    lines = [line for line in rows.strip("\n").split("\n")]
    img = new(max(len(line) for line in lines), len(lines))
    px = img.load()
    for y, line in enumerate(lines):
        for x, ch in enumerate(line):
            if ch in legend:
                px[x, y] = rgba(legend[ch])
    return img


CROWN = """
o...o...o
co.oeo.oc
cdoddcoda
odddcddao
ocrdcrdao
obbbbbbbo
.ooooooo.
"""

HEART = """
.ooo.ooo.
orrro.rro
orwrr.oro
orrro.rro
oorr.orro
.oro.rro.
..oro.o..
...o.o...
....o....
"""

ARROW = """
.....o.....
....oeo....
....oeo....
...oeedo...
...oeedo...
..oeeddco..
..oedddco..
.oeddodcco.
.oedo.oddo.
oedo...odbo
ooo.....ooo
"""


def help_bar() -> Image.Image:
    img = new(104, 11)
    px = img.load()
    for x in range(104):
        for y in range(11):
            d = min(x, y, 103 - x, 10 - y)
            if d == 0:
                if x in (0, 103) and y in (0, 10):
                    continue
                px[x, y] = INK
            elif d == 1:
                px[x, y] = rgba(GOLD[4 if y == 1 else 2 if y == 9 else 3 if x == 1 else 2])
            else:
                px[x, y] = (20, 14, 24, 240)
    return img


def help_fill() -> Image.Image:
    img = new(100, 7)
    px = img.load()
    top, mid, low = (214, 255, 170), (112, 214, 98), (34, 122, 62)
    for x in range(100):
        for y in range(7):
            t = y / 6
            a, b, k = (top, mid, t * 2) if t < 0.5 else (mid, low, t * 2 - 1)
            c = tuple(round(a[i] + (b[i] - a[i]) * k) for i in range(3))
            if (x + y) % 8 < 2:        # schräge Bänder, die im Spiel wandern könnten
                c = tuple(min(255, int(v * 1.12) + 6) for v in c)
            px[x, y] = rgba(c)
    return img


def edge() -> Image.Image:
    w, h = 128, 72
    img = new(w, h)
    px = img.load()
    for x in range(w):
        for y in range(h):
            dx = (x + 0.5 - w / 2) / (w / 2)
            dy = (y + 0.5 - h / 2) / (h / 2)
            r = (abs(dx) ** 2.6 + abs(dy) ** 2.6) ** (1 / 2.6)
            k = max(0.0, min(1.0, (r - 0.42) / 0.62))
            k = k * k * (3 - 2 * k)
            # Adern: wie Blut, das vom Rand her ins Bild kriecht
            vein = 0.5 + 0.5 * math.sin(math.atan2(dy, dx) * 23 + r * 9) * math.sin(math.atan2(dy, dx) * 11 - 1.3)
            a = k * (0.72 + 0.28 * vein)
            px[x, y] = (round(118 - 60 * k), round(8 * (1 - k)), round(16 - 8 * k), round(225 * a))
    return img


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    legend = {"o": INK[:3], "a": GOLD[1], "b": GOLD[2], "c": GOLD[3], "d": GOLD[4], "e": GOLD[5], "r": (214, 40, 56), "w": (255, 190, 190)}
    pictures = {
        "frame": frame(False), "frame_leader": frame(True), "bar": bar(),
        "bar_health": fill([(255, 138, 118), (238, 74, 66), (212, 44, 48), (166, 24, 34), (112, 12, 24)]),
        "bar_gold": fill([(255, 246, 190), (255, 220, 110), (236, 178, 58), (190, 128, 34), (130, 82, 20)]),
        "bar_down": fill([(196, 176, 190), (150, 128, 146), (122, 100, 120), (90, 72, 90), (60, 46, 62)]),
        "crown": sprite(CROWN, legend), "broken_heart": sprite(HEART, legend), "arrow": sprite(ARROW, legend),
        "help_bar": help_bar(), "help_fill": help_fill(), "edge": edge(),
    }
    for name, img in pictures.items():
        img.save(OUT / f"{name}.png")
    print(f"{len(pictures)} Grafiken in {OUT.name}/ geschrieben")


if __name__ == "__main__":
    main()
