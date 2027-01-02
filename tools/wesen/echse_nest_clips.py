"""
Was die Echsen der Dungeons und die großen tun (2.0, Teil 7): dieselben Künste wie ihre Spinnen, gleich lang und mit denselben Marken ({@link echse_clips#pruefe}), nur auf Echsenart.
"""
from __future__ import annotations

import math

import numpy as np

from bewegung import Clip, bogen_, kf
from spinne_nest_clips import krieger, reiten


def faecher(h, auf: float) -> None:
    """Der Kragen: 0 liegt er am Hals, 1 steht er weit offen."""
    if h.da("kragen"):
        auf = min(1.15, max(0.0, auf))
        h.gross("kragen", 0.40 + 0.60 * auf, 0.40 + 0.60 * auf, 3.2 - 2.2 * auf)


def mit_kragen(c: Clip) -> Clip:
    alt = c.fn

    def fn(h):
        alt(h)
        t, d = h.t, c.dauer
        if c.name == "drohen":
            faecher(h, 1.0 + 0.06 * h.welle(2.0))
        elif c.name in ("treffer", "landen"):
            faecher(h, 0.9 * kf(t, (0, 0.2), (2, 1.0), (d, 0.0)))
        elif c.name in ("sprung", "sturz"):
            faecher(h, 0.9)
        elif c.name == "biss":
            faecher(h, kf(t, (0, 0.0), (4, 0.9), (d, 0.0)))
        elif c.name == "umsehen":
            faecher(h, 0.35 * kf(t, (40, 0.0), (48, 1.0), (60, 1.0), (70, 0.0)))
        elif c.name == "tod":
            faecher(h, kf(t, (0, 0.0), (6, 1.0), (20, 0.5), (40, 0.1)))
        else:
            faecher(h, 0.04 + 0.04 * h.welle(0.5))
    return Clip(c.name, c.dauer, c.schleife, fn, c.schritt, c.marken)


