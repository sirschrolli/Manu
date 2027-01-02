"""Wie die Bosse sterben: In Java sinken ihre Modelle mit der Uhr `deathTime` zusammen (setupAnim der Modelle, scale der Zeichner). Der Export hält gerade diese Uhr an,
darum fehlte es: Sie standen bis zuletzt aufrecht im Funkenregen. Hier wird je Boss eine Bewegung „death“ daraus; das Script spielt sie, sobald er fällt (boss/core/boss.js).

  POSED    Hüter, deren Haltungen als Zahlen in einer Datei stehen (…Poses.java): Ruhe, Todeshaltung, so viele Ticks bis dahin
  DYING    die übrigen: eine Funktion über die Zeit, abgeschrieben aus dem Modell. Drehungen in Grad, Wege in Bildpunkten nach unten (wie in Java)
  HANGS    was danach noch von Leib und Beinen abhängt: Mäntel und Schürzen hängen, auch wenn er sich neigt; Flammen und Kronen verlöschen
  MELTS    die letzten Augenblicke: Er sackt in sich zusammen und zerfließt (so viele Ticks vor dem Ende, in so vielen, wie weit)"""
import math
import re

import numpy as np

from . import rig
from .common import ROOT
from .entity_waves import ALL, WHOLE

CLIENT = ROOT / "src/main/java/io/github/sirschrolli/kingdomsatwar/client"
#: Dauer in Ticks (DEATH_TICKS der Wesen; Mini-Bosse sterben wie jedes Wesen in zwanzig, das Script gibt ihnen 24)
TICKS = {"sordin": 100, "ventor": 70, "ignara": 80, "phasmor": 90, "sea_witch": 60, "soul_shepherd": 70, "star_weaver": 80, "stone_keeper": 70, "shattered_king": 80, "reef_colossus": 100,
         "glutschmied": 60, "asteria": 80, "spider_queen": 24, "spider_knight": 24, "hour_warden": 100, "anni_troll": 80, "brood_mother": 24}
POSED = {"sordin": ("renderer/deep/Sordin", "P_READY", "P_DEATH", 30), "ignara": ("renderer/nether/Ignara", "P_READY", "P_DEATH", 24), "phasmor": ("renderer/end/Phasmor", "P_READY", "P_DEATH", 26),
         "stone_keeper": ("renderer/fae/StoneKeeper", "P_READY", "P_DEATH", 22), "glutschmied": ("renderer/nether/Glutschmied", "P_READY", "P_DEATH", 18),
         "ventor": ("renderer/arena/Ventor", "P_IDLE", "DEATH", 0)}
MELTS = {"stone_keeper": (12, 10, (0.15, -0.55, 0.15)), "sea_witch": (16, 14, (0.2, -0.7, 0.2)), "soul_shepherd": (18, 16, (0.35, -0.85, 0.35)), "star_weaver": (20, 18, (-0.5, -0.9, -0.5))}
SIDES = (("left", 1), ("right", -1))


def _soft(d):
    d = min(1.0, max(0.0, d))
    return d * d * (3 - 2 * d)


def _span(d, begin, end):
    return _soft((d - begin) / (end - begin))


def _witch(t, at, turn):
    """Sie sinkt rücklings, die Arme treiben schlaff über dem Kopf."""
    e = _soft(t / 30)
    goal = {"swim": (-63.03, None), "head": (-28.65, None), "left_arm": (-148.97, -34.38), "right_arm": (-137.51, 34.38)}
    return {p: ((e * (x - turn(p)[0]), 0, 0 if z is None else e * (z - turn(p)[2])), None, None) for p, (x, z) in goal.items()}


