"""
Wie der Haudegen kämpft: mit dem ganzen Gewicht. Er holt weit aus, rempelt, stampft, brüllt – und hört in der zweiten Phase nicht mehr auf.
"""
from __future__ import annotations

from .common_moves import common
from .harald_moves import B2 as _B2, B3 as _B3, D2 as _D2, EXT2 as _EXT2, F2 as _F2, F3 as _F3, LOW2 as _LOW2, MOW2, REAP2, RISE2, SLASH2, SMASH2, U2 as _U2, pose
from .moves import Clip, breathe, gait
from .rig import Rig

#: breitbeinig, die Axt schräg vor dem Leib
S = Rig(hip=(0, 1.6, 0.2), hipr=(5, 18, 0), belly=(3, 5, 0), chest=(5, 10, 0), look=(4, 0, 0),
        rh=(-7.4, 6.8, -6.6), rup=(-0.44, -0.86, -0.14), redge=(0.3, -0.05, -0.95), relb=(-0.9, 0.4, 0.4),
        lgrip=-5.9, lhold=1, lelb=(0.8, 0.6, 0.2), fr=(-4.0, 3.4, 32, 0, 0), fl=(3.6, -3.2, 8, 0, 0))
#: geduckt wie ein Tier, die Axt tief an der Seite
T = S.but(hip=(0, 3.0, 0.6), hipr=(12, 22, 0), belly=(6, 6, 0), chest=(9, 12, 0), look=(4, 0, 0), rh=(-9.4, 8.4, -4.6), rup=(-0.70, -0.62, 0.34), redge=(-0.3, -0.2, -0.93),
          fr=(-4.4, 4.0, 36, 0, 0), fl=(3.8, -3.8, 8, 0, 0))

BIG = dict(fr=(-4.2, 3.8, 40, 0, 0), fl=(3.6, -3.4, 8, 6, 0))
B2, F2, B3, F3, U2, D2, EXT2, LOW2 = _B2.but(**BIG), _F2, _B3, _F3, _U2, _D2, _EXT2, _LOW2
#: flach über dem Boden nach links durch
SKIM = [(0.5, dict(rh=(-7.0, 12.2, -12.0), rup=(-0.84, 0.26, -0.48), redge=(0.48, 0, -0.87))), (0.77, dict(rh=(5.0, 11.6, -13.0), rup=(-0.21, 0.22, -0.95), redge=(0.97, 0, -0.21))),
        (1.0, dict(rh=(12.0, 8.4, -8.4), rup=(0.46, -0.02, -0.89), redge=(0.87, 0, 0.46)))]


def back(c: Clip, ticks: float, R: Rig, **kw) -> Clip:
    """Zurück in die Grundhaltung, die Axt über vorn aufgerichtet."""
    mid = [RISE2] if R is S else [RISE2, (0.72, dict(rh=(-6.4, 3.4, -10.4), rup=(-0.44, -0.86, -0.24), redge=(0.3, 0.1, -0.95)))]
    return c.through(ticks, mid + [(1.0, pose(R))], R, ease="io", **kw)


def over(c: Clip, ticks: float, R: Rig = B3, **kw) -> Clip:
    return c.through(ticks, [(0.5, dict(rh=(1.4, 0.8, -12.0), rup=(0.0, -0.96, -0.28), redge=(0.30, 0.25, -0.92))), (1.0, pose(R))], R, ease="io", **kw)


def around(c: Clip, ticks: float, R: Rig = U2, **kw) -> Clip:
    return c.through(ticks, [(0.5, dict(rh=(-12.8, 0.6, -0.4), rup=(-0.74, -0.42, 0.52), redge=(0.20, -0.85, -0.45))), (1.0, pose(R))], R, ease="io", **kw)


