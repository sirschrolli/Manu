"""
Schrolli der Schöpfer (neu gestaltet für 2.0): ein mächtiger Engel, und ein Mann („Schrolli ist männlich“, 1.1.2027). Breite Schultern, bloße, starke
Arme, ein Muskelpanzer aus elfenbeinweißem Schmelz mit Gold, darunter ein Kriegsrock aus Lederstreifen mit goldenen Spitzen und ein Umhang aus tiefem
Nachtblau, in das mit Goldfaden Sterne und ihre Bahnen gestickt sind. Kantiges Gesicht, geflügelter Goldreif, dahinter der Strahlenkranz, den er
auch als Klinge wirft. Sechs Schwingen aus einzelnen Federn: Jede hat Schulter, Ellbogen und Handgelenk, und ihre Federn fächern auf oder legen sich
aneinander.

Köpfe (``build(kopf)``): a kurzes Haar, glatt rasiert · b kurzes Haar, kurzer Vollbart · c schulterlanges Haar, voller Bart · d langes weißes Haar, langer Bart.

Waffen: der Speer des Schöpfers (ein Blatt aus Kristall zwischen zwei goldenen Schwingen), die Klinge aus Licht, über der Linken die Weltkugel.
In der Wahren Gestalt kreisen zwei Räder voller Augen um ihn, beim Allmächtigen drei, und über dem Reif brennt eine Krone aus Flammen.
"""
from __future__ import annotations

import contextlib
import math

import numpy as np

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, shade
from . import paint as P
from . import rig
from .paint import stops, tone
from .parts import box, mirror, sbox

# =============================================================================================
# Wuchs: größer als die Herrscher (gut 42 Einheiten bis zum Scheitel statt 32) und breiter in den Schultern
# =============================================================================================
HIP_Y, HIP_X, THIGH, SHIN, ANKLE = 5.4, 2.15, 9.0, 8.4, 1.6
UPPER, FORE, PALM = 7.0, 6.6, 1.35
SHOULDER = (6.15, -6.2, 0.0)
PIVOTS = {
    "hips": (None, (0.0, HIP_Y, 0.0)), "belly": ("hips", (0.0, -1.0, 0.0)), "chest": ("belly", (0.0, -5.4, 0.0)), "neck": ("chest", (0.0, -7.5, 0.1)), "head": ("neck", (0.0, -1.75, -0.2)),
    "arm_r": ("chest", (-6.15, -6.2, 0.0)), "forearm_r": ("arm_r", (0.0, UPPER, 0.0)), "hand_r": ("forearm_r", (0.0, FORE, 0.0)), "weapon_r": ("hand_r", (0.0, PALM, 0.0)),
    "arm_l": ("chest", (6.15, -6.2, 0.0)), "forearm_l": ("arm_l", (0.0, UPPER, 0.0)), "hand_l": ("forearm_l", (0.0, FORE, 0.0)), "weapon_l": ("hand_l", (0.0, PALM, 0.0)),
    "thigh_r": ("hips", (-HIP_X, 0.0, 0.0)), "shin_r": ("thigh_r", (0.0, THIGH, 0.0)), "foot_r": ("shin_r", (0.0, SHIN, 0.0)),
    "thigh_l": ("hips", (HIP_X, 0.0, 0.0)), "shin_l": ("thigh_l", (0.0, THIGH, 0.0)), "foot_l": ("shin_l", (0.0, SHIN, 0.0)),
    "shoulder_r": ("chest", (-6.15, -6.2, 0.0)), "shoulder_l": ("chest", (6.15, -6.2, 0.0)),
    "skirt_f": ("hips", (0.0, 0.5, -2.75)), "skirt_f2": ("skirt_f", (0.0, 5.6, 0.0)), "skirt_b": ("hips", (0.0, 0.5, 2.5)), "skirt_b2": ("skirt_b", (0.0, 3.6, 0.0)),
    "tasset_r": ("hips", (-3.7, 0.7, 0.0)), "tasset_l": ("hips", (3.7, 0.7, 0.0)),
}


@contextlib.contextmanager
def figure():
    """Solange das gilt, rechnet rig.solve mit seinem Wuchs."""
    names = ("HIP_Y", "HIP_X", "THIGH", "SHIN", "ANKLE", "UPPER", "FORE", "PALM", "SHOULDER", "PIVOTS")
    old = {n: getattr(rig, n) for n in names}
    try:
        for n in names:
            setattr(rig, n, np.array(SHOULDER) if n == "SHOULDER" else globals()[n])
        yield
    finally:
        for n, v in old.items():
            setattr(rig, n, v)


def skeleton(m: Model) -> None:
    rest = {"arm_r": (0, 0, 7), "arm_l": (0, 0, -7), "weapon_r": (90, 0, 0), "weapon_l": (90, 0, 0)}
    for name, (parent, pivot) in PIVOTS.items():
        m.bone(name, parent or "root", pivot=pivot, rotation=rest.get(name, (0, 0, 0)))


# =============================================================================================
# Schwingen
# =============================================================================================

#: (Schulter bis Ellbogen, Ellbogen bis Handgelenk, Handgelenk bis Spitze des Arms, Zahl und Länge der Handschwingen, Zahl und Länge der Armschwingen, Breite)
WINGS = {
    1: (8.6, 11.0, 6.4, 9, 23.0, 8, 14.5, 3.5),
    2: (7.0, 9.2, 5.4, 8, 18.5, 7, 12.0, 3.1),
    3: (5.2, 7.0, 4.4, 7, 15.0, 6, 9.8, 2.7),
}
ROOTS = {1: (1.5, -6.0, 2.3), 2: (1.7, -3.9, 2.5), 3: (1.5, -1.8, 2.3)}
REST = {1: ((0, -26, -58), 0.06), 2: ((0, -30, -12), 0.12), 3: ((0, -30, 36), 0.30)}


def wing_pose(k: int, sx: int, fold: float) -> dict:
    """Ellbogen, Handgelenk und alle Schwungfedern eines Flügels: ``fold`` 0 = ganz offen, 1 = angelegt. (Genau so rechnet das Spiel.)"""
    s = "l" if sx > 0 else "r"
    out = {f"w{k}_{s}_b": (0, 0, sx * (26 + 98 * fold)), f"w{k}_{s}_c": (0, 0, -sx * (20 + 122 * fold))}
    n = WINGS[k][3]
    for i in range(n):
        u = i / (n - 1)
        a = 4.0 + 74.0 * u ** 0.9
        out[f"w{k}_{s}_p{i}"] = (-3.0, 7.0 * sx, -sx * (a * (1 - fold) + (-50.0 + 7.0 * u) * fold))
    m = WINGS[k][5]
    for i in range(m):
        u = i / (m - 1)
        out[f"w{k}_{s}_s{i}"] = (-3.0, 7.0 * sx, -sx * ((-7.0 + 10.0 * u) * (1 - fold) + (20.0 + 4.0 * u) * fold))
    return out


def feather(m: Model, b: str, ln: float, w: float, mat: str = "feather", t: float = 0.30):
    """Eine Schwungfeder, nach unten hängend: schmal am Kiel, breit in der Mitte, rund am Ende, mit einem feinen Schaft."""
    for lo, hi, k in ((-0.6, 0.12, 0.52), (0.11, 0.30, 0.82), (0.29, 0.80, 1.0), (0.79, 0.895, 0.86), (0.89, 0.955, 0.62), (0.95, 1.0, 0.34)):
        y0 = lo if lo < 0 else lo * ln
        box(m, b, -w * k / 2, w * k / 2, y0, hi * ln, -t / 2, t / 2, mat)
    box(m, b, -0.10, 0.10, 0.0, ln * 0.84, -t / 2 - 0.07, t / 2 + 0.07, "quill")


def tile(m: Model, parent: str, name: str, at: tuple, tilt: float, w: float, h: float, t: float, mat: str):
    """Eine Deckfeder (auf beiden Seiten des Flügels zugleich zu sehen)."""
    m.bone(name, parent, pivot=at, rotation=(0, 0, tilt))
    box(m, name, -w / 2, w / 2, 0, h * 0.86, -t, t, mat)
    box(m, name, -w * 0.36, w * 0.36, h * 0.84, h, -t * 0.96, t * 0.96, mat)


