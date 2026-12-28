"""Vorschaubilder der Blöcke, wie Bedrock sie zeichnet – gelesen nur aus dem fertigen Paket (bp/blocks, rp/models, Bildatlas).

    schau.py ZIEL AUSGABE.png name [name{zustand=wert,…}] …     schau.py ZIEL AUSGABE.png --alle [--seite N]

Der Zeichner kennt Drehung, Material, Bildausschnitte, sichtbare Knochen und durchsichtige Bilder. Bilder von Minecraft liegen nicht im Paket; ihre
Stelle zeigt eine graue Fläche (oder das Bild aus KAW_BILDER=ORDNER, dort <Pfad in Bedrock>.png)."""
import json
import math
import os
import re
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

SIDES = {"down": (0, -1, 0), "up": (0, 1, 0), "north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0)}
CORNERS = {"down": ((0, 0, 1), (0, 0, 0), (1, 0, 0), (1, 0, 1)), "up": ((0, 1, 0), (0, 1, 1), (1, 1, 1), (1, 1, 0)),
           "north": ((1, 1, 0), (1, 0, 0), (0, 0, 0), (0, 1, 0)), "south": ((0, 1, 1), (0, 0, 1), (1, 0, 1), (1, 1, 1)),
           "west": ((0, 1, 0), (0, 0, 0), (0, 0, 1), (0, 1, 1)), "east": ((1, 1, 1), (1, 0, 1), (1, 0, 0), (1, 1, 0))}
SHADE = {"up": 1.0, "down": 0.5, "north": 0.8, "south": 0.8, "west": 0.6, "east": 0.6}


def spin(x, y, z):
    """Erst x, dann y, dann z; rechtshändig (so dreht minecraft:transformation, auf dem Server geprüft)."""
    a, b, c = (math.radians(v) for v in (x, y, z))
    rx = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]])
    ry = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]])
    rz = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return rz @ ry @ rx


class Quad:
    __slots__ = ("points", "uv", "image", "shade", "blend", "both")

    def __init__(self, points, uv, image, shade=True, blend=False, both=False):
        self.points, self.uv, self.image, self.shade, self.blend, self.both = np.asarray(points, float), np.asarray(uv, float), image, shade, blend, both


