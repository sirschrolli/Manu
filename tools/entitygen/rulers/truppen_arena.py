"""
Die Kämpfer der Großen Arena (seit 2.0): neun mit Namen, jeder mit eigener Kluft und eigener Waffe – der Bäcker mit dem Brotschieber, der Kesselflicker unter seinem Kessel, die Fischerin mit Netz und
Dreizack, der Fuchs, der Eber mit dem Baumhammer, die Nordfrau, der Spießer mit dem Federturm, der Fechtmeister und zuletzt der Löwe. Dazu der Arenameister mit seinem Lorbeerstab.

Hier steht nur, was es im Kleiderschrank der Truppen (``truppen.py``) noch nicht gibt.

    PYTHONDONTWRITEBYTECODE=1 python3 -m tools.entitygen.rulers.truppen_arena      schreibt troop/arena.geo, arena.json und die beiden Texturen
"""
from __future__ import annotations

import json
import math
from pathlib import Path

from ..geometry import Model
from . import paint as P
from . import truppen_farben as F
from .paint import tone
from .parts import box, mirror, sbox
from .rig import skeleton
from .truppen import Kit, _coif
from .truppen_waffen import _disc, _leafhead, _spike
from .waffen import octa, wrap


# =============================================================================================
# Waffen
# =============================================================================================

def waffen(k: Kit) -> None:
    m = k.m

    # ---- der Brotschieber: ein langer Stiel, vorn ein breites, angekohltes Brett mit Eisenkante; darauf klebt noch ein Laib
    k.piece("wp_schieber")
    b = k.on("weapon_r")
    octa(m, b, -21.5, 13.5, 0.52, "holz_hell", False)
    wrap(m, b, -3.0, 3.0, 0.66, "leinen", "holz_hell", 0.9)
    octa(m, b, 12.9, 14.4, 0.72, "holz_hell", False)
    for i, (y0, y1, h) in enumerate(((-22.4, -20.6, 1.5), (-24.4, -22.2, 2.9), (-31.6, -24.2, 3.9), (-33.2, -31.4, 3.5), (-34.2, -33.0, 2.7))):
        box(m, b, -0.34 - 0.006 * (i % 2), 0.34 + 0.006 * (i % 2), y0, y1, -h, h, "brett")
    box(m, b, -0.42, 0.42, -34.6, -34.0, -2.9, 2.9, "eisen")
    for s in (-1, 1):
        box(m, b, -0.42, 0.42, -33.6, -33.0, *sorted((2.6 * s, 3.8 * s)), "eisen")
    for z in (-1.6, 0.0, 1.6):
        box(m, b, -0.44, 0.44, -23.0, -22.5, z - 0.22, z + 0.22, "eisen")
    q = k.sub(b, "laib", (0.3, -28.2, 0.2), (8, 0, 0))
    for r, t in ((2.7, 0.9), (2.3, 1.5), (1.5, 1.9)):
        box(m, q, 0.0, t, -r, r, -r * 0.86, r * 0.86, "brot")
        box(m, q, 0.0, t - 0.06, -r * 0.8, r * 0.8, -r * 1.06, r * 1.06, "brot")
    for z in (-1.0, 0.0, 1.0):
        p = k.sub(q, f"k{int(z * 10)}".replace("-", "m"), (1.86, 0, z), (24, 0, 0))
        box(m, p, -0.1, 0.12, -1.3, 1.3, -0.18, 0.18, "brot_kruste")

    # ---- die große Schöpfkelle: Eisenstiel mit Haken, vorn eine schwere Kupferschale
    k.piece("wp_kelle")
    b = k.on("weapon_r")
    octa(m, b, -12.4, 3.6, 0.46, "eisen", False)
    wrap(m, b, -2.3, 2.3, 0.66, "grip", "grip_core", 0.72)
    q = k.sub(b, "haken", (0, 3.6, 0), (0, 0, 0))
    box(m, q, -0.36, 0.36, -0.2, 0.6, -1.9, 0.4, "eisen")
    box(m, q, -0.36, 0.36, -1.5, 0.5, -2.3, -1.6, "eisen")
    q = k.sub(b, "schale", (0, -12.2, 0), (-16, 0, 0))
    for y0, y1, r in ((-5.9, -5.1, 1.9), (-5.3, -3.9, 2.7), (-4.0, -1.6, 3.1), (-1.7, -0.4, 2.6), (-0.6, 0.2, 1.6)):
        octa(m, q, y0, y1, r, "kupfer")
    octa(m, q, -3.1, -2.4, 3.35, "eisen")
    for a in range(6):                                                                          # Nieten ringsum: So eine Kelle tut weh
        p = k.sub(q, f"n{a}", (0, -2.75, 0), (0, 60 * a, 0))
        box(m, p, -0.3, 0.3, -0.3, 0.3, 3.0, 3.75, "eisen")

    # ---- der Topfdeckel als Schild: rund, gehämmert, in der Mitte der Knauf
    k.piece("wp_deckel")
    b = k.on("weapon_l")
    box(m, b, -2.0, 2.0, -0.34, 0.34, -0.34, 0.34, "grip")
    mirror(lambda s, sx: sbox(m, b, sx, 1.7, 2.3, -0.6, 0.6, -2.7, 0.3, "eisen"))
    q = k.sub(b, "rund", (0, -0.5, -2.9), (90, 0, 0))
    octa(m, q, -0.35, 0.35, 6.4, "kupfer")
    octa(m, q, -0.62, 0.50, 5.1, "kupfer")
    octa(m, q, 0.3, 0.75, 3.4, "kupfer")
    octa(m, q, 0.6, 1.7, 0.95, "holz_dunkel")
    octa(m, q, 1.5, 2.3, 1.45, "holz_dunkel")
    for a in range(8):
        p = k.sub(q, f"r{a}", (0, 0, 0), (0, 45 * a, 0))
        box(m, p, -2.68, 2.68, -0.52, 0.55, 5.65, 6.35, "eisen")
        box(m, p, -0.3, 0.3, 0.3, 0.8, 4.5, 5.1, "eisen")

    # ---- der Dreizack der Fischerin: drei Zinken mit Widerhaken, am Schaft ein Seil
    k.piece("wp_dreizack")
    b = k.on("weapon_r")
    octa(m, b, -33.5, 15.0, 0.46, "holz_grau", False)
    wrap(m, b, -3.0, 3.0, 0.62, "seil", "holz_grau", 0.8)
    wrap(m, b, -33.0, -29.4, 0.66, "seil", "holz_grau", 0.7)
    octa(m, b, 14.3, 15.9, 0.66, "bronze", False)
    octa(m, b, -35.0, -33.0, 0.72, "bronze", False)
    box(m, b, -0.34, 0.34, -36.0, -34.8, -3.5, 3.5, "bronze")
    _zinke(k, b, "m", 0.0, -35.6, 8.6)
    for s, n in ((-1, "v"), (1, "h")):
        box(m, b, -0.3, 0.3, -37.8, -35.2, *sorted((2.8 * s, 3.5 * s)), "bronze")
        _zinke(k, b, n, 3.15 * s, -37.4, 5.8)
    f = k.small(b)
    q = k.sub(f, "quaste", (0, -29.0, 0.5), (160, 0, 0))
    box(m, q, -0.14, 0.14, -3.6, 0.0, -0.14, 0.14, "seil")
    box(m, q, -0.34, 0.34, -5.0, -3.5, -0.34, 0.34, "kork")

    # ---- ihr Wurfnetz: nur zu sehen, solange sie es über dem Kopf schwingt
    k.piece("wp_wurfnetz")
    b = k.on("weapon_l")
    for i in range(3):
        q = k.sub(b, f"n{i}", (0, 0.6, 0), (16, 60 * i, 8))
        box(m, q, -2.4, 2.4, -1.0, 2.2, -0.16, 0.16, "netz")
        box(m, q, -3.6, 3.6, 1.8, 7.4, -0.2, 0.2, "netz")
        for x in (-3.2, 0.0, 3.2):
            box(m, q, x - 0.45, x + 0.45, 7.0, 8.0, -0.45, 0.45, "kork")

    # ---- der Baumhammer: ein halber Eichenstamm in Eisenbändern auf einem dicken Ast
    k.piece("wp_baumhammer")
    b = k.on("weapon_r")
    octa(m, b, -20.0, 10.0, 0.62, "holz_dunkel", False)
    wrap(m, b, -2.6, 7.4, 0.80, "grip", "grip_core", 0.9)
    octa(m, b, 9.6, 11.2, 0.95, "eisen", False)
    q = k.sub(b, "stamm", (0, -21.5, 0), (90, 0, 0))
    octa(m, q, -6.4, 6.4, 3.5, "rinde")
    for y in (-6.7, 6.4):
        octa(m, q, y, y + 0.3, 3.1, "jahresring")
    for y in (-5.4, 4.0):
        octa(m, q, y, y + 1.4, 3.85, "eisen")
        for a in range(8):
            p = k.sub(q, f"n{int(y)}_{a}".replace("-", "m"), (0, y + 0.7, 0), (0, 45 * a + 22.5, 0))
            box(m, p, -0.38, 0.38, -0.38, 0.38, 3.4, 4.25, "eisen")
    octa(m, b, -25.4, -24.6, 1.3, "eisen", False)
    p = k.sub(q, "ast", (1.6, 1.8, 2.9), (-50, 0, 20))                                            # ein Aststummel, an dem noch Blätter hängen
    box(m, p, -0.5, 0.5, -2.2, 0.0, -0.5, 0.5, "rinde")
    box(m, p, -0.9, 0.9, -3.4, -2.0, -0.12, 0.12, "laub")
    box(m, p, -0.12, 0.12, -3.0, -1.8, -0.9, 0.9, "laub")

    # ---- der Stab des Arenameisters: oben ein vergoldeter Lorbeerkranz mit rotem Band
    k.piece("wp_lorbeerstab")
    b = k.on("weapon_r")
    octa(m, b, -23.0, 15.0, 0.50, "holz_rot", False)
    wrap(m, b, -2.6, 2.6, 0.64, "gold_schnur", "holz_rot", 0.8)
    for y in (-15.0, -23.4, 9.0):
        octa(m, b, y, y + 0.8, 0.80, "gold")
    octa(m, b, 14.5, 16.0, 0.72, "gold", False)
    for s in (-1, 1):
        for i in range(8):
            a = 0.25 + 2.35 * i / 7
            q = k.sub(b, f"b{'v' if s < 0 else 'h'}{i}", (0, -27.2 + 3.3 * math.cos(a), s * 3.3 * math.sin(a)), (-s * (math.degrees(a) + 62), 0, 0))
            box(m, q, -0.3, 0.3, -1.9, 0.3, -0.62, 0.62, "gold")
            q = k.sub(b, f"c{'v' if s < 0 else 'h'}{i}", (0, -27.2 + 3.3 * math.cos(a), s * 3.3 * math.sin(a)), (-s * (math.degrees(a) + 118), 0, 0))
            box(m, q, -0.26, 0.26, -1.6, 0.3, -0.5, 0.5, "gold")
    for s in (-1, 1):
        q = k.sub(b, f"band{'v' if s < 0 else 'h'}", (0, -23.2, 0.4 * s), (s * 24, 0, 0))
        box(m, q, -0.12, 0.12, 0, 5.6, -0.5, 0.5, "band_rot")


