"""Die neuen Speisen und Getränke der Burgküche (30.12.2026, „was in die Zeit passt“) samt den Zutaten, die ihre Tische herstellen."""
from __future__ import annotations

import math
import random

import numpy as np

from speisen import *  # noqa: F401,F403
from speisen import _v
from speisen_oberwelt import (BRATENSOSSE, FORELLE, FORELLE_BAUCH, GOLDBRAUN, HONIG, KLARE_BRUEHE, MINZE, PFANNKUCHEN, PREISEL, RAHMSUPPE, ROTKRAUT, SALZ, SCHWARZ, SENF, ZUCKER, garnitur, knoblauch,
                              mandel)
from speisen_vorrat import BAND, LEINEN, MEHL, ROH, ROHFETT, aehre, beutel, buendel, pastete
from tafel import speise

SPECK = stoff("#b8412e", dunkel=0.18, hell=0.94, glanz=0.5, kuehl=0)
SCHWARTE = stoff("#b8571e", dunkel=0.15, hell=0.97, glanz=1.0, korn=0.5, zelle=1.5, kuehl=5)
SCHAUM = stoff("#fbf3df", dunkel=0.44, hell=1.0, korn=0.5, zelle=0.7, kuehl=45)
LINSE = stoff("#7a5230", dunkel=0.14, hell=0.92, glanz=0.5, kuehl=15)
ERBSE = stoff("#7dbb3c", dunkel=0.22, hell=1.0, glanz=0.6, kuehl=140)
HIRSE = stoff("#e9c765", dunkel=0.28, hell=1.0, glanz=0.3, korn=1.4, zelle=0.42, kuehl=35)
APFEL = stoff("#cf3a2a", dunkel=0.16, hell=0.98, glanz=0.8, kuehl=355)
MANDELGUSS = stoff("#f3dfae", dunkel=0.34, hell=1.0, glanz=0.4, kuehl=40)


def aepfelchen(sz, m, g=1.0, s=APFEL):
    x, y, z = m
    sz(ohne(ei((x, y + 1.25 * g, z), (1.45 * g, 1.3 * g, 1.45 * g)), kugel((x, y + 2.9 * g, z), 0.62 * g)), s)
    sz(kapsel((x, y + 2.2 * g, z), (x + 0.2 * g, y + 3.1 * g, z), 0.17 * g), STIEL, wichtig=1.5)


# ================================================================== Gefäße und Zutaten

def krug(sz, inhalt=None, schaum=None, m=M, h=8.6, r=3.9, s=HOLZ):
    """Der Holzkrug aus Dauben, mit Eisenreifen und Henkel."""
    x, y, z = m
    sz.gefaess = (x + 0.6, z, r + 0.6)
    dauben = lambda p, n: np.where(np.abs(np.sin(np.arctan2(p[..., 2] - z, p[..., 0] - x) * 6)) < 0.13, -2.4, 0.0) + maserung(0.8, 1)(p, n)
    reif = lambda p, n: ((np.abs(p[..., 1] - y - 1.5) < 0.62) | (np.abs(p[..., 1] - y - h + 1.5) < 0.62)) & (np.hypot(p[..., 0] - x, p[..., 2] - z) > r - 0.35)
    sz(strang([(x + r - 0.1, y + h * 0.82, z), (x + r + 2.3, y + h * 0.8, z), (x + r + 2.6, y + h * 0.5, z), (x + r + 2.0, y + h * 0.22, z), (x + r, y + h * 0.2, z)], 0.68), s.mit(muster=maserung(0.8, 1), hell=-0.8))
    prof = [(0, 0), (r + 0.35, 0), (r + 0.2, 0.6), (r, h), (r - 0.75, h), (r - 0.7, 1.0), (0, 1.0)]
    sz(drehkoerper((x, y, z), prof, 0.1), s.mit(muster=dauben, flecken=((reif, GUSS.mit(hell=1.2)),)))
    if inhalt is not None:
        sz(walze((x, y + h - 1.3, z), r - 0.7, 0.8), inhalt, kontur=False)
    if schaum is not None:
        sz(huckelig(vereint(ei((x, y + h + 0.1, z), (r - 0.15, 1.7, r - 0.15)), kugel((x - r * 0.72, y + h - 0.3, z + r * 0.55), 1.05), kapsel((x + r * 0.35, y + h - 0.2, z + r * 0.92), (x + r * 0.38, y + h - 1.9, z + r * 1.02), 0.72, 0.5)), 0.2, 1.0, 5), schaum)


def kelch(sz, inhalt=None, m=M, s=ZINN, h=10.6):
    """Ein Zinnkelch mit Knauf am Stiel."""
    x, y, z = m
    sz.gefaess = (x, z, 4.05)
    prof = [(0, 0), (3.5, 0), (3.5, 0.5), (1.5, 1.2), (0.75, 2.2), (0.75, 2.8), (1.45, 3.4), (0.8, 4.0), (0.85, 4.7), (2.9, 5.8), (3.9, 7.8), (4.05, h), (3.45, h), (3.3, 7.9), (2.5, 6.6), (0, 6.0)]
    zier = lambda p, n: (np.abs(p[..., 1] - y - 8.6) < 0.4) & (np.hypot(p[..., 0] - x, p[..., 2] - z) > 3.75)
    sz(drehkoerper((x, y, z), prof, 0.08), s.mit(flecken=((zier, GOLD),)))
    if inhalt is not None:
        sz(walze((x, y + h - 1.2, z), 3.45, 0.55), inhalt, kontur=False)


@speise("wooden_mug", "krug", neigung=24, drehung=-14)
def _():
    sz = Szene()
    krug(sz)
    return sz


@speise("pewter_goblet", "krug", neigung=22)
def _():
    sz = Szene()
    kelch(sz)
    return sz


# ------------------------------------------------------------------ zum Tischdecken (2.0): leere Teller mit Besteck und ein Leuchter

def besteck(sz, x=None, s=ZINN, griff=HOLZ_DUNKEL):
    """Messer rechts, Löffel links vom Teller."""
    sz(kapsel((14.9, 0.45, 12.4), (14.9, 0.45, 9.0), 0.42, 0.5), griff)
    sz(kasten((14.9, 0.42, 6.0), (0.5, 0.16, 3.0), 0.12), s)
    sz(kapsel((1.1, 0.4, 12.4), (1.1, 0.4, 6.4), 0.32), s if griff is HOLZ_DUNKEL else griff)
    sz(ei((1.1, 0.42, 5.0), (0.95, 0.42, 1.35)), s if griff is HOLZ_DUNKEL else griff)


@speise("wooden_plate", "teller", neigung=42)
def _():
    sz = Szene()
    teller(sz, 5.6, 0.1, HOLZ.mit(muster=lambda p, n: np.sin(np.hypot(p[..., 0] - 8, p[..., 2] - 8) * 3.1) * 0.7 + (rauschen(p, 1.0, 3) - 0.5) * 1.2))
    besteck(sz, griff=HOLZ_HELL, s=ZINN)
    return sz


@speise("pewter_plate", "teller", neigung=42)
def _():
    sz = Szene()
    # (von oben fällt das volle Licht darauf: ein dunkleres Zinn als beim Kelch, sonst sähe es aus wie weißes Porzellan)
    teller(sz, 5.6, 0.1, stoff("#8d9299", dunkel=0.17, hell=0.86, glanz=0.6, kuehl=270, bunt_dunkel=2.0, korn=0.12, zelle=1.2), GOLD)
    besteck(sz, griff=HOLZ_DUNKEL, s=ZINN)
    return sz


@speise("candlestick", "krug", neigung=16)
def _():
    """Ein dreiarmiger Leuchter aus Messing, die Kerzen brennen."""
    sz = Szene()
    sz.gefaess = (8, 8, 7.8)
    messing = stoff("#d0a040", dunkel=0.16, hell=1.0, glanz=0.9, kuehl=15)
    wachs = stoff("#f4ead0", dunkel=0.42, hell=1.0, kuehl=40)
    sz(drehkoerper((8, 0, 8), [(0, 0), (3.6, 0), (3.4, 0.7), (1.6, 1.3), (0.7, 2.4), (0.7, 3.4), (1.3, 4.0), (0.6, 4.8), (0.6, 7.2), (1.2, 7.8), (0.6, 8.4), (0.6, 9.2), (0, 9.4)], 0.08), messing)
    for k in (-1, 1):
        sz(strang([(8 + k * 0.4, 5.6, 8), (8 + k * 2.6, 5.0, 8), (8 + k * 4.6, 5.8, 8), (8 + k * 5.2, 7.8, 8)], 0.45), messing)
    for x, y, h in ((8, 9.2, 4.2), (2.8, 7.8, 3.4), (13.2, 7.8, 3.8)):
        sz(drehkoerper((x, y, 8), [(0, 0), (1.5, 0.3), (1.7, 0.9), (0.9, 0.9), (0, 0.9)], 0.08), messing)
        sz(walze((x, y + 0.8 + h / 2, 8), 0.72, h / 2, 0.15), wachs)
        sz(kapsel((x + 0.5, y + h - 0.4, 8.4), (x + 0.55, y + h - 1.4, 8.45), 0.24), wachs.mit(hell=0.6))
        sz(drehkoerper((x, y + 0.8 + h, 8), [(0, 0), (0.62, 0.7), (0.5, 1.5), (0.1, 2.6)], 0.1), stoff("#ffb428", dunkel=0.5, hell=1.0, eigen=0.95), wichtig=2)
        sz(kugel((x, y + 1.5 + h, 8.3), 0.42), stoff("#fff4b8", dunkel=0.7, hell=1.0, eigen=1.0), wichtig=2)
    return sz