def draw(quads, size=96, yaw=225, pitch=30, span=26.0, center=(8, 8, 8), background=(58, 62, 70, 255)):
    """Zeichnet Vierecke (Ecken oben links, unten links, unten rechts, oben rechts; Pixel im Block, x nach Osten, z nach Süden)."""
    view = spin(pitch, 0, 0) @ spin(0, yaw, 0)
    color = np.zeros((size, size, 4))
    color[:] = background
    depth = np.full((size, size), -1e9)
    scale = size / span
    prepared = []
    for q in quads:
        p = (q.points - np.array(center)) @ view.T
        n = np.cross(p[1] - p[0], p[2] - p[0])
        if n[2] <= 1e-9 and not (q.both and n[2] < -1e-9):
            continue
        light = 1.0
        if q.shade:
            m = np.cross(q.points[1] - q.points[0], q.points[2] - q.points[0])
            m = m / (np.linalg.norm(m) or 1)
            light = m[0] ** 2 * 0.6 + m[2] ** 2 * 0.8 + m[1] ** 2 * (1.0 if m[1] > 0 else 0.5)
        prepared.append((q, p, light))
    order = [e for e in prepared if not e[0].blend] + sorted((e for e in prepared if e[0].blend), key=lambda e: e[1][:, 2].mean())
    for q, p, light in order:
        s = np.stack([p[:, 0] * scale + size / 2, size / 2 - p[:, 1] * scale], 1)
        x0, y0 = np.maximum(np.floor(s.min(0)).astype(int), 0)
        x1, y1 = np.minimum(np.ceil(s.max(0)).astype(int) + 1, size)
        if x0 >= x1 or y0 >= y1:
            continue
        e1, e2 = s[3] - s[0], s[1] - s[0]
        det = e1[0] * e2[1] - e1[1] * e2[0]
        if abs(det) < 1e-9:
            continue
        gx, gy = np.meshgrid(np.arange(x0, x1) + 0.5, np.arange(y0, y1) + 0.5)
        dx, dy = gx - s[0, 0], gy - s[0, 1]
        a, b = (dx * e2[1] - dy * e2[0]) / det, (dy * e1[0] - dx * e1[1]) / det
        inside = (a >= 0) & (a <= 1) & (b >= 0) & (b <= 1)
        if not inside.any():
            continue
        z = p[0, 2] + a * (p[3, 2] - p[0, 2]) + b * (p[1, 2] - p[0, 2])
        uv = q.uv[0] + a[..., None] * (q.uv[3] - q.uv[0]) + b[..., None] * (q.uv[1] - q.uv[0])
        h, w = q.image.shape[:2]
        tx = np.clip((uv[..., 0] * w).astype(int), 0, w - 1)
        ty = np.clip((uv[..., 1] * h).astype(int), 0, h - 1)
        pixel = q.image[ty, tx].astype(float)
        alpha = pixel[..., 3] / 255
        target, zbuffer = color[y0:y1, x0:x1], depth[y0:y1, x0:x1]
        near = inside & (z >= zbuffer - 1e-6)
        if q.blend:
            use = near & (alpha > 0.01)
            k = alpha[use][:, None]
            target[use, :3] = pixel[use][:, :3] * light * k + target[use, :3] * (1 - k)
            target[use, 3] = 255
        else:
            use = near & (alpha >= 0.5)
            target[use, :3] = pixel[use][:, :3] * light
            target[use, 3] = 255
            zbuffer[use] = z[use]
    return Image.fromarray(np.rint(color).clip(0, 255).astype(np.uint8), "RGBA")


