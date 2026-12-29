"""
Was ein Zombie kann (seit 2.0): stehen und zucken, mit nachschleifendem Bein gehen, zuschlagen, beißen, taumeln – und die fünf Angriffe, die nur
Zombies haben (umwerfen, Galle spucken, den eigenen Arm werfen, Hände aus dem Boden, die Horde rufen), dazu kriechen und sechs Arten zu fallen.

Zeiten in Ticks. Marken sagen dem Server, wann etwas geschieht („hit“, „spit“, „rip“, „throw“, „ram“, „call“, „fall“).
"""
from __future__ import annotations

import math

import numpy as np

from .moves import RATE, Clip, State, breathe  # noqa: F401
from .rig import Rig

TAU = math.tau

#: Die Grundhaltung: vornübergebeugt, der Kopf hängt schief, die Arme nach vorn, der rechte Fuß nach außen gedreht
S = Rig(hip=(0.5, 0.9, 0.2), hipr=(6, 2, 2), chest=(15, 3, -3), look=(7, -5, 11), jaw=14, rh=(-4.6, 3.4, -11.6), lh=(5.0, 6.4, -11.2),
        relb=(-0.7, 0.8, 0.1), lelb=(0.7, 0.8, 0.1), fr=(-2.5, 1.6, 30, 0, 0), fl=(2.0, -1.0, 4, 0, 0))
#: Auf dem Bauch, ohne Beine: der Rumpf auf den Ellbogen, der Kopf im Nacken
C = Rig(hip=(0.0, 9.9, 8.6), hipr=(83, 0, 0), chest=(-20, 0, 0), look=(-6, 0, 6), jaw=20, rh=(-5.6, 22.8, -12.4), lh=(6.2, 22.8, -8.0), relb=(-1.0, -0.1, 0.5),
        lelb=(1.0, -0.1, 0.5), free=1.0, legr=(4, 5, 0), legl=(8, -4, 0))


def cycle(name: str, base: Rig, ticks: float, fn, stride: float = 0.0) -> Clip:
    """Eine Schleife: ``fn(p, s)`` verändert die Grundhaltung ``s`` zum Zeitpunkt ``p`` (0…1). ``stride``: Einheiten je Durchlauf."""
    c = Clip(name, base, loop=True)
    c.frames = []
    n = int(ticks * RATE * 4)
    for i in range(n + 1):
        s = State.of(base)
        fn(i / n, s)
        c.frames.append((ticks * i / n, s))
    c.t = float(ticks)
    c.cur = c.frames[-1][1].copy()
    c.lead = 0.0
    c.stride = stride / 16.0
    return c


def add(s: State, **kw) -> None:
    for k, v in kw.items():
        s[k] = s[k] + np.atleast_1d(np.asarray(v, dtype=float))


def jerk(t: float, at: float, period: float, length: float = 5.0) -> float:
    """Ein Ruck zur Zeit ``at``: schnell da, zittert aus."""
    d = (t - at) % period
    return math.exp(-d / (length * 0.32)) * math.sin(min(d * 1.9, 40)) * 1.35 if d < length * 2 else 0.0


def smooth(p: float) -> float:
    p = min(1.0, max(0.0, p))
    return p * p * (3 - 2 * p)


# =============================================================================================
# Stehen und gehen
# =============================================================================================

def stand(name: str, ticks: float, seed: int) -> Clip:
    rng = np.random.default_rng(seed)
    at = [ticks * x for x in ((0.18, 0.47, 0.80) if seed % 2 else (0.30, 0.58, 0.90))]
    side = 1 if seed % 2 else -1
    ph = rng.random(4) * TAU

    def fn(p, s):
        a, t = p * TAU, p * ticks
        w, v = math.sin(a), math.sin(2 * a + ph[0])
        add(s, hip=(w * 0.9, 0.25 * abs(w) + 0.12 * v, 0.25 * v), hipr=(1.2 * v, w * 2.0, w * 2.4), chest=(2.2 * math.sin(a + 0.8), -w * 3.0, -w * 3.2),
            look=(3.5 * math.sin(a + 1.9), 7 * math.sin(a + 2.4), 5 * math.sin(a + 1.2)), jaw=5 * math.sin(2 * a + 1),
            rh=(w * 0.5, 0.9 * math.sin(a + ph[1]), 0.5 * math.sin(2 * a + ph[2])), lh=(w * 0.5, 1.1 * math.sin(a + ph[3]), 0.4 * v))
        j = jerk(t, at[0], ticks)                                                  # der Kopf zuckt
        add(s, look=(j * 5, j * 20 * side, j * -13), jaw=abs(j) * 16)
        j = jerk(t, at[1], ticks, 6)                                               # ein Arm zuckt, die Schulter ruckt mit
        add(s, rh=(j * -1.2, j * -2.6, j * 1.2), chest=(0, j * 7, j * 4), look=(0, j * 4, j * 5))
        j = jerk(t, at[2], ticks, 6)                                               # der ganze Rumpf ruckt zusammen
        add(s, chest=(j * 8, j * -4, 0), lh=(j * 0.8, j * -1.6, j * 1.4), look=(j * -8, 0, j * 6), hip=(0, abs(j) * 0.5, 0))
    return cycle(name, S, ticks, fn)


