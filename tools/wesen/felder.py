"""
Was die Kriecher hinterlassen und werfen: elf Felder am Boden (Ranken, Stacheln, Eis …), der Wurzelgriff, Samen, Stachel, Kristallspeere, das Tangseil.
Jedes Stück eines Feldes ist ein Knochen und wächst für sich aus dem Boden.

    python3 felder.py schau AUS.jpg [NAME …]
"""
from __future__ import annotations

import math
import random
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from bewegung import Clip, kf, nach, sanft  # noqa: E402
from formen import (bogen, dicker, ei, fetzen, flecken, gedreht, kapsel, kasten, kristall, kugel, laub, ohne, pilz, rau, rauschen, rippen, schnitt, stachel, stoff, strang, streifen,  # noqa: E402
                    ueber, unter, vereint, vieleck, walze, weich, wo, zahn, zapfen)
from gestalt import Wesen  # noqa: E402
from kriecher import brocken  # noqa: E402

DINGE: dict[str, tuple] = {}
TAU = 2 * math.pi


def ding(name: str):
    def f(g):
        DINGE[name] = g
        return g
    return f


def plaetze(n: int, r0: float, r1: float, saat: int, abstand: float = 0.0):
    """Verstreute Plätze in einem Ring, nicht zu dicht beieinander."""
    rng = random.Random(saat)
    aus = []
    for i in range(4000):
        if len(aus) == n:
            break
        a, r = rng.uniform(0, TAU), math.sqrt(rng.uniform(r0 * r0, r1 * r1))
        p = (math.cos(a) * r, math.sin(a) * r)
        if all(math.hypot(p[0] - q[0], p[1] - q[1]) > abstand for q in aus):
            aus.append(p)
    return aus


def feld_clips(w, wiege=2.0, hoch=1.0, dreh=0.0, extra=None) -> list[Clip]:
    """Wachsen (von innen nach außen), stehen, vergehen."""
    teile = [b for b in w.reihe() if w.knochen[b].eltern is None]
    weg = {b: math.hypot(w.knochen[b].um[0], w.knochen[b].um[2]) for b in teile}
    weit = max(weg.values()) or 1.0

    def wachsen(h):
        for i, b in enumerate(teile):
            t0 = weg[b] / weit * 7.0
            k = kf(h.t, (t0, 0.0), (t0 + 5, 1.0, "r"), (16, 1.0))
            h.gross(b, max(0.001, k * (0.7 + 0.3 * k)), max(0.001, k), max(0.001, k * (0.7 + 0.3 * k)))
        if extra:
            extra(h, sanft(h.t / 14.0))
        h.glut = kf(h.t, (0, 1.6), (16, 1.0))

    def ruhe(h):
        for i, b in enumerate(teile):
            h.dreh(b, wiege * h.welle(0.3, i * 0.37), dreh * h.welle(0.1, i * 0.21), wiege * h.welle(0.25, i * 0.61))
        if extra:
            extra(h, 1.0)
        h.glut = 1 + 0.25 * h.welle(0.4)

    def vergehen(h):
        for i, b in enumerate(teile):
            t0 = (1 - weg[b] / weit) * 6.0
            k = kf(h.t, (t0, 1.0), (t0 + 13, 0.0, "e"))
            h.gross(b, max(0.001, 0.5 + 0.5 * k) if k > 0.01 else 0.001, max(0.001, k), max(0.001, 0.5 + 0.5 * k) if k > 0.01 else 0.001)
        if extra:
            extra(h, 1 - sanft(h.t / 18.0))
        h.glut = 1 - sanft(h.t / 18.0)
    return [Clip("wachsen", 16, False, wachsen), Clip("ruhe", 80, True, ruhe), Clip("vergehen", 20, False, vergehen)]


# ================================================================== die elf Felder (Umkreis rund drei Blöcke)

@ding("feld_wald")
def _():
    w = Wesen("feld_wald", weit=58, fein=1.0)
    ranke = stoff("#5a6b2e", dunkel=0.10, hell=0.80, korn=0.8, zelle=1.2, kuehl=140, muster=streifen((1.2, 1.2, 1.2), 1.2, 4))
    holz = stoff("#5f4429", dunkel=0.10, hell=0.80, korn=0.8, zelle=1.2, kuehl=20)
    dorn = stoff("#d9c08a", dunkel=0.28, hell=1.0, kuehl=40)
    blatt_ = stoff("#6f9a34", dunkel=0.2, hell=0.95, kuehl=140)
    glut = stoff("#ffa53a", dunkel=0.5, hell=1.0, eigen=1.0)
    rng = random.Random(3)
    for i, (x, z) in enumerate([(0.0, 0.0)] + plaetze(11, 12, 43, 5, 15)):
        b = w.k(f"r{i}", None, (x, 0, z))
        a = rng.uniform(0, TAU)
        l, h = rng.uniform(8, 13), rng.uniform(6, 11)
        d = (math.cos(a), math.sin(a))
        pts = [(x - d[0] * l, -1.5, z - d[1] * l), (x - d[0] * l * 0.55, h * 0.8, z - d[1] * l * 0.55 + 1.5), (x + d[0] * l * 0.2, h, z + d[1] * l * 0.2 - 1), (x + d[0] * l * 0.8, h * 0.5, z + d[1] * l * 0.8), (x + d[0] * l, -1.5, z + d[1] * l)]
        s = ranke if i % 3 else holz
        b(rau(strang(pts, 1.9, 1.3), 0.4, (1.6, 1.6, 1.6), i), s)
        for k in range(6):
            t = (k + 0.5) / 6 * 3.0 + 0.4
            j = int(t)
            p = tuple(pts[j][q] + (pts[j + 1][q] - pts[j][q]) * (t - j) for q in range(3))
            w_ = rng.uniform(0, TAU)
            b(stachel((p[0], p[1] + 0.6, p[2]), (math.cos(w_) * 0.7, rng.uniform(0.3, 1.0), math.sin(w_) * 0.7), 3.8, 0.7), dorn)
        if i % 2:
            laub(b, (pts[2][0], pts[2][1] + 1.6, pts[2][2]), 2.0, (20, rng.uniform(0, 360), 15), blatt_)
        if i % 3 == 0:
            b(kugel((pts[2][0] + 1.4, pts[2][1] + 1.7, pts[2][2] + 0.6), 1.3), glut)
    return w, feld_clips(w, 1.4)


