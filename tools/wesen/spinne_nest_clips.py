"""
Was die Spinnen der Dungeons und die großen tun (2.0, Teil 7): Hieb, Schlaf, Erwachen und ihre Künste („kunst1“, „kunst2“ … in derselben Reihenfolge wie im Spiel, gleich lang und mit
dem Schlag zum selben Tick). Alles andere (gehen, klettern, sterben …) kommt aus spinne_clips.py.

    python3 spinne_clips.py bogen AUS.jpg koenigin kunst1 kunst2
"""
from __future__ import annotations

import math

import numpy as np

from bewegung import Clip, bogen_, kf, nach


def krieger(h, k=1.0, lanze=(0.0, 0.0, 0.0), schild=(0.0, 0.0, 0.0), rumpf=(0.0, 0.0, 0.0), haupt=(0.0, 0.0, 0.0), arm=(0.0, 0.0, 0.0), arm_l=(0.0, 0.0, 0.0)) -> None:
    """Die Haltung des Reiters: die Lanze schräg nach vorn oben, der Schild vor der linken Schulter; dazu, was die Bewegung will (Grad)."""
    if not h.da("rumpf"):
        return
    h.dreh("rumpf", rumpf[0], rumpf[1], rumpf[2])
    h.dreh("haupt", haupt[0], haupt[1], haupt[2])
    h.dreh("arm_r", 14 * k + arm[0], -6 * k + arm[1], -7 * k + arm[2])
    h.dreh("unterarm_r", -46 * k + lanze[0], 10 * k + lanze[1], lanze[2])
    h.dreh("arm_l", -14 * k + arm_l[0], -26 * k + arm_l[1], 9 * k + arm_l[2])
    h.dreh("unterarm_l", 6 * k + schild[0], -42 * k + schild[1], schild[2])


def reiten(c: Clip) -> Clip:
    """Eine gewöhnliche Bewegung der Spinne, bei der der Reiter mitmacht."""
    alt = c.fn

    def fn(h):
        alt(h)
        t, d = h.t, c.dauer
        if c.name in ("ruhe", "umsehen", "lauern"):
            b = h.welle(0.5)
            krieger(h, rumpf=(1.5 * b, 4 * h.welle(0.25), 0), haupt=(-2 * b, 7 * h.welle(0.25, 0.2), 0), lanze=(1.5 * h.welle(0.5, 0.3), 0, 0), schild=(0, 2 * h.welle(0.25, 0.4), 0))
        elif c.name in ("gang", "lauf"):
            s = math.sin(4 * math.pi * t / d - 1.2)
            q = math.sin(2 * math.pi * t / d)
            krieger(h, rumpf=(6 + 2.4 * s + (6 if c.name == "lauf" else 0), 4 * q, 2 * q), haupt=(-5 - 2 * s, -3 * q, 0), lanze=(4 + 2 * s, 0, 0), schild=(2 * s, 0, 0))
        elif c.name == "drohen":
            krieger(h, rumpf=(8, -14 + 3 * h.welle(0.5), 0), haupt=(4, 12, 3 * h.welle(1.0)), arm=(-24, -10, 0), lanze=(30 + 3 * h.welle(1.0), -6, 0), schild=(-10, -14, 0))
        elif c.name == "treffer":
            k = kf(t, (0, 0.0), (1.5, 1.0, "a"), (d, 0.0))
            krieger(h, rumpf=(-16 * k, 9 * k, 5 * k), haupt=(-12 * k, 0, 9 * k), arm=(10 * k, 0, -14 * k), lanze=(-12 * k, 0, 0))
        elif c.name == "tod":
            k = kf(t, (2, 0.0), (18, 1.0), (24, 0.9), (30, 1.0))
            krieger(h, 1 - k, rumpf=(-26 * k, 14 * k, 10 * k), haupt=(-30 * k, 24 * k, 12 * k), arm=(-60 * k, -20 * k, -44 * k), lanze=(40 * k, -20 * k, 0), arm_l=(-50 * k, 16 * k, 50 * k), schild=(20 * k, 20 * k, 0))
        elif c.name in ("sprung", "sturz"):
            krieger(h, rumpf=(16, 0, 0), haupt=(-10, 0, 0), arm=(-34, 0, 0), lanze=(40, 0, 0), schild=(-20, 0, 0))
        elif c.name in ("ducken", "landen"):
            k = kf(t, (0, 0.2), (d * 0.6, 1.0), (d, 0.5 if c.name == "ducken" else 0.0))
            krieger(h, rumpf=(18 * k, 0, 0), haupt=(-14 * k, 0, 0), lanze=(16 * k, 0, 0))
        elif c.name == "ruecken":
            krieger(h, rumpf=(10 * math.sin(t * 0.9), 8 * math.sin(t * 0.6), 0), arm=(30 * math.sin(t * 1.1), 0, -30), arm_l=(30 * math.cos(t * 1.1), 0, 30))
        else:
            krieger(h)
    return Clip(c.name, c.dauer, c.schleife, fn, c.schritt, c.marken)