@speise("butter", "frucht")
def _():
    sz = Szene()
    y = holzteller(sz, 6.8)
    f = gedreht(kasten((8, y + 1.9, 7.6), (4.6, 1.9, 2.7), 0.45), (8, 0, 7.6), y=16)
    sz(f, BUTTER.mit(muster=lambda p, n: (rauschen(p, 1.8, 5) - 0.5) * 0.9))
    for k, x in enumerate((3.0, 4.2)):
        sz(gedreht(kasten((x, y + 0.45, 10.6 + k * 0.5), (0.45, 1.5, 2.2), 0.2), (x, y + 0.4, 10.6), z=70, y=16), BUTTER.mit(hell=0.4))
    sz(kapsel((9.6, y + 0.5, 12.0), (14.6, y + 1.2, 10.4), 0.36), HOLZ_DUNKEL)
    sz(gedreht(ei((8.4, y + 0.45, 12.4), (1.9, 0.26, 0.8)), (8.4, y + 0.45, 12.4), y=17), ZINN)
    return sz


@speise("cream", "krug", neigung=26)
def _():
    sz = Szene()
    prof = [(0, 0), (3.0, 0), (4.6, 2.0), (4.8, 4.4), (3.4, 6.8), (3.3, 8.2), (4.0, 9.4), (3.4, 9.5), (2.7, 8.2), (0, 7.6)]
    tuelle = lambda p: drehkoerper((8, 0, 8), prof, 0.1)(p) - np.clip((p[..., 1] - 7.6) * 0.28, 0, 0.6) * np.clip(-(p[..., 0] - 8) / 3.0, 0, 1) ** 3 * 1.6
    sz(strang([(11.0, 8.4, 8), (13.6, 8.0, 8), (13.8, 5.2, 8), (12.4, 3.6, 8)], 0.62), TON)
    sz(tuelle, TON.mit(flecken=((lambda p, n: (p[..., 1] > 4.9 + np.sin(np.arctan2(p[..., 2] - 8, p[..., 0] - 8) * 5) * 0.5), GLASUR),)))
    sz(walze((8, 8.3, 8), 3.0, 0.5), SAHNE, kontur=False)
    return sz


@speise("curd", "schuessel")
def _():
    sz = Szene()
    y, r = schuessel(sz, s=HOLZ, innen=HOLZ_HELL, streif=None)
    sz(huckelig(ei((8, y - 0.2, 8), (r, 2.0, r)), 0.34, 0.9), SAHNE.mit(glanz=0.3))
    sz(gewellt(ring((8, 4.4, 8), 5.7, 0.36), (8, 0, 8), 0.2, 9), LEINEN)
    return sz


@speise("lard", "schuessel")
def _():
    sz = Szene()
    y, r = schuessel(sz, 5.0, 5.2, STEINGUT, CREME, None)
    weiss = stoff("#f4ecdc", dunkel=0.42, hell=1.0, glanz=0.5, kuehl=40, flecken=((lambda p, n: rauschen(p, 0.6, 6) > 0.8, stoff("#c98a4a", dunkel=0.24, hell=0.95)),))
    sz(huckelig(ei((8, y + 0.1, 8), (r, 1.2, r)), 0.14, 1.1), weiss)
    sz(gedreht(kasten((9.6, y + 2.4, 7.4), (0.5, 3.0, 0.24), 0.12), (9.6, y, 7.4), z=-24, x=-14), HOLZ_HELL)
    return sz


@speise("dough", "laib")
def _():
    sz = Szene()
    y = rundbrett(sz, 7.0, 0.7)
    sz(huckelig(weich(1.0, ei((7.8, y + 2.0, 7.6), (5.0, 2.8, 4.4)), ei((10.0, y + 1.4, 9.4), (3.0, 1.8, 2.4))), 0.1, 2.2), TEIG.mit(hell=0.7, flecken=((lambda p, n: (n[..., 1] > 0.3) & (rauschen(p, 0.8, 11) > 0.72), MEHL),)))
    sz(strang([(5.4, y + 4.0, 9.2), (7.6, y + 4.7, 8.6), (9.6, y + 4.1, 7.0)], 0.3), TEIG.mit(hell=-1.0), kontur=False)
    for x, z in ((3.2, 11.4), (12.4, 12.0), (12.8, 5.2)):
        sz(huckelig(ei((x, y + 0.1, z), (1.1, 0.24, 0.8)), 0.1, 0.5), MEHL, kontur=False)
    return sz


@speise("castle_spice", "frucht", neigung=28)
def _():
    sz = Szene()
    beutel(sz, stoff("#7a8a3a", dunkel=0.18, hell=0.98, korn=1.8, zelle=0.45, kuehl=110, flecken=((lambda p, n: rauschen(p, 0.42, 6) > 0.72, GURKE.mit(leiter=stoff("#c8442a", dunkel=0.18).leiter)), (lambda p, n: rauschen(p, 0.42, 16) > 0.74, SALZ))), band_=stoff("#a8322a", dunkel=0.15))
    sz(ring((8, 5.4, 8), 3.4, 0.4), stoff("#a8322a", dunkel=0.15, hell=0.92))
    blatt(sz, (12.6, 0.6, 11.6), 3.0, 1.0, dreh=-20, neig=8)
    knoblauch(sz, (3.6, 0, 12.0), 1.0)
    return sz


@speise("gingerbread_spice", "frucht", neigung=28)
def _():
    from speisen_welten import sternanis
    sz = Szene()
    beutel(sz, stoff("#9c5a28", dunkel=0.15, hell=0.96, korn=1.6, zelle=0.45, kuehl=10), band_=GOLD)
    sz(ring((8, 5.4, 8), 3.4, 0.4), GOLD)
    sternanis(sz, (12.4, 0.5, 11.8), 1.9, 10)
    for k in (0, 1):
        sz(gedreht(ohne(kapsel((1.6, 0.6 + k * 0.9, 12.0), (6.0, 0.6 + k * 0.9, 13.2), 0.55), kapsel((0.6, 0.6 + k * 0.9, 11.8), (7.0, 0.6 + k * 0.9, 13.4), 0.24)), (4, 1, 12.6), y=k * 24), stoff("#a45a2a", dunkel=0.16, hell=0.95, kuehl=10))
    return sz


@speise("raw_goose", "frucht")
def _():
    sz = Szene()
    haehnchen(sz, (8.6, 0, 8), stoff("#f2c9a8", dunkel=0.28, hell=1.0, glanz=0.5, kuehl=5), g=1.34, dreh=-22)
    sz(strang([(12.8, 4.0, 5.4), (14.6, 5.4, 4.8), (15.0, 7.2, 5.4)], 0.95, 0.7), stoff("#f2c9a8", dunkel=0.28, hell=1.0, glanz=0.5, kuehl=5))
    return sz


def schote(sz, m, l=5.0, dreh=0.0, neig=0.0):
    """Eine offene Erbsenschote."""
    x, y, z = m
    gr = ERBSE.mit(leiter=stoff("#4f9a30", dunkel=0.16, hell=0.96, kuehl=160).leiter)
    f = weich(0.3, *[kapsel((x + a, y + 0.9, z + b), (x + c, y + 0.9, z + d), 1.1, 1.1) for a, b, c, d in ((-l * 0.4, 0.3, 0, -0.3), (0, -0.3, l * 0.4, 0.3))], kapsel((x + l * 0.4, y + 0.9, z + 0.3), (x + l * 0.62, y + 1.1, z + 0.6), 0.6, 0.12))
    offen = weich(0.3, *[kapsel((x + a, y + 1.7, z + b), (x + c, y + 1.7, z + d), 0.8, 0.8) for a, b, c, d in ((-l * 0.36, 0.3, 0, -0.3), (0, -0.3, l * 0.36, 0.3))])
    sz(gedreht(ohne(f, offen), m, y=dreh, x=neig), gr)
    for i in range(5):
        t = -0.34 + i * 0.17
        sz(gedreht(kugel((x + l * t, y + 1.3, z + abs(t) * 0.9 - 0.2), 0.74), m, y=dreh, x=neig), ERBSE, wichtig=1.2)
    sz(gedreht(strang([(x - l * 0.48, y + 0.9, z + 0.4), (x - l * 0.62, y + 1.4, z + 0.6), (x - l * 0.74, y + 2.2, z + 0.4)], 0.32), m, y=dreh, x=neig), STIEL)


@speise("peas", "frucht", neigung=46)
def _():
    sz = Szene()
    schote(sz, (8.2, 0, 5.6), 10.0, dreh=18)
    schote(sz, (7.6, 0, 10.6), 9.0, dreh=-14)
    for x, z in ((12.6, 13.0), (14.0, 11.4), (2.8, 13.4)):
        sz(kugel((x, 0.85, z), 0.85), ERBSE, wichtig=1.2)
    return sz


