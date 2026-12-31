"""
Das Gerüst des Spielers (seit 2.0): dieselben Maße und Gelenke wie bei den Zombies (zombies/rig.py – der Mensch von Minecraft, geteilt an Taille, Ellbogen,
Knie und Knöchel), dazu, was er in den Händen hält. Knochen und Reihenfolge sind dieselben, damit im Spiel ``ZombieJoints`` beides versteht; die beiden Waffen
hängen hinten daran.

Eine Haltung beschreibt man wie bei den Herrschern: wo die Hüfte ist, wie der Rumpf gedreht ist, wo die Fäuste sind, **wohin die Waffe zeigt** (``rup``) und wohin
ihre Schneide (``redge``), wo die Füße stehen. x nach seiner Linken, y nach unten (Boden 24), −z ist vorn. In Ruhe zeigt eine Waffe in Minecraft vom Unterarm aus
nach vorn, die Schneide nach unten.
"""
from __future__ import annotations

import math
from dataclasses import dataclass, replace

import numpy as np

from ..rulers.rig import _slerp, frame, matrix, quat, unit  # noqa: F401  (frame, matrix, quat braucht moves.py)
from ..stage import euler
from ..zombies import rig as _zombie
from ..zombies.rig import ANKLE, BALL, FORE, GROUND, HIP_X, HIP_Y, SHIN, SHOULDER, THIGH, UPPER, WAIST  # noqa: F401

DRIVEN = _zombie.DRIVEN + ("weapon_r", "weapon_l")
MOVED = _zombie.MOVED
PIVOTS = dict(_zombie.PIVOTS)
PIVOTS["weapon_r"] = ("forearm_r", (0.0, FORE, 0.0))
PIVOTS["weapon_l"] = ("forearm_l", (0.0, FORE, 0.0))
#: Lage der Waffe am Unterarm, wie Minecraft sie zeigt
REST = euler(90, 0, 0)


def limb(root: np.ndarray, target: np.ndarray, a: float, b: float, pole: np.ndarray, back: float) -> tuple:
    """
    Wie ``rulers.rig.limb``, aber das untere Glied dreht sich wirklich am Scharnier mit: Ist der Ellbogen stärker als ein rechter Winkel gebeugt, klappte der
    Unterarm sonst um 180 Grad um sich selbst – einen Augenblick lang zeigte die Waffe dann irgendwohin (31.12., 19 Uhr).
    """
    d = target - root
    dist = float(np.linalg.norm(d))
    dist_c = min(max(dist, abs(a - b) + 0.05), a + b - 0.02)
    n = unit(d)
    p = pole - n * float(pole @ n)
    p = unit(p, default=np.cross(n, (1.0, 0.0, 0.0)))
    cos_a = min(1.0, max(-1.0, (a * a + dist_c * dist_c - b * b) / (2 * a * dist_c)))
    sin_a = math.sqrt(max(0.0, 1 - cos_a * cos_a))
    joint = root + n * (a * cos_a) + p * (a * sin_a)
    end = root + n * dist_c

    def rot(y):
        # in der Ebene des Glieds (n, p) um eine Vierteldrehung weiter
        z = (p * float(y @ n) - n * float(y @ p)) * back
        return np.stack([np.cross(y, z), y, z], axis=1)
    return rot(unit(joint - root)), rot(unit(end - joint)), joint, end


#: Hier vor dem Leib gilt ``relb`` so, wie es dasteht (Richtung Schulter → Faust, im Raum der Brust, rechts)
VORN = np.array([-0.35, 0.20, -0.915])


def ellbogen(n: np.ndarray, wohin: np.ndarray, sx: int) -> np.ndarray:
    """
    Wohin der Ellbogen ausweicht, wenn die Faust in Richtung ``n`` liegt (im Raum der Brust). ``wohin`` gilt für eine Faust vorn; von dort dreht sich die Richtung
    mit dem Arm mit: vorn nach unten, am hängenden Arm nach hinten, über dem Kopf nach vorn. So springt der Ellbogen nie, wie es eine feste Richtung täte, sobald
    der Arm an ihr vorbeikommt (die einzige Stelle, an der es sprünge, liegt hinter dem Nacken).
    """
    v = VORN * np.array([-sx, 1.0, 1.0])
    v = v / np.linalg.norm(v)
    p = wohin - v * float(wohin @ v)
    c = float(v @ n)
    if c < -0.9995:
        return p
    a = np.cross(v, n)
    return p + np.cross(a, p) + np.cross(a, np.cross(a, p)) / (1.0 + c)


