"""
Das gemeinsame Gerüst der Herrscher (seit 2.0) und die Rechnung, mit der sie sich bewegen.

Alle Herrscher – die vier großen und die vielen kleineren – haben dieselben Gelenke an denselben Stellen; nur was daran hängt
(Leib, Rüstung, Haar, Waffe), unterscheidet sie. So passt jede Bewegung zu jedem.

Eine Haltung wird nicht über Winkel beschrieben, sondern so, wie man sie sich vorstellt: wo die Hüfte ist, wie der Rumpf gedreht
ist, **wo die Waffe ist und wohin sie zeigt**, wo die Füße stehen. Schultern, Ellbogen, Handgelenke, Knie rechnet :func:`solve`
daraus aus (Arme und Beine als Zweigelenk-Ketten). Bei Waffen für zwei Hände greift die linke Hand immer an den Schaft, und die
Füße bleiben am Boden, wo sie stehen. Koordinaten wie im Modell: x nach seiner Linken, y nach unten (Boden 24), −z ist vorn.
"""
from __future__ import annotations

import math
from dataclasses import dataclass, field, replace

import numpy as np

from ..geometry import Model
from ..stage import euler

GROUND = 24.0
HIP_Y = 10.0
THIGH, SHIN, ANKLE = 6.6, 5.9, 1.5
UPPER, FORE, PALM = 5.8, 5.4, 1.5
HIP_X = 2.2
SHOULDER = np.array([5.4, -5.7, 0.0])

#: Knochen, die eine Bewegung steuert (in dieser Reihenfolge in der Bewegungsdatei)
DRIVEN = ("hips", "belly", "chest", "neck", "head", "arm_r", "forearm_r", "hand_r", "weapon_r", "arm_l", "forearm_l", "hand_l",
          "weapon_l", "thigh_r", "shin_r", "foot_r", "thigh_l", "shin_l", "foot_l",
          # folgen von selbst: Schulterstücke dem Arm (halb), Waffenrock und Beintaschen den Schenkeln
          "shoulder_r", "shoulder_l", "skirt_f", "skirt_f2", "skirt_b", "skirt_b2", "tasset_r", "tasset_l")
#: davon mit eigenem Versatz (Hüfte wandert, Schultern gehen mit)
MOVED = ("hips", "arm_r", "arm_l", "shoulder_r", "shoulder_l")

PIVOTS = {
    "hips": (None, (0.0, HIP_Y, 0.0)),
    "belly": ("hips", (0.0, -1.0, 0.0)),
    "chest": ("belly", (0.0, -4.4, 0.0)),
    "neck": ("chest", (0.0, -7.0, 0.1)),
    "head": ("neck", (0.0, -1.1, -0.2)),
    "arm_r": ("chest", (-5.4, -5.7, 0.0)),
    "forearm_r": ("arm_r", (0.0, UPPER, 0.0)),
    "hand_r": ("forearm_r", (0.0, FORE, 0.0)),
    "weapon_r": ("hand_r", (0.0, PALM, 0.0)),
    "arm_l": ("chest", (5.4, -5.7, 0.0)),
    "forearm_l": ("arm_l", (0.0, UPPER, 0.0)),
    "hand_l": ("forearm_l", (0.0, FORE, 0.0)),
    "weapon_l": ("hand_l", (0.0, PALM, 0.0)),
    "thigh_r": ("hips", (-HIP_X, 0.0, 0.0)),
    "shin_r": ("thigh_r", (0.0, THIGH, 0.0)),
    "foot_r": ("shin_r", (0.0, SHIN, 0.0)),
    "thigh_l": ("hips", (HIP_X, 0.0, 0.0)),
    "shin_l": ("thigh_l", (0.0, THIGH, 0.0)),
    "foot_l": ("shin_l", (0.0, SHIN, 0.0)),
    "shoulder_r": ("chest", (-5.4, -5.7, 0.0)),
    "shoulder_l": ("chest", (5.4, -5.7, 0.0)),
    "skirt_f": ("hips", (0.0, 0.6, -3.3)),
    "skirt_f2": ("skirt_f", (0.0, 5.2, 0.0)),
    "skirt_b": ("hips", (0.0, 0.6, 3.3)),
    "skirt_b2": ("skirt_b", (0.0, 5.2, 0.0)),
    "tasset_r": ("hips", (-4.6, 1.2, 0.0)),
    "tasset_l": ("hips", (4.6, 1.2, 0.0)),
}


def skeleton(m: Model) -> None:
    """Legt die gemeinsamen Knochen an (Ruhehaltung: Arme hängen leicht abgespreizt, Waffen zeigen nach vorn)."""
    rest = {"arm_r": (0, 0, 7), "arm_l": (0, 0, -7), "weapon_r": (90, 0, 0), "weapon_l": (90, 0, 0)}
    for name, (parent, pivot) in PIVOTS.items():
        m.bone(name, parent or "root", pivot=pivot, rotation=rest.get(name, (0, 0, 0)))


