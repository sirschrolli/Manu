#!/usr/bin/env python3
"""
Die 3D-Modelle der Rucksäcke (2.0): echte Körper aus Quadern statt eines aufgeblasenen Bildes – Korpus, Deckel mit zwei
Riemen und Schnallen, Vortasche, zwei Seitentaschen, Tragegriff und hinten die beiden Schultergurte (mit Abstand zum Rücken,
damit man sie als Schlaufen erkennt). Der große Rucksack ist größer, aus dunklem Leder, mit Schnallen aus Chaoseisen, Ecken aus
Seesilber und einer aufgerollten roten Decke obenauf.

Jeder Quader bekommt seine Flächen in einem eigenen Bild (64 x 64, ein Pixel je Sechzehntelblock wie bei Minecraft), das
dieses Skript Fläche für Fläche malt und zusammensetzt. Im Inventar bleibt das flache Bild (item/backpack), überall sonst
(Hand, Boden, Rahmen) zeigt sich das Modell (siehe datagen.MineralModels).

Aufruf:  python3 tools/backpack_models.py                  schreibt Modelle und Bilder
         python3 tools/backpack_models.py --preview a.png   zusätzlich eine Vorschau (eigener kleiner Renderer)
"""
from __future__ import annotations

import json
import math
import os
import sys
from typing import Callable

from PIL import Image

import backpack_textures as bt
import item_style as st

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "src/main/resources/assets/kingdomsatwar")
ATLAS = 64

Color = tuple[int, int, int, int]
Ramp = list[Color]

# Flächen: Richtung -> (Breite, Höhe) aus (dx, dy, dz)
DIRS = ("north", "south", "east", "west", "up", "down")


class Canvas:
    """Ein kleines Pixelbild einer Fläche, so gemalt, wie man die Fläche von außen sieht (links nach rechts, oben nach unten)."""

    def __init__(self, w: int, h: int):
        self.w, self.h = w, h
        self.px: list[list[Color | None]] = [[None] * w for _ in range(h)]

    def set(self, x: int, y: int, c: Color) -> None:
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[y][x] = c

    def get(self, x: int, y: int) -> Color | None:
        return self.px[y][x] if 0 <= x < self.w and 0 <= y < self.h else None

    def image(self) -> Image.Image:
        img = Image.new("RGBA", (self.w, self.h), (0, 0, 0, 0))
        for y in range(self.h):
            for x in range(self.w):
                if self.px[y][x] is not None:
                    img.putpixel((x, y), self.px[y][x])
        return img


Painter = Callable[[int, int], Canvas]


def grain(ramp: Ramp, base: int = 4, seed: int = 0, amount: float = 0.2, dark_edges: str = "") -> Painter:
    """Leder mit feiner Narbung; {@code dark_edges} (Buchstaben l, r, t, b) dunkelt Ränder ab (Rundung)."""

    def paint(w: int, h: int) -> Canvas:
        c = Canvas(w, h)
        for y in range(h):
            for x in range(w):
                lvl = base
                # weiche Flecken (2-3 Pixel) statt einzelner Sprenkel; nur selten heller
                n = st.smooth_noise(seed, x, y, 2.2) + 0.35 * st.noise(seed + 7, x, y)
                if n < -1 + amount * 2.2:
                    lvl -= 1
                elif n > 1.2 - amount * 0.5:
                    lvl += 1
                if ("l" in dark_edges and x == 0) or ("r" in dark_edges and x == w - 1) or ("t" in dark_edges and y == 0) \
                        or ("b" in dark_edges and y == h - 1):
                    lvl = min(lvl, base - 1)
                c.set(x, y, ramp[max(0, min(6, lvl))])
        return c

    return paint


def flat(color: Color) -> Painter:
    def paint(w: int, h: int) -> Canvas:
        c = Canvas(w, h)
        for y in range(h):
            for x in range(w):
                c.set(x, y, color)
        return c

    return paint


def then(base: Painter, *steps: Callable[[Canvas], None]) -> Painter:
    """Erst {@code base}, dann die Einzelheiten."""

    def paint(w: int, h: int) -> Canvas:
        c = base(w, h)
        for step in steps:
            step(c)
        return c

    return paint