def _shepherd(t, at, turn):
    """Er fällt in sich zusammen, der Rock breitet sich aus."""
    e = _soft(t / 40)
    return {"body": ((14.32 * e, 0, 0), (0, 6 * e, 0), None), "skirt": (None, (0, 4 * e, 0), (1 + 0.25 * e, 1, 1 + 0.25 * e)), "left_leg": ((-68.75 * e, 0, 0), (0, 4 * e, 0), None),
            "right_leg": ((-68.75 * e, 0, 0), (0, 4 * e, 0), None), "chest": ((20.05 * e, 0, 0), None, None), "head": ((34.38 * e, 0, 0), None, None), "jaw": ((28.65 * e, 0, 0), None, None),
            "left_arm": ((22.92 * e, 0, -14.32 * e), None, None), "right_arm": ((0, 0, 20.05 * e), None, None), "crook": ((0, 0, 28.65 * e), None, None)}


def _weaver(t, at, turn):
    """Die Beine rollen sich ein."""
    e = _soft(t / 30)
    out = {"body": (None, (0, 2.5 * e, 0), None), "abdomen": ((-11.46 * e, 0, 0), None, None), "palp_l": ((34.38 * e, 0, 0), None, None), "palp_r": ((34.38 * e, 0, 0), None, None)}
    for side, sign in (("l", 1), ("r", -1)):
        for i in range(1, 5):
            leg = f"leg_{side}{i}"
            out |= {leg: (None, (0, 2.5 * e, 0), None), f"{leg}_femur": ((0, 0, -51.57 * e * sign), None, None), f"{leg}_tibia": ((0, 0, 74.48 * e * sign), None, None),
                    f"{leg}_tarsus": ((0, 0, 51.57 * e * sign), None, None)}
    return out


def _curl(t, at, turn):
    """Spinnenbeine ziehen sich an den Leib."""
    k = min(1.0, t / 10)
    out = {f"{side}_palp": ((34.38 * k, 0, 0), None, None) for side, _ in SIDES}
    for side, sign in SIDES:
        for i, pair in enumerate(("front", "mid_front", "mid_back", "back")):
            out |= {f"{side}_{pair}_leg": ((57.3 * k, sign * (-14.32 if i < 2 else 14.32) * k, 0), None, None), f"{side}_{pair}_shin": ((51.57 * k, 0, 0), None, None),
                    f"{side}_{pair}_foot": ((45.84 * k, 0, 0), None, None)}
    return out


def _colossus(t, at, turn):
    """Die Beine rollen sich ein, die Scheren sinken, die Augen hängen."""
    d = min(1.0, t / 40)
    out = {"body": ((6.88 * d, 0, 0), (0, 2.5 * d, 0), None)}
    for side, sign in SIDES:
        out |= {f"{side}_forearm": ((34.38 * d, 0, 0), None, None), f"{side}_arm": ((0, 0, sign * 17.19 * d), None, None), f"{side}_eye": ((51.57 * d, 0, 0), None, None),
                f"{side}_claw_finger": ((0, sign * 28.65 * d, 0), None, None)}
        for k in range(3):
            out |= {f"{side}_leg_{k}": ((0, 0, sign * 28.65 * d), None, None), f"{side}_leg_{k}_low": ((0, 0, sign * 51.57 * d), None, None)}
    return out


def _king(t, at, turn):
    """Er sackt nieder, das Herz bricht auseinander, die Splitter seiner Krone stieben davon, die Hände fallen."""
    d = min(1.0, t / 80)
    sink = _span(d, 0, 0.6)
    out = {"body": ((22.92 * sink, 0, 0), (0, 6 * d * d, 0), None), "head": ((31.51 * _span(d, 0.1, 0.7), 0, 0), None, None), "heart_l": (None, (-3 * d, 0, 0), None), "heart_r": (None, (3 * d, 0, 0), None),
           "robe_front": ((-11.46 * d, 0, 0), None, None), "robe_back": ((11.46 * d, 0, 0), None, None)}
    for k in range(7):
        a = math.radians(-90 + k * 360 / 7)
        out[f"crown_{k}"] = ((math.degrees(d * 0.9 * (k + 1)), 0, 0), (math.cos(a) * 10 * d, -6 * d + 14 * d * d, math.sin(a) * 10 * d), None)
    for k in range(4):
        x, _, z = at(f"fragment_{k}")
        out[f"fragment_{k}"] = (None, (1.6 * d * x, 8 * d, 1.6 * d * z), None)
    for side, sign in SIDES:
        x, y, z = at(f"{side}_hand")
        out[f"{side}_hand"] = ((sink * 45.84 * d, 0, sink * sign * 68.75 * d), (sink * (21 * sign - x), sink * (3 + 30 * d * d - y), sink * (-6 - z)), None)
        for k in range(4):
            out |= {f"{side}_finger_{k}": ((60.9 * sink, 0, 0), None, None), f"{side}_finger_{k}_tip": ((51.1 * sink, 0, 0), None, None)}
    return out


