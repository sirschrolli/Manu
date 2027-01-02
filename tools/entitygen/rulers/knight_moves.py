"""
Wie der Ritter kämpft: gerade, sauber, hinter dem Schild hervor – Hau, Stich, Stoß, wie aus dem Fechtbuch. In der zweiten Phase wirft er
den Schild fort und führt das Langschwert mit beiden Händen, die linke am Knauf oder an der Klinge.
"""
from __future__ import annotations

from .common_moves import common
from .harald_moves import BACKHAND, DOWN, HEW, MOW2, REAP2, SLASH2, SMASH2
from .moves import Clip, breathe, gait
from .rig import Rig

HOLD = -4.0

#: Schwert rechts, Schild links voran
S = Rig(hip=(0, 0.7, 0.2), hipr=(2, 16, 0), belly=(1, 4, 0), chest=(2, 9, 0), look=(2, 0, 0),
        rh=(-10.0, 6.8, -4.4), rup=(-0.24, -0.90, -0.36), redge=(0.30, 0.26, -0.92), relb=(-0.9, 0.5, 0.5),
        lh=(8.2, 9.8, -6.8), lup=(0.0, -1, 0.05), ledge=(0.40, 0, -0.92), lelb=(0.8, 0.7, 0.3), fr=(-2.8, 3.0, 28, 0, 0), fl=(2.6, -2.8, 4, 0, 0))
#: das Schwert in beiden Händen
T = Rig(hip=(0, 1.2, 0.2), hipr=(4, 18, 0), belly=(2, 5, 0), chest=(3, 10, 0), look=(3, 0, 0),
        rh=(-6.2, 6.8, -7.2), rup=(-0.38, -0.88, -0.26), redge=(0.30, 0.15, -0.94), relb=(-0.9, 0.4, 0.4),
        lgrip=HOLD, lhold=1, lelb=(0.8, 0.6, 0.2), fr=(-3.2, 3.4, 32, 0, 0), fl=(2.8, -3.2, 4, 0, 0))

# ---- mit Schild
BACK = S.but(hip=(-0.5, 1.2, 1.2), hipr=(1, 34, 0), belly=(0, 14, 0), chest=(-2, 22, -4), look=(2, -4, 0), rh=(-11.4, 0.6, 2.2), rup=(-0.44, -0.70, 0.56), redge=(-0.62, -0.24, -0.75),
             lh=(6.6, 8.8, -8.4), ledge=(0.30, 0, -0.95), relb=(-0.6, -0.1, 0.8), fr=(-3.0, 3.4, 40, 0, 0))
THRU = S.but(hip=(0.6, 1.8, -1.0), hipr=(8, -22, 0), belly=(4, -10, 0), chest=(7, -20, 4), look=(4, 2, 0), lh=(11.0, 9.4, -1.6), ledge=(0.93, 0, -0.35),
             relb=(-0.6, 0.4, 0.5), fr=(-2.8, 2.8, 8, 24, 0), fl=(2.8, -4.6, 8, 0, 0))
LEFT = S.but(hip=(0.6, 1.4, 0.2), hipr=(4, -26, 0), belly=(2, -12, 0), chest=(4, -26, 2), look=(3, 4, 0), rh=(3.8, 0.4, -10.4), rup=(0.62, -0.68, 0.38), redge=(0.4, 0, -0.9),
             lh=(11.0, 9.8, -0.8), ledge=(0.95, 0, -0.3), relb=(-0.8, 0.1, 0.2), fr=(-3.0, 2.8, 14, 14, 0), fl=(2.8, -3.4, 6, 0, 0))
WALL = S.but(hip=(0, 2.6, 0.6), hipr=(7, 18, 0), belly=(3, 4, 0), chest=(7, 10, 0), look=(5, 0, 0), lh=(1.6, 6.0, -11.0), ledge=(0, 0.02, -1), lup=(0, -1, 0.0),
             rh=(-10.6, 4.4, 0.6), rup=(-0.30, -0.42, 0.86), redge=(-0.2, -0.88, -0.4), fr=(-3.2, 4.6, 32, 0, 0), fl=(2.6, -3.0, 2, 0, 0))
