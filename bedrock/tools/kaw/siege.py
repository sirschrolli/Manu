"""Belagerung: wie Katapult, Tribok, Balliste, Rammbock, Belagerungsturm und Planwagen sich bewegen (client/model/siege/SiegeModels.java und siege/SiegePoses.java),
was geladen ist (Steinkugel, Brocken, Bolzen, Kisten) und welche Blöcke jedem Beschuss standhalten.

  rp/animations/kaw_siege.animation.json      „bereit“ läuft immer, „schuss“ spielt das Script beim Abzug (Unterschied zu „bereit“, Tick für Tick aus Java)
  rp/models/entity/siege/*.geo.json           die Ladung als zweites Modell mit denselben Knochen: So schwingt der Stein mit dem Arm
  scripts/data/siege.js                       Blöcke, die fester sind als ein Einschlag; geschützte Blöcke"""
import json
import math

from .armor import Part, bones, read_geometry

STEP = 54
P = "query.property('kingdomsatwar:{}')".format
WHEEL, SMALL = 1 / 0.375, 1.5
RELOAD = {"catapult": 100, "trebuchet": 220, "ballista": 60, "battering_ram": 34}
DEG = 180 / math.pi
#: Blöcke von Minecraft, die mehr aushalten als Bruchstein (Widerstand gegen Explosionen in Java)
FIRM = {"end_stone": 9, "end_bricks": 9, "end_stone_brick_double_slab": 9, "end_stone_brick_slab": 9, "end_brick_stairs": 9, "end_stone_brick_wall": 9, "dragon_egg": 9, "vault": 50, "trial_spawner": 50,
        "obsidian": 1200, "crying_obsidian": 1200, "respawn_anchor": 1200, "ender_chest": 600, "anvil": 1200, "chipped_anvil": 1200, "damaged_anvil": 1200, "enchanting_table": 1200,
        "ancient_debris": 1200, "netherite_block": 1200, "heavy_core": 1200, "water": 100, "flowing_water": 100, "lava": 100, "flowing_lava": 100, "bubble_column": 100, "portal": 3600}
PROOF = ["bedrock", "barrier", "reinforced_deepslate", "command_block", "chain_command_block", "repeating_command_block", "structure_block", "structure_void", "jigsaw", "end_portal", "end_portal_frame",
         "end_gateway", "light_block", "moving_block", "deny", "allow", "border_block"]


# ------------------------------------------------------------------------------------------------ Bewegungen (SiegePoses)
def smooth(x: float) -> float:
    x = min(1.0, max(0.0, x))
    return x * x * (3 - 2 * x)


def catapult_arm(t, reload):
    if t >= reload:
        return -80.0
    if t < 4:
        return -80 * (1 - (t / 4) ** 2)
    if t < 10:
        u = t - 4
        return 7 * math.sin(u / 6 * math.pi) * math.exp(-u / 4)
    return -80 * smooth((t - 10) / max(1, reload - 10))


def trebuchet_arm(t, reload):
    cocked, fired, peak = -60.0, 110.0, 135.0
    if t >= reload:
        return cocked
    if t < 12:
        return cocked + (peak - cocked) * smooth(t / 12)
    if t < 40:
        u = t - 12
        return fired + (peak - fired) * math.cos(u / 10 * math.pi) * math.exp(-u / 8)
    return fired + (cocked - fired) * smooth((t - 40) / max(1, reload - 40))


def trebuchet_sling(t, reload):
    if t >= reload or t <= 0:
        return 0.0
    if t <= 9:
        return (trebuchet_arm(t, reload) + 90) * (t / 9) ** 2
    u = t - 9
    return (trebuchet_arm(9, reload) + 90) * math.cos(u / 14 * math.pi) * math.exp(-u / 10)


def ballista_draw(t, reload):
    if t >= reload:
        return 1.0
    if t < 2:
        return 1 - t / 2
    return 0.0 if t < 12 else min(1.0, max(0.0, (t - 12) / max(1, reload - 12)))


def ballista_arms(t, reload):
    if t >= reload:
        return 0.0
    if t < 2:
        return 28 * t / 2
    if t < 12:
        u = t - 2
        return 28 + 6 * math.sin(u / 2 * math.pi) * math.exp(-u / 2.5)
    return 28 * (1 - smooth(ballista_draw(t, reload)))


