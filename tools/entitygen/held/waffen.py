"""
Alle Waffen in fließenden Bewegungen (seit 31.12., 19 Uhr): je Waffenart Deckung, Hiebfolge, Hieb aus dem Fall und aus vollem Lauf, Gang. Gerechnet von
``stil.Kette``: Faust und Spitze laufen weich durch die genannten Orte, Hüfte, Brust, Arm und Klinge kommen nacheinander, jeder Hieb beginnt, wo der letzte endet.

Orte: x nach seiner Linken, y nach unten (Schulter 2, Taille 12, Boden 24), −z ist vorn. ``(Faust, wohin die Waffe zeigt)``.
"""
from __future__ import annotations

import math

from .clips import L, R, arm
from .rig import Rig
from .stil import RUHE_SCHWERT, STAND, Kette, gang, mit_schwert, pendel, ruhig

#: Füße im Ausfall: der linke vorn, der rechte vorn (weit, Ferse des hinteren Fußes)


def links_vor(vorn: float = 4.6, hinten: float = 3.6, ferse: float = 26, **kw) -> dict:
    return dict(fr=(-2.9, hinten, 30, ferse, 0), fl=(2.7, -vorn, 2, 0, 0), **kw)


def rechts_vor(vorn: float = 4.4, hinten: float = 3.4, ferse: float = 22, **kw) -> dict:
    return dict(fr=(-2.7, -vorn, 4, 0, 0), fl=(2.8, hinten, 28, ferse, 0), **kw)


HIN = (8.8, 6.6, 3.4)                                                            # die linke Hand schwingt nach hinten


def dolch() -> list:
    W = Rig(hip=(0, 1.4, 0.4), hipr=(8, 16, 0), chest=(8, 12, 0), rh=(-6.4, 6.0, -4.4), rup=(-0.10, -0.42, -0.90), redge=(0, 0.90, -0.42), lh=(3.6, 6.0, -7.0),
            fr=(-2.8, 2.6, 26, 8, 0), fl=(2.5, -2.8, 6, 0, 0))
    k = Kette("dolch", W, takt=7.7, lang=8)
    # 1: ein kurzer, schneller Stich
    k.hieb("1", Rig(hip=(0.4, 2.0, -2.6), hipr=(13, -16, 0), chest=(8, -28, 0), lh=(8.0, 6.8, 0.6), **links_vor()),
           [((-7.0, 5.6, -2.0), (-0.02, -0.12, -0.99)), ((-4.2, 5.0, -7.6), (0.10, -0.06, -0.99)), ((-1.0, 4.6, -11.6), (0.10, -0.04, -0.99))], ein=0.55, zurueck=[((-3.8, 5.6, -7.2), (0.02, -0.30, -0.95))])
    # 2: quer durch, von links nach rechts
    k.hieb("2", Rig(hip=(-0.4, 1.4, -1.8), hipr=(6, 20, 0), chest=(2, 32, -2), lh=(5.6, 6.2, -5.8), **rechts_vor(3.8, 3.0, 18)),
           [((3.0, 5.2, -8.6), (0.82, 0.06, -0.56)), ((-1.6, 4.6, -10.6), (0.10, -0.06, -0.99)), ((-6.8, 4.2, -7.8), (-0.74, -0.20, -0.64)), ((-9.6, 4.2, -2.8), (-0.90, -0.28, 0.34))],
           zurueck=[((-8.6, 4.8, -4.6), (-0.60, -0.50, -0.62))])
    # 3: von unten herauf
    k.hieb("3", Rig(hip=(0.4, 1.0, -2.2), hipr=(2, -16, 0), chest=(-8, -26, 0), lh=(7.6, 8.0, -1.0), **links_vor(4.4, 3.4)),
           [((-8.2, 9.0, -4.0), (-0.36, 0.56, -0.75)), ((-4.6, 8.2, -8.8), (-0.06, 0.34, -0.94)), ((-0.8, 3.4, -10.6), (0.20, -0.36, -0.91)), ((2.2, -1.8, -7.4), (0.34, -0.92, -0.16))],
           zurueck=[((-1.6, 2.2, -8.0), (0.10, -0.80, -0.58))])
    # 4: zweimal schnell hintereinander
    k.hieb("4", Rig(hip=(0.3, 2.3, -2.8), hipr=(16, -12, 0), chest=(10, -26, 0), lh=(8.0, 7.2, 0.4), **links_vor(4.8, 3.8, 30)),
           [((-3.4, 2.6, -6.4), (0.12, -0.30, -0.95)), ((-1.4, 3.4, -11.2), (0.06, -0.04, -1)), ((-4.8, 5.2, -6.0), (0.06, -0.02, -1)), ((-0.8, 6.0, -11.6), (0.06, 0.06, -1))],
           doppelt=5.2, treffer=2.2, zurueck=[((-3.8, 5.8, -7.4), (0.02, -0.26, -0.96))])
    ruhe = STAND.but(rh=arm(R, 4, 24, 5), rup=(-0.05, 0.10, -0.99), redge=(0, 0.99, 0.10), fr=(-2.3, 1.0, 12, 0, 0))
    return tragen("dolch", ruhe, W, (-7.4, 9.0, -1.6), (-0.12, 0.10, -0.99), (-8.6, 8.4, 0.6), (-0.20, 0.50, -0.84)) + k.clips + sprung(k) + sturm(k)


def tragen(art: str, ruhe: Rig, wacht: Rig, ort: tuple, rup: tuple, ort_r: tuple, rup_r: tuple, wippt: float = 5.0) -> list:
    """Stehen, Kampfstand und Gang mit einer Waffe in der Rechten; die Linke pendelt frei."""
    def quer(u):                                                                 # die Schneide nach unten, senkrecht zur Klinge
        x, y, z = u
        d = y
        e = (-x * d, 1 - y * d, -z * d)
        n = math.sqrt(sum(v * v for v in e)) or 1.0
        return tuple(v / n for v in e)
    return [ruhig(f"{art}_steht", ruhe), ruhig(f"{art}_wacht", wacht, 56, atem=1.1, last=0.7),
            gang(f"{art}_laeuft", STAND, *LAUF, arme=mit_schwert(pendel(38, 24, 26, 50, 8), ort, rup, quer(rup), 1.7, wippt), **LAUF_KW),
            gang(f"{art}_rennt", STAND, *RENN, arme=mit_schwert(pendel(58, 30, 46, 72, 10), ort_r, rup_r, quer(rup_r), 1.5, wippt * 1.2), **RENN_KW)]


LAUF, RENN = (13.3, 46, 0.36), (12.5, 56, 0.29)
LAUF_KW = dict(hub=2.2, ferse=2.9, neig=6.5, federn=1.5, tief=0.7, dreh=8, gegen=6, wiege=0.55, kipp=2.4, flug=0.9, zeh=40)
RENN_KW = dict(hub=3.4, ferse=4.1, neig=14, federn=1.9, tief=0.9, dreh=11, gegen=8, wiege=0.4, kipp=2.6, flug=1.7, zeh=48)


