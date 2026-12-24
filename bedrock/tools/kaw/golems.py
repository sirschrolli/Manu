"""Golems und ihre Geschwister: was die Aufzeichnung nicht zeigt, und was das Spiel von seinen eigenen Wesen erwartet.

  Eisenwächter   Risse je nach Schaden, flackernde Glut, Rauch aus dem Abzug, die Mohnblume in der Hand
  Kupferknecht   Blume auf dem Blitzableiter, Arme mit Last; seine Statuen: Den Block `minecraft:copper_golem_statue` zeichnet das Spiel mit den Modellen
                 `standing`, `sitting`, `running`, `star` und den Bildern `default`, `exposed`, `weathered`, `oxidized` aus der Beschreibung des Wesens
  Schneemann     Kürbis auf dem Kopf (die Bilder nennt sie nur, das Spiel hat sie), geschoren Möhrennase und Mütze (Schalter in entity_table)
  Schreinling    klammert sich an jede Seite, der Deckel hebt sich; die Namen des Spiels (für seine Kisten) bleiben, wie sie waren

Die Aufzeichnung selbst macht entities.py; dieser Schritt liest das fertige Wesen und ergänzt es."""
import copy
import json

import numpy as np
from PIL import Image

from . import rig

STEP = 46

RISSE = ("high", "medium", "low")
#: So hell flackert die Glut: Stufen statt einer Formel für die Deckkraft (die nimmt nicht jede Zeichenart an)
FLICKER = (0.62, 0.74, 0.86, 1.0)


class Figure:
    """Ein fertig gebautes Wesen: Beschreibung, Zeichner, Modelle, Bewegungen."""

    def __init__(self, ctx, name):
        self.ctx, self.name = ctx, name
        self.paths = {"entity": f"entity/{name}.entity.json", "render": f"render_controllers/{name}.render_controllers.json", "geo": f"models/entity/{name}.geo.json",
                      "anim": f"animations/{name}.animation.json", "states": f"animation_controllers/{name}.animation_controllers.json"}
        self.files = {k: json.loads((ctx.rp / p).read_text(encoding="utf-8")) for k, p in self.paths.items() if (ctx.rp / p).is_file()}
        self.ready = "entity" in self.files
        if self.ready:
            self.look = self.files["entity"]["minecraft:client_entity"]["description"]
            self.controllers = self.files["render"]["render_controllers"]
            self.models = self.files["geo"]["minecraft:geometry"]
            self.animations = self.files.setdefault("anim", {"format_version": "1.8.0", "animations": {}})["animations"]
            self.scripts = self.look.setdefault("scripts", {})

    def model(self, suffix=""):
        return next(g for g in self.models if g["description"]["identifier"] == f"geometry.kaw.{self.name}{suffix}")

    def add_model(self, identifier, bones, size, like=None):
        """Legt ein Modell an (oder ersetzt es, wenn der Schritt noch einmal läuft)."""
        like = (like or self.model())["description"]
        self.models[:] = [g for g in self.models if g["description"]["identifier"] != identifier]
        self.models.append({"description": {**like, "identifier": identifier, "texture_width": size[0], "texture_height": size[1]}, "bones": bones})
        return identifier

    def skeleton(self, model=None):
        """Dieselben Knochen ohne Kästen: Darauf sitzt, was sich mitbewegt, aber ein eigenes Bild hat."""
        return [{k: v for k, v in b.items() if k in ("name", "parent", "pivot", "rotation")} for b in (model or self.model())["bones"]]

    def layer(self, label, textures, geometry="default", material="default", index=None, when=None, before=None, **more):
        """Eine Schicht mehr: `textures` ist ein Bild oder eine Liste (dann wählt `index`)."""
        single = isinstance(textures, str)
        for i, path in enumerate([textures] if single else textures):
            self.look["textures"][label if single else f"{label}_{i}"] = path
        controller = {"geometry": f"Geometry.{geometry}", "materials": [{"*": f"Material.{material}"}], "textures": [f"Texture.{label}"], **more}
        if not single:
            controller["arrays"] = {"textures": {"Array.wahl": [f"Texture.{label}_{i}" for i in range(len(textures))]}}
            controller["textures"] = [f"Array.wahl[{index}]"]
        key = f"controller.render.kaw.{self.name}.{label}"
        self.controllers[key] = controller
        order = [entry for entry in self.look["render_controllers"] if (entry if isinstance(entry, str) else next(iter(entry))) != key]
        at = next((i for i, entry in enumerate(order) if entry == f"controller.render.kaw.{self.name}.{before}"), len(order))
        order.insert(at, {key: when} if when else key)
        self.look["render_controllers"] = order

    def play(self, name, bones, when=None, weight=None, **more):
        """Eine Bewegung mehr; `when` oder `weight` ist die Formel dafür (sonst läuft sie immer)."""
        key = f"animation.kaw.{self.name}.{name}"
        self.animations[key] = {"loop": True, **more, **({"bones": bones} if bones else {})}
        self.look.setdefault("animations", {})[name] = key
        rule = when or weight
        order = [e for e in self.scripts.get("animate", []) if (e if isinstance(e, str) else next(iter(e))) != name]
        self.scripts["animate"] = order + [{name: rule} if rule else name]

    def stop(self, name):
        """Nimmt eine Bewegung der Aufzeichnung heraus (dieser Schritt macht sie besser)."""
        self.animations.pop(self.look.get("animations", {}).pop(name, None), None)
        self.scripts["animate"] = [e for e in self.scripts.get("animate", []) if (e if isinstance(e, str) else next(iter(e))) != name]

    def start(self, line):
        lines = self.scripts.setdefault("initialize", [])
        if line not in lines:
            lines.append(line)

    def before(self, line):
        lines = self.scripts.setdefault("pre_animation", [])
        if line not in lines:
            lines.append(line)

    def own_names(self):
        """Das Spiel sucht unter `default` seine eigenen Bilder und Modelle: Was von uns ist, heißt danach `kaw`."""
        for kind, title in (("textures", "Texture"), ("geometry", "Geometry")):
            names = self.look[kind]
            if "kaw" not in names:
                names["kaw"] = names.pop("default")
                text = json.dumps(self.controllers).replace(f'"{title}.default"', f'"{title}.kaw"')
                self.controllers.clear()
                self.controllers.update(json.loads(text))

    def save(self):
        for kind, value in self.files.items():
            if kind != "anim" or self.animations:
                self.ctx.rewrite("rp", self.paths[kind], value)