def _zinke(k: Kit, b: str, name: str, z: float, y: float, ln: float) -> None:
    m = k.m
    q = k.sub(b, name, (0, y, z))
    box(m, q, -0.26, 0.26, -ln, 0.0, -0.36, 0.36, "bronze")
    _leafhead(m, q, -ln + 1.4, 3.4, 0.85)
    for s in (-1, 1):
        p = k.sub(q, "w" + ("v" if s < 0 else "h"), (0, -ln + 1.2, 0.3 * s), (s * 32, 0, 0))
        box(m, p, -0.16, 0.16, 0.0, 1.5, -0.2, 0.2, "bronze")


# =============================================================================================
# Köpfe
# =============================================================================================

def koepfe(k: Kit) -> None:
    m = k.m

    # ---- die Mütze des Bäckers: weiß, weich, schief, voller Mehl
    k.piece("h_kappe")
    b = k.on("head", pivot=(0, -6.9, 0), rotation=(-7, 0, -8))
    box(m, b, -3.95, 3.95, -0.9, 0.7, -3.95, 3.95, "mehlband")
    box(m, b, -4.5, 4.5, -2.9, -0.7, -4.4, 4.6, "mehltuch")
    box(m, b, -5.0, 5.0, -2.5, -1.1, -3.5, 3.8, "mehltuch")
    box(m, b, -3.7, 3.9, -3.9, -2.7, -3.4, 4.0, "mehltuch")
    q = k.sub(b, "zipfel", (-3.6, -2.8, 1.4), (0, 0, -34))
    box(m, q, -2.6, 0.8, -1.0, 1.0, -2.2, 2.2, "mehltuch")
    box(m, q, -3.6, -2.3, -0.6, 0.9, -1.5, 1.5, "mehltuch")

    # ---- der Kessel auf dem Kopf: Kupfer, oben verrußt, drei Füße ragen in die Höhe, der Henkel unterm Kinn
    k.piece("h_kessel")
    b = k.on("head", pivot=(0, -4.8, 0), rotation=(5, 0, 4))
    for y0, y1, r in ((-0.9, 0.0, 4.9), (-3.6, -0.8, 4.35), (-4.9, -3.4, 4.05), (-5.8, -4.7, 3.3)):
        box(m, b, -r, r, y0, y1, -r, r, "kupfer" if y0 > -3.5 else "russ")
        box(m, b, -r - 0.34, r + 0.34, y0 + 0.03, y1 - 0.03, -r * 0.62, r * 0.62, "kupfer" if y0 > -3.5 else "russ")
        box(m, b, -r * 0.62, r * 0.62, y0 + 0.05, y1 - 0.05, -r - 0.34, r + 0.34, "kupfer" if y0 > -3.5 else "russ")
    for i, (x, z) in enumerate(((0.0, -2.3), (-2.0, 1.6), (2.0, 1.6))):
        q = k.sub(b, f"fuss{i}", (x, -5.5, z), (z * 5, 0, x * -7))
        box(m, q, -0.5, 0.5, -2.1, 0.2, -0.5, 0.5, "russ")
        box(m, q, -0.68, 0.68, -2.5, -1.9, -0.68, 0.68, "russ")
    mirror(lambda s, sx: (sbox(m, b, sx, 4.5, 5.5, -1.7, -0.3, -0.7, 0.7, "eisen"), m.bone(f"{b}_h{s}", b, pivot=(5.0 * sx, -0.6, 0.0), rotation=(4, 0, 9 * sx)),
                          box(m, f"{b}_h{s}", -0.3, 0.3, 0, 5.2, -0.3, 0.3, "eisen"), m.bone(f"{b}_i{s}", b, pivot=(4.2 * sx, 4.4, 0.35), rotation=(0, 0, 58 * sx)),
                          box(m, f"{b}_i{s}", -0.3, 0.3, 0, 3.2, -0.3, 0.3, "eisen")))
    box(m, b, -1.8, 1.8, 5.8, 6.5, 0.05, 0.65, "eisen")
    q = k.sub(b, "beule", (2.4, -2.4, -4.2), (0, 12, 10))
    box(m, q, -1.2, 1.2, -1.0, 1.0, -0.5, 0.3, "kupfer_beule")

    # ---- das Kopftuch der Fischerin, hinten geknotet, daran Haken und Schwimmer
    k.piece("h_fischertuch")
    b = k.on("head")
    box(m, b, -3.72, 3.72, -8.2, -5.9, -3.75, 3.85, "tuch")
    box(m, b, -3.0, 3.0, -8.9, -8.0, -2.9, 3.2, "tuch")
    box(m, b, -3.9, 3.9, -6.7, -5.5, -3.95, 3.95, "tuch_rand")
    mirror(lambda s, sx: sbox(m, b, sx, 3.15, 3.8, -5.7, -4.2, 0.6, 3.9, "tuch"))
    box(m, b, -3.6, 3.6, -5.7, -2.2, 3.0, 3.95, "tuch")
    q = k.sub(b, "knoten", (0, -4.2, 4.0), (0, 0, 45))
    box(m, q, -0.95, 0.95, -0.95, 0.95, -0.4, 0.9, "tuch_rand")
    for s in (-1, 1):
        q = k.sub(b, f"ende{'l' if s > 0 else 'r'}", (0.5 * s, -3.9, 4.5), (22, 0, -18 * s))
        box(m, q, -0.85, 0.85, 0.0, 5.2, -0.16, 0.16, "tuch")
    f = k.small(b)
    for i, (x, y) in enumerate(((-3.0, -6.1), (-1.6, -6.2), (2.4, -6.1))):
        q = k.sub(f, f"h{i}", (x, y, -4.05), (0, 0, 20 - 14 * i))
        box(m, q, -0.14, 0.14, -0.2, 1.5, -0.14, 0.1, "eisen")
        box(m, q, -0.14, 0.7, 1.2, 1.5, -0.14, 0.1, "eisen")
    octa(m, k.sub(f, "kork", (3.95, -6.1, -1.4), (0, 0, 90)), -0.4, 0.5, 0.8, "kork", False)

    # ---- die Fuchshaube: das Fell über Kopf und Nacken, vorn die Schnauze über der Stirn, zwei spitze Ohren
    k.piece("h_fuchs")
    b = k.on("head")
    box(m, b, -4.0, 4.0, -8.7, -6.4, -3.7, 4.1, "fuchs")
    box(m, b, -3.2, 3.2, -9.5, -8.5, -3.2, 3.3, "fuchs")
    mirror(lambda s, sx: (sbox(m, b, sx, 3.15, 4.3, -7.6, 0.3, -2.6, 4.2, "fuchs"), sbox(m, b, sx, 2.9, 4.0, -6.6, -2.2, -3.9, -2.4, "fuchs"),
                          sbox(m, b, sx, 2.75, 3.95, -2.9, 0.9, -3.8, -2.0, "fuchs_weiss")))
    box(m, b, -4.0, 4.0, -7.6, 0.6, 3.0, 4.5, "fuchs")
    q = k.sub(b, "schnauze", (0, -7.5, -3.3), (9, 0, 0))
    box(m, q, -2.7, 2.7, -1.5, 0.9, -1.7, 0.5, "fuchs")
    box(m, q, -1.7, 1.7, -0.9, 0.9, -4.1, -1.5, "fuchs")
    box(m, q, -1.2, 1.2, -0.55, 0.8, -5.7, -3.9, "fuchs")
    box(m, q, -1.5, 1.5, 0.5, 1.15, -5.3, -1.0, "fuchs_weiss")
    box(m, q, -0.62, 0.62, -0.95, 0.1, -6.3, -5.5, "nase")
    mirror(lambda s, sx: (sbox(m, q, sx, 1.45, 2.35, -1.15, -0.35, -2.15, -1.5, "fuchsauge"), m.bone(f"{b}_ohr{s}", b, pivot=(2.7 * sx, -9.0, -0.6), rotation=(-6, -10 * sx, 15 * sx)),
                          box(m, f"{b}_ohr{s}", -1.5, 1.5, -1.9, 0.5, -0.55, 0.55, "fuchs"), box(m, f"{b}_ohr{s}", -1.05, 1.05, -3.4, -1.8, -0.5, 0.5, "fuchs"),
                          box(m, f"{b}_ohr{s}", -0.55, 0.55, -4.6, -3.2, -0.42, 0.42, "nase"), box(m, f"{b}_ohr{s}", -0.85, 0.85, -2.6, 0.1, -0.75, -0.4, "fuchs_weiss")))

    # ---- der Eberkopf: borstiges Fell, der Oberkiefer über der Stirn, Hauer links und rechts vom Gesicht
    k.piece("h_eber")
    b = k.on("head")
    box(m, b, -4.1, 4.1, -8.9, -6.2, -3.7, 4.2, "eber")
    box(m, b, -3.3, 3.3, -9.8, -8.7, -3.3, 3.5, "eber")
    mirror(lambda s, sx: (sbox(m, b, sx, 3.1, 4.4, -7.8, 1.0, -2.3, 4.3, "eber"), sbox(m, b, sx, 2.9, 4.2, -6.6, -2.0, -3.9, -2.1, "eber")))
    box(m, b, -4.1, 4.1, -7.8, 1.3, 3.0, 4.7, "eber")
    q = k.sub(b, "schnauze", (0, -7.6, -3.4), (11, 0, 0))
    box(m, q, -3.1, 3.1, -1.7, 1.1, -1.9, 0.6, "eber")
    box(m, q, -2.3, 2.3, -1.3, 1.1, -4.4, -1.7, "eber")
    box(m, q, -1.9, 1.9, -1.1, 1.05, -6.3, -4.2, "eber_glatt")
    box(m, q, -2.1, 2.1, -1.5, 1.2, -7.1, -6.1, "ruessel")
    mirror(lambda s, sx: (sbox(m, q, sx, 0.45, 1.15, -0.6, 0.35, -7.2, -6.9, "nase"), sbox(m, q, sx, 2.0, 2.95, -1.25, -0.5, -2.4, -1.7, "fuchsauge"),
                          m.bone(f"{b}_ohr{s}", b, pivot=(3.5 * sx, -8.8, 0.8), rotation=(-18, -20 * sx, 38 * sx)), box(m, f"{b}_ohr{s}", -1.3, 1.3, -2.5, 0.4, -0.45, 0.45, "eber"),
                          box(m, f"{b}_ohr{s}", -0.7, 0.7, -3.7, -2.3, -0.36, 0.36, "eber"),
                          m.bone(f"{b}_hau{s}", b, pivot=(3.3 * sx, -0.6, -3.6), rotation=(18, 0, 16 * sx)), box(m, f"{b}_hau{s}", -0.72, 0.72, -2.1, 0.6, -0.72, 0.72, "hauer"),
                          m.bone(f"{b}_hav{s}", f"{b}_hau{s}", pivot=(0, -1.9, 0), rotation=(-26, 0, -15 * sx)), box(m, f"{b}_hav{s}", -0.52, 0.52, -2.1, 0.2, -0.52, 0.52, "hauer"),
                          m.bone(f"{b}_haw{s}", f"{b}_hav{s}", pivot=(0, -1.9, 0), rotation=(-26, 0, -15 * sx)), box(m, f"{b}_haw{s}", -0.3, 0.3, -1.7, 0.2, -0.3, 0.3, "hauer")))
    box(m, b, -3.5, 3.5, 0.2, 1.6, -3.9, -2.0, "eber_glatt")                                      # der Unterkiefer unterm Kinn
    for i, (z, y, r) in enumerate(((-3.2, -9.6, -30), (-1.7, -10.0, -20), (-0.2, -10.2, -12), (1.3, -10.1, -4), (2.8, -9.6, 8), (4.0, -8.2, 24), (4.6, -6.0, 48), (4.8, -3.6, 62))):      # der Borstenkamm
        q = k.sub(b, f"kamm{i}", (0, y + 0.5, z), (r - 14, 0, 0))
        box(m, q, -0.34 - 0.2 * (i % 2), 0.34 + 0.2 * (i % 2), -2.5 + 0.1 * abs(i - 3), 0.5, -0.75, 0.75, "borsten")

    # ---- der Brillenhelm der Nordfrau: Spangen, Augenschutz, hinten ein Nackenschutz aus Ketten
    k.piece("h_brille")
    b = k.on("head")
    box(m, b, -3.9, 3.9, -8.3, -5.2, -3.9, 3.9, "helm")
    box(m, b, -3.3, 3.3, -9.4, -8.2, -3.3, 3.3, "helm")
    box(m, b, -2.2, 2.2, -10.2, -9.3, -2.2, 2.2, "helm")
    octa(m, b, -11.5, -10.0, 0.75, "helm_gold", False)
    box(m, b, -4.05, 4.05, -6.0, -5.0, -4.05, 4.05, "helm_gold")
    box(m, b, -0.5, 0.5, -10.3, -5.4, -4.12, 4.12, "helm_gold")
    box(m, b, -4.12, 4.12, -8.2, -5.5, -0.5, 0.5, "helm_gold")
    box(m, b, -0.5, 0.5, -5.2, -2.2, -4.45, -3.7, "helm_gold")
    mirror(lambda s, sx: (sbox(m, b, sx, 0.4, 3.9, -2.95, -2.35, -4.3, -3.7, "helm_gold"), sbox(m, b, sx, 3.4, 4.0, -5.2, -2.4, -4.25, -3.0, "helm_gold"),
                          sbox(m, b, sx, 3.5, 4.15, -5.2, 0.9, -1.4, 3.9, "mail")))
    box(m, b, -4.1, 4.1, -5.2, 1.4, 3.1, 4.3, "mail")
    k.piece("x_zoepfe")                                                                          # zwei blonde Zöpfe, vorn über den Schultern
    b = k.on("chest")
    for s, sx in (("r", -1), ("l", 1)):
        q = k.sub(b, s, (2.9 * sx, -7.6, -2.6), (-6, 0, 4 * sx))
        for i in range(7):
            w = 0.95 - 0.05 * i
            p = k.sub(q, str(i), (0.16 * (1 if i % 2 else -1), 1.15 * i, -0.1), (0, 0, 16 if i % 2 else -16))
            box(m, p, -w, w, -0.2, 1.25, -w * 0.8, w * 0.8, "zopf")
        box(m, q, -0.9, 0.9, 7.9, 8.7, -0.85, 0.75, "band_rot")
        box(m, q, -0.7, 0.7, 8.6, 10.2, -0.6, 0.5, "zopf")

    # ---- der Federturm: über einem Messinghelm drei Stockwerke Straußenfedern
    k.piece("h_turm")
    b = k.on("head")
    _coif(m, b)
    box(m, b, -3.9, 3.9, -8.3, -5.2, -3.9, 3.9, "helm")
    box(m, b, -3.1, 3.1, -9.2, -8.2, -3.1, 3.1, "helm")
    box(m, b, -4.25, 4.25, -5.9, -5.1, -4.25, 4.25, "helm_gold")
    octa(m, b, -10.6, -9.0, 2.0, "helm_gold")
    for lage, (y, n, r, ln, kipp, stoff) in enumerate(((-10.2, 8, 1.5, 6.0, 44, "plume"), (-12.2, 7, 1.0, 7.2, 27, "plume_b"), (-14.4, 6, 0.6, 9.0, 12, "plume"))):
        octa(m, b, y - 2.0, y, 1.0 - 0.2 * lage, "helm_gold", False)
        for i in range(n):
            a = 360.0 * i / n + 17 * lage
            q = k.sub(b, f"f{lage}{i}", (0, y - 0.6, 0), (0, a, 0))
            q = k.sub(q, "a", (0, 0, -r), (kipp, 0, 0))
            box(m, q, -0.95, 0.95, -ln * 0.62, 0.2, -0.22, 0.22, stoff)
            p = k.sub(q, "b", (0, -ln * 0.58, 0), (kipp * 0.55 + 14, 0, 0))
            box(m, p, -1.05, 1.05, -ln * 0.38, 0.1, -0.2, 0.2, stoff)
            p = k.sub(p, "c", (0, -ln * 0.34, 0), (38, 0, 0))
            box(m, p, -0.8, 0.8, -ln * 0.22, 0.1, -0.18, 0.18, stoff)

    # ---- der Löwenhelm: goldener Löwenkopf über der Stirn, die Mähne fällt dicht auf Schultern und Rücken
    k.piece("h_loewe")
    b = k.on("head")
    box(m, b, -4.0, 4.0, -8.8, -5.6, -3.8, 4.0, "loewe")
    box(m, b, -3.2, 3.2, -9.7, -8.6, -3.3, 3.4, "loewe")
    mirror(lambda s, sx: (sbox(m, b, sx, 3.15, 4.1, -5.8, 0.6, -3.1, 3.9, "loewe"), sbox(m, b, sx, 2.6, 3.9, -2.4, 1.1, -4.1, -2.6, "loewe")))
    q = k.sub(b, "schnauze", (0, -7.9, -3.5), (8, 0, 0))
    box(m, q, -3.2, 3.2, -1.7, 1.6, -1.5, 0.6, "loewe")
    box(m, q, -2.0, 2.0, -1.2, 1.5, -4.0, -1.3, "loewe")
    box(m, q, -2.5, 2.5, 0.1, 1.7, -3.8, -1.2, "loewe")
    box(m, q, -1.05, 1.05, -1.45, -0.3, -4.4, -3.6, "nase")
    mirror(lambda s, sx: (sbox(m, q, sx, 1.5, 2.6, -1.35, -0.55, -2.0, -1.4, "fuchsauge"), sbox(m, q, sx, 1.1, 1.85, 1.5, 3.4, -3.7, -2.9, "hauer"),
                          sbox(m, q, sx, 0.15, 0.7, 1.5, 2.3, -3.7, -3.1, "hauer"),
                          m.bone(f"{b}_ohr{s}", b, pivot=(3.5 * sx, -9.3, -0.4), rotation=(-8, -12 * sx, 34 * sx)), box(m, f"{b}_ohr{s}", -1.35, 1.35, -1.9, 0.5, -0.5, 0.5, "loewe"),
                          box(m, f"{b}_ohr{s}", -0.85, 0.85, -1.4, 0.2, -0.72, -0.4, "maehne_hell")))
    box(m, b, -3.9, 3.9, -8.4, 0.9, 3.2, 4.5, "maehne")
    for reihe, (y, ln, n) in enumerate(((-7.2, 4.6, 5), (-4.6, 5.0, 5), (-1.8, 5.4, 5))):              # hinten fällt sie in drei Lagen auf den Rücken
        for i in range(n):
            x = -3.6 + 7.2 * i / (n - 1)
            q = k.sub(b, f"h{reihe}{i}", (x, y, 4.3 + 0.3 * (i % 2)), (14, 0, -x * 4))
            box(m, q, -1.05, 1.05, -0.4, ln + 0.7 * ((i + reihe) % 2), -0.5, 0.5, "maehne_hell" if (i + reihe) % 3 == 0 else "maehne")
    for reihe, (z, oben, n, ln, kipp) in enumerate(((-1.9, -8.7, 9, 3.6, -38), (0.3, -9.1, 9, 4.8, -58), (2.4, -8.5, 9, 6.0, -74), (4.0, -6.9, 7, 7.0, -84))):
        for i in range(n):                                                                      # Strähnen von Ohr zu Ohr, jede Reihe länger und flacher nach hinten
            u = (i - (n - 1) / 2) / ((n - 1) / 2)
            a = 118.0 * u + (6 if reihe % 2 else 0)
            q = k.sub(b, f"m{reihe}{i}", (4.0 * math.sin(math.radians(a)), -4.9 - (abs(oben) - 5.1) * math.cos(math.radians(a)), z), (0, 0, a))
            q = k.sub(q, "a", (0, 0, 0), (kipp, 0, 0))
            box(m, q, -1.15, 1.15, -ln * (1.0 - 0.18 * ((i + reihe) % 3)), 0.5, -0.45, 0.45, "maehne" if (i + reihe) % 3 else "maehne_hell")


