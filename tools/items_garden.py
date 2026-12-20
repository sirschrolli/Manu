#!/usr/bin/env python3
"""
Noch mehr Essen (1.0 Beta 10): die vierzehn neuen Pflanzen der Welten im Vanilla-Stil (siehe tools/item_style.py) – je Welt
zwei: Erdbeeren und Minze (Oberwelt), Feuerfeigen und Aschenlauch (Nether), Sternanis und Perlzwiebeln (End und Leere),
Mondkürbis und Schattenpflaumen (Schattenwelt), Feenmandeln und Zuckerpilze (Feenreich), Meersalat und Meerspargel (Urmeer),
Wirrwurz und Glimmbirnen (Abgrund).

Gegenstände: gewölbte Formen über Masken (st.shaded), Zeichnung darüber, Umriss in der dunkelsten Stufe des Materials.
Pflanzen (vier Stufen, im Kreuz gerendert): wie die Pflanzen von Minecraft ohne Umriss, feste Tonleitern, gesäter Zufall.

Aufruf:  python3 tools/items_garden.py [vorschau.png]      Vorschau (Gegenstände und Stufen, achtfach vergrößert)
         python3 tools/write_textures.py items_garden       schreibt die Bilder ins Projekt
"""
from __future__ import annotations

import math
import random
import sys
from typing import Callable

from PIL import Image

import item_style as st
from items_cuisine import render

N = 16
Pts = set[tuple[int, int]]

# =============================================================================
# Tonleitern der Gegenstände
# =============================================================================

STRAWBERRY = st.ramp("#e0303a", dark=0.24, light=0.95, cool=345, warm=30, chroma_light=0.6)
SEED = st.ramp("#f2d24a", dark=0.42, light=1.0, cool=60, warm=95)
LEAF = st.ramp("#4c9a34", dark=0.2, light=0.88, cool=170, warm=110, chroma_light=0.7)
MINT = st.ramp("#4cbc62", dark=0.22, light=0.96, cool=175, warm=125, chroma_light=0.6)
STEM = st.ramp("#6a4a2a", dark=0.18, light=0.8, cool=30, warm=70)
FIG = st.ramp("#5c2048", dark=0.14, light=0.64, cool=295, hue_dark=10, warm=10, chroma_light=0.7)
FIG_FLESH = st.ramp("#f0503a", dark=0.34, light=1.0, cool=350, warm=65, hue_light=30, chroma_light=0.6)
FIG_PITH = st.ramp("#f4dcb8", dark=0.5, light=1.0, cool=40, warm=80, chroma_light=0.4)
LEEK_WHITE = st.ramp("#dfe2d6", dark=0.48, light=1.0, cool=200, warm=100, chroma_light=0.3)
LEEK = st.ramp("#6e8c70", dark=0.22, light=0.92, cool=210, warm=120, chroma_light=0.5)
ROOT_HAIR = st.ramp("#c8b48a", dark=0.42, light=0.96, cool=40, warm=80)
ANISE = st.ramp("#8a3c1a", dark=0.15, light=0.82, cool=15, hue_dark=10, warm=55, chroma_light=0.65)
ANISE_SEED = st.ramp("#e6b24a", dark=0.42, light=1.0, cool=45, warm=95, chroma_light=0.5)
PEARL = st.fixed("#625e8a", "#827ea6", "#a29ec2", "#c2bfda", "#dcdaec", "#f0eff7", "#ffffff")
PEARL_SHEEN = st.ramp("#5ad6c0", dark=0.4, light=1.0, cool=200, warm=160, chroma_light=0.4)
SPROUT = st.ramp("#6cbc4a", dark=0.26, light=0.94, cool=160, warm=110)
MOON = st.ramp("#c6d0f2", dark=0.36, light=1.0, cool=255, warm=220, chroma_light=0.35)
MOON_STEM = st.ramp("#5e7a6a", dark=0.2, light=0.86, cool=220, warm=140)
PLUM = st.ramp("#4c2a72", dark=0.12, light=0.78, cool=285, hue_dark=8, warm=300, chroma_light=0.5)
PLUM_BLOOM = st.fixed("#4e4a86", "#5c5894", "#6a68a4", "#7a7ab4", "#8c8ec4", "#a0a4d4", "#b8bee4")
PLUM_LEAF = st.ramp("#527a56", dark=0.18, light=0.84, cool=200, warm=130)
ALMOND = st.ramp("#c48a54", dark=0.28, light=0.95, cool=30, hue_dark=10, warm=80, chroma_light=0.55)
BLOSSOM = st.ramp("#f6b2d2", dark=0.44, light=1.0, cool=330, warm=350, chroma_light=0.4)
POLLEN = st.ramp("#f6d24a", dark=0.42, light=1.0, cool=60, warm=95)
CAP = st.ramp("#ee6ca8", dark=0.28, light=0.97, cool=330, hue_dark=10, warm=355, chroma_light=0.5)
CAP_STEM = st.ramp("#efe4d6", dark=0.5, light=1.0, cool=40, warm=80, chroma_light=0.35)
DOT = st.fixed("#c8c0cc", "#d8d2dc", "#e6e2ea", "#f2eff4", "#faf8fb", "#fefdfe", "#ffffff")
SEA_LETTUCE = st.ramp("#4cc874", dark=0.24, light=0.97, cool=175, warm=120, chroma_light=0.55)
SAMPHIRE = st.ramp("#5aa444", dark=0.22, light=0.93, cool=160, warm=110, chroma_light=0.6)
SAMPHIRE_TIP = st.ramp("#b8584a", dark=0.26, light=0.9, cool=350, warm=30, chroma_light=0.6)
TWINE = st.ramp("#b08a54", dark=0.28, light=0.92, cool=30, warm=80)
TANGLE = st.ramp("#8a527a", dark=0.16, light=0.86, cool=300, hue_dark=12, warm=30, chroma_light=0.6)
TANGLE_LEAF = st.ramp("#3e6a4a", dark=0.16, light=0.84, cool=200, warm=130)
PEAR = st.ramp("#ecd23e", dark=0.36, light=1.0, cool=70, hue_dark=12, warm=100, chroma_light=0.4)
PEAR_LEAF = st.ramp("#3a7a5a", dark=0.18, light=0.86, cool=200, warm=130)


# =============================================================================
# Hilfen für die Gegenstände
# =============================================================================

def mask_of(fn: Callable[[float, float], bool]) -> Pts:
    """Alle Pixel, deren Mitte {@code fn} erfüllt."""
    return {(x, y) for y in range(N) for x in range(N) if fn(x + 0.5, y + 0.5)}


def shade(s: st.Spr, mask: Pts, slot: str, cuts=(-0.1, 0.3, 0.65, 0.9), radius: float = 2.0, grain: float = 0.0, seed: int = 0,
          low: int = 2) -> None:
    """Eine gewölbte Form (Licht von links oben) über das Sprite legen."""
    s.over(st.shaded(mask, slot, cuts=cuts, low=low, radius=radius, grain=grain, seed=seed))


def ball(s: st.Spr, cx: float, cy: float, r: float, slot: str, ry: float | None = None) -> Pts:
    m = st.ellipse(cx, cy, r, r if ry is None else ry)
    shade(s, m, slot, cuts=(-0.15, 0.3, 0.7, 0.92), radius=max(1.2, r))
    return m


def blade(bx: float, by: float, angle: float, length: float, width: float, power: float = 0.7, base: float = 0.0,
          skew: float = 1.0) -> Pts:
    """
    Ein Blatt (oder eine Mandel): von der Basis ({@code bx}, {@code by}) in Richtung {@code angle} (Grad, 0 = rechts, 90 = oben),
    in der Mitte {@code width} breit, an beiden Enden spitz ({@code base} > 0: die Basis bleibt so breit; {@code skew} < 1: die
    breiteste Stelle rückt zur Basis, die Spitze wird länger).
    """
    a = math.radians(angle)
    dx, dy = math.cos(a), -math.sin(a)
    nx, ny = -dy, dx

    def inside(px: float, py: float) -> bool:
        vx, vy = px - bx, py - by
        u = vx * dx + vy * dy
        w = vx * nx + vy * ny
        if u < 0 or u > length:
            return False
        half = width * max(base, math.sin(math.pi * (u / length) ** skew)) ** power
        return abs(w) <= half
    return mask_of(inside)