def wing(m: Model, k: int, s: str, sx: int):
    l1, l2, l3, np_, lp, ns, ls, w = WINGS[k]
    x, y, z = ROOTS[k]
    (rx, ry, rz), fold = REST[k]
    a, b, c = f"w{k}_{s}", f"w{k}_{s}_b", f"w{k}_{s}_c"
    m.bone(a, "chest", pivot=(x * sx, y, z), rotation=(rx, ry * sx, rz * sx))
    m.bone(b, a, pivot=(l1 * sx, 0, 0))
    m.bone(c, b, pivot=(l2 * sx, 0, 0))
    g = {1: 1.0, 2: 0.86, 3: 0.72}[k]
    pose = wing_pose(k, sx, fold)
    for i in range(np_):
        u = i / (np_ - 1)
        n = f"w{k}_{s}_p{i}"
        m.bone(n, c, pivot=(sx * (-0.2 + l3 * 0.98 * u), 0.5 * g, 0.55 - 0.15 * i), rotation=pose[n])
        feather(m, n, lp * (0.70 + 0.30 * math.sin(math.pi * (0.16 + 0.60 * u))), w * (1.02 - 0.20 * u))
    for i in range(ns):
        u = i / (ns - 1)
        n = f"w{k}_{s}_s{i}"
        m.bone(n, b, pivot=(sx * (0.2 + (l2 - 0.6) * u), 0.6 * g, 0.55 - 0.14 * i), rotation=pose[n])
        feather(m, n, ls * (0.80 + 0.20 * u), w * 0.92)
    for i in range(4):                                                         # Schulterfittich
        u = i / 3
        n = f"w{k}_{s}_t{i}"
        m.bone(n, a, pivot=(sx * (1.6 + (l1 - 2.2) * u), 0.5 * g, 0.5 - 0.16 * i), rotation=(-3, 7 * sx, sx * (20 - 22 * u)))
        feather(m, n, ls * (0.46 + 0.30 * u), w * 0.86)
    # Deckfedern: vier Reihen wie Dachziegel, von unten (lang) nach oben (kurz); am Handgelenk drehen sie mit den Handschwingen nach außen
    for bone, ln, count in ((a, l1, 5), (b, l2, 6), (c, l3, 4)):
        for row, (top, h, t, off, mat) in enumerate(((0.9, 7.4, 0.46, 0.0, "covert"), (0.3, 5.2, 0.60, 0.5, "covert2"), (-0.4, 3.5, 0.74, 0.0, "covert"), (-1.0, 2.1, 0.88, 0.5, "covert2"))):
            for i in range(count + 1):
                u = (i + off * 0.98) / count
                if u > 1.02:
                    continue
                tilt = {a: 12 - 12 * u, b: 2 - 8 * u, c: -8 - (52 if row == 0 else 44 if row == 1 else 34 if row == 2 else 20) * u}[bone]
                tile(m, bone, f"{bone}_{'dcba'[row]}{i}", (sx * ln * min(1.0, u), top * g, 0), sx * tilt, ln / count * 1.20, h * g * (1.0 if bone != a else 0.80 + 0.2 * u), t * g, mat)
    for bone in (b, c):                                                        # Gelenke: kleine Schließen aus Gold mit einem Stein
        box(m, bone, -0.85 * g, 0.85 * g, -1.35 * g, 0.15, -1.06 * g, 1.06 * g, "gold")
        box(m, bone, -0.42 * g, 0.42 * g, -0.95 * g, -0.25 * g, -1.24 * g, 1.24 * g, "stone")
    sbox(m, a, sx, -1.0, 1.1, -1.1 * g, 1.1 * g, -1.05 * g, 1.05 * g, "gold")


# =============================================================================================
# Waffen
# =============================================================================================

def rod(m: Model, b: str, y0: float, y1: float, r: float, mat: str):
    """Ein achteckiger Stab aus zwei Quadern."""
    k, q = r * 0.924, r * 0.56
    box(m, b, -k, k, y0, y1, -q, q, mat)
    box(m, b, -q, q, y0 + 0.01, y1 - 0.01, -k, k, mat)


def spear(m: Model):
    b = "spear"
    m.bone(b, "weapon_r")
    rod(m, b, -23.0, 25.0, 0.50, "shaft")
    rod(m, b, -4.6, 4.8, 0.64, "grip")
    for y in (-5.0, 5.2, -14.2, 15.0):
        rod(m, b, y - 0.45, y + 0.45, 0.86, "gold")
        rod(m, b, y - 0.15, y + 0.15, 1.02, "gold")
    rod(m, b, 24.6, 25.8, 0.9, "gold")
    rod(m, b, 25.6, 29.0, 0.50, "crystal")
    rod(m, b, 28.8, 30.4, 0.26, "crystal")
    rod(m, b, -24.2, -22.4, 1.00, "gold")
    box(m, b, -0.95, 0.95, -26.2, -24.0, -0.95, 0.95, "gold")
    box(m, b, -1.15, 1.15, -25.6, -24.6, -0.55, 0.55, "stone")
    # das Blatt: in der Mitte am breitesten, aus vielen Stufen; eine helle Schneide
    n = 11
    for i in range(n):
        u0, u1 = i / n, (i + 1) / n
        half = 1.75 * math.sin(math.pi * min(1.0, 0.16 + 0.84 * (u0 + u1) / 2)) ** 0.8 + 0.18
        lo, hi = -28.0 - 17.0 * u1, -28.0 - 17.0 * u0
        box(m, b, -0.36 - 0.10 * half, 0.36 + 0.10 * half, lo, hi, -half * 0.62, half * 0.62, "crystal")
        box(m, b, -0.15, 0.15, lo, hi, -half, half, "crystal_edge")
    # die goldenen Schwingen, die es halten
    for d in (-1, 1):
        for i, (ln, tilt, y) in enumerate(((10.5, 15, -25.4), (8.6, 28, -25.2), (6.8, 43, -25.0), (5.0, 60, -24.8), (3.4, 80, -24.6))):
            n_ = f"spear_w{'a' if d < 0 else 'b'}{i}"
            m.bone(n_, b, pivot=(0, y, 0.7 * d), rotation=(-tilt * d, 0, 0))
            t = 0.34 - 0.045 * i
            box(m, n_, -t, t, -ln * 0.70, 0.3, *sorted((-0.35 * d, 0.85 * d)), "gold")
            box(m, n_, -t * 0.8, t * 0.8, -ln * 0.90, -ln * 0.69, *sorted((-0.15 * d, 0.68 * d)), "gold")
            box(m, n_, -t * 0.6, t * 0.6, -ln, -ln * 0.89, *sorted((0.05 * d, 0.45 * d)), "gold")


def sword(m: Model):
    b = "sword"
    m.bone(b, "weapon_r")
    rod(m, b, -3.4, 4.4, 0.52, "grip")
    for y in (-1.6, 0.4, 2.4):
        rod(m, b, y - 0.16, y + 0.16, 0.62, "gold")
    rod(m, b, 4.2, 5.4, 0.86, "gold")
    box(m, b, -0.62, 0.62, 5.2, 6.3, -0.62, 0.62, "stone")
    box(m, b, -0.80, 0.80, -5.4, -3.2, -1.2, 1.2, "gold")
    box(m, b, -0.98, 0.98, -4.8, -3.8, -0.5, 0.5, "stone")
    for d in (-1, 1):
        for i, (ln, tilt) in enumerate(((7.4, 58), (6.0, 76), (4.6, 94), (3.2, 114))):
            n = f"sword_w{'a' if d < 0 else 'b'}{i}"
            m.bone(n, b, pivot=(0, -4.5 + 0.35 * i, 0.9 * d), rotation=(-tilt * d, 0, 0))
            t = 0.34 - 0.05 * i
            box(m, n, -t, t, -ln * 0.70, 0.3, *sorted((-0.35 * d, 0.75 * d)), "gold")
            box(m, n, -t * 0.7, t * 0.7, -ln, -ln * 0.69, *sorted((-0.1 * d, 0.5 * d)), "gold")
    m.bone("light", b, pivot=(0, -5.2, 0))
    n, ln = 14, 36.0
    for i in range(n):
        u = (i + 0.5) / n
        half = (1.45 + 0.35 * math.sin(math.pi * min(1.0, u * 1.35))) * (1.0 if u < 0.72 else 1.0 - ((u - 0.72) / 0.28) ** 1.4 * 0.78)
        lo, hi = -ln * (i + 1) / n, -ln * i / n
        box(m, "light", -0.30, 0.30, lo, hi, -half * 0.5, half * 0.5, "light_core")
        box(m, "light", -0.16, 0.16, lo, hi, -half, half, "light_edge")
    box(m, "light", -0.10, 0.10, -ln - 1.4, -ln, -0.22, 0.22, "light_edge")


def orb(m: Model):
    """Die Weltkugel: runde Scheiben, ein schräger Ring, ein kleiner Mond."""
    b = "orb"
    m.bone(b, "weapon_l")
    r, n = 3.3, 11
    for i in range(n):
        y0, y1 = -r + 2 * r * i / n, -r + 2 * r * (i + 1) / n
        ym = (y0 + y1) / 2
        q = math.sqrt(max(0.05, r * r - ym * ym))
        for fx, fz in ((0.985, 0.34), (0.90, 0.60), (0.60, 0.90), (0.34, 0.985)):
            box(m, b, -q * fx, q * fx, y0, y1, -q * fz, q * fz, "world")
    m.bone("orb_ring", b, rotation=(20, 0, 14))
    for i in range(20):
        n_ = f"orb_r{i}"
        m.bone(n_, "orb_ring", rotation=(0, i * 18, 0))
        box(m, n_, -0.86, 0.86, -0.09, 0.09, -5.5, -4.6, "ring_thin")
    m.bone("moon", b, pivot=(0, 0, 0), rotation=(-14, 50, 0))
    box(m, "moon", -0.5, 0.5, -0.75, 0.75, -7.3, -6.3, "moon")
    box(m, "moon", -0.75, 0.75, -0.5, 0.5, -7.3, -6.3, "moon")


# =============================================================================================
# Leib
# =============================================================================================

def hand(m: Model, s: str, sx: int):
    """Die Faust um einen Schaft (der längs z durch sie geht): Handfläche, vier gepanzerte Finger, Daumen."""
    h = f"fist_{s}"
    m.bone(h, f"hand_{s}")
    box(m, h, -1.15, 1.15, -0.2, 1.35, -1.40, 1.40, "glove")
    sbox(m, h, sx, 0.55, 1.38, -0.15, 1.9, -1.45, 1.45, "gauntlet")
    for i in range(4):
        z = -1.24 + 0.62 * i
        box(m, h, -1.05, 1.15 if sx > 0 else 1.05, 1.15, 2.15, z + 0.03, z + 0.59, "gauntlet")
        sbox(m, h, sx, -1.18, -0.45, 0.65, 2.05, z + 0.05, z + 0.57, "gauntlet")
    sbox(m, h, sx, -1.35, -0.55, -0.1, 0.9, -1.75, -1.05, "gauntlet")


