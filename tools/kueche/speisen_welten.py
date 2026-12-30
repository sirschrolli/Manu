"""Die Gerichte der anderen Welten: jedes auf dem Geschirr seiner Welt."""
from __future__ import annotations

import math
import random

import numpy as np

from speisen import *  # noqa: F401,F403
from speisen import _v
from speisen_oberwelt import BRATENSOSSE, GOLDBRAUN, HELL_FISCH, HONIG, MINZE, RAHMSUPPE, SCHWARZ, ZUCKER, garnitur, knoblauch, maki, mandel
from tafel import speise

# ------------------------------------------------------------------ Zutaten der Welten
LAVAFISCH = stoff("#d6482a", dunkel=0.15, hell=0.96, glanz=0.5, kuehl=350)
LAVABAUCH = stoff("#ffb24a", dunkel=0.32, hell=1.0, glanz=0.4, kuehl=15, eigen=0.4)
GLUTSCHOTE = stoff("#e2401e", dunkel=0.18, hell=0.98, glanz=0.9, kuehl=355)
KARMESIN = stoff("#a3283a", dunkel=0.13, hell=0.92, glanz=0.35, korn=0.6, kuehl=340)
WIRR = stoff("#1f9c8c", dunkel=0.14, hell=0.94, glanz=0.35, korn=0.6, kuehl=200)
FEIGE = stoff("#5e2a4c", dunkel=0.11, hell=0.84, glanz=0.4, kuehl=310)
FEIGE_INNEN = stoff("#f0643c", dunkel=0.24, hell=1.0, glanz=0.5, korn=1.4, zelle=0.42, kuehl=0)
LAUCH = stoff("#b7c4a0", dunkel=0.26, hell=1.0, glanz=0.3, kuehl=150)
WARZE = stoff("#8a1f2c", dunkel=0.11, hell=0.86, glanz=0.3, korn=1.2, zelle=0.6, kuehl=345)
CHORUS = stoff("#a06ab4", dunkel=0.2, hell=0.97, glanz=0.4, korn=0.5, kuehl=290)
CHORUS_INNEN = stoff("#e9d3ee", dunkel=0.36, hell=1.0, glanz=0.3, kuehl=300)
STERNFRUCHT = stoff("#f4d23e", dunkel=0.3, hell=1.0, glanz=0.6, kuehl=40)
SCHWEBE = stoff("#b9a4ea", dunkel=0.26, hell=1.0, glanz=0.7, kuehl=280)
LEERENFISCH = stoff("#3a3354", dunkel=0.09, hell=0.8, glanz=0.5, kuehl=285)
LEERENBAUCH = stoff("#c79ae0", dunkel=0.28, hell=1.0, glanz=0.4, kuehl=300)
ENDERPILZ = stoff("#2f8f86", dunkel=0.13, hell=0.94, glanz=0.4, korn=0.5, kuehl=210)
PERLZWIEBEL = stoff("#eeeaf4", dunkel=0.42, hell=1.0, glanz=0.8, kuehl=280, bunt_dunkel=1.8)
SCHATTENFISCH = stoff("#4d5a96", dunkel=0.13, hell=0.9, glanz=0.6, kuehl=275)
SCHATTENBAUCH = stoff("#b9c4ea", dunkel=0.3, hell=1.0, glanz=0.5, kuehl=275)
SEELE = stoff("#5fdce0", dunkel=0.26, hell=1.0, glanz=0.8, kuehl=230, eigen=0.35)
KNOLLE = stoff("#8a6ab0", dunkel=0.17, hell=0.95, glanz=0.3, korn=0.5, kuehl=285)
MONDKUERBIS = stoff("#a9bde6", dunkel=0.26, hell=1.0, glanz=0.4, kuehl=265)
MONDFLEISCH = stoff("#eef2ff", dunkel=0.42, hell=1.0, glanz=0.3, kuehl=265, bunt_dunkel=2.0)
PFLAUME = stoff("#4a2f7e", dunkel=0.1, hell=0.86, glanz=0.8, kuehl=285)
DAEMMERBROT = stoff("#6d5a86", dunkel=0.13, hell=0.88, korn=0.8, zelle=0.9, kuehl=280)
DAEMMERKRUME = stoff("#c6b8dc", dunkel=0.3, hell=1.0, korn=0.6, zelle=0.5, kuehl=285)
FEENFISCH = stoff("#ee8fbe", dunkel=0.26, hell=1.0, glanz=0.6, kuehl=325)
FEENBAUCH = stoff("#fde7f1", dunkel=0.44, hell=1.0, glanz=0.4, kuehl=320)
FEENBEERE = stoff("#e85aa6", dunkel=0.22, hell=1.0, glanz=0.9, kuehl=325, eigen=0.2)
BLUETE = stoff("#f6a8cf", dunkel=0.34, hell=1.0, kuehl=325)
BLUETE_W = stoff("#fdf4fa", dunkel=0.5, hell=1.0, kuehl=310)
BLUETE_B = stoff("#8fb6f2", dunkel=0.28, hell=1.0, kuehl=270)
ZUCKERPILZ = stoff("#ee6fae", dunkel=0.24, hell=1.0, glanz=0.5, kuehl=325)
URFISCH = stoff("#3aa7a4", dunkel=0.16, hell=0.96, glanz=0.6, kuehl=220)
URBAUCH = stoff("#f2ddb0", dunkel=0.34, hell=1.0, glanz=0.4, kuehl=50)
URFLEISCH = stoff("#7fd6da", dunkel=0.28, hell=1.0, glanz=0.6, kuehl=225)
KRABBE = stoff("#e2593a", dunkel=0.18, hell=0.97, glanz=0.6, kuehl=5)
KRABBENFLEISCH = stoff("#fbe6da", dunkel=0.42, hell=1.0, glanz=0.4, kuehl=10)
TANG = stoff("#3e7a3c", dunkel=0.13, hell=0.88, glanz=0.5, kuehl=170)
MEERSALAT = stoff("#66cf72", dunkel=0.24, hell=0.98, glanz=0.5, kuehl=170, warm=120)
PERLE = stoff("#f4eef2", dunkel=0.44, hell=1.0, glanz=1.0, kuehl=290, bunt_dunkel=2.0)
ABYSSFISCH = stoff("#5b2f74", dunkel=0.1, hell=0.88, glanz=0.6, kuehl=295)
ABYSSBAUCH = stoff("#d567b4", dunkel=0.24, hell=1.0, glanz=0.4, kuehl=310)
WIRRWURZ = stoff("#9a4c86", dunkel=0.15, hell=0.95, glanz=0.35, korn=0.5, kuehl=305)
GLIMMBIRNE = stoff("#f2cc3a", dunkel=0.3, hell=1.0, glanz=0.8, kuehl=35, eigen=0.25)
BOHNEN = (stoff("#c8385e", dunkel=0.17, glanz=0.7), stoff("#3d9ab8", dunkel=0.17, glanz=0.7), stoff("#e8b23a", dunkel=0.24, glanz=0.7), stoff("#7a4cc0", dunkel=0.16, glanz=0.7), stoff("#4fae5c", dunkel=0.2, glanz=0.7))


def sterne(farbe=stoff("#e8d8ff", dunkel=0.5, hell=1.0, eigen=0.7), schwelle=0.86, zelle=0.5, saat=23):
    """Funkelnde Punkte (Leere, Sternenpunsch)."""
    return (lambda p, n: rauschen(p, zelle, saat) > schwelle, farbe)


def chili(sz, m, l=3.0, dreh=0.0, s=GLUTSCHOTE):
    x, y, z = m
    f = strang([(x - l * 0.45, y + 0.6, z), (x - l * 0.1, y + 0.55, z + l * 0.1), (x + l * 0.25, y + 0.5, z + l * 0.06), (x + l * 0.55, y + 0.55, z - l * 0.16)], 0.62, 0.16)
    sz(gedreht(f, m, y=dreh), s, wichtig=1.3)
    sz(gedreht(vereint(kugel((x - l * 0.5, y + 0.6, z), 0.45), kapsel((x - l * 0.52, y + 0.65, z), (x - l * 0.85, y + 0.95, z - 0.1), 0.2)), m, y=dreh), KRAUT, wichtig=1.5)


def feige(sz, m, g=1.0, dreh=0.0):
    """Eine halbe Feuerfeige, das glühende Innere nach oben."""
    x, y, z = m
    zu = lambda p: (p - _v(m)) @ __import__("form")._dreh(0, dreh, 0)
    f = schnitt(weich(0.5, kugel((x, y + 1.0 * g, z), 1.25 * g), kapsel((x, y + 0.9 * g, z), (x, y + 0.9 * g, z - 1.7 * g), 0.7 * g, 0.25 * g)), halbraum((x, y + 1.0 * g, z), (0, 1, 0)))
    sz(gedreht(f, m, y=dreh), FEIGE.mit(flecken=((lambda p, n: (n[..., 1] > 0.6) & (np.hypot(zu(p)[..., 0], zu(p)[..., 2]) < 0.95 * g), FEIGE_INNEN), (lambda p, n: n[..., 1] > 0.6, stoff("#f3d9b8", dunkel=0.36, hell=1.0)))), wichtig=1.25)


def sternscheibe(sz, m, r=1.5, h=0.5, x=0.0, y=0.0, z=0.0, s=STERNFRUCHT):
    zu = lambda p: (p - _v(m)) @ __import__("form")._dreh(x, y, z)
    stern(sz, m, r, h, s.mit(flecken=((lambda p, n: (np.hypot(zu(p)[..., 0], zu(p)[..., 2]) < r * 0.22), s.mit(hell=2.6)),)), innen=0.52, x=x, y=y, z=z)


def lauchring(sz, m, r=0.75, x=0.0, z=0.0):
    zu = lambda p: (p - _v(m)) @ __import__("form")._dreh(x, 0, z)
    sz(gedreht(walze(m, r, 0.3, 0.1), m, x=x, z=z), LAUCH.mit(muster=lambda p, n: np.sin(np.hypot(zu(p)[..., 0], zu(p)[..., 2]) * 11) * 1.8), wichtig=1.4)


def bohne(sz, m, s, dreh=0.0, g=1.0):
    x, y, z = m
    sz(gedreht(strang([(x - 0.65 * g, y, z), (x, y + 0.05, z + 0.28 * g), (x + 0.65 * g, y, z)], 0.5 * g), m, y=dreh), s, wichtig=1.35)


def glimmbirne(sz, m, g=1.0, neig=0.0, dreh=0.0, s=GLIMMBIRNE):
    x, y, z = m
    sz(gedreht(weich(0.7 * g, kugel((x, y + 1.25 * g, z), 1.3 * g), kugel((x, y + 2.6 * g, z), 0.8 * g)), m, x=neig, y=dreh), s)
    sz(gedreht(strang([(x, y + 3.2 * g, z), (x + 0.2 * g, y + 4.0 * g, z)], 0.17 * g), m, x=neig, y=dreh), STIEL.mit(hell=-1.0), wichtig=1.5)


def knolle(sz, m, g=1.0, dreh=0.0, s=KNOLLE, halb=False):
    x, y, z = m
    f = huckelig(ei((x, y + 0.85 * g, z), (1.5 * g, 1.05 * g, 1.15 * g)), 0.14, 0.9, int(x * 7))
    if halb:
        f = schnitt(f, halbraum((x, y + 1.0 * g, z), (0, 1, 0)))
        sz(gedreht(f, m, y=dreh), s.mit(hell=-1.0, flecken=((lambda p, n: n[..., 1] > 0.6, DAEMMERKRUME.mit(korn=0.3)),)))
    else:
        sz(gedreht(f, m, y=dreh), s)


# ================================================================== Nether

