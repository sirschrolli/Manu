"""
Was nur die eigenen Soldaten tragen (seit 2.0): Spieß mit Flügeln, Streitkolben, Zimmermannshammer, Werkzeug und Pläne – und ihre Rangzeichen:
Veteran (purpurne Schärpe, Armbinde mit einem Streifen), Elite (goldener Saum, zwei Streifen, Medaille, Schulterstücke), Meister (karmesinrote
Schärpe, drei Streifen, zwei Orden), Legende (elfenbeinweiße Schärpe, Stern, Lorbeerkranz).

Ein drittes, kleines Modell neben Kleiderschrank und Leuten; es hängt am selben Gerüst und macht jede Bewegung mit. Rechnet in einer Minute:
``python3 -m tools.entitygen.rulers.truppen_eigen [BILD.png]``
"""
from __future__ import annotations

import json
import math
import sys
from pathlib import Path

from PIL import Image

from ..geometry import Model
from . import paint as P
from . import truppen_farben as F
from .parts import box, mirror, sbox
from .rig import skeleton
from .truppen import Kit
from .truppen_waffen import _disc, _langets, _leafhead, _spike
from .waffen import octa, wrap

RANKS = ("veteran", "elite", "meister", "legende")
#: wie weit Brust und Rücken reichen: schlank (Wams, Waffenrock, Robe) und breit (Brigantine, Harnisch)
DEPTHS = {"": (-3.02, 2.92), "_w": (-3.98, 3.42)}


def waffen(k: Kit) -> None:
    m = k.m

    # ---- der Spieß der Speerträger: Blatt mit zwei Flügeln, ein Wimpelband darunter
    k.piece("wp_spear")
    b = k.on("weapon_r")
    octa(m, b, -24.0, 13.0, 0.46, "shaft", False)
    wrap(m, b, -3.0, 3.2, 0.62, "grip", "grip_core", 0.75)
    octa(m, b, 12.4, 14.4, 0.62, "steel_part", False)
    octa(m, b, -25.4, -22.8, 0.66, "steel_part", False)
    _langets(m, b, -23.0, -17.0, 0.44)
    for d, s in ((-1, "a"), (1, "b")):                                                          # die Flügel halten den Gegner auf Abstand
        q = k.sub(b, f"wing{s}", (0, -24.0, 0.5 * d), (-24 * d, 0, 0))
        box(m, q, -0.18, 0.18, -0.55, 0.55, *sorted((0.0, 2.3 * d)), "steel_part")
        box(m, q, -0.10, 0.10, -0.34, 0.34, *sorted((2.2 * d, 3.0 * d)), "blade_edge")
    _leafhead(m, b, -25.2, 8.4, 1.25)
    f = k.small(b)
    for i, (r, ln) in enumerate(((10, 5.0), (-14, 3.8))):
        q = k.sub(f, f"r{i}", (0, -21.6, 0.45), (90 - r, 0, 8 - 16 * i))
        box(m, q, -0.07, 0.07, 0, ln, -0.6, 0.6, "ribbon" if i else "ribbon_b")

    # ---- der Streitkolben der Schwerbewaffneten: sechs Flügel um einen Kern
    k.piece("wp_mace")
    b = k.on("weapon_r")
    octa(m, b, -11.6, 4.2, 0.42, "iron", False)
    wrap(m, b, -2.6, 2.8, 0.60, "grip", "grip_core", 0.66)
    for y in (-3.4, -6.4, -9.0):
        octa(m, b, y, y + 0.5, 0.66, "trim_plate", False)
    _disc(m, b + "_p", b, (0, 4.6, 0), 0.95, 0.45, "guard")
    octa(m, b, -16.4, -10.8, 0.86, "steel_part", False)
    for i in range(6):
        q = k.sub(b, f"f{i}", (0, -13.6, 0), (0, 60 * i, 0))
        box(m, q, -0.17, 0.17, -2.3, 2.3, -1.55, -0.5, "blade")
        box(m, q, -0.15, 0.15, -1.5, 1.5, -2.35, -1.5, "blade")
        box(m, q, -0.09, 0.09, -0.8, 0.8, -2.85, -2.3, "blade_edge")
    _spike(m, b, -16.2, 2.6, 0.5)

    # ---- der Hammer des Pioniers: ein Klotz mit Bändern, hinten eine Klaue
    k.piece("wp_hammer")
    b = k.on("weapon_r")
    octa(m, b, -14.0, 4.6, 0.50, "shaft", False)
    wrap(m, b, -2.6, 3.0, 0.66, "grip", "grip_core", 0.7)
    octa(m, b, 4.2, 5.2, 0.72, "steel_part", False)
    box(m, b, -1.25, 1.25, -15.0, -12.3, -2.0, 1.1, "steel_part")
    box(m, b, -1.45, 1.45, -15.2, -12.1, -3.1, -1.9, "iron")
    box(m, b, -1.36, 1.36, -15.1, -12.2, 0.2, 0.7, "trim_plate")
    octa(m, b, -15.9, -14.8, 0.66, "steel_part", False)
    for sx in (-1, 1):
        q = k.sub(b, "claw" + ("r" if sx < 0 else "l"), (0.45 * sx, -13.7, 1.0), (-26, 9 * sx, 0))
        box(m, q, -0.30, 0.30, -0.55, 0.55, 0.0, 1.8, "steel_part")
        box(m, q, -0.22, 0.22, -0.36, 0.30, 1.7, 3.0, "blade_edge")


