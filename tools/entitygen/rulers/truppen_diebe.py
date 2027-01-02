"""
Die Diebesgilde „Die Elstern“ (seit 2.0): Gugel mit Schnabel und langem Zipfel, Schnabelmaske aus Leder, weiße Schultern auf schwarzem Wams, Schöße wie ein Elsternschwanz, weiche Stiefel,
Dietriche und Seil – und die Elster selbst mit Federkragen, Federschwanz und zwei krummen Dolchen.

Ihre Stücke hängen im Modell der Räuber (``truppen_raeuber.py`` ruft :func:`hang` auf); gerechnet wird alles zusammen mit ``python3 -m tools.entitygen.rulers.truppen_raeuber``.
"""
from __future__ import annotations

from . import paint as P
from . import truppen_farben as F
from .paint import tone
from .parts import box, mirror, sbox
from .truppen import Kit
from .truppen_waffen import _disc  # noqa: F401 (gleiche Werkzeuge wie bei den anderen)
from .waffen import octa, wrap


# =============================================================================================
# Kopf
# =============================================================================================

def koepfe(k: Kit) -> None:
    m = k.m

    # ---- die Gugel: tief ins Gesicht gezogen, der Schirm krumm wie ein Schnabel, hinten ein langer Zipfel mit Feder
    k.piece("h_gugel")
    b = k.on("head")
    box(m, b, -3.85, 3.85, -8.35, -6.9, -3.5, 4.0, "gugel")
    box(m, b, -2.9, 2.9, -9.1, -8.2, -2.9, 3.4, "gugel")
    box(m, b, -1.3, 1.3, -9.65, -8.95, -3.0, 2.3, "gugel")
    mirror(lambda s, sx: (sbox(m, b, sx, 3.15, 4.1, -7.7, 0.9, -2.9, 4.1, "gugel"), sbox(m, b, sx, 2.85, 3.95, -7.6, -5.0, -4.35, -2.8, "gugel_tief"),
                          sbox(m, b, sx, 3.15, 4.2, -5.3, 0.6, -4.0, -2.7, "gugel_tief"), sbox(m, b, sx, 3.05, 3.5, -5.2, 0.5, -4.14, -3.6, "saum_weiss")))
    box(m, b, -3.95, 3.95, -7.7, 0.9, 3.1, 4.35, "gugel")
    q = k.sub(b, "schirm", (0, -7.75, -3.2), (12, 0, 0))
    box(m, q, -3.35, 3.35, -0.85, 0.75, -1.5, 0.9, "gugel")
    q = k.sub(q, "2", (0, 0.0, -1.4), (13, 0, 0))
    box(m, q, -2.5, 2.5, -0.72, 0.62, -1.6, 0.3, "gugel")
    q = k.sub(q, "3", (0, 0.02, -1.5), (17, 0, 0))
    box(m, q, -1.5, 1.5, -0.55, 0.5, -1.5, 0.2, "gugel_tief")
    q = k.sub(q, "4", (0, 0.02, -1.4), (20, 0, 0))
    box(m, q, -0.7, 0.7, -0.38, 0.36, -1.3, 0.2, "gugel_tief")
    z = k.sub(b, "zipfel", (0, -7.9, 3.6), (58, 0, 6))
    box(m, z, -1.7, 1.7, -0.9, 2.6, -1.0, 1.1, "gugel")
    z = k.sub(z, "2", (0, 2.4, 0.1), (-30, 0, 5))
    box(m, z, -1.15, 1.15, -0.3, 3.6, -0.75, 0.75, "gugel")
    z = k.sub(z, "3", (0, 3.4, 0.0), (-20, 0, 4))
    box(m, z, -0.75, 0.75, -0.25, 3.4, -0.5, 0.5, "gugel_tief")
    z = k.sub(z, "feder", (0, 3.2, 0.0), (-6, 0, 0))
    box(m, z, -0.12, 0.12, -0.2, 3.8, -0.9, 0.9, "feder_weiss")

    # ---- die Schnabelmaske: Leder über Stirn, Nase und Wangen, die Augen bleiben frei
    k.piece("f_beak")
    b = k.on("head")
    box(m, b, -3.62, 3.62, -5.35, -4.15, -3.92, -2.6, "maske")
    box(m, b, -0.52, 0.52, -4.4, -2.5, -4.1, -3.2, "maske")
    mirror(lambda s, sx: (sbox(m, b, sx, 0.35, 3.62, -2.85, -1.55, -3.9, -2.6, "maske"), sbox(m, b, sx, 2.85, 3.72, -4.6, -2.4, -3.85, 0.6, "maske"),
                          sbox(m, b, sx, 3.5, 3.78, -3.9, -3.1, -1.0, 3.6, "gurt")))
    q = k.sub(b, "schnabel", (0, -3.3, -3.8), (6, 0, 0))
    box(m, q, -1.2, 1.2, -1.0, 1.2, -1.5, 0.4, "maske")
    q = k.sub(q, "2", (0, 0.05, -1.4), (13, 0, 0))
    box(m, q, -0.9, 0.9, -0.8, 0.95, -1.7, 0.2, "maske")
    q = k.sub(q, "3", (0, 0.06, -1.6), (17, 0, 0))
    box(m, q, -0.6, 0.6, -0.58, 0.7, -1.7, 0.2, "maske_spitze")
    q = k.sub(q, "4", (0, 0.06, -1.6), (20, 0, 0))
    box(m, q, -0.32, 0.32, -0.36, 0.42, -1.3, 0.2, "maske_spitze")
    f = k.small(b)
    for s in (-1, 1):
        for i in range(3):
            box(m, k.sub(f, f"n{'l' if s > 0 else 'r'}{i}", (s * (1.0 + 0.95 * i), -4.72, -3.95)), -0.17, 0.17, -0.17, 0.17, -0.1, 0.12, "trim_plate")

    # ---- die Maske der Elster: dieselbe, in Silber gefasst, mit Federn an der Schläfe
    k.piece("x_schmuck")
    b = k.on("head")
    box(m, b, -3.7, 3.7, -5.5, -5.15, -4.0, -2.6, "trim_plate")
    for s, sx in (("r", -1), ("l", 1)):
        for i, (r, ln) in enumerate(((-64, 4.6), (-44, 5.2), (-24, 4.2))):
            q = k.sub(b, f"fe{s}{i}", (3.6 * sx, -4.6, -1.7 + 0.5 * i), (r, 0, 16 * sx))
            box(m, q, -0.12, 0.12, -ln, 0.3, -0.7, 0.7, "feder_lang" if i != 1 else "feder_weiss")


    # ---- ihr Haar (sie allein trägt es so): schwarz, hochgesteckt, mit einer weißen Strähne von der Stirn bis in den Knoten, darin zwei Federn
    k.piece("x_frisur")
    b = k.on("head")
    box(m, b, -3.74, 3.74, -8.15, -6.5, -3.62, 3.85, "haar")
    box(m, b, -3.1, 3.1, -8.65, -7.9, -3.0, 3.4, "haar")
    box(m, b, -3.74, 3.74, -6.9, -1.0, 2.0, 4.0, "haar")
    mirror(lambda s, sx: (sbox(m, b, sx, 3.0, 3.88, -6.8, -2.2, -0.9, 3.0, "haar"), sbox(m, b, sx, 3.05, 3.84, -6.8, -4.8, -3.3, -0.6, "haar"), sbox(m, b, sx, 3.3, 3.86, -2.4, 0.2, -0.3, 0.9, "haar")))
    box(m, b, 0.5, 1.9, -8.82, -7.6, -3.2, 3.5, "haar_weiss")
    q = k.sub(b, "pony", (0.6, -7.7, -3.5), (-4, 0, -18))
    box(m, q, -4.1, 0.9, -0.9, 1.3, -0.42, 0.5, "haar")
    q = k.sub(b, "straehne", (0.4, -7.9, -3.6), (-4, 0, 24))
    box(m, q, -0.5, 3.7, -0.75, 1.0, -0.46, 0.5, "haar_weiss")
    q = k.sub(q, "2", (3.5, -0.3, 0.1), (0, 0, 52))
    box(m, q, -0.3, 2.6, -0.6, 0.55, -0.4, 0.5, "haar_weiss")
    q = k.sub(b, "knoten", (0, -7.5, 3.5), (-26, 0, 0))
    box(m, q, -1.85, 1.85, -2.7, 0.9, -0.9, 2.3, "haar")
    box(m, q, -1.35, 1.35, -3.3, -2.5, -0.5, 1.8, "haar")
    box(m, q, 0.35, 1.45, -3.42, 0.95, -1.02, 2.42, "haar_weiss")
    box(m, q, -2.0, 2.0, -0.75, -0.15, -1.05, 2.45, "trim_plate")
    for i, (x, r, mat) in enumerate(((-1.5, -34, "feder_lang"), (-0.7, -20, "feder_weiss"))):
        p = k.sub(q, f"fe{i}", (x, -1.2, 1.5), (-16, 0, r))
        box(m, p, -0.14, 0.14, -6.4 + i * 0.8, 1.0, -0.85, 0.85, mat)


