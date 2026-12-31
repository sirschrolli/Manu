"""
Die Spinnen der Dungeons und die großen (2.0, Teil 7): Eisspinne, Spinnling, Netzweberin, Brutmutter, Spinnenkönigin, Spinnenritter, Sternenweberin und ihr Sternspinnling. Gebaut mit
denselben Teilen wie die wilden (spinne.py); sie stehen in derselben Liste ({@code spinne.ARTEN}).

    python3 spinne_nest.py schau AUS.jpg [ART…]
    python3 spinne_nest.py nah AUS.jpg [ART…]
"""
from __future__ import annotations

import math
import random
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from formen import (ei, flecken, kapsel, kasten, kristall, kugel, ohne, rau, rauschen, schnitt, stoff, strang, vereint, weich, wo)  # noqa: E402
from gestalt import Flosse, Wesen  # noqa: E402
from spinne import (HAARFEIN, KLAUE, SEITEN, TAU, Bau, Bein, _haarfarben, _strich, art, auge, augen, brut, main, mitte, pelz, quer, ringe, winkelbaender)  # noqa: E402

NEST = ("eis", "spinnling", "weberin", "brutmutter", "koenigin", "ritter", "sternweberin", "sternling")


# ------------------------------------------------------------------ Teile

def schleier(w: Wesen, knochen: str, achse: int, ebene: float, oben: tuple, breit: float, lang: float, s, saat=0, dicht=1.0, bis=0.6) -> None:
    """Ein zerrissener Schleier aus Seide: feine Fäden, die herabhängen, unten ausgefranst. {@code oben}: Mitte der Oberkante (die beiden anderen Achsen: quer, y)."""
    f = HAARFEIN
    na, nb = int(math.ceil(breit / f)), int(math.ceil(lang / f))
    bild = np.zeros((na, nb, 4), np.uint8)
    rng = random.Random(saat)
    far = _haarfarben(s)[::-1]
    for i in range(int(na * 0.55 * dicht)):
        x = rng.uniform(0, na - 1)
        l = nb * rng.uniform(0.35, 1.0) * (1.0 - 0.45 * abs(x / na - 0.5) * 2)
        _strich(bild, (x, nb - 1), (x + rng.uniform(-5, 5), nb - 1 - l), far)
    for i in range(int(8 * dicht)):                                                  # Querfäden
        y0 = nb - 1 - rng.uniform(0.05, 0.6) * nb
        a = rng.uniform(0, na * 0.4)
        b = a + rng.uniform(0.3, 0.6) * na
        m = (a + b) / 2
        _strich(bild, (a, y0), (m, y0 - 4), far)
        _strich(bild, (m, y0 - 4), (min(na - 1, b), y0), far)
    q0, y1 = oben
    # (die beiden Achsen des Blatts stehen in ihrer natürlichen Reihenfolge)
    if achse == 2:                                                                   # x, y
        w.info.setdefault("flossen", []).append(Flosse(knochen, 2, ebene, q0 - breit / 2, y1 - lang, f, bild, bis))
    else:                                                                            # y, z
        w.info.setdefault("flossen", []).append(Flosse(knochen, 0, ebene, y1 - lang, q0 - breit / 2, f, bild.transpose(1, 0, 2), bis))


def glutauge(farbe: str):
    """Augen, die immer glühen (die großen Spinnen); im Schlaf erlöschen sie."""
    return stoff(farbe, dunkel=0.55, hell=1.0, glanz=0.8, eigen=0.85)


def eiersack(sz, m, r: float, s, saat=0) -> None:
    """Ein Eiersack: ein praller Ball aus Seide, von Fäden umwickelt."""
    sz(rau(kugel(m, r), r * 0.10, (1.2, 0.7, 1.2), saat), s.mit(flecken=(wo(lambda p, n, m=m: ((p[..., 1] - m[1] + np.sin(np.arctan2(p[..., 0] - m[0], p[..., 2] - m[2]) * 2 + saat) * 0.5) % 1.1) < 0.35, s.mit(hell=-1.2)),)))


def knie(b: Bau, nr: int, form) -> None:
    """Etwas an jedem Knie dieses Beinpaars: {@code form}(szene, x, y, z, v)."""
    bn = b.beine[nr - 1]
    for v, n in SEITEN:
        form(b.w.knochen[f"m_{n}{nr}"].szene, v * (bn.huefte[0] + bn.lang[0]), bn.huefte[1], bn.huefte[2], v)


# ------------------------------------------------------------------ Dungeons

@art("eis", "Eisspinne (Eishöhle)")
def eisspinne() -> Wesen:
    """Gletscherblau, mit Platten und Zacken aus klarem Eis; der Hinterleib ist eine Druse aus Eiskristallen, in der es schwach leuchtet."""
    y = 7.8
    b = Bau("spinne_eis", y, [
        Bein((3.2, y - 0.3, 3.0), 32, 16.2, (9.8, 9.0, 8.0), (1.36, 1.22, 0.92, 0.36), 18),
        Bein((3.7, y - 0.4, 1.1), 67, 15.2, (9.2, 8.4, 7.2), (1.32, 1.18, 0.90, 0.36), 18),
        Bein((3.7, y - 0.4, -1.1), 109, 14.4, (8.8, 8.0, 7.0), (1.30, 1.16, 0.88, 0.36), 18),
        Bein((3.1, y - 0.3, -3.0), 147, 18.0, (10.4, 9.8, 8.8), (1.36, 1.22, 0.92, 0.36), 18)], weit=40)
    tief = stoff("#24507e", dunkel=0.08, hell=0.84, korn=0.4, zelle=0.8, glanz=0.4)
    blau = stoff("#5fa8dc", dunkel=0.2, hell=0.96, korn=0.3, zelle=0.8, glanz=0.5)
    eis = stoff("#bfe9fb", dunkel=0.42, hell=1.0, glanz=0.95, eigen=0.10)
    kern = stoff("#8ff0ff", dunkel=0.55, hell=1.0, glanz=0.8, eigen=0.6)
    reif = stoff("#eef8ff", dunkel=0.6, hell=1.0)
    kb = weich(1.0, ei((0, y, -0.4), (4.2, 2.5, 4.4)), ei((0, y + 0.8, 2.7), (2.8, 2.2, 2.7)))
    b.leib(kb, tief.mit(flecken=(wo(mitte(0.7, 0.1), blau), flecken(1.6, 0.66, blau, 3), wo(lambda p, n: n[..., 1] < -0.4, blau.mit(hell=-1.0)))))
    # Eisplatten auf dem Rücken
    for x, z, w_, h in ((0.0, -2.4, 0.0, 2.6), (1.7, -1.2, 0.35, 2.1), (-1.7, -1.2, -0.35, 2.1), (2.6, 0.8, 0.5, 1.6), (-2.6, 0.8, -0.5, 1.6)):
        b.leib(kristall((x, y + 1.6, z), (w_, 1.0, -0.55), h + 1.2, 0.95, 5, 0.5), eis)
    pelz(b.w, "leib", (0, y + 0.1, 0.1), (4.1, 2.5, 4.9), 0.8, 1.6, reif, ((0, (-0.5, 0.5)), (2, (-0.5, -0.1))), saat=3)
    augen(b, [(1.0, y + 1.35, 5.25, 0.80), (1.95, y + 2.35, 3.6, 0.62), (0.45, y - 0.1, 5.3, 0.34), (1.6, y - 0.05, 4.95, 0.34)], auge("#7fe8ff", 1.0))
    b.kiefer((1.1, y - 0.9, 4.2), 3.0, 1.10, tief, eis, 18, klauen=1.1, saat=4)
    b.taster((2.4, y - 0.8, 3.7), ((0.8, 0.9, 2.8), (-0.2, -3.0, 1.5)), 0.70, tief, blau, None, 6)
    b.bein(lambda nr, g: (tief if g != 1 else blau.mit(hell=-0.6)).mit(flecken=(wo(ringe(3.4, 3.0, 1.0, 4.4), blau),)) if g < 2 else eis, reif, (1.4, 1.2, 0.8), 0.7, saat=21)
    for nr in range(1, 5):
        def zacken(sz, x, yy, z, v):
            sz(kristall((x, yy + 0.5, z), (v * -0.35, 1.0, 0.0), 3.4, 0.85, 5, 0.6), eis)
            sz(kristall((x + v * 1.0, yy + 0.4, z), (v * 0.35, 1.0, 0.15), 2.3, 0.6, 5, 0.6), eis)
        knie(b, nr, zacken)
    h = b.k("hinterleib", "leib", (0, y + 0.2, -4.2))
    m = np.array([0, y + 1.6, -10.4])
    h(weich(1.5, ei(tuple(m), (5.0, 3.9, 6.0)), ei((0, y + 0.6, -5.4), (2.6, 2.2, 2.2))), tief.mit(flecken=(wo(quer(0, 2.6, 0.7, 0.4), blau), wo(lambda p, n: n[..., 1] < -0.3, blau.mit(hell=-1.0)))))
    rng = random.Random(8)
    for i in range(30):                                                             # die Druse
        u = 1 - 0.82 * (i + 0.5) / 30
        w_ = i * 2.399963
        q = math.sqrt(max(0.0, 1 - u * u))
        r = np.array([q * math.cos(w_), u, q * math.sin(w_)])
        p = m + r * (4.2, 3.2, 5.1)
        gr = rng.uniform(0.75, 1.25) * (1.15 if u > 0.55 else 0.85)
        h(kristall(tuple(p), tuple(r + (0, 0.35, -0.25)), 4.0 * gr, 0.95 * gr, 6, 0.42), eis if i % 4 else kern, wichtig=1 if i % 4 else 2)
    for v in (1, -1):
        h(kapsel((v * 0.7, y + 0.6, -15.8), (v * 0.9, y + 0.3, -17.4), 0.5, 0.28), eis)
    b.w.info["schau"] = 1.12
    return b.w