# =============================================================================================
# Leib
# =============================================================================================

def leib(k: Kit) -> None:
    m = k.m

    # ---- die Schürze des Bäckers, darüber ein Mehlsack an der Hüfte und das Nudelholz im Gürtel
    k.piece("v_schuerze")
    b = k.on("chest")
    box(m, b, -3.4, 3.4, -5.6, 0.5, -3.0, -2.35, "mehltuch")
    mirror(lambda s, sx: (sbox(m, b, sx, 2.1, 2.95, -7.4, -5.4, -2.9, -2.3, "mehlband"), sbox(m, b, sx, 2.1, 2.95, -7.5, -6.95, -2.9, 2.7, "mehlband")))
    b = k.on("belly")
    box(m, b, -4.1, 4.1, -4.9, 0.9, -3.35, -2.2, "mehltuch")
    box(m, b, -3.1, 3.1, -4.1, 0.9, -3.9, -3.2, "mehltuch")                                       # (er isst gern, was er backt)
    b = k.on("hips")
    box(m, b, -3.9, 3.9, -0.6, 6.4, -3.25, -2.75, "mehltuch_saum")
    q = k.sub(b, "sack", (-4.3, 0.4, 0.6), (0, 0, 8))
    box(m, q, -1.6, 1.0, 0.6, 4.6, -1.7, 1.7, "sack")
    box(m, q, -1.0, 0.6, -0.5, 0.8, -1.1, 1.1, "sack")
    box(m, q, -1.15, 0.75, -0.1, 0.35, -1.25, 1.25, "seil")
    q = k.sub(b, "holz", (3.9, -0.4, -2.6), (0, 0, -24))
    octa(m, q, -3.4, 3.4, 0.95, "holz_hell")
    octa(m, q, -4.8, 4.8, 0.42, "holz_dunkel", False)

    # ---- der Harnisch des Kesselflickers: ein Backblech vor der Brust, ein Waffeleisen auf dem Bauch, Pfannen auf dem Rücken
    k.piece("v_blech")
    b = k.on("chest")
    q = k.sub(b, "blech", (0, -3.3, -3.0), (0, 0, -4))
    box(m, q, -4.1, 4.1, -3.3, 3.4, -0.35, 0.25, "blech")
    for x0, x1, y0, y1 in ((-4.4, 4.4, -3.6, -3.0), (-4.4, 4.4, 3.1, 3.7), (-4.4, -3.8, -3.6, 3.7), (3.8, 4.4, -3.6, 3.7)):
        box(m, q, x0, x1, y0, y1, -0.85, 0.2, "eisen")
    mirror(lambda s, sx: sbox(m, b, sx, 2.2, 3.1, -7.45, -5.9, -3.1, 2.8, "strap"))
    for i, (x, y, r, turn) in enumerate(((-1.6, -4.4, 2.9, 18), (2.0, -1.6, 2.3, -26))):
        q = k.sub(b, f"pfanne{i}", (x, y, 3.2 + 0.5 * i), (90, 0, 0))
        octa(m, q, -0.3, 0.45, r, "russ")
        octa(m, q, -0.5, 0.1, r * 0.82, "kupfer")
        p = k.sub(b, f"stiel{i}", (x, y, 3.3 + 0.5 * i), (0, 0, turn))
        box(m, p, -0.4, 0.4, -r - 4.0, -r + 0.3, -0.25, 0.25, "eisen")
    b = k.on("belly")
    box(m, b, -2.7, 2.7, -4.0, 0.4, -3.2, -2.3, "blech")
    f = k.small(b)
    for i in range(2):
        box(m, f, -2.7, 2.7, -2.9 + 1.5 * i, -2.55 + 1.5 * i, -3.4, -3.1, "eisen")
    for i in range(3):
        box(m, f, -1.75 + 1.55 * i, -1.35 + 1.55 * i, -4.0, 0.4, -3.38, -3.1, "eisen")
    b = k.on("hips")
    for i, (x, ln) in enumerate(((3.9, 3.4), (4.5, 2.6))):                                         # Löffel am Gürtel
        q = k.sub(b, f"loeffel{i}", (x, 0.2, -1.2 + 1.8 * i), (0, 0, -6))
        box(m, q, -0.18, 0.18, 0, ln, -0.18, 0.18, "eisen")
        box(m, q, -0.3, 0.3, ln - 0.2, ln + 1.6, -0.62, 0.62, "blech")

    # ---- das Mieder der Fischerin: aus Fischschuppen genäht, grün und blau
    k.piece("t_fisch")
    b = k.on("chest")
    box(m, b, -4.15, 4.15, -6.9, 0.3, -2.5, 2.5, "fischhaut")
    box(m, b, -3.5, 3.5, -6.1, -0.5, -3.05, -2.4, "fischhaut")
    box(m, b, -3.0, 3.0, -7.7, -6.6, -2.3, 2.2, "strap")
    q = k.sub(b, "graete", (0, -3.2, -3.2), (0, 0, 0))                                             # als Schmuck eine Gräte
    box(m, q, -0.22, 0.22, -2.4, 2.2, -0.2, 0.2, "hauer")
    for i in range(4):
        for s in (-1, 1):
            p = k.sub(q, f"g{i}{'l' if s > 0 else 'r'}", (0, -1.7 + 1.05 * i, 0), (0, 0, -24 * s))
            box(m, p, *sorted((0.0, (1.7 - 0.3 * i) * s)), -0.14, 0.14, -0.16, 0.12, "hauer")
    b = k.on("belly")
    box(m, b, -3.85, 3.85, -4.9, 0.7, -2.35, 2.35, "fischhaut")

    # ---- das Netz der Fischerin: über die linke Schulter geworfen, mit Korken am Rand und zwei Fischen am Gürtel
    k.piece("p_netz")
    b = k.on("chest")
    box(m, b, 1.2, 5.3, -8.2, -5.9, -3.2, 3.2, "netz")
    box(m, b, 0.6, 4.7, -6.4, -1.4, -3.15, -2.6, "netz")
    box(m, b, 0.4, 4.7, -6.4, 0.2, 2.5, 3.1, "netz")
    q = k.sub(b, "quer", (0.4, -3.8, 0), (0, 0, 36))
    box(m, q, -4.8, 3.0, -1.1, 1.2, -3.05, 3.0, "netz")
    f = k.small(b)
    for i, (x, y, z) in enumerate(((1.0, -1.3, -3.2), (2.6, -1.0, -3.2), (4.2, -1.5, -3.1), (5.3, -6.0, -1.6), (5.4, -5.9, 1.4))):
        octa(m, k.sub(f, f"kork{i}", (x, y, z), (0, 0, 90 if i < 3 else 0)), -0.55, 0.55, 0.62, "kork", False)
    b = k.on("hips")
    for i, (x, r) in enumerate(((-3.7, 10), (-4.3, -4))):
        q = k.sub(b, f"fisch{i}", (x, 0.0, -1.3 + 1.7 * i), (0, 0, r))
        box(m, q, -0.14, 0.14, -0.4, 1.0, -0.14, 0.14, "seil")
        box(m, q, -0.34, 0.34, 0.8, 4.4, -0.95, 0.95, "fisch")
        box(m, q, -0.28, 0.28, 1.4, 3.8, -1.25, 1.2, "fisch")
        box(m, q, -0.14, 0.14, 4.2, 5.7, -1.15, 1.15, "fisch")

    # ---- Fuchspelz um den Hals, und hinten der Schwanz
    k.piece("p_fuchs")
    b = k.on("chest")
    box(m, b, -4.9, 4.9, -8.3, -6.0, -2.9, 3.3, "fuchs")
    mirror(lambda s, sx: (m.bone(f"{b}_s{s}", b, pivot=(4.5 * sx, -7.1, 0), rotation=(0, 0, 22 * sx)), box(m, f"{b}_s{s}", -1.1, 1.5, -1.2, 1.4, -2.6, 2.7, "fuchs"),
                          m.bone(f"{b}_v{s}", b, pivot=(1.8 * sx, -6.4, -2.9), rotation=(-4, 0, -12 * sx)), box(m, f"{b}_v{s}", -1.2, 1.2, 0, 4.0, -0.6, 0.4, "fuchs_weiss")))
    b = k.on("hips")
    q = k.sub(b, "schwanz", (0, -0.6, 2.3), (52, 0, 0))
    for i, (w, ln, r, stoff) in enumerate(((0.9, 2.6, -8, "fuchs"), (1.5, 3.0, -10, "fuchs"), (1.95, 3.2, -14, "fuchs"), (1.7, 2.8, -14, "fuchs"), (1.1, 2.4, -12, "fuchs_weiss"))):
        box(m, q, -w, w, -0.3, ln, -w, w, stoff)
        box(m, q, -w * 1.22, w * 1.22, 0.2, ln - 0.4, -w * 0.7, w * 0.7, stoff)
        q = k.sub(q, "n", (0, ln - 0.1, 0), (r, 0, 0))

    # ---- der Wanst des Ebers: ein breiter Eisengürtel um nackten Bauch, Hauer auf den Schultern
    k.piece("p_hauer")
    b = k.on("chest")
    for s, sx in (("r", -1), ("l", 1)):
        q = k.sub(b, s, (4.9 * sx, -7.3, 0), (0, 0, 24 * sx))
        sbox(m, q, sx, -1.7, 1.9, -1.0, 1.3, -2.9, 2.9, "eisen")
        sbox(m, q, sx, -1.2, 1.5, -1.7, -0.8, -2.2, 2.2, "eisen")
        for i, z in enumerate((-1.7, 0.0, 1.7)):
            p = k.sub(q, f"h{i}", (0.7 * sx, -1.4, z), (z * -6, 0, 14 * sx))
            box(m, p, -0.55, 0.55, -1.6, 0.2, -0.55, 0.55, "hauer")
            p = k.sub(p, "b", (0, -1.5, 0), (0, 0, -24 * sx))
            box(m, p, -0.36, 0.36, -1.5, 0.1, -0.36, 0.36, "hauer")
    k.piece("v_wanst")
    b = k.on("belly")
    box(m, b, -4.5, 4.5, -4.5, 0.4, -3.1, 2.7, "wanst")
    box(m, b, -3.6, 3.6, -3.9, 0.2, -3.9, -3.0, "wanst")
    box(m, b, -2.4, 2.4, -3.2, -0.2, -4.35, -3.8, "nabel")
    b = k.on("hips")
    box(m, b, -4.7, 4.7, -1.1, 1.4, -3.5, 3.0, "strap")
    q = k.sub(b, "schild", (0, 0.1, -3.5), (90, 0, 0))
    octa(m, q, -0.2, 0.6, 2.2, "eisen")
    octa(m, q, 0.5, 1.1, 1.2, "helm_gold")

    # ---- die Fechtjacke des Meisters: dickes Polster, über dem Herzen ein rotes Herz aus Leder, hohe Halsberge, Stulpen
    k.piece("v_fecht")
    b = k.on("chest")
    box(m, b, -4.3, 4.3, -7.1, 0.3, -2.95, 2.6, "fechtwams")
    box(m, b, -3.0, 3.0, -9.0, -6.9, -2.6, 2.5, "fechtkragen")
    q = k.sub(b, "herz", (1.9, -3.9, -3.05), (0, 0, 45))
    box(m, q, -0.9, 0.9, -0.9, 0.9, -0.22, 0.2, "herz")
    box(m, q, -2.0, -0.7, -0.9, 0.9, -0.2, 0.2, "herz")
    box(m, q, -0.9, 0.9, -2.0, -0.7, -0.21, 0.2, "herz")
    f = k.small(b)
    for i in range(5):
        box(m, f, -0.9, -0.3, -6.2 + 1.35 * i, -5.7 + 1.35 * i, -3.2, -2.8, "helm_gold")
    b = k.on("belly")
    box(m, b, -4.0, 4.0, -4.9, 0.7, -2.7, 2.4, "fechtwams")
    for s in "rl":
        b = k.on(f"forearm_{s}")
        box(m, b, -2.05, 2.05, 0.6, 4.6, -2.05, 2.05, "stulpe")
        box(m, b, -2.35, 2.35, 0.0, 0.9, -2.35, 2.35, "stulpe_rand")

    # ---- die Schultern des Löwen: goldene Tatzen, darunter Mähne
    k.piece("p_loewe")
    b = k.on("chest")
    for s, sx in (("r", -1), ("l", 1)):
        q = k.sub(b, s, (4.8 * sx, -7.2, 0), (0, 0, 20 * sx))
        sbox(m, q, sx, -1.9, 2.1, -1.2, 1.4, -3.0, 3.0, "helm_gold")
        sbox(m, q, sx, -1.3, 1.6, -1.9, -1.0, -2.3, 2.3, "helm_gold")
        for i, z in enumerate((-2.1, -0.7, 0.7, 2.1)):
            p = k.sub(q, f"t{i}", (1.9 * sx, 0.9, z), (0, 0, -30 * sx))
            box(m, p, -0.62, 0.62, -0.6, 1.5, -0.6, 0.6, "helm_gold")
            box(m, p, -0.26, 0.26, 1.3, 2.5, -0.26, 0.26, "hauer")
        for i, z in enumerate((-2.3, -0.8, 0.8, 2.3)):
            p = k.sub(q, f"m{i}", (0.4 * sx, 1.2, z), (0, 0, -14 * sx))
            box(m, p, -1.5, 1.3, -0.4, 2.6 + 0.5 * (i % 2), -0.75, 0.75, "maehne" if i % 2 else "maehne_hell")
    q = k.sub(b, "kopf", (0, -4.6, -4.0), (0, 0, 0))                                               # das Löwengesicht auf der Brust
    box(m, q, -1.5, 1.5, -1.6, 1.2, -0.5, 0.4, "helm_gold")
    box(m, q, -0.9, 0.9, -0.3, 1.5, -1.0, -0.3, "helm_gold")
    box(m, q, -0.45, 0.45, -0.45, 0.1, -1.2, -0.9, "nase")
    mirror(lambda s, sx: (sbox(m, q, sx, 0.6, 1.2, -0.95, -0.45, -0.7, -0.3, "gem"), sbox(m, q, sx, 1.1, 1.9, -2.2, -1.2, -0.3, 0.4, "helm_gold")))