def put(ctx, path, image):
    target = ctx.rp / f"{path}.png"
    ctx._make_room(target)
    target.parent.mkdir(parents=True, exist_ok=True)
    image.save(target)
    return path


def picture(ctx, java):
    return Image.open(ctx.source(f"assets/kingdomsatwar/textures/entity/{java}.png")).convert("RGBA")


def flower(name, parent, tip, size, rotation=(0, 0, 0)):
    """Eine Blume wie der Block: zwei gekreuzte Blätter; `tip` ist der Fuß des Stiels, von dort wächst sie nach oben (oder wohin die Drehung zeigt)."""
    x, y, z = tip
    leaf = {"origin": rig.vec(x - size / 2, y, z), "size": [size, size, 0], "pivot": rig.vec(x, y, z), "uv": {side: {"uv": [0, 0], "uv_size": [16, 16]} for side in ("north", "south")}}
    return {"name": name, "parent": parent, "pivot": rig.vec(x, y, z), "rotation": list(rotation), "cubes": [{**leaf, "rotation": [0, turn, 0]} for turn in (45, -45)]}


# ------------------------------------------------------------------------------------------------ Eisenwächter
def iron(ctx):
    f = Figure(ctx, "iron_golem")
    if not f.ready:
        return
    # Risse: unter drei Vierteln, der Hälfte und einem Viertel seiner 100 Leben
    paths = [ctx.copy_texture(f"entity/iron_golem/risse_{level}", f"entity/iron_golem_risse/{level}") for level in RISSE]
    f.layer("risse", paths, index="math.clamp(math.floor(query.health / 25), 0, 2)", when="query.health < 75", before="s1")
    # Glut: statt eines Bilds je Gestalt vier Helligkeiten
    glow = f.controllers["controller.render.kaw.iron_golem.s1"]
    looks = [key for key in f.look["textures"] if key.startswith("s1_") and key.count("_") == 1]
    names = []
    for key in sorted(looks, key=lambda k: int(k[3:])):
        base = np.asarray(Image.open(ctx.rp / f"{f.look['textures'][key]}.png").convert("RGBA")).astype(np.uint16)
        for i, strength in enumerate(FLICKER):
            dim = base.copy()
            dim[..., 3] = (dim[..., 3] * strength + 0.5).astype(np.uint16)
            f.look["textures"][f"{key}_{i}"] = put(ctx, f"textures/kaw/entity/iron_golem_glut/{key[3:]}_{i}", Image.fromarray(dim.astype(np.uint8), "RGBA"))
            names.append(f"Texture.{key}_{i}")
    glow["arrays"] = {"textures": {"Array.look": names}}
    glow["textures"] = [f"Array.look[variable.look * {len(FLICKER)} + variable.glut]"]
    f.before("variable.glut = math.clamp(math.floor(1.7 + 1.5 * math.sin(query.life_time * 355) + 0.9 * math.sin(query.life_time * 1948 + 75)), 0, 3);")
    # Rauch aus dem Abzug auf dem Rücken, mehr, wenn er kämpft
    for model in f.models:
        for bone in model["bones"]:
            if bone["name"] == "body":
                bone["locators"] = {"abzug": [0, 38.7, 5.4]}
    f.look["particle_effects"] = {"rauch": "kingdomsatwar:smoke"}
    puff = {"effect": "rauch", "locator": "abzug", "bind_to_actor": False, "pre_effect_script": "variable.motion.x = 0; variable.motion.y = 0.04; variable.motion.z = 0; variable.count = 1;"}
    f.play("smoke", None, when="!query.has_target", animation_length=0.45, particle_effects={"0.0": puff})
    f.play("smoke_fight", None, when="query.has_target", animation_length=0.15, particle_effects={"0.0": puff})
    # Die Mohnblume: Er reicht sie Dorfbewohnern (scripts/helpers) und dem Kupferknecht (von selbst)
    gives = "variable.offer_flower_tick > 0 || query.is_item_name_any('slot.weapon.mainhand', 'minecraft:poppy')"
    skeleton = [b for b in f.skeleton() if not b["name"].endswith("Item")]
    for model in f.models:                                       # die Blume zeichnen wir selbst
        model["bones"] = [b for b in model["bones"] if not b["name"].endswith("Item")]
    f.look.pop("enable_attachables", None)
    f.look["geometry"]["mohn"] = f.add_model("geometry.kaw.iron_golem_mohn", skeleton + [flower("mohn", "rightArm", (-11, 6, -3), 8, (90, 0, 0))], (16, 16))
    f.layer("mohn", "textures/blocks/flower_rose", geometry="mohn", when=gives)
    f.play("flower", {"rightArm": {"rotation": ["-45.8 + 1.4 * math.sin(query.life_time * 100) - this", "0 - this", "0 - this"]}}, when=gives)
    # Der Hieb: beide Arme schwingen in einer halben Sekunde über den Kopf und zurück (IronGolemModel, zehn Ticks)
    f.stop("attack_ticks_remaining")
    f.scripts["pre_animation"] = [line for line in f.scripts["pre_animation"] if "p_attack_ticks_remaining" not in line]
    f.scripts["initialize"] = [line for line in f.scripts["initialize"] if "p_attack_ticks_remaining" not in line]
    swing = "-114.6 + 34.4 * (math.abs(math.mod(variable.attack_animation_tick - query.frame_alpha, 10) - 5) - 2.5) - this"
    f.play("smash", {arm: {"rotation": [swing, "0 - this", "0 - this"]} for arm in ("rightArm", "leftArm")}, when="variable.attack_animation_tick > 0")
    f.save()


