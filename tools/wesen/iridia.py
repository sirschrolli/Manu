"""
Iridia, der Schmetterlings-Boss (2.0, sein Wunsch vom 2.1.2027), in ihren drei Gestalten:

  raupe    eine zwölf Blöcke lange Raupe: samtschwarze Bänder auf leuchtendem Grün, Glasperlen auf jedem Ring, ein Kopf mit Zangen und Raubtieraugen, im Nacken eine Gabel, die sie ausstülpt
  kokon    die Puppe: jadegrünes Glas mit Goldtropfen, kopfüber an einem Seidenfaden; drinnen schimmern schon die Flügel
  falter   der Falter: Flügel wie buntes Glas (iridia_fluegel.py), eine goldene Mähne, Raubtieraugen, sechs Beine mit Klauen

Kopf ist +z, oben ist +y, x zur linken Seite. Maße in Bildpunkten (16 = 1 Block).

    python3 iridia.py schau AUS.jpg [raupe|kokon|falter …]
"""
from __future__ import annotations

import math
import random
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from formen import ei, flecken, gedreht, kapsel, kugel, ohne, rau, rauschen, schnitt, stoff, strang, vereint, weich, wo  # noqa: E402,F401
from gestalt import Wesen  # noqa: E402
from iridia_fluegel import HINTEN, JE, VORN, tafel  # noqa: E402

SEITEN = ((1, "l"), (-1, "r"))

# ---------------------------------------------------------------------------------------------
# Stoffe
# ---------------------------------------------------------------------------------------------

SAMT = stoff("#2b1f49", dunkel=0.06, hell=0.72, korn=1.1, zelle=1.3)
SAMT_BLAU = stoff("#27407e", dunkel=0.10, hell=0.84, korn=1.0, zelle=1.3)
GOLDFELL = stoff("#e0a134", dunkel=0.24, hell=1.0, korn=1.3, zelle=1.2)
GLUTFELL = stoff("#e8632a", dunkel=0.2, hell=0.95, korn=1.2, zelle=1.2)
PANZER = stoff("#1a1428", dunkel=0.04, hell=0.78, glanz=0.95)
GELENK = stoff("#4a3c74", dunkel=0.1, hell=0.85, glanz=0.6)
KLAUE = stoff("#f2dca0", dunkel=0.30, hell=1.0, glanz=0.7)
KLAUENSPITZE = stoff("#ff7a3a", dunkel=0.4, hell=1.0, glanz=0.6, eigen=0.45)
TUERKIS = stoff("#35e8dc", dunkel=0.5, hell=1.0, eigen=0.95)
ROSA = stoff("#ff4fa8", dunkel=0.5, hell=1.0, eigen=0.85)
AUGE = stoff("#ffb21e", dunkel=0.45, hell=1.0, eigen=0.95)
AUGE_INNEN = stoff("#ffe98a", dunkel=0.6, hell=1.0, eigen=1.0)
AUGE_RAND = stoff("#7c1426", dunkel=0.15, hell=0.85, glanz=0.8)
SPALT = stoff("#0c0612", dunkel=0.0, hell=0.3)
GOLD = stoff("#e8b43c", dunkel=0.28, hell=1.0, glanz=0.95)
RUBIN = stoff("#ff2f6a", dunkel=0.35, hell=1.0, glanz=0.95, eigen=0.45, schein=(255, 70, 120, 0.45))
GLAS_T = stoff("#22d2e6", dunkel=0.34, hell=1.0, glanz=0.95, eigen=0.45, schein=(60, 230, 240, 0.38))
GLAS_V = stoff("#8a4cf4", dunkel=0.30, hell=1.0, glanz=0.95, eigen=0.45, schein=(150, 90, 255, 0.38))
GLAS_R = stoff("#ff4f9e", dunkel=0.34, hell=1.0, glanz=0.95, eigen=0.45, schein=(255, 90, 170, 0.38))
MASKE = stoff("#3a2a78", dunkel=0.10, hell=0.92, glanz=0.9)
IRIS = stoff("#ff9a1c", dunkel=0.5, hell=1.0, eigen=0.9, schein=(255, 150, 30, 0.9))
IRIS_INNEN = stoff("#ffe06a", dunkel=0.6, hell=1.0, eigen=1.0, schein=(255, 224, 110, 1.0))
FELL_HELL = stoff("#ffdf8e", dunkel=0.34, hell=1.0, korn=1.1, zelle=1.0)


