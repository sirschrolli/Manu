"""Schritt „spells“: Wie die Zauber des Aetherit-Stabs aussehen (magic/fx/SpellFxEntity, SpellProjectile und ihre Zeichner in der Java-Mod).

  kingdomsatwar:spell_fx          was plastisch aus dem Boden bricht oder rollt, aus den Modellen der Java-Mod: Felsspitzen im Kreis, Eiskristalle im Hauch,
                                  Eiskerker, Ranken, Flutwelle, dazu Mondkristalle, Korallen, Steinfaust und Giftblüte der Bosse und der Bebenring, eine niedrige
                                  leuchtende Wand, die über den Boden nach außen läuft (jede Druckwelle in Java), Netz der Spinnen, Zahnrad des Uhrwerks, eiserner Käfig, der glühende Riss
                                  im Boden, das Schwarze Loch, die vier kreisenden Strahlen des Zorns und die Sichel aus Licht. Ein Wesen je Zauber, nicht eines
                                  je Spitze: Wo jede steht und wie hoch dort der Boden ist, bekommt es als Zahlen (bp/scripts/core/shapes.js); Wachsen, Wiegen und
                                  Versinken rechnet das Gerät allein.
  kingdomsatwar:spell_projectile  Phönix (0), Frostlanze (1) und Feuerblitz (2): fliegen mit der Spitze voran, der Phönix schlägt mit den Schwingen
  kingdomsatwar:table_fx          was über dem Magietisch schwebt (MagicTableRenderer): die sieben Zauber kreisen, was der Stab schon kann, leuchtet; beim
                                  Einschreiben ziehen sie sich zusammen, und der Stab wirbelt hoch (bp/scripts/magic/table.js)
  Teilchen spell_…                Strahl, Blitzbogen, Säule, Wasserblase – jedes ein einziges Bild, das sich bewegt, statt einer Kette von Punkten
Alles Leuchtende ist hineingerechnet (ein Durchgang statt zwei)."""
import json
import math
import re

import numpy as np
from PIL import Image

from . import javageo, rig
from .common import MOD
from .entity_looks import CUTOUT, GLASSY, GLOWING
from .entity_meshes import flat_quad
from .shots import AIM, FACE, SHAKE

STEP = 75
#: So weit ist der Stab gedreht, damit er aufrecht über dem Magietisch steht
TILT = 45
P = lambda name: f"query.property('{MOD}:{name}')"
SPELL = "entity/spell/{0}/{0}"
#: So viele Felsspitzen und Kristalle trägt das Modell; so weit reicht die Verschiebung nach oben und unten (halbe Blöcke, siehe core/shapes.js)
SPIKES, CRYSTALS, VINES = 12, 9, 3
#: Ein Riss im Boden: aus so vielen Stücken, jedes so lang (Blöcke; dieselben Zahlen stehen in core/shapes.js)
CRACKS, CRACK = 8, 2.4
#: Schwankung von Winkel (Grad) und Seite (Anteil des Abstands): dieselben Zahlen stehen in core/shapes.js
jitter = lambda i: rig.rnd(9 * math.sin(math.radians(i * 137)), 2)
aside = lambda i: rig.rnd(0.25 * math.sin(math.radians(i * 97 + 40)), 3)


# ------------------------------------------------------------------------------------------------------------------ Bilder
def load(ctx, path) -> np.ndarray:
    return np.asarray(Image.open(ctx.source(f"assets/{MOD}/textures/{path}.png")).convert("RGBA"), np.float32) / 255


def save(ctx, name, array) -> str:
    path = f"textures/kaw/{name}"
    file = ctx.rp / f"{path}.png"
    ctx._make_room(file)
    file.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray((np.clip(array, 0, 1) * 255 + 0.5).astype(np.uint8), "RGBA").save(file)
    return path


def ember(base, glow) -> np.ndarray:
    """Grundbild und Leuchten für „entity_emissive_alpha“: je heller es leuchtet, desto durchsichtiger die Bildstelle (wie Pictures.glowing)."""
    light = glow[..., :3] * glow[..., 3:]
    strength = light.max(-1, keepdims=True)
    strength = np.where(strength < 0.05, 0, strength)
    solid = (base[..., 3:] > 0.5) | (strength > 0)
    rgb = base[..., :3] * (1 - strength) + np.minimum(base[..., :3] * 0.35 + light, 1) * strength
    return np.dstack([np.where(solid, rgb, 0), np.where(solid, np.maximum(1 - strength * 0.97, 0.012), 0)])


def bright(base, glow, body=1.0) -> np.ndarray:
    """Grundbild und Leuchten für etwas, das ganz von selbst leuchtet (durchscheinend oder mit freien Rändern)."""
    light = glow[..., :3] * glow[..., 3:]
    return np.dstack([np.minimum(base[..., :3] * body + light, 1) * (base[..., 3:] > 0), np.maximum(base[..., 3:], (light.max(-1, keepdims=True) * (base[..., 3:] > 0)))])


# ------------------------------------------------------------------------------------------------------------------ Modelle
def pieces(ctx, name, least=0.0) -> tuple:
    """Die Teile eines Java-Modells: { Name: (Ort des Drehpunkts, Drehung, Quader um den Ursprung) } und die Größe des Bilds. Winzige Quader fallen weg."""
    text = next((ctx.main.parent / "java").glob(f"**/client/model/geom/{name}Geometry.java")).read_text(encoding="utf-8")
    size = [int(re.search(rf"TEXTURE_{side} = (\d+)", text).group(1)) for side in ("WIDTH", "HEIGHT")]
    out = {}
    for part in javageo.parts(ctx, f"{name}Geometry"):
        keep = [raw for raw in part["cubes"] if np.prod(np.subtract(raw["max"], raw["min"])) >= least or min(np.subtract(raw["max"], raw["min"])) == 0]
        out[part["name"]] = (part["at"], [math.degrees(r) for r in part["rot"]], [c for c in (rig.cube(raw, (0, 24, 0), size) for raw in keep) if c])
    return out, size


def shifted(cubes, by) -> list:
    out = []
    for cube in cubes:
        cube = dict(cube, origin=rig.vec(*(a + b for a, b in zip(cube["origin"], by))))
        if "pivot" in cube:
            cube["pivot"] = rig.vec(*(a + b for a, b in zip(cube["pivot"], by)))
        out.append(cube)
    return out


def bone(name, parent=None, pivot=(0, 0, 0), rotation=None, cubes=()) -> dict:
    return {"name": name, **({"parent": parent} if parent else {}), "pivot": rig.vec(*pivot), **({"rotation": rig.vec(*rotation)} if rotation else {}), **({"cubes": list(cubes)} if cubes else {})}


def geometry(name, bones, size, wide, high) -> dict:
    return {"description": {"identifier": f"geometry.kaw.{name}", "texture_width": size[0], "texture_height": size[1], "visible_bounds_width": wide, "visible_bounds_height": high,
                            "visible_bounds_offset": [0, rig.rnd(high / 2 - 1, 2), 0]}, "bones": bones}


def ease(t) -> str:
    return f"(1.0 - math.pow(1.0 - math.clamp({t}, 0.0, 1.0), 2.0))"


def back(t) -> str:
    """Herausschießen mit kurzem Überschwingen (SpellFxModels.easeOutBack)."""
    w = f"(1.0 - math.clamp({t}, 0.0, 1.0))"
    return f"(1.0 - math.pow({w}, 2.0) * (2.9 * {w} - 1.9))"


def floor(i) -> str:
    """Wie hoch der Boden an dieser Stelle liegt: je drei Bit halbe Blöcke von −2 bis +1,5, sechs Stellen je Zahl."""
    return f"(math.mod(math.floor(variable.h{i // 6} / {8 ** (i % 6)}), 8) - 4) * 8"


def tinted(pale=0.0, alpha=1.0) -> dict:
    """Für den Zeichner: Es leuchtet von selbst, in der Farbe des Zaubers. `pale`: so viel Weiß ist darin, `alpha`: Deckkraft."""
    return {"ignore_lighting": True, "overlay_color": {"r": 0.0, "g": 0.0, "b": 0.0, "a": 0.0},
            "color": {**{k: f"variable.{v} * {rig.rnd(1 - pale)} + {rig.rnd(pale)}" if pale else f"variable.{v}" for k, v in (("r", "rot"), ("g", "gruen"), ("b", "blau"))}, "a": alpha}}


