"""Erste Bühne: der Hof der Schöpfung. Weißer Stein und Gold, in der Mitte die Sonne, ein Band aus Nacht mit zwölf Sternbildern; ringsum ein Kranz aus gewaltigen Säulen und
Bögen, vier Nischen für die Kolosse, im Norden der Thron auf seinem Berg vor einer Sonne, groß wie ein Haus."""
from __future__ import annotations

import math

import numpy as np

from .grund import WEIT, Buehne, polar, winkel

NISCHEN = (45.0, 135.0, 225.0, 315.0)
KOLOSS = 88.0                                                                                       # so weit von der Mitte stehen die Kolosse (auf der Oberseite von y = 3)
KAMPF = 62                                                                                          # so weit reicht der Platz, auf dem gekämpft wird
ALTAR_Z, ALTAR_HOCH = -75, 7


def boden(b: Buehne):
    r, g, x, z = b.r, b.grad, b.x, b.z
    platz = r <= 75.4
    # zwei Lagen darunter, am Rand dicker, und eine Wurzel, die nach innen ausläuft
    b.flach(platz, -2, "quarzblock", -1)
    b.misch(platz & (b.rauschen(5, 3) > 0.30), -3, [("kalzit", 0.7), ("quarzblock", 0.3)])
    b.flach(platz, 0, "quarz")
    strahl = np.abs(winkel(g, 0.0) % 30.0 - 15.0)                                                   # 15: auf dem Strahl, 0: dazwischen
    strahl = 15.0 - strahl                                                                          # jetzt 0 auf 0°, 30°, …
    halb = np.abs((g + 15.0) % 30.0 - 15.0)
    # die Sonne in der Mitte
    b.flach(r < 22.5, 0, "quarz")
    breit = np.where(r < 21.5, np.maximum(0.0, 10.6 - (r - 6.0) * 0.72), 0)
    b.flach((r < 21.5) & (halb < breit), 0, "gold")
    b.flach((r > 8) & (r < 19.0) & (halb < breit * 0.36), 0, "ocker_y")
    zw = np.abs(g % 30.0 - 15.0)
    b.flach((r > 7) & (r < 15.5) & (zw < np.maximum(0.0, 5.4 - (r - 7.0) * 0.62)), 0, "rohgold")
    b.flach(r < 7.6, 0, "gold")
    b.flach(r < 6.3, 0, "rohgold")
    b.flach(r < 5.2, 0, "ocker_y")
    b.flach(r < 3.0, 0, "perle_y")
    b.flach((r >= 22.5) & (r < 24.4), 0, "gold")
    b.flach((r >= 24.4) & (r < 25.4), 0, "gemeisselt")
    # das Band der Nacht mit zwölf Sternbildern
    nacht = (r >= 25.4) & (r < 42.6)
    n = b.rauschen(3.5, 8)
    b.misch(nacht, 0, [("blaubeton", 0.55), ("lapis", 0.45)])
    b.flach(nacht & (n > 0.66), 0, "lapis")
    b.flach(nacht & (n < 0.30), 0, "schwarzbeton")
    b.flach(nacht & (b.zufall > 0.986), 0, "perle_y")
    linien, sterne = b.sternbilder(27.0, 41.0, 12, 21)
    b.flach(nacht & linien, 0, "gold")
    b.flach(nacht & sterne, 0, "perle_y")
    naht = np.abs((g) % 30.0 - 15.0) > 15.0 - np.degrees(0.9 / np.maximum(1.0, r))
    b.flach(nacht & naht, 0, "gold")
    b.flach((r >= 42.6) & (r < 43.6), 0, "gemeisselt")
    b.flach((r >= 43.6) & (r < 45.4), 0, "gold")
    # weißer Stein mit einem Flechtband aus Gold
    feld = (r >= 45.4) & (r < 63.0)
    b.flach(feld, 0, "quarz")
    b.misch(feld & (((g + r * 0.9) % 15.0 < 7.5)), 0, [("kalzit", 0.25), ("quarz", 0.75)])
    for s in (-1, 1):
        mitte = 54.2 + s * 5.4 * np.sin(np.radians(g * 12.0))
        b.flach(feld & (np.abs(r - mitte) < 1.15), 0, "gold")
        b.flach(feld & (np.abs(r - mitte) < 0.45), 0, "rohgold")
    knoten = np.abs((g * 12.0) % 180.0 - 90.0) > 90.0 - 0.0
    for k in range(24):
        px, pz = polar(54.2, k * 15.0 + 7.5)
        d = np.hypot(x - px, z - pz)
        b.flach(d < 2.3, 0, "gold")
        b.flach(d < 1.3, 0, "ocker_y")
    b.flach((r >= 63.0) & (r < 64.6), 0, "gold")
    b.flach((r >= 64.6) & (r < 67.0), 0, "gemeisselt")
    # der Graben aus Himmelswasser, von Licht gesäumt
    b.flach((r >= 67.0) & (r < 75.4), 0, "quarzziegel")
    graben = (r >= 68.2) & (r < 74.0)
    b.flach(graben, 0, "wasser")
    b.flach(graben, -1, "wasser")
    b.flach(graben & (b.zufall > 0.86), -2, "seelaterne")
    b.flach((r >= 67.0) & (r < 68.2) & (np.abs(g % 7.5 - 3.75) < 0.55), 0, "ocker_y")


