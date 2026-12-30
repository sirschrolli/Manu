"""Die Gerichte der Oberwelt."""
from __future__ import annotations

import math
import random

import numpy as np

from speisen import *  # noqa: F401,F403
from speisen import _v
from tafel import speise

FORELLE = stoff("#a98a58", dunkel=0.2, hell=0.95, glanz=0.6, kuehl=120)
FORELLE_BAUCH = stoff("#e9dcc0", dunkel=0.36, hell=1.0, glanz=0.5, kuehl=40)
HELL_FISCH = stoff("#f1e4d2", dunkel=0.4, hell=1.0, glanz=0.4, kuehl=20)
GOLDBRAUN = stoff("#cf8f3c", dunkel=0.2, hell=0.96, glanz=0.45, korn=0.7, zelle=0.8, kuehl=15)
KLARE_BRUEHE = stoff("#d9a13c", dunkel=0.22, hell=0.97, glanz=0.8, kuehl=25)
RAHMSUPPE = stoff("#eed9a4", dunkel=0.36, hell=1.0, glanz=0.6, kuehl=40)
BRATENSOSSE = stoff("#6e3a1e", dunkel=0.12, hell=0.82, glanz=0.85, kuehl=5)
OLIVE = stoff("#55602c", dunkel=0.16, hell=0.85, glanz=0.6, kuehl=130)
SENF = stoff("#d9a626", dunkel=0.24, hell=0.97, glanz=0.4, korn=0.8, zelle=0.45, kuehl=25)
PREISEL = stoff("#a81c34", dunkel=0.14, hell=0.92, glanz=0.8, kuehl=350)
ROTKRAUT = stoff("#8c2f6e", dunkel=0.15, hell=0.92, glanz=0.4, korn=1.2, zelle=0.5, kuehl=310)
SAUERKRAUT = stoff("#e6d79a", dunkel=0.34, hell=1.0, glanz=0.35, korn=1.3, zelle=0.5, kuehl=60)
ZUCKER = stoff("#fbf8f4", dunkel=0.55, hell=1.0, kuehl=270, bunt_dunkel=2.0)
SALZ = stoff("#eceae6", dunkel=0.42, hell=1.0, glanz=0.3, korn=1.1, zelle=0.5, kuehl=260, bunt_dunkel=2.4)
HONIG = stoff("#e79a1c", dunkel=0.24, hell=1.0, glanz=1.0, kuehl=20)
PFANNKUCHEN = stoff("#d99b45", dunkel=0.24, hell=0.97, glanz=0.25, korn=0.6, zelle=1.4, kuehl=20)
MINZE = stoff("#3f9c58", dunkel=0.2, hell=0.94, kuehl=180, warm=130)
SCHWARZ = stoff("#3a3230", dunkel=0.09, hell=0.7, glanz=0.4, kuehl=0)


def garnitur(sz, rng, n, r, y, m=(8, 8), abstand=1.1, **k):
    kraeuter(sz, verteilt(rng, n, r, abstand, m), y, **k)


def kartoffelrunde(sz, punkte, y, s=KARTOFFEL, g=1.0):
    for i, (x, z) in enumerate(punkte):
        sz(huckelig(ei((x, y + 0.72 * g, z), (1.15 * g, 0.85 * g, 0.95 * g)), 0.1, 0.9, 2 + i), s)


def brotkante(sz, m, y, g=1.0, dreh=-24):
    brotscheibe(sz, m, 2.5 * g, 2.5 * g, 0.8, x=-16, y=dreh, z=-26)


# ================================================================== Fisch

@speise("river_fish_soup", "schuessel")
def _():
    sz, rng = Szene(), random.Random(4)
    y, r = schuessel(sz, s=TON.mit(hell=-0.4))
    fluessig(sz, y, r, KLARE_BRUEHE)
    fisch(sz, (6.8, y - 0.3, 6.3), 6.6, FORELLE, FORELLE_BAUCH, dreh=14, neig=-6)
    for x, z in ((5.0, 10.2), (8.2, 11.0), (11.0, 9.8)):
        wuerfel(sz, (x, y + 0.05, z), 0.85, KARTOFFEL, dreh=rng.random() * 90, neig=9, rund=0.25)
    for x, z in ((6.6, 9.6), (9.8, 8.6), (11.6, 7.4), (9.6, 11.4)):
        scheibe(sz, (x, y + 0.25, z), 0.85, 0.4, KAROTTE, x=8, z=6, wichtig=1.3)
    garnitur(sz, rng, 8, r - 0.8, y + 0.42, abstand=1.3)
    return sz


@speise("fish_meuniere", "teller", neigung=52)
def _():
    sz, rng = Szene(), random.Random(2)
    y = platte(sz, 7.2, 5.4)
    sz(huckelig(ei((8.2, y + 0.02, 9.2), (4.8, 0.3, 3.0)), 0.06, 1.0), BUTTER)
    fisch(sz, (8.2, y + 0.1, 7.6), 12.4, GOLDBRAUN, dreh=-10, dick=1.0, hoch=1.15)
    zitronenscheibe(sz, (9.0, y + 2.6, 7.6), 1.4, x=4, z=-6)
    zitronenscheibe(sz, (5.4, y + 0.6, 11.0), 1.35, x=12, z=4)
    zitronenscheibe(sz, (7.4, y + 0.7, 11.5), 1.35, x=12, z=-4)
    garnitur(sz, rng, 7, 3.4, y + 0.35, (9.8, 9.6))
    return sz


@speise("salt_crusted_fish", "teller", neigung=48)
def _():
    sz = Szene()
    y = platte(sz)
    fisch(sz, (8.2, y + 0.3, 7.8), 12.6, FORELLE, FORELLE_BAUCH, dreh=-8, dick=0.9, hoch=1.1)
    kruste = weich(0.8, ei((8.4, y + 0.9, 7.8), (4.6, 2.3, 3.6)), ei((9.4, y + 0.7, 8.6), (3.4, 1.8, 3.0)))
    loch = weich(0.5, ei((7.8, y + 3.0, 8.8), (2.7, 2.6, 1.9)), ei((9.6, y + 3.0, 7.8), (1.6, 2.2, 1.3)))
    sz(huckelig(ohne(kruste, loch), 0.28, 0.9, 4), SALZ)
    filet(sz, (8.2, y + 0.9, 8.4), 4.6, 2.8, 1.0, stoff("#f2a98a", dunkel=0.28, hell=1.0, glanz=0.5, kuehl=10))
    for d, x, z in ((20, 7.4, 8.4), (-30, 9.2, 8.6)):
        blatt(sz, (x, y + 2.2, z), 1.9, 0.9, dreh=d, neig=8)
    for i, (x, z) in enumerate(((3.6, 11.0), (5.6, 11.7), (10.6, 11.5))):
        sz(kasten((x, y + 0.45, z), (0.75, 0.45, 0.6), 0.2), SALZ)
    zitronenscheibe(sz, (12.9, y + 1.8, 10.0), 1.3, x=58, y=-40)
    return sz


