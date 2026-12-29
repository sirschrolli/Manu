"""
Wie Graf Ansgar sich bewegt: aufrecht, leichtfüßig, sparsam – ein Tänzer. Kaum ein Hieb ohne Parade davor, kaum eine Parade ohne
Antwort. Die Klingen gehen immer nacheinander, nie zugleich; nur in der Schere treffen sie sich.
"""
from __future__ import annotations

from .common_moves import common
from .kasimir_moves import _order2
from .moves import Clip, breathe, gait
from .rig import Rig

#: seitlich, linke Klinge vorn und tief, rechte hoch hinten
S = Rig(hip=(0, 0.7, 0.4), hipr=(0, 30, 0), belly=(0, 6, 0), chest=(-1, 10, 0), look=(2, 0, 0),
        rh=(-7.0, 1.6, 0.6), rup=(0.10, -0.62, -0.78), redge=(0.1, 0.78, -0.62), relb=(-0.7, -0.1, 0.7),
        lh=(3.2, 7.4, -9.8), lup=(-0.10, -0.60, -0.80), ledge=(0, 0.80, -0.60), lelb=(0.7, 0.7, 0.2), fr=(-1.8, 3.6, 46, 0, 0), fl=(1.0, -3.0, -4, 0, 0))
T = S.but(hip=(0, 1.5, 0.4), hipr=(4, 28, 0), belly=(2, 6, 0), chest=(3, 10, 0), look=(4, 0, 0), rh=(-9.6, 2.0, -1.4), rup=(-0.52, -0.68, 0.50), redge=(0, -0.68, -0.72), lh=(4.0, 8.0, -9.0),
          lup=(0.30, -0.42, -0.86), ledge=(0.2, 0.86, -0.42), fr=(-2.2, 4.0, 44, 0, 0), fl=(1.2, -3.4, -2, 0, 0))


