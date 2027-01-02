"""
Wie sich Leute im Alltag bewegen (seit 2.0): Bürger, Dorfbewohner, Händler. Keine Kampfart – sie schlendern, stehen auf ihre eigene Weise herum (Hände in die Hüften, auf dem
Rücken, verschränkt), reden mit den Händen, kratzen sich am Kopf, recken sich – und jeder Beruf hat seine Handgriffe: hämmern, hacken, picken, Holz schlagen, schneiden,
kneten, schreiben, wischen, Glas blasen, angeln, auf den Stab gestützt hüten, tragen, ernten.

Haltungen (Schleifen) heißen nach dem, was sie zeigen: ``wartet_…`` herumstehen, ``werkt_…`` bereit zum nächsten Handgriff. Handgriffe haben die Marke "hit": Dann sitzt der Schlag.
"""
from __future__ import annotations

import math

from .ansgar_moves import CUT
from .kasimir_moves import LIFT
from .moves import RATE, Clip, State, breathe, gait
from .rig import Rig

REST = dict(hip=(0.2, 0.1, 0.1), hipr=(0, 4, 0), belly=(0, 2, 0), chest=(1, 3, 0), look=(1, 0, 0), fr=(-2.2, 0.7, 14, 0, 0), fl=(2.2, -0.5, 11, 0, 0))
LINKS = dict(lhold=0.0, lh=(7.3, 12.4, -1.2), lup=(0, -0.15, -0.99), ledge=(0, 1, 0), lelb=(0.8, 0.3, 0.7))
RECHTS = dict(rh=(-7.3, 12.4, -1.2), rup=(0, -0.15, -0.99), redge=(0, 1, 0), relb=(-0.8, 0.3, 0.7))
#: so steht jeder da, die Hände frei
S = Rig(**REST, **LINKS, **RECHTS)
#: die offene Hand, Fläche nach oben
OFFEN_L = dict(lhold=0.0, lup=(0.35, 0.10, -0.93), ledge=(0.2, 0.97, 0.1), lelb=(0.9, 0.6, 0.3))
OFFEN_R = dict(rup=(-0.35, 0.10, -0.93), redge=(-0.2, 0.97, 0.1), relb=(-0.9, 0.6, 0.3))


def P(R: Rig) -> dict:
    return dict(rh=R.rh, rup=R.rup, redge=R.redge, lgrip=R.lgrip)


def kreis(name: str, base: Rig, ticks: float, bahn, amp: float = 0.8) -> Clip:
    """Eine Schleife: atmen und dazu ``bahn(a)`` → Versatz der Hände und des Blicks (a läuft von 0 bis 2π)."""
    c = breathe(name, base, ticks, amp=amp, weapon=0.1, weight=0.25)
    n = len(c.frames) - 1
    for i, (_, s) in enumerate(c.frames):
        for k, v in bahn(i / n * math.tau).items():
            s[k] = s[k] + v
    return c


def gaenge() -> list[Clip]:
    out = [breathe("steht", S, 66, amp=0.9, weapon=0.2, weight=0.9)]
    out.append(gait("geht", S, 21, 25, width=1.75, lift=2.0, bob=0.8, sway=0.8, roll=2.6, twist=7, lean=2, carry=0.85))
    out.append(gait("weicht", S, 21, 19, width=1.9, back=True, lift=1.7, bob=0.6, sway=0.6, roll=2.0, twist=4, lean=1, carry=0.5))
    for n, sd in (("links", 1), ("rechts", -1)):
        out.append(gait(n, S, 21, 19, side=sd, width=2.1, lift=1.6, bob=0.5, roll=1.4, twist=2, lean=1.5, carry=0.3))
    eilt = S.but(hipr=(10, 2, 0), belly=(4, 1, 0), chest=(7, 1, 0), look=(-4, 0, 0), lh=(7.6, 8.4, -3.4), lup=(0.1, -0.55, -0.83), lelb=(0.7, 0.2, 0.9), rh=(-7.6, 8.4, -3.4), rup=(-0.1, -0.55, -0.83), relb=(-0.7, 0.2, 0.9))
    out.append(gait("rennt", eilt, 11.5, 44, width=1.8, lift=4.0, bob=1.4, sway=0.6, roll=2.8, twist=11, lean=4, carry=0.9, plant=0.45, float_=1.0))
    angst = eilt.but(hip=(0, 1.2, -0.8), hipr=(16, 1, 0), belly=(6, 0, 0), chest=(10, 0, 0), look=(-12, 0, 0), lh=(7.4, 1.4, -7.4), lup=(0.2, -0.9, -0.3), rh=(-7.4, 1.4, -7.4), rup=(-0.2, -0.9, -0.3))
    out.append(gait("flieht", angst, 9.4, 44, width=1.8, lift=4.8, bob=1.9, sway=1.1, roll=4.4, twist=15, lean=6, carry=0.9, plant=0.40, float_=1.5))
    return out


def herumstehen() -> list[Clip]:
    """Jeder wartet auf seine Weise."""
    out = []
    a = S.but(hipr=(-1, 8, 2), chest=(-2, 4, 0), look=(0, -4, 2), rh=(-6.3, 10.6, -0.2), rup=(0.55, 0.20, -0.81), redge=(0.2, 0.9, 0.3), relb=(-0.99, 0.0, 0.25), lh=(6.3, 10.6, -0.2), lup=(-0.55, 0.20, -0.81), lelb=(0.99, 0.0, 0.25),
              fr=(-2.9, 0.9, 20, 0, 0), fl=(2.7, -0.6, 14, 0, 0))
    out.append(breathe("wartet_huefte", a, 70, amp=1.0, weapon=0.1, weight=0.9))
    b = S.but(hipr=(-2, 0, 0), chest=(-4, 0, 0), look=(2, 5, 0), rh=(-2.2, 11.2, 4.9), rup=(0.86, 0.12, 0.49), redge=(0.1, 0.95, -0.3), relb=(-0.95, 0.1, 0.45), lh=(2.2, 11.8, 5.2), lup=(-0.86, 0.12, 0.49), ledge=(-0.1, 0.95, -0.3), lelb=(0.95, 0.1, 0.45),
              fr=(-2.0, 0.2, 14, 0, 0), fl=(2.0, 0.0, 14, 0, 0))
    out.append(breathe("wartet_ruecken", b, 74, amp=0.9, weapon=0.1, weight=1.0))
    d = S.but(hip=(0.5, 0.1, 0.2), hipr=(0, -7, -2), chest=(-3, -5, 0), look=(1, 6, 0), rh=(3.0, 5.6, -5.3), rup=(0.92, -0.32, -0.22), redge=(0.1, 0.3, -0.95), relb=(-0.95, 0.45, -0.05), lh=(-3.2, 7.0, -6.4), lup=(-0.93, -0.05, -0.36), ledge=(-0.1, 0.3, -0.95),
              lelb=(0.95, 0.5, -0.05), fr=(-2.6, 1.2, 22, 0, 0), fl=(2.4, -0.8, 6, 0, 0))
    out.append(breathe("wartet_arme", d, 72, amp=0.9, weapon=0.1, weight=0.8))
    g = S.but(hip=(-0.6, 0.2, 0.2), hipr=(0, 10, 3), chest=(1, 6, -2), look=(0, -8, 0), rh=(-5.6, 9.4, -4.4), rup=(0.66, 0.05, -0.75), relb=(-0.95, 0.3, 0.2), fr=(-2.2, 0.4, 14, 0, 0), fl=(2.9, -2.2, 20, 0, 0))
    out.append(breathe("wartet_guertel", g, 68, amp=0.9, weapon=0.1, weight=0.8))                  # der Daumen im Gürtel
    return out


