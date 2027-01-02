"""Zeichnet, was man am Leib trägt, so wie Bedrock das gebaute Paket zeichnet (Attachable, Geometrie, Bewegungen, Steuerungen) – an einer Gliederpuppe mit den
Knochen und Haltungen des Bedrock-Spielers. Links daneben, was Java zeichnet (Quader aus dem Quelltext der Java-Mod).

    anprobe.py PAKET BILD.png steel,creator_wings,outfit@2                    ganze Sätze oder einzelne Teile, stehend (outfit: @ Nummer aus OUTFITS)
    anprobe.py PAKET BILD.png creator_wings+creator_rings --in stand,glide    zusammen angezogen, in mehreren Zuständen (siehe STATES; „alle“)
    anprobe.py PAKET --pruefen                                                was in beiden Spielen gleich sitzen soll, nur rechnen: größte Abweichung

Der Umhang, die Schwingen und die Räder des Schöpfers fallen in Bedrock anders als in Java (weicher, gefaltet, tiefer): Dort zeigt der Vergleich nur, dass
die Quader und Bilder stimmen."""
import argparse
import json
import math
import os
import re
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
import haltung  # noqa: E402
import vorschau  # noqa: E402
from kaw import armor, itemrender as render, wings  # noqa: E402
from kaw.common import Context  # noqa: E402

#: eine Haltung, an der man falsche Drehpunkte sofort sieht (Grad): Kopf gedreht, ein Arm gehoben, Schritt
POSE = {"head": (12, 24, 0), "body": (0, 0, 0), "rightArm": (-52, 0, 8), "leftArm": (18, 0, -14), "rightLeg": (22, 0, 2), "leftLeg": (-26, 0, -2)}
STAND = {"head": (0, 0, 0), "body": (0, 0, 0), "rightArm": (4, 0, 5), "leftArm": (-4, 0, -5), "rightLeg": (0, 0, 0), "leftLeg": (0, 0, 0)}
#: der Körper: Quader wie im Modell von Java (Ecke, Größe, Texturecke, gespiegelt)
HUMAN = {"head": ((-4, -8, -4), (8, 8, 8), (0, 0), False), "body": ((-4, 0, -2), (8, 12, 4), (16, 16), False), "right_arm": ((-3, -2, -2), (4, 12, 4), (40, 16), False),
         "left_arm": ((-1, -2, -2), (4, 12, 4), (40, 16), True), "right_leg": ((-2, 0, -2), (4, 12, 4), (0, 16), False), "left_leg": ((-2, 0, -2), (4, 12, 4), (0, 16), True)}
SAMPLES = Path(os.environ.get("BEDROCK_SAMPLES", "/home/claude/mojang/bedrock-samples")) / "resource_pack"
#: Zustand -> (Haltung des Spielers, Zustand der Steuerungen, Werte)
STATES = {"stand": ("stand", "ground", {"life_time": .4}), "walk": ("stand", "ground", {"life_time": .4, "modified_move_speed": .8, "modified_distance_moved": 4.7, "cape_flap_amount": .2}),
          "run": ("stand", "ground", {"life_time": .9, "modified_move_speed": 1.0, "modified_distance_moved": 0.0, "cape_flap_amount": .45}), "sneak": ("sneak", "sneak", {"life_time": .4, "is_sneaking": 1.0}),
          "sneakwalk": ("sneak", "sneak", {"life_time": .4, "modified_move_speed": .4, "is_sneaking": 1.0}), "hop": ("air", "hop", {"life_time": .2, "cape_flap_amount": .2}),
          "air": ("air", "air", {"life_time": .15}), "air2": ("air", "air", {"life_time": .55}), "fall": ("air", "air", {"life_time": .15, "vertical_speed": -20.0, "cape_flap_amount": .8}),
          "glide": ("glide", "glide", {"life_time": .1, "movement_direction": -.15}), "dive": ("glide", "glide", {"life_time": .1, "movement_direction": -.95, "pitch": 55}),
          "swim": ("swim", "swim", {"life_time": .3}), "ride": ("ride", "ride", {"life_time": .4, "cape_flap_amount": .1}), "sleep": ("sleep", "sleep", {"life_time": .4})}
CHEST = "is_item_name_any(slot.armor.chest)"          # sitzt im Brustplatz etwas, das die Kleider mitzeichnet?
REST = {"life_time": 0.0, "modified_move_speed": 0.0, "modified_distance_moved": 0.0, "cape_flap_amount": 0.0, "vertical_speed": 0.0, "movement_direction": 0.0, "position_delta": 0.0, "swim_amount": 1.0,
        "is_enchanted": 0.0, "has_head_gear": 0.0, CHEST: 0.0, "has_armor_slot": 0.0, "armor_damage_slot": 0.0, "item_slot": "chest", "is_first_person": 0.0, "attack_time": 0.0}
#: die Knochen des Spielers in Bedrock: Name -> (hängt an, Drehpunkt)
BONES = {"root": (None, (0, 0, 0)), "waist": ("root", (0, 12, 0)), "body": ("waist", (0, 24, 0)), "head": ("body", (0, 24, 0)), "rightArm": ("body", (-5, 22, 0)), "leftArm": ("body", (5, 22, 0)),
         "rightLeg": ("root", (-1.9, 12, 0)), "leftLeg": ("root", (1.9, 12, 0))}