# =============================================================================================
# Leib, Arme, Beine
# =============================================================================================

def leib(k: Kit) -> None:
    m = k.m

    # ---- der Kragen der Gugel: gezackter Saum, weiße Schultern (wie bei einer Elster)
    k.piece("p_gugel")
    b = k.on("chest")
    box(m, b, -4.75, 4.75, -8.0, -5.3, -2.95, 3.1, "gugel")
    box(m, b, -3.5, 3.5, -8.7, -7.4, -2.5, 2.8, "gugel")
    for s, sx in (("r", -1), ("l", 1)):
        q = k.sub(b, f"s{s}", (4.35 * sx, -7.35, 0.1), (0, 0, -25 * sx))
        sbox(m, q, sx, -1.0, 2.6, -0.85, 1.9, -2.7, 2.8, "schulter")
        for i, z in enumerate((-1.75, 0.05, 1.85)):
            box(m, k.sub(q, f"z{i}", (2.45 * sx, 1.9, z), (45, 0, 0)), -0.16, 0.16, -0.72, 0.72, -0.72, 0.72, "schulter")
    for i, x in enumerate((-3.6, -1.8, 0.0, 1.8, 3.6)):
        for z, tag in ((-2.9, "v"), (3.02, "h")):
            box(m, k.sub(b, f"z{tag}{i}", (x, -5.35, z), (0, 0, 45)), -0.9, 0.9, -0.9, 0.9, -0.17, 0.17, "gugel")

    # ---- das Wams: schwarzes Leder, vorn ein weißer Latz, geschnürt; quer darüber ein Gurt mit Täschchen
    k.piece("t_elster")
    b = k.on("chest")
    box(m, b, -3.95, 3.95, -7.0, 0.1, -2.25, 2.25, "wams")
    box(m, b, -2.35, 2.35, -5.6, 0.12, -2.56, -2.0, "latz")
    f = k.small(b)
    for i in range(3):
        for r in (32, -32):
            box(m, k.sub(f, f"x{i}{'a' if r > 0 else 'b'}", (0, -4.3 + 1.45 * i, -2.62), (0, 0, r)), -0.85, 0.85, -0.12, 0.12, -0.09, 0.09, "schnur")
    q = k.sub(b, "gurt", (0, -3.3, 0), (0, 0, 38))
    box(m, q, -5.1, 5.1, -0.62, 0.62, -2.78, 2.74, "gurt")
    for i, x in enumerate((-2.6, -0.4, 1.8)):
        box(m, k.sub(k.small(q, f"t{i}"), "k", (x, 0.1, -2.9)), -0.8, 0.8, -0.72, 0.95, -0.55, 0.2, "tasche")
    b = k.on("belly")
    box(m, b, -3.65, 3.65, -4.9, 0.6, -2.15, 2.15, "wams")
    box(m, b, -2.35, 2.35, -4.95, 0.62, -2.46, -1.9, "latz")

    # ---- Schöße: hinten zwei lange, schmale wie ein Elsternschwanz, an den Seiten kurz
    k.piece("s_elster")
    b = k.on("skirt_b")
    for s, sx in (("r", -1), ("l", 1)):
        q = k.sub(b, f"a{s}", (1.65 * sx, -0.4, 0.05), (2, 0, -3 * sx))
        box(m, q, -1.6, 1.6, 0.0, 5.7, -0.34, 0.34, "schwanz")
    c = k.on("skirt_b2")
    for s, sx in (("r", -1), ("l", 1)):
        q = k.sub(c, f"b{s}", (1.55 * sx, -0.15, 0.06), (3, 0, -5 * sx))
        box(m, q, -1.35, 1.35, 0.0, 5.0, -0.3, 0.3, "schwanz")
        q = k.sub(q, "e", (0, 4.8, 0.0), (4, 0, -2 * sx))
        box(m, q, -0.95, 0.95, 0.0, 3.6, -0.26, 0.26, "schwanz_spitze")
    for s, sx in (("r", -1), ("l", 1)):
        t = k.on(f"tasset_{s}")
        box(m, t, -0.34, 0.34, -0.6, 4.6, -2.7, 2.7, "wams")

    def both(name, fn):
        k.piece(name)
        mirror(fn)

    def sleeve(s, sx):                                                                          # enge Ärmel, oben ein weißes Band, am Unterarm gewickelt
        a = k.on(f"arm_{s}")
        m.cube(a, (-2, -1.6, -2), (4, 7, 4), "aermel", inflate=0.10)
        box(m, a, -2.22, 2.22, 1.7, 3.2, -2.22, 2.22, "armband")
        f = k.on(f"forearm_{s}")
        m.cube(f, (-2, -0.6, -2), (4, 6, 4), "aermel", inflate=-0.06)
        box(m, f, -2.12, 2.12, 1.5, 4.8, -2.12, 2.12, "wickel_dunkel")
        g = k.small(f)
        for i in range(2):                                                                      # zwei schmale Dietriche in der Wicklung
            box(m, k.sub(g, f"d{i}", (2.2 * sx, 1.0, -0.7 + 1.2 * i), (0, 0, 2 * sx)), -0.1, 0.1, 0.0, 3.4, -0.12, 0.12, "stahl_fein")
    both("a_elster", sleeve)

    def legs(s, sx):                                                                            # enge Hosen, weiche, gewickelte Stiefel ohne Absatz
        t, q = k.on(f"thigh_{s}"), k.on(f"shin_{s}")
        m.cube(t, (-2, -0.6, -2), (4, 7, 4), "hose_dunkel", inflate=-0.10)
        box(m, t, -2.02, 2.02, 5.0, 6.6, -2.14, 1.4, "knie")
        m.cube(q, (-2, -0.6, -2), (4, 6, 4), "wickel_dunkel", inflate=-0.13)
        box(m, q, -2.06, 2.06, -1.0, 0.5, -2.06, 2.06, "hose_dunkel")
        f = k.on(f"foot_{s}")
        box(m, f, -1.68, 1.68, -0.7, 1.5, -1.8, 1.85, "weich")
        box(m, f, -1.5, 1.5, 0.3, 1.5, -3.5, -1.7, "weich")
        box(m, k.small(f), -1.76, 1.76, 0.1, 0.55, -1.9, 1.95, "schnur")
    both("l_leise", legs)


