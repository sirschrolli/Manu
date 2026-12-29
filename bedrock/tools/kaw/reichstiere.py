"""Der Kriegshund und der Streitwagen der Reiche (seit Java 2.0): Modelle aus client/model/geom, ihre Bewegungen aus `setupAnim` der Java-Modelle abgetastet (modellspiel.py).

Was sie gerade tun, sagt die Eigenschaft `kingdomsatwar:tat` (0: nichts Besonderes); laufen, atmen, sich umsehen und in der Kurve liegen rechnet das Gerät selbst aus dem Weg des Wesens.
Jede Bewegung ist der Unterschied zur Ruhe; ihr Gewicht wandert weich, so schnell wie in Java (Anim.follow)."""
import math
import re

import numpy as np
from PIL import Image

from . import javageo, modellspiel, rig
from .blockrules import DYES
from .rig import rnd

ROOT, P = "assets/kingdomsatwar", "query.property('kingdomsatwar:{}')".format
#: Eigenschaft `tat` des Hunds: die Reihenfolge von WarHoundEntity (CROUCH, LEAP, HOLD, DAZED, BARK, LIE), ab 1
HOUND = {"duckt": 1, "springt": 2, "beisst": 3, "benommen": 4, "bellt": 5, "liegt": 6}
COATS, TEAMS = ("gestromt", "schwarz", "falb", "grau"), ("rappen", "braune", "schimmel", "fuechse")
#: walkAnimationPos -> Phase der Beine (LivingEntityRenderer), im Galopp etwas langsamer
STEP, ROUND = 0.6662, 2 * math.pi


def tinted(ctx, folder, info) -> np.ndarray:
    """Decke und Borte in den Farben eines Reichs, übereinander gelegt (WarHoundRenderer, WarChariotRenderer: die Borte in der Wappenfarbe, ist die gleich, in der dritten)."""
    sheet = lambda name: np.array(Image.open(ctx.source(f"{ROOT}/textures/entity/{folder}/{name}.png")).convert("RGBA")).astype(float)  # noqa: E731
    trim = info["accent"] if info["charge"] == info["field"] else info["charge"]
    out = None
    for name, color in (("decke", info["field"]), ("borte", trim)):
        layer, value = sheet(name), DYES[color]
        layer[..., :3] *= np.array([value >> 16 & 255, value >> 8 & 255, value & 255]) / 255
        if out is None:
            out = layer
        else:
            on = layer[..., 3] > 25
            out[on] = layer[on]
    return np.round(out).clip(0, 255).astype(np.uint8)