def behind(s: st.Spr, back: Pts, front: Pts) -> None:
    """Wo das hintere Stück an das vordere stößt, wird es dunkel – so bleiben zwei Früchte zwei Früchte."""
    for x, y in back - front:
        if any((x + dx, y + dy) in front for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1))):
            p = s.get(x, y)
            if p:
                s.set(x, y, (p[0], 1))


def axis_side(bx: float, by: float, angle: float, x: int, y: int) -> float:
    """Wie weit ein Pixel quer zur Achse liegt (positiv: rechts der Blickrichtung)."""
    a = math.radians(angle)
    dx, dy = math.cos(a), -math.sin(a)
    vx, vy = x + 0.5 - bx, y + 0.5 - by
    return vx * -dy + vy * dx


def put(s: st.Spr, pts, px: st.Px) -> None:
    for x, y in pts:
        if 0 <= x < N and 0 <= y < N:
            s.set(x, y, px)


# =============================================================================
# Oberwelt: Erdbeeren und Minze
# =============================================================================

def _berry_mask(cx: float, top: float, w: float, h: float) -> Pts:
    def inside(px: float, py: float) -> bool:
        t = (py - top) / h
        if t < 0 or t > 1:
            return False
        f = 0.6 + 0.4 * math.sin(t / 0.3 * math.pi / 2) if t < 0.3 else 1.0 - ((t - 0.3) / 0.7) ** 1.5 * 0.86
        return abs(px - cx) <= w * f
    return mask_of(inside)


def _seeds(s: st.Spr, m: Pts, top: float, seed: int) -> None:
    for x, y in sorted(m):
        inner = all((x + dx, y + dy) in m for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)))
        if inner and (x + 2 * y + seed) % 4 == 0 and y > top + 1.5:
            lvl = s.get(x, y)[1]
            s.set(x, y, ("Y", 5 if lvl >= 4 else 3))


def strawberries() -> st.Spr:
    """Eine große Erdbeere vorn, eine kleine dahinter: rot, gelbe Samen, ein grüner Kelch obenauf."""
    s = st.Spr()
    back = _berry_mask(12.0, 3.0, 2.5, 5.4)
    shade(s, back, "A", cuts=(-0.1, 0.28, 0.6, 0.88), radius=1.8)
    _seeds(s, back, 3.0, 1)
    for dx, dy, lvl in ((-1, 0, 4), (0, 0, 3), (1, 0, 4), (0, -1, 4), (1, -2, 3)):
        s.set(12 + dx, 3 + dy, ("G", lvl))
    front = _berry_mask(6.9, 4.6, 5.0, 10.2)
    shade(s, front, "A", cuts=(-0.1, 0.28, 0.6, 0.88), radius=2.6)
    _seeds(s, front, 4.6, 2)
    behind(s, back, front)
    for dx, dy, lvl in ((-3, 0, 4), (-2, 0, 5), (-1, 0, 3), (0, 0, 4), (1, 0, 5), (2, 0, 3), (3, 0, 4), (-4, 1, 3), (4, 1, 2),
                        (-2, 1, 3), (2, 1, 2), (-2, -1, 4), (-1, -1, 5), (0, -1, 4), (1, -1, 4), (2, -1, 3), (0, -2, 4), (1, -3, 3)):
        s.set(6 + dx, 4 + dy, ("G", lvl))
    return s


def mint() -> st.Spr:
    """Ein Minzzweig: ein Stängel, drei Blattpaare (unten groß, oben klein) mit dunkler Mittelrippe, obenauf ein Blattschopf."""
    s = st.Spr()
    for y in range(4, 15):
        s.set(7 if y > 12 else 8, y, ("B", 3))
    s.set(6, 15, ("B", 2))
    for by, length, width, spread in ((12.2, 5.2, 1.6, 26), (8.0, 4.4, 1.4, 32), (4.6, 3.2, 1.1, 40)):
        for angle in (180 - spread, spread):
            m = blade(8.5, by, angle, length, width, power=0.6, skew=0.8)
            shade(s, m, "A", cuts=(-0.1, 0.3, 0.62, 0.9), radius=1.2)
            for x, y in m:
                if abs(axis_side(8.5, by, angle, x, y)) < 0.45:
                    s.set(x, y, ("A", 3))
    for x, y, lvl in ((8, 2, 5), (7, 3, 4), (9, 3, 5), (8, 3, 3), (8, 1, 4)):
        s.set(x, y, ("A", lvl))
    return s


# =============================================================================
# Nether: Feuerfeigen und Aschenlauch
# =============================================================================

def _fig_mask(cx: float, cy: float, r: float, neck: float) -> Pts:
    def inside(px: float, py: float) -> bool:
        if py >= cy:
            return ((px - cx) / r) ** 2 + ((py - cy) / (r * 0.92)) ** 2 <= 1.0
        t = (cy - py) / (r + neck)
        if t > 1:
            return False
        half = r * (1.0 - t ** 1.5 * 0.8)
        return abs(px - cx) <= half
    return mask_of(inside)


def fire_figs() -> st.Spr:
    """Eine ganze Feuerfeige (rechts, tiefrot mit Stiel) und eine halbe (links): innen glühend orange, voller Kerne."""
    s = st.Spr()
    whole = _fig_mask(10.4, 9.4, 4.0, 2.4)
    shade(s, whole, "A", cuts=(-0.1, 0.3, 0.62, 0.9), radius=2.4)
    put(s, ((10, 2), (11, 1)), ("S", 3))
    s.set(10, 3, ("S", 4))
    # Glutadern unten an der ganzen Feige
    put(s, ((9, 12), (12, 11), (11, 13)), ("F", 3))
    # die halbe Feige: außen die dunkle Haut, dann ein heller Saum, innen das glühende Fruchtfleisch voller Kerne
    half = _fig_mask(5.2, 10.6, 3.9, 1.8)
    for x, y in half:
        s.set(x, y, ("A", 2))
    pith = _fig_mask(5.2, 10.65, 3.15, 1.4)
    for x, y in pith:
        s.set(x, y, ("P", 5 if x < 5 else 4))
    inner = _fig_mask(5.2, 10.8, 2.6, 1.0)
    for x, y in inner:
        d = math.hypot(x + 0.5 - 5.2, y + 0.5 - 11.0)
        s.set(x, y, ("F", 5 if d < 0.9 else 4 if d < 1.7 else 3))
    for x, y in ((4, 9), (6, 10), (3, 11), (6, 12), (4, 13), (5, 8), (7, 11)):
        if (x, y) in inner:
            s.set(x, y, ("F", 1))
    behind(s, whole, half)
    return s


def ash_leek() -> st.Spr:
    """Eine Stange Aschenlauch, schräg: unten der helle Schaft mit Wurzelhaaren, oben fächern die aschgrünen Blätter auf."""
    s = st.Spr()
    ax, ay, bx, by = 3.6, 13.4, 8.8, 7.4
    length = math.hypot(bx - ax, by - ay)
    ux, uy = (bx - ax) / length, (by - ay) / length
    for y in range(N):
        for x in range(N):
            vx, vy = x + 0.5 - ax, y + 0.5 - ay
            t = (vx * ux + vy * uy) / length
            d = vx * -uy + vy * ux
            if -0.05 <= t <= 1.05 and abs(d) <= 1.55:
                slot = "W" if t < 0.62 else "L"
                lvl = 6 if d < -0.7 else 5 if d < 0.2 else 4 if d < 0.9 else 3
                s.set(x, y, (slot, lvl - (1 if slot == "L" else 0)))
    for angle, ln, w in ((74, 7.2, 1.3), (48, 7.0, 1.3), (26, 6.4, 1.2)):
        m = blade(8.0, 8.4, angle, ln, w, power=0.45)
        shade(s, m, "L", cuts=(-0.1, 0.3, 0.62, 0.9), radius=1.0)
    put(s, ((2, 14), (1, 15), (3, 15), (2, 15)), ("R", 4))
    s.set(1, 14, ("R", 3))
    # Asche auf den Blättern
    for x, y in ((11, 4), (12, 7), (9, 3)):
        if s.get(x, y):
            s.set(x, y, ("W", 6))
    return s


