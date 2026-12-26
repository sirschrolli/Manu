"""Was jeder Block kann: Abbauen, Beute, Klang, Halt, Wasser, Feuer, eigene Bausteine, Name, Gegenstand, Platz im Kreativ-Inventar."""
from __future__ import annotations

import json
import re

from . import blockbehaviour
from .blockstates import CARDINAL, FACE, HALF, PART, TINTED
from .common import MOD, ROOT
from .worlds import WORLDS

try:
    from .loot import block_tables      # welche Beutetabelle in welchem Zustand gilt
except ImportError:
    block_tables = None

# ==================================================================================================================== Klang
#: Klangart in Java (block.<art>.break) -> Klangart in Bedrock
SOUNDS = {
    "wool": "cloth", "polished_deepslate": "deepslate", "deepslate_tiles": "deepslate_bricks", "wet_grass": "grass", "crop": "grass", "rooted_dirt": "dirt_with_roots",
    "moss": "moss_block", "netherite_block": "netherite", "gilded_blackstone": "stone", "cobweb": "web", "coral_block": "coral", "cherry_sapling": "grass",
    "nether_ore": "nether_gold_ore", "frogspawn": "frog_spawn", "wart_block": "fungus", "mud": "mud", "azalea": "azalea",
}
# ==================================================================================================================== Farben
DYES = {"white": 0xF9FFFE, "orange": 0xF9801D, "magenta": 0xC74EBD, "light_blue": 0x3AB3DA, "yellow": 0xFED83D, "lime": 0x80C71F, "pink": 0xF38BAA,
        "gray": 0x474F52, "light_gray": 0x9D9D97, "cyan": 0x169C9C, "purple": 0x8932B8, "blue": 0x3C44AA, "brown": 0x835432, "green": 0x5E7C16,
        "red": 0xB02E26, "black": 0x1D1D21}
#: Färbung, die Java erst im Spiel darüberlegt (außerhalb der Schattenwelt und des Feenreichs immer dieselbe)
TINTS = {"shadow_grass": 0x5A3E8E, "shadow_sprouts": 0x5A3E8E, "shadow_leaves": 0x6C3EA8, "fae_grass": 0x8FE6B4, "fae_sprouts": 0x8FE6B4}
#: Was im Braukessel steht
BREWS = {"water": 0x3F76E4, "ale": 0xD9A23A, "wheat_beer": 0xEFD27A, "dark_beer": 0x5A3218, "mead": 0xF0B640, "wine": 0x8E1530, "cider": 0xE0A040,
         "berry_wine": 0xC0204A, "cane_wine": 0xC8D07A, "spoiled": 0x5E5A2C}

# ==================================================================================================================== Boden
_TAGS = lambda *names: {"tags": "q.any_tag(" + ", ".join(f"'{n}'" for n in names) + ")"}  # noqa: E731
_OWN = lambda *names: [f"{MOD}:{n}" for n in names]  # noqa: E731
_MC = lambda *names: [f"minecraft:{n}" for n in names]  # noqa: E731
EARTH = [_TAGS("dirt", "grass")]
SHADOW_EARTH = EARTH + _OWN("shadow_sand", "ash_snow_block")
END_EARTH = EARTH + _OWN("ender_moss", "chorus_moss", "ender_mycelium") + _MC("end_stone")
FIELD = _MC("farmland") + _OWN("shadow_farmland")
CHAOS_EARTH = EARTH + _MC("crimson_nylium", "warped_nylium", "end_stone") + _OWN("chaos_stone", "world_seam", "void_moss")
STONES = _MC("stone", "granite", "diorite", "andesite", "deepslate", "tuff") + _OWN("volcanic_rock", "rime_stone", "shale", "stormstone", "deep_shadow_stone",
                                                                                 "shadow_stone", "faestone")