@speise("lentils", "frucht", neigung=30)
def _():
    sz, rng = Szene(), random.Random(3)
    beutel(sz, LINSE.mit(korn=1.8, zelle=0.6), s=LEINEN)
    for i in range(14):
        x, z = ort(rng, 2.9)
        h = oben(sz, x, z) or 5.6
        sz(ei((x, h + 0.05, z), (0.62, 0.3, 0.62)), LINSE.mit(hell=rng.choice((-1.0, 0.4, 1.4))), wichtig=1.4)
    for x, z in ((12.0, 11.4), (13.0, 12.6), (11.4, 13.0), (3.4, 12.6)):
        sz(ei((x, 0.3, z), (0.72, 0.3, 0.72)), LINSE, wichtig=1.5)
    return sz


@speise("millet", "frucht", neigung=8)
def _():
    sz, rng = Szene(), random.Random(5)
    for i in range(5):
        t = i - 2
        a, b = _v((8 - t * 0.5, 0.6, 8)), _v((8 + t * 1.9, 11.2 - abs(t) * 0.7, 8 + (i % 2) * 0.7))
        sz(kapsel(a, b, 0.24), STIEL.mit(hell=0.8))
        for k in range(11):
            w = k * 2.4
            q = b + _v((math.cos(w) * 0.85 + t * 0.12 * k * 0.3, -1.6 + k * 0.44, math.sin(w) * 0.6))
            sz(kugel(q, 0.62), HIRSE.mit(hell=rng.choice((-0.8, 0, 0.8)), korn=0), wichtig=1.1)
    sz(gedreht(ring((8, 4.4, 8.2), 1.25, 0.48, 1.4), (8, 4.4, 8.2), x=8), BAND)
    return sz


# ================================================================== Vom Feuer

@speise("spare_ribs", "brett", neigung=42, stufen=2)
def _():
    sz, rng = Szene(), random.Random(2)
    y = brett(sz, 7.4, 5.2, 0.9, HOLZ_DUNKEL)
    glasur = stoff("#a8431a", dunkel=0.13, hell=0.98, glanz=1.0, korn=0.6, zelle=1.0, kuehl=0)
    for i in range(6):
        x = 3.4 + i * 1.85
        sz(gedreht(kapsel((x, y + 1.25, 4.6), (x + 0.5, y + 1.15, 10.8), 1.12, 1.0), (x, y, 8), y=-3), glasur.mit(muster=lambda p, n: (rauschen(p, 0.9, 4) - 0.5) * 2.4))
        sz(kapsel((x + 0.5, y + 1.15, 10.8), (x + 0.62, y + 1.15, 12.6), 0.42, 0.48), KNOCHEN, wichtig=1.2)
        sz(kapsel((x, y + 1.25, 4.6), (x - 0.05, y + 1.25, 3.3), 0.42, 0.46), KNOCHEN, wichtig=1.2)
    garnitur(sz, rng, 9, 4.2, y + 2.2, abstand=1.5)
    return sz


@speise("stick_fish", "spiess", neigung=54)
def _():
    sz = Szene()
    a, b = _v((1.2, 1.7, 14.4)), _v((14.8, 1.7, 1.4))
    sz(kapsel(a, b, 0.4, 0.3), HOLZ_HELL)
    knusprig = stoff("#c07a2e", dunkel=0.15, hell=0.99, glanz=0.8, korn=0.5, kuehl=0)
    fisch(sz, (8.6, 0.4, 7.4), 11.4, knusprig, stoff("#e8bf78", dunkel=0.26, hell=1.0, glanz=0.6), dreh=45 + 180, marken=True, hoch=1.05, dick=1.1)
    for i in range(7):
        x, z = 8.6 + (i - 3) * 0.85, 7.4 - (i - 3) * 0.85
        h = oben(sz, x + 0.2, z + 0.3)
        if h:
            sz(kasten((x + 0.2, h + 0.08, z + 0.3), (0.2, 0.16, 0.2), 0.05), SALZ, wichtig=2.2, kontur=False)
    return sz


@speise("knights_skewer", "spiess", neigung=48)
def _():
    sz = Szene()
    st_ = lambda p, n: np.where(np.abs(((p[..., 0] - p[..., 2]) / 1.4 + 30) % 1.0 - 0.5) < 0.13, -3, 0.6)
    fl = lambda s, m, w: s(gedreht(kasten(m, (1.0, 1.15, 1.15), 0.4), m, y=-w), FLEISCH.mit(muster=st_))
    zw = lambda s, m, w: scheibe(s, m, 1.25, 0.6, ZWIEBEL.mit(muster=lambda p, n, c=_v(m): np.sin(np.linalg.norm(p - c, axis=-1) * 6) * 1.3), z=90, y=-w)
    sp = lambda s, m, w: s(gedreht(kasten(m, (0.4, 1.1, 1.1), 0.15), m, y=-w), SPECK.mit(muster=lambda p, n: np.where(np.sin(p[..., 1] * 5) > 0.4, 3.0, 0.0)))
    pz = lambda s, m, w: s(gedreht(schnitt(ei((m[0], m[1] - 0.2, m[2]), (1.1, 1.25, 1.2)), kasten(m, (0.75, 3, 3))), m, y=-w), PILZ.mit(muster=st_))
    spiess(sz, (1.0, 1.5, 14.2), (15.0, 1.5, 1.4), [fl, zw, sp, fl, pz, fl, zw, sp, fl], ZINN, 0.26)
    sz(ring((1.0, 1.5, 14.4), 0.75, 0.26), ZINN)
    return sz


@speise("venison_steak", "teller")
def _():
    sz, rng = Szene(), random.Random(2)
    y = teller(sz, 7.0)
    m = (7.4, y + 0.9, 7.4)
    f = vieleck(m, [(-4.0, 0.6), (-2.8, -2.6), (0.6, -3.2), (3.8, -1.6), (4.2, 1.4), (1.4, 3.0), (-2.2, 3.0)], 0.95, 0.6)
    streif_ = lambda p, n: (np.abs(((p[..., 0] + p[..., 2]) / 1.7 + 50) % 1.0 - 0.5) < 0.13) & (n[..., 1] > 0.5) | (np.abs(((p[..., 0] - p[..., 2]) / 1.7 + 50) % 1.0 - 0.5) < 0.11) & (n[..., 1] > 0.5)
    sz(huckelig(f, 0.1, 1.4), stoff("#6e3218", dunkel=0.1, hell=0.9, glanz=0.8, kuehl=0).mit(flecken=((streif_, stoff("#2a120a", dunkel=0.05, hell=0.5)),)))
    sz(walze((7.6, y + 2.15, 7.2), 1.25, 0.4, 0.25), BUTTER.mit(flecken=((lambda p, n: rauschen(p, 0.42, 5) > 0.68, KRAUT),)))
    for i in range(5):
        x = 10.6 + (i % 3) * 1.1
        sz(gedreht(kapsel((x, y + 0.5, 9.4 + i * 0.6), (x + 0.2, y + 0.5, 12.0), 0.5, 0.36), (x, y, 10), y=i * 9 - 16), KAROTTE.mit(hell=(i % 2) * 0.8 - 0.4))
    for x, z in ((4.4, 11.6), (5.8, 12.0), (5.0, 10.8)):
        beere(sz, (x, y, z), 0.55, PREISEL)
    blatt(sz, (9.4, y + 1.2, 11.6), 2.4, 1.0, dreh=30)
    return sz


@speise("sausage_roll", "laib")
def _():
    sz = Szene()
    br = KRUSTE.mit(hell=0.4, glanz=0.3)
    voll = weich(0.6, ei((8, 2.6, 8), (5.4, 2.9, 3.6)), kasten((8, 2.2, 8), (4.4, 2.0, 2.8), 1.4))
    spalt = gedreht(kasten((8, 5.0, 8.6), (7.0, 2.6, 1.0), 0.6), (8, 3, 8.6), x=12)
    sz(ohne(schnitt(voll, halbraum((8, 0.1, 8), (0, -1, 0))), spalt), br.mit(flecken=((lambda p, n: spalt(p) < 0.35, KRUME),)))
    wurst(sz, (0.8, 4.0, 9.0), (15.2, 4.0, 8.2), 1.25, durchhang=0.3)
    sz(strang([(3.2, 5.35, 9.0), (4.8, 5.45, 8.2), (6.4, 5.45, 9.4), (8.0, 5.45, 8.2), (9.6, 5.45, 9.2), (11.2, 5.45, 8.0), (12.8, 5.3, 8.8)], 0.42), SENF.mit(korn=0.3), wichtig=1.5)
    return sz


