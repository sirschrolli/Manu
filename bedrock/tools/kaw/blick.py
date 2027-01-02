"""Der Blick eines Spielers, gerechnet: Boden, Bilder im Raum, Teilchen und Wesen – für tools/kunst_schau.py und tools/kampf_schau.py.

Teilchen rechnet er wie die Vorschau von Snowstorm, Wesen wie tools/vorschau.py; beides deckt sich gegenseitig zu, wie es im Raum liegt."""
import math
import random
import re
import tempfile
from pathlib import Path

import numpy as np
from PIL import Image

from . import bossart
from .molang import run

GROUNDS = {"schnee": (240, 248, 250), "eis": (150, 190, 240), "sand": (219, 207, 163), "quarz": (236, 230, 223), "gras": (96, 150, 58), "stein": (125, 125, 125),
           "netherrack": (97, 38, 38), "sculk": (13, 30, 36), "endstein": (220, 222, 160), "holz": (162, 130, 78)}
FOV = 70


class Ctx:
    """Gerade genug vom Bau, um Bilder und Teilchen zu bekommen."""
    def __init__(self):
        self.files = {}
        self.rp = Path(tempfile.mkdtemp(prefix="kunst_"))

    def source(self, path):
        import os
        return Path(os.environ.get("KAW_JAVA", "/home/claude/manu")) / "src/main/resources" / path

    def _make_room(self, path):
        pass

    def write(self, pack, path, data):
        self.files[path] = data

    def report(self, *_):
        pass


def fresh():
    """Teilchen und Bilder der Bosse, frisch gebaut: (Kennung -> Teilchen, Bildname -> Bild)."""
    from . import hueter
    ctx = Ctx()
    (ctx.rp / "textures/kaw/particle").mkdir(parents=True)
    bossart.run(ctx)
    for make in ("particles", "pictures", "art"):
        if hasattr(hueter, make):
            getattr(hueter, make)(ctx)
            break
    return known(ctx.files.items(), ctx.rp)


def packed(folder):
    """Dasselbe aus einem fertigen Paket."""
    import json
    rp = Path(folder) / "rp"
    return known(((f"particles/{f.name}", json.loads(f.read_text(encoding="utf-8"))) for f in (rp / "particles").glob("*.json")), rp)


def known(files, rp):
    effects, sheets = {}, {}
    for path, data in files:
        if not path.startswith("particles/"):
            continue
        e = data["particle_effect"]
        basic = e["description"]["basic_render_parameters"]
        effects[e["description"]["identifier"]] = {"components": e["components"], "texture": basic["texture"], "glow": basic["material"] == "particles_add"}
        file = rp / f"{basic['texture']}.png"
        if basic["texture"] not in sheets and file.is_file():
            sheets[basic["texture"]] = np.asarray(Image.open(file).convert("RGBA"))
    return effects, sheets


def vec(*p):
    return np.array(p, np.float64)


def unit(v):
    n = np.linalg.norm(v)
    return v / n if n > 1e-9 else v


