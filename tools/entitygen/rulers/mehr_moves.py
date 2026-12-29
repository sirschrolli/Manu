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
    from .harald_moves import B2, B3, BACK, D2, DOWN, F2, F3, HEW, HIGH, LOW2, MOW2, OUT2, REAP2, SLAM, SLASH2, SMASH2, THRU, U2, back2, over2, round2
    out = []
    coil = S.but(hip=(0.4, 2.6, 1.8), hipr=(6, -8, 0), belly=(4, -6, 0), chest=(6, -16, 0), look=(5, 0, 0), lh=(5.8, 8.2, -5.0), ledge=(0.05, 0, -1), rh=(-10.6, 7.4, 1.0), rup=(-0.36, -0.85, 0.38))
    bash = S.but(hip=(0, 2.4, -2.2), hipr=(12, 26, 0), belly=(5, 10, 0), chest=(8, 26, 0), look=(4, 0, 0), lh=(2.2, 5.6, -14.2), ledge=(-0.05, 0.05, -1), lup=(0, -1, -0.06),
                 rh=(-10.4, 5.4, 4.0), rup=(-0.44, -0.72, 0.54), redge=(0, -0.7, -0.7), fr=(-3.4, 5.4, 26, 26, 0), fl=(3.0, -5.6, 4, 0, 0))

    # ---- der Stampfer: das Bein hoch, der Boden springt
    c = Clip("stampfer", S, True, lift=5.0)
    c.to(9, S.but(hip=(-0.9, 0.0, 0.9), hipr=(-7, 10, -5), belly=(-4, 2, 0), chest=(-7, 6, 0), look=(8, 0, 0), lh=(10.8, 7.4, -5.4), ledge=(0.80, 0, -0.60), rh=(-11.4, 5.4, -2.0),
                  rup=(-0.44, -0.88, 0.14), fl=(2.8, -4.8, 4, -12, 7.0)), step=(0.1, 0.9))
    c.hold(2)
    c.to(3.5, S.but(hip=(0.5, 3.8, -1.6), hipr=(13, 4, 3), belly=(6, 0, 0), chest=(9, 2, 0), look=(12, 0, 0), lh=(11.2, 9.8, -7.0), ledge=(0.80, 0, -0.60), rh=(-11.6, 8.6, -4.4), rup=(-0.40, -0.90, -0.10),
                    fl=(3.0, -5.8, 6, 0, 0), fr=(-3.6, 3.6, 26, 12, 0)), "in").mark("hit", c.t - 0.3)
    c.shake(6, 2.0).hold(4).to(10, S, step=(0.2, 1.0))
    out.append(c)
    # ---- der Hakenzug: der Rabenschnabel greift über den Schild, dann kommt der eigene
    c = Clip("hakenzug", S, True)
    c.to(8, HIGH.but(hip=(-0.4, 0.8, 1.4), hipr=(-2, 26, 0), belly=(-2, 8, 0), chest=(-4, 18, 0), look=(2, -2, 0), rh=(-10.0, -5.6, 0.6), rup=(-0.34, -0.76, 0.55), redge=(0, -0.6, -0.8)))
    c.through(5, [(0.5, dict(rh=(-8.6, -6.4, -8.4), rup=(-0.10, -0.94, -0.32), redge=(0, -0.32, 0.95))), (1.0, dict(rh=(-7.4, 1.6, -13.2), rup=(0.10, -0.58, -0.81), redge=(0, -0.81, 0.58)))],
              S.but(hip=(0.2, 2.0, -2.6), hipr=(12, -10, 0), belly=(5, -4, 0), chest=(8, -14, 0), look=(4, 0, 0), lh=(10.8, 9.6, -3.4), ledge=(0.88, 0, -0.47), relb=(-0.8, 0.0, 0.4), fl=(3.0, -6.0, 6, 0, 0), fr=(-3.4, 4.4, 24, 24, 0)), go=6).mark("hook", c.t - 0.8)
    c.hold(1.5)
    c.to(6, coil.but(hip=(-0.2, 2.4, 2.4), hipr=(-2, 20, 0), chest=(-3, 14, 0), rh=(-11.0, 6.2, -4.0), rup=(-0.10, -0.62, -0.78), redge=(0, -0.78, 0.62), lh=(6.6, 8.2, -7.0), fr=(-3.8, 5.4, 32, 0, 0), fl=(3.0, -2.0, 6, 0, 0)),
         "strike", go=-4).mark("pull", c.t - 3)
    c.to(4, bash, "strike", go=14, step=(0.0, 0.9)).mark("hit", c.t - 0.6)
    c.shake(4, 1.0).to(10, S, go=2, step=(0.1, 1.0))
    out.append(c)
    # ---- die Schildkante: von unten ans Kinn, der Hammer hinterher
    c = Clip("schildkante", S, True)
    c.to(6, S.but(hip=(0.6, 3.6, 0.8), hipr=(12, -16, 0), belly=(6, -6, 0), chest=(9, -20, 0), look=(4, 4, 0), lh=(8.4, 13.0, -7.0), lup=(0.0, -0.86, 0.5), ledge=(0.2, -0.5, -0.86), rh=(-10.8, 4.0, 2.0),
                  rup=(-0.5, -0.76, 0.42), redge=(-0.4, -0.2, -0.9)))
    c.to(4, S.but(hip=(0, 0.2, -1.6), hipr=(-4, 14, 0), belly=(-5, 6, 0), chest=(-8, 14, 0), look=(0, 0, 0), lh=(4.0, 0.6, -13.4), lup=(0.0, -0.62, -0.78), ledge=(0, 0.78, -0.62), rh=(-9.0, -5.4, 1.4),
                  rup=(-0.30, -0.70, 0.64), redge=(-0.2, -0.7, -0.68), fl=(3.0, -4.8, 4, 0, 0), fr=(-3.4, 4.6, 26, 22, 0)), "strike", go=9).mark("hit", c.t - 1.2)
    c.through(6, DOWN, SLAM.but(hip=(0.4, 4.0, -2.0)), go=6).mark("hit", c.t - 0.3)
    c.shake(4, 1.0).hold(2).to(12, S, step=(0.2, 1.0))
    out.append(c)
    # ---- der Rundschlag: einmal ganz herum, der Hammer am langen Arm
    c = Clip("rundschlag", S, True)
    c.to(9, BACK).hold(1.5)
    c.spin(12, 1.0, S.but(hip=(0, 1.4, 0), hipr=(4, 4, 0), chest=(4, 6, 0), look=(4, 0, 0), rh=(-13.6, 5.4, -4.4), rup=(-0.74, -0.52, -0.42), redge=(0.4, 0.2, -0.90), relb=(-0.4, 0.4, 0.6),
                          lh=(7.4, 8.8, -6.0), ledge=(0.5, 0, -0.86), fr=(-3.4, 1.4, 14, 0, 0), fl=(3.4, -1.4, 14, 0, 0)), ease="io", go=8, dance=1.6)
    for k in (7.5, 5.0, 2.5):
        c.mark("hit", c.t - k)
    c.to(5, S.but(hip=(0.8, 2.2, -0.4), hipr=(8, -4, 0), chest=(8, -4, 0), rh=(-9.6, 6.6, -9.0), rup=(-0.30, -0.66, -0.69), redge=(0.80, 0.2, -0.55), lh=(9.6, 9.6, -4.6), ledge=(0.7, 0, -0.7)), "out").to(11, S)
    out.append(c)
    # ---- der Kopfstoß: ganz nah, ganz schnell
    c = Clip("kopfstoss", S, True)
    c.to(4, S.but(hip=(0, 0.6, 1.6), hipr=(-6, 10, 0), belly=(-7, 2, 0), chest=(-12, 4, 0), look=(-22, 0, 0), lh=(10.8, 8.0, -5.2), ledge=(0.85, 0, -0.52), rh=(-11.4, 6.2, -1.4), rup=(-0.42, -0.90, 0.1)), "out")
    c.to(3, S.but(hip=(0, 1.8, -2.8), hipr=(16, 0, 0), belly=(10, 0, 0), chest=(16, 0, 0), look=(52, 0, 0), lh=(12.0, 8.6, -4.8), ledge=(0.90, 0, -0.42), rh=(-12.0, 8.0, -2.4), rup=(-0.46, -0.88, 0.1),
                  fl=(3.0, -4.6, 6, 0, 0)), "strike", go=6).mark("hit", c.t - 0.6)
    c.hold(2).to(9, S, step=(0.1, 1.0))
    out.append(c)
    # ---- das Schildbeben: der Turmschild kracht mit der Kante in den Boden
    c = Clip("schildbeben", S, True)
    c.to(10, S.but(hip=(0, -0.2, 1.0), hipr=(-6, 0, 0), belly=(-7, 0, 0), chest=(-11, -4, 0), look=(-2, 0, 0), lh=(3.4, -3.2, -10.6), ledge=(0, 0.02, -1), rh=(-11.4, 6.4, 0.6), rup=(-0.46, -0.86, 0.24)), "io2")
    c.hold(2)
    c.to(4, S.but(hip=(0, 5.0, -1.8), hipr=(16, 0, 0), belly=(8, 0, 0), chest=(11, -4, 0), look=(8, 0, 0), lh=(3.0, 15.4, -14.2), ledge=(0, 0, -1), rh=(-12.0, 9.0, -1.0), rup=(-0.48, -0.86, 0.16),
                  fr=(-3.6, 4.8, 24, 28, 0), fl=(3.4, -4.4, 8, 0, 0)), "in", go=4).mark("hit", c.t - 0.3)
    c.shake(6, 1.8).hold(5).to(12, S, step=(0.2, 1.0))
    out.append(c)

    # =============================================================== zweite Phase
    # ---- das Pendel: herab nach links, herab nach rechts, herab in den Boden
    c = Clip("pendel", T)
    c.to(8, U2)
    c.through(7, SLASH2, F2, go=9).mark("hit", c.t - 3.4)
    c.through(5, [(0.5, dict(rh=(11.6, 3.2, -6.6), rup=(0.84, -0.46, -0.28), redge=(0.30, -0.10, 0.94))), (1.0, dict(rh=B3.rh, rup=B3.rup, redge=B3.redge))], B3.but(fr=(-3.6, -0.6, 14, 0, 0), fl=(3.4, 2.6, 20, 10, 0)), ease="io", go=5)
    c.through(7, REAP2, F3, go=9).mark("hit", c.t - 3.7)
    round2(c, 6, go=4)
    c.through(6, SMASH2, D2, go=8, step=(0.1, 0.75)).mark("hit", c.t - 0.3)
    c.shake(6, 1.8).hold(4)
    back2(c, 12, step=(0.2, 1.0))
    out.append(c)
    # ---- der Hammerstoß: mit der Spitze voran, kurz und hart
    c = Clip("hammerstoss", T)
    c.to(6, T.but(hip=(-0.4, 2.2, 2.2), hipr=(0, -6, 0), belly=(0, -8, 0), chest=(-2, -22, 0), look=(3, 0, 0), rh=(5.2, 5.8, -6.0), rup=(-0.26, -0.18, -0.95), redge=(0, 0.98, -0.18),
                  relb=(-0.7, 0.1, 0.7), lelb=(0.6, 0.6, 0.2), fr=(-3.8, 4.6, 36, 0, 0), fl=(3.0, -2.0, 4, 8, 0)))
    c.to(4, OUT2.but(hip=(0, 2.8, -3.0), hipr=(12, -26, 0), rh=(7.2, 4.6, -13.6), fr=(-3.6, 6.2, 22, 34, 0), fl=(3.2, -6.8, 4, 0, 0)), "strike", go=12, step=(0.0, 0.9)).mark("hit", c.t - 0.9)
    back2(c.hold(2), 10, step=(0.1, 1.0))
    out.append(c)
    # ---- das Fallbeil: er wartet, bis man zu früh ausweicht
    c = Clip("fallbeil", T)
    c.to(9, U2, "io2").hold(11, U2.but(rh=(-8.2, -10.2, 1.6), hip=(0, -0.6, 2.4), chest=(-15, 14, 0)))
    c.through(5, SMASH2, D2.but(hip=(0, 6.0, -2.6)), go=12, step=(0.0, 0.7)).mark("hit", c.t - 0.2)
    c.shake(9, 2.6).hold(8)
    back2(c, 14, step=(0.2, 1.0))
    out.append(c)
    # ---- der Drehschritt: er weicht zurück, dreht sich einmal herum und schlägt aus der Drehung
    c = Clip("drehschritt", T)
    c.mark("dash").spin(9, -1.0, B2.but(hip=(0, 2.0, 0.6)), ease="io", go=-22, dance=1.8)
    c.through(6.5, MOW2, F2, go=26).mark("hit", c.t - 2.4)
    back2(c.hold(1), 12, step=(0.2, 1.0))
    out.append(c)
    # ---- die Bebenkette: drei Schläge, jeder einen Schritt weiter
    c = Clip("bebenkette", T)
    c.to(9, U2)
    for i in range(3):
        a, b = ((-3.8, 4.4, 20, 26, 0), (3.6, -6.4, 8, 0, 0)) if i % 2 == 0 else ((-3.6, -6.2, 12, 0, 0), (3.8, 4.4, 20, 26, 0))
        c.through(5, SMASH2, D2.but(hip=(0, 4.4, -2.0), fr=a, fl=b), go=10, step=(0.0, 0.75)).mark("hit", c.t - 0.2)
        c.shake(3, 1.4)
        if i < 2:
            c.through(6, [(0.5, dict(rh=(-0.6, -5.6, -13.0), rup=(-0.16, -0.86, -0.48), redge=(0, 0.48, -0.86))), (1.0, dict(rh=U2.rh, rup=U2.rup, redge=U2.redge))], U2.but(fr=(a[0], a[1] + 2.0, a[2], 0, 0), fl=(b[0], b[1] + 3.0, b[2], 0, 0)), ease="io", go=4)
    back2(c.hold(6), 13, step=(0.2, 1.0))
    out.append(c)
    # ---- das Geröll: ein flacher Schlag durch den Boden, die Brocken fliegen dem Gegner entgegen
    c = Clip("geroell", T)
    c.to(9, LOW2).hold(2)
    c.through(6, [(0.5, dict(rh=(-7.0, 12.2, -12.0), rup=(-0.84, 0.26, -0.48), redge=(0.48, 0, -0.87))), (0.77, dict(rh=(5.0, 11.6, -13.0), rup=(-0.21, 0.22, -0.95), redge=(0.97, 0, -0.21))),
                  (1.0, dict(rh=(12.0, 8.0, -8.4), rup=(0.46, -0.05, -0.89), redge=(0.87, 0, 0.46)))], F2.but(hip=(0.8, 4.0, -1.4), hipr=(14, -32, 0), chest=(9, -26, 0)), go=6).mark("hit", c.t - 2.6).mark("throw", c.t - 2.2)
    back2(c, 13, step=(0.2, 1.0))
    out.append(c)
    return out