@speise("suckling_pig", "teller", neigung=38, stufen=4)
def _():
    sz, rng = Szene(), random.Random(3)
    y = platte(sz, 8.0, 5.9, SILBER, GOLD)
    for i, (x, z) in enumerate(((3.4, 10.6), (6.6, 12.2), (10.2, 12.2), (13.2, 10.4), (13.4, 5.4))):
        salatblatt(sz, (x, y + 0.3, z), 2.4, saat=i * 1.3)
    s = SCHWARTE.mit(muster=lambda p, n: np.where((n[..., 1] > 0.1) & ((np.abs(np.sin((p[..., 0] + p[..., 2]) * 1.6)) < 0.16) | (np.abs(np.sin((p[..., 0] - p[..., 2]) * 1.6)) < 0.16)) & (p[..., 0] > 6.4) & (p[..., 0] < 12.6), -2.6, (rauschen(p, 1.5, 4) - 0.5) * 1.6))
    rumpf = weich(1.3, ei((9.0, y + 2.9, 7.4), (4.6, 2.6, 2.7)), ei((11.4, y + 2.8, 7.4), (2.7, 2.6, 2.6)), ei((5.4, y + 3.0, 7.6), (2.4, 2.2, 2.1)))
    kopf = weich(0.7, ei((3.0, y + 3.1, 7.8), (2.1, 1.9, 1.75)), kapsel((2.2, y + 2.8, 7.9), (0.8, y + 2.6, 8.0), 1.05, 0.95))
    sz(rumpf, s)
    sz(kopf, s)
    sz(gedreht(walze((0.35, y + 2.6, 8.05), 0.98, 0.3, 0.1), (0.35, y + 2.6, 8.05), z=90), s.mit(hell=0.8))
    for k in (-0.38, 0.38):
        sz(kugel((0.1, y + 2.7, 8.05 + k), 0.24), SCHWARZ, wichtig=2.2)
    for k, z in ((1, 9.4), (-1, 6.2)):
        sz(gedreht(vieleck((3.6, y + 4.7, z), [(-0.9, -0.8 * k), (0.9, -0.7 * k), (0.2, 1.5 * k)], 0.24, 0.1), (3.6, y + 4.6, z), x=k * 26, z=18), s.mit(hell=-0.6), wichtig=1.2)
        sz(ei((2.2, y + 4.35, 7.8 + k * 1.05), (0.34, 0.26, 0.3)), SCHWARZ, wichtig=2.2)
    for x in (5.2, 11.6):
        sz(weich(0.5, kapsel((x, y + 1.6, 9.2), (x - 1.6, y + 0.7, 10.6), 1.05, 0.7), kapsel((x - 1.6, y + 0.7, 10.6), (x - 3.0, y + 0.55, 10.9), 0.62, 0.5)), s)
    sz(bogen((13.9, y + 3.6, 7.4), 0.6, 60, 400, 0.24, n=9, achse="z"), s)
    aepfelchen(sz, (0.4, y + 0.35, 8.1), 0.72)
    for i, (x, z) in enumerate(((5.0, 12.4), (8.4, 13.0), (12.0, 12.0))):
        aepfelchen(sz, (x, y + 0.2, z), 0.82)
    return sz


@speise("venison_haunch", "teller", stufen=4)
def _():
    sz, rng = Szene(), random.Random(3)
    y = brett(sz, 7.6, 5.4, 1.0, HOLZ_DUNKEL)
    s = stoff("#7e3a1a", dunkel=0.11, hell=0.94, glanz=0.9, korn=0.6, zelle=1.5, kuehl=0, muster=lambda p, n: (rauschen(p, 1.6, 4) - 0.5) * 2.2)
    f = weich(1.4, ei((9.4, y + 3.0, 7.0), (4.6, 3.0, 3.1)), kapsel((6.4, y + 2.6, 8.2), (3.4, y + 2.4, 9.4), 2.0, 0.95))
    schnittflaeche = halbraum((12.0, y + 3, 6.4), (0.86, 0.18, -0.35))
    zu = _v((12.2, y + 3.0, 6.2))
    sz(schnitt(f, schnittflaeche), s.mit(flecken=((lambda p, n: (schnittflaeche(p) > -0.35) & (np.linalg.norm(p - zu, axis=-1) < 0.8), KNOCHEN), (lambda p, n: (schnittflaeche(p) > -0.35) & (np.linalg.norm(p - zu, axis=-1) < 2.3), stoff("#b5564a", dunkel=0.18, hell=0.95, glanz=0.5, kuehl=350)))))
    sz(vereint(kapsel((3.4, y + 2.4, 9.4), (0.8, y + 2.3, 10.4), 0.72), kugel((0.2, y + 2.9, 10.2), 0.95), kugel((0.4, y + 1.7, 11.0), 0.95)), KNOCHEN)
    for i in range(2):
        m = (13.2 + i * 0.7, y + 0.6 + i * 0.5, 9.4 + i * 1.2)
        sz(gedreht(ei(m, (1.9, 0.42, 1.6)), m, y=24, z=8), s.mit(flecken=((lambda p, n, c=_v(m): (np.linalg.norm(p - c, axis=-1) < 1.4) & (n[..., 1] > 0.5), stoff("#b5564a", dunkel=0.18, hell=0.95, glanz=0.5, kuehl=350)),)))
    for d, x, z in ((20, 5.6, 5.0), (-14, 8.0, 4.4)):
        sz(strang([(x - 1.6, y + 0.4, z), (x, y + 0.7, z - 0.3), (x + 1.8, y + 0.4, z - 0.2)], 0.24), STIEL)
        for k in range(6):
            sz(ei((x - 1.4 + k * 0.6, y + 0.8, z + (0.4 if k % 2 else -0.5)), (0.28, 0.2, 0.6)), KRAUT.mit(hell=-0.4), wichtig=1.5)
    for x, z in ((4.6, 11.8), (6.0, 12.2), (7.2, 11.6), (5.2, 11.0)):
        beere(sz, (x, y, z), 0.6, PREISEL)
    pilzscheibe(sz, (9.6, y, 11.6), 1.2, dreh=30)
    pilzscheibe(sz, (11.4, y, 11.9), 1.0, dreh=-60)
    return sz


@speise("roast_goose", "teller", stufen=4)
def _():
    sz, rng = Szene(), random.Random(3)
    y = platte(sz, 8.0, 6.0, SILBER, GOLD)
    gans = stoff("#a9541c", dunkel=0.13, hell=0.98, glanz=1.0, korn=0.5, zelle=1.6, kuehl=0)
    haehnchen(sz, (8.4, y + 0.2, 7.2), gans, g=1.12, dreh=-16)
    for i, (x, z, w) in enumerate(((3.2, 10.4, "a"), (5.6, 12.0, "k"), (8.4, 12.6, "a"), (11.2, 12.0, "k"), (13.4, 10.2, "a"))):
        if w == "a":
            aepfelchen(sz, (x, y, z), 0.95)
        else:
            kloss(sz, (x, y, z), 1.2)
    sz(huckelig(ei((9.8, y + 0.7, 10.6), (3.6, 0.3, 0.8)), 0.06, 1), BRATENSOSSE)
    garnitur(sz, rng, 6, 5.4, y + 0.4, (8, 11.0), 1.8)
    return sz


@speise("spit_lamb", "teller", stufen=4)
def _():
    sz, rng = Szene(), random.Random(4)
    y = brett(sz, 7.6, 5.6, 1.0, HOLZ)
    s = stoff("#9a4e24", dunkel=0.13, hell=0.96, glanz=0.9, korn=0.6, zelle=1.5, kuehl=0, muster=lambda p, n: (rauschen(p, 1.4, 4) - 0.5) * 2.2)
    sz(kapsel((-0.6, y + 3.2, 9.6), (16.6, y + 3.2, 6.2), 0.36), GUSS.mit(hell=1.5))
    rumpf = weich(1.1, ei((8.4, y + 3.1, 7.8), (4.8, 2.4, 2.5)), ei((11.6, y + 3.2, 7.2), (2.4, 2.5, 2.5)), ei((4.8, y + 3.1, 8.6), (2.2, 2.2, 2.2)))
    rippen = lambda p, n: np.where((np.abs(np.sin((p[..., 0] - 0.2) * 2.1)) < 0.2) & (p[..., 0] > 5.6) & (p[..., 0] < 10.6) & (n[..., 1] < 0.9), -2.2, 0.0) + (rauschen(p, 1.4, 4) - 0.5) * 2.0
    sz(rumpf, s.mit(muster=rippen))
    for x, z, dx in ((11.8, 9.2, 1.8), (12.6, 5.8, 2.2), (4.6, 10.4, -1.8), (4.2, 7.0, -2.2)):
        sz(weich(0.5, kapsel((x, y + 2.4, z), (x + dx, y + 1.1, z + (1.2 if z > 8 else -0.6)), 1.1, 0.62)), s)
        sz(kapsel((x + dx, y + 1.1, z + (1.2 if z > 8 else -0.6)), (x + dx * 1.5, y + 0.9, z + (1.6 if z > 8 else -0.9)), 0.4, 0.45), KNOCHEN, wichtig=1.2)
    for i in range(4):
        sz(ei((6.2 + i * 1.6, (oben(sz, 6.2 + i * 1.6, 7.9) or y + 5) + 0.05, 7.9), (0.9, 0.24, 0.3)), MINZE, wichtig=1.5)
    knoblauch(sz, (8.0, y, 11.8), 1.0)
    blatt(sz, (10.4, y + 0.5, 11.6), 2.6, 1.4, dreh=14, s=MINZE)
    blatt(sz, (6.0, y + 0.5, 12.0), 2.4, 1.3, dreh=160, s=MINZE)
    return sz


# ================================================================== Kessel und Topf