def gesten() -> list[Clip]:
    out = []
    c = Clip("schaut", S)
    c.to(8, S.but(chest=(0, -14, 0), look=(-2, -34, 0))).hold(16).to(14, S.but(hipr=(0, 8, 0), chest=(0, 16, 0), look=(-3, 36, 0))).hold(14).to(10, S)
    out.append(c)

    c = Clip("kratzt", S)                                                                    # er kratzt sich am Hinterkopf
    k = S.but(chest=(-1, 4, 0), look=(8, -6, 10), lh=(5.3, -6.6, 0.8), lup=(-0.60, -0.72, 0.34), ledge=(-0.7, 0.3, -0.6), lelb=(0.95, 0.0, -0.3))
    c.to(9, k)
    for _ in range(4):
        c.to(2.2, k.but(lh=(5.0, -7.6, 1.2), look=(9, -6, 11))).to(2.2, k)
    c.hold(3).to(9, S)
    out.append(c)

    c = Clip("streckt", S)                                                                   # die Arme hoch, den Rücken durch
    o = S.but(hip=(0, -0.2, -0.6), hipr=(-4, 0, 0), belly=(-8, 0, 0), chest=(-13, 0, 0), look=(-20, 0, 0), rh=(-6.0, -11.4, 0.6), rup=(0.30, -0.92, 0.25), relb=(-0.95, 0.1, -0.2), lh=(6.0, -11.4, 0.6), lup=(-0.30, -0.92, 0.25), lelb=(0.95, 0.1, -0.2),
              fr=(-2.2, 0.7, 14, 8, 0), fl=(2.2, -0.5, 11, 8, 0))
    c.to(13, o).hold(7, o.but(chest=(-16, 4, 3), rh=(-5.0, -12.0, 1.2))).to(6, S.but(rh=(-9.8, 1.4, -1.0), rup=(-0.5, -0.4, -0.76), lh=(9.8, 1.4, -1.0), lup=(0.5, -0.4, -0.76), chest=(2, 0, 0))).to(8, S)
    out.append(c)

    c = Clip("gaehnt", S)
    m = S.but(hip=(0, 0, -0.2), belly=(-3, 0, 0), chest=(-8, 2, 0), look=(-15, 4, 0), lh=(1.6, -1.8, -6.8), lup=(-0.72, -0.66, -0.20), ledge=(-0.3, 0.1, 0.95), lelb=(0.95, 0.5, 0.0))
    c.to(10, m).hold(13, m.but(look=(-20, 4, 0), chest=(-10, 2, 0))).to(6, m.but(look=(4, 0, 0), chest=(2, 2, 0), lh=(3.4, 1.0, -7.2))).to(8, S)
    out.append(c)

    c = Clip("stirn", S)                                                                     # mit dem Handrücken den Schweiß von der Stirn
    s = S.but(chest=(3, 6, 0), look=(6, 4, 0), lh=(3.8, -5.4, -5.6), lup=(-0.90, -0.40, -0.10), ledge=(0, 0.2, 0.98), lelb=(0.95, 0.1, -0.1))
    c.to(8, s).to(8, s.but(lh=(-1.4, -5.6, -6.0), lup=(-0.95, -0.25, 0.10), look=(7, -5, 0))).to(4, s.but(lh=(-2.6, -1.0, -7.6), look=(8, -4, 0))).to(8, S)
    out.append(c)

    c = Clip("winkt", S)
    w = S.but(chest=(-3, 6, -2), look=(-3, 0, -3), rh=(-9.4, -7.4, -3.2), rup=(-0.12, -0.96, -0.25), redge=(0.1, 0.2, -0.97), relb=(-0.95, 0.5, 0.1))
    c.to(7, w)
    for _ in range(3):
        c.to(3.4, w.but(rh=(-12.2, -5.8, -3.2), rup=(-0.56, -0.80, -0.20))).to(3.4, w.but(rh=(-7.6, -8.2, -3.2), rup=(0.22, -0.95, -0.22)))
    c.to(8, S)
    out.append(c)

    c = Clip("redet_a", S)                                                                   # „Also, hör zu“: die Linke zählt auf
    g = S.but(chest=(0, -6, 0), look=(2, 3, 2), lh=(6.4, 3.8, -9.8), **OFFEN_L)
    c.to(7, g).to(5, g.but(lh=(6.4, 6.0, -10.2), look=(6, 2, 0))).to(5, g.but(lh=(8.0, 2.8, -9.4), chest=(-1, -10, 0), look=(0, 2, -2))).to(6, g.but(lh=(7.2, 5.8, -10.0), look=(6, 0, -3))).to(6, g.but(lh=(10.4, 2.4, -7.4), chest=(-2, -15, 0), look=(0, 8, 3)))
    c.hold(6).to(9, S)
    out.append(c)
    c = Clip("redet_b", S)                                                                   # beide Hände: So groß war der Fisch
    g = S.but(hip=(0, 0.2, 0.2), chest=(2, 0, 0), look=(4, 0, 0), rh=(-3.4, 5.4, -10.4), rup=(0.1, -0.35, -0.93), redge=(-0.96, 0.2, -0.2), relb=(-0.95, 0.5, 0.1), lhold=0.0, lh=(3.4, 5.4, -10.4), lup=(-0.1, -0.35, -0.93), ledge=(0.96, 0.2, -0.2), lelb=(0.95, 0.5, 0.1))
    c.to(7, g).to(7, g.but(rh=(-9.4, 3.6, -7.6), rup=(-0.45, -0.35, -0.82), lh=(9.4, 3.6, -7.6), lup=(0.45, -0.35, -0.82), chest=(-5, 0, 0), look=(-6, 0, 5)), "out").hold(5)
    c.to(4, g.but(rh=(-8.6, 4.8, -8.4), lh=(8.6, 4.8, -8.4), look=(4, 0, 4))).to(4, g.but(rh=(-9.6, 3.6, -7.6), lh=(9.6, 3.6, -7.6), chest=(-5, 0, 0), look=(-4, 0, 4))).to(9, S)
    out.append(c)
    c = Clip("redet_c", S)                                                                   # „Was soll man machen?“ – er zuckt die Schultern
    g = S.but(hip=(0, -0.2, 0.3), chest=(-3, 0, 0), look=(2, 0, 9), rh=(-8.6, 7.0, -5.8), lh=(8.6, 7.0, -5.8), **OFFEN_L, **OFFEN_R)
    c.to(7, g).to(6, g.but(rh=(-9.6, 5.6, -5.0), lh=(9.6, 5.6, -5.0), look=(-4, 0, -8), chest=(-6, 0, 0))).hold(6).to(6, g.but(look=(5, -7, 0))).to(9, S)
    out.append(c)
    c = Clip("zeigt", S)                                                                     # dort hinten muss es sein
    z = S.but(hipr=(0, -10, 0), chest=(-2, -24, 0), look=(-4, -24, 0), lh=(9.4, -0.6, -11.0), lup=(0.42, -0.30, -0.86), ledge=(0.1, 0.95, -0.3), lelb=(0.8, 0.6, 0.2))
    c.to(8, z, "out").hold(4).to(3, z.but(lh=(9.0, 0.4, -10.4))).to(3, z).hold(7).to(5, z.but(look=(0, 10, 0), chest=(-1, -8, 0))).to(8, S)
    out.append(c)
    c = Clip("nickt", S)
    c.to(4, S.but(look=(14, 0, 0), chest=(4, 3, 0))).to(4, S.but(look=(-2, 0, 0))).to(4, S.but(look=(12, 0, 0), chest=(3, 3, 0))).to(6, S)
    out.append(c)
    c = Clip("lacht", S)                                                                     # er hält sich den Bauch
    h = S.but(hip=(0, 0.3, 0.6), belly=(-4, 0, 0), chest=(-10, 3, 0), look=(-18, 0, 4), lh=(1.8, 9.2, -6.0), lup=(-0.90, 0.05, -0.42), ledge=(-0.1, 0.2, -0.97), lelb=(0.95, 0.4, 0.2), rh=(-9.0, 9.6, -2.4), rup=(-0.3, 0.1, -0.95))
    c.to(6, h)
    for _ in range(4):
        c.to(2.4, h.but(belly=(1, 0, 0), chest=(-4, 3, 0), look=(-12, 0, 4))).to(2.4, h)
    c.to(9, S)
    out.append(c)
    c = Clip("zaehlt", S)                                                                    # Münzen in der Linken, mit der Rechten Stück für Stück
    g = S.but(chest=(5, 2, 0), look=(20, 6, 0), lh=(3.0, 6.6, -9.4), lhold=0.0, lup=(-0.55, 0.15, -0.82), ledge=(0.1, 0.97, 0.2), lelb=(0.95, 0.5, 0.2), rh=(-0.6, 4.8, -10.0), rup=(0.55, 0.50, -0.67), redge=(0.2, 0.6, 0.7), relb=(-0.95, 0.4, 0.1))
    c.to(8, g)
    for i in range(5):
        c.to(2.6, g.but(rh=(0.4, 5.9, -10.0))).to(3.0, g.but(rh=(-2.4, 3.8, -9.4), look=(20, 3, 0)))
    c.to(5, S.but(chest=(0, 2, 0), look=(0, 0, 0), lh=(4.4, 7.4, -7.0), lup=(-0.4, 0.0, -0.9), rh=(-5.0, 7.0, -7.0), rup=(0.3, 0, -0.95))).to(8, S)
    out.append(c)
    c = Clip("erschrickt", S)
    up = S.but(hip=(0, 1.6, 2.4), hipr=(-10, 12, 0), belly=(-6, 4, 0), chest=(-10, 10, 0), look=(-6, -14, 6), rh=(-6.6, -0.8, -7.4), rup=(-0.30, -0.95, 0.0), redge=(0, 0.1, -0.99), relb=(-0.9, 0.7, 0.2), lh=(6.8, -1.6, -7.8), lup=(0.2, -0.95, -0.2), ledge=(0, 0.2, -0.97),
               lelb=(0.9, 0.7, 0.2), fr=(-2.6, 4.6, 24, 0, 0), fl=(2.6, 0.4, 8, 0, 0))
    c.to(4, up, "out").hold(5).to(4, up.but(look=(-4, 12, -4))).hold(4).to(10, S)
    out.append(c)
    return out


