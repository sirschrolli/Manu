"""
Wie Fürst Kasimir sich bewegt: federnd, mit Schwung und viel Eitelkeit. Die Doppelklinge steht nie still – sie dreht sich vor ihm wie
ein Rad, trifft mit dem einen Ende und gleich darauf mit dem anderen. In der zweiten Phase springt sie auseinander: zwei Klingen,
Schlag auf Schlag.

Die Doppelklinge ragt nach beiden Seiten anderthalb Blöcke hinaus. Deshalb liegt der Schaft immer quer vor der Brust oder läuft ganz
links oder rechts am Leib vorbei: Schlägt das obere Ende von rechts nach links, steht das untere danach links hinter ihm – und holt von
dort schon zum Gegenschlag aus (:func:`mirror`: derselbe Hieb spiegelbildlich, mit dem anderen Ende).
"""
from __future__ import annotations

from .common_moves import common
from .morwen_moves import _twin
from .moves import Clip, breathe, gait
from .rig import Rig

HOLD = -4.4                                                      # Abstand der Fäuste an der Doppelklinge
S = Rig(hip=(0, 1.0, 0.2), hipr=(2, 18, 0), belly=(1, 5, 0), chest=(1, 10, 0), look=(3, 0, 0),
        rh=(-3.4, 5.2, -8.2), rup=(-0.74, -0.66, 0.06), redge=(0.1, 0.0, -0.99), relb=(-0.9, 0.3, 0.4), lgrip=HOLD, lhold=1, lelb=(0.8, 0.6, 0.2),
        fr=(-2.8, 3.2, 26, 0, 0), fl=(2.2, -2.8, 4, 0, 0))
#: zweite Phase: zwei Klingen, die linke tief vorn, die rechte über der Schulter
T = Rig(hip=(0, 1.5, 0.2), hipr=(5, 20, 0), belly=(2, 5, 0), chest=(3, 10, 0), look=(4, 0, 0),
        rh=(-9.6, 3.2, -3.0), rup=(-0.44, -0.80, 0.34), redge=(0.2, -0.4, -0.9), relb=(-0.9, 0.2, 0.5),
        lh=(5.6, 8.2, -7.4), lup=(-0.14, -0.44, -0.88), ledge=(0, 0.88, -0.44), lelb=(0.8, 0.6, 0.2), fr=(-2.8, 3.6, 28, 0, 0), fl=(2.2, -3.0, 4, 0, 0))


def _m(v: tuple) -> tuple:
    return (-v[0], *v[1:])


def mirror_key(k: dict) -> dict:
    """Eine Lage der Doppelklinge gespiegelt: links führt, das andere Ende schlägt."""
    up = k["rup"]
    n = sum(a * a for a in up) ** 0.5
    left = tuple(a + b / n * HOLD for a, b in zip(k["rh"], up))
    return dict(rh=_m(left), rup=tuple(-a for a in _m(up)), redge=_m(k["redge"]), lgrip=HOLD)


def mirror(R: Rig) -> Rig:
    """Eine ganze Haltung gespiegelt (Doppelklinge in beiden Händen)."""
    def turn(v):
        return (v[0], -v[1], -v[2])
    k = mirror_key(dict(rh=R.rh, rup=R.rup, redge=R.redge))
    return R.but(hip=_m(R.hip), hipr=turn(R.hipr), belly=turn(R.belly), chest=turn(R.chest), look=turn(R.look), relb=_m(R.lelb), lelb=_m(R.relb), fr=_m(R.fl), fl=_m(R.fr), **k)


def mirror2(R: Rig) -> Rig:
    """Eine Haltung mit zwei Klingen gespiegelt."""
    def turn(v):
        return (v[0], -v[1], -v[2])
    return R.but(hip=_m(R.hip), hipr=turn(R.hipr), belly=turn(R.belly), chest=turn(R.chest), look=turn(R.look), relb=_m(R.lelb), lelb=_m(R.relb), fr=_m(R.fl), fl=_m(R.fr),
                 rh=_m(R.lh), rup=_m(R.lup), redge=_m(R.ledge), lh=_m(R.rh), lup=_m(R.rup), ledge=_m(R.redge))