# =============================================================================================
# Gepäck
# =============================================================================================

def gepaeck(k: Kit) -> None:
    m = k.m

    # ---- ein Bund Dietriche und ein Beutel an der Hüfte
    k.piece("k_dietriche")
    b = k.on("hips", pivot=(3.9, -0.3, -1.2), rotation=(0, 0, -6))
    for y0, y1, z0, z1 in ((-0.2, 0.05, -0.7, 0.7), (1.25, 1.5, -0.7, 0.7), (0.0, 1.3, -0.92, -0.66), (0.0, 1.3, 0.66, 0.92)):
        box(m, b, 0.42, 0.68, y0, y1, z0, z1, "stahl_fein")
    f = k.small(b)
    for i, (r, ln) in enumerate(((20, 2.6), (7, 3.1), (-6, 2.8), (-19, 3.2))):
        q = k.sub(f, f"d{i}", (0.55, 1.3, 0), (r, 0, -3 + 2 * i))
        box(m, q, -0.09, 0.09, 0, ln, -0.11, 0.11, "stahl_fein")
        box(m, q, -0.08, 0.08, ln - 0.2, ln, 0.0, 0.6 if i % 2 else 0.35, "stahl_fein")
    b = k.on("hips", "beutel", pivot=(-3.6, 0.2, -1.5), rotation=(4, 0, 8))
    box(m, b, -1.15, 0.5, 0.0, 2.4, -1.1, 1.1, "tasche")
    box(m, b, -0.8, 0.3, -0.7, 0.2, -0.7, 0.7, "tasche")
    box(m, b, -0.95, 0.42, -0.12, 0.18, -0.85, 0.85, "schnur")

    # ---- Seil mit Haken, schräg über den Rücken
    k.piece("k_seil")
    b = k.on("chest", pivot=(0.3, -3.6, 2.7), rotation=(4, 0, -32))
    for x0, x1, y0, y1 in ((-1.9, -0.9, -2.9, 2.9), (0.9, 1.9, -2.9, 2.9), (-1.6, 1.6, -3.7, -2.7), (-1.6, 1.6, 2.7, 3.7)):
        box(m, b, x0, x1, y0, y1, 0.0, 1.15, "rope_coil")
    for x0, x1, y0, y1 in ((-1.55, -0.65, -2.6, 2.6), (0.65, 1.55, -2.6, 2.6)):
        box(m, b, x0, x1, y0, y1, 0.9, 1.75, "rope_coil")
    q = k.sub(b, "haken", (0.1, -3.6, 1.0), (-8, 0, 0))
    octa(m, q, -3.4, 0.4, 0.26, "stahl_fein", False)
    for i, a in enumerate((0, 120, 240)):
        p = k.sub(q, f"z{i}", (0, -3.2, 0), (0, a, 0))
        r = k.sub(p, "b", (0, 0, 0), (62, 0, 0))
        box(m, r, -0.2, 0.2, -1.7, 0.1, -0.2, 0.2, "stahl_fein")
        r = k.sub(r, "s", (0, -1.6, 0), (64, 0, 0))
        box(m, r, -0.16, 0.16, -1.3, 0.1, -0.16, 0.16, "stahl_fein")