class View:
    """Kamera in `eye`, blickt mit `yaw` (0: nach +z, wie im Spiel) und `pitch` (nach unten)."""
    def __init__(self, eye, pitch, yaw=0, size=(480, 270)):
        self.wide, self.high = size
        a, b = math.radians(pitch), math.radians(yaw)
        flat, self.eye = vec(-math.sin(b), 0, math.cos(b)), np.asarray(eye, float)
        self.front = flat * math.cos(a) + vec(0, -math.sin(a), 0)
        self.right = vec(-math.cos(b), 0, -math.sin(b))
        self.up = flat * math.sin(a) + vec(0, math.cos(a), 0)
        self.f = 1 / math.tan(math.radians(FOV) / 2)
        x, y = np.meshgrid((np.arange(self.wide) + 0.5) / self.wide * 2 - 1, 1 - (np.arange(self.high) + 0.5) / self.high * 2)
        self.rays = self.front + self.right * (x * self.wide / self.high / self.f)[..., None] + self.up * (y / self.f)[..., None]

    def ground(self, color, level=0.0):
        """Der Boden bis zum Horizont, mit dem Korn von Blöcken, darüber Himmel: (Bild, Tiefe)."""
        rng = np.random.default_rng(5)
        grain = rng.normal(0, 9, (256, 256))
        down = self.rays[..., 1] < -1e-3
        t = np.where(down, (level - self.eye[1]) / np.where(down, self.rays[..., 1], -1), np.inf)
        t = np.where(t > 0, t, np.inf)
        p = self.eye + self.rays * np.where(np.isfinite(t), t, 0)[..., None]
        ix, iz = np.floor(p[..., 0] * 16).astype(int) % 256, np.floor(p[..., 2] * 16).astype(int) % 256
        lines = ((np.floor(p[..., 0]) + np.floor(p[..., 2])) % 2) * 5
        fade = np.clip(np.where(np.isfinite(t), t, 0) / 60, 0, 1)[..., None]
        sky = vec(130, 165, 215) if sum(color) > 200 else vec(30, 28, 44)
        shown = np.clip(np.array(color) + grain[iz, ix][..., None] - lines[..., None], 0, 255)
        return np.where(np.isfinite(t)[..., None], shown * (1 - fade) + sky * fade, sky), t

    def box(self, points):
        """Der Ausschnitt des Bildes, in dem diese Punkte liegen (y0, y1, x0, x1) – oder nichts."""
        d = points - self.eye
        z = d @ self.front
        if (z <= 0.05).all():
            return None
        if (z <= 0.05).any():
            return 0, self.high, 0, self.wide
        x, y = (d @ self.right) / z * self.f * self.high / self.wide, (d @ self.up) / z * self.f
        px, py = (x + 1) / 2 * self.wide, (1 - y) / 2 * self.high
        x0, x1, y0, y1 = max(0, int(px.min()) - 1), min(self.wide, int(px.max()) + 2), max(0, int(py.min()) - 1), min(self.high, int(py.max()) + 2)
        return (y0, y1, x0, x1) if x0 < x1 and y0 < y1 else None

    def picture(self, image, depth, center, right, up, tile, tint, glow, solid=False):
        """Legt ein Bild auf ein Rechteck im Raum (halbe Seiten `right`, `up`); `solid`: deckend, verdeckt, was dahinter liegt."""
        cut = self.box(np.array([center + a * right + b * up for a in (-1, 1) for b in (-1, 1)]))
        if cut is None:
            return
        y0, y1, x0, x1 = cut
        rays, normal = self.rays[y0:y1, x0:x1], np.cross(right, up)
        with np.errstate(divide="ignore", invalid="ignore"):
            t = np.nan_to_num(((center - self.eye) @ normal) / (rays @ normal), nan=-1, posinf=-1, neginf=-1)
        p = self.eye + rays * t[..., None] - center
        u, v = p @ right / (right @ right), p @ up / (up @ up)
        seen = (t > 0.05) & (np.abs(u) < 1) & (np.abs(v) < 1) & (t < depth[y0:y1, x0:x1] + 1e-6)
        if not seen.any():
            return
        h, w = tile.shape[:2]
        rgba = tile[np.clip(((1 - v[seen]) / 2 * h).astype(int), 0, h - 1), np.clip(((u[seen] + 1) / 2 * w).astype(int), 0, w - 1)].astype(np.float64)
        part = image[y0:y1, x0:x1]
        rgb, alpha = rgba[:, :3] * np.clip(tint[:3], 0, 1), rgba[:, 3:] / 255 * min(1, max(0, tint[3]))
        if solid:
            hard = alpha[:, 0] > 0.1
            at = np.nonzero(seen)
            part[at[0][hard], at[1][hard]] = rgb[hard]
            depth[y0:y1, x0:x1][at[0][hard], at[1][hard]] = t[seen][hard]
        else:
            part[seen] = np.clip(part[seen] + rgb * alpha, 0, 255) if glow else part[seen] * (1 - alpha) + rgb * alpha

    def body(self, image, depth, faces, texture, size, place):
        """Ein Wesen: `faces` aus vorschau.quads (Modellmaß, vorn ist -z), `place`: (Ort, Drehung, Maßstab)."""
        at, yaw, scale = place
        b = math.radians(yaw)
        c, s = math.cos(b), math.sin(b)
        light = unit(vec(-0.35, 0.8, -0.5))
        tw, th = size
        for corners, uv in faces:
            q = corners * scale / 16
            x, z = q[:, 0], -q[:, 2]
            world = np.stack([x * c - z * s, q[:, 1], x * s + z * c], 1) + at
            cut = self.box(world)
            if cut is None:
                continue
            y0, y1, x0, x1 = cut
            e1, e2 = world[1] - world[0], world[3] - world[0]
            normal = np.cross(e1, e2)
            long = np.linalg.norm(normal)
            if long < 1e-9:
                continue
            rays = self.rays[y0:y1, x0:x1]
            with np.errstate(divide="ignore", invalid="ignore"):
                t = np.nan_to_num(((world[0] - self.eye) @ normal) / (rays @ normal), nan=-1, posinf=-1, neginf=-1)
            p = self.eye + rays * t[..., None] - world[0]
            u, v = np.cross(p, e2) @ normal / long ** 2, np.cross(e1, p) @ normal / long ** 2
            seen = (t > 0.05) & (u >= 0) & (u <= 1) & (v >= 0) & (v <= 1) & (t < depth[y0:y1, x0:x1])
            if not seen.any():
                continue
            u, v, at_t = u[seen], v[seen], t[seen]
            iu = np.clip(((uv[0, 0] + u * (uv[1, 0] - uv[0, 0]) + v * (uv[3, 0] - uv[0, 0])) / tw * texture.shape[1]).astype(int), 0, texture.shape[1] - 1)
            iv = np.clip(((uv[0, 1] + u * (uv[1, 1] - uv[0, 1]) + v * (uv[3, 1] - uv[0, 1])) / th * texture.shape[0]).astype(int), 0, texture.shape[0] - 1)
            rgba = texture[iv, iu]
            hard = rgba[:, 3] > 25
            rows, columns = np.nonzero(seen)
            rows, columns = rows[hard] + y0, columns[hard] + x0
            image[rows, columns] = rgba[hard, :3] * (0.62 + 0.38 * abs(float(normal @ light) / long))
            depth[rows, columns] = at_t[hard]