def limp(name: str, ticks: float = 18, stride: float = 22) -> Clip:
    """Der linke Fuß tritt weit vor, der Leib wirft sich darüber, das rechte Bein schleift nach."""
    base = S.but(hip=(0, 1.2, 0), hipr=(8, 0, 0), chest=(15, 0, 0), look=(5, 0, 6))
    good, bad = 0.50, 0.44

    def fn(p, s):
        a = p * TAU
        # der gute Fuß: steht von 0 bis good, schwingt dann hoch und weit nach vorn
        if p < good:
            u = p / good
            z, h, pitch = -6.2 + stride * good * u, 0.0, (-14 * (1 - u / 0.14) if u < 0.14 else max(0.0, (u - 0.66) / 0.34) * 34)
        else:
            u = (p - good) / (1 - good)
            e = smooth(u)
            z, h, pitch = -6.2 + stride * good * (1 - e), math.sin(math.pi * u ** 0.9) * 2.9, 34 * (1 - u) ** 1.4 - 14 * u ** 3
        s["fl"] = np.array([2.1, z, 6, pitch, h])
        # das schlechte Bein: trägt kurz, bleibt weit zurück und wird dann über den Boden gezogen (die Fußspitze scharrt)
        q = (p - 0.48) % 1.0
        far = -0.6 + stride * bad
        if q < bad:
            u = q / bad
            z, h, pitch, yaw = -0.6 + stride * bad * u, 0.0, 26 * smooth((u - 0.4) / 0.6), 34
        else:
            u = (q - bad) / (1 - bad)
            e = u ** 0.8 * (1 - 0.35 * math.sin(math.pi * u) * 0.5)
            z, h, pitch, yaw = far + (-0.6 - far) * e, 0.15 * math.sin(math.pi * u), 26 + 14 * math.sin(math.pi * u) - 26 * u ** 3, 34 + 14 * math.sin(math.pi * u)
        s["fr"] = np.array([-2.7 - 0.6 * math.sin(math.pi * min(1.0, q / bad)), z, yaw, pitch, h])
        on_good, on_bad = math.cos(a - 1.45), math.cos(a - 1.45 - math.pi)
        drop = max(0.0, math.cos(a - 4.55)) ** 1.6                                 # er sackt auf das schlechte Bein
        lunge = max(0.0, math.cos(a - 0.15)) ** 2                                  # der Leib fällt auf den guten Fuß
        add(s, hip=(1.1 * on_good + 0.1, -0.5 * max(0, on_good) + 1.0 * drop + 0.5 * lunge, -0.9 * math.sin(a - 0.4)),
            hipr=(3.5 * lunge, 9 * math.cos(a), 2.5 * on_good - 6.5 * drop),
            chest=(6 * lunge - 3 * drop, -13 * math.cos(a - 0.35), -3.0 * on_good + 9 * drop),
            look=(7 * math.sin(a - 0.6), -5 * math.cos(a - 0.9), 8 * drop - 6 * lunge), jaw=8 * lunge,
            rh=(0.6 * on_bad, 1.5 * lunge + 1.1 * drop - 0.5, 1.4 * math.cos(a - 0.6)), lh=(0.5 * on_good, 1.2 * lunge + 1.4 * drop - 0.4, -1.5 * math.cos(a - 0.7)))
    return cycle(name, base, ticks, fn, stride)


def rush(name: str, ticks: float = 11, stride: float = 40) -> Clip:
    """Rennen (die Kinder): weit vorgebeugt, die Arme schlackern."""
    base = S.but(hip=(0, 1.1, 0), hipr=(14, 0, 0), chest=(16, 0, 0), look=(4, 0, 4), rh=(-4.6, 6.4, -11.4), lh=(4.8, 6.8, -11.2))

    def foot(p, x):
        p %= 1.0
        if p < 0.34:
            u = p / 0.34
            return np.array([x, -5.4 + 13.6 * u, 6, -8 * (1 - u) + 42 * max(0, u - 0.4) / 0.6, 0.0])
        u = (p - 0.34) / 0.66
        return np.array([x, 8.2 - 13.6 * smooth(u), 6, 62 * (1 - u) ** 1.2 - 8 * u ** 3, math.sin(math.pi * u ** 0.8) * 4.6])

    def fn(p, s):
        a = p * TAU
        s["fl"], s["fr"] = foot(p, 1.9), foot(p + 0.5, -1.9)
        up = math.cos(2 * a - 1.2)
        add(s, hip=(math.sin(a) * 0.4, -1.1 * max(0, -up) + 0.5 * max(0, up), 0), hipr=(0, 11 * math.cos(a), 0), chest=(2 * up, -17 * math.cos(a - 0.3), 0),
            look=(3 * up, 0, 5 * math.sin(a)), jaw=8, rh=(0, 1.4 * math.sin(2 * a), 2.0 * math.cos(a)), lh=(0, 1.4 * math.sin(2 * a + 1), -2.0 * math.cos(a)))
    return cycle(name, base, ticks, fn, stride)


def paddle(name: str, ticks: float, swim: bool) -> Clip:
    """Im Wasser: aufrecht treten – oder schwimmen (das Spiel legt den ganzen Körper dabei flach)."""
    base = Rig(hip=(0, 0, 0), hipr=(4, 0, 0), chest=(4, 0, 0), look=(-60 if swim else 2, 0, 5), jaw=18, rh=(-5, 2, -8), lh=(5, 2, -8), relb=(-0.9, 0.5, 0.2),
               lelb=(0.9, 0.5, 0.2), free=1.0)

    def fn(p, s):
        a = p * TAU
        if swim:                                                                  # Kraul: ein Arm greift über den Kopf, der andere zieht durch
            for key, x, o in (("rh", -1, 0.0), ("lh", 1, math.pi)):
                b = a + o
                s[key] = np.array([x * (5.4 + 1.6 * max(0, math.sin(b))), 1.0 - 8.2 * math.cos(b), -3.0 - 4.6 * math.sin(b)])
            add(s, chest=(0, 14 * math.cos(a), 0), hipr=(0, -6 * math.cos(a), 0))
            s["legr"], s["legl"] = np.array([14 * math.sin(3 * a), -2, 10 + 8 * math.sin(3 * a - 1)]), np.array([-14 * math.sin(3 * a), 2, 10 - 8 * math.sin(3 * a - 1)])
        else:
            add(s, hip=(0, 0.6 * math.sin(a), 0), chest=(4 * math.sin(a + 0.6), 3 * math.cos(a), 0), look=(5 * math.sin(a + 1.4), 6 * math.cos(a), 0),
                rh=(-0.8 * math.sin(a), 2.0 * math.sin(a + 0.5), 0), lh=(0.8 * math.sin(a), 2.0 * math.sin(a + 1.6), 0))
            s["legr"], s["legl"] = np.array([-8 + 18 * math.sin(a), -4, 24 + 14 * math.sin(a - 1)]), np.array([-8 - 18 * math.sin(a), 4, 24 - 14 * math.sin(a - 1)])
    return cycle(name, base, ticks, fn, 24.0)


