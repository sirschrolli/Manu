"""
schlachtfeld.py – was nach einer Feldschlacht liegen bleibt (seit 2.0, Teil 10): Schwert, Axt, Speer, Pfeile, Schild, Helm, Banner und Wagenrad; die großen Trümmer (Wagen, Lanzen,
Spanischer Reiter, Waffenhaufen, Brandstelle, Setzschilde, Heerbanner); das Gras, das nach Tagen darüberwächst, und die Gräber der Gefallenen.
Jedes Ding ist gerade gebaut und wird als Ganzes schräg in den Boden gesteckt (gruppen.py). Schreibt models/block/relic/*.json und textures/block/relic/*.png
(die Blockzustände schreibt datagen/CampModels).

    schlachtfeld.py [--schau AUS.png] [--nur NAME,NAME]
"""
from __future__ import annotations

import sys
from dataclasses import replace
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import numpy as np  # noqa: E402
import tafel  # noqa: E402

tafel.laden()
import voxel  # noqa: E402
from bloecke import ASSETS  # noqa: E402
from form import bogen, ei, gedreht, geschoben, huckelig, kapsel, kasten, kugel, ohne, ring, schnitt, vereint, vieleck, walze  # noqa: E402
from geschirr import GOLD, HOLZ, HOLZ_DUNKEL  # noqa: E402
from gruppen import Gruppe, darin, zusammen  # noqa: E402
from szene import Szene, stoff  # noqa: E402

STAHL = stoff("#a9b0b8", dunkel=0.2, hell=0.98, glanz=0.5, korn=0.5, zelle=1.3, kuehl=250)
STAHL_ALT = stoff("#747a82", dunkel=0.16, hell=0.86, glanz=0.25, korn=0.8, zelle=1.0, kuehl=250)
ROST = stoff("#8a5230", dunkel=0.16, hell=0.8, korn=1.0, zelle=0.7, kuehl=20)
LEDER = stoff("#5a3b26", dunkel=0.14, hell=0.78, korn=0.5, zelle=0.6, kuehl=15)
ERDE = stoff("#6b4e35", dunkel=0.16, hell=0.76, korn=1.1, zelle=0.9, kuehl=15)
ERDE_HELL = stoff("#8a6a49", dunkel=0.2, hell=0.84, korn=1.1, zelle=0.9, kuehl=20)
STEIN = stoff("#8d8f8d", dunkel=0.2, hell=0.9, korn=0.9, zelle=1.1, kuehl=240)
STEIN_DUNKEL = stoff("#6d706f", dunkel=0.16, hell=0.82, korn=0.9, zelle=1.1, kuehl=240)
WEISS = stoff("#ded8c8", dunkel=0.34, hell=1.0, korn=0.5, zelle=0.8, kuehl=250)
FEDER = stoff("#e6e0d2", dunkel=0.36, hell=1.0, korn=0.4, zelle=0.6, kuehl=250)
FEDER_ROT = stoff("#a8332c", dunkel=0.16, hell=0.86, korn=0.4, zelle=0.6, kuehl=345)
PLANE = stoff("#cdbf9f", dunkel=0.26, hell=0.97, korn=0.6, zelle=0.8, kuehl=30)
SACK = stoff("#b39a6c", dunkel=0.2, hell=0.9, korn=0.9, zelle=0.6, kuehl=30)
GRAS = stoff("#6f9a3c", dunkel=0.2, hell=0.9, korn=0.9, zelle=0.7, kuehl=120)
MOOS = stoff("#5f7f35", dunkel=0.18, hell=0.82, korn=1.0, zelle=0.6, kuehl=120)
MOHN = stoff("#c5302a", dunkel=0.2, hell=0.92, korn=0.3, zelle=0.6, kuehl=345)
SCHWARZ = stoff("#2b2624", dunkel=0.06, hell=0.5, korn=0.3, zelle=0.6, kuehl=20)
KOHLE = stoff("#2d2826", dunkel=0.06, hell=0.46, korn=1.2, zelle=0.7, kuehl=20)
ASCHE = stoff("#6f6a66", dunkel=0.2, hell=0.8, korn=1.2, zelle=0.8, kuehl=250)
GLUT = stoff("#ff8a2a", dunkel=0.5, hell=1.0, korn=0.8, zelle=0.6, eigen=1.0)
PLANKE = stoff("#8a6238", dunkel=0.18, hell=0.84, korn=0.9, zelle=0.8, kuehl=20)
PLANKE_ALT = stoff("#6f4e2e", dunkel=0.16, hell=0.8, korn=0.9, zelle=0.8, kuehl=20)
GOLDEN = GOLD

#: die sechzehn Farben (Feld der Wappen), etwas verwittert
FARBEN = {"white": "#d9d6cd", "orange": "#cf7a26", "magenta": "#a8469f", "light_blue": "#5c9cc4", "yellow": "#d9b53a", "lime": "#79a838", "pink": "#cf8398", "gray": "#4c5054",
          "light_gray": "#959692", "cyan": "#2f7f86", "purple": "#6d3a94", "blue": "#34489a", "brown": "#6c4629", "green": "#4a6a2a", "red": "#9c2a28", "black": "#2a2a2f"}


def tuch(farbe):
    return stoff(farbe, dunkel=0.13, hell=0.9, korn=0.6, zelle=0.7, kuehl=280)


def zeichen(farbe):
    """Die Farbe des Wappenbilds: Silber auf dunklem, Rot auf hellem Feld."""
    r, g, b = (int(farbe[i:i + 2], 16) for i in (1, 3, 5))
    return FEDER_ROT if 0.3 * r + 0.59 * g + 0.11 * b > 170 else WEISS


def erde(x=8.0, z=8.0, r=3.0, h=1.2, saat=1, fein=1.0) -> Gruppe:
    """Aufgeworfene Erde, wo etwas im Boden steckt."""
    sz = Szene()
    sz(huckelig(ei((x, 0.0, z), (r, h, r * 0.92)), 0.35, 1.1, saat), ERDE)
    for i in range(4):
        a = saat * 1.7 + i * 1.57
        sz(kasten((x + np.cos(a) * r * 1.02, 0.35, z + np.sin(a) * r * 0.95), (0.6, 0.45, 0.6)), ERDE_HELL if i % 2 else ERDE)
    return Gruppe(sz, fein=fein, dick=0.12)


# ------------------------------------------------------------------ Waffen (aufrecht gebaut, die Spitze unten)

def schwertform(sz, x=8.0, z=8.0, y=0.0, lang=17.0, knauf=GOLDEN):
    """Ein Langschwert, die Spitze nach unten; {@code y}: So hoch beginnt, was man von der Klinge sieht."""
    m = y + lang / 2
    blatt = kasten((x, m, z), (1.5, lang / 2, 0.5))
    blatt = ohne(blatt, kasten((x + 1.5, y + lang * 0.62, z), (0.5, 0.5, 1.0)), kasten((x - 1.5, y + lang * 0.36, z), (0.5, 0.75, 1.0)))
    rost = lambda p, n: np.sin(p[..., 1] * 1.3 + p[..., 0] * 2.1) > 0.78
    sz(blatt, STAHL.mit(flecken=((rost, ROST),)))
    sz(kasten((x, m + 0.8, z), (0.45, lang / 2 - 1.0, 0.62)), STAHL_ALT, wichtig=1.6)
    oben = y + lang
    sz(kasten((x, oben + 0.75, z), (4.6, 0.75, 0.95)), STAHL_ALT, wichtig=1.8)
    for s in (-1, 1):
        sz(kasten((x + s * 4.6, oben + 0.4, z), (0.7, 1.1, 1.1)), STAHL_ALT.mit(hell=0.8), wichtig=1.9)
    sz(kasten((x, oben + 3.5, z), (0.8, 2.2, 0.8)), LEDER, wichtig=1.8)
    for k in (2.3, 3.9, 5.2):
        sz(kasten((x, oben + k, z), (0.95, 0.25, 0.95)), LEDER.mit(hell=1.8), wichtig=1.9)
    sz(kasten((x, oben + 6.7, z), (1.25, 1.1, 1.1), 0.3), knauf, wichtig=2)
    return sz


