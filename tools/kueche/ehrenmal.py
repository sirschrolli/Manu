"""
ehrenmal.py – das Ehrenmal der Gefallenen (seit 2.0, Teil 10): die Statue eines Ritters aus Bronze, der mit gesenktem Haupt auf seinem Schwert Wache hält (drei Blöcke hoch, ein Modell am
mittleren Block), und die Feuerschale davor. Vorn ist −z. Schreibt models/block/memorial/*.json und textures/block/memorial/*.png (die Blockzustände schreibt datagen).

    ehrenmal.py [--schau AUS.png] [--nur NAME,NAME]
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import numpy as np  # noqa: E402
import tafel  # noqa: E402

tafel.laden()
import voxel  # noqa: E402
from bloecke import ASSETS  # noqa: E402
from form import bogen, dicker, drehkoerper, ei, gedreht, geschoben, gewellt, halbraum, kapsel, kasten, kugel, ohne, rauschen, ring, schnitt, strang, vereint, vieleck, walze, weich  # noqa: E402
from gruppen import Gruppe, zusammen  # noqa: E402
from szene import Szene, stoff  # noqa: E402

# Alte Bronze: von Wind und Regen hell blaugrün geworden; wo Hände sie berühren und an den Kanten schimmert noch das Metall
def laeufe(p, n):
    """Dunkle Läufe, wo der Regen herabrinnt."""
    q = p.copy()
    q[..., 1] *= 0.10
    return (rauschen(q, 1.1, 21) > 0.78) & (np.abs(n[..., 1]) < 0.6)


ROH = stoff("#b28a4c", dunkel=0.18, hell=1.0, glanz=0.8, korn=0.15, zelle=1.6, kuehl=20)
BRONZE = stoff("#74a28e", dunkel=0.17, hell=0.95, glanz=0.12, korn=0.18, zelle=1.8, kuehl=215, flecken=((laeufe, stoff("#5c8272", dunkel=0.15, hell=0.86, korn=0.2, zelle=1.6, kuehl=215)),))
DUNKEL = stoff("#4b6a60", dunkel=0.12, hell=0.8, korn=0.2, zelle=1.4, kuehl=225)
BLANK = stoff("#9cc2ab", dunkel=0.24, hell=1.0, glanz=0.35, korn=0.12, zelle=1.6, kuehl=205)
STEIN = stoff("#8d8f8d", dunkel=0.2, hell=0.9, korn=0.9, zelle=1.1, kuehl=240)
EISEN = stoff("#4a4e57", dunkel=0.11, hell=0.86, glanz=0.5, korn=0.5, zelle=0.9, kuehl=270)
KOHLE = stoff("#2d2826", dunkel=0.06, hell=0.46, korn=1.2, zelle=0.7, kuehl=20)
GLUT = stoff("#ff8a2a", dunkel=0.5, hell=1.0, korn=0.8, zelle=0.6, eigen=1.0)


def koerper():
    """Der Wächter ohne Haupt und Schild, auf seiner Platte. Mitte x = 8, vorn −z, y ab 0."""
    sz = Szene()
    X, Z = 8.0, 8.5
    v = lambda x, y, z: (X + x, y, Z + z)  # noqa: E731
    sz(kasten(v(0, 1.2, -1.0), (7.5, 1.2, 7.7), 0.3), BRONZE)
    sz(kasten(v(0, 2.7, -1.0), (6.9, 0.5, 7.1), 0.3), DUNKEL)
    b = 3.0

    # ---------------------------------------------------------------- der Umhang: von den Schultern bis zum Boden, in tiefen Falten
    def mantel(p):
        q = p - np.array(v(0, 0, 0))
        y = q[..., 1]
        t = np.clip((32.0 - y) / 29.0, 0.0, 1.0)
        breit = 5.9 + 1.9 * t ** 1.2
        tief = 3.1 + 1.7 * t ** 1.2
        w = np.arctan2(q[..., 0] / breit, q[..., 2] / tief)
        falte = np.cos(w * 9.0) * (0.04 + 0.15 * t)
        r = np.hypot(q[..., 0] / breit, (q[..., 2] - 0.5) / tief)
        d = (np.abs(r - 1.0 - falte) - 0.16) * np.minimum(breit, tief) * 0.85
        return np.maximum(np.maximum(d, 0.2 - q[..., 2]), np.maximum(y - 32.0, b + 0.2 - y))
    sz(mantel, BRONZE, wichtig=1)
    # die Schließe: eine Kette über der Brust
    sz(strang([v(-4.4, b + 27.2, -2.2), v(-2.2, b + 26.0, -3.6), v(0, b + 25.6, -4.0), v(2.2, b + 26.0, -3.6), v(4.4, b + 27.2, -2.2)], 0.42), ROH, wichtig=1)
    for s in (1, -1):
        sz(kugel(v(s * 4.5, b + 27.2, -2.3), 1.0), ROH, wichtig=1)
    # ---------------------------------------------------------------- Beine: Panzerschuhe, Schienen, Kniekacheln
    for s in (1, -1):
        fuss = ei(v(s * 2.7, b + 0.9, -2.2), (1.7, 1.4, 3.1))
        sz(schnitt(fuss, lambda p: (b + 0.1) - p[..., 1]), BRONZE)
        for i in range(2):
            sz(schnitt(dicker(fuss, 0.25), kasten(v(s * 2.7, b + 1.4, -3.4 + i * 1.5), (3, 2, 0.25))), BLANK, wichtig=1)
        sz(kapsel(v(s * 2.6, b + 2.0, -0.4), v(s * 2.5, b + 8.0, -0.6), 1.5, 1.8), BRONZE)
        sz(walze(v(s * 2.6, b + 2.9, -0.4), 1.9, 0.3, 0.1), BLANK, wichtig=1)
        sz(kugel(v(s * 2.5, b + 9.2, -1.0), 2.0), BLANK)
        sz(kapsel(v(s * 2.4, b + 10.4, -0.5), v(s * 2.2, b + 17.0, 0.0), 2.0, 2.4), BRONZE)

    # ---------------------------------------------------------------- Waffenrock: fällt vom Gürtel bis übers Knie, vorn geschlitzt
    def rock(p):
        q = p - np.array(v(0, 0, 0))
        y = q[..., 1]
        t = np.clip((b + 18.5 - y) / 9.0, 0.0, 1.0)
        breit, tief = 4.2 + 1.1 * t, 2.8 + 1.2 * t
        w = np.arctan2(q[..., 0] / breit, -q[..., 2] / tief)
        r = np.hypot(q[..., 0] / breit, q[..., 2] / tief) + np.cos(w * 9.0) * 0.06 * t
        d = (r - 1.0) * np.minimum(breit, tief) * 0.85
        d = np.maximum(d, np.where(q[..., 2] < 0, 0.7 * t - np.abs(q[..., 0]), -9.0))
        return np.maximum(np.maximum(d, y - (b + 18.6)), (b + 9.5) - y)
    sz(rock, BRONZE)
    sz(schnitt(dicker(rock, 0.25), kasten(v(0, b + 9.9, 0), (9, 0.4, 9))), BLANK, wichtig=1)                 # der Saum
    # ---------------------------------------------------------------- Brust, Gürtel, Kragen
    brust = ei(v(0, b + 23.2, -0.1), (5.1, 5.0, 3.5))
    sz(weich(1.2, brust, ei(v(0, b + 19.4, 0.0), (4.2, 3.0, 2.8))), BRONZE)
    sz(schnitt(dicker(brust, 0.3), kasten(v(0, b + 23, -4), (0.3, 4.0, 3.2))), BLANK, wichtig=1)
    sz(schnitt(dicker(brust, 0.3), kasten(v(0, b + 20.4, 0), (6.5, 0.3, 6))), BLANK, wichtig=1)
    sz(schnitt(walze(v(0, b + 18.5, 0), 5.0, 0.8, 0.2), lambda p: (np.hypot((p[..., 0] - X) / 4.7, (p[..., 2] - Z) / 3.2) - 1.0) * 3.0), DUNKEL)
    sz(kasten(v(0, b + 18.5, -3.2), (1.1, 1.0, 0.4), 0.2), ROH, wichtig=2)
    sz(gedreht(walze(v(0, b + 28.0, -0.2), 2.9, 1.0, 0.3), v(0, b + 28.0, -0.2), x=-12), BLANK)
    # ---------------------------------------------------------------- Schultern: drei Lagen Platten
    for s in (1, -1):
        m = v(s * 5.3, b + 26.0, 0.0)
        for i, (r, h) in enumerate(((2.7, 2.3), (2.55, 1.9), (2.4, 1.6))):
            schulter = gedreht(ei((m[0] + s * 0.2 * i, m[1] - 1.5 * i, m[2]), (r, h, r + 0.3)), m, z=s * -12)
            sz(schnitt(schulter, lambda p, i=i: (m[1] - 1.5 * i - 1.4) - p[..., 1]), BRONZE)
            sz(schnitt(dicker(schulter, 0.28), lambda p, i=i: np.abs(p[..., 1] - (m[1] - 1.5 * i - 1.1)) - 0.3), BLANK, wichtig=1)
        # Arme: vom Ellbogen nach vorn zur Mitte, die Hände übereinander auf dem Knauf
        sz(kapsel(v(s * 5.7, b + 23.0, 0.0), v(s * 5.8, b + 19.6, -1.3), 1.6, 1.5), BRONZE)
        sz(kugel(v(s * 5.8, b + 19.0, -1.5), 1.75), BLANK)
        sz(kapsel(v(s * 5.3, b + 19.0, -2.2), v(s * 1.9, b + 19.0, -5.6), 1.5, 1.3), BRONZE)
    # ---------------------------------------------------------------- das Schwert: die Spitze auf der Platte, die Parierstange geschwungen wie ein Widderhorn
    k = v(0, 0, -6.5)
    sz(kasten((k[0], b + 7.2, k[2]), (1.0, 7.2, 0.5), 0.0), BLANK)
    sz(kasten((k[0], b + 8.4, k[2]), (0.25, 6.0, 0.75), 0.0), DUNKEL, wichtig=1)
    for s in (1, -1):
        sz(strang([(k[0], b + 15.2, k[2]), (k[0] + s * 2.2, b + 15.4, k[2]), (k[0] + s * 3.7, b + 14.4, k[2]), (k[0] + s * 3.9, b + 13.0, k[2]), (k[0] + s * 2.9, b + 12.5, k[2])], 0.7, 0.5), ROH)
    sz(kapsel((k[0], b + 15.6, k[2]), (k[0], b + 18.4, k[2]), 0.7), DUNKEL)
    sz(kugel((k[0], b + 18.9, k[2]), 1.2), ROH)                                                             # der Knauf schaut unter den Händen hervor
    sz(ei(v(0.9, b + 20.3, -6.2), (2.2, 1.0, 1.6)), BRONZE.mit(hell=0.6))
    sz(ei(v(-0.5, b + 21.6, -6.1), (2.3, 1.0, 1.6)), BLANK)
    for i in range(4):
        sz(kasten(v(-1.8 + i * 1.0, b + 20.9, -7.6), (0.3, 1.0, 0.45), 0.1), BLANK.mit(hell=1.0 if i % 2 else 0.2), wichtig=1)
        sz(kasten(v(-0.7 + i * 1.0, b + 19.7, -7.5), (0.3, 0.8, 0.45), 0.1), BRONZE.mit(hell=1.0 if i % 2 else 0.2), wichtig=1)
    return sz


def haupt():
    """Das Haupt in der Kettenhaube, gerade gebaut (der Hals bei y = 2); gesenkt wird es als Ganzes."""
    sz = Szene()
    X, Z = 8.0, 8.0
    v = lambda x, y, z: (X + x, y, Z + z)  # noqa: E731
    haube = weich(0.9, ei(v(0, 6.4, 0.2), (3.7, 4.2, 3.9)), ei(v(0, 2.8, 0.3), (3.6, 2.2, 3.2)))
    offen = kasten(v(0, 5.7, -4.2), (2.2, 2.9, 2.0), 0.9)
    ringe = lambda p, n: ((p[..., 0] + p[..., 2] * 0.7 + np.floor(p[..., 1] / 1.0) * 0.5) % 1.0 < 0.5) & (p[..., 1] % 1.0 < 0.5)  # noqa: E731
    sz(ohne(haube, offen), BRONZE.mit(flecken=((ringe, DUNKEL),)))
    sz(schnitt(dicker(ohne(haube, offen), 0.3), dicker(offen, 0.45)), BLANK, wichtig=1)                      # der Rand der Haube
    sz(kasten(v(0, 5.8, -1.7), (2.35, 2.9, 1.4), 0.6), BRONZE.mit(flecken=(), hell=0.8))                       # das Gesicht
    sz(kasten(v(0, 5.6, -3.3), (0.5, 0.95, 0.5), 0.1), BLANK)                                               # Nase
    for s in (1, -1):
        sz(kasten(v(s * 1.25, 6.9, -3.05), (0.75, 0.25, 0.3)), DUNKEL, wichtig=1)                            # Brauen
        sz(kasten(v(s * 1.25, 6.1, -3.0), (0.75, 0.25, 0.25)), DUNKEL, wichtig=1)                            # geschlossene Lider
    bart = weich(0.6, kasten(v(0, 3.5, -2.6), (1.9, 1.2, 1.1), 0.5), ei(v(0, 2.4, -2.7), (1.3, 1.5, 1.0)))
    sz(bart, BRONZE.mit(flecken=((lambda p, n: (p[..., 0] % 1.0 < 0.5), DUNKEL.mit(hell=1.2)),)))
    sz(kasten(v(0, 4.3, -3.45), (1.1, 0.25, 0.4)), DUNKEL, wichtig=2)                                        # Mund
    sz(schnitt(dicker(haube, 0.3), kasten(v(0, 9.0, 1.0), (0.4, 3.0, 5.5))), BLANK, wichtig=1)               # die Naht der Haube
    return sz


def wappen():
    """Der Schild, flach vor der Mitte gebaut; er lehnt an seinem Bein."""
    sz = Szene()
    umriss = [(-3.5, 5.0), (3.5, 5.0), (3.5, 0.8), (2.9, -2.0), (1.7, -4.0), (0.0, -5.2), (-1.7, -4.0), (-2.9, -2.0), (-3.5, 0.8)]
    m = (8.0, 6.0, 8.0)

    def platte(dick, z, mass=1.0, form=umriss):
        f = vieleck((0, 0, 0), [(x * mass, y * mass) for x, y in form], dick, 0.0)
        return lambda p: f(np.stack([p[..., 0] - m[0], p[..., 2] - m[2] - z, p[..., 1] - m[1]], axis=-1))
    sz(platte(0.5, 0.0), ROH)
    sz(platte(0.5, -0.25, 0.80), BRONZE.mit(flecken=()), wichtig=1)
    sz(platte(0.5, -0.5, 1.0, [(-2.0, -1.4), (2.0, -1.4), (2.4, 1.9), (1.1, 0.6), (0, 2.3), (-1.1, 0.6), (-2.4, 1.9)]), ROH, wichtig=2)   # eine Krone
    return sz


def statue():
    """Am mittleren der drei Blöcke: y von −16 bis 32."""
    return [Gruppe(koerper(), schieb=(0.0, -16.0, 0.0)),
            Gruppe(haupt(), x=-20, um=(8.0, 2.0, 8.0), schieb=(0.0, 13.4, 0.3)),
            Gruppe(wappen(), x=-17, y=-26, um=(8.0, 1.0, 8.0), schieb=(5.3, -13.6, -4.6))]


def schale(brennt: bool):
    """Die Feuerschale vor dem Ehrenmal, auf drei Füßen."""
    sz = Szene()
    m = (8.0, 0.0, 8.0)
    sz(drehkoerper(m, [(0, 5.2), (2.2, 5.0), (4.6, 6.2), (6.4, 8.8), (6.9, 10.4), (6.2, 10.6), (5.4, 9.2), (3.6, 7.6), (0, 7.2)], 0.15), BRONZE)
    sz(ring((8.0, 10.4, 8.0), 6.5, 0.5), BLANK, wichtig=1)
    for i in range(3):
        a = math.radians(i * 120 + 90)
        c, s = math.cos(a), math.sin(a)
        sz(strang([(8 + c * 3.4, 6.2, 8 + s * 3.4), (8 + c * 5.2, 4.2, 8 + s * 5.2), (8 + c * 4.6, 1.8, 8 + s * 4.6), (8 + c * 5.8, 0.5, 8 + s * 5.8)], 0.8, 0.95), BRONZE)
    for i in range(6):
        a = math.radians(i * 60 + 30)
        sz(kugel((8 + math.cos(a) * 6.2, 8.9, 8 + math.sin(a) * 6.2), 0.7), BLANK, wichtig=1)
    sz(schnitt(ei((8.0, 8.6, 8.0), (5.4, 1.6, 5.4)), lambda p: 7.6 - p[..., 1]), KOHLE)
    rng = np.random.default_rng(4)
    for i in range(9):
        a, r = rng.uniform(0, 6.28), rng.uniform(0.6, 4.2)
        sz(ei((8 + math.cos(a) * r, 9.9, 8 + math.sin(a) * r), (1.1, 0.7, 0.9)), GLUT if brennt and i % 2 == 0 else KOHLE, wichtig=1)
    return [Gruppe(sz)]


GOLD_ = stoff("#e0ab3a", dunkel=0.24, hell=1.0, glanz=0.9, korn=0.1, zelle=1.4, kuehl=15)
GOLD_TIEF = stoff("#a8741f", dunkel=0.2, hell=0.9, glanz=0.4, korn=0.1, zelle=1.4, kuehl=10)
SILBER = stoff("#c9cfd6", dunkel=0.28, hell=1.0, glanz=0.8, korn=0.1, zelle=1.4, kuehl=255)
#: der Schmelz der fünf Orden (wie in truppen_eigen.ORDEN)
SCHMELZ = {"crown": "#b3202a", "shield": "#2f63c4", "bear": "#6b4223", "swords": "#ece6d6", "tower": "#3c8446"}


def flach(umriss, dick, m, tief=0.0):
    """Ein Umriss, der nach vorn (−z) zeigt."""
    f = vieleck((0, 0, 0), umriss, dick, 0.05)
    return lambda p: f(np.stack([p[..., 0] - m[0], p[..., 2] - m[2] - tief, p[..., 1] - m[1]], axis=-1))


def scheibe(m, r, dick, tief=0.0):
    return gedreht(walze((m[0], m[1], m[2] + tief), r, dick, 0.1), (m[0], m[1], m[2] + tief), x=90)


def zeichen(sz, name, m, s=1.0, tief=-0.9, wer=None):
    """Das Bild auf dem Schmelz."""
    wer = wer or GOLD_
    d = 0.35
    x, y, z = m
    k = lambda a, b, c, e: kasten((x + (a + c) / 2 * s, y + (b + e) / 2 * s, z + tief), (abs(c - a) / 2 * s, abs(e - b) / 2 * s, d), 0.05)  # noqa: E731
    if name == "crown":
        sz(flach([(-2.5 * s, -1.6 * s), (2.5 * s, -1.6 * s), (2.9 * s, 1.9 * s), (1.35 * s, 0.3 * s), (0, 2.5 * s), (-1.35 * s, 0.3 * s), (-2.9 * s, 1.9 * s)], d, m, tief), wer, wichtig=2)
        for a, b in ((-2.9, 2.2), (0, 2.8), (2.9, 2.2)):
            sz(kugel((x + a * s, y + b * s, z + tief), 0.55 * s), wer, wichtig=2)
    elif name == "shield":
        sz(flach([(-2.2 * s, 2.4 * s), (2.2 * s, 2.4 * s), (2.2 * s, -0.2 * s), (1.3 * s, -1.7 * s), (0, -2.8 * s), (-1.3 * s, -1.7 * s), (-2.2 * s, -0.2 * s)], d, m, tief), wer, wichtig=2)
        sz(k(-0.3, -1.8, 0.3, 1.9), GOLD_TIEF, wichtig=3)
    elif name == "bear":
        sz(ei((x, y - 0.9 * s, z + tief), (1.75 * s, 1.35 * s, d)), wer, wichtig=2)
        for a, b in ((-2.2, 0.6), (-0.8, 1.7), (0.8, 1.7), (2.2, 0.6)):
            sz(ei((x + a * s, y + b * s, z + tief), (0.62 * s, 0.85 * s, d)), wer, wichtig=2)
    elif name == "swords":
        for v in (1, -1):
            um = (x, y, z + tief - 0.15 * v)
            f = lambda form, um=um, v=v: gedreht(form, um, z=v * 43)  # noqa: E731
            sz(f(kasten((um[0], um[1] + 0.9 * s, um[2]), (0.38 * s, 2.5 * s, 0.25))), stoff("#5d6570", dunkel=0.2, hell=0.95, glanz=0.6, kuehl=255), wichtig=3)
            sz(f(kasten((um[0], um[1] - 1.75 * s, um[2]), (1.15 * s, 0.3 * s, 0.35), 0.05)), GOLD_, wichtig=3)
            sz(f(kasten((um[0], um[1] - 2.5 * s, um[2]), (0.32 * s, 0.7 * s, 0.3), 0.05)), GOLD_, wichtig=3)
    else:
        sz(k(-1.4, -2.6, 1.4, 1.0), wer, wichtig=2)
        sz(k(-2.0, 0.8, 2.0, 1.7), wer, wichtig=2)
        for a in (-1.6, 0.0, 1.6):
            sz(k(a - 0.45, 1.5, a + 0.45, 2.7), wer, wichtig=2)
        sz(k(-0.5, -2.7, 0.5, -1.0), GOLD_TIEF, wichtig=3)


def medaillon(name):
    """Einer der fünf Orden, groß von vorn (für die Fenster)."""
    sz = Szene()
    m = (8.0, 8.0, 8.0)
    sz(scheibe(m, 6.6, 0.7), GOLD_)
    for i in range(12):
        a = math.radians(i * 30 + 15)
        sz(kugel((8 + math.cos(a) * 6.3, 8 + math.sin(a) * 6.3, 7.5), 0.75), GOLD_, wichtig=1)
    sz(scheibe(m, 5.3, 0.6, -0.4), stoff(SCHMELZ[name], dunkel=0.22, hell=0.96, glanz=0.5, korn=0.05, zelle=2.0, kuehl=300))
    zeichen(sz, name, m, 1.15, -1.1)
    return sz


def orden_():
    """Der Orden in der Hand: eine goldene Scheibe mit Krone am rot-weißen Band."""
    sz = Szene()
    m = (8.0, 5.0, 8.0)
    rot = stoff("#b3202a", dunkel=0.2, hell=0.95, korn=0.25, zelle=0.9, kuehl=340)
    weiss = stoff("#ece6d6", dunkel=0.4, hell=1.0, korn=0.2, zelle=0.9, kuehl=255)
    streif = lambda p, n: np.abs(np.abs(p[..., 0] - 8.0 - (p[..., 1] - 9.0) * np.sign(p[..., 0] - 8.0) * 0.28) - 1.1) < 0.42  # noqa: E731
    for v in (1, -1):
        band = gedreht(kasten((8 + v * 1.25, 12.0, 8.0 + 0.12 * v), (1.25, 3.6, 0.28), 0.05), (8.0, 9.4, 8.0), z=-v * 15)
        sz(band, rot.mit(flecken=((streif, weiss),)))
    sz(kasten((8.0, 15.1, 8.0), (3.6, 0.55, 0.6), 0.15), GOLD_)
    sz(ring((8.0, 9.3, 8.0), 0.9, 0.3) if False else gedreht(ring((8.0, 9.5, 8.0), 0.85, 0.32), (8.0, 9.5, 8.0), x=90), GOLD_, wichtig=1)
    sz(scheibe(m, 4.1, 0.7), GOLD_)
    for i in range(10):
        a = math.radians(i * 36 + 18)
        sz(kugel((8 + math.cos(a) * 4.0, 5 + math.sin(a) * 4.0, 8.0), 0.62), GOLD_, wichtig=1)
    for s in (-1, 1):
        sz(scheibe(m, 3.0, 0.5, 0.35 * s), rot.mit(korn=0.05, glanz=0.5))
    zeichen(sz, "crown", (8.0, 4.8, 8.0), 0.78, -0.95)
    return sz


#: wie man den Orden hält: (Drehung, Verschiebung, Größe)
HALTEN = {"thirdperson_righthand": ((0, 180, 0), (0, 1.5, 1.0), 0.55), "thirdperson_lefthand": ((0, 180, 0), (0, 1.5, 1.0), 0.55), "firstperson_righthand": ((0, 200, 4), (1.0, 3.0, 0.5), 0.62),
          "firstperson_lefthand": ((0, 160, -4), (1.0, 3.0, 0.5), 0.62), "ground": ((0, 0, 0), (0, 2, 0), 0.5), "fixed": ((0, 180, 0), (0, 0, 0), 0.95), "head": ((0, 180, 0), (0, 13, 0), 0.9),
          "gui": ((0, 180, 0), (0, 0, 0), 1.0)}


def zeichnungen():
    import bild
    from PIL import Image
    a = ASSETS / "kingdomsatwar"
    licht = np.array((0.38, 0.58, -0.72), np.float32)                                           # (von vorn oben: Vorn ist −z)
    licht = licht / np.linalg.norm(licht)
    bild.zeichne(orden_(), neigung=8, drehung=194, licht=licht).save(a / "textures/item/medal_of_honour.png")
    for name in SCHMELZ:
        ziel = a / f"textures/gui/medal/{name}.png"
        ziel.parent.mkdir(parents=True, exist_ok=True)
        bild.zeichne(medaillon(name), neigung=0, drehung=180, licht=licht).save(ziel)
    m = voxel.modell(orden_())
    display = {k: {"rotation": list(r), "translation": list(t), "scale": [s, s, s]} for k, (r, t, s) in HALTEN.items()}
    voxel.schreibe(m, a / "models/item/siege/medal_of_honour.json", a / "textures/item/siege/medal_of_honour.png", "kingdomsatwar:item/siege/medal_of_honour", "minecraft:block/block",
                   {"display": display, "gui_light": "front"})
    print("Orden", len(m.elemente), "Quader", m.textur.size)
    # die Vorderseite der Namenstafel: eine Bronzeplatte mit Rand und vier Nägeln in behauenem Stein (32 × 32)
    rng = np.random.default_rng(7)
    b = np.zeros((32, 32, 3))
    stein, dunkel_ = np.array((126, 126, 124.0)), np.array((58, 44, 28.0))
    for y in range(32):
        for x in range(32):
            d = min(x, y, 31 - x, 31 - y)
            if d < 2:
                c = stein * (1.18 if y < 2 or x < 1 else 0.72 if y > 29 or x > 30 else 1.0) + rng.normal(0, 5)
            elif d == 2:
                c = np.array((40, 30, 20.0))
            elif d == 3:
                c = np.array((171, 128, 66.0)) * (1.22 if y == 3 or x == 3 else 0.74)
            else:
                wolke = rng.normal(0, 2.2) + 4 * math.sin(x * 0.7 + y * 0.35) * math.cos(y * 0.5)
                c = dunkel_ * (1.14 - 0.30 * (y / 31)) + wolke
                if d == 4 and (y == 4 or x == 4): c = c * 0.72
            b[y, x] = c
    import json
    seite = "minecraft:block/stone_bricks"
    (a / "models/block/memorial/tablet.json").write_text(json.dumps({"parent": "minecraft:block/cube", "textures": {
        "north": "kingdomsatwar:block/memorial/tablet_front", "south": seite, "east": seite, "west": seite, "up": seite, "down": seite, "particle": seite}}), encoding="utf8")
    # im Inventar und in der Hand: dieselben Modelle, nur kleiner
    def klein(name, block, gui, hand, boden):
        d = {"gui": {"rotation": [18, 215, 0], "translation": gui[0], "scale": [gui[1]] * 3}, "ground": {"translation": [0, 3, 0], "scale": [boden] * 3},
             "fixed": {"rotation": [0, 180, 0], "scale": [boden * 1.6] * 3}, "head": {"rotation": [0, 180, 0], "translation": [0, 14, 0], "scale": [hand * 1.6] * 3}}
        for s, y in (("righthand", 200), ("lefthand", 160)):
            d["thirdperson_" + s] = {"rotation": [72, y, 0], "translation": [0, 2.5, 0.5], "scale": [hand] * 3}
            d["firstperson_" + s] = {"rotation": [0, y, 0], "translation": [0, 2, 0], "scale": [hand] * 3}
        z = a / f"models/item/memorial/{name}.json"
        z.parent.mkdir(parents=True, exist_ok=True)
        z.write_text(json.dumps({"parent": f"kingdomsatwar:block/memorial/{block}", "gui_light": "side", "display": d}), encoding="utf8")
    klein("guardian_statue", "guardian", ([0, 0, 0], 0.33), 0.24, 0.2)
    klein("fire_bowl", "fire_bowl", ([0, 1.5, 0], 0.72), 0.4, 0.35)
    for cx, cy in ((5, 5), (26, 5), (5, 26), (26, 26)):
        b[cy, cx] = (224, 184, 104); b[cy, cx + (1 if cx < 16 else -1)] = (150, 108, 54); b[cy + 1 if cy < 16 else cy - 1, cx] = (150, 108, 54)
    Image.fromarray(np.clip(b, 0, 255).astype(np.uint8)).save(a / "textures/block/memorial/tablet_front.png")


DINGE = {"guardian": statue, "fire_bowl": lambda: schale(True), "fire_bowl_cold": lambda: schale(False)}


def schreibe(name, m):
    voxel.schreibe(m, ASSETS / f"kingdomsatwar/models/block/memorial/{name}.json", ASSETS / f"kingdomsatwar/textures/block/memorial/{name}.png", f"kingdomsatwar:block/memorial/{name}",
                   "minecraft:block/block", {"ambientocclusion": False})
    print(name, len(m.elemente), "Quader, Textur", m.textur.size, flush=True)


def main() -> None:
    nur = sys.argv[sys.argv.index("--nur") + 1].split(",") if "--nur" in sys.argv else list(DINGE)
    if "--schau" in sys.argv:
        import schau
        from PIL import Image
        bilder = []
        for n in nur:
            m = zusammen(DINGE[n]())
            print(n, len(m.elemente), "Quader", m.textur.size, flush=True)
            gross = n == "guardian"
            for d in ((205, 150, 20) if gross else (205,)):
                bilder.append(schau.zeige(m.elemente, m.textur, groesse=(620, 940) if gross else (460, 460), drehung=d, neigung=12 if gross else 26, mass=17.5 if gross else 20,
                                          mitte=(8, 8, 8) if gross else (8, 6, 8), grund=(122, 150, 176)))
        b = Image.new("RGB", (sum(x.width + 4 for x in bilder), max(x.height for x in bilder)))
        x = 0
        for i in bilder:
            b.paste(i, (x, 0)); x += i.width + 4
        b.save(sys.argv[sys.argv.index("--schau") + 1])
        return
    for n in nur:
        schreibe(n, zusammen(DINGE[n]()))
    zeichnungen()


if __name__ == "__main__":
    main()
