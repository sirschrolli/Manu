"""Was man am Leib trägt: Rüstungen samt ihren 3D-Teilen, Schwingen, Kronen, Kleider und Rucksäcke als Attachables.

In Java liegen die 3D-Teile als eigene Schichten über der flachen Rüstung; ihre Quader stehen im Quelltext: die meisten in einer erzeugten Klasse
(ArmorPartsGeometry, wird hier gelesen), einige von Hand geschrieben (hier nachgebaut). In Bedrock hängen sie an Knochen mit denselben Namen wie
beim Träger (head, body, rightArm …), das Spiel überträgt dessen Haltung.

Maße: Java misst y nach unten und legt jedes Teil an den Drehpunkt seines Körperteils; in der Datei zeigt y nach oben, der Boden ist 0. x, z und alle
Winkel bleiben (siehe rig.py)."""
import math
import re

import numpy as np

from . import attach
from .common import MOD, ROOT
from .entity_looks import CUTOUT, GLOWING, Pictures
from .itemrender import display_matrix, move, scaled, turn

CLIENT = ROOT / "src/main/java/io/github/sirschrolli/kingdomsatwar/client"
FORMAT = "1.26.50"
SPARKLE = "textures/misc/enchanted_actor_glint"
#: Körperteil in Java -> (Knochen, Drehpunkt in Java)
BODY = {"head": ("head", (0, 0, 0)), "body": ("body", (0, 0, 0)), "left_arm": ("leftArm", (5, 2, 0)), "right_arm": ("rightArm", (-5, 2, 0)),
        "left_leg": ("leftLeg", (1.9, 12, 0)), "right_leg": ("rightLeg", (-1.9, 12, 0))}
#: Platz -> (Name der Grundrüstung, Schalter der Hautschicht darunter, Körperteile)
SLOTS = {"head": ("helmet", "helmet", ("head",)), "chest": ("chestplate", "chest", ("body", "left_arm", "right_arm")),
         "legs": ("leggings", "leg", ("body", "left_leg", "right_leg")), "feet": ("boots", "boot", ("left_leg", "right_leg"))}
#: die Rüstungen von Minecraft in Bedrock: Satz -> (Kennungen, Bilder, Material). Kupfer fehlt: Wie das Spiel es anzieht, steht nirgends beschrieben
VANILLA = {"leather": ("leather", "leather", "armor_leather"), "chainmail": ("chainmail", "chain", "armor"), "iron": ("iron", "iron", "armor"),
           "gold": ("golden", "gold", "armor"), "diamond": ("diamond", "diamond", "armor"), "netherite": ("netherite", "netherite", "armor"),
           "turtle": ("turtle", "turtle", "armor")}
D = math.pi / 180


# ------------------------------------------------------------------------------------------------ Teile, wie Java sie beschreibt
class Part:
    """Ein Teil: Quader um seinen Drehpunkt, darunter weitere Teile (Bildpunkte und Bogenmaß, y nach unten)."""

    def __init__(self, name="", at=(0, 0, 0), turn=(0, 0, 0)):
        self.name, self.at, self.turn = name, np.array(at, float), np.array(turn, float)
        self.boxes, self.parts = [], []

    def box(self, u, v, x, y, z, w, h, d, grow=0.0, mirror=False):
        self.boxes.append((u, v, np.array([x, y, z], float), np.array([w, h, d], float), np.ones(3) * np.array(grow, float), mirror))
        return self

    def add(self, name, at=(0, 0, 0), turn=(0, 0, 0)):
        self.parts.append(Part(name, at, turn))
        return self.parts[-1]

    @property
    def empty(self) -> bool:
        return not self.boxes and all(p.empty for p in self.parts)

    def all_boxes(self):
        yield from self.boxes
        for p in self.parts:
            yield from p.all_boxes()


NUMBER = r"-?\d+\.?\d*"
STEP = re.compile(rf"\.texOffs\((\d+), (\d+)\)|\.mirror\((false)?\)|\.addBox\(((?:{NUMBER}F?(?:, )?)+)(?:new CubeDeformation\(([^)]*)\))?\)")
CHILD = re.compile(r"(?:PartDefinition (\w+) = )?(\w+)\.addOrReplaceChild\(\"(\w+)\", CubeListBuilder\.create\(\)(.*?),\s*PartPose\.(ZERO|offset|offsetAndRotation)(?:\(([^)]*)\))?\);", re.S)


