"""
Wie der Fechter kämpft: auf den Fußballen, seitlich, die Spitze immer auf den Gegner gerichtet. Fast alles ist ein Stich – schnell, weit,
aus dem ganzen Bein –, und die Linkhand fängt, was von vorn kommt.
"""
from __future__ import annotations

from .ansgar_moves import CUT
from .common_moves import common
from .kasimir_moves import LIFT, _m, left_hand, pose
from .moves import Clip, breathe, gait
from .rig import Rig

#: seitlich, die rechte Schulter vorn, die Spitze zeigt auf den Gegner; der Dolch deckt vor der Brust
S = Rig(hip=(0, 0.8, 0.4), hipr=(0, -26, 0), belly=(0, -6, 0), chest=(-1, -14, 0), look=(2, 0, 0),
        rh=(-4.8, 5.0, -11.4), rup=(0.10, -0.30, -0.95), redge=(0.1, 0.95, -0.30), relb=(-0.8, 0.6, 0.3),
        lh=(8.6, 1.0, -4.6), lup=(-0.30, -0.80, -0.52), ledge=(0.2, 0.5, -0.84), lelb=(0.8, 0.3, 0.5), fr=(-1.4, -3.2, 4, 0, 0), fl=(1.8, 3.6, 48, 0, 0))
T = S.but(hip=(0, 1.8, 0.2), hipr=(5, -22, 0), belly=(2, -6, 0), chest=(4, -12, 0), look=(3, 0, 0), rh=(-6.4, 6.4, -10.2), rup=(0.14, -0.20, -0.97), redge=(0, 0.97, -0.20), lh=(9.6, 3.0, -4.0), lup=(0.10, -0.62, -0.78),
          ledge=(0.1, 0.78, -0.62), fr=(-1.6, -3.8, 4, 0, 0), fl=(2.2, 4.0, 46, 0, 0))

#: zurückgezogen, die Klinge auf ihn gerichtet
DRAW = S.but(hip=(0.2, 1.8, 2.2), hipr=(0, -10, 0), belly=(0, 2, 0), chest=(-2, 6, 0), look=(2, 0, 0), rh=(-8.8, 3.4, -4.4), rup=(0.12, -0.10, -0.99), redge=(0, 0.99, -0.10), relb=(-0.7, 0.0, 0.7), lh=(5.6, 3.6, -9.4),
             lup=(-0.50, -0.82, -0.28), ledge=(0.2, 0.2, -0.95), fr=(-1.4, -2.0, 4, 10, 0), fl=(1.8, 4.4, 48, 0, 0))
#: der Ausfall
LUNGE = S.but(hip=(0, 3.8, -4.2), hipr=(14, -34, 0), belly=(5, -10, 0), chest=(8, -26, 0), look=(3, 0, 0), rh=(-2.6, 1.0, -14.8), rup=(0.04, -0.08, -0.99), redge=(0, 0.99, -0.08), relb=(-0.9, 0.1, 0.2),
              lh=(10.8, 2.0, 5.0), lup=(0.52, -0.60, 0.60), ledge=(0, -0.7, -0.7), lelb=(0.6, 0.0, 0.8), fr=(-1.2, -8.4, 0, 0, 0), fl=(1.8, 7.2, 44, 36, 0))
#: rechts oben ausgeholt, der Dolch deckt
RB = S.but(hip=(-0.4, 1.2, 0.8), hipr=(2, 30, 0), belly=(1, 10, 0), chest=(1, 20, -2), look=(2, -2, 0), rh=(-10.6, 0.6, 0.0), rup=(-0.56, -0.66, 0.50), redge=(-0.5, -0.1, -0.86), relb=(-0.6, 0.0, 0.8),
           lh=(3.4, 6.6, -10.0), lup=(-0.20, -0.72, -0.66), ledge=(0, 0.66, -0.72), lelb=(0.8, 0.7, 0.2), fr=(-1.8, 3.6, 44, 0, 0), fl=(1.2, -3.0, -2, 0, 0))
