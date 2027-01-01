"""Vierte Bühne: das All. Alles ist zerbrochen: eine Scheibe aus dunklem Glas, in der Sterne schwimmen, von Rissen aus Licht durchzogen; um sie treiben die Trümmer der drei Höfe davor,
und im Norden öffnet sich ein Auge, groß wie eine Burg."""
from __future__ import annotations

import math

import numpy as np
from scipy.spatial import cKDTree

from .grund import WEIT, Buehne, polar


def boden(b: Buehne):
    r, g, x, z = b.r, b.grad, b.x, b.z
    w = np.random.default_rng(8)
    # Schollen: Zellen, zum Rand hin immer weiter auseinander und auf verschiedener Höhe
    punkte = [(0.0, 0.0)]
    for rr, n in ((17, 7), (33, 13), (49, 19), (65, 25), (80, 31), (96, 30)):
        for k in range(n):
            px, pz = polar(rr + w.uniform(-3, 3), (k + w.uniform(0.25, 0.75)) * 360 / n)
            punkte.append((px, pz))
    punkte = np.array(punkte)
    d, i = cKDTree(punkte).query(np.stack([x.ravel(), z.ravel()], 1), k=2)
    spalt = (d[:, 1] - d[:, 0]).reshape(x.shape)
    zelle = i[:, 0].reshape(x.shape)
    fern = np.hypot(punkte[:, 0], punkte[:, 1])[zelle]
    innen = (r < 64.0) & (fern < 74)
    weit = np.where(innen, 0.0, 2.2 + np.clip((fern - 60) * 0.10, 0, 4.5))
    scholle = (spalt > weit) & (r < 104)
    hoehen = np.round(w.uniform(-5, 7, len(punkte)))
    hoehen[np.hypot(punkte[:, 0], punkte[:, 1]) < 74] = 0
    for k in range(len(punkte)):
        m = scholle & (zelle == k) & ((fern < 74) | (w.random() > 0.16))
        if not m.any():
            continue
        h = int(hoehen[k])
        if fern[m][0] < 74:
            m &= (r < 64) | (spalt > 1.6)
        b.misch(m, h, [("schwarzbeton", 0.48), ("obsidian", 0.34), ("blaubeton", 0.18)])
        b.flach(m, h - 1, "schwarzbeton")
        b.misch(m & (spalt > weit + 1.5), h - 2, [("obsidian", 0.6), ("weinend", 0.4)])
        b.flach(m & (spalt < weit + 1.3), h, "lapis" if h == 0 else "amethyst")
    # Risse aus Licht zwischen den inneren Schollen
    riss = innen & (spalt < 0.85)
    b.misch(riss, 0, [("seelaterne", 0.55), ("perle_y", 0.45)])
    b.flach(riss, -1, "seelaterne")
    # Sterne im Glas, und in der Mitte ein Stern mit sechzehn Spitzen
    b.flach(innen & ~riss & (b.zufall > 0.982), 0, "perle_y")
    b.flach(innen & ~riss & (b.zufall > 0.972) & (b.zufall <= 0.982), 0, "hellblau")
    a = np.abs((g + 11.25) % 22.5 - 11.25)
    lang = np.where(np.round(g / 22.5) % 4 == 0, 25.0, np.where(np.round(g / 22.5) % 2 == 0, 16.0, 10.0))
    stern = a < 10.5 * np.clip(1 - r / lang, 0, 1) ** 1.2 + np.where(r < 4.6, 30, 0)
    b.flach((r < 26) & stern, 0, "perle_y")
    b.flach(r < 3.0, 0, "diamant")
    for rr in (29.5, 47.0, 62.5):
        b.flach(innen & (np.abs(r - rr) < 0.7), 0, "diamant" if rr > 60 else "weissbeton")


