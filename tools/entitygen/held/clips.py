"""
Alle Bewegungen des Spielers (seit 2.0). Der Treffer fällt in Minecraft im Augenblick des Klicks: Darum holen die Hiebe kaum aus (gut einen Tick), schwingen
kräftig durch und laufen lang aus; jeder endet dort, wo der nächste beginnen kann. ``mark("hit")`` ist der Augenblick, in dem die Klinge vorn ist.

Namen: ``steht``, ``laeuft``, ``rennt`` … für die leere Hand; je Waffenart ``<art>_steht`` (ruhig), ``<art>_wacht`` (Kampf), ``<art>_laeuft``, ``<art>_rennt``,
``<art>_1`` … ``<art>_n`` (die Folge der Hiebe), ``<art>_sprung`` (aus dem Fall), ``<art>_sturm`` (aus vollem Lauf).
"""
from __future__ import annotations

import math

import numpy as np

from .moves import EASE, RATE, Clip, State, _spline, frame, matrix, mixed, qslerp, quat, rot
from .rig import FORE, UPPER, Rig

R, L = -1, 1


def arm(side: int, swing: float, elbow: float, out: float = 0.0, x: float = 6.0) -> tuple:
    """Wo die Hand ist, wenn der Oberarm um ``swing`` Grad nach vorn schwingt und der Ellbogen um ``elbow`` Grad gebeugt ist (``out``: Grad vom Leib weg)."""
    a, b, o = math.radians(swing), math.radians(swing + elbow), math.radians(out)
    down = UPPER * math.cos(a) + FORE * math.cos(b)
    return (side * (x + down * math.sin(o)), 2.0 + down * math.cos(o), -(UPPER * math.sin(a) + FORE * math.sin(b)))


STEHT = Rig(rh=arm(R, 3, 14, 4), lh=arm(L, 3, 14, 4), fr=(-2.1, 0.5, 6, 0, 0), fl=(2.1, -0.5, 6, 0, 0))


# =============================================================================================
# Schleifen
# =============================================================================================

def schleife(name: str, ticks: float, fn) -> Clip:
    """Eine Schleife: ``fn(a)`` gibt zum Winkel a (0 … 2π) die Haltung als State."""
    c = Clip(name, STEHT, loop=True)
    n = int(ticks * RATE * 4)
    c.frames = [(ticks * i / n, fn(i / n * math.tau)) for i in range(n + 1)]
    c.t, c.lead = float(ticks), 0.0
    c.cur = c.frames[-1][1].copy()
    return c


def plus(s: State, **kw) -> State:
    for k, v in kw.items():
        s[k] = s[k] + np.atleast_1d(np.asarray(v, dtype=float))
    return s


def turn(s: State, key: str, axis, deg: float) -> State:
    s[key] = quat(rot(axis, deg) @ matrix(s[key]))
    return s


def ruht(name: str, base: Rig, ticks: float = 72, amp: float = 1.0, weight: float = 1.0, weapon: float = 0.6) -> Clip:
    """Stehen: atmen, das Gewicht wandert von einem Bein aufs andere, die Hände gehen einen Hauch später mit."""
    def fn(a):
        s = State.of(base)
        br, w = math.sin(2 * a), math.sin(a + 0.9) * weight
        late = math.sin(2 * a - 0.7)
        plus(s, hip=(w * 0.45, 0.10 * abs(w), 0), hipr=(0, w * 1.0, -w * 1.2), chest=(-1.1 * br * amp, -w * 1.8, w * 1.6), look=(0.5 * br, w * 1.6, 0),
             rh=(w * 0.25, -0.16 * late * amp, 0.25 * math.sin(a)), lh=(w * 0.25, -0.16 * late * amp, -0.25 * math.sin(a)))
        turn(s, "rq", (1, 0, 0.3), math.sin(2 * a - 0.9) * 1.6 * weapon)
        turn(s, "lq", (1, 0, -0.3), math.sin(2 * a - 1.1) * 1.4 * weapon)
        return s
    return schleife(name, ticks, fn)


