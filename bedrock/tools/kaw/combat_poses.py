"""Haltungen der Kampfstile (Java: client/combat/CombatPoses): Vorwarnung und Schlag als Bewegungen.

Der ganze Körper (Knochen root) duckt, neigt, dreht oder staucht sich um seine Füße. Menschengestalten bewegen auch Arme und Kopf; weil Java dort
von der gerade gezeigten Haltung zur Zielhaltung überblendet, wird je Wesen der Unterschied zu seiner Kampfhaltung gerechnet (Arme nach vorn beim
Wiedergänger, hängend beim Banditen). Ein Tick ist ein Zwanzigstel; jede Bewegung reicht über Vorwarnung, Schlag und Erholung."""
import json
import math
import re

import numpy as np

from .entity_waves import FIGHTING
from .rig import rnd

GROUP = "animation.kaw.combat."
#: So lange (Ticks) läuft die Haltung nach der Vorwarnung noch: Dauer des Schlags und der Erholung
TAIL = {"LUNGE": 14, "SLAM": 17, "SWEEP": 17, "CHARGE": 36, "GRAB": 64, "BITE": 14, "GUARD": 50, "BASH": 7, "BURST": 12, "DIVE": 26, "VOLLEY": 11, "AIMED": 13, "BACKSTEP": 12,
        "SPIT": 9, "THROW": 11, "BARRAGE": 22, "ROAR": 10, "FUSE_LEAP": 12, "SPORES": 9, "VINE": 6, "TRIP": 13, "BACKHAND": 15, "HEADBUTT": 18, "DISARM": 9, "LEECH": 19,
        "SUNDER": 15, "QUAKE": 33, "FROST_BREATH": 28, "NET": 11, "SPEAR": 11, "SHARDS": 11, "LIGHTNING": 32}


def clamp(v, a=0.0, b=1.0):
    return max(a, min(b, v))


def ease(x):
    x = clamp(x)
    return x * x * (3 - 2 * x)


def decay(a, ticks):
    return 0.0 if a < 0 else clamp(1 - a / ticks)


def lerp(k, a, b):
    return a + (b - a) * k


def body(pose, w, a, t):
    """Neigung nach vorn (Grad), Drehung (Grad, wie Javas YP), Stauchung, Versatz (Blöcke) – wie CombatPoses.body."""
    lean = yaw = squash = 0.0
    shift = (0.0, 0.0)
    if pose == "CROUCH":
        if a < 0:
            lean, squash = 10 * w, 0.17 * w
        else:
            k = decay(a, 12)
            lean, squash = 18 * k, -0.12 * min(1, k * 2) * k
    elif pose == "RAISE":
        if a < 0:
            lean, squash = -9 * w, -0.06 * w
        else:
            k = decay(a, 6)
            lean, squash = 22 * k, 0.1 * k
    elif pose == "COIL":
        if a < 0:
            yaw, squash = -40 * w, 0.05 * w
        else:
            k = clamp(a / 7)
            yaw = -40 + 400 * (1 - (1 - k) ** 2)
    elif pose == "TREMBLE":
        if a < 0:
            shift = (math.sin(t * 2.3) * 0.035 * w, math.cos(t * 2.9) * 0.035 * w)
            lean, squash = 7 * w, 0.05 * w
        else:
            lean = 16 + 2 * math.sin(a * 1.2)
    elif pose == "GRAB":
        lean = 12 * w if a < 0 else 14
    elif pose == "GUARD":
        lean, squash = 5 * w, 0.06 * w
    elif pose == "AIM":
        lean = -4 * w if a < 0 else -6 * decay(a, 4)
    elif pose == "REAR":
        lean, squash = (-16 * w, -0.04 * w) if a < 0 else (12 * decay(a, 6), 0.0)
    elif pose == "THROW":
        if a < 0:
            yaw, lean = 25 * w, -10 * w
        else:
            k = decay(a, 6)
            yaw, lean = -15 * k, 10 * k
    return lean, yaw, squash, shift


