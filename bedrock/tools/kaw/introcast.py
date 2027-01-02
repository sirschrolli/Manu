"""Was das Intro zu sehen gibt (Schritt „introcast“, nach allen Wesen): die Darsteller – stille Abbilder der sechs Drachen, Nyxars und des Heeres, ohne
Willen, ohne Schwere, unverwundbar – und das Licht der Geschichte: das Siegel, seine Risse, Strahlen, Lichtsäulen, die Säule der Dunkelheit.

Die Darsteller heißen kingdomsatwar:vision_<name> und benutzen Modelle, Bilder und Bewegungen ihrer Vorbilder; nur ihr Verhalten ist leer. So merkt keines
der anderen Themen etwas von ihnen (kein Boss erwacht, kein Soldat sucht einen Herrn). Sie werden nie gespeichert (minecraft:transient)."""
from __future__ import annotations

import json
import re

import numpy as np
from PIL import Image

from .common import MOD

STEP = 82
DRAGONS = [f"{element}_dragon_boss" for element in ("fire", "ice", "lightning", "nature", "earth", "water", "shadow")]
SOLDIERS = ["captain", "knight", "swordsman", "archer"]
V, AGE, LIFE = "variable.", "variable.particle_age", "variable.particle_lifetime"
PART = f"({AGE} / {LIFE})"
#: blendet in `rise` Sekunden ein und in `sink` Sekunden aus
SEEN = f"math.clamp({AGE} / math.max({V}rise, 0.01), 0, 1) * math.clamp(({LIFE} - {AGE}) / math.max({V}sink, 0.01), 0, 1)"


def read(path) -> dict:
    return json.loads(re.sub(r"(?m)^\s*//.*$", "", path.read_text(encoding="utf-8")))


# ------------------------------------------------------------------------------------------------------------------ Darsteller
def cast(ctx) -> int:
    made = 0
    for name in DRAGONS + SOLDIERS:
        look, body = ctx.rp / f"entity/{name}.entity.json", ctx.bp / f"entities/{name}.json"
        if not look.is_file() or not body.is_file():
            ctx.warn(f"Darsteller {name}: Vorbild fehlt")
            continue
        client, server = read(look), read(body)
        shown = client["minecraft:client_entity"]["description"]
        shown["identifier"] = f"{MOD}:vision_{name}"
        shown.pop("spawn_egg", None)
        # auch am Bildrand bewegen sie sich weiter – die Kamera schneidet hart, und keiner soll dann aus der Starre erwachen
        scripts = shown.setdefault("scripts", {})
        scripts["should_update_bones_and_effects_offscreen"] = True
        # nur wer zusieht, sieht sie: Für alle anderen setzt story/intro/cast.js diese Eigenschaft (in Java gibt es sie allein auf dem Bildschirm des Zuschauers)
        scripts["scale"] = f"query.property('{MOD}:unseen') ? 0 : ({scripts.get('scale', '1')})"
        ctx.write("rp", f"entity/vision_{name}.entity.json", client)
        old = server["minecraft:entity"]
        dragon = name in DRAGONS
        parts = {
            "minecraft:type_family": {"family": ["kaw_vision"]},
            "minecraft:collision_box": old["components"].get("minecraft:collision_box", {"width": 0.6, "height": 1.8}),
            "minecraft:health": {"value": 1000, "max": 1000},
            "minecraft:movement": {"value": 0.2},
            "minecraft:knockback_resistance": {"value": 1.0, "max": 1.0},
            "minecraft:fire_immune": {},
            "minecraft:breathable": {"total_supply": 15, "suffocate_time": 0, "breathes_water": True, "breathes_air": True},
            "minecraft:damage_sensor": {"triggers": [{"cause": "all", "deals_damage": "no"}]},
            "minecraft:physics": {"has_gravity": not dragon, "has_collision": not dragon},
            "minecraft:body_rotation_always_follows_head": {},
            "minecraft:conditional_bandwidth_optimization": {"default_values": {"max_optimized_distance": 400.0, "max_dropped_ticks": 0, "use_motion_prediction_hints": True}},
            "minecraft:transient": {},
        }
        if not dragon and "minecraft:equipment" in old["components"]:
            parts["minecraft:equipment"] = old["components"]["minecraft:equipment"]
        ctx.write("bp", f"entities/vision_{name}.json", {"format_version": server["format_version"], "minecraft:entity": {
            "description": {"identifier": f"{MOD}:vision_{name}", "is_spawnable": False, "is_summonable": True,
                            "properties": {**old["description"].get("properties", {}), f"{MOD}:unseen": {"type": "bool", "default": False, "client_sync": True}}},
            "components": parts}})
        made += 1
    return made


