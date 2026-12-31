"""
Was der Spieler sonst noch tut (seit 2.0): reiten, sitzen, rudern, gleiten, kriechen; Bogen, Armbrust, Wurf und Angel; Stäbe zum Zaubern.

Bogen, Armbrust und Wurfspeer liegen in der Hand, wie Minecraft sie zeigt. Darum steht hier nicht, wohin ihre Spitze zeigt, sondern wohin „oben“ (``rup``) und
„vorn“ (``redge``) ihres Bildes zeigen: beim gehobenen Arm von Minecraft oben nach oben und vorn nach vorn, beim Wurf (Arm über dem Kopf) oben nach hinten.
"""
from __future__ import annotations

import math

import numpy as np

from .clips import L, R, STEHT, Clip, Rig, State, arm, beine, lauf, plus, pumpt, ruht, schleife, schnitt, turn
from .moves import EASE, mixed


def haltungen() -> list[Clip]:
    out = []
    # ---- im Sattel: rittlings, die Zügel in den Händen
    # (die Knie gehen nach außen um den Leib des Pferds herum, die Füße hängen neben seinen Flanken)
    sattel = STEHT.but(hipr=(-3, 0, 0), chest=(5, 0, 0), rh=(-2.6, 7.4, -6.4), lh=(2.2, 7.2, -6.6), fr=(-7.3, -2.2, 26, 8, 3.2), fl=(7.3, -2.2, 26, 8, 3.2))

    def reitet(a):
        s = State.of(sattel)
        plus(s, hip=(0, 0.25 * math.sin(2 * a), 0), hipr=(1.5 * math.sin(2 * a), 0, 1.6 * math.sin(a)), chest=(-1.5 * math.sin(2 * a - 0.6), 0, -1.6 * math.sin(a)),
             rh=(0, 0.25 * math.sin(2 * a - 0.8), 0.3 * math.sin(2 * a)), lh=(0, 0.25 * math.sin(2 * a - 0.8), 0.3 * math.sin(2 * a)))
        return s
    out.append(schleife("reitet", 26, reitet))
    galopp = sattel.but(hip=(0, -1.2, -0.6), hipr=(18, 0, 0), chest=(9, 0, 0), rh=(-2.2, 5.6, -8.2), lh=(1.8, 5.4, -8.4), fr=(-7.3, -1.0, 24, 16, 3.6), fl=(7.3, -1.0, 24, 16, 3.6))

    def galoppiert(a):
        s = State.of(galopp)
        plus(s, hip=(0, 0.9 * math.sin(a), 0.3 * math.cos(a)), hipr=(5 * math.sin(a - 0.5), 0, 0), chest=(-5 * math.sin(a - 1.0), 0, 0),
             rh=(0, 0.7 * math.sin(a - 0.9), 0.9 * math.cos(a)), lh=(0, 0.7 * math.sin(a - 0.9), 0.9 * math.cos(a)))
        return s
    out.append(schleife("galoppiert", 9, galoppiert))
    # ---- auf den breiten Schultern eines Drachen
    breit = sattel.but(hipr=(4, 0, 0), chest=(8, 0, 0), rh=(-2.4, 8.6, -6.4), lh=(2.0, 8.4, -6.6), fr=(-9.2, -1.4, 34, 8, 5.2), fl=(9.2, -1.4, 34, 8, 5.2))

    def fliegt(a):
        s = State.of(breit)
        plus(s, hipr=(1.2 * math.sin(a), 0, 0), chest=(-1.6 * math.sin(a - 0.6), 0, 0), rh=(0, 0.2 * math.sin(a - 0.8), 0), lh=(0, 0.2 * math.sin(a - 0.8), 0))
        return s
    out.append(schleife("reitet_drachen", 40, fliegt))
    # ---- auf Stuhl und Bank; flach am Boden (Boot, Lore)
    out.append(ruht("sitzt", STEHT.but(hipr=(-3, 0, 0), chest=(4, 0, 0), rh=(-3.5, 10.4, -4.8), lh=(3.5, 10.4, -4.8), free=1.0, legr=(-87, 7, 84), legl=(-87, -7, 84)), 90, amp=0.9, weight=0.25))
    out.append(ruht("sitzt_flach", STEHT.but(hipr=(-6, 0, 0), chest=(8, 0, 0), rh=(-3.9, 9.6, -6.4), lh=(3.9, 9.6, -6.4), free=1.0, legr=(-93, 10, 17), legl=(-93, -10, 17)), 90,
                    amp=0.9, weight=0.25))

    def rudert(a):
        # beide Riemen zugleich: vorbeugen, eintauchen, durchziehen
        s = State.of(STEHT.but(free=1.0, legr=(-93, 10, 17), legl=(-93, -10, 17)))
        zug = math.sin(a)
        plus(s, hipr=(-2 - 13 * zug, 0, 0), chest=(6 - 9 * zug, 0, 0))
        for key, sx in (("rh", R), ("lh", L)):
            s[key] = np.array([sx * (6.0 + 0.8 * zug), 7.0 + 1.0 * math.cos(a), -6.4 + 3.4 * zug])
        return s
    out.append(schleife("rudert", 24, rudert))
    # ---- Elytren: gestreckt, die Arme nach hinten angelegt; kriechen im niedrigen Gang (beides dreht Minecraft in die Waagrechte)
    out.append(ruht("gleitet", STEHT.but(hipr=(3, 0, 0), chest=(-9, 0, 0), rh=arm(R, -20, 8, 24), lh=arm(L, -20, 8, 24), free=1.0, legr=(8, 3, 7), legl=(5, -3, 11)), 46, amp=1.6, weight=0.9))

    def kriecht(a):
        s = State.of(STEHT.but(chest=(-10, 0, 0), hipr=(4, 0, 0), free=1.0))
        for key, elb, leg, sx, ph in (("rh", "relb", "legr", R, 0.0), ("lh", "lelb", "legl", L, math.pi)):
            u = 0.5 + 0.5 * math.sin(a + ph)                                     # 1: weit vorn
            s[key] = np.array([sx * (4.6 - 0.6 * u), 1.6 - 6.4 * u, -4.4 + 1.2 * u])
            s[elb] = np.array([sx * 1.0, 0.2, 0.1])
            k = 0.5 - 0.5 * math.sin(a + ph + 0.3)                               # das andere Bein schiebt
            s[leg] = np.array([-8 - 30 * k, sx * -(8 + 26 * k), 14 + 58 * k])
        plus(s, chest=(0, 8 * math.sin(a), 6 * math.sin(a)), hipr=(0, -5 * math.sin(a), -5 * math.sin(a)))
        return s
    out.append(schleife("kriecht", 22, kriecht))
    return out


