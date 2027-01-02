"""Zweite Bühne: das Firmament. Der Himmel selbst wird zum Boden: eine Galaxie, in deren Mitte der Polarstern steht; zwölf Obelisken schützen vor der Supernova, ringsum stehen die zwölf
Zeichen als Steine, hoch wie Türme, und im Norden öffnet sich das Tor der Sterne."""
from __future__ import annotations

import math

import numpy as np

from .grund import WEIT, Buehne, polar, winkel
from .hof import KOLOSS

OBELISKEN = 44.0


def boden(b: Buehne):
    r, g = b.r, b.grad
    rand = 74.0 + 2.5 * np.sin(np.radians(g * 7.0)) + (b.rauschen(3, 2) - 0.5) * 9.0
    platz = r < np.maximum(66.5, rand)
    b.flach(platz, -1, "schwarzbeton")
    b.misch(platz & (b.rauschen(5, 3) > 0.32), -2, [("obsidian", 0.6), ("amethyst", 0.4)])
    b.misch(platz, 0, [("schwarzbeton", 0.55), ("obsidian", 0.45)])
    # die Galaxie: zwei Arme, logarithmisch gewunden, mit Nebeln und Sternen
    arm = (g - 360.0 * np.log(np.maximum(r, 2.0) / 2.0) / math.log(28.0) * 1.25) % 180.0
    nah = np.minimum(arm, 180.0 - arm)
    breit = 46.0 - r * 0.42
    u = np.clip(1.0 - nah / np.maximum(6.0, breit), 0, 1) * np.clip(1.25 - r / 62.0, 0, 1)
    u = u * (0.55 + 0.9 * b.rauschen(2.6, 17)) + np.clip(1.0 - r / 15.0, 0, 1) * 0.9
    w = b.zufall
    innen = r < 62.5
    for ab, was in ((0.20, "blaubeton"), (0.34, "violettbeton"), (0.50, "amethyst"), (0.66, "magentabeton"), (0.82, "purpur"), (0.98, "perle_y")):
        b.flach(innen & (u + (w - 0.5) * 0.16 > ab), 0, was)
    b.flach(innen & (w > 0.990), 0, "perle_y")
    b.flach(innen & (w > 0.984) & (w <= 0.990), 0, "seelaterne")
    # der Polarstern: acht Spitzen, vier lang und schmal, vier kurz
    a8 = np.abs((g + 22.5) % 45.0 - 22.5)
    lang = np.where(np.abs((g + 45.0) % 90.0 - 45.0) < 22.5, 19.0, 11.0)
    stern = a8 < 15.0 * np.clip(1.0 - r / lang, 0, 1) ** 1.15 + np.where(r < 5.0, 40.0, 0.0)
    b.flach((r < 20) & stern, 0, "perle_y")
    b.flach(r < 2.6, 0, "ocker_y")
    # Himmelskreise: feine Ringe aus Quarz und Amethyst, mit Teilstrichen
    for rr, was, teil in ((24.0, "purpur", 5.0), (36.5, "gemeisselt", 7.5), (62.8, "gemeisselt", 2.5)):
        b.flach(np.abs(r - rr) < 0.75, 0, was)
        b.flach((np.abs(r - rr) < 1.5) & (np.abs(g % teil - teil / 2) < 0.55 * 57.3 / rr), 0, "gold")
    # der Tierkreis am Rand: zwölf Felder, in jedem ein Sternbild aus Licht
    kreis = (r >= 63.6) & platz
    b.misch(kreis, 0, [("obsidian", 0.5), ("schwarzbeton", 0.3), ("amethyst", 0.2)])
    linien, sterne = b.sternbilder(47.0, 61.0, 12, 33)
    b.flach(innen & linien & (r > 46), 0, "hellblau")
    b.flach(innen & sterne & (r > 46), 0, "perle_y")
    # Scherben, die sich vom Rand lösen
    z = np.random.default_rng(6)
    for k in range(34):
        px, pz = polar(z.uniform(78, 90), k * 360 / 34 + z.uniform(-4, 4))
        y, rr = round(z.uniform(-9, 5)), z.uniform(1.8, 4.6)
        d = np.abs(b.x - px) * 0.9 + np.abs(b.z - pz)
        b.misch(d < rr, y, [("amethyst", 0.35), ("obsidian", 0.45), ("violettbeton", 0.2)])
        b.flach(d < rr * 0.55, y - 1, "obsidian")
        if k % 4 == 0:
            b.block(round(px), y + 1, round(pz), "kristall_auf")


