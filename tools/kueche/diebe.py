"""
diebe.py – was die Diebesgilde „Die Elstern“ besitzt (Java 2.0, Vorschau 34): ihre Feder und die Rauchkugel, der Tand an den Schnüren (Löffel, Schlüssel, Münzen, Spiegelscherbe, Kelch, Ring,
Perlen, Glöckchen), der zusammengestohlene Sessel der Elster, der Würfeltisch, die Bude des Hehlers, Hängematte und Zielscheibe, dazu das Elsternnest als Block.
Vorn ist −z, 16 Punkte sind ein Block; was an einer Schnur hängt, hängt am Punkt (8, 16, 8).

    diebe.py [--schau AUS.png] [--nur NAME,NAME]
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
from form import drehkoerper, ei, gedreht, kapsel, kasten, kugel, ohne, ring, schnitt, strang, vieleck, walze, weich  # noqa: E402
from gruppen import Gruppe, zusammen  # noqa: E402
from szene import Szene, stoff  # noqa: E402

GOLD = stoff("#e0aa3c", dunkel=0.24, hell=1.0, glanz=0.9, korn=0.1, zelle=1.4, kuehl=15)
GOLD_T = stoff("#a8742a", dunkel=0.18, hell=0.86, glanz=0.6, korn=0.15, zelle=1.3, kuehl=10)
SILBER = stoff("#b9c4d2", dunkel=0.24, hell=1.0, glanz=0.95, korn=0.08, zelle=1.3, kuehl=262)
BRONZE = stoff("#a86a3a", dunkel=0.2, hell=0.96, glanz=0.7, korn=0.2, zelle=1.1, kuehl=20)
EISEN = stoff("#565c66", dunkel=0.14, hell=0.9, glanz=0.5, korn=0.3, zelle=0.9, kuehl=265)
GLAS = stoff("#a9cfe0", dunkel=0.42, hell=1.0, glanz=1.0, korn=0.0, zelle=1.2, kuehl=240)
SCHNUR = stoff("#c2a878", dunkel=0.24, hell=0.96, korn=0.5, zelle=0.7, kuehl=40)
RUBIN = stoff("#d01f3a", dunkel=0.2, hell=1.0, glanz=1.0, korn=0.0, zelle=1.0, kuehl=330)
SAPHIR = stoff("#2f74e0", dunkel=0.2, hell=1.0, glanz=1.0, korn=0.0, zelle=1.0, kuehl=270)
SMARAGD = stoff("#25a75c", dunkel=0.2, hell=1.0, glanz=1.0, korn=0.0, zelle=1.0, kuehl=170)
PERLE = stoff("#f2ece2", dunkel=0.6, hell=1.0, glanz=0.8, korn=0.0, zelle=1.0, kuehl=260)
SCHWARZ = stoff("#23242c", dunkel=0.06, hell=0.62, korn=0.18, zelle=1.2, kuehl=262)
WEISS = stoff("#e9e6e0", dunkel=0.5, hell=1.0, korn=0.14, zelle=1.2, kuehl=262)
BLAU = stoff("#2a4f9c", dunkel=0.14, hell=0.94, glanz=0.5, korn=0.14, zelle=1.2, kuehl=275)
TUERKIS = stoff("#1f7f86", dunkel=0.14, hell=0.94, glanz=0.6, korn=0.1, zelle=1.2, kuehl=250)
HOLZ = stoff("#5d3d25", dunkel=0.14, hell=0.84, korn=0.4, zelle=1.2, kuehl=18)
HOLZ_H = stoff("#8a6340", dunkel=0.18, hell=0.94, korn=0.4, zelle=1.2, kuehl=22)
BLEICH = stoff("#d9cec6", dunkel=0.36, hell=1.0, korn=0.3, zelle=1.3, kuehl=280)
LEDER = stoff("#7a4a2c", dunkel=0.14, hell=0.86, glanz=0.2, korn=0.3, zelle=1.1, kuehl=15)
SAMT = stoff("#5a2378", dunkel=0.12, hell=0.82, korn=0.14, zelle=1.2, kuehl=285)
ROT = stoff("#96212e", dunkel=0.14, hell=0.88, korn=0.16, zelle=1.2, kuehl=335)
WACHS = stoff("#f4e9cd", dunkel=0.55, hell=1.0, korn=0.1, zelle=1.3, kuehl=40)
FLAMME = stoff("#ffb02e", dunkel=0.72, hell=1.0, korn=0.0, zelle=1.0, kuehl=50, eigen=0.9)
STROH = stoff("#d7b25a", dunkel=0.28, hell=1.0, korn=0.6, zelle=0.6, kuehl=35)
TON = stoff("#6a5346", dunkel=0.14, hell=0.84, korn=0.4, zelle=1.0, kuehl=20)
LEINEN = stoff("#b6a078", dunkel=0.26, hell=0.96, korn=0.4, zelle=0.9, kuehl=40)


# =============================================================================================
# Die Feder und die Rauchkugel
# =============================================================================================

def feder() -> Szene:
    """Eine Schwungfeder der Elster: schwarz, in der Mitte weiß, mit blaugrünem Glanz; sie steht leicht gebogen auf ihrem Kiel."""
    sz = Szene()
    mitte = lambda t: np.array((8.0 + 1.9 * math.sin(t * 1.5) * t, 0.4 + 15.2 * t, 8.0))  # noqa: E731
    sz(strang([tuple(mitte(t)) for t in np.linspace(0, 1, 9)], 0.36, 0.16), WEISS.mit(hell=-0.4), wichtig=2)
    for i in range(34):
        t = 0.20 + 0.78 * i / 33
        m = mitte(t)
        breit = 2.9 * math.sin(math.pi * min(1.0, (t - 0.10) / 0.94)) ** 0.55
        for s in (-1, 1):
            b = breit * (0.72 if s > 0 else 1.0)
            ende = m + np.array((s * b, 1.5 + 0.5 * b, 0.0))
            weiss = 0.34 < t < 0.66 and s < 0
            farbe = WEISS if weiss else BLAU if i % 3 == 0 else TUERKIS.mit(hell=-0.5) if i % 3 == 1 else SCHWARZ
            sz(kapsel(tuple(m), tuple(ende), 0.34, 0.24), farbe if t < 0.9 else SCHWARZ)
            sz(kugel(tuple(ende), 0.3), SCHWARZ)
    for x, y, r in ((7.5, 2.9, 0.7), (7.1, 3.7, 0.9), (8.7, 3.9, 0.8), (6.9, 4.6, 1.0), (9.0, 4.7, 0.9)):       # Flaum, nach oben dichter (nicht auf gleicher Höhe: Das sähe aus wie ein Kreuz)
        sz(ei((x, y, 8), (r, r * 0.8, 0.3)), WEISS.mit(hell=-0.3))
    return sz


def feder_schief() -> Szene:
    """Dieselbe für das Bild im Inventar, schräg gelegt."""
    sz = feder()
    for teil in sz.teile:
        teil.form = gedreht(teil.form, (8, 8, 8), z=38)
    return sz


def rauchkugel() -> Szene:
    """Eine gebrannte Tonkugel, mit Schnur umwickelt, oben ein glimmender Docht."""
    sz = Szene()
    m = (8, 6.4, 8)
    sz(kugel(m, 5.4), TON)
    for a in (20, 80, 140):                                                                      # schräg gewickelt (gerade gewickelt stünde vorn ein Kreuz)
        sz(gedreht(ring(m, 5.35, 0.52), m, x=62, y=a), SCHNUR, wichtig=1.3)
    sz(walze((8, 11.8, 8), 1.7, 0.7, 0.2), LEDER, wichtig=1.5)
    sz(strang([(8, 12.2, 8), (8.3, 13.6, 7.8), (9.3, 14.6, 7.6)], 0.42), SCHNUR, wichtig=2)
    sz(kugel((9.5, 14.9, 7.5), 0.72), FLAMME, wichtig=3)
    return sz


# =============================================================================================
# Tand an der Schnur
# =============================================================================================

def schnur(sz: Szene, tief: float, x: float = 0.0):
    sz(strang([(8, 16.5, 8), (8 + x * 0.3 + 0.12, 12.5, 8), (8 + x, tief, 8)], 0.27), SCHNUR, wichtig=1.2)
    sz(kugel((8 + x, tief, 8), 0.5), SCHNUR, wichtig=1.6)


def loeffel():
    sz = Szene()
    schnur(sz, 11.6)
    sz(strang([(8, 11.8, 8), (8, 8.0, 8.15), (8, 5.2, 7.8)], 0.5, 0.42), SILBER)
    sz(ei((8, 11.5, 8), (0.95, 0.8, 0.42)), SILBER)
    sz(ohne(ei((8, 3.0, 8.0), (2.1, 2.9, 1.25)), ei((8, 3.0, 6.7), (1.5, 2.2, 1.0))), SILBER)
    return [Gruppe(sz)]


def schluessel():
    sz = Szene()
    schnur(sz, 12.2)
    sz(gedreht(ring((8, 10.0, 8), 1.9, 0.62), (8, 10, 8), x=90), BRONZE)
    for s in (-1, 1):
        sz(kugel((8 + s * 2.0, 10.0, 8), 0.62), BRONZE, wichtig=1.2)
    sz(kasten((8, 7.6, 8), (0.95, 0.4, 0.6), 0.1), GOLD_T, wichtig=1.2)
    sz(kapsel((8, 8.0, 8), (8, 1.5, 8), 0.58), BRONZE)
    for y, w in ((1.9, 2.2), (3.4, 1.6)):
        sz(kasten((8 + w / 2, y, 8), (w / 2, 0.52, 0.42)), BRONZE)
    sz(kasten((9.9, 2.6, 8), (0.4, 1.0, 0.42)), BRONZE)
    return [Gruppe(sz)]


def muenzen():
    sz = Szene()
    sz(strang([(8, 16.5, 8), (8.1, 10, 8), (8, 1.6, 8)], 0.26), SCHNUR, wichtig=1.2)
    for y, t, r, d in ((11.4, GOLD, 2.0, 18), (7.2, SILBER, 1.8, -32), (3.2, BRONZE, 1.65, 55)):
        m = (8, y, 8)
        muenze = ohne(gedreht(walze(m, r, 0.34, 0.1), m, x=90), kasten(m, (0.42, 0.42, 1.0)))
        sz(gedreht(muenze, m, y=d), t)
        sz(gedreht(gedreht(ring(m, r - 0.25, 0.3), m, x=90), m, y=d), t.mit(hell=0.5), wichtig=1.1)
    return [Gruppe(sz)]


def spiegel():
    sz = Szene()
    schnur(sz, 11.8, -0.4)
    sz(gedreht(vieleck((8, 6.4, 8), [(-2.9, -3.9), (0.5, -5.2), (3.2, -1.6), (1.5, 2.2), (0.9, 5.4), (-1.4, 3.0), (-3.3, 0.6)], 0.4), (8, 6.4, 8), x=90), GLAS.mit(
        flecken=((lambda p, n: np.abs(p[..., 0] * 0.8 + p[..., 1] - 13.4) < 0.7, WEISS), (lambda p, n: np.abs(p[..., 0] * 0.8 + p[..., 1] - 10.4) < 0.3, WEISS))))
    sz(kapsel((5.2, 10.1, 8), (8.4, 11.5, 8), 0.52), EISEN, wichtig=1.2)
    sz(kapsel((8.4, 11.5, 8), (10.9, 8.5, 8), 0.5), EISEN, wichtig=1.2)
    return [Gruppe(sz)]


def kelch():
    sz = Szene()
    schnur(sz, 11.9)
    m = (8, 1.0, 8)
    sz(gedreht(drehkoerper(m, [(0, 0), (2.1, 0), (1.8, 0.6), (0.55, 1.3), (0.5, 3.2), (0.95, 3.8), (0.5, 4.3), (1.6, 5.4), (2.5, 7.2), (2.55, 9.6), (2.05, 9.6), (1.9, 7.5), (0, 6.2)], 0.05), (8, 11, 8), z=7), GOLD)
    for a in range(0, 360, 90):
        w = math.radians(a + 20)
        sz(gedreht(kugel((8 + math.cos(w) * 2.45, 8.6, 8 + math.sin(w) * 2.45), 0.62), (8, 11, 8), z=7), (RUBIN, SAPHIR, SMARAGD, RUBIN)[a // 90], wichtig=2)
    sz(strang([(5.7, 10.2, 8), (8, 12.1, 8), (10.3, 10.0, 8)], 0.3), SCHNUR, wichtig=1.5)
    return [Gruppe(sz)]


def fingerring():
    sz = Szene()
    schnur(sz, 9.9)
    sz(gedreht(ring((8, 6.4, 8), 3.0, 0.72), (8, 6.4, 8), x=90), GOLD)
    sz(walze((8, 2.9, 8), 1.5, 0.7, 0.2), GOLD, wichtig=1.2)
    sz(gedreht(kasten((8, 1.9, 8), (1.15, 1.15, 1.15), 0.3), (8, 1.9, 8), y=45, x=0), SAPHIR, wichtig=2)
    return [Gruppe(sz)]


def perlen():
    sz = Szene()
    schnur(sz, 12.4)
    for i, a in enumerate(np.linspace(0, 2 * math.pi, 17)[:-1]):
        m = (8 + 2.9 * math.sin(a), 7.4 - 4.9 * math.cos(a) * -1.0 - 0.0, 8 + 0.35 * math.sin(a * 3))
        sz(kugel(m, 0.95 if i != 0 else 0.7), PERLE if i % 4 else GOLD, wichtig=1.2)
    sz(ei((8, 1.4, 8), (1.1, 1.5, 0.9)), RUBIN, wichtig=2)
    return [Gruppe(sz)]


def glocke(quer: bool):
    """Die Warnschnur: quer gespannt (von x = 0 bis 16), daran drei Glöckchen, so tief, dass nur wer sich duckt, darunter durchkommt."""
    sz = Szene()
    sz(strang([(-0.2, 15.0, 8), (4, 13.9, 8), (8, 13.6, 8), (12, 13.9, 8), (16.2, 15.0, 8)], 0.3), SCHNUR)
    for x, y, g, t in ((3.4, 13.9, 0.8, SILBER), (8.0, 13.5, 1.0, GOLD), (12.6, 13.9, 0.86, BRONZE)):
        sz(kapsel((x, y, 8), (x, y - 1.2, 8), 0.24), SCHNUR, wichtig=1.2)
        m = (x, y - 1.2 - 3.4 * g, 8)
        sz(drehkoerper(m, [(0, 0), (1.9 * g, 0), (1.75 * g, 0.5 * g), (1.2 * g, 1.5 * g), (0.95 * g, 2.6 * g), (0.5 * g, 3.3 * g), (0, 3.4 * g)], 0.05), t)
        sz(kugel((x, m[1] - 0.25, 8), 0.5 * g), EISEN, wichtig=2)
        sz(ring((x, m[1] + 0.35 * g, 8), 1.85 * g, 0.26), t.mit(hell=0.6), wichtig=1.2)
    return [Gruppe(sz)]


# =============================================================================================
# Im Nest
# =============================================================================================

def sessel():
    """Der Sessel der Elster: eine Truhe als Sitz, violette Kissen, links ein Fass, rechts Bücher und eine Kerze, als Lehne ein riesiger Silberteller zwischen Federn, obendrauf schief eine Krone."""
    sz = Szene()
    rng = random.Random(12)
    # die Truhe: vorn mit Beschlägen; Sitzhöhe 4,6
    sz(kasten((8, 2.0, 7.6), (7.6, 2.0, 5.8), 0.3), HOLZ.mit(flecken=((lambda p, n: np.abs(((p[..., 1]) % 1.5) - 0.75) > 0.62, HOLZ.mit(hell=-0.7)),)))
    for x in (1.4, 8.0, 14.6):
        sz(kasten((x, 2.0, 1.7), (0.7, 2.0, 0.35), 0.1), GOLD_T, wichtig=1)
    sz(kasten((8.0, 2.4, 1.3), (1.2, 1.1, 0.4), 0.1), GOLD, wichtig=1.5)
    sz(weich(1.2, kasten((8, 4.3, 7.2), (6.6, 0.5, 5.2), 0.5), ei((8, 4.6, 7.0), (6.6, 1.2, 5.0))), SAMT)
    for x in (2.0, 14.0):
        for z in (2.6, 11.6):
            sz(kugel((x, 4.1, z), 0.75), GOLD, wichtig=2)
    sz(gedreht(ei((8.4, 8.2, 11.4), (5.0, 3.6, 1.7)), (8.4, 8.2, 11.4), x=12, z=-7), ROT)                    # ein Rückenkissen
    # die Lehne: ein großer Silberteller mit Goldrand
    t = (8, 16.4, 14.2)
    sz(gedreht(walze(t, 10.2, 0.9, 0.3), t, x=82), SILBER.mit(flecken=((lambda p, n: np.abs(((np.hypot(p[..., 0] - 8, p[..., 1] - 16.4)) % 3.2) - 1.6) > 1.42, SILBER.mit(hell=-1.2)),)))
    sz(gedreht(ring(t, 10.0, 0.95), t, x=82), GOLD, wichtig=1.1)
    sz(gedreht(ring(t, 5.4, 0.6), t, x=82), GOLD_T, wichtig=1.1)
    for k in range(12):
        a = k * math.pi / 6
        sz(kugel((8 + math.cos(a) * 7.8, 16.4 + math.sin(a) * 7.8, 13.2 - math.sin(a) * 1.0), 0.78), (RUBIN, SAPHIR, SMARAGD)[k % 3], wichtig=2)
    # Federn rechts und links der Lehne
    for s in (-1, 1):
        for k in range(5):
            a = math.radians(18 + 17 * k)
            fuss = (8 + s * 7.5, 11.0 + k * 1.6, 15.2)
            ende = (fuss[0] + s * math.cos(a) * (9.5 + k * 0.5), fuss[1] + math.sin(a) * (9.5 + k * 0.9), 15.4 + 0.25 * k)
            sz(strang([fuss, tuple((np.array(fuss) * 0.45 + np.array(ende) * 0.55) + np.array((0, 0.7, 0))), ende], 1.15, 0.5), (SCHWARZ, BLAU, TUERKIS, BLAU, SCHWARZ)[k])
            sz(strang([fuss, ende], 0.24), WEISS, wichtig=2)
    # links ein Fass als Armlehne, darauf ein Kelch
    sz(drehkoerper((-2.6, 0, 7.4), [(0, 0), (3.5, 0), (4.3, 3.6), (3.6, 7.6), (0, 7.6)], 0.2), HOLZ_H)
    for y, r in ((1.2, 3.95), (6.3, 3.95)):
        sz(ring((-2.6, y, 7.4), r, 0.5, 1.4), EISEN, wichtig=1.1)
    k = (-3.4, 7.6, 9.2)
    sz(drehkoerper(k, [(0, 0), (1.5, 0), (1.2, 0.5), (0.45, 1.0), (0.45, 2.2), (1.6, 3.4), (1.8, 5.2), (1.4, 5.2), (0, 3.6)], 0.05), GOLD, wichtig=1.2)
    # rechts ein Stapel Bücher, darauf eine Kerze
    y = 0.0
    for i, (f, b, h, d) in enumerate(((ROT, 4.2, 1.7, 6), (BLAU, 3.8, 1.4, -9), (LEDER, 4.0, 1.8, 13), (TUERKIS, 3.4, 1.3, -4), (ROT.mit(hell=-0.6), 3.6, 1.4, 8))):
        m = (18.4 + rng.uniform(-0.3, 0.3), y + h / 2, 7.4)
        sz(gedreht(kasten(m, (b * 0.82, h / 2, b), 0.15), m, y=d), f)
        sz(gedreht(kasten((m[0] + 0.35, m[1], m[2] - 0.2), (b * 0.82, h / 2 - 0.3, b - 0.1)), m, y=d), WEISS.mit(hell=-0.5), wichtig=0.9)
        y += h
    sz(walze((18.6, y + 1.5, 7.2), 0.95, 1.5, 0.2), WACHS, wichtig=1.2)
    sz(drehkoerper((18.6, y + 3.0, 7.2), [(0, 0), (0.62, 0.5), (0.5, 1.5), (0, 2.5)], 0.05), FLAMME, wichtig=3)
    # die Krone, schief auf dem Tellerrand
    c = (13.4, 25.4, 13.2)
    krone = [ring(c, 2.7, 0.62, 1.6)] + [kapsel((c[0] + math.cos(a) * 2.7, c[1] + 0.4, c[2] + math.sin(a) * 2.7), (c[0] + math.cos(a) * 3.0, c[1] + 3.1, c[2] + math.sin(a) * 3.0), 0.6, 0.3) for a in np.linspace(0, 2 * math.pi, 7)[:-1]]
    for f in krone:
        sz(gedreht(f, c, z=-24, x=-6), GOLD, wichtig=1.1)
    for a in np.linspace(0, 2 * math.pi, 7)[:-1]:
        sz(gedreht(kugel((c[0] + math.cos(a) * 3.05, c[1] + 3.5, c[2] + math.sin(a) * 3.05), 0.62), c, z=-24, x=-6), PERLE, wichtig=2)
    # Münzen am Boden
    for _ in range(34):
        w, r = rng.uniform(-math.pi, math.pi), rng.uniform(0.55, 1.0)
        x, z = 8 + math.cos(w) * 15.5 * r, 6.0 + math.sin(w) * 9.5 * r
        if abs(x - 8) < 8.2 and 1.0 < z < 14 or x > 31 or x < -15 or z < -6:
            continue
        m = (x, 0.3 + rng.uniform(0, 0.3), z)
        sz(gedreht(walze(m, 1.05, 0.28, 0.1), m, x=rng.uniform(-22, 22), z=rng.uniform(-22, 22)), (GOLD, GOLD, SILBER, BRONZE)[rng.randrange(4)])
    return [Gruppe(sz)]


def wuerfeltisch():
    """Ein Fass mit runder Platte, darauf Würfel, ein Lederbecher, Münzen, Krüge und ein Kerzenstumpf; zwei Hocker (Sitzhöhe 4,4) bei x = −9 und 25."""
    sz = Szene()
    sz(drehkoerper((8, 0, 8), [(0, 0), (4.2, 0), (5.1, 4.2), (4.2, 8.6), (0, 8.6)], 0.2), HOLZ_H)
    for y, r in ((1.4, 4.65), (7.1, 4.6)):
        sz(ring((8, y, 8), r, 0.55, 1.4), EISEN, wichtig=1.1)
    sz(walze((8, 9.4, 8), 9.2, 0.8, 0.3), HOLZ.mit(flecken=((lambda p, n: np.abs(((p[..., 0]) % 3.4) - 1.7) > 1.58, HOLZ.mit(hell=-0.8)),)))
    sz(ring((8, 9.4, 8), 9.1, 0.5, 1.5), HOLZ.mit(hell=0.5), wichtig=0.9)
    o = 10.2
    for (x, z, d) in ((6.8, 6.4, 20), (9.0, 7.4, 52)):                                            # zwei Würfel
        m = (x, o + 0.85, z)
        sz(gedreht(kasten(m, (0.85, 0.85, 0.85), 0.2), m, y=d), WEISS, wichtig=2)
        for q in ((0.0, 0.9, 0.0), (0.42, 0.9, 0.42), (-0.42, 0.9, -0.42)):
            sz(gedreht(kugel((m[0] + q[0], m[1] + q[1], m[2] + q[2]), 0.24), m, y=d), SCHWARZ, wichtig=4)
    b = (3.6, o, 9.6)
    sz(gedreht(drehkoerper(b, [(0, 0), (1.5, 0), (1.9, 3.4), (1.5, 3.4), (1.2, 0.6), (0, 0.6)], 0.1), (3.6, o + 1.4, 9.6), z=82, y=30), LEDER, wichtig=1.2)
    for i, (x, z, n) in enumerate(((11.6, 4.4, 4), (13.2, 6.0, 2), (4.6, 4.6, 3), (12.0, 11.6, 5))):  # Münzstapel
        for k in range(n):
            sz(walze((x + 0.12 * (k % 2), o + 0.26 + 0.52 * k, z), 1.05, 0.25, 0.08), (GOLD, SILBER, BRONZE)[(i + k) % 3], wichtig=1.3)
    for x, z in ((1.9, 6.0), (13.9, 9.2)):                                                       # Krüge
        sz(drehkoerper((x, o, z), [(0, 0), (1.5, 0), (1.6, 3.0), (1.3, 3.0), (1.2, 2.2), (0, 2.2)], 0.1), HOLZ_H, wichtig=1.1)
        sz(ring((x, o + 0.8, z), 1.55, 0.26, 1.3), EISEN, wichtig=1.5)
        sz(gedreht(ring((x + (1.9 if x > 8 else -1.9), o + 1.6, z), 0.9, 0.34), (x + (1.9 if x > 8 else -1.9), o + 1.6, z), x=90), HOLZ_H, wichtig=1.1)
    sz(drehkoerper((8.0, o, 12.6), [(0, 0), (1.9, 0), (1.4, 0.5), (1.0, 0.9), (0.95, 2.4), (0, 2.5)], 0.15), WACHS, wichtig=1.2)
    sz(drehkoerper((8.0, o + 2.5, 12.6), [(0, 0), (0.6, 0.5), (0.5, 1.4), (0, 2.4)], 0.05), FLAMME, wichtig=3)
    for x in (-9.0, 25.0):                                                                       # die Hocker
        sz(walze((x, 3.9, 8), 4.3, 0.6, 0.25), HOLZ_H)
        for k in range(3):
            a = k * 2.094 + 0.5
            sz(kapsel((x + math.cos(a) * 2.6, 3.5, 8 + math.sin(a) * 2.6), (x + math.cos(a) * 3.7, 0.4, 8 + math.sin(a) * 3.7), 0.7), HOLZ)
    return [Gruppe(sz)]


def hehlerbude():
    """Zwei Fässer, darüber Bretter und ein schwarz-weißes Tuch, darauf, was vom Wagen gefallen ist; hinten zwei Stangen mit einer Schnur voller Ringe und einem Schild mit Feder."""
    sz = Szene()
    rng = random.Random(5)
    for x in (-5.0, 21.0):
        sz(drehkoerper((x, 0, 8), [(0, 0), (4.6, 0), (5.5, 4.6), (4.6, 9.4), (0, 9.4)], 0.2), HOLZ_H)
        for y in (1.5, 7.8):
            sz(ring((x, y, 8), 5.0, 0.55, 1.4), EISEN, wichtig=1.1)
    sz(kasten((8, 10.0, 8), (20.0, 0.7, 6.6), 0.2), HOLZ)
    def tuch(p):
        x, y, z = p[..., 0], p[..., 1], p[..., 2]
        falte = 0.35 * np.sin(x * 1.3) + 0.25 * np.sin(x * 2.7)
        oben = np.maximum(np.maximum(np.abs(y - 11.0) - 0.36, np.abs(x - 8) - 19.0), np.abs(z - 7.6) - 6.9)
        saum = 4.4 + 1.5 * np.abs(np.sin(x * 0.42))
        vorn = np.maximum(np.maximum(np.abs(z - 0.9 - falte * 0.6) - 0.36, np.abs(x - 8) - 19.0), np.maximum(y - 11.2, saum - y))
        return np.minimum(oben, vorn)
    sz(tuch, SCHWARZ.mit(flecken=((lambda p, n: (np.floor((p[..., 0] + 11.0) / 7.6) % 2) > 0.5, WEISS),)))
    o = 11.4
    # ein Kissen mit Ringen
    sz(ei((1.0, o + 0.8, 6.8), (4.6, 1.3, 3.6)), SAMT)
    for i, (x, z) in enumerate(((-1.0, 6.2), (1.2, 7.8), (2.9, 5.8))):
        sz(gedreht(ring((x, o + 2.6, z), 1.0, 0.4), (x, o + 2.6, z), x=90), GOLD if i != 1 else SILBER, wichtig=1.5)
        sz(kugel((x, o + 3.8, z), 0.62), (RUBIN, SAPHIR, SMARAGD)[i], wichtig=2)
    # eine Vase, ein Kerzenleuchter, ein Dolch, ein Spiegel, eine Schatulle
    sz(drehkoerper((-7.6, o, 8.6), [(0, 0), (1.7, 0), (3.1, 2.6), (2.6, 5.0), (1.2, 6.6), (1.5, 8.2), (1.1, 8.2), (0, 6.2)], 0.1), WEISS.mit(flecken=((lambda p, n: np.abs(((p[..., 1]) % 2.6) - 1.3) > 1.0, BLAU),)))
    sz(drehkoerper((9.4, o, 9.6), [(0, 0), (2.2, 0), (1.8, 0.7), (0.5, 1.4), (0.5, 5.0), (1.3, 5.6), (1.3, 6.4), (0, 6.4)], 0.1), SILBER)
    sz(walze((9.4, o + 7.6, 9.6), 0.8, 1.3, 0.2), WACHS)
    sz(drehkoerper((9.4, o + 8.9, 9.6), [(0, 0), (0.55, 0.45), (0.45, 1.3), (0, 2.2)], 0.05), FLAMME, wichtig=3)
    d = (13.4, o + 0.5, 4.6)
    sz(gedreht(kapsel((9.6, o + 0.5, 4.6), (14.4, o + 0.5, 4.6), 0.55, 0.3), d, y=-16), SILBER, wichtig=1.4)
    sz(gedreht(kasten((15.0, o + 0.5, 4.6), (0.5, 0.5, 1.7), 0.1), d, y=-16), GOLD, wichtig=1.4)
    sz(gedreht(kapsel((15.2, o + 0.5, 4.6), (18.0, o + 0.5, 4.6), 0.62), d, y=-16), LEDER, wichtig=1.4)
    sz(kasten((20.6, o + 1.9, 8.2), (3.4, 1.9, 2.5), 0.3), ROT)
    sz(kasten((20.6, o + 2.0, 5.6), (0.8, 0.9, 0.3), 0.1), GOLD, wichtig=1.5)
    for s in (-1, 1):
        sz(kasten((20.6 + s * 3.0, o + 1.9, 8.2), (0.4, 2.0, 2.7), 0.1), GOLD_T, wichtig=1.1)
    for _ in range(12):
        m = (rng.uniform(13, 18), o + 0.3, rng.uniform(7.6, 11.6))
        sz(gedreht(walze(m, 1.0, 0.26, 0.08), m, x=rng.uniform(-14, 14)), (GOLD, SILBER, BRONZE)[rng.randrange(3)], wichtig=1.2)
    # hinten: zwei Stangen, die Schnur, das Schild
    for x in (-10.5, 26.5):
        sz(kapsel((x, 0.6, 15.0), (x, 30.5, 15.0), 0.95, 0.75), BLEICH)
    sz(strang([(-10.5, 29.0, 15), (-2, 26.6, 15), (8, 25.8, 15), (18, 26.6, 15), (26.5, 29.0, 15)], 0.34), SCHNUR)
    for i, x in enumerate((-6.5, -2.6, 1.4, 14.8, 18.8, 22.6)):
        y = 25.9 + ((x - 8) / 18.5) ** 2 * 3.0
        sz(kapsel((x, y, 15), (x, y - 2.0, 15), 0.22), SCHNUR, wichtig=1.2)
        m = (x, y - 3.3, 15)
        if i % 3 == 0:
            sz(gedreht(ring(m, 1.3, 0.42), m, x=90), GOLD, wichtig=1.3)
        elif i % 3 == 1:
            sz(gedreht(walze(m, 1.4, 0.3, 0.1), m, x=90), SILBER, wichtig=1.3)
        else:
            sz(ei(m, (0.8, 1.5, 0.7)), RUBIN if i < 3 else SAPHIR, wichtig=1.3)
    schild = (8, 21.8, 15)
    sz(kasten(schild, (4.4, 3.2, 0.6), 0.4), HOLZ)
    sz(strang([(5.0, 19.8, 14.1), (8.0, 21.6, 14.1), (11.2, 24.0, 14.1)], 0.3), WEISS, wichtig=2)
    for k in range(9):
        q = np.array((5.6, 20.2, 14.15)) + np.array((5.2, 3.5, 0)) * (k / 8)
        for s in (-1, 1):
            sz(kapsel(tuple(q), tuple(q + np.array((0.6 - s * 0.9, 0.9 + s * 0.8, 0))), 0.34), BLAU if k % 2 else WEISS, wichtig=1.8)
    return [Gruppe(sz)]


def haengematte():
    """Eine Hängematte zwischen zwei Pfosten (bei x = −15 und 31): ein durchhängendes Netz mit Decke und Kissen."""
    sz = Szene()
    netz = stoff("#c9b48a", dunkel=0.28, hell=1.0, korn=0.3, zelle=0.8, kuehl=40)
    def bahn(p):
        x, y, z = p[..., 0], p[..., 1], p[..., 2]
        u = (x - 8) / 20.0
        tief = 5.2 + 9.0 * u ** 2
        breit = 5.6 * np.sqrt(np.clip(1 - u ** 4, 0.02, 1))
        rund = 2.6 * ((z - 8) / 5.6) ** 2
        return np.maximum(np.maximum(np.abs(y - tief - rund) - 0.42, np.abs(z - 8) - breit), np.abs(x - 8) - 18.6) * 0.8
    sz(bahn, netz.mit(flecken=((lambda p, n: (np.abs(((p[..., 0] + p[..., 2]) % 2.4) - 1.2) < 0.34) | (np.abs(((p[..., 0] - p[..., 2]) % 2.4) - 1.2) < 0.34), netz.mit(hell=-1.5)),)))
    for s in (-1, 1):
        for z in (-3.6, -1.2, 1.2, 3.6):
            sz(strang([(8 + s * 18.0, 13.0, 8 + z * 0.8), (8 + s * 21.0, 13.9, 8 + z * 0.35), (8 + s * 23.4, 14.6, 8)], 0.3), SCHNUR, wichtig=1.1)
        sz(ring((8 + s * 23.3, 14.6, 8), 0.9, 0.4), EISEN, wichtig=1.5)
    def decke(p):
        x, y, z = p[..., 0], p[..., 1], p[..., 2]
        u = (x - 8) / 20.0
        tief = 6.3 + 9.0 * u ** 2 + 2.3 * ((z - 8) / 5.6) ** 2 + 0.3 * np.sin(x * 1.1 + z * 0.6)
        return np.maximum(np.maximum(np.abs(y - tief) - 0.62, np.abs(z - 8) - 5.2), np.abs(x - 14.4) - 8.6) * 0.8
    sz(decke, BLAU.mit(flecken=((lambda p, n: np.abs(((p[..., 0]) % 4.4) - 2.2) > 1.7, WEISS),)))
    sz(gedreht(ei((-6.6, 11.4, 8), (3.4, 1.7, 4.4)), (-6.6, 11.4, 8), z=-22), WEISS)
    return [Gruppe(sz)]


def zielscheibe():
    """Eine Scheibe aus Stroh an der Wand (die Rückseite bei z = 15), mit gemalten Ringen und drei Messern darin."""
    sz = Szene()
    m = (8, 9, 13.2)
    def farbe(p, r0, r1):
        r = np.hypot(p[..., 0] - 8, p[..., 1] - 9)
        return (r >= r0) & (r < r1) & (p[..., 2] < 12.2)
    sz(gedreht(walze(m, 9.0, 1.7, 0.5), m, x=90), STROH.mit(flecken=((lambda p, n: farbe(p, 0, 1.7), BLAU), (lambda p, n: farbe(p, 1.7, 3.6), WEISS), (lambda p, n: farbe(p, 3.6, 5.4), SCHWARZ), (lambda p, n: farbe(p, 5.4, 7.0), WEISS))))
    sz(gedreht(ring(m, 8.9, 0.9), m, x=90), SCHNUR, wichtig=1.1)
    for x, y, w in ((7.2, 9.6, 8), (10.6, 11.6, -14), (4.6, 6.4, 20)):
        q = (x, y, 11.4)
        for f, t in ((kasten((x, y, 9.4), (0.34, 0.75, 2.2), 0.1), SILBER), (kasten((x, y, 7.2), (0.5, 1.25, 0.3), 0.1), EISEN), (kapsel((x, y, 7.0), (x, y, 4.4), 0.62), LEDER)):
            sz(gedreht(f, q, x=w, y=w * 0.6), t, wichtig=1.6)
    return [Gruppe(sz)]


def nest(voll: bool = True):
    """Ein Elsternnest: dicht verflochtene Zweige, innen Lehm und Gras, darin zwei gesprenkelte Eier und was glänzt (oder nur noch die Eier)."""
    sz = Szene()
    rng = random.Random(9)
    sz(ohne(ei((8, 2.4, 8), (7.0, 4.4, 7.0)), ei((8, 7.0, 8), (5.0, 4.6, 5.0)), kasten((8, -5, 8), (12, 5, 12))), stoff("#6b5234", dunkel=0.14, hell=0.84, korn=0.5, zelle=0.7, kuehl=25))
    for i in range(96):
        a = rng.uniform(0, 2 * math.pi)
        r = rng.uniform(5.2, 7.3)
        y = rng.uniform(0.5, 6.2)
        r *= 1.0 - 0.10 * abs(y - 3.4) / 3.0
        p = np.array((8 + math.cos(a) * r, y, 8 + math.sin(a) * r))
        t = np.array((-math.sin(a), rng.uniform(-0.35, 0.35), math.cos(a)))
        t = t / np.linalg.norm(t) + np.array((math.cos(a), 0, math.sin(a))) * rng.uniform(-0.3, 0.35)
        l = rng.uniform(2.2, 4.2)
        e0, e1 = np.clip(p - t * l, 0.2, 15.8), np.clip(p + t * l, 0.2, 15.8)
        sz(kapsel(tuple(e0), tuple(e1), rng.uniform(0.3, 0.5)), (HOLZ, HOLZ_H, HOLZ.mit(hell=0.7), BLEICH.mit(hell=-1.0))[i % 4])
    ei_ = stoff("#a9cbb4", dunkel=0.44, hell=1.0, korn=0.1, zelle=1.0, kuehl=190)
    fleck = stoff("#6a6a42", dunkel=0.2, hell=0.8, korn=0.2, zelle=0.8, kuehl=60)
    for m, d in (((6.4, 3.9, 8.8), 20), ((8.8, 3.8, 9.8), -35)):
        sz(gedreht(ei(m, (1.35, 1.15, 1.85)), m, y=d), ei_.mit(flecken=((lambda p, n: np.sin(p[..., 0] * 5.1) * np.sin(p[..., 1] * 6.3 + 1) * np.sin(p[..., 2] * 4.7) > 0.34, fleck),)), wichtig=1.5)
    if not voll:
        return [Gruppe(sz)]
    sz(gedreht(walze((9.8, 3.8, 6.6), 1.5, 0.3, 0.1), (9.8, 3.8, 6.6), x=24, z=18), GOLD, wichtig=1.6)
    sz(gedreht(ring((6.6, 4.0, 5.8), 1.2, 0.42), (6.6, 4.0, 5.8), x=38, z=10), GOLD, wichtig=1.6)
    sz(kugel((6.0, 4.9, 4.9), 0.62), RUBIN, wichtig=3)
    sz(strang([(10.6, 3.8, 9.2), (11.2, 5.2, 7.6), (11.6, 6.6, 6.2)], 0.45), SILBER, wichtig=1.6)
    sz(ei((11.9, 7.3, 5.6), (0.8, 0.6, 1.1)), SILBER, wichtig=1.6)
    return [Gruppe(sz)]


# =============================================================================================
# Elstern (gezeichnet von FlockRenderer: Leib, je Seite Arm und Schwinge; 22 Punkte lang, im Spiel halb so groß)
# =============================================================================================

GLANZ = BLAU.mit(flecken=((lambda p, n: np.sin(p[..., 2] * 1.9) > 0.45, TUERKIS),))


def _kopf(sz: Szene, m, nick: float = 0.0):
    """Kopf mit Schnabel; ``m`` ist die Mitte des Schädels, der Schnabel zeigt nach −z."""
    x, y, z = m
    sz(ei(m, (2.1, 2.0, 2.3)), SCHWARZ)
    sz(kapsel((x, y - 0.3, z - 1.7), (x, y - 0.75 + nick, z - 4.9), 0.85, 0.32), SCHWARZ.mit(hell=0.7))
    for s in (-1, 1):
        sz(kugel((x + s * 1.65, y + 0.45, z - 1.0), 0.48), WEISS.mit(hell=0.8), wichtig=3)
        sz(kugel((x + s * 1.9, y + 0.45, z - 1.15), 0.36), SCHWARZ, wichtig=4)


def _leib(dreh: float, mitte):
    """Der Leib: schwarze Brust und schwarzer Rücken, weißer Bauch, weiße Schultern."""
    def weiss(p, n):
        w = math.radians(-dreh)
        y = (p[..., 1] - mitte[1]) * math.cos(w) - (p[..., 2] - mitte[2]) * math.sin(w)
        z = (p[..., 1] - mitte[1]) * math.sin(w) + (p[..., 2] - mitte[2]) * math.cos(w)
        bauch = (y < -0.35) & (z > -1.6) & (z < 4.4)
        schulter = (np.abs(p[..., 0] - 8) > 1.55) & (y > 0.1) & (y < 1.7) & (z > -2.6) & (z < 2.2)
        return bauch | schulter
    return SCHWARZ.mit(flecken=((weiss, WEISS),))


def _schwanz(sz: Szene, von, bis, faecher: float):
    von, bis = np.array(von, float), np.array(bis, float)
    for k in range(-2, 3):
        e = bis + np.array((k * faecher, -0.12 * abs(k), 0.0)) - (bis - von) * 0.10 * abs(k)
        sz(gedreht(kapsel(tuple(von + np.array((k * 0.35, 0, 0))), tuple(e), 0.55, 0.62), tuple(von)), GLANZ if k % 2 else SCHWARZ.mit(hell=0.5))


def vogel_fliegt():
    sz = Szene()
    m = (8, 8, 7.6)
    sz(ei(m, (2.5, 2.35, 4.9)), _leib(0, m))
    _kopf(sz, (8, 8.9, 2.3))
    _schwanz(sz, (8, 8.3, 11.4), (8, 8.5, 22.0), 0.95)
    for s in (-1, 1):
        sz(kapsel((8 + s * 0.9, 6.2, 9.6), (8 + s * 1.0, 6.0, 12.4), 0.36), SCHWARZ, wichtig=1.5)
    return [Gruppe(sz)]


def vogel_sitzt():
    """Aufrecht auf dem Ast (die Füße bei y = 6, denn darunter hängt noch der lange Schwanz); die Flügel liegen an."""
    sz = Szene()
    f = 6.0
    m = (8, f + 5.6, 8.0)
    sz(gedreht(ei(m, (2.5, 2.5, 4.6)), m, x=38), _leib(38, m))
    _kopf(sz, (8, f + 10.1, 4.6), 0.2)
    _schwanz(sz, (8, f + 3.2, 10.8), (8, f - 4.8, 17.6), 0.42)
    for s in (-1, 1):
        w = (8 + s * 2.2, f + 5.6, 8.6)
        sz(gedreht(ei(w, (0.72, 1.8, 4.4)), w, x=40), GLANZ.mit(flecken=((lambda p, n: (p[..., 1] > f + 6.9) & (p[..., 2] < 8.2), WEISS),)))
        sz(kapsel((8 + s * 1.0, f + 3.2, 8.2), (8 + s * 1.0, f + 0.5, 7.6), 0.36), SCHWARZ, wichtig=1.5)
        sz(kapsel((8 + s * 1.0, f + 0.45, 6.6), (8 + s * 1.0, f + 0.45, 8.4), 0.36), SCHWARZ, wichtig=1.5)
    return [Gruppe(sz)]


def _arm(s: int):
    """Der innere Flügel: die Schulter liegt bei (8, 8, 8), er reicht 6 Punkte nach außen."""
    sz = Szene()
    def form(p):
        u = (p[..., 0] - 8) * s
        vorn, hinten = 5.9 + 0.10 * u, 11.9 - 0.06 * u ** 1.0
        return np.maximum(np.maximum(-u - 0.4, u - 6.2), np.maximum(np.maximum(vorn - p[..., 2], p[..., 2] - hinten), np.abs(p[..., 1] - 8) - 0.5))
    sz(form, GLANZ.mit(flecken=((lambda p, n: (p[..., 2] < 7.6) & ((p[..., 0] - 8) * s < 3.4), WEISS), (lambda p, n: p[..., 2] < 7.2, SCHWARZ))))
    return [Gruppe(sz)]


def _schwinge(s: int):
    """Die Handschwingen: weiß mit schwarzem Rand, am Gelenk (8, 8, 8), 9 Punkte weit, am Ende gefingert."""
    sz = Szene()
    for k in range(6):
        a = math.radians(8 + k * 13)
        lang = 9.4 - 0.75 * k
        von = np.array((8 - s * 0.2, 8.0, 6.6 + k * 0.85))
        bis = von + np.array((s * math.cos(a) * lang, 0.0, math.sin(a) * lang * 0.72))
        sz(kapsel(tuple(von), tuple(bis), 0.56, 0.46), SCHWARZ)
        sz(kapsel(tuple(von * 0.78 + bis * 0.22), tuple(von * 0.22 + bis * 0.78), 0.66, 0.58), WEISS, wichtig=1.6)
    return [Gruppe(sz)]


TEILE = {"vogel_fliegt": vogel_fliegt, "vogel_sitzt": vogel_sitzt, "vogel_arm_l": lambda: _arm(1), "vogel_arm_r": lambda: _arm(-1), "vogel_schwinge_l": lambda: _schwinge(1), "vogel_schwinge_r": lambda: _schwinge(-1),
         "tand_0": loeffel, "tand_1": schluessel, "tand_2": muenzen, "tand_3": spiegel, "tand_4": kelch, "tand_5": fingerring, "tand_6": perlen, "tand_glocke": lambda: glocke(True),
         "den_throne": sessel, "den_dice": wuerfeltisch, "den_stall": hehlerbude, "den_hammock": haengematte, "den_target": zielscheibe}
BLOECKE = {"magpie_nest": nest, "magpie_nest_leer": lambda: nest(False)}
DINGE = {"magpie_feather": (feder, dict(neigung=0, drehung=180)), "smoke_ball": (rauchkugel, dict(neigung=24, drehung=200)),
         "trinket": (lambda: muenzen()[0].szene, dict(neigung=6, drehung=196)), "bell_string": (lambda: glocke(True)[0].szene, dict(neigung=8, drehung=196))}
FEDERHAND = {"thirdperson_righthand": ((-20, 180, 0), (0, 4.5, 1.0), 0.6), "thirdperson_lefthand": ((-20, 180, 0), (0, 4.5, 1.0), 0.6), "firstperson_righthand": ((-12, 200, -12), (1.0, 3.6, 0.5), 0.68),
             "firstperson_lefthand": ((-12, 160, 12), (1.0, 3.6, 0.5), 0.68), "ground": ((0, 0, 0), (0, 2, 0), 0.5), "fixed": ((0, 180, 0), (0, 0, 0), 1.0), "head": ((0, 180, 0), (0, 13, 0), 0.9), "gui": ((0, 180, 0), (0, 0, 0), 1.0)}
KUGELHAND = {"thirdperson_righthand": ((0, 180, 0), (0, 2.4, 1.0), 0.4), "thirdperson_lefthand": ((0, 180, 0), (0, 2.4, 1.0), 0.4), "firstperson_righthand": ((0, 200, 0), (1.0, 3.2, 0.5), 0.46),
             "firstperson_lefthand": ((0, 160, 0), (1.0, 3.2, 0.5), 0.46), "ground": ((0, 0, 0), (0, 2, 0), 0.4), "fixed": ((0, 180, 0), (0, 0, 0), 0.9), "head": ((0, 180, 0), (0, 13, 0), 0.9), "gui": ((24, 200, 0), (0, 0, 0), 0.9)}


def main() -> None:
    nur = sys.argv[sys.argv.index("--nur") + 1].split(",") if "--nur" in sys.argv else [*TEILE, *BLOECKE, *DINGE]
    a = ASSETS / "kingdomsatwar"
    bilder = []
    for n in nur:
        m = zusammen(TEILE[n]()) if n in TEILE else zusammen(BLOECKE[n]()) if n in BLOECKE else voxel.modell(DINGE[n][0]())
        print(n, len(m.elemente), "Quader", m.textur.size, flush=True)
        if "--schau" in sys.argv:
            import schau
            gross = n.startswith("den_")
            bilder.append(schau.zeige(m.elemente, m.textur, groesse=(640, 560) if gross else (300, 320), drehung=205, neigung=18 if gross else 14, mass=13 if gross else 16, mitte=(8, 13 if gross else 8, 8), grund=(112, 120, 132)))
            continue
        if n in BLOECKE:
            voxel.schreibe(m, a / f"models/block/nest/{n}.json", a / f"textures/block/nest/{n}.png", f"kingdomsatwar:block/nest/{n}", "minecraft:block/block", {"ambientocclusion": False})
            continue
        extra = {"ambientocclusion": False}
        if n in DINGE:
            import bild
            bild.zeichne((feder_schief if n == "magpie_feather" else DINGE[n][0])(), **DINGE[n][1]).save(a / f"textures/item/{n}.png")
            halt = FEDERHAND if n == "magpie_feather" else KUGELHAND
            extra = {"display": {k: {"rotation": list(r), "translation": list(t), "scale": [s, s, s]} for k, (r, t, s) in halt.items()}, "gui_light": "front"}
        voxel.schreibe(m, a / f"models/item/fair/{n}.json", a / f"textures/item/fair/{n}.png", f"kingdomsatwar:item/fair/{n}", "minecraft:block/block", extra)
        if n not in DINGE:
            (a / f"items/fair/{n}.json").write_text(json.dumps({"model": {"type": "minecraft:model", "model": f"kingdomsatwar:item/fair/{n}"}}) + "\n", encoding="utf8")
    if bilder:
        from PIL import Image
        reihe = 3 if bilder[0].width > 400 else 6
        zeilen = [bilder[i:i + reihe] for i in range(0, len(bilder), reihe)]
        b = Image.new("RGB", (max(sum(x.width + 4 for x in z) for z in zeilen), sum(max(x.height for x in z) + 4 for z in zeilen)))
        y = 0
        for z in zeilen:
            x = 0
            for i in z:
                b.paste(i, (x, y)); x += i.width + 4
            y += max(i.height for i in z) + 4
        b.save(sys.argv[sys.argv.index("--schau") + 1])


if __name__ == "__main__":
    main()