@speise("seafood_stew", "schuessel")
def _():
    sz, rng = Szene(), random.Random(5)
    y, r = topf(sz, 5.6, 4.4, KUPFER, ZINN, MESSING)
    fluessig(sz, y, r, TOMATENSOSSE.mit(glanz=0.8, hell=0.6))
    muschel(sz, (5.0, y - 0.2, 6.6), 1.0, dreh=35)
    muschel(sz, (10.8, y - 0.2, 10.4), 0.95, dreh=-30)
    garnele(sz, (9.6, y - 0.1, 6.0), 1.25, dreh=20)
    garnele(sz, (6.4, y - 0.1, 10.4), 1.2, dreh=170)
    tintenfischring(sz, (8.2, y - 0.05, 8.4), 1.15)
    tintenfischring(sz, (11.6, y - 0.1, 7.6), 0.9, x=20)
    garnitur(sz, rng, 7, r - 0.9, y + 0.6, abstand=1.6)
    return sz


@speise("mussels_in_wine", "schuessel")
def _():
    sz, rng = Szene(), random.Random(11)
    y, r = topf(sz, 5.7, 4.6, GUSS, None, None)
    fluessig(sz, y - 0.4, r, stoff("#e6d48e", dunkel=0.3, hell=1.0, glanz=0.9, kuehl=50))
    for i, (x, z) in enumerate(((4.8, 6.2), (8.0, 5.0), (11.2, 6.4), (5.4, 9.6), (8.6, 8.2), (11.0, 10.0), (7.8, 11.4))):
        muschel(sz, (x, y - 0.2 + (1.0 if i == 4 else 0.0), z), 0.98, dreh=i * 67)
    garnitur(sz, rng, 7, r - 0.8, y + 1.0, abstand=1.6)
    zitronenscheibe(sz, (12.6, y + 1.6, 8.0), 1.35, x=60, y=-60)
    return sz


@speise("seafood_skewer", "spiess", neigung=48, drehung=0)
def _():
    sz = Szene()
    paprika = lambda s, m, w: s(gedreht(kasten(m, (0.55, 0.95, 0.95), 0.3), m, y=-w), PAPRIKA)
    gruen = lambda s, m, w: s(gedreht(kasten(m, (0.4, 0.9, 0.9), 0.3), m, y=-w), GURKE)
    jak = lambda s, m, w: jakobsmuschel(s, (m[0], m[1] - 0.6, m[2]), 1.25, 1.3)
    gar = lambda s, m, w: garnele(s, (m[0], m[1] - 0.6, m[2]), 1.15, dreh=-w + 60)
    spiess(sz, (1.2, 1.4, 14.0), (14.8, 1.4, 1.6), [gar, paprika, jak, gruen, gar, paprika, jak])
    return sz


@speise("sushi_platter", "brett", drehung=0)
def _():
    sz = Szene()
    y = brett(sz, 7.2, 5.0, 0.9, HOLZ_DUNKEL, rund=0.35)
    for x in (4.0, 12.0):
        sz(kasten((x, -0.1, 8), (0.6, 0.6, 4.4), 0.1), HOLZ_DUNKEL)
    for i, (x, z, belag) in enumerate(((3.4, 6.0, LACHS), (6.5, 5.6, THUN), (9.6, 5.3, LACHS))):
        sz(gedreht(weich(0.4, kasten((x, y + 0.75, z), (1.05, 0.72, 1.95), 0.6)), (x, y, z), y=14), REIS)
        fett = belag.mit(muster=lambda p, n, x0=x, z0=z: np.where(np.sin((p[..., 2] - z0 + (p[..., 0] - x0) * 0.8) * 3.6) > 0.72, 2.2, 0.0))
        sz(gedreht(weich(0.3, ei((x, y + 1.62, z), (1.25, 0.5, 2.3)), kasten((x, y + 1.35, z), (1.2, 0.28, 2.1), 0.25)), (x, y, z), y=14), fett)
    for i, (x, z) in enumerate(((4.0, 10.6), (7.0, 11.0), (10.0, 10.6), (12.7, 8.6))):
        maki(sz, (x, y, z), (LACHS, GURKE, LACHS, THUN)[i])
    for i in range(3):
        scheibe(sz, (13.2 + i * 0.15, y + 0.35 + i * 0.3, 5.0 + i * 0.35), 1.05, 0.28, stoff("#f2b0b0", dunkel=0.4, hell=1.0, kuehl=340), x=8 * i, z=-6)
    sz(huckelig(ei((13.0, y + 0.45, 11.6), (0.85, 0.7, 0.85)), 0.15, 0.6), stoff("#9cc45c", dunkel=0.3, hell=0.98, kuehl=150))
    return sz


def maki(sz, m, fuellung, r=1.45, h=0.95, nori=NORI):
    x, y, z = m
    sz(walze((x, y + h, z), r, h, 0.12), nori)
    sz(huckelig(walze((x, y + h + 0.05, z), r - 0.27, h + 0.07, 0.05), 0.08, 0.5), REIS, kontur=False)
    sz(kasten((x, y + h + 0.15, z), (0.5, h + 0.07, 0.5), 0.12), fuellung, wichtig=1.5, kontur=False)


@speise("deep_sea_glow_soup", "schuessel")
def _():
    sz, rng = Szene(), random.Random(9)
    y, r = schuessel(sz, s=EMAIL, innen=EMAIL.mit(hell=1.4), streif=stoff("#5fd6d0", dunkel=0.3, eigen=0.5))
    leucht = stoff("#35c4d6", dunkel=0.26, hell=1.0, glanz=0.7, kuehl=230, eigen=0.45, korn=0.6, zelle=1.4)
    fluessig(sz, y, r, leucht)
    gl = stoff("#f8b23c", dunkel=0.36, hell=1.0, glanz=0.6, kuehl=20, eigen=0.6)
    for x, z in ((5.4, 6.4), (8.4, 5.6), (10.8, 7.2), (6.4, 10.6), (9.8, 10.6)):
        beere(sz, (x, y - 0.25, z), 0.82, gl)
    filet(sz, (8.0, y - 0.25, 8.2), 4.2, 2.0, 1.2, HELL_FISCH, haut=EMAIL, dreh=24)
    for a in (0, 120, 240):
        w = math.radians(a + 30)
        sz(bogen((8 + math.cos(w) * 2.9, y + 0.1, 8 + math.sin(w) * 2.9), 1.1, a, a + 200, 0.24, n=6), KRAUT.mit(hell=-0.8), wichtig=1.4)
    return sz


@speise("cave_fish_pan", "pfanne", neigung=46)
def _():
    sz, rng = Szene(), random.Random(6)
    y = pfanne(sz, r=5.6)
    sz(walze((8, y + 0.1, 8), 4.3, 0.25), BUTTER.mit(hell=-0.8))
    blass = stoff("#f0c9be", dunkel=0.3, hell=1.0, glanz=0.5, kuehl=350)
    fisch(sz, (7.8, y + 0.2, 6.2), 8.6, blass, dreh=10, auge=False, hoch=1.05)
    fisch(sz, (8.2, y + 0.2, 9.6), 8.2, blass, dreh=-172, auge=False, hoch=1.05)
    for i, (x, z) in enumerate(((4.6, 8.4), (11.3, 7.6), (8.2, 11.9), (5.4, 11.0))):
        pilzscheibe(sz, (x, y + 0.5, z), 1.05, dreh=i * 61)
    garnitur(sz, rng, 7, 3.8, y + 1.5, abstand=1.7)
    return sz