def strap_cols(ramp: Ramp, cols: list[int], rows: range | None = None, holes: bool = False) -> Callable[[Canvas], None]:
    """Senkrechte Riemen (je zwei Pixel breit: links hell, rechts dunkel) ab den Spalten {@code cols}."""

    def step(c: Canvas) -> None:
        for x0 in cols:
            for y in (rows if rows is not None else range(c.h)):
                c.set(x0, y, ramp[5])
                c.set(x0 + 1, y, ramp[3])
                if holes and y % 2 == 1:
                    c.set(x0, y, ramp[2])
    return step


def strap_rows(ramp: Ramp, rows: list[int], cols: range | None = None) -> Callable[[Canvas], None]:
    """Waagerechte Riemen (je zwei Pixel hoch: oben hell, unten dunkel)."""

    def step(c: Canvas) -> None:
        for y0 in rows:
            for x in (cols if cols is not None else range(c.w)):
                c.set(x, y0, ramp[5])
                c.set(x, y0 + 1, ramp[3])
    return step


def stitch_row(thread: Ramp, y: int, x0: int = 1, x1: int | None = None, phase: int = 0) -> Callable[[Canvas], None]:
    """Eine Naht (gestrichelt) in Zeile {@code y}."""

    def step(c: Canvas) -> None:
        for x in range(x0, c.w - 1 if x1 is None else x1):
            if (x + phase) % 2 == 0:
                c.set(x, y, thread[2])
    return step


def stitch_col(thread: Ramp, x: int, y0: int = 1, y1: int | None = None, phase: int = 0) -> Callable[[Canvas], None]:
    def step(c: Canvas) -> None:
        for y in range(y0, c.h - 1 if y1 is None else y1):
            if (y + phase) % 2 == 0:
                c.set(x, y, thread[2])
    return step


def row(ramp: Ramp, y: int, level: int, x0: int = 0, x1: int | None = None) -> Callable[[Canvas], None]:
    def step(c: Canvas) -> None:
        for x in range(x0, c.w if x1 is None else x1):
            c.set(x, y, ramp[level])
    return step


def col(ramp: Ramp, x: int, level: int, y0: int = 0, y1: int | None = None) -> Callable[[Canvas], None]:
    def step(c: Canvas) -> None:
        for y in range(y0, c.h if y1 is None else y1):
            c.set(x, y, ramp[level])
    return step


def dot(color: Color, x: int, y: int) -> Callable[[Canvas], None]:
    def step(c: Canvas) -> None:
        c.set(x if x >= 0 else c.w + x, y if y >= 0 else c.h + y, color)
    return step


def metal(ramp: Ramp) -> Painter:
    """Ein Metallbeschlag: oben links Glanz, unten rechts Schatten."""

    def paint(w: int, h: int) -> Canvas:
        c = Canvas(w, h)
        for y in range(h):
            for x in range(w):
                t = (x / max(1, w - 1) + y / max(1, h - 1)) / 2.0
                lvl = 6 if t < 0.2 else 5 if t < 0.45 else 4 if t < 0.75 else 3
                c.set(x, y, ramp[lvl])
        return c

    return paint


def shadow_straps(cols: list[int], y: int) -> Callable[[Canvas], None]:
    """Die Riemen im Schatten unter dem Deckelrand (dunkler)."""

    def step(c: Canvas) -> None:
        for x0 in cols:
            c.set(x0, y, S[3])
            c.set(x0 + 1, y, S[2])
    return step


def buckle(ramp: Ramp) -> dict[str, Painter]:
    """Eine Schnalle (3 x 2): oben der Bügel, unten links und rechts die Wangen, dazwischen der Riemen."""

    def front(w: int, h: int) -> Canvas:
        c = Canvas(w, h)
        for x in range(w):
            c.set(x, 0, ramp[5 if x == 0 else 4 if x < w - 1 else 3])
        for y in range(1, h):
            c.set(0, y, ramp[4])
            c.set(w - 1, y, ramp[2])
            for x in range(1, w - 1):
                c.set(x, y, S[4])
        return c

    return {"south": front, "east": flat(ramp[2]), "west": flat(ramp[3]), "up": flat(ramp[5]), "down": flat(ramp[1])}


