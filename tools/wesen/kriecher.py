"""
Die Kriecher (2.0, Teil 6): elf Arten und der Riese, jede mit eigenem Körper.

    kriecher.py schau AUS.jpg [ART…]      ein Bogen (ohne Namen: alle)
"""
from __future__ import annotations

import math
import random
import sys
import time
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from formen import *  # noqa: E402,F401,F403
from formen import _v  # noqa: E402
from gestalt import Wesen, netz  # noqa: E402

ARTEN: dict = {}


def art(name: str, titel: str):
    def deco(f):
        ARTEN[name] = (f, titel)
        return f
    return deco


# ================================================================== Wald: ein wandelnder Baumstumpf

@art("wald", "Waldkriecher")
def _():
    w = Wesen("wald")
    rinde = stoff("#6a4c30", dunkel=0.09, hell=0.80, kuehl=300, korn=0.7, zelle=0.9, muster=streifen((0.8, 4.2, 0.8), 1.7))
    kern = stoff("#c39a5c", dunkel=0.22, hell=0.95, kuehl=40)
    dunkel = stoff("#2a1a10", dunkel=0.05, hell=0.42, kuehl=10)
    glut = stoff("#ffb03a", dunkel=0.55, hell=1.0, eigen=1.0)
    glut2 = stoff("#ff7a1c", dunkel=0.45, hell=1.0, eigen=0.9)
    moos = stoff("#6d8f34", dunkel=0.17, hell=0.88, korn=1.4, zelle=0.6, kuehl=150)
    farn = stoff("#7fae3a", dunkel=0.22, hell=0.95, kuehl=140)
    hut = stoff("#c0402c", dunkel=0.18, hell=0.96, glanz=0.4, kuehl=340)
    weiss = stoff("#f4ead2", dunkel=0.36, hell=1.0, kuehl=40)

    # der Leib: ein verdrehter Stamm mit einer glühenden Höhle
    leib = w.k("leib", None, (0, 9, 0))
    stamm = weich(2.4, kapsel((0.3, 8.2, -0.6), (-0.4, 13.0, -0.4), 4.5, 3.8), kapsel((-0.4, 13.0, -0.4), (0.2, 18.8, 0.4), 3.8, 3.4),
                  kapsel((2.6, 8.4, 1.6), (0.8, 14.0, 1.6), 1.7, 1.1), kapsel((-2.8, 8.0, 1.2), (-1.8, 15.0, 1.6), 1.6, 0.9), kapsel((-1.6, 8.0, -3.0), (0.4, 16.0, -2.6), 1.7, 1.0))
    stamm_r = rau(stamm, 0.75, (1.3, 5.0, 1.3), 4)
    hoehle = weich(0.6, ei((0.2, 13.4, 4.0), (1.5, 2.9, 2.6)), ei((-0.5, 10.6, 4.2), (0.8, 1.6, 1.8)))
    leib(ohne(stamm_r, hoehle), rinde.mit(flecken=(wo(lambda p, n: hoehle(p) < 0.55, dunkel),)))
    w.info["verborgen"] = ("lid", "lid2")
    w.k("lid2", "leib", (0, 12.6, 1.6))(schnitt(stamm_r, hoehle), rinde)            # in der Tarnung ist die Höhle zu
    leib(rau(ei((0.0, 13.2, 1.0), (1.5, 2.7, 1.2)), 0.35, (0.8, 0.8, 0.8), 3), glut.mit(flecken=(flecken(0.9, 0.56, glut2, 4),)), wichtig=2)
    for a, b in (((1.5, 12.0, 3.0), (-0.9, 15.2, 2.9)), ((-1.4, 11.4, 2.9), (0.9, 13.8, 3.2))):
        leib(kapsel(a, b, 0.34, 0.26), rinde)                                    # Fasern über der Höhle
    leib(fetzen(stamm_r, 0.55, 2.6, 0.55, 12, ueber(11.0), hinter(2.0)), moos)
    # ein Büschel Farn und zwei Pilze auf der Schulter
    pilz(leib, 3.4, 16.6, -0.6, 1.7, 1.7, hut, weiss, (0, -24), weiss, stoff("#d8c49a", dunkel=0.28, hell=0.95), 3)
    pilz(leib, 4.2, 14.2, 0.6, 1.1, 1.1, hut, weiss, (10, -40), weiss, stoff("#d8c49a", dunkel=0.28, hell=0.95), 5)
    pilz(leib, 2.9, 14.6, -2.6, 0.9, 1.0, hut, weiss, (-30, -30), weiss, None, 8)
    for i in range(5):
        a = math.radians(150 + i * 26)
        leib(bogen((-3.0 + math.cos(a) * 1.9, 15.2, -1.2 + math.sin(a) * 1.6), 1.9, 100, 200, 0.24, 6, "z"), farn)

    # der Kopf: ein abgebrochener Stumpf
    kopf = w.k("kopf", "leib", (0, 18.4, 0))
    form_ = weich(1.4, kapsel((0, 19.8, 0.2), (0.2, 25.4, 0.1), 4.9, 5.2), kapsel((3.0, 19.4, 1.4), (4.2, 24.6, 1.2), 1.9, 1.5), kapsel((-3.4, 19.6, 1.0), (-4.0, 25.6, 0.6), 1.7, 1.6),
                  kapsel((0.4, 19.6, -3.2), (0.0, 25.2, -3.8), 2.0, 1.8))
    def bruch(p):
        """Oben abgesplittert: hohe Späne am Rand, Mulde in der Mitte."""
        w_ = np.arctan2(p[..., 2], p[..., 0])
        r = np.hypot(p[..., 0], p[..., 2])
        zack = rauschen(np.stack([np.cos(w_) * 3.1 + 9, np.sin(w_) * 3.1 + 9, np.zeros_like(w_)], -1), 1.0, 21)
        return (p[..., 1] - (23.6 + np.clip(r / 5.0, 0, 1.25) ** 2 * (0.4 + zack * 5.6))) * 0.72
    rumpf = schnitt(rau(form_, 0.7, (1.3, 4.6, 1.3), 6), bruch, ueber(18.2))
    augen = [gedreht(ei((s * 2.25, 22.1, 5.2), (1.5, 1.0, 1.9)), (s * 2.25, 22.1, 5.2), z=s * 20) for s in (1, -1)]
    schlund = weich(0.5, *[kapsel(a, b, 0.95, 0.95) for a, b in (((-2.9, 18.7, 4.7), (-1.2, 19.9, 5.2)), ((-1.2, 19.9, 5.2), (1.2, 19.9, 5.2)), ((1.2, 19.9, 5.2), (2.9, 18.7, 4.7)))])
    ringe = lambda p, n: np.sin(np.hypot(p[..., 0] * 1.05 - 0.4, p[..., 2]) * 4.4 + rauschen(p, 2.0, 5) * 2.0) * 1.5  # noqa: E731
    kopf(ohne(rumpf, *augen, schlund), rinde.mit(flecken=(
        wo(lambda p, n: np.minimum(np.minimum(augen[0](p), augen[1](p)), schlund(p)) < 0.5, dunkel),
        wo(lambda p, n: (bruch(p) > -0.8) & (n[..., 1] > 0.05), kern.mit(muster=ringe)))))
    w.k("lid", "kopf", (0, 21.0, 1.8))(schnitt(rumpf, vereint(*augen, schlund)), rinde)
    blick = w.k("augen", "kopf", (0, 21.95, 3.6))
    for s in (1, -1):
        blick(ei((s * 2.1, 21.95, 3.85), (0.95, 0.72, 0.7)), glut, wichtig=2)
        kopf(kapsel((s * 0.9, 23.0, 5.0), (s * 3.9, 23.9, 4.2), 0.62, 0.5), rinde)          # schwere Brauen
    for x, l in ((-2.0, 1.2), (-0.7, 1.5), (0.75, 1.3), (2.1, 1.1)):
        y = 20.5 - abs(x) * 0.36
        kopf(zahn((x, y, 5.0), (x * 1.02, y - l, 5.1), 0.46), kern)
    kopf(fetzen(rumpf, 0.6, 2.4, 0.46, 31, ueber(21.6), lambda p: 0.8 - p[..., 0] + p[..., 2] * 0.5), moos)
    zweig(kopf, [(3.6, 24.4, -0.6), (5.6, 27.0, -1.0), (6.0, 30.0, -1.6), (7.4, 32.4, -1.6)], 0.62, rinde.mit(hell=0.6), 0.26, ((1, (2.4, 1.0, 0.8)), (2, (-1.8, 1.8, 0.4))), farn, 7, 0.95, 4)
    zweig(kopf, [(-3.8, 24.2, -1.2), (-5.4, 26.2, -2.0), (-5.2, 28.4, -2.6)], 0.55, rinde.mit(hell=0.6), 0.24, ((1, (-1.9, 0.8, 0.6)),), farn, 3, 0.8, 9)

    # der Kiefer: ein Stück Rinde mit Holzzähnen und einem Bart aus Wurzeln
    kiefer = w.k("kiefer", "kopf", (0, 19.0, -0.6))
    kiefer(rau(weich(0.8, kapsel((-3.0, 17.7, 3.2), (0, 17.5, 4.9), 1.15), kapsel((0, 17.5, 4.9), (3.0, 17.7, 3.2), 1.15), kapsel((-2.8, 17.6, 3.0), (2.8, 17.6, 3.0), 1.4)), 0.35, (1.0, 1.4, 1.0), 8), rinde)
    for x in (-1.5, 0.0, 1.45):
        kiefer(zahn((x, 18.2, 5.3 - abs(x) * 0.3), (x, 19.5, 5.4 - abs(x) * 0.3), 0.42), kern)
    bart = w.k("bart", "kiefer", (0, 16.8, 4.4), schwingt=(0.10, 0.86, 1.0))
    for x, l in ((-1.7, 2.6), (-0.6, 3.6), (0.5, 3.0), (1.6, 2.2)):
        bart(strang([(x, 17.0, 4.6), (x * 1.15, 15.6, 5.2), (x * 1.05, 16.4 - l, 5.0)], 0.34, 0.16), rinde.mit(hell=0.8))

    # vier Wurzelbeine
    for n_, sx, sz_ in (("vl", 1, 1), ("vr", -1, 1), ("hl", 1, -1), ("hr", -1, -1)):
        hu, kn, fu = (sx * 2.6, 9.0, sz_ * 1.8), (sx * 5.2, 5.6, sz_ * 3.6), (sx * 5.8, 0.0, sz_ * 5.0)
        o, u = bein(w, "leib", n_, hu, kn, fu)
        o(rau(kapsel(hu, kn, 2.1, 1.5), 0.45, (1.2, 2.4, 1.2), 14 + sx + sz_ * 3), rinde)
        k = weich(0.9, kapsel(kn, (sx * 5.7, 1.4, sz_ * 4.6), 1.55, 1.15), kapsel((sx * 5.7, 1.6, sz_ * 4.6), (sx * 8.6, 0.35, sz_ * 5.4), 1.0, 0.35),
                  kapsel((sx * 5.6, 1.6, sz_ * 4.6), (sx * 6.2, 0.35, sz_ * 8.0), 1.05, 0.35), kapsel((sx * 5.4, 1.6, sz_ * 4.4), (sx * 3.2, 0.35, sz_ * 6.6), 0.85, 0.3))
        u(rau(k, 0.32, (1.1, 2.0, 1.1), 5 + sx * 2 + sz_), rinde)
        u(fetzen(k, 0.4, 1.8, 0.6, 3 + sx + sz_ * 2, ueber(2.5)), moos)
    return w


# ================================================================== Wüste: ein laufender Kaktus