def werkzeug(k: Kit) -> None:
    m = k.m
    k.piece("k_tools")                                                                          # am Gürtel: Beutel mit Meißel, Zollstock und einem Strick
    b = k.on("hips")
    box(m, b, 2.9, 5.1, -0.6, 3.2, -1.9, 1.3, "satchel")
    box(m, b, 2.8, 5.3, -0.9, 0.9, -2.05, 1.45, "satchel_flap")
    f = k.small(b)
    octa(m, k.sub(f, "chisel", (4.2, -0.9, -0.9), (4, 0, 6)), -2.0, 0.6, 0.30, "shaft", False)
    octa(m, k.sub(f, "chisel2", (4.0, -0.9, 0.3), (-5, 0, 3)), -1.5, 0.6, 0.26, "steel_part", False)
    q = k.sub(b, "coil", (-4.7, 1.6, 0.2), (0, 0, 90))
    for i, r in enumerate((1.55, 1.75, 1.5)):
        octa(m, q, -0.55 + 0.4 * i, -0.2 + 0.4 * i, r, "rope_coil", False)
    k.piece("k_plans")                                                                          # auf dem Rücken: Pläne in einer ledernen Röhre
    b = k.on("chest")
    q = k.sub(b, "tube", (0.6, -3.0, 4.15), (0, 0, 34))
    octa(m, q, -5.4, 4.6, 1.25, "quiver")
    for y in (-5.0, 0.0, 4.0):
        octa(m, q, y, y + 0.6, 1.42, "strap_plain", False)
    for i, (x, z, h) in enumerate(((0.3, 0.2, 1.9), (-0.45, -0.25, 1.3))):
        octa(m, k.sub(q, f"p{i}", (x, -5.2, z), (3 - 6 * i, 0, 4)), -h, 0.4, 0.5, "paper")


def _schaerpe(k: Kit, b: str, n: int, depth) -> None:
    """Die Schärpe von der rechten Schulter zur linken Hüfte, vorn und hinten, mit einer Schleife an der Hüfte."""
    m = k.m
    front, back = depth
    cloth = f"sash{n}"
    q = k.sub(b, "sash", (0.15, -3.1, 0.0), (0, 0, 43))
    box(m, q, -5.35, 5.2, -0.95, 0.95, front, back, cloth)
    box(m, q, -4.6, -3.2, -1.05, 1.05, front - 0.14, back + 0.12, cloth)                       # eine Falte an der Schulter
    box(m, q, 2.6, 3.7, -1.04, 1.04, front - 0.12, back + 0.10, cloth)


def _orden(k: Kit, b: str, x: float, y: float, z: float, big: bool, stone: str) -> None:
    """Ein Orden am Band."""
    m = k.m
    q = k.sub(b, f"medal{abs(int(x * 10))}", (x, y, z))
    box(m, q, -0.55, 0.55, 0.0, 1.5, -0.14, 0.18, "ribbon_b")
    r = k.sub(q, "disc", (0, 2.1, -0.12), (-90, 0, 0))
    octa(m, r, -0.16, 0.34, 1.05 if big else 0.82, "medal")
    octa(m, r, 0.28, 0.55, 0.46, stone, False)


