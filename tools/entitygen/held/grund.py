"""
Alles ohne Waffe in fließender Form (seit 31.12., 19:30 Uhr): rückwärts und seitwärts gehen, schleichen, springen, fallen, landen, klettern, schwimmen, greifen, werfen,
abbauen. Stehen und der Gang nach vorn stehen in stil.py.
"""
from __future__ import annotations

import math

import numpy as np

from ..stage import euler
from .clips import L, R, arm, plus, schleife, turn
from .moves import RATE, Clip, State, _spline, matrix, qslerp, quat, rot
from .rig import Rig
from .stil import STAND, TAU, Kette, gang, kreis, pendel, ruhig, schulter, weich


def schluessel(name: str, orte: list, *, treffer: float | None = None) -> Clip:
    """Weiche Kurven durch Haltungen ``[(Tick, Rig)]``: ohne Halt an den Zwischenorten, ruhig am Anfang und am Ende."""
    t = np.array([o[0] for o in orte], float)
    s = [State.of(o[1]) for o in orte]
    bahn = {k: _spline(t, np.array([x[k] for x in s])) for k in s[0] if k not in ("rq", "lq")}
    lagen = {}
    for k in ("rq", "lq"):
        q = [x[k] for x in s]
        for i in range(1, len(q)):
            if q[i] @ q[i - 1] < 0:
                q[i] = -q[i]
        lagen[k] = _spline(t, np.array(q))

    def bei(x):
        out = State()
        for k, f in bahn.items():
            out[k] = np.atleast_1d(f(x))
        for k, f in lagen.items():
            v = f(x)
            out[k] = v / np.linalg.norm(v)
        return out
    c = Clip(name, orte[0][1])
    ende = float(t[-1])
    n = int(round(ende * RATE * 4))
    c.frames = [(ende * i / n, bei(ende * i / n)) for i in range(n + 1)]
    c.t, c.lead, c.smooth = ende, 0.0, 0.0
    c.cur = c.frames[-1][1].copy()
    if treffer is not None:
        c.mark("hit", treffer)
    return c


def rueckwaerts(c: Clip) -> Clip:
    """Dieselbe Schleife rückwärts gespielt."""
    zeiten = [f[0] for f in c.frames]
    c.frames = [(t, f[1]) for t, f in zip(zeiten, reversed(c.frames))]
    c.cur = c.frames[-1][1].copy()
    return c


def seitwaerts(name: str, dir_: int, ticks: float = 13.3, stride: float = 46, plant: float = 0.40) -> Clip:
    """
    Zur Seite laufen (``dir_`` = 1: nach seiner Linken): Die Hüfte dreht sich halb in die Richtung, die Brust bleibt vorn; die Füße gehen in zwei Spuren, einer vor
    dem anderen vorbei.
    """
    d = stride * plant * 0.62                                                    # (so weit reichen die Beine zur Seite)
    v = d * (1 - plant) / plant
    neig = kreis([(0.0, -8), (plant * 0.3, 0), (plant * 0.6, 3), (plant * 0.95, 26), (plant + (1 - plant) * 0.3, 34), (plant + (1 - plant) * 0.7, 6)])
    arme = pendel(20, 20, 40, 52, 12)

    def fuss(p, sx):
        p %= 1.0
        spur = -1.7 if sx * dir_ < 0 else 1.7                                    # der äußere Fuß geht vorn vorbei
        toe = 44.0 * dir_ * sx
        if p < plant:
            return (d / 2 - d * p / plant) * dir_, spur, toe, neig(p), 0.0
        u = (p - plant) / (1 - plant)
        x = -((2 * u ** 3 - 3 * u * u + 1) * d / 2 + (u ** 3 - 2 * u * u + u) * v + (3 * u * u - 2 * u ** 3) * -d / 2 + (u ** 3 - u * u) * v)
        h = 2.7 * math.sin(math.pi * u) ** 2 + 1.5 * math.sin(math.pi * min(1.0, u / 0.7)) ** 2
        return x * dir_, spur, toe, neig(p), h

    def fn(a):
        p = a / TAU
        s = State.of(STAND)
        fr, fl = fuss(p, R), fuss(p + 0.5, L)
        mitte = math.cos(2 * a - TAU * plant)
        hoch = 0.55 * (0.5 - 0.5 * mitte)
        s["fr"], s["fl"] = np.array([*fr[:4], fr[4] + hoch * 0.7]), np.array([*fl[:4], fl[4] + hoch * 0.7])
        last = math.sin(a - math.pi * plant + math.pi / 2)
        plus(s, hip=(0, 1.1 + 0.55 * mitte - hoch, 0), hipr=(4, -34 * dir_ + 5 * math.cos(a), 3.0 * dir_ + 1.6 * last), chest=(1.0, 28 * dir_ - 8 * math.cos(a - 0.35), 1.5 * dir_ - 2.4 * last), look=(0.4 * mitte, 0, 0))
        arme(s, a, mitte, last)
        return s
    c = schleife(name, ticks, fn)
    c.stride = stride / 16.0
    return c


