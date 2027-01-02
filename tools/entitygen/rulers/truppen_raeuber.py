"""
Räuber und Piraten (seit 2.0): was nur sie tragen – Bartaxt, Entermesser und Hauer, Kopftuch, Schlapphut mit Feder, Halstuch vor dem Gesicht, Fellmütze,
zerschlissene Hemden, geflickte Westen, Ringelhemd und Pumphosen, zerrissene Umhänge, Beutesack, Schlüsselbund – und die Eisen, wenn man sie gefangen hat.

Ein viertes, kleines Modell neben Kleiderschrank, Leuten und dem der eigenen Soldaten; es hängt am selben Gerüst und macht jede Bewegung mit. Auch wer
was trägt und in welchen Farben, steht hier (``troop/rogue.json``). Rechnet in wenigen Sekunden: ``python3 -m tools.entitygen.rulers.truppen_raeuber``
"""
from __future__ import annotations

import json
import math
from pathlib import Path

from ..geometry import Model
from ..paint import noise3
from . import paint as P
from . import truppen_diebe
from . import truppen_farben as F
from .paint import tone
from .parts import box, mirror, sbox
from .rig import skeleton
from .truppen import Kit
from .truppen_waffen import _disc
from .waffen import octa, wrap


# =============================================================================================
# Waffen (−y: Spitze, −z: Schneide)
# =============================================================================================

def waffen(k: Kit) -> None:
    m = k.m

    # ---- die Bartaxt der Banditen: geschwungenes Blatt, das nach unten ausläuft, am Nacken ein Hammer
    k.piece("wp_hatchet")
    b = k.on("weapon_r")
    octa(m, b, -14.0, 5.0, 0.45, "shaft", False)
    wrap(m, b, -2.6, 3.0, 0.62, "grip", "grip_core", 0.74)
    octa(m, b, 4.5, 5.5, 0.66, "iron", False)
    box(m, b, -0.74, 0.74, -13.3, -10.3, -1.0, 1.0, "iron")
    box(m, b, -0.56, 0.56, -12.9, -10.8, 0.9, 1.9, "steel_part")
    box(m, b, -0.36, 0.36, -13.1, -10.6, -2.4, -0.9, "iron")
    box(m, b, -0.28, 0.28, -13.6, -9.6, -3.6, -2.2, "blade")
    for i, (a, ln) in enumerate(((27, 0.95), (9, 0.95), (-9, 0.95), (-27, 1.0), (-44, 0.85))):          # die Schneide: fünf Stücke auf einem Bogen, unten der Bart
        q = k.sub(b, f"e{i}", (0, -11.9, 0.4), (a, 0, 0))
        box(m, q, -0.23, 0.23, -ln, ln, -4.75, -3.4, "blade")
        box(m, q, -0.11, 0.11, -ln, ln, -5.45, -4.7, "blade_edge")
    f = k.small(b)
    for i, r in enumerate((12, -14)):                                                               # Lederschnur unter dem Kopf
        box(m, k.sub(f, f"w{i}", (0, -9.5 + 0.7 * i, 0), (0, 45 * i, r)), -0.62, 0.62, -0.28, 0.28, -0.62, 0.62, "strap_plain")
    q = k.sub(f, "schnur", (0.5, -9.0, 0.5), (-6, 0, -9))
    box(m, q, -0.1, 0.1, 0, 2.6, -0.1, 0.1, "strap_plain")
    box(m, q, -0.26, 0.26, 2.4, 3.6, -0.26, 0.26, "tooth")

    # ---- das Entermesser der Piraten: breite Klinge, nach hinten gebogen, eine Muschel schützt die Hand
    k.piece("wp_cutlass")
    b = k.on("weapon_r")
    wrap(m, b, -1.9, 2.5, 0.60, "grip", "grip_core", 0.7)
    octa(m, b, 2.3, 3.5, 0.82, "guard")
    box(m, b, -1.55, 1.55, -2.7, -2.1, -2.5, 1.5, "guard")
    box(m, b, -1.15, 1.15, -2.55, -1.85, -3.1, -2.4, "guard")
    q = k.sub(b, "bow", (0, -2.2, -2.75), (9, 0, 0))
    box(m, q, -0.72, 0.72, 0, 2.7, -0.28, 0.26, "guard")
    q = k.sub(q, "2", (0, 2.55, 0), (-36, 0, 0))
    box(m, q, -0.52, 0.52, 0, 3.3, -0.24, 0.24, "guard")
    prev, back = b, None
    for i, (ln, w, turn) in enumerate(((3.1, 0.98, 0), (3.1, 1.02, -5), (3.1, 1.10, -7), (2.9, 1.22, -8), (2.1, 1.05, -9))):
        q = f"{b}_k{i}"
        m.bone(q, prev, pivot=(0, -2.5, -0.15) if i == 0 else (0, -back + 0.12, 0), rotation=(turn, 0, 0))
        box(m, q, -0.21, 0.21, -ln, 0.12, -w, w * 0.86, "blade")
        box(m, q, -0.10, 0.10, -ln, 0.12, -w - 0.46, -w + 0.04, "blade_edge")
        if i < 4:
            box(m, q, -0.27, 0.27, -ln, 0.12, w * 0.42, w * 0.92, "fuller")
        prev, back = q, ln
    q = k.sub(prev, "tip", (0, -2.0, 0.55), (34, 0, 0))                                            # die Spitze: vorn abgeschrägt
    box(m, q, -0.19, 0.19, -1.55, 0.5, -1.05, 0.12, "blade")
    box(m, q, -0.09, 0.09, -1.5, 0.4, -1.42, -1.0, "blade_edge")

    # ---- der Hauer: ein schartiges langes Messer mit Horngriff
    k.piece("wp_seax")
    b = k.on("weapon_r")
    box(m, b, -0.52, 0.52, -2.2, 2.6, -0.78, 0.78, "horn")
    box(m, b, -0.60, 0.60, 2.3, 3.2, -1.0, 0.92, "horn")
    box(m, b, -0.62, 0.62, -2.6, -1.9, -0.95, 0.95, "trim_plate")
    box(m, b, -0.25, 0.25, -11.4, -2.4, -0.95, 1.0, "blade_dark")
    box(m, b, -0.32, 0.32, -11.2, -2.4, 0.45, 1.06, "iron")
    for i, (y0, y1) in enumerate(((-5.0, -2.5), (-7.7, -5.3), (-11.4, -8.1))):                        # zwei Scharten in der Schneide
        box(m, b, -0.12, 0.12, y0, y1, -1.5, -0.9, "blade_edge")
    q = k.sub(b, "tip", (0, -11.3, -1.2), (-38, 0, 0))
    box(m, q, -0.22, 0.22, -2.9, 0.1, 0.0, 1.35, "blade_dark")
    box(m, q, -0.11, 0.11, -3.2, 0.0, -0.28, 0.1, "blade_edge")