def auge(b: Buehne):
    """Das Auge im Norden: Lider aus Obsidian, eine Iris aus Sternen, die Pupille ein Spalt ins Nichts."""
    x, z = b.x, b.z
    for h in range(1, 8):
        vorn = -61.0 - h * 1.15
        m = (z <= vorn + (x / 24.0) ** 2 * 5.0) & (np.abs(x) <= 25.0 - h * 0.6) & (z >= -84)
        b.flach(m, h, "obsidian")
        b.flach(m & (z > vorn + (x / 24.0) ** 2 * 5.0 - 1.1), h, "lapis" if h % 2 else "perle_y")
    b.flach(np.hypot(x, z + 74) < 4.6, 7, "diamant")
    b.flach(np.hypot(x, z + 74) < 3.0, 7, "perle_y")
    cy, cz, halb, hoch = 50, -104, 62.0, 30.0

    def fn(x, y, zz):
        dx, dy, dz = x, y - cy, zz - cz
        u = np.clip(np.abs(dx) / halb, 0, 1)
        lid = hoch * (1 - u ** 1.8) ** 0.9
        bauch = 6.5 * np.sqrt(np.clip(1 - (dx / halb) ** 2 - (dy / hoch) ** 2, 0, 1))                   # der Augapfel wölbt sich nach vorn
        offen = np.abs(dy) < lid
        vorn = np.abs(dz - bauch) < 1.3
        d = np.hypot(dx, dy)
        a = np.degrees(np.arctan2(dy, dx)) % 360
        faser = 0.5 + 0.5 * np.sin(np.radians(a * 24.0) + d * 0.5)
        pupille = np.hypot(dx * 2.9, dy) < 15.0
        iris = d < 25.0
        out = [(vorn & offen, "schwarzbeton"), (vorn & offen & ((x * 5 + y * 11) % 37 == 0), "perle_z"), (vorn & offen & iris, "blaubeton"), (vorn & offen & iris & (faser > 0.35), "hellblau"),
               (vorn & offen & iris & (faser > 0.72) & (d < 21), "diamant"), (vorn & offen & (np.abs(d - 24.0) < 1.5), "violettbeton"), (vorn & offen & (d < 15.5) & (faser > 0.45), "perle_z"),
               (vorn & offen & pupille, "schwarzbeton"), (vorn & offen & (np.hypot(dx * 2.9, dy) < 17.0) & ~pupille, "seelaterne")]
        rand = (np.abs(dy) >= lid) & (np.abs(dy) < lid + 4.5 + 2.0 * (1 - u)) & (np.abs(dz - 3) < 4.5) & (np.abs(dx) < halb + 7)
        out += [(rand, "obsidian"), (rand & (np.abs(dy) < lid + 1.4), "amethyst"), (rand & (np.sin(x * 0.8 + y * 0.6) > 0.72), "weinend")]
        return [(m & (y > -6), s) for m, s in out]
    b.form((-halb - 8, cy - hoch - 8, cz - 6), (halb + 8, cy + hoch + 8, cz + 12), fn)
    # Wimpern wie Strahlen
    for s in (-1, 1):
        for k in range(13):
            u = -0.9 + 1.8 * k / 12
            px, lid = u * halb, hoch * (1 - abs(u) ** 1.8) ** 0.9 + 4.0
            l = 17.0 - 7.0 * abs(u) + (4.0 if k % 2 else 0.0)
            rich = np.array([u * 0.9, s * 1.0])
            rich = rich / np.hypot(*rich)
            b.rundstab((px, cy + s * lid, cz + 3), (px + rich[0] * l, cy + s * lid + rich[1] * l, cz + 9), 1.9, "amethyst", 0.3)
            b.rundstab((px, cy + s * lid, cz + 3.6), (px + rich[0] * l * 0.7, cy + s * lid + rich[1] * l * 0.7, cz + 8), 0.8, "perle_z", 0.3)


