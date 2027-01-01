"""Dritte Bühne: das Herz der Sonne. Eine Scheibe aus Sonnenglut mit Körnung und Flecken; ringsum bäumen sich Bögen aus Plasma auf, schwarze Pylone halten sie, und im Norden
verschlingt ein Loch im Himmel das Licht."""
from __future__ import annotations

import math

import numpy as np
from scipy.spatial import cKDTree

from .grund import WEIT, Buehne, polar, winkel
from .hof import KOLOSS


def boden(b: Buehne):
    r, g, x, z = b.r, b.grad, b.x, b.z
    rand = 71.0 + 3.0 * np.sin(np.radians(g * 5.0 + 40)) + (b.rauschen(3, 2) - 0.5) * 12.0
    platz = r < np.maximum(65.0, rand)
    b.flach(platz, -1, "pilzlicht")
    b.flach(platz & (b.rauschen(5, 3) > 0.3), -2, "magma")
    # Körnung: Zellen, innen hell, an den Rändern dunkler (wie auf der echten Sonne)
    w = np.random.default_rng(4)
    punkte = w.uniform(-90, 90, (900, 2))
    d, _ = cKDTree(punkte).query(np.stack([x.ravel(), z.ravel()], 1), k=2)
    spalt = (d[:, 1] - d[:, 0]).reshape(x.shape)
    hitze = np.clip(1.12 - r / 66.0, 0, 1) + np.clip(spalt / 5.0, 0, 1) * 0.42 - 0.20 + (b.rauschen(6, 9) - 0.5) * 0.35
    fleck = np.zeros(x.shape)
    for k, (rr, gg, gr) in enumerate(((37, 24, 6.2), (48, 118, 7.4), (41, 205, 5.0), (52, 318, 6.6), (29, 285, 3.6))):
        px, pz = polar(rr, gg)
        fleck = np.maximum(fleck, np.clip(1.25 - np.hypot(x - px, (z - pz) * 1.2) / gr + 0.16 * np.sin(np.degrees(np.arctan2(z - pz, x - px)) * 0.2), 0, 1.2))
    hitze -= fleck * 1.3
    b.flach(platz, 0, "schwarzstein")
    for ab, was in ((-0.45, "magma"), (-0.12, "roter_sandstein"), (0.10, "orangebeton"), (0.30, "pilzlicht"), (0.52, "gelbbeton"), (0.76, "leuchtstein"), (1.02, "ocker_y"), (1.28, "perle_y")):
        b.flach(platz & (hitze > ab), 0, was)
    # Strahlen aus Gold, die sich nach außen winden
    for k in range(16):
        gg = (g - k * 22.5 - r * 0.55 + 180.0) % 360.0 - 180.0
        b.flach((r > 15) & (r < 63) & (np.abs(gg) < np.degrees(np.where(k % 2, 0.55, 0.95) / np.maximum(r, 1))), 0, "gold")
    for rr in (15.0, 34.0, 63.5):
        b.flach(np.abs(r - rr) < 0.8, 0, "gold")
    b.flach((np.abs(r - 34.0) < 2.0) & (np.abs(g % 15.0 - 7.5) < 1.0), 0, "goldschwarz")
    # am Rand reißt die Glut auf: Lava fließt über die Kante
    for k in range(22):
        px, pz = polar(70.0 + w.uniform(-2, 2), k * 360 / 22 + w.uniform(-5, 5))
        m = (np.hypot(x - px, z - pz) < w.uniform(1.5, 3.4)) & (r > 65)
        b.flach(m, 0, "lava")
        aussen = m & (r > 71.0)
        b.flach(aussen, -int(w.integers(14, 40)), "lava", -1)


def bogen(b: Buehne, w0: float, w1: float, r0: float, hoch: float, dick: float, neigung: float, saat: int):
    """Ein Bogen aus Plasma zwischen zwei Stellen am Rand: viele verdrillte Fäden."""
    z = np.random.default_rng(saat)
    a = np.array([*polar(r0, w0)])
    e = np.array([*polar(r0, w1)])
    m = (a + e) / 2
    aussen = m / max(1e-6, np.hypot(*m))
    stoffe = ("glas_orange", "pilzlicht", "glas_gelb", "gelbbeton", "orangebeton", "ocker_y")
    for f in range(13):
        phase, radius = z.uniform(0, 2 * math.pi), dick * math.sqrt(z.uniform(0.02, 1.0))
        vor = None
        kern = f < 3
        for i in range(61):
            u = i / 60
            bau = math.sin(math.pi * u) ** 0.72
            weit = 1.0 + 0.5 * bau
            dreh = phase + u * 7.5
            p = a + (e - a) * u
            px = p[0] + aussen[0] * neigung * bau + math.cos(dreh) * radius * weit * (0.25 if kern else 1.0)
            pz = p[1] + aussen[1] * neigung * bau + math.sin(dreh) * radius * weit * (0.25 if kern else 1.0)
            y = -2 + hoch * bau + math.cos(dreh * 1.3) * radius * 0.7
            jetzt = (px, y, pz)
            if vor is not None:
                b.rundstab(vor, jetzt, 1.5 if kern else 0.8, "ocker_y" if kern else stoffe[f % len(stoffe)])
            vor = jetzt