class Forms:
    """Die Gestalten von spell_fx: Name -> Knochen, Bild, Bewegung, Zeichner."""

    def __init__(self, ctx):
        self.ctx, self.shapes, self.moves, self.renders, self.textures = ctx, [], {}, {}, {}
        self.before = []                # Rechnungen vor jedem Bild, die nur eine Gestalt braucht

    def add(self, name, bones, size, wide, high, picture, material, moves, like=None, **controller) -> None:
        """Eine Gestalt mehr; `like`: Sie sieht aus wie eine frühere und bewegt sich nur anders."""
        form = len(self.moves)
        if like:
            self.textures[name] = self.textures[like]
        else:
            self.shapes.append(geometry(f"spell_fx.{name}", [bone("root"), *bones], size, wide, high))
            self.textures[name] = save(self.ctx, f"entity/spell_fx_{name}", picture) if not isinstance(picture, str) else picture
        self.moves[name] = {"root": {"rotation": [0, "variable.yaw - query.body_y_rotation", 0]}, **moves}
        self.renders[name] = (form, material, controller, like or name)

    # ---------------------------------------------------------------- Felsspitzen: im Kreis um den Zaubernden, nach außen geneigt; das Geröll bleibt am Fuß
    def stone(self) -> None:
        parts, size = pieces(self.ctx, "StoneSpike", 3)
        spike, rubble = parts["spike"][2], parts["rubble"][2]
        bones, moves = [], {}
        for i in range(SPIKES):
            lean, tilt, turn, tall = 7 + 12 * (i * 5 % 7) / 6, 9 * math.sin(i * 2.3), i * 137 % 360, 0.92 + 0.2 * (i * 3 % 5) / 4
            bones += [bone(f"kreis{i}", "root"), bone(f"ort{i}", f"kreis{i}"), bone(f"neigung{i}", f"ort{i}", rotation=(lean, 0, tilt)), bone(f"fels{i}", f"neigung{i}", rotation=(0, turn, 0), cubes=spike),
                      bone(f"schutt{i}", f"ort{i}", rotation=(0, turn * 2 % 360, 0), cubes=rubble)]
            moves |= {f"kreis{i}": {"rotation": [0, f"{i} * variable.schritt + {jitter(i)}", 0]},
                      f"ort{i}": {"position": [0, floor(i), "-variable.weit"], "scale": f"variable.n > {i} ? variable.s * {rig.rnd(tall)} : 0"},
                      f"fels{i}": {"position": [0, f"(variable.p{i % 3} - 1.0) * 46.0", 0]},
                      f"schutt{i}": {"scale": "variable.schutt"}}
        base = SPELL.format("stone_spike")
        self.add("stein", bones, size, 10, 6, ember(load(self.ctx, base), load(self.ctx, base + "_glow")), GLOWING, moves)
        self.spike = spike, rubble, size

    # ---------------------------------------------------------------- Eiskristalle: schießen einer nach dem anderen aus dem Boden, vom Zaubernden fort
    def frost(self) -> None:
        parts, size = pieces(self.ctx, "IcePrison", 14)
        bones, moves = [], {}
        for i in range(CRYSTALS):
            turn = i * 73 % 360
            bones += [bone(f"ort{i}", "root"), bone(f"mitte{i}", f"ort{i}", rotation=(5, turn, 4), cubes=parts[f"shard{i * 2 % 8}"][2]), bone(f"seite{i}", f"ort{i}", rotation=(0, turn + 40, 0))]
            # vier kleinere lehnen sich ringsum nach außen
            for k, (x, z, lean) in enumerate(((7, 2, 27), (-6.5, 3, 24), (1, -7, 33), (-2, 7.5, 38))):
                way = math.degrees(math.atan2(-x, -z))
                bones.append(bone(f"kante{i}_{k}", f"seite{i}", (x, -3 * (k > 1), z), (0, way, 0)))
                bones.append(bone(f"splitter{i}_{k}", f"kante{i}_{k}", (x, -3 * (k > 1), z), (lean, 0, 0), shifted(parts[f"shard{(i * 2 + (1, 3, 5, 7)[k]) % 8}"][2], (x, -3 * (k > 1), z))))
            far, size_i = f"(32.0 + variable.schritt * {i})", rig.rnd(0.84 + 0.34 * i / (CRYSTALS - 1) + 0.1 * math.sin(i * 2.1))
            grown = back(f"(variable.t - {rig.rnd(i * 0.9)}) / 3.0")
            moves[f"ort{i}"] = {"position": [f"{aside(i)} * {far}", floor(i), f"-{far}"], "scale": [
                f"variable.n > {i} ? variable.s * {size_i} * {grown} : 0", f"variable.n > {i} ? variable.s * {size_i} * {grown} * math.clamp((variable.life + {i * 2} - variable.t) / 3.0, 0.0, 1.0) : 0",
                f"variable.n > {i} ? variable.s * {size_i} * {grown} : 0"]}
        base = SPELL.format("ice_prison")
        self.add("frost", bones, size, 26, 6, bright(load(self.ctx, base), load(self.ctx, base + "_glow"), 0.95), GLASSY, moves, ignore_lighting=True)

    # ---------------------------------------------------------------- Eiskerker: Kristall um Kristall schießt empor, oben neigen sie sich zusammen; beim Zerspringen weiten sie sich
    def prison(self) -> None:
        parts, size = pieces(self.ctx, "IcePrison", 5)
        bones, moves = [bone("kerker", "root")], {"kerker": {"scale": "variable.s"}}
        for i in range(8):
            at, turn, cubes = parts[f"shard{i}"]
            spot = (at[0], 24 - at[1], at[2])
            bones += [bone(f"wand{i}", "kerker", spot, (0, turn[1], 0)), bone(f"kristall{i}", f"wand{i}", spot, (12 + 5 * (i % 2), 0, 3 - 2 * (i % 4)), shifted(cubes, spot))]
            grown = back(f"(variable.t - {rig.rnd(i * 0.6)}) / 3.0")
            moves[f"wand{i}"] = {"scale": [f"{grown} * (1.0 + variable.bruch * 0.4)", f"{grown} * (1.0 - variable.bruch * variable.bruch)", f"{grown} * (1.0 + variable.bruch * 0.4)"]}
        self.add("kerker", bones, size, 6, 7, self.textures["frost"], GLASSY, moves, ignore_lighting=True)

    # ---------------------------------------------------------------- Ranken: drei winden sich um den Gegner aus dem Boden und greifen nach innen
    def roots(self) -> None:
        parts, size = pieces(self.ctx, "ThornVine", 3)
        bones, moves = [], {}
        for j in range(VINES):
            bones += [bone(f"kreis{j}", "root", rotation=(0, j * 360 / VINES + 17 * j, 0)), bone(f"ort{j}", f"kreis{j}"), bone(f"lage{j}", f"ort{j}", rotation=(9, 0, 6 - 6 * j))]
            moves[f"ort{j}"] = {"position": [0, 0, "-variable.weit"], "scale": f"variable.n > {j} ? variable.s * {rig.rnd(1 - 0.09 * j)} : 0"}
            high, phase = 0.0, j * 131
            for i in range(6):
                at, _, cubes = parts[f"seg{i}"]
                high += (24 - at[1]) if i == 0 else -at[1]
                name, k = f"glied{j}_{i}", (i + 1) / 6
                bones.append(bone(name, f"glied{j}_{i - 1}" if i else f"lage{j}", (0, high, 0), None, shifted(cubes, (0, high, 0))))
                # wiegt sich wie in Java; dazu krümmt sie sich, sobald sie draußen ist, immer enger um ihr Opfer
                moves[name] = {"rotation": [f"math.sin(variable.t * 12.6 + {rig.rnd(i * 45.8 + phase, 1)}) * {rig.rnd(8 * k, 1)} - variable.griff * {rig.rnd(3 + 17 * k, 1) if i else 0}", 0,
                                            f"math.cos(variable.t * 9.74 + {rig.rnd(i * 51.6 + phase, 1)}) * {rig.rnd(6.9 * k, 1)}"]}
                if i == 0:
                    moves[name]["position"] = [0, "(variable.ranke - 1.0) * 54.0", 0]
        base = SPELL.format("thorn_vine")
        self.add("ranken", bones, size, 5, 5, ember(load(self.ctx, base), load(self.ctx, base + "_glow")), GLOWING, moves)
        self.vine = [b for b in bones if b["name"].split("_")[0].endswith("0")], {name: move for name, move in moves.items() if name.split("_")[0].endswith("0")}, size

    # ---------------------------------------------------------------- Flutwelle: nach vorn gekrümmt, mit Gischtkamm, die Ränder bleiben zurück
    def wave(self) -> None:
        cols, rows, half, height = 12, 5, 2.5, 2.7
        at = lambda a, u, tall: ((x := (a - 0.5) * 2) * half, height * u * tall, -0.9 * x * x + 0.7 * u * u)
        cubes = []
        for c in range(cols):
            for r in range(rows):
                a0, a1, u0, u1 = c / cols, (c + 1) / cols, r / rows, (r + 1) / rows
                tall = 1 - 0.25 * (a0 + a1 - 1) ** 2          # am Rand niedriger, je Spalte gleich: sonst verschöben sich die Reihen gegeneinander
                corners = np.array([at(a0, u0, tall), at(a1, u0, tall), at(a1, u1, tall), at(a0, u1, tall)])
                # die vier Ecken liegen nicht genau in einer Ebene: ein Rechteck durch die Mitten der Kanten, ein wenig größer, damit keine Fuge bleibt
                middle, across, up = corners.mean(0), (corners[1] + corners[2] - corners[0] - corners[3]) / 2, (corners[2] + corners[3] - corners[0] - corners[1]) / 2
                up = up - across * (up @ across) / (across @ across)
                across, up = across * 0.54, up * 0.53
                quad = [middle - across + up, middle + across + up, middle + across - up, middle - across - up]
                uv = np.array([[a0, 1 - u1], [a1, 1 - u1], [a1, 1 - u0], [a0, 1 - u0]]) * [0.75, 1]
                cube = flat_quad(quad, uv, (256, 32))
                face = cube["uv"]["north"]
                cube["uv"]["south"] = {"uv": rig.vec(face["uv"][0] + face["uv_size"][0], face["uv"][1]), "uv_size": rig.vec(-face["uv_size"][0], face["uv_size"][1])}
                cubes.append(cube)
        picture = load(self.ctx, "entity/spell/wave")
        foam = np.clip((picture[..., :3].min(-1, keepdims=True) - 0.45) / 0.3, 0, 1)
        picture = np.dstack([picture[..., :3], (0.80 + 0.18 * foam) * (picture[..., 3:] > 0)])
        moves = {"welle": {"position": [0, 0, "-variable.weit * math.clamp(variable.t / variable.life, 0.0, 1.0)"], "scale": [f"variable.s / {half * 2}", "variable.hoch", 1]}}
        self.add("welle", [bone("welle", "root", cubes=cubes)], (256, 32), 28, 8, np.tile(picture, (1, 4, 1)), GLASSY, moves, uv_anim={"offset": ["math.mod(variable.t * 0.05, 1.0) * 0.25", 0], "scale": [1, 1]})

    # ---------------------------------------------------------------- einzelne Stücke, wie sie in Java sind: Mondkristalle, Korallenspieße, Steinfaust, Giftblüte
    def whole(self, java, least=2.0) -> tuple:
        """Alle Knochen eines Modells unter einem Knochen „ort“ (Maßstab), mit ihrem Bildmaß."""
        parts, size = pieces(self.ctx, java, least)
        parent = {p["name"]: p.get("parent") for p in javageo.parts(self.ctx, f"{java}Geometry")}
        spots, bones = {"root": np.array([0, 24, 0.0])}, [bone("ort", "root")]
        for part, (at, turn, cubes) in parts.items():
            if part == "root":
                continue
            spots[part] = spots[parent[part]] + [at[0], -at[1], at[2]]
            bones.append(bone(part, "ort" if parent[part] == "root" else parent[part], spots[part], turn if any(turn) else None, shifted(cubes, spots[part])))
        return bones, size

    def single(self) -> None:
        look = lambda name: ember(load(self.ctx, SPELL.format(name)), load(self.ctx, SPELL.format(name) + "_glow"))
        rise = lambda come, go: f"math.min({back(f'variable.t / {come}')}, {ease(f'(variable.life - variable.t) / {go}')})"
        bones, size = self.whole("MoonCrystal")
        moves = {"ort": {"scale": "variable.s"}, "crystals": {"position": [0, f"({rise(3.5, 8.0)} - 1.0) * 40.0", 0]}, "rubble": {"scale": "variable.schutt"}}
        self.add("mond", bones, size, 5, 5, look("moon_crystal"), GLOWING, moves)
        self.add("koralle", bones, size, 5, 5, look("coral_spike"), GLOWING, moves)
        bones, size = self.whole("StoneFist")
        # die Faust ballt sich im Aufstieg
        self.add("faust", bones, size, 6, 6, look("stone_fist"), GLOWING, {"ort": {"scale": "variable.s"}, "arm": {"position": [0, f"({rise(4.0, 9.0)} - 1.0) * 40.0", 0]},
                                                                           "fist": {"rotation": [f"-31.5 * (1.0 - {ease('variable.t / 5.0')}) + math.sin(variable.t * 34.4) * 1.2", 0, 0]}})
        # die Blüte wächst, öffnet ihre Blätter, atmet Sporen aus und welkt
        bones, size = self.whole("PoisonFlower")
        wilt, breath = "math.clamp((variable.t - variable.life + 16.0) / 16.0, 0.0, 1.0)", "(variable.t > 24.0 ? math.sin(variable.t * 17.8) : 0.0)"
        petal = f"-77.9 + 51.6 * {ease('(variable.t - 14.0) / 10.0')} + 4.6 * {breath} + 68.8 * {wilt}"
        self.add("bluete", bones, size, 7, 6, look("poison_flower"), GLOWING, {
            "ort": {"scale": f"variable.s * math.max(0.01, {ease('variable.t / 16.0')}) * (1.0 - 0.35 * {wilt}) * math.clamp((variable.life - variable.t) / 5.0, 0.0, 1.0)"},
            "stem": {"rotation": [f"math.sin(variable.t * 4.0) * 2.9 + {wilt} * 14.3", 0, 0]}, "bulb": {"scale": f"1.0 + 0.06 * {breath}"},
            **{f"petal{i}": {"rotation": [petal, 0, 0]} for i in range(6)}, **{f"leaf{i}": {"rotation": [f"math.sin(variable.t * 5.7 + {rig.rnd(i * 57.3, 1)}) * 3.4 + {wilt} * 22.9", 0, 0]} for i in range(4)}})

    # ---------------------------------------------------------------- dieselben für die Bosse: eine einzelne Spitze oder Ranke (viele zugleich: So wenig Knochen wie möglich), Spitzen in einer Reihe
    def few(self) -> None:
        spike, rubble, size = self.spike
        self.add("spitze", [bone("ort", "root"), bone("fels", "ort", rotation=(6, 0, 4), cubes=spike), bone("schutt", "ort", cubes=rubble)], size, 5, 6, self.textures["stein"], GLOWING, {
            "ort": {"scale": "variable.s"}, "fels": {"position": [0, "(variable.p0 - 1.0) * 46.0", 0]}, "schutt": {"scale": "variable.schutt"}})
        bones, moves, size = self.vine
        self.add("ranke", bones, size, 5, 5, self.textures["ranken"], GLOWING, moves)
        # eine nach der anderen bricht hervor, jede steht gleich lange
        moves = {}
        for i in range(SPIKES):
            own = f"(variable.t - {i} * variable.takt)"
            moves |= {f"kreis{i}": {"rotation": [0, 0, 0]}, f"ort{i}": {"position": [rig.rnd(3.2 * math.sin(math.radians(i * 97 + 40)), 2), floor(i), f"-{i} * variable.weit"],
                                                                       "scale": f"variable.n > {i} && {own} > 0.0 ? variable.s * {rig.rnd(0.86 + 0.3 * (i * 3 % 5) / 4)} : 0"},
                      f"fels{i}": {"position": [0, f"(math.min({back(f'{own} / 3.0')}, {ease(f'(variable.life - {own}) / 7.0')}) - 1.0) * 46.0", 0]},
                      f"schutt{i}": {"scale": f"math.clamp({own} / 2.0, 0.0, 1.0) * math.clamp((variable.life - {own}) / 4.0, 0.0, 1.0)"}}
        self.add("reihe", [], size, 0, 0, None, GLOWING, moves, like="stein")

    # ---------------------------------------------------------------- Netzgefängnis der Spinnen: acht Seidenbahnen wachsen empor, zuletzt der Knoten; beim Zerreißen weiten sie sich
    def silk(self) -> None:
        parts, size = pieces(self.ctx, "WebCocoon", 0)
        bones, moves = [bone("netz", "root")], {"netz": {"scale": "variable.s"}}
        for i in range(8):
            at, turn, cubes = parts[f"shard{i}"]
            spot, strip = (at[0], 24 - at[1], at[2]), []
            for cube in cubes:
                if cube["size"][0] > 5:                      # ein Querfaden: in Java steht er seitlich ab, hier führt er bis zur nächsten Bahn
                    depth, low = cube["origin"][2] + cube["size"][2] / 2, min(cube["origin"][0], 0)
                    long = 2 * (math.hypot(at[0], at[2]) + depth) * math.sin(math.pi / 8)
                    cube = dict(cube, origin=rig.vec(-long if low < -1 else 0, *cube["origin"][1:]), size=rig.vec(long, *cube["size"][1:]), pivot=rig.vec(0, 0, depth), rotation=[0, -22.5 if low < -1 else 22.5, 0])
                strip.append(cube)
            bones.append(bone(f"bahn{i}", "netz", spot, turn, shifted(strip, spot)))
            grown = back(f"(variable.t - {rig.rnd(i * 0.6)}) / 3.0")
            moves[f"bahn{i}"] = {"scale": [f"{grown} * (1.0 + variable.bruch * 0.25)", grown, f"{grown} * (1.0 + variable.bruch * 0.25)"]}
        # (in Java schwebt der Knoten einen halben Block über den Bahnen; hier sitzt er, wo sie zusammenlaufen)
        cubes, spot = parts["cap"][2], (0, 29.5, 0)
        bones.append(bone("knoten", "netz", spot, None, shifted(cubes, spot)))
        moves["knoten"] = {"scale": f"{back('(variable.t - 6.0) / 3.0')} * (1.0 + variable.bruch * 0.3)", "position": [0, "variable.bruch * 4.0", 0]}
        base = SPELL.format("web_cocoon")
        self.add("netz", bones, size, 5, 6, bright(load(self.ctx, base), load(self.ctx, base + "_glow")), GLASSY, moves)

    # ---------------------------------------------------------------- Käfig der Miniboss-Fesseln (Kettenherr, Pharao, Schattenarchivar): Stab um Stab schießt aus dem Boden, oben biegen sie sich
    # zusammen; dann schließen sich zwei Reifen. In Java nimmt jeder den Eiskerker, ein eiserner in seiner Farbe passt besser zu ihnen.
    def bars(self) -> None:
        count, r, straight = 10, 13, 25
        rng = np.random.default_rng(11)
        shine = np.interp(np.arange(16), [0, 4, 7, 11, 15], [0.5, 0.82, 1.0, 0.74, 0.42])
        iron = np.repeat((shine[None] * (0.94 + 0.06 * (rng.random((64, 1)) > 0.3)))[..., None], 3, axis=2) * np.array([0.93, 0.95, 1.0])
        iron[::16] *= 0.72                                                                     # Schmiedekerben
        picture = np.dstack([np.clip(iron, 0, 1), np.ones((64, 16))])
        side = lambda wide, high: {face: {"uv": [0, 0], "uv_size": rig.vec(wide, high)} for face in ("north", "south", "east", "west")}
        caps = {face: {"uv": [4, 2], "uv_size": [6, 4]} for face in ("up", "down")}
        bones, moves = [bone("gitter", "root"), bone("reifen", "gitter")], {"gitter": {"scale": "variable.s"}}
        rise = lambda late: f"math.min({back(f'(variable.t - {rig.rnd(late)}) / 3.0')}, {ease('(variable.life - variable.t) / 5.0')})"
        for i in range(count):
            thick = 2.4 if i % 2 == 0 else 1.9
            bent = {"pivot": rig.vec(0, straight, -r), "rotation": [-24, 0, 0]}
            bones += [bone(f"seite{i}", "gitter", rotation=(0, i * 360 / count, 0)), bone(f"stab{i}", f"seite{i}", cubes=[
                {"origin": rig.vec(-thick / 2, 0, -r - thick / 2), "size": rig.vec(thick, straight + 0.4, thick), "uv": {**side(16, 50), **caps}},
                {"origin": rig.vec(-thick / 2 + 0.05, straight, -r - thick / 2 + 0.05), "size": rig.vec(thick - 0.1, 10, thick - 0.1), **bent, "uv": {**side(16, 20), **caps}},
                {"origin": rig.vec(-0.55, straight + 10, -r - 0.55), "size": [1.1, 3, 1.1], **bent, "uv": {**side(8, 6), **caps}}])]
            moves[f"stab{i}"] = {"position": [0, f"({rise(i * 3 % count * 0.4)} - 1.0) * 42.0", 0]}
        wide, flat = 2 * r * math.tan(math.pi / count) + 0.5, {**{face: {"uv": [0, 0], "uv_size": [16, 16]} for face in ("north", "south")}, "up": {"uv": [0, 6], "uv_size": [16, 4]}, "down": {"uv": [0, 10], "uv_size": [16, 4]}}
        bones[1]["cubes"] = [{"origin": rig.vec(-wide / 2, y, -r - 0.7), "size": rig.vec(wide, 2.2, 1.4), "pivot": [0, 0, 0], "rotation": rig.vec(0, (i + 0.5) * 360 / count, 0), "uv": flat} for y in (4, 20) for i in range(count)]
        moves["reifen"] = {"scale": f"math.max(0.01, math.min({back('(variable.t - 4.0) / 4.0')}, {ease('(variable.life - variable.t - 2.0) / 3.0')}))"}
        self.add("gitter", bones, (16, 64), 5, 6, picture, CUTOUT, moves, overlay_color={"r": 0.0, "g": 0.0, "b": 0.0, "a": 0.0}, color={"r": "variable.rot", "g": "variable.gruen", "b": "variable.blau", "a": 1.0})

    # ---------------------------------------------------------------- Zahnrad des Uhrwerks: bricht als Sägeblatt aus dem Boden – oder stürzt herab (`takt`: aus so vielen Blöcken) und bleibt schräg stecken
    def wheel(self) -> None:
        teeth, root, half, r = 12, 0.8, 0.12 * 16, 16
        face, rim = load(self.ctx, "entity/spell/cog"), load(self.ctx, "entity/spell/cog_rim")
        picture = np.zeros((64, 96, 4), np.float32)
        picture[:, :64], picture[:16, 64:80] = face, rim
        cubes = [{"origin": rig.vec(side * half, -r, -r), "size": [0, 2 * r, 2 * r], "uv": {"east" if side > 0 else "west": {"uv": [0, 0], "uv_size": [64, 64]}}} for side in (1, -1)]
        band = {"uv": [64, 0], "uv_size": [16, 16]}
        tooth, gap = 2 * r * math.sin(math.radians(7)), 2 * r * root * math.sin(math.radians(8))
        for i in range(teeth):
            turned = {"pivot": [0, 0, 0], "rotation": rig.vec(i * 30, 0, 0)}
            cubes.append({"origin": rig.vec(-half, r * root * 0.97, -tooth / 2), "size": rig.vec(2 * half, r * (1 - root * 0.97) - 0.1, tooth), **turned, "uv": {"up": band, "north": band, "south": band}})
            cubes.append({"origin": rig.vec(-half, r * root * math.cos(math.radians(8)), -gap / 2), "size": rig.vec(2 * half, 0, gap), "pivot": [0, 0, 0], "rotation": rig.vec(i * 30 + 15, 0, 0), "uv": {"up": band}})
        sink, fallen = ease("(variable.t - variable.life + 6.0) / 6.0"), "math.max(variable.t - 4.0, 0.0)"
        drop = "math.pow(math.clamp(variable.t / 4.0, 0.0, 1.0), 2.0)"
        falls = "variable.takt >= 1.0"
        self.add("zahnrad", [bone("ort", "root"), bone("neigung", "ort"), bone("lauf", "neigung", cubes=cubes)], (96, 64), 8, 20, picture, CUTOUT, {
            "ort": {"scale": "variable.s", "position": [0, f"16.0 * ({falls} ? variable.s * (0.55 - 1.4 * {sink}) + variable.takt * (1.0 - {drop}) : variable.s * (1.45 * {ease('variable.t / 4.0')} - 1.0 - 1.5 * {sink}))", 0]},
            "neigung": {"rotation": [0, 0, f"{falls} && variable.t > 4.0 ? 14.0 * (1.0 - math.exp({fallen} * -0.6)) + 4.0 * math.sin({fallen} * 80.2) * math.exp({fallen} * -0.35) : 0.0"]},
            "lauf": {"rotation": [f"{falls} ? math.min(variable.t, 4.0) * 45.0 + 50.0 * (1.0 - math.exp({fallen} * -0.3)) : variable.t * 32.0", 0, 0]}})

    # ---------------------------------------------------------------- Bebenring: ein Schein in seiner Farbe, darin ein fast weißer Kern; beide drehen sich gegeneinander
    def hoop(self) -> None:
        sides, wall = 40, 0.9 * 16
        beam = load(self.ctx, "entity/spell/beam")[..., 0].T[::-1]                      # Zeilen: die Höhe der Wand, Spalten: rings herum
        high, long = beam.shape
        turn = np.arange(long) * 2 * np.pi / long
        flicker = 0.86 + 0.14 * np.sin(turn * 5 + 1) * np.sin(turn * 3)
        # der Kern züngelt: mal schmal, mal bis an den Rand seines Bandes
        up, reach = np.abs((np.arange(high) + 0.5) / high * 2 - 1)[:, None], 0.42 + 0.2 * np.sin(turn * 7 + 2) * np.sin(turn * 4 + 1) + 0.12 * np.sin(turn * 13)
        wide = 2 * 16 * math.tan(math.pi / sides) * 1.015
        band = lambda low, top, r: [{"origin": rig.vec(-wide / 2, low, -r), "size": rig.vec(wide, top - low, 0), "pivot": [0, 0, 0], "rotation": rig.vec(0, i * 360 / sides, 0), "uv": {
            "north": {"uv": rig.vec(i * long / sides, 0), "uv_size": rig.vec(long / sides, high)}, "south": {"uv": rig.vec((i + 1) * long / sides, 0), "uv_size": rig.vec(-long / sides, high)}}} for i in range(sides)]
        far = "math.lerp(variable.s, variable.weit * 0.0625, math.clamp(variable.t / variable.life, 0.0, 1.0))"
        self.add("beben", [bone("beben", "root"), bone("schein", "beben", cubes=band(0, wall * 1.35, 16))], (long, high), 128, 5, white(np.clip(beam * flicker, 0, 1) ** 0.75), GLASSY, {
            "beben": {"scale": [far, "variable.takt * (0.4 + 0.6 * variable.wand)", far]}, "schein": {"rotation": [0, "variable.t * 2.5", 0]},
            "kern": {"rotation": [0, "variable.t * -4.0", 0], "scale": [1, "variable.wand", 1]}}, **tinted(0, "variable.wand"))
        # (der Kern steht innen und außen ein Stück vor dem Schein: In derselben Ebene flackerten beide am Gerät)
        core = [cube for r in (15.7, 16.3) for cube in band(wall * 0.2, wall * 0.8, r)]
        self.core("beben", [bone("beben", "root"), bone("kern", "beben", (0, wall * 0.5, 0), cubes=core)], (long, high), 128, 5, white((up < reach) * 1.0), 0.7)

    # ---------------------------------------------------------------- Auf demselben Leib darf nur EINE durchscheinende Schicht liegen (schichten.py: Die zweite fiele am Gerät durch oder verschwände). Was gleißt, ist
    # darum ein fester Kern mit eigenem Modell: Er kommt zuerst, fast weiß, und der Schein in der Farbe des Zaubers legt sich um ihn. Beide bewegt dieselbe Bewegung.
    def core(self, form, bones, size, wide, high, picture, pale=0.65, **more) -> None:
        name = f"{form}_kern"
        self.shapes.append(geometry(f"spell_fx.{name}", [bone("root"), *bones], size, wide, high))
        self.textures[name] = save(self.ctx, f"entity/spell_fx_{name}", picture)
        self.renders[name] = (self.renders[form][0], CUTOUT, {**tinted(pale), **more}, name)

    # ---------------------------------------------------------------- Riss im Boden (FISSURE): ein dunkler, gezackter Spalt, an beiden Enden spitz, in dem Licht glüht; er reißt vom Ursprung her auf (`takt`: nach
    # so vielen Ticks) und schließt sich wieder. Er besteht aus Stücken: Wie viele es sind und wie lang jedes wird, sagt das Script.
    def crack(self) -> None:
        rng, step, dark = np.random.default_rng(5), CRACK * 16 / 3, np.array([20, 6, 31]) / 255
        across, y = np.abs((np.arange(16) + 0.5) / 8 - 1)[None], np.arange(32)[:, None] / 32 * 2 * np.pi
        flow = 0.86 + 0.14 * np.sin(y * 3 + 1) * np.sin(y * 2)
        glow = (np.clip(1.08 - across / 0.86, 0, 1) ** 0.9 * flow)[..., None]
        gap = np.dstack([dark * (1 - glow) + glow, np.repeat(0.94 * smooth(1 - across, 0, 0.22), 32, 0)])
        light = white((np.abs((np.arange(8) + 0.5) / 4 - 1)[None] < 0.62 + 0.24 * np.sin(y * 5 + 2) * np.sin(y * 3) + 0.14 * np.sin(y * 9)) * 1.0)
        bones, lit, moves = [], [], {}
        for i, piece in enumerate(["anfang", *(f"mitte{k}" for k in range(1, CRACKS - 1)), "ende"]):
            last, slim = piece == "ende", {"anfang": (0.36, 0.64, 0.86), "ende": (0.86, 0.64, 0.36)}.get(piece, (1, 1, 1))
            jag = [0, *(rng.choice([-1, 1], 2) * rng.uniform(2, 5.6, 2)), 0]
            for into, wide, up, uv in ((bones, 16.0, 1.0, [16, 32]), (lit, 4.6, 1.8, [8, 32])):
                cubes = []
                for k in range(3):
                    w, dx, x, z = wide * slim[k], jag[k + 1] - jag[k], (jag[k] + jag[k + 1]) / 2, -(k + 0.5) * step
                    long, face, y0 = math.hypot(dx, step) + 1.2, {"uv": [0, 0], "uv_size": uv}, up + 0.07 * k + 0.2 * (i % 2)          # (wo sich zwei Stücke überlappen, liegt eines höher)
                    cubes.append({"origin": rig.vec(x - w / 2, y0, z - long / 2), "size": rig.vec(w, 0, long), "pivot": rig.vec(x, y0, z), "rotation": rig.vec(0, -math.degrees(math.atan2(dx, step)), 0), "uv": {"up": face, "down": face}})
                into.append(bone(piece, "root", cubes=cubes))
            index = "(variable.n - 1.0)" if last else str(i)
            grown = f"math.clamp(variable.riss * variable.n - {index}, 0.0, 1.0)"
            there = f"{grown} > 0.0" if last or not i else f"variable.n > {i + 1} && {grown} > 0.0"
            low = "(math.mod(math.floor((variable.n > 6 ? variable.h1 : variable.h0) / math.pow(8, math.mod(variable.n - 1.0, 6.0))), 8) - 4) * 8" if last else floor(i)
            moves[piece] = {"position": [0, low, f"-{index} * variable.weit / variable.n"], "scale": [f"{there} ? variable.spalt : 0", 1, f"{there} ? {grown} * variable.weit / variable.n / {rig.rnd(CRACK * 16)} : 0"]}
        self.add("riss", bones, (16, 32), 64, 8, gap, GLASSY, moves, **tinted(0, "math.clamp((variable.life - variable.t) / 5.0, 0.0, 1.0)"))
        self.core("riss", lit, (8, 32), 64, 8, light, 0.62)

    # ---------------------------------------------------------------- Schwarzes Loch (VORTEX): dunkler Kern in einem gleißenden Lichtring, dahinter ein Wirbel, der zum Betrachter schaut, dazu die gekippte Scheibe
    # in zwei Lagen, die innere schneller. Zum Schluss stürzt alles in sich zusammen. (Den weichen Schein darum macht ein Funke: Eine so große Fläche schnitte alles ab, was dahinter fliegt.)
    def hole(self) -> None:
        grey, dark = (lambda name: load(self.ctx, f"entity/spell/{name}")[..., :3].max(-1)), np.array([28, 11, 51]) / 255
        lens = np.zeros((128, 128), np.float32)
        lens[29:99, 29:99] = np.asarray(Image.fromarray((grey("lens") * 255).astype(np.uint8)).resize((70, 70), Image.BILINEAR), np.float32) / 255
        arms = np.maximum(grey("disk"), lens * 0.9)[..., None]
        whirl = np.dstack([dark * (1 - arms) + arms, np.maximum(load(self.ctx, "entity/spell/swirl")[..., 3:] * 0.82, arms)])
        lying = lambda half, up=0.0: {"origin": rig.vec(-half, up, -half), "size": rig.vec(2 * half, 0, 2 * half), "uv": {face: {"uv": [128, 0], "uv_size": [128, 128]} for face in ("up", "down")}}
        eyes = {"rotation": ["query.camera_rotation(0)", "query.camera_rotation(1) - variable.yaw", 0]}
        grown, fallen = ease("variable.t / 10.0"), "math.clamp((variable.life - variable.t) / 6.0, 0.0, 1.0)"
        self.add("loch", [bone("loch", "root"), bone("lage", "loch", rotation=(24, 0, 0)), bone("aussen", "lage", cubes=[lying(16)]), bone("innen", "lage", cubes=[lying(9.9, 0.7)]),
                          bone("blick", "loch"), bone("arme", "blick", cubes=[plane(12.5, [0, 0, 128, 128], 0.4)])], (256, 128), 40, 40, np.concatenate([whirl, white(grey("disk"))], 1), GLASSY, {
            "loch": {"scale": f"variable.s * {grown} * {fallen} * {fallen}"}, "blick": eyes, "arme": {"rotation": [0, 0, "variable.t * 9.0"]},
            "aussen": {"rotation": [0, "variable.t * -5.0", 0]}, "innen": {"rotation": [0, "variable.t * -11.0", 0]}, "auge": eyes,
            "mitte": {"scale": f"variable.s * {grown} * (0.35 + 0.65 * {fallen}) * (1.0 + 0.05 * math.sin(variable.t * 40.1))"}}, **tinted(0.08))
        yy, xx = (np.mgrid[0:32, 0:32] + 0.5) / 16 - 1
        r = np.hypot(xx, yy)
        eye = np.dstack([np.repeat(np.where(r < 0.76, 0.012, 1.0)[..., None], 3, 2), (r < 0.93) * 1.0])
        self.core("loch", [bone("mitte", "root"), bone("auge", "mitte"), bone("kern", "auge", cubes=[plane(6.4, [0, 0, 32, 32], -0.8)])], (32, 32), 40, 40, eye, 0.6)

    # ---------------------------------------------------------------- vier Strahlen, die sich um ihre Mitte drehen (BEAM): je zwei gekreuzte Bänder, in denen das Licht nach außen läuft, und ein Schein an jedem Ende.
    # `takt`: Grad je Tick, `count` 1: andersherum.
    def rays(self) -> None:
        beam, y = load(self.ctx, "entity/spell/beam")[..., 0], np.arange(256)[:, None] / 256 * 2 * np.pi
        picture = np.zeros((128, 96, 4), np.float32)
        picture[:, :32], picture[:64, 32:] = np.tile(white(np.clip(beam, 0, 1) ** 0.8), (2, 1, 1)), white(load(self.ctx, "entity/spell/glow")[..., 0])
        # der Kern ist ein Stab, kein Band: Läge er in der Ebene des Scheins, flackerten beide am Gerät. Heller und dunkler läuft das Licht durch ihn nach außen
        light = np.ones((128, 8, 4)) * np.dstack([np.repeat((0.95 + 0.05 * np.sin(y[::2] * 9) * np.sin(y[::2] * 4 + 1))[..., None], 3, 2), np.ones((128, 1, 1))])
        turn = "(variable.n > 0 ? -1.0 : 1.0) * variable.takt * variable.t"
        moves, bones, lit = {"dreh": {"rotation": [0, turn, 0]}}, [bone("dreh", "root")], [bone("dreh", "root")]
        for k in range(4):
            face = {side: {"uv": [0, 0], "uv_size": [32, 128]} for side in ("up", "down")}
            strip = lambda n: {"origin": rig.vec(-19.2, 0, -16 * (n + 1) / 3), "size": rig.vec(38.4, 0, 16 / 3), "uv": face}  # noqa: B023
            bones += [bone(f"arm{k}", "dreh", rotation=(0, 90 * k, 0)), bone(f"lang{k}", f"arm{k}", cubes=[cube for n in range(3) for cube in (strip(n), {**strip(n), "pivot": [0, 0, -8], "rotation": [0, 0, 90]})])]
            # (das Bild läuft bei den liegenden Seiten längs, bei den stehenden quer: Die tragen darum nur eine Farbe)
            sides = {**{side: {"uv": [0, 0], "uv_size": [8, 64]} for side in ("up", "down")}, **{side: {"uv": [0, 0], "uv_size": [8, 1]} for side in ("east", "west")}}
            lit += [bone(f"arm{k}", "dreh", rotation=(0, 90 * k, 0)), bone(f"lang{k}", f"arm{k}", cubes=[{"origin": rig.vec(-2.6, -2.6, -16), "size": rig.vec(5.2, 5.2, 16), "uv": sides}])]
            bones.append(bone(f"licht{k}", f"arm{k}", cubes=[plane(30, [32, 0, 64, 64])]))
            moves[f"lang{k}"] = {"scale": ["variable.s * variable.strahl", "variable.s * variable.strahl", "variable.weit * 0.0625"]}
            moves[f"licht{k}"] = {"position": [0, 0, "-variable.weit"], "scale": "variable.s * variable.strahl * (1.0 + 0.15 * math.sin(variable.t * 74.5))",
                                  "rotation": ["query.camera_rotation(0)", f"query.camera_rotation(1) - variable.yaw - {turn} - {90 * k}.0", 0]}
        bones.append(bone("lichtmitte", "root", cubes=[plane(24, [32, 0, 64, 64])]))
        moves["lichtmitte"] = {"scale": "variable.s * variable.strahl", "rotation": ["query.camera_rotation(0)", "query.camera_rotation(1) - variable.yaw", 0]}
        self.add("strahlen", bones, (96, 128), 44, 8, picture, GLASSY, moves, **tinted(0.1, 0.95))
        self.core("strahlen", lit, (8, 128), 44, 8, light, 0.7, uv_anim={"offset": [0, "math.mod(variable.t * 0.09, 1.0) * 0.5"], "scale": [1, 1]})

    # ---------------------------------------------------------------- Sichel aus Licht (CRESCENT): eine nach vorn gewölbte Klinge, stehend und liegend, in der Mitte hoch, zu den Spitzen hin schmal, mit gleißendem
    # Kern und einem blassen Nachbild. Sie gleitet `weit` Blöcke voran und folgt dabei dem Boden (dessen Höhe kennt sie an SPIKES Stellen). Gebaut für acht Blöcke Breite; ihr Umriss ist gemalt.
    def sickle(self) -> None:
        half, bulge, middle, tall, parts = 64, 1.1 * 16, 0.85 * 16, 0.95 * 16, 16
        light = lambda v: np.interp(np.clip(v, 0, 1) * 31, np.arange(32), load(self.ctx, "entity/spell/beam")[..., 0].mean(0)) * (np.abs(v - 0.5) < 0.5)
        x = (np.arange(128) + 0.5) / 64 - 1
        bow, rows = 1 - x * x, np.arange(32)[:, None] + 0.5
        flicker = 0.9 + 0.1 * np.sin(x * 23) * np.sin(x * 9 + 1)
        standing = light(((rows - 16) / 16 / np.maximum(bow ** 0.6, 1e-3) + 1) / 2)
        ahead = (bulge * bow - (24 - rows)) / np.hypot(1, 2 * bulge * x / half)                       # wie weit vor der Mitte der Klinge (nach vorn: weniger)
        lying = light(0.36 - ahead / (0.75 * 16 * 1.25 * np.maximum(bow ** 0.8, 1e-3)))
        spot = lambda k: (k * half, -bulge * (1 - k * k))

        def blade(low, high, top, uv_high, thick=0.0):
            """`thick`: Vorder- und Rückseite stehen so weit auseinander (der Kern umschließt den Schein, statt in seiner Ebene zu flackern)."""
            out = []
            for i in range(parts):
                (ax, az), (bx, bz) = spot(2 * i / parts - 1), spot(2 * (i + 1) / parts - 1)
                wide, mx, mz, u = math.hypot(bx - ax, bz - az) + 0.1, (ax + bx) / 2, (az + bz) / 2, 128 / parts
                out.append({"origin": rig.vec(mx - wide / 2, low, mz - thick / 2), "size": rig.vec(wide, high - low, thick), "pivot": rig.vec(mx, 0, mz), "rotation": rig.vec(0, math.degrees(math.atan2(az - bz, bx - ax)), 0), "uv": {
                    "north": {"uv": rig.vec((i + 1) * u, top), "uv_size": rig.vec(-u, uv_high)}, "south": {"uv": rig.vec(i * u, top), "uv_size": rig.vec(u, uv_high)}}})
            return out
        flat = lambda top, thick=0.0: {"origin": rig.vec(-half, middle - thick / 2, -24), "size": rig.vec(2 * half, thick, 32), "uv": {"up": {"uv": [0, top], "uv_size": [128, 32]}, "down": {"uv": [0, top], "uv_size": [128, 32]}}}
        frame = lambda *more: [bone("gleit", "root"), bone("breit", "gleit"), *more]
        k, last = "math.clamp(variable.t / variable.life, 0.0, 1.0)", "(variable.n - 1.0)"
        moves = {"gleit": {"position": [0, "math.lerp(variable.stufe0, variable.stufe1, variable.rest)", f"-variable.weit * {k}"]}, "breit": {"scale": ["variable.s / 8.0 * (0.75 + 0.25 * variable.klinge)", 1, 1]},
                 "nachbild": {"position": [0, 0, "math.min(1.4, variable.weit * 0.0625 / variable.life * 1.8) * 16.0"], "scale": [0.92, 0.7, 0.92]}, "kern": {"scale": [1, "0.1 + 0.9 * variable.klinge", 1]}}
        self.add("sichel", frame(bone("nachbild", "breit", (0, middle, 0), cubes=blade(middle - tall, middle + tall, 64, 32)), bone("schneide", "breit", cubes=[*blade(middle - tall, middle + tall, 0, 32), flat(32)])), (128, 96), 24, 6,
                 white(np.concatenate([standing * flicker, lying * flicker, standing * 0.42], 0) ** 0.8), GLASSY, moves, **tinted(0.05, "variable.klinge"))
        hard = np.concatenate([(np.abs(rows - 16) / 16 < 0.36 * bow ** 0.6 * flicker) & (bow > 0.1), (lying > 0.62) & (bow > 0.16)], 0) * 1.0          # (die Spitzen laufen im Schein aus)
        self.core("sichel", frame(bone("kern", "breit", (0, middle, 0), cubes=[*blade(middle - tall, middle + tall, 0, 32, 1.8), flat(32, 1.8)])), (128, 64), 24, 6, white(hard), 0.75)
        index = lambda i: f"(math.mod(math.floor(({i} > 5.5 ? variable.h1 : variable.h0) / math.pow(8.0, math.mod({i}, 6.0))), 8.0) - 4.0) * 8.0"
        self.before = [f"variable.klinge = {ease('variable.t / 3.0')} * math.clamp((variable.life - variable.t) / 6.0, 0.0, 1.0);", f"variable.stelle = {k} * {last};", "variable.rest = variable.stelle - math.floor(variable.stelle);",
                       f"variable.stufe0 = {index('math.floor(variable.stelle)')};", f"variable.stufe1 = {index(f'math.min(math.floor(variable.stelle) + 1.0, {last})')};"]

    def write(self) -> None:
        name = "spell_fx"
        properties = {"form": ("int", 0, len(self.moves) - 1), "count": ("int", 0, SPIKES), "size": ("float", 0, 16), "far": ("float", 0, 128), "life": ("float", 0, 400), "yaw": ("float", -360, 720), "tint": ("int", 0, 0xFFFFFF),
                      "h0": ("float", 0, 262143), "h1": ("float", 0, 262143), "pace": ("float", 0, 100)}
        self.ctx.write("bp", f"entities/{name}.json", props(name, {
            f"{MOD}:{k}": {"type": kind, "range": [low, high] if kind == "int" else [float(low), float(high)], "default": (high if k == "tint" else 0) if kind == "int" else 0.0, "client_sync": True} for k, (kind, low, high) in properties.items()}))
        self.ctx.write("rp", f"models/entity/{name}.geo.json", {"format_version": "1.12.0", "minecraft:geometry": self.shapes})
        self.ctx.write("rp", f"animations/{name}.animation.json", {"format_version": "1.8.0", "animations": {f"animation.kaw.{name}.{form}": {"loop": True, "bones": moves} for form, moves in self.moves.items()}})
        self.ctx.write("rp", f"render_controllers/{name}.render_controllers.json", {"format_version": "1.8.0", "render_controllers": {
            f"controller.render.kaw.{name}.{form}": {"geometry": f"Geometry.{shape}", "materials": [{"*": f"Material.{shape}"}], "textures": [f"Texture.{shape}"],
                                                         "overlay_color": {"r": "variable.rot", "g": "variable.gruen", "b": "variable.blau", "a": "variable.ton"}, **more} for form, (_, _, more, shape) in self.renders.items()}})
        when = {form: f"{P('form')} == {number}" for form, (number, *_) in self.renders.items()}
        own = [form for form, (*_, shape) in self.renders.items() if shape == form]
        life, sink = "variable.life", lambda part: ease(f"(variable.life * {part} - variable.t) / 7.0")
        self.ctx.write("rp", f"entity/{name}.entity.json", {"format_version": "1.10.0", "minecraft:client_entity": {"description": {
            "identifier": f"{MOD}:{name}", "min_engine_version": "1.26.0", "materials": {form: self.renders[form][1] for form in own}, "textures": {form: self.textures[form] for form in own},
            "geometry": {form: f"geometry.kaw.{name}.{form}" for form in own}, "animations": {form: f"animation.kaw.{name}.{form}" for form in self.moves},
            "scripts": {"animate": [{form: condition} for form, condition in when.items() if form in self.moves], "pre_animation": [
                "variable.t = query.life_time * 20.0;", f"variable.n = {P('count')};", f"variable.s = {P('size')};", f"variable.weit = {P('far')} * 16.0;", f"variable.life = math.max({P('life')}, 1.0);",
                f"variable.yaw = {P('yaw')};", f"variable.ton = {P('tint')} < {0xFFFFFF} ? 0.4 : 0.0;", f"variable.rot = math.floor({P('tint')} / 65536.0) / 255.0;",
                f"variable.gruen = math.mod(math.floor({P('tint')} / 256.0), 256.0) / 255.0;", f"variable.blau = math.mod({P('tint')}, 256.0) / 255.0;", f"variable.h0 = {P('h0')};", f"variable.h1 = {P('h1')};", f"variable.takt = {P('pace')};",
                # Felsspitzen stehen im Kreis, Kristalle hintereinander
                f"variable.schritt = {P('form')} == 0 ? 360.0 / math.max(variable.n, 1.0) : (variable.weit - 40.0) / math.max(variable.n - 1.0, 1.0);",
                f"variable.auf = {back('variable.t / 3.0')};", *(f"variable.p{k} = math.min(variable.auf, {sink(part)});" for k, part in enumerate((1.0, 0.86, 0.72))),
                f"variable.schutt = math.clamp(variable.t / 2.0, 0.0, 1.0) * math.clamp(({life} - variable.t) / 4.0, 0.0, 1.0);",
                f"variable.bruch = math.clamp((variable.t - {life} + 3.0) / 3.0, 0.0, 1.0);",
                f"variable.wand = {ease('variable.t / 2.0')} * math.clamp(({life} - variable.t) / 6.0, 0.0, 1.0);",
                f"variable.ranke = math.min({ease('variable.t / 5.0')}, {ease(f'({life} - variable.t) / 9.0')});", f"variable.griff = {ease('(variable.t - 3.0) / 9.0')};",
                # ein Riss: vor dem Komma von `takt`, wann er aufreißt, dahinter (Hundertstel), wie lange er dafür braucht (nichts: fünf Ticks, erst schnell, dann langsam)
                "variable.lang = math.round(math.mod(variable.takt, 1.0) * 100.0);",
                f"variable.riss = variable.lang > 0.5 ? math.clamp((variable.t - math.floor(variable.takt)) / variable.lang, 0.0, 1.0) : {ease('(variable.t - variable.takt) / 5.0')};", f"variable.spalt = variable.s * (0.6 + 0.4 * variable.riss) * math.clamp(({life} - variable.t) / 5.0, 0.0, 1.0);",
                f"variable.strahl = math.clamp(variable.t / 1.5, 0.0, 1.0) * math.clamp(({life} - variable.t) / 4.0, 0.0, 1.0);", *self.before,
                f"variable.hoch = {ease('variable.t / 5.0')} * (0.4 + 0.6 * math.clamp(({life} - variable.t) / 8.0, 0.0, 1.0)) * math.clamp(({life} - variable.t) / 2.5, 0.0, 1.0);"]},
            "render_controllers": [{f"controller.render.kaw.{name}.{form}": condition} for form, condition in when.items()]}}})