@ding("feld_wueste")
def _():
    w = Wesen("feld_wueste", weit=58, fein=1.0)
    dorn = stoff("#efe2b6", dunkel=0.32, hell=1.0, kuehl=45)
    spitze = stoff("#b0713a", dunkel=0.2, hell=0.95, kuehl=20)
    gruen = stoff("#5f8f45", dunkel=0.14, hell=0.92, korn=0.8, zelle=1.2, kuehl=170)
    fleisch = stoff("#c9dc8a", dunkel=0.3, hell=1.0, kuehl=110)
    pink = stoff("#e8488a", dunkel=0.25, hell=1.0, kuehl=330)
    rng = random.Random(9)
    for i, (x, z) in enumerate(plaetze(22, 5, 44, 8, 10.5)):
        b = w.k(f"s{i}", None, (x, 0, z))
        if i % 5 == 2:                                                             # ein Stück Kaktus
            a = rng.uniform(0, 180)
            f = gedreht(rippen(kapsel((x - 3.6, 2.4, z), (x + 3.6, 2.4, z), 3.4), (x, 2.4, z), 8, 0.4), (x, 2.4, z), y=a, x=rng.uniform(-14, 14))
            b(f, gruen.mit(flecken=(wo(lambda p, n, x=x, z=z, a=a: ((p[..., 0] - x) * math.cos(math.radians(a)) - (p[..., 2] - z) * math.sin(math.radians(a))) > 4.6, fleisch),)))
            for k in range(7):
                q = rng.uniform(0, TAU)
                b(stachel((x + math.cos(q) * 3, 4.4, z + math.sin(q) * 3), (math.cos(q), 0.9, math.sin(q)), 3.2, 0.6), dorn)
            if i == 2:
                b(ei((x, 7.0, z), (2.4, 1.5, 2.4)), pink)
            continue
        for k in range(rng.choice((3, 4, 5))):
            q, n = rng.uniform(0, TAU), rng.uniform(0.1, 0.55)
            l = rng.uniform(6.0, 10.5)
            fuss = (x + math.cos(q) * 1.6, -0.8, z + math.sin(q) * 1.6)
            f = kapsel(fuss, (fuss[0] + math.cos(q) * n * l, l, fuss[2] + math.sin(q) * n * l), 0.95, 0.35)
            b(f, dorn.mit(flecken=(wo(lambda p, n, l=l: p[..., 1] > l * 0.72, spitze),)))
    return w, feld_clips(w, 0.5)


@ding("feld_schnee")
def _():
    w = Wesen("feld_schnee", weit=58, fein=1.0)
    eis = stoff("#7cc2e8", dunkel=0.26, hell=0.97, glanz=1.0, kuehl=235, muster=lambda p, n: np.where(np.abs(rauschen(p * np.array([1, 0, 1]), 6.0, 3) - 0.5) < 0.03, 3.0, 0) + (rauschen(p, 5.0, 8) - 0.5) * 2.6 - 1.4)
    dorn = stoff("#6fbfe8", dunkel=0.26, hell=1.0, glanz=1.0, kuehl=240, eigen=0.1)
    schnee = stoff("#f3f8fd", dunkel=0.5, hell=1.0, korn=0.6, zelle=1.2, kuehl=250)
    rng = random.Random(2)
    platten = [(0.0, 0.0, 15.0)] + [(x, z, rng.uniform(9, 13)) for x, z in plaetze(8, 20, 36, 4, 17)]
    for i, (x, z, r) in enumerate(platten):
        b = w.k(f"p{i}", None, (x, 0, z))
        ecken = [(math.cos(k / 9 * TAU) * r * rng.uniform(0.8, 1.12), math.sin(k / 9 * TAU) * r * rng.uniform(0.8, 1.12)) for k in range(9)]
        b(vieleck((x, 0.05 + 0.16 * (i % 3), z), ecken, 0.85), eis)
        for k in range(2):
            q, d = rng.uniform(0, TAU), rng.uniform(0.3, 0.8) * r
            b(ei((x + math.cos(q) * d, 0.8, z + math.sin(q) * d), (rng.uniform(2.4, 4.2), 1.0, rng.uniform(2.4, 4.2))), schnee)
    for i, (x, z) in enumerate(plaetze(13, 9, 43, 12, 12)):
        b = w.k(f"d{i}", None, (x, 0, z))
        a = math.atan2(z, x)
        b(kristall((x, -1.5, z), (math.cos(a) * 0.35, 1.0, math.sin(a) * 0.35), rng.uniform(10, 17), rng.uniform(1.7, 2.6), 6, 0.5), dorn)
        b(kristall((x + 2.4, -1.5, z + 1.0), (math.cos(a) * 0.7, 1.0, math.sin(a) * 0.7 + 0.2), rng.uniform(6, 9), 1.5, 6, 0.5), dorn)
    return w, feld_clips(w, 0.0)


@ding("feld_hoehle")
def _():
    w = Wesen("feld_hoehle", weit=58, fein=1.0)
    kappe = stoff("#2b5a6e", dunkel=0.12, hell=0.85, glanz=0.5, korn=0.9, zelle=1.2, kuehl=250)
    stiel = stoff("#cfc8da", dunkel=0.3, hell=1.0, kuehl=290)
    licht_ = stoff("#6ff5e8", dunkel=0.6, hell=1.0, eigen=1.0)
    lamelle = stoff("#38c8d0", dunkel=0.25, hell=1.0, eigen=0.7)
    faden = stoff("#8f88a0", dunkel=0.2, hell=0.9, kuehl=290)
    rng = random.Random(6)
    for i, (x, z) in enumerate([(2.0, -1.0)] + plaetze(18, 9, 43, 11, 10.5)):
        b = w.k(f"p{i}", None, (x, 0, z))
        r = rng.uniform(3.0, 6.2) if i else 7.5
        pilz(b, x, -0.6, z, r, r * rng.uniform(1.0, 1.7), kappe, stiel, (rng.uniform(-16, 16), rng.uniform(-16, 16)), licht_, lamelle, i)
        if i % 3 == 0:
            pilz(b, x + r * 0.9, -0.6, z + 1.5, r * 0.45, r * 0.7, kappe, stiel, (rng.uniform(-10, 25), -20), licht_, lamelle, i + 40)
        q = rng.uniform(0, TAU)
        b(strang([(x, 0.1, z), (x + math.cos(q) * 4, 0.5, z + math.sin(q) * 4), (x + math.cos(q + 0.5) * 9, 0.0, z + math.sin(q + 0.5) * 9)], 0.75, 0.35), faden)
    return w, feld_clips(w, 2.4)


