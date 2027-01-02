"""
Wie Graf Ansgar sich bewegt: aufrecht, leichtfüßig, sparsam – ein Tänzer. Kaum ein Hieb ohne Parade davor, kaum eine Parade ohne
Antwort. Die Klingen gehen immer nacheinander, nie zugleich; nur in der Schere treffen sie sich.
"""
from __future__ import annotations

from .common_moves import common
from .kasimir_moves import LIFT, _m, left_hand, pose
from .moves import Clip, breathe, gait
from .rig import Rig

#: seitlich, linke Klinge vorn und tief, rechte hoch hinten
S = Rig(hip=(0, 0.7, 0.4), hipr=(0, 30, 0), belly=(0, 6, 0), chest=(-1, 10, 0), look=(2, 0, 0),
        rh=(-7.4, 1.6, 0.2), rup=(0.06, -0.62, -0.78), redge=(0.1, 0.78, -0.62), relb=(-0.7, -0.1, 0.7),
        lh=(3.2, 7.4, -9.8), lup=(-0.10, -0.60, -0.80), ledge=(0, 0.80, -0.60), lelb=(0.7, 0.7, 0.2), fr=(-1.8, 3.6, 46, 0, 0), fl=(1.0, -3.0, -4, 0, 0))
T = S.but(hip=(0, 1.5, 0.4), hipr=(4, 28, 0), belly=(2, 6, 0), chest=(3, 10, 0), look=(4, 0, 0), rh=(-9.6, 2.0, -1.4), rup=(-0.52, -0.68, 0.50), redge=(0, -0.68, -0.72), lh=(4.0, 8.0, -9.0),
          lup=(0.30, -0.42, -0.86), ledge=(0.2, 0.86, -0.42), fr=(-2.2, 4.0, 44, 0, 0), fl=(1.2, -3.4, -2, 0, 0))

# ---- Haltungen
#: rechte Klinge rechts oben hinten, linke deckt vorn
RB = S.but(hip=(-0.4, 1.2, 0.8), hipr=(2, 36, 0), belly=(1, 10, 0), chest=(1, 20, -2), look=(2, -2, 0), rh=(-10.6, 0.4, 0.2), rup=(-0.58, -0.66, 0.48), redge=(-0.5, -0.1, -0.86), relb=(-0.6, 0.0, 0.8),
           lh=(3.2, 7.6, -9.8), lup=(-0.16, -0.52, -0.84), ledge=(0, 0.84, -0.52), fr=(-2.0, 3.8, 46, 0, 0))
#: linke Klinge links oben hinten, rechte deckt vorn
LB = S.but(hip=(0.5, 1.3, -0.2), hipr=(4, -26, 0), belly=(2, -10, 0), chest=(3, -22, 2), look=(3, 4, 0), lh=(10.6, 0.4, 0.2), lup=(0.58, -0.66, 0.48), ledge=(0.5, -0.1, -0.86), lelb=(0.6, 0.0, 0.8),
           rh=(-4.2, 7.6, -9.8), rup=(0.16, -0.52, -0.84), redge=(0, 0.84, -0.52), relb=(-0.7, 0.7, 0.2), fr=(-1.8, 2.8, 20, 24, 0), fl=(1.8, -4.0, 6, 0, 0))
RB2, LB2 = (R.but(hip=(R.hip[0], 2.0, R.hip[2])) for R in (RB, LB))
#: die rechte Klinge von rechts oben nach links unten; danach zieht sie sich vorn wieder in die Deckung
CUT = [(0.40, dict(rh=(-8.4, 0.8, -9.6), rup=(-0.54, -0.60, -0.58), redge=(0.40, 0.42, -0.81))), (0.70, dict(rh=(-1.6, 3.6, -13.0), rup=(0.14, -0.20, -0.97), redge=(0.76, 0.64, -0.02))),
       (1.0, dict(rh=(3.8, 7.4, -11.6), rup=(0.86, 0.18, -0.47), redge=(0.46, 0.10, 0.88)))]


def cut(c: Clip, ticks: float, R: Rig, left: bool = False, **kw) -> Clip:
    """Ein Schnitt mit der rechten (``left``: der linken) Klinge; die andere geht derweil über vorn in die Haltung ``R``."""
    if left:
        return c.through(ticks, left_hand(CUT) + [LIFT, (1.0, pose(R))], R, **kw)
    return c.through(ticks, CUT + left_hand([LIFT]) + [(1.0, dict(lh=R.lh, lup=R.lup, ledge=R.ledge))], R, **kw)