@art("wueste", "Wüstenkriecher")
def _():
    w = Wesen("wueste")
    n_ = 11
    def furchen(m, tief=1.5):
        return lambda p, n: (np.abs(np.cos(np.arctan2(p[..., 2] - m[2], p[..., 0] - m[0]) * n_ / 2.0)) - 0.62) * 2.0 * tief
    gruen = stoff("#5f8f45", dunkel=0.15, hell=0.92, korn=0.5, zelle=0.7, kuehl=170, muster=furchen((0, 0, 0)))
    hell = stoff("#8fb45a", dunkel=0.2, hell=0.96, korn=0.5, zelle=0.7, kuehl=160)
    dunkel = stoff("#1f2a14", dunkel=0.05, hell=0.4, kuehl=120)
    dorn = stoff("#f2e6bd", dunkel=0.36, hell=1.0, kuehl=50)
    glut = stoff("#ff9a2e", dunkel=0.55, hell=1.0, eigen=1.0)
    sand = stoff("#d9b978", dunkel=0.26, hell=0.96, korn=1.2, zelle=0.6, kuehl=30)
    pink = stoff("#e8488a", dunkel=0.25, hell=0.98, kuehl=330)
    pink2 = stoff("#ff8fb8", dunkel=0.35, hell=1.0, kuehl=330)
    gelb = stoff("#ffd84a", dunkel=0.4, hell=1.0, kuehl=60)
    frucht = stoff("#b8323e", dunkel=0.18, hell=0.95, glanz=0.5, kuehl=340)

    def dornen(sz, m, r, ys, je=n_, lang=1.5, ab=0.0, ohne_vorn=None):
        """Dornenbüschel auf den Rippen eines Körpers mit den Halbachsen r."""
        rng = random.Random(int(m[1] * 10) + je)
        for y in ys:
            q = (y - m[1]) / r[1]
            c = math.sqrt(max(0.0, 1 - q * q))
            for i in range(je):
                a = 2 * math.pi * i / n_ + ab
                if ohne_vorn is not None and ohne_vorn(math.degrees(a) % 360, y):
                    continue
                p = (m[0] + math.cos(a) * r[0] * c * 0.99, y + rng.uniform(-0.4, 0.4), m[2] + math.sin(a) * r[2] * c * 0.99)
                for t in (-0.5, 0.45):
                    sz(stachel(p, (math.cos(a + t * 0.8), 0.35 + q * 0.7, math.sin(a + t * 0.8)), lang * rng.uniform(0.8, 1.2), 0.24), dorn, kontur=False)

    leib = w.k("leib", None, (0, 7, 0))
    m, r = (0, 12.2, 0), (5.6, 7.6, 5.3)
    rumpf = rippen(weich(1.5, ei(m, r), ei((0, 7.6, 0), (4.6, 4.0, 4.4))), m, n_, 0.85)
    leib(rumpf, gruen.mit(flecken=(flecken(2.6, 0.72, hell, 5),)))
    dornen(leib, m, r, (8.4, 11.4, 14.4, 17.0), ab=0.0)
    # eine Narbe quer über den Bauch, mit Dornen vernäht
    narbe = strang([(-3.2, 13.6, 4.3), (-1.0, 12.4, 5.3), (1.4, 11.8, 5.2), (3.2, 10.4, 4.3)], 0.5)
    leib(narbe, dunkel, wichtig=1.2)
    for x, y, z in ((-2.4, 13.2, 4.9), (-0.6, 12.2, 5.7), (1.2, 11.9, 5.6), (2.6, 10.9, 4.9)):
        leib(kapsel((x - 0.3, y + 1.0, z), (x + 0.3, y - 1.0, z + 0.1), 0.26), dorn)

    kopf = w.k("kopf", "leib", (0, 18.4, 0))
    blick = w.k("augen", "kopf", (0, 23.5, 3.8))
    m2, r2 = (0, 22.6, 0.4), (5.0, 4.9, 4.8)
    kf = rippen(ei(m2, r2), m2, n_, 0.6, 0.0)
    augen = [gedreht(ei((s * 2.0, 23.6, 4.9), (1.35, 1.15, 1.5)), (s * 2.0, 23.6, 4.9), z=s * 26) for s in (1, -1)]
    maul = weich(0.4, *[kapsel(a, b, 0.85) for a, b in (((-3.0, 19.6, 4.3), (-1.4, 21.0, 5.1)), ((-1.4, 21.0, 5.1), (0, 20.3, 5.4)), ((0, 20.3, 5.4), (1.4, 21.0, 5.1)), ((1.4, 21.0, 5.1), (3.0, 19.6, 4.3)))])
    w.info["verborgen"] = ("lid",)
    w.k("lid", "kopf", (0, 22.2, 2.0))(schnitt(kf, vereint(*augen, maul)), gruen.mit(muster=furchen(m2)))
    kopf(ohne(kf, *augen, maul), gruen.mit(muster=furchen(m2), flecken=(wo(lambda p, n: np.minimum(np.minimum(augen[0](p), augen[1](p)), maul(p)) < 0.45, dunkel), flecken(2.4, 0.74, hell, 11))))
    for s in (1, -1):
        blick(ei((s * 1.9, 23.5, 4.0), (0.95, 0.85, 0.7)), glut, wichtig=2)
    for i, x in enumerate((-2.5, -1.6, -0.7, 0.2, 1.1, 2.0, 2.8)):
        oben = i % 2 == 0
        y = 20.9 - abs(abs(x) - 1.4) * 0.75
        kopf(zahn((x, y + (0.7 if oben else -1.4), 4.95 - abs(x) * 0.15), (x * 1.02, y + (-1.0 if oben else 0.2), 5.2 - abs(x) * 0.15), 0.42), dorn)
    dornen(kopf, m2, r2, (21.0, 23.6, 25.8), ohne_vorn=lambda a, y: 48 < a < 132)
    # die Blüte
    bluete = w.k("bluete", "kopf", (0, 27.0, 0.2), schwingt=(0.16, 0.84, 1.0))
    for ring_, (k, rr, hh, s) in enumerate(((7, 2.9, 0.5, pink), (6, 2.0, 1.4, pink2))):
        for i in range(k):
            a = 2 * math.pi * (i + ring_ * 0.5) / k
            c = (math.cos(a), math.sin(a))
            bluete(strang([(c[0] * 0.5, 27.1, 0.2 + c[1] * 0.5), (c[0] * rr * 0.7, 27.7 + hh * 0.6, 0.2 + c[1] * rr * 0.7), (c[0] * rr, 28.2 + hh, 0.2 + c[1] * rr)], 0.72, 0.42), s)
    bluete(kugel((0, 28.0, 0.2), 0.95), gelb)

    # zwei Arme, der linke hoch, der rechte ein Stummel
    for name, pts, rr, um in (("arm_l", [(4.4, 13.4, 0), (8.0, 13.2, 0.2), (9.2, 14.4, 0.2), (9.2, 19.6, 0)], 1.95, (4.6, 13.4, 0)),
                              ("arm_r", [(-4.6, 11.0, 0.4), (-7.4, 10.6, 0.6), (-8.4, 11.6, 0.6), (-8.4, 14.8, 0.6)], 1.6, (-4.8, 11.0, 0.4))):
        arm = w.k(name, "leib", um)
        ende = pts[-1]
        arm(rippen(strang(pts, rr), ende, 8, 0.35), gruen.mit(muster=lambda p, n, e=ende: (np.abs(np.cos(np.arctan2(p[..., 2] - e[2], p[..., 0] - e[0]) * 4)) - 0.6) * 2.4))
        rng = random.Random(len(name) + int(ende[1]))
        for i in range(9):
            a, y = rng.uniform(0, 6.28), rng.uniform(pts[2][1] + 0.6, ende[1] + 0.8)
            arm(stachel((ende[0] + math.cos(a) * rr * 0.95, y, ende[2] + math.sin(a) * rr * 0.95), (math.cos(a), 0.4, math.sin(a)), 1.3, 0.24), dorn, kontur=False)
        arm(ei((ende[0], ende[1] + rr + 0.5, ende[2]), (0.95, 1.2, 0.95)), frucht)
        if name == "arm_l":
            arm(ei((ende[0] + 1.5, ende[1] + 0.9, ende[2] + 0.8), (0.8, 1.05, 0.8)), frucht)

    for k, sx, sz_ in (("vl", 1, 1), ("vr", -1, 1), ("hl", 1, -1), ("hr", -1, -1)):
        hu, kn, fu = (sx * 2.8, 7.0, sz_ * 2.4), (sx * 4.2, 3.8, sz_ * 3.8), (sx * 4.6, 0.0, sz_ * 4.6)
        o, u = bein(w, "leib", k, hu, kn, fu)
        o(rippen(kapsel(hu, kn, 2.3, 2.0), kn, 7, 0.3), gruen.mit(muster=lambda p, n, e=kn: (np.abs(np.cos(np.arctan2(p[..., 2] - e[2], p[..., 0] - e[0]) * 3.5)) - 0.6) * 2.0))
        fk = weich(0.8, kapsel(kn, (sx * 4.6, 1.3, sz_ * 4.6), 1.9, 1.7), kapsel((sx * 4.6, 1.0, sz_ * 4.8), (sx * 5.8, 0.6, sz_ * 6.6), 1.15, 0.6), kapsel((sx * 4.6, 1.0, sz_ * 4.6), (sx * 7.0, 0.6, sz_ * 5.0), 1.1, 0.6))
        u(rau(fk, 0.2, (0.8, 0.8, 0.8), 3), hell)
        u(fetzen(fk, 0.42, 1.5, 0.30, 7 + sx + sz_, unter(2.5)), sand)
        for a in (0.4, 1.7, 2.9, 4.4):
            u(stachel((kn[0] + math.cos(a) * 1.8, 3.6, kn[2] + math.sin(a) * 1.8), (math.cos(a), 0.3, math.sin(a)), 1.2, 0.22), dorn, kontur=False)
    return w


# ================================================================== Schnee: ein zotteliges Eistier

@art("schnee", "Schneekriecher")
def _():
    w = Wesen("schnee")
    fell = stoff("#c3d3e2", dunkel=0.24, hell=1.0, korn=0.7, zelle=0.7, kuehl=255, bunt_dunkel=1.8, muster=streifen((0.7, 3.4, 0.7), 1.5, 5))
    schnee = stoff("#f3f8fd", dunkel=0.5, hell=1.0, korn=0.4, zelle=0.8, kuehl=250, bunt_dunkel=1.6)
    haut = stoff("#2f3c55", dunkel=0.09, hell=0.66, korn=0.6, zelle=0.6, kuehl=265)
    dunkel = stoff("#101624", dunkel=0.04, hell=0.3, kuehl=265)
    eis = stoff("#7cc6ee", dunkel=0.26, hell=1.0, glanz=1.0, kuehl=240, bunt_dunkel=1.5)
    eis2 = stoff("#a9e2fb", dunkel=0.36, hell=1.0, glanz=1.0, kuehl=235)
    glut = stoff("#8ff2ff", dunkel=0.6, hell=1.0, eigen=1.0)
    zunge = stoff("#4fa8e0", dunkel=0.3, hell=1.0, eigen=0.6)

    leib = w.k("leib", None, (0, 12, -2))
    rumpf = weich(3.0, ei((0, 12.6, -4.0), (6.4, 5.6, 7.4)), ei((0, 15.4, 1.6), (6.9, 6.3, 6.0)), ei((0, 11.4, 3.6), (5.6, 5.0, 4.6)))
    rf = rau(rumpf, 1.0, (1.1, 4.4, 1.1), 7)
    leib(rf, fell)
    leib(fetzen(rf, 0.75, 3.0, 0.40, 15, lambda p: 15.2 + np.abs(p[..., 0]) * 0.42 - p[..., 1]), schnee)
    # Zotteln am Bauch und an den Schultern
    rng = random.Random(4)
    orte = []
    for i in range(34):
        a = i / 34 * 2 * math.pi
        orte.append((math.cos(a) * 6.3, 10.2 + rng.uniform(-0.8, 1.2), -1.2 + math.sin(a) * 8.6))
    zotteln(leib, orte, 4.6, 1.25, fell.mit(hell=-0.3), 3, streu=0.7)
    zotteln(leib, [(x, 13.4 - abs(x) * 0.2, 6.8 - abs(x) * 0.45) for x in (-5.6, -4.2, -2.8, -1.4, 0, 1.4, 2.8, 4.2, 5.6)], 5.4, 1.3, fell.mit(hell=0.7), 9, streu=0.5)
    for x, y, z, l in ((-4.6, 8.2, 5.0, 3.2), (4.9, 8.0, 3.8, 3.8), (-5.6, 7.6, -3.6, 3.0), (5.4, 7.6, -5.4, 2.6), (0.4, 7.4, 6.0, 2.6)):
        leib(zapfen(x, y, z, l, 0.62), eis2)
    # Eisdornen auf dem Rücken
    for x, y, z, l, r, d in ((0.0, 19.4, 0.4, 6.2, 1.35, (0.0, 1.0, -0.42)), (1.9, 18.6, -1.8, 4.6, 1.05, (0.42, 1.0, -0.5)), (-1.8, 18.4, -1.4, 5.0, 1.1, (-0.4, 1.0, -0.42)),
                             (0.2, 17.2, -4.6, 4.6, 1.05, (0.05, 1.0, -0.75)), (-1.7, 16.0, -6.4, 3.0, 0.8, (-0.35, 1.0, -0.8)), (1.6, 16.2, -7.0, 3.2, 0.8, (0.3, 1.0, -0.9))):
        leib(kristall((x, y - 1.4, z), d, l + 1.4, r), eis)

    kopf = w.k("kopf", "leib", (0, 15.0, 5.6))
    blick = w.k("augen", "kopf", (0, 16.2, 11.8))
    # breiter Schädel eines Eisbüffels: schwere Stirnplatte aus Eis, kurze Schnauze, weit offenes Maul
    schaedel = weich(1.0, ei((0, 15.8, 9.4), (4.9, 4.2, 4.0)), ei((0, 14.0, 12.4), (4.0, 2.0, 2.8)))
    augen = [gedreht(ei((s * 2.6, 16.3, 13.0), (1.55, 0.95, 2.0)), (s * 2.6, 16.3, 13.0), z=s * 26) for s in (1, -1)]
    rachen = ei((0, 11.9, 11.6), (3.3, 1.6, 3.6))
    kopf(ohne(rau(schaedel, 0.25, (0.8, 0.8, 0.8), 3), *augen, rachen, *[ei((s * 1.1, 14.5, 15.3), (0.6, 0.45, 0.8)) for s in (1, -1)]), haut.mit(flecken=(wo(lambda p, n: np.minimum(np.minimum(augen[0](p), augen[1](p)), rachen(p)) < 0.4, dunkel),)))
    for s in (1, -1):
        blick(ei((s * 2.5, 16.2, 12.1), (1.2, 0.75, 0.9)), glut, wichtig=2)
        kopf(gedreht(kristall((s * 0.4, 17.4, 13.4), (s, 0.0, -0.28), 4.6, 0.95, 5, 0.5), (0, 17.4, 13), z=s * 22), eis.mit(hell=0.6))           # Brauen aus Eis
    haube = ohne(dicker(ei((0, 16.4, 7.4), (5.4, 4.9, 4.4)), 0.3), ei((0, 14.4, 12.2), (4.6, 3.9, 4.6)))
    kopf(rau(haube, 0.7, (0.9, 2.6, 0.9), 8), fell)
    kopf(fetzen(dicker(ei((0, 16.4, 7.4), (5.4, 4.9, 4.4)), 0.6), 0.5, 2.4, 0.3, 5, ueber(18.6)), schnee)
    for x, l in ((-3.0, 2.8), (-1.9, 1.5), (-0.8, 1.9), (0.4, 1.4), (1.6, 1.8), (2.9, 2.9)):                                                       # Fangzähne aus Eiszapfen
        kopf(zapfen(x, 12.9, 14.6 - abs(x) * 0.52, l, 0.5), eis2)
    for s in (1, -1):                                                              # weit ausladende Eishörner, die nach vorn oben greifen
        h_ = [(s * 3.8, 18.4, 7.4), (s * 7.4, 18.8, 7.0), (s * 10.4, 20.0, 8.6), (s * 11.4, 22.8, 11.0), (s * 10.6, 25.4, 12.6)]
        kopf(strang(h_, 1.75, 0.3), eis.mit(muster=lambda p, n: np.sin(np.abs(p[..., 0]) * 2.4 + p[..., 1] * 1.8) * 1.2))
        kopf(kristall((s * 7.8, 19.4, 7.4), (s * 0.35, 1.0, 0.1), 3.0, 0.7), eis2)
        for x, l in ((5.6, 2.0), (7.4, 2.8), (9.2, 1.8)):
            kopf(zapfen(s * x, 17.8 + (x - 5) * 0.25, 7.2 + (x - 5) * 0.2, l, 0.45), eis2)

    kiefer = w.k("kiefer", "kopf", (0, 12.8, 8.0))
    kiefer(ohne(rau(weich(0.8, ei((0, 10.9, 10.2), (3.8, 1.7, 3.8)), ei((0, 10.4, 12.6), (3.4, 1.4, 2.0))), 0.2, (0.7, 0.7, 0.7), 5), ei((0, 12.2, 11.4), (3.0, 1.0, 3.2))), haut.mit(flecken=(wo(lambda p, n: ei((0, 12.2, 11.4), (3.0, 1.0, 3.2))(p) < 0.4, dunkel),)))
    kiefer(ei((0, 11.4, 11.0), (2.0, 0.6, 2.6)), zunge)
    for x, l in ((-2.9, 2.6), (-1.5, 1.4), (0.0, 1.2), (1.5, 1.4), (2.9, 2.6)):
        kiefer(zahn((x, 11.0, 14.0 - abs(x) * 0.42), (x * 1.06, 11.0 + l, 14.4 - abs(x) * 0.42), 0.52), eis2)
    bart = w.k("bart", "kiefer", (0, 9.6, 11.4), schwingt=(0.12, 0.85, 1.0))
    zotteln(bart, [(x, 10.0, 12.6 - abs(x) * 0.5) for x in (-2.8, -1.7, -0.6, 0.5, 1.6, 2.7)], 4.2, 0.95, fell.mit(hell=0.6), 6, streu=0.3)
    for x, l in ((-1.9, 2.4), (0.4, 3.0), (2.2, 2.0)):
        bart(zapfen(x, 7.0, 12.4 - abs(x) * 0.5, l, 0.4), eis2)

    for k, sx, sz_ in (("vl", 1, 1), ("vr", -1, 1), ("hl", 1, -1), ("hr", -1, -1)):
        hu, kn, fu = (sx * 4.2, 10.6, 3.6 if sz_ > 0 else -7.0), (sx * 4.9, 5.6, 4.2 if sz_ > 0 else -7.8), (sx * 4.9, 0.0, 4.6 if sz_ > 0 else -7.4)
        o, u = bein(w, "leib", k, hu, kn, fu)
        o(rau(kapsel(hu, kn, 3.0, 2.5), 0.6, (1.0, 3.6, 1.0), 9 + sx), fell)
        zotteln(o, [(kn[0] + math.cos(a) * 2.2, 6.6, kn[2] + math.sin(a) * 2.2) for a in (0, 0.8, 1.6, 2.4, 3.2, 4.0, 4.8, 5.6)], 3.0, 0.95, fell.mit(hell=-0.2), 5 + sx + sz_, streu=0.3)
        u(rau(weich(0.8, kapsel(kn, (fu[0], 1.8, fu[2]), 1.9, 1.8), ei((fu[0], 1.3, fu[2] + 0.6), (2.4, 1.5, 2.7))), 0.2, (0.7, 0.9, 0.7), 4), haut)
        for x in (-1.4, 0.0, 1.4):
            u(zahn((fu[0] + x, 1.0, fu[2] + 2.6), (fu[0] + x * 1.2, 0.35, fu[2] + 4.3), 0.6), eis)
        zotteln(u, [(fu[0] + math.cos(a) * 1.7, 4.0, fu[2] + math.sin(a) * 1.7) for a in (0.4, 1.2, 2.0, 2.8, 3.6, 4.4, 5.2, 6.0)], 2.4, 0.8, fell.mit(hell=0.3), 7 + sx + sz_, streu=0.3)
    w.info["verborgen"] = ("haufen",)                                              # der Schneehaufen, unter dem er liegt
    haufen = weich(3.0, ei((0, 0.6, -1.0), (13.4, 7.6, 14.0)), ei((-4.4, 3.4, -5.0), (7.0, 6.4, 6.6)), ei((4.0, 2.8, 4.0), (7.4, 5.6, 7.0)))
    w.k("haufen", None, (0, 0, 0))(schnitt(rau(haufen, 0.8, (3.2, 2.2, 3.2), 31), ueber(-1.5)), schnee)
    schwanz = w.k("schwanz", "leib", (0, 13.6, -10.6), schwingt=(0.10, 0.88, 1.0))
    schwanz(rau(kapsel((0, 13.8, -10.4), (0, 9.4, -13.0), 1.7, 0.9), 0.6, (0.8, 2.6, 0.8), 3), fell)
    return w


