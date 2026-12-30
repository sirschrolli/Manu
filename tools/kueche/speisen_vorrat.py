"""Zutaten, Feldfrüchte, Vorräte, Getränke und die einfachen Speisen der Mod."""
from __future__ import annotations

import math
import random

import numpy as np

from speisen import *  # noqa: F401,F403
from speisen import _v
from speisen_oberwelt import (BRATENSOSSE, FORELLE, FORELLE_BAUCH, GOLDBRAUN, HELL_FISCH, HONIG, KLARE_BRUEHE, MINZE, PFANNKUCHEN, PREISEL, RAHMSUPPE, SALZ, SAUERKRAUT, SCHWARZ,
                              ZUCKER, garnitur, knoblauch, maki, mandel)
from speisen_welten import *  # noqa: F401,F403
from speisen_welten import (BLUETE_W, CHORUS, CHORUS_INNEN, DAEMMERBROT, DAEMMERKRUME, ENDERPILZ, FEENBEERE, FEIGE, FEIGE_INNEN, GLIMMBIRNE, GLUTSCHOTE, KARMESIN, KNOLLE, KRABBE, KRABBENFLEISCH, LAUCH,
                            MEERSALAT, MONDKUERBIS, PERLE, PERLZWIEBEL, PFLAUME, SCHWEBE, SEELE, STERNFRUCHT, WIRR, WIRRWURZ, ZUCKERPILZ, BOHNEN, bohne, chili, feige, glimmbirne, herz, knolle, kuerbis,
                            pflaume, sterne, sternanis, sternscheibe)
from tafel import speise

LEINEN = stoff("#d8c8a4", dunkel=0.28, hell=1.0, korn=0.5, zelle=0.45, kuehl=30)
BAND = stoff("#a8743c", dunkel=0.18, hell=0.9, kuehl=20)
MEHL = stoff("#f8f2e6", dunkel=0.5, hell=1.0, korn=0.6, zelle=0.6, kuehl=50)
ROH = stoff("#c8424a", dunkel=0.17, hell=0.96, glanz=0.5, korn=0.5, zelle=0.8, kuehl=345)
ROHFETT = stoff("#f6dfd0", dunkel=0.4, hell=1.0, glanz=0.4, kuehl=10)
RAUCH = stoff("#7a3424", dunkel=0.11, hell=0.86, glanz=0.5, korn=0.6, zelle=0.8, kuehl=355)
WACHS = stoff("#b3222a", dunkel=0.14, hell=0.94, glanz=0.8, kuehl=350)
ETIKETT = stoff("#e6d3a4", dunkel=0.3, hell=1.0, korn=0.4, kuehl=30)
GETREIDE = stoff("#dcb04a", dunkel=0.24, hell=1.0, glanz=0.2, kuehl=25)


def beutel(sz, inhalt, m=M, r=4.4, h=6.0, offen=True, s=LEINEN, band_=BAND):
    """Ein Leinensäckchen, oben offen mit Inhalt."""
    x, y, z = m
    sz.gefaess = (x, z, r)
    if offen:
        f = weich(0.7, ei((x, y + h * 0.42, z), (r, h * 0.46, r * 0.92)), walze((x, y + h * 0.78, z), r * 0.72, h * 0.16, 0.4))
        kr = gewellt(ring((x, y + h * 0.96, z), r * 0.78, 0.62, 1.0), (x, 0, z), 0.3, 9)
        sz(schnitt(f, halbraum((x, y, z), (0, -1, 0))), s.mit(muster=lambda p, n: np.sin(np.arctan2(p[..., 2] - z, p[..., 0] - x) * 9 + p[..., 1]) * 0.7))
        sz(kr, s.mit(hell=0.8))
        sz(huckelig(ei((x, y + h * 0.95, z), (r * 0.76, h * 0.22, r * 0.76)), 0.16, 0.6), inhalt)
    else:
        f = weich(0.7, ei((x, y + h * 0.42, z), (r, h * 0.46, r * 0.92)), walze((x, y + h * 0.86, z), r * 0.36, h * 0.12, 0.2), gewellt(ei((x, y + h * 1.08, z), (r * 0.66, h * 0.14, r * 0.66)), (x, 0, z), 0.3, 7))
        sz(schnitt(f, halbraum((x, y, z), (0, -1, 0))), s.mit(muster=lambda p, n: np.sin(np.arctan2(p[..., 2] - z, p[..., 0] - x) * 9 + p[..., 1]) * 0.7))
        sz(ring((x, y + h * 0.88, z), r * 0.4, 0.42), band_)


def aehre(sz, a, b, s=GETREIDE, koerner=7, grannen=True, r=0.42):
    """Eine Ähre auf ihrem Halm von a nach b."""
    a, b = _v(a), _v(b)
    d = b - a
    e = d / np.linalg.norm(d)
    q = np.cross(e, _v((0, 0, 1)))
    q /= max(np.linalg.norm(q), 1e-6)
    sz(kapsel(a, b, 0.2), s.mit(hell=-0.8))
    for i in range(koerner):
        p = a + d * (0.52 + 0.46 * i / koerner)
        for k in (-1, 1):
            c = p + q * k * r * 0.8
            sz(kapsel(c, c + e * 0.9 + q * k * 0.18, r, r * 0.55), s.mit(hell=0.5 * k), wichtig=1.2)
            if grannen:
                sz(kapsel(c + e * 0.9, c + e * 2.6 + q * k * 0.7, 0.13), s.mit(hell=1.0), wichtig=1.2, kontur=False)


def buendel(sz, s=GETREIDE, n=5, laub=None, grannen=True, hoch=14.5, band_=BAND):
    for i in range(n):
        t = i - (n - 1) / 2
        aehre(sz, (8 - t * 0.55, 0.6, 8 + (i % 2) * 0.7), (8 + t * 2.3, hoch - abs(t) * 0.8, 8 + (i % 2) * 0.7), s.mit(hell=(i % 3) * 0.4 - 0.4), grannen=grannen)
    sz(gedreht(ring((8, 5.2, 8.2), 1.35, 0.5, 1.4), (8, 5.2, 8.2), x=8), band_)


def geraeuchert(sz, m, g=1.0, dreh=0.0):
    pass


# ================================================================== Mehl, Käse, Brot

@speise("flour", "frucht", neigung=26)
def _():
    sz = Szene()
    beutel(sz, MEHL)
    sz(huckelig(ei((11.4, 0.25, 11.6), (1.9, 0.6, 1.3)), 0.12, 0.6), MEHL)
    return sz


@speise("salt", "frucht", neigung=30)
def _():
    sz = Szene()
    schuessel(sz, 4.4, 3.2, TON, GLASUR, GLASUR, fuss=2.2, rand=0.45)
    sz(huckelig(ei((8, 2.7, 8), (3.7, 2.4, 3.7)), 0.22, 0.6), SALZ)
    for i, (x, z) in enumerate(((11.8, 11.6), (4.2, 12.0), (12.8, 10.0))):
        wuerfel(sz, (x, 0.5, z), 0.55, SALZ, dreh=i * 31, rund=0.12)
    return sz


@speise("cheese", "frucht")
def _():
    sz = Szene()
    f = vieleck((8, 2.6, 8), [(-6.4, 3.4), (6.4, 1.8), (5.6, -3.0)], 2.6, 0.25)
    l = vereint(kugel((4.6, 2.9, 11.3), 0.75), kugel((8.0, 1.7, 10.6), 1.05), kugel((11.0, 3.6, 9.9), 0.85), kugel((7.6, 4.2, 11.0), 0.5), kugel((10.6, 1.2, 10.0), 0.55), kugel((8.6, 5.2, 8.6), 0.8), kugel((5.6, 5.2, 10.0), 0.5), kugel((11.4, 5.2, 7.6), 0.6))
    rinde = lambda p, n: (n[..., 0] > 0.75) | ((n[..., 1] < -0.5))
    sz(ohne(f, l), KAESE.mit(flecken=((rinde, stoff("#b9742c", dunkel=0.2, hell=0.95, kuehl=15)), (lambda p, n: l(p) < 0.12, KAESE.mit(hell=-2.0)))))
    return sz


@speise("cheese_wheel", "laib")
def _():
    sz = Szene()
    c = (8, 0, 8)
    a, b = math.radians(30), math.radians(80)
    st_ = schnitt(halbraum(c, (math.sin(a), 0, -math.cos(a))), halbraum(c, (-math.sin(b), 0, math.cos(b))))
    f = ohne(walze((8, 2.6, 8), 6.4, 2.6, 0.7), st_)
    l = vereint(kugel((10.2, 2.2, 10.0), 0.7), kugel((9.4, 3.8, 11.4), 0.55), kugel((11.4, 3.4, 9.6), 0.6), kugel((9.0, 1.4, 12.2), 0.5))
    kern = walze((8, 2.6, 8), 5.9, 2.15, 0.4)
    sz(ohne(f, l), stoff("#c98a34", dunkel=0.2, hell=0.96, glanz=0.4, korn=0.5, zelle=1.4, kuehl=15).mit(flecken=((lambda p, n: kern(p) < 0.0, KAESE.mit(hell=0.6)),)))
    return sz


@speise("bread_roll", "laib")
def _():
    sz = Szene()
    laib(sz, (8, 0, 8), 5.6, 4.6, 4.4, KRUSTE.mit(hell=0.4, glanz=0.3), schnitte=2)
    return sz


@speise("dusk_bread", "laib")
def _():
    sz = Szene()
    laib(sz, (8, 0, 8), 6.2, 4.4, 4.4, DAEMMERBROT, schnitte=3)
    return sz


@speise("pretzel", "laib", neigung=62)
def _():
    sz = Szene()
    s = stoff("#9c4f1e", dunkel=0.14, hell=0.93, glanz=0.8, kuehl=5)
    pts = [(5.0, 1.0, 12.6), (6.4, 1.2, 10.6), (8.6, 1.9, 8.2), (11.6, 1.3, 5.8), (13.4, 1.1, 6.4), (13.8, 1.1, 8.6), (12.0, 1.1, 11.4), (8.0, 1.2, 13.0), (4.0, 1.1, 11.4), (2.2, 1.1, 8.6), (2.6, 1.1, 6.4), (4.4, 1.3, 5.8), (7.4, 1.9, 8.2), (9.6, 1.2, 10.6), (11.0, 1.0, 12.6)]
    p = np.array(pts, float)
    fein = []
    for i in range(len(p) - 1):
        for t in (0.0, 0.5):
            p0, p1, p2, p3 = p[max(i - 1, 0)], p[i], p[i + 1], p[min(i + 2, len(p) - 1)]
            fein.append(0.5 * ((2 * p1) + (-p0 + p2) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t * t + (-p0 + 3 * p1 - 3 * p2 + p3) * t ** 3))
    fein.append(p[-1])
    n = len(fein) - 1
    f = vereint(*[kapsel(fein[i], fein[i + 1], 0.72 + 0.62 * math.sin(math.pi * min(1, max(0, i / n))) ** 0.8, 0.72 + 0.62 * math.sin(math.pi * min(1, max(0, (i + 1) / n))) ** 0.8) for i in range(n)])
    sz(f, s.mit(muster=lambda q, m_: (rauschen(q, 1.4, 4) - 0.5) * 1.6))
    rng = random.Random(4)
    for i in range(16):
        q = fein[int((0.16 + 0.68 * i / 16) * n)]
        x, z = q[0] + rng.random() * 1.2 - 0.6, q[2] + rng.random() * 1.2 - 0.6
        h = oben(sz, x, z)
        if h:
            sz(kasten((x, h + 0.12, z), (0.26, 0.22, 0.26), 0.05), SALZ, wichtig=2.4, kontur=False)
    return sz