@speise("ember_fish_stew", "schuessel")
def _():
    sz, rng = Szene(), random.Random(3)
    y, r = topf(sz, 5.6, 4.4, NETHERZIEGEL, None, GOLD)
    fluessig(sz, y, r, stoff("#d8401c", dunkel=0.18, hell=0.98, glanz=0.7, korn=0.6, zelle=1.2, kuehl=355, eigen=0.2))
    fisch(sz, (7.4, y - 0.35, 6.4), 7.0, LAVAFISCH, LAVABAUCH, dreh=10, neig=-6)
    chili(sz, (9.6, y - 0.2, 10.0), 3.2, dreh=-24)
    for x, z in ((5.2, 9.8), (7.2, 11.2), (11.8, 7.8)):
        tomatenstueck(sz, (x, y + 0.1, z), 0.8, dreh=x * 50)
    garnitur(sz, rng, 6, r - 1, y + 0.4, abstand=1.6)
    return sz


@speise("grilled_lava_fish", "teller", neigung=50)
def _():
    sz = Szene()
    y = platte(sz, 7.3, 5.4, NETHERZIEGEL, GOLD)
    fisch(sz, (8.2, y + 0.1, 7.4), 12.6, LAVAFISCH, LAVABAUCH, dreh=-8, marken=True, hoch=1.15)
    chili(sz, (5.0, y, 11.2), 2.8, dreh=10)
    chili(sz, (9.4, y, 11.7), 2.6, dreh=-14)
    zitronenscheibe(sz, (12.4, y + 0.7, 10.6), 1.3, x=16, z=8)
    return sz


@speise("nether_fungus_pan", "pfanne", neigung=44)
def _():
    sz = Szene()
    y = pfanne(sz, r=5.7, s=GUSS, griff=NETHERZIEGEL)
    for i, (x, z, s) in enumerate(((5.4, 6.2, KARMESIN), (9.8, 5.8, WIRR), (11.0, 9.4, KARMESIN), (7.4, 10.6, WIRR), (4.8, 9.6, WIRR), (8.2, 8.0, KARMESIN))):
        pilzscheibe(sz, (x, y + 0.2 + (0.7 if i == 5 else 0), z), 1.25, dreh=i * 57, s=s)
    for x, z, d in ((7.6, 5.0, 20), (10.4, 11.2, -30), (6.2, 8.0, 80)):
        speck(sz, (x, y + 0.6, z), 3.2, 1.2, dreh=d)
    sz(kugel((9.3, y + 1.1, 7.2), 0.4), GLUT, wichtig=2)
    return sz


@speise("ember_bread", "laib")
def _():
    sz = Szene()
    glut = lambda p, n: (np.abs(rauschen(p, 1.6, 5) - 0.5) < 0.055)
    laib(sz, (8, 0, 8), 6.0, 5.0, 4.4, KRUSTE.mit(leiter=stoff("#5a3226", dunkel=0.09, hell=0.8, kuehl=355).leiter, flecken=((glut, GLUT),)), schnitte=3, mehl=False)
    x = sz.teile[0]
    x.stoff = x.stoff.mit(flecken=((x.stoff.flecken[-1][0], GLUT.mit(hell=0.6)), (glut, GLUT)))
    return sz


@speise("fire_fish_tartare", "teller")
def _():
    sz, rng = Szene(), random.Random(2)
    y = tell(sz, "nether", 6.6)
    tatar = LAVAFISCH.mit(korn=2.4, zelle=0.5, glanz=0.7)
    sz(huckelig(walze((8, y + 1.35, 7.8), 3.1, 1.35, 0.4), 0.18, 0.6), tatar)
    sz(kugel((8, y + 3.0, 7.8), 0.95), stoff("#f8a91e", dunkel=0.32, hell=1.0, glanz=1.0, kuehl=20), wichtig=1.3)
    for a in range(0, 360, 60):
        w = math.radians(a + 15)
        sz(ring((8 + math.cos(w) * 4.3, y + 0.35, 7.8 + math.sin(w) * 4.3), 0.55, 0.2), ZWIEBEL_ROT, wichtig=1.3)
    chili(sz, (11.6, y, 10.6), 2.4, dreh=-40)
    blatt(sz, (6.4, y + 2.9, 9.2), 1.8, 1.0, dreh=50, neig=20)
    return sz


@speise("hoglin_roast_figs", "teller", stufen=2)
def _():
    sz = Szene()
    y = platte(sz, 7.6, 5.6, NETHERZIEGEL, GOLD)
    s = BRATEN.mit(leiter=stoff("#8c3e22", dunkel=0.12, hell=0.88, kuehl=355).leiter, muster=lambda p, n: (rauschen(p, 1.3, 4) - 0.5) * 2.4 + np.clip((p[..., 1] - 2) * 0.5, -1, 1.6))
    sz(gedreht(weich(1.0, ei((8.6, y + 2.3, 7.2), (4.0, 2.5, 2.7)), kapsel((5.2, y + 2.3, 7.4), (3.4, y + 2.8, 7.6), 1.4, 0.75)), (8, y, 7), y=-14), s)
    sz(gedreht(vereint(kapsel((3.4, y + 2.8, 7.6), (1.7, y + 3.3, 7.8), 0.5), kugel((1.5, y + 3.7, 7.5), 0.68), kugel((1.35, y + 3.0, 8.1), 0.68)), (8, y, 7), y=-14), KNOCHEN)
    for x, z, d in ((4.6, 11.4, 20), (7.8, 12.0, 170), (11.0, 11.4, 60), (13.4, 9.0, -30)):
        feige(sz, (x, y, z), 0.95, d)
    sz(huckelig(ei((9.0, y + 0.1, 10.4), (3.6, 0.35, 1.1)), 0.06, 1), BRATENSOSSE.mit(hell=0.6))
    return sz


@speise("ash_leek_soup", "schuessel")
def _():
    sz, rng = Szene(), random.Random(6)
    y, r = napf(sz, "nether")
    fluessig(sz, y, r, stoff("#a9b28a", dunkel=0.24, hell=1.0, glanz=0.6, kuehl=130, korn=0.4, zelle=1.4))
    for i, (x, z) in enumerate(((5.4, 6.4), (8.6, 5.0), (11.0, 7.2), (6.4, 9.6), (9.4, 9.8), (7.9, 7.6))):
        lauchring(sz, (x, y + 0.2, z), 0.95, x=rng.random() * 20 - 10, z=rng.random() * 20 - 10)
    sz(ei((8.8, y + 0.15, 11.4), (1.1, 0.35, 0.7)), SAHNE)
    for x, z in verteilt(rng, 8, 3.8, 1.2):
        sz(kugel((x, y + 0.35, z), 0.24), SCHWARZ, wichtig=2.2, kontur=False)
    for d in (-1, 1):
        sz(gedreht(kasten((12.2, y + 1.2, 5.6 + d * 0.7), (0.34, 2.4, 0.42), 0.12), (12.2, y, 5.6), z=-26, x=d * 6), LAUCH.mit(hell=-1.0, muster=lambda p, n: (p[..., 1] - y) * 0.5))
    return sz


@speise("inferno_skewer", "spiess", neigung=48)
def _():
    sz = Szene()
    fl = lambda s, m, w: s(gedreht(kasten(m, (0.95, 1.05, 1.05), 0.4), m, y=-w), FLEISCH.mit(muster=lambda p, n: np.where(np.abs(((p[..., 0] - p[..., 2]) / 1.3 + 30) % 1.0 - 0.5) < 0.13, -3, 0.6)))
    k = lambda s, m, w: s(gedreht(schnitt(ei((m[0], m[1] - 0.2, m[2]), (1.2, 1.3, 1.2)), kasten(m, (0.7, 3, 3))), m, y=-w), KARMESIN)
    wi = lambda s, m, w: s(gedreht(schnitt(ei((m[0], m[1] - 0.2, m[2]), (1.2, 1.3, 1.2)), kasten(m, (0.7, 3, 3))), m, y=-w), WIRR)
    ch = lambda s, m, w: chili(s, (m[0], m[1] - 0.6, m[2]), 2.4, dreh=-w + 80)
    spiess(sz, (1.2, 1.4, 14.0), (14.8, 1.4, 1.6), [fl, k, fl, ch, fl, wi, fl])
    return sz


@speise("nether_wart_risotto", "schuessel")
def _():
    sz, rng = Szene(), random.Random(8)
    y, r = napf(sz, "nether", 6.0, 3.6)
    sz(huckelig(ei((8, y - 0.5, 8), (r, 1.9, r)), 0.2, 0.55), REIS.mit(leiter=stoff("#c25a4a", dunkel=0.2, hell=0.98, kuehl=350).leiter, korn=1.9))
    for x, z in ((6.0, 6.6), (9.6, 6.2), (8.0, 9.4), (10.8, 9.2), (5.4, 9.6)):
        h = oben(sz, x, z) or y
        for k in range(4):
            a = k * 1.6 + x
            sz(kugel((x + math.cos(a) * 0.55, h + 0.25 + (0.4 if k == 3 else 0), z + math.sin(a) * 0.55), 0.55), WARZE, wichtig=1.2)
    for x, z, d in ((7.6, 7.6, 20), (9.2, 8.0, 100)):
        h = oben(sz, x, z) or y
        sz(gedreht(kasten((x, h + 0.2, z), (1.0, 0.1, 0.45), 0.08), (x, h, z), x=14, y=d), KAESE_HELL, wichtig=1.3)
    garnitur(sz, rng, 4, 3.5, y + 1.2, abstand=2.0)
    return sz


@speise("fire_fig_tart", "teller", stufen=4)
def _():
    sz = Szene()
    y = rundbrett(sz, 6.9, 0.8, HOLZ_DUNKEL)
    creme = stoff("#f0b45c", dunkel=0.28, hell=1.0, glanz=0.5, kuehl=20)
    st_ = kuchen(sz, y, 6.0, 2.0, KRUSTE.mit(hell=-0.4), creme, decke=creme, wand=0.7)
    sz(ohne(gewellt(ring((8, y + 2.0, 8), 5.6, 0.62), (8, 0, 8), 0.2, 18), st_), KRUSTE.mit(hell=0.2))
    for ring_, n in ((3.9, 7), (1.5, 3)):
        for i in range(n):
            a = math.radians(i * 360 / n + 96)
            x, z = 8 + math.cos(a) * ring_, 8 + math.sin(a) * ring_
            if float(st_(np.array([[x, y + 1, z]], np.float32))[0]) < 1.0:
                continue
            feige(sz, (x, y + 1.3, z), 0.98, -math.degrees(a) - 90)
    return sz


@speise("fig_punch", "flasche", neigung=18)
def _():
    sz = Szene()
    flasche(sz, stoff("#c02a34", dunkel=0.17, hell=0.98, glanz=0.7, kuehl=345), "krug", verschluss=GOLD)
    feige(sz, (11.8, 0.0, 12.2), 1.35, 30)
    feige(sz, (6.4, 2.6, 10.9), 0.8, 10)
    stern(sz, (8.9, 4.0, 11.6), 1.0, 0.35, stoff("#8a4a24", dunkel=0.14), zacken=8, x=70)
    return sz


@speise("blaze_caramels", "teller")
def _():
    sz = Szene()
    y = tell(sz, "nether", 6.4)
    kar = stoff("#d8841c", dunkel=0.2, hell=1.0, glanz=1.0, kuehl=10, flecken=((lambda p, n: np.abs(rauschen(p, 1.1, 8) - 0.5) < 0.05, GLUT.mit(hell=1.0)),))
    for i, (x, z, h) in enumerate(((5.4, 6.6, 0), (9.0, 5.8, 0), (11.4, 8.6, 0), (4.8, 10.0, 0), (8.2, 9.6, 0), (7.4, 7.6, 1.9), (9.4, 8.4, 1.9))):
        wuerfel(sz, (x, y + 0.95 + h, z), 1.15, kar, dreh=i * 27, rund=0.35, flach=0.82)
    return sz


