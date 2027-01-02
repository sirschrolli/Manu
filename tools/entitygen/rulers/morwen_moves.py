"""
Wie Herzogin Morwen sich bewegt: aufrecht, leise, die Füße fast auf einer Linie. Die Sense zieht weite Bögen um sie herum, aus jeder
Drehung kommt die nächste; sie hakt ein, zieht heran, ist schon hinter einem. In der zweiten Phase hört sie nicht mehr auf zu tanzen.

Die Sense ist lang: Beide Hände bleiben vor der Brust, wohin auch immer die gerade zeigt. Geht das Blatt nach rechts hinten, ist der
Rumpf nach rechts gedreht; zeigt es nach vorn, steht sie im Profil, die Linke an der linken Hüfte, und der Schaft läuft links am Leib vorbei.
"""
from __future__ import annotations

from .common_moves import common
from .moves import Clip, breathe, gait
from .rig import Rig

S = Rig(hip=(0, 0.5, 0.2), hipr=(1, 16, 0), belly=(0, 4, 0), chest=(-1, 10, 0), look=(2, 0, 0),
        rh=(-6.4, 5.4, -4.8), rup=(-0.26, -0.96, 0.10), redge=(0.62, -0.08, -0.78), relb=(-0.9, 0.3, 0.4), lgrip=-7.4, lhold=1, lelb=(0.8, 0.6, 0.1),
        fr=(-2.0, 2.8, 24, 0, 0), fl=(1.6, -2.4, 4, 0, 0))
#: zweite Phase: tiefer, wilder, die Sense hinter sich
T = S.but(hip=(0, 1.7, 0.6), hipr=(6, 22, 0), belly=(3, 6, 0), chest=(4, 14, 0), look=(6, -2, 0), rh=(-7.6, 7.0, -2.0), rup=(-0.52, -0.62, 0.58), redge=(-0.2, -0.75, -0.62), lgrip=-7.4,
          fr=(-2.6, 4.0, 28, 0, 0), fl=(1.8, -3.2, 4, 0, 0))

# ---- Haltungen, aus denen sie schlägt
#: rechts hinten ausgeholt
R0 = S.but(hip=(-0.6, 1.2, 1.2), hipr=(2, 38, 0), belly=(0, 14, 0), chest=(-2, 26, -3), look=(3, -6, 0), rh=(-9.4, 4.4, 3.2), rup=(-0.45, -0.25, 0.86), redge=(-0.86, 0, -0.45), lgrip=-8.4,
           relb=(-0.6, 0.0, 0.8), lelb=(0.5, 0.7, -0.2), fr=(-2.4, 3.6, 40, 0, 0), fl=(1.8, -2.8, 4, 0, 0))
#: nach links durchgezogen
R1 = S.but(hip=(0.8, 1.6, -1.0), hipr=(6, -34, 0), belly=(3, -16, 0), chest=(5, -28, 3), look=(4, 2, 0), lgrip=-8.8, relb=(-0.4, 0.5, 0.4), lelb=(0.9, 0.3, 0.3),
           fr=(-1.8, 2.6, 4, 30, 0), fl=(2.2, -4.6, 10, 0, 0))
#: über der linken Schulter
L0 = S.but(hip=(0.7, 1.4, 0.4), hipr=(3, -36, 0), belly=(1, -14, 0), chest=(2, -26, 2), look=(3, 8, 0), rh=(7.6, 1.6, -3.0), rup=(0.40, -0.84, 0.36), redge=(0.18, -0.36, -0.92), lgrip=-8.4,
           relb=(-0.6, 0.2, 0.3), lelb=(0.9, 0.3, 0.3), fr=(-2.0, 1.6, 10, 10, 0), fl=(2.4, -3.0, 10, 0, 0))
#: nach rechts unten durchgezogen
L1 = S.but(hip=(-0.6, 1.8, -0.6), hipr=(6, 34, 0), belly=(3, 12, 0), chest=(4, 22, 0), look=(4, 0, 0), lgrip=-8.0, relb=(-0.5, 0.2, 0.7), lelb=(0.6, 0.6, 0.0),
           fr=(-2.6, 3.0, 34, 0, 0), fl=(1.8, -4.0, 4, 0, 0))