def pfeil(sz, x, y, z, lang=12.0, wer=FEDER):
    """Ein Pfeil, die Spitze unten im Boden."""
    sz(kasten((x, y + lang / 2, z), (0.36, lang / 2, 0.36)), HOLZ, wichtig=1.8)
    # zwei dünne Fahnen über Kreuz, unten schmal zulaufend
    for (hx, hz) in ((1.2, 0.12), (0.12, 1.2)):
        sz(kasten((x + 0.25, y + lang - 1.9, z + 0.25), (hx, 1.2, hz)), wer, wichtig=2)
        sz(kasten((x + 0.25, y + lang - 3.4, z + 0.25), (hx * 0.6 if hx > 1 else hx, 0.5, hz * 0.6 if hz > 1 else hz)), wer.mit(hell=-0.8), wichtig=2)
    sz(kasten((x, y + lang, z), (0.4, 0.6, 0.4)), SCHWARZ, wichtig=2.4)
    return sz


def lanze(sz, x=8.0, z=8.0, y=-1.0, bis=27.0, eisen=True):
    """Ein langer Schaft, die Spitze oben."""
    sz(kasten((x, (y + bis) / 2, z), (0.62, (bis - y) / 2, 0.62)), HOLZ, wichtig=1.4)
    if eisen:
        sz(kasten((x, bis, z), (0.95, 0.7, 0.95)), STAHL_ALT, wichtig=1.8)
        for (h, b) in ((0.9, 1.1), (1.8, 1.45), (2.7, 1.1), (3.6, 0.7), (4.4, 0.4)):
            sz(kasten((x, bis + h, z), (b, 0.5, 0.42)), STAHL, wichtig=1.9)
    return sz


def schwert():
    sz = schwertform(Szene(), lang=16.0, y=-1.5)
    # ein Fetzen Stoff hat sich an der Parierstange verfangen
    sz(kasten((11.1, 11.8, 8.0), (1.0, 2.6, 0.3)), FEDER_ROT, wichtig=1.5)
    sz(kasten((11.6, 8.6, 8.0), (0.5, 1.0, 0.3)), FEDER_ROT.mit(hell=-1.0), wichtig=1.5)
    return [Gruppe(sz, x=13, y=24), erde(r=2.9, saat=3)]


def axt():
    """Die Streitaxt hat sich in den Boden gebissen, der Stiel ragt schräg heraus."""
    sz = Szene()
    sz(kasten((8.0, 8.6, 8.0), (0.75, 10.6, 0.75)), HOLZ_DUNKEL)
    # das Blatt steht in y/z, die Schneide nach +z
    sz(lambda p: vieleck((0, 0, 0), [(0.0, -1.7), (3.0, -2.6), (6.6, -5.4), (7.8, -2.0), (7.8, 2.0), (6.6, 5.0), (3.0, 1.9), (0.0, 1.5)], 0.5)(
        np.stack([p[..., 2] - 8.6, p[..., 0] - 8.0, p[..., 1] - 1.6], axis=-1)), STAHL, wichtig=1.6)
    sz(lambda p: vieleck((0, 0, 0), [(6.9, -5.8), (8.2, -2.1), (8.2, 2.1), (6.9, 5.4), (6.2, 4.0), (6.9, 1.6), (6.9, -1.6), (6.2, -4.4)], 0.42)(
        np.stack([p[..., 2] - 8.6, p[..., 0] - 8.0, p[..., 1] - 1.6], axis=-1)), STAHL.mit(hell=1.6), wichtig=1.8)
    sz(kasten((8.0, 1.6, 8.3), (1.1, 2.2, 1.4)), STAHL_ALT, wichtig=1.8)
    sz(kasten((8.0, 1.6, 5.9), (0.6, 0.9, 1.4)), STAHL_ALT, wichtig=1.8)
    for y in (12.0, 13.6, 15.2, 16.8):
        sz(kasten((8.0, y, 8.0), (0.95, 0.55, 0.95)), LEDER.mit(hell=0.8), wichtig=1.8)
    sz(kasten((8.0, 19.4, 8.0), (1.05, 0.7, 1.05)), STAHL_ALT, wichtig=1.8)
    return [Gruppe(sz, x=58, y=-32, schieb=(0.0, 4.6, -4.0)), erde(x=7.0, z=10.4, r=3.4, saat=5)]


def speer():
    """Ein Speer steht noch, ein zweiter liegt zerbrochen daneben."""
    sz = lanze(Szene(), bis=26.0)
    sz(kasten((8.0, 23.6, 8.0), (0.85, 1.3, 0.85)), LEDER, wichtig=1.8)
    sz(kasten((9.8, 22.6, 8.0), (1.4, 1.2, 0.25)), FEDER_ROT, wichtig=1.8)
    sz(kasten((11.0, 21.4, 8.0), (0.7, 1.1, 0.25)), FEDER_ROT.mit(hell=-1), wichtig=1.8)
    sz(kasten((8.0, 11.0, 8.0), (0.8, 1.6, 0.8)), LEDER, wichtig=1.6)
    lieg = Szene()
    lieg(kasten((3.6, 0.65, 13.2), (7.0, 0.62, 0.62)), HOLZ)
    lieg(kasten((11.0, 0.65, 13.0), (0.6, 0.3, 0.3)), HOLZ.mit(hell=1.6), wichtig=2)
    lieg(kasten((-4.0, 0.7, 13.2), (0.7, 0.9, 0.9)), STAHL_ALT, wichtig=1.8)
    for (d, b) in ((1.0, 1.2), (2.0, 1.5), (3.0, 1.1), (3.9, 0.6)):
        lieg(kasten((-4.2 - d, 0.7, 13.2), (0.5, 0.4, b)), STAHL, wichtig=1.9)
    return [Gruppe(sz, x=-9, y=35), Gruppe(lieg, y=-24, um=(8.0, 0.0, 13.0)), erde(r=2.3, saat=7)]


def pfeile():
    """Pfeile, wie sie eingeschlagen sind."""
    g = []
    for i, (x, z, nx, ny, lang, wer) in enumerate(((4.0, 5.0, 24, 40, 14, FEDER), (11.6, 6.4, 19, 62, 13, FEDER_ROT), (7.4, 11.8, 30, 48, 14.5, FEDER), (13.0, 12.6, 15, 30, 12, FEDER_ROT),
                                                   (2.4, 12.4, 27, 75, 12.5, FEDER_ROT), (8.6, 2.8, 34, 55, 13.5, FEDER))):
        g.append(Gruppe(pfeil(Szene(), 8.0, -1.0, 8.0, lang, wer), x=nx, y=ny, schieb=(x - 8.0, 0.0, z - 8.0)))
        e = Szene()
        e(kasten((x, 0.3, z), (1.2, 0.4, 1.2)), ERDE)
        e(kasten((x + 0.8, 0.6, z - 0.4), (0.6, 0.6, 0.6)), ERDE_HELL)
        g.append(Gruppe(e, y=i * 27.0, um=(x, 0.0, z), fein=1.0, dick=0.12))
    return g


SCHILD = [(-6.6, 8.6), (6.6, 8.6), (6.7, 1.4), (5.6, -3.0), (3.2, -6.4), (0.0, -9.0), (-3.2, -6.4), (-5.6, -3.0), (-6.7, 1.4)]


def platte(umriss, dick, z=0.0, m=(8.0, 9.0, 8.0)):
    """Eine stehende Platte in x/y, die Vorderseite nach −z."""
    f = vieleck((0, 0, 0), umriss, dick)
    return lambda p: f(np.stack([p[..., 0] - m[0], p[..., 2] - m[2] - z, p[..., 1] - m[1]], axis=-1))


