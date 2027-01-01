"""
Bewegungen der Wale (wal.py): Die Fluke schlägt auf und ab, die Welle läuft vom Leib nach hinten, die Brustflossen steuern. Dazu Blas, Abtauchen mit erhobener Fluke, Sprung,
Flukenschlag, Winken mit der langen Flosse, Gesang, Spähen und der Biss des Schwertwals.

Wohin der ganze Wal zeigt (steil hinauf, auf dem Rücken), dreht im Spiel das Wesen selbst (WhaleEntity); hier biegt sich nur der Leib.

    python3 wal_clips.py bogen AUS.jpg [ART]          Schlüsselbilder aller Bewegungen
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from bewegung import Clip, Haltung, bogen_, kf, nach  # noqa: E402
from wal import ARTEN  # noqa: E402

# Wie kräftig die Art schlägt, wie weit das Maul aufgeht, wie beweglich die Brustflossen sind, ob der Kehlsack sich füllt
ART = {"buckelwal": (1.0, 30.0, 1.0, True), "pottwal": (0.85, 52.0, 0.6, False), "blauwal": (0.8, 26.0, 0.7, True), "schwertwal": (1.2, 27.0, 0.9, False), "narwal": (1.1, 0.0, 0.8, False)}
SEITEN = ((1, "l"), (-1, "r"))


def wedel(h: Haltung, ph: float, k: float) -> None:
    """Der Schlag der Fluke; ``ph`` 0–1. Die Welle läuft nach hinten, die Fluke selbst hinkt nach und drückt das Wasser fort."""
    f = 2 * math.pi * ph
    h.schieb("leib", 0, -1.3 * k * math.sin(f - 1.0), 0)
    h.dreh("leib", -2.3 * k * math.sin(f + 0.5))
    h.dreh("huefte", 5.0 * k * math.sin(f))
    h.dreh("schwanz", 8.5 * k * math.sin(f - 0.7))
    h.dreh("stiel", 10.5 * k * math.sin(f - 1.25))
    h.dreh("fluke", 21.0 * k * math.sin(f - 2.6))


def flossen(h: Haltung, heben: float, streichen: float = 0.0, drehen: float = 0.0, links: float = 1.0, rechts: float = 1.0) -> None:
    """Brustflossen: ``heben`` führt sie seitlich hinauf, ``streichen`` nach hinten, ``drehen`` kippt ihr Blatt."""
    for s, n in SEITEN:
        g = links if s > 0 else rechts
        h.dreh("flosse_" + n, drehen * g, s * streichen * g, s * heben * g)


def alle(name: str) -> tuple:
    w = ARTEN[name][0]()
    k, maul, fl, sack = ART[name]

    def offen(h, g):
        """Das Maul, ``g`` 0–1; bei den Furchenwalen bläht sich die Kehle."""
        h.dreh("kiefer", maul * g)
        if sack:
            h.gross("kiefer", 1 + 0.10 * g, 1 + 0.30 * g, 1.0)

    def schwimmen(h):
        ph = h.t / h.dauer
        wedel(h, ph, k)
        flossen(h, (5 * math.sin(2 * math.pi * (ph - 0.2)) - 3) * fl, 6 * fl, 5 * fl * math.sin(2 * math.pi * ph))

    def ruhe(h):
        wedel(h, 0.25 * 0 + h.t / h.dauer * 2, 0.22 * k)
        flossen(h, h.welle(0.25) * 7 * fl, h.welle(0.25, 0.3) * 5 * fl, h.welle(0.25, 0.15) * 7 * fl)

    def blas(h):
        t = h.t
        a = kf(t, (0, 0.0), (7, 1.0, "a"), (16, 0.7), (34, 0.0))
        h.dreh("leib", -5 * a)
        h.dreh("huefte", -4 * a)
        h.dreh("schwanz", 3 * a)
        v = kf(t, (0, 0.0), (5, -1.0, "a"), (11, -1.0), (20, 1.0), (36, 0.0))                     # er stößt die Luft aus, dann atmet er tief ein
        h.gross("leib", 1 + 0.016 * v, 1 + 0.016 * v, 1.0)
        flossen(h, -6 * a * fl, 4 * a)

    def abtauchen(h):
        t = h.t
        rund = kf(t, (0, 0.0), (22, 1.0), (40, 0.25), (60, 0.0))
        hoch = kf(t, (14, 0.0), (44, 1.0), (62, 1.0), (88, 0.0))
        h.dreh("leib", 7 * rund)
        h.dreh("huefte", -9 * rund + 15 * hoch)
        h.dreh("schwanz", -12 * rund + 24 * hoch)
        h.dreh("stiel", -10 * rund + 25 * hoch)
        h.dreh("fluke", kf(t, (0, 0), (24, 14), (44, -24), (62, 16), (88, 0)))                    # die Fluke steht über dem Wasser und neigt sich
        flossen(h, -10 * hoch * fl, 16 * hoch * fl)

    def sprung(h):
        t = h.t
        a = kf(t, (0, 0.0), (9, 1.0, "a"), (36, 0.9), (58, 0.0))
        h.dreh("leib", -6 * a)
        h.dreh("huefte", 9 * a)
        h.dreh("schwanz", 11 * a + 4 * nach(t, 9, 1.6, 0.05))
        h.dreh("stiel", 9 * a + 6 * nach(t, 9, 1.6, 0.05))
        h.dreh("fluke", -12 * a + 10 * nach(t, 9, 1.6, 0.05))
        auf = kf(t, (3, 0.0), (15, 1.0, "a"), (34, 0.85), (54, 0.0))
        flossen(h, 60 * auf * max(0.55, fl), -8 * auf, -12 * auf, rechts=0.78)
        offen(h, 0.12 * a)

    def schlag(h):
        t = h.t
        a = kf(t, (0, 0.0), (17, 1.0), (22, -0.55, "e"), (30, -0.2), (46, 0.0))
        h.dreh("leib", 5 * a)
        h.dreh("huefte", 13 * a)
        h.dreh("schwanz", 23 * a)
        h.dreh("stiel", 22 * a + 5 * nach(t, 22, 2.4, 0.12))
        h.dreh("fluke", kf(t, (0, 0), (15, -14), (19, -26), (23, 20, "e"), (46, 0)))
        flossen(h, -7 * max(0.0, a) * fl, 8 * max(0.0, a) * fl)

    def winken(h):                                                                                # auf der Seite liegend: die lange Flosse hebt sich und klatscht, zweimal
        t = h.t
        a = kf(t, (0, 0.0), (20, 1.0), (30, 1.06), (36, -0.1, "e"), (44, 0.1), (62, 1.0), (70, 1.05), (76, -0.12, "e"), (100, 0.0))
        h.dreh("flosse_l", -10 * bogen_(t / 100), 0, 86 * a)
        h.dreh("flosse_r", 0, 0, -14 * bogen_(t / 100))
        wedel(h, t / 100 * 2, 0.3 * k)

    def fressen(h):                                                                               # mit offenem Maul durch den Schwarm
        g = kf(h.t, (0, 0.0), (13, 1.0, "a"), (26, 0.95), (40, 0.0), (48, 0.0))
        offen(h, g)
        h.dreh("leib", -7 * g)
        h.dreh("huefte", 6 * g)
        h.dreh("schwanz", 7 * g)
        flossen(h, 16 * g * fl, -6 * g)

    def singen(h):                                                                                # er hängt still im Wasser und wiegt sich
        wedel(h, h.t / h.dauer, 0.16 * k)
        h.dreh("leib", h.welle(0.1) * 1.6, h.welle(0.1, 0.2) * 2.2, 0)
        flossen(h, 12 * fl + h.welle(0.2) * 9 * fl, h.welle(0.2, 0.25) * 8 * fl, h.welle(0.2, 0.1) * 9 * fl)
        h.gross("leib", 1 + 0.008 * h.welle(0.4), 1 + 0.008 * h.welle(0.4), 1.0)

    def spaehen(h):                                                                               # aufrecht im Wasser, der Kopf schaut heraus: die Flossen halten ihn
        wedel(h, h.t / h.dauer * 3, 0.5 * k)
        flossen(h, 24 * fl + h.welle(0.8) * 10 * fl, h.welle(0.8, 0.25) * 9, h.welle(0.8) * 8)
        h.dreh("leib", h.welle(0.2) * 3)

    def fechten(h):                                                                               # zwei Narwale kreuzen die Stoßzähne
        t = h.t
        a = bogen_(t / h.dauer) ** 0.5
        h.dreh("leib", -6 * a + 4 * a * math.sin(t * 0.33), 10 * a * math.sin(t * 0.21), 8 * a * math.sin(t * 0.21 + 0.8))
        h.dreh("huefte", 3 * a, -7 * a * math.sin(t * 0.21 - 0.3))
        h.dreh("schwanz", 4 * a * math.sin(t * 0.3), -7 * a * math.sin(t * 0.21 - 0.7))
        flossen(h, 14 * a, 0, 8 * a * math.sin(t * 0.4))

    def biss(h):
        t = h.t
        offen(h, kf(t, (0, 0.0), (6, 1.0, "a"), (9, 0.0, "e"), (16, 0.0)))
        h.dreh("leib", kf(t, (0, 0), (6, -8, "a"), (9, 6, "e"), (16, 0)), 0, kf(t, (0, 0), (8, 9), (16, 0)))
        h.dreh("huefte", kf(t, (0, 0), (6, 9), (10, -8), (16, 0)))
        h.dreh("schwanz", kf(t, (0, 0), (6, 12), (11, -12), (16, 0)))

    def treffer(h):
        a = kf(h.t, (0, 1.0), (4, -0.5), (12, 0.0))
        h.dreh("leib", 3 * a, 4 * a, 5 * a)
        h.dreh("huefte", -6 * a, -6 * a)
        h.dreh("schwanz", -9 * a, -6 * a)
        offen(h, 0.2 * bogen_(h.t / 12))

    def tod(h):                                                                                   # er dreht sich langsam auf die Seite und sinkt, die Flossen hängen
        t = h.t
        a = kf(t, (0, 0.0), (90, 1.0))
        h.dreh("leib", -6 * a, 0, 152 * a)
        h.dreh("huefte", 10 * a, 0, 0)
        h.dreh("schwanz", 13 * a)
        h.dreh("stiel", 12 * a)
        h.dreh("fluke", 16 * a)
        flossen(h, 20 * a, 14 * a)
        offen(h, 0.3 * a)
        h.glut = 1.0

    clips = [Clip("ruhe", 160, True, ruhe), Clip("schwimmen", 80, True, schwimmen), Clip("blas", 36, False, blas), Clip("abtauchen", 90, False, abtauchen),
             Clip("sprung", 60, False, sprung), Clip("schlag", 46, False, schlag, marken={"treffer": 22}), Clip("treffer", 12, False, treffer), Clip("tod", 100, False, tod)]
    if name in ("buckelwal", "blauwal"):
        clips += [Clip("singen", 200, True, singen)]
    if name == "buckelwal":
        clips += [Clip("winken", 100, False, winken, marken={"eins": 36, "zwei": 76})]
    if maul:
        clips += [Clip("fressen", 48, False, fressen)]
    if name in ("schwertwal", "narwal"):
        clips += [Clip("spaehen", 120, True, spaehen)]
    if name == "narwal":
        clips += [Clip("fechten", 90, False, fechten)]
    if name == "schwertwal":
        clips += [Clip("biss", 16, False, biss, marken={"treffer": 8})]
    return w, {c.name: c for c in clips}


# Wohin sich der Leib beim Blicken biegt: Er hat keinen Hals, aber in der Kurve legt sich der Schwanz herum (WhaleRenderer gibt die Kurve als Blick)
BLICK = {"huefte": (0.30, 0.0), "schwanz": (0.35, 0.0), "stiel": (0.30, 0.0)}


def bogen(aus: str, arten) -> None:
    from ansehen import bogen as tafel
    from gestalt import netz
    from wal import unter_wasser
    bilder, namen = [], []
    for a in arten:
        w, clips = alle(a)
        nz = netz(w, fein=1.0)
        L = w.info["laengen"][0]
        for c in clips.values():
            for u in ((0.0, 0.25, 0.5, 0.75) if c.schleife else (0.18, 0.38, 0.58, 0.8)):
                h = c.haltung(w, c.dauer * u)
                bilder.append(unter_wasser(nz, L, (460, 250), 74, 6, 1.06, h.pose(), saat=3))
                namen.append(f"{c.name} {c.dauer * u:.0f}")
    tafel(bilder, 4, aus, namen)


if __name__ == "__main__":
    bogen(sys.argv[2], sys.argv[3:] or ["buckelwal"])