class Pack:
    def __init__(self, folder):
        self.bp, self.rp = Path(folder) / "bp", Path(folder) / "rp"
        self.atlas = json.loads((self.rp / "textures/terrain_texture.json").read_text(encoding="utf-8"))["texture_data"]
        flips = self.rp / "textures/flipbook_textures.json"
        self.moving = {f["atlas_tile"] for f in json.loads(flips.read_text(encoding="utf-8"))} if flips.is_file() else set()
        self.geometry = {}
        for file in (self.rp / "models/blocks").glob("*.json"):
            for g in json.loads(file.read_text(encoding="utf-8"))["minecraft:geometry"]:
                self.geometry[g["description"]["identifier"]] = g
        self._images = {}
        self.missing = set()

    def image(self, key):
        if key not in self._images:
            entry = self.atlas.get(key)
            path = entry["textures"] if entry else None
            file = self.rp / f"{path}.png" if path else None
            if file is None or not file.is_file():
                other = Path(os.environ.get("KAW_BILDER", "/nirgends")) / f"{path}.png"
                file = other if other.is_file() else None
                if file is None and not (path or "").startswith("textures/blocks/"):
                    self.missing.add(key)
            if file is None:
                pixels = np.full((16, 16, 4), 255, np.uint8)
                pixels[..., :3] = 150
                pixels[::4, :, :3] = 120
            else:
                pixels = np.array(Image.open(file).convert("RGBA"))
                if key in self.moving or pixels.shape[0] > pixels.shape[1]:
                    pixels = pixels[:pixels.shape[1]]
            self._images[key] = pixels
        return self._images[key]

    def block(self, name):
        return json.loads((self.bp / f"blocks/{name}.json").read_text(encoding="utf-8"))["minecraft:block"]

    def components(self, block, state):
        """Die Bausteine in einem Zustand: das Allgemeine, darüber alle zutreffenden Fälle."""
        out = dict(block["components"])
        for case in block.get("permutations", ()):
            if truth(case["condition"], state):
                out.update(case["components"])
        return out

    def quads(self, block, state, item=False):
        c = self.components(block, state)
        if item and "minecraft:item_visual" in c:
            c = {"minecraft:geometry": c["minecraft:item_visual"]["geometry"], "minecraft:material_instances": c["minecraft:item_visual"]["material_instances"]}
        geometry, materials = c["minecraft:geometry"], c["minecraft:material_instances"]
        geometry = {"identifier": geometry} if isinstance(geometry, str) else geometry
        name, visible = geometry["identifier"], geometry.get("bone_visibility", {})
        t = c.get("minecraft:transformation", {})
        turn, scale, move = t.get("rotation", [0, 0, 0]), t.get("scale", [1, 1, 1]), t.get("translation", [0, 0, 0])
        matrix = spin(*turn)
        used = set()

        def material(face, instance):
            m = materials.get(instance or face, materials.get("*") if not instance else None)
            if isinstance(m, str):
                m = materials[m]
            if m is None:
                raise KeyError(f"Material {instance or face} fehlt")
            used.add(m["render_method"])
            return m

        out = []

        def add(points, uv, side, instance):
            m = material(side, instance)
            points = np.asarray(points, float)
            points = ((points - 8) * scale) @ matrix.T + 8 + np.array(move) * 16
            method = m["render_method"]
            image = self.image(m["texture"])
            if method == "opaque" and (image[..., 3] < 255).any():
                image = image.copy()
                image[..., 3] = 255
            out.append(Quad(points, uv, image, m.get("face_dimming", True), method.startswith("blend"),
                            method in ("alpha_test", "alpha_test_to_opaque", "double_sided")))

        whole = [(0, 0), (0, 1), (1, 1), (1, 0)]
        if name == "minecraft:geometry.full_block":
            for side, corners in CORNERS.items():
                add([[c * 16 for c in p] for p in corners], whole, side, None)
        elif name == "minecraft:geometry.cross":
            a, b = 0.8, 15.2
            for p, q in (((a, a), (b, b)), ((b, b), (a, a)), ((a, b), (b, a)), ((b, a), (a, b))):
                add([(p[0], 16, p[1]), (p[0], 0, p[1]), (q[0], 0, q[1]), (q[0], 16, q[1])], whole, "north", None)
        else:
            g = self.geometry[name]
            w, h = g["description"]["texture_width"], g["description"]["texture_height"]
            for bone in g["bones"]:
                shown = visible.get(bone["name"], True)
                if not (truth(shown, state) if isinstance(shown, str) else shown):
                    continue
                for cube in bone.get("cubes", ()):
                    for side, face in cube["uv"].items():
                        add(cube_corners(cube, side), face_uv(face, side, w, h), side, face.get("material_instance"))
        if len(used) > 1:
            raise ValueError(f"verschiedene Zeichenarten in einem Block: {used}")
        return out

    def states(self, block):
        """Alle Zustände (eigene und die der Traits), der Standard zuerst."""
        d, values = block["description"], {}
        for trait, t in d.get("traits", {}).items():
            on = t["enabled_states"]
            if trait == "minecraft:multi_block":
                values["minecraft:multi_block_part"] = list(range(t.get("parts", 2)))
            for s in on:
                if s in ("minecraft:cardinal_direction", "minecraft:corner_and_cardinal_direction"):
                    values["minecraft:cardinal_direction"] = ["north", "south", "west", "east"]
                if s == "minecraft:corner_and_cardinal_direction":
                    values["minecraft:corner"] = ["none", "inner_left", "inner_right", "outer_left", "outer_right"]
                if s == "minecraft:block_face":
                    values[s] = ["up", "down", "north", "south", "west", "east"]
                if s == "minecraft:vertical_half":
                    values[s] = ["bottom", "top"]
                if s == "minecraft:cardinal_connections":
                    values.update({f"minecraft:connection_{k}": [False, True] for k in ("north", "south", "west", "east")})
        own = {k: v if isinstance(v, list) else list(range(v["values"]["min"], v["values"]["max"] + 1)) for k, v in d.get("states", {}).items()}      # (Grenzstein, Anker: von … bis)
        return values | own