# ------------------------------------------------------------------------------------------------------------------ Bilder
def grid(w: int, h: int | None = None):
    h = h or w
    y, x = np.mgrid[0:h, 0:w]
    return (x + 0.5) / w * 2 - 1, (y + 0.5) / h * 2 - 1


def soft(distance, width):
    """Eine leuchtende Linie: in der Mitte hell, zu den Rändern durchsichtig."""
    return np.clip(1 - np.abs(distance) / width, 0, 1) ** 1.4


def segment(x, y, a, b):
    ax, ay, bx, by = *a, *b
    dx, dy = bx - ax, by - ay
    t = np.clip(((x - ax) * dx + (y - ay) * dy) / max(1e-9, dx * dx + dy * dy), 0, 1)
    return np.hypot(x - ax - t * dx, y - ay - t * dy)


def paint(layers, size) -> Image.Image:
    """Legt farbige Lichter übereinander: [(Stärke 0..1, (r, g, b)), …]."""
    light, alpha = np.zeros((*size, 3)), np.zeros(size)
    for strength, color in layers:
        for c in range(3):
            light[..., c] += strength * color[c] / 255
        alpha = np.maximum(alpha, strength)
    top = np.maximum(light.max(axis=2), 1e-6)
    tone = light / top[..., None]
    image = np.dstack([tone * 255, np.clip(alpha, 0, 1) * 255])
    return Image.fromarray(np.clip(image, 0, 255).astype(np.uint8), "RGBA")


GOLD, HOT, VIOLET = (242, 207, 122), (255, 246, 214), (154, 77, 255)
ELEMENTS = [(255, 106, 26), (255, 228, 90), (127, 224, 90), (159, 232, 255), (79, 208, 240), (200, 160, 112)]     # wie IntroFlight.RING


def seal() -> Image.Image:
    """Das Siegel (Halbmesser 13 im Bild von 16.5): drei Kreise, ein Sechseck, sechs Strahlen, an den Ecken die Kreise der Elemente."""
    n = 512
    x, y = grid(n)
    x, y = x * 16.5, y * 16.5
    r = np.hypot(x, y)
    corners = [(np.cos(i * np.pi / 3) * 13, np.sin(i * np.pi / 3) * 13) for i in range(6)]
    gold = np.maximum.reduce([soft(r - 15.3, 0.5), soft(r - 13, 0.4), soft(r - 5.5, 0.36)])
    for i, (cx, cy) in enumerate(corners):
        nx, ny = corners[(i + 1) % 6]
        gold = np.maximum(gold, soft(segment(x, y, (cx, cy), (nx, ny)), 0.36))
        gold = np.maximum(gold, soft(segment(x, y, (cx, cy), (cx * 0.42, cy * 0.42)), 0.3))
    haze = np.clip(1 - np.abs(r - 9) / 9, 0, 1) * 0.10 * (r < 15.5)
    layers = [(haze, GOLD), (gold * 0.95, GOLD), (np.clip(gold - 0.6, 0, 1) * 2, HOT)]
    for (cx, cy), color in zip(corners, ELEMENTS):
        ring = soft(np.hypot(x - cx * 1.16, y - cy * 1.16) - 1.1, 0.42)
        layers.append((ring, color))
        layers.append((np.clip(1 - np.hypot(x - cx * 1.16, y - cy * 1.16) / 1.6, 0, 1) ** 2 * 0.7, color))
    return paint(layers, (n, n))