# ================================================================== Höhle: ein blinder Leuchtpilz

@art("hoehle", "Höhlenkriecher")
def _():
    w = Wesen("hoehle")
    fleisch = stoff("#b9b3c6", dunkel=0.2, hell=0.98, korn=0.6, zelle=0.8, kuehl=290, bunt_dunkel=1.6, muster=streifen((0.7, 3.6, 0.7), 1.1, 2))
    alt = stoff("#7d7690", dunkel=0.15, hell=0.86, korn=0.7, zelle=0.7, kuehl=290)
    kappe = stoff("#24485a", dunkel=0.09, hell=0.78, glanz=0.5, korn=0.9, zelle=1.2, kuehl=250, bunt_dunkel=1.4)
    saum = stoff("#3f7f8e", dunkel=0.2, hell=0.95, kuehl=230)
    licht_ = stoff("#6ff5e8", dunkel=0.6, hell=1.0, eigen=1.0)
    lamelle = stoff("#38c8d0", dunkel=0.25, hell=1.0, eigen=0.75, muster=None)
    dunkel = stoff("#17121f", dunkel=0.05, hell=0.32, kuehl=300)
    faden = stoff("#dcd6e6", dunkel=0.36, hell=1.0, kuehl=290)

    leib = w.k("leib", None, (0, 8, 0))
    stiel = weich(2.0, kapsel((0, 7.6, -0.4), (0.3, 12.0, -0.8), 3.7, 2.7), kapsel((0.3, 12.0, -0.8), (0, 17.0, 0.4), 2.7, 2.3), ei((0, 7.4, 0), (4.2, 2.6, 4.0)))
    leib(rau(stiel, 0.4, (1.0, 3.0, 1.0), 3), fleisch.mit(flecken=(flecken(1.6, 0.76, licht_, 6, lambda p, n: p[..., 1] > 8.5), flecken(2.4, 0.66, alt, 12))))
    # der Ring um den Stiel und ein Kranz kleiner Pilze
    leib(gewellt_ring((0.1, 14.6, -0.3), 3.4, 0.9), saum)
    for x, y, z, r, h, nx, nz in ((3.2, 9.4, -1.6, 1.9, 2.0, -18, -38), (4.2, 7.6, 0.8, 1.3, 1.4, 14, -48), (-3.4, 8.8, -2.2, 1.6, 1.8, -24, 40), (-3.0, 11.6, -1.4, 1.1, 1.3, -10, 52), (0.6, 10.4, -3.6, 1.7, 1.9, -52, 0),
                                  (-1.6, 7.8, -4.0, 1.1, 1.2, -58, 12)):
        pilz(leib, x, y, z, r, h, kappe.mit(hell=1.2), faden, (nx, nz), licht_, lamelle, int(x * 7 + y))

    kopf = w.k("kopf", "leib", (0, 15.6, 0.4))
    # blind: keine Augen, dafür ein riesiges senkrechtes Maul mit Zahnreihen und Licht im Schlund
    gesicht = weich(1.2, ei((0, 18.6, 1.6), (4.7, 5.2, 4.2)), kapsel((0, 15.6, 0.4), (0, 20.0, 0.8), 2.8, 3.4))
    spalt = weich(0.5, kapsel((0, 22.2, 5.4), (0, 15.2, 5.2), 0.75, 1.0), ei((0, 18.0, 5.8), (2.5, 3.3, 2.9)))
    lippe = lambda p, n: spalt(p) < 0.75  # noqa: E731
    kopf(ohne(rau(gesicht, 0.3, (0.9, 1.8, 0.9), 5), spalt), fleisch.mit(flecken=(wo(lambda p, n: spalt(p) < 0.42, dunkel), wo(lippe, stoff("#c04a78", dunkel=0.14, hell=0.9, glanz=0.8, kuehl=320)))))
    schlund = w.k("licht", "kopf", (0, 18.0, 2.6))
    schlund(ei((0, 18.0, 3.0), (1.7, 2.6, 0.9)), licht_, wichtig=2)
    for y, b in ((15.4, 1.0), (16.5, 1.9), (17.6, 2.3), (18.7, 2.3), (19.8, 1.9), (20.9, 1.1)):                                                    # Zahnreihen von beiden Seiten
        for s in (1, -1):
            kopf(zahn((s * (b + 0.5), y, 5.5 - b * 0.35), (s * (b * 0.36), y - 0.35, 6.0 - b * 0.2), 0.42), faden)
    hut_ = drehkoerper((0, 0, 0), [(0, 23.0), (4.6, 22.8), (8.8, 21.4), (9.8, 21.8), (9.4, 23.8), (7.6, 26.6), (4.6, 29.0), (1.6, 30.2), (0, 30.4)], 0.25)
    hut_ = gedreht(rau(hut_, 0.35, (1.6, 1.6, 1.6), 8), (0, 22.5, -2), x=-15, z=-6)
    strahl = lambda p, n: np.cos(np.arctan2(p[..., 2], p[..., 0]) * 34) * 2.6  # noqa: E731
    rng = random.Random(8)
    punkte = [(math.sin(t) * math.cos(a), math.sin(t) * math.sin(a), rng.uniform(0.7, 1.5)) for t, a in ((rng.uniform(0.15, 1.0), rng.uniform(0, 6.28)) for _ in range(20))]
    def tupfen(p, n):
        m = np.zeros(p.shape[:-1], bool)
        for x, z, r in punkte:
            m |= np.hypot(p[..., 0] - x * 9.0, p[..., 2] - z * 9.0) < r * 0.8
        return m & (n[..., 1] > 0.12)
    kopf(hut_, kappe.mit(flecken=(wo(lambda p, n: (n[..., 1] < -0.35), lamelle.mit(muster=strahl)), wo(tupfen, licht_), wo(lambda p, n: np.hypot(p[..., 0], p[..., 2]) > 8.9, saum))))
    schleier = w.k("schleier", "kopf", (0, 22.0, 0), schwingt=(0.10, 0.87, 1.0))
    for i in range(22):
        a = 2 * math.pi * i / 22
        if 50 < math.degrees(a) < 130:
            continue
        l = 1.6 + (i * 7 % 5) * 0.62
        y = 22.0 + math.sin(a) * 2.4 + math.cos(a) * -0.9
        schleier(kapsel((math.cos(a) * 9.0, y, math.sin(a) * 8.6), (math.cos(a) * 9.1, y - l, math.sin(a) * 8.7), 0.3, 0.2), faden)
        if i % 3 == 0:
            schleier(kugel((math.cos(a) * 9.1, y - 0.2 - l, math.sin(a) * 8.7), 0.52), licht_)

    for k, sx, sz_ in (("vl", 1, 1), ("vr", -1, 1), ("hl", 1, -1), ("hr", -1, -1)):
        hu, kn, fu = (sx * 2.4, 8.0, sz_ * 1.8), (sx * 6.6, 9.4, sz_ * 4.4), (sx * 8.6, 0.0, sz_ * 6.8)
        o, u = bein(w, "leib", k, hu, kn, fu)
        o(rau(kapsel(hu, kn, 1.7, 1.15), 0.28, (0.9, 0.9, 0.9), 4), fleisch)
        u(rau(weich(0.6, kapsel(kn, (sx * 8.4, 1.4, sz_ * 6.4), 1.2, 0.75), ei(kn, (1.5, 1.4, 1.5)), kapsel((sx * 8.4, 1.4, sz_ * 6.4), (sx * 10.6, 0.3, sz_ * 7.0), 0.62, 0.28),
                    kapsel((sx * 8.4, 1.4, sz_ * 6.4), (sx * 8.4, 0.3, sz_ * 9.0), 0.62, 0.28), kapsel((sx * 8.4, 1.4, sz_ * 6.4), (sx * 6.8, 0.3, sz_ * 7.4), 0.55, 0.25)), 0.2, (0.8, 1.4, 0.8), 6),
          fleisch.mit(flecken=(wo(lambda p, n: p[..., 1] < 2.2, alt), flecken(1.2, 0.76, licht_, 3))))
    return w


# ================================================================== Dschungel: eine Schnappfalle auf Ranken

@art("dschungel", "Dschungelkriecher")
def _():
    w = Wesen("dschungel")
    gruen = stoff("#4f9a34", dunkel=0.14, hell=0.94, korn=0.6, zelle=0.8, kuehl=160, muster=streifen((0.7, 3.0, 0.7), 1.0, 4))
    hell = stoff("#9bcf3e", dunkel=0.25, hell=1.0, korn=0.5, zelle=0.8, kuehl=130)
    blatt_ = stoff("#2f7d3a", dunkel=0.12, hell=0.9, korn=0.6, zelle=0.9, kuehl=170)
    rot = stoff("#c4204a", dunkel=0.14, hell=0.96, glanz=0.8, korn=0.6, zelle=0.8, kuehl=340)
    schlund_ = stoff("#5c0f2c", dunkel=0.06, hell=0.6, kuehl=330)
    zahn_ = stoff("#f3eebb", dunkel=0.38, hell=1.0, kuehl=70)
    glut = stoff("#fff04a", dunkel=0.6, hell=1.0, eigen=1.0)
    samen = stoff("#ff8a24", dunkel=0.4, hell=1.0, eigen=0.75, glanz=0.8)
    pink = stoff("#e860b4", dunkel=0.28, hell=1.0, kuehl=320)
    lila = stoff("#8a3aa8", dunkel=0.18, hell=0.95, kuehl=300)

    leib = w.k("leib", None, (0, 8, -1))
    zwiebel = drehkoerper((0, 0, -1), [(0, 4.2), (3.2, 4.4), (5.6, 6.6), (6.1, 9.0), (5.0, 11.6), (2.8, 13.8), (1.5, 15.0), (0, 15.2)], 0.3)
    streif = lambda p, n: np.cos(np.arctan2(p[..., 2] + 1, p[..., 0]) * 9 + np.sin(p[..., 1] * 0.7) * 0.8) * 1.5  # noqa: E731
    leib(rippen(zwiebel, (0, 0, -1), 9, 0.35), hell.mit(muster=streif, flecken=(wo(lambda p, n: p[..., 1] > 12.6, gruen), wo(lambda p, n: (p[..., 1] < 6.4), lila.mit(muster=streif)))))
    # große Blätter rings um die Zwiebel
    for i in range(8):
        a = 2 * math.pi * (i + 0.5) / 8
        c, s = math.cos(a), math.sin(a)
        l = 1.0 + 0.18 * (i % 3)
        pts = [(c * 3.0, 12.2, -1 + s * 3.0), (c * 5.6 * l, 14.0, -1 + s * 5.6 * l), (c * 8.4 * l, 13.0, -1 + s * 8.4 * l), (c * 10.4 * l, 10.4, -1 + s * 10.4 * l)]
        q = lambda p, c=c, s=s: np.abs(p[..., 0] * -s + (p[..., 2] + 1) * c)  # noqa: E731
        laenge = lambda p, c=c, s=s: p[..., 0] * c + (p[..., 2] + 1) * s  # noqa: E731
        kern = strang(pts, 0.42, 0.24)
        flaeche = (lambda kern, q, laenge, l: lambda p: np.maximum(kern(_v((1, 1, 1)) * p - 0) - (2.0 * np.maximum(np.sin(np.clip((laenge(p) - 2.6) / (8.2 * l), 0, 1) * math.pi), 0.0) ** 0.8 + 0.1),
                                                                      np.abs(p[..., 1] - np.interp(laenge(p), [t[0] * c + (t[2] + 1) * s for t in pts], [t[1] for t in pts]) + q(p) ** 2 * 0.10) - 0.28))(kern, q, laenge, l)
        leib(flaeche, blatt_.mit(flecken=(wo(lambda p, n, q=q: q(p) < 0.36, hell), wo(lambda p, n, q=q, la=laenge: np.abs(((la(p) + q(p) * 0.8) % 1.9) - 0.95) < 0.16, blatt_.mit(hell=1.6)))))
    # Samenkapseln unter den Blättern
    for i, (x, y, z, r) in enumerate(((4.6, 9.8, 3.2, 1.55), (-4.9, 9.4, 2.6, 1.7), (0.4, 9.0, 5.0, 1.75), (5.6, 8.6, -2.6, 1.4), (-5.4, 8.8, -3.0, 1.5))):
        leib(ei((x, y, z), (r, r * 1.15, r)), samen.mit(muster=lambda p, n: (rauschen(p, 0.8, 5) - 0.5) * 3))
        leib(kapsel((x, y + r * 0.9, z), (x * 0.7, y + r + 1.6, (z + 1) * 0.7 - 1), 0.42, 0.3), gruen)

    h1 = w.k("hals", "leib", (0, 14.0, -1.4))
    h1(rau(kapsel((0, 13.4, -1.2), (0, 18.4, -3.8), 1.9, 1.6), 0.2, (0.8, 2, 0.8), 3), gruen)
    for y, z, s in ((15.4, -2.2, 1), (17.0, -3.0, -1)):
        h1(stachel((s * 1.5, y, z), (s * 1.0, 0.4, -0.2), 1.6, 0.34), zahn_)
    h2 = w.k("hals2", "hals", (0, 18.4, -3.8))
    h2(rau(weich(0.8, kapsel((0, 18.4, -3.8), (0, 22.6, -2.6), 1.6, 1.5), kapsel((0, 22.6, -2.6), (0, 24.0, -0.6), 1.5, 1.7)), 0.2, (0.8, 2, 0.8), 5), gruen)

    kopf = w.k("kopf", "hals2", (0, 24.0, -0.8))
    blick = w.k("augen", "kopf", (0, 27.4, 4.6))
    # der obere Lappen der Falle
    aussen = ei((0, 24.4, 3.6), (6.2, 4.4, 6.6))
    innen_ = ei((0, 24.0, 4.2), (5.4, 3.5, 6.0))
    oben = schnitt(ohne(aussen, innen_), lambda p: 24.3 - p[..., 1] + 0.035 * p[..., 0] ** 2)
    kopf(rau(oben, 0.18, (0.9, 0.9, 0.9), 6), gruen.mit(muster=lambda p, n: np.cos(p[..., 0] * 2.2) * 0.9, flecken=(wo(lambda p, n: innen_(p) < 0.45, rot), flecken(1.8, 0.70, lila, 6, lambda p, n: p[..., 1] > 26.4))))
    for i in range(13):
        a = math.radians(-18 + i * 18)
        x, z = math.cos(a) * 5.9, 3.6 + math.sin(a) * 6.2
        kopf(strang([(x, 24.6 - x * x * 0.03, z), (x * 1.16, 23.4, 3.6 + (z - 3.6) * 1.18), (x * 1.14, 21.4, 3.6 + (z - 3.6) * 1.17)], 0.44, 0.16), zahn_)
    for s in (1, -1):
        blick(gedreht(ei((s * 2.7, 28.0, 6.0), (1.2, 0.85, 1.4)), (s * 2.7, 28.0, 6.0), x=30, z=s * -20), glut, wichtig=2)
        blick(ei((s * 4.6, 26.8, 3.4), (0.7, 0.62, 0.8)), glut, wichtig=2)
        kopf(kapsel((s * 1.4, 29.0, 6.3), (s * 4.4, 28.9, 4.2), 0.55, 0.42), gruen)
    for i in range(7):                                                              # Kragen aus Blütenblättern
        a = math.radians(-20 + i * 36.5)
        d = (math.cos(a), math.sin(a))
        b = (d[0] * 5.6, 24.6 + d[1] * 5.4, -2.2)
        laub(kopf, ((d[0] * 3.6), 24.6 + d[1] * 3.4, -1.4), 2.0, (90 - math.degrees(a) * 0, 0, 0), pink) if False else kopf(strang([(d[0] * 1.6, 24.4 + d[1] * 1.6, -0.6), (d[0] * 4.0, 24.6 + d[1] * 3.8, -1.6), b], 1.15, 0.45), pink if i % 2 else lila)

    kiefer = w.k("kiefer", "kopf", (0, 23.4, -0.2))
    aussen2 = ei((0, 22.8, 3.6), (5.9, 3.7, 6.3))
    innen2 = ei((0, 23.3, 4.0), (5.1, 3.0, 5.7))
    unten = schnitt(ohne(aussen2, innen2), lambda p: p[..., 1] - 23.0 - 0.02 * p[..., 0] ** 2)
    kiefer(rau(unten, 0.18, (0.9, 0.9, 0.9), 9), gruen.mit(muster=lambda p, n: np.cos(p[..., 0] * 2.2) * 0.9, flecken=(wo(lambda p, n: innen2(p) < 0.45, rot),)))
    kiefer(ei((0, 21.4, 3.4), (2.3, 1.2, 3.6)), rot.mit(hell=1.4))
    kiefer(ei((0, 22.0, 2.2), (1.3, 1.1, 1.3)), samen)
    for i in range(12):
        a = math.radians(-9 + i * 18)
        x, z = math.cos(a) * 5.6, 3.6 + math.sin(a) * 6.0
        kiefer(strang([(x, 22.8, z), (x * 1.14, 24.0, 3.6 + (z - 3.6) * 1.16), (x * 1.12, 25.8, 3.6 + (z - 3.6) * 1.14)], 0.4, 0.15), zahn_)

    for k, sx, sz_ in (("vl", 1, 1), ("vr", -1, 1), ("hl", 1, -1), ("hr", -1, -1)):
        hu, kn, fu = (sx * 3.4, 6.4, -1 + sz_ * 2.6), (sx * 7.4, 7.6, -1 + sz_ * 5.4), (sx * 8.4, 0.0, -1 + sz_ * 7.8)
        o, u = bein(w, "leib", k, hu, kn, fu)
        o(rau(kapsel(hu, kn, 1.7, 1.25), 0.22, (0.8, 0.8, 0.8), 3), gruen)
        o(stachel((kn[0] * 0.8, kn[1] + 0.9, kn[2] * 0.8), (sx * 0.4, 1.0, sz_ * 0.2), 1.6, 0.34), zahn_)
        u(rau(weich(0.6, kapsel(kn, (fu[0], 1.2, fu[2]), 1.3, 0.85), kapsel((fu[0], 1.0, fu[2]), (fu[0] + sx * 1.6, 0.6, fu[2] + sz_ * 2.4), 0.9, 0.4)), 0.18, (0.7, 1.6, 0.7), 5), gruen)
        for a in (-0.7, 0.2, 1.1):
            d = (math.cos(math.atan2(sz_, sx) + a), math.sin(math.atan2(sz_, sx) + a))
            u(strang([(fu[0], 0.9, fu[2]), (fu[0] + d[0] * 1.8, 1.0, fu[2] + d[1] * 1.8), (fu[0] + d[0] * 3.2, 0.35, fu[2] + d[1] * 3.2)], 0.8, 0.3), blatt_)
    ranke = w.k("ranke", "leib", (0, 7.6, -6.0), schwingt=(0.09, 0.88, 1.0))
    ranke(strang([(0.4, 7.8, -6.0), (1.2, 5.6, -9.0), (0.4, 5.2, -11.6), (-1.0, 7.0, -13.0), (-0.6, 8.8, -12.4)], 0.95, 0.35), gruen)
    laub(ranke, (0.9, 6.4, -10.4), 1.3, (20, 40, 0), blatt_)
    return w


