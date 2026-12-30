"""Minecrafts eigenes Essen, neu gezeichnet: dieselben Umrisse, an denen man es erkennt, aber im Stil der Mod."""
from __future__ import annotations

import math
import random

import numpy as np

from speisen import *  # noqa: F401,F403
from speisen import _v
from speisen_oberwelt import BRATENSOSSE, HELL_FISCH, HONIG, KLARE_BRUEHE, RAHMSUPPE, SCHWARZ, ZUCKER, garnitur, mandel
from speisen_vorrat import BAND, LEINEN, MEHL, ROH, ROHFETT, aehre, keule, trauben
from speisen_welten import CHORUS, chorusfrucht, kuerbis, sterne
from tafel import speise as _speise


def speise(name, halt="frucht", **k):
    return _speise(name, halt, ziel="minecraft", **k)


APFELROT = stoff("#d02a26", dunkel=0.14, hell=1.0, glanz=0.9, kuehl=350)


def apfel(sz, s, m=M, g=1.0, blattstoff=KRAUT, stiel=STIEL):
    x, y, z = m
    f = lambda p: ei((x, y + 5.0 * g, z), (5.6 * g, 5.1 * g, 5.6 * g))(p) - np.cos(np.arctan2(p[..., 2] - z, p[..., 0] - x) * 5) * 0.16 * g * np.clip((5.0 * g + y - p[..., 1]) / 3, 0, 1)
    sz(ohne(f, kugel((x, y + 11.8 * g, z), 2.7 * g)), s)
    sz(strang([(x, y + 8.4 * g, z), (x + 0.2 * g, y + 11.0 * g, z), (x + 1.0 * g, y + 12.6 * g, z)], 0.5 * g, 0.42 * g), stiel)
    blatt(sz, (x + 3.0 * g, y + 11.4 * g, z + 0.4), 4.4 * g, 2.3 * g, dreh=-8, neig=20, s=blattstoff)


@speise("apple", neigung=16)
def _():
    sz = Szene()
    gelb = lambda p, n: (rauschen(p * _v((1.0, 0.35, 1.0)), 1.6, 5) > 0.66) & (p[..., 1] > 5.5)
    apfel(sz, APFELROT.mit(flecken=((gelb, APFELROT.mit(hell=1.8)),)))
    return sz


@speise("golden_apple", neigung=16)
def _():
    sz = Szene()
    apfel(sz, GOLD, blattstoff=GOLD.mit(hell=-1.2), stiel=GOLD.mit(hell=-2))
    return sz


@speise("enchanted_golden_apple", neigung=16)
def _():
    sz = Szene()
    apfel(sz, GOLD.mit(hell=0.4), blattstoff=GOLD.mit(hell=-1.2), stiel=GOLD.mit(hell=-2))
    return sz


@speise("melon_slice", neigung=14)
def _():
    sz = Szene()
    c = (8, 12.6, 8)
    f = schnitt(walze(c, 40, 40), gedreht(walze(c, 10.4, 1.7, 0.2), c, x=90), halbraum(c, (0, 1, 0)))
    r = lambda p: np.hypot(p[..., 0] - c[0], p[..., 1] - c[1])
    a = lambda p: np.arctan2(p[..., 1] - c[1], p[..., 0] - c[0])
    kerne = lambda p, n: (np.abs(r(p) - 5.4) < 0.62) & (np.abs(np.sin(a(p) * 9)) > 0.9) | (np.abs(r(p) - 7.4) < 0.55) & (np.abs(np.sin(a(p) * 11 + 0.6)) > 0.92)
    sz(f, stoff("#ef4a3c", dunkel=0.2, hell=0.98, glanz=0.4, korn=0.4, kuehl=355).mit(flecken=((lambda p, n: r(p) > 9.6, GURKE.mit(muster=lambda p, n: np.sin(a(p) * 26) * 1.6)), (lambda p, n: r(p) > 8.8, stoff("#e3eeb0", dunkel=0.34, hell=1.0)), (kerne, SCHWARZ))))
    return sz


@speise("sweet_berries", neigung=20)
def _():
    sz = Szene()
    s = stoff("#c0202c", dunkel=0.14, hell=0.98, glanz=1.0, kuehl=350)
    for x, z, h, g in ((5.0, 8.6, 0, 2.2), (10.8, 8.0, 0.2, 2.3), (8.0, 10.8, 0, 1.9)):
        beere(sz, (x, h, z), g, s, krone=True)
    for x, dx in ((5.0, 1.8), (10.8, -1.6), (8.0, 0.2)):
        sz(strang([(x, 4.2, 8.4), (x + dx * 0.6, 7.0, 8.2), (8.2, 9.6, 8)], 0.36), STIEL)
    blatt(sz, (11.0, 10.4, 8.2), 5.0, 2.8, dreh=-12, neig=18)
    blatt(sz, (5.4, 10.6, 8.0), 4.6, 2.6, dreh=192, neig=20)
    return sz


