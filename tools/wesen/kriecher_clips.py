"""
Die Bewegungen der Kriecher. Jede Art hat ihre eigenen: stehen, umsehen, gehen, rennen, getroffen werden, sich tarnen und wieder auftauchen, ihre Attacke, zünden, sterben.

    python3 kriecher_clips.py pruefen                      (kommen die Füße überall hin?)
    python3 kriecher_clips.py bogen AUS.jpg ART [CLIP@TICK …]
    python3 kriecher_clips.py film AUS.mp4 [ART …]
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from bewegung import Clip, Haltung, bogen_, kf, nach, sanft, treten  # noqa: E402

CLIPS: dict[str, object] = {}
TAU = 2 * math.pi


def clips(name: str):
    def f(g):
        CLIPS[name] = g
        return g
    return f


def alle(name: str) -> dict[str, Clip]:
    return {c.name: c for c in CLIPS[name]()}


# ------------------------------------------------------------------ Bausteine für alle

def stand(h: Haltung, tief: float, x=0.0, y=0.0, z=0.0, vor=0.0, seit=0.0) -> None:
    h.schieb("leib", seit, -tief, vor)
    h.dreh("leib", x, y, z)


def lider(h: Haltung, auf: float) -> None:
    """Augen auf (1) oder zu (0)."""
    h.gross("augen", 1.0, max(0.06, auf), 1.0)


def gangart(bei, weit, hoch, boden, folge="schritt", breit=0.94, tief=1.0, wipp=0.4, roll=3.0, nick=1.5, gier=3.0, lehn=0.0, schwank=0.4, dreh=0.0, kopf=("kopf",), einmal=False, kiefer=0.0,
            kopfhoch=0.6):
    """Eine Gangart: der Leib wippt, rollt und giert im Takt der Schritte, der Kopf hält dagegen."""
    def fn(h: Haltung) -> None:
        ph = h.t / h.dauer
        c = TAU * ph
        z = c if einmal else 2 * c
        stand(h, tief - wipp * math.cos(z + 0.6), lehn + nick * math.sin(z + 0.4), dreh + gier * math.sin(c), roll * math.sin(c + 0.3), 0.0, schwank * math.sin(c + 0.3))
        for k in kopf:
            n = 1.0 / len(kopf)
            h.dreh(k, (-lehn * kopfhoch - nick * 1.1 * math.sin(z - 0.5)) * n, (-gier * 0.8 * math.sin(c - 0.3) - dreh * 0.9) * n, -roll * 0.8 * math.sin(c - 0.2) * n)
        if kiefer:
            h.dreh("kiefer", kiefer * (0.55 + 0.45 * math.sin(z + 1.0)))
        bei(h, 1.0)
        treten(h, ph, weit, hoch, boden, folge, breit, dreh=dreh)
    return Clip("", 20, True, fn, weit / boden)


def nenne(c: Clip, name: str, dauer: float | None = None) -> Clip:
    c.name = name
    if dauer:
        c.dauer = dauer
    return c


def treffer(tief: float, bei=lambda h, k: None) -> Clip:
    """Getroffen: der Leib federt zurück, der Kopf schnellt nach."""
    def fn(h):
        a = kf(h.t, (0, 0.0), (2.2, 1.0, "a"), (10, 0.0))
        w = nach(h.t, 2, 3.2, 0.24)
        stand(h, tief + a * 0.8, -13 * a + w * 3, 5 * a, 7 * a, -1.4 * a)
        h.dreh("kopf", -16 * a + w * 6, -9 * a, 8 * a)
        h.dreh("kiefer", 22 * a)
        lider(h, 1 - 0.75 * a)
        h.glut = 1 + a * 0.5
        bei(h, 1 + a)
        h.fuesse()
    return Clip("treffer", 11, False, fn)


def hin(tarn, tief: float, bei, dauer=15, poltern=1.0) -> list[Clip]:
    """Aus der Tarnung auftauchen (auf) und wieder darin verschwinden (ab). {@code tarn(h, k)}: die Tarnhaltung mit dem Gewicht k."""
    def auf(h):
        k = kf(h.t, (0, 1.0), (3, 1.03), (9, -0.16, "a"), (dauer, 0.0))
        w = nach(h.t, 6, 3.4, 0.2)
        stand(h, tief - w * 0.7, w * 5, 0, w * 3)
        h.dreh("kopf", w * -7, 0, w * 4)
        tarn(h, k)
        a = kf(h.t, (0, 0.0), (2, 0.0), (5, 1.0))
        lider(h, a)
        for b in ("lid", "lid2"):
            h.zeig(b, 1 - a)
        h.glut = kf(h.t, (0, 0.0), (2, 0.0), (6, 1.9, "a"), (dauer, 1.0))
        h.schieb("leib", poltern * 0.25 * math.sin(h.t * 5.1) * kf(h.t, (0, 0.6), (4, 1.0), (9, 0.0)))
        bei(h, 1.0)
        tarn(h, k, True)

    def ab(h):
        k = kf(h.t, (0, 0.0), (dauer * 0.75, 1.05), (dauer, 1.0))
        stand(h, tief)
        tarn(h, k)
        lider(h, kf(h.t, (0, 1.0), (dauer * 0.5, 1.0), (dauer * 0.8, 0.0)))
        for b in ("lid", "lid2"):
            h.zeig(b, kf(h.t, (dauer * 0.6, 0.0), (dauer * 0.95, 1.0)))
        h.glut = kf(h.t, (0, 1.0), (dauer * 0.4, 0.8), (dauer * 0.9, 0.0))
        bei(h, 1.0 - k)
        tarn(h, k, True)

    def still(h):
        stand(h, tief)
        tarn(h, 1.0)
        lider(h, 0.0)
        for b in ("lid", "lid2"):
            h.zeig(b, 1.0)
        h.glut = 0.0
        h.dreh("leib", 0, 0, 0.35 * h.welle(0.2))
        tarn(h, 1.0, True)
    return [Clip("tarn", 60, True, still), Clip("auf", dauer, False, auf, marken={"da": 6}), Clip("ab", dauer + 3, False, ab)]


def zuenden(tief: float, bei, extra=None, dauer=30, dick=0.16, kopf=("kopf",)) -> Clip:
    """Die Lunte brennt: Er bläht sich auf, stemmt sich auf die Beine, reißt das Maul auf, glüht. Das Spiel spielt es vor und zurück, je nachdem, wie weit die Lunte ist."""
    def fn(h):
        u = h.t / h.dauer
        k = sanft(u) ** 0.8
        p = 0.5 + 0.5 * math.sin(TAU * (h.t / 7.0 + (h.t / 15.0) ** 2))
        g = 1 + dick * (k * 0.8 + k * p * 0.28)
        stand(h, tief - 1.6 * k, -7 * k, 0, 0, -0.6 * k)
        h.gross("leib", g, 1 + (g - 1) * 0.55, g)
        for b in kopf:
            h.dreh(b, -15 * k / len(kopf), 0, math.sin(h.t * 2.9) * 3.4 * k / len(kopf))
        h.dreh("kiefer", 30 * k)
        h.gross("augen", 1 + 0.22 * k, 1 + 0.40 * k, 1.0)
        z = k ** 1.5
        h.schieb("leib", math.sin(h.t * 4.7) * 0.32 * z, math.sin(h.t * 6.1 + 1) * 0.16 * z, math.sin(h.t * 5.3 + 2) * 0.30 * z)
        h.glut = 1 + k * (0.7 + 0.6 * p)
        h.straff = 0.0
        bei(h, 1 + k)
        if extra:
            extra(h, k, p)
        h.fuesse({b: ((1.1 if b[1] == "l" else -1.1) * k, 0, (0.9 if b[0] == "v" else -0.9) * k) for b in h.w.info["beine"]})
    return Clip("zuenden", dauer, False, fn)


def tod(tief: float, bei, extra=None, seite=1.0, unten=5.0, dauer=30, kipp=76.0) -> Clip:
    """Er bricht zusammen: Aufbäumen, die Beine geben nach, er kippt um, das Leuchten erlischt."""
    def fn(h):
        a = kf(h.t, (0, 0.0), (4, 1.0, "a"), (9, 0.0))
        k = kf(h.t, (0, 0.0), (5, 0.0), (17, 1.0, "e"), (dauer, 1.0))
        w = nach(h.t, 17, 2.8, 0.26)
        stand(h, tief + unten * k - 1.2 * a, -20 * a + 6 * k, 8 * k * seite, seite * (kipp * k + w * 5), 0, seite * -3.4 * k)
        h.dreh("kopf", -18 * a + 14 * k + w * 6, 12 * k * seite, seite * (10 * k + w * 5))
        h.dreh("kiefer", 32 * a + 18 * k)
        lider(h, kf(h.t, (0, 1.0), (12, 1.0), (18, 0.0)))
        h.glut = kf(h.t, (0, 1.0), (4, 1.8), (16, 0.7), (26, 0.0))
        bei(h, 1 - k)
        if extra:
            extra(h, k, a)
        beine = h.w.info["beine"]
        for b, (_, _, fu) in beine.items():
            h.fuss(b, (fu[0], fu[1], fu[2] + (2.0 * a if b[0] == "v" else 0)), 1 - k)
            v = 1 if b[0] == "v" else -1
            s = 1 if b[1] == "l" else -1
            h.dreh("ober_" + b, v * -16 * k, 0, s * 20 * k)
            h.dreh("unter_" + b, v * 24 * k, 0, s * -26 * k)
    return Clip("tod", dauer, False, fn)


def schauen(tief: float, bei, kopf=("kopf",), weit=38.0, dauer=64, rucken=0.0) -> Clip:
    """Er sieht sich um: erst links, dann rechts, dann wieder geradeaus."""
    def fn(h):
        if rucken:
            y = kf(h.t, (0, 0.0), (5, weit, "r"), (22, weit), (28, -weit, "r"), (48, -weit), (54, 0.0, "r"), (dauer, 0.0))
        else:
            y = kf(h.t, (0, 0.0), (13, weit), (25, weit * 0.92), (41, -weit), (51, -weit * 0.92), (dauer, 0.0))
        x = kf(h.t, (0, 0.0), (10, -5.0), (30, 6.0), (46, -4.0), (dauer, 0.0))
        stand(h, tief + 0.15 * h.welle(0.4), 0, y * 0.16, y * -0.05)
        for b in kopf:
            h.dreh(b, x / len(kopf), y / len(kopf), y * -0.10 / len(kopf))
        h.dreh("kiefer", 5 * bogen_((h.t - 20) / 14.0))
        bei(h, 1.0)
        h.fuesse()
    return Clip("umsehen", dauer, False, fn)


# ================================================================== Wald: der Stumpf

@clips("wald")
def _():
    tief = 0.9

    def bei(h, k):
        pass

    def ruhe(h):
        a = h.welle(0.25)
        stand(h, tief + 0.16 * a, 0.8 * h.welle(0.25, 0.2), 0, 1.3 * h.welle(0.125))
        h.gross("leib", 1 + 0.010 * a, 1, 1 + 0.010 * a)
        h.dreh("kopf", 1.6 * h.welle(0.25, 0.3), 5 * h.welle(0.125, 0.1), -1.6 * h.welle(0.125, 0.12))
        h.dreh("kiefer", 3 + 2.5 * h.welle(0.25, 0.1))
        h.glut = 1 + 0.22 * a
        h.fuesse()

    def tarn(h, k, fuesse=False):
        """Ein Baumstumpf: eingegraben bis zum Bauch, die Wurzeln flach am Boden, das Maul zu."""
        if fuesse:
            h.fuesse({b: ((2.0 if b[1] == "l" else -2.0) * k, -0.5 * k, (1.8 if b[0] == "v" else -1.8) * k) for b in h.w.info["beine"]})
        else:
            h.schieb("leib", 0, -3.5 * k, 0)
            h.dreh("leib", 0, 0, -2.5 * k)
            h.dreh("kopf", 6 * k, 0, 0)
            h.schieb("kopf", 0, -0.8 * k, 0)
            h.dreh("kiefer", -7 * k)

    def angriff(h):
        """Wurzelgriff: Er bäumt sich auf und rammt die Vorderwurzeln in den Boden – unter dem Ziel brechen sie wieder heraus und halten es fest."""
        t = h.t
        auf = kf(t, (0, 0.0), (10, 1.0), (14, -0.55, "e"), (27, -0.42), (38, 0.0))
        w = nach(t, 14, 4.0, 0.2)
        halt = kf(t, (13, 0.0), (15, 1.0), (28, 1.0), (36, 0.0))
        stand(h, tief - 1.0 * max(0, auf) + 1.7 * max(0, -auf) - w * 0.5, -25 * auf + w * 3, 0, 1.6 * math.sin(t * 2.3) * halt, -1.8 * auf)
        h.dreh("kopf", -14 * max(0, auf) + 22 * max(0, -auf) - w * 4, 5 * math.sin(t * 1.4) * halt, 0)
        h.dreh("kiefer", kf(t, (0, 0.0), (9, 26.0), (14, 34.0), (28, 16.0), (38, 0.0)))
        h.glut = kf(t, (0, 1.0), (10, 1.6), (14, 2.4), (28, 1.8), (38, 1.0))
        hoch = kf(t, (0, 0.0), (3, 0.0), (10, 1.0), (14, 0.0, "e"))
        vor = kf(t, (3, 0.0), (10, 1.0), (14, 2.2), (29, 2.2), (36, 0.0))
        tiefer = kf(t, (13, 0.0), (15, 1.0), (28, 1.0), (34, 0.0))
        z = {}
        for b in ("vl", "vr"):
            s = 1 if b == "vl" else -1
            z[b] = (s * 0.9 * hoch, 8.0 * hoch - 1.3 * tiefer, 1.5 * vor)
        h.fuesse(z)

    return [Clip("ruhe", 80, True, ruhe), schauen(tief, bei, rucken=1.0), nenne(gangart(bei, 7.6, 2.8, 0.66, tief=1.7, wipp=0.5, roll=5.0, nick=1.8, gier=4.0, kiefer=3), "gang"),
            nenne(gangart(bei, 8.6, 4.2, 0.5, "trab", tief=1.9, wipp=0.9, roll=4.5, nick=3.0, gier=5.0, lehn=13, kiefer=16), "lauf"), treffer(tief), *hin(tarn, tief, bei),
            Clip("angriff", 38, False, angriff, marken={"treffer": 14}), zuenden(tief, bei), tod(tief, bei, unten=5.6)]


# ================================================================== Wüste: der Kaktus

@clips("wueste")
def _():
    tief = 0.9

    def bei(h, k):
        h.dreh("arm_l", 0, 0, 2.2 * h.welle(0.5, 0.2) * k)
        h.dreh("arm_r", 0, 0, -2.2 * h.welle(0.5, 0.35) * k)

    def ruhe(h):
        a = h.welle(0.3)
        stand(h, tief + 0.14 * a, 0, 0, 1.0 * h.welle(0.15))
        h.gross("leib", 1 + 0.013 * a, 1 - 0.006 * a, 1 + 0.013 * a)
        h.dreh("kopf", 1.5 * h.welle(0.3, 0.3), 4 * h.welle(0.15, 0.2), -2.4 * h.welle(0.15, 0.1))
        bei(h, 1)
        h.fuesse()

    def gang_bei(h, k):
        c = TAU * h.t / h.dauer
        h.dreh("arm_l", 16 * math.sin(c + math.pi), 0, -4)
        h.dreh("arm_r", 18 * math.sin(c), 0, 4)

    def lauf_bei(h, k):
        c = TAU * h.t / h.dauer
        h.dreh("arm_l", -18 + 24 * math.sin(c + math.pi), 0, 14)
        h.dreh("arm_r", -22 + 26 * math.sin(c), 0, -16)

    def tarn(h, k, fuesse=False):
        """Ein Kaktus unter Kakteen: im Sand versunken, die Arme still."""
        if fuesse:
            h.fuesse({b: ((-1.8 if b[1] == "l" else 1.8) * k, 0.4 * k, (-1.8 if b[0] == "v" else 1.8) * k) for b in h.w.info["beine"]})
        else:
            h.schieb("leib", 0, -3.4 * k, 0)
            h.dreh("kopf", 0, 180 * 0 * k, 0)
            h.schieb("kopf", 0, -1.0 * k, 0)

    def angriff(h):
        """Stachelsalve: Er zieht sich zusammen – und schnellt auseinander, dass die Stacheln fliegen."""
        t = h.t
        k = kf(t, (0, 0.0), (9, 1.0), (10.5, 1.05), (12.5, -1.0, "e"), (17, 0.35), (22, -0.12), (30, 0.0))
        zu, auf = max(0, k), max(0, -k)
        stand(h, tief + 2.2 * zu - 2.0 * auf, 13 * zu - 13 * auf, 0, math.sin(t * 4.4) * 1.6 * zu)
        h.gross("leib", 1 + 0.10 * zu - 0.05 * auf, 1 - 0.09 * zu + 0.10 * auf, 1 + 0.10 * zu - 0.05 * auf)
        h.dreh("kopf", 20 * zu - 24 * auf, 0, 0)
        h.gross("kopf", 1 + 0.06 * zu + 0.05 * auf)
        h.dreh("arm_l", -34 * zu + 10 * auf, 0, 16 * zu - 46 * auf)
        h.dreh("arm_r", -34 * zu + 10 * auf, 0, -16 * zu + 52 * auf)
        lider(h, 1 - 0.7 * zu + 0.4 * auf)
        h.glut = 1 + auf * 1.2 + zu * 0.3
        h.fuesse()

    def extra(h, k, p):
        h.dreh("arm_l", -10 * k, 0, -30 * k + 4 * math.sin(h.t * 3.3) * k)
        h.dreh("arm_r", -10 * k, 0, 34 * k + 4 * math.sin(h.t * 3.7) * k)

    def faellt(h, k, a):
        h.dreh("arm_l", -30 * a, 0, -40 * a + 20 * k)
        h.dreh("arm_r", -30 * a, 0, 40 * a - 26 * k)

    return [Clip("ruhe", 80, True, ruhe), schauen(tief, bei, weit=46), nenne(gangart(gang_bei, 5.6, 2.2, 0.62, breit=0.9, tief=1.5, wipp=0.5, roll=7.0, nick=1.2, gier=6.0, schwank=0.7), "gang"),
            nenne(gangart(lauf_bei, 6.4, 3.2, 0.48, "trab", breit=0.9, tief=1.7, wipp=1.0, roll=8.0, nick=3.0, gier=8.0, lehn=12, schwank=0.8), "lauf"), treffer(tief, bei), *hin(tarn, tief, bei),
            Clip("angriff", 30, False, angriff, marken={"treffer": 12}), zuenden(tief, bei, extra, dick=0.2), tod(tief, bei, faellt, seite=-1, unten=2.4)]


# ================================================================== Schnee: das Eisvieh

@clips("schnee")
def _():
    tief = 0.8

    def bei(h, k):
        h.dreh("schwanz", 6 * h.welle(0.5), 12 * h.welle(0.5, 0.25), 0)

    def ruhe(h):
        a = h.welle(0.3)
        stand(h, tief + 0.2 * a, 0.7 * a, 0, 0.7 * h.welle(0.15))
        h.gross("leib", 1 + 0.012 * a, 1 + 0.008 * a, 1)
        h.dreh("kopf", 4 + 2.6 * h.welle(0.3, 0.25), 6 * h.welle(0.15, 0.2), 1.5 * h.welle(0.15))
        h.dreh("kiefer", 5 + 4 * h.welle(0.3, 0.2))
        bei(h, 1)
        h.fuesse()

    def tarn(h, k, fuesse=False):
        """Ein Schneehaufen: flach hingelegt, der Kopf unter dem Fell."""
        if fuesse:
            h.fuesse({b: ((1.2 if b[1] == "l" else -1.2) * k, 0.0, (3.2 if b[0] == "v" else -0.6) * k) for b in h.w.info["beine"]})
        else:
            h.schieb("leib", 0, -7.6 * k, 0)
            h.gross("leib", 1 - 0.06 * k, 1 - 0.16 * k, 1 - 0.06 * k)
            h.dreh("kopf", 34 * k, 0, 0)
            h.schieb("kopf", 0, -1.6 * k, -4.4 * k)
            h.dreh("kiefer", -4 * k)
            h.zeig("haufen", kf(k, (0.55, 0.0), (0.97, 1.0)))

    def angriff(h):
        """Er scharrt, senkt die Hörner …"""
        t = h.t
        k = kf(t, (0, 0.0), (8, 1.0), (24, 1.0))
        s = kf(t, (4, 0.0), (7, 1.0), (10, 0.0), (13, 0.0), (16, 1.0), (19, 0.0))
        rueck = kf(t, (0, 0.0), (6, 0.6), (18, 1.0), (24, 1.35))
        stand(h, tief + 0.9 * k, 9 * k, 0, 2.2 * math.sin(t * 0.9) * k, -2.0 * rueck)
        h.dreh("kopf", 26 * k + 5 * math.sin(t * 0.8), 7 * math.sin(t * 0.66) * k, 0)
        h.dreh("kiefer", 20 * k)
        h.glut = 1 + 0.9 * k
        bei(h, 1)
        h.fuesse({"vl": (0, 3.6 * bogen_(s), 2.8 * math.sin(TAU * kf(t, (4, 0.0), (10, 1.0, "l"), (13, 1.0), (19, 2.0, "l"))))})

    def sturm_bei(h, k):
        h.dreh("kopf", 30, 0, 0)
        h.dreh("schwanz", -46, 0, 8 * h.welle(3))
        h.glut = 1.9

    def stoss(h):
        """… und schleudert mit den Hörnern alles hoch, was im Weg steht."""
        t = h.t
        k = kf(t, (0, 0.6), (3, 1.0), (6, -1.0, "a"), (10, -0.7), (18, 0.0))
        stand(h, tief + 1.6 * max(0, k) - 0.6 * max(0, -k), 15 * k, 0, 0, 1.2 * -k)
        h.dreh("kopf", 34 * max(0, k) - 44 * max(0, -k), 0, 0)
        h.dreh("kiefer", 26 * max(0, -k))
        h.glut = kf(t, (0, 1.9), (6, 2.3), (18, 1.0))
        bei(h, 1)
        h.fuesse({b: (0, 4.4 * bogen_((t - 3) / 9.0), 1.6 * bogen_((t - 3) / 9.0)) for b in ("vl", "vr")})

    return [Clip("ruhe", 80, True, ruhe), schauen(tief, bei, weit=34), nenne(gangart(bei, 7.2, 2.6, 0.64, breit=1.0, tief=1.4, wipp=0.45, roll=3.4, nick=1.6, gier=2.6, kiefer=4), "gang"),
            nenne(gangart(bei, 9.0, 4.2, 0.42, "galopp", breit=1.0, tief=1.7, wipp=1.3, roll=1.6, nick=7.0, gier=1.5, lehn=2, einmal=True, kiefer=14), "lauf"),
            nenne(gangart(sturm_bei, 10.0, 4.6, 0.38, "galopp", breit=1.0, tief=1.9, wipp=1.4, roll=1.6, nick=6.0, gier=1.5, lehn=7, einmal=True, kiefer=20), "sturm"),
            treffer(tief, bei), *hin(tarn, tief, bei), Clip("angriff", 24, False, angriff, marken={"los": 22}), Clip("stoss", 18, False, stoss, marken={"treffer": 5}),
            zuenden(tief, bei, dick=0.2), tod(tief, bei, unten=4.4, kipp=82)]


# ================================================================== Höhle: der blinde Leuchtpilz

@clips("hoehle")
def _():
    tief = 0.4

    def bei(h, k):
        p = 1 + 0.10 * h.welle(0.75) * k
        h.gross("licht", p, p, 1)

    def horchen(h, k=1.0):
        """Er hat keine Augen: Der Kopf ruckt dahin, wo es geraschelt hat."""
        h.dreh("kopf", 2 * h.welle(0.4), 7 * h.welle(0.2) * k, 9 * h.welle(0.1, 0.3) * k)

    def ruhe(h):
        a = h.welle(0.35)
        stand(h, tief + 0.35 * a, 0, 0, 1.2 * h.welle(0.175))
        horchen(h)
        h.gross("kopf", 1 + 0.010 * a, 1 - 0.012 * a, 1 + 0.010 * a)
        h.glut = 1 + 0.25 * h.welle(0.35, 0.2)
        bei(h, 1)
        h.fuesse()

    def tarn(h, k, fuesse=False):
        """Ein Riesenpilz: Der Hut sitzt auf dem Boden, darunter ist alles versteckt."""
        if fuesse:
            h.fuesse({b: ((-3.6 if b[1] == "l" else 3.6) * k, 0, (-2.6 if b[0] == "v" else 2.6) * k) for b in h.w.info["beine"]})
        else:
            h.schieb("leib", 0, -6.4 * k, 0)
            h.schieb("kopf", 0, -11.4 * k, -0.6 * k)
            h.dreh("kopf", 15 * k, 0, 5 * k)
            h.gross("licht", 1 - 0.8 * k)

    def angriff(h):
        """Sporenwolke: Er drückt den Hut zusammen wie einen Blasebalg und stößt sie aus."""
        t = h.t
        k = kf(t, (0, 0.0), (12, 1.0), (14, 1.05), (17, -1.0, "e"), (22, 0.5), (25, -0.7, "e"), (31, 0.15), (38, 0.0))
        zu, auf = max(0, k), max(0, -k)
        stand(h, tief + 2.8 * zu - 1.4 * auf, 6 * zu - 8 * auf)
        h.schieb("kopf", 0, -2.2 * zu + 1.0 * auf, 0)
        h.gross("kopf", 1 + 0.09 * zu - 0.05 * auf, 1 - 0.17 * zu + 0.14 * auf, 1 + 0.09 * zu - 0.05 * auf)
        h.dreh("kopf", 10 * zu - 26 * auf, 0, 0)
        h.gross("licht", 1 + 0.45 * auf, 1 + 0.35 * auf, 1)
        h.glut = 1 + 0.6 * zu + 1.6 * auf
        h.fuesse()

    def extra(h, k, p):
        h.gross("licht", 1 + 0.4 * k + 0.2 * k * p, 1 + 0.3 * k, 1)
        h.schieb("kopf", 0, 0.8 * k, 0)

    return [Clip("ruhe", 100, True, ruhe), schauen(tief, bei, weit=52, rucken=1.0), nenne(gangart(bei, 9.0, 3.4, 0.66, breit=0.96, tief=0.8, wipp=0.4, roll=4.0, nick=1.4, gier=3.0), "gang"),
            nenne(gangart(bei, 12.0, 5.0, 0.46, "trab", breit=0.98, tief=1.4, wipp=1.0, roll=4.0, nick=3.0, gier=5.0, lehn=9), "lauf"), treffer(tief, bei), *hin(tarn, tief, bei, 16),
            Clip("angriff", 38, False, angriff, marken={"treffer": 16, "nochmal": 25}), zuenden(tief, bei, extra), tod(tief, bei, unten=4.6)]


# ================================================================== Dschungel: die Schnappfalle

@clips("dschungel")
def _():
    tief = 0.3
    hals = ("hals", "hals2", "kopf")

    def bei(h, k):
        h.dreh("ranke", 8 * h.welle(0.4), 14 * h.welle(0.4, 0.25), 0)

    def ruhe(h):
        a = h.welle(0.3)
        stand(h, tief + 0.25 * a, 0, 0, 0.8 * h.welle(0.15))
        h.dreh("hals", 4 * a, 7 * h.welle(0.15), 6 * h.welle(0.15, 0.25))
        h.dreh("hals2", -5 * h.welle(0.3, 0.12), 6 * h.welle(0.15, 0.1), -4 * h.welle(0.15, 0.2))
        h.dreh("kopf", 3 * h.welle(0.3, 0.3), 5 * h.welle(0.15, 0.2), -4 * h.welle(0.15, 0.3))
        h.dreh("kiefer", 7 + 6 * h.welle(0.3, 0.2))
        bei(h, 1)
        h.fuesse()

    def tarn(h, k, fuesse=False):
        """Eine große geschlossene Knospe zwischen Blättern."""
        if fuesse:
            h.fuesse({b: ((-3.4 if b[1] == "l" else 3.4) * k, 0, (-3.0 if b[0] == "v" else 3.0) * k) for b in h.w.info["beine"]})
        else:
            h.schieb("leib", 0, -4.0 * k, 0)
            h.dreh("hals", 22 * k, 0, 0)
            h.dreh("hals2", -10 * k, 0, 0)
            h.schieb("hals2", 0, -2.4 * k, 0)
            h.dreh("kopf", -74 * k, 0, 0)
            h.schieb("kopf", 0, -3.2 * k, 0)
            h.dreh("kiefer", -6 * k)

    def angriff(h):
        """Samenwurf: Er pflückt eine Kapsel von seinem Bauch, holt aus und schleudert sie."""
        t = h.t
        p = kf(t, (0, 0.0), (7, 1.0), (10, 1.0), (15, 0.0))                          # hinunter zur Kapsel
        a = kf(t, (9, 0.0), (17, 1.0), (18, 1.05), (21, -1.0, "e"), (27, -0.6), (38, 0.0))    # ausholen, werfen
        w = nach(t, 21, 3.0, 0.2)
        stand(h, tief + 0.6 * p + 0.8 * max(0, a), 5 * p - 9 * a, -8 * p, 5 * p, -1.0 * a)
        h.dreh("hals", 34 * p - 26 * a + w * 5, 30 * p, 16 * p)
        h.dreh("hals2", 42 * p - 30 * a, 26 * p, 10 * p)
        h.dreh("kopf", 34 * p - 26 * a + w * 9, 20 * p, 0)
        h.dreh("kiefer", kf(t, (0, 6.0), (6, 40.0), (9, 2.0, "e"), (18, 2.0), (21, 46.0, "e"), (28, 30.0), (38, 7.0)))
        h.glut = kf(t, (0, 1.0), (17, 1.3), (21, 2.0), (38, 1.0))
        bei(h, 1)
        h.fuesse()

    def extra(h, k, p):
        h.dreh("hals", -10 * k, 0, math.sin(h.t * 1.7) * 7 * k)
        h.dreh("hals2", 8 * k, 0, math.sin(h.t * 1.7 + 1) * -7 * k)

    def faellt(h, k, a):
        h.dreh("hals", -20 * a + 26 * k, 0, 24 * k)
        h.dreh("hals2", -14 * a + 24 * k, 0, 18 * k)

    return [Clip("ruhe", 100, True, ruhe), schauen(tief, bei, hals, 60), nenne(gangart(bei, 8.6, 3.2, 0.66, breit=0.94, tief=0.7, wipp=0.4, roll=3.0, nick=1.4, gier=3.0, kopf=hals, kiefer=6), "gang"),
            nenne(gangart(bei, 11.0, 4.6, 0.46, "trab", breit=0.95, tief=1.3, wipp=0.9, roll=3.4, nick=2.6, gier=4.0, lehn=8, kopf=hals, kiefer=18), "lauf"), treffer(tief, bei),
            *hin(tarn, tief, bei, 16), Clip("angriff", 38, False, angriff, marken={"pfluecken": 8, "treffer": 21}), zuenden(tief, bei, extra, kopf=("kopf",)), tod(tief, bei, faellt, unten=4.0, kipp=64)]


# ================================================================== Sumpf: der Blähbauch

@clips("sumpf")
def _():
    tief = 0.5
    BL = ("blase1", "blase2", "blase3", "blase4", "blase5", "blase6")

    def blasen(h, k=1.0, gross=0.0):
        for i, b in enumerate(BL):
            g = 1 + 0.06 * h.welle(0.45 + 0.05 * (i % 3), i * 0.17) * k + gross * (0.8 + 0.2 * (i % 2))
            h.gross(b, g)

    def bei(h, k):
        blasen(h, 1)

    def ruhe(h):
        a = h.welle(0.5)
        stand(h, tief + 0.22 * a, 0.6 * a)
        g = 1 + 0.16 * max(0.0, h.welle(0.5, 0.1)) + 0.05
        h.gross("kehlsack", g, g, g)
        h.dreh("kopf", 1.2 * a, 3 * h.welle(0.125), 0)
        h.dreh("kiefer", 2 + 2 * h.welle(0.25))
        bei(h, 1)
        h.fuesse()

    def hopp(weit, hoch, boden, lehn, maul):
        """Er hüpft: ducken, abstoßen, fliegen, landen."""
        def fn(h):
            ph = h.t / h.dauer
            if ph < boden:
                u = ph / boden
                y = -tief - 2.6 * bogen_(u) - 0.4
                x = kf(u, (0, 8.0), (0.45, 4.0), (1, -14.0, "e")) + lehn
                duck = bogen_(u)
            else:
                u = (ph - boden) / (1 - boden)
                y = -tief - 0.4 + hoch * 4 * u * (1 - u)
                x = kf(u, (0, -14.0), (0.5, -2.0), (1, 8.0)) + lehn
                duck = 0.0
            h.schieb("leib", 0, y, 0)
            h.dreh("leib", x, 0, 0)
            h.gross("leib", 1 + 0.08 * duck, 1 - 0.08 * duck, 1 + 0.04 * duck)
            h.dreh("kopf", -x * 0.6, 0, 0)
            h.dreh("kiefer", maul * (1 - duck))
            g = 0.10 * duck - 0.06 * (1 - duck)
            blasen(h, 0.5, g)
            for b, (_, _, fu) in h.w.info["beine"].items():
                vorn = b[0] == "v"
                p = (ph + (0.05 if vorn else 0.0)) % 1.0
                if p < boden:
                    s = 0.5 - p / boden
                    h.fuss(b, (fu[0], 0, fu[2] + s * weit))
                else:
                    q = (p - boden) / (1 - boden)
                    s = -0.5 + sanft(q)
                    lang = bogen_(q)
                    nachzug = -7.0 * bogen_(min(1.0, q * 1.7)) if not vorn else 3.0 * bogen_(q)
                    h.fuss(b, (fu[0] * (1 - 0.1 * lang), max(0.0, (y + tief + 0.4) * (0.8 if vorn else 0.62)) + 2.0 * lang, fu[2] + s * weit + nachzug))
        return Clip("", 20, True, fn, weit / boden)

    def tarn(h, k, fuesse=False):
        """Im Morast versunken; nur die Augen und das Seerosenblatt sehen heraus."""
        if fuesse:
            h.fuesse({b: ((1.6 if b[1] == "l" else -1.6) * k, -3.0 * k, 0) for b in h.w.info["beine"]})
        else:
            h.schieb("leib", 0, -10.5 * k, 0)
            h.gross("leib", 1 + 0.08 * k, 1 - 0.12 * k, 1 + 0.05 * k)
            h.dreh("kopf", -4 * k, 0, 0)

    def angriff(h):
        """Faulgas: Er pumpt Blasen und Kehlsack prall auf und bläst eine Wolke aus, die gleich darauf zündet."""
        t = h.t
        voll = kf(t, (0, 0.0), (13, 1.0), (16, 1.08), (34, 0.0, "l"), (46, 0.0))
        aus = kf(t, (14, 0.0), (17, 1.0, "a"), (31, 1.0), (38, 0.0))
        stand(h, tief - 1.4 * voll + 0.6 * aus, -15 * voll + 15 * aus, 0, math.sin(t * 2.9) * 1.6 * aus)
        h.gross("leib", 1 + 0.10 * voll, 1 + 0.05 * voll, 1 + 0.06 * voll)
        h.gross("kehlsack", 1 + 0.62 * voll, 1 + 0.72 * voll, 1 + 0.55 * voll)
        blasen(h, 1, 0.36 * voll - 0.16 * aus)
        h.dreh("kopf", -10 * voll + 12 * aus, 10 * math.sin((t - 16) * 0.36) * aus, 0)
        h.dreh("kiefer", 34 * aus + 2)
        lider(h, 1 - 0.5 * aus)
        h.glut = 1 + 0.9 * voll + 0.4 * aus
        h.fuesse()

    def extra(h, k, p):
        g = 1 + 0.42 * k + 0.12 * k * p
        h.gross("kehlsack", g, g, g)
        for i, b in enumerate(BL):
            h.gross(b, 1 + (0.36 + 0.10 * math.sin(h.t * 1.9 + i)) * k)

    def faellt(h, k, a):
        for b in BL:
            h.gross(b, 1 - 0.55 * k, 1 - 0.7 * k, 1 - 0.55 * k)
        h.gross("kehlsack", 1 - 0.3 * k)

    return [Clip("ruhe", 80, True, ruhe), schauen(tief, bei, weit=24), nenne(hopp(13.0, 5.0, 0.52, 0, 3), "gang", 16), nenne(hopp(17.0, 9.0, 0.42, 2, 12), "lauf", 16), treffer(tief, bei),
            *hin(tarn, tief, bei, 14), Clip("angriff", 46, False, angriff, marken={"treffer": 17, "ende": 32}), zuenden(tief, bei, extra, dick=0.22), tod(tief, bei, faellt, unten=3.0, kipp=150)]


# ================================================================== Küste: die Krabbe im Schneckenhaus

@clips("kueste")
def _():
    tief = 0.3

    def bei(h, k):
        h.dreh("arm_l", 5 * h.welle(0.3), 0, 4 * h.welle(0.3, 0.2))
        h.dreh("arm_r", 5 * h.welle(0.3, 0.4), 0, -4 * h.welle(0.3, 0.1))
        h.dreh("kiefer", 7 * h.welle(1.0), 0, 3 * h.welle(0.5))

    def ruhe(h):
        a = h.welle(0.3)
        stand(h, tief + 0.3 * a, 0, 0, 1.0 * h.welle(0.15))
        h.dreh("kopf", 1.5 * h.welle(0.3, 0.3), 6 * h.welle(0.15), 2 * h.welle(0.15, 0.2))
        bei(h, 1)
        h.fuesse()

    def tarn(h, k, fuesse=False):
        """Ein leeres Schneckenhaus, das am Strand liegt."""
        if fuesse:
            h.fuesse({b: ((-6.0 if b[1] == "l" else 6.0) * k, 0.4 * k, (-3.4 if b[0] == "v" else 3.4) * k) for b in h.w.info["beine"]})
        else:
            h.schieb("leib", 0, -3.6 * k, 0)
            h.gross("leib", 1 - 0.12 * k, 1 - 0.30 * k, 1 - 0.12 * k)
            h.gross("kopf", 1 / (1 - 0.12 * k), 1 / (1 - 0.30 * k), 1 / (1 - 0.12 * k))
            h.schieb("kopf", 0, -8.4 * k, 0)
            h.dreh("kopf", 14 * k, 0, 9 * k)
            for s, z in (("arm_l", 1), ("arm_r", -1)):
                h.gross(s, 1 - 0.7 * k)

    def angriff(h):
        """Tangseil: Er wirbelt den Arm zurück, wirft ihn aus – und zieht, was er erwischt, zu sich heran."""
        t = h.t
        aus = kf(t, (0, 0.0), (8, 1.0), (9, 1.0), (12, -1.0, "e"), (15, -0.92), (30, -0.55), (40, 0.0))
        zug = kf(t, (14, 0.0), (18, 1.0), (22, 0.45), (26, 1.0), (31, 0.5), (40, 0.0))
        stand(h, tief + 0.9 * zug, -7 * aus * 1.0 - 14 * zug, 18 * aus, 0, -2.4 * zug - 1.0 * aus)
        h.dreh("kopf", 6 * max(0, -aus), -14 * aus, 0)
        h.dreh("arm_r", kf(t, (0, 0.0), (8, 70.0), (12, -84.0, "e"), (30, -70.0), (40, 0.0)), 0, -20 * max(0, aus))
        h.dreh("arm2_r", kf(t, (0, 0.0), (8, 50.0), (12, -16.0, "e"), (30, -24.0), (40, 0.0)), 0, 0)
        h.dreh("arm3_r", kf(t, (0, 0.0), (8, 40.0), (12, 0.0, "e"), (40, 0.0)), 0, 0)
        h.dreh("arm_l", -30 * zug, 0, 0)
        h.straff = kf(t, (0, 0.2), (8, 0.7), (30, 0.7), (40, 0.0))
        h.glut = kf(t, (0, 1.0), (12, 2.0), (30, 1.6), (40, 1.0))
        h.dreh("kiefer", 10 * math.sin(t * 1.9))
        h.fuesse()

    def schwimmen(h):
        c = TAU * h.t / h.dauer
        stand(h, tief - 1.0 + 0.6 * math.sin(c), 34 + 5 * math.sin(c), 0, 3 * math.sin(c + 0.8))
        h.dreh("kopf", -20 - 5 * math.sin(c - 0.5), 0, 0)
        for i, b in enumerate(h.w.info["beine"]):
            s = 1 if b[1] == "l" else -1
            p = c + (0 if b[0] == "v" else 1.1)
            h.dreh("ober_" + b, 26 * math.sin(p), 0, s * (-10 + 26 * math.cos(p)))
            h.dreh("unter_" + b, 20 * math.sin(p - 0.8), 0, s * (34 + 18 * math.cos(p - 0.8)))
        h.dreh("arm_l", 36 + 14 * math.sin(c - 0.6), 0, 0)
        h.dreh("arm_r", 36 + 14 * math.sin(c + 0.6), 0, 0)
        h.dreh("kiefer", 9 * math.sin(2 * c))

    def extra(h, k, p):
        h.dreh("arm_l", -50 * k, 0, -26 * k + 6 * math.sin(h.t * 2.3) * k)
        h.dreh("arm_r", -50 * k, 0, 26 * k + 6 * math.sin(h.t * 2.6) * k)
        h.schieb("kopf", 0, 1.4 * k + 0.6 * k * p, 0)

    def faellt(h, k, a):
        h.schieb("kopf", 0, -3.0 * k, 0)

    folge = {"vl": 0.0, "hr": 0.05, "vr": 0.5, "hl": 0.55}
    return [Clip("ruhe", 80, True, ruhe), schauen(tief, bei, weit=40, rucken=1.0), nenne(gangart(bei, 9.0, 2.8, 0.6, folge, breit=0.94, tief=0.5, wipp=0.35, roll=2.4, nick=1.0, gier=3.0, dreh=62), "gang"),
            nenne(gangart(bei, 12.0, 4.0, 0.46, folge, breit=0.96, tief=1.0, wipp=0.7, roll=3.0, nick=1.6, gier=4.0, lehn=4, dreh=74), "lauf"), Clip("schwimmen", 20, True, schwimmen, 22.0),
            treffer(tief, bei), *hin(tarn, tief, bei, 14), Clip("angriff", 40, False, angriff, marken={"treffer": 13, "zug": 18}), zuenden(tief, bei, extra), tod(tief, bei, faellt, unten=3.4, kipp=128)]


# ================================================================== Berge: der Geröllhaufen

@clips("berg")
def _():
    tief = 0.7

    def bei(h, k):
        pass

    def ruhe(h):
        a = h.welle(0.2)
        stand(h, tief + 0.2 * a, 0.5 * a)
        h.gross("leib", 1 + 0.008 * a, 1 + 0.006 * a, 1)
        h.dreh("kopf", 2 + 1.8 * h.welle(0.2, 0.3), 4 * h.welle(0.1), 0)
        h.dreh("kiefer", 2 + 2 * h.welle(0.2, 0.2))
        h.fuesse()

    def kugel(h, k):
        """Zu einer Steinkugel gerollt: Beine und Kopf im Panzer."""
        h.dreh("kopf", 62 * k, 0, 0)
        h.schieb("kopf", 0, -1.6 * k, -5.6 * k)
        h.gross("kopf", 1 - 0.34 * k)
        h.dreh("kiefer", -4 * k)
        h.zeig("stein", kf(k, (0.45, 0.0), (0.92, 1.0)))
        for b, (hu, _, fu) in h.w.info["beine"].items():
            vorn = b[0] == "v"
            m, t = h.lage("leib")
            ziel = m @ np.array([hu[0] * 0.72, 5.2 if vorn else 4.8, 4.4 if vorn else -2.6]) + t
            ist = np.array([fu[0], fu[1], fu[2]])
            h.fuss(b, ist * (1 - k) + ziel * k)
            h.gross("ober_" + b, 1 - 0.36 * k)

    def tarn(h, k, fuesse=False):
        """Ein Felsbrocken."""
        if fuesse:
            kugel(h, k)
        else:
            h.schieb("leib", 0, -4.4 * k, 0)
            h.dreh("leib", 6 * k, 0, 0)

    def einrollen(h):
        k = kf(h.t, (0, 0.0), (4, -0.12), (12, 1.0))
        stand(h, tief - 3.0 * bogen_(h.t / 12.0) + 0.9 * max(0, k), 22 * max(0, k) - 40 * min(0, k), 0, 0, -1.5 * bogen_(h.t / 8.0))
        kugel(h, max(0.0, k))
        h.glut = 1 + max(0, k)

    def rollen(h):
        ph = h.t / h.dauer
        stand(h, tief + 0.9)
        h.dreh("leib", 22 + 360 * ph, 0, 2.5 * math.sin(TAU * ph))
        kugel(h, 1.0)
        h.glut = 2.0

    def ausrollen(h):
        k = kf(h.t, (0, 1.0), (7, -0.08), (16, 0.0))
        w = nach(h.t, 6, 3.0, 0.2)
        stand(h, tief + 0.9 * max(0, k) - w * 0.9, 22 * max(0, k) + w * 7)
        h.dreh("kopf", w * -10, 0, w * 5)
        h.dreh("kiefer", kf(h.t, (4, 0.0), (8, 30.0), (16, 0.0)))
        h.glut = 1 + max(0, k)
        kugel(h, max(0.0, k))

    def extra(h, k, p):
        h.schieb("kopf", 0, 0.6 * k, 0.8 * k)

    def faellt(h, k, a):
        h.schieb("kopf", 0, -2.0 * k, 2.4 * k)

    return [Clip("ruhe", 100, True, ruhe), schauen(tief, bei, weit=30), nenne(gangart(bei, 7.0, 2.4, 0.68, breit=1.0, tief=1.4, wipp=0.5, roll=5.0, nick=1.4, gier=4.0, schwank=0.8), "gang"),
            nenne(gangart(bei, 8.4, 3.6, 0.48, "trab", breit=1.0, tief=1.6, wipp=0.9, roll=5.0, nick=3.4, gier=5.0, lehn=5, schwank=0.8, kiefer=10), "lauf"), treffer(tief), *hin(tarn, tief, bei, 16),
            Clip("angriff", 12, False, einrollen, marken={"los": 11}), Clip("rollen", 10, True, rollen, 58.0), Clip("ausrollen", 16, False, ausrollen), zuenden(tief, bei, extra, dick=0.18),
            tod(tief, bei, faellt, unten=4.0, kipp=40)]


# ================================================================== Tiefe: der Kristallträger

@clips("tiefe")
def _():
    tief = 0.4
    SCH = ("scherbe1", "scherbe2", "scherbe3", "scherbe4")

    def bei(h, k):
        for i, b in enumerate(SCH):
            h.schieb(b, 0, 0.9 * h.welle(0.3, i * 0.27), 0)
            h.dreh(b, 0, 40 * h.welle(0.1, i * 0.2), 10 * h.welle(0.2, i * 0.33))

    def ruhe(h):
        a = h.welle(0.22)
        stand(h, tief + 0.25 * a, 0, 0, 0.7 * h.welle(0.11))
        h.dreh("kopf", 1.4 * h.welle(0.22, 0.3), 5 * h.welle(0.11), 0)
        h.glut = 1 + 0.35 * h.welle(0.44, 0.1)
        bei(h, 1)
        h.fuesse()

    def tarn(h, k, fuesse=False):
        """Eine Druse: Der Leib liegt am Boden, nur die Kristalle ragen auf."""
        if fuesse:
            h.fuesse({b: ((-1.6 if b[1] == "l" else 1.6) * k, 0, 0) for b in h.w.info["beine"]})
        else:
            h.schieb("leib", 0, -5.0 * k, 0)
            h.dreh("leib", 10 * k, 0, 0)
            h.dreh("kopf", 38 * k, 0, 0)
            h.schieb("kopf", 0, -4.6 * k, -1.0 * k)
            for i, b in enumerate(SCH):
                h.schieb(b, 0, (-6.6, -5.4, -2.4, -9.0)[i] * k, 0)

    def angriff(h):
        """Kristallspeere: Er hebt die Vorderbeine und stößt sie in den Stein; in einer Reihe schießen Kristalle hoch."""
        t = h.t
        auf = kf(t, (0, 0.0), (10, 1.0), (11, 1.0), (14, -0.7, "e"), (28, -0.55), (38, 0.0))
        w = nach(t, 14, 4.4, 0.2)
        stand(h, tief - 1.6 * max(0, auf) + 2.4 * max(0, -auf), -22 * auf + w * 3, 0, 0, -1.6 * auf)
        h.dreh("kopf", -10 * max(0, auf) + 16 * max(0, -auf), 0, 0)
        bei(h, 1)
        fall = kf(t, (6, 0.0), (11, -1.0), (14, 1.0, "e"), (28, 1.0), (38, 0.0))
        for i, b in enumerate(SCH):
            h.schieb(b, 0, -5.0 * fall if fall > 0 else -3.0 * fall, 2.0 * max(0, fall))
        hoch = kf(t, (1, 0.0), (10, 1.0), (11, 1.0), (14, 0.0, "e"))
        vor = kf(t, (3, 0.0), (12, 1.0), (29, 1.0), (37, 0.0))
        rein = kf(t, (13, 0.0), (15, 1.0), (28, 1.0), (33, 0.0))
        h.glut = kf(t, (0, 1.0), (11, 1.8), (14, 2.8), (28, 1.6), (38, 1.0))
        h.fuesse({b: ((-1.5 if b == "vl" else 1.5) * vor, 11.0 * hoch - 2.0 * rein, 2.4 * vor) for b in ("vl", "vr")})

    def extra(h, k, p):
        for i, b in enumerate(SCH):
            a = h.t * 0.35 * (1 if i % 2 else -1)
            h.schieb(b, (-3.0 if i % 2 == 0 else 3.0) * k * (0.5 + 0.5 * math.cos(a)), 3.0 * k, 3 * k * math.sin(a))

    def faellt(h, k, a):
        for i, b in enumerate(SCH):
            h.schieb(b, (12.0, 2.0, 6.0, 0.0)[i] * k * -0.3, -(15.0, 12.0, 8.6, 18.0)[i] * k * 0.4, 0)

    return [Clip("ruhe", 100, True, ruhe), schauen(tief, bei, weit=36, rucken=1.0), nenne(gangart(bei, 9.0, 3.6, 0.68, breit=0.95, tief=0.7, wipp=0.3, roll=2.4, nick=1.0, gier=2.4), "gang"),
            nenne(gangart(bei, 12.0, 5.2, 0.48, "trab", breit=0.97, tief=1.2, wipp=0.7, roll=2.8, nick=2.2, gier=3.4, lehn=6), "lauf"), treffer(tief, bei), *hin(tarn, tief, bei, 16),
            Clip("angriff", 38, False, angriff, marken={"treffer": 14}), zuenden(tief, bei, extra, dick=0.13), tod(tief, bei, faellt, unten=5.0, kipp=58)]


# ================================================================== Nether: der Glühende

@clips("glut")
def _():
    tief = 0.8
    FL = ("flamme1", "flamme2", "flamme3")

    def flammen(h, k=1.0, neig=0.0):
        for i, b in enumerate(FL):
            s = 1 + 0.16 * h.welle(3.1 + i * 0.7, i * 0.3) + 0.10 * h.welle(5.3 + i, i * 0.21)
            h.gross(b, 1 + 0.05 * h.welle(2.7, i * 0.4), max(0.05, s * k), 1 + 0.05 * h.welle(2.3, i * 0.2))
            h.dreh(b, neig + 5 * h.welle(2.0, i * 0.3), 0, 7 * h.welle(1.6 + 0.4 * i, i * 0.25))

    def bei(h, k):
        flammen(h, 0.8 + 0.2 * k)

    def ruhe(h):
        a = h.welle(0.45)
        stand(h, tief + 0.2 * a, 0, 0, 0.9 * h.welle(0.225))
        h.gross("leib", 1 + 0.014 * a, 1, 1 + 0.014 * a)
        h.dreh("kopf", 2 * h.welle(0.45, 0.3), 5 * h.welle(0.225), -1.2 * h.welle(0.225, 0.1))
        h.dreh("kiefer", 7 + 5 * h.welle(0.45, 0.2))
        h.glut = 1 + 0.22 * h.welle(0.9, 0.1)
        bei(h, 1)
        h.fuesse()

    def tarn(h, k, fuesse=False):
        """Abgekühlte Basaltsäulen: die Flamme aus, alles dunkel."""
        if fuesse:
            h.fuesse({b: ((-1.4 if b[1] == "l" else 1.4) * k, 0, (-1.2 if b[0] == "v" else 1.2) * k) for b in h.w.info["beine"]})
        else:
            h.schieb("leib", 0, -3.6 * k, 0)
            h.dreh("leib", 16 * k, 0, 0)
            h.dreh("kopf", 30 * k, 0, 0)
            h.schieb("kopf", 0, -2.4 * k, -1.2 * k)
            for b in FL:
                h.gross(b, 1 - 0.9 * k, 1 - 0.96 * k, 1 - 0.9 * k)

    def angriff(h):
        """Er brüllt, die Flamme schießt hoch …"""
        t = h.t
        k = kf(t, (0, 0.0), (5, -0.6), (10, 1.0, "a"), (16, 1.0), (22, 0.2))
        z = math.sin(t * 5.0) * max(0, k)
        stand(h, tief + 1.4 * max(0, -k) - 0.8 * max(0, k), -14 * k, 0, z * 1.4, -0.8 * k)
        h.dreh("kopf", -22 * max(0, k) + 16 * max(0, -k), 0, z * 3)
        h.dreh("kiefer", 40 * max(0, k))
        flammen(h, 1 + 0.9 * max(0, k))
        h.glut = 1 + 1.4 * max(0, k)
        h.fuesse({b: ((1.2 if b[1] == "l" else -1.2) * max(0, k), 0, 0) for b in h.w.info["beine"]})

    def brand(h, k):
        flammen(h, 1.5, -44)
        h.dreh("kiefer", 14)
        h.glut = 2.0

    def extra(h, k, p):
        for b in FL:
            h.gross(b, 1 + 0.3 * k, 1 + 1.0 * k, 1 + 0.3 * k)

    def faellt(h, k, a):
        for b in FL:
            h.gross(b, 1 - 0.9 * k)

    return [Clip("ruhe", 80, True, ruhe), schauen(tief, bei, weit=40, rucken=1.0), nenne(gangart(bei, 7.4, 3.0, 0.6, breit=0.94, tief=1.4, wipp=0.5, roll=4.0, nick=1.6, gier=4.0, kiefer=8), "gang"),
            nenne(gangart(bei, 9.0, 4.6, 0.44, "trab", breit=0.94, tief=1.8, wipp=1.0, roll=4.0, nick=3.4, gier=6.0, lehn=15, kiefer=22), "lauf"),
            nenne(gangart(brand, 10.0, 5.0, 0.36, "galopp", breit=0.94, tief=2.0, wipp=1.4, roll=2.0, nick=7.0, gier=2.0, lehn=22, einmal=True, kiefer=24), "sturm"), treffer(tief, bei),
            *hin(tarn, tief, bei, 14), Clip("angriff", 22, False, angriff, marken={"los": 18}), zuenden(tief, bei, extra, dick=0.2), tod(tief, bei, faellt, unten=5.0)]


# ================================================================== Ende: die Leere in Schalen

@clips("leere")
def _():
    SC = tuple(f"schale{i}" for i in range(1, 7))
    WK = [math.radians(30 + i * 60) for i in range(6)]

    def schalen(h, k=1.0, auf=0.0, dreh=0.0):
        """Die Schalen atmen; {@code auf}: so weit (Bildpunkte) gehen sie auseinander."""
        for i, b in enumerate(SC):
            r = auf + 0.35 * h.welle(0.4, i * 0.16) * k + 0.3
            h.schieb(b, math.cos(WK[i]) * r, (0.5 * h.welle(0.3, i * 0.21)) * k, math.sin(WK[i]) * r)
            if dreh:
                h.dreh(b, math.sin(WK[i]) * dreh, 0, -math.cos(WK[i]) * dreh)

    def splitter(h, k=1.0, zieh=0.0, breit=0.0):
        """Statt der Beine: Splitter, die unter ihm hängen."""
        for i, b in enumerate(h.w.info["beine"]):
            s = 1 if b[1] == "l" else -1
            v = 1 if b[0] == "v" else -1
            h.schieb("ober_" + b, s * breit, 0.4 * h.welle(0.45, i * 0.23) * k, v * breit)
            h.dreh("ober_" + b, zieh * 0.5 + 4 * h.welle(0.45, i * 0.25) * k, 0, s * 3 * h.welle(0.3, i * 0.2) * k)
            h.schieb("unter_" + b, 0, 0.5 * h.welle(0.45, i * 0.23 - 0.12) * k - 0.3, 0)
            h.dreh("unter_" + b, zieh + 6 * h.welle(0.45, i * 0.25 - 0.1) * k, 0, 0)

    def schweb(h, hoch=2.0, k=1.0):
        h.schieb("leib", 0, hoch + 0.9 * h.welle(0.25) * k, 0)

    def ruhe(h):
        schweb(h)
        h.dreh("leib", 1.5 * h.welle(0.25, 0.2), 0, 1.5 * h.welle(0.125))
        h.schieb("kopf", 0, 0.5 * h.welle(0.25, 0.35), 0)
        h.dreh("kopf", 2 * h.welle(0.25, 0.3), 7 * h.welle(0.125), 3 * h.welle(0.125, 0.2))
        schalen(h)
        splitter(h)
        h.glut = 1 + 0.25 * h.welle(0.5)

    def umsehen(h):
        y = kf(h.t, (0, 0.0), (12, 70.0), (26, 70.0), (44, -70.0), (54, -70.0), (70, 0.0))
        schweb(h)
        h.dreh("leib", 0, y * 0.15, 0)
        h.dreh("kopf", -4, y, y * 0.12)
        schalen(h, 1, 0.6)
        splitter(h)

    def gleiten(lehn, hz):
        def fn(h):
            schweb(h, 2.2)
            h.dreh("leib", lehn + 2 * h.welle(hz), 0, 3 * h.welle(hz * 0.5))
            h.dreh("kopf", -lehn * 0.8, 0, -2 * h.welle(hz * 0.5, 0.1))
            schalen(h, 1, 0.3, -lehn * 0.25)
            splitter(h, 1, lehn * 1.3)
        return fn

    def getroffen(h):
        a = kf(h.t, (0, 0.0), (2.2, 1.0, "a"), (11, 0.0))
        schweb(h)
        h.schieb("leib", 0, 0.8 * a, -2.0 * a)
        h.dreh("leib", -14 * a, 10 * a, 8 * a)
        h.dreh("kopf", -14 * a, -14 * a, 8 * a)
        schalen(h, 1, 2.4 * a, 8 * a)
        splitter(h, 1, -20 * a)
        lider(h, 1 - 0.7 * a)
        h.glut = 1 + a

    def tarn(h, k, fuesse=False):
        """Ein Häufchen Endstein: Alles liegt am Boden, die Leere ist zu."""
        if fuesse:
            return
        h.schieb("leib", 0, -10.6 * k + 2.0 * (1 - k), 0)
        h.dreh("leib", 7 * k, 0, 6 * k)
        h.schieb("kopf", 1.0 * k, -5.0 * k, 0.4 * k)
        h.dreh("kopf", 34 * k, 0, -8 * k)
        h.gross("leib", 1 + 0.08 * k, 1 - 0.14 * k, 1 + 0.08 * k)
        for i, b in enumerate(SC):
            h.schieb(b, math.cos(WK[i]) * -0.9 * k, 0, math.sin(WK[i]) * -0.9 * k)
        for b in h.w.info["beine"]:
            s = 1 if b[1] == "l" else -1
            v = 1 if b[0] == "v" else -1
            h.dreh("ober_" + b, 0, 0, s * 96 * k)
            h.schieb("ober_" + b, s * -1.2 * k, 5.4 * k, v * -0.6 * k)
            h.gross("ober_" + b, 1 - 0.3 * k)

    def tarnen(h):
        tarn(h, 1.0)
        lider(h, 0.0)
        h.glut = 0.0

    def auf(h):
        k = kf(h.t, (0, 1.0), (3, 1.0), (10, -0.12, "a"), (16, 0.0))
        tarn(h, k)
        schalen(h, 1 - max(0, k), 3.0 * bogen_((h.t - 3) / 12.0), 20 * bogen_((h.t - 3) / 12.0))
        splitter(h, 1 - max(0, k))
        lider(h, kf(h.t, (0, 0.0), (3, 0.0), (6, 1.2), (16, 1.0)))
        h.glut = kf(h.t, (0, 0.0), (3, 0.0), (7, 2.4, "a"), (16, 1.0))

    def ab(h):
        k = kf(h.t, (0, 0.0), (14, 1.05), (18, 1.0))
        tarn(h, k)
        schalen(h, 1 - min(1, k), 0)
        splitter(h, 1 - min(1, k))
        lider(h, 1 - min(1, k))
        h.glut = 1 - min(1, k)

    def angriff(h):
        """Sog: Die Schalen klappen auf, die Leere reißt alles heran – dann schlagen sie zu."""
        t = h.t
        k = kf(t, (0, 0.0), (6, -0.25), (13, 1.0, "a"), (44, 1.12), (47, -0.18, "e"), (56, 0.0))
        p = max(0.0, k)
        schweb(h, 2.0 + 2.6 * p)
        h.dreh("leib", -6 * p, (t - 13) * 7.0 * 0, 2 * math.sin(t * 2.7) * p)
        h.dreh("kopf", -16 * p, 0, math.sin(t * 1.9) * 5 * p)
        h.schieb("kopf", 0, 2.6 * p, 0)
        schalen(h, 1, 5.4 * p - 1.0 * max(0, -k), 34 * p)
        splitter(h, 1, 0, 2.2 * p)
        lider(h, 1 + 0.3 * p)
        g = 1 + 0.16 * p * math.sin(t * 1.4)
        h.glut = 1 + 1.8 * p * g

    def zuend(h):
        u = sanft(h.t / h.dauer) ** 0.8
        schweb(h, 2.0 + 2.0 * u)
        h.dreh("leib", -5 * u, 0, math.sin(h.t * 4.1) * 1.8 * u)
        h.schieb("leib", math.sin(h.t * 4.7) * 0.3 * u, 0, math.sin(h.t * 5.3) * 0.3 * u)
        schalen(h, 1, (3.4 + 1.6 * math.sin(h.t * 1.5)) * u, 24 * u)
        splitter(h, 1, 0, 1.6 * u)
        h.schieb("kopf", 0, 2.0 * u, 0)
        h.dreh("kopf", -14 * u, 0, math.sin(h.t * 2.9) * 5 * u)
        h.gross("augen", 1 + 0.4 * u, 1 + 0.3 * u, 1)
        h.glut = 1 + 1.6 * u

    def sterben(h):
        k = kf(h.t, (0, 0.0), (5, 0.0), (17, 1.0, "e"), (30, 1.0))
        a = kf(h.t, (0, 0.0), (4, 1.0, "a"), (9, 0.0))
        schweb(h, 2.0 * (1 - k), 1 - k)
        h.schieb("leib", 0, -7.0 * k, 0)
        h.dreh("leib", 10 * k, 0, 8 * k)
        h.schieb("kopf", 2.0 * k, -8.6 * k + 2 * a, 5.6 * k)
        h.dreh("kopf", 60 * k - 20 * a, 0, 30 * k)
        for i, b in enumerate(SC):
            r = 5.0 * k + 3.0 * a
            h.schieb(b, math.cos(WK[i]) * r, -5.0 * k, math.sin(WK[i]) * r)
            h.dreh(b, math.sin(WK[i]) * 74 * k, 0, -math.cos(WK[i]) * 74 * k)
        for b in h.w.info["beine"]:
            s = 1 if b[1] == "l" else -1
            h.dreh("ober_" + b, 0, 0, s * 70 * k)
            h.schieb("ober_" + b, s * 4 * k, 2.0 * k, 0)
        lider(h, 1 - k)
        h.glut = kf(h.t, (0, 1.0), (4, 2.0), (17, 0.6), (27, 0.0))

    def weg(h):
        """Weg: Er zieht sich zu einem Faden zusammen."""
        k = kf(h.t, (0, 0.0), (6, 1.0, "e"))
        schweb(h)
        schalen(h, 1, -0.6 * k)
        splitter(h)
        h.gross("leib", 1 - 0.94 * k, 1 + 0.7 * k, 1 - 0.94 * k)
        h.dreh("leib", 0, 200 * k, 0)
        h.glut = 1 + 2 * k

    def da(h):
        k = kf(h.t, (0, 1.0), (6, -0.10, "a"), (10, 0.0))
        schweb(h)
        schalen(h, 1, 2.4 * bogen_(h.t / 10.0), 14 * bogen_(h.t / 10.0))
        splitter(h)
        h.gross("leib", 1 - 0.94 * max(0, k) - 0.8 * min(0, k), 1 + 0.7 * k, 1 - 0.94 * max(0, k) - 0.8 * min(0, k))
        h.dreh("leib", 0, -200 * max(0, k), 0)
        h.glut = 1 + 2 * max(0, k)

    return [Clip("ruhe", 80, True, ruhe), Clip("umsehen", 70, False, umsehen), Clip("gang", 40, True, gleiten(9, 0.5), 26.0), Clip("lauf", 40, True, gleiten(20, 1.0), 40.0), Clip("treffer", 11, False, getroffen),
            Clip("tarn", 60, True, tarnen), Clip("auf", 16, False, auf, marken={"da": 6}), Clip("ab", 18, False, ab), Clip("angriff", 56, False, angriff, marken={"treffer": 13, "schluss": 47}),
            Clip("weg", 6, False, weg), Clip("da", 10, False, da), Clip("zuenden", 30, False, zuend), Clip("tod", 30, False, sterben)]


# ================================================================== Der Riese

@clips("riese")
def _():
    tief = 2.6

    def bei(h, k):
        pass

    def ruhe(h):
        a = h.welle(0.17)
        stand(h, tief + 0.7 * a, 0.6 * a, 0, 0.8 * h.welle(0.085))
        h.gross("leib", 1 + 0.010 * a, 1 + 0.008 * a, 1)
        h.dreh("kopf", 2 + 2 * h.welle(0.17, 0.3), 5 * h.welle(0.085), 1.2 * h.welle(0.085, 0.2))
        h.dreh("kiefer", 4 + 3 * h.welle(0.17, 0.2))
        h.glut = 1 + 0.25 * h.welle(0.34)
        h.fuesse()

    def stampfen(h):
        """Erdstoß: beide Vorderbeine hoch, dann mit dem ganzen Gewicht hinunter."""
        t = h.t
        auf = kf(t, (0, 0.0), (15, 1.0), (17, 1.0), (21, -0.5, "e"), (30, -0.3), (44, 0.0))
        w = nach(t, 21, 2.6, 0.14)
        stand(h, tief - 3.0 * max(0, auf) + 3.4 * max(0, -auf) - w * 1.4, -26 * auf + w * 3, 0, 0, -7.0 * auf)
        h.dreh("kopf", -16 * max(0, auf) + 22 * max(0, -auf) - w * 5, 0, 0)
        h.dreh("kiefer", kf(t, (0, 4.0), (15, 30.0), (21, 38.0), (32, 14.0), (44, 4.0)))
        h.glut = kf(t, (0, 1.0), (16, 1.7), (21, 2.6), (44, 1.0))
        hoch = kf(t, (2, 0.0), (15, 1.0), (17, 1.0), (21, 0.0, "e"))
        vor = kf(t, (4, 0.0), (15, 1.0), (32, 0.8), (42, 0.0))
        h.fuesse({b: (0, 17.0 * hoch, 5.0 * vor) for b in ("vl", "vr")})

    def wurzeln(h):
        """Wurzelwald: Er stemmt sich in den Boden; rings um ihn brechen Wurzeln hervor."""
        t = h.t
        k = kf(t, (0, 0.0), (6, -0.3), (16, 1.0), (22, 1.15), (40, 1.0), (54, 0.0))
        p = max(0, k)
        stand(h, tief + 5.6 * p, 12 * p, 0, 1.2 * math.sin(t * 2.2) * p)
        h.gross("leib", 1 + 0.03 * p, 1 - 0.02 * p, 1 + 0.03 * p)
        h.dreh("kopf", 16 * p - 30 * kf(t, (18, 0.0), (23, 1.0, "a"), (40, 0.8), (54, 0.0)), 0, 2 * math.sin(t * 1.9) * p)
        h.dreh("kiefer", kf(t, (0, 4.0), (16, 4.0), (22, 36.0, "a"), (40, 30.0), (54, 4.0)))
        h.glut = 1 + 1.6 * kf(t, (4, 0.0), (22, 1.0), (40, 0.8), (54, 0.0)) * (1 + 0.2 * math.sin(t * 1.3))
        h.fuesse({b: ((3.0 if b[1] == "l" else -3.0) * p, -2.4 * p, (2.4 if b[0] == "v" else -2.4) * p) for b in h.w.info["beine"]})

    def samen(h):
        """Samenregen: Er schüttelt sich, dass die Lampensamen aus Krone und Ranken fliegen."""
        t = h.t
        k = kf(t, (0, 0.0), (8, 1.0), (36, 1.0), (48, 0.0))
        s = math.sin(t * 1.25)
        stand(h, tief + 1.6 * k, -9 * k, 7 * s * k, 7 * math.sin(t * 1.25 + 0.7) * k, 0, 1.6 * s * k)
        h.dreh("kopf", -16 * k, -14 * s * k, 9 * math.sin(t * 1.25 + 1.2) * k)
        h.dreh("kiefer", 22 * k)
        h.glut = 1 + 0.8 * k
        h.fuesse()

    def bruellen(h):
        """Er wird wütend."""
        t = h.t
        k = kf(t, (0, 0.0), (12, -0.7), (20, 1.0, "a"), (48, 1.0), (62, 0.0))
        p, m = max(0, k), max(0, -k)
        z = math.sin(t * 4.3) * p
        stand(h, tief + 3.4 * m - 1.4 * p, 12 * m - 12 * p, 0, z * 0.7, -2.0 * p)
        h.dreh("kopf", 24 * m - 28 * p, 9 * math.sin(t * 0.34) * p, z * 1.4)
        h.dreh("kiefer", 46 * p)
        h.gross("augen", 1 + 0.2 * p, 1 + 0.3 * p, 1)
        h.glut = 1 + 1.8 * p
        h.fuesse()

    def auftauchen(h):
        """Er erhebt sich aus dem Waldboden: Was eben noch ein Hügel war, steht auf."""
        t = h.t
        k = kf(t, (0, 1.0), (14, 0.94), (40, 0.12), (52, -0.05), (62, 0.0))
        w = 1 - sanft((t - 40) / 16.0)
        r = math.sin(t * 3.9) * w * sanft(t / 6.0)
        stand(h, tief + 21.0 * k, 5 * k + r * 0.6, 0, r * 0.9 + 5 * math.sin(t * 0.22) * k)
        h.dreh("kopf", 26 * max(0, k) - 14 * bogen_((t - 34) / 24.0), 0, r * 0.8)
        h.schieb("kopf", 0, -5.0 * max(0, k), -4.0 * max(0, k))
        h.dreh("kiefer", 30 * bogen_((t - 34) / 26.0))
        lider(h, kf(t, (0, 0.0), (18, 0.0), (24, 1.0)))
        h.glut = kf(t, (0, 0.0), (16, 0.2), (28, 1.4), (46, 2.2), (62, 1.0))
        h.fuesse({b: ((2.0 if b[1] == "l" else -2.0) * max(0, k), -1.0 * max(0, k), (2.0 if b[0] == "v" else -2.0) * max(0, k)) for b in h.w.info["beine"]})

    def huegel(h):
        stand(h, tief + 21.0, 5, 0, 0)
        h.dreh("kopf", 26, 0, 0)
        h.schieb("kopf", 0, -5.0, -4.0)
        lider(h, 0.0)
        h.glut = 0.0
        h.fuesse({b: ((2.0 if b[1] == "l" else -2.0), -1.0, (2.0 if b[0] == "v" else -2.0)) for b in h.w.info["beine"]})

    def sterben(h):
        t = h.t
        a = kf(t, (0, 0.0), (12, 1.0), (22, 0.4), (30, 0.0))
        k = kf(t, (0, 0.0), (18, 0.0), (34, 0.45, "e"), (44, 0.5), (60, 1.0, "e"), (80, 1.0))
        w = nach(t, 34, 2.4, 0.2) * 0.6 + nach(t, 60, 2.2, 0.14)
        stand(h, tief + 20.0 * k - 2.0 * a, -20 * a + 8 * k + w * 3, 0, 15 * k + w * 3, -4.0 * a)
        h.dreh("kopf", -26 * a + 30 * k + w * 6, 0, 14 * k)
        h.dreh("kiefer", 44 * a + 16 * k)
        lider(h, kf(t, (0, 1.0), (56, 1.0), (64, 0.0)))
        h.glut = kf(t, (0, 1.0), (12, 2.6), (34, 1.4), (60, 0.8), (78, 0.0))
        h.fuesse({b: ((5.0 if b[1] == "l" else -5.0) * k, 0, (6.0 if b[0] == "v" else -6.0) * k) for b in h.w.info["beine"]})

    return [Clip("ruhe", 120, True, ruhe), schauen(tief, bei, weit=30, dauer=80), nenne(gangart(bei, 19.0, 7.0, 0.68, breit=1.0, tief=4.0, wipp=1.0, roll=2.6, nick=1.0, gier=2.4, schwank=1.4, kiefer=5), "gang", 40),
            nenne(gangart(bei, 22.0, 9.0, 0.54, "trab", breit=1.0, tief=4.8, wipp=1.8, roll=2.6, nick=2.0, gier=3.0, lehn=6, schwank=1.4, kiefer=16), "lauf", 28), treffer(tief),
            Clip("tarn", 60, True, huegel), Clip("auf", 62, False, auftauchen, marken={"da": 24}), Clip("angriff", 44, False, stampfen, marken={"treffer": 21}),
            Clip("wurzeln", 54, False, wurzeln, marken={"treffer": 22}), Clip("samen", 48, False, samen, marken={"los": 10, "ende": 34}), Clip("bruellen", 62, False, bruellen, marken={"los": 20}),
            zuenden(tief, bei, dick=0.08), Clip("tod", 80, False, sterben)]


# ------------------------------------------------------------------ Prüfen und Ansehen

def pruefen(arten) -> None:
    from kriecher import ARTEN
    for a in arten:
        w = ARTEN[a][0]()
        for c in alle(a).values():
            f = [round(c.haltung(w, t).fehlt, 2) for t in np.linspace(0, c.dauer, 41)]
            m = max(f)
            print(f"{a:10s} {c.name:10s} {c.dauer:4.0f} {'Schleife' if c.schleife else '        '} Weg {c.schritt:5.1f}" + (f"  Fuß fehlt {m} bei {np.linspace(0, c.dauer, 41)[f.index(m)]:.1f}" if m > 0.25 else ""))


def bogen(aus: str, art: str, was) -> None:
    from ansehen import bogen as blatt, portrait, wiese
    from gestalt import netz
    from kriecher import ARTEN
    w = ARTEN[art][0]()
    nz = netz(w, max(1.0, w.info.get("fein", 0.5)))
    cl = alle(art)
    if not was:
        was = []
        for c in cl.values():
            n = {"gang": 4, "lauf": 4, "sturm": 3, "angriff": 6, "zuenden": 2, "tod": 3, "auf": 3, "tarn": 1, "ab": 0, "ruhe": 1, "treffer": 1, "umsehen": 1}.get(c.name, 3)
            was += [f"{c.name}@{c.dauer * (i if c.schleife else i + (0.5 if n == 1 else 0)) / max(1, n if c.schleife or n == 1 else n - 1):.1f}" for i in range(n)]
    b, wi = [], wiese()
    hoch = float(__import__("gestalt").ecken(nz.flaechen)[0][..., 1].max())
    for s in was:
        n, t = s.split("@")
        h = cl[n].haltung(w, float(t))
        b.append(portrait(nz, (330, 330), 34, 10, h.pose(), hoehe=hoch, dist=hoch / 16 * 1.9 + 1.8, boden=wi, glut=h.glut, ss=1))
    blatt(b, 7, aus, was)


def zeige_film(aus: str, arten, namen=("ruhe", "gang", "lauf", "angriff", "zuenden")) -> None:
    from PIL import Image
    from ansehen import film, portrait, wiese
    from gestalt import ecken, netz
    from kriecher import ARTEN
    alle_ = []
    for a in arten:
        w = ARTEN[a][0]()
        nz = netz(w, max(1.0, w.info.get("fein", 0.5)))
        alle_.append((w, nz, alle(a), float(ecken(nz.flaechen)[0][..., 1].max())))
    wi = wiese()
    sp = min(4, len(arten))
    ze = (len(arten) + sp - 1) // sp
    g = 300

    def bild(i):
        im = Image.new("RGB", (sp * g, ze * g))
        for j, (w, nz, cl, hoch) in enumerate(alle_):
            t = float(i)
            for n in namen:
                c = cl.get(n) or cl["ruhe"]
                d = c.dauer * (1 if not c.schleife else 1 if c.dauer >= 60 else 3)
                if t < d or n == namen[-1]:
                    break
                t -= d
            h = c.haltung(w, t)
            im.paste(portrait(nz, (g, g), 34, 10, h.pose(), hoehe=hoch, dist=hoch / 16 * 1.9 + 1.8, boden=wi, glut=h.glut, ss=1), (j % sp * g, j // sp * g))
        return im
    film(aus, bild, 60 * 6, 20)


if __name__ == "__main__":
    from kriecher import ARTEN as _A
    if sys.argv[1] == "pruefen":
        pruefen(sys.argv[2:] or list(CLIPS))
    elif sys.argv[1] == "bogen":
        bogen(sys.argv[2], sys.argv[3], sys.argv[4:])
    elif sys.argv[1] == "film":
        zeige_film(sys.argv[2], sys.argv[3:] or list(_A))
