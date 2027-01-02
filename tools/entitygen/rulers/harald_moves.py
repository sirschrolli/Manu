"""
Wie König Harald sich bewegt: schwer, breitbeinig, jeder Schritt ein Stampfen. Erst Hammer und Turmschild (der Schild ist immer
vorn), in der zweiten Phase der Hammer mit beiden Händen – weite Schwünge, denen der ganze Körper folgt.

Mit einer Hand führt er den Hammer nie in einer Linie mit dem Unterarm: Er steht steil in der Faust, das untere Ende geht unter dem Arm
vorbei. Mit zwei Händen bleiben beide Fäuste vor der Brust (wie bei Morwens Sense).
"""
from __future__ import annotations

from .common_moves import common
from .moves import Clip, breathe, gait
from .rig import Rig

#: Hammer rechts, Schild links voran
S = Rig(hip=(0, 0.9, 0.3), hipr=(3, 14, 0), belly=(2, 4, 0), chest=(3, 8, 0), look=(3, 0, 0),
        rh=(-10.0, 7.0, -4.0), rup=(-0.30, -0.94, -0.14), redge=(0.30, 0.0, -0.95), relb=(-0.9, 0.5, 0.5),
        lh=(8.4, 10.8, -6.4), lup=(0.02, -1, 0.06), ledge=(0.46, 0, -0.89), lelb=(0.8, 0.7, 0.3),
        fr=(-3.5, 3.0, 26, 0, 0), fl=(3.1, -2.8, 6, 0, 0))
#: der Hammer mit beiden Händen (rechte Hand oben, linke unten am Stiel)
T = Rig(hip=(0, 1.2, 0.2), hipr=(4, 16, 0), belly=(3, 4, 0), chest=(4, 8, 0), look=(4, 0, 0),
        rh=(-7.0, 6.6, -6.2), rup=(-0.42, -0.86, -0.10), redge=(0.3, -0.05, -0.95), relb=(-0.9, 0.4, 0.4),
        lgrip=-5.9, lhold=1, lelb=(0.8, 0.6, 0.2), fr=(-3.8, 3.4, 30, 0, 0), fl=(3.2, -3.2, 6, 0, 0))

# ---- mit Schild
#: rechts oben hinten ausgeholt
BACK = S.but(hip=(-0.6, 1.6, 1.4), hipr=(2, 34, 0), belly=(0, 14, 0), chest=(-2, 22, -4), look=(2, -4, 0), rh=(-11.6, 1.0, 2.6), rup=(-0.46, -0.72, 0.52), redge=(-0.62, -0.24, -0.75),
             lh=(6.6, 9.0, -8.0), ledge=(0.35, 0, -0.93), relb=(-0.6, -0.1, 0.8), fr=(-3.6, 3.4, 40, 0, 0), fl=(3.1, -3.0, 6, 0, 0))
#: nach links unten durchgeschlagen
THRU = S.but(hip=(0.8, 2.4, -1.0), hipr=(9, -22, 0), belly=(4, -10, 0), chest=(8, -20, 4), look=(5, 2, 0), lh=(11.0, 9.4, -1.6), ledge=(0.93, 0, -0.35),
             relb=(-0.6, 0.4, 0.5), fr=(-3.2, 2.6, 8, 24, 0), fl=(3.4, -4.4, 10, 0, 0))
#: links ausgeholt, der Hammer vor der linken Schulter
LEFT = S.but(hip=(0.6, 1.8, 0.2), hipr=(4, -26, 0), belly=(2, -12, 0), chest=(4, -26, 2), look=(3, 4, 0), rh=(3.8, 0.4, -10.4), rup=(0.62, -0.68, 0.38), redge=(0.4, 0, -0.9),
             lh=(11.0, 9.8, -0.8), ledge=(0.95, 0, -0.3), relb=(-0.8, 0.1, 0.2), fr=(-3.4, 2.8, 14, 14, 0), fl=(3.3, -3.4, 8, 0, 0))
#: über dem Kopf
HIGH = S.but(hip=(0, 0.2, 1.8), hipr=(-6, 10, 0), belly=(-9, 3, 0), chest=(-14, 4, 0), look=(-6, 0, 0), rh=(-6.8, -10.0, 1.8), rup=(-0.12, -0.46, 0.88), redge=(0, -0.88, -0.46),
             lh=(9.8, 6.8, -5.0), ledge=(0.65, 0, -0.75), relb=(-0.9, -0.3, 0.1), fr=(-3.4, 3.2, 26, 0, 0), fl=(3.0, -3.2, 6, 10, 0))