class Box:
    """Ein Quader des Modells (Einheiten: Sechzehntelblock) mit einem Maler je sichtbarer Fläche."""

    def __init__(self, name: str, frm: tuple[float, float, float], to: tuple[float, float, float], faces: dict[str, Painter]):
        self.name = name
        self.frm = frm
        self.to = to
        self.faces = faces

    def size(self, d: str) -> tuple[float, float]:
        dx, dy, dz = (self.to[i] - self.frm[i] for i in range(3))
        return {"north": (dx, dy), "south": (dx, dy), "east": (dz, dy), "west": (dz, dy), "up": (dx, dz), "down": (dx, dz)}[d]

    def corners(self, d: str) -> list[tuple[float, float, float]]:
        """Die Ecken der Fläche in Bildreihenfolge (oben links, oben rechts, unten rechts, unten links), von außen gesehen."""
        (x0, y0, z0), (x1, y1, z1) = self.frm, self.to
        return {
            "south": [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
            "north": [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)],
            "east": [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)],
            "west": [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)],
            "up": [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)],
            "down": [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)],
        }[d]


class Atlas:
    """Legt die Flächenbilder nebeneinander in ein Bild (Regalpacken)."""

    def __init__(self, size: int = ATLAS):
        self.size = size
        self.img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        self.x = 0
        self.y = 0
        self.row = 0

    def put(self, img: Image.Image) -> tuple[int, int]:
        w, h = img.size
        if self.x + w > self.size:
            self.x = 0
            self.y += self.row
            self.row = 0
        if self.y + h > self.size:
            raise ValueError("Bild zu klein für alle Flächen")
        at = (self.x, self.y)
        self.img.alpha_composite(img, at)
        self.x += w
        self.row = max(self.row, h)
        return at


def build(name: str, boxes: list[Box], display: dict) -> tuple[dict, Image.Image, list]:
    """Malt alle Flächen, packt sie ins Bild und gibt Modell, Bild und (für die Vorschau) die Flächen zurück."""
    atlas = Atlas()
    # große Flächen zuerst (besser gepackt)
    jobs = []
    for box in boxes:
        for d, painter in box.faces.items():
            w, h = box.size(d)
            pw, ph = max(1, math.ceil(w - 1e-6)), max(1, math.ceil(h - 1e-6))
            jobs.append((ph, pw, box, d, painter))
    jobs.sort(key=lambda j: (-j[0], -j[1]))
    placed: dict[tuple[str, str], tuple[int, int, int, int]] = {}
    for ph, pw, box, d, painter in jobs:
        img = painter(pw, ph).image()
        x, y = atlas.put(img)
        placed[(box.name, d)] = (x, y, pw, ph)
    texture = f"kingdomsatwar:item/{name}"
    elements = []
    faces_out = []
    scale = 16.0 / atlas.size
    for box in boxes:
        faces = {}
        for d in box.faces:
            x, y, pw, ph = placed[(box.name, d)]
            faces[d] = {"uv": [round(x * scale, 4), round(y * scale, 4), round((x + pw) * scale, 4), round((y + ph) * scale, 4)],
                        "texture": "#0"}
            faces_out.append((box, d, (x, y, pw, ph)))
        elements.append({"name": box.name, "from": list(box.frm), "to": list(box.to), "faces": faces})
    model = {"textures": {"0": texture, "particle": texture.replace("_3d", "")}, "elements": elements, "display": display}
    return model, atlas.img, faces_out


# =====================================================================================
# Farben
# =====================================================================================

L = bt.LEATHER
D = bt.DARK_LEATHER
S = bt.STRAP
T = bt.THREAD
M = bt.MITHRIL
B = bt.SEA_SILVER
E = bt.CHAOS_IRON
R = bt.BLANKET


# =====================================================================================
# Der Rucksack
# =====================================================================================

