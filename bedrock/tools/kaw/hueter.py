"""Hüter und Mini-Bosse: was sie über das Gerüst der Bosse hinaus brauchen (Schritt „hueter“, nach „bosses“).

- Bilder für ihre Künste (Netz, Kerker, Zahnrad, Blüte, Knochenhand …): Teilchen kingdomsatwar:hueter_flat und …_stand (auch …_glow), 4 × 4 Felder.
  Die Reihenfolge steht auch in bp/scripts/boss/hueter/tools.js (THINGS).
- Gesten von Hand (hueter_poses.py) für alle, die in Java keine haben, und ein Umfallen beim Tod. Sie kommen in rp/animations/<name>.animation.json und mit
  ihrer Dauer in scripts/data/looks.js (CLIPS) – dort sucht sie `boss.gesture("hieb")`.
- Haltungen, die beim Umwandeln fehlten (POSES), etwa das Aufstehen des Gruftkönigs.
- Was sich in Java von selbst bewegt und beim Aufzeichnen stillstand: das Uhrwerk des Stundenwächters, sein Pendel, seine Zahnräder, Manuels Würfel – und
  Manuels Spielleiterschirm.
- Schlaf und Wunden: das Lid des Zyklopen, Runen und Risse des Runenwächters, das gedämpfte Leuchten schlafender Hüter."""
import json
import re

import numpy as np
from PIL import Image

from . import hueter_poses
from .bossart import _grid, _image, _painted, _shade, _soft, _tint, _white, EFFECTS
from .common import MOD
from .golems import FLICKER, Figure, RISSE, put
from .rig import rnd
from .shots import YAW
from .welten import ENGINE, LOOK, PITCH, aligned, movements, puppet

STEP = 44
THINGS = ["web", "cage", "cog", "saw", "bloom", "hand", "cocoon", "dial", "shade", "slash", "glass", "skull", "sphere", "glyph", "ink", "fin"]

GREY = [(120, 120, 124), (156, 156, 160), (190, 190, 194), (222, 222, 226), (250, 250, 252)]
BONE = [(120, 108, 84), (160, 148, 118), (196, 184, 152), (222, 212, 184), (242, 236, 214)]
BRASS = [(110, 74, 26), (150, 106, 38), (190, 142, 56), (222, 180, 84), (246, 218, 140)]
WOOD = [(70, 46, 24), (98, 66, 34), (128, 90, 48)]
FIN = [(38, 52, 74), (54, 72, 98), (74, 96, 126), (104, 130, 160)]
PETAL = [(176, 176, 182), (206, 206, 212), (232, 232, 238), (255, 255, 255)]


# ---------------------------------------------------------------------------------------------------------------- liegende Bilder (weich)
def _web(n):
    """Spinnennetz: acht Speichen, dazwischen durchhängende Fäden."""
    x, y = _grid(n)
    r, a = np.hypot(x, y), np.arctan2(y, x)
    part = (a / (np.pi / 4)) % 1
    spokes = np.clip(1 - np.minimum(part, 1 - part) * (np.pi / 4) * r / 0.02, 0, 1) * (r < 0.97)
    sag = 1 - 0.34 * (part * (1 - part))
    rings = np.zeros_like(r)
    for at in (0.2, 0.36, 0.52, 0.68, 0.83, 0.95):
        rings = np.maximum(rings, np.clip(1 - np.abs(r - at * sag) / 0.018, 0, 1))
    return _white(np.maximum.reduce([spokes, rings, 0.12 * (r < 0.9)]))


def _gear(n, teeth=12, hub=0.2):
    x, y = _grid(n)
    r, a = np.hypot(x, y), np.arctan2(y, x)
    tooth = np.cos(a * teeth) > -0.1
    edge = np.where(tooth, 0.97, 0.8)
    body = (r < edge) & (r > 0.52)
    spokes = (r <= 0.54) & (np.abs(np.sin(a * 2.5)) < 0.13 / np.maximum(r, 0.13)) | (r < hub)
    holes = r < hub * 0.45
    shape = (body | spokes) & ~holes
    light = 0.72 + 0.2 * (-x - y) / 1.4 + 0.18 * (np.abs(r - 0.74) < 0.02) + 0.14 * (np.abs(r - 0.56) < 0.03)
    return _white(shape * 1.0, np.clip(light, 0.3, 1))


def _dial(n):
    """Zifferblatt ohne Ziffern: zwölf Striche, zwei Zeiger."""
    x, y = _grid(n)
    r, a = np.hypot(x, y), np.arctan2(y, x)
    line = lambda at, w: np.clip(1 - np.abs(r - at) / w, 0, 1)
    mark = np.abs((a / (np.pi / 6) + 0.5) % 1 - 0.5) * (np.pi / 6) * r
    big = np.abs((a / (np.pi / 2) + 0.5) % 1 - 0.5) * (np.pi / 2) * r
    marks = ((mark < 0.022) & (r > 0.72) & (r < 0.86)) | ((big < 0.04) & (r > 0.66) & (r < 0.86))

    def hand(angle, far, wide):
        u, v = x * np.cos(angle) + y * np.sin(angle), -x * np.sin(angle) + y * np.cos(angle)
        return (u > -0.12) & (u < far) & (np.abs(v) < wide * (1 - np.clip(u / far, 0, 1) * 0.8))
    return _white(np.maximum.reduce([line(0.95, 0.045), 0.8 * line(0.89, 0.016), marks * 0.95, hand(-np.pi / 2, 0.6, 0.06) * 1.0, hand(-np.pi / 3 * 1.05, 0.42, 0.075) * 1.0, (r < 0.07) * 1.0, 0.13 * (r < 0.95)]))


def _slash(n):
    """Spur eines Hiebs: vorn hell und breit, nach hinten ausgefranst."""
    x, y = _grid(n)
    r, a = np.hypot(x, y), np.arctan2(y, x)
    f = np.clip((a + 2.5) / 4.6, 0, 1) * (a < 2.1)              # 0 am Schweif, 1 an der Schneide
    wide = 0.03 + 0.27 * f ** 1.6
    streak = 0.72 + 0.28 * np.sin(r * 64 + 2 * a)
    return _white(np.where((r > 0.95 - wide) & (r < 0.95), (0.3 + 0.7 * np.clip((r - 0.95 + wide) / wide, 0, 1)) * streak, 0) * f ** 0.7 * _soft(2.1 - a, 0, 0.1))


def _glyph(n):
    """Zeichen für Zauberfallen: Raute in Raute, vier Punkte – es bedeutet nichts, es leuchtet nur."""
    x, y = _grid(n)
    d, r = np.abs(x) + np.abs(y), np.hypot(x, y)
    line = lambda v, at, w: np.clip(1 - np.abs(v - at) / w, 0, 1)
    dots = np.zeros_like(r)
    for cx, cy in ((0.56, 0.56), (-0.56, 0.56), (0.56, -0.56), (-0.56, -0.56)):
        dots = np.maximum(dots, np.clip(1 - np.hypot(x - cx, y - cy) / 0.09, 0, 1) ** 0.5)
    return _white(np.maximum.reduce([line(r, 0.93, 0.05), line(d, 0.86, 0.05), line(d, 0.5, 0.045), line(r, 0.16, 0.05), dots, 0.16 * (r < 0.93)]))


def _ink(n, rng):
    x, y = _grid(n)
    r, a = np.hypot(x, y), np.arctan2(y, x)
    edge = 0.74 + sum(0.055 * np.sin(k * a + p) for k, p in zip((3, 5, 7, 11), rng.uniform(0, 6.3, 4)))
    blot = _soft(edge - r, -0.02, 0.05)
    for _ in range(9):
        t, d, s = rng.uniform(0, 6.3), rng.uniform(0.8, 0.93), rng.uniform(0.02, 0.06)
        blot = np.maximum(blot, _soft(s - np.hypot(x - d * np.cos(t), y - d * np.sin(t)), 0, 0.02))
    return _white(blot * 0.92, 0.74 + 0.26 * np.clip(1 - np.hypot((x + 0.3) / 0.34, (y + 0.34) / 0.2), 0, 1))