@speise("fish_cakes", "teller")
def _():
    sz, rng = Szene(), random.Random(3)
    y = holzteller(sz)
    for x, z, h in ((4.9, 7.0, 0), (8.6, 5.4, 0), (8.0, 9.8, 0), (7.1, 7.5, 1.55)):
        sz(huckelig(walze((x, y + 0.85 + h, z), 2.05, 0.8, 0.6), 0.2, 0.8, int(x * 3)), GOLDBRAUN)
    napf_ = (11.9, y - 0.1, 8.6)
    schuessel(sz, 1.95, 1.7, TON, GLASUR, None, m=napf_, fuss=1.0, rand=0.36)
    sz(walze((11.9, y + 1.0, 8.6), 1.5, 0.35), SAHNE.mit(hell=-0.4, flecken=((lambda p, n: rauschen(p, 0.45, 5) > 0.74, KRAUT),)))
    zitronenscheibe(sz, (4.6, y + 0.9, 11.2), 1.35, x=22, y=20)
    garnitur(sz, rng, 5, 3.0, y + 2.6, (7.4, 7.4), 1.4)
    return sz


@speise("smoked_fish_salad", "schuessel")
def _():
    sz, rng = Szene(), random.Random(8)
    y, r = schuessel(sz, s=HOLZ, innen=HOLZ_HELL, streif=None)
    sz(ei((8, y - 0.4, 8), (r, 1.4, r)), SALAT.mit(hell=-1.6), kontur=False)
    for i, (x, z) in enumerate(((5.2, 6.6), (9.6, 5.6), (11.0, 9.2), (6.8, 10.8), (8.2, 8.0))):
        salatblatt(sz, (x, y + 0.45 + (0.5 if i == 4 else 0), z), 2.5, saat=i * 1.7, wellen=6, hoch=0.7)
    rauch = stoff("#e8925c", dunkel=0.24, hell=0.98, glanz=0.5, kuehl=10)
    for x, z, d in ((6.0, 7.6, 20), (9.8, 7.4, -35), (8.0, 10.2, 75)):
        filet(sz, (x, y + 1.0, z), 3.2, 1.5, 0.85, rauch, haut=GOLDBRAUN, dreh=d)
    ei_halb(sz, (11.0, y + 0.6, 10.2), 0.85, dreh=30)
    for x, z in ((7.8, 6.2), (5.2, 9.8)):
        zwiebelring(sz, (x, y + 1.5, z), 1.0, 0.22)
    return sz


@speise("fish_pie", "teller")
def _():
    sz = Szene()
    m = (8, 0, 8)
    form = drehkoerper(m, [(0, 0), (4.9, 0), (6.6, 2.9), (6.9, 2.9), (6.9, 3.3), (6.0, 3.3), (4.6, 0.6), (0, 0.6)], 0.08)
    sz(form, TON)
    sz(huckelig(ei((8, 2.7, 8), (6.1, 1.5, 6.1)), 0.1, 1.3), KRUSTE.mit(hell=-1.0))
    sz(gewellt(ring((8, 3.4, 8), 6.05, 0.62), (8, 0, 8), 0.24, 20), KRUSTE.mit(hell=0.2))
    fisch(sz, (8.0, 3.75, 7.8), 9.4, KRUSTE.mit(hell=1.6, korn=0.2), dreh=-10, dick=0.95, hoch=1.2)
    for a in (75, 110, 250, 290):
        w = math.radians(a)
        blatt(sz, (8 + math.cos(w) * 4.2, 3.95, 8 + math.sin(w) * 4.2), 2.1, 1.1, dreh=a, neig=4, s=KRUSTE.mit(hell=1.4))
    return sz


@speise("pickled_fish", "glas", neigung=20)
def _():
    sz = Szene()

    def drin(s, r, a, b):
        silber = stoff("#6f8aa6", dunkel=0.18, hell=0.98, glanz=0.7, kuehl=260)
        for i, (x, h, d) in enumerate(((6.6, 1.0, 1), (9.6, 1.5, -1), (7.0, 3.3, -1), (9.4, 4.1, 1))):
            m = (x, a + h, 9.2)
            sz(gedreht(ei(m, (1.75, 1.0, 1.9)), m, z=d * 16), silber.mit(flecken=((lambda p, n, yy=a + h: p[..., 1] < yy - 0.15, HELL_FISCH),), muster=lambda p, n: np.where(np.sin(p[..., 0] * 4) > 0.6, 1.4, 0)))
        s(walze((8, (a + b) / 2, 8), r - 0.5, (b - a) / 2 - 0.3, 0.3), stoff("#e9dfa2", dunkel=0.34, hell=1.0, kuehl=60))
        for h, x in ((0.4, 8.2), (2.4, 8.4), (4.9, 7.4)):
            zwiebelring(s, (x, a + h, 10.9), 0.85, 0.24, ZWIEBEL_ROT, x=72)
        blatt(s, (10.0, a + 2.9, 11.1), 2.2, 0.8, dreh=10, neig=60)
    einmachglas(sz, drin, stoffdeckel=True, deckel=stoff("#b9a27a", dunkel=0.24, hell=0.95, korn=0.5, zelle=0.5, kuehl=30))
    return sz


# ================================================================== Fleisch und Gemüse

@speise("goulash", "schuessel")
def _():
    sz, rng = Szene(), random.Random(4)
    y, r = schuessel(sz)
    fluessig(sz, y, r, GULASCH)
    for i, (x, z) in enumerate(verteilt(rng, 6, r - 1.3, 2.3)):
        wuerfel(sz, (x, y + 0.15, z), 1.05, FLEISCH, dreh=rng.random() * 90, neig=rng.random() * 30 - 15, rund=0.4)
    for x, z in verteilt(rng, 4, r - 1.2, 2.4):
        wuerfel(sz, (x, y + 0.05, z), 0.85, KARTOFFEL, dreh=rng.random() * 90, neig=10, rund=0.25)
    for x, z in verteilt(rng, 5, r - 0.9, 1.9):
        a = rng.random() * 360
        sz(bogen((x, y + 0.2, z), 0.9, a, a + 150, 0.26, n=5), PAPRIKA, wichtig=1.4)
    kraeuter(sz, verteilt(rng, 9, r - 0.6, 1.1), y + 0.45)
    brotscheibe(sz, (12.6, 5.4, 6.2), 2.5, 2.5, 0.8, x=-16, y=-24, z=-26)
    return sz


@speise("potato_soup", "schuessel")
def _():
    # im ausgehöhlten Brotlaib
    sz, rng = Szene(), random.Random(12)
    laib_ = weich(0.8, ei((8, 2.6, 8), (6.1, 3.0, 6.1)), walze((8, 1.5, 8), 5.0, 1.5, 0.8))
    hohl = weich(0.6, walze((8, 5.2, 8), 4.3, 2.0, 0.5), ei((8, 3.4, 8), (4.2, 2.0, 4.2)))
    krume = (lambda p, n: hohl(p) < 0.55, KRUME)
    sz(ohne(schnitt(laib_, halbraum((8, 5.0, 8), (0, 1, 0)), halbraum((8, 0, 8), (0, -1, 0))), hohl), KRUSTE.mit(flecken=(krume,), muster=lambda p, n: (rauschen(p, 1.2, 8) - 0.5) * 3.0))
    y = 4.5
    sz(walze((8, y - 0.6, 8), 4.25, 0.6, 0.05), RAHMSUPPE, kontur=False)
    for x, z in ((6.0, 6.4), (9.6, 5.8), (10.6, 9.0), (5.8, 9.6)):
        wuerfel(sz, (x, y + 0.02, z), 0.75, KARTOFFEL, dreh=rng.random() * 90, neig=8, rund=0.2)
    for i, (x, z) in enumerate(((8.0, 7.8), (8.4, 10.4), (6.8, 8.0))):
        scheibe(sz, (x, y + 0.25, z), 0.95, 0.45, stoff("#c2603c", dunkel=0.2, hell=0.94, glanz=0.5), x=8, z=5, wichtig=1.3)
    for x, z in verteilt(rng, 10, 3.5, 1.0):
        sz(ring((x, y + 0.3, z), 0.26, 0.15), KRAUT, wichtig=2.4, kontur=False)
    brotscheibe(sz, (12.0, 6.3, 5.6), 2.2, 2.2, 0.7, x=-16, y=-24, z=-26)
    return sz