# ------------------------------------------------------------------------------------------------------------------ Geschosse
def plane(half, uv, z=0.0, middle=(0, 0)) -> dict:
    """Ein Viereck, das zur Kamera schaut."""
    x, y = middle
    return {"origin": rig.vec(x - half, y - half, z), "size": rig.vec(half * 2, half * 2, 0), "uv": {side: {"uv": uv[:2], "uv_size": uv[2:]} for side in ("north", "south")}}


def halo(color, strength) -> np.ndarray:
    """Weicher Schein (32 × 32): in der Mitte heller als seine Farbe."""
    y, x = (np.mgrid[0:32, 0:32] + 0.5) / 16 - 1
    r = np.hypot(x, y)
    a = np.clip(1 - r, 0, 1) ** 1.7
    rgb = np.array([(color >> s & 255) / 255 for s in (16, 8, 0)])
    return np.dstack([rgb + (1 - rgb) * np.clip(a * 1.5 - 0.7, 0, 1)[..., None], a * strength])


def model_at(ctx, java, lift, least=0.0) -> tuple:
    """Ein Geschoss aus Java um die Mitte seiner Bahn (Knochen „bahn“); die Spitze zeigt nach −z, wie der Pfeil von Minecraft fliegt."""
    parts, size = pieces(ctx, java, least)
    parent = {p["name"]: p.get("parent") for p in javageo.parts(ctx, f"{java}Geometry")}
    spots, bones = {"root": np.array([0, lift, 0.0])}, [bone("bahn", pivot=(0, lift, 0))]
    for part, (at, turn, cubes) in parts.items():
        if part == "root":
            continue
        spots[part] = spots[parent[part]] + [at[0], -at[1], at[2]]
        bones.append(bone(part, "bahn" if parent[part] == "root" else parent[part], spots[part], turn if any(turn) else None, shifted(cubes, spots[part])))
    return bones, size