def backpack() -> list[Box]:
    boxes = [
        # Korpus 10 x 12 x 6; oben deckt ihn der Deckel ganz ab
        Box("body", (3, 0, 5), (13, 12, 11), {
            "south": then(grain(L, 4, 1, dark_edges="lrb"), row(L, 5, 2), row(L, 6, 3, 1, 9),
                          strap_cols(S, [1, 7], range(6, 7)), shadow_straps([1, 7], 5)),
            "north": then(grain(D, 4, 2, dark_edges="lrtb"), col(D, 4, 3, 1, 11), col(D, 5, 3, 1, 11), row(D, 6, 3, 1, 9),
                          row(D, 1, 5, 1, 4), row(D, 1, 5, 6, 9), row(D, 7, 5, 1, 4), row(D, 7, 5, 6, 9)),
            "east": then(grain(L, 3, 3, dark_edges="b"), stitch_col(T, 3, 1, 11)),
            "west": then(grain(L, 3, 4, dark_edges="b"), stitch_col(T, 2, 1, 11, phase=1)),
            "down": grain(D, 2, 5),
        }),
        # Deckel: oben (12 x 7, steht hinten und an den Seiten über) und vorn herunterhängend (12 x 6)
        Box("flap_top", (2, 12, 4), (14, 13, 11), {
            "up": then(grain(L, 4, 6, dark_edges="lrt"), strap_cols(S, [2, 8]), stitch_row(T, 1, 1, 11)),
            "north": grain(L, 3, 7),
            "east": grain(L, 3, 8),
            "west": grain(L, 3, 9),
            "down": grain(L, 2, 10),
        }),
        Box("flap_front", (2, 7, 11), (14, 13, 12), {
            "south": then(grain(L, 4, 11, dark_edges="lr"), row(L, 0, 5), row(L, 5, 3), stitch_row(T, 4, 1, 11),
                          strap_cols(S, [2, 8], range(0, 6))),
            "up": then(grain(L, 4, 12), strap_cols(S, [2, 8])),
            "east": grain(L, 3, 13),
            "west": grain(L, 3, 14),
            "down": then(grain(L, 2, 15), strap_cols(S, [2, 8])),
        }),
        # die Vortasche über die ganze Breite; die Riemen laufen vom Deckel über sie hinweg zu den Schnallen
        Box("pocket", (3, 1, 11), (13, 5, 12.5), {
            "south": then(grain(L, 4, 16, dark_edges="lrb"), row(L, 0, 5), row(L, 1, 3), strap_cols(S, [1, 7])),
            "up": then(grain(L, 5, 17), row(L, 0, 6), strap_cols(S, [1, 7])),
            "east": grain(L, 3, 18),
            "west": grain(L, 3, 19),
            "down": grain(L, 2, 20),
        }),
        # zwei Schnallen aus Mithril unten auf der Vortasche
        Box("buckle_left", (3.5, 1.5, 12.5), (6.5, 3.5, 13.25), buckle(M)),
        Box("buckle_right", (9.5, 1.5, 12.5), (12.5, 3.5, 13.25), buckle(M)),
        # Seitentaschen
        Box("side_left", (2, 1, 6), (3, 7, 10), {
            "west": then(grain(L, 4, 21, dark_edges="lrb"), row(S, 0, 4), row(S, 1, 3), stitch_row(T, 3, 1, 3)),
            "up": flat(L[5]), "north": grain(L, 3, 22), "south": grain(L, 3, 23), "down": flat(L[2]),
        }),
        Box("side_right", (13, 1, 6), (14, 7, 10), {
            "east": then(grain(L, 4, 24, dark_edges="lrb"), row(S, 0, 4), row(S, 1, 3), stitch_row(T, 3, 1, 3)),
            "up": flat(L[5]), "north": grain(L, 3, 25), "south": grain(L, 3, 26), "down": flat(L[2]),
        }),
        # Tragegriff
        Box("handle_left", (5.5, 13, 7), (6.5, 14.5, 8), {"south": flat(S[4]), "north": flat(S[3]), "west": flat(S[4]), "east": flat(S[2])}),
        Box("handle_right", (9.5, 13, 7), (10.5, 14.5, 8), {"south": flat(S[4]), "north": flat(S[3]), "east": flat(S[3]), "west": flat(S[2])}),
        Box("handle_top", (5.5, 14.5, 7), (10.5, 15.5, 8), {
            "up": then(flat(S[5]), row(S, 0, 6, 1, 4)), "south": then(flat(S[4]), row(S, 0, 5)), "north": flat(S[3]),
            "east": flat(S[3]), "west": flat(S[4]), "down": flat(S[2]),
        }),
    ]
    # Schultergurte hinten: oben und unten angenäht, dazwischen mit Abstand zum Rücken (die Schlaufe)
    for side, x0 in (("left", 4), ("right", 10)):
        x1 = x0 + 2
        boxes += [
            Box(f"strap_{side}_top", (x0, 10, 3), (x1, 12, 5), {
                "north": then(flat(S[4]), col(S, 0, 5)), "up": flat(S[5]), "east": flat(S[3]), "west": flat(S[4]), "down": flat(S[2]),
            }),
            Box(f"strap_{side}_mid", (x0, 3, 3), (x1, 10, 4), {
                "north": then(flat(S[4]), col(S, 0, 5), dot(M[5], 0, 3), dot(M[3], 1, 3), dot(M[4], 0, 4), dot(M[2], 1, 4)),
                "south": flat(S[2]), "east": flat(S[3]), "west": flat(S[4]),
            }),
            Box(f"strap_{side}_bottom", (x0, 1, 3), (x1, 3, 5), {
                "north": then(flat(S[4]), col(S, 0, 5)), "down": flat(S[2]), "east": flat(S[3]), "west": flat(S[4]), "up": flat(S[3]),
            }),
        ]
    return boxes