def clips() -> list[Clip]:
    out = [breathe("steht", S, 52, amp=1.5, weapon=0.7, weight=1.0), breathe("steht2", T, 30, amp=2.4, weapon=1.0, weight=1.4)]
    G, G2 = S.but(rh=(-7.6, 5.8, -8.2)), T.but(rh=(-10.6, 7.4, -5.4), rup=(-0.74, -0.62, 0.24))
    for q, B, ln in (("", G, 1.0), ("2", G2, 1.5)):
        out.append(gait("geht" + q, B.but(hipr=(B.hipr[0], 6, 0), chest=(B.chest[0], 4, 0)), 23 if not q else 19, 32, width=3.4, lift=2.8, bob=1.3, sway=1.4, roll=4.6, twist=9, lean=4 * ln, stomp=0.8, carry=0.5))
        out.append(gait("weicht" + q, B, 23, 22, width=3.4, back=True, lift=2.2, bob=0.8, sway=1.0, roll=3.0, twist=5, lean=2, stomp=0.4, carry=0.4))
        for n, sd in (("links", 1), ("rechts", -1)):
            out.append(gait(n + q, B, 24, 21, side=sd, width=3.6, lift=2.0, bob=0.7, roll=2.0, twist=3, lean=2, stomp=0.4, carry=0.3))
        out.append(gait("rennt" + q, S.but(hipr=(16, 6, 0), belly=(6, 2, 0), chest=(10, 2, 0), rh=(-9.4, 7.4, -1.6), rup=(-0.46, -0.44, 0.77), redge=(0.2, -0.8, -0.5)),
                        12.5 if not q else 11, 47, width=3.0, lift=4.4, bob=1.8, sway=1.0, roll=4, twist=11, lean=7, stomp=1.0, carry=0.7, plant=0.45, float_=1.3))

    # ================================================================== erste Phase
    # der Spalter: hoch über den Kopf und in den Boden
    c = Clip("spalter", S)
    c.to(10, U2, "io2").hold(3, U2.but(rh=(-8.2, -10.2, 1.4), chest=(-15, 14, 0)))
    c.through(5.5, SMASH2, D2, go=10, step=(0.0, 0.75)).mark("hit", c.t - 0.2)
    c.shake(7, 2.2).hold(4)
    back(c, 13, S, step=(0.2, 1.0))
    out.append(c)
    # der Rundhieb
    c = Clip("rundhieb", S)
    c.to(8, B2).hold(1.5, B2.but(rh=(-10.8, 3.6, 4.0)))
    c.through(6.5, MOW2, F2, go=9).mark("hit", c.t - 2.6)
    back(c.hold(1), 12, S, step=(0.2, 1.0))
    out.append(c)
    # der Pendelhieb: hin und zurück
    c = Clip("pendelhieb", S)
    c.to(7, B2)
    c.through(6, SLASH2, F2, go=8).mark("hit", c.t - 2.9)
    over(c, 5.5, B3.but(fr=(-3.6, 0.6, 14, 0, 0), fl=(3.6, -3.4, 10, 0, 0)), go=4)
    c.through(6.5, REAP2, F3, go=9).mark("hit", c.t - 3.4)
    c.to(12, S, step=(0.2, 1.0))
    out.append(c)
    # der Bartgriff: das Blatt hakt sich ein und reißt ihn heran, dann der Schädel
    c = Clip("bartgriff", S)
    c.to(7, U2.but(hip=(0, 0.8, 1.2)))
    c.through(5, [(0.5, dict(rh=(-3.2, -6.6, -11.4), rup=(-0.12, -0.86, -0.48), redge=(0, 0.48, -0.86))), (1.0, dict(rh=(-1.6, 1.8, -13.8), rup=(-0.06, -0.34, -0.94), redge=(0, 0.94, -0.34)))],
              S.but(hip=(0.2, 2.4, -2.8), hipr=(13, -12, 0), belly=(5, -6, 0), chest=(9, -14, 0), look=(5, 0, 0), relb=(-0.8, 0.2, 0.4), lelb=(0.9, 0.3, 0.3), fl=(3.6, -6.2, 8, 0, 0), fr=(-3.8, 4.4, 26, 24, 0)), go=6).mark("hook", c.t - 0.6)
    c.hold(1)
    c.to(6, S.but(hip=(-0.2, 2.6, 2.6), hipr=(-2, 14, 0), belly=(-4, 4, 0), chest=(-6, 8, 0), look=(-8, 0, 0), rh=(-5.8, 6.4, -7.4), rup=(-0.24, -0.62, -0.75), redge=(0, 0.77, -0.64), fr=(-4.2, 5.4, 34, 0, 0), fl=(3.6, -2.0, 8, 0, 0)),
         "strike", go=-5).mark("pull", c.t - 3)
    c.to(3, S.but(hip=(0, 2.0, -3.0), hipr=(18, 4, 0), belly=(10, 2, 0), chest=(16, 2, 0), look=(50, 0, 0), rh=(-9.0, 7.6, -8.0), rup=(-0.62, -0.72, -0.30), redge=(0.4, 0, -0.9), fl=(3.6, -5.0, 8, 0, 0)), "strike", go=8).mark("hit", c.t - 0.5)
    c.hold(2).to(11, S, step=(0.1, 1.0))
    out.append(c)
    # der Rempler: die linke Schulter voran
    ram = S.but(hip=(0, 2.4, -2.0), hipr=(20, 34, 0), belly=(9, 14, 0), chest=(14, 26, -4), look=(4, -10, 0), rh=(-10.4, 7.0, -3.4), rup=(-0.52, -0.74, 0.42), redge=(-0.2, -0.4, -0.9), relb=(-0.7, 0.2, 0.7), lelb=(0.9, 0.2, -0.3))
    c = Clip("rempler", S)
    c.to(7, ram.but(hip=(0, 4.8, 2.2), hipr=(14, 24, 0), fr=(-4.0, 4.6, 34, 10, 0), fl=(3.6, -2.4, 8, 0, 0)))
    c.mark("dash").to(9, ram.but(fr=(-3.8, 6.0, 24, 38, 1.6), fl=(3.4, -6.0, 8, -8, 1.2)), "io", go=84, step=(0.0, 1.0), air=2.0).mark("hit", c.t - 1.6)
    c.to(4, ram.but(hip=(0, 3.6, -1.6), fr=(-4.0, 4.6, 30, 0, 0), fl=(3.6, -4.8, 8, 0, 0)), "out", go=8).to(11, S, step=(0.1, 1.0))
    out.append(c)
    # der Stielstoß: der quer gehaltene Schaft schafft Platz
    bar = dict(rup=(-0.97, -0.20, -0.12), redge=(0.12, 0.0, -0.99))
    c = Clip("stielstoss", S)
    c.to(5, S.but(hip=(0, 2.4, 1.6), hipr=(4, 4, 0), chest=(2, 2, 0), rh=(-5.4, 5.6, -7.6), **bar))
    c.to(3.5, S.but(hip=(0, 2.0, -2.6), hipr=(13, 0, 0), belly=(5, 0, 0), chest=(9, 0, 0), look=(4, 0, 0), rh=(-4.4, 4.4, -13.4), **bar, relb=(-1, 0.3, 0.3), lelb=(1, 0.3, 0.3), fr=(-3.8, 5.0, 24, 28, 0), fl=(3.4, -5.8, 8, 0, 0)),
         "strike", go=14, step=(0.0, 0.9)).mark("hit", c.t - 0.5)
    c.hold(2).to(10, S, step=(0.1, 1.0))
    out.append(c)
    # der Stampfer
    c = Clip("stampfer", S, lift=5.0)
    c.to(8, S.but(hip=(-0.9, 0.4, 0.9), hipr=(-7, 12, -5), belly=(-4, 2, 0), chest=(-6, 8, 0), look=(8, 0, 0), rh=(-8.4, 3.6, -7.0), rup=(-0.50, -0.86, 0.06), fl=(3.2, -4.8, 6, -12, 7.0)), step=(0.1, 0.9))
    c.hold(1.5)
    c.to(3.5, S.but(hip=(0.5, 4.2, -1.6), hipr=(14, 4, 3), belly=(6, 0, 0), chest=(9, 4, 0), look=(12, 0, 0), rh=(-9.0, 8.0, -7.6), rup=(-0.52, -0.84, -0.10), fl=(3.4, -5.8, 8, 0, 0), fr=(-4.0, 3.6, 28, 12, 0)), "in").mark("hit", c.t - 0.3)
    c.shake(7, 2.2).hold(3).to(10, S, step=(0.2, 1.0))
    out.append(c)
    # das Knieholz: flach über dem Boden, wer nicht springt, fällt
    c = Clip("knieholz", S)
    c.to(8, LOW2).hold(1)
    c.through(6, SKIM, F2.but(hip=(0.8, 4.4, -1.2), hipr=(15, -32, 0), chest=(9, -26, 0)), go=7).mark("hit", c.t - 2.6)
    back(c, 12, S, step=(0.2, 1.0))
    out.append(c)

    # ================================================================== zweite Phase
    # die Raserei: fünf Hiebe ohne Atem dazwischen
    c = Clip("raserei", T)
    c.to(5, B2)
    a, b = ((-3.4, 2.4, 8, 28, 0), (3.6, -5.0, 10, 0, 0)), ((-3.8, -4.6, 14, 0, 0), (3.6, 3.0, 16, 24, 0))
    for i in range(5):
        fr, fl = a if i % 2 == 0 else b
        if i % 2 == 0:
            c.through(4.6, SLASH2, F2.but(fr=fr, fl=fl), go=8).mark("hit", c.t - 2.2)
            if i < 4:
                over(c, 4, B3.but(fr=(fr[0], fr[1] + 1.4, 12, 0, 0), fl=(fl[0], fl[1] + 1.4, 10, 0, 0)), go=3)
        else:
            c.through(4.6, REAP2, F3.but(fr=fr, fl=fl), go=8).mark("hit", c.t - 2.4)
            c.through(4, [(0.5, dict(rh=(-12.4, 3.0, -1.6), rup=(-0.80, -0.30, 0.52), redge=(-0.4, -0.5, -0.76))), (1.0, pose(B2))], B2.but(fr=(fr[0], fr[1] + 1.4, 30, 0, 0), fl=(fl[0], fl[1] + 1.4, 8, 0, 0)), ease="io", go=3)
    back(c.hold(3), 13, T, step=(0.2, 1.0))
    out.append(c)
    # der Wirbelwind: drei Drehungen quer durch alles
    c = Clip("wirbelwind", T)
    c.to(8, B2).to(4, EXT2, "in")
    t0 = c.t
    c.spin(33, 3.0, EXT2, ease="io", go=64, dance=2.2)
    for k in range(6):
        c.mark("hit", t0 + 6 + k * 4.2)
    c.to(7, EXT2.but(hip=(1.6, 2.8, 0.6), hipr=(6, 14, 6), look=(12, 10, 6), rh=(-7.8, 6.4, -7.4), rup=(-0.90, -0.24, -0.05)), "out", step=(0, 0.9)).to(12, T)
    out.append(c)
    # der Sprunghieb
    c = Clip("sprunghieb", T)
    c.to(7, B2.but(hip=(0, 6.0, 0.6), hipr=(18, 24, 0), belly=(8, 8, 0), chest=(10, 16, 0), look=(3, 0, 0), rh=(-11.0, 9.4, 1.6), rup=(-0.50, -0.14, 0.85), fr=(-3.8, 2.6, 26, 12, 0), fl=(3.6, -2.6, 8, 8, 0)))
    air = U2.but(hip=(0, -2.8, 0.4), hipr=(4, 14, 0), belly=(-8, 6, 0), chest=(-14, 12, 0), look=(10, 0, 0), rh=(-8.0, -11.4, 0.6), fr=(-3.6, 4.6, 12, 44, 4.0), fl=(3.4, -1.6, 8, 26, 7.0))
    c.mark("jump")
    around(c, 6, air, step=(0.0, 1.0)).hold(5, air.but(rh=(-8.0, -11.8, 1.2)))
    c.through(4.5, SMASH2, D2.but(hip=(0, 6.0, -1.4)), step=(0.0, 0.8)).mark("hit", c.t - 0.1)
    c.shake(8, 2.6).hold(4)
    back(c, 13, T, step=(0.2, 1.0))
    out.append(c)
    # der Baumfäller: lange ausgeholt, ein einziger Hieb
    c = Clip("baumfaeller", T)
    c.to(9, B2, "io2").hold(9, B2.but(hip=(-1.0, 2.8, 2.2), hipr=(2, 50, 0), chest=(-3, 34, -5), rh=(-10.4, 3.4, 4.6)))
    c.through(5.5, MOW2, F2.but(hip=(1.0, 3.0, -2.0)), go=26, step=(0.0, 0.7)).mark("hit", c.t - 2.0)
    c.hold(5)
    back(c, 13, T, step=(0.2, 1.0))
    out.append(c)
    # das Gebrüll: Er stemmt die Axt zur Seite und brüllt, dass man rückwärts stolpert
    c = Clip("gebruell", T)
    c.to(7, T.but(hip=(0, 4.0, 0.8), hipr=(16, 6, 0), belly=(10, 0, 0), chest=(14, 0, 0), look=(24, 0, 0), rh=(-9.6, 9.4, -6.0), rup=(-0.80, -0.46, -0.30), redge=(0.3, 0, -0.95), lhold=0.0, lh=(8.0, 11.0, -6.6), lup=(0, 0, -1)))
    c.to(4, T.but(hip=(0, 1.0, -0.6), hipr=(-4, 0, 0), belly=(-9, 0, 0), chest=(-14, 0, 0), look=(-20, 0, 0), rh=(-13.4, 5.4, -3.0), rup=(-0.72, -0.66, 0.14), redge=(0.2, 0, -0.98), lhold=0.0, lh=(13.2, 5.0, -3.4), lup=(0.3, -0.4, -0.86),
                  relb=(-0.6, 0.2, 0.6), lelb=(0.6, 0.2, 0.6), fr=(-4.4, 1.6, 26, 0, 0), fl=(4.2, -1.6, 20, 0, 0)), "strike").mark("roar", c.t - 1)
    c.shake(14, 0.9).to(10, T, step=(0.1, 1.0))
    out.append(c)
    # der Wechselhieb: in den Boden, und aus dem Boden wieder hinauf
    c = Clip("wechselhieb", T)
    c.to(7, U2)
    c.through(5, SMASH2, D2.but(hip=(0, 4.6, -2.0)), go=9, step=(0.0, 0.75)).mark("hit", c.t - 0.2)
    c.shake(3, 1.2)
    c.to(5, LOW2.but(fr=(-3.8, 4.8, 24, 20, 0), fl=(3.6, -4.8, 8, 0, 0)))
    c.through(6.5, [(0.42, dict(rh=(-8.0, 11.0, -10.4), rup=(-0.68, 0.44, -0.59), redge=(0.30, -0.55, -0.78))), (1.0, dict(rh=(5.6, -3.0, -12.0), rup=(0.26, -0.82, -0.51), redge=(0.62, -0.25, 0.74)))],
              T.but(hip=(0.6, 0.2, -1.8), hipr=(-5, -24, 0), belly=(-5, -10, 0), chest=(-8, -20, 0), look=(2, 0, 0), relb=(-0.7, 0.0, 0.2), lelb=(0.8, 0.2, 0.2), fr=(-3.4, 3.0, 10, 34, 0), fl=(3.6, -5.0, 8, 0, 0)), go=8).mark("hit", c.t - 3.6)
    c.hold(3).through(12, [(0.5, dict(rh=(-5.4, 2.6, -10.8), rup=(-0.40, -0.88, -0.26), redge=(0.3, 0.1, -0.95))), (1.0, pose(T))], T, ease="io", step=(0.2, 1.0))
    out.append(c)

    # ================================================================== Befehle
    for q, B in (("", S), ("2", T)):
        c = Clip("befehl" + q, B)
        c.to(8, S.but(hip=(0, 0.6, 0.6), hipr=(-4, 10, 0), belly=(-6, 2, 0), chest=(-11, 8, 0), look=(-12, 0, 0), rh=(-10.4, -6.4, -3.0), rup=(-0.26, -0.96, 0.0), redge=(0.3, 0, -0.95), lhold=0.0, lh=(10.6, 6.0, -5.6), lup=(0, 0, -1),
                      relb=(-0.8, -0.3, 0.2), lelb=(0.7, 0.3, 0.5)))
        c.hold(6).to(4.5, S.but(hip=(0, 2.4, -1.8), hipr=(12, -10, 0), belly=(4, -4, 0), chest=(8, -14, 0), look=(2, 0, 0), rh=(-7.4, 2.0, -12.4), rup=(0.06, -0.46, -0.89), redge=(0, 0.89, -0.46), lhold=0.0, lh=(11.0, 9.0, -1.0),
                                lup=(0, 0, -1), relb=(-0.8, 0.1, 0.4), lelb=(0.7, 0.3, 0.6), fl=(3.6, -4.8, 8, 0, 0)), "strike").mark("order", c.t - 1)
        c.hold(6).to(10, B)
        out.append(c)

    # ================================================================== er reißt sich den Pelz vom Leib
    c = Clip("bruch", S)
    c.to(7, S.but(hip=(0, 6.4, 1.4), hipr=(22, 8, 0), belly=(13, 2, 0), chest=(18, 4, 0), look=(34, 0, 0), rh=(-9.6, 11.6, -8.6), rup=(-0.40, -0.90, -0.10), redge=(0.3, 0, -0.95), lgrip=-5.9, fr=(-4.0, 6.4, 22, 46, 0), fl=(3.8, -3.2, 8, 0, 0)), "out")
    c.shake(7, 1.4).hold(6)
    c.to(5, S.but(hip=(0, 3.0, 0.4), hipr=(8, 0, 0), belly=(4, 0, 0), chest=(6, 0, 0), look=(6, 0, 0), rh=(-11.6, 7.4, -5.0), rup=(-0.60, -0.76, -0.24), redge=(0.3, 0, -0.95), lhold=0.0, lh=(2.6, 1.6, -7.6), lup=(0, 0, -1), lelb=(1, 0.4, 0.2)))
    c.to(6, S.but(hip=(0, 0.4, 0.2), hipr=(-6, 0, 0), belly=(-11, 0, 0), chest=(-18, 0, 0), look=(-26, 0, 0), rh=(-13.6, 3.6, -2.4), rup=(-0.62, -0.78, 0.06), redge=(0, 0, -1), lhold=0.0, lh=(13.6, 3.0, -2.0), lup=(0.3, -0.5, -0.8),
                  relb=(-0.6, 0.2, 0.7), lelb=(0.6, 0.2, 0.7), fr=(-4.6, 1.6, 26, 0, 0), fl=(4.4, -1.6, 20, 0, 0)), "strike").mark("break", c.t - 2)
    c.shake(16, 1.0).to(10, T)
    out.append(c)
    out += common(S, T, dict(rh=(-1.6, 13.6, -14.2), rup=(0, -1, 0.02), redge=(1, 0, -0.1), lgrip=4.4, lhold=1),
                  dict(rh=(-11.0, 11.6, -7.0), rup=(-0.05, -0.99, -0.05), redge=(-0.4, 0, -0.92), lhold=0.0, lh=(9.4, 11.6, -6.0), lup=(0, 0, -1)), grace=1.4,
                  droop=dict(rup=(-0.62, 0.10, -0.78), redge=(-0.78, 0, 0.62)), lying=dict(rh=(-12.8, 21.0, -15.6), rup=(-0.72, 0.0, -0.69), redge=(-0.69, 0, 0.72)))
    return out