@speise("hardtack", "laib", neigung=50)
def _():
    sz = Szene()
    s = stoff("#dcb878", dunkel=0.28, hell=0.99, korn=0.5, zelle=1.0, kuehl=30)
    for i, (x, z, h, d) in enumerate(((7.4, 8.6, 0, -8), (8.6, 7.6, 1.5, 14))):
        m = (x, 0.75 + h, z)
        zu = lambda p, mm=_v(m), dd=d: (p - mm) @ __import__("form")._dreh(0, dd, 0)
        loch = lambda p, n, zu=zu: (np.hypot((zu(p)[..., 0] / 2.4 + 50.5) % 1.0 - 0.5, (zu(p)[..., 2] / 2.4 + 50.5) % 1.0 - 0.5) < 0.13) & (n[..., 1] > 0.5)
        sz(gedreht(kasten(m, (4.8, 0.72, 4.8), 0.4), m, y=d), s.mit(flecken=((loch, s.mit(hell=-3.6)),)))
    return sz


@speise("garlic_bread", "laib")
def _():
    sz, rng = Szene(), random.Random(4)
    for i in range(4):
        x = 4.0 + i * 2.5
        m = (x, 1.9, 8 - i * 0.2)
        sz(gedreht(ei(m, (1.0, 1.9, 3.0)), m, z=-24), KRUSTE.mit(flecken=((lambda p, n: n[..., 0] < -0.55, KRUME.mit(leiter=BUTTER.leiter, flecken=((lambda p, n: rauschen(p, 0.5, 5) > 0.7, KRAUT),))),)))
    knoblauch(sz, (12.6, 0, 11.6), 0.9)
    garnitur(sz, rng, 6, 4.0, 1.0, abstand=1.4)
    return sz


@speise("stick_bread", "spiess", neigung=48)
def _():
    sz = Szene()
    a, b = _v((1.4, 1.5, 14.2)), _v((14.6, 1.5, 1.8))
    sz(kapsel(a, b, 0.42, 0.36), HOLZ_DUNKEL)
    d = b - a
    e = d / np.linalg.norm(d)
    q, u = np.cross(e, _v((0, 1, 0))), _v((0, 1, 0))
    pts = []
    for i in range(41):
        t = i / 40
        w = t * math.tau * 4.4
        r = 0.95 * (0.55 + 0.45 * math.sin(math.pi * t))
        pts.append(a + d * (0.36 + 0.58 * t) + (q * math.cos(w) + u * math.sin(w)) * r)
    sz(strang(pts, 0.98), KRUSTE.mit(glanz=0.3, muster=lambda p, n: (rauschen(p, 1.2, 4) - 0.5) * 3.2 + n[..., 1]))
    return sz


# ================================================================== Obst und Gemüse

@speise("tomato", "frucht", neigung=28)
def _():
    sz = Szene()
    f = lambda p: ei((8, 4.6, 8), (5.6, 4.7, 5.6))(p) - np.cos(np.arctan2(p[..., 2] - 8, p[..., 0] - 8) * 5) * 0.28
    sz(ohne(f, kugel((8, 10.6, 8), 2.0)), TOMATE.mit(glanz=0.9))
    for i in range(5):
        a = math.radians(i * 72 + 20)
        sz(strang([(8, 8.9, 8), (8 + math.cos(a) * 1.9, 9.2, 8 + math.sin(a) * 1.9), (8 + math.cos(a) * 3.4, 8.7, 8 + math.sin(a) * 3.4)], 0.55, 0.2), KRAUT, wichtig=1.5)
    sz(strang([(8, 9.0, 8), (8.2, 10.6, 8), (8.9, 11.4, 8)], 0.42, 0.34), STIEL)
    return sz


@speise("cabbage", "frucht", neigung=34)
def _():
    sz = Szene()
    sz(huckelig(kugel((8, 4.8, 8), 4.6), 0.12, 1.4), SALAT.mit(hell=1.4))
    for i in range(7):
        a = math.radians(i * 51 + 10)
        m = (8 + math.cos(a) * 1.9, 4.2 - (i % 2) * 0.7, 8 + math.sin(a) * 1.9)
        aussen = ei(m, (3.9, 4.4, 3.9))
        blattf = schnitt(schale(aussen, 0.26), halbraum((8 + math.cos(a) * 1.4, 0, 8 + math.sin(a) * 1.4), (-math.cos(a), 0, -math.sin(a))), halbraum((8, 7.2 - (i % 3) * 0.5, 8), (0, 1, 0)))
        adern = lambda p, n, aa=a: np.where(np.abs(np.sin((np.arctan2(p[..., 2] - 8, p[..., 0] - 8) - aa) * 6 + (p[..., 1] - 3) * 0.7 * np.sign(np.sin(np.arctan2(p[..., 2] - 8, p[..., 0] - 8) - aa)))) < 0.16, 2.0, 0.0)
        sz(blattf, SALAT.mit(muster=adern, hell=-0.4 + (i % 3) * 0.3))
    sz(walze((8, 0.5, 8), 1.4, 0.5, 0.2), SAHNE.mit(hell=-1))
    return sz


def zwiebel(sz, m=M, g=1.0, s=None):
    s = s or stoff("#c8803c", dunkel=0.18, hell=0.98, glanz=0.6, kuehl=5)
    x, y, z = m
    f = weich(1.0 * g, ei((x, y + 4.0 * g, z), (4.7 * g, 3.8 * g, 4.7 * g)), kapsel((x, y + 7.0 * g, z), (x + 0.3 * g, y + 10.2 * g, z), 1.3 * g, 0.35 * g))
    sz(f, s.mit(muster=lambda p, n: np.cos(np.arctan2(p[..., 2] - z, p[..., 0] - x) * 9 + np.sin(p[..., 1] * 0.5) * 0.6) * 0.95))
    for i in range(5):
        a = i * 1.26
        sz(kapsel((x + math.cos(a) * 0.5 * g, y + 0.4 * g, z + math.sin(a) * 0.5 * g), (x + math.cos(a) * 1.2 * g, y + 0.05, z + math.sin(a) * 1.2 * g), 0.2 * g), SAHNE.mit(hell=-2), kontur=False)


@speise("onion", "frucht", neigung=24)
def _():
    sz = Szene()
    zwiebel(sz)
    return sz


@speise("garlic", "frucht", neigung=24)
def _():
    sz = Szene()
    s = stoff("#f1e8dc", dunkel=0.34, hell=1.0, glanz=0.25, kuehl=310)
    f = weich(0.9, *[ei((8 + math.cos(a) * 2.1, 3.3, 8 + math.sin(a) * 2.1), (2.5, 3.4, 2.5)) for a in [i * math.tau / 6 + 0.3 for i in range(6)]], kapsel((8, 5.0, 8), (8.3, 12.0, 8), 2.2, 0.5))
    sz(f, s.mit(muster=lambda p, n: np.cos((np.arctan2(p[..., 2] - 8, p[..., 0] - 8) - 0.3) * 6) * 1.3 * np.clip((8.5 - p[..., 1]) / 3, 0, 1), flecken=((lambda p, n: (rauschen(p * _v((1.6, 0.16, 1.6)), 0.9, 4) > 0.74) & (p[..., 1] < 6), stoff("#d3b2c6", dunkel=0.28, hell=1.0)),)))
    sz(gedreht(ring((8.25, 10.2, 8), 0.75, 0.3), (8.25, 10.2, 8)), LEINEN)
    return sz


@speise("barley", "frucht", neigung=8)
def _():
    sz = Szene()
    buendel(sz)
    return sz


@speise("duskgrain", "frucht", neigung=8)
def _():
    sz = Szene()
    buendel(sz, stoff("#8f78c4", dunkel=0.18, hell=1.0, glanz=0.3, kuehl=285), grannen=True, band_=MONDSILBER)
    return sz


@speise("roasted_barley", "frucht", neigung=8)
def _():
    sz = Szene()
    buendel(sz, stoff("#7a4522", dunkel=0.13, hell=0.9, glanz=0.35, kuehl=5))
    return sz


@speise("hops", "frucht", neigung=20)
def _():
    sz = Szene()
    s = stoff("#a4bf4c", dunkel=0.24, hell=1.0, glanz=0.2, kuehl=140, warm=100)
    for x, z, h, g in ((5.6, 8.6, 1.0, 1.0), (10.4, 8.8, 0.2, 1.05), (8.0, 7.4, 4.6, 0.9)):
        for reihe in range(5):
            r = (1.0, 2.0, 2.3, 1.9, 1.1)[reihe] * g
            for i in range(6):
                a = math.radians(i * 60 + reihe * 30)
                c = (x + math.cos(a) * r * 0.62, h + 0.6 + reihe * 1.25 * g, z + math.sin(a) * r * 0.62)
                sz(ei(c, (0.85 * g, 0.95 * g, 0.85 * g)), s.mit(hell=(reihe % 2) * 0.7 - 0.3 + (0.3 if i % 2 else 0)))
    blatt(sz, (11.6, 9.8, 7.6), 4.6, 3.0, dreh=-20, neig=30)
    blatt(sz, (4.6, 10.0, 7.4), 4.2, 2.8, dreh=200, neig=26)
    sz(strang([(8, 9.6, 7.4), (8.4, 11.4, 7.4), (9.4, 13.0, 7.4)], 0.36), STIEL)
    return sz


@speise("grapes", "frucht", neigung=14)
def _():
    sz, rng = Szene(), random.Random(4)
    s = stoff("#6c3488", dunkel=0.13, hell=0.96, glanz=0.9, kuehl=290)
    for reihe, (h, n, r) in enumerate(((9.0, 7, 3.4), (6.9, 6, 2.9), (4.9, 5, 2.1), (3.1, 3, 1.2), (1.5, 1, 0.0))):
        for i in range(n):
            a = i * math.tau / n + reihe * 0.5
            sz(kugel((8 + math.cos(a) * r, h + rng.random() * 0.5, 8 + math.sin(a) * r * 0.8), 1.5), s.mit(hell=rng.choice((-0.6, 0.0, 0.6))))
    sz(strang([(8, 9.6, 8), (8.3, 12.0, 8), (9.6, 13.6, 8)], 0.5, 0.4), HOLZ_DUNKEL)
    blatt(sz, (5.4, 11.8, 8.6), 5.2, 3.8, dreh=160, neig=14)
    return sz


@speise("strawberries", "frucht", neigung=22)
def _():
    sz = Szene()
    for x, z, g, n, d in ((5.4, 9.4, 2.9, 10, 0), (10.8, 8.4, 2.6, -14, 40)):
        erdbeere(sz, (x, 0.2, z), g, neig=n, dreh=d)
    erdbeere(sz, (8.4, 0.1, 12.2), 1.5, neig=20, dreh=70)
    return sz


@speise("mint", "frucht", neigung=16)
def _():
    sz = Szene()
    for x, dx in ((7.2, -1.8), (8.8, 2.0), (8.0, 0.2)):
        spitze = (x + dx, 13.4 - abs(dx) * 0.9, 8)
        sz(strang([(8, 0.4, 8), (x + dx * 0.3, 6, 8), spitze], 0.38, 0.24), STIEL)
        for i in range(5):
            t = 0.36 + i * 0.15
            c = (8 + (spitze[0] - 8) * t * 1.02, 0.4 + (spitze[1] - 0.4) * t, 8)
            for k in (-1, 1):
                l = 3.6 * (1.15 - t * 0.62)
                blatt(sz, (c[0] + k * l * 0.46, c[1] + 0.5, c[2] + 0.5), l, l * 0.55, dreh=0 if k > 0 else 180, neig=24, s=MINZE.mit(hell=(i % 2) * 0.6 - 0.2))
        blatt(sz, (spitze[0], spitze[1] + 0.6, 8.2), 2.0, 1.3, dreh=90, neig=70, s=MINZE.mit(hell=1.0))
    sz(ring((8, 2.6, 8), 0.9, 0.4), BAND)
    return sz


