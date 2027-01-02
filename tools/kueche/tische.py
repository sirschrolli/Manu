"""
tische.py – die Kochtische der Burgküche als Blöcke (Vorschau 10): jeder aus Formen, vorn ist Süden (+z). Glut und Flammen leuchten; was sich dreht (Spieß, Kurbel,
Stampfer, Pressschraube), ist ein eigenes Modell und wird im Spiel bewegt (client/kitchen/StationRenderer).

    tische.py schau AUS.png [NAME…]
"""
from __future__ import annotations

import math
import random
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import tafel  # noqa: E402

tafel.laden()
from form import *  # noqa: E402,F401,F403
from speisen import *  # noqa: E402,F401,F403
from speisen import _v  # noqa: E402
from speisen_neu import APFEL, SCHWARTE, aepfelchen  # noqa: E402
from speisen_oberwelt import HONIG, MINZE, SALZ, SCHWARZ, ZUCKER  # noqa: E402
from speisen_vorrat import BAND, LEINEN, MEHL, ROH, aehre, beutel  # noqa: E402
from szene import Szene, stoff  # noqa: E402

EICHE = stoff("#9a6a3a", dunkel=0.17, hell=0.88, kuehl=20)
EICHE_D = stoff("#6b4527", dunkel=0.12, hell=0.80, kuehl=10)
FICHTE = stoff("#7a5530", dunkel=0.14, hell=0.84, kuehl=15)
STEIN = stoff("#8a8782", dunkel=0.18, hell=0.92, korn=1.0, zelle=1.1, kuehl=270, bunt_dunkel=1.2)
STEIN_D = stoff("#66635f", dunkel=0.13, hell=0.80, korn=1.0, zelle=1.1, kuehl=270, bunt_dunkel=1.2)
ZIEGEL = stoff("#a4563c", dunkel=0.17, hell=0.88, korn=0.9, zelle=1.0, kuehl=5)
LEHM = stoff("#c08a5c", dunkel=0.22, hell=0.92, korn=0.9, zelle=1.6, kuehl=15)
GLUT = stoff("#f0701c", dunkel=0.35, hell=1.0, korn=2.2, zelle=0.9, kuehl=5, eigen=0.9)
KOHLE = stoff("#2a2624", dunkel=0.06, hell=0.55, korn=1.0, zelle=0.8)
ASCHE = stoff("#8c8680", dunkel=0.2, hell=0.9, korn=1.0, zelle=0.6)
EIS = stoff("#bfe4f2", dunkel=0.36, hell=1.0, glanz=0.9, kuehl=220)
STROH = stoff("#d9b45a", dunkel=0.22, hell=1.0, korn=1.8, zelle=0.5, kuehl=25)


def mauer(s, hoch=2.6, breit=5.0, fuge=0.26, dunkler=-3.2, saat=0):
    """Bruchsteine oder Ziegel in Reihen, jede versetzt, mit dunklen Fugen."""
    def f(p, n):
        y = p[..., 1] / hoch
        reihe = np.floor(y)
        laengs = np.where(np.abs(n[..., 0]) > np.abs(n[..., 2]), p[..., 2], p[..., 0])
        q = laengs / breit + reihe * 0.5 + saat
        fy, fx = y - reihe, q - np.floor(q)
        rand = np.minimum(np.minimum(fy, 1 - fy) * hoch, np.minimum(fx, 1 - fx) * breit)
        stueck = rauschen(np.stack([np.floor(q) * 3.1 + 0.5, reihe * 2.7 + 0.5, reihe * 0 + saat + 0.5], -1).astype(np.float32), 1.0, 11)
        deck = n[..., 1] > 0.75
        return np.where(deck, 0.4, np.where(rand < fuge, dunkler, (stueck - 0.5) * 3.0))
    return s.mit(muster=f)


def balken(s, achse=1, staerke=1.0):
    return s.mit(muster=maserung(staerke, achse))


def platte_(sz, y, hx=7.8, hz=7.8, dick=0.9, s=EICHE, breite=3.2, m=(8, 8)):
    """Eine Tischplatte aus Dielen; gibt die Höhe ihrer Oberseite zurück."""
    sz(kasten((m[0], y + dick, m[1]), (hx, dick, hz), 0.2), s.mit(muster=dielen(breite, 0, 1.0, 0.2)))
    return y + 2 * dick


def gestell(sz, h, hx=6.9, hz=6.9, s=EICHE_D, dick=0.95, quer=True):
    """Vier Beine mit Querhölzern."""
    for x in (8 - hx, 8 + hx):
        for z in (8 - hz, 8 + hz):
            sz(kasten((x, h / 2, z), (dick, h / 2, dick), 0.15), balken(s))
    if quer:
        for z in (8 - hz, 8 + hz):
            sz(kasten((8, 3.2, z), (hx, 0.7, 0.5), 0.1), balken(s, 0))
        sz(kasten((8, 3.2, 8), (0.6, 0.55, hz), 0.1), balken(s, 2))


def schrank(sz, h, hx=7.4, hz=7.2, s=EICHE_D, tuer=EICHE):
    """Ein Unterschrank mit zwei Türen und eisernen Griffen."""
    sz(kasten((8, h / 2, 8), (hx, h / 2, hz), 0.15), s.mit(muster=dielen(3.6, 0, 0.9)))
    for k in (-1, 1):
        sz(kasten((8 + k * hx * 0.49, h * 0.5, 8 + hz + 0.1), (hx * 0.44, h * 0.40, 0.35), 0.12), tuer.mit(muster=dielen(1.7, 0, 0.9, 0.16)))
        sz(vereint(kasten((8 + k * hx * 0.88, h * 0.74, 8 + hz + 0.5), (0.9, 0.35, 0.2), 0.08), kasten((8 + k * hx * 0.88, h * 0.26, 8 + hz + 0.5), (0.9, 0.35, 0.2), 0.08)), GUSS)
        sz(ring((8 + k * 1.1, h * 0.5, 8 + hz + 0.75), 0.6, 0.2), GUSS, wichtig=1.4) if False else sz(kasten((8 + k * 1.1, h * 0.5, 8 + hz + 0.7), (0.3, 0.8, 0.28), 0.1), GUSS, wichtig=1.4)


def glutbett(sz, m, rx, rz, y, saat=1, hoch=0.9):
    rng = random.Random(saat)
    sz(huckelig(kasten((m[0], y, m[1]), (rx, hoch, rz), 0.3), 0.4, 1.0, saat), GLUT.mit(flecken=((lambda p, n: rauschen(p, 1.2, saat + 4) > 0.60, KOHLE), (lambda p, n: rauschen(p, 0.8, saat + 9) > 0.78, ASCHE))))


def flamme(sz, x, y, z, h, r=1.1, saat=0):
    sz(strang([(x, y, z), (x + 0.4, y + h * 0.3, z), (x - 0.3, y + h * 0.65, z), (x + 0.2, y + h, z)], r, 0.12), stoff("#f58a1e", dunkel=0.5, hell=1.0, eigen=1.0, muster=lambda p, n: 3.6 - (p[..., 1] - y) / h * 5.0), wichtig=1.2)


TISCHE = {}


def tisch(name):
    def deco(f):
        TISCHE[name] = f
        return f
    return deco


# ================================================================== am Feuer

@tisch("grill")
def _(sz):
    """Ein gemauerter Rost: unten Holz und ein Bogen, darauf die Glut, darüber das Gitter."""
    m = mauer(STEIN, 2.5, 5.0)
    sz(ohne(kasten((8, 5.2, 8), (7.8, 5.2, 7.6), 0.25), vereint(kasten((8, 2.6, 14.5), (4.4, 2.8, 4.0)), gedreht(walze((8, 5.2, 12.4), 4.4, 3.6), (8, 5.2, 12.4), x=90))), m)
    for i, (x, y) in enumerate(((5.4, 1.2), (8.0, 1.2), (10.6, 1.2), (6.7, 3.3), (9.3, 3.3))):
        sz(kapsel((x, y, 11.0), (x, y, 14.6), 1.15), FICHTE.mit(muster=maserung(1.2, 2), flecken=((lambda p, n, c=(x, y): (n[..., 2] > 0.6) & (np.hypot(p[..., 0] - c[0], p[..., 1] - c[1]) < 0.85), stoff("#d8b27a", dunkel=0.3, hell=0.98)),)))
    sz(ohne(kasten((8, 11.2, 8), (7.8, 1.0, 7.6), 0.25), kasten((8, 11.6, 8), (6.4, 1.6, 6.2), 0.2)), mauer(STEIN_D, 2.2, 3.4, saat=0.3))
    glutbett(sz, (8, 8), 6.4, 6.2, 10.6)
    for i in range(9):
        sz(kapsel((2.2 + i * 1.45, 12.7, 1.4), (2.2 + i * 1.45, 12.7, 14.6), 0.28), GUSS, wichtig=1.3)
    for z in (2.4, 13.6):
        sz(kasten((8, 12.4, z), (7.4, 0.3, 0.35), 0.1), GUSS)
    # Zange und Spieß lehnen an der Seite
    for k in (-0.3, 0.3):
        sz(kapsel((16.0, 12.0, 6.0 + k), (16.2, 3.0, 7.0 + k * 3), 0.26), GUSS.mit(hell=1.2))