# =============================================================================================
# Farben
# =============================================================================================

def _gehaemmert(key: str, base: float):
    """Getriebenes Metall: kleine Dellen vom Hammer."""
    pl = P.plate(key, None, base, rnd=0.16, worn=0.25)

    def paint(ctx):
        col = pl(ctx)
        x, y, z = ctx.world
        d = (math.sin(x * 2.9 + 1.3) * math.sin(y * 3.1 + 0.4) + math.sin(z * 3.3 + y)) * 0.5
        return P.mix(col, tone(ctx.pal[key], base + 0.18 * d), 0.35)
    return paint


def _brett(ctx):
    """Das Brett des Brotschiebers: helle Bretter, zur Spitze hin angekohlt."""
    y = ctx.world[1]
    v = 0.60 - 0.05 * (int(ctx.world[2] * 1.3 + 40) % 2) + P.grain(ctx, 91) * 0.07
    kohle = max(0.0, min(1.0, 0.5 + 0.5 * math.sin(ctx.world[2] * 1.7 + y * 0.9) * 0.6 + (ctx.s % 5 == 0) * 0.1))
    col = tone(ctx.pal["wood"], v)
    return P.mix(col, tone(ctx.pal["under"], 0.20), 0.30 * kohle)


def _schuppen(key: str, rand: str, base: float):
    """Runde Fischschuppen in versetzten Reihen, der Rand glänzt."""
    def paint(ctx):
        x, y, z = ctx.world
        a = (x if ctx.face in ("front", "back", "top", "bottom") else z) / 1.1
        r = math.floor(y / 0.95)
        a += 0.5 * (r % 2)
        fu, fv = a - math.floor(a) - 0.5, y / 0.95 - r
        d = math.hypot(fu * 1.05, fv * 0.95)
        v = base + 0.20 * fv + P.grain(ctx, 93) * 0.05 + 0.08 * math.sin(math.floor(a) * 2.7 + r * 1.9)
        col = tone(ctx.pal[key], v - (0.22 if d > 0.92 else 0.0))
        return P.mix(col, tone(ctx.pal[rand], 0.66), 0.55) if 0.66 < d <= 0.92 else col
    return paint