@speise("onion_soup", "schuessel")
def _():
    sz, rng = Szene(), random.Random(7)
    y, r = topf(sz, 5.0, 4.6, STEINGUT, CREME, STEINGUT, voll=0.86)
    fluessig(sz, y, r, stoff("#a8662a", dunkel=0.18, hell=0.93, glanz=0.8, kuehl=15))
    brotscheibe(sz, (7.6, y + 0.5, 7.8), 3.2, 3.0, 0.9, x=-84, y=20)
    sz(huckelig(weich(0.7, ei((7.8, y + 1.05, 7.9), (3.0, 0.6, 2.7)), kapsel((10.2, y + 0.9, 9.6), (12.0, y - 1.0, 11.0), 0.8, 0.5), kapsel((6.0, y + 0.9, 10.0), (5.3, y - 0.6, 12.0), 0.7, 0.45)), 0.16, 1.0), KAESE_HELL.mit(flecken=((lambda p, n: rauschen(p, 0.9, 40) > 0.7, KAESE.mit(hell=-2.2)),)))
    for x, z, a in ((10.9, 6.2, 10), (5.4, 5.0, 120), (9.4, 4.4, 210)):
        sz(bogen((x, y + 0.1, z), 0.95, a, a + 200, 0.26, n=6), ZWIEBEL.mit(hell=-0.8), wichtig=1.3)
    garnitur(sz, rng, 6, 2.6, y + 1.65, (7.8, 7.9), 1.1)
    return sz


@speise("fried_potatoes", "pfanne")
def _():
    sz, rng = Szene(), random.Random(15)
    y = pfanne(sz, r=5.7)
    gold = KARTOFFEL.mit(muster=lambda p, n: (rauschen(p, 0.9, 3) - 0.62) * 4.6)
    for i, (x, z) in enumerate(verteilt(rng, 15, 4.3, 1.55)):
        scheibe(sz, (x, y + 0.55 + (i % 3) * 0.42, z), 1.15, 0.6, gold, x=rng.random() * 40 - 20, z=rng.random() * 40 - 20, rund=0.2)
    for i, (x, z) in enumerate(verteilt(rng, 6, 3.8, 2.2)):
        wuerfel(sz, (x, y + 1.5, z), 0.55, stoff("#b8412e", dunkel=0.18, hell=0.94, glanz=0.5).mit(muster=lambda p, n: np.where(np.sin(p[..., 1] * 6) > 0.5, 2.6, 0)), dreh=rng.random() * 90, neig=20, rund=0.12)
    for x, z in ((6.0, 6.2), (9.8, 9.6)):
        zwiebelring(sz, (x, y + 1.9, z), 0.95, 0.2, ZWIEBEL, x=10)
    garnitur(sz, rng, 9, 4.0, y + 1.85, abstand=1.3)
    return sz


@speise("schnitzel", "teller")
def _():
    sz, rng = Szene(), random.Random(1)
    y = teller(sz, 7.0)
    form = lambda p: np.maximum(np.hypot((p[..., 0] - 7.4) / 1.35, p[..., 2] - 7.2) - 3.5 * (1 + 0.08 * np.sin(np.arctan2(p[..., 2] - 7.2, p[..., 0] - 7.4) * 5)), np.abs(p[..., 1] - y - 0.55) - 0.5) * 0.75
    sz(huckelig(form, 0.2, 0.8, 3), GOLDBRAUN.mit(muster=lambda p, n: (rauschen(p, 1.1, 5) - 0.5) * 2.6))
    zitronenscheibe(sz, (7.0, y + 1.35, 6.8), 1.5, x=3, z=4)
    for x, z in ((12.3, 9.6), (11.2, 11.0), (12.9, 8.0), (9.8, 11.8)):
        sz(ei((x, y + 0.55, z), (1.0, 0.65, 0.8)), KARTOFFEL)
    garnitur(sz, rng, 6, 1.9, y + 1.15, (11.6, 9.9), 0.9)
    for x, z in ((4.0, 11.2), (4.9, 11.7), (4.5, 10.6), (5.7, 11.4)):
        beere(sz, (x, y, z), 0.5, PREISEL)
    blatt(sz, (8.8, y + 1.45, 7.8), 2.0, 1.1, dreh=40, neig=8)
    return sz


@speise("pancakes", "teller")
def _():
    sz = Szene()
    y = holzteller(sz, 6.8)
    for i in range(5):
        sz(walze((8 + (i % 2) * 0.35 - 0.15, y + 0.5 + i * 0.95, 8 + ((i + 1) % 2) * 0.3), 4.6 - i * 0.08, 0.46, 0.42), PFANNKUCHEN.mit(muster=lambda p, n: np.where(n[..., 1] > 0.6, (rauschen(p, 1.6, 5) - 0.45) * 2.2, np.where(np.abs(n[..., 1]) < 0.55, 1.8, 0.0))))
    o = y + 4.85
    sz(huckelig(weich(0.7, ei((8, o + 0.1, 8), (3.4, 0.35, 3.2)), kapsel((10.4, o, 10.0), (11.6, o - 2.2, 11.0), 0.55, 0.5), kapsel((6.4, o, 10.8), (6.2, o - 3.0, 12.2), 0.55, 0.5), kapsel((8.8, o, 11.0), (9.0, o - 1.4, 12.3), 0.5, 0.45)), 0.05, 1.0), HONIG)
    sz(gedreht(kasten((8.0, o + 0.75, 7.8), (1.15, 0.55, 1.15), 0.25), (8, o, 7.8), y=24), BUTTER)
    for x, z in ((3.0, 11.0), (12.7, 11.4), (13.3, 10.0)):
        beere(sz, (x, y + 0.2, z), 0.72, krone=True)
    return sz


@speise("venison_ragout", "schuessel")
def _():
    sz, rng = Szene(), random.Random(21)
    y, r = topf(sz, 5.7, 4.0, GUSS)
    fluessig(sz, y, r, BRATENSOSSE)
    for i, (x, z) in enumerate(((5.2, 7.0), (8.0, 5.4), (10.8, 6.8), (6.6, 10.2), (10.0, 10.4))):
        wuerfel(sz, (x, y + 0.2, z), 1.15, FLEISCH, dreh=i * 37, neig=12 - i * 5, rund=0.45)
    pilzscheibe(sz, (8.2, y + 0.25, 7.8), 1.0, dreh=20)
    pilzscheibe(sz, (4.6, y + 0.2, 9.2), 0.85, dreh=130)
    pilzscheibe(sz, (11.6, y + 0.2, 8.8), 0.85, dreh=-70)
    for x, z in ((8.4, 11.6), (9.0, 11.0), (8.0, 10.9), (6.4, 5.4)):
        beere(sz, (x, y, z), 0.5, PREISEL)
    sz(ei((8.2, y + 0.35, 9.4), (1.0, 0.4, 0.8)), SAHNE)
    garnitur(sz, rng, 6, r - 1, y + 0.75, abstand=1.6)
    return sz


