"""
Wie der Fuchs kämpft: geduckt, schleichend, immer schräg zum Gegner. Er täuscht an, wirft Sand, verschwindet im Rauch und schießt aus der
Hüfte. In der zweiten Phase liegt links ein langes Messer in der Faust, und er lässt nicht mehr ab.

Die kleine Armbrust hält er wie eine Pistole: ``lup`` = wohin der Griff nach oben zeigt, ``ledge`` = wohin er schießt.
"""
from __future__ import annotations

from .ansgar_moves import CUT
from .common_moves import common
from .kasimir_moves import LIFT, left_hand, pose
from .moves import Clip, breathe, gait
from .rig import Rig

#: geduckt, Falchion tief an der Seite, die Armbrust vor dem Leib
S = Rig(hip=(0, 2.2, 0.4), hipr=(8, 26, 0), belly=(5, 6, 0), chest=(7, 14, 0), look=(3, 0, 0),
        rh=(-10.0, 6.0, -2.2), rup=(-0.46, -0.74, -0.49), redge=(0.2, 0.45, -0.87), relb=(-0.8, 0.3, 0.6),
        lh=(5.4, 7.4, -9.6), lup=(0.10, -0.86, -0.50), ledge=(-0.20, 0.48, -0.85), lelb=(0.8, 0.7, 0.3), fr=(-2.4, 4.0, 46, 0, 0), fl=(1.8, -3.4, 2, 0, 0))
#: noch tiefer, das Messer voran
T = S.but(hip=(0, 3.2, 0.4), hipr=(12, 24, 0), belly=(6, 6, 0), chest=(9, 12, 0), look=(4, 0, 0), rh=(-10.6, 6.4, -1.0), rup=(-0.56, -0.66, 0.50), redge=(-0.1, -0.6, -0.79), lh=(4.6, 7.4, -10.4), lup=(-0.26, -0.40, -0.88),
          ledge=(0, 0.91, -0.41), fr=(-2.6, 4.4, 46, 10, 0), fl=(2.0, -3.8, 2, 0, 0))

COVER = dict(lh=(4.6, 7.6, -10.0), lup=(0.06, -0.92, -0.38), ledge=(-0.1, 0.36, -0.93))
#: rechts oben ausgeholt
RB = S.but(hip=(-0.4, 2.0, 0.8), hipr=(5, 34, 0), belly=(3, 10, 0), chest=(4, 20, -2), look=(3, -2, 0), rh=(-10.8, 1.0, 0.4), rup=(-0.58, -0.62, 0.53), redge=(-0.5, -0.1, -0.86), relb=(-0.6, 0.0, 0.8), **COVER, fr=(-2.4, 3.8, 46, 0, 0))
#: durch, nach links; die Linke zieht zurück
LB = S.but(hip=(0.5, 2.2, -0.4), hipr=(8, -26, 0), belly=(4, -10, 0), chest=(6, -22, 2), look=(4, 4, 0), lh=(10.6, 6.4, -2.0), lup=(0.20, -0.90, -0.38), ledge=(0.35, 0.36, -0.86), lelb=(0.6, 0.2, 0.7),
           rh=(-4.6, 7.6, -10.0), rup=(0.10, -0.56, -0.82), redge=(0, 0.82, -0.56), relb=(-0.7, 0.7, 0.2), fr=(-2.2, 2.8, 20, 24, 0), fl=(2.0, -4.2, 6, 0, 0))
#: für den Rückhieb: das Falchion vor der linken Schulter
XB = LB.but(rh=(3.8, 1.4, -10.6), rup=(0.62, -0.68, 0.38), redge=(0.4, 0, -0.9), relb=(-0.8, 0.1, 0.2))
#: die Armbrust im Anschlag, der Leib dahinter
AIM = S.but(hip=(0, 2.0, 0.6), hipr=(4, 34, 0), belly=(2, 8, 0), chest=(3, 22, 0), look=(1, 0, -4), rh=(-10.8, 8.4, 0.6), rup=(-0.50, -0.30, 0.81), redge=(-0.3, -0.7, -0.6), lh=(2.0, 0.6, -14.0), lup=(0, -1, 0), ledge=(0, 0, -1),
            lelb=(0.9, 0.4, 0.2), fr=(-2.4, 4.4, 48, 0, 0), fl=(1.6, -4.0, 0, 0, 0))