@dataclass
class Rig:
    hip: tuple = (0.0, 0.0, 0.0)             # Versatz der Hüfte (y > 0: tiefer)
    hipr: tuple = (0.0, 0.0, 0.0)            # Drehung der Hüfte (x > 0: nach vorn geneigt, y > 0: nach seiner Rechten)
    chest: tuple = (0.0, 0.0, 0.0)           # Rumpf gegen die Hüfte
    look: tuple = (0.0, 0.0, 0.0)            # Lage des Kopfes im Raum (im Spiel schaut er, wohin der Spieler schaut)
    rh: tuple = (-6.6, 10.6, -0.8)           # Mitte der rechten Faust
    rup: tuple = (0.0, 0.0, -1.0)
    redge: tuple = (0.0, 1.0, 0.0)
    relb: tuple = (-0.42, 0.90, 0.10)        # wohin der Ellbogen ausweicht, wenn die Faust vorn ist (im Rumpf, siehe ellbogen)
    lh: tuple = (6.6, 10.6, -0.8)
    lup: tuple = (0.0, 0.0, -1.0)
    ledge: tuple = (0.0, 1.0, 0.0)
    lelb: tuple = (0.42, 0.90, 0.10)
    lgrip: float = 0.0                       # linke Hand am Schaft der rechten Waffe: so weit über der rechten Faust …
    lhold: float = 0.0                       # … wenn 1
    fr: tuple = (-2.0, 0.0, 3.0, 0.0, 0.0)   # rechter Fuß: x, z, Drehung (Grad, + = nach außen), Ferse hoch (Grad), Hub
    fl: tuple = (2.0, 0.0, 3.0, 0.0, 0.0)
    free: float = 0.0                        # 1: die Beine hängen frei (springen, schwimmen, klettern) …
    legr: tuple = (0.0, 0.0, 0.0)            # … dann so gedreht (gegen die Hüfte): Schenkel x, Schenkel z, Knie
    legl: tuple = (0.0, 0.0, 0.0)
    jaw: float = 0.0
    belly: tuple = (0.0, 0.0, 0.0)

    def but(self, **kw) -> "Rig":
        return replace(self, **kw)


CHANNELS = _zombie.CHANNELS


def solve(r: Rig, bar_l: bool = False) -> dict:
    """Haltung → {Knochen: (Drehung im Elternknochen, Versatz)}."""
    pose: dict = {}
    w: dict = {}

    def put(name, rot, off=None):
        parent, pivot = PIVOTS[name]
        pr, pp = (np.eye(3), np.zeros(3)) if parent is None else w[parent]
        p = pp + pr @ (np.array(pivot) + (0 if off is None else np.asarray(off, dtype=float)))
        w[name] = (rot, p)
        pose[name] = (pr.T @ rot, off)
        return p

    hips = euler(*r.hipr)
    put("hips", hips, np.array(r.hip, dtype=float))
    lean = []
    for side, sx, f, leg in (("r", -1, r.fr, r.legr), ("l", 1, r.fl, r.legl)):
        x, z, yaw, pitch, lift = f
        turn = euler(0, yaw * sx * -1.0, 0)
        ball = np.array([x, GROUND - lift, z]) + turn @ np.array([0.0, 0.0, -BALL])
        rf = turn @ euler(pitch, 0, 0)
        ankle = ball + rf @ np.array([0.0, -ANKLE, BALL])
        hip = w["hips"][1] + hips @ np.array([HIP_X * sx, 0.0, 0.0])
        pole = turn @ np.array([0.0, -0.15, -1.0]) + hips @ np.array([0.0, 0.0, -0.35])
        rt, rs, _, _ = limb(hip, ankle, THIGH, SHIN, pole, -1.0)
        if r.free > 0.001:
            t2 = hips @ euler(leg[0], 0, leg[1])
            s2 = t2 @ euler(leg[2], 0, 0)
            k = min(1.0, r.free)
            rt, rs, rf = _slerp(rt, t2, k), _slerp(rs, s2, k), _slerp(rf, s2 @ euler(18, 0, 0), k)
        put(f"thigh_{side}", rt)
        put(f"shin_{side}", rs)
        put(f"foot_{side}", rf)
        d = hips.T @ rt[:, 1]
        lean.append(np.degrees(np.arctan2(d[2], max(0.05, d[1]))))
    put("robe", hips @ euler(float(np.clip((lean[0] + lean[1]) * 0.42, -50, 50)), 0, 0))

    chest = hips @ euler(*r.belly) @ euler(*r.chest)
    cp = put("chest", chest)
    look = euler(*r.look)
    put("head", look)
    put("jaw", look)

    def arm(side: str, sx: int, grip, weapon, elbow):
        shoulder0 = cp + chest @ (SHOULDER * np.array([sx, 1, 1]))
        grip = np.asarray(grip, dtype=float)
        d = grip - shoulder0
        reach = float(np.linalg.norm(d))
        lift = max(0.0, reach - (UPPER + FORE) * 0.985)               # die Schulter geht mit, wenn die Hand weit fort ist
        up = max(0.0, float(-(chest.T @ unit(d))[1])) * 0.8           # Arm über Schulterhöhe: die Schulter hebt sich
        shift = unit(d) * min(1.6, lift) + chest @ np.array([0.0, -up, 0.0])
        n = chest.T @ unit(grip - shoulder0 - shift)
        ra, rf, _, _ = limb(shoulder0 + shift, grip, UPPER, FORE, chest @ ellbogen(n, np.asarray(elbow, dtype=float), sx), 1.0)
        put(f"arm_{side}", ra, chest.T @ shift)
        put(f"forearm_{side}", rf)
        put(f"weapon_{side}", weapon)

    wr = frame(r.rup, r.redge)
    arm("r", -1, r.rh, wr, r.relb)
    wl = frame(r.lup, r.ledge)
    grip = np.asarray(r.lh, dtype=float)
    if r.lhold > 0.001:
        at = w["weapon_r"][1] - wr[:, 1] * r.lgrip
        k = min(1.0, r.lhold)
        grip = grip + (at - grip) * k
        wl = _slerp(wl, wr, k)
    arm("l", 1, grip, wl, r.lelb)
    pose["_world"] = w
    return pose