# ------------------------------------------------------------------------------------------------ Kupferknecht
#: Haltungen der Statue (CopperServantStatue): Knochen -> Drehung in Grad; die sitzende sinkt um 3,5 Bildpunkte
POSES = {
    "standing": {},
    "sitting": {"rightLeg": (-90, 0, 0), "leftLeg": (-90, 0, 0), "rightArm": (-31.5, 0, 0), "leftArm": (-31.5, 0, 0), "head": (6.9, 0, 0)},
    "running": {"body": (8, 0, 0), "head": (-5.7, 0, 0), "rightArm": (-57.3, 0, 0), "leftArm": (49.8, 0, 0), "rightLeg": (-48.7, 0, 0), "leftLeg": (43, 0, 0)},
    "star": {"rightArm": (0, 0, 110), "leftArm": (0, 0, -110), "rightLeg": (0, 0, 14.9), "leftLeg": (0, 0, -14.9)},
}
SUNK = {"sitting": 3.5}
STAGES = {"default": "", "exposed": "_exposed", "weathered": "_weathered", "oxidized": "_oxidized"}


def statue(model, pose):
    """Der Kupferknecht, in einer Haltung erstarrt."""
    # „rightItem“ bleibt: Denselben Modellen gibt das Spiel auch, was der lebende Kupferknecht zu den Truhen trägt
    bones = copy.deepcopy([b for b in model["bones"] if b["name"] != "leftItem"])
    down = SUNK.get(pose, 0)
    for bone in bones:
        bone["pivot"][1] = round(bone["pivot"][1] - down, 4)
        for cube in bone.get("cubes", ()):
            cube["origin"][1] = round(cube["origin"][1] - down, 4)
            if "pivot" in cube:
                cube["pivot"][1] = round(cube["pivot"][1] - down, 4)
        turn = POSES[pose].get(bone["name"])
        if turn:
            bone["rotation"] = [round(a + b, 3) for a, b in zip(bone.get("rotation", (0, 0, 0)), turn)]
    return bones