# =============================================================================================
# Die Elster
# =============================================================================================

def elster(k: Kit) -> None:
    m = k.m

    # ---- der Federkragen: drei Lagen, die äußeren Federn stehen ab, innen weiß
    k.piece("p_federn")
    b = k.on("chest")
    box(m, b, -4.9, 4.9, -8.2, -5.5, -3.0, 3.3, "gefieder")
    box(m, b, -3.5, 3.5, -8.9, -7.6, -2.3, 3.0, "gefieder_weiss")
    for s, sx in (("r", -1), ("l", 1)):
        for i, (z, r, ln, w) in enumerate(((-2.7, -14, 4.6, 0.95), (-1.0, -5, 5.6, 1.05), (0.8, 4, 6.0, 1.05), (2.6, 13, 5.4, 1.0))):
            q = k.sub(b, f"q{s}{i}", (4.0 * sx, -8.2, z), (r, 0, -62 * sx))
            box(m, q, -0.34, 0.34, 0, ln * 0.66, -w, w, "feder_lang")
            q = k.sub(q, "e", (0, ln * 0.62, 0), (0, 0, 26 * sx))
            box(m, q, -0.28, 0.28, 0, ln * 0.52, -w * 0.8, w * 0.8, "feder_lang")
        for i, (z, r, ln) in enumerate(((-1.9, -10, 3.4), (0.0, 0, 3.8), (1.9, 10, 3.4))):
            q = k.sub(b, f"w{s}{i}", (3.7 * sx, -8.5, z), (r, 0, -48 * sx))
            box(m, q, -0.3, 0.3, 0, ln, -0.95, 0.95, "feder_weiss")
    for i in range(9):                                                                          # hinten ein Fächer, der im Nacken hochsteht, zwei Lagen
        u = (i - 4) / 4.0
        q = k.sub(b, f"f{i}", (3.1 * u, -7.4 + 0.5 * abs(u), 3.3 + 0.12 * (i % 2)), (-26, 0, 46 * u))
        box(m, q, -0.95, 0.95, -7.2 + 1.5 * u * u, 0.6, -0.14, 0.16, "feder_lang")
    for i in range(7):
        u = (i - 3) / 3.0
        q = k.sub(b, f"g{i}", (2.7 * u, -7.5 + 0.4 * abs(u), 2.95 + 0.1 * (i % 2)), (-20, 0, 40 * u))
        box(m, q, -0.8, 0.8, -4.2 + 0.9 * u * u, 0.6, -0.13, 0.14, "feder_weiss")
    q = k.sub(b, "spange", (0, -7.2, -3.0), (90, 0, 0))
    octa(m, q, -0.1, 0.5, 1.0, "trim_plate")
    octa(m, q, 0.4, 0.85, 0.55, "gem")

    # ---- der Umhang wie ein Elsternschwanz: an der Kette der Umhänge, nach unten schmal, drei Lagen Federn
    k.piece("c_elster")
    b = k.on("chest")
    box(m, b, -4.6, 4.6, -7.4, -6.0, 2.3, 3.2, "gefieder")
    oben, mitte, unten = (k.on(f"c_cape{i}") for i in (1, 2, 3))                                # (die Kette steht in truppen_raeuber.umhang)
    box(m, oben, -4.3, 4.3, -0.4, 6.9, 0.0, 0.5, "gefieder")
    box(m, mitte, -4.0, 4.0, -0.3, 6.9, 0.04, 0.54, "gefieder")
    for bone, n, wide, ln, y in ((oben, 5, 4.3, 3.0, 5.2), (mitte, 5, 3.9, 3.4, 5.0)):
        for i in range(n):
            x = -wide + (2 * wide) * (i + 0.5) / n
            q = k.sub(bone, f"elster{i}", (x, y, 0.55), (3, 0, -x * 1.3))
            box(m, q, -0.86, 0.86, 0.0, ln, -0.1, 0.16, "feder_lang")
    for i, (x, ln, r) in enumerate(((-3.0, 4.2, 9), (-1.55, 6.3, 5), (0.0, 7.8, 0), (1.55, 6.3, -5), (3.0, 4.2, -9))):      # die langen Schwanzfedern
        q = k.sub(unten, f"elster{i}", (x, -0.4, 0.1), (1, 0, r))
        box(m, q, -0.92, 0.92, 0.0, ln, -0.12, 0.22, "feder_lang")

    # ---- zwei krumme Dolche, der Knauf ein Vogelkopf
    k.piece("wp_krallen")
    for s in "rl":
        b = k.on(f"weapon_{s}")
        octa(m, b, -2.0, 2.0, 0.42, "grip_core", False)
        wrap(m, b, -1.8, 1.7, 0.56, "grip", "grip_core", 0.6)
        q = k.sub(b, "knauf", (0, 2.1, 0), (-14, 0, 0))
        box(m, q, -0.55, 0.55, -0.3, 1.1, -0.75, 0.6, "trim_plate")
        box(m, q, -0.24, 0.24, 0.25, 0.7, -1.75, -0.6, "stahl_fein")
        box(m, b, -0.36, 0.36, -2.7, -2.0, -1.35, 1.2, "trim_plate")
        n, prev = 8, b
        for i in range(n):
            t = i / (n - 1)
            q = f"{b}_k{i}"
            h = 9.4 / n
            m.bone(q, prev, pivot=(0, -2.6 if i == 0 else -h + 0.05, 0), rotation=(7.0 if i else -14.0, 0, 0))
            half, back = (0.95 + 0.75 * (1 - abs(t - 0.42) * 2.1) if t < 0.9 else 0.5, 0.45 * (1 - 0.55 * t)) if i < n - 1 else (0.34, 0.06)
            e = 0.004 * (i % 2)
            box(m, q, -0.15 - e, 0.15 + e, -h, 0.03, -half * 0.5, back, "klinge")
            box(m, q, -0.05 - e, 0.05 + e, -h, 0.03, -half, -half * 0.45, "blade_edge")
            prev = q