@ding("feld_dschungel")
def _():
    w = Wesen("feld_dschungel", weit=58, fein=1.0)
    saft = stoff("#b8d42e", dunkel=0.22, hell=0.96, eigen=0.26, glanz=1.0, kuehl=110, muster=lambda p, n: (rauschen(p, 4.0, 3) - 0.5) * 4.4 - 0.6)
    schale_ = stoff("#ff8a24", dunkel=0.24, hell=1.0, korn=0.6, zelle=1.0, kuehl=0)
    innen = stoff("#ffe08a", dunkel=0.4, hell=1.0, kuehl=40)
    trieb = stoff("#4f9a34", dunkel=0.16, hell=0.95, kuehl=160)
    rot = stoff("#c4204a", dunkel=0.16, hell=0.96, glanz=0.6, kuehl=340)
    zahn_ = stoff("#f3eebb", dunkel=0.38, hell=1.0, kuehl=70)
    rng = random.Random(14)
    for i, (x, z) in enumerate([(0.0, 0.0)] + plaetze(9, 16, 38, 21, 16)):
        b = w.k(f"l{i}", None, (x, 0, z))
        r = 13.0 if i == 0 else rng.uniform(6.5, 10.5)
        f = weich(1.6, *[ei((x + math.cos(q) * r * 0.45, 0.1, z + math.sin(q) * r * 0.45), (r * rng.uniform(0.5, 0.75), 0.9, r * rng.uniform(0.5, 0.75))) for q in (0.3, 1.9, 3.4, 5.0)])
        b(f, saft)
    for i, (x, z) in enumerate(plaetze(8, 8, 42, 27, 14)):                          # Blasen, die aufsteigen und platzen
        b = w.k(f"b{i}", None, (x, 0, z))
        b(ei((x, 1.6, z), (2.2, 2.0, 2.2)), saft.mit(hell=1.2))
    for i, (x, z) in enumerate(plaetze(6, 12, 40, 33, 20)):
        b = w.k(f"k{i}", None, (x, 0, z))
        a = rng.uniform(0, 360)
        if i % 2:                                                                  # eine aufgeplatzte Kapsel
            f = gedreht(ohne(ei((x, 2.6, z), (4.4, 4.0, 4.4)), ei((x, 4.4, z), (3.4, 3.4, 3.4)), ueber(4.4)), (x, 2.6, z), y=a, z=24)
            b(f, schale_.mit(flecken=(wo(lambda p, n, x=x, z=z: np.linalg.norm(p - np.array([x, 4.4, z]), axis=-1) < 3.7, innen),)))
        else:                                                                      # eine kleine Schnappfalle
            b(strang([(x, -1, z), (x + 1, 4, z), (x, 7.4, z + 1)], 1.0, 0.8), trieb)
            for s in (1, -1):
                b(gedreht(schnitt(ei((x, 9.0, z + 1), (4.0, 2.6, 3.4)), lambda p, s=s: -s * (p[..., 1] - 9.0) + 0.6), (x, 9, z - 2), x=s * -24), trieb.mit(flecken=(wo(lambda p, n, s=s: n[..., 1] * -s > 0.5, rot),)))
                for q in (-2.6, -0.9, 0.9, 2.6):
                    b(zahn((x + q, 9.0 + s * 1.6, z + 4.2), (x + q, 9.0 - s * 1.2, z + 5.0), 0.6), zahn_)

    def blasen(h, k):
        for i in range(8):
            u = (h.t / h.dauer * 3 + i * 0.373) % 1.0 if h.schleife else 0.4
            g = math.sin(math.pi * min(1.0, u * 1.15)) if u < 0.87 else 0.0
            h.gross(f"b{i}", max(0.001, g * k))
            h.schieb(f"b{i}", 0, 1.6 * u, 0)
    return w, feld_clips(w, 1.6, extra=blasen)


@ding("feld_sumpf")
def _():
    w = Wesen("feld_sumpf", weit=58, fein=1.0)
    schlamm = stoff("#4a3f26", dunkel=0.08, hell=0.72, glanz=0.9, korn=0.6, zelle=1.4, kuehl=60, muster=lambda p, n: (rauschen(p, 5.0, 3) - 0.5) * 2.4)
    gas = stoff("#c9e04a", dunkel=0.36, hell=1.0, eigen=0.6, glanz=1.0)
    halm = stoff("#8ea24a", dunkel=0.2, hell=0.95, kuehl=120)
    rohr = stoff("#6b4526", dunkel=0.12, hell=0.8, korn=0.6, zelle=0.8)
    alge = stoff("#66703a", dunkel=0.14, hell=0.9, korn=1.0, zelle=1.2, kuehl=140)
    rng = random.Random(17)
    for i, (x, z) in enumerate([(0.0, 0.0)] + plaetze(10, 16, 38, 41, 15)):
        b = w.k(f"m{i}", None, (x, 0, z))
        r = 14.0 if i == 0 else rng.uniform(7, 11)
        b(weich(1.8, *[ei((x + math.cos(q) * r * 0.45, 0.0, z + math.sin(q) * r * 0.45), (r * rng.uniform(0.5, 0.8), 1.1, r * rng.uniform(0.5, 0.8))) for q in (0.6, 2.2, 3.9, 5.4)]), schlamm.mit(flecken=(flecken(4.0, 0.66, alge, 5 + i),)))
        if i % 3 == 1:
            for k in range(3):
                h = rng.uniform(8, 14)
                b(kapsel((x + k * 1.6 - 1.6, 0, z), (x + k * 2.2 - 2.2, h, z + k - 1), 0.6, 0.45), halm)
                b(kapsel((x + k * 2.2 - 2.2, h - 3.6, z + k - 1), (x + k * 2.2 - 2.2, h - 0.6, z + k - 1), 1.2), rohr)
    for i, (x, z) in enumerate(plaetze(11, 4, 42, 47, 11)):
        b = w.k(f"b{i}", None, (x, 0, z))
        r = rng.uniform(2.2, 4.0)
        b(ei((x, r * 0.7, z), (r, r * 0.95, r)), gas.mit(flecken=(wo(lambda p, n, x=x, z=z, r=r: p[..., 1] < r * 0.35, schlamm),)))

    def blasen(h, k):
        for i in range(11):
            u = (h.t / h.dauer * 2 + i * 0.291) % 1.0 if h.schleife else 0.5
            g = sanft(u * 1.6) * (1 + 0.1 * math.sin(u * 30)) if u < 0.9 else 0.0
            h.gross(f"b{i}", max(0.001, g * k))
    return w, feld_clips(w, 1.0, extra=blasen)


