"""
Schrolli der Schöpfer (neu gestaltet für 2.0): ein schlanker, hoher Engel. Elfenbeinweißer Schmelz mit feinem Gold, darunter ein Gewand aus tiefem
Nachtblau, in das mit Goldfaden Sterne und ihre Bahnen gestickt sind. Langes weißes Haar, ein geflügelter Goldreif, dahinter der Strahlenkranz, den er
auch als Klinge wirft. Sechs Schwingen aus einzelnen Federn: Jede hat Schulter, Ellbogen und Handgelenk, und ihre Federn fächern auf oder legen sich
aneinander.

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
# Wuchs: länger und schlanker als die Herrscher (gut 42 Einheiten bis zum Scheitel statt 32)
# =============================================================================================
HIP_Y, HIP_X, THIGH, SHIN, ANKLE = 5.4, 1.8, 9.0, 8.4, 1.6
UPPER, FORE, PALM = 7.0, 6.6, 1.35
SHOULDER = (4.75, -6.5, 0.0)
PIVOTS = {
    "hips": (None, (0.0, HIP_Y, 0.0)), "belly": ("hips", (0.0, -1.0, 0.0)), "chest": ("belly", (0.0, -5.4, 0.0)), "neck": ("chest", (0.0, -7.5, 0.1)), "head": ("neck", (0.0, -1.75, -0.2)),
    "arm_r": ("chest", (-4.75, -6.5, 0.0)), "forearm_r": ("arm_r", (0.0, UPPER, 0.0)), "hand_r": ("forearm_r", (0.0, FORE, 0.0)), "weapon_r": ("hand_r", (0.0, PALM, 0.0)),
    "arm_l": ("chest", (4.75, -6.5, 0.0)), "forearm_l": ("arm_l", (0.0, UPPER, 0.0)), "hand_l": ("forearm_l", (0.0, FORE, 0.0)), "weapon_l": ("hand_l", (0.0, PALM, 0.0)),
    "thigh_r": ("hips", (-HIP_X, 0.0, 0.0)), "shin_r": ("thigh_r", (0.0, THIGH, 0.0)), "foot_r": ("shin_r", (0.0, SHIN, 0.0)),
    "thigh_l": ("hips", (HIP_X, 0.0, 0.0)), "shin_l": ("thigh_l", (0.0, THIGH, 0.0)), "foot_l": ("shin_l", (0.0, SHIN, 0.0)),
    "shoulder_r": ("chest", (-4.75, -6.5, 0.0)), "shoulder_l": ("chest", (4.75, -6.5, 0.0)),
    "skirt_f": ("hips", (0.0, 0.5, -2.5)), "skirt_f2": ("skirt_f", (0.0, 7.4, 0.0)), "skirt_b": ("hips", (0.0, 0.5, 2.3)), "skirt_b2": ("skirt_b", (0.0, 7.4, 0.0)),
    "tasset_r": ("hips", (-3.3, 0.7, 0.0)), "tasset_l": ("hips", (3.3, 0.7, 0.0)),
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
    box(m, h, -1.0, 1.0, -0.2, 1.3, -1.25, 1.25, "glove")
    sbox(m, h, sx, 0.55, 1.20, -0.1, 1.9, -1.28, 1.28, "gauntlet")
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


def build() -> Model:
    m = Model("schrolli", 512, 512)
    m.tex_res = 3
    skeleton(m)

    # ================================================================== Gewand
    box(m, "chest", -3.5, 3.5, -7.3, 0.3, -1.85, 1.85, "robe")
    box(m, "belly", -2.65, 2.65, -5.6, 0.4, -1.65, 1.65, "robe")
    box(m, "hips", -3.0, 3.0, -1.2, 2.4, -1.85, 1.85, "robe")
    box(m, "neck", -1.05, 1.05, -2.3, 1.0, -1.05, 1.05, "skin")

    # ================================================================== Brustharnisch
    b = "plate_chest"
    m.bone(b, "chest")
    box(m, b, -4.0, 4.0, -6.9, -4.4, -2.15, 2.25, "ivory")
    box(m, b, -3.75, 3.75, -4.5, -2.2, -2.2, 2.2, "ivory")
    box(m, b, -3.3, 3.3, -2.3, 0.1, -2.05, 2.0, "ivory")
    for s, sx in (("r", -1), ("l", 1)):
        # zwei gewölbte Brustplatten, am unteren Rand fein eingefasst
        p = f"pec_{s}"
        m.bone(p, b, pivot=(0.10 * sx, -4.0, -2.15), rotation=(-4, 17 * sx, 7 * sx))
        sbox(m, p, sx, 0.0, 3.85, -2.5, 1.0, -0.62, 0.9, "ivory_fine")
        sbox(m, p, sx, 0.15, 3.55, 0.95, 1.75, -0.50, 0.8, "ivory_fine")
        sbox(m, p, sx, 0.4, 3.1, 1.65, 2.15, -0.38, 0.7, "gold")
        sbox(m, p, sx, 0.7, 3.9, -2.62, -2.22, -0.80, 0.0, "gold")
        # Strahlen des Sonnensteins
        for i, (r, ln) in enumerate(((22, 2.0), (52, 2.9), (86, 3.3), (118, 2.5), (150, 1.8))):
            n = f"beam_{s}{i}"
            m.bone(n, b, pivot=(0, -4.3, -2.95), rotation=(0, 0, r * sx))
            box(m, n, -0.15, 0.15, -1.1 - ln, -0.9, -0.16, 0.25, "gold")
    for i in range(4):
        n = f"mount{i}"
        m.bone(n, b, pivot=(0, -4.3, -3.0), rotation=(0, 0, i * 45))
        box(m, n, -0.52, 0.52, -1.28, 1.28, -0.22, 0.6, "gold")
    for i in range(2):
        n = f"sunstone{i}"
        m.bone(n, b, pivot=(0, -4.3, -3.2), rotation=(0, 0, i * 45))
        box(m, n, -0.70, 0.70, -0.70, 0.70, -0.26 - 0.06 * i, 0.3, "sunstone")
    # Rücken: ein Schild aus Schmelz mit goldenem Grat, daran die Fassungen der Schwingen
    box(m, b, -2.6, 2.6, -6.6, -0.5, 2.0, 2.75, "ivory_back")
    box(m, b, -0.34, 0.34, -6.9, 0.2, 2.5, 3.05, "gold")
    for k, (x, y, z) in ROOTS.items():
        for sx in (-1, 1):
            box(m, b, sx * x - 0.95, sx * x + 0.95, y - 0.85, y + 0.85, z - 0.4, z + 0.55, "gold")
    b = "gorget"
    m.bone(b, "chest")
    box(m, b, -2.5, 2.5, -7.9, -6.7, -2.0, 2.05, "ivory_fine")
    box(m, b, -1.9, 1.9, -8.5, -7.7, -1.65, 1.75, "gold")
    box(m, b, -1.6, 1.6, -9.0, -8.4, -1.45, 1.6, "ivory_fine")
    box(m, b, -0.45, 0.45, -8.3, -7.2, -2.3, -1.6, "stone")

    # ================================================================== Mieder aus schmalen Schienen
    b = "plate_belly"
    m.bone(b, "belly")
    box(m, b, -2.80, 2.80, -5.5, 0.1, -1.80, 1.90, "ivory")
    for s, sx in (("r", -1), ("l", 1)):
        for i, w in enumerate((3.55, 3.40, 3.15, 3.0, 2.95, 3.0, 3.1)):
            n = f"lame_{s}{i}"
            m.bone(n, b, pivot=(0, -6.85 + 0.98 * i, 0), rotation=(0, 0, -13 * sx))
            sbox(m, n, sx, -0.1, w, 0.0, 0.92, -2.16 - 0.04 * i, 1.94, "lame")
            sbox(m, n, sx, -0.1, w + 0.05, 0.86, 1.02, -2.26 - 0.04 * i, 2.0, "gold")
    box(m, b, -0.24, 0.24, -6.4, 0.3, -2.72, -1.9, "gold")

    # ================================================================== Gürtel, Schurz, Gewand
    box(m, "hips", -3.30, 3.30, -1.5, 0.3, -2.15, 2.15, "belt")
    for i in range(4):
        n = f"buckle{i}"
        m.bone(n, "hips", pivot=(0, -0.5, -2.3), rotation=(0, 0, i * 45))
        box(m, n, -0.45, 0.45, -1.15, 1.15, -0.25, 0.4, "gold")
    box(m, "hips", -0.55, 0.55, -1.05, 0.05, -2.8, -2.4, "stone")
    box(m, "skirt_f", -1.45, 1.45, -0.3, 7.5, -0.24, 0.16, "tabard")
    box(m, "skirt_f2", -1.55, 1.55, -0.1, 8.2, -0.23, 0.15, "tabard_low")
    for i in range(5):
        box(m, "skirt_f2", -1.36 + 0.63 * i, -1.16 + 0.63 * i, 8.1, 9.0 + (0.5 if i == 2 else 0.2 if i in (1, 3) else 0.0), -0.16, 0.08, "gold")
    box(m, "skirt_b", -2.7, 2.7, -0.3, 7.5, -0.14, 0.26, "robe_back")
    box(m, "skirt_b2", -3.2, 3.2, -0.1, 7.5, -0.16, 0.24, "robe_back")
    m.bone("train1", "skirt_b2", pivot=(0, 7.3, 0), rotation=(4, 0, 0))
    box(m, "train1", -3.7, 3.7, -0.1, 6.0, -0.18, 0.22, "robe_back")
    m.bone("train2", "train1", pivot=(0, 5.9, 0), rotation=(6, 0, 0))
    box(m, "train2", -4.2, 4.2, -0.1, 5.4, -0.20, 0.20, "robe_hem")
    for s, sx in (("r", -1), ("l", 1)):
        parent, at, turn = "chest", (3.6 * sx, -6.7, 1.9), (3, 10 * sx, -7 * sx)
        for i, w in enumerate((1.7, 2.1, 2.5, 2.9)):
            n = f"cloak_{s}{i + 1}"
            m.bone(n, parent, pivot=at, rotation=turn)
            box(m, n, -w, w, -0.1, 7.5, -0.16 - 0.01 * i, 0.16 + 0.01 * i, "cloak_hem" if i == 3 else "cloak")
            parent, at, turn = n, (0, 7.3, 0), (2, 0, 0)
        # drei Federn aus Schmelz über der Hüfte
        t = f"tasset_{s}"
        for i, (zz, ln, tilt) in enumerate(((-1.35, 5.6, 13), (1.45, 5.2, -13), (0.05, 7.4, 0))):
            n = f"{t}_{i}"
            m.bone(n, t, pivot=((0.15 + (0.16 if i == 2 else 0.0)) * sx, -1.3, zz), rotation=(tilt, 0, -5 * sx))
            for lo, hi, k in ((0, 0.62, 1.0), (0.61, 0.82, 0.78), (0.81, 0.94, 0.52), (0.93, 1.0, 0.26)):
                sbox(m, n, sx, -0.16, 0.34, ln * lo, ln * hi, -1.25 * k, 1.25 * k, "ivory_leaf")
            sbox(m, n, sx, 0.20, 0.48, 0.1, ln * 0.9, -0.12, 0.12, "gold")
        # das Gewand an den Seiten: zwei lange Bahnen, vorn offen
        m.bone(f"robe_{s}", "hips", pivot=(2.9 * sx, 0.6, 0.5), rotation=(2, 0, -6 * sx))
        box(m, f"robe_{s}", -0.24, 0.24, 0, 7.6, -2.5, 2.1, "robe_side")
        m.bone(f"robe_{s}2", f"robe_{s}", pivot=(0, 7.4, 0))
        box(m, f"robe_{s}2", -0.25, 0.25, 0, 8.6, -2.9, 2.5, "robe_hem")
        m.bone(f"robe_f{s}", "hips", pivot=(2.3 * sx, 0.6, -2.0), rotation=(-2, 24 * sx, -3 * sx))
        box(m, f"robe_f{s}", -1.2, 1.2, 0, 7.6, -0.18, 0.18, "robe_side")
        m.bone(f"robe_f{s}2", f"robe_f{s}", pivot=(0, 7.4, 0))
        box(m, f"robe_f{s}2", -1.45, 1.45, 0, 8.2, -0.19, 0.19, "robe_hem")

    # ================================================================== Arme
    for s, sx in (("r", -1), ("l", 1)):
        a, f, q = f"arm_{s}", f"forearm_{s}", f"shoulder_{s}"
        box(m, a, -1.45, 1.45, -1.2, 7.0, -1.45, 1.45, "sleeve")
        box(m, a, -1.55, 1.55, 3.2, 5.9, -1.6, 1.6, "ivory_fine")
        for y in (2.9, 5.75):
            box(m, a, -1.70, 1.70, y, y + 0.38, -1.75, 1.75, "gold")
        # Schulter: vier Lagen wie Federn eines kleinen Flügels, dazu drei schlanke Schwungfedern aus Schmelz mit goldener Kante
        for i, (x0, x1, y0, y1, zz) in enumerate(((-1.5, 2.1, -2.5, -0.7, 2.15), (-0.9, 2.6, -1.1, 0.7, 2.25), (-0.2, 2.8, 0.3, 2.0, 2.1), (0.5, 2.7, 1.6, 3.1, 1.75))):
            sbox(m, q, sx, x0, x1, y0, y1, -zz, zz, "ivory_fine")
            sbox(m, q, sx, x0 + 0.1, x1 + 0.10, y1 - 0.16, y1 + 0.10, -zz - 0.08, zz + 0.08, "gold")
        sbox(m, q, sx, -1.7, 0.9, -2.95, -2.35, -1.4, 1.4, "gold")
        box(m, q, sx * 0.9 - 0.55, sx * 0.9 + 0.55, -2.0, -0.9, -2.55, -2.0, "stone")
        for i, (ln, tilt, yaw, zz) in enumerate(((8.6, 58, 8, 0.4), (7.0, 46, 26, 1.0), (5.4, 34, 44, 1.5))):
            n = f"blade_{s}{i}"
            m.bone(n, q, pivot=(1.3 * sx, -2.4, zz), rotation=(-yaw, 0, tilt * sx))
            for lo, hi, k in ((0, 0.16, 0.7), (0.15, 0.60, 1.0), (0.59, 0.80, 0.78), (0.79, 0.93, 0.50), (0.92, 1.0, 0.22)):
                box(m, n, -0.16, 0.16, -ln * hi, 0.3 if lo == 0 else -ln * lo, -0.95 * k, 0.95 * k, "ivory_leaf")
            box(m, n, -0.24, 0.24, -ln * 0.88, 0.2, -0.12, 0.12, "gold")
        # Ellbogen und Unterarm
        box(m, f, -1.40, 1.40, -0.5, 6.2, -1.40, 1.40, "sleeve")
        box(m, f, -1.50, 1.50, -1.0, 0.9, -1.35, 1.75, "gold")
        box(m, f, -0.50, 0.50, -0.6, 0.4, 1.6, 2.15, "stone")
        box(m, f, -1.58, 1.58, 1.2, 4.0, -1.58, 1.58, "ivory_fine")
        box(m, f, -1.72, 1.72, 3.9, 5.9, -1.72, 1.72, "ivory_fine")
        for y in (1.05, 3.85, 5.75):
            box(m, f, -1.80, 1.80, y, y + 0.34, -1.80, 1.80, "gold")
        for i, (ln, y) in enumerate(((5.0, 1.6), (4.0, 2.8), (3.0, 4.0))):
            n = f"fin_{s}{i}"
            m.bone(n, f, pivot=(1.45 * sx, y, 0.7), rotation=(28, 0, 26 * sx))
            box(m, n, -0.14, 0.14, -ln * 0.72, 0.3, -0.52, 0.52, "ivory_leaf")
            box(m, n, -0.11, 0.11, -ln, -ln * 0.70, -0.30, 0.30, "gold")
        # die Ärmel laufen in einer langen Bahn aus
        m.bone(f"sleeve_{s}", f, pivot=(0, 4.6, 1.5), rotation=(6, 0, 0))
        box(m, f"sleeve_{s}", -0.18, 0.18, 0, 6.0, -1.3, 1.5, "robe_side")
        m.bone(f"sleeve_{s}2", f"sleeve_{s}", pivot=(0, 5.9, 0))
        box(m, f"sleeve_{s}2", -0.19, 0.19, 0, 5.4, -1.0, 1.8, "robe_hem")
        hand(m, s, sx)
    palm(m, "l", 1)

    # ================================================================== Beine
    for s, sx in (("r", -1), ("l", 1)):
        t, n, f = f"thigh_{s}", f"shin_{s}", f"foot_{s}"
        box(m, t, -1.60, 1.60, -0.6, 9.0, -1.60, 1.60, "hose")
        box(m, t, -1.72, 1.72, 2.6, 7.2, -1.85, 1.2, "ivory_fine")
        box(m, t, -1.85, 1.85, 6.9, 7.4, -2.0, 1.4, "gold")
        box(m, t, -0.16, 0.16, 2.8, 7.0, -2.05, -1.7, "gold")
        box(m, n, -1.42, 1.42, -0.5, 8.4, -1.42, 1.42, "hose")
        box(m, n, -1.25, 1.25, -1.5, 0.9, -2.30, -1.1, "gold")
        box(m, n, -0.45, 0.45, -0.9, 0.2, -2.70, -2.2, "stone")
        box(m, n, -1.60, 1.60, 1.0, 4.6, -1.80, 1.65, "ivory_fine")
        box(m, n, -1.48, 1.48, 4.5, 7.6, -1.65, 1.5, "ivory_fine")
        box(m, n, -0.20, 0.20, 0.8, 7.7, -2.05, -1.5, "gold")
        for y in (0.8, 7.3):
            box(m, n, -1.72, 1.72, y, y + 0.36, -1.92, 1.72, "gold")
        for i in range(3):
            q = f"heel_{s}{i}"
            m.bone(q, f, pivot=(1.35 * sx, -0.4, 0.8), rotation=(38 + 22 * i, 0, 20 * sx))
            ln = 4.6 - 1.0 * i
            box(m, q, -0.13, 0.13, -ln * 0.74, 0.3, -0.46, 0.46, "ivory_leaf")
            box(m, q, -0.10, 0.10, -ln, -ln * 0.72, -0.26, 0.26, "gold")
        box(m, f, -1.40, 1.40, -0.8, 1.6, -1.6, 1.6, "ivory_fine")
        box(m, f, -1.25, 1.25, 0.2, 1.6, -3.3, -1.5, "ivory_fine")
        box(m, f, -0.85, 0.85, 0.7, 1.58, -4.6, -3.2, "gold")
        box(m, f, -0.42, 0.42, 1.0, 1.56, -5.5, -4.5, "gold")

    # ================================================================== Kopf
    box(m, "head", -3.10, 3.10, -7.4, -1.75, -3.25, 3.1, "face")
    box(m, "head", -2.72, 2.72, -1.85, -1.0, -3.25, 2.4, "face")
    box(m, "head", -2.20, 2.20, -1.1, -0.45, -3.25, 1.4, "face")
    box(m, "head", -1.45, 1.45, -0.55, 0.0, -3.25, 0.6, "face")
    m.bone("nose", "head")
    box(m, "nose", -0.24, 0.24, -4.15, -2.95, -3.42, -3.1, "face")
    box(m, "nose", -0.38, 0.38, -3.05, -2.62, -3.54, -3.1, "face")
    m.bone("lashes", "head")
    for s, sx in (("r", -1), ("l", 1)):
        m.bone(f"brow_{s}", "head", pivot=(1.55 * sx, -5.05, -3.25), rotation=(0, 0, -5 * sx))
        box(m, f"brow_{s}", -1.05, 1.05, -0.12, 0.12, -0.12, 0.2, "brow")
        sbox(m, "lashes", sx, 0.66, 2.36, -4.56, -4.36, -3.36, -3.2, "lash")
        # Haar: in der Mitte gescheitelt; fünf Strähnen je Seite, jede mit einem Knick, fallen zur Seite
        sbox(m, "head", sx, 2.75, 3.70, -7.5, -0.8, -1.5, 2.9, "hair")
        for i, (a1, a2, l1, l2, zz) in enumerate(((72, 46, 1.5, 1.8, -3.36), (60, 32, 1.7, 2.4, -3.50), (46, 19, 1.8, 3.2, -3.64), (30, 9, 2.0, 4.2, -3.50), (15, 2, 2.2, 5.4, -3.10))):
            n = f"fringe_{s}{i}"
            m.bone(n, "head", pivot=((0.10 + 0.55 * i) * sx, -7.85 + 0.12 * i, zz), rotation=(-3, 0, -a1 * sx))
            box(m, n, -0.50, 0.50, -0.25, l1 + 0.1, -0.07, 0.30, "hair")
            m.bone(n + "b", n, pivot=(0, l1, 0), rotation=(3, 0, (a1 - a2) * sx))
            box(m, n + "b", -0.48, 0.48, -0.1, l2 * 0.74, -0.07, 0.28, "hair")
            box(m, n + "b", -0.30, 0.30, l2 * 0.72, l2, -0.06, 0.22, "hair")
        m.bone(f"lock_{s}", "head", pivot=(3.20 * sx, -1.9, -1.9), rotation=(3, 0, -4 * sx))
        box(m, f"lock_{s}", -0.58, 0.58, -0.4, 4.6, -0.62, 0.72, "hair")
        m.bone(f"lock_{s}2", f"lock_{s}", pivot=(0, 4.4, 0))
        box(m, f"lock_{s}2", -0.48, 0.48, 0, 4.2, -0.52, 0.60, "hair")
        box(m, f"lock_{s}2", -0.60, 0.60, 3.1, 3.6, -0.64, 0.72, "gold")
        m.bone(f"lock_{s}3", f"lock_{s}2", pivot=(0, 4.1, 0))
        box(m, f"lock_{s}3", -0.36, 0.36, 0, 2.4, -0.40, 0.46, "hair")
        box(m, f"lock_{s}3", -0.20, 0.20, 2.3, 3.4, -0.24, 0.30, "hair")
    box(m, "head", -3.2, 3.2, -8.1, -7.2, -3.0, 3.2, "hair")
    box(m, "head", -2.4, 2.4, -8.5, -8.0, -2.3, 2.6, "hair")
    box(m, "head", -1.4, 1.4, -8.75, -8.4, -1.5, 2.0, "hair")
    box(m, "head", -3.35, 3.35, -7.7, -0.7, 2.5, 3.75, "hair")
    # das lange Haar: eine breite Mitte, zwei schmale Seiten; jedes Glied ein wenig schmaler
    for name, x, w0, w1, count, ln in (("hair", 0.0, 2.3, 1.5, 5, 4.6), ("hairr", -2.55, 1.05, 0.55, 4, 4.4), ("hairl", 2.55, 1.05, 0.55, 4, 4.4)):
        parent, at = "head", (x, -1.4, 3.1)
        for i in range(count):
            n = f"{name}{i + 1}"
            m.bone(n, parent, pivot=at, rotation=((6, 0, 0) if i == 0 else (0, 0, 0)))
            w = w0 + (w1 - w0) * i / (count - 1)
            box(m, n, -w, w, 0, ln + 0.1, -0.62 + 0.04 * i, 0.72 - 0.04 * i, "hair")
            if name == "hair":
                box(m, n, -w * 0.55, w * 0.55, 0, ln + 0.12, 0.5 - 0.04 * i, 1.10 - 0.06 * i, "hair")
            if i == count - 1:
                box(m, n, -w * 0.62, w * 0.62, ln, ln + 1.5, -0.4, 0.5, "hair")
                box(m, n, -w * 0.30, w * 0.30, ln + 1.4, ln + 2.6, -0.25, 0.35, "hair")
            parent, at = n, (0, ln, 0)
    # der geflügelte Reif
    b = "circlet"
    m.bone(b, "head", pivot=(0, -6.0, 0), rotation=(-3, 0, 0))
    box(m, b, -3.45, 3.45, -0.24, 0.24, -4.05, -3.5, "gold")
    box(m, b, -3.95, 3.95, -0.24, 0.24, 2.9, 4.0, "gold")
    for s, sx in (("r", -1), ("l", 1)):
        sbox(m, b, sx, 3.4, 3.98, -0.24, 0.24, -3.9, 3.6, "gold")
        for i, (ln, tilt, out) in enumerate(((11.0, 62, 15), (9.6, 50, 17), (8.0, 38, 19), (6.2, 25, 21), (4.4, 10, 23))):
            n = f"headwing_{s}{i}"
            m.bone(n, b, pivot=(3.85 * sx, 0.3 - 0.12 * i, -1.5 + 0.40 * i), rotation=(-tilt, 0, out * sx))
            for lo, hi, k in ((0, 0.16, 0.7), (0.15, 0.62, 1.0), (0.61, 0.82, 0.78), (0.81, 0.94, 0.50), (0.93, 1.0, 0.24)):
                box(m, n, -0.14 + 0.01 * i, 0.14 - 0.01 * i, -ln * hi, 0.35 if lo == 0 else -ln * lo, -0.80 * k, 0.80 * k, "ivory_leaf")
            box(m, n, -0.20, 0.20, -ln * 0.86, 0.3, -0.10, 0.10, "gold")
        box(m, b, sx * 3.95 - 0.40, sx * 3.95 + 0.40, -0.75, 0.75, -2.1, -0.6, "gold")
        box(m, b, sx * 3.95 - 0.55, sx * 3.95 + 0.55, -0.45, 0.45, -1.8, -0.9, "stone")
    box(m, b, -0.60, 0.60, -0.80, 0.60, -4.30, -3.7, "gold")
    box(m, b, -0.36, 0.36, -0.54, 0.34, -4.52, -4.1, "sunstone")
    for i, (x, ln, tilt) in enumerate(((0.0, 3.4, 0), (-0.45, 2.3, -26), (0.45, 2.3, 26), (-0.8, 1.5, -52), (0.8, 1.5, 52))):
        n = f"crest{i}"
        m.bone(n, b, pivot=(x, -0.55, -4.0), rotation=(-8, 0, tilt))
        box(m, n, -0.19, 0.19, -ln * 0.66, 0.2, -0.13, 0.16, "gold")
        box(m, n, -0.10, 0.10, -ln, -ln * 0.64, -0.10, 0.13, "gold")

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
    "skin": stops("#a8806c", "#cca48c", "#e8c4ac", "#f8dcc8", "#ffeede", "#fffaf2"),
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


# =============================================================================================
# Bemalen
# =============================================================================================

def _lit(c, k: float):
    """So stark leuchtet ein Punkt von selbst (das Spiel legt die Farbe mit dieser Deckkraft über die beschattete)."""
    return (c[0], c[1], c[2], max(0, min(255, round(255 * k))))


#: eine Hälfte des Gesichts, von außen zur Mitte (10 Punkte), ein Drittel Einheit je Punkt, oben beginnend bei y = −7,4
FACE = (
    "ssssssssss", "ssssSSSSSS", "ssSSSSSSSS", "sSSSSSSSSS", "sSSSSSSSSS", "sSSSSSSSSS", "sSSSSSSSSS", "sSSSSSSSSS",
    "sSSddddddS",
    "sSkkkkkkSS",
    "sSkwipiwdS",
    "sSSwiiiwSS",
    "sSSSllllSS",
    "sSSSSSSSSd",
    "sSSSSSSSdd",
    "srrSSSSSdd",
    "srrrSSSSSd",
    "ssrSSSSSSS",
    "sssSSSSSmm",
    "ssssSSSmMM",
    "ssssSSSSSd",
    "sssssSSSSS",
    "ssssssSSSS",
    "sssssssSSS",
)


def _face(ctx: Ctx):
    x, y, z = ctx.local
    pal = ctx.pal
    j = P.grain(ctx, 3) * 0.025
    p = P.Pos(ctx)
    if ctx.face != "front":
        return tone(pal["skin"], 0.58 + P.curve(p, ctx.face, 0.08) + j)
    col = min(9, max(0, int((3.2 - abs(x)) / 0.32)))
    c = FACE[min(len(FACE) - 1, max(0, int((y + 7.4) / 0.33)))][col]
    bright = ctx.params["variant"] != "schrolli"
    if c == "k":
        return mix(tone(pal["gold"], 0.12), tone(pal["skin"], 0.3), 0.25)
    if c in "wip":
        v = {"w": 0.80, "i": 0.52, "p": 0.16}[c]
        q = tone(pal["eye"], 1.0 if bright else v)
        ctx.glow = _lit(q, 1.0 if bright or c == "i" else 0.55)
        return q
    if c == "l":
        return mix(tone(pal["gold"], 0.45), tone(pal["skin"], 0.55), 0.55)
    if c in "mM":
        q = mix(tone(pal["skin"], 0.60), (214, 122, 108, 255), 0.55 if c == "m" else 0.30)
        ctx.glow = _lit(q, 0.15)
        return q
    if c == "r":
        return mix(tone(pal["skin"], 0.74), (244, 160, 140, 255), 0.28)
    v = {"s": 0.70, "S": 0.84, "d": 0.66}[c] - 0.05 * max(0.0, (abs(x) - 2.0)) + j
    q = tone(pal["skin"], v)
    ctx.glow = _lit(q, 0.22)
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


def _hair(base: float):
    under = P.hair("hair", base, shine=0.22, wave=1.1)

    def paint(ctx: Ctx):
        col = under(ctx)
        y = ctx.world[1]
        var = ctx.params["variant"]
        k = max(0.0, min(1.0, (y + 6.0) / 14.0))
        if var == "schrolli":
            col = mix(col, tone(ctx.pal["tip"], 0.86), k * 0.35)
            ctx.glow = _lit(col, 0.16)
        else:
            col = mix(col, tone(ctx.pal["tip"], 0.35 if var == "schrolli_almighty" else 0.5), k * 0.75)
            ctx.glow = _lit(col, 0.55)
        return col
    return paint


def materials(variant: str) -> dict:
    return {
        "skin": P.skin(base=0.78), "face": _face, "hair": _hair(0.70), "brow": P.hair("hair", 0.40), "lash": P.hair("hair", 0.18),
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
