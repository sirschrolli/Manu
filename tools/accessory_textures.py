#!/usr/bin/env python3
"""
Die Bilder des Zubehörs (2.0): acht Ringe, sieben Amulette, sechs Armreife, fünf Gürtel, die sieben Relikte der Hüter der
Wunder – und die Symbole der leeren Plätze im Zubehörfenster.

  * Ring     – ein Reif, schräg von oben gesehen (vorn breit, hinten schmal, das Loch ein Stück nach oben verschoben), oben
               die Fassung mit dem Stein; die Form des Steins verrät den Ring (rund, Herz, Tropfen, Kleeblatt …);
  * Amulett  – eine Kette in zwei Bögen von den oberen Ecken, unten der Anhänger mit eigener Form (Sonne, Tropfen,
               Mondsichel, Herz, Berg, Feder, Chaosstern);
  * Armreif  – ein breiter Reif als kurzer Zylinder: oben der Rand mit der Öffnung, vorn die gewölbte Fläche mit Stein,
               Nieten, Dornen oder den Farben eines Magneten;
  * Gürtel   – ein geschlossener Lederriemen mit Naht, vorn die große Schnalle mit Zeichen in der Mitte;
  * Plätze   – Umrisse in Grau (wie die leeren Rüstungsplätze von Minecraft): Rucksack, Amulett, Ring, Armreif, Gürtel.

Licht von oben links, Umriss in der dunkelsten Stufe des Materials (siehe tools/item_style.py).

Wird von tools/generate_textures.py aufgerufen (build(put)); allein: python3 tools/accessory_textures.py [--preview DATEI]
schreibt nur diese Bilder.
"""
from __future__ import annotations

import math
import sys
from pathlib import Path
from typing import Callable

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))

import item_style as st  # noqa: E402

N = 16
Mask = set[tuple[int, int]]

# ------------------------------------------------------------------------------------------------ Materialien

METAL = {
    "gold": st.ramp("#e3a92c", dark=0.24, light=0.97, cool=20, warm=95, hue_dark=24, chroma_dark=1.05),
    "iron": st.ramp("#aeb3bd", dark=0.24, light=0.97, cool=255, chroma_dark=1.6),
    "mithril": st.ramp("#a9c0da", dark=0.25, light=0.98, cool=250),
    "sky_iron": st.ramp("#6b7cab", dark=0.20, light=0.92, cool=262),
    "nightsteel": st.ramp("#4a4a8a", dark=0.16, light=0.86, cool=270),
    "moonsilver": st.ramp("#b5bfdc", dark=0.25, light=0.98, cool=262),
    "sea_silver": st.ramp("#86c9bd", dark=0.22, light=0.97, cool=215),
    "chaos_iron": st.ramp("#3e3450", dark=0.12, light=0.70, cool=285, chroma_dark=1.2),
    "copper": st.ramp("#c4703e", dark=0.22, light=0.93, cool=20),
    # die Relikte der Hüter (2.0)
    "blackiron": st.ramp("#6a6570", dark=0.16, light=0.86, cool=275, warm=40, chroma_dark=1.2),
    "purpur": st.ramp("#a97eae", dark=0.22, light=0.96, cool=285, warm=330),
    "rose_gold": st.ramp("#dc9a82", dark=0.24, light=0.98, cool=355, warm=60),
}

GEM = {
    "fire_opal": st.ramp("#f2601a", dark=0.30, light=0.97, cool=20, warm=80, chroma_dark=1.1),
    "rose_quartz": st.ramp("#e489b0", dark=0.30, light=0.97, cool=330, warm=20),
    "phasit": st.ramp("#22ad9e", dark=0.22, light=0.97, cool=220, warm=160),
    "diamond": st.ramp("#58d6df", dark=0.30, light=0.99, cool=230, warm=180),
    "echo": st.ramp("#3d7fb8", dark=0.20, light=0.97, cool=250, warm=200),
    "emerald": st.ramp("#26b85a", dark=0.24, light=0.95, cool=190, warm=110),
    "ender": st.ramp("#1b8a76", dark=0.16, light=0.90, cool=230, warm=160),
    "dusk_quartz": st.ramp("#b0303e", dark=0.18, light=0.92, cool=320, warm=30, chroma_dark=1.1),
    "ember": st.ramp("#ff7417", dark=0.32, light=0.98, cool=15, warm=85),
    "aquamarine": st.ramp("#2f9cc4", dark=0.22, light=0.98, cool=245, warm=190),
    "moonstone": st.ramp("#a9b8e6", dark=0.36, light=0.99, cool=255, warm=200),
    "heart": st.ramp("#e2263c", dark=0.24, light=0.95, cool=345, warm=30, chroma_dark=1.1),
    "blood_moon": st.ramp("#b3161c", dark=0.16, light=0.90, cool=345, warm=20, chroma_dark=1.15),
    "amethyst": st.ramp("#9a5ad6", dark=0.24, light=0.96, cool=285, warm=320),
    "feather": st.ramp("#e8e2d4", dark=0.40, light=1.0, cool=250, warm=80),
    "chaos": st.ramp("#b13ce0", dark=0.22, light=0.97, cool=290, warm=320),
    "pearl": st.ramp("#dcd2e6", dark=0.42, light=1.0, cool=280, warm=40),
    "obsidian": st.ramp("#3a2458", dark=0.10, light=0.70, cool=280),
    "red": st.ramp("#d23a32", dark=0.24, light=0.92, cool=350, warm=40),
    "slime": st.ramp("#6cc84a", dark=0.26, light=0.96, cool=170, warm=100),
    "blaze": st.ramp("#ffb31f", dark=0.34, light=0.99, cool=30, warm=95),
    "map": st.ramp("#d8c79a", dark=0.36, light=0.98, cool=60, warm=90),
    "thorn": st.ramp("#4f9a3a", dark=0.18, light=0.86, cool=160, warm=110),
    "chorus": st.ramp("#b47fd6", dark=0.24, light=0.99, cool=275, warm=330),
    "void_crystal": st.ramp("#4fe3f2", dark=0.22, light=1.0, cool=230, warm=170),
    "lantern": st.ramp("#ffc95a", dark=0.36, light=1.0, cool=25, warm=80),
    "rose": st.ramp("#d02a46", dark=0.20, light=0.94, cool=345, warm=15, chroma_dark=1.1),
    "ink": st.ramp("#8a5cff", dark=0.20, light=0.98, cool=270, warm=310),
    "parchment": st.ramp("#e8dcbc", dark=0.40, light=1.0, cool=60, warm=80),
}

