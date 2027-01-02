"""
Iridias erste Gestalten: die Riesenraupe („die Gefräßige“) und die Puppe in ihrem Seidengespinst. Stoffe, Augen und Goldlinien sind dieselben wie am Falter (iridia.py), damit man sieht: Es ist
dreimal dasselbe Wesen.

Raupe: Kopf bei +z, zwölf Blöcke lang, zwölf Glieder (k0 … k10 und der Kopf); vorn drei Paar Krallenbeine, hinten fünf Paar Stummelfüße. Auf den geschwollenen Schultern sitzen zwei große
falsche Raubtieraugen; im Nacken stülpt sie eine glühende Gabel aus.
Puppe: hängt kopfüber, der Ursprung liegt am Boden unter ihr, der Faden oben.
"""
from __future__ import annotations

import math
import random
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from formen import ei, gedreht, kapsel, kugel, ohne, rau, rauschen, schnitt, stoff, strang, vereint, weich, wo  # noqa: E402,F401
from gestalt import Wesen  # noqa: E402
from iridia import (GLAS_R, GLAS_T, GOLD, GOLDFELL, IRIS, KLAUE, KLAUENSPITZE, MASKE, PANZER, RUBIN, SAMT, SEITEN, buschel, mandelauge)  # noqa: E402

GRUEN = stoff("#7ed321", dunkel=0.20, hell=0.98, korn=0.5, zelle=1.6, glanz=0.35, kuehl=190)
GRUEN_TIEF = stoff("#1fa37a", dunkel=0.18, hell=0.95, korn=0.5, zelle=1.6, glanz=0.35, kuehl=240)
BAUCH = stoff("#d6f29a", dunkel=0.34, hell=1.0, korn=0.4, zelle=1.6, eigen=0.45)
ORANGE = stoff("#ff9422", dunkel=0.32, hell=1.0, glanz=0.6, eigen=0.35)
GABEL = stoff("#ff5a1e", dunkel=0.35, hell=1.0, glanz=0.6, eigen=0.5, schein=(255, 110, 40, 0.55))
GABEL_SPITZE = stoff("#ffd24a", dunkel=0.5, hell=1.0, eigen=0.9, schein=(255, 214, 90, 0.9))

GLIEDER = 11
TEILUNG = 15.0
ZV = 66.0                                            # Mitte des ersten Gliedes
HALB = (18.5, 22.5, 22.5, 20.5, 20.0, 19.5, 19.0, 18.5, 17.5, 15.5, 12.0)


def mitte(i: int):
    return 6.0 + HALB[i] * 0.94, ZV - TEILUNG * i