@speise("truffle_risotto", "teller")
def _():
    sz, rng = Szene(), random.Random(31)
    y = teller(sz, 6.9, 0.6, KUPFER, None)
    sz(huckelig(ei((8, y + 0.3, 8), (4.6, 2.3, 4.6)), 0.22, 0.55, 3), REIS.mit(leiter=RAHMSUPPE.leiter, korn=1.6))
    truf = stoff("#3b2a24", dunkel=0.08, hell=0.72, kuehl=0)
    adern = truf.mit(hell=3.6)
    for i, (x, z, h) in enumerate(((6.4, 7.4, 2.35), (8.8, 6.6, 2.45), (9.6, 8.8, 2.3), (7.4, 9.4, 2.35), (5.4, 9.6, 1.6), (10.9, 7.0, 1.6))):
        scheibe(sz, (x, y + h, z), 1.25, 0.3, truf.mit(flecken=((lambda p, n, k=i: np.abs(rauschen(p, 0.65, k) - 0.5) < 0.09, adern),)), x=rng.random() * 24 - 12, z=rng.random() * 24 - 12, wichtig=1.3)
    for i, (x, z) in enumerate(((7.6, 5.2), (11.2, 9.6), (4.6, 7.2))):
        sz(gedreht(kasten((x, y + 1.6, z), (1.0, 0.12, 0.45), 0.08), (x, y + 1.6, z), x=20, y=i * 60, z=12), KAESE_HELL, wichtig=1.3)
    blatt(sz, (8.0, y + 3.0, 8.0), 1.8, 1.0, dreh=60, neig=20)
    return sz


@speise("cabbage_rolls", "teller")
def _():
    sz, rng = Szene(), random.Random(2)
    y, bx, bz = auflauf(sz, s=TON)
    sz(huckelig(kasten((8, y - 0.6, 8), (bx, 0.7, bz), 0.4), 0.12, 1.1), TOMATENSOSSE)
    kohl = stoff("#a9c46a", dunkel=0.26, hell=0.98, glanz=0.35, kuehl=140, warm=100)
    for x in (4.4, 8.0, 11.6):
        adern = lambda p, n, x0=x: np.where(np.abs(np.sin((p[..., 2] - 8) * 1.5 + np.abs(p[..., 0] - x0) * 1.4)) < 0.2, 1.8, 0.0) - np.abs(p[..., 0] - x0) * 0.5
        sz(gedreht(weich(0.4, kapsel((x, y + 0.7, 5.8), (x, y + 0.7, 10.2), 1.5), kasten((x, y + 0.6, 8), (1.2, 1.0, 2.6), 0.6)), (x, y, 8), y=6), kohl.mit(muster=adern))
        sz(bogen((x, y + 0.7, 8), 1.55, 10, 170, 0.16, n=8, achse="z"), HOLZ_HELL, wichtig=1.3)
    garnitur(sz, rng, 8, 5.0, y + 2.1, abstand=1.6)
    return sz


@speise("roast_chicken", "teller", stufen=2)
def _():
    sz = Szene()
    y = platte(sz, s=HOLZ)
    salatblatt(sz, (5.6, y + 0.35, 9.4), 3.3, saat=1.0)
    salatblatt(sz, (10.8, y + 0.35, 7.4), 3.0, saat=2.0)
    haehnchen(sz, (8.2, y + 0.1, 7.6), g=0.9)
    for x, z in ((3.4, 10.9), (5.6, 11.7), (8.0, 11.9), (10.4, 11.6), (12.8, 10.6)):
        sz(huckelig(ei((x, y + 0.75, z), (1.15, 0.85, 0.95)), 0.12, 0.9, 2), KARTOFFEL.mit(muster=lambda p, n: (rauschen(p, 0.9, 3) - 0.6) * 3.2))
    knoblauch(sz, (13.3, y + 0.4, 8.4), 1.05)
    return sz


def knoblauch(sz, m, g=1.0, s=None):
    x, y, z = m
    s = s or stoff("#f1e8dc", dunkel=0.4, hell=1.0, glanz=0.25, kuehl=320)
    f = weich(0.4, *[ei((x + math.cos(a) * 0.55 * g, y + 0.75 * g, z + math.sin(a) * 0.55 * g), (0.62 * g, 0.95 * g, 0.62 * g)) for a in [i * math.tau / 5 for i in range(5)]], kapsel((x, y + 1.2 * g, z), (x + 0.15 * g, y + 2.2 * g, z), 0.42 * g, 0.18 * g))
    sz(f, s.mit(muster=lambda p, n: np.cos(np.arctan2(p[..., 2] - z, p[..., 0] - x) * 5) * 0.9))


@speise("roast_pork", "teller", stufen=2)
def _():
    sz, rng = Szene(), random.Random(9)
    y = brotteller(sz, 6.9, 5.0)
    braten(sz, (9.2, y, 7.2), 9.4, 2.1, 2.7, kruste=True)
    sz(huckelig(ei((4.6, y + 0.4, 10.9), (2.3, 1.1, 1.7)), 0.3, 0.6), ROTKRAUT)
    kloss(sz, (9.0, y, 11.2), 1.35)
    sz(huckelig(ei((11.9, y + 0.05, 10.9), (1.7, 0.4, 1.4)), 0.1, 0.9), BRATENSOSSE)
    garnitur(sz, rng, 5, 2.4, y + 0.6, (10.8, 10.9), 1.2)
    return sz


@speise("farmhouse_bread", "laib")
def _():
    sz = Szene()
    laib(sz, (8, 0, 7.6), 6.4, 5.6, 5.0, art="kreuz")
    return sz


@speise("onion_tart", "teller", stufen=4)
def _():
    sz, rng = Szene(), random.Random(14)
    y = rundbrett(sz, 7.0, 0.8)
    st_ = kuchen(sz, y, 6.0, 2.3, KRUSTE, RAHMSUPPE.mit(korn=0.6), decke=RAHMSUPPE.mit(muster=lambda p, n: (rauschen(p, 1.1, 5) - 0.62) * 4.6), wand=0.7)
    sz(ohne(gewellt(ring((8, y + 2.3, 8), 5.65, 0.62), (8, 0, 8), 0.2, 18), st_), KRUSTE.mit(hell=0.3))
    for x, z in verteilt(rng, 10, 4.4, 1.9):
        if float(st_(np.array([[x, y + 1, z]], np.float32))[0]) < 1.0:
            continue
        a = rng.random() * 360
        sz(bogen((x, y + 2.45, z), 0.9, a, a + 230, 0.24, n=6), ZWIEBEL.mit(hell=-0.7), wichtig=1.3)
    for x, z in verteilt(rng, 7, 4.2, 2.0):
        if float(st_(np.array([[x, y + 1, z]], np.float32))[0]) < 0.8:
            continue
        wuerfel(sz, (x, y + 2.5, z), 0.42, stoff("#b8412e", dunkel=0.18, hell=0.94, glanz=0.5), dreh=rng.random() * 90, rund=0.1)
    return sz