def wappenschild(sz, farbe, m=(8.0, 9.0, 8.0), ausbruch=True):
    """Ein Dreieckschild, aufrecht, die Vorderseite nach −z: Feld, Sparren, Beschläge."""
    weg = [kasten((m[0] + 6.4, m[1] + 7.6, m[2]), (1.4, 1.4, 3.0)), kasten((m[0] - 3.2, m[1] + 8.4, m[2]), (0.5, 2.2, 3.0))] if ausbruch else [kugel((99, 99, 99), 0.1)]
    klein = lambda s: [(x * s, y * s) for x, y in SCHILD]
    sz(ohne(platte(SCHILD, 0.75, m=m), *weg), STAHL_ALT)
    sz(ohne(platte(klein(0.87), 0.75, -0.5, m=m), *weg), tuch(farbe), wichtig=1.4)
    # der Sparren
    spar = platte([(-5.6, -1.6), (0.0, 4.4), (5.6, -1.6), (5.6, -4.4), (0.0, 1.5), (-5.6, -4.4)], 0.6, -0.95, m=m)
    sz(ohne(schnitt(spar, platte(klein(0.87), 3.0, m=m)), *weg), zeichen(farbe), wichtig=1.6)
    for (x, y) in ((-5.7, 7.6), (0.0, 7.7), (5.0, 5.0), (0.0, -7.6), (-4.4, -3.6), (4.4, -3.6)):
        sz(kasten((m[0] + x, m[1] + y, m[2] - 1.1), (0.45, 0.45, 0.5)), STAHL, wichtig=2)
    # hinten: Holz und Riemen
    sz(platte(klein(0.8), 0.4, 0.8, m=m), HOLZ_DUNKEL, wichtig=1.2)
    return sz


def steckpfeil(sz, x, y, z, lang=6.0, wer=FEDER):
    """Ein Pfeil, der von vorn (−z) in etwas steckt."""
    sz(kasten((x, y, z - lang / 2), (0.36, 0.36, lang / 2)), HOLZ, wichtig=1.9)
    sz(kasten((x, y, z - lang + 1.4), (1.2, 0.25, 1.5)), wer, wichtig=2)
    sz(kasten((x, y, z - lang + 1.4), (0.25, 1.2, 1.5)), wer, wichtig=2)
    return sz


def schild(farbe):
    """Ein zerhauener Schild lehnt an der aufgewühlten Erde; Pfeile stecken noch darin."""
    sz = wappenschild(Szene(), farbe, m=(8.0, 8.4, 8.0))
    steckpfeil(sz, 10.4, 11.0, 7.0, 6.5, FEDER)
    steckpfeil(sz, 5.0, 6.4, 7.0, 5.0, FEDER_ROT)
    stuetze = Szene()
    stuetze(huckelig(ei((8.4, 0.0, 11.6), (4.6, 5.4, 3.0)), 0.5, 1.3, 5), ERDE)
    return [Gruppe(sz, x=21, y=16, um=(8.0, 0.0, 8.0)), Gruppe(stuetze, fein=1.0, dick=0.12), erde(x=6.0, z=6.0, r=2.2, h=0.8, saat=9)]


def helmform(sz, y=0.0, hohl=True):
    """Ein Topfhelm, das Gesicht nach −z."""
    m = (8.0, y + 6.0, 8.0)
    aussen = vereint(kasten(m, (5.0, 6.0, 4.4)), kasten(m, (4.0, 6.0, 5.4)), kasten((8.0, y + 12.4, 8.0), (3.6, 0.6, 3.6)))
    innen = kasten((8.0, y + 4.6, 8.0), (4.0, 6.0, 4.4))
    seh = vereint(kasten((5.6, y + 7.4, 2.6), (1.6, 0.5, 1.2)), kasten((10.4, y + 7.4, 2.6), (1.6, 0.5, 1.2)))
    loch = vereint(*[kasten((9.6 + 1.2 * (i % 2), y + 2.2 + 1.2 * i, 2.6), (0.3, 0.3, 1.0)) for i in range(3)])
    sz(ohne(aussen, innen, seh, loch, kasten((12.6, y + 11.0, 9.6), (0.8, 1.6, 1.8))), STAHL)
    sz(kasten((8.0, y + 5.2, 8.0), (4.3, 5.4, 4.6)), SCHWARZ, wichtig=0.5)
    # Messing nur waagrecht: ein Band über den Augen, eines am unteren Rand
    for (h, dick) in ((9.2, 0.5), (0.7, 0.7)):
        sz(ohne(vereint(kasten((8.0, y + h, 8.0), (4.2, dick, 5.7)), kasten((8.0, y + h, 8.0), (5.3, dick, 4.6))), kasten((8.0, y + h, 8.0), (3.9, 2.0, 4.3)),
                kasten((12.6, y + 11.0, 9.6), (0.8, 1.6, 1.8))), GOLDEN.mit(hell=-0.6), wichtig=1.6)
    for (x, h) in ((4.4, 2.6), (11.6, 5.6), (4.4, 5.6), (4.4, 10.8), (11.6, 10.8)):
        sz(kasten((x, y + h, 2.5), (0.4, 0.4, 0.4)), STAHL_ALT, wichtig=2)
    return sz


def kleiner(sz, s, um=(8.0, 0.0, 8.0)):
    """Die ganze Szene, um den Punkt {@code um} auf {@code s} verkleinert."""
    m = np.array(um)
    aus = Szene()
    for t in sz.teile:
        aus(lambda p, f=t.form: f((p - m) / s + m) * s, t.stoff, t.wichtig)
    return aus


def helm():
    """Ein verbeulter Topfhelm, auf die Seite gerollt."""
    sz = helmform(Szene())
    busch = Szene()
    busch(kasten((8.0, 13.6, 9.0), (0.7, 1.0, 2.6)), FEDER_ROT, wichtig=1.5)
    busch(kasten((8.0, 14.4, 11.4), (0.6, 0.8, 1.8)), FEDER_ROT.mit(hell=-0.8), wichtig=1.5)
    lage = dict(x=-34, y=28, um=(8.0, 4.0, 8.0), schieb=(0.0, 0.5, 0.0))
    return [Gruppe(kleiner(sz, 0.8), **lage), Gruppe(kleiner(busch, 0.8), **lage), erde(x=8.4, z=9.0, r=4.2, h=1.0, saat=13)]


def fahne(sz, farbe, x, oben, breit, lang, z=7.0, saat=3):
    """Ein zerfetztes Banner, hängt von {@code oben} herab: Saum, Raute, Löcher, unten in Fetzen."""
    r = np.random.default_rng(saat)
    b = breit / 2
    feld = tuch(farbe)
    unten = []
    n = 6
    for i in range(n):
        links = -b + breit * i / n
        tief = lang * (0.72 + 0.28 * r.random()) if i % 2 else lang * (0.52 + 0.3 * r.random())
        unten += [(links, -tief), (links + breit / n - 0.5, -tief - 1.0), (links + breit / n - 0.5, -tief + 3.0)]
    umriss = [(-b, 0.0)] + unten + [(b, 0.0)]
    umriss = umriss[::-1]
    weg = vereint(kasten((x + b * 0.45, oben - lang * 0.62, z), (0.9, 1.3, 3.0)), kasten((x - b * 0.55, oben - lang * 0.32, z), (0.7, 0.9, 3.0)))
    welle = lambda f: (lambda p: f(p + np.stack([np.zeros_like(p[..., 0]), np.zeros_like(p[..., 0]), 0.75 * np.sin(p[..., 0] * 0.75 + 0.6)], axis=-1)))
    teil = lambda um, dick, vor: welle(ohne(platte(um, dick, vor, m=(x, oben, z)), weg))
    ganz = platte(umriss, 6.0, m=(x, oben, z))
    sz(teil(umriss, 0.4, 0.0), feld, wichtig=1.4)
    # Saum und Bild
    sz(welle(ohne(schnitt(platte([(-b, 0.0), (-b, -lang), (-b + 1.2, -lang), (-b + 1.2, 0.0)][::-1], 0.5, m=(x, oben, z)), ganz), weg)), GOLDEN.mit(hell=-0.8), wichtig=1.6)
    sz(welle(ohne(schnitt(platte([(b - 1.2, 0.0), (b - 1.2, -lang), (b, -lang), (b, 0.0)][::-1], 0.5, m=(x, oben, z)), ganz), weg)), GOLDEN.mit(hell=-0.8), wichtig=1.6)
    q = min(b * 0.62, lang * 0.24)
    m = -lang * 0.36
    sz(welle(ohne(platte([(0.0, m + q * 1.3), (q, m), (0.0, m - q * 1.3), (-q, m)], 0.55, m=(x, oben, z)), weg)), zeichen(farbe), wichtig=1.7)
    sz(welle(platte([(0.0, m + q * 0.62), (q * 0.48, m), (0.0, m - q * 0.62), (-q * 0.48, m)], 0.7, m=(x, oben, z))), feld.mit(hell=-0.6), wichtig=1.8)
    return sz