@speise("lentil_stew", "schuessel")
def _():
    sz, rng = Szene(), random.Random(6)
    y, r = schuessel(sz, s=TON.mit(hell=-0.6))
    fluessig(sz, y, r, stoff("#8a5a2c", dunkel=0.15, hell=0.95, glanz=0.6, korn=1.2, zelle=0.6, kuehl=15))
    for i in range(24):
        x, z = ort(rng, 4.0)
        sz(ei((x, y + 0.12, z), (0.55, 0.26, 0.55)), LINSE.mit(hell=rng.choice((-1.0, 0.2, 1.2))), wichtig=1.2, kontur=False)
    for x, z in ((5.6, 6.4), (9.8, 5.8), (10.4, 9.8), (6.6, 10.2)):
        scheibe(sz, (x, y + 0.45, z), 1.15, 0.6, stoff("#c2603c", dunkel=0.18, hell=0.96, glanz=0.7), x=10, z=8, wichtig=1.2)
    for x, z in ((8.0, 7.8), (11.8, 7.6), (4.6, 8.6)):
        wuerfel(sz, (x, y + 0.2, z), 0.72, KAROTTE, dreh=x * 30, neig=10, rund=0.2)
    garnitur(sz, rng, 8, r - 0.8, y + 0.4, abstand=1.4)
    return sz


@speise("pea_soup", "schuessel")
def _():
    sz, rng = Szene(), random.Random(6)
    y, r = topf(sz, 5.6, 4.4, STEINGUT, CREME, STEINGUT)
    fluessig(sz, y, r, stoff("#9ab04a", dunkel=0.22, hell=1.0, glanz=0.5, korn=0.7, zelle=0.9, kuehl=120))
    for x, z in verteilt(rng, 9, 3.9, 1.4):
        sz(kugel((x, y + 0.05, z), 0.55), ERBSE, wichtig=1.3)
    speck(sz, (6.6, y + 0.1, 7.2), 4.0, 1.4, dreh=24)
    speck(sz, (9.6, y + 0.1, 9.2), 3.6, 1.3, dreh=-20)
    brotscheibe(sz, (12.0, 6.2, 5.4), 2.3, 2.3, 0.75, x=-16, y=-24, z=-26)
    return sz


@speise("millet_porridge", "schuessel")
def _():
    sz, rng = Szene(), random.Random(6)
    y, r = schuessel(sz, s=HOLZ_DUNKEL, innen=HOLZ, streif=None)
    sz(huckelig(ei((8, y - 0.4, 8), (r, 1.3, r)), 0.16, 0.5), HIRSE)
    sz(huckelig(weich(0.5, ei((8, y + 0.8, 7.8), (2.3, 0.36, 1.9)), kapsel((9.6, y + 0.8, 8.8), (11.4, y + 0.3, 10.4), 0.5, 0.4)), 0.05, 1), HONIG)
    for x, z in ((5.6, 9.4), (6.8, 10.4), (10.6, 6.0), (9.4, 5.2)):
        beere(sz, (x, y + 0.2, z), 0.72, krone=True)
    for x, z, a in ((7.4, 6.4, 20), (9.0, 9.6, 120), (5.6, 7.0, 70)):
        mandel(sz, (x, (oben(sz, x, z) or y) + 0.1, z), a, 0.8)
    return sz


@speise("beer_soup", "schuessel")
def _():
    sz, rng = Szene(), random.Random(6)
    y, r = topf(sz, 5.4, 4.6, ZINN, None, ZINN)
    fluessig(sz, y, r, stoff("#d89a38", dunkel=0.2, hell=1.0, glanz=0.8, kuehl=10))
    sz(huckelig(gedreht(walze((8, y + 0.02, 8), 2.6, 0.3, 0.2), (8, y, 8)), 0.12, 0.8), SCHAUM, kontur=False)
    for i in range(9):
        x, z = ort(rng, 4.0, innen=0.55)
        wuerfel(sz, (x, y + 0.2, z), 0.72, KRUSTE.mit(hell=0.6), dreh=rng.random() * 90, neig=14, rund=0.15)
    for i in range(10):
        x, z = ort(rng, 2.0)
        sz(kugel((x, (oben(sz, x, z) or y) + 0.05, z), 0.2), stoff("#8a4a20", dunkel=0.15), wichtig=1.8, kontur=False)
    return sz


@speise("knights_stew", "schuessel")
def _():
    sz, rng = Szene(), random.Random(16)
    y, r = topf(sz, 6.0, 4.8, GUSS)
    # Bügel und Füße: ein kleiner Kessel
    sz(bogen((8, y - 0.6, 8), 6.3, 8, 172, 0.36, n=14, achse="z"), GUSS.mit(hell=1.4))
    fluessig(sz, y, r, stoff("#8c4a20", dunkel=0.13, hell=0.94, glanz=0.8, korn=0.5, zelle=1.2, kuehl=5))
    for i, (x, z) in enumerate(((5.2, 6.4), (10.6, 6.2), (8.0, 10.8), (11.4, 9.4))):
        wuerfel(sz, (x, y + 0.2, z), 1.15, FLEISCH, dreh=i * 41, neig=10, rund=0.4)
    kohl = SALAT.mit(hell=0.6)
    for i, (x, z) in enumerate(((8.0, 5.0), (5.0, 9.8))):
        salatblatt(sz, (x, y + 0.2, z), 1.9, saat=i * 2, wellen=5, hoch=0.5, s=kohl)
    for i, (x, z) in enumerate(((7.8, 7.8), (9.8, 8.6), (6.6, 8.4))):
        wuerfel(sz, (x, y + 0.1, z), 0.85, (KAROTTE, stoff("#d8b8d0", dunkel=0.28, hell=1.0), KAROTTE)[i], dreh=i * 33, neig=10, rund=0.25)
    garnitur(sz, rng, 7, r - 1, y + 0.5, abstand=1.6)
    return sz


@speise("sauerbraten", "teller", stufen=2)
def _():
    sz, rng = Szene(), random.Random(4)
    y = teller(sz, 7.2, 0.2)
    dunkel_ = stoff("#6a2e1a", dunkel=0.09, hell=0.9, glanz=0.9, kuehl=0)
    for i in range(3):
        m = (5.2 + i * 1.9, y + 0.9 + i * 0.35, 6.6 - i * 0.3)
        sz(gedreht(huckelig(ei(m, (2.5, 0.62, 2.6)), 0.06, 1.2), m, y=16, z=16), dunkel_.mit(flecken=((lambda p, n, c=_v(m): (np.hypot((p[..., 0] - c[0]) / 2.5, (p[..., 2] - c[2]) / 2.6) < 0.8) & (n[..., 1] > 0.4), stoff("#8c4a34", dunkel=0.13, hell=0.93, glanz=0.6, korn=1.0, zelle=0.6)),)))
    sz(huckelig(weich(0.6, ei((7.4, y + 0.3, 8.8), (4.6, 0.42, 2.0)), ei((8.4, y + 2.1, 6.4), (1.6, 0.4, 1.4))), 0.06, 1.1), BRATENSOSSE)
    kloss(sz, (4.8, y, 10.6), 1.5)
    kloss(sz, (7.9, y, 11.4), 1.5)
    sz(huckelig(ei((11.6, y + 0.4, 9.6), (2.1, 1.1, 1.9)), 0.3, 0.6), ROTKRAUT)
    for x, z in ((6.4, 8.8), (9.4, 8.6), (8.0, 8.0)):
        sz(ei((x, y + 0.75, z), (0.4, 0.3, 0.32)), stoff("#4a2a22", dunkel=0.1, hell=0.75, glanz=0.5), wichtig=1.8)
    return sz


@speise("bread_dumplings", "teller")
def _():
    sz, rng = Szene(), random.Random(4)
    y = holzteller(sz, 7.0, 0.3)
    sz(huckelig(ei((8, y + 0.1, 8), (4.9, 0.5, 4.9)), 0.06, 1.2), RAHMSUPPE.mit(leiter=stoff("#d8b684", dunkel=0.26, hell=1.0).leiter))
    kloss(sz, (5.8, y, 6.6), 2.0)
    kloss(sz, (10.4, y, 7.0), 2.0)
    for i, (x, z) in enumerate(((5.2, 10.4), (7.8, 11.2), (10.6, 10.6), (8.0, 9.2))):
        pilzscheibe(sz, (x, y + 0.45, z), 1.15, dreh=i * 57)
    garnitur(sz, rng, 9, 4.6, y + 0.6, abstand=1.4)
    return sz


@speise("potato_pancakes", "teller")
def _():
    sz, rng = Szene(), random.Random(4)
    y = teller(sz, 7.0)
    puffer = stoff("#c07c2a", dunkel=0.15, hell=0.99, glanz=0.5, korn=1.6, zelle=0.55, kuehl=10)
    for i, (x, z, h) in enumerate(((5.0, 7.4, 0), (9.6, 6.0, 0), (7.4, 7.4, 0.85))):
        sz(huckelig(walze((x, y + 0.45 + h, z), 3.1, 0.42, 0.3), 0.3, 0.6, i), puffer)
    schuessel(sz, 2.1, 1.9, TON, GLASUR, None, m=(11.6, y - 0.1, 10.4), fuss=1.1, rand=0.36)
    sz(huckelig(ei((11.6, y + 1.3, 10.4), (1.65, 0.55, 1.65)), 0.1, 0.7), stoff("#ecca70", dunkel=0.28, hell=1.0, glanz=0.5, korn=0.8, zelle=0.7))
    sz(ei((7.4, y + 1.85, 7.2), (1.2, 0.5, 1.0)), SAHNE)
    garnitur(sz, rng, 5, 2.6, y + 1.4, (7.4, 7.4), 1.3)
    return sz


