"""Die Zombies seit 2.0 (Wiedergänger, Mumie, Wasserleiche, untoter Dorfbewohner, Moderborstling): ihre Gelenke, Bewegungen, Stümpfe und Rüstungen für Bedrock, dazu was
von ihnen abfällt, ihre Galle und die Hände aus dem Boden.

- Ihre Modelle stehen schon im Paket (entities.py). Hier bekommen sie Gelenke: Leib, Arme und Beine werden an Taille, Ellbogen, Knie und Knöchel geteilt wie in Java
  (client/renderer/monster/ZombieJoints); die Bilder bleiben, wie sie sind. Die Knochen, die Minecraft kennt (body, head, rightArm …), behalten ihren Namen.
- Die Bewegungen kommen aus assets/kingdomsatwar/zombie/zombie.moves (tools/entitygen/zombies) – mit demselben Werkzeug wie die der Herrscher (reichsleute.py) und derselben
  Regie: `kingdomsatwar:zug` ist die Nummer der laufenden Bewegung in zwei Reihen (reiche.py). Stehen, Gehen, Kriechen, Schwimmen mischt das Gerät nach dem Weg, den er zurücklegt.
- `kingdomsatwar:lost` sagt, was ihm fehlt (1 rechter Arm, 2 linker Arm, 4 Beine, 8 Kopf).
- Eine Rüstung von Minecraft knickt nicht mit: Sie wird ausgeblendet (`hide_armor`) und hier mit Gelenken selbst gezeichnet; ihre Bilder gehören Minecraft und werden nur genannt.

Zahlen für die Scripts (Nummer, Dauer und Zeichen jeder Bewegung) stehen in data/untote.js."""
import json
import math
import re

import numpy as np

from . import reichsleute, untote_minds
from .common import BEDROCK
from .reichsleute import Motion, angles, moving, turning
from .rig import rnd, vec

STEP = 60

MOVES = "assets/kingdomsatwar/zombie/zombie.moves"
JAVA = "src/main/java/io/github/sirschrolli/kingdomsatwar"
ROW, FADE = 70, 0.2
P = "query.property('kingdomsatwar:{}')".format
SIDES = ("north", "south", "east", "west", "up", "down")

#: Knochen der Bewegungen (rig.py) -> Knochen im Modell
BONES = {"hips": "becken", "thigh_r": "rightLeg", "shin_r": "rightShin", "foot_r": "rightFoot", "thigh_l": "leftLeg", "shin_l": "leftShin", "foot_l": "leftFoot", "robe": "robe",
         "chest": "body", "head": "head", "jaw": "jaw", "arm_r": "rightArm", "forearm_r": "rightForearm", "arm_l": "leftArm", "forearm_l": "leftForearm"}
LOWER = {"hips", "thigh_r", "shin_r", "foot_r", "thigh_l", "shin_l", "foot_l", "robe"}
#: Ein Halter („rightArm_0“) steht vor jedem davon: Er hat die Drehung im Stand schon, die Bewegung enthält nur, was davon abweicht
PARENTS = {"becken": "root", "rightLeg": "becken", "rightShin": "rightLeg", "rightFoot": "rightShin", "leftLeg": "becken", "leftShin": "leftLeg", "leftFoot": "leftShin", "robe": "becken",
           "body": "becken", "head": "body", "jaw": "head", "rightArm": "body", "rightForearm": "rightArm", "leftArm": "body", "leftForearm": "leftArm"}

#: Bewegungen, in denen er steht, geht oder treibt; das übrige sind Taten
STILL = ("STEHT", "STEHT2", "GEHT", "GEHT_L", "RENNT", "WASSER", "SCHWIMMT", "KRIECHT", "KRIECHT_WARTET", "REITET", "DREIZACK")
STEPS = ("GEHT", "GEHT_L", "RENNT", "KRIECHT")
#: Hiebe: Die Beine gehen dabei weiter (ZombieAnimator.legs)
BLOWS = ("HIEB", "HIEB_L", "DOPPELHIEB", "BISS", "DREIZACK_WURF")
CRAWLING = ("KRIECHT_HIEB", "KRIECHT_HIEB_L")
#: Im Stehen gezeigt; wer reitet oder treibt, behält dabei seine Beine
UPRIGHT = (*BLOWS, "TAUMELT_VORN", "TAUMELT_HINTEN", "TAUMELT_RECHTS", "TAUMELT_LINKS", "ARM_AB_L", "ARM_AB_R")


class Build:
    """Wo die Gelenke sitzen (Höhen über dem Boden, Bedrock-Maße); `unit`: so groß ist eine Einheit des Gerüsts."""

    def __init__(self, hip, waist, neck, shoulder, elbow, knee, ankle, arm, leg, unit, back=0.0):
        self.hip, self.waist, self.neck, self.shoulder, self.elbow, self.knee, self.ankle, self.arm, self.leg, self.unit, self.back = hip, waist, neck, shoulder, elbow, knee, ankle, arm, leg, unit, back

    def pivots(self) -> dict:
        a, l = self.arm, self.leg
        return {"becken": (0, self.hip, 0), "rightLeg": (-l, self.hip, 0), "rightShin": (-l, self.knee, 0), "rightFoot": (-l, self.ankle, 0),
                "leftLeg": (l, self.hip, 0), "leftShin": (l, self.knee, 0), "leftFoot": (l, self.ankle, 0), "robe": (0, self.hip + self.unit, 0),
                "body": (0, self.waist, self.back), "head": (0, self.neck, 0), "jaw": (0, self.neck + 0.6 * self.unit, -2 * self.unit),
                "rightArm": (-a, self.shoulder, 0), "rightForearm": (-a, self.elbow, 0), "leftArm": (a, self.shoulder, 0), "leftForearm": (a, self.elbow, 0)}


GROWN = Build(12, 15, 24, 22, 18, 7, 2, 6, 1.9, 1)
YOUNG = Build(4, 5.25, 9, 9, 6.5, 2.333, 0.667, 4, 1.5, 1 / 3, -0.5)      # das Kind des Moderborstlings hat seine eigene Gestalt

# ------------------------------------------------------------------------------------------- Quader teilen


def sides(cube: dict) -> dict:
    """Jede Seite eines Quaders: { Seite: (u, v, Breite, Höhe) } – auch wenn nur die Ecke der Abwicklung dasteht."""
    uv = cube["uv"]
    if isinstance(uv, dict):
        return {side: (*face["uv"], *face["uv_size"]) for side, face in uv.items()}
    (u, v), (w, h, d) = uv, cube["size"]
    faces = {"north": (u + d, v + d, w, h), "south": (u + d + w + d, v + d, w, h), "east": (u, v + d, d, h), "west": (u + d + w, v + d, d, h), "up": (u + d, v, w, d), "down": (u + d + w, v + d, w, -d)}
    if cube.get("mirror"):
        faces = {side: (a + e, b, -e, f) for side, (a, b, e, f) in faces.items()}
        faces["east"], faces["west"] = faces["west"], faces["east"]
    return faces


def slab(cube: dict, lo: float, hi: float, thin: float = 0.0, by=(0, 0, 0)) -> dict:
    """Das Stück eines Quaders zwischen diesen Höhen, um `thin` dünner und um `by` verschoben. Seine Seiten zeigen genau den Teil des Bildes, den sie auch vorher zeigten;
    die Schnittflächen bekommen, was vorn neben dem Schnitt zu sehen ist (ZombieJoints.slice)."""
    grow = cube.get("inflate", 0)
    (x, y, z), (w, h, d) = cube["origin"], cube["size"]
    x, y, z, w, h, d = x - grow, y - grow, z - grow, w + 2 * grow, h + 2 * grow, d + 2 * grow
    top, bottom = y + h, y
    hi, lo = min(hi, top), max(lo, bottom)
    faces, out = sides(cube), {}
    share = (hi - lo) / h
    for side in ("north", "south", "east", "west"):
        if side in faces:
            u, v, a, b = faces[side]
            out[side] = (u, v + b * (top - hi) / h, a, b * share)
    front = faces.get("north")
    for side, cut in (("up", hi < top - 1e-6), ("down", lo > bottom + 1e-6)):
        if not cut:
            if side in faces:
                out[side] = faces[side]
        elif front:
            u, v, a, b = front
            deep = min(d, hi - lo) / h * b
            out[side] = (u, v + b * (top - hi) / h, a, deep) if side == "up" else (u, v + b * (top - lo) / h, a, -deep)
    made = {"origin": vec(x + thin + by[0], lo + by[1], z + thin + by[2]), "size": vec(w - 2 * thin, hi - lo, d - 2 * thin),
            "uv": {side: {"uv": vec(u, v), "uv_size": vec(a, b)} for side, (u, v, a, b) in out.items()}}
    if cube.get("rotation"):
        made |= {"rotation": cube["rotation"], "pivot": vec(*(p + q for p, q in zip(cube.get("pivot", [0, 0, 0]), by)))}
    return made


