"""Schritt „bossshots“: Wie die Geschosse der Bosse aussehen (BossProjectileRenderer der Java-Mod, dazu DivineShotRenderer und ThornProjectileRenderer).

  kingdomsatwar:boss_projectile   Eisspeer, Eiszapfen (Modelle aus Java, die Spitze voran), Feuerball, Meteor, Dorn, Saat, Felsbrocken, rollender Fels, Blitzkugel,
                                  Wasserblase, Seelenpfeil. In Java sind die runden neun flache Bilder von einem Block Breite; hier sind Fels, Meteor und Saat plastisch
                                  und überschlagen sich, Feuer, Blitz und Seelen lodern und ziehen eine Fahne hinter sich her. Welche Nummer was ist, steht in KINDS
                                  (bp/scripts/boss/core/shots.js).
  kingdomsatwar:divine_shot       der Lichtspeer des Schöpferzepters: die Spitze voran, dreht sich um sich
  kingdomsatwar:thorn             die Dornen der Feenwelt: die Spitze voran
  kingdomsatwar:keeper_boulder    der Findling des Wächters: überschlägt sich im Flug"""
import json
import math

import numpy as np

from . import rig
from .common import MOD
from .entity_looks import CUTOUT, GLASSY, GLOWING
from .shots import AIM, FACE, YAW
from .spells import SPELL, bone, bright, geometry, halo, load, model_at, plane, save
from .welten import aligned

STEP = 76
NAME = "boss_projectile"
LOOK = f"query.property('{MOD}:look')"
#: Reihenfolge der Gestalten; so groß wie in Java (BossProjectile.Kind.size)
KINDS = {"ice_spear": 1, "icicle": 1.3, "fireball": 1, "meteor": 2.2, "thorn": 0.8, "seed": 1, "boulder": 2.2, "rolling": 2, "spark": 1.1, "bubble": 1.5, "soul_bolt": 1.1}
TURN = "query.life_time"


def rgb(color) -> np.ndarray:
    return np.array([(color >> s & 255) / 255 for s in (16, 8, 0)])


# ------------------------------------------------------------------------------------------------------------------ Bilder
def noise(size: int, cells: int, seed: int) -> np.ndarray:
    """Weiches Rauschen, das an den Rändern aneinanderpasst (0 bis 1)."""
    grid = np.random.default_rng(seed).random((cells, cells))
    at = np.arange(size) * cells / size
    i, f = at.astype(int), at % 1
    f = f * f * (3 - 2 * f)
    row = lambda k: grid[k % cells][:, i % cells] * (1 - f) + grid[k % cells][:, (i + 1) % cells] * f
    return row(i) * (1 - f)[:, None] + row(i + 1) * f[:, None]


def cracks(size: int, n: int, seed: int) -> np.ndarray:
    """Wie nah jede Stelle an einer Fuge zwischen Schollen liegt (0 = genau darauf), auch über den Rand hinweg."""
    points = np.random.default_rng(seed).random((n, 2)) * size
    y, x = np.mgrid[0:size, 0:size] + 0.5
    gap = lambda a, b: np.minimum(np.abs(a - b), size - np.abs(a - b))
    far = np.sort([np.hypot(gap(x, px), gap(y, py)) for px, py in points], axis=0)
    return far[1] - far[0]


def stone(size=32, seed=3) -> np.ndarray:
    """Grauer Fels in den Tönen des Bilds aus Java, mit Rissen."""
    level = 0.5 * noise(size, 8, seed) + 0.3 * noise(size, 16, seed + 1) + 0.2 * np.random.default_rng(seed + 2).random((size, size))
    tones = np.array([[58, 50, 44], [78, 69, 60], [97, 87, 76], [117, 107, 95], [142, 131, 118]]) / 255
    picture = tones[np.clip((level * 1.35 - 0.12) * 5, 0, 4).astype(int)]
    picture[cracks(size, 7, seed) < 0.9] *= 0.62
    return np.dstack([picture, np.ones((size, size))])