def raupe() -> Wesen:
    rng = random.Random(11)
    w = Wesen("iridia_raupe", weit=110, verborgen=[], einzeln=[], spinne={}, fein=1.0, feiner={"kopf": 2, "kiefer_l": 2, "kiefer_r": 2}, hoch=50.0, hohl=4)
    wurzel = 5
    reihe = [wurzel] + list(range(wurzel - 1, -1, -1)) + list(range(wurzel + 1, GLIEDER))
    glied = {}
    for i in reihe:
        y, z = mitte(i)
        if i == wurzel:
            eltern, um = None, (0, y, z)
        elif i < wurzel:
            eltern, um = f"k{i + 1}", (0, y - 2.0, z - TEILUNG / 2)
        else:
            eltern, um = f"k{i - 1}", (0, y - 2.0, z + TEILUNG / 2)
        k = glied[i] = w.k(f"k{i}", eltern, um)
        r = HALB[i]
        k.raum_hinweis = ((-r - 14, -1, z - TEILUNG - 6), (r + 14, y + r + 18, z + TEILUNG + 6))
        # das Band: samtschwarz, mit Goldrand; darin leuchtende Flecken
        winkel = lambda p, y=y: np.degrees(np.abs(np.arctan2(p[..., 0], p[..., 1] - y)))  # noqa: E731  (0 oben, 180 unten)
        welle = lambda p, winkel=winkel: 2.9 + 1.0 * np.cos(np.radians(winkel(p) * 8))  # noqa: E731
        band = lambda p, n, z=z, welle=welle, winkel=winkel: (np.abs(p[..., 2] - z - 2.4) < welle(p)) & (winkel(p) < 126)  # noqa: E731
        saum = lambda p, n, z=z, welle=welle, winkel=winkel: (p[..., 2] < z + 2.4) & (z + 2.4 - p[..., 2] < welle(p) + 1.1) & (winkel(p) < 128)  # noqa: E731
        tupf = lambda p, n, z=z, winkel=winkel: (np.hypot((winkel(p) % 45 - 22.5) * 0.33, p[..., 2] - z - 2.4) < 2.7) & (winkel(p) < 126)  # noqa: E731
        bauch = lambda p, n, winkel=winkel: winkel(p) > 150 - 3.0 * np.cos((p[..., 2] - z) * 0.42)  # noqa: E731
        naht = lambda p, n, z=z, winkel=winkel: (np.abs(np.abs(p[..., 2] - z) - TEILUNG * 0.5) < 1.1) & (winkel(p) > 146)  # noqa: E731
        kiel = lambda p, n, winkel=winkel: (winkel(p) > 141) & (winkel(p) < 153)  # noqa: E731
        tief = lambda p, n, winkel=winkel, i=i: winkel(p) + 26 * (rauschen(p, 5.0, 3) - 0.5) > 92  # noqa: E731
        form = weich(3.0, ei((0, y, z), (r * 1.03, r * 0.96, TEILUNG * 0.80)), ei((0, y - 0.5, z), (r * 0.90, r * 0.84, TEILUNG * 1.0)))
        k(rau(form, 0.35, (2, 2, 2), 30 + i), GRUEN.mit(flecken=(wo(tupf, ORANGE), wo(band, SAMT), wo(saum, GOLD), wo(naht, GRUEN_TIEF), wo(bauch, BAUCH), wo(kiel, SAMT), wo(tief, GRUEN_TIEF))))
        # Glasperlen in goldener Fassung, jede mit ein paar Stacheln
        for v, _ in SEITEN:
            for a, gross, perle in ((24, 1.05, GLAS_T), (82, 0.92, GLAS_R)):
                if i in (1, 2) and a < 70:
                    continue                                                                       # dort sitzen die falschen Augen
                ca, sa = math.cos(math.radians(a)), math.sin(math.radians(a))
                n_ = np.array([v * sa, ca, -0.10])
                o = np.array([v * sa * r * 1.0, y + ca * r * 0.94, z - 4.6])
                k(ei(tuple(o), (4.1 * gross, 4.1 * gross, 3.6 * gross)), GOLD, wichtig=1.5)
                k(ei(tuple(o + n_ * 2.2 * gross), (3.3 * gross,) * 3), perle, wichtig=3)
                if a < 70:                                                                         # ein langer Dorn aus jeder Perle auf dem Rücken, nach hinten geneigt
                    d = np.array([v * 0.42, 1.0, -0.62])
                    buschel(k, o + n_ * 3.6, d, (15.0 if i % 2 else 11.5) * (1.0 if i < 9 else 0.7), 1.25, PANZER, KLAUENSPITZE)
    # die falschen Augen auf den Schultern
    y1, z1 = mitte(1)
    for v, _ in SEITEN:
        mandelauge(glied[1], (v * 12.6, y1 + 14.2, z1 + 1.5), (10.2, 7.4, 4.6), (v * 0.52, 0.56, 0.64), v * 24, wichtig=5)
        pts = [(v * 3.0, y1 + 18.5, z1 + 9.5), (v * 10.0, y1 + 22.2, z1 + 5.0), (v * 18.5, y1 + 20.0, z1 - 2.0), (v * 24.5, y1 + 17.0, z1 - 8.0)]
        glied[1](strang(pts, 2.3, 0.7), PANZER, wichtig=3)
        glied[1](strang([(a, b + 1.5, c + 0.8) for a, b, c in pts[:3]], 0.8, 0.6), GOLD, wichtig=5)
    # ---- Kopf: breit wie die Haube einer Kobra, dieselbe Maske wie am Falter
    ky, kz = mitte(0)[0] + 0.5, ZV + 19.0
    kopf = w.k("kopf", "k0", (0, ky, ZV + 9.0))
    kopf.raum_hinweis = ((-26, ky - 20, ZV + 2), (26, ky + 32, kz + 20))
    linie = lambda p, n: (np.abs(np.abs(p[..., 0]) - (1.9 + 0.34 * np.abs(ky + 8 - p[..., 1]))) < 0.55) & (n[..., 2] > 0.05) & (p[..., 1] > ky - 12) & (p[..., 1] < ky + 8)  # noqa: E731
    strich = lambda p, n: (np.abs(p[..., 0]) < 0.75) & (n[..., 2] > 0.05) & (p[..., 1] < ky + 6) & (p[..., 1] > ky - 10)  # noqa: E731
    vorne = lambda p, n: p[..., 2] > kz + 2.0  # noqa: E731
    kopf(rau(weich(3.0, ei((0, ky + 2.0, kz - 1.0), (14.0, 11.6, 11.0)), ei((8.6, ky - 2.0, kz + 1.5), (7.6, 7.4, 8.0)), ei((-8.6, ky - 2.0, kz + 1.5), (7.6, 7.4, 8.0)),
                   kapsel((0, ky - 1.0, kz + 5.5), (0, ky - 8.5, kz + 8.5), 7.0, 4.4)), 0.25, (1.5, 1.5, 1.5), 4),
         SAMT.mit(flecken=(wo(strich, GLAS_T), wo(linie, GOLD), wo(vorne, MASKE))))
    for v, n in SEITEN:
        mandelauge(kopf, (v * 8.4, ky + 2.6, kz + 8.2), (7.6, 4.5, 3.8), (v * 0.50, -0.04, 0.86), v * 29)
        pts = [(v * 1.0, ky + 2.0, kz + 13.8), (v * 7.6, ky + 8.2, kz + 12.2), (v * 14.6, ky + 12.6, kz + 5.8), (v * 19.4, ky + 18.5, kz - 1.5), (v * 20.6, ky + 26.0, kz - 7.5)]
        kopf(strang(pts, 2.3, 0.5), PANZER, wichtig=2.5)
        kopf(strang([(a + v * 0.2, b + 1.5, c + 0.8) for a, b, c in pts[:4]], 0.75, 0.45), GOLD, wichtig=5)
        for j, (a, b, c) in enumerate(((14.2, -1.6, 5.6), (15.4, -4.6, 2.8), (14.4, -7.2, 0.2))):    # kleine Punktaugen
            kopf(kugel((v * a, ky + b, kz + c), 1.35), IRIS, wichtig=4)
        # Taster
        kopf(strang([(v * 3.0, ky - 11.0, kz + 10.5), (v * 4.6, ky - 14.0, kz + 12.5), (v * 3.8, ky - 16.0, kz + 13.5)], 1.2, 0.5), GOLDFELL, wichtig=1.5)
        # Zangen: große, gezähnte Sicheln, die sich vor dem Maul kreuzen
        um = (v * 9.0, ky - 7.5, kz + 7.0)
        kf = w.k("kiefer_" + n, "kopf", um)
        kf.raum_hinweis = ((min(-v * 4, v * 22), ky - 26, kz + 1), (max(-v * 4, v * 22), ky + 1, kz + 32))
        bogen_ = [um, (v * 15.0, ky - 9.6, kz + 12.5), (v * 14.6, ky - 12.6, kz + 19.8), (v * 8.6, ky - 15.4, kz + 24.6), (v * 1.6, ky - 16.6, kz + 26.0)]
        kf(strang(bogen_, 3.6, 0.45), KLAUE.mit(flecken=(wo(lambda p, n_: p[..., 2] < kz + 11.5, PANZER), wo(lambda p, n_: (np.abs(p[..., 0]) < 5.6) & (p[..., 2] > kz + 21), KLAUENSPITZE))), wichtig=2)
        kf(strang([(v * 12.6, ky - 5.6, kz + 9.6), (v * 16.4, ky - 7.4, kz + 13.0), (v * 17.0, ky - 9.6, kz + 17.6)], 0.9, 0.5), GOLD, wichtig=3)
        for a, b, l_ in (((12.8, -11.0, 15.0), (7.4, -10.6, 15.4), 1.5), ((12.6, -12.6, 18.6), (6.8, -12.2, 18.8), 1.45), ((10.4, -14.2, 22.0), (5.2, -13.4, 21.4), 1.25), ((6.6, -15.6, 24.6), (3.0, -14.2, 23.0), 1.0)):
            kf(kapsel((v * a[0], ky + a[1], kz + a[2]), (v * b[0], ky + b[1], kz + b[2]), l_, 0.25), KLAUE, wichtig=3)
    for i in range(-2, 3):                                                                       # die kleine Krone
        a = i * 0.36
        fx, fy = math.sin(a), math.cos(a)
        o = np.array([fx * 10.5, ky + 2.5 + fy * 10.0, kz + 2.0])
        l_ = 15.0 - abs(i) * 2.4
        pts = [o, o + np.array([fx * l_ * 0.5, fy * l_ * 0.6, -1.0]), o + np.array([fx * l_ * 0.8, fy * l_ * 1.0, -6.0])]
        sp = np.array(pts[-1], np.float32)
        kopf(strang([tuple(q) for q in pts], 1.6, 0.35), GOLD.mit(flecken=(wo(lambda p, n_, sp=sp: np.linalg.norm(p - sp, axis=-1) < 4.6, KLAUENSPITZE),)), wichtig=2.5)
    st_ = (0.0, ky + 9.4, kz + 9.2)
    kopf(gedreht(ei(st_, (3.2, 4.6, 2.2)), st_, x=-35), GOLD, wichtig=3)
    kopf(gedreht(ei((0.0, ky + 9.8, kz + 10.1), (2.1, 3.4, 2.1)), st_, x=-35), RUBIN, wichtig=6)
    # ---- die Gabel im Nacken
    y0, z0 = mitte(0)
    for v, n in SEITEN:
        um = (v * 3.0, y0 + 16.0, z0 + 2.0)
        g = w.k("gabel_" + n, "k0", um)
        g.raum_hinweis = ((min(-v * 2, v * 32), y0 + 8, z0 - 8), (max(-v * 2, v * 32), y0 + 58, z0 + 26))
        weg = [um, (v * 6.0, y0 + 27.0, z0 + 6.0), (v * 12.0, y0 + 38.0, z0 + 11.0), (v * 20.0, y0 + 46.0, z0 + 12.0), (v * 27.0, y0 + 49.0, z0 + 9.0)]
        sp = np.array(weg[-1], np.float32)
        g(strang(weg, 3.4, 1.2), GABEL.mit(flecken=(wo(lambda p, n_, sp=sp: np.linalg.norm(p - sp, axis=-1) < 10.5, GABEL_SPITZE), wo(lambda p, n_: (p[..., 1] % 5.0) < 1.2, ORANGE))), wichtig=2)
    # ---- Füße
    for i in range(3):                                                                           # Krallenbeine
        y, z = mitte(i)
        r = HALB[i]
        for v, n in SEITEN:
            a = (v * r * 0.52, y - r * 0.70, z + 2.0)
            b = (v * (r * 0.52 + 8.5), y - r * 0.70 - 2.5, z + 8.0)
            c = (v * (r * 0.52 + 8.0), y - r * 0.70 - 9.5, z + 14.0)
            e = (v * (r * 0.52 + 1.5), y - r * 0.70 - 13.5, z + 18.5)
            k = w.k(f"b{i}_{n}", f"k{i}", a)
            k.raum_hinweis = ((min(0, v * (r + 12)), -6, z - 6), (max(0, v * (r + 12)), y, z + 26))
            k(weich(1.0, kapsel(a, b, 3.3, 2.3)), PANZER)
            sp = np.array(e, np.float32)
            k(strang([b, c, e], 2.0, 0.35), PANZER.mit(flecken=(wo(lambda p, n_, sp=sp: np.linalg.norm(p - sp, axis=-1) < 3.2, KLAUENSPITZE), wo(lambda p, n_, sp=sp: np.linalg.norm(p - sp, axis=-1) < 8.5, KLAUE))), wichtig=2)
            k(kugel(b, 2.6), GOLD, wichtig=2)
    for i in (4, 5, 6, 7, 10):                                                                   # Stummelfüße mit goldenen Häkchen
        y, z = mitte(i)
        r = HALB[i]
        for v, n in SEITEN:
            a = (v * r * 0.56, y - r * 0.66, z)
            e = (v * r * 0.66, 2.6, z - (4.0 if i == 10 else 0.0))
            k = w.k(f"f{i}_{n}", f"k{i}", a)
            k.raum_hinweis = ((min(0, v * (r + 9)), -2, z - 15), (max(0, v * (r + 9)), y, z + 13))
            k(weich(1.5, kapsel(a, e, 6.0, 4.6), ei((e[0], 2.4, e[2]), (6.0, 2.6, 6.0))), GRUEN_TIEF.mit(flecken=(wo(lambda p, n_: p[..., 1] < 3.2, PANZER), wo(lambda p, n_: np.abs(p[..., 1] - 7.0) < 1.0, GOLD))))
            for s in range(5):
                q = -60 + 30 * s
                c_, s_ = math.cos(math.radians(q)), math.sin(math.radians(q))
                k(kapsel((e[0] + v * c_ * 5.0, 2.6, e[2] + s_ * 5.0), (e[0] + v * c_ * 7.4, 0.4, e[2] + s_ * 7.4), 0.8, 0.25), KLAUE, wichtig=3)
    return w