def left_hand(keys: list) -> list:
    """Der Weg der rechten Klinge gespiegelt für die linke."""
    return [(t, dict(lh=_m(k["rh"]), lup=_m(k["rup"]), ledge=_m(k["redge"]))) for t, k in keys]


def pose(R: Rig) -> dict:
    return dict(rh=R.rh, rup=R.rup, redge=R.redge)


# ---- die Doppelklinge
#: rechts hinten ausgeholt
R0 = S.but(hip=(-0.6, 1.8, 1.4), hipr=(3, 36, 0), belly=(1, 12, 0), chest=(0, 24, -3), look=(3, -4, 0), rh=(-9.0, 4.6, 0.8), rup=(-0.36, -0.34, 0.87), redge=(-0.88, 0, -0.36),
           relb=(-0.6, 0.0, 0.8), lelb=(0.6, 0.7, 0.0), fr=(-3.0, 4.0, 40, 0, 0), fl=(2.2, -3.0, 4, 0, 0))
#: nach links durchgezogen: der Schaft läuft links am Leib vorbei
R1 = S.but(hip=(0.8, 1.8, -1.0), hipr=(7, -34, 0), belly=(3, -14, 0), chest=(6, -26, 3), look=(4, 2, 0), rh=(10.6, 4.4, -9.0), rup=(0.26, -0.12, -0.96), redge=(0.96, 0, 0.26),
           relb=(-0.6, 0.4, 0.4), lelb=(0.9, 0.4, 0.3), fr=(-2.4, 2.8, 6, 30, 0), fl=(2.6, -4.6, 8, 0, 0))
#: über der rechten Schulter
HI = S.but(hip=(0, 0.2, 1.0), hipr=(-4, 18, 0), belly=(-6, 8, 0), chest=(-9, 14, 0), look=(-2, 0, 0), rh=(-9.4, -7.6, -0.4), rup=(-0.34, -0.60, 0.72), redge=(0, -0.76, -0.64),
           relb=(-1, -0.2, 0.0), lelb=(1, -0.1, 0.0))
L0, L1, HL = mirror(R0), mirror(R1), mirror(HI)
#: im Profil ausgeholt, dann weit nach vorn gestoßen
COIL = S.but(hip=(-0.4, 2.2, 2.4), hipr=(-2, -6, 0), belly=(0, -10, 0), chest=(-2, -28, 0), look=(3, 0, 0), rh=(5.2, 5.6, -5.4), rup=(-0.22, -0.06, -0.97), redge=(0, 1, -0.06),
             relb=(-0.6, 0.0, 0.8), lelb=(0.6, 0.5, 0.1), fr=(-2.8, 4.6, 40, 0, 0), fl=(2.0, -2.2, 0, 10, 0))
LUNGE = S.but(hip=(0, 3.0, -3.6), hipr=(14, -26, 0), belly=(5, -12, 0), chest=(8, -28, 0), look=(4, 0, 0), rh=(6.8, 4.4, -13.4), rup=(-0.26, -0.04, -0.96), redge=(0, 1, 0),
              relb=(-0.8, 0.4, 0.3), lelb=(0.8, 0.5, 0.4), fr=(-2.6, 6.6, 22, 36, 0), fl=(2.0, -7.2, 2, 0, 0))
#: der Schaft quer vor der Brust
FLAT = S.but(hip=(0, 0.0, 0), hipr=(4, 0, 0), chest=(2, 0, 0), look=(4, 0, 0), rh=(-2.4, 4.4, -9.6), rup=(-0.98, -0.12, -0.10), redge=(0, 0, -1), relb=(-1, 0.3, 0.3), lelb=(1, 0.3, 0.3),
             fr=(-2.4, 2.4, 10, 40, 1.6), fl=(2.0, -0.4, 6, 30, 3.0))
