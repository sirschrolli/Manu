"""Die Hängenden Gärten, das zweite Wunder der Siedlung (seit 2.0, Vorschau 36): vier Terrassen übereinander, Wasserläufe von Stufe zu Stufe, Blütenranken über jede Kante.

Vorn ist −z (dort steht man davor), die Mitte ist 0/0, der Boden davor liegt bei y = −1.

    python3 -B -m tools.schoepfung.wunder_gaerten AUS.jpg [blick,blick]     ansehen
    python3 -B -m tools.schoepfung wunder_gaerten                           ausgeben (.stage)
"""
from __future__ import annotations

import math
import sys

import numpy as np

from .bloecke import NUMMER
from .grund import UNTEN, WEIT, Buehne

HOCH = 5
#: je Terrasse: halbe Breite, vorderer und hinterer Rand
STUFEN = [(23, -20, 20), (18, -12, 18), (13, -5, 16), (8, 1, 14)]
RANKEN = ("lila", "rosa", "weiss", "gelb")
#: hier fällt das Wasser (Mitte der beiden Läufe, zwei breit)
LAUF = (6, 7)


def boden(i: int) -> int:
    """So hoch steht man auf Terrasse ``i`` (1 bis 4; 0 ist der Platz davor)."""
    return i * HOCH


def masse(b: Buehne):
    """Die vier Körper: außen Stein, innen Erde."""
    x, z = b.x, b.z
    platz = (np.abs(x) <= 14) & (z >= -31) & (z <= -21)
    b.flach(platz, -1, "andesit")
    b.flach(platz & ((np.abs(x) == 14) | (z == -31)), -1, "kalkziegel")
    b.flach(platz & (np.abs(x) <= 2), -1, "glattstein")
    for i, (hx, zv, zh) in enumerate(STUFEN):
        da = (np.abs(x) <= hx) & (z >= zv) & (z <= zh)
        y0 = boden(i)
        rand = da & ((np.abs(x) == hx) | (z == zv) | (z == zh))
        if i == 0:
            b.flach(da, -1, "andesit")
        b.flach(da, y0, "erde", y0 + HOCH - 2)
        b.flach(da, y0 + HOCH - 1, "haustein")
        b.flach(rand, y0, "kalkziegel", y0 + HOCH - 1)
        b.flach(rand, y0, "andesit")


def wand(b: Buehne, i: int, seite: str, laufend: np.ndarray, aussen: np.ndarray, von: int, bis: int):
    """Eine Wand mit Bogennischen: ``laufend`` ist die Achse, an der sie entlangläuft, ``aussen`` der Abstand nach innen (0: die äußere Lage)."""
    y0 = boden(i)
    lang = bis - von + 1
    felder = max(1, round(lang / 5.5))
    for f in range(felder):
        a, e = von + lang * f / felder, von + lang * (f + 1) / felder
        mitte = (a + e) / 2 - 0.5
        halb = (e - a) / 2 - 1.0
        da = (laufend >= a - 0.01) & (laufend < e - 0.01)
        d = np.abs(laufend - mitte)
        pfeiler = da & (d > halb)
        b.flach(pfeiler & (aussen == 0), y0, "haustein", y0 + HOCH - 1)
        b.flach(pfeiler & (aussen == 0), y0, "andesit")
        b.flach(da & (aussen == 1), y0, "kalkziegel", y0 + HOCH - 2)                               # (was man in der Nische sieht, ist Stein, nicht die Erde dahinter)
        for y in range(3):                                                                         # die Nische: zwei tief, oben rund
            weit = halb if y < 2 else halb - 1
            nische = da & (d <= weit)
            b.flach(nische & (aussen <= 1), y0 + y, "hohl")
            b.flach(nische & (aussen == 2), y0 + y, "haustein")
    b.flach((aussen == 0) & (laufend >= von) & (laufend <= bis), y0 + 3, "blaukachel" if seite in "vh" else "blaukachel_o")