#: links ausgeholt mit dem Dolch, die Spitze deckt
LB = S.but(hip=(0.5, 1.3, -0.2), hipr=(4, -26, 0), belly=(2, -10, 0), chest=(3, -22, 2), look=(3, 4, 0), lh=(10.4, 1.4, 0.4), lup=(0.50, -0.70, 0.50), ledge=(0.5, -0.1, -0.86), lelb=(0.6, 0.0, 0.8),
           rh=(-4.2, 7.0, -10.0), rup=(0.16, -0.42, -0.89), redge=(0, 0.89, -0.42), relb=(-0.7, 0.7, 0.2), fr=(-1.8, 2.8, 20, 24, 0), fl=(1.8, -4.0, 6, 0, 0))
WINGS = S.but(hip=(0, 0.0, 0), hipr=(2, 0, 0), belly=(0, 0, 0), chest=(-3, 0, 0), look=(2, 0, 0), rh=(-12.6, 1.0, -2.0), rup=(-0.94, -0.30, -0.15), redge=(0.15, 0, -0.98), lh=(12.4, 1.4, -2.0), lup=(0.94, -0.30, -0.15),
              ledge=(-0.15, 0, 0.98), relb=(-0.3, 0.6, 0.4), lelb=(0.3, 0.6, 0.4), fr=(-1.4, 0.8, 10, 20, 0), fl=(1.2, -0.6, 6, 24, 0))
#: gebunden: der Dolch hält die fremde Klinge oben, die eigene liegt bereit
GUARD = S.but(hip=(0, 1.4, 0.8), hipr=(2, -10, 0), belly=(1, 0, 0), chest=(1, 0, 0), look=(3, 0, 0), rh=(-6.8, 6.6, -8.6), rup=(0.26, -0.42, -0.87), redge=(0, 0.87, -0.42), relb=(-0.8, 0.4, 0.5),
              lh=(5.0, 1.0, -11.4), lup=(-0.72, -0.68, -0.14), ledge=(-0.1, 0.1, -0.99), lelb=(0.8, 0.3, 0.3))


def back(c: Clip, ticks: float, R: Rig = S, **kw) -> Clip:
    """Von einem Hieb über vorn zurück in die Grundhaltung."""
    return c.through(ticks, [LIFT, (1.0, pose(R))], R, ease="io", **kw)


def cut(c: Clip, ticks: float, R: Rig, left: bool = False, **kw) -> Clip:
    if left:
        return c.through(ticks, left_hand(CUT) + [LIFT, (1.0, pose(R))], R, **kw)
    return c.through(ticks, CUT + left_hand([LIFT]) + [(1.0, dict(lh=R.lh, lup=R.lup, ledge=R.ledge))], R, **kw)


def full(R: Rig) -> dict:
    return {**pose(R), "lh": R.lh, "lup": R.lup, "ledge": R.ledge}


def stab(c: Clip, ticks: float, R: Rig, go: float, **kw) -> Clip:
    """Ein Stich in die Haltung ``R``; der Dolch geht derweil außen herum nach hinten."""
    return c.through(ticks, [(0.45, dict(lh=(9.4, 1.6, -6.4), lup=(0.30, -0.90, -0.30), ledge=(0.2, 0.1, -0.97))), (1.0, full(R))], R, "strike", go=go, step=(0.0, 0.9), **kw)