def shift(cube: dict, by) -> dict:
    """Derselbe Quader an anderer Stelle."""
    out = {**cube, "origin": vec(*(a + b for a, b in zip(cube["origin"], by)))}
    if cube.get("pivot"):
        out["pivot"] = vec(*(a + b for a, b in zip(cube["pivot"], by)))
    return out


def pieces(cube: dict, joints: list, size: float) -> list:
    """Ein Quader, zerteilt an diesen Höhen (von oben nach unten): [(Nummer des Stücks, Quader)]. Kleine Stücke (Armreif, Schulterplatte) werden nicht zersägt, und was nur ein wenig
    über ein Gelenk ragt, bleibt beim Nachbarn. Die Stücke greifen ein wenig ineinander, das untere ist einen Hauch dünner: sonst flimmert es."""
    grow = cube.get("inflate", 0)
    lo, hi = cube["origin"][1] - grow, cube["origin"][1] + cube["size"][1] + grow
    which = lambda middle: sum(middle < joint for joint in joints)  # noqa: E731
    cuts = [joint for joint in joints if hi > joint + 0.8 * size and lo < joint - 0.8 * size] if hi - lo > 4.8 * size and not cube.get("rotation") else []
    if not cuts:
        return [(which((lo + hi) / 2), cube)]
    edges, out = [hi, *cuts, lo], []
    for i in range(len(edges) - 1):
        out.append((which((edges[i] + edges[i + 1]) / 2), slab(cube, edges[i + 1], edges[i] + (size if i else 0), 0.06 if i else 0.0)))
    return out


# ------------------------------------------------------------------------------------------- Gerüst


def skeleton(build: Build, rest: dict) -> list:
    """Alle Knochen, die sich bewegen, jeder mit seinem Halter – noch ohne Quader."""
    out = [{"name": "root", "pivot": [0, 24, 0]}]
    pivots, names = build.pivots(), {bone: name for name, bone in BONES.items()}
    for bone, parent in PARENTS.items():
        turn = np.degrees(angles(rest[names[bone]][None])[0])
        out.append({"name": bone + "_0", "parent": parent, "pivot": vec(*pivots[bone]), **({"rotation": vec(*turn, n=2)} if np.abs(turn).max() > 0.01 else {})})
        out.append({"name": bone, "parent": bone + "_0", "pivot": vec(*pivots[bone])})
    return out


def jointed(geometry: dict, build: Build, rest: dict, more: dict = None) -> dict:
    """Dasselbe Modell mit Gelenken. `more`: weitere Quader { Knochen: [...] }."""
    old = {b["name"]: b for b in geometry["bones"]}
    bones = skeleton(build, rest)
    of = {b["name"]: b for b in bones}
    put = lambda bone, cube: of[bone].setdefault("cubes", []).append(cube)  # noqa: E731
    u = build.unit
    limbs = {"body": (["body", "becken"], [build.waist]), "rightArm": (["rightArm", "rightForearm"], [build.elbow]), "leftArm": (["leftArm", "leftForearm"], [build.elbow]),
             "rightLeg": (["rightLeg", "rightShin", "rightFoot"], [build.knee, build.ankle]), "leftLeg": (["leftLeg", "leftShin", "leftFoot"], [build.knee, build.ankle])}
    for name, (parts, joints) in limbs.items():
        for cube in old[name].get("cubes", []):
            grow = cube.get("inflate", 0)
            low, high = cube["origin"][1] - grow, cube["origin"][1] + cube["size"][1] + grow
            if name == "body" and low < build.hip - 4 * u and (low + high) / 2 < build.waist:
                put("robe", cube)                                         # die Kutte des Mönchs geht mit den Beinen
                continue
            for number, piece in pieces(cube, joints, u):
                put(parts[number], piece)
    below = lambda b: b.get("cubes") and max(c["origin"][1] + c["size"][1] for c in b["cubes"]) < build.waist + 2 * u and \
        np.mean([c["origin"][1] + c["size"][1] / 2 for c in b["cubes"]]) < build.waist  # noqa: E731
    for bone in geometry["bones"]:
        name, parent = bone["name"], bone.get("parent")
        if name in limbs or name in ("root", "head"):
            continue
        if name == "jaw":
            of["jaw"]["cubes"] = bone["cubes"]                              # (seine Drehung steht schon in der Haltung)
        elif parent in limbs and not bone.get("rotation") and bone.get("cubes") and not below(bone) and any(len(pieces(c, limbs[parent][1], u)) > 1 for c in bone["cubes"]):
            for cube in bone["cubes"]:                                     # eine Schicht darüber (Jacke, Ärmel): mitgeteilt
                for number, piece in pieces(cube, limbs[parent][1], u):
                    put(limbs[parent][0][number], piece)
        elif name in ("rightItem", "leftItem"):
            bones.append({**bone, "parent": parent.replace("Arm", "Forearm")})
        else:
            # was am Leib unterhalb der Taille hängt (Schürze, Beutel), folgt der Hüfte
            bones.append({**bone, "parent": "becken"} if parent == "body" and below(bone) else dict(bone))
    of["head"]["cubes"] = old["head"].get("cubes", [])
    for name, cubes in (more or {}).items():
        if name in of:
            of[name].setdefault("cubes", []).extend(cubes)
        else:
            bones.append(cubes)
    return {"description": {**geometry["description"], **BOUNDS}, "bones": [{k: v for k, v in b.items() if k != "cubes" or v} for b in bones]}


#: Er fällt, kriecht und liegt: Der Kasten, außerhalb dessen das Gerät ihn nicht mehr zeichnet, muss alles davon fassen
BOUNDS = {"visible_bounds_width": 5, "visible_bounds_height": 3.6, "visible_bounds_offset": [0, 1.2, 0]}

# ------------------------------------------------------------------------------------------- Stümpfe und Glieder


def flesh(at, size) -> dict:
    return _box((0, 0), at, size)


def bone_end(at, size) -> dict:
    return _box((21, 0), at, size)


def _box(corner, at, size) -> dict:
    """Ein Quader aus Java-Maßen (y nach unten, im ganzen Modell), jede Seite einzeln – seine Maße sind krumm."""
    (x, y, z), (w, h, d) = at, size
    raw = {"origin": vec(x, 24 - y - h, z), "size": vec(w, h, d), "uv": list(corner)}
    return {**raw, "uv": {side: {"uv": vec(a, b), "uv_size": vec(e, f)} for side, (a, b, e, f) in sides(raw).items()}}


def stumps() -> dict:
    """Fleisch und Knochen, wo etwas fehlt (ZombiePartsLayer): { Knochen: (woran er hängt, Quader) }."""
    out = {}
    for side, name in ((-1, "stumpf_arm_r"), (1, "stumpf_arm_l")):
        x, y = side * 3.7, 2.0
        out[name] = ("body", [flesh((x - 1.0, y - 1.6, -1.6), (2.0, 3.2, 3.2)), bone_end((x + side * 0.9 - 0.9, y - 0.6, -0.6), (1.8, 1.2, 1.2))])
    for side, name, leg in ((-1, "stumpf_bein_r", "rightLeg"), (1, "stumpf_bein_l", "leftLeg")):
        x, y = side * 1.9, 12.0 + 5.0
        out[name] = (leg, [flesh((x - 1.7, y - 0.7, -1.7), (3.4, 1.0, 3.4)), bone_end((x - 0.6, y, -0.6), (1.2, 1.9, 1.2))])
    out["stumpf_kopf"] = ("body", [flesh((-1.6, -0.7, -1.6), (3.2, 1.0, 3.2)), bone_end((-0.6, -1.9, -0.6), (1.2, 1.5, 1.2))])
    return out


def end(at: float, half: float, way: float) -> list:
    """Das abgerissene Ende eines Glieds, das mit der Mitte im Ursprung (Java, y nach unten) liegt."""
    return [flesh((-half, at + (-0.35 if way < 0 else -0.25), -half), (2 * half, 0.6, 2 * half)), bone_end((-0.6, at - 1.7 if way < 0 else at, -0.6), (1.2, 1.7, 1.2))]


ENDS = {"arm": (-6.0, 1.55, -1.0), "bein": (-3.5, 1.55, -1.0), "kopf": (4.0, 2.4, 1.0)}