def buschel(k, a, d, lang, r, s, spitze=None):
    """Ein Haarbüschel von a in die Richtung d, spitz auslaufend, die Spitze in einer anderen Farbe."""
    d = np.asarray(d, float)
    d = d / np.linalg.norm(d)
    a = np.asarray(a, float)
    b = a + d * lang
    st = s if spitze is None else s.mit(flecken=(wo(lambda p, n, a=a, d=d: ((p - a.astype(np.float32)) @ d.astype(np.float32)) > lang * 0.62, spitze),))
    k(kapsel(tuple(a), tuple(b), r, r * 0.22), st)


def raubauge(k, m, r, blick, neig, rand=AUGE_RAND, wichtig=4):
    """Ein Raubtierauge: eine dunkelrote Kugel, darauf die Bernsteinscheibe mit senkrechter, schmaler Pupille; ``blick``: wohin es sieht, ``neig``: Kippung der Pupille (Grad)."""
    m = np.asarray(m, float)
    d = np.asarray(blick, float)
    d = d / np.linalg.norm(d)
    h = np.array([0.0, 1.0, 0.0])
    s = np.cross(h, d)
    s /= np.linalg.norm(s)
    h = np.cross(d, s)
    a = math.radians(neig)
    h, s = h * math.cos(a) + s * math.sin(a), s * math.cos(a) - h * math.sin(a)
    m_, d_, h_, s_ = (v.astype(np.float32) for v in (m, d, h, s))

    def lage(p):
        q = p - m_
        return q @ s_, q @ h_, q @ d_
    iris = lambda p, n: (np.hypot(*lage(p)[:2]) < r * 0.80) & (lage(p)[2] > 0)  # noqa: E731
    innen = lambda p, n: (np.hypot(*lage(p)[:2]) < r * 0.42) & (lage(p)[2] > 0)  # noqa: E731
    spalt = lambda p, n: (np.abs(lage(p)[0]) < r * 0.17 * np.sqrt(np.clip(1 - (lage(p)[1] / (r * 0.78)) ** 2, 0, 1)) + 0.02) & (np.abs(lage(p)[1]) < r * 0.78) & (lage(p)[2] > 0)  # noqa: E731
    k(kugel(tuple(m), r), rand.mit(flecken=(wo(spalt, SPALT), wo(innen, AUGE_INNEN), wo(iris, AUGE))), wichtig=wichtig)


def mandelauge(k, m, r, blick, neig, wichtig=4):
    """Ein Raubtierauge wie auf ihren Flügeln: schräge Mandel, Gold, Rubin, Bernstein, ein schmaler Spalt. ``r``: (halbe Länge, halbe Höhe, Wölbung), ``neig``: so steil steht die Mandel (Grad)."""
    m = np.asarray(m, float)
    d = np.asarray(blick, float)
    d = d / np.linalg.norm(d)
    h = np.array([0.0, 1.0, 0.0])
    s = np.cross(h, d)
    s /= np.linalg.norm(s)
    h = np.cross(d, s)
    a = math.radians(neig)
    s, h = s * math.cos(a) + h * math.sin(a), h * math.cos(a) - s * math.sin(a)
    m_, d_, h_, s_ = (v.astype(np.float32) for v in (m, d, h, s))

    def lage(p):
        q = p - m_
        return (q @ s_) / r[0], (q @ h_) / r[1], q @ d_

    def form(p):
        q = p - m_
        u, v, t = np.abs(q @ s_) / r[0], np.abs(q @ h_) / r[1], np.abs(q @ d_) / r[2]
        return ((u ** 1.6 + v ** 1.6 + t ** 2) ** (1 / 1.7) - 1.0) * min(r)

    def zone(bis):
        return lambda p, n: (np.abs(lage(p)[0]) ** 1.6 + np.abs(lage(p)[1]) ** 1.6 < bis ** 1.6) & (lage(p)[2] > 0)
    spalt = lambda p, n: (np.abs(lage(p)[0]) * r[0] < 0.20 * r[1] * np.sqrt(np.clip(1 - (lage(p)[1] / 0.92) ** 2, 0, 1)) + 0.12) & (np.abs(lage(p)[1]) < 0.80) & (lage(p)[2] > 0)  # noqa: E731
    glanz = lambda p, n: (np.hypot(lage(p)[0] * r[0] + 0.30 * r[0], lage(p)[1] * r[1] - 0.34 * r[1]) < 0.16 * r[0]) & (lage(p)[2] > 0)  # noqa: E731
    k(form, GOLD.mit(flecken=(wo(glanz, AUGE_INNEN), wo(spalt, SPALT), wo(zone(0.40), IRIS_INNEN), wo(zone(0.74), IRIS), wo(zone(0.88), AUGE_RAND))), wichtig=wichtig)


