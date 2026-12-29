"""
Der Ritter (seit 2.0): einer der vier Kämpfer unter den kleineren Herrschern. Aufrecht, gerüstet, hinter dem Wappenschild.

Rüstung nach Rang: 1 Kettenhemd unter dem Wappenrock, einfache Eisen an Knie und Schulter; 2 Brustplatte, Halsberge, geschobene
Schulterstücke; 3 der gerippte Prunkharnisch mit Kanten aus Edelmetall, dazu bei Herzögen und Königen der Hermelinkragen.
Langschwert und Dreieckschild. In der zweiten Phase bricht der Harnisch, er wirft den Schild fort und führt das Schwert mit beiden Händen.
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, hash01, mix
from . import lords, waffen
from . import paint as P
from .lords import crest
from .paint import tone
from .parts import box, mirror, sbox
from .rig import skeleton
from .waffen import octa, wrap

FACES = ("m1", "m3", "m5", "m6", "m8", "f1", "f2", "f3")
HAIR = ("short", "bald", "long", "tail", "curls", "bun")
BEARD = ("full", "long", "goat", "stache")
#: Rüstungsklassen: Knochen → (von, bis)
CLASSES = {
    "surcoat": (1, 1), "spaulder_r": (1, 1), "spaulder_l": (1, 1), "cap_r": (1, 1), "cap_l": (1, 1), "vamb1_r": (1, 1), "vamb1_l": (1, 1),
    "breast2": (2, 2), "fauld2": (2, 2), "pauld2_r": (2, 2), "pauld2_l": (2, 2), "gorget2": (2, 2), "leg2_r": (2, 2), "leg2_l": (2, 2), "vamb2_r": (2, 2), "vamb2_l": (2, 2),
    "breast3": (3, 3), "fauld3": (3, 3), "pauld3_r": (3, 3), "pauld3_l": (3, 3), "gorget3": (3, 3), "leg3_r": (3, 3), "leg3_l": (3, 3), "vamb3_r": (3, 3), "vamb3_l": (3, 3),
    "tass3_r": (3, 3), "tass3_l": (3, 3),
}
REGAL = ("mantle",)
HELM = ("helm",)
WHOLE = ("surcoat", "breast2", "breast3", "spaulder_l", "cap_l", "pauld2_l", "pauld3_l", "gorget3", "helm", "shield", "mantle")
BROKEN = ("wrap_arm", "wrap_chest", "strap")
#: gibt nach, wenn eine Waffe vorbeistreicht
LOOSE = ("plume1",)


# =============================================================================================
# Waffen
# =============================================================================================

def longsword(m: Model, w: str = "weapon_r"):
    """Das Langschwert: lange, gerade Klinge mit Hohlkehle, geschwungene Parierstange, Griff für zwei Hände, Knauf mit Stein."""
    b = "sword"
    m.bone(b, w)
    octa(m, b, -2.6, 6.4, 0.46, "grip_core", False)
    wrap(m, b, -2.2, 2.0, 0.64, "grip", "grip_core", 0.62)
    octa(m, b, 2.0, 2.4, 0.78, "trim", False)
    wrap(m, b, 2.5, 5.6, 0.60, "grip", "grip_core", 0.62)
    octa(m, b, 5.7, 6.0, 0.72, "trim", False)
    m.bone("pommel", b, pivot=(0, 7.0, 0), rotation=(0, 0, 90))                              # der Knauf: eine Scheibe, Achse quer
    octa(m, "pommel", -0.52, 0.52, 1.12, "pommel")
    octa(m, "pommel", -0.66, 0.66, 0.62, "gem", False)
    # Parierstange: Mitte, zwei Arme, die sich zur Klinge biegen, Enden als Knospen
    box(m, b, -0.55, 0.55, -3.35, -2.45, -1.0, 1.0, "guard")
    box(m, b, -0.32, 0.32, -4.4, -3.3, -0.72, 0.72, "guard")
    for d, s in ((-1, "a"), (1, "b")):
        m.bone(f"quillon_{s}", b, pivot=(0, -2.9, 0.9 * d), rotation=(9 * d, 0, 0))
        box(m, f"quillon_{s}", -0.36, 0.36, -0.34, 0.34, *sorted((0, 1.7 * d)), "guard")
        m.bone(f"quillon2_{s}", f"quillon_{s}", pivot=(0, 0, 1.6 * d), rotation=(13 * d, 0, 0))
        box(m, f"quillon2_{s}", -0.29, 0.29, -0.28, 0.28, *sorted((0, 1.5 * d)), "guard")
        box(m, f"quillon2_{s}", -0.42, 0.42, -0.42, 0.42, *sorted((1.35 * d, 2.05 * d)), "trim")
    n = 10
    y0, ln = -3.9, 23.2
    for i in range(n):
        t = i / (n - 1)
        lo, hi = y0 - ln * (i + 1) / n, y0 - ln * i / n
        half = 1.18 - 0.42 * t if i < n - 1 else 0.44
        # je Glied eigene Dicken: So liegt nichts in einer Ebene
        box(m, b, -0.055, 0.055, lo, hi, -half, half, "blade_edge")
        box(m, b, -0.15 + 0.03 * t, 0.15 - 0.03 * t, lo, hi, -half * 0.70, half * 0.70, "blade")
        if t < 0.70:
            box(m, b, -0.19 + 0.03 * t, 0.19 - 0.03 * t, lo, hi, -0.20, 0.20, "fuller")
        else:
            box(m, b, -0.20 + 0.07 * t, 0.20 - 0.07 * t, lo, hi, -half * 0.28, half * 0.28, "blade_ridge")
    box(m, b, -0.05, 0.05, y0 - ln - 0.75, y0 - ln, -0.22, 0.22, "blade_edge")
    box(m, b, -0.04, 0.04, y0 - ln - 1.3, y0 - ln - 0.7, -0.10, 0.10, "blade_edge")


#: Umriss des Dreieckschilds: (oben, unten, halbe Breite)
OUTLINE = ((-6.6, 1.2, 5.0), (1.2, 2.7, 4.7), (2.7, 4.0, 4.1), (4.0, 5.1, 3.3), (5.1, 6.1, 2.4), (6.1, 7.0, 1.4))


def heater_shield(m: Model, w: str = "weapon_l"):
    """Der Dreieckschild, leicht gewölbt: vorn das ganze Wappen, außen ein schmaler Rand, hinten Riemen."""
    b = "shield"
    m.bone(b, w)
    box(m, b, -2.0, 2.0, -0.34, 0.34, -0.34, 0.34, "grip")
    mirror(lambda s, sx: sbox(m, b, sx, 1.7, 2.3, -0.6, 0.6, -2.7, 0.3, "iron"))
    z, k = -2.8, 2.6
    m.bone("shield_c", b, pivot=(0, 0, z))
    m.bone("shield_r", "shield_c", pivot=(-k, 0, 0), rotation=(0, 15, 0))
    m.bone("shield_l", "shield_c", pivot=(k, 0, 0), rotation=(0, -15, 0))
    for i, (y0, y1, half) in enumerate(OUTLINE):
        c = min(half, k)
        box(m, "shield_c", -c, c, y0, y1, -0.40, 0.05, "crest_c")
        if half > k:
            sbox(m, "shield_r", -1, 0, half - k, y0, y1, -0.40, 0.05, "crest_r")
            sbox(m, "shield_l", 1, 0, half - k, y0, y1, -0.40, 0.05, "crest_l")
        below = OUTLINE[i + 1][2] if i + 1 < len(OUTLINE) else 0.0
        for s, sx in (("r", -1), ("l", 1)):                                                   # der Rand folgt den Stufen
            if half > k:
                q = f"shield_{s}"
                sbox(m, q, sx, half - k - 0.08, half - k + 0.32, y0 - (0.38 if i == 0 else 0.0), y1 + 0.32, -0.54, 0.12, "shield_rim")
                sbox(m, q, sx, max(below - k, 0.0), half - k - 0.02, y1 - 0.06, y1 + 0.32, -0.53, 0.11, "shield_rim")
            else:
                sbox(m, "shield_c", sx, half - 0.08, half + 0.32, y0, y1 + 0.32, -0.54, 0.12, "shield_rim")
            if below < min(half, k):
                sbox(m, "shield_c", sx, below, min(half, k) + (0.02 if half <= k else 0.0), y1 - 0.06, y1 + 0.32, -0.53, 0.11, "shield_rim")
    box(m, "shield_c", -k - 0.05, k + 0.05, OUTLINE[0][0] - 0.38, OUTLINE[0][0] + 0.06, -0.55, 0.13, "shield_rim")
    for s, sx in (("r", -1), ("l", 1)):
        sbox(m, f"shield_{s}", sx, 0, 5.0 - k, OUTLINE[0][0] - 0.38, OUTLINE[0][0] + 0.06, -0.55, 0.13, "shield_rim")
        for y in (-5.9, -2.6, 0.6):                                                            # Nieten
            sbox(m, f"shield_{s}", sx, 1.55, 2.0, y - 0.22, y + 0.22, -0.62, -0.3, "trim")


# =============================================================================================
# Leib
# =============================================================================================

def build() -> Model:
    m = Model("knight", 512, 256)
    m.tex_res = 2
    skeleton(m)

    # ================================================================== Kettenhemd über dem Wams (bei allen darunter)
    box(m, "chest", -4.0, 4.0, -7, 0, -2.2, 2.2, "gambeson", 0.02)
    box(m, "chest", -2.4, 2.4, -7.9, -7, -1.9, 1.9, "mail")
    box(m, "belly", -3.7, 3.7, -4.8, 0.4, -2.1, 2.1, "mail_low")
    box(m, "hips", -3.9, 3.9, -1.2, 1.8, -2.4, 2.4, "mail_low", 0.02)
    box(m, "neck", -1.4, 1.4, -1.7, 1.0, -1.4, 1.4, "skin")

    # ================================================================== Klasse 1: der Wappenrock
    b = "surcoat"
    m.bone(b, "chest")
    box(m, b, -4.25, 4.25, -6.8, 0.3, -2.5, 2.5, "surcoat")
    m.cube(b, (-5, -8.3, -4.12), (10, 10, 3.0), "crest_chest", inflate=-1.42)                    # 20 × 20 Bildpunkte auf 7 × 7 Einheiten
    mirror(lambda s, sx: sbox(m, b, sx, 1.7, 4.1, -7.5, -6.6, -2.3, 2.3, "surcoat"))
    box(m, "belly", -3.95, 3.95, -4.9, 0.6, -2.35, 2.35, "surcoat_low")

    # ================================================================== Klasse 2: glatte Brustplatte, Halsberge, Bauchreifen
    b = "breast2"
    m.bone(b, "chest")
    box(m, b, -4.4, 4.4, -6.7, 0.2, -2.8, 2.7, "cuirass2", 0.03)
    box(m, b, -3.6, 3.6, -6.0, -0.4, -3.7, -2.7, "breast2")
    box(m, b, -2.6, 2.6, -5.3, -1.1, -4.1, -3.4, "breast2")
    box(m, b, -2.3, 2.3, -7.1, -6.3, -3.0, -2.2, "trim")
    m.bone("fauld2", "belly")
    for i, (w, y) in enumerate(((4.2, -3.9), (4.1, -2.5), (4.3, -1.1))):
        box(m, "fauld2", -w, w, y, y + 1.6, -2.55 - 0.1 * i, 2.55 + 0.1 * i, "lame2")
    m.bone("gorget2", "chest")
    box(m, "gorget2", -3.1, 3.1, -8.3, -6.8, -2.7, 2.6, "gorget2")

    # ================================================================== Klasse 3: der gerippte Prunkharnisch
    b = "breast3"
    m.bone(b, "chest")
    box(m, b, -4.6, 4.6, -6.9, 0.2, -2.9, 2.9, "cuirass3", 0.04)
    box(m, b, -3.9, 3.9, -6.3, -0.3, -3.8, -2.8, "breast3")
    m.cube(b, (-5, -8.4, -5.72), (10, 10, 3.0), "crest_enamel", inflate=-1.62)                   # das Wappen in Schmelz auf der Brust
    for x0, x1, y0, y1 in ((-3.62, 3.62, -7.05, -6.72), (-3.62, 3.62, -0.08, 0.25), (-3.68, -3.32, -6.9, 0.1), (3.32, 3.68, -6.9, 0.1)):
        box(m, b, x0, x1, y0, y1, -4.30, -3.4, "trim")
    m.bone("fauld3", "belly")
    for i, (w, y) in enumerate(((4.3, -4.2), (4.2, -3.0), (4.3, -1.8), (4.5, -0.6))):
        box(m, "fauld3", -w, w, y, y + 1.4, -2.7 - 0.12 * i, 2.7 + 0.12 * i, "lame3")
    m.bone("gorget3", "chest")
    box(m, "gorget3", -3.3, 3.3, -8.6, -6.9, -2.9, 2.8, "gorget3")
    box(m, "gorget3", -3.45, 3.45, -8.8, -8.45, -3.05, 2.95, "trim")
    for s, sx in (("r", -1), ("l", 1)):                                                        # große Beintaschen
        q = f"tass3_{s}"
        m.bone(q, f"thigh_{s}", pivot=(0.3 * sx, 0.2, 0))
        box(m, q, -2.35, 2.35, -0.6, 1.9, -2.75, 1.2, "tasset3")
        box(m, q, -2.15, 2.15, 1.6, 3.9, -2.6, 0.9, "tasset3")
        box(m, q, -1.5, 1.5, 3.7, 4.8, -2.5, 0.3, "tasset3")

    # ================================================================== der Hermelinkragen mit Kette (Herzöge und Könige)
    b = "mantle"
    m.bone(b, "chest", pivot=(0, -7, 0))
    box(m, b, -5.6, 5.6, -1.7, 0.5, -0.8, 3.7, "ermine")
    box(m, b, -5.0, 5.0, 0.2, 2.4, 2.3, 4.0, "ermine")
    mirror(lambda s, sx: (
        sbox(m, b, sx, 1.7, 5.4, -1.5, 0.9, -3.4, -0.6, "ermine"),
        sbox(m, b, sx, 2.6, 5.2, 0.7, 2.2, -4.0, -2.4, "ermine"),
        sbox(m, b, sx, 2.3, 4.0, 1.5, 3.2, -4.75, -3.6, "trim"),
        sbox(m, b, sx, 2.75, 3.55, 1.95, 2.75, -5.05, -4.6, "gem"),
    ))
    for i in range(5):
        x = -2.0 + i * 1.0
        box(m, b, x - 0.42, x + 0.42, 2.0 + 0.35 * (1 - abs(i - 2) / 2), 2.6 + 0.35 * (1 - abs(i - 2) / 2), -4.75, -4.35, "trim")

    # ================================================================== Gürtel, Schwertscheide, Waffenrock
    box(m, "hips", -4.15, 4.15, -1.4, -0.2, -2.75, 2.75, "belt")
    box(m, "hips", -1.2, 1.2, -1.8, 0.3, -3.35, -2.6, "trim")
    box(m, "hips", -0.55, 0.55, -1.2, -0.3, -3.6, -3.2, "gem")
    m.bone("scabbard", "hips", pivot=(4.6, 0.2, 0.2), rotation=(36, 4, -5))
    box(m, "scabbard", -0.5, 0.5, -0.8, 12.6, -1.15, 1.15, "scabbard")
    box(m, "scabbard", -0.62, 0.62, -1.2, 0.6, -1.3, 1.3, "trim")
    box(m, "scabbard", -0.58, 0.58, 11.6, 13.6, -0.95, 0.95, "trim")
    for part in ("skirt_f", "skirt_b"):
        box(m, part, -3.1, 3.1, 0, 5.4, -0.34, 0.34, "tabard")
        box(m, part + "2", -3.15, 3.15, 0, 4.4, -0.35, 0.35, "tabard_low")
    mirror(lambda s, sx: (
        box(m, f"tasset_{s}", -0.4, 0.4, -0.5, 4.6, -2.7, 2.7, "mail_low"),
        box(m, f"tasset_{s}", -0.5, 0.5, -0.4, 3.4, -2.3, 2.3, "tabard_side"),
    ))

    # ================================================================== Arme
    mirror(lambda s, sx: (
        m.cube(f"arm_{s}", (-2, -1.6, -2), (4, 7, 4), "mail", inflate=-0.12),
        m.cube(f"forearm_{s}", (-2, -0.6, -2), (4, 6, 4), "mail", inflate=-0.28),
        m.cube(f"hand_{s}", (-2, 0, -2), (4, 3, 4), "glove", inflate=-0.30),
        box(m, f"hand_{s}", -1.85, 1.85, 0.1, 1.6, -1.85, 1.85, "gauntlet"),
        box(m, f"hand_{s}", -1.95, 1.95, -0.7, 0.3, -1.95, 1.95, "gauntlet_cuff"),
        # Klasse 1
        m.bone(f"vamb1_{s}", f"forearm_{s}"),
        box(m, f"vamb1_{s}", -1.95, 1.95, 0.8, 4.7, -1.95, 1.95, "bracer"),
        box(m, f"vamb1_{s}", -1.95, 1.95, -1.1, 0.7, -1.9, 2.2, "plain"),
        m.bone(f"spaulder_{s}", f"shoulder_{s}"),
        sbox(m, f"spaulder_{s}", sx, -1.7, 2.3, -2.2, -0.1, -2.4, 2.4, "plain"),
        sbox(m, f"spaulder_{s}", sx, -0.6, 2.5, -0.3, 1.5, -2.2, 2.2, "plain"),
        m.bone(f"cap_{s}", f"shoulder_{s}"),
        sbox(m, f"cap_{s}", sx, 0.0, 2.35, 1.2, 3.0, -2.15, 2.15, "surcoat_cap"),
        # Klasse 2
        m.bone(f"vamb2_{s}", f"forearm_{s}"),
        box(m, f"vamb2_{s}", -2.05, 2.05, 0.9, 4.8, -2.05, 2.05, "vambrace2"),
        box(m, f"vamb2_{s}", -2.15, 2.15, -1.1, 0.9, -2.0, 2.5, "couter2"),
        sbox(m, f"vamb2_{s}", sx, 1.9, 2.55, -1.0, 1.0, -1.0, 1.4, "couter2"),
        m.bone(f"pauld2_{s}", f"shoulder_{s}"),
        sbox(m, f"pauld2_{s}", sx, -2.1, 2.7, -2.7, -0.4, -2.8, 2.8, "pauldron2"),
        sbox(m, f"pauld2_{s}", sx, -1.0, 2.95, -0.6, 1.2, -2.6, 2.6, "pauldron2"),
        sbox(m, f"pauld2_{s}", sx, -0.2, 2.7, 1.0, 2.7, -2.4, 2.4, "pauldron2"),
        # Klasse 3
        m.bone(f"vamb3_{s}", f"forearm_{s}"),
        box(m, f"vamb3_{s}", -2.1, 2.1, 0.9, 4.4, -2.1, 2.1, "vambrace3"),
        box(m, f"vamb3_{s}", -2.35, 2.35, 3.9, 5.1, -2.35, 2.35, "vambrace3"),
        box(m, f"vamb3_{s}", -2.25, 2.25, -1.2, 0.9, -2.1, 2.6, "couter3"),
        sbox(m, f"vamb3_{s}", sx, 2.0, 2.8, -1.5, 1.4, -1.5, 1.9, "couter3"),
        m.bone(f"pauld3_{s}", f"shoulder_{s}"),
        sbox(m, f"pauld3_{s}", sx, -2.4, 3.2, -3.0, -0.6, -3.2, 3.2, "pauldron3"),
        sbox(m, f"pauld3_{s}", sx, -1.2, 3.5, -0.9, 1.0, -3.0, 3.0, "pauldron3"),
        sbox(m, f"pauld3_{s}", sx, -0.4, 3.2, 0.8, 2.6, -2.7, 2.7, "pauldron3"),
        sbox(m, f"pauld3_{s}", sx, -2.55, -1.7, -4.9, -2.6, -2.5, 2.5, "haute3"),
        sbox(m, f"pauld3_{s}", sx, -1.0, 1.3, -2.2, -0.2, -3.75, -3.0, "trim"),
        sbox(m, f"pauld3_{s}", sx, -0.45, 0.75, -1.75, -0.65, -4.05, -3.6, "gem"),
    ))
    m.bone("wrap_arm", "arm_l")
    box(m, "wrap_arm", -2.1, 2.1, 0.8, 3.8, -2.1, 2.1, "bandage")
    m.bone("wrap_chest", "chest")
    box(m, "wrap_chest", -4.1, 4.1, -3.9, -1.7, -2.35, 2.35, "bandage")
    m.bone("strap", "chest", pivot=(0, -3.4, 0), rotation=(0, 0, 36))
    box(m, "strap", -5.0, 5.0, -0.55, 0.55, -2.5, 2.5, "strap")

    # ================================================================== Beine
    mirror(lambda s, sx: (
        m.cube(f"thigh_{s}", (-2, -0.6, -2), (4, 7, 4), "hose", inflate=-0.12),
        m.cube(f"shin_{s}", (-2, -0.6, -2), (4, 6, 4), "boot", inflate=-0.25),
        box(m, f"shin_{s}", -1.95, 1.95, -1.3, 1.1, -2.35, 0.6, "knee"),
        box(m, f"shin_{s}", -1.9, 1.9, 1.2, 5.3, -2.0, 1.95, "greave"),
        box(m, f"foot_{s}", -1.85, 1.85, -0.8, 1.5, -1.95, 2.0, "sabaton"),
        box(m, f"foot_{s}", -1.75, 1.75, 0.0, 1.5, -3.6, -1.8, "sabaton"),
        box(m, f"foot_{s}", -1.3, 1.3, 0.55, 1.48, -4.5, -3.4, "sabaton"),
        box(m, f"foot_{s}", -0.25, 0.25, -0.5, 0.0, 1.9, 3.1, "trim"),
        m.bone(f"leg2_{s}", f"thigh_{s}"),
        box(m, f"leg2_{s}", -2.05, 2.05, 1.4, 5.6, -2.3, 0.9, "cuisse2"),
        m.bone(f"leg3_{s}", f"thigh_{s}"),
        box(m, f"leg3_{s}", -2.1, 2.1, 1.2, 5.6, -2.35, 1.4, "cuisse3"),
        box(m, f"leg3_{s}", -0.35, 0.35, 1.0, 5.4, -2.75, -2.2, "trim"),
    ))

    # ================================================================== Kopf, Haar, Krone, Umhang
    lords.faces(m, FACES)
    for h in HAIR:
        lords.HAIR[h](m)
    for h in BEARD:
        lords.BEARD[h](m)
    lords.crowns(m)
    lords.cape(m, y=-6.0, z=2.9)
    # der Helm: eine offene Beckenhaube mit Helmbrünne, oben ein Kamm mit Federn
    b = "helm"
    m.bone(b, "head")
    box(m, b, -3.82, 3.82, -8.2, -4.7, -3.1, 3.8, "helm")
    box(m, b, -3.0, 3.0, -8.9, -8.1, -2.3, 3.0, "helm")
    box(m, b, -2.0, 2.0, -9.3, -8.8, -1.4, 2.2, "helm")
    mirror(lambda s, sx: (sbox(m, b, sx, 3.0, 3.86, -4.8, 0.3, -2.6, 3.6, "helm"), sbox(m, b, sx, 2.55, 3.4, -4.9, 0.1, -3.75, -2.5, "helm_edge")))
    box(m, b, -3.7, 3.7, -4.8, 0.6, 2.9, 3.9, "helm")
    box(m, b, -3.5, 3.5, -6.0, -5.0, -3.8, -3.0, "helm_edge")
    box(m, b, -0.45, 0.45, -5.2, -3.6, -4.45, -3.5, "helm_edge")                                # Nasenschutz
    box(m, b, -3.95, 3.95, 0.1, 1.6, -3.3, 4.0, "mail")
    m.bone("plume1", b, pivot=(0, -9.1, 1.2), rotation=(-16, 0, 0))
    box(m, "plume1", -0.45, 0.45, -1.9, 0.2, -0.7, 0.7, "trim")
    for i, (r, ln, w) in enumerate(((2, 4.0, 1.4), (24, 5.2, 1.6), (48, 5.8, 1.7), (74, 5.6, 1.6), (100, 4.4, 1.4))):
        q = f"plume2_{i}"
        m.bone(q, "plume1", pivot=((0.12 if i % 2 else -0.12), -1.7 + 0.16 * i, 0.1 + 0.12 * i), rotation=(-r, 0, 0))
        box(m, q, -0.55, 0.55, -ln * 0.75, 0.2, -w * 0.5, w * 0.5, "plume")
        box(m, q, -0.38, 0.38, -ln, -ln * 0.7, -w * 0.34, w * 0.34, "plume")

    longsword(m)
    heater_shield(m)
    return m


# =============================================================================================
# Bemalen
# =============================================================================================

def _flutes(p, c):
    """Rippen: der gotische Harnisch ist fein gefaltet."""
    x, y, z = c.world
    a = x if c.face in ("front", "back") else z
    k = (abs(a) * 0.9 + y * 0.12) % 1.5
    return 0.55 if k < 0.42 else (-0.5 if k < 0.84 else 0.0)


def _gambeson(ctx: Ctx):
    x, y, z = ctx.world
    a = x if ctx.face in ("front", "back") else z
    p = P.Pos(ctx)
    seam = (a % 1.7) < 0.45
    v = 0.52 + P.curve(p, ctx.face, 0.12) - (0.20 if seam else 0.0) + P.grain(ctx, 51) * 0.05
    col = tone(ctx.pal["linen"], v * 0.86)
    if ctx.params.get("broken") and P.n3(ctx, 0.5, 0.5, 0.5, 54) > 0.20:
        col = mix(col, tone(ctx.pal["blood"], 0.45), 0.7)
    return col


def _quartered(ctx: Ctx):
    """Der Waffenrock: links und rechts vertauschte Farben."""
    x, y, z = ctx.world
    return (HALF_A if (x < 0) == (ctx.face != "back") else HALF_B)(ctx)


HEM = (("b", 1.0, "trim", 0.6),)
HALF_A = P.cloth("field", 0.48, 0.13, 2.1, torn=2.4, hem=HEM)
HALF_B = P.cloth("charge", 0.50, 0.13, 2.1, torn=2.4, hem=HEM)
TOP_A, TOP_B = P.cloth("field", 0.50, 0.13, 2.1), P.cloth("charge", 0.52, 0.13, 2.1)


def _quartered_top(ctx: Ctx):
    x, y, z = ctx.world
    return (TOP_A if (x < 0) == (ctx.face != "back") else TOP_B)(ctx)


def materials(broken: bool) -> dict:
    k, q, z = "steel", 2.6, 5.0
    crk = lambda f, a=1.0: P.cracked(f, a, "steel")  # noqa: E731
    plate2 = lambda b=0.5, **kw: crk(P.plate("steel", None, b, rnd=0.2, worn=0.5, **kw))  # noqa: E731
    plate3 = lambda b=0.52, **kw: crk(P.plate("steel", "trim", b, rnd=0.2, **{**dict(rim=0.5, engrave=_flutes), **kw}))  # noqa: E731
    side = lambda x0: crest(-z - x0, z - x0, OUTLINE[0][0], OUTLINE[0][0] + 14.0, 0.14, 0.84, base=0.52, metal=True, local=True, faces=("front",), under=P.wood("wood", 0.42))  # noqa: E731
    return lords.common_materials() | {
        "gambeson": _gambeson, "mail": P.mail("mail"), "mail_low": P.mail("mail", 0.40),
        "surcoat": P.cloth("field", 0.48, 0.12, 2.3), "surcoat_low": P.cloth("field", 0.44, 0.13, 2.3, torn=0.0), "surcoat_cap": P.cloth("charge", 0.5, 0.12, 1.8, hem=(("b", 0.5, "trim", 0.6),)),
        "crest_chest": crest(-3.58, 3.58, -6.88 + 4.6, 0.28 + 4.6, 0.25, 0.75, base=0.52, fold=0.06, faces=("front",), under=P.cloth("field", 0.45)),
        "cuirass2": plate2(0.5), "breast2": plate2(0.56, ridge=True), "lame2": plate2(0.52, trim_sides="b"), "gorget2": P.plate(k, "trim", 0.5, trim_sides="t"),
        "cuirass3": plate3(0.46), "breast3": plate3(0.54, trim_sides=""), "lame3": plate3(0.5, trim_sides="b", engrave=None), "gorget3": plate3(0.5, trim_sides=""), "tasset3": plate3(0.52, rivets=1.8),
        "crest_enamel": crest(-3.38, 3.38, -6.78 + 4.6, -0.02 + 4.6, 0.25, 0.75, base=0.56, metal=True, faces=("front",), under=P.plate(k, None, 0.5)),
        "belt": P.leather("leather", 0.4, stitch="tb", studs=1.6, stud_key="trim"), "scabbard": P.leather("hide", 0.36, stitch="lr"), "strap": P.leather("leather", 0.36, studs=1.5, stud_key="steel"),
        "tabard": _quartered_top, "tabard_low": _quartered, "tabard_side": P.cloth("field", 0.4, 0.12, 2.0, hem=(("b", 0.5, "trim", 0.55),)),
        "glove": P.leather("hide", 0.36), "gauntlet": P.plate(k, None, 0.5, engrave=lambda p, c: 1.0 if c.t % 2 == 0 else 0.0), "gauntlet_cuff": P.plate(k, "trim", 0.52, trim_sides="t"),
        "bracer": P.leather("hide", 0.44, stitch="tb"), "plain": P.plate(k, None, 0.46, rnd=0.2, worn=0.6, scratch=0.03),
        "vambrace2": plate2(0.54, ridge=True), "couter2": plate2(0.58), "pauldron2": plate2(0.55), "cuisse2": plate2(0.5, ridge=True),
        "vambrace3": plate3(0.52, trim_sides="tb"), "couter3": plate3(0.56), "pauldron3": plate3(0.55, rivets=2.0, engrave=None), "haute3": plate3(0.56), "cuisse3": plate3(0.5),
        "hose": P.mail("mail", 0.38), "boot": P.leather("hide", 0.34), "knee": P.plate(k, None, 0.55, rnd=0.22), "greave": plate2(0.48, ridge=True),
        "sabaton": P.plate(k, None, 0.46, engrave=lambda p, c: 1.0 if (c.t if c.face != "top" else c.t) % 3 == 0 else 0.0),
        "helm": P.plate(k, None, 0.54, rnd=0.22, worn=0.4), "helm_edge": P.plate(k, "trim", 0.55, trim_sides="b", rivets=0), "iron": P.plate("mail", None, 0.4),
        "plume": _plume, "shield_rim": P.band("trim", 0.60), "crest_c": side(0.0), "crest_r": side(-q), "crest_l": side(q),
        # Schwert
        "grip": P.leather("hide", 0.5), "grip_core": P.leather("hide", 0.22), "guard": P.plate("trim", None, 0.52, rnd=0.16), "pommel": P.plate("trim", None, 0.56, rnd=0.1),
        "blade": waffen.side("blade", 0.58, "x"), "blade_edge": waffen.edge("blade", 0.92), "fuller": P.plate("blade", None, 0.36, worn=0.1, rnd=0.05), "blade_ridge": waffen.side("blade", 0.46, "x"),
    }


def _plume(ctx: Ctx):
    p = P.Pos(ctx)
    d = abs(p.u - 0.5) * p.w
    v = 0.56 + (0.16 if d < p.px * 0.7 else 0.0) - d * 0.2 + (0.10 if (ctx.t + int(d * 2)) % 3 == 0 else 0.0) + (hash01(ctx.u, ctx.v // 2, 5) - 0.5) * 0.1
    return tone(ctx.pal["charge"], v)


__all__ = ["build", "materials", "math"]