# =============================================================================================
# Farben
# =============================================================================================

def feder(key: str, tip: str | None = None, sheen: str | None = None, base: float = 0.34):
    """Eine einzelne lange Feder (sie läuft an ihrem Knochen entlang): dunkler Kiel, schräge Äste, blaugrüner Glanz, am Ende hell."""
    def paint(ctx):
        p = P.Pos(ctx)
        u, v = p.u, p.v                                                                         # quer 0..1, längs 0..1 (oben 0)
        a = abs(u - 0.5)
        val = base + 0.10 * (1 - a * 2) + ((ctx.t + int(a * 9)) % 3 == 0) * -0.07 + P.grain(ctx, 63) * 0.05
        if a < 0.09:
            val -= 0.10
        col = tone(ctx.pal[key], val)
        if sheen and a > 0.12:
            glanz = max(0.0, 1.0 - abs(v - 0.52) * 2.3)                                         # der Glanz sitzt in der Mitte der Feder
            col = P.mix(col, tone(ctx.pal[sheen], 0.44 + 0.20 * glanz + P.grain(ctx, 64) * 0.08), 0.18 + 0.34 * glanz)
        if tip and v > 0.90 - 0.10 * (1 - a * 2):
            col = tone(ctx.pal[tip], 0.60 + P.grain(ctx, 65) * 0.06)
        return col
    return paint