def sprung(k: Kette, zwei: dict | None = None, tief: float = 10.2) -> list:
    """Aus dem Fall: weit über den Kopf geholt, mit dem ganzen Gewicht herunter."""
    z = zwei or {}
    x = -2.0 if zwei else -5.6
    hoch = Rig(hip=(0, -0.4, 0), hipr=(-6, 6, 0), chest=(-16, 6, 0), rh=(x, -4.6, 0.6), rup=(-0.06, -0.50, 0.86), redge=(0, -0.86, -0.50), lh=(4.6, -2.0, -4.6), free=0.9, legr=(-30, 2, 64), legl=(16, -2, 44), **z)
    vor, wo = len(k.clips), k.wo
    k.hieb("sprung", Rig(hip=(0, 3.6, -2.2), hipr=(24, -6, 0), chest=(18, -10, 0), lh=(8.6, 8.0, 3.4), **links_vor(4.8, 3.6, 30), **z),
           [((x * 0.95, -5.0, -3.4), (-0.06, -0.98, -0.16)), ((x * 0.62, 2.8, -10.2), (-0.02, -0.16, -0.99)), ((x * 0.45, tief, -7.4), (0.02, 0.62, -0.78))], ab=hoch, weiter=False, schritt=(0.0, 0.8),
           zurueck=[((x * 0.8, 6.0, -7.4), (0.0, -0.40, -0.92))])
    k.wo = wo
    return [k.clips.pop(vor)]


def sturm(k: Kette, zwei: dict | None = None) -> list:
    """Aus vollem Lauf: tief am Gegner vorbei, die Klinge zieht quer durch."""
    z = zwei or {}
    if zwei:
        ab = Rig(hip=(0, 1.8, -1), hipr=(16, 26, 0), chest=(8, 24, 0), rh=(-6.4, 6.8, -1.8), rup=(-0.74, 0.12, 0.66), redge=(-0.6, 0, -0.75), **links_vor(4.0, 3.4), **z)
        bahn = [((-5.8, 6.8, -5.4), (-0.84, 0.10, -0.53)), ((-1.2, 6.2, -9.2), (-0.10, 0.04, -0.99)), ((3.2, 5.4, -7.0), (0.80, -0.10, -0.59)), ((5.0, 4.6, -3.2), (0.84, -0.24, 0.48))]
    else:
        ab = Rig(hip=(0, 1.8, -1), hipr=(16, 26, 0), chest=(8, 26, 0), rh=(-9.4, 7.0, 1.2), rup=(-0.72, 0.10, 0.69), redge=(-0.7, 0, -0.7), lh=(4.0, 6.6, -6.6), **links_vor(4.0, 3.4))
        bahn = [((-9.6, 7.0, -4.0), (-0.86, 0.10, -0.50)), ((-3.2, 6.4, -9.9), (-0.10, 0.06, -0.99)), ((3.6, 6.0, -7.8), (0.82, -0.06, -0.57)), ((6.8, 5.4, -2.6), (0.86, -0.16, 0.48))]
    vor, wo = len(k.clips), k.wo
    k.hieb("sturm", Rig(hip=(0.4, 2.8, -2.4), hipr=(20, -26, 0), chest=(8, -32, 2), lh=(9.6, 6.2, 4.0), **rechts_vor(5.4, 4.2, 30), **z), bahn, ab=ab, weiter=False,
           zurueck=[((1.6, 5.8, -7.0), (0.60, -0.52, -0.62)), ((-4.4, 5.0, -7.0), (-0.04, -0.90, -0.42))] if not zwei else [((1.6, 5.8, -7.0), (0.60, -0.62, -0.50))])
    k.wo = wo
    return [k.clips.pop(vor)]


def schwert() -> list:
    from .stil import fassung_b
    out = [c for c in fassung_b() if c.name.startswith("schwert_")]
    W = Rig(hip=(0, 1.0, 0.2), hipr=(4, 14, 0), chest=(2, 14, 0), rh=(-7.6, 4.4, -4.2), rup=(-0.16, -0.90, 0.40), redge=(0, -0.40, -0.92), lh=(5.8, 8.2, -5.6), fr=(-2.8, 3.0, 26, 8, 0), fl=(2.5, -3.0, 6, 0, 0))
    k = Kette("schwert", W)
    return out + sprung(k) + sturm(k)


def axt() -> list:
    W = Rig(hip=(0, 1.2, 0.2), hipr=(5, 16, 0), chest=(3, 14, 0), rh=(-8.0, 4.6, -3.0), rup=(-0.24, -0.86, 0.45), redge=(0, -0.46, -0.89), lh=(5.2, 7.4, -6.0), fr=(-2.8, 3.0, 26, 8, 0), fl=(2.5, -3.0, 6, 0, 0))
    k = Kette("axt", W, takt=20, lang=11, einseitig=True)
    k.hieb("1", Rig(hip=(0.4, 2.9, -2.4), hipr=(17, -16, 0), chest=(15, -24, 2), lh=HIN, **links_vor(5.0, 3.8, 30)),
           [((-7.8, 0.4, -2.2), (-0.46, -0.78, 0.42)), ((-5.6, 0.8, -7.6), (-0.34, -0.78, -0.52)), ((-1.8, 5.8, -10.0), (-0.02, 0.0, -1)), ((2.0, 9.6, -7.4), (0.50, 0.62, -0.60)), ((3.8, 10.8, -4.0), (0.66, 0.74, 0.10))],
           zurueck=[((0.6, 8.6, -7.0), (0.62, 0.10, -0.78)), ((-5.0, 5.8, -7.0), (-0.04, -0.90, -0.42))])
    k.hieb("2", Rig(hip=(-0.5, 1.2, -1.6), hipr=(0, 24, 0), chest=(-7, 34, -3), lh=(6.4, 7.0, -5.2), **rechts_vor()),
           [((4.0, 10.4, -5.0), (0.72, 0.64, -0.24)), ((0.6, 8.6, -9.0), (0.40, 0.34, -0.85)), ((-5.0, 4.4, -9.2), (-0.42, -0.30, -0.86)), ((-9.0, 0.6, -4.8), (-0.72, -0.64, -0.24)), ((-9.6, -0.6, -0.8), (-0.50, -0.66, 0.56))],
           zurueck=[((-9.0, 2.0, -2.0), (-0.36, -0.80, 0.48))])
    G = dict(lhold=1.0, lgrip=-3.4)
    k.hieb("3", Rig(hip=(0, 3.6, -2.8), hipr=(24, -4, 0), chest=(19, -4, 0), **links_vor(5.2, 4.0, 34), **G),
           [((-5.0, -3.6, -1.4), (-0.24, -0.52, 0.82)), ((-2.4, -5.0, -2.4), (0, -0.50, 0.87)), ((-2.2, -2.6, -7.0), (0, -0.92, -0.38)), ((-1.6, 4.2, -10.0), (0, -0.04, -1)), ((-1.2, 10.2, -7.4), (0, 0.66, -0.75))],
           tau=4.7, treffer=4.7, satz=7.0, zurueck=[((-2.6, 7.6, -7.4), (0.0, -0.20, -0.98)), ((-5.4, 5.4, -6.2), (-0.10, -0.86, -0.42))])
    ruhe = STAND.but(rh=arm(R, 3, 18, 6), rup=(-0.08, 0.48, -0.87), redge=(0, 0.87, 0.48), fr=(-2.3, 1.2, 14, 0, 0))
    return tragen("axt", ruhe, W, (-7.8, 9.4, -1.2), (-0.20, 0.30, -0.93), (-9.0, 8.6, 2.2), (-0.34, 0.30, 0.89)) + k.clips + sprung(k, G) + sturm(k)