KICK = AIM.but(hip=(0, 1.6, 1.4), chest=(-3, 22, 0), lh=(2.4, -0.8, -12.6), lup=(0, -0.94, 0.34), ledge=(0, -0.34, -0.94))

BACKCUT = [(0.45, dict(rh=(-1.6, 2.8, -13.4), rup=(0.10, -0.52, -0.85), redge=(-0.80, 0.42, -0.42))), (0.72, dict(rh=(-8.6, 4.6, -11.0), rup=(-0.62, -0.38, -0.69), redge=(-0.72, 0.0, 0.69))),
           (1.0, dict(rh=(-12.6, 4.6, -3.0), rup=(-0.82, -0.40, 0.40), redge=(0.40, 0.05, 0.91)))]


def cut(c: Clip, ticks: float, R: Rig, left: bool = False, **kw) -> Clip:
    if left:
        return c.through(ticks, left_hand(CUT) + [LIFT, (1.0, pose(R))], R, **kw)
    return c.through(ticks, CUT + [(1.0, dict(lh=R.lh, lup=R.lup, ledge=R.ledge))], R, **kw)


def full(R: Rig) -> dict:
    return {**pose(R), "lh": R.lh, "lup": R.lup, "ledge": R.ledge}


def back(c: Clip, ticks: float, R: Rig = S, **kw) -> Clip:
    return c.through(ticks, [LIFT, (1.0, pose(R))], R, ease="io", **kw)