def palm(m: Model, s: str, sx: int):
    """Die offene Hand, über der die Weltkugel schwebt: Die Finger zeigen nach vorn und sind leicht gekrümmt."""
    h = f"open_{s}"
    m.bone(h, f"hand_{s}")
    box(m, h, -1.15, 1.15, 0.0, 2.2, -0.45, 0.45, "glove")
    box(m, h, -1.25, 1.25, 0.1, 2.0, 0.15, 0.62, "gauntlet")
    for i in range(4):
        f = f"finger_{s}{i}"
        m.bone(f, h, pivot=(-0.90 + 0.60 * i, 2.1, 0.0), rotation=(-16 - 4 * (i % 2), 0, 5 - 3.4 * i))
        ln = (1.35, 1.6, 1.55, 1.25)[i]
        box(m, f, -0.27, 0.27, 0, ln, -0.27, 0.27, "gauntlet")
        m.bone(f + "b", f, pivot=(0, ln, 0), rotation=(-26, 0, 0))
        box(m, f + "b", -0.22, 0.22, -0.1, ln * 0.8, -0.22, 0.22, "gauntlet")
    t = f"finger_{s}t"
    m.bone(t, h, pivot=(-1.1 * sx, 0.7, -0.1), rotation=(-24, 0, 44 * sx))
    box(m, t, -0.30, 0.30, 0, 1.7, -0.30, 0.30, "gauntlet")


#: Länge und Farbe von Haar und Bart je Kopf
KOEPFE = ("a", "b", "c", "d")


def torso(m: Model):
    """Brust, Bauch und Rücken: ein Muskelpanzer. Die Brustmuskeln sind breit und flach und enden in einer klaren Kante, darunter sechs Bauchmuskeln."""
    box(m, "chest", -4.7, 4.7, -7.3, 0.3, -2.1, 2.1, "robe")
    box(m, "belly", -3.35, 3.35, -5.6, 0.4, -1.85, 1.85, "robe")
    box(m, "hips", -3.45, 3.45, -1.2, 2.4, -2.0, 2.0, "robe")
    box(m, "neck", -1.85, 1.85, -2.7, 1.2, -1.60, 1.65, "skin")
    b = "plate_chest"
    m.bone(b, "chest")
    box(m, b, -5.15, 5.15, -6.7, -3.4, -2.40, 2.55, "ivory")
    box(m, b, -4.80, 4.80, -3.5, -1.5, -2.30, 2.45, "ivory")
    box(m, b, -4.25, 4.25, -1.6, 0.25, -2.15, 2.30, "ivory")
    for s, sx in (("r", -1), ("l", 1)):
        # der Nackenmuskel, vom Hals schräg zur Schulter
        n = f"trap_{s}"
        m.bone(n, "chest", pivot=(1.0 * sx, -8.9, 0.25), rotation=(0, 0, 27 * sx))
        sbox(m, n, sx, 0.0, 4.4, 0.0, 1.8, -1.45, 1.55, "skin")
        # Brustmuskel
        p = f"pec_{s}"
        m.bone(p, b, pivot=(0.10 * sx, -4.6, -2.40), rotation=(-5, 6 * sx, 0))
        sbox(m, p, sx, 0.0, 4.85, -1.75, 0.75, -0.80, 0.9, "ivory_fine")
        sbox(m, p, sx, 0.20, 4.55, 0.70, 1.40, -0.68, 0.8, "ivory_fine")
        sbox(m, p, sx, 0.55, 3.9, 1.32, 1.72, -0.48, 0.7, "gold")
        sbox(m, p, sx, 0.9, 5.05, -2.05, -1.65, -0.92, 0.3, "gold")
        # die obersten Bauchmuskeln und der Sägemuskel an den Rippen
        sbox(m, b, sx, 0.13, 2.05, -2.55, -0.10, -2.78, -2.0, "ivory_fine")
        for i in range(2):
            n = f"rib_{s}{i}"
            m.bone(n, b, pivot=(2.3 * sx, -2.5 + 1.3 * i, 0), rotation=(0, 0, -22 * sx))
            sbox(m, n, sx, 0.0, 2.15 - 0.2 * i, 0.0, 1.02, -2.58, 2.0, "lame")
            sbox(m, n, sx, 0.0, 2.20 - 0.2 * i, 0.94, 1.12, -2.66, 2.0, "gold")
        # Strahlen des Sonnensteins
        for i, (r, ln) in enumerate(((20, 1.5), (52, 2.3), (86, 2.7), (118, 2.0), (150, 1.4))):
            n = f"beam_{s}{i}"
            m.bone(n, b, pivot=(0, -4.6, -3.25), rotation=(0, 0, r * sx))
            box(m, n, -0.15, 0.15, -1.1 - ln, -0.9, -0.16, 0.25, "gold")
        # Rückenmuskeln
        box(m, b, *sorted((0.5 * sx, 3.9 * sx)), -6.5, -2.6, 2.3, 3.0, "ivory_back")
        box(m, b, *sorted((0.5 * sx, 3.2 * sx)), -2.7, 0.0, 2.1, 2.75, "ivory_back")
    for i in range(4):
        n = f"mount{i}"
        m.bone(n, b, pivot=(0, -4.6, -3.3), rotation=(0, 0, i * 45))
        box(m, n, -0.56, 0.56, -1.36, 1.36, -0.22, 0.7, "gold")
    for i in range(2):
        n = f"sunstone{i}"
        m.bone(n, b, pivot=(0, -4.6, -3.5), rotation=(0, 0, i * 45))
        box(m, n, -0.76, 0.76, -0.76, 0.76, -0.26 - 0.06 * i, 0.3, "sunstone")
    box(m, b, -0.34, 0.34, -6.9, 0.2, 2.6, 3.25, "gold")
    for k, (x, y, z) in ROOTS.items():
        for sx in (-1, 1):
            box(m, b, sx * x - 0.95, sx * x + 0.95, y - 0.85, y + 0.85, z - 0.2, z + 0.85, "gold")
    # ein schmaler Halsring, der Hals bleibt frei
    b = "gorget"
    m.bone(b, "chest")
    box(m, b, -3.0, 3.0, -7.25, -6.55, -2.45, 2.3, "gold")
    box(m, b, -0.5, 0.5, -7.6, -6.5, -2.75, -2.2, "stone")
    # Bauch: sechs Muskeln, an den Flanken schräge Schienen
    b = "plate_belly"
    m.bone(b, "belly")
    box(m, b, -3.55, 3.55, -5.5, 0.1, -2.00, 2.10, "ivory")
    for s, sx in (("r", -1), ("l", 1)):
        for y0, y1, w, t in ((-5.45, -3.80, 1.95, 2.62), (-3.62, -2.02, 1.88, 2.66), (-1.84, -0.20, 1.72, 2.58)):
            sbox(m, b, sx, 0.13, w, y0, y1, -t, -1.9, "ivory_fine")
        for i in range(4):
            n = f"lame_{s}{i}"
            m.bone(n, b, pivot=(1.95 * sx, -5.3 + 1.32 * i, 0), rotation=(0, 0, -26 * sx))
            sbox(m, n, sx, 0.0, 1.95, 0.0, 1.02, -2.34, 2.14, "lame")
            sbox(m, n, sx, 0.0, 2.0, 0.94, 1.12, -2.42, 2.2, "gold")


def kilt(m: Model):
    """Gürtel, Kriegsrock aus Streifen mit goldenen Spitzen, schmaler Schurz, Umhang."""
    box(m, "hips", -3.80, 3.80, -1.5, 0.45, -2.45, 2.45, "belt")
    for i in range(4):
        n = f"buckle{i}"
        m.bone(n, "hips", pivot=(0, -0.5, -2.6), rotation=(0, 0, i * 45))
        box(m, n, -0.52, 0.52, -1.35, 1.35, -0.25, 0.4, "gold")
    box(m, "hips", -0.60, 0.60, -1.1, 0.1, -3.12, -2.7, "sunstone")
    # (die Streifen hängen an Schurz und Rock: Hebt er ein Bein, weichen sie ihm aus)
    for s, z, turn in (("f", -0.10, -15), ("b", 0.35, 11)):
        for i in range(7):
            x = -3.15 + 1.05 * i
            n = f"strap_{s}{i}"
            m.bone(n, f"skirt_{s}", pivot=(x, -0.15, z), rotation=(turn, 0, -2.6 * (i - 3)))
            ln = 5.4 - 0.25 * abs(i - 3)
            box(m, n, -0.47, 0.47, 0, ln, -0.16, 0.16, "strap")
            box(m, n, -0.52, 0.52, ln - 0.95, ln + 0.15, -0.22, 0.22, "gold")
            box(m, n, -0.20, 0.20, 1.2, 1.6, -0.27, 0.27, "gold")
            box(m, n, -0.20, 0.20, 2.7, 3.1, -0.27, 0.27, "gold")
    box(m, "skirt_f", -1.30, 1.30, -0.3, 5.7, -0.24, 0.16, "tabard")
    box(m, "skirt_f2", -1.30, 1.30, -0.1, 4.6, -0.23, 0.15, "tabard_low")
    for i in range(5):
        box(m, "skirt_f2", -1.22 + 0.56 * i, -1.02 + 0.56 * i, 4.5, 5.3 + (0.4 if i == 2 else 0.15 if i in (1, 3) else 0.0), -0.16, 0.08, "gold")
    box(m, "skirt_b", -3.0, 3.0, -0.3, 3.7, -0.10, 0.12, "robe_back")
    box(m, "skirt_b2", -3.1, 3.1, -0.1, 2.2, -0.11, 0.11, "robe_back")
    for s, sx in (("r", -1), ("l", 1)):
        parent, at, turn = "chest", (3.9 * sx, -6.6, 2.5), (3, 9 * sx, -6 * sx)
        for i, w in enumerate((2.2, 2.6, 3.0, 3.4)):
            n = f"cloak_{s}{i + 1}"
            m.bone(n, parent, pivot=at, rotation=turn)
            box(m, n, -w, w, -0.1, 7.5, -0.16 - 0.01 * i, 0.16 + 0.01 * i, "cloak_hem" if i == 3 else "cloak")
            parent, at, turn = n, (0, 7.3, 0), (2, 0, 0)
        # Hüftschutz: breite Platten aus Schmelz
        t = f"tasset_{s}"
        for i, (zz, ln, tilt) in enumerate(((-1.45, 5.0, 10), (1.55, 4.7, -10), (0.05, 6.4, 0))):
            n = f"{t}_{i}"
            m.bone(n, t, pivot=((0.15 + (0.16 if i == 2 else 0.0)) * sx, -1.3, zz), rotation=(tilt, 0, -7 * sx))
            for lo, hi, k in ((0, 0.66, 1.0), (0.65, 0.86, 0.84), (0.85, 1.0, 0.55)):
                sbox(m, n, sx, -0.20, 0.42, ln * lo, ln * hi, -1.45 * k, 1.45 * k, "ivory_fine" if lo == 0 else "ivory_leaf")
            sbox(m, n, sx, 0.24, 0.58, 0.1, ln * 0.94, -0.14, 0.14, "gold")