LEATHER = {
    "brown": st.ramp("#8a5532", dark=0.18, light=0.80, cool=20, chroma_dark=1.0),
    "dark": st.ramp("#5a3a2c", dark=0.14, light=0.70, cool=10),
    "tan": st.ramp("#a9794a", dark=0.22, light=0.86, cool=30),
    "teal": st.ramp("#2f6e72", dark=0.14, light=0.78, cool=230),
    "red": st.ramp("#7e2e2a", dark=0.14, light=0.74, cool=350),
    "green": st.ramp("#4c6a34", dark=0.14, light=0.78, cool=150),
    "black": st.ramp("#3c3440", dark=0.12, light=0.66, cool=290),
}


# ------------------------------------------------------------------------------------------------ Formen

def ell(cx: float, cy: float, rx: float, ry: float) -> Mask:
    return st.ellipse(cx, cy, rx, ry)


def heart(cx: float, cy: float, size: float) -> Mask:
    """Ein Herz (Spitze unten), {@code size} etwa die halbe Breite."""
    out = set()
    for y in range(N):
        for x in range(N):
            u = (x + 0.5 - cx) / size
            v = -(y + 0.5 - cy) / size + 0.15
            if (u * u + v * v - 1) ** 3 - u * u * v ** 3 <= 0.0:
                out.add((x, y))
    return out


def drop(cx: float, top: float, bottom: float, half: float, up: bool = True) -> Mask:
    """Ein Tropfen: rund an einem Ende, spitz am anderen ({@code up}: Spitze oben)."""
    out = set()
    h = bottom - top
    for y in range(N):
        for x in range(N):
            t = (y + 0.5 - top) / h
            if not up:
                t = 1.0 - t
            if not 0.0 <= t <= 1.0:
                continue
            w = half * (math.sin(math.pi * min(1.0, t * 1.0)) ** 0.9 if t < 0.62 else math.sqrt(max(0.0, 1 - ((t - 0.62) / 0.38) ** 2)))
            if t >= 0.62:
                w = half * math.sqrt(max(0.0, 1 - ((t - 0.62) / 0.38) ** 2))
            else:
                w = half * (t / 0.62) ** 0.75
            if abs(x + 0.5 - cx) <= w + 0.1:
                out.add((x, y))
    return out


def star(cx: float, cy: float, outer: float, inner: float, points: int, turn: float = -math.pi / 2) -> Mask:
    pts = []
    for i in range(points * 2):
        r = outer if i % 2 == 0 else inner
        a = turn + i * math.pi / points
        pts.append((cx + math.cos(a) * r, cy + math.sin(a) * r))
    return st.polygon(pts)


def grow(mask: Mask, n: int = 1, diagonal: bool = False) -> Mask:
    out = set(mask)
    for _ in range(n):
        nxt = set(out)
        for (x, y) in out:
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)) + (((1, 1), (-1, -1), (1, -1), (-1, 1)) if diagonal else ()):
                if 0 <= x + dx < N and 0 <= y + dy < N:
                    nxt.add((x + dx, y + dy))
        out = nxt
    return out


def border(mask: Mask) -> Mask:
    """Die Randpixel einer Form (innen)."""
    return {(x, y) for (x, y) in mask if any((x + dx, y + dy) not in mask for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))}


# ------------------------------------------------------------------------------------------------ Malen

class Canvas:
    """Ein Sprite aus Materialien: Pixel -> (Material, Stufe); Material ist ein Schlüssel in {@code ramps}."""

    def __init__(self) -> None:
        self.spr = st.Spr()
        self.ramps: dict[str, st.Ramp] = {}
        self._slots: dict[str, str] = {}

    def slot(self, ramp: st.Ramp, key: str) -> str:
        if key not in self._slots:
            self._slots[key] = key
            self.ramps[key] = ramp
        return key

    def paint(self, mask: Mask, ramp: st.Ramp, key: str, levels: dict[tuple[int, int], int]) -> None:
        slot = self.slot(ramp, key)
        for p in mask:
            if p in levels:
                self.spr.set(p[0], p[1], (slot, st.clamp(levels[p])))

    def shade(self, mask: Mask, ramp: st.Ramp, key: str, cuts=(0.05, 0.4, 0.72, 0.92), low: int = 1, roundness: float = 1.0,
              radius: float | None = None) -> dict[tuple[int, int], int]:
        field = st.light_field(mask, roundness=roundness, radius=radius)
        lv = st.levels(field, cuts=cuts, low=low)
        self.paint(mask, ramp, key, lv)
        return lv

    def put(self, x: int, y: int, ramp: st.Ramp, key: str, level: int) -> None:
        if 0 <= x < N and 0 <= y < N:
            self.spr.set(x, y, (self.slot(ramp, key), level))

    def image(self, outline: bool = True, prefer=()) -> Image.Image:
        spr = self.spr.outline(light=1, dark=0, prefer=prefer) if outline else self.spr
        return spr.image(self.ramps)


def gem_shade(c: Canvas, mask: Mask, ramp: st.Ramp, key: str = "gem", sparkle: bool = True) -> None:
    """Ein geschliffener Stein: gewölbt, oben links ein Glanzpunkt, unten rechts ein heller Gegenschein."""
    lv = c.shade(mask, ramp, key, cuts=(-0.1, 0.35, 0.7, 0.9), low=2)
    if not mask:
        return
    xs = [p[0] for p in mask]
    ys = [p[1] for p in mask]
    x0, x1, y0, y1 = min(xs), max(xs), min(ys), max(ys)
    if sparkle:
        # der Glanzpunkt: das am weitesten oben links liegende innere Pixel
        inner = [p for p in mask if p not in border(mask)] or list(mask)
        hx, hy = min(inner, key=lambda p: (p[0] + p[1] * 1.1))
        c.put(hx, hy, ramp, key, 6)
        # Gegenschein unten rechts (Licht, das durch den Stein fällt)
        if x1 - x0 >= 3 and y1 - y0 >= 3:
            bx, by = max(inner, key=lambda p: (p[0] + p[1] * 1.1))
            if (bx, by) != (hx, hy):
                c.put(bx, by, ramp, key, 4)


# ------------------------------------------------------------------------------------------------ Ringe

def ring_band(c: Canvas, metal: st.Ramp, cx: float = 7.5, cy: float = 10.2, rx: float = 5.6, ry: float = 4.3,
              thick: float = 2.0) -> Mask:
    """Der Reif schräg von oben: vorn breit, hinten schmal (das Loch sitzt höher)."""
    outer = ell(cx, cy, rx, ry)
    hole = ell(cx, cy - 0.9, rx - thick, ry - thick * 0.95)
    band = outer - hole
    # vorn (unterhalb der Mitte) das Licht von oben auf die Oberkante, hinten die Innenseite im Schatten
    lv = {}
    for (x, y) in band:
        px, py = x + 0.5 - cx, y + 0.5 - cy
        ang = math.atan2(py / ry, px / rx)                    # 0 rechts, pi/2 unten
        front = math.sin(ang) > -0.15
        # radiale Lage im Band: 0 innen, 1 außen
        r_out = math.hypot(px / rx, py / ry)
        hx, hy = px, py + 0.9
        r_in = math.hypot(hx / (rx - thick), hy / (ry - thick * 0.95))
        t = max(0.0, min(1.0, (r_in - 1.0) / max(0.01, (r_in - 1.0) + (1.0 - r_out))))
        side = -math.cos(ang)                                  # links hell
        if front:
            v = 0.55 + 0.35 * (1.0 - t) - 0.25 * t + 0.25 * side
        else:
            v = 0.15 + 0.45 * t + 0.25 * side
        lv[(x, y)] = 1 + max(0, min(4, int(v * 4.5)))
    c.paint(band, metal, "metal", lv)
    return band