def nest(a, w, art: str, zu, hilfe) -> list[Clip]:
    frei, schwanz, lid, leben, maul, zunge = hilfe
    g, hoch, vorn, hinten = a.g, a.hoch, a.vorn, a.hinten
    s_ = lambda k: 1 if k[0] == "l" else -1  # noqa: E731
    aus: list[Clip] = []

    def auf(h, k, wackel=0.0, hoehe=1.0):
        """Aufgerichtet, Maul auf, die Vorderbeine in der Luft."""
        h.dreh("leib", -27 * k * hoehe, 0, 0)
        h.dreh("huefte", 18 * k * hoehe, 0, 0)
        h.dreh("kopf", 8 * k, 0, 3 * wackel * k)
        h.schieb("leib", 0, 2.4 * g * k * hoehe, -1.0 * g * k)
        h.gross("kiefer", 1 + 0.16 * k, 1 + 0.30 * k, 1)
        maul(h, 0.95 * k)
        zunge(h, 0.7 * k, -8 + 8 * wackel, 0, 0.9)
        schwanz(h, 6 * k, 0, 14 * k, 1.0)
        faecher(h, k * (1.0 + 0.06 * wackel))
        for i, n in enumerate(vorn):
            zu(h, n, (6.4 + 0.6 * wackel * (1 if i else -1)) * g, (hoch + (6.0 * hoehe + 0.8 * wackel) * g), a.kz + (3.0 - 0.8 * wackel) * g, k, 0.15 * k)

    def hieb(h):
        t, d = h.t, h.dauer
        hol = kf(t, (0, 0.35), (1.6, 1.0, "a"), (3.2, 0.0, "e"))
        stoss = kf(t, (1.6, 0.0), (3.6, 1.0, "e"), (6, 0.8), (d, 0.0))
        h.schieb("leib", 0, (0.6 * hol - 0.2 * stoss) * g, (-2.4 * hol + 5.4 * stoss) * g)
        h.dreh("leib", -10 * hol + 6 * stoss, 0, 0)
        h.dreh("kopf", -11 * hol + 6 * stoss, 0, 9 * math.sin(t * 2.2) * kf(t, (4, 0.0), (5, 1.0), (d, 0.0)))
        maul(h, kf(t, (0, 0.6), (1.6, 1.0), (3, 1.0), (4, 0.02, "a"), (d, 0.0)))
        schwanz(h, 5 * hol, 0, 12 * max(hol, stoss), 2.0)
        faecher(h, max(hol, 0.8 * stoss))
        for n in vorn:
            frei(h, n, (0, (1.6 * hol + 2.0 * bogen_((t - 2) / 4)) * g, (0.6 * hol + 3.6 * stoss) * g), max(hol, kf(t, (1.6, 0.0), (2.4, 1.0), (6, 1.0), (d, 0.0))), 0.2 * stoss)
        krieger(h, rumpf=(-10 * hol + 24 * stoss, 22 * hol - 26 * stoss, 0), haupt=(6 * hol - 12 * stoss, -12 * hol + 14 * stoss, 0), arm=(34 * hol - 62 * stoss, 10 * hol - 8 * stoss, -8 * hol),
                lanze=(20 * hol + 54 * stoss, 0, 0), schild=(0, 14 * stoss, 0))

    def liegt(h, k):
        """Eingerollt am Boden (k: 0 steht, 1 schläft)."""
        h.schieb("leib", 0, -(hoch - 3.0) * k, 0)
        h.dreh("huefte", 0, 22 * k, 0)
        schwanz(h, 0, 26 * k)
        h.dreh("kopf", 10 * k, 18 * k, 0)
        for n in a.beine:
            f = a.fuss[n]
            frei(h, n, (-f[0] * 0.22 * k, 0, (-1.5 if n in vorn else 1.5) * g * k), 0.96 * k)

    def schlaf(h):
        k = h.welle(0.125)
        liegt(h, 1.0)
        h.schieb("leib", 0, 0.12 * g * k, 0)
        h.gross("kiefer", 1 + 0.02 * k, 1 + 0.08 * k, 1)
        lid(h, 1.0)
        faecher(h, 0.0)
        h.glut = 0.0
        krieger(h, 0.2, rumpf=(34 + 1.2 * k, 6, 0), haupt=(26, 0, 0), arm=(-18, 0, 0), lanze=(10, 0, 0), arm_l=(-22, 10, 0))

    def erwachen(h):
        t = h.t
        steht = kf(t, (6, 0.0), (20, 1.0))
        k = kf(t, (20, 0.0), (28, 1.0), (36, 1.0), (44, 0.0))
        z = math.sin(t * 1.7) * k
        h.glut = kf(t, (0, 0.0), (5, 1.0))
        leben(h, a, 0.3 * steht)
        if steht < 1:
            liegt(h, 1 - steht)
        lid(h, 1 - kf(t, (0, 0.0), (3, 0.7), (5, 0.2), (8, 1.0)))
        if k > 0.01:
            auf(h, k, z)
        else:
            faecher(h, 0.0)
        krieger(h, 0.2 + 0.8 * steht, rumpf=(34 * (1 - steht) - 14 * k, 6 * (1 - steht), 0), haupt=(26 * (1 - steht) - 18 * k, z * 6, 0), arm=(-18 * (1 - steht) - 40 * k, 0, 0), lanze=(-14 * k, 0, 0),
                arm_l=(-22 * (1 - steht) - 20 * k, 0, 16 * k))

    def spucken(d, wann, name, marke="treffer", laut=True):                           # tief Luft holen, dann stößt der Kopf vor
        def fn(h):
            t = h.t
            k = kf(t, (0, 0.0), (wann * 0.7, 1.0), (d - 5, 0.8), (d, 0.0))
            hol = kf(t, (0, 0.0), (wann * 0.75, 1.0), (wann - 1, 0.0, "e"))
            ruck = kf(t, (wann - 2, 0.0), (wann, 1.0, "e"), (wann + 6, 0.35), (d, 0.0))
            leben(h, a, 0.3)
            h.dreh("leib", -17 * k + 9 * ruck, 0, 0)
            h.dreh("huefte", 12 * k, 0, 0)
            h.schieb("leib", 0, 1.2 * g * k, (-2.4 * hol + 2.8 * ruck) * g)
            h.dreh("kopf", -20 * hol + 14 * ruck, 0, 0)
            h.gross("kiefer", 1 + 0.30 * hol, 1 + 0.65 * hol, 1 + 0.06 * hol)
            maul(h, max(0.2 * hol, min(1.0, 1.4 * ruck)))
            zunge(h, 0.8 * ruck, -6, 0)
            schwanz(h, 7 * k, 0, 10 * k, 1.0)
            faecher(h, max(0.5 * hol, ruck))
            for n in vorn:
                frei(h, n, (0, 3.0 * g * hol, 1.0 * g * hol), hol)
        return Clip(name, d, False, fn, marken={marke: wann} if laut else {})

    def saugen(d, wann, name):
        def fn(h):
            t = h.t
            k = kf(t, (0, 0.0), (7, 1.0), (wann - 1, 1.0), (d, 0.0))
            weg = 1 - 0.8 * kf(t, (wann - 1, 0.0), (wann + 1, 1.0))
            stoss = kf(t, (wann - 2, 0.0), (wann, 1.0, "e"), (wann + 4, 0.7), (d, 0.0))
            leben(h, a, 0.3)
            auf(h, k * weg, 1.4 * math.sin(t * 0.9), 1.1)
            h.schieb("leib", 0, -0.6 * g * stoss, 5.0 * g * stoss)
            h.dreh("leib", 8 * stoss, 0, 0)
            krieger(h, rumpf=(-16 * k + 30 * stoss, 0, 0), haupt=(-10 * k, 0, 0), arm=(-70 * k * (1 - stoss), 0, -10 * k), lanze=(-10 * k + 50 * stoss, 0, 0), arm_l=(-60 * k * (1 - stoss), 26 * k, 20 * k))
        return Clip(name, d, False, fn, marken={"treffer": wann})

    def bruten(d, wann, name):                                                       # tief am Boden, sie presst und schüttelt sich
        def fn(h):
            t = h.t
            k = kf(t, (0, 0.0), (8, 1.0), (wann, 1.0), (d, 0.0))
            z = math.sin(t * 2.2) * k
            press = kf(t, (wann - 3, 0.0), (wann, 1.0, "e"), (d, 0.0))
            leben(h, a, 0.3)
            h.schieb("leib", 0.15 * z * g, -min(hoch * 0.30, 1.6 * g) * k, 0)
            h.dreh("leib", -5 * k, 0, z * 3)
            h.dreh("huefte", 8 * k - 6 * press, z * 5, z * 5)
            h.gross("brut", 1 + 0.07 * z)
            maul(h, 0.5 * k)
            schwanz(h, 14 * k, 0, 10 * k, 2.0)
            faecher(h, 0.4 * k)
            krieger(h, rumpf=(12 * k + 2 * z, 0, 3 * z), haupt=(18 * k, 0, 0), arm=(-30 * k, 0, 0), lanze=(-24 * k, 0, 0), arm_l=(-20 * k, 0, 0))
        return Clip(name, d, False, fn, marken={"treffer": wann})

    def stampfen(d, wann, name):
        def fn(h):
            t = h.t
            k = kf(t, (0, 0.0), (wann * 0.55, 1.0), (wann - 2, 1.0), (wann, 0.0, "e"))
            fall = kf(t, (wann - 1, 0.0), (wann + 1, 1.0, "a"), (d, 0.0))
            leben(h, a, 0.3)
            auf(h, k, math.sin(t * 1.9) * k, 1.35)
            h.schieb("leib", 0, -min(hoch * 0.36, 2.0 * g) * fall, 1.0 * g * fall)
            h.dreh("leib", 5 * fall, 0, 0)
            if k < 0.02:
                maul(h, 0.8 * fall)
                schwanz(h, 16 * fall)
                faecher(h, fall)
            krieger(h, rumpf=(-18 * k + 26 * fall, 0, 0), haupt=(-12 * k, 0, 0), arm=(-96 * k - 10 * fall, 0, 0), lanze=(66 * k + 60 * fall, 0, 0), arm_l=(-40 * k, 0, 24 * k), schild=(0, 20 * k, 0))
        return Clip(name, d, False, fn, marken={"treffer": wann})

    def satz(d, los, lange, name, marken):                                           # ducken, wackeln, springen, landen
        def fn(h):
            t = h.t
            k = kf(t, (0, 0.0), (los * 0.75, 1.0), (los, 0.0, "e"))
            flug = kf(t, (los - 1, 0.0), (los + 2, 1.0), (los + lange - 2, 1.0), (min(d, los + lange + 1), 0.0, "e"))
            land = kf(t, (los + lange - 1, 0.0), (los + lange + 2, 1.0, "a"), (d, 0.0)) if los + lange < d - 3 else 0.0
            z = math.sin(t * 3.1) * k
            h.schieb("leib", 0, (-min(hoch * 0.36, 1.5 * g) * k - 1.4 * g * land), (-2.4 * k + 0.6 * land) * g)
            h.dreh("leib", -4 * k - 7 * flug + 5 * land, 0, 0)
            h.dreh("huefte", 0, z * 7, 0)
            maul(h, max(0.3 * k, 0.8 * flug))
            schwanz(h, 4 * k + 5 * flug + 12 * land, 0, 10, 1.5)
            faecher(h, flug)
            if flug > 0.02:
                for n in vorn:
                    zu(h, n, 10.5 * g, hoch + 1.2 * g, a.fuss[n][2] + 3.5 * g, flug, 0.15 * flug)
                for n in hinten:
                    zu(h, n, 9.5 * g, hoch + 0.2 * g, a.fuss[n][2] - 4.0 * g, flug, 0.15 * flug)
        return Clip(name, d, False, fn, marken=marken)

    def an_der_ranke(h, hoch_, fall, land):
        """Hängt kopfüber, fällt, schlägt auf (für „Von der Decke“)."""
        t = h.t
        h.schieb("leib", 0, -1.6 * g * land, 0)
        h.dreh("leib", 6 * land, 0, 0)
        h.dreh("kopf", -14 * hoch_, 8 * math.sin(t * 0.3) * hoch_, 0)
        maul(h, max(0.3 * hoch_, fall))
        schwanz(h, 10 * fall + 12 * land, 0, 0, 0.5, 0, 15 * hoch_)
        faecher(h, max(fall, land))
        for i, n in enumerate(a.beine):
            z = math.sin(t * 0.4 + i * 1.3)
            if fall > hoch_:
                zu(h, n, 11.0 * g, hoch + 2.4 * g, a.fuss[n][2] + (3.0 if n in vorn else -2.6) * g, fall, 0.1)
            elif hoch_ > 0.02:
                if n in hinten:
                    zu(h, n, 0.9 * g, hoch + 0.6 * g, a.fuss[n][2] - (5.0 + 0.8 * z) * g, hoch_)
                else:
                    zu(h, n, (6.4 + z) * g, hoch - (1.2 + z) * g, a.kz + (3.0 + z) * g, hoch_, 0.1)

    if art == "eis":
        aus += [Clip("hieb", 12, False, hieb), spucken(18, 12, "kunst1")]

    if art == "spinnling":
        def ruf(h):
            t, d = h.t, h.dauer
            auf(h, kf(t, (0, 0.0), (3, 1.0), (d - 3, 1.0), (d, 0.0)), 2.2 * math.sin(t * 2.6), 0.9)
        aus += [Clip("hieb", 12, False, hieb), satz(18, 8, 8, "kunst1", {"los": 8}), Clip("kunst2", 10, False, ruf, marken={"treffer": 6})]

    if art == "weberin":
        def kreisen(h):                                                              # der Kopf wiegt sich, der Schwanz zeichnet Kreise in die Luft
            t, d = h.t, h.dauer
            k = kf(t, (0, 0.0), (6, 1.0), (d - 6, 1.0), (d, 0.0))
            leben(h, a, 0.3)
            h.dreh("leib", -9 * k, 0, 0)
            h.dreh("kopf", -8 * k, 20 * math.sin(t * 0.7) * k, 6 * math.sin(t * 0.7) * k)
            maul(h, 0.5 * k)
            zunge(h, 0.8 * k, 14 * math.sin(t * 1.4), 14 * math.cos(t * 1.4), 1.0)
            for i in range(1, 6):
                h.dreh(f"schwanz{i}", (12 + 10 * math.cos(t * 0.8 - 0.4 * i)) * k, 16 * math.sin(t * 0.8 - 0.4 * i) * k, 0)
        aus += [Clip("hieb", 12, False, hieb), spucken(18, 12, "kunst1"), Clip("kunst2", 26, False, kreisen, marken={"treffer": 18})]

    if art == "brutmutter":
        aus += [Clip("hieb", 13, False, hieb), Clip("schlaf", 160, True, schlaf), Clip("erwachen", 46, False, erwachen), spucken(30, 16, "kunst1"), bruten(40, 25, "kunst2"),
                satz(34, 12, 14, "kunst3", {"los": 12}), stampfen(30, 20, "kunst4")]

    if art == "koenigin":
        def peitsche(h):                                                             # der Schwanz schlägt hoch auf, bei jedem Hieb schießt Gift aus dem Boden
            t, d = h.t, h.dauer
            k = kf(t, (0, 0.0), (14, 1.0), (40, 1.0), (d, 0.0))
            schlag = max(kf(t, (22 + 4 * i - 1.5, 0.0), (22 + 4 * i, 1.0, "e"), (22 + 4 * i + 2.4, 0.0)) for i in range(5))
            leben(h, a, 0.3)
            h.schieb("leib", 0, -0.6 * g * k, 0)
            h.dreh("leib", 5 * k, 0, 0)
            maul(h, 0.5 * k + 0.4 * schlag)
            schwanz(h, 21 * k - 17 * schlag, 0, 5 * k, 1.0)
            faecher(h, 0.8 * k + 0.25 * schlag)

        def wiegen(h):                                                               # der Kragen steht, der Kopf wiegt, die Zunge schnellt
            t, d = h.t, h.dauer
            k = kf(t, (0, 0.0), (6, 1.0), (19, 1.0), (d, 0.0))
            auf(h, k, math.sin(t * 1.1), 0.9)
            h.dreh("kopf", 0, 18 * math.sin(t * 0.8) * k, 0)
            zunge(h, k * (0.6 + 0.5 * abs(math.sin(t * 1.1))), -8, 0, 1.4)

        def decke(h):
            t, d = h.t, h.dauer
            duck = kf(t, (0, 0.0), (6, 1.0), (8, 0.0, "e"))
            hoch_ = kf(t, (7, 0.0), (10, 1.0), (44, 1.0), (46, 0.0))
            fall = kf(t, (44, 0.0), (46, 1.0), (51, 1.0), (53, 0.0, "e"))
            an_der_ranke(h, hoch_, fall, kf(t, (52, 0.0), (54, 1.0, "a"), (d, 0.0)))
            h.schieb("leib", 0, -min(hoch * 0.34, 1.6 * g) * duck, 0)
        aus += [Clip("hieb", 14, False, hieb), Clip("schlaf", 160, True, schlaf), Clip("erwachen", 46, False, erwachen), Clip("kunst1", 50, False, peitsche, marken={"treffer": 22}),
                Clip("kunst2", 26, False, wiegen, marken={"treffer": 18}), bruten(32, 26, "kunst3"), saugen(34, 22, "kunst4"), stampfen(32, 22, "kunst5"),
                Clip("kunst6", 64, False, decke, marken={"hoch": 8, "faellt": 46, "treffer": 53})]

    if art == "ritter":
        def abseilen(h):
            t, d = h.t, h.dauer
            duck = kf(t, (0, 0.0), (4, 1.0), (6, 0.0, "e"))
            weg = kf(t, (5, 0.0), (10, 1.0, "e")) if t < 10 else kf(t, (10, 1.0), (15, 0.0, "e"))
            stich = kf(t, (13, 0.0), (17, 1.0, "e"), (20, 0.8), (d, 0.0))
            h.schieb("leib", 0, -1.6 * g * duck + 64.0 * weg, 0)
            h.dreh("leib", -5 * duck + 5 * stich, 0, 0)
            maul(h, max(duck * 0.5, min(1.0, weg)))
            schwanz(h, 8 * min(1.0, weg), 0, 10, 1.5)
            for n in a.beine:
                if weg > 0.01:
                    zu(h, n, 9.5 * g, hoch + 64.0 * weg - 2.0 * g, a.fuss[n][2], min(1.0, 4 * weg))
            krieger(h, rumpf=(16 * duck + 26 * stich, -20 * stich, 0), haupt=(-8 * stich, 0, 0), arm=(-20 * weg - 58 * stich, 0, 0), lanze=(36 * weg + 58 * stich, 0, 0), schild=(0, 10 * stich, 0))

        def netzwurf(h):
            t, d = h.t, h.dauer
            k = kf(t, (0, 0.0), (6, 1.0), (14, 1.0), (d, 0.0))
            wurf = kf(t, (13, 0.0), (16, 1.0, "e"), (d, 0.0))
            leben(h, a, 0.4)
            h.dreh("leib", -9 * k + 9 * wurf, 0, 0)
            h.dreh("huefte", 7 * k, 0, 0)
            h.schieb("leib", 0, 0.8 * g * k, (-1.0 * k + 3.0 * wurf) * g)
            maul(h, 0.6 * k)
            schwanz(h, 5 * k, 0, 9 * k, 1.0)
            krieger(h, 1 - 0.6 * k, rumpf=(-14 * k + 28 * wurf, 26 * k - 44 * wurf, 0), haupt=(8 * k, -16 * k + 24 * wurf, 0), arm=(-150 * k * (1 - 0.55 * wurf), 0, -16 * k),
                    lanze=(20 * k, t * 34 % 360 if t < 14 else 0, 0), schild=(0, 12 * k, 0))

        def giftstoss(h):
            t, d = h.t, h.dauer
            k = kf(t, (0, 0.0), (11, 1.0), (18, 1.0), (20, 0.0, "e"))
            stoss = kf(t, (18, 0.0), (20, 1.0, "e"), (24, 0.8), (d, 0.0))
            z = math.sin(t * 1.9) * k
            leben(h, a, 0.4)
            h.schieb("leib", 0, (1.0 * k - 1.2 * stoss) * g, (-1.8 * k + 2.8 * stoss) * g)
            h.dreh("leib", -10 * k + 5 * stoss, 0, 0)
            h.dreh("huefte", 8 * k, 0, 0)
            maul(h, k)
            schwanz(h, 8 * k + 10 * stoss, 0, 8 * k, 1.2)
            for n in vorn:
                frei(h, n, (0, 4.0 * g * k, 1.0 * g * k), k)
            krieger(h, rumpf=(-16 * k + 30 * stoss, 0, z), haupt=(-14 * k + 6 * stoss, 0, 0), arm=(-118 * k - 34 * stoss, 0, 0), lanze=(128 * k + 104 * stoss, 0, z * 2), arm_l=(-24 * k, 0, 26 * k))

        def gefallen(h):
            t = h.t
            k = kf(t, (0, 0.0), (7, 0.2), (20, 1.0, "e"), (24, 0.93), (28, 1.0))
            zuck = (math.sin(t * 1.9) * 0.6 + math.sin(t * 3.1) * 0.4) * kf(t, (8, 0.0), (14, 1.0), (46, 0.0))
            h.schieb("leib", 0, -(hoch - 3.6) * k, 0)
            h.dreh("leib", 4 * k, 5 * k, -7 * k)
            h.dreh("huefte", 0, 14 * k + 3 * zuck, 0)
            h.dreh("kopf", 8 * k, -16 * k, 14 * k)
            maul(h, kf(t, (0, 0.0), (6, 0.9), (40, 0.4)))
            zunge(h, kf(t, (24, 0.0), (36, 1.0)), 14 * k, 20 * k, 0.95)
            lid(h, kf(t, (30, 0.0), (44, 1.0)))
            schwanz(h, 0, 12 * k + 5 * zuck)
            for i, n in enumerate(a.beine):
                f = a.fuss[n]
                frei(h, n, (f[0] * 0.14 * k + zuck * s_(n) * 0.6 * g, 0.3 * abs(zuck) * g, (1.5 if n in vorn else -2.0) * g * k), 0.97 * kf(t, (2 + i, 0.0), (12 + i, 1.0)))
            krieger(h, 1 - 0.7 * k, rumpf=(44 * k, 14 * k, -20 * k + 2 * zuck), haupt=(38 * k, -16 * k, 14 * k), arm=(-26 * k, 10 * k, -10 * k), lanze=(30 * k, 0, 0), arm_l=(-30 * k, 0, 34 * k), schild=(0, 30 * k, 0))
            h.glut = kf(t, (16, 1.0), (46, 0.0))
        aus += [Clip("tod", 60, False, gefallen), Clip("hieb", 14, False, hieb), Clip("schlaf", 160, True, schlaf), Clip("erwachen", 46, False, erwachen),
                Clip("kunst1", 23, False, abseilen, marken={"weg": 10, "treffer": 17}), Clip("kunst2", 24, False, netzwurf, marken={"treffer": 16}),
                Clip("kunst3", 30, False, giftstoss, marken={"treffer": 20}), bruten(30, 24, "kunst4"), saugen(32, 20, "kunst5")]

    if art == "sternling":
        aus += [Clip("hieb", 12, False, hieb)]

    if art == "sternweberin":
        def droht(d, an, ab, hoehe=1.0, hz=1.0, extra=None):
            def fn(h):
                t = h.t
                k = kf(t, (0, 0.0), (an, 1.0), (ab, 1.0), (d, 0.0))
                leben(h, a, 0.3)
                auf(h, k, math.sin(t * hz), hoehe)
                if extra:
                    extra(h, t, k)
            return fn

        def erwacht(h):
            t, d = h.t, h.dauer
            fall = kf(t, (0, 0.6), (6, 1.0), (16, 1.0), (20, 0.0, "e"))
            k = kf(t, (28, 0.0), (36, 1.0), (54, 1.0), (d, 0.0))
            leben(h, a, 0.3)
            if k > 0.01:
                auf(h, k, math.sin(t * 1.6) * k, 1.1)
            else:
                an_der_ranke(h, 0.0, fall, kf(t, (18, 0.0), (21, 1.0, "a"), (32, 0.0)))
            h.glut = kf(t, (0, 0.4), (18, 0.7), (30, 1.0))

        def giftbiss(h):
            t, d = h.t, h.dauer
            hol = kf(t, (0, 0.0), (6, 1.0), (9, 0.0, "e"))
            stoss = kf(t, (6, 0.0), (10, 1.0, "e"), (14, 0.8), (d, 0.0))
            h.schieb("leib", 0, (0.7 * hol - 0.3 * stoss) * g, (-3.0 * hol + 5.8 * stoss) * g)
            h.dreh("leib", -11 * hol + 6 * stoss, 0, 0)
            h.dreh("kopf", -12 * hol + 7 * stoss, 0, 10 * math.sin(t * 2.2) * kf(t, (11, 0.0), (12, 1.0), (d, 0.0)))
            maul(h, kf(t, (0, 0.0), (6, 1.0), (9, 1.0), (10.5, 0.02, "a"), (d, 0.0)))
            schwanz(h, 5 * hol, 0, 12 * max(hol, stoss), 2.0)
            for n in vorn:
                frei(h, n, (0, (1.8 * hol + 2.2 * bogen_((t - 6) / 6)) * g, (0.6 * hol + 3.8 * stoss) * g), max(hol, kf(t, (6, 0.0), (7, 1.0), (14, 1.0), (d, 0.0))), 0.2 * stoss)

        def trommeln(h):
            t, d = h.t, h.dauer
            k = kf(t, (0, 0.0), (6, 1.0), (52, 1.0), (d, 0.0))
            leben(h, a, 0.3)
            h.schieb("leib", 0, -0.6 * g * k, 0)
            h.dreh("kopf", -10 * k, 0, 0)
            maul(h, 0.4 * k)
            schwanz(h, 12 * k, 0, 9 * k, 1.6)
            for i, n in enumerate(vorn):
                u = max(0.0, math.sin(t * 0.8 + math.pi * i))
                frei(h, n, (0, 4.5 * g * u, -0.8 * g * u), min(1.0, 3 * u) * k)

        def faellt(h):
            t, d = h.t, h.dauer
            an_der_ranke(h, kf(t, (0, 0.0), (6, 1.0), (44, 1.0), (47, 0.0)), kf(t, (45, 0.0), (48, 1.0), (54, 1.0), (57, 0.0, "e")), kf(t, (55, 0.0), (58, 1.0, "a"), (74, 0.0)))

        def spindel(h):                                                              # flach und lang: Er dreht sich, der Schwanz fegt über den Grund
            t, d = h.t, h.dauer
            k = kf(t, (0, 0.0), (12, 1.0), (d - 12, 1.0), (d, 0.0))
            h.schieb("leib", 0, -1.2 * g * k, 0)
            h.dreh("huefte", 0, 10 * k, 0)
            schwanz(h, 1.5 * k, 9 * k, 5 * k, 1.5)
            maul(h, 0.7 * k)
            for i, n in enumerate(a.beine):
                f = a.fuss[n]
                frei(h, n, (f[0] * 0.10, (1.2 + 0.8 * math.sin(t * 0.9 + i * 1.7)) * g, 0), k, 0.3 * k)

        def kreise(h, t, k):
            for i, n in enumerate(vorn):
                w_ = t * 0.35 * (1 if i else -1) + i * math.pi
                zu(h, n, (6.5 + 2.4 * math.cos(w_)) * g, hoch + (5.0 + 2.6 * math.sin(w_)) * g, a.kz + 3.0 * g, k, 0.15 * k)

        def spulen(h, t, k):                                                         # die Zunge schnellt vor und holt ein
            zunge(h, k * (0.8 + 1.0 * abs(math.sin(t * 0.45))), -6, 0, 1.3)

        def wickeln(h, t, k):
            h.dreh("kopf", 0, 20 * math.sin(t * 0.5) * k, 0)
            schwanz(h, 4 * k, 14 * math.sin(t * 0.5) * k)
        aus += [Clip("hieb", 12, False, hieb), Clip("awaken", 64, False, erwacht), Clip("bite", 22, False, giftbiss), Clip("thread", 44, False, droht(44, 6, 36, 0.8, 0.9, spulen)), spucken(30, 12, "web", laut=False),
                Clip("constellation", 72, False, droht(72, 9, 58, 0.9, 0.4, kreise)), Clip("starfall", 66, False, trommeln), Clip("cocoon", 56, False, droht(56, 10, 44, 0.7, 0.9, wickeln)), bruten(40, 26, "brood"),
                Clip("drop", 88, False, faellt), Clip("spindle", 150, False, spindel), Clip("fury", 36, False, droht(36, 7, 27, 1.3, 2.3))]
    return aus


def huelle(name: str, liste: list[Clip]) -> list[Clip]:
    """Bei der Kragenechse macht in jeder Bewegung der Kragen mit, beim Echsenritter der Reiter."""
    if name == "koenigin":
        return [mit_kragen(c) for c in liste]
    if name == "ritter":
        return [reiten(c) for c in liste]
    return liste