def crawl(name: str = "kriecht", ticks: float = 26, stride: float = 19) -> Clip:
    """Ohne Beine: ein Arm greift vor, krallt sich fest und zieht den Leib nach."""
    hold = 0.56

    def hand(p, x):
        p %= 1.0
        d = stride * hold
        if p < hold:
            u = p / hold
            return np.array([x * 6.0, 23.0, -16.4 + d * u])
        u = (p - hold) / (1 - hold)
        return np.array([x * (6.0 + 2.2 * math.sin(math.pi * u)), 23.0 - 6.0 * math.sin(math.pi * u ** 0.85), -16.4 + d * (1 - smooth(u))])

    def fn(p, s):
        a = p * TAU
        s["rh"], s["lh"] = hand(p, -1), hand(p + 0.5, 1)
        pull = max(math.cos(a - 1.2), math.cos(a - 1.2 - math.pi)) ** 2
        add(s, hip=(1.2 * math.sin(a - 0.6), -0.2 * pull, -0.8 * math.cos(2 * a - 2.0)), hipr=(0, 0, 7 * math.sin(a - 0.6)), chest=(-5 * pull, 5 * math.sin(a), -13 * math.sin(a + 0.4)),
            look=(5 * math.cos(2 * a), 9 * math.sin(a + 0.3), 9 * math.sin(a)), jaw=9 * pull, legr=(5 * math.sin(a), 0, 0), legl=(-5 * math.sin(a), 0, 0))
    return cycle(name, C, ticks, fn, stride)


def crawl_idle(name: str = "kriecht_wartet", ticks: float = 70) -> Clip:
    def fn(p, s):
        a, t = p * TAU, p * ticks
        add(s, chest=(3 * math.sin(a), 4 * math.sin(a + 1), 0), look=(4 * math.sin(a + 0.8), 12 * math.sin(a + 2), 0), hipr=(0, 0, 2 * math.sin(a)), jaw=6 * math.sin(2 * a))
        j = jerk(t, 24, ticks)
        add(s, look=(j * 7, j * 16, j * -14), chest=(j * -5, j * 5, 0))
        j = jerk(t, 51, ticks)
        add(s, lh=(0, min(0.0, j * 2.0), j * -1.8), chest=(0, j * -6, j * 4))
    return cycle(name, C, ticks, fn)


# =============================================================================================
# Schlagen
# =============================================================================================

def swipe(name: str = "hieb") -> Clip:
    """Holt mit dem rechten Arm weit aus und reißt ihn schräg durch."""
    c = Clip(name, S)
    c.to(5, S.but(hip=(-0.6, 1.4, 1.2), hipr=(0, -16, -2), chest=(4, -30, 7), look=(8, 14, 16), jaw=26, rh=(-11.6, -1.2, 2.6), relb=(-0.9, 0.2, 0.7), lh=(3.4, 7.0, -10.4),
                  fr=(-2.8, 3.0, 34, 14, 0), fl=(2.2, -2.6, 2, 0, 0)), "out")
    c.hold(1)
    c.to(4, S.but(hip=(0.8, 1.5, -2.0), hipr=(10, 18, 4), chest=(20, 26, -6), look=(6, 2, -4), jaw=34, rh=(4.8, 9.2, -10.2), relb=(-0.8, 0.4, 0.4), lh=(8.6, 9.4, -5.0),
                  fr=(-2.6, 3.4, 34, 30, 0), fl=(2.2, -3.2, 2, 0, 0)), "strike").mark("hit", 8)
    c.hold(2).to(6, S)
    return c


def maul(name: str = "doppelhieb") -> Clip:
    """Beide Arme über den Kopf, dann nieder."""
    c = Clip(name, S)
    c.to(7, S.but(hip=(0, 0.4, 1.6), hipr=(-4, 0, 0), chest=(-14, 0, 0), look=(-16, 0, 8), jaw=36, rh=(-5.4, -10.2, -1.0), relb=(-1, 0.1, -0.3), lh=(5.6, -9.4, -1.6), lelb=(1, 0.1, -0.3),
                  fr=(-2.8, 3.0, 30, 0, 0), fl=(2.2, -2.2, 4, 0, 0)), "out")
    c.hold(2)
    c.to(4, S.but(hip=(0, 2.4, -2.0), hipr=(16, 0, 0), chest=(30, 0, 0), look=(14, 0, 4), jaw=20, rh=(-3.4, 13.6, -12.2), lh=(3.8, 14.2, -11.6), fr=(-2.8, 3.4, 30, 30, 0),
                  fl=(2.2, -3.8, 4, 0, 0)), "strike").mark("hit", 12)
    c.shake(3, 0.8).hold(2).to(8, S)
    return c


def bite(name: str = "biss") -> Clip:
    """Der Kopf schnellt vor und schnappt zu."""
    c = Clip(name, S)
    c.to(5, S.but(hip=(0, 0.8, 1.6), hipr=(0, 0, 0), chest=(-6, 0, 6), look=(-14, 0, 18), jaw=48, rh=(-8.0, 3.4, -6.4), lh=(8.2, 4.4, -6.0)), "out")
    c.to(3, S.but(hip=(0, 1.8, -3.0), hipr=(18, 0, 0), chest=(30, 0, -4), look=(-2, 0, -10), jaw=44, rh=(-5.2, 6.2, -11.8), lh=(5.4, 6.6, -11.4), fr=(-2.6, 3.0, 30, 34, 0),
                  fl=(2.1, -4.2, 4, 0, 0)), "strike")
    c.to(1, c._here().but(jaw=0)).mark("hit", 8)
    c.to(3, c._here().but(look=(10, 22, -16), chest=(26, 8, -4))).to(3, c._here().but(look=(6, -18, 12), chest=(26, -6, -2))).to(6, S)
    return c