@speise("poor_knights", "teller")
def _():
    sz, rng = Szene(), random.Random(4)
    y = holzteller(sz, 6.9)
    gold = stoff("#d8943a", dunkel=0.18, hell=0.99, glanz=0.5, korn=0.7, zelle=1.0, kuehl=15)
    for i, (x, z, h, d) in enumerate(((6.2, 8.4, 0.5, 14), (8.0, 7.6, 1.5, -10), (9.6, 7.2, 2.5, 20))):
        brotscheibe(sz, (x, y + h, z), 3.3, 3.0, 0.95, x=-82, y=d, s=gold.mit(hell=-0.8), innen=gold.mit(flecken=((lambda p, n: (n[..., 1] > 0.5) & (rauschen(p, 0.6, 9) > 0.72), ZUCKER),)))
    sz(huckelig(weich(0.5, ei((9.6, y + 3.15, 7.4), (2.2, 0.32, 1.9)), kapsel((8.4, y + 3.0, 8.8), (7.4, y + 1.4, 10.4), 0.5, 0.42)), 0.05, 1), HONIG)
    for x, z in ((12.2, 11.2), (13.2, 9.8), (11.0, 12.2)):
        beere(sz, (x, y, z), 0.75, krone=True)
    return sz


# ================================================================== Pasteten und Brot

@speise("game_pie", "teller", stufen=4, neigung=50)
def _():
    sz = Szene()
    y = platte(sz, 7.8, 6.6, SILBER, None)
    s = stoff("#a8662a", dunkel=0.15, hell=0.95, glanz=0.6, kuehl=10, muster=lambda p, n: (rauschen(p, 1.8, 4) - 0.5) * 1.4)
    hell_ = stoff("#e6b868", dunkel=0.24, hell=1.0, glanz=0.4, kuehl=20)
    pastete(sz, y, s, 5.6, 4.6)
    sz.teile[-2].stoff = s
    sz.teile[-1].stoff = s.mit(hell=1.0)
    # ein Hirschkopf aus Teig auf dem Deckel
    o = y + 5.1
    sz(ei((8, o, 8.8), (1.1, 0.5, 1.7)), hell_)
    sz(ei((8, o + 0.1, 10.2), (0.7, 0.45, 0.8)), hell_)
    for k in (-1, 1):
        sz(gedreht(ei((8 + k * 1.5, o, 7.8), (0.9, 0.3, 0.4)), (8 + k * 1.5, o, 7.8), y=k * 20), hell_, wichtig=1.2)
        sz(strang([(8 + k * 0.6, o, 7.2), (8 + k * 1.8, o, 6.0), (8 + k * 1.9, o - 0.1, 4.4)], 0.36, 0.26), hell_, wichtig=1.3)
        sz(kapsel((8 + k * 1.5, o, 6.3), (8 + k * 3.2, o - 0.2, 5.6), 0.3, 0.2), hell_, wichtig=1.3)
        sz(kapsel((8 + k * 1.85, o, 5.2), (8 + k * 3.0, o - 0.2, 4.4), 0.26, 0.18), hell_, wichtig=1.3)
        sz(kugel((8 + k * 0.62, o + 0.42, 8.6), 0.22), SCHWARZ, wichtig=2.2)
    for a in (10, 40, 140, 170):
        w = math.radians(a)
        blatt(sz, (8 + math.cos(w) * 3.9, o - 0.35, 8 + math.sin(w) * 3.9), 2.2, 1.2, dreh=a + 90, neig=2, s=hell_)
    for a in range(0, 360, 30):
        w = math.radians(a)
        sz(kugel((8 + math.cos(w) * 5.75, y + 2.4, 8 + math.sin(w) * 5.75), 0.5), hell_, wichtig=1.1)
    return sz


@speise("rye_loaf", "laib")
def _():
    sz = Szene()
    s = stoff("#7a4622", dunkel=0.12, hell=0.9, korn=0.8, zelle=1.1, kuehl=10)
    laib(sz, (8, 0, 7.6), 6.4, 5.2, 5.0, s, schnitte=3)
    # angeschnitten: eine Scheibe liegt davor
    brotscheibe(sz, (10.6, 0.5, 12.6), 2.8, 2.6, 0.8, x=-86, y=24, s=s, innen=stoff("#c49a68", dunkel=0.24, hell=0.98, korn=0.8, zelle=0.5, kuehl=20))
    return sz


@speise("cheese_flatbread", "brett", stufen=4)
def _():
    sz, rng = Szene(), random.Random(8)
    y = rundbrett(sz, 7.3, 0.8, HOLZ_DUNKEL)
    sz(walze((8, y + 0.4, 8), 6.1, 0.45, 0.2), KRUSTE)
    sz(huckelig(ring((8, y + 0.7, 8), 5.8, 0.72, 0.85), 0.2, 1.3, 6), KRUSTE.mit(muster=lambda p, n: (rauschen(p, 1.0, 9) - 0.5) * 4.0))
    sz(huckelig(walze((8, y + 0.65, 8), 5.4, 0.45, 0.2), 0.14, 1.2, 3), KAESE_HELL.mit(flecken=((lambda p, n: rauschen(p, 1.2, 40) > 0.66, KAESE.mit(hell=-2.2)),)), kontur=False)
    for i in range(7):
        x, z = ort(rng, 4.2)
        a = rng.random() * 360
        sz(bogen((x, y + 1.15, z), 0.95, a, a + 240, 0.24, n=6), ZWIEBEL_ROT, wichtig=1.3)
    for a in (0, 90):
        w = math.radians(a + 20)
        c, s_ = math.cos(w), math.sin(w)
        sz(kasten((8, -5, 8), (0.1, 0.1, 0.1)), KRUSTE, kontur=False)
    garnitur(sz, rng, 10, 4.6, y + 1.0, abstand=1.6)
    return sz


@speise("braided_loaf", "laib")
def _():
    sz = Szene()
    s = stoff("#c47a2c", dunkel=0.16, hell=0.98, glanz=0.9, korn=0.4, kuehl=10)
    for k in range(3):
        pts = []
        for i in range(25):
            t = i / 24
            w = t * math.tau * 2.4 + k * math.tau / 3
            dicke = math.sin(math.pi * (0.08 + 0.84 * t)) ** 0.6
            pts.append((1.6 + t * 12.8, 1.7 + math.sin(w) * 0.95 * dicke + 0.5 * dicke, 8 + math.cos(w) * 2.1 * dicke))
        f = vereint(*[kapsel(pts[i], pts[i + 1], 0.55 + 1.0 * math.sin(math.pi * (0.06 + 0.88 * i / 24)) ** 0.7, 0.55 + 1.0 * math.sin(math.pi * (0.06 + 0.88 * (i + 1) / 24)) ** 0.7) for i in range(24)])
        sz(gedreht(f, (8, 0, 8), y=22), s.mit(hell=(0.0, 0.6, -0.5)[k], flecken=((lambda p, n: (n[..., 1] > 0.4) & (rauschen(p, 0.55, 31) > 0.76), ZUCKER),)))
    return sz


@speise("lard_bread", "brett")
def _():
    sz, rng = Szene(), random.Random(4)
    y = brett(sz, 7.0, 5.2, 0.9, HOLZ)
    dunkelbrot = stoff("#7a4622", dunkel=0.12, hell=0.9, korn=0.8, kuehl=10)
    m = (7.4, y + 0.55, 7.8)
    brotscheibe(sz, m, 4.9, 4.4, 1.1, x=-88, y=10, s=dunkelbrot, innen=stoff("#b88a58", dunkel=0.22, hell=0.96, korn=0.8, zelle=0.5))
    sz(huckelig(ei((7.3, y + 1.15, 7.4), (3.9, 0.55, 3.5)), 0.14, 0.9), stoff("#f4ecdc", dunkel=0.42, hell=1.0, glanz=0.5, kuehl=40))
    for i in range(12):
        x, z = ort(rng, 2.8, (7.3, 7.4))
        h = oben(sz, x, z) or y
        wuerfel(sz, (x, h + 0.1, z), 0.4, stoff("#a8622a", dunkel=0.16, hell=0.95, glanz=0.6), dreh=rng.random() * 90, rund=0.1)
    for x, z in ((5.8, 6.4), (8.8, 8.4)):
        zwiebelring(sz, (x, (oben(sz, x, z) or y) + 0.2, z), 1.0, 0.22, ZWIEBEL)
    for x, z in ((13.0, 10.0), (12.2, 11.4)):
        sz(kugel((x, y + 0.75, z), 0.78), stoff("#c8264c", dunkel=0.17, hell=0.95, glanz=0.6, kuehl=345).mit(flecken=((lambda p, n: p[..., 2] > z + 0.35, SAHNE),)), wichtig=1.2)
    garnitur(sz, rng, 7, 3.0, y + 1.4, (7.3, 7.4), 1.2)
    return sz