@tisch("cauldron")
def _(sz):
    """Der große Kessel auf drei Beinen über brennenden Scheiten."""
    prof = [(0, 0), (3.6, 0.2), (6.4, 2.2), (7.6, 5.4), (7.3, 8.6), (6.5, 10.2), (7.2, 11.2), (6.5, 11.6), (5.9, 10.4), (0, 9.4)]
    sz(drehkoerper((8, 3.8, 8), prof, 0.2), GUSS.mit(flecken=((lambda p, n: (np.abs(p[..., 1] - 12.6) < 0.35) & (np.hypot(p[..., 0] - 8, p[..., 2] - 8) > 6.8), GUSS.mit(hell=2.0)),)))
    for a in (90, 210, 330):
        w = math.radians(a)
        sz(kapsel((8 + math.cos(w) * 5.4, 5.6, 8 + math.sin(w) * 5.4), (8 + math.cos(w) * 6.6, 0.5, 8 + math.sin(w) * 6.6), 1.0, 0.75), GUSS)
    for k in (-1, 1):
        sz(gedreht(ring((8 + k * 7.6, 11.6, 8), 1.3, 0.4), (8 + k * 7.6, 11.6, 8), z=90), GUSS.mit(hell=1.0))
    for i, a in enumerate((20, 80, 140, 200, 260, 320)):
        w = math.radians(a)
        sz(kapsel((8 + math.cos(w) * 1.2, 1.6 + (i % 2) * 0.5, 8 + math.sin(w) * 1.2), (8 + math.cos(w) * 6.4, 0.9, 8 + math.sin(w) * 6.4), 0.95), FICHTE.mit(muster=maserung(1.2, 0), flecken=((lambda p, n: np.hypot(p[..., 0] - 8, p[..., 2] - 8) < 3.6, KOHLE), (lambda p, n: (np.hypot(p[..., 0] - 8, p[..., 2] - 8) < 4.4) & (rauschen(p, 0.8, 3) > 0.5), GLUT))))
    glutbett(sz, (8, 8), 3.0, 3.0, 0.7, 3, 0.7)


@tisch("stone_oven")
def _(sz):
    """Der Steinofen: Sockel aus Bruchstein, Kuppel, Rauchfang und das glühende Maul."""
    sz(kasten((8, 3.0, 8), (7.9, 3.0, 7.9), 0.25), mauer(STEIN_D, 3.0, 5.4))
    sz(kasten((8, 6.4, 8.4), (8.0, 0.5, 8.2), 0.2), STEIN.mit(hell=0.6))
    maul = vereint(kasten((8, 9.0, 15.0), (3.9, 2.4, 6.0)), gedreht(walze((8, 11.2, 12.0), 3.9, 5.0), (8, 11.2, 12.0), x=90))
    kuppel = weich(0.8, ei((8, 7.0, 7.4), (7.7, 9.0, 7.2)), kasten((8, 10.2, 12.6), (5.6, 3.6, 2.6), 1.0))
    sz(ohne(schnitt(kuppel, halbraum((8, 6.8, 8), (0, -1, 0))), maul), mauer(LEHM, 2.4, 4.4, dunkler=-2.4))
    sz(ohne(schnitt(vereint(kasten((8, 9.0, 15.2), (5.2, 2.5, 0.6), 0.2), gedreht(walze((8, 11.2, 15.2), 5.2, 0.6), (8, 11.2, 15.2), x=90)), halbraum((8, 6.8, 8), (0, -1, 0))), maul), mauer(ZIEGEL, 2.0, 2.0, 0.22, saat=0.4))
    glutbett(sz, (8, 9.6), 3.6, 2.6, 7.2, 5, 0.7)
    flamme(sz, 6.6, 7.6, 9.2, 4.6, 1.0)
    flamme(sz, 9.2, 7.6, 8.8, 5.4, 1.1)
    sz(ohne(kasten((8, 18.4, 5.2), (2.3, 3.8, 2.3), 0.2), kasten((8, 21.4, 5.2), (1.4, 2.0, 1.4))), mauer(ZIEGEL, 1.9, 2.6, 0.2))
    sz(ohne(kasten((8, 21.9, 5.2), (2.8, 0.5, 2.8), 0.15), kasten((8, 21.9, 5.2), (1.4, 2.0, 1.4))), STEIN_D)
    # der Brotschieber lehnt daneben
    sz(vereint(kapsel((15.4, 1.0, 16.4), (13.6, 15.6, 14.4), 0.42), gedreht(kasten((13.2, 18.0, 14.0), (1.7, 2.6, 0.24), 0.2), (13.2, 18.0, 14.0), z=6, x=-8)), HOLZ_HELL)


@tisch("spit")
def _(sz):
    """Der Drehspieß: ein Steinring mit Glut, zwei eiserne Gabeln (der Spieß mit Braten dreht sich als eigenes Modell)."""
    r = ohne(walze((8, 1.7, 8), 7.7, 1.7, 0.5), walze((8, 2.4, 8), 5.6, 3))
    w_ = lambda p, n: np.where(np.abs(((np.arctan2(p[..., 2] - 8, p[..., 0] - 8) / math.tau * 11) % 1.0) - 0.5) > 0.44, -3.4, (rauschen(p, 3.0, 5) - 0.5) * 3.0)
    sz(r, STEIN.mit(muster=w_))
    glutbett(sz, (8, 8), 5.2, 5.2, 0.9, 7, 0.8)
    for i, a in enumerate((15, 75, 140, 215, 290)):
        w = math.radians(a)
        sz(kapsel((8 + math.cos(w) * 0.8, 2.2, 8 + math.sin(w) * 0.8), (8 + math.cos(w) * 4.8, 1.5, 8 + math.sin(w) * 4.8), 0.75), KOHLE.mit(flecken=((lambda p, n: rauschen(p, 0.9, 6) > 0.55, GLUT),)))
    flamme(sz, 7.0, 2.0, 8.4, 4.2, 0.9)
    flamme(sz, 9.6, 2.0, 7.2, 3.4, 0.8)
    for x in (0.6, 15.4):
        sz(kapsel((x, 0.0, 8), (x, 11.6, 8), 0.55), GUSS.mit(hell=0.6))
        for k in (-1, 1):
            sz(strang([(x, 11.4, 8), (x, 12.6, 8 + k * 1.2), (x, 14.4, 8 + k * 1.3)], 0.5), GUSS.mit(hell=0.6))
        sz(walze((x, 0.5, 8), 1.3, 0.5, 0.2), GUSS)


@tisch("spit_rod")
def _(sz):
    """Der Spieß mit einem goldbraunen Ferkel und der Kurbel (liegt waagrecht, Drehachse x durch 13, 8)."""
    y, z = 13.0, 8.0
    sz(kapsel((-1.6, y, z), (17.4, y, z), 0.38), GUSS.mit(hell=1.6))
    sz(vereint(kapsel((17.4, y, z), (17.4, y - 2.6, z), 0.36), kapsel((17.4, y - 2.6, z), (19.6, y - 2.6, z), 0.42)), GUSS.mit(hell=1.0))
    s = SCHWARTE.mit(muster=lambda p, n: (rauschen(p, 1.5, 4) - 0.5) * 2.4)
    sz(weich(1.2, ei((9.2, y, z), (4.4, 2.5, 2.4)), ei((11.4, y - 0.1, z), (2.5, 2.4, 2.3)), ei((5.4, y, z), (2.4, 2.0, 1.9))), s)
    sz(weich(0.6, ei((3.0, y + 0.1, z), (1.9, 1.7, 1.6)), kapsel((2.2, y - 0.1, z), (1.0, y - 0.3, z), 0.95, 0.85)), s)
    for k in (-1, 1):
        sz(gedreht(vieleck((3.6, y + 1.5, z + k * 1.0), [(-0.9, -0.7 * k), (0.9, -0.6 * k), (0.2, 1.4 * k)], 0.24, 0.1), (3.6, y + 1.4, z + k), x=k * 26, z=18), s.mit(hell=-0.6))
        sz(kugel((2.2, y + 0.9, z + k * 1.15), 0.24), SCHWARZ, wichtig=2.2)
        for x in (6.0, 11.6):
            sz(kapsel((x, y - 1.4, z + k * 1.3), (x - 1.0, y - 3.4, z + k * 1.7), 0.85, 0.6), s)


# ================================================================== vorbereiten

@tisch("dough_table")
def _(sz):
    """Der Teigtisch: helle, bemehlte Platte, Teig, Nudelholz, Eier und Mehlsack."""
    schrank(sz, 12.2)
    y = platte_(sz, 12.2, 8.0, 8.0, 0.9, stoff("#dcc7a0", dunkel=0.28, hell=1.0, kuehl=30))
    for x, z, r in ((6.0, 9.6, 3.6), (11.4, 6.0, 2.2), (4.0, 4.4, 1.8)):
        sz(huckelig(ei((x, y + 0.02, z), (r, 0.22, r * 0.8)), 0.12, 0.7), MEHL, kontur=False)
    beutel(sz, MEHL, (12.4, y - 0.1, 4.0), 2.9, 4.4)
    sz.gefaess = None
    for x, z in ((2.4, 3.6), (3.8, 2.8), (4.9, 4.1)):
        sz(ei((x, y + 0.9, z), (0.85, 1.05, 0.85)), stoff("#ecd6b4", dunkel=0.34, hell=1.0, glanz=0.4))