#: vor ihm in den Boden
SLAM = S.but(hip=(0, 4.6, -2.4), hipr=(18, 6, 0), belly=(10, 2, 0), chest=(14, 2, 0), look=(14, 0, 0), lh=(11.0, 10.8, -3.8), ledge=(0.88, -0.1, -0.47), relb=(-0.9, 0.1, 0.4),
             fr=(-3.4, 4.2, 20, 26, 0), fl=(3.4, -7.4, 8, 0, 0))
WALL = S.but(hip=(0, 2.8, 0.6), hipr=(8, 20, 0), belly=(3, 4, 0), chest=(8, 10, 0), look=(6, 0, 0), lh=(1.4, 6.6, -10.6), ledge=(0, 0.02, -1), lup=(0, -1, 0.0),
             rh=(-10.6, 7.0, 0.6), rup=(-0.40, -0.72, 0.56), redge=(-0.3, -0.6, -0.8), fr=(-3.8, 4.6, 30, 0, 0), fl=(3.0, -3.0, 4, 0, 0))

#: Wege des Hammers in einer Hand
HEW = [(0.46, dict(rh=(-9.4, 1.0, -8.2), rup=(-0.42, -0.86, -0.28), redge=(0.10, 0.26, -0.96))), (0.72, dict(rh=(-3.4, 4.6, -13.4), rup=(0.10, -0.42, -0.90), redge=(0.62, 0.72, -0.28))),
       (1.0, dict(rh=(4.8, 8.0, -13.4), rup=(0.80, 0.14, -0.58), redge=(0.60, 0.10, 0.80)))]
BACKHAND = [(0.45, dict(rh=(-1.6, 2.4, -13.6), rup=(0.10, -0.62, -0.78), redge=(-0.80, 0.42, -0.42))), (0.72, dict(rh=(-9.0, 4.6, -11.0), rup=(-0.62, -0.44, -0.65), redge=(-0.72, 0.0, 0.69))),
            (1.0, dict(rh=(-13.0, 4.4, -2.6), rup=(-0.80, -0.46, 0.38), redge=(0.40, 0.05, 0.91)))]
DOWN = [(0.42, dict(rh=(-7.4, -10.4, -5.4), rup=(-0.10, -0.92, -0.38), redge=(0, 0.38, -0.92))), (1.0, dict(rh=(-7.6, 12.0, -12.4), rup=(0.10, 0.14, -0.98), redge=(0, 0.98, 0.14)))]

# ---- mit beiden Händen
B2 = T.but(hip=(-0.8, 1.8, 1.6), hipr=(2, 40, 0), belly=(0, 14, 0), chest=(-2, 26, -4), look=(2, -6, 0), rh=(-10.6, 4.0, 3.2), rup=(-0.46, -0.32, 0.83), redge=(-0.86, 0.0, -0.5),
           lelb=(0.6, 0.6, -0.2), relb=(-0.5, -0.1, 0.9), fr=(-3.8, 3.8, 42, 0, 0), fl=(3.2, -3.2, 6, 8, 0))
F2 = T.but(hip=(1.0, 2.2, -1.2), hipr=(9, -34, 0), belly=(4, -16, 0), chest=(8, -28, 4), look=(4, 4, 0), lelb=(0.9, 0.3, 0.3), relb=(-0.4, 0.5, 0.4),
           fr=(-3.2, 2.4, 6, 30, 0), fl=(3.6, -5.0, 10, 0, 0))
B3 = T.but(hip=(0.8, 2.0, 0.4), hipr=(5, -38, 0), belly=(2, -14, 0), chest=(4, -26, 2), look=(3, 8, 0), rh=(8.4, 1.2, -4.4), rup=(0.40, -0.84, 0.36), redge=(0.18, -0.36, -0.92),
           lelb=(0.9, 0.3, 0.3), relb=(-0.6, 0.2, 0.4))