def unterbau(b: Buehne):
    """Ring, auf dem die Säulen stehen, zwei Stufen höher, und darunter der Fels, in Zacken nach unten."""
    r, g = b.r, b.grad
    ring = (r >= 75.4) & (r < 110.5)
    aussen = 108.0 + 3.0 * np.sin(np.radians(g * 9.0)) + (b.rauschen(4, 12) - 0.5) * 7.0
    ring &= r < aussen
    b.flach(ring, 0, "quarzziegel")
    for h, von in ((1, 76.6), (2, 77.8)):
        b.flach(ring & (r >= von), h, "quarz" if h == 2 else "quarzziegel")
    kante = ring & (r < 79.0) & (r >= 77.8)
    b.flach(kante, 2, "gold")
    muster = ring & (r >= 79.0)
    b.misch(muster & ((np.floor(r) + np.floor(g / 3.0)) % 2 < 1), 2, [("gemeisselt", 1.0)])
    b.flach(muster & (np.abs(r - 90.0) < 0.9), 2, "gold")
    b.flach(muster & (np.abs(r - 99.0) < 0.9), 2, "gold")
    # der Fels darunter
    tief = np.clip(5.0 + 34.0 * b.rauschen(5, 31) ** 1.6 * np.clip(1.0 - np.abs(r - 93.0) / 19.0, 0, 1), 2, 40)
    for h in range(1, 41):
        m = ring & (tief >= h)
        if m.any():
            b.misch(m, -h, [("kalzit", 0.55), ("quarzblock", 0.35), ("rohgold", 0.10)] if h % 6 else [("quarzziegel", 0.85), ("gold", 0.15)])


def saeule(b: Buehne, px: float, pz: float, r: float, y0: int, y1: int, kopf: float):
    """Eine gewaltige Säule: achteckiger Sockel, kannelierter Schaft, goldene Reifen, ein Kelch aus Gold und Blattwerk."""
    def fn(x, y, z):
        d = np.hypot(x - px, z - pz)
        a = np.degrees(np.arctan2(z - pz, x - px)) % 360.0
        ecke = np.maximum(np.maximum(np.abs(x - px), np.abs(z - pz)), (np.abs(x - px) + np.abs(z - pz)) * 0.72)
        t = np.clip((y - y0) / max(1, y1 - y0), 0, 1)
        schaft = r * (1.0 - 0.13 * t) + 0.35 * np.sin(np.pi * t)
        rille = np.abs(a % 45.0 - 22.5) < 7.0
        out = [((y >= y0) & (y < y0 + 3) & (ecke <= r + 2.6), "quarzziegel"), ((y == y0 + 2) & (ecke <= r + 2.6) & (ecke > r + 1.6), "gold"),
               ((y >= y0 + 3) & (y < y0 + 5) & (d <= r + 1.6), "gemeisselt"), ((y == y0 + 5) & (d <= r + 1.1), "gold"),
               ((y >= y0 + 5) & (y <= y1) & (d <= schaft), "saeule_y"), ((y >= y0 + 6) & (y <= y1 - 1) & (d <= schaft) & (d > schaft - 1.05) & rille, "kalzit"),
               ((y >= y0 + 6) & (y <= y1) & (d <= schaft - 2.2), "luft")]
        for h in (0.30, 0.62):
            yy = round(y0 + (y1 - y0) * h)
            out += [((y >= yy) & (y <= yy + 1) & (d <= r + 0.55), "gold"), ((y == yy + 2) & (d <= r + 0.2), "rohgold")]
        # das Kapitell
        k = np.clip((y - y1) / kopf, 0, 1)
        weit = r * 0.86 + (r * 0.95) * k ** 1.8
        out += [((y >= y1) & (y < y1 + kopf) & (d <= weit), "gemeisselt"), ((y >= y1) & (y < y1 + kopf) & (d <= weit) & (d > weit - 1.2) & (np.abs(a % 30.0 - 15.0) < 6.0), "gold"),
                ((y == y1) & (d <= r + 0.5), "gold"), ((y >= y1 + kopf) & (y < y1 + kopf + 2) & (ecke <= r * 1.9), "quarzziegel"),
                ((y == y1 + kopf + 1) & (ecke <= r * 1.9) & (ecke > r * 1.9 - 1.0), "gold")]
        return out
    b.form((px - r * 2 - 4, y0, pz - r * 2 - 4), (px + r * 2 + 4, y1 + kopf + 3, pz + r * 2 + 4), fn)