@speise("maultaschen", "teller")
def _():
    sz, rng = Szene(), random.Random(4)
    y = holzteller(sz, 7.0, 0.4)
    sz(huckelig(ei((8, y + 0.1, 8), (4.9, 0.5, 4.9)), 0.05, 1.2), KLARE_BRUEHE)
    teig = stoff("#efd9a2", dunkel=0.3, hell=1.0, glanz=0.5, kuehl=40)
    for i, (x, z, d, h) in enumerate(((5.4, 6.6, 14, 0), (10.2, 6.4, -12, 0), (6.4, 10.2, -8, 0), (10.6, 10.0, 16, 0), (8.0, 8.2, 40, 1.1))):
        m = (x, y + 0.75 + h, z)
        zu = lambda p, c=_v(m), dd=d: (p - c) @ __import__("form")._dreh(0, dd, 0)
        rand = lambda p, n, zu=zu: (np.maximum(np.abs(zu(p)[..., 0]) - 1.75, np.abs(zu(p)[..., 2]) - 1.3) > 0) & (np.sin((zu(p)[..., 0] + zu(p)[..., 2]) * 7) > 0.2)
        sz(gedreht(weich(0.4, kasten(m, (2.2, 0.2, 1.75), 0.15), ei(m, (1.75, 0.95, 1.3))), m, y=d), teig.mit(flecken=((rand, teig.mit(hell=-1.8)), (lambda p, n: (n[..., 1] > 0.7) & (rauschen(p, 0.9, 6) > 0.7), teig.mit(leiter=stoff("#b9c078", dunkel=0.26, hell=1.0).leiter)))))
    for i in range(6):
        x, z = ort(rng, 3.4)
        sz(bogen((x, (oben(sz, x, z) or y) + 0.12, z), 0.8, i * 60, i * 60 + 200, 0.2, n=5), stoff("#b0682c", dunkel=0.18, hell=0.95, glanz=0.4), wichtig=1.4)
    garnitur(sz, rng, 9, 4.6, y + 0.6, abstand=1.3)
    return sz


@speise("smoked_fish_board", "brett", neigung=46, stufen=2)
def _():
    from speisen_vorrat import RAEUCHER
    sz, rng = Szene(), random.Random(4)
    y = brett(sz, 7.6, 5.4, 0.9, HOLZ_DUNKEL)
    fisch(sz, (7.6, y, 6.0), 12.6, RAEUCHER, stoff("#e8b45c", dunkel=0.26, hell=1.0, glanz=0.8, kuehl=15), dreh=-5, hoch=1.05)
    for i in range(2):
        brotscheibe(sz, (3.8 + i * 1.0, y + 0.5 + i * 0.6, 10.8 - i * 0.3), 2.0, 1.9, 0.7, x=-84, y=12, s=stoff("#7a4622", dunkel=0.12, hell=0.9, kuehl=10), innen=stoff("#c49a68", dunkel=0.24, hell=0.98, korn=0.8, zelle=0.5))
    schuessel(sz, 1.7, 1.5, TON, GLASUR, None, m=(8.6, y - 0.1, 11.2), fuss=1.0, rand=0.32)
    sz(huckelig(ei((8.6, y + 1.05, 11.2), (1.3, 0.45, 1.3)), 0.08, 0.6), SAHNE.mit(flecken=((lambda p, n: rauschen(p, 0.42, 5) > 0.74, KRAUT),)))
    for x, z in ((12.0, 10.6), (13.2, 11.6)):
        zwiebelring(sz, (x, y + 0.3, z), 1.0, 0.24, ZWIEBEL_ROT)
    blatt(sz, (12.0, y + 0.5, 12.0), 2.4, 0.9, dreh=20)
    return sz


# ================================================================== Süßes

@speise("honey_waffles", "teller", neigung=54)
def _():
    sz = Szene()
    y = holzteller(sz, 6.9)
    s = stoff("#d6953e", dunkel=0.18, hell=0.99, glanz=0.4, kuehl=15)
    for i, (x, z, d, h) in enumerate(((8.0, 8.0, 0, 0),)):
        m = (x, y + 0.6 + h, z)
        zu = lambda p, c=_v(m), dd=d: (p - c) @ __import__("form")._dreh(0, dd, 0)
        herz_ = Szene()
        for k in range(5):
            a = math.radians(k * 72 - 90)
            herz_(gedreht(ei((x + math.cos(a) * 3.0, m[1], z + math.sin(a) * 3.0), (2.7, 0.75, 2.35)), (x + math.cos(a) * 3.0, m[1], z + math.sin(a) * 3.0), y=-math.degrees(a)), s)
        f = vereint(*[t.form for t in herz_.teile], walze(m, 2.4, 0.7, 0.2))
        gitter = lambda p, zu=zu: np.maximum(np.abs((zu(p)[..., 0] / 1.9 + 50) % 1.0 - 0.5), np.abs((zu(p)[..., 2] / 1.9 + 50) % 1.0 - 0.5))
        mulden = lambda p, g=gitter, yy=m[1]: np.maximum((g(p) - 0.3) * 1.9, yy + 0.3 - p[..., 1])
        sz(gedreht(ohne(f, mulden), m, y=d), s.mit(muster=lambda p, n, g=gitter: np.where((n[..., 1] > 0.4) & (g(p) < 0.31), -2.8, 0.7)))
    o = y + 1.45
    sz(huckelig(weich(0.5, ei((8.0, o + 0.05, 7.6), (2.4, 0.4, 2.1)), kapsel((9.4, o, 8.8), (11.0, o - 0.3, 10.4), 0.6, 0.5), kapsel((6.8, o, 9.0), (5.8, o - 0.2, 10.6), 0.55, 0.45)), 0.04, 1), HONIG)
    rosette(sz, (8.0, o + 0.2, 7.4), 1.5, 1.6)
    for x, z in ((13.2, 11.0), (2.8, 11.0), (8.0, 13.4)):
        beere(sz, (x, y, z), 0.72, PREISEL)
    return sz


@speise("krapfen", "teller")
def _():
    sz = Szene()
    y = holzteller(sz, 6.8)
    s = stoff("#b8702a", dunkel=0.15, hell=0.97, glanz=0.4, korn=0.4, kuehl=10)
    for i, (x, z, h) in enumerate(((5.2, 6.6, 0), (10.6, 6.4, 0), (8.0, 10.8, 0), (8.0, 7.8, 2.9))):
        m = (x, y + 1.7 + h, z)
        streif_ = lambda p, n, yy=m[1]: np.abs(p[..., 1] - yy) < 0.36
        zucker = lambda p, n, yy=m[1]: (p[..., 1] > yy + 0.6) & (rauschen(p, 0.6, 9) > 0.56)
        sz(ei(m, (2.6, 1.7, 2.6)), s.mit(flecken=((zucker, ZUCKER), (streif_, stoff("#eccb8a", dunkel=0.3, hell=1.0)))))
        sz(kugel((x + 0.3, m[1] + 0.2, z + 2.45), 0.55), PREISEL, wichtig=1.6)
    return sz


@speise("baked_apple", "schuessel")
def _():
    sz = Szene()
    y, r = schuessel(sz, 5.4, 2.8, TON, GLASUR, GLASUR)
    sz(huckelig(walze((8, y - 0.4, 8), r, 0.45, 0.1), 0.05, 1), stoff("#f3d78a", dunkel=0.32, hell=1.0, glanz=0.6), kontur=False)
    a = stoff("#b8402a", dunkel=0.14, hell=0.97, glanz=0.9, kuehl=355, muster=lambda p, n: (rauschen(p * _v((1, 0.4, 1)), 1.0, 5) - 0.5) * 3.0)
    f = lambda p: ei((8, y + 2.0, 8), (3.7, 3.1, 3.7))(p) - np.cos(np.arctan2(p[..., 2] - 8, p[..., 0] - 8) * 5) * 0.14
    mulde = walze((8, y + 5.0, 8), 1.7, 1.6, 0.3)
    sz(ohne(f, mulde), a.mit(flecken=((lambda p, n: mulde(p) < 0.3, stoff("#e8c678", dunkel=0.28, hell=1.0)),)))
    sz(huckelig(ei((8, y + 4.4, 8), (1.75, 1.1, 1.75)), 0.24, 0.5), stoff("#8a5228", dunkel=0.14, hell=0.94, glanz=0.5, korn=1.4, zelle=0.5))
    sz(weich(0.4, ei((8, y + 5.2, 8), (1.2, 0.32, 1.2)), kapsel((8.9, y + 4.9, 9.0), (10.2, y + 2.6, 10.9), 0.45, 0.4), kapsel((7.2, y + 4.9, 9.2), (6.2, y + 3.2, 11.0), 0.42, 0.36)), HONIG)
    mandel(sz, (7.6, y + 5.5, 8.4), 30, 0.8)
    mandel(sz, (8.6, y + 5.5, 7.6), 120, 0.8)
    return sz


@speise("candied_fruit", "teller")
def _():
    sz, rng = Szene(), random.Random(5)
    y = teller(sz, 6.6, 0.0, SILBER, None)
    farben_ = (stoff("#d8303c", dunkel=0.18, hell=1.0, glanz=1.0, kuehl=350), stoff("#f0a02a", dunkel=0.22, hell=1.0, glanz=1.0, kuehl=15), stoff("#6fb23c", dunkel=0.2, hell=1.0, glanz=1.0, kuehl=140), stoff("#7c3c9a", dunkel=0.15, hell=1.0, glanz=1.0, kuehl=290), stoff("#f2d23e", dunkel=0.28, hell=1.0, glanz=1.0, kuehl=40))
    punkt = lambda s: s.mit(flecken=((lambda p, n: rauschen(p, 0.42, 8) > 0.78, ZUCKER),))
    for i, (x, z, h) in enumerate(((4.8, 6.6, 0), (8.0, 5.2, 0), (11.2, 6.8, 0), (4.8, 10.0, 0), (8.2, 11.0, 0), (11.4, 10.0, 0), (6.6, 8.0, 1.6), (9.8, 8.2, 1.6), (8.2, 7.4, 3.0))):
        s = punkt(farben_[i % 5])
        if i % 3 == 1:
            sz(gedreht(schnitt(ei((x, y + 1.2 + h, z), (1.9, 1.5, 0.95)), halbraum((x, y + 1.7 + h, z), (0, 1, 0.2))), (x, y + h, z), y=i * 50), s)
        elif i % 3 == 2:
            sz(ei((x, y + 1.25 + h, z), (1.4, 1.2, 1.4)), s)
        else:
            sz(gedreht(kasten((x, y + 1.1 + h, z), (1.3, 1.0, 1.1), 0.5), (x, y + h, z), y=i * 40), s)
    return sz