def _jahresring(ctx):
    p = P.Pos(ctx)
    r = math.hypot((p.u - 0.5) * 7.2, (p.v - 0.5) * 7.2)
    return tone(ctx.pal["wood"], 0.66 - 0.16 * (int(r * 1.9) % 2) + P.grain(ctx, 92) * 0.05)


def materials() -> dict:
    lea = P.leather
    hem = lambda sides, w, key, v: ((sides, w, key, v),)  # noqa: E731
    out = F.materials()
    out.update({
        "holz_hell": P.wood("wood", 0.62) if hasattr(P, "wood") else P.cloth("wood", 0.62, 0.12, 0.8), "holz_dunkel": P.cloth("wood", 0.34, 0.16, 0.8), "holz_grau": P.cloth("wood", 0.46, 0.14, 0.7),
        "holz_rot": P.cloth("leather", 0.34, 0.12, 0.7), "brett": _brett, "leinen": P.cloth("linen", 0.52, 0.2, 0.9), "eisen": P.plate("steel", None, 0.44, rnd=0.18, worn=0.35),
        "kupfer": _gehaemmert("trim", 0.52), "kupfer_beule": P.plate("trim", None, 0.38, rnd=0.1), "russ": P.cloth("under", 0.24, 0.14, 1.1), "blech": _gehaemmert("steel", 0.60),
        "brot": P.cloth("hide", 0.60, 0.14, 1.2), "brot_kruste": P.cloth("linen", 0.62, 0.1, 1.0), "seil": F.rope, "kork": P.cloth("hide", 0.56, 0.2, 0.8), "bronze": P.plate("trim", None, 0.54, rnd=0.16, worn=0.3),
        "rinde": P.cloth("wood", 0.30, 0.30, 0.7), "jahresring": _jahresring, "laub": P.cloth("border", 0.46, 0.2, 0.8), "gold": P.plate("trim", None, 0.66, rnd=0.14), "gold_schnur": P.cloth("trim", 0.52, 0.2, 0.6),
        "band_rot": P.cloth("charge", 0.46, 0.18, 1.0),
        "mehltuch": P.cloth("linen", 0.70, 0.16, 1.7), "mehlband": P.cloth("linen", 0.62, 0.10, 1.2), "mehltuch_saum": P.cloth("linen", 0.68, 0.16, 1.7, hem=hem("b", 0.6, "field", 0.46)),
        "sack": P.cloth("linen", 0.44, 0.22, 1.6), "tuch": P.cloth("field", 0.46, 0.18, 1.4), "tuch_rand": P.cloth("charge", 0.48, 0.16, 1.1), "netz": F.net,
        "fischhaut": _schuppen("border", "field", 0.34),
        "fisch": P.plate("steel", None, 0.58, rnd=0.2), "fuchs": P.fur("field", None, 0.50, length=2.2), "fuchs_weiss": P.fur("linen", None, 0.66, length=2.0), "nase": P.cloth("under", 0.16, 0.06, 1.0),
        "fuchsauge": P.plate("gem", None, 0.60, rnd=0.1), "eber": P.fur("fur", None, 0.40, length=1.8), "eber_glatt": P.cloth("fur", 0.46, 0.10, 1.4), "ruessel": P.cloth("leather", 0.44, 0.10, 1.2),
        "borsten": P.fur("hide", None, 0.26, length=2.6), "hauer": F.tooth, "zopf": P.hair("trim", 0.66, 0.10, wave=0.5),
        "loewe": P.fur("trim", None, 0.56, length=1.5), "maehne": P.fur("leather", None, 0.46, length=3.0), "maehne_hell": P.fur("trim", None, 0.48, length=3.0),
        "wanst": P.cloth("leather", 0.50, 0.10, 2.2), "nabel": P.cloth("leather", 0.56, 0.06, 2.2),
        "fechtwams": F.quilt("field", 0.38), "fechtkragen": P.cloth("field", 0.30, 0.16, 1.1, hem=hem("t", 0.6, "linen", 0.70)), "herz": lea("charge", 0.44, stitch="lrtb"),
        "stulpe": lea("hide", 0.40), "stulpe_rand": lea("leather", 0.48, stitch="b"),
    })
    return out