def truth(expression, state) -> bool:
    """Wertet eine Bedingung aus (nur q.block_state, Vergleiche und Verknüpfungen)."""
    text = re.sub(r"q(?:uery)?\.block_state\('([^']+)'\)", lambda m: f"S[{m[1]!r}]", expression)
    text = re.sub(r"!(?!=)", " not ", text).replace("&&", " and ").replace("||", " or ")
    return bool(eval(text, {"__builtins__": {}}, {"S": state, "true": True, "false": False}))      # noqa: S307 – nur eigene Ausdrücke


def cube_corners(cube, side):
    """Die vier Ecken einer Seite in Blockpixeln. Bedrocks x läuft andersherum; gedreht wird um den Angelpunkt des Kastens."""
    o, s = np.array(cube["origin"], float), np.array(cube["size"], float)
    lo, hi = np.array([8 - o[0] - s[0], o[1], o[2] + 8]), np.array([8 - o[0], o[1] + s[1], o[2] + s[2] + 8])
    points = np.array([[(lo, hi)[c[i]][i] for i in range(3)] for c in CORNERS[side]])
    if "rotation" in cube:
        x, y, z = cube["rotation"]
        pivot = np.array([8 - cube["pivot"][0], cube["pivot"][1], cube["pivot"][2] + 8])
        points = (points - pivot) @ spin(-x, -y, z).T + pivot
    return points


def face_uv(face, side, w, h):
    (u, v), (du, dv) = face["uv"], face["uv_size"]
    u0, v0, u1, v1 = u, v, u + du, v + dv
    if side in ("up", "down"):      # oben und unten liegt das Bild um 180 Grad gedreht
        u0, v0, u1, v1 = u1, v1, u0, v0
    base = [(u0 / w, v0 / h), (u0 / w, v1 / h), (u1 / w, v1 / h), (u1 / w, v0 / h)]
    k = face.get("uv_rotation", 0) // 90
    return [base[(i + k) % 4] for i in range(4)]


def sheet(entries, columns=10, size=96):
    """Ein Bogen aus (Beschriftung, Bild)."""
    rows = math.ceil(len(entries) / columns)
    page = Image.new("RGBA", (columns * (size + 6) + 6, rows * (size + 20) + 6), (34, 36, 42, 255))
    pen = ImageDraw.Draw(page)
    for i, (label, image) in enumerate(entries):
        x, y = 6 + i % columns * (size + 6), 6 + i // columns * (size + 20)
        page.paste(image, (x, y))
        pen.text((x + 1, y + size + 1), label[:int(size / 5.6)], fill=(225, 225, 225))
    return page


def main():
    pack, out, names = Pack(sys.argv[1]), sys.argv[2], sys.argv[3:]
    size = int(os.environ.get("GROSS", 96))
    if names[:1] == ["--alle"]:
        page = int(names[2]) if len(names) > 2 else 0
        names = sorted(f.stem for f in (pack.bp / "blocks").glob("*.json"))[page * 120:page * 120 + 120]
    entries = []
    for entry in names:
        name, _, wish = entry.partition("{")
        block = pack.block(name)
        state = {k: v[0] for k, v in pack.states(block).items()}
        for pair in filter(None, wish.rstrip("}").split(",")):
            key, value = pair.split("=")
            key = next(k for k in state if k.split(":")[1] == key)
            state[key] = {"true": True, "false": False}.get(value, int(value) if value.isdigit() else value)
        quads = pack.quads(block, state)
        points = np.concatenate([q.points for q in quads]) if quads else np.zeros((1, 3))
        reach = max(26.0, np.ptp(points, axis=0).max() * 1.5)
        center = (8, (points[:, 1].min() + points[:, 1].max()) / 2 if reach > 26 else 8, 8)
        entries.append((entry, draw(quads, size, span=reach, center=center)))
    sheet(entries, int(os.environ.get("SPALTEN", 12)), size).convert("RGB").save(out)
    if pack.missing:
        print("Bilder fehlen:", sorted(pack.missing))


if __name__ == "__main__":
    main()
