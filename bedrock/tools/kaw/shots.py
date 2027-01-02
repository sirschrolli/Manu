"""Geschosse: geworfene Waffen, die Pfeile des Pfeilmachers, Sternenpfeil, Sturmdreizack, Wurfnetz, Eisbrocken, Sternennetz und Tränke – je Spielart ein
eigenes Wesen, weil Werfen und Schießen in Bedrock nur die Kennung kennt. Was ein Treffer außer Schaden bewirkt, steht in bp/scripts/items/shots.js.

Flug: Der Knochen „body“ richtet ein Geschoss mit AIM auf seine Bahn aus, und die Spitze zeigt in der Datei nach -z. Ein eigenes Geschoss dreht das Spiel dabei
schon mit der Gier seines Leibs mit (anders als den Pfeil von Minecraft, der eine eigene Klasse hat); darum gehört sie wieder abgezogen, wie in Microsofts Anleitung für
eigene Geschosse. Mit der bloßen „target_y_rotation“ des Pfeils von Minecraft flöge alles schräg, außer nach Norden und Süden (MCPE-224245). Gemessen auf Mojangs
Server (1.26.71, Flug nach 102 Grad): head_y_rotation(0) ist vom ersten Tick an -102, body_y_rotation läuft in fünf Ticks von 0 auf -102, target_y_rotation hinkt
nach (30 … 60 … 0); im Film eines Spielers drehte sich ein Speer ohne jede Bewegung genau so im Flug weg. Bei der Klasse „minecraft:arrow“ sind alle drei sofort -102.
Java rechnet mit vorn = +x, oben = +y, rechts = +z (FLIGHT) oder in Weltachsen (WORLD)."""
import json
import math

import numpy as np

from . import attach, rig
from .common import MOD
from .entity_looks import CUTOUT, GLOWING, Pictures
from .itemmodel import ItemModels
from .itemrender import flat, move, scaled, turn

STEP = 14
FLIGHT = np.array([[0, 0, -16.0, 0], [0, 16, 0, 0], [-16, 0, 0, 0], [0, 0, 0, 1]])
WORLD = np.diag([16.0, 16, -16, 1])
CENTER = move(-.5, -.5, -.5) @ scaled(1 / 16)
#: steckt es? Der Server sagt es (Eigenschaft), und im selben Augenblick bleibt es stehen
STUCK = "variable.stuck = query.property('kingdomsatwar:stuck') || (query.life_time > 0.15 && math.abs(query.position_delta(0)) + math.abs(query.position_delta(1)) + math.abs(query.position_delta(2)) < 0.005);"
YAW = "-query.head_y_rotation(0) - query.body_y_rotation"
AIM = {"rotation": ["variable.shake - query.target_x_rotation", YAW, 0]}
#: Schaut immer zur Kamera
FACE = {"rotation": ["query.camera_rotation(0)", "query.camera_rotation(1) - query.body_y_rotation", 0]}
SHAKE = "variable.shake = query.shake_time > 0.0 ? -math.sin((query.shake_time - query.frame_alpha) * 200.0) * (query.shake_time - query.frame_alpha) : 0.0;"