@art("spinnling", "Spinnling (Spinnennest)")
def spinnling() -> Wesen:
    """Bleich wie die Seide, aus der er schlüpfte: große Stirn, runder Hinterleib mit dunkler Zeichnung, acht rote Augen; die Beine sind fast durchsichtig."""
    y = 6.6
    b = Bau("spinne_spinnling", y, [
        Bein((2.4, y - 0.3, 2.4), 32, 13.6, (7.8, 7.6, 6.6), (0.80, 0.70, 0.56, 0.36), 18),
        Bein((2.8, y - 0.4, 0.9), 68, 12.6, (7.2, 6.8, 6.0), (0.78, 0.68, 0.54, 0.36), 18),
        Bein((2.8, y - 0.4, -0.9), 108, 11.8, (6.8, 6.4, 5.8), (0.76, 0.66, 0.54, 0.36), 18),
        Bein((2.3, y - 0.3, -2.4), 146, 14.8, (8.4, 8.0, 7.2), (0.80, 0.70, 0.56, 0.36), 18)])
    b.w.info["feiner"] = {}
    bleich = stoff("#e6dcc6", dunkel=0.36, hell=1.0, korn=0.25, glanz=0.3)
    zart = stoff("#d8c4a6", dunkel=0.3, hell=0.98, korn=0.2, glanz=0.3)
    dunkel = stoff("#4a3a40", dunkel=0.12, hell=0.8, korn=0.3)
    rosa = stoff("#c99a94", dunkel=0.26, hell=0.95)
    haar = stoff("#fff6e4", dunkel=0.6, hell=1.0)
    b.leib(weich(1.2, ei((0, y, -0.3), (3.0, 2.0, 3.3)), ei((0, y + 0.7, 2.4), (2.6, 2.2, 2.5))), bleich.mit(flecken=(wo(mitte(0.5, 0.2, (-9, 2.0)), dunkel.mit(hell=1.0)), wo(lambda p, n: n[..., 1] < -0.4, rosa))))
    rot = auge("#ff2a20", 1.0)
    augen(b, [(0.72, y + 1.45, 4.5, 0.56), (1.75, y + 1.9, 3.5, 0.50), (0.45, y + 0.35, 4.8, 0.36), (1.6, y + 0.55, 4.35, 0.36)], rot)
    b.kiefer((0.85, y - 0.8, 3.7), 1.9, 0.72, zart, KLAUE, 18, klauen=0.8, saat=4)
    b.taster((1.9, y - 0.7, 3.2), ((0.6, 0.6, 1.8), (-0.2, -2.0, 1.2)), 0.46, zart, bleich, None, 6)
    b.bein(lambda nr, g: zart.mit(flecken=(wo(lambda p, n, v=b.beine[nr - 1]: (np.abs(np.abs(p[..., 0]) - v.huefte[0] - v.lang[0]) < 0.75) | (np.abs(np.abs(p[..., 0]) - v.huefte[0] - v.lang[0] - v.lang[1]) < 0.6), dunkel),)),
           haar, (0.9, 0.9, 0.8), 0.6, saat=31)
    h = b.k("hinterleib", "leib", (0, y + 0.1, -3.0))
    m = (0, y + 1.5, -8.0)
    zeichnung = lambda p, n: (n[..., 1] > 0.0) & (((np.abs(p[..., 0]) < 0.6) & (p[..., 2] > -10.5)) | ((np.abs(np.abs(p[..., 0]) - 0.9 - (((p[..., 2] + 4.0) % 2.4)) * 0.9) < 0.38) & (np.abs(p[..., 0]) < 3.0)))  # noqa: E731
    h(weich(1.0, ei(m, (4.3, 3.7, 4.8)), ei((0, y + 0.4, -3.9), (1.9, 1.7, 1.6))), bleich.mit(flecken=(wo(zeichnung, dunkel), wo(lambda p, n: n[..., 1] < -0.4, rosa))))
    pelz(b.w, "hinterleib", m, (4.3, 3.7, 4.8), 0.6, 1.5, haar, ((0, (0.0,)), (1, (0.1,)), (2, (-0.5, 0.0))), saat=7)
    for v in (1, -1):
        h(kapsel((v * 0.5, y + 0.2, -12.2), (v * 0.7, y, -13.2), 0.42, 0.26), zart)
    return b.w