# =====================================================================================
# Der große Rucksack
# =====================================================================================

def large_backpack() -> list[Box]:
    DL = D  # dunkles Leder
    boxes = [
        Box("body", (2, 0, 4), (14, 13, 11), {
            "south": then(grain(DL, 4, 31, dark_edges="lrb"), row(DL, 5, 2), row(DL, 6, 3, 1, 11), strap_cols(S, [1, 9], range(6, 7)),
                          shadow_straps([1, 9], 5)),
            "north": then(grain(DL, 3, 32, dark_edges="lrtb"), col(DL, 5, 2, 1, 12), col(DL, 6, 2, 1, 12), row(DL, 6, 2, 1, 11),
                          row(DL, 1, 4, 1, 5), row(DL, 1, 4, 7, 11), row(DL, 7, 4, 1, 5), row(DL, 7, 4, 7, 11)),
            "east": then(grain(DL, 3, 33, dark_edges="b"), stitch_col(T, 3, 1, 12)),
            "west": then(grain(DL, 3, 34, dark_edges="b"), stitch_col(T, 3, 1, 12, phase=1)),
            "down": grain(DL, 2, 35),
        }),
        Box("flap_top", (1, 13, 3), (15, 14, 11), {
            "up": then(grain(DL, 4, 36, dark_edges="lrt"), strap_cols(S, [2, 10])),
            "north": grain(DL, 3, 37), "east": grain(DL, 3, 38), "west": grain(DL, 3, 39), "down": grain(DL, 2, 40),
        }),
        Box("flap_front", (1, 8, 11), (15, 14, 12), {
            "south": then(grain(DL, 4, 41, dark_edges="lr"), row(DL, 0, 5), row(DL, 5, 3), row(B, 5, 4, 1, 13),
                          strap_cols(S, [2, 10], range(0, 6))),
            "up": then(grain(DL, 4, 42), strap_cols(S, [2, 10])),
            "east": grain(DL, 3, 43), "west": grain(DL, 3, 44),
            "down": then(flat(B[3]), strap_cols(S, [2, 10])),
        }),
        Box("pocket", (2, 1, 11), (14, 6, 12.75), {
            "south": then(grain(DL, 4, 45, dark_edges="lrb"), row(DL, 0, 5), row(DL, 1, 3), strap_cols(S, [1, 9])),
            "up": then(grain(DL, 5, 46), row(DL, 0, 6), strap_cols(S, [1, 9])), "east": grain(DL, 3, 47), "west": grain(DL, 3, 48),
            "down": grain(DL, 2, 49),
        }),
        Box("buckle_left", (2.5, 1.5, 12.75), (5.5, 3.5, 13.5), buckle(E)),
        Box("buckle_right", (10.5, 1.5, 12.75), (13.5, 3.5, 13.5), buckle(E)),
        Box("side_left", (1, 1, 5), (2, 8, 10), {
            "west": then(grain(DL, 4, 50, dark_edges="lrb"), row(S, 0, 4), row(S, 1, 3), stitch_row(T, 3, 1, 4)),
            "up": flat(DL[5]), "north": grain(DL, 3, 51), "south": grain(DL, 3, 52), "down": flat(DL[2]),
        }),
        Box("side_right", (14, 1, 5), (15, 8, 10), {
            "east": then(grain(DL, 4, 53, dark_edges="lrb"), row(S, 0, 4), row(S, 1, 3), stitch_row(T, 3, 1, 4)),
            "up": flat(DL[5]), "north": grain(DL, 3, 54), "south": grain(DL, 3, 55), "down": flat(DL[2]),
        }),
    ]
    # Ecken aus Seesilber unten
    for i, (x0, z0) in enumerate(((1.75, 3.75), (12.75, 3.75), (1.75, 9.75), (12.75, 9.75))):
        boxes.append(Box(f"corner_{i}", (x0, -0.25, z0), (x0 + 1.5, 1.25, z0 + 1.5), {
            "north": metal(B), "south": metal(B), "east": metal(B), "west": metal(B), "down": flat(B[2]), "up": flat(B[5]),
        }))
    # die Deckenrolle: zwei Quader über Kreuz (rundlicher Querschnitt), die Enden zeigen die Wicklung; zwei Gurte darum
    def roll_end(w: int, h: int) -> Canvas:
        c = Canvas(w, h)
        cx, cy = (w - 1) / 2.0, (h - 1) / 2.0
        for y in range(h):
            for x in range(w):
                d = max(abs(x - cx) / max(1.0, cx + 0.5), abs(y - cy) / max(1.0, cy + 0.5))
                c.set(x, y, R[5] if d > 0.7 else R[2] if d > 0.35 else R[4])
        return c
    boxes += [
        Box("roll_core", (1.5, 14, 6), (14.5, 18, 9), {
            "up": then(grain(R, 5, 56), row(R, 0, 6)), "north": grain(R, 3, 57), "south": then(grain(R, 4, 58), row(R, 0, 5)),
            "east": roll_end, "west": roll_end,
        }),
        Box("roll_wide", (1.25, 15, 5), (14.75, 17, 10), {
            "north": grain(R, 3, 59), "south": then(grain(R, 4, 60), row(R, 1, 3)), "up": grain(R, 5, 61),
            "down": grain(R, 2, 62), "east": roll_end, "west": roll_end,
        }),
    ]
    boxes += [
        Box("handle_left", (6, 14, 3.25), (7, 15.5, 4.25), {"south": flat(S[4]), "north": flat(S[3]), "west": flat(S[4]), "east": flat(S[2])}),
        Box("handle_right", (9, 14, 3.25), (10, 15.5, 4.25), {"south": flat(S[4]), "north": flat(S[3]), "east": flat(S[3]), "west": flat(S[2])}),
        Box("handle_top", (6, 15.5, 3.25), (10, 16.5, 4.25), {
            "up": then(flat(S[5]), row(S, 0, 6, 1, 3)), "south": flat(S[3]), "north": then(flat(S[4]), row(S, 0, 5)),
            "east": flat(S[3]), "west": flat(S[4]), "down": flat(S[2]),
        }),
    ]
    for side, x0 in (("left", 4), ("right", 11)):
        boxes += [
            Box(f"roll_strap_{side}_a", (x0, 13.75, 5.75), (x0 + 1, 18.25, 9.25), {
                "up": flat(S[5]), "north": flat(S[3]), "south": flat(S[4]), "east": flat(S[3]), "west": flat(S[4]),
            }),
            Box(f"roll_strap_{side}_b", (x0, 14.75, 4.75), (x0 + 1, 17.25, 10.25), {
                "north": flat(S[3]), "south": then(flat(S[4]), dot(B[5], 0, 1)), "east": flat(S[3]), "west": flat(S[4]), "up": flat(S[5]),
            }),
        ]
    for side, x0 in (("left", 3), ("right", 11)):
        x1 = x0 + 2
        boxes += [
            Box(f"strap_{side}_top", (x0, 10, 2), (x1, 13, 4), {
                "north": then(flat(S[4]), col(S, 0, 5)), "up": flat(S[5]), "east": flat(S[3]), "west": flat(S[4]), "down": flat(S[2]),
            }),
            Box(f"strap_{side}_mid", (x0, 3, 2), (x1, 10, 3), {
                "north": then(flat(S[4]), col(S, 0, 5), dot(E[5], 0, 3), dot(E[3], 1, 3), dot(E[4], 0, 4), dot(E[2], 1, 4)),
                "south": flat(S[2]), "east": flat(S[3]), "west": flat(S[4]),
            }),
            Box(f"strap_{side}_bottom", (x0, 1, 2), (x1, 3, 4), {
                "north": then(flat(S[4]), col(S, 0, 5)), "down": flat(S[2]), "east": flat(S[3]), "west": flat(S[4]), "up": flat(S[3]),
            }),
        ]
    return boxes