# =============================================================================================
# Köpfe
# =============================================================================================

def koepfe(k: Kit) -> None:
    m = k.m

    # ---- Kopftuch: straff über den Schädel, hinten ein Knoten mit zwei Zipfeln
    k.piece("h_rag")
    b = k.on("head", rotation=(-3, 0, 2))
    box(m, b, -3.78, 3.78, -7.5, -5.3, -3.82, 3.85, "rag")
    box(m, b, -3.62, 3.62, -8.25, -7.3, -3.55, 3.7, "rag")
    box(m, b, -2.7, 2.7, -8.7, -8.15, -2.6, 2.9, "rag")
    box(m, b, -3.92, 3.92, -5.95, -5.15, -3.98, 2.6, "rag_band")
    box(m, b, -3.7, 3.7, -5.6, -3.6, 1.6, 3.95, "rag")
    q = k.sub(b, "knot", (-1.5, -4.9, 4.2), (0, 0, 18))
    box(m, q, -1.0, 1.0, -0.8, 0.8, -0.5, 0.75, "rag_band")
    f = k.small(q)
    box(m, k.sub(f, "a", (-0.4, 0.5, 0.35), (16, 0, 15)), -0.85, 0.6, 0, 4.3, -0.15, 0.17, "rag_end")
    box(m, k.sub(f, "b", (0.5, 0.5, 0.2), (26, 0, -24)), -0.6, 0.75, 0, 3.3, -0.15, 0.17, "rag_end")

    # ---- Halstuch, bis über die Nase gezogen: zwei dunkle Augen, sonst nichts
    k.piece("f_scarf")
    b = k.on("head")
    box(m, b, -3.72, 3.72, -3.5, 0.15, -3.86, 2.2, "scarf")
    box(m, b, -1.9, 1.9, -3.75, -1.6, -4.5, -3.7, "scarf")
    box(m, b, -2.6, 2.6, -2.1, 0.5, -4.25, -3.6, "scarf")
    q = k.sub(b, "zipfel", (0, 0.1, -3.9), (10, 0, 45))
    box(m, q, -1.9, 1.9, -1.9, 1.9, -0.18, 0.2, "scarf")
    q = k.sub(b, "knot", (0.9, -1.9, 3.3), (0, 0, -12))
    box(m, q, -0.85, 0.85, -0.7, 0.7, -0.4, 0.7, "scarf")

    # ---- Schlapphut: breite Krempe, links hochgesteckt, Goldband und Schnalle
    k.piece("h_slouch")
    b = k.on("head", pivot=(0, -6.6, 0), rotation=(-7, 4, -4))
    octa(m, b, -3.0, 0.0, 4.75, "hat")
    octa(m, b, -3.9, -2.9, 4.1, "hat")
    box(m, b, -1.3, 1.3, -4.15, -3.6, -2.9, 2.9, "hat_dent")
    box(m, b, -5.4, 4.4, -0.42, 0.08, -6.9, 7.2, "hat")
    box(m, b, -7.2, 4.4, -0.38, 0.04, -4.9, 5.1, "hat")
    box(m, b, -7.9, -6.9, -0.30, 0.0, -2.7, 2.9, "hat")
    q = k.sub(b, "krempe", (4.25, -0.2, 0.1), (0, 0, -68))                                        # die hochgesteckte Seite
    box(m, q, 0.0, 3.1, -0.24, 0.24, -5.0, 5.0, "hat")
    box(m, q, 2.9, 3.8, -0.20, 0.20, -3.1, 3.1, "hat")
    octa(m, b, -1.15, -0.25, 4.95, "hat_band")
    f = k.small(b)
    q = k.sub(f, "schnalle", (1.6, -0.7, -4.75))
    box(m, q, -0.75, 0.75, -0.75, 0.75, -0.2, 0.2, "trim_plate")
    k.piece("x_quill")                                                                          # eine lange Feder, im Bogen nach hinten
    b = k.on("head", pivot=(3.9, -8.3, -1.2), rotation=(-34, 0, 20))
    octa(m, b, -0.5, 0.6, 0.62, "trim_plate", False)
    prev = b
    for j, (ln, w, turn) in enumerate(((3.4, 0.85, 0), (3.4, 1.25, -24), (3.2, 1.15, -30), (2.6, 0.75, -32))):
        q = f"{b}_p{j}"
        m.bone(q, prev, pivot=(0, -0.3, 0) if j == 0 else (0, -ln_ + 0.15, 0), rotation=(turn, 0, 0))
        box(m, q, -0.17, 0.17, -ln, 0.12, -w, w, "quill" if j < 3 else "quill_tip")
        prev, ln_ = q, ln

    # ---- Fellmütze mit Ohrenklappen
    k.piece("h_fur")
    b = k.on("head", rotation=(-4, 0, 0))
    box(m, b, -3.72, 3.72, -8.5, -6.3, -3.7, 3.8, "hat")
    box(m, b, -2.9, 2.9, -9.2, -8.3, -2.8, 3.0, "hat")
    box(m, b, -4.25, 4.25, -7.2, -5.3, -4.35, 4.3, "fur")
    mirror(lambda s, sx: sbox(m, b, sx, 3.45, 4.35, -5.6, -1.0, -1.7, 2.6, "fur"))
    box(m, b, -3.8, 3.8, -5.7, -1.6, 2.9, 4.2, "fur")

    k.piece("f_ring")                                                                           # ein goldener Ohrring
    b = k.on("head", pivot=(3.75, -2.5, -0.1), rotation=(0, 12, 0))
    for y0, y1, z0, z1 in ((-0.1, 0.12, -0.5, 0.5), (1.15, 1.37, -0.5, 0.5), (0.05, 1.25, -0.72, -0.44), (0.05, 1.25, 0.44, 0.72)):
        box(m, b, -0.13, 0.13, y0, y1, z0, z1, "ring")