#: Klasse in Java -> worauf die Pflanze steht
SOILS = {
    "FlowerBlock": EARTH, "FaeTallFlowerBlock": EARTH, "ShadowPlantBlock": SHADOW_EARTH, "ShadowTallPlantBlock": SHADOW_EARTH,
    "BrambleBlock": EARTH + STONES, "EndPlantBlock": END_EARTH, "EndSaplingBlock": END_EARTH, "SaplingBlock": EARTH, "SoulBerryBushBlock": EARTH,
    "SeaSaplingBlock": EARTH + [_TAGS("sand", "gravel")] + _MC("clay") + _OWN("abyssal_sand"), "CropBlock": FIELD,
    "SeaGrapeBlock": EARTH + [_TAGS("sand", "gravel")] + _MC("clay") + _OWN("abyssal_sand"), "ReedsBlock": EARTH + [_TAGS("sand", "gravel")] + _MC("clay")
    + _OWN("abyssal_sand", "drift_sand"),
}
#: Einzelne Pflanzen mit eigenem Boden
SOIL_OF = {
    "void_bloom": SHADOW_EARTH + _OWN("void_moss", "stardust"), "rice": EARTH + _MC("clay") + FIELD, "ember_peppers": _MC("soul_soil", "soul_sand"),
    "shadow_tubers": FIELD + _OWN("shadow_grass", "shadow_soil"), "soul_reeds": EARTH + [_TAGS("sand", "gravel")] + _MC("clay") + _OWN("shadow_sand"),
    "float_berry_bush": _MC("end_stone"), "pearl_onion_bush": _MC("end_stone"), "starfruit_bush": _OWN("void_moss", "stardust"),
    "star_anise_bush": _OWN("void_moss", "stardust") + _MC("end_stone"), "chaos_bean_bush": CHAOS_EARTH, "tangleroot_bush": CHAOS_EARTH,
    "glow_pear_bush": CHAOS_EARTH, "fae_berry_bush": _OWN("fae_grass", "fae_soil"), "fae_almond_bush": _OWN("fae_grass", "fae_soil", "fae_moss"),
    "sugar_cap_patch": _OWN("fae_grass", "fae_soil", "fae_moss"), "strawberry_bush": EARTH, "mint_bush": EARTH,
    "fire_fig_bush": _MC("netherrack", "crimson_nylium", "warped_nylium"), "ash_leek_bush": _MC("soul_soil", "soul_sand", "netherrack", "basalt", "blackstone"),
    "moon_squash_vine": EARTH + _OWN("shadow_sand"), "shadow_plum_bush": EARTH + _OWN("shadow_sand"),
    "sea_asparagus_bush": [_TAGS("sand", "gravel")] + _OWN("drift_sand", "abyssal_sand"), "snare": EARTH + [_TAGS("sand", "snow")] + _MC("snow"),
    "moon_lily": _MC("water", "flowing_water"), "dragon_thorn": EARTH + STONES + [_TAGS("sand")] + _OWN("bone_sand", "rust_rock"),
    "bone_bloom": EARTH + [_TAGS("sand")] + _OWN("bone_sand", "rust_rock", "dragon_bone_block"),
}
#: Pflanzen und Tiere, die nur unter Wasser stehen
UNDER_WATER = {"SeaAnemoneBlock", "GiantKelpBlock", "GiantKelpPlantBlock", "SeaGrapeBlock", "RiceBlock"}
#: Fester Name der Form statt des ersten Blocks, der sie benutzt
OWN_SHAPES = {"oak_table", "ender_mushroom_cap", "ender_mushroom_stem"}
#: Pflanzen und Kristalle, die nicht genau in der Mitte stehen (Java: OffsetType.XZ und XYZ); die zweiten sinken auch verschieden tief ein
OFFSET_XZ = set("""void_crystal_cluster void_bloom moonbell fae_rose starlace lantern_mushroom thornbriar tube_worms purple_sea_anemone red_sea_anemone
    green_sea_anemone orange_sea_anemone ender_bell ender_shroom night_crystal_cluster ghostcap moon_fern star_blossom soul_reeds life_blossom glowcap
    bramble amber_cluster storm_crystal reeds lavender garden_rose fire_lily frost_flower moonflower grove_bell fireweed vale_iris dragon_thorn
    bone_bloom""".split())
OFFSET_XYZ = {"fae_sprouts", "ender_fern", "shadow_sprouts", "pale_grass"}

#: Darin versinkt man (blocks/touch.js): kein Körper
SINKING = {"quicksand", "quagmire"}
#: Gibt nichts: die leere Tabelle von Minecraft
NOTHING = "loot_tables/empty.json"
#: Was diese Blöcke hergeben, weiß nur ein Script (die Farben des Fensters)
BY_SCRIPT = blockbehaviour.BY_SCRIPT