def projectiles(ctx) -> None:
    name, lift = "spell_projectile", 4.8
    shapes, textures, materials, renders = [], {}, {}, {}
    moves = {"flug": {"bahn": AIM, "kamera": FACE}}

    def look(part, number, bones, size, picture, material) -> None:
        shapes.append(geometry(f"{name}.{part}", bones, size, 6, 5))
        textures[part] = save(ctx, f"entity/{name}_{part}", picture)
        materials[part], renders[part] = material, number

    phoenix, size = model_at(ctx, "Phoenix", lift)
    base = SPELL.format("phoenix")
    look("phoenix", 0, phoenix, size, bright(load(ctx, base), load(ctx, base + "_glow")), CUTOUT)
    # Phönix: Schwingen schlagen kräftig (die Spitzen schwingen nach), der Schweif wogt, der Kopf nickt (SpellProjectileModels.Phoenix)
    beat = lambda turn, lag=0: f"math.sin(query.life_time * 974 - {lag}) * {turn}"
    moves["phoenix"] = {
        "body": {"position": [0, "math.cos(query.life_time * 974) * -0.8", 0], "scale": 0.8}, "head": {"rotation": [beat(4.6, -69), 0, 0]},
        "left_wing": {"rotation": [0, 0, beat(43)]}, "right_wing": {"rotation": [0, 0, beat(-43)]}, "left_wing_tip": {"rotation": [0, 0, beat(31.5, 40)]}, "right_wing_tip": {"rotation": [0, 0, beat(-31.5, 40)]},
        "tail": {"rotation": ["math.sin(query.life_time * 516) * 10.3", "math.sin(query.life_time * 344) * 6.9", 0]}}
    lance, size = model_at(ctx, "IceLance", lift)
    base = SPELL.format("ice_lance")
    look("lanze", 1, lance, size, bright(load(ctx, base), load(ctx, base + "_glow")), GLASSY)
    moves["lanze"] = {"lance": {"rotation": [0, 0, "query.life_time * 240"], "scale": 1.3}}

    # Der Schein um Phönix und Lanze, dann der Feuerblitz: Glutball mit Flammenkranz, dahinter eine Fahne aus Glut
    light = lambda half: [bone("kamera", pivot=(0, lift, 0)), bone("schein", "kamera", (0, lift, 0), None, [plane(half, [0, 0, 32, 32], 0.5, (0, lift))])]
    look("glanz_phoenix", 0, light(27), (32, 32), halo(0xFF6A1A, 0.5), GLASSY)
    look("glanz_lanze", 1, light(10.4), (32, 32), halo(0x9FE8FF, 0.45), GLASSY)
    sheet = np.zeros((64, 64, 4), np.float32)
    sheet[:32, :32], sheet[:32, 32:] = halo(0xFF8A2A, 0.85), halo(0xFFB040, 0.95)
    ball = load(ctx, "entity/boss/projectile_fireball")
    sheet[32:48, :16] = ball
    # die Fahne: vorn (oben im Bild) heiß und breit, hinten rot und spitz
    y, x = np.mgrid[0:32, 0:32] / 31.0
    width = (1 - y) ** 0.7 * 0.95 + 0.02
    a = np.clip(1 - np.abs(x * 2 - 1) / width, 0, 1) ** 1.2 * (1 - y) ** 0.8
    hot = np.clip(a * 1.6 - 0.35, 0, 1)[..., None]
    sheet[32:, 32:] = np.dstack([np.array([1.0, 0.36, 0.08]) * (1 - hot) + np.array([1.0, 0.86, 0.5]) * hot, a * 0.9])
    tail = [{"origin": rig.vec(-5.5, lift, -1), "size": [11, 0, 23], "uv": {"up": {"uv": [32, 64], "uv_size": [32, -32]}, "down": {"uv": [32, 32], "uv_size": [32, 32]}}}]
    blades = [bone(f"fahne{i}", "bahn", (0, lift, 0), (0, 0, i * 60), tail) for i in range(3)]
    crown = [bone(f"zunge{i}", "kranz", (0, lift, 0), (0, 0, i * 60), [plane(2.6, [32, 0, 32, 32], -0.2, (0, lift + 4.8))]) for i in range(6)]
    look("feuer", 2, [bone("bahn", pivot=(0, lift, 0)), *blades, bone("kamera", pivot=(0, lift, 0)), bone("schein", "kamera", (0, lift, 0), None, [plane(10, [0, 0, 32, 32], 0.4, (0, lift))]),
                      bone("kranz", "kamera", (0, lift, 0)), *crown, bone("kern", "kamera", (0, lift, 0), None, [plane(5, [0, 32, 16, 16], -0.6, (0, lift))])], (64, 64), sheet, GLASSY)
    moves["feuer"] = {"schein": {"scale": "1.0 + 0.1 * math.sin(query.life_time * 1260)"}, "kranz": {"rotation": [0, 0, "query.life_time * 280"]}, "kern": {"rotation": [0, 0, "query.life_time * -400"]},
                      "fahne0": {"scale": [1, 1, "math.min(1.0, query.life_time * 8.0) * (0.92 + 0.08 * math.sin(query.life_time * 1900))"]},
                      **{f"fahne{i}": {"scale": [1, 1, "math.min(1.0, query.life_time * 8.0)"]} for i in (1, 2)}}
    for file in [*(ctx.rp / f"textures/kaw/entity/{name}").glob("*.png"), *(ctx.rp / "textures/kaw/entity").glob(f"{name}_s?.png")]:
        ctx._make_room(file)                                                 # die Bilder der Aufzeichnung: Daran hängt nichts mehr
        file.unlink(missing_ok=True)
    when = lambda number: f"{P('look')} == {number}"
    file = ctx.bp / f"entities/{name}.json"
    body = json.loads(file.read_text(encoding="utf-8"))
    body["minecraft:entity"]["description"]["properties"] = {f"{MOD}:look": {"type": "int", "range": [0, 2], "default": 0, "client_sync": True}}
    ctx.rewrite("bp", f"entities/{name}.json", body)
    ctx.rewrite("rp", f"models/entity/{name}.geo.json", {"format_version": "1.12.0", "minecraft:geometry": shapes})
    ctx.rewrite("rp", f"animations/{name}.animation.json", {"format_version": "1.8.0", "animations": {f"animation.kaw.{name}.{move}": {"loop": True, "bones": bones} for move, bones in moves.items()}})
    ctx.rewrite("rp", f"render_controllers/{name}.render_controllers.json", {"format_version": "1.8.0", "render_controllers": {
        f"controller.render.kaw.{name}.{part}": {"geometry": f"Geometry.{part}", "materials": [{"*": f"Material.{part}"}], "textures": [f"Texture.{part}"], "ignore_lighting": True} for part in renders}})
    ctx.rewrite("rp", f"entity/{name}.entity.json", {"format_version": "1.10.0", "minecraft:client_entity": {"description": {
        "identifier": f"{MOD}:{name}", "min_engine_version": "1.26.0", "materials": materials, "textures": textures, "geometry": {part: f"geometry.kaw.{name}.{part}" for part in renders},
        "animations": {move: f"animation.kaw.{name}.{move}" for move in moves},
        "scripts": {"pre_animation": [SHAKE], "animate": ["flug", {"phoenix": when(0)}, {"lanze": when(1)}, {"feuer": when(2)}]},
        "render_controllers": [{f"controller.render.kaw.{name}.{part}": when(number)} for part, number in renders.items()]}}})