def ring(metal: st.Ramp, gem: st.Ramp, cut: str) -> Image.Image:
    c = Canvas()
    band = ring_band(c, metal)
    # die Fassung oben auf dem Reif
    if cut == "round":                 # runder Cabochon (Feueropal)
        stone = ell(7.5, 4.6, 2.6, 2.4)
    elif cut == "heart":
        stone = heart(7.5, 4.3, 2.9)
    elif cut == "square":              # Tafelschliff mit abgeschrägten Ecken (Diamant)
        stone = {(x, y) for x in range(5, 11) for y in range(2, 8)} - {(5, 2), (10, 2), (5, 7), (10, 7)}
    elif cut == "shard":               # ein aufrechter Kristall (Hallkristall)
        stone = st.polygon([(7.5, 0.2), (10.2, 3.6), (9.6, 7.4), (5.4, 7.4), (4.8, 3.6)])
    elif cut == "clover":              # vierblättriges Kleeblatt aus Smaragden
        stone = ell(6.0, 3.6, 1.6, 1.6) | ell(9.0, 3.6, 1.6, 1.6) | ell(6.0, 6.2, 1.6, 1.6) | ell(9.0, 6.2, 1.6, 1.6)
    elif cut == "orb":                 # eine Kugel (Enderperle)
        stone = ell(7.5, 4.4, 2.9, 2.9)
    elif cut == "drop":                # ein Blutstropfen (Dämmerquarz)
        stone = drop(7.5, 0.6, 8.0, 2.7, up=True)
    elif cut == "marquise":            # spitzoval (Phasit)
        stone = st.polygon([(7.5, 0.6), (9.9, 3.0), (10.4, 4.8), (9.9, 6.4), (7.5, 8.2), (5.1, 6.4), (4.6, 4.8), (5.1, 3.0)])
    else:
        raise ValueError(cut)
    setting = grow(stone, 1) - stone
    # die Fassung: Metall um den Stein, hinten etwas dunkler
    sv = c.shade(setting | (band & grow(setting, 1)), metal, "metal", cuts=(0.0, 0.4, 0.75, 0.93), low=1)
    del sv
    if cut == "clover":
        # vier Blätter mit eigenem Glanz, dazwischen ein Goldpunkt
        for leaf in (ell(6.0, 3.6, 1.6, 1.6), ell(9.0, 3.6, 1.6, 1.6), ell(6.0, 6.2, 1.6, 1.6), ell(9.0, 6.2, 1.6, 1.6)):
            gem_shade(c, leaf, gem, sparkle=False)
            hx, hy = min(leaf, key=lambda p: p[0] + p[1])
            c.put(hx, hy, gem, "gem", 5)
        c.put(7, 4, metal, "metal", 5)
        c.put(8, 5, metal, "metal", 3)
    else:
        gem_shade(c, stone, gem)
    if cut == "orb":
        # die Enderperle: dunkler Kern wie ein Auge
        c.put(7, 4, gem, "gem", 1)
        c.put(8, 4, gem, "gem", 1)
        c.put(7, 5, gem, "gem", 2)
    return c.image(prefer=("gem",))


RINGS = {
    "strength_ring": ("gold", "fire_opal", "round"),
    "life_ring": ("gold", "rose_quartz", "heart"),
    "swiftness_ring": ("mithril", "phasit", "marquise"),
    "warding_ring": ("iron", "diamond", "square"),
    "miner_ring": ("iron", "echo", "shard"),
    "fortune_ring": ("gold", "emerald", "clover"),
    "reach_ring": ("sky_iron", "ender", "orb"),
    "vampire_ring": ("nightsteel", "dusk_quartz", "drop"),
}


# ------------------------------------------------------------------------------------------------ Amulette

def chain(c: Canvas, metal: st.Ramp, top: float = 0.0, bottom: float = 6.5, left: float = 2.0, right: float = 13.0) -> None:
    """Die Kette: zwei Bögen von den oberen Ecken zur Öse des Anhängers; Glieder abwechselnd hell und dunkel."""
    pts: list[tuple[int, int]] = []
    for side in (left, right):
        mid_x = 7.5
        for i in range(40):
            t = i / 39
            # quadratische Kurve: Ecke -> (Seite, unten) -> Öse
            ax, ay = side, top
            bx, by = side + (mid_x - side) * 0.15, bottom + 0.6
            cx_, cy_ = mid_x, bottom
            x = (1 - t) ** 2 * ax + 2 * (1 - t) * t * bx + t * t * cx_
            y = (1 - t) ** 2 * ay + 2 * (1 - t) * t * by + t * t * cy_
            p = (int(x), int(y))
            if p not in pts:
                pts.append(p)
    for i, (x, y) in enumerate(pts):
        if 0 <= x < N and 0 <= y < N:
            c.put(x, y, metal, "chain", 4 if (x + y) % 2 == 0 else 2)