def fernkampf() -> list[Clip]:
    out = []
    # ---- der Bogen: die rechte Hand hält ihn vor, die linke zieht die Sehne bis zur Wange. Die Sehne liegt 2 (ruhig) bis 8 (gespannt) hinter der Faust.
    halt = dict(rup=(0, -1, 0), redge=(0, 0, -1), relb=(-0.6, 0.9, 0.2), lelb=(0.9, 0.1, 0.8))

    def bogen(palm, zug, **kw) -> Rig:
        return STEHT.but(rh=palm, lh=(palm[0] + 1.6, palm[1] + 0.7, palm[2] + zug), **halt, **kw)
    vor = dict(fr=(-2.4, -2.8, 6, 0, 0), fl=(2.6, 2.6, 34, 0, 0))
    c = Clip("bogen_spannt", bogen((-3.0, 6.6, -6.6), 2.6, hip=(0, 0.5, 0), hipr=(5, -12, 0), chest=(4, -8, 0), **vor))
    c.to(5, bogen((0.4, 2.6, -10.4), 3.6, hip=(0, 0.8, 0), hipr=(1, -20, 0), chest=(-1, -14, 0), **vor), "out")
    c.to(13, bogen((1.0, 2.0, -11.0), 8.3, hip=(0, 1.0, 0.2), hipr=(-1, -24, 0), chest=(-3, -20, 0), **vor), "out")
    c.to(2, bogen((1.0, 2.0, -11.0), 8.5, hip=(0, 1.0, 0.2), hipr=(-1, -24, 0), chest=(-3, -21, 0), **vor))
    out.append(c)
    c = Clip("bogen_los", bogen((1.0, 2.0, -11.0), 8.5, hip=(0, 1.0, 0.2), hipr=(-1, -24, 0), chest=(-3, -21, 0), **vor))
    los = bogen((0.8, 2.2, -11.2), 2.4, hip=(0, 0.9, 0), hipr=(1, -24, 0), chest=(-1, -26, 0), **vor)
    c.to(1.4, los.but(lh=(6.4, 1.6, 1.4)), "snap").mark("hit").hold(1.8).to(6.0, STEHT.but(rup=(-0.05, 0.10, -0.99), redge=(0, 0.99, 0.10)))
    out.append(c)
    # ---- die Armbrust: Kolben an der Schulter, die Linke stützt den Schaft
    ziel = beine(STEHT.but(hipr=(4, 18, 0), chest=(4, 12, 0), rh=(-3.4, 3.9, -4.8), rup=(0, -1, 0), redge=(0.295, 0, -0.955), relb=(-0.9, 0.5, 0.4), lh=(-1.4, 4.4, -8.4), lelb=(0.6, 1.0, 0.1)), "l", 2.6, 1.2)
    out.append(ruht("armbrust_zielt", ziel, 60, amp=0.7, weight=0.4, weapon=0.15))
    c = Clip("armbrust_los", ziel)
    c.to(0.9, ziel.but(rh=(-3.4, 3.4, -3.6), lh=(-1.4, 3.8, -7.2), rup=(0.03, -0.98, 0.18), redge=(0.29, -0.18, -0.94), chest=(-2, 14, 0)), "snap").mark("hit").to(5.4, ziel)
    out.append(c)
    # spannen: vor dem Bauch, die Linke zieht die Sehne zum Leib
    bauch = STEHT.but(hip=(0, 0.8, 0.4), hipr=(12, 10, 0), chest=(12, 6, 0), rh=(-4.6, 7.8, -5.0), rup=(0.10, -0.80, -0.60), redge=(0.50, 0.55, -0.67), relb=(-0.9, 0.3, 0.6), lh=(0.6, 9.4, -9.4),
                      lelb=(1.0, 0.2, 0.3), fr=(-2.6, 1.4, 16, 0, 0), fl=(2.6, -1.6, 8, 0, 0))
    c = Clip("armbrust_spannt", bauch.but(lh=(3.6, 9.0, -8.2)))
    c.to(4, bauch, "out").to(16, bauch.but(hipr=(6, 14, 0), chest=(2, 14, 0), lh=(-1.8, 7.4, -5.6)), "io").to(2, bauch.but(hipr=(8, 12, 0), chest=(5, 10, 0), lh=(-1.0, 8.4, -7.0)), "out")
    c.to(3, ziel.but(rh=(-4.0, 5.6, -5.2), lh=(-0.6, 6.0, -8.2)), "io")
    out.append(c)
    # ---- Wurf: der Speer liegt über der Schulter, die Linke zeigt aufs Ziel
    wurf = beine(STEHT.but(hipr=(-4, 34, 0), chest=(-8, 28, 0), rh=(-7.4, -1.6, 3.0), rup=(0, 0, 1), redge=(0, -1, 0), relb=(-1.0, 0.7, -0.2), lh=(2.6, 2.4, -9.6), lelb=(0.7, 0.8, 0.0)), "l", 3.4, 1.6)
    out.append(ruht("wurf_zielt", wurf, 48, amp=1.2, weight=0.5, weapon=0.2))
    c = Clip("wurf_los", wurf, lift=1.6)
    c.through(2.0, [(0.45, dict(rh=(-6.2, -3.8, -4.0))), (1.0, dict(rh=(-1.6, 3.4, -10.4)))],
              beine(wurf.but(hipr=(18, -20, 0), chest=(14, -26, 0), rh=(-1.6, 3.4, -10.4), relb=(-0.6, 0.8, 0.3), lh=(8.2, 7.6, 3.0), lelb=(0.6, 0.4, 0.9)), "l", 4.2, 2.6), "strike", go=3)
    c.mark("hit", 1.2).to(1.8, beine(wurf.but(hipr=(20, -24, 0), chest=(16, -30, 0), rh=(2.2, 9.0, -6.8), relb=(-0.6, 0.4, 0.8), lh=(8.0, 7.4, 3.4), lelb=(0.6, 0.4, 0.9)), "l", 4.0, 2.4), "out").to(6.0, STEHT)
    out.append(c)
    # ein kleiner Wurf aus dem Handgelenk (Schneeball, Trank, Perle)
    c = Clip("wirft", STEHT)
    c.to(1.0, STEHT.but(hipr=(-3, 16, 0), chest=(-6, 20, 0), rh=(-7.8, -1.0, 2.0), relb=(-1.0, 0.7, -0.2), lh=(4.0, 6.0, -6.4)), "out")
    c.through(1.8, [(0.5, dict(rh=(-5.8, -2.8, -5.4))), (1.0, dict(rh=(-1.8, 5.0, -9.6)))], STEHT.but(hipr=(11, -12, 0), chest=(10, -18, 0), rh=(-1.8, 5.0, -9.6), lh=(7.4, 8.4, 1.0), fr=(-2.3, 1.8, 12, 12, 0), fl=(2.2, -1.8, 6, 0, 0)), "strike")
    c.mark("hit", 1.9).to(5.0, STEHT)
    out.append(c)
    # ---- die Angel: halten, während die Schnur draußen ist; auswerfen und einholen
    angel = STEHT.but(hipr=(-2, 8, 0), chest=(3, 4, 0), rh=(-4.6, 7.4, -5.4), rup=(0.08, -0.36, -0.93), redge=(0, 0.93, -0.36), lh=(-1.0, 8.8, -4.6), lelb=(0.8, 0.4, 0.5), fr=(-2.5, 1.6, 14, 0, 0), fl=(2.4, -1.4, 6, 0, 0))
    out.append(ruht("angel_wartet", angel, 80, amp=1.0, weight=0.7, weapon=1.2))
    c = Clip("angel_wirft", angel)
    c.to(1.6, angel.but(hipr=(-5, 18, 0), chest=(-8, 16, 0), rh=(-6.6, -0.6, 1.2), rup=(-0.12, -0.50, 0.86), redge=(0, -0.86, -0.50), lh=(3.4, 6.6, -5.8)), "out")
    schnitt(c, 3.0, angel.but(hipr=(9, -4, 0), chest=(8, -8, 0), lh=(4.6, 8.6, -4.6)), (1, 0, 0), 138, [(-5.6, 0.4, -5.6), (-3.6, 5.4, -9.2)])
    c.mark("hit", 2.8).to(5.0, angel)
    out.append(c)
    return out