@tisch("mill")
def _(sz):
    """Handmühle und Mörser: zwei Mühlsteine auf einem Eichentisch, vorn läuft das Mehl heraus."""
    gestell(sz, 9.0)
    y = platte_(sz, 9.0, 8.0, 8.0, 0.9)
    sz(walze((6.6, y + 1.3, 7.0), 5.4, 1.3, 0.2), STEIN.mit(muster=lambda p, n: np.where(n[..., 1] > 0.6, np.sin(np.arctan2(p[..., 2] - 7, p[..., 0] - 6.6) * 14) * 1.4, (rauschen(p, 1.2, 3) - 0.5) * 2)))
    sz(huckelig(weich(0.5, ei((6.4, y + 0.6, 12.9), (2.6, 0.7, 1.6)), ei((5.6, y + 0.3, 13.8), (1.8, 0.4, 1.0))), 0.14, 0.7), MEHL)
    # der Mörser
    sz(drehkoerper((13.0, y, 12.4), [(0, 0), (1.7, 0), (1.3, 0.7), (2.4, 2.6), (2.6, 4.2), (2.0, 4.2), (1.7, 2.8), (0, 2.0)], 0.1), STEIN_D.mit(hell=0.8))
    sz(walze((13.0, y + 3.0, 12.4), 1.8, 0.4), stoff("#7a8a3a", dunkel=0.2, hell=0.98, korn=1.8, zelle=0.45))
    sz(kapsel((12.6, y + 2.8, 12.2), (14.6, y + 7.0, 10.6), 0.62, 0.8), HOLZ_HELL)
    # Pfefferkörner, Lorbeer, ein Zimtstrauß
    for x, z in ((10.0, 14.2), (10.8, 13.8), (10.4, 14.9), (9.4, 14.8)):
        sz(kugel((x, y + 0.3, z), 0.36), SCHWARZ, wichtig=1.6)
    blatt(sz, (13.8, y + 0.4, 6.6), 3.0, 1.2, dreh=40)
    blatt(sz, (14.0, y + 0.5, 4.8), 2.6, 1.1, dreh=-20)


@tisch("mill_stone")
def _(sz):
    """Der Läuferstein mit Trichter und Kurbel (dreht sich um die Achse durch 6,6 / 7)."""
    y = 13.4
    f = ohne(walze((6.6, y + 1.2, 7.0), 5.2, 1.2, 0.25), walze((6.6, y + 2.0, 7.0), 1.5, 2))
    sz(f, STEIN.mit(hell=0.6, muster=lambda p, n: np.where((n[..., 1] > 0.6) & (np.abs(np.hypot(p[..., 0] - 6.6, p[..., 2] - 7) - 3.6) < 0.35), -2.2, (rauschen(p, 1.2, 8) - 0.5) * 2)))
    sz(huckelig(ei((6.6, y + 1.9, 7.0), (1.5, 0.7, 1.5)), 0.2, 0.5), stoff("#d8a84a", dunkel=0.24, hell=1.0, korn=1.6, zelle=0.5))
    sz(kapsel((10.4, y + 2.0, 7.0), (10.4, y + 6.0, 7.0), 0.55, 0.62), HOLZ_DUNKEL)
    sz(walze((10.4, y + 2.4, 7.0), 0.9, 0.3, 0.1), GUSS)


@tisch("churn")
def _(sz):
    """Butterfass (links) und Käsepresse (rechts)."""
    x, z = 5.0, 9.4
    dauben = lambda p, n: np.where(np.abs(np.sin(np.arctan2(p[..., 2] - z, p[..., 0] - x) * 6)) < 0.13, -2.6, 0.0) + maserung(0.9, 1)(p, n)
    reif = lambda p, n: (np.abs(p[..., 1] - 2.4) < 0.6) | (np.abs(p[..., 1] - 7.0) < 0.55) | (np.abs(p[..., 1] - 11.4) < 0.5)
    sz(drehkoerper((x, 0, z), [(0, 0), (4.6, 0), (4.7, 0.6), (3.2, 12.6), (2.4, 12.6), (2.4, 12.0), (0, 12.0)], 0.12), HOLZ_HELL.mit(muster=dauben, flecken=((reif, GUSS.mit(hell=1.0)),)))
    sz(walze((x, 12.9, z), 3.0, 0.5, 0.15), HOLZ)
    # die Käsepresse: Rahmen, Bank, Laib unter dem Brett
    px, pz = 12.2, 6.0
    sz(kasten((px, 1.0, pz), (3.6, 1.0, 5.2), 0.2), EICHE.mit(muster=dielen(2.4, 0, 1.0)))
    for k in (-1, 1):
        sz(kasten((px, 8.4, pz + k * 4.4), (1.0, 7.4, 0.7), 0.15), balken(EICHE_D))
    sz(kasten((px, 15.2, pz), (1.3, 0.9, 5.4), 0.2), balken(EICHE_D, 2))
    sz(walze((px, 3.4, pz), 3.0, 1.5, 0.3), KAESE_HELL)
    sz(ohne(walze((px, 3.6, pz), 3.3, 1.7, 0.1), walze((px, 3.6, pz), 2.95, 3)), HOLZ_HELL.mit(muster=lambda p, n: np.where(np.abs(np.sin(np.arctan2(p[..., 2] - pz, p[..., 0] - px) * 9)) < 0.2, -3, 0)))
    sz(kasten((px, 2.2, 12.0), (1.4, 0.3, 1.4), 0.2), HOLZ)
    # Milchkanne
    sz(drehkoerper((11.8, 0, 13.6), [(0, 0), (1.9, 0), (2.1, 0.6), (2.0, 3.6), (1.1, 4.8), (1.2, 5.8), (0, 5.8)], 0.12), ZINN)


@tisch("churn_dasher")
def _(sz):
    """Der Stampfer des Butterfasses (geht auf und ab)."""
    sz(kapsel((5.0, 11.0, 9.4), (5.0, 21.5, 9.4), 0.55), HOLZ)
    sz(walze((5.0, 21.4, 9.4), 0.95, 0.5, 0.3), HOLZ_DUNKEL)


@tisch("press_screw")
def _(sz):
    """Schraube und Druckbrett der Käsepresse (senkt sich)."""
    px, pz = 12.2, 6.0
    sz(walze((px, 5.8, pz), 2.8, 0.5, 0.1), HOLZ_HELL)
    sz(walze((px, 11.6, pz), 0.85, 5.6), HOLZ_DUNKEL.mit(muster=lambda p, n: np.where(np.sin(p[..., 1] * 4.2 + np.arctan2(p[..., 2] - pz, p[..., 0] - px)) > 0.2, 1.4, -2.4)))
    sz(kapsel((px - 3.4, 17.0, pz), (px + 3.4, 17.0, pz), 0.5), HOLZ)


@tisch("fish_table")
def _(sz):
    """Der Fischtisch: Steinplatte mit Ablaufrinne, ein Fisch, Messer, Zitrone und der Eimer."""
    gestell(sz, 11.2, 6.9, 6.7)
    y = platte_(sz, 11.2, 7.9, 7.7, 0.6, EICHE)
    sz(ohne(kasten((8, y + 0.7, 8), (7.7, 0.7, 7.5), 0.3), kasten((8, y + 1.5, 8), (6.9, 0.45, 6.7), 0.2)), stoff("#a9b0b4", dunkel=0.22, hell=0.96, korn=0.8, zelle=1.4, glanz=0.4, kuehl=250))
    o = y + 1.05
    from speisen_oberwelt import FORELLE, FORELLE_BAUCH
    fisch(sz, (8.4, o - 0.1, 7.0), 11.6, FORELLE, FORELLE_BAUCH, dreh=-10, punkte=True) if False else fisch(sz, (8.4, o - 0.1, 7.0), 11.6, FORELLE, FORELLE_BAUCH, dreh=-10)
    zitronenscheibe(sz, (3.2, o + 0.3, 11.8), 1.3, 0.4)
    zitronenscheibe(sz, (4.4, o + 0.7, 12.8), 1.3, 0.4, x=16)
    rng = random.Random(4)
    for i in range(12):
        sz(kasten((3 + rng.random() * 9, o + 0.12, 3 + rng.random() * 9), (0.26, 0.08, 0.26), 0.05), SILBER.mit(hell=1.0), wichtig=1.6, kontur=False)
    # der Eimer unten mit Schwänzen
    sz(drehkoerper((8, 3.9, 8.4), [(0, 0), (2.6, 0), (3.4, 5.6), (2.8, 5.6), (2.4, 4.4), (0, 4.4)], 0.1), HOLZ.mit(muster=lambda p, n: np.where(np.abs(np.sin(np.arctan2(p[..., 2] - 8.4, p[..., 0] - 8) * 6)) < 0.14, -2.6, 0)))
    for k in (-1, 0.4, 1.3):
        sz(vieleck((8 + k * 1.3, 9.6, 8.2 + k * 0.4), [(-0.9, 0.9), (0, -0.9), (0.9, 0.9)], 0.3) if False else gedreht(ei((8 + k * 1.2, 9.2, 8.4), (0.9, 1.6, 0.4)), (8 + k * 1.2, 8.4, 8.4), z=k * 18), FORELLE)