F3 = T.but(hip=(-0.6, 2.2, -0.6), hipr=(7, 34, 0), belly=(4, 12, 0), chest=(6, 22, 0), look=(4, 0, 0), lelb=(0.6, 0.6, 0.0), relb=(-0.5, 0.2, 0.7), fr=(-3.8, 3.4, 36, 0, 0), fl=(3.2, -4.4, 6, 0, 0))
U2 = T.but(hip=(0, 0.0, 1.6), hipr=(-6, 18, 0), belly=(-8, 8, 0), chest=(-12, 14, 0), look=(-8, 0, 0), rh=(-8.0, -9.4, 0.6), rup=(-0.22, -0.52, 0.83), redge=(0, -0.85, -0.53), lgrip=-5.4,
           relb=(-1, -0.2, 0.0), lelb=(1, -0.2, 0.0), fr=(-3.6, 3.4, 26, 0, 0), fl=(3.2, -3.4, 6, 12, 0))
D2 = T.but(hip=(0, 5.0, -2.4), hipr=(18, -22, 0), belly=(8, -12, 0), chest=(11, -22, 0), look=(16, 0, 0), relb=(-1, 0.2, 0.3), lelb=(1, 0.2, 0.3),
           fr=(-3.8, 4.8, 20, 30, 0), fl=(3.8, -7.8, 8, 0, 0))
EXT2 = T.but(hip=(0, 2.0, 1.0), hipr=(2, 0, 0), belly=(0, 0, 0), chest=(0, 0, 0), look=(4, 0, 0), rh=(-7.2, 4.8, -8.6), rup=(-0.93, -0.12, -0.34), redge=(0.34, 0, -0.93),
             relb=(-1, 0.4, 0.2), lelb=(1, 0.4, 0.2), fr=(-3.8, 0.6, 14, 0, 0), fl=(3.8, -0.6, 14, 0, 0))
LOW2 = T.but(hip=(-0.6, 4.4, 2.0), hipr=(12, 36, 0), belly=(6, 12, 0), chest=(9, 20, 0), look=(4, -4, 0), rh=(-11.6, 11.6, 1.2), rup=(-0.52, 0.16, 0.84), redge=(-0.85, 0.2, -0.50),
             relb=(-0.7, 0.0, 0.7), lelb=(0.6, 0.6, 0.0), fr=(-3.8, 4.0, 36, 0, 0), fl=(3.2, -3.2, 6, 0, 0))
OUT2 = T.but(hip=(0, 1.8, -1.8), hipr=(9, -24, 0), belly=(3, -12, 0), chest=(6, -26, 0), look=(2, 0, 0), rh=(7.0, 3.4, -11.6), rup=(-0.30, -0.20, -0.93), redge=(0.1, 0.98, -0.2),
             relb=(-0.8, 0.4, 0.3), lelb=(0.9, 0.4, 0.3), fr=(-3.4, 3.6, 20, 20, 0), fl=(3.2, -5.0, 4, 0, 0))

MOW2 = [(0.50, dict(rh=(-7.0, 4.8, -11.6), rup=(-0.87, -0.14, -0.47), redge=(0.47, 0, -0.87))), (0.77, dict(rh=(5.4, 4.8, -13.0), rup=(-0.21, -0.14, -0.97), redge=(0.97, 0, -0.21))),
        (1.0, dict(rh=(12.4, 4.4, -7.8), rup=(0.46, -0.18, -0.87), redge=(0.87, 0, 0.46)))]
REAP2 = [(0.28, dict(rh=(6.0, 1.8, -11.4), rup=(0.10, -0.52, -0.85), redge=(-0.60, 0.70, -0.40))), (0.56, dict(rh=(-5.6, 4.8, -12.0), rup=(-0.76, 0.02, -0.65), redge=(-0.60, 0.42, 0.68))),
         (1.0, dict(rh=(-11.8, 6.4, -3.0), rup=(-0.86, 0.26, 0.30), redge=(0.30, 0.20, 0.92)))]
SLASH2 = [(0.5, dict(rh=(-0.8, 1.2, -13.6), rup=(-0.14, -0.32, -0.94), redge=(0.62, 0.72, -0.32))), (1.0, dict(rh=(11.0, 7.8, -8.2), rup=(0.44, 0.24, -0.86), redge=(0.82, 0.10, 0.45)))]
SMASH2 = [(0.45, dict(rh=(-2.8, -7.6, -12.4), rup=(-0.12, -0.86, -0.48), redge=(0, 0.48, -0.86))), (1.0, dict(rh=(7.8, 11.2, -12.6), rup=(-0.30, 0.16, -0.94), redge=(0, 0.98, 0.16)))]
RISE2 = (0.40, dict(rh=(6.8, 1.6, -12.4), rup=(0.14, -0.66, -0.74), redge=(0.90, -0.2, 0.30)))