def magma(size=32, seed=11) -> np.ndarray:
    """Dunkler Fels, in dessen Fugen es glüht (für „entity_emissive_alpha“: je durchsichtiger, desto heller leuchtet es)."""
    level = 0.6 * noise(size, 8, seed) + 0.4 * np.random.default_rng(seed).random((size, size))
    tones = np.array([[34, 22, 20], [48, 31, 27], [64, 42, 34], [82, 54, 42]]) / 255
    picture, far = tones[np.clip(level * 4, 0, 3).astype(int)], cracks(size, 9, seed)
    alpha = np.ones((size, size))
    for edge, color, glow in ((3.0, (0.50, 0.14, 0.05), 0.62), (1.9, (0.95, 0.36, 0.06), 0.2), (0.9, (1.0, 0.80, 0.34), 0.03)):
        picture[far < edge], alpha[far < edge] = color, glow
    return np.dstack([picture, alpha])


def thorny(core, tip, seed=5) -> np.ndarray:
    """16 × 16: links die Schale der Saat, rechts ein Dorn vom Grund (unten) bis zur Spitze."""
    sheet = np.ones((16, 16, 4))
    level = 0.6 * noise(16, 8, seed) + 0.4 * np.random.default_rng(seed).random((16, 16))
    base = rgb(core)
    sheet[..., :3] = base * (0.6 + 0.65 * level)[..., None]
    f = np.linspace(1, 0, 16)[:, None, None]
    sheet[:, 12:, :3] = base * 0.7 * (1 - f) + rgb(tip) * f
    return np.clip(sheet, 0, 1)


def flame_sheet(ctx, ball: str, glow: int, tongue: int, tail: tuple) -> np.ndarray:
    """64 × 64 wie beim Feuerblitz: oben Schein und Zunge, unten links das Bild aus Java, rechts die Fahne."""
    sheet = np.zeros((64, 64, 4), np.float32)
    sheet[:32, :32], sheet[:32, 32:] = halo(glow, 0.8), halo(tongue, 0.95)
    sheet[32:48, :16] = load(ctx, f"entity/boss/projectile_{ball}")
    y, x = np.mgrid[0:32, 0:32] / 31.0
    width = (1 - y) ** 0.7 * 0.95 + 0.02
    a = np.clip(1 - np.abs(x * 2 - 1) / width, 0, 1) ** 1.2 * (1 - y) ** 0.8
    hot = np.clip(a * 1.6 - 0.35, 0, 1)[..., None]
    sheet[32:, 32:] = np.dstack([rgb(tail[0]) * (1 - hot) + rgb(tail[1]) * hot, a * 0.9])
    return sheet


# ------------------------------------------------------------------------------------------------------------------ Körper
def rock(half: float, lift: float, seed: int, per=2.0) -> list:
    """Ein runder Brocken aus acht Quadern; `per`: Bildpunkte je Bildpunkt der Welt (kleiner = gröberes Korn). Das Bild ist 32 × 32 und wiederholt sich nicht: Jede Seite
    nimmt einen Ausschnitt davon."""
    rng, cubes = np.random.default_rng(seed), []
    for shape in ((1, .56, .56), (.56, 1, .56), (.56, .56, 1), (.86, .84, .5), (.84, .5, .86), (.5, .86, .84), (.74, .74, .74), (.36, .36, 1.07)):
        a = np.array(shape) * half * (1 + (rng.random(3) - 0.5) * 0.1)
        off = (rng.random(3) - 0.5) * half * 0.12
        faces = {}
        for side, (u, v) in {"north": (0, 1), "south": (0, 1), "east": (2, 1), "west": (2, 1), "up": (0, 2), "down": (0, 2)}.items():
            wide, high = (min(32.0, 2 * a[k] / per) for k in (u, v))
            faces[side] = {"uv": rig.vec(*(rng.random(2) * [32 - wide, 32 - high])), "uv_size": rig.vec(wide, high)}
        cubes.append({"origin": rig.vec(*(off - a + [0, lift, 0])), "size": rig.vec(*(2 * a)), "uv": faces})
    return cubes