COIL = S.but(hip=(0.4, 2.2, 1.8), hipr=(5, -8, 0), belly=(4, -6, 0), chest=(6, -16, 0), look=(4, 0, 0), lh=(5.8, 8.0, -5.4), ledge=(0.05, 0, -1), rh=(-10.4, 6.0, 1.0), rup=(-0.34, -0.72, 0.60),
             redge=(-0.2, -0.6, -0.76))
BASH = S.but(hip=(0, 2.2, -2.4), hipr=(12, 26, 0), belly=(5, 10, 0), chest=(8, 26, 0), look=(4, 0, 0), lh=(2.2, 5.6, -14.4), ledge=(-0.05, 0.05, -1), lup=(0, -1, -0.06),
             rh=(-10.6, 5.0, 4.0), rup=(-0.44, -0.62, 0.65), redge=(0, -0.7, -0.7), fr=(-2.8, 5.4, 26, 26, 0), fl=(2.6, -5.6, 2, 0, 0))

# ---- mit beiden Händen
B2 = T.but(hip=(-0.8, 1.8, 1.4), hipr=(2, 40, 0), belly=(0, 14, 0), chest=(-2, 26, -4), look=(2, -6, 0), rh=(-10.4, 3.0, 2.2), rup=(-0.40, -0.44, 0.80), redge=(-0.86, 0.0, -0.5),
           lelb=(0.6, 0.6, -0.2), relb=(-0.5, -0.1, 0.9), fr=(-3.2, 3.8, 42, 0, 0), fl=(2.8, -3.2, 4, 8, 0))
F2 = T.but(hip=(0.9, 2.0, -1.2), hipr=(9, -34, 0), belly=(4, -16, 0), chest=(8, -28, 4), look=(4, 4, 0), lelb=(0.9, 0.3, 0.3), relb=(-0.4, 0.5, 0.4),
           fr=(-2.8, 2.4, 6, 30, 0), fl=(3.2, -5.0, 8, 0, 0))
B3 = T.but(hip=(0.8, 1.8, 0.4), hipr=(5, -38, 0), belly=(2, -14, 0), chest=(4, -26, 2), look=(3, 8, 0), rh=(8.4, 1.2, -4.4), rup=(0.40, -0.84, 0.36), redge=(0.18, -0.36, -0.92),
           lelb=(0.9, 0.3, 0.3), relb=(-0.6, 0.2, 0.4))
F3 = T.but(hip=(-0.6, 2.0, -0.6), hipr=(7, 34, 0), belly=(4, 12, 0), chest=(6, 22, 0), look=(4, 0, 0), lelb=(0.6, 0.6, 0.0), relb=(-0.5, 0.2, 0.7), fr=(-3.2, 3.4, 36, 0, 0), fl=(2.8, -4.4, 4, 0, 0))
U2 = T.but(hip=(0, 0.0, 1.4), hipr=(-6, 18, 0), belly=(-8, 8, 0), chest=(-12, 14, 0), look=(-6, 0, 0), rh=(-7.4, -8.6, -0.4), rup=(-0.20, -0.60, 0.77), redge=(0, -0.79, -0.61),
           relb=(-1, -0.2, 0.0), lelb=(1, -0.2, 0.0), fr=(-3.0, 3.4, 26, 0, 0), fl=(2.8, -3.4, 4, 12, 0))
D2 = T.but(hip=(0, 4.4, -2.4), hipr=(16, -20, 0), belly=(8, -12, 0), chest=(11, -20, 0), look=(14, 0, 0), relb=(-1, 0.2, 0.3), lelb=(1, 0.2, 0.3),
           fr=(-3.2, 4.8, 20, 30, 0), fl=(3.2, -7.6, 6, 0, 0))