#: Farben je Kämpfer
PALETTES = {
    "baecker": dict(field="brown", charge="red", border="moss", trim="copper", steel="dark", leather="tan", hide="brown", fur="bear", cloth="grey", gem="topaz"),
    "kessel": dict(field="moss", charge="ochre", border="brown", trim="copper", steel="dark", leather="brown", hide="brown", fur="wolf", cloth="brown", gem="topaz"),
    "netz": dict(field="blue", charge="red", border="green", trim="bronze", steel="bright", leather="tan", hide="brown", fur="wolf", cloth="grey", gem="sapphire"),
    "fuchs": dict(field="orange", charge="moss", border="moss", trim="bronze", steel="bright", leather="brown", hide="black", fur="black", cloth="brown", gem="topaz"),
    "eber": dict(field="brown", charge="red", border="moss", trim="bronze", steel="dark", leather="tan", hide="black", fur="bear", cloth="brown", gem="ruby"),
    "nord": dict(field="blue", charge="red", border="grey", trim="bronze", steel="bright", leather="brown", hide="brown", fur="wolf", cloth="grey", gem="sapphire"),
    "turm": dict(field="blue", charge="yellow", border="white", trim="gold", steel="bright", leather="tan", hide="brown", fur="white", cloth="night", gem="sapphire"),
    "fecht": dict(field="black", charge="red", border="grey", trim="gold", steel="bright", leather="black", hide="brown", fur="black", cloth="night", gem="ruby"),
    "loewe": dict(field="red", charge="yellow", border="black", trim="gold", steel="bright", leather="brown", hide="black", fur="bear", cloth="wine", gem="ruby"),
    "meister": dict(field="wine", charge="red", border="purple", trim="gold", steel="bright", leather="red", hide="black", fur="white", cloth="wine", gem="ruby"),
}