def cracks() -> Image.Image:
    """Risse, die von der Mitte aus im Zickzack durch das Siegel laufen, violett glühend."""
    n, rng = 512, np.random.default_rng(991)
    x, y = grid(n)
    x, y = x * 16.5, y * 16.5
    bright, glow = np.zeros((n, n)), np.zeros((n, n))
    for c in range(9):
        angle, length = c * 2 * np.pi / 9 + rng.random() * 0.5, 15.8 * (0.7 + rng.random() * 0.3)
        px, py = 0.0, 0.0
        for s in range(8):
            angle += (rng.random() - 0.5) * 0.95
            nx, ny = px + np.cos(angle) * length / 8, py + np.sin(angle) * length / 8
            far, width = segment(x, y, (px, py), (nx, ny)), 0.42 * (1 - s / 8 * 0.6)
            bright = np.maximum(bright, soft(far, width))
            glow = np.maximum(glow, np.clip(1 - far / (width * 4.5), 0, 1) ** 2 * 0.55)
            if s in (3, 5):
                side = angle + (0.9 if rng.random() < 0.5 else -0.9)
                bx, by = nx + np.cos(side) * length / 9, ny + np.sin(side) * length / 9
                bright = np.maximum(bright, soft(segment(x, y, (nx, ny), (bx, by)), width * 0.7) * 0.85)
            px, py = nx, ny
    return paint([(glow, VIOLET), (bright, (214, 160, 255)), (np.clip(bright - 0.7, 0, 1) * 3, (255, 240, 255))], (n, n))


def white(alpha) -> Image.Image:
    h, w = alpha.shape
    return Image.fromarray(np.dstack([np.full((h, w), 255, np.uint8)] * 3 + [np.clip(alpha * 255, 0, 255).astype(np.uint8)]), "RGBA")


def glow() -> Image.Image:
    x, y = grid(128)
    r = np.hypot(x, y)
    return white(np.clip(1 - r, 0, 1) ** 2.2 * 0.85 + np.clip(1 - r / 0.32, 0, 1) ** 1.5 * 0.5)


def beam() -> Image.Image:
    x, _ = grid(64, 16)
    return white(np.clip(1 - np.abs(x), 0, 1) ** 1.8 * 0.6 + np.clip(1 - np.abs(x) / 0.28, 0, 1) * 0.6)


def pillar() -> Image.Image:
    """Lichtsäule: unten kräftig, nach oben verklingend."""
    x, y = grid(64, 256)
    body = np.clip(1 - np.abs(x), 0, 1) ** 1.8 * 0.65 + np.clip(1 - np.abs(x) / 0.3, 0, 1) * 0.55
    height = (1 - y) / 2                       # 0 unten, 1 oben
    return white(body * np.clip((1 - height) * 1.5, 0, 1) * np.clip(height * 40, 0, 1))


def smoke(w: int, h: int, seed: int, tilt: float, stretch: float):
    """Wolkiges Rauschen, das sich nahtlos wiederholt, schräg nach oben gezogen; 0..1."""
    rng = np.random.default_rng(seed)
    fy, fx = np.fft.fftfreq(h)[:, None] * h, np.fft.fftfreq(w)[None, :] * w
    far = np.hypot(fx + fy * tilt, fy * stretch) + 0.6
    field = np.fft.ifft2(np.fft.fft2(rng.standard_normal((h, w))) / far ** 1.9).real
    low, high = np.percentile(field, (3, 97))
    return np.clip((field - low) / (high - low), 0, 1)


