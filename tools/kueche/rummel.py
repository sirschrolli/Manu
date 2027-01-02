"""
rummel.py – was auf dem Dorffest steht (seit 2.0, Vorschau 26): der Lukas mit seiner Glocke, die Festtafel für das Wettessen, die Säcke und Pfosten zum Sackhüpfen, der Pflock und das
Gestell zum Hufeisenwerfen, die Bälle des Gauklers; dazu Hufeisen, Blumenkranz und Lebkuchenherz als Gegenstände. Vorn ist −z, 16 Punkte sind ein Block.
Schreibt models/item/fair/*.json, textures/item/fair/*.png und items/fair/*.json.

    rummel.py [--schau AUS.png] [--nur NAME,NAME]
"""
from __future__ import annotations

import json
import math
import random
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import numpy as np  # noqa: E402
import tafel  # noqa: E402

tafel.laden()
import voxel  # noqa: E402
from bloecke import ASSETS  # noqa: E402
from form import bogen, dicker, drehkoerper, ei, gedreht, geschoben, halbraum, kapsel, kasten, kugel, ohne, rauschen, ring, schnitt, strang, vereint, vieleck, walze, weich  # noqa: E402
from gruppen import Gruppe, zusammen  # noqa: E402
from szene import Szene, stoff  # noqa: E402

HOLZ = stoff("#8a5f38", dunkel=0.2, hell=0.9, korn=0.35, zelle=1.3, kuehl=20)
DUNKELHOLZ = stoff("#5c3b22", dunkel=0.14, hell=0.78, korn=0.35, zelle=1.3, kuehl=15)
HELLHOLZ = stoff("#c29a62", dunkel=0.26, hell=0.97, korn=0.3, zelle=1.2, kuehl=30)
ROT = stoff("#b32b2b", dunkel=0.18, hell=0.92, korn=0.18, zelle=1.4, kuehl=345)
WEISS = stoff("#ece5d2", dunkel=0.42, hell=1.0, korn=0.18, zelle=1.4, kuehl=260)
BLAU = stoff("#33569c", dunkel=0.16, hell=0.9, korn=0.18, zelle=1.4, kuehl=270)
GELB = stoff("#e2b23e", dunkel=0.3, hell=1.0, korn=0.18, zelle=1.4, kuehl=40)
GRUEN = stoff("#4f8a3c", dunkel=0.2, hell=0.92, korn=0.3, zelle=0.9, kuehl=150)
GOLD = stoff("#e0ab3a", dunkel=0.24, hell=1.0, glanz=0.9, korn=0.1, zelle=1.4, kuehl=15)
EISEN = stoff("#5b616b", dunkel=0.13, hell=0.9, glanz=0.55, korn=0.3, zelle=0.9, kuehl=265)
STRICK = stoff("#b79660", dunkel=0.24, hell=0.94, korn=0.5, zelle=0.7, kuehl=35)
JUTE = stoff("#b08a55", dunkel=0.2, hell=0.92, korn=0.55, zelle=0.8, kuehl=30)
JUTE_T = stoff("#8d6a3c", dunkel=0.18, hell=0.86, korn=0.55, zelle=0.8, kuehl=25)
SAND = stoff("#d8c48e", dunkel=0.34, hell=0.98, korn=0.7, zelle=0.9, kuehl=45)
STEIN = stoff("#8d8f8d", dunkel=0.2, hell=0.9, korn=0.7, zelle=1.1, kuehl=240)
STROH = stoff("#d2ae4e", dunkel=0.24, hell=0.98, korn=0.8, zelle=0.6, kuehl=40)
KREIDE = stoff("#f4f1e6", dunkel=0.6, hell=1.0, korn=0.5, zelle=0.9, kuehl=250)
ZINN = stoff("#a9b0b6", dunkel=0.26, hell=1.0, glanz=0.6, korn=0.1, zelle=1.4, kuehl=255)


def streifen(breit, a=0.0, schraeg=0.0, achse=1):
    """Maske: jeder zweite Streifen quer zur Achse, mit Neigung."""
    return lambda p, n: ((p[..., achse] + schraeg * (p[..., 0] + p[..., 2]) + a) / breit) % 2.0 < 1.0


def pfosten(sz, x, z, y0, y1, r=1.5, farbe=None):
    """Ein bemalter Pfosten mit schrägen Streifen."""
    sz(kasten((x, (y0 + y1) / 2, z), (r, (y1 - y0) / 2, r), 0.3), (farbe or ROT).mit(flecken=((streifen(4.0, schraeg=0.8), WEISS),)))


# ------------------------------------------------------------------ Hau den Lukas
#: der Kasten, in dem der Klotz läuft: hinten an der Wand; der Turm ist 90 Punkte hoch und besteht aus zwei Modellen (unten bis 46, oben der Rest)
TEIL = 46.0