# =============================================================================================
# Der Falter
# =============================================================================================

H = 64.0                                            # so hoch schwebt die Mitte des Leibs
WURZEL_V = (5.0, H + 5.0, 5.0)                      # Gelenk des Vorderflügels
WURZEL_H = (5.0, H + 4.4, -4.0)
KNICK_V, KNICK_H = 46.0, 40.0                       # dort (in x) biegt sich der Flügel


class Haut:
    """Die Glasflügel einer Seite, im selben Aufbau wie die Flughaut der Drachen (drache.Haut)."""

    def __init__(self, name):
        self.name, self.punkte, self.uv, self.bausch, self.vierecke = name, [], [], [], []
        self.bild = self.glut = self.augen = None


def _sanft(t):
    t = min(1.0, max(0.0, t))
    return t * t * (3 - 2 * t)


def glasfluegel(v: int, n: str, bilder) -> Haut:
    """Das Gitter beider Flügel einer Seite; außen folgt es dem zweiten Knochen (die Flügel sind nicht steif)."""
    farbe, glut, augen, orte = bilder
    h = Haut("haut_" + n)
    for form, wurzel, knick, k1, k2, zelle in ((VORN, WURZEL_V, KNICK_V, "vf_", "vf2_", 8.0), (HINTEN, WURZEL_H, KNICK_H, "hf_", "hf2_", 8.0)):
        sp, ze, x0, z1, b, hh = orte[form.name]
        nx, nz = int(math.ceil(b / JE / zelle)), int(math.ceil(hh / JE / zelle))
        nummer = {}
        alpha = farbe[ze:ze + hh, sp:sp + b, 3] > 0

        def punkt(i, j):
            if (i, j) in nummer:
                return nummer[i, j]
            u, w = min(i * zelle, b / JE), min(j * zelle, hh / JE)
            x, z = x0 + u, z1 - w
            tief = 0.0 if form is VORN else -0.8
            aussen = _sanft((math.hypot(x, z - (1 if form is VORN else -3)) - knick * 0.62) / (knick * 1.15))
            # leicht gewölbt: zur Mitte hin höher
            y = wurzel[1] + tief + 3.0 * math.sin(math.pi * min(1.0, max(0.0, x / 120.0)))
            q = np.array([v * (wurzel[0] - 1.0 + x), y, wurzel[2] + z - (1.0 if form is VORN else -3.0)])
            h.punkte.append([(k1 + n, (1 - aussen) * q, 1 - aussen), (k2 + n, aussen * q, aussen)])
            h.uv.append((sp + u * JE, ze + w * JE))
            h.bausch.append(v * _sanft(math.hypot(x, z) / 110.0) * 1.0)
            nummer[i, j] = len(h.punkte) - 1
            return nummer[i, j]
        for i in range(nx):
            for j in range(nz):
                a, e = int(i * zelle * JE), int((i + 1) * zelle * JE)
                c, d = int(j * zelle * JE), int((j + 1) * zelle * JE)
                if alpha[c:d, a:e].any():
                    h.vierecke.append((punkt(i, j), punkt(i + 1, j), punkt(i + 1, j + 1), punkt(i, j + 1)))
    h.bild, h.glut, h.augen = farbe, glut, augen
    return h


