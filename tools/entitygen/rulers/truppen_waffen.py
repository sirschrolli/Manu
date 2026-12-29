"""
Die Waffen und Geräte der Truppen (seit 2.0). Koordinaten wie bei den Waffen der Herrscher: der Griff liegt um (0, 0, 0), −y zeigt zur
Spitze (bei der Armbrust: zum Ziel), −z ist die Schneide (beim Bogen: weg vom Schützen, bei der Armbrust: oben).

Bogen und Armbrust gibt es in mehreren Spannungen als ganze Teile (…_d0 bis …_d4); welche zu sehen ist, sagt die Bewegung.
"""
from __future__ import annotations

import math

from ..geometry import Model
from . import knight
from .parts import box, mirror, sbox
from .waffen import octa, wrap

#: so viele Spannungen hat ein Bogen (0 = entspannt); Abstand der Sehne vom Griff in Ruhe und bei vollem Auszug (bei allen Bögen gleich:
#: dieselben Bewegungen passen zu jedem)
DRAWS = 5
BRACE, FULL = 3.3, 12.6


def _disc(m: Model, name: str, parent: str, pivot, r: float, t: float, mat: str, turn=(0, 0, 90)):
    m.bone(name, parent, pivot=pivot, rotation=turn)
    octa(m, name, -t, t, r, mat)


def _blade(m: Model, b: str, y0: float, ln: float, half: float, n: int = 8, taper: float = 0.35, fuller: float = 0.7):
    """Eine gerade, zweischneidige Klinge aus kurzen Gliedern."""
    for i in range(n):
        t = i / (n - 1)
        lo, hi = y0 - ln * (i + 1) / n, y0 - ln * i / n
        h = half * (1 - taper * t) if i < n - 1 else half * 0.38
        box(m, b, -0.055, 0.055, lo, hi, -h, h, "blade_edge")
        box(m, b, -0.15 + 0.03 * t, 0.15 - 0.03 * t, lo, hi, -h * 0.68, h * 0.68, "blade")
        k = 0.19 if t < fuller else 0.20
        w = 0.20 if t < fuller else h * 0.26
        box(m, b, -k + 0.04 * t, k - 0.04 * t, lo, hi, -w, w, "fuller" if t < fuller else "blade_ridge")
    box(m, b, -0.045, 0.045, y0 - ln - 0.9, y0 - ln, -0.14, 0.14, "blade_edge")


def _guard(m: Model, b: str, y: float, half: float, bend: float = 8.0):
    """Eine Parierstange, die sich leicht zur Klinge biegt."""
    box(m, b, -0.46, 0.46, y - 0.38, y + 0.38, -0.8, 0.8, "guard")
    for d, s in ((-1, "a"), (1, "b")):
        q = f"{b}_g{s}"
        m.bone(q, b, pivot=(0, y, 0.7 * d), rotation=(bend * d, 0, 0))
        box(m, q, -0.30, 0.30, -0.28, 0.28, *sorted((0, (half - 0.7) * d)), "guard")
        box(m, q, -0.40, 0.40, -0.38, 0.38, *sorted(((half - 1.0) * d, (half - 0.4) * d)), "trim_plate")


def _axe_head(m: Model, b: str, y: float, r: float, up: float, down: float, n: int = 6, beard: float = 0.0, d: int = -1):
    """Ein Axtblatt: Auge, dann schmale Keile, die sich zur Schneide öffnen."""
    root = f"{b}_head{'b' if d > 0 else ''}"
    m.bone(root, b, pivot=(0, y, 0.3 * d))
    box(m, root, -0.58, 0.58, -1.1, 1.1, *sorted((-0.5 * d, 0.9 * d)), "steel_part")
    box(m, root, -0.34, 0.34, -0.85, 0.85, *sorted((0.8 * d, r * 0.45 * d)), "steel_part")
    step = (up + down) / n
    for i in range(n):
        a = -down + (i + 0.5) * step
        q = f"{root}{i}"
        m.bone(q, root, rotation=(a * -d, 0, 0))
        edge = abs(a - (up - down) / 2) / ((up + down) / 2)
        ln = r * (1.0 + 0.10 * edge)
        w = math.radians(step) * ln * 0.5 + 0.08
        z0, z1, z2 = r * 0.35 * d, (ln - 0.75) * d, ln * d
        k = 0.004 * (i % 3)
        box(m, q, -0.17 - k, 0.17 + k, -w * 0.9, w * 0.9, *sorted((z0, z1)), "blade")
        box(m, q, -0.07 - k, 0.07 + k, -w * 1.06, w * 1.06, *sorted((z1 - 0.08 * d, z2)), "blade_edge")
    if beard:
        q = f"{root}_beard"
        m.bone(q, root, pivot=(0, 1.2, r * 0.78 * d), rotation=(6 * -d, 0, 0))
        box(m, q, -0.16, 0.16, -0.6, beard, *sorted((-0.9 * d, 0.05 * d)), "blade")
        box(m, q, -0.07, 0.07, -0.7, beard + 0.25, *sorted((-0.02 * d, 0.42 * d)), "blade_edge")