# =============================================================================================
# Herzogin Morwen
# =============================================================================================

def morwen(S: Rig, T: Rig) -> list[Clip]:
    from .morwen_moves import CHOP, EXT, HI, L0, L1, LO, LOW, MOW, OUT, PULL, R0, R1, REAP, SLASH, _back, _over
    out = []

    def pose(R):
        return dict(rh=R.rh, rup=R.rup, redge=R.redge, lgrip=R.lgrip)
    low = S.but(hip=(-0.4, 6.0, 0.8), hipr=(14, 34, 0), belly=(6, 12, 0), chest=(8, 22, 0), look=(-2, -4, 0), rh=(-10.6, 12.6, 0.4), rup=(-0.50, 0.16, 0.85), redge=(-0.85, 0, -0.50), lgrip=-7.4,
                relb=(-0.6, 0.0, 0.8), lelb=(0.5, 0.7, -0.2), fr=(-3.0, 4.8, 36, 32, 0), fl=(2.4, -4.0, 8, 0, 0))

    # ---- der Stielstoß: mit dem eisernen Ende, aus dem Stand
    c = Clip("stielstoss", S)
    c.to(6, S.but(hip=(-0.4, 1.0, 1.8), hipr=(-3, 30, 0), belly=(-2, 10, 0), chest=(-4, 22, 0), look=(3, -4, 0), rh=(-8.0, 5.6, 2.4), rup=(-0.25, -0.14, 0.96), redge=(-0.96, 0, -0.25), lgrip=-7.0,
                  relb=(-0.6, -0.1, 0.8), lelb=(0.7, 0.6, 0.0)))
    c.to(3.5, S.but(hip=(0, 1.8, -2.2), hipr=(10, 4, 0), belly=(4, 2, 0), chest=(6, 4, 0), look=(3, 0, 0), rh=(-8.6, 5.6, -5.4), rup=(-0.34, -0.12, 0.93), redge=(-0.93, 0, -0.34), lgrip=-6.4,
                    relb=(-0.9, 0.0, 0.4), lelb=(0.8, 0.4, 0.4), fr=(-2.4, 4.8, 26, 28, 0), fl=(1.8, -5.2, 4, 0, 0)), "strike", go=9, step=(0.0, 0.9)).mark("hit", c.t - 0.8)
    c.hold(1.5).to(9, S, step=(0.1, 1.0))
    out.append(c)
    # ---- das Stabrad: die Sense kreist vor ihr, daraus der Schnitt
    hub = S.but(hip=(0, 1.0, 0.0), hipr=(3, 6, 0), chest=(2, 6, 0), look=(3, 0, 0), rh=(-2.6, -1.6, -12.4), rup=(-0.98, -0.12, -0.12), redge=(0.12, -0.98, 0.0), lhold=0.0, lh=(9.0, 7.0, 1.2), lup=(0.2, 0, -1),
                lelb=(0.6, 0.2, 0.7), relb=(-0.9, 0.3, 0.2))
    c = Clip("stabrad", S)
    c.to(7, hub)
    t0 = c.t
    c.swing(18, 1080, axis=(0.0, 0.0, 1), body=hub.but(fr=(-2.0, 0.4, 16, 0, 0), fl=(1.8, -3.8, 4, 0, 0)), center=hub.rh, ease="lin", go=14)
    for k in range(3):
        c.mark("hit", t0 + 3.5 + k * 6)
    c.to(5, R0.but(fr=(-2.4, 2.8, 34, 0, 0)), "io")
    c.through(6, MOW, R1, go=6).mark("hit", c.t - 2.4)
    _back(c, 11, S, step=(0.3, 1.0))
    out.append(c)
    # ---- die tiefe Mahd: knöchelhoch, man muss springen
    c = Clip("tiefmaht", S)
    c.to(8, low).hold(1.5)
    c.through(7, LOW, low.but(hipr=(16, -34, 0), belly=(6, -16, 0), chest=(9, -28, 0), look=(0, 2, 0), hip=(0.6, 5.8, -0.8), fr=(-2.4, 3.8, 10, 40, 0), relb=(-0.4, 0.5, 0.4), lelb=(0.9, 0.3, 0.3)), go=5).mark("hit", c.t - 2.8)
    _back(c, 12, S, step=(0.2, 1.0))
    out.append(c)
    # ---- der Aufzug: von rechts unten herauf, es hebt den Gegner von den Füßen
    c = Clip("aufzug", S)
    c.to(8, low)
    c.through(7, [(0.5, dict(rh=(-6.0, 6.6, -11.4), rup=(-0.80, 0.10, -0.59), redge=(0.35, -0.72, -0.60), lgrip=-7.6)), (1.0, dict(rh=(4.4, -2.4, -11.4), rup=(0.26, -0.80, -0.54), redge=(0.72, -0.20, 0.66), lgrip=-7.0))],
              S.but(hip=(0.4, -0.4, -0.6), hipr=(-4, -20, 0), belly=(-5, -10, 0), chest=(-8, -20, 0), look=(-4, 0, 0), relb=(-0.7, 0.0, 0.2), lelb=(0.8, 0.2, 0.2), fr=(-1.8, 2.8, 10, 34, 0), fl=(2.0, -4.0, 8, 0, 0)), go=6).mark("hit", c.t - 3.2)
    c.hold(2).to(11, S, step=(0.2, 1.0))
    out.append(c)
    # ---- der Kreisschritt: in einer Drehung an ihm vorbei, und im Rücken der Schnitt
    c = Clip("kreisschritt", S)
    c.to(3, EXT.but(hip=(0, 2.0, 0))).mark("dash").spin(8, 1.0, EXT.but(hip=(0, 1.6, 0)), ease="io", dance=1.6, air=1.6)
    c.to(2.5, R0, "io").through(5.5, MOW, R1, go=5).mark("hit", c.t - 2.2)
    _back(c, 10, S)
    out.append(c)
    # ---- der Nackenhieb: die Klinge greift über den Schild von hinten zu
    c = Clip("nackenhieb", S)
    c.to(8, HI.but(rh=(-7.0, -7.6, -0.4)))
    c.through(5, [(0.5, dict(rh=(-1.6, -7.0, -11.0), rup=(-0.12, -0.92, -0.36), redge=(0, 0.36, -0.92))), (1.0, dict(rh=(6.6, 0.6, -11.4), rup=(-0.30, -0.28, -0.91), redge=(0, 0.95, -0.29), lgrip=-7.6))],
              OUT.but(hip=(0.2, 1.4, -2.2), hipr=(12, -22, 0), belly=(6, -14, 0), chest=(8, -26, 0), look=(4, 0, 0), relb=(-0.9, 0.0, 0.3), lelb=(0.9, 0.2, 0.3), fr=(-2.2, 4.4, 20, 26, 0), fl=(1.8, -5.6, 4, 0, 0)), go=8).mark("hook", c.t - 1.0)
    c.to(5, PULL.but(rh=(4.8, 5.6, -5.4), rup=(-0.26, -0.34, -0.90), redge=(0, 0.94, -0.34)), "strike", go=-3).mark("pull", c.t - 2.6)
    _back(c.hold(1.5), 9, S, step=(0.2, 1.0))
    out.append(c)

    # =============================================================== zweite Phase
    # ---- das Todesrad: über rechts, über links, dann von oben in den Boden – jeder Hieb einen Schritt weiter
    c = Clip("todesrad", T)
    c.to(7, HI)
    c.through(6, SLASH, R1.but(hip=(0.6, 2.6, -1.2), fr=(-2.0, 3.6, 14, 28, 0), fl=(2.2, -4.8, 8, 0, 0)), go=10).mark("hit", c.t - 2.9)
    c.through(4.5, [(0.5, dict(rh=(10.2, 3.8, -6.0), rup=(0.84, -0.46, -0.28), redge=(0.30, -0.10, 0.94), lgrip=-8.4)), (1.0, pose(L0))], L0.but(fr=(-1.8, -0.8, 10, 0, 0)), ease="io", go=4)
    c.through(6, REAP, L1.but(hip=(-0.6, 2.6, -1.0), fr=(-2.4, -5.0, 14, 0, 0), fl=(2.2, 3.4, 14, 26, 0)), go=10).mark("hit", c.t - 3.2)
    c.through(5, [(0.5, dict(rh=(-11.4, 1.0, -0.4), rup=(-0.74, -0.40, 0.54), redge=(0.20, -0.85, -0.45), lgrip=-6.8)), (1.0, pose(HI))], HI.but(fr=(-2.2, 1.0, 20, 0, 0), fl=(1.8, -1.6, 8, 0, 0)), ease="io", go=4)
    c.through(5.5, CHOP, LO, go=12, step=(0.1, 0.75)).mark("hit", c.t - 0.3)
    c.shake(5, 1.4).hold(4).to(11, T, step=(0.2, 1.0))
    out.append(c)
    # ---- der Sichelsprung
    c = Clip("sichelsprung", T)
    c.to(7, R0.but(hip=(0, 5.0, 0.6), hipr=(18, 24, 0), belly=(6, 8, 0), chest=(8, 16, 0), rh=(-9.8, 8.4, 1.2)))
    air = HI.but(hip=(0, -2.4, 0.4), hipr=(4, 14, 0), belly=(-6, 6, 0), chest=(-10, 12, 0), look=(12, 0, 0), rh=(-7.0, -10.6, 0.0), fr=(-2.2, 4.4, 10, 44, 3.4), fl=(1.8, -1.4, 6, 28, 5.8))
    c.mark("jump").through(6, [(0.5, dict(rh=(-11.2, -1.4, 0.4), rup=(-0.66, -0.36, 0.66), redge=(0.10, -0.90, -0.42), lgrip=-6.8)), (1.0, pose(air))], air, ease="out", step=(0.0, 1.0)).hold(3)
    c.through(5, CHOP, LO.but(hip=(0, 5.0, -1.6)), step=(0.0, 0.8)).mark("hit", c.t - 0.1)
    c.shake(6, 1.4).hold(4).to(12, T, step=(0.2, 1.0))
    out.append(c)
    # ---- die Krallen: über Kreuz, zweimal schnell
    c = Clip("krallen", T)
    c.to(5, HI.but(hip=(0, 1.4, 0.8)))
    c.through(5.5, SLASH, R1.but(hip=(0.6, 2.4, -1.2)), go=8).mark("hit", c.t - 2.7)
    c.through(4, [(0.5, dict(rh=(10.2, 3.8, -6.0), rup=(0.84, -0.46, -0.28), redge=(0.30, -0.10, 0.94), lgrip=-8.4)), (1.0, pose(L0))], L0.but(fr=(-2.0, 0.6, 12, 0, 0)), ease="io", go=2)
    c.through(5.5, REAP, L1.but(hip=(-0.6, 2.4, -1.0)), go=8).mark("hit", c.t - 2.9)
    c.to(9, T, step=(0.2, 1.0))
    out.append(c)
    # ---- der Rabenzug: zweimal quer durch den Gegner
    c = Clip("rabenzug", T)
    c.to(6, R0.but(hip=(0, 3.2, 0.8), hipr=(10, 34, 0), look=(0, 0, 0), rh=(-9.8, 6.0, 2.4)))
    c.mark("dash").through(6, MOW, R1.but(hip=(0, 2.8, -1.4), hipr=(12, -30, 0), look=(4, 0, 0), fr=(-2.0, 5.0, 20, 40, 0), fl=(1.8, -5.4, 4, 0, 0)), go=74).mark("hit", c.t - 2.6)
    _over(c, 8, L0.but(hip=(0.4, 3.0, 0.4), hipr=(8, -34, 0)))
    c.mark("dash").through(6, REAP, L1.but(hip=(0, 2.8, -1.4), hipr=(12, 28, 0), fr=(-2.0, -5.2, 14, 0, 0), fl=(2.0, 5.0, 14, 40, 0)), go=74).mark("hit", c.t - 3.1)
    c.to(10, T)
    out.append(c)
    # ---- das Aufspießen: die Spitze voran, hochgerissen, über die Schulter geworfen
    c = Clip("aufspiessen", T)
    back = S.but(hip=(-0.4, 3.0, 2.2), hipr=(6, -10, 0), belly=(3, -12, 0), chest=(4, -28, 0), look=(4, 0, 0), rh=(5.4, 7.4, -4.8), rup=(-0.24, -0.08, -0.97), redge=(0.2, 0.97, -0.08), lgrip=-7.6, relb=(-0.6, 0.0, 0.8),
                 lelb=(0.6, 0.6, 0.1), fr=(-2.8, 4.8, 38, 0, 0), fl=(1.8, -2.0, 2, 8, 0))
    c.through(9, [(0.5, dict(rh=(0.6, 2.4, -11.4), rup=(-0.10, -0.74, -0.66), redge=(0.35, 0.60, -0.72), lgrip=-7.6)), (1.0, pose(back))], back, ease="io")
    c.to(4, S.but(hip=(0, 2.6, -3.2), hipr=(14, -24, 0), belly=(6, -14, 0), chest=(8, -28, 0), look=(4, 0, 0), rh=(6.8, 5.0, -13.0), rup=(-0.30, -0.18, -0.94), redge=(0.0, 0.98, -0.18), lgrip=-7.6, relb=(-0.8, 0.4, 0.3),
                  lelb=(0.8, 0.5, 0.4), fr=(-2.4, 6.2, 22, 34, 0), fl=(1.8, -6.8, 2, 0, 0)), "strike", go=12, step=(0.0, 0.9)).mark("hit", c.t - 0.8)
    c.hold(4)
    c.to(8, S.but(hip=(0, 0.6, 0.6), hipr=(-4, 8, 0), belly=(-6, 2, 0), chest=(-10, 4, 0), look=(-10, 0, 0), rh=(-4.4, -3.6, -10.0), rup=(-0.10, -0.95, -0.30), redge=(0, 0.30, -0.95), lgrip=-6.6, relb=(-1, -0.2, 0.0),
                  lelb=(1, -0.1, 0.0), fr=(-2.4, 3.2, 24, 0, 0), fl=(1.8, -3.4, 4, 14, 0)), "io2")
    c.to(5, HI.but(hip=(0, 1.0, 2.2), hipr=(-10, 20, 0), chest=(-14, 16, 0), look=(-20, 0, 0), rh=(-7.8, -7.6, 0.8), rup=(-0.24, -0.50, 0.83), redge=(0, -0.83, -0.50)), "strike").mark("throw", c.t - 2.6)
    c.hold(3).to(12, T, step=(0.2, 1.0))
    out.append(c)
    # ---- der Rückwirbel: drei Drehungen fort vom Gegner, jede ein Schnitt
    c = Clip("rueckwirbel", T)
    c.to(6, EXT.but(hip=(0, 2.0, 0)))
    t0 = c.t
    c.mark("dash", t0).spin(22, 3.0, EXT.but(hip=(0, 1.0, 0)), go=-62, dance=1.6)
    for k in range(3):
        c.mark("hit", t0 + 4 + k * 6.6)
    c.to(5, EXT.but(hip=(0.4, 3.0, -0.2), hipr=(8, 12, 0), rh=(-7.8, 6.4, -6.2), rup=(-0.90, -0.22, 0.30), redge=(-0.30, 0, -0.94)), "out").to(9, T)
    out.append(c)
    return out