GEDUCKT = STAND.but(hip=(0, 3.1, 1.5), hipr=(21, 0, 0), chest=(12, 0, 0), fr=(-2.6, 2.0, 15, 0, 0), fl=(2.6, -2.2, 6, 0, 0))


def schleicht() -> list:
    """Schleichen: tief in den Knien, leise abgerollt, die Hände vor dem Leib."""
    def arme(ruhe: float):
        def fn(s, a, mitte, last):
            k = math.cos(a)
            for sx, key, m in ((R, "rh", 1), (L, "lh", -1)):
                s[key] = schulter(s, sx) + np.array([-sx * 0.6, 6.9 + 0.25 * mitte, -4.4 - m * 1.5 * k * ruhe])
        return fn

    def still(a):
        s = State.of(GEDUCKT)
        plus(s, hip=(0.35 * math.sin(a), 0.12 * math.sin(2 * a), 0), chest=(-1.2 * math.sin(2 * a), 0, 1.2 * math.sin(a)))
        arme(0.15)(s, a, math.sin(2 * a - 0.8) * 0.6, 0.0)
        return s
    geht = gang("duckt_geht", GEDUCKT, 25, 25, 0.60, hub=1.8, ferse=1.3, neig=0, federn=0.7, tief=0.1, dreh=8, gegen=5, wiege=0.8, kipp=2.4, breit=2.3, zeh=30, arme=arme(1.0), kopf=0.2)
    return [schleife("duckt", 78, still), geht]


def luft() -> list:
    """Springen, fallen, landen, schweben."""
    ab = STAND.but(hip=(0, 1.9, 0.5), hipr=(14, 0, 0), chest=(8, 0, 0), rh=arm(R, -34, 20, 10), lh=arm(L, -34, 20, 10), fr=(-2.2, 0.8, 8, 0, 0), fl=(2.2, -0.8, 6, 0, 0))
    hoch = STAND.but(hip=(0, -0.7, 0), hipr=(3, 5, 0), chest=(-4, -12, 0), rh=(-7.6, 9.6, 2.6), lh=(5.0, 3.0, -7.2), free=1.0, legr=(-42, 2, 62), legl=(14, -2, 20))
    oben = STAND.but(hip=(0, -0.3, 0), hipr=(5, 5, 0), chest=(-1, -9, 0), rh=(-9.6, 7.6, 0.6), lh=(7.6, 4.6, -5.4), free=1.0, legr=(-52, 4, 74), legl=(16, -4, 30))
    weit = STAND.but(hipr=(7, 2, 0), chest=(2, -4, 0), rh=(-10.8, 5.8, -1.8), lh=(10.2, 5.2, -3.0), free=1.0, legr=(-34, 5, 50), legl=(2, -5, 34))
    ab_luft = ab.but(free=0.0)
    out = [schluessel("springt", [(0, ab_luft), (1.6, hoch.but(free=0.7, legr=(-14, 2, 24), legl=(8, -2, 8), hip=(0, -0.2, 0))), (4.2, hoch), (7.0, oben), (12.0, weit)])]

    def faellt(a):
        s = State.of(STAND.but(hipr=(8, 0, 0), chest=(5, 0, 0), free=1.0, legr=(-24, 7, 42), legl=(4, -7, 34)))
        for key, sx, ph in (("rh", R, 0.0), ("lh", L, 1.9)):
            s[key] = np.array(arm(sx, 10 + 15 * math.sin(a + ph), 30, 62 + 13 * math.cos(a + ph)))
        plus(s, legr=(7 * math.sin(a), 0, 8 * math.cos(a)), legl=(-7 * math.sin(a + 0.4), 0, -8 * math.cos(a + 0.4)), chest=(0, 3 * math.sin(a), 2.5 * math.cos(a)))
        return s
    out.append(schleife("faellt", 20, faellt))
    tief = STAND.but(hip=(0, 3.7, 1.3), hipr=(22, 0, 0), chest=(13, 0, 0), rh=(-7.8, 11.6, -4.4), lh=(7.8, 11.2, -4.8), fr=(-2.7, 1.8, 14, 0, 0), fl=(2.7, -1.9, 9, 0, 0))
    out.append(schluessel("landet", [(0, STAND.but(hip=(0, 0.9, 0), hipr=(8, 0, 0), rh=arm(R, 10, 30, 44), lh=arm(L, 10, 30, 44))), (2.0, tief), (3.2, tief.but(hip=(0, 3.5, 1.2))), (6.4, STAND.but(hip=(0, 0.6, 0.2), hipr=(4, 0, 0))), (9.0, STAND)]))
    return out