def lauf(name: str, base: Rig, ticks: float, stride: float, plant: float, lift: float, kick: float, lean: float, bob: float, twist: float, hop: float = 0.0,
         arms=None, side: float = 0.0, back: bool = False, width: float = 1.7, sink: float = 0.3, roll: float = 2.0, weapon: float = 1.0, toe: float = 34.0) -> Clip:
    """
    Ein Gang als Schleife. ``stride``: Einheiten je Doppelschritt, ``plant``: so lang ist ein Fuß davon am Boden, ``lift``: so hoch geht er vorn, ``kick``: so
    hoch schlägt die Ferse hinten aus, ``hop``: Flug zwischen den Schritten; ``arms(a)`` → Haltung der Arme (sonst wie in ``base`` und ein wenig mit).
    """
    way = -1.0 if back else 1.0

    def foot(p: float, sx: int, yaw: float):
        p %= 1.0
        d = stride * plant
        if p < plant:
            u = p / plant
            z, h = -d / 2 + d * u, 0.0
            pitch = -16 * (1 - u / 0.18) if u < 0.18 else 0.0 if u < 0.55 else (u - 0.55) / 0.45 * toe
        else:
            u = (p - plant) / (1 - plant)
            e = u * u * (3 - 2 * u)
            z = d / 2 - d * e + math.sin(math.pi * u) * (1 - u) * kick * 0.55
            h = math.sin(math.pi * u) ** 1.0 * (kick * (1 - u) + lift * u) * 1.25
            pitch = toe + (kick * 7.0) * math.sin(math.pi * min(1.0, u * 1.25)) * (1 - u) - toe * u - 16 * u ** 3
        z *= way
        if back:
            pitch *= -0.45
        if side:
            return sx * (width + 0.3) - z * side * 0.75, 0.0, yaw, pitch * 0.3, h * 0.7
        return sx * width, z, yaw, pitch, h

    def fn(a):
        p = a / math.tau
        s = State.of(base)
        fr, fl = foot(p, R, base.fr[2] * 0.4), foot(p + 0.5, L, base.fl[2] * 0.4)
        # im Flug sind beide Füße in der Luft: Die Hüfte steigt, und die Füße mit ihr
        beat = math.cos(2 * a - math.tau * plant)                                # 1: Mitte des Stands
        up = hop * max(0.0, -beat)
        s["fr"], s["fl"] = np.array([*fr[:4], fr[4] + up * 0.6]), np.array([*fl[:4], fl[4] + up * 0.6])
        sway = math.sin(a - math.pi * plant + math.pi / 2)                       # + : auf dem rechten Bein
        plus(s, hip=(-0.55 * sway * (0 if side else 1), sink + bob * 0.5 * beat - up, 0), hipr=(lean * (-0.5 if back else 1) * (0.2 if side else 1), math.cos(a) * twist * way * (0.3 if side else 1), sway * roll + side * -lean * 0.5),
             chest=(0, -math.cos(a - 0.25) * twist * 1.9 * way * (0.3 if side else 1), -sway * roll * 1.1), look=(beat * 0.5, 0, 0))
        if arms is not None:
            arms(s, a)
        else:
            swing = -math.cos(a - 0.15) * way * (0.35 if side else 1.0) * weapon
            plus(s, rh=(0.2 * swing, 0.35 * beat, 1.4 * swing), lh=(0.2 * swing, 0.35 * beat, -1.4 * swing))
            turn(s, "rq", (1, 0, 0), -4.0 * swing)
            turn(s, "lq", (1, 0, 0), 4.0 * swing)
        return s
    c = schleife(name, ticks, fn)
    c.stride = stride / 16.0
    return c


def pumpt(r, l, late: float = 0.15):
    """Freie Arme: ``r``/``l`` = (nach hinten, nach vorn, Ellbogen hinten, Ellbogen vorn, nach außen) in Grad – rechts geht mit dem linken Bein."""
    def fn(s, a):
        for key, sx, q, ph in (("rh", R, r, 0.0), ("lh", L, l, math.pi)):
            if q is None:
                continue
            u = 0.5 - 0.5 * math.cos(a + ph - late)                              # 0: hinten … 1: vorn (das rechte Bein setzt bei a = 0 vorn auf)
            sw = -q[0] + (q[0] + q[1]) * u
            h = arm(sx, sw, q[2] + (q[3] - q[2]) * u, q[4] * (1 - 0.6 * u))
            s[key] = np.array([h[0] - sx * 1.5 * u * (1 if q[1] > 25 else 0.5), h[1], h[2]])
    return fn