def lukas():
    sz = Szene()
    m = 8.0
    # Podest aus Bohlen
    for i in range(5):
        sz(kasten((m, 1.0, -0.6 + i * 4.3), (10.2, 1.0, 2.05), 0.25), HOLZ.mit(hell=0.4 if i % 2 else -0.2))
    for x in (-8.2, 8.2):
        sz(kasten((m + x, 0.5, 8.0), (0.9, 0.9, 10.6), 0.2), DUNKELHOLZ)
    # die Wand mit der Leiter
    wand = kasten((m, 44.0, 14.0), (4.6, 42.0, 1.1), 0.2)
    zonen = (stoff("#e9dfc6", dunkel=0.42, hell=1.0, korn=0.2, zelle=1.4, kuehl=260), stoff("#9fc07a", dunkel=0.3, hell=0.98, korn=0.2, zelle=1.4, kuehl=170), stoff("#e6c25a", dunkel=0.3, hell=1.0, korn=0.2, zelle=1.4, kuehl=45),
             stoff("#e08a3c", dunkel=0.24, hell=0.98, korn=0.2, zelle=1.4, kuehl=20), stoff("#c9392f", dunkel=0.2, hell=0.95, korn=0.2, zelle=1.4, kuehl=345))
    flecken = tuple(((lambda p, n, k=k: (p[..., 1] >= 10 + 13.6 * k) & (p[..., 1] < 10 + 13.6 * (k + 1))), zonen[k]) for k in range(1, 5))
    sz(wand, zonen[0].mit(flecken=flecken))
    for k in range(21):                                                                      # Teilstriche, jeder vierte länger
        y = 10.0 + 3.4 * k
        lang = 2.6 if k % 4 == 0 else 1.4
        for s in (-1, 1):
            sz(kasten((m + s * (4.4 - lang / 2), y, 12.8), (lang / 2, 0.28, 0.3)), DUNKELHOLZ, wichtig=2)
    sz(kasten((m, 44.0, 12.75), (0.8, 36.5, 0.35)), stoff("#2c211a", dunkel=0.05, hell=0.4, korn=0.3, zelle=1.0), wichtig=1)   # die Rinne
    for s in (-1, 1):
        sz(kasten((m + s * 1.2, 44.0, 12.5), (0.35, 36.5, 0.55), 0.1), EISEN, wichtig=1)
        pfosten(sz, m + s * 5.9, 13.6, 2.0, 86.0, 1.35, ROT if s < 0 else BLAU)
        # Streben nach hinten und eine Kugel auf jedem Pfosten
        sz(kapsel((m + s * 5.9, 24.0, 14.4), (m + s * 8.0, 2.0, 18.4), 0.85), DUNKELHOLZ)
    for y in (26.0, 62.0):
        sz(kasten((m, y, 15.6), (7.2, 1.1, 0.7), 0.2), DUNKELHOLZ)
    # der Klotz zum Draufhauen: ein Baumstumpf mit eisernem Ring, dahinter der Hebel
    sz(walze((m, 4.3, 2.2), 3.7, 2.4, 0.4), DUNKELHOLZ)
    sz(walze((m, 6.7, 2.2), 3.3, 0.5, 0.2), HELLHOLZ.mit(flecken=((lambda p, n: (np.hypot(p[..., 0] - m, p[..., 2] - 2.2) % 1.5) < 0.5, HOLZ),)))
    sz(ring((m, 5.3, 2.2), 3.6, 0.55), EISEN, wichtig=1)
    sz(kasten((m, 3.2, 8.6), (1.2, 0.8, 4.2), 0.2), HOLZ)
    sz(kasten((m, 3.9, 11.8), (1.7, 1.2, 1.0), 0.2), EISEN)
    # oben: ein kleines Dach, darunter die Glocke
    y = 86.0
    sz(kasten((m, y - 0.6, 13.4), (8.2, 1.0, 1.7), 0.3), DUNKELHOLZ)
    for s in (-1, 1):
        sz(kugel((m + s * 7.4, y + 1.6, 13.4), 1.5), GOLD)
        sz(gedreht(kasten((m + s * 3.9, y + 3.0, 12.4), (5.0, 0.55, 3.4), 0.2), (m + s * 3.9, y + 3.0, 12.4), z=-s * 32), ROT.mit(flecken=((streifen(2.4, a=m * 0, achse=0), WEISS),)))
    sz(kugel((m, y + 7.2, 12.4), 1.2), GOLD)
    sz(kapsel((m, y - 1.0, 13.0), (m, y - 1.0, 9.4), 0.7), EISEN)
    sz(drehkoerper((m, y - 8.6, 9.6), [(0, 6.6), (1.5, 6.5), (2.3, 5.4), (2.6, 2.6), (3.6, 0.6), (3.8, 0.0), (3.1, 0.0), (0, 1.0)], 0.1), GOLD)
    sz(kugel((m, y - 8.9, 9.6), 0.9), EISEN)
    return sz


def _teil(sz, unten, oben, um):
    """Ein Stück des Turms zwischen zwei Höhen, heruntergeschoben, damit es in ein Modell passt (y von −16 bis 32)."""
    aus = Szene()
    for t in sz.teile:
        f = schnitt(t.form, lambda p: unten - p[..., 1], lambda p: p[..., 1] - oben)
        aus(geschoben(f, (0.0, -um, 0.0)), _st(t.stoff, um), t.wichtig, t.kontur)
    return aus


def _st(s, um):
    """Derselbe Stoff, seine Flecken mit verschoben."""
    if not s.flecken:
        return s
    return s.mit(flecken=tuple(((lambda p, n, f=f: f(p + np.array((0.0, um, 0.0), np.float32), n)), w) for f, w in s.flecken))