def stance(kind: str, env: dict) -> dict:
    """Wie der Spieler dasteht: Knochen -> (Drehung, Versatz, Maß), nach den Bewegungen des Spiels."""
    step = math.cos(math.radians(env["modified_distance_moved"] * 38.17)) * env["modified_move_speed"] * 57.3
    turn = {"rightArm": (-step, 0, 3), "leftArm": (step, 0, -3), "rightLeg": (1.4 * step, 0, 0), "leftLeg": (-1.4 * step, 0, 0)}
    move = {}
    if kind == "sneak":
        turn |= {"root": (28, 0, 0), "head": (-28, 0, 0), "rightLeg": (1.4 * step - 28, 0, 0), "leftLeg": (-1.4 * step - 28, 0, 0)}
        move = {"root": (0, 1.25, 9), "body": (0, -2, 0), "head": (0, -1, 0)}
    elif kind == "ride":
        turn |= {"rightLeg": (-81, 18, 0), "leftLeg": (-81, -18, 0), "rightArm": (-36, 0, 0), "leftArm": (-36, 0, 0)}
    elif kind == "swim":
        turn |= {"root": (90, 0, 0), "head": (-45, 0, 0), "rightArm": (-150, 0, 20), "leftArm": (-150, 0, -20), "rightLeg": (12, 0, 0), "leftLeg": (-12, 0, 0)}
        move = {"root": (0, 5, 17)}
    elif kind == "glide":
        turn |= {"root": (90 + env.get("pitch", 0), 0, 0), "head": (-45, 0, 0), "rightArm": (8, 0, 12), "leftArm": (8, 0, -12), "rightLeg": (6, 0, 3), "leftLeg": (6, 0, -3)}
        move = {"root": (0, 14, 17)}
    elif kind == "sleep":
        turn |= {"root": (-90, 0, 0)}
        move = {"root": (0, 11, -16)}
    elif kind == "air":
        turn |= {"rightLeg": (10, 0, 2), "leftLeg": (-4, 0, -2), "rightArm": (4, 0, 10), "leftArm": (4, 0, -10)}
    return {b: (np.array(turn.get(b, (0, 0, 0)), float), np.array(move.get(b, (0, 0, 0)), float), np.ones(3)) for b in BONES}


#: Zustände der Schöpfer-Ausrüstung in Java: Ruhe, Schleichen, Gleitflug
JAVA_STATES = {"stand": {}, "walk": {"walk": .8, "modified_distance_moved": 2.0}, "sneak": {"tuck": 1}, "glide": {"wide": 1}}
#: Kleider: Kapuze, Wappenrock, Umhang, Rucksäcke, mit und ohne Brustpanzer
OUTFITS = [{"armor_damage_slot": h + 18 * (t + 18 * (b + 23 * p)), "has_armor_slot": float(a)}
           for h, t, b, p, a in ((1, 1, 1, 0, 0), (1, 13, 1, 0, 1), (0, 0, 13, 0, 0), (12, 0, 0, 1, 0), (0, 16, 0, 2, 1), (0, 0, 17, 0, 1))]
COLORS = {"head": (196, 146, 112), "body": (96, 104, 124), "right_arm": (196, 146, 112), "left_arm": (196, 146, 112), "right_leg": (70, 70, 96), "left_leg": (70, 70, 96)}


def java_box(m, u, v, at, size, grow, mirror) -> list:
    """Die sechs Flächen eines Quaders, wie ModelPart.Cube sie anlegt: (Ecken in Bildpunkten, Texturstellen)."""
    w, h, d = size
    x0, y0, z0 = np.array(at) - grow
    x1, y1, z1 = np.array(at) + size + grow
    if mirror:
        x0, x1 = x1, x0
    t0, t1, t2, t3 = (x0, y0, z0), (x1, y0, z0), (x1, y1, z0), (x0, y1, z0)
    l0, l1, l2, l3 = (x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1)
    u1, u2, u22, u3, u4 = u + d, u + d + w, u + d + w + w, u + d + w + d, u + d + w + d + w
    v1, v2 = v + d, v + d + h
    out = []
    for corners, (a, b, c, e) in (((l1, l0, t0, t1), (u1, v, u2, v1)), ((t2, t3, l3, l2), (u2, v1, u22, v)), ((t0, l0, l3, t3), (u, v1, u1, v2)),
                                  ((t1, t0, t3, t2), (u1, v1, u2, v2)), ((l1, t1, t2, l2), (u2, v1, u3, v2)), ((l0, l1, l2, l3), (u3, v1, u4, v2))):
        points = (m @ np.array([[*p, 1] for p in corners], float).T).T[:, :3]
        if np.linalg.norm(np.cross(points[1] - points[0], points[3] - points[0])) > 1e-6:          # flache Quader haben nur zwei Seiten
            out.append((points, np.array([[c, b], [a, b], [a, e], [c, e]], float)))
    return out


def java_turn(at, angles) -> np.ndarray:
    """ModelPart.translateAndRotate, in Bildpunkten: erst x, dann y, dann z (Bogenmaß)."""
    x, y, z = (math.degrees(a) for a in angles)
    return render.move(*at) @ render.turn("z", z) @ render.turn("y", y) @ render.turn("x", x)


def java_part(part, m) -> list:
    m = m @ java_turn(part.at, part.turn)
    out = [f for b in part.boxes for f in java_box(m, *b)]
    for child in part.parts:
        out += java_part(child, m)
    return out


TO_FILE = render.move(0, 24, 0) @ np.diag([1.0, -1, 1, 1])


def joint(where: str, pose: dict) -> np.ndarray:
    bone, at = armor.BODY[where]
    return TO_FILE @ java_turn(at, [math.radians(a) for a in pose[bone]])


def plain_json(file: Path) -> str:
    """Mojangs Dateien haben Kommentare und überzählige Kommas."""
    text = re.sub(r'("(?:\\.|[^"\\])*")|//[^\n]*|/\*.*?\*/', lambda m: m[1] or "", file.read_text(encoding="utf-8-sig"), flags=re.S)
    return re.sub(r",(\s*[}\]])", r"\1", text)


def worn_by(geometry: dict) -> dict:
    """Dieselbe Geometrie, ihre Knochen mit Namen des Trägers an dessen Gerippe gehängt: So überträgt das Spiel seine Haltung."""
    own = [b for b in geometry["bones"] if b["name"] not in BONES]
    base = [{**next((b for b in geometry["bones"] if b["name"] == name), {}), "name": name, "pivot": list(at), **({"parent": parent} if parent else {})} for name, (parent, at) in BONES.items()]
    for b in base:
        if b["name"] == "root":
            b.pop("parent", None)
    return {**geometry, "bones": [*base, *own]}


