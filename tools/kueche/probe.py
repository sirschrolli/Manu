"""probe.py AUS.png – acht Gerichte als Kostprobe für den neuen Stil."""
from __future__ import annotations

import math
import random
import sys

import numpy as np
from PIL import Image

import bild
from form import *  # noqa: F401,F403
from geschirr import *  # noqa: F401,F403
from szene import Szene, stoff
from zutaten import *  # noqa: F401,F403


def gulasch() -> Szene:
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


def brathaehnchen() -> Szene:
    sz, rng = Szene(), random.Random(2)
    y = platte(sz)
    salatblatt(sz, (5.6, y + 0.35, 9.4), 3.3, saat=1.0)
    salatblatt(sz, (10.8, y + 0.35, 7.4), 3.0, saat=2.0)
    haehnchen(sz, (8.2, y + 0.1, 7.6), g=0.9)
    for x, z in ((3.4, 10.9), (5.6, 11.7), (8.0, 11.9), (10.4, 11.6), (12.8, 10.6)):
        sz(huckelig(ei((x, y + 0.75, z), (1.15, 0.85, 0.95)), 0.12, 0.9, 2), KARTOFFEL.mit(muster=lambda p, n: (rauschen(p, 0.9, 3) - 0.6) * 3.2))
    zitronenscheibe(sz, (13.3, y + 1.35, 8.2), 1.35, x=62, y=-58)
    return sz


def sushi() -> Szene:
    sz = Szene()
    rot = stoff("#b02a2a", dunkel=0.15, glanz=0.6, kuehl=350)
    y = brett(sz, 7.2, 5.0, 0.8, LACK.mit(korn=0.2, flecken=((lambda p, n: (np.maximum(np.abs(p[..., 0] - 8) - 6.6, np.abs(p[..., 2] - 8) - 4.4) > 0), rot),)), rund=0.35)
    for x in (4.0, 12.0):
        sz(kasten((x, -0.1, 8), (0.6, 0.5, 4.4), 0.1), LACK)
    # Nigiri: Reis mit Lachs, Thunfisch, Garnele
    for i, (x, z, belag) in enumerate(((3.4, 6.0, LACHS), (6.5, 5.6, THUN), (9.6, 5.3, LACHS))):
        sz(gedreht(weich(0.4, kasten((x, y + 0.75, z), (1.05, 0.72, 1.95), 0.6)), (x, y, z), y=14), REIS)
        fett = belag.mit(muster=lambda p, n, x0=x, z0=z: np.where(np.sin((p[..., 2] - z0 + (p[..., 0] - x0) * 0.8) * 3.6) > 0.72, 2.2, 0.0))
        sz(gedreht(weich(0.3, ei((x, y + 1.62, z), (1.25, 0.5, 2.3)), kasten((x, y + 1.35, z), (1.2, 0.28, 2.1), 0.25)), (x, y, z), y=14), fett)
    # Maki
    for i, (x, z) in enumerate(((4.0, 10.6), (7.0, 11.0), (10.0, 10.6), (12.7, 8.6))):
        fuell = (LACHS, GURKE, LACHS, THUN)[i]
        sz(walze((x, y + 0.95, z), 1.45, 0.95, 0.12), NORI)
        sz(huckelig(walze((x, y + 1.0, z), 1.18, 1.02, 0.05), 0.08, 0.5), REIS, kontur=False)
        sz(kasten((x, y + 1.1, z), (0.5, 1.02, 0.5), 0.12), fuell, wichtig=1.5, kontur=False)
    # Ingwer und Wasabi
    for i in range(3):
        scheibe(sz, (13.2 + i * 0.15, y + 0.35 + i * 0.3, 5.0 + i * 0.35), 1.05, 0.28, stoff("#f2b0b0", dunkel=0.4, hell=1.0, kuehl=340), x=8 * i, z=-6)
    sz(huckelig(ei((13.0, y + 0.45, 11.6), (0.85, 0.7, 0.85)), 0.15, 0.6), stoff("#9cc45c", dunkel=0.3, hell=0.98, kuehl=150))
    return sz