#: Wurfwaffe: Gegenstand, Schaden, Tempo, Streuung, Schwere, Überschlag (Grad je Tick), Größe (Java: ThrowingWeaponItem.Kind), Klang-Ereignisse
#: (am Ziel, am Boden; None: Dafür gibt es in Bedrock keines, der Klang kommt aus items/shots.js)
THROWN = {
    "thrown_knife": ("throwing_knife", 4, 2.3, .6, .03, 16, .6, "bow.hit", "bow.hit"),
    "thrown_axe": ("throwing_axe", 7, 1.55, 1.0, .05, 9, .85, "bow.hit", "bow.hit"),
    "thrown_javelin": ("javelin", 9, 2.6, .5, .04, 0, 1.45, "item.trident.hit", "item.trident.hit_ground"),
    "thrown_frost_spear": ("frost_spear", 9, 2.6, .5, .04, 0, 1.45, "item.trident.hit", "item.trident.hit_ground"),
    "thrown_bola": ("bola", 1, 1.4, 1.2, .05, 28, .75, None, None),
}
#: Pfeil: Bild, Grundschaden (mal Tempo, wie bei Minecraft)
ARROWS = {"steel_arrow_shot": ("steel_arrow", 3), "silver_arrow_shot": ("silver_arrow", 2), "barbed_arrow_shot": ("barbed_arrow", 2), "fire_arrow_shot": ("fire_arrow", 2), "star_arrow": ("star_arrow", 2), "tipped_arrow_shot": ("steel_arrow", 2)}
#: Was es im Flug hinter sich herzieht (Java: `tick` der Geschosse) – solange die Bedingung gilt, von jedem Teilchen alle so viele Sekunden eines mit diesen Werten. Das Gerät streut
#: sie selbst, an der Stelle, an der das Geschoss gerade zu sehen ist: Ein Script käme bei fünfzig Blöcken je Sekunde immer zu spät.
FLYING = "!query.property('kingdomsatwar:stuck')"
WEB = "query.property('kingdomsatwar:look') == 1"
TRAILS = {
    "silver_arrow_shot": (FLYING, [("dust", .1, "variable.size = 0.7; variable.color.r = 0.902; variable.color.g = 0.933; variable.color.b = 1;")]),
    "fire_arrow_shot": (f"{FLYING} && !query.is_in_water", [("flame", .05, "variable.motion.x = 0; variable.motion.y = 0.01; variable.motion.z = 0;"),
                                                             ("smoke", .1, "variable.motion.x = 0; variable.motion.y = 0.02; variable.motion.z = 0;")]),
    "star_arrow": (FLYING, [("dust", .05, f"variable.size = {WEB} ? 0.9 : 0.8; variable.color.r = {WEB} ? 0.894 : 0.722; variable.color.g = {WEB} ? 0.941 : 0.831; variable.color.b = 1;"), ("end_rod", .15, "")]),
    "storm_trident": (f"{FLYING} || query.property('kingdomsatwar:returning')", [("cloud", .05, "")]),
    "ice_chunk": ("!query.property('kingdomsatwar:held')", [("snowflake", .1, "variable.spread.x = 0.12; variable.spread.y = 0; variable.spread.z = 0.12;")]),
}


def exactly(damage) -> dict:
    return {"min": damage, "max": damage}


def point(name: str) -> tuple:
    """Die Stelle des Bildes, die auf der Bahn liegt, und der Winkel im Flug (Java: ThrownWeaponRenderer.blade)."""
    return {"thrown_axe": (.03, .22), "thrown_knife": (.25, .25)}.get(name, (.3, .3))