def geschultert(links, ort, rup, redge):
    """Eine große Waffe liegt im Gehen auf der rechten Schulter, eine Hand hält sie; die Linke pendelt frei."""
    from .moves import frame, matrix, quat, rot
    import numpy as np

    def fn(s, a, mitte, last):
        links(s, a, mitte, last)
        k = -math.cos(a - 0.5)
        s["rh"] = np.array(ort) + np.array([0.2 * k, 0.40 * math.cos(2 * a - 1.0), -0.5 * k])
        s["rq"] = quat(rot((1, 0, 0), 2.4 * math.cos(2 * a - 1.4)) @ rot((0, 0, 1), 2.0 * k) @ frame(rup, redge))
    return fn


SCHULTER = STAND.but(hipr=(0, 4, 0), rh=(-5.2, 6.4, -5.2), rup=(-0.16, -0.60, 0.78), redge=(0, -0.79, -0.61), relb=(-0.9, 0.6, 0.3), fr=(-2.4, 1.1, 14, 0, 0))


def schwer(art: str, W: Rig) -> list:
    halt = (SCHULTER.rh, SCHULTER.rup, SCHULTER.redge)
    b = STAND.but(relb=SCHULTER.relb)
    return [ruhig(f"{art}_steht", SCHULTER, waffe=0.5), ruhig(f"{art}_wacht", W, 58, atem=1.2, last=0.7),
            gang(f"{art}_laeuft", b, *LAUF, arme=geschultert(pendel(36, 22, 26, 50, 8), *halt), **{**LAUF_KW, "gegen": 5}),
            gang(f"{art}_rennt", b, *RENN, arme=geschultert(pendel(54, 28, 46, 72, 10), *halt), **{**RENN_KW, "gegen": 6})]


def gross() -> list:
    G = dict(lhold=1.0, lgrip=-3.4)
    W = Rig(hip=(0, 1.3, 0.2), hipr=(4, 18, 0), chest=(3, 16, 0), rh=(-3.6, 5.4, -5.4), rup=(-0.26, -0.88, 0.40), redge=(0, -0.41, -0.91), fr=(-2.9, 3.2, 26, 8, 0), fl=(2.6, -3.2, 6, 0, 0), **G)
    k = Kette("gross", W, takt=22, lang=20)
    # 1: von der Schulter schräg herunter
    k.hieb("1", Rig(hip=(0.5, 2.4, -2.2), hipr=(13, -20, 0), chest=(11, -30, 2), **links_vor(5.0, 3.8, 28), **G),
           [((-5.0, 1.0, -4.0), (-0.56, -0.66, 0.50)), ((-3.6, 2.6, -8.2), (-0.50, -0.66, -0.56)), ((-0.4, 5.6, -9.4), (0.02, -0.06, -1.0)), ((3.0, 8.2, -7.0), (0.74, 0.30, -0.60)), ((4.6, 9.2, -3.6), (0.84, 0.36, 0.40))],
           zurueck=[((2.4, 8.4, -6.4), (0.80, -0.10, -0.59)), ((-1.8, 6.4, -7.4), (0.06, -0.86, -0.50))])
    # 2: waagrecht zurück
    k.hieb("2", Rig(hip=(-0.5, 1.7, -2.0), hipr=(4, 24, 0), chest=(-1, 32, -2), **rechts_vor(4.8, 3.6, 24), **G),
           [((2.8, 7.8, -7.2), (0.80, 0.16, -0.58)), ((-1.4, 6.2, -9.2), (0.04, -0.02, -1)), ((-5.4, 5.0, -6.8), (-0.78, -0.14, -0.61)), ((-7.0, 4.4, -2.6), (-0.80, -0.30, 0.52))], zurueck=[((-5.6, 5.0, -4.6), (-0.56, -0.74, 0.38))])
    # 3: der Scheitelhau
    k.hieb("3", Rig(hip=(0, 3.6, -3.0), hipr=(23, -4, 0), chest=(18, -4, 0), **links_vor(5.4, 4.0, 34), **G),
           [((-5.0, -1.0, -2.8), (-0.30, -0.50, 0.81)), ((-1.8, -4.8, -2.0), (-0.02, -0.36, 0.93)), ((-1.7, -2.8, -7.0), (0, -0.92, -0.38)), ((-1.2, 3.8, -10.0), (0, -0.08, -1)), ((-0.8, 9.8, -7.4), (0, 0.58, -0.81))],
           tau=4.9, treffer=4.9, satz=7.5, zurueck=[((-1.8, 7.4, -7.8), (0.0, -0.20, -0.98)), ((-2.8, 5.8, -6.6), (-0.08, -0.88, -0.40))])
    # 4: der Wirbel: einmal um sich selbst
    k.hieb("4", Rig(hip=(0.6, 2.4, -2.4), hipr=(8, -22, 0), chest=(5, -30, 2), **links_vor(5.0, 4.0, 28), **G),
           [((-4.6, 7.4, -6.0), (-0.84, 0.16, -0.52)), ((-1.0, 6.2, -9.4), (-0.10, 0.02, -0.99)), ((3.0, 6.0, -7.4), (0.80, -0.04, -0.60)), ((4.8, 6.0, -3.8), (0.86, -0.06, 0.50))], tau=4.8, wirbel=360.0, treffer=4.4, satz=2.6,
           zurueck=[((2.0, 6.0, -7.0), (0.66, -0.52, -0.54)), ((-1.8, 5.8, -7.2), (0.04, -0.90, -0.42))])
    return schwer("gross", W) + k.clips + sprung(k, G) + sturm(k, G)