#: über dem Kopf (rechts daneben)
HI = S.but(hip=(0, -0.2, 1.2), hipr=(-6, 18, 0), belly=(-7, 8, 0), chest=(-10, 14, 0), look=(-6, 0, 0), rh=(-7.0, -8.6, 0.6), rup=(-0.22, -0.52, 0.83), redge=(0, -0.83, -0.52), lgrip=-6.4,
           relb=(-1, -0.2, 0.0), lelb=(1, -0.1, 0.0), fr=(-2.4, 3.2, 24, 0, 0), fl=(1.8, -3.4, 4, 14, 0))
#: von oben in den Boden
LO = S.but(hip=(0, 4.0, -2.0), hipr=(14, -22, 0), belly=(6, -12, 0), chest=(8, -22, 0), look=(12, 0, 0), lgrip=-8.0, relb=(-1, 0.2, 0.3), lelb=(1, 0.2, 0.3), fr=(-2.4, 4.6, 16, 32, 0),
           fl=(2.0, -7.2, 6, 0, 0))
#: im Kreisen: der Schaft liegt quer vor dem Leib, das Blatt weit rechts
EXT = S.but(hip=(0, 0.6, 0), hipr=(4, 0, 0), chest=(2, 0, 0), look=(4, 0, 0), rh=(-6.8, 4.8, -7.8), rup=(-0.93, -0.12, -0.34), redge=(0.34, 0, -0.93), lgrip=-7.0, relb=(-1, 0.3, 0.2), lelb=(1, 0.3, 0.2),
            fr=(-1.8, 1.2, 12, 0, 0), fl=(1.8, -1.2, 12, 0, 0))
#: im Profil weit nach vorn gestreckt
OUT = S.but(hip=(0.2, 1.4, -1.8), hipr=(8, -20, 0), belly=(4, -12, 0), chest=(6, -26, 0), look=(3, 0, 0), rh=(6.0, 4.6, -11.0), rup=(-0.28, -0.10, -0.95), redge=(0.95, 0.10, -0.28), lgrip=-7.4,
            relb=(-0.8, 0.4, 0.3), lelb=(0.9, 0.4, 0.3), fr=(-2.0, 3.6, 16, 24, 0), fl=(1.8, -5.0, 4, 0, 0))
#: im Profil herangezogen
PULL = S.but(hip=(-0.4, 2.2, 2.6), hipr=(-6, 0, 0), belly=(-4, -6, 0), chest=(-6, -20, 0), look=(4, -2, 0), rh=(4.0, 5.6, -5.0), rup=(-0.24, -0.16, -0.96), redge=(0.90, 0.25, -0.25), lgrip=-7.4,
             relb=(-0.7, 0.2, 0.7), lelb=(0.7, 0.6, 0.2), fr=(-2.6, 5.4, 34, 0, 0), fl=(1.8, -1.8, 4, 0, 0))

# ---- Wege der Sense: (Anteil, Lage)
#: rechts → links, brusthoch
MOW = [(0.50, dict(rh=(-6.2, 4.6, -10.4), rup=(-0.87, -0.12, -0.48), redge=(0.48, 0, -0.87), lgrip=-8.4)), (0.77, dict(rh=(4.4, 4.6, -11.8), rup=(-0.21, -0.12, -0.97), redge=(0.97, 0, -0.21))),
       (1.0, dict(rh=(11.0, 4.2, -7.0), rup=(0.48, -0.16, -0.86), redge=(0.86, 0, 0.48), lgrip=-8.8))]
#: danach hebt sie das Blatt vor sich wieder auf, ohne den Schaft durch sich hindurchzuziehen
RISE = (0.40, dict(rh=(6.4, 1.6, -11.4), rup=(0.14, -0.66, -0.74), redge=(0.90, -0.2, 0.30), lgrip=-8.2))
#: von der linken Schulter schräg nach rechts unten
REAP = [(0.28, dict(rh=(5.2, 1.8, -10.4), rup=(0.10, -0.52, -0.85), redge=(-0.60, 0.70, -0.40), lgrip=-8.0)), (0.56, dict(rh=(-5.2, 4.6, -10.8), rup=(-0.76, 0.06, -0.65), redge=(-0.60, 0.42, 0.68))),
        (1.0, dict(rh=(-10.4, 6.6, -2.8), rup=(-0.84, 0.36, 0.30), redge=(0.30, 0.20, 0.92), lgrip=-7.6))]