@speise("fire_figs", "frucht", neigung=26)
def _():
    sz = Szene()
    for x, z, g in ((5.6, 7.6, 2.0),):
        f = weich(0.8, kugel((x, 3.4, z), 3.3), kapsel((x, 5.6, z), (x + 0.4, 8.6, z), 1.5, 0.6))
        sz(f, FEIGE.mit(glanz=0.5, muster=lambda p, n: np.cos(np.arctan2(p[..., 2] - z, p[..., 0] - x) * 8) * 0.7 + np.where(rauschen(p, 0.8, 7) > 0.78, 2.4, 0)))
        sz(kapsel((x + 0.4, 8.6, z), (x + 0.9, 9.8, z), 0.4), STIEL)
    feige(sz, (11.2, 0.0, 10.4), 2.2, 20)
    return sz


@speise("ash_leek", "frucht", neigung=48)
def _():
    sz = Szene()
    a, b, c = (2.6, 1.6, 13.2), (8.6, 1.7, 7.4), (14.0, 1.8, 2.4)
    weiss = stoff("#eef0e2", dunkel=0.4, hell=1.0, glanz=0.4, kuehl=130)
    gruen = stoff("#6c8a6a", dunkel=0.17, hell=0.96, glanz=0.3, kuehl=170)
    sz(kapsel(a, b, 1.5, 1.35), weiss.mit(flecken=((lambda p, n: p[..., 0] - p[..., 2] > -3.0, stoff("#b9c9a2", dunkel=0.28, hell=1.0)),), muster=lambda p, n: np.sin((p[..., 0] + p[..., 2]) * 3.2) * 0.7))
    for i, (dx, dz) in enumerate(((-1.8, -0.4), (0.0, 0.0), (1.2, 1.8), (-0.6, -1.4))):
        e = (c[0] + dx, 1.4 + (i % 2) * 1.2, c[2] + dz)
        sz(strang([b, ((b[0] + e[0]) / 2 + dx * 0.2, 2.0 + (i % 2), (b[2] + e[2]) / 2 + dz * 0.2), e], 1.15, 0.45), gruen.mit(hell=i * 0.4 - 0.5, muster=lambda p, n: np.sin((p[..., 0] + p[..., 2]) * 3.2) * 0.8))
    for i in range(6):
        w = math.radians(100 + i * 24)
        sz(kapsel(a, (a[0] - 1.5 + math.cos(w) * 1.0, 0.6 + i % 2, a[2] + 0.9 + math.sin(w) * 0.8), 0.2), weiss.mit(hell=-2), kontur=False)
    return sz


@speise("star_anise", "frucht", neigung=56)
def _():
    sz = Szene()
    s = stoff("#8a4824", dunkel=0.13, hell=0.9, glanz=0.4, kuehl=5)
    for i in range(8):
        w = math.radians(i * 45 + 8)
        c = (8 + math.cos(w) * 3.6, 1.5, 8 + math.sin(w) * 3.6)
        f = ei(c, (3.1, 1.3, 1.25))
        spalt = ei((c[0], 2.6, c[2]), (2.2, 1.2, 0.42))
        sz(gedreht(ohne(f, spalt), c, y=-math.degrees(w)), s.mit(hell=(i % 2) * 0.5))
        sz(kugel((8 + math.cos(w) * 4.0, 1.9, 8 + math.sin(w) * 4.0), 0.72), GOLD, wichtig=1.4)
    sz(kugel((8, 1.6, 8), 1.2), s.mit(hell=-1))
    return sz


@speise("pearl_onions", "frucht", neigung=26)
def _():
    sz = Szene()
    for x, z, g, h in ((5.2, 8.0, 0.62, 0), (10.6, 7.0, 0.6, 0), (8.4, 11.2, 0.55, 0)):
        zwiebel(sz, (x, h, z), g, PERLZWIEBEL)
        sz(strang([(x + 0.2, 5.8 * g / 0.6, z), (x + 0.5, 7.2 * g / 0.6, z), (x + 1.4, 8.4 * g / 0.6, z)], 0.34, 0.16), KRAUT, wichtig=1.3)
    return sz


@speise("moon_squash", "frucht", neigung=26)
def _():
    sz = Szene()
    kuerbis(sz, (8, 0, 8), 6.2, 8.4)
    return sz


@speise("shadow_plums", "frucht", neigung=20)
def _():
    sz = Szene()
    pflaume(sz, (5.4, 0, 8.6), 2.6)
    pflaume(sz, (10.8, 0, 9.4), 2.4)
    blatt(sz, (9.4, 9.2, 8.8), 4.4, 2.4, dreh=-10, neig=24, s=KRAUT.mit(hell=-0.8))
    return sz


@speise("fae_almonds", "frucht", neigung=34)
def _():
    sz = Szene()
    for x, z, d, h in ((5.6, 7.2, 24, 0.9), (10.2, 6.6, -36, 0.9), (8.0, 10.8, 4, 0.9)):
        m = (x, h, z)
        sz(gedreht(ei(m, (3.0, 1.1, 1.75)), m, y=-d), stoff("#c98a4c", dunkel=0.2, hell=0.98, glanz=0.3, kuehl=10).mit(muster=lambda p, n, dd=math.radians(d): np.sin((-(p[..., 0] - x) * math.sin(dd) + (p[..., 2] - z) * math.cos(dd)) * 5.5) * 0.9))
    bluete(sz, (12.0, 0.4, 11.4), 2.0, BLUETE)
    return sz


@speise("sugar_caps", "frucht", neigung=18)
def _():
    sz = Szene()
    pilz(sz, (6.2, 0, 8.4), 3.0, ZUCKERPILZ, punkte=SAHNE, neig=-4)
    pilz(sz, (11.6, 0, 9.4), 1.9, ZUCKERPILZ, punkte=SAHNE, neig=8, dreh=40)
    return sz


@speise("sea_lettuce", "frucht", neigung=34)
def _():
    sz = Szene()
    for i, (dx, dz, h, r) in enumerate(((0, 0, 0.8, 6.0), (0.4, -0.2, 2.2, 5.0), (-0.3, 0.3, 3.6, 3.9), (0.2, 0.1, 4.8, 2.6))):
        salatblatt(sz, (8 + dx, h, 8 + dz), r, 1.0, MEERSALAT.mit(hell=i * 0.5 - 0.8, korn=0.0), saat=i * 1.3, wellen=5, hoch=1.2)
    return sz


@speise("sea_asparagus", "frucht", neigung=10)
def _():
    sz, rng = Szene(), random.Random(4)
    s = stoff("#4fa83c", dunkel=0.18, hell=0.98, glanz=0.4, kuehl=165)
    for i in range(7):
        t = i - 3
        a, b = (8 + t * 0.55, 0.4, 8 + (i % 2) * 0.8), (8 + t * 1.5, 13.0 - abs(t) * 0.9, 8 + (i % 2) * 0.8)
        n = 5
        for k in range(n):
            p, q = _v(a) + (_v(b) - _v(a)) * k / n, _v(a) + (_v(b) - _v(a)) * (k + 0.86) / n
            sz(kapsel(p, q, 0.72 - k * 0.05, 0.62 - k * 0.05), s.mit(hell=k * 0.35 - 0.6 + (i % 2) * 0.4))
        sz(kapsel(_v(b), _v(b) + _v((0.05, 0.6, 0)), 0.5, 0.2), KARMESIN.mit(hell=1), wichtig=1.4)
    sz(gedreht(ring((8, 4.4, 8.4), 2.0, 0.55, 1.3), (8, 4.4, 8.4), x=6), BAND)
    return sz


@speise("tangleroot", "frucht", neigung=20)
def _():
    sz = Szene()
    for k in range(2):
        pts = []
        for i in range(17):
            t = i / 16
            w = t * math.tau * 1.4 + k * math.pi
            r = 1.5 * (1 - t * 0.6)
            pts.append((8 + math.cos(w) * r + math.sin(t * 5) * 0.9, 10.4 - t * 10.0, 8 + math.sin(w) * r))
        sz(strang(pts, 1.65, 0.4), WIRRWURZ.mit(hell=k * 0.7 - 0.2, muster=lambda p, n: np.sin(p[..., 1] * 4.2) * 0.9))
    for i in range(6):
        a = math.radians(i * 60)
        sz(strang([(8 + math.cos(a) * 0.6, 10.4, 8 + math.sin(a) * 0.6), (8 + math.cos(a) * 2.0, 13.0, 8 + math.sin(a) * 1.4), (8 + math.cos(a) * 3.8, 13.6 - i % 2, 8 + math.sin(a) * 2.6)], 0.62, 0.34), KRAUT.mit(hell=i % 3 * 0.5 - 0.6))
    return sz


@speise("glow_pears", "frucht", neigung=18)
def _():
    sz = Szene()
    glimmbirne(sz, (6.0, 0, 8.0), 2.7, neig=0)
    glimmbirne(sz, (11.4, 0, 9.6), 2.0, neig=8, dreh=30)
    blatt(sz, (8.4, 10.4, 8.4), 3.6, 1.9, dreh=-14, neig=20)
    return sz


@speise("ember_pepper", "frucht", neigung=40)
def _():
    sz = Szene()
    f = strang([(4.0, 3.6, 4.4), (6.2, 3.4, 6.4), (8.4, 2.6, 9.4), (10.6, 1.6, 11.8), (13.2, 1.6, 12.8)], 2.4, 0.4)
    sz(f, GLUTSCHOTE.mit(muster=lambda p, n: np.clip((p[..., 0] - 10) * 0.7, 0, 2.4)))
    sz(kugel((3.6, 3.9, 4.0), 2.0), KRAUT, wichtig=1.1)
    sz(strang([(3.2, 5.2, 3.4), (2.6, 7.2, 2.8), (3.4, 9.0, 2.6)], 0.7, 0.5), STIEL)
    return sz


@speise("starfruit", "frucht", neigung=50)
def _():
    sz = Szene()
    sternscheibe(sz, (6.4, 1.6, 7.4), 6.2, 3.0)
    sternscheibe(sz, (12.4, 0.8, 12.2), 3.0, 1.2, y=20)
    return sz


@speise("chaos_beans", "frucht", neigung=36)
def _():
    sz, rng = Szene(), random.Random(3)
    for i, (x, z, h) in enumerate(((4.6, 6.0, 0), (9.0, 5.0, 0), (12.0, 8.2, 0), (5.0, 10.6, 0), (9.6, 11.2, 0), (7.6, 8.0, 1.6))):
        bohne(sz, (x, 1.3 + h, z), BOHNEN[i % 5], i * 47, 2.3)
    return sz


@speise("fae_berries", "frucht", neigung=22)
def _():
    sz = Szene()
    for x, z, h, g in ((5.4, 8.6, 0, 2.3), (10.6, 8.2, 0, 2.2), (8.0, 11.4, 0, 1.9), (8.0, 7.6, 3.4, 2.0)):
        beere(sz, (x, h, z), g, FEENBEERE)
    blatt(sz, (10.0, 7.6, 7.4), 4.6, 2.6, dreh=-20, neig=26)
    blatt(sz, (5.8, 7.4, 7.4), 4.0, 2.2, dreh=200, neig=24)
    for x, y_, z in ((5.0, 4.8, 10.6), (10.8, 4.6, 10.0)):
        sz(kugel((x, y_, z), 0.3), SAHNE, wichtig=2)
    return sz


@speise("float_berries", "frucht", neigung=16)
def _():
    sz = Szene()
    for x, z, h, g in ((5.4, 8.6, 1.0, 2.2), (10.8, 8.2, 3.4, 2.0), (7.6, 9.4, 6.4, 1.8), (11.4, 8.4, 8.6, 1.3)):
        beere(sz, (x, h, z), g, SCHWEBE)
        sz(strang([(x, h + g * 2, z), (x + 0.4, h + g * 2 + 0.8, z)], 0.24), CHORUS)
    return sz