# =====================================================================================
# Haltung
# =====================================================================================

def display(large: bool, variant: dict | None = None) -> dict:
    """
    In fremder Hand hängt der Rucksack am Griff neben dem Bein, die Vorderseite nach vorn (hinten sieht man die Schultergurte) –
    ein wenig nach außen versetzt, damit er nicht ins Bein ragt; aus eigener Sicht unten rechts, ganz zu sehen, die Vorderseite
    zum Spieler gekippt (Deckel, Riemen, Schnallen, Vortasche). Am Boden und im Rahmen gut erkennbar groß.
    """
    third = {"rotation": [90, 180, 0], "translation": [2.5, 1.9, -3.6], "scale": [0.45, 0.45, 0.45]} if large else \
        {"rotation": [90, 180, 0], "translation": [1.5, 0, -3.3], "scale": [0.48, 0.48, 0.48]}
    first = {"rotation": [-22, -20, 0], "translation": [-1.5, 3.5, -2.5], "scale": [0.35, 0.35, 0.35]}
    out = {
        "thirdperson_righthand": third,
        "thirdperson_lefthand": third,
        "firstperson_righthand": first,
        "firstperson_lefthand": {"rotation": [-22, 20, 0], "translation": first["translation"], "scale": first["scale"]},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.38, 0.38, 0.38]},
        "gui": {"rotation": [25, 200, 0], "translation": [0, 0, 0], "scale": [0.62, 0.62, 0.62]},
        "head": {"rotation": [0, 180, 0], "translation": [0, 13, 7], "scale": [1, 1, 1]},
        "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.75, 0.75, 0.75]},
    }
    if variant:
        for key, value in variant.items():
            out[key] = value
            if key == "firstperson_righthand":
                out["firstperson_lefthand"] = {"rotation": [value["rotation"][0], -value["rotation"][1], -value["rotation"][2]],
                                               "translation": value["translation"], "scale": value["scale"]}
    return out