def limbs(m: Model):
    for s, sx in (("r", -1), ("l", 1)):
        a, f, q = f"arm_{s}", f"forearm_{s}", f"shoulder_{s}"
        # der bloße Oberarm: Bizeps vorn, Trizeps hinten, darüber ein goldener Reif
        box(m, a, -1.75, 1.75, -1.3, 7.0, -1.75, 1.75, "skin")
        box(m, a, -1.45, 1.45, 1.6, 5.1, -2.25, -1.6, "skin")
        box(m, a, -1.10, 1.10, 2.1, 4.6, -2.50, -2.1, "skin")
        box(m, a, -1.45, 1.45, 1.1, 4.7, 1.6, 2.20, "skin")
        sbox(m, a, sx, 1.6, 2.05, 0.9, 4.2, -1.3, 1.3, "skin")
        box(m, a, -1.98, 1.98, 5.35, 6.15, -2.0, 2.0, "gold")
        sbox(m, a, sx, 1.7, 2.3, 5.3, 6.2, -0.5, 0.5, "stone")
        # Schulter: vier mächtige Lagen, dazu drei kurze Schwungfedern aus Schmelz
        for i, (x0, x1, y0, y1, zz) in enumerate(((-2.3, 2.5, -3.1, -1.0, 2.75), (-1.6, 3.2, -1.4, 0.6, 2.95), (-0.5, 3.5, 0.2, 1.9, 2.75), (0.5, 3.4, 1.5, 3.0, 2.3))):
            sbox(m, q, sx, x0, x1, y0, y1, -zz, zz, "ivory_fine")
            sbox(m, q, sx, x0 + 0.1, x1 + 0.12, y1 - 0.18, y1 + 0.12, -zz - 0.10, zz + 0.10, "gold")
        sbox(m, q, sx, -2.5, 1.3, -3.65, -2.95, -1.8, 1.8, "gold")
        box(m, q, sx * 1.1 - 0.7, sx * 1.1 + 0.7, -2.5, -1.1, -3.2, -2.6, "stone")
        for i, (ln, tilt, yaw, zz) in enumerate(((6.6, 52, 8, 0.5), (5.4, 40, 26, 1.2), (4.2, 28, 44, 1.8))):
            n = f"blade_{s}{i}"
            m.bone(n, q, pivot=(1.7 * sx, -2.9, zz), rotation=(-yaw, 0, tilt * sx))
            for lo, hi, k in ((0, 0.16, 0.8), (0.15, 0.62, 1.0), (0.61, 0.84, 0.78), (0.83, 1.0, 0.42)):
                box(m, n, -0.20, 0.20, -ln * hi, 0.3 if lo == 0 else -ln * lo, -1.15 * k, 1.15 * k, "ivory_leaf")
            box(m, n, -0.28, 0.28, -ln * 0.90, 0.2, -0.14, 0.14, "gold")
        # Ellbogen, Unterarm mit schwerer Schiene
        box(m, f, -1.62, 1.62, -0.6, 6.2, -1.62, 1.62, "skin")
        box(m, f, -1.95, 1.95, 1.3, 3.8, -1.95, 1.95, "ivory_fine")
        box(m, f, -1.85, 1.85, 3.7, 6.0, -1.85, 1.85, "ivory_fine")
        for y in (1.05, 3.55, 5.8):
            box(m, f, -2.10, 2.10, y, y + 0.42, -2.10, 2.10, "gold")
        sbox(m, f, sx, 1.8, 2.25, 1.9, 3.3, -0.55, 0.55, "stone")
        for i, (ln, y) in enumerate(((4.0, 1.9), (3.1, 3.1))):
            n = f"fin_{s}{i}"
            m.bone(n, f, pivot=(1.75 * sx, y, 1.0), rotation=(28, 0, 26 * sx))
            box(m, n, -0.18, 0.18, -ln * 0.74, 0.3, -0.62, 0.62, "ivory_leaf")
            box(m, n, -0.14, 0.14, -ln, -ln * 0.72, -0.34, 0.34, "gold")
        hand(m, s, sx)
    palm(m, "l", 1)
    for s, sx in (("r", -1), ("l", 1)):
        t, n, f = f"thigh_{s}", f"shin_{s}", f"foot_{s}"
        box(m, t, -2.00, 2.00, -0.6, 9.0, -2.00, 2.00, "skin")
        box(m, t, -1.60, 1.60, 1.6, 6.6, -2.45, -1.9, "skin")
        box(m, t, -2.15, 2.15, 6.1, 6.7, -2.25, 2.1, "gold")
        box(m, n, -1.70, 1.70, -0.5, 8.4, -1.70, 1.75, "skin")
        box(m, n, -1.60, 1.60, -1.7, 1.0, -2.65, -1.3, "gold")
        box(m, n, -0.60, 0.60, -1.1, 0.3, -3.05, -2.5, "stone")
        box(m, n, -1.95, 1.95, 1.0, 4.8, -2.20, 2.15, "ivory_fine")
        box(m, n, -1.80, 1.80, 4.7, 7.6, -2.00, 1.9, "ivory_fine")
        box(m, n, -0.26, 0.26, 0.8, 7.7, -2.50, -1.9, "gold")
        for y in (0.8, 7.2):
            box(m, n, -2.08, 2.08, y, y + 0.46, -2.34, 2.28, "gold")
        for i in range(3):
            q = f"heel_{s}{i}"
            m.bone(q, f, pivot=(1.6 * sx, -0.4, 0.9), rotation=(38 + 22 * i, 0, 20 * sx))
            ln = 4.6 - 1.0 * i
            box(m, q, -0.15, 0.15, -ln * 0.74, 0.3, -0.54, 0.54, "ivory_leaf")
            box(m, q, -0.12, 0.12, -ln, -ln * 0.72, -0.30, 0.30, "gold")
        box(m, f, -1.75, 1.75, -0.9, 1.6, -1.95, 1.95, "ivory_fine")
        box(m, f, -1.65, 1.65, 0.1, 1.6, -3.7, -1.8, "ivory_fine")
        box(m, f, -1.40, 1.40, 0.6, 1.58, -4.9, -3.6, "gold")


