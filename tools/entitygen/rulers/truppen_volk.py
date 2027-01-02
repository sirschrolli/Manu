"""
Bürger, Dorfbewohner und Händler (seit 2.0): was die Leute im Alltag tragen – Kittel, Mieder und lange Röcke, Schürzen, Westen, Strohhut, Kopftuch, Haube, Bäckermütze, Grubenhelm,
Brille – und womit sie arbeiten: Spitzhacke, Hacke, Heugabel, Besen, Zange, Krug, Brot, Hirtenstab, Angel, Hackbeil, Kelle, Feder und Blatt, Blasrohr der Glasbläser.

Ein kleines Modell neben Kleiderschrank und Leuten, am selben Gerüst; was Räuber und eigene Soldaten haben (Weste, Pelzmütze, Hammer, Bartaxt, Pläne), wird mitbenutzt. Dazu, wer was trägt
(:data:`ROLES`, je Beruf eine Aufmachung für Männer und eine für Frauen), die Farbkästen (:data:`PALETTES`) und die Handgriffe (:data:`WORK`, Bewegungen aus truppen_alltag).

    PYTHONDONTWRITEBYTECODE=1 python3 -m tools.entitygen.rulers.truppen_volk          schreibt troop/civil.geo, civil.json und textures/entity/troop/civil_a/b.png
"""
from __future__ import annotations

import json
from pathlib import Path

from ..geometry import Model
from . import paint as P
from . import truppen_ball, truppen_eigen, truppen_farben as F, truppen_raeuber as R
from .parts import box, mirror, sbox
from .rig import SHIN, skeleton
from .truppen import Kit
from .waffen import octa, wrap


#: so viele Punkte höher steht, wer auf Stelzen geht (dieselbe Zahl in RevellerRenderer.STILTS)
STELZEN = 19.0