class Fitting:
    def __init__(self, package: Path):
        self.rp = package / "rp"
        self.armor = armor.Armor.__new__(armor.Armor)
        self.ctx = Context.__new__(Context)
        root, self.size = armor.read_geometry("ArmorPartsGeometry")
        self.armor.parts = {p.name: p for p in root.parts}
        self.sets = armor.java_table("armor/ArmorPartsLayer.java", "SETS")
        self.images = {}
        self.geometries = {g["description"]["identifier"]: g for folder in ("armor", "outfit") for f in (self.rp / f"models/entity/{folder}").glob("*.json")
                           for g in json.loads(f.read_text(encoding="utf-8"))["minecraft:geometry"]}
        self.steering = json.loads((self.rp / "animation_controllers/kaw_worn.animation_controllers.json").read_text(encoding="utf-8"))["animation_controllers"]
        self.controllers = json.loads((self.rp / "render_controllers/kaw_items.render_controllers.json").read_text(encoding="utf-8"))["render_controllers"]
        self.animations = json.loads((self.rp / "animations/kaw_worn.animation.json").read_text(encoding="utf-8"))["animations"]

    def image(self, path: str) -> tuple:
        """(Bild ohne Durchsichtigkeit, leuchtende Stellen)"""
        if path not in self.images:
            a = np.asarray(Image.open(self.rp / (path + ".png")).convert("RGBA")).copy()
            bright = (a[..., 3] > 0) & (a[..., 3] < 128)
            a[..., 3] = np.where(a[..., 3] > 0, 255, 0)
            self.images[path] = Image.fromarray(a), bright
        return self.images[path]

    def painted(self, faces: list, path: str, size) -> list:
        image, bright = self.image(path)
        k = image.width / size[0]
        out = []
        for corners, uv in faces:
            if np.linalg.norm(np.cross(corners[1] - corners[0], corners[3] - corners[0])) < 1e-6:          # auf nichts geschrumpft: nicht zu sehen
                continue
            uv = uv * k
            (x0, y0), (x1, y1) = np.floor(uv.min(0)).astype(int), np.ceil(uv.max(0)).astype(int)
            out.append((corners, uv, image, bool(bright[max(0, y0):max(y1, y0 + 1), max(0, x0):max(x1, x0 + 1)].any())))
        return out

    # ---- Bedrock
    def attachable(self, name: str) -> dict:
        return json.loads((self.rp / f"attachables/{name}.json").read_text(encoding="utf-8"))["minecraft:attachable"]["description"]

    def geometry(self, identifier: str) -> dict | None:
        if identifier == "geometry.elytra" and identifier not in self.geometries:          # die flachen Schwingen: Gestalt und Bewegung von Minecraft, nur zum Zeichnen gelesen
            old = json.loads(plain_json(SAMPLES / "models/mobs.json"))[identifier]
            self.geometries[identifier] = {"description": {"texture_width": old["texturewidth"], "texture_height": old["textureheight"]}, "bones": old["bones"]}
            self.animations |= json.loads(plain_json(SAMPLES / "animations/elytra.animation.json"))["animations"]
            self.steering |= json.loads(plain_json(SAMPLES / "animation_controllers/elytra.animation_controllers.json"))["animation_controllers"]
        return self.geometries.get(identifier)

    def moves(self, d: dict, state: str, env: dict) -> dict:
        """Alles, was die Bewegungen eines Attachables in diesem Zustand mit seinen Knochen machen, zusammengezählt wie im Spiel."""
        names, out = d.get("animations", {}), {}
        for line in d.get("scripts", {}).get("pre_animation", []):
            haltung.molang(line + " 0", env)
        todo = [(e, 1.0) for e in d.get("scripts", {}).get("animate", [])]
        while todo:
            entry, weight = todo.pop(0)
            if isinstance(entry, dict):
                (entry, when), = entry.items()
                weight *= haltung.molang(when, env)
            if not weight:
                continue
            move = names[entry]
            if move.startswith("controller."):
                states = self.steering[move]["states"]
                now = {"ground": "default", "glide": "gliding", "sneak": "sneaking", "swim": "swimming", "sleep": "sleeping"}.get(state, "default") if "default" in states else state
                todo += [(e, weight) for e in states[now if now in states else "ground"].get("animations", [])]
                continue
            for bone, channels in self.animations.get(move, {}).get("bones", {}).items():
                turn, shift, size = out.setdefault(bone, [np.zeros(3), np.zeros(3), np.ones(3)])
                each = lambda v: np.array([haltung.molang(x, env) for x in (v if isinstance(v, list) else [v] * 3)], float)  # noqa: E731
                out[bone][0] = turn + weight * each(channels.get("rotation", 0))
                out[bone][1] = shift + weight * each(channels.get("position", 0))
                out[bone][2] = size * (1 + weight * (each(channels.get("scale", 1)) - 1))
        return {b: tuple(v) for b, v in out.items()}

    def bedrock(self, name: str, pose: dict, state="ground", values=None) -> list:
        """Flächen eines Attachables. `pose`: Knochen des Spielers -> (Drehung, Versatz, Maß)."""
        d, out = self.attachable(name), []
        env = {**REST, **(values or {})}
        for key in d["geometry"].values():
            self.geometry(key)
        bones = {**pose, **self.moves(d, state, env)}
        for entry in d["render_controllers"]:
            (key, when), = entry.items() if isinstance(entry, dict) else ((entry, "1.0"),)
            if key in ("controller.render.armor", "controller.render.kaw.item"):
                shape, texture = d["geometry"]["default"], d["textures"]["default"]
            elif key not in self.controllers or not haltung.molang(when, env):
                continue
            else:
                c = self.controllers[key]

                def pick(text, kind):
                    if "?" in text and not text.startswith("Array."):
                        text = text.split(":")[-1].strip()          # die Fassung ohne Glanz
                    if text.startswith("Array."):
                        array, _, index = text.rstrip("]").partition("[")
                        text = c["arrays"][kind][array][int(haltung.molang(index, env))]
                    return d["textures" if kind == "textures" else "geometry"][text.split(".")[1]]
                shape, texture = pick(c["geometry"], "geometries"), pick(c["textures"][0], "textures")
            g = self.geometry(shape)
            if not g or texture.startswith("textures/models/"):
                continue
            size = g["description"]["texture_width"], g["description"]["texture_height"]
            out += self.painted(vorschau.quads(worn_by(g), bones), texture, size)
        return out

    # ---- Java
    def java(self, name: str, slot: str, asset: str, pose: dict, state=None) -> list:
        d = self.attachable(name)
        if name.startswith("outfit"):
            return self.outfit(pose, state)
        if name.startswith("creator_"):
            return self.painted(getattr(self, name)(pose, state or {}), d["textures"]["default"], (128, 64))
        if name == "shattered_crown":
            root, size = armor.read_geometry("ShatteredCrownGeometry")
            return self.painted(java_part(root.parts[0], joint("head", pose)), d["textures"]["default"], size)
        if slot == "head" and not asset:
            ref, _ = haltung.MODELS.pick(haltung.MODELS.definition(name), "head")[0]
            model = haltung.MODELS.model(ref)
            m = (joint("head", pose) @ render.scaled(16) @ render.move(0, -.25, 0) @ render.turn("y", 180) @ render.scaled(.625, -.625, -.625)
                 @ render.display_matrix(model["display"].get("head", {})))
            return render.quads(haltung.MODELS, model, m)
        own = armor.OWN_PARTS.get(asset)
        if own:
            parts, size = own().get(slot, {}), (64, 64)
        elif asset in self.sets:
            parts, size = self.armor.java_parts(self.sets[asset], slot), self.size
        else:
            return []
        return self.painted([f for where, part in parts.items() for f in java_part(part, joint(where, pose))], d["textures"]["parts"], size) if parts else []

    def outfit(self, pose, state) -> list:
        """GarmentLayer und BackpackLayer, Zeile für Zeile (ruhig stehend)."""
        d, out = self.attachable("outfit"), []
        armored, code = state.get("has_armor_slot", 0), int(state["armor_damage_slot"])
        hood, tabard, back, pack = code % 18, code // 18 % 18, code // 324 % 23, code // 7452
        body, head = joint("body", pose), joint("head", pose)
        flag = lambda m, size: java_box(m @ render.scaled(*size), 0, 0, (-10, 0, -.5), np.array([20, 40, 1]), np.zeros(3), False)  # noqa: E731
        color = lambda i, plain: d["textures"][f"cloth_{plain if i == 1 else i - 1}"]  # noqa: E731
        if 0 < back < 18 and not pack:
            z = (3.15 if armored else 2.1) + (.9 if tabard else 0)
            m = body @ render.move(0, -.48 if armored else 0, z) @ render.turn("x", 6)          # das Tuch ist vorn und hinten gleich, die halbe Drehung entfällt
            out += self.painted(flag(m, (.5, .5, .6)), color(back, "cloak"), (64, 64))
        if tabard:
            away = 2.45 + (.95 if armored else 0)
            out += self.painted(flag(body @ render.move(0, 0, -away), (.4, .475, .5)) + flag(body @ render.move(0, 0, away), (.4, .475, .5)), color(tabard, "tabard"), (64, 64))
        if hood:
            faces = java_box(head, 0, 0, (-4, -8, -4), np.array([8, 8, 8]), np.ones(3) * .7, False)
            faces += java_box(head @ java_turn((0, -8.2, 3.6), (-.95, 0, 0)), 32, 0, (-1.5, 0, 0), np.array([3, 2, 5]), np.zeros(3), False)
            if not armored:
                faces += java_box(body, 0, 16, (-4.5, -.4, -2.6), np.array([9, 3, 5.2]), np.ones(3) * .55, False)
            out += self.painted(faces, d["textures"][f"hood_{hood - 1}"], (64, 32))
        if pack:
            m = body @ (render.move(0, -1, 0) @ render.scaled(1, 1, 1.31) if armored else np.eye(4))          # (seit Java 1.1; davor 1,34: Da standen die Enden aus dem Kopf)
            for x in (-3.5, 1.5):
                straps = java_box(m, 0, 0, (x, 0, -3), np.array([2, 8, 1]), np.zeros(3), False) + java_box(m, 0, 9, (x, -1, -3), np.array([2, 1, 6]), np.zeros(3), False)
                out += self.painted(straps, d["textures"]["straps"], (32, 16))
            large = pack == 2
            m = (body @ render.scaled(16) @ render.move(0, .36 if large else .34, .125 + (.0625 if armored else 0) + .01) @ render.turn("z", 180) @ render.scaled(.6 if large else .66)
                 @ render.move(0, -((9 if large else 7.75) - 8) / 16, -((2 if large else 3) - 8) / 16) @ render.move(-.5, -.5, -.5) @ render.scaled(1 / 16))
            model = haltung.MODELS.model(haltung.MODELS.pick(haltung.MODELS.definition("large_backpack" if large else "backpack"), "none")[0][0])
            out += render.quads(haltung.MODELS, model, m)
        return out

    @staticmethod
    def creator_halo(pose, state) -> list:
        t = state.get("life_time", 0) * 20
        m = joint("head", pose) @ render.move(0, -11.2 + math.sin(t * .08) * .35, .9) @ render.turn("x", math.degrees(-.32)) @ render.turn("y", math.degrees(t * .02))
        return [f for p in armor.creator_halo()[0].parts[0].parts[0].parts for f in java_part(p, m)]

    @staticmethod
    def creator_rings(pose, state) -> list:
        t, out = state.get("life_time", 0) * 20, []
        wheel = armor.Part()
        armor.ring(wheel, 24, 9.5, lambda k, r: [(r, (72 if k % 3 == 0 else 64 if k % 3 == 1 else 80, 4, -1.25, -.75, -.75, 2.5, 1.5, 1.5))])
        for i in range(2):
            tilt = (.42 if i == 0 else -.42) + math.sin(t * .03 + i) * .06
            z, y, x = (tilt * .35, 0, tilt) if i == 0 else (tilt, 1.3, tilt * .35)
            m = (joint("body", pose) @ render.move(0, 10.6 + math.sin(t * .06 + i * 2.1) * .4, 0) @ java_turn((0, 0, 0), (x, y, z))
                 @ render.turn("y", math.degrees((1 if i == 0 else -1.3) * t * .045)))
            out += [f for p in wheel.parts for f in java_part(p, m)]
        return out

    @staticmethod
    def creator_wings(pose, state) -> list:
        """CreatorGearLayer.wing, Zeile für Zeile. `still`: ohne Atmen und Wellen."""
        t, spread, tuck, walk, live = state.get("life_time", 0) * 20, state.get("wide", 0), state.get("tuck", 0), state.get("walk", 0), 0 if state.get("still") else 1
        rest, tucked, wide = (armor.java_numbers(n) for n in ("REST", "TUCK", "SPREAD"))
        primaries, out = armor.java_numbers("PRIMARIES"), []
        lerp = lambda k, a, b: a + k * (b - a)  # noqa: E731
        arms, fixed, kinds = (armor.java_numbers(n) for n in ("ARMS", "FIXED", "KINDS"))

        def feather(kind):
            w, h, u, v = kinds[int(kind)]
            return [(u, v, np.array([-w / 2, 0, 0]), np.array([w, h, 0]), np.zeros(3), sign < 0)]
        for sign in (1, -1):
            step = math.cos(state.get("modified_distance_moved", 0) * .6662) * walk * sign
            p = [[lerp(spread, lerp(tuck, rest[b][a], tucked[b][a]), wide[b][a]) for a in range(3)] for b in range(3)]
            breathe, wave = math.sin(t * .07) * (1 - spread) * live, math.sin(t * .32) * spread * live
            p[0][1] += breathe * 1.5 - walk * 9 + wave * 14
            p[1][2] += breathe * 2 + walk * 5 + step * 3.5
            p[0][2] += walk * 4 + step * 2.5
            p[2][2] += step * 3
            p[1][1] += math.sin(t * .32 - .7) * spread * 8 * live
            p[2][1] += math.sin(t * .32 - 1.3) * spread * 7 * live
            fan = lerp(spread, lerp(tuck, .62, .15), 1) + breathe * .03 + abs(step) * .05
            m = joint("body", pose) @ render.move(sign * 1.6, .6, 2.3) @ render.scaled(1.3)
            for b in range(3):
                m = m @ render.move(sign * (0, 7, 6)[b], 0, 0) @ java_turn((0, 0, 0), [math.radians(v) for v in (p[b][0], sign * p[b][1], sign * p[b][2])])
                length, height, depth, u, v, y, z = arms[b]
                out += java_box(m, u, v, np.array([0 if sign > 0 else -length, y, z]), np.array([length, height, depth]), np.ones(3) * (-.15 if b == 2 else -.32), sign < 0)
                for bone, x, fy, fz, kind, rz, ry, rx in fixed:
                    if int(bone) == b:
                        n = m @ java_turn((sign * x, fy, fz), [math.radians(a) for a in (rx, sign * ry, sign * rz)])
                        out += [f for box in feather(kind) for f in java_box(n, *box)]
            for x, z, kind, angle in primaries:
                n = m @ java_turn((sign * x, 0, z), (0, sign * math.radians(-8), math.radians(sign * angle * fan)))
                out += [f for box in feather(kind) for f in java_box(n, *box)]
        return out

    def plain(self, name: str, slot: str, pose: dict) -> list:
        """Die flache Grundrüstung (in Bedrock die Geometrie des Spiels; hier auf beiden Seiten nach Java gezeichnet)."""
        d = self.attachable(name)
        if not d["geometry"]["default"].startswith("geometry.humanoid.armor"):
            return []
        out = []
        for where in armor.SLOTS[slot][2]:
            at, size, uv, mirror = HUMAN[where]
            grow = np.ones(3) * (.5 if slot == "legs" else 1.0)
            out += java_box(joint(where, pose), *uv, at, np.array(size), grow, mirror)
            if where == "head":
                out += java_box(joint(where, pose), 32, 0, at, np.array(size), grow + .5, mirror)
        return self.painted(out, d["textures"]["default"], (64, 32))

    def flat(self, name: str, slot: str, pose: dict) -> list:
        """Dasselbe an der Gliederpuppe, für alle Haltungen von Bedrock."""
        d = self.attachable(name)
        if slot not in armor.SLOTS or not d["geometry"]["default"].startswith("geometry.humanoid.armor"):
            return []
        out = []
        for where in armor.SLOTS[slot][2]:
            bone, at = armor.BODY[where]
            low, size, (u, v), mirror = HUMAN[where]
            low = np.array([at[0] + low[0], 24 - at[1] - low[1] - size[1], at[2] + low[2]], float)
            cubes = [{"origin": list(low), "size": list(size), "uv": [u, v], "inflate": .5 if slot == "legs" else 1.0, "mirror": mirror}]
            if where == "head":
                cubes.append({**cubes[0], "uv": [32, 0], "inflate": 1.5})
            out += vorschau.quads(worn_by({"bones": [{"name": bone, "cubes": cubes}]}), pose)
        return self.painted(out, d["textures"]["default"], (64, 32))

    def human(self, pose: dict) -> list:
        out = []
        for where, (at, size, _, mirror) in HUMAN.items():
            image = Image.new("RGBA", (1, 1), (*COLORS[where], 255))
            out += [(c, np.zeros((4, 2)), image, False) for c, _ in java_box(joint(where, pose), 0, 0, at, np.array(size), np.zeros(3), mirror)]
        return out