def banner(farbe):
    """Ein zerfetztes Feldzeichen, die Stange schief im Boden."""
    sz = Szene()
    sz(kasten((8.0, 14.6, 8.0), (0.75, 15.6, 0.75)), HOLZ_DUNKEL)
    sz(kasten((8.0, 27.6, 7.4), (6.6, 0.6, 0.6)), HOLZ_DUNKEL, wichtig=1.6)
    for s in (-1, 1):
        sz(kasten((8.0 + s * 6.9, 27.6, 7.4), (0.8, 0.9, 0.9)), GOLDEN, wichtig=1.8)
    sz(kasten((8.0, 30.6, 8.0), (1.1, 0.8, 1.1)), GOLDEN, wichtig=1.8)
    sz(kasten((8.0, 31.4, 8.0), (0.6, 0.6, 0.6)), GOLDEN, wichtig=1.8)
    fahne(sz, farbe, 8.0, 27.0, 11.0, 17.0, z=6.9)
    return [Gruppe(sz, x=9, y=-14), erde(r=2.7, saat=17)]


def radteile(r=8.6, bruch=True, **lage):
    """Ein Wagenrad um (8, 0, 8), flach gebaut: zwölf Felgen mit eisernem Reif, acht Speichen, die Nabe – jedes Stück gerade und an seinen Platz gedreht."""
    g = []
    halb = r * np.tan(np.pi / 12)
    for i in range(12):
        if bruch and i in (2, 3):
            continue
        sz = Szene()
        dick = 1.0 if i % 2 else 0.96                                                         # (damit nichts flimmert, wo sich zwei treffen)
        sz(kasten((8.0, 0.0, 8.0 - r + 1.0), (halb, dick, 1.05)), HOLZ if i % 3 else HOLZ.mit(hell=-0.7))
        sz(kasten((8.0, 0.0, 8.0 - r - 0.35), (halb + 0.2, dick - 0.25, 0.4)), ROST, wichtig=1.4)
        g.append(darin(Gruppe(voll(sz), dick=0.02, **lage), y=i * 30.0))
    for i in range(8):
        sz = Szene()
        ab = bruch and i in (1, 2)
        lang = (r * 0.3 if ab else r - 1.9) / 2
        sz(kasten((8.0, 0.0, 8.0 - 1.6 - lang + 0.4), (0.75, 0.7, lang)), PLANKE if i % 2 else PLANKE_ALT)
        g.append(darin(Gruppe(voll(sz), dick=0.02, **lage), y=i * 45.0 + 15.0))
    nabe = Szene()
    nabe(vereint(kasten((8.0, 0.0, 8.0), (2.0, 1.6, 1.2)), kasten((8.0, 0.0, 8.0), (1.2, 1.6, 2.0))), HOLZ_DUNKEL, wichtig=1.5)
    nabe(kasten((8.0, 0.0, 8.0), (0.9, 2.2, 0.9)), STAHL_ALT, wichtig=1.8)
    g.append(Gruppe(voll(nabe), dick=0.02, **lage))
    return g


def voll(sz):
    """Für Formen, die unter null ragen: Der Zerleger schneidet am Boden ab, also wird alles um 16 gehoben ({@code tief} schiebt es zurück)."""
    hoch = Szene()
    for t in sz.teile:
        hoch(lambda p, f=t.form: f(p - np.array((0.0, 16.0, 0.0))), t.stoff.mit(flecken=tuple((lambda p, n, m=m: m(p - np.array((0.0, 16.0, 0.0)), n), s) for m, s in t.stoff.flecken)), t.wichtig)
    return hoch


def rad():
    return tief(radteile(x=-66, y=22, schieb=(0.0, 7.0, 0.0))) + [erde(x=8.0, z=7.0, r=4.6, h=1.5, saat=19)]


def tief(gruppen):
    """Das Gegenstück zu {@code voll}: Die Gruppen wurden um 16 gehoben gebaut und drehen sich um einen Punkt auf dieser Höhe."""
    return [replace(g, um=(g.um[0], g.um[1] + 16.0, g.um[2]), schieb=(g.schieb[0], g.schieb[1] - 16.0, g.schieb[2])) for g in gruppen]


# ------------------------------------------------------------------ Trümmer: größer als ein Block