@speise("apple_strudel", "teller", stufen=2, drehung=-38)
def _():
    sz, rng = Szene(), random.Random(3)
    y = brett(sz, 7.2, 4.4, 0.9, HOLZ)
    apfel = stoff("#efd58a", dunkel=0.32, hell=1.0, glanz=0.4, korn=1.6, zelle=0.75, kuehl=40)
    rosine = stoff("#4a2a22", dunkel=0.1, hell=0.7, glanz=0.4)
    f = weich(0.7, kapsel((4.0, y + 1.6, 8), (12.6, y + 1.6, 8), 2.2), kasten((8.3, y + 1.2, 8), (4.9, 1.2, 2.3), 0.8))
    f = schnitt(f, halbraum((2.9, 0, 8), (-1, 0, 0)), halbraum((8, y, 8), (0, -1, 0)))
    schicht = lambda p, n: (p[..., 0] < 3.25) & (np.hypot((p[..., 1] - y - 1.7) / 1.75, (p[..., 2] - 8) / 1.95) < 0.86)
    sz(f, KRUSTE.mit(hell=0.3, flecken=((schicht, apfel.mit(flecken=((lambda p, n: rauschen(p, 0.6, 9) > 0.76, rosine),))), (lambda p, n: (n[..., 1] > 0.6) & (rauschen(p, 0.8, 17) > 0.58), ZUCKER)),
                        muster=lambda p, n: np.where(np.abs(((p[..., 0] - 4.2) / 2.1 + 50) % 1.0 - 0.5) < 0.1, -2.4, 0.0)))
    for x, z in ((2.2, 10.6), (1.9, 8.9), (3.0, 11.4)):
        sz(huckelig(kasten((x, y + 0.4, z), (0.6, 0.4, 0.45), 0.2), 0.08, 0.5), apfel)
    blatt(sz, (12.6, y + 0.4, 11.3), 1.9, 1.1, dreh=30, s=MINZE)
    return sz


@speise("cheesecake", "teller", stufen=4)
def _():
    sz = Szene()
    y = rundbrett(sz, 7.0, 0.8, HOLZ_DUNKEL)
    kuchen(sz, y, 5.9, 3.2, KRUSTE.mit(hell=0.4), stoff("#f6e7b4", dunkel=0.42, hell=1.0, korn=0.3, kuehl=50).mit(flecken=((lambda p, n: p[..., 1] < y + 0.75, KRUSTE),)), decke=stoff("#e2ab4c", dunkel=0.26, hell=0.98, glanz=0.35, korn=0.9, zelle=1.6, kuehl=25), rund=0.7)
    for i in range(6):
        a = math.radians(110 + i * 50)
        beere(sz, (8 + math.cos(a) * 3.9, y + 3.1, 8 + math.sin(a) * 3.9), 0.7, PREISEL)
    blatt(sz, (7.4, y + 3.4, 7.0), 2.0, 1.1, dreh=200, s=MINZE)
    beere(sz, (8.2, y + 3.1, 7.4), 0.75, PREISEL)
    return sz


@speise("honey_cake", "teller", stufen=2)
def _():
    sz = Szene()
    y = holzteller(sz, 6.8)
    teig = stoff("#b9742c", dunkel=0.2, hell=0.95, korn=0.8, zelle=0.7, kuehl=15)
    lagen = lambda p, n: (np.abs(p[..., 1] - y - 1.45) < 0.32) | (np.abs(p[..., 1] - y - 2.9) < 0.32)
    sz(gedreht(kasten((8, y + 2.1, 7.8), (3.9, 2.1, 3.3), 0.3), (8, y, 7.8), y=18), teig.mit(flecken=((lagen, BUTTER.mit(hell=0.4)),)))
    o = y + 4.2
    sz(gedreht(huckelig(weich(0.6, kasten((8, o + 0.05, 7.8), (3.9, 0.28, 3.3), 0.25), kapsel((5.4, o, 10.8), (5.2, o - 2.4, 11.4), 0.5, 0.48), kapsel((8.2, o, 11.0), (8.2, o - 1.4, 11.4), 0.5, 0.45), kapsel((10.6, o, 10.8), (10.8, o - 2.8, 11.4), 0.5, 0.48)), 0.03, 1), (8, y, 7.8), y=18), HONIG)
    wabe = HONIG.mit(hell=0.8, muster=lambda p, n: np.where(np.sin(p[..., 0] * 5.2) * np.sin(p[..., 2] * 5.2 + p[..., 0] * 2.6) > 0.35, -3.2, 0.6))
    sz(gedreht(kasten((8.2, o + 0.85, 7.6), (1.5, 0.6, 1.3), 0.15), (8.2, o, 7.6), x=6, y=-20, z=6), wabe)
    for a in (60, 150, 250):
        w = math.radians(a)
        mandel(sz, (8 + math.cos(w) * 3.0, o + 0.45, 7.8 + math.sin(w) * 2.4), a)
    return sz


def mandel(sz, m, dreh=0.0, g=1.0, s=None):
    s = s or stoff("#c98a4c", dunkel=0.24, hell=0.96, glanz=0.25, kuehl=15)
    sz(gedreht(ei(m, (0.95 * g, 0.38 * g, 0.55 * g)), m, y=-dreh), s.mit(muster=lambda p, n: np.sin((p[..., 0] + p[..., 2]) * 6) * 0.7), wichtig=1.5)


# ================================================================== Salate und Bretter

@speise("farmers_salad", "schuessel")
def _():
    sz, rng = Szene(), random.Random(18)
    y, r = schuessel(sz, s=HOLZ_DUNKEL, innen=HOLZ, streif=None)
    sz(ei((8, y - 0.4, 8), (r, 1.3, r)), SALAT.mit(hell=-1.6), kontur=False)
    for i, (x, z) in enumerate(((5.0, 7.4), (8.8, 5.2), (11.2, 8.6), (7.6, 11.0))):
        salatblatt(sz, (x, y + 0.35, z), 2.6, saat=i * 1.9, wellen=6, hoch=0.7)
    for x, z, d in ((6.0, 6.2, 20), (10.2, 6.6, 110), (9.2, 10.2, 200), (5.6, 9.8, -40)):
        tomatenstueck(sz, (x, y + 0.65, z), 0.95, dreh=d)
    for x, z in ((8.0, 7.9), (6.8, 8.6), (9.6, 8.6), (8.4, 6.2), (7.4, 10.6)):
        wuerfel(sz, (x, y + 1.3, z), 0.62, stoff("#f6f1e2", dunkel=0.46, hell=1.0, kuehl=60), dreh=rng.random() * 90, neig=14, rund=0.1)
    for x, z in ((4.6, 8.6), (11.2, 9.6)):
        scheibe(sz, (x, y + 0.9, z), 1.2, 0.34, GURKE.mit(flecken=((lambda p, n, a=x, b=z: np.hypot(p[..., 0] - a, p[..., 2] - b) < 0.92, stoff("#d5e6a4", dunkel=0.34, hell=1.0)),)), x=20)
    zwiebelring(sz, (8.6, y + 1.9, 9.4), 1.2, 0.22, x=14)
    for x, z in ((6.8, 7.2), (10.4, 8.2)):
        beere(sz, (x, y + 1.0, z), 0.5, OLIVE)
    return sz