def shorten(motion, seconds):
    """Schneidet eine Bewegung ab; was dann noch nicht wieder in Ruhe ist, kehrt am Ende dorthin zurück."""
    motion["animation_length"] = seconds
    for bone in motion["bones"].values():
        for kind, keys in bone.items():
            if isinstance(keys, dict):
                kept = {t: v for t, v in keys.items() if float(t) < seconds}
                bone[kind] = {**kept, f"{seconds:g}": keys[min(keys, key=float)]}


def look_around(ctx, f):
    """Alle zwölf Sekunden dreht er im Stehen den Kopf einmal rundherum, mit Knarren, das vom Grünspan abhängt."""
    record = ctx.models["copper_golem"]["animations"]["state:idleAnimationState"]
    bones, seconds = rig.gesture(record["run"], record["rest"])
    key = f"animation.kaw.{f.name}.look_around"
    f.animations[key] = {"animation_length": seconds, "bones": bones}
    f.look["animations"]["look_around"] = key
    f.start("variable.takt = math.random(0, 12);")
    sounds = {"dreh": "mob.copper_golem.spin", "dreh_alt": "mob.copper_golem.weathered.spin", "dreh_gruen": "mob.copper_golem.oxidized.spin"}
    f.look["sound_effects"] = sounds
    now = "math.mod(query.life_time + variable.takt, 12) < 0.3 && query.modified_move_speed < 0.01 && variable.truhe == 'none'"
    stage = {"dreh": "variable.look < 2", "dreh_alt": "variable.look == 2", "dreh_gruen": "variable.look == 3"}
    turning = {name: {"animations": ["look_around"], "sound_effects": [{"effect": name}], "transitions": [{"ruhe": "query.all_animations_finished || query.modified_move_speed > 0.05"}],
                      "blend_transition": 0.2} for name in sounds}
    controller = f"controller.animation.kaw.{f.name}.look_around"
    f.files.setdefault("states", {"format_version": "1.10.0", "animation_controllers": {}})["animation_controllers"][controller] = {
        "initial_state": "ruhe", "states": {"ruhe": {"transitions": [{name: f"{now} && {rule}"} for name, rule in stage.items()]}, **turning}}
    f.look["animations"]["c_look_around"] = controller
    f.scripts["animate"] = [e for e in f.scripts["animate"] if e != "c_look_around"] + ["c_look_around"]