def pylon(b: Buehne, w: float, hoch: int):
    """Ein Pylon aus schwarzem Stein und Gold, wie eine Klaue zur Mitte gebogen, in der Spitze eine Sonne."""
    ux, uz = polar(1.0, w)
    vor = None
    for i in range(33):
        u = i / 32
        r = 96.0 + 9.0 * math.sin(math.pi * u * 0.9) - 24.0 * max(0.0, u - 0.55) ** 1.4 * 2.0
        p = (ux * r, -12 + (hoch + 12) * u, uz * r)
        dick = 6.2 * (1 - u) ** 0.8 + 1.3
        if vor:
            # Gestein in Schuppen: jede Lage ragt oben ein wenig über die vorige; zur Mitte hin eine glühende Ader
            b.rundstab(vor, p, dick * (1.0 + 0.16 * (i % 4) / 3), "schwarzziegel" if i % 4 else "schwarzstein", dick * (1.0 + 0.16 * (i % 4) / 3))
            if i in (9, 21, 29):
                b.rundstab(((vor[0] + p[0]) / 2, (vor[1] + p[1]) / 2, (vor[2] + p[2]) / 2), ((vor[0] + p[0]) / 2, (vor[1] + p[1]) / 2 + 0.6, (vor[2] + p[2]) / 2), dick * 1.16 + 0.9, "gold")
            for s in (-0.55, 0.0, 0.55):
                sx, sz = -uz * s * dick * 0.9, ux * s * dick * 0.9
                tief = dick * (1.0 - 0.35 * abs(s))
                if (i + int(s * 7)) % 6 < 4:
                    b.rundstab((vor[0] - ux * tief + sx, vor[1], vor[2] - uz * tief + sz), (p[0] - ux * tief + sx, p[1], p[2] - uz * tief + sz), 0.75, "magma" if s else "pilzlicht")
            if i % 4 == 2 and i < 26:
                # Dornen nach außen
                b.rundstab((p[0] + ux * dick * 0.6, p[1], p[2] + uz * dick * 0.6), (p[0] + ux * (dick + 6.5), p[1] + 6.0, p[2] + uz * (dick + 6.5)), 1.7, "schwarzstein", 0.3)
        vor = p
    b.rundstab((vor[0] - ux * 3, vor[1] + 3, vor[2] - uz * 3), (vor[0] - ux * 3, vor[1] + 3, vor[2] - uz * 3), 4.2, "pilzlicht")
    b.rundstab((vor[0] - ux * 3, vor[1] + 3, vor[2] - uz * 3), (vor[0] - ux * 3, vor[1] + 3.1, vor[2] - uz * 3), 3.1, "ocker_y")


def podest(b: Buehne, w: float):
    """Worauf ein Koloss steht: erkaltete Kruste, in deren Rissen es glüht."""
    px, pz = polar(KOLOSS, w)
    ux, uz = polar(1.0, w)

    def fn(x, y, z):
        d = np.hypot(x - px, z - pz) + 0.9 * np.sin(x * 0.8) * np.cos(z * 0.9)
        laengs, quer = (x - px) * ux + (z - pz) * uz, np.abs((x - px) * -uz + (z - pz) * ux)
        platte = (d < 14.0) | (laengs < 0) & (laengs > -24) & (quer < 7.0)
        riss = np.sin(x * 0.9 + 2 * np.sin(z * 0.35)) * np.sin(z * 0.8 + 2 * np.sin(x * 0.3)) > 0.72
        return [(platte & (y >= 0) & (y <= 3) & ((y == 0) | (laengs > -18 + y * 2.0) & (quer < 7.0) | (d < 14)), "schwarzstein"), (platte & riss & (y >= 0) & (y <= 3) & ((d < 14) | (y == 0)), "magma"),
                ((d < 11.4) & (d > 10.2) & (y == 3), "gold"), ((y < 0) & (d < 13.0 * (1 + y / 20.0)), "schwarzstein"), ((y < 0) & (d < 13.0 * (1 + y / 20.0)) & (np.sin(x * 1.1 + y * 0.9 + z) > 0.5), "magma")]
    b.form((px - 26, -20, pz - 26), (px + 26, 3, pz + 26), fn)