def handwerk() -> list[Clip]:
    out = []
    # ---- Hammer: Baumeister, Schmiede, Steinmetz
    W = S.but(hip=(0, 0.6, 0.3), hipr=(3, 14, 0), belly=(2, 4, 0), chest=(5, 8, 0), look=(12, -4, 0), rh=(-7.0, 5.4, -7.0), rup=(-0.08, -0.72, -0.69), redge=(0, 0.69, -0.72), relb=(-0.9, 0.4, 0.3), lh=(4.0, 8.2, -8.6), lup=(-0.50, 0.25, -0.83), ledge=(0, 0.95, 0.3),
              lelb=(0.95, 0.4, 0.2), fr=(-2.6, 1.8, 18, 0, 0), fl=(2.5, -2.0, 6, 0, 0))
    out.append(breathe("werkt_hammer", W, 44, amp=0.9, weapon=0.5, weight=0.5))
    auf = W.but(hip=(0, 0.1, 0.5), hipr=(-1, 18, 0), chest=(-4, 14, 0), look=(10, -8, 0), rh=(-8.6, -4.8, -2.6), rup=(-0.14, -0.58, 0.80), redge=(0, -0.81, -0.59), relb=(-0.95, 0.1, 0.1))
    zu = W.but(hip=(0, 1.6, -0.4), hipr=(9, 6, 0), belly=(5, 0, 0), chest=(12, 0, 0), look=(20, 0, 0), rh=(-4.8, 7.4, -11.2), rup=(0.10, -0.10, -0.99), redge=(0, 0.99, -0.10), relb=(-0.9, 0.3, 0.2))
    c = Clip("haemmert", W)
    c.to(5, auf).hold(0.5).through(3, [(0.5, dict(rh=(-7.0, -2.0, -9.6), rup=(0, -0.95, -0.31), redge=(0, 0.31, -0.95))), (1.0, P(zu))], zu).mark("hit", c.t - 0.5).to(2.4, zu.but(rh=(-5.0, 5.6, -10.8), rup=(0.08, -0.34, -0.94), redge=(0, 0.94, -0.34)), "out").to(6, W)
    out.append(c)
    # ---- langer Stiel, beide Hände: Hacke und Heugabel
    F = S.but(hip=(0, 0.8, 0.5), hipr=(6, 20, 0), belly=(4, 4, 0), chest=(7, 10, 0), look=(14, -10, 0), rh=(-6.4, 8.6, -4.4), rup=(0.24, 0.34, -0.91), redge=(0, 0.94, 0.35), relb=(-0.9, 0.3, 0.5), lhold=1.0, lgrip=8.0, lelb=(0.9, 0.5, 0.2), fr=(-2.8, 2.6, 24, 0, 0), fl=(2.6, -3.0, 4, 0, 0))
    out.append(breathe("werkt_feld", F, 50, amp=0.9, weapon=0.3, weight=0.6))
    hoch = F.but(hip=(0, 0.0, 0.7), hipr=(-1, 24, 0), belly=(0, 4, 0), chest=(-4, 14, 0), look=(8, -12, 0), rh=(-6.8, 3.6, -5.0), rup=(0.18, -0.66, -0.73), redge=(0, 0.74, -0.67), lgrip=7.0)
    tief = F.but(hip=(0, 2.0, -0.4), hipr=(14, 14, 0), belly=(8, 0, 0), chest=(14, 4, 0), look=(24, -6, 0), rh=(-5.6, 9.0, -6.6), rup=(0.16, 0.52, -0.84), redge=(0, 0.85, 0.53), lgrip=8.6)
    c = Clip("hackt", F)
    c.to(7, hoch).hold(0.5).to(3.4, tief, "strike").mark("hit", c.t - 0.5).hold(1.0).to(5, tief.but(hip=(0, 1.6, 0.6), rh=(-6.2, 9.0, -4.0), rup=(0.20, 0.46, -0.86))).to(6, F)      # er zieht die Erde zu sich
    out.append(c)
    # ---- Spitzhacke
    K = S.but(hip=(0, 0.8, 0.4), hipr=(4, 16, 0), belly=(2, 4, 0), chest=(5, 8, 0), look=(4, -6, 0), rh=(-5.4, 6.6, -7.2), rup=(0.34, -0.78, -0.52), redge=(0.1, 0.5, -0.85), relb=(-0.9, 0.4, 0.3), lhold=1.0, lgrip=-6.4, lelb=(0.9, 0.3, 0.4), fr=(-2.9, 2.6, 24, 0, 0), fl=(2.7, -3.0, 4, 0, 0))
    out.append(breathe("werkt_hacke", K, 48, amp=1.0, weapon=0.4, weight=0.6))
    auf = K.but(hip=(0, 0.0, 1.0), hipr=(-4, 22, 0), belly=(-4, 4, 0), chest=(-9, 16, 0), look=(2, -12, 0), rh=(-6.2, -3.6, -3.6), rup=(-0.05, -0.62, 0.78), redge=(0, -0.78, -0.62), relb=(-0.95, 0.1, 0.0), lgrip=-5.4, lelb=(0.95, 0.3, 0.0))
    zu = K.but(hip=(0, 1.8, -1.4), hipr=(10, 6, 0), belly=(6, 0, 0), chest=(12, 0, 0), look=(6, 0, 0), rh=(-3.8, 3.0, -11.4), rup=(0.06, -0.20, -0.98), redge=(0, 0.98, -0.20), relb=(-0.9, 0.4, 0.2), lgrip=-5.8, fl=(2.7, -4.4, 2, 0, 0))
    c = Clip("pickt", K)
    c.to(7.5, auf).hold(0.5).through(3.4, [(0.5, dict(rh=(-5.0, -2.6, -9.8), rup=(0, -0.97, -0.24), redge=(0, 0.24, -0.97))), (1.0, P(zu))], zu).mark("hit", c.t - 0.5).to(2.2, zu.but(rh=(-4.0, 1.8, -10.6), rup=(0.06, -0.38, -0.92), redge=(0, 0.92, -0.38)), "out").to(7, K)
    out.append(c)
    # ---- Axt an den Stamm: quer, aus der Hüfte
    H = S.but(hip=(0, 1.0, 0.3), hipr=(4, 24, 0), belly=(3, 8, 0), chest=(5, 14, 0), look=(4, -8, 0), rh=(-6.6, 6.4, -6.0), rup=(0.34, -0.66, -0.67), redge=(0.6, 0.55, -0.3), relb=(-0.9, 0.3, 0.4), lhold=1.0, lgrip=-5.6, lelb=(0.9, 0.3, 0.4), fr=(-3.0, 3.0, 28, 0, 0), fl=(2.8, -3.0, 4, 0, 0))
    out.append(breathe("werkt_axt", H, 48, amp=1.0, weapon=0.4, weight=0.6))
    hin = H.but(hip=(-0.6, 0.8, 1.0), hipr=(2, 46, 0), belly=(0, 14, 0), chest=(0, 30, -3), look=(4, -38, 0), rh=(-10.6, 1.8, 0.4), rup=(-0.52, -0.62, 0.58), redge=(-0.50, -0.30, -0.80), relb=(-0.6, 0.0, 0.8), lgrip=-5.0, lelb=(0.6, 0.6, -0.2))
    her = H.but(hip=(0.2, 1.8, -1.0), hipr=(8, 2, 0), belly=(4, -4, 0), chest=(8, -8, 2), look=(6, 4, 0), rh=(-2.6, 5.0, -11.4), rup=(0.34, -0.06, -0.94), redge=(0.94, 0.05, 0.34), relb=(-0.9, 0.4, 0.2), lgrip=-5.4)
    c = Clip("faellt_holz", H)
    c.to(8, hin).hold(0.5).through(3.8, CUT, her).mark("hit", c.t - 0.8).hold(1.2).to(4, her.but(rh=(-3.8, 5.4, -10.0), rup=(0.18, -0.20, -0.96))).to(7, H)
    out.append(c)
    # ---- am Brett: Fleischer, Koch
    B = S.but(hip=(0, 0.5, 0.0), hipr=(6, 2, 0), belly=(4, 0, 0), chest=(8, 2, 0), look=(20, 2, 0), rh=(-4.2, 6.0, -9.2), rup=(0.34, -0.10, -0.93), redge=(0, 1, -0.1), relb=(-0.95, 0.3, 0.2), lh=(3.6, 7.8, -9.0), lup=(-0.70, 0.35, -0.62), ledge=(0, 0.9, 0.4), lelb=(0.95, 0.3, 0.2),
              fr=(-2.3, 0.6, 12, 0, 0), fl=(2.3, -0.8, 8, 0, 0))
    out.append(breathe("werkt_brett", B, 52, amp=0.8, weapon=0.2, weight=0.4))
    c = Clip("schneidet", B)
    auf = B.but(rh=(-4.8, 1.0, -8.8), rup=(0.20, -0.72, -0.66), redge=(0, 0.66, -0.75), chest=(4, 6, 0))
    zu = B.but(rh=(-3.8, 7.0, -9.6), rup=(0.34, 0.02, -0.94), chest=(10, 0, 0))
    c.to(4, auf).to(2.2, zu, "strike").mark("hit", c.t - 0.3).hold(0.8).to(2.6, auf.but(rh=(-4.6, 3.0, -8.8))).to(2, zu.but(lh=(4.2, 7.8, -9.0)), "strike").hold(0.6).to(5, B)
    out.append(c)
    c = Clip("knetet", B)                                                                    # Teig: schieben, falten, schlagen
    vor = B.but(hip=(0, 1.0, -0.8), hipr=(12, 0, 0), chest=(14, 0, 0), look=(22, 0, 0), rh=(-3.4, 8.4, -11.2), rup=(0.2, 0.45, -0.87), lh=(3.4, 8.4, -11.2), lup=(-0.2, 0.45, -0.87), ledge=(0, 0.87, 0.45))
    zur = B.but(hip=(0, 0.3, 0.4), chest=(6, 0, 0), rh=(-3.6, 7.4, -7.8), rup=(0.3, 0.1, -0.95), lh=(3.6, 7.4, -7.8), lup=(-0.3, 0.1, -0.95))
    c.to(4, zur).to(5, vor).mark("hit", c.t - 1).to(4, zur.but(rh=(-3.2, 6.2, -8.0), lh=(3.2, 6.2, -8.0))).to(5, vor.but(chest=(14, 6, 0))).to(5, B)
    out.append(c)
    # ---- Feder und Papier
    f = S.but(hip=(0, 0.1, 0.1), chest=(6, 4, 0), look=(20, 8, 0), rh=(-0.6, 5.8, -9.4), rup=(-0.30, -0.80, 0.52), redge=(0.1, 0.5, 0.85), relb=(-0.95, 0.3, 0.2), lh=(4.0, 7.4, -9.2), lup=(-0.72, -0.12, -0.68), ledge=(0, 0.95, -0.3), lelb=(0.95, 0.4, 0.2))
    out.append(kreis("werkt_feder", f, 48, lambda a: {"rh": (1.1 * math.sin(a) + 0.35 * math.sin(7 * a), 0.25 * math.sin(6 * a), 0.3 * math.cos(3 * a)), "look": (0, 3 * math.sin(a), 0)}, 0.5))
    c = Clip("schreibt", f)
    for i in range(4):
        c.to(2.4, f.but(rh=(0.9 - 0.2 * i, 6.3, -9.6))).to(2.4, f.but(rh=(-0.9, 5.5 + 0.1 * i, -9.2)))
    c.mark("hit", 4).to(4, f)
    out.append(c)
    # ---- der Krug und das Tuch
    k = S.but(chest=(4, 3, 0), look=(16, 2, 0), rh=(-2.6, 5.6, -8.8), rup=(0.05, -0.99, -0.10), redge=(-0.9, 0, -0.4), relb=(-0.95, 0.4, 0.2), lh=(2.6, 4.4, -9.0), lup=(-0.80, 0.10, -0.59), ledge=(-0.1, 0.3, -0.95), lelb=(0.95, 0.4, 0.2))
    out.append(kreis("werkt_krug", k, 34, lambda a: {"lh": (0.9 * math.sin(2 * a), 0.9 * math.cos(2 * a), -0.3 * math.cos(2 * a)), "rh": (-0.2 * math.sin(2 * a), 0, 0), "look": (0, 4 * math.sin(a), 0)}, 0.6))
    c = Clip("schenkt", k)                                                                   # der Krug geht über den Tresen
    c.to(6, k.but(hip=(0, 0.6, -0.8), hipr=(6, 0, 0), chest=(8, 10, 0), look=(4, 0, 0), rh=(-3.0, 4.6, -12.4), rup=(0, -0.98, -0.2), lh=(5.0, 8.6, -6.0), lup=(0, 0, -1))).mark("hit").hold(6).to(8, k)
    out.append(c)
    # ---- was man vor der Brust in beiden Händen wendet: Leder, Pfeile, Tränke
    n_ = S.but(chest=(6, 2, 0), look=(20, 2, 0), rh=(-2.8, 6.2, -8.6), rup=(0.55, -0.55, -0.62), redge=(0, 0.6, -0.8), relb=(-0.95, 0.4, 0.2), lh=(2.8, 6.8, -8.6), lup=(-0.55, -0.20, -0.81), ledge=(0, 0.9, -0.3), lelb=(0.95, 0.4, 0.2))
    out.append(kreis("werkt_hand", n_, 40, lambda a: {"rh": (0.5 * math.sin(a), 0.5 * math.sin(2 * a), 0), "lh": (-0.5 * math.sin(a), 0.5 * math.cos(2 * a), 0), "look": (0, 4 * math.sin(a), 0)}, 0.6))
    c = Clip("werkelt", n_)
    c.to(4, n_.but(rh=(-3.8, 4.4, -8.4), lh=(3.4, 7.6, -8.8))).to(3, n_.but(rh=(-1.8, 7.2, -9.0), lh=(2.2, 7.0, -9.0)), "strike").mark("hit").to(3, n_.but(rh=(-3.4, 5.0, -8.6))).to(4, n_)
    out.append(c)
    # ---- Glas blasen: das Rohr an den Lippen, die Backen voll, das Rohr dreht sich
    g = S.but(hip=(0, 0.2, 0.6), hipr=(-2, 8, 0), belly=(-2, 2, 0), chest=(-4, 4, 0), look=(10, -2, 0), rh=(-1.6, 2.2, -9.4), rup=(0.10, 0.58, -0.81), redge=(0, -0.8, -0.58), relb=(-0.95, 0.6, 0.1), lhold=1.0, lgrip=5.2, lelb=(0.95, 0.5, 0.1), fr=(-2.8, 2.0, 20, 0, 0), fl=(2.6, -2.0, 6, 0, 0))
    out.append(breathe("werkt_glas", g, 46, amp=2.0, weapon=0.3, weight=0.4))
    c = Clip("blaest_glas", g)
    c.to(6, g.but(chest=(-9, 4, 0), look=(7, -2, 0), rh=(-1.6, 1.4, -9.2))).to(10, g.but(belly=(4, 0, 0), chest=(5, 4, 0), look=(14, -2, 0), rh=(-1.6, 2.8, -9.8))).mark("hit", 9).to(6, g)
    out.append(c)
    # ---- Angel
    a = S.but(hipr=(-1, 10, 0), chest=(-1, 6, 0), look=(10, -4, 0), rh=(-5.6, 8.0, -7.6), rup=(0.10, -0.66, -0.74), redge=(0, 0.74, -0.66), relb=(-0.9, 0.3, 0.4), lh=(4.6, 9.8, -6.4), lup=(-0.55, 0.10, -0.83), lelb=(0.95, 0.3, 0.3), fr=(-2.6, 1.6, 20, 0, 0), fl=(2.5, -1.4, 8, 0, 0))
    out.append(breathe("werkt_angel", a, 64, amp=0.9, weapon=0.6, weight=0.8))
    c = Clip("wirft_aus", a)
    c.to(8, a.but(chest=(-8, 18, 0), look=(0, -8, 0), rh=(-8.6, -3.4, -0.6), rup=(-0.16, -0.52, 0.84), redge=(0, -0.84, -0.52), relb=(-0.9, 0.0, 0.3))).to(4, a.but(hip=(0, 0.6, -0.8), chest=(8, -4, 0), rh=(-5.0, 3.0, -11.6), rup=(0.06, -0.34, -0.94), redge=(0, 0.94, -0.34)), "strike").mark("hit")
    c.hold(4).to(9, a)
    out.append(c)
    # ---- auf den Stab gestützt
    t = S.but(hip=(-0.5, 0.3, 0.1), hipr=(1, 8, 3), chest=(3, 6, -3), look=(1, -5, 2), rh=(-7.8, 4.4, -6.2), rup=(0.03, -1.0, -0.05), redge=(0, 0.05, -1), relb=(-0.95, 0.45, 0.2), lh=(-5.4, 8.6, -6.6), lup=(-0.85, -0.10, -0.50), ledge=(0, 0.4, -0.9), lelb=(0.95, 0.4, 0.0),
              fr=(-2.4, 0.6, 16, 0, 0), fl=(2.9, 1.4, 22, 18, 0))
    out.append(breathe("werkt_stab", t, 72, amp=0.9, weapon=0.05, weight=0.3))
    st = S.but(rh=(-8.4, 5.4, -5.0), rup=(0.02, -1.0, -0.02), redge=(0, 0.02, -1), relb=(-0.95, 0.4, 0.3))
    out.append(breathe("steht_stab", st, 66, amp=0.9, weapon=0.05, weight=0.6))
    out.append(gait("geht_stab", st, 22, 25, width=1.75, lift=2.0, bob=0.8, sway=0.8, roll=2.6, twist=5, lean=2, carry=0.25))
    c = Clip("weist", st)                                                                    # er hebt den Stab und zeigt der Herde den Weg
    c.to(8, st.but(chest=(-3, 8, 0), rh=(-9.0, 0.6, -7.6), rup=(0.0, -0.92, -0.38), look=(0, 4, 0))).mark("hit").hold(6).to(9, st)
    out.append(c)
    # ---- fegen
    b = S.but(hip=(0, 0.6, 0.2), hipr=(5, 10, 0), belly=(3, 2, 0), chest=(6, 6, 0), look=(18, 0, 0), rh=(-4.8, 9.4, -7.6), rup=(0.30, -0.84, 0.45), redge=(0, 0.45, 0.84), relb=(-0.9, 0.3, 0.4), lhold=1.0, lgrip=6.4, lelb=(0.95, 0.3, 0.2), fr=(-2.6, 1.6, 18, 0, 0), fl=(2.5, -1.8, 6, 0, 0))
    out.append(kreis("werkt_besen", b, 26, lambda a: {"rh": (2.0 * math.sin(a), 0.3 * math.cos(2 * a), -0.8 * math.sin(a)), "chest": (0, -6 * math.sin(a), 0), "hipr": (0, -3 * math.sin(a), 0)}, 0.6))
    # ---- tragen
    l_ = S.but(hip=(0, 0.1, 0.4), chest=(-3, 0, 0), look=(4, 0, 0), rh=(-3.2, 7.6, -8.2), rup=(0.30, -0.92, -0.25), redge=(0.2, 0.2, -0.96), relb=(-0.95, 0.4, 0.2), lh=(3.4, 8.2, -8.2), lup=(-0.75, 0.05, -0.66), ledge=(0, 0.95, 0.1), lelb=(0.95, 0.4, 0.2))
    out.append(breathe("traegt", l_, 62, amp=0.8, weapon=0.1, weight=0.7))
    out.append(gait("traegt_geht", l_, 20, 23, width=1.75, lift=1.9, bob=0.8, sway=0.7, roll=2.2, twist=3, lean=1, carry=0.12))
    # ---- bücken: ernten, säen, aufheben, streicheln
    c = Clip("erntet", S)
    u = S.but(hip=(0, 7.0, 1.0), hipr=(20, 0, 0), belly=(10, 0, 0), chest=(18, 0, 0), look=(26, 0, 0), rh=(-3.4, 18.4, -9.4), rup=(0.1, 0.86, -0.50), redge=(0, -0.5, -0.86), relb=(-0.95, 0.1, 0.2), lh=(3.4, 18.0, -9.6), lup=(-0.1, 0.86, -0.50), ledge=(0, -0.5, -0.86), lelb=(0.95, 0.1, 0.2),
              fr=(-2.6, 5.6, 10, 50, 0), fl=(2.8, -4.0, 6, 0, 0))
    c.to(9, u).mark("hit").to(3, u.but(rh=(-2.2, 17.6, -9.8), lh=(2.2, 17.2, -10.0))).to(3, u).to(4, u.but(rh=(-3.4, 15.6, -8.2), chest=(14, 4, 0))).to(8, S.but(chest=(3, 0, 0), look=(12, 0, 0), rh=(-4.0, 7.4, -7.6), rup=(0.3, -0.4, -0.86), lh=(4.0, 7.4, -7.6), lup=(-0.3, -0.4, -0.86))).to(6, S)
    out.append(c)
    return out