HUB = S.but(hip=(0, 1.6, -0.4), hipr=(6, 8, 0), belly=(2, 2, 0), chest=(4, 8, 0), look=(3, 0, 0), rh=(-2.6, -1.8, -12.8), rup=(-0.98, -0.05, -0.10), redge=(-0.1, 0, -1), lhold=0.0, lh=(9.8, 6.6, 0.6),
            lup=(0.2, 0, -1), lelb=(0.6, 0.2, 0.7), relb=(-0.9, 0.4, 0.2), fr=(-2.6, 3.6, 24, 0, 0), fl=(2.2, -3.6, 4, 0, 0))

MOW = [(0.50, dict(rh=(-6.0, 4.6, -11.0), rup=(-0.87, -0.10, -0.48), redge=(0.48, 0, -0.87))), (0.77, dict(rh=(5.4, 4.6, -12.4), rup=(-0.21, -0.10, -0.97), redge=(0.97, 0, -0.21))), (1.0, pose(R1))]
SLASH = [(0.35, dict(rh=(-8.0, -2.6, -11.0), rup=(-0.74, -0.64, -0.22), redge=(0.30, 0.10, -0.95))), (0.65, dict(rh=(2.4, 2.6, -13.0), rup=(-0.56, -0.12, -0.82), redge=(0.70, 0.55, -0.45))),
         (1.0, dict(rh=(11.0, 6.2, -9.6), rup=(0.28, 0.12, -0.95), redge=(0.85, 0.10, 0.40)))]
MOW_L, SLASH_L = ([(t, mirror_key(k)) for t, k in keys] for keys in (MOW, SLASH))
CHOP = [(0.45, dict(rh=(-10.2, -7.0, -10.0), rup=(-0.02, -0.86, -0.50), redge=(0, 0.50, -0.86))), (1.0, dict(rh=(-10.0, 7.4, -11.6), rup=(0.12, 0.08, -0.98), redge=(0, 0.98, 0.08)))]


def back(c: Clip, ticks: float, left: bool = True, B: Rig | None = None, **kw) -> Clip:
    """Zurück in die Grundhaltung; ``left``: Der Schaft steht noch links am Leib (sonst rechts)."""
    B = B or S
    way = dict(rh=(3.4, 3.4, -12.0), rup=(-0.40, -0.55, -0.73), redge=(0.80, 0.10, -0.55)) if left else dict(rh=(-8.6, 3.4, -10.0), rup=(-0.50, -0.42, 0.76), redge=(-0.70, 0.0, -0.60))
    return c.through(ticks, [(0.45, way), (1.0, pose(B))], B, ease="io", **kw)


def to_left(c: Clip, ticks: float, R: Rig = L0, **kw) -> Clip:
    """Aus der Grundhaltung links ausholen."""
    return c.through(ticks, [(0.5, dict(rh=(1.4, 4.0, -11.6), rup=(-0.72, -0.18, -0.66), redge=(0.55, 0.2, -0.80))), (1.0, pose(R))], R, ease="io", **kw)


# ---- zwei Klingen
RA = T.but(hip=(-0.5, 1.8, 0.6), hipr=(4, 32, 0), belly=(2, 10, 0), chest=(2, 22, -3), rh=(-11.0, 1.0, 0.8), rup=(-0.62, -0.62, 0.48), redge=(-0.5, -0.1, -0.86), relb=(-0.6, 0.0, 0.8), lh=(6.8, 7.6, -10.2),
           fr=(-2.8, 3.8, 36, 0, 0))