def numbers(text: str) -> list:
    return [float(x) for x in re.findall(NUMBER, text or "")]


def read_geometry(name: str) -> tuple:
    """Eine erzeugte Klasse mit createMesh(): (oberstes Teil, Bildgröße)."""
    text = (CLIENT / f"model/geom/{name}.java").read_text(encoding="utf-8")
    known = {"root": Part("root")}
    for variable, parent, label, chain, kind, pose in CHILD.findall(text):
        values = numbers(pose) + [0.0] * 6
        part = known[parent].add(label, values[:3], values[3:6])
        u, v, mirror = 0, 0, False
        for step in STEP.finditer(chain):
            if step[1]:
                u, v = int(step[1]), int(step[2])
            elif step[4]:
                grow = numbers(step[5]) or [0.0]
                part.box(u, v, *numbers(step[4]), grow if len(grow) == 3 else grow[0], mirror)
            else:
                mirror = step[3] is None
        assert len(part.boxes) == chain.count(".addBox("), label
        if variable:
            known[variable] = part
    assert sum(1 for _ in known["root"].all_boxes()) == text.count(".addBox("), name
    size = [int(re.search(rf"TEXTURE_{side} = (\d+)", text)[1]) for side in ("WIDTH", "HEIGHT")]
    return known["root"], size


def java_table(file: str, variable: str) -> dict:
    """Eine Zuordnung aus dem Quelltext: Map.of("a", "b", …) oder Map.entry("a", "b")."""
    text = (CLIENT / file).read_text(encoding="utf-8")
    body = re.search(rf"\b{variable} = (.*?);", text, re.S)[1]
    words = re.findall(r'"(\w+)"', body)
    return dict(zip(words[::2], words[1::2], strict=True))


# ------------------------------------------------------------------------------------------------ Ausrüstung des Schöpfers (Java: CreatorGearLayer)
def java_numbers(variable: str) -> list:
    """Eine Zahlentafel aus CreatorGearLayer: float[][] NAME = {{…}, …}."""
    text = (CLIENT / "creator/CreatorGearLayer.java").read_text(encoding="utf-8")
    body = re.search(rf"\b{variable} = \{{(.*?)\}};", text, re.S)[1]
    return [numbers(row) for row in re.findall(r"\{([^{}]*)\}", body)]


WING_SCALE = 1.3
GLIDE, SNEAK, STROLL, PACE = "variable.wide", "variable.tuck", "variable.walk", "variable.step"
#: Zustand der Schwingen, jedes Bild neu: Ausbreiten im Gleitflug, Falten beim Schleichen, Laufen, Atmen, Auffächern der Handschwingen
WING_STATE = [
    "variable.spread = math.clamp(variable.spread + (query.is_gliding ? 2.5 : -2.5) * query.delta_time, 0.0, 1.0);",
    "variable.wide = variable.spread * variable.spread * (3.0 - 2.0 * variable.spread);",
    "variable.tuck = math.clamp(variable.tuck + (query.is_sneaking && !query.is_gliding ? 5.0 : -5.0) * query.delta_time, 0.0, 1.0);",
    "variable.walk = math.min(1.0, query.modified_move_speed) * (1.0 - variable.wide) * (1.0 - variable.tuck);",
    "variable.step = math.cos(query.modified_distance_moved * 38.17) * variable.walk;",
    "variable.breathe = math.sin(query.life_time * 80.21) * (1.0 - variable.wide);",
    "variable.fan = math.lerp(math.lerp(0.62, 0.15, variable.tuck), 1.0, variable.wide) + variable.breathe * 0.03 + math.abs(variable.step) * 0.05;"]


