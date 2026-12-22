"""Hüter und Mini-Bosse: was sie über das Gerüst der Bosse hinaus brauchen (Schritt „hueter“, nach „bosses“).

- Bilder für ihre Künste (Netz, Kerker, Zahnrad, Blüte, Knochenhand …): Teilchen kingdomsatwar:hueter_flat und …_stand (auch …_glow), 4 × 4 Felder.
  Die Reihenfolge steht auch in bp/scripts/boss/hueter/tools.js (THINGS).
- Gesten von Hand (hueter_poses.py) für alle, die in Java keine haben, und ein Umfallen beim Tod. Sie kommen in rp/animations/<name>.animation.json und mit
  ihrer Dauer in scripts/data/looks.js (CLIPS) – dort sucht sie `boss.gesture("hieb")`.
- Haltungen, die beim Umwandeln fehlten (POSES), etwa das Aufstehen des Gruftkönigs."""
import json
import re

import numpy as np
from PIL import Image

from . import hueter_poses
from .bossart import _grid, _image, _painted, _shade, _soft, _tint, _white, EFFECTS
from .common import MOD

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


LOOK = {"rotation": ["query.target_x_rotation * 0.6", "(query.target_y_rotation + variable.hals) * 0.8", 0]}


def stances(ctx, looks):
    """Neue Haltungen (ein Bit in kingdomsatwar:poses mehr) oder Zutaten zu vorhandenen."""
    poses = looks.parts["POSES"]
    for name, made in hueter_poses.STANCES.items():
        for stance, bones in made.items():
            bits = poses.setdefault(name, {})
            fresh = stance not in bits
            if fresh:
                bits[stance] = len(bits)
            clip = stance if fresh else f"{stance}_look"
            bones = {bone: LOOK if value == "look" else value for bone, value in bones.items()}
            change(ctx, "rp", f"animations/{name}.animation.json", lambda d: d["animations"].update({f"animation.kaw.{name}.{clip}": {"loop": True, "bones": bones}}))

            def client(data, bit=bits[stance]):
                d = data["minecraft:client_entity"]["description"]
                d["animations"][clip] = f"animation.kaw.{name}.{clip}"
                poses_now = "query.property('kingdomsatwar:poses')"
                d["scripts"]["animate"].append({clip: f"math.mod(math.floor({poses_now} / {2 ** bit}), 2)" if bit else f"math.mod({poses_now}, 2)"})
            change(ctx, "rp", f"entity/{name}.entity.json", client)
            if fresh:
                def server(data, top=2 ** len(bits) - 1):
                    data["minecraft:entity"]["description"].setdefault("properties", {})["kingdomsatwar:poses"] = {"type": "int", "range": [0, top], "default": 0, "client_sync": True}
                change(ctx, "bp", f"entities/{name}.json", server)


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


def run(ctx):
    particles(ctx)
    looks = Looks(ctx)
    count = gestures(ctx, looks)
    stances(ctx, looks)
    steps(ctx)
    looks.save()
    ctx.report(f"{len(THINGS)} Bilder, {count} Gesten von Hand")
