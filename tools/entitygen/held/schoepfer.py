"""
Die Waffen Schrollis in der Hand eines Spielers (seit Vorschau 29): der Himmelsspeer („himmel“) und die Lichtklinge („licht“). Gerechnet wie alle Hiebe (waffen.py):
Jeder beginnt, wo der letzte endet. Dazu ihre Fähigkeiten: der Wirbel und der Ansturm des Speers, die Lichtsichel und die Weltenklinge.
"""
from __future__ import annotations

import math

import numpy as np

from .clips import R, arm, beine, schleife, turn, plus
from .moves import Clip, State
from .rig import Rig
from .stil import STAND, Kette, ruhig
from .waffen import getragen, links_vor, rechts_vor, tragen


def _seite(grad: float, schief: float = -0.14) -> tuple:
    """Wohin die Waffe zeigt, wenn sie an seiner Seite im Rad läuft: 0 vorn, 90 unten, 180 hinten, 270 oben."""
    w = math.radians(grad)
    return (schief, math.sin(w), -math.cos(w))


def _dach(grad: float, neig: float = 0.0) -> tuple:
    """… und wenn sie flach über seinem Kopf kreist: 0 vorn, 90 links von ihm, 180 hinten."""
    w = math.radians(grad)
    return (math.sin(w), neig, -math.cos(w))