def kopf_(m: Model, art: str):
    """Ein Männerkopf: breiter Kiefer, kantiges Kinn, schwere Brauen; Haar und Bart je nach ``art``."""
    box(m, "head", -3.10, 3.10, -7.4, -1.9, -3.25, 3.1, "face")
    box(m, "head", -2.98, 2.98, -2.0, -0.7, -3.27, 2.4, "face")
    box(m, "head", -2.40, 2.40, -0.8, 0.0, -3.30, 1.5, "face")
    box(m, "head", -1.30, 1.30, -0.95, 0.15, -3.62, -2.0, "face")
    m.bone("nose", "head")
    box(m, "nose", -0.42, 0.42, -4.75, -3.0, -3.62, -3.1, "face")
    box(m, "nose", -0.68, 0.68, -3.15, -2.52, -3.86, -3.1, "face")
    m.bone("lashes", "head")
    for s, sx in (("r", -1), ("l", 1)):
        # schwere Brauen, zur Nase hin tiefer
        m.bone(f"brow_{s}", "head", pivot=(1.62 * sx, -5.02, -3.25), rotation=(0, 0, -9 * sx))
        box(m, f"brow_{s}", -1.22, 1.22, -0.26, 0.20, -0.36, 0.25, "brow")
        sbox(m, "lashes", sx, 0.66, 2.50, -4.72, -4.46, -3.34, -3.1, "lash")
        # Ohren
        sbox(m, "head", sx, 3.0, 3.52, -4.9, -3.0, -0.7, 0.6, "skin")
    lang = art in "cd"
    # oben: dichtes Haar, aus der Stirn nach hinten gekämmt
    box(m, "head", -3.24, 3.24, -8.0, -7.0, -3.1, 3.3, "hair")
    box(m, "head", -2.7, 2.7, -8.6, -7.9, -2.5, 2.9, "hair")
    box(m, "head", -1.8, 1.8, -9.0, -8.5, -1.9, 2.2, "hair")
    box(m, "head", -3.3, 3.3, -7.6, -2.6 if lang else -3.0, 2.6, 3.55, "hair")
    # drei Reihen Strähnen: vorn steigen sie aus dem Reif auf und legen sich nach hinten, in der Mitte am höchsten
    for reihe, (z0, y0, zahl, weit, hoch, lang_, kipp) in enumerate(((-3.0, -7.0, 7, 2.85, 2.35, 2.9, -14), (-1.3, -7.9, 6, 2.55, 1.9, 3.0, -26), (0.5, -8.1, 5, 2.1, 1.5, 3.1, -40))):
        for i in range(zahl):
            u = 2.0 * i / (zahl - 1) - 1.0
            h_ = hoch * (1.0 - 0.52 * u * u) + (0.18 if i % 2 else 0.0)
            n = f"fringe{reihe}{i}"
            m.bone(n, "head", pivot=(weit * u, y0, z0 + 0.25 * u * u), rotation=(kipp - 5 * (i % 2), 0, 11 * u))
            box(m, n, -0.54, 0.54, -h_, 0.3, -0.30, 0.42, "hair")
            m.bone(n + "b", n, pivot=(0, -h_ + 0.12, 0.02), rotation=(-58 + 0.5 * kipp, 0, -4 * u))
            box(m, n + "b", -0.52, 0.52, -lang_ * 0.72, 0.15, -0.28, 0.38, "hair")
            box(m, n + "b", -0.36, 0.36, -lang_, -lang_ * 0.70, -0.20, 0.28, "hair")
    for s, sx in (("r", -1), ("l", 1)):
        sbox(m, "head", sx, 2.9, 3.36, -7.5, -4.7, -2.9, 3.1, "hair")
        sbox(m, "head", sx, 2.9, 3.34, -4.8, -3.2, 0.6, 3.1, "hair")
        if art != "a":
            sbox(m, "head", sx, 2.9, 3.30, -4.8, -1.6, -2.7, -0.7, "hair")                     # Koteletten, laufen in den Bart
        else:
            sbox(m, "head", sx, 2.9, 3.28, -4.8, -3.7, -2.2, -0.7, "hair")
    if lang:
        # schulterlang, hinter den Ohren, im Nacken schwer
        ends = (3, 3.5, 2) if art == "c" else (4, 4.4, 3)
        for name, x, w0, w1, count, ln in (("hair", 0.0, 2.5, 2.0, ends[0], ends[1]), ("hairr", -2.8, 1.0, 0.7, ends[2], ends[1]), ("hairl", 2.8, 1.0, 0.7, ends[2], ends[1])):
            parent, at = "head", (x, -2.9, 2.9)
            for i in range(count):
                n = f"{name}{i + 1}"
                m.bone(n, parent, pivot=at, rotation=((7, 0, 0) if i == 0 else (0, 0, 0)))
                w = w0 + (w1 - w0) * i / max(1, count - 1)
                box(m, n, -w, w, 0, ln + 0.1, -0.70 + 0.04 * i, 0.80 - 0.04 * i, "hair")
                if i == count - 1:
                    box(m, n, -w * 0.62, w * 0.62, ln, ln + 1.1, -0.4, 0.5, "hair")
                parent, at = n, (0, ln, 0)
    if art != "a":
        # der Bart: Wangen, Oberlippe, Kinn; der Mund bleibt frei
        dick = {"b": 0.0, "c": 0.18, "d": 0.24}[art]
        for s, sx in (("r", -1), ("l", 1)):
            sbox(m, "head", sx, 2.45, 3.16 + dick, -2.3, 0.02, -3.46 - dick, -0.2, "beard")
            sbox(m, "head", sx, 1.55, 2.6, -1.75, 0.22 + dick, -3.52 - dick, -2.2, "beard")
            m.bone(f"schnauz_{s}", "head", pivot=(0.15 * sx, -2.36, -3.4), rotation=(0, 0, 15 * sx))
            sbox(m, f"schnauz_{s}", sx, -0.1, 1.95, -0.24, 0.34 + dick, -0.34 - dick, 0.3, "beard")
        box(m, "head", -1.7, 1.7, -1.05, 0.55 + dick * 2, -3.86 - dick, -1.6, "beard")
        box(m, "head", -2.5, 2.5, -0.25, 0.60 + dick * 2, -3.3, 0.6, "beard")
    if art in "cd":
        # er fällt auf die Brust und liegt über dem Harnisch: eine breite Mitte, seitlich je eine Strähne; jedes Glied schmaler
        parent, at = "head", (0, 0.35, -3.35)
        glieder = ((2.0, 2.2), (1.55, 2.0)) if art == "c" else ((2.2, 2.6), (1.95, 2.6), (1.6, 2.5), (1.1, 2.3))
        for i, (w, ln) in enumerate(glieder):
            n = f"bart{i + 1}"
            m.bone(n, parent, pivot=at, rotation=((-15, 0, 0) if i == 0 else (7, 0, 0)))
            box(m, n, -w, w, -0.35, ln + 0.1, -0.70 + 0.06 * i, 0.85 - 0.08 * i, "beard")
            box(m, n, -w * 0.52, w * 0.52, -0.2, ln + 0.12, -1.02 + 0.08 * i, -0.5, "beard")
            for sx in (-1, 1):
                q = f"{n}{'l' if sx > 0 else 'r'}"
                m.bone(q, n, pivot=(w * 0.80 * sx, 0.1, -0.25), rotation=(0, 0, -7 * sx))
                box(m, q, -0.42, 0.42, -0.2, ln * (1.10 - 0.06 * i), -0.60, 0.5, "beard")
            if i == len(glieder) - 1:
                box(m, n, -w * 0.62, w * 0.62, ln, ln + 1.0, -0.60, 0.45, "beard")
                box(m, n, -w * 0.28, w * 0.28, ln + 0.9, ln + 1.7, -0.45, 0.30, "beard")
            parent, at = n, (0, ln, 0)
        if art == "d":
            box(m, "bart3", -1.95, 1.95, 1.5, 2.15, -1.05, 0.85, "gold")
    # der geflügelte Reif: breit wie ein Helmreif, je Seite drei kräftige Schwungfedern
    b = "circlet"
    m.bone(b, "head", pivot=(0, -6.35, 0), rotation=(-3, 0, 0))
    box(m, b, -3.60, 3.60, -0.42, 0.42, -3.95, -3.3, "gold")
    box(m, b, -3.75, 3.75, -0.42, 0.42, 3.0, 3.95, "gold")
    for s, sx in (("r", -1), ("l", 1)):
        sbox(m, b, sx, 3.3, 3.92, -0.42, 0.42, -3.8, 3.7, "gold")
        for i, (ln, tilt, out) in enumerate(((8.4, 66, 12), (7.0, 52, 15), (5.4, 38, 18))):
            n = f"headwing_{s}{i}"
            m.bone(n, b, pivot=(3.85 * sx, 0.3 - 0.12 * i, -0.9 + 0.5 * i), rotation=(-tilt, 0, out * sx))
            for lo, hi, k in ((0, 0.16, 0.7), (0.15, 0.62, 1.0), (0.61, 0.82, 0.78), (0.81, 1.0, 0.42)):
                box(m, n, -0.18 + 0.01 * i, 0.18 - 0.01 * i, -ln * hi, 0.35 if lo == 0 else -ln * lo, -0.95 * k, 0.95 * k, "ivory_leaf")
            box(m, n, -0.24, 0.24, -ln * 0.86, 0.3, -0.12, 0.12, "gold")
        box(m, b, sx * 3.95 - 0.50, sx * 3.95 + 0.50, -0.95, 0.95, -1.9, -0.1, "gold")
        box(m, b, sx * 3.95 - 0.65, sx * 3.95 + 0.65, -0.55, 0.55, -1.5, -0.5, "stone")
    box(m, b, -0.85, 0.85, -1.0, 0.80, -4.25, -3.6, "gold")
    box(m, b, -0.50, 0.50, -0.70, 0.50, -4.50, -4.0, "sunstone")
    for i, (x, ln, tilt) in enumerate(((0.0, 2.6, 0), (-0.55, 1.8, -28), (0.55, 1.8, 28))):
        n = f"crest{i}"
        m.bone(n, b, pivot=(x, -0.75, -3.9), rotation=(-8, 0, tilt))
        box(m, n, -0.26, 0.26, -ln * 0.66, 0.2, -0.16, 0.18, "gold")
        box(m, n, -0.14, 0.14, -ln, -ln * 0.64, -0.12, 0.14, "gold")