def _sphere(n):
    """Blase: heller Rand, ein Glanzlicht."""
    x, y = _grid(n)
    r = np.hypot(x, y)
    rim = np.clip(1 - np.abs(r - 0.9) / 0.09, 0, 1) ** 1.2
    shine = np.clip(1 - np.hypot((x + 0.42) / 0.16, (y + 0.46) / 0.24), 0, 1) ** 0.7
    return _white(np.maximum.reduce([rim * 0.95, shine, 0.2 * _soft(r, 0.2, 0.9) * (r < 0.92), 0.08 * (r < 0.92)]))


# ---------------------------------------------------------------------------------------------------------------- stehende Bilder (32 Punkte, wie Minecraft)
def _cage(x, y):
    """Kerker: fünf Stäbe zwischen zwei Reifen, oben Spitzen."""
    bend = 1 - 0.18 * (abs(y - 14) / 14) ** 2
    for i, at in enumerate((-12, -6, 0, 6, 12)):
        if abs(x - at * bend) <= (1.1 if i % 2 else 1.4) and y < 27 + (3 - abs(x - at * bend) * 2.4):
            return _shade(GREY, 0.75 - 0.3 * (x - at * bend), int(x + 20), y, 5)
    if (3 <= y <= 5 or 21 <= y <= 23) and abs(x) <= 13:
        return _shade(GREY, 0.6 - 0.02 * x + (0.2 if y in (5, 23) else 0), int(x + 20), y, 8)
    return None


def _saw(x, y):
    """Obere Hälfte eines Zahnrads, das aus dem Boden fährt."""
    cx, cy = x, y + 1
    r, a = np.hypot(cx, cy), np.arctan2(cy, cx)
    edge = 15.4 if np.cos(a * 14) > -0.1 else 12.6
    if r > edge or y > 15:
        return None
    if r > 12.8:
        return _shade(GREY, 0.8, int(x + 20), y, 2)
    if 5.5 < r < 8.5 and abs(np.sin(a * 2.5)) > 0.35:
        return None
    return _shade(BRASS, 0.62 - 0.02 * x + 0.02 * y + (0.2 if abs(r - 12) < 0.7 else 0), int(x + 20), y, 3)


def _bloom(x, y):
    """Blüte auf kurzem Stiel, weit offen (färbbar)."""
    cx, cy = x, y - 17
    r, a = np.hypot(cx, cy * 1.12), np.arctan2(cy, cx)
    petal = 7.5 + 6.2 * abs(np.cos(a * 3))
    if r < 3.6:
        return _shade([(214, 170, 60), (244, 206, 92), (255, 232, 150)], 0.6 - 0.05 * cx, int(x + 20), y, 1)
    if r < petal:
        return _shade(PETAL, 0.35 + 0.55 * r / petal - 0.1 * (abs(np.cos(a * 3)) < 0.25), int(x + 20), y, 4)
    if y < 12 and abs(x - 1.2 * np.sin(y / 3)) < 1.5:
        return _shade([(96, 104, 92), (124, 134, 118)], 0.5, int(x + 20), y, 6)
    if y < 7 and 2 < abs(x) < 8 and abs(y - 2.5 - abs(x) * 0.35) < 1.6:
        return _shade([(96, 104, 92), (138, 148, 130)], 0.6, int(x + 20), y, 7)
    return None


def _hand(x, y):
    """Gerippte Hand, die aus dem Boden greift."""
    if y < 13:                                          # Elle und Speiche
        for at in (-2.6, 2.4):
            if abs(x - at) < 1.7:
                return _shade(BONE, 0.65 - 0.2 * (x - at), int(x + 20), y, 3)
        return None
    if y < 18:
        return _shade(BONE, 0.6 - 0.03 * x, int(x + 20), y, 4) if abs(x) < 6.2 - 0.3 * abs(y - 15) and (int(x + 20) % 3 or y > 16) else None
    for i, (at, lean, top) in enumerate(((-8.5, -0.42, 24), (-4.6, -0.18, 30), (-0.6, 0.0, 31), (3.4, 0.16, 30), (7.6, 0.4, 26))):
        mid = at * 0.72 + lean * (y - 18) + (0.9 if (y - 18) > 7 else 0) * (-1 if at > 0 else 1)
        if y < top and abs(x - mid) < (1.5 if (y - 18) % 5 < 1 else 1.05):
            return _shade(BONE, 0.72 - 0.2 * (x - mid), int(x + 20), y, 5 + i)
    return None


def _cocoon(x, y):
    """Kokon: gewickelte Fäden, zwischen denen man noch etwas ahnt."""
    half = 11.5 * np.sqrt(max(0.0, 1 - ((y - 15) / 17) ** 2))
    if abs(x) > half:
        return None
    thread = min((x * 0.8 + y * 1.4) % 6, (-x * 0.9 + y * 1.3) % 7)
    if thread < 1.6 or abs(x) > half - 1.6:
        return _shade(GREY, 0.8 - 0.03 * x, int(x + 20), y, 6)
    return (*GREY[1], 150)


def _ghost(x, y):
    """Schemen mit Kapuze, nach unten verweht."""
    top = y - 21
    half = 6.6 * np.sqrt(max(0.0, 1 - (max(top, 0) / 10) ** 2)) + (0 if top > 0 else min(5.5, -top * 0.42))
    wave = 1.4 * np.sin(y / 2.6 + x / 5)
    if abs(x + wave * (y < 14)) > half or y < 3 + 3 * np.sin(x * 1.1) + 2:
        return None
    if 20 <= y <= 23 and 1.6 < abs(x) < 4.6:
        return (255, 255, 255, 255)
    if 17 < y < 27 and abs(x) < 4.9:
        return (70, 70, 78, 235)
    c = _shade(GREY, 0.35 + 0.02 * y - 0.03 * x, int(x + 20), y, 2)
    return (*c[:3], int(min(235, 40 + y * 11)))


def _glass(x, y):
    """Sanduhr."""
    if y < 3 or y > 28:
        return _shade(BRASS, 0.6 - 0.03 * x + (0.2 if y in (2, 31) else 0), int(x + 20), y, 1) if abs(x) < 11 else None
    if abs(abs(x) - 9.5) < 1.1:
        return _shade(BRASS, 0.5, int(x + 20), y, 2)
    half = 1.1 + 7.2 * (abs(y - 15.5) / 12.5) ** 0.75
    if abs(x) > half:
        return None
    if abs(x) > half - 1.2:
        return (220, 236, 244, 230)
    sand = (y < 10 - abs(x) * 0.35) or (15 < y < 22 + abs(x) * 0.1) or abs(x) < 0.8
    return _shade([(206, 164, 92), (232, 196, 124), (248, 220, 156)], 0.6, int(x + 20), y, 3) if sand else (196, 220, 232, 90)


def _skull(x, y):
    """Schädel (färbbar)."""
    cx, cy = x, y - 18
    if y < 9:
        return _shade(GREY, 0.7 if int(x + 20) % 3 else 0.2, int(x + 20), y, 2) if abs(x) < 6 and y > 3 else None
    if (cx / 11.5) ** 2 + (cy / 11.5) ** 2 > 1 and not (y < 14 and abs(x) < 7.5):
        return None
    if (abs(x) - 5) ** 2 / 9.6 + (y - 17) ** 2 / 9 < 1 or (abs(x) < 1.6 and 10 < y < 14 - abs(x)):
        return (28, 26, 32, 255)
    return _shade(GREY, 0.66 - 0.03 * x + 0.02 * cy, int(x + 20), y, 7)