def grund() -> list[Clip]:
    """Alles mit leeren Händen: die Beine gelten für jede Waffe."""
    out = [ruht("steht", STEHT, 84)]
    out.append(lauf("schlendert", STEHT, 22, 24, 0.60, 1.8, 1.2, 2.5, 0.7, 6, arms=pumpt((20, 20, 12, 26, 5), (20, 20, 12, 26, 5))))
    out.append(lauf("laeuft", STEHT, 14, 48, 0.32, 3.4, 5.0, 8.0, 1.3, 9, hop=1.1, arms=pumpt((38, 34, 46, 78, 7), (38, 34, 46, 78, 7))))
    out.append(lauf("rennt", STEHT, 11.5, 52, 0.27, 5.0, 8.0, 17.0, 1.5, 12, hop=1.7, arms=pumpt((62, 46, 72, 104, 8), (62, 46, 72, 104, 8)), toe=42))
    out.append(lauf("weicht", STEHT, 14, 40, 0.42, 2.6, 2.0, 5.0, 1.0, 7, hop=0.4, back=True, arms=pumpt((24, 26, 40, 56, 9), (24, 26, 40, 56, 9))))
    for name, sx in (("links", 1.0), ("rechts", -1.0)):
        out.append(lauf(name, STEHT, 13, 40, 0.42, 2.6, 2.4, 6.0, 1.0, 6, hop=0.5, side=sx, arms=pumpt((14, 16, 40, 52, 14), (14, 16, 40, 52, 14))))
    # schleichen: tief in den Knien, vornübergebeugt, die Hände vor dem Leib
    duckt = STEHT.but(hip=(0, 3.0, 1.4), hipr=(20, 0, 0), chest=(12, 0, 0), rh=(-6.2, 9.8, -5.6), lh=(6.0, 9.4, -6.2), fr=(-2.6, 1.9, 14, 0, 0), fl=(2.6, -2.2, 6, 0, 0))
    out.append(ruht("duckt", duckt, 76, amp=0.8, weight=0.6))
    out.append(lauf("duckt_geht", duckt, 26, 25, 0.58, 2.6, 1.6, 0.0, 0.8, 7, width=2.1, arms=None, sink=0.2, roll=2.6))
    # in der Luft
    c = Clip("springt", STEHT)
    c.to(1.5, STEHT.but(hip=(0, 1.0, 0), hipr=(6, 0, 0), rh=arm(R, -24, 20, 8), lh=arm(L, -24, 20, 8)), "out")
    c.to(3.5, STEHT.but(hip=(0, -0.8, 0), hipr=(4, 0, 0), chest=(-5, 0, 0), rh=arm(R, 52, 46, 14), lh=arm(L, 46, 50, 14), free=1.0, legr=(-52, 2, 74), legl=(6, -2, 26)), "out")
    c.to(6, STEHT.but(hipr=(5, 0, 0), chest=(-2, 0, 0), rh=arm(R, 30, 40, 26), lh=arm(L, 26, 42, 26), free=1.0, legr=(-38, 4, 58), legl=(10, -4, 34)))
    out.append(c)

    def fallen(a):
        s = State.of(STEHT.but(hipr=(7, 0, 0), chest=(6, 0, 0), free=1.0, legr=(-22, 7, 40), legl=(6, -7, 34)))
        for key, sx, ph in (("rh", R, 0.0), ("lh", L, 1.9)):
            s[key] = np.array(arm(sx, 8 + 14 * math.sin(a + ph), 34, 58 + 12 * math.cos(a + ph)))
        plus(s, legr=(5 * math.sin(a), 0, 6 * math.cos(a)), legl=(-5 * math.sin(a), 0, -6 * math.cos(a)))
        return s
    out.append(schleife("faellt", 22, fallen))
    c = Clip("landet", STEHT.but(hip=(0, 0.6, 0), rh=arm(R, 10, 34, 40), lh=arm(L, 10, 34, 40)))
    c.to(2, STEHT.but(hip=(0, 3.4, 1.2), hipr=(20, 0, 0), chest=(12, 0, 0), rh=(-7.4, 11.4, -4.0), lh=(7.4, 11.0, -4.4), fr=(-2.6, 1.6, 12, 0, 0), fl=(2.6, -1.8, 8, 0, 0)), "out")
    c.to(8, STEHT)
    out.append(c)

    # klettern: Hand über Hand, das Knie geht hoch
    def klettert(a):
        s = State.of(STEHT.but(hipr=(3, 0, 0), chest=(2, 0, 0), free=1.0))
        for key, leg, sx, ph in (("rh", "legl", R, 0.0), ("lh", "legr", L, math.pi)):
            u = 0.5 + 0.5 * math.sin(a + ph)
            s[key] = np.array([sx * 4.6, 5.4 - 11.0 * u, -5.6 - 0.8 * math.sin(math.pi * u)])
            k = 0.5 + 0.5 * math.sin(a + ph - 0.2)
            s[leg] = np.array([-16 - 52 * k, -sx * 4.0, 34 + 52 * k])
        plus(s, chest=(0, 7 * math.sin(a), 4 * math.sin(a)), hipr=(0, 0, -3 * math.sin(a)))
        return s
    out.append(schleife("klettert", 20, klettert))

    # schwimmen (der Körper liegt, das dreht Minecraft): Kraul mit Beinschlag; dazu Wassertreten
    def krault(a):
        s = State.of(STEHT.but(free=1.0, chest=(-4, 0, 0)))
        for key, sx, ph in (("rh", R, 0.0), ("lh", L, math.pi)):
            w = a + ph
            u = 0.5 - 0.5 * math.cos(w)                                          # 1: vorn ausgestreckt
            s[key] = np.array([sx * (6.4 - 1.6 * u), 2.0 - 9.4 * math.cos(w + math.pi), 5.6 * math.sin(w)])
            s["relb" if sx < 0 else "lelb"] = np.array([sx * 0.9, 0.0, 0.8 * math.sin(w)])
        plus(s, chest=(0, 14 * math.cos(a), 0), hipr=(0, -6 * math.cos(a), 0))
        for leg, ph in (("legr", 0.0), ("legl", math.pi)):
            s[leg] = np.array([14 * math.sin(3 * a + ph), 0.0, 10 + 9 * math.sin(3 * a + ph - 0.9)])
        return s
    out.append(schleife("krault", 24, krault))

    def tritt(a):
        s = State.of(STEHT.but(hipr=(8, 0, 0), chest=(4, 0, 0), free=1.0))
        for key, sx in (("rh", R), ("lh", L)):
            s[key] = np.array(arm(sx, 34 + 12 * math.sin(2 * a), 24, 44 + 20 * math.cos(2 * a)))
        for leg, ph in (("legr", 0.0), ("legl", math.pi)):
            s[leg] = np.array([-30 + 24 * math.sin(a + ph), 0, 46 + 30 * math.cos(a + ph)])
        plus(s, hip=(0, 0.6 * math.sin(2 * a), 0))
        return s
    out.append(schleife("tritt", 30, tritt))
    return out