# =============================================================================================
# Rechnen
# =============================================================================================

def unit(v, default=(0.0, 1.0, 0.0)) -> np.ndarray:
    v = np.asarray(v, dtype=float)
    n = np.linalg.norm(v)
    return v / n if n > 1e-9 else np.asarray(default, dtype=float)


def frame(up, edge) -> np.ndarray:
    """Lage einer Waffe: ``up`` = vom Griff zur Spitze, ``edge`` = wohin die Schneide (oder die Schlagfläche) zeigt.
    Spalten = Achsen der Waffe (x, y, z); im Bau der Waffe zeigt −y nach oben, −z ist die Schneide."""
    y = -unit(up)
    z = -np.asarray(edge, dtype=float)
    z = z - y * float(z @ y)
    z = unit(z, default=np.cross(y, (1.0, 0.0, 0.0)))
    return np.stack([np.cross(y, z), y, z], axis=1)


def limb(root: np.ndarray, target: np.ndarray, a: float, b: float, pole: np.ndarray, back: float) -> tuple:
    """Zweigelenk-Kette von ``root`` nach ``target`` (Längen a, b), das Gelenk weicht nach ``pole`` aus.
    ``back``: +1, wenn das Gelenk am Glied hinten (+z) liegt (Ellbogen), −1 vorn (Knie).
    Gibt (Drehung oben, Drehung unten, Ort des Gelenks, Ort des Endes) zurück."""
    d = target - root
    dist = float(np.linalg.norm(d))
    dist_c = min(max(dist, abs(a - b) + 0.05), a + b - 0.02)
    n = unit(d)
    p = pole - n * float(pole @ n)
    p = unit(p, default=np.cross(n, (1.0, 0.0, 0.0)))
    cos_a = (a * a + dist_c * dist_c - b * b) / (2 * a * dist_c)
    cos_a = min(1.0, max(-1.0, cos_a))
    sin_a = math.sqrt(max(0.0, 1 - cos_a * cos_a))
    joint = root + n * (a * cos_a) + p * (a * sin_a)
    end = root + n * dist_c

    def rot(y):
        # am Scharnier mitgedreht: eine Vierteldrehung weiter in der Ebene des Glieds (bis 31.12. klappte das untere Glied um, war es stark gebeugt)
        z = (p * float(y @ n) - n * float(y @ p)) * back
        return np.stack([np.cross(y, z), y, z], axis=1)

    return rot(unit(joint - root)), rot(unit(end - joint)), joint, end


@dataclass
class Rig:
    """Eine Haltung, wie man sie beschreibt. Winkel in Grad, Orte in Modelleinheiten (Wurzel = Mitte zwischen den Füßen)."""
    hip: tuple = (0.0, 0.0, 0.0)             # Versatz der Hüfte (y > 0: tiefer)
    hipr: tuple = (0.0, 0.0, 0.0)            # Drehung der Hüfte (x > 0: nach vorn geneigt … wie ein ModelPart)
    belly: tuple = (0.0, 0.0, 0.0)
    chest: tuple = (0.0, 0.0, 0.0)
    look: tuple = (0.0, 0.0, 0.0)            # Blick (im Raum, unabhängig vom Rumpf)
    rh: tuple = (-7.0, 12.0, -3.0)           # Mitte der rechten Faust
    rup: tuple = (0.0, 0.0, -1.0)            # wohin die Waffe zeigt
    redge: tuple = (0.0, 1.0, 0.0)           # wohin die Schneide zeigt
    relb: tuple = (-0.7, 0.5, 0.6)           # wohin der Ellbogen ausweicht (im Rumpf)
    lh: tuple = (7.0, 12.0, -3.0)
    lup: tuple = (0.0, 0.0, -1.0)
    ledge: tuple = (0.0, 1.0, 0.0)
    lelb: tuple = (0.7, 0.5, 0.6)
    lgrip: float = 0.0                       # linke Hand am Schaft der rechten Waffe: so weit über der rechten Faust …
    lhold: float = 0.0                       # … wenn 1 (0: eigene Waffe nach lh/lup/ledge)
    fr: tuple = (-2.6, 0.0, 0.0, 0.0, 0.0)   # rechter Fuß: x, z, Drehung (Grad, + = nach außen), Ferse hoch (Grad), Hub
    fl: tuple = (2.6, 0.0, 0.0, 0.0, 0.0)

    def but(self, **kw) -> "Rig":
        return replace(self, **kw)