#: die Orden für Heldentaten (Reihenfolge wie in war/honour/Deed.java): wo sie an der Kette hängen und welche Farbe ihr Schmelz hat
ORDEN = {"crown": (0.0, -3.35, "blood"), "shield": (1.95, -4.6, "field"), "bear": (3.2, -6.35, "wood"), "swords": (-1.95, -4.6, "pearl"), "tower": (-3.2, -6.35, "herb")}


def orden(k: Kit) -> None:
    """Die goldene Ordenskette über der Brust, und je Heldentat ein Medaillon daran."""
    m = k.m
    linie = lambda t: (3.75 * t, -4.45 - 3.3 * abs(t) ** 1.55)                                    # noqa: E731  (t von −1 rechts bis 1 links)
    for tag, depth in DEPTHS.items():
        z = depth[0] - 0.36
        k.piece(f"o_chain{tag}")
        b = k.on("chest")
        n = 21
        for i in range(n):
            t = -1.0 + 2.0 * i / (n - 1)
            x, y = linie(t)
            x1, y1 = linie(min(1.0, t + 0.04))
            x0, y0 = linie(max(-1.0, t - 0.04))
            q = k.sub(b, f"g{i}", (x, y, z), (0, 0, math.degrees(math.atan2(y1 - y0, x1 - x0))))
            gross = i % 2 == 0
            box(m, q, *((-0.30, 0.30, -0.36, 0.36, -0.20, 0.20) if gross else (-0.24, 0.24, -0.16, 0.16, -0.13, 0.13)), "medal")
        for s in (-1, 1):                                                                          # über die Schultern nach hinten
            x, y = linie(float(s))
            for i, (yy, zz, r) in enumerate(((y - 0.55, z + 0.5, 50), (y - 0.95, z + 1.35, 84), (y - 1.0, z + 2.3, 90), (y - 1.0, z + 3.2, 90))):
                q = k.sub(b, f"h{'l' if s > 0 else 'r'}{i}", (x - 0.15 * s, yy, zz), (r, 0, 0))
                box(m, q, -0.30, 0.30, -0.36, 0.36, -0.18, 0.18, "medal")
        for name, (x, y, _) in ORDEN.items():
            k.piece(f"o_{name}{tag}")
            b = k.on("chest")
            mitte = name == "crown"
            r = 1.22 if mitte else 1.02
            q = k.sub(b, "m", (x, y, z - 0.06))
            box(m, q, -0.16, 0.16, -r - 0.55, -r + 0.25, -0.10, 0.10, "medal")                     # die Öse
            d = k.sub(q, "disc", (0, 0, 0), (-90, 0, 0))
            octa(m, d, -0.22, 0.24, r, "medal")
            octa(m, d, 0.18, 0.36, r - 0.28, f"enamel_{name}", False)
            f = k.sub(q, "bild", (0, 0, -0.36))
            if name == "crown":
                box(m, f, -0.55, 0.55, 0.12, 0.42, -0.10, 0.06, "medal")
                for j, h in ((-0.42, 0.52), (0.0, 0.66), (0.42, 0.52)):
                    box(m, f, j - 0.13, j + 0.13, 0.15 - h, 0.15, -0.10, 0.06, "medal")
            elif name == "shield":
                box(m, f, -0.36, 0.36, -0.42, 0.10, -0.10, 0.06, "medal")
                box(m, f, -0.24, 0.24, 0.08, 0.32, -0.10, 0.06, "medal")
                box(m, f, -0.11, 0.11, 0.30, 0.48, -0.10, 0.06, "medal")
            elif name == "bear":                                                                   # eine Tatze
                box(m, f, -0.28, 0.28, 0.00, 0.40, -0.10, 0.06, "medal")
                for j, h in ((-0.40, -0.16), (-0.14, -0.36), (0.14, -0.36), (0.40, -0.16)):
                    box(m, f, j - 0.10, j + 0.10, h - 0.10, h + 0.14, -0.10, 0.06, "medal")
            elif name == "swords":                                                                 # zwei Klingen
                for s in (-1, 1):
                    w = k.sub(f, f"k{s + 1}", (0, 0, -0.02 * s), (0, 0, 42 * s))
                    box(m, w, -0.07, 0.07, -0.58, 0.34, -0.07, 0.05, "iron")
                    box(m, w, -0.20, 0.20, 0.28, 0.40, -0.09, 0.06, "medal")
                    box(m, w, -0.07, 0.07, 0.38, 0.58, -0.08, 0.06, "medal")
            else:                                                                                  # ein Turm
                box(m, f, -0.24, 0.24, -0.22, 0.48, -0.10, 0.06, "medal")
                box(m, f, -0.36, 0.36, -0.34, -0.18, -0.11, 0.06, "medal")
                for j in (-0.27, 0.0, 0.27):
                    box(m, f, j - 0.09, j + 0.09, -0.52, -0.32, -0.11, 0.06, "medal")


