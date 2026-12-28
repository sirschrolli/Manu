"""Ein Wesen so, wie es das Gerät zeichnet: alle Schichten, alle Bewegungen mit ihren Gewichten, in jeder Lage. Oder jede Gestalt neben dem, was Java zeichnet.

    wesen_schau.py PAKET BILD.png LAGE [LAGE …] [--groesse 200] [--spalten 6] [--yaw 35] [--pitch …]
    wesen_schau.py PAKET [wesen,wesen …] --vergleich [--ordner ORDNER] [--ab 0.06]    jede Gestalt aus dem Java-Export (bedrock/export) gegen das Paket: Wo weicht das Bild ab?
    wesen_schau.py PAKET [wesen,wesen …] --kasten                                     Wer ragt aus seinem Sichtkasten? (JSON für tools/kaw/sichtkasten.json)

LAGE ist `wesen;frage=wert;…;t=0,0.5,1`: Werte für query.… (tempo=0.8: es geht mit 0,8), `look=2` und andere Eigenschaften der Mod mit `p.name=wert`, `spiel=geste` (von einem Script gespielt),
`haltung=name` (Haltung, die ein Script einschaltet), `gestalt=2` (die Spielart, die das Gerät sonst selbst auslost), `traegt=minecraft:wolf_armor`, `schaden=30` (der Rüstung),
`v.attack_time=0.5` (eine Variable, die sonst das Spiel setzt). Beispiel:
    wesen_schau.py PAKET /tmp/a.png "bloodhound;p.look=1;is_tamed=1" "bloodhound;tempo=0.9;t=0.2,0.4,0.6"

Gerechnet wird Bild für Bild (zwanzig in der Sekunde): initialize, pre_animation, animate samt Gewichten und Steuerungen, dann jede Zeichensteuerung mit ihrer Bedingung. Gezeichnet ohne
Fluchtpunkt. Was leuchtet (entity_emissive_alpha, ignore_lighting), bleibt hell, Durchscheinendes liegt darüber."""
import argparse
import json
import math
import os
import re
import sys
from functools import lru_cache
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
import vorschau  # noqa: E402
from kaw import molang  # noqa: E402
from pruefe_gestalt import YOUNG, Known, Pack, at_time, compiled  # noqa: E402

GROUND = (52, 47, 62)
SAMPLES = Path(os.environ.get("BEDROCK_SAMPLES", "/home/claude/mojang/bedrock-samples")) / "resource_pack"
LIGHT = np.array([-0.35, 0.8, -0.5]) / np.linalg.norm([-0.35, 0.8, -0.5])


def value(expression, v, q):
    if not isinstance(expression, str):
        return float(expression)
    try:
        return compiled(expression)(v, q)
    except ZeroDivisionError:
        return 0.0


def statements(text):
    """Zerlegt an „;“, aber nicht in geschweiften Klammern."""
    out, depth, start = [], 0, 0
    for i, c in enumerate(text):
        depth += (c == "{") - (c == "}")
        if c == ";" and not depth:
            out.append(text[start:i])
            start = i + 1
    return [s.strip() for s in out + [text[start:]] if s.strip()]


def execute(text, v, q):
    for line in statements(text):
        if "{" in line:
            condition, _, rest = line.partition("?")
            blocks = re.findall(r"\{([^{}]*)\}", rest)
            chosen = blocks[0] if value(condition, v, q) else blocks[1] if len(blocks) > 1 else ""
            execute(chosen, v, q)
        elif found := re.match(r"(?:variable|v|temp|t)\.(\w+)\s*=(?!=)\s*", line):
            v[found[1].lower()] = value(line[found.end():], v, q)