@art("weberin", "Netzweberin (Spinnennest)")
def weberin() -> Wesen:
    """Eine Seidenspinne: silberweiß, die langen Beine mit schwarzen Quasten, der Hinterleib gestreckt und in Seide gewickelt; hinter ihr wehen Fäden."""
    y = 8.6
    b = Bau("spinne_weberin", y, [
        Bein((2.2, y - 0.2, 2.4), 24, 20.0, (12.6, 11.4, 10.4), (0.82, 0.70, 0.50, 0.26), 24),
        Bein((2.6, y - 0.3, 0.9), 58, 17.0, (10.8, 9.6, 8.8), (0.80, 0.68, 0.48, 0.26), 22),
        Bein((2.6, y - 0.3, -0.7), 112, 12.0, (7.4, 6.6, 6.4), (0.76, 0.64, 0.46, 0.26), 20),
        Bein((2.2, y - 0.2, -2.0), 152, 19.4, (12.0, 11.0, 10.0), (0.82, 0.70, 0.50, 0.26), 24)], weit=44)
    silber = stoff("#d9d9e2", dunkel=0.32, hell=1.0, korn=0.3, glanz=0.6)
    seide = stoff("#f1ede2", dunkel=0.5, hell=1.0, korn=0.25)
    gold = stoff("#d7a441", dunkel=0.26, hell=0.97, glanz=0.5)
    schwarz = stoff("#231e28", dunkel=0.05, hell=0.74, korn=0.3)
    haar = stoff("#ffffff", dunkel=0.7, hell=1.0)
    kb = weich(1.0, ei((0, y, -0.4), (3.1, 1.9, 3.4)), ei((0, y + 0.4, 2.2), (2.1, 1.7, 2.2)))
    b.leib(kb, silber.mit(flecken=(wo(lambda p, n: (np.abs(np.abs(p[..., 0]) - 1.5) < 0.35) & (n[..., 1] > 0.0), schwarz), wo(lambda p, n: n[..., 1] < -0.4, schwarz))))
    pelz(b.w, "leib", (0, y, 0.2), (3.1, 1.9, 3.9), 0.6, 2.0, haar, ((0, (0.0,)), (1, (0.1,)), (2, (-0.5, 0.1))), saat=3)
    augen(b, [(0.62, y + 1.05, 4.0, 0.50), (0.62, y + 0.15, 4.2, 0.42), (1.6, y + 0.75, 3.4, 0.42), (1.55, y - 0.05, 3.5, 0.36)], auge("#ffb347", 1.0))
    b.kiefer((0.85, y - 0.7, 3.4), 2.3, 0.80, schwarz, KLAUE.mit(hell=1.0), 14, klauen=0.9, saat=4)
    b.taster((1.7, y - 0.6, 3.0), ((0.6, 0.6, 2.3), (0.0, -2.3, 1.5)), 0.48, silber, schwarz, None, 6)
    b.bein(lambda nr, g: silber.mit(flecken=(wo(ringe(2.6, 0.0, 1.0, 6.2), gold),)) if g < 2 else schwarz, haar, (0.8, 0.8, 1.4), 0.5, saat=41)
    quast = stoff("#171320", dunkel=0.04, hell=0.7)
    from spinne import buerste
    for nr in (1, 2, 4):                                                             # die Quasten an Schenkel und Schiene
        bn = b.beine[nr - 1]
        for v, n in SEITEN:
            x0 = v * bn.huefte[0]
            o, m_ = b.w.knochen[f"o_{n}{nr}"].szene, b.w.knochen[f"m_{n}{nr}"].szene
            buerste(o, (x0 + v * bn.lang[0] * 0.68, bn.huefte[1], bn.huefte[2]), (x0 + v * bn.lang[0] * 0.94, bn.huefte[1], bn.huefte[2]), 0.66, 16, 1.5, quast, nr * 7 + v)
            buerste(m_, (x0 + v * (bn.lang[0] + bn.lang[1] * 0.66), bn.huefte[1], bn.huefte[2]), (x0 + v * (bn.lang[0] + bn.lang[1] * 0.96), bn.huefte[1], bn.huefte[2]), 0.52, 16, 1.4, quast, nr * 9 + v)
    h = b.k("hinterleib", "leib", (0, y + 0.2, -3.4))
    m = (0, y + 2.2, -11.2)
    hl = weich(1.2, ei(m, (3.7, 3.5, 7.4)), ei((0, y + 0.8, -4.6), (1.9, 1.7, 1.8)), ei((0, y + 3.2, -7.4), (3.0, 2.6, 3.4)))
    wickel = lambda p, n: ((p[..., 2] * 0.9 + p[..., 1] * 0.8 + np.sin(p[..., 0] * 1.2) * 0.4) % 1.7) < 0.42  # noqa: E731
    h(rau(hl, 0.16, (1.0, 1.0, 1.0), 5), seide.mit(flecken=(wo(wickel, seide.mit(hell=-1.6)), wo(lambda p, n: (np.abs(np.abs(p[..., 0]) - 1.9) < 0.42) & (n[..., 1] > 0.2) & (((p[..., 2]) % 3.0) < 1.6), gold), wo(lambda p, n: n[..., 1] < -0.5, schwarz.mit(hell=1.0)))))
    for v in (1, -1):
        h(kapsel((v * 0.6, y + 1.2, -18.0), (v * 0.8, y + 0.9, -19.6), 0.5, 0.28), schwarz)
    f = b.k("faeden", "hinterleib", (0, y + 1.0, -19.4), schwingt=(0.07, 0.88, 1.0))
    faden = stoff("#ffffff", dunkel=0.75, hell=1.0, eigen=0.15)
    f(kapsel((0, y + 1.0, -19.4), (0, y - 5.4, -20.4), 0.16, 0.12), faden)
    schleier(b.w, "faeden", 0, 0.0, (-20.0, y + 1.0), 3.4, 7.0, faden, 5, 1.0)
    schleier(b.w, "faeden", 2, -19.9, (0.0, y + 1.0), 3.6, 6.6, faden, 6, 1.0)
    b.w.info["schau"] = 1.2
    return b.w


# ------------------------------------------------------------------ die Großen