LA = T.but(hip=(0.5, 1.8, 0.4), hipr=(4, -30, 0), belly=(2, -10, 0), chest=(2, -24, 3), look=(4, 4, 0), lh=(11.0, 1.0, 0.8), lup=(0.62, -0.62, 0.48), ledge=(0.5, -0.1, -0.86), lelb=(0.6, 0.0, 0.8),
           rh=(-6.8, 7.6, -10.2), rup=(0.10, -0.50, -0.86), redge=(0, 0.86, -0.5), fr=(-2.4, 2.4, 14, 20, 0), fl=(2.6, -3.6, 10, 0, 0))
#: die rechte Klinge von rechts oben nach links unten
CUT = [(0.42, dict(rh=(-8.6, 1.4, -9.8), rup=(-0.54, -0.60, -0.58), redge=(0.40, 0.42, -0.81))), (0.72, dict(rh=(-1.8, 4.0, -13.2), rup=(0.14, -0.20, -0.97), redge=(0.76, 0.64, -0.02))),
       (1.0, dict(rh=(4.0, 7.2, -11.8), rup=(0.88, 0.16, -0.44), redge=(0.44, 0.10, 0.89)))]
#: danach holt sie über vorn wieder aus (nicht quer durch den Leib zurück)
LIFT = (0.5, dict(rh=(-5.4, 0.8, -12.6), rup=(0.04, -0.95, -0.30), redge=(-0.30, 0.28, -0.91)))


def cut(c: Clip, ticks: float, R: Rig, left: bool = False, **kw) -> Clip:
    """Ein Schnitt mit der rechten (``left``: der linken) Klinge; die andere geht derweil über vorn in die Haltung ``R``."""
    if left:
        return c.through(ticks, left_hand(CUT) + [LIFT, (1.0, dict(rh=R.rh, rup=R.rup, redge=R.redge))], R, **kw)
    return c.through(ticks, CUT + left_hand([LIFT]) + [(1.0, dict(lh=R.lh, lup=R.lup, ledge=R.ledge))], R, **kw)


#: beide zugleich von oben
OVER = T.but(hip=(0, 1.0, 0.6), hipr=(-2, 0, 0), chest=(-8, 0, 0), belly=(-5, 0, 0), rh=(-9.6, -7.6, -0.6), rup=(-0.36, -0.66, 0.66), redge=(0, -0.7, -0.7), lh=(9.6, -7.6, -0.6), lup=(0.36, -0.66, 0.66), ledge=(0, -0.7, -0.7))
FALL = [(0.42, dict(rh=(-9.0, -8.6, -6.6), rup=(-0.12, -0.90, -0.42), redge=(0, 0.42, -0.90))), (1.0, dict(rh=(-4.6, 9.4, -12.6), rup=(0.06, 0.30, -0.95), redge=(0, 0.95, 0.30)))]