def _asteria(t, at, turn):
    """Die Schwingen des Rochens hängen, die Reiterin sinkt über der Lanze zusammen."""
    d = min(1.0, t / 80)
    out = {part: ((x * d, 0, 0), None, None) for part, x in (("body", 8), ("torso", 26), ("helm", 22), ("right_arm", 25), ("left_arm", 20), ("lance", 30))}
    for side, sign in SIDES:
        for part, z in (("", 18), ("_mid", 12), ("_tip", 12)):
            out[f"{side}_wing{part}"] = ((0, 0, sign * z * d), None, None)
    return out


def _warden(t, at, turn):
    """Er sinkt auf die Knie, die Zeiger fallen nach unten (halb sieben), dann sackt er vornüber."""
    k, slump = min(1.0, t / 24), min(1.0, max(0.0, (t - 40) / 30))
    minute, hour = min(1.0, max(0.0, (t - 30) / 20)), min(1.0, max(0.0, (t - 34) / 20))
    down = (0, 8 * k, 0)
    return {"body": ((31.51 * slump, 0, 0), down, None), "hips": (None, down, None), "leg_l": ((2.86 * k, 0, 0), down, None), "leg_r": ((-85.94 * k, 0, 0), down, None), "shin_l": ((83.08 * k, 0, 0), None, None),
            "shin_r": ((85.94 * k, 0, 0), None, None), "chest": ((10.31 * k, 0, 0), None, None), "head": ((28.65 * slump, 0, 0), None, None),
            **{part: ((22.92 * slump, 0, 0), None, None) for part in ("arm_l", "arm_r")}, **{part: ((28.65 * slump, 0, 0), None, None) for part in ("minute_blade", "hour_blade")},
            "hand_minute": ((0, 0, (180 - turn("hand_minute")[2]) * minute * minute), None, None), "hand_hour": ((0, 0, (170 - turn("hand_hour")[2]) * hour), None, None)}


#: Wie Annis Haltungen in AnniTrollModel stehen: Teil, so viele Werte (Drehung um x, y, z)
_ANNI = (("right_arm", 3), ("right_forearm", 3), ("hammer", 1), ("left_arm", 3), ("left_forearm", 3), ("body", 3), ("head", 3), ("jaw", 1), ("right_leg", 1), ("left_leg", 1))


def _anni(t, at, turn):
    """Er bricht vornüber zusammen, und als Bildfehler springt immer wieder ein Glied für einen Augenblick in eine falsche Haltung."""
    text = (CLIENT / "renderer/glitch/AnniTrollModel.java").read_text(encoding="utf-8")
    rest, dead = (np.array([float(v) for v in re.search(rf"float\[\] {name} = \{{([^}}]+)\}}", text)[1].split(",")]) for name in ("IDLE", "DEATH"))
    way, out, i, dice = (dead - rest) * min(1.0, t / 14), {}, 0, np.random.default_rng(int(t) + 7)
    for part, n in _ANNI:
        out[part] = ((*way[i:i + n], 0, 0)[:3], None, None)
        i += n
    if 0 < t < TICKS["anni_troll"] and dice.random() < 0.4:
        part = _ANNI[dice.integers(len(_ANNI))][0]
        out[part] = (tuple(a + (dice.random() - 0.5) * wide for a, wide in zip(out[part][0], (92, 92, 69))), None, None)
    return out