def severed(geometry: dict) -> dict:
    """Arm, Bein und Kopf eines Modells, jedes mit seiner Mitte im Ursprung und aufrecht wie am Körper: { Teil: Quader }. (Gerechnet aus dem Modell ohne Gelenke.)"""
    old = {b["name"]: b for b in geometry["bones"]}

    def limb(name, lo, hi, x, y):
        cubes = [*old[name].get("cubes", []), *(c for b in geometry["bones"] if b.get("parent") == name and not b.get("rotation") for c in b.get("cubes", []))]
        out = []
        for cube in cubes:
            grow = cube.get("inflate", 0)
            low, high = cube["origin"][1] - grow, cube["origin"][1] + cube["size"][1] + grow
            if high > lo and low < hi:
                out.append(slab(cube, max(lo, low), min(hi, high), by=(-x, -y, 0)) if not cube.get("rotation") else shift(cube, (-x, -y, 0)))
        return out

    hangs, held = {"head"}, []
    for bone in geometry["bones"]:
        if bone["name"] == "head" or bone.get("parent") in hangs:
            hangs.add(bone["name"])
            held.append(bone)
    head = []
    for bone in held:
        for cube in bone.get("cubes", []):
            turned = {"pivot": bone["pivot"], "rotation": bone["rotation"]} if bone.get("rotation") and not cube.get("rotation") else {}
            head.append(shift({**cube, **turned}, (0, -28, 0)))
    return {"arm_r": limb("rightArm", 10, 26, -6, 18), "arm_l": limb("leftArm", 10, 26, 6, 18), "bein_r": limb("rightLeg", -2, 7, -1.9, 3.5), "bein_l": limb("leftLeg", -2, 7, 1.9, 3.5), "kopf": head}


# ------------------------------------------------------------------------------------------- Bewegungen


def thigh_pitch(turn) -> np.ndarray:
    """Wie weit ein Schenkel nach vorn oder hinten steht (Bogenmaß; ZombieJoints.pitch)."""
    down = turn[:, :, 1]
    return np.arctan2(down[:, 2], np.maximum(0.05, down[:, 1]))


def flaps(clip) -> dict:
    """Schürzen vorn und hinten gehen mit den Beinen (ZombieJoints.hang)."""
    right, left = (np.broadcast_to(thigh_pitch(clip.turn[n]), (clip.frames,)) for n in ("thigh_r", "thigh_l"))
    t = np.linspace(0, clip.seconds, clip.frames)
    out = {}
    for name, pitch in (("flap_front", np.minimum(0, np.minimum(right, left))), ("flap_back", np.maximum(0, np.maximum(right, left)))):
        turn = reichsleute.turned(np.stack([pitch * 0.95, pitch * 0, pitch * 0], -1))
        value = turning(t, turn if np.ptp(pitch) > 1e-4 else turn[:1], reichsleute.TURN)
        if value is not None:
            out[name] = {"rotation": value}
    return out


def _named(bones: dict) -> dict:
    return {BONES[name.removesuffix("_0")] + ("_0" if name.endswith("_0") else ""): channels for name, channels in bones.items()}


def scaled(value: dict) -> dict:
    """Dieselbe Bewegung für ein Wesen, dessen Kinder eigene Maße haben: Alle Wege mal `variable.mass`."""
    def frame(v):
        if isinstance(v, dict):
            return {k: frame(x) for k, x in v.items()}
        return [f"variable.mass * {x}" if x else 0 for x in v]
    bones = {}
    for name, channels in value["bones"].items():
        bones[name] = {k: ({t: frame(v) for t, v in c.items()} if isinstance(c, dict) else frame(c)) if k == "position" else c for k, c in channels.items()}
    return {**value, "bones": bones}


def movements(motion, rest) -> dict:
    """Alle Bewegungen: { Kurzname: Bewegung }. `…_beine`: nur von der Hüfte abwärts, `…_oben`: nur der Oberkörper."""
    out, low = {}, lambda bone: bone in LOWER

    def made(clip, only=None):
        value = reichsleute.animation(motion, clip, rest, [], only)
        bones = _named(value["bones"])
        if only in (None, low):
            bones |= flaps(clip)
        return {**value, "bones": bones}
    for name, clip in motion.clips.items():
        key = name.upper()
        time = {"anim_time_update": f"variable.schritt * {rnd(clip.seconds, 3)}"} if key in STEPS else {}
        if key == "DREIZACK":
            value = made(clip, lambda bone: not low(bone))
            still = motion.clips["steht"].shift
            for bone in ("arm_r", "arm_l"):                                # (liegt über dem Stand: nur, was davon abweicht)
                own = np.broadcast_to(clip.shift[bone], (clip.frames, 3)) - still[bone][:1]
                place = moving(np.linspace(0, clip.seconds, clip.frames), own)
                value["bones"].pop(BONES[bone] + "_0", None)
                if place is not None:
                    value["bones"][BONES[bone] + "_0"] = {"position": place}
            out[name] = value
            continue
        out[name] = {**made(clip), **time}
        if key in UPRIGHT:
            out[name] = made(clip, lambda bone: not low(bone))
            out[name + "_beine"] = made(clip, low)
        elif key in STILL and key not in ("STEHT2", "KRIECHT_WARTET"):
            out[name + "_beine"] = {**made(clip, low), **time}
    return out


def gaze(motion) -> dict:
    """Der Kopf folgt dem Ziel. In Java dreht er sich um die Achsen der Welt; hier hängt er am Rumpf: Je weiter der sich neigt, desto mehr wird aus dem Seitenblick ein Neigen."""
    out = {}
    for name, clip in (("blick", "steht"), ("blick_kriecht", "kriecht_wartet")):
        turns, _ = reichsleute.places(motion, motion.clips[clip])
        chest = turns[0, [n for n, _, _ in motion.bones].index("chest")]
        parts = []
        for angle in ((0, 30, 0), (20, 0, 0)):
            world = reichsleute.turned(np.radians(angle))[0]
            parts.append(np.degrees(angles((chest.T @ world @ chest)[None])[0]) / max(angle))
        yaw, nod = "math.clamp(query.target_y_rotation, -65, 65) * variable.blick", "math.clamp(query.target_x_rotation, -40, 40) * variable.blick"
        out[name] = {"loop": True, "bones": {"head_0": {"rotation": [_sum((parts[0][i], yaw), (parts[1][i], nod)) for i in range(3)]}}}
    return out


def _sum(*terms):
    text = " + ".join(f"{rnd(f, 3)} * {what}" for f, what in terms if abs(f) > 0.03)
    return text or 0


def twitches() -> dict:
    """Alle paar Sekunden ruckt etwas (ZombieAnimator.twitch): der Kopf, ein Arm, der ganze Rumpf. `variable.ruck` ist der Ausschlag, `variable.rs` die Seite."""
    e, s = "variable.ruck", "variable.rs"
    jerk = lambda arm, fore, side: {arm: {"rotation": [f"-26 * {e}", 0, f"{-12 * side} * {e}"]}, fore: {"rotation": [f"-20 * {e}", 0, 0]},  # noqa: E731
                                    "body": {"rotation": [f"2 * {e}", f"{5 * side} * {e}", 0]}, "head": {"rotation": [0, f"{-5 * side} * {e}", f"6 * {e}"]}}
    return {"zuckt_kopf": {"loop": True, "bones": {"head": {"rotation": [f"7 * {e}", f"26 * {e} * {s}", f"-17 * {e} * {s}"]}, "jaw": {"rotation": [f"20 * math.abs({e})", 0, 0]},
                                                   "body": {"rotation": [0, f"3 * {e} * {s}", 0]}}},
            "zuckt_rechts": {"loop": True, "bones": jerk("rightArm", "rightForearm", -1)}, "zuckt_links": {"loop": True, "bones": jerk("leftArm", "leftForearm", 1)},
            "zuckt_rumpf": {"loop": True, "bones": {"body": {"rotation": [f"9 * {e}", f"10 * {e} * {s}", f"6 * {e}"]}, "head": {"rotation": [f"-10 * {e}", f"-6 * {e} * {s}", f"8 * {e} * {s}"]},
                                                    "rightArm": {"rotation": [f"-10 * {e}", 0, f"6 * {e}"]}, "leftArm": {"rotation": [f"-7 * {e}", 0, f"-6 * {e}"]}}},
            # jeder Treffer geht durch den Oberkörper, auch wenn er nicht taumelt
            "getroffen": {"loop": True, "bones": {"body": {"rotation": ["-11 * variable.weh", "7 * variable.weh", 0]}, "head": {"rotation": ["-9 * variable.weh", 0, "6 * variable.weh"]}}}}