def creator_wings() -> tuple:
    """Zwei Flügel aus einzelnen Federn: (Teil am Leib, Bewegungen). Alle Maße im Quelltext, hier nur zusammengesetzt."""
    kinds, fixed, primaries, arms = (java_numbers(n) for n in ("KINDS", "FIXED", "PRIMARIES", "ARMS"))
    rest, tuck, spread = (java_numbers(n) for n in ("REST", "TUCK", "SPREAD"))
    root, moves = Part("body"), {}
    for side, s in (("l", 1), ("r", -1)):
        def feather(part, kind):
            w, h, u, v = kinds[int(kind)]
            part.box(u, v, -w / 2, 0, 0, w, h, 0, mirror=s < 0)

        at, holder = np.array([s * 1.6, .6, 2.3]) / WING_SCALE, root
        for b, (length, height, depth, u, v, y, z) in enumerate(arms):
            holder = holder.add(f"kaw_wing_{side}{b}", at)
            holder.box(u, v, 0 if s > 0 else -length, y, z, length, height, depth, -.15 if b == 2 else -.32, s < 0)
            for bone, x, fy, fz, kind, rz, ry, rx in fixed:
                if int(bone) == b:
                    feather(holder.add("feather", (s * x, fy, fz), (rx * D, s * ry * D, s * rz * D)), kind)
            at = (s * length, 0, 0)

            def lay(axis, extra=""):
                a, t, g = rest[b][axis], tuck[b][axis], spread[b][axis]
                calm = f"math.lerp({a:g}, {t:g}, {SNEAK})" if a != t else f"{a:g}"
                value = f"math.lerp({calm}, {g:g}, {GLIDE}){extra}"
                return f"-1.0 * ({value})" if s < 0 and axis else value

            step = PACE if s > 0 else f"(-1.0 * {PACE})"
            wave = lambda late, reach: f" + math.sin(query.life_time * 366.7 - {late:g}) * {GLIDE} * {reach:g}"  # noqa: E731
            extra = [("", f" + variable.breathe * 1.5 - {STROLL} * 9.0{wave(0, 14)}", f" + {STROLL} * 4.0 + {step} * 2.5"),
                     ("", wave(40.1, 8), f" + variable.breathe * 2.0 + {STROLL} * 5.0 + {step} * 3.5"), ("", wave(74.5, 7), f" + {step} * 3.0")][b]
            moves[holder.name] = {"rotation": [lay(axis, extra[axis]) for axis in range(3)]}
        for i, (x, z, kind, angle) in enumerate(primaries):
            part = holder.add(f"kaw_wing_{side}p{i}", (s * x, 0, z))
            feather(part, kind)
            moves[part.name] = {"rotation": [0, -8 * s, f"{angle * s:g} * variable.fan"]}
    return root, moves


def ring(part: Part, count: int, radius: float, box) -> None:
    """Glieder im Kreis."""
    for k in range(count):
        a = k * 2 * math.pi / count
        for r, values in box(k, radius):
            part.add("segment", (math.cos(a) * r, 0, math.sin(a) * r), (0, -(a + math.pi / 2), 0)).box(*values)


def creator_halo() -> tuple:
    """Der Lichtring über dem Kopf: schwebt sacht und dreht sich langsam."""
    root = Part("head")
    spin = root.add("kaw_halo", (0, -11.2, .9), (-.32, 0, 0)).add("kaw_halo_spin")
    ring(spin, 16, 4.6, lambda k, r: [(r, (64, 0, -1, -.5, -.5, 2, 1, 1)), (r - 1.05, (78, 0, -.75, -.25, -.25, 1.5, .5, .5))]
         + ([(r, (72, 0, -.5, -1.15, -.5, 1, 1, 1))] if k % 4 == 0 else []))
    return root, {"kaw_halo": {"position": [0, "math.sin(query.life_time * 91.67) * -0.35", 0]}, "kaw_halo_spin": {"rotation": [0, "query.life_time * 22.92", 0]}}


def creator_rings() -> tuple:
    """Zwei Räder um die Hüften, schräg zueinander und gegenläufig."""
    root, moves = Part("body"), {}
    for i, label in enumerate(("kaw_ring_a", "kaw_ring_b")):
        spin = root.add(label, (0, 10.6, 0)).add(label + "_spin")
        ring(spin, 24, 9.5, lambda k, r: [(r, (72 if k % 3 == 0 else 64 if k % 3 == 1 else 80, 4, -1.25, -.75, -.75, 2.5, 1.5, 1.5))])
        lean, late = ("24.06", 0) if i == 0 else ("-24.06", 57.3)
        tilt = f"({lean} + math.sin(query.life_time * 34.38 + {late:g}) * 3.44)"
        moves[label] = {"position": [0, f"math.sin(query.life_time * 68.75 + {i * 120.32:g}) * -0.4", 0],
                        "rotation": [tilt, 0, f"{tilt} * 0.35"] if i == 0 else [f"{tilt} * 0.35", 74.48, tilt]}
        moves[label + "_spin"] = {"rotation": [0, f"query.life_time * {51.57 if i == 0 else -67.04}", 0]}
    return root, moves