def torte() -> Szene:
    sz = Szene()
    y = tortenplatte(sz)
    m = (8, y, 8)
    r, h = 5.4, 5.0
    # innen: Boden, Sahne, Kirschen, Boden, Sahne, Boden; das fehlende Stück zeigt die Schichten
    def lagen(p, n):
        t = p[..., 1] - y
        return (np.abs(t - 1.55) < 0.5) | (np.abs(t - 3.35) < 0.45)
    stueck = schnitt(halbraum((8, y, 8), (-0.88, 0, -0.18)), halbraum((8, y, 8), (0.42, 0, -0.9)))
    innen = SCHOKO_TEIG.mit(flecken=((lagen, SAHNE),))
    sz(ohne(walze((8, y + h / 2, 8), r - 0.35, h / 2 - 0.2, 0.1), dicker(stueck, -0.02)), innen)
    raspel = SAHNE.mit(flecken=((lambda p, n: (np.hypot(p[..., 0] - 8, p[..., 2] - 8) > r - 0.3) & (p[..., 1] < y + 3.4) & (rauschen(p, 0.62, 21) > 0.5 + (p[..., 1] - y) * 0.03), SCHOKO),
                                (lambda p, n: (np.hypot(p[..., 0] - 8, p[..., 2] - 8) < 2.6) & (n[..., 1] > 0.5) & (rauschen(p, 0.6, 33) > 0.42), SCHOKO)))
    sz(ohne(walze((8, y + h / 2, 8), r, h / 2, 0.45), stueck, walze((8, y + h / 2 - 0.35, 8), r - 0.4, h / 2 - 0.1)), raspel)
    for i in range(3):
        a = math.radians(66 + i * 9)
        kirsche(sz, (8 + math.cos(a) * (2.0 + i * 1.3), y + 1.6, 8 + math.sin(a) * (2.0 + i * 1.3)), 0.55, stiel=False)
    for i in range(8):
        a = math.radians(i * 45 + 22)
        x, z = 8 + math.cos(a) * 4.1, 8 + math.sin(a) * 4.1
        if float(stueck(np.array([[x, y + h, z]], np.float32))[0]) < 0.9:
            continue
        rosette(sz, (x, y + h - 0.15, z), 1.12, 1.25)
        kirsche(sz, (x, y + h + 1.35, z), 0.72, stiel=False)
    return sz


def pizza() -> Szene:
    sz, rng = Szene(), random.Random(8)
    y = rundbrett(sz, 7.3, 0.8, HOLZ, griff=False)
    r = 6.4
    belag = KAESE_HELL.mit(flecken=((lambda p, n: rauschen(p, 1.5, 12) > 0.6, TOMATENSOSSE), (lambda p, n: rauschen(p, 0.9, 40) > 0.8, KAESE.mit(hell=-2.0))))
    sz(walze((8, y + 0.4, 8), r - 0.3, 0.45, 0.2), KRUSTE)
    sz(huckelig(walze((8, y + 0.62, 8), r - 1.0, 0.45, 0.2), 0.12, 1.2, 3), belag, kontur=False)
    sz(huckelig(ring((8, y + 0.7, 8), r - 0.6, 0.72, 0.85), 0.2, 1.3, 6), KRUSTE.mit(muster=lambda p, n: (rauschen(p, 1.0, 9) - 0.5) * 4.0 + np.clip(n[..., 1], 0, 1) * 0.6))
    salami = stoff("#b5342c", dunkel=0.17, hell=0.9, glanz=0.45, kuehl=0)
    fett = salami.mit(hell=3.2)
    for x, z in ((5.2, 6.6), (8.6, 4.9), (11.2, 7.4), (9.6, 10.9), (5.4, 10.4), (8.0, 8.0)):
        scheibe(sz, (x, y + 1.25, z), 1.55, 0.4, salami.mit(flecken=((lambda p, n, a=x: (rauschen(p, 0.5, int(a * 9)) > 0.74), fett),), muster=lambda p, n, a=x, b=z: -np.where(np.hypot(p[..., 0] - a, p[..., 2] - b) > 1.2, 1.8, 0.0)))
    for x, z, d in ((6.9, 6.0, 30), (10.7, 9.3, 160), (6.7, 11.0, 80)):
        blatt(sz, (x, y + 1.7, z), 2.5, 1.6, dreh=d, neig=8)
    return sz