def obelisk(b: Buehne, px: int, pz: int, hoch: int):
    def fn(x, y, z):
        m = np.maximum(np.abs(x - px), np.abs(z - pz))
        k = np.clip((y - 2) / hoch, 0, 1)
        out = [((y >= 1) & (y <= 2) & (m <= 4), "schwarzziegel"), ((y == 2) & (m == 4), "gold"), ((y >= 3) & (y <= hoch) & (m <= 2.6 - k * 0.7), "obsidian"),
               ((y >= 3) & (y <= hoch) & (m <= 2.6 - k * 0.7) & ((x * 3 + y * 5 + z * 7) % 11 == 0), "weinend"),
               ((y > hoch) & (m <= 2.4 - (y - hoch) * 0.55), "amethyst"), ((y > hoch + 2) & (m <= 2.4 - (y - hoch) * 0.55), "perle_y")]
        for h in (5, 11):
            out.append(((y == h) & (m <= 3), "gold"))
        return out
    b.form((px - 5, 1, pz - 5), (px + 5, hoch + 6, pz + 5), fn)


def podest(b: Buehne, w: float):
    """Worauf ein Koloss steht: eine Scheibe aus Nachtstein mit goldenem Rand, darunter läuft sie in Kristallen aus; eine Zunge verbindet sie mit dem Platz."""
    px, pz = polar(KOLOSS, w)
    ux, uz = polar(1.0, w)

    def fn(x, y, z):
        d = np.hypot(x - px, z - pz)
        laengs, quer = (x - px) * ux + (z - pz) * uz, np.abs((x - px) * -uz + (z - pz) * ux)
        platte = (d < 14.0) | (laengs < 0) & (laengs > -24) & (quer < 6.5)
        rand = (d < 14.0) & (d > 12.6)
        return [(platte & (y >= 0) & (y <= 3) & ((y == 0) | (laengs > -18 + y * 2.0) & (quer < 6.5) | (d < 14)), "schwarzziegel"), (rand & (y <= 3) & (y >= 2), "gold"),
                ((d < 12.6) & (y == 3) & (d > 9.5), "purpur"), ((d < 9.5) & (y == 3), "obsidian"), ((d < 9.5) & (y == 3) & ((x * 5 + z * 9) % 13 == 0), "perle_y"),
                ((y < 0) & (d < 13.0 * (1 + y / 22.0) + 1.4 * np.sin(x * 0.9) * np.cos(z * 1.1)), "obsidian"),
                ((y < 0) & (d < 13.0 * (1 + y / 22.0) + 1.4 * np.sin(x * 0.9) * np.cos(z * 1.1)) & (np.sin(x * 1.1 + y * 0.8 + z * 0.7) > 0.62), "amethyst")]
    b.form((px - 26, -22, pz - 26), (px + 26, 3, pz + 26), fn)