def griffe() -> list:
    """Kurze Handgriffe: etwas benutzen, hinstellen, werfen."""
    vor_r = STAND.but(hipr=(8, -8, 0), chest=(6, -14, 0), rh=(-4.2, 5.4, -10.8), lh=(6.4, 9.8, 0.4), fr=(-2.2, 0.8, 9, 0, 0), fl=(2.2, -0.8, 7, 0, 0))
    vor_l = STAND.but(hipr=(8, 8, 0), chest=(6, 14, 0), lh=(4.2, 5.4, -10.8), rh=(-6.4, 9.8, 0.4))
    out = []
    for name, ziel, hand, mitte in (("greift", vor_r, "rh", (-6.0, 7.4, -6.6)), ("greift_links", vor_l, "lh", (6.0, 7.4, -6.6))):
        halb = STAND.but(hipr=(4, ziel.hipr[1] * 0.4, 0), chest=(3, ziel.chest[1] * 0.4, 0), **{hand: mitte})
        out.append(schluessel(name, [(0, STAND), (0.9, halb), (2.0, ziel), (3.1, ziel.but(**{hand: tuple(np.array(getattr(ziel, hand)) + [0, 0.5, 0.5])})), (5.4, halb), (7.6, STAND)], treffer=2.0))
    # ein kleiner Wurf (Schneeball, Trank, Perle)
    out.append(schluessel("wirft", [(0, STAND), (0.7, STAND.but(hipr=(0, 10, 0), chest=(-2, 14, 0), rh=(-9.2, 4.6, 1.6), lh=(5.4, 8.2, -4.0), fr=(-2.3, 1.2, 12, 3, 0), fl=(2.3, -1.2, 6, 0, 0))), (1.5, STAND.but(hipr=(-3, 18, 0), chest=(-7, 24, 0), rh=(-8.8, -2.4, 2.2), lh=(4.6, 5.6, -7.0), fr=(-2.4, 1.6, 14, 6, 0), fl=(2.3, -1.6, 6, 0, 0))),
                                    (2.1, STAND.but(hipr=(3, 4, 0), chest=(1, 6, 0), rh=(-6.8, -4.6, -5.2), lh=(5.8, 7.0, -4.6), fr=(-2.4, 1.6, 14, 14, 0), fl=(2.3, -1.6, 6, 0, 0))),
                                    (3.0, STAND.but(hipr=(12, -12, 0), chest=(11, -20, 0), rh=(-3.6, 2.6, -14.2), lh=(7.6, 8.6, 0.6), fr=(-2.4, 2.2, 14, 22, 0), fl=(2.3, -2.2, 6, 0, 0))),
                                    (4.2, STAND.but(hipr=(12, -14, 0), chest=(10, -22, 0), rh=(-0.2, 8.6, -8.6), lh=(7.6, 8.8, 1.0), fr=(-2.4, 2.2, 14, 20, 0), fl=(2.3, -2.2, 6, 0, 0))), (9.0, STAND)], treffer=2.7))
    return out