# ------------------------------------------------------------------------------------------------ nach Bedrock
def cube(box, pivot, scale=1.0, turn=None) -> dict:
    """Ein Quader in den Achsen der Datei, sein Teil liegt bei `pivot` (Java). Wo Größe und Wuchs glatt sind, genügt die Ecke der Abwicklung, sonst steht
    jede Seite einzeln da."""
    u, v, at, size, grow, mirror = box
    at, real, grow = at * scale, size * scale, grow * scale
    lo = np.array([pivot[0] + at[0], 24 - pivot[1] - at[1] - real[1], pivot[2] + at[2]])
    w, h, d = size
    if scale == 1 and grow.max() - grow.min() < 1e-6 and all(x == round(x) for x in size) and min(size) > 0:
        out = {"origin": attach.vec(lo), "size": attach.vec(size), "uv": [int(u), int(v)]}
        if abs(grow[0]) > 1e-6:
            out["inflate"] = attach.number(grow[0])
        if mirror:
            out["mirror"] = True
    else:
        faces = {"north": (u + d, v + d, w, h), "south": (u + d + w + d, v + d, w, h), "east": (u, v + d, d, h), "west": (u + d + w, v + d, d, h),
                 "up": (u + d, v, w, d), "down": (u + d + w, v + d, w, -d)}
        if mirror:
            faces = {k: (a + e, b, -e, f) for k, (a, b, e, f) in faces.items()}
            faces["east"], faces["west"] = faces["west"], faces["east"]
        out = {"origin": attach.vec(lo - grow), "size": attach.vec(real + 2 * grow),
               "uv": {k: {"uv": attach.vec([a, b]), "uv_size": attach.vec([e, f])} for k, (a, b, e, f) in faces.items() if abs(e) > 1e-6 and abs(f) > 1e-6}}
    if turn is not None:
        out |= {"pivot": attach.vec([pivot[0], 24 - pivot[1], pivot[2]]), "rotation": attach.vec(turn / D, 2)}
    return out


def bones(part: Part, parent: str, base, prefix: str, scale=1.0) -> list:
    """Ein Teil samt Kindern als Knochen. Einen eigenen Knochen bekommt nur, was sich bewegt (Name mit kaw_) oder gedreht ist und Kinder hat; alles
    andere geht in seinem Elternteil auf."""
    out = []

    def place(p, parent, base, holder):
        pivot = base + p.at * scale
        turned = np.abs(p.turn).max() > 1e-6
        moves = p.name.startswith("kaw_")
        if holder is None or moves or turned and any(not c.empty for c in p.parts):
            holder = {"name": p.name if moves else f"{prefix}{len(out)}", "parent": parent, "pivot": attach.vec([pivot[0], 24 - pivot[1], pivot[2]])}
            if turned:
                holder["rotation"] = attach.vec(p.turn / D, 2)
                turned = False
            holder["cubes"] = []
            out.append(holder)
        holder["cubes"] += [cube(b, pivot, scale, p.turn if turned else None) for b in p.boxes]
        for child in p.parts:
            place(child, holder["name"], pivot, holder)

    place(part, parent, np.array(base, float), None)
    for b in out:
        if not b["cubes"]:
            del b["cubes"]
    return out


def skeleton(used) -> list:
    """Die Knochen des Trägers, an denen etwas hängt – mit denselben Namen, Drehpunkten und Eltern wie bei ihm."""
    out = [{"name": "waist", "pivot": [0, 12, 0]}, {"name": "body", "parent": "waist", "pivot": [0, 24, 0]}]
    for name, at in BODY.values():
        if name in used and name != "body":
            out.append({"name": name, "parent": "body", "pivot": attach.vec([at[0], 24 - at[1], at[2]])})
    return out