def saeulenkranz(b: Buehne):
    """Je Viertel fünf Säulen mit Bögen und Gebälk; an den Nischen der Kolosse und vor dem Thron bleibt der Kranz offen."""
    r, g = b.r, b.grad
    reihe, oben = 84.0, 40
    for seite in (0.0, 90.0, 180.0):
        winkelreihe = [seite + k * 11.0 for k in (-2, -1, 0, 1, 2)]
        for w in winkelreihe:
            px, pz = polar(reihe, w)
            saeule(b, round(px), round(pz), 3.6, 3, oben - 6, 5)
        # Bögen dazwischen: im Zylindermantel
        for a, c in zip(winkelreihe, winkelreihe[1:]):
            m = (a + c) / 2
            weite = math.radians(11.0) * reihe / 2
            s = np.radians(winkel(g, m)) * reihe
            zone = (np.abs(r - reihe) < 2.1) & (np.abs(s) <= weite + 0.5)
            innen = weite - 3.0
            for h in range(oben - 8, oben + 2):
                hoch = (h - (oben - 11)) ** 2
                b.flach(zone & (s * s + hoch > innen * innen), h, "quarz")
                b.flach(zone & (s * s + hoch > innen * innen) & (s * s + hoch < (innen + 1.3) ** 2), h, "gold")
        ueber = np.abs(winkel(g, seite)) <= 25.6
        b.flach(ueber & (np.abs(r - reihe) < 4.2), oben + 1, "quarzziegel", oben + 2)
        b.flach(ueber & (np.abs(r - reihe) < 3.4), oben + 3, "lapis", oben + 5)
        fries = (np.floor(g / 1.5) % 3 == 0)
        b.flach(ueber & (np.abs(r - reihe) < 3.4) & fries, oben + 3, "gold", oben + 5)
        b.flach(ueber & (np.abs(r - reihe) < 4.6), oben + 6, "gold")
        b.flach(ueber & (np.abs(r - reihe) < 5.4), oben + 7, "quarz")
        b.flach(ueber & (np.abs(r - reihe) < 4.2), oben + 8, "gemeisselt")
        # obenauf: goldene Strahlen und Schalen aus Licht
        for k, w in enumerate(winkelreihe):
            px, pz = polar(reihe, w)
            hoch = (13, 18, 26, 18, 13)[k]
            b.rundstab((px, oben + 9, pz), (px, oben + 9 + hoch, pz), 2.4, "quarz", 0.3)
            for s in range(4):
                ex, ez = polar(2.3, w + s * 90.0)
                b.rundstab((px + ex, oben + 9, pz + ez), (px, oben + 10 + hoch, pz), 0.62, "gold", 0.4)
            b.rundstab((px, oben + 9, pz), (px, oben + 10, pz), 3.4, "rohgold")
            b.block(round(px), oben + 11 + hoch, round(pz), "stab_auf")
        for a, c in zip(winkelreihe, winkelreihe[1:]):
            px, pz = polar(reihe, (a + c) / 2)
            b.rundstab((px, oben + 9, pz), (px, oben + 11, pz), 1.6, "gold", 2.8)
            b.rundstab((px, oben + 12, pz), (px, oben + 15, pz), 2.0, "ocker_y", 0.6)


