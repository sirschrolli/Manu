"""
Das Gerüst der Zombies (seit 2.0) und die Rechnung, mit der sie sich bewegen.

Alle Zombies – Wiedergänger, Mumie, Wasserleiche, untoter Dorfbewohner, Moderborstling – haben die Maße des Menschen von Minecraft: Beine
zwölf Einheiten, Leib zwölf, Kopf acht. Ihre Bilder bleiben, wie sie sind; das Spiel teilt das Modell beim Laden an Hüfte, Ellbogen, Knie
und Knöchel (client/model/monster/ZombieJoints). Hier steht, wo diese Gelenke sitzen.

Eine Haltung beschreibt man wie bei den Herrschern (rulers/rig.py): wo die Hüfte ist, wie der Rumpf geneigt ist, wohin er blickt, wo die
Hände und Füße sind; Schultern, Ellbogen, Knie rechnet :func:`solve`. Koordinaten wie im Modell: x nach seiner Linken, y nach unten
(Boden 24), −z ist vorn.
"""
from __future__ import annotations

from dataclasses import dataclass, replace

import numpy as np

from ..rulers.rig import _slerp, frame, limb, matrix, quat, unit  # noqa: F401  (frame, matrix, quat braucht moves.py)
from ..stage import euler

GROUND = 24.0
HIP_Y = 12.0
WAIST = 3.0                                  # so weit über der Hüfte knickt der Rumpf
THIGH, SHIN, ANKLE = 5.0, 5.0, 2.0
UPPER, FORE = 4.0, 5.0                       # Unterarm bis zur Handfläche (die Finger reichen eine Einheit weiter)
HIP_X = 1.9
SHOULDER = np.array([6.0, 2.0 - (HIP_Y - WAIST), 0.0])
BALL = 1.5                                   # vom Knöchel zum Ballen

#: Knochen, die eine Bewegung steuert: erst alles von der Hüfte abwärts, dann der Oberkörper – so lässt sich beides getrennt mischen
DRIVEN = ("hips", "thigh_r", "shin_r", "foot_r", "thigh_l", "shin_l", "foot_l", "robe",
          "chest", "head", "jaw", "arm_r", "forearm_r", "arm_l", "forearm_l")
UPPER_FROM = DRIVEN.index("chest")
MOVED = ("hips", "arm_r", "arm_l")

PIVOTS = {
    "hips": (None, (0.0, HIP_Y, 0.0)),
    "thigh_r": ("hips", (-HIP_X, 0.0, 0.0)),
    "shin_r": ("thigh_r", (0.0, THIGH, 0.0)),
    "foot_r": ("shin_r", (0.0, SHIN, 0.0)),
    "thigh_l": ("hips", (HIP_X, 0.0, 0.0)),
    "shin_l": ("thigh_l", (0.0, THIGH, 0.0)),
    "foot_l": ("shin_l", (0.0, SHIN, 0.0)),
    "robe": ("hips", (0.0, -1.0, 0.0)),
    "chest": ("hips", (0.0, -WAIST, 0.0)),
    "head": ("chest", (0.0, -(HIP_Y - WAIST), 0.0)),
    "jaw": ("head", (0.0, -0.6, -2.0)),
    "arm_r": ("chest", tuple(SHOULDER * np.array([-1, 1, 1]))),
    "forearm_r": ("arm_r", (0.0, UPPER, 0.0)),
    "arm_l": ("chest", tuple(SHOULDER)),
    "forearm_l": ("arm_l", (0.0, UPPER, 0.0)),
}