TOOLS = {"pickaxe": "minecraft:is_pickaxe", "axe": "minecraft:is_axe", "shovel": "minecraft:is_shovel", "hoe": "minecraft:is_hoe"}
#: Diese Blöcke muss mindestens so gutes Werkzeug abbauen -> Merkmal und was dafür nicht reicht
TIERS = {"needs_stone_tool": ("stone", ("wooden", "golden")), "needs_iron_tool": ("iron", ("wooden", "golden", "stone", "copper")),
         "needs_diamond_tool": ("diamond", ("wooden", "golden", "stone", "copper", "iron"))}


class Spec:
    """Alles über einen Block, was nicht aus Zustand und Modell folgt."""
    own_look = None

    def __init__(self, ctx, name: str, block: dict, plan):
        self.ctx, self.name, self.data, self.plan = ctx, name, block, plan
        self.classes = {c.rsplit(".", 1)[-1].rsplit("$", 1)[-1] for c in block["class"]}
        self.render = "alpha_test_to_opaque" if "LeavesBlock" in self.classes else None
        self.glass = bool(self.classes & {"HalfTransparentBlock", "TransparentBlock"})
        self.kinds = set()
        #: Eigenschaften, die man nicht sieht (dann muss ihr Aussehen nicht noch einmal gebaut werden)
        self.unseen = {"waterlogged", "powered", "distance", "persistent", "stage"} - ({"stage"} if name in ("temple_door", "brittle_tile") else set())
        if name == "stained_window":
            self.unseen |= {"ground", "figure"}      # das machen die Knochen der Geometrie
        self.default_values = {"minecraft:transformation": {"rotation": [0, 0, 0]}, "minecraft:collision_box": True, "minecraft:selection_box": True,
                               "minecraft:light_emission": 0, "minecraft:light_dampening": 15,
                               "minecraft:redstone_conductivity": {"redstone_conductor": False, "allows_wire_to_step_down": True}}

    # ------------------------------------------------------------------------------------------------ Aussehen
    def colors(self, props: dict) -> dict:
        """Nummer der Färbung -> Farbe."""
        if self.name in TINTS:
            land, (world, key) = int(props.get("land", 0)), TINTED[self.name]
            if land:
                return {0: _rgb(int(self.ctx.data("worldgen/biome")[WORLDS[world]["lands"][land - 1]]["effects"][key].lstrip("#"), 16))}
            return {0: _rgb(TINTS[self.name])}
        if self.name == "brew_kettle":
            return {0: _rgb(BREWS[props["liquid"]])}
        return {}

    def reshape(self, props: dict, elements: list) -> list:
        return elements

    def boxes(self, props: dict, boxes: list) -> list:
        return [] if self.name in SINKING else boxes

    def outline(self, props: dict, boxes: list) -> list:
        """Der Umriss. Bei Pflanzen, die nicht genau in der Mitte stehen, hat ihn der Export dort gemessen, wo sie gerade standen: zurück in die Mitte."""
        boxes = [b for b in boxes if b != "?"]
        if self.name in OFFSET_XZ | OFFSET_XYZ and boxes:
            low, high = [min(b[k] for b in boxes) for k in range(3)], [max(b[k + 3] for b in boxes) for k in range(3)]
            move = [8 - (low[0] + high[0]) / 2, -low[1] if self.name in OFFSET_XYZ else 0, 8 - (low[2] + high[2]) / 2]
            return [[b[k] + move[k % 3] for k in range(6)] for b in boxes]
        return boxes

    def per_state(self, props: dict, state: dict) -> dict:
        out = {}
        if "SconceBlock" in self.classes:
            pass
        return out

    def loot(self, props: dict) -> str:
        """Die Beutetabelle in diesem Java-Zustand (reife Pflanzen, doppelte Stufen, untere Hälften geben etwas anderes)."""
        if self.name in BY_SCRIPT:
            return NOTHING
        if block_tables is None:      # ohne den Umwandler der Beute: wenigstens die Grundtabelle nennen
            return f"loot_tables/blocks/{self.name}.json" if self.ctx.source(f"data/{MOD}/loot_table/blocks/{self.name}.json") else NOTHING
        tables = block_tables(self.ctx).get(self.name)
        if tables is None:
            return NOTHING
        if PART in self.plan.values:
            # In Java fällt bei hohen Blöcken nur ein Teil und gibt alles her. Bedrock nimmt die übrigen Teile still weg und fragt nur den, den man
            # abbaut – darum gibt hier jeder Teil dasselbe.
            tables = sorted(((w, path) for w, path in tables), key=lambda t: not {"half", "part"} & set(t[0]))
            props = {k: v for k, v in props.items() if k not in ("half", "part")}
            tables = [({k: v for k, v in w.items() if k in props}, path) for w, path in tables]
        return next((path for wanted, path in tables if all(props.get(k) == v for k, v in wanted.items())), f"loot_tables/blocks/{self.name}.json")

    # ------------------------------------------------------------------------------------------------ Eigenschaften
    def tagged(self, tag: str) -> bool:
        return f"{MOD}:{self.name}" in java_tag(self.ctx, tag)

    def digging(self) -> dict:
        """Härte, Werkzeug, Sprengkraft. Java: mit dem richtigen Werkzeug h·1,5 s durch dessen Tempo, sonst h·5 s; Bedrock rechnet immer mit h·1,5 –
        darum zählt die Hand hier als härter, und das richtige Werkzeug bekommt seine eigene Zahl."""
        d, out, tags = self.data, {}, []
        hardness = d["hardness"]
        tools = [t for t in TOOLS if self.tagged(f"minecraft:mineable/{t}")]
        tags += [f"minecraft:is_{t}_item_destructible" for t in tools]
        if self.tagged("minecraft:sword_efficient"):
            tags.append("minecraft:is_sword_item_destructible")
        if self.classes & {"LeavesBlock", "WebBlock"} or self.tagged("minecraft:wool"):
            tags.append("minecraft:is_shears_item_destructible")
        tier = next((TIERS[t] for t in TIERS if self.tagged("minecraft:" + t)), None)
        if tier:
            tags.append(f"minecraft:{tier[0]}_tier_destructible")
        if hardness < 0:
            out["minecraft:destructible_by_mining"] = False
        elif d["needs_tool"] and hardness > 0:
            speeds = []                                     # (der Altar der Schöpfung verlangt ein Werkzeug, das es nicht gibt: Für ihn ist jedes das falsche)
            for t in tools:
                query = f"q.any_tag('{TOOLS[t]}')"
                if tier:
                    query += " && !q.any_tag(" + ", ".join(f"'minecraft:{x}_tier'" for x in tier[1]) + ")"
                speeds.append({"item": {"tags": query}, "destroy_speed": _num(hardness)})
            out["minecraft:destructible_by_mining"] = {"base_time_to_destroy": _num(hardness * 10 / 3), **({"item_specific_speeds": speeds} if speeds else {})}
        else:
            out["minecraft:destructible_by_mining"] = {"base_time_to_destroy": _num(hardness)}
        resistance = d["resistance"]
        out["minecraft:destructible_by_explosion"] = False if resistance >= 100000 else {"explosion_resistance": _num(min(resistance, 10000))}
        return out, tags

    def tags(self) -> list:
        c, found = self.classes, []
        if "StairBlock" in c:
            found.append("minecraft:cornerable_stairs")
        if "FenceBlock" in c:
            found.append("minecraft:has_fence_connections")
        if "LeavesBlock" in c:
            found.append("minecraft:leaves")
        if "CropBlock" in c or "BerryBushBlock" in c:
            found.append("minecraft:crop")
        if self.tagged("minecraft:supports_vegetation") or self.tagged("minecraft:dirt"):
            found.append("dirt")
        if self.tagged("minecraft:sand"):
            found.append("sand")
        if self.tagged("minecraft:logs"):
            found += ["log", "wood"]
        elif any(self.tagged("minecraft:" + t) for t in ("planks", "wooden_slabs", "wooden_stairs", "wooden_fences", "fence_gates", "wooden_doors", "wooden_trapdoors")):
            found.append("wood")
        if self.tagged("minecraft:base_stone_overworld"):
            found.append("stone")
        for tag in java_tags(self.ctx):      # die Merkmale der Mod gibt es unter demselben Namen
            if tag.startswith(MOD + ":") and f"{MOD}:{self.name}" in java_tag(self.ctx, tag):
                found.append(tag)
        return found

    def sound(self) -> str:
        kind = self.data["sound"]["break"].split(".")[1]
        return SOUNDS.get(kind, kind)

    def soil(self) -> dict | None:
        blocks = SOIL_OF.get(self.name) or next((SOILS[c] for c in (k.rsplit(".", 1)[-1] for k in self.data["class"]) if c in SOILS), None)
        if blocks is None:
            return None
        return {"conditions": [{"allowed_faces": ["up"], "block_filter": blocks}]}

    def components(self, maker, look, state: dict) -> dict:
        """Die Bausteine, die in jedem Zustand gleich sind."""
        d, c = self.data, self.classes
        out, tags = self.digging()
        tags = list(dict.fromkeys(tags + self.tags()))
        if tags:
            out["minecraft:tags"] = tags
        out["minecraft:map_color"] = d["map_color"]
        if note := _instruments(self.ctx).get(self.name) or next((note for pattern, note in NOTES if re.search(rf"block\.({pattern})\.break", str(d["sound"]))), None):
            out["minecraft:instrument_sound"] = {"up": note}
        friction = round(1 - d["friction"], 3)
        if friction != 0.4:
            out["minecraft:friction"] = max(0.0, min(0.9, friction))
        if d["piston"] == "IMMOVEABLE" or d["block_entity"] or d["hardness"] < 0:
            out["minecraft:movable"] = {"movement_type": "immovable"}
        elif d["piston"] == "POPPED" or PART in self.plan.values:
            out["minecraft:movable"] = {"movement_type": "popped"}
        # (was es nur in Bedrock gibt, das Holz des Blauregentals etwa, brennt wie sein Vorbild: dazu.py)
        fires = _flammable(self.ctx)
        fire = fires.get(f"{MOD}:{self.name}") or d["burns"] and fires.get(d.get("like")) or {"ignite_odds": 0, "burn_odds": 0}
        if d["burns"] or fire["ignite_odds"]:
            # (zweierlei: Lava steckt auch an, was selbst nicht verbrennt – Türen, Teppiche, Pilzhüte –, und Laub der Meeresbäume lässt sie in Ruhe)
            out["minecraft:flammable"] = {"catch_chance_modifier": fire["ignite_odds"], "destroy_chance_modifier": fire["burn_odds"], "lava_flammable": "always" if d["burns"] else "never"}
        if look.particle:
            out["minecraft:destruction_particles"] = {"texture": look.particle}
        water = self.water()
        if water:
            out["minecraft:liquid_detection"] = {"detection_rules": [water]}
        soil = self.soil()
        if soil:
            out["minecraft:placement_filter"] = soil
        if self.name in OFFSET_XZ | OFFSET_XYZ:
            reach = {"range": {"min": -4.0, "max": 4.0}, "steps": 15}
            out["minecraft:random_offset"] = {"x": reach, "z": reach}
            if self.name in OFFSET_XYZ:
                out["minecraft:random_offset"]["y"] = {"range": {"min": -3.2, "max": 0.0}, "steps": 15}
        if "StairBlock" in c:
            out["minecraft:support"] = {"shape": "stair"}
        if "FenceBlock" in c:
            out["minecraft:support"] = {"shape": "fence"}
            out["minecraft:connection_rule"] = {"accepts_connections_from": "only_fences"}
        elif not self.sturdy():
            out["minecraft:connection_rule"] = {"accepts_connections_from": "none"}
        if self.classes & {"FlowerBlock", "SaplingBlock", "EndPlantBlock"} and f"potted_{self.name}" in {k.split(":")[1] for k in self.ctx.blocks}:
            out["minecraft:flower_pottable"] = {}
        if not self.solid():
            out["minecraft:precipitation_interactions"] = {"precipitation_behavior": "none"}
        out.update(blockbehaviour.components(self.ctx, self.name, d, c))
        return out

    def solid(self) -> bool:
        return any(look["collision"] for look in self.data["looks"])

    def sturdy(self) -> bool:
        """Schließen Zäune und Mauern hier an? (volle Seiten oder selbst eine Mauer)"""
        if self.classes & {"WallBlock", "IronBarsBlock", "FenceGateBlock"}:
            return True
        if self.classes & {"LeavesBlock"}:
            return False
        return any(box[1] <= 0 and box[4] >= 16 and ((box[0] <= 0 and box[3] >= 16) or (box[2] <= 0 and box[5] >= 16)) for look in self.data["looks"]
                   for box in look["collision"] if box != "?")

    def water(self) -> dict | None:
        """Kann Wasser im Block stehen, und was tut fließendes Wasser?"""
        if "waterlogged" in self.data["properties"] or self.classes & UNDER_WATER:
            return {"liquid_type": "water", "can_contain_liquid": True, "on_liquid_touches": "blocking" if self.solid() else "no_reaction"}
        if not self.solid():
            return {"liquid_type": "water", "can_contain_liquid": False, "on_liquid_touches": "popped" if self.data["hardness"] >= 0 else "blocking"}
        return None

    # ------------------------------------------------------------------------------------------------ Klang
    def finish(self, maker, look) -> None:
        ctx, full = self.ctx, f"{MOD}:{self.name}"
        ctx.blocks_json[full] = {"sound": self.sound()}