EXT2 = T.but(hip=(0, 1.8, 0.6), hipr=(2, 0, 0), belly=(0, 0, 0), chest=(0, 0, 0), look=(4, 0, 0), rh=(-7.4, 4.6, -8.8), rup=(-0.93, -0.12, -0.34), redge=(0.34, 0, -0.93),
             relb=(-1, 0.4, 0.2), lelb=(1, 0.4, 0.2), fr=(-3.0, 0.6, 14, 0, 0), fl=(3.0, -0.6, 14, 0, 0))
LOW2 = T.but(hip=(0.6, 3.6, 1.0), hipr=(10, -32, 0), belly=(6, -12, 0), chest=(8, -24, 0), look=(3, 4, 0), rh=(9.6, 9.8, -4.6), rup=(0.46, 0.52, 0.72), redge=(0.2, 0.7, -0.66),
             relb=(-0.6, 0.4, 0.4), lelb=(0.9, 0.3, 0.3), fr=(-2.8, 3.0, 12, 20, 0), fl=(3.0, -3.4, 8, 0, 0))
#: Halbschwert: die linke Hand liegt auf der Klinge
HALF = T.but(hip=(-0.4, 2.6, 1.6), hipr=(6, 38, 0), belly=(3, 10, 0), chest=(5, 20, 0), look=(3, -2, 0), rh=(-9.6, 7.4, 1.8), rup=(0.40, -0.10, -0.91), redge=(0, 0.99, -0.1), lgrip=8.6,
             relb=(-0.7, 0.0, 0.7), lelb=(0.8, 0.6, 0.1), fr=(-3.2, 4.0, 40, 0, 0), fl=(2.6, -3.0, 0, 0, 0))


def pose(R: Rig) -> dict:
    return dict(rh=R.rh, rup=R.rup, redge=R.redge, lgrip=R.lgrip)


def back1(c: Clip, ticks: float, **kw) -> Clip:
    return c.through(ticks, [(0.42, dict(rh=(-4.0, 4.0, -14.0), rup=(-0.02, -0.80, -0.60), redge=(0.75, 0.30, -0.55))), (1.0, dict(rh=S.rh, rup=S.rup, redge=S.redge))], S, ease="io", **kw)


def over1(c: Clip, ticks: float, R: Rig = LEFT, **kw) -> Clip:
    return c.through(ticks, [(0.5, dict(rh=(-5.0, 1.0, -12.6), rup=(0.06, -0.96, -0.26), redge=(0.30, 0.25, -0.92))), (1.0, dict(rh=R.rh, rup=R.rup, redge=R.redge))], R, ease="io", **kw)


def back2(c: Clip, ticks: float, **kw) -> Clip:
    return c.through(ticks, [(0.40, dict(rh=(6.4, 1.6, -12.4), rup=(0.14, -0.66, -0.74), redge=(0.90, -0.2, 0.30))), (1.0, pose(T))], T, ease="io", **kw)


def over2(c: Clip, ticks: float, R: Rig = B3, **kw) -> Clip:
    return c.through(ticks, [(0.5, dict(rh=(1.4, 0.8, -12.0), rup=(0.0, -0.96, -0.28), redge=(0.30, 0.25, -0.92))), (1.0, pose(R))], R, ease="io", **kw)


def round2(c: Clip, ticks: float, R: Rig = U2, **kw) -> Clip:
    return c.through(ticks, [(0.5, dict(rh=(-12.6, 0.6, -0.8), rup=(-0.74, -0.42, 0.52), redge=(0.20, -0.85, -0.45))), (1.0, pose(R))], R, ease="io", **kw)