def rang(k: Kit) -> None:
    m = k.m
    for n, name in enumerate(RANKS, 1):
        for tag, depth in DEPTHS.items():
            k.piece(f"r_{name}{tag}")
            b = k.on("chest")
            _schaerpe(k, b, n, depth)
            z = depth[0] - 0.14
            if n > 1:                                                                          # die Ehrenzeichen des Rangs: nur, solange er keine Ordenskette trägt
                k.piece(f"r_{name}_sign{tag}")
                b = k.on("chest")
            if n == 2:
                _orden(k, b, 2.35, -5.6, z, False, "gem")
            elif n == 3:
                _orden(k, b, 1.75, -5.7, z, True, "gem")
                _orden(k, b, 3.35, -5.3, z, False, "wax")
            elif n == 4:                                                                       # der Stern: acht Strahlen um einen Stein
                q = k.sub(b, "star", (2.3, -3.9, z))
                for i in range(8):
                    r = k.sub(q, f"s{i}", (0, 0, 0), (0, 0, 45 * i))
                    long = i % 2 == 0
                    box(m, r, -0.34, 0.34, -1.5 if long else -1.05, 0.0, -0.20 if long else -0.12, 0.16, "medal")
                    box(m, r, -0.16, 0.16, -2.1 if long else -1.5, -1.0, -0.14 if long else -0.08, 0.10, "medal")
                octa(m, k.sub(q, "c", (0, 0, -0.2), (90, 0, 0)), -0.1, 0.38, 0.72, "medal")
                octa(m, k.sub(q, "c2", (0, 0, -0.5), (90, 0, 0)), -0.1, 0.26, 0.42, "gem", False)
        k.piece(f"r_{name}_arm")                                                               # die Armbinde am linken Oberarm, mit Streifen
        b = k.on("arm_l")
        box(m, b, -2.62, 2.62, 0.5, 3.1, -2.62, 2.62, f"sash{n}")
        for i in range(min(n, 3)):
            y = 1.8 + (i - (min(n, 3) - 1) / 2) * 0.72
            box(m, b, -2.74, 2.74, y - 0.17, y + 0.17, -2.74, 2.74, "stripe1" if n == 1 else "medal")
        q = k.sub(k.small(b), "knot", (2.75, 1.8, 0.4), (0, 0, -10))
        box(m, q, -0.1, 0.55, -0.55, 0.55, -0.6, 0.6, f"sash{n}")
        box(m, q, 0.1, 0.42, 0.4, 2.9, -0.75, 0.05, f"sash{n}")
        box(m, q, 0.0, 0.32, 0.4, 2.3, 0.1, 0.8, f"sash{n}")
    k.piece("r_shoulders")                                                                      # Schulterstücke (ab Elite)
    for s, sx in (("r", -1), ("l", 1)):
        b = k.on(f"shoulder_{s}")
        q = k.sub(b, "plate", (0.5 * sx, -2.9, 0), (0, 0, 10 * sx))
        sbox(m, q, sx, -1.9, 2.5, -0.42, 0.3, -1.9, 1.9, "medal")
        sbox(m, q, sx, -1.5, 2.1, -0.62, -0.3, -1.4, 1.4, "epaulette")
        for i, (x0, x1, y0, y1, z) in enumerate(((1.3, 3.0, 0.1, 1.3, 1.75), (1.9, 3.1, 1.2, 2.3, 1.55))):                      # zwei Lamellen darunter
            sbox(m, q, sx, x0, x1, y0, y1, -z, z, "medal" if i == 0 else "epaulette")
    k.piece("r_laurel")                                                                         # der Lorbeerkranz einer Legende
    b = k.on("head")
    for s, sx in (("r", -1), ("l", 1)):
        for i in range(9):
            a = math.radians(14 + i * 18.5)
            x, z = math.sin(a) * 4.85, math.cos(a) * 4.95
            q = k.sub(b, f"{s}{i}", (x * sx, -6.9 - 0.5 * math.cos(a), z), (0, math.degrees(a) * sx, 0))
            leaf = k.sub(q, "a", (0, 0, 0), (0, 0, (58 if i % 2 else 96) * -sx))
            box(m, leaf, -0.52, 0.52, -1.5, 0.35, -0.16, 0.16, "leaf")
            box(m, leaf, -0.28, 0.28, -2.0, -1.4, -0.12, 0.12, "leaf")
        for i in range(12):
            a = math.radians(8 + i * 14)
            q = k.sub(b, f"t{s}{i}", (math.sin(a) * 4.72 * sx, -6.9 - 0.5 * math.cos(a), math.cos(a) * 4.82), (0, (math.degrees(a) + 90) * sx, 0))
            box(m, q, -0.20, 0.20, -0.2, 0.2, -0.75, 0.75, "twig")