def worn(identifier: str, parts: dict, size, reach=4, scale=1.0) -> dict:
    """Eine getragene Geometrie aus {Körperteil: Teil}."""
    used = {BODY[k][0] for k in parts}
    found = skeleton(used)
    for i, (where, part) in enumerate(parts.items()):
        name, at = BODY[where]
        found += bones(part, name, at, f"kaw_{'abcdef'[i]}", scale)
    return attach.geometry(identifier, found, size, reach)


# ------------------------------------------------------------------------------------------------ von Hand geschriebene Teile (Java: MonsterArmorLayer)
def pelt() -> dict:
    head = Part("head")
    head.box(0, 0, -2, -9.2, -9, 4, 3, 4, .15).box(16, 0, -1, -9.55, -9.5, 2, 1, 1).box(24, 0, -4.5, -9.6, -5.6, 9, 1, 1, .1)
    head.box(28, 8, -1.6, -6.4, -8.7, 1, 2, 1, -.15).box(34, 8, .6, -6.4, -8.7, 1, 2, 1, -.15).box(40, 8, -3.5, -7.4, -5.08, .8, .5, 0).box(40, 10, 2.7, -7.4, -5.08, .8, .5, 0)
    for x, outward, u in ((-2.9, -.22, 0), (2.9, .22, 14)):
        ear = head.add("ear", (x, -8.9, -1.6), (.12, 0, outward)).box(u, 8, -1.5, -2, -.5, 3, 2, 1, .1)
        ear.add("tip", (0, -1.9, 0)).box(u + 8, 8, -1, -1, -.5, 2, 1, 1, -.05)
    body = Part("body").box(0, 12, -5, -.9, -3, 10, 3, 6, .6)
    mantle = body.add("mantle", (0, .3, 3.1), (.1, 0, 0)).box(0, 32, -5, 0, 0, 10, 5, 1, .15)
    mantle.add("hem", (0, 4.8, .15), (.08, 0, 0)).box(0, 40, -4.5, 0, 0, 9, 6, 1, .1)
    arms = {side: Part(side).box(0, 22, x, -3.9, -3, 6, 2, 6, .3).box(24, 22, x, -2.1, -3, 6, 2, 6, .62) for side, x in (("left_arm", -2), ("right_arm", -4))}
    tail = Part("tail")
    root = tail.add("tail", (0, 10.4, 3), (.55, 0, 0)).box(48, 0, -1, 0, -1, 2, 3, 2, .4)
    root.add("mid", (0, 3, 0), (.2, 0, 0)).box(48, 6, -1, 0, -1, 2, 3, 2, .7).add("tip", (0, 3.3, 0), (.15, 0, 0)).box(48, 12, -1, 0, -1, 2, 2, 2, .45)
    cuffs = {side: Part(side).box(24, 32, -3, 5.6, -3, 6, 2, 6, .35) for side in ("left_leg", "right_leg")}
    return {"head": {"head": head}, "chest": {"body": body, **arms}, "legs": {"body": tail}, "feet": cuffs}


def ember() -> dict:
    head = Part("head").box(32, 0, -4.5, -8.1, -5.6, 9, 1, 1, .05)
    for x, outward in ((-3.2, -.5), (3.2, .5)):
        horn = head.add("horn", (x, -8.4, -1.4), (-.3, 0, outward)).box(0, 0, -1, -3, -1, 2, 3, 2, .2)
        horn = horn.add("second", (0, -2.9, 0), (-.45, 0, -outward * .25)).box(8, 0, -1, -3, -1, 2, 3, 2, -.15)
        horn = horn.add("third", (0, -2.7, 0), (-.55, 0, -outward * .3)).box(16, 0, -.5, -2, -.5, 1, 2, 1, .15)
        horn.add("tip", (0, -1.9, 0), (-.55, 0, 0)).box(20, 0, -.5, -2, -.5, 1, 2, 1, -.12)
    for i in range(4):
        head.add("fin", (0, -8.7, -3.4 + i * 2.3), (-.45, 0, 0)).box(24, 0, -.5, -2, -1, 1, 2, 2, .25 - i * .12)
    body = Part("body")
    for i in range(4):
        grow = .25 - i * .12
        spike = body.add("spike", (0, 1.2 + i * 3.1, 2.4), (.75, 0, 0)).box(0, 8, -1, -1, 0, 2, 2, 3, grow)
        spike.add("tip", (0, 0, 2.7), (.3, 0, 0)).box(10, 8, -.5, -.5, 0, 1, 1, 2, grow * .5)
    arms = {}
    for side, x, s in (("left_arm", -2.5, 1), ("right_arm", -4.5, -1)):
        arms[side] = Part(side).box(0, 16, x, -3.7, -3.5, 7, 2, 7, .1)
        for i in range(2):
            arms[side].add("spike", (2.4 * s, -3.5, -1.3 + i * 2.6), (0, 0, .5 * s)).box(28, 16, -.5, -3, -.5, 1, 3, 1, .1 - i * .1)
    return {"head": {"head": head}, "chest": {"body": body, **arms}}