def nischen(b: Buehne):
    """Vier Portale für die Kolosse: zwei Türme, dazwischen ein Rundbogen mit einer halben Sonne; davor ein Sockel, auf dem der Koloss steht."""
    for w in NISCHEN:
        for s in (-1, 1):
            px, pz = polar(98.0, w + s * 16.6)
            turm(b, round(px), round(pz), 6, 3, 62, w + s * 16.6)
        r, g = b.r, b.grad
        reihe = 100.0
        s = np.radians(winkel(g, w)) * reihe
        weite = math.radians(16.6) * reihe - 4.0
        zone = (np.abs(r - reihe) < 2.6) & (np.abs(s) < weite + 2.0)
        fuss = 38
        for h in range(fuss, 70):
            d = np.sqrt(s * s + (h - fuss) ** 2)
            b.flach(zone & (d > weite - 4.2) & (d < weite), h, "quarz")
            b.flach(zone & (d > weite - 5.0) & (d <= weite - 3.9), h, "gold")
            b.flach(zone & (d >= weite - 0.8) & (d < weite + 0.4), h, "gold")
            # Strahlen nach außen
            a = np.degrees(np.arctan2(h - fuss, s))
            zack = np.abs(a % 15.0 - 7.5)
            b.flach((np.abs(r - reihe) < 1.1) & (np.abs(s) < 48) & (d >= weite) & (d < weite + 12.0) & (zack < 4.2 - (d - weite) * 0.33) & (a > 4) & (a < 176), h, "gold")
        # der Sockel: flach, damit das Schwert des Kolosses den Platz erreicht
        px, pz = polar(KOLOSS, w)
        px, pz = round(px), round(pz)

        def fn(x, y, z):
            d = np.hypot(x - px, z - pz)
            a = np.degrees(np.arctan2(z - pz, x - px))
            return [((y == 3) & (d < 11.6), "quarzziegel"), ((y == 3) & (d < 11.6) & (d > 10.2), "gold"), ((y == 3) & (d < 10.2) & (d > 8.6) & (np.floor(a / 15.0) % 2 == 0), "lapis")]
        b.form((px - 13, 3, pz - 13), (px + 13, 3, pz + 13), fn)


def turm(b: Buehne, px: int, pz: int, halb: int, y0: int, y1: int, w: float):
    """Ein schlanker Turm mit Lisenen, drei Geschossen und einer goldenen Spitze."""
    def fn(x, y, z):
        dx, dz = np.abs(x - px), np.abs(z - pz)
        m = np.maximum(dx, dz)
        ecke = (dx >= halb - 1) & (dz >= halb - 1) & (m <= halb)
        out = [((y >= y0) & (y <= y1) & (m <= halb - 1), "quarz"), ((y >= y0) & (y <= y1) & (m <= halb - 3), "luft"), ((y >= y0) & (y <= y1) & ecke, "saeule_y"),
               ((y >= y0) & (y < y0 + 4) & (m <= halb + 1), "quarzziegel")]
        for h in (y0 + 4, y0 + 22, y0 + 40, y1):
            out += [((y == h) & (m <= halb + 1), "gemeisselt"), ((y == h + 1) & (m <= halb + 1), "gold"), ((y == h + 2) & (m <= halb), "quarzziegel")]
        for h in (y0 + 8, y0 + 26, y0 + 44):
            schmal = np.minimum(dx, dz)
            bogen = (y >= h) & (y < h + 12 - schmal ** 2 * 0.7) & (schmal <= 2) & (m == halb - 1)
            out += [(bogen, "glas_gelb"), ((y >= h - 1) & (y < h + 14 - schmal ** 2 * 0.7) & (schmal == 3) & (m == halb - 1), "gold")]
            out += [((y >= h) & (y < h + 10) & (dx <= 1) & (dz <= 1), "ocker_y")]
        # obenauf kein Dach, sondern eine Krone: vier Eckzacken, in der Mitte eine schlanke Flamme aus Stein mit goldenen Graten und einem Kern aus Licht
        k = np.clip((y - y1 - 3) / 26.0, 0, 1)
        d, a = np.hypot(dx, dz), np.degrees(np.arctan2(z - pz, x - px)) % 90.0
        weit = (halb - 1.4) * np.sin(np.pi * np.minimum(1.0, 0.30 + 0.70 * k)) ** 0.8 * (1 - k * 0.55) + 0.25
        spitze = (y > y1 + 2) & (y <= y1 + 29) & (k < 1)
        grat = np.abs((a + 45.0) % 90.0 - 45.0) < 11.0
        out += [(spitze & (d <= weit), "quarz"), (spitze & (d <= weit) & (d > weit - 1.3) & grat, "gold"), (spitze & (d <= weit - 2.0), "ocker_y"),
                (spitze & (d <= weit) & (k > 0.72), "gold")]
        zack = np.clip((y - y1 - 2) / 9.0, 0, 1)
        out += [((y > y1 + 2) & (y <= y1 + 11) & (np.hypot(dx - halb + 0.5, dz - halb + 0.5) <= 1.9 * (1 - zack) + 0.35), "gold")]
        return out
    b.form((px - halb - 2, y0, pz - halb - 2), (px + halb + 2, y1 + 30, pz + halb + 2), fn)
    b.block(px, y1 + 30, pz, "stab_auf")