def pose(R: Rig) -> dict:
    return dict(rh=R.rh, rup=R.rup, redge=R.redge, lgrip=R.lgrip)


def back1(c: Clip, ticks: float, **kw) -> Clip:
    """Mit Schild: der Hammer von links unten über vorn zurück an die rechte Seite."""
    return c.through(ticks, [(0.42, dict(rh=(-4.0, 4.0, -14.0), rup=(-0.02, -0.80, -0.60), redge=(0.75, 0.30, -0.55))), (1.0, dict(rh=S.rh, rup=S.rup, redge=S.redge))], S, ease="io", **kw)


def over1(c: Clip, ticks: float, R: Rig = LEFT, **kw) -> Clip:
    """Mit Schild: der Hammer von rechts über vorn zur linken Schulter."""
    return c.through(ticks, [(0.5, dict(rh=(-5.0, 1.0, -12.6), rup=(0.06, -0.96, -0.26), redge=(0.30, 0.25, -0.92))), (1.0, dict(rh=R.rh, rup=R.rup, redge=R.redge))], R, ease="io", **kw)


def back2(c: Clip, ticks: float, **kw) -> Clip:
    """Mit beiden Händen zurück in die Grundhaltung, der Hammer über vorn aufgerichtet."""
    return c.through(ticks, [RISE2, (1.0, pose(T))], T, ease="io", **kw)


def over2(c: Clip, ticks: float, R: Rig = B3, **kw) -> Clip:
    """Der Hammer von rechts über vorn zur linken Schulter."""
    return c.through(ticks, [(0.5, dict(rh=(1.4, 0.8, -12.0), rup=(0.0, -0.96, -0.28), redge=(0.30, 0.25, -0.92))), (1.0, pose(R))], R, ease="io", **kw)


def round2(c: Clip, ticks: float, R: Rig = U2, **kw) -> Clip:
    """Von rechts unten außen herum wieder über den Kopf."""
    return c.through(ticks, [(0.5, dict(rh=(-12.8, 0.6, -0.4), rup=(-0.74, -0.42, 0.52), redge=(0.20, -0.85, -0.45))), (1.0, pose(R))], R, ease="io", **kw)