# =============================================================================================
# Leib, Arme, Beine
# =============================================================================================

def leib(k: Kit) -> None:
    m = k.m

    # ---- zerschlissenes Hemd mit offenem Kragen, am Bauch ausgefranst
    k.piece("t_rags")
    b = k.on("chest")
    box(m, b, -3.95, 3.95, -7.0, 0.1, -2.25, 2.25, "hemd")
    mirror(lambda s, sx: (m.bone(f"{b}_k{s}", b, pivot=(1.3 * sx, -7.0, -1.9), rotation=(8, 0, 22 * sx)), box(m, f"{b}_k{s}", -0.9, 0.9, -0.5, 2.7, -0.62, -0.2, "hemd")))
    box(m, b, -2.7, 2.7, -7.7, -6.7, -1.2, 2.3, "hemd")
    f = k.small(b)
    for i in range(3):
        box(m, k.sub(f, f"l{i}", (0, -4.5 + 1.2 * i, -2.34), (0, 0, 28 if i % 2 else -28)), -0.7, 0.7, -0.13, 0.13, -0.1, 0.1, "strap_plain")
    b = k.on("belly")
    box(m, b, -3.72, 3.72, -4.9, 0.6, -2.2, 2.2, "hemd")
    b = k.on("hips")
    box(m, b, -4.25, 4.25, -0.7, 3.0, -2.75, 2.75, "hemd_saum")

    # ---- Weste aus Schaffell und Leder, vorn offen, mit Flicken
    k.piece("v_vest")
    b = k.on("chest")
    box(m, b, -4.35, 4.35, -7.2, 0.5, 1.5, 2.75, "weste")
    mirror(lambda s, sx: (sbox(m, b, sx, 1.75, 4.4, -7.1, 0.5, -2.75, 2.5, "weste"), sbox(m, b, sx, 1.25, 2.35, -7.3, 0.6, -3.05, -2.2, "fur"), sbox(m, b, sx, 2.9, 4.75, -7.65, -6.2, -2.5, 2.5, "fur")))
    box(m, b, -3.0, 3.0, -7.9, -6.4, 1.4, 3.05, "fur")
    f = k.small(b)
    box(m, k.sub(f, "p1", (3.25, -2.3, -2.84), (0, 0, 8)), -0.95, 0.95, -1.05, 1.05, -0.1, 0.1, "flicken_a")
    box(m, k.sub(f, "p2", (-1.5, -3.0, 2.84), (0, 0, -7)), -1.5, 1.5, -1.3, 1.3, -0.1, 0.1, "flicken_b")
    b = k.on("belly")
    box(m, b, -4.1, 4.1, -4.9, 0.9, 1.5, 2.62, "weste")
    mirror(lambda s, sx: (sbox(m, b, sx, 1.95, 4.15, -4.9, 0.9, -2.62, 2.4, "weste"), sbox(m, b, sx, 1.5, 2.45, -4.9, 1.0, -2.9, -2.1, "fur")))

    # ---- Ringelhemd der Piraten
    k.piece("t_stripes")
    b = k.on("chest")
    box(m, b, -3.95, 3.95, -7.0, 0.1, -2.25, 2.25, "ringel")
    box(m, b, -2.6, 2.6, -7.5, -6.8, -1.9, 2.1, "ringel")
    b = k.on("belly")
    box(m, b, -3.72, 3.72, -4.9, 0.6, -2.2, 2.2, "ringel")
    b = k.on("hips")
    box(m, b, -4.0, 4.0, -1.3, 1.7, -2.45, 2.45, "pump")

    # ---- der lange Rock eines Kapitäns: breite Aufschläge, Goldknöpfe (die Schöße kommen vom Rock des Hofs)
    k.piece("v_coat")
    b = k.on("chest")
    box(m, b, -4.6, 4.6, -7.3, 0.4, 1.6, 2.95, "rock")
    mirror(lambda s, sx: (sbox(m, b, sx, 2.0, 4.7, -7.3, 0.4, -2.85, 2.7, "rock"), sbox(m, b, sx, 1.5, 3.3, -7.2, 0.45, -3.2, -2.4, "aufschlag"), sbox(m, b, sx, 1.4, 4.3, -8.3, -6.8, -2.6, 2.9, "aufschlag")))
    box(m, b, -3.4, 3.4, -8.6, -6.8, 1.8, 3.3, "aufschlag")
    f = k.small(b)
    for s in (-1, 1):
        for i in range(4):
            box(m, k.sub(f, f"b{'l' if s > 0 else 'r'}{i}", (2.75 * s, -5.6 + 1.6 * i, -3.3)), -0.3, 0.3, -0.3, 0.3, -0.12, 0.12, "trim_plate")
    b = k.on("belly")
    box(m, b, -4.35, 4.35, -4.9, 0.9, 1.6, 2.8, "rock")
    mirror(lambda s, sx: (sbox(m, b, sx, 2.15, 4.4, -4.9, 0.9, -2.72, 2.6, "rock"), sbox(m, b, sx, 1.7, 2.7, -4.9, 0.95, -3.0, -2.2, "aufschlag")))

    # ---- die Schöße dazu: hinten und an den Seiten lang, vorn offen
    k.piece("s_tails")
    box(m, k.on("skirt_b"), -3.55, 3.55, -0.5, 5.3, -0.36, 0.36, "rock")
    b = k.on("skirt_b2")
    box(m, b, -3.7, 3.7, 0, 5.4, -0.38, 0.38, "rock_saum")
    for s, sx in (("r", -1), ("l", 1)):
        b = k.on(f"tasset_{s}")
        box(m, b, -0.4, 0.4, -0.6, 5.9, -2.9, 2.9, "rock")
        box(m, b, -0.55, 0.55, -0.6, 5.9, -3.4, -2.6, "aufschlag")
        box(m, k.small(b), 0.42 * sx - 0.12, 0.42 * sx + 0.12, 1.2, 3.0, -1.7, 1.3, "aufschlag")      # die Taschenklappe
        q = k.sub(b, "2", (0, 5.7, 0), (0, 0, 2 * sx))
        box(m, q, -0.38, 0.38, 0, 5.1, -2.9, 3.0, "rock_saum")
        box(m, q, -0.52, 0.52, 0, 5.2, -3.4, -2.6, "aufschlag")

    def both(name, fn):
        k.piece(name)
        mirror(fn)

    def torn(s, sx):                                                                            # kurze, abgerissene Ärmel; am Handgelenk ein Lederband
        a = k.on(f"arm_{s}")
        m.cube(a, (-2, -1.6, -2), (4, 4.6, 4), "hemd", inflate=0.16)
        box(m, a, -2.34, 2.34, 2.0, 4.0, -2.34, 2.34, "hemd_riss")
        f = k.on(f"forearm_{s}")
        box(m, f, -2.1, 2.1, 2.7, 4.7, -2.1, 2.1, "bracer")
    both("a_torn", torn)

    def ringel(s, sx):                                                                          # geringelte Ärmel, bis zum Ellenbogen aufgekrempelt
        a = k.on(f"arm_{s}")
        m.cube(a, (-2, -1.6, -2), (4, 6.2, 4), "ringel", inflate=0.16)
        box(m, a, -2.42, 2.42, 3.5, 4.9, -2.42, 2.42, "ringel_rand")
        f = k.on(f"forearm_{s}")
        box(m, f, -2.08, 2.08, 3.3, 4.7, -2.08, 2.08, "bracer")
    both("a_stripes", ringel)

    def rock(s, sx):                                                                            # Ärmel mit breiten Stulpen und Spitze darunter
        a = k.on(f"arm_{s}")
        m.cube(a, (-2, -1.6, -2), (4, 7, 4), "rock", inflate=0.14)
        f = k.on(f"forearm_{s}")
        m.cube(f, (-2, -0.6, -2), (4, 5, 4), "rock", inflate=0.06)
        box(m, f, -2.55, 2.55, 1.6, 4.3, -2.55, 2.55, "aufschlag")
        box(m, f, -2.2, 2.2, 4.2, 5.3, -2.2, 2.2, "ruffle")
        sbox(m, k.small(f), sx, 2.5, 2.75, 2.4, 3.0, -0.3, 0.3, "trim_plate")
    both("a_coat", rock)

    def shoe(f, mat: str = "schuh", toe: float = 3.6):
        box(m, f, -1.72, 1.72, -0.6, 1.5, -1.85, 1.9, mat)
        box(m, f, -1.62, 1.62, 0.15, 1.5, -toe, -1.75, mat)

    def wraps(s, sx):                                                                           # geflickte Hose, die Waden mit Lappen umwickelt
        t, q = k.on(f"thigh_{s}"), k.on(f"shin_{s}")
        m.cube(t, (-2, -0.6, -2), (4, 7, 4), "hose_alt", inflate=-0.06)
        m.cube(q, (-2, -0.6, -2), (4, 6, 4), "wickel", inflate=-0.16)
        box(m, q, -2.1, 2.1, -1.1, 0.8, -2.1, 2.1, "hose_alt")
        e = k.small(q)
        for i, r in enumerate((17, -17)):
            box(m, k.sub(e, f"x{i}", (0, 3.0, 0), (0, 0, r)), -2.16, 2.16, -0.24, 0.24, -2.10 - 0.03 * i, 2.10 + 0.03 * i, "strap_plain")
        if sx > 0:
            box(m, k.sub(k.small(t), "p", (0.1, 4.4, -2.02), (0, 0, 9)), -1.2, 1.2, -1.2, 1.1, -0.1, 0.1, "flicken_a")
        shoe(k.on(f"foot_{s}"))
    both("l_wraps", wraps)

    def slops(s, sx):                                                                           # weite Pumphosen bis unters Knie, geringelte Strümpfe, Schnallenschuhe
        t, q = k.on(f"thigh_{s}"), k.on(f"shin_{s}")
        m.cube(t, (-2, -0.6, -2), (4, 7, 4), "pump", inflate=0.22)
        box(m, t, -2.62, 2.62, 1.6, 6.0, -2.62, 2.62, "pump")
        box(m, q, -2.5, 2.5, -1.3, 1.1, -2.5, 2.5, "pump_saum")
        m.cube(q, (-2, -0.6, -2), (4, 6, 4), "strumpf", inflate=-0.34)
        f = k.on(f"foot_{s}")
        shoe(f)
        box(m, k.small(f), -0.8, 0.8, -0.1, 0.7, -2.5, -1.7, "trim_plate")
    both("l_slops", slops)

    def cuffs(s, sx):                                                                           # hohe Stiefel mit breiten Stulpen
        t, q = k.on(f"thigh_{s}"), k.on(f"shin_{s}")
        m.cube(t, (-2, -0.6, -2), (4, 7, 4), "hose_fein", inflate=-0.08)
        m.cube(q, (-2, -0.6, -2), (4, 6, 4), "stiefel", inflate=-0.10)
        box(m, q, -2.72, 2.72, -1.5, -0.5, -2.72, 2.72, "stulpe_rand")
        box(m, q, -2.5, 2.5, -0.8, 1.3, -2.5, 2.5, "stulpe")
        box(m, q, -2.25, 2.25, 1.1, 2.2, -2.25, 2.25, "stulpe")
        f = k.on(f"foot_{s}")
        shoe(f, "stiefel", 3.9)
        box(m, f, -1.5, 1.5, 1.0, 1.52, 0.7, 2.1, "strap_plain")
        box(m, k.small(q), -2.05, 2.05, 4.2, 4.8, -2.05, 2.05, "strap_plain")
    both("l_cuffs", cuffs)