def pieces(fitting: Fitting, text: str) -> list:
    """(Name, Platz, Satz) – ein Satz oder ein einzelnes Teil."""
    found = []
    for name, gear in armor.worn_items(fitting.ctx):
        asset = (gear.get("asset_id") or "").split(":")[-1]
        if text in (name, asset) and (fitting.rp / f"attachables/{name}.json").exists():
            found.append((name, gear["slot"], asset))
    return found


def doll(pose: dict) -> list:
    """Die Gliederpuppe: Haut, Hemd, Hose als glatte Quader in der Haltung des Bedrock-Spielers."""
    cubes = {"head": ((-4, 24, -4), (8, 8, 8)), "body": ((-4, 12, -2), (8, 12, 4)), "rightArm": ((-8, 12, -2), (4, 12, 4)), "leftArm": ((4, 12, -2), (4, 12, 4)),
             "rightLeg": ((-3.9, 0, -2), (4, 12, 4)), "leftLeg": ((-.1, 0, -2), (4, 12, 4))}
    out = []
    for name, (at, size) in cubes.items():
        color = COLORS[re.sub("([A-Z])", lambda m: "_" + m[1].lower(), name)]
        g = worn_by({"bones": [{"name": name, "cubes": [{"origin": list(at), "size": list(size), "uv": [0, 0]}]}]})
        out += [(c, np.zeros((4, 2)), Image.new("RGBA", (1, 1), (*color, 255)), False) for c, _ in vorschau.quads(g, pose)]
    return out