def crawl_swipe(name: str = "kriecht_hieb") -> Clip:
    c = Clip(name, C)
    c.to(5, C.but(chest=(-34, -16, 6), look=(-10, 8, 10), jaw=40, rh=(-9.4, 11.0, -11.0), relb=(-1, 0.2, 0.4), lh=(6.4, 23.0, -11.0)), "out")
    c.to(3, C.but(chest=(-14, 18, -4), look=(2, -4, -4), jaw=46, rh=(1.4, 21.0, -18.6), lh=(7.0, 23.0, -9.0)), "strike").mark("hit", 7)
    c.hold(2).to(6, C)
    return c


# =============================================================================================
# Getroffen
# =============================================================================================

def stagger(name: str, front: bool = True) -> Clip:
    """Von vorn getroffen taumelt er zurück, von hinten stolpert er vor."""
    c = Clip(name, S)
    if front:
        c.to(3, S.but(hip=(0.6, 1.6, 3.4), hipr=(-16, 8, 3), chest=(-22, 10, 6), look=(-40, 10, 14), jaw=34, rh=(-9.4, -0.6, -5.2), relb=(-1, 0.4, 0.3), lh=(10.0, 1.6, -4.4),
                      lelb=(1, 0.4, 0.3), fr=(-3.4, 6.4, 40, 0, 0), fl=(2.6, -0.8, 6, -16, 0)), "out", step=(0.1, 1.0))
        c.to(6, S.but(hip=(-0.8, 3.0, 3.0), hipr=(4, -6, -5), chest=(6, -10, -4), look=(18, -10, -12), jaw=22, rh=(-9.6, 9.8, -4.6), lh=(9.2, 7.4, -5.0), fr=(-3.6, 5.4, 40, 0, 0),
                      fl=(3.0, 3.8, 16, 0, 0)))
        c.to(8, S)
    else:
        c.to(3, S.but(hip=(0.4, 1.4, -3.0), hipr=(26, -6, 0), chest=(22, -6, 4), look=(-16, -8, 10), jaw=30, rh=(-8.6, 6.0, -11.6), lh=(9.4, 7.4, -10.4), fr=(-2.8, 3.4, 30, 40, 0),
                      fl=(2.4, -6.2, 4, 0, 0)), "out", step=(0.1, 1.0))
        c.to(6, S.but(hip=(0.2, 3.0, -2.0), hipr=(16, 6, 3), chest=(30, 6, -4), look=(24, 6, -10), jaw=20, rh=(-6.6, 13.4, -10.6), lh=(6.8, 12.0, -11.0), fr=(-3.2, -2.0, 34, 0, 0),
                      fl=(2.6, -5.2, 6, 0, 0)))
        c.to(8, S)
    return c


def stagger_side(name: str) -> Clip:
    """Von seiner rechten Seite getroffen: Er knickt nach links weg."""
    c = Clip(name, S)
    c.to(3, S.but(hip=(2.6, 1.6, 0.4), hipr=(0, 10, 12), chest=(8, 16, 18), look=(0, 26, 26), jaw=32, rh=(-6.8, -0.4, -6.4), relb=(-1, 0.3, 0.2), lh=(11.0, 10.4, -2.6), lelb=(0.9, 0.5, 0.3),
                  fr=(-2.2, 1.0, 30, 10, 0), fl=(5.6, 0.4, 10, 0, 0)), "out", step=(0.1, 1.0))
    c.to(6, S.but(hip=(1.6, 2.8, 0.6), hipr=(10, -4, -3), chest=(20, -8, -8), look=(20, -14, -10), jaw=20, rh=(-7.4, 11.0, -7.4), lh=(9.0, 9.0, -6.4), fr=(-1.0, 2.4, 34, 0, 0),
                  fl=(5.2, -0.4, 10, 0, 0)))
    return c.to(8, S)


def arm_off(name: str = "arm_ab") -> Clip:
    """Der linke Arm fällt ab: Die Schulter reißt nach hinten, er sieht hin."""
    c = Clip(name, S)
    c.to(2, S.but(hip=(-1.0, 1.4, 0.8), chest=(2, -26, -8), look=(2, -40, -8), jaw=38, rh=(-7.0, 3.0, -8.4), lh=(9.0, 4.0, 2.0)), "out")
    c.to(5, S.but(hip=(-0.6, 1.8, 0.6), chest=(16, -14, 6), look=(24, 34, 10), jaw=26, rh=(-6.4, 7.6, -8.4), lh=(8.0, 9.0, -4.0)))
    return c.hold(3).to(6, S)


def legs_off(name: str = "beine_ab") -> Clip:
    """Die Beine brechen weg: Er fällt auf die Stümpfe, dann vornüber auf die Hände."""
    c = Clip(name, S)
    c.lead = 0.3
    c.to(2, S.but(hip=(0.6, 1.4, 0.6), hipr=(-4, 0, 6), chest=(0, 0, 6), look=(-12, 0, 14), jaw=36, rh=(-9.0, 0.6, -6.0), lh=(9.4, 2.0, -5.4), free=0.6, legr=(-6, 3, 0), legl=(6, -3, 0)), "out")
    c.to(5, S.but(hip=(0.2, 7.0, 1.6), hipr=(8, 0, -4), chest=(6, 0, 0), look=(6, 0, -6), jaw=40, rh=(-9.6, 8.0, -5.0), lh=(9.6, 9.0, -4.6), free=1.0, legr=(-18, 5, 0), legl=(10, -5, 0)), "in").mark("fall", 7)
    c.to(2, c._here().but(hip=(0.2, 6.6, 1.0), chest=(18, 0, 0), look=(22, 0, 0)))
    c.to(6, C.but(rh=(-6.4, 23.2, -14.0), lh=(6.8, 23.2, -13.0), chest=(-8, 0, 0), look=(14, 0, -4)), "in").mark("fall", 15)
    return c.shake(3, 0.6).to(6, C)


# =============================================================================================
# Was nur Zombies können
# =============================================================================================