#: Spinnen rollen dabei auf den Rücken (WildSpiderRenderer): so viele Bildpunkte hebt es sie, damit der Leib auf dem Boden liegt
ROLLS = {"brood_mother": 10.56}
DYING = {"sea_witch": _witch, "soul_shepherd": _shepherd, "star_weaver": _weaver, "spider_queen": _curl, "spider_knight": _curl, "reef_colossus": _colossus, "shattered_king": _king, "asteria": _asteria,
         "hour_warden": _warden, "anni_troll": _anni, "brood_mother": _curl}


def _hangs(name, pose, t, ticks):
    """Zusätze nach der Haltung (`pose`: Drehung um die Querachse je Teil, in Grad)."""
    lean, left = pose("body"), 1 - min(1.0, t / ticks)
    fade = (1, max(0.05, left), 1)
    if name == "sordin":
        return {"skirt": ((-0.6 * lean, 0, 0), None, None), "skirt_low": ((-0.2 * lean, 0, 0), None, None)}
    if name == "ignara":
        return {"hair": (None, None, fade), "hem": (None, None, fade), "orb": (None, None, (fade[1],) * 3)}
    if name == "phasmor":
        knee = max(-pose("left_leg"), -pose("right_leg"), 0)
        return {"mantle": ((-0.85 * lean, 0, 0), None, None), "tabard": ((-0.9 * lean - 0.75 * knee, 0, 0), None, None), **{f"crown_{i}": (None, None, (max(0.001, left),) * 3) for i in range(5)}}
    if name == "stone_keeper":
        return {vine: ((-0.6 * lean, 0, 0), None, None) for vine in ("vine_left", "vine_right", "vine_back_0", "vine_back_1", "vine_back_2")}
    if name == "glutschmied":
        return {"apron": ((-0.85 * lean, 0, 0), None, None)}
    if name == "ventor":
        d = min(1.0, max(0.0, (t - 6) / 40))
        wide = max(0.001, 1 - d * d)
        return {"wind": (None, None, (wide, max(0.001, 1 - d), wide))}
    return {}


def _posed(name):
    """Der Weg von der Ruhe in die Todeshaltung aus den Zahlen der Java-Mod: f(t) -> { Teil: sechs Werte }."""
    file, still, dead, ticks = POSED[name]
    text = (CLIENT / f"{file}Poses.java").read_text(encoding="utf-8")
    numbers = {k: int(v) for k, v in re.findall(r"static final int (\w+) = (\d+);", text)}
    rows = [np.array([float(v) for v in re.findall(r"-?\d+(?:\.\d+)?", row)]) for row in re.findall(r"^\s*\{([-\d.f,\s]+)\},?\s*$", text.split("POSES = {", 1)[1].split("};", 1)[0], re.M)]
    parts = [k.lower() for k, v in sorted(((k, v) for k, v in numbers.items() if not k.startswith("P_") and k != "BONES"), key=lambda e: e[1])][:numbers["BONES"]]
    if any(len(row) != numbers["BONES"] * 6 for row in rows):
        raise ValueError(f"{file}Poses.java: Haltungen passen nicht zu {numbers['BONES']} Knochen")
    rest = rows[numbers[still]]
    if ticks:
        keys = [(0, still, 0), (ticks, dead, 0)]
    else:
        keys = [(int(a), b, int(c)) for a, b, c in re.findall(r"\{(\d+), (P_\w+), (\d)\}", re.search(rf"int\[\]\[\] {dead} = (.+);", text)[1])]

    def at(t):
        now = rows[numbers[keys[-1][1]]]
        for (t0, from_, _), (t1, to, kind) in zip(keys, keys[1:]):
            if t < t1:
                u = (t - t0) / max(1, t1 - t0)
                u = u * u if kind == 1 else 1 - (1 - u) ** 2 if kind == 2 else _soft(u)
                now = rows[numbers[from_]] + (rows[numbers[to]] - rows[numbers[from_]]) * u
                break
        return dict(zip(parts, (now - rest).reshape(-1, 6))), dict(zip(parts, now.reshape(-1, 6)))
    return at