# ================================================================== Sumpf: ein Blähbauch voller Faulgas

@art("sumpf", "Sumpfkriecher")
def _():
    w = Wesen("sumpf")
    haut = stoff("#66703a", dunkel=0.11, hell=0.86, glanz=0.45, korn=1.0, zelle=1.0, kuehl=150)
    bauch = stoff("#b9b468", dunkel=0.2, hell=0.97, glanz=0.6, korn=0.6, zelle=1.4, kuehl=110)
    warze = stoff("#8a8f45", dunkel=0.18, hell=0.94, glanz=0.5, kuehl=130)
    schlamm = stoff("#4a3a26", dunkel=0.08, hell=0.66, glanz=0.8, korn=0.6, zelle=0.8, kuehl=30)
    gas = stoff("#c9e04a", dunkel=0.36, hell=1.0, eigen=0.62, glanz=1.0)
    ader = stoff("#6f8a2a", dunkel=0.2, hell=0.8, eigen=0.25)
    glut = stoff("#f2ff6a", dunkel=0.6, hell=1.0, eigen=1.0)
    maul_ = stoff("#5a2436", dunkel=0.07, hell=0.66, glanz=0.7, kuehl=330)
    dunkel = stoff("#1b1d0e", dunkel=0.04, hell=0.34, kuehl=110)
    schleim = stoff("#dcea8a", dunkel=0.4, hell=1.0, glanz=1.0, eigen=0.2)
    blatt_ = stoff("#3f8a3e", dunkel=0.16, hell=0.92, korn=0.4, kuehl=160)
    weiss = stoff("#fbe9f2", dunkel=0.45, hell=1.0, kuehl=320)
    gelb = stoff("#ffd23e", dunkel=0.4, hell=1.0)
    rohr = stoff("#6b4526", dunkel=0.12, hell=0.8, korn=0.6, zelle=0.5)
    halm = stoff("#8ea24a", dunkel=0.2, hell=0.95)

    leib = w.k("leib", None, (0, 8, -1))
    rumpf = weich(2.6, ei((0, 9.4, -1.4), (8.0, 7.4, 7.6)), ei((0, 11.6, 2.6), (6.6, 4.8, 4.8)))
    rng = random.Random(6)
    leib(rau(rumpf, 0.32, (1.5, 1.5, 1.5), 4), haut.mit(flecken=(wo(lambda p, n: (p[..., 1] < 8.2 - np.abs(p[..., 0]) * 0.16) & (p[..., 2] > -4.5), bauch.mit(muster=lambda p, n: np.cos(p[..., 1] * 2.1 + np.sin(p[..., 0]) * 0.5) * 0.9)),
                                                                 flecken(2.2, 0.66, warze, 9))))
    for _i in range(26):                                                            # Warzen
        a, y = rng.uniform(0, 6.28), rng.uniform(8.5, 15.0)
        c = math.sqrt(max(0.0, 1 - ((y - 9.6) / 7.2) ** 2))
        r = rng.uniform(0.5, 1.0)
        leib(kugel((math.cos(a) * 7.7 * c, y, -1.2 + math.sin(a) * 7.4 * c), r), warze.mit(hell=rng.uniform(-0.4, 0.9)))
    for x, z, l in ((-4.2, 3.6, 2.4), (3.4, 4.4, 1.8), (5.8, -2.0, 2.6), (-5.6, -3.2, 2.0), (0.8, -6.0, 2.2), (-1.0, 4.8, 1.2)):
        leib(kapsel((x, 4.0, z), (x * 1.02, 3.6 - l, z), 0.85, 0.3), schlamm)
    leib(fetzen(rumpf, 0.35, 2.4, 0.42, 14, unter(5.2)), schlamm)
    # Rohrkolben und Farn auf dem Rücken
    for x, z, h, n1, n2 in ((-1.6, -5.4, 9.0, -14, 10), (0.6, -6.4, 7.0, -24, -8), (2.4, -4.8, 6.0, -10, -24)):
        um = (x, 14.4, z)
        leib(gedreht(kapsel(um, (x, 14.4 + h, z), 0.3, 0.24), um, x=n1, z=n2), halm)
        leib(gedreht(kapsel((x, 14.4 + h - 2.8, z), (x, 14.4 + h - 0.6, z), 0.85), um, x=n1, z=n2), rohr)
    # die Gasblasen, jede ein eigener Knochen (sie pulsieren)
    for i, (x, y, z, r) in enumerate(((0.2, 16.6, -1.6, 3.6), (-4.4, 15.2, -2.6, 2.7), (4.7, 14.8, -3.0, 2.9), (-6.6, 11.4, -4.0, 2.2), (6.9, 10.6, -4.4, 2.1), (0.8, 13.6, -7.0, 2.7)), 1):
        b = w.k(f"blase{i}", "leib", (x * 0.86, y - r * 0.7, z * 0.9))
        netz_ = lambda p, n, s=i: np.abs(rauschen(p, 1.5, 40 + s) - 0.5) < 0.045  # noqa: E731
        b(ei((x, y, z), (r, r * 0.94, r)), gas.mit(muster=lambda p, n, y=y, r=r: (p[..., 1] - y) / r * 2.0 + (rauschen(p, 1.8, 3) - 0.5) * 1.6, flecken=(wo(netz_, ader), wo(lambda p, n, y=y, r=r: p[..., 1] < y - r * 0.42, haut))))

    kopf = w.k("kopf", "leib", (0, 12.4, 2.6))
    blick = w.k("augen", "kopf", (0, 17.0, 6.4))
    schaedel = weich(1.6, ei((0, 14.0, 5.6), (6.8, 3.5, 4.8)), *[ei((s * 3.9, 16.6, 5.6), (2.0, 2.0, 2.0)) for s in (1, -1)])
    kopf(ohne(rau(schaedel, 0.28, (1.2, 1.2, 1.2), 7), ei((0, 11.8, 7.0), (5.9, 1.7, 4.4))), haut.mit(flecken=(wo(lambda p, n: ei((0, 11.8, 7.0), (5.9, 1.7, 4.4))(p) < 0.45, maul_), flecken(1.8, 0.68, warze, 5))))
    for s in (1, -1):
        blick(ei((s * 4.1, 17.0, 7.0), (1.35, 1.35, 0.95)), glut.mit(flecken=(wo(lambda p, n, s=s: np.abs(p[..., 0] - s * 4.1) < 0.28, dunkel),)), wichtig=2)
        kopf(kugel((s * 1.0, 15.6, 10.0), 0.42), dunkel)
        kopf(bogen((s * 4.0, 17.0, 6.8), 1.9, 20, 160, 0.42, 7, "z"), haut.mit(hell=1.0))
    # ein Seerosenblatt mit Blüte als Hut
    kopf(gedreht(ohne(walze((0.4, 18.3, 3.2), 3.4, 0.34, 0.15), vieleck((0.4, 18.3, 3.2), [(0, 0), (4.6, -1.6), (4.6, 1.2)], 1.0)), (0.4, 18.3, 3.2), x=8, z=-9), blatt_.mit(muster=lambda p, n: np.cos(np.arctan2(p[..., 2] - 3.2, p[..., 0] - 0.4) * 11) * 0.9))
    for i in range(7):
        a = 2 * math.pi * i / 7
        kopf(strang([(-0.8, 18.7, 2.6), (-0.8 + math.cos(a) * 1.1, 19.3, 2.6 + math.sin(a) * 1.1), (-0.8 + math.cos(a) * 1.6, 20.5, 2.6 + math.sin(a) * 1.6)], 0.55, 0.28), weiss)
    kopf(kugel((-0.8, 19.6, 2.6), 0.7), gelb)
    for x, l in ((-3.6, 1.6), (-1.4, 2.6), (1.8, 2.0), (4.0, 1.2)):                 # Schleimfäden im Maul
        kopf(kapsel((x, 12.9, 9.6 - abs(x) * 0.45), (x, 12.9 - l, 9.7 - abs(x) * 0.45), 0.4, 0.2), schleim)

    kiefer = w.k("kiefer", "kopf", (0, 11.2, 1.8))
    kiefer(ohne(rau(ei((0, 9.6, 5.8), (6.4, 2.7, 4.7)), 0.25, (1.2, 1.2, 1.2), 5), ei((0, 11.5, 6.6), (5.4, 1.7, 4.1))), haut.mit(flecken=(wo(lambda p, n: ei((0, 11.5, 6.6), (5.4, 1.7, 4.1))(p) < 0.45, maul_), wo(lambda p, n: p[..., 1] < 9.2, bauch))))
    kiefer(ei((0, 10.4, 6.2), (2.6, 0.9, 3.4)), maul_.mit(hell=2.2))
    sack = w.k("kehlsack", "kiefer", (0, 8.4, 5.4))
    sack(ei((0, 7.6, 6.4), (4.2, 2.4, 3.2)), bauch.mit(hell=0.5))

    for k, sx, vorn in (("vl", 1, 1), ("vr", -1, 1), ("hl", 1, 0), ("hr", -1, 0)):
        if vorn:
            hu, kn, fu, r1, r2 = (sx * 5.4, 7.6, 3.6), (sx * 8.4, 4.8, 4.8), (sx * 7.8, 0.0, 6.6), 1.9, 1.5
        else:
            hu, kn, fu, r1, r2 = (sx * 5.8, 6.6, -4.2), (sx * 10.0, 6.8, -2.8), (sx * 9.0, 0.0, -5.4), 2.6, 1.9
        o, u = bein(w, "leib", k, hu, kn, fu)
        o(rau(kapsel(hu, kn, r1, r2), 0.25, (1.1, 1.1, 1.1), 3), haut.mit(flecken=(flecken(1.6, 0.68, warze, 7),)))
        u(rau(weich(0.8, kapsel(kn, (fu[0], 1.2, fu[2]), r2, 1.05)), 0.2, (1, 1, 1), 3), haut)
        zehen = [(fu[0] + sx * 2.8, fu[2] + 1.0), (fu[0] + sx * 1.2, fu[2] + 3.4), (fu[0] - sx * 1.0, fu[2] + 2.8)]
        for x, z in zehen:
            u(kapsel((fu[0], 0.9, fu[2]), (x, 0.5, z), 0.8, 0.55), haut)
            u(kugel((x, 0.6, z), 0.75), warze)
        u(vieleck((fu[0], 0.45, fu[2]), [(0, -0.6)] + [(x - fu[0], z - fu[2]) for x, z in zehen], 0.3), bauch.mit(hell=-0.4))
    return w


