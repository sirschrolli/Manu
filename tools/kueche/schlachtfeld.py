"""
schlachtfeld.py – was nach einer Feldschlacht liegen bleibt (seit 2.0, Teil 10): Schwert, Axt, Speer, Pfeile, Schild, Helm, Banner, Wagenrad, dazu das Gras, das nach Tagen darüberwächst,
und die Gräber der Gefallenen. Schreibt models/block/relic/*.json, textures/block/relic/*.png und blockstates/battle_relic.json, war_grave.json.

    schlachtfeld.py [--schau AUS.png] [--nur NAME,NAME]
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import numpy as np  # noqa: E402
import tafel  # noqa: E402

tafel.laden()
import voxel  # noqa: E402
from bloecke import ASSETS, gewendet  # noqa: E402
from form import ei, gedreht, geschoben, huckelig, kapsel, kasten, kugel, ohne, ring, strang, vereint, vieleck, walze, halbraum, schnitt  # noqa: E402
from geschirr import GOLD, HOLZ, HOLZ_DUNKEL, maserung  # noqa: E402
from szene import Szene, Teil, stoff  # noqa: E402

STAHL = stoff("#a9b0b8", dunkel=0.2, hell=0.98, glanz=0.5, korn=0.5, zelle=1.3, kuehl=250)
STAHL_ALT = stoff("#7d8288", dunkel=0.16, hell=0.86, glanz=0.25, korn=0.8, zelle=1.0, kuehl=250)
ROST = stoff("#8a5230", dunkel=0.16, hell=0.8, korn=1.0, zelle=0.7, kuehl=20)
LEDER = stoff("#5a3b26", dunkel=0.14, hell=0.78, korn=0.5, zelle=0.6, kuehl=15)
ERDE = stoff("#6b4e35", dunkel=0.16, hell=0.76, korn=1.1, zelle=0.9, kuehl=15)
ERDE_HELL = stoff("#8a6a49", dunkel=0.2, hell=0.84, korn=1.1, zelle=0.9, kuehl=20)
STEIN = stoff("#8d8f8d", dunkel=0.2, hell=0.9, korn=0.9, zelle=1.1, kuehl=240)
STEIN_DUNKEL = stoff("#6d706f", dunkel=0.16, hell=0.82, korn=0.9, zelle=1.1, kuehl=240)
FEDER = stoff("#e6e0d2", dunkel=0.36, hell=1.0, korn=0.4, zelle=0.6, kuehl=250)
FEDER_ROT = stoff("#a8332c", dunkel=0.16, hell=0.86, korn=0.4, zelle=0.6, kuehl=345)
GRAS = stoff("#6f9a3c", dunkel=0.2, hell=0.9, korn=0.9, zelle=0.7, kuehl=120)
MOOS = stoff("#5f7f35", dunkel=0.18, hell=0.82, korn=1.0, zelle=0.6, kuehl=120)
MOHN = stoff("#c5302a", dunkel=0.2, hell=0.92, korn=0.3, zelle=0.6, kuehl=345)
SCHWARZ = stoff("#2b2624", dunkel=0.06, hell=0.5, korn=0.3, zelle=0.6, kuehl=20)
GOLDEN = GOLD

#: die sechzehn Farben (Feld der Wappen), etwas verwittert
FARBEN = {"white": "#d9d6cd", "orange": "#cf7a26", "magenta": "#a8469f", "light_blue": "#5c9cc4", "yellow": "#d9b53a", "lime": "#79a838", "pink": "#cf8398", "gray": "#4c5054",
          "light_gray": "#959692", "cyan": "#2f7f86", "purple": "#6d3a94", "blue": "#34489a", "brown": "#6c4629", "green": "#4a6a2a", "red": "#9c2a28", "black": "#2a2a2f"}


def tuch(farbe):
    return stoff(farbe, dunkel=0.13, hell=0.9, korn=0.6, zelle=0.7, kuehl=280)


def erdhaufen(sz, x, z, r=2.0, h=1.0, saat=1):
    sz(huckelig(ei((x, 0.0, z), (r, h, r * 0.92)), 0.35, 0.9, saat), ERDE)
    for i in range(5):
        a = saat * 1.7 + i * 1.256
        sz(kugel((x + np.cos(a) * r * 0.95, 0.25, z + np.sin(a) * r * 0.9), 0.42 + 0.1 * (i % 3)), ERDE_HELL if i % 2 else ERDE)


def gekippt(teile, um, x=0.0, y=0.0, z=0.0):
    """Dreht mehrere (Form, Stoff, wichtig) gemeinsam."""
    return [(gedreht(f, um, x=x, y=y, z=z), s, w) for f, s, w in teile]


def klinge(sz, teile):
    for f, s, w in teile:
        sz(f, s, wichtig=w)


def schwert() -> Szene:
    """Ein Langschwert, schräg im Boden, die Schneide voller Scharten."""
    sz = Szene()
    m = (8.0, 0.0, 8.0)
    rost = lambda p, n: (np.sin(p[..., 1] * 1.9 + p[..., 0] * 2.3) > 0.62)
    blatt = kasten((8.0, 4.4, 8.0), (0.85, 5.6, 0.28), 0.1)
    blatt = ohne(blatt, kugel((8.95, 6.8, 8.0), 0.42), kugel((7.1, 4.2, 8.0), 0.36))
    teile = [(blatt, STAHL.mit(flecken=((rost, ROST),)), 1.5),
             (kasten((8.0, 4.8, 8.0), (0.22, 4.9, 0.36), 0.05), STAHL_ALT, 1.6),
             (kapsel((5.5, 10.2, 8.0), (10.5, 10.2, 8.0), 0.55), STAHL_ALT, 2),
             (kugel((5.4, 10.2, 8.0), 0.72), STAHL_ALT, 2), (kugel((10.6, 10.2, 8.0), 0.72), STAHL_ALT, 2),
             (kapsel((8.0, 10.6, 8.0), (8.0, 13.6, 8.0), 0.58), LEDER, 2),
             (kugel((8.0, 14.3, 8.0), 0.92), GOLDEN.mit(hell=-0.6), 2)]
    klinge(sz, gekippt(teile, m, x=16, y=24, z=-31))
    erdhaufen(sz, 7.6, 7.8, 2.3, 1.1, 3)
    return sz


def axt() -> Szene:
    """Die Streitaxt steckt mit dem Blatt im Boden, der Stiel ragt heraus."""
    sz = Szene()
    m = (8.0, 2.6, 8.0)
    blatt = vieleck((8.0, 2.6, 8.0), [(-4.4, -3.2), (-2.4, -3.6), (0.2, -1.1), (0.2, 1.1), (-2.4, 3.6), (-4.4, 3.2), (-5.0, 0.0)], 0.36, 0.08)
    # Vieleck liegt flach: aufrichten
    blatt = gedreht(blatt, (8.0, 2.6, 8.0), x=90)
    teile = [(kapsel((8.0, 1.2, 8.0), (8.0, 14.0, 8.0), 0.54, 0.46), HOLZ_DUNKEL, 1.4), (blatt, STAHL, 1.6), (kasten((8.0, 2.6, 8.0), (0.85, 1.35, 0.75), 0.15), STAHL_ALT, 1.7),
             (walze((8.0, 10.4, 8.0), 0.64, 1.5, 0.1), LEDER, 1.6), (kugel((8.0, 14.1, 8.0), 0.7), STAHL_ALT, 1.6)]
    # das Blatt zeigt nach unten in die Erde, der Stiel ragt schräg nach oben
    klinge(sz, gekippt(teile, m, y=24, z=-47))
    erdhaufen(sz, 5.4, 7.2, 2.6, 1.3, 5)
    return sz


def speer() -> Szene:
    """Ein Speer, in der Mitte zerbrochen: Das eine Ende steht, das andere liegt daneben."""
    sz = Szene()
    m = (6.4, 0.0, 9.4)
    teile = [(kapsel((6.4, 0.0, 9.4), (6.4, 8.6, 9.4), 0.44), HOLZ, 1.4)]
    for i, (dx, dz, h) in enumerate(((0.25, 0.1, 10.0), (-0.2, 0.2, 9.5), (0.0, -0.25, 9.7))):
        teile.append((kapsel((6.4 + dx * 0.6, 8.2, 9.4 + dz * 0.6), (6.4 + dx * 1.6, h, 9.4 + dz * 1.6), 0.2, 0.08), HOLZ.mit(hell=1.4), 2))
    klinge(sz, gekippt(teile, m, x=9, z=17))
    # das abgebrochene Stück mit der Spitze
    a, b = np.array((3.0, 0.55, 4.2)), np.array((11.4, 0.6, 6.0))
    sz(kapsel(tuple(a), tuple(b), 0.42), HOLZ, wichtig=1.4)
    sz(kapsel((2.2, 0.55, 3.9), (3.2, 0.55, 4.3), 0.12, 0.3), HOLZ.mit(hell=1.4), wichtig=2)
    d = (b - a) / np.linalg.norm(b - a)
    e = b + d * 3.6
    sz(kapsel(tuple(b), tuple(b + d * 0.9), 0.62), STAHL_ALT, wichtig=1.8)
    blatt = vieleck((0.0, 0.0, 0.0), [(-0.2, -0.4), (1.2, -1.05), (3.6, 0.0), (1.2, 1.05), (-0.2, 0.4)], 0.22, 0.05)
    w = np.degrees(np.arctan2(-d[2], d[0]))
    sz(geschoben(gedreht(blatt, (0, 0, 0), y=w), tuple(b + d * 0.8)), STAHL, wichtig=1.8)
    # ein Wimpel am Schaft
    sz(kasten(tuple(b - d * 1.2 + np.array((0.2, -0.1, 1.0))), (1.0, 0.16, 1.1), 0.05), FEDER_ROT.mit(hell=-0.5), wichtig=1.6)
    erdhaufen(sz, 6.4, 9.4, 1.7, 0.8, 7)
    return sz


def pfeile() -> Szene:
    """Vier Pfeile, wie sie eingeschlagen sind."""
    sz = Szene()
    for i, (x, z, nx, nz, h, wer) in enumerate(((5.2, 5.6, 24, -14, 9.4, FEDER), (10.6, 7.0, 17, -22, 8.4, FEDER_ROT), (7.4, 11.0, 30, -8, 9.0, FEDER), (11.6, 11.4, 21, -30, 7.6, FEDER_ROT))):
        m = (x, 0.0, z)
        teile = [(kapsel((x, 0.0, z), (x, h, z), 0.24), HOLZ, 1.8)]
        for w in (0, 120, 240):
            c, s = np.cos(np.radians(w)), np.sin(np.radians(w))
            teile.append((gedreht(kasten((x + 0.62, h - 1.7, z), (0.52, 1.35, 0.12), 0.05), (x, h - 1.7, z), y=w), wer, 2))
        teile.append((kugel((x, h, z), 0.34), SCHWARZ, 2))
        klinge(sz, gekippt(teile, m, x=nx, z=nz))
        sz(huckelig(ei((x, 0.0, z), (1.0, 0.45, 1.0)), 0.2, 0.7, i + 11), ERDE)
    return sz


def wappenschild(feld, rand=STAHL_ALT):
    """Ein Dreieckschild, aufrecht um den Ursprung (Breite 11, Höhe 13), nach +z gewölbt."""
    umriss = [(-5.4, 6.4), (5.4, 6.4), (5.5, 1.2), (4.4, -2.6), (2.4, -5.2), (0.0, -7.0), (-2.4, -5.2), (-4.4, -2.6), (-5.5, 1.2)]
    flach = vieleck((0, 0, 0), [(x, -y) for x, y in umriss], 0.55, 0.1)
    innen = vieleck((0, 0.35, 0), [(x * 0.86, -y * 0.88 + 0.1) for x, y in umriss], 0.55, 0.1)
    auf = lambda f: gedreht(f, (0, 0, 0), x=90)
    streif = lambda p, n: np.abs(p[..., 0]) < 1.05
    return [(auf(flach), rand, 1.2), (auf(innen), feld.mit(flecken=((streif, FEDER.mit(hell=-0.8)),)), 1.5), (kugel((0, 0.6, 0.75), 1.15), rand, 1.8)]


def schild(farbe) -> Szene:
    """Ein zerhauener Schild lehnt an einem Erdklumpen; zwei Pfeile stecken noch darin."""
    sz = Szene()
    feld = tuch(farbe)
    ausbruch = lambda f: ohne(f, geschoben(kugel((0, 0, 0), 1.9), (4.9, 5.6, 0.2)), geschoben(kasten((0, 0, 0), (0.2, 3.0, 2.0)), (-2.7, 4.6, 0.0)))
    teile = []
    for f, s, w in wappenschild(feld):
        teile.append((ausbruch(f), s, w))
    for (px, py, nx, nz, wer) in ((2.2, 1.8, 74, 12, FEDER), (-2.6, -1.4, 98, -14, FEDER_ROT)):
        d = np.array((np.sin(np.radians(nz)), np.cos(np.radians(nx)), np.sin(np.radians(nx))))
        d = d / np.linalg.norm(d)
        a = np.array((px, py, 0.2))
        b = a + d * 5.4
        teile.append((kapsel(tuple(a), tuple(b), 0.24), HOLZ, 2))
        teile.append((kapsel(tuple(b - d * 1.6), tuple(b - d * 0.2), 0.62), wer, 1.9))
    um = (0, 0, 0)
    for f, s, w in teile:
        g = gedreht(gedreht(f, um, x=-46, z=9), um, y=18)
        sz(geschoben(g, (8.0, 5.3, 7.0)), s, wichtig=w)
    sz(huckelig(ei((8.2, 0.0, 4.6), (4.4, 3.0, 2.7)), 0.5, 1.1, 5), ERDE)
    erdhaufen(sz, 6.6, 11.0, 1.6, 0.7, 9)
    return sz


def helm() -> Szene:
    """Ein verbeulter Topfhelm, halb auf die Seite gerollt."""
    sz = Szene()
    m = (8.0, 3.4, 8.0)
    kopf = vereint(walze((8.0, 3.6, 8.0), 3.7, 3.2, 0.5), ei((8.0, 6.7, 8.0), (3.7, 1.9, 3.7)))
    hohl = vereint(walze((8.0, 3.0, 8.0), 2.9, 3.6, 0.3))
    seh = vereint(kasten((6.3, 5.0, 4.4), (1.25, 0.28, 1.2)), kasten((9.7, 5.0, 4.4), (1.25, 0.28, 1.2)))
    loecher = vereint(*[kugel((7.0 + 0.95 * i, 2.7 - 0.8 * (i % 2), 4.45), 0.3) for i in range(3)])
    beule = kugel((11.8, 6.6, 6.6), 1.5)
    teile = [(ohne(kopf, hohl, seh, loecher, beule), STAHL, 1.2), (ohne(kasten((8.0, 3.4, 4.25), (0.42, 3.4, 0.36), 0.05), seh), GOLDEN.mit(hell=-0.8), 1.8),
             (ohne(kasten((8.0, 5.95, 4.35), (3.3, 0.34, 0.4), 0.05), beule), GOLDEN.mit(hell=-0.8), 1.7), (ohne(hohl, geschoben(hohl, (0, -0.7, 0))), SCHWARZ, 1.0)]
    klinge(sz, [(geschoben(f, (0.0, -0.1, 0.2)), s, w) for f, s, w in gekippt(teile, m, x=-28, y=26, z=34)])
    erdhaufen(sz, 8.4, 8.4, 3.0, 0.8, 13)
    return sz


def banner(farbe) -> Szene:
    """Ein zerfetztes Feldzeichen, die Stange schief im Boden."""
    sz = Szene()
    feld = tuch(farbe)
    m = (8.0, 0.0, 8.4)
    fetzen = [(-3.6, 0.0), (3.4, 0.0), (3.5, 5.6), (2.6, 7.4), (2.1, 6.0), (1.2, 9.2), (0.4, 7.2), (-0.6, 10.4), (-1.5, 7.6), (-2.3, 8.8), (-3.4, 5.2)]
    plan = vieleck((0, 0, 0), fetzen, 0.2, 0.03)
    plan = gedreht(plan, (0, 0, 0), x=90)
    loch = vereint(kugel((1.6, -3.4, 0.0), 0.75), kugel((-1.9, -5.6, 0.0), 0.6))
    quer = lambda p, n: np.abs(p[..., 1] - 11.4) < 0.75
    stueck = geschoben(ohne(plan, loch), (8.0, 14.2, 7.6))
    wellig = lambda p, f=stueck: f(p + np.stack([np.zeros_like(p[..., 0]), np.zeros_like(p[..., 0]), 0.45 * np.sin(p[..., 1] * 0.9 + p[..., 0] * 0.4)], axis=-1))
    teile = [(kapsel((8.0, 0.0, 8.4), (8.0, 14.6, 8.4), 0.46), HOLZ_DUNKEL, 1.4), (kapsel((4.0, 14.3, 7.7), (11.8, 14.3, 7.7), 0.38), HOLZ_DUNKEL, 1.6),
             (kugel((8.0, 15.0, 8.4), 0.75), GOLDEN, 1.8), (wellig, feld.mit(flecken=((quer, FEDER.mit(hell=-0.8)),)), 1.5)]
    klinge(sz, gekippt(teile, m, x=-7, y=-12, z=13))
    erdhaufen(sz, 8.0, 8.4, 2.1, 1.0, 17)
    return sz


def rad() -> Szene:
    """Ein zerbrochenes Wagenrad, halb im Boden."""
    sz = Szene()
    m = (0.0, 0.0, 0.0)
    r = 6.1
    kranz = ring(m, r, 0.72)
    kranz = ohne(kranz, geschoben(kugel((0, 0, 0), 2.2), (r * np.cos(1.0), 0.0, r * np.sin(1.0))))
    eisen = ohne(ring(m, r + 0.66, 0.34), geschoben(kugel((0, 0, 0), 2.4), (r * np.cos(1.0), 0.0, r * np.sin(1.0))))
    teile = [(kranz, HOLZ, 1.2), (eisen, ROST, 1.3), (walze(m, 1.35, 1.0, 0.2), HOLZ_DUNKEL, 1.6), (walze(m, 0.6, 1.25, 0.1), STAHL_ALT, 1.8)]
    for i in range(8):
        a = i * np.pi / 4
        weit = 3.1 if i == 1 else r - 0.2
        teile.append((kapsel((np.cos(a) * 1.1, 0, np.sin(a) * 1.1), (np.cos(a) * weit, 0, np.sin(a) * weit), 0.42), HOLZ, 1.4))
    for f, s, w in teile:
        sz(geschoben(gedreht(f, m, x=68, y=0, z=10), (8.0, 3.9, 8.0)), s, wichtig=w)
    erdhaufen(sz, 8.0, 8.4, 4.2, 1.3, 19)
    return sz


def bewuchs() -> Szene:
    """Gras, Moos und Mohn, wie sie nach Tagen um ein Fundstück wachsen."""
    sz = Szene()
    z = np.random.default_rng(5)
    for i in range(24):
        a, r = z.random() * 6.283, 1.6 + 4.8 * z.random()
        x, y = 8 + np.cos(a) * r, 8 + np.sin(a) * r
        h = 2.2 + 3.2 * z.random()
        dx, dz = (z.random() - .5) * 1.8, (z.random() - .5) * 1.8
        sz(kapsel((x, 0.0, y), (x + dx, h, y + dz), 0.32, 0.14), GRAS.mit(hell=(i % 3) * 0.9 - 0.8), wichtig=2)
    for i, (x, y, h) in enumerate(((4.4, 5.0, 6.2), (11.8, 10.6, 5.4), (10.4, 3.8, 6.8))):
        sz(kapsel((x, 0.0, y), (x + 0.3, h, y), 0.22), GRAS.mit(hell=-1.2), wichtig=2)
        for k in range(5):
            a = k * 1.257 + i
            sz(ei((x + 0.3 + np.cos(a) * 0.62, h + 0.35, y + np.sin(a) * 0.62), (0.66, 0.42, 0.66)), MOHN, wichtig=2.4)
        sz(kugel((x + 0.3, h + 0.55, y), 0.4), SCHWARZ, wichtig=3)
    sz(huckelig(ei((6.0, 0.0, 9.6), (3.4, 0.7, 2.6)), 0.25, 0.8, 3), MOOS)
    sz(huckelig(ei((10.6, 0.0, 6.4), (2.6, 0.6, 2.4)), 0.25, 0.8, 4), MOOS)
    return sz


def grab(farbe=None, alt=False) -> Szene:
    """Ein Hügel aus Erde und Feldsteinen; davor lehnt der Schild, dahinter hängt der Helm auf einem abgebrochenen Schaft, vorn liegt die Tafel mit den Namen."""
    sz = Szene()
    sz(huckelig(ei((8.0, 0.0, 8.6), (6.6, 3.0, 5.6)), 0.45, 1.2, 2), ERDE.mit(flecken=((lambda p, n: (n[..., 1] > 0.55) & (np.sin(p[..., 0] * 2.1) + np.cos(p[..., 2] * 1.7) > -0.2), MOOS if alt else GRAS),)))
    z = np.random.default_rng(8)
    for i in range(17):
        a = i / 17 * 6.283
        r = 1.0 + 0.55 * z.random()
        s = STEIN if i % 3 else STEIN_DUNKEL
        if alt and i % 4 == 0:
            s = s.mit(flecken=((lambda p, n: n[..., 1] > 0.45, MOOS),))
        sz(huckelig(ei((8 + np.cos(a) * 6.3, 0.35, 8.6 + np.sin(a) * 5.3), (r, r * 0.8, r)), 0.18, 0.9, i), s, wichtig=1.2)
    # Schaft und Helm
    sz(kapsel((8.2, 1.0, 11.6), (8.0, 11.0, 11.9), 0.5), HOLZ_DUNKEL, wichtig=1.4)
    kopf = vereint(walze((8.0, 11.3, 11.8), 2.5, 1.7, 0.4), ei((8.0, 12.9, 11.8), (2.5, 1.7, 2.5)))
    seh = kasten((8.0, 11.9, 9.4), (1.9, 0.26, 0.9))
    sz(ohne(kopf, seh, walze((8.0, 10.6, 11.8), 1.9, 2.0)), STAHL_ALT if alt else STAHL, wichtig=1.4)
    sz(ohne(kasten((8.0, 11.2, 9.25), (0.3, 1.8, 0.24)), seh), GOLDEN.mit(hell=-1.0), wichtig=1.8)
    # der Schild lehnt am Hügel
    if farbe:
        for f, s, w in wappenschild(tuch(farbe)):
            g = gedreht(gedreht(f, (0, 0, 0), x=-38), (0, 0, 0), y=-24)
            klein = lambda p, f=g: f(p / 0.62) * 0.62
            sz(geschoben(klein, (4.4, 3.8, 4.6)), s, wichtig=w)
    # die Steintafel
    tafel_ = gedreht(kasten((10.6, 1.9, 3.9), (2.5, 1.8, 0.5), 0.2), (10.6, 1.9, 3.9), x=26, y=8)
    zeilen = lambda p, n: (n[..., 2] < -0.35) & (np.abs(np.mod(p[..., 1] - 0.2, 0.95) - 0.47) < 0.2) & (np.abs(p[..., 0] - 10.6) < 1.8)
    sz(tafel_, STEIN.mit(hell=0.8, flecken=((zeilen, SCHWARZ.mit(hell=2.0)),)), wichtig=1.5)
    return sz


FEST = {"sword": schwert, "axe": axt, "spear": speer, "arrows": pfeile, "helmet": helm, "wheel": rad, "growth": bewuchs}
BUNT = {"shield": schild, "banner": banner}


def schreibe(name, m):
    voxel.schreibe(m, ASSETS / f"kingdomsatwar/models/block/relic/{name}.json", ASSETS / f"kingdomsatwar/textures/block/relic/{name}.png", f"kingdomsatwar:block/relic/{name}",
                   "minecraft:block/block", {"ambientocclusion": False})
    print(name, len(m.elemente), "Quader, Textur", m.textur.size, flush=True)


def zustaende():
    dreh = {"north": 0, "east": 90, "south": 180, "west": 270}
    teile = []
    for f, y in dreh.items():
        for n in FEST:
            if n == "growth":
                continue
            teile.append({"when": {"kind": n, "facing": f}, "apply": {"model": f"kingdomsatwar:block/relic/{n}", **({"y": y} if y else {})}})
        for n in BUNT:
            for c in FARBEN:
                teile.append({"when": {"kind": n, "color": c, "facing": f}, "apply": {"model": f"kingdomsatwar:block/relic/{n}_{c}", **({"y": y} if y else {})}})
        teile.append({"when": {"grown": "true", "facing": f}, "apply": {"model": "kingdomsatwar:block/relic/growth", **({"y": y} if y else {})}})
    p = ASSETS / "kingdomsatwar/blockstates/battle_relic.json"
    p.write_text(json.dumps({"multipart": teile}, indent=1) + "\n", encoding="utf-8")
    varianten = {}
    for f, y in dreh.items():
        for c in FARBEN:
            for alt in (False, True):
                varianten[f"color={c},facing={f},old={str(alt).lower()}"] = {"model": f"kingdomsatwar:block/relic/grave_{c}{'_old' if alt else ''}", **({"y": y} if y else {})}
    (ASSETS / "kingdomsatwar/blockstates/war_grave.json").write_text(json.dumps({"variants": varianten}, indent=1) + "\n", encoding="utf-8")


def main() -> None:
    nur = sys.argv[sys.argv.index("--nur") + 1].split(",") if "--nur" in sys.argv else None
    schau_ = sys.argv[sys.argv.index("--schau") + 1] if "--schau" in sys.argv else None
    dinge = {**{n: (lambda f=f: f()) for n, f in FEST.items()}, **{f"{n}_{c}": (lambda f=f, h=h: f(h)) for n, f in BUNT.items() for c, h in FARBEN.items()},
             **{f"grave_{c}{'_old' if alt else ''}": (lambda h=h, alt=alt: grab(h, alt)) for c, h in FARBEN.items() for alt in (False, True)}}
    if schau_:
        import schau
        from PIL import Image
        namen = nur or ["sword", "axe", "spear", "arrows", "shield_purple", "helmet", "banner_red", "wheel", "growth", "grave_red", "grave_green_old"]
        g = Image.new("RGB", (4 * 404, (len(namen) + 3) // 4 * 404))
        for i, n in enumerate(namen):
            m = gewendet(voxel.modell(dinge[n]()))
            print(n, len(m.elemente), "Quader", m.textur.size, flush=True)
            g.paste(schau.zeige(m.elemente, m.textur, groesse=(400, 400), drehung=208, neigung=26, mass=19, mitte=(8, 6.0, 8)), (i % 4 * 404, i // 4 * 404))
        g.save(schau_)
        return
    for n, f in dinge.items():
        if nur and n not in nur:
            continue
        schreibe(n, gewendet(voxel.modell(f())))
    if not nur:
        zustaende()


if __name__ == "__main__":
    main()
