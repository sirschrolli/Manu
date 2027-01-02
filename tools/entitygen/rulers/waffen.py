"""
Die Waffen der Herrscher (seit 2.0, neu am 29.12.): schlank und fein statt klobig. Runde Teile sind Achtecke aus vier Scheiben, Klingen
bestehen aus vielen kurzen, gestuften Gliedern (Rücken, Blatt, Schneide), die sich zur Spitze hin verjüngen und biegen.

Koordinaten jeder Waffe: der Griff liegt um (0, 0, 0), −y zeigt zur Spitze, −z ist die Schneide (die Schlagfläche, das Blatt der Sense).
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, hash01, mix
from . import paint as P
from .paint import tone
from .parts import box, mirror, relief, sbox

#: halbe Kantenlänge und Abstand der Seiten eines Achtecks mit Umkreis 1
_S, _A = math.sin(math.pi / 8), math.cos(math.pi / 8)


#: blanke Klingen: Hier werden keine Schatten eingebacken (die dünnen, übereinanderliegenden Schichten verdunkelten sich sonst gegenseitig)
BLANK = {k: (0, 0) for k in ("blade0", "blade_a_f", "blade_b_f", "blade_c_f", "sword_r_b0", "sword_l_b0")}

#: der Turm von Eisenmark, schlicht (für kleine Flächen: mit Fenster und Tor sähe er wie ein Schädel aus)
KEEP = (
    "X.XX.XX.X",
    "XXXXXXXXX",
    ".XXXXXXX.",
    "..XXXXX..",
    "..XXXXX..",
    "..XXoXX..",
    "..XXoXX..",
    "..XXXXX..",
    "..XXXXX..",
    ".XXXXXXX.",
    "XXXXXXXXX",
)


def diag(m: Model, bone: str) -> str:
    """Der um 45° um die y-Achse gedrehte Hilfsknochen, in dem die schrägen Seiten der Achtecke liegen."""
    name = bone + "_o"
    if name not in m.bones:
        m.bone(name, bone, rotation=(0, 45, 0))
    return name


def octa(m: Model, bone: str, y0: float, y1: float, r: float, mat: str, round_: bool = True):
    """Ein achteckiger Zylinder längs y mit Umkreis ``r`` (``round_=False``: nur zwei Kästen – für ganz dünne Teile)."""
    d = diag(m, bone)
    s, a = r * _S, r * _A
    if not round_:
        h = r * 0.80
        box(m, bone, -h, h, y0, y1, -h, h, mat)
        box(m, d, -h, h, y0 + 0.012, y1 - 0.012, -h, h, mat)
        return
    box(m, bone, -s, s, y0, y1, -a, a, mat)
    box(m, bone, -a, a, y0 + 0.012, y1 - 0.012, -s, s, mat)
    box(m, d, -s, s, y0 + 0.024, y1 - 0.024, -a, a, mat)
    box(m, d, -a, a, y0 + 0.036, y1 - 0.036, -s, s, mat)


def wrap(m: Model, bone: str, y0: float, y1: float, r: float, mat: str, under: str, step: float = 0.72):
    """Ein umwickelter Griff: ein dunkler Kern, darum schräg liegende Windungen."""
    octa(m, bone, y0, y1, r * 0.86, under, False)
    n = max(1, int(round((y1 - y0) / step)))
    for i in range(n):
        b = f"{bone}_w{len(m.bones)}"
        y = y0 + (i + 0.5) * (y1 - y0) / n
        m.bone(b, bone, pivot=(0, y, 0), rotation=(0, 45 * (i % 2), 9 if i % 2 else -9))
        h = r * 0.88
        box(m, b, -h, h, -step * 0.36, step * 0.36, -h, h, mat)


def plume(m: Model, name: str, parent: str, pivot, rotation, ln: float, half: float, mat: str, thick: float = 0.085):
    """Eine schmale Feder aus Metall (die flache Seite zeigt zur Seite): am Kiel schmal, in der Mitte breit, vorn spitz."""
    m.bone(name, parent, pivot=pivot, rotation=rotation)
    for a, b, w0, w1, k in ((0.0, 0.16, 0.45, 0.45, 1.0), (0.16, 0.56, 1.0, 1.0, 1.0), (0.56, 0.76, 0.62, 0.95, 0.94), (0.76, 0.90, 0.20, 0.78, 0.88), (0.90, 1.0, -0.08, 0.5, 0.82)):
        box(m, name, -thick * k, thick * k, -ln * b, -ln * a - (0.0 if a else -0.1), -half * w0, half * w1, mat)


# =============================================================================================
# König Harald: der Kriegshammer und der Turmschild
# =============================================================================================

def war_hammer(m: Model, w: str = "weapon_r"):
    """Der Kriegshammer: ein langer, schlanker Schaft, ein achteckiger Kopf mit ausgestellter Schlagfläche, hinten ein gebogener Rabenschnabel."""
    b, u = "hammer", "hammer_up"
    m.bone(b, w)
    # er fasst tief am Schaft: unter der Faust steht wenig heraus (sonst ginge es ihm bei jedem Schwung durch den Leib)
    m.bone(u, b, pivot=(0, -3.2, 0))
    octa(m, b, -4.0, 7.6, 0.56, "shaft", False)
    octa(m, u, -17.4, -0.6, 0.56, "shaft", False)
    wrap(m, b, -3.5, 3.4, 0.80, "grip", "grip_dark")
    wrap(m, b, 4.5, 7.2, 0.76, "grip", "grip_dark")
    for y in (-4.3, 3.6, 4.1):
        octa(m, b, y, y + 0.42, 1.02 if y != 4.1 else 0.90, "ring")
    octa(m, b, -4.75, -4.35, 0.82, "gold_ring", False)
    octa(m, b, 7.4, 7.8, 0.95, "ring")
    octa(m, b, 7.8, 8.6, 1.22, "pommel")
    octa(m, b, 8.6, 9.0, 0.92, "gold_ring")
    box(m, b, -0.34, 0.34, 9.0, 9.5, -0.34, 0.34, "hammer_spike")
    box(m, b, -0.17, 0.17, 9.5, 10.0, -0.17, 0.17, "hammer_spike")
    b = u
    # Schaftfedern: vier schmale Stahlbänder, unten spitz
    for x0, x1, z0, z1 in ((-0.3, 0.3, -0.92, -0.5), (-0.3, 0.3, 0.5, 0.92), (-0.92, -0.5, -0.3, 0.3), (0.5, 0.92, -0.3, 0.3)):
        box(m, b, x0, x1, -15.8, -8.6, z0, z1, "langet")
        kx, kz = (x1 - x0) * 0.25, (z1 - z0) * 0.25
        box(m, b, x0 + (kx if x1 - x0 > z1 - z0 else 0), x1 - (kx if x1 - x0 > z1 - z0 else 0), -8.6, -7.7, z0 + (kz if z1 - z0 > x1 - x0 else 0), z1 - (kz if z1 - z0 > x1 - x0 else 0), "langet")
    octa(m, b, -8.9, -8.5, 1.05, "gold_ring", False)
    # der Kopf: die Achse liegt längs z (im Hilfsknochen zeigt −y nach vorn zur Schlagfläche)
    h = "hammer_head"
    m.bone(h, b, pivot=(0, -18.2, 0), rotation=(90, 0, 0))
    octa(m, h, -2.0, 2.0, 1.98, "drum")
    octa(m, h, -2.45, -2.0, 2.24, "gold_ring")
    octa(m, h, 2.0, 2.45, 2.24, "gold_ring")
    octa(m, h, -3.9, -2.45, 1.66, "drum_dark")
    octa(m, h, -4.35, -3.9, 2.05, "ring")
    octa(m, h, -4.9, -4.35, 2.35, "hammer_face")
    octa(m, h, -6.5, -4.9, 2.72, "hammer_face")
    octa(m, h, -6.95, -6.5, 2.38, "hammer_plate")
    for x, z in ((0, 0), (1.05, 1.05), (-1.05, 1.05), (1.05, -1.05), (-1.05, -1.05)):                # Dornen auf der Schlagfläche
        box(m, h, x - 0.34, x + 0.34, -7.35, -6.9, z - 0.34, z + 0.34, "hammer_spike")
        box(m, h, x - 0.17, x + 0.17, -7.7, -7.3, z - 0.17, z + 0.17, "hammer_spike")
    octa(m, h, 2.45, 3.5, 1.62, "drum_dark")
    octa(m, h, 3.5, 3.9, 1.92, "ring")
    prev, ln = h, 1.45
    for i in range(7):                                                                             # der Rabenschnabel
        n = f"hammer_beak{i}"
        m.bone(n, prev, pivot=(0, 3.85 if i == 0 else ln - 0.08, 0), rotation=(-3 - 1.9 * i, 0, 0))
        t = i / 6
        wx, wz = 0.86 * (1 - t) ** 0.8 + 0.09, 1.15 * (1 - t) ** 0.85 + 0.10
        box(m, n, -wx, wx, 0, ln, -wz, wz, "beak_back")
        box(m, n, -wx * 0.42, wx * 0.42, 0, ln, -wz - 0.16 * (1 - t), wz + 0.16 * (1 - t), "beak_ridge")
        prev = n
    # an den Seiten der Turm von Eisenmark auf einer Platte aus Amethyst
    for plane, sx in (("west", -1), ("east", 1)):
        sbox(m, b, sx, 1.5, 2.02, -19.75, -16.65, -1.45, 1.45, "amethyst_plate")
        relief(m, b, KEEP, {"X": "cast", "o": None}, (2.02 * sx, -18.2, 0), px=0.21, depth=0.16, plane=plane, sink=0.05)
    # oben ein kleiner Zinnenkranz mit Spitze
    octa(m, b, -20.6, -19.7, 1.15, "drum_dark")
    octa(m, b, -21.0, -20.6, 1.4, "gold_ring")
    for k in range(4):
        x, z = ((1.0, 0), (0, 1.0), (-1.0, 0), (0, -1.0))[k]
        box(m, b, x - 0.27, x + 0.27, -21.75, -21.0, z - 0.27, z + 0.27, "ring")
    box(m, b, -0.38, 0.38, -22.4, -21.0, -0.38, 0.38, "hammer_spike")
    box(m, b, -0.24, 0.24, -23.6, -22.4, -0.24, 0.24, "hammer_spike")
    box(m, b, -0.11, 0.11, -24.7, -23.6, -0.11, 0.11, "hammer_spike")


def tower_shield(m: Model, w: str = "weapon_l"):
    """Der Turmschild: fünf schmale Bahnen in einem Bogen, dünner Silberrand, oben ein feiner Zinnenkranz, in der Mitte der Turm."""
    b = "shield"
    m.bone(b, w)
    box(m, b, -2.3, 2.3, -0.34, 0.34, -0.34, 0.34, "grip")
    mirror(lambda s, sx: sbox(m, b, sx, 1.9, 2.5, -0.7, 0.7, -3.2, 0.3, "iron_bar"))
    top, low, z = -9.6, 8.0, -3.2

    def panel(bone, x0, x1, sx, y0, y1, edge):
        sbox(m, bone, sx, x0, x1, y0, y1, -0.42, 0.02, "shield")
        sbox(m, bone, sx, x0, x1, y0 - 0.42, y0 + 0.12, -0.56, 0.12, "shield_rim")
        sbox(m, bone, sx, x0, x1, y1 - 0.12, y1 + 0.42, -0.56, 0.12, "shield_rim")
        if edge:
            sbox(m, bone, sx, x1 - 0.12, x1 + 0.3, y0 - 0.42, y1 + 0.42, -0.56, 0.12, "shield_rim")

    m.bone("shield_c", b, pivot=(0, 0, z))
    box(m, "shield_c", -2.2, 2.2, top, low, -0.42, 0.02, "shield")
    box(m, "shield_c", -2.2, 2.2, top - 0.42, top + 0.12, -0.56, 0.12, "shield_rim")
    box(m, "shield_c", -2.2, 2.2, low - 0.12, low + 0.42, -0.56, 0.12, "shield_rim")
    for x in (-1.75, -0.35, 1.05):
        box(m, "shield_c", x, x + 0.7, top - 1.25, top - 0.35, -0.5, 0.06, "shield_rim")
    relief(m, "shield_c", KEEP, {"X": "cast", "o": ("cast_dark", 0.06)}, (0, -3.6, -0.42), px=0.42, depth=0.26, sink=0.08)
    for y, h in ((1.4, 0.2), (6.2, 0.2)):                                                          # zwei Zierleisten unter dem Turm
        box(m, "shield_c", -1.9, 1.9, y, y + h, -0.52, -0.3, "gold_ring")
    for k in range(4):                                                                             # Fallgitter dazwischen
        x = -1.5 + k * 1.0
        box(m, "shield_c", x - 0.13, x + 0.13, 1.6, 6.2, -0.55, -0.34, "iron_bar")
    for y in (2.9, 4.5):
        box(m, "shield_c", -1.8, 1.8, y - 0.11, y + 0.11, -0.52, -0.34, "iron_bar")

    def side(s, sx):
        m.bone(f"shield_{s}", "shield_c", pivot=(2.16 * sx, 0, 0), rotation=(0, -15 * sx, 0))
        panel(f"shield_{s}", 0, 1.75, sx, top + 0.25, low - 0.2, False)
        sbox(m, f"shield_{s}", sx, 0.55, 1.25, top - 1.0, top - 0.1, -0.5, 0.06, "shield_rim")
        m.bone(f"shield2_{s}", f"shield_{s}", pivot=(1.72 * sx, 0, 0), rotation=(0, -17 * sx, 0))
        panel(f"shield2_{s}", 0, 1.5, sx, top + 0.8, low - 0.65, True)
        for q in (f"shield_{s}", f"shield2_{s}"):                                                   # Stoßleisten auf den Fugen, mit Nieten
            sbox(m, q, sx, -0.17, 0.17, top + 0.7, low - 0.6, -0.58, -0.3, "iron_bar")
            for y in (-7.6, -4.0, -0.4, 3.2, 6.4):
                sbox(m, q, sx, -0.26, 0.26, y - 0.26, y + 0.26, -0.68, -0.4, "gold_ring")
    mirror(side)


# =============================================================================================
# Herzogin Morwen: die Rabensense
# =============================================================================================

def raven_scythe(m: Model, w: str = "weapon_r"):
    """Die Rabensense: ein dünner, geschwungener Schaft aus Ebenholz, oben ein kleiner Rabenkopf, sein Schnabel wird zum Sichelblatt."""
    b = "scythe"
    m.bone(b, w)
    # sie fasst tief: über der Faust ist viel Schaft, darunter wenig – so geht das untere Ende bei den weiten Schwüngen am Leib vorbei
    octa(m, b, -13.8, 5.2, 0.47, "shaft", False)
    wrap(m, b, -2.8, 2.8, 0.66, "wrap", "shaft")
    for y in (-3.3, 2.95, -8.4, -9.3):
        octa(m, b, y, y + 0.34, 0.84 if y > -8 else 0.72, "ferrule")
    m.bone("shaft_low", b, pivot=(0, 5.0, 0), rotation=(6, 0, 0))
    octa(m, "shaft_low", 0, 5.0, 0.45, "shaft", False)
    wrap(m, "shaft_low", 1.4, 4.6, 0.62, "wrap", "shaft")
    m.bone("shaft_low2", "shaft_low", pivot=(0, 4.8, 0), rotation=(6, 0, 0))
    octa(m, "shaft_low2", 0, 0.8, 0.42, "shaft", False)
    octa(m, "shaft_low2", 0.4, 0.8, 0.72, "ferrule")
    octa(m, "shaft_low2", 0.8, 1.5, 0.52, "ferrule", False)
    box(m, "shaft_low2", -0.24, 0.24, 1.5, 2.2, -0.24, 0.24, "point")
    box(m, "shaft_low2", -0.12, 0.12, 2.2, 2.8, -0.12, 0.12, "point")
    m.bone("shaft_top", b, pivot=(0, -13.6, 0), rotation=(-5, 0, 0))
    octa(m, "shaft_top", -5.0, 0, 0.47, "shaft", False)
    octa(m, "shaft_top", -1.2, -0.85, 0.8, "ferrule")
    m.bone("shaft_top2", "shaft_top", pivot=(0, -4.8, 0), rotation=(-4, 0, 0))
    octa(m, "shaft_top2", -4.6, 0, 0.47, "shaft", False)
    octa(m, "shaft_top2", -4.4, -3.9, 0.92, "ferrule")
    octa(m, "shaft_top2", -3.9, -3.5, 0.74, "ferrule", False)
    # der Rabenkopf: Schädel, Scheitel, Kehle, halb offener Schnabel
    r = "raven"
    m.bone(r, "shaft_top2", pivot=(0, -4.9, 0), rotation=(8, 0, 0))
    box(m, r, -0.82, 0.82, -1.5, 0.5, -0.9, 1.3, "raven_head")
    box(m, r, -0.66, 0.66, -2.0, -1.4, -0.5, 1.5, "raven_head")
    box(m, r, -0.7, 0.7, -0.9, 1.1, 1.1, 1.9, "raven_head")
    box(m, r, -0.56, 0.56, 0.4, 1.3, -0.4, 1.2, "raven_head")
    mirror(lambda s, sx: (
        sbox(m, r, sx, 0.7, 0.98, -1.15, -0.55, -0.55, 0.05, "garnet_glow"),
        sbox(m, r, sx, 0.72, 0.95, -1.42, -1.15, -0.85, 0.3, "ferrule"),
    ))
    m.bone("raven_bill", r, pivot=(0, 0.35, -0.7), rotation=(24, 0, 0))                                # der untere Schnabel
    box(m, "raven_bill", -0.46, 0.46, -0.3, 0.34, -1.2, 0.3, "beak_steel")
    box(m, "raven_bill", -0.30, 0.30, -0.24, 0.2, -2.0, -1.1, "beak_steel")
    box(m, "raven_bill", -0.14, 0.14, -0.2, 0.04, -2.6, -1.9, "beak_steel")
    for i in range(9):                                                                             # Nackenfedern: eng übereinander, nach hinten unten
        t = i / 8
        ln = 3.1 + 1.3 * math.sin(math.pi * min(1.0, t * 1.15)) - 0.5 * t
        plume(m, f"nape{i}", r, (0.09 if i % 2 else -0.09, -1.8 + 2.9 * t, 0.9 + 1.0 * math.sin(math.pi * t)), (-(80 + 62 * t), 0, 0), ln, 0.40, "steel_feather")
    # das Blatt: dreizehn kurze Glieder, Rücken – Blatt – Schneide
    n = 13
    prev = r
    for i in range(n):
        t = i / (n - 1)
        ln = 1.95 - 0.35 * t
        q = f"blade{i}"
        m.bone(q, prev, pivot=(0, -1.15, -0.85) if i == 0 else (0, 0.02, -(1.95 - 0.35 * (i - 1) / (n - 1)) + 0.05), rotation=(3 if i == 0 else 4.7, 0, 0))
        h = 2.55 * (1 - t) ** 0.72 + 0.16
        back = 0.34 * (1 - t) + 0.10
        box(m, q, -0.24 + 0.10 * t, 0.24 - 0.10 * t, -back, h * 0.26, -ln, 0.08, "blade_back")
        box(m, q, -0.145 + 0.05 * t, 0.145 - 0.05 * t, h * 0.24, h * 0.74, -ln, 0.08, "blade_side")
        box(m, q, -0.065, 0.065, h * 0.72, h, -ln, 0.08, "blade_edge")
        if 1 <= i <= 8:                                                                            # Federn auf dem Rücken des Blatts
            k = f"barb{i}"
            plume(m, k, q, (0, -back + 0.16, -ln * 0.55), (-76, 0, 0), 2.0 - 0.11 * i, 0.24, "steel_feather", 0.075)
        prev = q
    box(m, "blade0", -0.5, 0.5, -0.55, 0.85, -1.1, 0.5, "beak_steel")
    box(m, "blade0", -0.36, 0.36, -0.45, 1.3, -1.9, -1.0, "beak_steel")


# =============================================================================================
# Fürst Kasimir: die Doppelklinge
# =============================================================================================

def _flame(m: Model, bone: str, d: int, y0: float, length: float, n: int = 23):
    """Eine Flammenklinge: Beide Schneiden laufen gemeinsam in weichen Wellen, die zur Spitze hin ruhiger werden; darin ein goldener Grat."""
    f = f"{bone}_f"
    m.bone(f, bone)
    f1, f2 = f + "1", f + "2"                                                                      # je Schicht ein Knochen: so stört keine die andere
    m.bone(f1, f)
    m.bone(f2, f)
    seg = length / n
    for i in range(n):
        t = (i + 0.5) / n
        wide = 1.12 + 0.26 * math.sin(min(1.0, t * 2.2) * math.pi * 0.5) if t < 0.5 else 1.38 * max(0.0, 1 - ((t - 0.5) / 0.5) ** 1.7) + 0.05
        off = 0.36 * math.sin(t * math.tau * 3.4) * (1 - t) ** 0.7
        lo, hi = sorted((d * (y0 + i * seg), d * (y0 + (i + 1) * seg)))
        box(m, f, -0.05, 0.05, lo, hi, -wide + off, wide + off, "blade_edge")
        box(m, f1, -0.12, 0.12, lo, hi, -wide * 0.70 + off, wide * 0.70 + off, "blade")
        c = 0.30 * (1 - 0.55 * t)
        if t < 0.72:
            box(m, f2, -0.19, 0.19, lo, hi, -c + off * 0.8, c + off * 0.8, "blade_core")
        elif wide > 0.3:
            box(m, f2, -0.16, 0.16, lo, hi, -c * 0.6 + off * 0.8, c * 0.6 + off * 0.8, "blade_ridge")


def twin_blade(m: Model, bone: str, d: int, at: float = 0.0, grip: str | None = None):
    """Eine Hälfte der Doppelklinge (``d``: −1 nach oben, +1 nach unten), ihr Ansatz liegt ``at`` weiter vom Griff; ``grip``: ein Knochen, der
    ihr einen eigenen Griff mit Knauf gibt (zweite Phase: zwei einzelne Klingen)."""
    if grip:
        if grip not in m.bones:
            m.bone(grip, bone)
        octa(m, grip, -3.4, 3.2, 0.5, "grip_core", False)
        wrap(m, grip, -2.9, 2.7, 0.68, "grip", "grip_core")
        octa(m, grip, 2.8, 3.2, 0.86, "gold")
        octa(m, grip, 3.2, 4.0, 0.98, "ruby_mount")
        octa(m, grip, 4.0, 4.3, 0.6, "gold", False)
    g = 4.4 + at
    s = f"{bone}_sun"
    m.bone(s, bone, pivot=(0, d * g, 0), rotation=(0, 0, 90))                                          # die Sonnenscheibe (Achse längs x)
    octa(m, bone, *sorted((d * (g - 1.75), d * (g - 1.40))), 0.86, "gold")
    octa(m, bone, *sorted((d * (g - 1.45), d * (g - 0.9))), 0.62, "gold", False)
    octa(m, s, -0.28, 0.28, 1.36, "gold")
    octa(m, s, -0.38, 0.38, 1.0, "sun_disc")
    octa(m, s, -0.48, 0.48, 0.46, "ruby", False)
    for k in range(12):                                                                            # Strahlen in der Ebene der Klinge
        a = k * 30.0
        if min(abs((a - e + 180) % 360 - 180) for e in (0, 180)) < 25:
            continue                                                                               # dort sitzen Klinge und Griff
        q = f"{s}{k}"
        m.bone(q, bone, pivot=(0, d * g, 0), rotation=(a, 0, 0))
        ln = 1.15 if k % 2 else 1.75
        box(m, q, -0.17, 0.17, -1.3 - ln * 0.55, -1.25, -0.24, 0.24, "ray")
        box(m, q, -0.11, 0.11, -1.3 - ln, -1.25 - ln * 0.5, -0.13, 0.13, "ray_tip")
    box(m, bone, -0.32, 0.32, *sorted((d * (g + 1.1), d * (g + 2.1))), -0.82, 0.82, "gold")
    box(m, bone, -0.27, 0.27, *sorted((d * (g + 2.0), d * (g + 2.8))), -0.46, 0.46, "gold")
    _flame(m, bone, d, g + 1.2, 17.0)


def twin_center(m: Model, bone: str, low: float):
    """Der lange Griff der Doppelklinge: beide Hände haben Platz (die rechte um 0, die linke darunter)."""
    octa(m, bone, -3.2, low, 0.5, "grip_core", False)
    wrap(m, bone, -2.7, 1.55, 0.68, "grip", "grip_core")
    wrap(m, bone, 2.35, low - 0.3, 0.68, "grip", "grip_core")
    octa(m, bone, 1.5, 2.4, 0.86, "gold")
    octa(m, bone, 1.75, 2.15, 1.0, "ruby_mount")


# =============================================================================================
# Graf Ansgar: zwei Silberklingen
# =============================================================================================

def silver_blade(m: Model, bone: str, length: float):
    """Eine schlanke, gebogene Klinge: Rücken, Blatt mit Hohlkehle, Schneide; Parierstange aus feinen Schwanenfedern, am Knauf ein Schwanenhals."""
    octa(m, bone, -2.5, 2.6, 0.44, "grip_core", False)
    wrap(m, bone, -2.3, 2.3, 0.58, "grip", "grip_core", 0.6)
    octa(m, bone, 2.4, 2.75, 0.74, "silver")
    prev = bone
    for i, (deg, ln, r) in enumerate(((22, 0.95, 0.36), (38, 0.9, 0.32), (52, 0.8, 0.30))):           # der Hals des Schwans
        n = f"{bone}_neck{i}"
        m.bone(n, prev, pivot=(0, 2.75 if i == 0 else 0.82, 0), rotation=(deg if i == 0 else 40, 0, 0))
        box(m, n, -r, r, -0.05, ln, -r, r, "swan_white")
        prev = n
    box(m, prev, -0.36, 0.36, 0.5, 1.15, -0.62, 0.36, "swan_white")
    box(m, prev, -0.2, 0.2, 0.62, 0.95, -1.35, -0.55, "beak")
    octa(m, bone, -2.95, -2.5, 0.78, "silver")
    box(m, bone, -0.42, 0.42, -3.6, -2.7, -0.95, 0.95, "silver")
    box(m, bone, -0.5, 0.5, -3.35, -2.95, -0.34, 0.34, "emerald")
    for q in (-1, 1):
        for i, (deg, ln) in enumerate(((56, 3.9), (67, 3.8), (78, 3.4), (89, 2.9), (100, 2.2))):
            n = f"{bone}_g{i}{'a' if q < 0 else 'b'}"
            plume(m, n, bone, (0.07 if i % 2 else -0.07, -3.25 + 0.12 * i, q * 0.7), (-deg * q, 0, 0), ln, 0.30, "silver_quill", 0.10)
    n = 11
    seg = length / n
    prev = bone
    for i in range(n):
        t = i / (n - 1)
        b = f"{bone}_b{i}"
        m.bone(b, prev, pivot=(0, -3.5 if i == 0 else -seg + 0.04, 0), rotation=(1.5 if i == 0 else -1.9, 0, 0))
        half = 0.80 * (1 - t * 0.38) if i < n - 2 else (0.36 if i == n - 2 else 0.17)
        back = 0.50 * (1 - t * 0.25) if i < n - 2 else (0.44 if i == n - 2 else 0.36)
        box(m, b, -0.17, 0.17, -seg, 0.02, back - 0.30, back, "blade_back")
        box(m, b, -0.105, 0.105, -seg, 0.02, -half * 0.62, back - 0.26, "blade")
        box(m, b, -0.05, 0.05, -seg, 0.02, -half, -half * 0.58, "blade_edge")
        if 0 < i < 7:
            box(m, b, -0.125, 0.125, -seg, 0.02, -0.10, 0.12, "fuller")
        prev = b


# =============================================================================================
# Bemalen
# =============================================================================================

def edge(key: str = "blade", base: float = 0.86):
    """Eine blanke Schneide: fast weiß, mit kleinen Lichtern und Scharten."""
    def paint(ctx: Ctx):
        v = base + P.n3(ctx, 1.4, 0.6, 1.4, 171) * 0.22 + P.grain(ctx, 172) * 0.05
        if hash01(ctx.u // 2, ctx.v // 3, 173) > 0.95:
            v -= 0.16
        return tone(ctx.pal[key], min(0.99, v))
    return paint


def side(key: str = "blade", base: float = 0.56, along: str = "y", line: str | None = None, seed: int = 181):
    """Das Blatt: ein Verlauf vom dunklen Rücken zur hellen Schneide, Schliffspuren quer dazu; ``line``: feine Einlage in dieser Farbe."""
    def paint(ctx: Ctx):
        p = P.Pos(ctx)
        x, y, z = ctx.world
        k = p.v if along == "y" else p.u
        v = base + (k - 0.4) * 0.22 + P.n3(ctx, 0.5, 0.35, 0.5, seed) * 0.2 + (hash01(int(math.floor((y + z) * 1.6)), seed) - 0.5) * 0.10
        if (y * 0.7 + z) % 7.0 < 0.8:
            v += 0.14                                                                              # ein Lichtstreif wandert über das Blatt
        if line and (p.t if along == "y" else p.l) < p.px and ctx.face in P.SIDES:
            return tone(ctx.pal[line], 0.6 + P.grain(ctx, seed + 1) * 0.1)
        return tone(ctx.pal[key], v + P.grain(ctx, seed + 2) * 0.03)
    return paint


def core(key: str, inlay: str, base: float = 0.5):
    """Der Mittelgrat, abwechselnd blank und mit eingelegten Rauten."""
    def paint(ctx: Ctx):
        p = P.Pos(ctx)
        y = ctx.world[1]
        k = (y * 0.5) % 1.0
        if abs(k - 0.5) < 0.26 and p.w > p.px:
            return tone(ctx.pal[inlay], 0.72 - abs(k - 0.5) * 0.8)
        return tone(ctx.pal[key], base + P.curve(p, ctx.face, 0.14) + P.grain(ctx, 191) * 0.05)
    return paint


def cast(key: str, base: float = 0.7):
    """Gegossenes Relief: ein Verlauf über das ganze Bild statt je Stück (sonst sähe man die einzelnen Quader)."""
    def paint(ctx: Ctx):
        x, y, z = ctx.world
        v = base + P.n3(ctx, 0.5, 0.5, 0.5, 198) * 0.22 + P.grain(ctx, 199) * 0.03
        v += {"top": 0.14, "bottom": -0.25}.get(ctx.face, 0.0)
        return tone(ctx.pal[key], v)
    return paint


def quill(key: str, base: float = 0.6):
    """Eine Feder aus Metall: heller Kiel, feine Rippen."""
    def paint(ctx: Ctx):
        p = P.Pos(ctx)
        wide = max(p.w, 0.2)
        d = abs(p.u - 0.5) * wide
        v = base + (0.2 if d < p.px * 0.6 else 0.0) - d * 0.2 + (0.09 if (ctx.t + int(d / p.px)) % 3 == 0 else 0.0)
        return tone(ctx.pal[key], v + P.grain(ctx, 195) * 0.04)
    return paint


def harald(steel="steel", dark="steel", gold="gold", violet="purple", leather="leather", wood="wood") -> dict:
    def drum(p, c):
        x, y, z = c.local
        return 0.8 if abs((y * 1.1 + x * 0.3) % 1.0 - 0.5) < 0.16 else 0.0
    return {
        "shaft": P.wood(wood, 0.36), "grip": P.leather(leather, 0.5), "grip_dark": P.leather(leather, 0.24), "ring": P.band(steel, 0.66), "gold_ring": P.band(gold, 0.6),
        "pommel": P.plate(steel, None, 0.52, rnd=0.22), "langet": P.plate(steel, None, 0.6, rnd=0.1, worn=0.5), "drum": P.plate(steel, None, 0.42, rnd=0.08, engrave=drum, engrave_key=violet, worn=0.2),
        "drum_dark": P.plate(dark, None, 0.24, rnd=0.1, worn=0.2), "hammer_face": P.plate(steel, None, 0.58, rnd=0.06, worn=0.7), "hammer_plate": P.plate(steel, None, 0.72, rnd=0.05, scratch=0.05),
        "hammer_spike": P.plate(steel, None, 0.74, worn=0.6), "beak_back": P.plate(steel, None, 0.5, rnd=0.12, worn=0.5), "beak_ridge": edge(steel, 0.8),
        "amethyst_plate": P.plate(violet, gold, 0.4, rim=0.5, rnd=0.06), "iron_bar": P.plate(dark, None, 0.4, rnd=0.12), "shield_rim": P.band(steel, 0.68), "cast": cast(steel, 0.76), "cast_dark": cast(violet, 0.2),
    }


def morwen(dark="steel", steel="silver", bright="edge", wood="ebony", leather="red", gem="garnet") -> dict:
    return {
        "shaft": P.wood(wood, 0.5), "wrap": P.leather(leather, 0.42), "ferrule": P.band(steel, 0.66), "point": P.plate(steel, None, 0.72, worn=0.6),
        "raven_head": P.plate(dark, None, 0.56, rnd=0.12, worn=0.5, scratch=0.04), "beak_steel": P.plate(steel, None, 0.52, rnd=0.12, worn=0.6), "steel_feather": quill(dark, 0.62),
        "blade_back": side(dark, 0.5, "y"), "blade_side": side(steel, 0.56, "y", "garnet"), "blade_edge": edge(bright, 0.88), "garnet_glow": P.gem(gem, 0.9),
    }


def kasimir(gold="gold", blade="blade", leather="brown", ruby="ruby") -> dict:
    return {
        "grip": P.leather(leather, 0.52), "grip_core": P.leather(leather, 0.22), "sun_disc": P.plate(gold, None, 0.72, rnd=0.05), "blade": side(blade, 0.55, "x"),
        "blade_edge": edge(blade, 0.9), "blade_core": core(blade, gold, 0.42), "blade_ridge": side(blade, 0.42, "x"), "ruby_mount": P.plate(ruby, None, 0.5, rnd=0.2),
    }


def ansgar(silver="silver", leather="green", blade="blade") -> dict:
    return {
        "grip": P.leather(leather, 0.5), "grip_core": P.leather(leather, 0.2), "blade": side(blade, 0.58, "x"), "blade_edge": edge(blade, 0.94), "blade_back": side(blade, 0.4, "x"),
        "fuller": P.plate(blade, None, 0.34, worn=0.1, rnd=0.04), "silver_quill": quill(silver, 0.64),
    }