# ================================================================== Küste: Tang, Muscheln und Korallen

@art("kueste", "Küstenkriecher")
def _():
    w = Wesen("kueste")
    tang = stoff("#3f6b3a", dunkel=0.10, hell=0.86, glanz=0.6, korn=0.6, zelle=0.8, kuehl=190, muster=streifen((0.6, 4.0, 0.6), 1.4, 6))
    tang2 = stoff("#7a7a2e", dunkel=0.14, hell=0.9, glanz=0.6, korn=0.5, zelle=0.8, kuehl=130, muster=streifen((0.6, 4.0, 0.6), 1.2, 8))
    muschel = stoff("#e9d3b0", dunkel=0.28, hell=1.0, glanz=0.4, kuehl=30)
    streif = stoff("#b0704a", dunkel=0.22, hell=0.95, glanz=0.4, kuehl=10)
    innen = stoff("#f2a7a0", dunkel=0.3, hell=1.0, glanz=0.9, kuehl=350)
    dunkel = stoff("#0b1c26", dunkel=0.04, hell=0.3, kuehl=230)
    glut = stoff("#5cfff0", dunkel=0.6, hell=1.0, eigen=1.0)
    koralle = stoff("#ff6b5e", dunkel=0.26, hell=1.0, korn=0.7, zelle=0.6, kuehl=340)
    koralle2 = stoff("#ff9ad0", dunkel=0.32, hell=1.0, korn=0.7, zelle=0.6, kuehl=320)
    pocke = stoff("#d8d6cc", dunkel=0.26, hell=1.0, kuehl=230)
    bein_ = stoff("#d9643a", dunkel=0.16, hell=0.96, glanz=0.7, korn=0.5, zelle=0.8, kuehl=350)
    bein2 = stoff("#f3c79a", dunkel=0.3, hell=1.0, kuehl=20)
    stern = stoff("#ffab3a", dunkel=0.3, hell=1.0, korn=0.6, zelle=0.5, kuehl=20)

    leib = w.k("leib", None, (0, 8, 0))
    rumpf = weich(2.0, kapsel((0, 7.6, 0), (0, 14.4, -0.2), 5.0, 4.4), ei((0, 7.4, 0), (5.8, 3.0, 5.4)))
    leib(rau(rumpf, 0.55, (0.9, 4.0, 0.9), 5), tang)
    rng = random.Random(12)
    for i in range(20):                                                             # breite Tangstreifen, übereinander
        a = 2 * math.pi * i / 20 + rng.uniform(-0.1, 0.1)
        c, s = math.cos(a), math.sin(a)
        r0, l = 4.7, rng.uniform(6.0, 10.5)
        leib(strang([(c * r0, 15.6, s * r0), (c * (r0 + 1.0), 12.0, s * (r0 + 0.9)), (c * (r0 + 1.3 + rng.uniform(0, 0.6)), 15.6 - l, s * (r0 + 1.2))], 0.82, 0.42), tang2 if i % 3 == 0 else tang.mit(hell=rng.uniform(-0.6, 0.9)))
    # Seestern auf der Brust, Pocken, Korallen auf der Schulter
    for i in range(5):
        a = math.radians(90 + i * 72 + 8)
        leib(kapsel((0.8, 11.6, 5.7), (0.8 + math.cos(a) * 2.5, 11.6 + math.sin(a) * 2.5, 5.5 - abs(math.cos(a)) * 0.5), 0.9, 0.42), stern)
    for x, y, z, r in ((-3.4, 9.2, 4.8, 0.95), (-4.6, 10.4, 3.6, 0.75), (-2.6, 7.6, 5.4, 0.7), (4.8, 8.4, 3.4, 0.9), (3.6, 7.0, 4.8, 0.65), (-5.4, 8.4, 1.8, 0.8), (4.0, 12.6, -4.0, 0.9), (-2.0, 10.6, -5.6, 0.9)):
        d = _v((x, 0, z)) / math.hypot(x, z)
        leib(ohne(kapsel((x, y, z), (x + d[0] * 0.9, y + 0.3, z + d[2] * 0.9), r, r * 0.62), kugel((x + d[0] * 1.5, y + 0.4, z + d[2] * 1.5), r * 0.5)), pocke.mit(flecken=(wo(lambda p, n, q=(x + d[0] * 1.4, y + 0.4, z + d[2] * 1.4), r=r: kugel(q, r * 0.62)(p) < 0, dunkel),)))
    for pts, s, r in (([(4.4, 14.4, -0.6), (6.2, 17.0, -0.8), (6.6, 20.0, -0.6)], koralle, 0.85), ([(5.9, 16.6, -0.8), (8.2, 18.4, 0.4), (8.6, 20.6, 0.6)], koralle, 0.7), ([(6.3, 18.0, -0.7), (5.2, 20.4, -1.8)], koralle, 0.6),
                      ([(6.4, 17.4, -0.8), (8.0, 18.2, -2.6), (8.2, 20.2, -3.0)], koralle, 0.6), ([(-4.4, 13.6, -1.6), (-6.4, 15.4, -2.4), (-7.0, 17.6, -2.4)], koralle2, 0.8), ([(-6.0, 15.0, -2.2), (-7.6, 15.6, -0.6), (-8.0, 17.2, -0.2)], koralle2, 0.6)):
        leib(strang(pts, r, r * 0.7), s)
        leib(kugel(pts[-1], r * 0.95), s.mit(hell=1.2))

    kopf = w.k("kopf", "leib", (0, 15.4, 0))
    blick = w.k("augen", "kopf", (0, 20.0, 4.8))
    # das Schneckenhaus: ein Gewinde, das sich nach hinten oben schraubt
    wind = []
    for i in range(34):
        t = i / 33
        a = math.radians(-70 + 900 * t)
        r = 5.4 * (1 - t) ** 1.25 + 0.35
        h = 3.6 * (1 - t) ** 1.1
        achse = _v((0.15, 0.80, -0.58))
        achse = achse / np.linalg.norm(achse)
        u = _v((1, 0, 0))
        v = np.cross(achse, u)
        m = _v((0, 20.0, -0.6)) + achse * (15.0 * t - 1.0) + (u * math.cos(a) + v * math.sin(a)) * h * 0.62
        wind.append((tuple(m), r))
    haus = weich(0.7, *[kugel(m, r) for m, r in wind[:26]]) if False else vereint(*[kugel(m, r) for m, r in wind])
    oeffnung = ei((0, 19.4, 6.2), (3.7, 3.5, 3.4))
    baender = lambda p, n: np.sin((p[..., 1] * 0.80 - p[..., 2] * 0.58) * 2.6) * 1.0  # noqa: E731
    kopf(ohne(haus, oeffnung), muschel.mit(muster=baender, flecken=(wo(lambda p, n: oeffnung(p) < 0.45, dunkel), wo(lambda p, n: np.abs(((p[..., 1] * 0.80 - p[..., 2] * 0.58) % 3.1) - 1.5) < 0.52, streif))))
    kopf(ohne(ei((0, 19.4, 5.2), (4.7, 4.5, 1.5)), ei((0, 19.4, 5.6), (3.6, 3.4, 4))), innen)
    for x, y in ((-3.9, 22.0), (3.6, 22.6), (4.6, 17.6), (-4.6, 18.4)):
        kopf(kapsel((x, y, 4.6), (x * 1.42, y + (y - 19.4) * 0.5, 5.2), 0.8, 0.22), muschel)
    kopf(ei((0, 19.0, 3.6), (3.2, 2.8, 1.6)), dunkel)
    for s in (1, -1):
        blick(gedreht(ei((s * 1.5, 20.0, 5.0), (0.95, 0.72, 0.6)), (s * 1.5, 20.0, 5.0), z=s * 16), glut, wichtig=2)
    kiefer = w.k("kiefer", "kopf", (0, 17.6, 4.0))
    for i, x in enumerate((-1.9, -1.15, -0.4, 0.4, 1.15, 1.9)):                     # Fühler vor dem Maul
        kiefer(strang([(x, 18.0, 5.0), (x * 1.2, 16.6, 6.2), (x * 1.1, 15.2 - (i % 2) * 0.8, 6.0)], 0.5, 0.22), bein_ if i % 2 else koralle)
    # zwei lange Tangarme zum Packen (je drei Knochen)
    for sx, s in ((1, "l"), (-1, "r")):
        p0, p1, p2, p3 = (sx * 4.4, 13.8, 1.6), (sx * 7.4, 10.8, 3.0), (sx * 8.4, 6.4, 4.2), (sx * 7.8, 2.6, 5.6)
        a = w.k(f"arm_{s}", "leib", p0, schwingt=(0.10, 0.86, 1.0))
        a(rau(kapsel(p0, p1, 1.35, 1.15), 0.25, (0.8, 2, 0.8), 3), tang2)
        b = w.k(f"arm2_{s}", f"arm_{s}", p1, schwingt=(0.10, 0.86, 1.0))
        b(rau(kapsel(p1, p2, 1.15, 0.95), 0.25, (0.8, 2, 0.8), 4), tang2)
        c = w.k(f"arm3_{s}", f"arm2_{s}", p2, schwingt=(0.10, 0.86, 1.0))
        c(rau(kapsel(p2, p3, 0.95, 0.5), 0.2, (0.8, 2, 0.8), 5), tang2)
        for q, z in ((p1, a), (p2, b)):
            laub(z, (q[0] + sx * 1.3, q[1] + 0.6, q[2]), 1.3, (0, 90, sx * 40), tang)
        laub(c, (p3[0], p3[1] + 0.4, p3[2]), 1.6, (60, 10, 0), tang)

    for k, sx, sz_ in (("vl", 1, 1), ("vr", -1, 1), ("hl", 1, -1), ("hr", -1, -1)):
        hu, kn, fu = (sx * 4.0, 7.0, sz_ * 2.6), (sx * 8.2, 8.6, sz_ * 4.6), (sx * 10.0, 0.0, sz_ * 6.4)
        o, u = bein(w, "leib", k, hu, kn, fu)
        o(rau(kapsel(hu, kn, 1.7, 1.35), 0.2, (0.9, 0.9, 0.9), 3), bein_)
        o(zahn((kn[0] * 0.85, kn[1] + 1.0, kn[2] * 0.85), (kn[0] * 0.95, kn[1] + 2.4, kn[2] * 0.95), 0.55), bein2)
        mitte = ((kn[0] + fu[0]) / 2 + sx * 0.9, 4.4, (kn[2] + fu[2]) / 2 + sz_ * 0.4)
        u(weich(0.4, kapsel(kn, mitte, 1.35, 1.1), kapsel(mitte, fu, 1.05, 0.28)), bein_.mit(flecken=(wo(lambda p, n: p[..., 1] < 2.2, bein2), wo(lambda p, n, y=mitte[1]: np.abs(p[..., 1] - y) < 0.4, bein2))))
        for t in (0.35, 0.62):
            q = tuple(kn[i] + (mitte[i] - kn[i]) * t * 1.3 for i in range(3))
            u(zahn((q[0] + sx * 0.9, q[1], q[2]), (q[0] + sx * 2.0, q[1] + 0.8, q[2] + sz_ * 0.5), 0.4), bein2)
    return w


# ================================================================== Berge: ein wandelnder Geröllhaufen mit Panzer

def brocken(m, h, dreh, rau_=0.55, saat=0, rund=1.0) -> Sdf:
    """Ein kantiger Felsbrocken."""
    return rau(gedreht(kasten(m, h, rund), m, *dreh), rau_, (1.7, 1.7, 1.7), saat)