# =============================================================================
# End und Leere: Sternanis und Perlzwiebeln
# =============================================================================

def star_anise() -> st.Spr:
    """Ein Sternanis: acht bootförmige, rostbraune Hülsen im Stern, jede oben aufgesprungen mit einem glänzenden Samen."""
    s = st.Spr()
    cx, cy = 8.0, 8.0
    for k in range(8):
        angle = 90 + k * 45
        a = math.radians(angle)
        pod = blade(cx + math.cos(a) * 0.8, cy - math.sin(a) * 0.8, angle, 6.6, 1.2, power=0.55)
        shade(s, pod, "A", cuts=(-0.1, 0.3, 0.62, 0.88), radius=1.0)
        x, y = int(cx + math.cos(a) * 3.6), int(cy - math.sin(a) * 3.6)
        s.set(x, y, ("S", 5 if math.cos(a) - math.sin(a) < 0.2 else 3))
    for x, y, lvl in ((7, 7, 2), (8, 7, 3), (7, 8, 1), (8, 8, 2)):
        s.set(x, y, ("A", lvl))
    return s


def pearl_onions() -> st.Spr:
    """Drei Perlzwiebeln: weiß mit lila Schimmer, oben spitz, unten Wurzelhaare; auf der hinteren ein grüner Trieb."""
    s = st.Spr()
    previous: Pts = set()
    for cx, cy, r, sprout in ((8.4, 6.4, 3.1, True), (4.9, 10.8, 3.3, False), (11.3, 11.2, 3.1, False)):
        m = st.ellipse(cx, cy, r, r * 0.92)
        shade(s, m, "A", cuts=(0.0, 0.35, 0.68, 0.92), radius=max(1.2, r))
        # die Häute: zwei feine, gebogene Linien längs
        for x, y in m:
            u = (x + 0.5 - cx) / (r * math.sqrt(max(0.05, 1 - ((y + 0.5 - cy) / r) ** 2)))
            if abs(abs(u) - 0.55) < 0.14:
                p = s.get(x, y)
                s.set(x, y, ("A", max(1, p[1] - 1)))
        top = min(y for x, y in m)
        c = int(cx)
        s.set(c, top - 1, ("A", 4))
        if sprout:
            put(s, ((c, top - 2), (c + 1, top - 3)), ("G", 4))
            s.set(c + 1, top - 4, ("G", 5))
        if previous:
            behind(s, previous, m)
        previous |= m
    return s


# =============================================================================
# Schattenwelt: Mondkürbis und Schattenpflaumen
# =============================================================================

def moon_squash() -> st.Spr:
    """Ein Mondkürbis: rund, bleich wie der Mond, mit Rippen; obenauf ein grauer Stiel mit Ranke."""
    s = st.Spr()
    cx, cy, rx, ry = 8.0, 9.4, 6.8, 5.4
    body = st.ellipse(cx, cy, rx, ry)
    shade(s, body, "A", cuts=(-0.2, 0.25, 0.6, 0.86), radius=3.2)
    for x, y in body:
        v = (y + 0.5 - cy) / ry
        u = (x + 0.5 - cx) / (rx * math.sqrt(max(0.05, 1 - v * v)))
        if any(abs(u - rib) < 0.12 for rib in (-0.62, -0.2, 0.2, 0.62)):
            p = s.get(x, y)
            s.set(x, y, ("A", max(1, p[1] - 2)))
    put(s, ((8, 3), (8, 4), (7, 3)), ("S", 3))
    put(s, ((9, 2), (8, 2)), ("S", 4))
    put(s, ((10, 2), (11, 3), (11, 4)), ("S", 5))
    return s


def shadow_plums() -> st.Spr:
    """Zwei Schattenpflaumen: fast schwarz-violett mit bläulichem Reif, eine Naht; oben Stiel und ein Blatt."""
    s = st.Spr()
    masks = []
    for cx, cy, rx, ry in ((11.2, 9.0, 3.4, 3.8), (5.2, 10.4, 3.8, 4.1)):
        m = st.ellipse(cx, cy, rx, ry)
        shade(s, m, "A", cuts=(-0.1, 0.3, 0.65, 0.9), radius=2.4)
        # Reif: nur die hellsten Stellen bläulich
        for x, y in m:
            p = s.get(x, y)
            if p and p[0] == "A" and p[1] >= 6:
                s.set(x, y, ("B", 5))
        for k in range(5):
            x, y = int(cx + 1.3 - k * 0.2), int(cy - ry + 1.2 + k * 1.3)
            if (x, y) in m:
                s.set(x, y, ("A", 2))
        masks.append(m)
    behind(s, masks[0], masks[1])
    put(s, ((11, 5), (11, 4), (12, 3)), ("S", 3))
    leaf = blade(12.2, 3.6, 20, 3.4, 1.3)
    shade(s, leaf, "L", radius=1.0)
    return s


# =============================================================================
# Feenreich: Feenmandeln und Zuckerpilze
# =============================================================================

def _almond_mask(cx: float, cy: float, angle: float, a: float, b: float) -> Pts:
    """Eine Mandel: ein Ei um ({@code cx}, {@code cy}), zur Spitze (Richtung {@code angle}) schmaler, hinten rund."""
    rad = math.radians(angle)
    dx, dy = math.cos(rad), -math.sin(rad)

    def inside(px: float, py: float) -> bool:
        vx, vy = px - cx, py - cy
        u = (vx * dx + vy * dy) / a
        w = vx * -dy + vy * dx
        width = b * (1.0 - 0.38 * u) if u > -1 else b
        return u * u + (w / max(0.1, width)) ** 2 <= 1.0
    return mask_of(inside)


def fae_almonds() -> st.Spr:
    """Drei Feenmandeln (spitz, warm braun, längs gefurcht) und eine rosa Mandelblüte."""
    s = st.Spr()
    previous: Pts = set()
    for cx, cy, angle in ((4.8, 5.8, 72), (10.8, 7.2, 52), (6.6, 11.4, 32)):
        m = _almond_mask(cx, cy, angle, 3.5, 1.9)
        shade(s, m, "A", cuts=(-0.1, 0.3, 0.6, 0.88), radius=1.6, grain=0.1, seed=int(cx * 10))
        for x, y in m:
            if 0.5 < abs(axis_side(cx, cy, angle, x, y)) < 1.0 and (x + y) % 2 == 0:
                p = s.get(x, y)
                s.set(x, y, ("A", max(1, p[1] - 1)))
        if previous:
            behind(s, previous, m)
        previous |= m
    for x, y, lvl in ((12, 12, 6), (11, 13, 5), (13, 13, 4), (11, 14, 4), (13, 14, 3)):
        s.set(x, y, ("B", lvl))
    s.set(12, 13, ("Y", 5))
    return s