def ballista_string(delta: float, draw: float, side: int) -> tuple:
    """(Drehung der Sehne in Grad, Streckung der Schnur) – von der Armspitze zum Scheitel."""
    a = delta / DEG
    tip_x, tip_z = side * 4.5 + side * 11.0368 * math.cos(a) + 5.8684 * math.sin(a), -10.5 - side * 11.0368 * math.sin(a) + 5.8684 * math.cos(a)
    apex = tip_z + (6.5 - tip_z) * draw
    return (math.atan2(-tip_x, apex - tip_z) - a + side * 0.9491) * DEG, max(0.05, math.hypot(tip_x, apex - tip_z) / 19.12)


def ram_log(t):
    if t < 3:
        return 16 * (1 - (1 - t / 3) ** 2)
    if t < 5:
        return 16 - 30 * ((t - 3) / 2) ** 2
    u = t - 5
    return 0.0 if u > 30 else -14 * math.cos(u / 6 * math.pi) * math.exp(-u / 4)


def track(reload: int, value) -> dict:
    """Stützstellen: am Anfang jeder Tick, später jeder fünfte; Gerade darf sein, was gerade ist."""
    ticks = [*range(0, min(46, reload)), *range(46, reload, 5), reload]
    points = [(t, [round(float(v), 2) for v in value(t)]) for t in ticks]
    out = {}
    for i, (t, v) in enumerate(points):
        if 0 < i < len(points) - 1:
            (a, u), (b, w) = points[i - 1], points[i + 1]
            if all(abs(x + (y - x) * (t - a) / (b - a) - z) < 0.02 for x, y, z in zip(u, w, v)):
                continue
        out[f"{t / 20:.2f}"] = v
    return out


def shots() -> dict:
    """Je Waffe: was sich beim Schuss gegenüber „bereit“ ändert."""
    out = {}

    def clip(name, tracks):
        reload = RELOAD[name]
        out[f"animation.kaw.siege.{name}.schuss"] = {"animation_length": reload / 20, "bones": {bone: {kind: track(reload, fn) for kind, fn in kinds.items()} for bone, kinds in tracks.items()}}

    arm = lambda t: catapult_arm(t, 100) + 80
    clip("catapult", {"arm": {"rotation": lambda t: [arm(t), 0, 0]}, "winch": {"rotation": lambda t: [arm(t) * 4, 0, 0]}})
    beam = lambda t: trebuchet_arm(t, 220) + 60
    clip("trebuchet", {"arm": {"rotation": lambda t: [beam(t), 0, 0]}, "counterweight": {"rotation": lambda t: [-beam(t), 0, 0]}, "winch": {"rotation": lambda t: [-beam(t) * 3, 0, 0]},
                       "sling": {"rotation": lambda t: [trebuchet_sling(t, 220) - beam(t), 0, 0]}})
    delta, draw = lambda t: ballista_arms(t, 60), lambda t: ballista_draw(t, 60)
    strings = {}
    for side, sign in (("left", 1), ("right", -1)):
        strings[f"{side}Arm"] = {"rotation": lambda t, s=sign: [0, s * delta(t), 0]}
        strings[f"string_{side}"] = {"rotation": lambda t, s=sign: [0, ballista_string(s * delta(t), draw(t), s)[0], 0]}
        strings[f"string_{side}_cord"] = {"scale": lambda t, s=sign: [1, 1, ballista_string(s * delta(t), draw(t), s)[1]]}
    clip("ballista", {**strings, "winch": {"rotation": lambda t: [(draw(t) - 1) * 1080, 0, 0]}})
    clip("battering_ram", {"log": {"rotation": lambda t: [ram_log(t), 0, 0]}})
    return out