#: Ventor entsteht aus dem Wind und vergeht darin: Geste -> (von Tick, bis Tick, kommt er oder geht er)
GROWS = {"ventor": {"attack_1": (0, 30, True), "attack_3": (10, 40, False)}}


#: Diese Wesen drehen, rücken oder strecken sich im Ganzen: Ihre Modelle bekommen den Knochen ALL
MOVED_WHOLE = {name for name, spec in WHOLE.items() if any(ALL in bones for _, bones in spec.get("clips", {}).values())} | set(MELTS) | set(GROWS)


def sized(name, gesture, bones):
    """Die Geste, dazu das Wachsen und Schwinden des ganzen Wesens."""
    if gesture not in GROWS.get(name, {}):
        return bones
    begin, end, comes = GROWS[name][gesture]
    steps = {}
    for i in range(9):
        share = _soft(i / 8 if comes else 1 - i / 8)
        steps[f"{(begin + (end - begin) * i / 8) / 20:g}"] = [round(max(0.02, share), 3)] * 3
    return {**bones, ALL: {"scale": steps if begin == 0 else {"0": [1, 1, 1], **steps}}}


def clip(name, geometry, rest):
    """„bones“ und Dauer (Sekunden) der Sterbebewegung; `geometry` sind die Teile des Modells, `rest` die Ruhe als Reihe (beides aus dem Export)."""
    if name not in TICKS:
        return None
    parts = {p["name"]: p for p in geometry}
    still = rig.tracks(rest, 1)
    at = lambda p: parts[p]["at"]  # noqa: E731
    turn = lambda p: np.degrees(parts[p]["rot"]) + (still.get(p, {}).get("rotation", np.zeros((1, 3)))[0])  # noqa: E731
    ticks, shots, posed = TICKS[name], [], _posed(name) if name in POSED else None
    times = [*range(0, ticks, 2), ticks]
    for t in times:
        shot = {}

        def add(more):
            for part, (angle, way, size) in more.items():
                if part not in parts:
                    raise ValueError(f"{name}: kein Teil {part}")
                old = shot.setdefault(part, [np.zeros(3), np.zeros(3), np.ones(3)])
                for i, value in enumerate((angle, way)):
                    if value is not None:
                        old[i] = old[i] + np.array(value, float)
                if size is not None:
                    old[2] = old[2] * np.array(size, float)

        if posed:
            moved, whole = posed(t)
            add({part: (six[:3], six[3:], None) for part, six in moved.items()})
            add(_hangs(name, lambda p: float(moved[p][0] if p == "body" else whole[p][0]), t, ticks))
        else:
            add(DYING[name](t, at, turn))
        shots.append(shot)
    bones = {}
    for part in {p for s in shots for p in s}:
        rows = [s.get(part, [np.zeros(3), np.zeros(3), np.ones(3)]) for s in shots]
        entry = {}
        for i, kind, plain in ((0, "rotation", 0.0), (1, "position", 0.0), (2, "scale", 1.0)):
            values = np.array([r[i] for r in rows])
            if kind == "position":
                values[:, 1] *= -1
            if np.abs(values - plain).max() > {"rotation": 0.3, "position": 0.03, "scale": 0.004}[kind]:
                entry[kind] = rig.keyframes(np.array(times) / 20, values, kind)
        if entry:
            bones[part] = entry
    if name in MELTS:
        before, last, by = MELTS[name]
        begin = ticks - before
        bones[ALL] = {"scale": {"0": [1, 1, 1], f"{begin / 20:g}": [1, 1, 1], f"{(begin + last) / 20:g}": [round(1 + v, 3) for v in by]}}
    if name in ROLLS:
        fall = {t: min(1.0, math.sqrt(max(0.0, (t - 1) / 20 * 1.6))) for t in range(0, 15)}
        bones[ALL] = {"rotation": {f"{t / 20:g}": [0, 0, round(180 * f, 1)] for t, f in fall.items()}, "position": {f"{t / 20:g}": [0, round(ROLLS[name] * (1 - math.cos(f * math.pi)) / 2, 2), 0] for t, f in fall.items()}}
    return bones, ticks / 20