def clips() -> list[Clip]:
    out = [breathe("steht", S, 66, amp=0.8, weapon=0.8, weight=0.8), breathe("steht2", T, 38, amp=1.4, weapon=1.0, weight=1.2)]
    for q, B, ln in (("", S, 1.0), ("2", T, 1.4)):
        out.append(gait("geht" + q, B.but(hipr=(B.hipr[0], 10, 0), chest=(B.chest[0], 6, 0)), 18, 25, width=1.4, lift=1.9, bob=0.7, sway=0.6, roll=2.4, twist=7, lean=2 * ln, carry=0.5))
        out.append(gait("weicht" + q, B, 18, 21, width=1.4, back=True, lift=1.7, bob=0.5, sway=0.5, roll=2.0, twist=5, lean=1, carry=0.4))
        for n, sd in (("links", 1), ("rechts", -1)):
            out.append(gait(n + q, B, 17, 21, side=sd, width=2.0, lift=1.7, bob=0.5, roll=1.2, twist=3, lean=2, carry=0.3))
        run = B.but(hipr=(12, 8, 0), belly=(4, 2, 0), chest=(6, 4, 0), rh=(-7.8, 9.0, 1.8), rup=(-0.30, 0.05, 0.95), redge=(0, 0.95, -0.05), lh=(6.8, 7.8, -3.6), lup=(0.2, -0.5, -0.84))
        out.append(gait("rennt" + q, run, 10.5, 46, width=1.4, lift=4.4, bob=1.3, sway=0.4, roll=2.4, twist=10, lean=5, carry=0.9, plant=0.43, float_=1.5))

    # ================================================================== Haltungen
    rb = S.but(hip=(-0.4, 1.2, 0.8), hipr=(2, 36, 0), belly=(1, 10, 0), chest=(1, 20, -2), look=(2, -2, 0), rh=(-9.0, 1.4, 1.8), rup=(-0.52, -0.70, 0.48), redge=(-0.5, -0.1, -0.86), relb=(-0.6, 0.0, 0.8), fr=(-2.0, 3.8, 46, 0, 0))
    lb = S.but(hip=(0.5, 1.3, -0.2), hipr=(4, -26, 0), belly=(2, -10, 0), chest=(3, -22, 2), look=(3, 4, 0), lh=(9.0, 1.6, 1.6), lup=(0.52, -0.70, 0.48), ledge=(0.5, -0.1, -0.86), lelb=(0.6, 0.0, 0.8),
               rh=(-3.4, 7.8, -8.4), rup=(0.10, -0.52, -0.85), redge=(0, 0.85, -0.52), fr=(-1.8, 2.8, 20, 24, 0), fl=(1.8, -4.0, 6, 0, 0))
    R = dict(deg=-158, axis=(0.24, 1, 0.16), center=(-1.4, 3.2, 0.2), reach=0.16, shift=(0.3, 1.4, 0))
    L = dict(deg=158, axis=(-0.24, 1, 0.16), center=(1.4, 3.2, 0.2), reach=0.16, shift=(-0.3, 1.4, 0))

    # ================================================================== erste Phase
    c = Clip("doppelhieb", S)
    c.to(5, rb).arcs(5, lb, r=R, go=6).mark("hit", c.t - 2.5)
    c.arcs(5, rb.but(hip=(0, 1.2, -0.4), hipr=(3, 14, 0), chest=(3, 10, 0), belly=(1, 4, 0), fr=(-1.8, 2.0, 24, 0, 0)), l=L, go=6).mark("hit", c.t - 2.5)
    c.to(8, S, step=(0.2, 1.0))
    out.append(c)
    # der Ausfall: gestreckt wie ein Fechter
    c = Clip("ausfall", S)
    c.to(6, S.but(hip=(-0.2, 1.8, 2.0), hipr=(-2, 40, 0), chest=(-2, 22, 0), rh=(-7.4, 3.0, 2.6), rup=(0.08, -0.06, -1), redge=(0, 1, -0.06), lh=(2.0, 5.0, -8.4), lup=(-0.4, -0.9, -0.2), ledge=(0.4, 0, -0.9), fl=(1.0, -2.2, -4, 12, 0)))
    c.to(3.5, S.but(hip=(0, 3.6, -4.0), hipr=(14, -22, 0), belly=(5, -8, 0), chest=(8, -24, 0), look=(3, 0, 0), rh=(-1.6, 1.8, -14.0), rup=(0.02, -0.02, -1), redge=(0, 1, 0), relb=(-0.8, 0.4, 0.3),
                    lh=(10.4, 3.6, 4.6), lup=(0.5, -0.5, 0.7), ledge=(0, -0.7, -0.5), lelb=(0.6, 0.2, 0.7), fr=(-1.8, 7.2, 34, 34, 0), fl=(1.0, -8.0, 0, 0, 0)), "strike", go=16, step=(0.0, 0.9)).mark("hit", c.t - 0.8)
    c.hold(2.5).to(8, S, step=(0.1, 1.0))
    out.append(c)
    # die Parade (Schleife) und die Antwort
    guard = S.but(hip=(0, 1.4, 0.6), hipr=(2, 14, 0), belly=(1, 4, 0), chest=(1, 6, 0), look=(3, 0, 0), rh=(-4.6, 3.6, -8.6), rup=(0.66, -0.74, -0.14), redge=(-0.2, 0, -0.98), relb=(-0.8, 0.4, 0.4),
                  lh=(4.6, 4.6, -9.4), lup=(-0.66, -0.74, -0.14), ledge=(0.2, 0, -0.98), lelb=(0.8, 0.4, 0.4), fr=(-1.8, 3.2, 36, 0, 0), fl=(1.4, -3.0, 0, 0, 0))
    out.append(breathe("parade", guard, 30, amp=0.7, weapon=0.3, weight=0.3))
    c = Clip("abwehr", guard)
    c.to(2.5, guard.but(hip=(0, 1.8, 1.4), chest=(-3, 16, 0), rh=(-7.6, 1.6, -7.4), rup=(0.2, -0.95, 0.2), lh=(7.4, 3.0, -8.2), lup=(-0.2, -0.95, 0.2)), "snap").to(5, guard)
    out.append(c)
    c = Clip("antwort", guard)
    c.to(2.5, rb.but(hip=(0, 1.6, 0.2), rh=(-8.8, 0.6, 0.0)), "out").arcs(4.5, lb, r=R, go=12).mark("hit", c.t - 2.2)
    c.arcs(4.5, S.but(hip=(0, 1.6, -0.6), hipr=(3, 16, 0)), l=L, go=6).mark("hit", c.t - 2.2)
    c.to(8, S, step=(0.2, 1.0))
    out.append(c)
    # der Seitschritt: aus dem Weg, und im Vorbeigehen ein Schnitt
    for n, sx in (("seit_links", 1), ("seit_rechts", -1)):
        c = Clip(n, S)
        c.mark("dash").to(4, S.but(hip=(1.6 * sx, 2.6, 0), hipr=(4, 30 - 20 * sx, 6 * sx), chest=(2, 10, 0), rh=(-9.0, 2.0, 1.0), rup=(-0.5, -0.7, 0.5), redge=(-0.5, -0.1, -0.86), fr=(-1.8 - 0.8 * sx, 2.4, 30, 20, 1.0),
                                   fl=(1.4 + 0.8 * sx, -1.8, 4, 10, 0.4)), "out")
        c.arcs(5, lb.but(hip=(0.4 * sx, 1.8, -0.6)), r=R, go=6).mark("hit", c.t - 2.4)
        c.to(8, S)
        out.append(c)
    # der Schwanentanz: eine Drehung, beide Klingen ausgebreitet wie Flügel
    wings = S.but(hip=(0, -0.2, 0), hipr=(2, 0, 0), chest=(-3, 0, 0), look=(2, 0, 0), rh=(-12.6, 0.4, -1.2), rup=(-0.96, -0.26, 0.0), redge=(0, 0, -1), lh=(12.6, 0.4, -1.2), lup=(0.96, -0.26, 0.0), ledge=(0, 0, 1),
                  relb=(-0.3, 0.6, 0.4), lelb=(0.3, 0.6, 0.4), fr=(-1.4, 0.8, 10, 20, 0), fl=(1.2, -0.6, 6, 24, 0))
    c = Clip("schwanentanz", S)
    c.to(6, rb.but(hip=(0, 2.4, 0.4), lh=(7.4, 5.0, -6.6), lup=(0.7, -0.4, -0.5)))
    c.spin(13, 1.5, wings, go=16, dance=1.0, air=2.0).mark("hit", c.t - 9.5).mark("hit", c.t - 6.5).mark("hit", c.t - 3.5)
    c.spin(3, 0.5, S.but(hip=(0, 2.4, 0)), ease="out")
    c.to(8, S)
    out.append(c)
    # die Schere: beide Klingen schließen sich über Kreuz
    c = Clip("schere", S)
    c.to(8, S.but(hip=(0, 1.8, 1.4), hipr=(0, 6, 0), belly=(-2, 0, 0), chest=(-6, 0, 0), look=(2, 0, 0), rh=(-11.6, 3.0, -2.4), rup=(-0.72, -0.12, -0.68), redge=(0.68, 0, -0.72), lh=(11.6, 3.0, -2.4), lup=(0.72, -0.12, -0.68),
                  ledge=(-0.68, 0, -0.72), fr=(-2.2, 3.4, 30, 0, 0), fl=(1.6, -2.6, 4, 10, 0)))
    c.hold(1.5)
    c.to(4, S.but(hip=(0, 2.0, -2.0), hipr=(9, 4, 0), belly=(4, 0, 0), chest=(8, 0, 0), look=(3, 0, 0), rh=(-2.6, 4.4, -12.4), rup=(0.56, -0.10, -0.82), redge=(0.82, 0, 0.56), lh=(2.6, 3.6, -12.4), lup=(-0.56, -0.10, -0.82),
                  ledge=(-0.82, 0, 0.56), fr=(-2.0, 4.6, 26, 26, 0), fl=(1.4, -5.2, 2, 0, 0)), "strike", go=10).mark("hit", c.t - 1.2)
    c.hold(3).to(9, S, step=(0.1, 1.0))
    out.append(c)
    o = _order2(S)
    o.name = "befehl"
    out.append(o)

    # ================================================================== zweite Phase
    ra, la = rb.but(hip=(-0.4, 2.0, 0.6)), lb.but(hip=(0.5, 2.0, -0.2))
    c = Clip("klingentanz", T)
    c.to(4, ra)
    feet = [((-1.8, 2.8, 20, 24, 0), (1.8, -4.0, 6, 0, 0)), ((-1.8, -3.4, 24, 0, 0), (1.6, 2.6, 14, 22, 0))]
    for i in range(4):
        fr, fl = feet[i % 2]
        if i % 2 == 0:
            c.arcs(4.2, la.but(fr=fr, fl=fl), r=R, go=7).mark("hit", c.t - 2.0)
        else:
            c.arcs(4.2, ra.but(fr=fr, fl=fl), l=L, go=7).mark("hit", c.t - 2.0)
    c.spin(9, 1.0, wings.but(hip=(0, 0.6, 0)), go=12, dance=1.0, air=2.0).mark("hit", c.t - 6.0).mark("hit", c.t - 2.6)
    c.to(3, ra).arcs(4.2, la, r=R, go=7).mark("hit", c.t - 2.0)
    c.arcs(4.2, T.but(hip=(0, 1.8, 0.6), hipr=(0, 6, 0), chest=(-6, 0, 0), rh=(-11.0, 3.4, -3.0), rup=(-0.7, -0.12, -0.7), redge=(0.7, 0, -0.7)), l=L, go=6).mark("hit", c.t - 2.0)
    c.to(3, T.but(hip=(0, 1.8, 1.0), hipr=(0, 6, 0), chest=(-6, 0, 0), rh=(-11.6, 3.0, -2.4), rup=(-0.72, -0.12, -0.68), redge=(0.68, 0, -0.72), lh=(11.6, 3.0, -2.4), lup=(0.72, -0.12, -0.68), ledge=(-0.68, 0, -0.72)))
    c.to(4, T.but(hip=(0, 2.4, -2.0), hipr=(10, 4, 0), belly=(4, 0, 0), chest=(8, 0, 0), look=(3, 0, 0), rh=(-2.6, 4.4, -12.4), rup=(0.56, -0.10, -0.82), redge=(0.82, 0, 0.56), lh=(2.6, 3.6, -12.4), lup=(-0.56, -0.10, -0.82),
                  ledge=(-0.82, 0, 0.56), fr=(-2.0, 4.6, 26, 26, 0), fl=(1.4, -5.2, 2, 0, 0)), "strike", go=10).mark("hit", c.t - 1.2)
    c.hold(4).to(10, T, step=(0.2, 1.0))
    out.append(c)
    # die Pfeilschritte: dreimal quer durch den Gegner
    c = Clip("pfeilschritt", T)
    low = T.but(hip=(0, 3.6, 0.8), hipr=(14, 30, 0), belly=(5, 6, 0), chest=(8, 14, 0), look=(0, 0, 0), rh=(-8.8, 6.0, 3.4), rup=(-0.45, -0.10, 0.88), redge=(-0.5, 0.2, -0.8), lh=(5.0, 7.0, -7.4), lup=(0.2, -0.3, -0.93),
                fr=(-2.0, 4.6, 40, 26, 0), fl=(1.4, -3.2, 0, 0, 0))
    past = T.but(hip=(0, 2.8, -1.4), hipr=(14, -26, 0), belly=(5, -8, 0), chest=(8, -20, 0), look=(4, 0, 0), lh=(8.6, 6.0, 1.0), lup=(0.5, -0.3, 0.8), ledge=(0.8, 0, -0.5), fr=(-1.8, 5.0, 20, 40, 0), fl=(1.6, -5.4, 4, 0, 0))
    c.to(7, low)
    for i in range(3):
        c.mark("dash").arcs(5, past, r=dict(deg=-176, axis=(0.05, 1, 0.05), center=(-1.0, 4.6, 0.2), reach=0.18), go=70).mark("hit", c.t - 2.5)
        c.to(7 if i < 2 else 5, low if i < 2 else T, "io")
    c.to(7, T)
    out.append(c)
    b2 = _order2(T)
    out.append(b2)

    # ================================================================== er reißt den Harnisch ab
    c = Clip("bruch", S)
    c.to(8, S.but(hip=(0, 6.6, 1.0), hipr=(18, 10, 0), belly=(12, 0, 0), chest=(16, 0, 0), look=(34, 0, 0), rh=(-6.4, 13.2, -5.0), rup=(-0.2, 0.55, -0.8), redge=(0, -0.8, -0.55), lh=(5.6, 13.4, -6.4), lup=(0.2, 0.55, -0.8),
                  ledge=(0, -0.8, -0.55), fr=(-2.0, 6.0, 20, 44, 0), fl=(1.8, -3.4, 4, 0, 0)), "out")
    c.shake(8, 1.0).hold(8)
    c.to(7, S.but(hip=(0, -0.2, 0), hipr=(-3, 0, 0), belly=(-8, 0, 0), chest=(-14, 0, 0), look=(-14, 0, 0), rh=(-12.4, 2.6, -2.0), rup=(-0.62, -0.78, 0), redge=(0, 0, -1), lh=(12.4, 2.6, -2.0), lup=(0.62, -0.78, 0),
                  ledge=(0, 0, -1), fr=(-1.8, 0.8, 24, 0, 0), fl=(1.8, -0.8, 24, 0, 0)), "strike").mark("break", c.t - 3)
    c.hold(10)
    c.arcs(8, T, r=dict(deg=360, axis=(0, 0, 1), center=(-9.0, 3.0, -4.0)), l=dict(deg=-360, axis=(0, 0, 1), center=(9.0, 3.0, -4.0)), ease="io").to(6, T)
    out.append(c)
    out += common(S, T, dict(rh=(-4.0, 9.0, -8.6), rup=(0.10, 0.94, -0.30), redge=(0, -0.30, -0.94), lhold=0.0, lh=(4.0, 9.0, -8.6), lup=(-0.10, 0.94, -0.30), ledge=(0, -0.30, -0.94)),
                  dict(rh=(-7.4, 7.6, -5.6), rup=(0.06, 0.66, -0.75), redge=(0, -0.75, -0.66), lh=(6.6, 9.4, -5.0), lup=(-0.80, -0.10, -0.59), ledge=(0, 0, -1)), grace=0.9)
    return out