@art("brutmutter", "Brutmutter (Brutgrotte)")
def brutmutter() -> Wesen:
    """Eine Vogelspinne von der Farbe alter Pflaumen, schwer und zottig; der ganze Rücken wimmelt von Jungen, unter ihr hängen Eiersäcke."""
    y = 8.6
    b = Bau("spinne_brutmutter", y, [
        Bein((3.8, y - 0.4, 3.4), 28, 16.6, (10.0, 9.2, 8.2), (1.86, 1.70, 1.36, 0.80), 16),
        Bein((4.3, y - 0.5, 1.2), 64, 15.6, (9.4, 8.6, 7.6), (1.80, 1.64, 1.32, 0.80), 16),
        Bein((4.3, y - 0.5, -1.2), 108, 14.8, (9.0, 8.2, 7.4), (1.78, 1.60, 1.30, 0.80), 16),
        Bein((3.6, y - 0.4, -3.4), 148, 18.4, (10.6, 10.0, 9.0), (1.86, 1.70, 1.36, 0.80), 16)], weit=42)
    lila = stoff("#4a2b56", dunkel=0.07, hell=0.80, korn=0.45, zelle=0.7)
    dunkel = stoff("#1f1322", dunkel=0.03, hell=0.60, korn=0.4, zelle=0.7)
    fahl = stoff("#a98a92", dunkel=0.22, hell=0.93, korn=0.3)
    haar = stoff("#8a6a86", dunkel=0.16, hell=0.90)
    seide = stoff("#e9e2d0", dunkel=0.42, hell=1.0, korn=0.3)
    gift = stoff("#7fd04f", dunkel=0.5, hell=1.0, glanz=0.8, eigen=0.55)
    kb = weich(1.0, ei((0, y, -0.2), (4.7, 2.7, 5.0)), ei((0, y + 0.9, 3.0), (3.2, 2.3, 2.8)))
    strahl = lambda p, n: (np.cos(np.arctan2(p[..., 0], p[..., 2] + 0.6) * 8.0) > 0.6) & (np.hypot(p[..., 0], p[..., 2] + 0.6) > 1.3) & (n[..., 1] > 0.1)  # noqa: E731
    b.leib(kb, lila.mit(flecken=(wo(strahl, dunkel), wo(lambda p, n: (p[..., 0] / 4.7) ** 2 + ((p[..., 2] + 0.2) / 5.0) ** 2 > 0.80, fahl.mit(hell=-0.6)), wo(lambda p, n: n[..., 1] < -0.4, dunkel))))
    pelz(b.w, "leib", (0, y + 0.1, 0.2), (4.6, 2.7, 5.4), 1.5, 2.6, haar, ((0, (-0.6, 0.0, 0.6)), (1, (0.1,)), (2, (-0.6, -0.2, 0.2))), saat=3)
    augen(b, [(0.95, y + 2.35, 5.0, 0.72), (2.0, y + 2.65, 4.0, 0.52), (0.60, y + 1.25, 5.65, 0.40), (1.75, y + 1.45, 5.2, 0.40)], glutauge("#8fe04a"))
    b.kiefer((1.35, y - 0.7, 4.8), 3.6, 1.45, lila, KLAUE, 30, klauen=1.45, gift=gift, haar=haar, saat=4)
    b.taster((2.9, y - 0.8, 4.2), ((1.0, 1.1, 3.4), (-0.3, -3.6, 2.0)), 1.05, lila, dunkel, haar, 6)
    b.bein(lambda nr, g: (lila if g < 2 else dunkel).mit(flecken=(wo(lambda p, n, v=b.beine[nr - 1]: np.abs(np.abs(p[..., 0]) - v.huefte[0] - v.lang[0] - 0.4) < 1.1, fahl),)), haar, (3.4, 3.2, 2.4), 1.6, tatze=dunkel, saat=51)
    h = b.k("hinterleib", "leib", (0, y + 0.2, -4.8))
    m = (0, y + 2.2, -12.0)
    h(weich(1.5, ei(m, (6.4, 5.2, 7.4)), ei((0, y + 0.8, -6.0), (3.0, 2.5, 2.6))), lila.mit(flecken=(wo(winkelbaender(-8.0, 3.0, 1.0, 0.7, 4.6), dunkel), wo(lambda p, n: n[..., 1] < -0.35, dunkel), flecken(1.7, 0.72, fahl, 8))))
    pelz(b.w, "hinterleib", m, (6.4, 5.2, 7.4), 2.0, 2.2, haar, ((0, (-0.7, -0.35, 0.0, 0.35, 0.7)), (1, (-0.3, 0.1)), (2, (-0.7, -0.35, 0.0, 0.4))), saat=7)
    for v in (1, -1):
        h(strang([(v * 1.0, y + 1.0, -18.6), (v * 1.4, y + 1.1, -20.4), (v * 1.7, y + 1.8, -21.6)], 0.72, 0.32), dunkel)
    # Eiersäcke, mit Seide an den Hinterleib geheftet
    for i, (x, dy, z, r) in enumerate(((3.6, -1.8, -11.0, 2.0), (-3.8, -1.6, -13.4, 2.2), (2.6, -2.2, -15.8, 1.8), (-2.4, -2.4, -9.0, 1.7), (0.2, -2.9, -13.0, 2.1))):
        e = b.k(f"sack{i + 1}", "hinterleib", (x * 0.8, y + dy + r * 1.3, z), schwingt=(0.12, 0.82, 0.8))
        eiersack(e, (x, y + dy, z), r, seide, i)
        e(strang([(x * 0.75, y + dy + r * 1.7, z), (x * 0.9, y + dy + r * 0.8, z), (x, y + dy, z)], 0.42, 0.5), seide)
    brut(b, (0, y + 6.0, -11.6), (4.6, 1.9, 5.6), 24, stoff("#d8c4a4", dunkel=0.26, hell=0.98, korn=0.3), stoff("#7c5a62", dunkel=0.16, hell=0.86, korn=0.3), 5)
    b.w.info["schau"] = 1.3
    return b.w


@art("koenigin", "Spinnenkönigin (Spinnennest)")
def koenigin() -> Wesen:
    """Schwarz mit violettem Schimmer, auf dem Haupt eine Krone aus bleichen Dornen, acht Augen wie Bernstein, auf dem gewaltigen Hinterleib die rote Sanduhr; Seidenschleier wehen ihr nach."""
    y = 9.6
    b = Bau("spinne_koenigin", y, [
        Bein((3.6, y - 0.2, 3.6), 26, 20.4, (12.6, 11.8, 10.4), (1.55, 1.30, 0.98, 0.30), 24),
        Bein((4.2, y - 0.3, 1.4), 60, 18.4, (11.6, 10.6, 9.4), (1.50, 1.26, 0.95, 0.30), 23),
        Bein((4.2, y - 0.3, -1.2), 110, 16.4, (10.4, 9.4, 8.6), (1.46, 1.22, 0.92, 0.30), 22),
        Bein((3.6, y - 0.2, -3.4), 150, 20.8, (12.8, 12.0, 10.6), (1.55, 1.30, 0.98, 0.30), 24)], weit=50)
    schwarz = stoff("#1b1622", dunkel=0.03, hell=0.78, glanz=0.85, korn=0.2)
    violett = stoff("#6a3fae", dunkel=0.14, hell=0.94, glanz=0.8, korn=0.2)
    knochen = stoff("#e4d8bc", dunkel=0.32, hell=1.0, korn=0.3)
    rot = stoff("#e01f22", dunkel=0.24, hell=0.92, glanz=0.0, eigen=0.34)
    seide = stoff("#f2eee4", dunkel=0.55, hell=1.0)
    gift = stoff("#8be04a", dunkel=0.5, hell=1.0, glanz=0.9, eigen=0.6)
    haar = stoff("#4c3a63", dunkel=0.1, hell=0.8)
    kb = weich(1.1, ei((0, y, -0.4), (4.6, 2.7, 5.2)), ei((0, y + 1.3, 3.2), (3.3, 2.7, 3.2)))
    schimmer = lambda p, n: (np.sin(p[..., 2] * 1.1 + np.abs(p[..., 0]) * 0.8) > 0.35) & (n[..., 1] > 0.15)  # noqa: E731
    b.leib(kb, schwarz.mit(flecken=(wo(schimmer, violett),)))
    # Kanten des Panzers
    for v in (1, -1):
        b.leib(strang([(v * 1.0, y + 3.7, 4.2), (v * 2.7, y + 2.9, 1.8), (v * 3.6, y + 1.6, -1.6), (v * 2.6, y + 1.4, -4.6)], 0.42, 0.30), violett)
    augen(b, [(1.05, y + 1.9, 6.1, 0.92), (2.25, y + 2.75, 4.9, 0.68), (0.52, y + 3.25, 5.4, 0.50), (0.55, y + 0.65, 6.35, 0.44), (2.35, y + 1.45, 5.35, 0.46)], glutauge("#ffb030"))
    # die Krone: ein Kranz aus Dornen rings um den Scheitel, vorn die höchsten
    kr = b.k("krone", "leib", (0, y + 3.6, 2.6))
    for i in range(9):
        w_ = math.radians(-120 + i * 30)
        l = (3.0, 3.8, 4.6, 5.6, 6.6, 5.6, 4.6, 3.8, 3.0)[i]
        px, pz = math.sin(w_) * 2.35, 2.5 + math.cos(w_) * 1.9
        aus = np.array([math.sin(w_) * 0.42, 1.0, math.cos(w_) * 0.30 - 0.18])
        a = np.array([px, y + 3.3, pz])
        kr(strang([tuple(a), tuple(a + aus * l * 0.5), tuple(a + aus * l * 0.92 + (math.sin(w_) * -0.5, l * 0.10, -0.35))], 0.62, 0.14), knochen.mit(hell=0.6 * (i % 2)))
    kr(strang([(math.sin(math.radians(a_)) * 2.5, y + 3.35, 2.5 + math.cos(math.radians(a_)) * 2.0) for a_ in range(-130, 131, 26)], 0.55, 0.55), knochen.mit(hell=-0.6))
    b.kiefer((1.5, y - 0.6, 5.2), 4.2, 1.55, schwarz.mit(flecken=(wo(lambda p, n: n[..., 2] > 0.55, violett),)), knochen, 22, klauen=1.75, gift=gift, saat=4)
    b.taster((3.1, y - 0.7, 4.6), ((1.0, 1.3, 3.8), (-0.3, -3.8, 2.4)), 0.70, schwarz, schwarz.mit(flecken=(wo(lambda p, n: p[..., 1] < y - 2.2, violett),)), None, 6)
    b.bein(lambda nr, g: schwarz.mit(flecken=(wo(lambda p, n, v=b.beine[nr - 1]: np.abs(np.abs(p[..., 0]) - v.huefte[0] - v.lang[0] - 0.3) < 1.3, violett), wo(ringe(4.0, 3.0, 0.6, 3.2), violett.mit(hell=-1.0)))) if g < 2 else schwarz, haar, (0.8, 1.0, 1.0), 0.8, saat=61)
    for nr in range(1, 5):
        def dorn(sz, x, yy, z, v):
            sz(strang([(x, yy + 0.8, z), (x + v * 0.5, yy + 3.2, z - 0.2), (x + v * 1.8, yy + 5.0, z - 0.5)], 0.72, 0.14), knochen)
            sz(kapsel((x + v * 2.6, yy + 0.7, z), (x + v * 3.6, yy + 2.6, z), 0.42, 0.13), knochen)
        knie(b, nr, dorn)
    h = b.k("hinterleib", "leib", (0, y + 0.4, -4.8))
    m = np.array([0, y + 4.0, -14.2])
    r = np.array([7.4, 6.6, 9.0])
    uhr = lambda p, n: (np.abs(p[..., 0]) < 0.62 + np.abs(p[..., 2] + 14.2) * 0.80) & (np.abs(p[..., 2] + 14.2) < 3.9) & (np.abs(n[..., 1]) > 0.35)  # noqa: E731
    rand_ = lambda p, n: (np.abs(p[..., 0]) < 1.25 + np.abs(p[..., 2] + 14.2) * 0.86) & (np.abs(p[..., 2] + 14.2) < 4.7) & (np.abs(n[..., 1]) > 0.30)  # noqa: E731
    h(weich(1.4, ei(tuple(m), tuple(r)), ei((0, y + 1.2, -6.4), (3.0, 2.6, 2.8))), schwarz.mit(flecken=(wo(uhr, rot), wo(rand_, schwarz.mit(hell=-0.5)), wo(quer(0, 2.7, 0.85, 0.7), violett))))
    for i in range(6):                                                               # zwei Reihen Dornen
        t = -0.62 + i * 0.25
        z = m[2] - t * r[2] * 1.25 - 1.0
        for v in (1, -1):
            u = (z - m[2]) / r[2]
            if abs(u) > 0.92:
                continue
            q = math.sqrt(1 - u * u)
            nx, ny = math.sin(math.radians(46)), math.cos(math.radians(46))
            p = np.array([v * nx * r[0] * q, m[1] + ny * r[1] * q, z])
            l = 3.6 - abs(i - 2) * 0.45
            h(strang([tuple(p - (v * 0.5, 0.5, 0)), tuple(p + (v * l * 0.5, l * 0.55, -l * 0.18)), tuple(p + (v * l * 0.75, l * 1.0, -l * 0.55))], 0.78, 0.15), knochen)
    for v in (1, -1):
        h(strang([(v * 1.1, y + 1.4, -22.2), (v * 1.6, y + 1.2, -24.0), (v * 1.9, y + 1.9, -25.2)], 0.80, 0.34), schwarz)
    # der Schleier: Seide, die von den Dornen und Spinnwarzen weht
    s1 = b.k("schleier", "hinterleib", (0, y + 2.4, -21.8), schwingt=(0.06, 0.90, 1.0))
    s1(kapsel((0, y + 2.4, -21.8), (0, y + 2.0, -23.2), 0.4, 0.3), seide)
    schleier(b.w, "schleier", 0, 0.0, (-24.6, y + 2.6), 7.5, 10.5, seide, 5, 1.2)
    schleier(b.w, "schleier", 2, -23.0, (0.0, y + 2.4), 7.5, 10.0, seide, 6, 1.2)
    for v, n in SEITEN:
        s2 = b.k("schleier_" + n, "hinterleib", (v * 6.6, y + 5.4, -14.0), schwingt=(0.07, 0.88, 0.9))
        s2(kapsel((v * 6.4, y + 5.6, -11.0), (v * 6.4, y + 5.6, -17.6), 0.3, 0.3), seide)
        schleier(b.w, "schleier_" + n, 0, v * 6.9, (-14.2, y + 5.8), 8.4, 9.0, seide, 7 + v, 1.0)
    b.w.info["schau"] = 1.55
    return b.w