# ---------------------------------------------------------------------------------------------
# Die Puppe
# ---------------------------------------------------------------------------------------------

JADE = stoff("#4fd99a", dunkel=0.18, hell=1.0, glanz=0.95, kuehl=220)
JADE_HELL = stoff("#b9f7b4", dunkel=0.30, hell=1.0, glanz=0.95, kuehl=200)
JADE_TIEF = stoff("#1a8f86", dunkel=0.14, hell=0.98, glanz=0.95, kuehl=250)
SEIDE = stoff("#f6f8ff", dunkel=0.55, hell=1.0, korn=0.4, zelle=1.0, kuehl=270, eigen=0.45)
GLUT_PERLE = stoff("#ffe79a", dunkel=0.6, hell=1.0, glanz=0.9, eigen=0.8, schein=(255, 226, 140, 0.8))
DURCH = [stoff(f, dunkel=0.24, hell=1.0, glanz=0.95, eigen=0.50, schein=(*(int(f[i:i + 2], 16) for i in (1, 3, 5)), 0.42))
         for f in ("#6a3cf0", "#3f5cf6", "#2290f6", "#14c0e6", "#20dcc0", "#62e886", "#c4ee5c", "#ffcf3e", "#ff8a30", "#ff4a5c", "#f43aa4", "#b43cf0")]