def schlaegt(name: str, ticks: float, hoch: Rig, mitte: Rig, tief: Rig, ab: float = 0.34) -> Clip:
    """
    Immer wieder zuschlagen (abbauen, fällen, graben) als weiche Schleife: langsam hinauf, schnell durch die ``mitte`` hinunter, ein kleiner Rückprall. Die Hüfte ist
    immer ein wenig voraus, die Klinge hinterher.
    """
    a, m, b = State.of(hoch), State.of(mitte), State.of(tief)
    # 0: oben, 1: unten
    k = kreis([(0.0, 0.0), (ab * 0.36, 0.10), (ab * 0.72, 0.62), (ab, 1.0), (ab + 0.07, 0.93), (ab + 0.16, 0.90), (ab + (1 - ab) * 0.58, 0.42), (ab + (1 - ab) * 0.86, 0.04)])
    vor = {"hip": 0.07, "hipr": 0.07, "chest": 0.045, "lh": 0.03, "rh": 0.0}

    def fn(w):
        u = w / TAU
        s = State()
        for c in a:
            x = k(u + vor.get(c, 0.0))
            hinunter = 1.0 if (u % 1.0) < ab else 0.45                          # hinauf geht es dichter am Leib
            bogen = 4 * x * (1 - x) if 0 < x < 1 else 0.0
            if c in ("rq", "lq"):
                x = k(u - 0.025)
                s[c] = qslerp(qslerp(a[c], m[c], min(1.0, 2 * x)), qslerp(m[c], b[c], max(0.0, 2 * x - 1)), weich(x))
            else:
                s[c] = a[c] + (b[c] - a[c]) * x + (m[c] - (a[c] + b[c]) / 2) * bogen * (hinunter if c == "rh" else 1.0)
        return s
    # der Bogen wechselt weich zwischen hinunter und hinauf
    c = schleife(name, ticks, fn)
    f = [x[1] for x in c.frames]
    n = len(f) - 1
    ker = np.array([1, 3, 4, 3, 1], float) / 12
    neu = []
    for i in range(n + 1):
        s = State()
        for key in f[0]:
            if key in ("rq", "lq"):
                s[key] = f[i % n][key].copy()
            else:
                s[key] = sum(w * f[(i + j - 2) % n][key] for j, w in enumerate(ker))
        neu.append((c.frames[i][0], s))
    c.frames = neu
    return c


def arbeit() -> list:
    """Abbauen mit Hacke, Schaufel, Axt und mit bloßer Hand."""
    W = STAND.but(hip=(0, 0.7, 0), fr=(-2.6, 2.2, 18, 4, 0), fl=(2.4, -2.2, 6, 0, 0), lh=(5.4, 8.6, -3.6))
    G = dict(lhold=1.0, lgrip=7.0)
    out = [schlaegt("werkzeug_hackt", 8.5,
                    W.but(hipr=(-2, 18, 0), chest=(-7, 18, 0), rh=(-7.6, -0.8, 0.4), rup=(-0.14, -0.80, 0.58), redge=(0, -0.59, -0.81), lh=(4.8, 5.8, -5.8)),
                    W.but(hipr=(6, 4, 0), chest=(3, 2, 0), rh=(-6.2, -0.6, -7.2), rup=(-0.06, -0.86, -0.51), redge=(0, 0.51, -0.86), lh=(5.8, 7.4, -3.6)),
                    W.but(hip=(0, 1.4, -0.8), hipr=(15, -10, 0), chest=(13, -16, 0), rh=(-4.0, 6.6, -11.4), rup=(0.02, 0.34, -0.94), redge=(0, 0.94, 0.34), lh=(7.0, 8.8, -0.4))),
           schlaegt("werkzeug_graebt", 11.5,
                    W.but(hip=(0, 1.0, 0.4), hipr=(5, 26, 0), chest=(2, 18, 0), rh=(-6.8, 7.6, 1.4), rup=(0.30, 0.30, -0.91), redge=(0, 0.95, 0.31), **G),
                    W.but(hip=(0, 1.4, 0), hipr=(12, 14, 0), chest=(10, 8, 0), rh=(-6.0, 8.6, -2.0), rup=(0.26, 0.44, -0.86), redge=(0, 0.89, 0.46), **G),
                    W.but(hip=(0, 2.0, -0.8), hipr=(20, 6, 0), chest=(16, 0, 0), rh=(-4.6, 10.2, -5.8), rup=(0.20, 0.58, -0.79), redge=(0, 0.81, 0.59), **G), 0.42),
           schlaegt("werkzeug_faellt", 9.5,
                    W.but(hip=(0, 0.9, 0.2), hipr=(3, 32, 0), chest=(0, 30, 0), rh=(-9.2, 3.4, 2.2), rup=(-0.66, -0.44, 0.61), redge=(-0.6, 0, -0.78), lh=(3.8, 6.0, -7.0)),
                    W.but(hip=(0, 1.2, -0.3), hipr=(7, 8, 0), chest=(5, 4, 0), rh=(-8.0, 4.4, -7.4), rup=(-0.72, -0.18, -0.67), redge=(0.68, 0, -0.73), lh=(6.4, 7.6, -3.0)),
                    W.but(hip=(0, 1.6, -0.9), hipr=(11, -16, 0), chest=(9, -24, 0), rh=(-2.4, 6.6, -11.2), rup=(0.30, 0.10, -0.95), redge=(0.95, 0, 0.30), lh=(8.0, 8.2, 1.4))),
           schlaegt("faust_haut", 8.0,
                    W.but(hipr=(4, 20, 0), chest=(2, 18, 0), rh=(-7.4, 4.6, -1.6), lh=(4.8, 6.8, -5.8)), W.but(hipr=(7, 6, 0), chest=(5, 2, 0), rh=(-6.0, 3.6, -7.4), lh=(5.8, 7.4, -4.2)),
                    W.but(hip=(0, 0.9, -0.6), hipr=(11, -12, 0), chest=(8, -18, 0), rh=(-3.4, 4.6, -11.8), lh=(6.8, 8.2, -1.6)))]
    return out


