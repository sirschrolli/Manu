"""
Wie König Harald sich bewegt: schwer, breitbeinig, jeder Schritt ein Stampfen. Erst Hammer und Turmschild (der Schild ist immer
vorn), in der zweiten Phase der Hammer mit beiden Händen – weite Schwünge, denen der ganze Körper folgt.
"""
from __future__ import annotations

from .moves import Clip, breathe, gait
from .rig import Rig

#: Hammer rechts, Schild links voran
S = Rig(hip=(0, 0.9, 0.3), hipr=(3, 14, 0), belly=(2, 4, 0), chest=(3, 8, 0), look=(3, 0, 0),
        rh=(-9.2, 7.6, -2.6), rup=(0.10, -0.96, 0.28), redge=(0.35, 0.1, -0.93), relb=(-0.9, 0.5, 0.5),
        lh=(8.4, 10.8, -6.4), lup=(0.02, -1, 0.06), ledge=(0.46, 0, -0.89), lelb=(0.8, 0.7, 0.3),
        fr=(-3.5, 3.0, 26, 0, 0), fl=(3.1, -2.8, 6, 0, 0))
#: der Hammer mit beiden Händen (rechte Hand oben, linke unten am Stiel)
T = Rig(hip=(0, 1.2, 0.2), hipr=(4, 16, 0), belly=(3, 4, 0), chest=(4, 8, 0), look=(4, 0, 0),
        rh=(-6.6, 7.4, -5.2), rup=(-0.42, -0.86, -0.10), redge=(0.3, -0.05, -0.95), relb=(-0.9, 0.4, 0.4),
        lgrip=-7.2, lhold=1, lelb=(0.8, 0.6, 0.2), fr=(-3.8, 3.4, 30, 0, 0), fl=(3.2, -3.2, 6, 0, 0))