@ding("feld_kueste")
def _():
    w = Wesen("feld_kueste", weit=58, fein=1.0)
    wasser = stoff("#2f8fb4", dunkel=0.20, hell=0.92, glanz=1.0, kuehl=215, eigen=0.12, muster=lambda p, n: (rauschen(p, 5.0, 3) - 0.5) * 3 - 1.2)
    qualle = stoff("#f0a8e0", dunkel=0.32, hell=1.0, glanz=1.0, eigen=0.35, kuehl=300, muster=lambda p, n: (rauschen(p, 2.4, 5) - 0.5) * 3)
    kern = stoff("#ffe0ff", dunkel=0.6, hell=1.0, eigen=1.0)
    tang = stoff("#3f6b3a", dunkel=0.12, hell=0.88, glanz=0.5, kuehl=190)
    muschel = stoff("#e9d3b0", dunkel=0.3, hell=1.0, kuehl=30, muster=lambda p, n: np.cos(np.arctan2(p[..., 2], p[..., 0]) * 40) * 1.2)
    rng = random.Random(23)
    for i, (x, z) in enumerate([(0.0, 0.0)] + plaetze(9, 16, 37, 51, 16)):
        b = w.k(f"m{i}", None, (x, 0, z))
        r = 13.0 if i == 0 else rng.uniform(7, 10.5)
        b(weich(1.8, *[ei((x + math.cos(q) * r * 0.45, 0.0, z + math.sin(q) * r * 0.45), (r * rng.uniform(0.5, 0.8), 0.85, r * rng.uniform(0.5, 0.8))) for q in (0.2, 1.8, 3.6, 5.1)]), wasser)
        if i % 3 == 2:
            b(rippen(schnitt(ei((x + 2, 0.6, z), (3.4, 2.4, 3.0)), ueber(0.2)), (x + 2, 0, z - 2), 14, 0.4), muschel)
    for i, (x, z) in enumerate(plaetze(8, 6, 40, 57, 15)):
        b = w.k(f"q{i}", None, (x, 0, z))
        r = rng.uniform(3.4, 5.4)
        b(schnitt(rau(ei((x, 1.4, z), (r, r * 0.9, r)), 0.3, (1.6, 1.6, 1.6), i), ueber(0.4)), qualle)
        b(kugel((x, 1.4 + r * 0.62, z), 1.2), kern)
        for k in range(6):
            q = k / 6 * TAU + rng.uniform(-0.2, 0.2)
            l = rng.uniform(5, 9)
            b(strang([(x + math.cos(q) * r * 0.8, 1.0, z + math.sin(q) * r * 0.8), (x + math.cos(q + 0.2) * (r + l * 0.5), 1.1, z + math.sin(q + 0.2) * (r + l * 0.5)), (x + math.cos(q - 0.1) * (r + l), 0.3, z + math.sin(q - 0.1) * (r + l))], 0.8, 0.4), qualle.mit(hell=0.8))
    for i, (x, z) in enumerate(plaetze(5, 14, 40, 63, 16)):
        b = w.k(f"t{i}", None, (x, 0, z))
        for k in range(3):
            q = rng.uniform(0, TAU)
            b(strang([(x, -1, z), (x + math.cos(q) * 2, 6, z + math.sin(q) * 2), (x + math.cos(q) * 5, 10 + k * 2, z + math.sin(q) * 5)], 1.0, 0.5), tang)

    def zucken(h, k):
        for i in range(8):
            g = 1 + 0.09 * h.welle(0.8, i * 0.27)
            h.gross(f"q{i}", g, 2 - g, g)
    return w, feld_clips(w, 1.4, extra=zucken)


@ding("feld_berg")
def _():
    w = Wesen("feld_berg", weit=58, fein=1.0)
    fels = stoff("#8a8884", dunkel=0.14, hell=0.95, korn=0.9, zelle=1.2, kuehl=260, bunt_dunkel=1.5)
    fels2 = stoff("#6c6f76", dunkel=0.12, hell=0.88, korn=0.9, zelle=1.4, kuehl=260, bunt_dunkel=1.5)
    glut = stoff("#ff8a2c", dunkel=0.4, hell=1.0, eigen=0.9)
    staub = stoff("#a8a294", dunkel=0.3, hell=0.95, korn=1.2, zelle=1.2, kuehl=40)
    rng = random.Random(29)
    for i, (x, z) in enumerate([(1.0, 2.0)] + plaetze(21, 9, 44, 61, 9.5)):
        b = w.k(f"f{i}", None, (x, 0, z))
        r = 7.5 if i == 0 else rng.uniform(1.8, 5.4)
        s = (fels, fels2)[i % 2]
        b(brocken((x, r * 0.55, z), (r, r * rng.uniform(0.6, 0.95), r * rng.uniform(0.75, 1.1)), (rng.uniform(-24, 24), rng.uniform(0, 90), rng.uniform(-24, 24)), 0.6, i, r * 0.28),
          s.mit(flecken=(wo(lambda p, n: np.abs(rauschen(p, 5.0, 77) - 0.5) < 0.02, glut),)))
        for k in range(3):
            q, d = rng.uniform(0, TAU), r + rng.uniform(1.0, 3.6)
            b(brocken((x + math.cos(q) * d, 0.5, z + math.sin(q) * d), (rng.uniform(0.7, 1.4),) * 3, (30, 20, 10), 0.2, i + k, 0.3), s.mit(hell=0.6))
        if i % 4 == 0:
            b(ei((x, 0.0, z), (r + 5, 0.8, r + 4)), staub)
    return w, feld_clips(w, 0.0)