def _spike(m: Model, b: str, y0: float, ln: float, r: float):
    """Eine vierkantige Spitze."""
    for t0, t1, k in ((0.0, 0.42, 1.0), (0.40, 0.72, 0.68), (0.70, 0.90, 0.40), (0.88, 1.0, 0.18)):
        box(m, b, -r * k, r * k, y0 - ln * t1, y0 - ln * t0, -r * k, r * k, "blade" if t0 < 0.6 else "blade_edge")


def _leafhead(m: Model, b: str, y0: float, ln: float, half: float):
    """Ein Spießblatt: schmal, in der Mitte breit, mit Grat."""
    for t0, t1, k in ((0.0, 0.18, 0.55), (0.16, 0.42, 1.0), (0.40, 0.64, 0.82), (0.62, 0.82, 0.55), (0.80, 1.0, 0.24)):
        box(m, b, -0.075, 0.075, y0 - ln * t1, y0 - ln * t0, -half * k, half * k, "blade_edge")
        box(m, b, -0.20 * (1 - 0.4 * t0), 0.20 * (1 - 0.4 * t0), y0 - ln * t1 + 0.02, y0 - ln * t0, -half * k * 0.5, half * k * 0.5, "blade")


def _langets(m: Model, b: str, y0: float, y1: float, r: float = 0.52):
    for x0, x1, z0, z1 in ((-0.2, 0.2, -r - 0.18, -r + 0.12), (-0.2, 0.2, r - 0.12, r + 0.18), (-r - 0.18, -r + 0.12, -0.2, 0.2), (r - 0.12, r + 0.18, -0.2, 0.2)):
        box(m, b, x0, x1, y0, y1, z0, z1, "steel_part")


# =============================================================================================
# Bogen
# =============================================================================================

def _limb(ln: float, n: int, bend: float, recurve: float) -> list[tuple[float, float, float]]:
    """Die Glieder eines Wurfarms: (y, z, Winkel) am Anfang jedes Glieds, dazu das Ende. Winkel gegen die Senkrechte, + = zum Schützen."""
    y, z, a = 1.2, 0.0, 0.0
    out = []
    for i in range(n):
        a += bend * (0.5 if i == 0 else 1.0)
        turn = a - (recurve if i >= n - 1 else 0.0)
        out.append((y, z, turn))
        y += math.cos(math.radians(turn)) * ln / n
        z += math.sin(math.radians(turn)) * ln / n
    out.append((y, z, 0.0))
    return out