@speise("almond_tart", "teller", stufen=4)
def _():
    sz = Szene()
    y = tortenplatte(sz, 6.6, 1.8, SILBER, None)
    fl = stoff("#e6b45a", dunkel=0.24, hell=1.0, glanz=0.7, korn=0.6, zelle=1.0, kuehl=20)
    st_ = kuchen(sz, y, 5.9, 2.8, KRUSTE, MANDELGUSS, decke=fl, wand=0.6)
    sz(ohne(gewellt(ring((8, y + 2.8, 8), 5.55, 0.66), (8, 0, 8), 0.22, 20), st_), KRUSTE.mit(hell=0.4))
    for ring_, n in ((4.0, 12), (2.4, 7)):
        for i in range(n):
            a = 360 / n * i + 6
            w = math.radians(a)
            x, z = 8 + math.cos(w) * ring_, 8 + math.sin(w) * ring_
            if float(st_(np.array([[x, y + 1, z]], np.float32))[0]) > 0.7:
                mandel(sz, (x, y + 3.05, z), a, 0.95, MANDELGUSS.mit(hell=0.4))
    beere(sz, (7.0, y + 2.6, 7.0), 0.7, KIRSCHE)
    return sz


@speise("aspic", "teller", stufen=2)
def _():
    sz, rng = Szene(), random.Random(5)
    y = holzteller(sz, 6.9)
    m = (8, y + 2.2, 7.8)
    gelee = stoff("#d99a3c", dunkel=0.2, hell=1.0, glanz=1.0, kuehl=10)
    f = gedreht(kasten(m, (4.7, 2.2, 3.2), 0.6), m, y=16)
    fl = []
    ei_ = _v((7.6, y + 4.3, 7.6))
    fl.append((lambda p, n: np.linalg.norm(p - ei_, axis=-1) < 0.85, stoff("#f6b42c", dunkel=0.3, hell=1.0, glanz=0.5)))
    fl.append((lambda p, n: np.linalg.norm(p - ei_, axis=-1) < 1.55, SAHNE.mit(glanz=0.5)))
    for i in range(34):
        x, z = 3.4 + rng.random() * 9.2, 4.4 + rng.random() * 7.0
        h = y + rng.random() * 4.6
        g = 0.75 + rng.random() * 0.45
        s = (stoff("#c0605c", dunkel=0.18, hell=0.97, glanz=0.5), stoff("#e8b8a8", dunkel=0.28, hell=1.0, glanz=0.4), KAROTTE.mit(glanz=0.5), stoff("#a84a48", dunkel=0.15, hell=0.95, glanz=0.5), GURKE.mit(glanz=0.5))[i % 5]
        fl.append((lambda p, n, c=_v((x, h, z)), g=g: np.abs(p - c).max(axis=-1) < g, s))
    sz(f, gelee.mit(flecken=tuple(fl)))
    blatt(sz, (12.6, y + 0.4, 11.0), 2.6, 1.2, dreh=20)
    for x, z in ((3.4, 11.6), (4.8, 12.2)):
        sz(gedreht(kapsel((x - 0.9, y + 0.5, z), (x + 0.9, y + 0.5, z), 0.5), (x, y, z), y=-30), GURKE)
    return sz


# ================================================================== Getränke

def _krug(name, inhalt, schaum=SCHAUM, extra=None, **k):
    @speise(name, "krug", neigung=24, drehung=-14)
    def f():
        sz = Szene()
        krug(sz, inhalt, schaum, **k)
        if extra:
            extra(sz)
        return sz
    return f


def _kelch(name, inhalt, extra=None, s=ZINN):
    @speise(name, "krug", neigung=30)
    def f():
        sz = Szene()
        kelch(sz, inhalt, s=s)
        if extra:
            extra(sz)
        return sz
    return f


_krug("strong_beer", stoff("#6a3216", dunkel=0.1, hell=0.95, glanz=0.8, kuehl=0), SCHAUM.mit(hell=-0.8), lambda s: aehre(s, (2.4, 0.4, 13.0), (0.6, 7.6, 11.6), koerner=5), s=HOLZ_DUNKEL)


def _kraeuter(s):
    for d, x in ((20, 2.6), (150, 3.8), (80, 3.0)):
        blatt(s, (x, 0.6 + (d % 3) * 0.3, 13.0), 2.8, 1.5, dreh=d, neig=14, s=MINZE)


_krug("herb_beer", stoff("#c0932e", dunkel=0.2, hell=1.0, glanz=0.8, kuehl=30), SCHAUM, _kraeuter)


def _apfelwinkel(s):
    aepfelchen(s, (2.4, 0, 12.6), 1.45, stoff("#b8c83e", dunkel=0.22, hell=1.0, glanz=0.8, kuehl=120))


def _birnwinkel(s):
    from speisen_welten import glimmbirne
    glimmbirne(s, (2.6, 0, 12.6), 1.4, s=stoff("#c9cf52", dunkel=0.24, hell=1.0, glanz=0.5, kuehl=90))


_krug("apple_must", stoff("#e8b03a", dunkel=0.24, hell=1.0, glanz=0.9, kuehl=20), None, _apfelwinkel)
_krug("pear_must", stoff("#e6d26a", dunkel=0.28, hell=1.0, glanz=0.9, kuehl=45), None, _birnwinkel)
_krug("berry_juice", stoff("#9c1c48", dunkel=0.12, hell=0.98, glanz=0.9, kuehl=335), None, lambda s: [beere(s, (x, 0, z), 0.95, c, krone=True) for x, z, c in ((1.8, 12.6, None), (3.6, 13.6, PREISEL), (3.4, 11.8, None))])
_krug("honey_milk", stoff("#f8edd2", dunkel=0.42, hell=1.0, glanz=0.5, kuehl=45), None, lambda s: s(gedreht(kasten((2.6, 1.3, 12.8), (1.6, 1.3, 0.8), 0.2), (2.6, 0, 12.8), y=24), HONIG.mit(hell=0.6, muster=lambda p, n: np.where(np.sin(p[..., 0] * 5.0) * np.sin(p[..., 1] * 5.0) > 0.3, -3.2, 0.6))), s=HOLZ_HELL)
_krug("buttermilk", stoff("#fbf7ea", dunkel=0.46, hell=1.0, glanz=0.4, kuehl=60, flecken=((lambda p, n: rauschen(p, 0.8, 4) > 0.72, BUTTER),)), None, lambda s: s(gedreht(kasten((2.6, 0.8, 12.8), (1.5, 0.8, 1.0), 0.2), (2.6, 0, 12.8), y=24), BUTTER), s=HOLZ_HELL)


def _wuerze(s):
    from speisen_welten import sternanis
    sternanis(s, (8.6, 9.95, 8.6), 1.5, 12)
    zitronenscheibe(s, (5.6, 10.6, 9.2), 1.7, 0.45, x=58, y=30, s=stoff("#ee8a2a", dunkel=0.24, hell=1.0, glanz=0.5, kuehl=15))
    s(gedreht(kapsel((9.8, 9.4, 7.0), (11.4, 14.4, 5.6), 0.42), (9.8, 9.4, 7.0)), stoff("#a45a2a", dunkel=0.16, hell=0.95, kuehl=10))


_kelch("spiced_wine", stoff("#8c1a2c", dunkel=0.11, hell=0.96, glanz=1.0, kuehl=345), _wuerze)


def _holunder(s):
    for x, z in ((12.0, 11.6), (13.2, 12.4), (12.6, 10.6), (13.8, 11.2), (11.6, 12.8)):
        beere(s, (x, 0, z), 0.62, stoff("#2c1a3c", dunkel=0.07, hell=0.85, glanz=0.9, kuehl=300))
    s(strang([(12.6, 1.4, 11.6), (13.0, 2.8, 11.2), (14.0, 3.8, 11.0)], 0.24), stoff("#8a2a4a", dunkel=0.15))


_kelch("elder_wine", stoff("#4a1c5a", dunkel=0.09, hell=0.94, glanz=1.0, kuehl=310), _holunder)


@speise("herb_tea", "krug", neigung=30)
def _():
    sz = Szene()
    s = stoff("#b9b24a", dunkel=0.22, hell=1.0, glanz=0.9, kuehl=100)
    y = tasse(sz, s, TON, GLASUR, r=4.3, h=5.6)
    blatt(sz, (7.0, y + 0.25, 8.4), 2.4, 1.3, dreh=20, neig=4, s=MINZE)
    blatt(sz, (9.2, y + 0.25, 7.4), 2.2, 1.2, dreh=140, neig=4, s=MINZE)
    bluete(sz, (12.0, 1.4, 11.2), 1.3, stoff("#fdf4fa", dunkel=0.5, hell=1.0, kuehl=310), dreh=10)
    return sz