# =============================================================================================
# Hiebe
# =============================================================================================

def schnitt(c: Clip, ticks: float, koerper: Rig, n, grad: float, hand: list, ease: str = "strike", go: float = 0.0, step=(0.0, 0.7), air: float = 0.0,
            links: list | None = None, seite: str = "r", nach: float = 0.0) -> Clip:
    """
    Ein Hieb: Die Klinge dreht sich um die Achse ``n`` (Senkrechte auf der Schnittebene) um ``grad``, die Schneide voran; die Faust läuft weich durch die Orte
    ``hand``; der Körper geht derweil zu ``koerper``. ``links``: Orte der linken Faust; ``seite``: „l“ – die linke Waffe schneidet; ``nach``: so viel (0…1)
    hinkt die Klinge der Faust hinterher.
    """
    a = c.cur.copy()
    b = State.of(koerper)
    b["adv"], b["spin"] = a["adv"] + go, a["spin"].copy()
    for k in ("fr", "fl"):
        b[k][1] -= b["adv"][0]
    n = np.asarray(n, float) / np.linalg.norm(n)
    hk, qk = seite + "h", seite + "q"
    m0 = matrix(a[qk])
    up0 = -m0[:, 1]
    up0 = up0 - n * float(up0 @ n) * 0.0
    bahn = _bahn([a[hk]] + [np.asarray(p, float) for p in hand])
    bahn_l = _bahn([a["lh"]] + [np.asarray(p, float) for p in links]) if links else None
    e = EASE[ease]

    def fn(u):
        k = e(u)
        f = min(1.0, max(0.0, (u - step[0]) / max(1e-6, step[1] - step[0])))
        s = mixed(a, b, k, EASE["io"](f), c.lift)
        s[hk] = bahn(k)
        if bahn_l is not None:
            s["lh"] = bahn_l(k)
        kb = e(max(0.0, (u - nach * 0.35) / (1 - nach * 0.35)))
        up = rot(n, grad * kb) @ up0
        want = frame(up, np.cross(n, up))
        have = rot(n, grad * kb) @ m0
        s[qk] = qslerp(quat(have), quat(want), min(1.0, u * 4))
        s["air"] = np.array([4 * air * u * (1 - u)])
        return s
    return c._add(ticks, fn)