def klettern_schwimmen() -> list:
    out = []

    def klettert(a):
        s = State.of(STAND.but(hipr=(4, 0, 0), chest=(2, 0, 0), free=1.0))
        for key, leg, sx, ph in (("rh", "legl", R, 0.0), ("lh", "legr", L, math.pi)):
            w = a + ph
            u = 0.5 + 0.5 * math.sin(w)
            greift = max(0.0, math.cos(w))                                       # auf dem Weg nach oben löst sich die Hand von der Leiter
            s[key] = np.array([sx * (4.8 + 0.6 * greift), 5.8 - 11.6 * u, -6.4 + 2.2 * greift])
            k = 0.5 + 0.5 * math.sin(w - 0.25)
            loes = max(0.0, math.cos(w - 0.25))
            s[leg] = np.array([-18 - 50 * k - 6 * loes, -sx * 4.0, 36 + 48 * k + 16 * loes])
        plus(s, chest=(0, 9 * math.sin(a), 5 * math.sin(a)), hipr=(0, -3 * math.sin(a), -4 * math.sin(a)), hip=(0.4 * math.sin(a), 0.35 * math.sin(2 * a), 0))
        return s
    out.append(schleife("klettert", 20, klettert))

    def krault(a):
        s = State.of(STAND.but(free=1.0, chest=(-4, 0, 0)))
        for key, sx, ph in (("rh", R, 0.0), ("lh", L, math.pi)):
            w = a + ph + 0.22 * math.sin(a + ph)                                 # unter Wasser länger als darüber
            u = 0.5 - 0.5 * math.cos(w)
            s[key] = np.array([sx * (6.8 - 2.0 * u), 2.0 - 8.8 * math.cos(w + math.pi), 5.4 * math.sin(w)])
            s["relb" if sx < 0 else "lelb"] = np.array([sx * 0.75, 0.55, 0.35 * math.sin(w)])
        plus(s, chest=(0, 18 * math.cos(a), 0), hipr=(0, -8 * math.cos(a), 0))
        for leg, ph in (("legr", 0.0), ("legl", math.pi)):
            s[leg] = np.array([15 * math.sin(3 * a + ph), 0.0, 13 + 12 * math.sin(3 * a + ph - 1.1)])
        return s
    out.append(schleife("krault", 24, krault))

    def tritt(a):
        s = State.of(STAND.but(hipr=(9, 0, 0), chest=(4, 0, 0), free=1.0))
        for key, sx in (("rh", R), ("lh", L)):
            s[key] = np.array(arm(sx, 34 + 13 * math.sin(2 * a), 26 + 10 * math.sin(2 * a - 0.8), 46 + 22 * math.cos(2 * a)))
        for leg, ph in (("legr", 0.0), ("legl", math.pi)):
            s[leg] = np.array([-30 + 25 * math.sin(a + ph), 0, 48 + 32 * math.cos(a + ph - 0.2)])
        plus(s, hip=(0, 0.6 * math.sin(2 * a), 0), chest=(0, 5 * math.sin(a), 0))
        return s
    out.append(schleife("tritt", 30, tritt))
    return out


def grund() -> list:
    zurueck = rueckwaerts(gang("weicht", STAND, 13.3, 46, 0.42, hub=1.8, ferse=1.4, neig=0.5, federn=1.2, tief=1.0, dreh=6, gegen=5, wiege=0.6, kipp=2.2, flug=0.5, zeh=26, arme=pendel(18, 20, 34, 46, 10)))
    return [zurueck, seitwaerts("links", 1), seitwaerts("rechts", -1)] + schleicht() + luft() + klettern_schwimmen() + griffe() + arbeit()
