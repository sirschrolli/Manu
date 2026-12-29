"""
Noch mehr Kampfkunst der vier großen Herrscher (seit 2.0, auf seinen Wunsch vom 29.12.): je zwölf weitere Attacken, dazu für alle
Ausweichschritte, Treffer aus jeder Richtung, Drohgesten, Waffenspiel und eine Siegerpose.

Aufbau wie in den anderen Bewegungsdateien; was wann trifft, sagen die Marken ("hit", "dash", "jump", "hook", "pull", "throw").
"""
from __future__ import annotations

from .moves import Clip
from .rig import Rig


# =============================================================================================
# König Harald
# =============================================================================================

def harald(S: Rig, T: Rig) -> list[Clip]:
    out = []
    back = S.but(hip=(-0.6, 1.6, 1.4), hipr=(2, 34, 0), belly=(0, 14, 0), chest=(-2, 22, -4), look=(2, -4, 0), rh=(-10.6, 1.6, 5.4), rup=(-0.62, -0.50, 0.60),
                 redge=(-0.55, -0.1, -0.83), lh=(6.6, 9.0, -8.0), ledge=(0.35, 0, -0.93), relb=(-0.6, -0.1, 0.8), fr=(-3.6, 3.4, 40, 0, 0), fl=(3.1, -3.0, 6, 0, 0))
    coil = S.but(hip=(0.4, 2.6, 1.8), hipr=(6, -8, 0), belly=(4, -6, 0), chest=(6, -16, 0), look=(5, 0, 0), lh=(5.8, 8.2, -4.6), ledge=(0.05, 0, -1), rh=(-9.6, 8.2, 1.6), rup=(-0.3, -0.85, 0.42))
    bash = S.but(hip=(0, 2.4, -2.2), hipr=(12, 26, 0), belly=(5, 10, 0), chest=(8, 26, 0), look=(4, 0, 0), lh=(2.2, 5.6, -14.0), ledge=(-0.05, 0.05, -1), lup=(0, -1, -0.06),
                 rh=(-9.9, 7.0, 4.0), rup=(-0.4, -0.7, 0.58), redge=(0, -0.7, -0.7), fr=(-3.4, 5.4, 26, 26, 0), fl=(3.0, -5.6, 4, 0, 0))

    # ---- der Stampfer: das Bein hoch, der Boden springt
    c = Clip("stampfer", S, True, lift=5.0)
    c.to(9, S.but(hip=(-0.9, 0.0, 0.9), hipr=(-7, 10, -5), belly=(-4, 2, 0), chest=(-7, 6, 0), look=(8, 0, 0), lh=(9.8, 8.0, -4.8), ledge=(0.75, 0, -0.66), rh=(-10.8, 5.4, -1.0),
                  rup=(-0.42, -0.88, 0.2), fl=(2.8, -4.8, 4, -12, 7.0)), step=(0.1, 0.9))
    c.hold(2)
    c.to(3.5, S.but(hip=(0.5, 3.8, -1.6), hipr=(13, 4, 3), belly=(6, 0, 0), chest=(10, 2, 0), look=(12, 0, 0), lh=(9.8, 11.0, -5.4), ledge=(0.7, 0, -0.7), rh=(-10.6, 9.4, -2.2),
                    fl=(3.0, -5.8, 6, 0, 0), fr=(-3.6, 3.6, 26, 12, 0)), "in").mark("hit", c.t - 0.3)
    c.shake(6, 2.0).hold(4).to(10, S, step=(0.2, 1.0))
    out.append(c)
    # ---- der Hakenzug: der Rabenschnabel greift über den Schild, dann kommt der eigene
    c = Clip("hakenzug", S, True)
    c.to(8, S.but(hip=(-0.4, 0.8, 1.4), hipr=(-2, 26, 0), belly=(-2, 8, 0), chest=(-4, 18, 0), look=(2, -2, 0), rh=(-8.8, -3.6, 1.0), rup=(-0.30, -0.76, 0.57), redge=(0, -0.6, -0.8), relb=(-0.8, -0.2, 0.5)))
    c.to(5, S.but(hip=(0.2, 2.0, -2.6), hipr=(12, -10, 0), belly=(5, -4, 0), chest=(8, -14, 0), look=(4, 0, 0), rh=(-4.6, 0.6, -12.6), rup=(0.08, -0.34, -0.94), redge=(0, -0.94, 0.34), lh=(9.4, 9.6, -3.4),
                  ledge=(0.8, 0, -0.6), fl=(3.0, -6.0, 6, 0, 0), fr=(-3.4, 4.4, 24, 24, 0)), "strike", go=6).mark("hook", c.t - 0.8)
    c.hold(1.5)
    c.to(6, coil.but(hip=(-0.2, 2.4, 2.4), hipr=(-2, 20, 0), chest=(-3, 14, 0), rh=(-9.4, 5.6, 0.4), rup=(-0.02, -0.34, -0.94), redge=(0, -0.94, 0.34), fr=(-3.8, 5.4, 32, 0, 0), fl=(3.0, -2.0, 6, 0, 0)),
         "strike", go=-4).mark("pull", c.t - 3)
    c.to(4, bash, "strike", go=14, step=(0.0, 0.9)).mark("hit", c.t - 0.6)
    c.shake(4, 1.0).to(10, S, go=2, step=(0.1, 1.0))
    out.append(c)
    # ---- die Schildkante: von unten ans Kinn, der Hammer hinterher
    c = Clip("schildkante", S, True)
    c.to(6, S.but(hip=(0.6, 3.6, 0.8), hipr=(12, -16, 0), belly=(6, -6, 0), chest=(9, -20, 0), look=(4, 4, 0), lh=(6.4, 13.6, -4.4), lup=(0.0, -0.8, 0.6), ledge=(0.1, -0.6, -0.8), rh=(-10.2, 4.0, 3.0),
                  rup=(-0.5, -0.7, 0.5), redge=(-0.4, -0.2, -0.9)))
    c.to(4, S.but(hip=(0, 0.2, -1.6), hipr=(-4, 14, 0), belly=(-5, 6, 0), chest=(-8, 14, 0), look=(0, 0, 0), lh=(4.0, 0.6, -11.6), lup=(0.0, -0.62, -0.78), ledge=(0, 0.78, -0.62), rh=(-10.4, -0.6, 4.6),
                  rup=(-0.52, -0.5, 0.69), redge=(-0.4, -0.5, -0.76), fl=(3.0, -4.8, 4, 0, 0), fr=(-3.4, 4.6, 26, 22, 0)), "strike", go=9).mark("hit", c.t - 1.2)
    c.swing(6, 168, axis=(0.94, 0.30, 0.12), body=S.but(hip=(0.4, 3.6, -2.2), hipr=(18, -8, 0), belly=(9, -4, 0), chest=(14, -12, 0), look=(10, 0, 0), lh=(9.6, 9.8, -3.6), ledge=(0.82, 0, -0.57),
                                                         fr=(-3.4, 4.2, 20, 26, 0), fl=(3.4, -6.4, 8, 0, 0)), center=(-2.4, 1.8, -1.0), reach=0.10, go=6, shift=(0, 1.4, -3.4)).mark("hit", c.t - 1.6)
    c.shake(4, 1.0).hold(2).to(12, S, step=(0.2, 1.0))
    out.append(c)
    # ---- der Rundschlag: einmal ganz herum, der Hammer am langen Arm
    c = Clip("rundschlag", S, True)
    c.to(9, back).hold(1.5)
    c.spin(12, 1.0, S.but(hip=(0, 1.4, 0), hipr=(4, 4, 0), chest=(4, 6, 0), look=(4, 0, 0), rh=(-13.0, 6.2, -2.6), rup=(-0.92, -0.16, -0.30), redge=(-0.32, 0, -0.95), relb=(-0.4, 0.6, 0.5),
                          lh=(7.4, 8.8, -5.4), ledge=(0.5, 0, -0.86), fr=(-3.4, 1.4, 14, 0, 0), fl=(3.4, -1.4, 14, 0, 0)), ease="io", go=8, dance=1.6)
    for k in (7.5, 5.0, 2.5):
        c.mark("hit", c.t - k)
    c.to(5, S.but(hip=(0.8, 2.2, -0.4), hipr=(8, -18, 0), chest=(8, -14, 0), rh=(-4.2, 8.8, -9.8), rup=(0.55, -0.1, -0.83), redge=(0.83, 0, 0.55)), "out").to(11, S)
    out.append(c)
    # ---- der Kopfstoß: ganz nah, ganz schnell
    c = Clip("kopfstoss", S, True)
    c.to(4, S.but(hip=(0, 0.6, 1.6), hipr=(-6, 10, 0), belly=(-7, 2, 0), chest=(-12, 4, 0), look=(-22, 0, 0), lh=(9.8, 8.6, -4.4), ledge=(0.8, 0, -0.6), rh=(-10.6, 7.6, -0.4), rup=(-0.4, -0.9, 0.1)), "out")
    c.to(3, S.but(hip=(0, 1.8, -2.8), hipr=(16, 0, 0), belly=(10, 0, 0), chest=(16, 0, 0), look=(52, 0, 0), lh=(9.8, 9.6, -2.4), ledge=(0.85, 0, -0.5), rh=(-10.6, 9.0, 0.6), rup=(-0.4, -0.88, 0.25),
                  fl=(3.0, -4.6, 6, 0, 0)), "strike", go=6).mark("hit", c.t - 0.6)
    c.hold(2).to(9, S, step=(0.1, 1.0))
    out.append(c)
    # ---- das Schildbeben: der Turmschild kracht mit der Kante in den Boden
    c = Clip("schildbeben", S, True)
    c.to(10, S.but(hip=(0, -0.2, 1.0), hipr=(-6, 0, 0), belly=(-7, 0, 0), chest=(-11, -4, 0), look=(-2, 0, 0), lh=(3.4, -3.2, -9.6), ledge=(0, 0.02, -1), rh=(-10.6, 8.8, 1.2), rup=(-0.4, -0.86, 0.3)), "io2")
    c.hold(2)
    c.to(4, S.but(hip=(0, 5.0, -1.8), hipr=(20, 0, 0), belly=(10, 0, 0), chest=(14, -4, 0), look=(8, 0, 0), lh=(3.0, 15.2, -11.4), ledge=(0, 0, -1), rh=(-10.8, 10.8, 1.6), rup=(-0.45, -0.85, 0.28),
                  fr=(-3.6, 4.8, 24, 28, 0), fl=(3.4, -4.4, 8, 0, 0)), "in", go=4).mark("hit", c.t - 0.3)
    c.shake(6, 1.8).hold(5).to(12, S, step=(0.2, 1.0))
    out.append(c)

    # =============================================================== zweite Phase
    b2 = T.but(hip=(-0.8, 1.8, 1.6), hipr=(2, 40, 0), belly=(0, 16, 0), chest=(-2, 26, -4), look=(2, -6, 0), rh=(-9.8, 3.0, 5.6), rup=(-0.56, -0.40, 0.72), redge=(-0.7, 0.0, -0.7),
               lgrip=-6.6, lelb=(0.6, 0.6, -0.2), relb=(-0.5, -0.1, 0.9), fr=(-3.8, 3.8, 42, 0, 0), fl=(3.2, -3.2, 6, 8, 0))
    f2 = T.but(hip=(1.0, 2.2, -1.2), hipr=(9, -30, 0), belly=(5, -14, 0), chest=(9, -26, 4), look=(4, 4, 0), lgrip=-6.6, lelb=(0.8, 0.4, 0.4), relb=(-0.4, 0.5, 0.4),
               fr=(-3.2, 2.4, 6, 30, 0), fl=(3.6, -5.0, 10, 0, 0))
    up2 = T.but(hip=(0, 0.0, 1.6), hipr=(-6, 8, 0), belly=(-10, 2, 0), chest=(-15, 2, 0), look=(-8, 0, 0), rh=(-2.4, -10.4, 1.6), rup=(-0.10, -0.24, 0.96), redge=(0, -0.97, -0.22), lgrip=-5.0,
                relb=(-1, -0.2, 0.0), lelb=(1, -0.2, 0.0), fr=(-3.6, 3.4, 26, 0, 0), fl=(3.2, -3.4, 6, 12, 0))
    dn2 = T.but(hip=(0, 5.0, -2.8), hipr=(28, 0, 0), belly=(14, 0, 0), chest=(20, 0, 0), look=(18, 0, 0), lgrip=-6.0, relb=(-1, 0.2, 0.3), lelb=(1, 0.2, 0.3),
                fr=(-3.8, 4.8, 20, 30, 0), fl=(3.8, -7.8, 8, 0, 0))
    lowr = T.but(hip=(-0.6, 3.2, 1.8), hipr=(10, 34, 0), belly=(5, 12, 0), chest=(8, 18, 0), look=(4, -4, 0), rh=(-9.4, 11.0, 4.6), rup=(-0.45, 0.36, 0.82), redge=(-0.35, 0.80, -0.50), lgrip=-6.2,
                 relb=(-0.7, 0.0, 0.7), lelb=(0.6, 0.6, 0.0), fr=(-3.8, 4.0, 36, 0, 0), fl=(3.2, -3.2, 6, 0, 0))
    # ---- das Pendel: herauf, hinüber, herauf, herab
    c = Clip("pendel", T)
    c.to(8, lowr)
    c.swing(7, -168, axis=(0.92, 0.42, 0.16), body=T.but(hip=(0.6, 0.4, -1.2), hipr=(-4, -20, 0), belly=(-4, -8, 0), chest=(-8, -16, 0), look=(2, 0, 0), lgrip=-6.4, fr=(-3.4, 2.8, 10, 30, 0), fl=(3.4, -4.6, 8, 0, 0)),
            center=(-1.8, 1.6, -0.4), reach=0.12, go=9).mark("hit", c.t - 4.0)
    c.swing(8, 176, axis=(0.90, -0.46, -0.10), body=T.but(hip=(0.6, 3.0, 0.4), hipr=(10, -30, 0), belly=(5, -12, 0), chest=(8, -22, 0), look=(4, 4, 0), lgrip=-6.4, lelb=(0.8, 0.2, 0.4), fr=(-3.6, -0.6, 14, 0, 0),
                                                              fl=(3.4, 2.6, 20, 10, 0)), center=(1.0, 2.6, -1.2), reach=0.12, go=9, shift=(3.4, 2.4, 0)).mark("hit", c.t - 3.6)
    c.to(7, up2, go=4)
    c.swing(6, 190, axis=(1, 0, 0), body=dn2, center=(-0.8, 2.0, -1.2), reach=0.10, go=8, shift=(0, 1.8, -4.4), step=(0.1, 0.75)).mark("hit", c.t - 1.2)
    c.shake(6, 1.8).hold(4).to(12, T, step=(0.2, 1.0))
    out.append(c)
    # ---- der Hammerstoß: mit der Spitze voran, kurz und hart
    c = Clip("hammerstoss", T)
    c.to(6, T.but(hip=(-0.4, 2.2, 2.2), hipr=(0, 30, 0), belly=(0, 10, 0), chest=(-2, 20, 0), look=(3, -4, 0), rh=(-6.8, 6.4, 0.6), rup=(0.10, -0.24, -0.96), redge=(0, 0.96, -0.24), lgrip=-6.6,
                  relb=(-0.7, 0.1, 0.7), lelb=(0.6, 0.6, 0.2), fr=(-3.8, 4.6, 36, 0, 0), fl=(3.0, -2.0, 4, 8, 0)))
    c.to(4, T.but(hip=(0, 2.8, -3.0), hipr=(14, -12, 0), belly=(6, -6, 0), chest=(9, -18, 0), look=(4, 0, 0), rh=(-3.4, 5.4, -11.6), rup=(0.06, -0.14, -0.99), redge=(0, 0.99, -0.14), lgrip=-6.6,
                  relb=(-0.8, 0.4, 0.3), lelb=(0.8, 0.5, 0.4), fr=(-3.6, 6.2, 22, 34, 0), fl=(3.2, -6.8, 4, 0, 0)), "strike", go=12, step=(0.0, 0.9)).mark("hit", c.t - 0.9)
    c.hold(2).to(10, T, step=(0.1, 1.0))
    out.append(c)
    # ---- das Fallbeil: er wartet, bis man zu früh ausweicht
    c = Clip("fallbeil", T)
    c.to(9, up2.but(rh=(-2.6, -9.8, 0.6)), "io2").hold(11, up2.but(rh=(-2.6, -11.2, 2.8), hip=(0, -0.6, 2.4), chest=(-18, 2, 0)))
    c.swing(5, 192, axis=(1, 0, 0), body=dn2.but(hip=(0, 6.2, -3.0)), center=(-0.8, 2.0, -1.2), reach=0.12, go=12, shift=(0, 2.0, -4.6), step=(0.0, 0.7)).mark("hit", c.t - 0.9)
    c.shake(9, 2.6).hold(8).to(14, T, step=(0.2, 1.0))
    out.append(c)
    # ---- der Drehschritt: er weicht zurück und dreht sich in den Rückhandschlag
    c = Clip("drehschritt", T)
    c.mark("dash").spin(8, -0.5, b2.but(hip=(0, 2.0, 0.6)), ease="io", go=-22, dance=1.8)
    c.spin(7, -0.5, T.but(hip=(-0.4, 2.0, -0.6), hipr=(6, 20, 0), chest=(6, 16, 0), look=(4, 0, 0), rh=(-9.4, 6.4, -6.6), rup=(-0.80, -0.12, -0.58), redge=(-0.58, 0, 0.80), lgrip=-6.0, relb=(-0.6, 0.3, 0.6),
                          lelb=(0.8, 0.5, 0.0)), ease="strike", go=6, dance=1.4).mark("hit", c.t - 3.0)
    c.hold(2).to(11, T, step=(0.2, 1.0))
    out.append(c)
    # ---- die Bebenkette: drei Schläge, jeder einen Schritt weiter
    c = Clip("bebenkette", T)
    hi = up2.but(hip=(0, 0.8, 0.8), rh=(-2.6, -8.2, 0.8), rup=(-0.12, -0.52, 0.84), redge=(0, -0.85, -0.52))
    lo = dn2.but(hip=(0, 4.0, -2.0), hipr=(22, 0, 0), chest=(16, 0, 0))
    c.to(9, hi)
    for i in range(3):
        a, b = ((-3.8, 4.4, 20, 26, 0), (3.6, -6.4, 8, 0, 0)) if i % 2 == 0 else ((-3.6, -6.2, 12, 0, 0), (3.8, 4.4, 20, 26, 0))
        c.swing(5, 164, axis=(1, 0, 0), body=lo.but(fr=a, fl=b), center=(-0.8, 2.0, -1.2), reach=0.10, go=10, shift=(0, 1.8, -4.0), step=(0.0, 0.75)).mark("hit", c.t - 1.0)
        c.shake(3, 1.4)
        if i < 2:
            c.to(6, hi.but(fr=(a[0], a[1] + 2.0, a[2], 0, 0), fl=(b[0], b[1] + 3.0, b[2], 0, 0)), go=4)
    c.hold(6).to(13, T, step=(0.2, 1.0))
    out.append(c)
    # ---- das Geröll: ein flacher Schlag in den Boden, die Brocken fliegen dem Gegner entgegen
    c = Clip("geroell", T)
    c.to(9, lowr.but(hip=(-0.8, 4.4, 2.0), rh=(-9.8, 12.6, 4.2), rup=(-0.52, 0.42, 0.74))).hold(2)
    c.swing(6, -122, axis=(0.72, 0.66, 0.10), body=f2.but(hip=(0.8, 3.4, -1.6), hipr=(14, -26, 0), chest=(10, -22, 0)), center=(-1.6, 3.8, -0.4), reach=0.16, go=6, shift=(0.6, 2.4, -1.0)).mark("hit", c.t - 3.2).mark("throw", c.t - 2.6)
    c.to(4, f2.but(rh=(5.6, 2.4, -6.4), rup=(0.66, -0.62, -0.42), redge=(0.4, 0, 0.9)), "out").to(12, T, step=(0.2, 1.0))
    out.append(c)
    return out