def spaghetti() -> Szene:
    sz, rng = Szene(), random.Random(3)
    y = teller(sz, 7.0, 0.7)
    nudelnest(sz, (8, y, 8), 5.1, 2.6)
    sosse = TOMATENSOSSE
    sz(huckelig(weich(0.8, ei((8, y + 2.7, 7.6), (2.9, 1.0, 2.5)), ei((6.0, y + 2.2, 8.9), (1.2, 0.6, 1.3)), ei((10.2, y + 2.1, 8.8), (1.2, 0.6, 1.2))), 0.26, 0.9, 4), sosse)
    for x, z in verteilt(rng, 8, 2.4, 1.1, (8, 7.6)):
        sz(huckelig(kugel((x, y + 3.25 - math.hypot(x - 8, z - 8.2) * 0.22, z), 0.55), 0.15, 0.5), FLEISCH, wichtig=1.2)
    kraeuter(sz, verteilt(rng, 7, 3.0, 1.0, (8, 8.4)), y + 3.35, SAHNE, 0.36, wichtig=2.0)
    blatt(sz, (7.2, y + 3.95, 7.7), 2.5, 1.5, dreh=20, neig=14)
    blatt(sz, (9.2, y + 3.9, 8.1), 2.2, 1.35, dreh=150, neig=14)
    return sz


def eisbecher() -> Szene:
    sz = Szene()
    prof = [(0, 0), (2.7, 0), (2.7, 0.4), (0.9, 1.0), (0.6, 2.0), (1.0, 2.8), (3.4, 4.2), (4.3, 6.6), (3.9, 6.7), (3.0, 4.6), (0, 3.6)]
    sz(drehkoerper((8, 0, 8), prof, 0.08), GLAS)
    sz(drehkoerper((8, 0, 8), [(0, 3.5), (2.9, 4.6), (3.75, 6.2), (0, 6.2)], 0), ERDBEEREIS.mit(hell=-0.6))
    kugeleis(sz, (5.7, 7.5, 8.6), 2.25, VANILLE)
    kugeleis(sz, (10.3, 7.5, 8.6), 2.25, ERDBEEREIS)
    kugeleis(sz, (8.0, 9.1, 6.9), 2.35, SCHOKOEIS)
    sz(huckelig(weich(0.6, ei((8.0, 10.9, 7.0), (1.8, 0.75, 1.7)), kapsel((9.0, 10.6, 8.2), (9.4, 9.4, 9.0), 0.4), kapsel((7.0, 10.6, 8.4), (6.8, 9.7, 9.0), 0.38)), 0.08, 0.8), SCHOKO)
    rosette(sz, (8.0, 11.3, 7.0), 1.25, 1.5)
    kirsche(sz, (8.0, 13.1, 7.0), 0.8)
    gitter = WAFFEL.mit(muster=lambda p, n: np.where((np.abs(np.sin(p[..., 1] * 2.6 + p[..., 0] * 1.5)) < 0.3) | (np.abs(np.sin(p[..., 1] * 2.6 - p[..., 0] * 1.5)) < 0.3), -1.8, 0.4))
    sz(gedreht(kasten((12.0, 11.2, 6.6), (0.5, 3.6, 0.5), 0.12), (12.0, 11.2, 6.6), z=-22), gitter)
    blatt(sz, (5.3, 9.8, 9.0), 1.9, 1.15, dreh=30, neig=30)
    return sz