def ready() -> dict:
    """Was immer gilt: gespannt, gezielt, die Räder rollen, ein Treffer lässt das Gestell wanken."""
    wheels = {"catapult": [f"wheel_{w}" for w in ("fl", "fr", "bl", "br")], "trebuchet": [f"base_wheel_{w}" for w in ("fl", "fr", "bl", "br")], "ballista": [f"stand_wheel_{w}" for w in ("fl", "fr", "bl", "br")]}
    poses = {"catapult": {"arm": [-80, 0, 0], "winch": [-320, 0, 0]}, "trebuchet": {"arm": [-60, 0, 0], "counterweight": [60, 0, 0], "sling": [60, 0, 0], "winch": [180, 0, 0]},
             "ballista": {"bow": [f"-{P('aim')}", 0, 0]}, "battering_ram": {}, "siege_tower": {"bridge": [P("bridge"), 0, 0]}, "wagon": {}}
    out = {}
    for name, pose in poses.items():
        turn = f"variable.roll * {SMALL}" if name in ("trebuchet", "ballista") else "variable.roll"
        parts = {bone: {"rotation": value} for bone, value in pose.items()} | {bone: {"rotation": [turn, 0, 0]} for bone in wheels.get(name, wheels["catapult"])}
        parts["root"] = {"rotation": [0, 0, "math.sin(query.hurt_time * 97.4) * query.hurt_time * 0.3"]}
        if name == "siege_tower":
            parts["top"] = {"position": [0, f"-48.0 * (2.0 - {P('look')})", 0]}
        out[f"animation.kaw.siege.{name}.bereit"] = {"loop": True, "bones": parts}
    return out


# ------------------------------------------------------------------------------------------------ Was geladen ist
def find(part: Part, name: str, base=(0, 0, 0)) -> tuple:
    """Ein Teil und wo sein Elternteil liegt (Java)."""
    for child in part.parts:
        if child.name == name:
            return child, base
        found = find(child, name, tuple(a + b for a, b in zip(base, child.at)))
        if found:
            return found
    return None


def chain(model: dict, bone: str) -> list:
    """Die Knochen vom Ursprung bis zu diesem, ohne ihre Quader."""
    known = {b["name"]: b for b in model["bones"]}
    out = []
    while bone:
        out.insert(0, {k: v for k, v in known[bone].items() if k != "cubes"})
        bone = known[bone].get("parent")
    return out


def model(ctx, name: str) -> dict:
    return json.loads((ctx.rp / f"models/entity/{name}.geo.json").read_text(encoding="utf-8"))["minecraft:geometry"][0]


def write_model(ctx, name: str, size, parts: list, bounds=(5, 7, 2)) -> None:
    ctx.rewrite("rp", f"models/entity/siege/{name}.geo.json", {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": f"geometry.kaw.siege.{name}", "texture_width": size[0], "texture_height": size[1], "visible_bounds_width": bounds[0], "visible_bounds_height": bounds[1], "visible_bounds_offset": [0, bounds[2], 0]},
        "bones": parts}]})