# =============================================================================================
# Fürst Kasimir
# =============================================================================================

def kasimir(S: Rig, T: Rig) -> list[Clip]:
    from .kasimir_moves import CHOP, COIL, CROSS, CUT, FALL, FLAT, HI, HL, HUB, L1, LA, LUNGE, MOW, OVER, R0, R1, RA, SLASH, SLASH_L, _both, back, left_hand, pose, to_left
    out = []

    # ---- das Wirbeldach: schräg über ihm wie ein Dach, die vordere Kante schlägt auf den Gegner herab
    top = HUB.but(hip=(0, 0.4, 0.0), hipr=(0, 6, 0), belly=(-3, 2, 0), chest=(-6, 4, 0), look=(0, 0, 0), rh=(-2.6, -9.6, -10.0), rup=(-1, 0, 0), redge=(0, 0.6, -0.8), lh=(9.8, 6.6, -3.4), relb=(-0.8, -0.2, 0.3), lelb=(0.7, 0.3, 0.5))
    c = Clip("wirbeldach", S)
    c.to(7, top).swing(14, 900, axis=(0.0, 0.62, 0.78), body=top.but(fr=(-2.6, -0.4, 18, 0, 0), fl=(2.2, -4.0, 4, 0, 0)), center=top.rh, ease="lin", go=8)
    c.mark("hit", c.t - 10).mark("hit", c.t - 5)
    c.to(4, HI, "io")
    c.through(5, CHOP, S.but(hip=(0, 4.0, -2.0), hipr=(14, 10, 0), belly=(6, 4, 0), chest=(9, 6, 0), look=(10, 0, 0), relb=(-1, 0.1, 0.3), lelb=(0.8, 0.4, 0.3), fr=(-2.6, 4.4, 20, 30, 0), fl=(2.4, -6.4, 6, 0, 0)), go=10).mark("hit", c.t - 0.3)
    c.shake(4, 1.0).hold(2)
    c.through(12, [(0.45, dict(rh=(-8.6, 2.8, -12.4), rup=(-0.52, -0.62, -0.58), redge=(0.40, 0.45, -0.80))), (1.0, pose(S))], S, ease="io", step=(0.2, 1.0))
    out.append(c)
    # ---- das andere Ende: ein Stoß nach vorn, einer nach hinten
    c = Clip("gegenende", S)
    to_left(c, 5, COIL)
    c.to(3.5, LUNGE.but(hip=(0, 2.4, -2.4), rh=(6.8, 4.8, -12.0)), "strike", go=6).mark("hit", c.t - 0.9)
    c.to(4, COIL.but(hip=(0, 2.0, 2.0), hipr=(-6, -10, 0), belly=(-3, -10, 0), chest=(-5, -26, 0), look=(2, -40, 0), rh=(6.0, 6.2, -1.4), rup=(-0.16, -0.04, -0.98)), "strike").mark("hit", c.t - 1.0)
    back(c.hold(1.5), 9, step=(0.2, 1.0))
    out.append(c)
    # ---- der Klingensturm: rechts, links, rechts, links – immer mit dem anderen Ende
    c = Clip("wippe", S)
    c.to(5, HI)
    for i in range(4):
        r = i % 2 == 0
        a, b = ((-2.4, 2.8, 14, 24, 0), (2.4, -4.4, 8, 0, 0)) if r else ((-2.4, -4.4, 12, 0, 0), (2.4, 2.8, 14, 24, 0))
        c.through(4.6, SLASH if r else SLASH_L, (R1 if r else L1).but(fr=a, fl=b), go=8).mark("hit", c.t - 2.2)
        if i < 3:
            c.to(3, (HL if r else HI).but(fr=(a[0], a[1] + 1.5, a[2], 0, 0), fl=(b[0], b[1] + 1.5, b[2], 0, 0)), go=2)
    back(c, 10, left=False, step=(0.2, 1.0))
    out.append(c)
    # ---- der Drehstich: einmal herum, dann gestreckt
    c = Clip("drehstich", S)
    to_left(c, 4, COIL.but(hip=(0, 2.4, 0.6)))
    c.spin(9, 1.0, COIL.but(hip=(-0.2, 2.6, 1.0)), ease="io", go=10, dance=1.6, air=1.2)
    c.to(4, LUNGE, "strike", go=16, step=(0.0, 0.9)).mark("hit", c.t - 1.0)
    back(c.hold(3), 10, step=(0.1, 1.0))
    out.append(c)
    # ---- der Rückensprung: hoch und fort, im Flug ein Schnitt
    c = Clip("rueckensprung", S)
    c.to(4, R0.but(hip=(0, 4.0, 0.4), hipr=(12, 30, 0), rh=(-9.4, 6.6, 0.4)))
    c.through(6, MOW, R1.but(hip=(0, 3.4, 0.0), hipr=(8, -28, 0)), go=-3).mark("hit", c.t - 2.6).mark("dash", c.t - 1.0)
    c.to(9, R1.but(hip=(0, 0.0, 0.8), hipr=(-6, -28, 0), chest=(-4, -24, 0), fr=(-2.4, 1.6, 10, 30, 2.0), fl=(2.2, -2.6, 8, 30, 1.0)), "io", go=-44, air=8.0)
    c.to(4, R1.but(hip=(0, 4.4, -0.4), hipr=(12, -30, 0)), "out")
    back(c, 9)
    out.append(c)
    # ---- der Stabsprung: die Klinge in den Boden, beide Füße voran
    c = Clip("stabsprung", S)
    plant = S.but(hip=(0, 3.6, 0.6), hipr=(12, 16, 0), belly=(5, 6, 0), chest=(7, 12, 0), rh=(-9.8, 1.4, -8.6), rup=(0.10, 0.96, -0.26), redge=(0, -0.26, -0.96), lhold=0.0, lh=(9.6, 6.0, -7.0), lup=(0.2, 0, -1), lelb=(0.9, 0.0, 0.3), relb=(-0.9, 0.3, 0.3))
    c.through(7, [(0.5, dict(rh=(-7.6, 2.2, -11.6), rup=(-0.80, 0.42, -0.42), redge=(-0.2, -0.6, -0.76))), (1.0, pose(plant))], plant, ease="io", go=6)
    c.mark("jump").to(6, plant.but(hip=(0, -5.0, -3.4), hipr=(-52, 0, 0), belly=(10, 0, 0), chest=(22, 0, 0), look=(8, 0, 0), rh=(-9.8, 0.6, -6.0), rup=(0.10, 0.98, 0.14), redge=(0, 0.1, -0.99), lh=(10.6, 2.0, -5.0),
                                   fr=(-2.0, -13.0, 4, -40, 9.0), fl=(2.0, -13.4, 4, -40, 10.0)), "out", go=18, step=(0.0, 1.0)).mark("hit", c.t - 0.6)
    c.hold(2)
    c.to(6, S.but(hip=(0, 5.0, -0.6), hipr=(14, 10, 0), belly=(5, 2, 0), chest=(7, 4, 0), look=(4, 0, 0), rh=(-6.4, 7.0, -10.6), rup=(-0.90, -0.10, -0.40), redge=(-0.3, 0.2, -0.93)), go=14).to(10, S)
    out.append(c)

    # =============================================================== zweite Phase: zwei Klingen
    wide = T.but(hip=(0, 2.4, 0.8), hipr=(8, 0, 0), belly=(4, 0, 0), chest=(4, 0, 0), look=(4, 0, 0), rh=(-11.8, 5.6, -0.6), rup=(-0.80, -0.30, 0.52), redge=(-0.6, 0.2, -0.77), lh=(11.8, 5.6, -0.6), lup=(0.80, -0.30, 0.52),
                 ledge=(0.6, 0.2, -0.77), relb=(-0.5, 0.2, 0.8), lelb=(0.5, 0.2, 0.8))
    # ---- der Scherenlauf: im Lauf beide Klingen von außen über Kreuz
    shut = [(0.5, dict(rh=(-9.4, 4.0, -9.6), rup=(-0.72, -0.16, -0.67), redge=(0.68, 0, -0.73), lh=(9.4, 5.4, -9.0), lup=(0.72, -0.16, -0.67), ledge=(-0.68, 0, -0.73))),
            (1.0, dict(rh=(1.6, 4.2, -13.8), rup=(0.66, -0.10, -0.74), redge=(0.74, 0, 0.66), lh=(-1.0, 7.0, -11.6), lup=(-0.72, 0.0, -0.69), ledge=(-0.69, 0, 0.72)))]
    c = Clip("scherenlauf", T)
    c.to(6, wide)
    c.mark("dash").through(7, shut, T.but(hip=(0, 2.4, -2.0), hipr=(14, 0, 0), belly=(5, 0, 0), chest=(7, 0, 0), look=(2, 0, 0), relb=(-0.7, 0.4, 0.2), lelb=(0.7, 0.4, 0.2), fr=(-2.6, 5.0, 16, 36, 0), fl=(2.4, -6.0, 6, 0, 0)),
                          go=46).mark("hit", c.t - 2.6)
    c.hold(2).to(10, T, step=(0.1, 1.0))
    out.append(c)
    # ---- die Fontäne: beide von unten herauf
    c = Clip("fontaene", T)
    c.to(7, T.but(hip=(0, 5.0, 0.4), hipr=(16, 0, 0), belly=(7, 0, 0), chest=(9, 0, 0), look=(-4, 0, 0), rh=(-11.0, 12.0, -0.4), rup=(-0.62, 0.32, 0.72), redge=(-0.1, 0.80, -0.58), lh=(11.0, 12.0, -0.4), lup=(0.62, 0.32, 0.72),
                  ledge=(0.1, 0.80, -0.58), relb=(-0.6, 0.1, 0.8), lelb=(0.6, 0.1, 0.8)))
    c.through(6, _both([(0.46, dict(rh=(-9.4, 11.0, -9.6), rup=(-0.52, 0.42, -0.74), redge=(-0.05, -0.85, -0.52))), (1.0, dict(rh=(-7.0, -6.4, -8.6), rup=(-0.16, -0.94, -0.30), redge=(0, -0.30, 0.95)))]),
              T.but(hip=(0, -0.6, -0.8), hipr=(-6, 0, 0), belly=(-7, 0, 0), chest=(-12, 0, 0), look=(-8, 0, 0), relb=(-0.8, -0.2, 0.2), lelb=(0.8, -0.2, 0.2), fr=(-2.6, 3.4, 20, 20, 0), fl=(2.4, -3.6, 6, 0, 0)), go=8).mark("hit", c.t - 2.8)
    c.hold(3).to(11, T, step=(0.2, 1.0))
    out.append(c)
    # ---- das Trommelfeuer: acht Schläge, links, rechts, immer schneller
    c = Clip("trommelfeuer", T)
    c.to(6, RA.but(rh=(-10.4, -4.4, -0.4), rup=(-0.46, -0.68, 0.57)))
    for i in range(8):
        r = i % 2 == 0
        a, b = ((-2.4, 2.6, 14, 18, 0), (2.4, -3.6, 8, 0, 0)) if (i // 2) % 2 == 0 else ((-2.4, -3.6, 12, 0, 0), (2.4, 2.6, 14, 18, 0))
        body = (LA.but(lh=(10.4, -4.4, -0.4), lup=(0.46, -0.68, 0.57)) if r else RA.but(rh=(-10.4, -4.4, -0.4), rup=(-0.46, -0.68, 0.57)))
        body = body.but(fr=a, fl=b, hip=(0, 1.8, -0.4), hipr=(7, -14 if r else 14, 0), belly=(3, -5 if r else 5, 0), chest=(5, -12 if r else 12, 0))
        keys = [(0.5, dict(rh=(-7.4, -1.6, -11.2), rup=(-0.20, -0.72, -0.66), redge=(0.1, 0.66, -0.74))), (1.0, dict(rh=(-2.4, 6.4, -13.0), rup=(0.30, 0.10, -0.95), redge=(0.2, 0.96, 0.15)))]
        c.through(4.4 - 0.18 * i, keys if r else left_hand(keys), body, go=4, ease="io").mark("hit", c.t - 1.4)
    c.to(11, T, step=(0.2, 1.0))
    out.append(c)
    # ---- der Doppelstoß: beide Spitzen zugleich, kein Schild hält das
    c = Clip("doppelstoss", T)
    c.to(8, T.but(hip=(0, 2.6, 2.4), hipr=(0, 0, 0), belly=(-2, 0, 0), chest=(-5, 0, 0), look=(4, 0, 0), rh=(-9.8, 6.6, 0.6), rup=(0.16, -0.10, -0.98), redge=(0, 0.99, -0.10), lh=(9.8, 6.6, 0.6), lup=(-0.16, -0.10, -0.98),
                  ledge=(0, 0.99, -0.10), relb=(-0.7, 0.0, 0.7), lelb=(0.7, 0.0, 0.7), fr=(-2.8, 5.0, 34, 0, 0), fl=(2.4, -2.0, 4, 10, 0)))
    c.hold(1.5)
    c.to(4, T.but(hip=(0, 3.4, -3.8), hipr=(16, 0, 0), belly=(6, 0, 0), chest=(8, 0, 0), look=(4, 0, 0), rh=(-5.4, 3.6, -14.0), rup=(0.16, -0.16, -0.97), redge=(0, 0.98, -0.16), lh=(5.4, 3.6, -14.0), lup=(-0.16, -0.16, -0.97), ledge=(0, 0.98, -0.16),
                  relb=(-0.9, 0.3, 0.3), lelb=(0.9, 0.3, 0.3), fr=(-2.6, 7.0, 20, 38, 0), fl=(2.4, -7.4, 4, 0, 0)), "strike", go=18, step=(0.0, 0.9)).mark("hit", c.t - 0.9)
    c.hold(4).to(11, T, step=(0.1, 1.0))
    out.append(c)
    # ---- der Kreisel: am Ort, die Klingen steigen dabei von den Knien bis über den Kopf
    c = Clip("kreisel", T)
    lo = T.but(hip=(0, 4.6, 0), hipr=(10, 0, 0), chest=(6, 0, 0), look=(0, 0, 0), rh=(-13.0, 11.6, -2.6), rup=(-0.98, 0.16, -0.05), redge=(0, 0, -1), lh=(13.0, 11.6, -2.6), lup=(0.98, 0.16, 0.05), ledge=(0, 0, 1),
               relb=(-0.3, 0.7, 0.4), lelb=(0.3, 0.7, 0.4), fr=(-2.8, 1.0, 14, 0, 0), fl=(2.8, -1.0, 14, 0, 0))
    hi = lo.but(hip=(0, 0.2, 0), hipr=(-2, 0, 0), chest=(-6, 0, 0), rh=(-12.2, -4.6, -1.8), rup=(-0.88, -0.46, 0.0), lh=(12.2, -4.6, -1.8), lup=(0.88, -0.46, 0.0))
    c.to(6, lo)
    t0 = c.t
    c.spin(9, 1.5, lo, ease="in", dance=1.4).spin(12, 1.5, hi, ease="out", dance=1.6)
    for k in range(4):
        c.mark("hit", t0 + 5 + k * 4.2)
    c.to(5, T.but(hip=(0.6, 2.8, 0), rh=(-11.4, 3.4, -4.0), lh=(8.6, 7.6, -7.0)), "out").to(9, T)
    out.append(c)
    # ---- das Klingenkreuz: gekreuzt gedeckt, dann auseinandergerissen
    cross = T.but(hip=(0, 2.2, 0.8), hipr=(6, 0, 0), belly=(2, 0, 0), chest=(4, 0, 0), look=(4, 0, 0), rh=(-5.6, 5.4, -12.4), rup=(0.62, -0.78, -0.08), redge=(-0.1, 0, -0.99), lh=(5.6, 6.2, -10.8), lup=(-0.62, -0.78, -0.08),
                  ledge=(0.1, 0, -0.99), relb=(-0.8, 0.5, 0.3), lelb=(0.8, 0.5, 0.3))
    c = Clip("klingenkreuz", T)
    c.to(5, cross, "snap").hold(13, cross.but(hip=(0, 2.8, 1.2)))
    c.to(4, T.but(hip=(0, 0.8, -1.8), hipr=(2, 0, 0), belly=(-2, 0, 0), chest=(-6, 0, 0), look=(2, 0, 0), rh=(-13.4, 3.6, -5.0), rup=(-0.90, -0.34, -0.28), redge=(-0.3, 0, -0.95), lh=(13.4, 3.6, -5.0), lup=(0.90, -0.34, -0.28),
                  ledge=(0.3, 0, -0.95), relb=(-0.4, 0.5, 0.5), lelb=(0.4, 0.5, 0.5), fr=(-2.8, 3.4, 24, 20, 0), fl=(2.4, -4.4, 6, 0, 0)), "strike", go=10).mark("hit", c.t - 1.6)
    c.hold(3).to(10, T, step=(0.2, 1.0))
    out.append(c)
    return out


# =============================================================================================
# Graf Ansgar
# =============================================================================================

def ansgar(S: Rig, T: Rig) -> list[Clip]:
    from .ansgar_moves import LB, LB2, LIFT, LUNGE, RB, RB2, WINGS, _m, cut, left_hand, pose
    out = []

    def both(keys):
        return [(t, {**k, "lh": _m(k["rh"]), "lup": _m(k["rup"]), "ledge": _m(k["redge"])}) for t, k in keys]
    # ---- der Schnappschnitt: nur aus dem Handgelenk
    c = Clip("schnappschnitt", S)
    c.to(3.5, S.but(hipr=(0, 24, 0), chest=(0, 12, 0), lh=(6.4, 4.6, -9.6), lup=(0.52, -0.80, -0.30), ledge=(0.4, 0.1, -0.9)))
    c.through(3.5, [(0.55, dict(lh=(3.6, 4.4, -13.0), lup=(0.10, -0.40, -0.91), ledge=(-0.7, 0.6, -0.35))), (1.0, dict(lh=(-0.4, 6.4, -12.8), lup=(-0.72, 0.05, -0.69), ledge=(-0.68, 0.2, 0.70)))],
              S.but(hip=(0, 1.0, -0.8), hipr=(4, 34, 0), chest=(2, 14, 0), rh=(-8.6, 1.6, -0.6)), go=4).mark("hit", c.t - 1.6)
    c.to(6, S)
    out.append(c)
    # ---- der Kreuzhieb: beide zugleich über Kreuz
    c = Clip("kreuzhieb", S)
    up = S.but(hip=(0, 0.6, 1.0), hipr=(-2, 8, 0), belly=(-3, 0, 0), chest=(-7, 2, 0), look=(2, 0, 0), rh=(-10.2, -4.4, -1.0), rup=(-0.52, -0.72, 0.46), redge=(-0.4, -0.4, -0.82), lh=(10.2, -4.4, -1.0), lup=(0.52, -0.72, 0.46),
               ledge=(0.4, -0.4, -0.82), relb=(-0.6, 0.0, 0.7), lelb=(0.6, 0.0, 0.7), fr=(-2.0, 3.2, 26, 0, 0), fl=(1.6, -2.8, 4, 10, 0))
    cross = [(0.5, dict(rh=(-6.6, -1.4, -11.0), rup=(-0.34, -0.72, -0.60), redge=(0.5, 0.35, -0.79), lh=(6.6, -0.4, -9.6), lup=(0.34, -0.72, -0.60), ledge=(-0.5, 0.35, -0.79))),
             (1.0, dict(rh=(2.4, 6.6, -13.6), rup=(0.76, 0.18, -0.62), redge=(0.60, 0.10, 0.79), lh=(-1.6, 9.0, -11.4), lup=(-0.80, 0.24, -0.55), ledge=(-0.50, 0.10, 0.86)))]
    c.to(7, up).hold(1)
    c.through(5, cross, S.but(hip=(0, 2.4, -1.8), hipr=(12, 4, 0), belly=(6, 0, 0), chest=(8, 0, 0), look=(4, 0, 0), relb=(-0.7, 0.4, 0.2), lelb=(0.7, 0.4, 0.2), fr=(-2.0, 4.4, 24, 26, 0), fl=(1.6, -5.0, 4, 0, 0)), go=8).mark("hit", c.t - 1.8)
    c.hold(2).to(9, S, step=(0.2, 1.0))
    out.append(c)
    # ---- der Flügelschlag: beide Klingen fegen nach außen
    c = Clip("fluegelschlag", S)
    shut = S.but(hip=(0, 2.0, 1.0), hipr=(6, 10, 0), belly=(4, 2, 0), chest=(5, 4, 0), look=(3, 0, 0), rh=(-1.4, 4.4, -12.4), rup=(0.84, -0.42, -0.34), redge=(0.36, 0, 0.93), lh=(2.0, 7.4, -10.4), lup=(-0.84, -0.42, -0.34),
                 ledge=(-0.36, 0, 0.93), relb=(-0.8, 0.5, 0.2), lelb=(0.8, 0.5, 0.2))
    c.to(6, shut).hold(1)
    c.through(5, [(0.5, dict(rh=(-7.4, 3.4, -12.0), rup=(-0.12, -0.42, -0.90), redge=(-0.9, 0, 0.12), lh=(7.4, 4.6, -11.4), lup=(0.12, -0.42, -0.90), ledge=(0.9, 0, 0.12))),
                  (1.0, dict(rh=(-13.2, 2.4, -3.4), rup=(-0.93, -0.36, 0.0), redge=(0, 0, 1), lh=(13.2, 2.4, -3.4), lup=(0.93, -0.36, 0.0), ledge=(0, 0, 1)))],
              S.but(hip=(0, 0.4, -1.4), hipr=(0, 8, 0), belly=(-2, 0, 0), chest=(-6, 2, 0), look=(2, 0, 0), relb=(-0.4, 0.4, 0.6), lelb=(0.4, 0.4, 0.6), fr=(-2.0, 3.6, 26, 18, 0), fl=(1.6, -4.4, 4, 0, 0)), go=8).mark("hit", c.t - 2.3)
    c.hold(2).to(9, S, step=(0.2, 1.0))
    out.append(c)
    # ---- die Stichfolge: links, rechts, links
    c = Clip("stichfolge", S)
    pr = S.but(hip=(0, 2.0, -1.6), hipr=(10, -14, 0), belly=(4, -5, 0), chest=(5, -16, 0), look=(3, 0, 0), rh=(-4.2, 1.6, -13.6), rup=(0.10, -0.12, -0.99), redge=(0, 0.99, -0.12), relb=(-0.9, 0.1, 0.3), lh=(9.8, 5.0, -2.4),
               lup=(-0.06, -0.12, -0.99), ledge=(0, 0.99, -0.12), lelb=(0.7, 0.0, 0.7), fr=(-1.8, 3.8, 24, 24, 0), fl=(1.4, -4.6, 2, 0, 0))
    pl = S.but(hip=(0, 2.0, -1.6), hipr=(10, 20, 0), belly=(4, 6, 0), chest=(5, 18, 0), look=(3, 0, 0), lh=(4.2, 1.8, -13.6), lup=(-0.10, -0.12, -0.99), ledge=(0, 0.99, -0.12), lelb=(0.9, 0.1, 0.3), rh=(-9.8, 4.6, -2.4),
               rup=(0.06, -0.12, -0.99), redge=(0, 0.99, -0.12), relb=(-0.7, 0.0, 0.7), fr=(-1.8, 3.8, 34, 10, 0), fl=(1.4, -5.2, 0, 0, 0))
    c.to(5, pr.but(hip=(0, 1.6, 0.8), hipr=(0, 26, 0), chest=(0, 20, 0), rh=(-10.0, 4.0, -1.0), lh=(4.6, 6.4, -9.8)))
    c.to(3.2, pr, "strike", go=7).mark("hit", c.t - 0.8).to(3.6, pl, "strike", go=6).mark("hit", c.t - 0.8).to(3.6, pr.but(hip=(0, 2.8, -2.8)), "strike", go=9).mark("hit", c.t - 0.8)
    c.hold(1.5).to(9, S, step=(0.1, 1.0))
    out.append(c)
    # ---- die Rolle: unter dem Hieb hindurch, dahinter wieder auf den Beinen
    c = Clip("rolle", S)
    ball = S.but(hip=(0, 8.4, -1.0), hipr=(70, 0, 0), belly=(26, 0, 0), chest=(30, 0, 0), look=(96, 0, 0), rh=(-11.0, 14.6, -4.0), rup=(-0.80, 0.16, 0.58), redge=(-0.58, 0, -0.80), lh=(11.0, 14.6, -4.0), lup=(0.80, 0.16, 0.58),
                 ledge=(0.58, 0, -0.80), relb=(-0.8, 0.1, 0.5), lelb=(0.8, 0.1, 0.5), fr=(-1.8, 1.0, 10, 40, 1.0), fl=(1.6, -1.0, 6, 40, 1.0))
    dive = S.but(hip=(0, 6.0, -2.0), hipr=(40, 0, 0), belly=(15, 0, 0), chest=(17, 0, 0), look=(40, 0, 0), rh=(-11.4, 11.6, -4.0), rup=(-0.80, 0.02, 0.60), redge=(-0.6, 0, -0.8), lh=(11.4, 11.6, -4.0), lup=(0.80, 0.02, 0.60),
                 ledge=(0.6, 0, -0.8), relb=(-0.8, 0.1, 0.5), lelb=(0.8, 0.1, 0.5), fr=(-2.0, 4.4, 20, 40, 0), fl=(1.6, -3.4, 4, 10, 0))
    c.mark("dash").through(4, [(0.45, dict(rh=(-12.0, 4.4, -6.0), rup=(-0.80, -0.46, -0.38), redge=(-0.38, 0.0, -0.80), lh=(10.6, 7.6, -8.0), lup=(0.80, -0.40, -0.44), ledge=(0.40, 0.0, -0.80))),
                               (1.0, {**pose(dive), "lh": dive.lh, "lup": dive.lup, "ledge": dive.ledge})], dive, ease="out", go=14)
    c.to(7, ball, "lin", go=34)
    c.through(6, [(0.5, dict(rh=(-9.4, 10.4, -11.6), rup=(-0.70, 0.22, -0.68), redge=(0.30, -0.75, -0.55))), (1.0, dict(rh=(-0.6, -2.0, -13.4), rup=(0.40, -0.86, -0.32), redge=(0.80, 0.2, 0.55)))],
              S.but(hip=(0, 0.6, -0.6), hipr=(-2, -10, 0), belly=(-3, -4, 0), chest=(-5, -12, 0), look=(0, 0, 0)), go=8).mark("hit", c.t - 2.6)
    c.to(8, S)
    out.append(c)
    # ---- die Finte: der Hieb, der nicht kommt – und der Stich, der kommt
    c = Clip("finte", S)
    c.to(5, RB).to(2.5, RB.but(hipr=(2, 14, 0), chest=(2, 6, 0), rh=(-9.4, -1.2, -8.0), rup=(-0.44, -0.80, -0.40), redge=(0.1, 0.4, -0.9)), "out")
    c.to(4, RB.but(hipr=(2, 26, 0), rh=(-10.6, 1.6, -0.6), lh=(9.4, 5.4, -4.0), lup=(-0.05, -0.10, -0.99), ledge=(0, 0.99, -0.10), lelb=(0.7, 0.0, 0.7)), "out")
    c.to(3.5, pl.but(hip=(0, 3.0, -3.0), hipr=(14, 22, 0)), "strike", go=15).mark("hit", c.t - 0.8)
    c.hold(2.5).to(9, S, step=(0.1, 1.0))
    out.append(c)

    # =============================================================== zweite Phase
    # ---- der Sturzflug: hoch, beide Klingen nach unten
    c = Clip("sturzflug", T)
    c.to(6, T.but(hip=(0, 5.2, 0.6), hipr=(16, 10, 0), belly=(5, 0, 0), chest=(7, 4, 0), look=(-4, 0, 0), rh=(-11.0, 8.4, 1.4), rup=(-0.66, -0.06, 0.75), redge=(-0.5, 0.6, -0.6), lh=(11.0, 8.4, 1.4), lup=(0.66, -0.06, 0.75), ledge=(0.5, 0.6, -0.6)))
    c.mark("jump").to(6, T.but(hip=(0, -2.6, 0.4), hipr=(6, 0, 0), belly=(-5, 0, 0), chest=(-10, 0, 0), look=(24, 0, 0), rh=(-9.6, -7.4, -5.4), rup=(-0.05, 0.50, -0.86), redge=(0, -0.86, -0.50), lh=(9.6, -7.4, -5.4), lup=(0.05, 0.50, -0.86),
                               ledge=(0, -0.86, -0.50), relb=(-0.8, -0.3, 0.2), lelb=(0.8, -0.3, 0.2), fr=(-1.8, 3.8, 10, 50, 4.0), fl=(1.6, -0.6, 6, 40, 6.0)), "out", step=(0.0, 1.0)).hold(3)
    c.to(4, T.but(hip=(0, 6.0, -1.6), hipr=(20, 0, 0), belly=(8, 0, 0), chest=(10, 0, 0), look=(14, 0, 0), rh=(-6.6, 8.0, -13.6), rup=(0.10, 0.90, -0.42), redge=(0, -0.42, -0.90), lh=(6.6, 8.0, -13.6), lup=(-0.10, 0.90, -0.42),
                  ledge=(0, -0.42, -0.90), relb=(-0.9, 0.0, 0.3), lelb=(0.9, 0.0, 0.3), fr=(-2.2, 5.0, 16, 44, 0), fl=(1.8, -3.0, 6, 0, 0)), "in", step=(0.0, 0.8)).mark("hit", c.t - 0.4)
    c.shake(5, 1.2).hold(4).to(12, T, step=(0.2, 1.0))
    out.append(c)
    # ---- die Acht: vier Schnitte in einer liegenden Acht, immer in Bewegung
    c = Clip("acht", T)
    c.to(5, RB2)
    for i in range(4):
        r = i % 2 == 0
        fr, fl = ((-1.8, 3.2, 20, 26, 0), (1.8, -4.4, 6, 0, 0)) if r else ((-1.8, -4.2, 20, 0, 0), (1.6, 3.0, 14, 24, 0))
        lean = 6 if r else -6
        cut(c, 5, (LB2 if r else RB2).but(fr=fr, fl=fl, hip=(0.8 if r else -0.8, 2.4, -0.4), hipr=(8, -24 if r else 26, lean)), not r, go=13).mark("hit", c.t - 2.1)
    c.to(9, T, step=(0.2, 1.0))
    out.append(c)
    # ---- die Windmühle: abwechselnd über den Kopf, sechsmal
    c = Clip("windmuehle", T)
    hr = dict(rh=(-9.8, -5.0, -1.0), rup=(-0.42, -0.70, 0.58), redge=(0, -0.62, -0.78))
    hl = dict(lh=(9.8, -5.0, -1.0), lup=(0.42, -0.70, 0.58), ledge=(0, -0.62, -0.78))
    c.to(5, RB2.but(**hr))
    keys = [(0.5, dict(rh=(-7.4, -2.0, -11.0), rup=(-0.20, -0.72, -0.66), redge=(0.1, 0.66, -0.74))), (1.0, dict(rh=(-2.4, 6.0, -13.2), rup=(0.30, 0.10, -0.95), redge=(0.2, 0.96, 0.15)))]
    for i in range(6):
        r = i % 2 == 0
        a, b = ((-1.8, 2.8, 20, 20, 0), (1.6, -3.8, 4, 0, 0)) if (i // 2) % 2 == 0 else ((-1.8, -3.6, 18, 0, 0), (1.6, 2.8, 10, 20, 0))
        body = (LB2.but(**hl) if r else RB2.but(**hr)).but(fr=a, fl=b, hip=(0, 1.6, -0.4), hipr=(7, -12 if r else 20, 0), belly=(3, -4 if r else 4, 0), chest=(5, -12 if r else 12, 0))
        c.through(4.2, keys if r else left_hand(keys), body, go=5, ease="io").mark("hit", c.t - 1.4)
    c.to(9, T, step=(0.2, 1.0))
    out.append(c)
    # ---- die Rückkehr: ein Satz fort, und schon ist er wieder da
    c = Clip("rueckkehr", T)
    c.mark("dash").to(6, T.but(hip=(0, 2.8, 0.8), hipr=(4, 30, 0), chest=(4, 16, 0), rh=(-10.4, 4.4, -0.6), rup=(0.10, -0.12, -0.99), redge=(0, 0.99, -0.12), relb=(-0.7, 0.0, 0.7), lh=(4.4, 7.6, -10.4)), "out", go=-46, air=2.6)
    c.hold(1.5)
    c.mark("dash").to(5, LUNGE.but(hip=(0, 3.4, -3.8), hipr=(15, -22, 0), fr=(-1.8, 7.2, 34, 34, 0), fl=(1.0, -7.8, 0, 0, 0)), "strike", go=66, step=(0.0, 0.9)).mark("hit", c.t - 1.0)
    c.hold(2.5).to(9, T, step=(0.1, 1.0))
    out.append(c)
    # ---- der Federschritt: rechts, links an ihm vorbei, jedes Mal ein Schnitt
    c = Clip("federschritt", T)
    c.to(3, RB2)
    cut(c.mark("dash"), 6, LB2.but(hip=(0.6, 2.6, -0.4), hipr=(6, -20, 8)), go=8).mark("hit", c.t - 2.4)
    cut(c.mark("dash"), 6, RB2.but(hip=(-0.6, 2.6, -0.4), hipr=(6, 24, -8)), True, go=8).mark("hit", c.t - 2.4)
    c.to(8, T)
    out.append(c)
    # ---- der Schwanengesang: Schnitt, Schnitt, Drehung, Sprung – und beide Klingen herab
    c = Clip("schwanengesang", T)
    cut(c.to(4, RB2), 4.6, LB2, go=8).mark("hit", c.t - 2.0)
    cut(c, 4.6, RB2.but(fr=(-1.8, -2.6, 24, 0, 0), fl=(1.6, 2.6, 14, 22, 0)), True, go=8).mark("hit", c.t - 2.0)
    c.spin(10, 1.5, WINGS.but(hip=(0, 0.4, 0)), go=14, dance=1.0, air=3.0).mark("hit", c.t - 6.5).mark("hit", c.t - 3.0)
    c.spin(4, 0.5, up.but(hip=(0, 0.4, 0.6)), ease="out", go=4)
    c.through(5, both([(0.42, dict(rh=(-9.4, -7.0, -7.0), rup=(-0.14, -0.90, -0.42), redge=(0, 0.42, -0.90))), (1.0, dict(rh=(-4.8, 9.6, -13.0), rup=(0.08, 0.30, -0.95), redge=(0, 0.95, 0.30)))]),
              T.but(hip=(0, 5.0, -2.0), hipr=(18, 0, 0), belly=(8, 0, 0), chest=(10, 0, 0), look=(10, 0, 0), relb=(-0.9, 0.0, 0.3), lelb=(0.9, 0.0, 0.3), fr=(-2.2, 4.8, 18, 36, 0), fl=(1.8, -5.6, 6, 0, 0)), go=12).mark("hit", c.t - 0.5)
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
            def at(x, y, z, **kw):                                             # der ganze Leib samt Händen um so viel versetzt
                return B.but(**{**dict(hip=(B.hip[0] + x, B.hip[1] + y, B.hip[2] + z), rh=(B.rh[0] + x, B.rh[1] + y * 0.8, B.rh[2] + z - 0.8), lh=(B.lh[0] + x, B.lh[1] + y * 0.8, B.lh[2] + z - 0.8),
                                       hipr=(B.hipr[0] + 6, B.hipr[1], 0), chest=(B.chest[0] + 5, B.chest[1], 0)), **kw})
            low = at(0, 2.4, 0)
            for n, sx in (("l", 1), ("r", -1)):
                c = Clip("ausweichen_" + n + q, B, b)
                c.mark("dash").to(4, at(1.4 * sx, 2.6, 0, hipr=(B.hipr[0] + 5, B.hipr[1], 9 * sx), fr=(B.fr[0] - (0.4 if sx > 0 else 1.4), B.fr[1], B.fr[2], 18, 1.4), fl=(B.fl[0] + (1.4 if sx > 0 else 0.4), B.fl[1], B.fl[2], 18, 1.4)), "out")
                c.to(4, at(-0.4 * sx, 1.8, 0)).to(6, B)
                out.append(c)
            c = Clip("ausweichen_h" + q, B, b)
            c.mark("dash").to(5, at(0, 1.4, 1.4, hipr=(B.hipr[0] - 8, B.hipr[1], 0), chest=(B.chest[0] + 8, B.chest[1], 0), fr=(B.fr[0], B.fr[1] + 0.6, B.fr[2], 26, 1.8), fl=(B.fl[0], B.fl[1] + 0.6, B.fl[2], 20, 2.2)), "out", air=2.4)
            c.to(4, low).to(6, B)
            out.append(c)
    return out


def gestures(name: str, S: Rig, T: Rig, bar: bool) -> list[Clip]:
    """Was er tut, wenn er gerade nicht zuschlägt: drohen (beide Phasen), mit der Waffe spielen, siegen."""
    out = []
    proud = dict(hip=(0, -0.2, 0.2), hipr=(-3, 8, 0), belly=(-5, 2, 0), chest=(-10, 6, 0), look=(-12, 0, 0))
    # ---- ein Schlag wird im letzten Augenblick abgefangen: die Waffe fährt hoch, der Stoß geht durch den Leib
    first = {
        "harald": dict(lh=(4.0, 6.0, -12.0), ledge=(0.10, 0.05, -0.99), rh=(-10.8, 6.0, -1.6), rup=(-0.42, -0.86, 0.28)),
        "morwen": dict(rh=(-5.2, 0.4, -11.2), rup=(-0.56, -0.82, -0.10), redge=(0.60, -0.40, -0.70)),
        "kasimir": dict(rh=(-3.6, 1.6, -11.6), rup=(-0.86, -0.50, -0.05), redge=(-0.1, 0.0, -0.99)),
        "ansgar": dict(rh=(-6.4, 2.6, -11.0), rup=(0.42, -0.90, 0.0), redge=(-0.2, 0, -0.98), lh=(5.0, 5.6, -11.0), lup=(-0.50, -0.86, -0.10), ledge=(0.2, 0, -0.98)),
    }[name]
    late = {
        "harald": dict(rh=(-6.8, -1.0, -11.6), rup=(-0.93, -0.36, -0.05), redge=(0, 0, -1)),
        "morwen": first,
        "kasimir": dict(rh=(-5.6, 4.4, -12.6), rup=(0.55, -0.83, -0.05), redge=(-0.1, 0, -0.99), lh=(5.6, 5.4, -11.0), lup=(-0.55, -0.83, -0.05), ledge=(0.1, 0, -0.99)),
        "ansgar": first,
    }[name]
    for q, B, d, b in (("", S, first, bar), ("2", T, late, False)):
        c = Clip("blockt" + q, B, b)
        up = B.but(hip=(B.hip[0], B.hip[1] + 0.8, B.hip[2] - 0.4), hipr=(B.hipr[0] + 3, B.hipr[1] * 0.5, 0), chest=(B.chest[0] + 2, B.chest[1] * 0.4, 0), **d)
        shift = {k: tuple(a + s for a, s in zip(d[k], (0, 0.4, 2.0))) for k in ("rh", "lh") if k in d}
        c.to(2.5, up, "snap").to(2.5, up.but(hip=(B.hip[0], B.hip[1] + 1.6, B.hip[2] + 1.6), hipr=(B.hipr[0] - 5, B.hipr[1] * 0.6, 0), chest=(B.chest[0] - 6, B.chest[1] * 0.6, 0), look=(-6, 0, 0), **shift), "out").to(6, B)
        out.append(c)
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
        c.to(8, T.but(**proud, rh=(-11.4, -1.6, -3.0), rup=(-0.34, -0.93, 0.05), redge=(0.2, 0, -1), lhold=0.0, lh=(11.6, 3.4, -4.4), lup=(0, -0.6, -0.8), relb=(-0.7, 0.0, 0.5), lelb=(0.7, 0.3, 0.4)))
        c.shake(10, 0.5).hold(6).to(9, T)
        out.append(c)
        c = Clip("waffenspiel", S, True)
        c.to(12, S.but(hip=(0.4, 0.6, 0.2), look=(10, 14, 0), rh=(-10.8, 13.4, -7.0), rup=(-0.10, -0.99, -0.04), redge=(0.3, 0, -0.95))).hold(26).to(12, S)
        out.append(c)
        c = Clip("siegt", T)
        c.to(12, T.but(**proud, rh=(-9.8, -7.8, -2.6), rup=(-0.18, -0.98, 0.0), redge=(0.3, 0, -0.95), lhold=0.0, lh=(11.6, 8.6, -2.4), lup=(0, 0, -1), relb=(-0.8, -0.2, 0.3), lelb=(0.6, 0.2, 0.7), fr=(-3.6, 1.6, 24, 0, 0), fl=(3.4, -1.6, 14, 0, 0)))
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
        spin = S.but(hip=(0, 0.6, 0.0), rh=(-5.0, -1.8, -12.0), rup=(-0.20, -0.96, -0.16), redge=(0.98, -0.2, 0.0), lhold=0.0, lh=(7.8, 9.8, -1.6), lup=(0, 0, -1), look=(6, 6, 0))
        c.to(9, spin).swing(16, -720, axis=(0.0, 0.0, 1), body=spin, center=spin.rh, ease="io").to(10, S)
        out.append(c)
        c = Clip("siegt", T)
        c.to(12, T.but(hip=(0, 0.0, 0.2), hipr=(0, 14, 0), belly=(0, 2, 0), chest=(-4, 8, 0), look=(10, 0, 6), rh=(-9.6, 3.0, -2.6), rup=(-0.16, -0.98, 0.0), redge=(0.5, 0, -0.86), lhold=0.0, lh=(5.2, 6.6, -7.6), lup=(0, 0, -1), lelb=(0.8, 0.5, 0.2),
                       fr=(-1.8, 1.4, 20, 0, 0), fl=(1.4, -1.4, 6, 0, 0)))
        c.hold(24).to(14, T)
        out.append(c)
    elif name == "kasimir":
        flat = S.but(**proud, rh=(-4.0, -2.2, -12.6), rup=(-0.98, -0.12, 0.0), redge=(0, 0, -1), lhold=0.0, lh=(9.8, 6.4, -4.4), lup=(0.3, -0.3, -0.9), relb=(-0.8, 0.3, 0.3), lelb=(0.7, 0.4, 0.3))
        c = Clip("droht", S)
        c.to(7, flat).swing(12, 900, axis=(0.0, 0.0, 1), body=flat, center=flat.rh, ease="io").to(4, S.but(hip=(0, 1.4, -1.0), chest=(6, -8, 0), look=(2, 0, 0), rh=(-9.6, 1.6, -11.0), rup=(0.10, -0.34, -0.94), redge=(0, 0.94, -0.34), relb=(-0.8, 0.0, 0.4), lhold=0.0,
                                                                                                         lh=(9.0, 7.0, 1.0), lup=(0.2, 0, -1)), "strike").hold(7).to(9, S)
        out.append(c)
        c = Clip("droht2", T)
        x = T.but(hip=(0, 0.8, 0.0), hipr=(0, 0, 0), chest=(-4, 0, 0), look=(-4, 0, 0), rh=(-5.6, 2.6, -9.4), rup=(0.30, -0.92, -0.20), redge=(0.9, 0.2, 0.2), lh=(5.6, 2.6, -9.4), lup=(-0.30, -0.92, -0.20), ledge=(-0.9, 0.2, 0.2))
        w = x.but(rh=(-9.4, 2.0, -7.6), rup=(-0.35, -0.90, -0.10), lh=(9.4, 2.0, -7.6), lup=(0.35, -0.90, -0.10))
        c.to(6, w).to(3, x, "strike").mark("clang", c.t - 0.5).to(5, w, "out").to(3, x, "strike").mark("clang", c.t - 0.5).to(9, T)
        out.append(c)
        c = Clip("waffenspiel", S)
        c.to(7, flat.but(look=(4, 0, 0))).swing(14, 720, axis=(0.0, 0.0, 1), body=flat.but(look=(4, 8, 0)), center=flat.rh, ease="io").swing(8, -360, axis=(0.0, 0.0, 1), body=flat, center=flat.rh, ease="io").to(10, S)
        out.append(c)
        c = Clip("siegt", T)
        c.to(12, T.but(**proud, rh=(-11.6, -6.2, -2.4), rup=(-0.44, -0.90, 0.0), redge=(0, 0, -1), lh=(11.6, -6.2, -2.4), lup=(0.44, -0.90, 0.0), ledge=(0, 0, -1), relb=(-0.7, -0.1, 0.4), lelb=(0.7, -0.1, 0.4), fr=(-2.8, 1.0, 22, 0, 0), fl=(2.8, -1.0, 22, 0, 0)))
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
        p = S.but(hip=(0, 0.4, 0.2), rh=(-8.6, 2.4, -10.0), rup=(-0.30, -0.94, -0.10), redge=(0.9, -0.3, 0), look=(6, -8, 0))
        c.to(7, p).swing(14, -720, axis=(0.0, 0.0, 1), body=p, center=p.rh, ease="io").to(10, S)
        out.append(c)
        c = Clip("siegt", T)
        c.to(12, T.but(hip=(0, -0.2, 0.2), hipr=(0, 10, 0), belly=(-2, 0, 0), chest=(-5, 4, 0), look=(-4, 0, 0), rh=(-7.6, -7.6, -2.6), rup=(-0.06, -0.99, 0.0), redge=(0, 0, -1), lh=(8.8, 10.2, -2.4), lup=(0.34, 0.66, -0.66), ledge=(0, -0.7, -0.7),
                       relb=(-0.8, -0.2, 0.3), fr=(-1.4, 1.4, 40, 0, 0), fl=(1.0, -1.2, 6, 0, 0)))
        c.hold(24).to(14, T)
        out.append(c)
    return out


# =============================================================================================
# Die kleineren Herrscher: Gesten und Abwehr
# =============================================================================================

def lesser_gestures(name: str, S: Rig, T: Rig, bar: bool) -> list[Clip]:
    """Abfangen, drohen, mit der Waffe spielen, siegen – je Kampfart anders."""
    out = []
    proud = dict(hip=(0, -0.2, 0.2), hipr=(-3, 8, 0), belly=(-5, 2, 0), chest=(-10, 6, 0), look=(-12, 0, 0))
    first = {
        "knight": dict(lh=(4.0, 6.0, -12.0), ledge=(0.10, 0.05, -0.99), rh=(-10.8, 5.4, -1.6), rup=(-0.40, -0.80, 0.45), redge=(-0.2, -0.4, -0.9)),
        "brute": dict(rh=(-6.8, -0.6, -11.8), rup=(-0.93, -0.36, -0.05), redge=(0, 0, -1)),
        "fencer": dict(lh=(4.0, 0.6, -12.6), lup=(-0.80, -0.60, -0.05), ledge=(-0.1, 0.1, -0.99), rh=(-7.6, 5.4, -8.0), rup=(0.20, -0.36, -0.91)),
        "fox": dict(rh=(-4.4, 1.6, -12.4), rup=(0.80, -0.58, -0.12), redge=(-0.1, 0.0, -0.99), relb=(-0.8, 0.3, 0.3)),
    }[name]
    late = {
        "knight": dict(rh=(-6.2, -0.4, -11.8), rup=(-0.93, -0.36, -0.05), redge=(0, 0, -1)),
        "brute": first["rh"] and first, "fencer": first,
        "fox": dict(rh=(-5.4, 3.0, -12.4), rup=(0.55, -0.83, -0.05), redge=(-0.1, 0, -0.99), lh=(5.6, 4.6, -11.0), lup=(-0.55, -0.83, -0.05), ledge=(0.1, 0, -0.99)),
    }[name]
    for q, B, d, b in (("", S, first, bar), ("2", T, late, False)):
        c = Clip("blockt" + q, B, b)
        up = B.but(hip=(B.hip[0], B.hip[1] + 0.8, B.hip[2] - 0.4), hipr=(B.hipr[0] + 3, B.hipr[1] * 0.5, 0), chest=(B.chest[0] + 2, B.chest[1] * 0.4, 0), **d)
        shift = {k: tuple(a + s for a, s in zip(d[k], (0, 0.4, 2.0))) for k in ("rh", "lh") if k in d}
        c.to(2.5, up, "snap").to(2.5, up.but(hip=(B.hip[0], B.hip[1] + 1.6, B.hip[2] + 1.6), hipr=(B.hipr[0] - 5, B.hipr[1] * 0.6, 0), chest=(B.chest[0] - 6, B.chest[1] * 0.6, 0), look=(-6, 0, 0), **shift), "out").to(6, B)
        out.append(c)
    point = dict(rh=(-6.6, 1.0, -12.8), rup=(0.10, -0.28, -0.95), redge=(0, 0.95, -0.28), relb=(-0.8, 0.0, 0.4))
    raised = dict(rh=(-8.8, -7.6, -2.8), rup=(-0.10, -0.99, 0.0), redge=(0.2, 0, -0.98), relb=(-0.8, -0.2, 0.3))
    salute = dict(rh=(-3.4, 2.4, -9.4), rup=(-0.02, -0.99, 0.08), redge=(0, -0.08, -0.99))
    if name == "knight":
        c = Clip("droht", S, True)                                                                  # der Gruß, dann die Klinge auf ihn
        c.to(8, S.but(hip=(0, 0.0, 0.2), hipr=(0, 4, 0), belly=(-1, 0, 0), chest=(-3, 0, 0), look=(4, 0, 0), **salute, lh=(10.0, 9.0, -4.0), ledge=(0.75, 0, -0.66), fr=(-2.4, 0.8, 16, 0, 0), fl=(2.4, -0.8, 10, 0, 0))).hold(7)
        c.to(5, S.but(hip=(0, 1.0, -1.0), hipr=(4, -6, 0), chest=(2, -10, 0), **point, lh=(10.8, 9.4, -3.0), ledge=(0.85, 0, -0.52)), "strike").hold(7).to(9, S)
        out.append(c)
        c = Clip("droht2", T)
        c.to(8, T.but(**proud, rh=(-10.6, -2.6, -3.4), rup=(-0.30, -0.94, 0.12), redge=(0.2, 0, -0.98), lhold=0.0, lh=(10.6, 6.0, -5.6), lup=(0, 0, -1), relb=(-0.7, 0.0, 0.5), lelb=(0.7, 0.3, 0.4)))
        c.hold(4).to(5, c._here().but(lh=(8.0, 3.0, -9.6), look=(-6, 8, 4))).hold(5).to(9, T)
        out.append(c)
        p = S.but(hip=(0, 0.4, 0.2), rh=(-9.6, 3.4, -10.0), rup=(-0.30, -0.94, -0.10), redge=(0.9, -0.3, 0), look=(6, -8, 0))
        c = Clip("waffenspiel", S, True)
        c.to(7, p).swing(12, -360, axis=(0.0, 0.0, 1), body=p, center=p.rh, ease="io").to(10, S)
        out.append(c)
        c = Clip("siegt", T)
        c.to(11, T.but(hip=(0, -0.1, 0.2), hipr=(0, 6, 0), belly=(-3, 0, 0), chest=(-7, 2, 0), look=(-8, 0, 0), **raised, lhold=0.0, lh=(10.6, 9.6, -2.4), lup=(0, 0, -1), lelb=(0.7, 0.3, 0.5), fr=(-2.6, 1.2, 22, 0, 0), fl=(2.6, -1.2, 12, 0, 0)))
        c.hold(14).to(7, T.but(hip=(0, 0.2, 0.2), hipr=(2, 0, 0), chest=(2, 0, 0), look=(14, 0, 0), **salute, lhold=0.0, lh=(9.8, 9.6, -2.8), lup=(0, 0, -1), fr=(-2.6, 1.0, 20, 0, 0), fl=(2.6, -1.0, 12, 0, 0))).hold(10).to(12, T)
        out.append(c)
    elif name == "brute":
        side = dict(rh=(-12.4, 6.0, -4.0), rup=(-0.56, -0.82, 0.10), redge=(0.2, 0, -0.98), lhold=0.0, relb=(-0.7, 0.3, 0.6), lelb=(1, 0.5, 0.2))
        c = Clip("droht", S)                                                                        # die Faust trommelt auf die Brust
        beat, off = S.but(hip=(0, 1.0, 0), hipr=(0, 0, 0), belly=(-3, 0, 0), chest=(-7, 0, 0), look=(-10, 0, 0), **side, lh=(2.0, 2.0, -7.6), lup=(0, -0.2, -0.98)), S.but(hip=(0, 0.8, 0), hipr=(0, 0, 0), belly=(-3, 0, 0), chest=(-8, 4, 0), look=(-12, 0, 0), **side,
                                                                                                                                                                             lh=(7.6, 1.6, -10.4), lup=(0, -0.2, -0.98))
        c.to(7, off)
        for _ in range(3):
            c.to(2.6, beat, "strike").mark("thump", c.t - 0.4).to(3.4, off, "out")
        c.to(10, S)
        out.append(c)
        c = Clip("droht2", T)
        c.to(6, T.but(hip=(0, 1.6, 0), hipr=(-2, 0, 0), belly=(-9, 0, 0), chest=(-15, 0, 0), look=(-22, 0, 0), **side, lh=(13.0, 5.0, -3.6), lup=(0.3, -0.4, -0.86), fr=(-4.6, 1.6, 26, 0, 0), fl=(4.4, -1.6, 20, 0, 0)))
        c.mark("roar").shake(14, 0.8).to(9, T)
        out.append(c)
        c = Clip("waffenspiel", S)                                                                  # die Axt auf die Schulter, die Hand in die Hüfte
        rest = S.but(hip=(0.6, 0.6, 0.2), hipr=(0, 6, -3), belly=(0, 2, 0), chest=(-3, 4, 3), look=(6, 12, 0), rh=(-10.4, 4.2, -8.4), rup=(-0.30, -0.70, 0.65), redge=(0, -0.68, -0.73), lhold=0.0, lh=(8.4, 9.4, -1.6), lup=(0, 0, -1), lelb=(1, 0.2, 0.4))
        c.to(11, rest).hold(24, rest.but(look=(4, -14, 0))).to(11, S)
        out.append(c)
        c = Clip("siegt", T)
        c.to(10, T.but(hip=(0, 0.2, 0.2), hipr=(-4, 0, 0), belly=(-8, 0, 0), chest=(-13, 0, 0), look=(-20, 0, 0), rh=(-7.6, -9.6, -5.6), rup=(-0.97, -0.20, 0.0), redge=(0, 0, -1), relb=(-0.9, -0.1, 0.2), lelb=(0.9, -0.1, 0.2), fr=(-4.6, 1.2, 24, 0, 0), fl=(4.4, -1.2, 20, 0, 0)))
        c.mark("roar").shake(18, 0.8).hold(8).to(13, T)
        out.append(c)
    elif name == "fencer":
        c = Clip("droht", S)
        c.to(7, S.but(hip=(0, -0.1, 0.2), hipr=(0, -6, 0), belly=(-1, 0, 0), chest=(-3, -2, 0), look=(4, 0, 0), **salute, lh=(9.0, 8.4, -3.2), lup=(0.3, -0.3, -0.9), ledge=(0, 0.9, -0.3), fr=(-1.4, -0.8, 6, 0, 0), fl=(1.4, 1.4, 40, 0, 0))).hold(6)
        c.to(5, S.but(hip=(0, 0.2, 0.0), hipr=(0, -10, 0), chest=(-1, -6, 0), look=(2, 0, 0), rh=(-12.0, 8.8, -5.4), rup=(-0.52, 0.42, -0.74), redge=(-0.5, -0.7, -0.5), lh=(9.0, 8.4, -3.2), lup=(0.3, -0.3, -0.9), ledge=(0, 0.9, -0.3)), "strike").hold(4).to(8, S)
        out.append(c)
        c = Clip("droht2", T)                                                                       # ein Schlag aus dem Handgelenk: das Blut fliegt von der Klinge
        p = T.but(hip=(0, 1.0, 0.2), rh=(-9.4, 2.0, -9.4), rup=(-0.40, -0.80, -0.44), redge=(0.4, 0.3, -0.86))
        c.to(5, p).to(3, p.but(rh=(-11.6, 9.6, -7.4), rup=(-0.50, 0.46, -0.73), redge=(-0.3, -0.8, -0.4)), "strike").hold(8, p.but(rh=(-11.6, 9.6, -7.4), rup=(-0.50, 0.46, -0.73), redge=(-0.3, -0.8, -0.4), look=(-4, 6, 0))).to(8, T)
        out.append(c)
        c = Clip("waffenspiel", S)
        p = S.but(hip=(0, 0.4, 0.2), rh=(-8.0, 2.4, -10.8), rup=(-0.30, -0.94, -0.10), redge=(0.9, -0.3, 0), look=(6, -8, 0))
        c.to(6, p).swing(13, -720, axis=(0.0, 0.0, 1), body=p, center=p.rh, ease="io").to(9, S)
        out.append(c)
        c = Clip("siegt", T)                                                                        # die Verbeugung
        c.to(9, T.but(hip=(0, -0.1, 0.2), hipr=(0, 0, 0), belly=(-2, 0, 0), chest=(-4, 0, 0), look=(0, 0, 0), **salute, lh=(9.6, 7.6, -3.0), lup=(0.3, -0.3, -0.9), fr=(-1.4, 0.4, 14, 0, 0), fl=(1.4, -0.4, 8, 0, 0))).hold(5)
        c.to(10, T.but(hip=(0, 1.0, 1.6), hipr=(22, 0, 0), belly=(10, 0, 0), chest=(12, 0, 0), look=(46, 0, 0), rh=(-13.6, 7.4, -6.4), rup=(-0.86, 0.10, -0.50), redge=(-0.5, 0, 0.86), lh=(3.4, 8.8, -10.0), lup=(-0.5, -0.6, -0.6), ledge=(0, 0.7, -0.7),
                       fr=(-1.6, 3.0, 26, 0, 0), fl=(1.4, -2.0, 4, 0, 0))).hold(12).to(12, T)
        out.append(c)
    else:
        c = Clip("droht", S)                                                                        # Kopf schief, ein Wink: Komm nur
        lure = S.but(hip=(0.6, 1.6, 0.6), hipr=(4, 22, 0), chest=(2, 12, 0), look=(4, 6, 12), lh=(6.4, 3.4, -10.4), lup=(0, -0.5, 0.86), ledge=(0, -0.86, -0.5), rh=(-11.0, 9.0, -3.2), rup=(-0.50, 0.30, -0.81), redge=(0, -0.9, -0.4))
        c.to(7, lure).to(4, lure.but(lh=(5.8, 2.6, -8.4), look=(2, 6, 14))).to(4, lure).to(4, lure.but(lh=(5.8, 2.6, -8.4), look=(2, 6, 14))).hold(4).to(8, S)
        out.append(c)
        c = Clip("droht2", T)                                                                       # die Klingen schaben aneinander
        x = T.but(hip=(0, 2.0, 0.2), hipr=(8, 14, 0), chest=(6, 4, 0), look=(4, 0, 0), rh=(-4.6, 4.6, -9.6), rup=(0.42, -0.88, -0.20), redge=(0.9, 0.3, 0.1), lh=(5.0, 5.2, -10.2), lup=(-0.42, -0.88, -0.20), ledge=(-0.9, 0.3, 0.1))
        c.to(6, x).to(7, x.but(rh=(-9.6, 5.8, -6.4), rup=(-0.40, -0.76, -0.50), lh=(9.6, 6.4, -7.0), lup=(0.40, -0.76, -0.50)), "io").mark("clang", 7).hold(4).to(7, T)
        out.append(c)
        c = Clip("waffenspiel", S)
        p = S.but(hip=(0, 1.4, 0.2), rh=(-9.2, 3.6, -9.8), rup=(-0.30, -0.94, -0.10), redge=(0.9, -0.3, 0), look=(8, -8, 0))
        c.to(6, p).swing(8, 360, axis=(0.0, 0.0, 1), body=p, center=p.rh, ease="io").swing(8, -360, axis=(0.0, 0.0, 1), body=p, center=p.rh, ease="io").to(9, S)
        out.append(c)
        c = Clip("siegt", T)                                                                        # Er wischt die Klinge am Mantel ab
        w = T.but(hip=(0.4, 1.0, 0.2), hipr=(2, 10, 0), belly=(2, 0, 0), chest=(3, 4, 0), look=(20, 14, 0), rh=(-4.6, 8.4, -9.8), rup=(0.80, -0.30, -0.52), redge=(0.3, 0.9, -0.2), lh=(8.4, 9.4, -5.6), lup=(0.2, -0.9, -0.38), ledge=(0, 0.38, -0.9))
        c.to(10, w).to(6, w.but(rh=(-8.6, 9.4, -7.6))).to(6, w).to(9, w.but(hip=(0, 0.6, 0.2), look=(-2, 0, 8), rh=(-11.0, 9.2, -3.6), rup=(-0.44, 0.40, -0.80), redge=(0, -0.9, -0.4))).hold(8).to(12, T)
        out.append(c)
    return out