def vor_der_brust() -> Rig:
    """So trägt man etwas vor sich her."""
    return S.but(hip=(0, 0.1, 0.4), chest=(-3, 0, 0), look=(4, 0, 0), rh=(-3.2, 7.6, -8.2), rup=(0.30, -0.92, -0.25), redge=(0.2, 0.2, -0.96), relb=(-0.95, 0.4, 0.2))


def genuss() -> list[Clip]:
    """Sitzen, essen, trinken; beten und segnen; Aufruhr."""
    out = []
    sitz = Rig(hip=(0, 6.2, 1.4), hipr=(-2, 0, 0), belly=(3, 0, 0), chest=(4, 0, 0), look=(4, 0, 0), rh=(-5.0, 11.6, -5.6), rup=(0.25, 0.20, -0.95), redge=(0, 0.95, 0.2), relb=(-0.95, 0.2, 0.4), lhold=0.0, lh=(5.0, 11.6, -5.6), lup=(-0.25, 0.20, -0.95), ledge=(0, 0.95, 0.2),
               lelb=(0.95, 0.2, 0.4), fr=(-2.4, -6.0, 10, 0, 0), fl=(2.4, -5.4, 8, 0, 0))
    out.append(breathe("sitzt_da", sitz, 70, amp=0.9, weapon=0.1, weight=0.3))
    # am Lagerfeuer auf dem Boden, die Knie angezogen, die Unterarme darauf
    boden = Rig(hip=(0, 10.3, 3.4), hipr=(-4, 0, 0), belly=(8, 0, 0), chest=(12, 0, 0), look=(-6, 0, 0), rh=(-3.4, 15.0, -6.6), rup=(0.50, 0.35, -0.79), redge=(0, 0.91, 0.4), relb=(-0.95, 0.1, 0.3), lhold=0.0,
                lh=(3.4, 15.4, -6.4), lup=(-0.60, 0.35, -0.72), ledge=(0, 0.87, 0.48), lelb=(0.95, 0.1, 0.3), fr=(-2.7, -4.8, 12, 0, 0), fl=(2.9, -5.6, 10, 0, 0))
    out.append(breathe("sitzt_boden", boden, 74, amp=0.9, weapon=0.1, weight=0.3))
    # mit Krug oder Brot in der Hand: im Stehen vor der Brust, im Sitzen auf dem Knie
    krug = sitz.but(rh=(-3.4, 9.6, -8.2), rup=(0.16, -0.98, -0.12), redge=(0.2, 0.1, -0.97), relb=(-0.95, 0.4, 0.2), look=(6, 0, 0))
    out.append(breathe("sitzt_krug", krug, 66, amp=0.9, weapon=0.1, weight=0.3))
    for name, R in (("trinkt", vor_der_brust()), ("trinkt_sitzend", krug)):
        y = 0.0 if R is not krug else 6.0
        c = Clip(name, R)
        m = R.but(chest=(R.chest[0] - 7, 0, 0), look=(-16, 0, 0), rh=(-2.2, -1.6 + y, -7.8), rup=(0.10, -0.80, 0.59), redge=(-0.95, 0, -0.2), relb=(-0.95, 0.6, 0.0))
        c.to(8, m.but(look=(-4, 0, 0), rup=(0.05, -0.99, 0.05), chest=(R.chest[0] - 2, 0, 0), rh=(-2.2, -0.8 + y, -8.2))).to(5, m).hold(10, m.but(look=(-22, 0, 0), rup=(0.10, -0.60, 0.79))).to(5, m.but(look=(0, 0, 0), rup=(0.05, -0.99, 0), chest=(R.chest[0], 0, 0), rh=(-3.0, 1.4 + y, -8.6))).to(9, R)
        out.append(c)
        c = Clip(name.replace("trinkt", "isst"), R)
        m = R.but(chest=(R.chest[0] + 2, 0, 0), look=(6, 0, 0), rh=(-1.8, -0.6 + y, -7.6), rup=(0.55, -0.72, 0.42), redge=(0, 0.2, -0.95), relb=(-0.95, 0.6, 0.0))
        c.to(7, m)
        for _ in range(3):
            c.to(2.6, m.but(look=(11, 0, 0), rh=(-1.8, 0.2 + y, -7.8))).to(2.6, m)
        c.to(8, R)
        out.append(c)
    b = S.but(hip=(0, 0.2, 0.3), chest=(6, 0, 0), look=(20, 0, 0), rh=(-0.7, 5.0, -8.2), rup=(0.10, -0.92, -0.37), redge=(1, 0, 0), relb=(-0.95, 0.5, 0.1), lh=(0.7, 5.0, -8.2), lup=(-0.10, -0.92, -0.37), ledge=(-1, 0, 0), lelb=(0.95, 0.5, 0.1))
    out.append(breathe("betet", b, 76, amp=0.8, weapon=0.1, weight=0.3))
    s = S.but(hip=(0, -0.1, 0.2), belly=(-3, 0, 0), chest=(-8, 0, 0), look=(-9, 0, 0), rh=(-10.4, -5.4, -4.6), rup=(-0.34, -0.90, -0.26), redge=(0.3, 0.2, -0.93), relb=(-0.95, 0.5, 0.1), lh=(10.4, -5.4, -4.6), lup=(0.34, -0.90, -0.26), ledge=(-0.3, 0.2, -0.93), lelb=(0.95, 0.5, 0.1))
    out.append(breathe("segnet", s, 60, amp=1.2, weapon=0.5, weight=0.3))
    d = S.but(hip=(0, 0.2, -0.3), hipr=(4, 10, 0), chest=(-4, 8, 0), look=(-6, -4, 0), rh=(-9.0, -7.0, -3.6), rup=(-0.14, -0.96, -0.22), redge=(0.1, 0.2, -0.97), relb=(-0.95, 0.2, 0.0), lh=(6.8, 1.6, -9.4), lup=(-0.10, -0.80, -0.59), ledge=(0, 0.6, -0.8), lelb=(0.9, 0.5, 0.2),
              fr=(-2.8, 2.2, 22, 0, 0), fl=(2.6, -2.6, 6, 0, 0))
    out.append(kreis("droht", d, 22, lambda a: {"rh": (0, 2.6 * math.sin(a), -1.2 * math.sin(a)), "lh": (0, -1.6 * math.sin(a), 0), "hip": (0, 0.5 * math.sin(a), 0), "chest": (4 * math.sin(a), 0, 0)}, 1.2))
    zu = d.but(hip=(0, 2.0, -1.8), hipr=(11, -6, 0), belly=(5, 0, 0), chest=(10, -8, 0), look=(4, 0, 0), rh=(-4.2, 5.6, -12.0), rup=(0.10, -0.10, -0.99), redge=(0, 0.99, -0.1), lh=(8.6, 6.6, -3.0), lup=(0.1, 0, -0.99), fl=(2.6, -5.2, 4, 0, 0))
    c = Clip("hieb", d)
    c.to(5, d.but(hip=(0, 0.0, 0.8), chest=(-11, 16, 0), rh=(-9.4, -7.4, 0.2), rup=(-0.16, -0.60, 0.78), redge=(0, -0.79, -0.61), relb=(-0.9, -0.1, 0.2))).hold(0.5)
    c.through(3.6, [(0.5, dict(rh=(-7.2, -3.6, -10.0), rup=(0, -0.95, -0.31), redge=(0, 0.31, -0.95))), (1.0, P(zu))], zu, go=6, step=(0.0, 0.8)).mark("hit", c.t - 1.0).hold(1.5).through(8, [LIFT, (1.0, P(d))], d, ease="io")
    out.append(c)
    return out


def schlafen() -> list[Clip]:
    """Auf dem Rücken im Bett (gezeichnet wird er gelegt): eine Hand auf dem Bauch oder beide gefaltet, der Kopf zur Seite gesunken, tiefe, langsame Atemzüge."""
    lang = Rig(hip=(0, 0, 0), hipr=(0, 0, 0), belly=(1, 0, 0), chest=(1, 0, 0), fr=(-2.0, 0.1, 9, 0, 0), fl=(2.0, 0.1, 7, 0, 0), lhold=0.0,
               rh=(-6.3, 12.3, -0.9), rup=(0.10, -0.05, -0.99), redge=(0.1, 0.99, 0.0), relb=(-0.9, 0.2, 0.5),
               lh=(0.9, 8.4, -4.3), lup=(0.15, -0.97, -0.20), ledge=(-0.97, -0.05, 0.1), lelb=(0.95, 0.45, 0.1))
    zu = lang.but(look=(3, -13, 0), rh=(-0.8, 7.9, -4.5), rup=(-0.15, -0.97, -0.20), redge=(0.97, -0.05, 0.1), relb=(-0.95, 0.45, 0.1), lh=(1.0, 6.3, -4.9), lup=(0.15, -0.97, -0.15))
    return [breathe("schlaeft", lang.but(look=(3, 17, 0)), 92, amp=1.7, weapon=0.0, weight=0.0), breathe("schlaeft2", zu, 84, amp=1.7, weapon=0.0, weight=0.0)]


