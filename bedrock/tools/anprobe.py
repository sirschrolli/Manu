"""Zeichnet, was man am Leib trägt: links nach der Rechnung von Java (Quader aus dem Quelltext der Java-Mod), rechts so, wie Bedrock das gebaute Paket
zeichnet (Attachable und Geometrie). Beide müssen gleich aussehen.

    anprobe.py PAKET BILD.png steel,konterit_chestplate,creator_wings@3       ganze Sätze oder einzelne Teile, von vorn und hinten (@ Zustand, siehe STATES)
    anprobe.py PAKET --pruefen                                                alles nur rechnen, größte Abweichung nennen"""
import argparse
import json
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
import haltung  # noqa: E402
import vorschau  # noqa: E402
from kaw import armor, itemrender as render  # noqa: E402
from kaw.common import Context  # noqa: E402

#: eine Haltung, an der man falsche Drehpunkte sofort sieht (Grad): Kopf gedreht, ein Arm gehoben, Schritt
POSE = {"head": (12, 24, 0), "body": (0, 0, 0), "rightArm": (-52, 0, 8), "leftArm": (18, 0, -14), "rightLeg": (22, 0, 2), "leftLeg": (-26, 0, -2)}
STAND = {"head": (0, 0, 0), "body": (0, 0, 0), "rightArm": (4, 0, 5), "leftArm": (-4, 0, -5), "rightLeg": (0, 0, 0), "leftLeg": (0, 0, 0)}
#: der Körper: Quader wie im Modell von Java (Ecke, Größe, Texturecke, gespiegelt)
HUMAN = {"head": ((-4, -8, -4), (8, 8, 8), (0, 0), False), "body": ((-4, 0, -2), (8, 12, 4), (16, 16), False), "right_arm": ((-3, -2, -2), (4, 12, 4), (40, 16), False),
         "left_arm": ((-1, -2, -2), (4, 12, 4), (40, 16), True), "right_leg": ((-2, 0, -2), (4, 12, 4), (0, 16), False), "left_leg": ((-2, 0, -2), (4, 12, 4), (0, 16), True)}