def pod(half: float, lift: float) -> tuple:
    """Die Dornensaat: eine runde Schale und rundum Dornen. (Quader der Schale, Knochen der Dornen: Drehung und Quader)"""
    shell = {side: {"uv": [0, 0], "uv_size": [11, 11]} for side in ("north", "south", "east", "west", "up", "down")}
    core = [{"origin": rig.vec(*(np.array([0, lift, 0]) - np.array(s) * half)), "size": rig.vec(*(2 * half * np.array(s))), "uv": shell} for s in ((1, .62, .62), (.62, 1, .62), (.62, .62, 1), (.8, .8, .8))]
    spikes = []
    # sechs lange nach den Seiten, acht kürzere über die Ecken; jeder in drei Absätzen, immer dünner
    turns = [(0, 0, 1), (180, 0, 1), (90, 0, 1), (-90, 0, 1), (0, 90, 1), (0, -90, 1), *((x, y, .72) for x in (54, -54, 126, -126) for y in (45, -45))]
    for x, y, long in turns:
        steps, at = [], half * .7
        for part, (thick, share) in enumerate(((.30, .42), (.18, .34), (.07, .34))):
            high = half * 1.35 * long * share
            steps.append({"origin": rig.vec(-half * thick, lift + at, -half * thick), "size": rig.vec(2 * half * thick, high, 2 * half * thick),
                          "uv": {k: {"uv": [13, (10, 5, 0)[part]], "uv_size": [1, (6, 5, 5)[part]]} for k in ("north", "south", "east", "west")} | {"up": {"uv": [13, (10, 5, 0)[part]], "uv_size": [1, 1]}}})
            at += high
        spikes.append(((x, 0, y), steps))
    return core, spikes