def lukas_unten():
    hammer = Szene()
    sz = hammer
    sz(kapsel((8, 2.0, 8), (8, 22.0, 8), 0.75), HELLHOLZ)
    sz(kasten((8, 4.0, 8), (4.4, 2.7, 2.7), 0.5), DUNKELHOLZ)
    for s in (-1, 1):
        sz(schnitt(dicker(kasten((8, 4.0, 8), (4.4, 2.7, 2.7), 0.5), 0.3), kasten((8 + s * 3.2, 4.0, 8), (0.7, 4, 4))), EISEN, wichtig=1)
    sz(walze((8, 20.0, 8), 0.95, 1.8, 0.2), ROT)
    return [Gruppe(_teil(lukas(), -2.0, TEIL - 14.0, 0.0)), Gruppe(hammer, x=14, z=-9, um=(8.0, 2.0, 8.0), schieb=(8.6, 1.2, 2.6))]


def lukas_mitte():
    return [Gruppe(_teil(lukas(), 32.0, 64.0, 32.0))]


def lukas_oben():
    return [Gruppe(_teil(lukas(), 64.0, 96.0, 64.0))]


def klotz():
    """Der eiserne Klotz, der in der Rinne hochfliegt (Mitte bei y = 8)."""
    sz = Szene()
    sz(kasten((8, 8, 8), (1.9, 1.5, 1.0), 0.3), EISEN)
    sz(kasten((8, 8, 7.0), (1.0, 0.7, 0.3), 0.1), ROT, wichtig=1)
    return [Gruppe(sz)]


# ------------------------------------------------------------------ Wettessen
def _schieb(sz, um):
    """Dieselbe Szene, in x verschoben (abgetastet wird nur von −12 bis 28)."""
    v = np.array((um, 0.0, 0.0), np.float32)
    aus = Szene()
    for t in sz.teile:
        s = t.stoff
        if s.flecken:
            s = s.mit(flecken=tuple(((lambda p, n, f=f: f(p - v, n)), w) for f, w in s.flecken))
        aus(geschoben(t.form, v), s, t.wichtig, t.kontur)
    return aus


def tisch():
    """Die halbe Festtafel: Die Mitte liegt bei x = −5, das Ende bei x = 32 (die andere Hälfte ist dieselbe, umgedreht)."""
    sz = Szene()
    o = 14.0
    for i in range(3):
        sz(kasten((13.4, o - 0.8, 2.4 + i * 5.6), (18.4, 0.8, 2.7), 0.2), HOLZ.mit(hell=0.3 if i % 2 else -0.1))
    # das Tischtuch: liegt auf, hängt vorn und hinten herab, am Rand rote Streifen
    tuch = stoff("#efe7d4", dunkel=0.45, hell=1.0, korn=0.15, zelle=1.2, kuehl=255)
    saum = lambda p, n: (np.abs(np.abs(p[..., 2] - 8.0) - 5.2) < 0.55) & (p[..., 1] > o - 0.5) | (np.abs(p[..., 1] - 8.9) < 0.5) | (np.abs(p[..., 1] - 7.6) < 0.3)  # noqa: E731
    karo = lambda p, n: (np.abs(p[..., 1] - 11.3) < 1.2) & ((np.floor((p[..., 0] + 40.0) / 2.4) % 2) == 0)  # noqa: E731
    stoff_ = tuch.mit(flecken=((saum, ROT), (karo, stoff("#d9635a", dunkel=0.3, hell=0.98, korn=0.15, zelle=1.2, kuehl=345))))
    sz(kasten((12.6, o + 0.15, 8.0), (17.6, 0.3, 9.3), 0.1), stoff_)
    for s in (-1, 1):
        sz(lambda p, s=s: np.maximum(np.maximum(np.abs(p[..., 2] - (8.0 + s * (9.2 + 0.35 * np.sin(p[..., 0] * 0.9 + s)))) - 0.28, np.abs(p[..., 0] - 12.6) - 17.6),
                                     np.maximum(p[..., 1] - (o + 0.3), 7.0 + 0.5 * np.sin(p[..., 0] * 0.7) - p[..., 1])), stoff_)
    # Böcke
    for z in (-1, 1):
        sz(kapsel((27.0, 0.6, 8 + z * 7.4), (27.0, 12.6, 8 - z * 3.2), 0.95), DUNKELHOLZ)
    sz(kasten((27.0, 12.4, 8.0), (1.0, 0.7, 6.4), 0.2), DUNKELHOLZ)
    sz(kasten((13.0, 5.2, 8.0), (15.0, 0.7, 0.8), 0.2), DUNKELHOLZ)
    # am Ende: ein Krug, zwei Becher, ein Korb mit Brot
    a = o + 0.4
    sz(drehkoerper((28.2, a, 11.6), [(0, 0), (1.9, 0), (2.4, 1.4), (2.3, 3.6), (1.5, 5.2), (1.7, 6.2), (1.3, 6.2), (1.1, 5.2), (0, 5.0)], 0.1), stoff("#7a8f9c", dunkel=0.2, hell=0.95, glanz=0.4, korn=0.2, zelle=1.0, kuehl=250))
    sz(strang([(30.0, a + 5.2, 11.6), (31.2, a + 4.4, 11.6), (31.0, a + 2.6, 11.6), (30.2, a + 1.9, 11.6)], 0.4), stoff("#7a8f9c", dunkel=0.2, hell=0.9, glanz=0.4, kuehl=250))
    for x, z in ((24.4, 12.6), (29.0, 6.6)):
        sz(walze((x, a + 1.3, z), 1.1, 1.3, 0.15), HELLHOLZ)
        sz(ring((x, a + 0.9, z), 1.1, 0.22), EISEN, wichtig=1)
        sz(walze((x, a + 2.5, z), 0.85, 0.3, 0.1), stoff("#f6efdc", dunkel=0.5, hell=1.0), wichtig=1)
    sz(drehkoerper((26.6, a, 3.6), [(0, 0), (2.4, 0), (3.1, 2.0), (2.7, 2.2), (0, 1.2)], 0.1), stoff("#a87a42", dunkel=0.2, hell=0.92, korn=0.8, zelle=0.7, kuehl=30))
    for x, z, w in ((25.6, 3.2, 30), (27.5, 3.0, -20), (26.6, 4.8, 80)):
        sz(gedreht(ei((x, a + 2.3, z), (1.7, 0.95, 1.0)), (x, a + 2.3, z), y=w), stoff("#c8873c", dunkel=0.24, hell=0.97, korn=0.4, zelle=0.8, kuehl=30))
    return [Gruppe(_schieb(sz, -3.5), schieb=(3.5, 0.0, 0.0))]