#: Zustände der Schöpfer-Ausrüstung: Ruhe, Laufen, Schleichen, Gleitflug
STATES = [{"wide": 0, "tuck": 0, "walk": 0, "life_time": 0}, {"wide": 0, "tuck": 0, "walk": .8, "life_time": 1.3, "modified_distance_moved": 2.0},
          {"wide": 0, "tuck": 1, "walk": 0, "life_time": 2.2}, {"wide": 1, "tuck": 0, "walk": 0, "life_time": 3.1}]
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
        return self.geometries.get(identifier)

    def bedrock(self, name: str, pose: dict, state=None) -> list:
        d, out = self.attachable(name), []
        bones = {bone: (np.array(angles, float), np.zeros(3), np.ones(3)) for bone, angles in pose.items()}
        if moves := d.get("animations", {}).get("worn"):
            env = dict(state or {})
            for line in d["scripts"].get("pre_animation", []):
                variable, _, value = line.rstrip(";").partition(" = ")
                if variable.removeprefix("variable.") not in env:
                    env[variable.removeprefix("variable.")] = haltung.molang(value, env)
            for bone, channels in self.animations[moves]["bones"].items():
                each = lambda v: v if isinstance(v, list) else [v] * 3  # noqa: E731
                bones[bone] = tuple(np.array([haltung.molang(v, env) for v in each(channels.get(k, rest))]) for k, rest in (("rotation", 0), ("position", 0), ("scale", 1)))
            if name == "outfit":
                return self.layers(d, bones, env)
        for key, texture in (("default", "default"), ("parts", "parts")):
            g = self.geometry(d["geometry"].get(key, ""))
            if g:
                size = g["description"]["texture_width"], g["description"]["texture_height"]
                out += self.painted(vorschau.quads(g, bones), d["textures"][texture], size)
        return out

    def layers(self, d: dict, bones: dict, env: dict) -> list:
        """Mehrere Steuerungen mit Bedingungen und Auswahl aus Reihen."""
        out = []
        for entry in d["render_controllers"]:
            (name, when), = entry.items()
            if not haltung.molang(when, env):
                continue
            c = self.controllers[name]

            def pick(text, kind):
                if text.startswith("Array."):
                    array, _, index = text.rstrip("]").partition("[")
                    text = c["arrays"][kind][array][int(haltung.molang(index, env))]
                return d["textures" if kind == "textures" else "geometry"][text.split(".")[1]]
            g = self.geometry(pick(c["geometry"], "geometries"))
            size = g["description"]["texture_width"], g["description"]["texture_height"]
            out += self.painted(vorschau.quads(g, bones), pick(c["textures"][0], "textures"), size)
        return out

    # ---- Java
    def java(self, name: str, slot: str, asset: str, pose: dict, state=None) -> list:
        d = self.attachable(name)
        if name == "outfit":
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
        own = {"werewolf_pelt": armor.pelt, "ember_scale": armor.ember}.get(asset)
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
            m = body @ (render.move(0, -1, 0) @ render.scaled(1, 1, 1.34) if armored else np.eye(4))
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
        for i in range(2):
            tilt = (.42 if i == 0 else -.42) + math.sin(t * .03 + i) * .06
            z, y, x = (tilt * .35, 0, tilt) if i == 0 else (tilt, 1.3, tilt * .35)
            m = (joint("body", pose) @ render.move(0, 10.6 + math.sin(t * .06 + i * 2.1) * .4, 0) @ java_turn((0, 0, 0), (x, y, z))
                 @ render.turn("y", math.degrees((1 if i == 0 else -1.3) * t * .045)))
            out += [f for p in armor.creator_rings()[0].parts[i].parts[0].parts for f in java_part(p, m)]
        return out

    @staticmethod
    def creator_wings(pose, state) -> list:
        """CreatorGearLayer.wing, Zeile für Zeile."""
        t, spread, tuck, walk = state.get("life_time", 0) * 20, state.get("wide", 0), state.get("tuck", 0), state.get("walk", 0)
        rest, tucked, wide = (armor.java_numbers(n) for n in ("REST", "TUCK", "SPREAD"))
        primaries, out = armor.java_numbers("PRIMARIES"), []
        lerp = lambda k, a, b: a + k * (b - a)  # noqa: E731
        parts = armor.creator_wings()[0].parts
        for sign, holder in zip((1, -1), parts):
            step = math.cos(state.get("modified_distance_moved", 0) * .6662) * walk * sign
            p = [[lerp(spread, lerp(tuck, rest[b][a], tucked[b][a]), wide[b][a]) for a in range(3)] for b in range(3)]
            breathe, wave = math.sin(t * .07) * (1 - spread), math.sin(t * .32) * spread
            p[0][1] += breathe * 1.5 - walk * 9 + wave * 14
            p[1][2] += breathe * 2 + walk * 5 + step * 3.5
            p[0][2] += walk * 4 + step * 2.5
            p[2][2] += step * 3
            p[1][1] += math.sin(t * .32 - .7) * spread * 8
            p[2][1] += math.sin(t * .32 - 1.3) * spread * 7
            fan = lerp(spread, lerp(tuck, .62, .15), 1) + breathe * .03 + abs(step) * .05
            m = joint("body", pose) @ render.move(sign * 1.6, .6, 2.3) @ render.scaled(1.3)
            for b in range(3):
                m = m @ render.move(sign * (0, 7, 6)[b], 0, 0) @ java_turn((0, 0, 0), [math.radians(v) for v in (p[b][0], sign * p[b][1], sign * p[b][2])])
                out += [f for box in holder.boxes for f in java_box(m, *box)]
                out += [f for child in holder.parts if child.name == "feather" for f in java_part(child, m)]
                if b < 2:
                    holder = next(c for c in holder.parts if c.name.startswith("kaw_"))
            for child, (x, z, _, angle) in zip((c for c in holder.parts if c.name.startswith("kaw_")), primaries, strict=True):
                n = m @ render.move(sign * x, 0, z) @ java_turn((0, 0, 0), (0, sign * math.radians(-8), math.radians(sign * angle * fan)))
                out += [f for box in child.boxes for f in java_box(n, *box)]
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