# ------------------------------------------------------------------------------------------- Regie auf dem Gerät


def acts(motion) -> dict:
    """Nummer jeder Tat (Eigenschaft kingdomsatwar:zug; die zweite Reihe zählt um ROW weiter)."""
    return {name: i for i, name in enumerate((n for n in motion.clips if n.upper() not in STILL), 1)}


def rows(number: dict) -> dict:
    """Zwei gleiche Reihen von Taten: So geht eine weich in die nächste über, und dieselbe kann zweimal nacheinander beginnen."""
    out = {}
    for row, first in (("a", 0), ("b", ROW)):
        states = {"ruh": {"transitions": [{clip: f"variable.zug == {first + n}"} for clip, n in number.items()], "blend_transition": FADE, "blend_via_shortest_path": True}}
        for clip, n in number.items():
            play = [clip] + ([{clip + "_beine": "1 - variable.beine"}] if clip.upper() in UPRIGHT else [])
            fade = FADE if not clip.startswith(("taumelt", "arm_ab")) else 0.1
            states[clip] = {"animations": play, "transitions": [{"ruh": f"variable.zug != {first + n}"}], "blend_transition": fade, "blend_via_shortest_path": True}
        out[f"controller.animation.kaw.untot.{row}"] = {"initial_state": "ruh", "states": states}
    return out


def _any(names, number) -> str:
    ids = sorted(number[n.lower()] for n in names)
    spans, start = [], ids[0]
    for a, b in zip(ids, [*ids[1:], None]):
        if b != a + 1:
            spans.append(f"variable.nr == {a}" if a == start else f"(variable.nr >= {start} && variable.nr <= {a})")
            start = b
    return "(" + " || ".join(spans) + ")"


START = [f"variable.{name} = {value};" for name, value in (("zug0", 0), ("zeit", 0), ("tat", 0), ("schritt", 0), ("weg", 0), ("blick", 0), ("geht", 0), ("renn", 0), ("kr", 0), ("re", 0),
                                                           ("wa", 0), ("sw", 0), ("ziel", 0), ("ruck", 0), ("rs", 1), ("rk", 0), ("rz", 0), ("ra", 0), ("rw", 1), ("weh", 0), ("ruest", 0), ("rh", 0), ("rb", 0), ("rl", 0),
                                                           ("rf", 0))] + ["variable.los = math.random_integer(0, 3);", "variable.keim = math.random(0, 900);"]

#: Rüstungen von Minecraft: Gegenstand, Bild der oberen und der unteren Schicht (nur genannt, nicht mitgeliefert)
METALS = (("leather", "cloth"), ("chainmail", "chain"), ("iron", "iron"), ("golden", "gold"), ("diamond", "diamond"), ("netherite", "netherite"), ("copper", "copper"))
#: Stück -> Variable, Platz, Name des Gegenstands, Schicht des Bilds
PIECES = {"helm": ("rh", "head", "helmet", 1), "brust": ("rb", "chest", "chestplate", 1), "beine": ("rl", "legs", "leggings", 2), "stiefel": ("rf", "feet", "boots", 1)}


def wearing(var: str, slot: str, item: str) -> str:
    """Welche Rüstung trägt er dort? 0: keine, sonst die Nummer in METALS (von 1 an); acht: der Schildkrötenpanzer."""
    test, extra = lambda name: f"query.is_item_name_any('slot.armor.{slot}', 'minecraft:{name}')", " : 0"  # noqa: E731
    if item == "helmet":
        extra = f" : ({test('turtle_helmet')} ? 8 : 0)"
    chain = extra[3:]
    for n in range(len(METALS), 0, -1):
        chain = f"({test(f'{METALS[n - 1][0]}_{item}')} ? {n} : {chain})"
    return f"variable.{var} = {chain};"


def before(number: dict, look: str, trident: bool, mass: str = None) -> list:
    """Was das Gerät je Bild ausrechnet, ehe es die Bewegungen mischt."""
    soft = lambda name, goal, rate=6: f"variable.{name} = variable.{name} + (({goal}) - variable.{name}) * math.min(1, {rate} * query.delta_time);"  # noqa: E731
    out = [
        look, f"variable.zug = {P('zug')};", f"variable.nr = variable.zug > {ROW} ? variable.zug - {ROW} : variable.zug;",
        "variable.zeit = variable.zug == variable.zug0 ? variable.zeit + query.delta_time : 0;", "variable.zug0 = variable.zug;",
        f"variable.fehlt = {P('lost')};", "variable.ohne_r = math.mod(variable.fehlt, 2);", "variable.ohne_l = math.mod(math.floor(variable.fehlt / 2), 2);",
        "variable.ohne_b = math.mod(math.floor(variable.fehlt / 4), 2);", "variable.ohne_k = variable.fehlt > 7;", "variable.klein = query.is_baby ? 0.5 : 1;",
        f"variable.tat = math.clamp(variable.tat + (variable.zug ? {rnd(1 / FADE, 2)} : {-rnd(1 / FADE, 2)}) * query.delta_time, 0, 1);", "variable.frei = 1 - variable.tat;",
        "variable.nass = query.is_in_water && !query.is_on_ground && !query.is_riding;",
        soft("kr", "variable.ohne_b && !variable.nass"), soft("re", "query.is_riding"), soft("sw", "variable.nass && query.is_moving", 4), soft("wa", "variable.nass && !query.is_moving", 4),
        "variable.land = math.max(0, 1 - variable.kr - variable.re - variable.sw - variable.wa);",
        soft("geht", "math.clamp(query.modified_move_speed * 8 / variable.klein, 0, 1)"), soft("renn", "math.clamp((query.modified_move_speed / variable.klein - 0.6) * 2.8, 0, 1)"),
        "variable.schritt = math.mod(variable.schritt + math.max(0, query.modified_distance_moved - variable.weg) * 0.25 / variable.klein / "
        "(variable.kr > 0.5 ? 1.188 : 1.375 + 1.125 * variable.renn), 1);", "variable.weg = query.modified_distance_moved;",
        f"variable.hieb = {_any(BLOWS, number)};", f"variable.steht = {_any(UPRIGHT, number)};", f"variable.faellt = {_any([n for n in number if n.startswith('tod')], number)};",
        # bei einem Hieb gehen die Beine weiter; wer reitet, treibt oder kriecht, behält sie ganz
        "variable.beine = 1 - variable.land + variable.hieb * variable.land * variable.geht;", "variable.unten = variable.tat * variable.steht;",
        soft("blick", "variable.faellt ? 0 : (variable.zug ? (variable.hieb ? 0.55 : 0.25) : 0.88)", 8),
        "variable.nah = query.distance_from_camera < 26;", "variable.weh = query.hurt_time > 0 && !variable.steht ? math.pow(math.clamp(query.hurt_time / 10, 0, 1), 2) : 0;",
        # Zucken: höchstens einmal in anderthalb Sekunden, jedes ein kurzes, ausklingendes Rucken
        "variable.takt = (query.life_time + variable.keim) * 20;", "variable.slot = math.floor(variable.takt / 30);",
        "variable.slot != variable.rz ? { variable.rz = variable.slot; variable.rk = math.random_integer(0, 6); variable.rs = math.random(0, 1) < 0.5 ? -1 : 1; variable.ra = math.random(0, 17); "
        "variable.rw = math.random(1.05, 1.8); };",
        "variable.rd = variable.takt - variable.slot * 30 - variable.ra;",
        "variable.ruck = variable.nah && !variable.faellt && variable.rd > 0 && variable.rd < 11 ? math.exp(-variable.rd / 1.9) * math.sin(variable.rd * 108.86) * variable.rw : 0;",
        # was er trägt, wechselt selten: einmal in der Sekunde nachsehen
        "query.life_time > variable.ruest ? { variable.ruest = query.life_time + 1; " + " ".join(wearing(*PIECES[p][:3]) for p in PIECES) + " };"]
    if trident:
        out.append(soft("ziel", "query.has_target && query.is_item_name_any('slot.weapon.mainhand', 'minecraft:trident') && !variable.ohne_b && !variable.faellt", 6))
    if mass:
        out.append(f"variable.mass = {mass};")
    return out