class Device:
    """Ein Wesen auf dem Gerät. `props`: Eigenschaften der Mod, `queries`: Werte für query.…"""

    def __init__(self, pack, name, props=None, playing=None, **queries):
        self.pack, self.name, self.playing, self.shape = pack, name, playing, queries.pop("gestalt", None)
        self.told = {k[2:]: float(queries.pop(k)) for k in [k for k in queries if k.startswith("v.")]}
        self.look = json.loads((pack.rp / f"entity/{name}.entity.json").read_text(encoding="utf-8"))["minecraft:client_entity"]["description"]
        self.props = {(k if ":" in k else f"kingdomsatwar:{k}"): x for k, x in (props or {}).items()}
        self.speed, worn = float(queries.pop("tempo", 0)), str(queries.pop("traegt", "")).split("+") if "traegt" in queries else ()
        if "schaden" in queries:
            hurt = float(queries.pop("schaden"))
            queries["armor_damage_slot"] = lambda *_: hurt
        base = {"property": lambda n, *_: self.props.get(n, 0), "has_property": lambda n: float(n in self.props), "any": lambda x, *rest: float(x in rest), "is_on_ground": 1.0, "is_alive": 1.0, "model_scale": 1.0,
                "health": 20.0, "max_health": 20.0, "delta_time": 0.05, "distance_from_camera": 4.0, "life_time": 0.0, "modified_move_speed": min(1.0, self.speed), "ground_speed": self.speed * 5,
                "is_moving": float(self.speed > 0.05), "modified_distance_moved": 0.0, "anim_time": 0.0, "time_since_last_vibration_detection": -1.0, "frame_alpha": 1.0}
        self.q = Known({**base, **{k: float(x) if isinstance(x, (int, float)) else x for k, x in queries.items()}})
        for function in ("position", "position_delta", "armor_texture_slot", "equipped_item_any_tag", "is_item_name_any", "get_equipped_item_name", "is_item_equipped", "has_any_family", "bone_aabb",
                         "entity_biome_has_any_tags", "get_name", "camera_rotation", "rotation_to_camera"):
            if function not in queries:
                self.q[function] = (lambda n: 64.0 if n == 1 else 0.0) if function == "position" else lambda *_: 0.0
        if worn:
            self.q["is_item_name_any"] = lambda *names: float(any(n in worn for n in names))
            self.q["is_item_equipped"], self.q["equipment_count"] = lambda *_: 1.0, 1.0
        self.v, self.states, self.clock, self.started = Known(), {}, {}, {}
        scripts = self.look.get("scripts", {})
        for line in scripts.get("initialize", []):
            execute(line, self.v, self.q)
        self.scripts, self.time = scripts, 0.0
        self.controllers = pack.all("animation_controllers/**/*.json", "animation_controllers") if not hasattr(pack, "_controllers") else pack._controllers
        pack._controllers = self.controllers

    # ---- ein Bild weiter
    def step(self, dt=0.05):
        self.time += dt
        self.q["life_time"], self.q["delta_time"] = self.time, dt
        self.q["modified_distance_moved"] = self.q["modified_distance_moved"] + min(1.0, self.speed) * dt * 20
        self.v.update(self.told)
        for line in self.scripts.get("pre_animation", []):
            execute(line, self.v, self.q)
        self.v.update(self.told)
        if self.shape is not None:
            self.v["look"], self.v["chosen"] = self.shape, 1.0
        self.active = []
        for entry in self.scripts.get("animate", []):
            for key, weight in (entry.items() if isinstance(entry, dict) else [(entry, 1.0)]):
                w = float(value(weight, self.v, self.q))
                self.advance(key, w, dt)
        if self.playing:
            self.advance(self.playing, 1.0, dt)

    def advance(self, key, weight, dt):
        target = self.look.get("animations", {}).get(key)
        if target in self.controllers:
            c = self.controllers[target]
            state, since = self.states.get(target, (c.get("initial_state", "default"), 0.0))
            node = c["states"][state]
            names = [x if isinstance(x, str) else next(iter(x)) for x in node.get("animations", [])]
            done = all(self.finished(n) for n in names)
            self.q["all_animations_finished"] = float(done)
            self.q["any_animation_finished"] = float(any(self.finished(n) for n in names) if names else 1)
            for move in node.get("transitions", []):
                (goal, when), = move.items()
                if value(when, self.v, self.q):
                    state, since, node = goal, 0.0, c["states"][goal]
                    for x in node.get("animations", []):
                        self.clock.pop(x if isinstance(x, str) else next(iter(x)), None)
                    break
            self.states[target] = (state, since + dt)
            for x in node.get("animations", []):
                for k, w in (x.items() if isinstance(x, dict) else [(x, 1.0)]):
                    self.advance(k, weight * float(value(w, self.v, self.q)), dt)
            return
        move = self.pack.moves.get(target)
        if move is None or weight == 0:
            return
        t = self.clock.get(key, 0.0)
        if "anim_time_update" in move:
            self.q["anim_time"] = t
            t = float(value(move["anim_time_update"], self.v, self.q))
        elif key in self.clock:
            t += dt
        self.clock[key] = t
        length = move.get("animation_length") or 0
        if length:
            if move.get("loop") is True:
                t = t % length
            else:
                t = min(t, length) if move.get("loop") == "hold_on_last_frame" or t <= length or key == self.playing else None
        if t is not None:
            self.active.append((move, t, weight))

    def finished(self, key):
        move = self.pack.moves.get(self.look.get("animations", {}).get(key))
        return bool(move) and self.clock.get(key, 0.0) >= (move.get("animation_length") or 0)

    # ---- Haltung und Schichten
    def pose(self):
        out = {}
        for move, t, weight in self.active:
            self.q["anim_time"] = t
            for bone, channels in move.get("bones", {}).items():
                r, p, s = out.get(bone.lower(), (np.zeros(3), np.zeros(3), np.ones(3)))
                if "rotation" in channels:
                    r = r + at_time(channels["rotation"], t, self.v, self.q, r) * weight
                if "position" in channels:
                    p = p + at_time(channels["position"], t, self.v, self.q, p) * weight
                if "scale" in channels:
                    s = s * (1 + (at_time(channels["scale"], t, self.v, self.q, s) - 1) * weight)
                out[bone.lower()] = (r, p, s)
        return out

    def size(self):
        whole = float(value(self.scripts.get("scale", 1), self.v, self.q)) * self.q["model_scale"]
        return np.array([whole * float(value(self.scripts.get(k, 1), self.v, self.q)) for k in ("scaleX", "scaleY", "scaleZ")])

    def named(self, kind, text, rule):
        """Texture.x, Array.y[…] oder eine Auswahl davon -> Schlüssel."""
        self.q["arrays"] = {k.lower(): [x.lower() for x in names] for group in rule.get("arrays", {}).values() for k, names in group.items()}
        found = value(text, self.v, self.q)
        while str(found).startswith("array."):
            found = value(found, self.v, self.q)
        return str(found).split(".", 1)[-1]

    def layers(self):
        """[(Flächen, Bild, Stoff, Farbe, hell, Überzug)] in der Reihenfolge, in der sie gezeichnet werden."""
        pose, out, size = self.pose(), [], self.size()
        lower = lambda table: {k.lower(): x for k, x in table.items()}  # noqa: E731
        for entry in self.look.get("render_controllers", []):
            key, when = (entry, None) if isinstance(entry, str) else next(iter(entry.items()))
            rule = self.pack.renders.get(key)
            if rule is None or (when is not None and not value(when, self.v, self.q)):
                continue
            model = self.pack.models.get(lower(self.look["geometry"]).get(self.named("geometry", rule["geometry"], rule)))
            if model is None:
                out.append((None, f"Modell fehlt: {key}", None, None, None, None))
                continue
            shown = {}
            for pattern, condition in ((p, w) for part in rule.get("part_visibility", []) for p, w in part.items()):
                for bone in model["bones"]:
                    if re.fullmatch(re.escape(pattern).replace(r"\*", ".*"), bone["name"], re.I):
                        shown[bone["name"]] = bool(value(condition, self.v, self.q))
            path = lower(self.look["textures"]).get(self.named("texture", rule["textures"][0], rule))
            material = lower(self.look.get("materials", {})).get(self.named("material", next(iter(rule["materials"][-1].values())), rule), "")
            color = np.array([float(value(rule["color"].get(c, 1), self.v, self.q)) for c in "rgba"]) if "color" in rule else None
            over = np.array([float(value(rule["overlay_color"].get(c, 0), self.v, self.q)) for c in "rgba"]) if "overlay_color" in rule else None
            faces = vorschau.quads(model, {b["name"]: pose[b["name"].lower()] for b in model["bones"] if b["name"].lower() in pose}, [k for k, yes in shown.items() if not yes])
            wide, high = model["description"]["texture_width"], model["description"]["texture_height"]
            shift = np.zeros(2)
            if move := rule.get("uv_anim"):
                shift = np.array([float(value(x, self.v, self.q)) for x in move["offset"]])
            out.append(([(q * size, uv / [wide, high] + shift) for q, uv in faces], picture(self.pack.rp, path), material, color, bool(rule.get("ignore_lighting")), over))
        return out