def clips() -> list[Clip]:
    out = [breathe("steht", S, 58, bar=True, amp=0.9, weapon=0.6, weight=0.7), breathe("steht2", T, 42, amp=1.5, weapon=0.8, weight=1.0)]
    G, G2 = S.but(rh=(-10.8, 6.2, -4.6)), T.but(rh=(-6.6, 5.8, -8.4))
    for q, B, bar in (("", G, True), ("2", G2, False)):
        out.append(gait("geht" + q, B.but(hipr=(B.hipr[0], 6, 0), chest=(B.chest[0], 4, 0)), 21, 29, bar=bar, width=2.4, lift=2.3, bob=0.9, sway=0.8, roll=3.0, twist=7, lean=3, stomp=0.3, carry=0.5))
        out.append(gait("weicht" + q, B, 21, 22, bar=bar, width=2.4, back=True, lift=2.0, bob=0.6, sway=0.6, roll=2.2, twist=4, lean=1.5, carry=0.35))
        for n, sd in (("links", 1), ("rechts", -1)):
            out.append(gait(n + q, B, 21, 21, bar=bar, side=sd, width=2.6, lift=1.8, bob=0.5, roll=1.4, twist=3, lean=2, carry=0.3))
    out.append(breathe("wall", WALL, 36, bar=True, amp=0.8, weapon=0.4, weight=0.3))
    out.append(gait("rennt", WALL.but(hipr=(13, 8, 0), belly=(5, 2, 0), chest=(8, 4, 0), hip=(0, 1.4, 0), lh=(3.6, 6.4, -12.2), rh=(-11.0, 7.2, 1.4), rup=(-0.36, -0.30, 0.88), redge=(0, -0.9, -0.4)), 12, 46, bar=True, width=2.3,
                    lift=4.0, bob=1.5, sway=0.7, roll=3, twist=9, lean=5, stomp=0.4, carry=0.5, plant=0.45, float_=1.2))
    out.append(gait("rennt2", T.but(hipr=(13, 6, 0), belly=(5, 2, 0), chest=(8, 2, 0), rh=(-8.0, 7.6, -2.6), rup=(-0.40, -0.46, 0.79), redge=(0.2, -0.8, -0.5)),
                    11.5, 47, width=2.3, lift=4.2, bob=1.5, sway=0.6, roll=3, twist=9, lean=5, stomp=0.4, carry=0.6, plant=0.44, float_=1.3))

    # ================================================================== erste Phase
    c = Clip("oberhau", S, True)
    c.to(6, BACK).hold(1.5, BACK.but(rh=(-11.6, 0.0, 3.0)))
    c.through(5, HEW, THRU, go=8).mark("hit", c.t - 1.6)
    back1(c.hold(1), 9, step=(0.2, 1.0))
    out.append(c)
    # Hau und Gegenhau
    c = Clip("doppelhau", S, True)
    c.to(5, BACK)
    c.through(5, HEW, THRU, go=7).mark("hit", c.t - 1.6)
    over1(c, 4.5, LEFT.but(fr=(-2.8, -3.8, 14, 0, 0), fl=(2.8, 2.4, 14, 14, 0)), go=5)
    c.through(5, BACKHAND, BACK.but(hipr=(6, 26, 0), belly=(3, 10, 0), chest=(6, 18, 0), look=(3, 0, 0), hip=(-0.4, 1.8, -0.4), lh=(7.0, 9.4, -7.6), relb=(-0.7, 0.2, 0.5), fr=(-3.0, 2.6, 30, 0, 0), fl=(2.6, -3.4, 4, 0, 0)), go=7).mark("hit", c.t - 2.4)
    c.to(9, S, step=(0.2, 1.0))
    out.append(c)
    c = Clip("schildstoss", S, True)
    c.to(5, COIL).to(3.5, BASH, "strike", go=24, step=(0.0, 0.9)).mark("hit", c.t - 0.6)
    c.shake(4, 0.8).to(9, S, go=2, step=(0.1, 1.0))
    out.append(c)
    # der Stich: am Schildrand vorbei, der ganze Leib dahinter
    draw = S.but(hip=(-0.4, 2.0, 1.8), hipr=(2, 40, 0), belly=(0, 14, 0), chest=(0, 26, 0), look=(2, -4, 0), rh=(-10.6, 3.6, 3.4), rup=(0.10, -0.10, -0.99), redge=(0, 0.99, -0.10), relb=(-0.6, -0.2, 0.8),
                 lh=(5.4, 8.6, -9.4), ledge=(0.25, 0, -0.97), fr=(-3.0, 4.2, 44, 0, 0), fl=(2.6, -2.4, 2, 10, 0))
    thrust = S.but(hip=(0, 3.2, -4.0), hipr=(13, -20, 0), belly=(5, -8, 0), chest=(8, -22, 0), look=(3, 0, 0), rh=(-4.2, 1.6, -14.4), rup=(0.08, -0.08, -0.99), redge=(0, 0.99, -0.08), relb=(-0.9, 0.2, 0.2),
                   lh=(11.4, 8.6, 0.6), ledge=(0.95, 0, -0.3), fr=(-2.8, 7.0, 30, 34, 0), fl=(2.4, -8.0, 0, 0, 0))
    c = Clip("stich", S, True)
    c.to(6, draw).hold(1).to(3.5, thrust, "strike", go=15, step=(0.0, 0.9)).mark("hit", c.t - 0.8)
    c.hold(2).to(9, S, step=(0.1, 1.0))
    out.append(c)
    c = Clip("konter", WALL, True)
    c.to(3, BACK.but(lh=(9.6, 8.4, -6.6), ledge=(0.78, 0, -0.62), hip=(-0.4, 1.8, 1.0)), "out")
    c.through(4.5, HEW, THRU.but(hip=(0.6, 2.4, -1.4)), go=8).mark("hit", c.t - 1.5)
    back1(c.hold(1), 9, step=(0.2, 1.0))
    out.append(c)
    # der Schildsprung: er kommt hinter dem Schild geflogen
    c = Clip("ansturm", S, True)
    c.to(6, WALL.but(hip=(0, 4.4, 1.6), hipr=(12, 12, 0), lh=(3.0, 8.0, -9.0)))
    c.mark("dash").to(8, BASH.but(hip=(0, 0.6, -2.0), fr=(-2.8, 6.4, 20, 40, 2.4), fl=(2.6, -5.0, 2, -10, 2.0)), "io", go=72, step=(0.0, 1.0), air=5.0).mark("hit", c.t - 1.2)
    c.to(3, BASH.but(hip=(0, 3.6, -2.0)), "out", go=6).shake(4, 1.0).to(10, S, step=(0.1, 1.0))
    out.append(c)
    # der Knaufschlag: ganz nah, mit dem Griff voran
    c = Clip("knauf", S, True)
    c.to(4, S.but(hip=(-0.2, 1.0, 1.0), hipr=(0, 26, 0), chest=(-2, 18, 0), rh=(-9.6, -1.6, -3.6), rup=(-0.22, -0.40, 0.89), redge=(0, -0.9, -0.4), relb=(-0.8, -0.1, 0.5), lh=(8.6, 9.0, -6.4), ledge=(0.5, 0, -0.87)), "out")
    c.to(3, S.but(hip=(0.2, 1.8, -2.0), hipr=(10, -10, 0), belly=(4, -6, 0), chest=(8, -14, 0), look=(3, 0, 0), rh=(-5.0, 0.4, -12.6), rup=(-0.14, -0.58, 0.80), redge=(0, -0.8, -0.58), relb=(-0.9, 0.0, 0.3),
                  lh=(11.0, 9.2, -2.0), ledge=(0.92, 0, -0.4), fl=(2.6, -4.8, 2, 0, 0)), "strike", go=8).mark("hit", c.t - 0.5)
    c.hold(1.5).to(8, S, step=(0.1, 1.0))
    out.append(c)
    # der Drehhau: einmal herum, die Klinge am langen Arm
    c = Clip("drehhau", S, True)
    c.to(6, BACK).hold(1)
    c.spin(9, 1.0, S.but(hip=(0, 1.4, 0), hipr=(4, 4, 0), chest=(4, 6, 0), look=(3, 0, 0), rh=(-13.0, 4.6, -4.8), rup=(-0.80, -0.30, -0.52), redge=(0.5, 0.0, -0.86), relb=(-0.4, 0.4, 0.6),
                         lh=(7.4, 8.8, -6.4), ledge=(0.5, 0, -0.86), fr=(-2.8, 1.4, 14, 0, 0), fl=(2.8, -1.4, 14, 0, 0)), ease="io", go=12, dance=1.4)
    for k in (6.0, 3.6):
        c.mark("hit", c.t - k)
    c.to(4, S.but(hip=(0.6, 1.8, -0.4), hipr=(7, -4, 0), chest=(7, -4, 0), rh=(-9.6, 6.2, -9.0), rup=(-0.30, -0.66, -0.69), redge=(0.80, 0.2, -0.55), lh=(9.6, 9.6, -4.6), ledge=(0.7, 0, -0.7)), "out").to(9, S)
    out.append(c)

    # ================================================================== zweite Phase
    # der Zornhau: von rechts, von links, und aus dem zweiten der Stich
    c = Clip("zornhau", T)
    c.to(6, B2).hold(1)
    c.through(5, SLASH2, F2, go=9).mark("hit", c.t - 2.4)
    over2(c, 4.5, B3.but(fr=(-3.0, -4.0, 14, 0, 0), fl=(3.0, 2.6, 16, 12, 0)), go=5)
    c.through(5, REAP2, F3.but(fl=(2.8, -4.4, 4, 0, 0)), go=8).mark("hit", c.t - 2.6)
    c.to(5, HALF.but(lgrip=HOLD, rh=(-9.4, 6.0, 1.6), rup=(0.16, -0.12, -0.98)))
    c.to(3.5, T.but(hip=(0, 3.2, -3.4), hipr=(13, -24, 0), belly=(5, -10, 0), chest=(8, -22, 0), look=(3, 0, 0), rh=(1.6, 2.6, -14.4), rup=(-0.04, -0.12, -0.99), redge=(0, 0.99, -0.12), relb=(-0.8, 0.3, 0.3),
                    lelb=(0.9, 0.4, 0.3), fr=(-3.0, 6.6, 24, 34, 0), fl=(2.8, -7.4, 2, 0, 0)), "strike", go=16, step=(0.0, 0.9)).mark("hit", c.t - 0.8)
    c.hold(3).to(11, T, step=(0.2, 1.0))
    out.append(c)
    # das Halbschwert: eine Hand auf der Klinge, ein Stoß, der durch jede Rüstung geht
    c = Clip("halbschwert", T)
    c.to(8, HALF).hold(2, HALF.but(rh=(-10.0, 7.2, 2.8)))
    c.mark("dash").to(5, HALF.but(hip=(0, 3.4, -3.6), hipr=(14, -20, 0), belly=(5, -8, 0), chest=(9, -20, 0), look=(3, 0, 0), rh=(-3.4, 6.4, -9.6), rup=(0.20, -0.14, -0.97), relb=(-0.9, 0.3, 0.4), lelb=(0.9, 0.5, 0.2),
                                  fr=(-3.0, 7.0, 26, 36, 0), fl=(2.6, -7.8, 0, 0, 0)), "strike", go=52, step=(0.0, 0.95)).mark("hit", c.t - 1.0)
    c.shake(4, 0.8).hold(2)
    c.to(12, T, step=(0.2, 1.0))
    out.append(c)
    # der Scheitelhau: im Sprung über den Kopf
    c = Clip("scheitelhau", T)
    c.to(7, B2.but(hip=(0, 5.4, 0.6), hipr=(16, 24, 0), belly=(7, 8, 0), chest=(9, 16, 0), look=(3, 0, 0), rh=(-10.8, 8.4, 1.0), rup=(-0.46, -0.22, 0.86), fr=(-3.2, 2.6, 26, 12, 0), fl=(3.0, -2.6, 6, 8, 0)))
    air = U2.but(hip=(0, -2.4, 0.2), hipr=(4, 14, 0), belly=(-7, 6, 0), chest=(-12, 12, 0), look=(8, 0, 0), rh=(-7.6, -10.6, -0.6), fr=(-2.8, 4.6, 10, 40, 3.6), fl=(2.8, -1.6, 6, 26, 6.0))
    c.mark("jump")
    round2(c, 5.5, air, step=(0.0, 1.0)).hold(5, air.but(rh=(-7.6, -11.0, 0.0)))
    c.through(4.5, SMASH2, D2.but(hip=(0, 5.4, -1.4)), step=(0.0, 0.8)).mark("hit", c.t - 0.1)
    c.shake(6, 1.6).hold(5)
    back2(c, 12, step=(0.2, 1.0))
    out.append(c)
    # die Windmühle: drei Hiebe, die ineinander übergehen, jeder einen Schritt weiter
    c = Clip("windmuehle", T)
    c.to(6, B2)
    feet = [((-2.8, 2.4, 6, 30, 0), (3.2, -5.0, 8, 0, 0)), ((-2.8, -4.6, 12, 0, 0), (3.2, 3.2, 14, 26, 0)), ((-2.8, 2.4, 6, 30, 0), (3.2, -5.0, 8, 0, 0))]
    for i, (fr, fl) in enumerate(feet):
        c.through(5, SLASH2, F2.but(fr=fr, fl=fl), go=8).mark("hit", c.t - 2.4)
        if i < 2:
            c.through(5.5, [(0.38, dict(rh=(2.0, -5.4, -12.0), rup=(0.10, -0.92, -0.38), redge=(-0.2, 0.36, -0.91))), (0.72, dict(rh=(-9.4, -4.2, -5.0), rup=(-0.62, -0.72, 0.30), redge=(-0.5, -0.1, -0.86))), (1.0, pose(B2))],
                      B2.but(fr=(fr[0], fr[1] + 1.2, 30, 0, 0), fl=(fl[0], fl[1] + 1.2, 6, 0, 0)), ease="io", go=4)
    back2(c.hold(2), 11, step=(0.2, 1.0))
    out.append(c)
    # der Unterhau: von links unten hinauf, er reißt den Gegner vom Boden
    c = Clip("unterhau", T)
    over2(c, 7, LOW2.but(rh=(9.0, 6.0, -6.0), rup=(0.62, -0.10, 0.78), hip=(0.6, 2.6, 0.6)))
    c.to(3, LOW2)
    c.through(6, [(0.42, dict(rh=(4.6, 9.4, -12.4), rup=(-0.10, 0.46, -0.88), redge=(-0.55, -0.70, -0.46))), (1.0, dict(rh=(-9.4, -5.6, -7.0), rup=(-0.52, -0.84, -0.14), redge=(-0.40, 0.15, 0.90)))],
              T.but(hip=(-0.4, -0.2, -1.2), hipr=(-4, 26, 0), belly=(-4, 10, 0), chest=(-8, 20, 0), look=(-2, 0, 0), relb=(-0.8, -0.2, 0.3), lelb=(0.8, 0.0, 0.2), fr=(-3.0, 3.4, 26, 26, 0), fl=(2.8, -4.6, 4, 0, 0)), go=8).mark("hit", c.t - 3.0)
    c.hold(3).to(11, T, step=(0.2, 1.0))
    out.append(c)
    # der Wirbelhau: zwei Drehungen, die Klinge waagerecht
    c = Clip("wirbelhau", T)
    c.to(7, B2).to(4, EXT2, "in")
    t0 = c.t
    c.spin(22, 2.0, EXT2, ease="io", go=26, dance=1.8)
    for k in range(4):
        c.mark("hit", t0 + 5.6 + k * 4.0)
    c.to(7, T.but(hip=(-0.8, 2.6, 0.6), hipr=(9, 12, -4), chest=(9, 6, 0), look=(14, -6, -4), rh=(-8.0, 7.6, -8.4), rup=(-0.72, -0.34, -0.60), redge=(0.5, 0.4, -0.76)), "out").to(10, T)
    out.append(c)

    # ================================================================== Befehle: das Schwert hoch, dann nach vorn
    c = Clip("befehl", S, True)
    c.to(8, S.but(hip=(0, 0.1, 0.5), hipr=(-3, 12, 0), belly=(-4, 4, 0), chest=(-7, 14, 0), look=(-8, 0, 0), rh=(-9.4, -7.4, -3.0), rup=(-0.12, -0.99, 0.0), redge=(0.2, 0, -1), relb=(-0.8, -0.3, 0.2)))
    c.hold(5).to(4.5, S.but(hip=(0, 1.4, -1.6), hipr=(8, -8, 0), belly=(4, -4, 0), chest=(6, -14, 0), look=(2, 0, 0), rh=(-7.0, 0.8, -12.8), rup=(0.10, -0.34, -0.94), redge=(0, 0.94, -0.34), relb=(-0.8, 0.0, 0.4),
                            fl=(2.6, -4.4, 4, 0, 0)), "strike").mark("order", c.t - 1)
    c.hold(6).to(9, S)
    out.append(c)
    c = Clip("befehl2", T)
    c.to(8, T.but(hip=(0, 0.1, 0.5), hipr=(-3, 10, 0), belly=(-5, 2, 0), chest=(-9, 10, 0), look=(-10, 0, 0), rh=(-9.6, -7.2, -3.4), rup=(-0.12, -0.99, 0.0), redge=(0.3, 0, -0.95), lhold=0.0, lh=(9.8, 9.6, -2.8), lup=(0, 0, -1),
                  relb=(-0.8, -0.3, 0.2), lelb=(0.8, 0.4, 0.4)))
    c.hold(5).to(4.5, T.but(hip=(0, 1.8, -1.8), hipr=(9, -14, 0), belly=(3, -6, 0), chest=(6, -16, 0), look=(2, 0, 0), rh=(-6.0, 1.4, -13.0), rup=(0.10, -0.30, -0.95), redge=(0, 0.95, -0.30), lhold=0.0, lh=(10.4, 8.4, -0.6),
                            lup=(0, 0, -1), lelb=(0.7, 0.3, 0.6)), "strike").mark("order", c.t - 1)
    c.hold(6).to(9, T)
    out.append(c)

    # ================================================================== die Rüstung bricht, der Schild fliegt fort
    c = Clip("bruch", S, True)
    knee = S.but(hip=(0, 6.8, 1.4), hipr=(20, 8, 0), belly=(12, 2, 0), chest=(17, 4, 0), look=(32, 0, 0), rh=(-10.6, 10.4, -9.0), rup=(-0.16, -0.98, 0.05), redge=(0.3, 0, -0.95), lh=(9.2, 13.0, -9.4),
                 ledge=(0.55, -0.1, -0.83), fr=(-3.0, 6.4, 20, 46, 0), fl=(3.0, -3.2, 6, 0, 0))
    c.to(8, knee, "out").shake(8, 1.2).hold(7, knee.but(look=(26, 0, 0)))
    c.to(8, S.but(hip=(0, 0.4, 0.4), hipr=(-4, 10, 0), belly=(-9, 4, 0), chest=(-16, 8, 0), look=(-18, 0, 0), rh=(-13.2, 3.6, -2.4), rup=(-0.58, -0.80, 0.10), redge=(0, 0, -1), relb=(-0.6, 0.2, 0.7),
                  lh=(13.0, 2.8, -1.6), ledge=(0.9, 0, -0.4), lelb=(0.6, 0.2, 0.7), fr=(-3.4, 1.6, 26, 0, 0), fl=(3.4, -1.6, 14, 0, 0)), "out").mark("break")
    c.hold(9)
    c.to(11, T)
    c.hidden("shield", 23, 999)
    out.append(c)
    out += common(S, T, dict(rh=(-8.6, 15.0, -7.6), rup=(-0.36, 0.24, -0.90), redge=(0, -0.96, -0.26), lhold=0.0, lh=(5.0, 12.4, -7.4), lup=(0.2, 0, -1)),
                  dict(rh=(-10.6, 11.0, -7.0), rup=(-0.06, -0.99, -0.06), redge=(-0.4, 0, -0.92), lh=(11.0, 8.0, -4.6), ledge=(0.80, 0, -0.60), lup=(0, -1, 0)), bar=True, grace=1.0,
                  droop=dict(rup=(-0.62, 0.14, -0.77), redge=(-0.78, 0, 0.62)), lying=dict(rh=(-12.2, 21.4, -15.6), rup=(-0.72, 0.0, -0.69), redge=(-0.69, 0, 0.72)))
    return out