def build(kopf: str = "b") -> Model:
    m = Model("schrolli", 512, 512)
    m.tex_res = 3
    m.kopf = kopf
    skeleton(m)
    torso(m)
    kilt(m)
    limbs(m)
    kopf_(m, kopf)

    # ================================================================== der Strahlenkranz: ein doppelter Ring, dazwischen Kugeln, außen Strahlen (die sich drehen)
    b = "halo"
    m.bone(b, "chest", pivot=(0, -17.2, 8.0), rotation=(-3, 0, 0))
    m.bone("halo_rays", b)
    m.bone("halo_in", b)
    n_ = 32
    for i in range(n_):
        n = f"halo_a{i}"
        m.bone(n, b, rotation=(0, 0, i * 360 / n_))
        box(m, n, -0.98, 0.98, -9.75, -9.05, -0.28, 0.28, "halo")
        n = f"halo_r{i}"
        m.bone(n, "halo_rays", rotation=(0, 0, i * 360 / n_))
        ln = 6.4 if i % 8 == 0 else 4.2 if i % 4 == 0 else 2.6 if i % 2 == 0 else 1.3
        box(m, n, -0.34, 0.34, -9.9 - ln * 0.55, -9.7, -0.15, 0.15, "halo_ray")
        box(m, n, -0.16, 0.16, -9.9 - ln, -9.8 - ln * 0.53, -0.11, 0.11, "halo_ray")
        if i % 2 == 0:
            n = f"halo_i{i}"
            m.bone(n, "halo_in", rotation=(0, 0, i * 360 / n_))
            box(m, n, -1.48, 1.48, -7.45, -7.12, -0.16, 0.16, "halo_thin")
            if i % 4 == 0:
                box(m, n, -0.44, 0.44, -8.65, -7.77, -0.40, 0.40, "halo_gem")
                box(m, n, -0.62, 0.62, -8.42, -8.00, -0.30, 0.30, "halo_gem")

    for k in WINGS:
        mirror(lambda s, sx: wing(m, k, s, sx))
    spear(m)
    sword(m)
    orb(m)
    # ================================================================== Räder voller Augen, Flammenkrone
    for j, (r, count, tilt) in enumerate(((23.0, 32, (62, 0, 20)), (28.0, 40, (70, 0, -24)), (33.5, 48, (80, 0, 6)))):
        w = f"wheel{j + 1}"
        m.bone(w, "root", pivot=(0, 0.0, 0), rotation=tilt)
        m.bone(w + "t", w)                                                       # (daran dreht es sich)
        half = math.pi * r / count
        for i in range(count):
            n = f"{w}_{i}"
            m.bone(n, w + "t", rotation=(0, 0, i * 360 / count))
            for d in (-1, 1):                                                       # zwei schmale Reifen nebeneinander
                box(m, n, -half * 1.03, half * 1.03, -r - 0.34, -r + 0.34, *sorted((0.62 * d, 1.06 * d)), "wheel_rim")
            if i % 4 == 0:                                                          # dazwischen große Augen …
                box(m, n, -1.55, 1.55, -r - 1.05, -r + 1.05, -0.55, 0.55, "wheel_eye")
                box(m, n, -1.05, 1.05, -r - 1.45, -r + 1.45, -0.45, 0.45, "gold")
                for d in (-1, 1):                                                    # … mit zwei kleinen Schwingen
                    q = f"{n}{'a' if d < 0 else 'b'}"
                    m.bone(q, n, pivot=(1.5 * d, -r, 0), rotation=(0, 0, 90 * d - 24 * d))
                    box(m, q, -0.55, 0.55, -2.9, 0.2, -0.14, 0.14, "ivory_leaf")
                    box(m, q, -0.28, 0.28, -3.8, -2.8, -0.12, 0.12, "ivory_leaf")
            elif i % 4 == 2:                                                        # … und kleine Streben mit Steinen
                box(m, n, -0.32, 0.32, -r - 0.30, -r + 0.30, -0.9, 0.9, "gold")
                box(m, n, -0.50, 0.50, -r - 0.62, -r + 0.62, -0.42, 0.42, "stone")
    m.bone("flames", "circlet", pivot=(0, -0.3, 0))
    for i in range(18):
        n = f"flame{i}"
        ln = (7.0, 4.2, 5.6, 3.4, 6.2, 3.8)[i % 6]
        m.bone(n, "flames", rotation=(0, i * 20, 0))
        q = f"flame{i}b"
        m.bone(q, n, pivot=(0, 0, -3.85), rotation=(9, 0, 0))
        for lo, hi, k in ((0, 0.34, 1.0), (0.33, 0.60, 0.80), (0.59, 0.82, 0.50), (0.81, 1.0, 0.24)):
            box(m, q, -0.72 * k, 0.72 * k, -ln * hi, 0.3 if lo == 0 else -ln * lo, -0.26 * k - 0.05, 0.26 * k + 0.05, "flame")
    return m


WHEELS = ("wheel1", "wheel2", "wheel3")


# =============================================================================================
# Farben der drei Gestalten
# =============================================================================================

CREATOR = {
    "ivory": stops("#7d7361", "#b0a58d", "#d8cfb8", "#f0eadb", "#fcf9f0", "#ffffff"),
    "gold": stops("#7a4a10", "#b0761e", "#dca238", "#f6c858", "#ffe38c", "#fff4c4", "#ffffff"),
    "night": stops("#070b26", "#0e1740", "#18275f", "#263c82", "#3c5ca6", "#6a8ecb"),
    "feather": stops("#b9b6c4", "#d6d3dc", "#ebe8ec", "#f8f6f4", "#ffffff"),
    "tip": stops("#c08a28", "#e6b548", "#fbd978", "#ffefb8", "#fff8de"),
    "hair": stops("#a8742e", "#cf9c48", "#ecc470", "#fbe2a0", "#fff6da"),
    "skin": stops("#6e4430", "#9a664a", "#c48c68", "#e0ae88", "#f2cca8", "#ffe8d0"),
    "eye": stops("#8a5408", "#d8961c", "#ffd35a", "#fff2b8", "#ffffff"),
    "stone": stops("#0a2a6a", "#1a58b4", "#3d92e6", "#8fd0ff", "#e8faff"),
    "sun": stops("#b04a06", "#ee8a12", "#ffbe38", "#ffe784", "#fffde6"),
    "sea": stops("#0a2c5c", "#144a86", "#2470b2", "#4a9ad2"),
    "land": stops("#2c5a24", "#4a8436", "#76a84c", "#c8b878"),
}
#: Wahre Gestalt: Nacht und Sterne, die Schwingen schillern
TRUE = CREATOR | {
    "ivory": stops("#0c0a26", "#1a1646", "#2e2670", "#4a3e9c", "#7868c8", "#c0b4f4"),
    "gold": stops("#4a3a5a", "#8a7098", "#c0a8c8", "#e6d4e2", "#fbf0f4", "#ffffff", "#ffffff"),
    "night": stops("#05040f", "#100a2c", "#28135a", "#55208c", "#9a3cb8", "#e080dc"),
    "feather": stops("#2a2462", "#5148a4", "#8c84dc", "#c4c4fa", "#f2f0ff"),
    "tip": stops("#4ad8e8", "#7ce8f4", "#b4f4fa", "#f0c0f4", "#ffe8fc"),
    "hair": stops("#5a4c9a", "#8c80cc", "#bcb4ee", "#e2def9", "#ffffff"),
    "skin": stops("#4c4478", "#7468a4", "#a89ccc", "#d0c8e8", "#ece8f8", "#ffffff"),
    "eye": stops("#58c8f0", "#a0e8ff", "#e0faff", "#ffffff", "#ffffff"),
    "stone": stops("#4a0a7a", "#8a28c8", "#c860f0", "#f0b0ff", "#fff0ff"),
    "sun": stops("#3a2ac0", "#6c5cf0", "#a8a4ff", "#dcdcff", "#ffffff"),
}
#: Allmächtiger: Weißgold und Glut, die Schwingen brennen
ALMIGHTY = CREATOR | {
    "ivory": stops("#5a2206", "#a8540e", "#e8a034", "#ffd880", "#fff2c8", "#ffffff"),
    "gold": stops("#7a2402", "#c04e06", "#f08a18", "#ffbc48", "#ffe08c", "#fff6cc", "#ffffff"),
    "night": stops("#2a0402", "#560c04", "#8c1e06", "#c43e0a", "#f07a1c", "#ffc25a"),
    "feather": stops("#f07010", "#ffa02c", "#ffc858", "#ffec9c", "#fffdf0"),
    "tip": stops("#c41c02", "#ee4406", "#ff7a14", "#ffae3a", "#ffdc80"),
    "hair": stops("#e07a14", "#ffa838", "#ffd070", "#ffeeb4", "#ffffff"),
    "skin": stops("#a85a20", "#d88a40", "#f8bc74", "#ffdca4", "#fff0cc", "#ffffff"),
    "eye": stops("#ffffff", "#ffffff", "#ffffff", "#ffffff", "#ffffff"),
    "stone": stops("#a01800", "#e84a08", "#ff9a30", "#ffe090", "#ffffff"),
    "sun": stops("#e85008", "#ff9020", "#ffc850", "#fff0a8", "#ffffff"),
}
PALETTES = {"schrolli": CREATOR, "schrolli_true": TRUE, "schrolli_almighty": ALMIGHTY}
#: Haarfarben der vier Köpfe (erste Gestalt); gewählt hat er am 1.1.2027 Kopf b
HAAR = {
    "a": stops("#7a4c18", "#a8722a", "#d2a04a", "#f0cc7c", "#ffeab4"),
    "b": stops("#6a3e14", "#965f22", "#c48e3c", "#e8be68", "#ffe6a8"),
    "c": stops("#4a2c14", "#6e4420", "#986430", "#c08c4c", "#e4bc80"),
    "d": stops("#8a8a98", "#b6b6c2", "#dcdce4", "#f4f4f8", "#ffffff"),
}
CREATOR["hair"] = HAAR["b"]


# =============================================================================================
# Bemalen
# =============================================================================================

def _lit(c, k: float):
    """So stark leuchtet ein Punkt von selbst (das Spiel legt die Farbe mit dieser Deckkraft über die beschattete)."""
    return (c[0], c[1], c[2], max(0, min(255, round(255 * k))))


#: eine Hälfte des Gesichts, von außen zur Mitte (10 Punkte), ein Drittel Einheit je Punkt, oben beginnend bei y = −7,4. s/S Haut, d Schatten, D tiefer Schatten,
#: k Lidrand, w/i/p Auge, m Mundspalt, M Unterlippe, h Glanz
FACE = (
    "ssssssssss", "ssssSSSSSS", "ssSSSSSSSS", "sSSSSSSSSS", "sSSSSShhhh", "sSSSSSSSSS", "sSSdddddSS",
    "sSdDDDDDDd",
    "sdDDDDDDDd",
    "sSDkkkkkDd",
    "sSdwipiwDd",
    "sSSdkkkdDS",
    "sSShhSSddS",
    "ssShhhSSdd",
    "sssShhhSdd",
    "sdssShhSSd",
    "sddssSSdSS",
    "sdddssSSdd",
    "ssdddsdmmm",
    "sssdddSSMM",
    "ssssddSSdd",
    "sssssSSShh",
    "sssssSSShh",
    "ssssssSSSS",
    "sssssssSSd",
)