def zauber() -> list[Clip]:
    """Stäbe stehen aufrecht neben ihm; gezaubert wird mit einem Stoß, einem Bogen oder aus der Höhe."""
    A = dict(rup=(-0.05, -0.996, -0.06), redge=(0, 0.06, -0.998), relb=(-0.9, 0.8, 0.3))
    S = STEHT.but(rh=(-7.8, 7.0, -4.2), fr=(-2.3, 1.0, 14, 0, 0), **A)
    W = beine(Rig(hipr=(4, 14, 0), chest=(3, 8, 0), rh=(-6.6, 6.2, -5.6), rup=(-0.12, -0.94, -0.32), redge=(0, 0.32, -0.94), relb=(-0.9, 0.6, 0.4), lh=(5.0, 5.6, -7.0)), "l", 2.8, 1.4)
    out = [ruht("zauber_steht", S, 88, weapon=0.25), ruht("zauber_wacht", W, 56, amp=1.4, weight=0.7, weapon=0.8)]

    def trag(l, w):
        pump = pumpt(None, l)

        def fn(s, a):
            pump(s, a)
            # er setzt ihn auf wie einen Wanderstab: vor, auf, zurück
            plus(s, rh=(0, -0.7 * max(0.0, math.cos(a)), -1.5 * math.cos(a - 0.4)))
            turn(s, "rq", (1, 0, 0), -w * math.sin(a - 0.4))
        return fn
    out.append(lauf("zauber_laeuft", S, 14, 48, 0.32, 3.4, 5.0, 8.0, 1.3, 8, hop=1.0, arms=trag((36, 32, 46, 76, 8), 9)))
    renn = STEHT.but(rh=(-7.8, 8.2, -3.4), rup=(-0.10, -0.56, -0.82), redge=(0, 0.82, -0.56), relb=(-0.6, 0.3, 0.9))
    out.append(lauf("zauber_rennt", renn, 11.5, 52, 0.27, 5.0, 8.0, 17.0, 1.5, 10, hop=1.6, arms=trag((58, 44, 70, 100, 9), 6), toe=42))
    # 1: Stoß nach vorn, die Spitze zeigt aufs Ziel
    c = Clip("zauber_1", W, lift=1.4)
    c.to(1.0, W.but(hipr=(2, 24, 0), chest=(-2, 20, 0), rh=(-7.4, 5.4, -1.6), rup=(-0.20, -0.86, -0.46), redge=(0, 0.46, -0.86), lh=(3.4, 5.0, -8.6)), "out")
    c.to(1.8, beine(W.but(hipr=(11, -12, 0), chest=(8, -20, 0), rh=(-2.4, 4.0, -10.4), rup=(0.10, -0.42, -0.90), redge=(0, 0.90, -0.42), lh=(8.6, 6.0, 2.0)), "l", 4.0, 2.2), "snap", go=2.5).mark("hit").hold(2.0).to(5.6, W)
    out.append(c)
    # 2: ein weiter Bogen von links nach rechts
    c = Clip("zauber_2", W, lift=1.4)
    c.to(1.2, W.but(hipr=(6, -14, 0), chest=(4, -26, 0), rh=(1.6, 5.8, -7.4), rup=(0.74, -0.52, -0.42), redge=(-0.5, 0, -0.86), lh=(6.8, 7.6, -3.6)), "out")
    schnitt(c, 3.2, beine(W.but(hipr=(3, 20, 0), chest=(-2, 26, 0), lh=(5.4, 5.8, -6.4)), "l", 3.0, 1.6), (0.10, 1, 0), 150, [(-2.6, 4.6, -9.4), (-7.4, 3.8, -6.2)], go=1.5)
    c.mark("hit", 2.6).to(5.6, W)
    out.append(c)
    # 3: hoch über den Kopf und auf den Boden gestoßen
    c = Clip("zauber_3", W, lift=1.4)
    c.to(1.6, W.but(hip=(0, 0.2, 0), hipr=(-6, 6, 0), chest=(-10, 4, 0), rh=(-5.0, -1.8, -5.4), rup=(0.0, -0.99, -0.12), redge=(0, 0.12, -0.99), lh=(5.4, -0.6, -5.4), lelb=(0.9, 0.6, 0.2)), "out")
    c.to(1.8, beine(W.but(hipr=(14, 0, 0), chest=(10, 0, 0), rh=(-4.6, 8.0, -7.0), rup=(0.0, -0.995, -0.10), redge=(0, 0.10, -0.995), lh=(7.4, 8.4, 1.6)), "l", 3.4, 2.8), "in").mark("hit").shake(2.4, 0.6).to(6.0, W)
    out.append(c)
    return out