def zeichen(b: Buehne):
    """Zwölf Steine am Rand, schräg zur Mitte geneigt, auf jedem ein Zeichen aus Sternen."""
    z = np.random.default_rng(71)
    for k in range(12):
        w = 15.0 + k * 30.0
        if abs((w - 270 + 180) % 360 - 180) < 20:
            continue
        gross = abs((w + 45.0) % 90.0) < 1.0                                                       # hinter den Kolossen stehen die vier größten, weiter draußen
        hoch, breit = (88, 17.0) if gross else (58 + 9 * math.sin(k * 2.1), 9.5)
        cx, cz = polar(116.0 if gross else 97.0, w)
        if gross:
            podest(b, w)
        ux, uz = polar(1.0, w)                                                                     # nach außen
        sx, sz = -uz, ux                                                                           # zur Seite
        n = int(z.integers(5, 8))
        orte = [(z.uniform(-6.0, 6.0) * breit / 9.5, 14 + (hoch - 24) * (i + 0.5) / n) for i in range(n)]

        def fn(x, y, zz, hoch=hoch, orte=orte, breit=breit, gross=gross):
            t = (x - cx) * ux + (zz - cz) * uz + (y - 2) * 0.10                                     # oben weiter innen
            s = (x - cx) * sx + (zz - cz) * sz
            weite = breit - np.clip((y - hoch + breit) / (breit + 2.0), 0, 1) ** 2 * breit * 0.74 + 0.5 * np.sin(y * 0.35)
            platte = (np.abs(t) <= 2.6) & (np.abs(s) <= weite) & (y >= -3) & (y <= hoch)
            vorn = platte & (t < -1.5)
            out = [(platte, "schwarzziegel"), (platte & (np.sin(x * 0.7 + y * 0.9 + zz * 0.5) > 0.55), "obsidian"), (platte & (np.abs(s) > weite - 1.4), "purpur_y"),
                   (platte & (np.abs(s) > weite - 1.4) & (np.floor(y / 6) % 3 == 0), "gold"), ((np.abs(t) <= 4.5) & (np.abs(s) <= breit + 2.5) & (y >= -5) & (y <= 3), "schwarzstein"),
                   ((np.abs(t) <= 4.5) & (np.abs(s) <= breit + 2.5) & (y == 3) & ((np.abs(t) > 3.5) | (np.abs(s) > breit + 1.4)), "gold")]
            for (a0, h0), (a1, h1) in zip(orte, orte[1:]):
                l2 = (a1 - a0) ** 2 + (h1 - h0) ** 2
                q = np.clip(((s - a0) * (a1 - a0) + (y - h0) * (h1 - h0)) / l2, 0, 1)
                out.append((vorn & (np.hypot(s - a0 - q * (a1 - a0), y - h0 - q * (h1 - h0)) < (1.0 if gross else 0.62)), "amethyst"))
            for i, (a0, h0) in enumerate(orte):
                out.append((vorn & (np.abs(s - a0) + np.abs(y - h0) < (2.7 if i % 3 == 1 else 1.7) * (1.6 if gross else 1.0)), "perle_y"))
            return out
        b.form((cx - 26, -6, cz - 26), (cx + 26, hoch + 2, cz + 26), fn)
        # Kristalle an seinem Fuß
        for i in range(5):
            s = (i - 2) * 4.6 + z.uniform(-1, 1)
            fx, fz = cx + sx * s + ux * z.uniform(-7, -4), cz + sz * s + uz * z.uniform(-7, -4)
            l = z.uniform(6, 15)
            b.rundstab((fx, -2, fz), (fx - ux * l * 0.35 + sx * s * 0.08, -2 + l, fz - uz * l * 0.35 + sz * s * 0.08), 1.9, "amethyst", 0.2)
            b.rundstab((fx, -2, fz), (fx - ux * l * 0.2 + sx * s * 0.05, -2 + l * 0.6, fz - uz * l * 0.2 + sz * s * 0.05), 0.7, "perle_y", 0.3)


