"""Wesen ohne Gliedermodell: Geschosse und Lichter, die die Java-Mod aus freien Flächen, Gegenständen oder Blöcken zeichnet.

Flächen, die in Java immer zur Kamera schauen (alle Ecken in der Ebene z = 0), werden ein flacher Quader an einem Knochen, der sich mitdreht.
Alles andere wird Fläche für Fläche ein eigener dünner Quader. Mehrere Schichten (Schein, Kern) bekommen je eine eigene Zeichensteuerung."""
import math

import numpy as np
from PIL import Image

from . import rig
from .entity_looks import CUTOUT, GLASSY, LOOK, any_of, euler

#: Bilder, die es nur in Minecraft gibt: dort heißen sie so (benutzt wird nur ihr Name, das Bild bleibt im Spiel)
VANILLA_TEXTURES = {"block/cobblestone": "textures/blocks/cobblestone", "block/end_stone": "textures/blocks/end_stone", "block/stone": "textures/blocks/stone",
                    "block/magma": "textures/blocks/magma", "block/mossy_cobblestone": "textures/blocks/cobblestone_mossy", "block/packed_ice": "textures/blocks/ice_packed",
                    "block/netherrack": "textures/blocks/netherrack", "block/purpur_block": "textures/blocks/purpur_block", "block/obsidian": "textures/blocks/obsidian",
                    "block/end_stone_bricks": "textures/blocks/end_bricks"}

#: Was sich im Flug dreht (die Aufzeichnung hält nur den ersten Augenblick fest): Grad je Sekunde um x, y, z; `slow` so viel, solange es nur schwebt (gehalten wird),
#: `only`: nur diese Schichten. Flache Bilder drehen sich in ihrer Ebene, während sie zur Kamera schauen.
SPINS = {"phase_boulder": {"turn": (-196, -280, 0), "slow": 0.286}, "troll_boulder": {"turn": (-260, -156, 0), "slow": 0}, "lava_bomb": {"turn": (-220, -132, 0)},
         "pixel_cube": {"turn": (-108, -180, 0)}, "ink_bolt": {"turn": (0, 0, 480)}, "magic_missile": {"turn": (0, 0, 180)}, "soul_wisp": {"turn": (0, 0, 220), "only": ("s0",)}}


def corners(node):
    """Die Flächen eines Knotens als [(Bild, Farbe, 4×5-Feld x y z u v)] in Blöcken, Lage eingerechnet."""
    if node["k"] == "mesh":
        v = node.get("v", [])
        out = []
        for i in range(0, len(v) - 3, 4):
            quad = v[i:i + 4]
            out.append((node.get("tex"), quad[0][5], np.array([c[:5] for c in quad], float)))
        return out
    if node["k"] in ("item", "block"):
        m = np.array(node["at"], float).reshape(4, 3).T
        out = []
        for q in node.get("quads", []):
            v = np.array(q["v"], float)
            v[:, :3] = (m[:, :3] @ v[:, :3].T).T + m[:, 3]
            if node["k"] == "item":
                # Geworfene Gegenstände schauen immer zur Kamera: Vorderseite genügt
                z = np.array(q["v"], float)[:, 2]
                if z.max() - z.min() > 1e-4 or z.max() < 0.5:
                    continue
                v[:, 2] = 0
            space, _, path = q["tex"].partition(":")
            out.append((f"{space}:textures/{path}.png", q.get("tint", "ffffffff"), v))
        return out
    return []


def turned(corner):
    """Aus der Aufzeichnung (Weltachsen, Blick nach Süden) in die Maße einer Bedrock-Geometrie: Dort ist vorn −z und die linke Seite des
    Wesens +x – gegenüber der Welt also gespiegelt. 16 Punkte je Block."""
    p = np.asarray(corner, float) * 16
    return np.array([p[0], p[1], -p[2]])


def flat_quad(points, uv, size):
    """Eine beliebige rechteckige Fläche als dünner Quader: Er liegt in der Ebene z = 0 und wird um seine Mitte gedreht."""
    p = np.array([turned(c) for c in points])
    # Ecke mit u klein und v klein ist links oben; Rechts und Unten folgen aus dem Bild
    u, v = uv[:, 0], uv[:, 1]
    lo_u, hi_u, lo_v, hi_v = u.min(), u.max(), v.min(), v.max()
    corner = lambda a, b: p[int(np.argmin(np.abs(u - a) + np.abs(v - b)))]
    tl, tr, bl = corner(lo_u, lo_v), corner(hi_u, lo_v), corner(lo_u, hi_v)
    right, down = tr - tl, bl - tl
    w, h = np.linalg.norm(right), np.linalg.norm(down)
    if w < 1e-3 or h < 1e-3:
        return None
    middle = p.mean(0)
    ex, ey = right / w, -down / h
    # Die Nordseite des Quaders zeigt das Bild richtig herum, wenn x nach rechts läuft
    ez = np.cross(ex, ey)
    turn = np.stack([ex, ey, ez], 1)
    cube = {"origin": rig.vec(middle[0] - w / 2, middle[1] - h / 2, middle[2]), "size": rig.vec(w, h, 0),
            "uv": {side: {"uv": rig.vec(lo_u * size[0], lo_v * size[1]), "uv_size": rig.vec((hi_u - lo_u) * size[0], (hi_v - lo_v) * size[1])} for side in ("north",)}}
    if np.abs(turn - np.eye(3)).max() > 1e-3:
        cube["pivot"], cube["rotation"] = rig.vec(*middle), rig.vec(*euler(turn))
    return cube