#: weit offen, die Klingen schräg nach vorn außen
OPEN = S.but(hip=(0, 1.8, 1.4), hipr=(0, 6, 0), belly=(-2, 0, 0), chest=(-6, 0, 0), look=(2, 0, 0), rh=(-12.0, 2.6, -3.4), rup=(-0.76, -0.24, -0.60), redge=(0.62, 0, -0.78), lh=(12.0, 2.6, -3.4), lup=(0.76, -0.24, -0.60),
             ledge=(-0.62, 0, -0.78), fr=(-2.2, 3.4, 30, 0, 0), fl=(1.6, -2.6, 4, 10, 0))
#: über Kreuz geschlossen, die rechte vor der linken
SHUT = S.but(hip=(0, 2.0, -2.0), hipr=(9, 4, 0), belly=(4, 0, 0), chest=(7, 0, 0), look=(3, 0, 0), rh=(-3.4, 3.8, -13.8), rup=(0.58, -0.14, -0.80), redge=(0.80, 0, 0.58), lh=(3.4, 5.6, -12.0), lup=(-0.58, -0.10, -0.81),
             ledge=(-0.81, 0, 0.58), fr=(-2.0, 4.6, 26, 26, 0), fl=(1.4, -5.2, 2, 0, 0))
#: gestreckt wie ein Fechter
LUNGE = S.but(hip=(0, 3.6, -4.0), hipr=(14, -22, 0), belly=(5, -8, 0), chest=(8, -24, 0), look=(3, 0, 0), rh=(-3.4, 0.8, -14.6), rup=(0.10, -0.10, -0.99), redge=(0, 0.99, -0.10), relb=(-0.9, 0.1, 0.2),
              lh=(11.4, 3.6, 3.2), lup=(0.62, -0.50, 0.60), ledge=(0, -0.7, -0.5), lelb=(0.6, 0.2, 0.7), fr=(-1.8, 7.2, 34, 34, 0), fl=(1.0, -8.0, 0, 0, 0))
WINGS = S.but(hip=(0, -0.2, 0), hipr=(2, 0, 0), chest=(-3, 0, 0), look=(2, 0, 0), rh=(-12.8, 0.0, -1.6), rup=(-0.95, -0.30, 0.0), redge=(0, 0, -1), lh=(12.8, 0.0, -1.6), lup=(0.95, -0.30, 0.0), ledge=(0, 0, 1),
              relb=(-0.3, 0.6, 0.4), lelb=(0.3, 0.6, 0.4), fr=(-1.4, 0.8, 10, 20, 0), fl=(1.2, -0.6, 6, 24, 0))
#: gekreuzt gedeckt
GUARD = S.but(hip=(0, 1.4, 0.6), hipr=(2, 14, 0), belly=(1, 4, 0), chest=(1, 6, 0), look=(3, 0, 0), rh=(-5.4, 4.0, -11.4), rup=(0.60, -0.79, -0.12), redge=(-0.2, 0, -0.98), relb=(-0.8, 0.4, 0.4),
              lh=(5.4, 5.0, -9.8), lup=(-0.60, -0.79, -0.12), ledge=(0.2, 0, -0.98), lelb=(0.8, 0.4, 0.4), fr=(-1.8, 3.2, 36, 0, 0), fl=(1.4, -3.0, 0, 0, 0))


