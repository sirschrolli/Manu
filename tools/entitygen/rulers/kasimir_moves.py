"""
Wie Fürst Kasimir sich bewegt: federnd, mit Schwung und viel Eitelkeit. Die Doppelklinge steht nie still – sie dreht sich vor ihm wie
ein Rad, trifft mit dem einen Ende und gleich darauf mit dem anderen. In der zweiten Phase springt sie auseinander: zwei Klingen,
Schlag auf Schlag.
"""
from __future__ import annotations

from .common_moves import common
from .morwen_moves import _twin
from .moves import Clip, breathe, gait
from .rig import Rig

S = Rig(hip=(0, 1.0, 0.2), hipr=(2, 18, 0), belly=(1, 5, 0), chest=(1, 10, 0), look=(3, 0, 0),
        rh=(-3.8, 6.4, -6.4), rup=(-0.66, -0.72, -0.20), redge=(0.2, 0.1, -0.97), relb=(-0.9, 0.3, 0.4), lgrip=-4.4, lhold=1, lelb=(0.8, 0.6, 0.2),
        fr=(-2.8, 3.2, 26, 0, 0), fl=(2.2, -2.8, 4, 0, 0))
#: zweite Phase: zwei Klingen, die linke tief vorn, die rechte über der Schulter
T = Rig(hip=(0, 1.5, 0.2), hipr=(5, 20, 0), belly=(2, 5, 0), chest=(3, 10, 0), look=(4, 0, 0),
        rh=(-8.0, 3.4, -1.8), rup=(-0.12, -0.78, 0.40), redge=(0.2, -0.4, -0.9), relb=(-0.9, 0.2, 0.5),
        lh=(5.6, 8.2, -7.4), lup=(-0.14, -0.44, -0.88), ledge=(0, 0.88, -0.44), lelb=(0.8, 0.6, 0.2), fr=(-2.8, 3.6, 28, 0, 0), fl=(2.2, -3.0, 4, 0, 0))