def loads(ctx) -> None:
    stone, stone_size = read_geometry("SiegeStoneGeometry")
    bolt, bolt_size = read_geometry("BallistaBoltGeometry")
    root, size = read_geometry("CatapultGeometry")
    part, base = find(root, "stone")
    write_model(ctx, "catapult_load", size, [*chain(model(ctx, "catapult"), "cup"), *bones(part, "cup", base, "stein")])
    # der Tribok schleudert zwei Kugeln auf einmal: derselbe Stein, fast doppelt so groß, tief im Beutel
    root, size = read_geometry("TrebuchetGeometry")
    part, base = find(root, "stone")
    part.at[1] = 15.4
    write_model(ctx, "trebuchet_load", size, [*chain(model(ctx, "trebuchet"), "sling"), *bones(part, "sling", base, "stein", 1.0)], (12, 12, 4))
    grown = {"stein0": 1.9}
    data = json.loads((ctx.rp / "models/entity/siege/trebuchet_load.geo.json").read_text(encoding="utf-8"))
    for bone in data["minecraft:geometry"][0]["bones"]:
        if bone["name"] in grown:
            at = bone["pivot"]
            for cube in bone["cubes"]:
                spread = 0.95 * 1.0
                faces = cube["uv"]
                w, h, d = cube["size"]
                if isinstance(faces, list):
                    u, v = faces
                    faces = {"north": (u + d, v + d, w, h), "south": (u + 2 * d + w, v + d, w, h), "east": (u, v + d, d, h), "west": (u + d + w, v + d, d, h), "up": (u + d, v, w, d), "down": (u + d + w, v + d, w, -d)}
                    cube["uv"] = {k: {"uv": [a, b], "uv_size": [e, f]} for k, (a, b, e, f) in faces.items()}
                cube["origin"] = [round(at[i] + (cube["origin"][i] - at[i]) * grown[bone["name"]], 3) for i in range(3)]
                cube["size"] = [round(s * grown[bone["name"]], 3) for s in (w, h, d)]
                del spread
    ctx.rewrite("rp", "models/entity/siege/trebuchet_load.geo.json", data)
    # der Bolzen auf der Bahn: im Bogen, eine Handbreit über dem Drehpunkt
    root, _ = read_geometry("BallistaGeometry")
    part, base = find(root, "bolt")
    ballista = model(ctx, "ballista")
    bow = next(b for b in ballista["bones"] if b["name"] == "bow")["pivot"]
    shaft = find(bolt, "bolt")[0]
    shaft.at[:] = part.at if part.boxes or part.parts else part.at
    write_model(ctx, "ballista_load", bolt_size, [*chain(ballista, "bow"), *bones(shaft, "bow", base, "bolzen")])
    del bow
    root, size = read_geometry("WagonGeometry")
    cargo, base = find(root, "cargo")

    def tag(p):                                                           # jede Fuhre ein eigener Knochen, damit sie einzeln verschwinden kann
        if p.name.startswith("cargo"):
            p.name = "kaw_" + p.name
        for child in p.parts:
            tag(child)
    tag(cargo)
    write_model(ctx, "wagon_load", size, [*chain(model(ctx, "wagon"), "frame"), *bones(cargo, "frame", base, "ladung")])
    ball = find(stone, "stone")[0]
    ball.at[:] = (0, 24, 0)
    write_model(ctx, "stone", stone_size, [{"name": "body", "pivot": [0, 0, 0]}, *bones(ball, "body", (0, 0, 0), "stein")], (2, 2, 0.5))
    shaft = find(read_geometry("BallistaBoltGeometry")[0], "bolt")[0]
    shaft.at[:] = (0, 24, 0)
    write_model(ctx, "bolt", bolt_size, [{"name": "body", "pivot": [0, 0, 0]}, *bones(shaft, "body", (0, 0, 0), "bolzen")], (3, 2, 0.5))


# ------------------------------------------------------------------------------------------------ Aussehen
SOOT = {"r": 0.1, "g": 0.06, "b": 0.03, "a": "query.health < query.max_health * 0.6 ? (0.6 - query.health / query.max_health) * 0.7 : 0.0"}
ROLL = "variable.roll = variable.roll + (query.position_delta(2) * math.cos(query.body_y_rotation) - query.position_delta(0) * math.sin(query.body_y_rotation)) * query.delta_time * 3055.8;"