def clips() -> list[Clip]:
    out = []

    # ================================================================== Stehen, Gehen
    out.append(breathe("steht", S, 64, bar=True, amp=1.0, weapon=0.6, weight=0.7))
    out.append(breathe("steht2", T, 44, amp=1.6, weapon=0.8, weight=1.0))
    out.append(gait("geht", S.but(hipr=(3, 6, 0), chest=(3, 4, 0)), 26, 30, bar=True, width=3.0, lift=2.6, bob=1.0, sway=1.0, roll=3.6, twist=7, lean=4, stomp=0.8, carry=0.6))
    out.append(gait("geht2", T.but(hipr=(5, 6, 0), chest=(4, 4, 0)), 22, 32, width=3.0, lift=2.8, bob=1.1, sway=1.0, roll=3.6, twist=7, lean=5, stomp=0.8, carry=0.4))
    out.append(gait("weicht", S, 26, 22, bar=True, width=3.0, back=True, lift=2.2, bob=0.7, sway=0.8, roll=2.5, twist=4, lean=2, stomp=0.4, carry=0.4))
    out.append(gait("weicht2", T, 24, 22, width=3.0, back=True, lift=2.2, bob=0.7, sway=0.8, roll=2.5, twist=4, lean=2, stomp=0.4, carry=0.4))
    for n, sd in (("links", 1), ("rechts", -1)):
        out.append(gait(n, S, 28, 20, bar=True, side=sd, width=3.2, lift=1.8, bob=0.6, roll=1.5, twist=3, lean=2, stomp=0.3, carry=0.3))
        out.append(gait(n + "2", T, 26, 20, side=sd, width=3.2, lift=1.8, bob=0.6, roll=1.5, twist=3, lean=2, stomp=0.3, carry=0.3))
    wall = S.but(hip=(0, 2.8, 0.6), hipr=(8, 20, 0), belly=(3, 4, 0), chest=(8, 10, 0), look=(6, 0, 0), lh=(1.4, 6.6, -10.2), ledge=(0, 0.02, -1), lup=(0, -1, 0.0),
                 rh=(-9.0, 7.8, 2.6), rup=(-0.25, -0.75, 0.62), redge=(0.1, -0.6, -0.8), fr=(-3.8, 4.6, 30, 0, 0), fl=(3.0, -3.0, 4, 0, 0))
    out.append(breathe("wall", wall, 40, bar=True, amp=0.8, weapon=0.4, weight=0.3))
    out.append(gait("sturm", wall.but(hipr=(16, 8, 0), belly=(6, 2, 0), chest=(10, 4, 0), hip=(0, 1.6, 0)), 13, 46, bar=True, width=2.8, lift=4.0, bob=1.6, sway=0.8, roll=3,
                    twist=9, lean=6, stomp=0.9, carry=0.4, plant=0.46, float_=1.0))
    out.append(gait("rennt2", T.but(hipr=(14, 6, 0), belly=(5, 2, 0), chest=(8, 2, 0), rh=(-7.0, 8.4, -2.0), rup=(-0.3, -0.55, 0.75), redge=(0.2, -0.8, -0.5), lgrip=-7.0),
                    13, 46, width=2.8, lift=4.0, bob=1.6, sway=0.8, roll=3, twist=9, lean=6, stomp=0.9, carry=0.6, plant=0.46, float_=1.0))

    # ================================================================== erste Phase
    # der Hammerhieb: weit ausgeholt, von rechts nach links durch
    back = S.but(hip=(-0.6, 1.6, 1.4), hipr=(2, 34, 0), belly=(0, 14, 0), chest=(-2, 22, -4), look=(2, -4, 0), rh=(-10.6, 1.6, 5.4), rup=(-0.62, -0.50, 0.60),
                 redge=(-0.55, -0.1, -0.83), lh=(6.6, 9.0, -8.0), ledge=(0.35, 0, -0.93), relb=(-0.6, -0.1, 0.8), fr=(-3.6, 3.4, 40, 0, 0), fl=(3.1, -3.0, 6, 0, 0))
    thru = S.but(hip=(0.8, 2.0, -1.0), hipr=(8, -22, 0), belly=(4, -10, 0), chest=(8, -20, 4), look=(4, 2, 0), lh=(9.4, 9.6, -3.4), ledge=(0.85, 0, -0.5),
                 relb=(-0.5, 0.4, 0.6), fr=(-3.2, 2.6, 8, 24, 0), fl=(3.4, -4.4, 10, 0, 0))
    c = Clip("hieb", S, True)
    c.to(9, back).hold(2, back.but(rh=(-10.8, 1.2, 6.2)))
    c.swing(7, -178, axis=(0.10, 1, 0.22), body=thru, center=(-1.2, 2.6, 0.4), reach=0.14, go=4, shift=(0.6, 1.0, 0)).mark("hit", c.t - 3.6)
    c.to(4, thru.but(rh=(7.6, 6.8, -1.6), rup=(0.85, -0.15, 0.50), redge=(0.45, 0.2, 0.87), hipr=(8, -28, 0)), "out")
    c.to(11, S, step=(0.25, 1.0))
    out.append(c)
    # die Rückhand: kommt aus dem Hieb, von links nach rechts zurück
    left = S.but(hip=(0.6, 1.8, 0.2), hipr=(4, -26, 0), belly=(2, -12, 0), chest=(4, -26, 2), look=(3, 4, 0), rh=(5.8, 3.8, -5.6), rup=(0.80, -0.42, 0.42), redge=(0.4, 0, 0.9),
                 lh=(9.6, 9.8, -2.0), ledge=(0.9, 0, -0.4), relb=(-0.8, 0.1, 0.2), fr=(-3.4, 2.8, 14, 14, 0), fl=(3.3, -3.4, 8, 0, 0))
    c = Clip("rueckhand", S, True)
    c.to(8, left).hold(1.5, left.but(rh=(6.4, 3.4, -4.8)))
    c.swing(7, 172, axis=(-0.08, 1, 0.16), body=back.but(hipr=(6, 26, 0), belly=(3, 10, 0), chest=(6, 18, 0), look=(4, 0, 0), hip=(-0.4, 2.0, -0.4), lh=(6.4, 9.4, -7.6), fr=(-3.6, 2.6, 30, 0, 0)),
            center=(-1.6, 2.8, 0.6), reach=0.16, go=5, shift=(-1.0, 0.8, 0.6)).mark("hit", c.t - 3.4)
    c.to(12, S, step=(0.2, 1.0))
    out.append(c)
    # das Erdbeben: der Hammer steigt über den Kopf und schlägt vor ihm in den Boden
    high = S.but(hip=(0, 0.2, 1.8), hipr=(-6, 10, 0), belly=(-9, 3, 0), chest=(-14, 4, 0), look=(-6, 0, 0), rh=(-3.2, -10.6, 2.6), rup=(0.06, -0.30, 0.95), redge=(0, -0.95, -0.30),
                 lh=(9.0, 6.8, -5.0), ledge=(0.55, 0, -0.85), relb=(-0.9, -0.3, 0.1), fr=(-3.4, 3.2, 26, 0, 0), fl=(3.0, -3.2, 6, 10, 0))
    slam = S.but(hip=(0, 4.6, -2.6), hipr=(24, 4, 0), belly=(14, 0, 0), chest=(20, -6, 0), look=(16, 0, 0), lh=(9.6, 10.8, -4.4), ledge=(0.75, -0.1, -0.65), relb=(-0.8, 0.2, 0.4),
                 fr=(-3.4, 4.2, 20, 26, 0), fl=(3.4, -7.4, 8, 0, 0))
    c = Clip("beben", S, True)
    c.to(13, high, "io2").hold(3, high.but(rh=(-3.2, -11.0, 3.2), hip=(0, -0.2, 2.1)))
    c.swing(6, 186, axis=(1, 0, 0), body=slam, center=(-2.6, 1.6, -1.2), reach=0.10, go=5, shift=(-0.2, 1.8, -4.6), ease="strike", step=(0.1, 0.75)).mark("hit", c.t - 1.2)
    c.shake(6, 1.6).hold(5).to(13, S, step=(0.2, 1.0))
    out.append(c)
    # der Schildstoß
    coil = S.but(hip=(0.4, 2.6, 1.8), hipr=(6, -8, 0), belly=(4, -6, 0), chest=(6, -16, 0), look=(5, 0, 0), lh=(5.8, 8.2, -3.6), ledge=(0.05, 0, -1), rh=(-9.4, 8.2, 1.6), rup=(-0.2, -0.85, 0.5))
    bash = S.but(hip=(0, 2.4, -2.2), hipr=(12, 26, 0), belly=(5, 10, 0), chest=(8, 26, 0), look=(4, 0, 0), lh=(2.2, 5.6, -14.0), ledge=(-0.05, 0.05, -1), lup=(0, -1, -0.06),
                 rh=(-9.6, 7.0, 4.0), rup=(-0.3, -0.7, 0.65), redge=(0, -0.7, -0.7), fr=(-3.4, 5.4, 26, 26, 0), fl=(3.0, -5.6, 4, 0, 0))
    c = Clip("schildstoss", S, True)
    c.to(7, coil).to(4, bash, "strike", go=22, step=(0.0, 0.9)).mark("hit", c.t - 0.6)
    c.shake(4, 1.0).to(10, S, go=2, step=(0.1, 1.0))
    out.append(c)
    # der Konter aus dem Schildwall: Schild auf, Hammer von unten herauf
    c = Clip("konter", wall, True)
    c.to(4, wall.but(lh=(6.6, 7.0, -9.0), ledge=(0.55, 0, -0.85), hipr=(6, 34, 0), chest=(4, 24, 0), rh=(-10.2, 10.4, 4.6), rup=(-0.5, 0.35, 0.80), redge=(-0.3, 0.8, -0.5)), "out")
    c.swing(6, -150, axis=(0.72, 0.62, 0.30), body=thru.but(hip=(0.4, 0.4, -1.4), chest=(-4, -20, 0), belly=(-3, -8, 0)), center=(-2.0, 2.0, 0.2), reach=0.12, go=6).mark("hit", c.t - 3.0)
    c.hold(2).to(11, S, step=(0.2, 1.0))
    out.append(c)

    # ================================================================== zweite Phase: beide Hände am Stiel
    b2 = T.but(hip=(-0.8, 1.8, 1.6), hipr=(2, 40, 0), belly=(0, 16, 0), chest=(-2, 26, -4), look=(2, -6, 0), rh=(-9.4, 3.0, 5.6), rup=(-0.50, -0.42, 0.76), redge=(-0.7, 0.0, -0.7),
               lgrip=-6.6, lelb=(0.6, 0.6, -0.2), relb=(-0.5, -0.1, 0.9), fr=(-3.8, 3.8, 42, 0, 0), fl=(3.2, -3.2, 6, 8, 0))
    f2 = T.but(hip=(1.0, 2.2, -1.2), hipr=(9, -30, 0), belly=(5, -14, 0), chest=(9, -26, 4), look=(4, 4, 0), lgrip=-6.6, lelb=(0.8, 0.4, 0.4), relb=(-0.4, 0.5, 0.4),
               fr=(-3.2, 2.4, 6, 30, 0), fl=(3.6, -5.0, 10, 0, 0))
    b3 = T.but(hip=(0.8, 2.0, 0.4), hipr=(5, -38, 0), belly=(2, -16, 0), chest=(4, -28, 2), look=(3, 8, 0), rh=(5.2, 4.4, -4.4), rup=(0.80, -0.30, 0.52), redge=(0.5, 0, 0.85), lgrip=-6.4,
               lelb=(0.9, 0.3, 0.3), relb=(-0.6, 0.2, 0.4))
    up2 = T.but(hip=(0, 0.0, 1.6), hipr=(-6, 8, 0), belly=(-10, 2, 0), chest=(-15, 2, 0), look=(-8, 0, 0), rh=(-1.6, -10.0, 1.2), rup=(0.0, -0.22, 0.97), redge=(0, -0.97, -0.22), lgrip=-5.0,
                relb=(-1, -0.2, 0.0), lelb=(1, -0.2, 0.0), fr=(-3.6, 3.4, 26, 0, 0), fl=(3.2, -3.4, 6, 12, 0))
    dn2 = T.but(hip=(0, 5.0, -2.8), hipr=(28, 0, 0), belly=(14, 0, 0), chest=(20, 0, 0), look=(18, 0, 0), lgrip=-6.0, relb=(-1, 0.2, 0.3), lelb=(1, 0.2, 0.3),
                fr=(-3.8, 4.8, 20, 30, 0), fl=(3.8, -7.8, 8, 0, 0))
    c = Clip("dreischlag", T)
    c.to(8, b2).hold(1.5)
    c.swing(7, -182, axis=(0.10, 1, 0.18), body=f2, center=(-0.6, 3.4, 0.2), reach=0.16, go=8, shift=(0.4, 1.0, 0)).mark("hit", c.t - 3.4)
    c.to(6, b3.but(fr=(-3.6, 0.6, 14, 0, 0), fl=(3.6, -3.4, 10, 0, 0)), go=4)
    c.swing(7, 178, axis=(-0.06, 1, 0.14), body=b2.but(hip=(-0.6, 2.2, -0.6), hipr=(6, 30, 0), chest=(6, 18, 0), belly=(4, 10, 0), look=(4, 0, 0), fl=(3.2, -4.2, 6, 0, 0)), center=(-0.6, 3.4, 0.2),
            reach=0.16, go=8, shift=(-0.6, 0.6, 0)).mark("hit", c.t - 3.4)
    c.to(8, up2, go=2)
    c.swing(6, 190, axis=(1, 0, 0), body=dn2, center=(-0.8, 2.0, -1.2), reach=0.10, go=8, shift=(0, 1.8, -4.4), step=(0.1, 0.75)).mark("hit", c.t - 1.2)
    c.shake(6, 1.8).hold(5).to(13, T, step=(0.2, 1.0))
    out.append(c)
    # der Wirbel: wie ein Hammerwerfer, drei volle Drehungen, dann taumelt er
    whirl = T.but(hip=(0, 2.0, 1.4), hipr=(-7, 0, 0), belly=(-4, 0, 0), chest=(-4, -4, 0), look=(4, 0, 0), rh=(-1.0, 6.4, -10.8), rup=(-0.05, -0.10, -1), redge=(1, 0, 0), lgrip=-6.0,
                  relb=(-1, 0.4, 0.2), lelb=(1, 0.4, 0.2), fr=(-3.8, 0.6, 14, 0, 0), fl=(3.8, -0.6, 14, 0, 0))
    c = Clip("wirbel", T)
    c.to(10, b2).swing(6, -88, axis=(0.05, 1, 0.1), body=whirl, center=(-0.6, 4.0, 0), ease="in")
    t0 = c.t
    c.spin(42, 3.25, whirl, ease="io", dance=2.0)
    for k in range(6):
        c.mark("hit", t0 + 7 + k * 5.4)
    c.to(8, b3.but(hip=(1.6, 2.4, 0.6), hipr=(8, -30, 6), look=(12, 10, 6)), "out", step=(0, 0.9))
    c.to(9, T.but(hip=(-1.4, 2.8, 0.8), hipr=(14, 10, -6), chest=(16, 4, 0), look=(24, -10, -6), rh=(-5.0, 11.0, -6.4), rup=(-0.3, 0.55, -0.8), fr=(-4.4, 2.0, 30, 0, 0)))
    c.to(10, T)
    out.append(c)
    # der Sprung: kauern, abstoßen, über Kopf, aufschlagen (den Flug selbst macht der Server)
    c = Clip("sprung", T)
    c.to(8, T.but(hip=(0, 6.4, 0.6), hipr=(22, 10, 0), belly=(10, 4, 0), chest=(14, 6, 0), look=(4, 0, 0), rh=(-6.6, 11.0, 3.6), rup=(-0.35, -0.1, 0.93), redge=(-0.1, -0.9, -0.2), lgrip=-6.6,
                  fr=(-3.8, 2.6, 26, 12, 0), fl=(3.6, -2.6, 8, 8, 0)))
    air = up2.but(hip=(0, -2.6, 0.4), hipr=(4, 4, 0), belly=(-8, 0, 0), chest=(-16, 0, 0), look=(10, 0, 0), fr=(-3.4, 4.6, 10, 40, 3.6), fl=(3.2, -1.6, 6, 26, 6.4))
    c.mark("jump").to(6, air, "out", step=(0.0, 1.0)).hold(5, air.but(rh=(-1.6, -10.6, 2.6)))
    c.swing(5, 190, axis=(1, 0, 0), body=dn2.but(hip=(0, 6.0, -1.6)), center=(-0.8, 2.0, -1.2), reach=0.10, shift=(0, 2.0, -4.0), step=(0.0, 0.8)).mark("hit", c.t - 0.8)
    c.shake(8, 2.2).hold(6).to(14, T, step=(0.2, 1.0))
    out.append(c)
    # der Erdspalter: der Hammer pflügt durch den Boden und reißt ihn vor sich auf
    low = T.but(hip=(-0.6, 3.6, 2.0), hipr=(12, 36, 0), belly=(6, 12, 0), chest=(10, 18, 0), look=(4, -4, 0), rh=(-8.6, 11.8, 5.2), rup=(-0.35, 0.42, 0.84), redge=(-0.25, 0.85, -0.45), lgrip=-6.4,
                relb=(-0.7, 0.0, 0.7), lelb=(0.6, 0.6, 0.0), fr=(-3.8, 4.0, 36, 0, 0), fl=(3.2, -3.2, 6, 0, 0))
    c = Clip("erdspalter", T)
    c.to(12, low).hold(3, low.but(rh=(-8.8, 11.4, 6.2)))
    c.swing(8, -196, axis=(1, 0.26, 0.10), body=T.but(hip=(0.6, 0.2, -1.8), hipr=(-6, -20, 0), belly=(-6, -8, 0), chest=(-10, -16, 0), look=(2, 0, 0), lgrip=-6.4, fr=(-3.4, 3.0, 10, 34, 0), fl=(3.4, -5.0, 8, 0, 0)),
            center=(-1.6, 1.0, -0.6), reach=0.12, go=6).mark("hit", c.t - 4.6)
    c.hold(4).to(12, T, step=(0.2, 1.0))
    out.append(c)

    # ================================================================== Befehle
    c = Clip("befehl", S, True)
    c.to(9, S.but(hip=(0, 0.2, 0.6), hipr=(-3, 12, 0), belly=(-4, 4, 0), chest=(-7, 14, 0), look=(-8, 0, 0), rh=(-7.6, -9.6, -1.0), rup=(-0.05, -1, 0.05), redge=(0.2, 0, -1), relb=(-0.8, -0.3, 0.2)))
    c.hold(5).to(5, S.but(hip=(0, 1.6, -1.6), hipr=(9, -8, 0), belly=(4, -4, 0), chest=(7, -14, 0), look=(2, 0, 0), rh=(-5.6, -0.6, -11.4), rup=(-0.02, -0.12, -1), redge=(0, 1, -0.12), relb=(-0.8, 0.2, 0.4),
                          fl=(3.1, -4.4, 6, 0, 0)), "strike", go=0).mark("order", c.t - 1)
    c.hold(6).to(9, S)
    out.append(c)
    c = Clip("befehl2", T)
    c.to(9, T.but(hip=(0, 0.2, 0.6), hipr=(-3, 10, 0), belly=(-5, 2, 0), chest=(-10, 10, 0), look=(-10, 0, 0), rh=(-5.0, -8.6, -1.6), rup=(0.55, -0.83, 0.0), redge=(0, 0, -1), lgrip=-6.0, relb=(-0.8, -0.3, 0.2), lelb=(1, 0, 0)))
    c.hold(5).to(5, T.but(hip=(0, 1.8, -1.6), hipr=(10, -10, 0), belly=(4, -4, 0), chest=(8, -14, 0), look=(2, 0, 0), rh=(-4.4, 1.6, -9.6), rup=(-0.04, -0.15, -1), redge=(0, 1, -0.15), lgrip=-6.4, fl=(3.2, -4.8, 6, 0, 0)),
                          "strike").mark("order", c.t - 1)
    c.hold(6).to(9, T)
    out.append(c)

    # ================================================================== die Rüstung bricht
    c = Clip("bruch", S, True)
    knee = S.but(hip=(0, 6.8, 1.4), hipr=(20, 8, 0), belly=(12, 2, 0), chest=(18, 4, 0), look=(34, 0, 0), rh=(-7.6, 13.4, -5.6), rup=(0.1, 0.92, -0.4), redge=(0, -0.4, -0.9), lh=(7.6, 13.6, -6.0),
                 ledge=(0.35, -0.3, -0.9), fr=(-3.6, 6.4, 20, 46, 0), fl=(3.6, -3.2, 8, 0, 0))
    c.to(8, knee, "out").shake(8, 1.4).hold(8, knee.but(look=(28, 0, 0)))
    c.to(9, S.but(hip=(0, 0.6, 0.4), hipr=(-4, 0, 0), belly=(-10, 0, 0), chest=(-18, 0, 0), look=(-22, 0, 0), rh=(-12.4, 4.6, -1.0), rup=(-0.5, -0.85, 0.1), redge=(0, 0, -1), relb=(-0.6, 0.2, 0.7),
                  lh=(12.8, 3.6, -1.6), ledge=(0.9, 0, -0.4), lelb=(0.6, 0.2, 0.7), fr=(-4.0, 1.6, 26, 0, 0), fl=(4.0, -1.6, 14, 0, 0)), "out").mark("break")
    c.hold(12)
    c.to(12, T)
    c.hidden("shield", 25, 999)
    out.append(c)

    # ================================================================== Taumeln, Knien, Fallen
    c = Clip("taumelt", T)
    c.to(5, T.but(hip=(1.2, 1.8, 2.2), hipr=(-10, 24, 6), belly=(-8, 6, 0), chest=(-14, 14, 6), look=(-14, 16, 8), rh=(-9.4, 6.4, -1.0), rup=(-0.7, -0.6, 0.4), lgrip=-7.0, lhold=0.0, lh=(9.6, 7.0, 1.0), lup=(0.2, 0.6, -0.8),
                  fr=(-3.8, 6.0, 30, 0, 0), fl=(3.4, 0.6, 10, 0, 0)), "out", go=-9)
    c.to(8, T.but(hip=(-1.0, 3.6, 1.0), hipr=(18, 0, -5), belly=(10, 0, 0), chest=(16, -4, -4), look=(30, -8, -6), rh=(-6.6, 13.2, -5.0), rup=(-0.15, 0.80, -0.6), redge=(0, -0.6, -0.8), lhold=0.0, lh=(5.6, 12.4, -4.6), lup=(0, 0.4, -0.9),
                  fr=(-4.2, 4.4, 26, 0, 0), fl=(3.6, -2.2, 10, 0, 0)), go=-5)
    c.hold(9, c._here().but(hip=(0.8, 3.2, 0.8), look=(24, 4, 4))).to(10, T)
    out.append(c)
    kneel = T.but(hip=(0, 8.4, 0.6), hipr=(12, 0, 0), belly=(8, 0, 0), chest=(12, 0, 0), look=(30, 0, 0), rh=(-1.4, 6.8, -9.4), rup=(0, 1, -0.10), redge=(0, -0.1, -1), lgrip=-2.6, lhold=1,
                  relb=(-1, 0.3, 0.2), lelb=(1, 0.3, 0.2), fr=(-3.2, 7.2, 8, 58, 0), fl=(3.4, -4.6, 6, 0, 0))
    c = Clip("kniet_nieder", T)
    c.to(12, T.but(hip=(0, 3.0, 0.6), hipr=(12, 0, 0), chest=(14, 0, 0), look=(26, 0, 0), rh=(-2.4, 5.0, -9.0), rup=(0, 0.98, -0.2), redge=(0, -0.2, -1), lgrip=-3.0, fr=(-3.6, 5.4, 16, 30, 0), fl=(3.4, -4.4, 6, 0, 0)))
    c.to(12, kneel)
    out.append(c)
    out.append(breathe("kniet", kneel, 56, amp=1.4, weapon=0.0, weight=0.2))
    c = Clip("steht_auf", kneel)
    c.to(14, T.but(hip=(0, 3.0, 0.2), hipr=(10, 0, 0), chest=(8, 0, 0), look=(6, 0, 0), rh=(-2.4, 5.0, -8.6), rup=(0, 0.98, -0.2), redge=(0, -0.2, -1), lgrip=-3.0, fr=(-3.4, 3.4, 16, 20, 0), fl=(3.4, -4.0, 6, 0, 0)))
    c.to(14, T)
    out.append(c)
    c = Clip("faellt", T)
    c.to(7, T.but(hip=(0.6, 1.6, 2.4), hipr=(-10, 10, 4), belly=(-8, 0, 0), chest=(-16, 6, 4), look=(-24, 8, 4), rh=(-8.6, 9.8, -2.0), rup=(-0.5, 0.55, -0.66), lhold=0, lh=(8.4, 9.0, -1.0), lup=(0, 0.4, -0.9), fr=(-3.8, 4.8, 28, 0, 0)), "out", go=-5)
    c.to(9, kneel.but(hip=(0, 8.8, 1.0), chest=(16, 0, 0), look=(38, 0, 0), rh=(-7.4, 16.2, -5.0), rup=(-0.25, 0.42, -0.9), redge=(0, -0.9, -0.4), lhold=0, lh=(6.6, 15.4, -4.0), lup=(0, 0.6, -0.8), fl=(3.4, 6.0, 8, 58, 0)), "io")
    c.hold(8)
    c.to(9, Rig(hip=(0, 11.4, -8.0), hipr=(82, 0, 4), belly=(4, 0, 0), chest=(4, 0, 0), look=(84, 16, 0), rh=(-9.6, 21.2, -17.0), rup=(-0.45, 0.06, -0.9), redge=(0, -1, 0), lh=(8.6, 22.0, -18.0), lup=(0.3, 0, -0.95),
                fr=(-3.2, 6.6, 10, 78, 0), fl=(3.4, 6.2, 12, 78, 0)), "in")
    c.shake(6, 0.8).hold(10)
    out.append(c)

    # ================================================================== auf dem Thron
    sit = S.but(hip=(0, 5.4, 0.8), hipr=(-4, 0, 0), belly=(0, 0, 0), chest=(2, 4, 0), look=(4, -6, 0), rh=(-7.6, 7.4, -5.6), rup=(0.0, 0.99, -0.12), redge=(0, -0.12, -0.99), relb=(-1, 0.4, 0.4),
                lh=(9.6, 11.4, -4.0), ledge=(0.72, 0, -0.7), lup=(0, -1, 0), fr=(-3.8, -6.4, 14, 0, 0), fl=(3.6, -5.2, 12, 0, 0))
    out.append(breathe("sitzt", sit, 80, bar=True, amp=1.2, weapon=0.0, weight=0.2))
    c = Clip("erhebt", sit, True)
    c.to(12, sit.but(hip=(0, 4.8, -2.4), hipr=(26, 0, 0), belly=(8, 0, 0), chest=(10, 0, 0), look=(4, 0, 0), rh=(-7.0, 8.0, -7.6)))
    c.to(12, S.but(hip=(0, 0.4, -1.0), hipr=(2, 4, 0), chest=(-4, 4, 0), rh=(-7.4, 5.4, -7.6), rup=(0.0, 0.99, -0.10), redge=(0, -0.1, -1), fr=(-3.6, 0.6, 20, 0, 0), fl=(3.4, -3.2, 8, 0, 0)))
    c.to(12, S)
    out.append(c)
    return out