def animate(extra=()) -> list:
    """Welche Bewegungen mit welchem Gewicht laufen."""
    on = "variable.frei * variable.land"
    out = [{"steht": f"variable.los < 2 ? {on} * (1 - variable.geht) : 0"}, {"steht2": f"variable.los > 1 ? {on} * (1 - variable.geht) : 0"},
           {"geht": f"math.mod(variable.los, 2) ? 0 : {on} * variable.geht * (1 - variable.renn)"}, {"geht_l": f"math.mod(variable.los, 2) ? {on} * variable.geht * (1 - variable.renn) : 0"},
           {"rennt": f"{on} * variable.geht * variable.renn"}, {"kriecht": "variable.frei * variable.kr * variable.geht"}, {"kriecht_wartet": "variable.frei * variable.kr * (1 - variable.geht)"},
           {"reitet": "variable.frei * variable.re"}, {"schwimmt": "variable.frei * variable.sw"}, {"wasser": "variable.frei * variable.wa"}]
    low = "variable.unten * variable.hieb * variable.land * variable.geht"
    out += [{"geht_beine": f"math.mod(variable.los, 2) ? 0 : {low} * (1 - variable.renn)"}, {"geht_l_beine": f"math.mod(variable.los, 2) ? {low} * (1 - variable.renn) : 0"},
            {"rennt_beine": f"{low} * variable.renn"}, {"kriecht_beine": "variable.unten * variable.kr"}, {"reitet_beine": "variable.unten * variable.re"},
            {"schwimmt_beine": "variable.unten * variable.sw"}, {"wasser_beine": "variable.unten * variable.wa"}]
    out += ["reihe_a", "reihe_b", {"blick": "1 - variable.kr"}, {"blick_kriecht": "variable.kr"}, {"getroffen": "variable.weh > 0"}]
    out += [{"zuckt_kopf": "variable.ruck != 0 && (variable.rk == 1 || variable.rk == 2)"}, {"zuckt_rechts": "variable.ruck != 0 && variable.rk == 3"},
            {"zuckt_links": "variable.ruck != 0 && variable.rk == 4"}, {"zuckt_rumpf": "variable.ruck != 0 && variable.rk > 4"}]
    return [*out, *extra]


# ------------------------------------------------------------------------------------------- Rüstung


def armor(build: Build, rest: dict) -> dict:
    """Rüstungen in den Maßen von Minecraft, mit Gelenken: { Stück: Knochen }. Ein Quader mehr steht am Rand jeder Schicht ab (inflate)."""
    def box(corner, origin, size, grow, mirror=False):
        return {"origin": list(origin), "size": list(size), "uv": list(corner), "inflate": grow, **({"mirror": True} if mirror else {})}
    parts = {"helm": {"head": [box((0, 0), (-4, 24, -4), (8, 8, 8), 1.0)]},
             "brust": {"body": [box((16, 16), (-4, 12, -2), (8, 12, 4), 1.01)], "rightArm": [box((40, 16), (-8, 12, -2), (4, 12, 4), 1.0)], "leftArm": [box((40, 16), (4, 12, -2), (4, 12, 4), 1.0, True)]},
             "beine": {"body": [box((16, 16), (-4, 12, -2), (8, 12, 4), 0.51)], "rightLeg": [box((0, 16), (-3.9, 0, -2), (4, 12, 4), 0.5)], "leftLeg": [box((0, 16), (-0.1, 0, -2), (4, 12, 4), 0.5, True)]},
             "stiefel": {"rightLeg": [box((0, 16), (-3.9, 0, -2), (4, 12, 4), 1.0)], "leftLeg": [box((0, 16), (-0.1, 0, -2), (4, 12, 4), 1.0, True)]}}
    out = {}
    for piece, cubes in parts.items():
        plain = {"description": {"identifier": f"geometry.kaw.untot_{piece}", "texture_width": 64, "texture_height": 32},
                 "bones": [{"name": name, "pivot": [0, 0, 0], "cubes": cubes.get(name, [])} for name in ("body", "head", "rightArm", "leftArm", "rightLeg", "leftLeg")]}
        out[piece] = jointed(plain, build, rest)
    return out


def plates() -> tuple:
    """Bilder und Zeichner der Rüstungen: ({ Name: Bild }, { Zeichner: … }, [(Zeichner, Bedingung)])."""
    textures, renders, used = {}, {}, []
    for piece, (var, _, item, layer) in PIECES.items():
        names = []
        for _, file in METALS:
            textures[f"r{layer}_{file}"] = f"textures/models/armor/{file}_{layer}"
            names.append(f"Texture.r{layer}_{file}")
        if item == "helmet":
            textures["r1_turtle"] = "textures/models/armor/turtle_1"
            names.append("Texture.r1_turtle")
        name = f"controller.render.kaw.untot.{piece}"
        lost = {"helm": [("head", "k")], "brust": [("rightArm", "r"), ("rightForearm", "r"), ("leftArm", "l"), ("leftForearm", "l")]}.get(
            piece, [(bone, "b") for bone in ("rightShin", "rightFoot", "leftShin", "leftFoot")])
        renders[name] = {"geometry": f"Geometry.{piece}", "materials": [{"*": "Material.ruestung"}], "textures": [f"Array.metall[variable.{var} - 1]"], "arrays": {"textures": {"Array.metall": names}},
                         "part_visibility": [{"*": True}, *({bone: f"!variable.ohne_{what}"} for bone, what in lost)]}
        used.append((name, f"variable.{var} > 0"))
    return textures, renders, used


# ------------------------------------------------------------------------------------------- Was von ihnen abfällt, ihre Galle, die Hände aus dem Boden
#: Arten in der Reihenfolge von Shambler.Kind: Name im Paket, so viele Gestalten (beim Dorfbewohner einundfünfzig), sein Modell
KINDS = {"zombie": ("minecraft:zombie", 3, "untot"), "husk": ("minecraft:husk", 2, "untot"), "drowned": ("minecraft:drowned", 2, "untot"), "zombie_villager": ("minecraft:zombie_villager_v2", 51, "dorf"),
         "zombified_piglin": ("minecraft:zombie_pigman", 2, "borst")}
PARTS = ("arm_r", "arm_l", "bein_r", "bein_l", "kopf")
ARMS = 5


def limb_models(plain: dict) -> dict:
    """Je Modell ein Bündel seiner Glieder, dazu die Stümpfe daran: { Name: Geometrie }."""
    out = {}
    for model, geometry in plain.items():
        parts = severed(geometry)
        out[f"geometry.kaw.glied_{model}"] = {"description": {"identifier": f"geometry.kaw.glied_{model}", **{k: geometry["description"][k] for k in ("texture_width", "texture_height")},
                                                              "visible_bounds_width": 2, "visible_bounds_height": 2, "visible_bounds_offset": [0, 0.3, 0]},
                                              "bones": [{"name": "glied", "pivot": [0, 0, 0]}, *({"name": part, "parent": "glied", "pivot": [0, 0, 0], "cubes": parts[part]} for part in PARTS)]}
    torn = [{"name": part, "parent": "glied", "pivot": [0, 0, 0], "cubes": [shift(c, (0, -24, 0)) for c in end(*ENDS[part.split("_")[0]])]} for part in PARTS]
    out["geometry.kaw.glied_ende"] = {"description": {"identifier": "geometry.kaw.glied_ende", "texture_width": 32, "texture_height": 16, "visible_bounds_width": 2, "visible_bounds_height": 2,
                                                      "visible_bounds_offset": [0, 0.3, 0]}, "bones": [{"name": "glied", "pivot": [0, 0, 0]}, *torn]}
    return out


def hand_models(plain: dict) -> dict:
    """Fünf Arme im Kreis, die Hände nach oben (GraveHandsRenderer): { Name: Geometrie }."""
    out = {}
    for model, geometry in plain.items():
        parts, bones = severed(geometry), [{"name": "root", "pivot": [0, 0, 0]}]
        for i in range(ARMS):
            h, away = i * 7919 + 31, 0
            away = round((0.62 + (h % 7) * 0.02) * 16, 2)
            bones += [{"name": f"kreis{i}", "parent": "root", "pivot": [0, 0, 0], "rotation": [0, rnd(i * 360 / ARMS + (h % 23 - 11), 1), 0]}, {"name": f"neigt{i}", "parent": f"kreis{i}", "pivot": [0, 0, away]},
                      {"name": f"hand{i}", "parent": f"neigt{i}", "pivot": [0, 0, away], "rotation": [0, h % 60 - 30, 180],
                       "cubes": [shift(c, (0, 0, away)) for c in parts["arm_l" if i % 2 else "arm_r"]]}]
        out[f"geometry.kaw.haende_{model}"] = {"description": {"identifier": f"geometry.kaw.haende_{model}", **{k: geometry["description"][k] for k in ("texture_width", "texture_height")},
                                                               "visible_bounds_width": 3, "visible_bounds_height": 2.5, "visible_bounds_offset": [0, 0.6, 0]}, "bones": bones}
    return out