def looks(ctx) -> None:
    controllers = {}
    for name in ("catapult", "trebuchet", "ballista", "battering_ram", "siege_tower", "wagon"):
        file = f"entity/{name}.entity.json"
        client = json.loads((ctx.rp / file).read_text(encoding="utf-8"))
        d = client["minecraft:client_entity"]["description"]
        d.pop("enable_attachables", None)
        load = {"catapult": "loaded", "trebuchet": "loaded", "ballista": "loaded", "wagon": "cargo"}.get(name)
        d["animations"] = {"bereit": f"animation.kaw.siege.{name}.bereit", **({"schuss": f"animation.kaw.siege.{name}.schuss"} if name in RELOAD else {})}
        d["scripts"] = {"initialize": ["variable.roll = 0.0;"], "pre_animation": [ROLL], "animate": ["bereit"]}
        controllers[f"controller.render.kaw.siege.{name}"] = {"geometry": "Geometry.default", "materials": [{"*": "Material.default"}], "textures": ["Texture.default"], "overlay_color": SOOT,
                                                              **({"part_visibility": [{"*": True}, *({b: f"{P('look')} >= 1"} for b in ("storey_a", "brace_l2", "brace_r2")),
                                                                                      *({b: f"{P('look')} >= 2"} for b in ("storey_b", "brace_l3", "brace_r3"))]} if name == "siege_tower" else {})}
        d["render_controllers"] = [f"controller.render.kaw.siege.{name}"]
        if load:
            d["geometry"]["load"] = f"geometry.kaw.siege.{name}_load"
            texture = "load" if name == "ballista" else "default"
            if name == "ballista":
                d["textures"]["load"] = ctx.copy_texture("entity/siege/ballista_bolt/ballista_bolt", "entity/siege/ballista_bolt")
            extra = {"part_visibility": [{"*": True}, *({f"kaw_cargo_{n}": f"{P('cargo')} >= {n}"} for n in (2, 3))]} if name == "wagon" else {}
            controllers[f"controller.render.kaw.siege.{name}_load"] = {"geometry": "Geometry.load", "materials": [{"*": "Material.default"}], "textures": [f"Texture.{texture}"], "overlay_color": SOOT, **extra}
            d["render_controllers"].append({f"controller.render.kaw.siege.{name}_load": P(load) if load == "loaded" else f"{P(load)} > 0"})
        ctx.rewrite("rp", file, client)
    # die Geschosse: Kugel, Brocken, Bolzen
    look = P("look")
    ctx.rewrite("rp", "entity/siege_projectile.entity.json", {"format_version": "1.10.0", "minecraft:client_entity": {"description": {
        "identifier": "kingdomsatwar:siege_projectile", "min_engine_version": "1.26.0", "materials": {"default": "entity_alphatest"},
        "textures": {"stone": ctx.copy_texture("entity/siege/siege_stone/siege_stone", "entity/siege/siege_stone"), "bolt": "textures/kaw/entity/siege/ballista_bolt"},
        "geometry": {"stone": "geometry.kaw.siege.stone", "bolt": "geometry.kaw.siege.bolt"}, "animations": {"flug": "animation.kaw.siege.flug"}, "scripts": {"animate": ["flug"]},
        "render_controllers": ["controller.render.kaw.siege.shot"]}}})
    controllers["controller.render.kaw.siege.shot"] = {"arrays": {"geometries": {"Array.shape": ["Geometry.stone", "Geometry.stone", "Geometry.bolt"]}, "textures": {"Array.skin": ["Texture.stone", "Texture.stone", "Texture.bolt"]}},
                                                       "geometry": f"Array.shape[{look}]", "materials": [{"*": "Material.default"}], "textures": [f"Array.skin[{look}]"]}
    ctx.rewrite("rp", "render_controllers/kaw_siege.render_controllers.json", {"format_version": "1.8.0", "render_controllers": controllers})
    size = f"{look} == 1 ? 0.76 : ({look} == 0 ? 0.6 : 1.0)"
    fly = {"loop": True, "bones": {"body": {"position": [0, 4.8, 0], "rotation": ["-query.target_x_rotation", "-query.target_y_rotation", 0], "scale": size},
                                   "stein0": {"rotation": ["query.life_time * -460.0", 0, 35]}, "bolzen0": {"rotation": [0, 0, "query.is_on_ground ? 0.0 : query.life_time * 180.0"]}}}
    ctx.rewrite("rp", "animations/kaw_siege.animation.json", {"format_version": "1.8.0", "animations": {**ready(), **shots(), "animation.kaw.siege.flug": fly}})


def data(ctx) -> None:
    firm = {f"minecraft:{k}": v for k, v in FIRM.items()}
    for name, block in ctx.blocks.items():
        full = name if ":" in name else f"kingdomsatwar:{name}"
        if (block.get("hardness") or 0) < 0:
            firm[full] = 9999
        elif block["resistance"] > 6:
            firm[full] = round(block["resistance"], 1)
    proof = [f"minecraft:{n}" for n in PROOF]
    tag = json.loads(ctx.source("data/kingdomsatwar/tags/block/siege_proof.json").read_text(encoding="utf-8"))
    proof += [v for v in tag["values"] if not v.startswith("#")]
    ctx.rewrite("bp", "scripts/data/siege.js", "// Erzeugt von tools/kaw/siege.py: Blöcke, die mehr aushalten als Bruchstein (Widerstand gegen Explosionen), und solche, die kein Beschuss zerstört.\n"
                f"export const FIRM = {json.dumps(firm, separators=(',', ':'))};\nexport const PROOF = {json.dumps(proof, separators=(',', ':'))};\n")


def run(ctx) -> None:
    loads(ctx)
    looks(ctx)
    data(ctx)
    ctx.report("sechs Geräte, drei Geschosse")