# ------------------------------------------------------------------------------------------------------------------ Teilchen
V = "variable."
AGE, LIFE = f"{V}particle_age", f"{V}particle_lifetime"
FRAMES, BOLTS = 8, 4


def smooth(x, a, b):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def white(alpha) -> np.ndarray:
    return np.dstack([np.ones((*alpha.shape, 3)), np.clip(alpha, 0, 1)])


def beam_sheet() -> np.ndarray:
    """Acht Augenblicke eines Strahls (32 × 128): oben der weite Schein mit zwei Strängen, die sich umeinander winden, darunter der Kern. Beide Enden laufen spitz
    und weich aus (vorn am Stab wäre er sonst breit abgeschnitten); welches Ende vorn ist, sagt das Spiel nicht, darum sind sie gleich."""
    y, x = np.mgrid[0:128, 0:32]
    x, h = (x + 0.5) / 16 - 1, (y + 0.5) / 128
    ends = np.minimum(h, 1 - h)
    slim, there = 0.3 + 0.7 * smooth(ends, 0, 0.22), smooth(ends, 0, 0.045)
    sheet = np.zeros((256, FRAMES * 32))
    for k in range(FRAMES):
        y_ = (h + k / FRAMES) * 2 * np.pi
        flow = 0.5 + 0.24 * np.sin(y_ * 2) + 0.14 * np.sin(y_ * 5 + 1.7) + 0.12 * np.sin(y_ * 8 + 4 + 2 * np.sin(y_))
        turn, wide = 0.34 * np.sin(h * 4 * np.pi + k / FRAMES * 2 * np.pi), x / slim
        strands = np.clip(1 - np.abs(wide - turn) / 0.15, 0, 1) + np.clip(1 - np.abs(wide + turn) / 0.15, 0, 1)
        sheet[:128, k * 32:k * 32 + 32] = (np.clip(1 - np.abs(wide), 0, 1) ** 1.9 * (0.5 + 0.35 * flow) + strands * 0.42) * there
        sheet[128:, k * 32:k * 32 + 32] = np.clip(1 - np.abs(wide) / (0.42 + 0.2 * flow), 0, 1) ** 0.75 * (0.82 + 0.25 * flow) * there
    return white(sheet)