def bow(k, name: str, ln: float, brace: float, full: float, recurve: float = 0.0, wide: float = 0.62, arrow: float = 15.5):
    """Ein Bogen in der linken Faust: ``ln`` Länge eines Wurfarms, ``brace`` Abstand der Sehne in Ruhe, ``full`` bei vollem Auszug."""
    m = k.m
    k.piece(name)
    b = k.on("weapon_l")
    octa(m, b, -1.7, 1.7, 0.62, "grip", False)
    for y in (-1.9, 1.6):
        octa(m, b, y, y + 0.3, 0.74, "trim_plate", False)
    n = 5

    def tip(bend):
        return _limb(ln, n, bend, recurve)[-1][:2]

    def solve(goal):                                                                         # so stark biegt er sich, dass die Sehne genau reicht
        lo, hi = 0.0, 40.0
        for _ in range(50):
            mid = (lo + hi) / 2
            if goal(mid) > 0:
                hi = mid
            else:
                lo = mid
        return (lo + hi) / 2

    rest = solve(lambda q: tip(q)[1] - brace)
    half = tip(rest)[0]                                                                      # halbe Sehne
    for d in range(DRAWS):
        nock = brace + (full - brace) * d / (DRAWS - 1)
        bend = rest if d == 0 else solve(lambda q: half - math.hypot(tip(q)[0], tip(q)[1] - nock))
        q = k.sub(b, f"d{d}")
        limb = _limb(ln, n, bend, recurve)
        for s, sy in (("o", -1), ("n", 1)):                                                  # oben, unten
            for i in range(n):
                y, z, a = limb[i]
                g = f"{q}_{s}{i}"
                m.bone(g, q, pivot=(0, y * sy, z), rotation=(a * sy, 0, 0))
                w = wide * (1 - 0.42 * i / (n - 1))
                box(m, g, -w * 0.62, w * 0.62, *sorted((-0.05 * sy, (ln / n + 0.12) * sy)), -w * 0.62, w * 0.46, "bow_wood")
                if i == n - 1:
                    box(m, g, -w * 0.5, w * 0.5, *sorted(((ln / n - 0.2) * sy, (ln / n + 0.55) * sy)), -w * 0.5, w * 0.4, "horn")
            ty, tz = limb[-1][:2]
            length = math.hypot(ty, tz - nock)
            g = f"{q}_s{s}"
            m.bone(g, q, pivot=(0, 0, nock), rotation=(math.degrees(math.atan2(tz - nock, ty)) * sy, 0, 0))
            box(m, g, -0.055, 0.055, *sorted((0, length * sy)), -0.055, 0.055, "string")
        if d:                                                                                # der Pfeil auf der Sehne
            z0 = nock - arrow
            box(m, q, 0.30, 0.52, -0.11, 0.11, z0, nock, "arrow_shaft")
            box(m, q, 0.20, 0.62, -0.21, 0.21, z0 - 0.7, z0 + 0.1, "steel_part")
            box(m, q, 0.32, 0.50, -0.09, 0.09, z0 - 1.4, z0 - 0.6, "steel_part")
            box(m, q, 0.06, 0.76, -0.05, 0.05, nock - 2.0, nock - 0.4, "fletch")
            box(m, q, 0.36, 0.46, -0.36, 0.36, nock - 2.05, nock - 0.45, "fletch")


# =============================================================================================
# Armbrust
# =============================================================================================

def crossbow(k, name: str, scale: float = 1.0, heavy: bool = False):
    """Die Armbrust in beiden Händen: rechts am Abzug, links vorn unter der Säule; oben (−z) liegt der Bolzen. d0 entspannt, d1 halb, d2 gespannt."""
    m = k.m
    k.piece(name)
    b = k.on("weapon_r")
    s = scale
    front, back = -13.0 * s, 8.4
    box(m, b, -0.62, 0.62, front, 3.4, -0.7, 0.75, "stock")
    box(m, b, -0.5, 0.5, 3.2, back, -0.5, 1.25, "stock")
    box(m, b, -0.72, 0.72, back - 1.0, back + 0.35, -0.75, 1.9, "stock")
    box(m, b, -0.44, 0.44, front - 0.2, 1.2, -1.0, -0.6, "stock_top")
    box(m, b, -0.78, 0.78, front - 0.4, front + 1.3, -1.05, 0.9, "steel_part")
    box(m, b, -0.36, 0.36, 0.2, 1.1, -1.5, -0.8, "steel_part")                                 # Nuss
    q = k.sub(b, "lever", (0, 1.2, 0.7), (18, 0, 0))
    box(m, q, -0.16, 0.16, -0.2, 4.4, 0.1, 0.45, "steel_part")
    q = k.sub(b, "stirrup", (0, front - 0.3, 0.0))
    for x in (-1.1, 0.85):
        box(m, q, x, x + 0.25, -1.9, 0.1, -0.2, 0.2, "steel_part")
    box(m, q, -1.1, 1.1, -2.1, -1.75, -0.22, 0.22, "steel_part")
    if heavy:                                                                                # Winde und Bügel der großen Armbrust
        q = k.sub(b, "drum", (0, back - 0.6, -0.9), (0, 0, 90))
        octa(m, q, -1.5, 1.5, 0.75, "steel_part")
        for sx, t in ((-1, 30), (1, -150)):
            g = k.sub(q, "c" + ("r" if sx < 0 else "l"), (0, 1.6 * sx, 0), (0, t, 0))
            box(m, g, -0.18, 0.18, -0.15, 0.15, -2.0, 0.2, "steel_part")
            box(m, g, -0.3, 0.3, *sorted((0.0, 0.9 * sx)), -2.2, -1.7, "stock_top")
        for y in (-9.6, -5.0):
            box(m, b, -0.74, 0.74, y, y + 0.7, -1.02, 0.85, "trim_plate")
    lens = (2.7 * s, 2.5 * s, 2.0 * s)
    for d, (turns, string) in enumerate((((3, 7, 9), front + 3.2 * s), ((7, 12, 13), front + 6.4 * s), ((10, 16, 17), 0.3))):
        q = k.sub(b, f"d{d}")
        for side, sx in (("r", -1), ("l", 1)):
            prev, tx, ty, ang = q, 0.6, front + 0.5, 0.0
            for i, (ln, turn) in enumerate(zip(lens, turns)):
                g = f"{q}_{side}{i}"
                m.bone(g, prev, pivot=((0.6 * sx, front + 0.5, -0.35) if i == 0 else ((lens[i - 1]) * sx, 0, 0)), rotation=(0, 0, turn * sx))
                t = 0.42 * s - 0.09 * i
                sbox(m, g, sx, -0.08, ln + 0.1, -t, t, -0.30 * s, 0.30 * s, "steel_part" if heavy else "bow_wood")
                prev = g
                ang += turn
                tx += math.cos(math.radians(ang)) * ln
                ty += math.sin(math.radians(ang)) * ln
            length = math.hypot(tx, ty - string)
            g = f"{q}_s{side}"
            m.bone(g, q, pivot=(0, string, -1.12), rotation=(0, 0, math.degrees(math.atan2(ty - string, tx)) * sx))
            sbox(m, g, sx, 0, length, -0.08, 0.08, -0.08, 0.08, "string")
        if d == 2:
            r = 1.6 if heavy else 1.0
            box(m, q, -0.15 * r, 0.15 * r, front - 1.6, 0.2, -1.42, -1.10, "arrow_shaft")
            box(m, q, -0.28 * r, 0.28 * r, front - 2.5, front - 1.4, -1.52, -1.0, "steel_part")
            box(m, q, -0.13 * r, 0.13 * r, front - 3.5, front - 2.4, -1.38, -1.14, "steel_part")
            box(m, q, -0.5, 0.5, -1.9, -0.3, -1.32, -1.2, "fletch")
            if heavy:                                                                        # Widerhaken
                mirror(lambda _, sx: sbox(m, q, sx, 0.3, 0.85, front - 1.9, front - 1.4, -1.4, -1.12, "steel_part"))