def hand_moves() -> dict:
    """Sie brechen hervor, beugen sich zueinander, greifen zu und zerren; zuletzt sinken sie zurück. Einer kommt einen Augenblick nach dem anderen."""
    bones, age = {}, "variable.alter"
    for i in range(ARMS):
        phase = math.degrees(i * 1.7)
        up = f"math.clamp(variable.hoch * 1.35 - {rnd(i * 0.07, 2)}, 0, 1)"
        bones[f"neigt{i}"] = {"rotation": [f"variable.griff * 44 - 14 + math.sin({age} * 34.4 + {rnd(phase, 1)}) * 4", 0,
                                           f"math.sin({age} * 48.7 + {rnd(phase, 1)}) * (5 + 9 * variable.zerrt) + math.sin({age} * 17.8 + {rnd(phase * 2, 1)}) * 4"]}
        bones[f"hand{i}"] = {"position": [0, f"-6.7 + 11.5 * {up}", 0]}
    return {"loop": True, "bones": bones}


def heap(ctx, plain) -> None:
    """Die drei Wesen dazu: abgefallenes Glied, Pfütze, Hände."""
    faces, spots, count = {}, {}, 0
    for name, (_, looks, model) in KINDS.items():
        spots[name] = [count, looks]
        for n in range(looks):
            faces[f"g{count + n}"] = f"textures/kaw/entity/{name}/{n}"
        count += looks
    pool = [f"Texture.g{n}" for n in range(count)]
    dorf, borst = spots["zombie_villager"][0], spots["zombified_piglin"][0]
    model_of = lambda kind: f"variable.look < {dorf} ? Geometry.{kind}_untot : (variable.look < {borst} ? Geometry.{kind}_dorf : Geometry.{kind}_borst)"  # noqa: E731
    models = {**limb_models(plain), **hand_models(plain)}
    side = lambda n: {"uv": [0, 0], "uv_size": [n, n]}  # noqa: E731
    flat = lambda name, at: {"name": name, "pivot": [0, 0, 0], "cubes": [{"origin": [-8, at, -8], "size": [16, 0, 16], "uv": {"up": side(32)}}]}  # noqa: E731
    models["geometry.kaw.galle"] = {"description": {"identifier": "geometry.kaw.galle", "texture_width": 32, "texture_height": 32, "visible_bounds_width": 5, "visible_bounds_height": 1, "visible_bounds_offset": [0, 0.3, 0]},
                                    "bones": [flat("unten", 0.3), {**flat("oben", 0.52), "rotation": [0, 137, 0]}]}
    ctx.write("rp", "models/entity/untot_glieder.geo.json", {"format_version": "1.12.0", "minecraft:geometry": list(models.values())})
    stump, bile = ctx.copy_texture("entity/undead/stumpf", "entity/untot_stumpf"), ctx.copy_texture("entity/undead/galle", "entity/untot_galle")
    only = [{"*": False}, *({part: f"variable.teil == {n}"} for n, part in enumerate(PARTS))]
    renders = {
        "controller.render.kaw.glied": {"geometry": model_of("glied"), "materials": [{"*": "Material.default"}], "textures": ["Array.haut[variable.look]"], "arrays": {"textures": {"Array.haut": pool}}, "part_visibility": only},
        "controller.render.kaw.glied_ende": {"geometry": "Geometry.ende", "materials": [{"*": "Material.default"}], "textures": ["Texture.stumpf"], "part_visibility": only},
        "controller.render.kaw.haende": {"geometry": model_of("haende"), "materials": [{"*": "Material.default"}], "textures": ["Array.haut[variable.look]"], "arrays": {"textures": {"Array.haut": pool}}}}
    # die Farbe der Galle (Shambler.Kind.bile), unten dunkler, oben heller gemischt – im selben Licht wie in Java
    text = (ctx.main.parent / "java/io/github/sirschrolli/kingdomsatwar/entity/creature/zombie/Shambler.java").read_text(encoding="utf-8")
    colors = [int(c, 16) for c in re.findall(r"\(0x([0-9A-Fa-f]{6})\)", text)]
    for layer, share, toward, alpha in (("unten", 0.18, 0x1A1A08, 225), ("oben", 0.28, 0xF4F0A0, 170)):
        tint = []
        for c in "rgb":
            place = 16 - 8 * "rgb".index(c)
            values = [rnd(((x >> place & 255) * (1 - share) + (toward >> place & 255) * share) / 255, 3) for x in colors]
            chain = values[-1]
            for n in range(len(values) - 2, -1, -1):
                chain = f"(variable.art == {n} ? {values[n]} : {chain})"
            tint.append(chain)
        renders[f"controller.render.kaw.galle.{layer}"] = {
            "geometry": "Geometry.default", "materials": [{"*": "Material.default"}], "textures": ["Texture.default"], "part_visibility": [{"*": False}, {layer: True}],
            "color": {**dict(zip("rgb", tint)), "a": f"{rnd(alpha / 255, 3)} * variable.kraft"}}
    ctx.write("rp", "render_controllers/untot_glieder.render_controllers.json", {"format_version": "1.10.0", "render_controllers": renders})
    size = lambda phase, k: f"3.4 * {k} * variable.breit * (1 + 0.03 * math.sin(query.life_time * 194.8 + {phase})) * (0.8 + 0.2 * variable.kraft)"  # noqa: E731
    ctx.write("rp", "animations/untot_glieder.animation.json", {"format_version": "1.8.0", "animations": {
        # Es überschlägt sich im Flug, liegt dann flach (ein Kopf auf der Seite) und versinkt am Ende
        "animation.kaw.glied": {"loop": True, "bones": {"glied": {"position": [0, "variable.dick * (1 - 2.4 * variable.sinkt)", 0], "rotation": [
            "variable.lage ? (variable.teil == 4 ? 0 : 90 * variable.seite) : -variable.dreht", 0, "variable.lage ? (variable.teil == 4 ? (variable.seite > 0 ? 90 : -84) : 0) : variable.dreht * 0.31"]}}},
        "animation.kaw.haende": hand_moves(),
        "animation.kaw.galle": {"loop": True, "bones": {"unten": {"scale": [size(0, 1.08), 1, size(0, 1.08)]}, "oben": {"scale": [size(120, 0.8), 1, size(120, 0.8)]}}}}})

    def being(name, **more):
        ctx.write("rp", f"entity/{name}.entity.json", {"format_version": "1.10.0", "minecraft:client_entity": {"description": {"identifier": f"kingdomsatwar:{name}", "min_engine_version": "1.26.0", **more}}})
    being("severed_limb", materials={"default": "entity_alphatest"}, textures={**faces, "stumpf": stump}, geometry={**{f"glied_{m}": f"geometry.kaw.glied_{m}" for m in plain}, "ende": "geometry.kaw.glied_ende"},
          animations={"liegt": "animation.kaw.glied"}, render_controllers=["controller.render.kaw.glied", "controller.render.kaw.glied_ende"],
          scripts={"initialize": ["variable.dreht = 0;", "variable.sinkt = 0;", "variable.seite = math.random(0, 1) < 0.5 ? -1 : 1;"], "animate": ["liegt"], "pre_animation": [
              f"variable.look = {P('look')};", f"variable.teil = {P('part')};", f"variable.lage = {P('state')};", "variable.dick = variable.teil == 4 ? 4 : 2;",
              "variable.dreht = variable.dreht + (variable.lage ? 0 : (180 + 34 * query.ground_speed) * query.delta_time);",
              "variable.sinkt = math.clamp(variable.sinkt + (variable.lage == 2 ? query.delta_time / 1.2 : 0), 0, 1);"]})
    # Der Arm, den er sich ausreißt und wirft: ein Geschoss (mobs/shots.js) mit demselben Bild, das sich überschlägt
    being("thrown_arm", materials={"default": "entity_alphatest"}, textures={**faces, "stumpf": stump}, geometry={**{f"glied_{m}": f"geometry.kaw.glied_{m}" for m in plain}, "ende": "geometry.kaw.glied_ende"},
          animations={"liegt": "animation.kaw.glied"}, render_controllers=["controller.render.kaw.glied", "controller.render.kaw.glied_ende"],
          scripts={"initialize": ["variable.dreht = 0;", "variable.sinkt = 0;", "variable.seite = 1;", "variable.teil = 1;", "variable.lage = 0;", "variable.dick = 2;"], "animate": ["liegt"], "pre_animation": [
              f"variable.look = {P('look')};", "variable.dreht = query.life_time * 830;"]})
    being("bile_puddle", materials={"default": "entity_alphablend"}, textures={"default": bile}, geometry={"default": "geometry.kaw.galle"}, animations={"wabert": "animation.kaw.galle"},
          render_controllers=["controller.render.kaw.galle.unten", "controller.render.kaw.galle.oben"],
          scripts={"initialize": ["variable.kraft = 1;", "variable.breit = 0;"], "animate": ["wabert"], "pre_animation": [
              f"variable.art = {P('look')};", "variable.breit = 1 - math.pow(1 - math.clamp(query.life_time / 0.45, 0, 1), 2);", f"variable.kraft = math.clamp(variable.kraft - ({P('state')} ? query.delta_time / 1.3 : 0), 0, 1);"]})
    being("grave_hands", materials={"default": "entity_alphatest"}, textures=faces, geometry={f"haende_{m}": f"geometry.kaw.haende_{m}" for m in plain}, animations={"greifen": "animation.kaw.haende"},
          render_controllers=[{"controller.render.kaw.haende": "query.is_alive && variable.hoch > 0.01"}],
          scripts={"initialize": ["variable.sinkt = 0;", "variable.zerrt = 0;", "variable.hoch = 0;"], "animate": ["greifen"], "pre_animation": [
              f"variable.look = {P('look')};", "variable.alter = query.life_time * 20;", f"variable.sinkt = math.clamp(variable.sinkt + ({P('state')} == 2 ? query.delta_time / 0.45 : 0), 0, 1);",
              # (erst bröckelt der Boden: Wann sie hervorbrechen, sagt das Script)
              f"variable.auf = {P('state')} ? (variable.auf ?? 0) + query.delta_time * 20 : 0;", "variable.hoch = (1 - math.pow(1 - math.clamp(variable.auf / 4, 0, 1), 3)) * (1 - variable.sinkt);",
              "variable.griff = math.clamp((variable.auf - 4) / 4, 0, 1);", "variable.zerrt = math.clamp(query.hurt_time / 10, 0, 1);"]})
    ids = {name: spot[0] for name, spot in spots.items()}
    for name, properties, more in (
            ("severed_limb", {"look": count - 1, "part": 4, "state": 2}, {"minecraft:collision_box": {"width": 0.4, "height": 0.25}, "minecraft:physics": {}}),
            ("bile_puddle", {"look": len(colors) - 1, "state": 1}, {"minecraft:collision_box": {"width": 0.1, "height": 0.1}, "minecraft:physics": {"has_gravity": False, "has_collision": False}}),
            ("grave_hands", {"look": count - 1, "state": 2}, {"minecraft:collision_box": {"width": 1.5, "height": 0.85}, "minecraft:physics": {"has_gravity": False, "has_collision": False}})):
        # Requisiten eines Augenblicks: Nur das Script bewegt sie, und gespeichert werden sie nie. Einschlagen kann man nur auf die Hände – durch die anderen beiden schlägt man hindurch.
        if name == "grave_hands":
            more |= {"minecraft:health": {"value": 60, "max": 60}, "minecraft:knockback_resistance": {"value": 1},
                     "minecraft:damage_sensor": {"triggers": [{"cause": cause, "deals_damage": "no"} for cause in ("fall", "suffocation", "drowning", "lava", "fire", "fire_tick")]}}
        else:
            more["minecraft:custom_hit_test"] = {"hitboxes": [{"pivot": [0, -80, 0], "width": 0.01, "height": 0.01}]}
        ctx.write("bp", f"entities/{name}.json", {"format_version": "1.26.50", "minecraft:entity": {
            "description": {"identifier": f"kingdomsatwar:{name}", "is_spawnable": False, "is_summonable": True,
                            "properties": {f"kingdomsatwar:{key}": {"type": "int", "range": [0, most], "default": 0, "client_sync": True} for key, most in properties.items()}},
            "components": {"minecraft:type_family": {"family": ["kaw", name, "inanimate"]}, "minecraft:transient": {}, "minecraft:conditional_bandwidth_optimization": {}, **more}}})
        ctx.text_from(f"entity.kingdomsatwar:{name}.name", f"entity.kingdomsatwar.{name}")
    # (nach der Vorlage von Hand: Die erzeugte vergeht noch beim Einschlag, ehe das Spiel den Treffer meldet – wie beim Feuertopf, reichskampf.py)
    arm = json.loads((BEDROCK / "bp/entities/monster_shot.json").read_text(encoding="utf-8"))
    arm["minecraft:entity"]["description"] = {"identifier": "kingdomsatwar:thrown_arm", "is_spawnable": False, "is_summonable": True,
                                              "properties": {"kingdomsatwar:look": {"type": "int", "range": [0, count - 1], "default": 0, "client_sync": True}}}
    flight = arm["minecraft:entity"]["components"]["minecraft:projectile"]
    flight["gravity"], flight["ignored_entities"] = 0.05, ["kingdomsatwar:thrown_arm", "kingdomsatwar:severed_limb", "kingdomsatwar:grave_hands", "kingdomsatwar:bile_puddle", *flight["ignored_entities"]]
    ctx.write("bp", "entities/thrown_arm.json", arm)
    ctx.text_from("entity.kingdomsatwar:thrown_arm.name", "entity.kingdomsatwar.severed_limb")
    return ids, colors