def krieger(w: Wesen, eltern: str, m, echse=False) -> None:
    """Der Oberkörper des Spinnenritters: Brustpanzer aus Chitinplatten, Helm mit sechs glühenden Augen, Umhang aus Seide, Lanze und Schild. {@code m}: wo er aus dem Leib wächst."""
    x0, y0, z0 = m
    stahl = stoff("#3a3442", dunkel=0.06, hell=0.86, glanz=0.9, korn=0.2)
    dunkel = stoff("#19151d", dunkel=0.02, hell=0.60, glanz=0.5)
    rand_ = stoff("#8d7a56", dunkel=0.2, hell=0.96, glanz=0.8)
    rot = stoff("#d8222a", dunkel=0.24, hell=0.98, glanz=0.6, eigen=0.25)
    glut = stoff("#ff3220", dunkel=0.6, hell=1.0, eigen=0.9)
    seide = stoff("#d8d2c4", dunkel=0.42, hell=1.0)
    knochen = stoff("#cdbf9f", dunkel=0.28, hell=0.98)
    gift = stoff("#8be04a", dunkel=0.5, hell=1.0, glanz=0.9, eigen=0.6)
    fein = w.info["feiner"]
    r = w.k("rumpf", eltern, (x0, y0, z0))
    fein["rumpf"] = 2
    r(weich(0.9, ei((0, y0 + 2.0, z0), (2.5, 2.8, 2.0)), ei((0, y0 + 6.2, z0 + 0.2), (3.9, 3.2, 2.5)), ei((0, y0 + 8.4, z0), (3.3, 1.5, 2.1))), stahl.mit(flecken=(wo(lambda p, n: ((p[..., 1] - y0) % 2.3) < 0.36, dunkel),)))
    r(strang([(0, y0 + 9.0, z0 + 2.2), (0, y0 + 5.6, z0 + 2.9), (0, y0 + 1.6, z0 + 2.2)], 0.42, 0.34), rand_)
    for v in (1, -1):                                                                # Rippen wie Spinnenbeine, die sich um die Brust legen (bei der Echse: drei breite Spangen)
        for i in range(3):
            if echse:
                r(ei((v * 1.7, y0 + 7.4 - i * 2.1, z0 + 2.35 - 0.2 * i), (1.5, 0.55, 0.55)), rand_)
                continue
            yy = y0 + 7.6 - i * 2.1
            r(strang([(v * 0.4, yy, z0 + 2.75), (v * 2.2, yy + 0.45, z0 + 2.35), (v * 3.6, yy - 0.1, z0 + 0.6)], 0.40, 0.24), rand_)
    k = w.k("haupt", "rumpf", (0, y0 + 9.4, z0))
    fein["haupt"] = 2
    ky = y0 + 12.3
    k(weich(0.6, ei((0, ky, z0), (2.25, 2.7, 2.45)), ei((0, ky - 1.3, z0 + 1.0), (1.7, 1.7, 1.9))), stahl)
    k(ohne(ei((0, ky - 0.1, z0 + 0.2), (2.4, 2.9, 2.6)), lambda p: 0.18 - np.abs(p[..., 1] - (ky + 0.9)), lambda p: p[..., 2] * 0 + (z0 + 0.4) - p[..., 2]), dunkel)
    for ex, ey, er in ((0.85, 0.75, 0.55),) if echse else ((0.62, 0.55, 0.42), (1.30, 0.95, 0.34), (0.42, 1.55, 0.28)):
        for v in (1, -1):
            k(kugel((v * ex, ky + ey - 0.35, z0 + 2.45 - ex * 0.35), er), glut, wichtig=3)
    for v in (1, -1):                                                                # Kiefer am Helm, darüber geschwungene Hörner wie Klauen
        k(strang([(v * 1.0, ky - 2.0, z0 + 2.2), (v * 1.3, ky - 3.2, z0 + 3.0), (v * 0.35, ky - 4.1, z0 + 2.9)], 0.50, 0.15), knochen)
        k(strang([(v * 1.6, ky + 1.7, z0 + 0.2), (v * 3.0, ky + 3.4, z0 - 0.4), (v * 3.1, ky + 5.8, z0 + 0.5), (v * 2.1, ky + 7.0, z0 + 1.5)], 0.62, 0.14), knochen)
    k(strang([(0, ky + 2.6, z0 + 1.4), (0, ky + 3.6, z0 - 0.6), (0, ky + 2.2, z0 - 2.6)], 0.45, 0.25), rand_)
    # Umhang
    u = w.k("umhang", "rumpf", (0, y0 + 8.6, z0 - 2.0), schwingt=(0.08, 0.88, 1.0))
    u(kapsel((-2.6, y0 + 8.8, z0 - 2.1), (2.6, y0 + 8.8, z0 - 2.1), 0.55, 0.55), seide)
    schleier(w, "umhang", 2, z0 - 2.6, (0.0, y0 + 8.8), 7.0, 12.0, seide, 11, 2.2)
    schleier(w, "umhang", 2, z0 - 2.9, (0.3, y0 + 8.8), 6.2, 10.0, seide, 12, 1.6)
    # Arme (hängend gebaut, Hände nach vorn)
    for v, n in SEITEN:
        s = (v * 4.0, y0 + 8.2, z0)
        o = w.k("arm_" + n, "rumpf", s)
        el = (v * 4.7, y0 + 3.9, z0 - 0.2)
        o(weich(0.5, kugel(s, 1.55), kapsel(s, el, 1.15, 0.95)), stahl.mit(flecken=(wo(lambda p, q: ((p[..., 1] - y0) % 1.7) < 0.3, dunkel),)))
        for i in range(3):                                                           # Schulterplatten mit Klauen
            a = np.array([v * (3.6 + i * 0.7), y0 + 9.6 - i * 0.7, z0])
            o(ei(tuple(a), (1.6 - i * 0.15, 0.62, 1.9 - i * 0.2)), stahl.mit(hell=0.8 - 0.8 * i))
        o(strang([(v * 4.4, y0 + 9.6, z0), (v * 6.2, y0 + 11.2, z0 - 0.4), (v * 7.0, y0 + 13.4, z0 - 0.2)], 0.62, 0.14), knochen)
        h = (v * 4.7, y0 + 3.4, z0 + 4.6)
        un = w.k("unterarm_" + n, "arm_" + n, el)
        un(weich(0.4, kapsel(el, h, 0.95, 0.80), kugel(el, 1.05)), stahl.mit(flecken=(wo(lambda p, q: ((p[..., 2] - z0) % 1.6) < 0.3, dunkel),)))
        un(strang([(v * 5.3, el[1] - 0.2, z0 - 0.4), (v * 6.0, el[1] - 0.6, z0 - 1.9), (v * 5.8, el[1] - 0.2, z0 - 3.0)], 0.5, 0.14), knochen)
        un(kugel(h, 0.95), dunkel)
        if n == "r":
            w_ = w.k("waffe", "unterarm_r", h)
            fein["waffe"] = 2
            holz = stoff("#2c2230", dunkel=0.05, hell=0.75, korn=0.4)
            hx, hy, hz = h
            w_(kapsel((hx, hy, hz - 13.0), (hx, hy, hz + 17.0), 0.55, 0.50), holz.mit(flecken=(wo(lambda p, q: ((p[..., 2] + p[..., 0] * 0.8) % 2.8) < 0.7, seide.mit(hell=-1.0)),)))
            w_(kristall((hx, hy, hz + 16.0), (0, 0, 1), 9.0, 0.95, 4, 0.75), stahl.mit(hell=2.0))
            for i in range(3):                                                       # Widerhaken
                for sx, sy in ((1, 0), (-1, 0), (0, 1)) if i else ((1, 0), (-1, 0)):
                    z1 = hz + 20.0 - i * 2.4
                    w_(kapsel((hx + sx * 0.4, hy + sy * 0.4, z1), (hx + sx * 1.7, hy + sy * 1.7, z1 - 2.0), 0.34, 0.13), knochen)
            w_(kugel((hx, hy, hz + 15.4), 0.95), rand_)
            w_(kugel((hx, hy, hz + 24.4), 0.40), gift, wichtig=3)
            w_(kapsel((hx, hy, hz - 13.0), (hx, hy, hz - 15.5), 0.6, 0.15), stahl)
        else:
            sc = w.k("schild", "unterarm_l", h)
            fein["schild"] = 2
            hx, hy, hz = h
            c = np.array([hx + 1.7, hy + 0.2, hz - 0.6])
            form = lambda p, c=c: np.maximum(np.hypot((p[..., 2] - c[2]) / 4.3, (p[..., 1] - c[1]) / np.where(p[..., 1] > c[1], 5.0, 7.0)) * 4.6 - 4.6, np.abs(p[..., 0] - c[0] + 0.05 * ((p[..., 2] - c[2]) ** 2 + (p[..., 1] - c[1]) ** 2)) - 0.55)  # noqa: E731
            uhr = lambda p, q, c=c: (np.abs(p[..., 2] - c[2]) < 0.35 + np.abs(p[..., 1] - c[1]) * 0.62) & (np.abs(p[..., 1] - c[1]) < 3.0) & (q[..., 0] > 0.3)  # noqa: E731
            kante = lambda p, q, c=c: np.hypot((p[..., 2] - c[2]) / 4.3, (p[..., 1] - c[1]) / np.where(p[..., 1] > c[1], 5.0, 7.0)) > 0.86  # noqa: E731
            sc(form, stahl.mit(flecken=(wo(uhr, rot), wo(kante, rand_))))