#: über den Kopf herab, die Spitze in den Boden
CHOP = [(0.45, dict(rh=(-2.6, -7.0, -11.6), rup=(-0.12, -0.86, -0.48), redge=(0, 0.48, -0.86), lgrip=-7.0)), (1.0, dict(rh=(5.2, 7.2, -12.6), rup=(-0.24, 0.05, -0.97), redge=(0, 1, 0.05), lgrip=-8.0))]


#: von rechts oben schräg nach links unten
SLASH = [(0.5, dict(rh=(-0.8, 1.4, -12.6), rup=(-0.14, -0.32, -0.94), redge=(0.62, 0.72, -0.32), lgrip=-7.6)), (1.0, dict(rh=(9.6, 7.6, -7.6), rup=(0.44, 0.28, -0.85), redge=(0.82, 0.10, 0.45), lgrip=-8.6))]
#: tief um sich herum, knöchelhoch
LOW = [(0.50, dict(rh=(-6.4, 12.4, -10.6), rup=(-0.87, 0.18, -0.46), redge=(0.46, 0, -0.87), lgrip=-8.0)), (0.77, dict(rh=(4.4, 12.6, -12.0), rup=(-0.21, 0.16, -0.96), redge=(0.97, 0, -0.21))),
       (1.0, dict(rh=(11.0, 11.8, -7.6), rup=(0.48, 0.10, -0.87), redge=(0.86, 0, 0.48), lgrip=-8.4))]


def _over(c: Clip, ticks: float, R: Rig, **kw) -> Clip:
    """Die Sense von rechts über vorn zur linken Schulter (Haltung ``R`` = L0 oder ähnlich)."""
    end = dict(rh=R.rh, rup=R.rup, redge=R.redge, lgrip=R.lgrip)
    return c.through(ticks, [(0.5, dict(rh=(1.2, 1.2, -10.6), rup=(0.0, -0.96, -0.28), redge=(0.30, 0.25, -0.92), lgrip=-7.6)), (1.0, end)], R, ease="io", **kw)


def _back(c: Clip, ticks: float, B: Rig, **kw) -> Clip:
    """Zurück in die Grundhaltung ``B``, das Blatt über vorn aufgerichtet."""
    end = dict(rh=B.rh, rup=B.rup, redge=B.redge, lgrip=B.lgrip)
    return c.through(ticks, [RISE, (1.0, end)], B, ease="io", **kw)