@speise("glow_berries", neigung=18)
def _():
    sz = Szene()
    s = stoff("#f7a92c", dunkel=0.28, hell=1.0, glanz=0.9, kuehl=15, eigen=0.35)
    for x, z, h, g in ((5.2, 8.6, 0.4, 2.3), (10.4, 9.0, 0.0, 2.4), (8.2, 7.6, 5.0, 2.0)):
        beere(sz, (x, h, z), g, s.mit(flecken=((lambda p, n, yy=h + g * 1.5: p[..., 1] > yy + g * 0.25, KRAUT.mit(hell=0.4)),)))
    sz(strang([(8.2, 8.8, 7.6), (8.6, 11.4, 7.6), (7.8, 13.8, 7.6)], 0.4), STIEL)
    blatt(sz, (10.4, 11.8, 7.8), 4.0, 2.0, dreh=-12, neig=18)
    return sz


@speise("chorus_fruit", neigung=22)
def _():
    sz = Szene()
    chorusfrucht(sz, (7.4, 0, 8), 3.6)
    return sz


def moehre(sz, s, laub=KRAUT):
    a, b = (4.0, 1.4, 12.4), (10.6, 3.0, 5.6)
    sz(kapsel(a, b, 0.5, 2.6), s.mit(muster=lambda p, n: np.where(np.abs(np.sin((p[..., 0] - p[..., 2]) * 1.25)) < 0.16, -1.8, 0.0)))
    for dx, dy, dz in ((0.6, 2.2, -3.2), (2.6, 1.0, -2.2), (3.4, 2.6, -0.8), (2.2, 4.0, -2.0)):
        m = (11.6, 4.0, 4.6)
        e = (m[0] + dx, m[1] + dy, m[2] + dz)
        sz(strang([m, ((m[0] + e[0]) / 2, (m[1] + e[1]) / 2 + 0.6, (m[2] + e[2]) / 2), e], 0.7, 0.8), laub.mit(hell=dx * 0.3 - 0.6), wichtig=1.1)


@speise("carrot", neigung=46)
def _():
    sz = Szene()
    moehre(sz, KAROTTE)
    return sz


@speise("golden_carrot", neigung=46)
def _():
    sz = Szene()
    moehre(sz, GOLD, GOLD.mit(hell=-1.0))
    return sz


SCHALE = stoff("#c99a54", dunkel=0.2, hell=0.98, korn=0.6, zelle=0.9, kuehl=20)


def kartoffel(sz, s, augen=True):
    f = huckelig(weich(1.4, ei((7.0, 4.2, 8.4), (4.7, 4.1, 3.9)), ei((10.2, 4.4, 7.0), (3.9, 3.7, 3.5))), 0.22, 1.7, 3)
    sz(f, s)
    if augen:
        for x, z in ((5.0, 9.6), (8.6, 7.4), (11.6, 8.4), (7.6, 10.8)):
            h = oben(sz, x, z)
            if h:
                sz(ei((x, h, z), (0.55, 0.3, 0.4)), s.mit(hell=-3), wichtig=1.8)


@speise("potato", neigung=34)
def _():
    sz = Szene()
    kartoffel(sz, SCHALE)
    return sz


@speise("poisonous_potato", neigung=34)
def _():
    sz = Szene()
    kartoffel(sz, SCHALE.mit(leiter=stoff("#a9ae4c", dunkel=0.17, hell=0.98, kuehl=130).leiter, flecken=((lambda p, n: rauschen(p, 1.5, 9) > 0.64, stoff("#6f9a3a", dunkel=0.17, hell=0.95, kuehl=150)),)))
    for x, z in ((6.0, 7.0), (10.6, 6.4)):
        h = oben(sz, x, z) or 7
        sz(strang([(x, h - 0.2, z), (x + 0.4, h + 1.4, z), (x + 1.3, h + 2.0, z)], 0.42, 0.3), stoff("#d6e08a", dunkel=0.28, hell=1.0), wichtig=1.4)
    return sz