@ding("feld_tiefe")
def _():
    w = Wesen("feld_tiefe", weit=58, fein=1.0)
    def kr(farbe, eigen):
        return stoff(farbe, dunkel=0.24, hell=1.0, glanz=1.0, eigen=eigen, kuehl=285, muster=lambda p, n: n[..., 0] * 1.5 + n[..., 1] * 1.2 + (rauschen(p, 2.0, 5) - 0.5))
    arten = (kr("#38c4e8", 0.42), kr("#5af0d8", 0.5), kr("#a86af0", 0.42))
    schiefer = stoff("#3e4150", dunkel=0.07, hell=0.78, korn=0.8, zelle=1.2, kuehl=275)
    rng = random.Random(31)
    for i, (x, z) in enumerate([(0.0, 0.0)] + plaetze(17, 9, 43, 71, 11)):
        b = w.k(f"k{i}", None, (x, 0, z))
        a = math.atan2(z, x) if i else 0
        n = 5 if i == 0 else rng.choice((2, 3, 4))
        for k in range(n):
            q = a + rng.uniform(-1.2, 1.2) if i else k / n * TAU
            neig = rng.uniform(0.1, 0.65)
            l = rng.uniform(9, 19) * (1.25 if i == 0 else 1.0) * (1.0 if k == 0 else 0.7)
            b(kristall((x + math.cos(q) * 1.6 * k * 0.6, -1.5, z + math.sin(q) * 1.6 * k * 0.6), (math.cos(q) * neig, 1.0, math.sin(q) * neig), l, rng.uniform(1.6, 2.6), 6, 0.45), arten[(i + k) % 3])
        b(brocken((x, 0.2, z), (3.6, 1.2, 3.2), (6, 20 * i, 4), 0.5, i, 0.6), schiefer)
    return w, feld_clips(w, 0.0)


@ding("feld_glut")
def _():
    w = Wesen("feld_glut", weit=58, fein=1.0)
    kruste = stoff("#3a2c2c", dunkel=0.05, hell=0.70, korn=1.0, zelle=1.2, kuehl=330)
    lava = stoff("#ff8420", dunkel=0.5, hell=1.0, eigen=1.0, muster=lambda p, n: (rauschen(p, 3.0, 8) - 0.45) * 7.5)
    flamme = stoff("#ff9a24", dunkel=0.5, hell=1.0, eigen=1.0, muster=lambda p, n: (p[..., 1] - 5.0) * -0.6 + (rauschen(p, 2.0, 3) - 0.5) * 2)
    rng = random.Random(37)
    for i, (x, z) in enumerate([(0.0, 0.0)] + plaetze(9, 16, 38, 81, 16)):
        b = w.k(f"p{i}", None, (x, 0, z))
        r = 14.0 if i == 0 else rng.uniform(7, 11)
        grund = weich(1.8, *[ei((x + math.cos(q) * r * 0.45, -0.1, z + math.sin(q) * r * 0.45), (r * rng.uniform(0.5, 0.8), 1.0, r * rng.uniform(0.5, 0.8))) for q in (0.4, 2.0, 3.7, 5.3)])
        b(grund, lava)
        def scholle(p, f=grund, s=i):
            fuge = np.abs(rauschen(p * np.array([1, 0.2, 1]), 5.4, 90 + s) - 0.5)
            return np.maximum(f(p) - 0.75, (0.075 - fuge) * 12.0)
        b(scholle, kruste)
    for i, (x, z) in enumerate(plaetze(13, 4, 41, 87, 10)):
        b = w.k(f"f{i}", None, (x, 0, z))
        h = rng.uniform(6, 12)
        b(ei((x, h * 0.24, z), (2.5, h * 0.34, 2.3)), flamme)
        b(strang([(x, h * 0.3, z), (x + 0.8, h * 0.7, z - 0.6), (x + 0.1, h, z - 0.2)], 1.5, 0.45), flamme)

    def flackern(h, k):
        for i in range(13):
            s = 1 + 0.26 * h.welle(2.6 + (i % 4) * 0.5, i * 0.31) + 0.16 * h.welle(4.7, i * 0.17)
            h.gross(f"f{i}", 1.0, max(0.05, s), 1.0)
            h.dreh(f"f{i}", 7 * h.welle(1.7, i * 0.4), 0, 9 * h.welle(1.3, i * 0.23))
    return w, feld_clips(w, 0.0, extra=flackern)


@ding("feld_leere")
def _():
    w = Wesen("feld_leere", weit=58, fein=1.0)
    nacht = stoff("#1a0f2e", dunkel=0.03, hell=0.4, kuehl=300, muster=lambda p, n: (rauschen(p, 4.0, 6) - 0.5) * 3)
    sterne = stoff("#e0b0ff", dunkel=0.5, hell=1.0, eigen=1.0)
    rand_ = stoff("#a040f0", dunkel=0.3, hell=1.0, eigen=0.9, muster=lambda p, n: (rauschen(p, 3.0, 9) - 0.5) * 4)
    stein = stoff("#dfe0a0", dunkel=0.2, hell=1.0, korn=1.0, zelle=1.2, kuehl=80)
    rng = random.Random(41)
    b = w.k("riss", None, (0, 0, 0))
    def loch(k):
        def f(p):
            a = np.arctan2(p[..., 2], p[..., 0])
            r = np.hypot(p[..., 0], p[..., 2])
            zack = 1 + 0.18 * np.sin(a * 5 + r * 0.06) + 0.10 * np.sin(a * 11 + 1.3)
            return np.maximum((r - k * zack) * 0.7, np.abs(p[..., 1] - 0.1) - 0.8)
        return f
    b(loch(31.0), nacht.mit(flecken=(wo(lambda p, n: loch(27.5)(p * np.array([1, 0, 1])) > 0, rand_), flecken(2.0, 0.80, sterne, 4),
                                     wo(lambda p, n: np.abs(((np.arctan2(p[..., 2], p[..., 0]) + np.hypot(p[..., 0], p[..., 2]) * 0.16) % (TAU / 3)) - 0.6) < 0.10, rand_.mit(hell=-2)))))
    ort = plaetze(13, 14, 43, 91, 12)
    hoehen = [rng.uniform(5, 17) for _ in ort]
    for i, ((x, z), y) in enumerate(zip(ort, hoehen)):
        b = w.k(f"s{i}", None, (x, y, z))
        r = rng.uniform(1.8, 4.0)
        b(brocken((x, y, z), (r, r * 0.8, r), (rng.uniform(0, 90),) * 3, 0.5, i, r * 0.3), stein)
        if i % 3 == 0:
            b(kugel((x + r, y + 0.6, z), 1.0), sterne)

    def kreisen(h, k):
        h.dreh("riss", 0, 0, 0)
        for i, ((x, z), y) in enumerate(zip(ort, hoehen)):
            u = h.t / h.dauer * TAU if h.schleife else h.t / 80 * TAU
            a = u * (1 if i % 2 else 2) + i
            h.schieb(f"s{i}", math.cos(a) * 3.0, math.sin(a * 1.0 + i) * 2.4, math.sin(a) * 3.0)
            h.dreh(f"s{i}", 0, math.degrees(a), 12 * math.sin(a))
    return w, feld_clips(w, 0.0, extra=kreisen)