def hammer() -> list:
    G = dict(lhold=1.0, lgrip=-5.0)
    W = Rig(hip=(0, 1.5, 0.4), hipr=(6, 22, 0), chest=(5, 18, 0), rh=(-3.8, 4.8, -5.0), rup=(-0.34, -0.84, 0.42), redge=(0, -0.45, -0.89), fr=(-3.0, 3.4, 28, 8, 0), fl=(2.7, -3.4, 6, 0, 0), **G)
    k = Kette("hammer", W, takt=25, lang=15, einseitig=True)
    # 1: hoch über den Kopf und in den Boden
    k.hieb("1", Rig(hip=(0, 4.6, -3.2), hipr=(29, -2, 0), chest=(23, -2, 0), **links_vor(5.6, 4.4, 36), **G),
           [((-3.6, -1.4, -3.4), (-0.18, -0.64, 0.75)), ((-1.8, -5.0, -1.6), (0, -0.26, 0.97)), ((-1.8, -3.2, -6.8), (0, -0.90, -0.44)), ((-1.4, 3.8, -10.0), (0, -0.06, -1)), ((-1.0, 11.2, -7.8), (0, 0.60, -0.80))],
           tau=5.4, treffer=5.8, ueber=0.02, satz=8.0, zurueck=[((-1.8, 8.4, -7.8), (0.0, -0.10, -0.99)), ((-3.0, 5.6, -6.6), (-0.10, -0.86, -0.42))])
    # 2: aus der Tiefe nach rechts hinauf
    k.hieb("2", Rig(hip=(-0.6, 1.9, -2.0), hipr=(4, 26, 0), chest=(-4, 32, -3), **rechts_vor(4.8, 3.8, 24), **G),
           [((2.6, 10.6, -6.6), (0.66, 0.52, -0.54)), ((-0.6, 8.0, -9.2), (0.10, 0.10, -0.99)), ((-4.8, 5.2, -7.8), (-0.72, -0.24, -0.65)), ((-7.0, 3.4, -3.2), (-0.80, -0.42, 0.42))], zurueck=[((-5.8, 4.2, -4.4), (-0.56, -0.74, 0.38))])
    # 3: mit dem ganzen Leib waagrecht durch
    k.hieb("3", Rig(hip=(0.7, 2.7, -2.8), hipr=(11, -28, 0), chest=(9, -34, 3), **links_vor(5.4, 4.2, 32), **G),
           [((-7.2, 4.4, -2.6), (-0.86, -0.22, 0.46)), ((-5.2, 5.6, -7.0), (-0.82, -0.04, -0.57)), ((-0.6, 6.4, -9.4), (0, 0.02, -1)), ((3.8, 7.0, -6.8), (0.82, 0.06, -0.57)), ((5.2, 7.2, -3.0), (0.86, 0.04, 0.50))], tau=5.0,
           zurueck=[((2.2, 6.8, -6.8), (0.70, -0.44, -0.56)), ((-2.0, 5.8, -7.0), (0.02, -0.90, -0.43))])
    return schwer("hammer", W) + k.clips + sprung(k, G, 11.0) + sturm(k, G)


def stange() -> list:
    G = dict(lhold=1.0, lgrip=6.4)
    E = dict(relb=(-0.75, 0.60, 0.25))
    W = Rig(hip=(0, 1.6, 0.2), hipr=(5, 26, 0), chest=(3, 20, 0), rh=(-5.4, 8.4, 0.8), rup=(0.36, -0.20, -0.91), redge=(0, 0.98, -0.20), fr=(-3.0, 3.4, 32, 6, 0), fl=(2.6, -3.2, 6, 0, 0), **G, **E)
    k = Kette("stange", W, takt=18, lang=19, einseitig=True)
    # 1: der Stoß
    k.hieb("1", Rig(hip=(0.3, 2.8, -3.2), hipr=(14, 6, 0), chest=(8, -6, 0), lhold=1.0, lgrip=3.6, **links_vor(6.0, 4.4, 34), **E),
           [((-6.4, 7.8, 3.6), (0.32, -0.12, -0.94)), ((-4.6, 6.8, -1.2), (0.22, -0.06, -0.97)), ((-2.4, 6.0, -5.6), (0.12, -0.02, -0.99))], ein=0.60, zurueck=[((-4.0, 7.4, -2.4), (0.24, -0.12, -0.96))])
    # 2: der Stoß von oben
    k.hieb("2", Rig(hip=(0.2, 2.0, -2.8), hipr=(16, 2, 0), chest=(11, -8, 0), lhold=1.0, lgrip=3.8, relb=(-0.95, 0.15, 0.1), **links_vor(5.4, 4.0, 32)),
           [((-6.0, 3.6, 2.4), (0.32, 0.02, -0.95)), ((-5.0, 1.0, -1.0), (0.24, 0.20, -0.95)), ((-2.2, 1.8, -5.8), (0.10, 0.30, -0.95))], ein=0.50, zurueck=[((-4.2, 5.6, -2.0), (0.26, 0.0, -0.96))])
    # 3: im weiten Bogen von rechts
    k.hieb("3", Rig(hip=(0.5, 2.6, -2.2), hipr=(11, -22, 0), chest=(7, -26, 2), lhold=1.0, lgrip=4.4, **links_vor(5.0, 3.8, 28)),
           [((-6.6, 5.0, 0.2), (-0.62, -0.26, -0.74)), ((-5.0, 6.0, -3.6), (-0.66, -0.12, -0.74)), ((-1.4, 7.0, -6.4), (0.10, 0.0, -0.99)), ((2.6, 7.8, -5.0), (0.82, 0.12, -0.56)), ((3.8, 8.4, -2.6), (0.92, 0.18, 0.10))],
           zurueck=[((0.0, 8.2, -3.6), (0.76, -0.08, -0.64))])
    # 4: das Blatt von oben
    k.hieb("4", Rig(hip=(0, 3.4, -2.6), hipr=(22, 2, 0), chest=(16, -4, 0), lhold=1.0, lgrip=4.6, **links_vor(5.2, 4.0, 32)),
           [((0.6, 5.8, -3.6), (0.60, -0.64, -0.48)), ((-2.8, 1.6, -1.6), (0.12, -0.92, 0.36)), ((-3.0, 2.0, -5.0), (0.02, -0.88, -0.47)), ((-2.6, 6.2, -6.6), (0, -0.04, -1)), ((-2.0, 9.6, -4.8), (0, 0.46, -0.89))],
           tau=4.5, treffer=4.3, satz=6.5, zurueck=[((-3.4, 8.6, -3.0), (0.16, -0.06, -0.98))])
    ruhe = STAND.but(rh=(-8.0, 7.0, -3.2), rup=(-0.04, -0.995, -0.08), redge=(0, 0.08, -0.995), relb=(-0.7, 0.7, 0.2), fr=(-2.3, 1.0, 14, 0, 0))
    # aus dem Fall: mit beiden Händen in den Boden gerammt; aus dem Lauf: der gerade Stoß
    vor = len(k.clips)
    k.hieb("sprung", Rig(hip=(0, 3.8, -2.6), hipr=(26, 4, 0), chest=(18, -4, 0), lhold=1.0, lgrip=4.4, **links_vor(5.0, 3.8, 32)),
           [((-5.2, -2.6, 1.4), (0.20, 0.10, -0.97)), ((-3.8, 1.2, -3.8), (0.14, 0.36, -0.92)), ((-2.6, 6.0, -5.4), (0.10, 0.58, -0.81))], weiter=False, treffer=3.6, zurueck=[((-4.2, 7.0, -2.6), (0.26, 0.06, -0.96))],
           ab=Rig(hip=(0, -0.4, 0), hipr=(-6, 20, 0), chest=(-14, 14, 0), rh=(-5.4, -1.6, 2.6), rup=(0.24, 0.20, -0.95), relb=(-0.95, 0.15, 0.1), lhold=1.0, lgrip=5.4, free=0.9, legr=(-30, 2, 64), legl=(16, -2, 44)))
    k.hieb("sturm", Rig(hip=(0, 2.8, -3.4), hipr=(20, 0, 0), chest=(8, -6, 0), lhold=1.0, lgrip=3.4, **rechts_vor(6.0, 4.6, 34), **E),
           [((-6.4, 8.0, 3.2), (0.30, -0.06, -0.95)), ((-4.4, 6.8, -1.6), (0.20, -0.04, -0.98)), ((-2.4, 6.0, -5.8), (0.10, -0.02, -0.99))], weiter=False, zurueck=[((-4.2, 7.4, -2.4), (0.26, -0.12, -0.96))],
           ab=Rig(hip=(0, 1.6, -0.6), hipr=(16, 28, 0), chest=(6, 22, 0), rh=(-6.0, 8.4, 2.6), rup=(0.32, -0.08, -0.94), redge=(0, 0.99, -0.08), **links_vor(4.0, 3.4), **G, **E))
    fall = k.clips[vor:]
    del k.clips[vor:]
    return getragen("stange", ruhe, W) + k.clips + fall