def wagen():
    """Ein umgestürzter Tross-Wagen: Ein Rad ist ab, die Plane hängt in Fetzen, die Ladung liegt daneben."""
    bett = Szene()
    for i in range(7):
        z = -1.2 + i * 2.6
        bett(kasten((8.0, 7.0, z + 1.2), (16.0 - (3.0 if i == 2 else 0.0), 0.8, 1.15)), PLANKE if i % 2 else PLANKE_ALT, wichtig=1.1)
    for x in (-5.0, 8.0, 21.0):
        bett(kasten((x, 5.6, 7.8), (1.0, 0.9, 9.8)), HOLZ_DUNKEL)
    for z, hoch in ((-1.6, 2), (17.2, 3)):
        for k in range(hoch):
            weg = kasten((19.0, 13.0, z), (5.0, 2.0, 2.0)) if hoch == 3 else kasten((-3.0, 12.0, z), (4.5, 1.6, 2.0))
            bett(ohne(kasten((8.0, 9.6 + k * 2.7, z), (16.0, 1.2, 0.6)), weg if k == hoch - 1 else kugel((99, 99, 99), 0.1)), PLANKE_ALT if k % 2 else PLANKE)
        for x in (-6.4, 3.2, 12.8, 22.4):
            bett(kasten((x, 11.0, z + (-0.9 if z < 0 else 0.9)), (0.9, 5.0, 0.6)), HOLZ_DUNKEL, wichtig=1.3)
    bett(kasten((-7.4, 11.0, 7.8), (0.7, 3.2, 9.0)), PLANKE)
    bett(kasten((8.0, 4.6, 7.8), (0.9, 0.9, 12.4)), STAHL_ALT)
    plane = Szene()
    for x in (-5.0, 4.0):
        plane(bogen((x, 14.0, 7.8), 9.0, 0, 180 if x < 0 else 128, 0.55, n=12, achse="x"), HOLZ_DUNKEL)
    haut = ohne(schnitt(lambda p: np.abs(np.hypot(p[..., 1] - 14.0, p[..., 2] - 7.8) - 9.5) - 0.4, kasten((-1.4, 18.6, 7.8), (4.4, 5.0, 10.0))),
                kasten((2.0, 15.0, 0.6), (2.6, 3.4, 4.0)), kasten((-2.6, 24.0, 12.0), (1.4, 3.0, 1.8)), kasten((1.0, 17.0, 16.0), (1.6, 3.4, 3.0)))
    plane(haut, PLANE, wichtig=1.2)
    ladung = Szene()
    # Fass
    fass = Szene()
    fass(walze((8.0, 6.0, 8.0), 4.4, 6.0), PLANKE)
    fass(walze((8.0, 6.0, 8.0), 4.9, 3.6), PLANKE)
    for y in (1.6, 4.2, 7.8, 10.4):
        fass(ohne(walze((8.0, y, 8.0), 5.2 if 3 < y < 9 else 4.8, 0.55), walze((8.0, y, 8.0), 4.2, 2.0)), STAHL_ALT, wichtig=1.6)
    fass(walze((8.0, 11.8, 8.0), 3.6, 0.4), HOLZ_DUNKEL, wichtig=1.4)
    for (x, z, r, s) in ((21.0, -8.0, 3.2, 1), (26.0, -5.0, 2.8, 2)):
        ladung(huckelig(ei((x, 2.0, z), (r, 2.6, r * 0.86)), 0.25, 1.4, s), SACK)
        ladung(kasten((x + 0.4, 4.7, z), (0.7, 0.7, 0.7)), SACK.mit(hell=-1.0), wichtig=1.4)
    kiste = Szene()
    kiste(ohne(kasten((8.0, 4.0, 8.0), (4.6, 4.0, 4.0)), kasten((8.0, 5.4, 8.0), (3.8, 4.0, 3.2))), PLANKE)
    for x in (3.6, 12.4):
        for z in (4.2, 11.8):
            kiste(kasten((x, 4.0, z), (0.7, 4.2, 0.7)), HOLZ_DUNKEL, wichtig=1.5)
    kiste(kasten((8.0, 4.0, 8.0), (3.7, 1.6, 3.1)), stoff("#c6632c", dunkel=0.2, hell=0.92, korn=1.2, zelle=1.4), wichtig=1.2)
    k = dict(z=-11, x=-5, um=(22.0, 5.0, 8.0), fein=1.0, dick=0.12)
    return [Gruppe(bett, **k), Gruppe(plane, **k)] + tief(radteile(7.8, False, x=84, schieb=(11.0, 7.4, -12.4)) + radteile(7.8, True, x=13, y=20, schieb=(-11.0, 2.4, -13.0))) + [
        Gruppe(fass, x=90, y=62, schieb=(0.0, 4.6, -12.0), fein=1.0, dick=0.12), Gruppe(ladung, fein=1.0, dick=0.12),
        Gruppe(kiste, y=24, z=8, schieb=(17.0, 0.0, 12.0), fein=1.0, dick=0.12), erde(x=-6.0, z=6.0, r=7.0, h=1.6, saat=4)]


LANZEN = ((8.0, 8.0, 7, 20, 27.0), (0.0, 3.0, 15, -35, 25.0), (16.5, 5.0, -12, 50, 26.0), (2.5, 16.0, 11, 100, 24.0), (15.0, 15.5, 19, 160, 26.5))


def lanzen():
    """Fünf Lanzen, wie sie im Boden stecken blieben; auf einer hängt ein Helm."""
    g = []
    for i, (x, z, nx, ny, bis) in enumerate(LANZEN):
        sz = lanze(Szene(), bis=bis, eisen=i != 3)
        sz(kasten((8.0, 10.0, 8.0), (0.85, 1.8, 0.85)), LEDER, wichtig=1.6)
        if i == 3:
            for k in range(3):
                sz(kasten((7.6 + 0.4 * k, bis + 0.6 - 0.4 * k, 8.2 - 0.2 * k), (0.25, 1.2, 0.25)), HOLZ.mit(hell=1.6), wichtig=2)
        g.append(Gruppe(sz, x=nx, y=ny, schieb=(x - 8.0, 0.0, z - 8.0)))
        g.append(erde(x, z, r=2.2, h=1.0, saat=20 + i))
    h = helmform(Szene(), y=0.0)
    klein = Szene()
    for t in h.teile:
        klein(lambda p, f=t.form: f((p - np.array((8.0, 0.0, 8.0))) / 0.72 + np.array((8.0, 0.0, 8.0))) * 0.72, t.stoff, t.wichtig)
    x, z, nx, ny, bis = LANZEN[3]
    g.append(Gruppe(klein, x=nx + 9, y=ny + 60, schieb=(x - 8.0 + 3.8, bis - 6.0, z - 8.0 - 0.8)))
    return g


def lanzenwimpel(farbe):
    """Die Wimpel an den Lanzen (ein eigenes Modell je Farbe)."""
    g = []
    for i, (x, z, nx, ny, bis) in enumerate(LANZEN):
        if i in (1, 3):
            continue
        sz = Szene()
        lang = (9.0, 0.0, 7.5, 0.0, 8.5)[i]
        umriss = [(0.7, 0.0), (0.7, -5.0), (lang, -4.4), (lang - 2.6, -2.6), (lang + 0.4, -0.6)][::-1]
        welle = lambda p, f: f(p + np.stack([np.zeros_like(p[..., 0]), np.zeros_like(p[..., 0]), 0.7 * np.sin(p[..., 0] * 0.7)], axis=-1))
        flach = platte(umriss, 0.38, m=(8.0, bis - 1.5, 8.0))
        streif = schnitt(platte([(0.7, -1.8), (0.7, -3.2), (lang, -3.2), (lang, -1.8)][::-1], 0.5, m=(8.0, bis - 1.5, 8.0)), platte(umriss, 3.0, m=(8.0, bis - 1.5, 8.0)))
        sz(lambda p, f=flach: welle(p, f), tuch(farbe), wichtig=1.6)
        sz(lambda p, f=streif: welle(p, f), zeichen(farbe), wichtig=1.8)
        g.append(Gruppe(sz, x=nx, y=ny, schieb=(x - 8.0, 0.0, z - 8.0)))
    return g


def reiter():
    """Ein Spanischer Reiter: angespitzte Pfähle kreuzweise durch einen Balken, einer gebrochen."""
    balken = Szene()
    balken(ohne(kasten((8.0, 10.0, 8.0), (22.0, 1.7, 1.7)), kasten((30.2, 11.6, 8.0), (0.9, 1.0, 3.0))), HOLZ_DUNKEL)
    for x in (-13.4, -2.0, 18.0, 29.0):
        balken(kasten((x, 10.0, 8.0), (0.8, 2.0, 2.0)), STAHL_ALT.mit(hell=-0.6), wichtig=1.4)
    g = [Gruppe(balken, fein=1.0, dick=0.12)]
    for i in range(8):
        x = -11.0 + i * 5.4
        sz = Szene()
        ab = i == 5
        oben = 13.0 if ab else 24.0
        sz(kasten((x, (oben - 4.5) / 2, 8.0), (1.05, (oben + 4.5) / 2, 1.05)), HOLZ, wichtig=1.2)
        if not ab:
            sz(kasten((x, oben + 0.9, 8.0), (0.75, 1.0, 0.75)), HOLZ.mit(hell=1.4), wichtig=1.5)
            sz(kasten((x, oben + 2.4, 8.0), (0.4, 0.8, 0.4)), HOLZ.mit(hell=1.8), wichtig=1.6)
        g.append(Gruppe(sz, x=(44 if i % 2 else -44) + (i * 7 % 5 - 2), um=(x, 10.0, 8.0), dick=0.1))
    fetzen = Szene()
    fetzen(kasten((14.5, 6.6, 6.0), (2.0, 3.4, 0.4)), FEDER_ROT)
    fetzen(kasten((13.2, 2.8, 6.0), (0.7, 1.4, 0.4)), FEDER_ROT.mit(hell=-0.8))
    g.append(Gruppe(fetzen, dick=0.1))
    p = steckpfeil(Szene(), 3.0, 10.4, 6.4, 7.0, FEDER)
    g.append(Gruppe(p, x=-14, um=(3.0, 10.4, 6.4)))
    return g


