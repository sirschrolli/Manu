"""
Die Bewegungen der Spinnen (2.0, Teil 7). Gehen, klettern und auf Stufen stehen macht das Spiel selbst (client/beast/SpiderGait, hier gang.py): Ein Fuß steht auf seinem Platz in
der Welt, bis eine Bewegung ihn löst ({@link #frei}). Hier steht, was der Leib tut – atmen, wippen, drohen, zustoßen, springen, sterben – und welche Beine dabei mitmachen.

    python3 spinne_clips.py bogen AUS.jpg ART [CLIP …]      jede Bewegung in acht Bildern
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from bewegung import Clip, Haltung, bogen_, kf, nach  # noqa: E402
from gestalt import _kasten  # noqa: E402
from spinne import ARTEN, stelle  # noqa: E402
from spinne_angriff import eigene  # noqa: E402
import spinne_nest  # noqa: E402, F401  (die Spinnen der Dungeons und die großen stehen in derselben Liste)
from spinne_nest_clips import nest, reiten  # noqa: E402

SEITEN = ((1, "l"), (-1, "r"))


class Wer:
    """Was eine Art eigen macht."""

    def __init__(self, w, ruhig=1.0, wild=1.0):
        self.w, self.ruhig, self.wild = w, ruhig, wild
        sp = w.info["spinne"]
        self.hoch = float(w.knochen["leib"].um[1])
        self.reich = float(np.mean([sum(v[1]) for k, v in sp.items() if k not in w.info.get("fuehler", ())]))
        self.g = self.reich / 25.0                                                  # so viel größer als eine gewöhnliche Spinne
        self.beine = list(sp)
        kasten = _kasten(w.knochen["hinterleib"].szene, w.info.get("weit", 24))
        self.ende = float(kasten[0][2]) if kasten else -14.0                         # so weit hinten endet der Hinterleib
        self.fuss = {k: np.array(v[2], float) for k, v in sp.items()}
        self.fuehler = w.info.get("fuehler", ())


def frei(h: Haltung, k: str, weg, wie=1.0, streck=0.0) -> None:
    """Bein k löst sich vom Boden: Sein Fuß will {@code weg} vom Ruheplatz fort ({@code wie}: 0 steht, 1 ganz frei)."""
    h.o["f_" + k] = np.array(weg, float)
    h.s["f_" + k] = np.array([1.0 - min(1.0, max(0.0, wie)), 1.0 - streck, 1.0])


def leben(h: Haltung, a: Wer, k=1.0) -> None:
    """Was nie aufhört: atmen, tasten, die Klauen rühren sich; Fühler schwingen durch die Luft."""
    g = a.g
    h.schieb("leib", 0, h.welle(0.5) * 0.14 * g * k, 0)
    h.gross("hinterleib", 1 + 0.012 * h.welle(0.5, 0.2), 1 + 0.016 * h.welle(0.5, 0.2), 1)
    h.dreh("hinterleib", h.welle(0.5, 0.35) * 1.1 * k, h.welle(0.25) * 1.2 * k, 0)
    for s, n in SEITEN:
        ph = 0.0 if s > 0 else 0.37
        h.dreh("taster_" + n, h.welle(1.25, ph) * 6 * k, h.welle(0.5, ph) * 4 * k, 0)
        h.dreh("tasterspitze_" + n, h.welle(1.25, ph + 0.18) * 9 * k, 0, 0)
        h.dreh("klaue_" + n, h.welle(0.75, ph) * 3, 0, s * (2 + h.welle(0.5, ph) * 2))
    for f in a.fuehler:
        s = 1 if f[0] == "l" else -1
        ph = 0.0 if s > 0 else 0.45
        frei(h, f, (s * h.welle(0.5, ph) * 7 * g, 4 * g + h.welle(0.75, ph + 0.2) * 5 * g, h.welle(0.25, ph) * 9 * g), 1.0, 0.25)


def kiefer(h: Haltung, auf: float, zu: float = 0.0) -> None:
    """Die Kiefer: {@code auf} spreizt sie und hebt die Klauen, {@code zu} schlägt sie ein."""
    for s, n in SEITEN:
        h.dreh("kiefer_" + n, -14 * auf + 10 * zu, s * 6 * auf, s * 9 * auf)
        h.dreh("klaue_" + n, -52 * auf + 26 * zu, 0, s * 12 * auf)


def alle(name: str) -> dict:
    """Alle Bewegungen einer Art."""
    w = ARTEN[name][0]()
    a = Wer(w)
    g = a.g
    vorn = [k for k in a.beine if k[1] == "1" and k not in a.fuehler] or [k for k in a.beine if k[1] == "2"]
    zwei = [k for k in a.beine if k[1] == str(int(vorn[0][1]) + 1)]
    hinten = [k for k in a.beine if k[1] == "4"]
    s_ = lambda k: 1 if k[0] == "l" else -1  # noqa: E731

    def ruhe(h):
        leben(h, a)
        # ab und zu hebt sich ein Bein und setzt sich wieder
        t = h.t
        for k, t0 in ((zwei[0], 38), (hinten[1], 71)):
            u = (t - t0) / 9
            if 0 < u < 1:
                frei(h, k, (0, 1.8 * g * bogen_(u), 0.9 * g * bogen_(u)), min(1.0, 3 * bogen_(u)))

    def umsehen(h):
        leben(h, a)
        t, d = h.t, h.dauer
        e = kf(t, (0, 0.0), (10, 1.0), (d - 12, 1.0), (d, 0.0))
        h.dreh("leib", -7 * e, kf(t, (0, 0), (16, 13), (34, 13), (50, -12), (d - 8, -12), (d, 0)) * a.ruhig, 0)
        h.schieb("leib", 0, 0.9 * g * e, 0)
        k = vorn[0] if t < 42 else vorn[1]
        u = kf(t, (4, 0.0), (13, 1.0), (33, 1.0), (40, 0.0)) if t < 42 else kf(t, (44, 0.0), (53, 1.0), (d - 10, 1.0), (d - 3, 0.0))
        frei(h, k, (s_(k) * -1.5 * g, (6.5 + 1.6 * math.sin(t * 0.55)) * g * u, (3.0 + 1.6 * math.cos(t * 0.4)) * g * u), u, 0.2 * u)

    def gang(h):
        leben(h, a)
        # (im Takt der Füße, SpiderGait#pace: Am höchsten ist sie, wenn eine der beiden Beingruppen mitten im Schritt ist)
        h.schieb("leib", math.sin(2 * math.pi * h.t / h.dauer) * 0.3 * g, math.sin(4 * math.pi * h.t / h.dauer - 2.07) * 0.32 * g, 0)
        h.dreh("leib", 1.5, math.sin(2 * math.pi * h.t / h.dauer) * 1.6, math.cos(2 * math.pi * h.t / h.dauer) * 1.4)
        h.dreh("hinterleib", math.sin(4 * math.pi * h.t / h.dauer + 0.8) * 1.6, math.sin(2 * math.pi * h.t / h.dauer + 0.6) * -3.2, 0)

    def lauf(h):
        gang(h)
        h.schieb("leib", 0, -1.0 * g, 0)
        h.dreh("leib", 3, 0, 0)

    def treffer(h):
        t = h.t
        k = kf(t, (0, 0.0), (1.5, 1.0, "a"), (h.dauer, 0.0))
        h.schieb("leib", 0, -2.6 * g * k, -2.0 * g * k)
        h.dreh("leib", -9 * k, 5 * k, 7 * k)
        h.dreh("hinterleib", 12 * k, 0, 0)
        kiefer(h, 0.7 * k)
        for n in a.beine:
            if n in a.fuehler:
                continue
            f = a.fuss[n]
            frei(h, n, (-f[0] * 0.24 * k, 0.6 * g * k, -f[2] * 0.24 * k), 0.8 * k)

    def drohen(h):
        leben(h, a, 0.6)
        b = h.welle(1.0)
        h.dreh("leib", -24, h.welle(0.5) * 3, 0)
        h.schieb("leib", 0, 0.8 * g, -1.4 * g)
        h.dreh("hinterleib", 20 + b * 2, 0, 0)
        kiefer(h, 0.75 + 0.25 * h.welle(1.5, 0.2))
        for n in vorn:
            s = s_(n)
            frei(h, n, (s * (3.6 + h.welle(1.0, 0.1 * s) * 1.1) * g, (15.0 + h.welle(1.0, 0.25 + 0.1 * s) * 1.5) * g, (1.5 + b * 0.8) * g), 1.0, 0.45)
        for n in zwei:
            s = s_(n)
            frei(h, n, (s * 1.8 * g, (8.6 + h.welle(1.0, 0.4 + 0.15 * s) * 1.2) * g, 4.6 * g), 1.0, 0.3)

    def biss(h):
        t = h.t
        hol = kf(t, (0, 0.0), (4, 1.0), (6, 0.0, "e"))
        stoss = kf(t, (4, 0.0), (6.5, 1.0, "e"), (9, 0.75), (h.dauer, 0.0))
        h.schieb("leib", 0, (1.5 * hol - 1.0 * stoss) * g, (-3.2 * hol + 6.2 * stoss) * g)
        h.dreh("leib", -15 * hol + 11 * stoss, 0, 0)
        h.dreh("hinterleib", 12 * hol - 10 * stoss, 0, 0)
        kiefer(h, kf(t, (0, 0.0), (4, 1.0), (6, 1.0), (7, 0.0, "a")), kf(t, (6, 0.0), (7.2, 1.0, "a"), (9.5, 0.8), (h.dauer, 0.0)))
        for n in vorn:
            s = s_(n)
            frei(h, n, (s * (1.6 * hol - 3.0 * stoss) * g, (10.5 * hol + 1.2 * stoss * (1 - stoss) * 4) * g, (1.0 * hol + 5.0 * stoss) * g), max(hol, kf(t, (4, 0.0), (5, 1.0), (9, 1.0), (h.dauer, 0.0))), 0.25 * hol)

    def ducken(h):                                                                  # vor dem Sprung: tief in die Knie, die Hinterbeine gespannt
        t, d = h.t, h.dauer
        k = kf(t, (0, 0.0), (d * 0.75, 1.0), (d, 0.92))
        z = math.sin(t * 3.4) * 0.12 * k
        h.schieb("leib", z, -min(a.hoch * 0.42, 3.8 * g) * k, -2.6 * g * k)
        h.dreh("leib", -11 * k, 0, 0)
        h.dreh("hinterleib", 9 * k, 0, z * 8)
        kiefer(h, 0.5 * k)
        for n in vorn:
            frei(h, n, (0, 4.8 * g * k, 1.6 * g * k), k)

    def sprung(h):                                                                  # in der Luft
        leben(h, a, 0.4)
        h.dreh("leib", -8, 0, 0)
        kiefer(h, 0.9)
        for n in a.beine:
            if n in a.fuehler:
                continue
            f, p = a.fuss[n], int(n[1])
            v = 1 if p <= 2 else -1
            frei(h, n, (f[0] * 0.10, (9.0 if p <= 2 else 4.5) * g, v * (4.6 if p in (1, 4) else 1.5) * g), 1.0, 0.35)

    def landen(h):
        t = h.t
        k = kf(t, (0, 0.5), (2.5, 1.0, "a"), (h.dauer, 0.0))
        h.schieb("leib", 0, -3.0 * g * k, 0.6 * g * k)
        h.dreh("leib", 6 * k, 0, 0)
        h.dreh("hinterleib", -12 * k + 6 * nach(t, 3, 3.0, 0.3), 0, 0)

    def tod(h):
        t = h.t
        um = kf(t, (4, 0.0), (17, 1.0, "e"), (20, 0.93), (23, 1.0))
        ein = kf(t, (3, 0.0), (22, 0.72), (44, 1.0))
        zuck = (math.sin(t * 1.9) * 0.6 + math.sin(t * 3.1) * 0.4) * kf(t, (18, 0.0), (24, 1.0), (52, 0.0))
        lage = 2.7 * g if a.hoch < 12 * g else 3.0
        h.dreh("leib", kf(t, (0, 0), (4, -10), (17, 4), (24, 0)), 8 * um, 180 * um)
        h.schieb("leib", 0, (lage - a.hoch) * kf(t, (0, 0.0), (5, -0.12), (17, 1.0, "e")) + 1.4 * g * bogen_((t - 17) / 6), 0)
        h.dreh("hinterleib", -10 * um + 2 * zuck, 0, 0)
        kiefer(h, kf(t, (0, 0.0), (6, 1.0), (40, 0.25)))
        m, v = h.lage("leib")
        for i, n in enumerate(a.beine):
            f = a.fuss[n]
            s = s_(n)
            # erst strampeln sie, dann krümmen sie sich über dem Bauch zusammen
            auf = m @ (np.array([s * (3.4 + 0.5 * (i % 3)) * g, a.hoch - 7.4 * g, f[2] * 0.30])) + v
            weit = m @ (np.array([f[0] * 0.95, a.hoch - 3.0 * g, f[2] * 0.95])) + v
            q = weit + (auf - weit) * ein + np.array([zuck * s * 1.6, zuck * 1.2 * (1 if i % 2 else -1), zuck]) * g
            los = kf(t, (1 + i * 0.4, 0.0), (6 + i * 0.4, 1.0))
            frei(h, n, q - f, los if n not in a.fuehler else 1.0)

    # ---- an der Decke und am Faden ------------------------------------------------------------------------------------------------------------------------------------

    def lauern(h):                                                                  # flach an die Decke gedrückt, die Vorderbeine tasten
        leben(h, a, 0.3)
        h.schieb("leib", 0, -min(a.hoch * 0.40, 3.6 * g) + h.welle(0.25) * 0.12 * g, 0)
        h.dreh("leib", -2 + h.welle(0.25, 0.3) * 0.8, h.welle(0.12) * 2.5, 0)
        kiefer(h, 0.22 + 0.16 * h.welle(0.25, 0.1))
        for i, n in enumerate(vorn):
            s = s_(n)
            u = 0.5 + 0.5 * h.welle(0.25, 0.5 * i)
            frei(h, n, (s * -1.6 * g, (1.0 + 2.6 * u) * g, (3.4 + 1.8 * u) * g), 1.0, 0.45)

    def sturz(h):                                                                   # im Fall: alle Beine weit offen, die Kiefer auf
        leben(h, a, 0.3)
        h.dreh("leib", 9, h.welle(1.7) * 2, h.welle(1.7, 0.2) * 3)
        kiefer(h, 1.0)
        for i, n in enumerate(a.beine):
            if n in a.fuehler:
                continue
            f, p = a.fuss[n], int(n[1])
            z = h.welle(1.7, 0.13 * i)
            frei(h, n, (f[0] * 0.12, (12.0 - 1.4 * abs(p - 2.5) + z) * g, (4.0 if p == 1 else 1.0 if p == 2 else -1.5 if p == 3 else -4.0) * g), 1.0, 0.4)

    def faden(h):                                                                   # am Faden: Kopf nach unten, die Hinterbeine am Seil, die vorderen greifen schon
        leben(h, a, 0.7)
        h.dreh("leib", h.welle(0.5) * 2.0, h.welle(0.5, 0.25) * 2.0, h.welle(0.5, 0.4) * 1.5)
        h.dreh("hinterleib", 6 + h.welle(0.5, 0.1) * 2, 0, 0)
        kiefer(h, 0.45 + 0.35 * h.welle(1.0, 0.3))
        for i, n in enumerate(a.beine):
            if n in a.fuehler:
                continue
            f, p, s = a.fuss[n], int(n[1]) - (1 if a.fuehler else 0), s_(n)
            z = h.welle(1.0, 0.5 * (i % 2) + 0.11 * p)
            if n in hinten:                                                          # Hand über Hand am Seil
                q = (s * 0.6 * g, a.hoch + 0.7 * g, max(a.ende - 1.5 * g, -a.reich * 0.92) - 1.8 * g * z)
            elif p <= 1:
                q = (s * (4.4 + 1.4 * z) * g, a.hoch - (3.6 + 1.2 * z) * g, a.reich * (0.80 + 0.03 * z))
            elif p == 2:
                q = (s * (11.5 + z) * g, a.hoch - (5.0 + z) * g, a.reich * 0.52)
            else:
                q = (s * (8.6 + 0.8 * z) * g, a.hoch - (6.6 + 0.8 * z) * g, 0.8 * g)
            frei(h, n, np.array(q) - f, 1.0, 0.12)

    def ruecken(h):                                                                 # heruntergeschlagen: Sie liegt auf dem Rücken und strampelt
        t, d = h.t, h.dauer
        um = kf(t, (0, 0.6), (3, 1.0, "a"), (d - 8, 1.0), (d - 1, 0.0, "e"))
        lage = 2.7 * g if a.hoch < 12 * g else 3.0
        h.dreh("leib", 4 * um + 6 * math.sin(t * 0.9) * um, 8 * um, 180 * um + 13 * math.sin(t * 0.7) * um)
        h.schieb("leib", 0, (lage - a.hoch) * um + 3.0 * g * bogen_((t - d + 9) / 9), 0)
        h.dreh("hinterleib", -8 * um + 7 * math.sin(t * 1.1) * um, 0, 0)
        kiefer(h, 0.7 + 0.3 * math.sin(t * 1.3))
        m, v = h.lage("leib")
        for i, n in enumerate(a.beine):
            f, s = a.fuss[n], s_(n)
            w1, w2 = math.sin(t * 1.25 + i * 1.7), math.cos(t * 1.05 + i * 2.3)
            q = m @ np.array([s * (6.8 + 2.8 * w1) * g, a.hoch - (8.0 + 2.2 * w2) * g, f[2] * 0.62 + 3.4 * w2 * g]) + v
            frei(h, n, q - f, kf(t, (0, 1.0), (d - 6, 1.0), (d, 0.0)) if n not in a.fuehler else 1.0)

    d_ = max(14.0, a.reich * 0.86 * 0.62)
    liste = [Clip("ruhe", 80, True, ruhe), Clip("umsehen", 92, False, umsehen), Clip("gang", d_, True, gang, schritt=a.reich * 0.86), Clip("lauf", d_, True, lauf, schritt=a.reich * 0.86),
             Clip("treffer", 9, False, treffer), Clip("drohen", 40, True, drohen), Clip("biss", 13, False, biss, marken={"beisst": 7}), Clip("ducken", 12, False, ducken),
             Clip("sprung", 20, True, sprung), Clip("landen", 8, False, landen), Clip("tod", 60, False, tod), Clip("lauern", 160, True, lauern), Clip("sturz", 24, True, sturz),
             Clip("faden", 40, True, faden), Clip("ruecken", 40, False, ruecken)]
    if name == "ritter":
        liste = [reiten(c) for c in liste]
    liste += eigene(a, w, name, leben, frei, kiefer) + nest(a, w, name, leben, frei, kiefer)
    return w, {c.name: c for c in liste}


def main() -> None:
    from ansehen import bogen, portrait, wiese
    from gestalt import netz
    aus, wer, nur = sys.argv[2], sys.argv[3], sys.argv[4:]
    w, clips = alle(wer)
    nz = netz(w, w.info["fein"])
    g, wi, bilder, namen = w.info.get("schau", 1.0), wiese(), [], []
    for c in clips.values():
        if nur and c.name not in nur:
            continue
        for i in range(8):
            t = c.dauer * i / (8 if c.schleife else 7)
            h = c.haltung(w, t)
            stelle(h)
            bilder.append(portrait(nz, (400, 320), 52, 12, h.pose(), hoehe=15 * g, dist=3.9 * g, boden=wi, ss=1, glut=0.3, ohne=[k for k in ("tarnung", "moosdeckel", "netz") if k in w.knochen and float(h.s.get(k, np.zeros(3))[0]) < 0.05 or k == "tarnung" and "-moos" in sys.argv]))
            namen.append(f"{c.name} {t:.0f}")
            if h.fehlt > 1.0:
                print(c.name, round(t), "Fuß fehlt", round(h.fehlt, 1))
    bogen(bilder, 8, aus, namen, rand=3)


if __name__ == "__main__":
    main()