def getragen(art: str, ruhe: Rig, W: Rig) -> list:
    """Lange Waffen: im Stehen aufrecht neben ihm, im Gang waagrecht an der Seite."""
    from .moves import frame, quat, rot
    import numpy as np
    from .stil import SCHULTER_R, schulter

    def trag(links, schwing, wippt):
        def fn(s, a, mitte, last):
            links(s, a, mitte, last)
            k = -math.cos(a - 0.4)
            s["rh"] = schulter(s, R) - SCHULTER_R + np.array([-7.4, 10.4, -0.6]) + np.array([0.2 * k, 0.45 * math.cos(2 * a - 1.0), -schwing * k])
            s["rq"] = quat(rot((1, 0, 0), wippt * math.cos(2 * a - 1.4)) @ rot((0, 1, 0), 2.0 * k) @ frame((0.05, -0.12, -0.99), (0, 0.99, -0.12)))
        return fn
    return [ruhig(f"{art}_steht", ruhe, waffe=0.35), ruhig(f"{art}_wacht", W, 56, atem=1.1, last=0.7, waffe=0.6),
            gang(f"{art}_laeuft", STAND, *LAUF, arme=trag(pendel(36, 22, 26, 50, 8), 1.3, 1.6), **LAUF_KW), gang(f"{art}_rennt", STAND, *RENN, arme=trag(pendel(56, 30, 46, 72, 10), 1.8, 2.4), **RENN_KW)]


def rapier() -> list:
    from .clips import STEHT
    E = dict(relb=(-0.55, 0.85, 0.1), lelb=(0.85, 0.55, 0.2))
    W = Rig(hip=(0, 1.6, 0.2), hipr=(3, -28, 0), chest=(1, -16, 0), rh=(-4.4, 5.8, -7.4), rup=(0.04, -0.22, -0.97), redge=(0, 0.97, -0.22), lh=(8.6, 2.6, 4.4), fr=(-2.6, -3.0, 4, 0, 0), fl=(2.6, 2.9, 40, 4, 0), **E)
    k = Kette("rapier", W, takt=10.5, lang=16)
    # 1: der Stoß mit Ausfall
    k.hieb("1", Rig(hip=(0, 3.2, -3.4), hipr=(10, -34, 0), chest=(6, -22, 0), lh=(9.8, 6.0, 4.2), fr=(-2.7, -6.2, 4, 0, 0), fl=(2.6, 4.6, 44, 22, 0), **E),
           [((-5.6, 6.0, -5.0), (0.06, -0.12, -0.99)), ((-4.4, 4.8, -8.2), (0.05, -0.05, -1)), ((-3.6, 4.0, -9.6), (0.04, -0.01, -1))], ein=0.62, zurueck=[((-5.4, 5.8, -5.2), (0.05, -0.16, -0.98))])
    # 2: ein kleiner Kreis um die Klinge des Gegners, dann tief
    k.hieb("2", Rig(hip=(0, 3.6, -3.6), hipr=(16, -34, 0), chest=(7, -22, 0), lh=(9.6, 5.6, 4.6), fr=(-2.7, -6.4, 4, 0, 0), fl=(2.6, 4.8, 44, 24, 0), **E),
           [((-5.2, 6.4, -6.4), (-0.24, 0.02, -0.97)), ((-6.2, 4.8, -6.0), (-0.20, -0.30, -0.93)), ((-4.6, 3.8, -6.6), (0.14, -0.30, -0.94)), ((-3.6, 5.2, -8.4), (0.10, 0.06, -0.99)), ((-3.2, 5.8, -9.6), (0.05, 0.10, -0.99))],
           tau=3.4, treffer=3.6, ein=0.55, zurueck=[((-5.2, 5.8, -5.4), (0.05, -0.10, -0.99))])
    # 3: ein Schnitt aus dem Handgelenk, von rechts nach links
    k.hieb("3", Rig(hip=(0, 2.6, -2.6), hipr=(8, -40, 0), chest=(6, -30, 0), lh=(9.4, 7.0, 3.4), fr=(-2.7, -5.0, 4, 0, 0), fl=(2.6, 4.0, 42, 18, 0), **E),
           [((-6.8, 4.2, -6.4), (-0.60, -0.62, -0.50)), ((-6.4, 4.0, -7.6), (-0.68, -0.24, -0.69)), ((-3.6, 4.6, -9.2), (-0.08, -0.06, -0.99)), ((0.0, 5.6, -8.8), (0.68, 0.10, -0.73)), ((1.8, 6.2, -7.4), (0.90, 0.14, -0.40))],
           zurueck=[((-2.0, 5.8, -8.0), (0.44, -0.24, -0.86))])
    # 4: dreimal zustoßen
    k.hieb("4", Rig(hip=(0, 3.0, -3.2), hipr=(10, -34, 0), chest=(6, -22, 0), lh=(9.6, 5.6, 4.4), fr=(-2.7, -5.8, 4, 0, 0), fl=(2.6, 4.4, 44, 20, 0), **E),
           [((-6.0, 5.0, -3.4), (0.06, -0.12, -0.99)), ((-3.8, 2.4, -9.8), (0.03, -0.05, -1)), ((-6.4, 5.4, -3.2), (0.06, -0.02, -1)), ((-3.4, 6.4, -9.8), (0.03, 0.12, -1)), ((-6.2, 5.2, -3.4), (0.06, 0.0, -1)), ((-3.6, 4.0, -10.2), (0.03, 0.0, -1))],
           doppelt=8.0, treffer=2.4, ein=0.45, zurueck=[((-4.6, 5.4, -7.4), (0.05, -0.16, -0.98))])
    k.clips[-1].marks["hit"] = [2.6, 4.9, 7.4]
    # 5: der weite Ausfall
    k.hieb("5", Rig(hip=(0, 4.8, -5.0), hipr=(18, -38, 0), chest=(8, -22, 0), lh=(9.8, 5.4, 5.0), fr=(-2.7, -7.8, 4, 0, 0), fl=(2.6, 6.2, 46, 34, 0), **E),
           [((-6.6, 5.8, -3.0), (0.10, -0.08, -0.99)), ((-5.0, 4.6, -7.0), (0.06, -0.03, -1)), ((-3.6, 3.4, -10.0), (0.03, 0.0, -1))], tau=3.3, ein=0.35, zurueck=[((-5.2, 5.2, -5.6), (0.05, -0.12, -0.99))])
    ruhe = STAND.but(hipr=(0, -6, 0), rh=arm(R, 4, 20, 7), rup=(-0.12, 0.56, -0.82), redge=(0, 0.82, 0.56), lh=(5.8, 9.6, 2.4), lelb=(1.0, 0.4, 0.3), fr=(-2.2, -0.9, 4, 0, 0), fl=(2.2, 1.1, 18, 0, 0))
    vor = len(k.clips)
    k.hieb("sturm", Rig(hip=(0, 3.8, -4.4), hipr=(20, -36, 0), chest=(8, -22, 0), lh=(9.6, 5.6, 4.8), fr=(-2.7, -7.2, 4, 0, 0), fl=(2.6, 5.6, 44, 32, 0), **E),
           [((-6.6, 5.8, -3.0), (0.08, -0.04, -0.99)), ((-4.8, 4.8, -7.2), (0.05, -0.03, -1)), ((-3.6, 4.0, -9.8), (0.03, 0.0, -1))], weiter=False, zurueck=[((-4.6, 5.4, -7.6), (0.05, -0.16, -0.98))],
           ab=Rig(hip=(0, 1.8, -0.8), hipr=(14, -8, 0), chest=(5, -6, 0), rh=(-6.6, 6.0, -3.0), rup=(0.08, -0.04, -0.99), redge=(0, 0.99, -0.04), lh=(6.4, 7.0, 1.0), **links_vor(4.0, 3.0), **E))
    fall = [k.clips.pop(vor)]
    # die Parade: Der Korb fährt hoch, die Klinge fegt quer vor dem Leib nach außen (Gegenschlag: rapier/Riposte)
    p = Kette("rapier", W, takt=9.0, lang=16)
    p.hieb("parade", Rig(hip=(0, 1.2, 1.0), hipr=(-2, -16, 0), chest=(-6, -4, 0), lh=(8.8, 4.4, 4.0), fr=(-2.6, -2.6, 4, 0, 0), fl=(2.6, 3.4, 40, 0, 0), **E),
           [((-3.0, 4.2, -8.4), (0.50, -0.74, -0.44)), ((-4.2, 3.0, -8.6), (0.36, -0.88, -0.30)), ((-6.4, 2.6, -7.4), (0.10, -0.97, -0.22))], tau=1.7, treffer=1.0, zurueck=[((-5.4, 4.6, -7.4), (0.06, -0.60, -0.80))])
    return tragen("rapier", ruhe, W, (-7.6, 9.2, -1.4), (-0.16, 0.36, -0.92), (-8.8, 8.6, 1.4), (-0.26, 0.42, 0.87)) + k.clips + p.clips + sprung(k) + fall