def ich() -> list[Clip]:
    """
    Wie die Waffe aus der eigenen Sicht ruht (``<art>_ich``): Das Auge sitzt dafür etwas tiefer und hinter dem Leib (client/moves/FirstPersonMoves), sonst wären die
    Hände nie im Bild. Die Hiebe sind dieselben wie von außen.
    """
    weg = dict(lh=(7.6, 13.4, 0.6))
    zwei = lambda griff: dict(lhold=1.0, lgrip=griff)  # noqa: E731
    lage = {
        "schwert": Rig(rh=(-8.0, 6.7, -4.8), rup=(0.13, -0.90, -0.42), redge=(0.05, 0.42, -0.90), **weg),
        "dolch": Rig(rh=(-6.4, 6.6, -5.8), rup=(0.24, -0.66, -0.71), redge=(0.05, 0.72, -0.69), **weg),
        "axt": Rig(rh=(-7.8, 6.7, -4.8), rup=(0.10, -0.93, -0.36), redge=(0.05, 0.36, -0.93), **weg),
        "rapier": Rig(rh=(-6.2, 6.6, -6.2), rup=(0.20, -0.62, -0.76), redge=(0.05, 0.76, -0.64), **weg),
        "gross": Rig(rh=(-6.6, 6.6, -5.4), rup=(-0.05, -0.88, -0.47), redge=(0, 0.47, -0.88), **zwei(-3.4)),
        "hammer": Rig(rh=(-6.6, 6.8, -5.2), rup=(-0.07, -0.90, -0.43), redge=(0, 0.43, -0.90), **zwei(-5.0)),
        "stange": Rig(rh=(-9.4, 10.6, -4.0), rup=(0.06, -0.64, -0.77), redge=(0, 0.77, -0.64), relb=(-0.8, 0.2, 0.8), **zwei(6.0)),
        "stab": Rig(rh=(-9.2, 10.6, -4.0), rup=(0.08, -0.72, -0.69), redge=(0, 0.69, -0.72), relb=(-0.8, 0.2, 0.8), **zwei(6.6)),
        "zauber": Rig(rh=(-7.2, 7.2, -5.4), rup=(0.04, -0.96, -0.28), redge=(0, 0.28, -0.96), **weg),
        "werkzeug": Rig(rh=(-7.0, 6.4, -5.0), rup=(0.10, -0.92, -0.38), redge=(0.04, 0.38, -0.92), **weg),
        "faust": Rig(rh=(-7.0, 6.2, -6.4), relb=(-0.8, 0.9, 0.3), **weg),
    }
    return [ruht(f"{art}_ich", r, 64, amp=0.8, weight=0.25, weapon=0.5) for art, r in lage.items()]