def koepfe(k: Kit) -> None:
    m = k.m
    k.piece("h_straw")                                                                          # Strohhut mit Band, die Krempe leicht gewellt
    b = k.on("head", pivot=(0, -6.7, 0), rotation=(-5, 0, 2))
    octa(m, b, -3.0, 0.0, 4.5, "stroh")
    octa(m, b, -3.7, -2.9, 3.7, "stroh")
    for a, r, t in ((0, 7.2, 0.0), (45, 7.0, -0.1)):
        q = k.sub(b, f"k{a}", (0, 0, 0), (0, a, 0))
        box(m, q, -r, r, -0.34 + t, 0.06 + t, -3.1, 3.1, "stroh_rand")
        box(m, q, -3.1, 3.1, -0.36 + t, 0.04 + t, -r, r, "stroh_rand")
    octa(m, b, -1.15, -0.3, 4.7, "band")

    k.piece("h_kerchief")                                                                       # Kopftuch einer Bäuerin, unter dem Kinn geknotet
    b = k.on("head", rotation=(-4, 0, 0))
    box(m, b, -3.74, 3.74, -8.0, -5.5, -3.3, 3.8, "tuch")
    box(m, b, -2.9, 2.9, -8.5, -7.9, -2.3, 3.0, "tuch")
    mirror(lambda s, sx: (sbox(m, b, sx, 3.15, 3.95, -6.3, -0.9, -2.9, 3.6, "tuch"), sbox(m, b, sx, 1.5, 3.7, -1.3, -0.3, -3.1, -1.6, "tuch")))
    box(m, b, -3.8, 3.8, -6.3, 0.4, 2.7, 4.1, "tuch")
    q = k.sub(b, "zipfel", (0, 0.1, 3.7), (-14, 0, 45))
    box(m, q, -2.1, 2.1, -2.1, 2.1, -0.2, 0.25, "tuch")
    q = k.sub(k.small(b), "knoten", (0, -0.2, -3.0), (-10, 0, 0))
    box(m, q, -0.8, 0.8, -0.5, 0.6, -0.5, 0.4, "tuch")
    for sx in (-1, 1):
        box(m, k.sub(q, "r" if sx < 0 else "l", (0.3 * sx, 0.4, 0), (0, 0, -24 * sx)), -0.45, 0.45, 0, 1.8, -0.15, 0.15, "tuch")

    k.piece("h_wimple")                                                                         # Gebende: weißes Leinen um Kopf und Kinn
    b = k.on("head")
    box(m, b, -3.72, 3.72, -7.9, -5.7, -3.72, 3.8, "leinen")
    box(m, b, -3.0, 3.0, -8.4, -7.8, -2.8, 3.1, "leinen")
    mirror(lambda s, sx: sbox(m, b, sx, 3.0, 3.85, -5.9, 0.3, -2.6, 3.7, "leinen"))
    box(m, b, -3.8, 3.8, -5.9, 1.4, 2.7, 4.0, "leinen")
    box(m, b, -3.3, 3.3, -0.9, 0.9, -3.3, -1.0, "leinen")
    box(m, b, -3.9, 3.9, -6.9, -5.9, -3.95, 3.95, "haubenband")

    k.piece("h_bake")                                                                           # die weiche Mütze des Bäckers
    b = k.on("head", pivot=(0, -7.0, 0), rotation=(-6, 0, 7))
    box(m, b, -3.8, 3.8, -0.6, 0.9, -3.8, 3.8, "leinen")
    octa(m, b, -2.3, -0.5, 4.9, "leinen")
    octa(m, b, -3.1, -2.1, 3.9, "leinen")
    octa(m, k.sub(b, "bausch", (-2.6, -1.0, 0.8), (0, 0, -18)), -1.3, 0.8, 2.9, "leinen")

    k.piece("h_felt")                                                                           # Filzkappe, der Zipfel fällt nach vorn
    b = k.on("head", pivot=(0, -6.9, 0), rotation=(-5, 0, 0))
    box(m, b, -3.85, 3.85, -0.5, 0.9, -3.85, 3.85, "kappe_rand")
    box(m, b, -3.5, 3.5, -2.3, -0.3, -3.5, 3.6, "kappe")
    q = k.sub(b, "zipfel", (0, -2.0, 0.4), (30, 0, 8))
    box(m, q, -2.5, 2.5, -2.3, 0.6, -2.6, 2.2, "kappe")
    q = k.sub(q, "2", (0, -2.0, -0.6), (42, 0, 0))
    box(m, q, -1.4, 1.4, -2.0, 0.6, -1.5, 1.3, "kappe")

    k.piece("h_wreath")                                                                         # Blumenkranz vom Dorffest, hinten hängen Bänder herunter
    b = k.on("head", pivot=(0, -6.4, 0), rotation=(-7, 0, 0))
    for a in (0, 90):
        q = k.sub(b, f"r{a}", (0, 0, 0), (0, a, 0))
        for sx in (-1, 1):
            box(m, q, *sorted((3.65 * sx, 4.25 * sx)), -0.45, 0.35, -4.1, 4.1, "laub")
    blumen = ("bluete_w", "bluete_r", "bluete_g", "bluete_b")
    for i in range(12):
        q = k.sub(k.sub(b, f"b{i}", (0, 0, 0), (0, 30 * i + 8, 0)), "k", (0, -0.25 + 0.25 * (i % 2), -4.25 - 0.35 * (i % 3 == 1)), (12, 0, 18 * (i % 3) - 18))
        r = (0.95, 0.72, 0.84)[i % 3]
        box(m, q, -r, r, -r, r, -0.45, 0.25, blumen[(i * 5) % 4])
        box(m, q, -0.34, 0.34, -0.34, 0.34, -0.65, 0.0, "bluete_g" if (i * 5) % 4 != 2 else "bluete_w")
    for i, x in enumerate((-1.5, 0.0, 1.5)):
        q = k.sub(b, f"band{i}", (x, 0.2, 4.1), (-10 + 4 * (i % 2), 0, 5 * (i - 1)))
        box(m, q, -0.5, 0.5, 0.0, 6.8 - 1.1 * (i % 2), -0.1, 0.1, ("band", "bluete_w", "schal")[i])

    k.piece("x_blossoms")                                                                       # Blüten ringsum auf dem Band des Strohhuts (die Gärtnerin)
    b = k.on("head", pivot=(0, -6.7, 0), rotation=(-5, 0, 2))
    for i in range(14):
        q = k.sub(k.sub(b, f"b{i}", (0, 0, 0), (0, 360 / 14 * i + 6, 0)), "k", (0, -1.0 - 0.45 * (i % 2), -4.9), (-18, 0, 14 * (i % 3) - 14))
        r = (1.05, 0.78, 0.92)[i % 3]
        box(m, q, -r, r, -r, r, -0.5, 0.25, blumen[(i * 3 + i // 4) % 4])
        box(m, q, -0.38, 0.38, -0.38, 0.38, -0.72, 0.0, "bluete_g" if (i * 3 + i // 4) % 4 != 2 else "bluete_w")
        if i % 2:
            box(m, k.sub(q, "blatt", (0.9, 0.9, 0.1), (0, 0, 40)), -0.5, 1.3, -0.45, 0.45, -0.12, 0.12, "laub")

    k.piece("h_jester")                                                                         # die Kappe eines Gauklers: zwei Farben, zwei Hörner, an jedem ein Glöckchen
    b = k.on("head", pivot=(0, -6.6, 0), rotation=(-5, 0, 0))
    for sx, mat in ((-1, "kappe"), (1, "mieder")):
        box(m, b, *sorted((0.0, 3.95 * sx)), -2.1, 1.5, -3.95, 3.95, mat)
        box(m, b, *sorted((0.0, 3.3 * sx)), -3.1, -1.9, -3.2, 3.3, mat)
        q = k.sub(b, "hr" if sx < 0 else "hl", (2.1 * sx, -2.2, 0.2), (0, 0, 52 * sx))
        box(m, q, -1.9, 1.9, -3.4, 0.9, -1.9, 1.9, mat)
        q = k.sub(q, "2", (0, -3.1, 0), (0, 0, 46 * sx))
        box(m, q, -1.3, 1.3, -3.3, 0.5, -1.3, 1.3, mat)
        q = k.sub(q, "3", (0, -3.0, 0), (0, 0, 34 * sx))
        box(m, q, -0.75, 0.75, -2.4, 0.4, -0.75, 0.75, mat)
        box(m, q, -0.85, 0.85, -3.8, -2.2, -0.85, 0.85, "ring")
        box(m, b, *sorted((3.3 * sx, 4.1 * sx)), 1.2, 4.6, -2.0, 2.4, mat)
    for i in range(5):
        q = k.sub(b, f"z{i}", (-3.1 + 1.55 * i, 1.4, -3.95), (0, 0, 45))
        box(m, q, -0.75, 0.75, -0.75, 0.75, -0.12, 0.3, "kappe" if i % 2 else "mieder")

    k.piece("h_mine")                                                                           # der lederne Grubenhelm mit einer Kerze in Lehm
    b = k.on("head", rotation=(-3, 0, 0))
    box(m, b, -3.9, 3.9, -7.4, -5.6, -3.95, 3.95, "grubenleder")
    box(m, b, -3.5, 3.5, -8.7, -7.2, -3.5, 3.5, "grubenleder")
    box(m, b, -0.5, 0.5, -9.0, -5.9, -3.9, 3.9, "iron")
    box(m, b, -4.4, 4.4, -6.0, -5.5, -5.0, 4.4, "grubenleder")
    q = k.sub(b, "kerze", (0, -7.0, -4.3))
    box(m, q, -0.9, 0.9, -0.3, 0.8, -0.7, 0.7, "lehm")
    octa(m, q, -2.5, -0.2, 0.46, "wachs", False)
    box(m, q, -0.28, 0.28, -3.6, -2.5, -0.28, 0.28, "flame")

    k.piece("x_specs")                                                                          # eine Brille aus Draht, auf die Nase geklemmt
    b = k.small(k.on("head", pivot=(0, -3.6, -3.72)))
    for sx in (-1, 1):
        for x0, x1, y0, y1 in ((0.55, 2.75, -1.15, -0.85), (0.55, 2.75, 0.85, 1.15), (0.45, 0.75, -0.9, 0.9), (2.55, 2.85, -0.9, 0.9)):
            sbox(m, b, sx, x0, x1, y0, y1, -0.16, 0.06, "ring")
    box(m, b, -0.5, 0.5, -0.35, -0.05, -0.3, 0.0, "ring")


def leib(k: Kit) -> None:
    m = k.m
    k.piece("t_tunic")                                                                          # Kittel bis zum Knie, am Hals geschnürt
    b = k.on("chest")
    box(m, b, -4.05, 4.05, -7.0, 0.15, -2.35, 2.35, "kittel")
    box(m, b, -2.6, 2.6, -7.7, -6.7, -2.1, 2.2, "kittel_rand")
    box(m, b, -0.55, 0.55, -6.6, -3.6, -2.5, -2.3, "leinen")
    f = k.small(b)
    for i in range(2):
        box(m, k.sub(f, f"l{i}", (0, -5.6 + 1.3 * i, -2.55), (0, 0, 24 if i else -24)), -0.8, 0.8, -0.13, 0.13, -0.08, 0.08, "strap_plain")
    b = k.on("belly")
    box(m, b, -3.8, 3.8, -4.9, 0.6, -2.28, 2.28, "kittel")
    k.piece("s_tunic")
    for part in ("skirt_f", "skirt_b"):
        box(m, k.on(part), -3.35, 3.35, -0.4, 4.9, -0.36, 0.36, "kittel_saum")
    mirror(lambda s, sx: box(m, k.on(f"tasset_{s}"), -0.4, 0.4, -0.6, 4.6, -2.85, 2.85, "kittel_saum"))

    k.piece("t_bodice")                                                                         # Bluse und geschnürtes Mieder
    b = k.on("chest")
    box(m, b, -3.85, 3.85, -6.9, 0.1, -2.2, 2.2, "leinen")
    box(m, b, -3.2, 3.2, -5.3, -2.7, -2.85, -2.1, "leinen")
    box(m, b, -3.0, 3.0, -7.3, -6.5, -2.0, 2.1, "ruesche")
    box(m, b, -3.95, 3.95, -3.4, 0.3, -2.5, 2.45, "mieder")
    box(m, b, -3.35, 3.35, -3.6, -0.9, -2.95, -2.4, "mieder")
    mirror(lambda s, sx: sbox(m, b, sx, 2.1, 3.0, -7.2, -3.2, -2.4, 2.35, "mieder"))
    f = k.small(b)
    for i in range(3):
        box(m, k.sub(f, f"l{i}", (0, -2.9 + 1.1 * i, -3.02), (0, 0, 26 if i % 2 else -26)), -0.9, 0.9, -0.13, 0.13, -0.08, 0.1, "schnur")
    b = k.on("belly")
    box(m, b, -3.35, 3.35, -4.9, 0.6, -2.15, 2.15, "mieder")
    k.piece("s_dress")                                                                          # langer, weiter Rock
    for part in ("skirt_f", "skirt_b"):
        box(m, k.on(part), -3.7, 3.7, -0.6, 5.4, -0.42, 0.42, "kleid")
        box(m, k.on(part + "2"), -4.1, 4.1, -0.2, 6.2, -0.45, 0.45, "kleid_saum")
    for s, sx in (("r", -1), ("l", 1)):
        b = k.on(f"tasset_{s}")
        box(m, b, -0.42, 0.42, -0.7, 5.9, -3.1, 3.1, "kleid")
        box(m, k.sub(b, "2", (0.1 * sx, 5.6, 0), (0, 0, -3 * sx)), -0.45, 0.45, 0, 5.4, -3.5, 3.5, "kleid_saum")
    k.piece("b_cord")
    b = k.on("hips")
    box(m, b, -4.0, 4.0, -1.4, 1.7, -2.5, 2.5, "kleid")
    box(m, b, -4.15, 4.15, -1.7, -0.8, -2.75, 2.75, "schnur")

    k.piece("t_waist")                                                                          # Hemd, darüber eine Weste mit Knöpfen
    b = k.on("chest")
    box(m, b, -3.95, 3.95, -7.0, 0.1, -2.25, 2.25, "leinen")
    box(m, b, -2.5, 2.5, -7.9, -6.7, -2.1, 2.1, "leinen")
    box(m, b, -4.2, 4.2, -7.0, 0.4, 1.7, 2.6, "weste2")
    mirror(lambda s, sx: sbox(m, b, sx, 0.75, 4.25, -6.9, 0.4, -2.62, 2.5, "weste2"))
    f = k.small(b)
    for i in range(4):
        box(m, f, 0.95, 1.45, -5.2 + 1.4 * i, -4.7 + 1.4 * i, -2.8, -2.55, "ring")
    b = k.on("belly")
    box(m, b, -3.72, 3.72, -4.9, 0.6, -2.2, 2.2, "leinen")
    box(m, b, -4.0, 4.0, -4.9, 0.9, 1.6, 2.5, "weste2")
    mirror(lambda s, sx: sbox(m, b, sx, 0.9, 4.05, -4.9, 0.9, -2.5, 2.4, "weste2"))

    k.piece("t_white")                                                                          # eine weiße Schürze mit Latz
    b = k.on("chest")
    box(m, b, -2.9, 2.9, -5.2, 0.5, -3.02, -2.5, "schuerze")
    mirror(lambda s, sx: (sbox(m, b, sx, 1.9, 2.6, -7.3, -5.0, -2.9, -2.35, "schuerze"), sbox(m, b, sx, 1.9, 2.6, -7.4, -6.9, -2.9, 2.6, "schuerze")))
    b = k.on("belly")
    box(m, b, -3.2, 3.2, -4.9, 0.8, -2.85, -2.3, "schuerze")
    box(m, k.on("skirt_f"), -3.1, 3.1, -0.5, 5.4, -0.62, -0.1, "schuerze")
    box(m, k.on("skirt_f2"), -3.0, 3.0, 0, 3.2, -0.64, -0.12, "schuerze_saum")
    b = k.on("hips")
    box(m, b, -4.25, 4.25, -1.5, -0.8, -2.95, 2.95, "schuerze")

    def both(name, fn):
        k.piece(name)
        mirror(fn)

    def rolled(s, sx):                                                                          # aufgekrempelte Ärmel
        a = k.on(f"arm_{s}")
        m.cube(a, (-2, -1.6, -2), (4, 6.0, 4), "aermel", inflate=0.20)
        box(m, a, -2.5, 2.5, 3.3, 4.7, -2.5, 2.5, "aermel")
    both("a_rolled", rolled)

    def puffy(s, sx):                                                                           # bauschige Ärmel bis zum Handgelenk
        a = k.on(f"arm_{s}")
        m.cube(a, (-2, -1.6, -2), (4, 7, 4), "aermel", inflate=0.30)
        box(m, a, -2.6, 2.6, -1.2, 2.2, -2.6, 2.6, "aermel")
        f = k.on(f"forearm_{s}")
        m.cube(f, (-2, -0.6, -2), (4, 5, 4), "aermel", inflate=0.10)
        box(m, f, -2.2, 2.2, 4.1, 4.9, -2.2, 2.2, "ruesche")
    both("a_puffy", puffy)

    k.piece("p_shawl")                                                                          # Schultertuch, vorn gekreuzt, hinten ein Zipfel
    b = k.on("chest")
    box(m, b, -4.4, 4.4, -7.7, -5.9, -2.8, 2.9, "schal")
    for sx in (-1, 1):
        q = k.sub(b, "r" if sx < 0 else "l", (2.6 * sx, -6.6, -2.75), (0, 0, 34 * sx))
        box(m, q, -1.5, 1.5, 0, 5.0, -0.25 - 0.06 * (sx > 0), 0.2, "schal")
    q = k.sub(b, "hinten", (0, -5.4, 2.9), (4, 0, 45))
    box(m, q, -2.9, 2.9, -2.9, 2.9, -0.2, 0.25, "schal")


def beine(k: Kit) -> None:
    """Die Stelzen eines Gauklers: lange, gestreifte Hosenbeine bis fast auf den Boden, unten schaut das Holz heraus (:data:`STELZEN` Punkte höher als auf eigenen Füßen)."""
    m = k.m
    k.piece("l_stilt")

    def stelze(s, sx):
        t, q = k.on(f"thigh_{s}"), k.on(f"shin_{s}")
        a, b = ("streif_a", "streif_b") if sx < 0 else ("streif_b", "streif_a")
        m.cube(t, (-2, -0.6, -2), (4, 7, 4), a, inflate=0.12)
        m.cube(q, (-2, -0.6, -2), (4, 7, 4), a, inflate=0.2)
        box(m, q, -2.25, 2.25, 6.3, 13.6, -2.25, 2.25, a)
        box(m, q, -2.5, 2.5, 13.4, 20.6, -2.5, 2.5, b)
        box(m, q, -2.7, 2.7, 19.9, 20.9, -2.7, 2.7, "ruesche")
        box(m, q, -0.95, 0.95, 20.4, SHIN + 1.5 + STELZEN - 0.9, -0.95, 0.95, "krug")
        box(m, q, -1.35, 1.35, SHIN + 1.5 + STELZEN - 1.1, SHIN + 1.5 + STELZEN, -1.6, 1.35, "boot")
    mirror(stelze)


def gepaeck(k: Kit) -> None:
    m = k.m
    k.piece("k_towel")                                                                          # das Handtuch des Wirts über der Schulter
    b = k.on("shoulder_l", rotation=(0, 0, 6))
    box(m, b, -1.2, 1.3, -2.1, -1.5, -2.9, 2.9, "handtuch")
    box(m, b, -1.2, 1.3, -1.7, 3.4, -3.1, -2.6, "handtuch")
    box(m, b, -1.2, 1.3, -1.7, 2.4, 2.6, 3.1, "handtuch")
    k.piece("k_basket")                                                                         # ein Korb am linken Arm, darin Brote
    b = k.on("hand_l", pivot=(0.6, 1.6, 0), rotation=(0, 0, 0))
    box(m, b, -2.6, 2.6, 2.4, 5.6, -3.4, 3.4, "wicker")
    box(m, b, -2.8, 2.8, 1.9, 2.7, -3.6, 3.6, "strap_plain")
    for z in (-3.1, 2.7):
        box(m, b, -0.35, 0.35, -0.6, 2.2, z, z + 0.4, "strap_plain")
    box(m, b, -0.36, 0.36, -1.0, -0.5, -3.1, 3.1, "strap_plain")
    for i, (x, z, r) in enumerate(((-1.0, -1.2, 12), (0.9, 1.0, -18), (0.2, -0.1, 50))):
        q = k.sub(b, f"b{i}", (x, 1.9, z), (0, r, 0))
        box(m, q, -0.95, 0.95, -0.9, 0.7, -1.9, 1.9, "brot")
    k.piece("k_flowers")                                                                        # derselbe Korb, aber voller Blumen
    b = k.on("hand_l", pivot=(0.6, 1.6, 0), rotation=(0, 0, 0))
    box(m, b, -2.6, 2.6, 2.4, 5.6, -3.4, 3.4, "wicker")
    box(m, b, -2.8, 2.8, 1.9, 2.7, -3.6, 3.6, "strap_plain")
    for z in (-3.1, 2.7):
        box(m, b, -0.35, 0.35, -0.6, 2.2, z, z + 0.4, "strap_plain")
    box(m, b, -0.36, 0.36, -1.0, -0.5, -3.1, 3.1, "strap_plain")
    strauss = ("bluete_r", "bluete_w", "bluete_b", "bluete_g")
    for i, (x, z) in enumerate(((-1.6, -2.3), (0.2, -2.5), (1.7, -1.6), (-1.0, -0.6), (1.0, 0.1), (-1.8, 1.0), (0.1, 1.4), (1.6, 2.2), (-0.9, 2.5))):
        q = k.sub(b, f"f{i}", (x, 1.7, z), (-16 * (z > 0) + 10, 0, -12 * (x > 0) + 6))
        h = 1.2 + 0.9 * ((i * 7) % 3)
        box(m, q, -0.16, 0.16, -h, 0.8, -0.16, 0.16, "laub")
        box(m, q, -0.85, 0.85, -h - 0.8, -h + 0.2, -0.85, 0.85, strauss[i % 4])
        box(m, q, -0.35, 0.35, -h - 1.05, -h, -0.35, 0.35, "bluete_g" if i % 4 != 3 else "bluete_w")
        box(m, k.sub(q, "l", (0.4, 0.1, 0), (0, 40 * i, 35)), -0.3, 1.3, -0.4, 0.4, -0.12, 0.12, "laub")
    k.piece("k_bundle")                                                                         # was sie retten konnten: ein verschnürtes Bündel, obenauf die Decke, seitlich der Topf
    c = k.on("chest")
    b = k.sub(c, "last", (0, -3.6, 2.5), (6, 0, 0))
    s = k.sub(b, "sack", (0, 0.6, 3.1), (0, 0, 3))
    octa(m, s, -4.2, 4.4, 3.5, "buendel")
    octa(m, s, -5.1, 5.3, 2.5, "buendel")
    for y in (-2.0, 1.9):
        octa(m, s, y, y + 0.5, 3.7, "schnur")
    box(m, s, -0.35, 0.35, -5.25, 5.45, -2.6, 3.72, "schnur")
    for i, a in enumerate((38, -30, 8)):
        box(m, k.sub(s, f"zipfel{i}", (0, -4.9, 0.4), (10 * (i - 1), 40 * i, a)), -0.75, 0.75, -2.3, 0.3, -0.25, 0.25, "buendel")
    r = k.sub(b, "rolle", (0.3, -6.0, 2.4), (0, 0, 92))
    octa(m, r, -4.9, 4.9, 1.55, "schal")
    for y in (-3.1, 2.6):
        octa(m, r, y, y + 0.5, 1.72, "strap_plain")
    t = k.sub(b, "topf", (-3.9, 2.7, 3.4), (0, 0, 10))
    octa(m, t, 0.0, 3.1, 1.75, "iron")
    octa(m, t, -0.5, 0.1, 2.05, "iron")
    box(m, k.small(t), -0.2, 0.2, -2.2, -0.4, -0.2, 0.2, "strap_plain")
    for sx in (-1, 1):
        sbox(m, c, sx, 2.1, 3.0, -7.35, -1.6, -3.0, -2.45, "strap_plain")
        sbox(m, c, sx, 2.1, 3.0, -7.7, -7.2, -3.0, 3.1, "strap_plain")
    k.piece("x_bandage")                                                                        # ein Verband um die Stirn, hinten geknotet
    b = k.on("head", pivot=(0, -5.9, 0), rotation=(-4, 0, 7))
    box(m, b, -3.95, 3.95, -0.85, 0.75, -3.98, 3.98, "leinen")
    box(m, b, -4.02, 4.02, -0.1, 0.45, -4.05, 4.05, "ruesche")
    q = k.sub(k.small(b), "knoten", (1.1, 0.0, 4.1), (12, 0, 20))
    box(m, q, -0.7, 0.7, -0.6, 0.6, -0.25, 0.4, "leinen")
    box(m, k.sub(q, "a", (0, 0.4, 0.1), (6, 0, 16)), -0.45, 0.45, 0, 2.9, -0.12, 0.12, "leinen")
    box(m, k.sub(q, "b", (0, 0.4, 0.1), (10, 0, -22)), -0.45, 0.45, 0, 2.2, -0.12, 0.12, "leinen")
    k.piece("k_purse")
    b = k.on("hips", pivot=(-3.5, -0.4, -2.2), rotation=(0, 0, 6))
    box(m, b, -1.1, 1.1, 0.4, 2.9, -1.1, 0.7, "beutel")
    box(m, b, -0.7, 0.7, -0.4, 0.6, -0.7, 0.3, "beutel")
    box(m, b, -0.85, 0.85, 0.2, 0.55, -0.85, 0.45, "ring")
    k.piece("k_fishes")                                                                         # zwei Fische an der Schnur
    b = k.on("hips", pivot=(4.3, 0.0, -0.4), rotation=(0, 10, -4))
    for i, (z, r) in enumerate(((-0.6, 8), (0.9, -6))):
        q = k.sub(b, f"f{i}", (0, 0, z), (r, 0, 0))
        box(m, q, -0.1, 0.1, -0.6, 1.0, -0.1, 0.1, "schnur")
        box(m, q, -0.45, 0.45, 0.8, 4.6, -0.95, 0.95, "fisch")
        box(m, q, -0.2, 0.2, 4.4, 5.8, -1.2, 1.2, "fisch")


def geraet(k: Kit) -> None:
    """Womit sie arbeiten (in der rechten Hand; −y oben, −z vorn)."""
    m = k.m

    def stiel(name: str, y0: float, y1: float, r: float = 0.42):
        k.piece(name)
        b = k.on("weapon_r")
        octa(m, b, y0, y1, r, "shaft", False)
        return b

    b = stiel("wt_hoe", -18.6, 13.0)                                                            # Feldhacke: das Blatt quer zum Stiel
    octa(m, b, -19.4, -17.2, 0.75, "iron")
    q = k.sub(b, "blatt", (0, -18.4, -0.4), (-14, 0, 0))
    box(m, q, -0.45, 0.45, -0.4, 0.4, -1.9, 0.2, "iron")
    box(m, q, -2.3, 2.3, -0.24, 0.24, -5.0, -1.7, "steel_part")
    b = stiel("wt_pick", -13.4, 5.0, 0.48)                                                      # Spitzhacke
    box(m, b, -0.8, 0.8, -14.6, -12.4, -1.1, 1.1, "iron")
    for d, s in ((-1, "v"), (1, "h")):
        q = k.sub(b, s, (0, -13.5, 0.9 * d), (16 * d, 0, 0))
        box(m, q, -0.5, 0.5, -0.65, 0.65, *sorted((0.0, 3.2 * d)), "steel_part")
        q = k.sub(q, "2", (0, 0, 3.0 * d), (14 * d, 0, 0))
        box(m, q, -0.36, 0.36, -0.45, 0.45, *sorted((0.0, 2.9 * d)), "blade_edge")
    b = stiel("wt_fork", -19.0, 13.0)                                                           # Heugabel
    box(m, b, -2.9, 2.9, -19.9, -19.1, -0.35, 0.35, "iron")
    for x in (-2.6, 0.0, 2.6):
        box(m, k.sub(b, f"z{int(x * 10) + 30}", (x, -19.6, 0), (7, 0, 0)), -0.26, 0.26, -6.4, 0.2, -0.26, 0.26, "steel_part")
    b = stiel("wt_crook", -24.0, 13.0)                                                          # Hirtenstab
    prev = b
    for i in range(7):
        q = f"{b}_c{i}"
        m.bone(q, prev, pivot=(0, -23.8, 0) if i == 0 else (0, -1.75, 0), rotation=(0 if i == 0 else 34, 0, 0))
        octa(m, q, -1.9, 0.1, 0.44, "shaft", False)
        prev = q
    b = stiel("wt_broom", -18.0, 14.0)                                                          # Reisigbesen
    octa(m, b, 12.0, 15.0, 0.95, "strap_plain")
    for i in range(6):
        q = k.sub(b, f"r{i}", (0, 14.2, 0), (0, 60 * i, 0))
        box(m, k.sub(q, "a", (0, 0, 0.4), (-13, 0, 0)), -0.75, 0.75, 0, 7.4 - 0.5 * (i % 2), -0.35, 0.45, "stroh")
    b = stiel("wt_cleaver", -2.2, 2.9, 0.62)                                                    # Hackbeil
    box(m, b, -0.24, 0.24, -9.6, -2.4, -3.6, 0.9, "blade")
    box(m, b, -0.12, 0.12, -9.6, -2.4, -4.1, -3.5, "blade_edge")
    k.piece("wt_tongs")                                                                         # Zange mit glühendem Eisen
    b = k.on("weapon_r")
    for sx in (-1, 1):
        q = k.sub(b, "r" if sx < 0 else "l", (0.5 * sx, 0, 0), (0, 0, -3 * sx))
        box(m, q, -0.25, 0.25, -10.0, 3.4, -0.3, 0.3, "iron")
        box(m, k.sub(q, "m", (0, -9.8, 0), (0, 0, 16 * sx)), -0.28, 0.28, -3.0, 0.2, -0.4, 0.4, "iron")
    box(m, b, -0.85, 0.85, -8.9, -7.9, -0.5, 0.5, "steel_part")
    box(m, b, -0.9, 0.9, -16.0, -11.6, -0.9, 0.9, "glut")
    k.piece("wt_mug")                                                                           # Holzkrug, oben Schaum
    b = k.on("weapon_r")
    octa(m, b, -4.2, 1.4, 2.0, "krug")
    for y in (-3.6, 0.2):
        octa(m, b, y, y + 0.6, 2.15, "iron")
    octa(m, b, -5.0, -3.9, 1.85, "schaum")
    k.piece("wt_can")                                                                           # die Gießkanne: Kupfer, oben der Bügel, vorn die Tülle mit der Brause
    b = k.on("weapon_r")
    for sx in (-1, 1):
        box(m, k.sub(b, "l" if sx < 0 else "r", (0, 0, 0), (34 * sx, 0, 0)), -0.32, 0.32, -0.3, 3.6, -0.32, 0.32, "kanne_dunkel")
    box(m, b, -0.38, 0.38, -0.42, 0.42, -1.5, 1.5, "kanne_dunkel")
    octa(m, b, 2.5, 7.4, 2.7, "kanne")
    octa(m, b, 2.2, 2.9, 2.95, "kanne_dunkel")
    octa(m, b, 6.9, 7.6, 2.95, "kanne_dunkel")
    q = k.sub(b, "tuelle", (0, 6.0, -2.4), (-47, 0, 0))
    box(m, q, -0.55, 0.55, -0.5, 0.6, -5.8, 0.6, "kanne")
    q = k.sub(q, "brause", (0, 0, -5.8), (-20, 0, 0))
    box(m, q, -1.35, 1.35, -1.35, 1.35, -0.9, 0.2, "kanne_dunkel")
    box(m, q, -1.1, 1.1, -1.1, 1.1, -1.1, -0.8, "kanne")
    k.piece("wt_loaf")
    b = k.on("weapon_r")
    q = k.sub(b, "brot", (0, -0.6, -0.4), (78, 0, 0))
    box(m, q, -1.2, 1.2, -6.6, 5.2, -1.0, 1.0, "brot")
    box(m, q, -0.9, 0.9, -7.3, 5.9, -0.7, 0.7, "brot")
    k.piece("wt_trumpet")                                                                       # die Trompete des Herolds mit dem Banner seines Herrn
    b = k.on("weapon_r")
    octa(m, b, -12.6, 4.6, 0.42, "ring", False)
    octa(m, b, 4.2, 5.2, 0.85, "ring")
    for y in (-9.4, -1.0):
        octa(m, b, y, y + 0.7, 0.72, "ring")
    octa(m, b, -14.2, -12.2, 1.0, "ring")
    octa(m, b, -15.4, -13.9, 1.7, "ring")
    octa(m, b, -16.0, -15.2, 2.3, "ring")
    t = k.sub(b, "tuch", (0, -5.2, -0.5))
    box(m, t, -0.14, 0.14, -4.2, 4.4, -7.2, 0.0, "kleid")
    box(m, t, -0.18, 0.18, -4.3, 4.5, -7.9, -7.0, "schal")
    box(m, t, -0.17, 0.17, -1.4, 1.6, -5.0, -2.2, "mieder")
    k.piece("wt_flute")                                                                         # eine Blockflöte aus hellem Holz (+y: Mundstück)
    b = k.on("weapon_r")
    octa(m, b, -4.6, 5.4, 0.55, "krug")
    octa(m, b, -5.6, -4.4, 0.82, "krug")
    octa(m, b, 3.6, 4.4, 0.74, "ring")
    octa(m, b, 5.2, 7.0, 0.48, "brot", False)
    box(m, b, -0.3, 0.3, 4.5, 5.1, -0.72, -0.45, "grubenleder")
    for i in range(4):
        box(m, b, -0.2, 0.2, -3.4 + 1.7 * i, -3.0 + 1.7 * i, -0.66, -0.5, "grubenleder")
    k.piece("wt_fiddle")                                                                        # Fidel in der Linken (der Hals dort, der Leib an der Brust), der Bogen in der Rechten
    b = k.on("weapon_l")
    box(m, b, -0.55, 0.55, -2.2, 5.0, -0.45, 0.35, "grubenleder")
    box(m, b, -1.15, 1.15, -4.4, -2.0, -0.35, 0.55, "krug")
    for x, y in ((-1.5, -3.9), (-1.5, -2.8), (1.5, -3.9), (1.5, -2.8)):
        box(m, b, x - 0.45, x + 0.45, y - 0.2, y + 0.2, -0.15, 0.25, "grubenleder")
    box(m, b, -1.9, 1.9, 4.2, 12.6, -0.9, 0.9, "krug")
    box(m, b, -2.7, 2.7, 4.9, 7.6, -0.85, 0.85, "krug")
    box(m, b, -2.9, 2.9, 9.0, 12.0, -0.85, 0.85, "krug")
    box(m, b, -1.3, 1.3, 7.9, 8.3, -1.55, -0.8, "brot")
    for x in (-0.66, 0.0, 0.66):
        box(m, b, x - 0.08, x + 0.08, -3.4, 11.4, -1.5, -1.36, "leinen")
    for sx in (-1, 1):
        box(m, b, *sorted((1.5 * sx, 1.9 * sx)), 7.2, 9.0, -0.98, -0.85, "grubenleder")
    b = k.on("weapon_r")
    octa(m, b, -13.4, 2.2, 0.28, "shaft", False)
    box(m, b, -0.3, 0.3, 0.2, 1.8, -1.2, 0.2, "grubenleder")
    box(m, k.sub(b, "spitze", (0, -13.2, 0), (24, 0, 0)), -0.25, 0.25, -1.4, 0.2, -0.25, 0.25, "shaft")
    box(m, b, -0.2, 0.2, -13.6, 0.9, -1.15, -1.0, "leinen")
    k.piece("wt_tabor")                                                                         # eine Trommel am Gurt vor dem Bauch, zwei Schlägel
    b = k.on("belly", pivot=(0, 1.0, -8.4), rotation=(10, 0, 0))
    octa(m, b, -2.3, 2.6, 4.3, "kleid")
    for y in (-2.9, 2.0):
        octa(m, b, y, y + 0.9, 4.65, "krug")
    octa(m, b, -3.05, -2.7, 4.1, "leinen")
    for i in range(8):
        q = k.sub(b, f"s{i}", (0, 0, 0), (0, 45 * i + 22, 0))
        box(m, k.sub(q, "a", (0, -0.1, -4.5), (0, 0, 16 if i % 2 else -16)), -0.14, 0.14, -2.3, 2.3, -0.14, 0.14, "leinen")
    for sx in (-1, 1):
        box(m, k.sub(b, "gr" if sx < 0 else "gl", (4.3 * sx, -1.4, 0.6), (-6, 0, 0)), *sorted((-0.1 * sx, 0.45 * sx)), -0.6, 0.6, 0.0, 6.4, "strap_plain")
    for hand in ("weapon_r", "weapon_l"):
        b = k.on(hand)
        octa(m, b, -6.6, 2.0, 0.32, "shaft", False)
        octa(m, b, -7.6, -6.2, 0.62, "krug")
    k.piece("wt_torch")                                                                         # die Fackel des Feuerspeiers
    b = k.on("weapon_r")
    octa(m, b, -7.0, 4.4, 0.5, "shaft", False)
    octa(m, b, -9.4, -6.6, 1.05, "strap_plain")
    octa(m, b, -11.2, -9.2, 1.0, "glut")
    box(m, b, -0.6, 0.6, -13.4, -10.8, -0.6, 0.6, "glut")
    k.piece("wt_sack")                                                                          # im Sack: bis zur Hüfte hochgezogen, oben umgeschlagen
    b = k.on("hips", pivot=(0, 0, -1.7), rotation=(-4, 0, 0))
    octa(m, b, 0.2, 8.0, 6.2, "sack")
    octa(m, b, 7.6, 11.6, 6.4, "sack")
    octa(m, b, -1.4, 0.6, 6.5, "sack_rand")
    for sx in (-1, 1):
        box(m, k.sub(b, "zr" if sx < 0 else "zl", (5.3 * sx, 10.8, -1.0), (0, 0, -38 * sx)), -0.9, 0.9, -0.4, 2.2, -0.9, 0.9, "sack")
    k.piece("wt_doll")                                                                          # eine Stoffpuppe, an einem Arm gehalten
    b = k.on("hand_r", pivot=(0.2, 1.2, -0.2), rotation=(0, 0, 6))
    box(m, b, -0.5, 0.5, -0.5, 2.6, -0.45, 0.45, "leinen")
    q = k.sub(b, "leib", (0.0, 2.3, 0.0), (0, 0, 24))
    box(m, q, -1.3, 1.3, 0.0, 3.5, -0.75, 0.75, "mieder")
    box(m, q, -1.8, 1.8, 2.9, 5.6, -1.0, 1.0, "kleid_saum")
    box(m, k.sub(q, "arm", (-1.2, 0.7, 0), (0, 0, 28)), -0.45, 0.45, 0, 2.7, -0.4, 0.4, "leinen")
    for x in (-0.8, 0.8):
        box(m, q, x - 0.4, x + 0.4, 5.3, 7.2, -0.4, 0.4, "leinen")
    h = k.sub(q, "kopf", (0.7, -0.2, 0), (0, 0, -12))
    octa(m, h, -2.9, 0.0, 1.45, "leinen")
    octa(m, h, -3.4, -2.2, 1.55, "stroh")
    for sx in (-1, 1):
        box(m, k.sub(h, "z" + ("r" if sx < 0 else "l"), (1.3 * sx, -2.2, 0), (0, 0, -18 * sx)), -0.35, 0.35, 0, 2.4, -0.35, 0.35, "stroh")
    k.piece("wt_rod")                                                                           # Angelrute
    b = k.on("weapon_r")
    octa(m, b, -9.0, 5.0, 0.46, "shaft", False)
    prev = k.sub(b, "a", (0, -8.9, 0), (4, 0, 0))
    octa(m, prev, -9.0, 0.1, 0.32, "shaft", False)
    prev = k.sub(prev, "b", (0, -8.9, 0), (7, 0, 0))
    octa(m, prev, -8.6, 0.1, 0.2, "shaft", False)
    box(m, k.sub(prev, "s", (0, -8.5, 0), (-168, 0, 0)), -0.05, 0.05, -19.0, 0, -0.05, 0.05, "schnur")
    k.piece("wt_trowel")
    b = k.on("weapon_r")
    wrap(m, b, -1.8, 2.4, 0.55, "grip", "grip_core", 0.7)
    octa(m, b, -3.6, -1.6, 0.28, "iron", False)
    q = k.sub(b, "blatt", (0, -3.5, 0.4), (-16, 0, 0))
    box(m, q, -1.5, 1.5, -3.2, 0.0, -0.16, 0.16, "blade")
    box(m, q, -0.9, 0.9, -4.8, -3.1, -0.15, 0.15, "blade")
    k.piece("wt_quill")
    b = k.on("weapon_r", rotation=(14, 0, 10))
    box(m, b, -0.12, 0.12, -2.0, 2.6, -0.12, 0.12, "tooth")
    box(m, b, -0.1, 0.1, -7.4, -1.6, -0.8, 0.8, "feder")
    b = k.on("weapon_l")                                                                        # in der Linken das Brett mit dem Blatt darauf
    box(m, b, -3.0, 3.0, -7.6, 1.0, 0.15, 0.55, "krug")
    box(m, b, -2.6, 2.6, -7.2, 0.4, 0.5, 0.72, "papier")
    k.piece("wt_pipe")                                                                          # Glasmacherpfeife, vorn die glühende Blase
    b = k.on("weapon_r")
    octa(m, b, -15.0, 8.0, 0.36, "iron", False)
    octa(m, b, 2.0, 7.0, 0.6, "shaft", False)
    octa(m, b, -19.6, -14.6, 2.1, "glut")
    octa(m, b, -20.4, -14.0, 1.4, "glut")


def materials() -> dict:
    out = {**truppen_eigen.materials(), **R.materials()}
    lea = P.leather
    hem = lambda sides, w, key, v: ((sides, w, key, v),)  # noqa: E731
    glut = lambda ctx: F.flame(ctx)  # noqa: E731
    out.update({
        "stroh": F.wicker, "stroh_rand": P.feathers("bone", None, 0.60, row=1.0, width=0.7), "band": P.cloth("field", 0.48, 0.06, 2.0), "tuch": R.punkte("charge", "linen", 0.50),
        "buendel": P.cloth("cloth", 0.52, 0.20, 1.3, hem=hem("t", 0.5, "cloth", 0.36)), "leinen": P.cloth("linen", 0.66, 0.13, 1.7), "haubenband": P.cloth("field", 0.46, 0.06, 2.0), "kappe": P.cloth("field", 0.46, 0.14, 1.8), "kappe_rand": P.cloth("field", 0.36, 0.08, 1.8),
        "grubenleder": lea("hide", 0.42, stitch="tb"), "lehm": P.plate("clay", None, 0.44, rnd=0.2, worn=0.1), "wachs": P.cloth("linen", 0.80, 0.04, 2.0),
        "kittel": P.cloth("field", 0.46, 0.17, 1.8), "kittel_rand": P.cloth("field", 0.38, 0.10, 1.8), "kittel_saum": P.cloth("field", 0.44, 0.18, 1.8, hem=hem("b", 0.5, "charge", 0.5)),
        "ruesche": P.cloth("linen", 0.74, 0.24, 0.8), "mieder": P.cloth("charge", 0.42, 0.10, 1.6, hem=hem("tb", 0.5, "charge", 0.58)), "schnur": P.cloth("linen", 0.60, 0.05, 1.2),
        "kleid": P.cloth("field", 0.46, 0.22, 1.5), "kleid_saum": P.cloth("field", 0.44, 0.24, 1.5, hem=hem("b", 1.0, "charge", 0.5)), "weste2": P.cloth("field", 0.42, 0.08, 2.0, hem=hem("lrb", 0.5, "field", 0.30)),
        "laub": P.cloth("herb", 0.44, 0.26, 0.7), "bluete_w": P.cloth("white", 0.84, 0.08, 1.0), "bluete_r": P.cloth("rot", 0.52, 0.12, 1.0), "bluete_g": P.cloth("gelb", 0.60, 0.10, 1.0),
        "bluete_b": P.cloth("blau", 0.54, 0.12, 1.0), "sack": P.cloth("jute", 0.50, 0.24, 1.1), "sack_rand": P.cloth("jute", 0.58, 0.20, 1.0, hem=hem("b", 0.5, "jute", 0.34)),
        "schuerze": P.cloth("linen", 0.68, 0.13, 1.9), "schuerze_saum": P.cloth("linen", 0.68, 0.16, 1.6, hem=hem("b", 0.5, "field", 0.5)), "aermel": P.cloth("linen", 0.64, 0.18, 1.3),
        "schal": P.cloth("border", 0.46, 0.18, 1.5, hem=hem("lrb", 0.5, "border", 0.62)), "handtuch": R.ringel("linen", "field", 1.6, 0.56), "brot": P.leather("bone", 0.40), "beutel": lea("leather", 0.46, stitch="lr"),
        "streif_a": F.stripes("field", "charge", 1.15, 0.50), "streif_b": F.stripes("charge", "field", 1.15, 0.48),
        **truppen_ball.materials(hem),
        "kanne": P.plate("trim", None, 0.56, rnd=0.25, worn=0.25), "kanne_dunkel": P.plate("trim", None, 0.40, rnd=0.2, worn=0.2),
        "papier": R.ringel("linen", "bone", 0.9, 0.74), "fisch": P.plate("steel", None, 0.56, rnd=0.2, worn=0.3), "glut": glut, "krug": P.wood("wood", 0.50), "schaum": P.cloth("white", 0.80, 0.10, 0.8), "feder": P.feathers("white", None, 0.64, row=1.2, width=0.9),
    })
    return out


#: was Räuber und eigene Soldaten haben und auch im Alltag vorkommt
GEBORGT = ("a_torn", "h_fur", "k_keys", "l_cuffs", "l_wraps", "t_rags", "v_vest", "wp_hatchet", "k_plans", "k_tools", "wp_hammer")
#: der Hut sitzt auf dem Haar; Tuch und Haube verdecken es
COVERS_TOP = ("h_straw", "h_bake", "h_felt", "h_mine")
COVERS_HAIR = ("h_kerchief", "h_wimple", "h_fur")


def build(alles: bool = False) -> tuple[Model, Kit]:
    """Das Modell der Alltagsleute; ``alles``: mit allem, was Räuber und Soldaten haben (Kostprobe)."""
    m = Model("volk", 512, 256)
    m.tex_res = 2
    skeleton(m)
    k = Kit(m)
    koepfe(k)
    leib(k)
    beine(k)
    gepaeck(k)
    geraet(k)
    truppen_ball.koepfe(k)
    truppen_ball.kleider(k)
    truppen_ball.geraet(k)
    eigen = set(k.pieces)
    R.hang(k)
    truppen_eigen.waffen(k)
    truppen_eigen.werkzeug(k)
    if not alles:
        _nur(m, k, eigen | set(GEBORGT))
    return m, k


def _nur(m: Model, k: Kit, behalten: set) -> None:
    """Wirft alle anderen Stücke samt ihren Knochen wieder hinaus."""
    def weg(b):
        for c in list(b.children):
            weg(c)
        m.bones.pop(b.name, None)
        k.fine[:] = [n for n in k.fine if n != b.name]
    for name in [n for n in k.pieces if n not in behalten]:
        for n in k.pieces.pop(name):
            if n in m.bones:
                b = m.bones[n]
                b.parent.children.remove(b)
                weg(b)


def _farbe(field, charge, border=None, leather="brown", hide="brown", cloth="brown", fur="bear", trim="bronze", steel="dark", gem="topaz") -> dict:
    return dict(field=field, charge=charge, border=border or charge, trim=trim, steel=steel, leather=leather, hide=hide, fur=fur, cloth=cloth, gem=gem)


#: Farbkästen: wenige, dafür gut gemischt (jeder kostet das Spiel zwei Texturen)
PALETTES = {
    "garten": _farbe("green", "red", "white", leather="tan", cloth="moss", trim="copper"),
    "ocker": _farbe("ochre", "brown"), "moos": _farbe("moss", "ochre", leather="tan", cloth="moss"), "glut": _farbe("red", "orange", hide="black"), "flachs": _farbe("moss", "brown", "ochre"),
    "blau": _farbe("blue", "orange", "white", leather="tan", hide="tan", cloth="night"), "wein": _farbe("wine", "green", "white"), "holz": _farbe("red", "black", cloth="night"),
    "samt": _farbe("blue", "yellow", leather="tan", cloth="night", fur="white", trim="gold", gem="sapphire"), "purpur": _farbe("wine", "yellow", leather="tan", cloth="night", fur="fox", trim="gold", gem="ruby"),
    "stein": _farbe("grey", "brown", hide="black"), "russ": _farbe("night", "orange", cloth="night"), "mehl": _farbe("white", "ochre", leather="tan", cloth="grey"),
    "blut": _farbe("red", "white", hide="black", cloth="grey"), "kraut": _farbe("green", "white", cloth="moss"), "see": _farbe("moss", "blue", leather="tan", cloth="ochre"),
    "hirte": _farbe("brown", "ochre", leather="tan", cloth="grey", fur="white"), "magd": _farbe("night", "red", "grey"), "erde": _farbe("brown", "moss", "ochre", cloth="grey"),
    "zucker": _farbe("white", "red", leather="tan", cloth="wine"), "zimt": _farbe("orange", "wine", leather="tan", cloth="ochre", trim="gold"),
    "weissage": _farbe("night", "wine", "yellow", leather="black", hide="black", cloth="night", trim="gold", gem="ruby"),
    "koenig": _farbe("red", "yellow", "white", leather="tan", cloth="night", fur="white", trim="gold", steel="bright", gem="ruby"),
    "hofgruen": _farbe("green", "yellow", "white", leather="tan", cloth="night", fur="white", trim="gold", gem="emerald"),
    "hofblau": _farbe("blue", "white", "yellow", leather="tan", cloth="night", fur="white", trim="gold", gem="sapphire"),
    "gaukler": _farbe("red", "yellow", leather="tan", cloth="night"), "papagei": _farbe("green", "orange", leather="tan", cloth="wine"),
    "nacht": _farbe("night", "wine", "black", leather="black", hide="black", cloth="night", fur="black", trim="silver", gem="ruby"),
    "blutnacht": _farbe("black", "red", "wine", leather="black", hide="black", cloth="night", fur="black", trim="silver", gem="ruby"),
}

ARM = "a_rolled n_arms n_hands"
ROCK = "s_dress l_robe"


def _rolle(farben: str, mann: tuple, frau: tuple) -> dict:
    """``mann``/``frau``: was jeder trägt, dann Zeilen, aus denen er je eines wählt (ein Stück steht öfter da, wenn es häufiger ist; „+“ verbindet, „“ ist nichts)."""
    return {"palettes": farben.split(), "m": mann, "f": frau}


_ROBE = f"t_robe a_robe b_rope s_robe l_robe n_hands"
ROLES = {
    # ---- die Bürger der Siedlung
    "builder": _rolle("ocker erde stein", (f"t_tunic s_tunic b_belt {ARM} k_tools", "h_felt h_felt h_beret -", "l_hose l_hose l_wraps"), (f"t_bodice {ARM} b_belt {ROCK} k_tools", "h_kerchief h_felt -")),
    "farmer": _rolle("flachs moos ocker", (f"t_tunic s_tunic b_rope {ARM}", "h_straw h_straw h_straw h_felt", "l_wraps l_wraps l_hose", "p_shawl - -"), (f"t_bodice {ARM} b_cord {ROCK}", "h_straw h_straw h_kerchief", "p_shawl p_shawl -")),
    "lumberjack": _rolle("holz moos russ", (f"t_waist v_vest {ARM} b_wide l_cuffs", "h_fur h_fur h_felt -"), (f"t_waist v_vest {ARM} b_wide l_cuffs", "h_kerchief h_fur -")),
    "miner": _rolle("stein erde russ", ("t_tunic b_belt s_strips a_rolled n_arms g_glove l_wraps h_mine k_pack",), ("t_tunic b_belt s_strips a_rolled n_arms g_glove l_wraps h_mine k_pack",)),
    "smith": _rolle("russ glut stein", ("n_arms t_apron s_apron b_wide g_glove l_cuffs", "n_chest n_chest t_waist+a_rolled"), ("t_waist a_rolled n_arms t_apron s_apron b_wide g_glove l_cuffs", "h_kerchief -")),
    "innkeeper": _rolle("wein blau kraut", (f"t_waist a_puffy n_hands b_belt t_white k_towel k_keys l_hose", "- - h_beret"), (f"t_bodice a_puffy n_hands b_cord {ROCK} t_white k_towel k_keys", "- - h_wimple h_kerchief")),
    "merchant": _rolle("samt purpur kraut", ("t_court a_court b_sash s_court l_cuffs n_hands k_purse k_keys", "h_beret+x_feathers h_beret+x_feather h_chaperon"), ("t_court a_court b_sash s_court l_robe n_hands k_purse", "h_wimple h_beret+x_feathers h_beret+x_feather")),
    "cartographer": _rolle("moos wein stein", (f"{_ROBE} k_plans k_purse", "h_beret h_beret h_chaperon", "x_specs x_specs -"), (f"{_ROBE} k_plans k_purse", "h_beret h_wimple -", "x_specs -")),
    "glassblower": _rolle("blau russ ocker", ("t_waist a_rolled n_arms g_glove b_belt t_apron s_apron l_hose", "- - h_felt"), ("t_waist a_rolled n_arms g_glove b_belt t_apron s_apron l_hose", "h_kerchief - -")),
    "dragon_keeper": _rolle("glut nacht moos", ("t_jerkin a_scale p_left b_wide s_strips l_hose g_glove k_knives", "- - h_hood"), ("t_jerkin a_scale p_left b_wide s_strips l_hose g_glove k_knives",)),
    # ---- die Dorfbewohner
    "peasant": _rolle("erde hirte flachs", (f"{ARM} b_rope l_wraps", "t_tunic+s_tunic t_rags", "h_felt h_straw - h_hood"), (f"t_bodice {ARM} b_cord {ROCK}", "h_kerchief h_kerchief h_wimple -", "p_shawl - -")),
    "fisher": _rolle("see blau moos", (f"t_waist {ARM} b_belt l_cuffs k_fishes", "h_felt h_felt h_beret h_straw"), (f"t_bodice {ARM} b_belt {ROCK} k_fishes", "h_kerchief h_straw")),
    "shepherd": _rolle("hirte erde moos", ("t_rags v_vest a_torn n_arms n_hands b_rope l_wraps", "h_straw h_straw h_felt h_hood"), (f"t_bodice v_vest {ARM} b_rope {ROCK}", "h_straw h_kerchief")),
    "fletcher": _rolle("moos flachs holz", ("t_jerkin a_shirt b_belt s_strips l_hose k_quiver n_hands", "h_beret+x_feather h_felt h_hood"), ("t_jerkin a_shirt b_belt s_strips l_hose k_quiver n_hands", "h_beret+x_feather h_felt -")),
    "scribe": _rolle("nacht wein stein", (f"{_ROBE} k_bag", "x_specs x_specs -", "h_beret h_chaperon -"), (f"{_ROBE} k_bag", "x_specs -", "h_wimple h_beret")),
    "herbalist": _rolle("kraut moos flachs", (f"{_ROBE} k_bag k_basket", "h_hood h_hood h_straw"), (f"{_ROBE} k_bag k_basket", "h_wimple h_kerchief h_hood")),
    "armorer": _rolle("russ stein blau", ("t_waist a_rolled n_arms t_apron s_apron b_wide g_glove l_cuffs", "- - h_felt"), ("t_waist a_rolled n_arms t_apron s_apron b_wide g_glove l_cuffs", "h_kerchief -")),
    "weaponsmith": _rolle("glut russ holz", ("n_arms t_apron s_apron b_wide g_glove l_cuffs", "n_chest t_waist+a_rolled"), ("t_waist a_rolled n_arms t_apron s_apron b_wide g_glove l_cuffs", "h_kerchief -")),
    "toolsmith": _rolle("stein ocker russ", ("t_tunic a_rolled n_arms t_apron s_apron b_belt g_glove l_hose k_tools", "h_felt h_beret -"), ("t_tunic a_rolled n_arms t_apron s_apron b_belt g_glove l_hose k_tools", "h_kerchief h_felt")),
    "butcher": _rolle("blut wein stein", (f"t_waist {ARM} b_belt t_white l_hose", "- h_bake h_felt"), (f"t_bodice {ARM} b_cord {ROCK} t_white", "h_kerchief -")),
    "tanner": _rolle("erde ocker hirte", (f"t_waist {ARM} t_apron s_apron b_belt l_hose", "h_felt - -"), (f"t_waist {ARM} t_apron s_apron b_belt l_hose", "h_kerchief -")),
    "mason": _rolle("stein mehl ocker", (f"t_tunic s_tunic b_belt {ARM} k_tools", "h_felt h_beret -", "l_hose l_wraps"), (f"t_bodice {ARM} b_belt {ROCK} k_tools", "h_kerchief h_felt")),
    "baker": _rolle("mehl blau ocker", (f"t_tunic s_tunic b_belt {ARM} l_hose t_white h_bake",), (f"t_bodice {ARM} b_cord {ROCK} t_white", "h_bake h_bake h_kerchief")),
    # ---- wer durchs Land zieht
    "peddler": _rolle("purpur see ocker", ("t_waist v_vest a_puffy n_hands b_sash l_cuffs k_pack k_purse", "h_felt h_chaperon h_straw"), ("t_bodice v_vest a_puffy n_hands b_sash s_dress l_robe k_pack k_purse", "h_kerchief h_wimple")),
    "scholar": _rolle("ocker moos hirte", ("t_jerkin a_shirt b_wide s_strips l_cuffs n_hands k_bag k_plans", "h_straw h_felt", "x_specs x_specs -"), ("t_jerkin a_shirt b_wide s_strips l_cuffs n_hands k_bag k_plans", "h_straw h_kerchief", "x_specs -")),
    "pilgrim": _rolle("erde hirte stein", (f"{_ROBE} k_pack", "h_hood h_hood h_straw"), (f"{_ROBE} k_pack", "h_hood h_wimple")),
    "herald": _rolle("samt purpur", ("t_court a_court b_sash s_court l_cuffs n_hands", "h_beret+x_feathers"), ("t_court a_court b_sash s_court l_robe n_hands", "h_beret+x_feathers")),
    "priest": _rolle("mehl nacht", (f"{_ROBE}", "- - h_hood"), (f"{_ROBE}", "h_wimple")),
    "wanderer": _rolle("erde moos hirte", (f"{_ROBE} k_bag", "h_hood h_hood h_hood h_straw", "- - c_half"), (f"{_ROBE} k_bag", "h_hood h_hood h_wimple", "- - c_half")),
    "dungeon_trader": _rolle("nacht purpur", (f"{_ROBE} k_bag k_purse k_knives h_hood",), (f"{_ROBE} k_bag k_purse k_knives h_hood",)),
    "mercenary": _rolle("russ glut stein", ("t_jerkin a_mail p_left b_wide s_strips l_hose g_glove k_sheath k_hilt", "h_kettle h_coif h_beret+x_feather -"), ("t_jerkin a_mail p_left b_wide s_strips l_hose g_glove k_sheath k_hilt", "h_coif - -")),
    # ---- die Statthalter in eroberten Burgen (seit Vorschau 21)
    "steward_merchant": _rolle("samt purpur", ("t_court a_court b_sash s_court l_cuffs n_hands k_purse k_keys p_fur e_chain h_beret+x_feathers",), ("t_court a_court b_sash s_court l_robe n_hands k_purse k_keys p_fur e_chain", "h_wimple h_beret+x_feathers")),
    "steward_knight": _rolle("samt", ("t_plate b_belt s_plate a_plate l_plate p_plate g_steel c_cape k_sheath k_hilt",), ("t_plate b_belt s_plate a_plate l_plate p_plate g_steel c_cape k_sheath k_hilt",)),
    "steward_elder": _rolle("hirte moos kraut", (f"{_ROBE} p_shawl k_keys", "- h_hood"), (f"{_ROBE} p_shawl k_keys", "h_wimple h_kerchief")),
    "steward_builder": _rolle("ocker holz moos", ("t_jerkin a_shirt b_wide s_strips l_cuffs n_hands k_tools k_plans", "h_beret+x_feather h_felt", "x_specs -"), ("t_jerkin a_shirt b_wide s_strips l_cuffs n_hands k_tools k_plans", "h_beret+x_feather h_kerchief", "x_specs -")),
    # ---- der Herold, der die Taten seines Herrn verkündet (seit Vorschau 24)
    "crier": _rolle("samt purpur", ("t_court a_court b_sash s_court l_cuffs n_hands h_beret+x_feathers".replace("+", " "),), ("t_court a_court b_sash s_court l_robe n_hands h_beret+x_feathers".replace("+", " "),)),
    # ---- die Gärtnerin der Hängenden Gärten (seit Vorschau 36)
    "gardener": _rolle("garten", (f"t_tunic s_tunic b_rope {ARM} l_wraps t_white h_straw x_blossoms",), (f"t_bodice {ARM} b_cord {ROCK} t_white h_straw x_blossoms",)),
    # ---- wer vor dem Krieg flieht (seit Vorschau 23)
    "refugee": _rolle("erde stein hirte flachs", ("a_torn n_arms n_hands b_rope l_wraps k_bundle", "t_rags t_rags t_tunic+s_tunic", "x_bandage h_hood h_felt - h_hood", "p_shawl c_half -"),
                      (f"t_bodice {ARM} b_cord {ROCK} k_bundle", "h_kerchief h_kerchief h_hood x_bandage", "p_shawl p_shawl c_half -")),
    # ---- die Festgäste, Spielleute und Gaukler (seit Vorschau 26)
    "reveller": _rolle("wein blau kraut ocker see", (f"{ARM} l_hose", "t_tunic+s_tunic+b_sash t_waist+b_belt t_waist+v_vest+b_sash", "h_beret+x_feather h_felt h_straw h_wreath -"),
                       (f"t_bodice {ARM} b_cord {ROCK}", "h_wreath h_wreath h_wreath h_kerchief")),
    "minstrel": _rolle("gaukler samt kraut", ("t_waist v_vest a_puffy n_hands b_sash l_hose", "h_beret+x_feathers h_chaperon h_beret+x_feather"),
                       (f"t_bodice v_vest a_puffy n_hands b_sash {ROCK}", "h_beret+x_feathers h_beret+x_feather")),
    "juggler": _rolle("gaukler papagei", ("t_waist a_puffy n_hands b_sash l_hose h_jester",), ("t_waist a_puffy n_hands b_sash l_hose h_jester",)),
    "fire_eater": _rolle("papagei gaukler", (f"t_waist v_vest {ARM} b_sash l_cuffs h_chaperon",), (f"t_waist v_vest {ARM} b_sash l_cuffs h_chaperon",)),
    # ---- die Händler und Gaukler vom Jahrmarkt (seit Vorschau 27)
    "confectioner": _rolle("zucker blut", (f"t_tunic s_tunic b_belt {ARM} l_hose t_white h_bake",), (f"t_bodice a_puffy n_hands b_cord {ROCK} t_white", "h_bake h_kerchief h_wreath")),
    "spice_dealer": _rolle("zimt glut", ("t_court a_court b_sash s_court l_cuffs n_hands k_bag k_purse h_chaperon",), ("t_court a_court b_sash s_court l_robe n_hands k_bag k_purse", "h_chaperon h_wimple")),
    "arms_dealer": _rolle("russ stein samt", ("t_jerkin a_mail p_left b_wide s_strips l_hose g_glove k_sheath k_hilt", "- - h_coif"), ("t_jerkin a_mail p_left b_wide s_strips l_hose g_glove k_sheath k_hilt", "- - h_coif")),
    "animal_dealer": _rolle("moos hirte kraut", (f"t_waist v_vest {ARM} b_wide l_cuffs k_purse", "h_straw h_felt h_straw"), (f"t_bodice v_vest {ARM} b_rope {ROCK} k_basket", "h_straw h_kerchief")),
    "cloth_dealer": _rolle("purpur samt", ("t_court a_court b_sash s_court l_cuffs n_hands k_purse p_shawl", "h_beret+x_feathers h_chaperon"), ("t_bodice a_puffy n_hands b_sash s_dress l_robe k_purse p_shawl", "h_wimple h_beret+x_feather")),
    "map_dealer": _rolle("see moos wein", ("t_jerkin a_shirt b_wide s_strips l_cuffs n_hands k_bag k_plans", "h_beret+x_feather h_felt", "x_specs x_specs -"), ("t_jerkin a_shirt b_wide s_strips l_cuffs n_hands k_bag k_plans", "h_beret+x_feather h_kerchief", "x_specs -")),
    "fortune_teller": _rolle("weissage", (f"{_ROBE} p_shawl e_chain h_hood",), ("t_bodice a_puffy n_hands b_sash s_dress l_robe p_shawl e_chain h_kerchief k_purse",)),
    "puppeteer": _rolle("gaukler papagei", ("t_waist v_vest a_puffy n_hands b_sash l_cuffs k_purse", "h_beret+x_feathers h_chaperon"), (f"t_bodice v_vest a_puffy n_hands b_sash {ROCK} k_purse", "h_beret+x_feathers h_beret+x_feather")),
    "stilt_walker": _rolle("gaukler papagei", ("t_court a_puffy b_sash s_court n_hands l_stilt h_beret x_feathers",), ("t_court a_puffy b_sash s_court n_hands l_stilt h_beret x_feathers",)),
    "acrobat": _rolle("papagei gaukler", ("t_waist a_rolled n_arms n_hands b_sash l_hose", "- - h_wreath"), ("t_waist a_rolled n_arms n_hands b_sash l_hose", "- h_wreath")),
    # ---- die Große Krönung (seit Vorschau 28): Gäste bei Hof, der Page mit der Krone, die Leibwache und die Träger des Himmels
    "noble": _rolle("samt purpur hofgruen hofblau", ("t_court a_court b_sash s_court l_cuffs n_hands e_chain", "h_beret+x_feathers h_chaperon h_beret+x_feather -", "p_fur p_fur p_cloth -"),
                    ("t_court a_court b_sash s_court l_robe n_hands e_chain", "h_wimple h_beret+x_feathers - -", "p_fur p_shawl -")),
    "page": _rolle("koenig", ("t_court a_court b_sash s_court l_hose n_hands h_beret x_feather",), ("t_court a_court b_sash s_court l_hose n_hands h_beret x_feather",)),
    "royal_guard": _rolle("koenig", ("t_plate b_belt s_plate a_plate l_plate p_plate g_steel c_cape k_sheath h_sallet x_plume",), ("t_plate b_belt s_plate a_plate l_plate p_plate g_steel c_cape k_sheath h_sallet x_plume",)),
    "bearer": _rolle("koenig", ("t_court a_court b_sash s_court l_cuffs n_hands h_beret x_feathers",), ("t_court a_court b_sash s_court l_robe n_hands h_beret x_feathers",)),
    # ---- der Hofball (seit Vorschau 31): die Herrscher, ihre Gemahlinnen und Gemahle (beide in den Farben ihres Reichs), der Adel des Hauses, die Mundschenke – und der falsche
    "ball_ruler": _rolle("samt purpur hofgruen hofblau", ("t_houppe a_wide n_hands s_houppe l_hose e_chain h_coronet",), ("t_gown a_bell n_hands s_gown p_train l_robe h_coronet",)),
    "ball_guest": _rolle("samt purpur hofgruen hofblau", ("t_houppe a_wide n_hands s_houppe l_hose", "h_beret+x_feathers h_chaperon h_beret+x_feather -", "e_chain - -"),
                         ("t_gown a_bell n_hands s_gown p_train l_robe", "h_hennin h_hennin h_escoffion h_circlet")),
    "cupbearer": _rolle("koenig", ("t_waist v_vest a_puffy n_hands b_sash l_hose", "h_beret - -"), (f"t_bodice v_vest a_puffy n_hands b_sash {ROCK}", "h_circlet h_kerchief -")),
    "false_cupbearer": _rolle("koenig", ("t_waist v_vest a_puffy g_glove b_sash l_hose k_knives",), ("t_waist v_vest a_puffy g_glove b_sash l_hose k_knives",)),
    "child": _rolle("ocker moos erde see", (f"t_tunic s_tunic b_rope {ARM} l_wraps", "- - h_felt"), (f"t_bodice {ARM} b_cord {ROCK}", "- - h_kerchief")),
    "drover": _rolle("hirte ocker moos", (f"t_waist v_vest {ARM} b_wide l_cuffs k_purse", "h_felt h_fur h_straw"), (f"t_waist v_vest {ARM} b_wide l_cuffs k_purse", "h_kerchief h_straw")),
}
#: womit und wie jeder arbeitet: das Gerät (ersetzt den Gegenstand in seiner Hand), die Haltung dabei, der Handgriff; ``None``: keines
WORK = {
    "builder": ("wp_hammer", "werkt_hammer", "haemmert"), "farmer": ("wt_hoe", "werkt_feld", "hackt"), "lumberjack": ("wp_hatchet", "werkt_axt", "faellt_holz"), "miner": ("wt_pick", "werkt_hacke", "pickt"),
    "smith": ("wp_hammer", "werkt_hammer", "haemmert"), "innkeeper": ("wt_mug", "werkt_krug", "schenkt"), "merchant": (None, None, "zaehlt"), "cartographer": ("wt_quill", "werkt_feder", "schreibt"),
    "glassblower": ("wt_pipe", "werkt_glas", "blaest_glas"), "dragon_keeper": ("wt_crook", "werkt_stab", "weist"), "peasant": ("wt_broom", "werkt_besen", "werkt_besen"), "fisher": ("wt_rod", "werkt_angel", "wirft_aus"),
    "shepherd": ("wt_crook", "werkt_stab", "weist"), "fletcher": (None, "werkt_hand", "werkelt"), "scribe": ("wt_quill", "werkt_feder", "schreibt"), "herbalist": (None, "werkt_hand", "werkelt"),
    "armorer": ("wp_hammer", "werkt_hammer", "haemmert"), "weaponsmith": ("wp_hammer", "werkt_hammer", "haemmert"), "toolsmith": ("wp_hammer", "werkt_hammer", "haemmert"), "butcher": ("wt_cleaver", "werkt_brett", "schneidet"),
    "gardener": ("wt_can", "giesst", "pflanzt"), "tanner": (None, "werkt_hand", "werkelt"), "mason": ("wp_hammer", "werkt_hammer", "haemmert"), "baker": ("-", "werkt_brett", "knetet"),
}

#: Beruf → Kleider, Farben, Gesicht (Kostprobe: je einer)
LEUTE = {
    "gardener": dict(wear="t_bodice a_rolled n_arms n_hands b_cord s_dress l_robe t_white h_straw x_blossoms wt_can", c=dict(field="green", charge="red", border="white", leather="tan", hide="brown", cloth="moss", trim="copper"), face="f1", hair="tail", beard="", people=4),
    "builder": dict(wear="t_tunic s_tunic b_belt a_rolled n_arms n_hands l_hose h_felt wp_hammer k_tools", c=dict(field="ochre", charge="brown", leather="brown", hide="brown", cloth="brown"), face="m1", hair="short", beard="full", people=0),
    "cartographer": dict(wear="t_robe a_robe b_rope s_robe l_robe n_hands h_beret x_specs wt_quill k_plans k_purse", c=dict(field="moss", charge="ochre", cloth="moss", leather="tan", hide="brown"), face="m6", hair="short", beard="full", people=6),
    "dragon_keeper": dict(wear="t_jerkin a_scale p_left b_wide s_strips l_hose g_glove wt_crook k_knives", c=dict(field="red", charge="orange", leather="brown", hide="black", cloth="brown"), face="m6", hair="tail", beard="full", people=3),
    "farmer": dict(wear="t_bodice a_rolled n_arms n_hands b_cord s_dress l_robe h_straw wt_fork p_shawl", c=dict(field="moss", charge="brown", border="ochre", leather="brown", hide="brown", cloth="brown"), face="f1", hair="tail", beard="", people=1),
    "glassblower": dict(wear="t_waist a_rolled n_arms g_glove b_belt t_apron s_apron l_hose wt_pipe", c=dict(field="blue", charge="orange", leather="tan", hide="tan", cloth="night"), face="m8", hair="curls", beard="stache", people=8),
    "innkeeper": dict(wear="t_bodice a_puffy n_hands b_cord s_dress l_robe t_white k_towel k_keys wt_mug", c=dict(field="wine", charge="green", border="white", leather="brown", hide="brown", cloth="brown"), face="f1", hair="curls", beard="", people=4),
    "lumberjack": dict(wear="t_waist v_vest a_rolled n_arms n_hands b_wide l_cuffs h_fur wp_hatchet", c=dict(field="red", charge="black", leather="brown", hide="brown", cloth="night", fur="bear"), face="m1", hair="short", beard="full", people=4),
    "merchant": dict(wear="t_court a_court b_sash s_court l_cuffs n_hands h_beret x_feathers k_purse k_keys", c=dict(field="blue", charge="yellow", leather="tan", hide="brown", cloth="night", fur="white", trim="gold"), face="m8", hair="curls", beard="goat", people=2),
    "miner": dict(wear="t_tunic b_belt s_strips a_rolled n_arms g_glove l_wraps h_mine wt_pick k_pack", c=dict(field="grey", charge="brown", leather="brown", hide="black", cloth="brown"), face="m1", hair="short", beard="full", people=6),
    "smith": dict(wear="n_chest n_arms t_apron s_apron b_wide g_glove l_cuffs wt_tongs", c=dict(field="night", charge="orange", leather="brown", hide="brown", cloth="night"), face="m6", hair="bald", beard="full", people=5),
    "baker": dict(wear="t_tunic s_tunic b_belt a_rolled n_arms n_hands l_hose t_white h_bake wt_loaf", c=dict(field="white", charge="ochre", leather="tan", hide="brown", cloth="grey"), face="m8", hair="short", beard="stache", people=10),
    "butcher": dict(wear="t_waist a_rolled n_arms n_hands b_belt t_white l_hose wt_cleaver", c=dict(field="red", charge="white", leather="brown", hide="black", cloth="grey"), face="m6", hair="short", beard="goat", people=9),
    "herbalist": dict(wear="t_robe a_robe b_rope s_robe l_robe n_hands h_wimple k_bag k_basket", c=dict(field="green", charge="white", cloth="moss", leather="brown", hide="brown"), face="f1", hair="long", beard="", people=11),
    "fisher": dict(wear="t_waist a_rolled n_arms n_hands b_belt l_cuffs h_felt wt_rod k_fishes", c=dict(field="moss", charge="blue", leather="tan", hide="brown", cloth="ochre"), face="m6", hair="short", beard="stache", people=7),
    "shepherd": dict(wear="t_rags v_vest a_torn n_arms n_hands b_rope l_wraps h_straw wt_crook", c=dict(field="brown", charge="ochre", leather="tan", hide="brown", cloth="grey", fur="white"), face="m1", hair="wild", beard="full", people=8),
    "refugee": dict(wear="t_rags a_torn n_arms n_hands b_rope l_wraps k_bundle x_bandage c_half", c=dict(field="brown", charge="moss", border="ochre", leather="brown", hide="brown", cloth="grey"), face="m6", hair="short", beard="full", people=6),
    "refugee2": dict(wear="t_bodice a_rolled n_arms n_hands b_cord s_dress l_robe k_bundle h_kerchief p_shawl", c=dict(field="grey", charge="brown", leather="brown", hide="black", cloth="brown"), face="f1", hair="long", beard="", people=2),
    "child": dict(wear="t_bodice a_rolled n_arms n_hands b_cord s_dress l_robe wt_doll", c=dict(field="moss", charge="red", border="ochre", leather="brown", hide="brown", cloth="brown"), face="f1", hair="tail", beard="", people=4),
    "tanzt": dict(wear="t_bodice a_rolled n_arms n_hands b_cord s_dress l_robe h_wreath", c=dict(field="blue", charge="red", border="white", leather="brown", hide="brown", cloth="brown"), face="f1", hair="long", beard="", people=1),
    "spielt": dict(wear="t_waist v_vest a_puffy n_hands b_sash l_hose h_beret x_feathers", c=dict(field="red", charge="yellow", leather="tan", hide="brown", cloth="night"), face="m6", hair="short", beard="goatee", people=0),
    "gaukelt": dict(wear="t_waist a_puffy n_hands b_sash l_hose h_jester", c=dict(field="red", charge="yellow", leather="tan", hide="brown", cloth="night"), face="m1", hair="short", beard="", people=4),
    "dame1": dict(wear="t_gown a_bell n_hands s_gown p_train l_robe h_hennin", c=dict(field="blue", charge="yellow", leather="tan", hide="brown", cloth="night", fur="white", trim="gold"), face="f1", hair="long", beard="", people=0),
    "dame2": dict(wear="t_gown a_bell n_hands s_gown p_train l_robe h_escoffion", c=dict(field="wine", charge="yellow", leather="tan", hide="brown", cloth="night", fur="white", trim="gold"), face="f2", hair="long", beard="", people=1),
    "dame3": dict(wear="t_gown a_bell n_hands s_gown p_train l_robe h_circlet", c=dict(field="green", charge="white", leather="tan", hide="brown", cloth="night", fur="white", trim="gold"), face="f1", hair="long", beard="", people=2),
    "herr1": dict(wear="t_houppe a_wide n_hands s_houppe l_hose h_coronet e_chain", c=dict(field="red", charge="yellow", leather="tan", hide="brown", cloth="night", fur="white", trim="gold"), face="m1", hair="short", beard="full", people=0),
    "herr2": dict(wear="t_houppe a_wide n_hands s_houppe l_hose h_chaperon", c=dict(field="night", charge="yellow", leather="tan", hide="brown", cloth="night", fur="white", trim="gold"), face="m8", hair="short", beard="", people=1),
    "schenk": dict(wear="t_waist v_vest a_puffy n_hands b_sash l_hose k_tray", c=dict(field="wine", charge="yellow", leather="tan", hide="brown", cloth="night", trim="gold"), face="m8", hair="short", beard="", people=2),
    "maid": dict(wear="t_bodice a_rolled n_arms n_hands b_cord s_dress l_robe h_kerchief wt_broom", c=dict(field="night", charge="red", border="grey", leather="brown", hide="brown", cloth="brown"), face="f1", hair="long", beard="", people=0),
}


def _outfit(d: tuple) -> dict:
    return {"wear": d[0].split(), "pick": [["" if p == "-" else p for p in row.split()] for row in d[1:]], "moves": "alltag"}


#: wer auch beim Gehen und Warten seinen Stab bei sich hat
STAFF = ("shepherd", "drover", "pilgrim", "dragon_keeper", "steward_elder")
#: wer immer graues Haar hat
OLD = ("steward_elder",)
#: wer noch keinen Bart und keine Falten hat
YOUNG = ("child", "page")
#: die freundlichen Gesichter aus dem Kleiderschrank (keine Augenklappe, keine Narben); öfter genannt: häufiger
FACES = {"m": ["m1", "m8", "m6", "m1", "m8", "m2", "m1", "m8"], "f": ["f1", "f1", "f2"]}


def run(textures: Path, resources: Path) -> None:
    from .truppen_export import geometry
    m, k = build()
    m.pack()
    m.resolve_coplanar()
    target = resources / "assets/kingdomsatwar/troop"
    (target / "civil.geo").write_bytes(geometry(m))
    (target / "civil.json").write_text(json.dumps({
        "civil": k.pieces, "fine": k.fine, "coversTop": list(COVERS_TOP), "coversHair": list(COVERS_HAIR), "coversFace": [], "palettes": PALETTES,
        "roles": {f"{r}_{s}": _outfit(d[s]) for r, d in ROLES.items() for s in "mf"}, "colors": {r: d["palettes"] for r, d in ROLES.items()},
        "work": {r: {"tool": t, "stance": h, "stroke": g} for r, (t, h, g) in WORK.items()},
        "staff": list(STAFF), "old": list(OLD), "young": list(YOUNG), "faces": FACES}, ensure_ascii=False, indent=1) + "\n")
    pair = F.coded(m, materials(), F.shadows(k, [[p] for p in k.pieces], F.HELD))
    for part, img in zip("ab", pair):
        img.save(textures / "troop" / f"civil_{part}.png", optimize=True)
    print(f"Alltag: {len(m.all_cubes())} Quader, {len(k.pieces)} Stücke, {len(ROLES)} Berufe, {len(PALETTES)} Farbkästen")


def pruefe() -> None:
    """Gibt es jedes genannte Stück, jede Farbe, jede Bewegung?"""
    from . import truppen, truppen_alltag
    da = set(build()[1].pieces) | set(truppen.build()[1].pieces) | set(truppen.build_folk()[1].pieces)
    clips = {c.name for c in truppen_alltag.everyday()}
    for r, d in ROLES.items():
        assert all(p in PALETTES for p in d["palettes"]), (r, d["palettes"])
        for s in "mf":
            for zeile in d[s]:
                fehlt = [p for w in zeile.split() for p in w.split("+") if p != "-" and p not in da]
                assert not fehlt, (r, s, fehlt)
    for r, (t, h, g) in WORK.items():
        assert (t in (None, "-") or t in da) and (h is None or h in clips) and g in clips, (r, t, h, g)


if __name__ == "__main__":
    pruefe()
    root = Path(__file__).resolve().parents[3] / "src/main/resources"
    run(root / "assets/kingdomsatwar/textures/entity", root)