def _bahn(p: list):
    """Weiche Kurve durch diese Orte, gleichmäßig nach dem Weg."""
    p = np.array(p, float)
    d = np.concatenate([[0.0], np.cumsum(np.maximum(1e-3, np.linalg.norm(np.diff(p, axis=0), axis=1)))])
    return _spline(d / d[-1], p)


def beine(r: Rig, vor: str = "l", weit: float = 3.0, tief: float = 1.4, drehen: float = 0.0) -> Rig:
    """Ein Ausfallschritt: ``vor`` = welcher Fuß vorn steht, ``weit`` = wie weit die Füße auseinander sind, ``tief`` = wie tief die Hüfte geht."""
    f, b = -weit, weit * 0.95
    rz, lz = (f, b) if vor == "r" else (b, f)
    return r.but(hip=(r.hip[0], tief, r.hip[2]), fr=(-2.7, rz, 24 if vor == "l" else 4, 20 if vor == "l" and weit > 3.6 else 0, 0),
                 fl=(2.7, lz, 24 if vor == "r" else 4, 20 if vor == "r" and weit > 3.6 else 0, 0), hipr=(r.hipr[0], r.hipr[1] + drehen, r.hipr[2]))


#: Freie linke Hand: zur Deckung vor der Brust, nach hinten gestreckt
DECKT, HINTEN = (4.6, 7.6, -5.4), (8.8, 7.4, 4.6)


def einhand(art: str, wacht: Rig, ruhig: Rig, tempo: float = 1.0) -> list[Clip]:
    """Stehen und Laufen mit einer Waffe in der Rechten: im Lauf bleibt sie tief neben ihm, die Linke pumpt."""
    out = [ruht(f"{art}_steht", ruhig, 84), ruht(f"{art}_wacht", wacht, 52, amp=1.3, weight=0.7, weapon=1.0)]
    trag = STEHT.but(rh=arm(R, -6, 30, 13), rup=(-0.16, 0.50, -0.85), redge=(0, 0.86, 0.50))
    out.append(lauf(f"{art}_laeuft", trag, 14, 48, 0.32, 3.4, 5.0, 8.0, 1.3, 9, hop=1.1, arms=_mit_waffe((22, 12, 26, 44, 14), (38, 34, 46, 78, 7), 6)))
    renn = STEHT.but(rh=arm(R, -28, 24, 18), rup=(-0.30, 0.42, 0.86), redge=(0, 0.90, -0.44))
    out.append(lauf(f"{art}_rennt", renn, 11.5, 52, 0.27, 5.0, 8.0, 18.0, 1.5, 12, hop=1.7, arms=_mit_waffe((44, 4, 26, 40, 20), (62, 46, 72, 104, 8), 8), toe=42))
    return out


def _mit_waffe(r, l, wippt: float):
    """Rechts hält er die Waffe (sie schwingt nur wenig mit), links pumpt frei."""
    pump = pumpt(r, l)

    def fn(s, a):
        pump(s, a)
        turn(s, "rq", (1, 0, 0), -math.cos(a - 0.2) * wippt)
    return fn