def podest():
    """Das halbe Podest der Spielleute: Die Mitte liegt bei x = −5, das Ende bei x = 24,5 (die andere Hälfte ist dieselbe, umgedreht); oben bei y = 7."""
    sz = Szene()
    for i in range(6):
        sz(kasten((9.8, 6.3, -4.0 + i * 4.8), (14.8, 0.7, 2.3), 0.15), HOLZ.mit(hell=0.5 if i % 2 else 0.0))
    for s in (-1, 1):
        z = 8.0 + s * 13.6
        zacke = lambda p, z=z: np.maximum(np.maximum(np.abs(p[..., 2] - z) - 0.35, np.abs(p[..., 0] - 9.8) - 14.6), np.maximum(p[..., 1] - 5.8, 1.0 + 3.4 * np.abs(((p[..., 0] + 65.0) % 6.0) / 3.0 - 1.0) - p[..., 1]))  # noqa: E731
        sz(zacke, ROT.mit(flecken=((lambda p, n: (np.floor((p[..., 0] + 65.0) / 6.0) % 2) == 0, GELB),)))
        sz(kasten((9.8, 2.9, z - s * 1.2), (14.6, 2.9, 0.5), 0.1), DUNKELHOLZ)
        sz(kasten((9.8, 6.3, z), (14.9, 0.8, 0.5), 0.15), GOLD)
        pfosten(sz, 23.4, z - s * 0.8, 0.0, 17.0, 1.0, BLAU)
        sz(kugel((23.4, 18.0, z - s * 0.8), 1.5), GOLD)
    sz(kasten((23.8, 2.9, 8.0), (0.5, 2.9, 12.6), 0.1), DUNKELHOLZ)
    return [Gruppe(sz)]


def teller():
    sz = Szene()
    sz(drehkoerper((8, 0, 8), [(0, 0), (3.2, 0), (5.0, 0.9), (5.3, 1.1), (5.0, 1.4), (3.2, 0.6), (0, 0.6)], 0.08), ZINN)
    return [Gruppe(sz)]


TEIG = stoff("#d39a48", dunkel=0.26, hell=0.98, korn=0.3, zelle=0.9, kuehl=30)
FUELLE = stoff("#8e2140", dunkel=0.16, hell=0.9, glanz=0.7, korn=0.3, zelle=0.8, kuehl=330)


def kuchen(fehlt: int):
    """Ein runder Beerenkuchen mit Gitter, von dem schon {@code fehlt} Achtel gegessen sind (Boden bei y = 0, gut zweieinhalb Punkte hoch)."""
    sz = Szene()
    m = (8.0, 0.0, 8.0)
    rand = drehkoerper(m, [(0, 0), (3.7, 0), (4.5, 1.8), (4.7, 2.5), (4.1, 2.9), (3.5, 2.3), (0, 2.2)], 0.1)
    fuell = walze((8.0, 1.5, 8.0), 3.7, 0.95, 0.1)
    gitter = vereint(*[gedreht(kasten((8.0 + d, 2.5, 8.0), (0.42, 0.3, 3.9), 0.1), (8, 2.5, 8), y=w) for w in (20, 110) for d in (-2.2, 0.0, 2.2)])
    gitter = schnitt(gitter, walze((8, 2.5, 8), 3.9, 1.0))
    weg = None
    if fehlt:
        w = math.radians(fehlt * 45.0)

        def weg(p):
            a = np.arctan2(p[..., 2] - 8.0, p[..., 0] - 8.0) % (2 * math.pi)
            r = np.hypot(p[..., 0] - 8.0, p[..., 2] - 8.0)
            return np.where(a < w, -np.minimum(a, w - a) * np.maximum(r, 0.3), np.minimum(a - w, 2 * math.pi - a) * np.maximum(r, 0.3))
    for f, s, k in ((rand, TEIG, 1), (fuell, FUELLE, 1), (gitter, TEIG.mit(hell=0.6), 2)):
        sz(ohne(f, weg) if weg else f, s, wichtig=k)
    if not fehlt or fehlt < 4:
        sz(ei((8.0 - 0.9, 3.0, 8.0 - 1.2), (0.7, 0.35, 0.7)), FUELLE.mit(glanz=1.0), wichtig=2)
    return [Gruppe(sz)]