SEKTOREN = 10
RINGE = (101.0, 84.0, 66.0, 49.0, 33.0)


def _scheibe(p):
    """Welche Glasscheibe der Hülle hier sitzt: (Nummer des Glastons, Abstand zum Blei in Bildpunkten)."""
    a = np.arctan2(p[..., 0], p[..., 2]) / (2 * math.pi) * SEKTOREN + 0.5
    y = p[..., 1]
    r = np.maximum(np.hypot(p[..., 0], p[..., 2]), 1.0)
    a = a + 0.10 * np.sin(y * 0.10)                                                              # die Rippen schwingen leicht
    sek = np.floor(a).astype(int)
    f = a - sek
    blei = np.minimum(f, 1 - f) * 2 * math.pi * r / SEKTOREN
    ring = np.zeros(y.shape, int)
    for i, h in enumerate(RINGE):
        v = h + 3.4 * ((sek % SEKTOREN) % 2 - 0.5) * (1 if i % 2 else -1) + 2.6 * np.sin(np.pi * f) * (1 if i % 2 else -1)
        ring += y < v
        blei = np.minimum(blei, np.abs(y - v))
    wurf = np.sin((sek % SEKTOREN) * 12.9898 + ring * 78.233) * 43758.5453
    wurf = wurf - np.floor(wurf)
    return np.clip(np.rint(ring * 1.75 + 0.3 + (wurf - 0.5) * 2.6), 0, len(DURCH) - 1).astype(int), blei