def pendant(kind: str, metal: st.Ramp, gem: st.Ramp) -> Image.Image:
    c = Canvas()
    chain(c, metal)
    if kind == "sun":                  # Glutamulett: eine glühende Sonne mit Strahlen
        core = ell(7.5, 11.0, 2.6, 2.6)
        rays = star(7.5, 11.0, 4.9, 2.6, 8, turn=-math.pi / 2) - core
        c.shade(rays, metal, "metal", cuts=(0.0, 0.4, 0.75, 0.93), low=1)
        gem_shade(c, core, gem)
        bail = {(7, 6), (8, 6)}
    elif kind == "drop":               # Gezeitenamulett: ein Wassertropfen
        stone = drop(7.5, 6.6, 15.0, 3.1, up=True)
        frame = grow(stone, 1) - stone
        c.shade(frame, metal, "metal", cuts=(0.0, 0.4, 0.75, 0.93), low=1)
        gem_shade(c, stone, gem)
        bail = set()
    elif kind == "moon":               # Mondamulett: eine breite Sichel aus Mondstein mit silbernem Rand
        disc = ell(7.5, 11.0, 4.2, 4.2)
        bite = ell(10.2, 9.6, 3.3, 3.3)
        moon = disc - bite
        rim = border(moon)
        c.shade(moon, gem, "gem", cuts=(-0.25, 0.25, 0.6, 0.88), low=2)
        for (x, y) in rim:
            if (x + 0.5 - 7.5) * 0.6 + (y + 0.5 - 11.0) > -0.5:
                c.put(x, y, metal, "metal", 3 if x < 8 else 2)
        c.put(5, 9, gem, "gem", 6)
        c.put(4, 11, gem, "gem", 5)
        # ein kleiner Stern in der Öffnung
        c.put(11, 12, metal, "metal", 6)
        bail = {(7, 6)}
    elif kind == "bloodmoon":          # Blutmondamulett (2.4.0): ein voller, blutroter Mond mit Kratern in goldener Fassung
        disc = ell(7.5, 11.0, 4.1, 4.1)
        frame = border(disc)
        stone = disc - frame
        c.shade(frame, metal, "metal", cuts=(0.0, 0.4, 0.75, 0.93), low=1)
        gem_shade(c, stone, gem)
        for (x, y) in ((6, 12), (9, 10), (8, 13)):
            if (x, y) in stone:
                c.put(x, y, gem, "gem", 1)
        bail = {(7, 6)}
    elif kind == "heart":              # Herzamulett
        stone = heart(7.5, 11.1, 3.3)
        frame = grow(stone, 1) - stone
        c.shade(frame, metal, "metal", cuts=(0.0, 0.4, 0.75, 0.93), low=1)
        gem_shade(c, stone, gem)
        bail = {(7, 6), (8, 6)}
    elif kind == "mountain":           # Gipfelamulett: ein Medaillon, darin ein Berg mit Schneekappe vor hellem Himmel
        disc = ell(7.5, 11.2, 4.1, 4.1)
        frame = border(disc)
        inner = disc - frame
        c.shade(frame, metal, "metal", cuts=(0.0, 0.4, 0.75, 0.93), low=1)
        sky = GEM["moonstone"]
        mountain = st.polygon([(7.4, 8.2), (11.6, 14.6), (3.4, 14.6)]) & inner
        for (x, y) in inner - mountain:
            c.put(x, y, sky, "sky", 4 if y < 10 else 3)
        c.shade(mountain, gem, "gem", cuts=(-0.2, 0.3, 0.65, 0.9), low=2)
        for (x, y) in mountain:
            if y <= 10:
                c.put(x, y, GEM["feather"], "snow", 6 if x < 8 else 4)
        c.put(10, 10, metal, "metal", 6)
        bail = {(7, 6)}
    elif kind == "feather":            # Federamulett: eine weiße Feder mit blauer Spitze an einer Goldkappe
        sx0, sy0, sx1, sy1 = 7.2, 7.0, 12.6, 15.6
        dx, dy = sx1 - sx0, sy1 - sy0
        ln = math.hypot(dx, dy)
        ux, uy = dx / ln, dy / ln
        nx, ny = -uy, ux                                     # zeigt nach links unten
        left_pts, right_pts = [], []
        for i in range(13):
            t = i / 12
            px, py = sx0 + dx * t, sy0 + dy * t
            wl = 2.7 * math.sin(math.pi * min(1.0, 0.08 + t * 0.92)) ** 0.6
            wr = 1.5 * math.sin(math.pi * min(1.0, 0.08 + t * 0.92)) ** 0.8
            left_pts.append((px + nx * wl, py + ny * wl))
            right_pts.append((px - nx * wr, py - ny * wr))
        vane = st.polygon(left_pts + right_pts[::-1])
        spine = set(st.line(7, 7, 12, 15))
        c.shade(vane, gem, "gem", cuts=(-0.3, 0.2, 0.55, 0.85), low=2)
        tipc = GEM["aquamarine"]
        for (x, y) in vane:
            t = ((x + 0.5 - sx0) * ux + (y + 0.5 - sy0) * uy) / ln
            if t > 0.72:
                lvl = c.spr.get(x, y)[1]
                c.put(x, y, tipc, "tip", max(2, min(5, lvl - 1)))
        for (x, y) in spine:
            if (x, y) in vane:
                c.put(x, y, METAL["gold"], "quill", 3 if y < 11 else 2)
        # zwei Kerben in der Fahne
        for (x, y) in ((5, 10), (9, 14)):
            if (x, y) in vane and (x, y) not in spine:
                c.spr.set(x, y, None)
        cap = {(6, 6), (7, 6), (8, 6), (7, 7)}
        c.shade(cap, metal, "metal", cuts=(0.0, 0.4, 0.75, 0.93), low=2)
        bail = set()
    elif kind == "chaos":              # Chaosamulett: ein achtzackiger Stern aus Chaoseisen mit glühendem Kern
        body = star(7.5, 11.0, 5.0, 1.9, 4, turn=-math.pi / 2) | star(7.5, 11.0, 3.4, 1.7, 4, turn=-math.pi / 4)
        core = ell(7.5, 11.0, 1.9, 1.9)
        c.shade(body - core, metal, "metal", cuts=(0.0, 0.45, 0.8, 0.95), low=1)
        gem_shade(c, core, gem, sparkle=False)
        c.put(7, 10, gem, "gem", 6)
        c.put(8, 11, gem, "gem", 5)
        c.put(7, 11, gem, "gem", 5)
        # das Glimmen in den Zacken
        for (x, y) in ((7, 7), (7, 14), (4, 11), (11, 11)):
            if c.spr.get(x, y):
                c.put(x, y, gem, "gem", 3)
        bail = {(7, 6)}
    else:
        raise ValueError(kind)
    for (x, y) in bail:
        c.put(x, y, metal, "chain", 3)
    return c.image(prefer=("gem", "metal"))


AMULETS = {
    "ember_amulet": ("sun", "gold", "ember"),
    "tide_amulet": ("drop", "sea_silver", "aquamarine"),
    "moon_amulet": ("moon", "moonsilver", "moonstone"),
    "heart_amulet": ("heart", "gold", "heart"),
    "summit_amulet": ("mountain", "gold", "amethyst"),
    "feather_amulet": ("feather", "gold", "feather"),
    "chaos_amulet": ("chaos", "chaos_iron", "chaos"),
    "blood_moon_amulet": ("bloodmoon", "gold", "blood_moon"),
}


# ------------------------------------------------------------------------------------------------ Armreife