class Beast:
    """Ein Wesen aus einem Java-Modell: Geometrie, Bilder, Bewegungen, Mischung."""

    def __init__(self, scene, name, java, folder):
        self.scene, self.ctx, self.name, self.java, self.folder = scene, scene.ctx, name, java, folder
        self.parts = javageo.parts(self.ctx, f"{java}Geometry")
        text = next((self.ctx.main.parent / "java").glob(f"**/client/model/geom/{java}Geometry.java")).read_text(encoding="utf-8")
        self.size = [int(re.search(rf"TEXTURE_{side} = (\d+)", text)[1]) for side in ("WIDTH", "HEIGHT")]
        self.animations, self.animate, self.start, self.before = {}, [], [], []

    def sample(self, numbers=None, **clips) -> dict:
        return modellspiel.play(self.ctx, f"client/model/creature/{self.java}Model", self.parts, clips, numbers)

    def put(self, name, bones, weight=None, **more):
        """`weight`: Molang; ohne: immer ganz."""
        if not bones:
            return
        key = f"animation.kaw.reich.{self.name}.{name}"
        self.scene.animations[key] = {"loop": True, **more, "bones": bones}
        self.animations[name] = key
        self.animate.append({name: weight} if weight else name)

    def soft(self, name, goal, rate):
        """Eine Größe, die ihrem Ziel weich folgt (Anim.follow: `rate` je Sekunde)."""
        self.start.append(f"variable.{name} = 0;")
        self.before.append(f"variable.{name} = variable.{name} + (({goal}) - variable.{name}) * math.min(1, {rate} * query.delta_time);")

    def cycle(self, series, rest, count, length, share=None):
        """Eine geschlossene Schleife aus `count` Bildern, die `length` Sekunden dauert."""
        moves = rig.minus(rig.tracks(series, count), rig.tracks(rest, 1)) if rest else rig.tracks(series, count)
        closed = {p: {k: np.concatenate([v[:count], v[:1]]) for k, v in e.items()} for p, e in moves.items()}
        return rig.clip(closed, np.arange(count + 1) * (length / count))

    def finish(self, textures, layers, bounds, scale=None, breaks=False):
        from .reiche import living
        file, _ = rig.geometry(f"geometry.kaw.{self.name}", self.parts, self.size)
        file["minecraft:geometry"][0]["description"].update(bounds)
        self.ctx.write("rp", f"models/entity/{self.name}.geo.json", file)
        renders = []
        for layer, (names, pick) in layers.items():
            key = f"controller.render.kaw.reich.{self.name}_{layer}"
            self.scene.renders[key] = {"arrays": {"textures": {"Array.bild": [f"Texture.{n}" for n in names]}}, "geometry": "Geometry.default", "materials": [{"*": "Material.default"}],
                                       "textures": [f"Array.bild[{pick}]"]}
            renders.append(key)
        self.ctx.rewrite("rp", f"entity/{self.name}.entity.json", {"format_version": "1.10.0", "minecraft:client_entity": {"description": {
            "identifier": f"kingdomsatwar:{self.name}", "min_engine_version": "1.26.0", "materials": {"default": "entity_alphatest"}, "textures": textures, "geometry": {"default": f"geometry.kaw.{self.name}"},
            "animations": self.animations, "scripts": {"initialize": self.start, "pre_animation": self.before, "animate": self.animate, **({"scale": scale} if scale else {})}, "render_controllers": living(renders) if breaks else renders}}})

    def pictures(self, coats, designs, infos) -> dict:
        from .reichskleider import save
        out = {}
        for coat in coats:
            pixels = np.array(Image.open(self.ctx.source(f"{ROOT}/textures/entity/{self.folder}/{coat}.png")).convert("RGBA"))
            out[coat] = save(self.ctx, f"textures/kaw/entity/reich/{self.folder}_{coat}", pixels)
        for i, design in enumerate(designs):
            out[f"d{i}"] = save(self.ctx, f"textures/kaw/entity/reich/{self.folder}_decke_{i}", tinted(self.ctx, self.folder, infos[design]))
        return out


SPEED, MOVED = "math.min(query.modified_move_speed, 1)", "query.modified_distance_moved"


def numbers(ctx, java) -> dict:
    """Die Nummern der Zustände, wie das Java-Modell sie nennt."""
    text = (ctx.main.parent / f"java/io/github/sirschrolli/kingdomsatwar/entity/realm/{java}.java").read_text(encoding="utf-8")
    return {f"{java}.{m[1]}": int(m[2]) for m in re.finditer(r"public static final int (\w+) = (\d+);", text)}