def thron(b: Buehne):
    """Der Berg im Norden: breite Stufen, der goldene Sitz, dahinter eine Sonne mit Strahlen und zu beiden Seiten eine Schwinge aus Stein."""
    x, z = b.x, b.z
    # Stufen: halbe Ellipsen, nach hinten höher
    for h in range(1, 27):
        vorn = -64.0 - max(0, h - ALTAR_HOCH) * 1.35 - min(h, ALTAR_HOCH) * 0.9 - (6.5 if h > ALTAR_HOCH else 0.0)
        breite = 27.0 - h * 0.42
        m = (z <= vorn + (x / breite) ** 2 * 5.0) & (np.abs(x) <= breite) & (z >= -126)
        rand = m & ((z > vorn + (x / breite) ** 2 * 5.0 - 1.1) | (np.abs(x) > breite - 1.3))
        b.flach(m, h, "quarz" if h % 2 else "quarzziegel")
        b.flach(rand, h, "gold" if h % 3 == 0 else "gemeisselt")
        b.flach(m & (np.abs(x) < 3.5) & rand, h, "rohgold")
    b.flach((np.abs(x) <= 4) & (z <= ALTAR_Z + 4) & (z >= ALTAR_Z - 4) & (np.hypot(x, z - ALTAR_Z) < 4.6), ALTAR_HOCH, "gold")
    b.flach((np.hypot(x, z - ALTAR_Z) < 3.0), ALTAR_HOCH, "ocker_y")
    # der Sitz
    y, tz = 27, -100
    b.form((-9, y, tz - 6), (9, y + 30, tz + 8), lambda x, yy, z: [
        ((np.abs(x) <= 7) & (yy < y + 3) & (z <= tz + 6), "gold"), ((np.abs(x) <= 5) & (yy == y + 2) & (z <= tz + 5) & (z > tz - 1), "rotbeton"),
        ((np.abs(x) >= 6) & (np.abs(x) <= 8) & (yy < y + 8) & (z <= tz + 6) & (z >= tz - 2), "quarz"), ((np.abs(x) >= 6) & (np.abs(x) <= 8) & (yy == y + 8) & (z <= tz + 7) & (z >= tz - 2), "gold"),
        ((np.abs(x) == 7) & (yy == y + 9) & (z == tz + 6), "ocker_y"),
        ((np.abs(x) <= 7.5 - np.maximum(0, yy - y - 16) * 0.55) & (yy < y + 30) & (z <= tz - 2) & (z > tz - 5), "gold"),
        ((np.abs(x) <= 4.5 - np.maximum(0, yy - y - 16) * 0.40) & (yy > y + 4) & (yy < y + 24) & (z == tz - 2), "rotbeton"),
        ((np.abs(x) <= 1) & (yy > y + 6) & (yy < y + 22) & (z == tz - 2) & (yy % 4 < 2), "ocker_y")])
    # die Sonne dahinter
    sy, sz, sr = 66, -112, 21.0

    def sonne(x, yy, z):
        d = np.hypot(x, yy - sy)
        a = np.degrees(np.arctan2(yy - sy, x)) % 360.0
        z12, z24 = np.abs(a % 30.0 - 15.0), np.abs((a + 15.0) % 30.0 - 15.0)
        tief = np.abs(z - sz)
        welle = 2.6 * np.sin(np.radians(a * 12.0 + d * 14.0))
        return [((tief < 1.2) & (d < 40.0) & (d > sr) & (z12 < 6.6 - (d - sr) * 0.34 + welle * 0.25), "gold"),
                ((tief < 1.2) & (d < 31.0) & (d > sr) & (z24 < 4.4 - (d - sr) * 0.42), "rohgold"),
                ((tief < 1.2) & (d < 36.0) & (d > sr) & (z12 < 2.2 - (d - sr) * 0.13), "ocker_z"),
                ((tief < 2.2) & (d <= sr), "gold"), ((tief < 2.8) & (d <= sr) & (d > sr - 2.0), "rohgold"), ((tief < 2.8) & (d <= sr - 3.5) & (d > sr - 4.6), "quarz"),
                ((tief < 2.6) & (d <= sr - 5.5) & (np.abs(a % 20.0 - 10.0) < 5.5), "ocker_z"), ((tief < 3.2) & (d <= 9.5), "gold"), ((tief < 3.6) & (d <= 8.0), "perle_z"),
                ((tief < 4.2) & (d <= 4.0), "ocker_z")]
    b.form((-42, sy - 42, sz - 4), (42, sy + 42, sz + 4), sonne)
    # zwei Schwingen aus Stein: je sieben Federn im Fächer
    for s in (-1, 1):
        for i in range(8):
            u = i / 7
            fuss = np.array([s * (13.0 + 2.0 * u), 30.0 + 3.0 * i, -106.0])
            lang = 50.0 - 26.0 * u
            hoch = math.radians(66.0 - 58.0 * u)
            spitze = fuss + np.array([s * math.cos(hoch) * lang, math.sin(hoch) * lang, -4.0 + 5.0 * u])
            mitte = fuss + (spitze - fuss) * 0.5 + np.array([s * 2.5, 3.0, 0.0])
            b.rundstab(fuss, mitte, 2.4, "quarz", 2.7)
            b.rundstab(mitte, spitze, 2.7, "quarz", 0.5)
            b.rundstab(fuss + np.array([0, 0, 2.2]), mitte + np.array([0, 0, 2.4]), 0.5, "gold")
            b.rundstab(mitte + np.array([0, 0, 2.4]), spitze, 0.5, "gold")
        b.rundstab((s * 12.0, 28.0, -106.0), (s * 15.5, 56.0, -106.0), 4.2, "gold", 3.0)


