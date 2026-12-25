"""Teilchen der Drachen: der Odem der sechs Arten, der Blitz, Fahrtwind an den Flügeln. Die Bilder sind die der Drachenbosse aus der Java-Mod
(textures/particle/boss_*), zu einem Bogen gepackt: je Zeile eine Art, je Spalte ein Augenblick."""
import numpy as np
from PIL import Image

ROWS = {"fire": "boss_flame", "ice": "boss_frost", "lightning": "boss_spark", "nature": "boss_spore", "earth": "boss_dust", "water": "boss_water"}
SHEET = "textures/kaw/particle/odem"
W, H = 128, 112
#: je Art: Teilchen je Ruf, Streuung, Tempo, Schwere (nach oben positiv), leuchtet von selbst
LOOK = {"fire": (7, 0.17, 2.7, 1.2, True), "ice": (7, 0.19, 2.6, -0.4, False), "lightning": (6, 0.2, 3.4, 0, True), "nature": (7, 0.2, 2.4, 0.3, False),
        "earth": (7, 0.17, 2.6, -2.2, False), "water": (8, 0.13, 3.0, -1.8, False)}


def effect(name, components, material="particles_alpha"):
    return {"format_version": "1.10.0", "particle_effect": {"description": {"identifier": f"kingdomsatwar:{name}", "basic_render_parameters": {"material": material, "texture": SHEET}},
                                                           "components": components}}


def frames(row, count=8, first=0):
    return {"texture_width": W, "texture_height": H, "flipbook": {"base_UV": [first * 16, row * 16], "size_UV": [16, 16], "step_UV": [16, 0], "max_frame": count,
                                                                "stretch_to_lifetime": True, "loop": False}}


def run(ctx):
    sheet = np.zeros((H, W, 4), np.uint8)
    for row, name in enumerate(ROWS.values()):
        for i in range(8):
            file = ctx.source(f"assets/kingdomsatwar/textures/particle/{name}_{i}.png")
            if file is None:
                ctx.warn(f"Teilchen fehlt: {name}_{i}")
                continue
            sheet[row * 16:row * 16 + 16, i * 16:i * 16 + 16] = np.asarray(Image.open(file).convert("RGBA"))
    # letzte Zeile: ein heller Strich, an den Enden weich (Fahrtwind)
    y = np.linspace(-1, 1, 16)
    sheet[96:112, 6:10, :3] = 255
    sheet[96:112, 6:10, 3] = (np.clip(1 - np.abs(y), 0, 1) ** 0.8 * 190)[:, None]
    target = ctx.rp / f"{SHEET}.png"
    ctx._make_room(target)
    target.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(sheet, "RGBA").save(target)

    # variable.aim: Richtung, variable.range: wie weit (Blöcke), variable.size: Größe des Drachen, variable.count: wie viele (0 = ein ganzer Stoß),
    # variable.push: was sie an Fahrt mitbekommen (Blöcke je Sekunde; ein Drache im Flug, sonst nichts)
    for row, (element, (count, spread, speed, lift, bright)) in enumerate(LOOK.items()):
        aim = [f"variable.aim.{a} + math.random(-{spread}, {spread})" for a in "xyz"]
        size = "variable.size * (0.16 + 0.5 * variable.particle_age / variable.particle_lifetime) * (0.8 + 0.4 * variable.particle_random_2)"
        components = {
            "minecraft:emitter_rate_instant": {"num_particles": f"variable.count > 0 ? variable.count : {count}"},
            "minecraft:emitter_lifetime_once": {"active_time": 0.05},
            "minecraft:emitter_shape_sphere": {"radius": "0.12 * variable.size", "direction": aim},
            "minecraft:particle_initial_speed": [f"({way}) * variable.range * {speed} * (0.75 + 0.35 * variable.particle_random_1) + variable.push.{a}" for way, a in zip(aim, "xyz")],
            "minecraft:particle_initial_spin": {"rotation": "math.random(0, 360)", "rotation_rate": "math.random(-90, 90)"},
            "minecraft:particle_lifetime_expression": {"max_lifetime": "0.5 + 0.25 * variable.particle_random_3"},
            "minecraft:particle_motion_dynamic": {"linear_acceleration": [0, lift, 0], "linear_drag_coefficient": 2.1},
            "minecraft:particle_motion_collision": {"collision_drag": 4, "coefficient_of_restitution": 0.1, "collision_radius": 0.1},
            "minecraft:particle_appearance_billboard": {"size": [size, size], "facing_camera_mode": "lookat_xyz", "uv": frames(row)},
        }
        if not bright:
            components["minecraft:particle_appearance_lighting"] = {}
        ctx.write("rp", f"particles/odem_{element}.particle.json", effect(f"odem_{element}", components))
    ctx.write("rp", "particles/odem_bolt.particle.json", effect("odem_bolt", {
        "minecraft:emitter_rate_instant": {"num_particles": 1},
        "minecraft:emitter_lifetime_once": {"active_time": 0.05},
        "minecraft:emitter_shape_point": {},
        "minecraft:particle_initial_speed": 0,
        "minecraft:particle_initial_spin": {"rotation": "math.random(0, 360)"},
        "minecraft:particle_lifetime_expression": {"max_lifetime": "math.random(0.18, 0.32)"},
        "minecraft:particle_appearance_billboard": {"size": [0.42, 0.42], "facing_camera_mode": "rotate_xyz", "uv": frames(list(ROWS).index("lightning"))}}))
    ctx.write("rp", "particles/fahrtwind.particle.json", effect("fahrtwind", {
        "minecraft:emitter_rate_instant": {"num_particles": 1},
        "minecraft:emitter_lifetime_once": {"active_time": 0.05},
        "minecraft:emitter_shape_point": {"offset": ["math.random(-0.3, 0.3)", "math.random(-0.2, 0.2)", "math.random(-0.3, 0.3)"], "direction": ["variable.aim.x", "variable.aim.y", "variable.aim.z"]},
        "minecraft:particle_initial_speed": 3,
        "minecraft:particle_lifetime_expression": {"max_lifetime": 0.45},
        "minecraft:particle_motion_dynamic": {"linear_drag_coefficient": 1},
        "minecraft:particle_appearance_billboard": {"size": ["0.12 * (1 - variable.particle_age / variable.particle_lifetime)", 0.7], "facing_camera_mode": "lookat_direction",
                                                    "direction": {"mode": "derive_from_velocity", "min_speed_threshold": 0.01}, "uv": {"texture_width": W, "texture_height": H, "uv": [0, 96], "uv_size": [16, 16]}},
        "minecraft:particle_appearance_tinting": {"color": [1, 1, 1, "0.55 * (1 - variable.particle_age / variable.particle_lifetime)"]}}, "particles_blend"))
    ctx.report("8 Teilchen der Drachen")