def stab() -> list:
    G = dict(lhold=1.0, lgrip=7.0)
    E = dict(relb=(-0.70, 0.65, 0.2))
    W = Rig(hip=(0, 1.6, 0.2), hipr=(5, 20, 0), chest=(4, 14, 0), rh=(-5.4, 9.2, -2.8), rup=(0.62, -0.60, -0.50), redge=(0, 0.64, -0.77), fr=(-3.0, 3.2, 30, 6, 0), fl=(2.6, -3.0, 6, 0, 0), **G, **E)
    k = Kette("stab", W, takt=14, lang=16)
    # 1: das obere Ende von rechts
    k.hieb("1", Rig(hip=(0.4, 2.2, -2.0), hipr=(10, -14, 0), chest=(9, -24, 2), lhold=1.0, lgrip=5.0, **links_vor(4.8, 3.6, 26)),
           [((-5.8, 7.0, -0.8), (-0.24, -0.90, 0.36)), ((-5.0, 6.6, -4.2), (-0.52, -0.64, -0.56)), ((-2.6, 7.2, -6.4), (0.04, -0.14, -0.99)), ((0.6, 8.2, -5.4), (0.74, 0.18, -0.65))], zurueck=[((-2.4, 8.4, -4.6), (0.70, -0.28, -0.66))])
    # 2: das untere Ende peitscht von unten herauf (wie mit einem Paddel)
    k.hieb("2", Rig(hip=(-0.4, 1.4, -2.2), hipr=(6, 12, 0), chest=(0, 20, -2), lhold=1.0, lgrip=5.0, **rechts_vor(4.6, 3.4, 24)),
           [((-0.4, 7.2, -5.6), (0.66, -0.52, -0.54)), ((-1.8, 6.4, -6.0), (0.40, -0.88, 0.26)), ((-2.6, 6.2, -6.6), (0.14, -0.46, 0.88)), ((-3.0, 5.0, -7.0), (0.04, 0.20, 0.98))],
           zurueck=[((-3.6, 6.6, -5.6), (0.26, -0.64, 0.72)), ((-4.8, 8.2, -4.2), (0.60, -0.78, 0.10))])
    # 3: das Rad vor dem Leib
    rad = [((-3.0 + 0.9 * math.sin(w), 6.2 - 0.7 * math.cos(w), -7.0), (math.sin(w), -math.cos(w), -0.12)) for w in (math.radians(d) for d in range(-300, 421, 60))]
    k.hieb("3", Rig(hip=(0.3, 2.0, -1.8), hipr=(8, -8, 0), chest=(5, -12, 0), lhold=0.0, lh=(7.2, 7.8, -2.0), **links_vor(4.4, 3.2, 20)), rad, doppelt=11.0, treffer=3.2,
           zurueck=[((-4.0, 7.2, -5.6), (0.86, -0.36, -0.36))])
    k.clips[-1].marks["hit"] = [3.0, 6.4]
    # 4: Stoß mit dem Ende
    k.hieb("4", Rig(hip=(0.3, 2.8, -3.2), hipr=(14, 4, 0), chest=(8, -8, 0), lhold=1.0, lgrip=3.8, **links_vor(5.8, 4.2, 32), **E),
           [((-6.4, 7.8, 1.6), (0.34, -0.14, -0.93)), ((-4.6, 6.8, -2.0), (0.24, -0.10, -0.96)), ((-2.4, 6.0, -5.8), (0.12, -0.06, -0.99))], ein=0.50, zurueck=[((-4.4, 7.6, -3.4), (0.36, -0.30, -0.88))])
    # 5: über den Kopf gewirbelt und herunter
    k.hieb("5", Rig(hip=(0, 3.6, -2.8), hipr=(23, -2, 0), chest=(17, -4, 0), lhold=1.0, lgrip=4.4, **links_vor(5.2, 4.0, 32)),
           [((-3.4, 1.0, -3.6), (0.70, -0.30, -0.65)), ((-2.4, -4.4, -2.0), (0.80, -0.16, 0.58)), ((-2.2, -5.0, -1.4), (-0.36, -0.20, 0.91)), ((-2.4, -4.6, -2.8), (-0.86, -0.34, -0.38)), ((-2.6, -2.2, -6.2), (-0.10, -0.80, -0.59)), ((-1.8, 4.0, -8.8), (0, -0.04, -1)),
            ((-1.4, 9.2, -6.6), (0, 0.54, -0.84))], tau=6.4, treffer=7.4, satz=6.0, zurueck=[((-3.4, 8.8, -4.6), (0.40, -0.20, -0.90))])
    ruhe = STAND.but(rh=(-8.0, 6.4, -3.4), rup=(-0.03, -0.998, -0.05), redge=(0, 0.05, -0.998), relb=(-0.7, 0.7, 0.2), fr=(-2.3, 1.0, 14, 0, 0))
    H = dict(lhold=1.0, lgrip=4.4)
    return getragen("stab", ruhe, W) + k.clips + sprung(k, H, 9.8) + sturm(k, dict(lhold=1.0, lgrip=4.8))