class MeshLook:
    """Dasselbe Gesicht nach außen wie entity_looks.Look (look_keys, poses, gestures, build, write)."""

    def __init__(self, ctx, pictures, name, identifier):
        self.ctx, self.pictures, self.name, self.identifier = ctx, pictures, name, identifier
        self.shot = ctx.drawings[name]
        self.look_keys, self.poses, self.gestures, self.warnings = [], {}, {}, []
        self.geometries, self.textures, self.materials, self.controllers, self.files = {}, {}, {}, [], {}
        self.spins = False

    def looks(self):
        found, order = {}, []
        for entry in self.shot["looks"].get("list", []):
            draw = entry["draw"]
            key = "/".join(str(v).lower() for k, v in entry.items() if k != "draw")
            if not self.shot["drawings"][draw]:
                continue
            if draw not in found:
                found[draw] = [key]
                order.append(draw)
            else:
                found[draw].append(key)
        base = self.shot["looks"]["base"]
        return [(found[d], d) for d in order] or [(["basis"], base)]

    def texture(self, identifier, tint, additive, label):
        """Gibt den Pfad des Bilds und seine Größe zurück; Bilder von Minecraft nur dem Namen nach."""
        space, _, path = identifier.partition(":")
        if space != "kingdomsatwar":
            plain = path.removeprefix("textures/").removesuffix(".png")
            known = VANILLA_TEXTURES.get(plain)
            if known is None:
                self.warnings.append(f"Bild von Minecraft ohne Entsprechung: {plain}")
                known = "textures/blocks/stone"
            return known, (16, 16)
        image = self.pictures.load(identifier)
        if image is None:
            return None, (16, 16)
        # Bewegte Bilder (Streifen) zeigen hier ihr erstes Bild
        if image.height > image.width and image.height % image.width == 0 and self.ctx.source(f"assets/{space}/{path}.mcmeta"):
            image = image.crop((0, 0, image.width, image.width))
        key = (identifier, tint, additive)
        if key not in self.pictures.done:
            picture = self.pictures.tint(image, tint)
            if additive:
                a = np.asarray(picture, float)
                light = a[..., :3] * (a[..., 3:] / 255)
                top = light.max(-1, keepdims=True)
                rgb = np.where(top > 0, light / np.maximum(top, 1) * 255, 0)
                picture = Image.fromarray(np.concatenate([rgb, np.minimum(top * 1.6, 255)], -1).round().astype(np.uint8), "RGBA")
            self.pictures.done[key] = self.pictures.put(f"{self.name}{label}", picture)
        return self.pictures.done[key], image.size

    def build(self):
        looks = self.looks()
        self.look_keys = [keys for keys, _ in looks]
        layers = {}      # (Bild, Farbe, Art) -> { Gestalt: Flächen }
        for number, (_, draw) in enumerate(looks):
            for node in self.shot["drawings"][draw]:
                kind = node.get("type", "")
                for tex, tint, quad in corners(node):
                    if tex:
                        layers.setdefault((tex, tint, kind, bool(node.get("blend"))), {}).setdefault(number, []).append(quad)
        if not layers:
            return False
        for n, ((tex, tint, kind, blend), per_look) in enumerate(layers.items()):
            label = "" if n == 0 else f"_s{n}"
            additive = kind in ("energy_swirl", "eyes", "kingdomsatwar_glow")
            path, size = self.texture(tex, tint, additive, label)
            if path is None:
                continue
            forms = {}
            for number, quads in per_look.items():
                forms.setdefault(repr([np.round(q, 3).tolist() for q in quads]), (quads, []))[1].append(number)
            for f, (quads, numbers) in enumerate(forms.values()):
                key = f"s{n}" + (f"f{f}" if f else "")
                self.geometry(key, label + (f"_{f}" if f else ""), quads, size)
                self.textures[key] = path
                self.materials[key] = GLASSY if blend or additive or self.half_clear(tex) else CUTOUT
                controller = {"geometry": f"Geometry.{key}", "materials": [{"*": f"Material.{key}"}], "textures": [f"Texture.{key}"]}
                if additive or "emissive" in kind or tex.startswith("kingdomsatwar:textures/entity"):
                    controller["ignore_lighting"] = True
                condition = None if len(numbers) == len(looks) else any_of(LOOK, numbers, len(looks))
                self.controllers.append((f".{key}", controller, condition))
        return bool(self.controllers)

    def half_clear(self, identifier):
        return identifier.startswith("kingdomsatwar:") and self.pictures.glassy(identifier)

    def geometry(self, key, suffix, quads, size):
        identifier = f"geometry.kaw.{self.name}{suffix}"
        flat = all(np.abs(q[:, 2]).max() < 1e-4 for q in quads)
        middle = np.mean([q[:, :3].mean(0) for q in quads], 0)
        bones = [{"name": "root", "pivot": [0, 0, 0]}, {"name": "kamera" if flat else "koerper", "parent": "root", "pivot": rig.vec(*turned(middle)), "cubes": []}]
        for q in quads:
            cube = flat_quad(q[:, :3], q[:, 3:5], size)
            if cube is None:
                continue
            if flat:
                # (die Kamera steht in der Aufzeichnung vorn: das Bild ist von beiden Seiten gleich)
                cube.pop("pivot", None), cube.pop("rotation", None)
                cube["uv"]["south"] = cube["uv"]["north"]
            else:
                cube["uv"]["south"] = {"uv": rig.vec(cube["uv"]["north"]["uv"][0] + cube["uv"]["north"]["uv_size"][0], cube["uv"]["north"]["uv"][1]),
                                       "uv_size": rig.vec(-cube["uv"]["north"]["uv_size"][0], cube["uv"]["north"]["uv_size"][1])}
            bones[1]["cubes"].append(cube)
        spin = SPINS.get(self.name)
        if spin and key in spin.get("only", (key,)):
            bones.append({"name": "drall", "parent": bones[1]["name"], "pivot": bones[1]["pivot"], "cubes": bones[1].pop("cubes")})
        points = np.concatenate([q[:, :3] for q in quads])
        reach = float(max(1.0, np.abs(points).max() * 2))
        self.geometries[key] = identifier
        self.files.setdefault(identifier, {"description": {"identifier": identifier, "texture_width": size[0], "texture_height": size[1], "visible_bounds_width": math.ceil(reach),
                                                          "visible_bounds_height": math.ceil(reach), "visible_bounds_offset": [0, 0.5, 0]}, "bones": bones})

    def write(self):
        ctx, name = self.ctx, self.name
        ctx.write("rp", f"models/entity/{name}.geo.json", {"format_version": "1.12.0", "minecraft:geometry": list(self.files.values())})
        controllers = {f"controller.render.kaw.{name}{suffix}": body for suffix, body, _ in self.controllers}
        ctx.write("rp", f"render_controllers/{name}.render_controllers.json", {"format_version": "1.8.0", "render_controllers": controllers})
        animation = {"loop": True, "bones": {"kamera": {"rotation": ["query.camera_rotation(0)", "query.camera_rotation(1) - query.body_y_rotation", 0]}}}
        found, scripts = {f"animation.kaw.{name}.kamera": animation}, {"animate": ["kamera"]}
        if spin := SPINS.get(name):
            turned_by = "query.life_time"
            if "slow" in spin:
                turned_by = "variable.drall"
                scripts |= {"initialize": ["variable.drall = 0;"], "pre_animation": [f"variable.drall = variable.drall + query.delta_time * (query.ground_speed > 2 || query.vertical_speed < -2 ? 1 : {spin['slow']});"]}
            found[f"animation.kaw.{name}.drall"] = {"loop": True, "bones": {"drall": {"rotation": [f"{speed} * {turned_by}" if speed else 0 for speed in spin["turn"]]}}}
            scripts["animate"].append("drall")
        ctx.write("rp", f"animations/{name}.animation.json", {"format_version": "1.8.0", "animations": found})
        description = {"identifier": self.identifier, "min_engine_version": "1.26.0", "materials": self.materials, "textures": self.textures, "geometry": self.geometries,
                       "animations": {k.rsplit(".", 1)[1]: k for k in found}, "scripts": scripts,
                       "render_controllers": [f"controller.render.kaw.{name}{s}" if c is None else {f"controller.render.kaw.{name}{s}": c} for s, _, c in self.controllers]}
        ctx.write("rp", f"entity/{name}.entity.json", {"format_version": "1.10.0", "minecraft:client_entity": {"description": description}})