def materials() -> dict:
    lea = P.leather
    hem = lambda sides, w, key, v: ((sides, w, key, v),)  # noqa: E731
    return {
        "gugel": P.cloth("field", 0.42, 0.20, 1.7), "gugel_tief": P.cloth("field", 0.33, 0.16, 1.5), "saum_weiss": P.cloth("charge", 0.58, 0.08, 1.2),
        "schulter": P.feathers("charge", None, 0.60, 2.2, 1.6), "maske": lea("hide", 0.40, stitch="tb"), "maske_spitze": lea("hide", 0.24),
        "wams": lea("leather", 0.38, stitch="lr"), "latz": P.cloth("charge", 0.54, 0.10, 1.6, hem=hem("lr", 0.5, "field", 0.40)), "schnur": lea("hide", 0.30), "gurt": lea("hide", 0.50, stitch="tb"),
        "tasche": lea("hide", 0.44, stitch="t"), "schwanz": feder("field", None, "border", 0.34), "schwanz_spitze": feder("field", None, "border", 0.32),
        "aermel": P.cloth("field", 0.42, 0.16, 1.5), "armband": P.cloth("charge", 0.58, 0.10, 1.2), "wickel_dunkel": P.cloth("cloth", 0.46, 0.24, 0.9),
        "hose_dunkel": P.cloth("field", 0.36, 0.16, 1.5), "knie": lea("hide", 0.40, stitch="tb"), "weich": lea("hide", 0.34, stitch="t"), "stahl_fein": P.plate("steel", None, 0.62, rnd=0.12),
        "gefieder": P.feathers("field", "border", 0.36, 2.0, 1.5), "gefieder_weiss": P.feathers("charge", None, 0.64, 1.8, 1.4), "feder_lang": feder("field", None, "border", 0.34),
        "feder_weiss": feder("charge", "field", None, 0.60), "klinge": P.plate("steel", None, 0.50, rnd=0.20, worn=0.10),
        "haar": P.hair("field", 0.40, 0.10, wave=0.5), "haar_weiss": P.hair("charge", 0.60, 0.06, wave=0.5),
    }