def nest(a, w, art: str, leben, frei, kiefer) -> list[Clip]:
    g, boden = a.g, a.hoch
    laufend = [k for k in a.beine if k not in a.fuehler]
    vorn, zwei, drei, vier = ([k for k in laufend if k[1] == str(n)] for n in (1, 2, 3, 4))
    s_ = lambda k: 1 if k[0] == "l" else -1  # noqa: E731
    aus: list[Clip] = []

    def zu(h, k, x, y, z, wie=1.0, streck=0.0):
        frei(h, k, np.array([s_(k) * x, y, z]) - a.fuss[k], wie, streck)

    def auf(h, k, wackel=0.0, hoch=1.0):
        """Aufgebäumt, die beiden vorderen Beinpaare in der Luft (k: 0 steht, 1 ganz)."""
        h.dreh("leib", -30 * k * hoch, 0, 0)
        h.schieb("leib", 0, 2.8 * g * k * hoch, -2.0 * g * k)
        h.dreh("hinterleib", 22 * k * hoch, 0, 0)
        kiefer(h, 0.9 * k)
        for i, n in enumerate(vorn):
            zu(h, n, (8.6 + 0.8 * wackel * (1 if i else -1)) * g, (21.0 * hoch + 1.6 * wackel) * g, (13.0 - 1.2 * wackel) * g, k, 0.4 * k)
        for i, n in enumerate(zwei):
            zu(h, n, (15.0 - 0.7 * wackel) * g, (11.0 * hoch + 1.2 * wackel * (1 if i else -1)) * g, 11.0 * g, k, 0.25 * k)

    def hieb(h):                                                                     # ein schneller Biss: Der Treffer sitzt schon beim Beginn
        t, d = h.t, h.dauer
        hol = kf(t, (0, 0.35), (1.6, 1.0, "a"), (3.2, 0.0, "e"))
        stoss = kf(t, (1.6, 0.0), (3.6, 1.0, "e"), (6, 0.8), (d, 0.0))
        h.schieb("leib", 0, (1.6 * hol - 0.9 * stoss) * g, (-2.8 * hol + 6.4 * stoss) * g)
        h.dreh("leib", -17 * hol + 12 * stoss, 0, 0)
        h.dreh("hinterleib", 13 * hol - 10 * stoss, 0, 0)
        kiefer(h, kf(t, (0, 0.6), (1.6, 1.0), (3, 1.0), (4, 0.0, "a")), kf(t, (3, 0.0), (4.2, 1.0, "a"), (7, 0.8), (d, 0.0)))
        for n in vorn:
            frei(h, n, (s_(n) * (1.6 * hol - 3.0 * stoss) * g, (11.0 * hol + 5.0 * bogen_((t - 2) / 4)) * g, (1.0 * hol + 5.4 * stoss) * g), max(hol, kf(t, (1.6, 0.0), (2.4, 1.0), (6, 1.0), (d, 0.0))), 0.25 * hol)
        krieger(h, rumpf=(-10 * hol + 24 * stoss, 22 * hol - 26 * stoss, 0), haupt=(6 * hol - 12 * stoss, -12 * hol + 14 * stoss, 0), arm=(34 * hol - 62 * stoss, 10 * hol - 8 * stoss, -8 * hol),
                lanze=(20 * hol + 54 * stoss, 0, 0), schild=(0, 14 * stoss, 0))

    def schlaf(h):                                                                   # flach am Boden, die Beine dicht am Leib; nur der Hinterleib atmet
        k = h.welle(0.125)
        h.schieb("leib", 0, -boden * 0.56 + 0.18 * k * g, 0)
        h.dreh("leib", 5, 0, 0)
        h.dreh("hinterleib", 6 + 1.5 * k, 0, 0)
        h.gross("hinterleib", 1 + 0.018 * k, 1 + 0.024 * k, 1)
        for n in laufend:
            f = a.fuss[n]
            frei(h, n, (-f[0] * 0.40, 0.0, -f[2] * 0.34), 0.96)
        h.glut = 0.0
        krieger(h, 0.2, rumpf=(34 + 1.2 * k, 6, 0), haupt=(26, 0, 0), arm=(-18, 0, 0), lanze=(10, 0, 0), arm_l=(-22, 10, 0))

    def erwachen(h):                                                                 # die Augen glühen auf, Bein um Bein stemmt sie sich hoch – und droht
        t = h.t
        hoch = kf(t, (4, 0.0), (20, 1.0))
        k = kf(t, (20, 0.0), (28, 1.0), (36, 1.0), (44, 0.0))
        z = math.sin(t * 1.7) * k
        h.glut = kf(t, (0, 0.0), (5, 1.0), (7, 0.3), (10, 1.0))
        leben(h, a, 0.3 * hoch)
        h.schieb("leib", 0, -boden * 0.56 * (1 - hoch), 0)
        h.dreh("leib", 5 * (1 - hoch), z * 2, 0)
        auf(h, k, z)
        for i, n in enumerate(laufend):
            if k > 0.02 and n in (*vorn, *zwei):
                continue
            f = a.fuss[n]
            u = kf(t, (3 + i * 1.6, 0.0), (9 + i * 1.6, 1.0))
            frei(h, n, (-f[0] * 0.40 * (1 - u), 3.2 * g * bogen_(u), -f[2] * 0.34 * (1 - u)), 0.96 * (1 - kf(t, (9 + i * 1.6, 0.0), (11 + i * 1.6, 1.0))))
        krieger(h, 0.2 + 0.8 * hoch, rumpf=(34 * (1 - hoch) - 14 * k, 6 * (1 - hoch), 0), haupt=(26 * (1 - hoch) - 18 * k, z * 6, 0), arm=(-18 * (1 - hoch) - 40 * k, 0, 0), lanze=(-14 * k, 0, 0), arm_l=(-22 * (1 - hoch) - 20 * k, 0, 16 * k))

    def seide_werfen(d, wann, name, weit=1.0):                                       # aufgebäumt, der Hinterleib unter dem Leib nach vorn
        def fn(h):
            t = h.t
            k = kf(t, (0, 0.0), (wann * 0.7, 1.0), (d - 5, 0.8), (d, 0.0))
            ruck = kf(t, (wann - 2, 0.0), (wann, 1.0, "e"), (wann + 5, 0.0))
            leben(h, a, 0.3)
            h.schieb("leib", 0, (3.2 * k + 0.8 * ruck) * g, (-1.6 * k - 2.0 * ruck) * g)
            h.dreh("leib", -36 * k + 7 * ruck, 0, 0)
            h.dreh("hinterleib", -60 * k - 14 * ruck, 0, 0)
            h.gross("hinterleib", 1 - 0.07 * ruck, 1 - 0.07 * ruck, 1 + 0.10 * ruck)
            kiefer(h, 0.7 * k)
            for n in vorn:
                zu(h, n, 8.6 * g, 19.0 * g, (11.0 + 3.0 * ruck) * g, k, 0.35 * k)
            for n in zwei:
                zu(h, n, 13.0 * g, 9.5 * g, (11.5 + 4.0 * ruck) * g, k, 0.2 * k)
        return Clip(name, d, False, fn, marken={"treffer": wann})

    def saugen(d, wann, name):                                                       # weit aufgerichtet, die Beine greifen in die Luft und ziehen
        def fn(h):
            t = h.t
            k = kf(t, (0, 0.0), (7, 1.0), (wann - 1, 1.0), (d, 0.0))
            zieht = math.sin(t * 0.9)
            leben(h, a, 0.3)
            auf(h, k * (1 - 0.8 * kf(t, (wann - 1, 0.0), (wann + 1, 1.0))), 1.4 * zieht, 1.15)
            stoss = kf(t, (wann - 2, 0.0), (wann, 1.0, "e"), (wann + 4, 0.7), (d, 0.0))
            h.schieb("leib", 0, -1.6 * g * stoss, 6.5 * g * stoss)
            h.dreh("leib", 15 * stoss, 0, 0)
            krieger(h, rumpf=(-16 * k + 30 * stoss, 0, 0), haupt=(-10 * k, 0, 0), arm=(-70 * k * (1 - stoss), 0, -10 * k), lanze=(-10 * k + 50 * stoss, 0, 0), arm_l=(-60 * k * (1 - stoss), 26 * k, 20 * k))
        return Clip(name, d, False, fn, marken={"treffer": wann})

    def bruten(d, wann, name):                                                       # tief gesenkt, der Hinterleib bebt und presst
        def fn(h):
            t = h.t
            k = kf(t, (0, 0.0), (8, 1.0), (wann, 1.0), (d, 0.0))
            z = math.sin(t * 2.2) * k
            press = kf(t, (wann - 3, 0.0), (wann, 1.0, "e"), (d, 0.0))
            leben(h, a, 0.3)
            h.schieb("leib", 0.15 * z * g, -min(boden * 0.32, 2.8 * g) * k, 0)
            h.dreh("leib", -10 * k, z * 1.5, 0)
            h.dreh("hinterleib", -14 * k + 10 * press, z * 4, z * 4)
            h.gross("hinterleib", 1 + 0.05 * z + 0.05 * k - 0.09 * press, 1 + 0.05 * z + 0.05 * k - 0.09 * press, 1 + 0.07 * press)
            kiefer(h, 0.6 * k)
            for i in range(1, 6):
                h.dreh(f"sack{i}", z * 9, 0, z * 12)
            h.gross("brut", 1 + 0.07 * z)
            krieger(h, rumpf=(12 * k + 2 * z, 0, 3 * z), haupt=(18 * k, 0, 0), arm=(-30 * k, 0, 0), lanze=(-24 * k, 0, 0), arm_l=(-20 * k, 0, 0))
        return Clip(name, d, False, fn, marken={"treffer": wann})

    def stampfen(d, wann, name):                                                     # hoch aufgebäumt und mit allem nieder
        def fn(h):
            t = h.t
            k = kf(t, (0, 0.0), (wann * 0.55, 1.0), (wann - 2, 1.0), (wann, 0.0, "e"))
            z = math.sin(t * 1.9) * k
            fall = kf(t, (wann - 1, 0.0), (wann + 1, 1.0, "a"), (d, 0.0))
            leben(h, a, 0.3)
            auf(h, k, z, 1.2)
            h.schieb("leib", 0, -min(boden * 0.42, 3.8 * g) * fall, 1.5 * g * fall)
            h.dreh("leib", 9 * fall, 0, 0)
            h.dreh("hinterleib", -13 * fall, 0, 0)
            h.gross("hinterleib", 1 + 0.10 * k - 0.10 * fall)
            krieger(h, rumpf=(-18 * k + 26 * fall, 0, 0), haupt=(-12 * k, 0, 0), arm=(-96 * k - 10 * fall, 0, 0), lanze=(66 * k + 60 * fall, 0, 0), arm_l=(-40 * k, 0, 24 * k), schild=(0, 20 * k, 0))
        return Clip(name, d, False, fn, marken={"treffer": wann})

    if art == "eis":
        aus += [Clip("hieb", 12, False, hieb), seide_werfen(18, 12, "kunst1")]

    if art == "spinnling":
        def satz(h):
            t, d = h.t, h.dauer
            k = kf(t, (0, 0.0), (6, 1.0), (8, 0.0, "e"))
            z = math.sin(t * 3.1) * k
            flug = kf(t, (7, 0.0), (9, 1.0), (15, 1.0), (d, 0.0))
            h.schieb("leib", z * 0.3 * g, -min(boden * 0.42, 3.4 * g) * k, -2.6 * g * k)
            h.dreh("leib", -11 * k - 9 * flug, z * 3, 0)
            h.dreh("hinterleib", 9 * k, z * -5, 0)
            kiefer(h, max(0.4 * k, 0.9 * flug))
            for n in laufend:
                f, p = a.fuss[n], int(n[1])
                if flug > 0.02:
                    frei(h, n, (f[0] * 0.10, (9.0 if p <= 2 else 4.5) * g * flug, (4.6 if p == 1 else 1.5 if p == 2 else -1.5 if p == 3 else -4.6) * g * flug), flug, 0.35 * flug)
                elif n in vorn:
                    frei(h, n, (0, 6.5 * g * k, 2.0 * g * k), k)

        def ruf(h):                                                                  # er steht auf den Hinterbeinen und trommelt
            t, d = h.t, h.dauer
            k = kf(t, (0, 0.0), (3, 1.0), (d - 3, 1.0), (d, 0.0))
            auf(h, k, 2.2 * math.sin(t * 2.6), 0.9)
        aus += [Clip("hieb", 12, False, hieb), Clip("kunst1", 18, False, satz, marken={"los": 8}), Clip("kunst2", 10, False, ruf, marken={"treffer": 6})]

    if art == "weberin":
        def weben(h):                                                                # die Vorderbeine wirbeln: Rings um ihr Opfer spannen sich Netze
            t, d = h.t, h.dauer
            k = kf(t, (0, 0.0), (6, 1.0), (d - 6, 1.0), (d, 0.0))
            leben(h, a, 0.3)
            h.dreh("leib", -20 * k, 3 * math.sin(t * 0.8) * k, 0)
            h.schieb("leib", 0, 1.8 * g * k, 0)
            h.dreh("hinterleib", -30 * k, 6 * math.sin(t * 0.8) * k, 0)
            kiefer(h, 0.5 * k)
            for i, n in enumerate((*vorn, *zwei)):
                w_ = t * 1.05 + i * math.pi / 2
                zu(h, n, (7.5 + 3.4 * math.cos(w_)) * g, (12.0 + 4.6 * math.sin(w_)) * g, (14.5 if n in vorn else 11.0) * g, k, 0.25 * k)
        aus += [Clip("hieb", 12, False, hieb), seide_werfen(18, 12, "kunst1"), Clip("kunst2", 26, False, weben, marken={"treffer": 18})]

    if art == "brutmutter":
        def speien(h):                                                               # Netzsalve: aufgebäumt, dann stößt der Kopf vor
            t, d = h.t, h.dauer
            k = kf(t, (0, 0.0), (9, 1.0), (15, 1.0), (d, 0.0))
            ruck = kf(t, (14, 0.0), (16, 1.0, "e"), (21, 0.5), (d, 0.0))
            leben(h, a, 0.3)
            auf(h, k * (1 - 0.35 * ruck), math.sin(t * 1.3))
            h.schieb("leib", 0, 0, 5.0 * g * ruck)
            h.dreh("leib", 9 * ruck, 0, 0)
            h.gross("hinterleib", 1 + 0.07 * k - 0.12 * ruck)

        def sprung(h):
            t, d = h.t, h.dauer
            k = kf(t, (0, 0.0), (9, 1.0), (12, 0.0, "e"))
            flug = kf(t, (11, 0.0), (14, 1.0), (24, 1.0), (27, 0.0, "e"))
            land = kf(t, (25, 0.0), (28, 1.0, "a"), (d, 0.0))
            h.schieb("leib", 0, (-min(boden * 0.46, 4.0 * g) * k - 3.4 * g * land), (-3.0 * k + 0.8 * land) * g)
            h.dreh("leib", -12 * k - 12 * flug + 8 * land, 0, 0)
            h.dreh("hinterleib", 10 * k - 12 * land, 0, 0)
            kiefer(h, max(0.5 * k, flug))
            for n in laufend:
                f, p = a.fuss[n], int(n[1])
                if flug > 0.02:
                    frei(h, n, (f[0] * 0.14, (11.0 if p <= 2 else 5.0) * g * flug, (5.0 if p == 1 else 1.6 if p == 2 else -1.6 if p == 3 else -5.0) * g * flug), flug, 0.35 * flug)
                elif n in vorn:
                    frei(h, n, (0, 5.5 * g * k, 1.8 * g * k), k)
        aus += [Clip("hieb", 13, False, hieb), Clip("schlaf", 160, True, schlaf), Clip("erwachen", 46, False, erwachen), Clip("kunst1", 30, False, speien, marken={"treffer": 16}), bruten(40, 25, "kunst2"),
                Clip("kunst3", 34, False, sprung, marken={"los": 12}), stampfen(30, 20, "kunst4")]

    if art == "koenigin":
        def fontaenen(h):                                                            # der Hinterleib steht hoch, bei jedem Stoß spritzt Gift
            t, d = h.t, h.dauer
            k = kf(t, (0, 0.0), (14, 1.0), (40, 1.0), (d, 0.0))
            stoesse = max(kf(t, (22 + 4 * i - 1.5, 0.0), (22 + 4 * i, 1.0, "e"), (22 + 4 * i + 2.4, 0.0)) for i in range(5))
            leben(h, a, 0.3)
            h.schieb("leib", 0, (-1.2 * k - 1.4 * stoesse) * g, 1.5 * g * k)
            h.dreh("leib", 15 * k, 0, 0)
            h.dreh("hinterleib", 26 * k - 9 * stoesse, 3 * math.sin(t * 0.7) * k, 0)
            h.gross("hinterleib", 1 + 0.06 * k - 0.09 * stoesse, 1 + 0.06 * k - 0.09 * stoesse, 1 + 0.05 * stoesse)
            kiefer(h, 0.5 * k + 0.4 * stoesse)

        def wickeln(h):                                                              # Netzgefängnis: Die Vorderbeine wickeln in der Luft
            t, d = h.t, h.dauer
            k = kf(t, (0, 0.0), (6, 1.0), (19, 1.0), (d, 0.0))
            leben(h, a, 0.3)
            h.dreh("leib", -26 * k, 0, 0)
            h.schieb("leib", 0, 2.6 * g * k, 0)
            h.dreh("hinterleib", 16 * k, 0, 0)
            kiefer(h, 0.7 * k)
            zieh = kf(t, (16, 0.0), (18, 1.0, "e"), (d, 0.0))
            for i, n in enumerate((*vorn, *zwei)):
                w_ = t * 1.15 + i * math.pi / 2
                zu(h, n, (6.8 + 3.2 * math.cos(w_) - 3.0 * zieh) * g, (15.0 + 4.6 * math.sin(w_)) * g, ((15.5 if n in vorn else 12.0) - 4.0 * zieh) * g, k, 0.3 * k)

        def decke(h):                                                                # sie schießt am Faden zur Decke hinauf und fällt auf ihr Opfer
            t, d = h.t, h.dauer
            duck = kf(t, (0, 0.0), (6, 1.0), (8, 0.0, "e"))
            hoch = kf(t, (7, 0.0), (10, 1.0), (44, 1.0), (46, 0.0))
            fall = kf(t, (44, 0.0), (46, 1.0), (51, 1.0), (53, 0.0, "e"))
            land = kf(t, (52, 0.0), (54, 1.0, "a"), (d, 0.0))
            h.schieb("leib", 0, (-min(boden * 0.45, 4.0 * g) * duck - 3.6 * g * land), 0)
            h.dreh("leib", -8 * duck + 10 * land, 0, 0)
            h.dreh("hinterleib", 10 * duck - 13 * land + 8 * hoch, 0, 0)
            kiefer(h, max(0.5 * duck, 0.5 * hoch, fall))
            for i, n in enumerate(laufend):
                f, p = a.fuss[n], int(n[1])
                z = math.sin(t * 0.5 + i * 1.3)
                if fall > hoch:
                    frei(h, n, (f[0] * 0.12, (12.0 - 1.4 * abs(p - 2.5)) * g * fall, (4.0 if p == 1 else 1.0 if p == 2 else -1.5 if p == 3 else -4.0) * g * fall), fall, 0.4 * fall)
                elif hoch > 0.02:                                                    # hängend: die Beine angezogen
                    frei(h, n, (-f[0] * (0.42 - 0.05 * z) * hoch, (6.0 + 1.6 * z) * g * hoch, -f[2] * 0.2 * hoch), hoch)
        aus += [Clip("hieb", 14, False, hieb), Clip("schlaf", 160, True, schlaf), Clip("erwachen", 46, False, erwachen), Clip("kunst1", 50, False, fontaenen, marken={"treffer": 22}),
                Clip("kunst2", 26, False, wickeln, marken={"treffer": 18}), bruten(32, 26, "kunst3"), saugen(34, 22, "kunst4"), stampfen(32, 22, "kunst5"),
                Clip("kunst6", 64, False, decke, marken={"hoch": 8, "faellt": 46, "treffer": 53})]

    if art == "ritter":
        def abseilen(h):                                                             # hinauf in die Dunkelheit – und hinter dem Ziel herab, die Lanze voran
            t, d = h.t, h.dauer
            duck = kf(t, (0, 0.0), (4, 1.0), (6, 0.0, "e"))
            weg = kf(t, (5, 0.0), (10, 1.0, "e")) if t < 10 else kf(t, (10, 1.0), (15, 0.0, "e"))
            stich = kf(t, (13, 0.0), (17, 1.0, "e"), (20, 0.8), (d, 0.0))
            h.schieb("leib", 0, -3.0 * g * duck + 64.0 * weg, 0)
            h.dreh("leib", -8 * duck + 9 * stich, 0, 0)
            kiefer(h, max(duck * 0.5, weg))
            for n in laufend:
                f = a.fuss[n]
                if weg > 0.01:
                    frei(h, n, (-f[0] * 0.40, 64.0 * weg + 5.0 * g * min(1.0, 3 * weg), -f[2] * 0.2), min(1.0, 4 * weg))
            krieger(h, rumpf=(16 * duck + 26 * stich, -20 * stich, 0), haupt=(-8 * stich, 0, 0), arm=(-20 * weg - 58 * stich, 0, 0), lanze=(36 * weg + 58 * stich, 0, 0), schild=(0, 10 * stich, 0))

        def netzwurf(h):                                                             # die Lanze wirbelt über dem Kopf, dann schleudert er
            t, d = h.t, h.dauer
            k = kf(t, (0, 0.0), (6, 1.0), (14, 1.0), (d, 0.0))
            wurf = kf(t, (13, 0.0), (16, 1.0, "e"), (d, 0.0))
            leben(h, a, 0.4)
            h.dreh("leib", -12 * k + 14 * wurf, 0, 0)
            h.schieb("leib", 0, 1.0 * g * k, (-1.5 * k + 4.0 * wurf) * g)
            kiefer(h, 0.6 * k)
            for n in vorn:
                zu(h, n, 9.0 * g, 11.0 * g, (12.0 + 5.0 * wurf) * g, k, 0.3 * k)
            krieger(h, 1 - 0.6 * k, rumpf=(-14 * k + 28 * wurf, 26 * k - 44 * wurf, 0), haupt=(8 * k, -16 * k + 24 * wurf, 0), arm=(-150 * k * (1 - 0.55 * wurf), 0, -16 * k),
                    lanze=(20 * k, t * 34 * (k if t < 14 else 0) % 360 if t < 14 else 0, 0), schild=(0, 12 * k, 0))

        def giftstoss(h):
            t, d = h.t, h.dauer
            k = kf(t, (0, 0.0), (11, 1.0), (18, 1.0), (20, 0.0, "e"))
            stoss = kf(t, (18, 0.0), (20, 1.0, "e"), (24, 0.8), (d, 0.0))
            z = math.sin(t * 1.9) * k
            leben(h, a, 0.4)
            h.schieb("leib", 0, (1.2 * k - 2.4 * stoss) * g, (-2.6 * k + 4.0 * stoss) * g)
            h.dreh("leib", -14 * k + 8 * stoss, 0, 0)
            h.dreh("hinterleib", 12 * k - 9 * stoss, 0, 0)
            kiefer(h, k)
            for n in vorn:
                frei(h, n, (0, 8.5 * g * k, 1.5 * g * k), k, 0.3 * k)
            # die Lanze senkrecht hoch, dann in den Boden
            krieger(h, rumpf=(-16 * k + 30 * stoss, 0, z), haupt=(-14 * k + 6 * stoss, 0, 0), arm=(-118 * k - 34 * stoss, 0, 0), lanze=(128 * k + 104 * stoss, 0, z * 2), arm_l=(-24 * k, 0, 26 * k))
        def gefallen(h):                                                             # die Beine knicken ein, der Ritter sinkt über seiner Lanze zusammen
            t = h.t
            k = kf(t, (0, 0.0), (7, 0.2), (20, 1.0, "e"), (24, 0.93), (28, 1.0))
            zuck = (math.sin(t * 1.9) * 0.6 + math.sin(t * 3.1) * 0.4) * kf(t, (8, 0.0), (14, 1.0), (46, 0.0))
            h.schieb("leib", 0, -boden * 0.60 * k, 0)
            h.dreh("leib", 7 * k, 5 * k, -8 * k)
            h.dreh("hinterleib", -8 * k + 2 * zuck, 6 * k, 0)
            kiefer(h, kf(t, (0, 0.0), (6, 1.0), (40, 0.25)))
            for i, n in enumerate(laufend):
                f = a.fuss[n]
                u = kf(t, (2 + i, 0.0), (12 + i, 1.0))
                frei(h, n, (-f[0] * (0.30 + 0.05 * (i % 3)) * u + zuck * s_(n) * 0.8 * g, 0.4 * abs(zuck) * g, -f[2] * 0.22 * u), 0.97 * u)
            krieger(h, 1 - 0.7 * k, rumpf=(44 * k, 14 * k, -20 * k + 2 * zuck), haupt=(38 * k, -16 * k, 14 * k), arm=(-26 * k, 10 * k, -10 * k), lanze=(30 * k, 0, 0), arm_l=(-30 * k, 0, 34 * k), schild=(0, 30 * k, 0))
            h.glut = kf(t, (16, 1.0), (46, 0.0))
        rufen = bruten(30, 24, "kunst4")
        aus += [Clip("tod", 60, False, gefallen), Clip("hieb", 14, False, hieb), Clip("schlaf", 160, True, schlaf), Clip("erwachen", 46, False, erwachen),
                Clip("kunst1", 23, False, abseilen, marken={"weg": 10, "treffer": 17}),
                Clip("kunst2", 24, False, netzwurf, marken={"treffer": 16}), Clip("kunst3", 30, False, giftstoss, marken={"treffer": 20}), rufen, saugen(32, 20, "kunst5")]

    if art == "sternling":
        aus += [Clip("hieb", 12, False, hieb)]

    if art == "sternweberin":
        def erwacht(h):                                                              # sie fällt vom Faden, schlägt auf, bäumt sich auf
            t, d = h.t, h.dauer
            fall = kf(t, (0, 0.6), (6, 1.0), (16, 1.0), (20, 0.0, "e"))
            land = kf(t, (18, 0.0), (21, 1.0, "a"), (32, 0.0))
            k = kf(t, (28, 0.0), (36, 1.0), (54, 1.0), (d, 0.0))
            z = math.sin(t * 1.6) * k
            leben(h, a, 0.3)
            auf(h, k, z, 1.1)
            h.schieb("leib", 0, -3.6 * g * land, 0)
            h.dreh("leib", 6 * land, 0, 0)
            h.dreh("hinterleib", -12 * land, 0, 0)
            if k < 0.02:
                kiefer(h, fall)
                for n in laufend:
                    f, p = a.fuss[n], int(n[1])
                    frei(h, n, (f[0] * 0.12, (12.0 - 1.4 * abs(p - 2.5)) * g * fall, (4.0 if p == 1 else 1.0 if p == 2 else -1.5 if p == 3 else -4.0) * g * fall), fall, 0.4 * fall)
            h.glut = kf(t, (0, 0.4), (18, 0.7), (30, 1.0))

        def giftbiss(h):
            t, d = h.t, h.dauer
            hol = kf(t, (0, 0.0), (6, 1.0), (9, 0.0, "e"))
            stoss = kf(t, (6, 0.0), (10, 1.0, "e"), (14, 0.8), (d, 0.0))
            h.schieb("leib", 0, (2.0 * hol - 1.0 * stoss) * g, (-4.0 * hol + 7.0 * stoss) * g)
            h.dreh("leib", -20 * hol + 13 * stoss, 0, 0)
            h.dreh("hinterleib", 15 * hol - 11 * stoss, 0, 0)
            kiefer(h, kf(t, (0, 0.0), (6, 1.0), (9, 1.0), (10.5, 0.0, "a")), kf(t, (9, 0.0), (11, 1.0, "a"), (15, 0.8), (d, 0.0)))
            for n in vorn:
                frei(h, n, (s_(n) * (1.6 * hol - 3.0 * stoss) * g, (12.0 * hol + 5.0 * bogen_((t - 6) / 6)) * g, (1.0 * hol + 5.6 * stoss) * g), max(hol, kf(t, (6, 0.0), (7, 1.0), (14, 1.0), (d, 0.0))), 0.25 * hol)

        def fangfaden(h):                                                            # aufgebäumt, die Beine spulen den Faden ein
            t, d = h.t, h.dauer
            k = kf(t, (0, 0.0), (6, 1.0), (36, 1.0), (d, 0.0))
            leben(h, a, 0.3)
            auf(h, k, 0.0, 0.9)
            for i, n in enumerate((*vorn, *zwei)):
                w_ = t * 0.9 + i * math.pi / 2
                zu(h, n, (6.0 + 1.8 * math.cos(w_)) * g, ((15.0 if n in vorn else 9.5) + 2.6 * math.sin(w_)) * g, (15.5 + 3.0 * math.cos(w_)) * g, k, 0.3 * k)

        def spucken(h):
            t, d = h.t, h.dauer
            k = kf(t, (0, 0.0), (7, 1.0), (10, 1.0), (d, 0.0))
            ruck = kf(t, (9, 0.0), (12, 1.0, "e"), (17, 0.4), (d, 0.0))
            auf(h, k * (1 - 0.3 * ruck), 0.0, 0.9)
            h.schieb("leib", 0, 0, 5.0 * g * ruck)
            h.dreh("leib", 10 * ruck, 0, 0)

        def sternbild(h):                                                            # mit den Vorderbeinen zeichnet sie Kreise in die Luft
            t, d = h.t, h.dauer
            k = kf(t, (0, 0.0), (9, 1.0), (58, 1.0), (d, 0.0))
            leben(h, a, 0.4)
            auf(h, k, 0.0, 0.85)
            h.dreh("hinterleib", 8 * k, 6 * math.sin(t * 0.175) * k, 0)
            for i, n in enumerate(vorn):
                w_ = t * 0.35 * (1 if i else -1) + i * math.pi
                zu(h, n, (10.0 + 4.2 * math.cos(w_)) * g, (17.0 + 5.0 * math.sin(w_)) * g, 13.0 * g, k, 0.35 * k)
            h.glut = 1.0

        def trommeln(h):                                                             # abwechselnd schlagen die Vorderbeine auf ihr Netz
            t, d = h.t, h.dauer
            k = kf(t, (0, 0.0), (6, 1.0), (52, 1.0), (d, 0.0))
            leben(h, a, 0.3)
            h.schieb("leib", 0, -1.2 * g * k, 0)
            h.dreh("leib", 4 * k, 0, 0)
            h.dreh("hinterleib", 14 * k + 3 * math.sin(t * 1.6) * k, 0, 0)
            kiefer(h, 0.4 * k)
            for i, n in enumerate((*vorn, *zwei)):
                u = max(0.0, math.sin(t * 0.8 + math.pi * (i % 2) + (math.pi / 2 if n in zwei else 0)))
                f = a.fuss[n]
                frei(h, n, (0, 9.0 * g * u, -1.5 * g * u), min(1.0, 3 * u) * k)

        def umgarnen(h):                                                             # sie greift vor und wickelt, der Hinterleib schwingt mit
            t, d = h.t, h.dauer
            k = kf(t, (2, 0.0), (10, 1.0), (44, 1.0), (d, 0.0))
            leben(h, a, 0.3)
            h.dreh("leib", -14 * k, 4 * math.sin(t * 0.5) * k, 0)
            h.schieb("leib", 0, 1.2 * g * k, 2.0 * g * k)
            h.dreh("hinterleib", -24 * k, 15 * math.sin(t * 0.5) * k, 0)
            kiefer(h, 0.5 * k)
            for i, n in enumerate((*vorn, *zwei)):
                w_ = t * 0.95 + i * math.pi / 2
                zu(h, n, (4.2 + 2.6 * math.cos(w_)) * g, ((11.0 if n in vorn else 6.0) + 3.4 * math.sin(w_)) * g, (17.0 + 1.5 * math.sin(w_ * 0.5)) * g, k, 0.25 * k)

        def faellt(h):                                                               # hinauf (22), über dem Ziel hängen (46), fallen, aufschlagen
            t, d = h.t, h.dauer
            hoch = kf(t, (0, 0.0), (6, 1.0), (44, 1.0), (47, 0.0))
            fall = kf(t, (45, 0.0), (48, 1.0), (54, 1.0), (57, 0.0, "e"))
            land = kf(t, (55, 0.0), (58, 1.0, "a"), (74, 0.0))
            h.schieb("leib", 0, -4.0 * g * land, 0)
            h.dreh("leib", 7 * land, 0, 0)
            h.dreh("hinterleib", 8 * hoch - 13 * land, 0, 0)
            kiefer(h, max(0.4 * hoch, fall))
            for i, n in enumerate(laufend):
                f, p = a.fuss[n], int(n[1])
                z = math.sin(t * 0.35 + i * 1.3)
                if fall > hoch:
                    frei(h, n, (f[0] * 0.12, (12.0 - 1.4 * abs(p - 2.5)) * g * fall, (4.0 if p == 1 else 1.0 if p == 2 else -1.5 if p == 3 else -4.0) * g * fall), fall, 0.4 * fall)
                elif hoch > 0.02:
                    frei(h, n, (-f[0] * (0.42 - 0.05 * z) * hoch, (6.0 + 1.6 * z) * g * hoch, -f[2] * 0.2 * hoch), hoch)

        def spindel(h):                                                              # flach und weit: Sie dreht sich, die Beine sausen über den Grund
            t, d = h.t, h.dauer
            k = kf(t, (0, 0.0), (12, 1.0), (d - 12, 1.0), (d, 0.0))
            h.schieb("leib", 0, -2.6 * g * k + 0.4 * g * math.sin(t * 0.9) * k, 0)
            h.dreh("hinterleib", 10 * k, 0, 0)
            kiefer(h, 0.7 * k)
            for i, n in enumerate(laufend):
                f = a.fuss[n]
                frei(h, n, (f[0] * 0.16, (3.0 + 1.2 * math.sin(t * 0.9 + i * 1.7)) * g, f[2] * 0.16), k, 0.75 * k)
            h.glut = 1.0

        def zorn(h):
            t, d = h.t, h.dauer
            k = kf(t, (0, 0.0), (7, 1.0), (27, 1.0), (d, 0.0))
            z = math.sin(t * 2.3) * k
            auf(h, k, 1.8 * z, 1.25)
            h.dreh("leib", 0, 3 * z, 0)
            h.dreh("hinterleib", 10 * k, 5 * z, 0)
            h.glut = 1.0
        aus += [Clip("hieb", 12, False, hieb), Clip("awaken", 64, False, erwacht), Clip("bite", 22, False, giftbiss), Clip("thread", 44, False, fangfaden), Clip("web", 30, False, spucken),
                Clip("constellation", 72, False, sternbild), Clip("starfall", 66, False, trommeln), Clip("cocoon", 56, False, umgarnen), bruten(40, 26, "brood"), Clip("drop", 88, False, faellt),
                Clip("spindle", 150, False, spindel), Clip("fury", 36, False, zorn)]
    return aus