def clips() -> list[Clip]:
    out = [breathe("steht", S, 52, amp=1.0, weapon=1.0, weight=1.0), breathe("steht2", T, 38, amp=1.5, weapon=1.0, weight=1.2)]
    for q, B, ln in (("", S, 1.0), ("2", T, 1.3)):
        out.append(gait("geht" + q, B.but(hipr=(B.hipr[0], 6, 0), chest=(B.chest[0], 4, 0)), 20, 28, width=2.0, lift=2.6, bob=1.1, sway=0.9, roll=3.4, twist=9, lean=3 * ln, carry=0.8))
        out.append(gait("weicht" + q, B, 20, 22, width=2.0, back=True, lift=2.2, bob=0.8, sway=0.7, roll=2.5, twist=6, lean=1, carry=0.6))
        for n, sd in (("links", 1), ("rechts", -1)):
            out.append(gait(n + q, B, 20, 22, side=sd, width=2.6, lift=2.2, bob=0.8, roll=1.5, twist=4, lean=2, carry=0.4))
    run = S.but(hipr=(13, 6, 0), belly=(4, 2, 0), chest=(6, 4, 0), rh=(-7.4, 8.6, 0.0), rup=(-0.16, -0.30, -0.94), redge=(0, 0.94, -0.3), lhold=0.0, lh=(7.6, 7.4, -3.0), lup=(0, 0, -1))
    out.append(gait("rennt", run, 11, 46, width=1.8, lift=4.6, bob=1.5, sway=0.5, roll=3, twist=11, lean=5, carry=1.4, plant=0.44, float_=1.4))
    run2 = T.but(hipr=(14, 6, 0), belly=(4, 2, 0), chest=(7, 4, 0), rh=(-8.0, 9.4, 2.2), rup=(-0.35, 0.1, 0.93), redge=(0, 0.93, -0.1), lh=(8.0, 9.4, 2.2), lup=(0.35, 0.1, 0.93), ledge=(0, 0.93, -0.1))
    out.append(gait("rennt2", run2, 11, 46, width=1.8, lift=4.6, bob=1.5, sway=0.5, roll=3, twist=11, lean=5, carry=0.8, plant=0.44, float_=1.4))

    r0 = S.but(hip=(-0.6, 1.8, 1.4), hipr=(3, 36, 0), belly=(1, 12, 0), chest=(0, 24, -3), look=(3, -4, 0), rh=(-6.0, 4.2, -0.4), rup=(-0.70, -0.66, 0.28), redge=(-0.3, -0.1, -0.95), lgrip=-4.6,
               relb=(-0.6, 0.0, 0.8), lelb=(0.6, 0.7, 0.0), fr=(-3.0, 4.0, 40, 0, 0), fl=(2.2, -3.0, 4, 0, 0))
    r1 = S.but(hip=(0.8, 1.8, -1.0), hipr=(7, -24, 0), belly=(3, -10, 0), chest=(6, -20, 3), look=(4, 2, 0), lgrip=-4.6, relb=(-0.6, 0.4, 0.4), lelb=(0.9, 0.4, 0.3), fr=(-2.4, 2.8, 6, 30, 0),
               fl=(2.6, -4.6, 8, 0, 0))

    # ================================================================== erste Phase: die Doppelklinge
    # erst das eine Ende, dann das andere – eine einzige Drehung
    c = Clip("doppelschlag", S)
    c.to(6, r0)
    c.swing(6, -168, axis=(0.36, 1, 0.24), body=r1, center=(-0.6, 5.0, -2.6), reach=0.10, go=7, shift=(0.2, 0.4, -1.4)).mark("hit", c.t - 3.2)
    c.swing(6, -176, axis=(-0.30, 1, 0.20), body=r0.but(hipr=(6, 10, 0), chest=(5, 8, 0), belly=(3, 4, 0), hip=(0, 1.8, -0.8), fr=(-2.6, 1.6, 16, 0, 0)), center=(0.2, 5.4, -4.4), reach=0.06, go=7,
            shift=(-1.4, 0.2, 0), ease="out").mark("hit", c.t - 4.0)
    c.to(10, S, step=(0.2, 1.0))
    out.append(c)
    # das Rad: er treibt es vor sich her, Pfeile prallen daran ab
    hub = S.but(hip=(0, 1.6, -0.4), hipr=(6, 8, 0), belly=(2, 2, 0), chest=(4, 8, 0), look=(3, 0, 0), rh=(-2.6, 4.6, -10.4), rup=(-0.98, -0.05, -0.10), redge=(-0.1, 0, -1), lhold=0.0, lh=(9.6, 6.6, 1.6),
                lup=(0.2, 0, -1), lelb=(0.6, 0.2, 0.7), relb=(-0.9, 0.4, 0.2), fr=(-2.6, 3.6, 24, 0, 0), fl=(2.2, -3.6, 4, 0, 0))
    c = Clip("rad", S)
    c.to(7, hub)
    t0 = c.t
    step = 7.5
    for k in range(5):                                                             # fünf Schritte, je eine und eine halbe Drehung
        a, b = ((-2.4, -2.4, 18, 0, 0), (2.4, 3.2, 10, 20, 0)) if k % 2 == 0 else ((-2.6, 3.2, 24, 20, 0), (2.2, -2.8, 4, 0, 0))
        c.swing(step, 540, axis=(0.05, 0.10, 1), body=hub.but(fr=a, fl=b, hip=(0, 1.6 + 0.3 * (k % 2), -0.4), chest=(4, 8 - 6 * (k % 2), 0)), center=hub.rh, ease="lin", go=15, step=(0.0, 0.85))
        c.mark("hit", t0 + step * k + 3.6)
    c.to(11, S, step=(0.2, 1.0))
    out.append(c)
    # der Stich
    c = Clip("stich", S)
    c.to(7, S.but(hip=(-0.4, 2.2, 2.4), hipr=(-2, 34, 0), belly=(0, 10, 0), chest=(-2, 26, 0), look=(3, -4, 0), rh=(-5.6, 5.0, 2.4), rup=(0.06, -0.06, -1), redge=(0, 1, -0.06), lgrip=4.6,
                  relb=(-0.6, 0.0, 0.8), lelb=(0.6, 0.5, 0.1), fr=(-2.8, 4.6, 40, 0, 0), fl=(2.0, -2.2, 0, 10, 0)))
    c.hold(1.5)
    c.to(4, S.but(hip=(0, 3.0, -3.6), hipr=(16, -14, 0), belly=(6, -6, 0), chest=(10, -20, 0), look=(4, 0, 0), rh=(-2.4, 4.0, -13.0), rup=(0.03, -0.02, -1), redge=(0, 1, 0), lgrip=-5.2, lhold=1,
                  relb=(-0.8, 0.4, 0.3), lelb=(0.8, 0.5, 0.4), fr=(-2.6, 6.6, 22, 36, 0), fl=(2.0, -7.2, 2, 0, 0)), "strike", go=14, step=(0.0, 0.9)).mark("hit", c.t - 1.0)
    c.hold(3).to(10, S, step=(0.1, 1.0))
    out.append(c)
    # der Sprungwirbel: hoch, zweimal herum, die Klinge waagrecht
    flat = S.but(hip=(0, 0.0, 0), hipr=(4, 0, 0), chest=(2, 0, 0), look=(4, 0, 0), rh=(-1.2, 5.0, -7.2), rup=(-1, -0.06, -0.02), redge=(0, 0, -1), lgrip=-4.6, relb=(-1, 0.3, 0.3), lelb=(1, 0.3, 0.3),
                 fr=(-2.4, 2.4, 10, 40, 1.6), fl=(2.0, -0.4, 6, 30, 3.0))
    c = Clip("sprungwirbel", S)
    c.to(7, r0.but(hip=(0, 5.4, 0.4), hipr=(16, 24, 0), belly=(6, 6, 0), chest=(8, 14, 0), rh=(-4.6, 9.6, -4.6), rup=(-0.98, -0.10, 0.10), redge=(-0.1, 0, -1)))
    c.mark("jump").spin(15, 2.0, flat, ease="io", go=22, dance=0.0, air=13.0)
    c.mark("hit", c.t - 11).mark("hit", c.t - 7.5).mark("hit", c.t - 4)
    c.to(4, S.but(hip=(0, 5.0, -0.4), hipr=(16, 6, 0), belly=(6, 0, 0), chest=(8, 0, 0), look=(4, 0, 0), rh=(-3.0, 9.4, -7.6), rup=(-0.96, 0.10, -0.24), redge=(-0.2, 0, -1)), "out").to(10, S)
    out.append(c)
    # der Feger: tief, man muss darüberspringen
    deep = S.but(hip=(-0.4, 6.6, 0.8), hipr=(16, 30, 0), belly=(6, 10, 0), chest=(8, 20, 0), look=(-2, -4, 0), rh=(-6.6, 14.4, -0.6), rup=(-0.86, 0.30, 0.36), redge=(-0.3, 0, -0.9), lgrip=-4.4,
                 fr=(-3.4, 4.6, 36, 30, 0), fl=(2.8, -4.4, 10, 0, 0))
    c = Clip("feger", S)
    c.to(8, deep).hold(1.5)
    c.swing(7, -206, axis=(0.03, 1, -0.05), body=deep.but(hipr=(18, -26, 0), belly=(6, -10, 0), chest=(10, -20, 0), look=(0, 2, 0), hip=(0.6, 6.4, -0.8), fr=(-2.6, 4.0, 10, 40, 0)), center=(-0.4, 14.6, -1.0), reach=0.20,
            go=5, shift=(0, 1.4, 0)).mark("hit", c.t - 3.5)
    c.to(12, S, step=(0.2, 1.0))
    out.append(c)
    # Befehl
    up = S.but(hip=(0, 0.2, 0.4), hipr=(-3, 10, 0), belly=(-4, 2, 0), chest=(-9, 12, 0), look=(-10, 0, 0), rh=(-6.4, -7.0, -2.0), rup=(-0.99, -0.10, 0.0), redge=(0, 0, -1), lhold=0.0, lh=(7.0, 9.6, 0.4),
               lup=(0.2, 0, -1), relb=(-0.8, 0.0, 0.3))
    c = Clip("befehl", S)
    c.to(7, up).swing(9, 540, axis=(0, 1, 0), body=up, center=up.rh, ease="io")
    c.to(5, S.but(hip=(0, 1.6, -1.4), hipr=(8, -10, 0), chest=(6, -16, 0), look=(2, 0, 0), rh=(-3.8, 1.0, -11.2), rup=(-0.03, -0.10, -1), redge=(0, 1, -0.1), lhold=0.0, lh=(7.4, 9.0, 0.6), lup=(0.2, 0, -1),
                          fl=(2.2, -4.6, 4, 0, 0)), "strike").mark("order", c.t - 1.5)
    c.hold(6).to(9, S)
    out.append(c)

    # ================================================================== zweite Phase: zwei Klingen
    ra = T.but(hip=(-0.5, 1.8, 0.6), hipr=(4, 32, 0), belly=(2, 10, 0), chest=(2, 22, -3), rh=(-9.4, 1.8, 2.6), rup=(-0.50, -0.66, 0.56), redge=(-0.5, -0.1, -0.86), relb=(-0.6, 0.0, 0.8), fr=(-2.8, 3.8, 36, 0, 0))
    la = T.but(hip=(0.5, 1.8, 0.4), hipr=(4, -30, 0), belly=(2, -10, 0), chest=(2, -24, 3), look=(4, 4, 0), lh=(9.4, 1.8, 2.0), lup=(0.50, -0.66, 0.56), ledge=(0.5, -0.1, -0.86), lelb=(0.6, 0.0, 0.8),
               rh=(-4.8, 8.4, -6.6), rup=(0.10, -0.50, -0.86), redge=(0, 0.86, -0.5), fr=(-2.4, 2.4, 14, 20, 0), fl=(2.6, -3.6, 10, 0, 0))
    c = Clip("zwilling", T)
    c.to(6, ra)
    k = dict(deg=-156, axis=(0.30, 1, 0.20), center=(-1.6, 3.4, 0.2), reach=0.16, shift=(0.4, 1.6, 0))
    kl = dict(deg=156, axis=(0.30, -1, -0.20), center=(1.6, 3.4, 0.2), reach=0.16, shift=(-0.4, 1.6, 0))
    kl = dict(deg=156, axis=(-0.30, 1, 0.20), center=(1.6, 3.4, 0.2), reach=0.16, shift=(-0.4, 1.6, 0))
    c.arcs(5, la, r=k, go=8).mark("hit", c.t - 2.4)
    c.arcs(5, ra.but(fr=(-2.4, -1.0, 20, 0, 0), fl=(2.4, 2.4, 8, 20, 0)), l=kl, go=8).mark("hit", c.t - 2.4)
    c.arcs(5, la.but(fl=(2.4, -3.4, 8, 0, 0), fr=(-2.4, 3.0, 14, 20, 0)), r=k, go=8).mark("hit", c.t - 2.4)
    c.arcs(5, T.but(hip=(0, 1.0, 0.6), hipr=(-2, 0, 0), chest=(-8, 0, 0), belly=(-5, 0, 0), rh=(-6.8, -6.4, 0.4), rup=(-0.1, -0.7, 0.7), redge=(0, -0.7, -0.7), lh=(6.8, -6.4, 0.4), lup=(0.1, -0.7, 0.7), ledge=(0, -0.7, -0.7)),
           l=kl, go=6).mark("hit", c.t - 2.4)
    c.to(3, c._here().but(rh=(-6.6, -7.0, 1.2), lh=(6.6, -7.0, 1.2)))
    down = T.but(hip=(0, 3.6, -2.2), hipr=(18, 0, 0), belly=(10, 0, 0), chest=(14, 0, 0), look=(8, 0, 0), fr=(-2.8, 4.4, 20, 30, 0), fl=(2.4, -5.8, 6, 0, 0))
    c.arcs(5, down, r=dict(deg=150, axis=(1, 0.30, 0), center=(-3.4, 1.0, -1.0), shift=(1.6, 0.6, -2.0)), l=dict(deg=150, axis=(1, -0.30, 0), center=(3.4, 1.0, -1.0), shift=(-1.6, 0.6, -2.0)), go=10).mark("hit", c.t - 2.0)
    c.hold(3).to(11, T, step=(0.2, 1.0))
    out.append(c)
    # der Kreuzsprung: Satz nach vorn, beide Klingen über Kreuz
    c = Clip("kreuzsprung", T)
    c.to(7, T.but(hip=(0, 5.4, 0.6), hipr=(18, 8, 0), belly=(6, 0, 0), chest=(8, 0, 0), look=(2, 0, 0), rh=(9.0, 7.2, -5.0), rup=(0.72, -0.55, 0.42), redge=(0.4, 0, -0.9), lh=(-9.0, 5.2, -5.4), lup=(-0.72, -0.55, 0.42),
                  ledge=(-0.4, 0, -0.9), relb=(-0.6, 0.2, -0.2), lelb=(0.6, -0.2, -0.2)))
    c.mark("jump").to(7, T.but(hip=(0, -0.6, 0), hipr=(-4, 0, 0), belly=(-6, 0, 0), chest=(-10, 0, 0), look=(8, 0, 0), rh=(4.6, -3.6, -5.4), rup=(0.62, -0.74, 0.2), redge=(0.3, 0, -0.95), lh=(-4.6, -4.6, -5.0),
                               lup=(-0.62, -0.74, 0.2), ledge=(-0.3, 0, -0.95), fr=(-2.4, 4.2, 10, 44, 3.0), fl=(2.0, -1.2, 6, 26, 5.0)), "out", go=30, air=8.0)
    c.arcs(5, T.but(hip=(0, 4.0, -1.6), hipr=(16, 0, 0), belly=(8, 0, 0), chest=(10, 0, 0), look=(4, 0, 0), relb=(-0.8, 0.2, 0.4), lelb=(0.8, 0.2, 0.4), fr=(-3.0, 4.4, 24, 30, 0), fl=(2.8, -4.6, 8, 0, 0)),
           r=dict(deg=150, axis=(0.55, 0.85, 0.35), center=(0, 1.6, -0.4), shift=(-0.6, 3.4, -1.0)), l=dict(deg=-150, axis=(-0.55, 0.85, 0.35), center=(0, 1.6, -0.4), shift=(0.6, 3.4, -1.0)), go=14).mark("hit", c.t - 2.0)
    c.hold(3).to(11, T, step=(0.2, 1.0))
    out.append(c)
    # das Sonnenrad: mit ausgestreckten Klingen quer durch die Reihen
    arms = T.but(hip=(0, 2.2, 0), hipr=(6, 0, 0), chest=(3, 0, 0), look=(4, 0, 0), rh=(-13.2, 4.0, -1.0), rup=(-1, -0.04, 0.0), redge=(0, 0, -1), lh=(13.2, 4.0, -1.0), lup=(1, -0.04, 0.0), ledge=(0, 0, 1),
                 relb=(-0.3, 0.7, 0.4), lelb=(0.3, 0.7, 0.4), fr=(-2.6, 1.0, 14, 0, 0), fl=(2.6, -1.0, 14, 0, 0))
    c = Clip("sonnenrad", T)
    c.to(7, ra.but(lh=(9.0, 5.6, -5.6), lup=(0.8, -0.1, -0.6), hip=(0, 3.0, 0.6)))
    t0 = c.t
    c.mark("dash").spin(28, 4.0, arms, go=96, dance=1.8)
    for q in range(6):
        c.mark("hit", t0 + 4 + q * 4.0)
    c.to(6, T.but(hip=(0.8, 3.6, -0.4), hipr=(10, -20, 4), chest=(8, -12, 0), look=(6, 6, 4), fr=(-3.4, 3.6, 24, 20, 0)), "out").hold(5).to(9, T)
    out.append(c)
    out.append(_twin(_order2(T), T, "befehl2"))

    # ================================================================== die Klinge springt auseinander
    c = Clip("bruch", S)
    c.to(8, S.but(hip=(0, 6.4, 1.2), hipr=(20, 8, 0), belly=(12, 0, 0), chest=(16, 4, 0), look=(32, 0, 0), rh=(-3.0, 9.4, -7.2), rup=(-0.80, -0.55, -0.1), fr=(-2.8, 6.0, 18, 44, 0), fl=(2.4, -3.2, 6, 0, 0)), "out")
    c.shake(8, 1.2).hold(8)
    c.to(8, S.but(hip=(0, 1.0, 0), hipr=(0, 0, 0), chest=(-2, 0, 0), look=(4, 0, 0), rh=(-2.4, 3.6, -8.4), rup=(-0.98, -0.12, 0), redge=(0, 0, -1), lgrip=-2.6))
    c.hold(2)
    c.to(4, T.but(hip=(0, 0.4, 0), hipr=(-4, 0, 0), belly=(-8, 0, 0), chest=(-14, 0, 0), look=(-16, 0, 0), rh=(-12.6, 1.2, -2.4), rup=(-0.75, -0.62, 0.1), redge=(0, 0, -1), lh=(12.6, 1.2, -2.4), lup=(0.75, -0.62, 0.1),
                  ledge=(0, 0, -1), fr=(-2.8, 1.0, 22, 0, 0), fl=(2.8, -1.0, 22, 0, 0)), "strike").mark("break", c.t - 3)
    c.hold(11).to(11, T)
    out.append(c)
    out += common(S, T, dict(rh=(-4.6, 9.6, -8.4), rup=(-0.05, 0.92, -0.38), redge=(0, -0.38, -0.92), lhold=0.0, lh=(4.6, 9.6, -8.4), lup=(0.05, 0.92, -0.38), ledge=(0, -0.38, -0.92)),
                  dict(rh=(-5.0, 6.6, -6.4), rup=(-0.97, -0.10, 0.2), redge=(0, 0, -1), lgrip=-5.4, lhold=1), grace=1.0)
    return out


def _order2(T: Rig) -> Clip:
    up = T.but(hip=(0, 0.2, 0.4), hipr=(-3, 6, 0), belly=(-4, 0, 0), chest=(-10, 4, 0), look=(-10, 0, 0), rh=(-6.0, -8.0, -2.6), rup=(0.42, -0.90, 0.0), redge=(0, 0, -1), lh=(6.0, -8.0, -2.6), lup=(-0.42, -0.90, 0.0),
               ledge=(0, 0, -1), relb=(-0.8, 0.0, 0.3), lelb=(0.8, 0.0, 0.3))
    c = Clip("befehl2", T)
    c.to(9, up).hold(5)
    c.to(5, T.but(hip=(0, 1.8, -1.4), hipr=(8, -8, 0), chest=(6, -14, 0), look=(2, 0, 0), rh=(-4.4, 1.6, -11.0), rup=(-0.02, -0.12, -1), redge=(0, 1, -0.1), lh=(8.6, 8.4, -0.4), lup=(0.4, -0.3, -0.86),
                  fl=(2.2, -4.6, 4, 0, 0)), "strike").mark("order", c.t - 1.5)
    c.hold(6).to(9, T)
    return c