def fest() -> list[Clip]:
    """Am Straßenrand, wenn der Triumphzug vorbeikommt: die Arme hoch und hüpfen, klatschen, hoch winken, Blumen aus dem Korb werfen (alles Schleifen)."""
    out = []
    hoch = S.but(hip=(0, -0.3, 0), hipr=(-2, 0, 0), belly=(-4, 0, 0), chest=(-8, 0, 0), look=(-12, 0, 0), rh=(-7.4, -15.6, -1.6), rup=(-0.12, -0.98, -0.12), redge=(0.1, 0.1, -0.98),
                 relb=(-0.95, 0.2, 0.1), lh=(7.4, -15.6, -1.6), lup=(0.12, -0.98, -0.12), ledge=(-0.1, 0.1, -0.98), lelb=(0.95, 0.2, 0.1))
    tief = hoch.but(hip=(0, 1.3, 0.5), hipr=(5, 0, 0), belly=(3, 0, 0), chest=(2, 0, 0), look=(-4, 0, 0), rh=(-9.2, -8.8, -4.2), lh=(9.2, -8.8, -4.2))
    c = Clip("jubelt", tief.but(chest=(2, 4, 0)), loop=True)
    for s in (4, -4):
        c.to(5.5, hoch.but(chest=(-8, s, 0), look=(-12, s, s * 0.6)), "out", air=1.5).to(5.5, tief.but(chest=(2, -s, 0)))
    out.append(c)
    auf = S.but(hip=(0, 0.2, 0.2), chest=(1, 0, 0), look=(-3, 0, 0), rh=(-4.4, 2.6, -8.8), rup=(0.10, -0.52, -0.85), redge=(0.96, 0.15, 0.0), relb=(-0.95, 0.5, 0.1),
                lh=(4.4, 2.6, -8.8), lup=(-0.10, -0.52, -0.85), ledge=(-0.96, 0.15, 0.0), lelb=(0.95, 0.5, 0.1))
    zu = auf.but(hip=(0, 0.5, 0.1), chest=(3, 0, 0), look=(1, 0, 0), rh=(-0.9, 1.9, -9.6), lh=(0.9, 2.3, -9.6))
    c = Clip("klatscht", auf, loop=True)
    for s in (3, -3):
        c.to(2.4, zu.but(look=(1, s, 0)), "strike").mark("hit", c.t - 0.3).hold(0.5).to(4.1, auf.but(look=(-3, 0, 0)))
    out.append(c)
    w = S.but(hip=(-0.4, 0.1, 0), chest=(-5, 8, -3), look=(-8, 0, -3), rh=(-8.6, -14.6, -2.2), rup=(-0.10, -0.97, -0.20), redge=(0.1, 0.2, -0.97), relb=(-0.95, 0.4, 0.1),
              lh=(6.3, 10.6, -0.2), lup=(-0.55, 0.20, -0.81), ledge=(-0.2, 0.9, 0.3), lelb=(0.99, 0.0, 0.25))
    c = Clip("winkt_hoch", w, loop=True)
    for _ in range(2):
        c.to(4.2, w.but(rh=(-13.2, -12.0, -2.2), rup=(-0.55, -0.82, -0.16), chest=(-5, 5, -5))).to(4.2, w)
    out.append(c)
    korb = S.but(hip=(0.3, 0.3, 0.2), chest=(3, -4, 0), look=(8, 8, 0), lh=(6.0, 8.6, -5.2), lup=(-0.30, 0.10, -0.95), ledge=(0.1, 0.99, 0.1), lelb=(0.95, 0.5, 0.2),
                 rh=(3.2, 7.4, -7.4), rup=(0.66, 0.42, -0.62), redge=(0.3, -0.9, -0.3), relb=(-0.95, 0.5, 0.1))
    c = Clip("wirft_blumen", korb, loop=True)
    c.hold(3).to(5, korb.but(hip=(0, 0.6, 0.6), chest=(1, 12, 0), look=(-2, 0, 0), rh=(-6.6, 8.8, -3.4), rup=(-0.2, 0.3, -0.93), redge=(-0.2, 0.9, 0.3)))
    c.to(4, korb.but(hip=(0, -0.1, -0.5), chest=(-5, -6, 0), look=(-10, 0, 0), rh=(-5.4, -7.6, -8.6), rup=(0.0, -0.85, -0.52), redge=(0.0, 0.5, -0.86)), "strike").mark("hit", c.t - 0.8)
    c.to(5, korb.but(chest=(-3, -4, 0), look=(-8, 0, 0), rh=(-6.0, -4.0, -8.8), rup=(-0.1, -0.5, -0.86), redge=(-0.1, 0.85, -0.5))).to(9, korb).hold(4)
    out.append(c)
    return out


def hof() -> list[Clip]:
    """Vor dem Thron: sich verbeugen, mit gesenktem Kopf knien, als Angeklagter die Hände auf dem Rücken, und der Herold, der seine Trompete bläst."""
    out = []
    c = Clip("verneigt", S)
    c.to(7, S.but(hip=(0.3, -0.1, 0.5), chest=(-5, 7, 0), look=(-4, -4, 0), lh=(8.8, 2.6, -6.4), lup=(0.4, -0.5, -0.77), lelb=(0.95, 0.4, 0.1)), "out")
    tief = S.but(hip=(0, 2.3, 3.0), hipr=(20, 6, 0), belly=(15, 0, 0), chest=(18, 4, 0), look=(24, 0, 0), rh=(-1.2, 7.4, -8.4), rup=(0.80, -0.55, -0.24), redge=(0.2, 0.2, -0.96), relb=(-0.95, 0.3, 0.2),
                 lh=(10.2, 11.2, -2.6), lup=(0.86, 0.30, -0.40), lelb=(0.7, -0.2, 0.7), fr=(-2.2, 4.6, 24, 0, 0), fl=(2.4, -2.2, 6, 0, 0))
    c.to(10, tief).hold(9).to(12, S.but(look=(-2, 0, 0))).to(4, S)
    out.append(c)
    knie = S.but(hip=(0, 8.8, 0.6), hipr=(9, 0, 0), belly=(6, 0, 0), chest=(10, 0, 0), look=(26, 0, 0), rh=(-6.4, 13.6, -4.6), rup=(0.10, 0.30, -0.95), redge=(0, 0.95, 0.3), relb=(-0.95, 0.2, 0.3),
                 lh=(3.0, 11.6, -7.6), lup=(-0.45, 0.10, -0.89), ledge=(0, 0.99, 0.1), lelb=(0.95, 0.2, 0.3), fr=(-2.8, 7.4, 8, 58, 0), fl=(3.0, -4.6, 6, 0, 0))
    out.append(breathe("kniet_da", knie, 64, amp=0.9, weapon=0.1, weight=0.3))
    arm = S.but(hip=(0, 0.3, 0.3), hipr=(3, 0, 0), belly=(4, 0, 0), chest=(6, 0, 0), look=(18, 6, 0), rh=(-1.8, 11.6, 4.9), rup=(0.86, 0.12, 0.49), redge=(0.1, 0.95, -0.3), relb=(-0.95, 0.1, 0.45),
                lh=(1.8, 12.0, 5.2), lup=(-0.86, 0.12, 0.49), ledge=(-0.1, 0.95, -0.3), lelb=(0.95, 0.1, 0.45), fr=(-1.8, 0.2, 10, 0, 0), fl=(1.9, -0.2, 8, 0, 0))
    out.append(breathe("angeklagt", arm, 70, amp=0.9, weapon=0.1, weight=0.9))
    horn = S.but(hip=(0, -0.2, 0.3), hipr=(-3, 0, 0), belly=(-4, 0, 0), chest=(-9, 0, 0), look=(-12, 0, 0), rh=(-2.0, -5.4, -7.4), rup=(-0.02, -0.34, -0.94), redge=(0, 0.94, -0.34), relb=(-0.95, 0.45, 0.1),
                 lh=(6.3, 10.6, -0.2), lup=(-0.55, 0.20, -0.81), ledge=(-0.2, 0.9, 0.3), lelb=(0.99, 0.0, 0.25))
    c = Clip("blaest", S)
    c.to(9, horn.but(look=(-4, 0, 0), chest=(-4, 0, 0))).mark("horn").hold(4, horn).hold(22, horn.but(chest=(-11, 0, 0), look=(-14, 0, 0))).to(11, S)
    out.append(c)
    return out


def kroenung() -> list[Clip]:
    """Zur Großen Krönung: die Krone auf dem Kissen bringen, den Himmel über dem König tragen, das Schwert grüßend vor dem Gesicht und schräg nach vorn oben – mit dem Gegenüber ein Dach aus Klingen."""
    out = []
    # beide Hände flach unter dem Kissen, aufrecht, der Blick darüber hinweg
    kissen = S.but(hip=(0, 0.0, 0.3), hipr=(-1, 0, 0), belly=(-2, 0, 0), chest=(-5, 0, 0), look=(5, 0, 0), rh=(-4.0, 4.4, -9.6), rup=(-0.10, 0.06, -0.99), redge=(-0.35, 0.93, 0.08), relb=(-0.92, 0.6, 0.35),
                   lh=(4.0, 4.4, -9.6), lup=(0.10, 0.06, -0.99), ledge=(0.35, 0.93, 0.08), lelb=(0.92, 0.6, 0.35), fr=(-1.9, 0.2, 9, 0, 0), fl=(1.9, -0.2, 7, 0, 0))
    out.append(breathe("bringt", kissen, 72, amp=0.7, weapon=0.1, weight=0.2))
    out.append(gait("bringt_geht", kissen, 32, 21, width=1.5, lift=2.2, bob=0.5, sway=0.3, roll=0.8, twist=1.5, lean=0.3, carry=0.0))
    # eine Hand hält die Stange, die andere liegt im Kreuz; wo die Hand ist, weiß auch CanopyEntity (HAND_SIDE, HAND_FRONT)
    rechts = dict(rh=(-6.8, 1.6, -7.6), rup=(0, -1, 0), redge=(0.3, 0, -0.95), relb=(-0.95, 0.5, 0.2), lh=(2.2, 11.8, 5.2), lup=(-0.86, 0.12, 0.49), ledge=(-0.1, 0.95, -0.3), lelb=(0.95, 0.1, 0.45))
    links = dict(lh=(6.8, 1.6, -7.6), lup=(0, -1, 0), ledge=(-0.3, 0, -0.95), lelb=(0.95, 0.5, 0.2), rh=(-2.2, 11.8, 5.2), rup=(0.86, 0.12, 0.49), redge=(0.1, 0.95, -0.3), relb=(-0.95, 0.1, 0.45))
    for name, hand in (("himmel_r", rechts), ("himmel_l", links)):
        haelt = S.but(hip=(0, 0.0, 0.1), hipr=(-1, 0, 0), chest=(-4, 0, 0), look=(-1, 0, 0), fr=(-2.0, 0.2, 10, 0, 0), fl=(2.0, -0.2, 9, 0, 0), **hand)
        out.append(breathe(name, haelt, 70, amp=0.5, weapon=0.0, weight=0.3))
        out.append(gait(name + "_geht", haelt, 26, 25, width=1.7, lift=2.2, bob=0.5, sway=0.4, roll=1.0, twist=1.0, lean=0.5, carry=0.0))
    hoch = S.but(hip=(0, -0.1, 0.1), hipr=(-1, 0, 0), chest=(-6, 4, -2), look=(-5, 0, 0), rh=(-5.6, -11.4, -7.4), rup=(0.10, -0.74, -0.67), redge=(0.0, 0.67, -0.74), relb=(-0.95, 0.3, 0.1),
                 lh=(6.3, 10.6, -0.2), lup=(-0.55, 0.20, -0.81), ledge=(-0.2, 0.9, 0.3), lelb=(0.99, 0.0, 0.25), fr=(-2.0, 0.2, 10, 0, 0), fl=(2.0, -0.2, 9, 0, 0))
    out.append(breathe("spalier", hoch, 74, amp=0.6, weapon=0.1, weight=0.2))
    gruss = hoch.but(chest=(-4, 0, 0), look=(0, 0, 0), rh=(-1.6, 0.6, -8.2), rup=(0.02, -0.99, -0.12), redge=(1.0, 0.02, 0.0), relb=(-0.95, 0.5, 0.1))
    out.append(breathe("praesentiert", gruss, 74, amp=0.6, weapon=0.1, weight=0.2))
    # die Leibwache steht und geht: der Griff vor der Hüfte, die Klinge aufrecht vor der Schulter
    wacht = hoch.but(chest=(-4, 0, 0), look=(-1, 0, 0), rh=(-5.9, 6.2, -6.8), rup=(-0.06, -0.99, 0.10), redge=(0.0, 0.10, 0.99), relb=(-0.95, 0.4, 0.35))
    out.append(breathe("wacht", wacht, 78, amp=0.6, weapon=0.1, weight=0.2))
    out.append(gait("wacht_geht", wacht, 30, 23, width=1.7, lift=2.6, bob=0.6, sway=0.4, roll=1.2, twist=2.0, lean=0.8, carry=0.0))
    return out


#: ein Schlag der Festmusik (tools/audio/fest_music.py: drei Achtel bei 312 Achteln in der Minute) in Ticks; die Tänze sind Vielfache davon
SCHLAG = 3 * 60 / 312 * 20