# ================================================================== End und Leere

@speise("star_sushi", "brett")
def _():
    sz = Szene()
    y = brett(sz, 7.0, 4.8, 0.9, PURPUR, rund=0.4)
    for i, (x, z) in enumerate(((3.6, 6.0), (6.8, 5.6), (4.2, 10.2), (7.4, 10.6))):
        m = (x, y, z)
        sz(walze((x, y + 0.9, z), 1.5, 0.9, 0.12), NORI.mit(leiter=LEERENFISCH.leiter, flecken=(sterne(),)))
        sz(huckelig(walze((x, y + 0.95, z), 1.22, 0.97, 0.05), 0.07, 0.5), REIS, kontur=False)
        stern(sz, (x, y + 1.85, z), 0.85, 0.3, STERNFRUCHT, dreh=-90 + i * 20)
    for x, z in ((10.6, 6.2), (11.4, 10.0)):
        sz(gedreht(weich(0.4, kasten((x, y + 0.75, z), (1.95, 0.72, 1.05), 0.6)), (x, y, z), y=20), REIS)
        sz(gedreht(weich(0.3, ei((x, y + 1.6, z), (2.3, 0.5, 1.25)), kasten((x, y + 1.35, z), (2.1, 0.28, 1.2), 0.25)), (x, y, z), y=20), LEERENFISCH.mit(flecken=(sterne(),), hell=0.8))
    return sz


def auflauf_voll(sz, welt_stoff, decke, h=1.0):
    y, bx, bz = auflauf(sz, 6.6, 4.7, 3.2, welt_stoff, CREME)
    sz(huckelig(kasten((8, y - 0.6, 8), (bx, 0.6 + h, bz), 0.7), 0.16, 1.0), decke, kontur=False)
    return y + h, bx, bz


@speise("chorus_gratin", "teller")
def _():
    sz, rng = Szene(), random.Random(4)
    y, bx, bz = auflauf_voll(sz, PURPUR, KAESE_HELL.mit(flecken=((lambda p, n: rauschen(p, 0.9, 40) > 0.72, KAESE.mit(hell=-2.4)),)), 0.5)
    for i, (x, z) in enumerate(((4.4, 6.4), (7.6, 5.8), (10.8, 6.6), (5.6, 9.6), (9.0, 9.4), (12.0, 9.6))):
        scheibe(sz, (x, y + 0.1, z), 1.3, 0.55, CHORUS.mit(flecken=((lambda p, n, a=x, b=z: (np.hypot(p[..., 0] - a, p[..., 2] - b) < 0.85) & (n[..., 1] > 0.5), CHORUS_INNEN),)), x=rng.random() * 20 - 10, z=rng.random() * 20 - 10)
    garnitur(sz, rng, 6, 4.0, y, abstand=1.8)
    return sz


@speise("float_berry_compote", "schuessel")
def _():
    sz, rng = Szene(), random.Random(13)
    y, r = napf(sz, "end")
    fluessig(sz, y, r, SCHWEBE.mit(hell=-0.6))
    for x, z in verteilt(rng, 10, 3.6, 1.7):
        beere(sz, (x, y - 0.2, z), 0.85, SCHWEBE)
    # zwei schweben
    beere(sz, (6.6, y + 2.0, 6.6), 0.8, SCHWEBE.mit(hell=0.8))
    beere(sz, (9.8, y + 2.9, 7.4), 0.62, SCHWEBE.mit(hell=0.8))
    sz(ei((8.4, y + 0.4, 9.4), (1.5, 0.55, 1.2)), SAHNE)
    blatt(sz, (8.4, y + 1.1, 9.4), 1.8, 1.0, dreh=20, neig=14, s=MINZE)
    return sz


@speise("starfruit_salad", "schuessel")
def _():
    sz, rng = Szene(), random.Random(5)
    y, r = napf(sz, "end")
    sz(ei((8, y - 0.4, 8), (r, 1.2, r)), CHORUS_INNEN.mit(hell=-0.8, korn=0.8), kontur=False)
    for i, (x, z, h, nx, nz) in enumerate(((5.4, 6.6, 0.7, 24, 10), (9.0, 5.4, 0.7, 30, -8), (11.2, 8.4, 0.6, 10, -24), (6.4, 10.2, 0.8, -14, 16), (9.6, 10.4, 0.8, -16, -10), (8.0, 7.8, 1.5, 10, 0))):
        sternscheibe(sz, (x, y + h, z), 1.75, 0.55, x=nx, y=i * 31, z=nz)
    for x, z in ((7.0, 5.0), (4.4, 8.8), (11.4, 10.4), (8.2, 11.6)):
        beere(sz, (x, y + 0.3, z), 0.7, SCHWEBE)
    blatt(sz, (8.6, y + 2.3, 7.6), 1.9, 1.1, dreh=70, neig=20, s=MINZE)
    return sz


@speise("void_fish_pan", "pfanne", neigung=44)
def _():
    sz, rng = Szene(), random.Random(5)
    y = pfanne(sz, r=5.8, s=PURPUR.mit(hell=-1.4), griff=ENDSTEIN)
    sz(walze((8, y + 0.1, 8), 4.4, 0.25), stoff("#d9b8ee", dunkel=0.3, hell=1.0, glanz=0.7))
    fisch(sz, (8.0, y + 0.2, 7.0), 9.6, LEERENFISCH.mit(flecken=(sterne(),)), LEERENBAUCH, dreh=8, hoch=1.1)
    for x, z in ((5.0, 10.6), (7.6, 11.4), (10.4, 10.4), (11.8, 7.9)):
        beere(sz, (x, y + 0.1, z), 0.85, PERLZWIEBEL)
    garnitur(sz, rng, 5, 3.6, y + 1, abstand=1.9)
    return sz


@speise("ender_shroom_soup", "schuessel")
def _():
    sz, rng = Szene(), random.Random(9)
    y, r = napf(sz, "end")
    fluessig(sz, y, r, stoff("#5fa89c", dunkel=0.18, hell=0.98, glanz=0.6, korn=0.5, zelle=1.3, kuehl=210))
    pilz(sz, (6.2, y - 0.6, 6.6), 1.15, ENDERPILZ, punkte=SEELE, neig=-14)
    pilz(sz, (9.8, y - 0.7, 6.0), 0.9, ENDERPILZ, punkte=SEELE, neig=10, dreh=60)
    for i, (x, z) in enumerate(((10.6, 9.4), (7.2, 10.6), (4.8, 9.4))):
        pilzscheibe(sz, (x, y + 0.05, z), 1.0, dreh=i * 80, s=ENDERPILZ.mit(hell=1.2))
    garnitur(sz, rng, 6, r - 1, y + 0.4, s=SEELE, abstand=1.6)
    return sz


@speise("pearl_onion_stew", "schuessel")
def _():
    sz, rng = Szene(), random.Random(9)
    y, r = topf(sz, 5.6, 4.2, PURPUR, None, ENDSTEIN)
    fluessig(sz, y, r, BRATENSOSSE.mit(hell=0.5))
    for x, z in verteilt(rng, 9, 3.7, 1.75):
        beere(sz, (x, y - 0.35, z), 0.88, PERLZWIEBEL)
    for x, z in verteilt(rng, 5, 3.6, 2.2):
        wuerfel(sz, (x, y + 0.1, z), 0.85, FLEISCH, dreh=rng.random() * 90, neig=12, rund=0.35)
    garnitur(sz, rng, 7, r - 1, y + 0.6, abstand=1.5)
    return sz


@speise("glazed_pearl_onions", "pfanne")
def _():
    sz, rng = Szene(), random.Random(2)
    y = pfanne(sz, r=5.4, s=KUPFER, griff=PURPUR.mit(hell=-1))
    glas_ = PERLZWIEBEL.mit(leiter=stoff("#ecc98a", dunkel=0.26, hell=1.0, kuehl=20).leiter, glanz=1.0)
    for i, (x, z) in enumerate(verteilt(rng, 14, 3.9, 1.65)):
        beere(sz, (x, y, z), 0.95, glas_.mit(hell=rng.choice((-0.6, 0, 0.6))))
    for x, z in ((7.2, 7.4), (9.0, 8.6), (8.0, 6.0)):
        beere(sz, (x, y + 1.35, z), 0.92, glas_)
    garnitur(sz, rng, 7, 3.8, y + 1.4, abstand=1.5)
    return sz


@speise("star_anise_chicken", "teller", stufen=2)
def _():
    sz = Szene()
    y = platte(sz, 7.4, 5.4, ENDSTEIN, PURPUR)
    haehnchen(sz, (8.2, y + 0.1, 7.2), stoff("#a04c2a", dunkel=0.13, hell=0.92, glanz=0.9, korn=0.5, zelle=1.6, kuehl=350), g=0.92)
    anis = stoff("#7a3c1e", dunkel=0.11, hell=0.84, glanz=0.4, kuehl=5)
    for x, z, d in ((4.0, 10.8, 0), (7.2, 11.8, 20), (10.6, 11.6, 40), (13.2, 9.4, 10)):
        sternanis(sz, (x, y + 0.45, z), 1.35, d)
    for x, z in ((5.6, 11.6), (9.0, 12.2), (12.2, 10.8)):
        beere(sz, (x, y, z), 0.7, SCHWEBE)
    return sz


def sternanis(sz, m, r=1.35, dreh=0.0, x=0.0):
    s = stoff("#8a4824", dunkel=0.13, hell=0.9, glanz=0.4, kuehl=5)
    a, y, b = m
    for i in range(8):
        w = math.radians(dreh + i * 45)
        sz(gedreht(ei((a + math.cos(w) * r * 0.6, y, b + math.sin(w) * r * 0.6), (r * 0.42, 0.3, r * 0.2)), (a + math.cos(w) * r * 0.6, y, b + math.sin(w) * r * 0.6), y=-math.degrees(w)), s, wichtig=1.4)
        sz(kugel((a + math.cos(w) * r * 0.62, y + 0.3, b + math.sin(w) * r * 0.62), 0.18), GOLD, wichtig=1.8, kontur=False)


@speise("void_fish_curry", "schuessel")
def _():
    sz, rng = Szene(), random.Random(19)
    y, r = napf(sz, "end", 6.0, 3.8)
    fluessig(sz, y, r, stoff("#e29a2c", dunkel=0.22, hell=1.0, glanz=0.7, korn=0.6, zelle=1.2, kuehl=15))
    sz(huckelig(ei((5.6, y + 0.1, 7.0), (2.5, 1.5, 2.6)), 0.2, 0.55), REIS)
    for x, z, d in ((9.4, 6.0, 20), (11.0, 8.8, 80), (8.2, 10.4, -20)):
        filet(sz, (x, y - 0.15, z), 2.8, 1.7, 1.2, LEERENBAUCH, haut=LEERENFISCH, dreh=d)
    for x, z in ((8.2, 7.6), (10.0, 11.0), (6.2, 10.8)):
        chili(sz, (x, y - 0.2, z), 1.7, dreh=x * 33)
    blatt(sz, (9.4, y + 1.1, 7.8), 1.9, 1.1, dreh=30, neig=10)
    blatt(sz, (5.8, y + 1.7, 7.0), 1.6, 0.9, dreh=120, neig=10)
    return sz