def clips() -> list[Clip]:
    out = [breathe("steht", S, 70, amp=0.9, weapon=0.5, weight=1.0), breathe("steht2", T, 40, amp=1.5, weapon=0.8, weight=1.2)]
    for q, B, ln in (("", S, 1.0), ("2", T, 1.6)):
        out.append(gait("geht" + q, B.but(hipr=(B.hipr[0], 6, 0), chest=(B.chest[0], 4, 0), rh=(B.rh[0] - 0.6, B.rh[1] - 1.0, B.rh[2] - 0.8)), 22, 27, width=1.1, lift=1.8, bob=0.5, sway=0.9, roll=4.0, twist=9, lean=2 * ln, carry=0.5))
        out.append(gait("weicht" + q, B, 22, 22, width=1.2, back=True, lift=1.6, bob=0.4, sway=0.7, roll=3.0, twist=6, lean=1, carry=0.4))
        for n, sd in (("links", 1), ("rechts", -1)):
            out.append(gait(n + q, B, 22, 21, side=sd, width=1.8, lift=1.6, bob=0.4, roll=1.5, twist=4, lean=2, carry=0.3))
        run = B.but(hipr=(13, 6, 0), belly=(4, 2, 0), chest=(6, 4, 0), rh=(-8.0, 7.6, 0.2), rup=(-0.45, -0.30, 0.84), redge=(-0.1, -0.94, -0.34), lgrip=-7.4)
        out.append(gait("rennt" + q, run, 12, 44, width=1.2, lift=4.2, bob=1.2, sway=0.5, roll=3, twist=10, lean=5, carry=0.7, plant=0.44, float_=1.2))

    # ================================================================== erste Phase
    c = Clip("maehen", S)
    c.to(8, R0).hold(1.5, R0.but(rh=(-9.6, 4.2, 3.8)))
    c.through(7, MOW, R1, go=5).mark("hit", c.t - 2.8)
    _back(c, 12, S, step=(0.3, 1.0))
    out.append(c)
    c = Clip("gegenschwung", S)
    _over(c, 7, L0).hold(1)
    c.through(7, REAP, L1, go=5).mark("hit", c.t - 3.7)
    c.to(11, S, step=(0.3, 1.0))
    out.append(c)
    # einhaken und heranziehen
    c = Clip("haken", S)
    c.to(7, R0.but(chest=(-2, 18, 0)))
    c.through(6, [(0.5, MOW[0][1]), (1.0, dict(rh=OUT.rh, rup=OUT.rup, redge=OUT.redge))], OUT, go=6).to(2, OUT).mark("hook")
    c.to(5, PULL, "strike", go=-4).mark("pull", c.t - 2.5)
    _back(c.hold(2), 9, S, step=(0.2, 1.0))
    out.append(c)
    # der Rabenflug: ein Satz mit einer ganzen Drehung, mitten durch den Gegner
    c = Clip("rabenflug", S)
    c.to(7, R0.but(hip=(0, 3.6, 0.6), hipr=(12, 26, 0), chest=(8, 18, 0), rh=(-9.6, 6.0, 1.6)))
    c.mark("dash").spin(9, 1.0, EXT.but(hip=(0, 0.2, 0), hipr=(10, 0, 0), chest=(4, 0, 0), rh=(-6.8, 4.8, -8.2), fr=(-1.6, 2.6, 10, 40, 2.4), fl=(1.4, 1.4, 6, 30, 3.4)), ease="io", dance=0.8, air=3.0)
    c.mark("hit", c.t - 6).mark("hit", c.t - 3)
    c.to(5, EXT.but(hip=(0, 3.2, -0.6), hipr=(10, 8, 0), rh=(-7.4, 6.4, -6.8), rup=(-0.92, -0.20, 0.10), redge=(-0.1, 0, -0.99), fr=(-2.6, 3.4, 20, 20, 0), fl=(2.2, -4.2, 6, 0, 0)), "out")
    c.to(10, S)
    out.append(c)
    # der Mondbogen: von oben herab, die Spitze fährt in den Boden – und steckt einen Augenblick fest
    c = Clip("mondbogen", S)
    c.to(11, HI, "io2").hold(2.5, HI.but(rh=(-7.2, -9.0, 1.4)))
    c.through(6, CHOP, LO, go=6, step=(0.1, 0.75)).mark("hit", c.t - 0.3)
    c.shake(5, 1.2).hold(7, c._here().but(hip=(0, 3.6, -1.8)))
    c.to(5, LO.but(hip=(0, 2.0, 0.6), hipr=(4, -10, 0), belly=(0, -4, 0), chest=(2, -8, 0), rh=(3.6, 2.4, -11.4), rup=(-0.10, -0.60, -0.80), redge=(0.4, 0.70, -0.55)), "snap")
    c.through(10, [(0.45, dict(rh=(-0.8, 2.6, -10.6), rup=(-0.18, -0.92, -0.35), redge=(0.55, 0.2, -0.80), lgrip=-7.6)), (1.0, dict(rh=S.rh, rup=S.rup, redge=S.redge, lgrip=S.lgrip))], S, ease="io", step=(0.2, 1.0))
    out.append(c)
    # die Raben rufen: Sense hoch, die Linke weist
    call = S.but(hip=(0, 0.0, 0.4), hipr=(-2, 6, 0), belly=(-4, 0, 0), chest=(-8, -8, 0), look=(-12, 4, 0), rh=(-10.8, -1.6, -2.8), rup=(-0.20, -0.98, -0.02), redge=(0.5, 0, -0.86), lhold=0.0,
                 lh=(10.6, -5.4, -4.4), lup=(0, 0, -1), lelb=(0.6, 0.4, 0.5))
    c = Clip("rabenruf", S)
    c.to(9, call).hold(4, call.but(look=(-16, 4, 0)))
    c.to(4, call.but(hip=(0, 0.8, -0.8), hipr=(4, -6, 0), chest=(2, -22, 0), look=(0, 0, 0), lh=(3.0, -0.8, -13.0), rh=(-10.6, 0.6, -2.4)), "strike").mark("order", c.t - 1.5)
    c.hold(6).to(9, S)
    out.append(c)
    c = Clip("befehl", S)
    c.to(9, S.but(hip=(0, 0.0, 0.6), hipr=(-3, 12, 0), belly=(-4, 4, 0), chest=(-8, 12, 0), look=(-8, 0, 0), rh=(-5.6, -4.4, -8.8), rup=(-0.12, -0.99, -0.02), redge=(0.3, 0, -0.95), lgrip=-7.0, relb=(-0.8, -0.3, 0.2),
                  lelb=(1, 0.2, 0.0)))
    c.hold(4).to(5, S.but(hip=(0, 1.4, -1.4), hipr=(8, -20, 0), belly=(2, -10, 0), chest=(6, -24, 0), look=(2, 0, 0), rh=(5.8, 3.0, -10.8), rup=(-0.28, -0.20, -0.94), redge=(0.1, 0.98, -0.2), lgrip=-7.4, fl=(1.8, -4.4, 4, 0, 0)),
                          "strike").mark("order", c.t - 1.5)
    _back(c.hold(6), 9, S)
    out.append(c)
    out.append(_twin(c, T, "befehl2"))

    # ================================================================== zweite Phase
    c = Clip("reigen", T)
    c.to(6, R0).through(6, MOW, R1, go=9).mark("hit", c.t - 2.4)
    _over(c, 4.5, L0.but(fr=(-1.6, 0.0, 10, 0, 0)), go=4)
    c.through(6, REAP, L1, go=8).mark("hit", c.t - 3.2)
    c.to(3, EXT.but(hip=(0, 1.0, 0)), go=2)
    c.spin(9, 1.0, EXT, go=10, dance=1.0).mark("hit", c.t - 6.5).mark("hit", c.t - 2.5)
    c.to(5, HI, go=2).through(5, CHOP, LO, go=8, step=(0.1, 0.75)).mark("hit", c.t - 0.3)
    c.shake(5, 1.2).hold(5).to(11, T, step=(0.2, 1.0))
    out.append(c)
    c = Clip("federsturm", T)
    c.to(8, R0).to(4, EXT, "in")
    t0 = c.t
    c.spin(48, 5.0, EXT.but(hip=(0, 1.0, 0)), dance=1.6)
    for k in range(9):
        c.mark("hit", t0 + 5 + k * 4.7)
    c.to(7, EXT.but(hip=(0.6, 3.4, -0.4), hipr=(8, 14, 0), chest=(6, 10, 0), rh=(-8.0, 7.0, -5.4), rup=(-0.86, -0.24, 0.42), redge=(-0.42, 0, -0.90), fr=(-2.8, 3.4, 20, 20, 0), fl=(2.0, -2.6, 6, 0, 0)), "out").hold(6).to(9, T)
    out.append(c)
    # der Sensenwurf: sie kreist fort und kehrt zurück in die Hand
    c = Clip("sensenwurf", T)
    c.to(9, R0.but(lhold=0.0, lh=(6.0, 5.0, -8.0), lup=(0, 0, -1)))
    c.through(5, [(0.6, dict(rh=(-7.0, 3.6, -9.6), rup=(-0.72, -0.14, -0.68), redge=(0.68, 0, -0.72))), (1.0, dict(rh=(1.4, 3.4, -12.6), rup=(0.10, -0.14, -0.98), redge=(0.98, 0, 0.10)))],
              R1.but(lhold=0.0, lh=(8.6, 6.4, 2.0), lup=(0.2, -0.2, -1)), go=5).mark("throw", c.t - 2.4)
    c.to(6, S.but(hip=(0, 1.2, -0.4), hipr=(4, -8, 0), chest=(4, -14, 0), rh=(-3.4, 1.0, -12.0), rup=(-0.1, -0.9, -0.4), redge=(1, 0, 0), lhold=0.0, lh=(8.6, 9.0, 0.0)))
    c.hold(14, S.but(hip=(0, 1.6, 0.0), hipr=(4, 0, 0), chest=(3, -6, 0), rh=(-7.6, -0.4, -10.4), rup=(-0.3, -0.92, -0.2), redge=(1, 0, 0), lhold=0.0, lh=(8.2, 9.4, -1.0)))
    c.mark("catch").to(4, S.but(hip=(-0.4, 2.0, 1.6), hipr=(-4, 20, 0), chest=(-4, 18, 0), rh=(-10.6, 1.8, -2.4), rup=(-0.58, -0.60, 0.55), redge=(-0.4, -0.6, -0.7), lhold=0.0, lh=(7.6, 8.4, -4.0)), "out", go=-3)
    c.to(10, T)
    c.hidden("scythe", 11.6, 34.0)
    out.append(c)
    # der Rückzugsschnitt: ein Satz zurück, im Sprung ein tiefer Schnitt
    c = Clip("rueckschnitt", T)
    c.to(4, R0.but(hip=(0, 3.0, 0), rh=(-9.6, 5.6, 2.4)))
    c.through(6, MOW, R1.but(hip=(0, 2.4, 0.0)), go=-3).mark("hit", c.t - 2.7).mark("dash", c.t - 1.0)
    c.to(7, R1.but(hip=(0, 0.6, 0.8), hipr=(-4, -26, 0), chest=(-3, -24, 0), fr=(-2.2, 1.0, 10, 20, 0), fl=(2.0, -3.0, 8, 20, 0)), "io", go=-40, air=3.6)
    _back(c, 10, T)
    out.append(c)

    # ================================================================== der Mantel zerreißt
    c = Clip("bruch", S)
    c.to(8, S.but(hip=(0, 6.4, 1.0), hipr=(22, 4, 0), belly=(14, 0, 0), chest=(20, 0, 0), look=(38, 0, 0), rh=(-6.4, 10.4, -12.4), rup=(-0.05, -0.98, -0.2), lgrip=-7.0, fr=(-2.6, 5.8, 16, 44, 0), fl=(2.0, -3.4, 6, 0, 0)), "out")
    c.shake(8, 1.0).hold(9)
    c.to(7, S.but(hip=(0, -0.2, 0.0), hipr=(-4, 0, 0), belly=(-10, 0, 0), chest=(-18, 0, 0), look=(-26, 0, 0), rh=(-13.0, 2.4, -2.4), rup=(-0.62, -0.78, 0.05), redge=(0, 0, -1), lhold=0.0, lh=(12.6, 0.4, -1.6),
                  lup=(0, 0, -1), relb=(-0.6, 0.3, 0.6), lelb=(0.6, 0.3, 0.6), fr=(-2.4, 0.8, 24, 0, 0), fl=(2.4, -0.8, 24, 0, 0)), "strike").mark("break", c.t - 2)
    c.hold(13).to(12, T)
    out.append(c)
    out += common(S, T, dict(rh=(-1.0, 7.0, -13.4), rup=(0, -1, 0.02), redge=(0.4, 0, -0.9), lgrip=-3.2, lhold=1),
                  dict(rh=(-9.4, 5.4, -5.8), rup=(-0.04, -1, 0.0), redge=(0.5, 0, -0.86), lhold=0.0, lh=(8.4, 9.4, -4.4), lup=(0, 0, -1), ledge=(0, 1, 0)), grace=1.0,
                  droop=dict(rup=(-0.62, -0.06, -0.78), redge=(-0.78, 0, 0.62)), lying=dict(rup=(-0.72, 0.03, -0.69), redge=(-0.69, 0, 0.72)))
    return out


def _twin(c: Clip, base: Rig, name: str) -> Clip:
    """Dieselbe Bewegung, aber aus der Haltung der zweiten Phase heraus (Anfang und Ende gehen in ``base`` über)."""
    from .moves import EASE, State, qslerp
    d = Clip(name, base, c.bar)
    b = State.of(base)
    fr = []
    for t, s in c.frames:
        k = 1 - min(1.0, t / 6.0, (c.t - t) / 6.0)
        k = EASE["io"](max(0.0, k))
        o = State()
        for key, v in s.items():
            if key in ("adv", "spin", "air"):
                o[key] = v.copy()
            elif key in ("rq", "lq"):
                o[key] = qslerp(v, b[key], k)
            else:
                w = b[key].copy()
                if key in ("fr", "fl"):
                    w[1] -= s["adv"][0]
                o[key] = v + (w - v) * k
        fr.append((t, o))
    d.frames, d.t, d.cur = fr, c.t, fr[-1][1].copy()
    d.marks = {k: list(v) for k, v in c.marks.items()}
    d.hide = list(c.hide)
    return d
