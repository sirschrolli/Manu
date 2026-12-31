#!/usr/bin/env python3
"""
Die neuen Waffen der Version 2.0 (Teil 9, „Der Held kämpft“): Rapier, Kampfstab, Blasrohr, Donnerbüchse und die Waffen aus Drachenknochen.

Gebaut wie die Waffenkammer (tools/armory_models.py): senkrecht um x = z = 8, der Griff unten, die Spitze (beim Gewehr die Mündung) oben, links (−x) die Schneide
oder beim Gewehr die Unterseite. Hier stehen Gestalt, Bild (Atlas 32×32, zwei Pixel je Einheit, dazu die Leuchtmaske) und das Bild im Inventar (32×32), das aus dem
Modell selbst gezeichnet wird – so sieht die Waffe im Inventar aus wie in der Hand.

    python3 tools/kampf_waffen.py --vorschau AUS.png [NAME,…]     die Modelle von vorn, schräg und von der Seite
    python3 tools/kampf_waffen.py --bilder AUS.png [NAME,…]       die Bilder für das Inventar
    python3 tools/kampf_waffen.py                                 schreibt Texturen und datagen/HeroWeaponShapes.java
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
sys.dont_write_bytecode = True
import armory_textures as at  # noqa: E402
import item_style as st  # noqa: E402
import monster_gear_models as mg  # noqa: E402
from armory_models import plate  # noqa: E402
from armory_textures import _lv, h01, paint  # noqa: E402
from monster_gear_models import Shape  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "src/main/java/io/github/sirschrolli/kingdomsatwar/datagen/HeroWeaponShapes.java"
BILDER = ROOT / "src/main/resources/assets/kingdomsatwar/textures/item"

# =====================================================================================
# Farben
# =====================================================================================

STEEL = at.STEEL
BLUED = st.ramp("#5d6a80", dark=0.14, light=0.92, cool=265, chroma_light=0.5)
GOLD, BRASS, LEATHER, BLACK_LEATHER = at.GOLD, at.BRASS, at.LEATHER, at.BLACK_LEATHER
RED_LEATHER = st.ramp("#8e2f2a", dark=0.12, light=0.78, cool=330)
WALNUT = st.ramp("#6b4426", dark=0.12, light=0.78, cool=20)
ASH = st.ramp("#a97c4a", dark=0.18, light=0.88, cool=20)
BAMBOO = st.ramp("#b3a857", dark=0.24, light=0.93, cool=110, warm=95)
CORD = st.ramp("#c03a2c", dark=0.2, light=0.86, cool=330)
RUBY = st.fixed("#3c0612", "#6c0a20", "#a01434", "#d02a4c", "#f05a74", "#ff9cac", "#ffe0e6")
FEATHER = {"rot": st.ramp("#c23a30", dark=0.2, light=0.88, cool=330), "weiss": st.ramp("#e4e0d6", dark=0.42, light=0.99),
           "tuerkis": st.ramp("#2fa3a0", dark=0.2, light=0.9, cool=230)}
HORN = st.fixed("#17120f", "#2a211c", "#41342b", "#5d4c3d", "#7d6952", "#a08a6c", "#c8b592")

#: je Drachenart: Knochen, Schuppenleder, Horn, Leuchten
ARTEN = {
    "fire": dict(bone=st.fixed("#2e1a14", "#5a3626", "#8d6448", "#bf9a76", "#e2c9a4", "#f3e3c6", "#fff6e2"), leather=st.ramp("#a8321c", dark=0.13, light=0.82, cool=330),
                 horn=st.fixed("#120d0c", "#221816", "#3a2822", "#553a30", "#775246", "#9c7462", "#c8a48c"),
                 glow=st.fixed("#5a1606", "#8a2a08", "#c8400c", "#ff6a14", "#ff9a2e", "#ffc860", "#fff0b8")),
    "ice": dict(bone=st.fixed("#2c4256", "#56748c", "#86a4ba", "#b4ccdc", "#d6e6f0", "#ecf6fb", "#ffffff"), leather=st.ramp("#3f7fb4", dark=0.16, light=0.9, cool=265),
                horn=st.fixed("#14202c", "#223648", "#355068", "#4e7090", "#7296b4", "#a0c0d6", "#d4e8f4"),
                glow=st.fixed("#0c3a5e", "#14628e", "#2a90c4", "#55c0ee", "#94e0ff", "#ccf2ff", "#ffffff")),
    "lightning": dict(bone=st.fixed("#36301c", "#625634", "#948456", "#c0b080", "#e0d4a8", "#f2eacb", "#fffbe8"), leather=st.ramp("#4d5270", dark=0.13, light=0.84, cool=275),
                      horn=st.fixed("#12131c", "#20222e", "#343848", "#4c5268", "#6c748e", "#98a0b8", "#ccd2e2"),
                      glow=st.fixed("#5a4406", "#8e6c08", "#c89a10", "#f4c81e", "#ffe25a", "#fff2a4", "#fffde8")),
    "nature": dict(bone=st.fixed("#28301a", "#4e5a34", "#7c8858", "#aab484", "#ccd4aa", "#e6ebca", "#f9fbe6"), leather=st.ramp("#4c7a34", dark=0.13, light=0.84, cool=190),
                   horn=st.fixed("#1a1610", "#2e281a", "#463e28", "#62583a", "#847852", "#aca074", "#d6cca2"),
                   glow=st.fixed("#14400a", "#226812", "#3a9a1e", "#5ccc32", "#8cf05a", "#c4ff9c", "#f0ffe0")),
    "earth": dict(bone=st.fixed("#2c2018", "#54402e", "#826a50", "#ae9474", "#ceb898", "#e6d6bc", "#f8eeda"), leather=st.ramp("#8a5a34", dark=0.13, light=0.82, cool=20),
                  horn=st.fixed("#1a1512", "#2e2620", "#483c32", "#665648", "#887664", "#b09c86", "#d8c8b2"),
                  glow=st.fixed("#4e2606", "#7c420c", "#b06618", "#e0902c", "#f8b850", "#ffdc90", "#fff4d8")),
    "water": dict(bone=st.fixed("#16343c", "#38606a", "#68949c", "#98bec2", "#c0dcdc", "#def0ee", "#f8fffd"), leather=st.ramp("#1f7a8a", dark=0.13, light=0.86, cool=230),
                  horn=st.fixed("#0c1c24", "#16303c", "#264a58", "#3c6878", "#5c8c9a", "#8cb4bc", "#c4dee0"),
                  glow=st.fixed("#063a4a", "#0c6478", "#1692a8", "#2cc4d4", "#6ae8ee", "#b4fafa", "#f0ffff")),
}

# =====================================================================================
# Bereiche der Bilder (u0, v0, u1, v1; je Einheit zwei Pixel)
# =====================================================================================

REGIONS: dict[str, dict] = {
    "steel_rapier": {
        "grip": (0, 0, 2, 6), "steel": (2, 0, 4, 2), "steel_top": (2, 2, 4, 4), "gold": (4, 0, 6, 2), "gold_top": (4, 2, 6, 4), "gem": (2, 4, 4, 6),
        "cup": (0, 6, 3, 9), "cup_in": (3, 6, 6, 9), "bow": (6, 0, 7, 8), "bow_edge": (7, 0, 8, 8), "quillon": (8, 0, 9, 8), "quillon_edge": (9, 0, 10, 8),
        "ricasso": (0, 9, 2, 12), "blade": (12, 0, 14, 16), "blade_edge": (14, 0, 15, 16),
    },
    "battle_staff": {
        "shaft": (0, 0, 1, 16), "shaft_side": (1, 0, 2, 16), "wrap": (2, 0, 4, 6), "steel": (4, 0, 6, 3), "steel_top": (4, 3, 6, 5), "gold": (6, 0, 8, 2), "gold_top": (6, 2, 8, 4),
        "stud": (8, 0, 9, 1), "tassel": (8, 2, 10, 8), "tassel_side": (10, 2, 11, 8), "end": (4, 5, 6, 7),
    },
    "blowgun": {
        "tube": (0, 0, 2, 16), "tube_side": (2, 0, 4, 16), "node": (4, 0, 6, 1.5), "node_top": (4, 2, 6, 4), "hole": (4, 4, 6, 6), "bone": (6, 0, 8, 2), "bone_top": (6, 2, 8, 4),
        "wrap": (8, 0, 10, 5), "red": (10, 0, 11, 7), "red_edge": (11, 0, 12, 7), "white": (12, 0, 13, 7), "white_edge": (13, 0, 14, 7), "teal": (14, 0, 15, 7), "teal_edge": (15, 0, 16, 7),
        "cord": (8, 6, 10, 8),
    },
    "blunderbuss": {
        "wood": (0, 0, 3, 10), "wood_side": (3, 0, 5, 10), "wood_top": (0, 10, 3, 12), "brass": (5, 0, 7, 2), "brass_top": (5, 2, 7, 4), "barrel": (7, 0, 9, 12), "barrel_side": (9, 0, 11, 12),
        "horn": (11, 0, 13, 3), "horn_in": (13, 0, 15, 3), "hole": (5, 4, 7, 6), "lock": (11, 3, 14, 7), "cock": (14, 3, 15, 7), "cock_edge": (15, 3, 16, 7), "flint": (11, 7, 12, 8),
        "steel": (5, 6, 7, 8), "steel_top": (5, 8, 7, 10), "rod": (12, 8, 13, 16), "rod_side": (13, 8, 14, 16), "plate": (0, 12, 4, 16),
    },
}
REGIONS |= {
    "blow_dart": {"stick": (0, 0, 1, 12), "stick_side": (1, 0, 2, 12), "band": (2, 0, 4, 2), "tip": (2, 2, 3, 7), "tuft": (4, 0, 8, 4)},
    "powder_charge": {"paper": (0, 0, 5, 9), "paper_top": (5, 0, 9, 4), "string": (5, 4, 9, 5), "wax": (9, 0, 12, 3), "shot": (9, 3, 11, 5)},
}
KNOCHEN = {
    "dragonbone_sword": {
        "grip": (0, 0, 2, 6), "horn": (2, 0, 4, 8), "horn_edge": (4, 0, 5, 8), "horn_top": (2, 8, 4, 10), "bone": (0, 6, 2, 8), "bone_top": (0, 8, 2, 10), "gem": (0, 10, 2, 12),
        "guard": (0, 12, 3, 14), "guard_side": (3, 12, 5, 14), "blade": (6, 0, 9, 16), "blade_edge": (9, 0, 10, 16), "vein": (10, 0, 11, 16), "tooth": (11, 0, 12, 4), "tooth_edge": (12, 0, 13, 4),
    },
    "dragonbone_axe": {
        "shaft": (0, 0, 1, 16), "shaft_side": (1, 0, 2, 16), "grip": (2, 0, 4, 6), "strap": (2, 6, 4, 8), "horn": (4, 0, 6, 8), "horn_edge": (6, 0, 7, 8), "horn_top": (2, 8, 4, 10),
        "bone": (2, 10, 4, 12), "bone_top": (2, 12, 4, 14), "gem": (4, 8, 6, 10), "blade": (7, 0, 13, 8), "blade_side": (13, 0, 14, 8), "vein": (14, 0, 15, 8), "tooth": (7, 8, 8, 12), "tooth_edge": (8, 8, 9, 12),
        "edge": (15, 0, 16, 8),
    },
    "dragonbone_spear": {
        "shaft": (0, 0, 1, 16), "shaft_side": (1, 0, 2, 16), "grip": (2, 0, 4, 6), "strap": (2, 6, 4, 8), "horn": (4, 0, 6, 8), "horn_edge": (6, 0, 7, 8), "horn_top": (2, 8, 4, 10),
        "bone": (2, 10, 4, 12), "bone_top": (2, 12, 4, 14), "gem": (4, 8, 6, 10), "blade": (7, 0, 10, 14), "blade_edge": (10, 0, 11, 14), "vein": (11, 0, 12, 14), "scale": (12, 0, 14, 4), "scale_side": (14, 0, 15, 4),
    },
    "dragon_bone": {
        "bone": (0, 0, 3, 14), "bone_side": (3, 0, 5, 14), "knob": (5, 0, 8, 3), "knob_top": (5, 3, 8, 6), "vein": (9, 0, 10, 8),
    },
    "dragonbone_bow": {
        "grip": (0, 0, 2, 6), "strap": (0, 6, 2, 8), "horn": (2, 0, 4, 8), "horn_edge": (4, 0, 5, 8), "horn_top": (0, 8, 2, 10), "gem": (0, 10, 2, 12), "rib": (5, 0, 8, 16), "rib_edge": (8, 0, 9, 16),
        "vein": (9, 0, 10, 16), "tooth": (10, 0, 11, 4), "tooth_edge": (11, 0, 12, 4), "string": (12, 0, 13, 16), "arrow": (13, 0, 14, 12), "fletch": (14, 0, 16, 2),
    },
}


# =====================================================================================
# Bausteine
# =====================================================================================

def kelch(s: Shape, profil: list[tuple[float, float]], n: int, dick: float, region: str, innen: str | None = None, start: float = 0.0) -> None:
    """Ein runder Mantel um x = z = 8 aus ``n`` Platten je Ring; ``profil``: (Radius, Höhe) der Kanten."""
    for (r0, y0), (r1, y1) in zip(profil, profil[1:]):
        dr, dy = r1 - r0, y1 - y0
        lang = math.hypot(dr, dy)
        theta = math.atan2(dr, dy)
        rm, ym = (r0 + r1) / 2, (y0 + y1) / 2
        b, a = rm * math.sin(theta), rm * math.cos(theta)
        breit = 2 * math.tan(math.pi / n) * max(r0, r1) + dick * 0.3
        for k in range(n):
            s.box(8 - breit / 2, ym + b - lang / 2 - 0.03, 8 + a - dick / 2, 8 + breit / 2, ym + b + lang / 2 + 0.03, 8 + a + dick / 2, region,
                  side=innen or region, rot=(math.degrees(theta), start + 360.0 * k / n, 0.0), pivot=(8, ym, 8))


def weg(x: float, y: float, a0: float, bends: list[float], lengths: list[float], t: float) -> tuple[float, float, float]:
    """Der Punkt nach der Strecke ``t`` auf einem Strang (wie Shape.chain) und die Richtung dort."""
    angle = a0
    for i, length in enumerate(lengths):
        if i:
            angle += bends[i]
        step = min(t, length)
        x -= step * math.sin(math.radians(angle))
        y += step * math.cos(math.radians(angle))
        t -= step
        if t <= 0:
            break
    return x, y, angle


def zahn(s: Shape, x: float, y: float, a: float, bend: float, big: float = 1.0, breit: float = 0.66) -> None:
    """Ein spitzer Zahn aus vier Gliedern."""
    s.chain(x, y, a, bend, [0.75 * big, 0.65 * big, 0.55 * big, 0.45 * big], (-breit * big, -0.09), (breit * big, 0.09), (0.56, 0.16), "tooth", "tooth_edge")


# =====================================================================================
# Die Waffen
# =====================================================================================

def steel_rapier() -> Shape:
    """Rapier: ein Korb aus gebläutem Stahl mit goldenen Ranken, Bügel, lange Parierstange, die schmale Klinge."""
    s = Shape(REGIONS["steel_rapier"])
    s.box(7.05, -4.1, 7.05, 8.95, -2.7, 8.95, "steel", cap="steel_top")
    s.box(7.35, -4.7, 7.35, 8.65, -4.1, 8.65, "gold", cap="gold_top")
    s.box(6.95, -3.75, 7.6, 7.05, -3.05, 8.4, "gem")
    s.box(8.95, -3.75, 7.6, 9.05, -3.05, 8.4, "gem")
    s.box(7.35, -2.7, 7.45, 8.65, 2.3, 8.55, "grip", cap="steel_top")
    for y in (-2.7, -0.3, 2.0):
        s.box(7.25, y, 7.35, 8.75, y + 0.4, 8.65, "gold", cap="gold_top")
    # der Korb: oben klein, zur Hand hin weit
    kelch(s, [(0.85, 3.7), (2.15, 3.05), (2.95, 1.45)], 8, 0.32, "cup", "cup_in")
    kelch(s, [(2.98, 1.5), (3.12, 0.95)], 8, 0.4, "gold", "gold_top")
    for k in range(4):
        # goldene Spangen über den Korb
        s.box(7.72, 2.4, 10.3, 8.28, 3.0, 10.55, "gold", rot=(0, 45 + 90 * k, 0), pivot=(8, 2.7, 8))
    s.box(7.1, 3.5, 7.1, 8.9, 3.95, 8.9, "gold", cap="gold_top")
    # der Bügel vor den Fingern (links) und zwei Spangen
    s.chain(7.2, -3.3, 82, -24, [1.3, 1.2, 1.1, 1.1, 1.0], (-0.22, -0.2), (0.22, 0.2), (0.6, 0.5), "bow", "bow_edge")
    # die Parierstange, S-förmig, mit Kugeln
    for side in (-1, 1):
        x, y, _ = s.chain(8.0 + side * 0.9, 3.3, -side * 88, -side * -7, [1.5, 1.4, 1.3, 1.1], (-0.28, -0.2), (0.28, 0.2), (0.6, 0.42), "quillon", "quillon_edge")
        s.box(x - 0.42, y - 0.42, 7.58, x + 0.42, y + 0.42, 8.42, "gold", cap="gold_top")
    # Fehlschärfe und Klinge
    s.box(7.42, 3.9, 7.62, 8.58, 6.2, 8.38, "ricasso", cap="gold_top")
    s.chain(8.0, 6.2, 0, 0, [3.4, 3.4, 3.4, 3.2, 2.8, 2.0], (-0.5, -0.14), (0.5, 0.14), (0.5, 0.2), "blade", "blade_edge")
    return s


def battle_staff() -> Shape:
    """Kampfstab: gedrechselte Esche, zwei Lederwicklungen, an beiden Enden schwere Stahlkappen mit Nieten."""
    s = Shape(REGIONS["battle_staff"])
    s.box(7.4, -8.0, 7.4, 8.6, 24.0, 8.6, "shaft", side="shaft_side", cap="end")
    for y0, y1 in ((1.4, 6.0), (10.0, 14.6)):
        s.box(7.22, y0, 7.22, 8.78, y1, 8.78, "wrap", cap="gold_top")
        for y in (y0 - 0.45, y1):
            s.box(7.1, y, 7.1, 8.9, y + 0.45, 8.9, "gold", cap="gold_top")
    for unten in (True, False):
        spiegel = (lambda y: 16.0 - y) if unten else (lambda y: y)

        def ring(a: float, b: float, r: float, art: str) -> None:
            lo, hi = sorted((spiegel(a), spiegel(b)))
            s.box(8 - r, lo, 8 - r, 8 + r, hi, 8 + r, art, cap="gold_top" if art == "gold" else "steel_top")
        ring(20.6, 24.2, 0.85, "steel")
        ring(20.1, 20.7, 1.05, "gold")
        ring(22.1, 22.7, 1.02, "steel")
        ring(24.0, 25.0, 1.12, "steel")
        ring(25.0, 25.5, 0.8, "gold")
        for k in range(4):
            y = spiegel(23.35)
            s.box(7.7, y - 0.3, 8.8, 8.3, y + 0.3, 9.05, "stud", rot=(0, 45 + 90 * k, 0), pivot=(8, y, 8))
    # die Quasten am oberen Ring
    s.chain(7.3, 15.0, 166, -6, [1.2, 1.1, 0.9], (-0.4, -0.45), (0.4, 0.45), (0.5, 0.5), "tassel", "tassel_side")
    s.chain(8.7, 15.0, 196, 5, [1.0, 1.0, 0.8], (-0.35, -0.4), (0.35, 0.4), (0.5, 0.5), "tassel", "tassel_side")
    return s


def blowgun() -> Shape:
    """Blasrohr: Bambus mit Knoten, Mundstück aus Bein, rote Wicklung, drei Federn."""
    s = Shape(REGIONS["blowgun"])
    s.box(7.3, -6.0, 7.3, 8.7, 21.0, 8.7, "tube", side="tube_side", cap="hole")
    for y in (0.6, 6.6, 12.6, 18.6):
        s.box(7.12, y, 7.12, 8.88, y + 0.7, 8.88, "node", cap="node_top")
    s.box(7.0, -7.4, 7.0, 9.0, -6.0, 9.0, "bone", cap="hole")
    s.box(7.15, -6.0, 7.15, 8.85, -5.2, 8.85, "bone", cap="bone_top")
    s.box(7.14, -5.0, 7.14, 8.86, -0.8, 8.86, "wrap", cap="node_top")
    s.box(7.08, 14.0, 7.08, 8.92, 15.0, 8.92, "cord", cap="node_top")
    s.box(7.08, 20.3, 7.08, 8.92, 21.2, 8.92, "bone", cap="hole")
    s.chain(7.2, 14.4, 150, 8, [1.6, 1.5, 1.3], (-0.5, -0.12), (0.5, 0.12), (0.16, 0.12), "red", "red_edge", z=7.5)
    s.chain(7.0, 14.2, 168, 6, [1.7, 1.6, 1.4], (-0.5, -0.12), (0.5, 0.12), (0.16, 0.12), "white", "white_edge", z=8.1)
    s.chain(7.3, 14.4, 184, 4, [1.4, 1.3, 1.1], (-0.45, -0.12), (0.45, 0.12), (0.16, 0.12), "teal", "teal_edge", z=8.7)
    return s


def blunderbuss() -> Shape:
    """Donnerbüchse: Schaft aus Nussbaum mit Messingkappe, Steinschloss, Lauf mit Trichtermündung aus Messing."""
    s = Shape(REGIONS["blunderbuss"])
    rahmen = (4.8, -7.8, 9.2, 6.4)

    def holz(x0, y0, x1, y1, z0=7.0, z1=9.0, rot=0.0, pivot=None):
        plate(s, x0, y0, x1, y1, z0, z1, "wood", rahmen, side="wood_side", cap="wood_top", rot=(0, 0, rot), pivot=pivot)
    # Kolben: fällt nach unten (links) ab und wird breiter – zwei schräge Stücke, vorn der schmale Hals
    holz(6.75, -2.4, 8.85, 0.8, 7.12, 8.88)
    holz(5.95, -5.8, 8.15, -1.4, 7.08, 8.92, rot=-13, pivot=(7.9, -1.6, 8))
    holz(5.3, -7.2, 8.35, -3.6, 7.02, 8.98, rot=-9, pivot=(7.4, -3.8, 8))
    s.box(5.2, -7.8, 6.92, 8.45, -7.2, 9.08, "brass", cap="brass_top", rot=(0, 0, -9), pivot=(7.4, -3.8, 8))
    # Schaft unter dem Lauf
    holz(6.6, 0.4, 8.9, 6.4, 6.95, 9.05)
    s.box(6.8, 6.4, 7.05, 8.3, 14.2, 8.95, "wood", side="wood_side", cap="wood_top")
    s.box(6.7, 14.2, 6.95, 8.4, 14.9, 9.05, "brass", cap="brass_top")
    s.box(6.7, 8.6, 6.95, 8.4, 9.2, 9.05, "brass", cap="brass_top")
    # Ladestock
    s.box(6.35, 4.4, 7.72, 6.85, 16.4, 8.28, "rod", side="rod_side", cap="brass_top")
    # Lauf: achtkantig, vorn der Trichter
    for turn in (0.0, 45.0):
        s.box(7.55, 0.9, 7.1, 9.35, 16.2, 8.9, "barrel", side="barrel_side", cap="steel_top", rot=(0, turn, 0), pivot=(8.45, 8.0, 8.0)) if turn == 0.0 else None
    s.box(7.8, 0.9, 6.85, 9.1, 16.2, 9.15, "barrel", side="barrel_side", cap="steel_top")
    s.box(7.35, 0.5, 6.95, 9.45, 1.3, 9.05, "steel", cap="steel_top")
    s.box(7.4, 11.4, 6.9, 9.5, 12.0, 9.1, "brass", cap="brass_top")
    trichter = Shape(REGIONS["blunderbuss"])
    kelch(trichter, [(1.0, 15.6), (1.1, 17.0), (1.55, 18.6), (2.45, 20.0), (2.7, 20.4)], 8, 0.34, "horn", "horn_in", start=22.5)
    for p in trichter.parts:
        p.lo, p.hi, p.pivot = (p.lo[0] + 0.45, *p.lo[1:]), (p.hi[0] + 0.45, *p.hi[1:]), (p.pivot[0] + 0.45, *p.pivot[1:])
        s.parts.append(p)
    s.box(7.55, 17.4, 7.1, 9.35, 17.7, 8.9, "hole")
    # Schloss: Platte, Hahn mit Feuerstein, Pfanne
    s.box(7.0, 0.3, 8.95, 8.9, 5.2, 9.35, "lock", side="steel", cap="steel_top")
    s.chain(8.5, 1.0, 14, -26, [1.1, 1.0, 0.8], (-0.32, -0.22), (0.32, 0.22), (0.5, 0.4), "cock", "cock_edge", z=9.5)
    s.box(9.35, 3.2, 9.25, 9.95, 3.9, 9.8, "flint")
    s.box(8.7, 4.1, 9.0, 10.0, 4.6, 9.9, "steel", cap="steel_top")
    s.box(9.0, 4.5, 9.1, 9.5, 6.1, 9.7, "steel", cap="steel_top", rot=(0, 0, -18), pivot=(9.2, 4.6, 9.4))
    # Abzug und Bügel (unten = links)
    s.box(5.9, 0.6, 7.75, 6.7, 0.95, 8.25, "steel", cap="steel_top", rot=(0, 0, -16), pivot=(6.6, 0.8, 8))
    s.chain(6.7, -1.2, 62, -31, [1.1, 1.2, 1.2, 1.0], (-0.16, -0.16), (0.16, 0.16), (0.6, 0.6), "cock", "cock_edge")
    s.box(5.9, -6.6, 6.94, 7.7, -4.8, 9.06, "plate", side="wood_side", cap="wood_top", rot=(0, 0, -9), pivot=(7.4, -3.8, 8))
    return s


def dragonbone_sword() -> Shape:
    """Schwert aus einer Drachenrippe: gebogene Klinge mit Zähnen auf dem Rücken, Parierstange aus Hörnern, eine Kralle hält den Stein."""
    s = Shape(KNOCHEN["dragonbone_sword"])
    s.box(7.3, -4.9, 7.3, 8.7, -3.5, 8.7, "gem", glow=True)
    for side in (-1, 1):
        s.chain(8 + side * 0.86, -3.2, 180 - side * 10, side * 30, [1.1, 1.0], (-0.2, -0.1), (0.2, 0.1), (0.42, 0.24), "horn", "horn_edge")
        s.box(7.84, -4.4, 8 + side * 0.86 - 0.12, 8.16, -3.2, 8 + side * 0.86 + 0.12, "horn", side="horn_edge", cap="horn_top")
    s.box(7.05, -3.4, 7.05, 8.95, -2.7, 8.95, "bone", cap="bone_top")
    s.box(7.35, -2.7, 7.4, 8.65, 2.3, 8.6, "grip", cap="horn_top")
    s.box(7.2, -0.55, 7.25, 8.8, 0.05, 8.75, "bone", cap="bone_top")
    # Wirbel in der Mitte, Hörner nach beiden Seiten
    s.box(6.7, 2.2, 6.95, 9.3, 3.9, 9.05, "guard", side="guard_side", cap="bone_top")
    s.box(7.45, 2.55, 6.8, 8.55, 3.55, 9.2, "gem", glow=True)
    for side in (-1, 1):
        s.chain(8 + side * 1.1, 2.9, -side * 82, side * 21, [1.5, 1.4, 1.2, 1.0], (-0.62, -0.12), (0.62, 0.12), (1.15, 0.32), "horn", "horn_edge")
    # die Klinge
    lengths, bends = [3.0, 3.0, 3.0, 3.0, 2.8, 2.4, 1.8], [0.0, 1.6, 2.0, 2.4, 2.8, 3.4, 4.0]
    s.chain(8.1, 3.6, -7, bends, lengths, (-1.45, -0.1), (1.15, 0.25), (0.85, 0.3), "blade", "blade_edge")
    s.chain(8.15, 4.6, -7, bends[:5], [2.6, 3.0, 3.0, 2.8, 2.0], (-0.2, -0.1), (0.2, 0.1), (1.0, 0.72), "vein", "vein", glow=True)
    total = sum(lengths)
    for t, big in ((2.4, 1.1), (5.2, 1.05), (7.9, 1.0), (10.5, 0.9), (12.9, 0.78)):
        x, y, a = weg(8.1, 3.6, -7, bends, lengths, t)
        half = 1.15 + (0.25 - 1.15) * t / total
        nx, ny = math.cos(math.radians(a)), math.sin(math.radians(a))
        zahn(s, x + nx * (half - 0.35), y + ny * (half - 0.35), a - 62, 15, big)
    return s


def dragonbone_axe() -> Shape:
    """Axt: das Blatt ist ein Stück Kiefer, die Zähne stehen noch darin; hinten ein Horn, alles mit Schuppenleder an einen Beinschaft gebunden."""
    s = Shape(KNOCHEN["dragonbone_axe"])
    s.box(7.42, -6.4, 7.42, 8.58, 17.6, 8.58, "shaft", side="shaft_side", cap="bone_top")
    s.box(6.95, -7.5, 7.2, 8.2, -6.2, 8.8, "bone", cap="bone_top")
    s.box(7.9, -7.2, 7.25, 9.05, -6.0, 8.75, "bone", cap="bone_top")
    s.box(7.25, -3.6, 7.25, 8.75, 2.6, 8.75, "grip", cap="horn_top")
    for y in (-3.9, 2.4, 9.0):
        s.box(7.15, y, 7.15, 8.85, y + 0.5, 8.85, "strap", cap="horn_top")
    # das Blatt
    rahmen = (1.4, 9.6, 7.6, 18.8)
    for x0, x1, y0, y1, d in ((6.3, 7.7, 11.6, 16.6, 0.5), (5.1, 6.4, 11.2, 17.1, 0.44), (4.0, 5.2, 10.7, 17.8, 0.38), (3.1, 4.1, 10.2, 18.4, 0.32)):
        plate(s, x0, y0, x1, y1, 8 - d, 8 + d, "blade", rahmen, side="blade_side", cap="blade_side")
    # Zähne als Schneide, am Rand kleiner
    for y, a, big in ((10.9, 112, 0.9), (12.4, 102, 1.1), (14.0, 92, 1.2), (15.6, 82, 1.15), (17.1, 70, 1.0)):
        zahn(s, 3.7, y, a, -7, big, 0.8)
    s.box(3.2, 18.1, 7.72, 4.1, 19.5, 8.28, "edge", rot=(0, 0, -30), pivot=(3.7, 18.3, 8))
    s.box(3.2, 9.1, 7.72, 4.1, 10.5, 8.28, "edge", rot=(0, 0, 30), pivot=(3.7, 10.3, 8))
    s.chain(6.9, 12.2, 34, -18, [1.9, 1.8, 1.7], (-0.17, -0.12), (0.17, 0.12), (1.16, 1.0), "vein", "vein", glow=True)
    # Riemen über dem Kopf, der Stein darin
    for y in (11.4, 16.0):
        s.box(7.05, y, 7.05, 8.95, y + 0.9, 8.95, "strap", cap="horn_top")
    s.box(7.3, 13.4, 6.95, 8.7, 14.8, 9.05, "gem", glow=True)
    s.box(7.05, 13.1, 7.05, 8.95, 13.5, 8.95, "bone", cap="bone_top")
    s.box(7.05, 14.7, 7.05, 8.95, 15.1, 8.95, "bone", cap="bone_top")
    # Horn hinten und Spitze oben
    s.chain(8.8, 14.4, -94, -17, [1.5, 1.4, 1.3, 1.1], (-0.8, -0.12), (0.8, 0.12), (1.2, 0.34), "horn", "horn_edge")
    s.chain(8.0, 17.4, 6, -8, [1.1, 1.0, 0.9], (-0.55, -0.1), (0.55, 0.1), (0.9, 0.26), "horn", "horn_edge")
    return s


def dragonbone_spear() -> Shape:
    """Speer: ein langer Fangzahn als Spitze, zwei gebogene daneben, ein Wirbel hält sie; Schuppen hängen darunter."""
    s = Shape(KNOCHEN["dragonbone_spear"])
    s.box(7.45, -12.0, 7.45, 8.55, 16.4, 8.55, "shaft", side="shaft_side", cap="bone_top")
    s.box(7.2, -12.6, 7.2, 8.8, -11.2, 8.8, "bone", cap="bone_top")
    s.chain(8.0, -12.4, 180, 0, [1.2, 1.0], (-0.5, -0.12), (0.5, 0.12), (1.0, 0.3), "horn", "horn_edge")
    for y0, y1 in ((-2.6, 2.6), (6.6, 10.6)):
        s.box(7.28, y0, 7.28, 8.72, y1, 8.72, "grip", cap="horn_top")
        s.box(7.18, y0 - 0.4, 7.18, 8.82, y0, 8.82, "strap", cap="horn_top")
        s.box(7.18, y1, 7.18, 8.82, y1 + 0.4, 8.82, "strap", cap="horn_top")
    # der Wirbel
    s.box(6.9, 15.2, 6.9, 9.1, 17.4, 9.1, "bone", cap="bone_top")
    s.box(6.4, 15.8, 7.4, 9.6, 16.7, 8.6, "bone", cap="bone_top")
    s.box(7.4, 15.5, 6.75, 8.6, 16.9, 9.25, "gem", glow=True)
    # Fangzähne
    lengths, bends = [2.0, 2.0, 1.9, 1.7, 1.4, 1.1], [0, 1.5, 0, -1.5, -2, -2]
    s.chain(8.0, 17.2, -1, bends, lengths, (-1.05, -0.08), (1.05, 0.08), (0.95, 0.22), "blade", "blade_edge")
    s.chain(8.0, 17.6, -1, bends[:4], [1.9, 2.0, 1.9, 1.6], (-0.17, -0.1), (0.17, 0.1), (1.05, 0.66), "vein", "vein", glow=True)
    for side in (-1, 1):
        s.chain(8 + side * 0.9, 16.4, -side * 66, side * 24, [1.2, 1.1, 1.0, 0.9], (-0.46, -0.1), (0.46, 0.1), (0.8, 0.24), "horn", "horn_edge")
    # Schuppen am Schaft
    for x, z, a in ((7.2, 8.0, 166), (8.8, 8.0, 194), (8.0, 7.2, 180), (8.0, 8.8, 180)):
        s.chain(x, 14.9, a, 0, [1.0, 0.9], (-0.5, -0.2), (0.5, 0.2), (0.24, 0.16), "scale", "scale_side", z=z)
    s.box(7.1, 14.6, 7.1, 8.9, 15.2, 8.9, "strap", cap="horn_top")
    return s


# =====================================================================================
# Malen
# =====================================================================================

def bein(ramp, seed: int = 0, dunkel: float = 0.0):
    """Knochen: längs gemasert, links hell, ein paar Poren und Risse; ``dunkel``: zum Fuß hin dunkler."""
    def f(x, y, w, h):
        u, t = x / max(1, w - 1), y / max(1, h - 1)
        level = 5.0 - 1.6 * u - dunkel * t
        if h01(x, y // 3, seed) < 0.18:
            level -= 0.8
        if h01(x, y, seed + 7) < 0.05:
            level -= 1.8
        return _lv(ramp, level)
    return f


def schuppen(ramp, seed: int = 0):
    """Schuppenleder: versetzte kleine Schuppen, jede oben hell, unten dunkel."""
    def f(x, y, w, h):
        row = y // 3
        k = (x + row) % 2
        level = (5.2, 4.0, 2.2)[y % 3] - (0.8 if k else 0.0) - (0.7 if x == w - 1 else 0.0)
        return _lv(ramp, level)
    return f


def leuchten(ramp, seed: int = 0):
    """Eine glühende Ader: mal heller, mal dunkler."""
    def f(x, y, w, h):
        return _lv(ramp, 5.4 - 1.6 * h01(y // 2, seed) - (0.8 if y in (0, h - 1) else 0.0))
    return f


def rapier_atlas():
    R = REGIONS["steel_rapier"]
    img, glow = at._blank()
    paint(img, R["grip"], lambda x, y, w, h: _lv(GOLD, 4 if x < w - 1 else 3) if (y + x) % 4 == 0 else _lv(BLACK_LEATHER, 4.6 - x * 0.7))
    paint(img, R["steel"], at.metal(BLUED))
    paint(img, R["steel_top"], at.top(BLUED))
    paint(img, R["gold"], at.metal(GOLD))
    paint(img, R["gold_top"], at.top(GOLD))
    paint(img, R["gem"], lambda x, y, w, h: _lv(RUBY, 6 if (x, y) == (0, 0) else 5 - x - y * 0.6))
    # (jede Platte zeigt das Feld: gebläuter Stahl, in der Mitte eine goldene Lilie, unten der goldene Rand)
    lilie = {(2, 1), (3, 1), (2, 2), (3, 2), (1, 3), (4, 3), (2, 4), (3, 4)}
    paint(img, R["cup"], lambda x, y, w, h: _lv(GOLD, 5) if y == h - 1 else _lv(GOLD, 4.4) if (x, y) in lilie and False else _lv(BLUED, 5.2 - y * 0.4 - (1.0 if x in (0, w - 1) else 0)))
    paint(img, R["cup_in"], lambda x, y, w, h: _lv(BLUED, 1.8 + 0.3 * (y == 0)))
    for k in ("bow", "quillon"):
        paint(img, R[k], at.strand(BLUED if k == "bow" else GOLD, 5.6, 3.6, True, 3))
        paint(img, R[k + "_edge"], at.strand(BLUED if k == "bow" else GOLD, 4.4, 2.6, False))
    paint(img, R["ricasso"], lambda x, y, w, h: _lv(GOLD, 5 - x * 0.6) if y in (0, 1, h - 1) else _lv(STEEL, 5 - x * 0.7))

    def klinge(x, y, w, h):
        if y > h * 0.55 and x in (1, 2):
            return _lv(STEEL, 1.6 if x == 1 else 2.6)                      # die Hohlkehle im starken Teil
        return _lv(STEEL, (6, 5, 3.6, 5)[min(x, 3)])
    paint(img, R["blade"], klinge)
    paint(img, R["blade_edge"], at.strand(STEEL, 6.0, 4.6, False))
    return img, glow


def staff_atlas():
    R = REGIONS["battle_staff"]
    img, glow = at._blank()

    def holz(seed):
        grund = at.wood(ASH, seed)

        def f(x, y, w, h):
            # eine eingebrannte Schlangenlinie
            if (y + x * 2 + seed) % 8 in (0,):
                return _lv(ASH, 1.4)
            return grund(x, y, w, h)
        return f
    paint(img, R["shaft"], holz(3))
    paint(img, R["shaft_side"], holz(5))
    paint(img, R["wrap"], at.wrap(RED_LEATHER))
    paint(img, R["steel"], lambda x, y, w, h: _lv(STEEL, (5.4, 4.6, 3.8, 2.6)[x] + (0.8 if y == 0 else -1.0 if y == h - 1 else 0.0)))
    paint(img, R["steel_top"], at.top(STEEL))
    paint(img, R["gold"], at.metal(BRASS))
    paint(img, R["gold_top"], at.top(BRASS))
    paint(img, R["stud"], lambda x, y, w, h: _lv(BRASS, 6 - x - y))
    paint(img, R["tassel"], lambda x, y, w, h: _lv(CORD, (5 if x % 2 == 0 else 3) - (y / h) * 1.4 + (1 if y == 0 else 0)))
    paint(img, R["tassel_side"], lambda x, y, w, h: _lv(CORD, 3 - (y / h)))
    paint(img, R["end"], at.top(ASH))
    return img, glow


def blowgun_atlas():
    R = REGIONS["blowgun"]
    img, glow = at._blank()

    def rohr(seed):
        def f(x, y, w, h):
            level = (5.4, 4.8, 3.9, 2.8)[x] - (0.7 if h01(x, y // 5, seed) < 0.25 else 0.0)
            # eingebrannte Bänder: Zickzack
            if y in (6, 7, 24, 25) and (x + y) % 2 == 0:
                return _lv(at.CHARRED, 3)
            return _lv(BAMBOO, level)
        return f
    paint(img, R["tube"], rohr(2))
    paint(img, R["tube_side"], rohr(9))
    paint(img, R["node"], lambda x, y, w, h: _lv(BAMBOO, 5.6 - x * 0.7 - (1.6 if y == h - 1 else 0.0)))
    paint(img, R["node_top"], at.top(BAMBOO))
    paint(img, R["hole"], lambda x, y, w, h: _lv(at.IVORY, 4 if x in (0,) or y in (0,) else 3) if x in (0, w - 1) or y in (0, h - 1) else _lv(at.CHARRED, 0.6))
    paint(img, R["bone"], bein(at.IVORY, 4))
    paint(img, R["bone_top"], at.top(at.IVORY))
    paint(img, R["wrap"], at.wrap(RED_LEATHER))
    paint(img, R["cord"], at.wrap(CORD))
    for k, name in (("red", "rot"), ("white", "weiss"), ("teal", "tuerkis")):
        ramp = FEATHER[name]
        paint(img, R[k], lambda x, y, w, h, r=ramp, dark=(name == "weiss"): _lv(at.CHARRED, 3) if dark and y < 3 else _lv(r, (5.4 if x == 0 else 3.6) - (1.0 if (x + y) % 3 == 0 else 0.0)))
        paint(img, R[k + "_edge"], lambda x, y, w, h, r=ramp: _lv(r, 3.4))
    return img, glow


def blunderbuss_atlas():
    R = REGIONS["blunderbuss"]
    img, glow = at._blank()

    def nuss(seed):
        def f(x, y, w, h):
            welle = math.sin(y * 0.55 + x * 0.9 + seed) * 0.8
            level = 5.0 - 2.0 * x / max(1, w - 1) + (0.5 if welle > 0.45 else -0.7 if welle < -0.5 else 0.0)
            return _lv(WALNUT, level)
        return f
    paint(img, R["wood"], nuss(1))
    paint(img, R["wood_side"], nuss(4))
    paint(img, R["wood_top"], at.top(WALNUT))
    paint(img, R["brass"], at.metal(BRASS))
    paint(img, R["brass_top"], at.top(BRASS))

    def lauf(seed):
        return lambda x, y, w, h: _lv(BLUED, (5.4, 4.6, 3.6, 2.6)[x] - (0.6 if h01(x, y // 4, seed) < 0.2 else 0.0))
    paint(img, R["barrel"], lauf(3))
    paint(img, R["barrel_side"], lauf(8))
    paint(img, R["horn"], lambda x, y, w, h: _lv(BRASS, 6 if y == 0 else 5.2 - y * 0.35 - x * 0.35 - (1.4 if y == 2 else 0.0)))
    paint(img, R["horn_in"], lambda x, y, w, h: _lv(BRASS, 1.6 - y * 0.2 + (2.4 if y == 0 else 0)))
    paint(img, R["hole"], lambda x, y, w, h: (18, 16, 18, 255))

    def schloss(x, y, w, h):
        if (x, y) in ((1, 1), (w - 2, h - 2)):
            return _lv(BRASS, 6)
        if y == 0 or x == 0:
            return _lv(STEEL, 5.6)
        if y == h - 1 or x == w - 1:
            return _lv(STEEL, 2.4)
        return _lv(STEEL, 2.8 if (x * 2 + y) % 5 == 0 else 4.2)
    paint(img, R["lock"], schloss)
    paint(img, R["cock"], at.strand(STEEL, 5.6, 4.0, True, 3))
    paint(img, R["cock_edge"], at.strand(STEEL, 4.4, 3.0, False))
    paint(img, R["flint"], lambda x, y, w, h: ((92, 96, 104, 255), (62, 64, 72, 255))[(x + y) % 2])
    paint(img, R["steel"], at.metal(STEEL))
    paint(img, R["steel_top"], at.top(STEEL))
    paint(img, R["rod"], at.wood(ASH, 3))
    paint(img, R["rod_side"], at.wood(ASH, 6))
    paint(img, R["plate"], lambda x, y, w, h: _lv(BRASS, 5.2 - (x + y) * 0.25) if (abs(x - 3.5) + abs(y - 3.5) < 3.2 and (abs(x - 3.5) + abs(y - 3.5) > 1.4)) else _lv(BRASS, 4.2 - y * 0.2))
    return img, glow


def knochen_atlas(name: str, art: str):
    R, F = KNOCHEN[name], ARTEN[art]
    bone, leather, horn, g = F["bone"], F["leather"], F["horn"], F["glow"]
    img, glow = at._blank()
    p = lambda k, f: paint(img, R[k], f) if k in R else None  # noqa: E731
    seed = sum(ord(c) for c in art)
    p("grip", schuppen(leather, seed))
    p("strap", at.wrap(leather))
    p("horn", lambda x, y, w, h: _lv(horn, 5.6 - 4.0 * y / (h - 1) + (0.6 if x == 0 else -0.5 if x == w - 1 else 0) - (0.7 if y % 4 == 3 else 0)))
    p("horn_edge", lambda x, y, w, h: _lv(horn, 4.6 - 3.4 * y / (h - 1)))
    p("horn_top", at.top(horn))
    p("bone", bein(bone, seed + 1))
    p("bone_side", bein(bone, seed + 8))
    p("bone_top", at.top(bone))
    p("knob", lambda x, y, w, h: _lv(bone, 6.0 - 0.5 * x - 0.55 * y - (1.2 if h01(x, y, seed) < 0.1 else 0.0)))
    p("knob_top", at.top(bone))
    p("shaft", bein(bone, seed + 2, 0.0) if name == "dragonbone_axe" else at.wood(WALNUT if art != "ice" else at.CHARRED, seed))
    p("shaft_side", bein(bone, seed + 3, 0.0) if name == "dragonbone_axe" else at.wood(WALNUT if art != "ice" else at.CHARRED, seed + 2))
    p("tooth", lambda x, y, w, h: _lv(bone, 6 - 2.6 * y / (h - 1) - 0.8 * x))
    p("tooth_edge", lambda x, y, w, h: _lv(bone, 5 - 2.6 * y / (h - 1)))
    p("scale", lambda x, y, w, h: _lv(leather, 5.6 - 0.5 * y - 0.5 * abs(x - 1)))
    p("scale_side", lambda x, y, w, h: _lv(leather, 3.6 - 0.3 * y))
    p("rib", lambda x, y, w, h: _lv(bone, 5.6 - 1.9 * x / (w - 1) - (0.8 if h01(x, y // 3, seed) < 0.2 else 0.0) - (1.4 if h01(x, y, seed + 3) < 0.05 else 0.0)))
    p("rib_edge", lambda x, y, w, h: _lv(bone, 4.4 - (0.6 if y % 5 == 4 else 0)))
    p("arrow", at.wood(ASH, 3))
    p("fletch", lambda x, y, w, h: _lv(leather, 5 - y * 0.6 - (1.2 if x % 2 else 0)))
    p("edge", lambda x, y, w, h: _lv(bone, 6 if x == 0 else 5))
    p("blade_side", lambda x, y, w, h: _lv(bone, 3.2 if x else 4))
    p("blade_edge", lambda x, y, w, h: _lv(bone, 5.4 - 2.0 * y / (h - 1)))
    if name == "dragonbone_axe":
        def blatt(x, y, w, h):
            u = x / (w - 1)
            level = 5.2 - 2.2 * u
            if u < 0.2 and y % 3 == 2:
                level -= 2.2                                                # zwischen den Zahnfächern
            if h01(x, y // 2, seed) < 0.16:
                level -= 0.9
            if abs((y - h * 0.5) - (x - w * 0.5) * 0.55) < 0.6 and u > 0.35:
                level -= 1.6                                                # ein Riss
            return _lv(bone, level)
        p("blade", blatt)
        p("guard", bein(bone, seed + 4))
    else:
        def klinge(x, y, w, h):
            # links die geschliffene Schneide, rechts der raue Rücken, zum Heft hin dunkler und rissig
            t = y / (h - 1)
            u = x / (w - 1)
            level = (6.2 if x == 0 else 5.4 - 2.0 * u) - 1.0 * max(0.0, t - 0.55)
            if x > 0 and h01(x, y // 3, seed + 5) < 0.2:
                level -= 0.9
            if x in (1, 2) and h01(y // 2, seed) < 0.12:
                level -= 1.8
            return _lv(bone, level)
        p("blade", klinge)
        p("guard", lambda x, y, w, h: _lv(bone, 5.2 - 0.5 * x - (1.8 if y == h - 1 or x in (0, w - 1) else 0.0)))
        p("guard_side", bein(bone, seed + 6))
    for k in ("gem", "vein", "string"):
        if k in R:
            paint(img, R[k], leuchten(g, seed))
            paint(glow, R[k], at.glow_fill(g, 4.6) if k == "gem" else leuchten(g, seed) if k == "vein" else lambda x, y, w, h: _lv(g, 5.0 + (y % 3 == 0)))
    return img, glow


def dragonbone_bow(zug: int = 0) -> Shape:
    """
    Bogen aus zwei Rippen, vorn (links) der Bauch, rechts die Sehne aus Licht; ``zug`` 0 = ruhig, 1 bis 3 = immer weiter gespannt (dann liegt ein Pfeil auf).
    """
    s = Shape(KNOCHEN["dragonbone_bow"])
    s.box(4.7, 6.1, 7.35, 6.2, 9.9, 8.65, "grip", cap="horn_top")
    for y in (5.7, 9.8):
        s.box(4.5, y, 7.2, 6.4, y + 0.5, 8.8, "strap", cap="horn_top")
    s.box(4.35, 7.4, 7.5, 4.75, 8.6, 8.5, "gem", glow=True)
    lengths = [2.3, 2.3, 2.2, 2.0, 1.4, 0.9]
    spitzen = []
    for oben in (1, -1):
        # die Rippe: erst nach vorn, dann nach hinten gebogen, die Spitze wieder nach vorn
        bends = [0.0, -12.0 - zug * 1.4, -14.0 - zug * 1.6, -13.0 - zug * 1.6, 15.0, 22.0]
        a0 = 2.0 - zug * 2.0
        fuss = 8 + oben * 1.9

        def strang(x, y, a, bb, ll, lo, hi, tief, art, kante, glow=False):
            """Unten derselbe Strang gespiegelt."""
            if oben > 0:
                return s.chain(x, y, a, bb, ll, lo, hi, tief, art, kante, glow=glow)
            return s.chain(x, y, 180 - a, [-b for b in bb], ll, (-hi[0], -hi[1]), (-lo[0], -lo[1]), tief, art, kante, glow=glow)
        x, y, a = strang(5.5, fuss, a0, bends, lengths, (-0.85, -0.2), (0.75, 0.2), (1.25, 0.45), "rib", "rib_edge")
        strang(5.42, fuss + oben * 0.6, a0, bends[:4], [1.7, 2.3, 2.2, 1.6], (-0.16, -0.1), (0.16, 0.1), (1.36, 0.86), "vein", "vein", glow=True)
        spitzen.append((x, y))
        # Hörner vorn an der Wurzel und ein Dorn weiter außen
        strang(4.9, 8 + oben * 2.6, 62.0, [0, -20.0, -18.0], [1.2, 1.0, 0.8], (-0.42, -0.1), (0.42, 0.1), (0.8, 0.24), "horn", "horn_edge")
        wx, wy, wa = weg(5.5, 2.3, a0, bends, lengths, 4.9)
        strang(wx - 0.5, 8 + oben * (1.9 + wy - 2.3), wa + 52, [0, -12.0, -12.0], [0.8, 0.7, 0.5], (-0.36, -0.09), (0.36, 0.09), (0.5, 0.18), "tooth", "tooth_edge")
    # die Sehne
    (x1, y1), (x2, y2) = spitzen
    mx = (x1 + x2) / 2 + (0.0, 1.8, 3.8, 5.6)[zug]
    for (x, y) in spitzen:
        lang = math.hypot(mx - x, 8 - y)
        s.chain(x, y, math.degrees(math.atan2(-(mx - x), 8 - y)), 0, [lang], (-0.11, -0.11), (0.11, 0.11), (0.22, 0.22), "string", "string", glow=True)
    if zug:
        s.box(mx - 11.6, 7.86, 7.86, mx, 8.14, 8.14, "arrow", cap="arrow")
        s.box(mx - 2.6, 7.4, 7.94, mx - 0.4, 8.6, 8.06, "fletch")
        s.box(mx - 2.6, 7.94, 7.4, mx - 0.4, 8.06, 8.6, "fletch", side="fletch", cap="fletch")
        s.chain(mx - 11.4, 8.0, 90, 0, [0.7, 0.6, 0.5], (-0.42, -0.08), (0.42, 0.08), (0.3, 0.14), "gem", "gem", glow=True)
    return s


def dragon_bone() -> Shape:
    """Ein Drachenknochen: ein kräftiger Schaft mit zwei Gelenkköpfen, durch die Risse glüht noch das Element."""
    s = Shape(KNOCHEN["dragon_bone"])
    s.chain(7.7, 1.2, 4, [0, -4, -4, 4], [3.4, 3.4, 3.4, 3.2], (-1.35, -1.35), (1.35, 1.35), (2.4, 2.4), "bone", "bone_side")
    for y, k in ((0.2, 1), (15.0, -1)):
        s.box(5.0, y - 1.5, 6.6, 8.2, y + 1.5, 9.4, "knob", cap="knob_top", rot=(0, 0, 18 * k))
        s.box(7.9, y - 1.6, 6.5, 10.9, y + 1.3, 9.5, "knob", cap="knob_top", rot=(0, 0, -14 * k))
    s.chain(7.2, 3.4, 16, [0, -34, 30], [1.8, 1.6, 1.7], (-0.2, -0.14), (0.2, 0.14), (2.52, 2.5), "vein", "vein", glow=True)
    s.chain(8.3, 8.4, -22, [0, 40, -30], [1.5, 1.6, 1.3], (-0.18, -0.12), (0.18, 0.12), (2.52, 2.5), "vein", "vein", glow=True)
    return s


def blow_dart() -> Shape:
    """Ein Blasrohrpfeil: Dorn, Bambussplitter, hinten ein Büschel Wolle."""
    s = Shape(REGIONS["blow_dart"])
    s.box(7.5, 1.5, 7.5, 8.5, 13.0, 8.5, "stick", side="stick_side", cap="stick_side")
    s.box(7.2, 9.6, 7.2, 8.8, 10.8, 8.8, "band", cap="band")
    s.chain(8.0, 12.8, 0, 0, [1.8, 1.6, 1.4], (-0.5, -0.1), (0.5, 0.1), (0.9, 0.2), "tip", "tip")
    s.box(6.6, -1.6, 6.6, 9.4, 3.2, 9.4, "tuft", cap="tuft")
    s.box(6.0, -2.4, 6.0, 10.0, 0.8, 10.0, "tuft", cap="tuft")
    return s


def powder_charge() -> Shape:
    """Eine Schrotladung: Papierhülse mit Siegelwachs, verschnürt, oben schaut das Schrot heraus."""
    s = Shape(REGIONS["powder_charge"])
    s.box(5.2, 0.5, 5.2, 10.8, 10.5, 10.8, "paper", cap="paper_top")
    s.box(5.6, -0.8, 5.6, 10.4, 0.6, 10.4, "paper", cap="paper_top")
    for y in (2.2, 8.4):
        s.box(5.0, y, 5.0, 11.0, y + 1.0, 11.0, "string", cap="string")
    s.box(6.6, 4.4, 10.7, 9.4, 7.2, 11.4, "wax")
    for x, z, y in ((6.5, 6.8, 10.4), (9.2, 6.6, 10.7), (7.0, 9.3, 10.8), (9.4, 9.2, 10.3), (8.0, 8.0, 11.5)):
        s.box(x - 1.2, y - 0.9, z - 1.2, x + 1.2, y + 1.3, z + 1.2, "shot", cap="shot")
    return s


FORMEN = {"steel_rapier": steel_rapier, "battle_staff": battle_staff, "blowgun": blowgun, "blunderbuss": blunderbuss,
          "dragonbone_sword": dragonbone_sword, "dragonbone_axe": dragonbone_axe, "dragonbone_spear": dragonbone_spear, "dragonbone_bow": dragonbone_bow,
          "dragonbone_bow_pulling_0": lambda: dragonbone_bow(1), "dragonbone_bow_pulling_1": lambda: dragonbone_bow(2), "dragonbone_bow_pulling_2": lambda: dragonbone_bow(3)}
#: kleine Dinge: im Inventar das Bild aus dem Modell, in der Hand dasselbe Bild
KLEINE = {"blow_dart": blow_dart, "poison_dart": blow_dart, "sleep_dart": blow_dart, "powder_charge": powder_charge, "dragon_bone": dragon_bone}
def pfeil_atlas(wolle, band, spitze):
    R = REGIONS["blow_dart"]
    img, glow = at._blank()
    paint(img, R["stick"], at.wood(BAMBOO, 3))
    paint(img, R["stick_side"], at.wood(BAMBOO, 6))
    paint(img, R["band"], at.wrap(band))
    paint(img, R["tip"], at.strand(spitze, 6.0, 3.0, True, 2))
    paint(img, R["tuft"], lambda x, y, w, h: _lv(wolle, 5.6 - y * 0.35 - (1.4 if (x * 3 + y * 5) % 7 == 0 else 0.0) - (0.7 if x > w // 2 else 0)))
    return img, glow


def ladung_atlas():
    R = REGIONS["powder_charge"]
    img, glow = at._blank()
    paper = st.ramp("#d8c39a", dark=0.32, light=0.97, cool=40)
    lead = st.ramp("#6d727c", dark=0.16, light=0.9, cool=265)
    paint(img, R["paper"], lambda x, y, w, h: _lv(paper, 5.0 - 1.8 * x / (w - 1) - (0.9 if (x * 2 + y) % 9 == 0 else 0.0)))
    paint(img, R["paper_top"], at.top(paper))
    paint(img, R["string"], lambda x, y, w, h: _lv(CORD, 5 if x % 2 == 0 else 3))
    paint(img, R["wax"], lambda x, y, w, h: _lv(RUBY, 5.4 - x * 0.4 - y * 0.4) if 0 < x < w - 1 or 0 < y < h - 1 else _lv(RUBY, 1.6))
    paint(img, R["shot"], lambda x, y, w, h: _lv(lead, 6 if (x, y) in ((1, 0), (1, 1)) else 4.4 - x * 0.7 - y * 0.6))
    return img, glow


KLEIN = {"blow_dart": lambda: pfeil_atlas(FEATHER["weiss"], RED_LEATHER, STEEL),
         "poison_dart": lambda: pfeil_atlas(st.ramp("#5aa53c", dark=0.16, light=0.9, cool=190), at.CHARRED, at.VENOM_GLOW),
         "sleep_dart": lambda: pfeil_atlas(st.ramp("#7a5cc0", dark=0.16, light=0.9, cool=285), GOLD, st.ramp("#b48af0", dark=0.3, light=0.97, cool=285)),
         "powder_charge": ladung_atlas}
MALEN = {"steel_rapier": rapier_atlas, "battle_staff": staff_atlas, "blowgun": blowgun_atlas, "blunderbuss": blunderbuss_atlas}


def atlas(name: str, art: str = "fire"):
    if name in KLEIN:
        return KLEIN[name]()
    return MALEN[name]() if name in MALEN else knochen_atlas(name.split("_pulling")[0], art)


# =====================================================================================
# Bild im Inventar: das Modell selbst, schräg, als Pixelbild mit Umriss
# =====================================================================================

def icon(name: str, art: str = "fire", n: int = 32, wende: float = 0.0):
    import numpy as np
    from PIL import Image
    s = (FORMEN | KLEINE)[name]()
    fein = 8
    gross = n * fein
    a, g = atlas(name, art)

    def bild(scale: float):
        im = np.asarray(mg.render(s, a, g, (wende, 0), size=gross * 3, scale=scale, tilt=True).convert("RGB"), dtype=np.float32)
        voll = np.abs(im - np.array([58, 62, 70])).sum(-1) > 3
        ys, xs = np.nonzero(voll)
        return im, voll, (xs.min(), xs.max() + 1, ys.min(), ys.max() + 1)
    # erst klein zeichnen und messen, dann so groß, dass es mit einem Bildpunkt Rand (für den Umriss) genau hineinpasst
    _, _, (x0, x1, y0, y1) = bild(8.0)
    im, voll, (x0, x1, y0, y1) = bild(8.0 * (n - 2.2) * fein / max(x1 - x0, y1 - y0))
    links, oben = (x0 + x1 - gross) // 2, (y0 + y1 - gross) // 2
    im, voll = im[oben:oben + gross, links:links + gross], voll[oben:oben + gross, links:links + gross]
    out = np.zeros((n, n, 4), np.uint8)
    for y in range(n):
        for x in range(n):
            c = im[y * fein:(y + 1) * fein, x * fein:(x + 1) * fein].reshape(-1, 3)
            m = voll[y * fein:(y + 1) * fein, x * fein:(x + 1) * fein].reshape(-1)
            if m.mean() >= 0.40:
                out[y, x, :3] = np.clip(np.median(c[m], axis=0) * 1.06, 0, 255)
                out[y, x, 3] = 255
    rand = out.copy()
    for y in range(n):
        for x in range(n):
            if out[y, x, 3]:
                continue
            nah = [out[b, a2, :3] for a2, b in ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)) if 0 <= a2 < n and 0 <= b < n and out[b, a2, 3]]
            if nah:
                d = np.mean(np.array(nah, float), axis=0)
                unten = (x > 0 and out[y, x - 1, 3]) or (y > 0 and out[y - 1, x, 3])
                f = 0.24 if unten else 0.36
                rand[y, x, :3] = np.clip(d * f + np.array([4, 2, 10]), 0, 255)
                rand[y, x, 3] = 255
    return Image.fromarray(rand, "RGBA")


# =====================================================================================
# Ausgabe
# =====================================================================================

def java() -> str:
    out = ["package io.github.sirschrolli.kingdomsatwar.datagen;", "", "/**",
           " * Die Teile der neuen Waffen von 2.0 (Rapier, Kampfstab, Blasrohr, Donnerbüchse, Drachenknochen), senkrecht um x = z = 8 gebaut; Aufbau der Zahlen wie in",
           " * {@link ArmoryShapes}.", " *", " * <p>ERZEUGT von tools/kampf_waffen.py – nicht von Hand ändern.", " */", "final class HeroWeaponShapes {", "    private HeroWeaponShapes() {}"]
    for name in FORMEN:
        out += ["", f"    static final float[][] {name.upper()} = {name}();"]
    for name, fn in FORMEN.items():
        out += ["", f"    private static float[][] {name}() {{", "        return new float[][] {"]
        for p in fn().parts:
            vals = [*p.lo, *p.hi, *p.uv, *p.side, *p.cap, 1.0 if p.glow else 0.0, *p.rot, *p.pivot]
            out.append("                {" + ", ".join(mg._f(v) for v in vals) + "},")
        out += ["        };", "    }"]
    out.append("}")
    return "\n".join(out) + "\n"


def alle() -> list[tuple[str, str, str]]:
    """(Name des Gegenstands, Form, Art)"""
    out = [(n, n, "") for n in MALEN]
    return out + [(f"{a}_{n}", n, a) for a in ARTEN for n in KNOCHEN if n in FORMEN]


def kleine() -> list[tuple[str, str, str]]:
    return [(n, n, "") for n in KLEIN] + [(f"{a}_dragon_bone", "dragon_bone", a) for a in ARTEN]


def spannen() -> list[tuple[str, str, str]]:
    """Die gespannten Bögen (nur für die Vorschau; im Spiel nehmen sie das Bild des ruhigen)."""
    return [(f"{a}_{n}", n, a) for a in ARTEN for n in FORMEN if "_pulling" in n]


def vorschau(aus: str, namen: list[str], groesse: int = 440) -> None:
    from PIL import Image
    views = [((0, 0), True), ((-38, 20), True), ((90, 0), False), ((28, -14), False)]
    zeilen = []
    for item, form, art in alle() + spannen() + kleine():
        if item not in namen:
            continue
        a, g = atlas(form, art)
        zeilen.append([mg.render((FORMEN | KLEINE)[form](), a, g, v, size=groesse, scale=groesse / 36.0, tilt=t) for v, t in views])
    sheet = Image.new("RGBA", (groesse * len(views), groesse * len(zeilen)), (40, 40, 40, 255))
    for j, row in enumerate(zeilen):
        for i, t in enumerate(row):
            sheet.paste(t, (i * groesse, j * groesse))
    sheet.convert("RGB").save(aus, quality=90)
    print(sheet.size)


def bilder(aus: str, namen: list[str], f: int = 6, spalten: int = 8) -> None:
    from PIL import Image
    teile = [icon(form, art) for item, form, art in alle() + kleine() if not namen or item in namen]
    zeilen = (len(teile) + spalten - 1) // spalten
    c = 32 * f + 10
    sheet = Image.new("RGBA", (spalten * c + 10, zeilen * c + 10), (139, 139, 139, 255))
    for i, t in enumerate(teile):
        sheet.alpha_composite(t.resize((32 * f, 32 * f), Image.NEAREST), (10 + i % spalten * c, 10 + i // spalten * c))
    sheet.convert("RGB").save(aus, quality=92)
    print(sheet.size)


# =====================================================================================
# Geschosse im Flug (Bilder wie die Pfeile von Minecraft: oben die Seite, darunter das Kreuz von hinten)
# =====================================================================================

def _flug(seite: dict[tuple[int, int], tuple], hinten: dict[tuple[int, int], tuple]):
    from PIL import Image
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    side = Image.new("RGBA", (16, 4), (0, 0, 0, 0))
    for at_, c in seite.items():
        side.putpixel(at_, c)
    img.alpha_composite(side, (0, 0))
    img.alpha_composite(side.transpose(Image.Transpose.FLIP_LEFT_RIGHT), (16, 0))
    for x0 in (0, 5):
        for (x, y), c in hinten.items():
            img.putpixel((x0 + x, 5 + y), c)
    return img


def drachenpfeil(art: str):
    """Schaft aus Bein, die Spitze ein Drachenzahn, in dem es glüht, die Befiederung aus Schuppenleder mit leuchtendem Rand."""
    a = ARTEN[art]
    b, h, l, g = a["bone"], a["horn"], a["leather"], a["glow"]
    s = {}
    for x in range(3, 12):
        s[x, 1], s[x, 2] = _lv(b, 5 if x % 4 else 3), _lv(b, 3 if x % 4 else 2)
    for x, y, c in ((10, 1, _lv(h, 4)), (10, 2, _lv(h, 2)), (11, 0, _lv(h, 3)), (11, 1, _lv(g, 5)), (11, 2, _lv(g, 3)), (11, 3, _lv(h, 2)), (12, 0, _lv(b, 5)), (12, 1, _lv(g, 6)),
                    (12, 2, _lv(g, 4)), (12, 3, _lv(b, 3)), (13, 0, _lv(b, 6)), (13, 1, _lv(g, 5)), (13, 2, _lv(b, 4)), (14, 1, _lv(b, 6)), (14, 2, _lv(b, 5)), (15, 1, _lv(b, 6))):
        s[x, y] = c
    for x in range(0, 6):
        s[x, 0] = _lv(g, 5) if x == 0 or x == 5 else _lv(l, 5)
        s[x, 3] = _lv(g, 4) if x == 0 or x == 5 else _lv(l, 3)
        if x < 4:
            s[x, 1], s[x, 2] = _lv(l, 4), _lv(l, 2)
    back = {(i, i): _lv(g if i in (0, 4) else l, 5) for i in range(5)} | {(4 - i, i): _lv(g if i in (0, 4) else l, 4) for i in range(5)}
    back[2, 2] = _lv(b, 6)
    return _flug(s, back)


def blaspfeil(art: str):
    """Ein Bambussplitter mit einem Büschel Wolle."""
    wolle, spitze = {"blow_dart": (FEATHER["weiss"], STEEL), "poison_dart": (st.ramp("#5aa53c", dark=0.16, light=0.9, cool=190), at.VENOM_GLOW),
                     "sleep_dart": (st.ramp("#7a5cc0", dark=0.16, light=0.9, cool=285), st.ramp("#b48af0", dark=0.3, light=0.97, cool=285))}[art]
    s = {}
    for x in range(8, 13):
        s[x, 1], s[x, 2] = _lv(BAMBOO, 5), _lv(BAMBOO, 3)
    s[13, 1], s[13, 2], s[14, 1], s[15, 1] = _lv(spitze, 5), _lv(spitze, 3), _lv(spitze, 5), _lv(spitze, 6)
    for x in range(4, 8):
        for y in range(4):
            if not (x == 7 and y in (0, 3)):
                s[x, y] = _lv(wolle, 5.6 - y * 0.9 - (x + y) % 2 * 0.6)
    back = {(x, y): _lv(wolle, 5.6 - y * 0.7 - (x + y) % 2 * 0.6) for x in range(5) for y in range(5) if (x, y) not in ((0, 0), (4, 0), (0, 4), (4, 4))}
    return _flug(s, back)


def build(put) -> None:
    """Für tools/generate_textures.py."""
    for art in ARTEN:
        put(f"entity/projectiles/dragon_arrow_{art}", drachenpfeil(art))
    for art in ("blow_dart", "poison_dart", "sleep_dart"):
        put(f"entity/projectiles/{art}", blaspfeil(art))
    for item, form, art in alle():
        a, g = atlas(form, art)
        put("item/" + item, icon(form, art))
        put("item/" + item + "_model", a)
        put("item/" + item + "_model_glow", g)
    for item, form, art in kleine():
        put("item/" + item, icon(form, art))


def main(argv: list[str]) -> None:
    if argv and argv[0] in ("--vorschau", "--bilder"):
        namen = [n for n in (argv[2] if len(argv) > 2 else "").split(",") if n]
        (vorschau if argv[0] == "--vorschau" else bilder)(argv[1], namen)
        return

    def put(path: str, img) -> None:
        img.save(BILDER.parent / (path + ".png"))
    build(put)
    JAVA.write_text(java(), encoding="utf-8")
    print("geschrieben:", len(alle()), "Waffen")


if __name__ == "__main__":
    main(sys.argv[1:])