def column() -> Image.Image:
    """Säule der Dunkelheit: wirbelnder Rauch, der sich nach oben zieht; wiederholt sich nach 256 Zeilen."""
    w, h = 128, 256
    x, _ = grid(w, h)
    body, wisps = smoke(w, h, 4711, 0.9, 1.7), smoke(w, h, 99, -0.6, 1.2)
    # der Rand franst aus: Wo der Rauch dünn ist, reicht er nur halb so weit hinaus
    edge = np.clip((0.55 + 0.45 * body - np.abs(x)) / 0.22, 0, 1)
    alpha = np.clip(edge * (0.6 + 0.55 * wisps), 0, 0.96)
    tone = np.clip(body * 0.75 + wisps * 0.45 - 0.25, 0, 1)[..., None] ** 1.5
    color = np.array([14, 5, 24]) * (1 - tone) + np.array([112, 58, 176]) * tone
    image = Image.fromarray(np.dstack([np.clip(color, 0, 255), alpha * 255]).astype(np.uint8), "RGBA")
    twice = Image.new("RGBA", (w, h * 2))
    twice.paste(image, (0, 0))
    twice.paste(image, (0, h))
    return twice


# ------------------------------------------------------------------------------------------------------------------ Teilchen
def tint(alpha: str) -> dict:
    return {"color": [f"{V}color.r", f"{V}color.g", f"{V}color.b", alpha]}


def whole(size: list, mode: str, w: int, h: int, uv=None, uv_size=None, **more) -> dict:
    return {"size": size, "facing_camera_mode": mode, "uv": {"texture_width": w, "texture_height": h, "uv": uv or [0, 0], "uv_size": uv_size or [w, h]}, **more}


EASE = f"math.hermite_blend(math.clamp({PART}, 0, 1))"
#: die Säule wächst in `grow` Sekunden; ab `press` wird sie in `down` Sekunden unter die Erde gedrückt
GROWN = f"(6 + ({V}height - 6) * (1 - math.pow(1 - math.clamp({AGE} / {V}grow, 0, 1), 3)))"
SUNK = f"(math.pow(math.clamp(({AGE} - {V}press) / {V}down, 0, 1), 2) * ({V}height + 4))"
EFFECTS = {
    # liegende Bilder: Halbmesser size, dreht sich mit spin (Grad je Sekunde)
    "seal": ("intro_seal", "particles_blend", {
        "minecraft:particle_initial_spin": {"rotation": f"{V}a0", "rotation_rate": f"{V}spin"}, "minecraft:particle_motion_dynamic": {},
        "minecraft:particle_appearance_billboard": whole([f"{V}size", f"{V}size"], "emitter_transform_xz", 512, 512),
        "minecraft:particle_appearance_tinting": tint(f"{V}alpha * {SEEN}")}),
    "cracks": ("intro_cracks", "particles_add", {
        "minecraft:particle_initial_spin": {"rotation": f"{V}a0", "rotation_rate": f"{V}spin"}, "minecraft:particle_motion_dynamic": {},
        "minecraft:particle_appearance_billboard": whole([f"{V}size * (0.25 + 0.75 * {EASE})"] * 2, "emitter_transform_xz", 512, 512),
        "minecraft:particle_appearance_tinting": tint(f"{V}alpha * {SEEN}")}),
    # ein Licht: wächst von s0 nach s1 und fliegt dabei um dir weiter, in einem Bogen der Höhe arc
    "glow": ("intro_glow", "particles_add", {
        "minecraft:particle_motion_parametric": {"relative_position": [f"{V}dir.x * {EASE}", f"{V}dir.y * {EASE} + math.sin({EASE} * 180) * {V}arc", f"{V}dir.z * {EASE}"]},
        "minecraft:particle_appearance_billboard": whole([f"math.lerp({V}s0, {V}s1, {PART}) * 0.5"] * 2, "lookat_xyz", 128, 128),
        "minecraft:particle_appearance_tinting": tint(f"{V}alpha * {SEEN}")}),
    # ein Strahl der Länge len um seine Mitte, entlang dir
    "beam": ("intro_beam", "particles_add", {
        "minecraft:particle_motion_dynamic": {},
        "minecraft:particle_appearance_billboard": whole([f"{V}width * (1 + 0.2 * math.sin({AGE} * 600)) * 0.5", f"{V}len * 0.5"], "lookat_direction", 64, 16,
                                                         direction={"mode": "custom", "custom_direction": [f"{V}dir.x", f"{V}dir.y", f"{V}dir.z"]}),
        "minecraft:particle_appearance_tinting": tint(f"{V}alpha * {SEEN}")}),
    # eine Lichtsäule, die in rise Sekunden in den Himmel wächst
    "pillar": ("intro_pillar", "particles_add", {
        "minecraft:particle_motion_parametric": {"relative_position": [0, f"{V}height * 0.5 * math.clamp({AGE} / {V}rise, 0.02, 1)", 0]},
        "minecraft:particle_appearance_billboard": whole([f"{V}width * 0.5 * (0.94 + 0.06 * math.sin({AGE} * 220))", f"{V}height * 0.5 * math.clamp({AGE} / {V}rise, 0.02, 1)"], "rotate_y", 64, 256),
        "minecraft:particle_appearance_tinting": tint(f"{V}alpha * {SEEN}")}),
    # die Säule der Dunkelheit
    "column": ("intro_column", "particles_blend", {
        "minecraft:particle_motion_parametric": {"relative_position": [0, f"{GROWN} * 0.5 - {SUNK}", 0]},
        "minecraft:particle_appearance_billboard": whole([f"{V}width * 0.5 * math.clamp({AGE} / ({V}grow * 0.7), 0.1, 1) * (1 - 0.6 * math.clamp(({AGE} - {V}press) / {V}down, 0, 1))", f"{GROWN} * 0.5"],
                                                         "rotate_y", 128, 512, uv=[0, f"math.mod({AGE} * {V}speed, 256)"], uv_size=[128, 256]),
        "minecraft:particle_appearance_tinting": tint(f"{V}alpha * {SEEN}")}),
}
FOGS = {
    # Dunst zu den Bildern: Morgenrot, Finsternis, Zwielicht, die böse Nacht, der neue Morgen, Mondlicht
    "dawn": (0.35, 1.0, "#F0BE94", "render"), "gloom": (24, 150, "#33194F", "fixed"), "dusk": (0.3, 1.0, "#A8604A", "render"), "night": (12, 118, "#1E0E38", "fixed"),
    "sunrise": (0.4, 1.0, "#FBC58C", "render"), "moon": (0.45, 1.0, "#22365F", "render"),
}