def bangle(c: Canvas, metal: st.Ramp, key: str = "metal", cx: float = 7.5, cy: float = 8.0, rx: float = 5.6, ry: float = 7.5,
           hole_rx: float = 3.0, hole_ry: float = 5.3, turn: float = 0.9) -> Mask:
    """
    Ein Armreif, aufrecht stehend und ein wenig gedreht: links sieht man die breite Außenseite des Reifs (im Licht), rechts
    durch die Öffnung die schmale Innenseite (im Schatten). Gibt die Maske des Reifs zurück.
    """
    outer = ell(cx, cy, rx, ry)
    hole = ell(cx + turn, cy, hole_rx, hole_ry)
    band = outer - hole
    lv = {}
    for (x, y) in band:
        px, py = x + 0.5 - cx, y + 0.5 - cy
        u = px / rx                                           # -1 links .. 1 rechts
        w = py / ry                                           # -1 oben .. 1 unten
        if u < 0.15:
            # die Außenseite: zur Mitte des Bands hin gewölbt, oben links am hellsten
            hx = (x + 0.5 - (cx - rx)) / max(0.5, (cx + turn - hole_rx) - (cx - rx))
            v = 0.42 + 0.42 * math.sin(math.pi * max(0.0, min(1.0, hx))) - 0.28 * w
        else:
            # die Innenseite rechts: dunkel, nur oben ein schwacher Schein
            v = 0.12 - 0.18 * w
        lv[(x, y)] = 1 + max(0, min(4, int(v * 4.6)))
    c.paint(band, metal, key, lv)
    return band


def bracelet(kind: str) -> Image.Image:
    c = Canvas()
    if kind == "force":                # Wuchtreif: Eisen mit drei schweren Nieten
        metal = METAL["iron"]
        band = bangle(c, metal)
        copper = METAL["copper"]
        for (x, y) in ((4, 2), (4, 14)):
            c.put(x, y, copper, "boss", 5)
            c.put(x + 1, y, copper, "boss", 2)
        boss = ell(3.0, 8.0, 2.0, 2.0)
        c.shade(boss, copper, "boss", cuts=(-0.1, 0.35, 0.7, 0.9), low=2)
        c.put(2, 7, copper, "boss", 6)
    elif kind == "steadfast":          # Standreif: Obsidian zwischen zwei Eisenkanten
        band = bangle(c, GEM["obsidian"], key="stone")
        for (x, y) in border(ell(7.5, 8.0, 5.6, 7.5)) & band:
            if x < 8:
                c.put(x, y, METAL["iron"], "metal", 3 if y < 8 else 2)
        for (x, y) in ((3, 5), (2, 9), (4, 12)):
            if (x, y) in band:
                c.put(x, y, GEM["obsidian"], "stone", 5)
    elif kind == "bulwark":            # Bollwerkreif: Mithril, ein Diamant in goldener Raute
        metal = METAL["mithril"]
        bangle(c, metal)
        stone = st.polygon([(3.2, 5.6), (5.2, 8.0), (3.2, 10.4), (1.2, 8.0)])
        c.shade(grow(stone, 1) - stone, METAL["gold"], "gold", cuts=(0.0, 0.4, 0.75, 0.93), low=2)
        gem_shade(c, stone, GEM["diamond"])
    elif kind == "quick":              # Flinkreif: Seesilber mit Wellenlinie und einer Perle
        metal = METAL["sea_silver"]
        band = bangle(c, metal)
        for (x, y) in band:
            if x <= 5 and (y + (1 if x % 2 else 0)) % 3 == 0 and (x - 1, y) in band and (x + 1, y) in band:
                c.put(x, y, metal, "metal", 2)
        pearl = ell(3.0, 8.0, 1.8, 1.8)
        gem_shade(c, pearl, GEM["pearl"])
    elif kind == "magnet":             # Magnetreif: oben rot, unten Eisen – wie ein Magnet
        metal = METAL["iron"]
        band = bangle(c, metal)
        red = GEM["red"]
        lv = {}
        for (x, y) in band:
            if y < 8:
                base = c.spr.get(x, y)
                lv[(x, y)] = min(5, base[1] + 1) if base else 3
        c.paint(set(lv), red, "red", lv)
        for (x, y) in band:
            if y == 8:
                c.put(x, y, METAL["mithril"], "pole", 5 if x < 6 else 3)
    elif kind == "thorn":              # Dornenreif: Mondsilber, außen grüne Dornen, ein Smaragd
        metal = METAL["moonsilver"]
        bangle(c, metal, rx=5.0, ry=6.8)
        thorn = GEM["thorn"]
        for (x, y, lvl) in ((2, 1, 4), (1, 4, 4), (0, 8, 3), (1, 12, 3), (3, 15, 2), (7, 15, 2), (12, 13, 2), (13, 9, 2),
                            (12, 4, 2), (7, 0, 4)):
            c.put(x, y, thorn, "thorn", lvl)
        stone = ell(3.2, 8.0, 1.6, 1.6)
        gem_shade(c, stone, GEM["emerald"])
    else:
        raise ValueError(kind)
    return c.image(prefer=("gem", "boss", "gold", "stone", "red", "pole"))


BRACELETS = {
    "force_bracelet": "force",
    "steadfast_bracelet": "steadfast",
    "bulwark_bracelet": "bulwark",
    "quick_bracelet": "quick",
    "magnet_bracelet": "magnet",
    "thorn_bracelet": "thorn",
}


# ------------------------------------------------------------------------------------------------ Gürtel

def belt(leather: st.Ramp, metal: st.Ramp, emblem: st.Ramp, mark: str) -> Image.Image:
    """Ein geschlossener Gürtel, flach liegend und schräg von oben gesehen; vorn die Schnalle, rechts das Riemenende."""
    c = Canvas()
    cx, cy = 7.5, 8.6
    rx, ry = 7.45, 4.6
    thick = 2.7
    outer = ell(cx, cy, rx, ry)
    hole = ell(cx, cy - 1.0, rx - thick, ry - thick * 0.82)
    strap = outer - hole
    lv = {}
    for (x, y) in strap:
        px, py = x + 0.5 - cx, y + 0.5 - cy
        ang = math.atan2(py / ry, px / rx)
        front = math.sin(ang) > -0.1
        side = -math.cos(ang)
        v = (0.58 + 0.22 * side) if front else (0.22 + 0.2 * side)
        lv[(x, y)] = 1 + max(0, min(4, int(v * 4.6)))
    c.paint(strap, leather, "leather", lv)
    # die Nähte: helle Stiche an Ober- und Unterkante des vorderen Riemens
    for (x, y) in strap:
        if y < cy - 0.5 or x % 2 == 1:
            continue
        up = (x, y - 1) not in strap
        down = (x, y + 1) not in strap
        if (x, y - 1) in strap and (x, y + 1) in strap and ((x, y - 2) not in strap or (x, y + 2) not in strap):
            c.put(x, y, leather, "leather", 5)
        del up, down
    # Löcher rechts der Schnalle
    for (x, y) in ((12, 11), (14, 9)):
        if (x, y) in strap:
            c.put(x, y, leather, "leather", 0)
    # die Schnalle: ein Rahmen über dem Riemen, in der Mitte das Zeichen
    frame = {(x, y) for x in range(4, 10) for y in range(9, 15)} - {(4, 9), (9, 9), (4, 14), (9, 14)}
    inner = {(x, y) for x in range(5, 9) for y in range(10, 14)}
    c.shade(frame - inner, metal, "metal", cuts=(0.0, 0.4, 0.75, 0.93), low=1)
    if mark == "gem":
        gem_shade(c, inner, emblem)
    elif mark == "map":
        for (x, y) in inner:
            c.put(x, y, emblem, "gem", 4 if (x + y) % 2 == 0 else 3)
        c.put(6, 11, GEM["red"], "red", 4)
        c.put(7, 12, GEM["red"], "red", 3)
    elif mark == "flame":
        gem_shade(c, inner, emblem, sparkle=False)
        c.put(6, 10, emblem, "gem", 6)
        c.put(5, 13, GEM["red"], "red", 4)
        c.put(8, 13, GEM["red"], "red", 4)
    elif mark == "heart":
        gem_shade(c, inner, emblem, sparkle=False)
        c.put(5, 10, emblem, "gem", 5)
        c.put(8, 10, emblem, "gem", 5)
        c.put(6, 13, emblem, "gem", 2)
        c.put(7, 13, emblem, "gem", 2)
    else:
        raise ValueError(mark)
    return c.image(prefer=("metal", "gem"))