# =============================================================================================
# Herzogin Morwen
# =============================================================================================

def morwen(S: Rig, T: Rig) -> list[Clip]:
    out = []
    r0 = S.but(hip=(-0.6, 1.2, 1.2), hipr=(2, 38, 0), belly=(0, 14, 0), chest=(-2, 26, -3), look=(3, -6, 0), rh=(-9.2, 4.6, 4.4), rup=(-0.78, -0.16, 0.60), redge=(-0.60, 0.05, -0.80), lgrip=-8.0,
               relb=(-0.6, 0.0, 0.8), lelb=(0.5, 0.7, -0.2), fr=(-2.4, 3.6, 40, 0, 0), fl=(1.8, -2.8, 4, 0, 0))
    r1 = S.but(hip=(0.8, 1.6, -1.0), hipr=(6, -26, 0), belly=(3, -12, 0), chest=(5, -24, 3), look=(4, 2, 0), lgrip=-8.0, relb=(-0.4, 0.5, 0.4), lelb=(0.9, 0.3, 0.3),
               fr=(-1.8, 2.6, 4, 30, 0), fl=(2.2, -4.6, 10, 0, 0))
    l0 = S.but(hip=(0.7, 1.4, 0.4), hipr=(3, -36, 0), belly=(1, -14, 0), chest=(2, -26, 2), look=(3, 8, 0), rh=(4.8, 4.8, -5.2), rup=(0.88, -0.20, 0.40), redge=(0.40, 0, -0.90), lgrip=-7.6,
               relb=(-0.6, 0.2, 0.3), lelb=(0.9, 0.3, 0.3), fr=(-2.0, 1.6, 10, 10, 0), fl=(2.4, -3.0, 10, 0, 0))
    l1 = S.but(hip=(-0.6, 1.6, -0.6), hipr=(5, 34, 0), belly=(3, 12, 0), chest=(4, 22, 0), look=(4, 0, 0), lgrip=-7.6, relb=(-0.5, 0.2, 0.7), lelb=(0.6, 0.6, 0.0),
               fr=(-2.6, 3.0, 34, 0, 0), fl=(1.8, -4.0, 4, 0, 0))
    hi = S.but(hip=(0, -0.2, 1.2), hipr=(-6, 10, 0), belly=(-9, 2, 0), chest=(-13, 4, 0), look=(-6, 0, 0), rh=(-2.6, -9.6, 1.4), rup=(-0.06, -0.42, 0.90), redge=(0, -0.90, -0.42), lgrip=-6.4,
               relb=(-1, -0.2, 0.0), lelb=(1, -0.1, 0.0), fr=(-2.4, 3.2, 24, 0, 0), fl=(1.8, -3.4, 4, 14, 0))
    lo = S.but(hip=(0, 4.0, -2.4), hipr=(24, 2, 0), belly=(12, 0, 0), chest=(16, -2, 0), look=(14, 0, 0), lgrip=-6.6, relb=(-1, 0.2, 0.3), lelb=(1, 0.2, 0.3), fr=(-2.4, 4.6, 16, 32, 0),
               fl=(2.0, -7.2, 6, 0, 0))

    # ---- der Stielstoß: mit dem eisernen Ende, aus dem Stand
    c = Clip("stielstoss", S)
    c.to(6, S.but(hip=(-0.4, 1.0, 1.8), hipr=(-3, 30, 0), belly=(-2, 10, 0), chest=(-4, 22, 0), look=(3, -4, 0), rh=(-6.8, 1.2, 3.4), rup=(-0.22, -0.52, 0.82), redge=(0.3, -0.80, -0.50), lgrip=-7.0,
                  relb=(-0.6, -0.1, 0.8), lelb=(0.7, 0.6, 0.0)))
    c.to(3.5, S.but(hip=(0, 1.8, -2.2), hipr=(10, -10, 0), belly=(4, -4, 0), chest=(6, -14, 0), look=(3, 0, 0), rh=(-3.8, 1.8, -7.0), rup=(-0.04, -0.34, 0.94), redge=(0.2, -0.92, -0.32), lgrip=-6.4,
                    relb=(-0.9, 0.0, 0.4), lelb=(0.8, 0.4, 0.4), fr=(-2.4, 4.8, 26, 28, 0), fl=(1.8, -5.2, 4, 0, 0)), "strike", go=9, step=(0.0, 0.9)).mark("hit", c.t - 0.8)
    c.hold(1.5).to(9, S, step=(0.1, 1.0))
    out.append(c)
    # ---- das Stabrad: die Sense kreist vor ihr, daraus der Schnitt
    hub = S.but(hip=(0, 1.0, 0.0), hipr=(3, 6, 0), chest=(2, 6, 0), look=(3, 0, 0), rh=(-2.6, 3.0, -11.0), rup=(-0.98, -0.12, -0.12), redge=(0.12, -0.98, 0.0), lhold=0.0, lh=(9.0, 7.0, 1.2), lup=(0.2, 0, -1),
                lelb=(0.6, 0.2, 0.7), relb=(-0.9, 0.3, 0.2))
    c = Clip("stabrad", S)
    c.to(7, hub)
    t0 = c.t
    c.swing(18, 1080, axis=(0.02, 0.06, 1), body=hub.but(fr=(-2.0, 0.4, 16, 0, 0), fl=(1.8, -3.8, 4, 0, 0)), center=hub.rh, ease="lin", go=14)
    for k in range(3):
        c.mark("hit", t0 + 3.5 + k * 6)
    c.to(5, r0.but(fr=(-2.4, 2.8, 34, 0, 0)), "io")
    c.swing(6, -190, axis=(0.06, 1, 0.10), body=r1, center=(-0.4, 4.4, 0.2), reach=0.22, go=6, shift=(0.4, 0.6, 0)).mark("hit", c.t - 3.0)
    c.to(11, S, step=(0.3, 1.0))
    out.append(c)
    # ---- die tiefe Mahd: knöchelhoch, man muss springen
    deep = r0.but(hip=(-0.4, 6.0, 0.8), hipr=(14, 34, 0), belly=(6, 12, 0), chest=(8, 22, 0), look=(-2, -4, 0), rh=(-8.6, 13.4, 1.8), rup=(-0.82, 0.24, 0.52), redge=(-0.52, 0.0, -0.85), lgrip=-7.0,
                  fr=(-3.0, 4.8, 36, 32, 0), fl=(2.4, -4.0, 8, 0, 0))
    c = Clip("tiefmaht", S)
    c.to(8, deep).hold(1.5)
    c.swing(7, -200, axis=(0.03, 1, -0.03), body=deep.but(hipr=(16, -28, 0), belly=(6, -10, 0), chest=(9, -22, 0), look=(0, 2, 0), hip=(0.6, 5.8, -0.8), fr=(-2.4, 3.8, 10, 40, 0)), center=(-0.4, 14.0, -0.6),
            reach=0.22, go=5, shift=(0, 1.8, 0)).mark("hit", c.t - 3.5)
    c.to(12, S, step=(0.2, 1.0))
    out.append(c)
    # ---- der Aufzug: von unten herauf, es hebt den Gegner von den Füßen
    c = Clip("aufzug", S)
    c.to(8, l0.but(hip=(0.6, 4.2, 0.6), hipr=(12, -30, 0), chest=(8, -22, 0), rh=(4.8, 12.0, -4.4), rup=(0.74, 0.34, 0.58), redge=(0.36, 0.55, -0.75), lgrip=-6.8, look=(2, 6, 0)))
    c.swing(7, 176, axis=(-0.62, 0.66, 0.40), body=l1.but(hip=(-0.4, -0.2, -0.4), hipr=(-4, 26, 0), belly=(-5, 10, 0), chest=(-9, 20, 0), look=(-4, 0, 0)), center=(-0.4, 3.4, -0.6), reach=0.2, go=6).mark("hit", c.t - 3.6)
    c.hold(2).to(11, S, step=(0.2, 1.0))
    out.append(c)
    # ---- der Kreisschritt: an ihm vorbei, und im Rücken der Schnitt
    c = Clip("kreisschritt", S)
    c.mark("dash").spin(8, 0.75, r0.but(hip=(0, 2.0, 0)), ease="io", dance=1.6, air=1.6)
    c.spin(7, 0.25, S.but(hip=(0.4, 1.8, -0.6), hipr=(6, -14, 0), chest=(5, -14, 0), look=(4, 0, 0), rh=(3.6, 5.4, -9.4), rup=(0.80, -0.10, -0.58), redge=(0.58, 0, 0.80), lgrip=-7.4, relb=(-0.6, 0.4, 0.3), lelb=(0.9, 0.3, 0.3)),
           ease="strike", dance=0.8).mark("hit", c.t - 3.2)
    c.to(10, S)
    out.append(c)
    # ---- der Nackenhieb: die Klinge greift über den Schild von hinten zu
    c = Clip("nackenhieb", S)
    c.to(8, hi.but(rh=(-3.2, -7.6, 0.6)))
    c.to(5, S.but(hip=(0.2, 1.4, -2.2), hipr=(12, -4, 0), belly=(6, -2, 0), chest=(8, -8, 0), look=(4, 0, 0), rh=(-3.0, -2.6, -9.6), rup=(0.04, -0.46, -0.89), redge=(0, 0.89, -0.46), lgrip=-6.8, relb=(-0.9, 0.0, 0.3),
                  lelb=(0.9, 0.2, 0.3), fr=(-2.2, 4.4, 20, 26, 0), fl=(1.8, -5.6, 4, 0, 0)), "strike", go=8).mark("hook", c.t - 1.0)
    c.to(5, S.but(hip=(-0.2, 2.8, 2.0), hipr=(-2, 12, 0), belly=(-2, 4, 0), chest=(-2, 8, 0), look=(6, 0, 0), rh=(-5.0, 6.8, -1.0), rup=(-0.06, -0.52, -0.85), redge=(0, 0.85, -0.52), lgrip=-6.8, relb=(-0.8, 0.2, 0.6),
                  lelb=(0.7, 0.6, 0.2), fr=(-2.6, 5.0, 30, 0, 0), fl=(1.8, -1.8, 4, 0, 0)), "strike", go=-3).mark("pull", c.t - 2.6)
    c.hold(1.5).to(9, S, step=(0.2, 1.0))
    out.append(c)

    # =============================================================== zweite Phase
    # ---- das Todesrad: zweimal senkrecht herum, bei jedem Schritt näher
    c = Clip("todesrad", T)
    c.to(7, hi)
    for i in range(3):
        a, b = ((-2.4, 4.0, 16, 26, 0), (2.0, -5.4, 6, 0, 0)) if i % 2 == 0 else ((-2.0, -5.2, 10, 0, 0), (2.2, 4.0, 16, 26, 0))
        c.swing(6.5, 200 if i < 2 else 176, axis=(1, 0.06 if i % 2 else -0.06, 0), body=S.but(hip=(0, 2.4, -1.4), hipr=(14, 2, 0), belly=(6, 0, 0), chest=(8, 0, 0), look=(4, 0, 0), lgrip=-6.6, relb=(-1, 0.2, 0.3),
                                                                                             lelb=(1, 0.2, 0.3), fr=a, fl=b), center=(-3.6 if i % 2 else -2.8, 1.6, -1.6), reach=0.10, go=11, shift=(0, 0.6, -1.4), ease="io").mark("hit", c.t - 3.0)
        if i < 2:
            c.swing(5, 150, axis=(1, 0, 0), body=hi.but(hip=(0, 0.8, 0), rh=hi.rh, fr=a, fl=b), center=(-3.2, 1.0, -0.8), ease="lin", go=5)
    c.shake(5, 1.2).hold(4).to(11, T, step=(0.2, 1.0))
    out.append(c)
    # ---- der Sichelsprung
    c = Clip("sichelsprung", T)
    c.to(7, r0.but(hip=(0, 5.0, 0.6), hipr=(18, 20, 0), belly=(6, 6, 0), chest=(8, 10, 0)))
    c.mark("jump").to(6, hi.but(hip=(0, -2.4, 0.4), hipr=(4, 6, 0), chest=(-14, 0, 0), look=(12, 0, 0), fr=(-2.2, 4.4, 10, 44, 3.4), fl=(1.8, -1.4, 6, 28, 5.8)), "out", step=(0.0, 1.0)).hold(3)
    c.swing(5, 176, axis=(1, 0, 0), body=lo.but(hip=(0, 5.0, -1.8)), center=(-1.0, 1.8, -1.0), reach=0.14, shift=(0, 1.2, -3.0), step=(0.0, 0.8)).mark("hit", c.t - 0.9)
    c.shake(6, 1.4).hold(4).to(12, T, step=(0.2, 1.0))
    out.append(c)
    # ---- die Krallen: über Kreuz, zweimal schnell
    c = Clip("krallen", T)
    c.to(5, r0.but(rh=(-8.6, -1.8, 3.4), rup=(-0.62, -0.60, 0.50), redge=(-0.60, 0.2, -0.77)))
    c.swing(5.5, -176, axis=(0.62, 0.74, 0.26), body=r1.but(hip=(0.6, 2.4, -1.2)), center=(-0.4, 3.6, -0.2), reach=0.2, go=8, shift=(0.2, 1.4, 0)).mark("hit", c.t - 2.8)
    c.to(3.5, l0.but(rh=(5.6, -1.0, -3.6), rup=(0.66, -0.56, 0.50), redge=(0.55, 0.2, -0.81), fr=(-2.0, 0.6, 12, 0, 0)), go=2)
    c.swing(5.5, 176, axis=(0.62, -0.74, -0.26), body=l1.but(hip=(-0.6, 2.4, -1.0)), center=(-0.2, 3.6, -0.6), reach=0.2, go=8, shift=(0, 1.4, 0)).mark("hit", c.t - 2.8)
    c.to(9, T, step=(0.2, 1.0))
    out.append(c)
    # ---- der Rabenzug: zweimal quer durch den Gegner
    c = Clip("rabenzug", T)
    low = r0.but(hip=(0, 3.4, 0.8), hipr=(14, 28, 0), chest=(8, 20, 0), look=(0, 0, 0))
    c.to(6, low)
    for i in range(2):
        c.mark("dash").swing(6, -188, axis=(0.05, 1, 0.04), body=r1.but(hip=(0, 2.8, -1.4), hipr=(12, -24, 0), look=(4, 0, 0), fr=(-2.0, 5.0, 20, 40, 0), fl=(1.8, -5.4, 4, 0, 0)), center=(-0.6, 5.0, 0), reach=0.18, go=74,
                             shift=(0, 0.6, 0)).mark("hit", c.t - 3.2)
        c.to(8 if i == 0 else 5, low if i == 0 else T.but(hip=(0, 2.6, 0)), "io")
    c.to(8, T)
    out.append(c)
    # ---- das Aufspießen: die Spitze voran, hochgerissen, über die Schulter geworfen
    c = Clip("aufspiessen", T)
    c.to(9, S.but(hip=(-0.4, 3.0, 2.2), hipr=(6, 32, 0), belly=(3, 10, 0), chest=(4, 22, 0), look=(4, -4, 0), rh=(-7.0, 8.0, 1.6), rup=(-0.08, -0.66, -0.74), redge=(0.02, 0.74, -0.66), lgrip=-7.0, relb=(-0.6, 0.0, 0.8),
                  lelb=(0.6, 0.6, 0.1), fr=(-2.8, 4.8, 38, 0, 0), fl=(1.8, -2.0, 2, 8, 0)))
    c.to(4, S.but(hip=(0, 2.6, -3.2), hipr=(14, -12, 0), belly=(6, -4, 0), chest=(8, -16, 0), look=(4, 0, 0), rh=(-3.0, 5.6, -10.8), rup=(0.02, -0.70, -0.71), redge=(0, 0.35, -0.94), lgrip=-7.0, relb=(-0.8, 0.4, 0.3),
                  lelb=(0.8, 0.5, 0.4), fr=(-2.4, 6.2, 22, 34, 0), fl=(1.8, -6.8, 2, 0, 0)), "strike", go=12, step=(0.0, 0.9)).mark("hit", c.t - 0.8)
    c.hold(4)
    c.to(8, hi.but(hip=(0, 0.6, 0.6), rh=(-3.0, -7.0, -4.6), rup=(-0.04, -0.94, -0.34), redge=(0, 0.34, -0.94)), "io2")
    c.to(5, hi.but(hip=(0, 1.0, 2.2), hipr=(-10, 14, 0), chest=(-16, 10, 0), look=(-20, 0, 0), rh=(-3.6, -8.6, 2.6), rup=(-0.12, -0.44, 0.89), redge=(0, -0.89, -0.44)), "strike").mark("throw", c.t - 2.6)
    c.hold(3).to(12, T, step=(0.2, 1.0))
    out.append(c)
    # ---- der Rückwirbel: drei Drehungen fort vom Gegner, jede ein Schnitt
    c = Clip("rueckwirbel", T)
    ext = S.but(hip=(0, 1.0, 0), hipr=(4, 0, 0), chest=(2, 0, 0), look=(4, 0, 0), rh=(-1.6, 4.6, -10.6), rup=(-0.06, -0.10, -1), redge=(1, 0, 0), lgrip=-7.0, relb=(-1, 0.3, 0.2), lelb=(1, 0.3, 0.2),
                fr=(-1.8, 1.2, 12, 0, 0), fl=(1.8, -1.2, 12, 0, 0))
    c.to(4, r0.but(hip=(0, 2.0, 0))).swing(3.5, -84, axis=(0.03, 1, 0.05), body=ext, center=(-0.6, 4.2, 0), reach=0.1, ease="in")
    t0 = c.t
    c.mark("dash", t0).spin(22, 3.0, ext, go=-62, dance=1.6)
    for k in range(3):
        c.mark("hit", t0 + 4 + k * 6.6)
    c.to(5, r1.but(hip=(0, 3.0, -0.2), rh=(6.4, 6.0, -4.6), rup=(0.92, -0.10, 0.02), redge=(0.0, 0, 0.99)), "out").to(9, T)
    out.append(c)
    return out