def topple(name: str = "umwerfen") -> Clip:
    """Er bäumt sich auf und lässt sich mit dem ganzen Körper auf sein Ziel fallen."""
    c = Clip(name, S)
    up = S.but(hip=(0, 2.6, 2.4), hipr=(-10, 0, 0), chest=(-18, 0, 0), look=(-10, 0, 6), jaw=44, rh=(-9.6, -7.4, -1.4), relb=(-1, 0.2, 0.2), lh=(9.8, -6.8, -2.0), lelb=(1, 0.2, 0.2),
               fr=(-3.4, 3.4, 30, 0, 0), fl=(3.0, -1.6, 14, 0, 0))
    c.to(7, up, "out")
    c.hold(5, up.but(hip=(0, 3.0, 2.8), chest=(-22, 0, 0), rh=(-9.8, -8.0, -0.8), lh=(10.0, -7.4, -1.4)))
    # die Füße bleiben zurück, der Leib fällt wie ein Brett
    c.to(3, S.but(hip=(0, 0.4, -5.0), hipr=(34, 0, 0), chest=(4, 0, 0), look=(8, 0, 0), jaw=50, rh=(-7.4, -1.0, -20.0), relb=(-1, 0.2, 0), lh=(7.6, -0.6, -20.0), lelb=(1, 0.2, 0),
                  fr=(-2.8, 5.0, 20, 60, 1.0), fl=(2.6, 3.4, 10, 60, 1.4)), "in", go=8, step=(0.0, 1.0))
    flat = S.but(hip=(0, 10.0, -1.0), hipr=(87, 0, 0), chest=(-13, 0, 0), look=(66, 12, 0), jaw=30, rh=(-7.8, 23.2, -18.0), relb=(-1, -0.2, 0.2), lh=(8.0, 23.2, -17.0), lelb=(1, -0.2, 0.2),
                 fr=(-2.6, 11.0, 14, 86, 0), fl=(2.8, 10.4, 10, 86, 0))
    c.to(4, flat, "in", go=16, step=(0.0, 1.0)).mark("hit", 19)
    c.shake(4, 1.2, flat.but(hip=(0, 9.7, -1.0))).hold(12, flat.but(look=(50, -14, 0)))
    # auf die Hände, auf die Knie, auf die Füße
    c.to(8, S.but(hip=(0, 8.6, 1.0), hipr=(66, 0, 0), chest=(-10, 0, 4), look=(30, 0, 8), jaw=18, rh=(-6.6, 23.2, -14.0), relb=(-1, -0.2, 0.3), lh=(6.8, 23.2, -13.0), lelb=(1, -0.2, 0.3),
                  fr=(-2.6, 9.0, 12, 76, 0), fl=(2.6, 5.0, 8, 40, 0)))
    c.to(7, S.but(hip=(0, 6.0, 0.6), hipr=(38, 0, -4), chest=(14, 0, 4), look=(24, 0, 10), jaw=16, rh=(-6.2, 20.0, -11.0), lh=(6.0, 15.8, -10.4), fr=(-2.8, 7.4, 20, 50, 0), fl=(2.4, -2.8, 6, 0, 0)))
    return c.to(9, S)


def vomit(name: str = "galle") -> Clip:
    """Er würgt zweimal, wirft den Kopf zurück und speit."""
    hunch = S.but(hip=(0, 2.0, 0.8), hipr=(14, 0, 0), chest=(34, 0, 0), look=(50, 0, 4), jaw=8, rh=(-2.6, 11.2, -7.4), relb=(-1, 0.2, 0.2), lh=(2.8, 11.8, -7.0), lelb=(1, 0.2, 0.2),
                  fr=(-3.0, 1.8, 30, 0, 0), fl=(2.6, -1.6, 8, 0, 0))
    c = Clip(name, S)
    c.to(5, hunch)
    for _ in range(2):
        c.to(2, hunch.but(hip=(0, 1.4, 0.2), chest=(24, 0, 0), look=(30, 0, -4), jaw=22), "out").to(2.5, hunch.but(chest=(38, 0, 0), look=(54, 0, 6), jaw=6))
    c.to(4, S.but(hip=(0, 1.0, 2.6), hipr=(-6, 0, 0), chest=(-16, 0, 0), look=(-34, 0, 4), jaw=12, rh=(-8.4, 8.0, -3.4), relb=(-1, 0.3, 0.4), lh=(8.6, 8.4, -3.0), lelb=(1, 0.3, 0.4),
                  fr=(-3.2, 3.2, 30, 0, 0), fl=(2.6, -1.6, 8, 0, 0)), "out")
    spew = S.but(hip=(0, 1.9, -1.6), hipr=(14, 0, 0), chest=(26, 0, 0), look=(4, 0, 0), jaw=56, rh=(-9.0, 9.4, -2.6), relb=(-1, 0.2, 0.5), lh=(9.2, 9.8, -2.2), lelb=(1, 0.2, 0.5),
                 fr=(-3.2, 3.2, 30, 20, 0), fl=(2.6, -3.0, 8, 0, 0))
    c.to(2, spew, "strike")
    t = c.t
    c.mark("spit", t)

    def pour(u, a):
        s = a.copy()
        w = math.sin(u * 46) * (1 - u * 0.4)
        add(s, look=(w * 2.4 + 10 * u, 9 * math.sin(u * TAU), w * 2), chest=(w * 1.6 + 6 * u, 0, 0), hip=(0, 0.7 * u, 0), rh=(w * 0.3, 0, 0), lh=(-w * 0.3, 0, 0), jaw=w * 3)
        return s
    c.custom(12, pour)
    c.mark("stop", c.t)
    c.to(4, S.but(hip=(0, 2.0, 0.2), chest=(28, 0, 6), look=(38, 0, 12), jaw=30, rh=(-6.6, 11.0, -6.4), lh=(7.0, 11.0, -6.0)))
    return c.to(8, S)