@speise("star_anise_cookies", "teller")
def _():
    sz = Szene()
    y = tell(sz, "end", 6.6)
    teig = stoff("#dba552", dunkel=0.24, hell=0.99, korn=0.5, zelle=0.8, kuehl=20)
    for i, (x, z, h) in enumerate(((5.0, 6.4, 0), (10.0, 5.6, 0), (11.4, 9.8, 0), (6.4, 10.6, 0), (8.0, 7.8, 0.95))):
        stern(sz, (x, y + 0.45 + h, z), 2.4, 0.85, teig, innen=0.55, dreh=-90 + i * 17, wichtig=1.0)
        sternanis(sz, (x, y + 1.0 + h, z), 0.9, i * 11)
    return sz


@speise("chorus_lemonade", "flasche", neigung=18)
def _():
    sz = Szene()
    flasche(sz, stoff("#c98ae0", dunkel=0.26, hell=1.0, glanz=0.7, kuehl=290), "schlank", h=12.0)
    for x, h, d in ((7.0, 3.0, 0), (9.0, 5.4, 40)):
        scheibe(sz, (x, h, 10.4), 0.95, 0.4, CHORUS_INNEN, x=80, y=d)
    chorusfrucht(sz, (12.0, 0, 11.2), 1.25)
    for h, x in ((1.8, 9.0), (4.4, 7.2), (6.2, 8.4)):
        sz(kugel((x, h, 10.6), 0.24), SAHNE, wichtig=2.0)
    return sz


def chorusfrucht(sz, m, g=1.0, s=CHORUS):
    x, y, z = m
    sz(huckelig(kugel((x, y + 1.35 * g, z), 1.35 * g), 0.12, 0.8, 4), s.mit(flecken=((lambda p, n: rauschen(p, 0.8 * g, 9) > 0.68, s.mit(hell=2.0)),)))
    for i in range(4):
        a = i * 1.57 + 0.5
        sz(kapsel((x, y + 2.4 * g, z), (x + math.cos(a) * 0.95 * g, y + 2.95 * g, z + math.sin(a) * 0.95 * g), 0.34 * g, 0.18 * g), CHORUS_INNEN.mit(hell=-0.6), wichtig=1.3)


@speise("star_punch", "flasche", neigung=18)
def _():
    sz = Szene()
    flasche(sz, stoff("#2f3c9e", dunkel=0.12, hell=0.96, glanz=0.6, kuehl=280, flecken=(sterne(stoff("#ffe98a", dunkel=0.5, hell=1.0, eigen=0.8), 0.84, 0.55),)), "bauch", verschluss=GOLD)
    stern(sz, (7.0, 2.8, 12.2), 1.35, 0.5, STERNFRUCHT, x=76)
    stern(sz, (10.0, 4.4, 11.8), 0.95, 0.4, STERNFRUCHT, x=76, z=20)
    stern(sz, (12.6, 0.4, 12.0), 1.5, 0.6, STERNFRUCHT)
    return sz


# ================================================================== Schattenwelt

@speise("shadow_fish_stew", "schuessel")
def _():
    sz, rng = Szene(), random.Random(3)
    y, r = napf(sz, "schatten")
    fluessig(sz, y, r, stoff("#5a4f9c", dunkel=0.14, hell=0.94, glanz=0.7, korn=0.5, zelle=1.3, kuehl=280))
    fisch(sz, (7.4, y - 0.35, 6.4), 7.0, SCHATTENFISCH, SCHATTENBAUCH, dreh=12, neig=-6)
    knolle(sz, (5.4, y - 0.4, 10.0), 0.85, 20)
    knolle(sz, (10.6, y - 0.4, 9.8), 0.85, -30)
    for x, z in ((8.0, 10.8), (8.6, 8.8), (11.8, 7.2)):
        beere(sz, (x, y - 0.1, z), 0.6, SEELE)
    return sz


@speise("soul_berry_pancakes", "teller")
def _():
    sz = Szene()
    y = tell(sz, "schatten", 6.7)
    for i in range(4):
        sz(walze((8 + (i % 2) * 0.35 - 0.15, y + 0.5 + i * 0.98, 8), 4.6 - i * 0.1, 0.46, 0.42), DAEMMERBROT.mit(muster=lambda p, n: np.where(n[..., 1] > 0.6, (rauschen(p, 1.6, 5) - 0.4) * 2.2, np.where(np.abs(n[..., 1]) < 0.55, 2.4, 0.0))))
    o = y + 3.95
    sz(huckelig(weich(0.7, ei((8, o + 0.1, 8), (3.3, 0.38, 3.1)), kapsel((10.4, o, 10.0), (11.6, o - 2.0, 11.0), 0.55, 0.5), kapsel((6.6, o, 10.8), (6.4, o - 2.6, 12.2), 0.55, 0.5)), 0.05, 1), SEELE.mit(hell=-0.8))
    for x, z, h in ((7.0, 7.2, 0), (9.2, 7.6, 0), (8.0, 9.2, 0), (8.1, 7.9, 1.2)):
        beere(sz, (x, o + 0.2 + h, z), 0.8, SEELE)
    for x, z in ((3.0, 10.6), (12.9, 10.8)):
        beere(sz, (x, y + 0.1, z), 0.72, SEELE)
    return sz


@speise("tuber_gratin", "teller")
def _():
    sz, rng = Szene(), random.Random(7)
    y, bx, bz = auflauf_voll(sz, NACHT, stoff("#e6d6b0", dunkel=0.3, hell=1.0, glanz=0.4, korn=0.7, zelle=1.0, kuehl=40), 0.3)
    for reihe, z in enumerate((5.4, 8.0, 10.6)):
        for i in range(6):
            x = 3.8 + i * 1.65
            zu = (x, y + 0.45, z)
            sz(gedreht(walze(zu, 1.35, 0.24, 0.1), zu, z=-52), KNOLLE.mit(flecken=((lambda p, n, m=_v(zu): np.linalg.norm(p - m, axis=-1) < 1.02, DAEMMERKRUME.mit(hell=0.4)),)))
    garnitur(sz, rng, 9, 4.8, y + 0.6, abstand=1.6)
    return sz


@speise("shadow_fish_carpaccio", "teller", neigung=50)
def _():
    sz, rng = Szene(), random.Random(4)
    y = tell(sz, "schatten", 7.0)
    duenn = stoff("#a9b6ee", dunkel=0.24, hell=1.0, glanz=0.6, kuehl=275)
    for i in range(9):
        a = math.radians(i * 40)
        m = (8 + math.cos(a) * 3.1, y + 0.3 + (i % 2) * 0.18, 8 + math.sin(a) * 3.1)
        sz(gedreht(ei(m, (1.9, 0.26, 1.35)), m, y=-i * 40, z=8), duenn.mit(muster=lambda p, n, aa=a: np.where(np.sin((p[..., 0] * math.sin(aa) - p[..., 2] * math.cos(aa)) * 4) > 0.6, 1.6, 0.0)))
    salatblatt(sz, (8, y + 0.8, 8), 1.7, saat=2, wellen=5, hoch=0.6, s=KRAUT.mit(hell=0.4))
    for x, z in ((5.6, 5.8), (10.6, 6.2), (8.4, 11.6), (5.2, 10.4), (11.2, 9.8)):
        beere(sz, (x, y + 0.4, z), 0.5, SEELE)
    zitronenscheibe(sz, (8.2, y + 1.5, 8.0), 1.1, x=14)
    return sz


@speise("moon_squash_soup", "schuessel")
def _():
    # serviert im ausgehöhlten Mondkürbis
    sz, rng = Szene(), random.Random(4)
    kuerbis(sz, (8, 0, 8), 5.9, 5.2, offen=True)
    y = 4.4
    sz(walze((8, y - 0.5, 8), 4.0, 0.5, 0.05), MONDFLEISCH.mit(leiter=stoff("#d5defa", dunkel=0.3, hell=1.0, kuehl=265).leiter, glanz=0.6, korn=0.4, zelle=1.3), kontur=False)
    sz(bogen((8, y + 0.05, 8), 1.9, 20, 330, 0.3, n=10), SAHNE, kontur=False)
    for x, z in ((6.6, 7.0), (9.4, 6.6), (8.6, 9.4), (6.4, 9.2)):
        sz(ei((x, y + 0.15, z), (0.6, 0.25, 0.34)), stoff("#e9f0ff", dunkel=0.42, glanz=0.4), wichtig=1.6)
    garnitur(sz, rng, 5, 2.8, y + 0.2, s=SEELE, abstand=1.5)
    return sz


def kuerbis(sz, m, r=5.6, h=5.0, offen=False, s=MONDKUERBIS, innen=MONDFLEISCH, rippen=9, stiel=True):
    x, y, z = m
    um = _v(m)
    grund = ei((x, y + h * 0.5, z), (r, h * 0.56, r))
    rip = lambda p: grund(p) - np.abs(np.cos(np.arctan2(p[..., 2] - z, p[..., 0] - x) * rippen / 2)) * 0.36 + 0.2
    m2 = lambda p, n: (np.abs(np.cos(np.arctan2(p[..., 2] - z, p[..., 0] - x) * rippen / 2)) - 0.62) * 3.2
    f = schnitt(rip, halbraum((x, y + 0.02, z), (0, -1, 0)))
    if offen:
        hohl = weich(0.6, walze((x, y + h + 0.4, z), r * 0.7, 2.4, 0.3), ei((x, y + h * 0.75, z), (r * 0.72, h * 0.42, r * 0.72)))
        f = ohne(schnitt(f, halbraum((x, y + h * 0.93, z), (0, 1, 0))), hohl)
        sz(f, s.mit(muster=m2, flecken=((lambda p, n: (hohl(p) < 0.3) | (p[..., 1] > y + h * 0.9), innen),)))
    else:
        sz(f, s.mit(muster=m2))
        if stiel:
            sz(strang([(x, y + h, z), (x + 0.3, y + h + 0.9, z), (x + 1.0, y + h + 1.5, z)], 0.6, 0.42), STIEL)


@speise("stuffed_moon_squash", "teller")
def _():
    sz, rng = Szene(), random.Random(6)
    y = tell(sz, "schatten", 6.8)
    kuerbis(sz, (8, y - 0.2, 7.8), 4.7, 4.4, offen=True)
    o = y + 3.7
    sz(huckelig(ei((8, o, 7.8), (3.5, 1.7, 3.5)), 0.24, 0.6), FLEISCH.mit(hell=0.6, korn=1.6))
    for x, z in verteilt(rng, 7, 2.8, 1.3, (8, 7.8)):
        h = oben(sz, x, z) or o
        beere(sz, (x, h - 0.3, z), 0.45, rng.choice((SEELE, PFLAUME)))
    garnitur(sz, rng, 6, 2.8, o + 1.0, (8, 7.8), 1.2)
    deckel = schnitt(ei((12.6, y + 0.7, 11.4), (2.3, 1.0, 2.3)), halbraum((12.6, y + 0.4, 11.4), (0, -1, 0)))
    sz(deckel, MONDKUERBIS)
    sz(strang([(12.6, y + 1.6, 11.4), (12.9, y + 2.5, 11.4)], 0.42, 0.3), STIEL)
    return sz


@speise("umbrer_stew", "schuessel")
def _():
    sz, rng = Szene(), random.Random(26)
    y, r = topf(sz, 5.7, 4.4, GUSS.mit(leiter=NACHT.leiter), None, MONDSILBER)
    fluessig(sz, y, r, stoff("#4a3866", dunkel=0.11, hell=0.88, glanz=0.8, kuehl=285))
    for i, (x, z) in enumerate(((5.4, 6.8), (10.6, 6.6), (7.6, 10.8))):
        wuerfel(sz, (x, y + 0.2, z), 1.1, FLEISCH, dreh=i * 41, neig=12, rund=0.4)
    knolle(sz, (8.0, y - 0.3, 6.0), 0.8, 10)
    knolle(sz, (10.8, y - 0.3, 9.8), 0.8, 70)
    pilz(sz, (5.4, y - 0.8, 9.8), 0.9, stoff("#7d6cc8", dunkel=0.15, glanz=0.5, kuehl=280), punkte=SEELE, neig=12)
    garnitur(sz, rng, 6, r - 1, y + 0.5, s=SEELE, abstand=1.5)
    return sz