@tisch("confectionery")
def _(sz):
    """Der Zuckerbäckertisch: weißes Tuch, ein Blech Lebkuchenherzen, Spritzbeutel, Gläser mit kandierten Früchten und ein Kupferkessel."""
    gestell(sz, 12.0)
    y = platte_(sz, 12.0, 8.0, 8.0, 0.9)
    tuch = stoff("#ece2cc", dunkel=0.36, hell=1.0, kuehl=40, muster=lambda p, n: np.where((p[..., 1] < y - 2.2) & (np.sin(p[..., 0] * 2.6) + np.sin(p[..., 2] * 2.6) > 1.1), -2.4, (rauschen(p, 2.0, 5) - 0.5) * 0.8), flecken=((lambda p, n: np.abs(p[..., 1] - y + 2.6) < 0.35, stoff("#b8443a", dunkel=0.2)),))
    sz(gewellt(schnitt(kasten((8, y - 1.0, 8), (8.3, 1.5, 8.3), 0.4), kasten((8, y - 1.0, 8), (8.3, 1.6, 8.3))), (8, 0, 8), 0.12, 16) if False else kasten((8, y - 1.5, 8), (8.3, 1.8, 8.3), 0.35), tuch)
    o = y + 0.3
    lebk = stoff("#8e4d24", dunkel=0.15, hell=0.94, korn=0.6, kuehl=5)
    sz(kasten((5.4, o + 0.3, 10.4), (4.6, 0.3, 4.2), 0.2), GUSS.mit(hell=1.4))
    for i in range(6):
        x, z = 2.8 + (i % 3) * 2.7, 8.6 + (i // 3) * 3.6
        herz = weich(0.3, ei((x - 0.55, o + 0.9, z - 0.3), (0.85, 0.4, 0.85)), ei((x + 0.55, o + 0.9, z - 0.3), (0.85, 0.4, 0.85)), ei((x, o + 0.9, z + 0.5), (0.7, 0.4, 0.95)))
        sz(herz, lebk.mit(flecken=((lambda p, n, c=(x, z): (n[..., 1] > 0.5) & (np.abs(np.hypot(p[..., 0] - c[0], p[..., 2] - c[1]) - 1.0) < 0.2), SAHNE),)))
        sz(kugel((x, o + 1.3, z), 0.26), stoff(("#d8303c", "#3c8a3c", "#e8b030")[i % 3], dunkel=0.2, hell=1.0), wichtig=1.8)
    for i, (x, z, c) in enumerate(((2.8, 3.4, "#d8303c"), (6.2, 2.8, "#f0a02a"), (9.6, 3.2, "#7c3c9a"))):
        sz(walze((x, o + 1.9, z), 1.45, 1.9, 0.4), stoff(c, dunkel=0.2, hell=1.0, glanz=1.0, korn=1.6, zelle=0.9))
        sz(walze((x, o + 4.1, z), 1.2, 0.4, 0.1), HOLZ_HELL)
    # der Kupferkessel mit Zuckerguss, der Spritzbeutel
    sz(drehkoerper((13.0, o, 5.0), [(0, 0), (1.6, 0), (2.7, 1.6), (2.9, 3.4), (2.4, 3.4), (2.2, 2.6), (0, 2.6)], 0.1), KUPFER)
    sz(huckelig(ei((13.0, o + 2.9, 5.0), (2.2, 0.6, 2.2)), 0.1, 1), SAHNE)
    sz(kapsel((13.0, o + 3.0, 5.2), (14.6, o + 7.0, 3.6), 0.4), HOLZ_HELL)
    sz(kapsel((11.6, o + 0.9, 13.2), (14.4, o + 1.1, 10.6), 0.45, 1.35), SAHNE)
    sz(kapsel((11.2, o + 0.7, 13.6), (11.7, o + 0.9, 13.1), 0.2, 0.42), ZINN)


@tisch("cooling_barrel")
def _(sz):
    """Das Kühlfass: ein halbes Fass voll Eis und Stroh, darin Flaschen, Butter und ein Glas."""
    x, z = 8, 8
    dauben = lambda p, n: np.where(np.abs(np.sin(np.arctan2(p[..., 2] - z, p[..., 0] - x) * 8)) < 0.11, -2.8, 0.0) + maserung(1.0, 1)(p, n)
    reif = lambda p, n: ((np.abs(p[..., 1] - 2.0) < 0.7) | (np.abs(p[..., 1] - 9.4) < 0.7)) & (np.hypot(p[..., 0] - x, p[..., 2] - z) > 6.6)
    sz(drehkoerper((x, 0, z), [(0, 0), (6.8, 0), (7.7, 5.6), (7.5, 11.6), (6.6, 11.6), (6.6, 9.4), (0, 9.4)], 0.15), EICHE.mit(muster=dauben, flecken=((reif, GUSS.mit(hell=1.2)),)))
    sz(huckelig(ring((8, 11.0, 8), 6.0, 0.9, 0.9), 0.5, 0.8, 4), STROH)
    rng = random.Random(6)
    for i in range(26):
        px, pz = ort(rng, 5.0)
        g = 0.9 + rng.random() * 0.7
        sz(gedreht(kasten((px, 10.0 + rng.random() * 1.2, pz), (g, g * 0.8, g), 0.2), (px, 10.4, pz), y=rng.random() * 90, x=rng.random() * 40 - 20), EIS.mit(hell=rng.random() * 1.6 - 0.8))
    for px, pz, s, k, n_ in ((5.0, 6.0, stoff("#2c5a3a", dunkel=0.12, hell=0.95, glanz=1.0), stoff("#b8322a", dunkel=0.2), 12), (10.6, 5.2, stoff("#6a3a1c", dunkel=0.12, hell=0.95, glanz=1.0), HOLZ_HELL, -14)):
        sz(gedreht(drehkoerper((px, 9.6, pz), [(0, 0), (1.6, 0), (1.6, 4.2), (0.7, 5.6), (0.7, 8.0), (0, 8.0)], 0.12), (px, 9.6, pz), z=n_, x=8), s)
        sz(gedreht(walze((px, 17.9, pz), 0.75, 0.6, 0.1), (px, 9.6, pz), z=n_, x=8), k)
    sz(gedreht(kasten((9.8, 12.2, 10.6), (2.4, 1.1, 1.5), 0.25), (9.8, 12.2, 10.6), y=-24, x=6), BUTTER)
    sz(walze((5.2, 12.6, 10.8), 1.8, 1.9, 0.3), stoff("#f0e4d0", dunkel=0.36, hell=1.0, glanz=0.8))
    sz(walze((5.2, 14.7, 10.8), 1.5, 0.35, 0.1), TON)


@tisch("juice_press")
def _(sz):
    """Die Saftpresse: ein Lattenkorb zwischen zwei Pfosten, vorn läuft der Saft in den Krug."""
    sz(kasten((8, 1.6, 8), (7.6, 1.0, 6.4), 0.2), EICHE.mit(muster=dielen(3.2, 0, 1.0)))
    for a in (-6.4, 6.4):
        for b in (-5.2, 5.2):
            sz(kasten((8 + a, 0.6, 8 + b), (0.9, 0.6, 0.9), 0.1), EICHE_D)
    for k in (-1, 1):
        sz(kasten((8 + k * 6.6, 10.6, 7.4), (0.9, 8.4, 1.3), 0.15), balken(EICHE_D))
    sz(kasten((8, 18.6, 7.4), (8.0, 1.2, 1.6), 0.25), balken(EICHE_D, 0))
    latten = lambda p, n: np.where(np.abs(np.sin(np.arctan2(p[..., 2] - 7.4, p[..., 0] - 8) * 9)) < 0.22, -4.5, 0.6)
    sz(ohne(walze((8, 6.6, 7.4), 4.9, 4.0, 0.1), walze((8, 7.4, 7.4), 4.1, 4.4)), HOLZ_HELL.mit(muster=latten, flecken=((lambda p, n: (np.abs(p[..., 1] - 4.2) < 0.45) | (np.abs(p[..., 1] - 9.2) < 0.45), GUSS.mit(hell=1.2)),)))
    rng = random.Random(3)
    for i in range(11):
        x, z = ort(rng, 3.0, (8, 7.4))
        sz(kugel((x, 9.4 + rng.random() * 0.8, z), 1.15), APFEL.mit(hell=rng.random() - 0.5))
    sz(ohne(walze((8, 2.9, 7.4), 5.8, 0.5, 0.2), walze((8, 3.4, 7.4), 5.2, 0.5)), HOLZ)
    sz(kasten((8, 2.6, 14.0), (1.0, 0.35, 1.6), 0.15), HOLZ)
    sz(vereint(kapsel((8, 2.9, 13.4), (8, 2.8, 15.4), 0.42), kapsel((8, 2.8, 15.5), (8, 0.6, 15.7), 0.32)), stoff("#e8a83a", dunkel=0.24, hell=1.0, glanz=1.0, kuehl=15), wichtig=1.6)
    aepfelchen(sz, (13.6, 2.6, 12.6), 0.9)
    aepfelchen(sz, (2.8, 2.6, 13.0), 0.85, stoff("#b8c83e", dunkel=0.22, hell=1.0, glanz=0.8, kuehl=120))


@tisch("juice_screw")
def _(sz):
    """Schraube, Querholz und Pressdeckel der Saftpresse (dreht und senkt sich, Achse durch 8 / 7,4)."""
    sz(walze((8, 11.6, 7.4), 3.9, 0.7, 0.15), HOLZ)
    sz(walze((8, 17.4, 7.4), 1.05, 5.4), HOLZ_DUNKEL.mit(muster=lambda p, n: np.where(np.sin(p[..., 1] * 3.6 + np.arctan2(p[..., 2] - 7.4, p[..., 0] - 8)) > 0.2, 1.5, -2.6)))
    sz(kapsel((3.0, 22.2, 7.4), (13.0, 22.2, 7.4), 0.62), HOLZ)
    sz(walze((8, 22.2, 7.4), 1.4, 0.9, 0.2), HOLZ_DUNKEL)


@tisch("herb_table")
def _(sz):
    """Der Kräutertisch: Kessel auf dem Kohlebecken, Kräuterbündel am Balken, Krüge und Honigtopf."""
    gestell(sz, 10.4)
    y = platte_(sz, 10.4, 8.0, 8.0, 0.9)
    for x in (0.9, 15.1):
        sz(kasten((x, y + 6.4, 2.0), (0.7, 6.4, 0.7), 0.12), balken(EICHE_D))
    sz(kasten((8, y + 12.6, 2.0), (8.0, 0.7, 0.9), 0.15), balken(EICHE_D, 0))
    for i, (x, s) in enumerate(((3.2, MINZE), (6.4, stoff("#8a6ab8", dunkel=0.2, hell=1.0, kuehl=280)), (9.6, KRAUT), (12.8, stoff("#c8b04a", dunkel=0.22, hell=1.0, kuehl=60)))):
        sz(huckelig(drehkoerper((x, y + 6.6, 2.4), [(0, 0), (1.5, 0.6), (1.7, 2.4), (0.7, 4.4), (0.35, 5.4), (0, 5.4)], 0.2), 0.45, 0.7, i), s)
        sz(ring((x, y + 11.0, 2.4), 0.62, 0.28), BAND)
    # Kohlebecken und kupferner Kessel
    sz(ohne(walze((5.2, y + 1.0, 8.4), 3.4, 1.0, 0.2), walze((5.2, y + 1.6, 8.4), 2.8, 1)), GUSS)
    glutbett(sz, (5.2, 8.4), 2.4, 2.4, y + 1.0, 8, 0.6)
    sz(drehkoerper((5.2, y + 2.3, 8.4), [(0, 0), (2.4, 0), (3.2, 1.6), (3.0, 3.6), (1.6, 4.8), (1.6, 5.2), (0, 5.2)], 0.15), KUPFER)
    sz(vereint(walze((5.2, y + 7.8, 8.4), 1.7, 0.35, 0.15), kugel((5.2, y + 8.6, 8.4), 0.55)), KUPFER.mit(hell=0.8))
    sz(strang([(7.8, y + 4.4, 9.4), (9.6, y + 5.4, 10.2), (10.4, y + 7.0, 10.6)], 0.7, 0.42), KUPFER)
    sz(bogen((5.2, y + 6.8, 8.4), 3.3, 10, 170, 0.36, n=12, achse="z"), GUSS)
    # Honigtopf, zwei Becher, Orange
    sz(drehkoerper((12.4, y, 6.4), [(0, 0), (1.8, 0), (2.4, 1.6), (2.0, 3.6), (2.2, 4.2), (1.6, 4.2), (0, 3.6)], 0.12), TON.mit(flecken=((lambda p, n: p[..., 1] > y + 3.0, GLASUR),)))
    sz(walze((12.4, y + 3.9, 6.4), 1.5, 0.3), HONIG)
    for x, z in ((10.4, 13.0), (13.6, 12.0)):
        sz(ohne(drehkoerper((x, y, z), [(0, 0), (1.3, 0), (1.6, 3.2), (0, 3.2)], 0.1), walze((x, y + 2.8, z), 1.2, 1.0)), ZINN)
        sz(walze((x, y + 2.2, z), 1.2, 0.3), stoff("#8c1a2c", dunkel=0.12, hell=0.96, glanz=1.0))
    blatt(sz, (3.4, y + 0.4, 13.4), 3.0, 1.4, dreh=20, s=MINZE)
    blatt(sz, (6.6, y + 0.4, 13.8), 2.8, 1.3, dreh=150, s=MINZE)


# ================================================================== die drei alten Kochstellen in neuem Gewand

def _herd(sz, brennt: bool):
    m = mauer(ZIEGEL, 2.1, 4.2, 0.24)
    tuer = vereint(kasten((8, 5.6, 15.6), (3.4, 2.6, 1.6), 0.3), gedreht(walze((8, 8.2, 15.6), 3.4, 1.6), (8, 8.2, 15.6), x=90))
    sz(ohne(kasten((8, 6.6, 8.2), (7.8, 6.6, 7.6), 0.25), tuer), m)
    sz(kasten((8, 0.7, 8.2), (8.0, 0.7, 7.9), 0.2), STEIN_D)
    # die Feuertür aus Eisen mit Schlitzen
    schlitze = [kasten((8 + dx, 5.0, 16.0), (0.35, 1.7, 1.2), 0.1) for dx in (-2.1, -1.05, 0, 1.05, 2.1)]
    sz(ohne(schnitt(dicker(tuer, -0.15), kasten((8, 7, 15.4), (5, 6, 0.55))), *schlitze), GUSS.mit(hell=0.8))
    if brennt:
        sz(kasten((8, 5.2, 14.5), (2.9, 2.2, 0.3)), GLUT.mit(hell=1.0))
    else:
        sz(kasten((8, 5.2, 14.5), (2.9, 2.2, 0.3)), KOHLE)
    sz(kasten((4.3, 6.2, 16.3), (0.5, 1.8, 0.35), 0.1), GUSS)
    sz(kugel((11.0, 6.2, 16.4), 0.55), MESSING, wichtig=1.4)
    # die Herdplatte mit Messingstange
    sz(kasten((8, 13.7, 8.3), (8.0, 0.55, 8.0), 0.2), GUSS.mit(hell=0.4, flecken=((lambda p, n: (n[..., 1] > 0.6) & ((np.abs(np.hypot(p[..., 0] - 4.6, p[..., 2] - 10.4) - 3.0) < 0.2) | (np.abs(np.hypot(p[..., 0] - 11.4, p[..., 2] - 5.2) - 3.4) < 0.2)), GUSS.mit(hell=-1.6)),)))
    sz(kapsel((1.6, 12.4, 17.0), (14.4, 12.4, 17.0), 0.34), MESSING)
    for x in (2.0, 14.0):
        sz(kapsel((x, 12.4, 16.0), (x, 12.4, 17.0), 0.3), MESSING)
    # hinten rechts der Kupfertopf, vorn links die Pfanne
    y, r = topf(sz, 3.4, 4.4, KUPFER, ZINN, MESSING, m=(11.4, 14.2, 5.2))
    fluessig(sz, y, r, stoff("#c8742c", dunkel=0.18, hell=1.0, glanz=0.7), m=(11.4, 14.2, 5.2))      # (der Löffel bewegt sich und ist ein eigenes Teil)
    y = pfanne(sz, 3.1, 1.3, m=(4.6, 14.2, 10.4), winkel=20)
    spiegelei(sz, (4.6, y, 10.4), 2.1)
    # der Rauchfang hinten
    sz(ohne(kasten((3.4, 18.6, 2.6), (1.7, 4.6, 1.7), 0.15), kasten((3.4, 23.2, 2.6), (0.9, 1.6, 0.9))), mauer(ZIEGEL, 1.8, 2.6, 0.2))


@tisch("kitchen_stove")
def _(sz):
    """Der Küchenherd: Ziegel, eiserne Platte, Messingstange, Kupfertopf und Pfanne."""
    _herd(sz, False)


@tisch("kitchen_stove_lit")
def _(sz):
    _herd(sz, True)


def _backofen(sz, brennt: bool):
    sz(kasten((8, 2.0, 8), (7.9, 2.0, 7.9), 0.2), mauer(STEIN, 2.0, 4.6))
    sz(kasten((8, 4.3, 8), (7.7, 0.4, 7.7), 0.15), balken(EICHE_D, 0))
    maul = vereint(kasten((8, 6.6, 14.6), (3.2, 2.0, 6.0)), gedreht(walze((8, 8.4, 12.0), 3.2, 5.0), (8, 8.4, 12.0), x=90))
    kuppel = weich(0.8, ei((8, 4.4, 7.8), (7.3, 9.4, 7.0)), kasten((8, 7.4, 13.0), (4.6, 2.9, 2.2), 1.0))
    sz(ohne(schnitt(kuppel, halbraum((8, 4.6, 8), (0, -1, 0))), maul), LEHM.mit(muster=lambda p, n: (rauschen(p, 2.2, 5) - 0.5) * 3.2 + np.where(np.abs(rauschen(p, 3.2, 9) - 0.5) < 0.02, -2.6, 0)))
    sz(ohne(schnitt(gedreht(ring((8, 8.4, 15.0), 3.7, 0.75), (8, 8.4, 15.0), x=90), halbraum((8, 8.2, 8), (0, -1, 0))), kasten((8, 6, 8), (0.1, 0.1, 0.1))), mauer(ZIEGEL, 1.4, 1.4, 0.2))
    for k in (-1, 1):
        sz(kasten((8 + k * 3.7, 6.5, 15.0), (0.75, 2.0, 0.75), 0.15), mauer(ZIEGEL, 1.4, 1.6, 0.2))
    if brennt:
        glutbett(sz, (8, 9.6), 2.8, 2.6, 5.2, 5, 0.6)
        flamme(sz, 6.8, 5.6, 9.2, 3.8, 0.9)
        flamme(sz, 9.2, 5.6, 8.6, 4.6, 1.0)
    else:
        sz(huckelig(kasten((8, 5.0, 9.6), (2.8, 0.4, 2.6), 0.3), 0.3, 0.8), ASCHE)
        sz(ohne(kasten((8, 7.4, 6.4), (3.0, 3.2, 0.4))), KOHLE)
    laib(sz, (8, 4.7, 13.4), 2.2, 1.6, 1.8, KRUSTE.mit(hell=0.4), schnitte=2) if not brennt else None
    sz(ohne(walze((8, 14.6, 6.4), 1.7, 2.0, 0.2), walze((8, 16.2, 6.4), 1.0, 1.4)), LEHM.mit(hell=-0.8))
    sz(vereint(kasten((13.4, 5.2, 14.6), (1.2, 0.5, 1.0), 0.2), kapsel((13.4, 5.4, 14.6), (13.4, 9.6, 13.2), 0.3)), HOLZ)


@tisch("bake_oven")
def _(sz):
    """Der Backofen: eine kleine Lehmkuppel, im Maul ein Laib oder das Feuer."""
    _backofen(sz, False)


@tisch("bake_oven_lit")
def _(sz):
    _backofen(sz, True)


@tisch("cutting_board")
def _(sz):
    """Das Schneidebrett: Hackbrett mit Messer, Karotte, Zwiebel, Kräutern und Salz."""
    y = brett(sz, 7.2, 5.2, 1.5, HOLZ, griff=True)
    sz(gedreht(kasten((8.6, y + 0.32, 5.4), (3.6, 0.16, 1.0), 0.1), (8.6, y, 5.4), y=10), SILBER)
    sz(gedreht(kasten((3.6, y + 0.5, 5.4), (1.7, 0.5, 0.55), 0.2), (8.6, y, 5.4), y=10), HOLZ_DUNKEL)
    sz(kapsel((3.6, y + 0.9, 10.8), (7.4, y + 0.8, 11.4), 0.95, 0.6), KAROTTE)
    for i in range(4):
        scheibe(sz, (8.4 + i * 0.9, y + 0.5, 11.2 + (i % 2) * 0.5), 0.7, 0.4, KAROTTE, z=20 + i * 14, y=i * 30)
    sz(ohne(ei((12.4, y + 1.0, 8.4), (1.5, 1.3, 1.5)), halbraum((12.4, y + 1.0, 9.0), (0, 0, -1))) if False else schnitt(ei((12.4, y + 1.0, 8.2), (1.5, 1.4, 1.5)), halbraum((12.4, y, 8.8), (0, 0, 1))), ZWIEBEL_ROT.mit(flecken=((lambda p, n: n[..., 2] > 0.6, ZWIEBEL.mit(muster=lambda p, n: np.sin(np.hypot(p[..., 0] - 12.4, p[..., 1] - y - 1.0) * 6) * 1.4)),)))
    kraeuter(sz, [(4.0 + (i % 4) * 0.7, 7.6 + (i // 4) * 0.7) for i in range(12)], y + 0.4, gross=0.62)
    sz(drehkoerper((13.4, y, 11.6), [(0, 0), (0.9, 0), (1.1, 1.0), (0.7, 1.8), (0, 1.8)], 0.1), TON)
    sz(ei((13.4, y + 1.7, 11.6), (0.7, 0.3, 0.7)), SALZ)


# ================================================================== Möbel

PLATTE = stoff("#b9a88e", dunkel=0.24, hell=0.98, korn=0.8, zelle=1.6, glanz=0.3, kuehl=280)
FRONT = stoff("#8a5a30", dunkel=0.15, hell=0.88, kuehl=20)


def _tueren(sz, x0, x1, y0, y1, z, zwei=True, richtung=1):
    """Kassettentüren mit eisernen Griffen auf der Vorderseite (z zeigt nach vorn)."""
    mitte = (x0 + x1) / 2
    felder = ((x0, mitte - 0.2), (mitte + 0.2, x1)) if zwei else ((x0, x1),)
    for i, (a, b) in enumerate(felder):
        cx, cy, hx, hy = (a + b) / 2, (y0 + y1) / 2, (b - a) / 2 - 0.25, (y1 - y0) / 2
        sz(ohne(kasten((cx, cy, z), (hx, hy, 0.45), 0.12), kasten((cx, cy, z + 0.55), (hx - 1.0, hy - 1.0, 0.4), 0.1)), balken(FRONT.mit(hell=0.5)))
        sz(kasten((cx, cy, z - 0.05), (hx - 0.9, hy - 0.9, 0.3), 0.1), FRONT.mit(hell=-0.4, muster=dielen(1.9, 0, 0.9, 0.14)))
        gx = b - 1.1 if (i == 0) == zwei else a + 1.1
        sz(vereint(kasten((gx, cy, z + 0.75), (0.3, 1.0, 0.25), 0.1), kasten((gx, cy, z + 0.5), (0.5, 0.3, 0.2), 0.05)), GUSS.mit(hell=1.2), wichtig=1.4)


def _unterschrank(sz, form):
    """Unterschrank mit Steinplatte, 16 hoch: gerade, Innenecke (inner_…) oder Außenecke (outer_…). Vorn ist Süden."""
    korpus = FRONT.mit(hell=-0.8, muster=dielen(4.0, 0, 0.9, 0.16))
    if form == "straight":
        sz(kasten((8, 7.6, 7.2), (8.0, 6.4, 7.2), 0.05), korpus)
        sz(kasten((8, 0.7, 6.6), (8.0, 0.7, 6.6)), EICHE_D)
        sz(kasten((8, 12.6, 14.5), (7.8, 1.1, 0.35), 0.1), balken(FRONT.mit(hell=0.4), 0))
        sz(kasten((8, 12.6, 15.0), (1.1, 0.3, 0.3), 0.1), GUSS.mit(hell=1.2), wichtig=1.4)
        _tueren(sz, 0.2, 15.8, 1.6, 11.2, 14.5)
        sz(kasten((8, 14.9, 8.0), (8.0, 1.1, 7.9), 0.15), PLATTE)
        return
    if form.startswith("inner"):
        # die Ecke im Raum: hinten und an einer Seite voll, vorn nur ein Stück Front
        s = -1 if form.endswith("left") else 1          # auf welcher Seite der andere Schenkel nach vorn läuft
        sz(kasten((8, 7.6, 7.2), (8.0, 6.4, 7.2), 0.05), korpus)
        sz(kasten((8 + s * 0.8, 7.6, 8.0), (7.2, 6.4, 8.0), 0.05), korpus)
        sz(kasten((8, 0.7, 6.6), (8.0, 0.7, 6.6)), EICHE_D)
        sz(kasten((8, 14.9, 8.0), (8.0, 1.1, 8.0), 0.05), PLATTE)
        return
    s = -1 if form.endswith("left") else 1              # an dieser Seite läuft die Platte um die Ecke
    q = schnitt(kasten((8 - s * 0.8, 7.6, 7.2), (7.2, 6.4, 7.2), 0.05), kasten((8, 8, 8), (8, 8, 8)))
    sz(q, korpus)
    sz(kasten((8 - s * 1.4, 0.7, 6.6), (6.6, 0.7, 6.6)), EICHE_D)
    sz(kasten((8 - s * 0.1, 14.9, 7.95), (7.9, 1.1, 7.95), 0.15), PLATTE)
    x0, x1 = (0.2, 14.0) if s > 0 else (2.0, 15.8)
    _tueren(sz, x0, x1, 1.6, 13.4, 14.5, zwei=False)
    # die zweite Front zur Seite
    f = Szene()
    _tueren(f, 0.4, 14.2, 1.6, 13.4, 14.5, zwei=False)
    for t_ in f.teile:
        fm, st_ = t_.form, t_.stoff
        d = lambda p, g=fm, s=s: g(np.stack([p[..., 2], p[..., 1], (p[..., 0] if s > 0 else 16 - p[..., 0])], -1).astype(np.float32))
        sz(d, FRONT.mit(hell=0.2, muster=maserung(1.0, 1)) if st_ is not None else st_)


for _f in ("straight", "inner_left", "inner_right", "outer_left", "outer_right"):
    TISCHE["counter_" + _f] = (lambda f: lambda sz: _unterschrank(sz, f))(_f)


@tisch("wall_cabinet")
def _(sz):
    """Der Hängeschrank: zwei Kassettentüren, oben ein Kranz, unten eine Leiste mit Haken und Tassen."""
    sz(kasten((8, 9.6, 4.0), (7.9, 6.0, 4.0), 0.1), FRONT.mit(hell=-0.8, muster=dielen(4.0, 0, 0.9, 0.16)))
    sz(kasten((8, 15.6, 4.3), (8.0, 0.55, 4.5), 0.2), balken(FRONT.mit(hell=0.6), 0))
    _tueren(sz, 0.3, 15.7, 4.2, 14.8, 8.1)
    sz(kasten((8, 3.2, 4.0), (7.9, 0.4, 3.9), 0.1), balken(FRONT.mit(hell=0.4), 0))
    for i, x in enumerate((3.0, 6.4, 9.8, 13.2)):
        sz(kapsel((x, 3.0, 6.6), (x, 2.0, 6.6), 0.24), GUSS)
        if i != 2:
            sz(ohne(walze((x, 1.1, 6.6), 1.05, 1.0, 0.2), walze((x, 0.4, 6.6), 0.7, 1.0)), (KUPFER, TON, KUPFER, ZINN)[i])


@tisch("spice_shelf")
def _(sz):
    """Das Wandregal: zwei Bretter (was darauf steht, stellt man selbst hin)."""
    for y in (2.4, 9.8):
        sz(kasten((8, y, 3.4), (7.8, 0.55, 3.4), 0.15), balken(EICHE, 0))
        sz(kasten((8, y + 1.0, 6.5), (7.8, 0.35, 0.25), 0.08), balken(EICHE_D, 0))
    for x in (0.8, 15.2):
        sz(kasten((x, 7.6, 0.6), (0.6, 7.4, 0.6), 0.1), balken(EICHE_D))
        for y in (2.0, 9.4):
            sz(vieleck((x, y - 1.2, 2.6), [(-0.4, -2.2), (0.4, -2.2), (0.4, 2.2), (-0.4, 2.2)], 1.0) if False else schnitt(kasten((x, y - 1.6, 2.6), (0.42, 1.6, 2.6)), halbraum((x, y - 3.0, 1.2), (0, -1, 0.95))), balken(EICHE_D))


@tisch("pot_rack")
def _(sz):
    """Hängetöpfe: ein Eisenrahmen an Ketten, daran Kupfertopf, Pfanne, Kelle und Knoblauch."""
    for z in (4.0, 12.0):
        sz(kasten((8, 10.0, z), (7.6, 0.35, 0.35), 0.1), GUSS.mit(hell=0.8))
    for x in (0.8, 8.0, 15.2):
        sz(kasten((x, 10.0, 8.0), (0.35, 0.35, 4.2), 0.1), GUSS.mit(hell=0.8))
    for x in (1.2, 14.8):
        for z in (4.0, 12.0):
            for i in range(3):
                sz(gedreht(ring((x, 11.4 + i * 1.8, z), 0.62, 0.24, 1.0), (x, 11.4 + i * 1.8, z), x=90, y=(i % 2) * 90), GUSS.mit(hell=1.2))
    def haken(x, z):
        sz(kapsel((x, 10.0, z), (x, 8.8, z), 0.22), GUSS)
    haken(3.6, 12)
    sz(ohne(walze((3.6, 4.6, 12.0), 2.9, 2.2, 0.4), walze((3.6, 3.4, 12.0), 2.3, 2.2)), KUPFER)
    sz(vereint(kapsel((3.6, 6.8, 12.0), (3.6, 9.0, 12.0), 0.35)), MESSING)
    haken(9.6, 12)
    sz(gedreht(schale(walze((9.6, 3.6, 12.0), 2.7, 0.5, 0.2), 0.18) if False else walze((9.6, 3.4, 12.2), 2.8, 0.55, 0.25), (9.6, 3.4, 12.2), x=84), GUSS)
    sz(kapsel((9.6, 6.0, 12.2), (9.6, 9.0, 12.1), 0.42), HOLZ_DUNKEL)
    haken(13.6, 12)
    sz(vereint(kapsel((13.6, 3.6, 12.0), (13.6, 9.0, 12.0), 0.3), schnitt(kugel((13.6, 2.6, 12.2), 1.4), halbraum((13.6, 2.9, 12), (0, 1, 0)))), KUPFER)
    haken(5.4, 4)
    for i in range(5):
        sz(ei((5.4 + (i % 2 - 0.5) * 1.4, 7.6 - i * 1.0, 4.0 + (i % 3 - 1) * 0.6), (0.95, 0.85, 0.95)), stoff("#efe8da", dunkel=0.36, hell=1.0, kuehl=310))
    haken(11.4, 4)
    sz(huckelig(drehkoerper((11.4, 3.6, 4.0), [(0, 0), (1.5, 0.6), (1.7, 2.4), (0.6, 4.6), (0.3, 5.4), (0, 5.4)], 0.2), 0.45, 0.7, 2), KRAUT)


@tisch("sink")
def _(sz):
    """Die Spüle: Unterschrank mit Steinbecken voll Wasser und eiserner Handpumpe."""
    korpus = FRONT.mit(hell=-0.8, muster=dielen(4.0, 0, 0.9, 0.16))
    sz(kasten((8, 6.0, 7.2), (8.0, 4.8, 7.2), 0.05), korpus)
    sz(kasten((8, 0.7, 6.6), (8.0, 0.7, 6.6)), EICHE_D)
    _tueren(sz, 0.2, 15.8, 1.6, 9.6, 14.5)
    sz(ohne(kasten((8, 13.4, 8.0), (8.0, 2.6, 7.95), 0.25), kasten((8, 14.6, 8.6), (6.4, 2.6, 5.6), 0.5)), STEIN.mit(hell=0.8))
    sz(kasten((8, 13.6, 8.6), (6.5, 0.3, 5.7)), stoff("#4a8ac0", dunkel=0.24, hell=1.0, glanz=1.0, kuehl=230, korn=0.8, zelle=1.6))
    # die Pumpe
    sz(drehkoerper((8, 16.0, 1.9), [(0, 0), (1.5, 0), (1.2, 0.8), (1.1, 5.6), (1.5, 6.2), (1.2, 7.0), (0, 7.4)], 0.12), GUSS.mit(hell=0.8))
    sz(vereint(strang([(8, 20.4, 2.4), (8, 20.8, 5.0), (8, 19.6, 6.4), (8, 18.6, 6.6)], 0.62)), GUSS.mit(hell=0.8))
    sz(vereint(kapsel((8.0, 22.6, 1.9), (11.4, 24.0, 1.9), 0.4), kapsel((11.4, 24.0, 1.9), (13.6, 20.6, 1.9), 0.42, 0.55)), GUSS.mit(hell=1.4))
    # Lappen und Krug
    sz(gewellt(kasten((3.4, 13.4, 15.9), (1.6, 2.4, 0.3), 0.15), (3.4, 0, 0), 0.1, 8), LEINEN)
    sz(drehkoerper((13.4, 16.0, 3.4), [(0, 0), (1.2, 0), (1.7, 1.4), (1.0, 3.2), (1.3, 3.8), (0, 3.8)], 0.1), TON.mit(flecken=((lambda p, n: p[..., 1] > 18.4, GLASUR),)))


@tisch("ice_chest")
def _(sz):
    """Der Eisschrank: ein schwerer Eichenschrank mit Eisenbändern, oben das Fach für das Eis."""
    sz(kasten((8, 8.4, 7.4), (7.9, 7.6, 7.4), 0.15), EICHE_D.mit(muster=dielen(3.2, 0, 1.0)))
    sz(kasten((8, 0.5, 7.4), (7.9, 0.5, 7.2), 0.1), STEIN_D)
    sz(kasten((8, 6.0, 14.8), (7.2, 4.6, 0.6), 0.2), EICHE.mit(muster=dielen(2.6, 0, 1.0)))
    sz(kasten((8, 13.2, 14.8), (7.2, 1.9, 0.6), 0.2), EICHE.mit(muster=dielen(2.6, 0, 1.0)))
    for y in (3.4, 8.8, 13.2):
        sz(kasten((3.6, y, 15.5), (3.2, 0.5, 0.3), 0.1), GUSS.mit(hell=1.0))
    sz(kasten((12.6, 6.2, 15.7), (0.5, 1.5, 0.4), 0.15), GUSS.mit(hell=1.4), wichtig=1.5)
    sz(kasten((12.6, 13.2, 15.7), (0.5, 0.9, 0.4), 0.15), GUSS.mit(hell=1.4), wichtig=1.5)
    sz(kasten((8, 16.4, 7.4), (8.0, 0.5, 7.6), 0.2), balken(EICHE, 0))
    # Eiszapfen und Reif an der Klappe, ein Eisblock obenauf
    for x, l in ((2.2, 1.6), (4.0, 0.9), (6.8, 2.2), (9.4, 1.2), (11.8, 1.8), (14.0, 1.0)):
        sz(kapsel((x, 11.4, 15.5), (x, 11.4 - l, 15.5), 0.5, 0.15), EIS)
    sz(gedreht(kasten((5.2, 18.4, 6.4), (2.2, 1.6, 2.0), 0.3), (5.2, 18.4, 6.4), y=18), EIS)
    sz(gedreht(kasten((9.4, 17.9, 8.6), (1.5, 1.1, 1.4), 0.25), (9.4, 17.9, 8.6), y=-24), EIS.mit(hell=0.6))


# ================================================================== Esstisch, Stuhl und Bank (nach dem Wenden: Nordwestbein und Nordkante)

TAFEL = stoff("#a87444", dunkel=0.18, hell=0.9, kuehl=20)
IM_BLOCK = kasten((8, 8, 8), (8, 8.0, 8))


@tisch("table_top")
def _(sz):
    """Die Platte: vier breite Dielen, bis genau an den Rand des Blocks – so wird aus mehreren Tischen eine Tafel."""
    sz(schnitt(kasten((8, 15.0, 8), (9, 1.0, 9)), IM_BLOCK), TAFEL.mit(muster=dielen(4.0, 0, 1.0, 0.16)))


@tisch("table_edge")
def _(sz):
    """Eine Kante ohne Nachbartisch: die Zarge darunter und eine Leiste mit Holznägeln."""
    sz(schnitt(kasten((8, 12.9, 14.4), (9, 1.1, 0.5)), IM_BLOCK), balken(EICHE_D, 0))
    # (die Nägel nur aufgemalt: Vorstehendes stäche durch die Tischdecke)
    naegel = lambda p, n: (np.hypot((p[..., 0] - 2.0 + 2.0) % 4.0 - 2.0, p[..., 1] - 15.0) < 0.55) & (n[..., 2] > 0.5)
    sz(schnitt(kasten((8, 15.0, 16.3), (9, 1.0, 0.3)), kasten((8, 8, 8), (8, 9, 9))), balken(TAFEL.mit(hell=-1.0), 0).mit(flecken=((naegel, EICHE_D.mit(hell=-1.0)),)))


@tisch("table_leg")
def _(sz):
    """Ein gedrechseltes Bein mit Kopfband, an der Ecke hinten rechts (nach dem Wenden: Nordwest)."""
    x, z = 13.6, 13.6
    sz(kasten((x, 12.0, z), (1.5, 2.0, 1.5), 0.15), balken(EICHE))
    sz(drehkoerper((x, 0, z), [(0, 0), (1.5, 0), (1.6, 0.9), (1.0, 1.6), (1.0, 2.2), (1.55, 3.4), (1.6, 5.6), (1.15, 7.6), (0.95, 8.8), (1.45, 9.4), (1.45, 10.0), (0, 10.2)], 0.1), balken(EICHE))
    for dx, dz in ((-1, 0), (0, -1)):
        sz(kapsel((x + dx * 0.8, 9.6, z + dz * 0.8), (x + dx * 4.0, 13.0, z + dz * 4.0), 0.55), balken(EICHE_D))


@tisch("oak_table")
def _(sz):
    """Der einzelne Tisch, wie man ihn in der Hand hält."""
    for name in ("table_top",):
        TISCHE[name](sz)
    for w in (0, 90, 180, 270):
        for name in ("table_edge", "table_leg"):
            teil_ = Szene()
            TISCHE[name](teil_)
            for t in teil_.teile:
                sz(gedreht(t.form, (8, 0, 8), y=w), t.stoff, wichtig=t.wichtig)


@tisch("oak_chair")
def _(sz):
    """Der Stuhl: gedrechselte Beine, ein Sitz aus geflochtenem Stroh und eine Leiterlehne mit Knäufen (vorn ist Süden)."""
    bein = [(0, 0), (0.95, 0), (1.05, 0.8), (0.75, 1.4), (1.0, 2.6), (1.05, 4.6), (0.8, 5.8), (1.0, 6.6), (1.0, 8.4), (0, 8.4)]
    for x in (3.4, 12.6):
        sz(drehkoerper((x, 0, 12.8), bein, 0.1), balken(EICHE))
        sz(drehkoerper((x, 0, 3.4), [(0, 0), (0.95, 0), (1.05, 0.8), (0.8, 1.6), (0.95, 9.0), (0.8, 12.0), (0.95, 17.4), (0.6, 18.0), (1.05, 18.9), (0.7, 19.9), (0, 20.2)], 0.1), balken(EICHE))
        sz(kapsel((x, 3.4, 12.8), (x, 3.4, 3.4), 0.5), balken(EICHE_D, 2))
    for z, y in ((12.8, 4.4), (3.4, 2.6)):
        sz(kapsel((3.4, y, z), (12.6, y, z), 0.5), balken(EICHE_D, 0))
    flecht = lambda p, n: np.where(np.abs(np.abs(p[..., 0] - 8) - np.abs(p[..., 2] - 8.1)) < 0.3, -2.6, np.where(np.abs(p[..., 0] - 8) > np.abs(p[..., 2] - 8.1), np.sin(p[..., 2] * 4.6), np.sin(p[..., 0] * 4.6)) * 1.3)
    sz(kasten((8, 8.1, 8.1), (5.0, 0.85, 5.0), 0.5), STROH.mit(muster=flecht, korn=0.7))
    for a, b in (((3.4, 8.0, 12.9), (12.6, 8.0, 12.9)), ((3.4, 8.0, 3.4), (12.6, 8.0, 3.4)), ((3.3, 8.0, 3.4), (3.3, 8.0, 12.8)), ((12.7, 8.0, 3.4), (12.7, 8.0, 12.8))):
        sz(kapsel(a, b, 0.75), balken(EICHE, 0 if a[2] == b[2] else 2))
    for i, y in enumerate((11.4, 13.9, 16.6)):
        bogen_ = lambda p, y=y, h=(0.75, 0.8, 1.1)[i]: np.maximum(np.maximum(np.abs(p[..., 1] - y - 0.35 * np.cos((p[..., 0] - 8) / 4.6 * 1.57)) - h, np.abs(p[..., 2] - 3.1 + 0.5 * np.cos((p[..., 0] - 8) / 4.6 * 1.57)) - 0.36), np.abs(p[..., 0] - 8) - 4.6)
        sz(bogen_, balken(EICHE.mit(hell=0.5), 0))


@tisch("oak_bench")
def _(sz):
    """Die Bank: dicke Bohlen über die volle Breite, Wangen als Beine, eine niedrige Lehne – nebeneinander eine lange Bank."""
    voll = lambda f: schnitt(f, IM_BLOCK)
    for k, z in enumerate((5.6, 10.4)):
        sz(voll(kasten((8, 8.0, z), (9, 0.95, 2.3), 0.25)), EICHE.mit(hell=0.4 - k * 0.6, muster=maserung(1.0, 0)))
    for x in (2.2, 13.8):
        wange = vereint(kasten((x, 3.6, 8.0), (0.9, 3.6, 3.6), 0.15))
        sz(ohne(wange, gedreht(walze((x, 0.0, 8.0), 2.2, 2.0), (x, 0.0, 8.0), z=90)), balken(EICHE_D))
        sz(kasten((x, 12.4, 3.0), (0.8, 3.6, 0.6), 0.15), balken(EICHE_D))
    sz(voll(kasten((8, 3.6, 8.0), (9, 0.6, 0.5), 0.1)), balken(EICHE_D, 0))
    sz(voll(kasten((8, 14.6, 3.0), (9, 1.2, 0.45), 0.15)), balken(EICHE.mit(hell=0.5), 0))
    sz(voll(kasten((8, 11.4, 3.0), (9, 0.8, 0.4), 0.15)), balken(EICHE.mit(hell=0.1), 0))


def bauen(name: str) -> Szene:
    sz = Szene()
    TISCHE[name](sz)
    return sz


def _eins(name):
    import time
    import traceback
    import voxel
    t = time.time()
    try:
        return name, voxel.modell(bauen(name)), time.time() - t
    except Exception:  # noqa: BLE001
        return name, traceback.format_exc()[-900:], time.time() - t


def schau_(aus, namen, B=330, H=330):
    from concurrent.futures import ProcessPoolExecutor
    from PIL import Image, ImageDraw, ImageFont
    import schau
    font = ImageFont.truetype("/usr/share/fonts/opentype/inter/Inter-Regular.otf", 14)
    sp = 5
    g = Image.new("RGB", (sp * (B + 4), ((len(namen) + sp - 1) // sp) * (H + 4)), (30, 26, 22))
    with ProcessPoolExecutor(2) as p:
        for i, (n, m, t) in enumerate(p.map(_eins, namen)):
            if isinstance(m, str):
                print("FEHLER", n, m)
                continue
            x = schau.zeige(m.elemente, m.textur, groesse=(B, H), drehung=-32, neigung=26, mass=10.0, mitte=(8, 10, 8))
            ImageDraw.Draw(x).text((6, 4), f"{n} {len(m.elemente)} {m.textur.size[0]}×{m.textur.size[1]} {t:.0f}s", font=font, fill=(240, 230, 210))
            g.paste(x, ((i % sp) * (B + 4), (i // sp) * (H + 4)))
    g.save(aus)
    print(g.size)


if __name__ == "__main__":
    was, *rest = sys.argv[1:]
    if was == "schau":
        schau_(rest[0], rest[1:] or list(TISCHE))