#: Ansichten: Drehung der Kamera um den Spieler (Grad), 0 = von vorn
VIEWS = (("hinten", 180), ("Seite", 90), ("schräg", 215), ("vorn", 0))


def view(faces, yaw, size, height, pitch=8) -> Image.Image:
    """Wie das Spiel in F5: Sichtfeld 60 Grad, `height` Bildpunkte des Modells hoch."""
    w, h = size
    a, b = math.radians(yaw), math.radians(pitch)
    f = h / 2 / math.tan(math.radians(30))
    far = height * f / h

    def project(p):
        x, y, z = p[:, 0], p[:, 1] - 17, p[:, 2]
        x, z = x * math.cos(a) + z * math.sin(a), -x * math.sin(a) + z * math.cos(a)
        y, z = y * math.cos(b) + z * math.sin(b), -y * math.sin(b) + z * math.cos(b)
        if (far + z < 1).any():
            return None
        return np.column_stack([w / 2 + x * f / (far + z), h / 2 - y * f / (far + z), 1 / (far + z), 1 / (far + z)])
    return haltung.paint(faces, size, project)


def check(fitting: Fitting) -> None:
    """Rechnet nach, dass alles, was in beiden Spielen gleich sitzen soll, es auch tut."""
    worst, count = [], 0
    body = {b: (np.array(a, float), np.zeros(3), np.ones(3)) for b, a in POSE.items()}

    loose = lambda bone: armor.CHAIN.fullmatch(bone.removeprefix("kaw_")) or armor.CAPE.fullmatch(bone.removeprefix("kaw_"))  # noqa: E731
    moves = fitting.moves
    stiff = fitting.moves = lambda *a: {b: v for b, v in moves(*a).items() if not loose(b)}          # Schweife, Büsche und Umhänge: in Java starr, hier wehen sie

    def compare(name, one, two):
        nonlocal count
        if not one:          # nur die flache Schicht oder die Gestalt der Elytren, beides vom Spiel selbst
            return
        count += len(one)
        assert len(one) == len(two), f"{name}: {len(one)} Flächen in Java, {len(two)} in Bedrock"
        worst.append((*(round(x, 3) for x in haltung.far(match(one, two), two)), name))
    for name, gear in armor.worn_items(fitting.ctx):
        if gear["slot"] not in armor.SLOTS or not (fitting.rp / f"attachables/{name}.json").exists() or name == "creator_rings":
            continue
        asset, still = (gear.get("asset_id") or "").split(":")[-1], {}
        if name == "creator_wings":          # ganz offen und ohne Schlag
            fitting.moves = lambda *_: {b: (np.array(c.get("rotation", (0, 0, 0)), float), np.array(c.get("position", (0, 0, 0)), float), np.ones(3))
                                                             for b, c in wings.motion(wings.poses(armor.wing_tables())["glide"], wings.REST).items()}
            still = {"wide": 1, "still": 1}
        compare(name, fitting.java(name, gear["slot"], asset, POSE, still), [f for f in fitting.bedrock(name, body) if f[2].width > 1])
        if name == "creator_wings":
            fitting.moves = stiff
    for state in OUTFITS:
        code = int(state["armor_damage_slot"])
        plain = {**state, "armor_damage_slot": code % 18 + 7452 * (code // 7452)}          # ohne Tücher: Die fallen in Bedrock in Bahnen
        compare(f"Kleider {state}", fitting.java("outfit", "body", "", POSE, plain), fitting.bedrock("outfit", body, "ground", plain))
    fitting.moves = moves
    wardrobe(fitting)
    packs(fitting)
    flight(fitting)
    worst.sort(reverse=True)
    print(f"{len(worst)} Teile, {count} Flächen; größte Abweichung in Bildpunkten:", worst[0], "Ecken mit falscher Farbe:", sum(w[1] for w in worst), [w for w in worst if w[1]][:5])


def wardrobe(fitting: Fitting) -> None:
    """Kleider über einem Brustpanzer zeichnet der Brustpanzer: genau das, was das Kleider-Teil allein zeichnete, und dieses schweigt dann."""
    pieces_ = [f.relative_to(fitting.rp / "attachables").as_posix()[:-5] for f in sorted((fitting.rp / "attachables").rglob("*.json"))
               if not f.stem.startswith("outfit") and "variable.tabard" in f.read_text(encoding="utf-8")]
    named = " ".join(fitting.attachable("outfit")["scripts"]["pre_animation"])
    count, far = 0, 0.0
    for name in pieces_:
        d = fitting.attachable(name)
        item = next(iter(d.get("item", {})), d["identifier"])
        assert f"'{item}'" in named, f"{item} zeichnet Kleider, das Kleider-Teil weiß nichts davon"
        cloaked = any("controller.render.kaw.outfit_cloak" in e for e in d["render_controllers"] if isinstance(e, dict))
        for state in ("stand", "run", "sneak", "ride", "glide"):
            kind, steer, values = STATES[state]
            pose = stance(kind, {**REST, **values})
            for look in OUTFITS:
                env = {**values, **look, "has_armor_slot": 1.0}
                if not cloaked:
                    code = int(look["armor_damage_slot"])
                    env["armor_damage_slot"] = code - 324 * (code // 324 % 23)          # ohne Umhang
                plate = float("query.has_armor_slot" in " ".join(d["scripts"]["pre_animation"]))          # (Schwingen sind kein Panzer: Darunter liegt alles am Leib an)
                alone, worn_, bare = (fitting.bedrock("outfit", pose, steer, {**env, "has_armor_slot": plate}), fitting.bedrock(name, pose, steer, env),
                                      fitting.bedrock(name, pose, steer, {**env, "armor_damage_slot": 0.0}))
                assert not fitting.bedrock("outfit", pose, steer, {**env, CHEST: 1.0}), f"{name}: doppelt gezeichnet"
                extra = worn_[len(bare):]
                assert len(extra) == len(alone), f"{name} {state}: {len(extra)} statt {len(alone)} Flächen"
                if "animation.elytra.default" not in d["animations"].values():          # (Minecrafts Elytra macht alles an sich um ein Fünfzehntel größer)
                    far = max([far, *(float(np.abs(a[0] - b[0]).max()) for a, b in zip(extra, alone))])
                count += len(extra)
    print(f"{len(pieces_)} Brustpanzer zeichnen die Kleider mit, {count} Flächen; größter Unterschied zum Kleider-Teil {far:.6f}, nie doppelt")


def packs(fitting: Fitting) -> None:
    """Ein Rucksack auf dem Rücken: Seine Riemen enden im Kopf, unter angelegten Schwingen sieht man ihn von hinten nicht, und kein Umhang sticht hindurch.
    Gezählt wird, was sich am Bild ändert, wenn man den Rucksack umfärbt."""
    known, straps, bags = fitting.attachable, "textures/kaw/outfit/straps", [fitting.image(f"textures/kaw/item/{k}_3d")[0] for k in armor.PACKS]
    fitting.images["grau"] = (Image.new("RGBA", (64, 32), (150, 150, 160, 255)), np.zeros((32, 64), bool))

    def attachable(name: str) -> dict:          # (Minecrafts eigene Bilder liegen hier nicht: Seine Elytra ist einfach grau)
        d = known(name)
        return {**d, "textures": {k: "grau" if v.startswith("textures/models/") else v for k, v in d["textures"].items()}}

    def worn_with(name: str, state: str, pack: int) -> list:
        kind, steer, values = STATES[state]
        env = {**values, "armor_damage_slot": 7452.0 * pack, "has_armor_slot": 1.0, CHEST: 1.0}
        pose = stance(kind, {**REST, **env})
        return doll(pose) + fitting.bedrock(name, pose, steer, env)

    def seen(name: str, state: str, pack: int) -> int:
        faces, bag, shots = worn_with(name, state, pack), bags[pack - 1], []
        for color in ((255, 0, 255, 255), (0, 255, 0, 255)):
            dye = Image.new("RGBA", bag.size, color)
            shots.append(np.asarray(view([(at, uv, dye if image is bag else image, glow) for at, uv, image, glow in faces], 180, (120, 120), 48).convert("RGB")).astype(int))
        return int((np.abs(shots[0] - shots[1]).max(2) > 60).sum())

    fitting.attachable, wrong, out = attachable, [], 0.0
    names = [f.relative_to(fitting.rp / "attachables").as_posix()[:-5] for f in sorted((fitting.rp / "attachables").rglob("*.json"))
             if not f.stem.startswith("outfit") and "variable.tabard" in f.read_text(encoding="utf-8")]          # (die Kleider-Teile schweigen, wenn im Brustplatz etwas sitzt)
    for name in names:
        strap = fitting.image(straps)[0]
        corners = np.concatenate([f[0] for f in worn_with(name, "stand", 2) if f[2] is strap])
        reach = float(np.abs(corners[corners[:, 1] > 24.02][:, 2]).max(initial=0))          # über dem Hals ist der Kopf: vier Bildpunkte nach vorn und nach hinten
        out = max(out, reach)
        wrong += [f"{name}: Riemen {reach:.2f} weit, der Kopf nur 4"] if reach > 3.97 else []
    for name in (*armor.WINGS, "minecraft/elytra"):
        for state in ("stand", "sneak"):
            found = [seen(name, state, pack) for pack in (1, 2)]
            wrong += [f"{name} {state}: Rucksack scheint durch {found}"] if max(found) > (40 if "/" in name else 10) else []          # (im Nacken bleibt zwischen den Flügeln ein Spalt)
    least = 1.0
    for state in ("run", "ride", "fall"):
        free = seen("steel_chestplate", state, 2)
        for name in armor.CAPED:
            part = seen(name, state, 2) / free
            least = min(least, part)
            wrong += [f"{name} {state}: Umhang verdeckt {1 - part:.0%} des Rucksacks"] if part < .9 else []
    fitting.attachable = known
    print(f"Rucksack: Riemen reichen im Kopf höchstens {out:.2f} von 4 Bildpunkten weit, über einem Umhang sind mindestens {least:.0%} zu sehen. Falsch:", wrong or "nichts")


def flight(fitting: Fitting) -> None:
    """Im Flug steht die Elytra für unsere Schwingen (items/outfit.js: 17 + Nummer): Sie muss genauso aussehen wie das Paar, das man angelegt hat."""
    far = 0.0
    for number, name in enumerate(armor.WINGS):
        for state in ("hop", "air", "fall", "glide", "dive"):
            kind, steer, values = STATES[state]
            env = {**values, "has_armor_slot": 1.0}
            own, flown = (fitting.bedrock(n, stance(kind, {**REST, **env}), steer, {**env, "armor_damage_slot": code}) for n, code in ((name, 0.0), ("minecraft/elytra", 324.0 * (18 + number))))
            assert len(own) == len(flown) and all(a[2] is b[2] for a, b in zip(own, flown)), f"{name}: sieht im Flug anders aus"
            far = max([far, *(float(np.abs(a[0] - b[0]).max()) for a, b in zip(own, flown))])
    print(f"{len(armor.WINGS)} Paar Schwingen im Flug wie am Rücken, größter Unterschied {far:.6f}")


def main() -> None:
    p = argparse.ArgumentParser()
    p.add_argument("paket", type=Path)
    p.add_argument("bild", nargs="?")
    p.add_argument("teile", nargs="?")
    p.add_argument("--pruefen", action="store_true")
    p.add_argument("--in", dest="states", default="stand", help="Zustände, mit Komma")
    p.add_argument("--ohne-java", action="store_true")
    p.add_argument("--hoehe", type=float, default=50, help="Bildhöhe in Bildpunkten des Modells")
    p.add_argument("--groesse", type=int, default=230, help="Höhe eines Bildes")
    a = p.parse_args()
    fitting = Fitting(a.paket)
    if a.pruefen:
        return check(fitting)
    size = (int(a.groesse * .95), a.groesse)
    rows = []
    for text in a.teile.split(","):
        for state in list(STATES) if a.states == "alle" else a.states.split(","):
            kind, steer, values = STATES[state]
            env, java, extra = {**REST, **values}, [], {}
            pose, old = stance(kind, env), {b: tuple(v[0]) for b, v in stance("stand", env).items() if b in STAND}
            faces, before = doll(pose), fitting.human(old)
            for name in text.split("+"):
                name, _, number = name.partition("@")
                clothes, _, crest = name.partition("_")
                if clothes == "outfit":                    # @ Nummer aus OUTFITS oder „=“ und die Zahl selbst; „outfit_80“: mit diesem Wappen (crests.looks)
                    extra |= {"armor_damage_slot": float(number[1:])} if number.startswith("=") else OUTFITS[int(number or 0)]
                    extra |= {f"equipped_item_any_tag(w{bit})": float(bool(int(crest or 0) & bit)) for bit in armor.BITS}
                found = [(name, "body", "")] if clothes == "outfit" else pieces(fitting, name)
                assert found, name
                java += found
            if any(slot == "chest" for _, slot, _ in java):
                extra |= {"has_armor_slot": 1.0, CHEST: 1.0}
            if any(slot == "head" for _, slot, _ in java):          # unter einem Helm keine Kapuze
                extra["has_head_gear"] = 1.0
            for name, slot, asset in java:
                faces += fitting.flat(name, slot, pose) + fitting.bedrock(name, pose, steer, {**values, **extra})
                before += (fitting.plain(name, slot, old) if slot in armor.SLOTS else []) + fitting.java(name, slot, asset, old, {**values, **JAVA_STATES.get(state, {}), **extra})
            if extra.get("has_armor_slot") and not any(slot == "chest" for _, slot, _ in java):
                faces, before = faces + fitting.flat("steel_chestplate", "chest", pose), before + fitting.plain("steel_chestplate", "chest", old)
            tiles = [] if a.ohne_java else [("Java " + label, view(before, yaw, size, a.hoehe)) for label, yaw in VIEWS[:1] + VIEWS[3:]] if state in JAVA_STATES else [("", None)] * 2
            tiles += [(f"{text} {state} {label}", view(faces, yaw, size, a.hoehe)) for label, yaw in VIEWS]
            row = Image.new("RGB", (sum(size[0] + 4 for _ in tiles), size[1] + 14), (24, 26, 34))
            for i, (title, tile) in enumerate(tiles):
                if tile:
                    row.paste(tile.convert("RGB"), (i * (size[0] + 4), 14))
                    ImageDraw.Draw(row).text((i * (size[0] + 4) + 3, 1), title[-32:], fill=(230, 220, 190))
            rows.append(row)
    columns = 2 if len(rows) > 5 and a.ohne_java else 1
    sheet = Image.new("RGB", (rows[0].width * columns, rows[0].height * math.ceil(len(rows) / columns)))
    for i, row in enumerate(rows):
        sheet.paste(row, (row.width * (i % columns), row.height * (i // columns)))
    sheet.save(a.bild)
    print(a.bild, sheet.size)


def match(one: list, two: list) -> list:
    """Bringt die Flächen von Java in die Reihenfolge von Bedrock (nächste Mitte, gleiche Ausdehnung, gleiches Bildfeld)."""
    marks = lambda f: np.concatenate([f[0].mean(0), np.ptp(f[0], 0), f[1].mean(0) / 50])  # noqa: E731
    middles = np.array([marks(f) for f in one])
    left, out = np.ones(len(one), bool), []
    for f in two:
        distance = np.where(left, np.abs(middles - marks(f)).sum(1), 1e9)
        i = int(distance.argmin())
        left[i] = False
        out.append(one[i])
    return out


if __name__ == "__main__":
    main()