# ------------------------------------------------------------------ Sackhüpfen
def saecke():
    """Ein Stapel Jutesäcke neben dem Schild mit dem aufgemalten Sack."""
    sz = Szene()
    for (x, y, z), (a, b, c), w, t in (((2.0, 2.2, 9.5), (6.0, 2.3, 4.4), 8, JUTE), ((11.5, 2.0, 10.0), (5.4, 2.1, 4.2), -12, JUTE_T), ((6.2, 5.9, 9.8), (5.8, 2.0, 4.1), -6, JUTE_T), ((8.4, 9.2, 9.6), (5.0, 1.8, 3.9), 14, JUTE)):
        f = gedreht(weich(0.8, kasten((x, y, z), (a, b, c), 1.5), ei((x, y, z), (a * 1.04, b * 1.2, c * 1.06))), (x, y, z), y=w)
        naht = lambda p, n, x=x, z=z, w=w: np.abs(((p[..., 0] - x) * math.cos(math.radians(w)) - (p[..., 2] - z) * math.sin(math.radians(w)))) > a - 1.0  # noqa: E731
        sz(f, t.mit(flecken=((naht, JUTE if t is JUTE_T else JUTE_T),)))
    # einer steht offen da
    sz(drehkoerper((-5.5, 0, 6.0), [(0, 0), (3.6, 0), (4.2, 2.6), (3.9, 7.5), (4.4, 10.6), (3.7, 10.6), (3.3, 7.5), (0, 6.8)], 0.25), JUTE)
    sz(ring((-5.5, 10.6, 6.0), 4.0, 0.55), JUTE_T)
    sz(walze((-5.5, 7.0, 6.0), 3.3, 0.3), stoff("#3a2a18", dunkel=0.06, hell=0.5))
    # das Schild
    sz(kasten((20.0, 9.0, 11.0), (0.95, 9.0, 0.95), 0.2), DUNKELHOLZ)
    sz(kasten((20.0, 15.4, 9.6), (5.4, 3.9, 0.6), 0.2), HELLHOLZ)
    for s in (-1, 1):
        sz(kasten((20.0, 15.4 + s * 3.7, 9.3), (5.6, 0.45, 0.6), 0.1), DUNKELHOLZ, wichtig=1)
    bild = vereint(kasten((20.0, 14.9, 8.9), (1.7, 2.1, 0.25), 0.1), kasten((20.0, 17.3, 8.9), (2.1, 0.35, 0.25)))
    sz(bild, JUTE_T, wichtig=2)
    for s in (-1, 1):
        sz(gedreht(kasten((20.0 + s * 3.7, 15.2, 8.9), (0.35, 1.3, 0.2)), (20.0 + s * 3.7, 15.2, 8.9), z=s * 30), ROT, wichtig=2)
    return [Gruppe(sz)]


def sack_an():
    """Der Sack, in dem ein Spieler hüpft: bis zur Hüfte hochgezogen, oben umgeschlagen (die Füße stehen bei y = 0)."""
    sz = Szene()
    eck = lambda r: [(math.cos(math.radians(a + 22.5)) * r, math.sin(math.radians(a + 22.5)) * r * 0.86) for a in range(0, 360, 45)]  # noqa: E731
    aussen = vereint(vieleck((8, 5.4, 8), eck(6.9), 5.4, 0.9), vieleck((8, 10.6, 8), eck(7.1), 1.8, 0.6))
    innen = vieleck((8, 12.5, 8), eck(5.9), 4.6, 0.3)
    falten = lambda p, n: (np.sin(np.arctan2(p[..., 2] - 8, p[..., 0] - 8) * 11.0 + np.sin(p[..., 1] * 0.5) * 0.6) > 0.72)  # noqa: E731
    sz(ohne(aussen, innen), JUTE.mit(flecken=((falten, JUTE_T),)))
    sz(ohne(vieleck((8, 12.4, 8), eck(7.7), 1.15, 0.5), vieleck((8, 12.4, 8), eck(5.9), 4.0)), JUTE_T, wichtig=1)
    for s in (-1, 1):                                                                        # die Zipfel unten
        sz(gedreht(kasten((8 + s * 6.2, 1.0, 7.0), (1.5, 0.9, 1.0), 0.3), (8 + s * 6.2, 1.0, 7.0), z=s * 34), JUTE)
    sz(strang([(8 + math.cos(math.radians(a)) * 7.3, 11.1 + 0.25 * math.sin(a), 8 + math.sin(math.radians(a)) * 6.3) for a in range(0, 361, 15)], 0.4), STRICK, wichtig=2)
    return [Gruppe(sz)]


def fahne():
    """Ein Pfosten für Start und Ziel: 38 Punkte hoch, der Fuß liegt bei y = −14."""
    sz = Szene()
    pfosten(sz, 8, 8, 0, 33, 1.1, ROT)
    sz(walze((8, 0.8, 8), 2.6, 0.8, 0.2), STEIN)
    oben = Szene()
    oben(walze((8, 4.0, 8), 1.7, 0.5, 0.2), GOLD.mit(hell=-0.6))
    oben(kugel((8, 6.0, 8), 1.9), GOLD)
    return [Gruppe(sz, schieb=(0.0, -14.0, 0.0)), Gruppe(oben, schieb=(0.0, 15.5, 0.0))]


def kreide():
    """Ein Strich aus Kalk, einen Block lang (in x), ganz flach."""
    sz = Szene()
    sz(lambda p: np.maximum(np.maximum(np.abs(p[..., 2] - 8.0) - (1.1 + 0.45 * (rauschen(p * np.array((1, 0, 1), np.float32), 1.6, 3) - 0.5) * 2), np.abs(p[..., 1] - 0.2) - 0.2), np.abs(p[..., 0] - 8.0) - 8.0), KREIDE)
    return [Gruppe(sz)]