def sugar_caps() -> st.Spr:
    """Zwei Zuckerpilze: rosa Hüte mit weißen Tupfen, cremige Stiele, darunter helle Lamellen."""
    s = st.Spr()
    for cx, cy, rx, ry, stem_w, stem_h, dots in ((11.6, 9.6, 3.1, 2.6, 1, 4, ((11, 8), (13, 9))),
                                                   (6.6, 7.4, 5.6, 4.4, 2, 6, ((5, 4), (8, 5), (3, 6), (6, 7), (10, 7), (9, 3)))):
        cap = {(x, y) for x, y in st.ellipse(cx, cy, rx, ry) if y + 0.5 <= cy + 0.4}
        stem = {(x, y) for x in range(int(cx) - stem_w + (0 if stem_w > 1 else 1), int(cx) + stem_w + (0 if stem_w > 1 else 0))
                for y in range(int(cy) + 1, int(cy) + 1 + stem_h)}
        shade(s, stem, "C", cuts=(-0.2, 0.2, 0.6, 0.9), radius=1.0)
        shade(s, cap, "A", cuts=(-0.1, 0.25, 0.6, 0.88), radius=2.2)
        rim_y = max(y for x, y in cap)
        for x, y in cap:
            if y == rim_y:
                s.set(x, y, ("C", 3 if x > cx else 4))
        for x, y in dots:
            if (x, y) in cap:
                s.set(x, y, ("D", 6))
    return s


# =============================================================================
# Urmeer: Meersalat und Meerspargel
# =============================================================================

def sea_lettuce() -> st.Spr:
    """Ein Blatt Meersalat: dünn, gewellt, hellgrün und durchscheinend, mit ein paar Löchern; unten der kurze Stiel."""
    s = st.Spr()
    cx, cy = 8.4, 7.6

    def inside(px: float, py: float) -> bool:
        dx, dy = px - cx, py - cy
        th = math.atan2(dy, dx)
        r = 5.6 + 0.9 * math.sin(5 * th) + 0.5 * math.sin(9 * th + 1.3)
        return math.hypot(dx * 0.95, dy * 1.08) <= r and py < 14
    sheet = mask_of(inside)
    shade(s, sheet, "A", cuts=(-0.2, 0.2, 0.55, 0.85), radius=2.6, grain=0.25, seed=17)
    for x, y in ((6, 6), (10, 9), (9, 4)):
        s.set(x, y, None)
    for x, y in ((7, 9), (11, 6), (5, 10)):
        if s.get(x, y):
            s.set(x, y, ("A", 6))
    put(s, ((5, 13), (4, 14), (4, 15)), ("A", 2))
    return s