@speise("soul_berries", "frucht", neigung=22)
def _():
    sz = Szene()
    for x, z, h, g in ((5.4, 8.6, 0, 2.2), (10.6, 8.2, 0, 2.1), (8.0, 11.4, 0, 1.8), (8.0, 7.6, 3.2, 1.9)):
        beere(sz, (x, h, z), g, SEELE)
    blatt(sz, (10.0, 7.2, 7.4), 4.6, 2.4, dreh=-20, neig=26, s=NACHT.mit(hell=1.0))
    blatt(sz, (5.8, 7.0, 7.4), 4.0, 2.0, dreh=200, neig=24, s=NACHT.mit(hell=1.0))
    return sz


@speise("sea_grapes", "frucht", neigung=16)
def _():
    sz, rng = Szene(), random.Random(5)
    s = stoff("#58b86a", dunkel=0.2, hell=1.0, glanz=1.0, kuehl=175)
    for a, b in (((8, 0.5, 8), (4.0, 12.4, 8)), ((8, 0.5, 8), (11.8, 11.6, 8.4)), ((8, 0.5, 8), (8.0, 13.4, 7.4))):
        a, b = _v(a), _v(b)
        sz(kapsel(a, b, 0.36), KRAUT)
        for i in range(9):
            t = 0.22 + i * 0.085
            c = a + (b - a) * t
            w = i * 2.4
            sz(kugel(c + _v((math.cos(w) * 0.95, 0, math.sin(w) * 0.95)), 0.98), s.mit(hell=rng.choice((-0.5, 0, 0.6))), wichtig=1.1)
    return sz


@speise("shadow_tuber", "frucht", neigung=36)
def _():
    sz = Szene()
    knolle(sz, (8, 0, 7.4), 3.9, 24)
    for x, z in ((5.0, 9.0), (9.4, 6.0), (10.8, 9.4)):
        h = oben(sz, x, z) or 4
        sz(kugel((x, h, z), 0.42), KNOLLE.mit(hell=-2.8), wichtig=1.8)
    knolle(sz, (12.0, 0, 12.4), 1.7, -30)
    return sz


@speise("rice", "frucht", neigung=26)
def _():
    sz = Szene()
    beutel(sz, REIS, s=stoff("#b9a27a", dunkel=0.22, hell=0.97, korn=0.6, zelle=0.45, kuehl=25))
    for i, (x, z) in enumerate(((11.4, 12.0), (12.6, 11.2), (12.2, 12.6), (3.6, 12.4))):
        sz(gedreht(ei((x, 0.35, z), (0.6, 0.3, 0.3)), (x, 0.35, z), y=i * 50), REIS.mit(korn=0), wichtig=2)
    return sz


@speise("truffle", "frucht", neigung=34)
def _():
    sz = Szene()
    s = stoff("#3b2a24", dunkel=0.08, hell=0.78, kuehl=0)
    sz(huckelig(ei((6.8, 3.6, 7.4), (4.6, 3.9, 4.2)), 0.42, 1.3, 3), s.mit(muster=lambda p, n: (rauschen(p, 0.8, 5) - 0.5) * 3.4))
    m = (11.8, 2.4, 11.0)
    sz(gedreht(schnitt(huckelig(kugel(m, 2.6), 0.25, 1.1, 5), halbraum(m, (0, 0.35, 0.95))), m, y=-14), s.mit(flecken=((lambda p, n: (n[..., 2] > 0.6) & (np.abs(rauschen(p, 0.8, 9) - 0.5) < 0.1), SAHNE), (lambda p, n: n[..., 2] > 0.6, stoff("#7a5a48", dunkel=0.14, hell=0.94)))))
    return sz


# ================================================================== Fleisch und Fisch

@speise("raw_sausage", "frucht", neigung=48)
def _():
    sz = Szene()
    r = stoff("#d98a86", dunkel=0.24, hell=1.0, glanz=0.6, kuehl=350, flecken=((lambda p, n: rauschen(p, 0.6, 6) > 0.74, ROHFETT),))
    wurst(sz, (2.4, 1.6, 9.6), (11.6, 1.6, 4.0), 1.6, r, 0.9, marken=False)
    wurst(sz, (4.4, 1.6, 12.4), (13.6, 1.6, 7.4), 1.6, r, 0.9, marken=False)
    return sz


@speise("sausage", "frucht", neigung=48)
def _():
    sz = Szene()
    wurst(sz, (2.4, 1.6, 9.6), (11.6, 1.6, 4.0), 1.6, None, 0.9)
    wurst(sz, (4.4, 1.6, 12.4), (13.6, 1.6, 7.4), 1.6, None, 0.9)
    return sz


def keule(sz, s, innen=None, roh=False, m=(8, 0, 8)):
    """Eine Keule mit Knochen, schräg liegend."""
    f = weich(1.2, ei((9.6, 3.6, 6.6), (4.4, 3.3, 3.6)), kapsel((7.0, 3.0, 9.0), (4.6, 2.6, 11.6), 2.0, 1.1))
    fl = ((lambda p, n: (np.abs(rauschen(p * _v((1, 2.2, 1)), 1.5, 5) - 0.5) < 0.06), ROHFETT),) if roh else ()
    sz(f, s.mit(flecken=fl + s.flecken))
    sz(vereint(kapsel((4.6, 2.6, 11.6), (2.8, 2.4, 13.4), 0.72), kugel((2.0, 3.1, 13.4), 0.98), kugel((2.9, 2.0, 14.3), 0.98)), KNOCHEN)


@speise("venison", "frucht")
def _():
    sz = Szene()
    keule(sz, stoff("#9c2a34", dunkel=0.13, hell=0.94, glanz=0.5, kuehl=345), roh=True)
    return sz


@speise("cooked_venison", "frucht")
def _():
    sz = Szene()
    keule(sz, stoff("#7e3c1e", dunkel=0.11, hell=0.88, glanz=0.8, korn=0.6, zelle=1.4, kuehl=0, muster=lambda p, n: (rauschen(p, 1.5, 4) - 0.5) * 2.4))
    return sz


@speise("smoked_meat", "frucht")
def _():
    sz = Szene()
    f = gedreht(kasten((8, 2.6, 8), (5.6, 2.5, 3.6), 0.8), (8, 0, 8), y=16)
    sz(f, RAUCH.mit(flecken=((lambda p, n: (n[..., 1] < 0.6) & (np.abs(np.sin(p[..., 1] * 2.1 + np.sin(p[..., 0]) * 0.4)) < 0.3), ROHFETT.mit(hell=-0.8)),), muster=lambda p, n: (rauschen(p, 1.2, 4) - 0.5) * 2.4))
    for x in (4.6, 11.4):
        sz(gedreht(schnitt(schale(kasten((8, 2.6, 8), (5.75, 2.65, 3.75), 0.8), 0.22), kasten((x, 2.6, 8), (0.34, 9, 9))), (8, 0, 8), y=16), LEINEN)
    return sz


@speise("smoked_ham", "frucht")
def _():
    sz = Szene()
    s = RAUCH.mit(leiter=stoff("#8c3a24", dunkel=0.12, hell=0.9, kuehl=355).leiter, glanz=0.7)
    keule(sz, s.mit(muster=lambda p, n: (rauschen(p, 1.6, 4) - 0.5) * 2.0, flecken=((lambda p, n: (np.abs(np.sin((p[..., 0] + p[..., 1]) * 1.35)) < 0.1) | (np.abs(np.sin((p[..., 0] - p[..., 1]) * 1.35)) < 0.1), LEINEN),)))
    return sz


def liegender_fisch(sz, s, b, **k):
    fisch(sz, (8.0, 0.2, 8.0), 16.0, s, b, dreh=36, dick=1.1, hoch=0.88, **k)


RAEUCHER = stoff("#c07a2c", dunkel=0.17, hell=0.98, glanz=0.9, kuehl=5)


@speise("smoked_fish", "frucht", neigung=58)
def _():
    sz = Szene()
    liegender_fisch(sz, RAEUCHER, stoff("#e8b45c", dunkel=0.26, hell=1.0, glanz=0.8, kuehl=15))
    return sz


@speise("salted_fish", "frucht", neigung=58)
def _():
    sz = Szene()
    liegender_fisch(sz, stoff("#b8b2a6", dunkel=0.24, hell=1.0, glanz=0.3, kuehl=250, flecken=((lambda p, n: rauschen(p, 0.5, 6) > 0.74, SALZ),)), HELL_FISCH)
    return sz


@speise("smoked_salmon", "frucht", neigung=48)
def _():
    sz = Szene()
    lachs = stoff("#ea6a3c", dunkel=0.22, hell=0.98, glanz=0.7, kuehl=5)
    for i in range(4):
        m = (4.6 + i * 2.3, 0.6 + i * 0.35, 9.4 - i * 0.8)
        sz(gedreht(huckelig(ei(m, (3.0, 0.62, 4.0)), 0.1, 1.6), m, y=16, z=14), lachs.mit(muster=lambda p, n, c=m[0]: np.where(np.sin(((p[..., 0] - c) + np.abs(p[..., 2] - 8.6) * 0.6) * 2.6) > 0.66, 2.4, 0.0)))
    zitronenscheibe(sz, (12.4, 1.2, 12.4), 1.7, 0.5, x=20)
    blatt(sz, (4.0, 1.5, 12.6), 2.6, 1.0, dreh=20)
    return sz


@speise("smoked_sausage", "frucht", neigung=48)
def _():
    sz = Szene()
    s = RAUCH.mit(glanz=0.9, muster=lambda p, n: (rauschen(p, 0.9, 4) - 0.5) * 2.4)
    sz(bogen((8, 1.8, 8), 4.6, 100, 440, 1.75, n=16), s)
    for w in (100, 440):
        a = math.radians(w)
        sz(kapsel((8 + math.cos(a) * 4.6, 1.8, 8 + math.sin(a) * 4.6), (8 + math.cos(a) * 5.4 + 0.4, 1.2, 8 + math.sin(a) * 6.2 + (0.6 if w == 100 else -0.2)), 0.5), LEINEN)
    return sz


@speise("cured_meat", "frucht")
def _():
    sz = Szene()
    for i in range(3):
        m = (6.0 + i * 1.7, 1.0 + i * 0.95, 9.2 - i * 1.2)
        rand = lambda p, n, c=_v(m): np.hypot((p[..., 0] - c[0]) / 4.6, (p[..., 2] - c[2]) / 3.2) > 0.84
        sz(gedreht(huckelig(ei(m, (4.7, 0.9, 3.3)), 0.1, 1.2, i), m, y=14, z=6), stoff("#a62f3c", dunkel=0.14, hell=0.95, glanz=0.5, kuehl=345).mit(flecken=((rand, ROHFETT), (lambda p, n: np.abs(rauschen(p, 1.3, 7) - 0.5) < 0.055, ROHFETT), (lambda p, n: rauschen(p, 0.5, 17) > 0.86, SCHWARZ))))
    return sz


@speise("crab_meat", "frucht", neigung=40)
def _():
    sz = Szene()
    krebsschere(sz, (6.6, 0.4, 6.8), 2.3, dreh=26, s=stoff("#4f7f98", dunkel=0.15, hell=0.98, glanz=0.7, kuehl=240))
    for x, z in ((10.8, 11.0), (7.6, 12.2)):
        sz(huckelig(ei((x, 0.9, z), (2.0, 1.0, 1.2)), 0.12, 0.7), stoff("#e6dbe2", dunkel=0.36, hell=1.0, glanz=0.6, kuehl=300))
    return sz


@speise("cooked_crab_meat", "frucht", neigung=40)
def _():
    sz = Szene()
    krebsschere(sz, (6.6, 0.4, 6.8), 2.3, dreh=26)
    for x, z in ((10.8, 11.0), (7.6, 12.2)):
        sz(huckelig(ei((x, 0.9, z), (2.0, 1.0, 1.2)), 0.12, 0.7), KRABBENFLEISCH.mit(flecken=((lambda p, n: (n[..., 1] > 0.4) & (rauschen(p, 0.8, 3) > 0.5), KRABBE.mit(hell=1.0)),)))
    return sz