def bolt_sheet() -> np.ndarray:
    """Vier Blitze zu je acht Augenblicken (32 × 128): zackig von der Mitte oben zur Mitte unten, mit Seitenästen. Links der Schein, rechts der Kern."""
    rng, big = np.random.default_rng(29), 4
    glow, core = np.zeros((BOLTS * 128, FRAMES * 32)), np.zeros((BOLTS * 128, FRAMES * 32))
    yy, xx = np.mgrid[0:128 * big, 0:32 * big] / big

    def near(points):
        """Abstand jedes Bildpunkts vom Streckenzug."""
        found = np.full(xx.shape, 99.0)
        for (ax, ay), (bx, by) in zip(points, points[1:]):
            dx, dy = bx - ax, by - ay
            t = np.clip(((xx - ax) * dx + (yy - ay) * dy) / (dx * dx + dy * dy + 1e-6), 0, 1)
            found = np.minimum(found, np.hypot(xx - ax - t * dx, yy - ay - t * dy))
        return found

    small = lambda a: a.reshape(128, big, 32, big).mean((1, 3))
    for row in range(BOLTS):
        for frame in range(FRAMES):
            steps = rng.integers(9, 13)
            spots = np.linspace(0, 128, steps + 1) + np.concatenate([[0], rng.uniform(-3, 3, steps - 1), [0]])
            away = np.concatenate([[0], rng.uniform(-9.5, 9.5, steps - 1) * np.sin(np.pi * np.arange(1, steps) / steps) ** 0.35, [0]])
            way = [(16 + a, s) for a, s in zip(away, spots)]
            main, side = near(way), np.full(xx.shape, 99.0)
            for start in rng.choice(np.arange(1, steps - 2), 2, replace=False):
                px, py = way[start]
                branch, lean = [(px, py)], rng.choice([-1, 1]) * rng.uniform(2.5, 5)
                for _ in range(3):
                    px, py = np.clip(px + lean + rng.uniform(-2, 2), 1.5, 30.5), py + rng.uniform(5, 9)
                    branch.append((px, py))
                side = np.minimum(side, near(branch))
            top, left = row * 128, frame * 32
            glow[top:top + 128, left:left + 32] = small(np.clip(1 - main / 5.5, 0, 1) ** 2 * 0.75 + np.clip(1 - side / 3, 0, 1) ** 2 * 0.45)
            core[top:top + 128, left:left + 32] = small(np.clip(1.6 - main, 0, 1) + np.clip(1.0 - side, 0, 1) * 0.6)
    return np.concatenate([white(glow), white(core)], 1)