def haufen():
    """Ein Haufen aus Rüstungen und Waffen."""
    erd = Szene()
    erd(huckelig(ei((8.0, 0.0, 8.0), (11.0, 4.4, 9.0)), 0.6, 1.8, 3), ERDE)
    brust = Szene()
    form = vereint(kasten((8.0, 6.0, 8.0), (5.0, 5.4, 3.0)), kasten((8.0, 7.4, 8.0), (4.0, 4.4, 3.8)), kasten((8.0, 1.0, 8.0), (4.4, 1.6, 3.2)))
    brust(ohne(form, kasten((8.0, 11.6, 8.0), (2.0, 1.4, 5.0))), STAHL)
    brust(kasten((8.0, 6.6, 4.3), (0.5, 4.8, 0.5)), STAHL.mit(hell=1.4), wichtig=1.6)
    for y in (1.6, 3.4):
        brust(kasten((8.0, y, 4.6), (4.6, 0.4, 0.4)), STAHL_ALT, wichtig=1.6)
    for s in (-1, 1):
        for (h, b, t) in ((10.8, 1.9, 2.6), (9.4, 2.4, 3.1), (8.0, 1.8, 2.6)):
            brust(kasten((8.0 + s * 5.8, h, 8.0), (b, 0.75, t)), STAHL_ALT.mit(hell=(h - 9.4) * 0.5), wichtig=1.3)
    rund = Szene()
    rund(walze((8.0, 1.0, 8.0), 7.2, 1.0), PLANKE)
    rund(ohne(walze((8.0, 1.0, 8.0), 8.0, 1.0), walze((8.0, 1.0, 8.0), 6.8, 3.0)), STAHL_ALT, wichtig=1.4)
    for i in range(3):
        rund(kasten((8.0, 1.4, 3.4 + i * 4.6), (6.6, 0.7, 0.5)), HOLZ_DUNKEL, wichtig=1.3)
    rund(vereint(kasten((8.0, 2.4, 8.0), (2.0, 0.6, 1.2)), kasten((8.0, 2.4, 8.0), (1.2, 0.6, 2.0))), STAHL, wichtig=1.8)
    helm_ = kleiner(helmform(Szene()), 0.82)
    g = [Gruppe(erd, fein=1.0, dick=0.12), Gruppe(brust, x=-38, y=-20, um=(8.0, 2.0, 8.0), schieb=(1.0, 4.0, 0.0), dick=0.1), Gruppe(rund, x=34, y=60, schieb=(-7.6, 2.8, 3.0), fein=1.0, dick=0.12),
         Gruppe(helm_, x=20, y=-46, um=(8.0, 5.0, 8.0), schieb=(9.4, 2.4, 4.0), dick=0.1)]
    for (x, z, nx, ny, y) in ((5.0, 11.0, 16, 30, 1.0), (12.0, 13.0, -20, 74, 0.5), (-1.0, 8.0, 24, -60, -1.0)):
        g.append(Gruppe(schwertform(Szene(), lang=15.0, y=0.0), x=nx, y=ny, schieb=(x - 8.0, y, z - 8.0)))
    for (x, z, nx, ny, bis) in ((14.0, 9.0, 26, 200, 22.0), (3.0, 3.0, 58, 100, 20.0)):
        g.append(Gruppe(lanze(Szene(), bis=bis), x=nx, y=ny, schieb=(x - 8.0, 0.0, z - 8.0)))
    return g


def haufenschild(farbe):
    """Der Schild vorn am Haufen und ein Mantel in der Farbe des Reichs."""
    sz = wappenschild(Szene(), farbe, m=(8.0, 8.4, 8.0))
    mantel = Szene()
    mantel(huckelig(ei((8.0, 0.0, 8.0), (7.0, 1.5, 4.4)), 0.45, 1.6, 6), tuch(farbe))
    mantel(huckelig(ei((4.0, 0.4, 9.0), (3.0, 1.8, 2.6)), 0.3, 1.4, 7), tuch(farbe).mit(hell=-0.8))
    return [Gruppe(sz, x=33, y=-9, schieb=(-1.0, 0.6, -5.6), dick=0.1), Gruppe(mantel, y=34, z=7, schieb=(9.4, 1.0, -5.0), fein=1.0, dick=0.12)]


def brand(glut=True):
    """Eine Brandstelle: verkohlte Balken über Asche; in der ersten Zeit glüht sie noch."""
    boden = Szene()
    boden(huckelig(ei((8.0, 0.0, 8.0), (13.0, 1.1, 11.6)), 0.5, 1.6, 2), ASCHE.mit(flecken=((lambda p, n: np.sin(p[..., 0] * 0.9) + np.cos(p[..., 2] * 1.1 + 1.0) > 0.35, KOHLE),)))
    boden(huckelig(ei((8.0, 0.0, 8.0), (6.0, 2.4, 5.4)), 0.5, 1.4, 5), KOHLE)
    g = [Gruppe(boden, fein=1.0, dick=0.12)]
    for (x, z, nx, ny, lang, d) in ((4.0, 6.0, 52, 24, 22.0, 1.3), (12.0, 5.0, 48, -58, 24.0, 1.2), (9.0, 13.0, 57, 170, 21.0, 1.4), (2.0, 12.0, 64, 95, 19.0, 1.1), (14.6, 11.0, 44, 230, 20.0, 1.2)):
        sz = Szene()
        sz(ohne(kasten((8.0, lang / 2 - 1.0, 8.0), (d, lang / 2, d)), kasten((8.0 + d, lang - 2.0, 8.0), (0.6, 1.6, 2.0))), KOHLE)
        sz(kasten((8.0, lang - 1.0, 8.0), (d * 0.7, 1.0, d * 0.7)), KOHLE.mit(hell=1.4), wichtig=1.3)
        g.append(Gruppe(sz, x=nx, y=ny, um=(8.0, 0.0, 8.0), schieb=(x - 8.0, 0.0, z - 8.0), dick=0.1))
    reif = Szene()
    reif(ohne(walze((8.0, 0.0, 8.0), 6.4, 0.6), walze((8.0, 0.0, 8.0), 5.3, 3.0), kasten((13.0, 0.0, 12.0), (2.6, 3.0, 2.6))), ROST)
    g.append(Gruppe(reif, x=16, y=40, schieb=(6.0, 2.0, -8.0), dick=0.1))
    if glut:
        r = np.random.default_rng(9)
        gl = Szene()
        for i in range(16):
            a, w = r.random() * 6.283, 1.0 + 6.4 * r.random()
            gl(kasten((8.0 + np.cos(a) * w, max(0.8, 2.5 - w * 0.22), 8.0 + np.sin(a) * w * 0.9), (0.6 + 0.5 * r.random(), 0.45, 0.6 + 0.5 * r.random())), GLUT, wichtig=2)
        g.append(Gruppe(gl, fein=1.0, dick=0.2, leuchtet=13))
    return g


PAVESEN = ((3.0, 7.0, 14, 9), (17.0, 9.0, 24, -16))