def tanz() -> list[Clip]:
    """Auf dem Fest und auf dem Ball: der Reigen (Hand in Hand, seitwärts im Hüpfschritt), der Springtanz auf der Stelle, der Schreittanz zu zweit (rechte Hand an rechter Hand),
    der Knicks – und die Gaukler: einer jongliert, einer speit Feuer, und wer verliert, hüpft im Sack."""
    out = []
    # Hand in Hand: die Arme weit offen, die Hände der Nachbarn auf Hüfthöhe; ein Galoppschritt je Schlag
    hand = S.but(hip=(0, 0.1, 0), hipr=(-1, 0, 0), chest=(-3, 0, 0), look=(-4, 0, 0), rh=(-12.3, 4.6, -1.6), rup=(-0.86, -0.18, -0.48), redge=(-0.2, 0.97, 0.0), relb=(-0.6, 0.75, 0.3),
                 lh=(12.3, 4.6, -1.6), lup=(0.86, -0.18, -0.48), ledge=(0.2, 0.97, 0.0), lelb=(0.6, 0.75, 0.3))
    for name, sd in (("tanzt_reigen", 1), ("tanzt_reigen2", -1)):
        c = gait(name, hand, SCHLAG, 18, side=sd, width=2.2, lift=3.2, bob=1.6, sway=0.4, roll=3.0, twist=3, lean=2.2, carry=0.0, float_=1.5)
        for t, s in c.frames:                                                    # die Arme schwingen mit
            w = math.cos(2 * math.tau * t / SCHLAG + 0.5)
            s["rh"] = s["rh"] + (0.0, w * 0.9, -w * 0.5)
            s["lh"] = s["lh"] + (0.0, w * 0.9, -w * 0.5)
        out.append(c)
    # auf der Stelle (vier Schläge): Hände in die Hüften, ein Bein fliegt nach vorn, dann das andere; dann die Arme hoch und hin und her gedreht
    steh = S.but(hip=(0, 0.6, 0), hipr=(-1, 0, 0), chest=(-3, 0, 0), look=(-3, 0, 0), rh=(-6.3, 10.2, -0.2), rup=(0.55, 0.20, -0.81), redge=(0.2, 0.9, 0.3), relb=(-0.99, 0.0, 0.25),
                 lh=(6.3, 10.2, -0.2), lup=(-0.55, 0.20, -0.81), ledge=(-0.2, 0.9, 0.3), lelb=(0.99, 0.0, 0.25), fr=(-2.0, 0.0, 12, 0, 0), fl=(2.0, 0.0, 12, 0, 0))
    rechts = steh.but(hip=(0.9, 0.0, 0.4), hipr=(-7, 10, 3), chest=(-5, -12, -4), look=(-4, 8, 4), fr=(-2.6, -7.6, 8, -24, 4.6), fl=(1.1, 0.5, 10, 0, 0))
    links = steh.but(hip=(-0.9, 0.0, 0.4), hipr=(-7, -10, -3), chest=(-5, 12, 4), look=(-4, -8, -4), fl=(2.6, -7.6, 8, -24, 4.6), fr=(-1.1, 0.5, 10, 0, 0))
    hoch = steh.but(hip=(0, -0.3, 0), chest=(-6, 0, 0), look=(-10, 0, 0), rh=(-9.6, -12.6, -2.0), rup=(-0.35, -0.92, -0.18), redge=(0.1, 0.2, -0.97), relb=(-0.95, 0.3, 0.1),
                    lh=(9.6, -12.6, -2.0), lup=(0.35, -0.92, -0.18), ledge=(-0.1, 0.2, -0.97), lelb=(0.95, 0.3, 0.1))
    halb = SCHLAG / 2
    c = Clip("tanzt_springt", steh, loop=True)
    for bein in (rechts, links, rechts, links):
        c.to(halb * 0.52, bein, "out", air=1.9).hold(halb * 0.10).to(halb * 0.38, steh.but(hip=(0, 1.1, 0.2)))
    for s in (26, -26, 26):
        c.to(halb * 0.55, hoch.but(chest=(-6, s, 0), look=(-10, s * 0.3, 0)), "out", air=1.6).to(halb * 0.45, hoch.but(hip=(0, 1.2, 0.3), chest=(0, s * 0.4, 0), look=(-4, 0, 0)))
    c.to(halb * 0.55, hoch.but(chest=(-6, -26, 0), look=(-10, -8, 0)), "out", air=1.6).to(halb * 0.45, steh)
    out.append(c)
    # in die Mitte und die Arme hoch (vier Schläge vor, vier zurück – gehen lässt ihn das Spiel)
    c = Clip("tanzt_mitte", hand, loop=True)
    arme = hand.but(hip=(0, -0.2, 0), chest=(-6, 0, 0), look=(-9, 0, 0), rh=(-9.8, -13.2, -3.2), rup=(-0.4, -0.88, -0.26), redge=(0.1, 0.28, -0.95), relb=(-0.9, 0.4, 0.1),
                    lh=(9.8, -13.2, -3.2), lup=(0.4, -0.88, -0.26), ledge=(-0.1, 0.28, -0.95), lelb=(0.9, 0.4, 0.1))
    for i in range(4):
        z = -3.4 if i % 2 == 0 else 3.4
        k = (i + 1) / 4
        mix = lambda p, q: tuple(x + (y - x) * k for x, y in zip(p, q))
        h = arme.but(rh=mix(hand.rh, arme.rh), lh=mix(hand.lh, arme.lh), rup=mix(hand.rup, arme.rup), lup=mix(hand.lup, arme.lup), fr=(-2.2, z, 9, 0, 0), fl=(2.2, -z, 9, 0, 0))
        c.to(SCHLAG, h, "io", air=0.9)
    for i in range(4):
        z = 3.4 if i % 2 == 0 else -3.4
        k = (i + 1) / 4
        mix = lambda p, q: tuple(x + (y - x) * k for x, y in zip(p, q))
        h = hand.but(rh=mix(arme.rh, hand.rh), lh=mix(arme.lh, hand.lh), rup=mix(arme.rup, hand.rup), lup=mix(arme.lup, hand.lup), fr=(-2.2, z if i < 3 else hand.fr[1], 9, 0, 0),
                     fl=(2.2, -z if i < 3 else hand.fl[1], 9, 0, 0))
        c.to(SCHLAG, h if i < 3 else hand, "io", air=0.9)
    out.append(c)
    # zu zweit umeinander: die rechten Hände aneinander auf Schulterhöhe, aufrecht, langsame Schritte
    paar = S.but(hip=(0, -0.3, 0), hipr=(-2, -4, 0), belly=(-2, 0, 0), chest=(-5, -14, 0), look=(-3, -34, 0), rh=(-12.6, -2.4, -3.0), rup=(-0.10, -0.97, -0.20), redge=(-0.97, 0.1, 0.0), relb=(-0.45, 0.85, 0.3),
                 lh=(6.3, 10.6, -0.2), lup=(-0.55, 0.20, -0.81), ledge=(-0.2, 0.9, 0.3), lelb=(0.99, 0.0, 0.25))
    out.append(gait("tanzt_paar", paar, 26, 20, width=1.5, lift=2.4, bob=1.0, sway=0.5, roll=1.6, twist=3, lean=0.5, carry=0.05))
    # der Knicks: ein Fuß nach hinten, beide Hände am Rock
    c = Clip("knickst", S)
    rock = S.but(hip=(0, 3.2, 0.9), hipr=(7, 0, 0), belly=(3, 0, 0), chest=(5, 0, 0), look=(20, 0, 0), rh=(-10.2, 8.2, -1.0), rup=(-0.62, 0.38, -0.69), redge=(-0.5, 0.8, 0.0), relb=(-0.8, 0.2, 0.6),
                 lh=(10.2, 8.2, -1.0), lup=(0.62, 0.38, -0.69), ledge=(0.5, 0.8, 0.0), lelb=(0.8, 0.2, 0.6), fr=(1.3, 5.6, 16, 42, 0), fl=(1.4, -1.0, 8, 0, 0))
    c.to(5, S.but(rh=(-9.4, 9.6, -0.6), rup=(-0.5, 0.3, -0.8), lh=(9.4, 9.6, -0.6), lup=(0.5, 0.3, -0.8), look=(-2, 0, 0)), "out").to(9, rock).hold(8).to(10, S.but(look=(-3, 0, 0))).to(3, S)
    out.append(c)
    # drei Bälle: die Hände werfen abwechselnd, der Blick hängt oben
    wurf = S.but(hip=(0, 0.4, 0.2), hipr=(-2, 0, 0), chest=(-5, 0, 0), look=(-20, 0, 0), rh=(-5.2, 5.0, -7.6), rup=(0.05, 0.16, -0.98), redge=(0, 0.98, 0.16), relb=(-0.95, 0.5, 0.2),
                 lh=(5.2, 5.0, -7.6), lup=(-0.05, 0.16, -0.98), ledge=(0, 0.98, 0.16), lelb=(0.95, 0.5, 0.2), fr=(-2.8, 0.4, 14, 0, 0), fl=(2.8, -0.4, 14, 0, 0))

    def baelle(a):
        r, l = max(0.0, math.sin(a)) ** 1.6, max(0.0, -math.sin(a)) ** 1.6
        return dict(rh=(math.cos(a) * 1.3, 0.9 - r * 4.4, -r * 0.8), lh=(math.cos(a) * 1.3, 0.9 - l * 4.4, -l * 0.8), look=(-1.5 * (r + l), math.cos(a) * 5.0, 0), hip=(math.cos(a) * 0.25, 0.25 * (r + l), 0),
                    chest=(0, math.cos(a) * 3.0, 0))
    out.append(kreis("jongliert", wurf, 16, baelle, amp=0.4))
    # Feuer: Luft holen, die Fackel vor den Mund, und dann
    fackel = S.but(rh=(-9.8, 2.6, -6.6), rup=(-0.30, -0.90, -0.30), redge=(0.0, 0.3, -0.95), relb=(-0.95, 0.5, 0.2))
    c = Clip("speit_feuer", fackel)
    c.to(9, fackel.but(hip=(0, 0.2, 1.0), hipr=(-6, 0, 0), belly=(-7, 0, 0), chest=(-12, 0, 0), look=(-18, 0, 0), rh=(-9.6, -1.0, -6.8), lh=(8.6, 6.4, -4.2), lup=(0.3, -0.3, -0.9)), "out")
    weit = fackel.but(hip=(0, 1.2, -1.2), hipr=(8, 0, 0), belly=(5, 0, 0), chest=(7, 0, 0), look=(-10, 0, 0), rh=(-5.4, -4.6, -13.2), rup=(0.0, -0.96, -0.26), redge=(0, 0.26, -0.96), relb=(-0.9, 0.5, 0.2),
                      lh=(9.6, 4.6, -3.2), lup=(0.55, -0.35, -0.75), lelb=(0.9, 0.3, 0.3), fr=(-2.6, 4.2, 22, 14, 0), fl=(2.6, -4.8, 6, 0, 0))
    c.to(5, weit, "strike").mark("hit", c.t - 1.0).hold(15, weit.but(hip=(0, 1.5, -1.6), chest=(9, 0, 0))).to(10, fackel).hold(4)
    out.append(c)
    out.append(breathe("haelt_fackel", fackel, 58, amp=0.9, weapon=0.4, weight=0.5))
    # Wettessen: über den Tisch gebeugt, abwechselnd mit beiden Händen vom Teller in den Mund
    tisch = S.but(hip=(0, 0.9, 1.5), hipr=(13, 0, 0), belly=(7, 0, 0), chest=(11, 0, 0), look=(2, 0, 0), fr=(-2.6, 1.6, 16, 0, 0), fl=(2.6, 0.4, 12, 0, 0), rh=(-2.0, 2.0, -10.0), rup=(0.30, -0.60, -0.74), redge=(0, 0.7, -0.7), relb=(-0.95, 0.5, 0.1),
                  lh=(2.0, 2.0, -10.0), lup=(-0.30, -0.60, -0.74), ledge=(0, 0.7, -0.7), lelb=(0.95, 0.5, 0.1))

    def stopft(a):
        r, l = 0.5 - 0.5 * math.cos(a), 0.5 + 0.5 * math.cos(a)
        r, l = r * r * (3 - 2 * r), l * l * (3 - 2 * l)
        weg = lambda k, sx: (sx * (1.0 - 1.4 * k), 3.4 - 6.0 * k, -2.2 + 4.6 * k - 1.6 * math.sin(math.pi * k))
        return dict(rh=weg(r, -1), lh=weg(l, 1), look=(4 * math.cos(2 * a), 5 * math.sin(a), 3 * math.sin(a)), chest=(1.5 * math.cos(2 * a), 5 * math.sin(a), 0), hip=(0, 0.2 * math.cos(2 * a), 0))
    out.append(kreis("wettisst", tisch, 10, stopft, amp=0.2))
    # das Rad: Arme und Beine weit von sich gestreckt wie ein Stern – über die Hände dreht ihn dann das Spiel
    stern = S.but(hip=(0, 0.2, 0), hipr=(0, 0, 0), chest=(-3, 0, 0), look=(-5, 0, 0), rh=(-12.2, -16.4, -0.6), rup=(-0.55, -0.83, -0.05), redge=(0.0, 0.1, -0.99), relb=(-0.7, -0.5, 0.4),
                  lh=(12.2, -16.4, -0.6), lup=(0.55, -0.83, -0.05), ledge=(0.0, 0.1, -0.99), lelb=(0.7, -0.5, 0.4), fr=(-7.4, 0.0, 34, 0, 1.0), fl=(7.4, 0.0, 34, 0, 1.0))
    c = Clip("rad", stern, loop=True)
    c.to(6, stern.but(chest=(-5, 0, 0), look=(-9, 0, 0))).to(6, stern)
    out.append(c)
    # im Sack: beide Beine zusammen, in die Knie, und hopp
    sack = S.but(hip=(0, 0.6, 0.2), hipr=(4, 0, 0), chest=(5, 0, 0), look=(-5, 0, 0), rh=(-5.6, 7.6, -4.6), rup=(0.18, -0.90, -0.40), redge=(0.95, 0.2, 0.0), relb=(-0.9, -0.2, 0.5),
                 lh=(5.6, 7.6, -4.6), lup=(-0.18, -0.90, -0.40), ledge=(-0.95, 0.2, 0.0), lelb=(0.9, -0.2, 0.5), fr=(-1.3, 0.0, 2, 0, 0), fl=(1.3, 0.0, 2, 0, 0))
    hock = sack.but(hip=(0, 2.1, 0.7), hipr=(11, 0, 0), belly=(6, 0, 0), chest=(10, 0, 0), look=(-17, 0, 0), rh=(-5.8, 9.2, -4.4), lh=(5.8, 9.2, -4.4))
    c = Clip("huepft_im_sack", sack.but(hip=(0, 1.2, 0.3)), loop=True)
    c.to(5, hock).to(6, sack.but(hip=(0, -0.4, -0.6), hipr=(2, 0, 0), chest=(-2, 0, 0), look=(-2, 0, 0), fr=(-1.3, 0.6, 2, 26, 0), fl=(1.3, 0.6, 2, 26, 0)), "out", air=5.2).to(3, sack.but(hip=(0, 1.9, 0.6)), air=0.0).to(2, sack.but(hip=(0, 1.2, 0.3)))
    out.append(c)
    return out


