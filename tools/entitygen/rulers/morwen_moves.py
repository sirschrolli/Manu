"""
Wie Herzogin Morwen sich bewegt: aufrecht, leise, die Füße fast auf einer Linie. Die Sense zieht weite Bögen um sie herum, aus jeder
Drehung kommt die nächste; sie hakt ein, zieht heran, ist schon hinter einem. In der zweiten Phase hört sie nicht mehr auf zu tanzen.
"""
from __future__ import annotations

from .common_moves import common
from .moves import Clip, breathe, gait
from .rig import Rig

S = Rig(hip=(0, 0.5, 0.2), hipr=(1, 16, 0), belly=(0, 4, 0), chest=(-1, 10, 0), look=(2, 0, 0),
        rh=(-6.4, 5.4, -4.8), rup=(-0.26, -0.96, 0.10), redge=(0.62, -0.08, -0.78), relb=(-0.9, 0.3, 0.4), lgrip=-9.0, lhold=1, lelb=(0.8, 0.6, 0.1),
        fr=(-2.0, 2.8, 24, 0, 0), fl=(1.6, -2.4, 4, 0, 0))
#: zweite Phase: tiefer, wilder, die Sense hinter sich
T = S.but(hip=(0, 1.7, 0.6), hipr=(6, 22, 0), belly=(3, 6, 0), chest=(4, 14, 0), look=(6, -2, 0), rh=(-7.6, 7.4, -1.2), rup=(-0.52, -0.62, 0.58), redge=(-0.2, -0.75, -0.62), lgrip=-8.0,
          fr=(-2.6, 4.0, 28, 0, 0), fl=(1.8, -3.2, 4, 0, 0))