@speise("duskgrain_flatbread", "brett", stufen=2)
def _():
    sz, rng = Szene(), random.Random(4)
    y = rundbrett(sz, 7.0, 0.8, HOLZ_DUNKEL)
    sz(huckelig(walze((8, y + 0.4, 8), 6.0, 0.4, 0.3), 0.16, 1.3), DAEMMERBROT)
    sz(huckelig(walze((8, y + 0.65, 8), 4.9, 0.3, 0.1), 0.06, 1), SAHNE.mit(hell=-0.8), kontur=False)
    for i in range(5):
        a = math.radians(i * 72 + 10)
        pflaume(sz, (8 + math.cos(a) * 3.2, y + 0.7, 8 + math.sin(a) * 3.2), 0.95, halb=True, dreh=i * 50)
    for x, z in verteilt(rng, 7, 4.2, 1.5):
        zwiebelring(sz, (x, y + 1.05, z), 0.55, 0.18, ZWIEBEL_ROT)
    garnitur(sz, rng, 8, 4.4, y + 0.9, s=SEELE, abstand=1.4)
    return sz


def pflaume(sz, m, g=1.0, halb=False, dreh=0.0, s=PFLAUME):
    x, y, z = m
    if halb:
        zu = lambda p: (p - _v(m)) @ __import__("form")._dreh(0, dreh, 0)
        f = schnitt(ei((x, y + 0.6 * g, z), (1.35 * g, 0.85 * g, 1.05 * g)), halbraum((x, y + 0.75 * g, z), (0, 1, 0)))
        sz(gedreht(f, m, y=dreh), s.mit(flecken=((lambda p, n: (n[..., 1] > 0.6) & (np.hypot(zu(p)[..., 0], zu(p)[..., 2]) < 0.4 * g), stoff("#5a3420", dunkel=0.1)), (lambda p, n: (n[..., 1] > 0.6) & (np.hypot(zu(p)[..., 0] / 1.25, zu(p)[..., 2]) < 0.85 * g), stoff("#c45a9a", dunkel=0.2, hell=1.0, glanz=0.5)))), wichtig=1.2)
    else:
        naht = lambda p, n: np.where(np.abs(p[..., 2] - z - (p[..., 0] - x) * 0.25) < 0.16, -1.8, 0.0)
        sz(ei((x, y + 1.25 * g, z), (1.2 * g, 1.3 * g, 1.2 * g)), s.mit(muster=naht))
        sz(kapsel((x, y + 2.4 * g, z), (x + 0.2 * g, y + 3.1 * g, z), 0.17 * g), STIEL, wichtig=1.5)


@speise("shadow_plum_dumplings", "teller")
def _():
    sz = Szene()
    y = tell(sz, "schatten", 6.7)
    br = stoff("#d8b878", dunkel=0.28, hell=1.0, korn=1.6, zelle=0.42, kuehl=30)
    for x, z in ((5.2, 7.0), (10.6, 6.2)):
        sz(huckelig(kugel((x, y + 1.8, z), 2.0), 0.1, 0.5), br)
    m = (8.4, y + 1.7, 10.4)
    s = schnitt(kugel(m, 2.1), halbraum((8.4, y + 1.9, 10.6), (0, 0.75, 0.65)))
    zu = lambda p: np.linalg.norm(p - _v((8.4, y + 1.9, 10.6)), axis=-1)
    sz(s, br.mit(flecken=((lambda p, n: (n[..., 1] > 0.4) & (n[..., 2] > 0.3) & (zu(p) < 0.42), stoff("#5a3420", dunkel=0.1)), (lambda p, n: (n[..., 1] > 0.4) & (n[..., 2] > 0.3) & (zu(p) < 1.05), stoff("#a03a8c", dunkel=0.15, glanz=0.8)), (lambda p, n: (n[..., 1] > 0.4) & (n[..., 2] > 0.3) & (zu(p) < 1.85), KRUME))))
    pflaume(sz, (12.0, y, 10.4), 0.75)
    sz(huckelig(ei((4.6, y + 0.1, 10.8), (1.9, 0.35, 1.3)), 0.06, 0.9), PFLAUME.mit(hell=1.0, glanz=0.9))
    return sz


@speise("shadow_plum_cake", "teller", stufen=4)
def _():
    sz = Szene()
    y = rundbrett(sz, 6.9, 0.8, HOLZ_DUNKEL)
    st_ = kuchen(sz, y, 5.9, 2.8, DAEMMERBROT, DAEMMERKRUME, decke=DAEMMERBROT.mit(hell=0.8))
    for ring_, n in ((4.0, 8), (1.6, 3)):
        for i in range(n):
            a = math.radians(i * 360 / n + 92)
            x, z = 8 + math.cos(a) * ring_, 8 + math.sin(a) * ring_
            if float(st_(np.array([[x, y + 1, z]], np.float32))[0]) < 0.9:
                continue
            pflaume(sz, (x, y + 2.45, z), 0.92, halb=True, dreh=-math.degrees(a))
    return sz


@speise("shadow_tea", "flasche", neigung=18)
def _():
    sz = Szene()
    flasche(sz, stoff("#4b3c94", dunkel=0.12, hell=0.95, glanz=0.6, kuehl=280, flecken=(sterne(SEELE, 0.86),)), "bauch", verschluss=MONDSILBER)
    for x, h, d in ((6.6, 2.6, 20), (9.4, 3.8, 130), (8.0, 1.6, 70)):
        blatt(sz, (x, h, 11.7), 2.0, 1.0, dreh=d, neig=35, s=SEELE)
    sz(ring((8, 7.9, 8), 1.6, 0.26), MONDSILBER)
    return sz


# ================================================================== Feenreich

@speise("fae_fish_blossom_butter", "teller", neigung=50)
def _():
    sz = Szene()
    y = tell(sz, "feen", 7.1)
    sz(huckelig(ei((8.2, y + 0.05, 9.0), (4.8, 0.32, 3.6)), 0.06, 1), BUTTER.mit(hell=0.5))
    fisch(sz, (8.0, y + 0.1, 7.2), 11.6, FEENFISCH, FEENBAUCH, dreh=-8, hoch=1.15)
    for x, z, s in ((5.2, 11.2, BLUETE), (8.4, 11.9, BLUETE_B), (11.4, 10.6, BLUETE_W), (9.2, 7.4, BLUETE_W)):
        h = oben(sz, x, z) or y
        bluete(sz, (x, h, z), 1.25, s, dreh=x * 20)
    return sz


@speise("fae_berry_cold_soup", "schuessel")
def _():
    sz, rng = Szene(), random.Random(13)
    y, r = napf(sz, "feen")
    fluessig(sz, y, r, stoff("#ee7fb4", dunkel=0.28, hell=1.0, glanz=0.7, kuehl=325))
    sz(bogen((8, y + 0.02, 8), 2.6, 0, 300, 0.32, n=12), SAHNE, kontur=False)
    for x, z in ((5.6, 6.2), (10.4, 6.0), (8.2, 8.4), (6.0, 10.4), (10.6, 10.0)):
        beere(sz, (x, y - 0.15, z), 0.85, FEENBEERE)
    bluete(sz, (8.0, y + 0.4, 5.6), 1.2, BLUETE_W)
    blatt(sz, (9.6, y + 0.9, 8.4), 1.9, 1.1, dreh=20, neig=14, s=MINZE)
    return sz


@speise("moon_cake", "teller", stufen=4)
def _():
    sz = Szene()
    y = tortenplatte(sz, 6.5, 2.4, FEENWEISS, FEENROSA)
    nacht = stoff("#4a5ab0", dunkel=0.14, hell=0.96, glanz=0.6, kuehl=275, flecken=(sterne(stoff("#fff0b0", dunkel=0.5, eigen=0.7), 0.87),))
    st_ = kuchen(sz, y, 5.4, 4.0, nacht, KRUME.mit(hell=0.4), lagen=((1.3, 0.35), (2.6, 0.35)), fuellung=stoff("#8fa2ee", dunkel=0.26, hell=1.0), decke=nacht)
    mond = ohne(walze((7.4, y + 4.25, 6.8), 2.3, 0.3, 0.1), walze((8.5, y + 4.25, 6.2), 1.9, 1.0))
    sz(mond, stoff("#f7e08a", dunkel=0.34, hell=1.0, glanz=0.5, kuehl=40), wichtig=1.4)
    for a in (100, 150, 200, 250, 300, 350, 10):
        w = math.radians(a)
        x, z = 8 + math.cos(w) * 4.5, 8 + math.sin(w) * 4.5
        if float(st_(np.array([[x, y + 1, z]], np.float32))[0]) > 0.8:
            rosette(sz, (x, y + 3.9, z), 0.85, 1.1)
    return sz


@speise("blossom_salad", "schuessel")
def _():
    sz, rng = Szene(), random.Random(3)
    y, r = napf(sz, "feen")
    sz(ei((8, y - 0.4, 8), (r, 1.2, r)), SALAT.mit(hell=-1.0), kontur=False)
    for i, (x, z) in enumerate(((5.2, 6.8), (9.4, 5.4), (11.0, 9.4), (6.8, 10.8))):
        salatblatt(sz, (x, y + 0.4, z), 2.6, saat=i * 1.7, wellen=6, hoch=0.8)
    for x, z, s in ((6.4, 6.2, BLUETE), (9.8, 6.6, BLUETE_B), (8.0, 8.8, BLUETE_W), (10.6, 9.8, BLUETE), (5.4, 9.8, BLUETE_B)):
        h = oben(sz, x, z) or y
        bluete(sz, (x, h, z), 1.3, s, dreh=x * 33)
    for x, z in ((8.0, 5.4), (8.8, 11.2)):
        h = oben(sz, x, z) or y
        beere(sz, (x, h - 0.2, z), 0.65, FEENBEERE)
    return sz


@speise("fae_fish_pie", "teller")
def _():
    sz = Szene()
    rosa = stoff("#f2b3cc", dunkel=0.32, hell=1.0, korn=0.6, zelle=1.0, kuehl=325)
    sz(gewellt(drehkoerper((8, 0, 8), [(0, 0), (4.9, 0), (6.4, 2.8), (6.8, 2.8), (6.8, 3.2), (5.9, 3.2), (4.6, 0.6), (0, 0.6)], 0.08), (8, 0, 8), 0.2, 12), FEENWEISS)
    sz(huckelig(ei((8, 2.6, 8), (6.0, 1.5, 6.0)), 0.08, 1.3), rosa.mit(hell=-0.8))
    sz(gewellt(ring((8, 3.3, 8), 5.95, 0.6), (8, 0, 8), 0.24, 20), rosa)
    fisch(sz, (8.0, 3.7, 7.6), 8.8, rosa.mit(hell=1.4), dreh=-10, dick=0.95, hoch=1.2)
    for a, s in ((60, BLUETE_W), (95, BLUETE), (130, BLUETE_W)):
        w = math.radians(a)
        bluete(sz, (8 + math.cos(w) * 4.3, 3.7, 8 + math.sin(w) * 4.3), 1.05, s)
    return sz