def pavesen():
    """Setzschilde der Schützen: zwei stehen noch, gespickt mit Pfeilen, einer liegt; hinten die Stützen."""
    g = []
    for k, (x, z, nx, ny) in enumerate(PAVESEN):
        sz = Szene()
        for i, (px, py, wer) in enumerate(((-3.4, 17.0, FEDER), (2.6, 20.4, FEDER_ROT), (1.0, 12.0, FEDER), (-1.6, 7.6, FEDER_ROT), (4.0, 9.6, FEDER))[k:k + 4]):
            steckpfeil(sz, 8.0 + px, py, 6.6, 5.4 + i % 3, wer)
        for s in (-1, 1):
            sz(kasten((8.0 + s * 3.4, 9.0, 9.4), (0.6, 9.0, 0.6)), HOLZ_DUNKEL)
        g.append(Gruppe(sz, x=nx, y=ny, schieb=(x - 8.0, 0.0, z - 8.0)))
        st = Szene()
        st(kasten((8.0, 8.0, 8.0), (0.7, 9.4, 0.7)), HOLZ)
        g.append(Gruppe(st, x=-28, y=ny, schieb=(x - 8.0, 0.0, z + 1.6)))
        g.append(erde(x, z - 1.0, r=3.6, h=1.2, saat=30 + k))
    koecher = Szene()
    koecher(kasten((8.0, 4.0, 8.0), (1.8, 4.6, 1.8)), LEDER)
    koecher(kasten((8.0, 8.2, 8.0), (2.1, 0.6, 2.1)), LEDER.mit(hell=1.2), wichtig=1.4)
    for (dx, dz, w) in ((-0.9, -0.8, FEDER), (0.8, -0.4, FEDER_ROT), (0.0, 0.9, FEDER)):
        koecher(kasten((8.0 + dx, 10.4, 8.0 + dz), (0.7, 1.7, 0.25)), w, wichtig=1.8)
    g.append(Gruppe(koecher, x=78, y=120, schieb=(2.0, 2.0, 8.0)))
    return g


def pavesenbretter(farbe):
    g = []
    for x, z, nx, ny in PAVESEN + ((9.0, -4.0, 86, 28),):
        sz = Szene()
        rand = [(-6.4, -1.0), (6.4, -1.0), (6.4, 21.4), (4.6, 24.0), (-4.6, 24.0), (-6.4, 21.4)]
        innen = [(-5.4, 0.0), (5.4, 0.0), (5.4, 21.0), (4.0, 23.0), (-4.0, 23.0), (-5.4, 21.0)]
        sz(ohne(platte(rand, 0.8, m=(8.0, 0.0, 8.0)), kasten((13.6, 22.0, 8.0), (1.6, 2.4, 3.0))), HOLZ_DUNKEL)
        sz(ohne(platte(innen, 0.6, -0.55, m=(8.0, 0.0, 8.0)), kasten((13.6, 22.0, 8.0), (1.6, 2.4, 3.0))), tuch(farbe), wichtig=1.4)
        sz(kasten((8.0, 11.6, 7.0), (1.5, 11.6, 0.8)), PLANKE, wichtig=1.5)
        for y in (2.6, 9.6, 16.6):                                                            # drei Sparren übereinander
            sz(platte([(-5.6, 0.0), (0.0, 3.6), (5.6, 0.0), (5.6, 1.8), (0.0, 5.4), (-5.6, 1.8)][::-1], 0.5, -0.95, m=(8.0, y, 8.0)), zeichen(farbe), wichtig=1.45)
        for (px, py) in ((-5.4, 1.0), (5.4, 1.0), (-5.4, 20.6), (5.4, 18.0), (-5.4, 11.0), (5.4, 11.0)):
            sz(kasten((8.0 + px, py, 7.2), (0.45, 0.45, 0.45)), STAHL, wichtig=2)
        hoch = 1.2 if nx > 80 else 0.0
        g.append(Gruppe(sz, x=nx, y=ny, schieb=(x - 8.0, hoch, z - 8.0), dick=0.1))
    return g


def heerbanner():
    """Die Stange des Heerbanners in einem Steinhaufen, daneben eine geborstene Trommel."""
    sz = Szene()
    sz(kasten((8.0, 15.0, 8.0), (0.95, 16.0, 0.95)), HOLZ_DUNKEL)
    sz(kasten((8.0, 29.0, 7.2), (10.6, 0.75, 0.75)), HOLZ_DUNKEL, wichtig=1.6)
    for s in (-1, 1):
        sz(kasten((8.0 + s * 10.8, 29.0, 7.2), (0.9, 1.2, 1.2)), GOLDEN, wichtig=1.8)
        sz(gedreht(kasten((8.0 + s * 5.0, 30.2, 7.4), (0.3, 5.4, 0.3)), (8.0 + s * 5.0, 30.2, 7.4), z=s * 78), PLANE, wichtig=1.8)
    for y in (6.0, 10.0):
        sz(kasten((8.0, y, 8.0), (1.15, 1.0, 1.15)), LEDER, wichtig=1.6)
    st = Szene()
    r = np.random.default_rng(12)
    for i in range(15):
        a, w = i * 2.4, 1.2 + 5.6 * np.sqrt(i / 15)
        g_ = 1.7 + 0.9 * r.random()
        st(huckelig(ei((8.0 + np.cos(a) * w, max(0.4, 3.2 - w * 0.5), 8.0 + np.sin(a) * w), (g_, g_ * 0.8, g_ * 0.9)), 0.3, 1.2, i), STEIN if i % 3 else STEIN_DUNKEL)
    tr = Szene()
    tr(walze((8.0, 5.0, 8.0), 5.6, 5.0), stoff("#7c2f28", dunkel=0.14, hell=0.82, korn=0.7, zelle=0.9, kuehl=345))
    for y in (0.7, 9.3):
        tr(ohne(walze((8.0, y, 8.0), 6.2, 0.8), walze((8.0, y, 8.0), 5.4, 3.0)), HOLZ_DUNKEL, wichtig=1.5)
    tr(walze((8.0, 10.5, 8.0), 5.2, 0.5), PLANE.mit(flecken=((lambda p, n: (np.abs(p[..., 0] - 8.6 + (p[..., 2] - 8.0) * 0.6) < 1.1) & (p[..., 2] < 10.5), SCHWARZ),)), wichtig=1.6)
    for i in range(8):
        a = i * np.pi / 4
        tr(kapsel((8.0 + np.cos(a) * 5.8, 1.0, 8.0 + np.sin(a) * 5.8), (8.0 + np.cos(a + 0.39) * 5.8, 9.0, 8.0 + np.sin(a + 0.39) * 5.8), 0.36), PLANE, wichtig=1.8)
    return [Gruppe(sz, x=6, y=8), Gruppe(st, fein=1.0, dick=0.12), Gruppe(tr, x=-62, y=-34, um=(8.0, 5.0, 8.0), schieb=(12.0, 0.8, -4.0), fein=1.0, dick=0.12)]


def heertuch(farbe):
    sz = Szene()
    fahne(sz, farbe, 8.0, 28.2, 18.0, 20.0, z=6.5, saat=8)
    return [Gruppe(sz, x=6, y=8, dick=0.1)]


# ------------------------------------------------------------------ Gras und Gräber

def bewuchs():
    """Gras, Moos und Mohn, wie sie nach Tagen um ein Fundstück wachsen."""
    sz = Szene()
    z = np.random.default_rng(5)
    for i in range(17):
        a, r = z.random() * 6.283, 1.8 + 5.4 * z.random()
        x, y = 8 + np.cos(a) * r, 8 + np.sin(a) * r
        h = 1.6 + 2.4 * z.random()
        sz(kasten((x, h * 0.5, y), (0.45, h * 0.6, 0.45)), GRAS.mit(hell=(i % 3) * 0.9 - 0.8), wichtig=2)
        sz(kasten((x + 0.5 * (i % 2 * 2 - 1), h * 1.1, y), (0.4, h * 0.3, 0.4)), GRAS.mit(hell=(i % 3) * 0.9), wichtig=2)
    for i, (x, y, h) in enumerate(((3.4, 4.0, 7.4), (12.8, 11.0, 6.4), (11.0, 2.8, 8.0), (2.8, 12.4, 6.0))):
        sz(kasten((x, h / 2, y), (0.3, h / 2, 0.3)), GRAS.mit(hell=-1.2), wichtig=2)
        sz(vereint(kasten((x, h + 0.5, y), (1.5, 0.55, 0.8)), kasten((x, h + 0.5, y), (0.8, 0.55, 1.5))), MOHN, wichtig=2.4)
        sz(kasten((x, h + 1.0, y), (0.45, 0.4, 0.45)), SCHWARZ, wichtig=3)
    moos = Szene()
    moos(huckelig(ei((5.6, 0.0, 10.0), (4.2, 0.9, 3.2)), 0.25, 0.9, 3), MOOS)
    moos(huckelig(ei((11.0, 0.0, 6.2), (3.4, 0.8, 3.0)), 0.25, 0.9, 4), MOOS)
    return [Gruppe(sz), Gruppe(moos, fein=1.0, dick=0.12)]