# ------------------------------------------------------------------ Hufeisen
def eisen(m=(8.0, 8.0, 8.0), gross=1.0, dick=0.75):
    """Ein Hufeisen, liegt flach (offen nach hinten, +z)."""
    sz = Szene()
    x, y, z = m
    aussen = vieleck(m, [(math.cos(w) * 5.3 * gross, math.sin(w) * 5.9 * gross) for w in np.linspace(math.radians(128), math.radians(412), 22)], dick, 0.15)
    innen = vieleck(m, [(math.cos(w) * 3.1 * gross, math.sin(w) * 3.9 * gross) for w in np.linspace(math.radians(122), math.radians(418), 22)] + [(1.6 * gross, 7 * gross), (-1.6 * gross, 7 * gross)], dick + 1, 0)
    f = ohne(aussen, innen)
    rille = lambda p, n: (np.abs(np.hypot((p[..., 0] - x) / (4.25 * gross), (p[..., 2] - z) / (4.95 * gross)) - 1.0) < 0.07) & (n[..., 1] > 0.5)  # noqa: E731
    sz(f, EISEN.mit(hell=0.5, flecken=((rille, EISEN.mit(hell=-1.6)),)))
    for s in (-1, 1):
        sz(kasten((x + s * 2.75 * gross, y - dick * 0.6, z + 4.6 * gross), (1.15 * gross, dick * 1.0, 0.75 * gross), 0.15), EISEN, wichtig=1)
        for w in (200, 232, 262) if s < 0 else (340, 308, 278):
            a = math.radians(w)
            sz(kasten((x + math.cos(a) * 4.25 * gross, y + dick, z + math.sin(a) * 4.95 * gross), (0.34, 0.2, 0.34)), stoff("#1d1f24", dunkel=0.04, hell=0.4), wichtig=3)
    return sz


def pflock():
    """Der Pflock in seinem runden Sandbett."""
    sz = Szene()
    sz(lambda p: np.maximum(np.hypot(p[..., 0] - 8.0, p[..., 2] - 8.0) - (17.5 + 1.2 * (rauschen(p * np.array((1, 0, 1), np.float32), 3.0, 5) - 0.5) * 2), np.abs(p[..., 1] - 0.3) - (0.35 + 0.5 * rauschen(p, 2.6, 8) * 0.6)), SAND)
    rng = random.Random(4)
    for i in range(22):
        a = math.radians(i * 360 / 22 + rng.uniform(-4, 4))
        r = rng.uniform(1.3, 2.0)
        sz(ei((8 + math.cos(a) * 18.6, 0.7, 8 + math.sin(a) * 18.6), (r, rng.uniform(1.0, 1.6), r * 0.9)), STEIN.mit(hell=rng.uniform(-0.8, 0.8)))
    sz(walze((8, 5.4, 8), 1.0, 5.6, 0.2), EISEN)
    sz(walze((8, 11.0, 8), 1.45, 0.7, 0.25), EISEN.mit(hell=0.8), wichtig=1)
    for y in (3.0, 7.2):
        sz(ring((8, y, 8), 1.05, 0.3), ROT, wichtig=1)
    return [Gruppe(sz)]


def gestell():
    """Ein Balken auf zwei Böcken, daran hängen Hufeisen."""
    sz = Szene()
    for s in (-1, 1):
        for z in (-1, 1):
            sz(kapsel((8 + s * 8.0, 0.4, 8 + z * 4.4), (8 + s * 7.4, 18.0, 8 - z * 0.4), 0.85), DUNKELHOLZ)
    sz(kasten((8, 17.4, 8), (10.0, 1.1, 1.1), 0.25), HOLZ)
    sz(kasten((8, 21.0, 8.2), (6.4, 2.3, 0.6), 0.2), HELLHOLZ)
    for s in (-1, 1):
        sz(kasten((8 + s * 4.0, 19.0, 8.2), (0.6, 1.2, 0.5)), DUNKELHOLZ)
    gr = [Gruppe(sz)]
    for i, x in enumerate((-6.9, 0.0, 6.9)):
        sz(kasten((8 + x, 17.2, 6.3), (0.35, 0.35, 1.3)), EISEN, wichtig=1)
        gr.append(Gruppe(eisen((8.0, 8.0, 8.0), 0.58, 0.55), x=90 + 4 * (i % 2), z=(-5, 4, 6)[i], um=(8.0, 8.0, 8.0), schieb=(x, 6.0, -2.2)))
    gr.append(Gruppe(eisen((8.0, 8.0, 8.0), 0.42, 0.45), x=90, um=(8.0, 8.0, 8.0), schieb=(0.0, 13.1, -0.9)))
    return gr


def ball(a, b):
    def f():
        sz = Szene()
        sz(kugel((8, 8, 8), 2.3), a.mit(flecken=((lambda p, n: (np.floor((np.arctan2(p[..., 2] - 8, p[..., 0] - 8) + math.pi) / (math.pi / 3)) % 2) == 0, b),)))
        return [Gruppe(sz)]
    return f