@dataclass
class Rig:
    """Eine Haltung, wie man sie beschreibt. Winkel in Grad, Orte in Modelleinheiten (Wurzel = Mitte zwischen den Füßen)."""
    hip: tuple = (0.0, 0.0, 0.0)             # Versatz der Hüfte (y > 0: tiefer)
    hipr: tuple = (0.0, 0.0, 0.0)            # Drehung der Hüfte (x > 0: nach vorn geneigt)
    chest: tuple = (0.0, 0.0, 0.0)           # Rumpf gegen die Hüfte
    look: tuple = (0.0, 0.0, 0.0)            # Lage des Kopfes im Raum
    jaw: float = 6.0                         # Kiefer offen (Grad)
    rh: tuple = (-6.0, 10.0, -8.0)           # Mitte der rechten Hand
    relb: tuple = (-0.5, 0.8, 0.4)           # wohin der Ellbogen ausweicht (im Rumpf)
    lh: tuple = (6.0, 10.0, -8.0)
    lelb: tuple = (0.5, 0.8, 0.4)
    fr: tuple = (-2.0, 0.0, 0.0, 0.0, 0.0)   # rechter Fuß: x, z, Drehung (Grad, + = nach außen), Ferse hoch (Grad), Hub
    fl: tuple = (2.0, 0.0, 0.0, 0.0, 0.0)
    free: float = 0.0                        # 1: die Beine sind fort oder liegen – sie folgen der Hüfte, statt auf dem Boden zu stehen
    legr: tuple = (0.0, 0.0, 0.0)            # … dann so gedreht (gegen die Hüfte): Schenkel x, Schenkel z, Knie
    legl: tuple = (0.0, 0.0, 0.0)
    # (Felder der Herrscher, die moves.py kennt; hier ohne Bedeutung)
    belly: tuple = (0.0, 0.0, 0.0)
    rup: tuple = (0.0, 0.0, -1.0)
    redge: tuple = (0.0, 1.0, 0.0)
    lup: tuple = (0.0, 0.0, -1.0)
    ledge: tuple = (0.0, 1.0, 0.0)
    lgrip: float = 0.0
    lhold: float = 0.0

    def but(self, **kw) -> "Rig":
        return replace(self, **kw)


CHANNELS = {"hip": 3, "hipr": 3, "belly": 3, "chest": 3, "look": 3, "jaw": 1, "rh": 3, "relb": 3, "lh": 3, "lelb": 3, "lgrip": 1, "lhold": 1,
            "fr": 5, "fl": 5, "free": 1, "legr": 3, "legl": 3}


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
    # ---- die Beine
    lean = []
    for side, sx, f, leg in (("r", -1, r.fr, r.legr), ("l", 1, r.fl, r.legl)):
        x, z, yaw, pitch, lift = f
        turn = euler(0, yaw * sx * -1.0, 0)                       # + = Fußspitze nach außen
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
    # die Kutte hängt über beiden Beinen: Sie folgt ihnen halb
    put("robe", hips @ euler(float(np.clip((lean[0] + lean[1]) * 0.42, -50, 50)), 0, 0))

    chest = hips @ euler(*r.belly) @ euler(*r.chest)
    cp = put("chest", chest)
    look = euler(*r.look)
    put("head", look)
    put("jaw", look @ euler(r.jaw, 0, 0))
    for side, sx, grip, elbow in (("r", -1, r.rh, r.relb), ("l", 1, r.lh, r.lelb)):
        shoulder0 = cp + chest @ (SHOULDER * np.array([sx, 1, 1]))
        pole = chest @ np.asarray(elbow, dtype=float)
        d = np.asarray(grip, dtype=float) - shoulder0
        reach = float(np.linalg.norm(d))
        lift = max(0.0, reach - (UPPER + FORE) * 0.92) * 0.8          # die Schulter geht mit, wenn die Hand weit fort ist
        up = max(0.0, float(-(chest.T @ unit(d))[1])) * 0.8           # Arm über Schulterhöhe: die Schulter hebt sich
        shift = unit(d) * min(1.4, lift) + chest @ np.array([0.0, -up, 0.0])
        ra, rf, _, _ = limb(shoulder0 + shift, np.asarray(grip, dtype=float), UPPER, FORE, pole, 1.0)
        put(f"arm_{side}", ra, chest.T @ shift)
        put(f"forearm_{side}", rf)
    pose["_world"] = w
    return pose