# ================================================================== Geworfenes und Hervorbrechendes

@ding("wurzelgriff")
def _():
    """Wurzeln, die aus dem Boden schnellen und sich um die Beine schließen."""
    w = Wesen("wurzelgriff", weit=30, fein=0.5)
    rinde = stoff("#6a4c30", dunkel=0.09, hell=0.82, kuehl=300, korn=0.8, zelle=0.9, muster=streifen((0.9, 3.0, 0.9), 1.6))
    glut = stoff("#ffb03a", dunkel=0.5, hell=1.0, eigen=1.0)
    moos = stoff("#6d8f34", dunkel=0.17, hell=0.9, korn=1.2, zelle=0.6, kuehl=150)
    erde = stoff("#5a4330", dunkel=0.12, hell=0.8, korn=1.3, zelle=0.7, kuehl=20)
    rng = random.Random(2)
    huegel = w.k("huegel", None, (0, 0, 0))
    huegel(rau(schnitt(weich(2.0, ei((0, -1.0, 0), (9.5, 3.6, 9.0)), ei((3, -0.4, 2), (5, 3.4, 5))), ueber(-0.5)), 0.7, (1.6, 1.2, 1.6), 5), erde)
    for i in range(6):
        a = i / 6 * TAU + 0.3
        c, s = math.cos(a), math.sin(a)
        r = 7.6
        u = w.k(f"u{i}", None, (c * r, 0, s * r))
        o = w.k(f"o{i}", f"u{i}", (c * (r + 0.9), 6.4, s * (r + 0.9)))
        u(rau(strang([(c * (r - 0.8), -4, s * (r - 0.8)), (c * r, 0, s * r), (c * (r + 1.3), 3.6, s * (r + 1.3)), (c * (r + 0.9), 6.6, s * (r + 0.9))], 1.9, 1.3), 0.3, (0.9, 1.6, 0.9), i), rinde)
        u(fetzen(kapsel((c * r, 0, s * r), (c * (r + 1.2), 3.4, s * (r + 1.2)), 1.7), 0.5, 1.8, 0.55, i), moos)
        o(rau(strang([(c * (r + 0.9), 6.2, s * (r + 0.9)), (c * (r - 0.6), 9.6, s * (r - 0.6)), (c * (r - 3.6), 11.6, s * (r - 3.6)), (c * (r - 5.6) - s * 1.6, 10.6, s * (r - 5.6) + c * 1.6)], 1.35, 0.45), 0.25, (0.8, 1.2, 0.8), i + 9), rinde)
        for k in range(3):
            t = 0.25 + k * 0.28
            p = (c * (r + 0.9 - 3.6 * t), 6.6 + 5 * t, s * (r + 0.9 - 3.6 * t))
            o(stachel(p, (-c * 0.4 + rng.uniform(-0.4, 0.4), 0.9, -s * 0.4), 1.7, 0.42), rinde.mit(hell=1.4))
        if i % 2 == 0:
            o(kugel((c * (r - 0.4), 9.9, s * (r - 0.4)), 0.8), glut)

    def stelle(h, hoch, zu, zitt=0.0):
        """{@code hoch}: wie weit sie draußen sind, {@code zu}: wie fest sie greifen."""
        h.gross("huegel", 0.6 + 0.4 * min(1, hoch * 3 + 0.4), max(0.001, min(1.0, hoch * 3 + 0.2)), 0.6 + 0.4 * min(1, hoch * 3 + 0.4))
        for i in range(6):
            a = i / 6 * TAU + 0.3
            z = zitt * math.sin(h.t * 2.7 + i * 1.9)
            h.schieb(f"u{i}", 0, -13.0 * (1 - hoch), 0)
            n = -22 * (1 - zu) + 14 * zu + z * 5                                    # nach innen geneigt
            h.dreh(f"u{i}", -math.sin(a) * n, 0, math.cos(a) * n)
            m = -34 * (1 - zu) + 30 * zu + z * 6
            h.dreh(f"o{i}", -math.sin(a) * m, 0, math.cos(a) * m)

    def warnen(h):
        stelle(h, 0.12 + 0.05 * math.sin(h.t * 2.1), 0.0)
        h.schieb("huegel", 0.4 * math.sin(h.t * 3.7), 0, 0.4 * math.sin(h.t * 4.9))
        h.glut = 0.6

    def packen(h):
        stelle(h, kf(h.t, (0, 0.12), (4, 1.12, "a"), (7, 1.0)), kf(h.t, (0, 0.0), (3, 0.0), (7, 1.15, "e"), (10, 1.0)))
        h.glut = 1.8

    def halten(h):
        stelle(h, 1.0, 1.0, 0.25)
        for i in range(6):
            h.dreh(f"o{i}", 0, 3 * h.welle(0.6, i * 0.3), 0)
        h.glut = 1.2 + 0.4 * h.welle(0.8)

    def los(h):
        k = kf(h.t, (0, 0.0), (10, 1.0, "e"))
        stelle(h, 1 - k, 1 - kf(h.t, (0, 0.0), (5, 1.0)))
        h.glut = 1 - k
        h.gross("huegel", 1, max(0.001, 1 - k), 1)
    return w, [Clip("warnen", 40, True, warnen), Clip("packen", 10, False, packen), Clip("halten", 40, True, halten), Clip("los", 10, False, los)]