@speise("bread_platter", "brett", stufen=3, neigung=46)
def _():
    sz = Szene()
    y = brett(sz, 7.2, 5.2, 1.0, HOLZ, griff=False)
    for i in range(3):
        brotscheibe(sz, (3.6 + i * 0.5, y + 0.7 + i * 0.62, 5.8 + i * 0.8), 2.4, 2.3, 0.75, x=-76, y=16)
    # Käse mit Löchern
    kaese = schnitt(vieleck((10.4, y + 1.3, 5.6), [(-2.8, -1.6), (2.8, -0.6), (2.4, 1.9), (-2.8, -0.6)], 1.3, 0.12))
    loecher = vereint(kugel((9.8, y + 1.9, 6.3), 0.45), kugel((11.4, y + 0.9, 7.0), 0.5), kugel((12.4, y + 1.9, 7.2), 0.36))
    sz(ohne(kaese, loecher), KAESE)
    # Schinkenröllchen
    for i, (x, z) in enumerate(((7.0, 9.6), (9.2, 10.2), (11.3, 9.8))):
        sz(gedreht(ohne(walze((x, y + 0.8, z), 0.95, 1.2, 0.15), walze((x, y + 0.8, z), 0.35, 3)), (x, y + 0.8, z), x=72, y=i * 14 - 10), stoff("#d8706a", dunkel=0.22, hell=0.97, glanz=0.4, kuehl=350).mit(muster=lambda p, n, a=x, b=z: np.where(rauschen(p, 0.5, 3) > 0.66, 1.6, 0.0)))
    # Gürkchen und Radieschen
    for i, (x, z) in enumerate(((3.2, 10.0), (4.4, 11.0))):
        sz(gedreht(kapsel((x - 1.0, y + 0.5, z), (x + 1.0, y + 0.5, z), 0.5), (x, y, z), y=-30 - 20 * i), GURKE.mit(muster=lambda p, n: (rauschen(p, 0.45, 4) - 0.5) * 2.4))
    for x, z in ((13.4, 10.6), (12.8, 11.8)):
        sz(kugel((x, y + 0.6, z), 0.62), stoff("#c8264c", dunkel=0.17, hell=0.95, glanz=0.6, kuehl=345).mit(flecken=((lambda p, n: p[..., 1] < y + 0.35, SAHNE),)), wichtig=1.3)
    schuessel(sz, 1.3, 1.4, TON, GLASUR, None, m=(6.4, y - 0.05, 12.0), fuss=0.8, rand=0.3)
    sz(walze((6.4, y + 0.95, 12.0), 0.95, 0.25), SENF)
    return sz


@speise("fruit_salad", "schuessel")
def _():
    sz, rng = Szene(), random.Random(23)
    y, r = schuessel(sz, s=HOLZ_HELL, innen=HOLZ_HELL.mit(hell=0.8), streif=HOLZ_DUNKEL)
    sz(ei((8, y - 0.3, 8), (r, 1.0, r)), stoff("#e88a4a", dunkel=0.24, hell=0.97, glanz=0.6), kontur=False)
    melone = stoff("#f0604c", dunkel=0.24, hell=0.98, glanz=0.5, korn=0.6)
    apfel = stoff("#f4e6b4", dunkel=0.36, hell=1.0, glanz=0.4)
    for x, z in ((5.4, 6.4), (9.8, 5.6), (10.6, 10.0)):
        sz(kugel((x, y + 0.75, z), 1.15), melone)
    for x, z, d in ((7.8, 6.6, 0), (5.2, 9.4, 60), (8.6, 10.9, -30)):
        sz(gedreht(schnitt(ei((x, y + 0.6, z), (1.5, 1.2, 0.8)), halbraum((x, y + 0.9, z), (0, 1, 0.3))), (x, y, z), y=d), apfel.mit(flecken=((lambda p, n: p[..., 1] < y + 0.55, stoff("#c8322c", dunkel=0.17, glanz=0.5)),)))
    for x, z in ((7.2, 8.2), (9.2, 8.0), (11.6, 7.8), (6.6, 10.8), (4.4, 7.9)):
        beere(sz, (x, y + 0.4, z), 0.7, stoff("#7c3c86", dunkel=0.15, hell=0.94, glanz=0.7, kuehl=290))
    for x, z in ((8.4, 9.3), (7.0, 5.0)):
        himbeere(sz, (x, y + 0.55, z), 0.75)
    blatt(sz, (8.4, y + 2.0, 7.4), 2.0, 1.2, dreh=20, neig=24, s=MINZE)
    blatt(sz, (9.6, y + 1.9, 7.0), 1.7, 1.0, dreh=150, neig=20, s=MINZE)
    return sz


@speise("roast_lamb_mint", "teller")
def _():
    sz, rng = Szene(), random.Random(5)
    y = brotteller(sz, 6.8, 5.2)
    fl = FLEISCH.mit(hell=0.8, korn=1.0)
    for i in range(4):
        x = 4.2 + i * 2.0
        sz(gedreht(ei((x, y + 1.7, 8.6), (0.95, 1.7, 2.0)), (x, y + 1.0, 8.6), z=-12), fl.mit(flecken=((lambda p, n, x0=x: (n[..., 0] < -0.35) & (np.hypot(p[..., 1] - y - 1.7, p[..., 2] - 8.6) < 1.25), FLEISCH_INNEN),)))
        sz(gedreht(strang([(x, y + 2.4, 7.6), (x, y + 3.9, 6.2), (x, y + 5.4, 5.4)], 0.4, 0.34), (x, y + 1.0, 8.6), z=-12), KNOCHEN, wichtig=1.3)
    for x, z in ((4.0, 11.6), (6.4, 12.0), (12.4, 10.8)):
        sz(ei((x, y + 0.65, z), (1.05, 0.8, 0.9)), KARTOFFEL)
    sz(huckelig(ei((9.4, y + 0.1, 11.6), (2.0, 0.4, 1.0)), 0.08, 0.8), MINZE.mit(glanz=0.7, korn=1.2, zelle=0.5))
    blatt(sz, (12.6, y + 0.6, 7.2), 2.2, 1.3, dreh=60, s=MINZE)
    blatt(sz, (13.0, y + 0.7, 8.6), 2.0, 1.2, dreh=-10, s=MINZE)
    return sz


@speise("herb_quark_potatoes", "teller")
def _():
    sz, rng = Szene(), random.Random(5)
    y = holzteller(sz, 7.0)
    schale_ = stoff("#a87444", dunkel=0.2, hell=0.93, korn=0.8, zelle=0.6, kuehl=20)
    for x, z, d in ((4.6, 9.6, 20), (8.6, 11.3, -20), (12.0, 8.4, 70)):
        zu = lambda p, a=x, b=z, w=d: (p - _v((a, y, b))) @ __import__("form")._dreh(0, w, 0)
        sz(gedreht(ohne(ei((x, y + 1.15, z), (2.0, 1.25, 1.4)), ei((x, y + 2.7, z), (1.4, 0.9, 0.55))), (x, y, z), y=d), schale_.mit(flecken=((lambda p, n, zu=zu: (np.abs(zu(p)[..., 2]) < 0.72) & (np.abs(zu(p)[..., 0]) < 1.5) & (zu(p)[..., 1] > 1.1), KARTOFFEL.mit(hell=1.0)),)))
        sz(ei((x, y + 2.1, z), (0.75, 0.42, 0.5)), SAHNE, wichtig=1.4)
    m = (7.0, y - 0.1, 6.0)
    schuessel(sz, 2.9, 2.6, TON, GLASUR, GLASUR, m=m, fuss=1.5, rand=0.42)
    sz(huckelig(ei((7.0, y + 1.75, 6.0), (2.35, 0.95, 2.35)), 0.12, 0.9), SAHNE.mit(flecken=((lambda p, n: rauschen(p, 0.42, 5) > 0.72, KRAUT),)))
    for x, z in ((6.4, 5.6), (7.8, 6.2), (6.9, 7.0)):
        sz(ring((x, y + 2.75, z), 0.28, 0.16), KRAUT, wichtig=2.4)
    return sz


