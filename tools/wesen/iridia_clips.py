"""
Die Bewegungen von Iridia in ihren drei Gestalten (iridia.py, iridia_raupe.py). Zeiten in Ticks.

  falter   schweben, gleiten, augen (die Flügel öffnen sich, die Augen glühen), sturm, spinnen, schwarm, heben, sturz, krallen, treffer, schlupf, tod
  raupe    ruhe, kriechen, aufrichten, biss, spucken, borsten, rollen, benommen, treffer, spinnen
  puppe    haengen, pochen, treffer, reissen

    python3 iridia_clips.py bogen AUS.jpg falter [CLIP …]
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from bewegung import Clip, Haltung, bogen_, kf, nach, sanft  # noqa: E402,F401

SEITEN = ((1, "l"), (-1, "r"))
TAU = 2 * math.pi


# =============================================================================================
# Der Falter
# =============================================================================================

def fluegel(h: Haltung, vorn: float, hinten: float, biege=0.0, biege_h=None, pfeil=0.0, dreh=0.0, falten=0.0) -> None:
    """Alle vier Flügel: Hebung zum Rücken hin (Grad), Biegung der Spitzen, Pfeilung nach vorn, Anstellung; ``falten`` legt die hinteren unter die vorderen."""
    biege_h = biege if biege_h is None else biege_h
    for v, n in SEITEN:
        h.dreh("vf_" + n, dreh, 0, 0).dreh("vf_" + n, 0, -v * pfeil, v * vorn)
        h.dreh("hf_" + n, dreh * 0.6, 0, 0).dreh("hf_" + n, 0, -v * (pfeil * 0.4 + falten), v * hinten)
        h.dreh("vf2_" + n, 0, 0, v * biege)
        h.dreh("hf2_" + n, 0, 0, v * biege_h)


def schlag(h: Haltung, ph: float, mitte=10.0, weit=46.0, pfeil=6.0) -> float:
    """Ein Flügelschlag (``ph`` läuft 0 → 1): vom Rücken schnell nach vorn, langsamer zurück; die Spitzen hängen nach. Zurück kommt die Hebung des Leibs (−1 … 1)."""
    def w(p):
        p = p % 1.0
        p = p / 0.42 * 0.5 if p < 0.42 else 0.5 + (p - 0.42) / 0.58 * 0.5                         # der Schlag nach vorn ist schneller
        return math.cos(TAU * p)
    a, b = w(ph), w(ph - 0.06)
    s, s2 = w(ph - 0.13), w(ph - 0.19)
    fluegel(h, mitte + weit * a, mitte - 6 + weit * 0.80 * b, (s - a) * 24, (s2 - b) * 22, pfeil - 7 * a, 6 * (s - a))
    return -w(ph - 0.20)


def steht(h: Haltung, steil=50.0, k=1.0) -> None:
    """Die Kampfhaltung: aufgerichtet, der Kopf sieht nach vorn, die Sicheln sind erhoben, der Hinterleib schwingt unter ihr vor."""
    h.dreh("leib", -steil * k)
    h.dreh("kopf", steil * 0.92 * k)
    for i in range(1, 6):
        h.dreh(f"hinter{i}", (5.0 + 2.6 * i) * k)
    h.dreh("dorn", 18 * k)
    for v, n in SEITEN:
        h.dreh("b1o_" + n, -34 * k, 0, v * 16 * k).dreh("b1u_" + n, -38 * k).dreh("b1f_" + n, 46 * k)
        h.dreh("b2o_" + n, 18 * k, 0, v * 14 * k).dreh("b2u_" + n, 20 * k)
        h.dreh("b3o_" + n, 34 * k, 0, v * 8 * k).dreh("b3u_" + n, 22 * k)


def lebt(h: Haltung, k=1.0) -> None:
    """Kleinigkeiten, die nie stillstehen: Fühler, Zangen, Sicheln, der Hinterleib."""
    for v, n in SEITEN:
        h.dreh("fuehler_" + n, 3.5 * k * h.welle(0.55, 0.0 if v > 0 else 0.27), 0, v * 3.0 * k * h.welle(0.4, 0.1))
        h.dreh("fuehler2_" + n, 5 * k * h.welle(0.8, 0.2 if v > 0 else 0.45))
        h.dreh("kiefer_" + n, 0, v * (5 + 5 * h.welle(0.7, 0.1)) * k)
        h.dreh("b1u_" + n, 5 * k * h.welle(0.5, 0.05 if v > 0 else 0.35))
        h.dreh("b1f_" + n, 7 * k * h.welle(0.9, 0.3 if v > 0 else 0.0))
        for b in (2, 3):
            h.dreh(f"b{b}o_{n}", 4 * k * h.welle(0.45, 0.2 * b + (0.25 if v > 0 else 0)))
    for i in range(1, 6):
        h.dreh(f"hinter{i}", 2.2 * k * h.welle(0.45, -0.09 * i), 1.6 * k * h.welle(0.3, -0.1 * i))


def falter_clips() -> list[Clip]:
    def schweben(h):                                                                             # (im Spiel heißt die Grundhaltung jedes Wesens „ruhe“)
        steht(h)
        auf = schlag(h, h.t / 22.0)
        h.schieb("leib", 0, 4.5 * auf, 0)
        h.dreh("leib", 4.0 * auf)
        h.dreh("kopf", -3.5 * auf)
        lebt(h)
        h.glut = 0.85 + 0.15 * h.welle(0.5)

    def gleiten(h):                                                                              # schnell voraus: fast waagerecht, flache, kräftige Schläge
        steht(h, 16, 0.55)
        auf = schlag(h, h.t / 16.0, 14, 34, 14)
        h.schieb("leib", 0, 3.0 * auf, 0)
        h.dreh("leib", 3 * auf)
        lebt(h, 0.6)

    def augen(h):                                                                                # die Flügel gehen auf wie ein Vorhang, stehen still, die Augen glühen
        t = h.t
        zu = kf(t, (0, 0.0), (10, 1.0), (18, 1.0), (30, 0.0, "a"), (74, 0.0), (86, 0.35))
        auf = kf(t, (0, 0.0), (18, 0.0), (31, 1.0, "r"), (74, 1.0), (86, 0.0))
        steht(h, 50 + 16 * auf)
        beben = h.zittern(5.0) * auf
        fluegel(h, 10 - 52 * zu + 2 * auf + 1.4 * beben, 4 - 44 * zu + 2 * auf + 1.2 * beben, 8 - 14 * zu - 4 * auf, 8 - 12 * zu - 4 * auf, 6 + 10 * auf, 0)
        h.schieb("leib", 0, 6 * auf + 2 * h.welle(0.4), 0)
        h.dreh("kopf", 8 * zu - 10 * auf)
        for v, n in SEITEN:
            h.dreh("b1o_" + n, 0, 0, v * 40 * auf).dreh("b1u_" + n, -16 * auf)
            h.dreh("kiefer_" + n, 0, v * 26 * auf)
        lebt(h, 0.6)
        h.glut = kf(t, (0, 0.85), (16, 0.35), (30, 1.0), (74, 1.0), (86, 0.85))

    def sturm(h):                                                                                # weit ausholen, dann Schlag auf Schlag nach vorn
        t = h.t
        aus = kf(t, (0, 0.0), (14, 1.0), (20, 1.0), (26, 0.0, "e"))
        steht(h, 50 + 14 * aus)
        if t < 24:
            fluegel(h, 10 + 62 * aus, 4 + 54 * aus, 14 * aus, 12 * aus, 6, -8 * aus)
        else:
            auf = schlag(h, (t - 24) / 9.0 + 0.10, 14, 62, 10)
            h.schieb("leib", 0, 3 * auf, 0)
            h.dreh("leib", 8 * auf - 6)
        h.schieb("leib", 0, 0, -10 * aus)
        for v, n in SEITEN:
            h.dreh("b1o_" + n, -18 * aus, 0, v * 26 * aus)
            h.dreh("kiefer_" + n, 0, v * 20 * aus)
        lebt(h, 0.6)

    def spinnen(h):                                                                              # der Hinterleib schwingt ganz nach vorn, der Dorn zielt, Seide schießt heraus
        t = h.t
        a = kf(t, (0, 0.0), (14, 1.0), (40, 1.0), (52, 0.0))
        stoss = bogen_((t - 15) / 5) + bogen_((t - 22) / 5) + bogen_((t - 29) / 5)
        steht(h, 50 + 18 * a)
        auf = schlag(h, t / 13.0, 20, 30)
        h.schieb("leib", 0, 3 * auf + 5 * a, 0)
        for i in range(1, 6):
            h.dreh(f"hinter{i}", 15 * a - 6 * stoss)
        h.dreh("dorn", 26 * a + 10 * stoss)
        h.dreh("kopf", -14 * a)
        for v, n in SEITEN:
            h.dreh(f"b2o_{n}", 10 * a, 0, v * 22 * a).dreh(f"b3o_{n}", 10 * a, 0, v * 26 * a)
        lebt(h, 0.5)

    def schwarm(h):                                                                              # beide Sicheln heben sich, mit ihnen der Schwarm
        t = h.t
        a = kf(t, (0, 0.0), (16, 1.0, "a"), (50, 1.0), (62, 0.0))
        steht(h, 50 + 8 * a)
        auf = schlag(h, t / 15.5, 26, 32)
        h.schieb("leib", 0, 3 * auf + 8 * a, 0)
        for v, n in SEITEN:
            h.dreh("b1o_" + n, -52 * a, 0, v * 34 * a).dreh("b1u_" + n, 20 * a).dreh("b1f_" + n, -30 * a + 8 * h.zittern(4.0, v * 0.3) * a)
            h.dreh("b2o_" + n, -16 * a, 0, v * 22 * a)
            h.dreh("fuehler_" + n, -12 * a, 0, v * -10 * a)
        h.dreh("kopf", -18 * a)
        lebt(h, 0.5)

    def sturz(h):                                                                                # Flügel an, Kopf voran, die Sicheln nach vorn
        steht(h, -24, 0.0)
        h.dreh("leib", 34)
        h.dreh("kopf", -26)
        zit = h.zittern(8.0)
        fluegel(h, 46 + 2 * zit, 40 + 2 * zit, -6, -6, -34, 0, 6)
        for i in range(1, 6):
            h.dreh(f"hinter{i}", -3.0 + 1.5 * h.welle(1.4, -0.1 * i))
        for v, n in SEITEN:
            h.dreh("b1o_" + n, -70, 0, v * 12).dreh("b1u_" + n, 20).dreh("b1f_" + n, -20)
            h.dreh("b2o_" + n, 40).dreh("b3o_" + n, 50)
            h.dreh("kiefer_" + n, 0, v * 28)
            h.dreh("fuehler_" + n, -40)

    def krallen(h):                                                                              # zwei gekreuzte Hiebe aus dem Flug
        t = h.t
        steht(h, 50)
        auf = schlag(h, t / 11.0, 20, 36)
        for v, n, d in ((1, "l", 0), (-1, "r", 6)):
            aus = kf(t, (d, 0.0), (d + 6, 1.0), (d + 10, -1.0, "e"), (d + 18, 0.0))
            h.dreh("b1o_" + n, -46 * max(aus, 0) + 52 * max(-aus, 0), v * 40 * max(-aus, 0), v * (44 * max(aus, 0) - 24 * max(-aus, 0)))
            h.dreh("b1u_" + n, -30 * max(aus, 0) + 22 * max(-aus, 0))
            h.dreh("b1f_" + n, -28 * max(aus, 0) + 30 * max(-aus, 0))
        h.dreh("leib", -8 * bogen_(t / 8) + 16 * bogen_((t - 7) / 10), 8 * bogen_((t - 6) / 6) - 8 * bogen_((t - 12) / 6))
        h.schieb("leib", 0, 3 * auf, 10 * bogen_((t - 7) / 12))
        lebt(h, 0.5)

    def treffer(h):
        t = h.t
        a = bogen_(t / 12) * 1.0
        steht(h)
        schlag(h, 0.5 * t / 12 + 0.1, 20, 40)
        h.dreh("leib", -16 * a + 5 * nach(t, 3), 6 * nach(t, 1))
        h.dreh("kopf", -18 * a)
        for v, n in SEITEN:
            h.dreh("kiefer_" + n, 0, v * 24 * a)

    def schlupf(h):                                                                              # die Flügel sind noch zerknüllt, füllen sich und gehen auf
        t = h.t
        auf = kf(t, (0, 0.0), (14, 0.0), (62, 1.0), (90, 1.0))
        weit = kf(t, (0, 0.0), (58, 0.0), (74, 1.0, "r"), (90, 1.0))
        steht(h, 50)
        h.dreh("leib", 24 * (1 - weit))
        h.dreh("kopf", 30 * (1 - sanft((t - 40) / 24)))
        fluegel(h, 78 * (1 - weit) + 10, 70 * (1 - weit) + 4, 8, 8, -30 * (1 - weit), 0)
        for v, n in SEITEN:
            g = 0.16 + 0.84 * auf
            h.gross("vf_" + n, g, 1, g)
            h.gross("hf_" + n, g, 1, g)
            h.dreh("b1o_" + n, 30 * (1 - weit)).dreh("b1u_" + n, 40 * (1 - weit))
        h.dreh("leib", 2 * h.zittern(6.0) * (1 - weit))
        lebt(h, 0.3 + 0.5 * weit)
        h.glut = kf(t, (0, 0.1), (40, 0.3), (74, 1.0), (90, 0.85))

    def tod(h):                                                                                  # sie bäumt sich auf, das Licht in den Flügeln flackert, dann sinkt sie in sich zusammen
        t = h.t
        a = kf(t, (0, 0.0), (18, 1.0, "a"), (60, 1.0), (96, 0.3))
        s = kf(t, (0, 0.0), (56, 0.0), (110, 1.0))
        steht(h, 50 + 26 * a - 40 * s)
        fluegel(h, 10 + 30 * a + 30 * s + 6 * h.zittern(7.0) * a, 4 + 26 * a + 30 * s + 6 * h.zittern(7.0, 0.3) * a, 10, 10, -10 * s, 0)
        h.dreh("kopf", -34 * a + 50 * s)
        h.schieb("leib", 0, 6 * a - 8 * s, 0)
        for i in range(1, 6):
            h.dreh(f"hinter{i}", 6 * a - 10 * s + 3 * h.zittern(5.0, 0.1 * i) * a)
        for v, n in SEITEN:
            h.dreh("b1o_" + n, -40 * a + 70 * s, 0, v * 30 * a).dreh("b1u_" + n, 30 * a)
            h.dreh("kiefer_" + n, 0, v * 30 * a)
            h.dreh("fuehler_" + n, 30 * s)
        h.glut = kf(t, (0, 1.0), (20, 1.0), (60, 0.6), (110, 0.0)) * (0.65 + 0.35 * abs(h.zittern(6.0)))

    def steckt(h):                                                                               # die Sicheln stecken im Boden, sie zerrt und schlägt mit den Flügeln
        zerrt = max(0.0, h.welle(1.5)) ** 2
        h.dreh("leib", 38 - 7 * zerrt, 0, 5 * h.welle(0.75))
        h.dreh("kopf", -24 + 9 * h.zittern(4.0))
        schlag(h, h.t / 9.0, 30, 30, -6)
        for i in range(1, 6):
            h.dreh(f"hinter{i}", -8 + 4 * zerrt)
        for v, n in SEITEN:
            h.dreh("b1o_" + n, -62, 0, v * 10).dreh("b1u_" + n, 34 - 8 * zerrt).dreh("b1f_" + n, -18 - 12 * zerrt)
            h.dreh("b2o_" + n, 20 * h.welle(1.5, 0.3)).dreh("b3o_" + n, 24 * h.welle(1.5, 0.6))
            h.dreh("kiefer_" + n, 0, v * (14 + 14 * zerrt))
            h.dreh("fuehler_" + n, -18 * zerrt)
        h.glut = 0.45 + 0.2 * h.zittern(5.0)

    def sitzen(h):                                                                               # (der kleine Falter:) er sitzt, die Flügel stehen zusammengelegt über dem Rücken, einmal breitet er sie weit in die Sonne
        h.dreh("leib", -7)
        h.dreh("kopf", 4)
        for i in range(1, 6):
            h.dreh(f"hinter{i}", -1.5)
        for v, n in SEITEN:
            h.dreh("b1o_" + n, 26, 0, v * 10).dreh("b1u_" + n, -40).dreh("b1f_" + n, 30)
            h.dreh("b2o_" + n, 6, 0, v * 12).dreh("b2u_" + n, 4)
            h.dreh("b3o_" + n, -14, 0, v * 10).dreh("b3u_" + n, 10)
        sonne = kf(h.t, (0, 0.0), (96, 0.0), (124, 1.0), (176, 1.0), (200, 0.0), (240, 0.0))
        atem = h.welle(0.25, 0.1)
        zu = 70 + 6 * atem
        fluegel(h, zu + (24 + 5 * atem - zu) * sonne, zu - 7 + (16 + 4 * atem - zu + 7) * sonne, 5 - 9 * sonne, 4 - 8 * sonne, -4 + 10 * sonne, 0, 6 * (1 - sonne))
        for v, n in SEITEN:
            h.dreh("fuehler_" + n, 4 * h.welle(0.5, 0.0 if v > 0 else 0.3), 0, v * 4 * h.welle(0.35, 0.2))
            h.dreh("fuehler2_" + n, 6 * h.welle(0.7, 0.2 if v > 0 else 0.5))
        h.glut = 0.8 + 0.15 * h.welle(0.25)

    return [Clip("ruhe", 220, True, schweben), Clip("sitzen", 240, True, sitzen), Clip("steckt", 40, True, steckt), Clip("gleiten", 160, True, gleiten), Clip("augen", 86, False, augen, marken={"offen": 30, "zu": 74}),
            Clip("sturm", 78, False, sturm, marken={"los": 26, "ende": 72}), Clip("spinnen", 52, False, spinnen, marken={"eins": 17, "zwei": 24, "drei": 31}),
            Clip("schwarm", 62, False, schwarm, marken={"los": 14, "ende": 50}), Clip("sturz", 40, True, sturz), Clip("krallen", 26, False, krallen, marken={"links": 9, "rechts": 15}),
            Clip("treffer", 12, False, treffer), Clip("schlupf", 90, False, schlupf, marken={"auf": 72}), Clip("tod", 110, False, tod)]


# =============================================================================================
# Die Raupe
# =============================================================================================

WURZEL = 4                                          # an diesem Glied hängt alles andere
VORN = (3, 2, 1, 0)
HINTEN = (5, 6, 7, 8, 9, 10)
STUMMEL = (4, 5, 6, 7, 10)
#: so lang ist der Faden der Puppe: von ihrem Kopf bis zum Haken an der Glockenblume (46 Blöcke hoch; die Puppe hängt 0,7 Blöcke über dem Boden und ist im Spiel zweieinhalbmal so groß)
FADEN = (46.0 - 0.7) * 16.0 / 2.5 - 112.0
#: aufgerollt: so groß ist das Rad (Bildpunkte, bis zur Mitte)
RAD = 50.0


def heben(h: Haltung, grad: float, kopf=None) -> None:
    """Das Vorderteil richtet sich auf wie eine Kobra; der Kopf bleibt waagerecht (oder nickt um ``kopf``)."""
    for i, teil in zip(VORN, (0.24, 0.32, 0.28, 0.16)):
        h.dreh(f"k{i}", -grad * teil)
    h.dreh("kopf", grad * 0.86 if kopf is None else kopf)


def zangen(h: Haltung, auf: float) -> None:
    for v, n in SEITEN:
        h.dreh("kiefer_" + n, 0, v * auf)


def gabel(h: Haltung, k: float) -> None:
    """Die Gabel im Nacken: 0 eingezogen, 1 ausgestülpt."""
    for _, n in SEITEN:
        h.gross("gabel_" + n, max(0.02, 0.5 + 0.5 * k) if k > 0.02 else 0.02, max(0.02, k), max(0.02, 0.5 + 0.5 * k) if k > 0.02 else 0.02)


def atmen(h: Haltung, k=1.0) -> None:
    for i in range(11):
        s = 1 + 0.018 * k * h.welle(0.5, -0.07 * i)
        h.gross(f"k{i}", s, s, 1)


def beinchen(h: Haltung, k=1.0, hz=1.1) -> None:
    for i in range(3):
        for v, n in SEITEN:
            h.dreh(f"b{i}_{n}", 9 * k * h.welle(hz, 0.21 * i + (0.5 if v > 0 else 0)), 0, v * 6 * k * h.welle(hz * 0.8, 0.33 * i))


def raupe_clips() -> list[Clip]:
    def ruhe(h):
        heben(h, 30 + 4 * h.welle(0.35))
        h.dreh("k2", 0, 5 * h.welle(0.25)).dreh("k0", 0, 5 * h.welle(0.25, 0.12)).dreh("kopf", 0, 7 * h.welle(0.25, 0.2))
        zangen(h, 8 + 7 * max(0.0, h.welle(0.75)))
        gabel(h, 0.0)
        atmen(h)
        beinchen(h, 0.5)
        h.glut = 0.75 + 0.15 * h.welle(0.5)

    def kriechen(h):                                                                             # eine Welle läuft vom Schwanz zum Kopf: Glied für Glied hebt sich, rückt vor, setzt auf
        ph = h.t / h.dauer
        vor = [0.0] * 11
        for i in range(11):
            u = (ph + i / 11.0 * 1.25) % 1.0
            vor[i] = math.sin(math.pi * min(1.0, u / 0.45)) if u < 0.45 else 0.0
        hoch = [7.5 * x * x for x in vor]
        # die Kette: jedes Glied hängt am vorigen, also nur die Unterschiede
        h.schieb(f"k{WURZEL}", 0, hoch[WURZEL], 0)
        for i in VORN:
            h.schieb(f"k{i}", 0, (hoch[i] - hoch[i + 1]) * (0.8 if i < 2 else 1.0), 0)
        for i in HINTEN:
            h.schieb(f"k{i}", 0, hoch[i] - hoch[i - 1], 0)
        for i in range(11):
            h.gross(f"k{i}", 1 - 0.03 * vor[i], 1 + 0.05 * vor[i], 1)
        heben(h, 22 + 3 * math.sin(TAU * ph))
        h.dreh("kopf", 3 * math.sin(TAU * ph + 1.0), 5 * math.sin(TAU * ph * 1.0))
        for i in STUMMEL:
            for v, n in SEITEN:
                h.dreh(f"f{i}_{n}", -16 * vor[i], 0, v * 10 * vor[i])
        zangen(h, 8 + 8 * max(0.0, math.sin(TAU * ph * 2)))
        gabel(h, 0.0)
        beinchen(h, 1.0, 2.0)
        h.glut = 0.8

    def drohen(h):                                                                               # sie bäumt sich auf, stülpt die Gabel aus, die Zangen reißen auf
        t = h.t
        a = kf(t, (0, 0.0), (14, 1.0, "r"), (44, 1.0), (56, 0.0))
        heben(h, 30 + 34 * a)
        h.dreh("k1", 0, 7 * math.sin(t * 0.22) * a).dreh("kopf", -8 * a, 9 * math.sin(t * 0.22 + 0.6) * a)
        zangen(h, 10 + 34 * a * (0.8 + 0.2 * h.zittern(7.0)))
        gabel(h, kf(t, (0, 0.0), (8, 0.0), (17, 1.0, "r"), (44, 1.0), (53, 0.0)))
        atmen(h, 1 + a)
        beinchen(h, 1.0 + a, 2.2)
        h.glut = 0.75 + 0.25 * a

    def biss(h):                                                                                 # hoch, zurück – und zuschnappen
        t = h.t
        a = kf(t, (0, 0.0), (12, 1.0, "a"), (15, 1.0), (19, 0.0, "e"), (32, 0.0))
        b = kf(t, (0, 0.0), (15, 0.0), (19, 1.0, "e"), (23, 1.0), (32, 0.0))
        heben(h, 30 * (1 - b) + 36 * a - 12 * b, kopf=(30 * (1 - b) + 36 * a) * 0.86 - 10 * b - 16 * a)
        h.schieb(f"k{WURZEL}", 0, 0, -12 * a + 26 * b)
        for i in VORN:
            h.schieb(f"k{i}", 0, 0, -1.5 * a + 3.5 * b)
        for i in HINTEN:
            h.schieb(f"k{i}", 0, 0, 2.0 * a - 3.6 * b)
        zangen(h, kf(t, (0, 8.0), (12, 46.0), (17, 52.0), (19, -10.0, "e"), (24, -8.0), (32, 8.0)))
        gabel(h, 0.6 * a)
        h.dreh("kopf", 6 * nach(t, 19), 0, 4 * nach(t, 19, 5.0))
        beinchen(h, 1.0, 2.0)
        h.glut = 0.8 + 0.2 * a

    def spucken(h):                                                                              # ein Kloß wandert den Hals hinauf, der Kopf schnellt vor: Seide
        t = h.t
        a = kf(t, (0, 0.0), (12, 1.0), (38, 1.0), (48, 0.0))
        stoss = sum(bogen_((t - s) / 6) for s in (15, 23, 31))
        heben(h, 30 + 16 * a - 8 * stoss)
        h.dreh("kopf", -10 * a + 16 * stoss)
        h.schieb("kopf", 0, 0, 5 * stoss)
        for s in (11, 19, 27):
            for j, i in enumerate((2, 1, 0)):
                g = 1 + 0.16 * bogen_((t - s - j * 1.6) / 4)
                h.gross(f"k{i}", g, g, 1)
        zangen(h, 10 + 30 * a)
        gabel(h, 0.0)
        beinchen(h, 1.2, 2.0)
        h.glut = 0.8 + 0.2 * stoss

    def borsten(h):                                                                              # sie zieht sich zusammen, der Rücken wird rund – und alle Dornen schnellen los
        t = h.t
        a = kf(t, (0, 0.0), (16, 1.0), (20, 1.1), (23, -0.35, "e"), (34, 0.0))
        heben(h, 30 * (1 - max(0, a)) - 10 * max(0, a))
        h.schieb(f"k{WURZEL}", 0, 22 * a, 0)
        for i in VORN:
            h.schieb(f"k{i}", 0, -2.2 * a, -3.0 * a).dreh(f"k{i}", 5 * a)
        for i in HINTEN:
            h.schieb(f"k{i}", 0, -2.0 * a, 3.0 * a).dreh(f"k{i}", -4 * a)
        for i in range(11):
            h.gross(f"k{i}", 1 + 0.06 * a, 1 + 0.12 * a, 1)
        h.dreh(f"k{WURZEL}", 0, 0, 2.0 * h.zittern(9.0) * max(0.0, a))
        zangen(h, 10 + 20 * max(0, a))
        gabel(h, 0.0)
        h.glut = kf(t, (0, 0.75), (18, 1.0), (22, 1.0), (34, 0.75))

    def rolle(h, a, winkel=0.0):
        """``a``: wie weit sie eingerollt ist; ``winkel``: so weit hat sich das Rad gedreht (Grad)."""
        j = 360.0 / 12.3
        for i in VORN:
            h.dreh(f"k{i}", j * a)
        h.dreh("kopf", j * 1.25 * a)
        for i in HINTEN:
            h.dreh(f"k{i}", -j * a)
        # das Rad: seine Mitte liegt unter dem Wurzelglied; dreht es sich, wandert das Glied im Kreis
        um = h.w.knochen[f"k{WURZEL}"].um
        r = 15.0 / (2 * math.sin(math.radians(j / 2)))
        mitte = RAD * a + (float(um[1]) - 0.0) * (1 - a)
        g = math.radians(winkel)
        h.dreh(f"k{WURZEL}", winkel)
        h.schieb(f"k{WURZEL}", 0, mitte + r * math.cos(g) * a - float(um[1]), r * math.sin(g) * a)
        for i in range(3):
            for v, n in SEITEN:
                h.dreh(f"b{i}_{n}", -40 * a)
        for i in STUMMEL:
            for v, n in SEITEN:
                h.gross(f"f{i}_{n}", 1, 1 - 0.55 * a, 1)
        zangen(h, 8 * (1 - a) - 14 * a)
        gabel(h, 0.0)

    def einrollen(h):
        t = h.t
        a = kf(t, (0, 0.0), (3, -0.05), (14, 1.0), (18, 1.0))
        heben(h, 30 * (1 - min(1.0, max(0.0, a) * 1.6)))
        rolle(h, max(0.0, a))
        h.glut = 0.9

    def rollen(h):
        rolle(h, 1.0, 360.0 * h.t / h.dauer)
        h.glut = 1.0

    def ausrollen(h):
        t = h.t
        a = kf(t, (0, 1.0), (12, 0.0, "a"), (16, 0.0))
        rolle(h, a)
        heben(h, 30 * sanft((t - 6) / 10))
        h.glut = 0.8

    def benommen(h):                                                                             # auf dem Rücken, die Beine strampeln, die Zangen klappern
        kipp = 158 + 7 * h.welle(0.8)
        um = h.w.knochen[f"k{WURZEL}"].um
        h.dreh(f"k{WURZEL}", 0, 0, kipp)
        h.schieb(f"k{WURZEL}", 3 * h.welle(0.8), float(um[1]) * -0.10, 0)
        for i in VORN:
            h.dreh(f"k{i}", -5 + 4 * h.welle(0.8, 0.1 * i), 3 * h.welle(0.8, 0.07 * i))
        for i in HINTEN:
            h.dreh(f"k{i}", 3 + 4 * h.welle(0.8, -0.08 * i), 4 * h.welle(0.8, -0.1 * i))
        h.dreh("kopf", -16 + 6 * h.welle(0.8, 0.3), 12 * h.welle(0.4))
        beinchen(h, 3.2, 3.5)
        for i in STUMMEL:
            for v, n in SEITEN:
                h.dreh(f"f{i}_{n}", 16 * h.welle(1.6, 0.13 * i + (0.5 if v > 0 else 0)))
        zangen(h, 14 + 12 * h.welle(1.6))
        gabel(h, 0.25)
        h.glut = 0.35 + 0.15 * h.zittern(5.0)

    def treffer(h):
        t = h.t
        a = bogen_(t / 10)
        heben(h, 30 + 10 * a)
        h.dreh("kopf", -14 * a, 10 * nach(t, 1, 5.0))
        for i in range(1, 11):
            h.dreh(f"k{i}", 0, 3.5 * nach(t, 0.4 * i, 4.0))
        zangen(h, 8 + 26 * a)
        gabel(h, 0.3 * a)

    def verpuppen(h):                                                                            # senkrecht in die Höhe, der Kopf webt im Kreis, der Leib zieht sich zusammen
        t = h.t
        a = kf(t, (0, 0.0), (26, 1.0), (100, 1.0))
        eng = kf(t, (0, 0.0), (40, 0.0), (96, 1.0), (100, 1.0))
        um = h.w.knochen[f"k{WURZEL}"].um
        h.dreh(f"k{WURZEL}", -80 * a)
        h.schieb(f"k{WURZEL}", 0, (80 - 20 * eng) * a, 0)
        heben(h, 30 * (1 - a), kopf=26 * (1 - a) + 22 * a)
        kreis = TAU * t / 15.0
        for j, i in enumerate((3, 2, 1, 0)):
            h.dreh(f"k{i}", 5.5 * a * math.sin(kreis - 0.35 * j), 5.5 * a * math.cos(kreis - 0.35 * j))
        for i in HINTEN:
            h.dreh(f"k{i}", 4 * a * math.sin(t * 0.16 - 0.3 * i) + 4 * eng, 0)
        for i in range(11):
            h.gross(f"k{i}", 1 + 0.10 * eng, 1 + 0.10 * eng, 1 - 0.06 * eng)
            if i != WURZEL:
                h.schieb(f"k{i}", 0, 0, (-7.5 if i < WURZEL else 7.5) * eng)
        beinchen(h, 1.5 * (1 - eng), 2.5)
        zangen(h, 10 + 10 * h.welle(1.5) * (1 - eng))
        gabel(h, 0.8 * a * (1 - eng))
        h.glut = 0.75 + 0.25 * eng

    return [Clip("ruhe", 160, True, ruhe), Clip("gang", 24, True, kriechen, schritt=46.0), Clip("drohen", 56, False, drohen), Clip("biss", 32, False, biss, marken={"treffer": 19}),
            Clip("spucken", 48, False, spucken, marken={"eins": 17, "zwei": 25, "drei": 33}), Clip("borsten", 34, False, borsten, marken={"los": 22}), Clip("einrollen", 18, False, einrollen),
            Clip("rollen", 24, True, rollen, schritt=TAU * RAD), Clip("ausrollen", 16, False, ausrollen), Clip("benommen", 50, True, benommen), Clip("treffer", 10, False, treffer),
            Clip("verpuppen", 100, False, verpuppen)]


# =============================================================================================
# Die Puppe
# =============================================================================================

def puppe_clips() -> list[Clip]:
    def haengen(h):
        h.dreh("faden", 1.6 * h.welle(0.17), 0, 2.2 * h.welle(0.17, 0.25))
        h.dreh("puppe", 1.5 * h.welle(0.33, 0.1), 10 * h.welle(0.17, 0.4), 1.5 * h.welle(0.33, 0.35))
        s = 1 + 0.012 * max(0.0, h.welle(1.0)) ** 3
        h.gross("puppe", s, 1, s)
        h.glut = 0.45 + 0.35 * max(0.0, h.welle(1.0)) ** 3

    def treffer(h):
        t = h.t
        h.dreh("faden", 3.5 * nach(t, 0, 2.4, 0.10), 0, 2.5 * nach(t, 1, 2.0, 0.10))
        h.dreh("puppe", 5 * nach(t, 0, 3.4, 0.10), 14 * nach(t, 0, 2.0, 0.08), 4 * nach(t, 0.5, 3.0, 0.10))
        h.glut = 1.0 - 0.5 * t / 18

    def reissen(h):                                                                              # sie bebt, das Licht schlägt schneller, zuletzt bläht sie sich auf
        t = h.t
        a = kf(t, (0, 0.2), (40, 1.0), (60, 1.0))
        h.dreh("puppe", 7 * a * h.zittern(9.0), 12 * a * h.zittern(5.0, 0.4), 7 * a * h.zittern(8.0, 0.7))
        auf = kf(t, (0, 0.0), (50, 0.0), (60, 1.0, "e"))
        s = 1 + 0.05 * a * abs(math.sin(t * 0.06 * (4 + t * 0.14))) + 0.22 * auf
        h.gross("puppe", s, 1 + 0.06 * auf, s)
        h.glut = min(1.0, 0.4 + 0.6 * a * (0.55 + 0.45 * math.sin(t * 0.06 * (5 + t * 0.16))) + auf)

    return [Clip("ruhe", 120, True, haengen), Clip("treffer", 18, False, treffer), Clip("reissen", 60, False, reissen)]


def alle(art: str):
    """(Wesen, {Name: Clip}, Häute oder None)."""
    if art == "falter":
        from iridia import falter
        w, h = falter()
        return w, {c.name: c for c in falter_clips()}, h
    from iridia_raupe import puppe, raupe
    if art == "raupe":
        return raupe(), {c.name: c for c in raupe_clips()}, None
    return puppe(FADEN), {c.name: c for c in puppe_clips()}, None


def bogen(aus: str, art: str, namen=()) -> None:
    """Ein Bogen: je Bewegung eine Reihe mit acht Bildern."""
    from PIL import ImageDraw
    import iridia_schau as s
    from gestalt import netz
    import ansehen
    w, clips, haeute = alle(art)
    nz = netz(w, 2.0 if art == "raupe" else 1.0)
    bilder, titel = [], []
    gras = ansehen.wiese(farbe=(104, 142, 62))
    for n in namen or clips:
        c = clips[n]
        for i in range(8):
            t = c.dauer * i / (8 if c.schleife else 7)
            h = c.haltung(w, t)
            if art == "falter":
                im = s.falterbild(nz, haeute, h.pose(), (300, 300), yaw=24, pitch=5, dist=20, ziel=(0, 60, 0), ss=2, glut=h.glut)
            else:
                im = ansehen.portrait(nz, (300, 240) if art == "raupe" else (300, 300), yaw=68 if art == "raupe" else 20, pitch=8, pose=h.pose(), himmel=((112, 168, 220), (206, 226, 214)),
                                      hoehe=70 if art == "raupe" else 130, dist=23 if art == "raupe" else 14, boden=gras, glut=h.glut)
            bilder.append(im)
            titel.append(f"{n} {t:.0f}")
    ansehen.bogen(bilder, 8, aus, titel)


if __name__ == "__main__":
    bogen(sys.argv[2], sys.argv[3], sys.argv[4:])