def wasserfaelle(b: Buehne):
    """Zu beiden Seiten des Throns und aus den Gebälken fällt Himmelswasser in den Graben."""
    for w in (270.0 - 23.0, 270.0 + 23.0):
        px, pz = polar(85.0, w)
        turm(b, round(px), round(pz), 5, 3, 44, w)
    for w in (0.0, 90.0, 180.0):
        for s in (-1, 1):
            ax, az = polar(78.6, w + s * 5.5)
            for d in np.arange(-2.2, 2.3, 0.5):
                tx, tz = polar(78.6, w + s * 5.5 + math.degrees(d / 78.6))
                for h in range(0, 48):
                    b.block(round(tx), h, round(tz), "wasserfall", nur_luft=True)


def truemmer(b: Buehne):
    """Schwebende Bruchstücke älterer Höfe, hoch über dem Rand."""
    w = np.random.default_rng(44)
    for k in range(13):
        g = 12.0 + k * 360.0 / 13 + w.uniform(-6, 6)
        if abs((g - 270 + 180) % 360 - 180) < 26:
            continue
        px, pz = polar(w.uniform(112, 126), g)
        y, rr = w.uniform(16, 84), w.uniform(4.5, 8.5)

        def fn(x, yy, z, px=px, pz=pz, y=y, rr=rr):
            d = np.hypot(x - px, z - pz)
            tief = (y - yy) / (rr * 1.7)
            krumm = 1.0 + 0.24 * np.sin(x * 1.1 + z * 0.7) * np.cos(z * 1.3 + yy * 0.5)
            return [((yy <= y) & (tief <= 1) & (d <= rr * (1 - np.clip(tief, 0, 1)) ** 0.7 * krumm), "kalzit"),
                    ((yy <= y) & (yy > y - 1.5) & (d <= rr * krumm), "quarzziegel"), ((yy <= y) & (tief <= 1) & (d <= rr * (1 - np.clip(tief, 0, 1)) ** 0.7 * krumm) & (np.sin(x * 0.9 + yy * 1.2 + z * 0.6) > 0.86), "gold")]
        b.form((px - rr * 1.4, y - rr * 1.8, pz - rr * 1.4), (px + rr * 1.4, y + 1, pz + rr * 1.4), fn)
        if k % 2 == 0:
            saeule(b, round(px), round(pz), 1.7, int(y) + 1, int(y) + 1 + int(w.integers(6, 15)), 3)


def bauen() -> Buehne:
    b = Buehne("hof")
    boden(b)
    unterbau(b)
    saeulenkranz(b)
    nischen(b)
    thron(b)
    wasserfaelle(b)
    truemmer(b)
    b.hohl()
    return b