# ------------------------------------------------------------------ was man gewinnen kann
def kranz(r=7.5, y=0.0, eckig=3.6):
    """Ein Blumenkranz um einen Kopf (die Mitte bei 8, 8 + y, 8); {@code eckig}: wie sehr er sich an den Würfelkopf schmiegt."""
    sz = Szene()
    rng = random.Random(11)

    def ort(w, mehr=0.0):
        c, s = math.cos(w), math.sin(w)
        k = (r + mehr) / (abs(c) ** eckig + abs(s) ** eckig) ** (1 / eckig)
        return 8 + c * k, 8 + s * k
    n = 40
    sz(strang([(*[ort(2 * math.pi * i / n)[0]], 8 + y + 0.35 * math.sin(i * 1.9), ort(2 * math.pi * i / n)[1]) for i in range(n + 1)], 0.75), stoff("#6b5a2c", dunkel=0.18, hell=0.85, korn=0.4, zelle=0.8, kuehl=60))
    blatt_ = stoff("#4f8f3a", dunkel=0.2, hell=0.95, korn=0.3, zelle=0.9, kuehl=150)
    for i in range(46):
        w = 2 * math.pi * i / 46 + rng.uniform(-0.05, 0.05)
        x, z = ort(w, rng.uniform(-0.1, 0.7))
        h = 8 + y + rng.uniform(-1.3, 1.3)
        sz(gedreht(ei((x, h, z), (1.5, 0.32, 0.72)), (x, h, z), x=rng.uniform(-50, 50), y=rng.uniform(0, 180), z=rng.uniform(-40, 40)), blatt_.mit(hell=rng.uniform(-1.0, 1.0)))
    farben = (stoff("#f5f0e2", dunkel=0.5, hell=1.0, kuehl=255), stoff("#d6364a", dunkel=0.24, hell=0.97, kuehl=345), stoff("#4f74d0", dunkel=0.24, hell=0.97, kuehl=270), stoff("#f0c63c", dunkel=0.36, hell=1.0, kuehl=45),
              stoff("#e78ab0", dunkel=0.32, hell=1.0, kuehl=340))
    dotter = stoff("#f2c12e", dunkel=0.4, hell=1.0, kuehl=40)
    for i in range(14):
        w = 2 * math.pi * (i + 0.2) / 14
        x, z = ort(w, 0.75)
        h = 8 + y + (0.55 if i % 2 else -0.35)
        aus = np.array((math.cos(w), 0.15, math.sin(w)))
        f = farben[(i * 3) % 5]
        g = (1.75, 1.35, 1.55)[i % 3]
        # fünf Blütenblätter um eine Mitte, nach außen gewandt
        quer = np.array((-math.sin(w), 0.0, math.cos(w)))
        for k in range(5):
            a = 2 * math.pi * k / 5 + i
            p = np.array((x, h, z)) + aus * 0.35 + quer * math.cos(a) * g * 0.62 + np.array((0, 1, 0)) * math.sin(a) * g * 0.62
            sz(kugel(tuple(p), g * 0.5), f, wichtig=1.5)
        sz(kugel(tuple(np.array((x, h, z)) + aus * 0.95), g * 0.42), dotter if f is not farben[3] else farben[1].mit(hell=-0.5), wichtig=2.5)
    return sz


def herz_(m, r, dick):
    pts = [(0, r * 1.05), (-r * 0.98, r * 0.02), (-r * 1.02, -r * 0.5), (-r * 0.62, -r * 0.9), (-r * 0.2, -r * 0.8), (0, -r * 0.45), (r * 0.2, -r * 0.8), (r * 0.62, -r * 0.9), (r * 1.02, -r * 0.5), (r * 0.98, r * 0.02)]
    f = vieleck((0, 0, 0), pts, dick, 0.3)
    return lambda p: f(np.stack([p[..., 0] - m[0], p[..., 2] - m[2], m[1] - p[..., 1]], axis=-1)), pts


def lebkuchen():
    """Ein Lebkuchenherz am Band, mit Zuckerguss (steht aufrecht, vorn −z)."""
    sz = Szene()
    m = (8.0, 6.6, 8.0)
    f, pts = herz_(m, 6.3, 1.1)
    sz(f, stoff("#94502a", dunkel=0.17, hell=0.93, korn=0.5, zelle=0.9, kuehl=8))
    guss = stoff("#fbf6ee", dunkel=0.55, hell=1.0, kuehl=260)
    k = 0.84
    um = [(x * k, z * k) for x, z in pts] + [(pts[0][0] * k, pts[0][1] * k)]
    for (ax, az), (bx, bz) in zip(um, um[1:]):
        n = max(1, int(math.hypot(bx - ax, bz - az) / 1.3))
        for i in range(n):
            x, z = ax + (bx - ax) * i / n, az + (bz - az) * i / n
            sz(ei((m[0] + x, m[1] - z, m[2] - 1.15), (0.55, 0.55, 0.4)), guss, wichtig=1.8)
    klein, _ = herz_((8.0, 7.4, 7.0), 2.1, 0.45)
    sz(klein, stoff("#d8303c", dunkel=0.2, hell=0.98, glanz=0.5, kuehl=345), wichtig=2)
    for s in (-1, 1):
        sz(gedreht(ei((8 + s * 2.9, 5.2, 6.9), (1.3, 0.55, 0.35)), (8 + s * 2.9, 5.2, 6.9), z=s * 35), GRUEN, wichtig=2)
        sz(strang([(8 + s * 3.6, 12.2, 8.0), (8 + s * 3.0, 14.4, 8.0), (8 + s * 0.9, 15.4, 8.0), (8, 15.5, 8.0)], 0.45), ROT, wichtig=1)
    return sz


TEILE = {"podium": podest, "striker_low": lukas_unten, "striker_mid": lukas_mitte, "striker_top": lukas_oben, "striker_puck": klotz, "table": tisch, "plate": teller,
         **{f"pie_{i}": (lambda i=i: kuchen(i)) for i in range(8)}, "sacks": saecke, "sack_worn": sack_an, "post": fahne, "chalk": kreide, "stake": pflock, "rack": gestell,
         "ball_red": ball(ROT, WEISS), "ball_blue": ball(BLAU, GELB), "ball_green": ball(GRUEN, WEISS)}