def waende(b: Buehne):
    x, z = b.x, b.z
    for i, (hx, zv, zh) in enumerate(STUFEN):
        if i == 3:
            continue
        for s in (-1, 1):
            # vorn, neben Treppe und Wasserlauf
            wand(b, i, "v", s * x, np.where((z >= zv) & (z <= zv + 2), z - zv, 99), 10, hx)
            # die Seiten
            wand(b, i, "s", z, np.where((s * x <= hx) & (s * x >= hx - 2), hx - s * x, 99), zv + 1, zh - 1)
        wand(b, i, "h", x, np.where((z <= zh) & (z >= zh - 2), zh - z, 99), -hx + 1, hx - 1)
    # das Band oben an der letzten
    hx, zv, zh = STUFEN[3]
    rand = (np.abs(x) <= hx) & (z >= zv) & (z <= zh) & ((np.abs(x) == hx) | (z == zv) | (z == zh))
    b.flach(rand, boden(3) + 3, "blaukachel")


def treppe(b: Buehne):
    """Die Freitreppe in der Mitte: fünf breit, mit Wangen, von Terrasse zu Terrasse."""
    x, z = b.x, b.z
    ax = np.abs(x)
    for i, (_, zv, _) in enumerate(STUFEN):
        y0 = boden(i)
        for s in range(HOCH):
            zz = zv - HOCH + s
            hier = z == zz
            b.flach(hier & (ax <= 3), y0, "kalkziegel", y0 + s - 1) if s else None
            b.flach(hier & (ax <= 2), y0 + s, "treppe_kalk_su")
            b.flach(hier & (ax == 3), y0, "haustein", y0 + s + 1)
        b.flach((z == zv - HOCH) & (ax == 3), y0, "haustein", y0 + 1)
        # auf den Wangen stehen Töpfe mit Blumen, außen hängen Ranken herunter
        for seite in (-1, 1):
            for s in range(HOCH):
                zz = zv - HOCH + s
                if s == 2:
                    b.block(3 * seite, y0 + s + 2, zz, "laterne")                                  # (abends leuchtet die ganze Treppe)
                elif s % 2 == 0:
                    b.block(3 * seite, y0 + s + 2, zz, ("topf_rot", "topf_lavendel", "topf_rose", "topf_weiss")[(s // 2 + i) % 4])
                farbe = RANKEN[(i + (seite > 0) * 2) % 4]
                lang = (2, 3, 1, 3, 2)[s]
                stellen = [y for y in range(y0 + s + 1, y0 + s + 1 - lang, -1) if y > y0]
                for y in stellen:
                    b.block(4 * seite, y, zz, f"ranke_{farbe}_{'o' if seite > 0 else 'w'}" + ("_e" if y == stellen[-1] else ""), nur_luft=True)
    # wo die Treppe ankommt, ist der Rand offen


def wasser(b: Buehne):
    """Zwei Läufe: oben aus dem Becken des Pavillons, über jede Kante, in ein Becken, durch eine Rinne zur nächsten Kante."""
    x, z = b.x, b.z
    ax = np.abs(x)
    lauf = (ax >= LAUF[0]) & (ax <= LAUF[1])
    for i in range(3, -1, -1):
        hx, zv, zh = STUFEN[i]
        y = boden(i + 1) - 1                                                                       # die Lage, auf der man steht
        oben = STUFEN[i + 1][1] if i < 3 else 6
        rinne = (z >= zv) & (z < oben)
        b.flach((ax >= LAUF[0] - 1) & (ax <= LAUF[1] + 1) & rinne, y, "kalkziegel")
        b.flach(lauf & rinne, y, "wasser")
        b.flach(lauf & rinne, y - 1, "andesit")
        b.flach(lauf & (z == zv), y - 1, "blaukachel")
    for i in range(3, -1, -1):                                                                     # (erst alle Rinnen, dann die Becken: Sonst deckten die Rinnen sie wieder zu)
        hx, zv, zh = STUFEN[i]
        y = boden(i + 1) - 1
        # der Fall vor der Wand
        b.flach(lauf & (z == zv - 1), boden(i), "wasserfall", y)
        # das Becken darunter (das unterste steht erhöht auf dem Platz)
        yb = boden(i) - 1 if i else 0
        becken = (ax >= LAUF[0] - 1) & (ax <= LAUF[1] + 1) & (z >= zv - (4 if i else 6)) & (z <= zv - 1)
        rand = (ax >= LAUF[0] - 2) & (ax <= LAUF[1] + 2) & (z >= zv - (5 if i else 7)) & (z <= zv - 1) & ~becken
        b.flach(becken, yb, "wasser")
        b.flach(becken, yb - 1, "andesit")
        b.flach(rand, yb, "kalkziegel")
        if i == 0:
            b.flach(rand & (z < zv - 1), yb + 1, "kalkstufe_u")
            b.flach(lauf & (z == zv - 1), 1, "wasserfall", y)
        # Seerosen, wo es ruhig ist
        u = b.wuerfel.random(x.shape)
        b.flach(becken & (z <= zv - 3) & (u < 0.30), yb + 1, "seerose")


def bruecken(b: Buehne):
    """Über jede Rinne führt vorn ein flacher Steg, damit man von der Treppe trockenen Fußes zu den Beeten kommt."""
    x, z = b.x, b.z
    ax = np.abs(x)
    for i, reihen in ((1, (-19, -18)), (2, (-12, -11)), (3, (-5,))):
        for zz in reihen:
            b.flach((ax >= LAUF[0] - 1) & (ax <= LAUF[1] + 1) & (z == zz), boden(i), "kalkstufe_u")


def pavillon(b: Buehne):
    """Obenauf: acht Säulen, eine blaue Kuppel, darunter die Quelle."""
    x, z = b.x, b.z
    y0 = boden(4)
    mz = 8
    r = np.hypot(x, z - mz)
    b.flach(r <= 5.4, y0 - 1, "glattstein")
    b.flach((r <= 5.4) & (r > 4.5), y0 - 1, "blaukachel")
    for k in range(8):
        w = math.pi / 8 + k * math.pi / 4
        cx, cz = round(4.6 * math.cos(w)), mz + round(4.6 * math.sin(w))
        b.flach((x == cx) & (z == cz), y0, "andesit")
        b.flach((x == cx) & (z == cz), y0 + 1, "haustein", y0 + 5)
    ring = (r <= 5.5) & (r > 3.9)
    b.flach(ring, y0 + 6, "kalkziegel")
    b.flach((r <= 6.1) & (r > 5.5), y0 + 6, "kalkstufe_o")
    for y in range(6):
        rr = math.sqrt(max(0.0, 1 - (y / 5.6) ** 2)) * 5.3
        innen = math.sqrt(max(0.0, 1 - ((y + 1) / 5.6) ** 2)) * 5.3 - 0.9
        b.flach((r <= rr) & (r > innen), y0 + 7 + y, "blaukachel_o" if y % 2 else "blaukachel")       # (kein Lapis, kein Gold: Ein Bau kostet Steine, beim Abreißen gäbe es sonst Schätze)
    b.block(0, y0 + 13, mz, "gelbbeton")
    b.block(0, y0 + 14, mz, "ocker_y")                                                             # (leuchtet in der Nacht)
    # die Quelle: ein Stein, aus dem es sprudelt, darum ein Becken, von dort zwei Rinnen nach vorn
    b.flach(r <= 2.3, y0 - 1, "wasser")
    b.flach(r <= 2.3, y0 - 2, "andesit")
    b.flach((r <= 3.2) & (r > 2.3), y0, "kalkstufe_u")
    b.flach((r <= 0.5), y0 - 1, "haustein", y0 + 1)
    b.block(0, y0 + 2, mz, "wasser")
    ax = np.abs(x)
    b.flach((ax >= 2) & (ax <= LAUF[1]) & (z >= 6) & (z <= 7), y0 - 1, "wasser")
    b.flach((ax >= 2) & (ax <= LAUF[1]) & (z >= 6) & (z <= 7), y0 - 2, "andesit")


def grotte(b: Buehne):
    """Unter der ersten Terrasse: links und rechts neben dem Wasserfall geht es hinein, hinten liegt ein Becken zwischen Säulen, und das Moos leuchtet."""
    x, z = b.x, b.z
    ax = np.abs(x)
    w = b.wuerfel
    gang = (ax >= 11) & (ax <= 12) & (z >= -20) & (z <= -10)
    b.flach((ax >= 10) & (ax <= 13) & (z >= -20) & (z <= -10), 0, "kalkziegel", 3)
    b.flach(gang, 0, "hohl", 2)
    b.flach((ax >= 10) & (ax <= 13) & (z == -20), 3, "blaukachel")
    halle = (ax <= 13) & (z >= -12) & (z <= 2)                                                     # (davor liegen oben die Becken: Ohne Decke liefe das Wasser herein)
    b.flach((ax <= 14) & (z >= -13) & (z <= 3), 0, "kalkziegel", 3)
    b.flach(halle, 0, "hohl", 3)
    b.flach(gang, 0, "hohl", 2)
    b.flach(halle, -1, "glattstein")
    u = w.random(x.shape)
    b.flach(halle & (u < 0.34), -1, "moosblock")
    b.flach(halle & (u > 0.93), -1, "leuchtmoos")
    wand = (ax <= 14) & (z >= -13) & (z <= 3) & ~halle & ~gang                                     # (nicht in den Gängen: Dort muss man durch)
    b.flach(wand & (u < 0.3), 1, "leuchtmoos", 1)
    b.flach(wand & (u > 0.72), 0, "moosblock", 2)
    b.flach(gang & (z == -20), 0, "hohl", 2)
    # das Becken in der Mitte
    teich = (ax <= 3) & (z >= -8) & (z <= -3)
    b.flach((ax <= 4) & (z >= -9) & (z <= -2), 0, "kalkziegel")
    b.flach(teich, 0, "wasser")
    b.flach(teich, -1, "andesit")
    b.flach(teich & (u < 0.16), 1, "seerose")
    for sx in (-7, 7):
        for zz in (-10, -5, 0):
            b.flach((x == sx) & (z == zz), 0, "haustein", 3)
            b.block(sx, 0, zz, "andesit")
            b.block(sx, 3, zz, "blaukachel")
    # Wurzeln hängen durch die Decke, Kristalle wachsen aus dem Boden
    hoehe = halle & ~teich & (b.v[:, 3 - UNTEN, :] == NUMMER["hohl"])
    b.flach(hoehe & (w.random(x.shape) < 0.16), 3, "haengewurzel")
    for a, c in ((-12, 1), (12, 1), (-12, -6), (12, -6), (0, 1)):
        b.block(a, 0, c, "kristall_auf")
    for s in (-1, 1):
        b.block(s * 10, 0, 1, f"bank_n")
        b.block(s * 5, 3, -5, "laterne_h")



def zier(b: Buehne):
    """Löwen am Aufgang, Bänke mit Blick auf das Land, Laternen in den Nischen."""
    for s in (-1, 1):
        b.block(s * 4, 0, -30, "sockel")
        b.block(s * 4, 1, -30, "loewe_n")
        b.block(s * 4, 2, -30, "loewe_oben_n")
        b.block(s * 13, 0, -30, "haustein")
        b.block(s * 13, 1, -30, "feuerschale")
        b.block(s * 10, boden(1), -14, "bank_n")
        b.block(s * 9, boden(3), -1, "bank_n", nur_luft=True)
        b.block(s * 6, boden(4), 12, "bank_n")
        for z in (4, 11):
            b.block(s * 7, boden(4), z, "feuerschale")


def gruen(b: Buehne):
    """Hecken auf jeder Kante, Ranken davor, Beete und Bäume auf den Terrassen."""
    x, z = b.x, b.z
    ax = np.abs(x)
    w = b.wuerfel
    for i, (hx, zv, zh) in enumerate(STUFEN):
        y = boden(i + 1)
        da = (ax <= hx) & (z >= zv) & (z <= zh)
        rand = da & ((ax == hx) | (z == zv) | (z == zh))
        frei = (z == zv) & (ax <= 8)                                                              # Treppe und Wasser
        u = w.random(x.shape)
        b.flach(rand & ~frei, y, "hecke")
        b.flach(rand & ~frei & (u < 0.35), y, "bluehhecke")
        ecken = rand & (ax == hx) & ((z == zv) | (z == zh))
        b.flach(ecken, y, "haustein")
        b.flach(ecken, y + 1, "kugelbaum")
        # die Ranken hängen außen über die Kante
        for (dx, dz), richtung in (((0, -1), "n"), ((0, 1), "s"), ((-1, 0), "w"), ((1, 0), "o")):
            for a, c in np.argwhere(rand & ~frei):
                xx, zz = a - WEIT, c - WEIT
                aussen = (dz == -1 and zz == zv) or (dz == 1 and zz == zh) or (dx == -1 and xx == -hx) or (dx == 1 and xx == hx)
                if not aussen:
                    continue
                entlang = xx if dz else zz
                farbe = RANKEN[(entlang // 6 + i * 2 + (dx + 1) + 7) % 4]
                welle = 0.5 + 0.5 * math.sin(entlang * 1.9 + i * 2.1 + dx)
                lang = int(round(-0.9 + 4.6 * welle * w.uniform(0.55, 1.0)))
                stellen = []
                for t in range(lang):
                    if b.v[xx + dx + WEIT, y - 1 - t - UNTEN, zz + dz + WEIT] or b.v[xx + WEIT, y - 1 - t - UNTEN, zz + WEIT] in (0, NUMMER["hohl"]):
                        break                                                                      # (vor den Bögen hängt nichts: Dort fehlt ihnen beim Bauen der Halt)
                    stellen.append(y - 1 - t)
                for h in stellen:
                    b.block(xx + dx, h, zz + dz, f"ranke_{farbe}_{richtung}" + ("_e" if h == stellen[-1] else ""))


def kirsche(b: Buehne, x, y, z, gross=1.0):
    for h in range(4):
        b.block(x, y + h, z, "kirschstamm")
    b.form((x - 4, y + 2, z - 4), (x + 4, y + 8, z + 4), lambda a, h, c: [((((a - x) / (3.2 * gross)) ** 2 + ((h - y - 5) / 2.0) ** 2 + ((c - z) / (3.2 * gross)) ** 2 <= 1.0) & ~((a == x) & (c == z) & (h < y + 4)), "kirschlaub")])


def zypresse(b: Buehne, x, y, z, hoch=7):
    b.block(x, y, z, "fichtenstamm")
    for h in range(1, hoch):
        b.block(x, y + h, z, "zypressenlaub")
        if 1 <= h < hoch - 2:
            for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                b.block(x + dx, y + h, z + dz, "zypressenlaub")


def orange(b: Buehne, x, y, z):
    for h in range(2):
        b.block(x, y + h, z, "eichstamm")
    b.form((x - 2, y + 2, z - 2), (x + 2, y + 5, z + 2), lambda a, h, c: [(((a - x) / 2.1) ** 2 + ((h - y - 3) / 1.7) ** 2 + ((c - z) / 2.1) ** 2 <= 1.0, "orangenlaub")])


#: die zwanzig Beete der Sammlung: linke vordere Ecke, Terrasse, quer (3 × 2) oder längs (2 × 3)
BEETE: list[tuple[int, int, int, bool]] = []


def _beete():
    """Spiegelgleich links und rechts; vorn auf jeder Terrasse, dazu an den Seiten der untersten."""
    halb = [(10, 1, -18, True), (14, 1, -18, True), (20, 1, -11, False), (20, 1, 1, False), (20, 1, 9, False),
            (10, 2, -10, True), (15, 2, -4, False), (15, 2, 7, False), (9, 3, 1, False), (10, 3, 5, False)]
    for x, i, z, quer in halb:
        breit = 3 if quer else 2
        BEETE.append((-x - breit + 1, i, z, quer))
        BEETE.append((x, i, z, quer))


_beete()


def beete(b: Buehne):
    """Rasen und Wege auf den Terrassen, Rabatten mit gewöhnlichen Blumen, und die zwanzig Beete der Sammlung (am Anfang nur Erde in einer Einfassung)."""
    x, z = b.x, b.z
    ax = np.abs(x)
    w = b.wuerfel
    for i, (hx, zv, zh) in enumerate(STUFEN[:3]):
        y = boden(i + 1)
        innen = (ax < hx) & (z > zv) & (z < zh)
        nx, nv, nh = STUFEN[i + 1]
        frei = innen & ~((ax <= nx) & (z >= nv) & (z <= nh))
        stein = (ax <= 9) & (z < nv)                                                               # bei Treppe und Wasser bleibt es Stein
        # ein Weg läuft an der Wand der nächsten Terrasse entlang, davor ist Rasen
        abstand = np.maximum(ax - nx, np.maximum(nv - z, z - nh))
        rasen = frei & ~stein & (abstand > 2)
        b.flach(rasen, y - 1, "gras")
        b.flach(rasen & ~((i == 0) & (ax >= 10) & (ax <= 13) & (z <= -10)), y - 2, "erde")         # (dort ist darunter die Decke der Gänge in die Grotte)
        u = w.random(x.shape)
        blumen = ("margerite", "kornblume", "tulpe_rot", "tulpe_rosa", "tulpe_orange", "lauch", "mohn", "farn", "lavendel", "gartenrose")
        for a, c in np.argwhere(rasen & (u < 0.62)):
            b.block(a - WEIT, y, c - WEIT, blumen[int(w.integers(len(blumen)))], nur_luft=True)
        for a, c in np.argwhere(rasen & (u > 0.80)):
            b.block(a - WEIT, y, c - WEIT, "grasbueschel", nur_luft=True)
        schmal = frei & ~stein & (abstand <= 2)
        b.flach(schmal & (abstand == 1), y - 1, "glattstein")
    for x0, i, z0, quer in BEETE:
        y = boden(i)
        bx, bz = (3, 2) if quer else (2, 3)
        da = (x >= x0) & (x < x0 + bx) & (z >= z0) & (z < z0 + bz)
        um = (x >= x0 - 1) & (x <= x0 + bx) & (z >= z0 - 1) & (z <= z0 + bz) & ~da
        for a, c in np.argwhere(da | um):
            b.v[a, y - UNTEN, c] = 0 if b.v[a, y - UNTEN, c] in BLUMEN_NR else b.v[a, y - UNTEN, c]
        b.flach(um & np.isin(b.v[:, y - 1 - UNTEN, :], [NUMMER["gras"], NUMMER["haustein"], NUMMER["glattstein"]]), y - 1, "kalkziegel")
        b.flach(da, y - 1, "beet")


BLUMEN_NR = [NUMMER[n] for n in ("margerite", "kornblume", "tulpe_rot", "tulpe_rosa", "tulpe_orange", "lauch", "mohn", "farn", "lavendel", "gartenrose", "maigloeckchen", "grasbueschel")]


def bauen() -> Buehne:
    b = Buehne("wunder_gaerten", 36)
    masse(b)
    waende(b)
    treppe(b)
    wasser(b)
    grotte(b)
    pavillon(b)
    gruen(b)
    beete(b)
    bruecken(b)
    zier(b)
    for s in (-1, 1):
        kirsche(b, s * 20, boden(1), -16)
        zypresse(b, s * 21, boden(1), -5)
        orange(b, s * 21, boden(1), 6)
        zypresse(b, s * 21, boden(1), 14)
        kirsche(b, s * 20, boden(1), 18, 0.7)
        orange(b, s * 16, boden(2), -9)
        zypresse(b, s * 16, boden(2), 2)
        zypresse(b, s * 16, boden(2), 13)
        kirsche(b, s * 11, boden(3), -2, 0.8)
        zypresse(b, s * 11, boden(3), 11, 6)
    return b


BLICKE = {"vorn": ((-4, 9, -50), (0, 12, 0)), "schraeg": ((-36, 25, -42), (-1, 9, -2)), "nah": ((-16, 3.2, -34), (-3, 10, -6)), "terrasse": ((-17.5, 6.9, -11.5), (10, 9, -14)),
          "hinten": ((32, 19, 38), (0, 9, 0)), "oben": ((-12, 29, -16), (0, 20.5, 6)), "grotte": ((11.5, 1.7, -12.0), (-3, 1.2, -4)), "drauf": ((-13, 34, -44), (-2, 4, -6))}


def ansehen(b: Buehne, name: str, w: int = 800, h: int = 450):
    from .blick import himmel_malen, sehen
    v = b.v.copy()
    wiese = (v[:, -1 - UNTEN, :] == 0) & (np.hypot(b.x, b.z) <= 90)
    v[:, -1 - UNTEN, :][wiese] = NUMMER["gras"]
    auge, ziel = BLICKE[name]
    return sehen(v, auge, ziel, None, w=w, h=h, feld=66, sonne=(-0.45, 0.72, -0.5), nebel="#c8ddf0", nebel_von=120, nebel_bis=600, umgebung=(0.66, 0.70, 0.80),
                 himmel=himmel_malen("#3f78c8", "#a8cdf0", "#e6f0f8", 0.0), nullpunkt=(WEIT + 0.5, -UNTEN, WEIT + 0.5))


if __name__ == "__main__":
    from PIL import Image
    bau = bauen()
    namen = sys.argv[2].split(",") if len(sys.argv) > 2 else list(BLICKE)
    bilder = [ansehen(bau, n) for n in namen]
    alles = Image.new("RGB", (1600, 450 * ((len(bilder) + 1) // 2)))
    for i, im in enumerate(bilder):
        alles.paste(im, (i % 2 * 800, i // 2 * 450))
    alles.save(sys.argv[1], quality=88)
    print(bau.zahl(), "Blöcke")