BELTS = {
    "traveler_belt": ("brown", "iron", "map", "map"),
    "power_belt": ("dark", "gold", "blaze", "flame"),
    "leaper_belt": ("green", "gold", "slime", "gem"),
    "swimmer_belt": ("teal", "sea_silver", "pearl", "gem"),
    "vitality_belt": ("red", "gold", "heart", "heart"),
}


# ------------------------------------------------------------------------------------------------ Relikte der Hüter

def jailer_bracelet() -> Image.Image:
    """Kerkerreif (Gorrak): eine Fessel aus geschwärztem Eisen mit Goldnieten, vorn ein glühender Feueropal, rechts ein Kettenglied."""
    c = Canvas()
    metal = METAL["blackiron"]
    band = bangle(c, metal)
    gold = METAL["gold"]
    # Goldnieten oben und unten auf der Außenseite
    for (x, y) in ((5, 1), (3, 3), (3, 12), (5, 14)):
        if (x, y) in band:
            c.put(x, y, gold, "gold", 6)
            if (x + 1, y + 1) in band:
                c.put(x + 1, y + 1, gold, "gold", 2)
    # das Kettenglied rechts an der Fessel (ein Oval, halb über dem Reif)
    link = border(ell(13.0, 11.5, 1.7, 2.6))
    for (x, y) in link:
        c.put(x, y, METAL["iron"], "link", 4 if y < 11 else 2)
    stone = ell(3.0, 8.0, 1.9, 1.9)
    c.shade(grow(stone, 1) - stone, gold, "gold", cuts=(0.0, 0.4, 0.75, 0.93), low=2)
    gem_shade(c, stone, GEM["fire_opal"])
    return c.image(prefer=("gem", "gold", "link"))


def chorus_ring() -> Image.Image:
    """Chorusring (Gartenhüter): ein Reif aus Purpur, oben eine fünfblättrige Chorusblüte mit hellem Herz."""
    c = Canvas()
    metal = METAL["purpur"]
    ring_band(c, metal)
    gem = GEM["chorus"]
    cx, cy = 7.5, 4.4
    petals = []
    for i in range(5):
        a = -math.pi / 2 + i * 2 * math.pi / 5
        petals.append(ell(cx + math.cos(a) * 2.3, cy + math.sin(a) * 2.2, 1.45, 1.45))
    bloom = set().union(*petals)
    # jedes Blatt gewölbt, zwischen den Blättern ein dunkler Spalt
    for petal in petals:
        lv = st.levels(st.light_field(petal, roundness=1.0), cuts=(-0.2, 0.3, 0.65, 0.9), low=2)
        c.paint(petal, gem, "gem", {k: v for k, v in lv.items()})
    for i in range(5):
        for j in range(i + 1, 5):
            for p in petals[i] & petals[j]:
                c.put(p[0], p[1], gem, "gem", 1)
    # das helle Herz der Blüte
    heart_px = ell(cx, cy, 1.1, 1.1)
    for (x, y) in heart_px:
        c.put(x, y, GEM["feather"], "pistil", 5)
    c.put(7, 4, GEM["feather"], "pistil", 6)
    del bloom
    return c.image(prefer=("pistil", "gem"))


def archivist_amulet() -> Image.Image:
    """Amulett des Archivars: ein aufgeschlagenes Buch aus Nacht, auf den Seiten Zeilen und ein violett glühendes Zeichen."""
    c = Canvas()
    chain(c, METAL["nightsteel"], bottom=7.5)
    cover = METAL["nightsteel"]
    page = GEM["parchment"]
    ink = GEM["ink"]
    # die Seiten wölben sich vom Rücken weg nach oben
    left = st.polygon([(2.6, 9.0), (7.5, 10.2), (7.5, 15.0), (2.6, 13.8)])
    right = st.polygon([(7.5, 10.2), (12.4, 9.0), (12.4, 13.8), (7.5, 15.0)])
    pages = left | right
    case = grow(pages, 1) - pages
    case = {(x, y) for (x, y) in case if y >= 10 or x <= 2 or x >= 12}
    c.shade(case, cover, "cover", cuts=(0.0, 0.45, 0.8, 0.95), low=1)
    lv = {}
    for (x, y) in pages:
        lv[(x, y)] = 5 if x < 7 else 4
    c.paint(pages, page, "page", lv)
    # Zeilen auf den Seiten
    for (x, y) in pages:
        edge = (x - 1, y) not in pages or (x + 1, y) not in pages or (x, y - 1) not in pages or (x, y + 1) not in pages
        if not edge and y % 2 == 0 and x not in (7, 8):
            c.put(x, y, page, "page", 3 if x < 7 else 2)
    # das glühende Zeichen in der Mitte jeder Seite
    for (x, y, lvl) in ((5, 12, 6), (4, 11, 4), (10, 12, 6), (11, 11, 4)):
        c.put(x, y, ink, "ink", lvl)
    # der Rücken
    for y in range(10, 15):
        c.put(7, y, cover, "cover", 1)
    for (x, y) in ((7, 8), (7, 9)):
        c.put(x, y, cover, "chain", 3)
    return c.image(prefer=("ink", "page", "cover"))