def _rgb(value: int) -> tuple:
    return value >> 16 & 255, value >> 8 & 255, value & 255


def _num(v: float):
    v = round(float(v), 4)
    return int(v) if v == int(v) else v


# ==================================================================================================================== Daten der Java-Mod
_CACHE = {}


def java_tags(ctx, kind="block") -> dict:
    """Alle Merkmale (Tags), die die Java-Mod füllt – eigene, „c:“ und „minecraft:“ –, unaufgelöst; `kind`: block oder item."""
    if kind not in _CACHE:
        found = {}
        for base in ctx.bases:
            for space in sorted((base / "data").iterdir()):
                folder = space / "tags" / kind
                for file in sorted(folder.rglob("*.json")):
                    values = json.loads(file.read_text(encoding="utf-8"))["values"]
                    found.setdefault(f"{space.name}:{file.relative_to(folder).with_suffix('').as_posix()}", []).extend(v if isinstance(v, str) else v["id"] for v in values)
        _CACHE[kind] = found
    return _CACHE[kind]


def java_tag(ctx, tag: str, kind="block") -> set:
    """Alles, was ein Java-Merkmal trägt, Verweise aufgelöst."""
    key = f"{kind} {tag}"
    if key not in _CACHE:
        _CACHE[key] = set()      # falls sich zwei Merkmale gegenseitig nennen
        for value in java_tags(ctx, kind).get(tag, ()):
            _CACHE[key] = _CACHE[key] | (java_tag(ctx, value[1:], kind) if value.startswith("#") else {value})
    return _CACHE[key]