def sea_asparagus() -> st.Spr:
    """Ein Bund Meerspargel: vier gegliederte, saftig grüne Stängel (zwei Pixel dick), die Spitzen rötlich, unten mit Bast gebunden."""
    s = st.Spr()
    stems = (((6, 15), (2, 2)), ((7, 15), (6, 1)), ((8, 15), (10, 1)), ((8, 15), (14, 3)))
    for (x0, y0), (x1, y1) in stems:
        line = st.line(x0, y0, x1, y1)
        for k, (x, y) in enumerate(line):
            joint = k % 3 == 2
            if k == len(line) - 1:
                s.set(x, y, ("T", 5))
            else:
                s.set(x, y, ("A", 3 if joint else 5))
                if not s.get(x + 1, y) or s.get(x + 1, y)[0] != "A":
                    s.set(x + 1, y, ("A", 2 if joint else 4))
        # ein kurzer Seitentrieb in der Mitte
        mx, my = line[len(line) // 2]
        side = 1 if x1 >= x0 + 2 else -1
        s.set(mx + (2 if side > 0 else -1), my - 1, ("A", 5))
    for x in range(5, 11):
        s.set(x, 12, ("W", 5 if x < 8 else 4))
        s.set(x, 13, ("W", 3))
    return s


# =============================================================================
# Abgrund: Wirrwurz und Glimmbirnen
# =============================================================================

def tangleroot() -> st.Spr:
    """Eine Wirrwurz: eine gedrehte, violettbraune Wurzel mit schrägen Wülsten wie ein Korkenzieher, oben drei dunkle Blätter."""
    s = st.Spr()
    root: dict[tuple[int, int], float] = {}
    steps = 80
    for i in range(steps + 1):
        t = i / steps
        x = 7.6 + 1.6 * math.sin(t * 2.2 * math.pi) + t * 0.6
        y = 5.0 + t * 10.2
        r = 2.6 - t * 2.0
        for px in range(N):
            for py in range(N):
                if math.hypot(px + 0.5 - x, py + 0.5 - y) <= r and (px, py) not in root:
                    root[(px, py)] = t
    shade(s, set(root), "A", cuts=(-0.1, 0.3, 0.62, 0.88), radius=1.6)
    # schräge Wülste: helle und dunkle Bänder quer über die Wurzel, wie gedreht
    for (x, y), t in root.items():
        band = (t * 6.5 + (x - 7.6) * 0.18) % 1.0
        p = s.get(x, y)
        if band < 0.3:
            s.set(x, y, ("A", min(6, p[1] + 1)))
        elif band > 0.72:
            s.set(x, y, ("A", max(1, p[1] - 2)))
    for bx, by, angle in ((7.2, 4.6, 136), (8.0, 4.4, 92), (8.8, 4.8, 46)):
        shade(s, blade(bx, by, angle, 4.4, 1.4, power=0.6), "L", radius=1.0)
    return s


def _pear_mask(cx: float, cy: float, scale: float = 1.0) -> Pts:
    low = st.ellipse(cx, cy + 1.6 * scale, 3.5 * scale, 3.3 * scale)
    high = st.ellipse(cx + 0.3, cy - 2.0 * scale, 2.1 * scale, 2.4 * scale)
    neck = mask_of(lambda px, py: cy - 1.2 * scale <= py <= cy + 0.6 * scale and abs(px - cx - 0.15) <= 2.5 * scale)
    return low | high | neck


def glow_pears() -> st.Spr:
    """Zwei Glimmbirnen: leuchtend gelb, oben schlank, unten rund; braune Stiele, an der hinteren ein Blatt."""
    s = st.Spr()
    for cx, cy, sc in ((10.6, 7.4, 0.92), (5.6, 9.6, 1.0)):
        m = _pear_mask(cx, cy, sc)
        shade(s, m, "A", cuts=(-0.25, 0.2, 0.55, 0.85), radius=2.4)
        top = min(y for x, y in m)
        c = int(cx + 0.3)
        put(s, ((c, top - 1), (c + 1, top - 2)), ("S", 3))
    shade(s, blade(12.0, 2.4, 20, 3.4, 1.3), "L", radius=1.0)
    for x, y in ((3, 10), (4, 9), (9, 6)):
        if s.get(x, y):
            s.set(x, y, ("A", 6))
    return s


ITEMS: dict[str, tuple[Callable[[], st.Spr], dict[str, st.Ramp], tuple[str, ...]]] = {
    "strawberries": (strawberries, {"A": STRAWBERRY, "Y": SEED, "G": LEAF}, ("A", "G")),
    "mint": (mint, {"A": MINT, "B": MINT}, ("A",)),
    "fire_figs": (fire_figs, {"A": FIG, "F": FIG_FLESH, "S": STEM, "P": FIG_PITH}, ("A",)),
    "ash_leek": (ash_leek, {"W": LEEK_WHITE, "L": LEEK, "R": ROOT_HAIR}, ("L", "W")),
    "star_anise": (star_anise, {"A": ANISE, "S": ANISE_SEED}, ("A",)),
    "pearl_onions": (pearl_onions, {"A": PEARL, "E": PEARL_SHEEN, "G": SPROUT, "R": ROOT_HAIR}, ("A",)),
    "moon_squash": (moon_squash, {"A": MOON, "S": MOON_STEM}, ("A",)),
    "shadow_plums": (shadow_plums, {"A": PLUM, "B": PLUM_BLOOM, "S": STEM, "L": PLUM_LEAF}, ("A", "B")),
    "fae_almonds": (fae_almonds, {"A": ALMOND, "B": BLOSSOM, "Y": POLLEN}, ("A",)),
    "sugar_caps": (sugar_caps, {"A": CAP, "C": CAP_STEM, "D": DOT}, ("A", "C")),
    "sea_lettuce": (sea_lettuce, {"A": SEA_LETTUCE}, ("A",)),
    "sea_asparagus": (sea_asparagus, {"A": SAMPHIRE, "T": SAMPHIRE_TIP, "W": TWINE}, ("A",)),
    "tangleroot": (tangleroot, {"A": TANGLE, "L": TANGLE_LEAF}, ("A",)),
    "glow_pears": (glow_pears, {"A": PEAR, "S": STEM, "L": PEAR_LEAF}, ("A",)),
}


# =============================================================================
# Pflanzen: Hilfen (ohne Umriss, feste Töne, gesäter Zufall)
# =============================================================================

def _new() -> Image.Image:
    return Image.new("RGBA", (N, N), (0, 0, 0, 0))


def _hex(v: str) -> tuple[int, int, int, int]:
    return st.hexc(v)


def _tones(*values: str) -> list[tuple[int, int, int, int]]:
    return [_hex(v) for v in values]


def _put(px, x: int, y: int, c) -> None:
    if 0 <= x < N and 0 <= y < N:
        px[x, y] = c


def shrub(stage: int, seed: int, leaves: list, fruit: Callable | None, spots: list[tuple[int, int]], airy: float = 0.1,
          extra: Callable | None = None, tops=(11, 6, 3, 2), halves=(3.2, 5.6, 6.8, 7.4), ripe_from: int = 2) -> Image.Image:
    """
    Ein Strauch (wie tools/items_harvest.py bush, aber mit eigener Höhe {@code tops} und Breite {@code halves} je Stufe): dichtes
    Laub bis zum Boden, oben heller; ab Stufe {@code ripe_from} Früchte an den Stellen {@code spots} (halbreif die ersten vier).
    """
    rnd = random.Random(seed * 10 + stage)
    img = _new()
    px = img.load()
    top, half = tops[stage], halves[stage]
    for y in range(top, N):
        for x in range(N):
            v = (y - top) / max(1, N - 1 - top)
            width = half * (0.55 + 0.45 * min(1.0, v * 1.8))
            if abs(x - 7.5) > width + rnd.uniform(-1.2, 0.8):
                continue
            if rnd.random() < airy and abs(x - 7.5) > width - 2:
                continue
            shade_v = 0.25 + 0.55 * (1.0 - v) + rnd.uniform(-0.28, 0.28)
            if abs(x - 7.5) > width - 1.5:
                shade_v -= 0.18
            px[x, y] = leaves[max(0, min(len(leaves) - 1, int(shade_v * len(leaves))))]
    for _ in range(4 + stage * 2):
        x, y = rnd.randrange(1, N - 1), rnd.randrange(max(0, top - 2), N - 3)
        if px[x, y][3] == 0 and any(0 <= x + dx < N and px[x + dx, y + 1][3] for dx in (-1, 0, 1)):
            px[x, y] = leaves[rnd.randrange(2, len(leaves) - 1)]
    if extra:
        extra(px, stage, rnd)
    if stage >= ripe_from and fruit:
        for bx, by in spots[: 4 if stage == 2 else len(spots)]:
            by = max(by, top + 1)
            if by + 1 < N:
                fruit(px, bx, by, stage, rnd)
    return img


def tuft(px, rnd: random.Random, x0: int, height: int, lean: float, tones: list, width: int = 1, bottom: int = 15) -> list[tuple[int, int]]:
    """Ein aufrechter Halm von unten nach oben (leicht geneigt), dunkel unten, hell oben; gibt die Pixel zurück."""
    pts = []
    for k in range(height):
        y = bottom - k
        x = int(round(x0 + lean * k))
        t = k / max(1, height - 1)
        c = tones[min(len(tones) - 1, int(1 + t * (len(tones) - 2) + rnd.uniform(-0.4, 0.4)))]
        for w in range(width):
            _put(px, x + w, y, c if w == 0 else tones[max(0, tones.index(c) - 1)])
        pts.append((x, y))
    return pts


# =============================================================================
# Die Pflanzen in ihren vier Stufen
# =============================================================================

# --- Erdbeere (Oberwelt): niedriger, grüner Strauch, weiße Blüten, rote Beeren mit gelben Samen hängen heraus ---

STRAWBERRY_LEAVES = _tones("#1e4a1e", "#28602a", "#337636", "#3f8a3e", "#4e9e46", "#64b452")
STRAWBERRY_UNRIPE = _tones("#c8d890", "#e4eeb8", "#f6f8dc")
STRAWBERRY_RIPE = _tones("#a8141e", "#e0303a", "#ff7a70")
STRAWBERRY_SEED = _hex("#ffd84a")


def _strawberry(px, x, y, stage, rnd) -> None:
    c = STRAWBERRY_RIPE if stage == 3 else STRAWBERRY_UNRIPE
    _put(px, x, y, c[1])
    _put(px, x + 1, y, c[2])
    _put(px, x, y + 1, c[0])
    _put(px, x + 1, y + 1, c[1])
    _put(px, x, y + 2, c[0])
    if stage == 3:
        _put(px, x + 1, y + 1, STRAWBERRY_SEED)


def _strawberry_blossoms(px, stage, rnd) -> None:
    if stage in (1, 2):
        for x, y in ((4, 9), (11, 8), (8, 12))[: stage + 1]:
            for dx, dy in ((0, -1), (-1, 0), (1, 0), (0, 1)):
                _put(px, x + dx, y + dy, _hex("#f8f8f0"))
            _put(px, x, y, _hex("#f6d040"))


def strawberry_bush(stage: int) -> Image.Image:
    return shrub(stage, 131, STRAWBERRY_LEAVES, _strawberry, [(3, 10), (11, 9), (7, 12), (12, 12), (2, 13), (8, 8), (5, 13)],
                 airy=0.16, extra=_strawberry_blossoms, tops=(12, 9, 6, 5), halves=(3.4, 5.8, 7.0, 7.6))


# --- Minze (Oberwelt): aufrechte Stängel mit hellgrünen Blattpaaren; reif mit lila Blütenähren ---

MINT_TONES = _tones("#1c5a2c", "#25733a", "#2e8c46", "#3aa454", "#4cbc62", "#6ad47c", "#94eaa0")
MINT_STEM = _tones("#2a5a2a", "#356a30", "#447a3a")
MINT_FLOWER = _tones("#8a6ac8", "#b294e6", "#dcc8ff")


def mint_bush(stage: int) -> Image.Image:
    rnd = random.Random(1400 + stage)
    img = _new()
    px = img.load()
    stems = {0: [(6, 4), (9, 3)], 1: [(4, 7), (8, 9), (11, 6)], 2: [(3, 10), (6, 13), (9, 12), (12, 10)],
             3: [(2, 11), (5, 14), (8, 15), (11, 13), (13, 11)]}[stage]
    for x0, h in stems:
        for k in range(h):
            _put(px, x0, 15 - k, MINT_STEM[min(2, k * 3 // max(1, h))])
        # Blattpaare alle zwei Pixel, oben kleiner und heller
        for k in range(1, h, 2):
            y = 15 - k
            t = k / max(1, h)
            size = 2 if t < 0.6 else 1
            for side in (-1, 1):
                for d in range(1, size + 1):
                    lvl = min(6, max(0, int(1 + t * 4 + (1 if side < 0 else 0) + rnd.uniform(-0.6, 0.6))))
                    _put(px, x0 + side * d, y - (1 if d == size and size > 1 else 0), MINT_TONES[lvl])
                    if size > 1 and d == 1:
                        _put(px, x0 + side * d, y + 1, MINT_TONES[max(0, lvl - 2)])
        if stage == 3 and h >= 11:
            for k in range(3):
                _put(px, x0, 15 - h - k, MINT_FLOWER[2 - min(2, k)])
                if k < 2:
                    _put(px, x0 + (1 if k % 2 == 0 else -1), 15 - h - k, MINT_FLOWER[0])
    return img


# --- Feuerfeige (Nether): dunkles, rotbraunes Laub; die Feigen tropfenförmig, reif glühend orange von unten ---

FIG_LEAVES = _tones("#241016", "#36181c", "#4c2224", "#62302c", "#7a4234", "#94583e")
FIG_UNRIPE = _tones("#4a5a2a", "#6a7a3a", "#94a45a")
FIG_RIPE = _tones("#5a1438", "#8a2a52", "#ff8a3a")


def _fig(px, x, y, stage, rnd) -> None:
    c = FIG_RIPE if stage == 3 else FIG_UNRIPE
    _put(px, x, y, c[1])
    _put(px, x - 1, y + 1, c[1])
    _put(px, x, y + 1, c[1] if stage < 3 else c[2])
    _put(px, x + 1, y + 1, c[0])
    _put(px, x, y + 2, c[0])
    _put(px, x - 1, y + 2, c[0] if stage < 3 else c[1])


def _fig_veins(px, stage, rnd) -> None:
    # glimmende Adern im Laub
    for _ in range(stage):
        x, y = rnd.randrange(3, 13), rnd.randrange(6, 15)
        if px[x, y][3]:
            px[x, y] = _hex("#c8502a")


def fire_fig_bush(stage: int) -> Image.Image:
    return shrub(stage, 151, FIG_LEAVES, _fig, [(4, 6), (11, 5), (8, 9), (3, 11), (12, 10), (7, 4), (9, 12)], airy=0.12, extra=_fig_veins)


# --- Aschenlauch (Nether): Lauchstangen mit aschgrauen Blättern; reif ein Blütenball mit Glutpunkten ---

LEEK_LEAVES = _tones("#2e3a32", "#3e4c42", "#4e6052", "#617464", "#768a78", "#8ea290", "#aab8aa")
LEEK_SHAFT = _tones("#a4a89c", "#c4c8bc", "#e0e2d8")
LEEK_FLOWER = _tones("#8a8a8a", "#b4b0aa", "#dcd8d0")
LEEK_EMBER = _hex("#ff9a3a")


def ash_leek_bush(stage: int) -> Image.Image:
    rnd = random.Random(1500 + stage)
    img = _new()
    px = img.load()
    plants = {0: [(5, 4), (10, 3)], 1: [(4, 7), (8, 8), (12, 6)], 2: [(3, 10), (7, 12), (11, 11), (14, 8)],
              3: [(2, 11), (6, 13), (10, 12), (13, 10)]}[stage]
    for x0, h in plants:
        shaft = max(1, h // 3) if stage >= 1 else 0
        for k in range(shaft):
            _put(px, x0, 15 - k, LEEK_SHAFT[2 if k < shaft - 1 else 1])
        # die Blätter fächern aus dem Schaft nach links und rechts
        for lean, ln in ((-0.45, h - shaft), (0.05, h - shaft + 1), (0.5, h - shaft - 1)):
            for k in range(max(1, ln)):
                y = 15 - shaft - k
                x = int(round(x0 + lean * k))
                t = k / max(1, ln)
                lvl = min(6, max(0, int(2 + t * 4 + (0.8 if lean < 0 else 0) + rnd.uniform(-0.5, 0.5))))
                _put(px, x, y, LEEK_LEAVES[lvl])
    if stage == 3:
        # ein hoher Blütenstiel mit einem grauen Ball, darin Glutpunkte
        for k in range(12):
            _put(px, 8, 15 - k, LEEK_LEAVES[3 + (k > 6)])
        for dx, dy in ((0, 0), (-1, 0), (1, 0), (0, -1), (0, 1), (-1, -1), (1, -1), (-1, 1), (1, 1), (0, -2), (-2, 0), (2, 0)):
            lvl = 2 if dy < 0 or dx < 0 else 1
            _put(px, 8 + dx, 2 + dy, LEEK_FLOWER[lvl])
        for dx, dy in ((-1, -1), (1, 0), (0, 1)):
            _put(px, 8 + dx, 2 + dy, LEEK_EMBER)
    return img


# --- Sternanis (Leere): blaugrünes, glänzendes Laub; die Früchte kleine Sterne, reif rostbraun mit goldenem Kern ---

ANISE_LEAVES = _tones("#0e2228", "#143036", "#1c4046", "#265258", "#32666a", "#427c7c")
ANISE_UNRIPE = _tones("#4a7a4a", "#6a9a5a", "#9ac07a")
ANISE_RIPE = _tones("#5a2410", "#9a4a22", "#ffd060")


def _anise(px, x, y, stage, rnd) -> None:
    c = ANISE_RIPE if stage == 3 else ANISE_UNRIPE
    for dx, dy in ((0, -1), (-1, 0), (1, 0), (0, 1)):
        _put(px, x + dx, y + dy, c[1])
    for dx, dy in ((-1, -1), (1, 1)):
        _put(px, x + dx, y + dy, c[0])
    _put(px, x, y, c[2])


def _anise_gloss(px, stage, rnd) -> None:
    for _ in range(2 + stage):
        x, y = rnd.randrange(2, 14), rnd.randrange(4, 14)
        if px[x, y][3]:
            px[x, y] = _hex("#6aa8a0")


def star_anise_bush(stage: int) -> Image.Image:
    return shrub(stage, 167, ANISE_LEAVES, _anise, [(4, 6), (11, 5), (8, 10), (3, 11), (12, 11), (8, 3), (6, 13)], airy=0.12,
                 extra=_anise_gloss)


# --- Perlzwiebel (End): dünne, röhrige Blätter; am Grund schimmernde, weiße Zwiebelchen ---

ONION_LEAVES = _tones("#2c4a3a", "#365a46", "#426c52", "#507e5e", "#62926c", "#7aa880")
ONION_PEARL = _tones("#a8a4c4", "#d6d4e8", "#f8f7fc", "#7ad8c6")


def pearl_onion_bush(stage: int) -> Image.Image:
    rnd = random.Random(1600 + stage)
    img = _new()
    px = img.load()
    plants = {0: [(5, 3), (10, 4)], 1: [(3, 6), (7, 7), (12, 6)], 2: [(2, 9), (6, 10), (10, 10), (13, 8)],
              3: [(2, 10), (6, 11), (10, 11), (13, 9)]}[stage]
    for x0, h in plants:
        for lean in (-0.25, 0.0, 0.3):
            tuft(px, rnd, x0, h - (1 if lean else 0), lean, ONION_LEAVES, bottom=14 if stage >= 2 else 15)
        if stage >= 2:
            # die Zwiebel am Grund: zwei breit, reif drei breit mit Schimmer
            w = 2 if stage == 2 else 3
            for dx in range(w):
                _put(px, x0 - (w // 2) + dx, 15, ONION_PEARL[1 if dx else 0])
                _put(px, x0 - (w // 2) + dx, 14, ONION_PEARL[2 if dx == w // 2 else 1])
            if stage == 3:
                _put(px, x0 - 1, 14, ONION_PEARL[3])
    return img


# --- Mondkürbis (Schattenwelt): eine flach kriechende Ranke mit breiten, blaugrauen Blättern; am Grund der bleiche Kürbis ---

SQUASH_LEAVES = _tones("#16202e", "#1e2c3e", "#28394e", "#344860", "#425a72", "#546e86")
SQUASH_BODY = _tones("#7a86b0", "#9aa6cc", "#bcc6e6", "#dce2f6", "#f4f6ff")
SQUASH_VINE = _hex("#4a6a5a")


def moon_squash_vine(stage: int) -> Image.Image:
    rnd = random.Random(1700 + stage)
    img = _new()
    px = img.load()
    # breite, gelappte Blätter dicht am Boden: Büschel aus Laub, Stufe für Stufe mehr und größer
    leaves = {0: [(7.5, 13.0, 1.6)], 1: [(5.0, 12.0, 2.2), (10.5, 12.4, 2.2)], 2: [(3.4, 10.4, 2.6), (8.2, 9.4, 3.0), (12.6, 11.0, 2.4)],
              3: [(2.8, 9.6, 2.6), (7.6, 8.2, 3.2), (12.8, 9.4, 2.8)]}[stage]
    for bx, by, br in leaves:
        for y in range(int(by + br * 0.4), 16):
            _put(px, int(bx), y, SQUASH_VINE)
        for _ in range(int(11 * br * br)):
            ang = rnd.uniform(0, 6.283)
            dist = br * math.sqrt(rnd.random())
            x, y = int(round(bx + math.cos(ang) * dist * 1.25)), int(round(by + math.sin(ang) * dist * 0.9))
            light = 0.55 - (y - by) / (2.0 * br) - (x - bx) / (5.0 * br) + rnd.uniform(-0.18, 0.18)
            _put(px, x, y, SQUASH_LEAVES[max(1, min(5, int(1 + light * 5)))])
        # eine helle Blattader
        for k in range(int(br)):
            _put(px, int(bx) + k // 2, int(by) - 1 + k, SQUASH_LEAVES[5])
    # die Ranke: eine Wellenlinie am Boden, mit einem Kringel
    span = (5, 10, 14, 15)[stage]
    for x in range(8 - span // 2, 8 + (span + 1) // 2):
        _put(px, x, 15 - int(round(0.6 + 0.6 * math.sin(x * 0.9))), SQUASH_VINE)
    if stage >= 2:
        # der Kürbis: halbreif klein und grünlich, reif groß und bleich leuchtend, mit Rippen
        cx, cy, rx, ry = (5.5, 13.2, 2.2, 1.9) if stage == 2 else (8.0, 12.6, 4.2, 3.0)
        body = (_tones("#5a7a72", "#7a9a90", "#a0bcb2", "#c6dcd4", "#e4f0ec") if stage == 2 else SQUASH_BODY)
        for y in range(16):
            for x in range(16):
                dx, dy = (x + 0.5 - cx) / rx, (y + 0.5 - cy) / ry
                if dx * dx + dy * dy <= 1.0:
                    light = 0.6 - dy * 0.35 - dx * 0.25
                    u = dx / math.sqrt(max(0.05, 1 - dy * dy))
                    if any(abs(u - rib) < 0.14 for rib in (-0.5, 0.0, 0.5)):
                        light -= 0.25
                    _put(px, x, y, body[max(0, min(4, int(light * 5)))])
        _put(px, int(cx), int(cy - ry) - 1, SQUASH_VINE)
    return img


# --- Schattenpflaume (Schattenwelt): dunkles, violettgraues Laub; die Pflaumen fast schwarz mit bläulichem Reif ---

PLUM_LEAVES = _tones("#1a1424", "#241c30", "#30263e", "#3e324e", "#4e4060", "#625274")
PLUM_UNRIPE = _tones("#4a6a4a", "#6a8a5a", "#8eac7a")
PLUM_RIPE = _tones("#2a1446", "#5a3488", "#c0c4f0")


def _plum(px, x, y, stage, rnd) -> None:
    c = PLUM_RIPE if stage == 3 else PLUM_UNRIPE
    _put(px, x, y, c[1])
    _put(px, x + 1, y, c[1])
    _put(px, x, y + 1, c[1])
    _put(px, x + 1, y + 1, c[0])
    _put(px, x, y + 2, c[0])
    _put(px, x + 1, y + 2, c[0])
    _put(px, x, y, c[2])


def shadow_plum_bush(stage: int) -> Image.Image:
    return shrub(stage, 181, PLUM_LEAVES, _plum, [(4, 6), (11, 5), (7, 10), (2, 11), (12, 10), (8, 3), (5, 12)], airy=0.14)


# --- Feenmandel (Feenreich): frisches Grün, rosa-weiße Blüten (Stufe 1–2); die Mandeln in grünen Hüllen, reif aufgesprungen ---

ALMOND_LEAVES = _tones("#1c4428", "#265a32", "#30703c", "#3e8848", "#50a056", "#6ab868")
ALMOND_HUSK = _tones("#5e8a48", "#7ea860", "#a4c884")
ALMOND_NUT = _tones("#7a4a24", "#b07844", "#e0b07a")
ALMOND_BLOSSOM = _tones("#f0b0d0", "#fbe2ee")


def _almond(px, x, y, stage, rnd) -> None:
    _put(px, x, y, ALMOND_HUSK[2])
    _put(px, x + 1, y, ALMOND_HUSK[1])
    _put(px, x, y + 1, ALMOND_HUSK[1])
    _put(px, x + 1, y + 1, ALMOND_HUSK[0])
    if stage == 3:
        _put(px, x, y, ALMOND_NUT[2])
        _put(px, x + 1, y + 1, ALMOND_NUT[1])
        _put(px, x, y + 1, ALMOND_NUT[0])


def _almond_blossoms(px, stage, rnd) -> None:
    count = (0, 4, 3, 0)[stage]
    for _ in range(count):
        x, y = rnd.randrange(3, 13), rnd.randrange(5, 13)
        if px[x, y][3]:
            _put(px, x, y, ALMOND_BLOSSOM[1])
            _put(px, x + 1, y, ALMOND_BLOSSOM[0])
            _put(px, x, y + 1, ALMOND_BLOSSOM[0])


def fae_almond_bush(stage: int) -> Image.Image:
    return shrub(stage, 197, ALMOND_LEAVES, _almond, [(4, 6), (10, 5), (7, 10), (3, 11), (12, 10), (8, 3), (5, 13)], airy=0.1,
                 extra=_almond_blossoms)


# --- Zuckerpilze (Feenreich): ein Grüppchen Pilze, Stufe für Stufe größer; rosa Hüte mit weißen Tupfen, reif leuchtend ---

CAP_TONES = _tones("#a8356c", "#d0508c", "#ee6ca8", "#f69cc6", "#ffd0e6")
CAP_STEMS = _tones("#cbbca8", "#e6dccc", "#f8f2e8")
CAP_DOT = _hex("#ffffff")


def sugar_cap_patch(stage: int) -> Image.Image:
    img = _new()
    px = img.load()
    shrooms = {0: [(5, 1, 1.0), (10, 1, 1.2)], 1: [(4, 3, 1.8), (10, 2, 1.6), (12, 1, 1.0)],
               2: [(3, 5, 2.4), (9, 7, 3.0), (13, 3, 1.8)],
               3: [(3, 6, 2.8), (9, 10, 4.2), (13, 4, 2.2), (6, 2, 1.4)]}[stage]
    for cx, h, r in sorted(shrooms, key=lambda m: -m[1]):
        for k in range(h):
            _put(px, cx, 15 - k, CAP_STEMS[1 if k < h - 1 else 2])
            if r >= 3.0:
                _put(px, cx + 1, 15 - k, CAP_STEMS[0])
        base = 15 - h + 1
        ry = max(1.0, r * 0.7)
        ccx = cx + (0.5 if r >= 3.0 else 0.0)
        for y in range(int(base - ry) - 1, base + 1):
            for x in range(int(ccx - r) - 1, int(ccx + r) + 2):
                dx, dy = (x + 0.5 - ccx) / r, (y + 0.5 - base) / ry
                if dx * dx + dy * dy <= 1.0 and y < base:
                    light = 0.6 - dy * 0.3 - dx * 0.3
                    _put(px, x, y, CAP_TONES[max(0, min(4, int(light * 4.2)))])
        # die Lamellen als heller Saum, die Tupfen obenauf
        for x in range(int(ccx - r) + 1, int(ccx + r)):
            if px[x, base - 1][3]:
                _put(px, x, base - 1, CAP_STEMS[0])
        if r >= 1.8:
            for dx, dy in ((-0.4, -0.55), (0.3, -0.75), (0.55, -0.3), (-0.75, -0.25)):
                x, y = int(ccx + dx * r), int(base + dy * ry)
                if 0 <= x < N and 0 <= y < N and px[x, y][3] and y < base - 1:
                    _put(px, x, y, CAP_DOT)
    return img


# --- Meersalat (Urmeer, unter Wasser): gewellte, durchscheinend grüne Blätter, die vom Grund aufsteigen ---

LETTUCE_TONES = _tones("#1a5a34", "#227440", "#2c8e4e", "#3aa85e", "#4cc874", "#74e094", "#a6f2bc")


def sea_lettuce_plant(stage: int) -> Image.Image:
    rnd = random.Random(1800 + stage)
    img = _new()
    px = img.load()
    sheets = {0: [(6, 3, 1.4), (10, 2, 1.2)], 1: [(4, 6, 2.0), (9, 7, 2.2), (13, 4, 1.4)],
              2: [(3, 9, 2.4), (8, 11, 3.0), (12, 8, 2.4)], 3: [(3, 11, 2.8), (8, 14, 3.4), (12, 12, 2.8), (6, 6, 1.8)]}[stage]
    for cx, h, w in sheets:
        phase = rnd.random() * 6.28
        for k in range(h):
            y = 15 - k
            t = k / max(1, h - 1)
            half = w * (0.35 + 0.65 * math.sin(math.pi * min(1.0, 0.15 + t * 0.95)))
            wobble = 0.8 * math.sin(phase + k * 0.7)
            for x in range(N):
                d = x + 0.5 - (cx + wobble)
                if abs(d) <= half:
                    light = 0.45 + t * 0.35 - d / (3 * max(1.0, half)) + rnd.uniform(-0.12, 0.12)
                    if abs(abs(d) - half) < 0.6:
                        light -= 0.2
                    _put(px, x, y, LETTUCE_TONES[max(0, min(6, int(light * 6)))])
    return img


# --- Meerspargel (Urmeer, am Strand): viele gegliederte, saftig grüne Stängel; reif mit rötlichen Spitzen ---

SAMPHIRE_TONES = _tones("#1e4a22", "#28602a", "#347834", "#448e40", "#58a64e", "#72be62")
SAMPHIRE_RED = _tones("#7a2a2a", "#a8484a", "#d07a70")


def sea_asparagus_bush(stage: int) -> Image.Image:
    rnd = random.Random(1900 + stage)
    img = _new()
    px = img.load()
    count, height = ((2, 3), (4, 6), (6, 10), (7, 13))[stage]
    for i in range(count):
        x0 = 2 + int(i * 11 / max(1, count - 1)) if count > 1 else 7
        h = max(2, height - rnd.randrange(0, 3))
        lean = (x0 - 7.5) * 0.06
        pts = tuft(px, rnd, x0, h, lean, SAMPHIRE_TONES)
        for k, (x, y) in enumerate(pts):
            if k % 3 == 2 and k < len(pts) - 1:
                _put(px, x, y, SAMPHIRE_TONES[1])
            if k % 4 == 3 and k > 2:
                side = 1 if (k + i) % 2 else -1
                _put(px, x + side, y - 1, SAMPHIRE_TONES[4])
                if stage == 3:
                    _put(px, x + side, y - 2, SAMPHIRE_RED[2])
        if stage == 3:
            tx, ty = pts[-1]
            _put(px, tx, ty, SAMPHIRE_RED[2])
            _put(px, tx, ty + 1, SAMPHIRE_RED[1])
    return img


# --- Wirrwurz (Abgrund): dunkelgrünes Kraut obenauf, darunter quellen gedrehte, violettbraune Wurzeln aus dem Boden ---

TANGLE_LEAVES = _tones("#142418", "#1c3222", "#26422e", "#32543a", "#406848", "#527c58")
TANGLE_ROOT = _tones("#3a1a30", "#5a2a48", "#7a4064", "#9a5a80", "#bc80a0")


def tangleroot_bush(stage: int) -> Image.Image:
    rnd = random.Random(2000 + stage)
    img = _new()
    px = img.load()
    # das Kraut: lockere Büschel aus Blättern
    crowns = {0: [(7, 13, 1.6)], 1: [(5, 11, 2.2), (10, 11, 2.2)], 2: [(4, 9, 2.8), (9, 8, 3.0), (12, 10, 2.4)],
              3: [(3, 8, 2.8), (8, 6, 3.4), (12, 8, 2.8)]}[stage]
    for bx, by, br in crowns:
        for _ in range(int(10 * br * br)):
            ang = rnd.uniform(0, 6.283)
            dist = br * math.sqrt(rnd.random())
            x, y = int(round(bx + math.cos(ang) * dist * 1.2)), int(round(by + math.sin(ang) * dist))
            light = 0.55 - (y - by) / (2.0 * br) - (x - bx) / (5.0 * br) + rnd.uniform(-0.18, 0.18)
            _put(px, x, y, TANGLE_LEAVES[max(1, min(5, int(1 + light * 5)))])
        for y in range(int(by + br * 0.6), 16):
            _put(px, int(bx), y, TANGLE_LEAVES[1])
    if stage >= 2:
        # gedrehte Wurzeln, die sich aus dem Boden winden (reif dick und hell)
        roots = [(5, 0.0), (10, 1.6)] if stage == 2 else [(4, 0.0), (8, 2.1), (12, 4.0)]
        for x0, phase in roots:
            h = 4 if stage == 2 else 6
            for k in range(h):
                y = 15 - k
                x = int(round(x0 + 1.1 * math.sin(phase + k * 1.2)))
                band = int((k + phase) * 1.5) % 3
                _put(px, x, y, TANGLE_ROOT[2 + (band == 0) + (stage == 3 and band == 0)])
                _put(px, x + 1, y, TANGLE_ROOT[1 if band else 2])
    return img


# --- Glimmbirne (Abgrund): dunkles, blaugrünes Laub; die Birnen leuchtend gelb, reif mit hellem Schein ---

PEAR_LEAVES = _tones("#0e1e22", "#14282e", "#1c363c", "#26464c", "#32585c", "#426c6c")
PEAR_UNRIPE = _tones("#5a7a3a", "#7a9a4a", "#a4c06a")
PEAR_RIPE = _tones("#c89a1a", "#ffd84a", "#fff8c8")


def _pear(px, x, y, stage, rnd) -> None:
    c = PEAR_RIPE if stage == 3 else PEAR_UNRIPE
    _put(px, x, y - 1, _hex("#5a3a1a"))
    _put(px, x, y, c[1])
    _put(px, x - 1, y + 1, c[1])
    _put(px, x, y + 1, c[2])
    _put(px, x + 1, y + 1, c[0])
    _put(px, x - 1, y + 2, c[0])
    _put(px, x, y + 2, c[1])
    _put(px, x + 1, y + 2, c[0])


def glow_pear_bush(stage: int) -> Image.Image:
    return shrub(stage, 211, PEAR_LEAVES, _pear, [(4, 6), (11, 5), (8, 10), (3, 11), (12, 11), (7, 3), (10, 13)], airy=0.12)


PLANTS: dict[str, Callable[[int], Image.Image]] = {
    "strawberry_bush": strawberry_bush,
    "mint_bush": mint_bush,
    "fire_fig_bush": fire_fig_bush,
    "ash_leek_bush": ash_leek_bush,
    "star_anise_bush": star_anise_bush,
    "pearl_onion_bush": pearl_onion_bush,
    "moon_squash_vine": moon_squash_vine,
    "shadow_plum_bush": shadow_plum_bush,
    "fae_almond_bush": fae_almond_bush,
    "sugar_cap_patch": sugar_cap_patch,
    "sea_lettuce_plant": sea_lettuce_plant,
    "sea_asparagus_bush": sea_asparagus_bush,
    "tangleroot_bush": tangleroot_bush,
    "glow_pear_bush": glow_pear_bush,
}


# =============================================================================
# Ausgabe
# =============================================================================

def build(put_image: Callable[[str, Image.Image], None]) -> None:
    for name, (fn, ramps, prefer) in ITEMS.items():
        put_image(f"item/{name}", render(fn(), ramps, prefer=prefer))
    for name, fn in PLANTS.items():
        for stage in range(4):
            put_image(f"block/{name}_stage{stage}", fn(stage))


if __name__ == "__main__":
    images: dict[str, Image.Image] = {}
    build(lambda key, img: images.__setitem__(key, img))
    st.preview(images, sys.argv[1] if len(sys.argv) > 1 else "items_garden.png", zoom=8, cols=10)
    print(len(images), "Bilder")