# =============================================================================================
# Umhänge und Gepäck
# =============================================================================================

def umhang(k: Kit) -> None:
    """Zerrissener Umhang: hängt an derselben Kette wie der Umhang der Ritter und weht wie er."""
    m = k.m
    k.piece("c_rag")
    b = k.on("chest")
    box(m, b, -4.9, 4.9, -8.1, -6.1, -2.7, 3.3, "umhang")
    box(m, b, -3.6, 3.6, -8.8, -7.6, -1.7, 3.1, "umhang")
    mirror(lambda s, sx: (m.bone(f"{b}_s{s}", b, pivot=(4.4 * sx, -7.2, 0.2), rotation=(0, 0, -24 * sx)), sbox(m, f"{b}_s{s}", sx, -1.0, 2.2, -0.9, 1.7, -2.7, 2.9, "umhang")))
    q = k.sub(b, "spange", (0.0, -6.7, -2.8), (90, 0, 0))
    octa(m, q, -0.1, 0.5, 0.95, "trim_plate")
    m.bone("c_cape1", "chest", pivot=(0, -6.0, 2.95), rotation=(6, 0, 0))                         # die Kette gehört keinem Stück: Auch der Umhang der Elster hängt daran
    m.bone("c_cape2", "c_cape1", pivot=(0, 6.9, 0), rotation=(1, 0, 0))
    m.bone("c_cape3", "c_cape2", pivot=(0, 6.9, 0), rotation=(1, 0, 0))
    oben, mitte, unten = (k.on(f"c_cape{i}") for i in (1, 2, 3))
    box(m, oben, -4.5, 4.5, -0.4, 7.0, 0.0, 0.55, "umhang")
    for i, (x0, x1, ln, z) in enumerate(((-4.6, -1.9, 6.9, 0.05), (-2.1, 0.9, 7.1, -0.05), (0.7, 2.9, 6.6, 0.07), (2.7, 4.7, 7.0, -0.03))):       # vier Bahnen, unten verschieden lang abgerissen
        box(m, mitte, x0, x1, 0.0, ln, z, z + 0.5, "umhang" if i not in (2,) else "umhang_riss")
    for x0, x1, ln, z in ((-4.5, -2.1, 3.4, 0.07), (-2.0, 0.8, 5.4, -0.03), (2.9, 4.6, 4.4, -0.01)):
        box(m, unten, x0, x1, 0.0, ln, z, z + 0.46, "umhang_riss")