@speise("fish_fillet_cooked", "frucht", neigung=48)
def _():
    sz = Szene()
    filet(sz, (8, 0.3, 7.6), 13.0, 5.6, 2.4, stoff("#e9b468", dunkel=0.24, hell=1.0, glanz=0.5, kuehl=15), haut=GOLDBRAUN.mit(hell=-1), dreh=28, marken=True)
    zitronenscheibe(sz, (12.6, 1.0, 12.4), 1.7, 0.5, x=16)
    blatt(sz, (4.2, 0.8, 12.4), 2.6, 1.2, dreh=20)
    return sz


# ================================================================== Gläser

def eingemacht(sz, stueck, sud, deckel=None):
    einmachglas(sz, stueck, deckel=deckel or LEINEN, stoffdeckel=True)


def _sud(s, r, a, b, farbe):
    s(walze((8, (a + b) / 2, 8), r - 0.55, (b - a) / 2 - 0.2, 0.3), farbe)


def _im_glas(s, r, a, b, lagen, f):
    """Stücke dicht unter dem Glas, vorne herum."""
    for k, h in enumerate(np.linspace(a + 0.6, b - 0.7, lagen)):
        for i in range(6):
            w = math.radians(i * 32 + 10 + (k % 2) * 16)
            f(s, (8 + math.cos(w) * (r - 0.9), float(h), 8 + math.sin(w) * (r - 0.9)), i + k * 6, math.degrees(w))


@speise("glass_jar", "glas", neigung=20)
def _():
    sz = Szene()
    einmachglas(sz, lambda s, r, a, b: None, deckel=KORK)
    return sz


@speise("sauerkraut", "glas", neigung=20)
def _():
    sz = Szene()
    eingemacht(sz, lambda s, r, a, b: s(huckelig(walze((8, (a + b) / 2, 8), r - 0.2, (b - a) / 2, 0.4), 0.3, 0.7), SAUERKRAUT), None)
    return sz


@speise("pickled_beets", "glas", neigung=20)
def _():
    sz = Szene()
    rot = stoff("#a81e4e", dunkel=0.13, hell=0.95, glanz=0.8, kuehl=335)

    def drin(s, r, a, b):
        _sud(s, r, a, b, rot.mit(hell=-1.4))
        _im_glas(s, r, a, b, 4, lambda t, m, i, w: scheibe(t, m, 1.0, 0.5, rot.mit(hell=(i % 3) * 0.8, muster=lambda p, n, c=_v(m): np.sin(np.linalg.norm(p - c, axis=-1) * 6) * 1.2), x=80, y=90 - w))
    eingemacht(sz, drin, None)
    return sz


@speise("pickled_onions", "glas", neigung=20)
def _():
    sz = Szene()

    def drin(s, r, a, b):
        _sud(s, r, a, b, stoff("#d9cf8a", dunkel=0.3, hell=1.0))
        _im_glas(s, r, a, b, 4, lambda t, m, i, w: t(kugel(m, 0.92), PERLZWIEBEL))
        for h in (a + 1.5, a + 3.6):
            s(kugel((8.4, h, 8 + r - 0.2), 0.3), SCHWARZ, wichtig=2)
    eingemacht(sz, drin, None)
    return sz


@speise("pickled_garlic", "glas", neigung=20)
def _():
    sz = Szene()

    def drin(s, r, a, b):
        _sud(s, r, a, b, stoff("#e2d8a0", dunkel=0.32, hell=1.0))
        _im_glas(s, r, a, b, 4, lambda t, m, i, w: t(gedreht(ei(m, (0.6, 1.0, 0.6)), m, z=(i * 37) % 90 - 45), stoff("#f4eee0", dunkel=0.4, hell=1.0, glanz=0.4, kuehl=60)))
        blatt(s, (9.4, a + 2.6, 8 + r - 0.3), 2.0, 0.7, dreh=10, neig=60)
    eingemacht(sz, drin, None)
    return sz


@speise("apple_sauce", "glas", neigung=20)
def _():
    sz = Szene()
    eingemacht(sz, lambda s, r, a, b: s(huckelig(walze((8, (a + b) / 2, 8), r - 0.2, (b - a) / 2, 0.4), 0.12, 1.2), stoff("#e8c66a", dunkel=0.28, hell=1.0, glanz=0.5, korn=0.8, zelle=0.7, kuehl=30)), None)
    sz(ohne(ei((12.6, 1.3, 12.2), (1.5, 1.3, 1.5)), kugel((12.6, 3.0, 12.2), 0.6)), TOMATE)
    sz(kapsel((12.6, 2.4, 12.2), (12.8, 3.4, 12.2), 0.17), STIEL, wichtig=1.6)
    return sz


@speise("preserved_berries", "glas", neigung=20)
def _():
    sz = Szene()

    def drin(s, r, a, b):
        _sud(s, r, a, b, PREISEL.mit(hell=-1.4))
        _im_glas(s, r, a, b, 5, lambda t, m, i, w: t(kugel(m, 0.72), (PREISEL, stoff("#3c4a9a", dunkel=0.13, hell=0.92, glanz=0.6, kuehl=280), ERDBEERE)[i % 3]))
    eingemacht(sz, drin, None)
    return sz


@speise("rollmops", "glas", neigung=20)
def _():
    sz = Szene()
    silber = stoff("#6f8aa6", dunkel=0.18, hell=0.98, glanz=0.8, kuehl=260)

    def drin(s, r, a, b):
        _sud(s, r, a, b, stoff("#dfe2cc", dunkel=0.32, hell=1.0))
        for i, (x, h) in enumerate(((6.4, 1.2), (9.6, 1.2), (8.0, 3.2), (6.2, 5.0), (9.8, 5.0))):
            m = (x, a + h, 8 + r - 1.4)
            s(gedreht(walze(m, 1.15, 0.9, 0.2), m, x=90), silber.mit(flecken=((lambda p, n, c=_v(m): np.sin(np.hypot(p[..., 0] - c[0], p[..., 1] - c[1]) * 5.4) > 0.1, HELL_FISCH),)))
            s(kugel((x, a + h, 8 + r - 0.4), 0.34), GURKE, wichtig=1.8)
    eingemacht(sz, drin, None)
    return sz


@speise("chorus_jam", "glas", neigung=20)
def _():
    sz = Szene()
    eingemacht(sz, lambda s, r, a, b: s(huckelig(walze((8, (a + b) / 2, 8), r - 0.2, (b - a) / 2, 0.4), 0.1, 1.2), CHORUS.mit(glanz=0.8, korn=1.2, zelle=0.8)), None, deckel=PURPUR)
    return sz


@speise("glow_jelly", "frucht")
def _():
    sz = Szene()
    s = stoff("#48c8f0", dunkel=0.26, hell=1.0, glanz=1.0, kuehl=240, eigen=0.4)
    sz(gewellt(drehkoerper((8, 0, 8), [(0, 0), (5.6, 0), (5.2, 2.4), (4.4, 5.0), (2.6, 6.4), (0, 6.8)], 0.5), (8, 0, 8), 0.3, 9), s.mit(flecken=((lambda p, n: rauschen(p, 1.1, 5) > 0.76, s.mit(hell=2.6)),)))
    return sz


# ================================================================== Getränke

def wein(sz, glas_, siegel=WACHS, etikett=ETIKETT, art="schlank", h=12.6, frucht=None, inhalt=None):
    """Eine dunkle Flasche mit Wachssiegel und Pergament."""
    x, y, z = 8, 0, 8
    prof = {"schlank": [(0, 0), (2.7, 0), (3.0, 0.5), (3.0, 6.6), (1.5, 8.8), (1.25, h - 0.6), (1.55, h - 0.5), (1.55, h), (0, h)],
            "bauch": [(0, 0), (3.4, 0), (4.6, 1.6), (4.7, 3.8), (3.4, 6.2), (1.6, 7.8), (1.35, h - 0.6), (1.7, h - 0.5), (1.7, h), (0, h)],
            "krug": [(0, 0), (3.2, 0), (4.0, 0.8), (4.2, 5.0), (3.4, 7.4), (1.8, 8.6), (1.6, h - 0.6), (2.0, h - 0.5), (2.0, h), (0, h)]}[art]
    r = {"schlank": 3.05, "bauch": 4.6, "krug": 4.22}[art]
    sz.gefaess = (x, z, r)
    hh = {"schlank": 3.6, "bauch": 3.0, "krug": 3.8}[art]
    fl = ((lambda p, n: (np.abs(p[..., 1] - hh) < 1.55) & (p[..., 2] > z + 0.8) & (np.abs(p[..., 0] - x) < r * 0.72), etikett),) if etikett is not None else ()
    sz(drehkoerper((x, y, z), prof, 0.1), glas_.mit(flecken=fl + glas_.flecken))
    if siegel is not None:
        sz(huckelig(weich(0.3, walze((x, y + h, z), 1.75 if art != "krug" else 2.1, 0.75, 0.3), kapsel((x + 1.2, y + h, z + 0.9), (x + 1.25, y + h - 1.9, z + 1.05), 0.42, 0.35)), 0.05, 1), siegel)
    else:
        sz(walze((x, y + h + 0.5, z), 1.15, 0.8, 0.2), KORK)
    if frucht:
        frucht(sz)


GRUENGLAS = stoff("#2f5a3c", dunkel=0.09, hell=0.92, glanz=1.0, kuehl=180)
BRAUNGLAS = stoff("#6a3a1a", dunkel=0.1, hell=0.92, glanz=1.0, kuehl=5)
STEINZEUG = stoff("#b09a78", dunkel=0.2, hell=0.98, glanz=0.5, korn=0.5, zelle=0.8, kuehl=30)
STEINBLAU = stoff("#3f5f9a", dunkel=0.14, hell=0.94, glanz=0.5, kuehl=270)


def bierflasche(sz, inhalt, zeichen=None):
    flasche(sz, inhalt, "krug", voll=0.86, h=11.4, etikett=ETIKETT)
    sz(huckelig(walze((8, 8.35, 8), 2.0, 0.6, 0.2), 0.1, 0.7), SAHNE)
    if zeichen:
        zeichen(sz)


@speise("ale", "flasche", neigung=18)
def _():
    sz = Szene()
    bierflasche(sz, stoff("#d9861e", dunkel=0.2, hell=1.0, glanz=0.5, kuehl=10), lambda s: aehre(s, (11.2, 0.4, 12.6), (13.4, 7.6, 11.4), koerner=5))
    return sz


@speise("wheat_beer", "flasche", neigung=18)
def _():
    sz = Szene()
    bierflasche(sz, stoff("#f0bc4c", dunkel=0.28, hell=1.0, glanz=0.4, kuehl=25), lambda s: (aehre(s, (10.8, 0.4, 12.8), (13.6, 8.2, 11.4), koerner=5, grannen=False), aehre(s, (11.0, 0.4, 12.4), (12.0, 7.4, 12.2), koerner=4, grannen=False)))
    return sz


@speise("dark_beer", "flasche", neigung=18)
def _():
    sz = Szene()
    bierflasche(sz, stoff("#4a2414", dunkel=0.09, hell=0.84, glanz=0.6, kuehl=0), lambda s: [beere(s, (x, 0, z), 0.55, stoff("#5a2f18", dunkel=0.1, glanz=0.4)) for x, z in ((12.0, 11.8), (13.0, 11.2), (12.8, 12.6))])
    return sz


@speise("mead", "flasche", neigung=18)
def _():
    sz = Szene()
    flasche(sz, HONIG.mit(glanz=0.6), "bauch", etikett=ETIKETT, verschluss=stoff("#e8b84a", dunkel=0.24, hell=1.0, glanz=0.5))
    wabe = HONIG.mit(hell=0.6, muster=lambda p, n: np.where(np.sin(p[..., 0] * 5.0) * np.sin(p[..., 1] * 5.0) > 0.3, -3.2, 0.6))
    sz(gedreht(kasten((12.8, 1.4, 11.8), (1.6, 1.4, 0.7), 0.2), (12.8, 0, 11.8), y=-20), wabe)
    return sz