def puppe(fadenlang: float = 46.0) -> Wesen:
    """Hängt kopfüber: oben der Faden, unten die Spitze. Mitte bei y = 62, fünfeinhalb Blöcke hoch."""
    rng = random.Random(3)
    w = Wesen("iridia_puppe", weit=70, verborgen=[], einzeln=[], spinne={}, fein=1.0, feiner={"auge": 2, "gespinst": 2, "faden": 2}, hoch=120.0)
    o = 112.0                                                                                    # hier hängt sie am Faden
    fl = fadenlang
    faden = w.k("faden", None, (0, o + fl, 0))
    faden.raum_hinweis = ((-16, o - 2, -16), (16, o + fl + 4, 16))
    for s in range(3):
        faden(strang([(1.1 * math.cos(t * 1.1 + s * 2.1), o + 2 + t * 4.0, 1.1 * math.sin(t * 1.1 + s * 2.1)) for t in range(int(fl / 4) + 1)], 0.75, 0.75), SEIDE, wichtig=2)
    for s in range(11):                                                                          # der Seidenknopf fasert oben aus
        a = s * 2 * math.pi / 11
        faden(strang([(0, o + fl - 8, 0), (math.cos(a) * 4, o + fl - 3, math.sin(a) * 4), (math.cos(a) * rng.uniform(9, 14), o + fl + 1 + rng.uniform(-1, 2), math.sin(a) * rng.uniform(9, 14))], 0.7, 0.4), SEIDE)
    leib = w.k("puppe", "faden", (0, o, 0))
    leib.raum_hinweis = ((-34, 8, -34), (34, o + 8, 34))
    flecke = (wo(lambda p, n: _scheibe(p)[1] < 0.85, PANZER), *(wo((lambda k: lambda p, n: _scheibe(p)[0] == k)(k), DURCH[k]) for k in range(len(DURCH))))
    form = weich(5.0, ei((0, 86, 0), (20.5, 19.0, 19.0)), ei((0, 66, 1.0), (19.5, 24.0, 18.0)), ei((0, 44, 1.5), (13.5, 22.0, 13.0)), kapsel((0, 30, 2.0), (0, 15, 3.0), 8.0, 3.0), kapsel((0, o - 2, 0), (0, 100, 0), 3.4, 7.0))
    leib(form, JADE.mit(flecken=flecke))
    for s in range(20):                                                                          # ein Kranz aus Goldtropfen, wie an der Puppe des Monarchfalters
        a = s * 2 * math.pi / 20
        y, r = 95.0 + 1.5 * math.cos(a * 2), 19.6
        leib(ei((math.sin(a) * r, y, math.cos(a) * r * 0.93), (2.1, 2.7, 2.1)), GOLD, wichtig=4)
        leib(kugel((math.sin(a) * (r + 1.3), y + 0.4, math.cos(a) * (r + 1.3) * 0.93), 1.3), GLUT_PERLE, wichtig=6)
    for v in (1, -1):                                                                            # goldene Dornen: Schultern und Spitze
        for y, r, l_ in ((74, 19.5, 6.0), (30, 8.5, 5.0)):
            leib(strang([(v * r * 0.9, y, 4), (v * (r + l_ * 0.6), y - 1.5, 5), (v * (r + l_), y - 5.5, 5)], 1.8, 0.4), GOLD, wichtig=2)
    for s in range(5):
        a = s * 2 * math.pi / 5 + 0.3
        leib(strang([(math.cos(a) * 2.0, 15, 3 + math.sin(a) * 2.0), (math.cos(a) * 4.6, 10.5, 3 + math.sin(a) * 4.6), (math.cos(a) * 3.4, 6.0, 3 + math.sin(a) * 3.4)], 1.0, 0.25), GOLD, wichtig=2)
    # das Auge, das durch die Hülle sieht
    lid = w.k("auge", "puppe", (0, 62, 19))
    lid.raum_hinweis = ((-18, 46, 8), (18, 78, 28))
    mandelauge(lid, (0, 62.0, 16.2), (13.2, 9.4, 4.6), (0.0, 0.0, 1.0), 0, wichtig=6)
    # das Gespinst: Seidenfäden, die sie umlaufen
    seide = w.k("gespinst", "puppe", (0, o, 0))
    seide.raum_hinweis = ((-34, 10, -34), (34, o + 6, 34))

    def halb(y):
        ys = (12, 20, 30, 44, 56, 66, 78, 88, 98, 106, 112)
        rs = (4.5, 6.8, 9.4, 14.6, 17.8, 20.2, 21.6, 21.4, 17.8, 9.0, 4.0)
        return float(np.interp(y, ys, rs))
    for s in range(13):
        a0, y0 = rng.uniform(0, 6.28), rng.uniform(96, 111)
        laenge, steil = rng.uniform(5.0, 9.0), rng.uniform(5.5, 11.0)
        pts = []
        for t in np.linspace(0, laenge, 26):
            y = y0 - t * steil
            if y < 16:
                break
            a = a0 + t * (1 if s % 2 else -1)
            r = halb(y) + 1.3
            pts.append((math.sin(a) * r, y, math.cos(a) * r * 0.95 + (1.5 if y < 60 else 0.5)))
        if len(pts) > 3:
            seide(ohne(strang(pts, 0.44, 0.36), ei((0, 62, 22), (13.5, 9.6, 14))), SEIDE, wichtig=2.5)        # vor dem Auge bleibt es frei
    return w