def hound(scene, designs, infos) -> None:
    b, own = Beast(scene, "realm_hound", "WarHound", "war_hound"), numbers(scene.ctx, "WarHoundEntity")
    still = b.sample(own, still=[{"walkAnimationSpeed": 0.4}])["still"]
    trot, bound = ROUND / STEP, ROUND / (STEP * 0.92)
    got = b.sample(own, steht=[{"ageInTicks": t} for t in range(481)], trab=[{"walkAnimationSpeed": 0.5, "walkAnimationPos": trot * i / 48} for i in range(48)],
                   galopp=[{"walkAnimationSpeed": 1.0, "walkAnimationPos": bound * i / 48} for i in range(48)],
                   wut=[{"walkAnimationSpeed": 0.4, "angry": 1.0, "ageInTicks": t} for t in range(200)], duckt=[{"walkAnimationSpeed": 0.4, "crouch": 1.0, "ageInTicks": t} for t in range(200)],
                   springt=[{"walkAnimationSpeed": 0.4, "leap": 1.0}], beisst=[{"walkAnimationSpeed": 0.4, "hold": 1.0, "actTime": t} for t in range(45)],
                   benommen=[{"walkAnimationSpeed": 0.4, "dazed": 1.0, "ageInTicks": t} for t in range(200)], bellt=[{"walkAnimationSpeed": 0.4, "act": own["WarHoundEntity.BARK"], "actTime": t} for t in range(25)],
                   liegt=[{"walkAnimationSpeed": 0.4, "lie": 1.0, "ageInTicks": 200.0}], doest=[{"walkAnimationSpeed": 0.4, "lie": 1.0, "ageInTicks": 142.8}],
                   kopf=[{"walkAnimationSpeed": 0.4, "yRot": 30.0, "xRot": 0.0}], nickt=[{"walkAnimationSpeed": 0.4, "yRot": 0.0, "xRot": 30.0}])
    # (mit 0,4 steht er nicht mehr und trabt noch nicht: So bleibt von jeder Haltung nur sie selbst)
    tat = P("tat")
    b.start += ["variable.seit = 0;", "variable.tat0 = 0;"]
    b.before += [f"variable.seit = {tat} == variable.tat0 ? variable.seit + query.delta_time : 0;", f"variable.tat0 = {tat};"]
    for name, rate in (("duckt", 14), ("springt", 22), ("beisst", 16), ("benommen", 12), ("liegt", 4)):
        b.soft(name, f"{tat} == {HOUND[name]}", rate)
    b.soft("wut", P("wut"), 7)
    b.before += [f"variable.tempo = {SPEED};", "variable.galopp = math.clamp((variable.tempo - 0.55) / 0.3, 0, 1) * (1 - variable.duckt);",
                 "variable.frei = (1 - variable.springt) * (1 - variable.beisst) * (1 - variable.liegt);",
                 "variable.doest = math.clamp(math.sin(query.life_time * 12.6) * 3, 0, 1) * variable.liegt;"]
    bones, length = rig.idle(got["steht"])
    b.put("steht", bones, "1 - math.min(1, variable.tempo * 2.5)", **({"animation_length": length} if length else {}))
    b.put("trab", b.cycle(got["trab"], None, 48, trot), "math.max(0, variable.tempo * 2 * (1 - variable.galopp) * variable.frei)", animation_length=rnd(trot, 4), anim_time_update=MOVED)
    b.put("galopp", b.cycle(got["galopp"], None, 48, bound), "variable.galopp * variable.tempo * variable.frei", animation_length=rnd(bound, 4), anim_time_update=MOVED)
    for name, weight in (("wut", "variable.wut * (1 - variable.galopp * 0.6)"), ("duckt", "variable.duckt"), ("benommen", "variable.benommen")):
        bones, length = rig.idle({p: {k: [x - still.get(p, {}).get(k, [0])[0] for x in v] for k, v in e.items()} for p, e in got[name].items()}, 200)
        b.put(name, bones, weight, **({"animation_length": length} if length else {}))
    b.put("springt", rig.pose(got["springt"], still), "variable.springt")
    b.put("beisst", rig.clip(rig.minus(rig.tracks(got["beisst"], 45), rig.tracks(still, 1)), np.arange(45) * 0.05), "variable.beisst", animation_length=2.2, anim_time_update="variable.seit")
    b.put("bellt", rig.clip(rig.minus(rig.tracks(got["bellt"], 25), rig.tracks(still, 1)), np.arange(25) * 0.05), f"{tat} == {HOUND['bellt']}", animation_length=1.2, anim_time_update="math.min(variable.seit, 1.19)")
    b.put("liegt", rig.pose(got["liegt"], still), "variable.liegt")
    b.put("doest", rig.pose(got["doest"], got["liegt"]), "variable.doest")
    look = {}
    for series, query in ((got["kopf"], "math.clamp(query.target_y_rotation, -55, 55)"), (got["nickt"], "math.clamp(query.target_x_rotation, -30, 35)")):
        for part, entry in rig.minus(rig.tracks(series, 1), rig.tracks(still, 1)).items():
            for axis, value in enumerate(entry["rotation"][0]):
                if abs(value) > 0.05:
                    look.setdefault(part, {"rotation": [0, 0, 0]})["rotation"][axis] = f"{query} * {rnd(value / 30, 3)}"
    b.put("blick", look, "variable.frei")
    textures = b.pictures(COATS, designs, infos)
    b.finish(textures, {"fell": (COATS, P("tracht")), "decke": ([f"d{i}" for i in range(len(designs))], P("wappen"))},
             {"visible_bounds_width": 4, "visible_bounds_height": 3, "visible_bounds_offset": [0, 0.8, 0]})