def himmel() -> list:
    """Sein Speer: hoch geführt, die Spitze voran. Stoß, Rad an der Seite, ganze Drehung, Aufschwung im Sprung, Wirbel über dem Kopf und Sturz."""
    G = dict(lhold=1.0, lgrip=6.0)
    E = dict(relb=(-0.90, 0.30, 0.20))
    W = Rig(hip=(0, 1.9, 0.5), hipr=(6, 30, 0), chest=(1, 22, 0), rh=(-6.2, 2.6, 1.2), rup=(0.34, 0.16, -0.93), redge=(0, 0.985, 0.17), fr=(-3.0, 3.7, 34, 8, 0), fl=(2.6, -3.5, 6, 0, 0), **G, **E)
    k = Kette("himmel", W, takt=16, lang=24)
    # 1: der Stoß aus der hohen Deckung, mit weitem Ausfall
    k.hieb("1", Rig(hip=(0.3, 3.2, -3.8), hipr=(15, 4, 0), chest=(9, -8, 0), lhold=1.0, lgrip=3.4, **links_vor(6.6, 4.8, 36), **E),
           [((-6.8, 2.8, 3.4), (0.32, 0.10, -0.94)), ((-5.2, 3.4, -1.0), (0.20, 0.08, -0.97)), ((-2.4, 4.4, -6.4), (0.10, 0.03, -0.99))], ein=0.35, zurueck=[((-4.6, 3.8, -2.4), (0.24, 0.10, -0.96))])
    # 2: das Rad an seiner Seite: hinab, hinter ihm herum und von oben herunter
    k.hieb("2", Rig(hip=(-0.4, 2.7, -3.0), hipr=(18, 10, 0), chest=(13, 4, 0), lhold=0.0, lh=(6.4, 6.0, -4.6), **rechts_vor(5.4, 4.2, 28), **E),
           [((-6.0, 6.4, -3.6), _seite(58)), ((-6.9, 7.2, -1.2), _seite(140)), ((-6.9, 5.4, 0.6), _seite(222)), ((-6.3, 2.2, -1.2), _seite(290)), ((-4.6, 3.4, -6.0), _seite(338, -0.05)), ((-3.2, 7.4, -7.0), _seite(378, 0.02)),
            ((-2.8, 9.2, -5.4), _seite(402, 0.06))], tau=4.9, treffer=5.4, zurueck=[((-4.4, 6.4, -4.4), (0.16, 0.10, -0.98))])
    # 3: einmal um sich selbst, das Blatt zieht den weiten Kreis
    k.hieb("3", Rig(hip=(0.6, 2.8, -2.6), hipr=(10, -24, 0), chest=(6, -28, 2), lhold=1.0, lgrip=4.0, **links_vor(5.4, 4.2, 30)),
           [((-6.6, 6.8, -2.0), (-0.84, 0.18, -0.51)), ((-3.6, 6.8, -5.8), (-0.34, 0.08, -0.94)), ((0.8, 7.0, -6.4), (0.56, 0.04, -0.83)), ((3.6, 7.2, -3.4), (0.97, 0.04, 0.10))], tau=4.7, wirbel=360.0, treffer=4.2, satz=2.6,
           zurueck=[((0.6, 7.0, -4.4), (0.66, -0.10, -0.74)), ((-3.6, 5.2, -2.6), (0.34, 0.06, -0.94))])
    # 4: aus der Tiefe herauf, im Sprung
    k.hieb("4", Rig(hip=(-0.4, 0.4, -2.2), hipr=(-4, 22, 0), chest=(-12, 30, -3), lhold=1.0, lgrip=5.0, **rechts_vor(4.6, 3.6, 30)),
           [((3.0, 9.4, -4.4), (0.78, 0.56, -0.28)), ((0.2, 8.6, -7.0), (0.36, 0.40, -0.84)), ((-3.8, 5.4, -7.4), (-0.20, -0.22, -0.95)), ((-6.2, 1.2, -4.6), (-0.48, -0.78, -0.40)), ((-6.6, -0.8, -1.6), (-0.42, -0.90, 0.10))],
           luft=5.0, treffer=3.0, zurueck=[((-6.6, 1.4, -0.4), (-0.10, -0.70, -0.70))])
    # 5: über dem Kopf gewirbelt, hoch in die Luft und mit beiden Händen hinab
    dach = [((-1.6 + 0.9 * math.sin(math.radians(g)), -5.2, -2.0 - 0.9 * math.cos(math.radians(g))), _dach(g, -0.10)) for g in (-60, 30, 120, 210, 300)]
    k.hieb("5", Rig(hip=(0, 4.0, -3.4), hipr=(27, 0, 0), chest=(20, -4, 0), lhold=1.0, lgrip=4.6, **links_vor(5.6, 4.4, 36)),
           dach + [((-2.2, -4.6, -3.6), (0.04, -0.62, -0.78)), ((-2.2, 2.0, -7.0), (0.04, 0.16, -0.98)), ((-1.8, 8.6, -6.0), (0.04, 0.68, -0.73))], tau=6.8, treffer=8.2, luft=9.0, zurueck=[((-4.0, 6.2, -3.4), (0.20, 0.16, -0.97))])
    ruhe = STAND.but(rh=(-8.0, 7.0, -3.2), rup=(-0.04, -0.995, -0.08), redge=(0, 0.08, -0.995), relb=(-0.7, 0.7, 0.2), lh=(5.2, 10.8, 1.6), fr=(-2.3, 1.0, 14, 0, 0))
    vor = len(k.clips)
    k.hieb("sprung", Rig(hip=(0, 4.2, -2.8), hipr=(28, 2, 0), chest=(20, -4, 0), lhold=1.0, lgrip=4.4, **links_vor(5.2, 4.0, 34)),
           [((-4.6, -4.2, 0.8), (0.14, 0.30, -0.94)), ((-3.2, 0.8, -4.4), (0.10, 0.62, -0.78)), ((-2.2, 7.2, -5.6), (0.06, 0.84, -0.54))], weiter=False, treffer=3.6, zurueck=[((-4.6, 5.0, -2.6), (0.24, 0.20, -0.95))],
           ab=Rig(hip=(0, -0.6, 0), hipr=(-10, 14, 0), chest=(-20, 10, 0), rh=(-4.6, -5.0, 2.4), rup=(0.18, 0.24, -0.95), relb=(-0.95, 0.10, 0.1), lhold=1.0, lgrip=5.0, free=0.9, legr=(-34, 2, 70), legl=(20, -2, 48)))
    k.hieb("sturm", Rig(hip=(0, 3.2, -4.2), hipr=(26, 0, 0), chest=(8, -6, 0), lhold=1.0, lgrip=3.0, **rechts_vor(6.8, 5.2, 38), **E),
           [((-6.8, 3.6, 3.0), (0.28, 0.06, -0.96)), ((-4.6, 4.4, -2.0), (0.16, 0.04, -0.99)), ((-2.2, 5.0, -6.6), (0.06, 0.0, -1.0))], weiter=False, zurueck=[((-4.6, 4.0, -2.4), (0.26, 0.08, -0.96))],
           ab=Rig(hip=(0, 1.8, -0.6), hipr=(18, 28, 0), chest=(6, 22, 0), rh=(-6.4, 3.2, 2.6), rup=(0.30, 0.08, -0.95), redge=(0, 0.99, 0.08), **links_vor(4.4, 3.8), **G, **E))
    fall = k.clips[vor:]
    del k.clips[vor:]
    return getragen("himmel", ruhe, W) + k.clips + fall + _himmel_kuenste(W)