def copper(ctx):
    f = Figure(ctx, "copper_golem")
    if not f.ready:
        return
    f.own_names()
    own = f.model()
    size = own["description"]["texture_width"], own["description"]["texture_height"]
    # Kennungen und Bildpfade des Spiels, Inhalt von uns: So stimmt die Statue, ganz gleich, woher das Spiel sie sich holt
    for pose in POSES:
        identifier = "geometry.copper_golem" + ("" if pose == "standing" else "." + pose)
        f.look["geometry"][pose] = f.add_model(identifier, statue(own, pose), size)
    f.look["geometry"]["default"] = "geometry.copper_golem"
    for (name, suffix), stage in zip(STAGES.items(), ("kupfer", "angelaufen", "verwittert", "oxidiert")):
        f.look["textures"][name] = put(ctx, f"textures/entity/copper_golem/copper_golem{suffix}", picture(ctx, f"copper_golem/{stage}"))
    # Die Blume auf dem Blitzableiter: Ihr Stiel steckt in der Spitze
    head = next(b for b in own["bones"] if b["name"] == "head")
    rod = max(head["cubes"], key=lambda c: c["origin"][1] + c["size"][1])
    tip = (rod["origin"][0] + rod["size"][0] / 2, rod["origin"][1] + rod["size"][1] - 1, rod["origin"][2] + rod["size"][2] / 2)
    f.look["geometry"]["blume"] = f.add_model("geometry.kaw.copper_golem_blume", f.skeleton() + [flower("blume", "head", tip, 9)], (16, 16))
    f.layer("blume", "textures/blocks/flower_rose", geometry="blume", when="query.property('minecraft:has_flower')")
    # Der Aufziehschlüssel dreht sich ohne Ende, beim Laufen schneller
    f.stop("idle")
    f.start("variable.key = math.random(0, 360);")
    f.before("variable.key = math.mod(variable.key + query.delta_time * (45.8 + 252 * math.min(query.modified_move_speed, 1)), 360);")
    f.play("key", {"key": {"rotation": [0, 0, "variable.key"]}})
    # An der Truhe: Die Aufzeichnung zeigt jede Bewegung viermal hintereinander, eine dauert drei Sekunden
    for name, motion in f.animations.items():
        if ".interaction_" in name:
            shorten(motion, 3.0)
    look_around(ctx, f)
    # Mit einem Gegenstand in den Händen hält er beide Arme vor sich
    loaded = "query.is_item_equipped('main_hand')"
    f.before(f"variable.last = math.clamp((variable.last ?? 0) + ({loaded} ? query.delta_time : -query.delta_time) * 5, 0, 1);")
    f.play("carry", {arm: {"rotation": ["-50 - this", "0 - this", "0 - this"]} for arm in ("rightArm", "leftArm")}, weight="variable.last")
    f.save()


# ------------------------------------------------------------------------------------------------ Schneemann
def snow(ctx):
    f = Figure(ctx, "snow_golem")
    if not f.ready:
        return
    # Der Kürbis der Aufzeichnung ist ein Block, um 0,625 verkleinert: zehn Bildpunkte breit, auf der obersten Kugel
    sides = {"kuerbis_vorn": ("textures/blocks/pumpkin_face_off", ("north",)), "kuerbis_seite": ("textures/blocks/pumpkin_side", ("south", "east", "west")),
             "kuerbis_oben": ("textures/blocks/pumpkin_top", ("up", "down"))}
    for label, (path, faces) in sides.items():
        cube = {"origin": [-5, 20.517, -5], "size": [10, 10, 10], "uv": {side: {"uv": [0, 0], "uv_size": [16, 16]} for side in faces}}
        f.look["geometry"][label] = f.add_model(f"geometry.kaw.snow_golem_{label}", f.skeleton() + [{"name": "kuerbis", "parent": "head", "pivot": [0, 20, 0], "cubes": [cube]}], (16, 16))
        f.layer(label, path, geometry=label, when="!query.is_sheared")
    f.save()