def schwert() -> list[Clip]:
    W = beine(Rig(hipr=(5, 12, 0), chest=(3, 8, 0), rh=(-6.9, 7.4, -4.4), rup=(0.16, -0.60, -0.78), redge=(0, 0.79, -0.61), lh=DECKT), "l", 2.7, 1.2)
    S = STEHT.but(rh=arm(R, 2, 16, 6), rup=(-0.10, 0.42, -0.90), redge=(0, 0.90, 0.42), hipr=(0, 5, 0), fr=(-2.3, 1.2, 14, 0, 0))
    out = einhand("schwert", W, S)
    # 1: von rechts oben nach links unten
    c = Clip("schwert_1", W, lift=1.6)
    c.to(1.5, beine(W.but(hipr=(2, 26, 0), chest=(-3, 26, 0), rh=(-8.6, 1.8, 2.6), rup=(-0.42, -0.70, 0.58), redge=(-0.6, 0.0, -0.8), lh=(3.4, 6.2, -7.0)), "l", 2.9, 1.3), "out")
    schnitt(c, 3.4, beine(W.but(hipr=(9, -18, 0), chest=(9, -30, 0), lh=HINTEN), "l", 3.8, 2.0), (-0.42, -1, 0.10), 236, [(-7.4, 3.0, -5.4), (-1.0, 5.6, -8.6), (5.4, 8.4, -4.2)], go=2.2, nach=0.25)
    c.mark("hit", 3.0)
    c.to(2.2, beine(W.but(hipr=(8, -20, 0), chest=(8, -32, 0), rh=(6.2, 8.8, -2.6), rup=(0.76, 0.34, 0.55), redge=(0.5, 0.2, 0.84), lh=HINTEN), "l", 3.8, 1.9), "out")
    c.to(5.4, W)
    out.append(c)
    # 2: zurück, von links nach rechts, ein wenig aufwärts
    c = Clip("schwert_2", W, lift=1.6)
    c.to(1.5, beine(W.but(hipr=(8, -22, 0), chest=(6, -34, 0), rh=(5.8, 7.4, -3.2), rup=(0.80, 0.22, 0.56), redge=(-0.55, 0.0, 0.83), lh=(7.6, 8.0, -2.0)), "l", 3.2, 1.7), "out")
    schnitt(c, 3.4, beine(W.but(hipr=(3, 24, 0), chest=(-2, 34, 0), lh=(6.8, 7.0, -5.0)), "r", 3.4, 1.6), (0.26, 1, 0.0), 232, [(3.0, 6.2, -8.0), (-4.4, 4.4, -8.4), (-9.8, 3.4, -1.0)], go=3.2, nach=0.25)
    c.mark("hit", 3.0)
    c.to(2.2, beine(W.but(hipr=(3, 26, 0), chest=(-2, 36, 0), rh=(-9.6, 3.6, 1.2), rup=(-0.62, -0.30, 0.72), redge=(-0.6, 0.6, -0.4), lh=(6.4, 7.2, -5.2)), "r", 3.4, 1.5), "out")
    c.to(5.4, W)
    out.append(c)
    # 3: über den Kopf, gerade herunter
    c = Clip("schwert_3", W, lift=2.0)
    c.to(1.8, beine(W.but(hipr=(-6, 10, 0), chest=(-14, 10, 0), rh=(-5.0, -4.6, 1.4), rup=(-0.05, -0.62, 0.78), redge=(0, -0.78, -0.62), lh=(4.0, 1.0, -6.6)), "l", 2.4, 0.4), "out")
    schnitt(c, 3.2, beine(W.but(hipr=(20, -4, 0), chest=(20, -6, 0), lh=HINTEN), "l", 4.6, 3.0), (1, 0.06, 0), 186, [(-4.6, -3.6, -5.6), (-3.0, 3.4, -10.2), (-1.8, 10.0, -7.6)], go=4.0, nach=0.2)
    c.mark("hit", 3.6)
    c.shake(2.4, 0.5).to(5.6, W)
    out.append(c)
    # 4: der Stich
    c = Clip("schwert_4", W, lift=1.8)
    c.to(1.6, beine(W.but(hipr=(4, 30, 0), chest=(2, 26, 0), rh=(-8.0, 6.4, 3.4), rup=(0.10, -0.06, -0.99), redge=(0, 0.99, -0.06), lh=(3.0, 6.0, -8.0)), "l", 2.2, 1.0), "out")
    c.to(2.0, beine(W.but(hipr=(13, -20, 0), chest=(7, -24, 0), rh=(-1.6, 4.4, -11.4), rup=(0.02, -0.05, -1.0), redge=(0.2, 0.98, 0), lh=(9.0, 6.4, 5.0)), "l", 5.2, 3.0), "snap", go=5.0, step=(0, 0.75))
    c.mark("hit").hold(1.6)
    c.to(6.2, W)
    out.append(c)
    # 5: einmal um sich selbst
    c = Clip("schwert_5", W, lift=1.6)
    c.to(1.6, beine(W.but(hipr=(6, -20, 0), chest=(6, -34, 0), rh=(5.4, 6.6, -3.6), rup=(0.78, 0.0, 0.62), redge=(-0.6, 0.0, 0.8), lh=(7.4, 7.8, -1.0)), "l", 2.8, 1.9), "out")
    c.spin(5.4, -1.0, beine(W.but(hipr=(6, 14, 0), chest=(2, 16, 0), rh=(-8.6, 5.0, -4.8), rup=(-0.80, 0.02, -0.60), redge=(-0.6, 0.0, 0.8), lh=(9.6, 5.6, 2.0)), "r", 3.0, 2.2), "strike", go=3.0)
    c.mark("hit", 4.4)
    c.to(2.0, beine(W.but(hipr=(3, 26, 0), chest=(0, 34, 0), rh=(-9.8, 4.6, 0.6), rup=(-0.66, -0.10, 0.74), redge=(-0.7, 0.4, -0.5), lh=(6.8, 6.8, -4.6)), "r", 3.4, 1.8), "out")
    c.to(5.4, W)
    out.append(c)
    out += sprung("schwert", W, (-2.6, 9.6, -8.2)) + sturm("schwert", W)
    return out