#: Ein Notenblock auf unserem Block: Instrument in Java -> Klang in Bedrock; wo Java es über einen Helfer setzt, entscheidet der Werkstoff wie bei Minecraft
INSTRUMENTS = {"BASEDRUM": "note.bd", "BASS": "note.bassattack", "SNARE": "note.snare", "HAT": "note.hat", "BELL": "note.bell", "CHIME": "note.chime", "GUITAR": "note.guitar",
               "IRON_XYLOPHONE": "note.iron_xylophone"}
NOTES = [(r"stone|(polished_)?deepslate(_\w+)?|calcite|tuff|basalt|nether_ore|gilded_blackstone|mud_bricks", "note.bd"), (r"(\w+_)?wood", "note.bassattack"), ("glass", "note.hat"),
         ("sand|gravel", "note.snare"), ("wool", "note.guitar")]


def _instruments(ctx) -> dict:
    """Block -> Klang, wie es in seiner Anmeldung steht: `.instrument(NoteBlockInstrument.CHIME)` hinter dem Namen."""
    if "note" not in _CACHE:
        found = _CACHE["note"] = {}
        for file in sorted((ROOT / "src/main/java").rglob("*.java")):
            text = file.read_text(encoding="utf-8")
            for m in re.finditer(r"instrument\(NoteBlockInstrument\.(\w+)\)", text):
                names = [n for n in re.findall(r'"([a-z0-9_]+)"', text[max(0, m.start() - 700):m.start()]) if f"{MOD}:{n}" in ctx.blocks]
                if names and m[1] in INSTRUMENTS:
                    found.setdefault(names[-1], INSTRUMENTS[m[1]])
    return _CACHE["note"]


def _flammable(ctx) -> dict:
    if "fire" not in _CACHE:
        _CACHE["fire"] = json.loads(ctx.source("data/neoforge/data_maps/block/flammable.json").read_text(encoding="utf-8"))["values"]
        # Das Leinen der Zelte brennt wie Wolle (steht nicht in den Daten, sondern in camp/TentBlock.java; nachgemessen: neben einem Feuer vergeht es so schnell wie sie)
        _CACHE["fire"][f"{MOD}:tent"] = {"ignite_odds": 30, "burn_odds": 60}
    return _CACHE["fire"]