@speise("almond_crusted_fae_fish", "teller", neigung=48)
def _():
    sz, rng = Szene(), random.Random(3)
    y = tell(sz, "feen", 7.0)
    fisch(sz, (8.0, y + 0.1, 7.0), 11.4, FEENFISCH, FEENBAUCH, dreh=-8, hoch=1.2)
    kr = stoff("#d9a050", dunkel=0.22, hell=0.99, korn=1.5, zelle=0.5, kuehl=20)
    sz(huckelig(ei((8.4, y + 1.5, 7.1), (3.2, 1.15, 1.9)), 0.2, 0.5), kr)
    for x, z in verteilt(rng, 6, 2.2, 1.2, (8.4, 7.1)):
        h = oben(sz, x, z) or y
        mandel(sz, (x, h + 0.1, z), rng.random() * 180, 0.8, stoff("#f1dcb4", dunkel=0.36, hell=1.0))
    for x, z in ((4.6, 11.2), (8.0, 12.0), (11.4, 11.0)):
        mandel(sz, (x, y + 0.4, z), x * 40)
    blatt(sz, (6.4, y + 0.6, 11.6), 2.0, 1.1, dreh=20, s=MINZE)
    blatt(sz, (9.8, y + 0.6, 11.6), 2.0, 1.1, dreh=160, s=MINZE)
    return sz


@speise("sugar_cap_omelette", "pfanne", neigung=44)
def _():
    sz, rng = Szene(), random.Random(8)
    y = pfanne(sz, r=5.8, s=KUPFER, griff=FEENROSA.mit(hell=-1))
    ei_ = stoff("#f6cc4c", dunkel=0.3, hell=1.0, glanz=0.35, korn=0.8, zelle=1.4, kuehl=30)
    halb = schnitt(weich(0.5, walze((8, y + 0.9, 6.6), 4.6, 0.8, 0.7), ei((8, y + 1.2, 7.4), (4.4, 1.2, 2.6))), halbraum((8, 0, 9.6), (0, 0, 1)))
    sz(halb, ei_.mit(flecken=((lambda p, n: rauschen(p, 1.2, 7) > 0.74, ei_.mit(hell=-2.0)),)))
    for i, (x, z) in enumerate(((5.0, 9.8), (7.4, 10.4), (9.8, 10.2), (11.4, 9.0))):
        pilz(sz, (x, y + 0.2, z), 0.72, ZUCKERPILZ, punkte=SAHNE, neig=20 + i * 6, dreh=i * 20)
    garnitur(sz, rng, 7, 3.4, y + 1.5, (8, 7.2), 1.5)
    return sz


@speise("fae_garden_skewer", "spiess", neigung=48)
def _():
    sz = Szene()
    pz = lambda s, m, w: (s(gedreht(schnitt(ei((m[0], m[1] - 0.3, m[2]), (1.25, 1.35, 1.25)), kasten(m, (0.75, 3, 3))), m, y=-w), ZUCKERPILZ.mit(flecken=((lambda p, n: rauschen(p, 0.6, 5) > 0.72, SAHNE),))))
    be = lambda s, m, w: s(kugel(m, 0.95), FEENBEERE)
    bl = lambda s, m, w: s(gedreht(ei(m, (0.4, 1.15, 1.15)), m, y=-w), BLUETE_W)
    zu = lambda s, m, w: scheibe(s, m, 1.1, 0.8, GURKE.mit(flecken=((lambda p, n, c=_v(m): np.linalg.norm(p - c, axis=-1) < 0.82, stoff("#d5e6a4", dunkel=0.34, hell=1.0)),)), z=90, y=-w)
    spiess(sz, (1.2, 1.4, 14.0), (14.8, 1.4, 1.6), [pz, be, zu, bl, pz, be, zu])
    return sz


@speise("sugar_cap_soup", "schuessel")
def _():
    sz, rng = Szene(), random.Random(3)
    y, r = napf(sz, "feen")
    fluessig(sz, y, r, stoff("#f8dbe2", dunkel=0.38, hell=1.0, glanz=0.6, kuehl=340))
    pilz(sz, (6.0, y - 0.7, 6.6), 1.15, ZUCKERPILZ, punkte=SAHNE, neig=-14)
    pilz(sz, (9.8, y - 0.8, 6.2), 0.95, ZUCKERPILZ, punkte=SAHNE, neig=12, dreh=50)
    for i, (x, z) in enumerate(((10.6, 9.6), (7.4, 10.6))):
        pilzscheibe(sz, (x, y + 0.05, z), 1.05, dreh=i * 80, s=ZUCKERPILZ.mit(hell=1.0))
    sz(bogen((8.4, y + 0.02, 8.6), 1.3, 0, 280, 0.25, n=8), SAHNE, kontur=False)
    garnitur(sz, rng, 6, r - 1, y + 0.4, abstand=1.6)
    return sz


@speise("marzipan", "teller")
def _():
    sz = Szene()
    y = holzteller(sz, 6.4, s=HOLZ_HELL)
    masse = stoff("#f6e4bc", dunkel=0.38, hell=1.0, glanz=0.2, kuehl=40)
    # ein Marzipanbrot, eine Birne, ein Apfel, ein Herz
    laib(sz, (6.0, y, 6.2), 3.3, 2.0, 2.2, stoff("#a8693a", dunkel=0.18, hell=0.94, glanz=0.5), schnitte=3, mehl=False, dreh=14)
    glimmbirne(sz, (11.2, y, 6.4), 0.95, s=stoff("#b9cf52", dunkel=0.26, hell=1.0, glanz=0.3, flecken=((lambda p, n: (p[..., 0] > 11.6) & (rauschen(p, 0.8, 4) > 0.35), stoff("#e2683c", dunkel=0.22)),)))
    sz(ohne(ei((5.2, y + 1.35, 10.8), (1.55, 1.35, 1.55)), kugel((5.2, y + 3.0, 10.8), 0.6)), stoff("#dc3c34", dunkel=0.18, hell=1.0, glanz=0.4, flecken=((lambda p, n: p[..., 0] < 4.6, stoff("#e8c04a", dunkel=0.26)),)))
    sz(kapsel((5.2, y + 2.3, 10.8), (5.4, y + 3.3, 10.8), 0.17), STIEL, wichtig=1.6)
    herz(sz, (9.8, y + 0.6, 10.8), 1.9, 1.2, masse)
    mandel(sz, (9.8, y + 1.35, 10.6), 60, 0.9)
    return sz


def herz(sz, m, r=2.0, h=1.0, s=None, rund=0.3):
    x, y, z = m
    pts = [(0, r * 1.05), (-r * 0.98, r * 0.02), (-r * 1.02, -r * 0.5), (-r * 0.62, -r * 0.9), (-r * 0.2, -r * 0.8), (0, -r * 0.45), (r * 0.2, -r * 0.8), (r * 0.62, -r * 0.9), (r * 1.02, -r * 0.5), (r * 0.98, r * 0.02)]
    sz(vieleck(m, pts, h / 2, rund), s, wichtig=1.1)


@speise("almond_milk", "flasche", neigung=18)
def _():
    sz = Szene()
    flasche(sz, stoff("#f6ead8", dunkel=0.42, hell=1.0, glanz=0.4, kuehl=30), "milch", voll=0.92, verschluss=KORK)
    for x, z, d in ((11.4, 11.8, 20), (9.4, 13.0, -30), (12.4, 13.0, 70)):
        mandel(sz, (x, 0.45, z), d, 1.35)
    bluete(sz, (8.4, 9.4, 10.2), 1.2, BLUETE, dreh=10)
    sz(ring((8, 9.2, 8), 2.4, 0.26), FEENROSA)
    return sz


@speise("sugar_cap_gugelhupf", "teller", stufen=4)
def _():
    sz = Szene()
    y = tortenplatte(sz, 6.4, 1.8, FEENWEISS, FEENROSA)
    gugel(sz, y, stoff("#e0a45a", dunkel=0.24, hell=0.99, korn=0.5, zelle=0.9, kuehl=20), ZUCKERPILZ)
    for i in range(6):
        a = math.radians(i * 60 + 15)
        bluete(sz, (8 + math.cos(a) * 3.0, y + 4.7, 8 + math.sin(a) * 3.0), 0.85, BLUETE_W)
    return sz


def gugel(sz, y, teig, guss=None, r=5.2, h=4.6, rillen=10):
    prof = [(1.3, 0), (r, 0), (r + 0.2, h * 0.4), (r * 0.86, h * 0.82), (r * 0.58, h), (1.7, h * 0.86), (1.2, h * 0.5)]
    dreh = lambda p, n: np.sin(np.arctan2(p[..., 2] - 8, p[..., 0] - 8) * rillen + p[..., 1] * 0.55) * 1.5
    grund = drehkoerper((8, y, 8), prof, 0.3)
    f = lambda p: grund(p) - np.sin(np.arctan2(p[..., 2] - 8, p[..., 0] - 8) * rillen + p[..., 1] * 0.55) * 0.3
    sz(f, teig.mit(muster=dreh))
    if guss is not None:
        rand = lambda p: y + h * 0.52 + np.sin(np.arctan2(p[..., 2] - 8, p[..., 0] - 8) * 7 + 1.0) * 0.7 + np.sin(np.arctan2(p[..., 2] - 8, p[..., 0] - 8) * 11) * 0.35
        sz(schnitt(dicker(f, 0.28), lambda p: (rand(p) - p[..., 1]) * 0.8), guss.mit(glanz=0.8))


# ================================================================== Urmeer

@speise("primal_fish_pot", "schuessel")
def _():
    sz, rng = Szene(), random.Random(3)
    y, r = topf(sz, 5.6, 4.4, TUERKIS, PERLMUTT, PERLMUTT)
    fluessig(sz, y, r, stoff("#3fb0a0", dunkel=0.18, hell=0.99, glanz=0.8, kuehl=215))
    fisch(sz, (7.4, y - 0.35, 6.4), 7.0, URFISCH, URBAUCH, dreh=12, neig=-6)
    garnele(sz, (10.4, y - 0.1, 9.8), 1.2, dreh=60)
    muschel(sz, (5.4, y - 0.25, 10.2), 0.85, dreh=20)
    for x, z in ((8.0, 10.6), (8.4, 8.6)):
        beere(sz, (x, y - 0.1, z), 0.5, MEERSALAT)
    return sz


@speise("crab_cakes", "teller")
def _():
    sz, rng = Szene(), random.Random(3)
    y = tell(sz, "meer", 6.8)
    for x, z, h in ((5.0, 6.6, 0), (9.2, 5.8, 0), (7.2, 9.6, 0), (7.1, 7.3, 1.6)):
        sz(huckelig(walze((x, y + 0.85 + h, z), 2.05, 0.8, 0.6), 0.2, 0.8, int(x * 3)), GOLDBRAUN.mit(flecken=((lambda p, n: rauschen(p, 0.6, 8) > 0.78, KRABBE),)))
    krebsschere(sz, (11.6, y, 10.0), 0.95, dreh=-150)
    zitronenscheibe(sz, (4.2, y + 0.9, 11.0), 1.3, x=22, y=20)
    garnitur(sz, rng, 5, 2.6, y + 2.4, (7.4, 7.4), 1.4)
    return sz


@speise("primal_sashimi", "brett")
def _():
    sz = Szene()
    y = brett(sz, 7.0, 4.8, 0.9, HOLZ_HELL, rund=0.4)
    salatblatt(sz, (6.0, y + 0.3, 7.0), 3.2, s=MEERSALAT, saat=1)
    for i in range(5):
        filet(sz, (3.8 + i * 1.75, y + 0.35 + i * 0.12, 6.8), 3.4, 1.5, 1.0, URFLEISCH, haut=URFISCH, dreh=78)
    for i, (x, z) in enumerate(((11.8, 10.4), (9.6, 11.0))):
        beere(sz, (x, y, z), 0.75, PERLE)
    sz(huckelig(ei((5.0, y + 0.4, 11.0), (1.1, 0.75, 0.9)), 0.14, 0.55), stoff("#9cc45c", dunkel=0.3, hell=0.98, kuehl=150))
    for i in range(3):
        scheibe(sz, (13.0, y + 0.3 + i * 0.28, 6.0 + i * 0.5), 1.0, 0.28, stoff("#f2b0b0", dunkel=0.4, hell=1.0, kuehl=340), x=10 * i)
    return sz