def clips() -> list[Clip]:
    out = [breathe("steht", S, 44, amp=0.8, weapon=0.9, weight=1.2), breathe("steht2", T, 32, amp=1.4, weapon=1.1, weight=1.5)]
    for q, B, ln in (("", S, 1.0), ("2", T, 1.4)):
        out.append(gait("geht" + q, B.but(hipr=(B.hipr[0], -14, 0), chest=(B.chest[0], -8, 0)), 17, 25, width=1.5, lift=2.0, bob=0.9, sway=0.5, roll=2.2, twist=6, lean=2 * ln, carry=0.4))
        out.append(gait("weicht" + q, B, 16, 21, width=1.5, back=True, lift=1.8, bob=0.7, sway=0.4, roll=1.8, twist=4, lean=1, carry=0.3))
        for n, sd in (("links", 1), ("rechts", -1)):
            out.append(gait(n + q, B, 16, 21, side=sd, width=2.0, lift=1.8, bob=0.7, roll=1.2, twist=3, lean=2, carry=0.3))
        out.append(gait("rennt" + q, B.but(hipr=(13, -8, 0), belly=(4, -2, 0), chest=(6, -4, 0), rh=(-9.0, 8.6, 0.6), rup=(-0.42, 0.04, 0.91), redge=(0, 0.95, -0.05), lh=(9.0, 6.4, -4.6), lup=(0.30, -0.70, -0.64), ledge=(0, 0.6, -0.7)),
                        10, 46, width=1.4, lift=4.6, bob=1.4, sway=0.4, roll=2.4, twist=10, lean=5, carry=0.9, plant=0.42, float_=1.6))

    # ================================================================== erste Phase
    c = Clip("stoss", S)
    c.to(4, DRAW)
    stab(c, 3.2, LUNGE, 18).mark("hit", c.t - 0.8)
    c.hold(1.5).to(7, S, step=(0.1, 1.0))
    out.append(c)
    # drei Stiche: hoch, tief, durch
    c = Clip("dreistoss", S)
    half = LUNGE.but(hip=(0, 1.8, -2.0), hipr=(8, -30, 0), chest=(4, -20, 0), rh=(-3.4, 0.6, -13.8), lh=(9.6, 1.4, -2.0), lup=(0.20, -0.86, -0.46), ledge=(0.1, 0.4, -0.9), fr=(-1.4, -5.0, 2, 0, 0), fl=(1.8, 4.2, 46, 14, 0))
    pull = DRAW.but(hip=(0, 1.4, 0.4), rh=(-6.8, 4.2, -8.4), rup=(0.10, -0.10, -0.99), lh=(8.4, 2.0, -6.0), lup=(-0.1, -0.86, -0.5), fr=(-1.4, -3.4, 4, 0, 0))
    c.to(3.5, pull)
    c.to(2.6, half, "strike", go=7).mark("hit", c.t - 0.7).to(2.8, pull.but(fr=(-1.4, -4.2, 2, 0, 0)), "io")
    c.to(2.6, half.but(rh=(-3.0, 5.4, -14.0), rup=(0.06, 0.12, -0.99), hip=(0, 2.6, -2.2)), "strike", go=6).mark("hit", c.t - 0.7).to(3.2, DRAW.but(rh=(-7.8, 4.0, -6.0)), "io")
    stab(c, 3, LUNGE, 15).mark("hit", c.t - 0.8)
    c.hold(1.5).to(8, S, step=(0.1, 1.0))
    out.append(c)
    # die Kreisfinte: die Spitze droht oben, kreist und kommt unten
    c = Clip("kreisfinte", S)
    c.to(4, S.but(hip=(0, 1.0, -1.0), rh=(-4.4, -0.6, -12.6), rup=(0.06, -0.24, -0.97), redge=(0, 0.97, -0.24), fr=(-1.4, -4.6, 2, 0, 0)), "out").hold(2)
    c.to(3, S.but(hip=(0, 1.8, 0.4), rh=(-6.8, 5.4, -10.0), rup=(-0.26, -0.10, -0.96), redge=(0, 0.99, -0.1)))
    c.to(3.2, LUNGE.but(hip=(0, 4.8, -4.0), rh=(-2.6, 6.8, -14.6), rup=(0.10, 0.12, -0.99), redge=(0, 0.99, 0.12)), "strike", go=16, step=(0.0, 0.9)).mark("hit", c.t - 0.8)
    c.hold(2).to(8, S, step=(0.1, 1.0))
    out.append(c)
    # Schnitt mit dem Rapier, Stich mit dem Dolch
    c = Clip("doppelschnitt", S)
    cut(c.to(4.5, RB), 4.6, LB, go=8).mark("hit", c.t - 2.0)
    pl = LB.but(hip=(0, 2.4, -2.4), hipr=(10, 24, 0), belly=(4, 8, 0), chest=(5, 20, 0), look=(3, 0, 0), lh=(4.0, 3.0, -14.0), lup=(-0.08, -0.12, -0.99), ledge=(0, 0.99, -0.12), lelb=(0.9, 0.1, 0.3), rh=(-10.4, 4.6, -1.4),
                rup=(-0.20, -0.52, -0.83), redge=(0, 0.83, -0.52), relb=(-0.7, 0.0, 0.7), fr=(-1.8, 4.0, 36, 12, 0), fl=(1.4, -5.6, 0, 0, 0))
    c.to(3.4, pl, "strike", go=9).mark("hit", c.t - 0.8)
    c.hold(1).to(8, S, step=(0.1, 1.0))
    out.append(c)
    # die Bindung (Schleife) und die Riposte
    out.append(breathe("parade", GUARD, 28, amp=0.7, weapon=0.3, weight=0.4))
    c = Clip("abwehr", GUARD)
    c.to(2.2, GUARD.but(hip=(0, 1.8, 1.6), chest=(-4, 6, 0), lh=(7.0, -0.6, -9.4), lup=(-0.56, -0.82, 0.10)), "snap").to(5, GUARD)
    out.append(c)
    c = Clip("antwort", GUARD)
    c.to(1.8, DRAW.but(hip=(0, 1.6, 1.0), rh=(-7.8, 5.0, -6.4), lh=(8.0, 0.0, -8.6), lup=(-0.40, -0.88, 0.2)), "out")
    stab(c, 2.8, LUNGE, 17).mark("hit", c.t - 0.8)
    c.hold(1).to(7, S, step=(0.1, 1.0))
    out.append(c)
    # der Flankenschritt: zur Seite, und von dort der Stich
    for n, sx in (("flanke_links", 1), ("flanke_rechts", -1)):
        c = Clip(n, S)
        c.mark("dash").to(4.5, DRAW.but(hip=(1.6 * sx, 2.6, 1.0), hipr=(4, -10, 7 * sx), fr=(-1.4 - 0.8 * sx, -2.0, 8, 16, 1.2), fl=(1.8 + 0.8 * sx, 3.8, 44, 16, 0.8)), "out")
        stab(c, 3, LUNGE.but(hip=(0.4 * sx, 3.4, -3.6)), 12).mark("hit", c.t - 0.8)
        c.hold(1).to(7, S, step=(0.1, 1.0))
        out.append(c)
    # die Flèche: im Lauf, den Arm lang, an ihm vorbei
    c = Clip("fleche", S)
    c.to(5, DRAW.but(hip=(0, 3.4, 1.6), hipr=(10, -12, 0), look=(0, 0, 0)))
    c.mark("dash").to(3, LUNGE.but(hip=(0, 1.8, -5.0), hipr=(26, -30, 0), belly=(8, -8, 0), chest=(8, -20, 0), look=(4, 0, 0), rh=(-2.6, 1.6, -16.0), fr=(-1.4, -4.0, 0, 0, 3.0), fl=(1.8, 6.0, 30, 50, 1.6)), "out", go=30, step=(0.0, 1.0), air=1.0)
    c.to(6, LUNGE.but(hip=(0, 1.6, -4.4), hipr=(24, -28, 0), belly=(8, -8, 0), chest=(8, -20, 0), look=(4, 0, 0), rh=(-2.6, 1.8, -15.4), fr=(-1.4, 5.0, 10, 44, 1.6), fl=(1.6, -5.0, 10, -8, 2.0)), "lin", go=62, step=(0.0, 1.0)).mark("hit", c.t - 4.4)
    c.to(5, S.but(hip=(0, 2.6, -0.6), hipr=(10, -20, 0), chest=(6, -10, 0), fr=(-1.4, -4.0, 4, 0, 0)), "out", go=12).to(8, S)
    out.append(c)
    # der Mantelwirbel: Umhang herum, dahinter kommt die Klinge
    c = Clip("mantelwirbel", S)
    c.to(4, RB.but(hip=(0, 2.0, 0.4)))
    c.spin(10, 1.0, WINGS.but(rh=(-12.0, 3.4, -3.4), rup=(-0.90, -0.10, -0.42), redge=(0.42, 0, -0.90)), go=10, dance=1.2, air=1.6).mark("hit", c.t - 6.2).mark("hit", c.t - 3.2)
    c.to(3, DRAW, "out")
    stab(c, 3, LUNGE, 12).mark("hit", c.t - 0.8)
    c.hold(1).to(8, S, step=(0.1, 1.0))
    out.append(c)

    # ================================================================== zweite Phase
    # der Stichregen: sechs, die man kaum zählen kann
    c = Clip("stichregen", T)
    c.to(4, pull)
    goal = [((-3.6, 0.2, -13.6), -0.16), ((-1.6, 3.4, -14.0), 0.0), ((-5.0, 5.6, -13.4), 0.10), ((-2.2, 0.4, -13.8), -0.14), ((-4.2, 3.6, -13.8), 0.02)]
    for i, (at, dip) in enumerate(goal):
        a, b = ((-1.4, -5.0, 2, 0, 0), (1.8, 4.2, 46, 14, 0)) if i % 2 == 0 else ((-1.4, -3.4, 4, 0, 0), (1.8, 2.6, 40, 0, 0))
        c.to(2.2, half.but(rh=at, rup=(0.06, dip, -0.99), redge=(0, 0.99, dip), fr=a, fl=b), "strike", go=5).mark("hit", c.t - 0.6)
        c.to(2.2, pull.but(rh=(-6.6, 3.6 + i * 0.3, -8.8), fr=a, fl=b), "io")
    c.to(3, DRAW, "out")
    stab(c, 3, LUNGE, 18).mark("hit", c.t - 0.8)
    c.hold(2.5).to(9, T, step=(0.1, 1.0))
    out.append(c)
    # der Kreuzschnitt: beide Klingen über Kreuz, dann der Stich durch die Mitte
    up = S.but(hip=(0, 0.6, 1.0), hipr=(-2, 0, 0), belly=(-3, 0, 0), chest=(-7, 0, 0), look=(2, 0, 0), rh=(-10.2, -4.0, -1.0), rup=(-0.52, -0.72, 0.46), redge=(-0.4, -0.4, -0.82), lh=(10.2, -3.6, -1.0), lup=(0.52, -0.72, 0.46),
               ledge=(0.4, -0.4, -0.82), relb=(-0.6, 0.0, 0.7), lelb=(0.6, 0.0, 0.7), fr=(-2.0, 3.2, 26, 0, 0), fl=(1.6, -2.8, 4, 10, 0))
    cross = [(0.5, dict(rh=(-6.6, -1.4, -11.0), rup=(-0.34, -0.72, -0.60), redge=(0.5, 0.35, -0.79), lh=(6.6, -0.4, -9.6), lup=(0.34, -0.72, -0.60), ledge=(-0.5, 0.35, -0.79))),
             (1.0, dict(rh=(2.4, 6.6, -13.6), rup=(0.76, 0.18, -0.62), redge=(0.60, 0.10, 0.79), lh=(-1.6, 9.0, -11.4), lup=(-0.80, 0.24, -0.55), ledge=(-0.50, 0.10, 0.86)))]
    c = Clip("kreuzschnitt", T)
    c.to(5, up).hold(1)
    c.through(4.6, cross, T.but(hip=(0, 2.4, -1.8), hipr=(12, 4, 0), belly=(6, 0, 0), chest=(8, 0, 0), look=(4, 0, 0), relb=(-0.7, 0.4, 0.2), lelb=(0.7, 0.4, 0.2), fr=(-2.0, 4.4, 24, 26, 0), fl=(1.6, -5.0, 4, 0, 0)), go=9).mark("hit", c.t - 1.7)
    c.through(5, [(0.45, dict(rh=(-4.4, 4.0, -12.6), rup=(0.20, -0.62, -0.76), redge=(0.4, 0.6, -0.68), lh=(6.0, 5.4, -11.6), lup=(-0.20, -0.80, -0.56), ledge=(0, 0.5, -0.86))), (1.0, full(DRAW))], DRAW.but(fr=(-1.4, -3.4, 4, 0, 0)), ease="io")
    stab(c, 3, LUNGE, 16).mark("hit", c.t - 0.8)
    c.hold(2).to(9, T, step=(0.1, 1.0))
    out.append(c)
    # der Sprungstoß: von oben, das ganze Gewicht hinter der Spitze
    c = Clip("sprungstoss", T)
    c.to(5, DRAW.but(hip=(0, 5.2, 1.0), hipr=(14, -10, 0), chest=(6, 2, 0), look=(-2, 0, 0), fr=(-1.6, -2.4, 6, 10, 0), fl=(2.0, 3.4, 40, 20, 0)))
    c.mark("jump").to(6, T.but(hip=(0, -2.4, 0.2), hipr=(4, -24, 0), belly=(-4, -4, 0), chest=(-8, -12, 0), look=(22, 0, 0), rh=(-9.0, -5.4, -4.6), rup=(0.10, 0.36, -0.93), redge=(0, -0.93, -0.36), relb=(-0.8, -0.3, 0.3),
                               lh=(10.4, 2.0, -2.0), lup=(0.5, -0.6, -0.6), ledge=(0, 0.6, -0.7), fr=(-1.6, -1.0, 6, 30, 5.0), fl=(1.8, 4.0, 30, 50, 4.0)), "out", step=(0.0, 1.0)).hold(3)
    c.to(4, LUNGE.but(hip=(0, 5.4, -3.6), hipr=(20, -28, 0), belly=(8, -8, 0), chest=(10, -20, 0), look=(12, 0, 0), rh=(-2.8, 6.4, -14.4), rup=(0.04, 0.50, -0.86), redge=(0, 0.86, 0.50), fr=(-1.4, -6.6, 2, 0, 0), fl=(2.0, 6.0, 40, 40, 0)),
         "in", go=10, step=(0.0, 0.8)).mark("hit", c.t - 0.4)
    c.shake(4, 0.9).hold(3).to(11, T, step=(0.2, 1.0))
    out.append(c)
    # der Rückzugsstich: Er sticht und ist schon fort
    c = Clip("rueckzugsstich", T)
    c.to(3, DRAW)
    stab(c, 2.8, LUNGE.but(hip=(0, 3.0, -3.0)), 8).mark("hit", c.t - 0.7)
    c.mark("dash").to(7, T.but(hip=(0, 0.6, 1.4), hipr=(-6, -20, 0), chest=(-4, -10, 0), fr=(-1.6, -2.4, 6, 30, 1.6), fl=(2.0, 3.0, 40, 30, 2.0)), "io", go=-50, air=3.4)
    c.to(7, T)
    out.append(c)
    # der Schattenschritt: dreimal quer durch ihn hindurch
    c = Clip("schattenschritt", T)
    past = LB.but(hip=(0, 2.8, -1.4), hipr=(12, -26, 0), belly=(4, -8, 0), chest=(7, -20, 0), look=(4, 0, 0), lh=(10.6, 5.0, 0.0), lup=(0.62, -0.34, 0.70), ledge=(0.70, 0, -0.62), fr=(-1.8, 5.0, 20, 40, 0), fl=(1.6, -5.4, 4, 0, 0))
    low = RB.but(hip=(0, 3.4, 0.8), hipr=(12, 32, 0), belly=(4, 8, 0), chest=(7, 18, 0), look=(0, 0, 0), rh=(-11.0, 5.0, 0.6), rup=(-0.62, -0.22, 0.75), redge=(-0.75, 0.0, -0.62), fr=(-2.0, 4.6, 40, 26, 0), fl=(1.4, -3.2, 0, 0, 0))
    flat = [(0.5, dict(rh=(-7.0, 4.0, -11.4), rup=(-0.80, -0.16, -0.58), redge=(0.58, 0, -0.80))), (0.76, dict(rh=(0.4, 4.0, -13.4), rup=(0.02, -0.14, -0.99), redge=(0.99, 0, 0.02))), (1.0, dict(rh=(5.0, 5.0, -12.0), rup=(0.82, -0.06, -0.57), redge=(0.57, 0, 0.82)))]
    c.to(6, low)
    for i in range(3):
        c.mark("dash").through(5, flat + left_hand([LIFT]) + [(1.0, dict(lh=past.lh, lup=past.lup, ledge=past.ledge))], past, go=68).mark("hit", c.t - 2.2)
        R = low if i < 2 else T
        c.through(6.5 if i < 2 else 6, [LIFT, (1.0, pose(R))], R, ease="io")
    c.to(5, T)
    out.append(c)
    # der Wirbelstoß: Drehung, Schnitt, Stich
    c = Clip("wirbelstoss", T)
    c.to(4, RB)
    c.spin(8, 1.0, WINGS.but(rh=(-12.4, 3.0, -3.0), rup=(-0.92, -0.14, -0.36), redge=(0.36, 0, -0.93)), go=16, dance=1.2, air=2.2).mark("hit", c.t - 4.8).mark("hit", c.t - 2.4)
    c.to(2.6, DRAW, "out")
    c.mark("dash")
    stab(c, 4, LUNGE.but(hip=(0, 4.2, -4.6)), 46).mark("hit", c.t - 1.0)
    c.hold(2.5).to(9, T, step=(0.1, 1.0))
    out.append(c)

    # ================================================================== Befehle: der Gruß, dann die Spitze nach vorn
    for q, B in (("", S), ("2", T)):
        c = Clip("befehl" + q, B)
        c.to(7, B.but(hip=(0, 0.0, 0.4), hipr=(-2, 0, 0), belly=(-3, 0, 0), chest=(-6, 0, 0), look=(-8, 0, 0), rh=(-9.0, -6.6, -3.8), rup=(-0.06, -0.99, 0.0), redge=(0, 0, -1), relb=(-0.8, -0.3, 0.2), lh=(8.8, 8.0, -3.6), lup=(0.3, -0.5, -0.8), ledge=(0, 0.8, -0.5),
                      fr=(-1.4, 1.4, 12, 0, 0), fl=(1.4, -1.4, 6, 0, 0)))
        c.hold(5).to(4, B.but(hip=(0, 1.6, -1.8), hipr=(8, -20, 0), chest=(4, -16, 0), look=(2, 0, 0), rh=(-4.4, 0.4, -13.6), rup=(0.08, -0.20, -0.98), redge=(0, 0.98, -0.20), relb=(-0.8, 0.0, 0.4), fr=(-1.4, -4.8, 2, 0, 0)), "strike").mark("order", c.t - 1)
        c.hold(6).to(8, B)
        out.append(c)

    # ================================================================== das Wams reißt
    c = Clip("bruch", S)
    c.to(7, S.but(hip=(0, 6.4, 1.0), hipr=(18, 0, 0), belly=(12, 0, 0), chest=(16, 0, 0), look=(34, 0, 0), rh=(-8.6, 11.8, -8.6), rup=(-0.30, 0.34, -0.89), redge=(0, -0.8, -0.55), lh=(7.8, 11.8, -9.4), lup=(0.30, 0.10, -0.94),
                  ledge=(0, -0.8, -0.55), fr=(-1.8, -3.4, 6, 0, 0), fl=(2.0, 6.0, 40, 44, 0)), "out")
    c.shake(7, 0.9).hold(6)
    c.to(6, S.but(hip=(0, -0.2, 0), hipr=(-3, 0, 0), belly=(-8, 0, 0), chest=(-14, 0, 0), look=(-14, 0, 0), rh=(-13.0, 2.2, -3.0), rup=(-0.62, -0.78, 0), redge=(0, 0, -1), lh=(13.0, 2.2, -3.0), lup=(0.62, -0.78, 0),
                  ledge=(0, 0, -1), fr=(-1.8, 0.8, 24, 0, 0), fl=(1.8, -0.8, 24, 0, 0)), "strike").mark("break", c.t - 3)
    c.hold(6)
    # zwei Schnitte in die leere Luft: Es kann weitergehen
    near = T.but(rh=(-8.6, 2.4, -10.2), rup=(-0.30, -0.86, -0.42), redge=(0.4, 0.3, -0.86))
    c.to(5, near).swing(6, -360, axis=(0.0, 0.0, 1), body=near, center=near.rh, ease="io").to(7, T)
    out.append(c)
    out += common(S, T, dict(rh=(-7.6, 9.6, -10.4), rup=(-0.16, 0.44, -0.88), redge=(0, -0.88, -0.44), lhold=0.0, lh=(6.6, 11.6, -8.4), lup=(0.20, 0.10, -0.97), ledge=(0, -0.97, -0.10)),
                  dict(rh=(-10.0, 9.4, -7.6), rup=(-0.16, 0.42, -0.90), redge=(0, -0.90, -0.42), lh=(8.8, 9.4, -7.4), lup=(0.40, -0.60, -0.70), ledge=(0, 0.70, -0.6)), grace=0.9)
    return out


__all__ = ["S", "T", "clips", "_m"]