def _himmel_kuenste(W: Rig) -> list:
    """Der Wirbel (rechte Taste halten) und der Ansturm (loslassen)."""
    S = beine(STAND.but(hip=(0, 1.2, 0), hipr=(5, 0, 0), chest=(-6, 0, 0), relb=(-0.95, 0.20, 0.1), lelb=(0.95, 0.20, 0.1)), "l", 3.8, 2.4)

    def dach(a):
        """Von außen: Der Speer kreist flach über seinem Kopf, die Hände geben ihn einander weiter."""
        s = State.of(S.but(rh=(-1.4, -6.0, -2.2), rup=(0, 0, -1), redge=(1, 0, 0)))
        turn(s, "rq", (0.10, -1.0, 0.0), -math.degrees(a))
        s["rh"] = np.array([-1.5 + 1.5 * math.sin(a), -5.8 + 0.3 * math.cos(a), -2.0 - 1.5 * math.cos(a)])
        s["lh"] = np.array([1.4 - 1.5 * math.sin(a), -5.6 - 0.3 * math.cos(a), -2.0 + 1.2 * math.cos(a)])
        plus(s, hipr=(0, 9 * math.sin(a), 0), chest=(0, 12 * math.sin(a), 4 * math.cos(a)))
        return s

    def rad(a):
        """Aus der eigenen Sicht: Das Rad steht vor ihm."""
        s = State.of(S.but(rh=(-0.6, 7.2, -9.6), rup=(0, -1, 0), redge=(-1, 0, 0)))
        turn(s, "rq", (0.16, 0.0, -1.0), math.degrees(a))
        s["rh"] = np.array([-0.6 + 1.2 * math.sin(a), 7.2 - 0.9 * math.cos(a), -9.6])
        s["lh"] = np.array([1.0 - 1.8 * math.sin(a), 7.2 + 1.3 * math.cos(a), -9.2])
        return s
    out = [schleife("himmel_wirbel", 6, dach), schleife("himmel_wirbel_ich", 6, rad)]
    # der Ansturm: fast waagrecht hinter dem Speer her
    L = Rig(hip=(0, 2.6, -3.0), hipr=(44, 4, 0), chest=(8, -6, 0), look=(-34, 0, 0), rh=(-3.4, 6.2, -8.2), rup=(0.05, 0.02, -1.0), redge=(0, 1, -0.02), relb=(-0.9, 0.3, 0.2), lhold=1.0, lgrip=3.0, free=0.85, legr=(34, 2, 20), legl=(8, -2, 58))
    c = Clip("himmel_stoss", W)
    c.to(1.8, L, "snap").mark("hit").hold(5.0).to(7.0, W)
    out.append(c)
    i = Rig(rh=(-9.0, 9.8, -3.6), rup=(0.08, -0.60, -0.80), redge=(0, 0.80, -0.60), relb=(-0.8, 0.2, 0.8), lhold=1.0, lgrip=6.0)
    c = Clip("himmel_stoss_ich", i)
    c.to(1.6, i.but(rh=(-2.6, 6.6, -12.0), rup=(0.10, -0.10, -0.99), redge=(0, 0.99, -0.10), lgrip=3.0), "snap").mark("hit").hold(5.0).to(7.0, i)
    out.append(c)
    return out


