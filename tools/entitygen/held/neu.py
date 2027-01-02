"""
Bewegungen der neuen Waffen von 2.0: die Parade des Rapiers, der Wirbel des Kampfstabs, das Blasrohr und die Donnerbüchse (zielen, schießen, laden).
Was ``_ich`` heißt, gilt aus der eigenen Sicht (das Auge sitzt dafür tiefer und hinter dem Leib, siehe mehr.ich).
"""
from __future__ import annotations

import math

import numpy as np

from .clips import L, R, STEHT, arm, beine, ruht, schleife, schnitt, turn, plus, zweihand, _bahn  # noqa: F401
from .moves import Clip, State
from .rig import Rig


def parade() -> list[Clip]:
    W = beine(Rig(hipr=(4, 30, 0), chest=(2, 18, 0), rh=(-4.8, 5.6, -8.0), rup=(0.06, -0.34, -0.94), redge=(0, 0.94, -0.34), relb=(-0.8, 0.7, 0.2), lh=(6.2, 4.6, 2.6), lelb=(0.8, 0.4, 0.8)), "r", 3.2, 1.8)
    c = Clip("rapier_parade", W, lift=0.8)
    # der Korb fährt hoch, die Klinge fegt quer vor dem Leib nach außen
    c.to(1.0, W.but(hip=(0, 0.5, 0.6), hipr=(0, 22, 0), chest=(-6, 14, 0), rh=(-3.0, 3.4, -8.4), rup=(0.62, -0.72, -0.31), redge=(0.76, 0.65, 0.0)), "snap").mark("hit")
    c.to(1.6, W.but(hip=(0, 0.6, 0.8), hipr=(-2, 30, 0), chest=(-8, 24, 0), rh=(-5.2, 2.6, -7.6), rup=(0.30, -0.92, -0.25), redge=(0.94, 0.33, 0.0)), "out").hold(6.0).to(4.0, W)
    i = Rig(rh=(-5.6, 6.4, -6.2), rup=(0.20, -0.62, -0.76), redge=(0.05, 0.76, -0.64), lh=(7.6, 13.4, 0.6))
    d = Clip("rapier_parade_ich", i)
    d.to(1.0, i.but(rh=(-3.2, 5.4, -7.0), rup=(0.78, -0.58, -0.24), redge=(0.6, 0.8, 0)), "snap").to(1.6, i.but(rh=(-5.6, 4.8, -6.4), rup=(0.46, -0.86, -0.22), redge=(0.88, 0.48, 0)), "out").hold(6.0).to(4.0, i)
    return [c, d]


def wirbel() -> list[Clip]:
    """Der Stab kreist vor dem Leib, die Hände geben ihn einander weiter."""
    W = beine(STEHT.but(hip=(0, 1.0, 0), hipr=(7, 6, 0), chest=(4, 0, 0), relb=(-0.8, 0.5, 0.3), lelb=(0.8, 0.5, 0.3)), "l", 3.4, 2.0)

    def rad(ort, breit, ich=False):
        def fn(a):
            s = State.of(W.but(rh=ort, rup=(0, -1, 0), redge=(-1, 0, 0)))
            turn(s, "rq", (0.10, 0.0, -1.0), math.degrees(a))
            # die Rechte greift mit, die Linke kommt auf der anderen Seite des Rades dazu
            s["rh"] = np.array([ort[0] + breit * math.sin(a), ort[1] - breit * 0.7 * math.cos(a), ort[2]])
            s["lh"] = np.array([ort[0] + 1.6 - breit * 1.5 * math.sin(a), ort[1] + breit * 1.1 * math.cos(a), ort[2] + 0.4])
            if not ich:
                plus(s, hipr=(0, 5 * math.sin(a), 0), chest=(1.5 * math.cos(a), -8 * math.sin(a), 3 * math.sin(a)))
            return s
        return fn
    return [schleife("stab_wirbel", 7, rad((-1.6, 5.4, -8.2), 1.5)), schleife("stab_wirbel_ich", 7, rad((-0.6, 7.0, -9.0), 1.2, True))]


