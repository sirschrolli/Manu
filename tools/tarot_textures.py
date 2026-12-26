#!/usr/bin/env python3
"""
Texturen der Wahrsagerin (seit 3.6.1): die zwölf Tarotkarten (Bilder 64 x 104 für das Tuch, auf dem sie die Karten legt, und kleine
Karten 16 x 16 als Gegenstände), der Kartenrücken, der Schein hinter einer Karte, das Samttuch (das Fenster) und die Kristallkugel
(Glas, Nebel, goldener Fuß).

Eine Karte: ein Goldrahmen mit dunkler Kante und runden Ecken, oben eine Plakette mit der römischen Zahl, unten eine mit einem
Edelstein (golden bei den Segen, rubinrot bei den Flüchen), dazwischen das Bild auf einem Himmel in der Farbe der Karte. Keine
Schrift auf den Karten – Name und Prophezeiung stehen unter der Karte im Fenster.

Aufruf:  python3 tools/tarot_textures.py [vorschau.png]       Vorschau aller Bilder
         python3 tools/tarot_textures.py --install           schreibt die Texturen in die Mod (wie generate_textures.py)
"""
from __future__ import annotations

import math
import sys
from pathlib import Path
from typing import Callable, Iterable

from PIL import Image

Color = tuple[int, int, int, int]
Mask = set[tuple[int, int]]

W, H = 64, 104
CARDS = ("magician", "lovers", "chariot", "strength", "hermit", "star", "sun", "hanged_man", "death", "devil", "tower", "moon")
NUMBERS = {"magician": 1, "lovers": 6, "chariot": 7, "strength": 8, "hermit": 9, "star": 17, "sun": 19, "hanged_man": 12, "death": 13,
           "devil": 15, "tower": 16, "moon": 18}
BLESSINGS = {"magician", "lovers", "chariot", "strength", "hermit", "star", "sun"}


# =============================================================================================
# Farben
# =============================================================================================

def hexc(value: str, alpha: int = 255) -> Color:
    value = value.lstrip("#")
    return int(value[0:2], 16), int(value[2:4], 16), int(value[4:6], 16), alpha


def mix(a: Color, b: Color, t: float) -> Color:
    t = max(0.0, min(1.0, t))
    return (round(a[0] + (b[0] - a[0]) * t), round(a[1] + (b[1] - a[1]) * t), round(a[2] + (b[2] - a[2]) * t),
            round(a[3] + (b[3] - a[3]) * t))


def ramp(*hexes: str) -> list[Color]:
    return [hexc(h) for h in hexes]


def pick(r: list[Color], v: float) -> Color:
    i = int(max(0.0, min(0.9999, v)) * len(r))
    return r[i]


GOLD = ramp("#4a2c0c", "#7a4e18", "#b07a28", "#d8a640", "#f2d070", "#fff2c0")
SILVER = ramp("#2a2a36", "#4a4a5a", "#7a7a8c", "#aeb0c0", "#dcdde8", "#ffffff")
INK = hexc("#140a1e")
CLEAR: Color = (0, 0, 0, 0)

BAYER = ((0, 8, 2, 10), (12, 4, 14, 6), (3, 11, 1, 9), (15, 7, 13, 5))


def dither(x: int, y: int) -> float:
    return (BAYER[y % 4][x % 4] + 0.5) / 16.0


def hash01(*args: int) -> float:
    h = 2166136261
    for a in args:
        h = ((h ^ (a & 0xFFFFFFFF)) * 16777619) & 0xFFFFFFFF
    h ^= h >> 13
    h = (h * 1274126177) & 0xFFFFFFFF
    return (h & 0xFFFFFF) / float(0x1000000)


# =============================================================================================
# Leinwand und Formen
# =============================================================================================

class Canvas:
    def __init__(self, w: int, h: int, fill: Color = CLEAR):
        self.w, self.h = w, h
        self.img = Image.new("RGBA", (w, h), fill)
        self.px = self.img.load()

    def inside(self, x: int, y: int) -> bool:
        return 0 <= x < self.w and 0 <= y < self.h

    def put(self, x: int, y: int, c: Color) -> None:
        if self.inside(x, y):
            self.px[x, y] = c

    def get(self, x: int, y: int) -> Color:
        return self.px[x, y] if self.inside(x, y) else CLEAR

    def blend(self, x: int, y: int, c: Color) -> None:
        """Farbe c (mit ihrer Deckkraft) über das, was schon da ist."""
        if not self.inside(x, y):
            return
        a = c[3] / 255.0
        if a >= 0.999:
            self.px[x, y] = c
            return
        b = self.px[x, y]
        ba = b[3] / 255.0
        oa = a + ba * (1 - a)
        if oa <= 0:
            return
        rgb = [round((c[i] * a + b[i] * ba * (1 - a)) / oa) for i in range(3)]
        self.px[x, y] = (rgb[0], rgb[1], rgb[2], round(oa * 255))

    def fill(self, mask: Iterable[tuple[int, int]], c: Color | Callable[[int, int], Color | None]) -> None:
        for (x, y) in mask:
            col = c(x, y) if callable(c) else c
            if col is not None:
                self.blend(x, y, col)


def ellipse(cx: float, cy: float, rx: float, ry: float) -> Mask:
    out = set()
    for y in range(int(cy - ry) - 1, int(cy + ry) + 2):
        for x in range(int(cx - rx) - 1, int(cx + rx) + 2):
            if ((x + 0.5 - cx) / rx) ** 2 + ((y + 0.5 - cy) / ry) ** 2 <= 1.0:
                out.add((x, y))
    return out


def ring(cx: float, cy: float, r0: float, r1: float) -> Mask:
    out = set()
    for y in range(int(cy - r1) - 1, int(cy + r1) + 2):
        for x in range(int(cx - r1) - 1, int(cx + r1) + 2):
            d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
            if r0 <= d <= r1:
                out.add((x, y))
    return out


def polygon(points: list[tuple[float, float]]) -> Mask:
    xs = [p[0] for p in points]
    ys = [p[1] for p in points]
    out = set()
    n = len(points)
    for y in range(int(min(ys)) - 1, int(max(ys)) + 2):
        for x in range(int(min(xs)) - 1, int(max(xs)) + 2):
            px, py = x + 0.5, y + 0.5
            inside = False
            j = n - 1
            for i in range(n):
                xi, yi = points[i]
                xj, yj = points[j]
                if (yi > py) != (yj > py) and px < (xj - xi) * (py - yi) / (yj - yi) + xi:
                    inside = not inside
                j = i
            if inside:
                out.add((x, y))
    return out


def rect(x0: int, y0: int, x1: int, y1: int) -> Mask:
    return {(x, y) for y in range(y0, y1 + 1) for x in range(x0, x1 + 1)}


def capsule(x0: float, y0: float, x1: float, y1: float, r: float) -> Mask:
    """Eine dicke Linie mit runden Enden (Radius r)."""
    out = set()
    dx, dy = x1 - x0, y1 - y0
    ll = dx * dx + dy * dy or 1e-9
    for y in range(int(min(y0, y1) - r) - 1, int(max(y0, y1) + r) + 2):
        for x in range(int(min(x0, x1) - r) - 1, int(max(x0, x1) + r) + 2):
            px, py = x + 0.5, y + 0.5
            t = max(0.0, min(1.0, ((px - x0) * dx + (py - y0) * dy) / ll))
            if math.hypot(px - (x0 + t * dx), py - (y0 + t * dy)) <= r:
                out.add((x, y))
    return out


def line(x0: int, y0: int, x1: int, y1: int) -> list[tuple[int, int]]:
    pts = []
    dx, dy = abs(x1 - x0), -abs(y1 - y0)
    sx, sy = (1 if x0 < x1 else -1), (1 if y0 < y1 else -1)
    err = dx + dy
    while True:
        pts.append((x0, y0))
        if x0 == x1 and y0 == y1:
            break
        e2 = 2 * err
        if e2 >= dy:
            err += dy
            x0 += sx
        if e2 <= dx:
            err += dx
            y0 += sy
    return pts


def star(cx: float, cy: float, r_out: float, r_in: float, points: int, rot: float = -90.0) -> Mask:
    pts = []
    for i in range(points * 2):
        r = r_out if i % 2 == 0 else r_in
        a = math.radians(rot + i * 180.0 / points)
        pts.append((cx + math.cos(a) * r, cy + math.sin(a) * r))
    return polygon(pts)


def heart(cx: float, cy: float, s: float) -> Mask:
    """Ein Herz (s = halbe Breite)."""
    out = set()
    for y in range(int(cy - s * 1.1) - 1, int(cy + s * 1.2) + 2):
        for x in range(int(cx - s * 1.2) - 1, int(cx + s * 1.2) + 2):
            u = (x + 0.5 - cx) / s
            v = -(y + 0.5 - cy) / s + 0.25
            if (u * u + v * v - 1) ** 3 - u * u * v ** 3 <= 0:
                out.add((x, y))
    return out


def dilate(mask: Mask, diagonal: bool = False) -> Mask:
    out = set(mask)
    steps = ((1, 0), (-1, 0), (0, 1), (0, -1)) + (((1, 1), (-1, -1), (1, -1), (-1, 1)) if diagonal else ())
    for (x, y) in mask:
        for dx, dy in steps:
            out.add((x + dx, y + dy))
    return out