def beacon_ring() -> Image.Image:
    """Leuchtfeuerring (verzerrter Wärter): ein Reif aus Himmelseisen, oben eine kleine Laterne – Leerenkristall mit goldenem Licht."""
    c = Canvas()
    ring_band(c, METAL["sky_iron"])
    gold = METAL["gold"]
    glass = GEM["void_crystal"]
    flame = GEM["lantern"]
    body = {(x, y) for x in range(6, 10) for y in range(2, 7)}
    frame = {(x, 1) for x in range(6, 10)} | {(x, 7) for x in range(5, 11)} | {(5, y) for y in range(2, 7)} | {(10, y) for y in range(2, 7)}
    c.shade(frame, gold, "frame", cuts=(0.0, 0.4, 0.75, 0.93), low=2)
    c.put(7, 0, gold, "frame", 5)
    c.put(8, 0, gold, "frame", 3)
    lv = {}
    for (x, y) in body:
        lv[(x, y)] = 4 if x < 8 else 3
    c.paint(body, glass, "glass", lv)
    # das Licht in der Mitte
    for (x, y, lvl) in ((7, 3, 6), (8, 3, 5), (7, 4, 6), (8, 4, 6), (7, 5, 4), (8, 5, 3)):
        c.put(x, y, flame, "flame", lvl)
    c.put(6, 2, glass, "glass", 6)
    return c.image(prefer=("flame", "glass", "frame"))


def chain_belt() -> Image.Image:
    """Kettengürtel (Kettenfürst): ein Gürtel aus Kettengliedern, die Schnalle aus Chaoseisen mit einer glühenden Weltnaht."""
    c = Canvas()
    cx, cy = 7.5, 8.6
    rx, ry = 7.45, 4.6
    thick = 2.7
    outer = ell(cx, cy, rx, ry)
    hole = ell(cx, cy - 1.0, rx - thick, ry - thick * 0.82)
    strap = outer - hole
    iron = METAL["iron"]
    lv = {}
    for (x, y) in strap:
        px, py = x + 0.5 - cx, y + 0.5 - cy
        ang = math.atan2(py / ry, px / rx)
        front = math.sin(ang) > -0.1
        side = -math.cos(ang)
        v = (0.5 + 0.22 * side) if front else (0.18 + 0.2 * side)
        base = 1 + max(0, min(4, int(v * 4.6)))
        # Glieder: abwechselnd hell (die Bögen) und dunkel (die Durchblicke)
        if (x + y * 2) % 4 == 0:
            base = max(0, base - 2)
        elif (x + y * 2) % 4 == 2:
            base = min(5, base + 1)
        lv[(x, y)] = base
    c.paint(strap, iron, "metal", lv)
    frame = {(x, y) for x in range(4, 10) for y in range(9, 15)} - {(4, 9), (9, 9), (4, 14), (9, 14)}
    inner = {(x, y) for x in range(5, 9) for y in range(10, 14)}
    c.shade(frame - inner, METAL["chaos_iron"], "buckle", cuts=(0.0, 0.4, 0.75, 0.93), low=1)
    gem_shade(c, inner, GEM["chaos"], sparkle=False)
    # die Weltnaht: ein heller Riss quer durch die Schnalle
    for (x, y, lvl) in ((5, 10, 3), (6, 11, 6), (7, 12, 6), (8, 13, 3), (7, 11, 4)):
        c.put(x, y, GEM["chaos"], "gem", lvl)
    return c.image(prefer=("buckle", "gem"))


def captain_amulet() -> Image.Image:
    """Kompass des Kapitäns: ein goldener Kompass an der Kette; die rote Spitze der Nadel zeigt nach unten."""
    c = Canvas()
    gold = METAL["gold"]
    chain(c, gold, bottom=6.6)
    disc = ell(7.5, 11.0, 4.3, 4.3)
    rim = border(disc)
    face = disc - rim
    c.shade(rim, gold, "metal", cuts=(0.0, 0.4, 0.75, 0.93), low=1)
    sea = GEM["aquamarine"]
    lv = {}
    for (x, y) in face:
        lv[(x, y)] = 2 if (x + y) % 3 else 3
    c.paint(face, sea, "face", lv)
    # die Striche der Himmelsrichtungen
    for (x, y) in ((7, 8), (4, 11), (11, 11), (7, 14)):
        if (x, y) in face:
            c.put(x, y, GEM["pearl"], "mark", 4)
    # die Nadel: schräg, oben Perlweiß, unten rot
    for (x, y, lvl) in ((9, 8, 5), (9, 9, 5), (8, 9, 4), (8, 10, 5)):
        c.put(x, y, GEM["pearl"], "needle", lvl)
    for (x, y, lvl) in ((7, 12, 4), (6, 12, 3), (6, 13, 4), (6, 14, 3)):
        c.put(x, y, GEM["red"], "tip", lvl)
    c.put(7, 11, gold, "metal", 6)
    c.put(8, 11, gold, "metal", 3)
    c.put(7, 6, gold, "metal", 4)
    c.put(8, 6, gold, "metal", 3)
    return c.image(prefer=("metal", "tip", "needle"))


def rose_bracelet() -> Image.Image:
    """Rosenreif der Königin: Rotgold mit Dornen, vorn eine aufgeblühte rote Rose mit zwei Blättern."""
    c = Canvas()
    metal = METAL["rose_gold"]
    bangle(c, metal, rx=5.0, ry=6.8)
    thorn = GEM["thorn"]
    for (x, y, lvl) in ((2, 1, 3), (7, 0, 3), (12, 4, 2), (13, 9, 2), (12, 13, 2), (7, 15, 2), (3, 15, 2), (1, 12, 3)):
        c.put(x, y, thorn, "thorn", lvl)
    # die Rose: Blütenblätter in einer Spirale (von oben gesehen), unten zwei Blätter
    grid = ["_454_",
            "42533",
            "54124",
            "32343",
            "_323_"]
    for j, row in enumerate(grid):
        for i, ch in enumerate(row):
            if ch != "_":
                c.put(1 + i, 6 + j, GEM["rose"], "rose", int(ch))
    for (x, y, lvl) in ((0, 11, 3), (1, 11, 4), (2, 11, 2), (4, 11, 2), (5, 11, 4), (6, 11, 3)):
        c.put(x, y, thorn, "leaf", lvl)
    return c.image(prefer=("rose", "leaf", "thorn"))


RELICS = {
    "jailer_bracelet": jailer_bracelet,
    "chorus_ring": chorus_ring,
    "archivist_amulet": archivist_amulet,
    "beacon_ring": beacon_ring,
    "chain_belt": chain_belt,
    "captain_amulet": captain_amulet,
    "rose_bracelet": rose_bracelet,
}


# ------------------------------------------------------------------------------------------------ leere Plätze

SLOT_COLOR = (85, 85, 85, 255)


def slot_icon(mask: Mask) -> Image.Image:
    img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    for (x, y) in mask:
        img.putpixel((x, y), SLOT_COLOR)
    return img


def outline_of(mask: Mask) -> Mask:
    return border(mask)