@speise("baked_potato", neigung=34)
def _():
    sz = Szene()
    s = stoff("#a8662c", dunkel=0.15, hell=0.95, korn=0.9, zelle=0.9, kuehl=10)
    f = huckelig(ei((8, 4.2, 8), (6.4, 4.2, 4.6)), 0.2, 1.6, 3)
    kerbe = gedreht(ei((8, 8.8, 8), (4.9, 3.0, 1.25)), (8, 0, 8), y=-12)
    sz(ohne(f, kerbe), s.mit(flecken=((lambda p, n: kerbe(p) < 0.5, KARTOFFEL.mit(hell=1.0)),)))
    sz(gedreht(kasten((8, 7.3, 8), (1.6, 0.8, 1.1), 0.3), (8, 7, 8), y=14, z=8), BUTTER)
    return sz


@speise("beetroot", neigung=22)
def _():
    sz = Szene()
    s = stoff("#a3203e", dunkel=0.12, hell=0.95, glanz=0.6, kuehl=340)
    sz(weich(1.2, kugel((8, 5.0, 8), 4.3), kapsel((8, 2.0, 8), (7.2, 0.0, 8.8), 1.0, 0.24)), s.mit(muster=lambda p, n: np.sin(p[..., 1] * 2.2) * 0.5))
    for i, (dx, dz) in enumerate(((-3.4, 0.4), (-1.2, -0.6), (1.3, 0.6), (3.6, -0.2))):
        sz(strang([(8, 8.6, 8), (8 + dx * 0.5, 11.0, 8 + dz * 0.5)], 0.5), s.mit(hell=0.8))
        blatt(sz, (8 + dx * 0.95, 12.6 - abs(dx) * 0.35, 8 + dz), 3.6, 2.3, dreh=0 if dx > 0 else 180, neig=58 - abs(dx) * 7, s=KRAUT.mit(hell=(i % 2) * 0.6 - 0.2))
    return sz


@speise("dried_kelp", neigung=50)
def _():
    sz = Szene()
    s = stoff("#33422c", dunkel=0.08, hell=0.72, glanz=0.35, korn=0.8, zelle=0.8, kuehl=170)
    for i, (d, h) in enumerate(((16, 0.5), (-14, 1.2), (4, 1.9))):
        m = (8, h, 8)
        f = lambda p, mm=_v(m), k=i: np.maximum(np.maximum(np.abs(p[..., 0] - 8) - 5.8, np.abs(p[..., 2] - 8) - 4.2 - np.sin(p[..., 0] * 1.6 + k) * 0.4), np.abs(p[..., 1] - mm[1] - np.sin(p[..., 0] * 0.8 + k) * 0.3) - 0.34) * 0.75
        sz(gedreht(f, m, y=d), s.mit(hell=i * 0.6 - 0.4, muster=lambda p, n: np.where(np.abs(np.sin(p[..., 2] * 1.5)) < 0.13, 1.2, 0.0)))
    return sz


# ================================================================== Fleisch

def steak(sz, fl, fett, gar=False):
    """Ein Steak mit Fettrand und Knochenstück."""
    um = [(-5.8, 0.4), (-4.4, -3.0), (-0.6, -4.2), (3.4, -3.6), (5.8, -0.8), (5.0, 2.4), (1.6, 3.6), (-2.6, 4.4)]
    f = vieleck((8, 1.7, 8), um, 1.7, 1.0)
    kern = vieleck((8, 1.7, 8), [(x * 0.84, z * 0.82) for x, z in um], 9, 0.6)
    marmor = lambda p, n: np.abs(rauschen(p, 1.9, 5) - 0.5) < (0.03 if gar else 0.045)
    streifen_ = (lambda p, n: (np.abs(((p[..., 0] + p[..., 2] * 0.7) / 2.4 + 50) % 1.0 - 0.5) < 0.13) & (n[..., 1] > 0.5), stoff("#2e140c", dunkel=0.06, hell=0.5)) if gar else None
    fl_ = ((lambda p, n: kern(p) > 0, fett), (marmor, fett.mit(hell=-0.6)))
    sz(huckelig(f, 0.12, 1.6), fl.mit(flecken=((streifen_,) if gar else ()) + fl_))


@speise("beef", neigung=50)
def _():
    sz = Szene()
    steak(sz, ROH, ROHFETT)
    return sz


@speise("cooked_beef", neigung=50)
def _():
    sz = Szene()
    steak(sz, stoff("#7c3e22", dunkel=0.11, hell=0.9, glanz=0.8, korn=0.5, kuehl=0), stoff("#d9a05c", dunkel=0.2, hell=1.0, glanz=0.7, kuehl=10), True)
    return sz