def rohr() -> list[Clip]:
    beide = dict(lhold=1.0, lgrip=3.6)
    S = STEHT.but(hipr=(0, 4, 0), rh=(-5.4, 6.8, -4.8), rup=(-0.14, -0.66, 0.74), redge=(0, -0.75, -0.66), relb=(-0.9, 0.6, 0.3), fr=(-2.4, 1.1, 14, 0, 0))
    W = beine(Rig(hipr=(5, 14, 0), chest=(4, 8, 0), rh=(-4.8, 7.6, -4.6), rup=(0.34, -0.42, -0.84), redge=(0, 0.89, -0.45), relb=(-0.9, 0.4, 0.4), **beide), "l", 2.8, 1.5)
    out = zweihand("rohr", W, S, 3.6)
    # zuschlagen wie mit einem Knüppel
    c = Clip("rohr_1", W, lift=1.4)
    c.to(1.3, W.but(hipr=(-1, 24, 0), chest=(-6, 20, 0), rh=(-7.0, -0.6, 0.6), rup=(-0.30, -0.74, 0.60), redge=(0, -0.6, -0.8), lhold=0.0, lh=(4.6, 5.0, -6.4)), "out")
    schnitt(c, 2.8, beine(W.but(hipr=(12, -14, 0), chest=(10, -18, 0), lhold=0.0, lh=(7.2, 8.4, -1.0)), "l", 3.4, 1.8), (0.8, -0.6, 0), 168, [(-5.0, 1.0, -6.2), (-2.4, 5.4, -9.0), (0.4, 8.6, -6.4)], go=2)
    c.mark("hit", 2.8).to(5.4, W)
    out.append(c)
    # am Mund: das Mundstück sitzt 3,9 hinter der Hand, der Mund bei (0, −1,5, −4)
    Z = beine(STEHT.but(hipr=(0, 26, 0), chest=(-2, 18, 0), rh=(-0.3, -1.2, -8.2), rup=(0.0, -0.03, -1.0), redge=(0, 1, -0.03), relb=(-1.0, 0.7, 0.1), lelb=(0.9, 0.8, 0.0), **beide), "l", 2.8, 1.5)
    out.append(ruht("rohr_zielt", Z, 60, amp=0.5, weight=0.3, weapon=0.1))
    c = Clip("rohr_los", Z)
    c.to(0.8, Z.but(chest=(-7, 18, 0), rh=(-0.3, -1.3, -8.0)), "out").to(0.8, Z.but(hipr=(3, 24, 0), chest=(6, 16, 0), rh=(-0.3, -0.7, -8.8), rup=(0, 0.03, -1.0)), "snap").mark("hit").hold(1.2).to(5.0, W)
    out.append(c)
    # eigene Sicht: in der Mitte unten, die Mündung knapp unter dem Ziel
    weg = dict(lh=(7.6, 13.4, 0.6))
    out.append(ruht("rohr_ich", Rig(rh=(-7.8, 7.4, -4.8), rup=(0.10, -0.86, -0.50), redge=(0.04, 0.50, -0.86), **weg), 64, amp=0.8, weight=0.25, weapon=0.5))
    I = Rig(rh=(0.4, 4.2, -5.0), rup=(0.0, -0.085, -0.996), redge=(0, 0.996, -0.085), lhold=1.0, lgrip=4.4)
    out.append(ruht("rohr_zielt_ich", I, 60, amp=0.35, weight=0.15, weapon=0.08))
    c = Clip("rohr_los_ich", I)
    c.to(0.8, I.but(rh=(0.4, 4.4, -4.2)), "out").to(0.7, I.but(rh=(0.4, 3.9, -6.2)), "snap").mark("hit").to(4.0, I)
    out.append(c)
    return out