# Versuchsweise Haltungen für die Vorführung (nur mit --variants geschrieben, nicht Teil der Mod)
VARIANTS: dict[str, dict] = {
    "t1": {},
    "t2": {"firstperson_righthand": {"rotation": [-10, -35, 0], "translation": [0, 2, -1], "scale": [0.38, 0.38, 0.38]}},
    "t3": {"firstperson_righthand": {"rotation": [-25, -15, 5], "translation": [-2, 3.5, -3], "scale": [0.34, 0.34, 0.34]}},
}


# =====================================================================================
# Vorschau: ein kleiner Renderer (parallel projiziert, Maleralgorithmus)
# =====================================================================================

SHADE = {"up": 1.0, "down": 0.5, "north": 0.8, "south": 0.8, "east": 0.6, "west": 0.6}


def render(model_faces: list, atlas: Image.Image, yaw: float, pitch: float, size: int = 360, zoom: float = 15.0) -> Image.Image:
    """Parallelprojektion mit Tiefenpuffer: jede Fläche Pixel für Pixel, die nächste gewinnt."""
    import numpy as np

    cy, sy = math.cos(math.radians(yaw)), math.sin(math.radians(yaw))
    cp, sp = math.cos(math.radians(pitch)), math.sin(math.radians(pitch))

    def project(p):
        x, y, z = p[0] - 8, p[1] - 8, p[2] - 8
        x, z = x * cy + z * sy, -x * sy + z * cy          # Drehung um y
        y, z = y * cp - z * sp, y * sp + z * cp           # Neigung um x
        return np.array([size / 2 + x * zoom, size / 2 - y * zoom, z])

    tex = np.asarray(atlas.convert("RGBA"), dtype=np.float32)
    color = np.zeros((size, size, 4), dtype=np.float32)
    color[:, :] = (52, 56, 70, 255)
    depth = np.full((size, size), -1e9, dtype=np.float32)
    normals = {"north": (0, 0, -1), "south": (0, 0, 1), "east": (1, 0, 0), "west": (-1, 0, 0), "up": (0, 1, 0), "down": (0, -1, 0)}
    ys, xs = np.mgrid[0:size, 0:size]
    px = xs + 0.5
    py = ys + 0.5
    for box, d, (tx, ty, tw, th) in model_faces:
        nx, ny, nz = normals[d]
        nx, nz = nx * cy + nz * sy, -nx * sy + nz * cy
        ny, nz = ny * cp - nz * sp, ny * sp + nz * cp
        if nz <= 1e-6:
            continue
        p0, p1, _p2, p3 = (project(c) for c in box.corners(d))
        a = p1 - p0
        b = p3 - p0
        det = a[0] * b[1] - a[1] * b[0]
        if abs(det) < 1e-9:
            continue
        x0 = int(max(0, math.floor(min(p0[0], p1[0], p3[0], p0[0] + a[0] + b[0]))))
        x1 = int(min(size, math.ceil(max(p0[0], p1[0], p3[0], p0[0] + a[0] + b[0])) + 1))
        y0 = int(max(0, math.floor(min(p0[1], p1[1], p3[1], p0[1] + a[1] + b[1]))))
        y1 = int(min(size, math.ceil(max(p0[1], p1[1], p3[1], p0[1] + a[1] + b[1])) + 1))
        if x1 <= x0 or y1 <= y0:
            continue
        qx = px[y0:y1, x0:x1] - p0[0]
        qy = py[y0:y1, x0:x1] - p0[1]
        u = (qx * b[1] - qy * b[0]) / det
        v = (a[0] * qy - a[1] * qx) / det
        inside = (u >= 0) & (u < 1) & (v >= 0) & (v < 1)
        z = p0[2] + u * a[2] + v * b[2] + 0.001 * nz
        closer = inside & (z > depth[y0:y1, x0:x1])
        if not closer.any():
            continue
        tu = np.clip((u * tw).astype(int), 0, tw - 1) + tx
        tv = np.clip((v * th).astype(int), 0, th - 1) + ty
        sample = tex[tv, tu]
        opaque = closer & (sample[..., 3] > 10)
        shade = SHADE[d]
        region = color[y0:y1, x0:x1]
        region[opaque, :3] = sample[opaque, :3] * shade
        region[opaque, 3] = 255
        depth[y0:y1, x0:x1][opaque] = z[opaque]
    return Image.fromarray(color.astype(np.uint8), "RGBA")