def kotelett(sz, fl, fett, gar=False):
    um = [(-3.4, 3.8), (-4.8, 0.2), (-2.8, -3.6), (1.6, -4.4), (5.0, -1.8), (4.6, 2.0), (1.4, 4.4)]
    f = vieleck((9, 1.8, 7.2), um, 1.8, 1.0)
    kern = vieleck((9, 1.8, 7.2), [(x * 0.8, z * 0.8) for x, z in um], 9, 0.6)
    st_ = (lambda p, n: (np.abs(((p[..., 0] - p[..., 2] * 0.8) / 2.3 + 50) % 1.0 - 0.5) < 0.13) & (n[..., 1] > 0.5), stoff("#4a200e", dunkel=0.08, hell=0.55)) if gar else None
    sz(huckelig(f, 0.1, 1.5), fl.mit(flecken=((st_,) if gar else ()) + ((lambda p, n: kern(p) > 0, fett),)))
    sz(strang([(7.0, 1.9, 10.0), (4.6, 1.9, 12.0), (2.6, 1.9, 13.8)], 0.95, 0.72), KNOCHEN)
    sz(vereint(kugel((2.0, 2.4, 13.4), 1.0), kugel((2.8, 1.6, 14.4), 1.0)), KNOCHEN)


@speise("porkchop", neigung=48)
def _():
    sz = Szene()
    kotelett(sz, stoff("#ee8f8c", dunkel=0.24, hell=1.0, glanz=0.5, korn=0.4, kuehl=350), ROHFETT)
    return sz


@speise("cooked_porkchop", neigung=48)
def _():
    sz = Szene()
    kotelett(sz, stoff("#cf8f56", dunkel=0.19, hell=0.98, glanz=0.7, korn=0.5, kuehl=10), stoff("#a45c2a", dunkel=0.15, hell=0.95, glanz=0.8, kuehl=5), True)
    return sz


@speise("mutton", neigung=36)
def _():
    sz = Szene()
    lammkeule(sz, stoff("#b8303a", dunkel=0.14, hell=0.96, glanz=0.5, kuehl=345), True)
    return sz


@speise("cooked_mutton", neigung=36)
def _():
    sz = Szene()
    lammkeule(sz, stoff("#8a4a28", dunkel=0.12, hell=0.92, glanz=0.8, korn=0.6, zelle=1.4, kuehl=0))
    return sz


def lammkeule(sz, s, roh=False):
    f = weich(1.4, ei((9.8, 4.0, 6.4), (4.6, 3.8, 3.4)), ei((7.4, 3.4, 8.8), (3.2, 2.9, 2.8)), kapsel((6.0, 3.0, 10.0), (4.6, 2.6, 11.6), 1.6, 1.0))
    schnitt_ = halbraum((12.6, 4, 4.0), (0.72, 0.1, -0.7))
    fl = ((lambda p, n: (schnitt_(p) > -0.4) & (np.abs(rauschen(p, 1.4, 5) - 0.5) < 0.06), ROHFETT), (lambda p, n: (np.abs(rauschen(p * _v((1, 2.0, 1)), 1.6, 8) - 0.5) < 0.05), ROHFETT)) if roh else ()
    sz(schnitt(f, schnitt_), s.mit(flecken=fl, muster=lambda p, n: (rauschen(p, 1.4, 4) - 0.5) * 1.8))
    sz(vereint(kapsel((4.6, 2.6, 11.6), (2.8, 2.4, 13.4), 0.72), kugel((2.0, 3.1, 13.4), 0.98), kugel((2.9, 2.0, 14.3), 0.98)), KNOCHEN)


@speise("chicken", neigung=34)
def _():
    sz = Szene()
    s = stoff("#f3c2ae", dunkel=0.3, hell=1.0, glanz=0.5, kuehl=355)
    haehnchen(sz, (8.6, 0, 8), s, g=1.3, dreh=-22)
    return sz


@speise("cooked_chicken", neigung=34)
def _():
    sz = Szene()
    haehnchen(sz, (8.6, 0, 8), BRATEN, g=1.3, dreh=-22)
    return sz


def kaninchen(sz, s):
    f = weich(1.0, ei((7.0, 3.0, 8.2), (4.0, 2.5, 2.2)), ei((10.8, 3.2, 7.0), (2.9, 2.6, 2.5)))
    beine = [weich(0.6, kapsel((11.6, 3.4, 6.0 + k * 0.4), (14.2, 1.6, 8.0 + k * 2.6), 1.5, 0.6), kugel((11.6, 3.2, 6.8), 1.5)) for k in (-1, 1)]
    vorn = [kapsel((4.6, 2.6, 8.6), (2.2, 1.2, 9.6 + k * 1.8), 1.0, 0.5) for k in (-1, 1)]
    for g in [f] + beine + vorn:
        sz(g, s)
    for k in (-1, 1):
        sz(kapsel((14.2, 1.6, 8.0 + k * 2.6), (15.2, 1.2, 8.8 + k * 2.9), 0.5), KNOCHEN)
        sz(kapsel((2.2, 1.2, 9.6 + k * 1.8), (1.2, 1.0, 10.0 + k * 2.0), 0.42), KNOCHEN)