def particles(call, effect, second, eye):
    """Die lebenden Teilchen eines Aufrufs zu diesem Zeitpunkt: (Ort, Größe, Winkel, Richtung, Ausschnitt, Farbe). `eye`: Hier ist die Kamera."""
    tick, _, at, values = call
    age, c = second - tick / 20, effect["components"]
    if age < 0:
        return
    shared = {"eyes": 99, "near": 1, **values, "emitter_age": age}          # (ältere Aufnahmen kennen die freie Sicht noch nicht)
    # Zähler, die bei 0 beginnen; die Vorgaben, die der Bau davorsetzt („… ?? 1“), braucht hier keiner: Das Script gibt alles mit
    for name, value in re.findall(r"variable\.(\w+) = ([\d.]+)(?=;)", c.get("minecraft:emitter_initialization", {}).get("creation_expression", "")):
        shared[name] = float(value)
    # was die Quelle je Bild aus der Nähe der Kamera rechnet (freie Sicht)
    away = f"{math.dist(eye, (at['x'], at['y'], at['z'])):.3f}"
    for line in c.get("minecraft:emitter_initialization", {}).get("per_update_expression", "").split(";"):
        name, _, formula = line.partition("=")
        if formula:
            shared[name.strip().removeprefix("variable.")] = run(formula.replace("query.distance_from_camera", away).strip(), shared)
    shape = c.get("minecraft:emitter_shape_point") or c.get("minecraft:emitter_shape_sphere") or {}

    def count(formula):
        """Formeln mit Zähler: „a = b; b = b + 1; return …;“ – der Zähler gehört dem ganzen Aufruf."""
        if not isinstance(formula, str) or "return" not in formula:
            return run(formula, own)
        for part in filter(None, (s.strip() for s in formula.split(";"))):
            if part.startswith("return"):
                return run(part[6:].strip(), own)
            name, _, value = part.partition("=")
            key = name.strip().removeprefix("variable.")
            own[key] = shared[key] = run(value.strip(), own)
        return 0

    for _ in range(round(run(c["minecraft:emitter_rate_instant"]["num_particles"], shared))):
        own = {**shared, **{f"particle_random_{i}": random.random() for i in range(1, 5)}, "particle_age": age}
        p = [count(o) for o in shape.get("offset", [0, 0, 0])]
        way = [count(o) for o in shape["direction"]] if isinstance(shape.get("direction"), list) else [0, 0, 0]
        life = own["particle_lifetime"] = count(c["minecraft:particle_lifetime_expression"]["max_lifetime"])
        if age > life:
            continue
        for line in c.get("minecraft:particle_initialization", {}).get("per_render_expression", "").split(";"):          # was es je Bild einmal vorab rechnet
            name, _, formula = line.partition("=")
            if formula:
                own[name.strip().removeprefix("variable.")] = run(formula.strip(), own)
        speed = c.get("minecraft:particle_initial_speed", 0)
        if "minecraft:emitter_shape_sphere" in c:
            way = list(unit(np.random.normal(size=3)))
            r = run(shape["radius"], own) * random.random() ** (1 / 3)
            p = [a + b * r for a, b in zip(p, way)]
        v = [run(s, own) for s in speed] if isinstance(speed, list) else [w * run(speed, own) for w in way]
        if isinstance(speed, list):
            way = v
        motion = c.get("minecraft:particle_motion_dynamic", {})
        pull, drag = [run(a, own) for a in motion.get("linear_acceleration", [0, 0, 0])], run(motion.get("linear_drag_coefficient", 0), own)
        for _ in range(int(age / 0.025)):
            v = [(s + a * 0.025) * math.exp(-drag * 0.025) for s, a in zip(v, pull)]
            p = [q + s * 0.025 for q, s in zip(p, v)]
        if "minecraft:particle_motion_parametric" in c:
            p = [a + run(b, own) for a, b in zip(p, c["minecraft:particle_motion_parametric"]["relative_position"])]
        spin = c.get("minecraft:particle_initial_spin", {})
        angle = run(spin.get("rotation", 0), own) + run(spin.get("rotation_rate", 0), own) * age
        board = c["minecraft:particle_appearance_billboard"]
        if board.get("direction", {}).get("mode") == "custom":                    # Strahl, Blitz: Das Bild liegt längs einer Richtung, die das Script nennt
            way = [run(x, own) for x in board["direction"]["custom_direction"]]
        uv = board["uv"]
        if "flipbook" in uv:
            book = uv["flipbook"]
            frame = min(int(book["max_frame"]) - 1, int(age / life * book["max_frame"]))
            corner, extent = [run(b, own) + frame * s for b, s in zip(book["base_UV"], book["step_UV"])], book["size_UV"]
        else:
            corner, extent = [run(x, own) for x in uv["uv"]], [run(x, own) for x in uv["uv_size"]]
        tint = [run(x, own) for x in c["minecraft:particle_appearance_tinting"]["color"]]
        yield vec(at["x"] + p[0], at["y"] + p[1], at["z"] + p[2]), [run(s, own) for s in board["size"]], angle, way, (corner, extent), tint, board["facing_camera_mode"]