class Shots:
    def __init__(self, ctx):
        self.ctx, self.shapes, self.textures, self.materials, self.parts, self.moves = ctx, [], {}, {}, [], {}

    def part(self, name: str, kinds, bones, size, picture, material, wide=6) -> None:
        """Ein Stück mit eigenem Bild, zu sehen bei diesen Gestalten."""
        self.shapes.append(geometry(f"{NAME}.{name}", bones, size, wide, wide))
        self.textures[name] = picture if isinstance(picture, str) else save(self.ctx, f"entity/{NAME}_{name}", picture)
        self.materials[name] = material
        self.parts.append((name, [list(KINDS).index(k) for k in kinds]))

    # ---------------------------------------------------------------- Speer und Zapfen aus Eis, die Spitze voran, in kaltem Schein
    def ice(self) -> None:
        for kind, java, picture, grow, light, spin in (("ice_spear", "IceLance", SPELL.format("ice_lance"), 1.75, 0.5, 180), ("icicle", "Icicle", "entity/boss/icicle/icicle", 1.85, 0.35, 0)):
            lift = rig.rnd(6.4 * KINDS[kind], 2)
            bones, size = model_at(self.ctx, java, lift)
            self.part(kind, [kind], bones, size, bright(load(self.ctx, picture), load(self.ctx, picture + "_glow")), GLASSY)
            whole = bones[1]["name"]
            self.moves[kind] = {"bahn": AIM, whole: {"scale": grow, **({"rotation": [0, 0, f"{TURN} * {spin}"]} if spin else {})}}
            self.part(f"{kind}_schein", [kind], [bone("kamera", pivot=(0, lift, 0), cubes=[plane(8.8 * grow, [0, 0, 32, 32], 1.5, (0, lift))])], (32, 32), halo(0x9FE8FF, light), GLASSY)

    # ---------------------------------------------------------------- was brennt: Kern, Flammenkranz und Schein zur Kamera, dahinter die Fahne
    def fire(self, kind: str, half: float, glow: int, tongue: int, tail: tuple, long: float, spin=240) -> None:
        lift = rig.rnd(6.4 * KINDS[kind], 2)
        flag = [{"origin": rig.vec(-half * 1.05, lift, -half * .2), "size": rig.vec(half * 2.1, 0, long), "uv": {"up": {"uv": [32, 64], "uv_size": [32, -32]}, "down": {"uv": [32, 32], "uv_size": [32, 32]}}}]
        blades = [bone(f"fahne{i}", "bahn", (0, lift, 0), (0, 0, i * 60), flag) for i in range(3)]
        crown = [bone(f"zunge{i}", "kranz", (0, lift, 0), (0, 0, i * 60), [plane(half * .55, [32, 0, 32, 32], -0.3, (0, lift + half * .92))]) for i in range(6)]
        self.part(kind, [kind], [
            bone("bahn", pivot=(0, lift, 0)), *blades, bone("kamera", pivot=(0, lift, 0)), bone("schein", "kamera", (0, lift, 0), None, [plane(half * 2.1, [0, 0, 32, 32], 0.5, (0, lift))]),
            bone("kranz", "kamera", (0, lift, 0)), *crown, bone("kern", "kamera", (0, lift, 0), None, [plane(half * 1.07, [0, 32, 16, 16], -0.8, (0, lift))])], (64, 64), flame_sheet(self.ctx, kind, glow, tongue, tail), GLASSY, 8)
        flow = f"math.min(1.0, {TURN} * 6.0)"
        self.moves[kind] = {"bahn": AIM, "schein": {"scale": f"1.0 + 0.09 * math.sin({TURN} * 1260)"}, "kranz": {"rotation": [0, 0, f"{TURN} * {spin}"]}, "kern": {"rotation": [0, 0, f"{TURN} * -{spin}"]},
                            "fahne0": {"scale": [1, 1, f"{flow} * (0.92 + 0.08 * math.sin({TURN} * 1900))"]}, **{f"fahne{i}": {"scale": [1, 1, flow]} for i in (1, 2)}}

    # ---------------------------------------------------------------- Fels: überschlägt sich im Flug, rollt am Boden; der Meteor glüht und brennt
    def rocks(self) -> None:
        for kind, half, seed in (("boulder", 14.5, 4), ("rolling", 14.5, 7)):
            lift = half if kind == "rolling" else rig.rnd(6.4 * KINDS[kind], 2)
            self.part(kind, [kind], [bone("bahn", pivot=(0, lift, 0)), bone("fels", "bahn", (0, lift, 0), None, rock(half, lift, seed))], (32, 32), stone(), CUTOUT)
            # der rollende liegt auf dem Boden, und das Spiel dreht ihn mit der Bahn (das Script setzt seine Gier): Er wälzt sich nur noch nach vorn, 22 Grad je Tick
            self.moves[kind] = {"fels": {"rotation": [f"{TURN} * 440", 0, 0]}} if kind == "rolling" else {"bahn": AIM, "fels": {"rotation": [f"{TURN} * 240", f"{TURN} * 90", 0]}}
        lift, half = rig.rnd(6.4 * KINDS["meteor"], 2), 22.0
        self.part("meteor", ["meteor"], [bone("bahn", pivot=(0, lift, 0)), bone("fels", "bahn", (0, lift, 0), None, rock(half, lift, 12, 2.5))], (32, 32), magma(), GLOWING, 8)
        flag = [{"origin": rig.vec(-half * 1.1, lift, -half * .9), "size": rig.vec(half * 2.2, 0, half * 4.6), "uv": {"up": {"uv": [32, 64], "uv_size": [32, -32]}, "down": {"uv": [32, 32], "uv_size": [32, 32]}}}]
        crown = [bone(f"zunge{i}", "kranz", (0, lift, 0), (0, 0, i * 45), [plane(half * .42, [32, 0, 32, 32], 8, (0, lift + half * .95))]) for i in range(8)]
        self.part("meteor_glut", ["meteor"], [bone("kamera", pivot=(0, lift, 0)), bone("schein", "kamera", (0, lift, 0), None, [plane(half * 2.0, [0, 0, 32, 32], 9, (0, lift))]), bone("kranz", "kamera", (0, lift, 0)), *crown,
                                              bone("bahn", pivot=(0, lift, 0)), *[bone(f"fahne{i}", "bahn", (0, lift, 0), (0, 0, i * 60), flag) for i in range(3)]], (64, 64),
                  flame_sheet(self.ctx, "meteor", 0xFF6A1A, 0xFF9A2A, (0xFF4A0C, 0xFFC860)), GLASSY, 12)
        flow = f"math.min(1.0, {TURN} * 4.0)"
        self.moves["meteor"] = {"bahn": AIM, "fels": {"rotation": [f"{TURN} * 150", f"{TURN} * 70", 0]}, "schein": {"scale": f"1.0 + 0.06 * math.sin({TURN} * 1100)"}, "kranz": {"rotation": [0, 0, f"{TURN} * 160"]},
                                "fahne0": {"scale": [1, 1, f"{flow} * (0.92 + 0.08 * math.sin({TURN} * 1700))"]}, **{f"fahne{i}": {"scale": [1, 1, flow]} for i in (1, 2)}}

    # ---------------------------------------------------------------- Dorn und Saat: stachlige Kapseln
    def seeds(self) -> None:
        for kind, half, core, tip in (("thorn", 4.4, 0x5FA83A, 0xE6D8A0), ("seed", 5.4, 0x7F9A2C, 0xC8A060)):
            lift = rig.rnd(6.4 * KINDS[kind], 2)
            shell, spikes = pod(half, lift)
            self.part(kind, [kind], [bone("bahn", pivot=(0, lift, 0)), bone("kapsel", "bahn", (0, lift, 0), None, shell), *[bone(f"dorn{i}", "kapsel", (0, lift, 0), turn, cubes) for i, (turn, cubes) in enumerate(spikes)]],
                      (16, 16), thorny(core, tip), CUTOUT)
            self.moves[kind] = {"bahn": AIM, "kapsel": {"rotation": [f"{TURN} * 420", f"{TURN} * 130", 0]}}

    # ---------------------------------------------------------------- Wasserblase: wabert, das Bild ist das der Woge
    def bubble(self) -> None:
        lift, half = rig.rnd(6.4 * KINDS["bubble"], 2), 17.0
        self.part("bubble", ["bubble"], [bone("kamera", pivot=(0, lift, 0)), bone("blase", "kamera", (0, lift, 0), None, [plane(half, [0, 0, 64, 64], 0, (0, lift))])], (64, 64), load(self.ctx, "entity/spell/bubble"), GLASSY)
        self.moves["bubble"] = {"blase": {"scale": [f"1.0 + 0.07 * math.sin({TURN} * 620)", f"1.0 - 0.07 * math.sin({TURN} * 620)", 1], "rotation": [0, 0, f"math.sin({TURN} * 260) * 12"]}}

    def write(self) -> None:
        ctx = self.ctx
        file = ctx.bp / f"entities/{NAME}.json"
        body = json.loads(file.read_text(encoding="utf-8"))
        body["minecraft:entity"]["description"]["properties"] = {f"{MOD}:look": {"type": "int", "range": [0, len(KINDS) - 1], "default": 0, "client_sync": True}}
        ctx.rewrite("bp", f"entities/{NAME}.json", body)
        ctx.rewrite("rp", f"models/entity/{NAME}.geo.json", {"format_version": "1.12.0", "minecraft:geometry": self.shapes})
        ctx.write("rp", f"animations/{NAME}.animation.json", {"format_version": "1.8.0", "animations": {
            f"animation.kaw.{NAME}.kamera": {"loop": True, "bones": {"kamera": FACE}}, **{f"animation.kaw.{NAME}.{kind}": {"loop": True, "bones": moves} for kind, moves in self.moves.items()}}})
        when = lambda numbers: f"{LOOK} == {numbers[0]}" if len(numbers) == 1 else f"query.any({LOOK}, {', '.join(map(str, numbers))})"
        ctx.rewrite("rp", f"render_controllers/{NAME}.render_controllers.json", {"format_version": "1.8.0", "render_controllers": {
            f"controller.render.kaw.{NAME}.{part}": {"geometry": f"Geometry.{part}", "materials": [{"*": f"Material.{part}"}], "textures": [f"Texture.{part}"], "ignore_lighting": True} for part, _ in self.parts}})
        ctx.rewrite("rp", f"entity/{NAME}.entity.json", {"format_version": "1.10.0", "minecraft:client_entity": {"description": {
            "identifier": f"{MOD}:{NAME}", "min_engine_version": "1.26.0", "materials": self.materials, "textures": self.textures, "geometry": {part: f"geometry.kaw.{NAME}.{part}" for part, _ in self.parts},
            "animations": {"kamera": f"animation.kaw.{NAME}.kamera", **{kind: f"animation.kaw.{NAME}.{kind}" for kind in self.moves}},
            "scripts": {"pre_animation": ["variable.shake = 0.0;"], "animate": ["kamera", *({kind: when([list(KINDS).index(kind)])} for kind in self.moves)]},
            "render_controllers": [{f"controller.render.kaw.{NAME}.{part}": when(numbers)} for part, numbers in self.parts]}}})