@speise("primal_paella", "pfanne", neigung=46)
def _():
    sz, rng = Szene(), random.Random(12)
    m = (8, 0, 8)
    sz(drehkoerper(m, [(0, 0), (6.0, 0), (7.0, 1.7), (6.5, 1.7), (5.7, 0.5), (0, 0.5)], 0.1), GUSS)
    for k in (-1, 1):
        sz(strang([(8 + k * 6.8, 1.5, 6.8), (8 + k * 8.2, 1.7, 7.0), (8 + k * 8.2, 1.7, 9.0), (8 + k * 6.8, 1.5, 9.2)], 0.36), MESSING)
    sz(huckelig(walze((8, 0.95, 8), 6.1, 0.6, 0.2), 0.2, 0.55), REIS.mit(leiter=stoff("#eebc3c", dunkel=0.26, hell=1.0, kuehl=25).leiter, korn=1.8))
    for x, z, d in ((4.6, 6.0, 20), (11.4, 6.4, -40), (8.0, 11.8, 5)):
        muschel(sz, (x, 1.2, z), 0.9, dreh=d)
    for x, z, d in ((8.0, 4.6, 0), (4.6, 10.0, 120), (11.6, 10.0, 220)):
        garnele(sz, (x, 1.3, z), 1.25, dreh=d)
    for x, z, d in ((7.6, 7.8, 10), (9.6, 8.4, 100)):
        tintenfischring(sz, (x, 1.35, z), 1.0, URFLEISCH, x=8)
    for x, z in verteilt(rng, 9, 4.8, 1.6):
        sz(kugel((x, 1.75, z), 0.38), stoff("#6fb23c", dunkel=0.22, glanz=0.5), wichtig=1.8)
    zitronenscheibe(sz, (8.6, 2.3, 6.4), 1.2, x=10)
    return sz


@speise("kelp_wraps", "teller")
def _():
    sz = Szene()
    y = tell(sz, "meer", 6.7)
    for i, (x, z, h) in enumerate(((5.0, 7.6, 0), (8.2, 8.0, 0), (11.2, 8.2, 0), (6.7, 7.4, 1.9))):
        a, b = (x, y + 1.05 + h, z - 2.4), (x + 0.4, y + 1.05 + h, z + 2.4)
        sz(kapsel(a, b, 1.15), TANG.mit(muster=lambda p, n: np.where(np.abs(np.sin((p[..., 2] + p[..., 0] * 0.4) * 2.0)) < 0.24, 1.8, 0.0)))
        sz(walze((x + 0.4, y + 1.05 + h, z + 2.4), 0.1, 0.1), TANG)
        m = (x + 0.42, y + 1.05 + h, z + 3.35)
        sz(gedreht(walze(m, 0.95, 0.22, 0.05), m, x=90), REIS.mit(flecken=((lambda p, n, mm=_v(m): np.linalg.norm(p - mm, axis=-1) < 0.45, LACHS),)), wichtig=1.3)
    sz(ei((12.4, y + 0.35, 11.6), (1.3, 0.4, 1.0)), stoff("#5a3420", dunkel=0.1, glanz=0.9))
    return sz


@speise("kelp_soup", "schuessel")
def _():
    sz, rng = Szene(), random.Random(5)
    y, r = napf(sz, "meer")
    fluessig(sz, y, r, stoff("#6fae5c", dunkel=0.2, hell=0.99, glanz=0.8, kuehl=170))
    for i, (x, z) in enumerate(((5.8, 6.6), (9.6, 9.8))):
        salatblatt(sz, (x, y + 0.15, z), 2.2, s=MEERSALAT, saat=i * 2, wellen=6, hoch=0.5)
    for i, (x, z, a) in enumerate(((9.6, 5.8, 10), (6.0, 10.0, 130), (11.2, 8.2, 250))):
        sz(bogen((x, y + 0.1, z), 1.2, a, a + 220, 0.34, n=7), TANG, wichtig=1.2)
    for x, z in ((7.8, 7.8), (10.8, 6.6), (7.6, 11.2), (4.9, 8.6)):
        beere(sz, (x, y - 0.1, z), 0.5, PERLE)
    return sz


@speise("shellfish_sea_asparagus", "teller")
def _():
    sz, rng = Szene(), random.Random(6)
    y = tell(sz, "meer", 6.9)
    for i in range(9):
        x = 4.2 + i * 0.95
        sz(kapsel((x, y + 0.45 + (i % 3) * 0.4, 5.0 + (i % 2) * 0.7), (x + 0.6, y + 0.5 + (i % 3) * 0.4, 10.4), 0.4, 0.3), MEERSALAT.mit(hell=-1.0, muster=lambda p, n: np.where(np.sin(p[..., 2] * 3.4) > 0.72, 1.6, 0)))
    for x, z, d in ((5.4, 8.8, 0), (9.2, 7.2, 130)):
        garnele(sz, (x, y + 1.1, z), 1.4, dreh=d)
    for x, z in ((7.6, 10.6), (11.0, 9.6)):
        jakobsmuschel(sz, (x, y + 0.7, z), 1.2, 1.0)
    muschel(sz, (12.0, y + 0.2, 6.4), 0.9, dreh=-40)
    zitronenscheibe(sz, (4.2, y + 0.8, 11.4), 1.2, x=24)
    return sz


@speise("fish_in_sea_lettuce", "teller", neigung=48)
def _():
    sz = Szene()
    y = tell(sz, "meer", 7.0)
    salatblatt(sz, (6.2, y + 0.3, 7.6), 3.9, s=MEERSALAT, saat=0.6, wellen=7, hoch=0.7)
    salatblatt(sz, (9.8, y + 0.35, 8.6), 3.7, s=MEERSALAT.mit(hell=0.4), saat=2.2, wellen=7, hoch=0.7)
    fisch(sz, (8.0, y + 0.6, 7.6), 11.4, URFISCH, URBAUCH, dreh=-8, hoch=1.15)
    sz(gedreht(huckelig(schnitt(schale(ei((8.8, y + 1.2, 7.8), (2.9, 1.9, 3.0)), 0.18), halbraum((8, y + 0.4, 8), (0, -1, 0))), 0.1, 0.8), (8.8, y, 7.8), y=-8), MEERSALAT.mit(muster=lambda p, n: np.sin(p[..., 0] * 3 + p[..., 2]) * 1.0))
    for x, z in ((4.8, 11.4), (12.0, 11.0)):
        beere(sz, (x, y + 0.2, z), 0.6, PERLE)
    zitronenscheibe(sz, (8.4, y + 0.8, 11.9), 1.2, x=18)
    return sz


@speise("crab_salad", "schuessel")
def _():
    sz, rng = Szene(), random.Random(6)
    y, r = napf(sz, "meer")
    sz(ei((8, y - 0.4, 8), (r, 1.2, r)), MEERSALAT.mit(hell=-0.8), kontur=False)
    for i, (x, z) in enumerate(((5.2, 7.0), (10.6, 6.2), (8.2, 11.0))):
        salatblatt(sz, (x, y + 0.4, z), 2.6, s=MEERSALAT, saat=i * 1.7, wellen=6, hoch=0.7)
    for x, z in ((6.4, 8.8), (8.8, 7.4), (10.2, 9.4), (7.4, 6.4)):
        sz(huckelig(ei((x, y + 1.1, z), (1.15, 0.7, 0.8)), 0.12, 0.6), KRABBENFLEISCH.mit(flecken=((lambda p, n: (n[..., 1] > 0.3) & (rauschen(p, 0.7, 3) > 0.52), KRABBE.mit(hell=1.0)),)))
    krebsschere(sz, (9.6, y + 0.6, 5.4), 0.8, dreh=20)
    ei_halb(sz, (6.0, y + 0.5, 10.6), 0.8, dreh=-20)
    return sz


@speise("pearl_pudding", "schuessel")
def _():
    sz, rng = Szene(), random.Random(6)
    y, r = napf(sz, "meer", 5.2, 3.0)
    pud = stoff("#f3ead8", dunkel=0.38, hell=1.0, glanz=0.7, kuehl=40)
    sz(drehkoerper((8, y - 1.0, 8), [(0, 0), (4.0, 0), (3.6, 1.7), (3.9, 1.8), (3.0, 3.6), (0, 3.7)], 0.3), pud.mit(muster=lambda p, n: np.cos(np.arctan2(p[..., 2] - 8, p[..., 0] - 8) * 9) * 0.9))
    for i in range(7):
        a = math.radians(i * 360 / 7)
        beere(sz, (8 + math.cos(a) * 2.0, y + 2.4, 8 + math.sin(a) * 2.0), 0.55, PERLE)
    beere(sz, (8, y + 2.6, 8), 0.95, PERLE)
    sz(weich(0.5, kapsel((9.6, y + 2.6, 9.6), (11.0, y + 0.6, 11.0), 0.5, 0.45), kapsel((6.4, y + 2.6, 9.4), (5.4, y + 1.0, 10.8), 0.45, 0.4)), stoff("#6fd0d0", dunkel=0.28, hell=1.0, glanz=1.0))
    return sz


@speise("sea_salt_caramels", "teller")
def _():
    sz = Szene()
    y = tell(sz, "meer", 6.4)
    kar = stoff("#b8702a", dunkel=0.17, hell=0.98, glanz=0.9, kuehl=10, flecken=((lambda p, n: (n[..., 1] > 0.6) & (rauschen(p, 0.42, 8) > 0.76), ZUCKER),))
    for i, (x, z, h) in enumerate(((5.2, 6.4, 0), (9.0, 5.6, 0), (11.4, 8.4, 0), (4.8, 10.0, 0), (8.4, 9.6, 0), (7.4, 7.4, 1.9))):
        wuerfel(sz, (x, y + 0.95 + h, z), 1.15, kar, dreh=i * 27, rund=0.3, flach=0.82)
    m = (11.6, y + 0.6, 11.4)
    sz(kasten(m, (1.0, 0.6, 0.7), 0.35), PERLMUTT)
    for k in (-1, 1):
        sz(gedreht(vieleck((m[0] + k * 1.6, m[1], m[2]), [(-0.6 * k, 0), (0.7 * k, -0.7), (0.7 * k, 0.7)], 0.2, 0.05), m, y=0), PERLMUTT.mit(hell=-0.8))
    return sz


@speise("kelp_tea", "flasche", neigung=18)
def _():
    sz = Szene()
    flasche(sz, stoff("#7c9c3c", dunkel=0.2, hell=0.99, glanz=0.6, kuehl=130), "bauch", verschluss=KORK)
    for x, a in ((6.4, 0), (9.4, 40)):
        sz(strang([(x, 1.2, 11.4), (x + 0.6, 2.6, 11.9), (x - 0.4, 3.8, 11.8), (x + 0.4, 5.0, 11.2)], 0.42, 0.24), TANG.mit(hell=0.4), wichtig=1.3)
    sz(ring((8, 7.9, 8), 1.6, 0.3), TANG)
    beere(sz, (12.6, 0, 11.6), 0.7, PERLE)
    return sz


# ================================================================== Abgrund

@speise("abyss_fish_ragout", "schuessel")
def _():
    sz, rng = Szene(), random.Random(3)
    y, r = napf(sz, "abgrund")
    fluessig(sz, y, r, stoff("#a83c94", dunkel=0.15, hell=0.97, glanz=0.7, korn=0.6, zelle=1.2, kuehl=305))
    for x, z, d in ((6.2, 6.6, 20), (9.8, 6.4, 100), (8.2, 9.8, -30)):
        filet(sz, (x, y - 0.2, z), 3.0, 1.9, 1.3, ABYSSBAUCH, haut=ABYSSFISCH, dreh=d)
    for i, (x, z) in enumerate(((5.0, 9.6), (11.4, 8.8), (8.0, 11.6), (7.8, 5.0), (11.0, 10.8))):
        bohne(sz, (x, y + 0.2, z), BOHNEN[i], i * 50, 0.8)
    return sz