@speise("rabbit", neigung=44)
def _():
    sz = Szene()
    kaninchen(sz, stoff("#eaa48e", dunkel=0.24, hell=1.0, glanz=0.5, kuehl=350, muster=lambda p, n: (rauschen(p, 1.2, 4) - 0.5) * 1.6))
    return sz


@speise("cooked_rabbit", neigung=44)
def _():
    sz = Szene()
    kaninchen(sz, BRATEN.mit(muster=lambda p, n: (rauschen(p, 1.3, 4) - 0.5) * 2.2))
    return sz


@speise("rotten_flesh", neigung=46)
def _():
    sz = Szene()
    s = stoff("#8c4a30", dunkel=0.12, hell=0.9, glanz=0.5, korn=1.0, zelle=0.9, kuehl=350)
    gruen = stoff("#7c8a3c", dunkel=0.15, hell=0.92, glanz=0.4, kuehl=130)
    f = huckelig(weich(1.0, ei((7.0, 1.8, 7.4), (4.8, 1.7, 3.4)), ei((10.6, 1.7, 9.6), (3.4, 1.6, 2.8)), ei((5.4, 1.4, 11.0), (2.4, 1.3, 1.9))), 0.4, 1.5, 3)
    loch = vereint(kugel((8.4, 3.4, 9.6), 1.2), kugel((5.2, 3.2, 8.0), 0.9))
    sz(ohne(f, loch), s.mit(flecken=((lambda p, n: rauschen(p, 1.7, 9) > 0.62, gruen),)))
    sz(kapsel((9.6, 2.6, 6.4), (13.6, 3.2, 4.0), 0.6), KNOCHEN.mit(hell=-0.8))
    return sz


@speise("spider_eye", neigung=20)
def _():
    sz = Szene()
    s = stoff("#8e1f2c", dunkel=0.1, hell=0.9, glanz=0.9, kuehl=345)
    sz(kugel((8, 5.6, 7.6), 5.2), s.mit(muster=lambda p, n: np.where(np.abs(rauschen(p, 1.7, 5) - 0.5) < 0.05, 2.4, 0)))
    m = (7.2, 6.4, 11.4)
    sz(kugel(m, 2.6), stoff("#e8452c", dunkel=0.2, hell=1.0, glanz=1.0, kuehl=355))
    sz(ei((7.0, 6.6, 13.4), (0.8, 1.5, 0.9)), SCHWARZ.mit(glanz=1.0), wichtig=1.5)
    for x, y_, z in ((11.8, 7.6, 10.2), (4.0, 9.4, 9.4)):
        sz(kugel((x, y_, z), 1.0), stoff("#e8452c", dunkel=0.2, hell=1.0, glanz=1.0, kuehl=355), wichtig=1.3)
    return sz


# ================================================================== Fisch

KABELJAU = stoff("#a08a62", dunkel=0.17, hell=0.96, glanz=0.6, kuehl=60)
KABELJAU_B = stoff("#e6dcc4", dunkel=0.32, hell=1.0, glanz=0.5, kuehl=40)
SALM = stoff("#b8504a", dunkel=0.15, hell=0.96, glanz=0.6, kuehl=345)
SALM_B = stoff("#d8c6b4", dunkel=0.28, hell=1.0, glanz=0.5, kuehl=30)


def _fisch(name, s, b, gar=False, **k):
    @speise(name, neigung=60)
    def f():
        sz = Szene()
        fisch(sz, (8.0, 0.2, 8.0), 16.0, s, b, dreh=36, dick=1.1, hoch=k.get("hoch", 0.9), marken=gar)
        return sz
    return f


_fisch("cod", KABELJAU, KABELJAU_B)
_fisch("cooked_cod", stoff("#d9a052", dunkel=0.2, hell=0.99, glanz=0.6, korn=0.4, kuehl=15), stoff("#f2d9a0", dunkel=0.3, hell=1.0, glanz=0.5, kuehl=30), True)
_fisch("salmon", SALM, SALM_B, hoch=1.0)
_fisch("cooked_salmon", stoff("#d8703a", dunkel=0.18, hell=0.99, glanz=0.6, korn=0.4, kuehl=5), stoff("#f2b48a", dunkel=0.28, hell=1.0, glanz=0.5, kuehl=15), True, hoch=1.0)