CHANNELS = {"hip": 3, "hipr": 3, "belly": 3, "chest": 3, "look": 3, "rh": 3, "relb": 3, "lh": 3, "lelb": 3, "lgrip": 1, "lhold": 1,
            "fr": 5, "fl": 5}


#: so weit beugt sich ein Handgelenk zur Seite
BEND = math.radians(50)


def _hand(forearm: np.ndarray, axis: np.ndarray) -> np.ndarray:
    """Lage der Faust: ihr Loch (z) liegt auf ``axis`` (Schaft nach unten), sonst folgt sie dem Unterarm. Weiter als ein Handgelenk
    sich beugt, knickt sie nicht ab: Läuft der Schaft fast längs des Unterarms, liegt er schräg in der Faust."""
    y0 = forearm[:, 1]
    d = float(y0 @ axis)
    y = y0 - axis * d
    if np.linalg.norm(y) < 0.05:
        y = -forearm[:, 2] - axis * float(-forearm[:, 2] @ axis)
    y = unit(y)
    bend = math.asin(min(1.0, abs(d)))
    if bend > BEND:
        y = unit((y0 * math.sin(bend - BEND) + y * math.sin(BEND)) / math.sin(bend))
    z = unit(axis - y * float(axis @ y))
    return np.stack([np.cross(y, z), y, z], axis=1)


def solve(r: Rig, bar_l: bool = False) -> dict:
    """Haltung → {Knochen: (Drehung im Elternknochen, Versatz)}. ``bar_l``: Links wird ein Schild an einem Querriegel gehalten
    (lup = seine Oberkante, ledge = wohin er zeigt)."""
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
    put("belly", hips @ euler(*r.belly))
    put("chest", w["belly"][0] @ euler(*r.chest))
    chest, cp = w["chest"]
    # der Kopf blickt, wohin er soll; der Hals nimmt ihm die Hälfte des Wegs ab
    look = euler(*r.look)
    half = _slerp(chest, look, 0.45)
    put("neck", half)
    put("head", look)

    # ---- die Arme
    wr = frame(r.rup, r.redge)

    def arm(side: str, sx: int, grip, weapon, elbow, axis):
        shoulder0 = cp + chest @ (SHOULDER * np.array([sx, 1, 1]))
        pole = chest @ np.asarray(elbow, dtype=float)
        # die Schulter geht mit, wenn die Hand weit fort ist
        d = np.asarray(grip, dtype=float) - shoulder0
        reach = float(np.linalg.norm(d))
        lift = max(0.0, reach - (UPPER + FORE + PALM) * 0.86) * 0.8
        up = max(0.0, float(-(chest.T @ unit(d))[1])) * 1.1        # Arm über Schulterhöhe: die Schulter hebt sich
        shift = unit(d) * min(2.0, lift) + chest @ np.array([0.0, -up, 0.0])
        shoulder = shoulder0 + shift
        goal = np.asarray(grip, dtype=float)
        wrist = goal - unit(d) * PALM
        best = None
        for i in range(16):
            ra, rf, joint, end = limb(shoulder, wrist, UPPER, FORE, pole, 1.0)
            rh = _hand(rf, axis)
            off = goal - rh[:, 1] * PALM - end
            miss = float(off @ off)
            if best is None or miss < best[0]:
                best = (miss, ra, rf, rh)
            if miss < 1e-5:
                break
            wrist = end + off * (0.8 if i < 4 else 0.45)
        _, ra, rf, rh = best
        put(f"arm_{side}", ra, chest.T @ shift)
        put(f"forearm_{side}", rf)
        put(f"hand_{side}", rh)
        put(f"weapon_{side}", weapon)

    arm("r", -1, r.rh, wr, r.relb, wr[:, 1])
    if r.lhold >= 0.999:
        # nach dem, wo die rechte Waffe wirklich ist (reicht der Arm nicht, folgt sie der Hand)
        at = w["weapon_r"][1] - wr[:, 1] * r.lgrip
        arm("l", 1, at, wr, r.lelb, wr[:, 1])
    else:
        wl = frame(r.lup, r.ledge)
        grip = np.asarray(r.lh, dtype=float)
        if r.lhold > 0.001:
            at = w["weapon_r"][1] - wr[:, 1] * r.lgrip
            grip = grip + (at - grip) * r.lhold
            wl = _slerp(wl, wr, r.lhold)
        arm("l", 1, grip, wl, r.lelb, wl[:, 0] if bar_l else wl[:, 1])

    # ---- die Beine
    for side, sx, f in (("r", -1, r.fr), ("l", 1, r.fl)):
        x, z, yaw, pitch, lift = f
        turn = euler(0, yaw * sx * -1.0, 0)                       # + = Fußspitze nach außen
        ball = np.array([x, GROUND - lift, z]) + turn @ np.array([0.0, 0.0, -2.3])
        rf = turn @ euler(pitch, 0, 0)
        ankle = ball + rf @ np.array([0.0, -ANKLE, 2.3])
        hip = w["hips"][1] + hips @ np.array([HIP_X * sx, 0.0, 0.0])
        pole = turn @ np.array([0.0, -0.15, -1.0]) + hips @ np.array([0.0, 0.0, -0.35])
        rt, rs, joint, end = limb(hip, ankle, THIGH, SHIN, pole, -1.0)
        put(f"thigh_{side}", rt)
        put(f"shin_{side}", rs)
        put(f"foot_{side}", rf)
    # ---- was von selbst folgt
    for side, sx in (("r", -1), ("l", 1)):
        off = pose[f"arm_{side}"][1]
        put(f"shoulder_{side}", _slerp(chest, w[f"arm_{side}"][0] @ euler(0, 0, -7 * sx * -1.0), 0.42), off)
    lean = {}
    for side in "rl":
        d = hips.T @ w[f"thigh_{side}"][0][:, 1]
        lean[side] = (math.degrees(math.atan2(-d[2], max(0.05, d[1]))), math.degrees(math.atan2(d[0], max(0.05, d[1]))))
    ahead, behind = max(0.0, *(v[0] for v in lean.values())), max(0.0, *(-v[0] for v in lean.values()))
    twist = (lean["l"][0] - lean["r"][0]) * 0.10
    ahead, behind = min(75.0, ahead * 0.92), min(60.0, behind * 0.92)
    # lehnt sich die Hüfte, hängt der Stoff trotzdem senkrecht
    tilt = math.degrees(math.atan2(hips[2, 1], hips[1, 1]))
    put("skirt_f", hips @ euler(-max(ahead, tilt * 0.6, 0.0) - 1.0, twist, 0))
    put("skirt_f2", w["skirt_f"][0] @ euler(min(55.0, ahead * 0.8), 0, 0))
    put("skirt_b", hips @ euler(max(behind, -tilt * 0.6, 0.0) + 2.0, twist, 0))
    put("skirt_b2", w["skirt_b"][0] @ euler(-min(40.0, behind * 0.55), 0, 0))
    for side, sx in (("r", -1), ("l", 1)):
        fwd, out = lean[side]
        put(f"tasset_{side}", hips @ euler(-fwd * 0.62, 0, -8 * sx - max(0.0, out * sx) * 0.7 * sx))
    pose["_world"] = w
    return pose