class Shots:
    def __init__(self, ctx):
        self.ctx, self.models, self.pictures = ctx, ItemModels(ctx), Pictures(ctx)
        self.animations, self.controllers, self.done = {}, {}, []

    # ---------------------------------------------------------------- Verhalten
    def entity(self, name: str, projectile: dict, size=.25, properties=None, more=None) -> None:
        description = {"identifier": f"{MOD}:{name}", "is_spawnable": False, "is_summonable": True}
        if properties:
            description["properties"] = {f"{MOD}:{k}": v for k, v in properties.items()}
        self.ctx.write("bp", f"entities/{name}.json", {"format_version": "1.26.50", "minecraft:entity": {"description": description, "components": {
            "minecraft:type_family": {"family": ["kaw", "projectile", "inanimate", name]}, "minecraft:collision_box": {"width": size, "height": size},
            "minecraft:conditional_bandwidth_optimization": {"default_values": {"max_dropped_ticks": 7, "max_optimized_distance": 80, "use_motion_prediction_hints": True}},
            "minecraft:physics": {}, "minecraft:projectile": {"anchor": "eye_height", "offset": [0, -.1, 0], "inertia": .99, **projectile}, "minecraft:pushable_by_block": {},
            **(more or {})}}})

    # ---------------------------------------------------------------- Aussehen
    def look(self, name: str, bones: list, picture: str, size, moves: dict, material=CUTOUT, state=(), scale=None, textures=None, bright=False, reach=3, tail=(0, 0, 0)) -> None:
        """`tail`: Dort am ersten Knochen beginnt die Spur (TRAILS)."""
        when, trail = TRAILS.get(name, ("", ()))
        if trail:
            bones = [{**bones[0], "locators": {"tail": attach.vec(tail)}}, *bones[1:]]
        self.ctx.write("rp", f"models/entity/shots/{name}.geo.json", {"format_version": "1.16.0", "minecraft:geometry": [attach.geometry(f"geometry.kaw.shot.{name}", bones, size, reach)]})
        self.animations[f"animation.kaw.shot.{name}"] = {"loop": True, "bones": moves}
        d = {"identifier": f"{MOD}:{name}", "min_engine_version": "1.26.0", "materials": {"default": material}, "textures": textures or {"default": picture},
             "geometry": {"default": f"geometry.kaw.shot.{name}"}, "animations": {"fly": f"animation.kaw.shot.{name}"}, "scripts": {"animate": ["fly"]},
             "render_controllers": ["controller.render.kaw.shot"]}
        if state:
            d["scripts"]["pre_animation"] = list(state)
        if scale:
            d["scripts"]["scale"] = scale
        if textures:
            names = [f"Texture.{k}" for k in textures]
            self.controllers[f"controller.render.kaw.shot_{name}"] = {"arrays": {"textures": {"Array.looks": names}}, "geometry": "Geometry.default", "materials": [{"*": "Material.default"}],
                                                                      "textures": ["Array.looks[query.property('kingdomsatwar:look')]"], **({"ignore_lighting": True} if bright else {})}
            d["render_controllers"] = [f"controller.render.kaw.shot_{name}"]
        elif bright:
            d["render_controllers"] = ["controller.render.kaw.shot_bright"]
        for effect, every, values in trail:
            key = f"animation.kaw.shot.{name}_{effect}"
            self.animations[key] = {"loop": True, "animation_length": every, "particle_effects": {"0.0": {
                "effect": effect, "locator": "tail", "bind_to_actor": False, "pre_effect_script": f"variable.count = 1; {values}"}}}
            d.setdefault("particle_effects", {})[effect] = f"{MOD}:{effect}"
            d["animations"][effect] = key
            d["scripts"]["animate"].append({effect: when})
        self.ctx.write("rp", f"entity/{name}.entity.json", {"format_version": "1.10.0", "minecraft:client_entity": {"description": d}})
        self.done.append(name)

    def item(self, item: str) -> tuple:
        """Ein Gegenstand als Quader (flache Bilder bekommen wie in Java einen Bildpunkt Tiefe): (Quader, Bild, Bildgröße, leuchtet)."""
        ref, _ = self.models.pick(self.models.definition(item), "none")[0]
        model = dict(self.models.model(ref))
        if not model["elements"]:
            model["elements"] = flat(self.models.texture(model["textures"]["layer0"]))
        sheet = attach.Sheet(self.models, model)
        if sheet.single:
            path = self.ctx.copy_texture(sheet.single, sheet.single)
        else:
            path = self.pictures.put(f"shot_{item}", sheet.image(sheet.glows))
        return attach.cubes(model, sheet), path, (sheet.width, sheet.height), sheet.glows

    @staticmethod
    def still(matrix, pivot) -> dict:
        return {k: attach.vec(v) for k, v in attach.as_bone(matrix, pivot).items()}

    def thrown(self, name: str) -> None:
        item, damage, power, spread, gravity, spin, size, hit, ground = THROWN[name]
        bola = name == "thrown_bola"
        self.entity(name, {"on_hit": {"impact_damage": {"damage": exactly(damage), "knockback": not bola, "destroy_on_hit": False}, "stick_in_ground": {"shake_time": .35}},
                           "power": power, "gravity": gravity, "uncertainty_base": spread, **({"hit_sound": hit, "hit_ground_sound": ground} if hit else {}), "should_bounce": "if_no_damage_dealt", "stop_on_hurt": True},
                    .3, {"stuck": {"type": "bool", "default": False, "client_sync": True}, **({"wrapped": {"type": "float", "range": [0.0, 4.0], "default": 0.0, "client_sync": True}} if bola else {})})
        cubes, path, sheet, glows = self.item(item)
        pivot = [0, 0, 0]
        bones = [{"name": "body", "pivot": pivot}, {"name": "spin", "parent": "body", "pivot": pivot}, {"name": "item", "parent": "spin", "pivot": pivot, "cubes": cubes}]
        state = [SHAKE, STUCK]
        if bola:
            # flach, um den Knoten wirbelnd; am Boden liegt sie still, um die Beine dreht sie sich langsam und wackelt
            lay = self.still(WORLD @ turn("x", -90) @ scaled(size) @ move(.03, -.09, 0) @ CENTER @ attach.TO_JAVA, pivot)
            wrapped = "query.property('kingdomsatwar:wrapped')"
            state += [f"variable.wrapped = {wrapped};", "variable.turn = variable.wrapped > 0.0 ? query.life_time * -80.0 : (variable.stuck ? (variable.turn ?? 0.0) : query.life_time * -560.0);"]
            moves = {"body": {"position": [0, "variable.wrapped > 0.0 ? 0.0 : (variable.stuck ? 1.1 : 0.0)", 0], "rotation": ["variable.wrapped > 0.0 ? 9.0 * math.sin(query.life_time * 401.0) : 0.0", 0, 0],
                              "scale": f"variable.wrapped > 0.0 ? variable.wrapped / {size} : 1.0"},
                     "spin": {"rotation": [0, "variable.turn", 0]}, "item": lay}
        else:
            ax, ay = point(name)
            tail = scaled(size) @ move(-ax, -ay, 0) @ CENTER @ attach.TO_JAVA
            lay = self.still(FLIGHT @ turn("z", -45) @ tail, pivot)
            moves = {"body": AIM, "item": lay}
            if spin:
                moves["spin"] = {"rotation": [f"variable.stuck ? 0.0 : query.life_time * {spin * 20}", 0, 0]}
            if name == "thrown_axe":          # gesteckt sitzt die Schneide im Holz, der Stiel hängt heraus
                end = self.still(FLIGHT @ turn("x", 180) @ turn("z", -120) @ tail, pivot)
                moves["item"] = {k: [a if abs(a - b) < 2e-3 else f"variable.stuck ? {b} : {a}" for a, b in zip(lay[k], end[k])] for k in lay}
        self.look(name, bones, path, sheet, moves, GLOWING if glows else CUTOUT, state)

    def arrow(self, name: str) -> None:
        picture, base = ARROWS[name]
        star = name == "star_arrow"
        self.entity(name, {"on_hit": {"impact_damage": {"damage": exactly(0), "power_multiplier": base, "ceil_pre_critical_damage": True, "knockback": True, "destroy_on_hit": True}, "stick_in_ground": {"shake_time": .35}},
                           "power": 3.0, "gravity": 0 if star else .05, "uncertainty_base": 1, "hit_sound": "bow.hit", "should_bounce": "if_no_damage_dealt", **({"inertia": 1.0} if star else {})},
                    .25, {"stuck": {"type": "bool", "default": False, "client_sync": True}, **({"look": {"type": "int", "range": [0, 1], "default": 0, "client_sync": True}} if star else {})})
        # zwei gekreuzte Flächen längs der Bahn, hinten die Federn (Java: ArrowModel, 0,9-fach; vier Bildpunkte hoch, fünf Zeilen des Bildes). In Java
        # zeigt die eine Seite die zweite Bildhälfte, und dort stehen die Pfeile der Mod verkehrt herum – hier haben beide Seiten die richtige.
        k, tail = .9, 11 * .9
        side = {"east": {"uv": [0, 0], "uv_size": [16, 5]}, "west": {"uv": [16, 0], "uv_size": [-16, 5]}}
        cubes = [{"origin": attach.vec([0, -2 * k, -4 * k]), "size": attach.vec([0, 4 * k, 16 * k]), "pivot": [0, 0, 0], "rotation": [0, 0, a], "uv": side} for a in (45, -45)]
        back = {"uv": [0, 5], "uv_size": [5, 5]}
        cubes.append({"origin": attach.vec([-2 * k, -2 * k, tail]), "size": attach.vec([4 * k, 4 * k, 0]), "pivot": attach.vec([0, 0, tail]), "rotation": [0, 0, 45], "uv": {"north": back, "south": back}})
        self.look(name, [{"name": "body", "pivot": [0, 0, 0], "cubes": cubes}], self.ctx.copy_texture(f"entity/projectiles/{picture}", f"shot/{picture}"), (32, 32), {"body": AIM}, state=[SHAKE],
                  tail=(0, 0, tail))

    def ice(self, name="ice_chunk") -> None:
        """Ein Klotz Packeis, der sich überschlägt; Gestalt 1 ist der große des Yetis (den Schaden rundum rechnet das Script)."""
        self.entity(name, {"on_hit": {"impact_damage": {"damage": exactly(4), "knockback": True, "destroy_on_hit": False}, "remove_on_hit": {}}, "power": 1.4, "gravity": .05,
                           "uncertainty_base": 1}, .45,
                    {"look": {"type": "int", "range": [0, 1], "default": 0, "client_sync": True}, "held": {"type": "bool", "default": False, "client_sync": True}})
        face = {"uv": [0, 0], "uv_size": [16, 16]}
        cube = {"origin": attach.vec([-8, -8 * .82, -8]), "size": attach.vec([16, 16 * .82, 16]), "uv": {f: face for f in ("north", "south", "east", "west", "up", "down")}}
        pivot = [0, 8, 0]
        cube["origin"][1] = attach.number(cube["origin"][1] + 8)
        bones = [{"name": "body", "pivot": pivot}, {"name": "tumble", "parent": "body", "pivot": pivot}, {"name": "tilt", "parent": "tumble", "pivot": pivot, "rotation": [0, 0, -12], "cubes": [cube]}]
        spin = "(query.property('kingdomsatwar:held') ? 0.0 : query.life_time * (query.property('kingdomsatwar:look') == 1 ? 220.0 : 480.0))"
        self.look(name, bones, "textures/blocks/ice_packed", (16, 16), {"body": {"rotation": [0, f"{spin} * -0.7 - 25.0", 0]}, "tumble": {"rotation": [spin, 0, 0]}}, scale="query.property('kingdomsatwar:look') == 1 ? 0.8 : 0.42", tail=(0, 11, 0))

    def net(self, name="gladiator_net") -> None:
        """Ein rundes Netz mit Gewichten am Rand: öffnet sich, dreht sich und hängt nach hinten durch (vier Viertel, zur Mitte geneigt)."""
        self.entity(name, {"on_hit": {"impact_damage": {"damage": exactly(2), "knockback": False, "destroy_on_hit": False}, "remove_on_hit": {}}, "power": 1.15, "gravity": .035,
                           "uncertainty_base": 1}, .4)
        r = .85 * 16
        lean = 180 / math.pi * math.atan2(.35, .85) * .9
        cubes = []
        for sx, sy in ((1, 1), (-1, 1), (-1, -1), (1, -1)):
            # Bild wie in Java: u wächst mit x, v mit y (y nach oben) – in der Datei beginnt die Nordseite links oben bei (x klein, y groß)
            u, v = (16 if sx > 0 else 0), (16 if sy > 0 else 0)
            axis = np.array([-sy, sx, 0]) / math.sqrt(2)          # quer zur Winkelhalbierenden
            m = np.eye(4)
            a = math.radians(lean)
            cross = np.array([[0, -axis[2], axis[1]], [axis[2], 0, -axis[0]], [-axis[1], axis[0], 0]])
            m[:3, :3] = np.eye(3) + math.sin(-a) * cross + (1 - math.cos(a)) * cross @ cross
            corner = np.array([sx, sy, 0]) * r / 2
            if (m[:3, :3] @ corner)[2] < 0:          # der Rand gehört nach hinten (+z)
                m[:3, :3] = m[:3, :3].T
            north = {"uv": [u, v + 16], "uv_size": [16, -16]}
            cubes.append({"origin": attach.vec([0 if sx > 0 else -r, 0 if sy > 0 else -r, 0]), "size": attach.vec([r, r, 0]), "pivot": [0, 0, 0], "rotation": attach.vec(attach.file_angles(m), 2),
                          "uv": {"north": north, "south": {"uv": [u + 16, v + 16], "uv_size": [-16, -16]}}})
        bones = [{"name": "body", "pivot": [0, 0, 0]}, {"name": "spin", "parent": "body", "pivot": [0, 0, 0], "cubes": cubes}]
        self.look(name, bones, self.ctx.copy_texture("entity/ventor/net", "shot/net"), (32, 32),
                  {"body": {"rotation": AIM["rotation"]}, "spin": {"rotation": [0, 0, "query.life_time * 401.0"], "scale": "math.clamp(query.life_time * 2.86, 0.25, 1.0)"}}, state=["variable.shake = 0.0;"])

    def trident(self, name="storm_trident") -> None:
        self.entity(name, {"on_hit": {"impact_damage": {"damage": exactly(9), "knockback": True, "destroy_on_hit": False}, "stick_in_ground": {"shake_time": 0}}, "power": 2.5, "gravity": .05,
                           "liquid_inertia": .99, "uncertainty_base": 1, "hit_sound": "item.trident.hit", "hit_ground_sound": "item.trident.hit_ground", "should_bounce": "if_no_damage_dealt", "stop_on_hurt": True}, .35,
                    {"stuck": {"type": "bool", "default": False, "client_sync": True}, "returning": {"type": "bool", "default": False, "client_sync": True}})
        shot = self.ctx.drawings[name]
        parts = [dict(p) for p in next(iter(shot["models"].values()))["geometry"]]
        for p in parts:
            if p["name"] == "root":
                p["at"], p["rot"] = [0, 0, 0], [0, 0, 0]
        textures = f"{MOD}:textures/entity/ventor/"
        picture = self.pictures.glowing(name, textures + "ventor.png", textures + "ventor_glow.png")
        size = self.pictures.load(textures + "ventor.png").size
        geometry, _ = rig.geometry("x", parts, size)
        # Modell (Datei, y = 24 - y) -> Java-Bildpunkte -> Flug. Zinken voran und mittig auf der Bahn, wie es der Java-Zeichner beschreibt – gerechnet
        # fliegt er dort verkehrt herum (die Zinken liegen im Modell bei -y; er dreht um -90 statt 90 Grad und schiebt in die falsche Richtung)
        lay = self.still(WORLD @ turn("x", 90) @ scaled(-1.1, -1.1, 1.1) @ move(0, 10.7 / 16, 0) @ scaled(1 / 16) @ move(0, 24, 0) @ np.diag([1.0, -1, 1, 1]), [0, 0, 0])
        bones = [{"name": "body", "pivot": [0, 0, 0]}, {"name": "way", "parent": "body", "pivot": [0, 0, 0]}, {"name": "lay", "parent": "way", "pivot": [0, 0, 0]}]
        for b in geometry["minecraft:geometry"][0]["bones"]:
            bones.append({**b, "name": "t_" + b["name"], "parent": "t_" + b["parent"] if "parent" in b else "lay"})
        self.look(name, bones, picture, size, {"body": AIM, "way": {"rotation": [0, "query.property('kingdomsatwar:returning') ? 180.0 : 0.0", 0]}, "lay": lay}, GLOWING, ["variable.shake = 0.0;"], reach=4, tail=(0, 0, 10))

    def board(self, name: str, size: float, textures: dict, picture=None, bright=False) -> None:
        """Ein Bild, das immer zum Betrachter schaut."""
        s = size * 16
        cube = {"origin": attach.vec([-s / 2, 4 - s / 2, 0]), "size": attach.vec([s, s, 0]), "uv": {"north": {"uv": [0, 0], "uv_size": [16, 16]}, "south": {"uv": [16, 0], "uv_size": [-16, 16]}}}
        self.look(name, [{"name": "body", "pivot": [0, 4, 0], "cubes": [cube]}], picture, (16, 16), {"body": FACE}, textures=textures, bright=bright)

    def web(self, name="star_web_shot") -> None:
        self.entity(name, {"on_hit": {"remove_on_hit": {}}, "power": 1.2, "gravity": .05, "uncertainty_base": 1}, .3)
        self.board(name, .7, None, self.ctx.copy_texture("block/star_web", "block/star_web"), True)

    def potion(self, name="thrown_potion") -> None:
        """Wurf- und Verweiltränke der Mod: `look` ist die Nummer in POTIONS (scripts/data/shots.js)."""
        from .potions import thrown_pictures
        pictures = thrown_pictures(self.ctx)
        self.entity(name, {"on_hit": {"remove_on_hit": {}}, "power": .5, "gravity": .05, "angle_offset": -20.0, "hit_sound": "glass"}, .25,
                    {"look": {"type": "int", "range": [0, len(pictures) - 1], "default": 0, "client_sync": True}})
        self.board(name, .5, {f"look{i}": path for i, path in enumerate(pictures.values())})
        damage = {f"{MOD}:{k}": v[1] for k, v in THROWN.items()} | {f"{MOD}:ice_chunk": 4, f"{MOD}:gladiator_net": 2, f"{MOD}:storm_trident": 9}
        self.ctx.write("bp", "scripts/data/shots.js", "// Erzeugt von tools/kaw/shots.py.\n/** Reihenfolge der Bilder von kingdomsatwar:thrown_potion (Eigenschaft kingdomsatwar:look). */\nexport const POTIONS = "
                       + json.dumps(list(pictures)) + ";\n/** Schaden eigener Geschosse vor der Rüstung (bei Pfeilen hängt er am Tempo). */\nexport const DAMAGE = " + json.dumps(damage) + ";\n")

    def finish(self) -> None:
        self.controllers["controller.render.kaw.shot"] = {"geometry": "Geometry.default", "materials": [{"*": "Material.default"}], "textures": ["Texture.default"]}
        self.controllers["controller.render.kaw.shot_bright"] = {**self.controllers["controller.render.kaw.shot"], "ignore_lighting": True}
        self.ctx.write("rp", "animations/kaw_shots.animation.json", {"format_version": "1.8.0", "animations": self.animations})
        self.ctx.write("rp", "render_controllers/kaw_shots.render_controllers.json", {"format_version": "1.8.0", "render_controllers": self.controllers})


def run(ctx) -> None:
    shots = Shots(ctx)
    for name in THROWN:
        shots.thrown(name)
    for name in ARROWS:
        shots.arrow(name)
    shots.ice()
    shots.net()
    shots.trident()
    shots.web()
    shots.potion()
    shots.finish()
    ctx.report(f"{len(shots.done)} Geschosse")