def chariot(scene, designs, infos) -> None:
    b = Beast(scene, "realm_chariot", "WarChariot", "war_chariot")
    fast, step = 0.34, ROUND / STEP
    #: gemischt wird zwischen Schritt (0,5 des vollen Tempos: Trab) und vollem Lauf (Galopp); die Räder dreht das Gerät nach dem Weg
    still = b.sample(ruhe=[{"pace": fast * 0.34}])["ruhe"]
    got = b.sample(steht=[{"ageInTicks": t} for t in range(481)], trab=[{"pace": fast * 0.5, "walkAnimationPos": step * i / 48} for i in range(48)],
                   galopp=[{"pace": fast, "walkAnimationPos": step / 0.95 * i / 48} for i in range(48)], steigt=[{"pace": fast * 0.34, "rear": 1.0, "ageInTicks": t} for t in range(24)],
                   links=[{"pace": fast, "turn": 1.0}], gerade=[{"pace": fast, "turn": 0.0}], bricht=[{"pace": 0.0, "deathTime": t} for t in range(17)], null=[{"pace": 0.0}])
    wheel = lambda e: {p: v for p, v in e.items() if not p.startswith("wheel_")}  # noqa: E731
    tat = P("tat")
    b.start += ["variable.seit = 0;", "variable.tat0 = 0;", "variable.rad = 0;", "variable.dreh = 0;", "variable.gier = query.body_y_rotation;"]
    b.before += [f"variable.seit = {tat} == variable.tat0 ? variable.seit + query.delta_time : 0;", f"variable.tat0 = {tat};"]
    b.soft("steigt", f"{tat} == 1", 9)
    b.soft("tempo", "math.clamp(query.ground_speed / 6.8, 0, 1)", 7)
    b.before += ["variable.galopp = math.clamp((variable.tempo - 0.55) / 0.35, 0, 1);", "variable.rad = variable.rad + query.ground_speed * query.delta_time * 78.35;",
                 "variable.neu = query.body_y_rotation;", "variable.weg = variable.neu - variable.gier;", "variable.weg = variable.weg > 180 ? variable.weg - 360 : (variable.weg < -180 ? variable.weg + 360 : variable.weg);",
                 "variable.gier = variable.neu;",
                 "variable.dreh = variable.dreh + ((query.delta_time > 0 ? math.clamp(variable.weg / query.delta_time / 100, -1, 1) : 0) - variable.dreh) * math.min(1, 6 * query.delta_time);",
                 f"variable.ganz = {tat} != 2;"]
    bones, length = rig.idle(wheel(got["steht"]))
    b.put("steht", bones, "variable.ganz * (1 - math.min(1, variable.tempo * 3))", **({"animation_length": length} if length else {}))
    b.put("trab", b.cycle(wheel(got["trab"]), None, 48, step), "variable.ganz * variable.tempo * 2 * (1 - variable.galopp)", animation_length=rnd(step, 4), anim_time_update=MOVED)
    b.put("galopp", b.cycle(wheel(got["galopp"]), None, 48, step / 0.95), "variable.ganz * variable.galopp", animation_length=rnd(step / 0.95, 4), anim_time_update=MOVED)
    rolls = {"rotation": ["variable.rad", 0, 0]}
    b.put("raeder", {"wheel_l": rolls, "wheel_r": {"rotation": ["variable.rad + 23", 0, 0]}}, "variable.ganz")
    # der Wagen federt und schwankt mit jeder Umdrehung (WarChariotModel: bump)
    b.put("federt", {"car": {"rotation": ["math.sin(variable.rad * 1.3) * 0.8 * variable.tempo", 0, "math.sin(variable.rad * 1.7 + 34) * 0.57 * variable.tempo"],
                             "position": [0, "-(math.sin(variable.rad * 2) * 0.35 + math.sin(variable.rad * 3.7 + 57) * 0.25) * variable.tempo", 0]}}, "variable.ganz")
    b.put("steigt", b.cycle(wheel(got["steigt"]), wheel(still), 24, 1.2), "variable.ganz * variable.steigt", animation_length=1.2)
    b.put("kurve", rig.pose(wheel(got["links"]), wheel(got["gerade"])), "variable.ganz * variable.dreh")
    b.put("bricht", rig.clip(rig.minus(rig.tracks(got["bricht"], 17), rig.tracks(got["null"], 1)), np.arange(17) * 0.05), f"{tat} == 2", animation_length=0.8, anim_time_update="math.min(variable.seit, 0.795)")      # (genau am Ende begänne die Schleife von vorn)
    textures = b.pictures(TEAMS, designs, infos)
    b.finish(textures, {"holz": (TEAMS, P("tracht")), "decke": ([f"d{i}" for i in range(len(designs))], P("wappen"))},
             {"visible_bounds_width": 9, "visible_bounds_height": 5, "visible_bounds_offset": [0, 1.5, 0]}, breaks=True)


def beasts(scene, designs, infos) -> None:
    hound(scene, designs, infos)
    chariot(scene, designs, infos)