def _fin(x, y):
    """Rückenflosse eines Hais, um ihren Fuß Schaum."""
    if y < 4 and abs(x) < 14 and (y < 2.4 + 1.6 * np.sin(x * 0.9)):
        return (214, 236, 246, 235)
    lead, tail = -9 + y * 0.52, 8 - 3.2 * np.sin(np.clip(y / 26, 0, 1) * np.pi) + y * 0.16
    if y < 27 and lead <= x <= tail:
        return _shade(FIN, 0.75 - 0.045 * (x - lead), int(x + 20), y, 3)
    return None


def things() -> Image.Image:
    n, rng = 128, np.random.default_rng(23)
    made = {
        "web": _image(_web(n)), "cog": _image(_gear(n)), "dial": _image(_dial(n)), "slash": _image(_slash(n)), "glyph": _image(_glyph(n)), "ink": _image(_ink(n, rng)), "sphere": _image(_sphere(n)),
        "cage": _painted(n, _cage), "saw": _painted(n, _saw), "bloom": _painted(n, _bloom), "hand": _painted(n, _hand), "cocoon": _painted(n, _cocoon), "shade": _painted(n, _ghost),
        "glass": _painted(n, _glass), "skull": _painted(n, _skull), "fin": _painted(n, _fin),
    }
    sheet = Image.new("RGBA", (4 * n, 4 * n))
    for i, name in enumerate(THINGS):
        sheet.paste(made[name], (i % 4 * n, i // 4 * n))
    return sheet


def particles(ctx):
    folder = ctx.rp / "textures/kaw/particle"
    folder.mkdir(parents=True, exist_ok=True)
    ctx._make_room(folder / "hueter_shapes.png")
    things().save(folder / "hueter_shapes.png", optimize=True)
    for name in ("flat", "stand"):
        for suffix, material in (("", "particles_blend"), ("_glow", "particles_add")):
            ctx.write("rp", f"particles/hueter_{name}{suffix}.particle.json", {"format_version": "1.10.0", "particle_effect": {
                "description": {"identifier": f"{MOD}:hueter_{name}{suffix}", "basic_render_parameters": {"material": material, "texture": "textures/kaw/particle/hueter_shapes"}},
                "components": {"minecraft:emitter_rate_instant": {"num_particles": 1}, "minecraft:emitter_lifetime_once": {"active_time": 0.05}, **EFFECTS[name][1]}}})


# ---------------------------------------------------------------------------------------------------------------- Gesten und Haltungen
class Looks:
    """data/looks.js: Gestalten, Haltungen, Gesten – lesen, ergänzen, zurückschreiben."""

    def __init__(self, ctx):
        self.ctx, self.file = ctx, ctx.bp / "scripts/data/looks.js"
        self.text = self.file.read_text(encoding="utf-8")
        self.parts = {name: json.loads(re.search(rf"^export const {name} = (.*);$", self.text, re.M).group(1)) for name in ("POSES", "CLIPS")}

    def save(self):
        for name, value in self.parts.items():
            line = f"export const {name} = {json.dumps(value, separators=(',', ':'))};"
            self.text = re.sub(rf"^export const {name} = .*;$", lambda _: line, self.text, flags=re.M)
        self.ctx._make_room(self.file)
        self.file.write_text(self.text, encoding="utf-8")


def change(ctx, pack, path, fn):
    """Liest eine schon umgewandelte Datei, ändert sie und schreibt sie zurück."""
    file = (ctx.bp if pack == "bp" else ctx.rp) / path
    if not file.is_file():
        return ctx.warn(f"Hüter: {path} fehlt")
    value = json.loads(file.read_text(encoding="utf-8"))
    fn(value)
    ctx._make_room(file)
    file.write_text(json.dumps(value, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")


def gestures(ctx, looks) -> int:
    count = 0
    clips = looks.parts["CLIPS"]
    for name, (body, moves) in hueter_poses.GESTURES.items():
        def add(data, name=name, body=body, moves=moves):
            nonlocal count
            for clip, steps in moves.items():
                length = steps[-1][0]
                data["animations"][f"animation.kaw.{name}.{clip}"] = {
                    "animation_length": round(length / 20, 2), "anim_time_update": "query.anim_time + query.delta_time * query.property('kingdomsatwar:tempo')", "bones": body.clip(steps)}
                clips.setdefault(name, {})[clip] = length
                count += 1
        change(ctx, "rp", f"animations/{name}.animation.json", add)
    for name, width in hueter_poses.FALLS.items():
        def fall(data, name=name, width=width):
            data["animations"][f"animation.kaw.{name}.death"] = {"animation_length": 1.2, "loop": "hold_on_last_frame", "bones": hueter_poses.fall_over(24, width)}
            clips.setdefault(name, {})["death"] = 24
        change(ctx, "rp", f"animations/{name}.animation.json", fall)
    return count


#: Der Kopf folgt dem Blick (nicht LOOK: So heißt schon die Eigenschaft, die das Aussehen wählt)
GAZE = {"rotation": ["query.target_x_rotation * 0.6", "(query.target_y_rotation + variable.hals) * 0.8", 0]}


def number(value) -> float:
    """Zahl oder Formel zur Zeit 0 (die Ruhehaltungen atmen ein wenig: der Anteil fällt nicht ins Gewicht)."""
    if not isinstance(value, str):
        return float(value)
    text = re.sub(r"(query|variable)\.[a-z_]+(\([^)]*\))?", "0", value).replace("math.sin", "S").replace("math.cos", "C")
    return float(eval(text, {"__builtins__": {}}, {"S": lambda d: np.sin(np.radians(d)), "C": lambda d: np.cos(np.radians(d))}))


def frame(clip, second) -> dict:
    """Ein festgehaltenes Bild einer Bewegung: { Knochen: { rotation, position … } } mit festen Zahlen."""
    def at(channel):
        if not isinstance(channel, dict):
            return [number(v) for v in (channel if isinstance(channel, list) else [channel] * 3)]
        keys = sorted((float(k), [number(v) for v in (x if isinstance(x, list) else [x] * 3)]) for k, x in channel.items())
        before = [k for k in keys if k[0] <= second] or keys[:1]
        after = [k for k in keys if k[0] > second] or keys[-1:]
        (t0, a), (t1, b) = before[-1], after[0]
        f = 0 if t1 <= t0 else (second - t0) / (t1 - t0)
        return [round(p + (q - p) * f, 2) for p, q in zip(a, b)]
    return {bone: {kind: at(channel) for kind, channel in parts.items()} for bone, parts in clip["bones"].items()}


def bones_of(ctx, name, value) -> dict:
    if isinstance(value, dict):
        return {bone: GAZE if v == "look" else v for bone, v in value.items()}
    made = json.loads((ctx.rp / f"animations/{name}.animation.json").read_text(encoding="utf-8"))["animations"]
    if value[0] == "clip":
        return frame(made[f"animation.kaw.{name}.{value[1]}"], value[2])
    rest = frame(made[f"animation.kaw.{name}.idle"], 0)
    return {bone: {"rotation": [round(a - b, 2) for a, b in zip(turn, rest.get(bone, {}).get("rotation", [0, 0, 0]))]} for bone, turn in value[1].items()}


def stances(ctx, looks):
    """Neue Haltungen (ein Bit in kingdomsatwar:poses mehr) oder Zutaten zu vorhandenen."""
    poses = looks.parts["POSES"]
    for name, made in hueter_poses.STANCES.items():
        for stance, bones in made.items():
            bits = poses.setdefault(name, {})
            bits.setdefault(stance, len(bits))
            known = json.loads((ctx.rp / f"animations/{name}.animation.json").read_text(encoding="utf-8"))["animations"]
            clip = f"{stance}_look" if f"animation.kaw.{name}.{stance}" in known else stance       # Zutat zu einer vorhandenen Haltung
            bones = bones_of(ctx, name, bones)
            change(ctx, "rp", f"animations/{name}.animation.json", lambda d: d["animations"].update({f"animation.kaw.{name}.{clip}": {"loop": True, "bones": bones}}))

            def client(data, bit=bits[stance]):
                d = data["minecraft:client_entity"]["description"]
                d["animations"][clip] = f"animation.kaw.{name}.{clip}"
                poses_now = "query.property('kingdomsatwar:poses')"
                d["scripts"]["animate"].append({clip: f"math.mod(math.floor({poses_now} / {2 ** bit}), 2)" if bit else f"math.mod({poses_now}, 2)"})
            change(ctx, "rp", f"entity/{name}.entity.json", client)

            def server(data, top=2 ** len(bits) - 1):
                data["minecraft:entity"]["description"].setdefault("properties", {})["kingdomsatwar:poses"] = {"type": "int", "range": [0, top], "default": 0, "client_sync": True}
            change(ctx, "bp", f"entities/{name}.json", server)


#: Wer im Schlaf betet, kniet oder spielt: In Java ist das ihr „Angriff“ 1. Hier wird daraus die Haltung „dormant“ – sie bleibt, wer auch immer später kommt.
SLEEPERS = ["ignara", "phasmor", "sordin"]


def sleepers(ctx, looks):
    poses = looks.parts["POSES"]
    for name in SLEEPERS:
        bits = poses.setdefault(name, {})
        bit = bits.setdefault("dormant", len(bits))

        def client(data, bit=bit):
            animate = data["minecraft:client_entity"]["description"]["scripts"]["animate"]
            if not any(isinstance(entry, dict) and "attack_1" in entry for entry in animate):
                animate.append({"attack_1": f"math.mod(math.floor(query.property('kingdomsatwar:poses') / {2 ** bit}), 2)"})
        change(ctx, "rp", f"entity/{name}.entity.json", client)

        def server(data, top=2 ** len(bits) - 1):
            data["minecraft:entity"]["description"].setdefault("properties", {})["kingdomsatwar:poses"] = {"type": "int", "range": [0, top], "default": 0, "client_sync": True}
        change(ctx, "bp", f"entities/{name}.json", server)


# ---------------------------------------------------------------------------------------------------------------- Quetzaras Leib
def shifted(model, up, back) -> dict:
    """Schiebt ein Modell (Bildpunkte): Drehpunkte und Würfel wandern mit."""
    move = lambda p: [p[0], round(p[1] + up, 3), round(p[2] + back, 3)]
    for bone in model["bones"]:
        bone["pivot"] = move(bone.get("pivot", [0, 0, 0]))
        for cube in bone.get("cubes", []):
            cube["origin"] = move(cube["origin"])
            if "pivot" in cube:
                cube["pivot"] = move(cube["pivot"])
    return model


def serpent(ctx, name="quetzara", scale=1.5, head=(1.4, 1.3), far=1.15):
    """Umgewandelt stecken alle Glieder übereinander im Kopf. Hier wird daraus: der Boss selbst (sein Kopf, um dessen Mitte er sich dreht), ein Glied und ein
    Schwanz als Requisiten – das Script legt sie auf die Bahn des Kopfes – und der Kopf der abgestreiften Haut. `far`: vom Hals bis zur Kopfmitte (Blöcke)."""
    file = ctx.rp / f"entity/{name}.entity.json"
    if not file.is_file():
        return
    data = json.loads(file.read_text(encoding="utf-8"))
    d = data["minecraft:client_entity"]["description"]
    if "s1" not in d["geometry"]:
        return                                                      # schon zerlegt (Bau über einem fertigen Paket)
    models = json.loads((ctx.rp / f"models/entity/{name}.geo.json").read_text(encoding="utf-8"))
    shapes = {g["description"]["identifier"]: g for g in models["minecraft:geometry"]}

    def put(pack, path, value):
        out = (ctx.bp if pack == "bp" else ctx.rp) / path
        ctx._make_room(out)
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(value, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")

    bounds = {"visible_bounds_width": 6, "visible_bounds_height": 6, "visible_bounds_offset": [0, 1, 0]}
    skull = shifted(json.loads(json.dumps(shapes[d["geometry"]["default"]])), head[1] * 8 / scale, far * 16 / scale)
    skull["bones"][0]["pivot"] = [0, round(head[1] * 8 / scale, 3), 0]
    skull["description"].update(bounds)
    #: Rachen, Giftzähne, Federkranz und Schopf wie in Java (QuetzaraModel); die Federn liegen im Modell schon an
    comb = lambda k: f"variable.kamm * 70 + math.sin(query.life_time * 516 + {k * 97}) * (1.5 + 3.5 * variable.kamm)"
    face = {"jaw": {"rotation": ["variable.maul * 54", 0, 0]}, "fangs": {"rotation": ["(1 - math.min(1, variable.maul * 1.6)) * 80", 0, 0]},
            "crest": {"rotation": ["18 - 34 * variable.kamm + math.sin(query.life_time * 80) * 1.7", 0, 0]}, **{f"ruff_{k}": {"rotation": [comb(k), 0, 0]} for k in range(13)}}
    turn = {"root": {"rotation": PITCH}}
    ease = lambda v, p: f"variable.{v} = variable.{v} + (query.property('kingdomsatwar:{p}') - variable.{v}) * math.min(1, query.delta_time * 9);"

    def hide(part, state) -> str:
        """Ihre anderen Häute aus der Java-Mod: gehäutet mit leuchtenden Nähten (je durchsichtiger, desto heller), abgestreift durchscheinend."""
        load = lambda end: (lambda f: f and np.asarray(Image.open(f).convert("RGBA"), float))(ctx.source(f"assets/{MOD}/textures/entity/quetzara/quetzara{part}_{state}{end}.png"))
        skin, light = load(""), load("_glow")
        if light is not None:
            glow = light[..., 3] > 127
            skin[glow, :3], skin[glow, 3] = light[glow, :3], 8
        path = f"textures/kaw/entity/{name}{part}_{state}"
        out = ctx.rp / f"{path}.png"
        ctx._make_room(out)
        Image.fromarray(skin.astype(np.uint8), "RGBA").save(out)
        return path

    # der Boss: nur noch sein Kopf; gehäutet (Aussehen 1) glänzt er neu
    put("rp", f"models/entity/{name}.geo.json", {"format_version": models["format_version"], "minecraft:geometry": [skull]})
    textures = {layer: f"textures/kaw/entity/{name}_{layer}" for layer in ("s1", "s13")}
    for part in ("materials", "textures", "geometry"):
        d[part] = {"default": d[part]["default"]}
    d["textures"]["molted"] = hide("", "molted")
    d["render_controllers"] = d["render_controllers"][:1]
    controllers = json.loads((ctx.rp / f"render_controllers/{name}.render_controllers.json").read_text(encoding="utf-8"))
    own = controllers["render_controllers"][d["render_controllers"][0]]
    own["arrays"], own["textures"] = {"textures": {"Array.skins": ["Texture.default", "Texture.molted"]}}, [f"Array.skins[{LOOK}]"]
    controllers["render_controllers"] = {d["render_controllers"][0]: own}
    put("rp", f"render_controllers/{name}.render_controllers.json", controllers)
    d.setdefault("animations", {}).update({"q_richtung": f"animation.kaw.{name}.q_richtung", "q_gesicht": f"animation.kaw.{name}.q_gesicht"})
    scripts = d.setdefault("scripts", {})
    scripts.setdefault("animate", []).extend(["q_richtung", "q_gesicht"])
    scripts.setdefault("initialize", []).extend(["variable.maul = 0;", "variable.kamm = 0;"])
    scripts.setdefault("pre_animation", []).extend([ease("maul", "maul"), ease("kamm", "kamm")])
    put("rp", f"entity/{name}.entity.json", data)
    put("rp", f"animations/{name}.leib.animation.json", movements(name, {"q_richtung": ("1", turn), "q_gesicht": ("1", face)}))
    body = json.loads((ctx.bp / f"entities/{name}.json").read_text(encoding="utf-8"))
    props = body["minecraft:entity"]["description"].setdefault("properties", {})
    for key in ("maul", "kamm"):
        props[f"kingdomsatwar:{key}"] = {"type": "float", "range": [0.0, 1.0], "default": 0.0, "client_sync": True}
    props["kingdomsatwar:look"] = {"type": "int", "range": [0, 1], "default": 0, "client_sync": True}
    put("bp", f"entities/{name}.json", body)

    # Glied, Schwanz und die leere Haut (Aussehen 1: abgestreift; 2: nicht zu sehen – sie tarnt sich; 3: gehäutet)
    def limb(entity, skins, size, model, moves, grows):
        model["description"].update({"identifier": f"geometry.kaw.{entity}", **bounds})
        sized = f"{scale} * query.property('kingdomsatwar:size')" if grows else str(scale)
        put("rp", f"models/entity/{entity}.geo.json", {"format_version": "1.12.0", "minecraft:geometry": [model]})
        put("rp", f"render_controllers/{entity}.render_controllers.json", {"format_version": "1.8.0", "render_controllers": {f"controller.render.kaw.{entity}": {
            "arrays": {"textures": {"Array.skins": ["Texture.default", "Texture.shed", "Texture.default", "Texture.molted"]}, "materials": {"Array.stuff": ["Material.default", "Material.shed", "Material.default", "Material.default"]}},
            "geometry": "Geometry.default", "materials": [{"*": f"Array.stuff[{LOOK}]"}], "textures": [f"Array.skins[{LOOK}]"], "part_visibility": [{"*": f"{LOOK} != 2"}]}}})
        put("rp", f"animations/{entity}.animation.json", movements(entity, {"leib": ("1", moves)}))
        put("rp", f"entity/{entity}.entity.json", {"format_version": "1.10.0", "minecraft:client_entity": {"description": {
            "identifier": f"kingdomsatwar:{entity}", "min_engine_version": ENGINE, "materials": {"default": "entity_emissive_alpha", "shed": "entity_alphablend"}, "textures": skins, "geometry": {"default": f"geometry.kaw.{entity}"},
            "animations": {"leib": f"animation.kaw.{entity}.leib"}, "scripts": {"scale": sized, "animate": ["leib"], "initialize": ["variable.maul = 0.5;", "variable.kamm = 0;", "variable.takt = math.random(0, 360);"]},
            "render_controllers": [f"controller.render.kaw.{entity}"]}}})
        put("bp", f"entities/{entity}.json", puppet(entity, size, 1, 4, {"kingdomsatwar:size": {"type": "float", "range": [0.0, 2.0], "default": 1.0, "client_sync": True}}))

    middle = 0.6 * 16 / scale + 0.016                             # die Mitte des Leibs in die Mitte des Trefferkastens, wie klein das Glied auch ist
    lift = {"root": {"rotation": [PITCH[0], 0, "math.sin(query.life_time * 57 + variable.takt) * 3"], "position": [0, f"{rnd(middle)} / query.property('kingdomsatwar:size')", 0]}}
    sway = {f"tail{k}": {"rotation": [0, f"math.sin(query.life_time * 90 - {k * 40}) * {4 * k}", 0]} for k in (2, 3)}
    skins = lambda layer, part: {"default": layer, "shed": hide(part, "shed"), "molted": hide(part, "molted")}
    limb("schlangenglied", skins(textures["s1"], "_segment"), [1.2, 1.2], json.loads(json.dumps(shapes[f"geometry.kaw.{name}_s1"])), lift, True)
    limb("schlangenschwanz", skins(textures["s13"], "_tail"), [1.0, 1.2], json.loads(json.dumps(shapes[f"geometry.kaw.{name}_s13"])), {**lift, **sway}, True)
    limb("schlangenhaut", skins(d["textures"]["default"], ""), list(head), json.loads(json.dumps(skull)), {**turn, **face}, False)

    # Feder und Giftklumpen hängen umgewandelt schräg in der Luft: Die Spitze zeigt nach vorn und folgt der Bahn, die Feder dreht sich dabei
    for shot, roll in (("quetzara_feather", "query.life_time * 500"), ("venom_glob", 0)):
        path = f"models/entity/{shot}.geo.json"
        model = json.loads((ctx.rp / path).read_text(encoding="utf-8"))
        _, y, z = aligned(model, shot, shot, {"fly": [0, 0, -180]})
        put("rp", path, model)
        put("rp", f"animations/{shot}.flug.animation.json", movements(shot, {"flug": ("1", {"richtung": {"rotation": ["-query.target_x_rotation", YAW, 0], "position": [0, -y, -z]}, **({"rolle": {"rotation": [0, 0, roll]}} if roll else {})})}))
        look = json.loads((ctx.rp / f"entity/{shot}.entity.json").read_text(encoding="utf-8"))
        spec = look["minecraft:client_entity"]["description"]
        spec.setdefault("animations", {})["flug"] = f"animation.kaw.{shot}.flug"
        spec.setdefault("scripts", {}).setdefault("animate", []).append("flug")
        put("rp", f"entity/{shot}.entity.json", look)


def gladiator(ctx, name="ventor"):
    """Was Ventor geworfen hat, fehlt ihm in der Hand (Eigenschaft hands: 1 der Dreizack, 2 das Netz)."""
    hands = "query.property('kingdomsatwar:hands')"

    def body(data):
        data["minecraft:entity"]["description"].setdefault("properties", {})["kingdomsatwar:hands"] = {"type": "int", "range": [0, 3], "default": 0, "client_sync": True}

    def face(data):
        data["render_controllers"][f"controller.render.kaw.{name}"]["part_visibility"] = [{"*": True}, {"trident": f"math.mod({hands}, 2) == 0"}, {"net*": f"{hands} < 2"}]
    change(ctx, "bp", f"entities/{name}.json", body)
    change(ctx, "rp", f"render_controllers/{name}.render_controllers.json", face)


# ---------------------------------------------------------------------------------------------------------------- Kuno zu Pferd und zu Fuß
def box(u, v, corner, size, grow, pivot, scale=2) -> dict:
    """Ein Kasten wie in Java (texOffs, addBox, CubeDeformation) an einem Drehpunkt; das Bild ist doppelt so groß wie in Java."""
    (x, y, z), (w, h, d) = corner, size
    face = lambda a, b, c, e: {"uv": [a * scale, b * scale], "uv_size": [c * scale, e * scale]}
    return {"origin": [round(pivot[0] + x - grow[0], 3), round(pivot[1] - y - h - grow[1], 3), round(pivot[2] + z - grow[2], 3)],
            "size": [round(w + 2 * grow[0], 3), round(h + 2 * grow[1], 3), round(d + 2 * grow[2], 3)],
            "uv": {"north": face(u + d, v + d, w, h), "south": face(u + 2 * d + w, v + d, w, h), "east": face(u, v + d, d, h), "west": face(u + d + w, v + d, d, h),
                   "up": face(u + d, v, w, d), "down": face(u + d + w, v + d, w, -d)}}


def knight(ctx):
    """Aufgezeichnet wurde Kuno zu Pferd. Zu Fuß (Haltung „mounted“, dort heißt es umgekehrt) verschwinden Pferd und Lanze, und er hält seinen Streitkolben;
    die Gesten zu Fuß bringen den Abstand zum Sattel schon mit, darum wird er dort abgezogen."""
    name = "robber_knight"

    def mace(data):
        bones = data["minecraft:geometry"][0]["bones"]
        hand = next(b for b in bones if b["name"] == "lance")
        at = hand["pivot"]
        small = lambda u, x, y, z, g: box(u, 128, (x, y, z), (2, 2, 2), g, at)
        bones.append({"name": "mace", "parent": "hand_r", "pivot": at, "rotation": hand["rotation"], "cubes": [
            box(88, 70, (-1, -9, -1), (2, 13, 2), (-0.25, 0, -0.25), at), box(88, 87, (-2.5, -14.7, -2.5), (5, 6, 5), (-0.3, -0.3, -0.3), at),
            small(83, -1, -12.9, -3.85, (-0.45, -0.3, -0.35)), small(92, -1, -12.9, 1.85, (-0.45, -0.3, -0.35)), small(101, -3.85, -12.9, -1, (-0.35, -0.3, -0.45)),
            small(110, 1.85, -12.9, -1, (-0.35, -0.3, -0.45)), small(119, -1, -16.1, -1, (-0.45, -0.3, -0.45))]})

    def moves(data):
        made = data["animations"]
        base = frame(made[f"animation.kaw.{name}.mounted"], 0)
        foot = "math.mod(query.property('kingdomsatwar:poses'), 2)"
        made[f"animation.kaw.{name}.waffen"] = {"loop": True, "bones": {"horse": {"scale": f"1 - {foot}"}, "lance": {"scale": f"1 - {foot}"}, "mace": {"scale": foot}}}
        less = lambda value, bone, kind: [round(number(v) - b, 3) for v, b in zip(value if isinstance(value, list) else [value] * 3, base[bone].get(kind, [0, 0, 0]))]
        for number_, since in ((11, 0), (12, 0), (13, 0), (14, 0), (10, 1.0)):
            clip = made[f"animation.kaw.{name}.attack_{number_}"]
            for bone in base:
                for kind in base[bone]:
                    channel = clip["bones"].get(bone, {}).get(kind)
                    if channel is None:
                        channel = [0, 0, 0]
                    if not isinstance(channel, dict):
                        channel = {"0": channel}
                    if since:                          # vom Sattel gestürzt: Ab diesem Augenblick gilt die Haltung zu Fuß
                        edge = frame({"bones": {bone: {kind: channel}}}, since)[bone][kind]
                        channel = {**{t: v for t, v in channel.items() if float(t) < since}, f"{since - 0.01:.2f}": edge, f"{since:.2f}": less(edge, bone, kind),
                                   **{t: less(v, bone, kind) for t, v in channel.items() if float(t) > since}}
                    else:
                        channel = {t: less(v, bone, kind) for t, v in channel.items()}
                    clip["bones"].setdefault(bone, {})[kind] = channel

    def client(data):
        d = data["minecraft:client_entity"]["description"]
        d["animations"]["waffen"] = f"animation.kaw.{name}.waffen"
        d["scripts"]["animate"].append("waffen")
    change(ctx, "rp", f"models/entity/{name}.geo.json", mace)
    change(ctx, "rp", f"animations/{name}.animation.json", moves)
    change(ctx, "rp", f"entity/{name}.entity.json", client)


def steps(ctx):
    """Der Gruftkönig saß beim Aufzeichnen, der Runenwächter stand still: Beim Gehen fehlten ihm die Beine, dem anderen die Arme."""
    def king(data):
        swing = lambda sign: {"rotation": [f"{sign}80.2 * math.cos(query.anim_time * 38.17)", 0, 0]}
        data["animations"]["animation.kaw.crypt_king.walk"]["bones"].update({"rightLeg": swing(""), "leftLeg": swing("-")})

    def warden(data):
        bones = data["animations"]["animation.kaw.rune_warden.walk"]["bones"]
        for arm, leg in (("rightArm", "leftLeg"), ("leftArm", "rightLeg")):
            turn = bones[leg]["rotation"]
            bones[arm] = {"rotation": {t: [round(v[0] * 0.75, 1), 0, 0] for t, v in turn.items()}}
    change(ctx, "rp", "animations/crypt_king.animation.json", king)
    change(ctx, "rp", "animations/rune_warden.animation.json", warden)


# ---------------------------------------------------------------------------------------------------------------- Schlaf und Wunden
def eyelid(ctx, name="cyclops"):
    """Das Lid des Zyklopen (CyclopsGeometry): Im Schlaf und geblendet ist es zu, sonst blinzelt er."""
    def model(data):
        shape = data["minecraft:geometry"][0]
        side = lambda u, v, w, h: {"uv": [u, v], "uv_size": [w, h]}
        shape["bones"].append({"name": "eyelid", "parent": "head", "pivot": [0, 58.1, -9.05], "cubes": [{"origin": [-3.95, 52.9, -9.4], "size": [7.9, 5.2, 0.6], "uv": {
            "north": side(282, 210, 16, 12), "south": side(300, 210, 16, 12), "east": side(280, 210, 2, 12), "west": side(298, 210, 2, 12), "up": side(282, 208, 16, 2), "down": side(298, 210, 16, -2)}}]})

    def client(data):
        d = data["minecraft:client_entity"]["description"]
        d["animations"]["lid"] = f"animation.kaw.{name}.lid"
        d["scripts"]["initialize"].append("variable.lid = 0;")
        # (Haltung „sit“: Er ist aufgestanden; „blind“: Er hält sich das Auge)
        d["scripts"]["pre_animation"].append("t.zu = !math.mod(math.floor(variable.poses / 2), 2) || math.mod(variable.poses, 2) || math.mod(query.life_time, 4.7) < 0.2; variable.lid = variable.lid + (t.zu - variable.lid) * math.min(1, query.delta_time * 14);")
        d["scripts"]["animate"].append("lid")
    change(ctx, "rp", f"models/entity/{name}.geo.json", model)
    change(ctx, "rp", f"animations/{name}.animation.json", lambda d: d["animations"].update({f"animation.kaw.{name}.lid": {"loop": True, "bones": {"eyelid": {"scale": [1, "variable.lid", 1]}}}}))
    change(ctx, "rp", f"entity/{name}.entity.json", client)


def runes(ctx, name="rune_warden"):
    """Der Runenwächter (RuneWardenRenderer): Wach glimmen seine Runen, im Schlaf sind sie erloschen; unter drei Vierteln, der Hälfte und einem Viertel zeigt er Risse."""
    figure = Figure(ctx, name)
    glow = ctx.source(f"assets/{MOD}/textures/entity/iron_golem/runenwaechter_glow.png")
    if not figure.ready or glow is None:
        return ctx.warn(f"Hüter: Runen für {name} fehlen")
    cracks = [ctx.copy_texture(f"entity/iron_golem/risse_{level}", f"entity/iron_golem_risse/{level}") for level in RISSE]
    share = "query.health / math.max(query.max_health, 1)"
    figure.layer("risse", cracks, index=f"math.clamp(math.floor({share} * 4), 0, 2)", when=f"{share} < 0.75")
    light = np.asarray(Image.open(glow).convert("RGBA")).astype(np.uint16)
    paths = []
    for i, strength in enumerate(FLICKER):
        dim = light.copy()
        dim[..., 3] = (dim[..., 3] * strength + 0.5).astype(np.uint16)
        paths.append(put(ctx, f"textures/kaw/entity/rune_warden_runen/{i}", Image.fromarray(dim.astype(np.uint8), "RGBA")))
    figure.look["materials"]["runen"] = "entity_alphablend"
    figure.before("variable.glut = math.clamp(math.floor(1.9 + 1.2 * math.sin(query.life_time * 241) + 0.5 * math.sin(query.life_time * 1490 + 40)), 0, 3);")
    figure.layer("runen", paths, material="runen", index="variable.glut", when="math.mod(query.property('kingdomsatwar:poses'), 2)", ignore_lighting=True)
    figure.save()


#: Wie hell ein Hüter im Schlaf noch leuchtet (Anteil; `glow` in seinem Renderer)
DOZING = {"stone_keeper": 0.16, "sea_witch": 0.35, "hour_warden": 0.18, "soul_shepherd": 0.32}


def dozing(ctx, looks):
    """Schlafende Hüter leuchten kaum: ein zweites Bild, in dem die leuchtenden Stellen matt sind (je deckender, desto weniger leuchten sie)."""
    for name, share in DOZING.items():
        picture, bit = ctx.rp / f"textures/kaw/entity/{name}.png", looks.parts["POSES"].get(name, {}).get("dormant")
        if bit is None or not picture.is_file():
            ctx.warn(f"Hüter: {name} hat kein Bild für den Schlaf")
            continue
        image = np.asarray(Image.open(picture).convert("RGBA")).copy()
        alpha = image[..., 3].astype(np.float32)
        image[..., 3] = np.where((alpha > 0) & (alpha < 255), np.round(255 - (255 - alpha) * share), alpha).astype(np.uint8)
        path = put(ctx, f"textures/kaw/entity/{name}_schlaf", Image.fromarray(image, "RGBA"))

        def client(data):
            data["minecraft:client_entity"]["description"]["textures"]["schlaf"] = path

        def controller(data):
            draws = data["render_controllers"][f"controller.render.kaw.{name}"]
            draws["arrays"] = {"textures": {"Array.schlaf": ["Texture.default", "Texture.schlaf"]}}
            draws["textures"] = [f"Array.schlaf[math.mod(math.floor(query.property('kingdomsatwar:poses') / {2 ** bit}), 2)]"]
        change(ctx, "rp", f"entity/{name}.entity.json", client)
        change(ctx, "rp", f"render_controllers/{name}.render_controllers.json", controller)


# ---------------------------------------------------------------------------------------------------------------- Uhrwerk, Pendel, Zahnrad, Würfel
def always(ctx, name, clip, value):
    """Eine Bewegung, die immer läuft."""
    def client(data):
        d = data["minecraft:client_entity"]["description"]
        d.setdefault("animations", {})[clip] = f"animation.kaw.{name}.{clip}"
        d.setdefault("scripts", {}).setdefault("animate", []).append(clip)
    change(ctx, "rp", f"entity/{name}.entity.json", client)
    file = f"animations/{name}.animation.json"
    if (ctx.rp / file).is_file():
        change(ctx, "rp", file, lambda d: d["animations"].update({f"animation.kaw.{name}.{clip}": value}))
    else:
        ctx.write("rp", file, {"format_version": "1.8.0", "animations": {f"animation.kaw.{name}.{clip}": value}})


def clockwork(ctx, looks):
    """Zahnräder und Zeiger des Stundenwächters laufen, im Zorn schneller; schläft er, stehen sie. Nach sechs Minuten ist jedes Rad ganz herum."""
    bits, poses = looks.parts["POSES"]["hour_warden"], "query.property('kingdomsatwar:poses')"
    on = lambda name: f"math.mod(math.floor({poses} / {2 ** bits[name]}), 2)"
    turn = lambda speed, axis: {"rotation": [f"{speed} * query.anim_time" if i == axis else 0 for i in range(3)]}
    always(ctx, "hour_warden", "uhrwerk", {
        "loop": True, "animation_length": 360, "anim_time_update": f"query.anim_time + query.delta_time * (1 - {on('dormant')}) * (1 + 0.75 * {on('enraged')})",
        "bones": {"gear_big": turn(80, 2), "gear_small": turn(-144, 2), "pgear_l": turn(64, 0), "pgear_r": turn(-64, 0), "knee_gear_l": turn(112, 2), "knee_gear_r": turn(-112, 2),
                  **{f"orbit_{i}": turn(96 + 24 * i, 2) for i in range(3)}, "hand_minute": turn(12, 2), "hand_hour": turn(1, 2), "pendulum": {"rotation": [0, 0, "20 * math.sin(query.anim_time * 160)"]}}})


def gear(ctx):
    """Das Zahnrad rollt vorwärts (Halbmesser 0,65 Blöcke, 0,55 Blöcke je Tick)."""
    always(ctx, "clock_gear", "rollen", {"loop": True, "bones": {"gear": {"rotation": ["math.mod(query.life_time * 970, 360)", 0, 0]}}})


HANG, HALF, SWINGS, LONG, WIDE = 26, 20, 3, 14.0, 52          # wie in bp/scripts/boss/hueter/warden.js


def faces(cube) -> dict:
    """Kastenabwicklung als einzelne Flächen (nur so lässt sich ein Teil vergrößern)."""
    if isinstance(cube["uv"], dict):
        return cube["uv"]
    (u, v), (w, h, d) = cube["uv"], cube["size"]
    face = lambda a, b, c, e: {"uv": [a, b], "uv_size": [c, e]}
    return {"north": face(u + d, v + d, w, h), "south": face(u + 2 * d + w, v + d, w, h), "east": face(u, v + d, d, h), "west": face(u + d + w, v + d, d, h), "up": face(u + d, v, w, d),
            "down": face(u + d + w, v + d, w, -d)}


def pendulum(ctx):
    """In Java wird das Pendel aus vielen Stücken gezeichnet: das Lager, dreizehn Stangen, die Klinge anderthalbmal so groß. Hier ist es ein einziges Modell;
    es fährt aus dem Lager herab, schwingt und zieht sich wieder hinauf."""
    file = "models/entity/clock_pendulum.geo.json"

    def build(data):
        parts = {b["name"]: b for b in data["minecraft:geometry"][1]["bones"]}
        head = {**data["minecraft:geometry"][0]["description"], "visible_bounds_width": 32, "visible_bounds_height": 34, "visible_bounds_offset": [0, -7, 0]}

        def put(cube, down=0.0, big=1.0):
            return {"origin": [rnd(v * big - (down if i == 1 else 0), 3) for i, v in enumerate(cube["origin"])], "size": [rnd(v * big, 3) for v in cube["size"]], "uv": faces(cube)}
        low, big = (LONG - 1.3) * 16, 1.5
        # (aufgezeichnet wurde es quer zum Blick des Wesens gedreht; hier schwingt es genau in dessen Blickrichtung, zuerst von vorn nach hinten)
        bones = [{"name": "arm", "pivot": [0, 0, 0]},
                 {"name": "cap", "parent": "arm", "pivot": [0, 0, 0], "cubes": [put(c) for c in parts["cap"]["cubes"]]},
                 {"name": "rod", "parent": "arm", "pivot": [0, 0, 0], "cubes": [put(c, 16.0 * i) for i in range(13) for c in parts["rod"]["cubes"]]}]
        for name, part in parts.items():
            if name.startswith("blade"):
                bone = {"name": name, "parent": "arm" if name == "blade" else "blade", "pivot": [rnd(v * big - (low if i == 1 else 0), 3) for i, v in enumerate(part["pivot"])],
                        "cubes": [put(c, low, big) for c in part["cubes"]]}
                bones.append({**bone, "rotation": part["rotation"]} if "rotation" in part else bone)
        data["minecraft:geometry"] = [{"description": {**head, "identifier": "geometry.kaw.clock_pendulum"}, "bones": bones}]

    def client(data):
        data["minecraft:client_entity"]["description"].update({
            "materials": {"default": "entity_emissive_alpha"}, "textures": {"default": "textures/kaw/entity/clock_pendulum"}, "geometry": {"default": "geometry.kaw.clock_pendulum"},
            "render_controllers": ["controller.render.kaw.clock_pendulum"]})
    change(ctx, "rp", file, build)
    change(ctx, "rp", "entity/clock_pendulum.entity.json", client)
    change(ctx, "rp", "render_controllers/clock_pendulum.render_controllers.json", lambda d: d.update({"render_controllers": {k: v for k, v in d["render_controllers"].items() if k.endswith("clock_pendulum")}}))
    # Zeit in Ticks seit dem Erscheinen; der Winkel ist derselbe, mit dem das Script trifft
    at, end = "query.life_time * 20", HANG + HALF * SWINGS
    swing = f"{WIDE} * math.cos(math.clamp({at} - {HANG}, 0, {HALF * SWINGS}) * {180 / HALF:g})"
    out = f"math.min(math.clamp({at} / 12, 0, 1), 1 - math.clamp(({at} - {end}) / 10, 0, 1))"
    always(ctx, "clock_pendulum", "schwung", {"loop": True, "bones": {"arm": {"rotation": [f"-({swing})", 0, 0], "scale": [1, out, 1]}, "cap": {"rotation": [f"2 * ({swing})", 0, 0]}}})


def die(ctx):
    """Manuels Zwanzigseiter wirbelt im Flug um alle Achsen; liegt er (Eigenschaft „lies“), zittert er und schwillt an."""
    lies = "query.property('kingdomsatwar:lies')"
    spin = lambda speed, shake: f"{lies} ? ({shake} * math.clamp(variable.liegt * 2.5 - 1, 0, 1)) : math.mod(query.life_time * {speed}, 360)"
    always(ctx, "master_die", "wurf", {"loop": True, "bones": {"die": {
        "rotation": [spin(630, "7 * math.sin(query.life_time * 3550)"), f"{lies} ? 0 : math.mod(query.life_time * 424, 360)", spin(241, "7 * math.cos(query.life_time * 3090)")],
        "scale": "1.5 * (1 + 0.18 * math.clamp(variable.liegt * 2.5 - 1, 0, 1))"}}})

    def client(data):
        scripts = data["minecraft:client_entity"]["description"]["scripts"]
        scripts["initialize"] = ["variable.liegt = 0;"]
        scripts["pre_animation"] = [f"variable.liegt = {lies} ? variable.liegt + query.delta_time : 0;"]

    def server(data):
        data["minecraft:entity"]["description"].setdefault("properties", {})["kingdomsatwar:lies"] = {"type": "bool", "default": False, "client_sync": True}
    change(ctx, "rp", "entity/master_die.entity.json", client)
    change(ctx, "bp", "entities/master_die.json", server)


def master(ctx, looks):
    """Manuel: Sein Spielleiterschirm fehlte (beim Aufzeichnen war er unsichtbar), und er winkt nur vor dem Schlund jemanden heran – nicht mitten im Kampf."""
    name = "dungeon_master"
    bits = looks.parts["POSES"][name]
    for stance in ("gate", "waits", "screen"):
        bits.setdefault(stance, len(bits))
    poses = "query.property('kingdomsatwar:poses')"
    on = lambda stance: f"math.mod(math.floor({poses} / {2 ** bits[stance]}), 2)"

    def screen(data):
        bones, thin = data["minecraft:geometry"][0]["bones"], (0, 0, -0.2)
        at = [0, 0, -10]
        bones.append({"name": "screen", "parent": "root", "pivot": at, "cubes": [box(54, 0, (-5.5, -16, -0.2), (11, 16, 1), thin, at)]})
        for side, u, x, corner in (("left", 79, 5.5, 0), ("right", 100, -5.5, -9)):
            hinge = [x, 0, -10]
            bones.append({"name": f"screen_{side}", "parent": "screen", "pivot": hinge, "rotation": [0, -38 if side == "left" else 38, 0], "cubes": [box(u, 0, (corner, -16, -0.2), (9, 16, 1), thin, hinge)]})

    def moves(data):
        made = data["animations"]
        idle = made[f"animation.kaw.{name}.idle"]["bones"]
        arm, fore = [-32, 0, 22], [-30, 0, 0]
        less = lambda channel, base: {t: [rnd(a - b, 2) for a, b in zip(v, base)] for t, v in channel.items()}
        made[f"animation.kaw.{name}.gate"] = {"loop": True, "animation_length": made[f"animation.kaw.{name}.idle"]["animation_length"], "bones": {
            "rightArm": {"rotation": less(idle["rightArm"]["rotation"], arm)}, "right_forearm": {"rotation": less(idle["right_forearm"]["rotation"], fore)}}}
        idle["rightArm"]["rotation"], idle["right_forearm"]["rotation"] = ["-32 + 4 * math.sin(query.life_time * 91.7)", 0, 22], fore
        # er wartet: die Hand am Kinn
        made[f"animation.kaw.{name}.waits"] = {"loop": True, "bones": {"rightArm": {"rotation": [-32, 0, -52]}, "right_forearm": {"rotation": ["-64 + 6 * math.sin(query.life_time * 252)", 0, 0]}}}
        # sein Tod: Er sinkt in die Knie, verneigt sich, der Würfel fällt zu Boden
        fall = lambda *value: {"0": [0, 0, 0], "2.35": list(value)}
        made[f"animation.kaw.{name}.death"] = {"animation_length": 3.5, "loop": "hold_on_last_frame", "bones": {
            "rightArm": {"rotation": fall(44, 0, -8)}, "right_forearm": {"rotation": fall(22, 0, 0)}, "leftArm": {"rotation": fall(36, 0, -20)}, "left_forearm": {"rotation": fall(28, 0, 0)},
            "chest": {"rotation": fall(27, 0, 0)}, "head": {"rotation": fall(24, 0, 0)}, "body": {"position": fall(0, -5, 0)}, "cape": {"rotation": fall(8, 0, 0)},
            "die": {"position": {"0": [0, 0, 0], "0.5": [0, 1, 0], "1.1": [0, -23, 0], "1.3": [0, -19, 0], "1.5": [0, -24, 0]}},
            "book": {"scale": {"0": [1, 1, 1], "1.35": [1, 1, 1], "1.4": [0, 0, 0]}}}}

    def client(data):
        d = data["minecraft:client_entity"]["description"]
        for stance in ("gate", "waits"):
            d["animations"][stance] = f"animation.kaw.{name}.{stance}"
            d["scripts"]["animate"].append({stance: on(stance)})

    def controller(data):
        for rc in data["render_controllers"].values():
            rc.setdefault("part_visibility", [{"*": True}]).append({"screen*": on("screen")})

    def server(data):
        data["minecraft:entity"]["description"]["properties"]["kingdomsatwar:poses"]["range"] = [0, 2 ** len(bits) - 1]
    change(ctx, "rp", f"models/entity/{name}.geo.json", screen)
    change(ctx, "rp", f"animations/{name}.animation.json", moves)
    change(ctx, "rp", f"entity/{name}.entity.json", client)
    change(ctx, "rp", f"render_controllers/{name}.render_controllers.json", controller)
    change(ctx, "bp", f"entities/{name}.json", server)
    looks.parts["CLIPS"].setdefault(name, {})["death"] = 70


def run(ctx):
    particles(ctx)
    looks = Looks(ctx)
    count = gestures(ctx, looks)
    stances(ctx, looks)
    sleepers(ctx, looks)
    steps(ctx)
    eyelid(ctx)
    runes(ctx)
    dozing(ctx, looks)
    knight(ctx)
    clockwork(ctx, looks)
    gear(ctx)
    pendulum(ctx)
    die(ctx)
    serpent(ctx)
    gladiator(ctx)
    master(ctx, looks)
    looks.save()
    ctx.report(f"{len(THINGS)} Bilder, {count} Gesten von Hand")