def materials() -> dict:
    out = F.materials()
    hem = lambda key, v: (("tb", 0.5, key, v),)  # noqa: E731
    out.update({
        # (in diesem Modell ist „cloth“ immer Purpur, „white“ Elfenbein)
        "sash1": P.cloth("cloth", 0.48, 0.20, 1.1, hem=hem("steel", 0.64)), "sash2": P.cloth("cloth", 0.50, 0.20, 1.1, hem=hem("trim", 0.62)),
        "sash3": P.cloth("blood", 0.50, 0.20, 1.1, hem=hem("trim", 0.62)), "sash4": P.cloth("white", 0.66, 0.16, 1.1, hem=hem("trim", 0.62)),
        "stripe1": P.plate("steel", None, 0.66, rnd=0.1, worn=0.2), "medal": P.plate("trim", None, 0.58, rnd=0.16, worn=0.35), "epaulette": P.cloth("field", 0.50, 0.10, 1.6, hem=(("lrtb", 0.5, "trim", 0.6),)),
        **{f"enamel_{name}": P.plate(farbe, None, 0.62 if farbe == "pearl" else 0.70, rnd=0.20, worn=0.0) for name, (_, _, farbe) in ORDEN.items()},
        "leaf": P.feathers("trim", None, 0.60, row=1.4, width=0.9), "twig": P.plate("trim", None, 0.42, rnd=0.1, worn=0.3),
        "ribbon": P.cloth("charge", 0.52, 0.18, 0.9), "ribbon_b": P.cloth("field", 0.52, 0.16, 0.9), "rope_coil": F.rope, "strap_plain": P.leather("hide", 0.36, stitch="tb"),
    })
    return out