def border(mask: Mask, diagonal: bool = False) -> Mask:
    """Die Pixel um die Form herum (für einen Umriss)."""
    return dilate(mask, diagonal) - mask


def edge(mask: Mask) -> Mask:
    """Die Randpixel der Form selbst."""
    return {(x, y) for (x, y) in mask if any((x + dx, y + dy) not in mask for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))}


def light(mask: Mask, lx: float = -0.6, ly: float = -0.75, lz: float = 0.8, radius: float | None = None,
          roundness: float = 1.0) -> dict[tuple[int, int], float]:
    """Helligkeit (-1..1) jedes Pixels einer gewölbten Form im Licht von links oben (Wölbung nach dem Abstand zum Rand)."""
    INF = 10 ** 9
    d = {p: INF for p in mask}
    frontier = []
    for (x, y) in mask:
        if any((x + dx, y + dy) not in mask for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
            d[(x, y)] = 3
            frontier.append((x, y))
    changed = True
    while changed:
        changed = False
        for (x, y) in mask:
            best = d[(x, y)]
            for dx, dy, c in ((1, 0, 3), (-1, 0, 3), (0, 1, 3), (0, -1, 3), (1, 1, 4), (-1, -1, 4), (1, -1, 4), (-1, 1, 4)):
                q = d.get((x + dx, y + dy))
                if q is not None and q + c < best:
                    best = q + c
            if best < d[(x, y)]:
                d[(x, y)] = best
                changed = True
    dist = {p: v / 3.0 for p, v in d.items()}
    R = radius if radius is not None else max(dist.values(), default=1.0)
    R = max(1.0, R)
    hgt = {p: math.sqrt(max(0.0, 1 - (1 - min(v, R) / R) ** 2)) * R * roundness for p, v in dist.items()}
    ln = math.sqrt(lx * lx + ly * ly + lz * lz)
    out = {}
    for (x, y) in mask:
        def h(px: int, py: int) -> float:
            return hgt.get((px, py), -0.35 * R * roundness)
        gx = (h(x + 1, y) - h(x - 1, y)) / 2
        gy = (h(x, y + 1) - h(x, y - 1)) / 2
        nx, ny, nz = -gx, -gy, 1.0
        nn = math.sqrt(nx * nx + ny * ny + nz * nz)
        out[(x, y)] = (nx * lx + ny * ly + nz * lz) / (nn * ln)
    return out


def shade(cv: Canvas, mask: Mask, r: list[Color], radius: float | None = None, roundness: float = 1.0, bias: float = 0.0,
          outline: Color | None = INK, diagonal: bool = False) -> None:
    """Eine gewölbte Form: Umriss (falls gewünscht), dann die Farbe aus der Rampe nach dem Licht, leicht gerastert."""
    if not mask:
        return
    if outline is not None:
        cv.fill(border(mask, diagonal), outline)
    f = light(mask, radius=radius, roundness=roundness)
    for (x, y), v in f.items():
        t = (v + 1.0) / 2.0 + bias
        t += (dither(x, y) - 0.5) * 0.12
        cv.blend(x, y, pick(r, t))


def flat(cv: Canvas, mask: Mask, c: Color, outline: Color | None = INK, diagonal: bool = False) -> None:
    if outline is not None:
        cv.fill(border(mask, diagonal), outline)
    cv.fill(mask, c)


def glow(cv: Canvas, cx: float, cy: float, r: float, c: Color, strength: float = 1.0) -> None:
    """Ein weicher Schein (Kreis, nach außen durchsichtig)."""
    for y in range(int(cy - r) - 1, int(cy + r) + 2):
        for x in range(int(cx - r) - 1, int(cx + r) + 2):
            d = math.hypot(x + 0.5 - cx, y + 0.5 - cy) / r
            if d < 1.0:
                a = (1.0 - d) ** 2 * strength
                cv.blend(x, y, (c[0], c[1], c[2], round(255 * min(1.0, a))))


def sparkle(cv: Canvas, x: int, y: int, size: int, c: Color, core: Color | None = None) -> None:
    """Ein Funkeln: ein Kreuz aus Strahlen, die nach außen verblassen, die Mitte hell."""
    for i in range(1, size + 1):
        a = round(255 * (1.0 - (i - 1) / (size + 0.5)))
        col = (c[0], c[1], c[2], a)
        for dx, dy in ((i, 0), (-i, 0), (0, i), (0, -i)):
            cv.blend(x + dx, y + dy, col)
    cv.put(x, y, core or hexc("#ffffff"))


def sky(cv: Canvas, area: Mask, top: Color, bottom: Color, y0: int, y1: int) -> None:
    for (x, y) in area:
        t = (y - y0) / max(1, y1 - y0)
        t += (dither(x, y) - 0.5) * 0.09
        cv.put(x, y, mix(top, bottom, t))


def starfield(cv: Canvas, area: Mask, seed: int, density: float = 0.025, c: Color = hexc("#e8e0ff")) -> None:
    for (x, y) in area:
        h = hash01(x, y, seed)
        if h < density:
            a = 90 + round(160 * hash01(y, x, seed + 1))
            cv.blend(x, y, (c[0], c[1], c[2], a))


# =============================================================================================
# Römische Zahlen (5 Pixel hoch)
# =============================================================================================

GLYPHS = {
    "I": ["###", ".#.", ".#.", ".#.", "###"],
    "V": ["#...#", "#...#", ".#.#.", ".#.#.", "..#.."],
    "X": ["#...#", ".#.#.", "..#..", ".#.#.", "#...#"],
}
ROMAN = {1: "I", 6: "VI", 7: "VII", 8: "VIII", 9: "IX", 12: "XII", 13: "XIII", 15: "XV", 16: "XVI", 17: "XVII", 18: "XVIII", 19: "XIX"}


def numeral_width(text: str) -> int:
    return sum(len(GLYPHS[ch][0]) for ch in text) + len(text) - 1


def draw_numeral(cv: Canvas, text: str, x0: int, y0: int) -> None:
    x = x0
    for ch in text:
        g = GLYPHS[ch]
        for gy, row in enumerate(g):
            for gx, cell in enumerate(row):
                if cell == "#":
                    cv.put(x + gx, y0 + gy, GOLD[5] if gy == 0 else GOLD[4] if gy < 3 else GOLD[3])
                    cv.put(x + gx + 1, y0 + gy + 1, cv.get(x + gx + 1, y0 + gy + 1) if (gx + 1 < len(row) and row[gx + 1] == "#")
                           else mix(cv.get(x + gx + 1, y0 + gy + 1), INK, 0.6))
        x += len(g[0]) + 1


# =============================================================================================
# Der Rahmen
# =============================================================================================

def card_shape() -> Mask:
    out = set()
    for y in range(H):
        for x in range(W):
            cx = 3.0 if x < 3 else W - 3.0 if x >= W - 3 else None
            cy = 3.0 if y < 3 else H - 3.0 if y >= H - 3 else None
            if cx is not None and cy is not None and math.hypot(x + 0.5 - cx, y + 0.5 - cy) > 3.1:
                continue
            out.add((x, y))
    return out


SHAPE = card_shape()
SCENE = rect(4, 14, W - 5, 91)


def frame(cv: Canvas, blessing: bool, number: int | None) -> None:
    """Goldrahmen, Plaketten oben und unten (über das Bild gezeichnet)."""
    outer = edge(SHAPE)
    ring1 = edge(SHAPE - outer)
    ring2 = edge(SHAPE - outer - ring1)
    ring3 = edge(SHAPE - outer - ring1 - ring2)
    cv.fill(outer, INK)
    for (x, y) in ring1 | ring2:
        # Licht von links oben: oben und links hell, unten und rechts dunkel; ein feines Muster aus Punkten
        top_left = (x < W / 2 and (x < 3 or y > 3)) and (y < 3 or x < 3)
        k = 3
        if y <= 2 or x <= 2:
            k = 4 if (x, y) in ring1 else 3
        if y >= H - 3 or x >= W - 3:
            k = 2 if (x, y) in ring1 else 3
        if (x + y) % 6 == 0 and (x, y) in ring2:
            k = 5 if not top_left else 5
        cv.put(x, y, GOLD[k])
    cv.fill(ring3, hexc("#2a160a"))
    # Plakette oben (die Zahl) und unten (der Stein)
    for y0, y1 in ((4, 12), (93, 99)):
        for x in range(4, W - 4):
            for y in range(y0, y1 + 1):
                t = (y - y0) / max(1, y1 - y0)
                cv.put(x, y, mix(hexc("#2a1838"), hexc("#160c20"), t))
        for x in range(4, W - 4):
            cv.put(x, y1 + 1 if y0 == 4 else y0 - 1, GOLD[3] if x % 2 == 0 else GOLD[2])
    if number is not None:
        text = ROMAN[number]
        nw = numeral_width(text)
        draw_numeral(cv, text, (W - nw) // 2, 6)
        # kleine Ranken links und rechts der Zahl
        for side in (-1, 1):
            xs = W // 2 + side * (nw // 2 + 4)
            for i in range(5):
                cv.put(xs + side * i, 8 + (1 if i % 2 else 0), GOLD[2 if i > 2 else 3])
    # der Stein unten: golden (Segen) oder rubinrot (Fluch), daneben zwei Goldstriche
    gem = ramp("#3a2a08", "#8a6a18", "#d8b040", "#ffe890", "#ffffff") if blessing else ramp("#2a0408", "#6a0a14", "#b0182a", "#ff5a6a", "#ffd0d4")
    cx, cy = W // 2, 96
    diamond = {(cx + dx, cy + dy) for dx in range(-3, 4) for dy in range(-3, 4) if abs(dx) + abs(dy) <= 3}
    cv.fill(border(diamond), INK)
    for (x, y) in diamond:
        u = (x - cx) + (y - cy)
        cv.put(x, y, gem[4] if u <= -3 else gem[3] if u <= -1 else gem[2] if u <= 1 else gem[1])
    for side in (-1, 1):
        for i in range(6, 16):
            cv.put(cx + side * i, cy, GOLD[3] if i % 3 else GOLD[4])
        cv.put(cx + side * 17, cy, GOLD[2])


def base(top: str, bottom: str, seed: int, stars: float = 0.0) -> Canvas:
    cv = Canvas(W, H)
    sky(cv, SHAPE, hexc(top), hexc(bottom), 14, 91)
    if stars > 0:
        starfield(cv, SCENE, seed, stars)
    return cv


def finish(cv: Canvas, name: str) -> Image.Image:
    frame(cv, name in BLESSINGS, NUMBERS[name])
    out = Canvas(W, H)
    for (x, y) in SHAPE:
        out.put(x, y, cv.get(x, y))
    return out.img


def clip(mask: Mask) -> Mask:
    return mask & SCENE


# =============================================================================================
# Die zwölf Bilder
# =============================================================================================

def magician() -> Image.Image:
    """I – Der Magier: der Zauberstab mit leuchtendem Stern, darüber die liegende Acht, unten der Tisch mit Kelch und Münze."""
    cv = base("#1a0838", "#6a2a9a", 11, 0.02)
    glow(cv, 43, 33, 18, hexc("#e8c8ff"), 0.7)
    # die liegende Acht
    lem = set()
    for i in range(240):
        t = i / 240 * 2 * math.pi
        x = 32 + 11 * math.cos(t) / (1 + math.sin(t) ** 2)
        y = 23 + 11 * math.sin(t) * math.cos(t) / (1 + math.sin(t) ** 2)
        lem |= capsule(x, y, x, y, 1.1)
    shade(cv, clip(lem), GOLD, radius=1.5, outline=INK)
    # der Tisch mit Tuch
    table = clip(rect(6, 76, 57, 91))
    shade(cv, table, ramp("#2a0a2a", "#5a1440", "#8a2050", "#b03060", "#d05070"), radius=3, roundness=0.6)
    for x in range(6, 58):
        cv.put(x, 76, hexc("#e0a040") if x % 3 else hexc("#ffd070"))
    # der Kelch
    cup = ellipse(17, 66, 5, 4) | rect(16, 68, 18, 74) | ellipse(17, 75, 4, 1.4)
    shade(cv, cup - rect(0, 0, 64, 62), GOLD, radius=2.5)
    # die Münze
    coin = ellipse(47, 71, 5.2, 5.2)
    shade(cv, coin, GOLD, radius=3)
    cv.fill(ring(47, 71, 2.6, 3.3), GOLD[2])
    # der Stab: dunkles Holz, Goldkappen
    wand = capsule(18, 62, 41, 36, 1.8)
    shade(cv, wand, ramp("#1a0a06", "#3a1a0a", "#5a2e12", "#7a4420", "#9a6030"), radius=1.5)
    shade(cv, capsule(18, 62, 21, 58.6, 2.1), GOLD, radius=1.5)
    shade(cv, capsule(38.8, 38.6, 41, 36, 2.1), GOLD, radius=1.5)
    # der Stern an der Spitze
    s = star(44, 33, 7.5, 2.6, 4, rot=-90)
    shade(cv, s, ramp("#a080d0", "#d0b8ff", "#f0e8ff", "#ffffff"), radius=2, outline=hexc("#3a1a60"))
    for (x, y, n) in ((52, 22, 2), (30, 44, 2), (54, 46, 1), (12, 30, 2), (24, 18, 1), (50, 60, 1)):
        sparkle(cv, x, y, n + 1, hexc("#e8d0ff"))
    return finish(cv, "magician")


def lovers() -> Image.Image:
    """VI – Die Liebenden: zwei Herzen, ein goldener Pfeil hindurch, kleine Herzen schweben auf."""
    cv = base("#2a0a24", "#b05878", 23, 0.0)
    glow(cv, 32, 50, 26, hexc("#ffb0c8"), 0.55)
    left = heart(25, 50, 10.5)
    right = heart(39, 54, 10.5)
    shade(cv, right, ramp("#5a0a2a", "#9a1a44", "#d0406a", "#f07898", "#ffc0d0"), radius=5)
    cv.fill(border(left) & right, INK)
    shade(cv, left, ramp("#4a0208", "#8a0a18", "#c82030", "#f05050", "#ff9a90"), radius=5)
    # der Pfeil
    arrow = capsule(8, 70, 54, 34, 0.9)
    cv.fill(border(arrow), INK)
    cv.fill(arrow, GOLD[4])
    head = polygon([(57, 31.5), (49.5, 33.5), (54.5, 38.5)])
    shade(cv, head, GOLD, radius=1.5)
    for i, (fx, fy) in enumerate(((9, 69), (12, 67))):
        feather = polygon([(fx - 3, fy - 3), (fx + 2, fy - 1), (fx + 1, fy + 1), (fx - 4, fy + 2)])
        flat(cv, feather, hexc("#fff4f0") if i == 0 else hexc("#ffd0dc"))
    for (x, y, s) in ((14, 26, 3.0), (50, 22, 2.4), (48, 78, 2.6), (14, 82, 2.0), (31, 22, 1.8)):
        shade(cv, heart(x, y, s), ramp("#8a1a3a", "#e05a80", "#ffa0b8", "#ffe0e8"), radius=1.5, outline=None)
    for (x, y) in ((22, 34), (44, 30), (54, 64), (10, 54)):
        sparkle(cv, x, y, 2, hexc("#ffe0ec"))
    return finish(cv, "lovers")


def chariot() -> Image.Image:
    """VII – Der Wagen: ein goldenes Speichenrad mit Flügeln, Wolken, Fahrtwind."""
    cv = base("#12306a", "#78b8f0", 37, 0.0)
    # Wolken
    for (cx, cy, r) in ((14, 30, 6), (20, 27, 7), (27, 31, 5), (46, 74, 6), (53, 71, 7), (58, 76, 5), (10, 82, 5), (16, 85, 4)):
        cv.fill(clip(ellipse(cx, cy, r, r * 0.7)), lambda x, y: mix(hexc("#ffffff", 235), hexc("#c8dcf8", 235), (y % 7) / 9))
    # Fahrtwind
    for y in (36, 44, 60, 68):
        for x in range(6, 16 + (y % 3) * 2):
            cv.blend(x, y, (255, 255, 255, 150 - (16 - x) * 6 if x < 16 else 110))
    cx, cy = 34, 52
    # Flügel links und rechts
    for side in (-1, 1):
        for k in range(4):
            fx = cx + side * (14 + k * 3)
            feather = capsule(cx + side * 10, cy - 2 + k * 2, fx + side * 4, cy - 14 + k * 5, 2.2 - k * 0.25)
            shade(cv, clip(feather), ramp("#8aa0c0", "#c8d4e8", "#eef2fa", "#ffffff"), radius=2)
    rim = ring(cx, cy, 10.2, 13.2)
    hub = ellipse(cx, cy, 3.4, 3.4)
    spokes = set()
    for i in range(8):
        a = i * math.pi / 4
        spokes |= capsule(cx + math.cos(a) * 3, cy + math.sin(a) * 3, cx + math.cos(a) * 10.5, cy + math.sin(a) * 10.5, 0.8)
    cv.fill(border(rim | hub | spokes), INK)
    shade(cv, spokes - hub, ramp("#3a1a06", "#6a3a10", "#9a6020", "#c08a3a"), radius=1, outline=None)
    shade(cv, rim, GOLD, radius=2, outline=None)
    shade(cv, hub, GOLD, radius=2, outline=None)
    for i in range(12):
        a = i * math.pi / 6 + 0.26
        cv.put(round(cx + math.cos(a) * 11.7 - 0.5), round(cy + math.sin(a) * 11.7 - 0.5), GOLD[5])
    return finish(cv, "chariot")


def strength() -> Image.Image:
    """VIII – Die Kraft: der Kopf eines Löwen mit großer Mähne, darüber die liegende Acht."""
    cv = base("#3a1c06", "#d89a3a", 41, 0.0)
    glow(cv, 32, 52, 28, hexc("#ffd890"), 0.5)
    cx, cy = 32, 54
    mane = set()
    for i in range(18):
        a = i * 2 * math.pi / 18
        mane |= ellipse(cx + math.cos(a) * 14, cy + math.sin(a) * 14 + 2, 6.2, 6.2)
    mane |= ellipse(cx, cy + 1, 16, 17)
    shade(cv, clip(mane), ramp("#3a1404", "#6a2a08", "#9a4a12", "#c87020", "#e8a040"), radius=6)
    face = ellipse(cx, cy + 2, 10, 12)
    shade(cv, face, ramp("#7a4a14", "#b07a2a", "#d8a448", "#f0c870", "#fff0b0"), radius=6, outline=hexc("#3a1404"))
    for side in (-1, 1):
        ear = ellipse(cx + side * 9, cy - 9, 3, 3)
        shade(cv, ear, ramp("#7a4a14", "#b07a2a", "#d8a448", "#f0c870"), radius=2, outline=hexc("#3a1404"))
        # Augen: golden, mit dunklem Strich darüber
        ex = cx + side * 4 - (1 if side < 0 else 0)
        cv.put(ex, cy - 1, hexc("#1a0a04"))
        cv.put(ex + 1, cy - 1, hexc("#1a0a04"))
        cv.put(ex, cy, hexc("#f0e040"))
        cv.put(ex + 1, cy, hexc("#3a2a04"))
        cv.put(ex - side, cy - 2, hexc("#5a2a0a"))
    # Nase und Maul
    nose = polygon([(cx - 3.5, cy + 5), (cx + 3.5, cy + 5), (cx, cy + 8.5)])
    flat(cv, nose, hexc("#4a1a10"), outline=None)
    cv.put(cx - 1, cy + 5, hexc("#8a4a3a"))
    for (x, y) in line(cx, cy + 9, cx, cy + 10) + line(cx - 4, cy + 12, cx - 1, cy + 10) + line(cx + 3, cy + 12, cx, cy + 10):
        cv.put(x, y, hexc("#4a1a10"))
    muzzle = ellipse(cx, cy + 10.5, 6, 3.6)
    cv.fill(muzzle - nose, lambda x, y: hexc("#ffe8b8") if (x + y) % 5 else hexc("#e0c080"))
    for (x, y) in line(cx, cy + 8, cx, cy + 11) + line(cx - 3, cy + 12, cx, cy + 11) + line(cx + 3, cy + 12, cx, cy + 11):
        cv.put(x, y, hexc("#5a2a14"))
    # die liegende Acht darüber
    lem = set()
    for i in range(200):
        t = i / 200 * 2 * math.pi
        x = 32 + 8 * math.cos(t) / (1 + math.sin(t) ** 2)
        y = 22 + 8 * math.sin(t) * math.cos(t) / (1 + math.sin(t) ** 2)
        lem |= capsule(x, y, x, y, 0.9)
    shade(cv, lem, GOLD, radius=1.2)
    return finish(cv, "strength")


def hermit() -> Image.Image:
    """IX – Der Eremit: ein Stab mit Krümme, daran die Laterne mit einem Stern, unten verschneite Gipfel."""
    cv = base("#04081c", "#1e2e64", 53, 0.035)
    # Gipfel
    peaks = clip(polygon([(4, 92), (4, 80), (14, 66), (22, 74), (34, 58), (48, 76), (54, 70), (60, 78), (60, 92)]))
    for (x, y) in peaks:
        snow = y < 66 + abs(x - 34) * 0.55 or (y < 70 + abs(x - 14) * 0.6 and x < 24) or (y < 74 + abs(x - 54) * 0.6 and x > 46)
        cv.put(x, y, hexc("#e8f0ff") if snow and (x + y) % 7 else hexc("#c0d0ee") if snow else
               mix(hexc("#2a3060"), hexc("#151a3a"), (x % 5) / 6 + (y - 58) / 60))
    cv.fill(border(peaks) & SCENE, hexc("#0a0e24"))
    # der Schein der Laterne
    lx, ly = 38, 46
    glow(cv, lx, ly + 2, 26, hexc("#ffd070"), 0.75)
    for i in range(12):
        a = i * math.pi / 6
        for r in range(9, 17):
            if r % 2 == 0:
                cv.blend(round(lx + math.cos(a) * r), round(ly + 2 + math.sin(a) * r), (255, 230, 150, 120 - r * 5))
    # der Stab mit Krümme
    staff = capsule(22, 90, 22, 28, 1.3) | capsule(22, 28, 25, 23, 1.3) | capsule(25, 23, 30, 22, 1.3) | capsule(30, 22, 33, 25, 1.3)
    shade(cv, staff, ramp("#1a0e06", "#3a2210", "#5a381a", "#7a5226", "#9a6e3a"), radius=1.4)
    # die Laterne an einer Kette
    for y in range(26, 36):
        cv.put(33 + (y % 2), y, SILVER[3] if y % 2 else SILVER[2])
    body = rect(lx - 5, ly - 6, lx + 5, ly + 8)
    cv.fill(border(body, True), INK)
    cv.fill(body, hexc("#fff0b0"))
    glow(cv, lx + 0.5, ly + 1.5, 5, hexc("#ffffff"), 1.0)
    frame_px = {(x, y) for (x, y) in body if x in (lx - 5, lx, lx + 5) or y in (ly - 6, ly + 8)}
    shade(cv, frame_px, GOLD, radius=1, outline=None)
    roof = polygon([(lx - 6.5, ly - 6), (lx + 6.5, ly - 6), (lx + 0.5, ly - 11)])
    shade(cv, roof, GOLD, radius=2)
    s = star(lx + 0.5, ly + 1.5, 3.6, 1.4, 4)
    cv.fill(s, hexc("#ffffff"))
    return finish(cv, "hermit")


def star_card() -> Image.Image:
    """XVII – Der Stern: ein großer, funkelnder Stern über einem stillen Teich, sieben kleine Sterne ringsum."""
    cv = base("#030616", "#16306a", 67, 0.04)
    cx, cy = 32, 40
    glow(cv, cx, cy, 24, hexc("#bfe8ff"), 0.8)
    big = star(cx, cy, 15, 3.2, 4) | star(cx, cy, 9, 2.6, 4, rot=-45)
    shade(cv, big, ramp("#5a8ac0", "#9ac8f0", "#d8f0ff", "#ffffff", "#ffffff"), radius=3, outline=hexc("#0a1a3a"))
    for i, (x, y, s) in enumerate(((12, 22, 4), (52, 20, 4), (10, 50, 3), (54, 50, 3), (18, 66, 3), (46, 64, 3), (32, 18, 2))):
        sm = star(x, y, s + 1.4, 1.0, 4)
        flat(cv, sm, hexc("#fff8d8") if i % 2 else hexc("#e0f4ff"), outline=None)
        cv.put(x, y, hexc("#ffffff"))
    # der Teich mit Spiegelung
    pond = clip(ellipse(32, 86, 30, 10))
    for (x, y) in pond:
        t = (y - 76) / 16
        cv.put(x, y, mix(hexc("#1a3a7a"), hexc("#0a1838"), t))
    for (x, y) in pond:
        if (y % 3 == 0 and (x + y // 3 * 4) % 9 < 4) or (abs(x - 32) < 2 and y % 2 == 0):
            cv.blend(x, y, (200, 230, 255, 150))
    cv.fill(border(pond) & SCENE, hexc("#06102a"))
    # Ufergras
    for x in range(4, 60, 3):
        h = 2 + int(hash01(x, 7) * 4)
        for y in range(79 - h, 80):
            if (x, y) in SCENE and (x < 14 or x > 50):
                cv.put(x, y, hexc("#1a4a3a") if y > 76 else hexc("#2a6a4a"))
    return finish(cv, "star")


def sun() -> Image.Image:
    """XIX – Die Sonne: eine lachende Sonne mit geraden und gewellten Strahlen, unten zwei Sonnenblumen."""
    cv = base("#d04a10", "#ffe080", 79, 0.0)
    cx, cy = 32, 42
    glow(cv, cx, cy, 30, hexc("#fff4c0"), 0.8)
    rays = set()
    for i in range(16):
        a = i * math.pi / 8
        if i % 2 == 0:
            rays |= polygon([(cx + math.cos(a - 0.14) * 12, cy + math.sin(a - 0.14) * 12), (cx + math.cos(a) * 24, cy + math.sin(a) * 24),
                             (cx + math.cos(a + 0.14) * 12, cy + math.sin(a + 0.14) * 12)])
        else:
            for k in range(0, 9):
                r = 13 + k
                w = math.sin(k * 1.2) * 0.16
                rays |= capsule(cx + math.cos(a + w) * r, cy + math.sin(a + w) * r, cx + math.cos(a + w) * r, cy + math.sin(a + w) * r, 0.9)
    shade(cv, clip(rays), ramp("#c86a10", "#f0a020", "#ffd040", "#fff090", "#ffffff"), radius=1.5, outline=hexc("#8a3a08"))
    disc = ellipse(cx, cy, 12, 12)
    shade(cv, disc, ramp("#d87a10", "#f8a828", "#ffd040", "#fff080", "#fffbe0"), radius=7, outline=hexc("#8a3a08"))
    # das Gesicht: geschlossene, lachende Augen, rote Wangen, ein Lächeln
    for side in (-1, 1):
        ex = cx + side * 4 - (1 if side < 0 else 0)
        for (x, y) in ((ex - 1, cy - 1), (ex, cy - 2), (ex + 1, cy - 2), (ex + 2, cy - 1)):
            cv.put(x - (1 if side < 0 else 0) + (0 if side < 0 else -1), y, hexc("#9a4a08"))
        for (x, y) in ((ex - 1, cy + 3), (ex, cy + 3), (ex - 1, cy + 4), (ex, cy + 4)):
            cv.blend(x + (0 if side < 0 else 1) - (1 if side < 0 else 0), y, (240, 110, 60, 140))
    for (x, y) in ((cx - 4, cy + 4), (cx - 3, cy + 5), (cx - 2, cy + 6), (cx - 1, cy + 6), (cx, cy + 6), (cx + 1, cy + 5), (cx + 2, cy + 4)):
        cv.put(x, y, hexc("#9a4a08"))
    # Sonnenblumen
    for (fx, fy, s) in ((14, 76, 6), (50, 79, 5)):
        stem = capsule(fx, fy + s, fx + (1 if fx < 32 else -1), 92, 1.0)
        shade(cv, clip(stem), ramp("#1a4a0a", "#2a7a14", "#4aa02a"), radius=1)
        leaf = ellipse(fx + (3 if fx < 32 else -3), fy + s + 6, 3.6, 1.8)
        shade(cv, clip(leaf), ramp("#1a4a0a", "#2a7a14", "#4aa02a", "#7ac040"), radius=1.5)
        petals = set()
        for i in range(12):
            a = i * math.pi / 6
            petals |= ellipse(fx + math.cos(a) * s * 0.85, fy + math.sin(a) * s * 0.85, s * 0.42, s * 0.42)
        shade(cv, petals, ramp("#b06a08", "#e0a010", "#ffd030", "#fff080"), radius=2)
        shade(cv, ellipse(fx, fy, s * 0.55, s * 0.55), ramp("#2a1404", "#4a2808", "#6a3c10", "#8a5420"), radius=2)
    return finish(cv, "sun")


def hanged_man() -> Image.Image:
    """XII – Der Gehängte: ein Mann hängt kopfüber an einem Fuß an einem lebenden Balken, ruhig, ein Schein um den Kopf."""
    cv = base("#061418", "#3a6e72", 97, 0.0)
    # der Balken aus Holz, an den Enden grünt es
    beam = rect(8, 20, 55, 24)
    shade(cv, beam, ramp("#1a0e04", "#3a220c", "#5a3a18", "#7a5226", "#94683a"), radius=2)
    for side in (8, 55):
        post = rect(side - 2, 20, side + 2, 91)
        shade(cv, clip(post), ramp("#1a0e04", "#3a220c", "#5a3a18", "#7a5226", "#94683a"), radius=2)
        for (lx, ly) in ((side, 18), (side + (3 if side < 30 else -3), 16)):
            shade(cv, ellipse(lx, ly, 2.6, 1.8), ramp("#0e3a10", "#1a6a20", "#3aa03a", "#7ad060"), radius=1.4)
    # das Seil
    for y in range(25, 34):
        cv.put(32, y, hexc("#d0b080") if y % 2 else hexc("#a08050"))
        cv.put(33, y, hexc("#8a6a40"))
    cx = 33
    # der Schein um den Kopf (unten)
    glow(cv, cx, 75, 13, hexc("#fff0a0"), 0.95)
    pants = ramp("#3a0606", "#6a1010", "#a01e1e", "#d03a30", "#f06a50")
    # Beine: das eine gestreckt am Seil, das andere angewinkelt – das Schienbein quer hinter dem Knie (eine Vier)
    shin = capsule(cx - 8, 43, cx + 4, 43, 1.7)
    thigh = capsule(cx - 2, 52, cx - 8, 43.5, 2.0)
    shade(cv, shin, pants, radius=1.6)
    shade(cv, thigh, pants, radius=1.8)
    leg = capsule(cx + 0.5, 35, cx + 0.5, 52, 2.1)
    shade(cv, leg, pants, radius=2)
    shoe = ellipse(cx + 0.5, 34, 2.4, 1.6)
    flat(cv, shoe, hexc("#3a2210"), outline=None)
    foot = ellipse(cx + 5, 43, 1.8, 1.5)
    flat(cv, foot, hexc("#3a2210"), outline=None)
    # der Rumpf im blauen Wams (die Schultern unten), die Arme hinter dem Rücken verschränkt
    body = polygon([(cx - 5, 51), (cx + 6, 51), (cx + 7.5, 66), (cx - 6.5, 66)])
    shade(cv, body, ramp("#081038", "#14247a", "#2440b0", "#4468d8", "#7a9cf0"), radius=4)
    cv.fill(rect(cx - 5, 55, cx + 5, 56), GOLD[3])
    for x in range(cx - 1, cx + 2):
        cv.put(x, 55, GOLD[5])
    for side in (-1, 1):
        sh = ellipse(cx + 0.5 + side * 6.5, 64.5, 2.4, 2.6)
        shade(cv, sh, ramp("#081038", "#14247a", "#2440b0", "#4468d8"), radius=1.5)
    # der Kopf (unten), die Haare hängen hinab, die Augen ruhig geschlossen
    head = ellipse(cx + 0.5, 71.5, 5.2, 5.4)
    shade(cv, head, ramp("#6a3a24", "#a86a44", "#d8a070", "#f4cca4"), radius=3)
    hair = {(x, y) for (x, y) in ellipse(cx + 0.5, 74.5, 5.8, 4.4) if y >= 74}
    for x in range(cx - 4, cx + 6):
        for y in range(76, 80 + int(hash01(x, 3) * 3)):
            hair.add((x, y))
    shade(cv, hair, ramp("#1a0e06", "#3a2210", "#5a3a1a", "#7a5226", "#9a6e3a"), radius=2)
    for x in (cx - 2, cx - 1, cx + 2, cx + 3):
        cv.put(x, 72, hexc("#3a1a08"))
    for x in (cx, cx + 1):
        cv.put(x, 68, hexc("#9a4a34"))
    return finish(cv, "hanged_man")


def death() -> Image.Image:
    """XIII – Der Tod: ein Schädel vor einer Sense, Rosenblätter fallen."""
    cv = base("#08060e", "#4e4a62", 113, 0.015)
    glow(cv, 32, 50, 22, hexc("#c8c0e0"), 0.4)
    # die Sense: der Stiel schräg, oben das Blatt
    shaft = capsule(14, 90, 44, 20, 1.4)
    shade(cv, clip(shaft), ramp("#140a06", "#2a1a0e", "#46301c", "#644a30"), radius=1.3)
    blade = set()
    for i in range(60):
        t = i / 60
        a = math.radians(200 + t * 110)
        r = 22 - t * 3
        x = 44 + math.cos(a) * r + 20 * 0
        y = 20 + math.sin(a) * r * 0.55 + 12
        blade |= capsule(x, y, x, y, 2.2 * (1 - t) + 0.5)
    blade = {(x, y) for (x, y) in blade if y <= 34}
    shade(cv, clip(blade), SILVER, radius=1.5)
    # der Schädel
    cx, cy = 32, 52
    skull = ellipse(cx, cy - 2, 11, 10.5) | rect(cx - 6, cy + 4, cx + 6, cy + 11) | ellipse(cx, cy + 10, 6.5, 3)
    shade(cv, skull, ramp("#6a6050", "#9a907a", "#c8bfa4", "#e8e0c8", "#fffaf0"), radius=6, outline=hexc("#140a06"))
    for side in (-1, 1):
        eye = ellipse(cx + side * 4.6, cy - 1, 3.4, 3.8)
        cv.fill(eye, hexc("#140c10"))
        cv.put(round(cx + side * 4.6) - 1, cy - 2, hexc("#6a3aa0"))
    nose = polygon([(cx - 1.8, cy + 5.5), (cx + 1.8, cy + 5.5), (cx, cy + 2.5)])
    cv.fill(nose, hexc("#140c10"))
    for x in range(cx - 5, cx + 6):
        cv.put(x, cy + 9, hexc("#3a3028") if x % 2 == 0 else cv.get(x, cy + 9))
    for x in range(cx - 4, cx + 5):
        cv.put(x, cy + 8, hexc("#5a5040"))
    # Rosenblätter
    for (x, y) in ((14, 30), (48, 66), (20, 74), (52, 40), (40, 82), (12, 56)):
        petal = ellipse(x, y, 2.2, 1.4)
        shade(cv, clip(petal), ramp("#3a0408", "#7a0a14", "#b01a24", "#e04048"), radius=1, outline=None)
    return finish(cv, "death")


def devil() -> Image.Image:
    """XV – Der Teufel: eine gehörnte Maske mit glühenden Augen, darunter Ketten, unten Flammen."""
    cv = base("#100204", "#701210", 127, 0.0)
    # Flammen unten
    for x in range(4, 60):
        h = 8 + 6 * math.sin(x * 0.7) + 4 * math.sin(x * 1.9 + 1) + hash01(x, 9) * 4
        for y in range(int(92 - h), 92):
            t = (92 - y) / max(1.0, h)
            cv.blend(x, y, mix(hexc("#ff9a20"), hexc("#ffe080"), t) if t > 0.55 else mix(hexc("#c82008"), hexc("#ff7a10"), t * 1.8))
    glow(cv, 32, 36, 24, hexc("#ff4020"), 0.45)
    cx, cy = 32, 34
    # der Sockel aus dunklem Stein, von dem die Ketten hängen
    plinth = rect(17, 54, 47, 60)
    shade(cv, plinth, ramp("#0a0606", "#1e1414", "#3a2a28", "#5a4440"), radius=2, roundness=0.5)
    for (x, y) in line(24, 55, 27, 59) + line(38, 54, 36, 57):
        cv.put(x, y, hexc("#0a0404"))
    # die Ketten (zwei, mit Schellen), leicht durchhängend bis in die Flammen
    for side in (-1, 1):
        x0, y0 = cx + side * 13, 61
        x1, y1 = cx + side * 20, 80
        for k in range(6):
            t = k / 5
            x = x0 + (x1 - x0) * t
            y = y0 + (y1 - y0) * t + math.sin(t * math.pi) * 2
            link = ring(x, y, 0.9, 2.0) if k % 2 == 0 else ellipse(x, y, 0.9, 2.0) - ellipse(x, y, 0.1, 0.8)
            shade(cv, clip(link), SILVER, radius=1, outline=hexc("#140a0a"))
        shackle = ring(x1, y1 + 5, 2.3, 3.9)
        shade(cv, clip(shackle), SILVER, radius=1.5, outline=hexc("#140a0a"))
    # die Hörner
    for side in (-1, 1):
        horn = set()
        for i in range(40):
            t = i / 40
            x = cx + side * (6 + t * 12 - t * t * 4)
            y = cy - 7 - t * 15 + t * t * 5
            horn |= capsule(x, y, x, y, 3.0 * (1 - t) + 0.6)
        shade(cv, horn, ramp("#1a1008", "#3a2a18", "#6a5034", "#9a7e5a", "#d8c098"), radius=2.5)
    # die Maske: hohe Stirn, schmales Kinn
    mask = ellipse(cx, cy - 1, 9.5, 9) | polygon([(cx - 9.3, cy), (cx + 9.3, cy), (cx + 4, cy + 13), (cx, cy + 16), (cx - 4, cy + 13)])
    shade(cv, mask, ramp("#160204", "#34060a", "#600c12", "#901818", "#c03424", "#e06040"), radius=6)
    # Brauen, glühende Augen, das Grinsen mit zwei Zähnen
    for side in (-1, 1):
        for (x, y) in line(cx + side * 2, cy - 1, cx + side * 8, cy - 5):
            cv.put(x, y, hexc("#140204"))
            cv.put(x, y + 1, hexc("#3a060a"))
        eye = polygon([(cx + side * 1.8, cy + 1.6), (cx + side * 7.6, cy - 1.8), (cx + side * 6.6, cy + 2.6)])
        glow(cv, cx + side * 5, cy + 1, 5, hexc("#ffc020"), 0.55)
        cv.fill(eye, hexc("#ffe040"))
        cv.put(cx + side * 5 - (1 if side < 0 else 0), cy + 1, hexc("#fffbe0"))
    grin = []
    for i in range(-5, 6):
        grin.append((cx + i, cy + 9 + round((i * i) / 9)))
    for (x, y) in grin:
        cv.put(x, y - 1 if abs(x - cx) > 4 else y, hexc("#140204"))
    for side in (-1, 1):
        cv.put(cx + side * 2 - (1 if side > 0 else 0), cy + 10, hexc("#f0e8d8"))
    return finish(cv, "devil")


def tower() -> Image.Image:
    """XVI – Der Turm: ein Blitz zerschlägt die Turmkrone, aus den Fenstern schlagen Flammen, Steine stürzen."""
    cv = base("#06040e", "#3c3256", 131, 0.0)
    # Wolken oben
    for (x, y, r) in ((10, 20, 7), (20, 17, 8), (32, 19, 6), (48, 18, 8), (57, 22, 6)):
        cv.fill(clip(ellipse(x, y, r, r * 0.6)), lambda px, py: mix(hexc("#2a2440"), hexc("#4a4266"), (py - 12) / 16))
    # der Turm mit zerbrochener Kante, oben schlagen Flammen heraus
    top = {x: 42 + int(hash01(x, 17) * 3) + (2 if 29 <= x <= 33 else 0) for x in range(23, 42)}
    tw = {(x, y) for x in range(23, 42) for y in range(top[x], 92)}
    for (x, y) in tw:
        brick = ((y // 4) % 2 == 0 and x % 6 == 0) or ((y // 4) % 2 == 1 and x % 6 == 3) or y % 4 == 0
        v = 0.45 + hash01(x // 6, y // 4, 3) * 0.25 - (x - 23) / 60
        cv.put(x, y, mix(hexc("#3a3448"), hexc("#a8a0b8"), v) if not brick else hexc("#28223a"))
    cv.fill(border(tw) & SCENE, INK)
    for x in range(24, 41):
        h = 4 + int(4 * math.sin((x - 24) * 0.45) ** 2 + hash01(x, 21) * 4)
        for k in range(h):
            t = k / h
            cv.blend(x, top[x] - 1 - k, mix(hexc("#ff6a10", 240), hexc("#ffe070", 200), t) if t < 0.8 else hexc("#fff0b0", 140))
    # die abgesprengte Krone mit drei Zinnen, schräg in der Luft
    ang = math.radians(-16)

    def rot(px: float, py: float) -> tuple[float, float]:
        ox, oy = 41.0, 28.0
        return ox + px * math.cos(ang) - py * math.sin(ang), oy + px * math.sin(ang) + py * math.cos(ang)

    crown = polygon([rot(-10, -2), rot(10, -2), rot(10, 3), rot(-10, 3)])
    for i in (-8, -1.5, 5):
        crown |= polygon([rot(i, -2), rot(i + 3.5, -2), rot(i + 3.5, -5.5), rot(i, -5.5)])
    shade(cv, crown, ramp("#2a2438", "#4a445e", "#7a7490", "#aaa4c0", "#d8d4e8"), radius=2)
    for (x, y) in line(round(rot(-9, 1)[0]), round(rot(-9, 1)[1]), round(rot(9, 1)[0]), round(rot(9, 1)[1])):
        cv.put(x, y, hexc("#3a3448"))
    # Fenster mit Flammen
    for (wx, wy) in ((28, 50), (35, 62), (28, 74)):
        win = rect(wx, wy, wx + 3, wy + 5)
        cv.fill(win, hexc("#ffb020"))
        cv.fill(rect(wx + 1, wy + 1, wx + 2, wy + 3), hexc("#fff0a0"))
        for k in range(5):
            cv.blend(wx + 1 + (k % 2), wy - 1 - k, (255, 120 + k * 20, 20, 200 - k * 35))
    # der Blitz
    bolt = [(6, 14), (15, 22), (11, 24), (21, 28), (17, 30), (29, 33)]
    bolt_px: Mask = set()
    for (a, b) in zip(bolt, bolt[1:]):
        bolt_px |= capsule(a[0], a[1], b[0], b[1], 1.3)
    glow(cv, 24, 30, 14, hexc("#fff8c0"), 0.8)
    cv.fill(border(bolt_px) & SCENE, hexc("#806a10"))
    cv.fill(clip(bolt_px), hexc("#fffde0"))
    # stürzende Steine und Funken
    for (x, y, r) in ((15, 48, 1.8), (48, 44, 2.0), (12, 66, 1.6), (51, 70, 1.8)):
        shade(cv, ellipse(x, y, r, r), ramp("#2a2438", "#5a546e", "#8a84a0", "#b0aac4"), radius=1.2)
    for (x, y) in ((46, 36), (18, 42), (50, 56), (16, 58), (38, 30)):
        cv.blend(x, y, hexc("#ffc040"))
    return finish(cv, "tower")


def moon() -> Image.Image:
    """XVIII – Der Mond: eine große Sichel, Tropfen fallen, zwei Türme am Horizont, ein Wolf heult."""
    cv = base("#02041a", "#1c2458", 149, 0.03)
    cx, cy = 34, 34
    glow(cv, cx - 3, cy, 22, hexc("#e8e0ff"), 0.6)
    disc = ellipse(cx, cy, 13, 13)
    cut = ellipse(cx + 7, cy - 4, 11.5, 11.5)
    crescent = disc - cut
    shade(cv, crescent, ramp("#8a7a40", "#c8b870", "#ece0a0", "#fff8d8", "#ffffff"), radius=5, outline=hexc("#0a0a24"))
    # Tropfen
    for (x, y) in ((22, 54), (30, 58), (38, 55), (46, 59), (16, 62)):
        drop = polygon([(x, y - 2.5), (x + 1.4, y + 0.5), (x, y + 1.8), (x - 1.4, y + 0.5)])
        flat(cv, drop, hexc("#ffe890"), outline=None)
    # Horizont: zwei Türme, Hügel, ein Weg
    hills = clip(polygon([(4, 92), (4, 80), (18, 76), (32, 79), (46, 75), (60, 79), (60, 92)]))
    cv.fill(hills, lambda x, y: mix(hexc("#121a3a"), hexc("#0a0e24"), (y - 75) / 17))
    path = clip(polygon([(30, 92), (34, 92), (33.2, 79), (32.4, 79)]))
    cv.fill(path, hexc("#3a3a5a"))
    for tx in (9, 51):
        t = clip(rect(tx - 3, 64, tx + 3, 82))
        flat(cv, t, hexc("#1e2448"), outline=hexc("#06081a"))
        for k in range(3):
            cv.put(tx - 3 + k * 3, 63, hexc("#1e2448"))
        cv.put(tx, 70, hexc("#ffd070"))
        cv.put(tx, 71, hexc("#c8a050"))
    # der Wolf, der heult (Silhouette)
    wolf = polygon([(16, 84), (18, 78), (20, 76), (21, 71), (23, 68), (24, 70), (24, 74), (28, 76), (33, 77), (35, 80), (35, 84),
                    (33, 84), (32, 81), (24, 81), (21, 84)])
    wolf |= polygon([(20.5, 71), (19, 66), (21, 68)])
    wolf = clip(wolf)
    flat(cv, wolf, hexc("#0c0e26"), outline=None)
    # Mondlicht auf Kopf, Rücken und Schwanz
    for (x, y) in wolf:
        if (x, y - 1) not in wolf and (x + 1, y - 1) not in wolf:
            cv.put(x, y, hexc("#6a78b8"))
        elif (x + 1, y) not in wolf and (x, y - 1) not in wolf:
            cv.put(x, y, hexc("#3a4680"))
    return finish(cv, "moon")


ILLUSTRATIONS: dict[str, Callable[[], Image.Image]] = {
    "magician": magician, "lovers": lovers, "chariot": chariot, "strength": strength, "hermit": hermit, "star": star_card, "sun": sun,
    "hanged_man": hanged_man, "death": death, "devil": devil, "tower": tower, "moon": moon,
}


# =============================================================================================
# Rücken, Schein, Tuch
# =============================================================================================

def back() -> Image.Image:
    """Der Kartenrücken: tiefer Purpur mit Rautenmuster, Goldrahmen, in der Mitte Sichel und Stern, Funkeln in den Ecken."""
    cv = Canvas(W, H)
    for (x, y) in SHAPE:
        lattice = (x + y) % 8 == 0 or (x - y) % 8 == 0
        v = 0.5 + 0.18 * math.sin((x + y) * 0.2) * math.cos((x - y) * 0.15)
        c = mix(hexc("#160828"), hexc("#3a1a5e"), v)
        if lattice:
            c = mix(c, hexc("#7a4ab0"), 0.35)
        cv.put(x, y, c)
    # innerer Goldrahmen
    inner = rect(7, 7, W - 8, H - 8)
    cv.fill(edge(inner), GOLD[3])
    cv.fill(edge(inner - edge(inner)), hexc("#1a0a2a"))
    for (x, y) in ((7, 7), (W - 8, 7), (7, H - 8), (W - 8, H - 8)):
        d = {(x + dx, y + dy) for dx in range(-2, 3) for dy in range(-2, 3) if abs(dx) + abs(dy) <= 2}
        shade(cv, d, GOLD, radius=1.5, outline=INK)
    # die Mitte: ein Kreis, darin Sichel und Stern
    cx, cy = 32, 52
    glow(cv, cx, cy, 20, hexc("#c8a0ff"), 0.45)
    shade(cv, ring(cx, cy, 13, 15.2), GOLD, radius=1.5)
    disc = ellipse(cx - 1, cy, 9.5, 9.5)
    crescent = disc - ellipse(cx + 4, cy - 2.5, 8.2, 8.2)
    shade(cv, crescent, GOLD, radius=3)
    sm = star(cx + 4.5, cy - 1.5, 4.6, 1.6, 4)
    shade(cv, sm, ramp("#d8c0ff", "#f4ecff", "#ffffff"), radius=1.5, outline=hexc("#2a1048"))
    for i in range(8):
        a = i * math.pi / 4 + math.pi / 8
        cv.put(round(cx + math.cos(a) * 18.5), round(cy + math.sin(a) * 18.5), GOLD[4])
    for (x, y) in ((16, 20), (48, 20), (16, 84), (48, 84), (32, 22), (32, 82)):
        sparkle(cv, x, y, 2, hexc("#e8d0ff"))
    # Goldrahmen außen wie auf der Vorderseite (ohne Plaketten)
    outer = edge(SHAPE)
    ring1 = edge(SHAPE - outer)
    ring2 = edge(SHAPE - outer - ring1)
    cv.fill(outer, INK)
    for (x, y) in ring1 | ring2:
        k = 4 if (y <= 2 or x <= 2) else 2 if (y >= H - 3 or x >= W - 3) else 3
        cv.put(x, y, GOLD[k])
    out = Canvas(W, H)
    for (x, y) in SHAPE:
        out.put(x, y, cv.get(x, y))
    return out.img


def glow_texture() -> Image.Image:
    """Der Schein hinter einer Karte: weiß, nach außen weich durchsichtig (das Spiel färbt ihn)."""
    gw, gh = 96, 136
    cv = Canvas(gw, gh)
    x0, y0, x1, y1 = (gw - W) / 2, (gh - H) / 2, (gw + W) / 2, (gh + H) / 2
    for y in range(gh):
        for x in range(gw):
            dx = max(x0 - (x + 0.5), 0.0, (x + 0.5) - x1)
            dy = max(y0 - (y + 0.5), 0.0, (y + 0.5) - y1)
            d = math.hypot(dx, dy)
            a = max(0.0, 1.0 - d / 15.0) ** 2
            if a > 0:
                cv.put(x, y, (255, 255, 255, round(220 * a)))
    return cv.img


TW, TH = 248, 228


def table() -> Image.Image:
    """Das Samttuch: tiefes Violett mit weichen Falten und Glanz, Goldborte mit Eckzier, verstreute goldene Sternchen."""
    cv = Canvas(256, 256)
    shape = set()
    for y in range(TH):
        for x in range(TW):
            cx = 5.0 if x < 5 else TW - 5.0 if x >= TW - 5 else None
            cy = 5.0 if y < 5 else TH - 5.0 if y >= TH - 5 else None
            if cx is not None and cy is not None and math.hypot(x + 0.5 - cx, y + 0.5 - cy) > 5.1:
                continue
            shape.add((x, y))
    for (x, y) in shape:
        fold = 0.5 + 0.22 * math.sin(x * 0.11 + math.sin(y * 0.03) * 1.6) + 0.08 * math.sin(x * 0.37 + y * 0.05)
        vignette = math.hypot((x - TW / 2) / (TW / 2), (y - TH / 2) / (TH / 2))
        v = fold - vignette * 0.32 + (dither(x, y) - 0.5) * 0.06
        cv.put(x, y, mix(hexc("#12061e"), hexc("#4a2066"), v))
    # Borte
    e0 = edge(shape)
    e1 = edge(shape - e0)
    e2 = edge(shape - e0 - e1)
    e3 = edge(shape - e0 - e1 - e2)
    e4 = edge(shape - e0 - e1 - e2 - e3)
    cv.fill(e0, INK)
    for (x, y) in e1 | e2 | e3:
        k = 4 if (x, y) in e1 and (y < 4 or x < 4) else 3 if (x, y) in e2 else 2
        if (x + y) % 5 == 0 and (x, y) in e2:
            k = 5
        cv.put(x, y, GOLD[k])
    cv.fill(e4, hexc("#1a0a24"))
    inner = rect(9, 9, TW - 10, TH - 10)
    for (x, y) in edge(inner):
        if (x + y) % 2 == 0:
            cv.put(x, y, mix(cv.get(x, y), GOLD[3], 0.75))
    # Eckzier: ein kleiner Halbmond mit Punkt
    for (cx, cy) in ((16, 16), (TW - 17, 16), (16, TH - 17), (TW - 17, TH - 17)):
        cr = ellipse(cx, cy, 4.2, 4.2) - ellipse(cx + 2, cy - 1.5, 3.6, 3.6)
        shade(cv, cr, GOLD, radius=1.5, outline=INK)
        cv.put(cx + 3, cy + 2, GOLD[5])
    # verstreute Sternchen (nicht unter Titel und Karten)
    for i in range(46):
        x = 12 + int(hash01(i, 801) * (TW - 24))
        y = 12 + int(hash01(i, 802) * (TH - 24))
        if 40 <= y <= 150 and 20 <= x <= TW - 20 or y < 36 and 40 < x < TW - 40:
            continue
        c = GOLD[4] if hash01(i, 803) > 0.5 else hexc("#c8a0e8")
        cv.blend(x, y, (c[0], c[1], c[2], 170))
        if hash01(i, 804) > 0.7:
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                cv.blend(x + dx, y + dy, (c[0], c[1], c[2], 70))
    # unter dem Titel eine feine Goldlinie mit Raute
    for x in range(TW // 2 - 50, TW // 2 + 51):
        if abs(x - TW // 2) > 3:
            a = 1.0 - abs(x - TW // 2) / 52
            cv.blend(x, 23, (GOLD[3][0], GOLD[3][1], GOLD[3][2], round(200 * a)))
    for dx in range(-2, 3):
        for dy in range(-2, 3):
            if abs(dx) + abs(dy) <= 2:
                cv.put(TW // 2 + dx, 23 + dy, GOLD[4] if abs(dx) + abs(dy) < 2 else GOLD[2])
    return cv.img


# =============================================================================================
# Die Karten als Gegenstände (16 x 16)
# =============================================================================================

ICON_SKY = {
    "magician": ("#2a0e4a", "#7a3aa8"), "lovers": ("#4a0e30", "#c0587a"), "chariot": ("#1a3a7a", "#7ab4ea"), "strength": ("#5a2a08", "#d8983a"),
    "hermit": ("#060a24", "#24346a"), "star": ("#04081e", "#1e3a7a"), "sun": ("#d85a10", "#ffd870"), "hanged_man": ("#0a2026", "#3a6e72"),
    "death": ("#0c0a14", "#504a64"), "devil": ("#1a0204", "#801a14"), "tower": ("#0a0814", "#403656"), "moon": ("#04061e", "#20285e"),
}

# Die Zeichen auf den kleinen Karten (8 x 9, mittig): Zeichen -> Farbe
ICON_ART = {
    "magician": ["......w.", ".....www", "......w.", ".....d..", "....d...", "...d....", "..d.....", ".g......", "........"],
    "lovers": ["........", ".rr..rr.", "rRRrrRRr", "rRRRRRRr", "rRRRRRRr", ".rRRRRr.", "..rRRr..", "...rr...", "........"],
    "chariot": ["..gggg..", ".gd.d.g.", "g..dd..g", "gddGGddg", "gddGGddg", "g..dd..g", ".gd.d.g.", "..gggg..", "........"],
    "strength": [".oOoOo..", "oOyyyyO.", "Oy.yy.yo", "oyyyyyyO", "OyyNNyyo", "oyyyyyyO", ".oOyyOo.", "..oOOo..", "........"],
    "hermit": ["...s....", "...s....", "..ggg...", ".gggggg.", ".gYWYg..", ".gWWWg..", ".gYWYg..", ".ggggg..", "........"],
    "star": ["...w....", "...w....", "..wWw...", "wwWWWww.", "..wWw...", "...w....", "...w....", "........", "........"],
    "sun": ["y..y..y.", ".yyyyy..", "yyYYYyy.", ".yYYYy..", "yyYYYyy.", ".yyyyy..", "y..y..y.", "........", "........"],
    "hanged_man": ["dddddddd", "....r...", "..rrr...", "....r...", "...bbb..", "...bbb..", "...SSS..", "...hhh..", "........"],
    "death": ["..www...", ".wwwww..", "wkwwkww.", "wkwwkww.", ".wwkww..", "..wwww..", "..w.w...", "........", "........"],
    "devil": ["h......h", "h......h", ".h.rr.h.", "..rrrr..", "..ryyr..", "..rrrr..", "...rr...", "........", "........"],
    "tower": [".y......", "..y.....", "...ys...", "..sss...", "..sos...", "..sss...", "..sos...", "..sss...", "........"],
    "moon": ["..yyy...", ".yy.....", "yy......", "yy......", "yy......", ".yy.....", "..yyy...", "........", "........"],
}
ICON_COLORS = {
    "w": hexc("#f4ecff"), "W": hexc("#ffffff"), "d": hexc("#6a4020"), "g": hexc("#e8b840"), "r": hexc("#c82030"), "R": hexc("#f05a5a"),
    "o": hexc("#a8501a"), "O": hexc("#c86a20"), "y": hexc("#ffd84a"), "Y": hexc("#fff4a0"), "N": hexc("#5a2a10"), "b": hexc("#3a5ad0"),
    "s": hexc("#a8a0b8"), "h": hexc("#b89a6a"), "k": hexc("#1a1018"), "G": hexc("#fff0a0"), "S": hexc("#e8b890"),
}


def icon(name: str) -> Image.Image:
    cv = Canvas(16, 16)
    card = rect(3, 1, 12, 14)
    top, bottom = ICON_SKY[name]
    for (x, y) in card:
        cv.put(x, y, mix(hexc(top), hexc(bottom), (y - 1) / 13))
    for (x, y) in edge(card):
        cv.put(x, y, GOLD[4] if (y == 1 or x == 3) else GOLD[2])
    for (x, y) in ((3, 1), (12, 1), (3, 14), (12, 14)):
        cv.put(x, y, GOLD[3])
    cv.fill(border(card), INK)
    art = ICON_ART[name]
    for gy, row in enumerate(art):
        for gx, ch in enumerate(row):
            if ch != ".":
                cv.put(4 + gx, 3 + gy, ICON_COLORS[ch])
    # der Stein unten: golden oder rot
    cv.put(7, 13, hexc("#ffe890") if name in BLESSINGS else hexc("#ff5a6a"))
    cv.put(8, 13, hexc("#d8b040") if name in BLESSINGS else hexc("#b0182a"))
    return cv.img


# =============================================================================================
# Die Kristallkugel (Block)
# =============================================================================================

def crystal_glass() -> Image.Image:
    """Glas: oben helles Himmelblau, unten Lavendel, gut zur Hälfte deckend (zum Rand hin dichter), oben links ein heller Glanz."""
    cv = Canvas(16, 16)
    for y in range(16):
        for x in range(16):
            d = min(1.0, math.hypot(x + 0.5 - 8, y + 0.5 - 8) / 8)
            a = 140 + round(85 * d ** 1.5)
            c = mix(hexc("#d4e6ff"), hexc("#a084f0"), y / 15)
            c = mix(c, hexc("#ffffff"), max(0.0, 0.3 - d))
            if (x + y) % 7 == 0:
                c = mix(c, hexc("#ffffff"), 0.18)
            cv.put(x, y, (c[0], c[1], c[2], min(228, a)))
    for (x, y, a) in ((4, 3, 240), (5, 3, 240), (3, 4, 240), (4, 4, 255), (5, 4, 235), (6, 4, 190), (3, 5, 220), (4, 5, 200),
                      (6, 3, 170), (3, 6, 160), (7, 3, 120), (11, 11, 150), (12, 10, 120), (10, 12, 120)):
        cv.put(x, y, (255, 255, 255, a))
    return cv.img


def crystal_mist() -> Image.Image:
    """Der Nebel im Innern: Violett und Magenta in Wirbeln, in der Mitte fast weiß – er leuchtet."""
    cv = Canvas(16, 16)
    for y in range(16):
        for x in range(16):
            a = math.atan2(y + 0.5 - 8, x + 0.5 - 8)
            r = math.hypot(x + 0.5 - 8, y + 0.5 - 8) / 8
            swirl = 0.5 + 0.5 * math.sin(a * 2 + r * 7)
            v = (1 - r) * 0.65 + swirl * 0.45
            c = mix(hexc("#7a28d0"), hexc("#ff7aff"), v)
            if v > 0.72:
                c = mix(c, hexc("#fff0ff"), (v - 0.72) * 3.2)
            cv.put(x, y, c)
    return cv.img


def crystal_stand() -> Image.Image:
    """Der Fuß: Messing und Gold mit eingravierten Bändern."""
    cv = Canvas(16, 16)
    for y in range(16):
        for x in range(16):
            band = y % 4 == 3
            v = 0.55 + 0.25 * math.sin(x * 0.8) - (0.3 if band else 0.0) + hash01(x, y, 5) * 0.1
            cv.put(x, y, pick(GOLD, v))
    return cv.img


# =============================================================================================

def build(put: Callable[[str, Image.Image], None]) -> None:
    for name in CARDS:
        put(f"gui/tarot/{name}", ILLUSTRATIONS[name]())
        put(f"item/tarot_{name}", icon(name))
    put("gui/tarot/back", back())
    put("gui/tarot/glow", glow_texture())
    put("gui/tarot/table", table())
    put("block/crystal_ball_glass", crystal_glass())
    put("block/crystal_ball_mist", crystal_mist())
    put("block/crystal_ball_stand", crystal_stand())


def preview(images: dict[str, Image.Image], target: Path) -> None:
    """Alle Karten nebeneinander (dreifach), darunter die kleinen Karten, das Tuch und die Kugel."""
    z = 3
    cards = [images[f"gui/tarot/{n}"] for n in CARDS] + [images["gui/tarot/back"]]
    cols = 7
    sheet = Image.new("RGBA", (cols * (W * z + 8) + 8, 2 * (H * z + 8) + 8 + 16 * 6 + 16 + 256 * 2), (54, 54, 60, 255))
    for i, img in enumerate(cards):
        x = 8 + (i % cols) * (W * z + 8)
        y = 8 + (i // cols) * (H * z + 8)
        big = img.resize((W * z, H * z), Image.NEAREST)
        sheet.alpha_composite(big, (x, y))
    y0 = 8 + 2 * (H * z + 8)
    for i, n in enumerate(CARDS):
        big = images[f"item/tarot_{n}"].resize((16 * 6, 16 * 6), Image.NEAREST)
        sheet.alpha_composite(big, (8 + i * (16 * 6 + 6), y0))
    tb = images["gui/tarot/table"].resize((512, 512), Image.NEAREST)
    sheet.alpha_composite(tb, (8, y0 + 16 * 6 + 8))
    for i, key in enumerate(("block/crystal_ball_glass", "block/crystal_ball_mist", "block/crystal_ball_stand")):
        sheet.alpha_composite(images[key].resize((128, 128), Image.NEAREST), (540 + i * 140, y0 + 16 * 6 + 8))
    sheet.save(target)


if __name__ == "__main__":
    images: dict[str, Image.Image] = {}
    build(lambda key, img: images.__setitem__(key, img))
    if "--install" in sys.argv:
        root = Path(__file__).resolve().parent.parent / "src" / "main" / "resources" / "assets" / "kingdomsatwar" / "textures"
        for key, img in images.items():
            target = root / f"{key}.png"
            target.parent.mkdir(parents=True, exist_ok=True)
            img.save(target)
        print(f"{len(images)} Texturen geschrieben")
    else:
        target = Path(sys.argv[1]) if len(sys.argv) > 1 else Path("tarot_preview.png")
        preview(images, target)
        print(target)