def arm_throw(name: str = "armwurf") -> Clip:
    """Er packt den eigenen linken Arm, reißt ihn ab, holt aus und wirft."""
    c = Clip(name, S)
    grab = S.but(hip=(0.6, 1.6, 0.4), hipr=(4, 10, 2), chest=(16, 14, 4), look=(16, 34, 8), jaw=24, rh=(4.6, 5.2, -6.8), relb=(-0.6, 0.6, -0.6), lh=(9.0, 9.6, -7.0), lelb=(0.9, 0.4, 0.4))
    c.to(6, grab)
    for k in range(2):
        c.to(1.5, grab.but(hip=(-0.8, 1.8, 0.8), chest=(10, 2, -6), look=(6, 28, -4), jaw=36, rh=(1.6, 3.4, -8.2), lh=(8.0, 7.2, -8.6)), "snap").to(2.5, grab)
    c.to(2, S.but(hip=(-1.4, 1.6, 1.4), hipr=(2, -16, -4), chest=(4, -28, -8), look=(2, -6, -10), jaw=46, rh=(-7.6, 1.8, -8.4), relb=(-1, 0.3, 0.2), lh=(8.6, 9.0, -1.0),
                  fr=(-3.0, 3.4, 34, 0, 0), fl=(2.4, -1.6, 6, 0, 0)), "snap").mark("rip", 15)
    c.hold(4, c._here().but(look=(6, -26, -4), rh=(-8.8, 0.4, -6.0)))
    c.to(6, S.but(hip=(-0.6, 1.4, 2.6), hipr=(-4, -26, -3), chest=(-10, -34, 6), look=(2, 24, 6), jaw=30, rh=(-9.6, -7.4, 4.0), relb=(-1, 0.1, 0.2), lh=(7.4, 8.0, -7.0),
                  fr=(-3.2, 4.4, 40, 0, 0), fl=(2.6, -3.4, 4, 0, 0)))
    c.hold(3)
    c.to(4, S.but(hip=(0.8, 1.8, -2.6), hipr=(16, 22, 3), chest=(24, 26, -6), look=(4, 0, -4), jaw=40, rh=(1.6, 5.6, -13.4), relb=(-1, 0.2, 0.2), lh=(9.4, 8.4, 0.0), fr=(-2.8, 5.0, 36, 44, 0),
                  fl=(2.4, -4.6, 4, 0, 0)), "strike").mark("throw", 30)
    c.shown("held_arm", 15, 30)
    return c.hold(3).to(9, S)


def grave_hands(name: str = "erdhaende") -> Clip:
    """Er reckt die Arme, fällt auf die Knie und rammt beide Hände in den Boden."""
    c = Clip(name, S)
    c.to(7, S.but(hip=(0, 0.6, 1.4), hipr=(-4, 0, 0), chest=(-14, 0, 0), look=(-24, 0, 6), jaw=40, rh=(-5.6, -9.4, -2.4), relb=(-1, 0.1, -0.2), lh=(5.8, -9.0, -2.4), lelb=(1, 0.1, -0.2),
                  fr=(-2.8, 2.0, 26, 0, 0), fl=(2.4, -1.4, 6, 0, 0)), "out")
    c.hold(3)
    dig = S.but(hip=(0, 7.4, 0.8), hipr=(26, 0, 0), chest=(34, 0, 0), look=(34, 0, 0), jaw=26, rh=(-5.0, 25.4, -10.2), relb=(-1, 0.1, 0.3), lh=(5.2, 25.4, -10.0), lelb=(1, 0.1, 0.3),
                fr=(-3.0, 8.4, 10, 62, 0), fl=(3.0, 7.6, 8, 62, 0))
    c.to(4, dig, "in").mark("ram", 14)
    c.shake(3, 1.2, dig.but(hip=(0, 7.8, 0.6)))

    def quiver(u, a):
        s = a.copy()
        w, k = math.sin(u * 70), math.sin(u * TAU * 2)
        add(s, chest=(w * 1.4 + 3 * k, w * 1.8, 0), look=(w * 2.4 - 26 * smooth(u * 2.4), 6 * k, w * 3), rh=(0, 0.8 * k, w * 0.25), lh=(0, -0.8 * k, -w * 0.25), hip=(w * 0.12, 0.3 * k, 0), jaw=12 + w * 4)
        return s
    c.custom(26, quiver)
    c.mark("done", c.t)
    c.to(6, S.but(hip=(0, 6.2, 1.4), hipr=(18, 0, 0), chest=(14, 0, 0), look=(8, 0, 6), jaw=16, rh=(-6.0, 16.0, -9.4), lh=(6.2, 16.8, -9.0), fr=(-3.0, 8.0, 14, 58, 0), fl=(2.6, 2.0, 6, 24, 0)), "out")
    return c.to(10, S)


def call_horde(name: str = "horde") -> Clip:
    """Er krümmt sich, wirft den Kopf in den Nacken und stöhnt so laut, dass es alle hören."""
    c = Clip(name, S)
    c.to(9, S.but(hip=(0, 2.4, 0.6), hipr=(12, 0, 0), chest=(36, 0, 0), look=(46, 0, 6), jaw=4, rh=(-3.4, 13.0, -6.6), lh=(3.8, 13.4, -6.2), relb=(-1, 0.2, 0.4), lelb=(1, 0.2, 0.4),
                  fr=(-3.2, 1.6, 30, 0, 0), fl=(3.0, -1.0, 10, 0, 0)))
    c.hold(2)
    howl = S.but(hip=(0, 0.6, 1.2), hipr=(-8, 0, 0), chest=(-24, 0, 0), look=(-56, 0, 4), jaw=58, rh=(-11.4, 8.4, 1.8), relb=(-0.6, 0.4, 0.8), lh=(11.6, 8.8, 1.6), lelb=(0.6, 0.4, 0.8),
                 fr=(-3.4, 2.2, 30, 0, 0), fl=(3.2, -1.6, 12, 0, 0))
    c.to(4, howl, "out").mark("call", 13)

    def wail(u, a):
        s = a.copy()
        w = math.sin(u * 62) * (1 - 0.5 * u)
        add(s, look=(w * 2.0 + 8 * u, 16 * math.sin(u * TAU * 1.5), w * 3), chest=(w * 1.5 + 5 * u, 5 * math.sin(u * TAU * 1.5), 0), rh=(w * 0.4, w * 0.5, 0), lh=(-w * 0.4, w * 0.5, 0), jaw=w * 5 - 8 * u)
        return s
    c.custom(26, wail)
    return c.to(10, S)


# =============================================================================================
# Fallen
# =============================================================================================