def pillar_sheet(ctx) -> np.ndarray:
    """Acht Augenblicke einer Säule (64 × 128) aus Flammenzungen, die nach oben ziehen: oben der Mantel, darunter der hellere Kern. Unten kräftig, oben zerfasert."""
    tongues = load(ctx, "entity/spell/pillar")[..., :3].max(-1)
    y, x = np.mgrid[0:128, 0:64]
    x, h = (x + 0.5) / 32 - 1, 1 - (y + 0.5) / 128
    sheet = np.zeros((256, FRAMES * 64))
    for k in range(FRAMES):
        for row, (narrow, speed, seed) in enumerate(((1.0, 1, 0), (0.6, 2, 23))):
            # um den Mantel gelegt: zum Rand hin liegen die Zungen enger
            round_ = np.arcsin(np.clip(x / narrow, -1, 1)) / np.pi
            u, v = ((round_ * 64 + 32 + seed) % 64).astype(int), ((y + k * 8 * speed) % 64).astype(int)
            flame = tongues[v, u]
            body = np.where(np.abs(x) < narrow, 0.35 + 0.65 * flame, 0) * smooth(narrow - np.abs(x), 0, 0.22)
            top = np.clip((1 - h) * 3.2 - (1 - flame) * 0.9, 0, 1)
            sheet[row * 128:row * 128 + 128, k * 64:k * 64 + 64] = body * top * smooth(h, -0.02, 0.05)
    return white(sheet)


#: So weit reicht das Bild des Zeichenkranzes, in Halbmessern des Zauberkreises (dieselbe Zahl in magic/fx.js)
WREATH = 1.4