def straighten(ctx, name: str, lay: list, lift: float, spin="") -> None:
    """Ein aufgezeichnetes Geschoss, das schief in der Luft hing: Die Spitze zeigt nach vorn, `lift` Bildpunkte über seinem Ort; `spin`: so dreht es sich um seine Achse."""
    model, client = (json.loads((ctx.rp / path).read_text(encoding="utf-8")) for path in (f"models/entity/{name}.geo.json", f"entity/{name}.entity.json"))
    _, y, z = aligned(model, name, name, {"fly": lay})
    ctx.rewrite("rp", f"models/entity/{name}.geo.json", model)
    ctx.write("rp", f"animations/{name}.animation.json", {"format_version": "1.8.0", "animations": {f"animation.kaw.{name}.flug": {"loop": True, "bones": {
        "richtung": {"rotation": ["-query.target_x_rotation", YAW, 0], "position": [0, rig.rnd(lift - y, 3), rig.rnd(-z, 3)]}, **({"rolle": {"rotation": [0, 0, spin]}} if spin else {})}}}})
    spec = client["minecraft:client_entity"]["description"]
    spec.setdefault("animations", {})["flug"] = f"animation.kaw.{name}.flug"
    animate = spec.setdefault("scripts", {}).setdefault("animate", [])
    if "flug" not in animate:
        animate.append("flug")
    ctx.rewrite("rp", f"entity/{name}.entity.json", client)