@speise("wine", "flasche", neigung=18)
def _():
    sz = Szene()
    wein(sz, GRUENGLAS, frucht=lambda s: trauben(s, (12.4, 0, 11.8), 8, 0.72, breit=1.5))
    return sz


@speise("berry_wine", "flasche", neigung=18)
def _():
    sz = Szene()
    wein(sz, stoff("#7c1c44", dunkel=0.1, hell=0.96, glanz=1.0, kuehl=330), GOLD, frucht=lambda s: [himbeere(s, (x, 0, z), 0.95) for x, z in ((12.2, 11.4), (12.8, 13.0), (13.8, 11.8))])
    return sz


@speise("cider", "flasche", neigung=18)
def _():
    sz = Szene()
    flasche(sz, stoff("#e8b03a", dunkel=0.24, hell=1.0, glanz=0.5, kuehl=20), "bauch", etikett=ETIKETT)
    sz(ohne(ei((12.6, 1.7, 12.0), (1.9, 1.7, 1.9)), kugel((12.6, 3.9, 12.0), 0.8)), TOMATE)
    sz(kapsel((12.6, 3.0, 12.0), (12.9, 4.4, 12.0), 0.2), STIEL, wichtig=1.6)
    blatt(sz, (13.4, 3.9, 12.0), 1.6, 0.9, dreh=10, neig=20)
    return sz


@speise("cane_wine", "flasche", neigung=18)
def _():
    sz = Szene()
    flasche(sz, stoff("#c9d978", dunkel=0.28, hell=1.0, glanz=0.5, kuehl=120), "schlank", etikett=ETIKETT, h=12.4)
    rohr = stoff("#8cc04c", dunkel=0.22, hell=1.0, glanz=0.5, kuehl=140, muster=lambda p, n: np.where(np.abs((p[..., 1] / 2.0 + 50) % 1.0 - 0.5) < 0.09, -2.6, 0.0))
    for x, dz in ((11.6, 0.0), (13.0, 0.8)):
        sz(gedreht(kapsel((x, 0.5, 11.4 + dz), (x, 6.6, 11.4 + dz), 0.72), (x, 0, 11.4), z=-10), rohr)
    return sz


@speise("rum", "flasche", neigung=18)
def _():
    sz = Szene()
    wein(sz, BRAUNGLAS, None, art="krug", h=11.6)
    return sz


@speise("grain_spirit", "flasche", neigung=18)
def _():
    sz = Szene()
    s = STEINZEUG.mit(flecken=(band(5.6, 6.3, STEINBLAU), (lambda p, n: (p[..., 2] > 9) & (np.abs(np.hypot(p[..., 0] - 8, (p[..., 1] - 3.2)) - 1.3) < 0.36), STEINBLAU)))
    wein(sz, s, None, None, "krug", 11.4)
    sz(strang([(5.6, 9.6, 8), (4.0, 9.4, 8), (3.6, 7.6, 8), (4.4, 6.4, 8)], 0.5), STEINZEUG)
    aehre(sz, (11.4, 0.4, 12.6), (13.6, 7.4, 11.4), koerner=5)
    return sz


@speise("brandy", "flasche", neigung=18)
def _():
    sz = Szene()
    flasche(sz, stoff("#b4541a", dunkel=0.16, hell=1.0, glanz=0.7, kuehl=5), "bauch", etikett=ETIKETT, verschluss=WACHS)
    return sz


@speise("fruit_spirit", "flasche", neigung=18)
def _():
    sz = Szene()
    flasche(sz, stoff("#f0f2ea", dunkel=0.44, hell=1.0, glanz=0.6, kuehl=200), "bauch", verschluss=KORK)
    glimmbirne(sz, (8.0, 0.8, 9.6), 1.1, s=stoff("#c9cf52", dunkel=0.26, hell=1.0, glanz=0.4))
    pflaume(sz, (12.6, 0, 11.8), 1.0)
    return sz


@speise("honey_spirit", "flasche", neigung=18)
def _():
    sz = Szene()
    s = STEINZEUG.mit(leiter=stoff("#a8682c", dunkel=0.15, hell=0.95, kuehl=5).leiter, flecken=(band(6.0, 6.7, GOLD),))
    wein(sz, s, stoff("#e8a42a", dunkel=0.22, hell=1.0, glanz=0.8), None, "krug", 11.4)
    wabe = HONIG.mit(hell=0.6, muster=lambda p, n: np.where(np.sin(p[..., 0] * 5.0) * np.sin(p[..., 1] * 5.0) > 0.3, -3.2, 0.6))
    sz(gedreht(kasten((12.8, 1.4, 11.8), (1.5, 1.4, 0.7), 0.2), (12.8, 0, 11.8), y=-20), wabe)
    return sz


@speise("may_punch", "flasche", neigung=18)
def _():
    sz = Szene()
    flasche(sz, stoff("#b8d87a", dunkel=0.3, hell=1.0, glanz=0.5, kuehl=130), "bauch", verschluss=KORK)
    for x, h, d in ((6.6, 2.4, 20), (9.4, 3.8, 130)):
        blatt(sz, (x, h, 11.7), 2.0, 1.1, dreh=d, neig=35)
    for x, h in ((8.2, 1.6), (7.4, 4.4)):
        erdbeere(sz, (x, h, 11.0), 0.62)
    blatt(sz, (9.6, 10.6, 9.0), 2.6, 1.4, dreh=-20, neig=40)
    blatt(sz, (6.4, 10.4, 9.0), 2.4, 1.3, dreh=200, neig=30)
    return sz


@speise("vinegar", "flasche", neigung=18)
def _():
    sz = Szene()
    flasche(sz, stoff("#c98a4a", dunkel=0.2, hell=1.0, glanz=0.6, kuehl=10), "schlank", etikett=ETIKETT, h=11.6)
    return sz


@speise("starfruit_juice", "flasche", neigung=18)
def _():
    sz = Szene()
    flasche(sz, stoff("#f2c42e", dunkel=0.28, hell=1.0, glanz=0.6, kuehl=30), "bauch")
    sternscheibe(sz, (8.6, 3.0, 12.4), 1.5, 0.5, x=78)
    sternscheibe(sz, (13.0, 0.4, 12.2), 1.7, 0.7)
    return sz


@speise("fae_tea", "flasche", neigung=18)
def _():
    sz = Szene()
    flasche(sz, stoff("#f28cc0", dunkel=0.28, hell=1.0, glanz=0.6, kuehl=325), "bauch", verschluss=FEENWEISS)
    for x, h, s in ((6.8, 2.6, BLUETE_W), (9.4, 4.0, BLUETE)):
        m = (x, h, 11.8)
        t = Szene()
        bluete(t, m, 1.2, s)
        for q in t.teile:
            sz(gedreht(q.form, m, x=74), q.stoff, wichtig=q.wichtig)
    bluete(sz, (12.6, 0.1, 12.2), 1.6, BLUETE)
    return sz


# ================================================================== Schüsseln, Törtchen, Kleinigkeiten

@speise("vegetable_stew", "schuessel")
def _():
    sz, rng = Szene(), random.Random(4)
    y, r = schuessel(sz, s=HOLZ, innen=HOLZ_HELL, streif=None)
    fluessig(sz, y, r, KLARE_BRUEHE.mit(hell=-0.4))
    for i, (x, z) in enumerate(((5.2, 6.4), (8.6, 5.2), (11.0, 7.6), (6.2, 9.8), (9.6, 10.4), (7.9, 7.9), (4.4, 8.4))):
        if i % 3 == 0:
            scheibe(sz, (x, y + 0.25, z), 1.05, 0.55, KAROTTE, x=10, z=8, wichtig=1.2)
        elif i % 3 == 1:
            wuerfel(sz, (x, y + 0.05, z), 0.9, KARTOFFEL, dreh=i * 33, neig=10, rund=0.25)
        else:
            sz(huckelig(kugel((x, y + 0.35, z), 0.95), 0.25, 0.5, i), KRAUT)
    for x, z in verteilt(rng, 6, 3.6, 1.6):
        sz(kugel((x, y + 0.3, z), 0.38), stoff("#7fc04c", dunkel=0.22, glanz=0.5), wichtig=1.6)
    garnitur(sz, rng, 5, r - 1, y + 0.5, abstand=1.8)
    return sz


@speise("field_stew", "schuessel")
def _():
    sz, rng = Szene(), random.Random(14)
    y, r = topf(sz, 5.4, 4.6, GUSS, None, None)
    fluessig(sz, y, r, stoff("#a0622c", dunkel=0.16, hell=0.93, glanz=0.7, korn=0.5, zelle=1.2, kuehl=10))
    for i, (x, z) in enumerate(((5.4, 6.6), (9.6, 5.8), (8.0, 10.6))):
        wuerfel(sz, (x, y + 0.2, z), 1.05, FLEISCH, dreh=i * 41, neig=10, rund=0.4)
    for i, (x, z) in enumerate(((7.6, 7.8), (10.8, 8.8), (5.4, 9.4))):
        wuerfel(sz, (x, y + 0.05, z), 0.85, KARTOFFEL if i % 2 else KAROTTE, dreh=i * 33, neig=10, rund=0.25)
    sz(kapsel((9.6, y - 0.4, 8.4), (13.4, y + 4.6, 5.6), 0.42, 0.5), HOLZ_HELL)
    garnitur(sz, rng, 6, r - 1, y + 0.5, abstand=1.6)
    return sz


@speise("ember_chili", "schuessel")
def _():
    sz, rng = Szene(), random.Random(6)
    y, r = napf(sz, "nether")
    sz(huckelig(ei((8, y - 0.5, 8), (r, 1.4, r)), 0.26, 0.7), stoff("#b8341a", dunkel=0.15, hell=0.95, glanz=0.6, korn=1.4, zelle=0.7, kuehl=355))
    for i in range(9):
        x, z = ort(rng, 3.4)
        h = oben(sz, x, z) or y
        bohne(sz, (x, h + 0.1, z), stoff("#6a1f1a", dunkel=0.1, hell=0.85, glanz=0.7), i * 47, 0.75)
    chili(sz, (6.0, y + 0.6, 6.4), 2.8, dreh=20)
    sz(ei((9.6, y + 1.0, 8.8), (1.4, 0.5, 1.1)), SAHNE)
    garnitur(sz, rng, 5, 3.4, y + 0.6, abstand=1.8)
    return sz


@speise("dusk_porridge", "schuessel")
def _():
    sz = Szene()
    y, r = napf(sz, "schatten")
    sz(huckelig(ei((8, y - 0.4, 8), (r, 1.1, r)), 0.12, 0.8), DAEMMERKRUME.mit(glanz=0.4, korn=1.0))
    for x, z in ((6.4, 6.8), (9.4, 6.4), (8.0, 9.2), (10.6, 9.4), (5.6, 9.6)):
        beere(sz, (x, y + 0.2, z), 0.8, SEELE)
    sz(huckelig(ei((8.2, y + 0.75, 7.8), (1.5, 0.3, 1.2)), 0.05, 1), HONIG)
    return sz


@speise("fish_soup", "schuessel")
def _():
    sz, rng = Szene(), random.Random(6)
    y, r = schuessel(sz, s=HOLZ, innen=HOLZ_HELL, streif=None)
    fluessig(sz, y, r, RAHMSUPPE)
    fisch(sz, (7.2, y - 0.3, 6.6), 6.8, stoff("#8aa2b4", dunkel=0.2, hell=1.0, glanz=0.6, kuehl=255), FORELLE_BAUCH, dreh=12, neig=-6)
    for x, z in ((5.4, 10.0), (8.6, 10.8), (11.0, 9.0)):
        scheibe(sz, (x, y + 0.2, z), 0.95, 0.45, KAROTTE, x=8, z=6, wichtig=1.2)
    garnitur(sz, rng, 7, r - 0.8, y + 0.4, abstand=1.4)
    return sz