def faust() -> list:
    """Bloße Hände: gerade Rechte, linker Haken, Aufwärtshaken."""
    E = dict(relb=(-0.45, 0.95, 0.1), lelb=(0.45, 0.95, 0.1))
    W = Rig(hip=(0, 1.5, 0), hipr=(6, 18, 0), chest=(6, 12, 0), rh=(-4.4, 4.0, -5.0), lh=(3.2, 3.4, -7.0), fr=(-2.8, 2.8, 28, 10, 0), fl=(2.5, -2.8, 6, 0, 0), **E)
    v = (0.0, 0.1, -1.0)
    k = Kette("faust", W, takt=7.0, lang=2)
    k.hieb("1", Rig(hip=(0.5, 1.9, -2.2), hipr=(12, -18, 0), chest=(8, -28, 0), lh=(4.6, 4.6, -4.4), **links_vor(4.2, 3.4, 32), **E), [((-5.4, 4.4, -3.6), v), ((-4.0, 3.4, -7.4), v), ((-2.4, 2.6, -10.6), v)], tau=2.2,
           zurueck=[((-3.6, 3.4, -7.0), v)])
    k.hieb("2", Rig(hip=(-0.5, 1.7, -1.6), hipr=(8, 26, 0), chest=(6, 30, 0), rh=(-5.0, 4.4, -4.4), lelb=(1.0, 0.15, 0.0), relb=E["relb"], **links_vor(3.4, 3.0, 18)), [((-4.4, 3.8, -5.4), v), ((-5.0, 4.4, -4.4), v)], tau=2.3,
           links=[(7.6, 4.8, -2.6), (8.0, 3.2, -7.4), (3.4, 2.6, -10.2), (-1.4, 2.8, -8.8)], zurueck=[((-4.6, 4.2, -4.8), v)])
    k.hieb("3", Rig(hip=(0.4, 0.6, -2.0), hipr=(-1, -18, 0), chest=(-8, -24, 0), lh=(5.0, 5.2, -4.0), **links_vor(3.8, 3.2, 34), **E), [((-6.2, 9.4, -1.8), v), ((-5.0, 8.4, -6.2), v), ((-3.4, 3.6, -8.6), v), ((-2.4, -1.4, -6.8), v)], tau=2.5,
           zurueck=[((-3.4, 1.6, -7.0), v)])
    return [ruhig("faust_wacht", W, 44, atem=1.4, last=1.0)] + k.clips


def zauber() -> list:
    A = dict(relb=(-0.70, 0.70, 0.2))
    S = STAND.but(rh=(-7.8, 7.0, -4.2), rup=(-0.05, -0.996, -0.06), redge=(0, 0.06, -0.998), fr=(-2.3, 1.0, 14, 0, 0), **A)
    W = Rig(hip=(0, 1.3, 0.2), hipr=(4, 14, 0), chest=(3, 10, 0), rh=(-6.8, 6.2, -5.2), rup=(-0.12, -0.95, -0.28), redge=(0, 0.28, -0.95), lh=(5.2, 5.8, -6.6), fr=(-2.8, 2.8, 26, 6, 0), fl=(2.5, -2.8, 6, 0, 0), **A)
    k = Kette("zauber", W, takt=14, lang=13)
    # 1: Stoß nach vorn, die Spitze zeigt aufs Ziel
    k.hieb("1", Rig(hip=(0.3, 2.2, -2.4), hipr=(11, -12, 0), chest=(8, -22, 0), lh=(8.2, 7.6, 1.6), **links_vor(4.6, 3.6, 26)),
           [((-7.6, 6.0, -2.4), (-0.18, -0.92, -0.35)), ((-5.8, 4.8, -6.4), (-0.02, -0.72, -0.69)), ((-3.6, 4.0, -8.8), (0.08, -0.40, -0.91))], zurueck=[((-5.2, 5.0, -7.0), (0.0, -0.76, -0.65))])
    # 2: ein weiter Bogen von links nach rechts
    k.hieb("2", Rig(hip=(-0.4, 1.8, -1.4), hipr=(4, 22, 0), chest=(-2, 28, -2), lh=(5.8, 6.2, -6.0), **links_vor(3.6, 3.0, 14)),
           [((0.4, 5.8, -8.0), (0.60, -0.62, -0.50)), ((-3.4, 4.4, -9.2), (-0.02, -0.68, -0.73)), ((-7.4, 3.8, -6.8), (-0.62, -0.66, -0.42)), ((-9.2, 3.8, -3.4), (-0.74, -0.64, 0.20))], zurueck=[((-8.4, 5.0, -4.6), (-0.40, -0.90, -0.10))])
    # 3: hoch über den Kopf und auf den Boden gestoßen
    k.hieb("3", Rig(hip=(0, 3.0, -1.6), hipr=(14, 0, 0), chest=(10, -4, 0), lh=(7.8, 8.6, 1.4), **links_vor(4.4, 3.4, 24)),
           [((-7.0, 0.6, -5.0), (-0.10, -0.99, -0.02)), ((-5.6, -2.2, -5.4), (0, -1, -0.02)), ((-5.0, 2.6, -6.6), (0, -0.99, -0.10)), ((-4.8, 8.2, -6.6), (0, -0.99, -0.12))], tau=4.6, treffer=5.4, ueber=0.02, zurueck=[((-5.8, 6.8, -6.0), (-0.04, -0.98, -0.18))])
    from .moves import frame, quat, rot
    import numpy as np
    from .stil import SCHULTER_R, schulter

    def wander(links, schwing, neig):
        """Er setzt ihn auf wie einen Wanderstab: vor, auf, zurück."""
        def fn(s, a, mitte, last):
            links(s, a, mitte, last)
            k = -math.cos(a - 0.4)
            s["rh"] = schulter(s, R) - SCHULTER_R + np.array([-7.6, 7.4, -3.6]) + np.array([0, -0.8 * max(0.0, math.cos(a - 0.3)) ** 2, -schwing * k])
            s["rq"] = quat(rot((1, 0, 0), -neig * math.sin(a - 0.7)) @ frame((-0.05, -0.996, -0.06), (0, 0.06, -0.998)))
        return fn
    renn = getragen("zauber", S, W)[3]
    return [ruhig("zauber_steht", S, waffe=0.35), ruhig("zauber_wacht", W, 56, atem=1.2, last=0.7, waffe=0.7), gang("zauber_laeuft", STAND.but(**A), *LAUF, arme=wander(pendel(36, 22, 26, 50, 8), 1.6, 8.0), **LAUF_KW), renn] + k.clips