# ------------------------------------------------------------------------------------------------ Schreinling
COLORS = ["undyed", "white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "silver", "cyan", "purple", "blue", "brown", "green", "red", "black"]


def attached():
    """Drehung und Versatz der Wurzel, je nachdem, woran er sich klammert (0 Boden, 1 Decke, 2 Norden, 3 Süden, 4 Westen, 5 Osten): Er dreht sich um die
    Mitte seines Blocks. Bodenlage = keine Drehung; an der Wand zeigt sein Fuß zu ihr."""
    from .entity_looks import euler
    # In der Datei zeigt x wie in der Welt, z entgegengesetzt (Bedrock stellt Wesen mit Blick nach Süden auf)
    foot = {0: (0, -1, 0), 1: (0, 1, 0), 2: (0, 0, 1), 3: (0, 0, -1), 4: (-1, 0, 0), 5: (1, 0, 0)}
    out = {}
    for face, to in foot.items():
        to = np.array(to, float)
        axis = np.cross([0, -1, 0], to)
        cos = float(np.dot([0, -1, 0], to))
        if abs(cos) > 0.99:
            m = np.eye(3) if cos > 0 else np.diag([1.0, -1.0, -1.0])
        else:                                                    # Vierteldrehung um die Achse, die beides verbindet (Rodrigues)
            k = np.array([[0, -axis[2], axis[1]], [axis[2], 0, -axis[0]], [-axis[1], axis[0], 0]])
            m = np.eye(3) + k + k @ k
        arm = np.array([0, -16.0, 0])                            # von der Wurzel (24 hoch) zur Mitte des Blocks (8 hoch)
        out[face] = [round(float(v), 2) for v in euler(m)], [round(float(v), 2) for v in arm - m @ arm]
    return out


def by_face(values):
    """Eine Formel, die je Seite eine Zahl liefert."""
    text = "0"
    for face, value in values.items():
        if value:
            text = f"variable.Shulker.FacingDirection == {face} ? {value:g} : ({text})" if text != "0" else f"variable.Shulker.FacingDirection == {face} ? {value:g} : 0"
    return text


def soften(image):
    """Die glimmenden Zeichen in den vier Bogennischen sehen klein wie Kreuze aus – hier sind es Rauten (Leuchten steckt in der Deckkraft, siehe entity_looks)."""
    a = np.asarray(image).copy()
    y, x = np.mgrid[37:48, 0:128]
    middle = x // 32 * 32 + 15.5
    niche = a[37:48, 0:128]
    signs = (niche[..., 3] < 200) & (abs(x - middle) < 7)
    if signs.any():
        light = niche[signs][niche[signs][:, 3].argmin()].copy()
        soft = niche[signs][niche[signs][:, 3].argmax()].copy()
        niche[signs] = a[42, 10]
        far = abs(x - middle) / 3.7 + abs(y - 42.5) / 4.7
        ring = (far > 0.5) & (far <= 1.0)
        niche[ring] = light
        niche[ring & ((x + y) % 3 == 0)] = soft
    return Image.fromarray(a, "RGBA")


def shrine(ctx):
    f = Figure(ctx, "shulker")
    if not f.ready:
        return
    f.own_names()
    for path in {path for path in f.look["textures"].values() if path.startswith("textures/kaw/entity/shulker/")}:
        put(ctx, path, soften(Image.open(ctx.rp / f"{path}.png").convert("RGBA")))
    for color in COLORS:
        f.look["textures"][color] = f"textures/entity/shulker/shulker_{color}"
    f.look["geometry"]["default"] = "geometry.shulker.v1.8"
    places = attached()
    f.play("facing", {"root": {"rotation": [by_face({face: place[0][i] for face, place in places.items()}) for i in range(3)],
                               "position": [by_face({face: place[1][i] for face, place in places.items()}) for i in range(3)]}})
    f.stop("idle")                                               # (der Kopf war mit Blick nach hinten aufgezeichnet)
    f.play("look", {"head": {"rotation": ["query.target_x_rotation", "query.target_y_rotation", 0]}})
    # Der Deckel (ShulkerModel): Er steigt um bis zu einen Block, dreht sich dabei und schaukelt, wenn er weit offen ist
    f.before("variable.auf = variable.Shulker.PeekAmount ?? 0;")
    f.play("lid", {"lid": {"position": [0, "8 - 8 * math.sin(90 + variable.auf * 180) + (variable.auf > 0.5 ? math.sin(query.life_time * 114.6) * 0.7 : 0)", 0],
                           "rotation": [0, "variable.auf > 0.3 ? math.pow(1 - math.sin(90 + variable.auf * 180), 4) * 22.5 : 0", 0]}})
    f.save()


def run(ctx):
    for make in (iron, copper, snow, shrine):
        make(ctx)
    ctx.report("Eisenwächter, Kupferknecht mit Statuen, Schneemann, Schreinling ergänzt")