@speise("tropical_fish", neigung=60)
def _():
    sz = Szene()
    s = stoff("#f07a22", dunkel=0.18, hell=1.0, glanz=0.7, kuehl=5)
    _dreh = __import__("form")._dreh(0, 30, 0)
    zu = lambda p: (p - _v((8, 0.2, 8))) @ _dreh
    weiss = stoff("#fbf4ea", dunkel=0.46, hell=1.0, glanz=0.5, kuehl=250, bunt_dunkel=2)
    st_ = lambda p, n: (np.abs(zu(p)[..., 0] + 3.0) < 0.85) | (np.abs(zu(p)[..., 0] - 0.9) < 0.85) | (np.abs(zu(p)[..., 0] - 4.2) < 0.55)
    fisch(sz, (8.0, 0.2, 8.0), 14.0, s.mit(flecken=((st_, weiss),)), None, flosse=s.mit(hell=-0.6), dreh=30, dick=1.2, hoch=1.35)
    return sz


@speise("pufferfish", neigung=24)
def _():
    sz = Szene()
    s = stoff("#f4c23c", dunkel=0.24, hell=1.0, glanz=0.5, kuehl=25)
    m = (8, 5.8, 8)
    sz(ei(m, (5.2, 5.0, 5.0)), s.mit(flecken=((lambda p, n: p[..., 1] < 4.6, stoff("#f6ecd2", dunkel=0.4, hell=1.0, kuehl=40)), (lambda p, n: (rauschen(p, 1.5, 5) > 0.66) & (p[..., 1] > 6.4), s.mit(hell=-2.4)))))
    rng = random.Random(3)
    for i in range(24):
        u, v = rng.random() * math.tau, math.acos(1 - 1.7 * rng.random())
        d = _v((math.sin(v) * math.cos(u), math.cos(v), math.sin(v) * math.sin(u)))
        a = _v(m) + d * 4.8
        sz(kapsel(a, a + d * 1.7, 0.42, 0.14), s.mit(hell=1.0), wichtig=1.2)
    for x in (5.4, 10.6):
        sz(kugel((x, 7.6, 11.9), 1.05), stoff("#fbf6ec", dunkel=0.46, glanz=0.5), wichtig=1.4)
        sz(kugel((x, 7.6, 12.7), 0.55), SCHWARZ, wichtig=2.0)
    sz(ei((8, 5.4, 12.9), (1.1, 0.5, 0.4)), stoff("#b06a3a", dunkel=0.18), wichtig=1.4)
    for k in (-1, 1):
        sz(gedreht(ei((8 + k * 5.8, 5.4, 8), (1.6, 1.3, 0.4)), (8 + k * 5.0, 5.4, 8), z=k * 20), s.mit(hell=-0.8))
    return sz


# ================================================================== Gebackenes

@speise("bread", "laib")
def _():
    sz = Szene()
    laib(sz, (8, 0, 8), 7.0, 3.7, 4.4, dreh=26, schnitte=4)
    return sz


@speise("cookie", neigung=56)
def _():
    sz = Szene()
    s = stoff("#cc8844", dunkel=0.2, hell=0.97, korn=0.7, zelle=1.0, kuehl=15)
    sz(huckelig(walze((8, 1.0, 8), 6.0, 1.0, 0.8), 0.2, 1.4), s)
    for x, z in ((5.2, 6.4), (9.6, 4.6), (11.4, 8.4), (7.4, 9.2), (9.8, 11.8), (4.8, 10.8), (8.0, 6.4)):
        h = oben(sz, x, z) or 2
        sz(huckelig(ei((x, h, z), (0.95, 0.5, 0.85)), 0.1, 0.6), SCHOKO, wichtig=1.3)
    return sz


@speise("cake", "teller", stufen=0)
def _():
    sz = Szene()
    guss = SAHNE.mit(glanz=0.4)
    teig = stoff("#c9803e", dunkel=0.18, hell=0.96, korn=0.6, zelle=0.9, kuehl=10)
    sz(kasten((8, 3.6, 8), (6.6, 3.6, 6.6), 0.35), teig.mit(flecken=((lambda p, n: np.abs(p[..., 1] - 2.7) < 0.5, SAHNE),)))
    rand = lambda p: 5.4 + np.sin(p[..., 0] * 1.9 + p[..., 2] * 1.9) * 0.75 + np.sin(p[..., 0] * 1.1 - p[..., 2] * 1.3) * 0.4
    sz(schnitt(kasten((8, 5.6, 8), (6.95, 2.3, 6.95), 0.6), lambda p: (rand(p) - p[..., 1]) * 0.8), guss)
    for x, z in ((4.2, 4.6), (11.4, 4.2), (8.0, 8.0), (4.4, 11.6), (11.8, 11.2)):
        kirsche(sz, (x, 8.4, z), 0.95, stiel=False)
    return sz