@speise("rice_pudding", "schuessel")
def _():
    sz = Szene()
    y, r = schuessel(sz)
    sz(huckelig(ei((8, y - 0.4, 8), (r, 1.2, r)), 0.16, 0.5), REIS.mit(leiter=RAHMSUPPE.leiter, korn=1.3))
    zimt = stoff("#a8622c", dunkel=0.2, hell=0.92)
    for i in range(26):
        rng = random.Random(i)
        x, z = ort(rng, 3.0)
        h = oben(sz, x, z) or y
        sz(kugel((x, h, z), 0.22), zimt, wichtig=1.6, kontur=False)
    sz(gedreht(kapsel((6.0, y + 1.1, 8.6), (11.6, y + 1.5, 6.4), 0.42), (8, y, 8)), zimt.mit(hell=0.6))
    beere(sz, (6.8, y + 0.6, 9.6), 0.72, PREISEL)
    beere(sz, (8.2, y + 0.6, 10.4), 0.72, PREISEL)
    return sz


@speise("sea_grape_salad", "schuessel")
def _():
    sz, rng = Szene(), random.Random(6)
    y, r = napf(sz, "meer")
    sz(ei((8, y - 0.4, 8), (r, 1.1, r)), MEERSALAT.mit(hell=-1), kontur=False)
    for i, (x, z) in enumerate(((5.2, 7.2), (10.4, 6.4), (8.4, 10.8))):
        salatblatt(sz, (x, y + 0.35, z), 2.4, s=MEERSALAT, saat=i * 1.7, wellen=6, hoch=0.6)
    s = stoff("#58b86a", dunkel=0.2, hell=1.0, glanz=1.0, kuehl=175)
    for x, z in verteilt(rng, 13, 3.4, 1.2):
        beere(sz, (x, y + 0.5, z), 0.62, s)
    for x, z in ((7.2, 7.0), (10.2, 9.0)):
        wuerfel(sz, (x, y + 1.6, z), 0.6, SAHNE, dreh=x * 30, rund=0.1)
    return sz


@speise("shadow_tuber_stew", "schuessel")
def _():
    sz, rng = Szene(), random.Random(6)
    y, r = napf(sz, "schatten")
    fluessig(sz, y, r, stoff("#6a4f86", dunkel=0.14, hell=0.96, glanz=0.7, kuehl=290))
    for i, (x, z) in enumerate(((5.4, 6.6), (9.4, 5.6), (10.8, 9.0), (7.0, 9.8), (8.0, 7.6))):
        knolle(sz, (x, y - 0.4, z), 0.9, i * 40, halb=i % 2 == 0)
    garnitur(sz, rng, 6, r - 1, y + 0.4, s=SEELE, abstand=1.6)
    return sz


@speise("chaos_bean_stew", "schuessel")
def _():
    sz, rng = Szene(), random.Random(6)
    y, r = napf(sz, "abgrund")
    fluessig(sz, y, r, stoff("#7a3a5c", dunkel=0.13, hell=0.95, glanz=0.8, kuehl=325))
    for i, (x, z) in enumerate(verteilt(rng, 14, 3.9, 1.25)):
        bohne(sz, (x, y + 0.2, z), BOHNEN[i % 5], rng.random() * 180, 0.95)
    return sz


@speise("truffle_ragout", "schuessel")
def _():
    sz, rng = Szene(), random.Random(6)
    y, r = schuessel(sz, s=KUPFER, innen=ZINN, streif=None)
    fluessig(sz, y, r, stoff("#8c5a34", dunkel=0.15, hell=0.93, glanz=0.8, kuehl=10))
    truf = stoff("#3b2a24", dunkel=0.08, hell=0.72, kuehl=0)
    for i, (x, z) in enumerate(((5.6, 6.6), (8.8, 5.6), (10.8, 8.4), (8.6, 10.4), (5.8, 9.8), (8.0, 8.0))):
        scheibe(sz, (x, y + 0.3, z), 1.2, 0.35, truf.mit(flecken=((lambda p, n, k=i: np.abs(rauschen(p, 0.65, k) - 0.5) < 0.09, truf.mit(hell=3.6)),)), x=i * 7 - 20, z=14 - i * 5, wichtig=1.2)
    pilzscheibe(sz, (10.0, y + 0.2, 6.4), 0.9, dreh=40)
    garnitur(sz, rng, 6, r - 1, y + 0.5, abstand=1.6)
    return sz


@speise("cheese_spaetzle", "pfanne")
def _():
    sz, rng = Szene(), random.Random(6)
    y = pfanne(sz, r=5.7)
    sz(huckelig(ei((8, y + 0.2, 8), (4.5, 1.7, 4.5)), 0.3, 0.7), stoff("#efcb62", dunkel=0.28, hell=1.0, glanz=0.5, korn=1.4, zelle=0.6, kuehl=30))
    for i in range(20):
        x, z = ort(rng, 3.8)
        h = oben(sz, x, z) or y
        a = rng.random() * 180
        sz(gedreht(strang([(x - 0.8, h, z), (x, h + 0.25, z + 0.2), (x + 0.8, h, z)], 0.34), (x, h, z), y=a), stoff("#f3d67c", dunkel=0.32, hell=1.0, glanz=0.4, kuehl=35).mit(hell=rng.choice((-0.6, 0.4))))
    for i in range(6):
        x, z = ort(rng, 3.0)
        h = oben(sz, x, z) or y
        sz(bogen((x, h + 0.1, z), 0.75, i * 50, i * 50 + 220, 0.2, n=5), stoff("#b0682c", dunkel=0.18, hell=0.95, glanz=0.4), wichtig=1.4)
    garnitur(sz, rng, 7, 3.4, y + 1.6, abstand=1.4)
    return sz


@speise("meat_pie", "teller", stufen=2)
def _():
    sz = Szene()
    y = holzteller(sz, 6.8)
    pastete(sz, y, KRUSTE.mit(hell=-0.6, korn=0.2))
    for a in (30, 102, 174, 246, 318):
        w = math.radians(a)
        blatt(sz, (8 + math.cos(w) * 2.6, y + 4.6, 8 + math.sin(w) * 2.6), 3.2, 1.7, dreh=a, neig=2, s=KRUSTE.mit(hell=1.6, korn=0.0))
    sz(ring((8, y + 4.75, 8), 0.95, 0.45), KRUSTE.mit(hell=1.6, korn=0.0))
    sz(walze((8, y + 4.5, 8), 0.7, 0.25), BRATENSOSSE)
    return sz


def pastete(sz, y, s, r=5.2, h=4.0, m=M):
    """Eine hohe Pastete aus Mürbteig mit geriffeltem Rand."""
    sz(gewellt(drehkoerper((m[0], y, m[2]), [(0, 0), (r - 0.5, 0), (r, 0.6), (r + 0.1, h - 0.6), (r - 0.1, h), (0, h + 0.5)], 0.25), m, 0.12, 24), s.mit(muster=lambda p, n: (rauschen(p, 1.3, 4) - 0.5) * 2.6))
    sz(gewellt(ring((m[0], y + h, m[2]), r - 0.05, 0.62, 0.9), m, 0.26, 18), s.mit(hell=s.hell + 0.6))


@speise("apple_pie", "teller", stufen=4)
def _():
    sz = Szene()
    y = rundbrett(sz, 6.9, 0.8)
    apfel = stoff("#e8b65a", dunkel=0.26, hell=1.0, glanz=0.8, korn=0.8, kuehl=20)
    st_ = kuchen(sz, y, 5.9, 2.6, KRUSTE, apfel, decke=apfel, wand=0.6)
    for i in range(-2, 3):
        for achse in (0, 1):
            t = i * 2.1
            a = (8 + t, y + 2.75, 8 - 5.4) if achse else (8 - 5.4, y + 2.95, 8 + t)
            b = (8 + t, y + 2.75, 8 + 5.4) if achse else (8 + 5.4, y + 2.95, 8 + t)
            sz(ohne(schnitt(kapsel(a, b, 0.52), walze((8, y + 2.7, 8), 5.6, 2)), st_), KRUSTE.mit(hell=1.0))
    sz(ohne(gewellt(ring((8, y + 2.6, 8), 5.6, 0.66), (8, 0, 8), 0.2, 20), st_), KRUSTE.mit(hell=0.4))
    return sz


@speise("soul_berry_pie", "teller", stufen=4)
def _():
    sz = Szene()
    y = rundbrett(sz, 6.9, 0.8, HOLZ_DUNKEL)
    f = SEELE.mit(hell=-1.0)
    st_ = kuchen(sz, y, 5.9, 2.6, DAEMMERBROT, f, decke=f, wand=0.6)
    for ring_, n in ((4.0, 9), (1.9, 5)):
        for i in range(n):
            a = math.radians(i * 360 / n + 92)
            x, z = 8 + math.cos(a) * ring_, 8 + math.sin(a) * ring_
            if float(st_(np.array([[x, y + 1, z]], np.float32))[0]) > 0.8:
                beere(sz, (x, y + 2.3, z), 0.85, SEELE)
    sz(ohne(gewellt(ring((8, y + 2.6, 8), 5.6, 0.66), (8, 0, 8), 0.2, 20), st_), DAEMMERBROT.mit(hell=0.8))
    return sz


@speise("upside_down_cake", "teller", stufen=4)
def _():
    sz = Szene()
    y = rundbrett(sz, 6.9, 0.8)
    st_ = kuchen(sz, y, 5.8, 3.0, KRUSTE.mit(hell=0.3), KRUME, decke=HONIG.mit(hell=-0.4))
    for ring_, n in ((3.9, 7), (0.0, 1)):
        for i in range(n):
            a = math.radians(i * 360 / n + 96)
            x, z = 8 + math.cos(a) * ring_, 8 + math.sin(a) * ring_
            if float(st_(np.array([[x, y + 1, z]], np.float32))[0]) < 1.1 and ring_:
                continue
            sz(ohne(walze((x, y + 3.1, z), 1.5, 0.35, 0.15), walze((x, y + 3.1, z), 0.55, 1)), stoff("#f6d24a", dunkel=0.3, hell=1.0, glanz=0.7, kuehl=30), wichtig=1.2)
            beere(sz, (x, y + 2.7, z), 0.5, KIRSCHE)
    return sz


@speise("float_berry_tart", "teller")
def _():
    sz = Szene()
    y = tell(sz, "end", 6.2)
    sz(gewellt(drehkoerper((8, y, 8), [(0, 0), (3.4, 0), (4.7, 2.4), (4.2, 2.4), (3.2, 0.7), (0, 0.7)], 0.12), (8, 0, 8), 0.24, 16), KRUSTE.mit(hell=0.4))
    sz(ei((8, y + 1.7, 8), (4.0, 0.9, 4.0)), SAHNE)
    for i in range(7):
        a = math.radians(i * 360 / 7)
        beere(sz, (8 + math.cos(a) * 2.6, y + 1.9, 8 + math.sin(a) * 2.6), 0.95, SCHWEBE)
    beere(sz, (8, y + 3.2, 8), 1.0, SCHWEBE)
    blatt(sz, (8.6, y + 4.9, 8.4), 1.7, 0.9, dreh=30, neig=20, s=MINZE)
    return sz


@speise("fae_pancakes", "teller")
def _():
    sz = Szene()
    y = tell(sz, "feen", 6.7)
    rosa = stoff("#f0aac8", dunkel=0.3, hell=1.0, korn=0.6, zelle=1.4, kuehl=325)
    for i in range(4):
        sz(walze((8 + (i % 2) * 0.35 - 0.15, y + 0.5 + i * 0.98, 8), 4.6 - i * 0.1, 0.46, 0.42), rosa.mit(muster=lambda p, n: np.where(np.abs(n[..., 1]) < 0.55, 1.8, 0.0)))
    o = y + 3.95
    sz(huckelig(weich(0.7, ei((8, o + 0.1, 8), (3.2, 0.38, 3.0)), kapsel((10.4, o, 10.0), (11.6, o - 2.0, 11.0), 0.55, 0.5), kapsel((6.6, o, 10.8), (6.4, o - 2.6, 12.2), 0.55, 0.5)), 0.05, 1), HONIG)
    for x, z in ((7.0, 7.2), (9.2, 7.6), (8.0, 9.2)):
        beere(sz, (x, o + 0.2, z), 0.8, FEENBEERE)
    bluete(sz, (12.6, y + 0.3, 10.8), 1.3, BLUETE_W)
    return sz