@speise("fried_abyss_fish", "teller", neigung=50)
def _():
    sz = Szene()
    y = tell(sz, "abgrund", 7.2)
    fisch(sz, (8.0, y + 0.1, 7.2), 12.2, ABYSSFISCH, ABYSSBAUCH, dreh=-8, marken=False, hoch=1.15)
    for x, z in ((5.0, 11.2), (11.4, 10.8)):
        zitronenscheibe(sz, (x, y + 0.6, z), 1.35, x=14, z=5)
    for i, (x, z) in enumerate(((7.2, 11.6), (8.4, 11.9), (9.4, 11.3))):
        bohne(sz, (x, y + 0.5, z), BOHNEN[i + 1], i * 60, 0.8)
    blatt(sz, (8.4, y + 2.4, 7.2), 2.0, 1.1, dreh=30, neig=8)
    return sz


@speise("chaos_bean_bake", "teller")
def _():
    sz, rng = Szene(), random.Random(6)
    y, bx, bz = auflauf_voll(sz, ABGRUND, KAESE_HELL.mit(flecken=((lambda p, n: rauschen(p, 0.9, 40) > 0.72, KAESE.mit(hell=-2.4)),)), 0.3)
    for i in range(22):
        x, z = 3.4 + rng.random() * 9.2, 5.0 + rng.random() * 6.0
        bohne(sz, (x, (oben(sz, x, z) or y) + 0.15, z), BOHNEN[i % 5], rng.random() * 180, 0.85)
    garnitur(sz, rng, 5, 4.0, y, abstand=2.0)
    return sz


@speise("tangleroot_stew", "schuessel")
def _():
    sz, rng = Szene(), random.Random(26)
    y, r = topf(sz, 5.7, 4.4, GUSS.mit(leiter=ABGRUND.leiter), None, MAGENTA.mit(eigen=0.0, glanz=0.6))
    fluessig(sz, y, r, stoff("#6e2f58", dunkel=0.12, hell=0.92, glanz=0.8, kuehl=310))
    for i, (x, z) in enumerate(((5.4, 6.4), (9.2, 5.6), (10.8, 8.8), (6.6, 10.2))):
        scheibe(sz, (x, y + 0.3, z), 1.2, 0.6, WIRRWURZ.mit(muster=lambda p, n, a=x, b=z: np.sin(np.hypot(p[..., 0] - a, p[..., 2] - b) * 7) * 1.5 * (n[..., 1] > 0.5)), x=rng.random() * 24 - 12, z=rng.random() * 24 - 12)
    for i, (x, z) in enumerate(((8.0, 7.8), (9.2, 11.0))):
        wuerfel(sz, (x, y + 0.2, z), 1.0, FLEISCH, dreh=i * 41, neig=12, rund=0.4)
    garnitur(sz, rng, 7, r - 1, y + 0.5, abstand=1.5)
    return sz


@speise("root_bread", "laib")
def _():
    sz = Szene()
    s = stoff("#8a4a5e", dunkel=0.13, hell=0.92, korn=0.8, zelle=1.0, kuehl=330)
    # ein geflochtener Kranz
    for k in range(3):
        pts = []
        for i in range(37):
            t = i / 36 * math.tau
            w = t * 5 + k * math.tau / 3
            pts.append((8 + math.cos(t) * (4.3 + math.cos(w) * 0.85), 1.75 + math.sin(w) * 0.85, 8 + math.sin(t) * (4.3 + math.cos(w) * 0.85)))
        sz(strang(pts, 1.12), s.mit(hell=(0.0, 0.7, -0.6)[k], muster=lambda p, n: (rauschen(p, 0.8, 5) - 0.5) * 2 + np.where((rauschen(p, 0.6, 31) > 0.72) & (n[..., 1] > 0.3), 2.4, 0)))
    return sz


@speise("pears_beans_bacon", "teller")
def _():
    sz, rng = Szene(), random.Random(26)
    y = holzteller(sz, 6.9)
    for i in range(12):
        x = 4.0 + rng.random() * 5.6
        z = 6.4 + rng.random() * 3.0
        a = rng.random() * 40 - 20
        m = (x, y + 0.5 + (i % 3) * 0.55, z)
        sz(gedreht(kapsel((x - 1.9, m[1], z), (x + 1.9, m[1], z), 0.36), m, y=a), GURKE.mit(hell=rng.choice((-0.6, 0.2, 0.8))))
    speck(sz, (6.2, y + 2.2, 7.4), 4.4, 1.5, dreh=20)
    speck(sz, (8.6, y + 2.0, 8.8), 4.2, 1.4, dreh=-24)
    glimmbirne(sz, (11.4, y, 6.0), 1.0)
    m = (11.4, y + 1.1, 10.2)
    glimmbirne(sz, (5.0, y, 11.4), 0.7, neig=70, dreh=80)
    glimmbirne(sz, (11.2, y, 10.4), 0.85, neig=10, dreh=30)
    return sz


@speise("abyss_fish_tangleroot", "teller", neigung=48)
def _():
    sz, rng = Szene(), random.Random(26)
    y = tell(sz, "abgrund", 7.2)
    for i, (x, z) in enumerate(((3.8, 9.8), (5.8, 10.8), (8.0, 11.2), (10.2, 10.8), (12.2, 9.8))):
        scheibe(sz, (x, y + 0.4, z), 1.35, 0.7, WIRRWURZ.mit(muster=lambda p, n, a=x, b=z: np.sin(np.hypot(p[..., 0] - a, p[..., 2] - b) * 6.5) * 1.6 * (n[..., 1] > 0.5)))
    fisch(sz, (8.0, y + 0.3, 7.0), 11.8, ABYSSFISCH, ABYSSBAUCH, dreh=-6, hoch=1.15)
    blatt(sz, (7.4, y + 2.5, 7.0), 2.0, 1.1, dreh=30, neig=8)
    garnitur(sz, rng, 5, 3.0, y + 0.9, (8, 10.6), 1.4)
    return sz


@speise("pear_helene", "schuessel")
def _():
    sz = Szene()
    y, r = napf(sz, "abgrund", 5.6, 3.6)
    fluessig(sz, y, r, SAHNE.mit(leiter=stoff("#f3e2b4", dunkel=0.4, hell=1.0).leiter, glanz=0.5))
    glimmbirne(sz, (8, y - 0.9, 7.8), 1.75)
    o = y + 2.4
    um = weich(0.7 * 1.75, kugel((8, y - 0.9 + 1.25 * 1.75, 7.8), 1.3 * 1.75), kugel((8, y - 0.9 + 2.6 * 1.75, 7.8), 0.8 * 1.75))
    rand = lambda p: o + 0.5 + np.sin(np.arctan2(p[..., 2] - 7.8, p[..., 0] - 8) * 5) * 0.9 + np.sin(np.arctan2(p[..., 2] - 7.8, p[..., 0] - 8) * 3 + 1) * 0.5
    sz(schnitt(dicker(um, 0.26), lambda p: (rand(p) - p[..., 1]) * 0.8), SCHOKO)
    for x, z, a in ((4.8, 9.6, 20), (11.2, 9.4, -30), (8.2, 11.4, 80)):
        mandel(sz, (x, y + 0.2, z), a)
    return sz


@speise("glow_pear_juice", "flasche", neigung=18)
def _():
    sz = Szene()
    flasche(sz, stoff("#f2c22e", dunkel=0.3, hell=1.0, glanz=0.6, kuehl=30, eigen=0.25), "schlank", h=12.0, verschluss=KORK)
    glimmbirne(sz, (12.0, 0, 11.4), 1.15)
    for h, x in ((1.8, 9.0), (4.4, 7.2), (6.2, 8.4)):
        sz(kugel((x, h, 10.6), 0.26), SAHNE, wichtig=2.0)
    return sz


@speise("tangleroot_cake", "teller", stufen=4)
def _():
    sz = Szene()
    y = rundbrett(sz, 6.9, 0.8, HOLZ_DUNKEL)
    teig = stoff("#8c4a5c", dunkel=0.14, hell=0.94, korn=1.0, zelle=0.6, kuehl=330)
    st_ = kuchen(sz, y, 5.6, 4.0, SAHNE, teig, lagen=((1.35, 0.3), (2.65, 0.3)), fuellung=SAHNE)
    for i in range(8):
        a = math.radians(i * 45 + 90)
        x, z = 8 + math.cos(a) * 4.2, 8 + math.sin(a) * 4.2
        if float(st_(np.array([[x, y + 1, z]], np.float32))[0]) < 0.9:
            continue
        m = (x, y + 3.9, z)
        sz(kapsel((x, y + 4.2, z), (8 + math.cos(a) * 2.6, y + 4.3, 8 + math.sin(a) * 2.6), 0.55, 0.2), WIRRWURZ, wichtig=1.3)
        sz(kapsel((x, y + 4.4, z), (8 + math.cos(a) * 5.0, y + 5.1, 8 + math.sin(a) * 5.0), 0.2), KRAUT, wichtig=1.6)
    return sz


# ================================================================== Legendär

@speise("royal_fish_feast", "teller", neigung=44, stufen=4)
def _():
    sz, rng = Szene(), random.Random(1)
    y = platte(sz, 8.0, 6.2, GOLD, SILBER)
    for i, (x, z) in enumerate(((3.6, 10.4), (12.4, 10.4), (4.0, 5.2), (12.0, 5.0))):
        salatblatt(sz, (x, y + 0.3, z), 2.6, saat=i * 1.3)
    gold = stoff("#f0a83c", dunkel=0.2, hell=1.0, glanz=0.9, kuehl=5)
    fisch(sz, (8.2, y + 0.4, 7.6), 13.6, gold.mit(muster=lambda p, n: np.sin(p[..., 0] * 3) * np.sin(p[..., 2] * 3) * 0.8), stoff("#fde2a8", dunkel=0.32, hell=1.0, glanz=0.6), dreh=-6, dick=1.25, hoch=1.25)
    # die Krone auf dem Kopf
    k = (4.2, y + 3.1, 7.6)
    sz(ring(k, 1.15, 0.34, 1.6), GOLD, wichtig=1.3)
    for i in range(5):
        a = i * math.tau / 5
        sz(kapsel((k[0] + math.cos(a) * 1.15, k[1] + 0.2, k[2] + math.sin(a) * 1.15), (k[0] + math.cos(a) * 1.35, k[1] + 1.35, k[2] + math.sin(a) * 1.35), 0.32, 0.12), GOLD, wichtig=1.5)
    truf = stoff("#3b2a24", dunkel=0.08, hell=0.72, kuehl=0)
    for i in range(4):
        x, z = 7.0 + i * 1.5, 7.5 - i * 0.12
        h = oben(sz, x, z) or y
        scheibe(sz, (x, h + 0.1, z), 0.85, 0.3, truf.mit(flecken=((lambda p, n, k=i: np.abs(rauschen(p, 0.6, k) - 0.5) < 0.09, truf.mit(hell=3.6)),)), wichtig=1.4)
    for x, z in ((6.0, 12.0), (8.4, 12.5), (10.6, 12.1)):
        zitronenscheibe(sz, (x, y + 0.6, z), 1.25, x=16)
    for x, z in ((4.4, 12.0), (12.2, 12.2)):
        garnele(sz, (x, y + 0.2, z), 1.15, dreh=x * 20)
    return sz