def gepaeck(k: Kit) -> None:
    m = k.m

    # ---- ein kurzer Kragen mit Zacken, die Kapuze liegt im Nacken
    k.piece("p_mantle")
    b = k.on("chest")
    box(m, b, -4.8, 4.8, -7.9, -4.9, -2.95, 3.0, "umhang")
    box(m, b, -3.3, 3.3, -8.6, -7.4, -2.4, 2.6, "umhang")
    box(m, b, -3.0, 3.0, -8.9, -5.6, 2.4, 4.3, "umhang")
    for i, (x, r) in enumerate(((-3.6, 3), (-1.3, -4), (1.1, 5), (3.5, -3))):
        for z, tag in ((-2.88, "v"), (2.93, "h")):
            box(m, k.sub(b, f"z{tag}{i}", (x, -5.0, z), (0, 0, 45 + r)), -0.85, 0.85, -0.85, 0.85, -0.16, 0.16, "umhang")
    mirror(lambda s, sx: (m.bone(f"{b}_s{s}", b, pivot=(4.5 * sx, -7.0, 0.1), rotation=(0, 0, -22 * sx)), sbox(m, f"{b}_s{s}", sx, -1.0, 2.1, -0.8, 2.3, -2.6, 2.7, "umhang")))

    # ---- der Beutesack über der Schulter: prall, geflickt, oben schaut ein Kelch heraus
    k.piece("k_loot")
    b = k.on("chest", pivot=(0.5, -3.4, 2.9), rotation=(4, 0, 9))
    box(m, b, -3.0, 3.0, -2.9, 5.2, 0.0, 4.4, "sack")
    box(m, b, -3.7, 3.7, -1.3, 4.3, 0.4, 4.0, "sack")
    box(m, b, -2.4, 2.4, -0.8, 4.0, 4.2, 5.3, "sack")
    box(m, b, -1.3, 1.3, -4.3, -2.7, 0.9, 3.5, "sack")
    box(m, b, -1.55, 1.55, -3.3, -2.8, 0.7, 3.7, "rope_coil")
    box(m, k.small(b), 0.2, 2.2, 0.6, 2.6, 5.2, 5.42, "flicken_b")
    q = k.sub(b, "kelch", (-0.5, -4.3, 2.0), (-10, 0, -16))
    octa(m, q, -1.0, 0.6, 0.42, "ring", False)
    octa(m, q, -2.7, -0.9, 1.05, "ring")
    q = k.sub(b, "strick", (-1.8, -2.9, 0.2), (0, 0, 34))
    box(m, q, -0.32, 0.32, -2.2, 0.6, -5.8, 0.3, "rope_coil")

    # ---- der Schlüsselbund eines Hauptmanns
    k.piece("k_keys")
    b = k.on("hips", pivot=(-3.9, -0.5, -1.3), rotation=(0, 0, 7))
    for y0, y1, z0, z1 in ((-0.2, 0.05, -0.75, 0.75), (1.35, 1.6, -0.75, 0.75), (0.0, 1.4, -1.0, -0.72), (0.0, 1.4, 0.72, 1.0)):
        box(m, b, -0.72, -0.44, y0, y1, z0, z1, "iron")
    f = k.small(b)
    for i, (r, ln, mat) in enumerate(((16, 2.9, "iron"), (-2, 3.3, "ring"), (-20, 2.7, "iron"))):
        q = k.sub(f, f"k{i}", (-0.6, 1.4, 0), (r, 0, 2 - 3 * i))
        box(m, q, -0.14, 0.14, 0, ln, -0.16, 0.16, mat)
        box(m, q, -0.12, 0.12, ln - 0.9, ln, 0.1, 0.72, mat)

    # ---- Kette aus Zähnen und Münzen
    k.piece("e_teeth")
    b = k.small(k.on("chest"))
    for i in range(7):
        x = -2.4 + 0.8 * i
        q = k.sub(b, f"c{i}", (x, -6.2 + 1.9 * (1 - (x / 2.4) ** 2), -2.42), (0, 0, -x * 7))
        if i == 3:
            octa(m, k.sub(q, "m", (0, 0.5, 0), (90, 0, 0)), -0.15, 0.2, 0.72, "ring")
        else:
            box(m, q, -0.24, 0.24, 0, 0.9, -0.22, 0.22, "tooth")
            box(m, q, -0.13, 0.13, 0.8, 1.5, -0.13, 0.13, "tooth")

    # ---- Halseisen und Handschellen der Gefangenen, an der rechten ein Rest Kette
    k.piece("i_irons")
    octa(m, k.on("neck"), -0.9, 0.5, 2.55, "iron_rost")
    q = k.sub("i_irons_neck", "oese", (0, -0.2, -2.5))
    box(m, q, -0.45, 0.45, -0.2, 0.9, -0.55, 0.1, "iron_rost")
    for s, sx in (("r", -1), ("l", 1)):
        b = k.on(f"forearm_{s}")
        box(m, b, -2.35, 2.35, 3.1, 4.7, -2.35, 2.35, "iron_rost")
        box(m, b, -2.5, 2.5, 3.7, 4.1, -2.5, 2.5, "iron_rost")
    q = k.sub("i_irons_forearm_r", "kette", (2.3, 3.9, 0.0), (0, 0, -84))
    for i in range(4):
        p = k.sub(q, f"g{i}", (0, 0.8 * i, 0), (0, 90 * (i % 2), 0))
        box(m, p, -0.42, 0.42, 0, 1.1, -0.15, 0.15, "iron_rost")