# =============================================================================================
# Fürst Kasimir
# =============================================================================================

def kasimir(S: Rig, T: Rig) -> list[Clip]:
    out = []
    r0 = S.but(hip=(-0.6, 1.8, 1.4), hipr=(3, 36, 0), belly=(1, 12, 0), chest=(0, 24, -3), look=(3, -4, 0), rh=(-7.2, 4.2, -0.4), rup=(-0.74, -0.64, 0.20), redge=(-0.2, -0.1, -0.97), lgrip=-4.6,
               relb=(-0.6, 0.0, 0.8), lelb=(0.6, 0.7, 0.0), fr=(-3.0, 4.0, 40, 0, 0), fl=(2.2, -3.0, 4, 0, 0))
    r1 = S.but(hip=(0.8, 1.8, -1.0), hipr=(7, -24, 0), belly=(3, -10, 0), chest=(6, -20, 3), look=(4, 2, 0), lgrip=-4.6, relb=(-0.6, 0.4, 0.4), lelb=(0.9, 0.4, 0.3), fr=(-2.4, 2.8, 6, 30, 0),
               fl=(2.6, -4.6, 8, 0, 0))

    # ---- das Wirbeldach: über dem Kopf, dann herab
    top = S.but(hip=(0, 0.4, 0.4), hipr=(-2, 6, 0), belly=(-4, 2, 0), chest=(-8, 4, 0), look=(0, 0, 0), rh=(-3.4, -11.2, -1.6), rup=(-0.98, -0.08, 0.0), redge=(0, 0, -1), lhold=0.0, lh=(8.6, 6.6, -2.4), lup=(0.2, 0, -1),
                relb=(-0.8, -0.2, 0.3), lelb=(0.7, 0.3, 0.5))
    c = Clip("wirbeldach", S)
    c.to(7, top).swing(13, 900, axis=(0.04, 1, 0.02), body=top.but(fr=(-2.6, -0.4, 18, 0, 0), fl=(2.2, -4.0, 4, 0, 0)), center=top.rh, ease="lin", go=8)
    c.mark("hit", c.t - 10).mark("hit", c.t - 5)
    c.to(3, S.but(hip=(0, 0.6, 0.4), hipr=(-4, 4, 0), chest=(-9, 4, 0), rh=(-3.0, -9.6, 0.6), rup=(-0.12, -0.62, 0.77), redge=(0, -0.77, -0.62), lgrip=-4.6, lelb=(1, -0.1, 0)))
    c.swing(5, 168, axis=(1, 0, 0), body=S.but(hip=(0, 4.0, -2.2), hipr=(20, 0, 0), belly=(9, 0, 0), chest=(13, 0, 0), look=(10, 0, 0), lgrip=-4.6, relb=(-1, 0.2, 0.3), lelb=(1, 0.2, 0.3), fr=(-2.6, 4.4, 20, 30, 0),
                                                fl=(2.4, -6.4, 6, 0, 0)), center=(-1.6, 1.6, -1.2), reach=0.10, go=10, shift=(0, 1.0, -3.2)).mark("hit", c.t - 1.4)
    c.shake(4, 1.0).hold(2).to(11, S, step=(0.2, 1.0))
    out.append(c)
    # ---- das andere Ende: ein Stoß nach vorn, einer nach hinten
    c = Clip("gegenende", S)
    c.to(5, S.but(hip=(-0.2, 1.8, 1.4), hipr=(-1, 26, 0), belly=(0, 8, 0), chest=(-2, 18, 0), rh=(-6.8, 5.4, 0.4), rup=(-0.06, -0.12, -0.99), redge=(0, 0.99, -0.12), lgrip=4.4, relb=(-0.7, 0.0, 0.7), lelb=(0.6, 0.6, 0.1)))
    c.to(3.5, S.but(hip=(0, 2.2, -2.2), hipr=(12, -12, 0), belly=(5, -5, 0), chest=(7, -16, 0), look=(4, 0, 0), rh=(-4.4, 5.0, -8.6), rup=(0.04, -0.08, -0.99), redge=(0, 0.99, -0.08), lgrip=-4.6,
                    fr=(-2.6, 4.6, 24, 26, 0), fl=(2.2, -5.4, 4, 0, 0)), "strike", go=6).mark("hit", c.t - 0.9)
    c.to(4, S.but(hip=(0, 2.0, 2.0), hipr=(-6, 20, 0), belly=(-3, 6, 0), chest=(-5, 16, 0), look=(2, 24, 0), rh=(-6.4, 6.6, 3.4), rup=(0.02, -0.06, -1), redge=(0, 1, -0.06), lgrip=4.4, relb=(-0.7, 0.0, 0.7),
                  lelb=(0.6, 0.6, 0.1), fr=(-2.8, 5.0, 30, 0, 0), fl=(2.2, -2.4, 4, 0, 0)), "strike").mark("hit", c.t - 1.0)
    c.hold(1.5).to(9, S, step=(0.2, 1.0))
    out.append(c)
    # ---- die Wippe: links, rechts, links, rechts – immer mit dem anderen Ende
    c = Clip("wippe", S)
    a0 = S.but(hip=(0, 1.4, -0.4), hipr=(6, 0, 0), belly=(3, 0, 0), chest=(5, 0, 0), look=(4, 0, 0), rh=(-1.6, 3.0, -9.4), rup=(-0.72, -0.62, 0.30), redge=(-0.2, -0.2, -0.96), lgrip=-4.4, relb=(-0.9, 0.3, 0.3), lelb=(0.9, 0.4, 0.3))
    c.to(6, a0.but(chest=(4, 14, 0)))
    for i in range(4):
        q = -1 if i % 2 else 1
        a, b = ((-2.4, 2.8, 14, 20, 0), (2.4, -4.0, 8, 0, 0)) if i % 2 == 0 else ((-2.4, -4.0, 12, 0, 0), (2.4, 2.8, 14, 20, 0))
        c.swing(5, 118 if q > 0 else -118, axis=(0.62, 0.10, 0.78), body=a0.but(chest=(6, -12 * q, 0), hipr=(7, -8 * q, 0), fr=a, fl=b), center=a0.rh, go=7, ease="io").mark("hit", c.t - 1.6)
    c.to(10, S, step=(0.2, 1.0))
    out.append(c)
    # ---- der Drehstich: einmal herum, dann gestreckt
    c = Clip("drehstich", S)
    c.spin(9, 1.0, S.but(hip=(-0.2, 2.6, 1.2), hipr=(2, 26, 0), chest=(0, 20, 0), rh=(-6.6, 5.2, 1.2), rup=(0.02, -0.08, -1), redge=(0, 1, -0.08), lgrip=4.4, relb=(-0.7, 0.0, 0.7), lelb=(0.6, 0.6, 0.1), fr=(-2.8, 4.2, 36, 0, 0),
                         fl=(2.0, -2.4, 0, 10, 0)), ease="io", go=10, dance=1.6, air=1.2)
    c.to(4, S.but(hip=(0, 3.0, -3.6), hipr=(16, -14, 0), belly=(6, -6, 0), chest=(10, -20, 0), look=(4, 0, 0), rh=(-2.6, 4.2, -13.0), rup=(0.03, -0.02, -1), redge=(0, 1, 0), lgrip=-5.0, relb=(-0.8, 0.4, 0.3), lelb=(0.8, 0.5, 0.4),
                  fr=(-2.6, 6.6, 22, 36, 0), fl=(2.0, -7.2, 2, 0, 0)), "strike", go=16, step=(0.0, 0.9)).mark("hit", c.t - 1.0)
    c.hold(3).to(10, S, step=(0.1, 1.0))
    out.append(c)
    # ---- der Rückensprung: hoch und fort, im Flug ein Schnitt
    c = Clip("rueckensprung", S)
    c.to(4, r0.but(hip=(0, 4.0, 0.4), hipr=(12, 26, 0)))
    c.mark("dash").swing(9, -200, axis=(0.24, 1, 0.12), body=r1.but(hip=(0, 0.0, 0.6), hipr=(-6, -14, 0), chest=(-2, -14, 0), fr=(-2.4, 1.6, 10, 30, 2.0), fl=(2.2, -2.6, 8, 30, 1.0)), center=(-0.8, 5.0, -1.4), reach=0.12,
                         go=-44, shift=(0.2, 0.8, 0), air=8.0).mark("hit", c.t - 6.0)
    c.to(4, S.but(hip=(0, 4.4, -0.4), hipr=(12, 4, 0), chest=(8, 0, 0)), "out").to(8, S)
    out.append(c)
    # ---- der Stabsprung: die Klinge in den Boden, beide Füße voran
    c = Clip("stabsprung", S)
    c.to(7, S.but(hip=(0, 3.6, 0.6), hipr=(14, 10, 0), belly=(6, 4, 0), chest=(8, 8, 0), rh=(-2.8, 5.0, -8.6), rup=(-0.02, 0.96, -0.26), redge=(0, -0.26, -0.96), lgrip=-4.4, lelb=(0.9, 0.0, 0.3), relb=(-0.9, 0.3, 0.3)), go=6)
    c.mark("jump").to(6, S.but(hip=(0, -5.0, -3.4), hipr=(-52, 0, 0), belly=(10, 0, 0), chest=(22, 0, 0), look=(8, 0, 0), rh=(-2.8, 3.4, -6.4), rup=(-0.02, 0.99, 0.10), redge=(0, 0.1, -0.99), lgrip=-4.4, lelb=(0.9, 0.0, 0.3),
                               relb=(-0.9, 0.3, 0.3), fr=(-2.0, -13.0, 4, -40, 9.0), fl=(2.0, -13.4, 4, -40, 10.0)), "out", go=18, step=(0.0, 1.0)).mark("hit", c.t - 0.6)
    c.hold(2)
    c.to(6, S.but(hip=(0, 5.0, -0.6), hipr=(16, 6, 0), belly=(6, 0, 0), chest=(8, 0, 0), look=(4, 0, 0), rh=(-4.2, 8.0, -7.6), rup=(-0.86, -0.32, -0.38)), go=14).to(10, S)
    out.append(c)

    # =============================================================== zweite Phase: zwei Klingen
    ra = T.but(hip=(-0.5, 1.8, 0.6), hipr=(4, 32, 0), belly=(2, 10, 0), chest=(2, 22, -3), rh=(-9.8, 1.8, 2.6), rup=(-0.56, -0.64, 0.52), redge=(-0.5, -0.1, -0.86), relb=(-0.6, 0.0, 0.8), fr=(-2.8, 3.8, 36, 0, 0))
    wide = T.but(hip=(0, 2.4, 0.8), hipr=(8, 0, 0), belly=(4, 0, 0), chest=(4, 0, 0), look=(4, 0, 0), rh=(-11.4, 6.6, 0.8), rup=(-0.74, -0.20, 0.64), redge=(-0.6, 0.2, -0.77), lh=(11.4, 6.6, 0.8), lup=(0.74, -0.20, 0.64),
                 ledge=(0.6, 0.2, -0.77), relb=(-0.5, 0.2, 0.8), lelb=(0.5, 0.2, 0.8))
    R = dict(deg=-168, axis=(0.10, 1, 0.10), center=(-1.6, 5.0, -0.4), reach=0.16, shift=(0.6, 0.4, -1.0))
    L = dict(deg=168, axis=(-0.10, 1, 0.10), center=(1.6, 5.0, -0.4), reach=0.16, shift=(-0.6, 0.4, -1.0))
    # ---- der Scherenlauf: im Lauf beide Klingen über Kreuz
    c = Clip("scherenlauf", T)
    c.to(6, wide)
    c.mark("dash").arcs(7, T.but(hip=(0, 2.4, -2.0), hipr=(16, 0, 0), belly=(6, 0, 0), chest=(8, 0, 0), look=(2, 0, 0), relb=(-0.6, 0.4, 0.2), lelb=(0.6, 0.4, 0.2), fr=(-2.6, 5.0, 16, 36, 0), fl=(2.4, -6.0, 6, 0, 0)),
                          r=dict(R, deg=-138), l=dict(L, deg=138, delay=0.12), go=46).mark("hit", c.t - 3.4)
    c.hold(2).to(10, T, step=(0.1, 1.0))
    out.append(c)
    # ---- die Fontäne: beide von unten herauf
    c = Clip("fontaene", T)
    c.to(7, T.but(hip=(0, 5.0, 0.4), hipr=(18, 0, 0), belly=(8, 0, 0), chest=(10, 0, 0), look=(-4, 0, 0), rh=(-8.8, 13.0, 1.6), rup=(-0.36, 0.52, 0.77), redge=(-0.1, 0.80, -0.58), lh=(8.8, 13.0, 1.6), lup=(0.36, 0.52, 0.77),
                  ledge=(0.1, 0.80, -0.58), relb=(-0.6, 0.1, 0.8), lelb=(0.6, 0.1, 0.8)))
    c.arcs(6, T.but(hip=(0, -0.6, -0.8), hipr=(-6, 0, 0), belly=(-7, 0, 0), chest=(-12, 0, 0), look=(-8, 0, 0), relb=(-0.8, -0.2, 0.2), lelb=(0.8, -0.2, 0.2), fr=(-2.6, 3.4, 20, 20, 0), fl=(2.4, -3.6, 6, 0, 0)),
           r=dict(deg=-176, axis=(1, 0.16, 0), center=(-3.6, 1.8, -0.8), shift=(0.8, 0, -0.6)), l=dict(deg=-176, axis=(1, -0.16, 0), center=(3.6, 1.8, -0.8), shift=(-0.8, 0, -0.6)), go=8).mark("hit", c.t - 3.0)
    c.hold(3).to(11, T, step=(0.2, 1.0))
    out.append(c)
    # ---- das Trommelfeuer: acht Schläge, links, rechts, immer schneller
    hr = T.but(hip=(0, 1.8, -0.6), hipr=(8, -6, 0), belly=(4, -2, 0), chest=(6, -10, 0), look=(4, 0, 0), rh=(-6.2, -5.6, 0.4), rup=(-0.16, -0.74, 0.65), redge=(0, -0.66, -0.75), lh=(4.0, 6.6, -11.4), lup=(0.05, -0.05, -1),
               ledge=(0, 1, -0.05), relb=(-0.8, 0.0, 0.4), lelb=(0.8, 0.3, 0.3))
    hl = T.but(hip=(0, 1.8, -0.6), hipr=(8, 6, 0), belly=(4, 2, 0), chest=(6, 10, 0), look=(4, 0, 0), lh=(6.2, -5.6, 0.4), lup=(0.16, -0.74, 0.65), ledge=(0, -0.66, -0.75), rh=(-4.0, 6.6, -11.4), rup=(-0.05, -0.05, -1),
               redge=(0, 1, -0.05), relb=(-0.8, 0.3, 0.3), lelb=(0.8, 0.0, 0.4))
    c = Clip("trommelfeuer", T)
    c.to(6, hr)
    for i in range(8):
        a, b = ((-2.4, 2.6, 14, 18, 0), (2.4, -3.6, 8, 0, 0)) if (i // 2) % 2 == 0 else ((-2.4, -3.6, 12, 0, 0), (2.4, 2.6, 14, 18, 0))
        dur = 4.4 - 0.18 * i
        body = (hl if i % 2 == 0 else hr).but(fr=a, fl=b)
        d = dict(deg=122, axis=(1, 0.12, 0), center=(-3.4, 1.0, -1.6), shift=(1.2, 0.6, -2.2)) if i % 2 == 0 else dict(deg=122, axis=(1, -0.12, 0), center=(3.4, 1.0, -1.6), shift=(-1.2, 0.6, -2.2))
        c.arcs(dur, body, r=d if i % 2 == 0 else None, l=d if i % 2 else None, go=4, ease="io").mark("hit", c.t - 1.2)
    c.to(11, T, step=(0.2, 1.0))
    out.append(c)
    # ---- der Doppelstoß: beide Spitzen zugleich, kein Schild hält das
    c = Clip("doppelstoss", T)
    c.to(8, T.but(hip=(0, 2.6, 2.4), hipr=(0, 0, 0), belly=(-2, 0, 0), chest=(-5, 0, 0), look=(4, 0, 0), rh=(-8.0, 5.4, 2.6), rup=(0.10, -0.06, -0.99), redge=(0, 0.99, -0.06), lh=(8.0, 5.4, 2.6), lup=(-0.10, -0.06, -0.99),
                  ledge=(0, 0.99, -0.06), relb=(-0.6, 0.0, 0.8), lelb=(0.6, 0.0, 0.8), fr=(-2.8, 5.0, 34, 0, 0), fl=(2.4, -2.0, 4, 10, 0)))
    c.hold(1.5)
    c.to(4, T.but(hip=(0, 3.4, -3.8), hipr=(18, 0, 0), belly=(7, 0, 0), chest=(10, 0, 0), look=(4, 0, 0), rh=(-3.4, 4.6, -13.4), rup=(0.08, -0.02, -1), redge=(0, 1, 0), lh=(3.4, 4.6, -13.4), lup=(-0.08, -0.02, -1), ledge=(0, 1, 0),
                  relb=(-0.8, 0.4, 0.3), lelb=(0.8, 0.4, 0.3), fr=(-2.6, 7.0, 20, 38, 0), fl=(2.4, -7.4, 4, 0, 0)), "strike", go=18, step=(0.0, 0.9)).mark("hit", c.t - 0.9)
    c.hold(4).to(11, T, step=(0.1, 1.0))
    out.append(c)
    # ---- der Kreisel: am Ort, die Klingen steigen dabei von den Knien bis über den Kopf
    c = Clip("kreisel", T)
    lo = T.but(hip=(0, 4.6, 0), hipr=(10, 0, 0), chest=(6, 0, 0), look=(0, 0, 0), rh=(-12.6, 13.0, -1.0), rup=(-0.96, 0.24, 0.0), redge=(0, 0, -1), lh=(12.6, 13.0, -1.0), lup=(0.96, 0.24, 0.0), ledge=(0, 0, 1),
               relb=(-0.3, 0.7, 0.4), lelb=(0.3, 0.7, 0.4), fr=(-2.8, 1.0, 14, 0, 0), fl=(2.8, -1.0, 14, 0, 0))
    hi = lo.but(hip=(0, 0.2, 0), hipr=(-2, 0, 0), chest=(-6, 0, 0), rh=(-11.6, -5.4, -1.0), rup=(-0.88, -0.46, 0.0), lh=(11.6, -5.4, -1.0), lup=(0.88, -0.46, 0.0))
    c.to(6, lo)
    t0 = c.t
    c.spin(9, 1.5, lo, ease="in", dance=1.4).spin(12, 2.0, hi, ease="out", dance=1.6)
    for k in range(4):
        c.mark("hit", t0 + 5 + k * 4.2)
    c.to(5, T.but(hip=(0.6, 2.8, 0)), "out").to(9, T)
    out.append(c)
    # ---- das Klingenkreuz: gekreuzt gedeckt, dann auseinandergerissen
    cross = T.but(hip=(0, 2.2, 0.8), hipr=(6, 0, 0), belly=(2, 0, 0), chest=(4, 0, 0), look=(4, 0, 0), rh=(-3.6, 4.4, -9.4), rup=(0.66, -0.74, -0.08), redge=(-0.1, 0, -0.99), lh=(3.6, 5.2, -9.8), lup=(-0.66, -0.74, -0.08),
                  ledge=(0.1, 0, -0.99), relb=(-0.8, 0.5, 0.3), lelb=(0.8, 0.5, 0.3))
    c = Clip("klingenkreuz", T)
    c.to(5, cross, "snap").hold(13, cross.but(hip=(0, 2.8, 1.2)))
    c.to(4, T.but(hip=(0, 0.8, -1.8), hipr=(2, 0, 0), belly=(-2, 0, 0), chest=(-6, 0, 0), look=(2, 0, 0), rh=(-13.0, 4.4, -3.2), rup=(-0.90, -0.30, -0.30), redge=(-0.3, 0, -0.95), lh=(13.0, 4.4, -3.2), lup=(0.90, -0.30, -0.30),
                  ledge=(0.3, 0, -0.95), relb=(-0.4, 0.5, 0.5), lelb=(0.4, 0.5, 0.5), fr=(-2.8, 3.4, 24, 20, 0), fl=(2.4, -4.4, 6, 0, 0)), "strike", go=10).mark("hit", c.t - 1.6)
    c.hold(3).to(10, T, step=(0.2, 1.0))
    out.append(c)
    return out


# =============================================================================================
# Graf Ansgar
# =============================================================================================

def ansgar(S: Rig, T: Rig) -> list[Clip]:
    out = []
    rb = S.but(hip=(-0.4, 1.2, 0.8), hipr=(2, 36, 0), belly=(1, 10, 0), chest=(1, 20, -2), look=(2, -2, 0), rh=(-9.4, 1.4, 1.8), rup=(-0.56, -0.68, 0.46), redge=(-0.5, -0.1, -0.86), relb=(-0.6, 0.0, 0.8), fr=(-2.0, 3.8, 46, 0, 0))
    lb = S.but(hip=(0.5, 1.3, -0.2), hipr=(4, -26, 0), belly=(2, -10, 0), chest=(3, -22, 2), look=(3, 4, 0), lh=(9.4, 1.6, 1.6), lup=(0.56, -0.68, 0.46), ledge=(0.5, -0.1, -0.86), lelb=(0.6, 0.0, 0.8),
               rh=(-3.4, 7.8, -9.0), rup=(0.10, -0.52, -0.85), redge=(0, 0.85, -0.52), fr=(-1.8, 2.8, 20, 24, 0), fl=(1.8, -4.0, 6, 0, 0))
    R = dict(deg=-158, axis=(0.24, 1, 0.16), center=(-1.4, 3.2, 0.2), reach=0.16, shift=(0.3, 1.4, 0))
    L = dict(deg=158, axis=(-0.24, 1, 0.16), center=(1.4, 3.2, 0.2), reach=0.16, shift=(-0.3, 1.4, 0))

    # ---- der Schnappschnitt: nur aus dem Handgelenk
    c = Clip("schnappschnitt", S)
    c.to(3.5, S.but(hipr=(0, 24, 0), chest=(0, 12, 0), lh=(5.4, 5.0, -8.8), lup=(0.52, -0.80, -0.30), ledge=(0.4, 0.1, -0.9)))
    c.arcs(3.5, S.but(hip=(0, 1.0, -0.8), hipr=(4, 34, 0), chest=(2, 14, 0), rh=(-7.4, 2.4, 0.6)), l=dict(deg=118, axis=(-0.4, 1, 0.1), center=(2.2, 4.6, -5.4), shift=(-0.4, 0.8, -1.4)), go=4).mark("hit", c.t - 1.7)
    c.to(6, S)
    out.append(c)
    # ---- der Kreuzhieb: beide zugleich über Kreuz
    c = Clip("kreuzhieb", S)
    up = S.but(hip=(0, 0.6, 1.0), hipr=(-2, 8, 0), belly=(-3, 0, 0), chest=(-7, 2, 0), look=(2, 0, 0), rh=(-9.0, -3.4, 0.6), rup=(-0.52, -0.72, 0.46), redge=(-0.4, -0.4, -0.82), lh=(9.0, -3.4, 0.6), lup=(0.52, -0.72, 0.46),
               ledge=(0.4, -0.4, -0.82), relb=(-0.6, 0.0, 0.7), lelb=(0.6, 0.0, 0.7), fr=(-2.0, 3.2, 26, 0, 0), fl=(1.6, -2.8, 4, 10, 0))
    c.to(7, up).hold(1)
    c.arcs(5, S.but(hip=(0, 2.4, -1.8), hipr=(12, 4, 0), belly=(6, 0, 0), chest=(9, 0, 0), look=(4, 0, 0), relb=(-0.7, 0.4, 0.2), lelb=(0.7, 0.4, 0.2), fr=(-2.0, 4.4, 24, 26, 0), fl=(1.6, -5.0, 4, 0, 0)),
           r=dict(deg=-150, axis=(-0.50, 0.70, 0.45), center=(-1.2, 1.8, -1.4), shift=(0.8, 1.2, -1.8)), l=dict(deg=150, axis=(0.50, 0.70, 0.45), center=(1.2, 1.8, -1.4), shift=(-0.8, 1.2, -1.8), delay=0.10), go=8).mark("hit", c.t - 2.0)
    c.hold(2).to(9, S, step=(0.2, 1.0))
    out.append(c)
    # ---- der Flügelschlag: beide Klingen fegen nach außen
    c = Clip("fluegelschlag", S)
    shut = S.but(hip=(0, 2.0, 1.0), hipr=(6, 10, 0), belly=(4, 2, 0), chest=(6, 4, 0), look=(3, 0, 0), rh=(-2.0, 5.0, -8.6), rup=(0.82, -0.44, -0.36), redge=(0.36, 0, 0.93), lh=(2.6, 7.0, -9.2), lup=(-0.82, -0.44, -0.36),
                 ledge=(-0.36, 0, 0.93), relb=(-0.8, 0.5, 0.2), lelb=(0.8, 0.5, 0.2))
    c.to(6, shut).hold(1)
    c.arcs(5, S.but(hip=(0, 0.4, -1.4), hipr=(0, 8, 0), belly=(-2, 0, 0), chest=(-6, 2, 0), look=(2, 0, 0), relb=(-0.4, 0.4, 0.6), lelb=(0.4, 0.4, 0.6), fr=(-2.0, 3.6, 26, 18, 0), fl=(1.6, -4.4, 4, 0, 0)),
           r=dict(deg=146, axis=(0.05, 1, 0.10), center=(-2.2, 4.6, -2.0), reach=0.2, shift=(-1.2, 0, 0.4)), l=dict(deg=-146, axis=(-0.05, 1, 0.10), center=(2.2, 5.2, -2.0), reach=0.2, shift=(1.2, 0, 0.4)), go=8).mark("hit", c.t - 2.4)
    c.hold(2).to(9, S, step=(0.2, 1.0))
    out.append(c)
    # ---- die Stichfolge: links, rechts, links
    c = Clip("stichfolge", S)
    pr = S.but(hip=(0, 2.0, -1.6), hipr=(10, -14, 0), belly=(4, -5, 0), chest=(5, -16, 0), look=(3, 0, 0), rh=(-2.6, 2.6, -13.0), rup=(0.03, -0.04, -1), redge=(0, 1, -0.04), relb=(-0.8, 0.4, 0.3), lh=(8.0, 5.0, -1.0),
               lup=(0.06, -0.12, -0.99), ledge=(0, 0.99, -0.12), lelb=(0.6, 0.0, 0.8), fr=(-1.8, 3.8, 24, 24, 0), fl=(1.4, -4.6, 2, 0, 0))
    pl = S.but(hip=(0, 2.0, -1.6), hipr=(10, 20, 0), belly=(4, 6, 0), chest=(5, 18, 0), look=(3, 0, 0), lh=(2.6, 3.0, -13.0), lup=(-0.03, -0.04, -1), ledge=(0, 1, -0.04), lelb=(0.8, 0.4, 0.3), rh=(-8.0, 4.6, -0.6),
               rup=(-0.06, -0.12, -0.99), redge=(0, 0.99, -0.12), relb=(-0.6, 0.0, 0.8), fr=(-1.8, 3.8, 34, 10, 0), fl=(1.4, -5.2, 0, 0, 0))
    c.to(5, pr.but(hip=(0, 1.6, 0.8), hipr=(0, 26, 0), chest=(0, 20, 0), rh=(-8.0, 4.6, 0.0), lh=(3.4, 6.4, -9.0)))
    c.to(3.2, pr, "strike", go=7).mark("hit", c.t - 0.8).to(3.6, pl, "strike", go=6).mark("hit", c.t - 0.8).to(3.6, pr.but(hip=(0, 2.8, -2.8)), "strike", go=9).mark("hit", c.t - 0.8)
    c.hold(1.5).to(9, S, step=(0.1, 1.0))
    out.append(c)
    # ---- die Rolle: unter dem Hieb hindurch, dahinter wieder auf den Beinen
    c = Clip("rolle", S)
    ball = S.but(hip=(0, 8.4, -1.0), hipr=(70, 0, 0), belly=(26, 0, 0), chest=(30, 0, 0), look=(96, 0, 0), rh=(-7.4, 15.0, -4.0), rup=(-0.62, 0.30, 0.72), redge=(-0.7, 0, -0.7), lh=(7.4, 15.0, -4.0), lup=(0.62, 0.30, 0.72),
                 ledge=(0.7, 0, -0.7), fr=(-1.8, 1.0, 10, 40, 1.0), fl=(1.6, -1.0, 6, 40, 1.0))
    c.mark("dash").to(4, S.but(hip=(0, 6.4, -2.0), hipr=(44, 0, 0), belly=(16, 0, 0), chest=(18, 0, 0), look=(46, 0, 0), rh=(-8.6, 12.6, -3.0), rup=(-0.6, 0.10, 0.78), redge=(-0.7, 0, -0.7), lh=(8.6, 12.6, -3.0), lup=(0.6, 0.10, 0.78),
                               ledge=(0.7, 0, -0.7), fr=(-2.0, 4.4, 20, 40, 0), fl=(1.6, -3.4, 4, 10, 0)), "out", go=14)
    c.to(7, ball, "lin", go=34)
    c.arcs(6, S.but(hip=(0, 0.6, -0.6), hipr=(-2, -10, 0), belly=(-3, -4, 0), chest=(-5, -12, 0), look=(0, 0, 0)), r=dict(deg=-150, axis=(0.8, 0.6, 0.1), center=(-2.0, 4.0, -1.0)), go=8).mark("hit", c.t - 2.8)
    c.to(8, S)
    out.append(c)
    # ---- die Finte: der Hieb, der nicht kommt – und der Stich, der kommt
    c = Clip("finte", S)
    c.to(5, rb).arcs(2.5, S.but(hipr=(2, 12, 0), chest=(2, 4, 0)), r=dict(R, deg=-46), ease="out").to(4, rb.but(hipr=(2, 26, 0), lh=(6.6, 5.4, -2.0), lup=(0.05, -0.08, -1), ledge=(0, 1, -0.08), lelb=(0.6, 0.0, 0.8)), "out")
    c.to(3.5, pl.but(hip=(0, 3.0, -3.0), hipr=(14, 22, 0)), "strike", go=15).mark("hit", c.t - 0.8)
    c.hold(2.5).to(9, S, step=(0.1, 1.0))
    out.append(c)

    # =============================================================== zweite Phase
    ra, la = rb.but(hip=(-0.4, 2.0, 0.6)), lb.but(hip=(0.5, 2.0, -0.2))
    # ---- der Sturzflug: hoch, beide Klingen nach unten
    c = Clip("sturzflug", T)
    c.to(6, T.but(hip=(0, 5.2, 0.6), hipr=(18, 10, 0), belly=(6, 0, 0), chest=(8, 4, 0), look=(-4, 0, 0), rh=(-9.4, 9.0, 3.4), rup=(-0.5, 0.0, 0.87), redge=(-0.5, 0.6, -0.6), lh=(9.4, 9.0, 3.4), lup=(0.5, 0.0, 0.87), ledge=(0.5, 0.6, -0.6)))
    c.mark("jump").to(6, T.but(hip=(0, -2.6, 0.4), hipr=(6, 0, 0), belly=(-5, 0, 0), chest=(-10, 0, 0), look=(24, 0, 0), rh=(-6.4, -7.0, -3.4), rup=(-0.05, 0.62, -0.78), redge=(0, -0.78, -0.62), lh=(6.4, -7.0, -3.4), lup=(0.05, 0.62, -0.78),
                               ledge=(0, -0.78, -0.62), relb=(-0.8, -0.3, 0.2), lelb=(0.8, -0.3, 0.2), fr=(-1.8, 3.8, 10, 50, 4.0), fl=(1.6, -0.6, 6, 40, 6.0)), "out", step=(0.0, 1.0)).hold(3)
    c.to(4, T.but(hip=(0, 6.4, -1.6), hipr=(24, 0, 0), belly=(10, 0, 0), chest=(12, 0, 0), look=(14, 0, 0), rh=(-3.6, 10.4, -9.6), rup=(0.04, 0.90, -0.42), redge=(0, -0.42, -0.90), lh=(3.6, 10.4, -9.6), lup=(-0.04, 0.90, -0.42),
                  ledge=(0, -0.42, -0.90), fr=(-2.2, 5.0, 16, 44, 0), fl=(1.8, -3.0, 6, 0, 0)), "in", step=(0.0, 0.8)).mark("hit", c.t - 0.4)
    c.shake(5, 1.2).hold(4).to(12, T, step=(0.2, 1.0))
    out.append(c)
    # ---- die Acht: vier Schnitte in einer liegenden Acht, immer in Bewegung
    c = Clip("acht", T)
    c.to(5, ra)
    for i in range(4):
        fr, fl = ((-1.8, 3.2, 20, 26, 0), (1.8, -4.4, 6, 0, 0)) if i % 2 == 0 else ((-1.8, -4.2, 20, 0, 0), (1.6, 3.0, 14, 24, 0))
        lean = 6 if i % 2 == 0 else -6
        if i % 2 == 0:
            c.arcs(5, la.but(fr=fr, fl=fl, hip=(0.8, 2.4, -0.4), hipr=(8, -24, lean)), r=dict(R, axis=(0.5, 0.85, 0.2)), go=13).mark("hit", c.t - 2.4)
        else:
            c.arcs(5, ra.but(fr=fr, fl=fl, hip=(-0.8, 2.4, -0.4), hipr=(8, 26, lean)), l=dict(L, axis=(0.5, -0.85, -0.2), deg=-158), go=13).mark("hit", c.t - 2.4)
    c.to(9, T, step=(0.2, 1.0))
    out.append(c)
    # ---- die Windmühle: abwechselnd über den Kopf, sechsmal
    c = Clip("windmuehle", T)
    hr = T.but(hip=(0, 1.6, -0.6), hipr=(8, -8, 0), belly=(4, -2, 0), chest=(6, -10, 0), look=(3, 0, 0), rh=(-6.4, -6.0, 0.6), rup=(-0.18, -0.76, 0.62), redge=(0, -0.62, -0.78), lh=(3.6, 7.0, -11.0), lup=(0.05, 0.0, -1), ledge=(0, 1, 0),
               relb=(-0.8, 0.0, 0.4), lelb=(0.8, 0.3, 0.3))
    hl = T.but(hip=(0, 1.6, -0.6), hipr=(8, 22, 0), belly=(4, 4, 0), chest=(6, 12, 0), look=(3, 0, 0), lh=(6.4, -6.0, 0.6), lup=(0.18, -0.76, 0.62), ledge=(0, -0.62, -0.78), rh=(-3.6, 7.0, -11.0), rup=(-0.05, 0.0, -1), redge=(0, 1, 0),
               relb=(-0.8, 0.3, 0.3), lelb=(0.8, 0.0, 0.4))
    c.to(5, hr)
    for i in range(6):
        a, b = ((-1.8, 2.8, 20, 20, 0), (1.6, -3.8, 4, 0, 0)) if (i // 2) % 2 == 0 else ((-1.8, -3.6, 18, 0, 0), (1.6, 2.8, 10, 20, 0))
        d = dict(deg=126, axis=(1, 0.12, 0), center=(-3.2, 1.0, -1.6), shift=(1.2, 0.6, -2.2)) if i % 2 == 0 else dict(deg=126, axis=(1, -0.12, 0), center=(3.2, 1.0, -1.6), shift=(-1.2, 0.6, -2.2))
        c.arcs(4.2, (hl if i % 2 == 0 else hr).but(fr=a, fl=b), r=d if i % 2 == 0 else None, l=d if i % 2 else None, go=5, ease="io").mark("hit", c.t - 1.3)
    c.to(9, T, step=(0.2, 1.0))
    out.append(c)
    # ---- die Rückkehr: ein Satz fort, und schon ist er wieder da
    c = Clip("rueckkehr", T)
    c.mark("dash").to(6, T.but(hip=(0, 2.8, 0.8), hipr=(4, 30, 0), chest=(4, 16, 0), rh=(-8.4, 5.0, 2.0), rup=(0.05, -0.08, -1), redge=(0, 1, -0.08), lh=(3.4, 7.6, -9.0)), "out", go=-46, air=2.6)
    c.hold(1.5)
    c.mark("dash").to(5, pr.but(hip=(0, 3.4, -3.8), hipr=(15, -20, 0), chest=(8, -22, 0), rh=(-1.8, 2.2, -14.0), fr=(-1.8, 7.2, 34, 34, 0), fl=(1.0, -7.8, 0, 0, 0)), "strike", go=66, step=(0.0, 0.9)).mark("hit", c.t - 1.0)
    c.hold(2.5).to(9, T, step=(0.1, 1.0))
    out.append(c)
    # ---- der Federschritt: rechts, links an ihm vorbei, jedes Mal ein Schnitt
    c = Clip("federschritt", T)
    c.to(3, ra)
    c.mark("dash").arcs(6, la.but(hip=(0.6, 2.6, -0.4), hipr=(6, -20, 8)), r=R, go=8).mark("hit", c.t - 2.6)
    c.mark("dash").arcs(6, ra.but(hip=(-0.6, 2.6, -0.4), hipr=(6, 24, -8)), l=L, go=8).mark("hit", c.t - 2.6)
    c.to(8, T)
    out.append(c)
    # ---- der Schwanengesang: Schnitt, Schnitt, Drehung, Sprung – und beide Klingen herab
    wings = S.but(hip=(0, -0.2, 0), hipr=(2, 0, 0), chest=(-3, 0, 0), look=(2, 0, 0), rh=(-12.6, 0.4, -1.2), rup=(-0.96, -0.26, 0.0), redge=(0, 0, -1), lh=(12.6, 0.4, -1.2), lup=(0.96, -0.26, 0.0), ledge=(0, 0, 1),
                  relb=(-0.3, 0.6, 0.4), lelb=(0.3, 0.6, 0.4), fr=(-1.4, 0.8, 10, 20, 0), fl=(1.2, -0.6, 6, 24, 0))
    c = Clip("schwanengesang", T)
    c.to(4, ra).arcs(4.6, la, r=R, go=8).mark("hit", c.t - 2.2)
    c.arcs(4.6, ra.but(fr=(-1.8, -2.6, 24, 0, 0), fl=(1.6, 2.6, 14, 22, 0)), l=L, go=8).mark("hit", c.t - 2.2)
    c.spin(10, 1.5, wings.but(hip=(0, 0.4, 0)), go=14, dance=1.0, air=3.0).mark("hit", c.t - 6.5).mark("hit", c.t - 3.0)
    c.spin(4, 0.5, up.but(hip=(0, 0.4, 0.6)), ease="out", go=4)
    c.arcs(5, T.but(hip=(0, 5.4, -2.0), hipr=(22, 0, 0), belly=(10, 0, 0), chest=(12, 0, 0), look=(10, 0, 0), relb=(-0.8, 0.3, 0.3), lelb=(0.8, 0.3, 0.3), fr=(-2.2, 4.8, 18, 36, 0), fl=(1.8, -5.6, 6, 0, 0)),
           r=dict(deg=152, axis=(1, 0.16, 0), center=(-3.0, 1.2, -1.4), shift=(1.6, 2.4, -2.4)), l=dict(deg=152, axis=(1, -0.16, 0), center=(3.0, 1.2, -1.4), shift=(-1.6, 2.4, -2.4)), go=12).mark("hit", c.t - 1.4)
    c.shake(5, 1.2).hold(5).to(12, T, step=(0.2, 1.0))
    out.append(c)
    return out


# =============================================================================================
# Für alle: Treffer, Ausweichen, Drohen, Waffenspiel, Sieg
# =============================================================================================

def _push(B: Rig, d: tuple, back: float) -> Rig:
    """Der Leib gibt einem Treffer nach: ``d`` = (seitlich, tief, nach hinten, nicken, drehen, kippen)."""
    x, y, z, nod, turn, roll = d
    def off(v, *a):
        return tuple(p + q for p, q in zip(v, a))
    return B.but(hip=off(B.hip, x * 0.8, y, z), hipr=off(B.hipr, nod * 0.5, turn * 0.5, roll * 0.5), belly=off(B.belly, nod * 0.5, turn * 0.4, 0), chest=off(B.chest, nod, turn, roll), look=off(B.look, nod * 1.3, turn * 1.2, roll * 1.2),
                 rh=off(B.rh, x * 1.4, y * 0.8 + 0.4, z * 1.2), lh=off(B.lh, x * 1.4, y * 0.8 + 0.4, z * 1.2))


def reactions(S: Rig, T: Rig, bar: bool, weight: float = 1.0, dodge: float = 34.0) -> list[Clip]:
    """``weight``: wie schwer er ist (schwere geben weniger nach); ``dodge``: Weite eines Ausweichschritts (0: weicht nicht aus)."""
    out = []
    k = 1.0 / weight
    for q, B, b in (("", S, bar), ("2", T, False)):
        for n, d in (("vorn", (0.0, 0.6, 1.8, -13, 6, 0)), ("hinten", (0.0, 0.8, -1.8, 15, 0, 0)), ("links", (-1.5, 0.6, 0.4, 2, 15, -9)), ("rechts", (1.5, 0.6, 0.4, 2, -15, 9))):
            c = Clip("getroffen_" + n + q, B, b)
            c.to(2.5, _push(B, tuple(v * k for v in d), 0), "snap").to(7.5, B, "io")
            out.append(c)
        if dodge:
            low = B.but(hip=(B.hip[0], B.hip[1] + 2.4, B.hip[2]), hipr=(B.hipr[0] + 6, B.hipr[1], 0), chest=(B.chest[0] + 5, B.chest[1], 0))
            for n, sx in (("l", 1), ("r", -1)):
                c = Clip("ausweichen_" + n + q, B, b)
                c.mark("dash").to(4, low.but(hip=(1.4 * sx, B.hip[1] + 2.6, 0), hipr=(B.hipr[0] + 5, B.hipr[1], 9 * sx), fr=(B.fr[0] - (0.4 if sx > 0 else 1.4), B.fr[1], B.fr[2], 18, 1.4), fl=(B.fl[0] + (1.4 if sx > 0 else 0.4), B.fl[1], B.fl[2], 18, 1.4)), "out")
                c.to(4, low.but(hip=(-0.4 * sx, B.hip[1] + 1.8, 0))).to(6, B)
                out.append(c)
            c = Clip("ausweichen_h" + q, B, b)
            c.mark("dash").to(5, low.but(hip=(0, B.hip[1] + 1.4, 1.4), hipr=(B.hipr[0] - 8, B.hipr[1], 0), chest=(B.chest[0] + 8, B.chest[1], 0), fr=(B.fr[0], B.fr[1] + 0.6, B.fr[2], 26, 1.8), fl=(B.fl[0], B.fl[1] + 0.6, B.fl[2], 20, 2.2)), "out", air=2.4)
            c.to(4, low).to(6, B)
            out.append(c)
    return out


def gestures(name: str, S: Rig, T: Rig, bar: bool) -> list[Clip]:
    """Was er tut, wenn er gerade nicht zuschlägt: drohen (beide Phasen), mit der Waffe spielen, siegen."""
    out = []
    proud = dict(hip=(0, -0.2, 0.2), hipr=(-3, 8, 0), belly=(-5, 2, 0), chest=(-10, 6, 0), look=(-12, 0, 0))
    if name == "harald":
        # er schlägt den Hammer gegen den Schild
        near = S.but(hip=(0, 1.0, 0.2), chest=(4, 0, 0), look=(4, 0, 0), lh=(6.4, 7.6, -9.4), ledge=(0.1, 0, -1), rh=(-6.4, 3.4, -10.6), rup=(0.50, -0.70, -0.52), redge=(0.75, 0.0, 0.66), relb=(-0.9, 0.2, 0.3))
        c = Clip("droht", S, True)
        c.to(7, near.but(rh=(-9.4, 2.4, -9.4), rup=(-0.10, -0.86, -0.50)))
        for _ in range(2):
            c.to(3, near, "strike").mark("clang", c.t - 0.6).to(5, near.but(rh=(-9.4, 2.4, -9.4), rup=(-0.10, -0.86, -0.50)), "out")
        c.to(3, near, "strike").mark("clang", c.t - 0.6).to(10, S)
        out.append(c)
        c = Clip("droht2", T)
        c.to(8, T.but(**proud, rh=(-9.6, -2.0, -2.0), rup=(-0.30, -0.94, 0.10), redge=(0.2, 0, -1), lhold=0.0, lh=(9.8, 3.6, -3.4), lup=(0, -0.6, -0.8), relb=(-0.7, 0.0, 0.5), lelb=(0.7, 0.3, 0.4)))
        c.shake(10, 0.5).hold(6).to(9, T)
        out.append(c)
        c = Clip("waffenspiel", S, True)
        c.to(12, S.but(hip=(0.4, 0.6, 0.2), look=(18, 14, 0), rh=(-8.4, 13.6, -5.0), rup=(-0.06, 0.985, -0.12), redge=(0, -0.12, -0.99))).hold(26).to(12, S)
        out.append(c)
        c = Clip("siegt", T)
        c.to(12, T.but(**proud, rh=(-7.4, -8.6, -1.6), rup=(-0.12, -0.99, 0.0), redge=(0.3, 0, -0.95), lhold=0.0, lh=(9.4, 9.0, -1.0), lup=(0, 0, -1), relb=(-0.8, -0.2, 0.3), lelb=(0.6, 0.2, 0.7), fr=(-3.6, 1.6, 24, 0, 0), fl=(3.4, -1.6, 14, 0, 0)))
        c.hold(24).to(14, T)
        out.append(c)
    elif name == "morwen":
        c = Clip("droht", S)
        c.to(9, S.but(hip=(0, 0.4, 0.2), hipr=(0, 24, 0), chest=(-3, 14, 0), look=(4, -4, 0), rh=(-8.8, 3.4, -3.0), rup=(-0.40, -0.90, 0.16), redge=(0.5, 0, -0.86), lhold=0.0, lh=(6.6, 0.6, -10.8), lup=(0, 0, -1), lelb=(0.7, 0.5, 0.2)))
        c.hold(4).to(6, c._here().but(lh=(4.8, 1.4, -8.0), look=(8, 6, 6))).hold(6).to(9, S)
        out.append(c)
        c = Clip("droht2", T)
        c.to(7, T.but(hip=(0, 2.4, 0.4), hipr=(12, 20, 0), belly=(6, 0, 0), chest=(10, 0, 0), look=(-6, 0, 8), rh=(-10.0, 7.0, -1.0), rup=(-0.92, -0.20, 0.34), redge=(-0.3, 0.2, -0.93), lhold=0.0, lh=(9.8, 8.4, -4.0), lup=(0.3, 0, -0.95), lelb=(0.7, 0.3, 0.5)))
        c.hold(12, c._here().but(look=(-8, 0, -8))).to(8, T)
        out.append(c)
        c = Clip("waffenspiel", S)
        spin = S.but(hip=(0, 0.6, 0.0), rh=(-7.0, 3.4, -9.6), rup=(-0.20, -0.96, -0.16), redge=(0.98, -0.2, 0.0), lhold=0.0, lh=(7.8, 9.8, -1.6), lup=(0, 0, -1), look=(6, 6, 0))
        c.to(9, spin).swing(16, -720, axis=(0.05, 0.05, 1), body=spin, center=spin.rh, ease="io").to(10, S)
        out.append(c)
        c = Clip("siegt", T)
        c.to(12, T.but(hip=(0, 0.0, 0.2), hipr=(0, 14, 0), belly=(0, 2, 0), chest=(-4, 8, 0), look=(10, 0, 6), rh=(-9.6, 3.0, -2.6), rup=(-0.16, -0.98, 0.0), redge=(0.5, 0, -0.86), lhold=0.0, lh=(5.2, 6.6, -7.6), lup=(0, 0, -1), lelb=(0.8, 0.5, 0.2),
                       fr=(-1.8, 1.4, 20, 0, 0), fl=(1.4, -1.4, 6, 0, 0)))
        c.hold(24).to(14, T)
        out.append(c)
    elif name == "kasimir":
        flat = S.but(**proud, rh=(-6.8, 3.6, -8.4), rup=(-0.98, -0.12, 0.0), redge=(0, 0, -1), lhold=0.0, lh=(9.8, 5.0, -4.0), lup=(0.3, -0.3, -0.9), relb=(-0.8, 0.3, 0.3), lelb=(0.7, 0.4, 0.3))
        c = Clip("droht", S)
        c.to(7, flat).swing(12, 900, axis=(0.05, 0.05, 1), body=flat, center=flat.rh, ease="io").to(4, S.but(hip=(0, 1.4, -1.0), chest=(6, -8, 0), look=(2, 0, 0), rh=(-3.8, 3.0, -11.0), rup=(-0.02, -0.12, -0.99), redge=(0, 0.99, -0.12), lhold=0.0,
                                                                                                         lh=(9.0, 7.0, 1.0), lup=(0.2, 0, -1)), "strike").hold(7).to(9, S)
        out.append(c)
        c = Clip("droht2", T)
        x = T.but(hip=(0, 0.8, 0.0), hipr=(0, 0, 0), chest=(-4, 0, 0), look=(-4, 0, 0), rh=(-5.6, 2.6, -9.4), rup=(0.30, -0.92, -0.20), redge=(0.9, 0.2, 0.2), lh=(5.6, 2.6, -9.4), lup=(-0.30, -0.92, -0.20), ledge=(-0.9, 0.2, 0.2))
        w = x.but(rh=(-9.4, 2.0, -7.6), rup=(-0.35, -0.90, -0.10), lh=(9.4, 2.0, -7.6), lup=(0.35, -0.90, -0.10))
        c.to(6, w).to(3, x, "strike").mark("clang", c.t - 0.5).to(5, w, "out").to(3, x, "strike").mark("clang", c.t - 0.5).to(9, T)
        out.append(c)
        c = Clip("waffenspiel", S)
        c.to(7, flat.but(look=(4, 0, 0))).swing(14, 720, axis=(0.05, 0.05, 1), body=flat.but(look=(4, 8, 0)), center=flat.rh, ease="io").swing(8, -360, axis=(0, 1, 0), body=flat, center=flat.rh, ease="io").to(10, S)
        out.append(c)
        c = Clip("siegt", T)
        c.to(12, T.but(**proud, rh=(-10.4, -7.0, -1.0), rup=(-0.40, -0.92, 0.0), redge=(0, 0, -1), lh=(10.4, -7.0, -1.0), lup=(0.40, -0.92, 0.0), ledge=(0, 0, -1), relb=(-0.7, -0.1, 0.4), lelb=(0.7, -0.1, 0.4), fr=(-2.8, 1.0, 22, 0, 0), fl=(2.8, -1.0, 22, 0, 0)))
        c.hold(24).to(14, T)
        out.append(c)
    else:
        c = Clip("droht", S)                                                                       # der Gruß des Fechters
        c.to(8, S.but(hip=(0, 0.0, 0.2), hipr=(0, 10, 0), belly=(-1, 0, 0), chest=(-3, 2, 0), look=(4, 0, 0), rh=(-2.6, 2.0, -7.8), rup=(-0.02, -0.99, 0.10), redge=(0, -0.1, -0.99), lh=(8.8, 9.6, -2.0), lup=(0.36, 0.60, -0.70), ledge=(0, -0.7, -0.6),
                      fr=(-1.4, 1.6, 40, 0, 0), fl=(1.0, -1.4, 6, 0, 0))).hold(7)
        c.to(6, S.but(hip=(0, 0.2, 0.0), hipr=(0, 16, 0), chest=(-1, 6, 0), look=(2, 0, 0), rh=(-11.4, 9.6, -5.6), rup=(-0.52, 0.52, -0.68), redge=(-0.5, -0.6, -0.6), lh=(8.8, 9.6, -2.0), lup=(0.36, 0.60, -0.70), ledge=(0, -0.7, -0.6)), "strike").hold(5).to(9, S)
        out.append(c)
        c = Clip("droht2", T)
        x = T.but(hip=(0, 1.2, 0.2), hipr=(2, 14, 0), chest=(2, 4, 0), look=(2, 0, 0), rh=(-4.6, 3.8, -9.0), rup=(0.42, -0.88, -0.20), redge=(0.9, 0.3, 0.1), lh=(5.0, 4.4, -9.4), lup=(-0.42, -0.88, -0.20), ledge=(-0.9, 0.3, 0.1))
        c.to(6, x).to(7, x.but(rh=(-9.6, 5.2, -6.0), rup=(-0.40, -0.76, -0.50), lh=(9.6, 5.8, -6.4), lup=(0.40, -0.76, -0.50)), "io").mark("clang", 7).hold(5).to(8, T)
        out.append(c)
        c = Clip("waffenspiel", S)
        p = S.but(hip=(0, 0.4, 0.2), rh=(-9.0, 5.0, -6.6), rup=(-0.30, -0.94, -0.10), redge=(0.9, -0.3, 0), look=(6, -8, 0))
        c.to(7, p).swing(14, -720, axis=(0.05, 0.05, 1), body=p, center=p.rh, ease="io").to(10, S)
        out.append(c)
        c = Clip("siegt", T)
        c.to(12, T.but(hip=(0, -0.2, 0.2), hipr=(0, 10, 0), belly=(-2, 0, 0), chest=(-5, 4, 0), look=(-4, 0, 0), rh=(-7.6, -7.6, -2.6), rup=(-0.06, -0.99, 0.0), redge=(0, 0, -1), lh=(8.8, 10.2, -2.4), lup=(0.34, 0.66, -0.66), ledge=(0, -0.7, -0.7),
                       relb=(-0.8, -0.2, 0.3), fr=(-1.4, 1.4, 40, 0, 0), fl=(1.0, -1.2, 6, 0, 0)))
        c.hold(24).to(14, T)
        out.append(c)
    return out