@speise("pumpkin_pie", "teller")
def _():
    sz = Szene()
    f = stoff("#e07a22", dunkel=0.18, hell=0.99, glanz=0.5, korn=0.5, zelle=1.4, kuehl=10)
    st_ = kuchen(sz, 0, 6.6, 3.0, KRUSTE, f, decke=f, wand=0.8)
    sz(ohne(gewellt(ring((8, 3.1, 8), 6.2, 0.85), (8, 0, 8), 0.28, 18), st_), KRUSTE.mit(hell=0.5))
    rosette(sz, (6.6, 2.9, 6.6), 1.9, 2.0)
    for a in (150, 210, 270, 330):
        w = math.radians(a)
        blatt(sz, (8 + math.cos(w) * 4.0, 3.3, 8 + math.sin(w) * 4.0), 2.0, 1.2, dreh=a, neig=2, s=KRUSTE.mit(hell=0.8))
    return sz


# ================================================================== Schüsseln

def _suppe(name, bau, **k):
    @speise(name, "schuessel", **k)
    def f():
        sz, rng = Szene(), random.Random(7)
        y, r = schuessel(sz, s=HOLZ, innen=HOLZ_HELL, streif=None)
        bau(sz, rng, y, r)
        return sz
    return f


def _pilzsuppe(sz, rng, y, r):
    fluessig(sz, y, r, stoff("#d8b48a", dunkel=0.26, hell=1.0, glanz=0.6, kuehl=20))
    pilz(sz, (6.0, y - 0.7, 6.6), 1.15, stoff("#c8302a", dunkel=0.16, hell=0.96, glanz=0.5, kuehl=350), punkte=SAHNE, neig=-14)
    pilz(sz, (10.0, y - 0.8, 6.4), 0.95, PILZ, neig=12)
    for i, (x, z) in enumerate(((10.8, 9.6), (7.2, 10.8), (4.8, 9.4))):
        pilzscheibe(sz, (x, y + 0.05, z), 1.0, dreh=i * 80)
    garnitur(sz, rng, 6, r - 1, y + 0.4, abstand=1.6)


_suppe("mushroom_stew", _pilzsuppe)


def _seltsam(sz, rng, y, r):
    fluessig(sz, y, r, stoff("#b9a05a", dunkel=0.22, hell=1.0, glanz=0.6, kuehl=60))
    for i, (x, z) in enumerate(((5.0, 7.0), (10.6, 9.8), (7.4, 10.8))):
        pilzscheibe(sz, (x, y + 0.05, z), 1.0, dreh=i * 80, s=(PILZ, stoff("#c8302a", dunkel=0.16, hell=0.96), PILZ)[i])
    for x, z, s in ((8.2, 6.0, stoff("#5f8fe0", dunkel=0.18, hell=1.0)), (11.0, 7.0, stoff("#f2d23e", dunkel=0.3, hell=1.0)), (5.6, 9.8, stoff("#e8e4f4", dunkel=0.44, hell=1.0))):
        bluete(sz, (x, y + 0.1, z), 1.4, s, dreh=x * 20)


_suppe("suspicious_stew", _seltsam)


def _ruebensuppe(sz, rng, y, r):
    rot = stoff("#a81c3e", dunkel=0.13, hell=0.98, glanz=0.8, kuehl=340)
    fluessig(sz, y, r, rot)
    for i, (x, z) in enumerate(((5.6, 6.4), (10.4, 6.6), (6.4, 10.4), (10.2, 10.2))):
        scheibe(sz, (x, y + 0.25, z), 1.15, 0.5, rot.mit(hell=0.8, muster=lambda p, n, a=x, b=z: np.sin(np.hypot(p[..., 0] - a, p[..., 2] - b) * 7) * 1.6), x=8, z=6, wichtig=1.2)
    sz(ei((8.2, y + 0.3, 8.2), (1.5, 0.5, 1.2)), SAHNE)
    garnitur(sz, rng, 5, r - 1, y + 0.4, abstand=1.7)


_suppe("beetroot_soup", _ruebensuppe)