# =============================================================================================
# Farben
# =============================================================================================

def punkte(key: str, dot: str, base: float):
    """Kopftuch mit hellen Tupfen."""
    cl = P.cloth(key, base, 0.18, 1.3)

    def paint(ctx):
        if ctx.face in P.SIDES + ("top",) and (ctx.s % 6, ctx.t % 4) in ((1, 1), (4, 3)):
            return tone(ctx.pal[dot], 0.52 + P.grain(ctx, 47) * 0.05)
        return cl(ctx)
    return paint


def ringel(first: str, second: str, width: float, base: float = 0.50):
    """Waagerechte Streifen, die um den ganzen Leib laufen."""
    a, b = P.cloth(first, base, 0.14, 1.8), P.cloth(second, base + 0.08, 0.14, 1.8)
    return lambda ctx: (a if math.floor((ctx.world[1] + 60) / width) % 2 else b)(ctx)


def schmutz(under, key: str = "hide", amount: float = 0.5, seed: int = 171):
    """Flecken und Schweißränder auf hellem Tuch."""
    def paint(ctx):
        col = under(ctx)
        if col is None:
            return None
        x, y, z = ctx.world
        n = noise3(x * 0.42, y * 0.34, z * 0.42, seed)
        if n > 0.60:
            return tone(ctx.pal["linen"], 0.39 + 0.05 * P.grain(ctx, seed))
        return col
    return paint


def flicken(key: str, base: float):
    """Ein aufgesetzter Flicken mit groben hellen Stichen."""
    cl = P.cloth(key, base, 0.08, 1.6)

    def paint(ctx):
        p = P.Pos(ctx)
        if ctx.face in P.SIDES and min(p.l, p.r, p.t, p.b) < 0.5 - 1e-6 and (ctx.s + ctx.t) % 3 != 0:
            return tone(ctx.pal["linen"], 0.74)
        return cl(ctx)
    return paint