def arms(kind, w, a, delay):
    """(rechter Arm, linker Arm, Kopf): je (Gewicht, x, y, z) im Bogenmaß oder None – wie CombatPoses.arms."""
    before = a < 0
    right = left = head = None
    if kind in ("SLAM", "SUNDER", "QUAKE"):
        if before:
            right, left, head = (w, -2.9, -0.2, 0.2), (w, -2.9, 0.2, -0.2), (w, -0.3)
        else:
            x = lerp(decay(a, 8), -1.4, -0.3)
            right, left = (1, x, -0.1, 0.1), (1, x, 0.1, -0.1)
    elif kind == "BASH":
        right = (w if before else 1, -2.4 if before else -0.9, 0.3, 0)
    elif kind == "DISARM":
        right = (w, -2.6, -0.3, 0.15) if before else (1, lerp(decay(a, 6), -0.7, -2.0), -0.45, 0)
    elif kind == "TRIP":
        k = clamp(a / 4)
        right = (w, 0.55, 0.5, 0.6) if before else (1, lerp(k, 0.55, -0.5), lerp(k, 0.5, -0.9), lerp(k, 0.6, 0.2))
    elif kind == "BACKHAND":
        if before:
            right, left = (w, -1.35, -0.95, 0), (w * 0.5, -0.4, 0, -0.2)
        else:
            k = clamp(a / 3)
            right = (1 if a < 3 else decay(a - 3, 8), -1.3, lerp(k, -0.95, 1.05), lerp(k, 0, 0.35))
    elif kind in ("GRAB", "LEECH"):
        right, left = ((w, -1.55, -0.55, 0), (w, -1.55, 0.55, 0)) if before else ((1, -1.45, -0.12, 0), (1, -1.45, 0.12, 0))
    elif kind == "GUARD":
        right, left, head = (w, -1.95, -0.75, 0), (w, -1.95, 0.75, 0), (w, 0.25)
    elif kind == "ROAR":
        k = w if before else decay(a, 10)
        right, left, head = (k, 0.35, 0, 1.05), (k, 0.35, 0, -1.05), (k, -0.6)
    elif kind == "LIGHTNING":
        k = w if before else 1 if a < delay else decay(a - delay, 6)
        right, left, head = (k, -2.95, 0.1, 0.25), (k * 0.6, -0.6, 0, -0.3), (k, -0.35)
    elif kind == "FROST_BREATH":
        if before:
            right, left, head = (w, 0.3, 0, 0.8), (w, 0.3, 0, -0.8), (w, -0.7)
        else:
            k = decay(a, 18)
            right, left, head = (k, -0.4, 0, 0.5), (k, -0.4, 0, -0.5), (k, 0.2)
    elif kind in ("THROW", "BARRAGE", "NET", "SPEAR", "SHARDS"):
        right = (w, -2.7, 0.3, 0.2) if before else (1, lerp(decay(a, 6), -0.5, -1.7), 0, 0)
    elif kind == "SWEEP":
        k = w if before else 1 - clamp((a - 5) / 5)
        right, left = (k, -0.2, 0, 1.45), (k, -0.2, 0, -1.45)
    elif kind in ("LUNGE", "BITE"):
        k = min(1, decay(a, 14) * 2)
        right, left = ((w, 0.6, 0, 0.15), (w, 0.6, 0, -0.15)) if before else ((k, -1.7, -0.1, 0), (k, -1.7, 0.1, 0))
    elif kind in ("CHARGE", "HEADBUTT"):
        k = w if before else 1
        right, left, head = (k, 0.75, 0, 0.2), (k, 0.75, 0, -0.2), (k, 0.35)
    return right, left, head


def turn(x, y):
    """Drehung des Knochens root wie Bedrock sie rechnet (y zeigt nach oben, vorn ist −z)."""
    cx, sx, cy, sy = math.cos(x), math.sin(x), math.cos(y), math.sin(y)
    return np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]) @ np.array([[1, 0, 0], [0, cx, sx], [0, -sx, cx]])


def keys(values, usual, digits=2):
    """Schlüsselbilder je Tick, ohne die, die auf der Geraden dazwischen liegen; None, wenn sich nichts bewegt."""
    v = np.array(values, float)
    if np.abs(v - usual).max() < 0.02 * (0.02 if usual else 1):
        return None
    keep, last = [0], 0
    limit = 0.0015 if usual else 0.12
    for i in range(2, len(v)):
        steps = np.arange(last + 1, i)[:, None]
        line = v[last] + (v[i] - v[last]) * (steps - last) / (i - last)
        if np.abs(line - v[last + 1:i]).max() > limit:
            last = i - 1
            keep.append(last)
    keep.append(len(v) - 1)
    return {f"{i / 20:g}": [rnd(x, 3 if usual else digits) for x in v[i]] for i in sorted(set(keep))}


def clip(kind, move, windup, pivot, base=None):
    """Eine ganze Haltung. `base`: Kampfhaltung der Arme in Grad {knochen: [x, y, z]} – ohne sie bewegt sich nur der Körper."""
    pose, ticks = move["pose"], windup + TAIL[kind]
    rows = {"r": [], "p": [], "s": [], "rightArm": [], "leftArm": [], "head": []}
    for t in range(ticks + 1):
        w, a = ease(t / windup), t - windup if t >= windup else -1
        lean, yaw, squash, shift = body(pose, w, a, t)
        x, y = lean, -yaw
        size = np.array([1 + squash / 2, 1 - squash, 1 + squash / 2])
        moved = turn(math.radians(x), math.radians(y)) @ (size * pivot) - pivot
        rows["r"].append([x, y, 0])
        rows["p"].append([moved[0] + shift[0] * 16, moved[1], moved[2] + shift[1] * 16])
        rows["s"].append(size)
        if base:
            right, left, head = arms(kind, w, a, move["num"].get("DELAY", 26))
            for bone, goal in (("rightArm", right), ("leftArm", left)):
                rows[bone].append([0, 0, 0] if goal is None else [goal[0] * (math.degrees(g) - b) for g, b in zip(goal[1:], base[bone])])
            rows["head"].append([0, 0, 0] if head is None else [head[0] * math.degrees(head[1]), 0, 0])
    bones = {}
    for name, usual, channel in (("r", 0, "rotation"), ("p", 0, "position"), ("s", 1, "scale")):
        found = keys(rows[name], usual)
        if found:
            bones.setdefault("root", {})[channel] = found
    for bone in ("rightArm", "leftArm", "head"):
        found = keys(rows[bone], 0) if rows[bone] else None
        if found:
            bones[bone] = {"rotation": found}
    return {"animation_length": rnd(ticks / 20, 3), "bones": bones} if bones else None