def die_front(name: str = "tod_vorn") -> Clip:
    c = Clip(name, S)
    c.to(4, S.but(hip=(0, 1.4, 1.8), hipr=(-10, 6, 0), chest=(-14, 8, 4), look=(-26, 8, 10), jaw=34, rh=(-8.4, 3.4, -5.6), lh=(8.8, 5.0, -5.0)), "out")
    c.to(8, S.but(hip=(0.2, 10.0, -5.0), hipr=(88, 0, 2), chest=(-13, 0, 0), look=(86, 34, 0), jaw=30, rh=(-8.6, 23.4, -8.0), relb=(-1, -0.1, 0.4), lh=(7.4, 23.4, -18.6), lelb=(1, -0.1, 0.4),
                  fr=(-2.8, 6.6, 20, 86, 0), fl=(2.6, 6.0, 8, 86, 0)), "in").mark("fall", 12)
    return c.shake(4, 1.2).hold(12)


def die_back(name: str = "tod_hinten") -> Clip:
    c = Clip(name, S)
    c.to(4, S.but(hip=(0, 0.8, 3.4), hipr=(-22, 0, 0), chest=(-20, 0, 6), look=(-40, 0, 10), jaw=40, rh=(-9.4, -5.0, -4.0), relb=(-1, 0.3, 0.2), lh=(9.8, -3.4, -4.4), lelb=(1, 0.3, 0.2),
                  fr=(-3.0, 2.4, 30, 0, 0), fl=(2.6, -2.4, 8, -20, 0)), "out")
    c.to(8, S.but(hip=(0, 10.0, 7.0), hipr=(-87, 0, 0), chest=(4, 0, -4), look=(-80, 24, 0), jaw=36, rh=(-12.0, 22.4, 10.0), relb=(-0.6, 0.2, 0.8), lh=(11.4, 22.4, 20.0), lelb=(0.6, 0.2, 0.8),
                  free=1.0, legr=(-6, 8, 8), legl=(4, -8, 14)), "in").mark("fall", 12)
    c.to(2, c._here().but(hip=(0, 9.2, 7.0), legr=(-26, 8, 26), legl=(-18, -8, 30)), "out").to(3, c._here().but(hip=(0, 10.0, 7.0), legr=(-2, 9, 4), legl=(2, -9, 6)), "in")
    return c.hold(11)


def die_knees(name: str = "tod_knie") -> Clip:
    c = Clip(name, S)
    k = S.but(hip=(0, 7.4, 1.0), hipr=(4, 0, 0), chest=(14, 0, 4), look=(32, 0, 10), jaw=22, rh=(-7.4, 15.4, -4.0), relb=(-0.8, 0.4, 0.6), lh=(7.6, 15.8, -3.6), lelb=(0.8, 0.4, 0.6),
              fr=(-2.8, 8.4, 10, 62, 0), fl=(2.8, 7.8, 8, 62, 0))
    c.to(6, k, "in").mark("fall", 6)
    c.shake(3, 0.8).to(6, k.but(hip=(-0.8, 7.6, 0.8), hipr=(2, 8, -8), chest=(8, 6, -10), look=(16, 10, -24)))
    c.to(6, k.but(hip=(-5.0, 7.9, 0.4), hipr=(16, 20, -86), chest=(8, 0, -2), look=(18, 24, -88), jaw=26, rh=(-13.0, 23.0, -8.6), relb=(-0.2, 0.2, -1.0), lh=(-10.0, 22.4, -9.6), lelb=(0.2, 0.2, -1.0), free=1.0,
                  legr=(-36, 4, 70), legl=(-22, -2, 58)), "in").mark("fall", 21)
    return c.shake(3, 0.8).hold(10)


def die_spin(name: str = "tod_dreh") -> Clip:
    c = Clip(name, S)
    c.spin(9, 0.5, S.but(hip=(0, 2.6, 0.6), hipr=(2, 0, 10), chest=(4, 0, 12), look=(-10, 20, 24), jaw=36, rh=(-10.8, 2.4, -2.6), relb=(-1, 0.3, 0.3), lh=(10.6, 5.4, -3.0), lelb=(1, 0.3, 0.3)), "out", dance=1.6)
    c.to(7, S.but(hip=(1.2, 10.0, -3.4), hipr=(86, 14, 8), chest=(-13, 0, 6), look=(84, -40, 8), jaw=30, rh=(-10.4, 23.4, -16.0), relb=(-1, -0.1, 0.3), lh=(9.4, 23.4, -5.6), lelb=(1, -0.1, 0.3),
                  fr=(-3.6, 7.2, 30, 86, 0), fl=(3.2, 6.4, 16, 86, 0)), "in").mark("fall", 16)
    return c.shake(4, 1.0).hold(12)


def die_head(name: str = "tod_kopf") -> Clip:
    """Der Kopf fällt ab; der Leib tastet noch einen Augenblick umher."""
    c = Clip(name, S)
    c.to(3, S.but(hip=(0, 1.2, 1.4), chest=(-10, 0, 6), look=(-30, 0, 20), rh=(-8.6, 1.4, -5.6), lh=(8.8, 2.4, -5.2)), "out").mark("head", 2)
    c.to(5, S.but(hip=(0.8, 1.6, 0.4), chest=(8, 16, 4), rh=(-3.0, -1.6, -6.0), relb=(-1, 0.3, 0), lh=(3.4, -0.6, -6.4), lelb=(1, 0.3, 0)))
    c.to(5, S.but(hip=(-0.8, 1.8, 0.2), chest=(10, -18, -4), rh=(-8.0, 1.0, -9.0), lh=(6.6, 5.0, -10.0)))
    c.to(5, S.but(hip=(0, 7.4, 0.8), hipr=(6, 0, 0), chest=(10, 0, 0), rh=(-7.0, 14.0, -5.0), lh=(7.2, 14.4, -4.6), fr=(-2.8, 8.4, 10, 62, 0), fl=(2.8, 7.8, 8, 62, 0)), "in").mark("fall", 18)
    c.hold(3)
    c.to(6, S.but(hip=(0.2, 10.0, -4.0), hipr=(87, 0, -3), chest=(-2, 0, 0), look=(84, 0, 0), rh=(-9.6, 23.4, -11.0), relb=(-1, -0.1, 0.4), lh=(9.0, 23.4, -15.0), lelb=(1, -0.1, 0.4),
                  fr=(-2.8, 7.4, 20, 86, 0), fl=(2.6, 6.8, 8, 86, 0)), "in").mark("fall", 27)
    return c.shake(4, 1.0).hold(9)