@ding("samen")
def _():
    """Ein Sprengsamen: Er liegt in der Flugbahn, dreht sich und glüht immer heller."""
    w = Wesen("samen", weit=12, fein=0.5)
    schale_ = stoff("#ff8a24", dunkel=0.24, hell=1.0, korn=0.8, zelle=0.7, kuehl=0, glanz=0.5)
    glut = stoff("#fff0a0", dunkel=0.6, hell=1.0, eigen=1.0)
    gruen = stoff("#4f9a34", dunkel=0.16, hell=0.95, kuehl=160)
    dorn = stoff("#7a3a18", dunkel=0.2, hell=0.9, kuehl=10)
    b = w.k("kern", None, (0, 4, 0))
    b(rippen(ei((0, 4, 0), (3.6, 4.2, 3.6)), (0, 4, 0), 7, 0.5), schale_.mit(flecken=(wo(lambda p, n: np.abs(rauschen(p, 2.6, 5) - 0.5) < 0.05, glut),)))
    b(kapsel((0, 7.8, 0), (0.6, 10.2, 0.2), 0.7, 0.35), gruen)
    for i in range(5):
        a = i / 5 * TAU
        laub(b, (math.cos(a) * 1.8, 8.4, math.sin(a) * 1.8), 1.1, (50 * math.sin(a), 90 - math.degrees(a), 0), gruen)
        b(stachel((math.cos(a) * 3.2, 4, math.sin(a) * 3.2), (math.cos(a), 0.1, math.sin(a)), 1.4, 0.4), dorn)

    def fliegt(h):
        h.dreh("kern", 360 * h.t / h.dauer, 0, 14)

    def brennt(h):
        g = 1 + 0.16 * abs(math.sin(h.t * 0.9)) * (h.t / h.dauer)
        h.gross("kern", g + 0.2 * h.t / h.dauer)
        h.glut = 1 + 1.5 * abs(math.sin(h.t * 0.9))
    return w, [Clip("ruhe", 12, True, fliegt), Clip("brennt", 16, False, brennt)]


@ding("stachel")
def _():
    w = Wesen("stachel", weit=12, fein=0.5)
    dorn = stoff("#efe2b6", dunkel=0.32, hell=1.0, kuehl=45)
    spitze = stoff("#b0713a", dunkel=0.2, hell=0.95, kuehl=20)
    b = w.k("stachel", None, (0, 0, 0))
    b(kapsel((0, 0, -6.0), (0, 0, 6.0), 0.9, 0.3), dorn.mit(flecken=(wo(lambda p, n: p[..., 2] > 2.6, spitze),)))
    for i in range(3):
        a = i / 3 * TAU
        b(stachel((math.cos(a) * 0.5, math.sin(a) * 0.5, -4.0), (math.cos(a) * 0.7, math.sin(a) * 0.7, -0.8), 1.8, 0.36), dorn)
    return w, [Clip("ruhe", 20, True, lambda h: h.dreh("stachel", 0, 0, 360 * h.t / 20))]


@ding("kristallspeer")
def _():
    """Ein Bündel Kristallspeere, das aus dem Boden schießt."""
    w = Wesen("kristallspeer", weit=40, fein=0.5)
    def kr(farbe, eigen):
        return stoff(farbe, dunkel=0.24, hell=1.0, glanz=1.0, eigen=eigen, kuehl=285, muster=lambda p, n: n[..., 0] * 1.5 + n[..., 1] * 1.2 + (rauschen(p, 1.4, 5) - 0.5))
    arten = (kr("#5af0d8", 0.5), kr("#38c4e8", 0.45), kr("#a86af0", 0.45))
    schiefer = stoff("#3e4150", dunkel=0.07, hell=0.78, korn=0.8, zelle=0.8, kuehl=275)
    rng = random.Random(4)
    for i, (x, z, l, r, nx, nz) in enumerate(((0, 0, 33, 3.0, 0.02, 0.10), (4.2, 1.6, 23, 2.2, 0.28, 0.12), (-3.8, 2.2, 25, 2.3, -0.24, 0.16), (1.0, -4.2, 20, 2.0, 0.06, -0.30), (-2.6, -3.2, 15, 1.7, -0.36, -0.22), (5.0, -3.0, 13, 1.6, 0.46, -0.24))):
        b = w.k(f"k{i}", None, (x, 0, z))
        b(kristall((x, -3.0, z), (nx, 1.0, nz), l, r, 6, 0.42), arten[i % 3])
    f = w.k("fuss", None, (0, 0, 0))
    for i in range(7):
        a = i / 7 * TAU
        f(brocken((math.cos(a) * 6.4, 0.4, math.sin(a) * 6.4), (rng.uniform(1.4, 2.6),) * 3, (rng.uniform(-30, 30), rng.uniform(0, 90), rng.uniform(-30, 30)), 0.4, i, 0.5), schiefer)

    def stelle(h, k, fuss=1.0):
        for i in range(6):
            t0 = i * 0.5
            u = k(max(0.0, h.t - t0))
            h.gross(f"k{i}", max(0.001, 0.6 + 0.4 * min(1, u)) if u > 0.01 else 0.001, max(0.001, u), max(0.001, 0.6 + 0.4 * min(1, u)) if u > 0.01 else 0.001)
        h.gross("fuss", max(0.001, fuss))

    def warnen(h):
        stelle(h, lambda t: 0.0, 0.8 + 0.1 * math.sin(h.t * 2.3))
        h.schieb("fuss", 0.3 * math.sin(h.t * 3.1), 0, 0.3 * math.sin(h.t * 4.3))

    def hoch(h):
        stelle(h, lambda t: kf(t, (0, 0.0), (3, 1.14, "a"), (6, 1.0)))
        h.glut = kf(h.t, (0, 2.0), (8, 1.0))

    def weg(h):
        stelle(h, lambda t: kf(t, (0, 1.0), (9, 0.0, "e")), 1 - sanft(h.t / 12.0))
        h.glut = 1 - sanft(h.t / 12.0)
    return w, [Clip("warnen", 40, True, warnen), Clip("hoch", 9, False, hoch), Clip("ruhe", 40, True, lambda h: stelle(h, lambda t: 1.0)), Clip("weg", 12, False, weg)]