def burger() -> Szene:
    sz, rng = Szene(), random.Random(6)
    y = rundbrett(sz, 7.0, 0.9, HOLZ)
    m = (8, y, 8)
    broetchen = stoff("#d08a3c", dunkel=0.22, hell=0.97, glanz=0.45, korn=0.4, zelle=1.6, kuehl=15)
    sz(walze((8, y + 0.75, 8), 4.6, 0.75, 0.5), broetchen.mit(flecken=((lambda p, n: p[..., 1] > y + 1.15, KRUME),)))
    salatblatt(sz, (8, y + 1.75, 8), 5.4, 0.4, wellen=9, hoch=0.45)
    fl = FLEISCH.mit(korn=1.4, zelle=0.75)
    sz(huckelig(walze((8, y + 2.75, 8), 4.75, 0.8, 0.45), 0.22, 0.9, 3), fl)
    kaese = KAESE
    sz(gedreht(kasten((8, y + 3.7, 8), (4.15, 0.22, 4.15), 0.1), (8, y, 8), y=45), kaese)
    for a in (45, 135, 225, 315):
        w = math.radians(a)
        c, s_ = math.cos(w), math.sin(w)
        sz(vieleck((8 + c * 0, y + 3.2, 8 + s_ * 0), [(c * 4.4 - s_ * 1.5, s_ * 4.4 + c * 1.5), (c * 4.4 + s_ * 1.5, s_ * 4.4 - c * 1.5), (c * 5.4, s_ * 5.4)], 0.55, 0.1), kaese)
    tomatenscheibe(sz, (6.3, y + 4.25, 9.3), 2.2, 0.55, x=4)
    tomatenscheibe(sz, (10.0, y + 4.25, 8.7), 2.2, 0.55, x=3)
    zwiebelring(sz, (8, y + 4.55, 10.4), 1.6, 0.26, x=4)
    deckel = drehkoerper((8, y + 4.75, 8), [(0, 0), (4.4, 0), (4.85, 0.55), (4.5, 1.8), (3.2, 2.9), (1.6, 3.4), (0, 3.5)], 0.25)
    sz(deckel, broetchen)
    for x, z in verteilt(rng, 22, 4.0, 1.15):
        d = math.hypot(x - 8, z - 8)
        yy = y + 4.75 + 3.72 - (d / 4.7) ** 2 * 2.35
        sz(gedreht(ei((x, yy, z), (0.42, 0.24, 0.28)), (x, yy, z), y=rng.random() * 180), SESAM, wichtig=2.0, kontur=False)
    return sz


GERICHTE = {"goulash": gulasch, "roast_chicken": brathaehnchen, "sushi_platter": sushi, "black_forest_cake": torte, "pizza": pizza, "spaghetti": spaghetti,
            "ice_cream_sundae": eisbecher, "burger": burger}

if __name__ == "__main__":
    import time
    wer = [w for w in sys.argv[2:]] or list(GERICHTE)
    f = 9
    m = Image.new("RGB", (len(wer) * (32 * f + 8) + 8 if len(wer) < 5 else 4 * (32 * f + 8) + 8, ((len(wer) + 3) // 4) * (32 * f + 8) + 8), (139, 139, 139))
    for i, w in enumerate(wer):
        t = time.time()
        b = bild.zeichne(GERICHTE[w]())
        print(w, round(time.time() - t, 1), "s", flush=True)
        b.save(f"/tmp/vs/essen/{w}.png")
        g = b.resize((32 * f, 32 * f), Image.NEAREST)
        m.paste(g, (8 + (i % 4) * (32 * f + 8), 8 + (i // 4) * (32 * f + 8)), g)
    m.save(sys.argv[1])