#: Kennung -> Klang bei Ruf und Schmerz, Schritt mit Lautstärke, was sie sonst noch rufen
CRIES = {"zombie": ("mob.zombie.say", "mob.zombie.hurt", ("mob.zombie.step", 0.45), {}), "husk": ("mob.husk.ambient", "mob.husk.hurt", ("mob.husk.step", 0.35), {}),
         "drowned": ("mob.drowned.say", "mob.drowned.hurt", ("mob.drowned.step", 1.0), {
             "ambient.in.water": "mob.drowned.say_water", "hurt.in.water": "mob.drowned.hurt_water", "death.in.water": "",
             "convert_to_zombie": {"sound": "mob.drowned.converted_to_zombie", "volume": 1.0, "pitch": [0.8, 1.2]}}),
         "zombie_villager_v2": ("mob.zombie_villager.say", "mob.zombie_villager.hurt", ("mob.zombie.step", 0.45), {}),
         "zombie_pigman": ("mob.zombiepig.zpig", "mob.zombiepig.zpighurt", None, {"mad": {"sound": "mob.zombiepig.zpigangry", "volume": 2.0, "pitch": [1.44, 2.16]}})}


def voices() -> dict:
    """Ihre Stimmen für sounds.json: wie bei Minecraft, nur im Tod schweigt das Spiel – der Zombie ruft, wenn er fällt (mobs/untote/body.js), und nicht noch einmal, wenn er danach fort ist."""
    return {name: {"volume": 1.0, "pitch": [0.8, 1.2], "events": {"ambient": say, "hurt": hurt, "death": "", "block.turtle_egg.attack": "mob.zombie.destroy_egg",
                                                                  **({"step": {"sound": step[0], "volume": step[1], "pitch": 1.0}} if step else {}), **more}}
            for name, (say, hurt, step, more) in CRIES.items()}


# ------------------------------------------------------------------------------------------- Bau


def clips_data(ctx, number) -> dict:
    """Für die Scripts: { Bewegung: [Nummer, Ticks, { Zeichen: Tick }] } und der Weg nach vorn beim Umwerfen – aus der erzeugten Java-Aufzählung."""
    text = (ctx.main.parent / "java/io/github/sirschrolli/kingdomsatwar/entity/creature/zombie/ZombieClip.java").read_text(encoding="utf-8")
    out, way = {}, {}
    for name, ticks, marks, steps in re.findall(r"^\s*([A-Z_0-9]+)\(([\d.]+)F, (?:true|false), [\d.]+F, Map\.of\((.*?)\), new float\[\] \{(.*?)\}\)", text, re.M):
        if name.lower() in number:
            out[name.lower()] = [number[name.lower()], math.ceil(float(ticks)), {k: [round(float(x.strip(" F"))) for x in v.split(",")] for k, v in re.findall(r'"(\w+)", new float\[\] \{([^}]*)\}', marks)}]
            if steps.strip():
                way[name.lower()] = [rnd(x.strip(" F"), 3) for x in steps.split(",")]
    return {"CLIPS": out, "WAYS": way}