def wreath_sheet(ctx) -> np.ndarray:
    """Die zehn Zeichen, die um den Zauberkreis laufen (SpellFxRenderer.castCircle): bei 1,18 Halbmessern, je 0,3 groß. Der Blitz fehlt: Allein und eckig läse er sich
    als Rune."""
    signs, half = Image.open(ctx.source(f"assets/{MOD}/textures/block/magic_table_glyphs.png")).convert("RGBA"), 128
    ring, unit = Image.new("RGBA", (2 * half, 2 * half)), half / WREATH
    for i, kind in enumerate((0, 4, 6, 1, 5, 7, 2, 4, 1, 6)):                     # Stern, Blatt, Wellen, Flamme, Berg, Sonne, Reif …
        side, a = round(0.3 * unit * 2), math.radians(36 * i)
        sign = signs.crop((16 * kind, 0, 16 * kind + 16, 16)).resize((side // 2 * 2, side // 2 * 2), Image.NEAREST).rotate(-36 * i, Image.BICUBIC, expand=True)
        sign = sign.resize((sign.width // 2, sign.height // 2), Image.LANCZOS)
        ring.alpha_composite(sign, (round(half + math.sin(a) * 1.18 * unit - sign.width / 2), round(half - math.cos(a) * 1.18 * unit - sign.height / 2)))
    return white(np.asarray(ring, np.float32)[..., 3] / 255 * np.asarray(ring, np.float32)[..., :3].max(-1) / 255)


def tint(alpha) -> dict:
    return {"color": [f"{V}color.r", f"{V}color.g", f"{V}color.b", alpha]}


def board(size, mode, sheet, uv, uv_size, **more) -> dict:
    return {"size": size, "facing_camera_mode": mode, "uv": {"texture_width": sheet[0], "texture_height": sheet[1], "uv": uv, "uv_size": uv_size}, **more}


ALONG = {"direction": {"mode": "custom", "custom_direction": [f"{V}dir.x", f"{V}dir.y", f"{V}dir.z"]}}
HALFWAY = {"offset": [f"{V}dir.{a} * 0.5" for a in "xyz"]}
#: wie SpellFxRenderer: rasch da, in der zweiten Hälfte verlöschend
SHINE = f"{V}alpha * math.clamp({AGE} * 14, 0, 1) * math.clamp(({LIFE} - {AGE}) / ({LIFE} * 0.55), 0, 1)"
FLICKER = f"{V}alpha * math.clamp({AGE} * 20, 0, 1) * math.clamp(({LIFE} - {AGE}) * 6.7, 0, 1)"
GROWN = f"(1 - math.pow(1 - math.clamp({AGE} * 5, 0, 1), 2))"
FADED = f"math.clamp(({LIFE} - {AGE}) * 2.9, 0, 1)"
def layered(row) -> dict:
    """Strahl, Blitz und Säule haben zwei Schichten: unten der Schein in der Farbe des Zaubers – deckend, damit man sie auch vor hellem Himmel sieht –, darüber der
    Kern, der überstrahlt. `row`: die untere oder obere Hälfte (beim Blitz: die linke oder rechte) des Bilds."""
    return {
        # Strahl von hier bis hier + dir (len: seine Länge)
        "beam": {"minecraft:emitter_shape_point": HALFWAY, "minecraft:particle_motion_dynamic": {}, "minecraft:particle_appearance_tinting": tint(SHINE),
            "minecraft:particle_appearance_billboard": board([f"{V}width * 0.5", f"{V}len * 0.5"], "lookat_direction", (256, 256), [f"math.mod(math.floor({AGE} * 18), 8) * 32", row * 128], [32, 128], **ALONG)},
        # ein Stück Blitz, alle zwei Ticks in neuer Gestalt; tile: welcher der vier Blitze
        "arc": {"minecraft:emitter_shape_point": HALFWAY, "minecraft:particle_motion_dynamic": {}, "minecraft:particle_appearance_tinting": tint(FLICKER),
            "minecraft:particle_appearance_billboard": board([f"{V}width * 0.5", f"{V}len * 0.5"], "lookat_direction", (512, 512), [f"{row * 256} + math.mod(math.floor({AGE} * 10), 8) * 32", f"{V}tile * 128"], [32, 128], **ALONG)},
        # Säule aus aufsteigenden Flammenzungen
        "pillar": {"minecraft:emitter_shape_point": {}, "minecraft:particle_motion_parametric": {"relative_position": [0, f"{V}height * 0.5 * {GROWN} * (0.7 + 0.3 * {FADED})", 0]},
            "minecraft:particle_appearance_tinting": tint(f"{V}alpha * {FADED}"),
            "minecraft:particle_appearance_billboard": board([f"{V}width * 0.5 * (0.9 + 0.1 * math.sin({AGE} * 1030)) * (0.6 + 0.4 * {FADED})", f"{V}height * 0.5 * {GROWN} * (0.7 + 0.3 * {FADED})"], "rotate_y", (512, 256),
                                                             [f"math.mod(math.floor({AGE} * 16), 8) * 64", row * 128], [64, 128])},
    }


#: Wasserblase: schwillt an, zittert, platzt
BUBBLE = {"minecraft:emitter_shape_point": {}, "minecraft:particle_initial_speed": [f"{V}dir.x", f"{V}dir.y", f"{V}dir.z"], "minecraft:particle_motion_dynamic": {}, "minecraft:particle_appearance_tinting": tint(f"{V}alpha * math.clamp(({LIFE} - {AGE}) * 6.7, 0, 1)"),
          "minecraft:particle_appearance_billboard": board([f"{V}size * 0.5 * (1 - math.pow(1 - math.clamp({AGE} * 6.7, 0, 1), 2)) * (1 + {s} * math.sin({AGE} * {w}) + 0.2 * math.clamp(1 - ({LIFE} - {AGE}) * 6.7, 0, 1))"
                                                            for s, w in ((0.04, 573), (0.05, 424))], "lookat_xyz", (64, 64), [0, 0], [64, 64])}
#: Der Zeichenkranz: ein liegendes Bild wie boss_flat (tools/kaw/bossart.py), mit denselben Werten
WREATHED = {"minecraft:emitter_shape_point": {}, "minecraft:particle_initial_spin": {"rotation": f"{V}a0", "rotation_rate": f"{V}spin"}, "minecraft:particle_motion_dynamic": {},
            "minecraft:particle_appearance_tinting": tint(f"{V}alpha * math.clamp({AGE} * 10, 0, 1) * math.clamp(({LIFE} - {AGE}) / {V}sink, 0, 1)"),
            "minecraft:particle_appearance_billboard": board([f"math.lerp({V}r0, {V}r1, {AGE} / {LIFE})"] * 2, "emitter_transform_xz", (256, 256), [0, 0], [256, 256])}
#: Name -> Stoff, Bild, Bestandteile
PARTICLES = {**{name + end: (material, name, parts) for row, (end, material) in enumerate((("", "particles_blend"), ("_core", "particles_add"))) for name, parts in layered(row).items()},
             "bubble": ("particles_blend", "bubble", BUBBLE), "flat": ("particles_blend", "wreath", WREATHED), "flat_glow": ("particles_add", "wreath", WREATHED)}


def particles(ctx) -> None:
    for name, sheet in (("beam", beam_sheet()), ("arc", bolt_sheet()), ("pillar", pillar_sheet(ctx)), ("bubble", load(ctx, "entity/spell/bubble")), ("wreath", wreath_sheet(ctx))):
        save(ctx, f"particle/spell_{name}", sheet)
    for name, (material, picture, components) in PARTICLES.items():
        ctx.write("rp", f"particles/spell_{name}.particle.json", {"format_version": "1.10.0", "particle_effect": {
            "description": {"identifier": f"{MOD}:spell_{name}", "basic_render_parameters": {"material": material, "texture": f"textures/kaw/particle/spell_{picture}"}},
            "components": {"minecraft:emitter_rate_instant": {"num_particles": 1}, "minecraft:emitter_lifetime_once": {"active_time": 0.05},
                           "minecraft:particle_lifetime_expression": {"max_lifetime": f"{V}life"}, **components}}})


# ------------------------------------------------------------------------------------------------------------------ der Magietisch
#: Zauber in der Reihenfolge der Scripts (magic/spells.js) mit ihrer Farbe; Ränge des Stabs; so lange dauert das Einschreiben (Sekunden)
CHARMS = {"aether_bolt": 0xC79BFF, "fire": 0xFF6A1A, "ice": 0x9FE8FF, "lightning": 0xFFE94A, "nature": 0x7FE05A, "earth": 0xC8A070, "water": 0x4FD0F0}
RANKS, RITUAL = ["", "_adept", "_mage", "_magister", "_archmage", "_aetherlord"], 2.3


def props(name: str, properties: dict) -> dict:
    """Ein Wesen, das nur zu sehen ist: nichts trifft es, nichts stößt es an, gespeichert wird es nie."""
    return {"format_version": "1.26.50", "minecraft:entity": {
        "description": {"identifier": f"{MOD}:{name}", "is_spawnable": False, "is_summonable": True, "properties": properties},
        "components": {
            "minecraft:type_family": {"family": ["kaw", "inanimate", "kaw_prop", name]}, "minecraft:collision_box": {"width": 0.1, "height": 0.1},
            "minecraft:physics": {"has_gravity": False, "has_collision": False}, "minecraft:damage_sensor": {"triggers": [{"cause": "all", "deals_damage": "no"}]}, "minecraft:fire_immune": {},
            "minecraft:custom_hit_test": {"hitboxes": [{"pivot": [0, -80, 0], "width": 0.01, "height": 0.01}]},
            "minecraft:transient": {}}}}


def table(ctx) -> None:
    name, whole = "table_fx", lambda most: {"type": "int", "range": [0, most], "default": 0, "client_sync": True}
    staffs = [ctx.rp / f"models/entity/item/aetherit_staff{rank}.geo.json" for rank in RANKS]
    if not all(file.is_file() for file in staffs):
        ctx.warn("table_fx: Die Modelle des Stabs fehlen (Schritt magic)")
        return
    ctx.write("bp", f"entities/{name}.json", props(name, {
        f"{MOD}:lit": whole(127), f"{MOD}:near": {"type": "bool", "default": False, "client_sync": True}, f"{MOD}:staff": whole(len(RANKS) * len(CHARMS)), f"{MOD}:ritual": whole(len(CHARMS))}))

    # Ein Blatt: oben die Zauber, wie sie sind, darunter blass und violett (was er noch nicht kann), zuunterst ihr Schein
    sheet = np.zeros((96, 256, 4), np.float32)
    for i, (charm, color) in enumerate(CHARMS.items()):
        icon, x = load(ctx, f"gui/sprites/spell/{charm}"), 1 + 26 * i
        sheet[1:25, x:x + 24] = icon
        grey = icon[..., :3].max(-1, keepdims=True) * 0.55 + 0.12
        sheet[27:51, x:x + 24] = np.dstack([grey * np.array([0.72, 0.6, 0.98]), icon[..., 3] * 0.5])
        sheet[55:87, 34 * i:34 * i + 32] = halo(color, 0.62)
    picture = save(ctx, f"entity/{name}", sheet)

    # Die Zeichen schauen immer zur Kamera; sie kreisen, wippen und ziehen sich beim Einschreiben zum Stab zusammen
    bones, moves = [bone("root")], {}
    for i in range(len(CHARMS)):
        x, angle, lit = 1 + 26 * i, f"(variable.lauf + {rig.rnd(i * 360 / len(CHARMS), 2)})", f"variable.kann{i}"
        bones += [bone(f"zeichen{i}", "root"), bone(f"hell{i}", f"zeichen{i}", (0, 0, 0), None, [plane(3.9, [34 * i, 55, 32, 32], 0.3), plane(2.4, [x, 1, 24, 24], 0)]),
                  bone(f"matt{i}", f"zeichen{i}", (0, 0, 0), None, [plane(2.1, [x, 27, 24, 24], 0)])]
        moves[f"zeichen{i}"] = {**FACE, "scale": "0.88 + 0.14 * variable.wach + 0.24 * variable.schwall",
                                "position": [f"math.cos({angle}) * variable.kreis", f"17.9 + math.sin(query.life_time * 80.2 + {rig.rnd(i * 108.9, 1)}) * 0.56 + 4.0 * variable.schwall", f"math.sin({angle}) * variable.kreis"]}
        moves[f"hell{i}"], moves[f"matt{i}"] = {"scale": f"{lit} * (0.94 + 0.06 * math.sin(query.life_time * 170 + {i * 51}))"}, {"scale": f"1.0 - {lit}"}
    shapes = [geometry(f"{name}.zeichen", bones, (256, 96), 4, 4)]
    middle = 22.7
    for rank, file in enumerate(staffs):
        made = json.loads(file.read_text(encoding="utf-8"))["minecraft:geometry"][0]
        size = [made["description"][f"texture_{side}"] for side in ("width", "height")]
        # Im Gegenstand liegt der Stab schräg im Bild; hier steht er aufrecht, der Kristall oben
        shapes.append(geometry(f"{name}.stab{rank}", [bone("root"), bone("stab", "root", (0, middle, 0)), bone("lage", "stab", (0, middle, 0), (0, 0, TILT), shifted(made["bones"][0]["cubes"], (0, middle - 8, 0)))], size, 4, 5))
    moves["stab"] = {"rotation": [0, "variable.wirbel", 0], "scale": "0.56 * variable.da", "position": [0, "math.sin(query.life_time * 91.7) * 0.8 + 4.8 * variable.schwall - 9.0 * (1.0 - variable.da)", 0]}
    ctx.write("rp", f"models/entity/{name}.geo.json", {"format_version": "1.12.0", "minecraft:geometry": shapes})
    ctx.write("rp", f"animations/{name}.animation.json", {"format_version": "1.8.0", "animations": {f"animation.kaw.{name}": {"loop": True, "bones": moves}}})
    looks = [f"stab{rank}_{charm}" for rank in range(len(RANKS)) for charm in CHARMS]
    ctx.write("rp", f"render_controllers/{name}.render_controllers.json", {"format_version": "1.8.0", "render_controllers": {
        f"controller.render.kaw.{name}.zeichen": {"geometry": "Geometry.zeichen", "materials": [{"*": "Material.zeichen"}], "textures": ["Texture.zeichen"], "ignore_lighting": True},
        f"controller.render.kaw.{name}.stab": {
            "arrays": {"geometries": {"Array.staebe": [f"Geometry.stab{rank}" for rank in range(len(RANKS))]}, "textures": {"Array.bilder": [f"Texture.{look}" for look in looks]}},
            "geometry": f"Array.staebe[math.floor(variable.welcher / {len(CHARMS)})]", "materials": [{"*": "Material.stab"}], "textures": ["Array.bilder[variable.welcher]"], "ignore_lighting": True}}})
    glide = lambda now, to, speed: f"{now} = {now} + ({to} - {now}) * math.min(1.0, variable.takt * {speed});"
    ctx.write("rp", f"entity/{name}.entity.json", {"format_version": "1.10.0", "minecraft:client_entity": {"description": {
        "identifier": f"{MOD}:{name}", "min_engine_version": "1.26.0", "materials": {"zeichen": GLASSY, "stab": GLOWING},
        "textures": {"zeichen": picture, **{look: f"textures/kaw/item3d/aetherit_staff{rank}" + ("" if charm == "aether_bolt" else f"_{charm}") for look, (rank, charm) in zip(looks, ((r, c) for r in RANKS for c in CHARMS))}},
        "geometry": {"zeichen": f"geometry.kaw.{name}.zeichen", **{f"stab{rank}": f"geometry.kaw.{name}.stab{rank}" for rank in range(len(RANKS))}}, "animations": {"schweben": f"animation.kaw.{name}"},
        "scripts": {"initialize": [f"variable.{v} = 0.0;" for v in ("lauf", "wach", "wirbel", "ritual", "da", "welcher")], "animate": ["schweben"], "pre_animation": [
            "variable.takt = math.min(query.delta_time, 0.1);", glide("variable.wach", P("near"), 1.6), glide("variable.da", f"({P('staff')} > 0 ? 1.0 : 0.0)", 7.0),
            f"variable.welcher = {P('staff')} > 0 ? {P('staff')} - 1 : variable.welcher;",
            f"variable.ritual = {P('ritual')} > 0 ? math.min(variable.ritual + variable.takt / {RITUAL}, 1.0) : 0.0;", "variable.schwall = math.sin(variable.ritual * 180.0);",
            # wie in Java: schneller, wenn jemand davorsteht, und beim Einschreiben erst wild, dann immer ruhiger
            f"variable.lauf = math.mod(variable.lauf + variable.takt * (13.75 + 34.4 * variable.wach + ({P('ritual')} > 0 ? 183.0 * (1.0 - variable.ritual) : 0.0)), 360.0);",
            "variable.wirbel = math.mod(variable.wirbel + variable.takt * (32.0 + 360.0 * variable.schwall), 360.0);", "variable.kreis = 10.6 * (1.0 - 0.55 * variable.schwall);",
            *(f"variable.kann{i} = math.mod(math.floor({P('lit')} / {2 ** i}), 2.0);" for i in range(len(CHARMS)))]},
        "render_controllers": [f"controller.render.kaw.{name}.zeichen", {f"controller.render.kaw.{name}.stab": "variable.da > 0.02"}]}}})


def run(ctx) -> None:
    forms = Forms(ctx)
    for make in (forms.stone, forms.frost, forms.prison, forms.roots, forms.wave, forms.single, forms.few, forms.hoop, forms.silk, forms.wheel, forms.bars, forms.crack, forms.hole, forms.rays, forms.sickle):
        make()
    forms.write()
    if (ctx.bp / "entities/spell_projectile.json").is_file():
        projectiles(ctx)
    particles(ctx)
    table(ctx)
    ctx.report(f"{len(forms.moves)} Gestalten der Zauber, 3 Geschosse, {len(PARTICLES)} Teilchen")