def materials() -> dict:
    out = F.materials()
    lea = P.leather
    hem = lambda sides, w, key, v: ((sides, w, key, v),)  # noqa: E731
    out.update({
        # Köpfe
        "rag": punkte("field", "linen", 0.50), "rag_band": P.cloth("field", 0.42, 0.20, 0.9), "rag_end": P.cloth("field", 0.50, 0.16, 1.0, hem=hem("b", 0.5, "linen", 0.6)),
        "scarf": P.cloth("charge", 0.36, 0.22, 1.1), "hat": F.coat("hide", 0.40), "hat_dent": lea("hide", 0.24), "hat_band": P.cloth("field", 0.52, 0.06, 2.0, hem=hem("tb", 0.5, "trim", 0.62)),
        "quill": F.plume("charge"), "quill_tip": F.plume("border"), "ring": P.plate("trim", None, 0.64, rnd=0.16, worn=0.25),
        # Leib
        "hemd": schmutz(P.cloth("linen", 0.50, 0.18, 1.5)), "hemd_saum": schmutz(F.ragged("linen", 0.44, 2.4)), "hemd_riss": schmutz(F.ragged("linen", 0.46, 1.5)),
        "weste": F.coat("leather", 0.44), "flicken_a": flicken("charge", 0.42), "flicken_b": flicken("field", 0.44),
        "ringel": ringel("field", "linen", 1.5), "ringel_rand": P.cloth("linen", 0.62, 0.16, 1.2, hem=hem("b", 0.5, "field", 0.5)),
        "rock": P.cloth("field", 0.44, 0.15, 2.4), "aufschlag": P.cloth("border", 0.40, 0.12, 2.0, hem=hem("lrtb", 0.5, "trim", 0.62)),
        "hose_alt": P.cloth("cloth", 0.44, 0.16, 1.4), "hose_fein": P.cloth("cloth", 0.40, 0.14, 1.6), "wickel": ringel("linen", "leather", 0.9, 0.40), "schuh": lea("hide", 0.36, stitch="t"),
        "pump": P.cloth("cloth", 0.48, 0.22, 1.2), "pump_saum": F.ragged("cloth", 0.44, 0.9), "strumpf": ringel("charge", "linen", 1.1, 0.46),
        "stiefel": lea("hide", 0.36), "stulpe": lea("hide", 0.46, stitch="t"), "stulpe_rand": lea("leather", 0.44, stitch="b"),
        "rock_saum": P.cloth("field", 0.42, 0.16, 2.4, hem=hem("b", 1.0, "border", 0.42) + hem("b", 1.5, "trim", 0.60)),
        # Umhang, Gepäck, Eisen
        "umhang": P.cloth("border", 0.42, 0.18, 2.2), "umhang_riss": F.ragged("border", 0.40, 2.2), "sack": schmutz(P.cloth("linen", 0.42, 0.22, 2.0, weave=0.10)), "rope_coil": F.rope,
        "strap_plain": lea("hide", 0.36, stitch="tb"), "iron_rost": P.plate("mail", None, 0.42, rnd=0.18, worn=0.45),
    })
    out.update(truppen_diebe.materials())
    return out


#: Farben je Räuber (Töne wie bei den Reichen; field, charge und border: ein Farbstoff oder einer der Erdtöne für Tuch)
PALETTES = {
    "bandit0": dict(field="moss", charge="ochre", border="moss", trim="copper", steel="dark", leather="brown", hide="brown", fur="wolf", cloth="brown", gem="topaz"),
    "bandit1": dict(field="wine", charge="grey", border="brown", trim="iron", steel="dark", leather="tan", hide="brown", fur="bear", cloth="grey", gem="topaz"),
    "bandit2": dict(field="night", charge="red", border="grey", trim="iron", steel="dark", leather="black", hide="black", fur="wolf", cloth="moss", gem="ruby"),
    "captain0": dict(field="red", charge="white", border="black", trim="gold", steel="bright", leather="brown", hide="black", fur="black", cloth="night", gem="ruby"),
    "captain1": dict(field="green", charge="orange", border="brown", trim="bronze", steel="warm", leather="brown", hide="brown", fur="wolf", cloth="brown", gem="topaz"),
    "captain2": dict(field="black", charge="yellow", border="wine", trim="gold", steel="dark", leather="red", hide="black", fur="bear", cloth="wine", gem="ruby"),
    "captain3": dict(field="blue", charge="red", border="black", trim="silver", steel="bright", leather="tan", hide="black", fur="white", cloth="grey", gem="sapphire"),
    "captain4": dict(field="night", charge="purple", border="grey", trim="iron", steel="dark", leather="black", hide="black", fur="wolf", cloth="night", gem="amethyst"),
    "pirate0": dict(field="blue", charge="red", border="brown", trim="gold", steel="dark", leather="brown", hide="brown", fur="bear", cloth="ochre", gem="ruby"),
    "pirate1": dict(field="red", charge="blue", border="grey", trim="gold", steel="dark", leather="red", hide="black", fur="black", cloth="grey", gem="emerald"),
    "pirate2": dict(field="black", charge="orange", border="moss", trim="copper", steel="dark", leather="tan", hide="brown", fur="wolf", cloth="wine", gem="topaz"),
    "corsair": dict(field="red", charge="white", border="black", trim="gold", steel="bright", leather="brown", hide="black", fur="black", cloth="night", gem="ruby"),
    **truppen_diebe.PALETTES,
}