def _face(ctx: Ctx):
    x, y, z = ctx.local
    pal = ctx.pal
    j = P.grain(ctx, 3) * 0.03
    p = P.Pos(ctx)
    if ctx.face != "front":
        return tone(pal["skin"], 0.50 + P.curve(p, ctx.face, 0.10) + j)
    col = min(9, max(0, int((3.2 - abs(x)) / 0.32)))
    c = FACE[min(len(FACE) - 1, max(0, int((y + 7.4) / 0.33)))][col]
    if ctx.cube.bone.name == "nose":
        c = "h" if abs(x) < 0.25 else "S"
    bright = ctx.params["variant"] != "schrolli"
    if c == "k":
        return mix(tone(pal["gold"], 0.08), tone(pal["skin"], 0.12), 0.45)
    if c in "wip":
        v = {"w": 0.80, "i": 0.52, "p": 0.16}[c]
        q = tone(pal["eye"], 1.0 if bright else v)
        ctx.glow = _lit(q, 1.0 if bright or c == "i" else 0.55)
        return q
    if c in "mM":
        q = mix(tone(pal["skin"], 0.16 if c == "m" else 0.44), (128, 62, 48, 255), 0.35 if c == "m" else 0.22)
        return q
    v = {"s": 0.56, "S": 0.68, "h": 0.80, "d": 0.47, "D": 0.34}[c] - 0.05 * max(0.0, (abs(x) - 2.0)) + j
    q = tone(pal["skin"], v)
    ctx.glow = _lit(q, 0.14)
    return q


def _iris(ctx: Ctx, u: float) -> float:
    """Schillern: eine langsam wandernde Welle über den ganzen Flügel."""
    x, y, z = ctx.world
    return 0.5 + 0.5 * math.sin(u * 3.2 + x * 0.16 + y * 0.10)