@speise("bratwurst_sauerkraut", "teller")
def _():
    sz, rng = Szene(), random.Random(5)
    y = teller(sz, 7.0)
    sz(huckelig(ei((10.6, y + 0.55, 9.8), (3.2, 1.5, 2.6)), 0.35, 0.6), SAUERKRAUT)
    for i in range(9):
        a = rng.random() * 360
        x, z = ort(rng, 2.2, (10.6, 9.8))
        sz(bogen((x, y + 1.75 - math.hypot(x - 10.6, z - 9.8) * 0.3, z), 1.0, a, a + 160, 0.16, n=5), SAUERKRAUT.mit(hell=rng.choice((-0.6, 0.6))), kontur=False)
    wurst(sz, (3.2, y + 0.95, 9.0), (10.8, y + 0.95, 4.6), 1.0)
    wurst(sz, (4.2, y + 0.95, 11.2), (9.4, y + 1.5, 7.2), 1.0, durchhang=0.4)
    sz(huckelig(ei((4.0, y + 0.3, 6.0), (1.3, 0.7, 1.1)), 0.1, 0.5), SENF)
    return sz


@speise("tarte_flambee", "brett", stufen=3)
def _():
    sz, rng = Szene(), random.Random(6)
    y = brett(sz, 7.4, 5.4, 0.8, HOLZ, griff=False)
    fl = kasten((8, y + 0.35, 8), (6.7, 0.35, 4.7), 0.3)
    innen = kasten((8, y + 0.5, 8), (5.95, 0.5, 3.95), 0.4)
    ritz = lambda p, n: (np.abs(p[..., 0] - 5.6) < 0.16) | (np.abs(p[..., 0] - 10.4) < 0.16)
    sz(huckelig(fl, 0.1, 0.9), KRUSTE.mit(muster=lambda p, n: (rauschen(p, 0.8, 9) - 0.5) * 4.4, flecken=((ritz, KRUSTE.mit(hell=-3.0)),)))
    sz(huckelig(innen, 0.05, 1.2), SAHNE.mit(hell=-0.6, muster=lambda p, n: (rauschen(p, 1.2, 9) - 0.66) * 3.0, flecken=((ritz, KRUSTE.mit(hell=-3.0)),)), kontur=False)
    speck_ = stoff("#b8412e", dunkel=0.18, hell=0.94, glanz=0.5)
    for i in range(26):
        x, z = 2.7 + rng.random() * 10.6, 4.7 + rng.random() * 6.6
        a = rng.random() * 180
        if i % 2:
            sz(gedreht(kasten((x, y + 1.05, z), (0.65, 0.2, 0.26), 0.08), (x, y + 1, z), y=a), speck_, wichtig=1.4)
        else:
            sz(bogen((x, y + 0.98, z), 0.8, a, a + 160, 0.18, n=5), ZWIEBEL_ROT if i % 4 else ZWIEBEL, wichtig=1.3)
    garnitur(sz, rng, 8, 5.0, y + 1.1, abstand=1.6)
    return sz


@speise("strawberry_cake", "teller", stufen=4)
def _():
    sz = Szene()
    y = holzteller(sz, 7.0)
    st_ = kuchen(sz, y, 5.8, 3.0, KRUME.mit(hell=-0.5), KRUME, lagen=((1.6, 0.42),), fuellung=SAHNE, decke=PREISEL.mit(leiter=ERDBEERE.leiter, glanz=1.0), weg=(40, 88))
    for ring_, n in ((4.5, 11), (2.6, 6), (0.0, 1)):
        for i in range(n):
            a = math.radians(i * 360 / n + ring_ * 10)
            x, z = 8 + math.cos(a) * ring_, 8 + math.sin(a) * ring_
            if float(st_(np.array([[x, y + 2, z]], np.float32))[0]) < 0.8:
                continue
            erdbeere(sz, (x, y + 2.85, z), 1.05, halb=True, dreh=-math.degrees(a) + 90)
    return sz


@speise("kaiserschmarrn", "pfanne")
def _():
    sz, rng = Szene(), random.Random(16)
    y = pfanne(sz, r=5.6, s=KUPFER, griff=GUSS)
    for i, (x, z) in enumerate(verteilt(rng, 13, 4.2, 1.7)):
        f = gedreht(kasten((x, y + 0.75 + (i % 3) * 0.45, z), (1.25 + rng.random() * 0.4, 0.5, 0.95), 0.4), (x, y + 0.75, z), x=rng.random() * 36 - 18, y=rng.random() * 180, z=rng.random() * 36 - 18)
        sz(f, PFANNKUCHEN.mit(muster=lambda p, n: (rauschen(p, 1.0, 5) - 0.42) * 2.6 + np.where(np.abs(n[..., 1]) < 0.5, 1.6, 0), flecken=((lambda p, n: (n[..., 1] > 0.5) & (rauschen(p, 0.6, 19) > 0.62), ZUCKER),)))
    for x, z in verteilt(rng, 7, 3.8, 1.9):
        sz(ei((x, y + 1.9, z), (0.4, 0.3, 0.32)), stoff("#4a2a22", dunkel=0.1, hell=0.7, glanz=0.4), wichtig=2.0)
    m = (12.2, 0, 11.8)
    schuessel(sz, 2.1, 2.0, TON, GLASUR, None, m=m, fuss=1.1, rand=0.38)
    sz(huckelig(walze((12.2, 1.35, 11.8), 1.65, 0.4), 0.08, 0.7), PREISEL)
    return sz


@speise("mint_tea", "flasche", neigung=18)
def _():
    sz = Szene()
    sp, _h = flasche(sz, stoff("#a8c44e", dunkel=0.28, hell=1.0, glanz=0.6, kuehl=130), "bauch")
    for x, h, d in ((6.6, 2.4, 20), (9.4, 3.6, 130), (8.0, 1.6, 70), (7.6, 4.6, -30)):
        blatt(sz, (x, h, 11.6), 2.0, 1.15, dreh=d, neig=35, s=MINZE)
    blatt(sz, (9.6, 10.2, 9.4), 2.2, 1.2, dreh=-20, neig=40, s=MINZE)
    blatt(sz, (10.0, 9.4, 8.4), 1.9, 1.1, dreh=40, neig=10, s=MINZE)
    sz(ring((8, 7.9, 8), 1.6, 0.26), stoff("#c9a25c", dunkel=0.26))
    return sz


@speise("strawberry_milk", "flasche", neigung=18)
def _():
    sz = Szene()
    flasche(sz, stoff("#f6b8c4", dunkel=0.4, hell=1.0, glanz=0.4, kuehl=340), "milch", voll=0.92, verschluss=stoff("#b9a27a", dunkel=0.24, hell=0.95, korn=0.5, zelle=0.5, kuehl=30))
    erdbeere(sz, (11.6, 0.2, 11.6), 1.5, neig=12)
    erdbeere(sz, (9.0, 0.1, 13.2), 1.15, neig=-8, dreh=60)
    sz(ring((8, 9.2, 8), 2.4, 0.26), stoff("#c9a25c", dunkel=0.26))
    return sz