# =============================================================================================
# Alles zusammen
# =============================================================================================

def pavise(m: Model, b: str, y: float):
    """Der Setzschild: mannshoch, in der Mitte ein breiter Grat, darauf das ganze Wappen; hinten Riemen und Stütze. ``y``: Unterkante."""
    for x0, x1, z0, z1, mat in ((-5.0, -1.6, -0.35, 0.2, "pavise"), (1.6, 5.0, -0.35, 0.2, "pavise"), (-1.65, 1.65, -1.25, -0.6, "pavise")):
        box(m, b, x0, x1, y - 19.0, y - 0.3, z0, z1, mat)
    mirror(lambda s, sx: sbox(m, b, sx, 1.45, 1.75, y - 19.0, y - 0.3, -1.2, 0.15, "wood"))
    box(m, b, -5.2, 5.2, y - 19.5, y - 18.7, -0.55, 0.35, "shield_rim")
    box(m, b, -1.9, 1.9, y - 19.8, y - 18.9, -1.45, 0.4, "shield_rim")
    box(m, b, -5.2, 5.2, y - 0.8, y, -0.55, 0.35, "shield_rim")
    mirror(lambda s, sx: sbox(m, b, sx, 4.8, 5.3, y - 19.2, y - 0.4, -0.5, 0.3, "shield_rim"))
    for h in (13.5, 6.0):
        box(m, b, -4.6, 4.6, y - h - 0.5, y - h + 0.5, 0.15, 0.6, "wood")
    box(m, b, -0.6, 0.6, y - 12.6, y - 7.0, 0.5, 1.2, "strap")