def slot_icons() -> dict[str, Image.Image]:
    back = st.polygon([(3.5, 3.0), (12.5, 3.0), (13.5, 5.0), (13.5, 14.5), (2.5, 14.5), (2.5, 5.0)])
    back_lines = outline_of(back) | {(x, 8) for x in range(3, 13)} | {(x, 11) for x in range(5, 11)} | {(5, 12), (10, 12), (5, 13), (10, 13)} \
        | {(6, 1), (7, 1), (8, 1), (9, 1), (5, 2), (10, 2)}
    necklace = set()
    for (x, y) in ((2, 1), (2, 2), (3, 3), (3, 4), (4, 5), (5, 6), (6, 7), (13, 1), (13, 2), (12, 3), (12, 4), (11, 5), (10, 6), (9, 7)):
        necklace.add((x, y))
    gem = ell(7.5, 11.0, 3.0, 3.0)
    necklace |= outline_of(gem) | {(7, 8), (8, 8)}
    ring_mask = ell(7.5, 10.0, 5.5, 4.2)
    ring_hole = ell(7.5, 9.2, 3.4, 2.2)
    ring_lines = outline_of(ring_mask) | outline_of(ring_hole) | outline_of(ell(7.5, 3.6, 2.2, 2.2))
    ring_lines -= {p for p in outline_of(ring_mask) if ell(7.5, 3.6, 2.2, 2.2).__contains__(p)}
    brace = outline_of(ell(7.5, 8.0, 5.6, 7.5)) | outline_of(ell(8.4, 8.0, 3.0, 5.3)) | outline_of(ell(3.0, 8.0, 1.9, 1.9))
    belt_outer = ell(7.5, 8.6, 7.45, 4.6)
    belt_lines = outline_of(belt_outer) | outline_of(ell(7.5, 7.6, 4.75, 2.4))
    buckle = {(x, y) for x in range(4, 10) for y in range(9, 15)}
    belt_lines -= buckle
    belt_lines |= outline_of(buckle) | outline_of({(x, y) for x in range(6, 8) for y in range(11, 13)})
    return {
        "accessory_back": slot_icon(back_lines),
        "accessory_necklace": slot_icon(necklace),
        "accessory_ring": slot_icon(ring_lines),
        "accessory_bracelet": slot_icon(brace),
        "accessory_belt": slot_icon(belt_lines),
    }


# ------------------------------------------------------------------------------------------------ Ausgabe

def items() -> dict[str, Image.Image]:
    out: dict[str, Image.Image] = {}
    for name, (metal, gem, cut) in RINGS.items():
        out[name] = ring(METAL[metal], GEM[gem], cut)
    for name, (kind, metal, gem) in AMULETS.items():
        out[name] = pendant(kind, METAL[metal], GEM[gem])
    for name, kind in BRACELETS.items():
        out[name] = bracelet(kind)
    for name, (leather, metal, emblem, mark) in BELTS.items():
        out[name] = belt(LEATHER[leather], METAL[metal], GEM[emblem], mark)
    for name, make in RELICS.items():
        out[name] = make()
    return out


def straps() -> Image.Image:
    """
    Die Schulterriemen des getragenen Rucksacks (32 × 16, Würfel-Abwicklung wie in BackpackLayer): vorn zwei Riemen über der
    Brust mit einer kleinen Schnalle, oben über den Schultern nach hinten. Farben wie die Riemen des Rucksacks.
    """
    import backpack_textures as bt
    strap = bt.STRAP
    iron = METAL["iron"]
    img = Image.new("RGBA", (32, 16), (0, 0, 0, 0))

    def face(u: int, v: int, w: int, h: int, lit: bool) -> None:
        for y in range(v, v + h):
            for x in range(u, u + w):
                lvl = 3
                if w >= 2 and x == u:
                    lvl = 4 if lit else 3
                elif w >= 2 and x == u + w - 1:
                    lvl = 2
                img.putpixel((x, y), strap[lvl + (1 if lit and h <= 2 else 0)])

    # Riemen vorn: Würfel 2 × 8 × 1 ab (0, 0)
    face(1, 0, 2, 1, True)      # oben
    face(3, 0, 2, 1, False)     # unten
    face(0, 1, 1, 8, False)     # Seite
    face(1, 1, 2, 8, True)      # vorn (zum Betrachter)
    face(3, 1, 1, 8, False)     # Seite
    face(4, 1, 2, 8, False)     # hinten (am Körper)
    # die Schnalle vorn auf Brusthöhe
    for (x, y, lvl) in ((1, 6, 5), (2, 6, 4), (1, 7, 3), (2, 7, 2)):
        img.putpixel((x, y), iron[lvl])
    # Riemen über der Schulter: Würfel 2 × 1 × 6 ab (0, 9)
    face(6, 9, 2, 6, True)      # oben
    face(8, 9, 2, 6, False)     # unten
    face(0, 15, 6, 1, False)    # Seite
    face(6, 15, 2, 1, True)     # vorn
    face(8, 15, 6, 1, False)    # Seite
    face(14, 15, 2, 1, False)   # hinten
    return img


def build(put: Callable[[str, Image.Image], None]) -> None:
    for name, img in items().items():
        put(f"item/{name}", img)
    for name, img in slot_icons().items():
        put(f"gui/sprites/container/slot/{name}", img)
    put("entity/backpack_straps", straps())


def main() -> None:
    root = Path(__file__).resolve().parent.parent / "src" / "main" / "resources" / "assets" / "kingdomsatwar" / "textures"
    images: dict[str, Image.Image] = {}
    build(lambda key, img: images.__setitem__(key, img))
    if "--dry" not in sys.argv:
        for key, img in images.items():
            target = root / f"{key}.png"
            target.parent.mkdir(parents=True, exist_ok=True)
            img.save(target)
        print(f"{len(images)} Bilder geschrieben")
    if "--preview" in sys.argv:
        out = Path(sys.argv[sys.argv.index("--preview") + 1])
        keys = list(images)
        cols = 8
        zoom = 8
        cell = N * zoom + 8
        rows = (len(keys) + cols - 1) // cols
        sheet = Image.new("RGBA", (cols * cell * 2, rows * cell), (0, 0, 0, 255))
        for i, key in enumerate(keys):
            img = images[key].resize((N * zoom, N * zoom), Image.NEAREST)
            x = (i % cols) * cell * 2
            y = (i // cols) * cell
            light = Image.new("RGBA", (cell, cell), (139, 139, 139, 255))
            dark = Image.new("RGBA", (cell, cell), (24, 22, 34, 255))
            light.alpha_composite(img, (4, 4))
            dark.alpha_composite(img, (4, 4))
            sheet.alpha_composite(light, (x, y))
            sheet.alpha_composite(dark, (x + cell, y))
        sheet.save(out)
        print("Vorschau:", out)


if __name__ == "__main__":
    main()