# =============================================================================================
# Drehungen als Quaternionen
# =============================================================================================

def quat(m: np.ndarray) -> np.ndarray:
    """Drehmatrix → (x, y, z, w)."""
    t = m[0, 0] + m[1, 1] + m[2, 2]
    if t > 0:
        s = math.sqrt(t + 1.0) * 2
        q = ((m[2, 1] - m[1, 2]) / s, (m[0, 2] - m[2, 0]) / s, (m[1, 0] - m[0, 1]) / s, 0.25 * s)
    elif m[0, 0] > m[1, 1] and m[0, 0] > m[2, 2]:
        s = math.sqrt(1.0 + m[0, 0] - m[1, 1] - m[2, 2]) * 2
        q = (0.25 * s, (m[0, 1] + m[1, 0]) / s, (m[0, 2] + m[2, 0]) / s, (m[2, 1] - m[1, 2]) / s)
    elif m[1, 1] > m[2, 2]:
        s = math.sqrt(1.0 + m[1, 1] - m[0, 0] - m[2, 2]) * 2
        q = ((m[0, 1] + m[1, 0]) / s, 0.25 * s, (m[1, 2] + m[2, 1]) / s, (m[0, 2] - m[2, 0]) / s)
    else:
        s = math.sqrt(1.0 + m[2, 2] - m[0, 0] - m[1, 1]) * 2
        q = ((m[0, 2] + m[2, 0]) / s, (m[1, 2] + m[2, 1]) / s, 0.25 * s, (m[1, 0] - m[0, 1]) / s)
    q = np.array(q)
    return q / np.linalg.norm(q)


def matrix(q) -> np.ndarray:
    x, y, z, w = np.asarray(q, dtype=float) / np.linalg.norm(q)
    return np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)],
                     [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
                     [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]])


def _slerp(a: np.ndarray, b: np.ndarray, t: float) -> np.ndarray:
    qa, qb = quat(a), quat(b)
    if qa @ qb < 0:
        qb = -qb
    c = min(1.0, float(qa @ qb))
    if c > 0.9995:
        return matrix(qa + (qb - qa) * t)
    th = math.acos(c)
    return matrix((qa * math.sin((1 - t) * th) + qb * math.sin(t * th)) / math.sin(th))