def _falter() -> Wesen:
    rng = random.Random(5)
    w = Wesen("iridia_falter", weit=90, verborgen=[], einzeln=[], spinne={}, fein=0.5, feiner={}, hoch=H)
    hint = lambda a, b: ((-b[0], a[1], a[2]), b)  # noqa: E731,F841
    # ---- Brust: Samt, oben zwei helle Streifen, unten Panzerringe, in denen die Beine sitzen
    leib = w.k("leib", None, (0, H, 0))
    leib.raum_hinweis = ((-16, H - 15, -20), (16, H + 18, 24))
    streif = lambda p, n: (np.abs(np.abs(p[..., 0]) - 3.4 - 0.05 * np.abs(p[..., 2])) < 1.0) & (n[..., 1] > 0.25)  # noqa: E731
    leib(rau(weich(3.0, ei((0, H, 1.5), (9.2, 9.0, 12.5)), ei((0, H + 2.5, 6.0), (8.0, 7.6, 8.0)), ei((0, H - 1.5, -7.5), (7.4, 7.2, 7.5))), 0.7, (1.2, 1.2, 2.2), 3),
         SAMT.mit(flecken=(wo(streif, SAMT_BLAU.mit(hell=0.8)),)))
    for z in (6.5, 0.0, -6.5):
        leib(ei((0, H - 6.2, z), (6.2, 3.6, 3.0)), PANZER, wichtig=1.2)
    # die Mähne: drei Kränze goldener Büschel, nach außen und hinten, die Spitzen glutrot
    for reihe, (z, r, lang, dick, n) in enumerate(((13.5, 6.0, 7.0, 1.35, 22), (11.5, 7.0, 9.0, 1.45, 24), (9.0, 7.8, 10.5, 1.5, 26), (6.0, 8.4, 10.0, 1.5, 26))):
        for i in range(n):
            a = 2 * math.pi * (i + 0.5 * (reihe % 2) + rng.uniform(-0.2, 0.2)) / n
            ca, sa = math.cos(a), math.sin(a)
            if sa < -0.72 and reihe == 3:
                continue
            l_ = lang * rng.uniform(0.8, 1.25) * (1.15 if sa > 0.3 else 0.95)
            buschel(leib, (ca * r, H + 1.0 + sa * r * 0.95, z), (ca * 0.95, sa * 0.95 + 0.12, -0.42 - 0.20 * reihe), l_, dick, (FELL_HELL, FELL_HELL, GOLDFELL.mit(hell=0.4), GOLDFELL)[reihe],
                    (GOLDFELL, GOLDFELL, GLUTFELL.mit(hell=0.3), GLUTFELL)[reihe])
    # ---- Hinterleib: fünf Glieder, jedes mit einem leuchtenden Band; am Ende zwei Klammern und ein Dorn
    eltern, z0 = "leib", -12.0
    for i, (r0, r1, lg) in enumerate(((7.4, 7.9, 12.5), (7.9, 7.3, 12.5), (7.3, 6.1, 12.0), (6.1, 4.5, 11.5), (4.5, 2.6, 11.0))):
        n = f"hinter{i + 1}"
        k = w.k(n, eltern, (0, H - 0.5, z0))
        k.raum_hinweis = ((-11, H - 13, z0 - lg - 12), (11, H + 12, z0 + 5))
        m = z0 - lg / 2
        # das Band: buntes Glas in goldener Fassung, oben türkis, zur Seite violett, unten rosa
        weit_ = lambda p: 1.5 + 0.7 * np.cos(np.arctan2(p[..., 0], p[..., 1] - H) * 4)  # noqa: E731
        mitte_ = z0 - lg * 0.60
        wink = lambda p: np.abs(np.arctan2(p[..., 0], p[..., 1] - H)) + 0.35 * i  # noqa: E731
        band = lambda p, n_, mitte_=mitte_: np.abs(p[..., 2] - mitte_) < weit_(p)  # noqa: E731
        fass = lambda p, n_, mitte_=mitte_: np.abs(p[..., 2] - mitte_) < weit_(p) + 0.75  # noqa: E731
        rille = lambda p, n_, z0=z0, lg=lg: np.abs(p[..., 2] - (z0 - lg + 0.6)) < 0.9  # noqa: E731
        b_ = lambda p, n_, band=band, i=i: band(p, n_) & (np.abs(np.arctan2(p[..., 0], p[..., 1] - H)) + 0.25 * i < 1.15)  # noqa: E731
        c_ = lambda p, n_, band=band, i=i: band(p, n_) & (np.abs(np.arctan2(p[..., 0], p[..., 1] - H)) + 0.25 * i < 2.05)  # noqa: E731
        k(rau(weich(2.2, ei((0, H - 0.5, m + 2.0), (r0, r0 * 0.94, lg * 0.62)), ei((0, H - 0.5, m - 2.6), (r1, r1 * 0.94, lg * 0.58))), 0.35, (1.0, 1.0, 1.4), 20 + i),
          SAMT.mit(flecken=(wo(b_, GLAS_T), wo(c_, GLAS_V), wo(band, GLAS_R), wo(fass, GOLD), wo(rille, PANZER))))
        for v, _ in SEITEN:                                                                     # Glasperlen an jeder Seite
            k(kugel((v * (r0 - 0.6), H - 1.5, m + 3.2), 1.2), (GLAS_R, GLAS_T)[i % 2], wichtig=3)
            k(kugel((v * (r0 * 0.62), H + r0 * 0.66, m + 3.0), 0.85), GOLD, wichtig=3)
        eltern, z0 = n, z0 - lg
    k = w.k("dorn", eltern, (0, H - 0.5, z0))
    k.raum_hinweis = ((-9, H - 16, z0 - 20), (9, H + 8, z0 + 5))
    k(vereint(kapsel((0, H - 0.5, z0 + 1.5), (0, H - 1.5, z0 - 6.0), 2.3, 1.5), kapsel((0, H - 1.5, z0 - 6.0), (0, H - 6.5, z0 - 14.5), 1.5, 0.25)),
      KLAUE.mit(flecken=(wo(lambda p, n: p[..., 2] < z0 - 8.5, KLAUENSPITZE), wo(lambda p, n: p[..., 2] > z0 - 3.0, PANZER))))
    for v, _ in SEITEN:
        k(strang([(v * 1.6, H - 0.5, z0 - 1), (v * 4.6, H - 0.8, z0 - 6), (v * 3.6, H - 2.0, z0 - 11), (v * 1.4, H - 2.6, z0 - 13.5)], 1.15, 0.3), PANZER, wichtig=1.5)
    # ---- Kopf: eine schmale Maske aus violettem Chitin mit Goldlinien, schräge Mandelaugen, ein Rubin auf der Stirn, darüber eine Krone aus goldenen Dornen
    hx, hy, hz = 0.0, H + 2.5, 17.5
    kopf = w.k("kopf", "leib", (0, H + 1.5, 13.0))
    kopf.raum_hinweis = ((-17, H - 13, 6), (17, H + 24, 34))
    linie = lambda p, n: (np.abs(np.abs(p[..., 0]) - (0.9 + 0.20 * (hy + 6.5 - p[..., 1]))) < 0.38) & (p[..., 1] < hy + 3.6) & (p[..., 1] > hy - 8.0) & (n[..., 2] > 0.1)  # noqa: E731
    mitte = lambda p, n: (np.abs(p[..., 0]) < 0.45) & (p[..., 1] < hy + 1.2) & (p[..., 1] > hy - 7.6) & (n[..., 2] > 0.1)  # noqa: E731
    vorne = lambda p, n: p[..., 2] > hz + 1.6  # noqa: E731
    kopf(weich(1.6, ei((0, hy + 0.6, hz), (7.2, 6.4, 6.4)), kapsel((0, hy - 0.5, hz + 3.6), (0, hy - 6.6, hz + 6.2), 4.6, 2.0), ei((0, hy + 4.2, hz - 0.5), (5.4, 3.8, 5.6))),
         SAMT.mit(flecken=(wo(mitte, GLAS_T), wo(linie, GOLD), wo(vorne, MASKE))))
    for v, _ in SEITEN:
        mandelauge(kopf, (v * 4.7, hy + 0.7, hz + 4.6), (5.1, 3.1, 2.6), (v * 0.55, -0.02, 0.83), v * 27)
        # Brauen: schmale Platten mit Goldkante, innen tief, außen als Horn nach oben gezogen
        pts = [(v * 0.9, hy + 0.9, hz + 8.0), (v * 4.6, hy + 4.3, hz + 7.0), (v * 8.6, hy + 7.4, hz + 3.0), (v * 11.4, hy + 11.0, hz - 2.0), (v * 12.2, hy + 15.5, hz - 6.5)]
        kopf(strang(pts, 1.35, 0.35), PANZER, wichtig=2.2)
        kopf(strang([(x + v * 0.1, y + 0.9, z + 0.5) for x, y, z in pts[:4]], 0.5, 0.3), GOLD, wichtig=5)
        # Wange: eine Platte, die in die Zange übergeht
        kopf(ei((v * 4.6, hy - 4.6, hz + 3.8), (2.6, 3.2, 3.6)), PANZER, wichtig=1.6)
        kopf(strang([(v * 7.0, hy - 2.6, hz + 3.4), (v * 6.4, hy - 5.6, hz + 5.4), (v * 3.6, hy - 7.6, hz + 6.6)], 0.5, 0.4), GOLD, wichtig=4)
    # der Stirnrubin in seiner Fassung
    st_ = (0.0, hy + 5.0, hz + 5.9)
    kopf(gedreht(ei(st_, (2.3, 3.3, 1.5)), st_, x=-28), GOLD, wichtig=3)
    kopf(gedreht(ei((0.0, hy + 5.2, hz + 6.5), (1.5, 2.4, 1.5)), st_, x=-28), RUBIN, wichtig=6)
    # die Krone: sieben geschwungene Dornen
    for i in range(-3, 4):
        a, l_ = i * 0.30, 13.5 - abs(i) * 1.7
        fx, fy = math.sin(a), math.cos(a)
        o_ = np.array([fx * 5.0, hy + 2.6 + fy * 4.6, hz + 0.8 - abs(i) * 0.5])
        pts = [o_, o_ + np.array([fx * l_ * 0.40, fy * l_ * 0.50, -0.6]), o_ + np.array([fx * l_ * 0.70, fy * l_ * 0.86, -3.4]), o_ + np.array([fx * l_ * 0.88, fy * l_ * 1.06, -7.2])]
        sp = np.array(pts[-1], np.float32)
        kopf(strang([tuple(q) for q in pts], 1.0, 0.25), GOLD.mit(flecken=(wo(lambda p, n, sp=sp: np.linalg.norm(p - sp, axis=-1) < 3.6, KLAUENSPITZE),)), wichtig=2.5)
        if i % 2 == 0:
            kopf(kugel(tuple(o_ + np.array([fx * 0.6, fy * 0.6, 1.2])), 0.95), GLAS_T, wichtig=5)
    # Zangen: schlanke Sicheln, sie öffnen sich zur Seite
    for v, n in SEITEN:
        um = (v * 4.2, hy - 6.0, hz + 5.6)
        kf = w.k("kiefer_" + n, "kopf", um)
        kf.raum_hinweis = ((min(-v * 1, v * 12), hy - 20, hz + 1), (max(-v * 1, v * 12), hy - 2, hz + 20))
        kf(strang([um, (v * 7.2, hy - 8.0, hz + 8.0), (v * 7.0, hy - 11.6, hz + 10.6), (v * 4.2, hy - 14.6, hz + 12.4), (v * 1.3, hy - 15.8, hz + 13.0)], 1.45, 0.22),
           KLAUE.mit(flecken=(wo(lambda p, n_: p[..., 1] > hy - 8.4, PANZER), wo(lambda p, n_: np.hypot(p[..., 0] - v * 1.3, p[..., 1] - (hy - 15.8)) < 3.4, KLAUENSPITZE))), wichtig=2)
        for a, b in (((6.6, -11.8, 10.8), (4.6, -11.2, 10.9)), ((5.0, -13.8, 12.0), (3.4, -12.8, 12.0))):
            kf(kapsel((v * a[0], hy + a[1], hz + a[2]), (v * b[0], hy + b[1], hz + b[2]), 0.6, 0.18), KLAUE, wichtig=3)
    # der Rüssel: eine goldene Spirale unter dem Kinn
    pts, um = [], (0, hy - 7.4, hz + 5.4)
    for i in range(34):
        a = math.pi * 0.5 + i / 33 * math.pi * 3.6
        r = 3.9 * (1 - i / 33 * 0.84)
        pts.append((0.0, um[1] - 3.6 + math.sin(a) * r, um[2] + 1.0 + math.cos(a) * r))
    rs = w.k("ruessel", "kopf", um)
    rs.raum_hinweis = ((-3, hy - 18, hz - 3), (3, hy - 4, hz + 14))
    rs(strang(pts, 0.75, 0.4), GOLD, wichtig=3)
    # Fühler: lang und schlank, nach außen geschwungen, zweireihig gefiedert, am Ende eine Glasperle
    for v, n in SEITEN:
        weg = np.array([(v * 2.4, hy + 6.4, hz + 3.4), (v * 5.6, hy + 13.0, hz + 7.0), (v * 11.0, hy + 20.5, hz + 11.0), (v * 18.0, hy + 27.5, hz + 14.0), (v * 26.0, hy + 32.0, hz + 15.5), (v * 33.0, hy + 32.5, hz + 15.0)])
        halb = 2
        f1 = w.k(f"fuehler_{n}", "kopf", tuple(weg[0]), schwingt=(5.0, 1.6, 0.10))
        f2 = w.k(f"fuehler2_{n}", f"fuehler_{n}", tuple(weg[halb]), schwingt=(4.0, 1.4, 0.16))
        for z_, teil in ((f1, weg[:halb + 1]), (f2, weg[halb:])):
            z_.raum_hinweis = (tuple(teil.min(axis=0) - 7), tuple(teil.max(axis=0) + 7))
        f1(strang([tuple(q) for q in weg[:halb + 1]], 0.75, 0.6), GOLD, wichtig=3)
        f2(strang([tuple(q) for q in weg[halb:]], 0.6, 0.4), GOLD, wichtig=3)
        f2(ei(tuple(weg[-1] + np.array([v * 0.6, 0, 0])), (2.0, 1.5, 1.5)), GLAS_T, wichtig=5)
        laenge = np.r_[0, np.cumsum(np.linalg.norm(np.diff(weg, axis=0), axis=1))]
        for i in range(17):
            t = (0.16 + 0.80 * i / 16) * laenge[-1]
            j = min(int(np.searchsorted(laenge, t)) - 1, len(weg) - 2)
            p = weg[j] + (weg[j + 1] - weg[j]) * (t - laenge[j]) / (laenge[j + 1] - laenge[j])
            d = (weg[j + 1] - weg[j]) / (laenge[j + 1] - laenge[j])
            quer = np.cross(d, np.array([0.0, 0.25, 1.0]))
            quer /= np.linalg.norm(quer)
            l_ = 5.2 * math.sin(math.pi * (0.16 + 0.80 * i / 16)) ** 0.7
            for s in (1, -1):
                e = p + (quer * s * 0.86 + d * 0.62) * l_
                (f1 if j < halb else f2)(kapsel(tuple(p), tuple(e), 0.42, 0.2), FELL_HELL.mit(hell=-0.1 * (i % 2)), wichtig=2.5)
    # ---- Beine: vorn zwei Fangarme mit Sichelklauen, dahinter zwei Paar Klammerbeine
    for v, n in SEITEN:
        for i, (x, z, knie, fuss, kl, r) in enumerate((
                (5.0, 7.5, (11.5, -8.0, 9.0), (8.5, -19.0, 17.5), (4.5, -33.0, 24.0), 1.7),
                (6.0, 0.5, (16.0, -9.0, -1.0), (16.5, -24.0, 2.0), (13.0, -34.0, 7.0), 1.35),
                (5.6, -6.5, (14.5, -10.0, -12.0), (16.0, -26.0, -17.0), (13.0, -37.0, -13.5), 1.35))):
            a = (v * x, H - 6.5, z)
            b = (v * (x + knie[0]), H - 6.5 + knie[1], z + knie[2])
            c = (v * (x + fuss[0]), H - 6.5 + fuss[1], z + fuss[2])
            e = (v * (x + kl[0]), H - 6.5 + kl[1], z + kl[2])
            kasten_ = lambda p, q, l_=7: (tuple(min(p[j], q[j]) - l_ for j in range(3)), tuple(max(p[j], q[j]) + l_ for j in range(3)))  # noqa: E731
            o = w.k(f"b{i + 1}o_{n}", "leib", a)
            o.raum_hinweis = kasten_(a, b)
            o(weich(1.0, kapsel(a, b, r + 0.5, r), kugel(a, r + 1.0)), PANZER)
            o(kugel(b, r + 0.5), GELENK, wichtig=1.5)
            for j in range(3):                                                                  # Haare an der Unterseite
                q = np.array(a) * (1 - (j + 1) / 4) + np.array(b) * ((j + 1) / 4)
                buschel(o, q, (v * 0.25, -1.0, 0.1), 4.0, 0.8, GOLDFELL.mit(hell=-0.2))
            u = w.k(f"b{i + 1}u_{n}", f"b{i + 1}o_{n}", b)
            u.raum_hinweis = kasten_(b, c)
            u(kapsel(b, c, r, r * 0.72), PANZER.mit(flecken=(wo(lambda p, n_, b=np.array(b, np.float32), c=np.array(c, np.float32): np.abs(((p - b) @ (c - b)) / ((c - b) @ (c - b)) - 0.55) < 0.05, GLAS_T), wo(lambda p, n_, b=np.array(b, np.float32), c=np.array(c, np.float32): np.abs(((p - b) @ (c - b)) / ((c - b) @ (c - b)) - 0.55) < 0.12, GOLD))))
            dorn_ = np.array(b) * 0.55 + np.array(c) * 0.45
            u(kapsel(tuple(dorn_), tuple(dorn_ + np.array([v * 3.0, 1.0, -2.0])), 0.8, 0.2), KLAUE, wichtig=2)
            f = w.k(f"b{i + 1}f_{n}", f"b{i + 1}u_{n}", c)
            f.raum_hinweis = kasten_(c, e, 9)
            m = tuple((np.array(c) + np.array(e)) / 2 + np.array([v * 1.4, 0.5, 2.0 if i == 0 else 1.0]))
            lang_ = 1.55 if i == 0 else 1.0
            f(strang([c, m, e], r * (1.0 if i == 0 else 0.9), 0.22), KLAUE.mit(flecken=(wo(lambda p, n_, e=np.array(e, np.float32): np.linalg.norm(p - e, axis=-1) < 4.0 * lang_, KLAUENSPITZE),)), wichtig=1.5)
            f(kugel(c, r * 0.95), GELENK, wichtig=1.5)
            if i == 0:                                                                          # die Sichel hat innen Zähne
                for t in (0.35, 0.6):
                    q = np.array(c) * (1 - t) + np.array(e) * t + np.array([v * 0.8, 0.3, 1.2])
                    f(kapsel(tuple(q), tuple(q + np.array([-v * 0.6, 1.6, -2.4])), 0.7, 0.2), KLAUE, wichtig=2)
            else:
                f(strang([c, tuple(np.array(c) + np.array([v * 2.2, -4.0, -2.0])), tuple(np.array(c) + np.array([v * 0.6, -7.5, -1.0]))], r * 0.7, 0.2), KLAUE, wichtig=1.5)
    # ---- Flügelgelenke (die Flügel selbst sind eine eigene Haut)
    for v, n in SEITEN:
        g = w.k(f"vf_{n}", "leib", (v * WURZEL_V[0], WURZEL_V[1], WURZEL_V[2]))
        g.raum_hinweis = ((min(v * 2, v * 16), WURZEL_V[1] - 5, WURZEL_V[2] - 7), (max(v * 2, v * 16), WURZEL_V[1] + 6, WURZEL_V[2] + 12))
        g(weich(1.0, kugel((v * 5.0, WURZEL_V[1], WURZEL_V[2]), 2.6), kapsel((v * 5.0, WURZEL_V[1], WURZEL_V[2] + 1), (v * 13.0, WURZEL_V[1] + 0.3, WURZEL_V[2] + 5.5), 1.7, 0.8)), PANZER)
        w.k(f"vf2_{n}", f"vf_{n}", (v * (WURZEL_V[0] + KNICK_V), WURZEL_V[1], WURZEL_V[2] + 20))
        g = w.k(f"hf_{n}", "leib", (v * WURZEL_H[0], WURZEL_H[1], WURZEL_H[2]))
        g.raum_hinweis = ((min(v * 2, v * 14), WURZEL_H[1] - 5, WURZEL_H[2] - 10), (max(v * 2, v * 14), WURZEL_H[1] + 5, WURZEL_H[2] + 6))
        g(kugel((v * 5.0, WURZEL_H[1], WURZEL_H[2]), 2.3), PANZER)
        w.k(f"hf2_{n}", f"hf_{n}", (v * (WURZEL_H[0] + KNICK_H * 0.8), WURZEL_H[1], WURZEL_H[2] - 26))
    return w


def falter():
    w = _falter()
    b = tafel()
    return w, [glasfluegel(v, n, b) for v, n in SEITEN]