@art("ritter", "Spinnenritter (Spinnennest)")
def ritter() -> Wesen:
    """Halb Ritter, halb Spinne: ein schwarzer, gepanzerter Leib auf acht Beinen, darauf der Krieger mit Lanze und Schild."""
    y = 9.0
    b = Bau("spinne_ritter", y, [
        Bein((3.2, y - 0.3, 3.0), 30, 16.8, (10.4, 9.4, 8.4), (1.42, 1.25, 0.95, 0.34), 20),
        Bein((3.7, y - 0.4, 1.1), 66, 15.8, (9.8, 8.8, 7.8), (1.38, 1.20, 0.92, 0.34), 20),
        Bein((3.7, y - 0.4, -1.1), 109, 15.0, (9.4, 8.4, 7.6), (1.36, 1.18, 0.90, 0.34), 20),
        Bein((3.1, y - 0.3, -3.0), 147, 18.4, (11.0, 10.2, 9.2), (1.42, 1.25, 0.95, 0.34), 20)], weit=46)
    schwarz = stoff("#201b26", dunkel=0.03, hell=0.74, glanz=0.8, korn=0.2)
    stahl = stoff("#3a3442", dunkel=0.06, hell=0.88, glanz=0.9, korn=0.2)
    rand_ = stoff("#8d7a56", dunkel=0.2, hell=0.96, glanz=0.8)
    rot = stoff("#d8222a", dunkel=0.24, hell=0.92, glanz=0.0, eigen=0.3)
    knochen = stoff("#cdbf9f", dunkel=0.28, hell=0.98)
    haar = stoff("#453c50", dunkel=0.08, hell=0.78)
    b.leib(weich(1.0, ei((0, y, -0.4), (4.1, 2.5, 4.6)), ei((0, y + 0.6, 2.8), (2.8, 2.1, 2.8))), schwarz)
    for i, z in enumerate((3.4, 1.0, -1.4, -3.6)):                                   # Panzerschienen über dem Rücken
        rr = (2.9, 4.0, 4.4, 3.6)[i]
        b.leib(schnitt(ei((0, y + 0.4, z), (rr, 2.75, 1.75)), lambda p: (y + 0.5) - p[..., 1]), stahl.mit(flecken=(wo(lambda p, n, z=z: p[..., 2] > z + 0.9, rand_),)))
    augen(b, [(0.95, y + 1.15, 5.2, 0.66), (1.9, y + 1.75, 4.1, 0.50), (0.45, y + 0.1, 5.45, 0.32), (1.55, y + 0.15, 5.0, 0.32)], glutauge("#ff3a2a"))
    b.kiefer((1.05, y - 0.8, 4.4), 3.0, 1.05, stahl, KLAUE.mit(hell=1.0), 18, klauen=1.2, gift=stoff("#8be04a", dunkel=0.5, hell=1.0, glanz=0.9, eigen=0.6), saat=4)
    b.taster((2.3, y - 0.7, 3.9), ((0.8, 0.9, 2.8), (-0.2, -3.0, 1.6)), 0.70, schwarz, stahl, None, 6)
    b.bein(lambda nr, g: schwarz, haar, (0.7, 0.9, 1.0), 0.7, saat=71)
    for nr, bn in enumerate(b.beine, 1):                                             # Schienen an den Beinen
        for v, n in SEITEN:
            x = v * bn.huefte[0]
            yy, z = bn.huefte[1], bn.huefte[2]
            la, lb = bn.lang[0], bn.lang[1]
            o, m_ = b.w.knochen[f"o_{n}{nr}"].szene, b.w.knochen[f"m_{n}{nr}"].szene
            oben = lambda p, yy=yy: (yy - 0.1) - p[..., 1]  # noqa: E731
            o(schnitt(kapsel((x + v * la * 0.25, yy + 0.25, z), (x + v * la * 0.86, yy + 0.25, z), 1.75, 1.65), oben), stahl.mit(flecken=(wo(lambda p, q, x1=x + v * la * 0.80: np.abs(p[..., 0] - x1) < 0.55, rand_),)))
            m_(schnitt(kapsel((x + v * (la + lb * 0.10), yy + 0.2, z), (x + v * (la + lb * 0.72), yy + 0.2, z), 1.60, 1.25), oben), stahl.mit(hell=0.5))
            m_(strang([(x + v * la, yy + 1.0, z), (x + v * (la + 0.6), yy + 3.0, z), (x + v * (la + 1.6), yy + 4.4, z)], 0.66, 0.14), knochen)
    h = b.k("hinterleib", "leib", (0, y + 0.2, -4.4))
    m = np.array([0, y + 1.8, -10.8])
    uhr = lambda p, n: (np.abs(p[..., 0]) < 0.45 + np.abs(p[..., 2] + 10.8) * 0.72) & (np.abs(p[..., 2] + 10.8) < 2.9) & (n[..., 1] > 0.3)  # noqa: E731
    h(weich(1.3, ei(tuple(m), (5.0, 4.2, 6.2)), ei((0, y + 0.6, -5.6), (2.6, 2.2, 2.2))), schwarz.mit(flecken=(wo(uhr, rot),)))
    for i, z in enumerate((-7.4, -9.6, -12.2, -14.6)):                               # überlappende Platten an den Seiten
        for v in (1, -1):
            rr = (3.6, 4.8, 4.9, 3.8)[i]
            h(schnitt(ei((v * 0.9, m[1] + 0.2, z), (rr, 4.3 * (0.86, 1.0, 1.0, 0.82)[i], 1.6)), lambda p, v=v: 1.9 - p[..., 0] * v), stahl.mit(flecken=(wo(lambda p, n, z=z: p[..., 2] < z - 0.8, rand_),)))
    for v in (1, -1):
        h(strang([(v * 0.9, y + 0.8, -16.4), (v * 1.3, y + 0.7, -18.0), (v * 1.5, y + 1.3, -19.0)], 0.62, 0.28), schwarz)
    krieger(b.w, "leib", (0, y + 1.6, 1.6))
    b.w.info["schau"] = 1.5
    return b.w


