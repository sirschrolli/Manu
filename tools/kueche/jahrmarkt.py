"""
jahrmarkt.py – die Buden des Jahrmarkts (seit 2.0, Vorschau 27): Zuckerbäcker, Gewürzhändler, Waffenhändler, Tierhändler, Tuchhändler, Kartenhändler, das Zelt der Wahrsagerin und das
Puppentheater mit seinen zwei Puppen. Vorn ist −z, 16 Punkte sind ein Block. Jede Bude besteht aus zwei Modellen (unten bis 32 Punkte, darüber das Dach), weil ein Modell höchstens drei
Blöcke groß sein darf. Schreibt models/item/fair/*.json, textures/item/fair/*.png und items/fair/*.json.

    jahrmarkt.py [--schau AUS.png] [--nur NAME,NAME]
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
from form import bogen, dicker, drehkoerper, ei, gedreht, geschoben, kapsel, kasten, kugel, ohne, rauschen, ring, schnitt, strang, vereint, vieleck, walze, weich  # noqa: E402
from gruppen import Gruppe, zusammen  # noqa: E402
from rummel import BLAU, DUNKELHOLZ, EISEN, GELB, GOLD, GRUEN, HELLHOLZ, HOLZ, JUTE, JUTE_T, ROT, STEIN, STRICK, STROH, WEISS, ZINN, herz_  # noqa: E402
from szene import Szene, stoff  # noqa: E402

LILA = stoff("#6b3f8f", dunkel=0.16, hell=0.9, korn=0.18, zelle=1.4, kuehl=300)
NACHT = stoff("#232a52", dunkel=0.1, hell=0.72, korn=0.15, zelle=1.4, kuehl=275)
ORANGE = stoff("#d9772f", dunkel=0.24, hell=0.97, korn=0.18, zelle=1.4, kuehl=25)
TURKIS = stoff("#2f8c8a", dunkel=0.18, hell=0.92, korn=0.18, zelle=1.4, kuehl=210)
CREME = stoff("#e9dfc4", dunkel=0.4, hell=1.0, korn=0.18, zelle=1.4, kuehl=250)
LEDER = stoff("#7c4a28", dunkel=0.16, hell=0.86, korn=0.35, zelle=1.0, kuehl=15)
SCHWARZ = stoff("#1c1712", dunkel=0.03, hell=0.35, korn=0.3, zelle=1.0)
STAHL = stoff("#aeb6c0", dunkel=0.22, hell=1.0, glanz=0.8, korn=0.1, zelle=1.2, kuehl=255)
GLAS = stoff("#9fc8e8", dunkel=0.34, hell=1.0, glanz=1.0, kuehl=260)
HAUT = stoff("#dca57c", dunkel=0.3, hell=1.0, kuehl=20)

#: Breite (halb), vorderer und hinterer Rand einer Bude; so hoch ist die Theke
W, VORN, HINTEN, THEKE = 19.0, -6.0, 20.0, 14.5
X = 8.0


def sz_(*_):
    return Szene()


def theke(sz, tuch, muster=None):
    """Die Theke vorn: Bretter, darüber ein Behang in der Farbe der Bude."""
    for i in range(3):
        sz(kasten((X, THEKE - 0.8, VORN + 1.6 + i * 2.9), (W - 0.2, 0.8, 1.4), 0.2), HOLZ.mit(hell=0.4 if i % 2 else 0.0))
    sz(kasten((X, 6.0, VORN + 2.2), (W - 1.4, 6.6, 0.8), 0.1), DUNKELHOLZ)
    behang = lambda p: np.maximum(np.maximum(np.abs(p[..., 2] - (VORN + 0.35 + 0.3 * np.sin(p[..., 0] * 0.8))) - 0.35, np.abs(p[..., 0] - X) - (W - 0.6)),  # noqa: E731
                                  np.maximum(p[..., 1] - (THEKE - 1.0), (5.6 - 1.6 * np.abs(np.sin((p[..., 0] - X) * math.pi / 7.6))) - p[..., 1]))
    saum = lambda p, n: p[..., 1] < 6.6 - 1.6 * np.abs(np.sin((p[..., 0] - X) * math.pi / 7.6))  # noqa: E731
    sz(behang, tuch.mit(flecken=((saum, GOLD.mit(glanz=0.2)), *(muster or ()))))


def geruest(sz, hinten=True):
    """Vier Pfosten, hinten eine Bretterwand mit zwei Borden."""
    for x in (X - W + 1.2, X + W - 1.2):
        sz(kasten((x, 15.8, VORN + 1.8), (1.2, 15.8, 1.2), 0.25), DUNKELHOLZ)
        sz(kasten((x, 15.8, HINTEN - 1.2), (1.2, 15.8, 1.2), 0.25), DUNKELHOLZ)
        for s, z in ((1, VORN + 1.8), (-1, HINTEN - 1.2)):
            sz(kapsel((x, 24.0, z + s * 0.5), (x, 31.0, z + s * 5.5), 0.7), DUNKELHOLZ)
    if hinten:
        for i in range(6):
            sz(kasten((X, 3.2 + i * 5.2, HINTEN - 0.4), (W - 1.6, 2.5, 0.5), 0.1), HOLZ.mit(hell=-0.7 if i % 2 else -0.2))
        for y in (13.0, 22.0):
            sz(kasten((X, y, HINTEN - 3.0), (W - 2.2, 0.5, 2.2), 0.1), HELLHOLZ)


def dach(a, b, sterne=False):
    """Das Stoffdach: ein flacher Giebel in Streifen, vorn und hinten ein gezackter Überhang, auf dem First zwei Kugeln (Unterkante bei y = 2, gebaut wird es über 32 Punkten)."""
    sz = Szene()
    streif = lambda p, n: (np.floor((p[..., 0] - X + 60.0) / 4.0) % 2) == 0  # noqa: E731
    stern = lambda p, n: (np.sin(p[..., 0] * 1.9 + np.floor(p[..., 2] / 3.0) * 2.1) * np.sin(p[..., 2] * 2.1 + 0.7) > 0.86)  # noqa: E731
    tuch = a.mit(flecken=((stern, GELB),)) if sterne else a.mit(flecken=((streif, b),))
    mitte, halb, hoch = (VORN + HINTEN) / 2 - 1.0, (HINTEN - VORN) / 2 + 3.0, 13.0
    for s in (-1, 1):
        def bahn(p, s=s):
            t = (p[..., 2] - mitte) * s / halb
            y = 3.0 + hoch * (1.0 - np.clip(t, 0.0, 1.0)) ** 1.25
            return np.maximum(np.maximum(np.abs(p[..., 1] - y) * 0.72 - 0.42, -t * halb), np.maximum((t - 1.0) * halb, np.abs(p[..., 0] - X) - 19.6))
        sz(bahn, tuch)
        z = mitte + s * halb
        zacke = lambda p, z=z: np.maximum(np.maximum(np.abs(p[..., 2] - z) - 0.35, np.abs(p[..., 0] - X) - 19.6), np.maximum(p[..., 1] - 3.6, (-0.4 + 2.4 * np.abs(((p[..., 0] - X + 60.0) % 4.0) / 2.0 - 1.0)) - p[..., 1]))  # noqa: E731
        sz(zacke, tuch)
    for s in (-1, 1):                                                                        # Giebel
        g = lambda p, s=s: np.maximum(np.maximum(np.abs(p[..., 0] - (X + s * 19.2)) - 0.3, 3.0 - p[..., 1]), p[..., 1] - (2.9 + hoch * np.clip(1.0 - np.abs(p[..., 2] - mitte) / halb, 0.0, 1.0) ** 1.25))  # noqa: E731
        sz(g, b if not sterne else a)
        sz(kugel((X + s * 18.4, 17.4, mitte), 1.4), GOLD)
        sz(kapsel((X + s * 18.4, 15.0, mitte), (X + s * 18.4, 16.8, mitte), 0.5), DUNKELHOLZ)
    return [Gruppe(_halb(sz, -13.0, 8.0)), Gruppe(_halb(sz, 8.0, 29.0))]


def _halb(sz, von, bis):
    """Nur der Teil zwischen zwei Stellen in x (ein Dach ist breiter als der Raum, der auf einmal abgetastet wird)."""
    aus = Szene()
    for t in sz.teile:
        aus(schnitt(t.form, lambda p: von - p[..., 0], lambda p: p[..., 0] - bis), t.stoff, t.wichtig, t.kontur)
    return aus


def schale(sz, x, z, r, inhalt, hoch=1.6, y=THEKE, rand=None):
    sz(drehkoerper((x, y, z), [(0, 0), (r * 0.6, 0), (r, 1.8), (r * 0.92, 2.0), (0, 1.3)], 0.1), rand or HELLHOLZ)
    sz(ei((x, y + 1.6, z), (r * 0.86, hoch, r * 0.86)), inhalt, wichtig=1.2)


def herzchen(sz, x, y, z, r, farbe=None):
    f, _ = herz_((x, y, z), r, 0.5)
    sz(f, stoff("#94502a", dunkel=0.17, hell=0.93, korn=0.4, zelle=0.9, kuehl=8), wichtig=1.5)
    g, _ = herz_((x, y + 0.1, z - 0.5), r * 0.5, 0.3)
    sz(g, farbe or ROT, wichtig=2)
    sz(strang([(x - r * 0.5, y + r * 0.8, z), (x, y + r * 1.7, z), (x + r * 0.5, y + r * 0.8, z)], 0.22), WEISS, wichtig=1.5)


def zucker():
    """Der Zuckerbäcker: Lebkuchenherzen an der Stange, Mandeln, Liebesäpfel, eine hohe Torte."""
    sz = Szene()
    theke(sz, ROT)
    geruest(sz)
    sz(kapsel((X - 17, 29.5, VORN + 2.2), (X + 17, 29.5, VORN + 2.2), 0.5), DUNKELHOLZ)
    for i, x in enumerate((-13.0, -6.6, 0.0, 6.6, 13.0)):
        herzchen(sz, X + x, 23.6 - (i % 2) * 1.2, VORN + 2.2, 2.9, (ROT, BLAU, GELB, GRUEN, ROT)[i])
    schale(sz, X - 14.5, VORN + 4.2, 3.1, stoff("#a8652c", dunkel=0.2, hell=0.95, korn=1.3, zelle=0.6, kuehl=20))
    schale(sz, X - 7.4, VORN + 4.6, 3.1, stoff("#f2c6d2", dunkel=0.4, hell=1.0, korn=1.2, zelle=0.6, kuehl=340))
    for i in range(5):                                                                       # Liebesäpfel im Ständer
        a = (X + 0.2 + (i % 3) * 2.6, THEKE + 3.9 + (i // 3) * 2.4, VORN + 3.4 + (i // 3) * 2.3)
        sz(kapsel((a[0], THEKE, a[2]), a, 0.3), HELLHOLZ)
        sz(kugel(a, 1.35), stoff("#c2182c", dunkel=0.16, hell=1.0, glanz=1.0, kuehl=345), wichtig=1.5)
    sz(kasten((X + 2.8, THEKE + 0.5, VORN + 4.5), (4.4, 0.5, 2.6), 0.1), DUNKELHOLZ)
    for k, r in enumerate((4.6, 3.4, 2.2)):                                                  # die Torte
        sz(walze((X + 13.0, THEKE + 1.7 + k * 3.0, VORN + 4.8), r, 1.5, 0.3), CREME if k != 1 else stoff("#eab4c4", dunkel=0.4, hell=1.0, kuehl=340))
        for i in range(10 - 2 * k):
            w = math.radians(i * 360 / (10 - 2 * k))
            sz(kugel((X + 13.0 + math.cos(w) * r, THEKE + 3.1 + k * 3.0, VORN + 4.8 + math.sin(w) * r), 0.55), WEISS, wichtig=1.5)
    sz(kugel((X + 13.0, THEKE + 10.3, VORN + 4.8), 0.9), ROT, wichtig=2)
    for i, x in enumerate((-13, -8, -3, 2, 7, 12)):                                          # Gläser auf dem Bord
        sz(walze((X + x, 15.6, HINTEN - 3.0), 1.7, 2.1, 0.3), (GELB, ROT, WEISS, GRUEN, ORANGE, LILA)[i].mit(korn=1.0, zelle=0.6))
        sz(walze((X + x, 18.0, HINTEN - 3.0), 1.3, 0.5, 0.2), HELLHOLZ)
    return [Gruppe(sz)]


def gewuerze():
    """Der Gewürzhändler: offene Säcke mit bunten Kegeln, eine Waage, Bündel mit getrockneten Kräutern."""
    sz = Szene()
    theke(sz, ORANGE)
    geruest(sz)
    kegel = ("#c23a1e", "#e6b022", "#7a4a1e", "#5f8a2c", "#d98a3a", "#8a2c4a")
    for i, farbe in enumerate(kegel):
        x, z = X - 15.0 + i * 6.0, VORN + 4.4
        sz(drehkoerper((x, THEKE, z), [(0, 0), (2.3, 0), (2.8, 1.5), (2.6, 2.6), (3.0, 3.2), (2.3, 3.0), (0, 2.4)], 0.2), JUTE)
        sz(drehkoerper((x, THEKE + 2.2, z), [(0, 4.2), (0.5, 3.6), (2.3, 0.4), (2.3, 0), (0, 0)], 0.1), stoff(farbe, dunkel=0.2, hell=0.98, korn=0.7, zelle=0.6), wichtig=1.3)
    sz(kapsel((X - 17, 30.0, VORN + 2.4), (X + 17, 30.0, VORN + 2.4), 0.5), DUNKELHOLZ)
    for i, x in enumerate((-14.0, -9.0, -4.0, 9.5, 14.0)):
        sz(kapsel((X + x, 29.6, VORN + 2.4), (X + x, 27.6, VORN + 2.4), 0.45), STRICK)
        sz(ei((X + x, 25.0, VORN + 2.4), (1.5, 2.9, 1.5)), (GRUEN, LILA, GRUEN, ROT, GRUEN)[i].mit(korn=1.2, zelle=0.7))
    # die Waage auf dem Bord vor der Wand
    b = (X + 3.0, 13.5, HINTEN - 3.2)
    sz(walze((b[0], b[1] + 0.4, b[2]), 1.6, 0.4, 0.1), GOLD)
    sz(kapsel(b, (b[0], b[1] + 6.4, b[2]), 0.4), GOLD)
    sz(kapsel((b[0] - 4.0, b[1] + 5.6, b[2]), (b[0] + 4.0, b[1] + 6.6, b[2]), 0.35), GOLD)
    for s, y in ((-1, 1.9), (1, 2.9)):
        sz(ei((b[0] + s * 4.0, b[1] + y, b[2]), (1.9, 0.5, 1.6)), GOLD)
        for k in (-1, 1):
            sz(kapsel((b[0] + s * 4.0 + k * 1.6, b[1] + y, b[2]), (b[0] + s * 4.0, b[1] + y + 3.6, b[2]), 0.14), STRICK)
    for i, x in enumerate((-13, -9, -5, 11, 14.5)):
        sz(drehkoerper((X + x, 13.5 if i < 3 else 22.5, HINTEN - 3.0), [(0, 0), (1.5, 0), (2.0, 1.6), (1.7, 3.6), (1.0, 4.4), (1.2, 5.0), (0, 5.0)], 0.1), (TURKIS, CREME, BLAU, ORANGE, TURKIS)[i])
    return [Gruppe(sz)]


def waffen():
    """Der Waffenhändler: an der Wand Klingen und ein Schild, auf der Theke ein Helm, Dolche auf rotem Samt."""
    sz = Szene()
    theke(sz, BLAU)
    geruest(sz)
    for i, x in enumerate((-13.5, -8.5, 8.5, 13.5)):
        y = 8.0
        z = HINTEN - 5.4
        sz(kasten((X + x, y + 9.5, z), (0.85, 7.0, 0.3)), STAHL, wichtig=1.2)
        sz(kasten((X + x, y + 9.5, z - 0.25), (0.22, 6.2, 0.2)), EISEN, wichtig=1.5)
        sz(kasten((X + x, y + 2.3, z), (2.3, 0.5, 0.5), 0.1), GOLD)
        sz(kapsel((X + x, y + 1.8, z), (X + x, y - 0.8, z), 0.5), LEDER)
        sz(kugel((X + x, y - 1.3, z), 0.75), GOLD)
    um = [(-4.2, 5.0), (4.2, 5.0), (4.2, 0.4), (3.2, -2.6), (0.0, -5.4), (-3.2, -2.6), (-4.2, 0.4)]
    f = vieleck((0, 0, 0), um, 0.7, 0.2)
    sz(lambda p: f(np.stack([p[..., 0] - X, p[..., 2] - (HINTEN - 5.6), p[..., 1] - 17.0], axis=-1)), BLAU.mit(flecken=((lambda p, n: np.abs(p[..., 0] - X) < 1.3, GELB),)))
    g = vieleck((0, 0, 0), [(x * 1.12, y * 1.1) for x, y in um], 0.5, 0.2)
    sz(lambda p: g(np.stack([p[..., 0] - X, p[..., 2] - (HINTEN - 5.2), p[..., 1] - 17.0], axis=-1)), STAHL)
    # Samt mit Dolchen
    sz(kasten((X - 9.0, THEKE + 0.25, VORN + 4.6), (7.6, 0.3, 3.4), 0.1), ROT)
    for i in range(3):
        x = X - 13.6 + i * 4.6
        sz(kasten((x, THEKE + 0.9, VORN + 3.4), (0.55, 0.25, 2.3)), STAHL, wichtig=1.5)
        sz(kasten((x, THEKE + 0.9, VORN + 5.9), (1.5, 0.35, 0.35)), GOLD, wichtig=1.5)
        sz(kapsel((x, THEKE + 0.9, VORN + 6.0), (x, THEKE + 0.9, VORN + 7.8), 0.42), LEDER, wichtig=1.5)
    # der Helm auf seinem Ständer
    h = (X + 11.5, THEKE + 5.6, VORN + 4.6)
    sz(walze((h[0], THEKE + 1.0, h[2]), 2.4, 1.0, 0.3), DUNKELHOLZ)
    sz(schnitt(ei(h, (3.3, 4.6, 3.7)), lambda p: (h[1] - 3.4) - p[..., 1]), STAHL)
    sz(kasten((h[0], h[1] + 0.2, h[2] - 3.5), (2.6, 0.45, 0.5)), SCHWARZ, wichtig=1.5)
    sz(kasten((h[0], h[1] + 2.4, h[2]), (0.4, 2.6, 3.9), 0.1), GOLD, wichtig=1)
    sz(ei((h[0], h[1] + 5.4, h[2] + 1.0), (0.9, 1.7, 3.0)), ROT.mit(korn=0.9, zelle=0.7))
    return [Gruppe(sz)]


def tiere():
    """Der Tierhändler: keine Theke, sondern ein Gatter mit Stroh, dahinter Käfige, Körbe und eine Stange mit einem Papagei."""
    sz = Szene()
    geruest(sz)
    sz(lambda p: np.maximum(np.maximum(np.abs(p[..., 0] - X) - (W - 1.5), np.abs(p[..., 2] - 7.0) - 12.0), np.abs(p[..., 1] - 0.5) - (0.5 + 0.7 * rauschen(p, 2.2, 4))), STROH)
    for y in (5.0, 10.5):
        sz(kasten((X, y, VORN + 1.4), (W - 1.0, 0.9, 0.6), 0.2), HOLZ)
    for x in (-9.5, 0.0, 9.5):
        sz(kasten((X + x, 6.5, VORN + 2.2), (0.9, 6.5, 0.7), 0.2), DUNKELHOLZ)
    for k, (x, farbe) in enumerate(((-11.5, GELB), (11.0, BLAU))):                            # zwei Käfige
        m = (X + x, 17.6, HINTEN - 3.6)
        sz(walze((m[0], 13.9, m[2]), 3.1, 0.5, 0.1), GOLD)
        for i in range(12):
            w = math.radians(i * 30)
            sz(strang([(m[0] + math.cos(w) * 2.8, 14.2, m[2] + math.sin(w) * 2.8), (m[0] + math.cos(w) * 2.8, 18.6, m[2] + math.sin(w) * 2.8), (m[0] + math.cos(w) * 1.6, 20.6, m[2] + math.sin(w) * 1.6), (m[0], 21.2, m[2])], 0.2), GOLD, wichtig=1.3)
        sz(ei((m[0], 16.0, m[2]), (0.95, 1.3, 1.1)), farbe)
        sz(kugel((m[0], 17.5, m[2] - 0.4), 0.8), farbe)
    # ein Korb mit Kätzchen, eine Hundehütte
    sz(drehkoerper((X - 2.0, 1.0, 11.0), [(0, 0), (3.6, 0), (4.6, 3.4), (4.0, 3.6), (0, 1.6)], 0.2), stoff("#a87a42", dunkel=0.2, hell=0.92, korn=0.9, zelle=0.7, kuehl=30))
    for x, farbe in ((-1.5, "#d98a3c"), (1.3, "#4a4440")):
        pelz = stoff(farbe, dunkel=0.18, hell=0.95, korn=0.6, zelle=0.7)
        sz(kugel((X - 2.0 + x, 4.7, 10.4), 1.45), pelz)
        for s in (-1, 1):
            sz(gedreht(kasten((X - 2.0 + x + s * 0.85, 6.1, 10.4), (0.45, 0.6, 0.3)), (X - 2.0 + x + s * 0.85, 6.1, 10.4), z=-s * 15), pelz, wichtig=1.3)
            sz(kasten((X - 2.0 + x + s * 0.55, 4.9, 9.0), (0.25, 0.3, 0.2)), SCHWARZ, wichtig=2)
    sz(kasten((X + 10.5, 4.6, 11.5), (4.6, 4.0, 4.6), 0.2), HOLZ)
    for s in (-1, 1):
        sz(gedreht(kasten((X + 10.5 + s * 2.9, 10.0, 11.3), (4.0, 0.5, 5.2), 0.1), (X + 10.5 + s * 2.9, 10.0, 11.3), z=-s * 34), ROT)
    sz(schnitt(walze((0, 0, 0), 0.0, 0.0), kugel((X, 0, 0), 1)) if False else kasten((X + 10.5, 3.9, 6.8), (2.0, 2.9, 0.4), 0.9), SCHWARZ, wichtig=1.5)
    # der Papagei auf seiner Stange
    sz(kapsel((X - 1.0, 13.5, HINTEN - 3.2), (X - 1.0, 18.0, HINTEN - 3.2), 0.5), DUNKELHOLZ)
    sz(kapsel((X - 4.0, 18.0, HINTEN - 3.2), (X + 2.0, 18.0, HINTEN - 3.2), 0.5), DUNKELHOLZ)
    sz(ei((X - 1.0, 20.2, HINTEN - 3.4), (1.3, 2.0, 1.4)), ROT)
    sz(kugel((X - 1.0, 22.6, HINTEN - 3.7), 1.25), ROT)
    sz(kasten((X - 1.0, 22.3, HINTEN - 5.0), (0.45, 0.6, 0.5), 0.1), GELB, wichtig=2)
    for s in (-1, 1):
        sz(kasten((X - 1.0 + s * 0.8, 22.9, HINTEN - 4.8), (0.2, 0.25, 0.2)), SCHWARZ, wichtig=2)
        sz(ei((X - 1.0 + s * 1.3, 19.9, HINTEN - 3.0), (0.5, 1.8, 1.2)), BLAU, wichtig=1)
    sz(kapsel((X - 1.0, 18.6, HINTEN - 2.8), (X - 1.0, 14.6, HINTEN - 1.8), 0.6, 0.4), BLAU)
    return [Gruppe(sz)]


def tuch():
    """Der Tuchhändler: Ballen in allen Farben, darüber hängen Teppiche."""
    sz = Szene()
    theke(sz, LILA)
    geruest(sz)
    farben = (ROT, GELB, BLAU, GRUEN, CREME, ORANGE, TURKIS, LILA)
    for i in range(6):                                                                       # Ballen auf der Theke, liegend gestapelt
        k, r = i % 4, i // 4
        x = X - 13.5 + k * 5.4 + r * 2.7
        y = THEKE + 1.9 + r * 3.3
        sz(gedreht(walze((x, y, VORN + 5.0), 2.0, 4.4, 0.3), (x, y, VORN + 5.0), x=90), farben[i])
        sz(gedreht(walze((x, y, VORN + 5.0), 0.7, 4.6, 0.1), (x, y, VORN + 5.0), x=90), HELLHOLZ, wichtig=1.5)
    for i, x in enumerate((9.5, 13.0, 16.0)):                                                 # Rollen, die stehen
        sz(walze((X + x, THEKE + 4.2 - i * 0.6, VORN + 4.6 + (i % 2) * 1.2), 1.5, 4.2 - i * 0.6, 0.3), farben[7 - i])
    for i, x in enumerate((-10.5, 0.0, 10.5)):                                                # Teppiche an der Wand
        a, b, c = ((ROT, GELB, NACHT), (BLAU, CREME, ROT), (GRUEN, GELB, LEDER))[i]
        m = (X + x, 16.0, HINTEN - 5.6)
        raute = lambda p, n, m=m: (np.abs(p[..., 0] - m[0]) / 2.6 + np.abs((p[..., 1] - m[1] + 20.0) % 6.0 - 3.0) / 2.6) < 1.0  # noqa: E731
        rand = lambda p, n, m=m: (np.abs(p[..., 0] - m[0]) > 3.3) | (np.abs(p[..., 1] - m[1]) > 9.2)  # noqa: E731
        sz(kasten(m, (4.3, 10.4, 0.35), 0.1), a.mit(flecken=((rand, c), (raute, b))))
        for k in range(8):
            sz(kasten((m[0] - 3.85 + k * 1.1, m[1] - 10.9, m[2]), (0.25, 0.7, 0.25)), CREME, wichtig=1.5)
        sz(kapsel((m[0] - 5.0, m[1] + 10.6, m[2]), (m[0] + 5.0, m[1] + 10.6, m[2]), 0.5), DUNKELHOLZ)
    return [Gruppe(sz)]


def karten():
    """Der Kartenhändler: gerollte Karten im Korb, eine große Karte an der Wand, Sanduhr, Bücher, Kerze."""
    sz = Szene()
    theke(sz, GRUEN)
    geruest(sz)
    perg = stoff("#dcc48c", dunkel=0.32, hell=0.98, korn=0.35, zelle=1.0, kuehl=35)
    m = (X + 1.0, 17.0, HINTEN - 5.4)
    land = lambda p, n: (rauschen(np.stack([p[..., 0], p[..., 1], np.zeros_like(p[..., 0])], axis=-1), 4.6, 9) > 0.5) & (np.abs(p[..., 0] - m[0]) < 8.6) & (np.abs(p[..., 1] - m[1]) < 5.6)  # noqa: E731
    weg = lambda p, n: (np.abs(p[..., 1] - m[1] - 1.8 * np.sin((p[..., 0] - m[0]) * 0.5)) < 0.4) & (np.floor(p[..., 0] / 1.1) % 2 == 0) & (np.abs(p[..., 0] - m[0]) < 7.5)  # noqa: E731
    sz(kasten(m, (10.0, 7.0, 0.3), 0.1), perg.mit(flecken=((weg, ROT), (land, stoff("#a9a566", dunkel=0.3, hell=0.95, korn=0.3, zelle=1.0)))))
    for s in (-1, 1):
        sz(kapsel((m[0] - 11.0, m[1] + s * 7.2, m[2]), (m[0] + 11.0, m[1] + s * 7.2, m[2]), 0.8), DUNKELHOLZ)
        sz(kapsel((m[0] + 5.6 - 0.9, m[1] - 2.0 + s * 0.9, m[2] - 0.5), (m[0] + 5.6 + 0.9, m[1] - 2.0 - s * 0.9, m[2] - 0.5), 0.35), ROT, wichtig=2)
    sz(drehkoerper((X - 13.0, THEKE, VORN + 4.6), [(0, 0), (2.6, 0), (3.3, 4.2), (2.9, 4.4), (0, 1.2)], 0.1), stoff("#a87a42", dunkel=0.2, hell=0.92, korn=0.9, zelle=0.7, kuehl=30))
    rng = random.Random(3)
    for i in range(7):
        w = math.radians(i * 51)
        u = (X - 13.0 + math.cos(w) * 1.5, THEKE + 1.5, VORN + 4.6 + math.sin(w) * 1.5)
        o = (X - 13.0 + math.cos(w) * 3.2, THEKE + 9.5 + rng.uniform(-1.4, 1.4), VORN + 4.6 + math.sin(w) * 2.4)
        sz(kapsel(u, o, 0.85), perg.mit(hell=rng.uniform(-0.6, 0.5)))
        sz(kapsel(tuple(np.array(u) * 0.35 + np.array(o) * 0.65), tuple(np.array(u) * 0.28 + np.array(o) * 0.72), 1.05), ROT if i % 2 else BLAU, wichtig=1.5)
    # Bücher
    for i, (farbe, w) in enumerate(((LEDER, 0), (BLAU, 12), (ROT, -8))):
        sz(gedreht(kasten((X - 4.0, THEKE + 1.0 + i * 1.9, VORN + 4.6), (3.6, 0.85, 2.7), 0.1), (X - 4.0, THEKE, VORN + 4.6), y=w), farbe)
        sz(gedreht(kasten((X - 3.7, THEKE + 1.0 + i * 1.9, VORN + 4.3), (3.6, 0.55, 2.7)), (X - 4.0, THEKE, VORN + 4.6), y=w), CREME, wichtig=0.8)
    # Sanduhr und Kerze
    s_ = (X + 5.6, THEKE, VORN + 4.4)
    for y in (0.4, 6.4):
        sz(walze((s_[0], s_[1] + y, s_[2]), 2.0, 0.4, 0.1), DUNKELHOLZ)
    sz(drehkoerper((s_[0], s_[1] + 0.8, s_[2]), [(0, 0), (1.4, 0), (1.5, 1.2), (0.35, 2.6), (1.5, 4.0), (1.4, 5.2), (0, 5.2)], 0.05), GLAS)
    sz(drehkoerper((s_[0], s_[1] + 0.9, s_[2]), [(0, 1.5), (1.6, 0), (0, 0)], 0.05), GELB, wichtig=1.5)
    for i in range(3):
        w = math.radians(90 + i * 120)
        sz(kapsel((s_[0] + math.cos(w) * 1.7, s_[1] + 0.6, s_[2] + math.sin(w) * 1.7), (s_[0] + math.cos(w) * 1.7, s_[1] + 6.2, s_[2] + math.sin(w) * 1.7), 0.25), DUNKELHOLZ)
    k = (X + 13.0, THEKE, VORN + 4.6)
    sz(walze((k[0], k[1] + 0.5, k[2]), 2.2, 0.5, 0.2), GOLD)
    sz(walze((k[0], k[1] + 3.4, k[2]), 1.2, 2.6, 0.3), CREME)
    sz(ei((k[0], k[1] + 7.2, k[2]), (0.5, 1.2, 0.5)), stoff("#ffcf5a", dunkel=0.6, hell=1.0, eigen=1.0), wichtig=2)
    return [Gruppe(sz)]


def wahrsagerin():
    """Das Zelt der Wahrsagerin: dunkelblau mit Sternen, vorn offen, drinnen ein runder Tisch mit einer Kugel."""
    sz = Szene()
    stern = lambda p, n: (np.sin(p[..., 0] * 1.7 + np.floor(p[..., 1] / 3.1) * 2.3) * np.sin(p[..., 1] * 1.9 + 0.9) > 0.88)  # noqa: E731
    zelt = NACHT.mit(flecken=((stern, GELB),))
    m = (X, 7.0)
    wand = lambda p: np.abs(np.maximum(np.abs(p[..., 0] - m[0]) * 0.9238 + np.abs(p[..., 2] - m[1]) * 0.3827, np.abs(p[..., 0] - m[0]) * 0.3827 + np.abs(p[..., 2] - m[1]) * 0.9238) - (15.6 - 0.5 * np.sin(np.arctan2(p[..., 2] - m[1], p[..., 0] - m[0]) * 16.0) * 0.6)) - 0.45  # noqa: E731
    weit = lambda y: 2.0 + 0.0085 * (27.5 - y) ** 2 + 0.05 * (27.5 - y)  # noqa: E731
    offen = lambda p: np.maximum(np.maximum(np.abs(p[..., 0] - X) - weit(np.minimum(p[..., 1], 27.5)), p[..., 2] + 3.0), p[..., 1] - 27.5)  # noqa: E731
    sz(lambda p: np.maximum(np.maximum(np.maximum(wand(p), p[..., 1] - 31.7), -p[..., 1]), -offen(p)), zelt)
    for s in (-1, 1):                                                                        # goldene Säume am Eingang
        rand = lambda y: weit(y) + 0.2  # noqa: E731
        sz(strang([(X + s * rand(y), y, m[1] - 15.9 + max(0.0, rand(y) - 6.0) * 0.44) for y in (0, 3, 6, 9, 12, 15, 18, 21, 24, 27)], 0.6), GOLD, wichtig=1)
    sz(strang([(X - 2.2, 27.0, m[1] - 15.9), (X, 28.2, m[1] - 15.9), (X + 2.2, 27.0, m[1] - 15.9)], 0.6), GOLD, wichtig=1)
    # der Tisch
    sz(walze((X, 5.0, 7.0), 5.6, 5.0, 0.3), LILA.mit(flecken=((lambda p, n: np.sin(np.arctan2(p[..., 2] - 7.0, p[..., 0] - X) * 14.0) > 0.75, LILA.mit(hell=-1.0)),)))
    sz(ring((X, 9.8, 7.0), 5.5, 0.45), GOLD, wichtig=1)
    sz(drehkoerper((X, 10.0, 7.0), [(0, 0), (2.4, 0), (1.4, 1.2), (1.8, 1.8), (0, 1.8)], 0.1), GOLD)
    sz(kugel((X, 14.2, 7.0), 2.9), stoff("#a58be8", dunkel=0.34, hell=1.0, glanz=1.0, eigen=0.55, kuehl=290), wichtig=1.5)
    sz(ei((X - 0.8, 15.0, 5.0), (0.8, 0.6, 0.6)), WEISS, wichtig=2)
    for s in (-1, 1):                                                                        # Karten und Kerzen
        sz(gedreht(kasten((X + s * 3.9, 10.3, 4.8), (0.9, 0.15, 1.3)), (X + s * 3.9, 10.3, 4.8), y=s * 25), CREME, wichtig=2)
        sz(walze((X + s * 4.2, 11.2, 9.2), 0.7, 1.4, 0.1), CREME)
        sz(ei((X + s * 4.2, 13.4, 9.2), (0.35, 0.85, 0.35)), stoff("#ffcf5a", dunkel=0.6, hell=1.0, eigen=1.0), wichtig=2)
    return [Gruppe(sz)]


def zeltdach():
    """Die Spitze dazu (Unterkante bei y = 0, steht auf 32 Punkten)."""
    sz = Szene()
    stern = lambda p, n: (np.sin(p[..., 0] * 1.5 + np.floor(p[..., 1] / 3.1) * 2.3) * np.sin(p[..., 1] * 1.7 + p[..., 2] * 0.6) > 0.88)  # noqa: E731
    zelt = NACHT.mit(flecken=((stern, GELB),))
    m = (X, 7.0)

    def acht(p):
        return np.maximum(np.abs(p[..., 0] - m[0]) * 0.9238 + np.abs(p[..., 2] - m[1]) * 0.3827, np.abs(p[..., 0] - m[0]) * 0.3827 + np.abs(p[..., 2] - m[1]) * 0.9238)
    sz(lambda p: np.maximum(np.abs(acht(p) - 17.2 * np.clip(1.0 - p[..., 1] / 22.0, 0.0, 1.0) ** 1.35) * 0.62 - 0.45, np.maximum(-0.2 - p[..., 1], p[..., 1] - 21.6)), zelt)
    zack = lambda p: np.maximum(np.abs(acht(p) - 17.3) - 0.35, np.maximum(p[..., 1] - 0.9, -3.2 + 2.6 * np.abs(np.sin(np.arctan2(p[..., 2] - m[1], p[..., 0] - m[0]) * 12.0)) - p[..., 1]))  # noqa: E731
    sz(geschoben(zack, (0.0, 1.6, 0.0)), GOLD.mit(glanz=0.3))
    sz(walze((X, 22.0, 7.0), 1.1, 2.6), GOLD)
    sz(kugel((X, 26.2, 7.0), 2.3), stoff("#a58be8", dunkel=0.34, hell=1.0, glanz=1.0, eigen=0.4, kuehl=290), wichtig=1)   # eine Kristallkugel auf der Spitze
    sz(ring((X, 24.6, 7.0), 1.5, 0.5), GOLD, wichtig=1)
    return [Gruppe(sz, schieb=(0.0, -1.6, 0.0), fein=1.0)]


def theater():
    """Das Puppentheater: ein schmaler roter Kasten, oben die Bühne mit Vorhang, dahinter eine gemalte Burg (die Bühne ist offen von y = 17 bis 31)."""
    sz = Szene()
    falten = lambda p, n: np.sin(p[..., 0] * 1.35) > 0.55  # noqa: E731
    sz(kasten((X, 8.0, 4.0), (12.5, 8.0, 6.0), 0.3), ROT.mit(flecken=((falten, ROT.mit(hell=-1.0)),)))
    sz(kasten((X, 16.4, 2.6), (14.0, 0.8, 8.0), 0.2), HELLHOLZ)
    for y in (1.0, 14.6):
        sz(kasten((X, y, -2.2), (13.0, 0.7, 0.5), 0.1), GOLD)
    for i in range(5):                                                                       # Rauten vorn
        w = X - 9.0 + i * 4.5
        sz(lambda p, w=w: np.maximum(np.abs(p[..., 0] - w) * 0.84 + np.abs(p[..., 1] - 8.0) * 0.54 - 1.5, np.abs(p[..., 2] + 2.3) - 0.45), GELB if i % 2 else BLAU, wichtig=1.5)
    himmel = stoff("#7fb4dc", dunkel=0.3, hell=1.0, korn=0.1, zelle=2.0, kuehl=260)
    burg = lambda p, n: (p[..., 1] < 23.0 + 3.0 * (np.abs(np.abs(p[..., 0] - X) - 5.0) < 1.9) + 0.9 * (np.floor(p[..., 0] / 1.2) % 2)) & (np.abs(p[..., 0] - X) < 7.2)  # noqa: E731
    huegel = lambda p, n: p[..., 1] < 19.6 + 1.5 * np.sin(p[..., 0] * 0.4)  # noqa: E731
    sz(kasten((X, 24.2, 9.4), (12.5, 7.6, 0.5)), himmel.mit(flecken=((huegel, GRUEN), (burg, STEIN))))
    for s in (-1, 1):
        sz(kasten((X + s * 13.0, 24.2, 3.4), (0.9, 7.6, 6.4), 0.2), DUNKELHOLZ)
        sz(lambda p, s=s: np.maximum(np.maximum(np.abs(p[..., 2] + 2.4 - 0.5 * np.sin(p[..., 0] * 2.0)) - 0.5, np.abs(p[..., 0] - (X + s * 10.6)) - (1.5 + 0.055 * (p[..., 1] - 23.0) ** 2 * 0.35 + 0.8 * (p[..., 1] < 23.0))), np.abs(p[..., 1] - 24.2) - 7.5), ROT)
        sz(strang([(X + s * 8.0, 23.0, -2.9), (X + s * 10.4, 22.4, -3.3), (X + s * 12.6, 23.4, -2.9)], 0.45), GOLD, wichtig=1.5)
    return [Gruppe(sz)]


def theaterdach():
    """Darüber das Schild mit einer Maske, die lacht (Unterkante bei y = 0, steht auf 32 Punkten)."""
    sz = Szene()
    zack = lambda p: np.maximum(np.maximum(np.abs(p[..., 2] + 2.9) - 0.5, np.abs(p[..., 0] - X) - 14.0), np.maximum(p[..., 1] - 3.4, (-0.2 + 2.2 * np.abs(((p[..., 0] - X + 60.0) % 4.0) / 2.0 - 1.0)) - p[..., 1]))  # noqa: E731
    sz(zack, ROT.mit(flecken=((lambda p, n: (np.floor((p[..., 0] - X + 60.0) / 4.0) % 2) == 0, GELB),)))
    sz(kasten((X, 4.2, 3.0), (14.4, 0.9, 6.9), 0.3), DUNKELHOLZ)
    bogen_ = vieleck((0, 0, 0), [(-13.0, 0.0), (13.0, 0.0), (12.0, 4.0), (8.0, 6.6), (4.0, 9.6), (0.0, 11.0), (-4.0, 9.6), (-8.0, 6.6), (-12.0, 4.0)], 0.7, 0.2)
    sz(lambda p: bogen_(np.stack([p[..., 0] - X, p[..., 2] + 2.6, p[..., 1] - 5.0], axis=-1)), ROT)
    for (ax, ay), (bx, by) in zip([(-12.0, 4.0), (-8.0, 6.6), (-4.0, 9.6), (0.0, 11.0), (4.0, 9.6), (8.0, 6.6)], [(-8.0, 6.6), (-4.0, 9.6), (0.0, 11.0), (4.0, 9.6), (8.0, 6.6), (12.0, 4.0)]):
        sz(kapsel((X + ax, 5.0 + ay, -2.6), (X + bx, 5.0 + by, -2.6), 0.65), GOLD)
    sz(ei((X, 10.0, -3.4), (3.1, 3.7, 0.9)), CREME, wichtig=1)
    for s in (-1, 1):
        sz(strang([(X + s * 2.1, 11.0, -4.3), (X + s * 1.3, 11.6, -4.4), (X + s * 0.5, 11.0, -4.3)], 0.35), SCHWARZ, wichtig=2)
        sz(kugel((X + s * 2.1, 9.4, -4.1), 0.65), stoff("#e88a7a", dunkel=0.4, hell=1.0), wichtig=2)
        sz(kugel((X + s * 13.4, 6.6, -2.4), 1.3), GOLD)
    sz(strang([(X - 1.6, 8.9, -4.2), (X - 0.8, 8.1, -4.3), (X + 0.8, 8.1, -4.3), (X + 1.6, 8.9, -4.2)], 0.4), ROT, wichtig=2)
    return [Gruppe(sz)]


def puppe(ritter: bool):
    """Eine Handpuppe (die Mitte bei 8, 8, 8): der Ritter mit seinem Schwert oder der grüne Drache."""
    sz = Szene()
    if ritter:
        sz(drehkoerper((8, 1.0, 8), [(0, 0), (2.6, 0), (1.5, 5.2), (0, 5.4)], 0.2), BLAU.mit(flecken=((lambda p, n: np.abs(p[..., 0] - 8.0) < 0.6, GELB),)))
        sz(kugel((8, 8.0, 8), 2.0), HAUT)
        sz(schnitt(dicker(kugel((8, 8.2, 8), 2.0), 0.4), lambda p: 8.2 - p[..., 1]), STAHL)
        sz(ei((8, 11.3, 8.4), (0.5, 1.3, 1.5)), ROT)
        for s in (-1, 1):
            sz(kasten((8 + s * 0.8, 7.7, 6.1), (0.3, 0.4, 0.2)), SCHWARZ, wichtig=2)
            sz(kapsel((8 + s * 1.3, 5.2, 8), (8 + s * 3.4, 5.9, 7.2), 0.75), BLAU)
            sz(kugel((8 + s * 3.7, 6.0, 7.1), 0.7), HAUT)
        sz(kasten((11.7, 9.2, 6.8), (0.35, 3.0, 0.25)), STAHL, wichtig=1.5)
        sz(kasten((11.7, 6.7, 6.8), (1.1, 0.3, 0.35)), GOLD, wichtig=1.5)
    else:
        gruen = stoff("#4c9a3c", dunkel=0.18, hell=0.95, korn=0.3, zelle=0.9, kuehl=150)
        bauch = stoff("#d8c864", dunkel=0.3, hell=1.0)
        sz(drehkoerper((8, 1.0, 8), [(0, 0), (2.8, 0), (1.8, 5.0), (0, 5.4)], 0.2), gruen.mit(flecken=((lambda p, n: n[..., 2] < -0.55, bauch),)))
        sz(ei((8, 8.2, 7.6), (1.9, 1.7, 2.2)), gruen)
        sz(ei((8, 7.6, 4.9), (1.4, 0.9, 1.6)), gruen)
        sz(kasten((8, 6.9, 4.6), (1.1, 0.25, 1.4), 0.1), ROT, wichtig=1.5)
        for s in (-1, 1):
            sz(kugel((8 + s * 1.1, 9.5, 6.4), 0.65), WEISS, wichtig=1.5)
            sz(kugel((8 + s * 1.1, 9.5, 5.8), 0.32), SCHWARZ, wichtig=2)
            sz(kapsel((8 + s * 0.9, 9.8, 8.6), (8 + s * 1.6, 12.0, 9.6), 0.5, 0.2), GELB, wichtig=1.2)
            sz(gedreht(ei((8 + s * 3.7, 6.3, 9.0), (2.3, 1.9, 0.3)), (8 + s * 1.5, 5.0, 9.0), z=s * 24), ORANGE)
        for i in range(3):
            sz(kasten((8, 9.9 - i * 2.0, 9.6 + i * 0.5), (0.3, 0.7, 0.7), 0.1), GELB, wichtig=1.2)
    return [Gruppe(sz)]


def lampe():
    """Eine Laterne aus Eisen und gelbem Glas; am Abend hängt an jeder Bude eine (oben ist der Haken bei y = 13)."""
    sz = Szene()
    sz(walze((8, 1.0, 8), 2.7, 0.7, 0.2), EISEN)
    sz(kasten((8, 4.6, 8), (1.9, 3.0, 1.9), 0.3), stoff("#ffcf5a", dunkel=0.66, hell=1.0, eigen=1.0, korn=0.1, zelle=1.0))
    for a in (-1, 1):
        for b in (-1, 1):
            sz(kasten((8 + a * 2.1, 4.6, 8 + b * 2.1), (0.4, 3.2, 0.4)), EISEN, wichtig=1)
    sz(drehkoerper((8, 7.8, 8), [(0, 0), (3.0, 0), (2.6, 0.9), (1.0, 2.0), (0, 2.2)], 0.1), EISEN)
    sz(kapsel((8, 9.8, 8), (8, 12.6, 8), 0.45), EISEN)
    return [Gruppe(sz)]


TEILE = {"lamp": lampe, "stall_sweets": zucker, "stall_spices": gewuerze, "stall_arms": waffen, "stall_animals": tiere, "stall_cloth": tuch, "stall_maps": karten, "tent_fortune": wahrsagerin, "stage": theater,
         "roof_sweets": lambda: dach(ROT, WEISS), "roof_spices": lambda: dach(ORANGE, GELB), "roof_arms": lambda: dach(BLAU, WEISS), "roof_animals": lambda: dach(GRUEN, CREME),
         "roof_cloth": lambda: dach(LILA, GELB), "roof_maps": lambda: dach(TURKIS, CREME), "roof_fortune": zeltdach, "roof_stage": theaterdach,
         "puppet_knight": lambda: puppe(True), "puppet_dragon": lambda: puppe(False)}


def main() -> None:
    nur = sys.argv[sys.argv.index("--nur") + 1].split(",") if "--nur" in sys.argv else None
    a = ASSETS / "kingdomsatwar"
    if "--schau" in sys.argv:
        import schau
        from PIL import Image
        bilder = []
        for n in nur or list(TEILE):
            m = zusammen(TEILE[n]())
            print(n, len(m.elemente), "Quader", m.textur.size, flush=True)
            bilder.append(schau.zeige(m.elemente, m.textur, groesse=(560, 520), drehung=200, neigung=16, mass=11.5 if "puppet" not in n else 30, mitte=(8, 14, 8) if "puppet" not in n else (8, 7, 8), grund=(122, 150, 176)))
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
    for n in nur or list(TEILE):
        m = zusammen(TEILE[n]())
        voxel.schreibe(m, a / f"models/item/fair/{n}.json", a / f"textures/item/fair/{n}.png", f"kingdomsatwar:item/fair/{n}", "minecraft:block/block", {"ambientocclusion": False})
        z = a / f"items/fair/{n}.json"
        z.parent.mkdir(parents=True, exist_ok=True)
        z.write_text(json.dumps({"model": {"type": "minecraft:model", "model": f"kingdomsatwar:item/fair/{n}"}}) + "\n", encoding="utf8")
        print(n, len(m.elemente), "Quader", m.textur.size, flush=True)


if __name__ == "__main__":
    main()