def rest() -> list[Clip]:
    out = []

    def schwebt(a):
        s = State.of(STEHT.but(hipr=(5, 0, 0), chest=(-3, 0, 0), rh=arm(R, 4, 20, 20), lh=arm(L, 4, 20, 20), free=1.0, legr=(-12, 4, 22), legl=(8, -4, 26)))
        plus(s, hip=(0, 0.6 * math.sin(a), 0), rh=(0, 0.5 * math.sin(a - 0.8), 0), lh=(0, 0.5 * math.sin(a - 0.8), 0), legr=(3 * math.sin(a), 0, 0), legl=(-3 * math.sin(a), 0, 0))
        return s
    out.append(schleife("schwebt", 48, schwebt))
    # etwas in der Hand tragen: der Unterarm vor dem Leib
    out.append(ruht("traegt", STEHT.but(rh=arm(R, 6, 50, 5), lh=arm(L, 6, 50, 5)), 80, amp=0.9, weight=0.5))

    # mit bloßer Hand auf einen Block schlagen
    hoch = State.of(STEHT.but(hipr=(4, 18, 0), chest=(2, 14, 0), rh=(-6.6, 4.4, -2.0), lh=(5.0, 7.4, -5.4), fr=(-2.5, 1.8, 14, 0, 0), fl=(2.4, -1.8, 6, 0, 0)))
    tief = State.of(STEHT.but(hip=(0, 0.5, 0), hipr=(11, -10, 0), chest=(8, -14, 0), rh=(-2.6, 5.2, -10.6), lh=(6.6, 8.4, -1.6), fr=(-2.5, 1.8, 14, 10, 0), fl=(2.4, -1.8, 6, 0, 0)))

    def haut(a):
        u = (a / math.tau) % 1.0
        k = EASE["strike"](u / 0.42) if u < 0.42 else 1.0 - EASE["io"]((u - 0.42) / 0.58)
        return mixed(hoch, tief, k, k, 0.0)
    out.append(schleife("faust_haut", 8, haut))
    return out


def mehr() -> list[Clip]:
    return haltungen() + fernkampf() + zauber() + ich() + rest()