@art("berg", "Bergkriecher")
def _():
    w = Wesen("berg")
    fels = stoff("#8a8884", dunkel=0.14, hell=0.95, korn=0.9, zelle=0.7, kuehl=260, bunt_dunkel=1.5)
    fels2 = stoff("#6c6f76", dunkel=0.12, hell=0.88, korn=0.9, zelle=0.8, kuehl=260, bunt_dunkel=1.5)
    platte_ = stoff("#5a5e66", dunkel=0.10, hell=0.84, korn=0.7, zelle=0.9, kuehl=262, bunt_dunkel=1.5)
    flechte = stoff("#a8b04a", dunkel=0.24, hell=0.95, korn=0.9, zelle=0.5, kuehl=130)
    moos = stoff("#5f7d3a", dunkel=0.16, hell=0.86, korn=1.2, zelle=0.6, kuehl=150)
    dunkel = stoff("#1d1c20", dunkel=0.04, hell=0.3, kuehl=280)
    glut = stoff("#ffb648", dunkel=0.55, hell=1.0, eigen=1.0)
    riss = stoff("#ff8a2c", dunkel=0.4, hell=1.0, eigen=0.7)
    erz = stoff("#f0c14a", dunkel=0.3, hell=1.0, glanz=1.0, kuehl=40)
    schnee = stoff("#f4f8fc", dunkel=0.5, hell=1.0, kuehl=250)

    risse = lambda ab: wo(lambda p, n: np.abs(rauschen(p, 3.4, 77) - 0.5) < ab, riss)  # noqa: E731
    leib = w.k("leib", None, (0, 11, -1))
    w.info["verborgen"] = ("stein",)                                               # zusammengerollt: ein runder Fels
    rund = weich(1.6, kugel((0, 11, -1), 9.0), brocken((2.4, 14.0, 2.0), (5.4, 5.0, 5.2), (20, 30, 10), 0.4, 41, 2.6), brocken((-3.0, 9.0, -3.4), (5.2, 5.4, 5.0), (-14, 12, 24), 0.4, 43, 2.6),
                 brocken((-2.6, 13.6, 1.8), (4.8, 4.4, 5.4), (8, -24, 12), 0.4, 44, 2.4))
    w.k("stein", "leib", (0, 11, -1))(rau(rund, 0.7, (2.4, 2.4, 2.4), 45), fels.mit(hell=-0.2, flecken=(risse(0.013), flecken(3.4, 0.66, moos, 47), flecken(3.0, 0.70, flechte, 48), flecken(2.6, 0.62, fels2, 49))))
    leib(brocken((0, 12.6, 0.6), (6.4, 4.8, 5.2), (8, 6, 0), 0.7, 3, 2.2), fels.mit(flecken=(risse(0.018), flecken(2.4, 0.72, fels2, 5))))
    leib(brocken((0, 10.4, -5.0), (5.0, 3.9, 4.4), (-10, -8, 4), 0.7, 5, 2.0), fels2.mit(flecken=(risse(0.018),)))
    leib(brocken((5.2, 14.0, 1.6), (3.3, 3.2, 3.4), (12, 20, 14), 0.6, 7, 1.3), fels.mit(hell=0.4, flecken=(flecken(1.4, 0.74, erz, 21), flecken(2.0, 0.66, flechte, 8, lambda p, n: n[..., 1] > 0.1))))
    leib(brocken((-5.4, 13.8, 1.4), (3.2, 3.3, 3.2), (-8, 30, -16), 0.6, 9, 1.3), fels.mit(hell=0.2, flecken=(flecken(2.0, 0.62, moos, 12, lambda p, n: n[..., 1] > 0.0),)))
    # der Panzer: übereinander geschobene Platten auf dem Rücken
    for i, (y, z, b, n_) in enumerate(((17.6, 2.4, 5.6, 6), (17.4, -0.8, 6.2, -10), (15.8, -4.2, 5.8, -26), (13.0, -7.2, 4.8, -44), (9.8, -9.2, 3.6, -62))):
        s = platte_.mit(hell=0.8 - i * 0.25, flecken=(flecken(2.2, 0.68, flechte if i % 2 else moos, 30 + i, lambda p, n: n[..., 1] > 0.2), flecken(1.2, 0.80, erz, 50 + i)))
        bogen_ = lambda p, b=b: np.abs(p[..., 0]) ** 2 / b * 0.42  # noqa: E731
        f = gedreht(kasten((0, y, z), (b, 0.95, 2.5), 0.45), (0, y, z), x=n_)
        leib(rau((lambda f, bo: lambda p: f(p + np.stack([np.zeros(p.shape[:-1], np.float32), bo(p), np.zeros(p.shape[:-1], np.float32)], -1)))(f, bogen_), 0.35, (1.6, 1.6, 1.6), 60 + i), s)
    for x, y, z, l, r, d in ((0, 18.0, -0.6, 3.8, 1.3, (0.05, 1, -0.4)), (2.6, 17.2, -2.6, 3.0, 1.05, (0.35, 1, -0.5)), (-2.8, 17.0, -2.8, 3.2, 1.1, (-0.4, 1, -0.5)), (0.3, 15.0, -6.4, 3.0, 1.1, (0.05, 1, -0.9))):
        leib(rau(kristall((x, y - 0.8, z), d, l + 0.8, r, 5, 0.55), 0.2, (0.8, 0.8, 0.8), 3), fels2.mit(hell=0.8))
    leib(fetzen(brocken((0, 17.8, 1.6), (5.6, 1.0, 3.2), (4, 0, 0), 0.4, 3, 0.6), 0.55, 2.4, 0.56, 9, lambda p: 17.2 - p[..., 1]), schnee)

    kopf = w.k("kopf", "leib", (0, 13.0, 5.6))
    blick = w.k("augen", "kopf", (0, 13.75, 10.2))
    sch = brocken((0, 13.2, 8.4), (4.0, 3.3, 3.2), (4, 0, 0), 0.5, 11, 1.2)
    augen = [gedreht(ei((s * 2.0, 13.8, 11.6), (1.3, 0.8, 1.6)), (s * 2.0, 13.8, 11.6), z=s * 20) for s in (1, -1)]
    kopf(ohne(sch, *augen), fels.mit(hell=0.5, flecken=(wo(lambda p, n: np.minimum(augen[0](p), augen[1](p)) < 0.42, dunkel), flecken(2.0, 0.70, flechte, 15, lambda p, n: n[..., 1] > 0.3))))
    kopf(brocken((0, 15.7, 10.6), (4.4, 0.95, 1.7), (14, 0, 0), 0.35, 12, 0.5), platte_.mit(hell=0.9))
    for s in (1, -1):
        blick(ei((s * 1.9, 13.75, 10.6), (0.85, 0.6, 0.8)), glut, wichtig=2)
        kopf(rau(kristall((s * 3.6, 15.4, 8.6), (s * 0.9, 0.75, 0.35), 4.2, 1.15, 5, 0.6), 0.15, (0.8, 0.8, 0.8), 4), fels2.mit(hell=1.0))
    for x in (-2.2, -0.8, 0.7, 2.1):
        kopf(zahn((x, 10.7, 10.8), (x, 9.3, 11.0), 0.6), fels.mit(hell=1.6))
    kiefer = w.k("kiefer", "kopf", (0, 11.0, 6.4))
    kiefer(brocken((0, 9.3, 8.6), (3.7, 1.3, 2.9), (-4, 0, 0), 0.35, 14, 0.7), fels2.mit(hell=0.5))
    for x in (-1.5, 0.0, 1.5):
        kiefer(zahn((x, 10.2, 10.8), (x, 11.4, 11.0), 0.52), fels.mit(hell=1.6))
    kiefer(ei((0, 10.4, 7.6), (2.2, 0.5, 2.0)), riss)

    for k, sx, vorn in (("vl", 1, 1), ("vr", -1, 1), ("hl", 1, 0), ("hr", -1, 0)):
        if vorn:
            hu, kn, fu = (sx * 6.0, 11.6, 2.8), (sx * 7.4, 6.2, 4.2), (sx * 7.4, 0.0, 5.2)
            o, u = bein(w, "leib", k, hu, kn, fu)
            o(brocken((sx * 6.8, 9.2, 3.4), (2.5, 3.6, 2.6), (10, 0, sx * -10), 0.5, 16 + sx, 1.0), fels)
            u(brocken((sx * 7.4, 3.4, 4.9), (2.9, 3.0, 2.9), (4, sx * 8, 0), 0.5, 20 + sx, 0.9), fels2.mit(flecken=(risse(0.02),)))
            for x in (-1.7, 0.1, 1.8):
                u(brocken((sx * 7.4 + x, 1.0, 8.0), (0.85, 0.95, 1.3), (0, x * 6, 0), 0.2, 4, 0.4), fels.mit(hell=0.7))
        else:
            hu, kn, fu = (sx * 4.4, 8.8, -5.4), (sx * 5.6, 4.6, -5.4), (sx * 5.8, 0.0, -5.6)
            o, u = bein(w, "leib", k, hu, kn, fu)
            o(brocken((sx * 5.1, 6.8, -5.4), (2.2, 2.8, 2.5), (-6, 0, sx * -8), 0.45, 24 + sx, 0.9), fels2)
            u(brocken((sx * 5.8, 2.4, -5.4), (2.4, 2.3, 2.7), (0, sx * 10, 0), 0.45, 28 + sx, 0.8), fels)
    return w


# ================================================================== Tiefe: Tiefenschiefer, aus dem Kristalle wachsen