def clips() -> list[Clip]:
    out = []

    # ================================================================== Stehen, Gehen
    G = S.but(rh=(-11.0, 6.2, -4.4))                                                 # im Gehen etwas weiter vom Leib: die Schenkel schwingen aus
    G2 = T.but(rh=(-7.2, 5.4, -8.0))
    out.append(breathe("steht", S, 64, bar=True, amp=1.0, weapon=0.6, weight=0.7))
    out.append(breathe("steht2", T, 44, amp=1.6, weapon=0.8, weight=1.0))
    out.append(gait("geht", G.but(hipr=(3, 6, 0), chest=(3, 4, 0)), 26, 30, bar=True, width=3.0, lift=2.6, bob=1.0, sway=1.0, roll=3.6, twist=7, lean=4, stomp=0.8, carry=0.6))
    out.append(gait("geht2", G2.but(hipr=(5, 6, 0), chest=(4, 4, 0)), 22, 32, width=3.0, lift=2.8, bob=1.1, sway=1.0, roll=3.6, twist=7, lean=5, stomp=0.8, carry=0.4))
    out.append(gait("weicht", G, 26, 22, bar=True, width=3.0, back=True, lift=2.2, bob=0.7, sway=0.8, roll=2.5, twist=4, lean=2, stomp=0.4, carry=0.4))
    out.append(gait("weicht2", G2, 24, 22, width=3.0, back=True, lift=2.2, bob=0.7, sway=0.8, roll=2.5, twist=4, lean=2, stomp=0.4, carry=0.4))
    for n, sd in (("links", 1), ("rechts", -1)):
        out.append(gait(n, G, 28, 20, bar=True, side=sd, width=3.2, lift=1.8, bob=0.6, roll=1.5, twist=3, lean=2, stomp=0.3, carry=0.3))
        out.append(gait(n + "2", G2, 26, 20, side=sd, width=3.2, lift=1.8, bob=0.6, roll=1.5, twist=3, lean=2, stomp=0.3, carry=0.3))
    out.append(breathe("wall", WALL, 40, bar=True, amp=0.8, weapon=0.4, weight=0.3))
    out.append(gait("sturm", WALL.but(hipr=(14, 8, 0), belly=(5, 2, 0), chest=(9, 4, 0), hip=(0, 1.6, 0), lh=(1.8, 5.8, -12.6)), 13, 46, bar=True, width=2.8, lift=4.0, bob=1.6, sway=0.8, roll=3,
                    twist=9, lean=6, stomp=0.9, carry=0.4, plant=0.46, float_=1.0))
    out.append(gait("rennt2", T.but(hipr=(14, 6, 0), belly=(5, 2, 0), chest=(8, 2, 0), rh=(-8.6, 7.4, -2.0), rup=(-0.42, -0.50, 0.75), redge=(0.2, -0.8, -0.5)),
                    13, 46, width=2.8, lift=4.0, bob=1.6, sway=0.8, roll=3, twist=9, lean=6, stomp=0.9, carry=0.6, plant=0.46, float_=1.0))

    # ================================================================== erste Phase
    # der Hammerhieb: weit ausgeholt, von rechts oben nach links unten durch
    c = Clip("hieb", S, True)
    c.to(9, BACK).hold(2, BACK.but(rh=(-11.8, 0.6, 3.4)))
    c.through(7, HEW, THRU, go=4).mark("hit", c.t - 2.2)
    back1(c, 12, step=(0.25, 1.0))
    out.append(c)
    # die Rückhand: kommt aus dem Hieb, von links nach rechts zurück
    c = Clip("rueckhand", S, True)
    over1(c, 8).hold(1.5, LEFT.but(rh=(4.6, 0.0, -10.2)))
    c.through(7, BACKHAND, BACK.but(hipr=(6, 26, 0), belly=(3, 10, 0), chest=(6, 18, 0), look=(4, 0, 0), hip=(-0.4, 2.0, -0.4), lh=(7.0, 9.4, -7.6), relb=(-0.7, 0.2, 0.5), fr=(-3.6, 2.6, 30, 0, 0)), go=5).mark("hit", c.t - 3.4)
    c.to(12, S, step=(0.2, 1.0))
    out.append(c)
    # das Erdbeben: der Hammer steigt über den Kopf und schlägt vor ihm in den Boden
    c = Clip("beben", S, True)
    c.to(13, HIGH, "io2").hold(3, HIGH.but(rh=(-6.8, -10.4, 2.4), hip=(0, -0.2, 2.1)))
    c.through(6, DOWN, SLAM, go=5, step=(0.1, 0.75)).mark("hit", c.t - 0.3)
    c.shake(6, 1.6).hold(5).to(13, S, step=(0.2, 1.0))
    out.append(c)
    # der Schildstoß
    coil = S.but(hip=(0.4, 2.6, 1.8), hipr=(6, -8, 0), belly=(4, -6, 0), chest=(6, -16, 0), look=(5, 0, 0), lh=(5.8, 8.2, -5.0), ledge=(0.05, 0, -1), rh=(-10.6, 7.4, 1.0), rup=(-0.36, -0.85, 0.38))
    bash = S.but(hip=(0, 2.4, -2.2), hipr=(12, 26, 0), belly=(5, 10, 0), chest=(8, 26, 0), look=(4, 0, 0), lh=(2.2, 5.6, -14.2), ledge=(-0.05, 0.05, -1), lup=(0, -1, -0.06),
                 rh=(-10.4, 5.4, 4.0), rup=(-0.44, -0.72, 0.54), redge=(0, -0.7, -0.7), fr=(-3.4, 5.4, 26, 26, 0), fl=(3.0, -5.6, 4, 0, 0))
    c = Clip("schildstoss", S, True)
    c.to(7, coil).to(4, bash, "strike", go=22, step=(0.0, 0.9)).mark("hit", c.t - 0.6)
    c.shake(4, 1.0).to(10, S, go=2, step=(0.1, 1.0))
    out.append(c)
    # der Konter aus dem Schildwall: Schild auf, der Hammer fährt darüber hinweg
    c = Clip("konter", WALL, True)
    c.to(4, BACK.but(lh=(9.6, 8.4, -6.6), ledge=(0.78, 0, -0.62), hip=(-0.4, 1.8, 1.0)), "out")
    c.through(6, HEW, THRU.but(hip=(0.6, 2.8, -1.4)), go=6).mark("hit", c.t - 1.9)
    back1(c.hold(2), 11, step=(0.2, 1.0))
    out.append(c)

    # ================================================================== zweite Phase: beide Hände am Stiel
    c = Clip("dreischlag", T)
    c.to(8, B2).hold(1.5)
    c.through(7, MOW2, F2, go=8).mark("hit", c.t - 2.8)
    over2(c, 6, B3.but(fr=(-3.6, 0.6, 14, 0, 0), fl=(3.6, -3.4, 10, 0, 0)), go=4)
    c.through(7, REAP2, F3, go=8).mark("hit", c.t - 3.7)
    round2(c, 7, go=2)
    c.through(6, SMASH2, D2, go=8, step=(0.1, 0.75)).mark("hit", c.t - 0.3)
    c.shake(6, 1.8).hold(5)
    back2(c, 13, step=(0.2, 1.0))
    out.append(c)
    # der Wirbel: wie ein Hammerwerfer, drei volle Drehungen, dann taumelt er
    c = Clip("wirbel", T)
    c.to(10, B2).to(5, EXT2, "in")
    t0 = c.t
    c.spin(42, 3.0, EXT2, ease="io", dance=2.0)
    for k in range(6):
        c.mark("hit", t0 + 7 + k * 5.4)
    c.to(8, EXT2.but(hip=(1.6, 2.4, 0.6), hipr=(6, 14, 6), look=(12, 10, 6), rh=(-7.8, 6.4, -7.4), rup=(-0.90, -0.24, -0.05)), "out", step=(0, 0.9))
    c.to(9, T.but(hip=(-1.4, 2.8, 0.8), hipr=(12, 10, -6), chest=(12, 4, 0), look=(24, -10, -6), rh=(-8.6, 9.0, -8.2), rup=(-0.72, -0.28, -0.62), redge=(0.5, 0.4, -0.76), fr=(-4.4, 2.0, 30, 0, 0)))
    c.to(10, T)
    out.append(c)
    # der Sprung: kauern, abstoßen, über Kopf, aufschlagen (den Flug selbst macht der Server)
    c = Clip("sprung", T)
    c.to(8, B2.but(hip=(0, 6.0, 0.6), hipr=(18, 24, 0), belly=(8, 8, 0), chest=(10, 16, 0), look=(4, 0, 0), rh=(-11.0, 9.4, 1.6), rup=(-0.50, -0.14, 0.85), fr=(-3.8, 2.6, 26, 12, 0), fl=(3.6, -2.6, 8, 8, 0)))
    air = U2.but(hip=(0, -2.6, 0.4), hipr=(4, 14, 0), belly=(-7, 6, 0), chest=(-12, 12, 0), look=(10, 0, 0), rh=(-8.0, -11.4, 0.4), fr=(-3.4, 4.6, 10, 40, 3.6), fl=(3.2, -1.6, 6, 26, 6.4))
    c.mark("jump")
    round2(c, 6, air, step=(0.0, 1.0)).hold(5, air.but(rh=(-8.0, -11.8, 1.0)))
    c.through(5, SMASH2, D2.but(hip=(0, 6.0, -1.4)), step=(0.0, 0.8)).mark("hit", c.t - 0.1)
    c.shake(8, 2.2).hold(6)
    back2(c, 14, step=(0.2, 1.0))
    out.append(c)
    # der Erdspalter: der Hammer pflügt durch den Boden und reißt ihn vor sich auf
    c = Clip("erdspalter", T)
    c.to(12, LOW2).hold(3, LOW2.but(rh=(-11.8, 11.2, 2.0)))
    c.through(8, [(0.42, dict(rh=(-8.0, 11.0, -10.4), rup=(-0.68, 0.44, -0.59), redge=(0.30, -0.55, -0.78))), (1.0, dict(rh=(5.6, -3.0, -12.0), rup=(0.26, -0.82, -0.51), redge=(0.62, -0.25, 0.74)))],
              T.but(hip=(0.6, 0.2, -1.8), hipr=(-5, -24, 0), belly=(-5, -10, 0), chest=(-8, -20, 0), look=(2, 0, 0), relb=(-0.7, 0.0, 0.2), lelb=(0.8, 0.2, 0.2), fr=(-3.4, 3.0, 10, 34, 0), fl=(3.4, -5.0, 8, 0, 0)), go=6).mark("hit", c.t - 4.4)
    c.hold(4).to(12, T, step=(0.2, 1.0))
    out.append(c)

    # ================================================================== Befehle
    c = Clip("befehl", S, True)
    c.to(9, S.but(hip=(0, 0.2, 0.6), hipr=(-3, 12, 0), belly=(-4, 4, 0), chest=(-7, 14, 0), look=(-8, 0, 0), rh=(-9.8, -7.6, -2.8), rup=(-0.18, -0.98, 0.0), redge=(0.2, 0, -1), relb=(-0.8, -0.3, 0.2)))
    c.hold(5).to(5, S.but(hip=(0, 1.6, -1.6), hipr=(9, -8, 0), belly=(4, -4, 0), chest=(7, -14, 0), look=(2, 0, 0), rh=(-7.6, 1.6, -12.4), rup=(0.10, -0.60, -0.79), redge=(0, 0.79, -0.60), relb=(-0.8, 0.0, 0.4),
                          fl=(3.1, -4.4, 6, 0, 0)), "strike", go=0).mark("order", c.t - 1)
    c.hold(6).to(9, S)
    out.append(c)
    c = Clip("befehl2", T)
    c.to(9, T.but(hip=(0, 0.2, 0.6), hipr=(-3, 10, 0), belly=(-5, 2, 0), chest=(-9, 10, 0), look=(-10, 0, 0), rh=(-6.0, -4.6, -9.6), rup=(-0.14, -0.99, -0.02), redge=(0.3, 0, -0.95), relb=(-0.8, -0.3, 0.2), lelb=(1, 0, 0)))
    c.hold(5).to(5, OUT2, "strike").mark("order", c.t - 1)
    back2(c.hold(6), 10)
    out.append(c)

    # ================================================================== die Rüstung bricht
    c = Clip("bruch", S, True)
    knee = S.but(hip=(0, 6.8, 1.4), hipr=(20, 8, 0), belly=(12, 2, 0), chest=(18, 4, 0), look=(34, 0, 0), rh=(-10.8, 11.4, -9.0), rup=(-0.14, -0.99, 0.0), redge=(0.3, 0, -0.95), lh=(9.4, 13.2, -9.4),
                 ledge=(0.55, -0.1, -0.83), fr=(-3.6, 6.4, 20, 46, 0), fl=(3.6, -3.2, 8, 0, 0))
    c.to(8, knee, "out").shake(8, 1.4).hold(8, knee.but(look=(28, 0, 0)))
    c.to(9, S.but(hip=(0, 0.6, 0.4), hipr=(-4, 0, 0), belly=(-10, 0, 0), chest=(-18, 0, 0), look=(-22, 0, 0), rh=(-13.4, 5.2, -2.0), rup=(-0.62, -0.78, 0.05), redge=(0, 0, -1), relb=(-0.6, 0.2, 0.7),
                  lh=(13.0, 3.6, -1.6), ledge=(0.9, 0, -0.4), lelb=(0.6, 0.2, 0.7), fr=(-4.0, 1.6, 26, 0, 0), fl=(4.0, -1.6, 14, 0, 0)), "out").mark("break")
    c.hold(12)
    c.to(12, T)
    c.hidden("shield", 25, 999)
    out.append(c)

    # kniend stützt er sich auf den aufgestellten Hammer; auf dem Thron hält er ihn aufrecht neben sich
    out += common(S, T, dict(rh=(-1.6, 13.6, -14.2), rup=(0, -1, 0.02), redge=(1, 0, -0.1), lgrip=4.4, lhold=1),
                  dict(rh=(-10.6, 11.6, -7.0), rup=(-0.05, -0.99, -0.05), redge=(-0.4, 0, -0.92), lh=(11.0, 7.4, -4.6), ledge=(0.80, 0, -0.60), lup=(0, -1, 0)), bar=True, grace=1.1,
                  droop=dict(rup=(-0.62, 0.10, -0.78), redge=(-0.78, 0, 0.62)), lying=dict(rh=(-12.6, 21.0, -15.6), rup=(-0.72, 0.0, -0.69), redge=(-0.69, 0, 0.72)))
    return out