@speise("glimmer_cupcake", "teller", neigung=26)
def _():
    sz, rng = Szene(), random.Random(5)
    sz(gewellt(drehkoerper((8, 0, 8), [(0, 0), (3.2, 0), (4.8, 4.8), (0, 4.8)], 0.1), (8, 0, 8), 0.2, 18), stoff("#6fc4e0", dunkel=0.22, hell=1.0, kuehl=240, muster=lambda p, n: np.sin(np.arctan2(p[..., 2] - 8, p[..., 0] - 8) * 18) * 1.0))
    for i, (h, r) in enumerate(((5.2, 4.4), (7.0, 3.5), (8.7, 2.5), (10.2, 1.4))):
        sz(ring((8, h, 8), r * 0.62, r * 0.42, 1.0), FEENBEERE.mit(leiter=stoff("#f7a9d2", dunkel=0.34, hell=1.0, kuehl=325).leiter, glanz=0.4, eigen=0))
        sz(walze((8, h - 0.4, 8), r * 0.7, 0.9), stoff("#f7a9d2", dunkel=0.34, hell=1.0, kuehl=325), kontur=False)
    for i in range(10):
        a, h = i * 2.4, 5.2 + i * 0.5
        r = 4.4 - i * 0.32
        sz(kugel((8 + math.cos(a) * r, h + 0.6, 8 + math.sin(a) * r), 0.32), (STERNFRUCHT, SEELE, SAHNE)[i % 3], wichtig=2.2, kontur=False)
    kirsche(sz, (8, 11.6, 8), 1.2)
    return sz


@speise("gingerbread", "teller", neigung=60)
def _():
    sz, rng = Szene(), random.Random(5)
    s = stoff("#9a5426", dunkel=0.15, hell=0.93, korn=0.5, zelle=0.9, kuehl=5)
    herz(sz, (8, 1.0, 8), 6.2, 2.0, s, 0.6)
    aussen = Szene()
    herz(aussen, (8, 1.0, 8), 6.2, 2.0, s, 0.6)
    f = aussen.teile[0].form
    # Zuckerguss am Rand: Punkte entlang des Umrisses
    r = 5.2
    pts = [(0, r * 1.05), (-r * 0.98, r * 0.02), (-r * 1.02, -r * 0.5), (-r * 0.62, -r * 0.9), (-r * 0.2, -r * 0.8), (0, -r * 0.45), (r * 0.2, -r * 0.8), (r * 0.62, -r * 0.9), (r * 1.02, -r * 0.5), (r * 0.98, r * 0.02)]
    umf = pts + pts[:1]
    for i in range(len(umf) - 1):
        (ax, az), (bx, bz) = umf[i], umf[i + 1]
        n = max(1, int(math.hypot(bx - ax, bz - az) / 1.25))
        for k in range(n):
            x, z = 8 + ax + (bx - ax) * k / n, 8 + az + (bz - az) * k / n
            sz(ei((x, 2.1, z), (0.5, 0.4, 0.5)), ZUCKER, wichtig=1.8, kontur=False)
    herz(sz, (8, 2.0, 7.4), 2.0, 0.5, stoff("#d8303c", dunkel=0.18, hell=0.98, glanz=0.6), 0.15)
    for a in (20, 160):
        w = math.radians(a)
        blatt(sz, (8 + math.cos(w) * 3.0, 2.1, 8.4 + math.sin(w) * 1.6), 1.7, 0.9, dreh=a, neig=2)
    return sz


@speise("star_candy", "frucht", neigung=44)
def _():
    sz = Szene()
    s = stoff("#9ccaf6", dunkel=0.26, hell=1.0, glanz=1.0, kuehl=270)
    stern(sz, (7.6, 1.4, 7.6), 6.6, 2.4, s.mit(flecken=((lambda p, n: np.hypot(p[..., 0] - 7.6, p[..., 2] - 7.6) < 1.5, stoff("#ffe48a", dunkel=0.4, hell=1.0, eigen=0.5)),)), innen=0.5, wichtig=1)
    stern(sz, (13.0, 0.6, 12.6), 2.0, 1.0, s, innen=0.5)
    stern(sz, (2.8, 0.5, 12.8), 1.5, 0.8, s, innen=0.5, dreh=-60)
    return sz


@speise("pilgrim_ration", "frucht")
def _():
    sz = Szene()
    sz(huckelig(kasten((8, 2.6, 8), (5.6, 2.6, 4.2), 1.3), 0.12, 1.5), KRAUT.mit(leiter=stoff("#4c7a34", dunkel=0.14, hell=0.94, glanz=0.3, kuehl=165).leiter, muster=lambda p, n: np.where(np.abs(np.sin((p[..., 0] - 8) * 0.9 + np.abs(p[..., 2] - 8) * 0.8)) < 0.12, 1.8, 0.0)))
    for f in (kasten((8, 2.6, 8), (0.42, 2.85, 4.45), 0.3), kasten((8, 2.6, 8), (5.85, 2.85, 0.42), 0.3)):
        sz(f, BAND.mit(hell=0.8))
    sz(vereint(ring((7.0, 5.5, 8), 0.9, 0.32), ring((9.0, 5.5, 8), 0.9, 0.32)), BAND.mit(hell=0.8))
    brotscheibe(sz, (12.6, 2.4, 12.0), 2.2, 2.0, 0.8, x=-24, y=-16)
    return sz


@speise("fish_roll", "laib")
def _():
    sz = Szene()
    br = KRUSTE.mit(hell=0.3, glanz=0.3)
    unten = schnitt(ei((8, 2.2, 8), (6.2, 2.4, 4.0)), halbraum((8, 2.3, 8), (0, 1, 0)), halbraum((8, 0.1, 8), (0, -1, 0)))
    sz(unten, br)
    salatblatt(sz, (8, 2.7, 8.6), 4.9, 0.4, saat=1, wellen=8, hoch=0.4)
    filet(sz, (8, 2.7, 9.0), 11.6, 4.6, 1.2, HELL_FISCH, haut=stoff("#7d8ea0", dunkel=0.2, hell=0.96, glanz=0.7, kuehl=260))
    for x in (5.6, 8.2, 10.8):
        zwiebelring(sz, (x, 4.2, 11.0), 1.0, 0.24, ZWIEBEL_ROT, x=20)
    oben_ = schnitt(ei((8, 4.2, 7.4), (6.2, 3.4, 4.0)), halbraum((8, 4.4, 7.4), (0, -1, 0)))
    sz(gedreht(oben_, (8, 4.4, 4.0), x=-7), br)
    return sz


@speise("sushi", "frucht")
def _():
    sz = Szene()
    for x, z, f in ((4.6, 7.0, LACHS), (11.4, 6.6, GURKE), (8.0, 11.6, THUN)):
        maki(sz, (x, 0, z), f, 3.1, 1.9)
    return sz


@speise("roasted_shadow_tuber", "frucht")
def _():
    sz = Szene()
    s = KNOLLE.mit(muster=lambda p, n: (rauschen(p, 1.0, 5) - 0.6) * 4.6)
    knolle(sz, (8, 0, 7.4), 3.7, 24, s=s)
    f = ei((8, 7.2, 7.4), (3.0, 2.0, 0.9))
    t = sz.teile.pop()
    sz(ohne(t.form, gedreht(f, (8, 0, 7.4), y=24)), t.stoff.mit(flecken=((lambda p, n: gedreht(dicker(f, 0.5), (8, 0, 7.4), y=24)(p) < 0, DAEMMERKRUME.mit(hell=0.8)),)))
    sz(ei((8, 6.0, 7.4), (1.4, 0.8, 0.9)), BUTTER)
    return sz


@speise("salted_potatoes", "teller")
def _():
    sz, rng = Szene(), random.Random(3)
    y = holzteller(sz, 6.6)
    for i, (x, z, h) in enumerate(((5.0, 6.4, 0), (9.0, 5.6, 0), (11.2, 8.8, 0), (5.6, 10.2, 0), (9.0, 10.6, 0), (7.6, 7.8, 1.5))):
        sz(huckelig(ei((x, y + 1.2 + h, z), (1.75, 1.35, 1.45)), 0.08, 1.0, i), KARTOFFEL)
    for x, z in verteilt(rng, 12, 4.4, 1.0):
        h = oben(sz, x, z)
        if h and h > y + 1:
            sz(kasten((x, h + 0.1, z), (0.24, 0.2, 0.24), 0.05), SALZ, wichtig=2.2, kontur=False)
    garnitur(sz, rng, 7, 4.2, y + 2.2, abstand=1.5)
    return sz


@speise("fungus_skewer", "spiess", neigung=48)
def _():
    sz = Szene()
    def kappe(farbe):
        return lambda s, m, w: s(gedreht(schnitt(ei((m[0], m[1] - 0.3, m[2]), (1.3, 1.5, 1.4)), kasten(m, (0.85, 3, 3))), m, y=-w), farbe.mit(muster=lambda p, n: np.where(np.abs(((p[..., 0] - p[..., 2]) / 1.5 + 30) % 1.0 - 0.5) < 0.12, -3, 0.4)))
    zw = lambda s, m, w: scheibe(s, m, 1.2, 0.7, ZWIEBEL_ROT.mit(muster=lambda p, n, c=_v(m): np.sin(np.linalg.norm(p - c, axis=-1) * 6) * 1.2), z=90, y=-w)
    spiess(sz, (1.2, 1.5, 14.0), (14.8, 1.5, 1.6), [kappe(KARMESIN), zw, kappe(WIRR), kappe(KARMESIN), zw, kappe(WIRR)], HOLZ_DUNKEL)
    return sz


@speise("candy_apple", "spiess", neigung=14)
def _():
    sz = Szene()
    f = lambda p: ei((8, 4.6, 8), (4.7, 4.5, 4.7))(p) - np.cos(np.arctan2(p[..., 2] - 8, p[..., 0] - 8) * 5) * 0.12
    sz(ohne(f, kugel((8, 10.4, 8), 1.6)), stoff("#d8102c", dunkel=0.14, hell=1.0, glanz=1.0, kuehl=345))
    sz(kapsel((8, 8.2, 8), (8.6, 15.4, 8), 0.52), HOLZ_HELL)
    sz(huckelig(walze((8, 0.35, 8), 3.4, 0.35, 0.2), 0.1, 1), stoff("#d8102c", dunkel=0.14, hell=1.0, glanz=1.0, kuehl=345).mit(hell=-0.8))
    return sz


@speise("candied_almonds", "frucht", neigung=20)
def _():
    sz, rng = Szene(), random.Random(4)
    streif = stoff("#e8ddc4", dunkel=0.32, hell=1.0, kuehl=30, flecken=((lambda p, n: np.sin(np.arctan2(p[..., 2] - 8, p[..., 0] - 8) * 8) > 0.25, stoff("#b83a34", dunkel=0.16, hell=0.95)),))
    sz(drehkoerper((8, 0, 8), [(0, 0), (0.5, 0), (4.4, 8.6), (3.9, 8.7), (0, 1.2)], 0.1), streif)
    sz(ei((8, 8.2, 8), (3.7, 1.3, 3.7)), stoff("#8a4a24", dunkel=0.12), kontur=False)
    kar = stoff("#8c4218", dunkel=0.12, hell=0.95, glanz=0.8, korn=1.2, zelle=0.6, kuehl=5)
    for i in range(11):
        x, z = ort(rng, 3.0)
        mandel(sz, (x, 9.4 + rng.random() * 1.4, z), rng.random() * 180, 1.35, kar)
    return sz