#: Soldat → feste Stücke, Auswahl (je Zeile eines), Kampfart (Bewegungen)
ROLES = {
    "swordsman": dict(wear=("t_gamb", "b_belt", "s_coat", "a_quilt", "g_glove", "wp_sword", "k_sheath"), pick=(("h_nasal", "h_kettle", "h_nasal", "h_coif"), ("l_knee", "l_hose"), ("p_cap", "p_cloth")), moves="sword"),
    "archer": dict(wear=("t_jerkin", "b_belt", "s_strips", "a_shirt", "l_hose", "n_hands", "wp_bow", "k_quiver"), pick=(("h_hood", "h_hood", "h_coif", ""), ("", "x_feather")), moves="bow"),
    "knight": dict(wear=("t_plate", "b_belt", "s_plate", "a_plate", "l_plate", "p_plate", "g_steel", "wp_sword", "wp_shield", "k_sheath", "c_half"), pick=(("h_hound", "h_sallet"), ("x_plume", "")), moves="sword"),
    "captain": dict(wear=("t_plate", "b_sash", "s_plate", "a_plate", "l_plate", "p_plate", "g_steel", "h_captain", "x_plume", "c_cape", "wp_longsword", "e_chain", "k_horn"), pick=(), moves="long"),
    "spearman": dict(wear=("t_brig", "b_belt", "s_coat", "a_quilt", "l_knee", "g_glove", "wp_spear"), pick=(("h_kettle", "h_morion", "h_nasal"), ("p_cap", "p_cloth")), moves="pike"),
    "crossbowman": dict(wear=("t_brig", "b_belt", "s_mail", "a_mail", "l_knee", "g_glove", "wp_crossbow", "k_bolts"), pick=(("h_kettle", "h_morion", "h_coif"),), moves="xbow"),
    "shieldbearer": dict(wear=("t_brig", "b_wide", "s_mail", "a_mail", "l_plate", "p_plate", "g_steel", "wp_sword", "wp_shield", "k_sheath"), pick=(("h_sallet", "h_nasal", "h_sallet"),), moves="sword"),
    "man_at_arms": dict(wear=("t_plate", "b_wide", "s_plate", "a_plate", "l_plate", "p_plate", "g_steel", "wp_mace"), pick=(("h_guard", "h_hound"),), moves="sword"),
    "lancer": dict(wear=("t_plate", "b_belt", "s_mail", "a_plate", "l_plate", "p_plate", "g_steel", "h_sallet", "x_plume", "c_half", "wp_lance"), pick=(), moves="rider"),
    "engineer": dict(wear=("t_jerkin", "t_apron", "b_belt", "s_apron", "s_strips", "a_shirt", "l_hose", "g_glove", "wp_hammer", "k_tools", "k_plans"), pick=(("h_coif", "", "h_coif"),), moves="sword"),
    "field_surgeon": dict(wear=("t_robe", "b_rope", "s_robe", "a_robe", "l_robe", "n_hands", "h_coif", "k_bag", "wp_remedy"), pick=(), moves="heal"),
}
#: über diesen Wämsern liegt die Schärpe weiter außen
WIDE = ("t_brig", "t_plate", "t_scale")


def dress(role: str, number: int = 0, rank: int = 0, medals: tuple = ()) -> list[str]:
    """Was einer trägt (so rechnet auch TroopLook.java)."""
    r = ROLES[role]
    wear = list(r["wear"]) + [row[number % len(row)] for row in r["pick"] if row[number % len(row)]]
    wide = "_w" if any(w in WIDE for w in wear) else ""
    if medals:
        wear = [w for w in wear if w not in ("e_chain",)] + ["o_chain" + wide] + [f"o_{name}{wide}" for name in medals]
    if rank > 0:
        name = RANKS[rank - 1]
        wear = [w for w in wear if w not in ("e_chain",)]
        wear += [f"r_{name}" + wide, f"r_{name}_arm"] + ([f"r_{name}_sign{wide}"] if rank > 1 and not medals else [])
        if rank > 1:
            if "p_plate" in wear:
                wear[wear.index("p_plate")] = "p_gold"
            else:
                wear = [w for w in wear if w not in ("p_cap", "p_cloth")] + ["r_shoulders"]
        if rank > 3:
            wear = [w for w in wear if w != "c_half"] + ["r_laurel"] + ([] if "c_cape" in wear else ["c_cape"])
    return wear


def build() -> tuple[Model, Kit]:
    m = Model("own", 256, 128)
    m.tex_res = 2
    skeleton(m)
    k = Kit(m)
    waffen(k)
    werkzeug(k)
    rang(k)
    orden(k)
    return m, k


def run(textures: Path, resources: Path) -> None:
    from .truppen_export import geometry
    m, k = build()
    m.pack()
    m.resolve_coplanar()
    target = resources / "assets/kingdomsatwar/troop"
    (target / "own.geo").write_bytes(geometry(m))
    (target / "own.json").write_text(json.dumps({"own": k.pieces, "fine": k.fine, "ranks": list(RANKS), "wide": list(WIDE),
                                                   "roles": {r: {"wear": list(d["wear"]), "pick": [list(x) for x in d["pick"]], "moves": d["moves"]} for r, d in ROLES.items()}}, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    sets = [[p] for p in k.pieces]
    pair = F.coded(m, materials(), F.shadows(k, sets, F.HELD))
    for part, img in zip("ab", pair):
        img.save(textures / "troop" / f"own_{part}.png", optimize=True)
    print(f"Eigene Truppen: {len(m.all_cubes())} Quader, {len(k.pieces)} Stücke")


if __name__ == "__main__":
    root = Path(__file__).resolve().parents[3] / "src/main/resources"
    run(root / "assets/kingdomsatwar/textures/entity", root)