#: wer → feste Stücke, Auswahl (je Zeile eines, „+“ verbindet, was zusammengehört), Kampfart (Bewegungen)
ROLES = {
    "bandit": dict(wear=("n_hands", "wp_hatchet"), pick=(
        ("t_rags+v_vest+a_torn+n_arms", "t_jerkin+a_shirt", "t_rags+a_torn+n_arms+e_teeth", "t_pelt+n_chest+n_arms+a_wraps", "t_rags+v_vest+a_torn+n_arms", "t_gamb+a_quilt"),
        ("b_belt", "b_belt+s_strips", "b_wide+s_fur", "b_belt", "b_wide"), ("l_wraps", "l_wraps", "l_hose", "l_fur"),
        ("h_rag", "h_hood+f_scarf", "h_fur", "h_rag+f_scarf", "h_hood", "", "h_kettle"), ("p_mantle", "", "c_rag", "", "p_left", ""), ("k_pack", "k_knives", "", "k_knives+k_pack"), ("", "", "f_ring"))),
    "bandit_archer": dict(wear=("n_hands", "wp_bow", "k_quiver", "b_belt"), pick=(
        ("t_jerkin+a_shirt", "t_rags+v_vest+a_torn+n_arms", "t_jerkin+a_torn+n_arms"), ("s_strips", "", "s_strips"), ("l_wraps", "l_hose", "l_wraps"),
        ("h_hood+f_scarf", "h_hood", "h_rag", "h_fur", "h_hood+f_scarf"), ("", "p_mantle", "x_feather", ""))),
    "pirate": dict(wear=("b_sash", "l_slops", "n_hands", "wp_cutlass"), pick=(
        ("t_stripes+a_stripes+n_arms", "t_stripes+v_vest+a_stripes+n_arms", "t_rags+v_vest+a_torn+n_arms+e_teeth", "n_chest+n_arms+v_vest+a_wraps", "t_stripes+a_stripes+n_arms"),
        ("h_rag", "h_rag", "h_rag+f_scarf", "", "h_rag"), ("f_ring", "", "f_ring"), ("", "k_knives", ""))),
    "pirate_captain": dict(wear=("t_rags", "v_coat", "a_coat", "b_wide", "s_tails", "l_cuffs", "n_hands", "h_slouch", "x_quill", "f_ring", "wp_cutlass"), pick=(("e_teeth", "e_chain"),)),
    **truppen_diebe.ROLES,
}
#: die Hauptleute der gesuchten Banden: je Gesicht ein festes Aussehen, damit der Steckbrief stimmt (die ersten drei gab es schon vor 2.0)
CAPTAINS = (
    # der Geck: geschlitztes Wams, Schlapphut mit weißer Feder, gezwirbelter Bart
    dict(wear="t_slash a_puff b_sash l_cuffs g_glove c_rag p_left h_slouch x_quill f_ring wp_sword k_sheath k_keys", face="m2", hair="tail", beard="stache", scars="scar_cheek", people=3, palette="captain0"),
    # der Wilderer: Lederwams, Pelz auf den Schultern, rotes Haar, ein Auge
    dict(wear="t_jerkin a_shirt b_belt s_strips l_cuffs g_glove p_fur h_slouch x_quill e_teeth wp_sword k_sheath k_pack", face="m1", hair="long", beard="full", scars="scar_eye", people=4, palette="captain1"),
    # der Söldner: schwarz und gelb, Brigantine, kahl unter dem Kopftuch
    dict(wear="t_brig a_mail b_wide s_mail l_cuffs g_glove p_left c_rag h_rag f_ring wp_sword k_sheath k_keys", face="m3", hair="bald", beard="goat", scars="scar_brow scar_nose", people=5, palette="captain2"),
    # der Alte: Wolfspelz auf bloßer Haut, Fellmütze, ein Bart bis zur Brust
    dict(wear="t_pelt n_chest n_arms a_wraps b_wide s_fur l_fur n_hands h_fur e_teeth wp_sword k_sheath", face="m6", hair="long", beard="long", scars="", people=6, palette="captain1"),
    # der Herr im gestohlenen Rock, samt Amtskette
    dict(wear="t_rags v_coat a_coat b_sash s_tails l_cuffs g_glove h_slouch x_quill e_chain wp_sword k_sheath k_keys", face="m8", hair="curls", beard="stache", scars="", people=1, palette="captain3"),
    # der Schatten: schwarzes Leder, Kapuze, Messer über der Brust
    dict(wear="t_dark a_dark b_belt s_dark l_dark g_glove c_rag h_hood k_knives wp_sword k_sheath", face="m2", hair="short", beard="goat", scars="scar_burn", people=0, palette="captain4"),
    # der Bulle: offene Weste über nackter Brust, kahl, Bart wie eine Schaufel
    dict(wear="n_chest n_arms v_vest a_wraps b_wide s_strips l_cuffs n_hands p_left f_ring wp_sword k_sheath k_keys", face="m7", hair="bald", beard="full", scars="scar_cheek scar_eye", people=2, palette="captain2"),
    # der Deserteur: noch im Harnisch seines alten Herrn
    dict(wear="t_plate a_plate b_belt s_coat l_knee g_steel h_kettle c_rag wp_sword k_sheath", face="m3", hair="short", beard="stache", scars="scar_brow", people=7, palette="captain0"),
    # der Fuchs: grünes Barett mit drei Federn, Kragen aus Zacken, Horn am Gürtel
    dict(wear="t_gamb a_quilt b_belt s_coat l_cuffs g_glove p_mantle h_beret x_feathers wp_sword k_sheath k_horn", face="m1", hair="curls", beard="goat", scars="", people=8, palette="captain1"),
)
#: was sie am Kopf bedeckt (zu den Listen aus troops.json dazu): das Haar oben, das ganze Haar, den Bart
COVERS_TOP = ("h_rag", "h_slouch")
COVERS_HAIR = ("h_fur",) + truppen_diebe.COVERS_HAIR
COVERS_FACE = ("f_scarf",)


def dress(role: str, number: int = 0) -> list[str]:
    """Was einer trägt (für die Vorschau; im Spiel würfelt TroopLook.java)."""
    r = ROLES[role]
    wear = list(r["wear"])
    for i, row in enumerate(r["pick"]):
        wear += [p for p in row[(number * (i * 2 + 1) + i * (number // 3)) % len(row)].split("+") if p]
    return wear


def hang(k: Kit, cloak: bool = True) -> None:
    """Hängt alle Stücke an ein Gerüst (``cloak=False``: ohne den Umhang, dessen Kette ein anderes Modell schon hat)."""
    waffen(k)
    koepfe(k)
    leib(k)
    gepaeck(k)
    if cloak:
        umhang(k)
    truppen_diebe.hang(k)


def build() -> tuple[Model, Kit]:
    m = Model("rogue", 256, 256)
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
    (target / "rogue.geo").write_bytes(geometry(m))
    (target / "rogue.json").write_text(json.dumps({
        "rogue": k.pieces, "fine": k.fine, "coversTop": list(COVERS_TOP), "coversHair": list(COVERS_HAIR), "coversFace": list(COVERS_FACE), "palettes": PALETTES,
        "captains": [{**c, "wear": c["wear"].split(), "scars": c["scars"].split()} for c in CAPTAINS],
        "roles": {r: {"wear": list(d["wear"]), "pick": [list(x) for x in d["pick"]], "moves": d.get("moves", "raub")} for r, d in ROLES.items()}}, ensure_ascii=False, indent=1) + "\n")
    pair = F.coded(m, materials(), F.shadows(k, [[p] for p in k.pieces], F.HELD))
    for part, img in zip("ab", pair):
        img.save(textures / "troop" / f"rogue_{part}.png", optimize=True)
    print(f"Räuber: {len(m.all_cubes())} Quader, {len(k.pieces)} Stücke")


if __name__ == "__main__":
    root = Path(__file__).resolve().parents[3] / "src/main/resources"
    run(root / "assets/kingdomsatwar/textures/entity", root)