def loch(b: Buehne):
    """Im Norden: das Loch, das das Licht verschlingt: eine schwarze Kugel, um die eine gleißende Scheibe kreist."""
    x, z = b.x, b.z
    for h in range(1, 8):
        vorn = -61.0 - h * 1.15
        m = (z <= vorn + (x / 24.0) ** 2 * 5.0) & (np.abs(x) <= 25.0 - h * 0.6) & (z >= -84)
        rand = m & (z > vorn + (x / 24.0) ** 2 * 5.0 - 1.1)
        b.flach(m, h, "schwarzziegel")
        b.flach(rand, h, "gold" if h % 2 else "magma")
    b.flach(np.hypot(x, z + 75) < 4.6, 7, "gold")
    b.flach(np.hypot(x, z + 75) < 3.0, 7, "ocker_y")
    cy, cz, ra = 52, -104, 19.0
    kipp = math.radians(17.0)

    def fn(x, y, zz):
        dx, dy, dz = x, y - cy, zz - cz
        d = np.sqrt(dx ** 2 + dy ** 2 + dz ** 2)
        q = dy * math.cos(kipp) - dz * math.sin(kipp) + 0.10 * dx                                      # Höhe über der Scheibe
        p = np.sqrt(np.maximum(0, d ** 2 - q ** 2))
        a = np.degrees(np.arctan2(dy * math.sin(kipp) + dz * math.cos(kipp), dx))
        streif = np.sin(np.radians(a * 3.0) + p * 0.75) * 0.5 + 0.5
        scheibe = (np.abs(q) < 1.3 - (p - 24) * 0.018) & (p > ra + 3.5) & (p < 45.0)
        schein = (np.abs(np.hypot(dx, dy) - ra - 2.2) < 1.6) & (np.abs(dz - 2) < 1.4)                 # das Licht, das um die Kugel gebogen wird
        return [(d < ra, "schwarzbeton"), (schein, "ocker_z"), (scheibe, "orangebeton"), (scheibe & (p < 39 - streif * 5), "pilzlicht"), (scheibe & (p < 33 - streif * 4), "gelbbeton"),
                (scheibe & (p < 28.5), "ocker_y"), (scheibe & (p < 25.0), "perle_y"), (scheibe & (p > 40) & (streif > 0.5), "luft")]
    b.form((-47, cy - 24, cz - 32), (47, cy + 24, cz + 32), fn)


def brocken(b: Buehne):
    z = np.random.default_rng(23)
    for k in range(26):
        g = k * 360 / 26 + z.uniform(-5, 5)
        if abs((g - 270 + 180) % 360 - 180) < 24:
            continue
        px, pz = polar(z.uniform(78, 124), g)
        y, rr = z.uniform(-10, 70) if k % 3 else z.uniform(-12, 4), z.uniform(1.8, 5.5)

        def fn(x, yy, zz, px=px, pz=pz, y=y, rr=rr):
            d = np.sqrt((x - px) ** 2 + ((yy - y) * 1.2) ** 2 + (zz - pz) ** 2) * (1 + 0.25 * np.sin(x * 1.1 + zz * 0.9) * np.cos(yy * 1.3))
            return [(d < rr, "schwarzstein"), ((d < rr) & (np.sin(x * 1.3 - yy * 1.1 + zz * 0.8) > 0.55), "magma"), (d < rr * 0.55, "pilzlicht")]
        b.form((px - rr * 1.4, y - rr * 1.2, pz - rr * 1.4), (px + rr * 1.4, y + rr * 1.2, pz + rr * 1.4), fn)


def bauen() -> Buehne:
    b = Buehne("sonne", 7)
    boden(b)
    # hinter jedem Koloss bäumt sich ein Bogen aus Plasma auf, kleinere dazwischen
    for k, w in enumerate((45.0, 135.0, 225.0, 315.0)):
        bogen(b, w - 22.0, w + 22.0, 94, (76, 84, 72, 80)[k], 4.6, 20, 1 + k)
        podest(b, w)
    bogen(b, 78, 104, 80, 36, 3.0, 12, 5)
    bogen(b, 168, 190, 80, 32, 2.8, 12, 6)
    bogen(b, 352, 376, 80, 34, 3.0, 12, 7)
    for k, w in enumerate((8.0, 78.0, 98.0, 172.0, 188.0, 352.0, 244.0, 296.0)):
        pylon(b, w, 64 if k % 2 else 50)
    loch(b)
    brocken(b)
    b.hohl()
    return b