def die_crawl(name: str = "tod_kriecht") -> Clip:
    c = Clip(name, C)
    c.to(5, C.but(chest=(-40, 8, 0), look=(-30, 6, 12), jaw=42, rh=(-6.0, 9.6, -15.6), relb=(-1, 0.3, 0.2)), "out")
    c.hold(3, c._here().but(rh=(-5.4, 9.0, -16.8)))
    c.to(5, C.but(hip=(0, 10.0, 8.6), hipr=(88, 0, 0), chest=(-13, 0, 0), look=(86, 36, 0), jaw=26, rh=(-6.0, 23.4, -17.6), relb=(-1, -0.1, 0.4), lh=(8.6, 23.4, -4.0), lelb=(1, -0.1, 0.4)), "in").mark("fall", 13)
    return c.shake(3, 0.8).hold(12)


# =============================================================================================
# Sonstiges
# =============================================================================================

def ride(name: str = "reitet", ticks: float = 60) -> Clip:
    base = Rig(hip=(0, 0, 0), hipr=(-4, 0, 0), chest=(18, 0, 0), look=(4, 0, 8), jaw=16, rh=(-4.6, 5.0, -10.0), lh=(5.0, 6.6, -9.6), relb=(-0.7, 0.8, 0.1), lelb=(0.7, 0.8, 0.1), free=1.0,
               legr=(-74, 14, 46), legl=(-74, -14, 46))

    def fn(p, s):
        a = p * TAU
        add(s, chest=(3 * math.sin(a), 4 * math.sin(a + 1), 0), look=(4 * math.sin(a + 1), 8 * math.sin(a + 2), 0), rh=(0, 0.8 * math.sin(a), 0), lh=(0, 0.8 * math.sin(a + 1), 0))
        j = jerk(p * ticks, 30, ticks)
        add(s, look=(j * 5, j * 18, j * -12))
    return cycle(name, base, ticks, fn)


def trident(name: str = "dreizack", ticks: float = 50) -> Clip:
    """Eine Wasserleiche hält den Dreizack zum Wurf."""
    base = S.but(hipr=(0, -12, 0), chest=(4, -20, 0), look=(2, 0, 6), rh=(-8.4, -5.6, 2.6), relb=(-1, 0.1, 0.1), lh=(5.2, 5.4, -10.0))

    def fn(p, s):
        a = p * TAU
        add(s, rh=(0, 0.5 * math.sin(a), 0.6 * math.sin(a)), chest=(2 * math.sin(a), 0, 0), look=(0, 0, 3 * math.sin(a)))
    return cycle(name, base, ticks, fn)


def trident_throw(name: str = "dreizack_wurf") -> Clip:
    base = S.but(hipr=(0, -12, 0), chest=(4, -20, 0), look=(2, 0, 6), rh=(-8.4, -5.6, 2.6), relb=(-1, 0.1, 0.1), lh=(5.2, 5.4, -10.0))
    c = Clip(name, base)
    c.to(3, S.but(hip=(0.6, 1.6, -1.8), hipr=(12, 16, 0), chest=(22, 22, -4), look=(4, 0, 0), jaw=30, rh=(-0.6, 4.4, -13.0), relb=(-1, 0.2, 0.2), lh=(8.6, 8.4, -3.0)), "strike").mark("throw", 2)
    return c.hold(3).to(8, S)


# =============================================================================================
# Spiegeln
# =============================================================================================

def mirrored(c: Clip, name: str) -> Clip:
    """Dieselbe Bewegung, rechts und links vertauscht."""
    m = Clip(name, S, loop=c.loop)
    m.t, m.smooth, m.lead, m.lift = c.t, c.smooth, c.lead, c.lift
    m.marks = {k: list(v) for k, v in c.marks.items()}
    if hasattr(c, "stride"):
        m.stride = c.stride
    swap = {"rh": "lh", "lh": "rh", "relb": "lelb", "lelb": "relb", "fr": "fl", "fl": "fr", "legr": "legl", "legl": "legr"}
    flip = {"rh": (-1, 1, 1), "lh": (-1, 1, 1), "relb": (-1, 1, 1), "lelb": (-1, 1, 1), "fr": (-1, 1, 1, 1, 1), "fl": (-1, 1, 1, 1, 1), "legr": (1, -1, 1), "legl": (1, -1, 1),
            "hip": (-1, 1, 1), "hipr": (1, -1, -1), "chest": (1, -1, -1), "belly": (1, -1, -1), "look": (1, -1, -1), "spin": (-1,)}
    m.frames = []
    for t, s in c.frames:
        o = State()
        for k, v in s.items():
            o[swap.get(k, k)] = v * np.array(flip[k]) if k in flip else v.copy()
        m.frames.append((t, o))
    m.cur = m.frames[-1][1].copy()
    return m


def clips() -> list[Clip]:
    """Alle, in fester Reihenfolge (die Nummer geht übers Netz)."""
    out = [stand("steht", 96, 1), stand("steht2", 110, 2), limp("geht"), rush("rennt"), paddle("wasser", 44, False), paddle("schwimmt", 30, True), crawl(), crawl_idle(), ride(), trident()]
    out.insert(3, mirrored(out[2], "geht_l"))
    one = [swipe(), maul(), bite(), crawl_swipe(), stagger("taumelt_vorn"), stagger("taumelt_hinten", False), stagger_side("taumelt_rechts"), arm_off("arm_ab_l"), legs_off(), topple(), vomit(),
           arm_throw(), grave_hands(), call_horde(), die_front(), die_back(), die_knees(), die_spin(), die_head(), die_crawl(), trident_throw()]
    names = {c.name: c for c in one}
    out += one
    out += [mirrored(names["hieb"], "hieb_l"), mirrored(names["kriecht_hieb"], "kriecht_hieb_l"), mirrored(names["taumelt_rechts"], "taumelt_links"), mirrored(names["arm_ab_l"], "arm_ab_r")]
    return out