def _kaninchen(sz, rng, y, r):
    fluessig(sz, y, r, stoff("#b4783a", dunkel=0.17, hell=0.97, glanz=0.7, korn=0.4, zelle=1.3, kuehl=10))
    sz(weich(0.6, ei((7.4, y + 0.5, 6.4), (2.4, 1.1, 1.4)), kapsel((9.0, y + 0.6, 6.8), (11.4, y + 1.1, 7.8), 0.9, 0.42)), BRATEN)
    sz(kapsel((11.4, y + 1.1, 7.8), (12.6, y + 1.5, 8.2), 0.36), KNOCHEN, wichtig=1.3)
    for i, (x, z) in enumerate(((5.0, 9.4), (8.0, 9.8), (10.2, 10.4))):
        (scheibe(sz, (x, y + 0.25, z), 1.0, 0.5, KAROTTE, x=8, z=6, wichtig=1.2) if i % 2 == 0 else wuerfel(sz, (x, y + 0.05, z), 0.9, KARTOFFEL, dreh=30, neig=10, rund=0.25))
    pilzscheibe(sz, (6.4, y + 0.05, 11.2), 0.95, dreh=40)
    garnitur(sz, rng, 6, r - 1, y + 0.4, abstand=1.6)


_suppe("rabbit_stew", _kaninchen)


# ================================================================== Zutaten

@speise("honey_bottle", "flasche", neigung=18)
def _():
    sz = Szene()
    flasche(sz, HONIG.mit(glanz=0.6), "bauch", voll=0.82, h=10.4)
    wabe = HONIG.mit(hell=0.6, muster=lambda p, n: np.where(np.sin(p[..., 0] * 5.0) * np.sin(p[..., 1] * 5.0) > 0.3, -3.2, 0.6))
    sz(gedreht(kasten((12.8, 1.5, 11.8), (1.7, 1.5, 0.8), 0.2), (12.8, 0, 11.8), y=-20), wabe)
    return sz


def _ei(name, farbe):
    @speise(name, neigung=16)
    def f():
        sz = Szene()
        s = stoff(farbe, dunkel=0.34, hell=1.0, glanz=0.4, kuehl=20)
        prof = [(0, 0)] + [(4.7 * math.sin(math.pi * t) ** 0.9 * (1.0 - 0.16 * math.cos(math.pi * (1 - t)) * -1 if False else 1.0 + 0.13 * math.cos(math.pi * t)), 12.0 * (1 - math.cos(math.pi * t)) / 2) for t in np.linspace(0.06, 0.94, 14)] + [(0, 12.0)]
        sz(drehkoerper((8, 0.4, 8), prof, 0.05), s.mit(flecken=((lambda p, n: rauschen(p, 0.75, 6) > 0.8, s.mit(hell=-1.6)),)))
        return sz
    return f


_ei("egg", "#ecdcc0")
_ei("brown_egg", "#c48a60")
_ei("blue_egg", "#9cc4c8")


@speise("sugar", neigung=30)
def _():
    sz = Szene()
    sz(huckelig(drehkoerper((8, 0, 8), [(0, 0), (6.4, 0), (4.6, 1.8), (2.4, 4.4), (0, 5.6)], 0.4), 0.3, 0.8), ZUCKER.mit(korn=1.2, zelle=0.6))
    for i, (x, z) in enumerate(((13.0, 11.6), (3.4, 12.6), (12.0, 13.2))):
        wuerfel(sz, (x, 0.5, z), 0.5, ZUCKER, dreh=i * 31, rund=0.1)
    return sz


@speise("wheat", neigung=8)
def _():
    from speisen_vorrat import buendel
    sz = Szene()
    buendel(sz, stoff("#e2b548", dunkel=0.22, hell=1.0, glanz=0.2, kuehl=20), grannen=False)
    return sz


@speise("cocoa_beans", neigung=40)
def _():
    sz = Szene()
    s = stoff("#7a4422", dunkel=0.12, hell=0.92, glanz=0.5, kuehl=5)
    for i, (x, z, d, h) in enumerate(((5.0, 6.4, 20, 0), (10.2, 5.8, -30, 0), (11.4, 10.4, 50, 0), (5.8, 11.0, -10, 0), (8.2, 8.4, 80, 1.6))):
        m = (x, 1.2 + h, z)
        sz(gedreht(ei(m, (2.5, 1.35, 1.6)), m, y=d), s.mit(muster=lambda p, n, dd=math.radians(d), a=x, b=z: np.sin(((p[..., 0] - a) * math.sin(dd) + (p[..., 2] - b) * math.cos(dd)) * 4.4) * 0.9))
    return sz


@speise("bowl", "schuessel")
def _():
    sz = Szene()
    schuessel(sz, s=HOLZ, innen=HOLZ_HELL, streif=None)
    return sz