#: wer → was er trägt, sein Gesicht, Haar und Bart (Nummern in people: Haut, Haar, Augen), Kampfart
FIGHTERS = {
    "baecker": dict(wear="t_jerkin b_belt a_shirt l_hose n_hands v_schuerze h_kappe wp_schieber", face="m8", hair="short", beard="stache", scars="", people=0, moves="halberd"),
    "kessel": dict(wear="t_gamb b_wide s_coat a_quilt l_hose g_glove v_blech p_left h_kessel wp_kelle wp_deckel", face="m2", hair="short", beard="full", scars="scar_nose", people=0, moves="sword"),
    "netz": dict(wear="t_fisch b_rope s_strips n_arms a_wraps l_hose n_hands p_netz h_fischertuch wp_dreizack wp_wurfnetz", face="f1", hair="tail", beard="", scars="scar_cheek", people=4, moves="pike"),
    "fuchs": dict(wear="t_dark b_belt s_dark a_dark l_dark g_glove k_knives p_fuchs h_fuchs wp_daggers", face="m1", hair="short", beard="goat", scars="", people=4, moves="knives"),
    "eber": dict(wear="t_pelt n_chest n_arms v_wanst a_wraps s_fur l_fur n_hands p_hauer h_eber wp_baumhammer", face="m3", hair="bald", beard="full", scars="scar_brow scar_cheek", people=2, moves="great"),
    "nord": dict(wear="t_brig b_wide s_mail a_mail l_fur g_glove p_fur h_brille x_zoepfe wp_axes", face="f2", hair="long", beard="", scars="scar_cheek", people=1, moves="axes"),
    "turm": dict(wear="t_slash b_sash a_puff l_puff g_glove p_left h_turm wp_halberd", face="m8", hair="tail", beard="stache", scars="", people=1, moves="halberd"),
    "fecht": dict(wear="t_dark b_belt a_puff l_hose v_fecht h_beret x_feather k_sheath c_half wp_longsword", face="m6", hair="long", beard="goat", scars="scar_cheek", people=6, moves="long"),
    "loewe": dict(wear="t_plate b_belt s_plate a_plate l_plate g_steel p_loewe c_cape h_loewe wp_greatsword", face="m3", hair="short", beard="full", scars="scar_brow", people=3, moves="great"),
    "meister": dict(wear="t_court b_sash s_court a_court l_hose n_hands h_chaperon e_chain wp_lorbeerstab", face="m6", hair="short", beard="full", scars="", people=6, moves="court"),
}
COVERS_TOP = ("h_kappe", "h_fischertuch", "h_kessel")
COVERS_HAIR = ("h_fuchs", "h_eber", "h_brille", "h_turm", "h_loewe")
COVERS_FACE: tuple = ()
ROLES = {n: dict(wear=tuple(f["wear"].split()), pick=(), moves=f["moves"]) for n, f in FIGHTERS.items()}