def clips() -> list[Clip]:
    out = [breathe("steht", S, 66, amp=0.8, weapon=0.8, weight=0.8), breathe("steht2", T, 38, amp=1.4, weapon=1.0, weight=1.2)]
    for q, B, ln in (("", S, 1.0), ("2", T, 1.4)):
        W = B if q else B.but(rh=(-8.4, 1.4, -1.0), rup=(-0.04, -0.66, -0.75))
        out.append(gait("geht" + q, W.but(hipr=(B.hipr[0], 10, 0), chest=(B.chest[0], 6, 0)), 18, 25, width=1.4, lift=1.9, bob=0.7, sway=0.6, roll=2.4, twist=7, lean=2 * ln, carry=0.5))
        out.append(gait("weicht" + q, B, 18, 21, width=1.4, back=True, lift=1.7, bob=0.5, sway=0.5, roll=2.0, twist=5, lean=1, carry=0.4))
        for n, sd in (("links", 1), ("rechts", -1)):
            out.append(gait(n + q, B, 17, 21, side=sd, width=2.0, lift=1.7, bob=0.5, roll=1.2, twist=3, lean=2, carry=0.3))
        run = B.but(hipr=(12, 8, 0), belly=(4, 2, 0), chest=(6, 4, 0), rh=(-9.0, 8.4, 1.2), rup=(-0.42, 0.02, 0.91), redge=(0, 0.95, -0.05), lh=(9.0, 7.4, -3.0), lup=(0.52, -0.40, -0.75), ledge=(0, 0.75, -0.5))
        out.append(gait("rennt" + q, run, 10.5, 46, width=1.4, lift=4.4, bob=1.3, sway=0.4, roll=2.4, twist=10, lean=5, carry=0.9, plant=0.43, float_=1.5))

    # ================================================================== erste Phase
    c = Clip("doppelhieb", S)
    cut(c.to(5, RB), 5, LB, go=6).mark("hit", c.t - 2.1)
    cut(c, 5, RB.but(hip=(0, 1.2, -0.4), hipr=(3, 14, 0), chest=(3, 10, 0), belly=(1, 4, 0), rh=(-9.6, 1.0, -1.4), fr=(-1.8, 2.0, 24, 0, 0)), True, go=6).mark("hit", c.t - 2.1)
    c.to(8, S, step=(0.2, 1.0))
    out.append(c)
    # der Ausfall: gestreckt wie ein Fechter
    c = Clip("ausfall", S)
    c.to(6, S.but(hip=(-0.2, 1.8, 2.0), hipr=(-2, 40, 0), chest=(-2, 22, 0), rh=(-9.6, 2.4, 1.6), rup=(0.10, -0.12, -0.99), redge=(0, 0.99, -0.12), lh=(2.6, 5.0, -10.0), lup=(-0.4, -0.9, -0.2), ledge=(0.4, 0, -0.9), fl=(1.0, -2.2, -4, 12, 0)))
    c.through(3.5, [(0.45, dict(lh=(9.0, 1.8, -7.6), lup=(0.55, -0.82, -0.15), ledge=(0.2, -0.1, -0.97))), (1.0, {**pose(LUNGE), "lh": LUNGE.lh, "lup": LUNGE.lup, "ledge": LUNGE.ledge})], LUNGE, "strike", go=16, step=(0.0, 0.9)).mark("hit", c.t - 0.8)
    c.hold(2.5).to(8, S, step=(0.1, 1.0))
    out.append(c)
    # die Parade (Schleife) und die Antwort
    out.append(breathe("parade", GUARD, 30, amp=0.7, weapon=0.3, weight=0.3))
    c = Clip("abwehr", GUARD)
    c.to(2.5, GUARD.but(hip=(0, 1.8, 1.4), chest=(-3, 16, 0), rh=(-8.2, 1.6, -8.6), rup=(0.1, -0.97, 0.2), lh=(8.2, 3.0, -8.6), lup=(-0.1, -0.97, 0.2)), "snap").to(5, GUARD)
    out.append(c)
    c = Clip("antwort", GUARD)
    cut(c.to(2.5, RB.but(hip=(0, 1.6, 0.2), rh=(-10.4, 0.0, -1.4)), "out"), 4.5, LB, go=12).mark("hit", c.t - 1.9)
    cut(c, 4.5, S.but(hip=(0, 1.6, -0.6), hipr=(3, 16, 0), rh=(-9.4, 1.0, -2.0)), True, go=6).mark("hit", c.t - 1.9)
    c.to(8, S, step=(0.2, 1.0))
    out.append(c)
    # der Seitschritt: aus dem Weg, und im Vorbeigehen ein Schnitt
    for n, sx in (("seit_links", 1), ("seit_rechts", -1)):
        c = Clip(n, S)
        c.mark("dash").to(4, S.but(hip=(1.6 * sx, 2.6, 0), hipr=(4, 30 - 20 * sx, 6 * sx), chest=(2, 10, 0), rh=(-10.0 + 1.0 * sx, 1.6, -0.6), rup=(-0.5, -0.7, 0.5), redge=(-0.5, -0.1, -0.86), fr=(-1.8 - 0.8 * sx, 2.4, 30, 20, 1.0),
                                   fl=(1.4 + 0.8 * sx, -1.8, 4, 10, 0.4)), "out")
        cut(c, 5, LB.but(hip=(0.4 * sx, 1.8, -0.6)), go=6).mark("hit", c.t - 2.1)
        c.through(8, [LIFT, (1.0, pose(S))], S, ease="io")
        out.append(c)
    # der Schwanentanz: eine Drehung, beide Klingen ausgebreitet wie Flügel
    c = Clip("schwanentanz", S)
    c.to(6, RB.but(hip=(0, 2.4, 0.4), lh=(8.6, 5.0, -7.6), lup=(0.7, -0.4, -0.5)))
    c.spin(13, 1.5, WINGS, go=16, dance=1.0, air=2.0).mark("hit", c.t - 9.5).mark("hit", c.t - 6.5).mark("hit", c.t - 3.5)
    c.spin(3, 0.5, S.but(hip=(0, 2.4, 0), rh=(-9.0, 2.0, -2.0)), ease="out")
    c.to(8, S)
    out.append(c)
    # die Schere: beide Klingen schließen sich über Kreuz
    c = Clip("schere", S)
    c.to(8, OPEN).hold(1.5)
    c.to(4, SHUT, "strike", go=10).mark("hit", c.t - 1.2)
    c.hold(3).to(9, S, step=(0.1, 1.0))
    out.append(c)
    o = _order(S)
    o.name = "befehl"
    out.append(o)

    # ================================================================== zweite Phase
    c = Clip("klingentanz", T)
    c.to(4, RB2)
    feet = [((-1.8, 2.8, 20, 24, 0), (1.8, -4.0, 6, 0, 0)), ((-1.8, -3.4, 24, 0, 0), (1.6, 2.6, 14, 22, 0))]
    for i in range(4):
        fr, fl = feet[i % 2]
        cut(c, 4.2, (RB2 if i % 2 else LB2).but(fr=fr, fl=fl), i % 2 == 1, go=7).mark("hit", c.t - 1.8)
    c.spin(9, 1.0, WINGS.but(hip=(0, 0.6, 0)), go=12, dance=1.0, air=2.0).mark("hit", c.t - 6.0).mark("hit", c.t - 2.6)
    cut(c.to(3, RB2), 4.2, LB2, go=7).mark("hit", c.t - 1.8)
    cut(c, 4.2, OPEN.but(hip=(0, 1.8, 0.6)), True, go=6).mark("hit", c.t - 1.8)
    c.through(3, left_hand([LIFT]) + [(1.0, {**pose(OPEN), "lh": OPEN.lh, "lup": OPEN.lup, "ledge": OPEN.ledge})], OPEN, ease="io")
    c.to(4, SHUT.but(hip=(0, 2.4, -2.0)), "strike", go=10).mark("hit", c.t - 1.2)
    c.hold(4).to(10, T, step=(0.2, 1.0))
    out.append(c)
    # die Pfeilschritte: dreimal quer durch den Gegner
    c = Clip("pfeilschritt", T)
    low = T.but(hip=(0, 3.4, 0.8), hipr=(12, 32, 0), belly=(4, 8, 0), chest=(7, 18, 0), look=(0, 0, 0), rh=(-11.0, 5.0, 0.6), rup=(-0.62, -0.22, 0.75), redge=(-0.75, 0.0, -0.62), relb=(-0.6, 0.0, 0.8), lh=(4.6, 7.6, -9.4), lup=(0.1, -0.3, -0.95),
                fr=(-2.0, 4.6, 40, 26, 0), fl=(1.4, -3.2, 0, 0, 0))
    past = LB2.but(hip=(0, 2.8, -1.4), hipr=(12, -26, 0), belly=(4, -8, 0), chest=(7, -20, 0), look=(4, 0, 0), lh=(10.6, 5.4, 0.0), lup=(0.62, -0.30, 0.72), ledge=(0.72, 0, -0.6), fr=(-1.8, 5.0, 20, 40, 0), fl=(1.6, -5.4, 4, 0, 0))
    flat = [(0.5, dict(rh=(-7.0, 4.0, -11.4), rup=(-0.80, -0.16, -0.58), redge=(0.58, 0, -0.80))), (0.76, dict(rh=(0.4, 4.0, -13.4), rup=(0.02, -0.14, -0.99), redge=(0.99, 0, 0.02))), (1.0, dict(rh=(5.0, 5.0, -12.0), rup=(0.82, -0.06, -0.57), redge=(0.57, 0, 0.82)))]
    c.to(7, low)
    for i in range(3):
        c.mark("dash").through(5, flat + left_hand([LIFT]) + [(1.0, dict(lh=past.lh, lup=past.lup, ledge=past.ledge))], past, go=70).mark("hit", c.t - 2.2)
        R = low if i < 2 else T
        c.through(7 if i < 2 else 5, [LIFT, (1.0, pose(R))], R, ease="io")
    c.to(7, T)
    out.append(c)
    o = _order(T)
    o.name = "befehl2"
    out.append(o)

    # ================================================================== er reißt den Harnisch ab
    c = Clip("bruch", S)
    c.to(8, S.but(hip=(0, 6.6, 1.0), hipr=(18, 10, 0), belly=(12, 0, 0), chest=(16, 0, 0), look=(34, 0, 0), rh=(-8.6, 11.8, -8.6), rup=(-0.34, 0.40, -0.85), redge=(0, -0.8, -0.55), lh=(7.8, 11.8, -9.4), lup=(0.30, 0.40, -0.86),
                  ledge=(0, -0.8, -0.55), fr=(-2.0, 6.0, 20, 44, 0), fl=(1.8, -3.4, 4, 0, 0)), "out")
    c.shake(8, 1.0).hold(8)
    c.to(7, S.but(hip=(0, -0.2, 0), hipr=(-3, 0, 0), belly=(-8, 0, 0), chest=(-14, 0, 0), look=(-14, 0, 0), rh=(-13.0, 2.2, -3.0), rup=(-0.66, -0.75, 0), redge=(0, 0, -1), lh=(13.0, 2.2, -3.0), lup=(0.66, -0.75, 0),
                  ledge=(0, 0, -1), fr=(-1.8, 0.8, 24, 0, 0), fl=(1.8, -0.8, 24, 0, 0)), "strike").mark("break", c.t - 3)
    c.hold(10)
    spin = T.but(rh=(-9.4, 1.6, -9.4), lh=(9.4, 1.6, -9.4))
    c.arcs(8, spin, r=dict(deg=360, axis=(0, 0, 1), center=(-13.0, 2.2, -3.0), shift=(3.6, -0.6, -6.4)), l=dict(deg=-360, axis=(0, 0, 1), center=(13.0, 2.2, -3.0), shift=(-3.6, -0.6, -6.4)), ease="io").to(6, T)
    out.append(c)
    out += common(S, T, dict(rh=(-6.6, 5.6, -11.4), rup=(0.10, 0.94, -0.30), redge=(0, -0.30, -0.94), lhold=0.0, lh=(6.6, 5.6, -11.4), lup=(-0.10, 0.94, -0.30), ledge=(0, -0.30, -0.94)),
                  dict(rh=(-9.4, 8.4, -7.6), rup=(-0.10, 0.70, -0.70), redge=(0, -0.70, -0.70), lh=(8.8, 9.4, -7.4), lup=(0.55, -0.40, -0.73), ledge=(0, 0.73, -0.4)), grace=0.9)
    return out