# ------------------------------------------------------------------ die Leere

def _galaxie(m, r, arme=2, dreh=2.6):
    """Zwei leuchtende Arme einer Spirale, von oben gesehen, um den Punkt m."""
    def f(p, n):
        x, z = p[..., 0] - m[0], p[..., 2] - m[2]
        d = np.hypot(x, z)
        w = np.arctan2(z, x) * arme / 2 - d * dreh / r * 2.0
        return (n[..., 1] > 0.12) & (np.abs(np.sin(w)) < 0.34 - 0.18 * d / r) & (d < r)
    return f


def _sterne(zelle, anteil, saat=0):
    """Verstreute einzelne Sterne."""
    def f(p, n):
        q = np.floor(p / zelle)
        h = np.sin(q[..., 0] * 127.1 + q[..., 1] * 311.7 + q[..., 2] * 74.7 + saat) * 43758.5453
        return (h - np.floor(h)) < anteil
    return f


def _sternspinne(name: str, y: float, beine, gross: bool) -> Bau:
    b = Bau(name, y, beine, weit=48 if gross else 36)
    nacht = stoff("#161a44", dunkel=0.05, hell=0.80, glanz=0.6, korn=0.3)
    tief = stoff("#0c0d24", dunkel=0.02, hell=0.55, glanz=0.5)
    violett = stoff("#5a3fb0", dunkel=0.14, hell=0.95, glanz=0.6)
    stern = stoff("#e8f4ff", dunkel=0.85, hell=1.0, eigen=0.95)
    blau = stoff("#6fc0ff", dunkel=0.6, hell=1.0, eigen=0.85)
    rosa = stoff("#d79bff", dunkel=0.6, hell=1.0, eigen=0.8)
    kristall_ = stoff("#a9d4ff", dunkel=0.42, hell=1.0, glanz=1.0, eigen=0.42)
    g = 1.0 if gross else 0.72
    b.leib(weich(1.0 * g, ei((0, y, -0.4 * g), (4.3 * g, 2.5 * g, 4.6 * g)), ei((0, y + 0.9 * g, 2.9 * g), (3.0 * g, 2.3 * g, 2.9 * g))), nacht.mit(flecken=(wo(_sterne(0.55, 0.045, 3), stern), wo(lambda p, n: (np.sin(p[..., 2] * 0.9 + np.abs(p[..., 0]) * 1.1) > 0.72) & (n[..., 1] > 0.1), violett), wo(lambda p, n: n[..., 1] < -0.4, tief))))
    augen_ = [(1.0 * g, y + 1.7 * g, 5.5 * g, 0.80 * g), (2.05 * g, y + 2.5 * g, 4.3 * g, 0.62 * g), (0.48 * g, y + 0.6 * g, 5.85 * g, 0.42 * g), (1.75 * g, y + 0.9 * g, 5.2 * g, 0.42 * g)]
    for x, yy, z, r in augen_:
        for v in (1, -1):
            b.leib(kugel((v * x, yy, z), r), stern if r > 0.5 * g else blau, wichtig=3)
    return b, nacht, tief, violett, stern, blau, rosa, kristall_