def tumble(ctx, name: str) -> None:
    """Der Findling des Wächters überschlägt sich, solange er fliegt (KeeperBoulderRenderer); in den Händen des Wächters hält er still."""
    model, client = (json.loads((ctx.rp / path).read_text(encoding="utf-8")) for path in (f"models/entity/{name}.geo.json", f"entity/{name}.entity.json"))
    for g in model["minecraft:geometry"]:
        bones = [{k: v for k, v in b.items() if (k, v) != ("parent", "taumel")} for b in g["bones"] if b["name"] != "taumel"]
        points = np.concatenate([[c["origin"], np.add(c["origin"], c["size"])] for b in bones for c in b.get("cubes", [])])
        centre = rig.vec(*((points.min(0) + points.max(0)) / 2))
        g["bones"] = [bone("taumel", pivot=centre), *({**b, "parent": b.get("parent", "taumel")} for b in bones)]
    ctx.rewrite("rp", f"models/entity/{name}.geo.json", model)
    ctx.write("rp", f"animations/{name}.animation.json", {"format_version": "1.8.0", "animations": {f"animation.kaw.{name}.flug": {"loop": True, "bones": {
        "taumel": {"rotation": ["variable.dreh * 250", "variable.wurf", "variable.dreh * 170"]}}}}})
    spec = client["minecraft:client_entity"]["description"]
    spec["animations"], scripts = {"flug": f"animation.kaw.{name}.flug"}, spec.setdefault("scripts", {})
    scripts.update({"initialize": ["variable.dreh = 0.0;", "variable.wurf = math.random(0, 360);"], "animate": ["flug"], "pre_animation": [
        "variable.dreh = variable.dreh + (math.abs(query.position_delta(0)) + math.abs(query.position_delta(2)) > 0.08 ? math.min(query.delta_time, 0.1) : 0.0);"]})
    ctx.rewrite("rp", f"entity/{name}.entity.json", client)


def run(ctx) -> None:
    if not (ctx.bp / f"entities/{NAME}.json").is_file():
        return
    shots = Shots(ctx)
    shots.ice()
    shots.fire("fireball", 11.5, 0xFF8A2A, 0xFFB040, (0xFF5C14, 0xFFDB80), 46)
    shots.fire("spark", 10, 0xFFE45A, 0xFFF6C0, (0xF0B020, 0xFFFFE0), 30, 520)
    shots.fire("soul_bolt", 12, 0x8A3AE0, 0xB070FF, (0x5A1AB0, 0xD8B0FF), 44)
    shots.rocks()
    shots.seeds()
    shots.bubble()
    shots.write()
    straighten(ctx, "divine_shot", [0, 0, -180], 2.8, f"{TURN} * 360")
    straighten(ctx, "thorn", [0, 90, 180], 0)
    tumble(ctx, "keeper_boulder")
    ctx.report(f"{len(KINDS)} Geschosse der Bosse, Lichtspeer und Dorn mit der Spitze voran")