def hang(k: Kit) -> None:
    waffen(k)
    koepfe(k)
    leib(k)


def build() -> tuple[Model, Kit]:
    m = Model("arena", 384, 256)
    m.tex_res = 2
    skeleton(m)
    k = Kit(m)
    hang(k)
    return m, k


def run(textures: Path, resources: Path) -> None:
    from .truppen_export import geometry
    m, k = build()
    m.pack()
    m.resolve_coplanar()
    target = resources / "assets/kingdomsatwar/troop"
    (target / "arena.geo").write_bytes(geometry(m))
    (target / "arena.json").write_text(json.dumps({
        "arena": k.pieces, "fine": k.fine, "shown": ["wp_wurfnetz_weapon_l"], "coversTop": list(COVERS_TOP), "coversHair": list(COVERS_HAIR), "coversFace": list(COVERS_FACE),
        "palettes": {f"arena_{n}": p for n, p in PALETTES.items()},
        "fighters": {n: {**f, "wear": f["wear"].split(), "scars": f["scars"].split()} for n, f in FIGHTERS.items()}}, ensure_ascii=False, indent=1) + "\n")
    pair = F.coded(m, materials(), F.shadows(k, [[p] for p in k.pieces], F.HELD))
    for part, img in zip("ab", pair):
        img.save(textures / "troop" / f"arena_{part}.png", optimize=True)
    print(f"Arena: {len(m.all_cubes())} Quader, {len(k.pieces)} Stücke")


if __name__ == "__main__":
    root = Path(__file__).resolve().parents[3] / "src/main/resources"
    run(root / "assets/kingdomsatwar/textures/entity", root)