#: Farben: schwarz und weiß wie eine Elster, der Glanz der Federn (border) bei jedem ein wenig anders
PALETTES = {
    "elster0": dict(field="black", charge="white", border="blue", trim="silver", steel="bright", leather="black", hide="brown", fur="black", cloth="night", gem="sapphire"),
    "elster1": dict(field="night", charge="white", border="green", trim="iron", steel="dark", leather="black", hide="black", fur="black", cloth="grey", gem="emerald"),
    "elster2": dict(field="black", charge="grey", border="purple", trim="copper", steel="dark", leather="brown", hide="brown", fur="wolf", cloth="brown", gem="amethyst"),
    "elster": dict(field="black", charge="white", border="blue", trim="silver", steel="bright", leather="black", hide="black", fur="black", cloth="black" if "black" in F.CLOTHS else "night", gem="sapphire"),
}

ROLES = {
    "thief": dict(wear=("t_elster", "a_elster", "b_belt", "s_elster", "l_leise", "g_glove", "p_gugel", "h_gugel", "wp_daggers"), pick=(
        ("f_beak", "f_beak", "f_scarf"), ("k_dietriche", "k_seil", "k_dietriche+k_seil", "k_dietriche")), moves="dieb"),
    "magpie": dict(wear=("t_elster", "a_elster", "b_belt", "s_elster", "l_leise", "g_glove", "p_federn", "c_elster", "x_frisur", "f_beak", "x_schmuck", "k_dietriche", "wp_krallen"), pick=(), moves="dieb"),
}
COVERS_HAIR = ("h_gugel",)


def hang(k: Kit) -> None:
    koepfe(k)
    leib(k)
    gepaeck(k)
    elster(k)