def clips() -> list[Clip]:
    out = [breathe("steht", S, 52, amp=1.0, weapon=1.0, weight=1.0), breathe("steht2", T, 38, amp=1.5, weapon=1.0, weight=1.2)]
    for q, B, ln in (("", S.but(rh=(-3.4, 4.8, -9.0)), 1.0), ("2", T, 1.3)):
        out.append(gait("geht" + q, B.but(hipr=(B.hipr[0], 6, 0), chest=(B.chest[0], 4, 0)), 20, 28, width=2.0, lift=2.6, bob=1.1, sway=0.9, roll=3.4, twist=9, lean=3 * ln, carry=0.8))
        out.append(gait("weicht" + q, B, 20, 22, width=2.0, back=True, lift=2.2, bob=0.8, sway=0.7, roll=2.5, twist=6, lean=1, carry=0.6))
        for n, sd in (("links", 1), ("rechts", -1)):
            out.append(gait(n + q, B, 20, 22, side=sd, width=2.6, lift=2.2, bob=0.8, roll=1.5, twist=4, lean=2, carry=0.4))
    run = S.but(hipr=(13, 6, 0), belly=(4, 2, 0), chest=(6, 4, 0), rh=(-9.6, 7.4, -1.0), rup=(-0.10, -0.24, -0.97), redge=(0, 0.97, -0.24), lhold=0.0, lh=(7.6, 7.4, -3.0), lup=(0, 0, -1))
    out.append(gait("rennt", run, 11, 46, width=1.8, lift=4.6, bob=1.5, sway=0.5, roll=3, twist=11, lean=5, carry=1.4, plant=0.44, float_=1.4))
    run2 = T.but(hipr=(14, 6, 0), belly=(4, 2, 0), chest=(7, 4, 0), rh=(-9.0, 8.8, 1.6), rup=(-0.45, 0.06, 0.89), redge=(0, 0.93, -0.1), lh=(9.0, 8.8, 1.6), lup=(0.45, 0.06, 0.89), ledge=(0, 0.93, -0.1))
    out.append(gait("rennt2", run2, 11, 46, width=1.8, lift=4.6, bob=1.5, sway=0.5, roll=3, twist=11, lean=5, carry=0.8, plant=0.44, float_=1.4))

    # ================================================================== erste Phase: die Doppelklinge
    # erst das eine Ende von rechts, dann das andere von links
    c = Clip("doppelschlag", S)
    c.to(6, R0)
    c.through(6, MOW, R1, go=7).mark("hit", c.t - 2.4)
    c.to(3, L0.but(fr=(-2.4, 2.0, 10, 0, 0), fl=(2.4, -3.0, 20, 0, 0)), go=2)
    c.through(6, MOW_L, L1, go=7).mark("hit", c.t - 2.4)
    back(c, 10, left=False, step=(0.2, 1.0))
    out.append(c)
    # das Rad: er treibt es vor sich her, Pfeile prallen daran ab
    c = Clip("rad", S)
    c.to(7, HUB)
    t0 = c.t
    step = 7.5
    for k in range(5):                                                             # fünf Schritte, je eine und eine halbe Drehung
        a, b = ((-2.4, -2.4, 18, 0, 0), (2.4, 3.2, 10, 20, 0)) if k % 2 == 0 else ((-2.6, 3.2, 24, 20, 0), (2.2, -2.8, 4, 0, 0))
        c.swing(step, 540, axis=(0.0, 0.0, 1), body=HUB.but(fr=a, fl=b, hip=(0, 1.6 + 0.3 * (k % 2), -0.4), chest=(4, 8 - 6 * (k % 2), 0)), center=HUB.rh, ease="lin", go=15, step=(0.0, 0.85))
        c.mark("hit", t0 + step * k + 3.6)
    c.to(11, S, step=(0.2, 1.0))
    out.append(c)
    # der Stich
    c = Clip("stich", S)
    to_left(c, 7, COIL).hold(1.5)
    c.to(4, LUNGE, "strike", go=14, step=(0.0, 0.9)).mark("hit", c.t - 1.0)
    back(c.hold(3), 10, step=(0.1, 1.0))
    out.append(c)
    # der Sprungwirbel: hoch, zweimal herum, die Klinge waagrecht
    c = Clip("sprungwirbel", S)
    c.to(7, FLAT.but(hip=(0, 5.4, 0.4), hipr=(14, 10, 0), belly=(5, 2, 0), chest=(7, 6, 0), look=(3, -4, 0), rh=(-3.4, 9.0, -10.0), fr=(-3.0, 4.0, 40, 0, 0), fl=(2.2, -3.0, 4, 0, 0)))
    c.mark("jump").spin(15, 2.0, FLAT, ease="io", go=22, dance=0.0, air=13.0)
    c.mark("hit", c.t - 11).mark("hit", c.t - 7.5).mark("hit", c.t - 4)
    c.to(4, FLAT.but(hip=(0, 5.0, -0.4), hipr=(14, 6, 0), belly=(5, 0, 0), chest=(7, 0, 0), rh=(-3.4, 9.0, -10.4), rup=(-0.96, 0.06, -0.24), redge=(-0.2, 0, -1), fr=(-2.8, 3.2, 26, 0, 0), fl=(2.2, -2.8, 4, 0, 0)), "out").to(10, S)
    out.append(c)
    # der Feger: geduckt einmal ganz herum, knöchelhoch – man muss darüberspringen
    deep = FLAT.but(hip=(0, 6.6, 0.4), hipr=(14, 0, 0), belly=(5, 0, 0), chest=(7, 0, 0), look=(-2, 0, 0), rh=(-3.4, 13.6, -10.6), rup=(-0.97, 0.10, -0.20), redge=(-0.2, 0, -0.97), relb=(-1, 0.2, 0.3), lelb=(1, 0.2, 0.3),
                    fr=(-3.4, 3.0, 24, 20, 0), fl=(3.0, -3.4, 10, 10, 0))
    c = Clip("feger", S)
    c.to(8, deep).hold(1.5)
    c.spin(9, 1.0, deep, ease="io", go=5, dance=1.2).mark("hit", c.t - 5.5).mark("hit", c.t - 3.0)
    c.hold(1).to(11, S, step=(0.2, 1.0))
    out.append(c)
    # Befehl
    up = HUB.but(hip=(0, 0.2, 0.4), hipr=(-3, 10, 0), belly=(-4, 2, 0), chest=(-9, 12, 0), look=(-10, 0, 0), rh=(-4.6, -3.6, -12.0), lh=(10.2, 8.4, -1.6), relb=(-0.8, 0.0, 0.3))
    c = Clip("befehl", S)
    c.to(7, up).swing(9, 540, axis=(0, 0, 1), body=up, center=up.rh, ease="io")
    c.to(5, S.but(hip=(0, 1.6, -1.4), hipr=(8, -10, 0), chest=(6, -16, 0), look=(2, 0, 0), rh=(-9.6, 1.4, -11.4), rup=(0.10, -0.34, -0.94), redge=(0, 0.94, -0.34), relb=(-0.8, 0.0, 0.4), lhold=0.0, lh=(9.8, 8.4, -1.0), lup=(0.2, 0, -1),
                          fl=(2.2, -4.6, 4, 0, 0)), "strike").mark("order", c.t - 1.5)
    c.hold(6).to(9, S)
    out.append(c)

    # ================================================================== zweite Phase: zwei Klingen
    c = Clip("zwilling", T)
    c.to(6, RA)
    cut(c, 5, LA, go=8).mark("hit", c.t - 2.0)
    cut(c, 5, RA.but(fr=(-2.4, -1.0, 20, 0, 0), fl=(2.4, 2.4, 8, 20, 0)), True, go=8).mark("hit", c.t - 2.0)
    cut(c, 5, LA.but(fl=(2.4, -3.4, 8, 0, 0), fr=(-2.4, 3.0, 14, 20, 0)), go=8).mark("hit", c.t - 2.0)
    cut(c, 5, RA.but(hip=(0, 1.4, 0.2), rh=(-10.6, -3.4, 0.0), rup=(-0.50, -0.66, 0.56)), True, go=6).mark("hit", c.t - 2.0)
    c.through(4, left_hand([LIFT]) + [(1.0, {**pose(OVER), "lh": OVER.lh, "lup": OVER.lup, "ledge": OVER.ledge})], OVER, ease="io")
    down = T.but(hip=(0, 3.6, -2.0), hipr=(14, 0, 0), belly=(8, 0, 0), chest=(11, 0, 0), look=(8, 0, 0), relb=(-0.9, 0.0, 0.3), lelb=(0.9, 0.0, 0.3), fr=(-2.8, 4.4, 20, 30, 0), fl=(2.4, -5.8, 6, 0, 0))
    c.through(5, _both(FALL), down, go=10).mark("hit", c.t - 0.5)
    c.hold(3).to(11, T, step=(0.2, 1.0))
    out.append(c)
    # der Kreuzsprung: Satz nach vorn, beide Klingen reißen von außen über Kreuz
    c = Clip("kreuzsprung", T)
    c.to(7, T.but(hip=(0, 5.0, 0.6), hipr=(16, 8, 0), belly=(5, 0, 0), chest=(7, 0, 0), look=(2, 0, 0), rh=(-10.6, 7.4, 0.8), rup=(-0.66, -0.36, 0.66), redge=(-0.5, 0.2, -0.84), lh=(10.6, 7.4, 0.8), lup=(0.66, -0.36, 0.66),
                  ledge=(0.5, 0.2, -0.84), relb=(-0.6, 0.0, 0.8), lelb=(0.6, 0.0, 0.8)))
    c.mark("jump").to(7, OVER.but(hip=(0, -0.6, 0), hipr=(-4, 0, 0), belly=(-6, 0, 0), chest=(-9, 0, 0), look=(8, 0, 0), rh=(-10.8, -5.4, -1.0), lh=(10.8, -5.4, -1.0), fr=(-2.4, 4.2, 10, 44, 3.0), fl=(2.0, -1.2, 6, 26, 5.0)), "out", go=30, air=8.0)
    c.through(5, CROSS, T.but(hip=(0, 4.0, -1.6), hipr=(14, 0, 0), belly=(6, 0, 0), chest=(8, 0, 0), look=(4, 0, 0), relb=(-0.8, 0.3, 0.3), lelb=(0.8, 0.3, 0.3), fr=(-3.0, 4.4, 24, 30, 0), fl=(2.8, -4.6, 8, 0, 0)), go=14).mark("hit", c.t - 1.8)
    c.hold(3).to(11, T, step=(0.2, 1.0))
    out.append(c)
    # das Sonnenrad: mit ausgestreckten Klingen quer durch die Reihen
    arms = T.but(hip=(0, 2.2, 0), hipr=(6, 0, 0), chest=(3, 0, 0), look=(4, 0, 0), rh=(-13.2, 3.6, -1.6), rup=(-0.99, -0.12, -0.06), redge=(0, 0, -1), lh=(13.2, 3.6, -1.6), lup=(0.99, -0.12, 0.06), ledge=(0, 0, 1),
                 relb=(-0.3, 0.7, 0.4), lelb=(0.3, 0.7, 0.4), fr=(-2.6, 1.0, 14, 0, 0), fl=(2.6, -1.0, 14, 0, 0))
    c = Clip("sonnenrad", T)
    c.to(7, RA.but(hip=(0, 3.0, 0.6), lh=(9.6, 6.4, -6.4), lup=(0.8, -0.1, -0.6)))
    t0 = c.t
    c.mark("dash").spin(28, 4.0, arms, go=96, dance=1.8)
    for q in range(6):
        c.mark("hit", t0 + 4 + q * 4.0)
    c.to(6, T.but(hip=(0.8, 3.6, -0.4), hipr=(10, -10, 4), chest=(8, -6, 0), look=(6, 6, 4), rh=(-11.4, 6.0, -3.6), rup=(-0.80, -0.50, -0.30), lh=(10.6, 7.6, -5.0), lup=(0.66, -0.36, -0.66), fr=(-3.4, 3.6, 24, 20, 0)), "out").hold(5).to(9, T)
    out.append(c)
    out.append(_twin(_order2(T), T, "befehl2"))

    # ================================================================== die Klinge springt auseinander
    c = Clip("bruch", S)
    c.to(8, FLAT.but(hip=(0, 6.4, 1.2), hipr=(20, 8, 0), belly=(12, 0, 0), chest=(16, 4, 0), look=(32, 0, 0), rh=(-3.4, 11.0, -12.6), rup=(-0.88, -0.46, -0.1), fr=(-2.8, 6.0, 18, 44, 0), fl=(2.4, -3.2, 6, 0, 0)), "out")
    c.shake(8, 1.2).hold(8)
    c.to(8, S.but(hip=(0, 1.0, 0), hipr=(0, 0, 0), chest=(-2, 0, 0), look=(4, 0, 0), rh=(-2.4, 3.2, -10.6), rup=(-0.98, -0.12, 0), redge=(0, 0, -1), lgrip=-3.6))
    c.hold(2)
    c.to(4, T.but(hip=(0, 0.4, 0), hipr=(-4, 0, 0), belly=(-8, 0, 0), chest=(-14, 0, 0), look=(-16, 0, 0), rh=(-13.2, 2.0, -3.4), rup=(-0.80, -0.60, 0.02), redge=(0, 0, -1), lh=(13.2, 2.0, -3.4), lup=(0.80, -0.60, 0.02),
                  ledge=(0, 0, -1), fr=(-2.8, 1.0, 22, 0, 0), fl=(2.8, -1.0, 22, 0, 0)), "strike").mark("break", c.t - 3)
    c.hold(11).to(11, T)
    out.append(c)
    out += common(S, T, dict(rh=(-7.2, 4.2, -12.0), rup=(-0.06, 0.95, -0.30), redge=(0, -0.30, -0.95), lhold=0.0, lh=(7.2, 4.2, -12.0), lup=(0.06, 0.95, -0.30), ledge=(0, -0.30, -0.95)),
                  dict(rh=(-11.0, 1.4, -6.6), rup=(-0.06, -0.99, -0.05), redge=(0.3, 0, -0.95), lhold=0.0, lh=(9.4, 9.4, -4.4), lup=(0, 0, -1), ledge=(0, 1, 0)), grace=1.0)
    return out