@art("tiefe", "Kristallkriecher")
def _():
    w = Wesen("tiefe")
    schiefer = stoff("#3e4150", dunkel=0.07, hell=0.78, korn=0.7, zelle=0.8, kuehl=275, bunt_dunkel=1.5, muster=streifen((3.0, 0.7, 3.0), 1.3, 4))
    schiefer2 = stoff("#565a6c", dunkel=0.10, hell=0.88, korn=0.7, zelle=0.8, kuehl=275, bunt_dunkel=1.4, muster=streifen((3.0, 0.7, 3.0), 1.1, 7))
    dunkel = stoff("#12121c", dunkel=0.03, hell=0.26, kuehl=280)
    def kr(farbe, eigen):
        return stoff(farbe, dunkel=0.24, hell=1.0, glanz=1.0, eigen=eigen, kuehl=285, muster=lambda p, n: n[..., 0] * 1.5 + n[..., 1] * 1.2 + (rauschen(p, 1.2, 5) - 0.5) * 0.8)
    blau, tuerkis, lila = kr("#38c4e8", 0.42), kr("#5af0d8", 0.5), kr("#a86af0", 0.42)
    kern = stoff("#d8fbff", dunkel=0.6, hell=1.0, eigen=1.0)
    glut = stoff("#b8fff4", dunkel=0.65, hell=1.0, eigen=1.0)

    leib = w.k("leib", None, (0, 10, 0))
    rumpf = vereint(brocken((0, 11.4, 0), (4.4, 4.2, 3.8), (6, 10, 4), 0.45, 3, 1.0), brocken((0.3, 16.0, 0.6), (5.4, 3.0, 3.9), (8, -8, -4), 0.45, 5, 0.9), brocken((-0.2, 8.0, -0.4), (3.2, 2.8, 3.0), (-6, 20, 0), 0.4, 7, 0.8))
    druse = weich(0.8, ei((0.2, 13.4, 4.2), (2.4, 3.4, 2.6)), ei((-0.6, 10.4, 3.8), (1.3, 1.9, 1.8)))
    leib(ohne(rumpf, druse), schiefer.mit(flecken=(wo(lambda p, n: druse(p) < 0.5, dunkel), flecken(1.4, 0.80, lila, 12))))
    rng = random.Random(5)
    for i in range(15):                                                             # die Druse in der Brust
        a, t = rng.uniform(0, 6.28), rng.uniform(0.4, 1.0)
        x, y = 0.1 + math.cos(a) * 2.2 * t, 13.0 + math.sin(a) * 3.2 * t
        leib(kristall((x * 1.1, y, 1.6 + t * 1.4), (-math.cos(a) * 0.45, -math.sin(a) * 0.45, 1.0), rng.uniform(1.4, 2.4), rng.uniform(0.42, 0.66)), (blau, tuerkis, lila)[i % 3])
    leib(ei((0.1, 13.0, 1.8), (1.5, 2.2, 0.8)), kern)
    # die großen Kristalle auf Rücken und Schultern
    for (x, y, z), d, l, r, s in (((0.4, 16.6, -1.6), (0.05, 1.0, -0.62), 12.5, 1.9, blau), ((3.4, 16.4, -0.8), (0.62, 1.0, -0.42), 9.6, 1.55, tuerkis), ((-3.6, 16.2, -0.6), (-0.7, 1.0, -0.36), 10.6, 1.65, lila),
                                  ((1.8, 14.4, -2.8), (0.32, 0.8, -1.0), 8.0, 1.35, lila), ((-1.6, 13.8, -2.8), (-0.36, 0.62, -1.0), 8.6, 1.4, blau), ((5.0, 15.4, 0.8), (1.0, 0.62, 0.05), 5.4, 1.1, blau),
                                  ((-5.0, 14.8, 0.8), (-1.0, 0.45, 0.1), 5.2, 1.05, tuerkis), ((0.4, 10.4, -3.0), (0.1, 0.1, -1.0), 5.0, 1.1, tuerkis), ((3.4, 11.6, -2.0), (0.8, 0.25, -0.8), 4.4, 0.95, blau), ((-3.2, 10.8, -1.8), (-0.8, 0.2, -0.8), 4.4, 0.95, lila)):
        leib(kristall((x - d[0] * 1.2, y - d[1] * 1.2, z - d[2] * 1.2), d, l + 1.4, r), s)

    kopf = w.k("kopf", "leib", (0, 18.2, 1.0))
    blick = w.k("augen", "kopf", (0, 22.35, 4.4))
    maske = weich(0.6, gedreht(kasten((0, 22.0, 2.2), (3.2, 3.6, 3.0), 0.8), (0, 22.0, 2.2), x=8), kristall((0, 21.0, 3.6), (0, -0.85, 0.5), 5.2, 2.6, 5, 0.8))
    augen = [gedreht(ei((s * 1.75, 22.4, 5.6), (1.45, 0.62, 1.4)), (s * 1.75, 22.4, 5.6), z=s * 30) for s in (1, -1)]
    spalt = gedreht(kasten((0, 19.3, 5.8), (0.5, 1.7, 1.5), 0.2), (0, 19.3, 5.8), x=-12)
    kopf(ohne(rau(maske, 0.35, (1.4, 0.8, 1.4), 9), *augen, spalt), schiefer2.mit(flecken=(wo(lambda p, n: np.minimum(np.minimum(augen[0](p), augen[1](p)), spalt(p)) < 0.4, dunkel),)))
    for s in (1, -1):
        blick(gedreht(ei((s * 1.7, 22.35, 4.6), (1.15, 0.42, 0.7)), (s * 1.7, 22.35, 4.6), z=s * 30), glut, wichtig=2)
        kopf(gedreht(kasten((s * 2.2, 23.6, 4.9), (1.9, 0.5, 0.7), 0.3), (s * 2.2, 23.6, 4.9), z=s * 30), schiefer)
    kopf(ei((0, 19.2, 4.4), (0.32, 1.4, 0.5)), blau)
    for (x, y, z), d, l, r, s in (((0, 24.6, 1.4), (0, 1.0, -0.35), 6.4, 1.15, tuerkis), ((1.9, 24.4, 1.2), (0.5, 1.0, -0.35), 5.0, 0.95, blau), ((-1.9, 24.4, 1.2), (-0.5, 1.0, -0.35), 5.2, 0.95, lila),
                                  ((3.0, 23.0, 0.8), (1.0, 0.75, -0.4), 3.8, 0.8, lila), ((-3.0, 23.0, 0.8), (-1.0, 0.75, -0.4), 3.8, 0.8, blau)):
        kopf(kristall((x - d[0], y - d[1], z - d[2]), d, l + 1, r), s)
    # zwei Scherben, die neben ihm schweben
    for i, (x, y, z, s) in enumerate(((9.4, 16.4, 2.0, blau), (-9.6, 14.0, 1.2, lila), (8.4, 10.2, -3.4, tuerkis), (-8.2, 19.6, -2.0, tuerkis)), 1):
        b = w.k(f"scherbe{i}", "leib", (x, y, z))
        b(vereint(kristall((x, y - 0.2, z), (0.1, 1, 0.1), 2.6, 0.9), kristall((x, y + 0.2, z), (-0.1, -1, -0.1), 2.2, 0.9)), s)

    for k, sx, sz_ in (("vl", 1, 1), ("vr", -1, 1), ("hl", 1, -1), ("hr", -1, -1)):
        hu, kn, fu = (sx * 2.8, 9.0, sz_ * 1.8), (sx * 7.4, 11.4, sz_ * 4.4), (sx * 9.0, 0.0, sz_ * 6.6)
        o, u = bein(w, "leib", k, hu, kn, fu)
        o(rau(weich(0.6, kapsel(hu, kn, 1.8, 1.3), brocken(((hu[0] + kn[0]) / 2, (hu[1] + kn[1]) / 2, (hu[2] + kn[2]) / 2), (1.7, 1.5, 1.4), (0, 20, sx * 24), 0.3, 6, 0.4)), 0.3, (1.2, 0.8, 1.2), 5), schiefer)
        o(kristall((kn[0], kn[1] - 0.4, kn[2]), (sx * 0.5, 1.0, sz_ * 0.3), 4.2, 0.95), (blau, lila, tuerkis, blau)[(sx + 1) + (sz_ + 1) // 2])
        d = _v(fu) - _v(kn)
        lang = float(np.linalg.norm(d))
        u(rau(kristall((kn[0] - d[0] * 0.08, kn[1] - d[1] * 0.08, kn[2] - d[2] * 0.08), d, lang * 1.07, 1.7, 5, 0.92), 0.22, (1.0, 1.6, 1.0), 8), schiefer2)
        u(kristall(tuple(_v(kn) + d * 0.62), d, lang * 0.38, 0.95, 5, 0.9), (tuerkis, blau, lila, tuerkis)[(sx + 1) + (sz_ + 1) // 2])
    return w


# ================================================================== Nether: glühender Kern unter schwarzer Kruste

@art("glut", "Glutkriecher")
def _():
    w = Wesen("glut")
    kruste = stoff("#3a2c2c", dunkel=0.05, hell=0.70, korn=1.0, zelle=0.7, kuehl=330)
    kruste2 = stoff("#574242", dunkel=0.09, hell=0.80, korn=0.9, zelle=0.7, kuehl=340)
    lava = stoff("#ff8420", dunkel=0.5, hell=1.0, eigen=1.0, muster=lambda p, n: (rauschen(p, 1.6, 8) - 0.45) * 7.5)
    lava2 = stoff("#ffc83a", dunkel=0.6, hell=1.0, eigen=1.0)
    flamme = stoff("#ff9a24", dunkel=0.5, hell=1.0, eigen=1.0, muster=lambda p, n: (p[..., 1] - 27.5) * -0.8 + (rauschen(p, 1.2, 3) - 0.5) * 2)
    zahn_ = stoff("#e8d8c0", dunkel=0.3, hell=1.0, kuehl=30)

    leib = w.k("leib", None, (0, 9, 0))
    kern = weich(2.0, ei((0, 10.2, 0), (4.6, 4.4, 4.4)), ei((0, 15.0, 0.4), (5.2, 4.0, 4.4)))
    leib(kern, lava)
    def kr(f, d, ab, saat, *g):
        """Krustenschollen: dort, wo ein Zellmuster keine Fugen hat."""
        def h(p):
            a = np.abs(rauschen(p, 3.1, saat) - 0.5)
            b = np.abs(rauschen(p, 4.4, saat + 9) - 0.5)
            fuge = np.minimum(a, b * 1.15)
            x = np.maximum(f(p) - d - (rauschen(p, 1.1, saat + 3) - 0.5) * 0.7, (ab - fuge) * 7.0)
            for q in g:
                x = np.maximum(x, q(p))
            return x
        return h
    offen = ei((0, 13.4, 5.0), (2.3, 3.0, 2.4))
    leib(ohne(kr(kern, 0.95, 0.055, 6), offen), kruste)
    leib(ohne(brocken((4.9, 17.2, 0.2), (2.7, 2.1, 2.9), (0, 10, -24), 0.5, 4, 0.8), offen), kruste2)
    leib(ohne(brocken((-4.9, 17.0, 0.2), (2.7, 2.2, 2.9), (0, -10, 24), 0.5, 8, 0.8), offen), kruste2)
    for y in (11.6, 13.4, 15.2):                                                    # Rippen vor der offenen Brust
        for s in (1, -1):
            leib(strang([(s * 3.4, y + 0.6, 3.4), (s * 2.2, y, 5.0), (s * 0.5, y - 0.7, 5.5)], 0.5, 0.26), kruste2)
    # Basaltsäulen auf dem Rücken, oben glühend
    for x, z, h, r, n1, n2 in ((0.0, -2.8, 7.4, 1.35, -30, 0), (2.5, -2.4, 6.0, 1.2, -26, -18), (-2.5, -2.4, 6.4, 1.2, -26, 18), (1.3, -4.0, 4.8, 1.1, -52, -8), (-1.4, -4.0, 5.0, 1.1, -52, 10), (4.4, -1.0, 4.4, 1.05, -14, -38), (-4.4, -1.0, 4.2, 1.05, -14, 38)):
        d = drehung_((0, 1, 0), n1, n2)
        fuss = (x, 16.0, z)
        f = saeule(fuss, d, h, r)
        leib(f, kruste.mit(flecken=(wo(lambda p, n, a=fuss, d=d, h=h: ((p - _v(a)) @ d > h - 0.55) , lava2.mit(hell=-1.5)),)))

    kopf = w.k("kopf", "leib", (0, 18.4, 0.8))
    blick = w.k("augen", "kopf", (0, 22.5, 4.0))
    innen = ei((0, 21.8, 1.6), (3.6, 3.5, 3.4))
    kopf(innen, lava)
    sch = weich(0.8, brocken((0, 22.6, 1.6), (4.1, 3.4, 3.8), (6, 0, 0), 0.4, 3, 1.4), brocken((0, 20.4, 4.4), (2.8, 1.5, 2.2), (4, 0, 0), 0.3, 6, 0.8))
    augen = [gedreht(ei((s * 2.0, 22.6, 5.4), (1.35, 0.85, 2.2)), (s * 2.0, 22.6, 5.4), z=s * 28) for s in (1, -1)]
    riss_ = strang([(0.4, 26.2, 3.6), (0.9, 24.8, 5.0), (0.1, 23.8, 5.6)], 0.42, 0.3)
    kopf(ohne(sch, *augen, riss_, kapsel((-1.8, 19.4, 5.4), (1.8, 19.4, 5.4), 0.9)), kruste)
    for s in (1, -1):
        blick(ei((s * 1.95, 22.5, 4.4), (1.0, 0.62, 0.8)), lava2, wichtig=2)
        kopf(gedreht(kasten((s * 2.3, 23.9, 4.9), (2.0, 0.6, 0.9), 0.3), (s * 2.3, 23.9, 4.9), z=s * 28), kruste2)
        kopf(strang([(s * 3.6, 24.2, 0.8), (s * 6.4, 25.0, 0.4), (s * 7.6, 27.4, 1.0), (s * 7.0, 30.2, 2.2)], 1.5, 0.35), kruste2.mit(flecken=(wo(lambda p, n: p[..., 1] > 28.4, lava2.mit(hell=-2)),)))
    for x in (-1.9, -0.65, 0.65, 1.9):
        kopf(zahn((x, 19.9, 6.0 - abs(x) * 0.2), (x, 18.5, 6.1 - abs(x) * 0.2), 0.45), zahn_)
    # Flammen statt Haar (drei Knochen, die flackern)
    for i, (x, z, h) in enumerate(((0.0, 0.6, 7.0), (1.9, 0.0, 5.2), (-1.8, 0.2, 5.6)), 1):
        b = w.k(f"flamme{i}", "kopf", (x, 25.4, z))
        b(gedreht(ei((x, 25.6 + h * 0.28, z), (1.5, h * 0.42, 1.4)), (x, 25.4, z), z=x * -4), flamme)
        b(strang([(x, 25.6 + h * 0.4, z), (x + 0.6, 25.6 + h * 0.8, z - 0.5), (x + 0.1, 25.6 + h * 1.08, z - 0.9)], 0.95, 0.3), flamme)

    kiefer = w.k("kiefer", "kopf", (0, 19.6, 1.6))
    kiefer(brocken((0, 17.7, 4.0), (2.9, 0.95, 2.6), (-6, 0, 0), 0.25, 5, 0.5), kruste2)
    kiefer(ei((0, 18.5, 3.6), (2.0, 0.5, 2.0)), lava)
    for x in (-1.3, 0, 1.3):
        kiefer(zahn((x, 18.2, 6.2 - abs(x) * 0.2), (x, 19.4, 6.3 - abs(x) * 0.2), 0.42), zahn_)

    for k, sx, sz_ in (("vl", 1, 1), ("vr", -1, 1), ("hl", 1, -1), ("hr", -1, -1)):
        hu, kn, fu = (sx * 3.2, 8.6, sz_ * 2.2), (sx * 5.4, 5.0, sz_ * 3.8), (sx * 5.8, 0.0, sz_ * 4.8)
        o, u = bein(w, "leib", k, hu, kn, fu)
        ok = kapsel(hu, kn, 1.9, 1.5)
        o(ok, lava)
        o(kr(ok, 0.7, 0.05, 11 + sx + sz_), kruste)
        uk = weich(0.8, kapsel(kn, (fu[0], 1.6, fu[2]), 1.5, 1.7), ei((fu[0], 1.0, fu[2] + sz_ * 0.3), (2.1, 1.1, 2.3)))
        u(uk, lava)
        u(kr(uk, 0.75, 0.05, 17 + sx * 2 + sz_), kruste)
        for x in (-1.2, 0.1, 1.4):
            u(zahn((fu[0] + x, 1.0, fu[2] + sz_ * 1.8), (fu[0] + x * 1.2, 0.4, fu[2] + sz_ * 3.6), 0.62), kruste2)
    return w


def drehung_(d, x=0.0, z=0.0):
    """Eine Richtung um x und z gekippt."""
    ax, az = math.radians(x), math.radians(z)
    v = np.array([d[0] * math.cos(az) - d[1] * math.sin(az), d[0] * math.sin(az) + d[1] * math.cos(az), d[2]])
    return _v((v[0], v[1] * math.cos(ax) - v[2] * math.sin(ax), v[1] * math.sin(ax) + v[2] * math.cos(ax)))


def saeule(m, d, lang, r) -> Sdf:
    """Eine sechskantige Säule mit flachem Ende."""
    f = kristall(m, d, lang * 3, r, 6, 0.01)
    m, d = _v(m), _v(d) / np.linalg.norm(d)
    return lambda p: np.maximum(f(p), (p - m) @ d - lang)


# ================================================================== Ende: schwebende Schalen um eine Leere

@art("leere", "Leerenkriecher")
def _():
    w = Wesen("leere")
    schale_ = stoff("#dfe0a0", dunkel=0.2, hell=1.0, korn=1.0, zelle=0.8, kuehl=80)
    schale2 = stoff("#b4b27a", dunkel=0.16, hell=0.94, korn=1.0, zelle=0.8, kuehl=70)
    nacht = stoff("#1a0f2e", dunkel=0.04, hell=0.5, kuehl=300, muster=lambda p, n: (rauschen(p, 1.8, 6) - 0.5) * 3)
    sterne = stoff("#d49aff", dunkel=0.5, hell=1.0, eigen=1.0)
    nebel = stoff("#6a2ab0", dunkel=0.2, hell=0.9, eigen=0.45, muster=lambda p, n: (rauschen(p, 1.4, 9) - 0.5) * 4)
    glut = stoff("#f07aff", dunkel=0.6, hell=1.0, eigen=1.0)
    chorus = stoff("#8a5a9a", dunkel=0.18, hell=0.95, korn=0.6, zelle=0.7, kuehl=300)
    chorus2 = stoff("#c9a0d8", dunkel=0.3, hell=1.0, korn=0.5, zelle=0.6, kuehl=310)

    leib = w.k("leib", None, (0, 15, 0))
    leib(rau(ei((0, 15.2, 0), (4.6, 5.4, 4.4)), 0.3, (1.5, 1.5, 1.5), 3), nacht.mit(flecken=(flecken(0.8, 0.76, sterne, 4), flecken(2.6, 0.54, nebel, 11))))
    leib(rau(kapsel((0, 11.0, 0), (0, 5.4, 0.2), 2.4, 0.4), 0.3, (1, 1.6, 1), 4), nacht.mit(flecken=(flecken(0.8, 0.82, sterne, 14), flecken(2.0, 0.60, nebel, 12))))
    # sechs Schalen aus Endstein, jede ein Knochen: sie schweben und gehen beim Zünden auf
    kugel_ = ei((0, 15.4, 0), (7.4, 7.8, 7.0))
    hohl = ei((0, 15.4, 0), (6.1, 6.5, 5.7))
    for i in range(6):
        a = math.radians(30 + i * 60)
        c, s = math.cos(a), math.sin(a)
        um = (c * 6.6, 15.4, s * 6.3)
        b = w.k(f"schale{i + 1}", "leib", um)
        breit = (0.30, 0.24, 0.34, 0.26, 0.32, 0.25)[i]
        rand = lambda p, a=a, b=breit: (np.abs(((np.arctan2(p[..., 2], p[..., 0]) - a + math.pi) % (2 * math.pi)) - math.pi) - b * (1.25 - np.abs(p[..., 1] - 15.4) / 9.0)) * 6.0  # noqa: E731
        oben = (22.6, 19.4, 21.8, 20.2, 22.4, 18.8)[i]
        unten = (10.6, 8.4, 12.2, 8.8, 9.6, 11.0)[i]
        f = schnitt(ohne(kugel_, hohl), rand, unter(oben), ueber(unten))
        b(rau(f, 0.35, (1.2, 1.2, 1.2), 20 + i), schale_.mit(hell=0.3 - (i % 2) * 0.5, flecken=(wo(lambda p, n: hohl(p) < 0.35, nebel.mit(hell=1.0)), flecken(1.8, 0.66, schale2, 30 + i))))
        if i in (0, 2, 4):
            q = (c * 6.6, oben - 0.8, s * 6.4)
            b(strang([q, (q[0] * 1.14, q[1] + 1.8, q[2] * 1.14), (q[0] * 1.10, q[1] + 3.6, q[2] * 1.10)], 0.75, 0.6), chorus)
            b(ei((q[0] * 1.10, q[1] + 4.4, q[2] * 1.10), (1.15, 1.0, 1.15)), chorus2)

    kopf = w.k("kopf", "leib", (0, 22.6, 0))
    blick = w.k("augen", "kopf", (0, 27.2, 2.8))
    maske = schnitt(ohne(ei((0, 26.2, 0.6), (4.3, 5.4, 4.0)), ei((0, 26.0, -1.0), (3.3, 4.4, 3.6))), vor(-1.6))
    augen = [gedreht(ei((s * 1.75, 26.8, 4.2), (0.72, 1.6, 1.6)), (s * 1.75, 26.8, 4.2), z=s * -14) for s in (1, -1)] + [ei((0, 29.2, 3.6), (0.55, 1.0, 1.6))]
    maul = [kapsel((x, 23.6, 3.8), (x, 22.4 - abs(x) * 0.3, 3.4), 0.3) for x in (-1.2, -0.4, 0.4, 1.2)]
    kopf(ohne(rau(maske, 0.22, (1.2, 1.2, 1.2), 5), *augen, *maul), schale_.mit(hell=0.6, flecken=(wo(lambda p, n: np.minimum.reduce([a(p) for a in augen] + [m(p) for m in maul]) < 0.4, nacht), flecken(1.8, 0.7, schale2, 41))))
    kopf(ei((0, 26.2, -0.2), (3.4, 4.4, 3.2)), nacht.mit(flecken=(flecken(0.8, 0.80, sterne, 24), flecken(2.2, 0.60, nebel, 25))))
    for s in (1, -1):
        blick(gedreht(ei((s * 1.7, 26.8, 3.0), (0.62, 1.4, 0.7)), (s * 1.7, 26.8, 3.0), z=s * -14), glut, wichtig=2)
    blick(ei((0, 29.0, 2.6), (0.45, 0.8, 0.6)), glut, wichtig=2)
    for x, h in ((-2.9, 4.6), (0.0, 6.4), (2.9, 4.6)):
        kopf(rau(kristall((x, 30.0 - abs(x) * 0.5, -0.8), (x * 0.12, 1.0, -0.35), h, 0.95, 4, 0.7), 0.15, (0.8, 0.8, 0.8), 3), schale2)

    # vier Splitter statt Beinen, sie hängen in der Luft
    for k, sx, sz_ in (("vl", 1, 1), ("vr", -1, 1), ("hl", 1, -1), ("hr", -1, -1)):
        hu, kn, fu = (sx * 3.4, 9.4, sz_ * 2.8), (sx * 5.6, 7.0, sz_ * 4.6), (sx * 5.2, 1.6, sz_ * 4.6)
        o, u = bein(w, "leib", k, hu, kn, fu)
        o(rau(kristall((hu[0], hu[1] + 1.2, hu[2]), _v(kn) - _v(hu), 4.8, 1.35, 5, 0.7), 0.25, (1, 1, 1), 5 + sx), schale2)
        u(rau(kristall((kn[0], kn[1] - 0.6, kn[2]), (sx * -0.08, -1.0, 0), 5.6, 1.5, 5, 0.8), 0.25, (1, 1, 1), 9 + sz_), schale_)
        u(ei((kn[0], kn[1] + 0.3, kn[2]), (0.7, 0.9, 0.7)), sterne.mit(hell=-2))
        u(ei((kn[0], kn[1] - 2.0, kn[2] + sz_ * 1.0), (0.6, 1.3, 0.6)), nebel.mit(hell=2.0))
    return w


# ================================================================== Der Riese: der Alte, auf dem ein Stück Wald und eine Ruine gewachsen sind

@art("riese", "Urkriecher")
def _():
    w = Wesen("riese", weit=52, fein=1.0)
    rinde = stoff("#5b4530", dunkel=0.09, hell=0.78, kuehl=300, korn=0.8, zelle=1.8, muster=streifen((1.6, 8.0, 1.6), 1.8))
    rinde2 = stoff("#755a3c", dunkel=0.12, hell=0.86, kuehl=310, korn=0.8, zelle=1.8, muster=streifen((1.6, 8.0, 1.6), 1.6, 5))
    kern = stoff("#c9a063", dunkel=0.22, hell=0.96, kuehl=40)
    dunkel = stoff("#1c1410", dunkel=0.04, hell=0.32, kuehl=10)
    moos = stoff("#5f8a34", dunkel=0.16, hell=0.90, korn=1.5, zelle=1.2, kuehl=150)
    moos2 = stoff("#86a83a", dunkel=0.22, hell=0.95, korn=1.3, zelle=1.2, kuehl=130)
    stein = stoff("#8b8d8c", dunkel=0.15, hell=0.95, korn=1.0, zelle=1.4, kuehl=250, bunt_dunkel=1.4)
    laub_ = stoff("#3f8f3c", dunkel=0.14, hell=0.94, korn=1.8, zelle=1.2, kuehl=165)
    laub2 = stoff("#78b83c", dunkel=0.22, hell=1.0, korn=1.6, zelle=1.2, kuehl=140)
    glut = stoff("#c8ff5a", dunkel=0.6, hell=1.0, eigen=1.0)
    herz = stoff("#a8f040", dunkel=0.45, hell=1.0, eigen=1.0, muster=lambda p, n: (rauschen(p, 3.0, 8) - 0.45) * 6.0)
    lampe = stoff("#ffd24a", dunkel=0.55, hell=1.0, eigen=1.0)
    hut = stoff("#c0402c", dunkel=0.18, hell=0.96, glanz=0.4, kuehl=340)
    weiss = stoff("#f4ead2", dunkel=0.36, hell=1.0, kuehl=40)
    bluete_ = stoff("#ffb8dc", dunkel=0.4, hell=1.0, kuehl=330)

    leib = w.k("leib", None, (0, 26, 0))
    rumpf = weich(5.0, ei((0, 30, -5), (15.5, 11.5, 15.5)), ei((0, 32, 7), (14.0, 11.5, 10.0)), ei((0, 26, 2), (12.0, 8.5, 13.0)))
    rr = rau(rumpf, 1.7, (2.6, 9.0, 2.6), 4)
    brust = weich(1.5, ei((0, 27.5, 17.0), (6.4, 7.6, 6.0)), ei((1.0, 21.0, 15.0), (4.0, 4.6, 5.0)))
    saft = lambda ab, s: wo(lambda p, n: np.abs(rauschen(p, 7.0, s) - 0.5) < ab, herz)  # noqa: E731
    leib(ohne(rr, brust), rinde.mit(flecken=(wo(lambda p, n: brust(p) < 1.0, dunkel), saft(0.012, 71))))
    leib(rau(ei((0, 27.5, 10.6), (5.4, 6.4, 3.2)), 0.8, (2, 2, 2), 3), herz, wichtig=1.5)
    for s in (1, -1):                                                               # Wurzelkäfig vor dem Herzen
        leib(strang([(s * 8.0, 37.0, 12.0), (s * 6.2, 32.0, 17.0), (s * 3.2, 27.0, 18.2), (s * 1.4, 21.0, 16.8)], 1.5, 0.9), rinde2)
        leib(strang([(s * 7.6, 22.0, 12.6), (s * 5.4, 25.4, 17.0), (s * 1.6, 28.6, 18.6)], 1.2, 0.7), rinde2)
    leib(strang([(1.4, 38.4, 13.0), (0.4, 33.0, 18.0), (-0.8, 27.0, 18.6), (0.2, 21.0, 16.6)], 1.2, 0.8), rinde2)
    leib(fetzen(rr, 1.5, 6.0, 0.30, 17, lambda p: 33.0 + np.abs(p[..., 0]) * 0.18 - p[..., 1]), moos.mit(flecken=(flecken(3.2, 0.60, moos2, 5),)))
    leib(fetzen(rr, 1.0, 5.0, 0.60, 23, hinter(4.0)), moos)
    # die Ruine auf dem Rücken: ein Bogenrest und umgestürzte Quader
    quader = lambda p, n: np.where((np.abs(((p[..., 1] + 0.3) % 4.0) - 2.0) > 1.72) | (np.abs(((p[..., 0] + p[..., 2] + np.floor(p[..., 1] / 4.0) * 3.0) % 6.0) - 3.0) > 2.70), -2.6, 0)  # noqa: E731
    st = stein.mit(muster=quader, flecken=(flecken(3.0, 0.66, moos, 31, lambda p, n: n[..., 1] > -0.2),))
    leib(rau(gedreht(kasten((9.0, 44.5, -8.0), (2.6, 7.5, 2.6), 0.5), (9.0, 40, -8.0), x=-4, z=-5), 0.5, (2, 2, 2), 3), st)
    leib(rau(gedreht(kasten((9.0, 42.0, 3.0), (2.6, 4.4, 2.6), 0.5), (9.0, 40, 3.0), x=5, z=-6), 0.5, (2, 2, 2), 5), st)
    leib(rau(gedreht(kasten((9.8, 52.2, -5.4), (2.8, 1.6, 6.0), 0.4), (9.8, 52, -5.4), x=9, z=-5), 0.5, (2, 2, 2), 6), st)
    leib(brocken((3.0, 41.6, -14.4), (2.8, 2.0, 2.4), (14, 30, 8), 0.5, 7, 0.6), st)
    # der Baum
    zweig(leib, [(-5.0, 38.0, -5.0), (-6.4, 46.0, -6.0), (-5.0, 52.0, -7.4), (-6.0, 57.0, -7.0)], 2.6, rinde2, 1.0, ((1, (-6.0, 5.0, 2.0)), (2, (5.0, 4.0, -2.0))), None)
    for x, y, z, r, s in ((-6.0, 60.0, -7.0, 6.4, laub_), (-12.6, 54.4, -4.0, 5.0, laub_), (0.4, 58.0, -9.4, 4.8, laub2), (-8.6, 57.6, -12.0, 4.6, laub2), (-3.0, 63.4, -4.6, 4.0, laub2)):
        leib(rau(ei((x, y, z), (r, r * 0.78, r)), 1.5, (2.2, 2.2, 2.2), int(x * 3 + y)), s.mit(flecken=(flecken(1.6, 0.80, bluete_, int(y)),)))
    for x, y, z, r, h, n1, n2 in ((-13.6, 34.0, 4.0, 3.4, 3.0, 0, 40), (-14.6, 29.4, 0.0, 2.4, 2.2, -10, 56), (13.8, 33.6, 7.0, 3.0, 2.6, 10, -44), (12.0, 36.8, 10.0, 2.2, 2.2, 24, -26), (0.0, 34.0, -20.0, 3.0, 2.6, -56, 0), (4.6, 30.0, -20.4, 2.2, 2.0, -64, -10)):
        pilz(leib, x, y, z, r, h, hut, weiss, (n1, n2), weiss, stoff("#d8c49a", dunkel=0.28, hell=0.95), int(x + y))

    kopf = w.k("kopf", "leib", (0, 36, 13))
    blick = w.k("augen", "kopf", (0, 40.3, 25.2))
    sch = weich(3.0, kapsel((0, 34.0, 20.0), (0, 44.0, 19.0), 9.0, 9.4), ei((0, 35.6, 25.0), (8.6, 5.6, 6.6)))
    def bruch(p):
        w_ = np.arctan2(p[..., 2] - 19, p[..., 0])
        r = np.hypot(p[..., 0], p[..., 2] - 19)
        zack = rauschen(np.stack([np.cos(w_) * 3.4 + 9, np.sin(w_) * 3.4 + 9, np.zeros_like(w_)], -1), 1.0, 23)
        return (p[..., 1] - (45.0 + np.clip(r / 9.0, 0, 1.3) ** 2 * (0.6 + zack * 9.5))) * 0.72
    augen = [gedreht(ei((s * 4.6, 40.6, 28.6), (3.0, 1.9, 4.0)), (s * 4.6, 40.6, 28.6), z=s * 22) for s in (1, -1)]
    maul = weich(0.8, *[kapsel(a, b, 1.7) for a, b in (((-7.4, 31.4, 27.0), (-3.4, 34.2, 30.4)), ((-3.4, 34.2, 30.4), (3.4, 34.2, 30.4)), ((3.4, 34.2, 30.4), (7.4, 31.4, 27.0)))])
    kf = schnitt(rau(sch, 1.4, (2.6, 8.0, 2.6), 7), bruch)
    ringe = lambda p, n: np.sin(np.hypot(p[..., 0], p[..., 2] - 19) * 2.2 + rauschen(p, 4.0, 5) * 2.0) * 1.5  # noqa: E731
    kopf(ohne(kf, *augen, maul), rinde.mit(flecken=(wo(lambda p, n: np.minimum(np.minimum(augen[0](p), augen[1](p)), maul(p)) < 0.9, dunkel), wo(lambda p, n: (bruch(p) > -1.5) & (n[..., 1] > 0.05), kern.mit(muster=ringe)))))
    for s in (1, -1):
        blick(ei((s * 4.3, 40.3, 25.8), (2.1, 1.4, 1.6)), glut, wichtig=2)
        kopf(kapsel((s * 1.8, 42.8, 28.6), (s * 8.6, 45.0, 25.4), 1.6, 1.2), rinde2)

        # Geweih aus Ästen mit leuchtenden Samen
        zweig(kopf, [(s * 7.6, 45.0, 18.0), (s * 12.0, 50.0, 17.0), (s * 13.4, 56.0, 15.0), (s * 17.0, 60.0, 15.6)], 1.9, rinde2, 0.7,
              ((1, (s * 6.0, 2.4, 3.0)), (2, (s * -4.4, 5.0, 1.0)), (1, (s * 1.0, 1.4, 6.0))), laub2, 6, 1.7, 5 + s)
    for x in (-4.6, -1.7, 1.6, 4.4):
        kopf(zahn((x, 34.6, 30.4 - abs(x) * 0.2), (x * 1.04, 30.6, 30.8 - abs(x) * 0.2), 1.0), kern)
    kopf(fetzen(kf, 1.2, 5.0, 0.44, 37, ueber(39.0), hinter(24.0)), moos.mit(flecken=(flecken(3.0, 0.62, moos2, 8),)))

    kiefer = w.k("kiefer", "kopf", (0, 34, 15))
    kiefer(rau(weich(2.0, kapsel((-7.0, 30.6, 24.0), (0, 29.8, 29.4), 2.6), kapsel((0, 29.8, 29.4), (7.0, 30.6, 24.0), 2.6), ei((0, 30.0, 22.4), (6.8, 2.6, 6.0))), 0.9, (2, 3, 2), 9), rinde2)
    for x in (-3.2, 0.0, 3.2):
        kiefer(zahn((x, 31.4, 30.4 - abs(x) * 0.3), (x, 34.8, 30.8 - abs(x) * 0.3), 1.0), kern)
    for s in (1, -1):                                                              # Hauer, die aus dem Unterkiefer nach oben wachsen
        kiefer(strang([(s * 6.6, 30.4, 27.4), (s * 9.0, 32.0, 30.6), (s * 10.0, 36.0, 32.4), (s * 9.0, 40.6, 32.6)], 1.9, 0.5), kern)
    bart = w.k("bart", "kiefer", (0, 28.4, 26.0), schwingt=(0.07, 0.90, 1.0))
    for x, l in ((-5.0, 7.0), (-3.0, 10.0), (-1.0, 12.4), (1.2, 10.6), (3.2, 8.4), (5.2, 6.0)):
        bart(strang([(x, 29.0, 27.0 - abs(x) * 0.4), (x * 1.1, 25.0, 28.0 - abs(x) * 0.4), (x * 1.05, 29.0 - l, 27.4 - abs(x) * 0.4)], 0.9, 0.5), moos if int(l) % 2 else rinde2)
    for i, (x, z, l) in enumerate(((-17.0, 6.0, 9.0), (17.0, 2.0, 11.0), (12.0, -12.0, 8.0), (-12.6, -10.0, 10.0)), 1):     # Ranken mit Samenlampen
        r_ = w.k(f"ranke{i}", "leib", (x * 0.92, 32.0, z), schwingt=(0.06, 0.91, 1.0))
        r_(strang([(x * 0.92, 32.0, z), (x * 0.98, 28.0, z), (x * 0.97, 32.0 - l, z)], 0.75, 0.55), moos)
        r_(ei((x * 0.97, 32.0 - l - 1.6, z), (1.7, 2.1, 1.7)), lampe)

    for k, sx, vorn in (("vl", 1, 1), ("vr", -1, 1), ("hl", 1, 0), ("hr", -1, 0)):
        if vorn:
            hu, kn, fu, r1, r2, r3 = (sx * 11.0, 27.0, 7.0), (sx * 16.0, 14.0, 11.0), (sx * 16.6, 0.0, 13.0), 7.0, 5.4, 5.2
        else:
            hu, kn, fu, r1, r2, r3 = (sx * 10.0, 25.0, -11.0), (sx * 14.6, 13.0, -13.0), (sx * 15.0, 0.0, -14.6), 6.6, 5.0, 4.8
        o, u = bein(w, "leib", k, hu, kn, fu)
        o(rau(kapsel(hu, kn, r1, r2), 1.2, (2.4, 6.0, 2.4), 14 + sx + vorn * 3), rinde.mit(flecken=(saft(0.014, 74),)))
        o(fetzen(kapsel(hu, kn, r1, r2), 1.0, 4.0, 0.56, 5 + sx + vorn, ueber(14)), moos)
        k_ = [kapsel(kn, (fu[0], 4.0, fu[2]), r2, r3)]
        rz = 1 if vorn else -1
        for a in (-0.75, 0.1, 0.95):
            w_ = math.atan2(rz, sx * 0.9) + a
            k_.append(kapsel((fu[0], 2.6, fu[2]), (fu[0] + math.cos(w_) * 8.0, 0.9, fu[2] + math.sin(w_) * 8.0), 3.0, 1.0))
        uk = weich(1.8, *k_)
        u(rau(uk, 1.0, (2.2, 5.0, 2.2), 5 + sx * 2 + vorn), rinde.mit(flecken=(saft(0.014, 74),)))
        u(fetzen(uk, 0.9, 3.6, 0.58, 9 + sx + vorn, ueber(3.0)), moos)
    return w


def gewellt_ring(m, r, d):
    """Ein häutiger Ring (Manschette) mit welligem Saum."""
    m = _v(m)

    def f(p):
        q = p - m
        a = np.arctan2(q[..., 2], q[..., 0])
        rr = np.hypot(q[..., 0], q[..., 2])
        y = q[..., 1] + (rr - 2.4) * 0.55 + np.sin(a * 7) * 0.32
        return np.maximum(np.abs(y) - 0.32, np.maximum(rr - r - np.sin(a * 5) * 0.35, 1.6 - rr))
    return f


def main() -> None:
    import ansehen as schau
    namen = [n for n in sys.argv[3:]] or list(ARTEN)
    if sys.argv[1] == "schau":
        bilder, titel = [], []
        for n in namen:
            t = time.time()
            wesen = ARTEN[n][0]()
            nz = netz(wesen, wesen.info.get("fein", 0.5))
            print(n, len(nz.flaechen), "Vierecke", nz.textur.size, f"{time.time() - t:.1f}s", flush=True)
            for yaw in (28, 205):
                bilder.append(schau.portrait(nz, (560, 620), yaw=yaw, boden=schau.wiese()))
                titel.append(ARTEN[n][1])
        schau.bogen(bilder, 4 if len(bilder) > 2 else 2, sys.argv[2], titel)


if __name__ == "__main__":
    main()