def spielleute() -> list[Clip]:
    """Die Musik auf dem Dorffest: einer bläst die Flöte, einer streicht die Fidel, einer schlägt die Trommel an seinem Gürtel (Schleifen zu je zwei oder vier Schlägen)."""
    out = []
    blas = S.but(hip=(0, 0.1, 0.1), hipr=(-1, 4, 0), chest=(-3, 4, 0), look=(9, -3, 0), rh=(-1.5, -1.2, -9.7), rup=(-0.20, 0.64, -0.74), redge=(0.0, -0.76, -0.65), relb=(-0.95, 0.35, 0.3),
                 lh=(0.9, -3.0, -7.3), lup=(-0.55, 0.10, -0.83), ledge=(-0.8, 0.1, 0.5), lelb=(0.95, 0.35, 0.3), fr=(-2.5, 1.6, 20, 0, 0), fl=(2.2, -1.2, 8, 0, 0))

    def atem(a):
        return dict(hip=(0.5 * math.sin(a), 0.25 * math.cos(2 * a), 0), chest=(2.2 * math.sin(2 * a), 5 * math.sin(a), 0), look=(2.0 * math.sin(2 * a + 0.5), 5 * math.sin(a), 0),
                    rh=(0.2 * math.sin(a), 0.35 * math.sin(2 * a), 0), lh=(0.2 * math.sin(a), 0.35 * math.sin(2 * a), 0))
    out.append(kreis("spielt_floete", blas, SCHLAG * 4, atem, amp=0.3))
    # die Fidel an der Brust, der Bogen hin und her (je Schlag ein Strich), das Gewicht wandert mit
    fidel = S.but(hip=(0, 0.1, 0.1), hipr=(0, 10, 0), chest=(-2, 12, 0), look=(8, 16, 4), lh=(9.0, 0.6, -9.4), lup=(0.42, -0.26, -0.87), ledge=(-0.13, -0.96, 0.22), lelb=(0.8, 0.6, 0.2),
                  rh=(-2.0, 0.6, -7.2), rup=(0.90, -0.02, 0.43), redge=(0.0, 1.0, 0.05), relb=(-0.9, 0.45, 0.2), fr=(-2.6, 1.8, 22, 0, 0), fl=(2.4, -1.4, 6, 0, 0))

    def strich(a):
        b = math.sin(2 * a)
        return dict(rh=(-b * 2.8, 0.25 * math.cos(2 * a), -b * 1.35), hip=(0.5 * math.sin(a), 0.2 * math.cos(2 * a), 0), chest=(1.0 * math.cos(2 * a), 4 * math.sin(a), 1.5 * math.sin(a)), look=(1.5 * math.cos(2 * a), 0, 3 * math.sin(a)))
    out.append(kreis("spielt_fidel", fidel, SCHLAG * 2, strich, amp=0.2))
    # die Trommel vor dem Bauch: rechts auf den Schlag, links dazwischen
    tr = S.but(hip=(0, 0.3, 0.1), hipr=(2, 0, 0), chest=(2, 0, 0), look=(2, 0, 0), rh=(-6.0, 2.6, -5.0), rup=(0.55, 0.26, -0.79), redge=(0, 0.95, 0.31), relb=(-0.95, 0.4, 0.3),
               lh=(6.0, 2.6, -5.0), lup=(-0.55, 0.26, -0.79), ledge=(0, 0.95, 0.31), lelb=(0.95, 0.4, 0.3), fr=(-2.6, 0.8, 16, 0, 0), fl=(2.6, -0.8, 14, 0, 0))

    def wirbel(a):
        r, l = max(0.0, math.cos(a)) ** 3, max(0.0, math.cos(a + math.pi * 0.66)) ** 3
        r2 = max(0.0, math.cos(a - math.pi)) ** 3 * 0.7
        return dict(rh=(0.4, -3.6 * (r + r2), 1.2 * (r + r2)), lh=(-0.4, -3.2 * l, 1.0 * l), chest=(1.5 * math.cos(a), 4 * math.sin(a), 0), look=(4 * math.cos(a), 0, 0), hip=(0, 0.35 * math.cos(a), 0))
    out.append(kreis("spielt_trommel", tr, SCHLAG, wirbel, amp=0.1))
    return out


#: der Ball (tools/audio/fest_music.py, hofball): ein halber Takt des Schreittanzes (vier Achtel bei 168 in der Minute) und ein ganzer Takt des Springtanzes, in Ticks
HALBTAKT = 4 * 60 / 168 * 20
SPRINGTAKT = 6 * 0.62 * 60 / 168 * 20


def ball() -> list[Clip]:
    """Der Hofball: zu zweit schreiten (er hält ihre Linke hoch in seiner Rechten), umeinander gehen, der Springtanz mit seinen Sprüngen, auffordern, anstoßen – und der Mundschenk mit
    dem Tablett."""
    out = []
    steif = dict(hip=(0, -0.2, 0), hipr=(-2, 0, 0), belly=(-2, 0, 0), chest=(-6, 0, 0), look=(-3, 0, 0), fr=(-1.8, 0.3, 12, 0, 0), fl=(1.8, -0.3, 10, 0, 0))
    huefte_l = dict(lh=(6.3, 10.4, -0.2), lup=(-0.55, 0.20, -0.81), ledge=(-0.2, 0.9, 0.3), lelb=(0.99, 0.0, 0.25))
    huefte_r = dict(rh=(-6.3, 10.4, -0.2), rup=(0.55, 0.20, -0.81), redge=(0.2, 0.9, 0.3), relb=(-0.99, 0.0, 0.25))
    rock_r = dict(rh=(-9.9, 8.4, -2.2), rup=(-0.62, 0.38, -0.69), redge=(-0.5, 0.8, 0.0), relb=(-0.8, 0.2, 0.6))
    rock_l = dict(lh=(9.9, 8.4, -2.2), lup=(0.62, 0.38, -0.69), ledge=(0.5, 0.8, 0.0), lelb=(0.8, 0.2, 0.6))
    hoch_r = dict(rh=(-11.8, 0.6, -5.4), rup=(-0.70, -0.30, -0.65), redge=(-0.25, 0.90, -0.35), relb=(-0.55, 0.80, 0.25))
    hoch_l = dict(lh=(11.8, 0.6, -5.4), lup=(0.70, -0.30, -0.65), ledge=(0.25, 0.90, -0.35), lelb=(0.55, 0.80, 0.25))
    for name, arme, blick in (("schreitet_m", {**hoch_r, **huefte_l}, -14), ("schreitet_f", {**hoch_l, **rock_r}, 14)):
        R = S.but(**steif).but(look=(-3, blick, 0), **arme)
        out.append(gait(name, R, HALBTAKT, 18, width=1.5, lift=2.2, bob=0.7, sway=0.4, roll=1.0, twist=1.5, lean=0.3, carry=0.04))
        out.append(breathe(name + "_steht", R, HALBTAKT * 2, amp=0.7, weapon=0.05, weight=0.3))
    # umeinander: die Rechten berühren sich in der Mitte (wie „tanzt_paar“, aber im Takt des Balls)
    for name, arme in (("umkreist_m", huefte_l), ("umkreist_f", rock_l)):
        R = S.but(**steif).but(chest=(-5, -14, 0), look=(-3, -34, 0), rh=(-12.4, -2.0, -3.2), rup=(-0.10, -0.97, -0.20), redge=(-0.2, 0.2, -0.95), relb=(-0.75, 0.65, 0.15), **arme)
        out.append(gait(name, R, HALBTAKT, 20, width=1.5, lift=2.3, bob=0.8, sway=0.5, roll=1.4, twist=2, lean=0.4, carry=0.04))
    # der Springtanz: vier Beinwürfe, dann ein hoher Sprung mit beiden Füßen und die Landung
    s = SPRINGTAKT / 6
    for name, arme, wurf, luft in (("springt_m", {**huefte_r, **huefte_l}, 1.0, 5.2), ("springt_f", {**rock_r, **rock_l}, 0.62, 2.6)):
        R = S.but(**steif).but(hip=(0, 0.5, 0), **arme)
        rechts = R.but(hip=(0.8, 0.0, 0.5), hipr=(-7 * wurf, 8, 2), chest=(-6, -8, -2), look=(-4, 6, 2), fr=(-2.4, -8.4 * wurf, 8, -26 * wurf, 5.2 * wurf), fl=(1.0, 0.6, 10, 0, 0))
        links = R.but(hip=(-0.8, 0.0, 0.5), hipr=(-7 * wurf, -8, -2), chest=(-6, 8, 2), look=(-4, -6, -2), fl=(2.4, -8.4 * wurf, 8, -26 * wurf, 5.2 * wurf), fr=(-1.0, 0.6, 10, 0, 0))
        c = Clip(name, R, loop=True)
        for bein in (rechts, links, rechts, links):
            c.to(s * 0.55, bein, "out", air=luft * 0.28).to(s * 0.45, R.but(hip=(0, 1.0, 0.2)))
        c.to(s * 0.35, R.but(hip=(0, 2.0, 0.4), hipr=(4, 0, 0), chest=(-1, 0, 0)))
        c.to(s * 0.70, R.but(hip=(0, -0.4, 0), chest=(-9, 0, 0), look=(-7, 0, 0), fr=(-1.4, -2.6, 10, 30, 1.2), fl=(1.4, 3.0, 10, 34, 1.2)), "out", air=luft)
        c.to(s * 0.55, R.but(hip=(0, 2.1, 0.5), hipr=(5, 0, 0), chest=(0, 0, 0))).to(s * 0.40, R)
        out.append(c)
    # eine Dame auffordern: einen Schritt vor, verneigen, die Hand anbieten
    c = Clip("fordert_auf", S)
    bitte = S.but(hip=(0, 1.6, 2.2), hipr=(13, 4, 0), belly=(9, 0, 0), chest=(9, 6, 0), look=(-6, 0, 0), rh=(-4.6, 3.6, -11.0), rup=(-0.15, 0.10, -0.98), redge=(-0.2, 0.97, 0.1), relb=(-0.85, 0.6, 0.3),
                  lh=(2.4, 11.6, 5.0), lup=(-0.86, 0.12, 0.49), ledge=(-0.1, 0.95, -0.3), lelb=(0.95, 0.1, 0.45), fr=(-2.0, -4.2, 14, 0, 0), fl=(2.2, 3.8, 22, 10, 0))
    c.to(8, bitte, "out").hold(22, bitte.but(hip=(0, 1.4, 2.0))).to(10, S)
    out.append(c)
    # anstoßen: der Kelch fährt hoch, dann an die Lippen
    vorn = S.but(chest=(-3, 0, 0), look=(-2, 0, 0), rh=(-6.0, 5.4, -8.2), rup=(-0.05, -0.99, -0.10), redge=(0.0, 0.1, -0.99), relb=(-0.95, 0.4, 0.3))
    c = Clip("stoesst_an", vorn)
    c.to(7, vorn.but(hip=(0, -0.2, 0.4), chest=(-8, -8, 0), look=(-10, 0, 0), rh=(-6.6, -7.6, -10.2), rup=(-0.05, -0.99, -0.14)), "out").hold(9)
    c.to(9, vorn.but(chest=(-9, 0, 0), look=(-20, 0, 0), rh=(-2.2, -3.4, -6.8), rup=(0.10, -0.72, 0.68), redge=(0.0, 0.68, 0.72), relb=(-0.95, 0.3, 0.1))).hold(10).to(9, vorn)
    out.append(c)
    out.append(breathe("haelt_kelch", vorn, 70, amp=0.8, weapon=0.1, weight=0.6))
    # der Mundschenk: das Tablett auf der linken Hand neben der Schulter, die Rechte im Kreuz
    tablett = S.but(**steif).but(look=(0, 0, 0), lh=(8.6, 0.4, -7.2), lup=(0.10, 0.06, -0.99), ledge=(0.35, 0.93, 0.08), lelb=(0.70, 0.90, 0.35),
                                 rh=(-2.2, 11.8, 5.2), rup=(0.86, 0.12, 0.49), redge=(0.1, 0.95, -0.3), relb=(-0.95, 0.1, 0.45))
    out.append(breathe("serviert", tablett, 72, amp=0.6, weapon=0.05, weight=0.2))
    out.append(gait("serviert_geht", tablett, 24, 25, width=1.6, lift=2.2, bob=0.5, sway=0.3, roll=0.9, twist=1.5, lean=0.5, carry=0.0))
    c = Clip("bietet_an", tablett)
    c.to(8, tablett.but(hipr=(9, 0, 0), belly=(6, 0, 0), chest=(4, 8, 0), look=(0, -4, 0), lh=(7.2, 2.0, -9.4), lelb=(0.55, 0.98, 0.25)), "out").hold(20).to(9, tablett)
    out.append(c)
    return out