def preview(path: str, models: list[tuple[str, list, Image.Image]]) -> None:
    views = [(25, 20), (-35, 15), (155, 20), (215, 30), (90, 10), (0, 70)]
    sheet = Image.new("RGBA", (len(views) * 300, len(models) * 300 + 64 * 0), (40, 40, 48, 255))
    for r, (_name, faces, atlas) in enumerate(models):
        for c, (yaw, pitch) in enumerate(views):
            img = render(faces, atlas, yaw, pitch, size=300, zoom=13.0)
            sheet.alpha_composite(img, (c * 300, r * 300))
    sheet.save(path)


def main() -> None:
    results = []
    for name, boxes in (("backpack_3d", backpack()), ("large_backpack_3d", large_backpack())):
        large = name.startswith("large")
        model, atlas, faces = build(name, boxes, display(large))
        os.makedirs(os.path.join(ASSETS, "models/item"), exist_ok=True)
        with open(os.path.join(ASSETS, "models/item", name + ".json"), "w", encoding="utf-8") as f:
            json.dump(model, f, separators=(",", ":"))
            f.write("\n")
        atlas.save(os.path.join(ASSETS, "textures/item", name + ".png"))
        results.append((name, faces, atlas))
        print(f"{name}: {len(model['elements'])} Quader")
        if "--variants" in sys.argv:
            for key, variant in VARIANTS.items():
                v = dict(model, display=display(large, variant))
                with open(os.path.join(ASSETS, "models/item", f"{name}_{key}.json"), "w", encoding="utf-8") as f:
                    json.dump(v, f, separators=(",", ":"))
                    f.write("\n")
                item = name.replace("_3d", "") + "_" + key
                os.makedirs(os.path.join(ASSETS, "items"), exist_ok=True)
                with open(os.path.join(ASSETS, "items", item + ".json"), "w", encoding="utf-8") as f:
                    json.dump({"model": {"type": "minecraft:model", "model": f"kingdomsatwar:item/{name}_{key}"}}, f)
                    f.write("\n")
    if "--preview" in sys.argv:
        preview(sys.argv[sys.argv.index("--preview") + 1], results)


if __name__ == "__main__":
    main()