def weapons(k) -> None:
    m = k.m

    # ---- Schwert und Schild
    def sword(name: str, ln: float, half: float):
        k.piece(name)
        b = k.on("weapon_r")
        octa(m, b, -2.3, 2.6, 0.42, "grip_core", False)
        wrap(m, b, -2.0, 2.2, 0.58, "grip", "grip_core", 0.62)
        _disc(m, b + "_p", b, (0, 3.2, 0), 0.92, 0.42, "guard")
        _guard(m, b, -2.7, 3.0)
        _blade(m, b, -3.0, ln, half)

    sword("wp_sword", 18.6, 1.12)
    sword("wp_shortsword", 13.0, 1.02)
    k.piece("wp_shield")
    knight.heater_shield(m, k.on("weapon_l"))
    k.piece("wp_longsword")
    knight.longsword(m, k.on("weapon_r"))

    # ---- Spieß
    k.piece("wp_pike")
    b = k.on("weapon_r")
    octa(m, b, -44.0, 15.0, 0.44, "shaft", False)
    wrap(m, b, -3.0, 3.0, 0.60, "grip", "grip_core", 0.75)
    octa(m, b, 14.4, 16.2, 0.60, "steel_part", False)
    octa(m, b, -45.0, -42.8, 0.64, "steel_part", False)
    _langets(m, b, -42.9, -36.0, 0.42)
    _leafhead(m, b, -45.0, 6.4, 1.0)
    f = k.small(b)
    for i, (r, ln) in enumerate(((14, 5.6), (-10, 4.6))):
        q = k.sub(f, f"r{i}", (0, -36.4, 0.4), (90 - r, 0, 8 - 16 * i))
        box(m, q, -0.08, 0.08, 0, ln, -0.55, 0.55, "plume" if i else "plume_b")

    # ---- Hellebarde
    k.piece("wp_halberd")
    b = k.on("weapon_r")
    octa(m, b, -23.4, 13.0, 0.50, "shaft", False)
    wrap(m, b, -3.0, 3.0, 0.66, "grip", "grip_core", 0.75)
    octa(m, b, 12.6, 14.2, 0.68, "steel_part", False)
    _langets(m, b, -18.6, -11.0, 0.46)
    octa(m, b, -23.8, -18.4, 0.80, "steel_part", False)
    for y in (-24.0, -18.6):
        octa(m, b, y, y + 0.4, 0.98, "trim_plate", False)
    _axe_head(m, b, -21.2, 6.4, 34, 30, 6, 2.6)
    q = k.sub(b, "hook", (0, -21.0, 0.6), (78, 0, 0))                                          # der Haken, um Reiter vom Pferd zu holen
    box(m, q, -0.34, 0.34, 0.0, 0.8, -0.7, 0.7, "steel_part")
    box(m, q, -0.22, 0.22, 0.6, 3.0, -0.5, 0.5, "blade")
    q = k.sub(q, "2", (0, 2.9, 0), (-34, 0, 0))
    box(m, q, -0.17, 0.17, -0.2, 1.8, -0.36, 0.36, "blade")
    box(m, q, -0.10, 0.10, 1.6, 2.9, -0.18, 0.18, "blade_edge")
    _spike(m, b, -24.0, 8.6, 0.46)

    # ---- Bidenhänder
    k.piece("wp_greatsword")
    b = k.on("weapon_r")
    octa(m, b, -2.6, 9.0, 0.46, "grip_core", False)
    wrap(m, b, -2.2, 2.4, 0.64, "grip", "grip_core", 0.66)
    octa(m, b, 2.5, 2.9, 0.80, "trim_plate", False)
    wrap(m, b, 3.0, 8.2, 0.60, "grip", "grip_core", 0.66)
    octa(m, b, 8.3, 8.7, 0.74, "trim_plate", False)
    _disc(m, b + "_p", b, (0, 9.8, 0), 1.2, 0.55, "guard")
    _guard(m, b, -2.9, 4.6, 6.0)
    for sx in (-1, 1):                                                                       # Ringe an der Parierstange
        q = k.sub(b, "ring" + ("r" if sx < 0 else "l"), (0.5 * sx, -2.9, 0))
        sbox(m, q, sx, 0.9, 1.25, -0.25, 0.25, -0.9, 0.9, "guard")
        for z in (-0.95, 0.65):
            sbox(m, q, sx, -0.1, 1.1, -0.24, 0.24, z, z + 0.3, "guard")
    box(m, b, -0.26, 0.26, -8.6, -3.2, -0.62, 0.62, "steel_part")                              # die Fehlschärfe und die Parierhaken
    for d, s in ((-1, "a"), (1, "b")):
        q = k.sub(b, f"lug{s}", (0, -8.4, 0.5 * d), (-32 * d, 0, 0))
        box(m, q, -0.16, 0.16, -0.5, 0.35, *sorted((0, 2.1 * d)), "blade")
        box(m, q, -0.08, 0.08, -0.3, 0.1, *sorted((2.0 * d, 2.8 * d)), "blade_edge")
    _blade(m, b, -8.4, 28.0, 1.18, 11, 0.38, 0.62)

    # ---- zwei Äxte
    k.piece("wp_axes")
    for s in "rl":
        b = k.on(f"weapon_{s}")
        octa(m, b, -13.6, 5.0, 0.48, "shaft", False)
        wrap(m, b, -2.6, 2.6, 0.64, "grip", "grip_core", 0.7)
        octa(m, b, 4.6, 5.6, 0.72, "steel_part", False)
        octa(m, b, -13.9, -10.3, 0.74, "steel_part", False)
        _axe_head(m, b, -12.0, 5.0, 38, 22, 5, 2.4)
        q = k.sub(b, "poll", (0, -12.0, 0.6), (90, 0, 0))
        octa(m, q, 0.0, 1.5, 0.62, "steel_part", False)
        f = k.small(b)
        q = k.sub(f, "cord", (0, 5.2, 0.3), (14, 0, 0))
        box(m, q, -0.1, 0.1, 0, 2.6, -0.1, 0.1, "lace")
        box(m, q, -0.28, 0.28, 2.4, 3.6, -0.28, 0.28, "tooth")

    # ---- Bögen und Armbrüste
    bow(k, "wp_bow", 10.8, BRACE, FULL, recurve=26.0, wide=0.64, arrow=15.2)
    bow(k, "wp_longbow", 16.8, BRACE, FULL, recurve=0.0, wide=0.66, arrow=16.4)
    crossbow(k, "wp_crossbow")
    crossbow(k, "wp_arbalest", 1.28, True)

    # ---- Setzschild: auf dem Rücken getragen, oder er steht (dann als eigenes Ding in der Welt)
    k.piece("k_pavise")
    pavise(m, k.on("chest", pivot=(0, 11.0, 4.1), rotation=(4, 180, 0)), 0.0)
    k.piece("wp_pavise")
    b = k.on("root", pivot=(0, 24.0, 0), rotation=(-9, 0, 0))
    pavise(m, b, 0.0)
    q = k.sub(b, "leg", (0, -13.0, 0.8), (26, 0, 0))
    box(m, q, -0.5, 0.5, 0, 14.4, 0, 0.8, "wood")

    # ---- das Horn in der Linken (nur zu sehen, wenn er hineinbläst): +y das Mundstück, −y der Trichter, nach +z gebogen
    k.piece("wp_horn")
    b = k.on("weapon_l")
    octa(m, b, 1.2, 3.4, 0.36, "horn", False)
    octa(m, b, 3.2, 3.8, 0.52, "trim_plate", False)
    prev, at = b, 1.3
    for i, (ln, r) in enumerate(((2.0, 0.55), (2.0, 0.78), (2.0, 1.05), (1.8, 1.4))):
        q = f"{b}_{i}"
        m.bone(q, prev, pivot=(0, at, 0), rotation=(14 if i else 0, 0, 0))
        octa(m, q, -ln, 0.15, r, "horn", False)
        prev, at = q, -ln + 0.1
    octa(m, prev, -2.2, -1.6, 1.6, "trim_plate", False)

    # ---- Feuertopf
    k.piece("wp_pot")
    b = k.on("weapon_r")
    octa(m, b, -3.5, -0.4, 1.75, "clay")
    octa(m, b, -4.1, -3.3, 1.30, "clay")
    octa(m, b, -4.9, -4.0, 0.80, "clay", False)
    octa(m, b, -5.2, -4.8, 1.02, "clay", False)
    q = k.sub(b, "wick", (0, -5.1, 0), (0, 0, 10))
    box(m, q, -0.42, 0.42, -1.0, 0.2, -0.42, 0.42, "rag")
    box(m, q, -0.5, 0.5, -2.0, -0.9, -0.5, 0.5, "flame")
    box(m, q, -0.3, 0.3, -2.9, -1.8, -0.3, 0.3, "flame")

    # ---- Heiltrank und Verband
    k.piece("wp_remedy")
    b = k.on("weapon_r")
    box(m, b, -1.0, 1.0, -3.4, 0.4, -1.0, 1.0, "vial_red")
    box(m, b, -0.75, 0.75, -4.0, -3.3, -0.75, 0.75, "vial_red")
    box(m, b, -0.42, 0.42, -5.2, -3.9, -0.42, 0.42, "vial")
    box(m, b, -0.52, 0.52, -6.0, -5.1, -0.52, 0.52, "cork")
    b = k.on("weapon_l")
    q = k.sub(b, "roll", (0, 0, 0), (0, 0, 90))
    octa(m, q, -1.0, 1.0, 0.95, "linen_cap")
    box(m, b, -0.9, 0.9, 0.3, 3.6, -1.0, -0.86, "linen_cap")

    # ---- Die Urkunde des Gesandten: gerollt mit Band und Siegel (_d0), aufgerollt zum Lesen (_d1)
    k.piece("wp_charter")
    b = k.on("weapon_r")
    q = k.sub(b, "d0")
    octa(m, q, -4.4, 3.6, 0.82, "paper")
    for y in (-4.75, 3.3):
        octa(m, q, y, y + 0.65, 0.98, "paper_edge")
    octa(m, q, -1.9, -1.2, 0.95, "sash")
    p = k.sub(q, "siegel", (0, -1.5, -0.9), (0, 0, 0))
    box(m, p, -0.3, 0.3, 0, 2.5, -0.12, 0.04, "sash")
    box(m, p, -0.75, 0.75, 2.2, 3.7, -0.36, 0.1, "wax")
    q = k.sub(b, "d1")
    box(m, q, -0.3, 6.5, -7.6, 1.0, -0.06, 0.06, "writing")
    for y in (-7.8, 1.1):
        p = k.sub(q, "o" if y < 0 else "u", (3.1, y, 0), (0, 0, 90))
        octa(m, p, -3.9, 3.9, 0.55, "paper_edge")
    box(m, q, 4.3, 5.7, -0.3, 1.1, -0.22, 0.22, "wax")

    # ---- Trommel und Schlägel
    k.piece("wp_drum")
    b = k.on("hips", pivot=(0.8, 1.2, -6.4), rotation=(24, 0, -14))
    octa(m, b, -2.9, 2.9, 3.9, "drum_side")
    for y in (-3.6, 2.8):
        octa(m, b, y, y + 0.8, 4.2, "drum_rim")
    octa(m, b, -3.75, -3.5, 3.7, "drum_skin")
    f = k.small(b)
    for i in range(8):
        a = math.tau * i / 8
        q = k.sub(f, f"t{i}", (3.95 * math.cos(a), 0, 3.95 * math.sin(a)), (0, -math.degrees(a), 10 if i % 2 else -10))
        box(m, q, -0.1, 0.16, -2.8, 2.8, -0.12, 0.12, "rope")
    b = k.on("chest", pivot=(0, -3.4, 0), rotation=(0, 0, 40))
    box(m, b, -5.0, 5.0, -0.6, 0.6, -2.95, 2.9, "strap")
    for s in "rl":
        b = k.on(f"weapon_{s}")
        octa(m, b, -8.4, 2.6, 0.30, "stick", False)
        octa(m, b, -9.6, -8.2, 0.56, "stick", False)

    # ---- Banner am Querholz, an langer Stange
    k.piece("wp_banner")
    b = k.on("weapon_r")
    octa(m, b, -38.0, 14.0, 0.50, "shaft", False)
    wrap(m, b, -3.2, 3.2, 0.66, "grip", "grip_core", 0.75)
    octa(m, b, 13.6, 15.0, 0.66, "steel_part", False)
    octa(m, b, -38.6, -37.4, 0.84, "trim_plate", False)
    _leafhead(m, b, -38.6, 5.0, 1.15)
    box(m, b, -5.6, 5.6, -35.6, -34.9, -0.95, -0.25, "shaft")
    mirror(lambda s, sx: sbox(m, b, sx, 5.3, 6.2, -35.85, -34.65, -1.2, 0.0, "trim_plate"))
    m.bone("flag1", b, pivot=(0, -35.0, -0.72))
    box(m, "flag1", -5.0, 5.0, 0, 7.0, -0.14, 0.14, "flag")
    m.bone("flag2", "flag1", pivot=(0, 6.9, 0))
    box(m, "flag2", -5.0, 5.0, 0.1, 7.1, -0.13, 0.13, "flag")
    m.bone("flag3", "flag2", pivot=(0, 6.9, 0))
    box(m, "flag3", -5.0, 5.0, 0.2, 6.2, -0.14, 0.14, "flag_low")
    f = k.small(b)
    for sx in (-1, 1):
        q = k.sub(f, "tas" + ("r" if sx < 0 else "l"), (5.7 * sx, -34.8, -0.6))
        box(m, q, -0.12, 0.12, 0, 2.4, -0.12, 0.12, "rope")
        box(m, q, -0.34, 0.34, 2.2, 4.0, -0.34, 0.34, "plume_b")

    # ---- Stab des Kampfmagiers: vier Klauen um einen Kristall
    k.piece("wp_staff")
    b = k.on("weapon_r")
    octa(m, b, -19.0, 14.0, 0.50, "shaft", False)
    wrap(m, b, -3.0, 3.0, 0.68, "grip", "grip_core", 0.75)
    octa(m, b, 13.6, 15.0, 0.70, "trim_plate", False)
    for y in (-19.4, -17.6, -9.0):
        octa(m, b, y, y + 0.5, 0.86, "trim_plate", False)
    for i in range(4):
        q = k.sub(b, f"c{i}", (0, -19.0, 0), (0, 90 * i + 45, 0))
        q = k.sub(q, "a", (0, 0, -0.4), (-44, 0, 0))
        box(m, q, -0.24, 0.24, -2.3, 0.2, -0.26, 0.26, "trim_plate")
        q = k.sub(q, "b", (0, -2.2, 0), (46, 0, 0))
        box(m, q, -0.22, 0.22, -2.6, 0.1, -0.24, 0.24, "trim_plate")
        q = k.sub(q, "c", (0, -2.5, 0), (34, 0, 0))
        box(m, q, -0.18, 0.18, -1.7, 0.1, -0.2, 0.2, "trim_plate")
        box(m, q, -0.1, 0.1, -2.5, -1.6, -0.12, 0.12, "trim_plate")
    q = k.sub(b, "stone", (0, -22.0, 0), (0, 22, 0))
    octa(m, q, -1.4, 1.0, 1.15, "crystal", False)
    octa(m, q, -2.4, -1.3, 0.72, "crystal", False)
    octa(m, q, 0.9, 1.8, 0.66, "crystal", False)
    box(m, q, -0.22, 0.22, -3.2, -2.3, -0.22, 0.22, "crystal")

    # ---- zwei gebogene Dolche
    k.piece("wp_daggers")
    for s in "rl":
        b = k.on(f"weapon_{s}")
        octa(m, b, -2.0, 2.2, 0.40, "grip_core", False)
        wrap(m, b, -1.8, 1.9, 0.54, "grip", "grip_core", 0.6)
        octa(m, b, 2.1, 2.8, 0.64, "guard", False)
        box(m, b, -0.34, 0.34, -2.6, -2.0, -1.15, 1.0, "guard")
        n, prev = 6, b
        for i in range(n):
            t = i / (n - 1)
            q = f"{b}_b{i}"
            h = 10.2 / n
            m.bone(q, prev, pivot=(0, -2.5 if i == 0 else -h + 0.03, 0), rotation=(-3.4 if i else 2.0, 0, 0))
            half, back = (0.92 * (1 - 0.3 * t), 0.40 * (1 - 0.4 * t)) if i < n - 1 else (0.36, 0.08)
            e = 0.004 * (i % 2)
            box(m, q, -0.14 - e, 0.14 + e, -h, 0.02, -half * 0.55, back, "blade_dark")
            box(m, q, -0.05 - e, 0.05 + e, -h, 0.02, -half, -half * 0.5, "blade_edge")
            prev = q

    # ---- Lanze mit Handteller und Wimpel
    k.piece("wp_lance")
    b = k.on("weapon_r")
    octa(m, b, -3.4, 3.0, 0.52, "grip_core", False)
    wrap(m, b, -2.8, 2.8, 0.70, "grip", "grip_core", 0.75)
    octa(m, b, 2.8, 9.0, 0.88, "lance_wood")
    octa(m, b, -5.0, -3.2, 2.5, "guard")
    octa(m, b, -6.0, -4.8, 1.7, "guard")
    for y0, y1, r in ((-14.0, -5.8, 1.12), (-24.0, -13.8, 0.94), (-34.0, -23.8, 0.76), (-42.0, -33.8, 0.60)):
        octa(m, b, y0, y1, r, "lance_wood")
    octa(m, b, -43.2, -41.8, 0.80, "steel_part", False)
    _leafhead(m, b, -43.2, 5.0, 0.9)
    m.bone("pennon1", b, pivot=(0, -40.6, 0.6), rotation=(90, 0, 0))
    box(m, "pennon1", -1.6, 1.6, 0, 4.4, -0.1, 0.1, "pennon")
    m.bone("pennon2", "pennon1", pivot=(0, 4.3, 0))
    box(m, "pennon2", -1.3, 1.3, 0, 3.6, -0.09, 0.09, "pennon")
    mirror(lambda s, sx: sbox(m, "pennon2", sx, 0.35, 1.25, 3.5, 5.6, -0.08, 0.08, "pennon"))
