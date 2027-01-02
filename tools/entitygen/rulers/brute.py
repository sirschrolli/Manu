"""
Der Haudegen (seit 2.0): einer der vier Kämpfer unter den kleineren Herrschern. Breit, laut, im Pelz, mit einer Streitaxt für beide Hände.

Rüstung nach Rang: 1 Tunika, gekreuzte Riemen, bloße Arme mit Armreifen; 2 Kettenhemd, eine schwere Schulterplatte links; 3 geschuppter
Panzer, beide Schultern gepanzert und mit Hauern besetzt, dazu bei Herzögen und Königen der Kopf des Tiers auf dem Pelz. In der zweiten
Phase reißt er sich Pelz und Panzer vom Leib und kämpft mit bloßer Brust weiter.
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, hash01, mix, shade
from . import lords, waffen
from . import paint as P
from .paint import tone
from .parts import box, mirror, sbox
from .rig import skeleton
from .waffen import octa, wrap

FACES = ("m2", "m3", "m5", "m7", "m9", "f2", "f4", "f3")
HAIR = ("wild", "braids", "bald", "long", "tail", "short")
BEARD = ("full", "long", "fork", "stache")
CLASSES = {
    "harness": (1, 1), "ringarm_r": (1, 1), "ringarm_l": (1, 1), "wraps_r": (1, 1), "wraps_l": (1, 1),
    "hauberk": (2, 2), "mailarm_r": (2, 3), "mailarm_l": (2, 3), "pauld2_l": (2, 2), "strap2": (2, 2), "greave2_r": (2, 2), "greave2_l": (2, 2),
    "scales": (3, 3), "pauld3_r": (3, 3), "pauld3_l": (3, 3), "greave3_r": (3, 3), "greave3_l": (3, 3), "fauld3": (3, 3),
    "axe_single": (1, 2), "axe_double": (3, 3),
}
REGAL = ("beast",)
HELM = ("helm",)
WHOLE = ("harness", "hauberk", "scales", "strap2", "pelt", "pauld2_l", "pauld3_r", "helm")
BROKEN = ("bare_chest", "wrap_arm", "torn_belt")
#: gibt nach, wenn eine Waffe vorbeistreicht
LOOSE = ("horn_r0", "horn_l0", "beast")


# =============================================================================================
# Die Streitaxt
# =============================================================================================

def _crescent(m: Model, b: str, name: str, d: int, y: float, r: float, up: float, down: float, n: int = 9, beard: bool = False):
    """Ein Axtblatt: schmale Keile, die wie ein Fächer aus dem Auge wachsen (``d``: −1 nach vorn, +1 nach hinten); Winkel in Grad."""
    root = f"{name}_root"
    m.bone(root, b, pivot=(0, y, 0.4 * d))
    box(m, root, -0.62, 0.62, -1.7, 1.7, *sorted((0.0, 1.5 * d)), "axe_socket")
    box(m, root, -0.42, 0.42, -1.3, 1.3, *sorted((1.3 * d, 2.8 * d)), "axe_body")
    step = (up + down) / n
    for i in range(n):
        a = -down + (i + 0.5) * step                                                           # + = nach oben
        q = f"{name}{i}"
        m.bone(q, root, rotation=(a * -d, 0, 0))
        edge = abs(a - (up - down) / 2) / ((up + down) / 2)
        ln = r * (1.0 + 0.10 * edge)
        w = math.radians(step) * ln * 0.5 + 0.10
        z0, z1, z2, z3 = 1.6 * d, ln * 0.62 * d, (ln - 0.9) * d, ln * d
        box(m, q, -0.30, 0.30, -w * 0.60, w * 0.60, *sorted((z0, z1)), "axe_body")
        box(m, q, -0.19 - 0.004 * (i % 3), 0.19 + 0.004 * (i % 3), -w * 0.92, w * 0.92, *sorted((z1 - 0.1 * d, z2)), "axe_face")
        box(m, q, -0.08 - 0.003 * (i % 3), 0.08 + 0.003 * (i % 3), -w * 1.08, w * 1.08, *sorted((z2 - 0.08 * d, z3)), "axe_edge")
    if beard:                                                                                  # der Bart: das Blatt zieht sich nach unten
        for i, (dy, z, h) in enumerate(((3.2, 4.4, 2.6), (4.9, 5.0, 2.2), (6.2, 5.5, 1.5))):
            q = f"{name}_beard{i}"
            m.bone(q, root, pivot=(0, dy, z * d), rotation=(8 * -d, 0, 0))
            box(m, q, -0.18, 0.18, -1.0, h * 0.6, *sorted((-1.3 * d, 0.7 * d)), "axe_face")
            box(m, q, -0.075, 0.075, -1.2, h * 0.75, *sorted((0.6 * d, 1.35 * d)), "axe_edge")


def great_axe(m: Model, w: str = "weapon_r"):
    """Die Streitaxt: langer Schaft mit Eisenbändern; ein bärtiges Blatt mit Hammerkopf, für hohe Herren zwei Halbmonde."""
    b = "axe"
    m.bone(b, w)
    octa(m, b, -22.0, 7.4, 0.58, "shaft", False)
    wrap(m, b, -3.2, 3.2, 0.80, "grip", "grip_dark")
    wrap(m, b, 4.3, 7.0, 0.76, "grip", "grip_dark")
    for y in (-3.8, 3.5, -9.0, -12.6):
        octa(m, b, y, y + 0.42, 0.98, "axe_ring")
    octa(m, b, 7.2, 7.6, 0.92, "axe_ring")
    octa(m, b, 7.6, 8.5, 1.12, "axe_body")
    box(m, b, -0.3, 0.3, 8.5, 9.4, -0.3, 0.3, "axe_edge")
    for x0, x1, z0, z1 in ((-0.26, 0.26, -0.86, -0.5), (-0.26, 0.26, 0.5, 0.86)):                # Bänder am Schaft
        box(m, b, x0, x1, -17.4, -13.2, z0, z1, "axe_ring")
    octa(m, b, -21.6, -17.6, 1.06, "axe_socket")
    for y in (-21.9, -17.7):
        octa(m, b, y, y + 0.36, 1.26, "axe_ring")
    box(m, b, -0.30, 0.30, -23.6, -21.9, -0.30, 0.30, "axe_body")                                # die Spitze
    box(m, b, -0.19, 0.19, -24.9, -23.5, -0.19, 0.19, "axe_edge")
    box(m, b, -0.09, 0.09, -25.9, -24.8, -0.09, 0.09, "axe_edge")
    m.bone("axe_single", b)
    _crescent(m, "axe_single", "blade_s", -1, -19.6, 7.0, 40, 26, 8, True)
    m.bone("axe_poll", "axe_single", pivot=(0, -19.6, 0.8), rotation=(90, 0, 0))                  # hinten ein Hammerkopf
    octa(m, "axe_poll", 0.0, 2.2, 0.92, "axe_body")
    octa(m, "axe_poll", 2.0, 3.3, 1.22, "axe_socket")
    octa(m, "axe_poll", 3.2, 3.6, 1.02, "axe_ring")
    m.bone("axe_double", b)
    _crescent(m, "axe_double", "blade_f", -1, -19.6, 6.8, 44, 44, 9)
    _crescent(m, "axe_double", "blade_b", 1, -19.6, 6.0, 38, 38, 8)
    mirror(lambda s, sx: sbox(m, "axe_double", sx, 0.95, 1.35, -20.3, -18.9, -0.7, 0.7, "gem"))


# =============================================================================================
# Leib
# =============================================================================================

def build() -> Model:
    m = Model("brute", 512, 256)
    m.tex_res = 2
    skeleton(m)

    # ================================================================== Tunika (bei allen darunter)
    box(m, "chest", -4.5, 4.5, -7, 0, -2.6, 2.6, "tunic", 0.02)
    box(m, "chest", -2.6, 2.6, -7.8, -7, -2.0, 2.0, "tunic_collar")
    box(m, "belly", -4.1, 4.1, -4.8, 0.4, -2.4, 2.4, "tunic")
    box(m, "hips", -4.2, 4.2, -1.2, 1.8, -2.6, 2.6, "tunic", 0.02)
    box(m, "neck", -1.7, 1.7, -1.8, 1.0, -1.6, 1.6, "skin")
    # die bloße Brust der zweiten Phase: die Tunika hängt in Fetzen über der linken Schulter
    b = "bare_chest"
    m.bone(b, "chest")
    box(m, b, -4.62, 4.62, -7.1, 0.1, -2.75, 2.75, "bare")
    mirror(lambda s, sx: sbox(m, b, sx, 0.25, 3.9, -6.2, -2.7, -3.25, -2.6, "bare_pec"))
    box(m, "belly", -4.2, 4.2, -4.9, 0.2, -2.52, 2.52, "bare_belly")
    m.bone("torn_belt", "hips")
    box(m, "torn_belt", -4.5, 4.5, -2.6, -1.2, -2.9, 2.9, "tunic_rag")

    # ================================================================== Klasse 1: gekreuzte Riemen mit Scheibe
    b = "harness"
    m.bone(b, "chest")
    for sx in (-1, 1):
        q = f"harness_{'r' if sx < 0 else 'l'}"
        m.bone(q, b, pivot=(0, -3.4, 0), rotation=(0, 0, 38 * sx))
        box(m, q, -5.2, 5.2, -0.62, 0.62, -2.86 - 0.06 * (sx > 0), 2.86 + 0.06 * (sx > 0), "strap")
    m.bone("disc", b, pivot=(0, -3.4, -2.9), rotation=(90, 0, 0))
    octa(m, "disc", 0.0, 0.5, 1.9, "trim")
    octa(m, "disc", 0.4, 0.85, 1.35, "disc")
    octa(m, "disc", 0.8, 1.15, 0.62, "gem", False)

    # ================================================================== Klasse 2: Kettenhemd mit Lederkoller
    b = "hauberk"
    m.bone(b, "chest")
    box(m, b, -4.75, 4.75, -7.1, 0.3, -2.9, 2.9, "mail")
    box(m, b, -4.0, 4.0, -6.2, -1.0, -3.35, -2.7, "koller")
    box(m, b, -4.0, 4.0, -6.2, -1.0, 2.7, 3.3, "koller")
    for y in (-5.4, -3.8, -2.2):
        box(m, b, -0.9, 0.9, y, y + 0.7, -3.65, -3.2, "trim")
    box(m, "belly", -4.3, 4.3, -4.0, 0.7, -2.62, 2.62, "belly_wrap")
    m.bone("strap2", "chest", pivot=(0, -3.6, 0), rotation=(0, 0, 34))
    box(m, "strap2", -5.6, 5.6, -0.75, 0.75, -3.6, 3.5, "strap")
    box(m, "strap2", -0.4, 1.2, -1.0, 1.0, -3.95, -3.4, "trim")

    # ================================================================== Klasse 3: Schuppenpanzer
    b = "scales"
    m.bone(b, "chest")
    box(m, b, -4.9, 4.9, -7.1, 0.3, -3.05, 3.05, "scales")
    box(m, b, -4.2, 4.2, -6.4, -0.6, -3.7, -2.9, "scales")
    box(m, b, -4.4, 4.4, -7.35, -6.5, -3.4, 3.1, "trim_plate")
    m.bone("boss3", b, pivot=(0, -3.5, -3.6), rotation=(90, 0, 0))
    octa(m, "boss3", 0.0, 0.5, 2.2, "trim_plate")
    octa(m, "boss3", 0.4, 0.95, 1.6, "iron_plate")
    octa(m, "boss3", 0.9, 1.35, 0.75, "gem", False)
    m.bone("fauld3", "belly")
    for i, (w, y) in enumerate(((4.55, -3.9), (4.5, -2.4), (4.65, -0.9))):
        box(m, "fauld3", -w, w, y, y + 1.7, -2.8 - 0.12 * i, 2.8 + 0.12 * i, "scale_lame")

    # ================================================================== der breite Gürtel
    box(m, "hips", -4.55, 4.55, -1.9, 0.5, -3.05, 3.05, "belt")
    m.bone("buckle", "hips", pivot=(0, -0.7, -3.1), rotation=(90, 0, 0))
    octa(m, "buckle", 0.0, 0.45, 1.75, "trim")
    octa(m, "buckle", 0.35, 0.8, 1.15, "iron_plate")
    box(m, "buckle", -0.45, 0.45, 0.7, 1.1, -0.45, 0.45, "gem")
    for x, r in ((-3.4, 6), (3.2, -8)):                                                         # Zähne am Gürtel
        q = f"tooth_{'r' if x < 0 else 'l'}"
        m.bone(q, "hips", pivot=(x, 0.4, -3.1), rotation=(0, 0, r))
        box(m, q, -0.34, 0.34, 0, 1.3, -0.3, 0.3, "tooth")
        box(m, q, -0.2, 0.2, 1.2, 2.2, -0.18, 0.18, "tooth")

    # ================================================================== der Pelz über den Schultern
    b = "pelt"
    m.bone(b, "chest", pivot=(0, -7, 0))
    box(m, b, -6.6, 6.6, -1.9, 0.8, -1.8, 4.3, "fur")
    box(m, b, -5.4, 5.4, -2.7, -1.6, 0.2, 4.1, "fur")
    box(m, b, -5.8, 5.8, 0.6, 3.0, 2.6, 4.6, "fur")
    box(m, b, -4.6, 4.6, 2.8, 4.6, 2.9, 4.5, "fur")
    mirror(lambda s, sx: (
        sbox(m, b, sx, 2.0, 6.4, -1.6, 1.2, -4.0, -1.6, "fur"),
        sbox(m, b, sx, 3.0, 6.0, 1.0, 3.0, -4.3, -2.6, "fur"),
        m.bone(f"tuft_{s}", b, pivot=(6.0 * sx, -0.4, 0.6), rotation=(0, 0, -22 * sx)),
        sbox(m, f"tuft_{s}", sx, -1.0, 1.4, -0.8, 2.2, -2.4, 2.8, "fur"),
        m.bone(f"paw_{s}", b, pivot=(4.1 * sx, 2.6, -3.7), rotation=(-3, 0, 12 * sx)),
        box(m, f"paw_{s}", -1.1, 1.1, 0, 2.8, -0.75, 0.45, "fur"),
        box(m, f"paw_{s}", -1.35, 1.35, 2.3, 3.8, -1.05, 0.5, "fur_dark"),
        box(m, f"paw_{s}", -1.15, 1.15, 3.6, 4.3, -1.2, -0.5, "claws"),
    ))
    box(m, b, -2.8, 2.8, 1.9, 2.5, -4.55, -4.1, "chain")
    mirror(lambda s, sx: (sbox(m, b, sx, 2.4, 4.2, 1.3, 3.1, -4.7, -3.8, "trim_plate"), sbox(m, b, sx, 2.85, 3.75, 1.75, 2.65, -5.0, -4.6, "gem")))
    # der Kopf des Tiers auf der rechten Schulter
    b = "beast"
    m.bone(b, "pelt", pivot=(-5.6, -2.2, -0.4), rotation=(10, 18, -8))
    box(m, b, -2.5, 2.5, -2.6, 1.2, -2.6, 2.6, "beast_head")
    box(m, b, -2.9, 2.9, -1.2, 1.5, -1.4, 2.2, "fur")
    box(m, b, -1.4, 1.4, -1.2, 0.8, -5.0, -2.4, "beast_snout")
    box(m, b, -0.85, 0.85, -1.5, -0.6, -5.4, -4.6, "beast_nose")
    box(m, b, -1.2, 1.2, 0.7, 1.35, -4.8, -2.8, "fangs")
    mirror(lambda s, sx: (m.bone(f"beast_ear_{s}", b, pivot=(1.7 * sx, -2.4, 0.9), rotation=(-10, 0, 16 * sx)), box(m, f"beast_ear_{s}", -0.95, 0.95, -1.5, 0.3, -0.45, 0.45, "beast_ear")))

    # ================================================================== Waffenrock: Lederstreifen, vorn und hinten Stoff in den Farben
    for part in ("skirt_f", "skirt_b"):
        box(m, part, -2.5, 2.5, 0, 5.4, -0.36, 0.36, "tabard")
        box(m, part + "2", -2.55, 2.55, 0, 4.8, -0.37, 0.37, "tabard_low")
        for sx in (-1, 1):
            sbox(m, part, sx, 2.55, 4.0, -0.2, 5.0, -0.3, 0.3, "strip")
    mirror(lambda s, sx: (
        box(m, f"tasset_{s}", -0.5, 0.5, -0.4, 4.4, -2.9, -1.1, "strip"),
        box(m, f"tasset_{s}", -0.46, 0.46, -0.4, 4.8, -0.95, 0.95, "strip"),
        box(m, f"tasset_{s}", -0.5, 0.5, -0.4, 4.4, 1.1, 2.9, "strip"),
    ))

    # ================================================================== Arme: nackt und kräftig
    mirror(lambda s, sx: (
        m.cube(f"arm_{s}", (-2, -1.6, -2), (4, 7, 4), "arm_skin", inflate=0.12),
        box(m, f"arm_{s}", -2.45, 2.45, 0.6, 3.6, -2.4, 2.4, "arm_skin"),
        m.cube(f"forearm_{s}", (-2, -0.6, -2), (4, 6, 4), "arm_skin", inflate=0.0),
        box(m, f"forearm_{s}", -2.2, 2.2, 1.4, 5.0, -2.2, 2.2, "bracer"),
        box(m, f"forearm_{s}", -2.35, 2.35, 1.2, 1.8, -2.35, 2.35, "fur_cuff"),
        box(m, f"forearm_{s}", -2.3, 2.3, 4.6, 5.1, -2.3, 2.3, "trim"),
        m.cube(f"hand_{s}", (-2, 0, -2), (4, 3, 4), "hand", inflate=-0.14),
        m.bone(f"ringarm_{s}", f"arm_{s}"),
        box(m, f"ringarm_{s}", -2.62, 2.62, 1.6, 2.5, -2.58, 2.58, "trim_plate"),
        m.bone(f"mailarm_{s}", f"arm_{s}"),
        box(m, f"mailarm_{s}", -2.6, 2.6, -1.8, 3.8, -2.55, 2.55, "mail"),
        # Klasse 3
        m.bone(f"pauld3_{s}", f"shoulder_{s}"),
        sbox(m, f"pauld3_{s}", sx, -2.4, 3.4, -3.2, -0.5, -3.4, 3.4, "iron_plate"),
        sbox(m, f"pauld3_{s}", sx, -1.0, 3.7, -0.8, 1.4, -3.1, 3.1, "iron_plate"),
        sbox(m, f"pauld3_{s}", sx, -0.2, 3.4, 1.2, 3.2, -2.8, 2.8, "iron_plate"),
    ))
    for s, sx in (("r", -1), ("l", 1)):                                                         # Hauer auf den Schultern
        for i, z in enumerate((-2.1, 0.0, 2.1)):
            q = f"tusk_{s}{i}"
            m.bone(q, f"pauld3_{s}", pivot=(2.2 * sx, -3.0, z), rotation=(0, 0, 34 * sx))
            box(m, q, -0.62, 0.62, -1.5, 0.3, -0.62, 0.62, "tooth")
            m.bone(q + "b", q, pivot=(0, -1.4, 0), rotation=(0, 0, -26 * sx))
            box(m, q + "b", -0.42, 0.42, -1.5, 0.15, -0.42, 0.42, "tooth")
            box(m, q + "b", -0.22, 0.22, -2.4, -1.4, -0.22, 0.22, "tooth")
    b = "pauld2_l"
    m.bone(b, "shoulder_l")
    box(m, b, -2.4, 3.3, -3.1, -0.5, -3.3, 3.3, "iron_plate")
    box(m, b, -1.0, 3.6, -0.8, 1.3, -3.0, 3.0, "iron_plate")
    box(m, b, -0.2, 3.3, 1.1, 3.0, -2.7, 2.7, "iron_plate")
    box(m, b, -2.6, -1.7, -4.9, -2.8, -2.6, 2.6, "iron_plate")
    m.bone("wrap_arm", "arm_l")
    box(m, "wrap_arm", -2.66, 2.66, 0.9, 3.5, -2.62, 2.62, "bandage")

    # ================================================================== Beine
    mirror(lambda s, sx: (
        m.cube(f"thigh_{s}", (-2, -0.6, -2), (4, 7, 4), "trousers", inflate=0.15),
        m.cube(f"shin_{s}", (-2, -0.6, -2), (4, 6, 4), "trousers", inflate=0.0),
        box(m, f"shin_{s}", -2.25, 2.25, 1.6, 5.4, -2.25, 2.25, "fur_boot"),
        box(m, f"foot_{s}", -1.95, 1.95, -0.8, 1.5, -2.1, 2.2, "boot"),
        box(m, f"foot_{s}", -1.85, 1.85, 0.0, 1.5, -3.9, -1.9, "boot"),
        m.bone(f"wraps_{s}", f"shin_{s}"),
        box(m, f"wraps_{s}", -2.35, 2.35, 2.2, 2.8, -2.35, 2.35, "strap"),
        box(m, f"wraps_{s}", -2.35, 2.35, 3.8, 4.4, -2.35, 2.35, "strap"),
        m.bone(f"greave2_{s}", f"shin_{s}"),
        box(m, f"greave2_{s}", -1.9, 1.9, 0.6, 5.0, -2.75, -2.0, "iron_plate"),
        box(m, f"greave2_{s}", -2.2, 2.2, -1.4, 1.0, -2.6, 0.6, "iron_plate"),
        m.bone(f"greave3_{s}", f"shin_{s}"),
        box(m, f"greave3_{s}", -2.45, 2.45, 0.8, 5.0, -2.85, 1.2, "iron_plate"),
        box(m, f"greave3_{s}", -2.35, 2.35, -1.7, 1.1, -2.9, 0.8, "iron_plate"),
        box(m, f"greave3_{s}", -0.45, 0.45, -1.0, 0.2, -4.0, -2.8, "tooth"),
    ))

    # ================================================================== Kopf, Haar, Krone, Umhang
    lords.faces(m, FACES)
    for h in HAIR:
        lords.HAIR[h](m)
    for h in BEARD:
        lords.BEARD[h](m)
    lords.crowns(m)
    lords.cape(m, y=-5.4, z=3.6)
    # der Helm: Eisenkappe mit Nasenschutz und Wangenklappen, an den Schläfen Hörner
    b = "helm"
    m.bone(b, "head")
    box(m, b, -3.9, 3.9, -8.3, -5.0, -3.4, 3.9, "helm")
    box(m, b, -3.0, 3.0, -9.1, -8.2, -2.4, 3.0, "helm")
    box(m, b, -0.5, 0.5, -9.5, -8.0, -3.0, 3.4, "trim")
    box(m, b, -3.95, 3.95, -5.6, -4.9, -3.95, 4.0, "trim_plate")
    box(m, b, -0.55, 0.55, -5.4, -3.2, -4.6, -3.7, "helm")
    mirror(lambda s, sx: (sbox(m, b, sx, 2.7, 3.95, -5.0, -0.8, -3.6, -1.4, "helm"), sbox(m, b, sx, 3.1, 3.95, -5.0, -2.2, -1.5, 3.8, "helm")))
    box(m, b, -3.8, 3.8, -5.0, -1.8, 3.0, 4.0, "helm")
    for s, sx in (("r", -1), ("l", 1)):
        prev, ln = b, 1.9
        for i, (tilt, r) in enumerate(((66, 1.05), (-20, 0.92), (-24, 0.76), (-24, 0.56), (-20, 0.34))):
            q = f"horn_{s}{i}"
            m.bone(q, prev, pivot=(3.9 * sx, -7.2, -0.2) if i == 0 else (0, -ln + 0.15, 0), rotation=(0 if i else 6, 0, tilt * sx))
            octa(m, q, -ln, 0.1, r, "horn", False)
            if i == 0:
                octa(m, q, -0.9, -0.3, 1.32, "trim")
            prev = q

    great_axe(m)
    return m


# =============================================================================================
# Bemalen
# =============================================================================================

def _muscle(ctx: Ctx):
    """Nackte Haut mit Muskeln: Licht auf den Wölbungen, Schatten in den Rinnen, in der zweiten Phase Schrammen und Kriegsbemalung."""
    p = P.Pos(ctx)
    x, y, z = ctx.local
    v = 0.60 + P.curve(p, ctx.face, 0.16) + (0.5 - p.v) * 0.12 + P.n3(ctx, 0.7, 0.7, 0.7, 101) * 0.08 + P.grain(ctx, 102) * 0.03
    if ctx.face in P.SIDES and abs(p.u - 0.62) < 0.06 and 0.2 < p.v < 0.8:
        v -= 0.10
    col = tone(ctx.pal["skin"], v)
    if ctx.params.get("broken") and P.n3(ctx, 0.9, 0.35, 0.9, 103) > 0.30:
        col = mix(col, tone(ctx.pal["blood"], 0.5), 0.6)
    return col


def _bare(ctx: Ctx):
    x, y, z = ctx.world
    p = P.Pos(ctx)
    v = 0.60 + P.curve(p, ctx.face, 0.12) + P.n3(ctx, 0.6, 0.6, 0.6, 104) * 0.08 + P.grain(ctx, 105) * 0.03
    if ctx.face == "front":
        if abs(x) < 0.3:
            v -= 0.12
        if 0.0 < y < 1.0 and abs(x) < 3.6:
            v -= 0.10
    if ctx.face == "back":
        if abs(x) < 0.3:
            v -= 0.14
        if abs(abs(x) - 2.4) < 0.4 and y < 2.4:
            v -= 0.08
    col = tone(ctx.pal["skin"], v)
    # drei Streifen Kriegsbemalung in der Farbe des Wappens, quer über die Brust
    if ctx.face in P.SIDES:
        k = (y + x * 0.55) % 9.0
        if k < 0.9 or 1.7 < k < 2.6 or 3.4 < k < 4.3:
            if hash01(ctx.u, ctx.v // 2, 9) > 0.18:
                col = mix(col, tone(ctx.pal["field"], 0.56 + P.grain(ctx, 106) * 0.1), 0.85)
    for x0, y0, ln, sl in ((-2.6, -1.4, 3.6, 0.5), (1.4, 1.2, 2.8, -0.4), (2.6, -2.0, 2.2, 0.9)):   # Schrammen
        t = x - x0
        if 0 <= t < ln and abs(y - (y0 + t * sl)) < 0.32 and ctx.face == "front":
            col = tone(ctx.pal["blood"], 0.55)
    return col


def _tunic_skin(ctx: Ctx):
    """In der zweiten Phase ist die Tunika fort."""
    return None if ctx.params.get("broken") else TUNIC(ctx)


TUNIC = P.cloth("field", 0.44, 0.13, 2.2)


def _scales(ctx: Ctx):
    x, y, z = ctx.world
    a = x if ctx.face in ("front", "back", "top", "bottom") else z
    b = z if ctx.face in ("top", "bottom") else y
    r = math.floor(b / 1.5)
    a2 = a / 1.5 + (r % 2) * 0.5
    c = math.floor(a2)
    fu, fv = a2 - c - 0.5, (b / 1.5) % 1.0
    p = P.Pos(ctx)
    v = 0.46 + (hash01(c, r, 7) - 0.5) * 0.16 + fv * 0.10 + P.curve(p, ctx.face, 0.12) + P.grain(ctx, 8) * 0.04
    rim = fv + fu * fu * 1.6
    if rim > 1.0:
        v -= 0.26
    elif rim > 0.72:
        v += 0.16
    return tone(ctx.pal["steel"], v)


def _strip(ctx: Ctx):
    p = P.Pos(ctx)
    v = 0.42 + P.curve(p, ctx.face, 0.12) + (0.5 - p.v) * 0.12 + P.n3(ctx, 0.9, 0.9, 0.9, 61) * 0.18 + P.grain(ctx, 62) * 0.07
    if p.l < p.px or p.r < p.px:
        v -= 0.14
    if ctx.face in P.SIDES and abs(p.u - 0.5) * p.w < 0.5 and 0.5 < p.b < 1.5:
        return tone(ctx.pal["trim"], 0.7 if p.b > 1.0 else 0.5)
    return tone(ctx.pal["leather"], v)


def _claws(ctx: Ctx):
    return tone(ctx.pal["bone"], 0.62 - P.Pos(ctx).v * 0.5) if ctx.s % 3 != 2 or ctx.face not in ("front", "back") else None


def _fangs(ctx: Ctx):
    p = P.Pos(ctx)
    if ctx.face in ("bottom", "top"):
        return tone(ctx.pal["blood"], 0.12)
    big = ctx.face == "front" and (ctx.s <= 1 or ctx.s >= ctx.w - 2)
    return None if ctx.s % 3 == 2 and not big else tone(ctx.pal["bone"], 0.85 - p.v * 0.4)


def _beast_head(ctx: Ctx):
    col = FUR(ctx)
    p = P.Pos(ctx)
    if ctx.face == "front" and 0.30 < p.v < 0.52:
        for a in (0.2, 0.8):
            if abs(p.u - a) < 0.13:
                return tone(ctx.pal["tail"], 0.15) if abs(p.u - a) > 0.05 else tone(ctx.pal["eye"], 0.62)
    if ctx.face == "top" and abs(p.u - 0.5) < 0.12:
        col = shade(col, 0.74)
    return col


def _tooth(ctx: Ctx):
    p = P.Pos(ctx)
    v = 0.62 + P.curve(p, ctx.face, 0.16) + (0.18 if ctx.t % 3 == 0 else 0.0) * 0.4 - (p.v - 0.5) * 0.2 + P.grain(ctx, 63) * 0.05
    return tone(ctx.pal["bone"], v)


FUR = P.fur("fur", None, 0.46, length=2.4)


def _torn_hem(ctx: Ctx):
    return HEMS(ctx)


HEMS = P.cloth("field", 0.44, 0.13, 2.1, hem=(("b", 1.0, "trim", 0.55), ("lr", 0.5, "charge", 0.5)), torn=2.8)


def materials(broken: bool) -> dict:
    iron = P.cracked(P.plate("steel", "trim", 0.42, rivets=2.0, rnd=0.2, worn=0.6, scratch=0.05), 1.6)
    return lords.common_materials() | {
        "cape": lords.cape_paint(-5.4, torn=0.0), "cape_low": lords.cape_paint(-5.4, torn=3.4),
        "tunic": _tunic_skin if False else TUNIC, "tunic_collar": P.cloth("field", 0.4, 0.08, 2.2, hem=(("t", 0.5, "trim", 0.6),)), "tunic_rag": P.cloth("field", 0.42, 0.15, 1.8, torn=1.2),
        "arm_skin": _muscle, "hand": _muscle, "bare": _bare, "bare_pec": _muscle, "bare_belly": _belly,
        "strap": P.leather("leather", 0.36, stitch="tb", studs=1.7, stud_key="trim"), "disc": P.plate("steel", None, 0.5, rnd=0.1), "trim_plate": P.plate("trim", None, 0.56, rnd=0.2, worn=0.5),
        "mail": P.mail("mail"), "koller": P.leather("leather", 0.42, stitch="lrtb"), "belly_wrap": _belly_wrap, "scales": _scales,
        "scale_lame": P.plate("steel", "trim", 0.46, trim_sides="b", rnd=0.18), "iron_plate": iron, "belt": P.leather("hide", 0.36, stitch="tb"), "tooth": _tooth, "chain": lambda c: tone(c.pal["trim"], 0.72 if c.s % 3 else 0.2),
        "fur": FUR, "fur_dark": P.fur("fur", None, 0.34, length=1.6, seed=74), "fur_cuff": P.fur("fur", None, 0.52, length=1.2, seed=76), "fur_boot": P.fur("fur", None, 0.42, length=2.0, seed=77),
        "claws": _claws, "fangs": _fangs, "beast_head": _beast_head, "beast_snout": P.fur("fur", None, 0.58, length=1.6, seed=73), "beast_nose": P.leather("tail", 0.5), "beast_ear": P.fur("fur", None, 0.40, length=1.2, seed=78),
        "tabard": P.cloth("field", 0.48, 0.13, 2.1, hem=(("lr", 0.5, "charge", 0.52),)), "tabard_low": _torn_hem, "strip": _strip,
        "bracer": P.leather("hide", 0.42, stitch="tb", studs=1.5, stud_key="trim"), "trousers": P.cloth("under", 0.52, 0.16, 1.5), "boot": P.leather("hide", 0.34),
        "helm": P.plate("steel", None, 0.44, rnd=0.22, worn=0.6, scratch=0.04), "horn": _horn,
        # die Axt
        "shaft": P.wood("wood", 0.44), "grip": P.leather("leather", 0.48), "grip_dark": P.leather("hide", 0.24), "axe_ring": P.band("trim", 0.58), "axe_socket": P.plate("steel", None, 0.40, rnd=0.16, worn=0.5),
        "axe_body": P.plate("steel", None, 0.46, rnd=0.08, worn=0.3, engrave=_knot, engrave_key="trim"), "axe_face": waffen.side("blade", 0.50, "x"), "axe_edge": waffen.edge("blade", 0.9),
    }


def _belly(ctx: Ctx):
    """Unter der Tunika in der ersten Phase nicht zu sehen (nur gemalt, wo sie fehlt)."""
    if not ctx.params.get("broken"):
        return TUNIC(ctx)
    x, y, z = ctx.world
    p = P.Pos(ctx)
    v = 0.58 + P.curve(p, ctx.face, 0.12) + P.grain(ctx, 107) * 0.03
    if ctx.face == "front":
        if abs(x) < 0.3 or abs(y - 6.2) < 0.3 or abs(y - 7.7) < 0.3:
            v -= 0.11
    return tone(ctx.pal["skin"], v)


def _belly_wrap(ctx: Ctx):
    """Klasse 2: ein breites Tuch um den Bauch – in der zweiten Phase nackte Haut."""
    return _belly(ctx) if ctx.params.get("broken") else P.cloth("charge", 0.48, 0.14, 1.3)(ctx)


def _knot(p, c):
    """Geflochtene Bänder auf dem Axtkopf."""
    x, y, z = c.local
    k = math.sin(z * 2.2) * 0.45
    return 0.85 if abs(y - k) < 0.22 or abs(y + k) < 0.22 else 0.0


def _horn(ctx: Ctx):
    p = P.Pos(ctx)
    x, y, z = ctx.local
    v = 0.50 + P.curve(p, ctx.face, 0.16) + (0.12 if (y * 2.2) % 2.0 < 0.7 else -0.04) + P.grain(ctx, 64) * 0.05
    return tone(ctx.pal["bone"], v)


__all__ = ["build", "materials"]