@art("sternweberin", "Sternenweberin (Leere)")
def sternweberin() -> Wesen:
    """Der Nachthimmel als Spinne: tiefblau, von Sternen übersät, auf dem Hinterleib dreht sich eine Galaxie, Kristalle wachsen aus dem Rücken, die Beine sind Sternbilder."""
    y = 9.4
    beine = [Bein((3.4, y - 0.2, 3.4), 26, 20.6, (12.8, 11.8, 10.6), (1.25, 1.05, 0.80, 0.28), 24),
             Bein((4.0, y - 0.3, 1.3), 60, 18.6, (11.8, 10.6, 9.6), (1.20, 1.02, 0.78, 0.28), 23),
             Bein((4.0, y - 0.3, -1.2), 110, 16.8, (10.6, 9.6, 8.8), (1.18, 1.00, 0.76, 0.28), 22),
             Bein((3.4, y - 0.2, -3.2), 150, 21.0, (13.0, 12.0, 10.8), (1.25, 1.05, 0.80, 0.28), 24)]
    b, nacht, tief, violett, stern, blau, rosa, kr = _sternspinne("spinne_sternweberin", y, beine, True)
    b.kiefer((1.3, y - 0.7, 4.8), 3.8, 1.35, nacht, kr, 20, klauen=1.55, gift=blau, saat=4)
    b.taster((2.8, y - 0.7, 4.2), ((1.0, 1.2, 3.4), (-0.3, -3.4, 2.2)), 0.80, nacht, violett, None, 6)
    # die Beine: dunkel, darauf eine leuchtende Linie mit Sternen an den Gelenken
    linie = lambda nr: (lambda p, n, z=beine[nr - 1].huefte[2]: (n[..., 1] > 0.6) & (np.abs(p[..., 2] - z) < 0.30))  # noqa: E731
    b.bein(lambda nr, g: nacht.mit(flecken=(wo(_sterne(0.5, 0.055, 9), stern), wo(linie(nr), blau))) if g < 2 else tief.mit(flecken=(wo(linie(nr), blau),)), None, saat=81)
    for nr in range(1, 5):
        def gelenk(sz, x, yy, z, v):
            sz(kugel((x, yy + 0.35, z), 1.25), stern, wichtig=2)
            sz(kristall((x, yy + 0.8, z), (v * 0.3, 1.0, 0.0), 3.6, 0.70, 6, 0.6), kr)
        knie(b, nr, gelenk)
    h = b.k("hinterleib", "leib", (0, y + 0.3, -4.6))
    m = np.array([0, y + 3.4, -13.6])
    r = np.array([7.2, 6.2, 8.6])
    kern = lambda p, n: (np.hypot(p[..., 0], p[..., 2] - m[2]) < 1.35) & (n[..., 1] > 0.2)  # noqa: E731
    h(weich(1.4, ei(tuple(m), tuple(r)), ei((0, y + 1.0, -6.2), (2.9, 2.5, 2.7))), nacht.mit(flecken=(wo(kern, stern), wo(_galaxie(m, 7.0), blau), wo(_galaxie(m + (0.5, 0, 0.4), 7.6), rosa.mit(hell=-0.6)), wo(_sterne(0.55, 0.06, 5), stern), wo(lambda p, n: n[..., 1] < -0.45, tief))))
    rng = random.Random(3)
    for i, (w_, u, l) in enumerate(((60, 0.5, 5.2), (-60, 0.5, 5.2), (75, 0.05, 6.4), (-75, 0.05, 6.4), (68, -0.45, 5.0), (-68, -0.45, 5.0), (40, 0.78, 3.6), (-40, 0.78, 3.6))):
        q = math.sqrt(1 - u * u)
        nx, ny = math.sin(math.radians(w_)), math.cos(math.radians(w_))
        p = m + np.array([nx * r[0] * q * 0.94, ny * r[1] * q * 0.94, u * r[2]])
        d = np.array([nx, ny + 0.45, u * 0.3 - 0.2])
        h(kristall(tuple(p), tuple(d), l, 1.05, 6, 0.4), kr, wichtig=1)
        h(kristall(tuple(p + (rng.uniform(-1, 1), 0, 1.3)), tuple(d + (0, 0.2, 0.3)), l * 0.55, 0.70, 6, 0.4), kr)
    for v in (1, -1):
        h(strang([(v * 1.0, y + 1.2, -21.2), (v * 1.5, y + 1.0, -23.0), (v * 1.7, y + 1.6, -24.2)], 0.74, 0.32), violett)
        h(kugel((v * 1.7, y + 1.7, -24.4), 0.55), stern, wichtig=2)
    f = b.k("faeden", "hinterleib", (0, y + 1.4, -23.6), schwingt=(0.06, 0.90, 1.0))
    licht = stoff("#cfe8ff", dunkel=0.85, hell=1.0, eigen=0.9)
    f(kapsel((0, y + 1.4, -23.6), (0, y - 5.5, -24.8), 0.18, 0.12), licht)
    schleier(b.w, "faeden", 0, 0.0, (-25.0, y + 1.6), 5.0, 9.0, licht, 5, 0.8)
    schleier(b.w, "faeden", 2, -24.4, (0.0, y + 1.6), 5.0, 8.4, licht, 6, 0.8)
    b.w.info["schau"] = 1.5
    return b.w


@art("sternling", "Sternspinnling (Leere)")
def sternling() -> Wesen:
    """Ein Splitter Nachthimmel auf acht dünnen Beinen."""
    y = 6.6
    beine = [Bein((2.3, y - 0.2, 2.2), 30, 13.4, (8.0, 7.4, 6.6), (0.74, 0.64, 0.50, 0.26), 20),
             Bein((2.7, y - 0.3, 0.8), 66, 12.4, (7.4, 6.8, 6.0), (0.72, 0.62, 0.48, 0.26), 20),
             Bein((2.7, y - 0.3, -0.8), 109, 11.6, (7.0, 6.4, 5.8), (0.70, 0.60, 0.48, 0.26), 20),
             Bein((2.3, y - 0.2, -2.2), 147, 14.4, (8.6, 8.0, 7.0), (0.74, 0.64, 0.50, 0.26), 20)]
    b, nacht, tief, violett, stern, blau, rosa, kr = _sternspinne("spinne_sternling", y, beine, False)
    b.w.info["feiner"] = {"leib": 2}
    b.kiefer((0.8, y - 0.6, 3.5), 1.8, 0.70, nacht, kr, 18, klauen=0.8, saat=4)
    b.taster((1.8, y - 0.5, 3.0), ((0.6, 0.6, 1.8), (-0.2, -1.9, 1.2)), 0.44, nacht, violett, None, 6)
    b.bein(lambda nr, g: nacht.mit(flecken=(wo(lambda p, n, z=beine[nr - 1].huefte[2]: (n[..., 1] > 0.6) & (np.abs(p[..., 2] - z) < 0.30), blau),)), None, saat=91)
    for nr in range(1, 5):
        knie(b, nr, lambda sz, x, yy, z, v: sz(kugel((x, yy + 0.2, z), 0.85), stern, wichtig=2))
    h = b.k("hinterleib", "leib", (0, y + 0.1, -2.8))
    m = np.array([0, y + 1.4, -7.4])
    h(weich(1.0, ei(tuple(m), (3.9, 3.4, 4.5)), ei((0, y + 0.4, -3.6), (1.8, 1.6, 1.5))), nacht.mit(flecken=(wo(_galaxie(m, 3.8), blau), wo(_sterne(0.55, 0.08, 5), stern))))
    for w_, u, l in ((55, 0.3, 2.8), (-55, 0.3, 2.8), (62, -0.4, 2.4), (-62, -0.4, 2.4)):
        q = math.sqrt(1 - u * u)
        nx, ny = math.sin(math.radians(w_)), math.cos(math.radians(w_))
        h(kristall(tuple(m + np.array([nx * 3.6 * q, ny * 3.1 * q, u * 4.5])), (nx, ny + 0.4, -0.2), l, 0.62, 6, 0.4), kr)
    return b.w


if __name__ == "__main__":
    if len(sys.argv) == 3:
        sys.argv += list(NEST)
    main()