def value(text):
    """Eine Zahl oder Formel zur Zeit 0 (Atmen und Wiegen stehen dann still)."""
    if not isinstance(text, str):
        return float(text)
    text = re.sub(r"(query|variable)\.[a-z_]+(\([^)]*\))?", "0", text.lower()).replace("math.sin", "S").replace("math.cos", "C")
    return float(eval(text, {"__builtins__": {}}, {"S": lambda d: math.sin(math.radians(d)), "C": lambda d: math.cos(math.radians(d))}))


def stance(rp, name):
    """(Drehpunkt von root, Kampfhaltung der Arme oder None): Ruhe und was ein Ziel auslöst zusammen."""
    geo = json.loads((rp / f"models/entity/{name}.geo.json").read_text(encoding="utf-8"))["minecraft:geometry"][0]["bones"]
    bones = {b["name"]: b for b in geo}
    pivot = np.array(bones.get("root", {}).get("pivot", [0, 24, 0]), float)
    if not all(bones.get(b, {}).get("parent") == "root" for b in ("rightArm", "leftArm")):
        return pivot, None
    base = {b: np.array(bones[b].get("rotation", [0, 0, 0]), float) for b in ("rightArm", "leftArm")}
    d = json.loads((rp / f"entity/{name}.entity.json").read_text(encoding="utf-8"))["minecraft:client_entity"]["description"]
    pre = " ".join(d.get("scripts", {}).get("pre_animation", []))
    clips = json.loads((rp / f"animations/{name}.animation.json").read_text(encoding="utf-8"))["animations"]
    for entry in d.get("scripts", {}).get("animate", []):
        key, condition = (entry, None) if isinstance(entry, str) else next(iter(entry.items()))
        if condition is not None:
            m = re.fullmatch(r"variable\.(p_\w+)", str(condition))
            rule = re.search(re.escape(f"variable.{m[1]}") + r" \+ \(\(([^?]*)\) \?", pre) if m else None
            if not rule or rule[1].strip() != "query.has_target":
                continue
        for bone in base:
            channel = clips.get(d["animations"].get(key), {}).get("bones", {}).get(bone, {}).get("rotation")
            if isinstance(channel, list):
                base[bone] = base[bone] + [value(v) for v in channel]
    # Wer die Waffe im Anschlag hält (entity_waves.py), schlägt von dort aus zu
    return pivot, {k: [b if held is None else held for held, b in zip(FIGHTING.get(name, {}).get(k, (None,) * 3), v.tolist())] for k, v in base.items()}


def build(ctx, members, kinds):
    """Schreibt rp/animations/combat.animation.json; gibt die Namen der Wesen zurück, deren Arme sich mitbewegen."""
    out, armed, windups = {}, [], {}
    windup_of = lambda kind, family: kinds[kind]["windup"] if not isinstance(kinds[kind]["windup"], dict) else kinds[kind]["windup"].get(family, kinds[kind]["windup"][""])
    for name, family, pool in members:
        if not (ctx.rp / f"models/entity/{name}.geo.json").exists():
            ctx.warn(f"Kampfhaltung: kein Modell für {name}")
            continue
        pivot, base = stance(ctx.rp, name)
        if base:
            armed.append(name)
        for kind in pool:
            if kinds[kind]["pose"] == "NONE":
                continue
            windup = windup_of(kind, family)
            if base:
                key = f"animation.kaw.{name}.c_{kind.lower()}"
            else:
                key = f"{GROUP}{kind.lower()}_{windup}" + ("" if abs(pivot[1] - 24) < 0.5 else f"_{name}")
                windups.setdefault(name, 0 if abs(pivot[1] - 24) < 0.5 else 1)
            if key not in out:
                made = clip(kind, kinds[kind], windup, pivot, base)
                if made:
                    out[key] = made
    out[GROUP + "none"] = {"animation_length": 0.05, "bones": {"root": {"rotation": [0, 0, 0]}}}
    # Kobolde graben sich ein und aus: der ganze Leib sinkt in den Boden und kommt wieder hervor
    out[GROUP + "sink"] = {"animation_length": 1.8, "loop": "hold_on_last_frame", "bones": {"root": {"position": {"0.0": [0, 0, 0], "1.8": [0, -17, 0]}}}}
    out[GROUP + "emerge"] = {"animation_length": 1.5, "bones": {"root": {"position": {"0.0": [0, -16, 0], "1.5": [0, 0, 0]}}}}
    ctx.write("rp", "animations/combat.animation.json", {"format_version": "1.8.0", "animations": out})
    ctx.report(f"{len(out)} Haltungen")
    return armed, sorted(k for k, v in windups.items() if v)
