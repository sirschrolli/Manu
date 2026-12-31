"""
Die eigenen Angriffe der Spinnen (2.0, Teil 7), jede Art hat genau einen: Brut, Falltür, Dreisprung, Frostnetz, Zupacken, Fangnetz, Umklammern, Stelzenstiche, Einspinnen, Peitschenhiebe,
Giftspritzer. Dazu, was sie dabei brauchen: tarnen, getarnt, hervor, stoss, halten. Marken sagen dem Server, wann etwas geschieht (ausgeben.py zeiten → SpiderClips).

    python3 spinne_clips.py bogen AUS.jpg wald angriff
"""
from __future__ import annotations

import math

import numpy as np

from bewegung import Clip, bogen_, kf, nach


DECKEL = ("tarnung", "moosdeckel")                                                   # der Deckel der Vogelspinne aus Sand oder aus Erde und Moos (im Spiel ist immer nur einer da)


def eigene(a, w, art: str, leben, frei, kiefer) -> list[Clip]:
    """Die Bewegungen, die nur diese Art hat. {@code a}: {@link spinne_clips.Wer}."""
    g = a.g
    laufend = [k for k in a.beine if k not in a.fuehler]
    paar = lambda n: [k for k in laufend if k[1] == str(n + (1 if a.fuehler else 0))]  # noqa: E731
    vorn, zwei, drei = paar(1), paar(2), paar(3)
    vier = paar(4) or drei
    s_ = lambda k: 1 if k[0] == "l" else -1  # noqa: E731
    boden = a.hoch                                                                   # so hoch liegt der Leib über dem Boden

    def zu(h, k, x, y, z, wie=1.0, streck=0.0):
        """Fuß k nach (x zur Seite hinaus, y, z) – von der Mitte der Spinne aus gemessen."""
        f = a.fuss[k]
        frei(h, k, np.array([s_(k) * x, y, z]) - f, wie, streck)

    aus: list[Clip] = []

    if art == "wald":                                                                # sie bäumt den Hinterleib auf und schüttelt ihre Brut ab
        def angriff(h):
            t = h.t
            auf = kf(t, (0, 0.0), (8, 1.0), (20, 1.0), (32, 0.0))
            zitt = kf(t, (6, 0.0), (9, 1.0), (19, 1.0), (22, 0.0)) * math.sin(t * 2.4)
            leben(h, a, 0.4)
            h.schieb("leib", zitt * 0.35 * g, -1.6 * g * auf, 0.8 * g * auf)
            h.dreh("leib", 13 * auf, zitt * 3, zitt * 5)
            h.dreh("hinterleib", 27 * auf, zitt * 5, zitt * 9)
            kiefer(h, 0.8 * auf)
            weg = kf(t, (16, 1.0), (18, 0.02), (34, 0.02))
            h.gross("brut", weg * (1 + 0.08 * zitt))
            h.schieb("brut", 0, 1.6 * g * kf(t, (14, 0.0), (17, 1.0)), 0)
        aus.append(Clip("angriff", 34, False, angriff, marken={"los": 16}))

    if art == "wueste":                                                              # die Falltür
        tief = boden + 15.0 * g

        def beine_ein(h, k):
            """Alle Beine an den Leib gezogen (der unter der Erde liegt)."""
            for i, n in enumerate(laufend):
                f = a.fuss[n]
                frei(h, n, (-f[0] * 0.52 * k, -tief * k, -f[2] * 0.42 * k), min(1.0, 1.6 * k))

        def tarnen(h):
            t, d = h.t, h.dauer
            sinkt = kf(t, (3, 0.0), (d - 6, 1.0))
            leben(h, a, 0.4)
            h.schieb("leib", math.sin(t * 1.7) * 0.5 * g * (1 - sinkt), -tief * sinkt, 0)
            h.dreh("leib", 16 * bogen_(sinkt), math.sin(t * 1.7) * 7 * (1 - sinkt), 0)
            beine_ein(h, sinkt)
            for i, n in enumerate((*vorn, *zwei)):                                   # die vorderen schaufeln
                u = bogen_((t * 0.21 + 0.5 * i) % 1.0) * (1 - sinkt)
                f = a.fuss[n]
                if sinkt < 0.75:
                    frei(h, n, (-f[0] * 0.3 * (1 - u), 3.4 * g * u - tief * sinkt * 0.6, (-7.0 + 9.0 * u) * g), 1.0)
            deckel = kf(t, (d - 11, 0.0), (d - 3, 1.0))
            for n in DECKEL:
                h.zeig(n, deckel)
                h.dreh(n, -96 * (1 - kf(t, (d - 9, 0.0), (d, 1.0, "e"))), 0, 0)

        def getarnt(h):
            leben(h, a, 0.5)
            h.schieb("leib", 0, -tief, 0)
            beine_ein(h, 1.0)
            lugt = kf(h.t, (70, 0.0), (82, 1.0), (108, 1.0), (116, 0.0))              # ab und zu hebt sie den Deckel einen Spalt
            for n in DECKEL:
                h.zeig(n, 1.0)
                h.dreh(n, -(13 + 2 * math.sin(h.t * 0.6)) * lugt, 0, 0)
            h.schieb("leib", 0, 11.9 * g * lugt, 2.0 * g * lugt)
            h.dreh("leib", -8 * lugt, 0, 0)
            for n in vorn:
                f = a.fuss[n]
                frei(h, n, (-f[0] * 0.62, -tief + (tief + 1.4 * g) * lugt, -f[2] * 0.45 + 1.0 * g * lugt), 1.0)

        def unter(h):                                                               # unterwegs unter der Erde: nichts zu sehen
            h.schieb("leib", 0, -tief - 6.0 * g, 0)
            for n in laufend:
                f = a.fuss[n]
                frei(h, n, (-f[0] * 0.52, -tief - 6.0 * g, -f[2] * 0.42), 1.0)

        def hervor(h):
            t, d = h.t, h.dauer
            hoch = kf(t, (0, 0.0), (4, 1.0, "e"), (9, 1.0), (15, 0.0))
            unten = kf(t, (0, 1.0), (4, 0.0, "e"))
            leben(h, a, 0.3)
            h.schieb("leib", 0, -tief * unten + 6.5 * g * hoch, 5.0 * g * hoch)
            h.dreh("leib", -30 * hoch, 0, 0)
            h.dreh("hinterleib", 14 * hoch, 0, 0)
            kiefer(h, 1.0 * hoch)
            for n in DECKEL:
                h.zeig(n, kf(t, (12, 1.0), (d, 0.0)))
                h.dreh(n, -128 * kf(t, (0, 0.0), (3, 1.0, "e")) + 6 * nach(t, 3, 2.2, 0.35), 0, 0)
            for n in laufend:
                f, p = a.fuss[n], n in vorn
                if p:
                    zu(h, n, 7.0 * g, 22.0 * g * hoch - tief * unten, 13.0 * g, kf(t, (0, 1.0), (10, 1.0), (d, 0.0)), 0.35 * hoch)
                elif n in zwei:
                    zu(h, n, 13.0 * g, 13.0 * g * hoch - tief * unten, 9.0 * g, kf(t, (0, 1.0), (9, 1.0), (d - 2, 0.0)), 0.2 * hoch)
                else:
                    frei(h, n, (-f[0] * 0.5 * unten, -tief * unten, -f[2] * 0.4 * unten), kf(t, (0, 1.0), (6, 0.0)))
        aus += [Clip("angriff", 20, False, tarnen, marken={"weg": 15}), Clip("tarnen", 34, False, tarnen), Clip("getarnt", 130, True, getarnt), Clip("unter", 10, True, unter), Clip("hervor", 20, False, hervor, marken={"treffer": 4})]

    if art == "dschungel":                                                           # der Dreisprung: ducken, wackeln, los
        def angriff(h):
            t, d = h.t, h.dauer
            k = kf(t, (0, 0.0), (d * 0.7, 1.0), (d, 0.94))
            z = math.sin(t * 3.1) * kf(t, (4, 0.0), (7, 1.0))
            h.schieb("leib", z * 0.35 * g, -min(boden * 0.44, 3.6 * g) * k, -2.8 * g * k)
            h.dreh("leib", -12 * k, z * 3.5, 0)
            h.dreh("hinterleib", 10 * k, z * -6, z * 6)
            kiefer(h, 0.4 * k)
            for n in vorn:
                frei(h, n, (s_(n) * 1.0 * g * k, 7.5 * g * k, 2.4 * g * k), k, 0.2 * k)
        aus.append(Clip("angriff", 12, False, angriff, marken={"los": 12}))

    if art in ("schnee", "witwe"):                                                   # aufgebäumt, der Hinterleib unter dem Leib nach vorn: Seide
        spinnt = art == "witwe"
        d_ = 34 if spinnt else 28

        def angriff(h):
            t = h.t
            k = kf(t, (0, 0.0), (10, 1.0), (d_ - 9, 1.0), (d_, 0.0))
            ruck = kf(t, (12, 0.0), (14, 1.0, "e"), (19, 0.0)) + (kf(t, (18, 0.0), (20, 0.8, "e"), (24, 0.0)) if spinnt else 0.0)
            leben(h, a, 0.35)
            h.schieb("leib", 0, (3.4 * k + 0.8 * ruck) * g, (-1.6 * k - 2.2 * ruck) * g)
            h.dreh("leib", -38 * k + 7 * ruck, 0, 0)
            h.dreh("hinterleib", -66 * k - 13 * ruck, 0, 0)
            h.gross("hinterleib", 1 - 0.07 * ruck, 1 - 0.07 * ruck, 1 + 0.10 * ruck)
            kiefer(h, 0.6 * k)
            for i, n in enumerate(vorn):
                zieht = math.sin(t * 0.9 + i * math.pi) if spinnt else 0.0
                zu(h, n, (8.0 + 1.4 * zieht) * g, (19.0 + 3.0 * zieht) * g, (11.0 + 3.0 * ruck) * g, k, 0.35 * k)
            for i, n in enumerate(zwei):
                zieht = math.sin(t * 0.9 + 1.2 + i * math.pi) if spinnt else 0.0
                zu(h, n, (12.0 + 1.5 * zieht) * g, (9.5 + 3.5 * zieht) * g, (11.5 + 4.5 * ruck) * g, k, 0.2 * k)
        aus.append(Clip("angriff", d_, False, angriff, marken={"treffer": 14}))

    if art == "sumpf":                                                               # Vorstoß, packen, fortschleppen
        def angriff(h):
            t, d = h.t, h.dauer
            k = kf(t, (0, 0.0), (8, 1.0), (d, 1.0))
            z = math.sin(t * 2.8) * 0.12 * k
            h.schieb("leib", z, -min(boden * 0.5, 3.8 * g) * k, -4.4 * g * k)
            h.dreh("leib", 5 * k, 0, 0)
            h.dreh("hinterleib", 6 * k, z * 8, 0)
            kiefer(h, 0.7 * k)
            for n in vorn:
                zu(h, n, 9.5 * g, 7.0 * g, 9.0 * g, k)
            for n in zwei:
                zu(h, n, 14.0 * g, 4.2 * g, 9.5 * g, k)

        def stoss(h):
            leben(h, a, 0.3)
            h.schieb("leib", 0, -min(boden * 0.36, 2.8 * g), 2.4 * g)
            h.dreh("leib", 4, h.welle(3.0) * 2, 0)
            h.dreh("hinterleib", -5, h.welle(3.0, 0.3) * 4, 0)
            kiefer(h, 1.0)
            for i, n in enumerate(vorn):
                zu(h, n, (4.6 + h.welle(3.0, 0.5 * i)) * g, 5.6 * g, 0.95 * a.reich, 1.0, 0.5)
            for i, n in enumerate(zwei):
                zu(h, n, (10.0 + h.welle(3.0, 0.5 * i)) * g, 5.0 * g, 0.72 * a.reich, 1.0, 0.35)

        def halten(h):
            leben(h, a, 0.5)
            zerrt = h.welle(1.0)
            h.schieb("leib", 0, (0.6 + 0.5 * zerrt) * g, -1.2 * g + 0.8 * zerrt * g)
            h.dreh("leib", -9 + 3 * zerrt, h.welle(0.5) * 3, h.welle(1.0, 0.3) * 3)
            kiefer(h, 0.4 + 0.3 * h.welle(1.5), 0.3)
            for n in vorn:
                zu(h, n, (2.4 + 0.5 * h.welle(1.0, 0.2)) * g, (12.0 + zerrt) * g, 17.0 * g, 1.0)
            for n in zwei:
                zu(h, n, 4.4 * g, (5.6 + 0.8 * zerrt) * g, 17.5 * g, 1.0)
        aus += [Clip("angriff", 13, False, angriff, marken={"los": 13}), Clip("stoss", 10, True, stoss), Clip("halten", 20, True, halten)]

    if art == "wiese":                                                               # sie spannt ein Netz zwischen den Vorderbeinen und wirft es
        def angriff(h):
            t = h.t
            k = kf(t, (0, 0.0), (9, 1.0), (13, 1.0), (28, 0.0))
            wurf = kf(t, (13, 0.0), (17, 1.0, "e"), (21, 0.7), (30, 0.0))
            webt = math.sin(t * 1.8) * kf(t, (2, 0.0), (5, 1.0), (11, 0.0))
            leben(h, a, 0.4)
            h.schieb("leib", 0, (2.6 * k - 1.6 * wurf) * g, (-3.0 * k + 6.5 * wurf) * g)
            h.dreh("leib", -30 * k + 20 * wurf, 0, 0)
            h.dreh("hinterleib", 16 * k, 0, 0)
            kiefer(h, 0.7 * k)
            for n in vorn:
                zu(h, n, (3.0 + 5.4 * k + webt) * g, (17.5 * k + 1.0 - 5.0 * wurf) * g, (12.5 + 8.0 * wurf) * g, max(k, wurf), 0.3)
            for n in zwei:
                zu(h, n, (3.0 + 5.2 * k - webt) * g, (5.6 * k + 0.5 + 1.0 * wurf) * g, (13.5 + 7.0 * wurf) * g, max(k, wurf), 0.2)
            da = kf(t, (2, 0.0), (10, 1.0), (16.4, 1.0), (17, 0.0))
            h.zeig("netz", da)
            h.gross("netz", 0.25 + 0.75 * da, 0.25 + 0.75 * da, 1.0)
            h.schieb("netz", 0, -4.6 * g * wurf, 8.0 * g * wurf)
        aus.append(Clip("angriff", 30, False, angriff, marken={"treffer": 17}))

    if art == "bluete":                                                              # weit offene Arme – und zu
        def offen(h, k, still=1.0):
            for i, n in enumerate(vorn):
                zu(h, n, (25.0 + 0.5 * h.welle(0.25, 0.4 * i) * still) * g, (6.0 + 0.6 * h.welle(0.25, 0.2 + 0.4 * i) * still) * g, 11.0 * g, k, 0.5)
            for i, n in enumerate(zwei):
                zu(h, n, 25.5 * g, 3.4 * g, 2.5 * g, k, 0.35)

        def getarnt(h):
            leben(h, a, 0.18)
            h.schieb("leib", 0, -min(boden * 0.42, 2.6 * g), 0)
            h.dreh("leib", -6, 0, 0)
            offen(h, 1.0)

        def angriff(h):
            t = h.t
            auf = kf(t, (0, 0.0), (7, 1.0), (9, 0.0, "e"))
            klapp = kf(t, (7, 0.0), (9.5, 1.0, "e"), (16, 1.0), (24, 0.0))
            leben(h, a, 0.3)
            h.schieb("leib", 0, -1.4 * g * auf + 1.6 * g * klapp, (-2.4 * auf + 5.0 * klapp) * g)
            h.dreh("leib", -15 * auf + 5 * klapp, 0, 0)
            kiefer(h, max(auf, 1.0 - klapp) * 0.9, 0.7 * klapp)
            for n in vorn:
                zu(h, n, (25.0 * auf + 2.6 * klapp + 20.0 * (1 - max(auf, klapp))) * g, (14.0 * auf + 7.5 * klapp) * g, (9.0 * auf + 14.5 * klapp + 15.0 * (1 - max(auf, klapp))) * g, max(auf, klapp), 0.5 * auf)
            for n in zwei:
                zu(h, n, (24.0 * auf + 3.4 * klapp + 20.0 * (1 - max(auf, klapp))) * g, (8.0 * auf + 3.5 * klapp) * g, (4.0 * auf + 14.0 * klapp + 6.0 * (1 - max(auf, klapp))) * g, max(auf, klapp), 0.35 * auf)

        def halten(h):
            leben(h, a, 0.5)
            pumpt = h.welle(1.0)
            h.schieb("leib", 0, (1.6 + 0.4 * pumpt) * g, (5.0 + 0.7 * pumpt) * g)
            h.dreh("leib", 4 + 4 * pumpt, 0, h.welle(0.5) * 2)
            h.dreh("hinterleib", -5 * pumpt, 0, 0)
            kiefer(h, 0.3 - 0.3 * pumpt, 0.6 + 0.4 * pumpt)
            for n in vorn:
                zu(h, n, 2.6 * g, (7.5 + 0.5 * pumpt) * g, 14.5 * g, 1.0)
            for n in zwei:
                zu(h, n, 3.4 * g, 3.5 * g, 14.0 * g, 1.0)
        aus += [Clip("getarnt", 160, True, getarnt), Clip("angriff", 24, False, angriff, marken={"treffer": 9}), Clip("halten", 20, True, halten)]

    if art == "dunkel":                                                              # fünf Stiche mit den langen Vorderbeinen, einer nach dem anderen
        orte = ((vorn[0], 9.0, 34.0), (vorn[1], 10.0, 36.0), (zwei[0], 21.0, 27.0), (zwei[1], 22.0, 28.0), (vorn[0], -3.0, 38.0))
        wann = (12, 20, 28, 36, 45)

        def angriff(h):
            t = h.t
            k = kf(t, (0, 0.0), (8, 1.0), (46, 1.0), (58, 0.0))
            leben(h, a, 0.4)
            h.schieb("leib", 0, 2.5 * k, 3.0 * k)
            stoss = 0.0
            for (n, x, z), t0 in zip(orte, wann):
                heb = kf(t, (t0 - 9, 0.0), (t0 - 3, 1.0), (t0, 0.0, "e"))
                da = kf(t, (t0 - 9, 0.0), (t0 - 6, 1.0), (t0 + 4, 1.0), (t0 + 9, 0.0))
                if da <= 0:
                    continue
                stoss = max(stoss, kf(t, (t0 - 2, 0.0), (t0, 1.0, "e"), (t0 + 5, 0.0)))
                zu(h, n, x, 30.0 * heb, z - 6.0 * heb, da, 0.15 * heb)
            h.schieb("leib", 0, -3.2 * stoss, 2.2 * stoss)
            h.dreh("leib", -8 * k + 14 * stoss, 0, 0)
            kiefer(h, 0.5 * k)
        marken = {}
        for i, ((n, x, z), t0) in enumerate(zip(orte, wann), 1):
            marken.update({f"stich{i}": t0, f"x{i}": int(s_(n) * x), f"z{i}": int(z)})
        aus.append(Clip("angriff", 58, False, angriff, marken=marken))

    if art == "tiefe":                                                               # zwei Hiebe mit den langen Fühlern, erst links, dann rechts
        fl, fr = [k for k in a.fuehler if k[0] == "l"][0], [k for k in a.fuehler if k[0] == "r"][0]
        weit = sum(w.info["spinne"][fl][1])

        def angriff(h):
            t = h.t
            k = kf(t, (0, 0.0), (7, 1.0), (30, 1.0), (40, 0.0))
            leben(h, a, 0.4)
            dreh = kf(t, (0, 0.0), (9, 1.0), (14, -1.0, "e"), (18, -1.0), (26, 1.0, "e"), (40, 0.0))
            h.schieb("leib", 0, -1.6 * g * k, 0)
            h.dreh("leib", -7 * k, 13 * dreh * k, 4 * dreh * k)
            kiefer(h, 0.6 * k)
            for v, n in ((1, "l"), (-1, "r")):
                h.dreh("taster_" + n, -8 * k, v * 16 * k, 0)
            for f, v, t0 in ((fl, 1, 13), (fr, -1, 25)):
                # ausholen: weit zur eigenen Seite und nach hinten; dann im Bogen vor ihr entlang bis auf die andere
                u = kf(t, (t0 - 10, 0.0), (t0 - 4, 1.0), (t0 + 3, 1.0), (t0 + 9, 0.0))
                if u <= 0:
                    continue
                w0 = kf(t, (t0 - 4, 122.0), (t0, 0.0, "e"), (t0 + 3, -72.0), (t0 + 9, -40.0))
                ho = kf(t, (t0 - 10, 8.0), (t0 - 4, 21.0), (t0 - 1, 7.5), (t0 + 3, 6.5), (t0 + 9, 9.0)) * g
                r = weit * kf(t, (t0 - 10, 0.55), (t0 - 4, 0.66), (t0, 0.95), (t0 + 4, 0.9), (t0 + 9, 0.6))
                x, z = v * math.sin(math.radians(w0)) * r, math.cos(math.radians(w0)) * r
                ruh = a.fuss[f] + np.array([0, 4 * g, 0])
                q = ruh + (np.array([x, ho, z]) - ruh) * u
                frei(h, f, q - a.fuss[f], 1.0, 0.25 + 0.6 * u)
        aus.append(Clip("angriff", 40, False, angriff, marken={"eins": 13, "zwei": 25}))

    if art == "hoehle":                                                              # sie reißt die Kiefer auf und spritzt
        def angriff(h):
            t = h.t
            hol = kf(t, (0, 0.0), (8, 1.0), (10, 0.0, "e"))
            stoss = kf(t, (8, 0.0), (10, 1.0, "e"), (15, 0.8), (22, 0.0))
            leben(h, a, 0.4)
            h.schieb("leib", 0, (2.0 * hol - 0.6 * stoss) * g, (-3.6 * hol + 3.4 * stoss) * g)
            h.dreh("leib", -27 * hol - 6 * stoss, 0, math.sin(t * 2.6) * 2 * stoss)
            h.dreh("hinterleib", 24 * hol - 16 * stoss, 0, 0)
            h.gross("hinterleib", 1 + 0.10 * hol - 0.10 * stoss)
            kiefer(h, max(hol, stoss))
            for n in vorn:
                zu(h, n, 9.0 * g, (13.0 * hol + 9.0 * stoss) * g, (11.0 + 3.0 * stoss) * g, max(hol, stoss), 0.3 * hol)
        aus.append(Clip("angriff", 22, False, angriff, marken={"treffer": 10}))
    return aus