HAND = {"thirdperson_righthand": ((0, 90, 0), (0, 2.0, 1.5), 0.55), "thirdperson_lefthand": ((0, 90, 0), (0, 2.0, 1.5), 0.55), "firstperson_righthand": ((8, 60, 20), (1.0, 3.0, 0.5), 0.62),
        "firstperson_lefthand": ((8, 60, 20), (1.0, 3.0, 0.5), 0.62), "ground": ((0, 0, 0), (0, 1, 0), 0.5), "fixed": ((-90, 180, 0), (0, 0, 0), 1.0), "head": ((0, 180, 0), (0, 13, 0), 0.9), "gui": ((0, 0, 0), (0, 0, 0), 1.0)}
HERZHAND = {"thirdperson_righthand": ((0, 180, 0), (0, 1.5, 1.0), 0.55), "thirdperson_lefthand": ((0, 180, 0), (0, 1.5, 1.0), 0.55), "firstperson_righthand": ((0, 200, 4), (1.0, 3.0, 0.5), 0.62),
            "firstperson_lefthand": ((0, 160, -4), (1.0, 3.0, 0.5), 0.62), "ground": ((0, 0, 0), (0, 2, 0), 0.5), "fixed": ((0, 180, 0), (0, 0, 0), 0.95), "head": ((0, 180, 0), (0, 13, 0), 0.9), "gui": ((0, 180, 0), (0, 0, 0), 1.0)}


def dinge():
    """Die drei Gegenstände: Bild fürs Inventar und Modell für Hand, Kopf und Flug."""
    import bild
    a = ASSETS / "kingdomsatwar"
    licht = np.array((0.38, 0.58, -0.72), np.float32)
    licht = licht / np.linalg.norm(licht)
    bild.zeichne(eisen(), neigung=64, drehung=-24).save(a / "textures/item/horseshoe.png")
    bild.zeichne(kranz(6.3, 0.0, 2.0), neigung=40, drehung=12).save(a / "textures/item/flower_wreath.png")
    bild.zeichne(lebkuchen(), neigung=8, drehung=192, licht=licht).save(a / "textures/item/gingerbread_heart.png")
    for name, sz, halt in (("horseshoe", eisen(), HAND), ("gingerbread_heart", lebkuchen(), HERZHAND), ("flower_wreath", kranz(7.3, 3.4, 4.5), {"head": ((0, 180, 0), (0, 0, 0), 1.0)})):
        m = voxel.modell(sz)
        display = {k: {"rotation": list(r), "translation": list(t), "scale": [s, s, s]} for k, (r, t, s) in halt.items()}
        voxel.schreibe(m, a / f"models/item/fair/{name}.json", a / f"textures/item/fair/{name}.png", f"kingdomsatwar:item/fair/{name}", "minecraft:block/block", {"display": display, "gui_light": "front"})
        print(name, len(m.elemente), "Quader", m.textur.size, flush=True)


def main() -> None:
    nur = sys.argv[sys.argv.index("--nur") + 1].split(",") if "--nur" in sys.argv else None
    a = ASSETS / "kingdomsatwar"
    if "--schau" in sys.argv:
        import schau
        from PIL import Image
        bilder = []
        for n in nur or list(TEILE):
            m = zusammen(TEILE[n]()) if n in TEILE else voxel.modell({"horseshoe": eisen, "flower_wreath": lambda: kranz(7.3, 3.4, 4.5), "gingerbread_heart": lebkuchen}[n]())
            print(n, len(m.elemente), "Quader", m.textur.size, flush=True)
            gross = n in ("podium", "striker_low", "striker_mid", "striker_top", "table", "stake", "sacks", "post", "rack")
            bilder.append(schau.zeige(m.elemente, m.textur, groesse=(560, 560) if gross else (340, 560), drehung=205, neigung=18 if gross else 32, mass=12 if gross else 24, mitte=(8, 9, 8) if gross else (8, 6, 8), grund=(122, 150, 176)))
        reihe = 4
        zeilen = [bilder[i:i + reihe] for i in range(0, len(bilder), reihe)]
        b = Image.new("RGB", (max(sum(x.width + 4 for x in z) for z in zeilen), sum(max(x.height for x in z) + 4 for z in zeilen)))
        y = 0
        for z in zeilen:
            x = 0
            for i in z:
                b.paste(i, (x, y)); x += i.width + 4
            y += max(i.height for i in z) + 4
        b.save(sys.argv[sys.argv.index("--schau") + 1])
        return
    TEILE["horseshoe"] = lambda: [Gruppe(eisen())]                                            # (wie es fliegt und liegt)
    for n in nur or list(TEILE):
        if n not in TEILE:
            continue
        m = zusammen(TEILE[n]())
        voxel.schreibe(m, a / f"models/item/fair/{n}.json", a / f"textures/item/fair/{n}.png", f"kingdomsatwar:item/fair/{n}", "minecraft:block/block", {"ambientocclusion": False})
        z = a / f"items/fair/{n}.json"
        z.parent.mkdir(parents=True, exist_ok=True)
        z.write_text(json.dumps({"model": {"type": "minecraft:model", "model": f"kingdomsatwar:item/fair/{n}"}}) + "\n", encoding="utf8")
        print(n, len(m.elemente), "Quader", m.textur.size, flush=True)
    dinge()


if __name__ == "__main__":
    main()