def view(faces, yaw, size, height) -> Image.Image:
    w, h = size
    a, b = math.radians(yaw), math.radians(10)

    def project(p):
        x, y, z = p[:, 0], p[:, 1] - 17, p[:, 2]
        x, z = x * math.cos(a) + z * math.sin(a), -x * math.sin(a) + z * math.cos(a)
        y, z = y * math.cos(b) + z * math.sin(b), -y * math.sin(b) + z * math.cos(b)
        return np.column_stack([w / 2 + x * h / height, h / 2 - y * h / height, -z, np.ones(len(p))])
    return haltung.paint(faces, size, project)


def main() -> None:
    p = argparse.ArgumentParser()
    p.add_argument("paket", type=Path)
    p.add_argument("bild", nargs="?")
    p.add_argument("teile", nargs="?")
    p.add_argument("--pruefen", action="store_true")
    p.add_argument("--stehen", action="store_true", help="ruhig stehend statt in der Prüfhaltung")
    p.add_argument("--hoehe", type=float, default=50, help="Bildhöhe in Bildpunkten des Modells")
    a = p.parse_args()
    fitting = Fitting(a.paket)
    if a.pruefen:
        worst, count = [], 0
        for name, gear in armor.worn_items(fitting.ctx):
            if gear["slot"] not in armor.SLOTS or not (fitting.rp / f"attachables/{name}.json").exists():
                continue
            asset = (gear.get("asset_id") or "").split(":")[-1]
            for state in STATES if name.startswith("creator_") else [{}]:
                one, two = fitting.java(name, gear["slot"], asset, POSE, state), fitting.bedrock(name, POSE, state)
                count += len(one)
                assert len(one) == len(two), f"{name}: {len(one)} Flächen in Java, {len(two)} in Bedrock"
                worst.append((*(round(x, 3) for x in haltung.far(match(one, two), two)), name) if one else (0, 0, name))
        for state in OUTFITS:
            one, two = fitting.java("outfit", "body", "", POSE, state), fitting.bedrock("outfit", POSE, state)
            count += len(one)
            assert len(one) == len(two), f"Kleider: {len(one)} Flächen in Java, {len(two)} in Bedrock"
            worst.append((*(round(x, 3) for x in haltung.far(match(one, two), two)), f"outfit {state}"))
        worst.sort(reverse=True)
        print(f"{len(worst)} Teile, {count} Flächen; größte Abweichung in Bildpunkten:", worst[0], "Ecken mit falscher Farbe:", sum(w[1] for w in worst), [w for w in worst if w[1]][:5])
        return
    pose = STAND if a.stehen else POSE
    rows = []
    for text in a.teile.split(","):
        text, _, number = text.partition("@")
        state = (OUTFITS if text == "outfit" else STATES)[int(number or 0)]
        found = [("outfit", "body", "")] if text == "outfit" else pieces(fitting, text)
        assert found, text
        base = fitting.human(pose) + [f for name, slot, _ in found if slot in armor.SLOTS for f in fitting.plain(name, slot, pose)]
        if state.get("has_armor_slot"):
            base += fitting.plain("steel_chestplate", "chest", pose)
        java = base + [f for name, slot, asset in found for f in fitting.java(name, slot, asset, pose, state)]
        bedrock = base + [f for name, _, _ in found for f in fitting.bedrock(name, pose, state)]
        size = (190, 230)
        tiles = [view(java, 30, size, a.hoehe), view(bedrock, 30, size, a.hoehe), view(java, 205, size, a.hoehe), view(bedrock, 205, size, a.hoehe)]
        row = Image.new("RGB", (sum(t.width + 4 for t in tiles), size[1] + 14), (24, 26, 34))
        x = 0
        for tile, title in zip(tiles, (f"{text}: Java", "Bedrock", "Java", "Bedrock")):
            row.paste(tile.convert("RGB"), (x, 14))
            ImageDraw.Draw(row).text((x + 3, 1), title, fill=(230, 220, 190))
            x += tile.width + 4
        rows.append(row)
    columns = 2 if len(rows) > 3 else 1
    height = rows[0].height
    sheet = Image.new("RGB", (rows[0].width * columns, height * math.ceil(len(rows) / columns)))
    for i, row in enumerate(rows):
        sheet.paste(row, (row.width * (i % columns), height * (i // columns)))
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