def clips() -> list[Clip]:
    out = [breathe("steht", S, 70, amp=0.9, weapon=0.5, weight=1.0), breathe("steht2", T, 40, amp=1.5, weapon=0.8, weight=1.2)]
    for q, B, ln in (("", S, 1.0), ("2", T, 1.6)):
        out.append(gait("geht" + q, B.but(hipr=(B.hipr[0], 6, 0), chest=(B.chest[0], 4, 0)), 22, 27, width=1.1, lift=1.8, bob=0.5, sway=0.9, roll=4.0, twist=9, lean=2 * ln, carry=0.5))
        out.append(gait("weicht" + q, B, 22, 22, width=1.2, back=True, lift=1.6, bob=0.4, sway=0.7, roll=3.0, twist=6, lean=1, carry=0.4))
        for n, sd in (("links", 1), ("rechts", -1)):
            out.append(gait(n + q, B, 22, 21, side=sd, width=1.8, lift=1.6, bob=0.4, roll=1.5, twist=4, lean=2, carry=0.3))
        run = B.but(hipr=(13, 6, 0), belly=(4, 2, 0), chest=(6, 4, 0), rh=(-7.6, 8.0, 0.6), rup=(-0.45, -0.30, 0.84), redge=(-0.1, -0.94, -0.34), lgrip=-7.6)
        out.append(gait("rennt" + q, run, 12, 44, width=1.2, lift=4.2, bob=1.2, sway=0.5, roll=3, twist=10, lean=5, carry=0.7, plant=0.44, float_=1.2))

    # ================================================================== Haltungen, aus denen sie schlägt
    r0 = S.but(hip=(-0.6, 1.2, 1.2), hipr=(2, 38, 0), belly=(0, 14, 0), chest=(-2, 26, -3), look=(3, -6, 0), rh=(-8.6, 4.6, 4.4), rup=(-0.74, -0.18, 0.64), redge=(-0.64, 0.05, -0.76), lgrip=-8.0,
               relb=(-0.6, 0.0, 0.8), lelb=(0.5, 0.7, -0.2), fr=(-2.4, 3.6, 40, 0, 0), fl=(1.8, -2.8, 4, 0, 0))
    r1 = S.but(hip=(0.8, 1.6, -1.0), hipr=(6, -26, 0), belly=(3, -12, 0), chest=(5, -24, 3), look=(4, 2, 0), lgrip=-8.0, relb=(-0.4, 0.5, 0.4), lelb=(0.9, 0.3, 0.3),
               fr=(-1.8, 2.6, 4, 30, 0), fl=(2.2, -4.6, 10, 0, 0))
    l0 = S.but(hip=(0.7, 1.4, 0.4), hipr=(3, -36, 0), belly=(1, -14, 0), chest=(2, -26, 2), look=(3, 8, 0), rh=(4.2, 4.8, -4.6), rup=(0.86, -0.20, 0.46), redge=(0.46, 0, -0.88), lgrip=-7.6,
               relb=(-0.6, 0.2, 0.3), lelb=(0.9, 0.3, 0.3), fr=(-2.0, 1.6, 10, 10, 0), fl=(2.4, -3.0, 10, 0, 0))
    l1 = S.but(hip=(-0.6, 1.6, -0.6), hipr=(5, 34, 0), belly=(3, 12, 0), chest=(4, 22, 0), look=(4, 0, 0), lgrip=-7.6, relb=(-0.5, 0.2, 0.7), lelb=(0.6, 0.6, 0.0),
               fr=(-2.6, 3.0, 34, 0, 0), fl=(1.8, -4.0, 4, 0, 0))
    hi = S.but(hip=(0, -0.2, 1.2), hipr=(-6, 10, 0), belly=(-9, 2, 0), chest=(-13, 4, 0), look=(-6, 0, 0), rh=(-2.0, -9.4, 1.4), rup=(0.04, -0.42, 0.90), redge=(0, -0.90, -0.42), lgrip=-6.4,
               relb=(-1, -0.2, 0.0), lelb=(1, -0.1, 0.0), fr=(-2.4, 3.2, 24, 0, 0), fl=(1.8, -3.4, 4, 14, 0))
    lo = S.but(hip=(0, 4.0, -2.4), hipr=(24, 2, 0), belly=(12, 0, 0), chest=(16, -2, 0), look=(14, 0, 0), lgrip=-6.6, relb=(-1, 0.2, 0.3), lelb=(1, 0.2, 0.3), fr=(-2.4, 4.6, 16, 32, 0),
               fl=(2.0, -7.2, 6, 0, 0))

    # ================================================================== erste Phase
    c = Clip("maehen", S)
    c.to(8, r0).hold(1.5, r0.but(rh=(-8.8, 4.4, 5.0)))
    c.swing(7, -196, axis=(0.06, 1, 0.10), body=r1, center=(-0.4, 4.4, 0.2), reach=0.22, go=5, shift=(0.4, 0.6, 0)).mark("hit", c.t - 3.5)
    c.to(12, S, step=(0.3, 1.0))
    out.append(c)
    c = Clip("gegenschwung", S)
    c.to(7, l0).hold(1)
    c.swing(7, 190, axis=(-0.05, 1, 0.10), body=l1, center=(-0.6, 4.4, 0.2), reach=0.22, go=5, shift=(-0.4, 0.4, 0)).mark("hit", c.t - 3.5)
    c.to(11, S, step=(0.3, 1.0))
    out.append(c)
    # einhaken und heranziehen
    out_ = S.but(hip=(0.2, 1.4, -1.8), hipr=(8, -10, 0), belly=(4, -4, 0), chest=(6, -12, 0), look=(3, 0, 0), rh=(-2.0, 4.6, -11.2), rup=(0.20, -0.16, -0.96), redge=(0.96, 0.10, 0.20), lgrip=-7.4,
                 relb=(-0.8, 0.4, 0.3), lelb=(0.9, 0.4, 0.3), fr=(-2.0, 3.6, 16, 24, 0), fl=(1.8, -5.0, 4, 0, 0))
    pull = S.but(hip=(-0.4, 2.2, 2.6), hipr=(-6, 24, 0), belly=(-4, 8, 0), chest=(-6, 18, 0), look=(4, -2, 0), rh=(-6.2, 6.4, 0.8), rup=(-0.02, -0.18, -0.98), redge=(0.70, 0.25, -0.05), lgrip=-7.4,
                 relb=(-0.7, 0.2, 0.7), lelb=(0.7, 0.6, 0.2), fr=(-2.6, 5.4, 34, 0, 0), fl=(1.8, -1.8, 4, 0, 0))
    c = Clip("haken", S)
    c.to(7, r0.but(chest=(-2, 18, 0)))
    c.swing(6, -118, axis=(0.02, 1, 0.05), body=out_, center=(-0.8, 4.4, 0.6), reach=0.24, go=6, shift=(0.0, 0.2, -1.2)).to(2, out_).mark("hook")
    c.to(5, pull, "strike", go=-4).mark("pull", c.t - 2.5)
    c.hold(2).to(9, S, step=(0.2, 1.0))
    out.append(c)
    # der Rabenflug: ein Satz mit einer ganzen Drehung, mitten durch den Gegner
    c = Clip("rabenflug", S)
    c.to(7, r0.but(hip=(0, 3.6, 0.6), hipr=(12, 26, 0), chest=(8, 18, 0)))
    c.mark("dash").spin(9, 1.0, S.but(hip=(0, 0.2, 0), hipr=(10, 0, 0), chest=(4, 0, 0), look=(4, 0, 0), rh=(-1.6, 4.8, -10.2), rup=(-0.06, -0.08, -1), redge=(1, 0, 0), lgrip=-7.0, relb=(-1, 0.3, 0.2),
                                      lelb=(1, 0.3, 0.2), fr=(-1.6, 2.6, 10, 40, 2.4), fl=(1.4, 1.4, 6, 30, 3.4)), ease="io", dance=0.8, air=3.0)
    c.mark("hit", c.t - 6).mark("hit", c.t - 3)
    c.to(5, r1.but(hip=(0, 3.2, -0.6), hipr=(10, -16, 0), rh=(5.6, 6.0, -4.2), rup=(0.92, -0.10, 0.10), redge=(0.1, 0, 0.99), fr=(-2.6, 3.4, 20, 20, 0), fl=(2.2, -4.2, 6, 0, 0)), "out")
    c.to(10, S)
    out.append(c)
    # der Mondbogen: von oben herab, die Spitze fährt in den Boden – und steckt einen Augenblick fest
    c = Clip("mondbogen", S)
    c.to(11, hi, "io2").hold(2.5, hi.but(rh=(-2.0, -9.8, 2.0)))
    c.swing(6, 172, axis=(1, 0, 0), body=lo, center=(-1.0, 1.8, -1.0), reach=0.14, go=6, shift=(0, 1.0, -3.0), step=(0.1, 0.75)).mark("hit", c.t - 1.6)
    c.shake(5, 1.2).hold(7, c._here().but(hip=(0, 3.6, -1.8)))
    c.to(5, lo.but(hip=(0, 2.0, 0.6), hipr=(4, 6, 0), chest=(2, 4, 0), rh=(-3.6, 8.0, -4.0), rup=(-0.05, 0.05, -1), redge=(0, 1, 0)), "snap").to(10, S, step=(0.2, 1.0))
    out.append(c)
    # die Raben rufen: Sense hoch, die Linke weist
    call = S.but(hip=(0, 0.0, 0.4), hipr=(-2, 6, 0), belly=(-4, 0, 0), chest=(-8, -8, 0), look=(-12, 4, 0), rh=(-8.2, -3.0, -1.0), rup=(-0.05, -1, 0.02), redge=(0.5, 0, -0.86), lhold=0.0,
                 lh=(10.6, -5.4, -4.4), lup=(0, 0, -1), lelb=(0.6, 0.4, 0.5))
    c = Clip("rabenruf", S)
    c.to(9, call).hold(4, call.but(look=(-16, 4, 0)))
    c.to(4, call.but(hip=(0, 0.8, -0.8), hipr=(4, -6, 0), chest=(2, -22, 0), look=(0, 0, 0), lh=(3.0, -0.8, -13.0), rh=(-9.0, -1.0, 1.0)), "strike").mark("order", c.t - 1.5)
    c.hold(6).to(9, S)
    out.append(c)
    c = Clip("befehl", S)
    c.to(9, S.but(hip=(0, 0.0, 0.6), hipr=(-3, 12, 0), belly=(-4, 4, 0), chest=(-8, 12, 0), look=(-8, 0, 0), rh=(-5.6, -8.4, -0.6), rup=(-0.03, -1, 0.05), redge=(0.3, 0, -0.95), lgrip=-7.0, relb=(-0.8, -0.3, 0.2),
                  lelb=(1, 0.2, 0.0)))
    c.hold(4).to(5, S.but(hip=(0, 1.4, -1.4), hipr=(8, -8, 0), chest=(6, -14, 0), look=(2, 0, 0), rh=(-3.4, 1.6, -10.4), rup=(-0.02, -0.20, -0.98), redge=(0.1, 0.98, -0.2), lgrip=-7.4, fl=(1.8, -4.4, 4, 0, 0)),
                          "strike").mark("order", c.t - 1.5)
    c.hold(6).to(9, S)
    out.append(c)
    out.append(_twin(c, T, "befehl2"))

    # ================================================================== zweite Phase
    c = Clip("reigen", T)
    c.to(6, r0).swing(6, -196, axis=(0.06, 1, 0.12), body=r1, center=(-0.4, 4.4, 0.2), reach=0.22, go=9, shift=(0.4, 0.6, 0)).mark("hit", c.t - 3.0)
    c.to(4, l0.but(fr=(-1.6, 0.0, 10, 0, 0)), go=4)
    c.swing(6, 190, axis=(-0.05, 1, 0.12), body=l1, center=(-0.6, 4.4, 0.2), reach=0.22, go=8, shift=(-0.4, 0.4, 0)).mark("hit", c.t - 3.0)
    c.to(3, r0.but(hip=(0, 1.0, 0)), go=2)
    ext = S.but(hip=(0, 0.6, 0), hipr=(4, 0, 0), chest=(2, 0, 0), look=(4, 0, 0), rh=(-1.6, 4.4, -10.6), rup=(-0.06, -0.10, -1), redge=(1, 0, 0), lgrip=-7.0, relb=(-1, 0.3, 0.2), lelb=(1, 0.3, 0.2),
                fr=(-1.8, 1.2, 12, 0, 0), fl=(1.8, -1.2, 12, 0, 0))
    c.spin(9, 1.25, ext, go=10, dance=1.0).mark("hit", c.t - 6.5).mark("hit", c.t - 2.5)
    c.to(5, hi, go=2).swing(5, 172, axis=(1, 0, 0), body=lo, center=(-1.0, 1.8, -1.0), reach=0.14, go=8, shift=(0, 1.0, -3.0), step=(0.1, 0.75)).mark("hit", c.t - 1.4)
    c.shake(5, 1.2).hold(5).to(11, T, step=(0.2, 1.0))
    out.append(c)
    c = Clip("federsturm", T)
    c.to(8, r0).swing(4, -84, axis=(0.03, 1, 0.05), body=ext, center=(-0.6, 4.2, 0), reach=0.1, ease="in")
    t0 = c.t
    c.spin(48, 5.0, ext.but(hip=(0, 1.0, 0)), dance=1.6)
    for k in range(9):
        c.mark("hit", t0 + 5 + k * 4.7)
    c.to(7, r1.but(hip=(0, 3.4, -0.4), rh=(5.6, 6.0, -4.2), rup=(0.92, -0.10, 0.10), redge=(0.1, 0, 0.99), fr=(-2.8, 3.4, 20, 20, 0)), "out").hold(6).to(9, T)
    out.append(c)
    # der Sensenwurf: sie kreist fort und kehrt zurück in die Hand
    c = Clip("sensenwurf", T)
    c.to(9, r0.but(lhold=0.0, lh=(6.0, 5.0, -8.0), lup=(0, 0, -1)))
    c.swing(5, -150, axis=(0.02, 1, 0.04), body=r1.but(lhold=0.0, lh=(8.6, 6.4, 2.0), lup=(0.2, -0.2, -1)), center=(-1.0, 3.6, 0.4), reach=0.2, go=5).mark("throw", c.t - 2.4)
    c.to(6, S.but(hip=(0, 1.2, -0.4), hipr=(4, -8, 0), chest=(4, -14, 0), rh=(-3.4, 1.0, -12.0), rup=(-0.1, -0.9, -0.4), redge=(1, 0, 0), lhold=0.0, lh=(8.6, 9.0, 0.0)))
    c.hold(14, S.but(hip=(0, 1.6, 0.0), hipr=(4, 0, 0), chest=(3, -6, 0), rh=(-5.6, -1.4, -10.8), rup=(-0.1, -0.95, -0.2), redge=(1, 0, 0), lhold=0.0, lh=(8.2, 9.4, -1.0)))
    c.mark("catch").to(4, S.but(hip=(-0.4, 2.0, 1.6), hipr=(-4, 20, 0), chest=(-4, 18, 0), rh=(-9.0, 1.4, -1.0), rup=(-0.5, -0.6, 0.6), redge=(-0.4, -0.6, -0.7), lhold=0.0, lh=(7.6, 8.4, -4.0)), "out", go=-3)
    c.to(10, T)
    c.hidden("scythe", 11.6, 34.0)
    out.append(c)
    # der Rückzugsschnitt: ein Satz zurück, im Sprung ein tiefer Schnitt
    c = Clip("rueckschnitt", T)
    c.to(4, r0.but(hip=(0, 3.0, 0))).mark("dash")
    c.swing(8, -186, axis=(0.10, 1, 0.06), body=r1.but(hip=(0, 1.0, 0.6), fr=(-2.2, 1.0, 10, 20, 0), fl=(2.0, -3.0, 8, 20, 0)), center=(-0.4, 5.0, 0.2), reach=0.2, go=-40, shift=(0, 2.0, 0), air=3.6).mark("hit", c.t - 5.0)
    c.to(4, S.but(hip=(0, 3.4, -0.4)), "out").to(8, T)
    out.append(c)

    # ================================================================== der Mantel zerreißt
    c = Clip("bruch", S)
    c.to(8, S.but(hip=(0, 6.4, 1.0), hipr=(22, 4, 0), belly=(14, 0, 0), chest=(20, 0, 0), look=(38, 0, 0), rh=(-5.0, 9.8, -8.4), rup=(-0.05, -0.98, -0.2), lgrip=-8.0, fr=(-2.6, 5.8, 16, 44, 0), fl=(2.0, -3.4, 6, 0, 0)), "out")
    c.shake(8, 1.0).hold(9)
    c.to(7, S.but(hip=(0, -0.2, 0.0), hipr=(-4, 0, 0), belly=(-10, 0, 0), chest=(-18, 0, 0), look=(-26, 0, 0), rh=(-12.0, 1.0, -1.4), rup=(-0.45, -0.88, 0.1), redge=(0, 0, -1), lhold=0.0, lh=(12.6, 0.4, -1.6),
                  lup=(0, 0, -1), relb=(-0.6, 0.3, 0.6), lelb=(0.6, 0.3, 0.6), fr=(-2.4, 0.8, 24, 0, 0), fl=(2.4, -0.8, 24, 0, 0)), "strike").mark("break", c.t - 2)
    c.hold(13).to(12, T)
    out.append(c)
    out += common(S, T, dict(rh=(-1.0, 4.6, -9.0), rup=(0, -1, 0.04), redge=(0.4, 0, -0.9), lgrip=-3.2, lhold=1),
                  dict(rh=(-9.0, 5.4, -5.4), rup=(0.0, -1, 0.04), redge=(0.5, 0, -0.86), lhold=0.0, lh=(8.4, 9.4, -4.4), lup=(0, 0, -1), ledge=(0, 1, 0)), grace=1.0)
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