def run(ctx) -> None:
    made = cast(ctx)
    folder = ctx.rp / "textures/kaw/particle"
    folder.mkdir(parents=True, exist_ok=True)
    for name, image in (("seal", seal()), ("cracks", cracks()), ("glow", glow()), ("beam", beam()), ("pillar", pillar()), ("column", column())):
        file = folder / f"intro_{name}.png"
        ctx._make_room(file)
        image.save(file)
    for name, (texture, material, components) in EFFECTS.items():
        ctx.write("rp", f"particles/intro_{name}.particle.json", {"format_version": "1.10.0", "particle_effect": {
            "description": {"identifier": f"{MOD}:intro_{name}", "basic_render_parameters": {"material": material, "texture": f"textures/kaw/particle/{texture}"}},
            "components": {"minecraft:emitter_rate_instant": {"num_particles": 1}, "minecraft:emitter_lifetime_once": {"active_time": 0.05}, "minecraft:emitter_shape_point": {},
                           "minecraft:particle_lifetime_expression": {"max_lifetime": f"{V}life"}, **components}}})
    for name, (start, end, color, kind) in FOGS.items():
        air = {"fog_start": start, "fog_end": end, "fog_color": color, "render_distance_type": kind}
        ctx.write("rp", f"fogs/intro_{name}.json", {"format_version": "1.16.100", "minecraft:fog_settings": {"description": {"identifier": f"{MOD}:intro_{name}"}, "distance": {"air": air, "weather": dict(air)}}})
    ctx.report(f"{made} Darsteller, {len(EFFECTS)} Lichter")