def gesandtschaft() -> list[Clip]:
    """Wer eine Truhe an zwei Stangen trägt (die Arme lang, die Fäuste um die Stangen), und wer staunend vor etwas steht oder in einem Buch liest: die Boten eines Reichs und sein Mündel."""
    out = []
    # wo die Fäuste sind, weiß auch GiftChestEntity (die Stangen laufen in Gehrichtung durch sie hindurch)
    trage = S.but(hip=(0, 0.5, 0.2), hipr=(2, 0, 0), belly=(1, 0, 0), chest=(-4, 0, 0), look=(0, 0, 0), rh=(-8.6, 9.6, -1.0), rup=(0, -0.05, -1.0), redge=(0.0, 1.0, 0.0), relb=(-0.90, 0.10, 0.55),
                  lh=(8.6, 9.6, -1.0), lup=(0, -0.05, -1.0), ledge=(0.0, 1.0, 0.0), lelb=(0.90, 0.10, 0.55), fr=(-2.2, 0.4, 12, 0, 0), fl=(2.2, -0.4, 11, 0, 0))
    out.append(breathe("trage", trage, 66, amp=0.7, weapon=0.0, weight=0.3))
    out.append(gait("trage_geht", trage, 22, 23, width=2.1, lift=1.9, bob=0.5, sway=0.9, roll=1.8, twist=1.0, lean=1.5, carry=0.0))
    # leuchten: die Blendlaterne am gehobenen Arm vor sich, geduckt, die Linke hält den Umhang zu, und der Blick geht hin und her (so schleichen Schmuggler)
    lampe = S.but(hip=(0, 1.0, 0.4), hipr=(7, 4, 0), belly=(6, 3, 0), chest=(7, 6, 0), look=(-12, -6, 0), rh=(-9.6, -1.2, -11.4), rup=(0.90, 0.10, -0.42), redge=(0.10, 0.96, 0.26), relb=(-0.60, 0.78, 0.18),
                  lh=(1.6, 5.0, -4.6), lup=(-0.55, -0.60, -0.58), ledge=(-0.3, 0.75, -0.55), lelb=(0.80, 0.56, 0.20))
    c = Clip("leuchtet", lampe, loop=True)
    c.hold(20, lampe.but(look=(-12, 16, 0), chest=(7, 2, 0))).hold(16, lampe.but(look=(-10, 20, 0), chest=(7, 1, 0))).hold(20, lampe.but(look=(-12, -24, 0), chest=(7, 10, 0))).hold(18)
    out.append(c)
    out.append(gait("leuchtet_geht", lampe, 21, 21, width=2.0, lift=2.4, bob=0.7, sway=0.5, roll=1.0, twist=1.6, lean=3.0, carry=0.0))
    # staunen: einen halben Schritt zurück, die Hände gehen auf, der Blick hinauf
    c = Clip("staunt", S)
    auf = S.but(hip=(0, -0.2, 1.2), hipr=(-6, 0, 0), belly=(-5, 0, 0), chest=(-10, 0, 0), look=(-20, 0, 0), rh=(-8.6, 3.4, -7.2), rup=(-0.45, -0.62, -0.64), redge=(-0.3, 0.75, -0.55), relb=(-0.75, 0.6, 0.3),
                lh=(8.6, 3.4, -7.2), lup=(0.45, -0.62, -0.64), ledge=(0.3, 0.75, -0.55), lelb=(0.75, 0.6, 0.3), fr=(-2.2, 2.6, 16, 0, 0), fl=(2.2, -0.6, 10, 0, 0))
    c.to(9, auf, "out").hold(16, auf.but(look=(-24, 12, 0))).hold(16, auf.but(look=(-22, -14, 0))).to(13, S)
    out.append(c)
    # lesen: das Buch liegt auf der Linken, die Rechte blättert um
    buch = S.but(hip=(0, 0.1, 0.2), chest=(3, 4, 0), look=(20, 6, 0), lh=(2.2, 6.2, -8.0), lup=(-0.55, 0.10, -0.83), ledge=(0.1, 0.95, 0.3), lelb=(0.95, 0.3, 0.3),
                 rh=(-4.6, 7.0, -7.6), rup=(0.45, 0.05, -0.89), redge=(0.1, 0.90, 0.4), relb=(-0.95, 0.3, 0.3))
    c = Clip("liest_buch", buch, loop=True)
    c.hold(26, buch.but(look=(21, 10, 0))).hold(24, buch.but(look=(22, 1, 0)))
    c.to(6, buch.but(rh=(-0.4, 5.4, -9.0), rup=(0.3, -0.5, -0.8), look=(20, 4, 0))).to(7, buch.but(rh=(-4.2, 4.6, -8.8), rup=(-0.2, -0.5, -0.84))).to(6, buch)
    out.append(c)
    return out


def garten() -> list[Clip]:
    """Die Gärtnerin der Hängenden Gärten (seit Vorschau 36): gießen, pflanzen, an einer Blüte riechen."""
    out = []
    # ---- gießen: die Kanne weit vor sich gekippt, im Bogen von links nach rechts über das Beet
    G = S.but(hip=(0, 0.5, 0.2), hipr=(6, 8, 0), belly=(4, 2, 0), chest=(9, 2, 0), look=(20, 4, 0), rh=(-4.6, 2.6, -10.4), rup=(0.04, -0.66, -0.75), redge=(0, 0.75, -0.66), relb=(-0.95, 0.25, 0.3),
              lh=(6.4, 9.0, -2.6), lup=(0.1, -0.2, -0.97), lelb=(0.95, 0.2, 0.3), fr=(-2.5, 1.0, 16, 0, 0), fl=(2.4, -2.2, 6, 0, 0))
    c = kreis("giesst", G, 84, lambda a: dict(rh=(3.4 * math.sin(a), 0.5 * math.cos(2 * a), 0.7 * math.cos(a)), chest=(0, 9 * math.sin(a), 0), look=(0, 5 * math.sin(a), 0)), amp=0.5)
    out.append(c)
    # ---- die Kanne trägt man aufrecht neben sich
    T = S.but(rh=(-7.8, 9.2, -2.6), rup=(0, -1, 0.02), redge=(0, -0.02, -1), relb=(-0.9, 0.2, 0.5), hipr=(0, -2, -1), chest=(1, -2, 2))
    out.append(breathe("steht_kanne", T, 64, amp=0.9, weapon=0.15, weight=0.8))
    out.append(gait("geht_kanne", T, 22, 23, width=1.75, lift=1.9, bob=0.7, sway=0.8, roll=2.4, twist=5, lean=2, carry=0.35))
    # ---- pflanzen: auf einem Knie, beide Hände in der Erde
    K = S.but(hip=(0, 8.6, 1.2), hipr=(16, 4, 0), belly=(9, 0, 0), chest=(14, 2, 0), look=(16, 0, 0), rh=(-3.2, 15.6, -10.6), rup=(0.15, 0.55, -0.82), redge=(0, 0.83, 0.55), relb=(-0.9, 0.0, 0.4),
              lh=(3.2, 15.6, -10.2), lup=(-0.15, 0.55, -0.82), ledge=(0, 0.83, 0.55), lelb=(0.9, 0.0, 0.4), fr=(-2.7, 6.2, 10, 62, 0), fl=(2.6, -5.0, 4, 0, 0))
    out.append(kreis("pflanzt", K, 62, lambda a: dict(rh=(1.3 * math.cos(a), 0.9 * math.sin(2 * a), 1.5 * math.sin(a)), lh=(-1.3 * math.cos(a), 0.9 * math.sin(2 * a + 1.2), -1.5 * math.sin(a)),
                                                      chest=(2.0 * math.sin(a), 4 * math.cos(a), 0), look=(0, 3 * math.cos(a), 0)), amp=0.6))
    # ---- riechen: tief zu einer Blüte hinab, und dann, oh, ist das schön
    R = S.but(hip=(0, 2.2, 1.6), hipr=(26, 0, 0), belly=(13, 0, 0), chest=(19, 0, 0), look=(-16, 0, 0), rh=(-3.4, 9.8, -9.4), rup=(0.5, 0.2, -0.84), relb=(-0.9, 0.3, 0.3), lh=(3.0, 11.6, 4.0), lup=(-0.8, 0.2, 0.5), lelb=(0.9, 0.1, 0.5),
              fr=(-2.4, 1.8, 14, 20, 0), fl=(2.4, -2.6, 6, 0, 0))
    froh = S.but(hip=(0, 0.0, 0.5), hipr=(-4, 0, 0), chest=(-8, 0, 0), look=(-12, 6, 4), rh=(-2.4, 4.2, -5.0), rup=(0.75, -0.5, -0.4), relb=(-0.95, 0.3, 0.1), lh=(2.4, 4.6, -5.2), lup=(-0.75, -0.5, -0.4), lelb=(0.95, 0.3, 0.1))
    c = Clip("riecht", S)
    c.to(13, R).hold(9, R.but(chest=(21, 0, 0), look=(-18, 2, 0))).hold(9, R).to(12, froh, "out").hold(16, froh.but(look=(-13, -5, -4))).to(11, S)
    out.append(c)
    return out


def everyday() -> list[Clip]:
    from .truppen_moves import _captive, body
    fang = [c for c in _captive(S) if c.name in ("ergibt", "ergeben")]
    return gaenge() + herumstehen() + gesten() + handwerk() + genuss() + schlafen() + fest() + hof() + kroenung() + tanz() + ball() + gesandtschaft() + garten() + spielleute() + fang + [c for c in body(S, weight=0.9) if c.name in ("taumelt", "faellt", "faellt2")]


#: Marken und Dauern prüft truppen_export; so viel darf das Werkzeug in den Boden
GROUND = {"hackt": 2.0, "werkt_feld": 1.0, "werkt_besen": 2.0, "werkt_stab": 1.0, "steht_stab": 1.0, "geht_stab": 1.0, "erntet": 1.0}