def run(ctx):
    motion = Motion(ctx.source(MOVES))
    rest, number = reichsleute.stance(motion), acts(motion)
    moves = {**movements(motion, rest), **gaze(motion), **twitches()}
    ctx.write("rp", "animations/untot.animation.json", {"format_version": "1.8.0", "animations": {f"animation.kaw.untot.{k}": v for k, v in moves.items()}})
    small = {k: scaled(v) for k, v in moves.items() if any("position" in c for c in v["bones"].values())}
    ctx.write("rp", "animations/untot_klein.animation.json", {"format_version": "1.8.0", "animations": {f"animation.kaw.untot_klein.{k}": v for k, v in small.items()}})
    ctx.write("rp", "animation_controllers/untot.animation_controllers.json", {"format_version": "1.10.0", "animation_controllers": rows(number)})
    plate_pictures, renders, plates_used = plates()
    models, plain = [], {}
    for piece, geometry in armor(GROWN, rest).items():
        models.append({"description": {"identifier": f"geometry.kaw.untot_{piece}", "texture_width": 64, "texture_height": 32, **BOUNDS}, "bones": geometry["bones"]})
    torn = stumps()
    bones = skeleton(GROWN, rest)
    bones += [{"name": name, "parent": parent, "pivot": [0, 12, 0], "cubes": cubes} for name, (parent, cubes) in torn.items()]
    hand = [-6, 13, 0]
    bones.append({"name": "arm_in_hand", "parent": "rightForearm", "pivot": hand, "rotation": [-78, 0, 0], "cubes": [shift(c, (hand[0], hand[1] - 3.2 - 24, 0)) for c in end(*ENDS["arm"])]})
    models.append({"description": {"identifier": "geometry.kaw.untot_stumpf", "texture_width": 32, "texture_height": 16, **BOUNDS}, "bones": bones})
    swings = f"variable.nr == {number['armwurf']} && variable.zeit >= {rnd(motion.clips['armwurf'].hides[0][1] / 20, 2)} && variable.zeit < {rnd(motion.clips['armwurf'].hides[0][2] / 20, 2)}"
    renders["controller.render.kaw.untot.stumpf"] = {"geometry": "Geometry.stumpf", "materials": [{"*": "Material.stumpf"}], "textures": ["Texture.stumpf"], "part_visibility": [
        {"*": False}, {"stumpf_arm_r": "variable.ohne_r"}, {"stumpf_arm_l": "variable.ohne_l"}, {"stumpf_bein_r": "variable.ohne_b"}, {"stumpf_bein_l": "variable.ohne_b"}, {"stumpf_kopf": "variable.ohne_k"},
        {"arm_in_hand": swings}]}
    stump = "textures/kaw/entity/untot_stumpf"
    for name, (identifier, looks, model) in KINDS.items():
        source = json.loads((ctx.rp / f"models/entity/{name}.geo.json").read_text(encoding="utf-8"))["minecraft:geometry"]
        first = source[0]["bones"]
        plain.setdefault(model, source[0])
        names = {}
        for geometry in source:
            old = geometry["description"]["identifier"]
            new = names[old] = old.replace("geometry.kaw.", "geometry.kaw.untot_")
            build = YOUNG if old.endswith("_jung") else GROWN
            held = []
            if build is GROWN:                                              # sein ausgerissener Arm, einen Augenblick lang in der Hand
                arm = severed(geometry)["arm_l"]
                held = [{"name": "arm_in_hand", "parent": "rightForearm", "pivot": hand, "rotation": [-78, 0, 0], "cubes": [shift(c, (hand[0], hand[1] - 3.2, 0)) for c in arm]}]
            made = jointed({**geometry, "description": {**geometry["description"], "identifier": new}}, build, rest)
            models.append({**made, "bones": made["bones"] + held})
        file = f"entity/{name}.entity.json"
        client = json.loads((ctx.rp / file).read_text(encoding="utf-8"))
        look = client["minecraft:client_entity"]["description"]
        drawn = json.loads((ctx.rp / f"render_controllers/{name}.render_controllers.json").read_text(encoding="utf-8"))["render_controllers"][f"controller.render.kaw.{name}"]
        on_head = {"head"}
        for bone in first:
            if bone.get("parent") in on_head:
                on_head.add(bone["name"])
        gone = {"rightArm": "r", "rightForearm": "r", "leftArm": "l", "leftForearm": "l", **{bone: "b" for bone in ("rightShin", "rightFoot", "leftShin", "leftFoot")}, **{bone: "k" for bone in sorted(on_head)}}
        renders[f"controller.render.kaw.untot.{name}"] = {**drawn, "part_visibility": [{"*": True}, *({bone: f"!variable.ohne_{what}"} for bone, what in gone.items()), {"arm_in_hand": swings}]}
        shapes = {key: names.get(value, value) for key, value in look["geometry"].items() if key not in (*PIECES, "stumpf")}
        young = "young" in shapes
        baby = {} if young else {"baby": f"animation.kaw.{name}.baby"}
        set_of = lambda key: f"animation.kaw.untot{'_klein' if young and key in small else ''}.{key}"  # noqa: E731,B023
        extra = ([{"baby": "query.is_baby"}] if baby else []) + ([{"dreizack": "variable.ziel * variable.frei"}] if name == "drowned" else [])
        chosen = f"variable.look = {P('look')};"
        if name == "zombie_villager":
            chosen = "variable.look = query.variant < 14 ? query.variant * 3 + math.mod(query.skin_id, 3) : 42 + math.mod(query.skin_id + query.mark_variant, 9);"
        fell = "query.is_alive || !variable.faellt"                          # wer schon zu Boden ging und dort lag, ist mit seinem Tod fort: Minecraft kippte ihn sonst noch einmal um
        whole = [{f"controller.render.kaw.untot.{name}": fell}, {"controller.render.kaw.untot.stumpf": f"({fell}) && (variable.fehlt > 0 || variable.nr == {number['armwurf']})" + (" && !query.is_baby" if young else "")}]
        whole += [{controller: f"({fell}) && {test}" + (" && !query.is_baby" if young else "")} for controller, test in plates_used]
        public = {k: v for k, v in look["scripts"].get("variables", {}).items()}
        start = [line for line in look["scripts"]["initialize"] if any(line.startswith(k) for k in public)]
        description = {
            "identifier": identifier, "min_engine_version": "1.26.0", "materials": {**look["materials"], "ruestung": "entity_alphatest", "stumpf": "entity_alphatest"},
            "textures": {**{k: v for k, v in look["textures"].items() if k not in plate_pictures and k != "stumpf"}, "stumpf": stump, **plate_pictures},
            "geometry": {**shapes, "stumpf": "geometry.kaw.untot_stumpf", **{piece: f"geometry.kaw.untot_{piece}" for piece in PIECES}},
            "animations": {**{key: set_of(key) for key in moves if key != "dreizack" or name == "drowned"}, **baby, "reihe_a": "controller.animation.kaw.untot.a", "reihe_b": "controller.animation.kaw.untot.b"},
            "scripts": {"initialize": [*start, *START], "pre_animation": before(number, chosen, name == "drowned", "query.is_baby ? 0.3333 : 1" if young else None), "animate": animate(extra),
                        **{k: v for k, v in look["scripts"].items() if k in ("scale", "variables")}},
            "render_controllers": whole, "enable_attachables": True, "hide_armor": True, "spawn_egg": look["spawn_egg"]}
        ctx.rewrite("rp", file, {"format_version": "1.10.0", "minecraft:client_entity": {"description": description}})
        ctx.rewrite("bp", f"entities/{name}.json", untote_minds.entity(name, 0 if name == "zombie_villager" else looks, 2 * ROW))
    ctx.write("rp", "models/entity/untot.geo.json", {"format_version": "1.12.0", "minecraft:geometry": models})
    ctx.write("rp", "render_controllers/untot.render_controllers.json", {"format_version": "1.10.0", "render_controllers": renders})
    ids, colors = heap(ctx, plain)
    data = {"ROW": ROW, **clips_data(ctx, number), "SKINS": {KINDS[name][0]: [ids[name], n] for n, name in enumerate(KINDS)}, "BILE": colors}
    ctx.write("bp", "scripts/data/untote.js", "// Erzeugt von tools/kaw/untote.py: die Taten der Zombies ({ Name: [Nummer, Ticks, { Zeichen: [Ticks] }] }), ihr Weg dabei, und je Art: ab welcher Nummer stehen\n"
              "// ihre Bilder bei abgefallenen Gliedern, und welche Farbe hat ihre Galle.\n" + "".join(f"export const {k} = {json.dumps(v, separators=(',', ':'))};\n" for k, v in data.items()))
    kinds = sorted(json.loads(f.read_text(encoding="utf-8"))["minecraft:entity"]["description"]["identifier"] for f in (ctx.bp / "entities").glob("*.json"))
    ctx.rewrite("bp", "scripts/data/kinds.js", f"// Erzeugt: Kennungen aller Wesen, deren Verhalten im Paket steht.\nexport const KINDS = {json.dumps(kinds, separators=(',', ':'))};\n")
    ctx.report(f"{len(moves)} Bewegungen, {len(models)} Modelle, {len(renders)} Schichten")