def licht() -> list:
    """Seine Klinge: weite, runde Schnitte ohne Halt, dazwischen eine ganze Drehung und ein Sprung; die freie Hand schwingt wie ein Flügel mit."""
    W = Rig(hip=(0, 1.3, 0.3), hipr=(3, 20, 0), chest=(0, 18, 0), rh=(-7.8, 2.6, -2.4), rup=(-0.20, -0.84, 0.50), redge=(0, -0.51, -0.86), lh=(4.4, 4.6, -8.2), lelb=(0.7, 0.7, 0.0), fr=(-2.9, 3.4, 30, 8, 0), fl=(2.5, -3.4, 4, 0, 0))
    k = Kette("licht", W, takt=11.5, lang=24)
    FLUEGEL = (10.4, 3.4, 2.6)                                                   # so weit breitet sich der freie Arm aus
    # 1: von rechts oben weit nach links unten
    k.hieb("1", Rig(hip=(0.5, 2.3, -2.6), hipr=(12, -22, 0), chest=(9, -34, 2), lh=FLUEGEL, **links_vor(5.6, 4.2, 30)),
           [((-8.6, 0.8, -3.8), (-0.58, -0.78, 0.22)), ((-6.0, 2.6, -8.6), (-0.52, -0.50, -0.69)), ((-0.8, 5.6, -10.8), (0.08, 0.04, -1.0)), ((4.6, 8.0, -7.4), (0.80, 0.36, -0.48)), ((6.6, 8.8, -3.2), (0.84, 0.44, 0.32))],
           zurueck=[((3.4, 7.2, -7.0), (0.78, -0.20, -0.59)), ((-3.4, 4.8, -7.4), (-0.02, -0.92, -0.38))])
    # 2: in einem Zug zurück und hinauf
    k.hieb("2", Rig(hip=(-0.6, 0.9, -2.2), hipr=(-1, 28, 0), chest=(-9, 38, -4), lh=(6.8, 6.4, -5.4), **rechts_vor(5.0, 3.8, 26)),
           [((5.0, 8.8, -6.4), (0.84, 0.40, -0.36)), ((0.6, 7.0, -10.4), (0.34, 0.16, -0.93)), ((-5.2, 3.2, -9.6), (-0.42, -0.34, -0.84)), ((-9.4, -0.6, -4.6), (-0.72, -0.66, -0.20)), ((-9.8, -2.0, -0.4), (-0.52, -0.72, 0.46))],
           zurueck=[((-9.0, 1.4, -2.0), (-0.36, -0.82, 0.44))])
    # 3: einmal um sich selbst, waagrecht durch
    k.hieb("3", Rig(hip=(0.6, 2.2, -2.4), hipr=(7, -24, 0), chest=(4, -36, 2), lh=FLUEGEL, **links_vor(5.2, 4.0, 28)),
           [((-9.6, 4.0, -3.0), (-0.92, -0.06, -0.38)), ((-4.6, 4.8, -9.6), (-0.40, 0.02, -0.91)), ((1.6, 5.4, -10.2), (0.46, 0.04, -0.89)), ((6.8, 5.8, -5.6), (0.96, 0.02, -0.28)), ((7.8, 5.8, -1.8), (0.90, -0.02, 0.44))],
           tau=4.0, wirbel=360.0, treffer=3.6, satz=2.4, zurueck=[((4.0, 5.8, -7.0), (0.76, -0.40, -0.52)), ((-3.6, 4.4, -7.6), (0.0, -0.92, -0.39))])
    # 4: von links oben nach rechts unten
    k.hieb("4", Rig(hip=(-0.5, 2.5, -2.4), hipr=(14, 20, 0), chest=(9, 30, -2), lh=(7.4, 7.0, -3.4), **rechts_vor(5.4, 4.2, 30)),
           [((5.6, 1.6, -5.2), (0.70, -0.68, -0.22)), ((1.6, 2.2, -9.8), (0.40, -0.48, -0.78)), ((-4.0, 5.6, -10.0), (-0.22, 0.06, -0.97)), ((-8.4, 8.8, -5.8), (-0.68, 0.52, -0.52)), ((-9.4, 9.8, -1.4), (-0.66, 0.66, 0.36))],
           zurueck=[((-9.2, 7.0, -3.6), (-0.62, -0.10, -0.78)), ((-8.6, 3.8, -4.0), (-0.34, -0.90, -0.28))])
    # 5: im Sprung, mit beiden Händen vom Himmel auf den Boden
    G = dict(lhold=1.0, lgrip=-2.6)
    k.hieb("5", Rig(hip=(0, 4.0, -3.2), hipr=(27, -2, 0), chest=(21, -4, 0), **links_vor(5.8, 4.4, 36), **G),
           [((-7.0, 3.4, -2.0), (-0.36, -0.36, 0.86)), ((-3.0, -4.8, -1.2), (-0.06, -0.34, 0.94)), ((-2.0, -4.0, -6.6), (0, -0.90, -0.44)), ((-1.6, 3.6, -10.6), (0, -0.06, -1.0)), ((-1.2, 10.4, -7.6), (0, 0.62, -0.78))],
           tau=5.0, treffer=5.2, luft=8.0, zurueck=[((-2.8, 7.4, -7.8), (0.0, -0.24, -0.97)), ((-5.6, 4.8, -6.2), (-0.10, -0.88, -0.46))])
    ruhe = STAND.but(rh=arm(R, 4, 18, 9), rup=(-0.16, 0.56, -0.81), redge=(0, 0.82, 0.57), fr=(-2.3, 1.2, 14, 0, 0))
    vor = len(k.clips)
    hoch = Rig(hip=(0, -0.6, 0), hipr=(-10, 6, 0), chest=(-20, 6, 0), rh=(-2.6, -5.6, 0.8), rup=(-0.04, -0.40, 0.92), redge=(0, -0.92, -0.40), free=0.9, legr=(-34, 2, 70), legl=(20, -2, 48), **G)
    k.hieb("sprung", Rig(hip=(0, 4.2, -2.8), hipr=(28, -4, 0), chest=(20, -6, 0), **links_vor(5.4, 4.2, 34), **G),
           [((-2.4, -5.2, -3.4), (-0.02, -0.98, -0.20)), ((-1.8, 3.0, -10.4), (0, -0.14, -0.99)), ((-1.2, 10.6, -7.4), (0, 0.64, -0.77))], ab=hoch, weiter=False, schritt=(0.0, 0.8), zurueck=[((-4.4, 5.8, -7.0), (0.0, -0.40, -0.92))])
    ab = Rig(hip=(0, 2.0, -1), hipr=(18, 28, 0), chest=(8, 28, 0), rh=(-9.6, 6.0, 1.4), rup=(-0.74, 0.16, 0.66), redge=(-0.66, 0, -0.75), lh=(4.0, 6.4, -6.8), **links_vor(4.4, 3.8))
    k.hieb("sturm", Rig(hip=(0.4, 3.0, -2.8), hipr=(22, -28, 0), chest=(8, -36, 2), lh=FLUEGEL, **rechts_vor(6.0, 4.6, 34)),
           [((-9.8, 6.4, -4.0), (-0.90, 0.10, -0.42)), ((-3.4, 6.2, -10.4), (-0.20, 0.04, -0.98)), ((4.0, 5.4, -8.4), (0.80, -0.08, -0.59)), ((7.6, 4.2, -2.8), (0.90, -0.24, 0.36))], ab=ab, weiter=False,
           zurueck=[((2.0, 5.4, -7.4), (0.60, -0.56, -0.57)), ((-4.6, 4.6, -7.0), (-0.04, -0.92, -0.38))])
    fall = k.clips[vor:]
    del k.clips[vor:]
    return tragen("licht", ruhe, W, (-8.0, 9.4, -1.0), (-0.26, 0.40, -0.88), (-9.2, 8.4, 2.4), (-0.36, 0.34, 0.87)) + k.clips + fall + _licht_kuenste(W)