def _feather(ctx: Ctx):
    x, y, z = ctx.local
    pal, var = ctx.pal, ctx.params["variant"]
    name = ctx.cube.bone.name
    ln = max(0.1, ctx.params["feather"].get(name, 10.0))
    u = max(0.0, min(1.0, y / ln))
    side = abs(x)
    barb = math.sin((y + side * 1.5) * 5.2 + hash01(name, 3) * 6)
    v = 0.62 + 0.24 * min(1.0, u * 2.0) + barb * 0.040 - 0.10 * max(0.0, side - 1.0) + P.grain(ctx, 9) * 0.03 + (hash01(name, 7) - 0.5) * 0.06
    if ctx.face in ("west", "east", "top", "bottom"):
        v -= 0.10
    col = tone(pal["feather"], v)
    edge = 0.05 * math.sin(side * 4 + y * 2.0)
    if var == "schrolli":
        k = max(0.0, (u - 0.62 - edge) / 0.38)
        col = mix(col, tone(pal["tip"], 0.95 - 0.55 * k + barb * 0.05), min(1.0, k * 1.15))
        ctx.glow = _lit(col, 0.10 + 0.34 * max(0.0, (u - 0.72) / 0.28))
    elif var == "schrolli_true":
        w = _iris(ctx, u)
        col = mix(col, tone(pal["tip"], w), 0.18 + 0.72 * max(0.0, (u - 0.40 - edge) / 0.60))
        star = hash01(ctx.u // 2, ctx.v // 2, 5) > 0.975 and u < 0.8
        if star:
            col = (255, 255, 255, 255)
        ctx.glow = _lit(col, 1.0 if star else 0.16 + 0.5 * max(0.0, (u - 0.5) / 0.5))
    else:
        k = max(0.0, (u - 0.34 - edge * 2) / 0.66)
        col = mix(col, tone(pal["tip"], 0.95 - 0.95 * k + barb * 0.06), min(1.0, k * 1.5))
        ctx.glow = _lit(col, 0.82)
    return col


def _covert(second: bool):
    def paint(ctx: Ctx):
        p = P.Pos(ctx)
        x, y, z = ctx.local
        pal, var = ctx.pal, ctx.params["variant"]
        v = (0.86 if second else 0.78) + math.sin((y + abs(x) * 1.2) * 5.0) * 0.035 + P.grain(ctx, 12) * 0.04 - (0.16 if p.t < 2 * p.px and ctx.cube.origin[1] == 0 else 0.0)
        if ctx.face in ("west", "east", "top", "bottom"):
            v -= 0.16
        col = tone(pal["feather"], v)
        if p.b < p.px and ctx.face in ("front", "back"):
            col = mix(col, tone(pal["tip"], 0.7), 0.5)
        if var == "schrolli_true":
            col = mix(col, tone(pal["tip"], _iris(ctx, 0.3)), 0.16)
            ctx.glow = _lit(col, 0.14)
        elif var == "schrolli_almighty":
            ctx.glow = _lit(col, 0.72)
        else:
            ctx.glow = _lit(col, 0.10)
        return col
    return paint


def _star(x: float, y: float, seed: int, cell: float = 2.1):
    """Gestickte Sterne: Punkte aus einem oder vier Stichen (nie ein Kreuz)."""
    gx, gy = math.floor(x / cell), math.floor(y / cell)
    for cx in range(int(gx) - 1, int(gx) + 2):
        for cy in range(int(gy) - 1, int(gy) + 2):
            if hash01(cx, cy, seed) < 0.45:
                continue
            size = 2 if hash01(cx, cy, seed + 3) > 0.72 else 1
            sx, sy = (math.floor((c + 0.15 + 0.6 * hash01(cx, cy, seed + k)) * cell * 3) / 3 for k, c in ((1, cx), (2, cy)))
            if sx <= x < sx + size / 3 and sy <= y < sy + size / 3:
                return 1.0 if size == 2 else 0.8
    return 0.0


def _orbit(x: float, y: float):
    for cx, cy, step in ((-9.0, 30.0, 6.4), (11.0, 2.0, 8.2)):
        d = math.hypot(x - cx, y - cy)
        if abs((d / step) % 1.0 - 0.5) < 0.020:
            return 0.5
    return 0.0


def _robe(base: float = 0.42, hem: float = 0.0, side: float = 0.0):
    """Nachtblauer Stoff mit Goldstickerei, nach unten in die Dämmerung auslaufend."""
    under = P.cloth("night", base, 0.17, 1.9, grad=0.05)

    def paint(ctx: Ctx):
        p = P.Pos(ctx)
        x, y, z = ctx.world
        a = x if ctx.face in ("front", "back", "top", "bottom") else z
        col = under(ctx)
        if ctx.face in P.SIDES:
            fo = P.folds(ctx, 1.9, 41)
            dusk = max(0.0, min(1.0, (y - 9.0) / 16.0))
            col = mix(col, tone(ctx.pal["night"], min(1.0, base + 0.46 + fo * 0.16)), dusk * 0.6)
            if side and ctx.face in ("front", "back") and min(p.l, p.r) < side:
                return tone(ctx.pal["gold"], 0.64 + fo * 0.12 + (0.12 if min(p.l, p.r) < p.px else 0.0))
            if hem and p.b < hem:
                t = 0.64 + fo * 0.14 + P.grain(ctx, 5) * 0.05
                if p.b < p.px or p.b >= hem - p.px - 1e-6:
                    t += 0.14
                elif int((a + 40) / 0.66) % 2 == 0:
                    t -= 0.26
                return tone(ctx.pal["gold"], t)
            s = max(_star(a, y, 77), _orbit(a, y))
            if s > 0:
                col = mix(col, tone(ctx.pal["gold"], 0.80 + 0.12 * fo), s * 0.92)
                if s > 0.9:
                    ctx.glow = _lit(tone(ctx.pal["gold"], 0.9), 0.8)
            if ctx.params["variant"] == "schrolli_true":                      # Nebel, in dem Sterne entstehen
                n = noise3(x * 0.16, y * 0.13, z * 0.16, 91) + 0.5 * noise3(x * 0.4, y * 0.3, z * 0.4, 92)
                if n > 0.72:
                    col = mix(col, tone(ctx.pal["night"], 0.55 + (n - 0.72) * 0.9), 0.75)
                ctx.glow = _lit(col, 0.42) if s <= 0.9 else (255, 255, 255, 255)
            elif ctx.params["variant"] == "schrolli_almighty":
                ctx.glow = _lit(col, 0.28 + 0.3 * dusk) if s <= 0.9 else tone(ctx.pal["gold"], 0.9)
        return col
    return paint


SUN = ("...o...", ".o...o.", "..OOO..", "o.OOO.o", "..OOO..", ".o...o.", "...o...")
VINE = (0, 1, 1, 1, 0, -1, -1, -1)


def _tabard(low: bool):
    robe = _robe(0.52)

    def paint(ctx: Ctx):
        p = P.Pos(ctx)
        if ctx.face in ("front", "back"):
            d = min(p.l, p.r)
            fo = P.folds(ctx, 2.0, 41)
            if d < 0.33 or low and p.b < 0.66:
                return tone(ctx.pal["gold"], 0.62 + fo * 0.1 + P.grain(ctx, 6) * 0.05)
            x, y, z = ctx.local
            i, j = math.floor(x * 3 + 0.5), math.floor(y * 3)                     # Stiche, von der Mitte aus gezählt
            if low:
                if 0 <= j - 6 < 7 and abs(i) <= 3:
                    c = SUN[j - 6][i + 3]
                    if c == "O":
                        ctx.glow = _lit(tone(ctx.pal["sun"], 0.6), 0.8)
                        return tone(ctx.pal["sun"], 0.62)
                    if c == "o":
                        return tone(ctx.pal["gold"], 0.78)
                if j in (16, 19) and i % 4 in (0, 1) or j in (17, 20) and i % 4 in (2, 3):
                    return tone(ctx.pal["gold"], 0.70)
            else:
                if i == VINE[(j // 1) % 8]:
                    return tone(ctx.pal["gold"], 0.76)
                if j % 8 == 2 and i == -1 or j % 8 == 6 and i == 1:                   # Knospen
                    return tone(ctx.pal["gold"], 0.90)
        return robe(ctx)
    return paint


def _world(ctx: Ctx):
    x, y, z = ctx.local
    n = noise3(x * 0.50 + 3, y * 0.50, z * 0.50, 21) + 0.5 * noise3(x * 1.2, y * 1.2 + 5, z * 1.2, 22)
    lit = (-x * 0.25 - y * 0.55 - z * 0.45) / 3.3
    v = 0.62 + lit * 0.34 + P.grain(ctx, 23) * 0.03
    cloud = noise3(x * 0.55 + 9, y * 1.1, z * 0.55 + 3, 25)
    if abs(y) > 2.9:
        col = tone(ctx.pal["feather"], 0.7 + lit * 0.3)
    elif cloud > 0.70:
        col = tone(ctx.pal["feather"], 0.66 + lit * 0.34)
    elif n > 0.80:
        col = tone(ctx.pal["land"], v + (n - 0.8) * 0.9 - 0.1)
    else:
        col = tone(ctx.pal["sea"], v)
    ctx.glow = _lit(col, 0.5)
    return col


def _glowing(key: str, base: float, var: float = 0.12, seed: int = 31, glow: float = 1.0):
    def paint(ctx: Ctx):
        p = P.Pos(ctx)
        v = base + P.n3(ctx, 0.9, 0.5, 0.9, seed) * var * 2 + P.curve(p, ctx.face, 0.06) + P.grain(ctx, seed) * 0.03
        col = tone(ctx.pal[key], v)
        ctx.glow = _lit(col, glow)
        return col
    return paint


def _light(edge: bool):
    def paint(ctx: Ctx):
        p = P.Pos(ctx)
        v = (0.84 if edge else 1.0) - (0.16 if edge and min(p.l, p.r) < p.px else 0.0) + P.grain(ctx, 41) * 0.03
        col = tone(ctx.pal["sun"], v)
        ctx.glow = col
        return col
    return paint


def _flame(ctx: Ctx):
    ln = max(0.1, ctx.params["flame"].get(ctx.cube.bone.name, 5.0))
    u = max(0.0, min(1.0, -ctx.local[1] / ln))
    col = tone(ctx.pal["sun"], 1.0 - 0.95 * u + P.grain(ctx, 44) * 0.08)
    ctx.glow = col
    return col


def _eye(ctx: Ctx):
    """Ein Auge: auf allen großen Seiten, mit Lid, Regenbogenhaut und Glanzpunkt."""
    p = P.Pos(ctx)
    if ctx.face in ("west", "east"):
        return tone(ctx.pal["gold"], 0.6)
    x, y = (p.u - 0.5) * 2, (p.v - 0.5) * 2
    d = math.hypot(x * 1.45, y)
    if abs(y) > 1.02 - 0.92 * x * x:
        return tone(ctx.pal["gold"], 0.66 + P.grain(ctx, 51) * 0.1)
    if d < 0.26:
        return (16, 10, 26, 255)
    if d < 0.72:
        col = tone(ctx.pal["stone"], 0.95 - d * 0.55)
        ctx.glow = _lit(col, 1.0)
        return col
    col = tone(ctx.pal["feather"], 0.95)
    ctx.glow = _lit(col, 0.5)
    return col


def _enamel(rim: float, base: float = 0.72, filigree: bool = False, ridge: bool = False, inlay: float = 0.0):
    """Schmelz über Metall: glatt, mit weichem Glanz; die Kante ist ein feiner Goldfaden, darauf auf Wunsch Ranken."""
    under = P.plate("ivory", None, base, rnd=0.12, grad=0.12, worn=0.0, scratch=0.0, ridge=ridge)

    def paint(ctx: Ctx):
        p = P.Pos(ctx)
        f = ctx.face
        pal, var = ctx.pal, ctx.params["variant"]
        if rim and f in P.SIDES and min(p.w, p.h) > 1.2 and p.edge() < rim - 1e-6:
            return tone(pal["gold"], 0.66 + (0.14 if p.t < p.px or p.l < p.px else 0.0) + P.grain(ctx, 4) * 0.05)
        col = under(ctx)
        x, y, z = ctx.local
        a = x if f in ("front", "back") else z
        if inlay and f in P.SIDES and min(p.w, p.h) > 2.2 * inlay + 0.8 and abs(p.edge() - inlay) < 0.05:
            return mix(col, tone(pal["gold"], 0.72), 0.9)                          # ein Goldfaden, der dem Rand folgt
        if filigree and f in P.SIDES and p.edge() > rim + 0.3:
            k = abs(math.sin(a * 1.7 + math.sin(y * 1.3) * 1.25))
            if k < 0.085:
                return mix(col, tone(pal["gold"], 0.74), 0.85)
        # ein heller Streifen: So glänzt Glas
        if f in P.SIDES and abs(p.u - 0.30 - 0.14 * p.v) < 0.045:
            col = mix(col, (255, 255, 255, 255), 0.45)
        if var == "schrolli_true":
            if hash01(ctx.u, ctx.v, 8) > 0.985:
                ctx.glow = (255, 255, 255, 255)
                return (255, 255, 255, 255)
            ctx.glow = _lit(col, 0.16)
        elif var == "schrolli_almighty":
            ctx.glow = _lit(col, 0.40)
        return col
    return paint


def _gold(base: float = 0.62):
    under = P.plate("gold", None, base, rnd=0.16, worn=0.45, scratch=0.004)

    def paint(ctx: Ctx):
        col = under(ctx)
        if ctx.params["variant"] != "schrolli":
            ctx.glow = _lit(col, 0.45 if ctx.params["variant"] == "schrolli_almighty" else 0.25)
        return col
    return paint


def _hair(base: float, rillen: float = 0.24):
    under = P.hair("hair", base, shine=0.22, wave=1.1)

    def paint(ctx: Ctx):
        col = under(ctx)
        y = ctx.world[1]
        var = ctx.params["variant"]
        if rillen and ctx.face in P.SIDES:
            a = ctx.local[0] if ctx.face in ("front", "back") else ctx.local[2]
            s = a * 1.55 + 0.35 * math.sin(ctx.local[1] * 0.9 + a) + hash01(int(abs(ctx.cube.origin[0]) * 7), int(abs(ctx.cube.origin[2]) * 5), 3)
            f_ = s - math.floor(s)
            if f_ < 0.20:
                col = mix(col, tone(ctx.pal["hair"], 0.04), rillen * 2.2)
            elif f_ < 0.42:
                col = mix(col, tone(ctx.pal["hair"], 0.92), rillen)
        k = max(0.0, min(1.0, (y + 6.0) / 14.0))
        if var == "schrolli":
            ctx.glow = _lit(col, 0.10)
        else:
            col = mix(col, tone(ctx.pal["tip"], 0.35 if var == "schrolli_almighty" else 0.5), k * 0.75)
            ctx.glow = _lit(col, 0.55)
        return col
    return paint


def materials(variant: str) -> dict:
    return {
        "skin": P.skin(base=0.78), "face": _face, "hair": _hair(0.62), "beard": _hair(0.50), "brow": P.hair("hair", 0.26), "lash": P.hair("hair", 0.06), "strap": P.leather("night", 0.62, stitch="lr"),
        "robe": _robe(0.38), "robe_back": _robe(0.42), "robe_side": _robe(0.44), "robe_hem": _robe(0.46, hem=0.99), "cloak": _robe(0.34, side=0.5), "cloak_hem": _robe(0.38, hem=1.2, side=0.5), "sleeve": _robe(0.48), "hose": P.cloth("night", 0.40, 0.1, 1.5),
        "tabard": _tabard(False), "tabard_low": _tabard(True),
        "ivory": _enamel(0.0, 0.70), "ivory_fine": _enamel(0.0, 0.78, inlay=1 / 3), "ivory_back": _enamel(0.33, 0.70, filigree=True), "ivory_leaf": _enamel(0.0, 0.80), "lame": _enamel(0.0, 0.70),
        "gold": _gold(), "gauntlet": _gold(0.58), "glove": P.leather("night", 0.45), "belt": P.band("gold", 0.60, motif=lambda p, c: 0.85 if c.s % 6 in (2, 3) and 0.3 < p.v < 0.75 else 0.0, motif_key="night"),
        "stone": P.gem("stone", 0.8), "sunstone": _glowing("sun", 0.86, 0.08), "headwing": _gold(0.70),
        "halo": _glowing("sun", 0.78, 0.05, 32, 0.9), "halo_thin": _glowing("sun", 0.90, 0.04, 33, 0.9), "halo_ray": _glowing("sun", 0.74, 0.05, 34, 0.9), "halo_gem": P.gem("stone", 1.0),
        "feather": _feather, "covert": _covert(False), "covert2": _covert(True), "quill": lambda ctx: mix(tone(ctx.pal["feather"], 0.9), tone(ctx.pal["tip"], 0.55), 0.55),
        "shaft": P.plate("gold", None, 0.54, rnd=0.2, worn=0.2, engrave=lambda p, c: 0.7 if (c.t + c.s * 2) % 9 == 0 else 0.0), "grip": P.leather("night", 0.5), "ring_thin": _glowing("sun", 0.74, 0.05, 35, 0.8),
        "crystal": _glowing("stone", 0.76, 0.16, 36, 0.75), "crystal_edge": _glowing("stone", 0.95, 0.04, 37), "light_core": _light(False), "light_edge": _light(True), "world": _world, "moon": _glowing("feather", 0.6, 0.2, 39, 0.5),
        "wheel_rim": _gold(0.70), "wheel_eye": _eye, "flame": _flame,
    }


def params(m: Model, variant: str) -> dict:
    """Was die Maler wissen müssen: Länge jeder Feder und jeder Flamme."""
    feathers = {n: max(c.origin[1] + c.size[1] for c in b.cubes) for n, b in m.bones.items() if any(c.material == "feather" for c in b.cubes)}
    flames = {n: -min(c.origin[1] for c in b.cubes) for n, b in m.bones.items() if any(c.material == "flame" for c in b.cubes)}
    return {"variant": variant, "res": m.tex_res, "broken": False, "feather": feathers, "flame": flames}
