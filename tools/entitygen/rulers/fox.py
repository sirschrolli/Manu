"""
Der Fuchs (seit 2.0): einer der vier Kämpfer unter den kleineren Herrschern. Listig, unter der Kapuze, nie dort, wo man hinschlägt – mit
Falchion und kleiner Armbrust, Rauch und Sand.

Kleidung nach Rang: 1 langer Ledermantel mit Schultergurt voller Fläschchen; 2 dazu eine genietete Brigantine und eine Schulterplatte;
3 ein Mantel aus Brokat, vergoldete Nieten, Pelz bis über die Schultern, bei Herzögen und Königen die Amtskette. Über allem ein Fuchspelz,
dessen Schwanz hinten herabhängt. In der zweiten Phase fallen Kapuze und Armbrust; links blitzt nun ein langes Messer.
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, hash01, mix
from . import lords, waffen
from . import paint as P
from .paint import tone
from .parts import box, mirror, sbox
from .rig import skeleton
from .waffen import octa, wrap

FACES = ("m4", "m7", "m6", "m1", "m3", "f2", "f5", "f3")
HAIR = ("short", "tail", "long", "curls", "bald", "bun")
BEARD = ("goat", "stache", "full")
CLASSES = {
    "coat1": (1, 1), "brig2": (2, 2), "plate2_r": (2, 2), "brig3": (3, 3), "plate3_r": (3, 3), "plate3_l": (3, 3), "bandolier": (1, 2), "sleeve3_r": (3, 3), "sleeve3_l": (3, 3),
}
REGAL = ("office",)
HELM = ("hood",)
WHOLE = ("hood", "crossbow", "coat1", "brig2", "brig3", "plate2_r", "plate3_r", "bandolier", "office")
BROKEN = ("knife", "torn", "wrap_arm")
#: gibt nach, wenn eine Waffe vorbeistreicht
LOOSE = ("hood_tip", "string_r", "string_l", "limb_r1", "limb_l1")


# =============================================================================================
# Falchion, Armbrust, Messer
# =============================================================================================

def falchion(m: Model, w: str = "weapon_r"):
    """Das Falchion: ein breites Hiebmesser, das zur Spitze hin schwerer wird und dann schräg abfällt."""
    b = "falchion"
    m.bone(b, w)
    octa(m, b, -2.5, 2.6, 0.44, "grip_core", False)
    wrap(m, b, -2.2, 2.2, 0.60, "grip", "grip_core", 0.6)
    m.bone("fpommel", b, pivot=(0, 2.7, 0.1), rotation=(-18, 0, 0))                                 # der Knauf als Fuchskopf
    box(m, "fpommel", -0.62, 0.62, -0.2, 1.1, -0.7, 0.6, "trim_plate")
    box(m, "fpommel", -0.32, 0.32, 0.45, 1.0, -1.5, -0.6, "trim_plate")
    mirror(lambda s, sx: sbox(m, "fpommel", sx, 0.22, 0.62, 0.9, 1.6, 0.0, 0.5, "trim"))
    box(m, b, -0.42, 0.42, -3.1, -2.4, -1.0, 0.9, "guard")
    for d, s, a in ((-1, "a", 24), (1, "b", 24)):                                                 # vorn schützt sie die Finger, hinten biegt sie sich zur Klinge
        m.bone(f"fquill_{s}", b, pivot=(0, -2.75, 0.8 * d), rotation=(a, 0, 0))
        box(m, f"fquill_{s}", -0.30, 0.30, -0.28, 0.28, *sorted((0, 1.6 * d)), "guard")
        m.bone(f"fquill2_{s}", f"fquill_{s}", pivot=(0, 0, 1.5 * d), rotation=(30, 0, 0))
        box(m, f"fquill2_{s}", -0.24, 0.24, -0.24, 0.24, *sorted((0, 1.3 * d)), "guard")
        box(m, f"fquill2_{s}", -0.36, 0.36, -0.36, 0.36, *sorted((1.1 * d, 1.75 * d)), "trim_plate")
    n = 11
    ln = 19.0
    prev = b
    for i in range(n):
        t = i / (n - 1)
        q = f"fblade{i}"
        m.bone(q, prev, pivot=(0, -3.0 if i == 0 else -ln / n + 0.03, 0), rotation=(-0.8 if i else 1.0, 0, 0))
        wide = 0.95 + 1.15 * max(0.0, min(1.0, (t - 0.2) / 0.55)) ** 1.3                           # wie weit die Schneide vorsteht
        spine = 0.62 if t < 0.74 else 0.62 - 2.05 * (t - 0.74) / 0.26                             # der Rücken fällt zur Spitze ab
        if t > 0.93:
            wide -= 0.35
        h = ln / n
        k = 0.004 * (i % 2)
        box(m, q, -0.20 + 0.05 * t - k, 0.20 - 0.05 * t + k, -h, 0.02, spine - 0.36, spine, "blade_back")
        if spine - 0.3 > -wide * 0.62:
            box(m, q, -0.13 - k, 0.13 + k, -h, 0.02, -wide * 0.62, spine - 0.30, "blade")
        box(m, q, -0.055 - k, 0.055 + k, -h, 0.02, -wide, -wide * 0.58, "blade_edge")
        if 1 <= i <= 6:
            box(m, q, -0.16 - k, 0.16 + k, -h, 0.02, 0.0, 0.22, "fuller")
        prev = q


def hand_crossbow(m: Model, w: str = "weapon_l"):
    """Die kleine Armbrust, gehalten wie eine Pistole: Der Griff steht senkrecht in der Faust, geschossen wird nach −z der Waffe.
    Im Knochen selbst ist sie liegend gebaut: −y zeigt zum Ziel, +z ist oben (dort liegt der Bolzen)."""
    m.bone("crossbow", w, rotation=(90, 0, 0))
    box(m, "crossbow", -0.52, 0.52, -0.85, 0.75, -1.9, 1.8, "grip")
    b = "crossbow_top"
    m.bone(b, "crossbow", pivot=(0, 0, 1.15))
    box(m, b, -0.55, 0.55, -7.2, 3.0, 0.5, 1.5, "stock")
    box(m, b, -0.42, 0.42, -7.6, 1.0, 1.4, 1.75, "stock_top")
    box(m, b, -0.62, 0.62, 2.4, 3.6, 0.2, 1.7, "trim_plate")
    box(m, b, -0.70, 0.70, -7.7, -6.6, 0.3, 1.9, "trim_plate")
    box(m, b, -0.16, 0.16, -1.9, -1.4, -0.7, 0.5, "trim")                                           # Abzug
    box(m, b, -0.32, 0.32, -0.9, -0.2, 1.5, 2.15, "steel_part")                                     # Nuss
    for s, sx in (("r", -1), ("l", 1)):                                                             # der Bogen aus Stahl, die Sehne
        prev = b
        for i, (ln, turn) in enumerate(((2.0, 6), (1.9, 16), (1.6, 18))):
            q = f"limb_{s}{i}"
            m.bone(q, prev, pivot=(0.5 * sx, -7.1, 1.2) if i == 0 else ((ln + 0.05) * sx, 0, 0), rotation=(0, 0, turn * sx))
            sbox(m, q, sx, -0.1, ln + 0.12, -0.30 + 0.05 * i, 0.30 - 0.05 * i, -0.34 + 0.05 * i, 0.34 - 0.05 * i, "steel_part")
            prev = q
        m.bone(f"string_{s}", b, pivot=(0, -0.6, 1.85), rotation=(0, 0, -44 * sx))
        sbox(m, f"string_{s}", sx, 0.1, 6.3, -0.07, 0.07, -0.07, 0.07, "string")
    m.bone("bolt", b)
    box(m, "bolt", -0.17, 0.17, -8.4, -0.8, 1.78, 2.12, "bolt")
    box(m, "bolt", -0.30, 0.30, -9.0, -8.3, 1.70, 2.20, "steel_part")
    box(m, "bolt", -0.14, 0.14, -9.8, -8.9, 1.81, 2.09, "steel_part")
    box(m, "bolt", -0.42, 0.42, -2.6, -1.2, 1.90, 2.0, "fletch")


def long_knife(m: Model, w: str = "weapon_l"):
    """Das lange Messer der zweiten Phase: schmal, einseitig geschliffen, die Schneide grün benetzt."""
    b = "knife"
    m.bone(b, w)
    octa(m, b, -2.2, 2.3, 0.42, "grip_core", False)
    wrap(m, b, -2.0, 2.0, 0.56, "grip", "grip_core", 0.6)
    octa(m, b, 2.2, 2.9, 0.68, "trim_plate")
    box(m, b, -0.36, 0.36, -2.8, -2.2, -1.1, 1.0, "guard")
    n = 7
    prev = b
    for i in range(n):
        t = i / (n - 1)
        q = f"kblade{i}"
        h = 10.4 / n
        m.bone(q, prev, pivot=(0, -2.7 if i == 0 else -h + 0.03, 0), rotation=(-1.6 if i else 0.5, 0, 0))
        half = 0.86 * (1 - 0.25 * t) if i < n - 1 else 0.4
        back = 0.42 * (1 - 0.3 * t) if i < n - 1 else 0.12
        k = 0.004 * (i % 2)
        box(m, q, -0.15 - k, 0.15 + k, -h, 0.02, back - 0.28, back, "blade_back")
        box(m, q, -0.10 - k, 0.10 + k, -h, 0.02, -half * 0.6, back - 0.22, "blade")
        box(m, q, -0.05 - k, 0.05 + k, -h, 0.02, -half, -half * 0.55, "venom")
        prev = q


# =============================================================================================
# Leib
# =============================================================================================

def build() -> Model:
    m = Model("fox", 512, 256)
    m.tex_res = 2
    skeleton(m)

    # ================================================================== Hemd und Weste (bei allen darunter)
    box(m, "chest", -3.8, 3.8, -7, 0, -2.0, 2.0, "vest", 0.02)
    box(m, "chest", -2.2, 2.2, -7.9, -7, -1.8, 1.8, "vest")
    box(m, "belly", -3.3, 3.3, -4.8, 0.4, -1.9, 1.9, "vest")
    box(m, "hips", -3.7, 3.7, -1.2, 1.8, -2.2, 2.2, "vest", 0.02)
    box(m, "neck", -1.4, 1.4, -1.7, 1.0, -1.4, 1.4, "skin")
    # das Halstuch in den Farben des Hauses
    m.bone("scarf", "chest", pivot=(0, -7.2, -0.2), rotation=(6, 0, 0))
    box(m, "scarf", -2.9, 2.9, -1.4, 0.5, -2.6, 2.5, "scarf")
    box(m, "scarf", -2.4, 2.4, 0.2, 1.7, -2.9, -1.8, "scarf")
    m.bone("scarf_end", "scarf", pivot=(-1.8, 1.0, -2.6), rotation=(-4, 0, 8))
    box(m, "scarf_end", -1.0, 0.9, 0, 4.2, -0.35, 0.25, "scarf_end")

    # ================================================================== Klasse 1: Ledermantel
    b = "coat1"
    m.bone(b, "chest")
    box(m, b, -4.2, 4.2, -7.0, 0.3, -2.4, 2.4, "coat")
    mirror(lambda s, sx: (sbox(m, b, sx, 0.5, 3.7, -6.6, 0.2, -2.9, -2.3, "coat_front"), [sbox(m, b, sx, 0.7, 1.3, y, y + 0.6, -3.15, -2.8, "trim_plate") for y in (-5.6, -3.9, -2.2, -0.7)]))
    # Klasse 2: Brigantine
    b = "brig2"
    m.bone(b, "chest")
    box(m, b, -4.25, 4.25, -7.0, 0.3, -2.5, 2.5, "brigantine")
    box(m, b, -3.5, 3.5, -6.4, -0.2, -3.1, -2.4, "brigantine")
    for y in (-5.8, -4.0, -2.2):
        box(m, b, -4.35, 4.35, y, y + 0.55, -3.25, 2.6, "strap")
        box(m, b, -0.6, 0.6, y - 0.2, y + 0.75, -3.5, -3.1, "trim_plate")
    # Klasse 3: Brokatmantel mit vergoldeten Nieten
    b = "brig3"
    m.bone(b, "chest")
    box(m, b, -4.3, 4.3, -7.0, 0.3, -2.55, 2.55, "brocade")
    box(m, b, -2.4, 2.4, -6.2, -0.2, -3.1, -2.4, "brigantine_gold")
    mirror(lambda s, sx: sbox(m, b, sx, 2.3, 4.0, -6.9, 0.3, -3.3, -2.4, "lapel_fur"))
    # Mantel um Bauch und Schöße
    box(m, "belly", -3.7, 3.7, -4.9, 0.6, -2.25, 2.25, "coat_low")
    for part in ("skirt_f", "skirt_b"):
        for sx in (-1, 1):
            sbox(m, part, sx, 0.35 if part == "skirt_f" else 0.0, 3.5, -0.2, 5.4, -0.34, 0.34, "coat_skirt")
            sbox(m, part + "2", sx, 0.5 if part == "skirt_f" else 0.02, 3.6, 0, 6.2, -0.35, 0.35, "coat_hem")
    mirror(lambda s, sx: (
        box(m, f"tasset_{s}", -0.36, 0.36, -0.4, 6.0, -2.9, 2.9, "coat_skirt"),
        m.bone(f"tasset2_{s}", f"tasset_{s}", pivot=(0, 5.8, 0), rotation=(0, 0, 2 * sx)),
        box(m, f"tasset2_{s}", -0.34, 0.34, 0, 5.2, -3.0, 3.0, "coat_hem"),
    ))
    m.bone("torn", "chest", pivot=(0, -3.4, 0), rotation=(0, 0, 40))
    box(m, "torn", -5.0, 5.0, -0.8, 0.8, -2.3, 2.3, "bandage")

    # ================================================================== Gürtel mit Taschen und Rauchkugeln, Gurt mit Fläschchen
    box(m, "hips", -4.0, 4.0, -1.5, -0.2, -2.7, 2.7, "belt")
    box(m, "hips", -1.0, 1.0, -1.8, 0.1, -3.2, -2.6, "trim_plate")
    box(m, "hips", 1.6, 3.4, -0.6, 1.8, -3.5, -2.5, "pouch")
    box(m, "hips", 1.5, 3.5, -0.8, 0.2, -3.65, -2.5, "pouch_flap")
    for i, (x, z) in enumerate(((-2.0, -3.0), (-3.4, -2.6))):
        m.bone(f"bomb{i}", "hips", pivot=(x, 0.6, z))
        box(m, f"bomb{i}", -0.72, 0.72, -0.5, 0.5, -0.5, 0.5, "bomb")
        box(m, f"bomb{i}", -0.5, 0.5, -0.72, 0.72, -0.5, 0.5, "bomb")
        box(m, f"bomb{i}", -0.5, 0.5, -0.5, 0.5, -0.72, 0.72, "bomb")
        box(m, f"bomb{i}", -0.16, 0.16, -1.2, -0.6, -0.16, 0.16, "string")
    m.bone("scabbard", "hips", pivot=(4.1, 0.2, 0.4), rotation=(34, 4, -5))
    box(m, "scabbard", -0.42, 0.42, -0.6, 10.0, -1.0, 1.0, "scabbard")
    box(m, "scabbard", -0.55, 0.55, -1.0, 0.5, -1.15, 1.15, "trim")
    box(m, "scabbard", -0.5, 0.5, 9.4, 11.0, -1.1, 1.1, "trim")
    b = "bandolier"
    m.bone(b, "chest", pivot=(0, -3.3, 0), rotation=(0, 0, 40))
    box(m, b, -5.2, 5.2, -0.7, 0.7, -3.35, 2.75, "strap")
    for i in range(4):
        x = -2.9 + i * 1.75
        q = f"vial{i}"
        m.bone(q, b, pivot=(x, 0.1, -3.7), rotation=(0, 0, -40))
        if i % 2 == 0:
            box(m, q, -0.45, 0.45, -0.7, 0.9, -0.4, 0.4, "vial")
            box(m, q, -0.26, 0.26, -1.2, -0.65, -0.26, 0.26, "cork")
        else:
            for dx in (-0.35, 0.35):
                box(m, q, dx - 0.15, dx + 0.15, -1.5, 1.0, -0.2, 0.2, "bolt")
                box(m, q, dx - 0.2, dx + 0.2, -2.0, -1.4, -0.22, 0.22, "steel_part")

    # ================================================================== der Fuchspelz: um die Schultern, hinten der Schwanz
    b = "pelt"
    m.bone(b, "chest", pivot=(0, -7, 0))
    box(m, b, -5.2, 5.2, -1.5, 0.6, -1.2, 3.5, "fur")
    box(m, b, -4.4, 4.4, 0.4, 2.2, 2.2, 3.7, "fur")
    mirror(lambda s, sx: (sbox(m, b, sx, 2.0, 5.0, -1.3, 0.9, -3.0, -1.0, "fur"), m.bone(f"shag_{s}", b, pivot=(4.7 * sx, -0.4, 0.8), rotation=(0, 0, -20 * sx)),
                          sbox(m, f"shag_{s}", sx, -0.8, 1.1, -0.7, 1.9, -1.9, 2.3, "fur")))
    m.bone("fox_head", b, pivot=(3.7, 0.0, -2.9), rotation=(38, -10, 10))                            # der Kopf liegt vorn auf der linken Brust
    box(m, "fox_head", -1.5, 1.5, -1.3, 0.8, -1.8, 1.4, "fox_face")
    box(m, "fox_head", -0.7, 0.7, -0.6, 0.6, -3.7, -1.6, "fox_snout")
    box(m, "fox_head", -0.35, 0.35, -0.75, -0.2, -4.0, -3.4, "fox_nose")
    mirror(lambda s, sx: (m.bone(f"fox_ear_{s}", "fox_head", pivot=(1.0 * sx, -1.2, 0.5), rotation=(-14, 0, 16 * sx)), box(m, f"fox_ear_{s}", -0.55, 0.55, -1.0, 0.2, -0.25, 0.25, "fox_ear"),
                          box(m, f"fox_ear_{s}", -0.28, 0.28, -1.7, -0.9, -0.2, 0.2, "fox_tip")))
    m.bone("brush1", b, pivot=(-3.6, 1.2, 3.4), rotation=(12, 0, 8))
    box(m, "brush1", -0.8, 0.8, -0.3, 3.4, -0.7, 0.7, "fur")
    m.bone("brush2", "brush1", pivot=(0, 3.2, 0), rotation=(-3, 0, -2))
    box(m, "brush2", -1.25, 1.25, -0.2, 4.0, -1.1, 1.1, "fur")
    m.bone("brush3", "brush2", pivot=(0, 3.8, 0), rotation=(-3, 0, -2))
    box(m, "brush3", -1.05, 1.05, -0.1, 1.8, -0.9, 0.9, "fur")
    box(m, "brush3", -0.75, 0.75, 1.7, 3.2, -0.6, 0.6, "fox_white")
    box(m, "brush3", -0.35, 0.35, 3.1, 4.2, -0.3, 0.3, "fox_white")
    # die Amtskette (Herzöge und Könige)
    b = "office"
    m.bone(b, "chest")
    for i in range(9):
        a = math.pi * (0.08 + 0.84 * i / 8)
        x, y = -4.0 * math.cos(a), -6.0 + 4.4 * math.sin(a)
        box(m, b, x - 0.46, x + 0.46, y - 0.38, y + 0.38, -3.95, -3.45, "trim_plate" if i % 2 else "trim")
    m.bone("medal", b, pivot=(0, -0.7, -3.75), rotation=(90, 0, 0))
    octa(m, "medal", 0.0, 0.4, 1.1, "trim_plate")
    octa(m, "medal", 0.35, 0.7, 0.55, "gem", False)

    # ================================================================== Arme
    mirror(lambda s, sx: (
        m.cube(f"arm_{s}", (-1.5, -1.5, -1.5), (3, 7, 3), "coat_sleeve", inflate=0.32),
        m.cube(f"forearm_{s}", (-1.5, -0.6, -1.5), (3, 6, 3), "coat_sleeve", inflate=0.22),
        box(m, f"forearm_{s}", -1.95, 1.95, 1.8, 4.9, -1.95, 1.95, "bracer"),
        box(m, f"forearm_{s}", -2.05, 2.05, 2.4, 2.9, -2.05, 2.05, "strap"),
        box(m, f"forearm_{s}", -2.05, 2.05, 3.9, 4.4, -2.05, 2.05, "strap"),
        m.cube(f"hand_{s}", (-1.5, 0, -1.5), (3, 3, 3), "glove", inflate=0.04),
        m.bone(f"sleeve3_{s}", f"arm_{s}"),
        box(m, f"sleeve3_{s}", -2.05, 2.05, -1.6, 4.6, -2.05, 2.05, "brocade"),
        box(m, f"sleeve3_{s}", -2.25, 2.25, 4.0, 5.0, -2.25, 2.25, "lapel_fur"),
        m.bone(f"plate3_{s}", f"shoulder_{s}"),
        sbox(m, f"plate3_{s}", sx, -1.6, 2.7, -2.4, -0.2, -2.6, 2.6, "leaf_plate"),
        sbox(m, f"plate3_{s}", sx, -0.6, 2.9, -0.4, 1.3, -2.4, 2.4, "leaf_plate"),
        sbox(m, f"plate3_{s}", sx, 0.0, 2.7, 1.1, 2.7, -2.1, 2.1, "leaf_plate"),
    ))
    b = "plate2_r"
    m.bone(b, "shoulder_r")
    box(m, b, -2.6, 1.7, -2.4, -0.2, -2.6, 2.6, "leaf_plate")
    box(m, b, -2.8, 0.7, -0.4, 1.3, -2.4, 2.4, "leaf_plate")
    box(m, b, -2.6, 0.0, 1.1, 2.7, -2.1, 2.1, "leaf_plate")
    m.bone("wrap_arm", "arm_r")
    box(m, "wrap_arm", -2.0, 2.0, 0.8, 3.6, -2.0, 2.0, "bandage")

    # ================================================================== Beine: enge Hose, weiche Stiefel mit Riemen, ein Messer am Schenkel
    mirror(lambda s, sx: (
        m.cube(f"thigh_{s}", (-1.5, -0.6, -1.5), (3, 7, 3), "hose", inflate=0.4),
        m.cube(f"shin_{s}", (-1.5, -0.6, -1.5), (3, 6, 3), "boot", inflate=0.26),
        box(m, f"shin_{s}", -2.0, 2.0, -1.4, 0.4, -2.0, 2.0, "boot_cuff"),
        box(m, f"shin_{s}", -1.95, 1.95, 1.6, 2.1, -1.95, 1.95, "strap"),
        box(m, f"shin_{s}", -1.95, 1.95, 3.2, 3.7, -1.95, 1.95, "strap"),
        box(m, f"foot_{s}", -1.65, 1.65, -0.7, 1.5, -1.8, 1.8, "boot"),
        box(m, f"foot_{s}", -1.5, 1.5, 0.3, 1.5, -3.7, -1.6, "boot"),
    ))
    box(m, "thigh_r", -2.5, -1.8, 1.4, 5.0, -0.9, 0.9, "scabbard")
    box(m, "thigh_r", -2.45, -1.9, -0.4, 1.5, -0.4, 0.4, "grip")
    box(m, "thigh_r", -2.0, 2.0, 1.8, 2.3, -2.0, 2.0, "strap")

    # ================================================================== Kopf, Haar, Krone, Umhang
    lords.faces(m, FACES)
    for h in HAIR:
        lords.HAIR[h](m)
    for h in BEARD:
        lords.BEARD[h](m)
    lords.crowns(m)
    lords.cape(m, y=-5.2, z=3.1)
    b = "hood"
    m.bone(b, "head")
    box(m, b, -3.85, 3.85, -8.4, -6.9, -3.6, 4.0, "hood")
    box(m, b, -3.0, 3.0, -9.0, -8.2, -2.4, 3.6, "hood")
    mirror(lambda s, sx: (sbox(m, b, sx, 3.15, 4.05, -7.6, 0.7, -3.4, 4.0, "hood"), sbox(m, b, sx, 2.7, 3.9, -7.4, -5.4, -4.3, -3.2, "hood_edge"),
                          sbox(m, b, sx, 3.0, 4.1, -5.6, 0.4, -4.1, -3.1, "hood_edge")))
    box(m, b, -3.9, 3.9, -7.6, 0.8, 3.1, 4.3, "hood")
    box(m, b, -3.4, 3.4, -8.1, -6.9, -4.5, -3.3, "hood_edge")
    m.bone("hood_tip", b, pivot=(0, -7.6, 3.8), rotation=(-28, 0, 0))
    box(m, "hood_tip", -2.2, 2.2, -1.0, 2.6, -0.6, 1.4, "hood")
    box(m, "hood_tip", -1.2, 1.2, 0.4, 3.6, 0.8, 2.2, "hood")

    falchion(m)
    hand_crossbow(m)
    long_knife(m)
    return m


# =============================================================================================
# Bemalen
# =============================================================================================

def _brigantine(gold: bool):
    """Kleine Platten unter Stoff, außen Reihen von Nieten zu dritt."""
    def paint(ctx: Ctx):
        x, y, z = ctx.world
        a = x if ctx.face in ("front", "back") else z
        p = P.Pos(ctx)
        k, q = (a + 50) % 2.0, (y + 50) % 1.5
        v = 0.42 + P.curve(p, ctx.face, 0.12) + P.grain(ctx, 41) * 0.05 + (0.06 if q < 0.5 else -0.05 if q > 1.0 else 0.0)
        if ctx.face in P.SIDES and k < 0.99 and 0.5 <= q < 1.0:
            return tone(ctx.pal["trim"], 0.78 if k < 0.5 else 0.56)
        if gold and q >= 1.0:
            v -= 0.08
        return tone(ctx.pal["field"], v)
    return paint


def _brocade(ctx: Ctx):
    x, y, z = ctx.world
    a = x if ctx.face in ("front", "back") else z
    p = P.Pos(ctx)
    base = P.cloth("field", 0.44, 0.10, 2.0)(ctx)
    r = math.floor(y / 2.6)
    u, v = ((a / 2.4 + (r % 2) * 0.5) % 1.0 - 0.5) * 2.4, (y / 2.6 % 1.0 - 0.5) * 2.6
    if ctx.face in P.SIDES and abs(abs(u) * 1.1 + abs(v) - 0.95) < 0.26:
        return mix(base, tone(ctx.pal["trim"], 0.62 + P.curve(p, ctx.face, 0.1)), 0.85)
    if ctx.face in P.SIDES and abs(u) + abs(v) < 0.34:
        return tone(ctx.pal["charge"], 0.62)
    return base


def _coat(base: float, hem=None, torn: float = 0.0):
    lea = P.leather("leather", base)

    def paint(ctx: Ctx):
        p = P.Pos(ctx)
        x, y, z = ctx.world
        if torn and ctx.params.get("broken") and ctx.face in P.SIDES:
            a = x if ctx.face in ("front", "back") else z
            if p.b < torn * (0.2 + 0.9 * abs(P.noise3(a * 0.55, 1.7, 2.2, 91) - 0.2) + 0.5 * hash01(int(math.floor(a)), 92)):
                return None
        col = lea(ctx)
        fo = P.folds(ctx, 2.2, 43) * 0.10
        if ctx.face in P.SIDES:
            col = col.lit(1.0 + fo) if hasattr(col, "lit") else col
        if hem:
            d = min([e for s, e in (("l", p.l), ("r", p.r), ("t", p.t), ("b", p.b)) if s in hem] or [99.0])
            if d < 0.5 - 1e-6 and ctx.face in P.SIDES:
                return tone(ctx.pal["field"], 0.52 + P.grain(ctx, 44) * 0.06)
        return col
    return paint


def _vial(ctx: Ctx):
    p = P.Pos(ctx)
    full = p.v > 0.35
    v = 0.62 - abs(p.u - 0.3) * 0.5 + (0.2 if ctx.s == 0 else 0.0)
    return tone(ctx.pal["glass"], v if full else 0.86)


def _venom(ctx: Ctx):
    v = 0.74 + P.grain(ctx, 45) * 0.12
    return tone(ctx.pal["glass"], v) if hash01(ctx.u // 2, ctx.v // 2, 46) > 0.35 else tone(ctx.pal["blade"], 0.92)


def _fox_face(ctx: Ctx):
    p = P.Pos(ctx)
    if ctx.face == "front" and 0.3 < p.v < 0.62:
        for a in (0.2, 0.8):
            if abs(p.u - a) < 0.11:
                return tone(ctx.pal["tail"], 0.12)
    if ctx.face in ("bottom",) or ctx.face == "front" and p.v > 0.75:
        return tone(ctx.pal["linen"], 0.8)
    return P.fur("fur", None, 0.56, length=1.2, seed=79)(ctx)


def materials(broken: bool) -> dict:
    return lords.common_materials() | {
        "cape": lords.cape_paint(-5.2, torn=0.0), "cape_low": lords.cape_paint(-5.2, torn=3.6),
        "vest": P.cloth("under", 0.50, 0.08, 1.8), "scarf": P.cloth("field", 0.50, 0.18, 1.0), "scarf_end": P.cloth("field", 0.48, 0.14, 1.2, hem=(("b", 1.0, "charge", 0.55),), torn=1.2),
        "coat": _coat(0.44), "coat_front": _coat(0.50, "lr"), "coat_low": _coat(0.42), "coat_skirt": _coat(0.44, "lr"), "coat_hem": _coat(0.42, "lrb", 3.0), "coat_sleeve": _coat(0.46),
        "brigantine": _brigantine(False), "brigantine_gold": _brigantine(True), "brocade": _brocade, "lapel_fur": P.fur("fur", None, 0.50, length=1.5, seed=80),
        "strap": P.leather("hide", 0.40, studs=1.6, stud_key="trim"), "belt": P.leather("hide", 0.40, stitch="tb"), "pouch": P.leather("hide", 0.48, stitch="lrb"), "pouch_flap": P.leather("hide", 0.58, stitch="b"),
        "bomb": P.leather("under", 0.36), "string": P.cloth("linen", 0.66, 0.02), "vial": _vial, "cork": P.wood("wood", 0.72), "bolt": P.wood("wood", 0.58), "fletch": P.feathers("charge", None, 0.6, row=0.8, width=0.5),
        "steel_part": P.plate("steel", None, 0.52, rnd=0.18, worn=0.6), "trim_plate": P.plate("trim", None, 0.58, rnd=0.2, worn=0.4), "scabbard": P.leather("hide", 0.34, stitch="lr"),
        "fur": P.fur("fur", None, 0.48, length=2.0), "fox_face": _fox_face, "fox_snout": P.fur("fur", None, 0.64, length=1.0, seed=81), "fox_nose": P.leather("tail", 0.5), "fox_ear": P.fur("fur", None, 0.42, length=1.0, seed=82),
        "fox_tip": P.leather("tail", 0.3), "fox_white": P.fur("linen", None, 0.74, length=1.4, seed=83), "leaf_plate": P.plate("steel", "trim", 0.50, rnd=0.2, trim_sides="b", worn=0.5),
        "bracer": P.leather("hide", 0.46, stitch="tb"), "glove": P.leather("hide", 0.38), "hose": P.cloth("under", 0.44, 0.08, 1.4), "boot": P.leather("hide", 0.42), "boot_cuff": P.leather("hide", 0.56, stitch="b"),
        "hood": P.cloth("field", 0.42, 0.13, 2.4), "hood_edge": P.cloth("field", 0.36, 0.08, 2.0, hem=(("lr", 0.5, "trim", 0.55),)),
        "stock": P.wood("wood", 0.42), "stock_top": P.wood("wood", 0.54),
        "grip": P.leather("leather", 0.5), "grip_core": P.leather("leather", 0.22), "guard": P.plate("trim", None, 0.52, rnd=0.16), "blade": waffen.side("blade", 0.54, "x"), "blade_edge": waffen.edge("blade", 0.92),
        "blade_back": waffen.side("blade", 0.38, "x"), "fuller": P.plate("blade", None, 0.34, worn=0.1, rnd=0.04), "venom": _venom,
    }


__all__ = ["build", "materials"]