@ding("gaswolke")
def _():
    """Die Blasen im Faulgas: Sie kreisen in der Wolke (die zeichnet das Spiel durchsichtig darum herum) – bis sie zünden."""
    w = Wesen("gaswolke", weit=40, fein=0.5)
    gas = stoff("#b9d23e", dunkel=0.30, hell=1.0, eigen=0.5, glanz=0.8, kuehl=95, muster=lambda p, n: (rauschen(p, 3.0, 9) - 0.5) * 3.4)
    hell = stoff("#f2f59a", dunkel=0.6, hell=1.0, eigen=0.8, glanz=1.0)
    rng = random.Random(23)
    mitte = (0.0, 14.4, 0.0)
    baelle = []
    for i in range(17):                                                                # gleichmäßig auf einer Kugel
        u = (i + 0.5) / 17
        phi = i * 2.39996
        y = 1 - 2 * u
        r = math.sqrt(max(0.0, 1 - y * y))
        weit = rng.uniform(5.0, 15.0)
        gr = rng.choice((0.7, 0.9, 1.1, 1.4, 1.9))
        p = (mitte[0] + math.cos(phi) * r * weit, mitte[1] + y * weit * 0.72, mitte[2] + math.sin(phi) * r * weit)
        baelle.append((p, gr, weit))
    w.k("kern", None, mitte)
    for i, (p, gr, weit) in enumerate(baelle):
        b = w.k(f"g{i}", "kern", p)
        b(kugel(p, gr), gas.mit(flecken=(wo(lambda q, n, p=p, gr=gr: np.linalg.norm(q - (np.array(p) + np.array([-0.42, 0.62, 0.42]) * gr), axis=-1) < gr * 0.55, hell),)))

    def stelle(h, k, schneller=1.0):
        h.dreh("kern", 0, 360 * h.t / 40.0 * schneller if h.schleife else 9.0 * h.t, 0)
        for i, (p, gr, weit) in enumerate(baelle):
            s = max(0.001, k(i))
            h.gross(f"g{i}", s)
            z = math.sin(TAU * h.t / 40.0 + i * 1.7)
            h.schieb(f"g{i}", (mitte[0] - p[0]) * 0.10 * z, 1.4 * math.sin(TAU * h.t / 40.0 * 2 + i * 2.3), (mitte[2] - p[2]) * 0.10 * z)

    def wachsen(h):
        stelle(h, lambda i: kf(h.t, (i * 0.35, 0.0), (i * 0.35 + 5, 1.12, "a"), (12, 1.0)))

    def ruhe(h):
        stelle(h, lambda i: 1.0 + 0.12 * math.sin(TAU * h.t / 40.0 * 2 + i * 1.1))

    def zuenden(h):
        stelle(h, lambda i: kf(h.t, (0, 1.0), (2 + i % 3, 1.75, "a"), (5.5 + i % 3, 0.0, "e")))
        h.glut = kf(h.t, (0, 2.0), (2, 4.0), (8, 0.0))
    return w, [Clip("wachsen", 12, False, wachsen), Clip("ruhe", 40, True, ruhe), Clip("zuenden", 9, False, zuenden)]


@ding("tang")
def _():
    """Ein Glied des Tangseils (acht Bildpunkte lang, es zeigt nach vorn) und die Greifkralle an seinem Ende."""
    w = Wesen("tang", weit=14, fein=0.5)
    tang = stoff("#5f7a34", dunkel=0.12, hell=0.9, glanz=0.5, korn=0.6, zelle=0.8, kuehl=170, muster=streifen((1.0, 1.0, 3.0), 1.4, 6))
    blatt_ = stoff("#3f6b3a", dunkel=0.12, hell=0.88, glanz=0.5, kuehl=190)
    kralle = stoff("#d9643a", dunkel=0.18, hell=0.96, glanz=0.6, kuehl=350)
    glied = w.k("glied", None, (0, 0, 0))
    glied(rau(kapsel((0, 0, -0.4), (0, 0, 8.4), 1.15), 0.25, (0.8, 0.8, 2.0), 3), tang)
    glied(rau(strang([(0.9, 0.2, 0), (-0.7, 0.9, 2.8), (-0.6, -0.8, 5.6), (0.9, 0.1, 8.0)], 0.55), 0.15, (0.8, 0.8, 0.8), 5), blatt_)
    laub(glied, (1.5, 0.3, 4.2), 1.2, (0, 60, -20), blatt_)
    ende = w.k("kralle", None, (0, 0, 0))
    ende(ei((0, 0, 1.0), (1.8, 1.8, 2.2)), tang)
    for i in range(4):
        a = i / 4 * TAU + 0.4
        c, s = math.cos(a), math.sin(a)
        ende(strang([(c * 0.8, s * 0.8, 1.4), (c * 3.4, s * 3.4, 3.4), (c * 3.2, s * 3.2, 6.4), (c * 1.2, s * 1.2, 8.2)], 1.0, 0.35), kralle)
    return w, [Clip("ruhe", 20, True, lambda h: None)]


def main() -> None:
    from ansehen import bogen as blatt, portrait, wiese
    from gestalt import netz
    aus, was = sys.argv[2], sys.argv[3:] or list(DINGE)
    bilder, namen, wi = [], [], wiese()
    for n in was:
        w, cl = DINGE[n]()
        nz = netz(w, w.info["fein"])
        print(n, len(nz.flaechen), "Vierecke", nz.textur.size, flush=True)
        c = {k.name: k for k in cl}
        feld = n.startswith("feld")
        for name, t in ((("wachsen", 5), ("ruhe", 7)) if feld else ((cl[0].name, 2), (cl[min(1, len(cl) - 1)].name, 6), (cl[-2].name if len(cl) > 2 else cl[0].name, 5))):
            h = c[name].haltung(w, t)
            hoch = 34 if feld else 16 if n in ("samen", "stachel", "tang") else 30
            bilder.append(portrait(nz, (420, 340), 28, 26 if feld else 14, h.pose(), hoehe=hoch, dist=7.0 if feld else hoch / 16 * 1.9 + 1.2, boden=wi, glut=h.glut, ss=1))
            namen.append(f"{n} {name}@{t}")
    blatt(bilder, 4, aus, namen)


if __name__ == "__main__":
    main()