def werkzeug() -> list:
    W = STAND.but(hip=(0, 0.6, 0), hipr=(5, 12, 0), chest=(4, 8, 0), rh=(-7.0, 6.2, -4.0), rup=(-0.06, -0.82, -0.57), redge=(0, 0.57, -0.82), lh=(5.4, 8.6, -3.6), fr=(-2.6, 2.2, 18, 0, 0), fl=(2.4, -2.2, 6, 0, 0))
    k = Kette("werkzeug", W, takt=12.5, lang=11, einseitig=True)
    k.hieb("1", Rig(hip=(0.3, 2.0, -1.8), hipr=(15, -12, 0), chest=(13, -18, 1), lh=(8.0, 8.4, 2.0), **links_vor(4.0, 3.2, 22)),
           [((-7.2, 1.0, -2.0), (-0.24, -0.74, 0.62)), ((-6.0, 0.8, -6.6), (-0.16, -0.90, -0.40)), ((-3.8, 5.0, -9.0), (-0.02, -0.02, -1)), ((-2.6, 9.0, -6.8), (0.06, 0.62, -0.78))], zurueck=[((-4.8, 7.2, -6.4), (0.0, -0.24, -0.97))])
    ruhe = STAND.but(rh=arm(R, 3, 18, 6), rup=(-0.06, 0.46, -0.88), redge=(0, 0.88, 0.46), fr=(-2.3, 1.0, 12, 0, 0))
    return tragen("werkzeug", ruhe, W, (-7.8, 9.4, -1.2), (-0.20, 0.30, -0.93), (-9.0, 8.6, 2.2), (-0.34, 0.30, 0.89)) + k.clips


def rohr() -> list:
    """Das Blasrohr als Knüppel und sein Gang (Zielen und Schießen: neu.rohr)."""
    beide = dict(lhold=1.0, lgrip=3.6)
    W = Rig(hip=(0, 1.3, 0.2), hipr=(5, 14, 0), chest=(4, 8, 0), rh=(-5.0, 7.4, -4.6), rup=(0.34, -0.42, -0.84), redge=(0, 0.89, -0.45), relb=(-0.7, 0.7, 0.2), fr=(-2.8, 2.8, 26, 6, 0), fl=(2.5, -2.8, 6, 0, 0), **beide)
    k = Kette("rohr", W, takt=12.5, lang=9)
    k.hieb("1", Rig(hip=(0.4, 2.0, -1.8), hipr=(12, -14, 0), chest=(9, -24, 1), lh=(7.8, 8.2, 2.0), **links_vor(4.2, 3.4, 24)),
           [((-7.4, 1.6, -2.2), (-0.36, -0.78, 0.51)), ((-6.2, 1.6, -6.6), (-0.36, -0.80, -0.48)), ((-2.6, 5.4, -9.0), (0.06, -0.06, -1)), ((1.2, 8.4, -6.8), (0.62, 0.40, -0.68))], zurueck=[((-3.4, 7.2, -6.8), (0.40, -0.30, -0.87))])
    return schwer("rohr", W) + k.clips


def buechse() -> list:
    """Die Donnerbüchse: quer vor der Brust getragen; mit dem Kolben zugestoßen (Zielen, Schießen, Laden: neu.buechse)."""
    from .moves import frame, quat, rot
    from .neu import buechse as alt
    import numpy as np
    from .stil import SCHULTER_R, schulter
    alte = {c.name: c for c in alt()}
    ruhe, wacht = alte["buechse_steht"].frames[0][1].rig(), alte["buechse_wacht"].frames[0][1].rig()

    def trag(w):
        def fn(s, a, mitte, last):
            k = -math.cos(a - 0.4)
            m = (schulter(s, R) + schulter(s, L)) / 2 - (SCHULTER_R * [0, 1, 1])
            s["rh"] = m + np.array(ruhe.rh) + np.array([0.7 * k, 0.45 * math.cos(2 * a - 1.0), -0.5 * k])
            s["rq"] = quat(rot((0, 0, 1), w * k) @ frame(ruhe.rup, ruhe.redge))
        return fn
    b = STAND.but(rup=ruhe.rup, redge=ruhe.redge, relb=ruhe.relb, lelb=ruhe.lelb, lhold=1.0, lgrip=ruhe.lgrip)
    k = Kette("buechse", wacht, takt=14, lang=-9)
    k.hieb("1", Rig(hip=(0.3, 2.5, -2.4), hipr=(12, -18, 0), chest=(8, -26, 0), relb=(-0.85, 0.5, 0.2), lelb=wacht.lelb, lhold=1.0, lgrip=5.0, **links_vor(4.8, 3.6, 28)),
           [((-6.6, 6.6, -0.4), (0.40, -0.72, -0.57)), ((-5.4, 6.4, -4.0), (0.42, -0.90, -0.10)), ((-3.0, 5.6, -8.0), (0.36, -0.62, 0.70))], zurueck=[((-4.4, 6.6, -5.6), (0.42, -0.88, 0.0))])
    return [gang("buechse_laeuft", b, *LAUF, arme=trag(4.0), **{**LAUF_KW, "gegen": 5}), gang("buechse_rennt", b, *RENN, arme=trag(6.5), **{**RENN_KW, "gegen": 6})] + k.clips


def fern() -> list:
    """Armbrust und Wurfspeer: der Rückstoß, der Wurf mit dem ganzen Leib."""
    from .grund import schluessel
    from .mehr import fernkampf
    alte = {c.name: c for c in fernkampf()}
    ziel, wurf = alte["armbrust_zielt"].frames[0][1].rig(), alte["wurf_zielt"].frames[0][1].rig()

    def plus(r, **kw):
        return r.but(**{k: tuple(a + b for a, b in zip(getattr(r, k), v)) for k, v in kw.items()})
    ruck = plus(ziel, hip=(0, 0.1, 0.9), chest=(-6, 3, 0), rh=(-0.2, -1.0, 2.0), lh=(0, -1.1, 1.9))
    los = schluessel("armbrust_los", [(0, ziel), (1.0, ruck.but(rup=(0.03, -0.96, 0.28))), (3.0, plus(ziel, chest=(-1.5, 1, 0), rh=(0, 0.3, 0.5), lh=(0, 0.3, 0.5))), (7.0, ziel)], treffer=0.9)
    from .moves import State
    from .stil import schulter
    import numpy as np

    def am_arm(r, rel):
        """Die Rechte so weit von der Schulter, wo immer der Leib gerade ist."""
        return r.but(rh=tuple(schulter(State.of(r), R) + np.array(rel, float)))
    wirft = schluessel("wurf_los", [(0, wurf), (1.0, am_arm(wurf.but(hipr=(4, 14, 0), chest=(-2, 12, 0), lh=(4.6, 4.6, -7.6)), (-1.4, -6.8, -0.4))),
                                    (2.0, am_arm(wurf.but(hip=(0.3, 2.2, -2.2), hipr=(16, -14, 0), chest=(12, -20, 0), lh=(7.6, 7.2, -0.6), **links_vor(4.6, 3.6, 28)), (0.2, -2.6, -8.2))),
                                    (3.4, am_arm(wurf.but(hip=(0.4, 2.6, -2.4), hipr=(20, -20, 0), chest=(15, -28, 0), lh=(8.0, 8.0, 2.2), **links_vor(4.6, 3.6, 30)), (3.4, 5.2, -6.2))),
                                    (6.5, am_arm(wurf.but(hip=(0.2, 1.6, -1.2), hipr=(12, -12, 0), chest=(8, -16, 0), lh=(7.0, 9.4, 0.6), **links_vor(3.4, 2.6, 14)), (1.6, 7.8, -3.0))),
                                    (12.0, STAND.but(rup=wurf.rup, redge=wurf.redge))], treffer=1.6)
    return [los, wirft]


ALLE = ("schwert", "dolch", "gross", "axt", "hammer", "stange", "rapier", "stab", "faust", "zauber", "werkzeug", "rohr", "buechse", "fern")