def paint(view, image, depth, calls, effects, sheets, second):
    """Alle Teilchen dieses Augenblicks, von hinten nach vorn."""
    found = []
    for call in calls:
        effect = effects.get(call[1])
        if effect is None:
            continue
        for center, (a, b), angle, way, cut, tint, mode in particles(call, effect, second, view.eye):
            r = math.radians(angle)
            if mode == "emitter_transform_xz":
                right, up = vec(math.cos(r), 0, -math.sin(r)) * a, vec(-math.sin(r), 0, -math.cos(r)) * b
            elif mode == "lookat_direction":
                up = unit(vec(*way)) * b
                right = unit(np.cross(up, view.eye - center)) * a
            elif mode == "direction_x":
                right = unit(vec(*way)) * a
                up = unit(np.cross(right, view.eye - center)) * b
            elif mode == "rotate_y":
                away = unit(vec(center[0] - view.eye[0], 0, center[2] - view.eye[2]))
                right, up = np.cross(away, vec(0, 1, 0)) * a, vec(0, 1, 0) * b
            else:
                right, up = (view.right * math.cos(r) + view.up * math.sin(r)) * a, (view.up * math.cos(r) - view.right * math.sin(r)) * b
            if min(abs(a), abs(b)) > 1e-4:
                found.append((np.linalg.norm(center - view.eye), center, right, up, effect, cut, tint))
    for _, center, right, up, effect, (corner, extent), tint in sorted(found, key=lambda f: -f[0]):
        if effect["texture"] not in sheets:
            continue
        texture, uv = sheets[effect["texture"]], effect["components"]["minecraft:particle_appearance_billboard"]["uv"]
        sx, sy = texture.shape[1] / uv["texture_width"], texture.shape[0] / uv["texture_height"]
        x, y = round(corner[0] * sx), round(corner[1] * sy)
        tile = texture[y:y + max(1, round(extent[1] * sy)), x:x + max(1, round(extent[0] * sx))]
        if tile.size:
            view.picture(image, depth, center, right, up, tile, tint, effect["glow"])