def _order(B: Rig) -> Clip:
    """Der Befehl: beide Klingen hoch über Kreuz, dann weist die rechte nach vorn."""
    up = B.but(hip=(0, 0.0, 0.4), hipr=(-3, 8, 0), belly=(-4, 0, 0), chest=(-9, 4, 0), look=(-10, 0, 0), rh=(-7.0, -5.4, -7.4), rup=(0.40, -0.91, -0.05), redge=(0, 0, -1), lh=(7.0, -4.8, -8.8), lup=(-0.40, -0.91, -0.05),
               ledge=(0, 0, -1), relb=(-0.8, 0.0, 0.3), lelb=(0.8, 0.0, 0.3))
    c = Clip("befehl2", B)
    c.to(9, up).hold(5)
    c.to(5, B.but(hip=(0, 1.6, -1.4), hipr=(8, -8, 0), chest=(5, -14, 0), look=(2, 0, 0), rh=(-6.4, 0.8, -12.6), rup=(0.10, -0.36, -0.93), redge=(0, 0.93, -0.36), lh=(10.4, 7.0, -1.6), lup=(0.55, -0.40, -0.73), ledge=(0, 0.73, -0.4),
                  fl=(1.6, -4.4, 0, 0, 0)), "strike").mark("order", c.t - 1.5)
    c.hold(6).to(9, B)
    return c