def sprung(art: str, W: Rig, unten: tuple, beide: float | None = None) -> list[Clip]:
    """Aus dem Fall: weit über den Kopf geholt, mit dem ganzen Gewicht herunter. ``beide``: Abstand der linken Hand am Griff (zweihändig)."""
    zwei = dict(lhold=1.0, lgrip=beide) if beide is not None else {}
    c = Clip(f"{art}_sprung", W.but(**zwei))
    c.to(1.6, W.but(hip=(0, -0.4, 0), hipr=(-10, 4, 0), chest=(-20, 4, 0), rh=(-3.4, -6.0, 2.0), rup=(0, -0.44, 0.90), redge=(0, -0.90, -0.44), lh=(3.4, -4.6, 1.0), free=0.9, legr=(-30, 2, 64), legl=(16, -2, 44),
                    **zwei), "out")
    schnitt(c, 3.4, beine(W.but(hipr=(30, 0, 0), chest=(26, 0, 0), lh=(7.4, 10.0, -3.0), free=0.0, **zwei), "l", 4.6, 4.2), (1, 0, 0), 196, [(-3.2, -4.6, -5.6), (-2.6, 3.6, -10.6), unten], go=2.0, nach=0.2, step=(0.2, 0.9))
    c.mark("hit", 3.8)
    c.shake(3.4, 0.9).to(6.6, W)
    return [c]


def sturm(art: str, W: Rig) -> list[Clip]:
    """Aus vollem Lauf: tief am Gegner vorbei, die Klinge zieht quer durch."""
    c = Clip(f"{art}_sturm", W)
    c.to(1.4, beine(W.but(hipr=(18, 34, 0), chest=(8, 30, 0), rh=(-9.4, 7.0, 3.6), rup=(-0.70, 0.05, 0.71), redge=(-0.7, 0, -0.7), lh=(2.6, 6.4, -7.6)), "l", 4.4, 2.6), "out", go=4)
    schnitt(c, 3.6, beine(W.but(hipr=(22, -26, 0), chest=(8, -36, 0), lh=(9.6, 6.2, 4.4)), "r", 5.2, 3.4), (-0.10, -1, 0), 238, [(-8.4, 6.6, -5.6), (-0.6, 6.2, -9.6), (6.6, 6.0, -3.6)], go=9, nach=0.25)
    c.mark("hit", 3.0)
    c.to(3.0, beine(W.but(hipr=(12, -24, 0), chest=(6, -34, 0), rh=(7.0, 5.8, -1.4), rup=(0.78, -0.10, 0.62), redge=(0.6, 0.1, 0.8), lh=(9.0, 6.8, 3.6)), "r", 4.2, 2.4), "out", go=5)
    c.to(6.0, W)
    return [c]


def clips() -> list[Clip]:
    return grund() + schwert()