def tor(b: Buehne):
    """Das Tor der Sterne: ein stehender Ring, achtzig Blöcke hoch, in dem sich eine Galaxie dreht; davor Stufen und der Altar."""
    x, z = b.x, b.z
    for h in range(1, 8):
        vorn = -62.0 - h * 1.15
        m = (z <= vorn + (x / 24.0) ** 2 * 5.0) & (np.abs(x) <= 25.0 - h * 0.6) & (z >= -84)
        rand = m & (z > vorn + (x / 24.0) ** 2 * 5.0 - 1.1)
        b.flach(m, h, "schwarzziegel")
        b.flach(rand, h, "purpur" if h % 2 else "gold")
    b.flach(np.hypot(x, z + 75) < 4.6, 7, "gold")
    b.flach(np.hypot(x, z + 75) < 3.0, 7, "perle_y")
    cy, cz, ra = 42, -96, 36.0

    def fn(x, y, zz):
        d = np.hypot(x, y - cy)
        a = np.degrees(np.arctan2(y - cy, x)) % 360.0
        t = zz - cz
        kranz = (d > ra - 4.0) & (d < ra + 4.0) & (np.abs(t) < 4.2 - np.abs(d - ra) * 0.45)
        arm = (a - 360.0 * np.log(np.maximum(d, 1.5) / 1.5) / math.log(24.0) * 1.1) % 180.0
        nah = np.minimum(arm, 180.0 - arm)
        u = np.clip(1.0 - nah / 44.0, 0, 1) + np.clip(1.0 - d / 10.0, 0, 1) * 1.2 + 0.18 * np.sin(x * 0.9 + y * 1.3) * np.cos(y * 0.7 - x * 0.4)
        scheibe = (d < ra - 3.6) & (np.abs(t + 1.5 - 0.10 * d) < 0.8)
        zack = np.abs(a % 30.0 - 15.0)
        out = [(scheibe, "glas_schwarz"), (scheibe & (u > 0.25), "glas_blau"), (scheibe & (u > 0.48), "glas_violett"), (scheibe & (u > 0.72), "magentabeton"), (scheibe & (u > 0.92), "perle_z"),
               (scheibe & ((x * 7 + y * 13) % 29 == 0), "seelaterne"), (kranz, "obsidian"), (kranz & (np.abs(d - ra) > 2.6), "gold"), (kranz & (np.abs(d - ra) < 1.1) & (np.abs(a % 10.0 - 5.0) < 2.2), "amethyst"),
               (kranz & (zack < 2.6), "perle_z"), ((d >= ra + 3.5) & (d < ra + 15.0) & (np.abs(t) < 1.5) & (zack < 5.5 - (d - ra - 3.5) * 0.46), "purpur"),
               ((d >= ra + 3.5) & (d < ra + 12.0) & (np.abs(t) < 1.9) & (zack < 1.4), "amethyst")]
        return [(m & (y > -3), s) for m, s in out]
    b.form((-54, -3, cz - 6), (54, cy + 54, cz + 6), fn)
    # zwei Wächter aus Kristall tragen es
    for s in (-1, 1):
        for i, (dx, hoch, dick) in enumerate(((30, 46, 5.0), (37, 34, 4.2), (24, 27, 3.6), (44, 24, 3.4), (34, 18, 3.0))):
            b.rundstab((s * dx, -4, cz + 4 - i), (s * (dx + 7), hoch, cz - 4 + i * 2), dick, "amethyst", 0.3)
            b.rundstab((s * dx, -4, cz + 4 - i), (s * (dx + 5), hoch * 0.7, cz - 1 + i * 2), dick * 0.45, "perle_y", 0.4)


def ferne(b: Buehne):
    """Bruchstücke des alten Hofs treiben im All: geborstene Säulen, Bögen, Brocken."""
    from .hof import saeule
    z = np.random.default_rng(13)
    for k in range(12):
        g = k * 30.0 + z.uniform(-5, 5)
        if abs((g - 270 + 180) % 360 - 180) < 30:
            continue
        px, pz = polar(z.uniform(116, 126), g)
        y, rr = z.uniform(-4, 78), z.uniform(4.0, 7.5)

        def fn(x, yy, zz, px=px, pz=pz, y=y, rr=rr):
            d = np.sqrt((x - px) ** 2 + ((yy - y) * 1.35) ** 2 + (zz - pz) ** 2) * (1 + 0.22 * np.sin(x * 0.9 + zz * 0.8) * np.cos(yy * 1.1))
            return [(d < rr, "obsidian"), ((d < rr) & (np.sin(x * 1.2 - yy + zz * 0.7) > 0.5), "schwarzstein"), ((d < rr) & (np.sin(x * 0.8 + yy * 1.4 + zz * 1.1) > 0.90), "amethyst")]
        b.form((px - rr * 1.3, y - rr, pz - rr * 1.3), (px + rr * 1.3, y + rr, pz + rr * 1.3), fn)
        if k % 3 == 0:
            saeule(b, round(px), round(pz), 1.7, int(y + rr * 0.55), int(y + rr * 0.55) + int(z.integers(8, 16)), 3)


def bauen() -> Buehne:
    b = Buehne("firmament", 11)
    boden(b)
    for k in range(12):
        px, pz = polar(OBELISKEN, 15.0 + k * 30.0)
        obelisk(b, round(px), round(pz), 15)
    zeichen(b)
    tor(b)
    ferne(b)
    b.hohl()
    return b