def truemmer(b: Buehne):
    """Was von den drei Höfen blieb: eine Säule, ein Torbogen, ein Zeichen, ein Pylon, ein Stück Sonne – schräg, geborsten, schwebend."""
    z = np.random.default_rng(31)

    def stein(px, pz, y, rr, grund, ader, licht):
        def fn(x, yy, zz):
            d = np.sqrt((x - px) ** 2 + ((yy - y) * 1.25) ** 2 + (zz - pz) ** 2) * (1 + 0.24 * np.sin(x * 0.9 + zz * 0.8) * np.cos(yy * 1.1))
            return [(d < rr, grund), ((d < rr) & (np.sin(x * 1.2 - yy + zz * 0.7) > 0.55), ader), ((d < rr) & (np.sin(x * 0.8 + yy * 1.4 + zz * 1.1) > 0.93), licht)]
        b.form((px - rr * 1.4, y - rr * 1.2, pz - rr * 1.4), (px + rr * 1.4, y + rr * 1.2, pz + rr * 1.4), fn)
    for k in range(22):
        g = k * 360 / 22 + z.uniform(-4, 4)
        if abs((g - 270 + 180) % 360 - 180) < 32:
            continue
        px, pz = polar(z.uniform(104, 126), g)
        y = z.uniform(-14, 84)
        stein(px, pz, y, z.uniform(3.0, 7.5), *(("kalzit", "quarz", "gold"), ("obsidian", "schwarzstein", "amethyst"), ("schwarzstein", "magma", "pilzlicht"))[k % 3])
    # geborstene Säulen des ersten Hofs, schräg im Raum
    for g, y, kx, ky, lang in ((20, 6, 0.5, 0.86, 44), (68, 18, -0.62, 0.78, 36), (118, -4, 0.35, 0.93, 52), (162, 24, -0.8, 0.6, 30), (205, 2, 0.55, 0.83, 40), (340, 14, -0.45, 0.89, 46)):
        px, pz = polar(98, g)
        sx, sz = polar(1.0, g + 90)
        a = np.array([px, y, pz])
        e = a + np.array([sx * kx, ky, sz * kx]) * lang
        n = (e - a) / np.linalg.norm(e - a)
        q = np.array([-n[2], 0.0, n[0]])
        q = q / max(1e-6, np.linalg.norm(q))
        h = np.cross(n, q)

        def fn(x, y, zz, a=a, n=n, q=q, h=h, lang=float(np.linalg.norm(e - a))):
            rel = (x - a[0], y - a[1], zz - a[2])
            t = rel[0] * n[0] + rel[1] * n[1] + rel[2] * n[2]
            u, v = rel[0] * q[0] + rel[2] * q[2], rel[0] * h[0] + rel[1] * h[1] + rel[2] * h[2]
            d, w = np.hypot(u, v), np.degrees(np.arctan2(v, u)) % 360
            zacken = 3.0 * np.sin(u * 1.3) + 2.4 * np.cos(v * 1.7)                                       # unten abgebrochen
            platte = np.maximum(np.abs(u), np.abs(v))
            schaft = (t > zacken) & (t < lang) & (d < 3.9 - 0.5 * t / lang)
            out = [(schaft, "quarz"), (schaft & (np.abs(w % 45 - 22.5) < 8) & (d > 2.7), "kalzit")]
            for s in (0.30, 0.66):
                out.append(((np.abs(t - lang * s) < 1.0) & (d < 4.3), "gold"))
            k = np.clip((t - lang) / 4.5, 0, 1)
            out += [((t >= lang) & (t < lang + 4.5) & (d < 3.4 + 2.8 * k ** 1.7), "gemeisselt"), ((t >= lang) & (t < lang + 4.5) & (d < 3.4 + 2.8 * k ** 1.7) & (d > 2.3 + 2.8 * k ** 1.7) & (np.abs(w % 30 - 15) < 6), "gold"),
                    ((t >= lang + 4.5) & (t < lang + 6.3) & (platte < 6.4), "quarzziegel"), ((t >= lang + 4.5) & (t < lang + 5.4) & (platte < 6.4) & (platte > 5.3), "gold")]
            return out
        b.form(np.minimum(a, e) - 12, np.maximum(a, e) + 12, fn)
    # ein Stück der alten Sonne
    px, pz = polar(104, 92)
    b.form((px - 20, 30, pz - 20), (px + 20, 70, pz + 20), lambda x, y, zz: [(m & (x - px + (y - 50) * 0.6 > -4 + 3 * np.sin(y * 0.9)), s) for m, s in (
        ((np.abs(zz - pz) < 2.4) & (np.hypot(x - px, y - 50) < 17), "gold"), ((np.abs(zz - pz) < 2.9) & (np.hypot(x - px, y - 50) < 12) & (np.abs(np.degrees(np.arctan2(y - 50, x - px)) % 30 - 15) < 7), "ocker_z"),
        ((np.abs(zz - pz) < 3.3) & (np.hypot(x - px, y - 50) < 6), "perle_z"))])


def bauen() -> Buehne:
    b = Buehne("all", 19)
    boden(b)
    auge(b)
    truemmer(b)
    b.hohl()
    return b