def buechse() -> list[Clip]:
    """Die Donnerbüchse: quer vor der Brust getragen, an der Schulter gezielt; geladen wird im Stehen, mit Pulver, Schrot und zwei Stößen des Ladestocks."""
    def halt(g=4.6):
        return dict(lhold=1.0, lgrip=g)
    S = STEHT.but(hipr=(0, 4, 0), rh=(-5.0, 10.2, -4.2), rup=(0.78, -0.55, -0.30), redge=(0.57, 0.82, 0.0), relb=(-1.0, 0.3, 0.5), lelb=(0.9, 0.7, 0.2), fr=(-2.4, 1.0, 14, 0, 0), **halt(6.4))
    W = beine(Rig(hipr=(4, 20, 0), chest=(4, 10, 0), rh=(-5.2, 7.4, -3.6), rup=(0.22, -0.16, -0.96), redge=(0.1, 0.98, -0.16), relb=(-0.9, 0.3, 0.7), lelb=(0.7, 0.9, 0.1), **halt()), "l", 2.8, 1.5)
    out = [ruht("buechse_steht", S, 88, amp=1.0, weapon=0.3), ruht("buechse_wacht", W, 58, amp=1.2, weight=0.7, weapon=0.4)]

    def trag(w):
        def fn(s, a):
            # beide Hände an der Büchse: Sie wippt im Takt und schwingt mit den Schultern
            plus(s, rh=(0.7 * math.cos(a - 0.2), 0.5 * math.cos(2 * a - 0.6), 0.5 * math.sin(a)))
            turn(s, "rq", (0, 0, 1), w * math.cos(a - 0.3))
        return fn
    from .clips import lauf
    out.append(lauf("buechse_laeuft", S.but(hip=(0, 0, 0)), 14, 48, 0.32, 3.4, 5.0, 7.0, 1.3, 7, hop=1.0, arms=trag(4)))
    out.append(lauf("buechse_rennt", S.but(hip=(0, 0, 0)), 11.5, 52, 0.27, 5.0, 8.0, 15.0, 1.5, 9, hop=1.5, arms=trag(7), toe=42))
    # der Kolben: von rechts nach vorn gestoßen
    c = Clip("buechse_1", W, lift=1.6)
    c.to(1.3, beine(W.but(hipr=(2, 34, 0), chest=(-2, 26, 0), rh=(-6.4, 6.0, 0.4), rup=(0.44, -0.84, -0.30), redge=(0.0, 0.34, -0.94)), "l", 2.8, 1.4), "out")
    c.to(1.8, beine(W.but(hipr=(12, -20, 0), chest=(8, -26, 0), rh=(-2.0, 5.6, -8.6), rup=(0.34, -0.55, 0.76), redge=(-0.5, 0.5, -0.7), **halt(5.6)), "l", 4.4, 2.6), "snap", go=3).mark("hit").hold(1.4).to(5.6, W)
    out.append(c)
    # im Anschlag: Der Kolben liegt an der Schulter, die Wange am Schaft
    Z = beine(STEHT.but(hipr=(3, 30, 0), chest=(5, 16, 0), rh=(-2.8, 3.4, -7.0), rup=(0.03, -0.02, -1.0), redge=(0.0, 1.0, -0.02), relb=(-1.0, 0.5, 0.3), lelb=(0.6, 1.0, 0.1), **halt(4.2)), "l", 3.0, 1.8)
    out.append(ruht("buechse_zielt", Z, 64, amp=0.7, weight=0.4, weapon=0.15))
    c = Clip("buechse_los", Z)
    c.to(0.9, beine(Z.but(hip=(0, 0.2, 1.6), hipr=(-6, 34, 0), chest=(-16, 22, 0), rh=(-3.6, 2.0, -3.4), rup=(0.06, -0.46, -0.88), redge=(0, 0.88, -0.46)), "l", 3.0, 1.6), "snap").mark("hit").hold(1.0)
    c.to(3.4, Z.but(hipr=(1, 30, 0), chest=(-4, 18, 0), rh=(-3.0, 3.4, -5.2), rup=(0.04, -0.20, -0.98), redge=(0, 0.98, -0.20)), "io").to(5.0, W)
    out.append(c)

    # laden (25 Teile, im Spiel auf die Ladezeit gestreckt)
    def laden(name: str, H: Rig, Q: Rig, tasche: tuple, ende: Rig) -> Clip:
        an = lambda g: H.but(lhold=1.0, lgrip=g)  # noqa: E731
        c = Clip(name, Q)
        c.to(3.0, H.but(lhold=0.0, lh=tasche), "io").hold(1.0)
        c.to(2.6, an(18.6), "io").hold(1.6)                                      # Pulver und Schrot in die Mündung
        c.to(1.8, an(9.0), "io").to(1.4, an(17.4), "out")                       # den Ladestock heraus
        for _ in range(2):
            c.to(1.3, an(9.4), "strike").to(1.4, an(17.0), "io")                 # zwei Stöße
        c.to(1.2, an(9.0), "strike").to(1.8, an(6.0), "io")
        c.to(25.0 - c.t, ende, "io")
        return c
    H = STEHT.but(hip=(0, 0.6, 0.2), hipr=(8, 6, 0), chest=(8, 2, 0), look=(6, 0, 0), rh=(-5.0, 12.2, -3.0), rup=(0.46, -0.82, -0.34), redge=(0.80, 0.57, 0.0), relb=(-1.0, 0.1, 0.6), lelb=(1.0, 0.5, 0.0), fr=(-2.5, 1.4, 16, 0, 0),
                  fl=(2.5, -1.6, 6, 0, 0))
    out.append(laden("buechse_laedt", H, S, (6.4, 12.6, -1.0), Z.but(rh=(-3.2, 5.0, -6.0))))
    # eigene Sicht
    zwei = halt(5.4)
    Q = Rig(rh=(-6.4, 7.4, -4.6), rup=(0.30, -0.66, -0.69), redge=(0.55, 0.70, -0.43), **zwei)
    out.append(ruht("buechse_ich", Q, 64, amp=0.8, weight=0.25, weapon=0.4))
    I = Rig(rh=(-3.6, 4.6, -5.6), rup=(0.09, -0.06, -0.994), redge=(0, 0.998, -0.06), **zwei)
    out.append(ruht("buechse_zielt_ich", I, 60, amp=0.4, weight=0.2, weapon=0.1))
    c = Clip("buechse_los_ich", I)
    c.to(0.8, I.but(rh=(-3.9, 3.8, -2.6), rup=(0.06, -0.44, -0.90), redge=(0, 0.90, -0.44)), "snap").mark("hit").hold(0.6).to(4.0, I.but(rh=(-3.8, 5.2, -4.4), rup=(0.09, -0.16, -0.98), redge=(0, 0.98, -0.16)), "io").to(4.0, Q)
    out.append(c)
    HI = Rig(rh=(-5.2, 10.8, -4.0), rup=(0.40, -0.70, -0.59), redge=(0.72, 0.66, -0.2), lh=(8.0, 13.0, 0.0))
    out.append(laden("buechse_laedt_ich", HI, Q, (8.0, 14.0, 0.0), I))
    return out


def neu() -> list[Clip]:
    return parade() + wirbel() + rohr() + buechse()