def clips() -> list[Clip]:
    out = [breathe("steht", S, 54, amp=0.8, weapon=0.8, weight=1.2), breathe("steht2", T, 34, amp=1.5, weapon=1.0, weight=1.5)]
    for q, B, ln in (("", S, 1.0), ("2", T, 1.4)):
        out.append(gait("geht" + q, B.but(hipr=(B.hipr[0], 12, 0), chest=(B.chest[0], 8, 0)), 19, 26, width=1.8, lift=2.6, bob=0.6, sway=0.8, roll=2.6, twist=8, lean=2 * ln, carry=0.5))
        out.append(gait("weicht" + q, B, 17, 22, width=1.8, back=True, lift=2.2, bob=0.5, sway=0.6, roll=2.0, twist=5, lean=1, carry=0.4))
        for n, sd in (("links", 1), ("rechts", -1)):
            out.append(gait(n + q, B, 16, 22, side=sd, width=2.4, lift=2.2, bob=0.5, roll=1.2, twist=3, lean=3, carry=0.3))
        out.append(gait("rennt" + q, B.but(hipr=(18, 8, 0), belly=(7, 2, 0), chest=(9, 4, 0), look=(2, 0, 0), rh=(-9.6, 9.0, 1.2), rup=(-0.42, 0.02, 0.91), redge=(0, 0.95, -0.05), lh=(9.0, 8.4, -3.0), lup=(0.2, -0.80, -0.56) if not q else (0.40, -0.30, -0.86),
                                           ledge=(0, 0.56, -0.8) if not q else (0, 0.86, -0.3)),
                        10, 45, width=1.6, lift=4.6, bob=1.2, sway=0.5, roll=2.6, twist=11, lean=7, carry=0.9, plant=0.43, float_=1.4))

    # ================================================================== erste Phase
    c = Clip("doppelhieb", S)
    cut(c.to(5, RB), 4.8, XB, go=7).mark("hit", c.t - 2.0)
    c.through(4.8, [(0.35, dict(rh=(3.0, 2.0, -11.6), rup=(0.50, -0.76, -0.10), redge=(-0.2, 0.2, -0.95)))] + BACKCUT[1:], RB.but(hipr=(8, 26, 0), hip=(-0.4, 2.4, -0.4), fr=(-2.4, -2.6, 26, 0, 0), fl=(2.0, 2.6, 16, 14, 0)), go=7).mark("hit", c.t - 2.0)
    c.to(8, S, step=(0.2, 1.0))
    out.append(c)
    # der Bolzen: anlegen, zielen, schießen, nachladen
    c = Clip("bolzen", S)
    c.to(7, AIM).hold(5).mark("shoot")
    c.to(2, KICK, "snap").to(5, AIM.but(lh=(3.4, 2.6, -12.0)), "io")
    c.to(8, S.but(hip=(0, 2.4, 0.4), look=(18, 6, 0), lh=(3.6, 7.8, -10.4), lup=(0.0, -0.96, -0.28), ledge=(-0.3, 0.26, -0.92), rh=(-8.0, 9.4, -7.4), rup=(-0.84, -0.42, -0.34), redge=(0.3, 0.1, -0.95)))
    c.to(7, S)
    c.hidden("bolt", 12.0, 24.0)
    out.append(c)
    # der Rückschuss: ein Satz zurück, im Flug der Schuss
    c = Clip("rueckschuss", S)
    c.to(3, S.but(hip=(0, 4.0, 0.4), hipr=(12, 26, 0)))
    c.mark("dash").to(6, AIM.but(hip=(0, 0.4, 1.2), hipr=(-6, 30, 0), belly=(-3, 6, 0), chest=(-4, 20, 0), fr=(-2.4, 2.6, 40, 30, 2.4), fl=(1.8, -1.6, 4, 30, 3.0)), "io", go=-52, air=6.0).mark("shoot", c.t - 0.5)
    c.to(2, KICK.but(hip=(0, 2.6, 1.6)), "snap").to(9, S)
    c.hidden("bolt", 8.5, 17.0)
    out.append(c)
    # Sand in die Augen: unter dem Arm hervor geworfen
    c = Clip("sand", S)
    c.to(5, S.but(hip=(0.4, 5.0, -0.4), hipr=(18, -16, 0), belly=(9, -6, 0), chest=(12, -14, 0), look=(6, 0, 0), rh=(-10.6, 8.0, 0.6), rup=(-0.56, -0.40, 0.72), redge=(-0.3, -0.7, -0.6), lh=(8.6, 17.4, -6.4), lup=(0.4, -0.6, 0.7), ledge=(0, 0.7, -0.7),
                  lelb=(0.8, 0.1, 0.5), fr=(-2.4, 3.4, 30, 24, 0), fl=(2.2, -4.4, 6, 0, 0)))
    c.to(3.5, S.but(hip=(0, 1.4, -1.8), hipr=(6, 30, 0), belly=(1, 10, 0), chest=(0, 24, 0), look=(2, 0, 0), rh=(-10.6, 5.4, 1.4), rup=(-0.52, -0.52, 0.68), redge=(-0.3, -0.6, -0.7), lh=(3.0, 1.4, -14.2), lup=(0.1, -0.92, 0.36), ledge=(0, -0.36, -0.93),
                    lelb=(0.9, 0.2, 0.2), fl=(1.8, -5.0, 2, 0, 0)), "strike", go=6).mark("throw", c.t - 1.0)
    c.hold(1.5).to(8, S, step=(0.1, 1.0))
    out.append(c)
    # der Rauch: eine Kugel vor die Füße, dann ist er fort (der Server versetzt ihn)
    for q, B in (("", S), ("2", T)):
        c = Clip("rauch" + q, B)
        c.to(4, B.but(hip=(0, 0.8, 0.4), hipr=(-2, 20, 0), chest=(-5, 14, 0), look=(4, 0, 0), lh=(8.0, -5.4, -6.0), lup=(0, -0.9, 0.4), ledge=(0, -0.4, -0.9), lelb=(0.8, -0.2, 0.3)), "out")
        c.to(2.5, B.but(hip=(0, 5.2, -0.6), hipr=(18, 6, 0), belly=(9, 0, 0), chest=(12, -4, 0), look=(12, 0, 0), lh=(5.0, 12.4, -11.0), lup=(0, -0.4, -0.9), ledge=(0, 0.9, -0.4), lelb=(0.9, 0.2, 0.2)), "in").mark("smoke", c.t - 0.4)
        c.hold(5).mark("vanish", c.t - 2.0).to(7, B)
        out.append(c)
    # aus dem Hinterhalt: Er taucht auf und schneidet
    c = Clip("hinterhalt", S)
    c.to(3, RB.but(hip=(0, 4.4, 0.8)))
    cut(c, 4.2, LB, go=14).mark("hit", c.t - 1.8)
    back(c, 8, step=(0.1, 1.0))
    out.append(c)
    # der Feger: tief unter dem Schild hindurch an die Beine
    c = Clip("feger", S)
    c.to(5, S.but(hip=(-0.4, 6.4, 1.4), hipr=(18, 36, 0), belly=(8, 10, 0), chest=(10, 18, 0), look=(-4, -4, 0), rh=(-12.0, 12.4, -0.6), rup=(-0.66, 0.10, 0.74), redge=(-0.74, 0.1, -0.66), relb=(-0.8, 0.0, 0.5), **{**COVER, "lh": (5.0, 9.6, -9.6)},
                  fr=(-2.8, 4.6, 44, 30, 0), fl=(2.0, -3.0, 4, 0, 0)))
    c.through(5, [(0.45, dict(rh=(-10.0, 14.2, -9.4), rup=(-0.86, 0.22, -0.46), redge=(0.46, 0, -0.88))), (0.74, dict(rh=(-1.4, 14.0, -13.2), rup=(-0.04, 0.26, -0.96), redge=(0.99, 0, -0.04))), (1.0, dict(rh=(5.4, 13.2, -11.0), rup=(0.80, 0.14, -0.58), redge=(0.58, 0, 0.81)))],
              S.but(hip=(0.6, 6.2, -1.0), hipr=(18, -26, 0), belly=(8, -10, 0), chest=(10, -20, 0), look=(-2, 0, 0), lh=(10.8, 8.0, -1.6), lup=(0.2, -0.9, -0.38), ledge=(0.35, 0.36, -0.86), lelb=(0.6, 0.2, 0.7), fr=(-2.6, 3.4, 16, 34, 0), fl=(2.6, -5.4, 8, 0, 0)), go=10).mark("hit", c.t - 2.0)
    back(c.hold(1), 9, step=(0.2, 1.0))
    out.append(c)
    # die Finte: rechts angesetzt, von links geschlagen
    c = Clip("finte", S)
    c.to(4, RB).to(2.4, RB.but(hipr=(4, 16, 0), chest=(4, 8, 0), rh=(-9.6, -0.6, -7.6), rup=(-0.44, -0.80, -0.40), redge=(0.1, 0.4, -0.9)), "out")
    c.through(4.4, [(0.5, dict(rh=(-4.4, 1.0, -12.0), rup=(0.06, -0.95, -0.30), redge=(0.3, 0.28, -0.91))), (1.0, pose(XB))], XB, ease="io", go=4)
    c.through(4.6, [(0.35, dict(rh=(3.0, 2.0, -11.6), rup=(0.50, -0.76, -0.10), redge=(-0.2, 0.2, -0.95)))] + BACKCUT[1:], RB.but(hipr=(8, 26, 0), hip=(-0.4, 2.4, -0.4)), go=10).mark("hit", c.t - 2.0)
    c.to(8, S, step=(0.2, 1.0))
    out.append(c)

    # ================================================================== zweite Phase: Falchion und Messer
    RB2, LB2 = RB.but(lh=T.lh, lup=T.lup, ledge=T.ledge, hip=(-0.4, 2.8, 0.6)), LB.but(lh=(10.8, 2.0, 0.4), lup=(0.52, -0.68, 0.52), ledge=(0.5, -0.1, -0.86), lelb=(0.6, 0.0, 0.8), hip=(0.4, 2.8, -0.2))
    c = Clip("doppelzahn", T)
    c.to(3.5, RB2)
    feet = [((-2.2, 2.8, 20, 24, 0), (2.0, -4.2, 6, 0, 0)), ((-2.2, -3.4, 24, 0, 0), (1.8, 2.6, 14, 22, 0))]
    for i in range(4):
        fr, fl = feet[i % 2]
        R = (RB2 if i % 2 else LB2).but(fr=fr, fl=fl)
        if i % 2:
            c.through(4, left_hand(CUT) + [LIFT, (1.0, pose(R))], R, go=8)
        else:
            c.through(4, CUT + left_hand([LIFT]) + [(1.0, dict(lh=R.lh, lup=R.lup, ledge=R.ledge))], R, go=8)
        c.mark("hit", c.t - 1.7)
    c.to(8, T, step=(0.2, 1.0))
    out.append(c)
    # der Genickstich: um ihn herum, und von hinten zu
    c = Clip("genickstich", T)
    c.to(4, T.but(hip=(0, 5.0, 0.8), hipr=(18, 20, 0), chest=(10, 10, 0)))
    c.mark("dash").to(6, T.but(hip=(0, 3.6, -1.0), hipr=(20, 10, -8), belly=(7, 2, 0), chest=(10, 6, 0), rh=(-10.6, 7.6, 1.4), rup=(-0.50, -0.20, 0.84), redge=(0, 0.95, 0.2), lh=(8.8, 5.6, -4.6), lup=(0.10, -0.10, -0.99), ledge=(0, 0.99, -0.1), lelb=(0.7, 0.0, 0.7),
                               fr=(-2.4, 5.4, 20, 44, 1.6), fl=(2.0, -5.4, 4, 0, 1.0)), "io", go=0)
    c.to(3, T.but(hip=(0, 2.4, -3.0), hipr=(12, 22, 0), belly=(4, 8, 0), chest=(6, 22, 0), look=(3, 0, 0), lh=(3.0, 1.8, -14.2), lup=(-0.06, 0.06, -0.99), ledge=(0, 0.99, 0.06), lelb=(0.9, 0.1, 0.3), rh=(-10.6, 4.6, -0.4), rup=(-0.50, -0.70, 0.50),
                  redge=(-0.4, -0.3, -0.86), fr=(-2.4, 4.4, 36, 20, 0), fl=(1.6, -6.0, 0, 0, 0)), "strike", go=10).mark("hit", c.t - 0.8)
    cut(c, 5, LB2, go=6).mark("hit", c.t - 2.0)
    back(c, 8, T, step=(0.1, 1.0))
    out.append(c)
    # der Messerfächer: drei Wurfmesser aus dem Mantel
    c = Clip("messerwurf", T)
    c.to(5, T.but(hip=(0, 2.6, 1.0), hipr=(6, -14, 0), belly=(3, -8, 0), chest=(5, -18, 0), look=(3, 0, 0), lh=(-1.6, 7.4, -9.6), lup=(-0.70, -0.40, -0.58), ledge=(-0.5, 0.8, 0.0), lelb=(0.9, 0.5, 0.0), rh=(-10.8, 8.4, -1.6), rup=(-0.60, -0.50, 0.62)))
    c.to(3, T.but(hip=(0, 2.0, -1.4), hipr=(8, 30, 0), belly=(3, 10, 0), chest=(4, 24, 0), look=(2, 0, 0), lh=(9.6, 1.6, -11.0), lup=(0.52, -0.30, -0.80), ledge=(0.6, 0.6, 0.5), lelb=(0.8, 0.3, 0.3), rh=(-10.8, 5.6, 1.0), rup=(-0.52, -0.52, 0.68),
                  redge=(-0.3, -0.6, -0.7), fl=(2.0, -5.0, 2, 0, 0)), "strike", go=4).mark("throw", c.t - 1.2)
    c.hold(2).to(8, T, step=(0.1, 1.0))
    out.append(c)
    # die Wirbelklinge: eine flache Drehung, beide Klingen draußen
    c = Clip("wirbelklinge", T)
    c.to(4, RB2.but(hip=(0, 4.2, 0.4)))
    wide = T.but(hip=(0, 3.4, 0), hipr=(6, 0, 0), belly=(2, 0, 0), chest=(2, 0, 0), look=(3, 0, 0), rh=(-12.6, 4.4, -2.6), rup=(-0.94, -0.12, -0.32), redge=(0.32, 0, -0.95), lh=(12.4, 5.4, -2.4), lup=(0.94, -0.10, -0.32), ledge=(-0.32, 0, 0.95),
                 relb=(-0.3, 0.6, 0.4), lelb=(0.3, 0.6, 0.4), fr=(-2.0, 1.0, 14, 20, 0), fl=(1.8, -0.8, 8, 20, 0))
    t0 = c.t
    c.spin(14, 2.0, wide, go=30, dance=1.6)
    for k in range(4):
        c.mark("hit", t0 + 3.6 + k * 2.7)
    c.to(9, T, step=(0.0, 1.0))
    out.append(c)
    # der Sprungschnitt: über ihn hinweg
    c = Clip("sprungschnitt", T)
    c.to(5, RB2.but(hip=(0, 6.0, 0.6), hipr=(18, 24, 0), belly=(8, 6, 0), chest=(9, 12, 0), look=(-2, 0, 0)))
    c.mark("jump").to(6, T.but(hip=(0, -2.0, 0.2), hipr=(10, 10, 0), belly=(-4, 4, 0), chest=(-8, 8, 0), look=(20, 0, 0), rh=(-9.4, -7.0, -1.4), rup=(-0.36, -0.70, 0.62), redge=(0, -0.66, -0.75), relb=(-0.8, -0.3, 0.2),
                               lh=(9.4, -4.0, -4.0), lup=(0.2, 0.3, -0.93), ledge=(0, -0.93, -0.3), lelb=(0.8, -0.2, 0.3), fr=(-2.0, 3.6, 14, 50, 4.6), fl=(1.8, -1.0, 6, 40, 5.4)), "out", step=(0.0, 1.0)).hold(2)
    c.through(4.4, [(0.42, dict(rh=(-8.6, -7.6, -7.4), rup=(-0.14, -0.90, -0.42), redge=(0, 0.42, -0.90))), (1.0, dict(rh=(-4.4, 9.8, -13.0), rup=(0.06, 0.24, -0.97), redge=(0, 0.97, 0.24), lh=(6.0, 9.8, -12.4), lup=(-0.05, 0.62, -0.78), ledge=(0, -0.78, -0.62)))],
              T.but(hip=(0, 5.4, -1.8), hipr=(18, 0, 0), belly=(8, 0, 0), chest=(10, 0, 0), look=(10, 0, 0), relb=(-0.9, 0.0, 0.3), lelb=(0.9, 0.0, 0.3), fr=(-2.4, 5.0, 18, 40, 0), fl=(2.0, -5.0, 6, 0, 0)), go=8, step=(0.0, 0.8)).mark("hit", c.t - 0.4)
    c.shake(4, 1.0).hold(2).to(10, T, step=(0.2, 1.0))
    out.append(c)

    # ================================================================== Befehle: ein Wink mit der Klinge
    for q, B in (("", S), ("2", T)):
        c = Clip("befehl" + q, B)
        c.to(7, B.but(hip=(0, 0.8, 0.6), hipr=(0, 20, 0), belly=(-1, 4, 0), chest=(-3, 12, 0), look=(-4, 0, 0), rh=(-10.4, -4.6, -2.6), rup=(-0.30, -0.95, 0.0), redge=(0.2, 0, -0.98), relb=(-0.8, -0.2, 0.3)))
        c.hold(4)
        c.to(4, B.but(hip=(0, 2.2, -1.4), hipr=(10, 4, 0), chest=(6, -6, 0), look=(2, 0, 0), rh=(-6.8, 1.6, -12.4), rup=(0.10, -0.32, -0.94), redge=(0, 0.94, -0.32), relb=(-0.8, 0.0, 0.4), fl=(1.8, -4.6, 2, 0, 0)), "strike").mark("order", c.t - 1)
        c.hold(6).to(8, B)
        out.append(c)

    # ================================================================== der Mantel reißt: Kapuze ab, die Armbrust fliegt fort, das Messer kommt
    c = Clip("bruch", S)
    c.to(7, S.but(hip=(0, 6.8, 1.0), hipr=(20, 10, 0), belly=(12, 0, 0), chest=(16, 0, 0), look=(34, 0, 0), rh=(-9.0, 12.6, -8.6), rup=(-0.36, 0.26, -0.90), redge=(0, -0.8, -0.55), lh=(8.2, 11.8, -9.0), lup=(0.2, -0.8, -0.5), ledge=(0, 0.5, -0.86),
                  fr=(-2.4, 6.0, 22, 44, 0), fl=(2.0, -3.4, 4, 0, 0)), "out")
    c.shake(7, 0.9).hold(6)
    c.to(5, S.but(hip=(0, 2.0, 0), hipr=(4, -10, 0), belly=(0, -4, 0), chest=(0, -10, 0), look=(4, 0, 0), rh=(-12.0, 5.0, -2.0), rup=(-0.64, -0.60, 0.48), redge=(-0.3, -0.5, -0.8), lh=(12.6, 5.4, -4.0), lup=(0.4, -0.86, -0.3), ledge=(0.8, 0.2, -0.5)), "strike").mark("break", c.t - 2)
    c.to(5, T.but(hip=(0, 2.6, 0.2), chest=(8, -4, 0), look=(6, 0, 0), lh=(6.8, 12.0, 1.6), lup=(0.1, -0.7, -0.7), ledge=(0, 0.7, -0.7), lelb=(0.8, 0.0, 0.6)))
    c.to(8, T)
    c.hidden("crossbow", 22, 999)
    out.append(c)
    out += common(S, T, dict(rh=(-8.4, 12.4, -8.8), rup=(-0.30, 0.34, -0.89), redge=(0, -0.89, -0.34), lhold=0.0, lh=(6.6, 11.6, -8.4), lup=(0.20, 0.10, -0.97), ledge=(0, -0.97, -0.10)),
                  dict(rh=(-10.4, 10.0, -7.2), rup=(-0.20, 0.30, -0.93), redge=(0, -0.93, -0.30), lh=(8.8, 9.4, -7.4), lup=(0.0, -0.98, -0.2), ledge=(-0.3, 0.2, -0.93)), grace=0.9)
    return out


__all__ = ["S", "T", "clips"]