def grab(alt=False):
    """Ein Hügel aus Erde und Feldsteinen; dahinter hängt der Helm auf einem abgebrochenen Schaft, vorn liegt die Tafel mit den Namen (der Schild ist {@code grabschild})."""
    huegel = Szene()
    oben = lambda p, n: (n[..., 1] > 0.55) & (np.sin(p[..., 0] * 1.3) + np.cos(p[..., 2] * 1.1) > (-0.9 if alt else 0.3))
    huegel(huckelig(ei((8.0, 0.0, 7.4), (6.6, 3.2, 5.6)), 0.45, 1.4, 2), ERDE.mit(flecken=((oben, MOOS if alt else GRAS),)))
    z = np.random.default_rng(8)
    for i in range(16):
        a = i / 16 * 6.283
        r = 1.15 + 0.5 * z.random()
        s = STEIN if i % 3 else STEIN_DUNKEL
        if alt and i % 3 == 0:
            s = s.mit(flecken=((lambda p, n: n[..., 1] > 0.45, MOOS),))
        huegel(huckelig(ei((8 + np.cos(a) * 6.6, 0.4, 7.4 + np.sin(a) * 5.7), (r, r * 0.85, r)), 0.2, 1.1, i), s, wichtig=1.2)
    schaft = Szene()
    schaft(kasten((8.0, 7.0, 12.0), (0.8, 7.0, 0.8)), HOLZ_DUNKEL)
    schaft(kasten((8.0, 5.4, 12.0), (1.0, 0.9, 1.0)), LEDER, wichtig=1.5)
    h = helmform(Szene())
    klein = Szene()
    for t in h.teile:
        s = t.stoff
        if alt and s is STAHL:
            s = STAHL_ALT.mit(flecken=((lambda p, n: (n[..., 1] > 0.5) & (np.sin(p[..., 0] * 1.7) > 0.0), MOOS),))
        klein(lambda p, f=t.form: f((p - np.array((8.0, 0.0, 8.0))) / 0.66 + np.array((8.0, 0.0, 8.0))) * 0.66, s, t.wichtig)
    tafel_ = Szene()
    zeilen = lambda p, n: (n[..., 2] < -0.35) & (np.abs(np.mod(p[..., 1] - 0.4, 1.5) - 0.5) < 0.3) & (np.abs(p[..., 0] - 8.0) < 2.6)
    tafel_(vereint(kasten((8.0, 2.6, 8.0), (3.6, 3.0, 0.8)), kasten((8.0, 5.9, 8.0), (2.4, 0.6, 0.8))), STEIN.mit(hell=0.8, flecken=((zeilen, SCHWARZ.mit(hell=2.0)),)), wichtig=1.5)
    if alt:
        tafel_(kasten((5.6, 5.9, 8.0), (1.4, 0.5, 1.0)), MOOS, wichtig=1.7)
    return [Gruppe(huegel, fein=1.0, dick=0.2), Gruppe(schaft, x=4, z=-3, um=(8.0, 0.0, 12.0)), Gruppe(klein, x=8, y=-10, z=-5, um=(8.0, 0.0, 8.0), schieb=(0.5, 10.4, 4.6)),
            Gruppe(tafel_, x=20, y=-12, schieb=(3.4, 0.4, -4.6))]


def grabschild(farbe):
    """Der Schild, der am Hügel lehnt (ein eigenes Modell: So braucht das Grab nicht für jede Farbe ein ganzes)."""
    gross = wappenschild(Szene(), farbe, m=(8.0, 9.0, 8.0))
    sz = Szene()
    for t in gross.teile:
        sz(lambda p, f=t.form: f((p - np.array((8.0, 0.0, 8.0))) / 0.62 + np.array((8.0, 0.0, 8.0))) * 0.62, t.stoff, t.wichtig)
    return [Gruppe(sz, x=27, y=15, schieb=(-4.6, 0.6, -4.4))]


FEST = {"sword": schwert, "axe": axt, "spear": speer, "arrows": pfeile, "helmet": helm, "wheel": rad, "growth": bewuchs, "grave": grab, "grave_old": lambda: grab(True),
        "wreck_cart": wagen, "wreck_lances": lanzen, "wreck_stakes": reiter, "wreck_heap": haufen, "wreck_pyre": brand, "wreck_pyre_cold": lambda: brand(False), "wreck_pavise": pavesen,
        "wreck_standard": heerbanner}
BUNT = {"shield": schild, "banner": banner, "grave_shield": grabschild, "wreck_lances_cloth": lanzenwimpel, "wreck_heap_cloth": haufenschild, "wreck_pavise_cloth": pavesenbretter,
        "wreck_standard_cloth": heertuch}


def schreibe(name, m):
    voxel.schreibe(m, ASSETS / f"kingdomsatwar/models/block/relic/{name}.json", ASSETS / f"kingdomsatwar/textures/block/relic/{name}.png", f"kingdomsatwar:block/relic/{name}",
                   "minecraft:block/block", {"ambientocclusion": False})
    print(name, len(m.elemente), "Quader, Textur", m.textur.size, flush=True)


def main() -> None:
    nur = sys.argv[sys.argv.index("--nur") + 1].split(",") if "--nur" in sys.argv else None
    schau_ = sys.argv[sys.argv.index("--schau") + 1] if "--schau" in sys.argv else None
    dinge = {**{n: (lambda f=f: f()) for n, f in FEST.items()}, **{f"{n}_{c}": (lambda f=f, h=h: f(h)) for n, f in BUNT.items() for c, h in FARBEN.items()}}
    if schau_:
        import schau
        from PIL import Image
        namen = nur or ["sword", "axe", "spear", "arrows", "shield_purple", "helmet", "banner_red", "wheel", "growth", "grave+grave_shield_red", "grave_old+grave_shield_blue"]
        spalten = 3 if any("wreck" in n for n in namen) else 4
        breit = 600 if spalten == 3 else 460
        g = Image.new("RGB", (spalten * (breit + 4), (len(namen) + spalten - 1) // spalten * (breit + 4)))
        for i, n in enumerate(namen):
            bild = None
            alle = []
            for teil in n.split("+"):
                alle += dinge[teil]()
            m = zusammen(alle)
            print(n, len(m.elemente), "Quader", m.textur.size, flush=True)
            bild = schau.zeige(m.elemente, m.textur, groesse=(breit, breit), drehung=208, neigung=24, mass=(12.0 if "wreck" in n else 16.0), mitte=(8, 10.0, 8), grund=(108, 142, 74))
            g.paste(bild, (i % spalten * (breit + 4), i // spalten * (breit + 4)))
        g.save(schau_)
        return
    namen = [n for n in dinge if nur is None or n in nur]
    if len(namen) > 6:
        from concurrent.futures import ProcessPoolExecutor
        with ProcessPoolExecutor(2) as pool:
            list(pool.map(eins, namen, chunksize=4))
        return
    for n in namen:
        eins(n)


def eins(name: str) -> None:
    dinge = {**{n: (lambda f=f: f()) for n, f in FEST.items()}, **{f"{n}_{c}": (lambda f=f, h=h: f(h)) for n, f in BUNT.items() for c, h in FARBEN.items()}}
    schreibe(name, zusammen(dinge[name]()))


if __name__ == "__main__":
    main()