def _licht_kuenste(W: Rig) -> list:
    """Die Lichtsichel (ein Zug quer durch, die freie Hand reißt auf) und die Weltenklinge (hoch erhoben, sie wächst, und hinab)."""
    k = Kette("licht", W, takt=9.0, lang=24)
    k.hieb("sichel", Rig(hip=(0.5, 2.0, -3.0), hipr=(8, -28, 0), chest=(4, -40, 2), lh=(10.6, 3.0, 2.8), **links_vor(5.6, 4.2, 30)),
           [((-9.4, 3.6, -2.4), (-0.94, -0.10, -0.10)), ((-4.8, 4.2, -9.4), (-0.46, -0.04, -0.89)), ((2.0, 4.6, -10.4), (0.52, -0.02, -0.85)), ((7.6, 4.6, -5.4), (0.98, -0.06, -0.14))], tau=2.9, treffer=2.6,
           zurueck=[((3.0, 5.0, -7.4), (0.72, -0.48, -0.50)), ((-4.0, 4.0, -7.4), (-0.02, -0.92, -0.38))])
    sichel = k.clips.pop()
    G = dict(lhold=1.0, lgrip=-2.6)
    hoch = Rig(hip=(0, 0.2, 0.4), hipr=(-5, 4, 0), chest=(-15, 4, 0), look=(-10, 0, 0), rh=(-1.8, -6.2, -2.4), rup=(0.0, -0.995, 0.10), redge=(0, -0.10, -0.995), fr=(-3.2, 3.0, 26, 4, 0), fl=(3.0, -2.6, 4, 0, 0), **G)
    c = Clip("licht_welt", W, lift=1.0)
    c.to(5.0, hoch, "io").to(7.0, hoch.but(hip=(0, -0.3, 0.8), chest=(-19, 4, 0), rh=(-1.8, -6.6, -1.2), rup=(0.0, -0.95, 0.31), redge=(0, -0.31, -0.95)), "io")
    c.to(2.0, beine(Rig(hip=(0, 3.4, -2.6), hipr=(26, 0, 0), chest=(22, 0, 0), rh=(-1.4, 7.6, -9.6), rup=(0.0, 0.10, -0.995), redge=(0, 0.995, 0.10), **G), "l", 5.0, 3.6), "strike").mark("hit").hold(6.0).to(7.0, W)
    i = Rig(rh=(-7.6, 6.4, -5.0), rup=(0.13, -0.90, -0.42), redge=(0.05, 0.42, -0.90), lhold=0.0, lh=(7.6, 13.4, 0.6))
    o = Rig(rh=(-1.8, 1.4, -9.0), rup=(0.0, -0.98, -0.18), redge=(0, 0.18, -0.98), **G)
    d = Clip("licht_welt_ich", i)
    d.to(5.0, o, "io").to(7.0, o.but(rh=(-1.8, 0.8, -8.2), rup=(0.0, -0.995, -0.05), redge=(0, 0.05, -0.995)), "io")
    d.to(2.0, o.but(rh=(-1.4, 7.2, -11.0), rup=(0.0, -0.06, -0.998), redge=(0, 0.998, -0.06)), "strike").mark("hit").hold(6.0).to(7.0, i)
    return [sichel, c, d]


def eigene_sicht() -> list:
    """Wie sie aus der eigenen Sicht ruhen (siehe mehr.ich)."""
    from .clips import ruht
    return [ruht("himmel_ich", Rig(rh=(-9.0, 9.8, -3.6), rup=(0.08, -0.60, -0.80), redge=(0, 0.80, -0.60), relb=(-0.8, 0.2, 0.8), lhold=1.0, lgrip=6.0), 64, amp=0.8, weight=0.25, weapon=0.5),
            ruht("licht_ich", Rig(rh=(-7.8, 6.6, -4.9), rup=(0.14, -0.88, -0.45), redge=(0.05, 0.45, -0.89), lh=(7.6, 13.4, 0.6)), 64, amp=0.8, weight=0.25, weapon=0.5)]