# ------------------------------------------------------------------------------------------------ Attachables
class Armor:
    def __init__(self, ctx, equipment):
        self.ctx, self.equipment, self.pictures = ctx, equipment, Pictures(ctx)
        self.controllers, self.animations, self.sheets, self.done = equipment.controllers, equipment.holds.animations, {}, []
        root, self.size = read_geometry("ArmorPartsGeometry")
        self.parts = {p.name: p for p in root.parts}
        self.sets = java_table("armor/ArmorPartsLayer.java", "SETS")
        self.controllers["controller.render.kaw.armor_parts"] = {
            "geometry": "Geometry.parts", "materials": [{"*": "variable.is_enchanted ? Material.parts_enchanted : Material.parts"}],
            "textures": ["variable.is_enchanted ? Texture.parts_plain : Texture.parts", "Texture.enchanted"]}

    # ---- Bilder der 3D-Teile, das Leuchten hineingebacken
    def sheet(self, folder: str, name: str) -> tuple:
        """(Bild mit Leuchten, Bild ohne, Feld der leuchtenden Stellen)"""
        if name not in self.sheets:
            base, glow = (f"{MOD}:textures/entity/{folder}/{name}{end}.png" for end in ("", "_glow"))
            light = np.asarray(self.pictures.load(glow), float)
            self.sheets[name] = (self.pictures.glowing(name, base, glow), self.pictures.plain(name + "_plain", base), light[..., 3] * light[..., :3].max(-1) > 25 * 255)
        return self.sheets[name]

    def add_parts(self, d: dict, label: str, parts: dict, size, sheet: tuple, reach=4) -> None:
        """Die zweite Schicht: 3D-Teile mit eigenem Bild."""
        lit, plain, light = sheet
        scale = light.shape[1] / size[0]
        glows = any(light[int(v * scale):math.ceil((v + s[1] + s[2]) * scale), int(u * scale):math.ceil((u + 2 * (s[0] + s[2])) * scale)].any()
                    for p in parts.values() for u, v, _, s, _, _ in p.all_boxes())
        d["materials"] |= {"parts": GLOWING if glows else CUTOUT, "parts_enchanted": "entity_alphatest_glint"}
        d["textures"] |= {"parts": lit if glows else plain, "parts_plain": plain}
        d["geometry"]["parts"] = f"geometry.kaw.armor.{label}"
        file = f"models/entity/armor/{label}.geo.json"
        if not (self.ctx.rp / file).exists():
            self.ctx.write("rp", file, {"format_version": "1.16.0", "minecraft:geometry": [worn(d["geometry"]["parts"], parts, size, reach)]})
        d["render_controllers"].append("controller.render.kaw.armor_parts")

    # ---- Grundrüstung
    def base(self, identifier: str, slot: str, picture: str, material="armor") -> dict:
        piece, layer, _ = SLOTS[slot]
        return {"identifier": identifier, "materials": {"default": material, "enchanted": material + "_enchanted"}, "textures": {"default": picture, "enchanted": SPARKLE},
                "geometry": {"default": f"geometry.humanoid.armor.{piece}"}, "animations": {"offset": f"animation.armor.{piece}.offset"},
                "scripts": {"parent_setup": f"variable.{layer}_layer_visible = 0.0;", "animate": [{"offset": "query.owner_identifier == 'minecraft:player'"}]},
                "render_controllers": ["controller.render.armor"]}

    def write(self, name: str, d: dict) -> None:
        self.ctx.write("rp", f"attachables/{name}.json", {"format_version": FORMAT, "minecraft:attachable": {"description": d}})
        self.done.append(name)

    def java_parts(self, group: str, slot: str) -> dict:
        found = {bone: self.parts[f"{group}_{slot}_{bone}"] for bone in SLOTS[slot][2]}
        return {k: p for k, p in found.items() if not p.empty}

    def picture(self, layer: str, name: str) -> str:
        return self.ctx.copy_texture(f"entity/equipment/{layer}/{name}", f"armor/{name}" + ("_legs" if layer.endswith("leggings") else ""))

    def suit(self, name: str, slot: str, asset: str) -> None:
        """Ein Teil einer gewöhnlichen Rüstung der Mod."""
        d = self.base(f"{MOD}:{name}", slot, self.picture("humanoid_leggings" if slot == "legs" else "humanoid", asset))
        own = {"werewolf_pelt": pelt, "ember_scale": ember}.get(asset)
        if own:
            if parts := own().get(slot):
                self.add_parts(d, f"{asset}_{slot}", parts, (64, 64), self.sheet("equipment_parts", asset))
        elif group := self.sets.get(asset):
            if parts := self.java_parts(group, slot):
                self.add_parts(d, f"{group}_{slot}", parts, self.size, self.sheet("armor_parts", "armor_parts"))
        if slot == "head" and asset.endswith("crown"):          # unter einer Krone bleibt das Haar zu sehen
            d["scripts"]["parent_setup"] = "variable.helmet_layer_visible = 1.0;"
        self.write(name, d)


    # ---- was eine eigene Gestalt hat
    def single(self, name: str, geometry: dict, size, textures: dict, material: str, moves=None, setup=None, state=None) -> None:
        """Ein Teil, das nur aus seiner eigenen Geometrie besteht."""
        d = {"identifier": f"{MOD}:{name}", "materials": {"default": material, "enchanted": "entity_alphatest_glint"}, "textures": {**textures, "enchanted": SPARKLE},
             "geometry": {"default": geometry["description"]["identifier"]}, "scripts": {}, "render_controllers": ["controller.render.kaw.item"]}
        self.ctx.write("rp", f"models/entity/armor/{name}.geo.json", {"format_version": "1.16.0", "minecraft:geometry": [geometry]})
        if setup:
            d["scripts"]["parent_setup"] = setup
        if moves:
            self.animations[f"animation.kaw.worn.{name}"] = {"loop": True, "bones": moves}
            d["animations"] = {"worn": f"animation.kaw.worn.{name}"}
            d["scripts"]["animate"] = ["worn"]
        if state:
            d["scripts"] |= {"initialize": ["variable.spread = 0.0;", "variable.tuck = 0.0;"], "pre_animation": state}
        self.write(name, d)

    def creator(self) -> None:
        lit, plain, _ = self.sheet("equipment_parts", "creator_gear")
        pictures, size = {"default": lit, "plain": plain}, (128, 64)
        hair = "variable.helmet_layer_visible = 1.0;"
        for name, (part, moves), where, scale, material, setup in (("creator_halo", creator_halo(), "head", 1.0, GLOWING, hair), ("creator_rings", creator_rings(), "body", 1.0, GLOWING, None),
                                                                   ("creator_wings", creator_wings(), "body", WING_SCALE, GLOWING + "_one_sided", None)):
            geometry = worn(f"geometry.kaw.armor.{name}", {where: part}, size, 7 if scale > 1 else 4, scale)
            self.single(name, geometry, size, pictures, material, moves, setup, WING_STATE if scale > 1 else None)

    def crown(self, name="shattered_crown") -> None:
        """Die Krone des Zerbrochenen Königs: Reif und schwebende Splitter statt einer flachen Schicht."""
        root, size = read_geometry("ShatteredCrownGeometry")
        d = self.base(f"{MOD}:{name}", "head", self.picture("humanoid", name))
        d["geometry"]["default"] = f"geometry.kaw.armor.{name}"
        d["scripts"]["parent_setup"] = "variable.helmet_layer_visible = 1.0;"
        self.ctx.write("rp", f"models/entity/armor/{name}.geo.json",
                       {"format_version": "1.16.0", "minecraft:geometry": [worn(d["geometry"]["default"], {"head": root.parts[0]}, size)]})
        self.write(name, d)

    def hat(self, name: str) -> None:
        """Ein Gegenstand auf dem Kopf (Java: CustomHeadLayer und die Lage „head“ des Modells)."""
        _, model, colors = self.equipment.variant(name, context="head")
        sheet = attach.Sheet(self.equipment.models, model, colors)
        path = f"textures/kaw/item3d/{name}"
        (self.ctx.rp / path).parent.mkdir(parents=True, exist_ok=True)
        sheet.image(sheet.glows).save(self.ctx.rp / (path + ".png"), optimize=True)
        geometry = attach.geometry(f"geometry.kaw.armor.{name}", [*skeleton({"head"}), {"name": "kaw_hat", "parent": "head", "pivot": [0, 24, 0], "cubes": attach.cubes(model, sheet)}],
                                   (sheet.width, sheet.height), 4)
        moves = {"kaw_hat": {k: attach.vec(v) for k, v in attach.as_bone(on_head(model)).items()}}
        self.single(name, geometry, None, {"default": path, "plain": path}, GLOWING if sheet.glows else CUTOUT, moves, "variable.helmet_layer_visible = 1.0;")

    def wings(self, name: str) -> None:
        """Schwingen wie Elytren: Gestalt und Bewegung vom Spiel, das Bild von uns."""
        d = {"identifier": f"{MOD}:{name}", "materials": {"default": "elytra", "enchanted": "elytra_glint"},
             "textures": {"default": self.picture("wings", name), "enchanted": SPARKLE}, "geometry": {"default": "geometry.elytra"},
             "animations": {"default_controller": "controller.animation.elytra.default", **{k: f"animation.elytra.{k}" for k in ("default", "gliding", "sneaking", "sleeping", "swimming")}},
             "scripts": {"animate": ["default_controller"]}, "render_controllers": ["controller.render.armor"]}
        self.write(name, d)


    def vanilla(self) -> None:
        """Auch die Rüstungen von Minecraft bekommen am Spieler ihre 3D-Teile: dieselbe Fassung wie im Spiel (nur beim Namen genannt), darüber unsere
        Schicht. Wesen und Rüstungsständer behalten die flache."""
        for group, (item, picture, material) in VANILLA.items():
            for slot, (piece, _, _) in SLOTS.items():
                if group == "turtle" and slot != "head":
                    continue
                identifier = f"minecraft:{item}_{piece}"
                d = self.base(identifier + ".player", slot, f"textures/models/armor/{picture}_{2 if slot == 'legs' else 1}", material)
                d["item"] = {identifier: "query.owner_identifier == 'minecraft:player'"}
                d["geometry"]["default"] = f"geometry.player.armor.{piece}"
                d["scripts"]["animate"] = ["offset"]
                if parts := self.java_parts(group, slot):
                    self.add_parts(d, f"{group}_{slot}", parts, self.size, self.sheet("armor_parts", "armor_parts"))
                    self.write(f"minecraft/{item}_{piece}", d)


def on_head(model: dict) -> np.ndarray:
    """Gegenstandswürfel (Datei) -> am ruhenden Kopf (Datei)."""
    java = move(0, -.25, 0) @ turn("y", 180) @ scaled(.625, -.625, -.625) @ display_matrix(model["display"].get("head", {}))
    return attach.FROM_ENTITY @ java @ attach.TO_JAVA


def run(ctx, equipment) -> None:
    armor = Armor(ctx, equipment)
    for name, gear in worn_items(ctx):
        slot, asset = gear["slot"], (gear.get("asset_id") or "").split(":")[-1]
        if name == "shattered_crown":
            armor.crown()
        elif slot in SLOTS and ctx.source(f"assets/{MOD}/textures/entity/equipment/humanoid/{asset}.png"):
            armor.suit(name, slot, asset)
        elif slot == "chest" and asset == name:
            armor.wings(name)
        elif slot == "head" and not asset:
            armor.hat(name)
    armor.creator()
    armor.vanilla()
    ctx.report(f"{len(armor.done)} Teile zum Anziehen")


def worn_items(ctx):
    from .items import mine
    for name in mine(ctx):
        if gear := ctx.items[f"{MOD}:{name}"]["components"].get("minecraft:equippable"):
            yield name, gear