def _both(keys: list) -> list:
    """Derselbe Weg für beide Klingen, spiegelbildlich."""
    return [(t, {**k, "lh": _m(k["rh"]), "lup": _m(k["rup"]), "ledge": _m(k["redge"])}) for t, k in keys]


#: beide von außen oben nach innen unten, die rechte knapp vor der linken
CROSS = [(0.5, dict(rh=(-6.4, -1.4, -11.0), rup=(-0.34, -0.72, -0.60), redge=(0.5, 0.35, -0.79), lh=(6.4, -0.4, -9.6), lup=(0.34, -0.72, -0.60), ledge=(-0.5, 0.35, -0.79))),
         (1.0, dict(rh=(3.4, 7.6, -13.4), rup=(0.74, 0.20, -0.64), redge=(0.60, 0.10, 0.79), lh=(-2.6, 9.4, -10.4), lup=(-0.80, 0.24, -0.55), ledge=(-0.50, 0.10, 0.86)))]


def _order2(T: Rig) -> Clip:
    up = T.but(hip=(0, 0.2, 0.4), hipr=(-3, 6, 0), belly=(-4, 0, 0), chest=(-10, 4, 0), look=(-10, 0, 0), rh=(-7.6, -6.4, -5.6), rup=(0.42, -0.90, -0.05), redge=(0, 0, -1), lh=(7.6, -6.4, -6.6), lup=(-0.42, -0.90, -0.05),
               ledge=(0, 0, -1), relb=(-0.8, 0.0, 0.3), lelb=(0.8, 0.0, 0.3))
    c = Clip("befehl2", T)
    c.to(9, up).hold(5)
    c.to(5, T.but(hip=(0, 1.8, -1.4), hipr=(8, -8, 0), chest=(6, -14, 0), look=(2, 0, 0), rh=(-7.6, 1.6, -12.0), rup=(0.10, -0.42, -0.90), redge=(0, 0.90, -0.42), lh=(10.0, 7.6, -2.4), lup=(0.5, -0.4, -0.76),
                  fl=(2.2, -4.6, 4, 0, 0)), "strike").mark("order", c.t - 1.5)
    c.hold(6).to(9, T)
    return c