@lru_cache(maxsize=40)
def picture(rp, path):
    for root in (rp, SAMPLES):
        for ending in (".png", ".tga"):
            if path and (root / (path + ending)).is_file():
                return np.asarray(Image.open(root / (path + ending)).convert("RGBA"), np.float32) / 255
    return None


# ---------------------------------------------------------------------------------------------------------------------- Zeichnen


def camera(yaw, pitch):
    a, b = math.radians(yaw), math.radians(pitch)
    return np.array([[1, 0, 0], [0, math.cos(b), math.sin(b)], [0, -math.sin(b), math.cos(b)]]) @ np.array([[math.cos(a), 0, math.sin(a)], [0, 1, 0], [-math.sin(a), 0, math.cos(a)]])


def extent(layers, view):
    points = [q @ view.T for faces, *_ in layers if faces for q, _ in faces if np.ptp(q, 0).max() > 0.05]
    if not points:
        return np.zeros(3), np.ones(3)
    points = np.concatenate(points)
    return points.min(0), points.max(0)


def paint(layers, view, size, scale, center):
    """Zeichnet Schichten: erst alles Feste, dann das Durchscheinende von hinten nach vorn."""
    W, H = size
    image, depth = np.zeros((H, W, 3)) + np.array(GROUND) / 255, np.full((H, W), 1e9)
    solid, soft = [], []
    for number, (faces, tex, material, color, bright, over) in enumerate(layers):
        if faces is None:
            continue
        for q, uv in faces:
            p = q @ view.T
            (soft if "blend" in (material or "") else solid).append((p, uv, tex, material or "", color, bright, over, number))
    soft.sort(key=lambda f: (f[7], -f[0][:, 2].mean()))
    for p, uv, tex, material, color, bright, over, _ in solid + soft:
        x, y, z = (p[:, 0] - center[0]) * scale + W / 2, H / 2 - (p[:, 1] - center[1]) * scale, p[:, 2]
        n = np.cross(p[1] - p[0], p[3] - p[0])
        ln = np.linalg.norm(n)
        ex, ey = np.array([x[1] - x[0], y[1] - y[0]]), np.array([x[3] - x[0], y[3] - y[0]])
        det = ex[0] * ey[1] - ex[1] * ey[0]
        if ln < 1e-9 or abs(det) < 1e-6:
            continue
        x0, x1, y0, y1 = max(0, int(x.min())), min(W, int(x.max()) + 2), max(0, int(y.min())), min(H, int(y.max()) + 2)
        if x0 >= x1 or y0 >= y1:
            continue
        shade = 0.6 + 0.4 * abs(float(n @ (view @ LIGHT)) / ln)
        px, py = np.meshgrid(np.arange(x0, x1) + .5, np.arange(y0, y1) + .5)
        s = ((px - x[0]) * ey[1] - (py - y[0]) * ey[0]) / det
        t = ((py - y[0]) * ex[0] - (px - x[0]) * ex[1]) / det
        zz = z[0] + s * (z[1] - z[0]) + t * (z[3] - z[0])
        blend = "blend" in material
        ok = (s >= 0) & (s <= 1) & (t >= 0) & (t <= 1) & (zz < depth[y0:y1, x0:x1] - (0 if not blend else -0.02))
        if not ok.any():
            continue
        if tex is None:                                          # (Bild von Minecraft, das hier niemand hat: rosa Karo)
            c = np.where(((px // 6 + py // 6) % 2)[..., None] > 0, [0.95, 0.1, 0.9, 1], [0.1, 0.1, 0.1, 1.0])
        else:
            u = uv[0, 0] + s * (uv[1, 0] - uv[0, 0]) + t * (uv[3, 0] - uv[0, 0])
            v = uv[0, 1] + s * (uv[1, 1] - uv[0, 1]) + t * (uv[3, 1] - uv[0, 1])
            if uv.min() < -1e-6 or uv.max() > 1 + 1e-6:
                u, v = u % 1, v % 1
            c = tex[np.clip((v * tex.shape[0]).astype(int), 0, tex.shape[0] - 1), np.clip((u * tex.shape[1]).astype(int), 0, tex.shape[1] - 1)]
        if color is not None:
            c = c * color
        alpha = c[..., 3:]
        if material == "entity_emissive_alpha":
            ok &= alpha[..., 0] > 0.004
            rgb, alpha = c[..., :3] * (1 + (shade - 1) * alpha), np.ones_like(alpha)
        else:
            rgb = c[..., :3] * (1 if bright else shade)
            if blend:
                ok &= alpha[..., 0] > 0.01
            else:
                ok &= alpha[..., 0] >= (0.5 if tex is not None else 0)
                alpha = np.ones_like(alpha)
        if over is not None and over[3] > 0:
            rgb = rgb * (1 - over[3]) + over[:3] * over[3]
        part = image[y0:y1, x0:x1]
        part[ok] = (part * (1 - alpha) + np.clip(rgb, 0, 1) * alpha)[ok]
        if not blend:
            depth[y0:y1, x0:x1][ok] = zz[ok]
    return Image.fromarray((np.clip(image, 0, 1) * 255).astype(np.uint8), "RGB")


# ---------------------------------------------------------------------------------------------------------------------- Java


class Java:
    """Was die Java-Mod zeichnet (bedrock/export/bilder.tar.xz), in den Maßen von Bedrock."""

    def __init__(self, context):
        self.ctx = context
        self.cache = {}

    def image(self, identifier, tint=None):
        key = identifier, tint
        if len(self.cache) > 40:
            self.cache.clear()
        if key not in self.cache:
            namespace, _, path = identifier.partition(":")
            file = self.ctx.source(f"assets/{namespace}/{path}") if namespace == "kingdomsatwar" else None
            if file is None:
                self.cache[key] = picture(SAMPLES, path.removesuffix(".png"))
            else:
                self.cache[key] = np.asarray(Image.open(file).convert("RGBA"), np.float32) / 255
            if tint and self.cache[key] is not None:
                a, r, g, b = (int(tint[i:i + 2], 16) / 255 for i in (0, 2, 4, 6))
                self.cache[key] = self.cache[key] * [r, g, b, a]
        return self.cache[key]

    @staticmethod
    def turned(x, y, z):
        cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
        return np.array([[cz * cy, cz * sy * sx - sz * cx, cz * sy * cx + sz * sx], [sz * cy, sz * sy * sx + cz * cx, sz * sy * cx - cz * sx], [-sy, cy * sx, cy * cx]])

    def layers(self, shot, index):
        out = []
        for node in shot["drawings"][index]:
            if node["k"] != "model" or "tex" not in node:
                continue
            m = np.array(node["at"], float).reshape(4, 3).T
            parts, faces, places, shown = shot["models"][node["m"]]["geometry"], [], {}, {}
            for part in parts:
                own = node.get("parts", {}).get(part["name"], {})
                up, seen = places.get(part.get("parent"), np.eye(4)), shown.get(part.get("parent"), True)
                shown[part["name"]] = seen and own.get("v", 1) == 1
                w = np.eye(4)
                w[:3, :3] = self.turned(*(r + own.get(k, 0) for r, k in zip(part["rot"], ("rx", "ry", "rz")))) * [own.get(k, 1) for k in ("sx", "sy", "sz")]
                w[:3, 3] = np.array(part["at"], float) + [own.get(k, 0) for k in ("x", "y", "z")]
                places[part["name"]] = w = up @ w
                if not shown[part["name"]] or part.get("skip"):
                    continue
                for cube in part["cubes"]:
                    for face in cube["faces"]:
                        v = np.array(face["v"], float)
                        p = (np.c_[v[:, :3], np.ones(4)] @ w.T)[:, :3] / 16
                        p = p @ m[:, :3].T + m[:, 3]
                        faces.append((p * [-16, 16, 16], v[:, 3:5]))
            kind = node.get("type")
            glow = kind in ("eyes", "kingdomsatwar_glow", "energy_swirl", "breeze_wind", "entity_translucent_emissive") or node.get("bright")
            tex = self.image(node["tex"], node.get("tint"))
            blend = kind not in ("entity_cutout", "armor_cutout_no_cull", "entity_cutout_cull", "entity_cutout_z_offset")
            if kind in ("eyes", "kingdomsatwar_glow") and tex is not None:          # (wird aufgehellt, nicht überdeckt)
                light = tex[..., :3] * tex[..., 3:]
                top = light.max(-1, keepdims=True)
                tex = np.concatenate([np.where(top > 0, light / np.maximum(top, 1e-6), 0), top], -1)
            out.append((faces, tex, "entity_alphablend" if blend else "entity_alphatest", None, bool(glow), None))
        return out


def half_turn(layers):
    """Nicht lebende Wesen stehen im Export mit dem Gesicht nach Süden."""
    return [(faces and [(q * [-1, 1, -1], uv) for q, uv in faces], *rest) for faces, *rest in layers]


# ---------------------------------------------------------------------------------------------------------------------- Programm


def situation(pack, text):
    name, *rest = text.split(";")
    given = dict(x.split("=", 1) for x in rest)
    times = [float(x) for x in given.pop("t", "0.5").split(",")]
    playing = given.pop("spiel", None)
    number = lambda x: float(x) if re.fullmatch(r"-?\d*\.?\d+", x) else x  # noqa: E731
    props = {k[2:]: number(x) for k, x in given.items() if k.startswith("p.")}
    queries = {k: number(x) for k, x in given.items() if not k.startswith("p.")}
    if held := queries.pop("haltung", None):
        props["poses"] = sum(2 ** bit for bit in bits(pack, name, held.split("+")))
    if queries.get("is_baby") and "model_scale" not in queries:
        queries["model_scale"] = young_scale(pack, name)
    return name, Device(pack, name, props, playing, **queries), times


def bits(pack, name, held):
    """Nummer der Haltung: Sie steht in den Formeln des Wesens (variable.p_name … math.floor(variable.poses / 4))."""
    lines = " ".join(json.loads((pack.rp / f"entity/{name}.entity.json").read_text(encoding="utf-8"))["minecraft:client_entity"]["description"]["scripts"].get("pre_animation", []))
    for h in held:
        found = re.search(rf"variable\.p_{h} = [^;]*?math\.mod\((?:math\.floor\()?(?:variable\.poses|query\.property\('kingdomsatwar:poses'\))(?: / (\d+))?", lines)
        if not found:
            raise SystemExit(f"{name}: keine Haltung {h}")
        yield int(math.log2(int(found[1] or 1)))


def young_scale(pack, name):
    file = pack.bp / f"entities/{name}.json"
    if file.exists():
        for group in json.loads(file.read_text(encoding="utf-8"))["minecraft:entity"].get("component_groups", {}).values():
            if "minecraft:is_baby" in group and "minecraft:scale" in group:
                return group["minecraft:scale"]["value"]
    return YOUNG.get(name, 0.5)


def sheet(tiles, columns, size, path):
    columns = min(columns, len(tiles))
    out = Image.new("RGB", (columns * size, -(-len(tiles) // columns) * (size + 14)), GROUND)
    for i, (tile, label) in enumerate(tiles):
        at = i % columns * size, i // columns * (size + 14)
        out.paste(tile, at)
        ImageDraw.Draw(out).text((at[0] + 3, at[1] + size + 1), label[:int(size / 5.6)], fill=(232, 222, 190))
    out.save(path)
    return out.size


def shown(device, times, view, size):
    """Bilder eines Wesens zu mehreren Zeiten, alle im selben Maßstab."""
    frames, last = [], 0.0
    for t in times:
        for _ in range(max(1, round((t - last) / 0.05))):
            device.step()
        last = t
        frames.append(device.layers())
    ends = [extent(layers, view) for layers in frames]
    low, high = np.min([e[0] for e in ends], 0), np.max([e[1] for e in ends], 0)
    scale = min(size * 0.92 / max(high[0] - low[0], 1), size * 0.92 / max(high[1] - low[1], 1))
    return [paint(layers, view, (size, size), scale, (low + high) / 2) for layers in frames]


def compare(pack, context, names, size, folder, least, view):
    """Jede aufgezeichnete Gestalt (Spielart, Junges, gezähmt) neben dem, was das Paket daraus macht."""
    from kaw import faces
    from kaw.entity_looks import Look, Pictures
    java, wrong = Java(context), []
    for name in names:
        shot = context.drawings.get(name)
        if not shot or not (pack.rp / f"entity/{name}.entity.json").exists():
            continue
        shot = faces.complete(name, shot)
        looks = []
        for entry in shot["looks"].get("list", []):
            if entry["draw"] not in [d for _, d in looks]:
                looks.append(("/".join(str(v).lower() for k, v in entry.items() if k != "draw"), entry["draw"]))
        looks = [(label, draw, i, {}) for i, (label, draw) in enumerate(looks or [("basis", shot["looks"]["base"])])]
        # Junge, Gezähmte und Gesattelte dazu
        states = {"baby": {"is_baby": 1, "model_scale": young_scale(pack, name)}, "tame": {"is_tamed": 1}, "saddle": {"is_saddled": 1}}
        looks += [(key, draw, 0, states[key.split(":")[0]]) for key, draw in shot["looks"].get("extra", {}).items() if key.split(":")[0] in states]
        tiles = []
        for label, draw, number, queries in looks:
            try:
                device = Device(pack, name, {"look": number}, None, variant=number, **queries)
                device.step(), device.step()
                device.v["look"], device.v["chosen"] = float(number), 1.0          # (die Nummer der Gestalt, wie auch immer das Gerät sie sonst bestimmt)
                mine = device.layers()
            except (molang.MolangError, KeyError, TypeError, ValueError, IndexError) as e:
                wrong.append((9.9, f"{name}/{label}: {type(e).__name__} {e}"))
                continue
            theirs = java.layers(shot, draw)
            if not theirs or not mine:
                continue
            first = next((n for n in shot["drawings"][draw] if n["k"] == "model"), None)
            if first and first["at"][0] > 0 and abs(first["at"][8] + first["at"][0]) < 1e-3:
                theirs = half_turn(theirs)
            low, high = extent(theirs, view)
            scale, center = min(size * 0.92 / max(high[0] - low[0], 1), size * 0.92 / max(high[1] - low[1], 1)), (low + high) / 2
            a, b = (paint(layers, view, (size, size), scale, center) for layers in (theirs, mine))
            x, y = np.asarray(a, float) / 255, np.asarray(b, float) / 255
            body = (np.abs(x - np.array(GROUND) / 255).max(-1) > 0.02) | (np.abs(y - np.array(GROUND) / 255).max(-1) > 0.02)
            off = float(np.abs(x - y).mean(-1)[body].mean()) if body.any() else 0.0
            wrong.append((off, f"{name}/{label}"))
            tiles += [(a, f"JAVA {name} {label}"), (b, f"{off:.3f} {name} {number}")]
        if folder and tiles and max(w for w, n in wrong if n.startswith(name + "/")) >= least:
            sheet(tiles, 8, size, Path(folder) / f"{name}.png")
    return sorted(wrong, reverse=True)


def boxes(pack, names):
    """{Wesen: [Breite, Höhe, Mitte]} für alle, die in irgendeiner Bewegung aus ihrem Sichtkasten ragen (`visible_bounds`, in Blöcken). Liegt der Kasten außerhalb des Bildes, zeichnet das
    Gerät das ganze Wesen nicht: Ein zu kleiner Kasten lässt es am Bildrand verschwinden, während sein halber Leib noch zu sehen sein müsste."""
    out = {}
    for name in names:
        look = json.loads((pack.rp / f"entity/{name}.entity.json").read_text(encoding="utf-8"))["minecraft:client_entity"]["description"]
        plays = [k for k, x in look.get("animations", {}).items() if not k.startswith("c_") and x in pack.moves and pack.moves[x].get("loop") is not True]
        states = [({}, None, {}), ({"tempo": 1.0}, None, {}), ({"is_on_ground": 0.0}, None, {"flying": 1}), *(({}, None, {"poses": 2 ** bit}) for bit in range(5)), *(({}, k, {}) for k in plays)]
        low, high = np.full(3, 1e9), np.full(3, -1e9)
        try:
            for queries, play, props in states:
                device, length = Device(pack, name, props, play, **queries), min(4.0, float(pack.moves[look["animations"][play]].get("animation_length") or 1)) if play else 1.0
                for i in range(8):
                    for _ in range(max(1, round(length / 8 / 0.05))):
                        device.step()
                    for layer in device.layers():
                        if layer[0]:
                            points = np.concatenate([quad for quad, _ in layer[0]]) / 16
                            low, high = np.minimum(low, points.min(0)), np.maximum(high, points.max(0))
        except (molang.MolangError, KeyError, TypeError, ValueError, IndexError, AttributeError) as e:
            print(f"{name}: {type(e).__name__} {e}", file=sys.stderr)
        reach = max(abs(low[0]), abs(low[2]), abs(high[0]), abs(high[2]))
        shapes = [pack.models[g]["description"] for g in look["geometry"].values() if g in pack.models]
        if not shapes or reach > 40:
            continue
        # (was gar nicht zu sehen ist, wird klein gerechnet; was endlos weit reicht, ist ein Strahl)
        middle = lambda d: d.get("visible_bounds_offset", [0, 0, 0])[1]  # noqa: E731
        wide = max(d.get("visible_bounds_width", 0) for d in shapes)
        top, bottom = max(middle(d) + d.get("visible_bounds_height", 0) / 2 for d in shapes), min(middle(d) - d.get("visible_bounds_height", 0) / 2 for d in shapes)
        if 2 * reach > wide + 0.3 or high[1] > top + 0.15 or low[1] < bottom - 0.15:
            top, bottom = max(top, high[1] + 0.2), min(bottom, low[1] - 0.2)
            out[name] = [round(max(wide, 2 * reach + 0.4), 1), round(top - bottom, 1), round((top + bottom) / 2, 2)]
    return out


def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("--kasten", action="store_true", help="misst die Sichtkästen und gibt sie als JSON aus (für tools/kaw/sichtkasten.json)")
    p.add_argument("paket"), p.add_argument("bild", nargs="?"), p.add_argument("lagen", nargs="*")
    p.add_argument("--groesse", type=int, default=200), p.add_argument("--spalten", type=int, default=6), p.add_argument("--yaw", type=float, default=35), p.add_argument("--pitch", type=float, default=18)
    p.add_argument("--vergleich", action="store_true"), p.add_argument("--ordner"), p.add_argument("--ab", type=float, default=0.06)
    a = p.parse_args()
    pack, view = Pack(a.paket), camera(a.yaw, a.pitch)
    names = a.bild.split(",") if a.bild else sorted(f.name.split(".")[0] for f in (pack.rp / "entity").glob("*.entity.json"))
    if a.kasten:
        found = boxes(pack, names)
        print("{\n" + ",\n".join(f'  "{name}": {json.dumps(box)}' for name, box in sorted(found.items())) + "\n}")
        return
    if a.vergleich:
        from kaw.common import Context
        import tempfile
        context = Context(Path(tempfile.mkdtemp()))
        found = compare(pack, context, names, a.groesse, a.ordner, a.ab, view)
        print("\n".join(f"{off:.3f} {what}" for off, what in found if off >= a.ab))
        return
    tiles = []
    for text in a.lagen:
        name, device, times = situation(pack, text)
        for t, tile in zip(times, shown(device, times, view, a.groesse)):
            tiles.append((tile, f"{text.split(';t=')[0]} {t:g}"))
    print(a.bild, sheet(tiles, a.spalten, a.groesse, a.bild))


if __name__ == "__main__":
    main()
