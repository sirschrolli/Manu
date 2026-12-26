"""Was auf dem Land steht: Bäume, Büsche, Felsen, Nadeln, umgestürzte Stämme, Teiche, Beete am Meeresgrund – in den eigenen Biomen, in den Biomen
von Minecraft und auf den äußeren Inseln des End.

Die Formen stammen aus der Java-Mod selbst: `export/gewaechse.tar.xz` enthält je Feature sechs Spielarten, Block für Block aufgezeichnet. Jede
wird eine kleine Vorlage (bp/structures/kaw/…), und eine Kette von Features setzt sie:

    Regel (Biom, wie oft, wo im Chunk)  ->  <art> (sucht festen, passenden Boden)  ->  <art>_at (rückt den Stamm auf die Stelle)
                                        ->  <art>_any (eine der Spielarten)        ->  <art>_0 … (die Vorlage)

`<art>_at` benutzen auch die Setzlinge: `dimension.placeFeature("kingdomsatwar:<art>_at", Block des Setzlings)`. (Bedrock kennt nur Features, die in
einer Regel vorkommen. Wer nirgends von selbst wächst, steht darum in der Regel „bereit“, die nie eintritt.)
Was dem Gelände folgen muss (Verwehungen, Schilf, Tang, Beete), entsteht aus einzelnen Blöcken."""
from __future__ import annotations

import random
import re
from collections import Counter

import numpy as np

from . import trees
from .blockstates import bedrock_state
from .common import MOD
from .mcstructure import Structure
from .newlands import NewLands
from .structures import GROWTH, Mason, Source
from .vanillastates import translate
from .worldbiomes import OWN, where
from .worldgen import OUTER_END, SEA_FLOOR, SURFACE, _one_in, _triangle, _uniform

K = MOD + ":"
_ = "overworld/standard/"
#: Was die Biome von Minecraft dazubekommen (Java: StandardBiomes) – Feature -> Biome
STANDARD = {
    "plains/boulders": "plains sunflower_plains", "plains/grand_oaks": "plains sunflower_plains meadow", "plains/flower_patches": "plains sunflower_plains meadow",
    "plains/oak_bushes": "plains sunflower_plains meadow", "meadow/boulders": "meadow cherry_grove",
    "forest/grove_bells": "meadow flower_forest birch_forest old_growth_birch_forest cherry_grove",
    "forest/mossy_boulders": "forest flower_forest birch_forest old_growth_birch_forest dark_forest taiga old_growth_pine_taiga old_growth_spruce_taiga swamp jungle"
                             " sparse_jungle bamboo_jungle",
    "forest/fallen_oaks": "forest flower_forest", "forest/ferns": "forest flower_forest birch_forest old_growth_birch_forest dark_forest taiga old_growth_pine_taiga"
                                                                  " old_growth_spruce_taiga swamp jungle sparse_jungle bamboo_jungle",
    "forest/moss_carpets": "forest flower_forest dark_forest taiga old_growth_pine_taiga old_growth_spruce_taiga swamp jungle sparse_jungle bamboo_jungle",
    "forest/brambles": "forest flower_forest birch_forest old_growth_birch_forest taiga old_growth_pine_taiga old_growth_spruce_taiga",
    "forest/glowcaps": "dark_forest old_growth_pine_taiga old_growth_spruce_taiga jungle sparse_jungle bamboo_jungle",
    "birch_forest/fallen_birches": "birch_forest old_growth_birch_forest", "dark_forest/fallen_dark_oaks": "dark_forest",
    "pale_garden/boulders": "pale_garden", "pale_garden/fallen_pale_oaks": "pale_garden",
    "taiga/fallen_spruces": "taiga old_growth_pine_taiga old_growth_spruce_taiga snowy_taiga windswept_forest",
    "snowy/boulders": "snowy_taiga snowy_plains ice_spikes snowy_slopes grove", "snowy/snow_drifts": "snowy_taiga snowy_plains ice_spikes snowy_slopes grove jagged_peaks",
    "peaks/icicles": "snowy_slopes grove jagged_peaks", "peaks/ice_spikes": "jagged_peaks",
    "desert/oases": "desert", "desert/spires": "desert", "desert/boulders": "desert", "desert/quicksand": "desert",
    "savanna/spires": "savanna", "savanna/boulders": "savanna", "savanna/amber_clusters": "savanna badlands wooded_badlands eroded_badlands",
    "badlands/spires": "badlands wooded_badlands eroded_badlands", "badlands/boulders": "badlands wooded_badlands eroded_badlands",
    "swamp/dead_trees": "swamp", "swamp/reeds": "swamp mangrove_swamp river", "swamp/quagmire": "swamp mangrove_swamp",
    "jungle/fallen_trunks": "jungle sparse_jungle bamboo_jungle", "windswept/boulders": "windswept_hills windswept_gravelly_hills windswept_forest stony_peaks",
    "windswept/windswept_trees": "windswept_hills windswept_gravelly_hills windswept_forest", "windswept/spires": "windswept_hills stony_peaks",
    "cherry_grove/fallen_cherries": "cherry_grove", "cherry_grove/cherry_bushes": "cherry_grove",
    "ocean/sea_stacks": "ocean cold_ocean", "ocean/warm_sea_stacks": "lukewarm_ocean warm_ocean", "ocean/cold_kelp_forests": "cold_ocean deep_cold_ocean",
    "ocean/kelp_forests": "ocean deep_ocean", "ocean/anemone_gardens": "warm_ocean lukewarm_ocean deep_lukewarm_ocean",
    "ocean/shell_beds": "beach warm_ocean lukewarm_ocean ocean cold_ocean", "ocean/vent_fields": "deep_ocean deep_cold_ocean deep_lukewarm_ocean deep_frozen_ocean",
    "ocean/glow_fields": "deep_ocean deep_cold_ocean deep_lukewarm_ocean deep_frozen_ocean",
    "forest/oak_bushes": "forest flower_forest", "birch_forest/birch_bushes": "forest flower_forest birch_forest old_growth_birch_forest",
    "forest/young_oaks": "forest flower_forest", "birch_forest/young_birches": "birch_forest old_growth_birch_forest", "dark_forest/dark_oak_bushes": "dark_forest",
    "taiga/spruce_bushes": "taiga old_growth_pine_taiga old_growth_spruce_taiga", "taiga/young_spruces": "taiga old_growth_pine_taiga old_growth_spruce_taiga",
    "snowy/spruce_bushes": "snowy_taiga windswept_forest", "savanna/acacia_bushes": "savanna",
}
#: Formen aus dem Export: Feature -> (Name der Art, wie viele Spielarten). Gleiche Klassen teilen sich eine Art.
SHAPES = {
    "overworld/ash_fields/charred_groves": ("charred_tree", 6), "overworld/ash_fields/charred_trees": ("charred_tree", 6), _ + "plains/grand_oaks": ("grand_oak", 6),
    "overworld/royal_meadows/grand_oaks": ("grand_oak", 6), "overworld/storm_coast/windswept_trees": ("windswept_tree", 6), _ + "windswept/windswept_trees": ("windswept_tree", 6),
    "overworld/mist_moor/dead_trees": ("dead_moor_tree", 6), _ + "swamp/dead_trees": ("dead_moor_tree", 6), "overworld/mist_moor/moor_birches": ("moor_birch", 6),
    "overworld/coral_coast/palms": ("palm", 6), "overworld/primeval_forest/ancient_trees": ("ancient_tree", 6), "overworld/primeval_forest/giant_trees": ("ancient_giant", 6),
    "overworld/primeval_forest/elder_trees": ("ancient_elder", 4), "tree/bush/oak": ("oak_bush", 5), "tree/bush/birch": ("birch_bush", 4), "tree/bush/spruce": ("spruce_bush", 4),
    "tree/bush/dark_oak": ("dark_oak_bush", 5), "tree/bush/acacia": ("acacia_bush", 4), "tree/bush/cherry": ("cherry_bush", 4), "tree/young/oak": ("young_oak", 5),
    "tree/young/birch": ("young_birch", 4), "tree/young/spruce": ("young_spruce", 4),
    "end/ender_trees": ("ender_tree", 6), "end/grove_ender_trees": ("ender_tree", 6), "end/young_ender_trees": ("young_ender_tree", 6),
    "end/grove_young_ender_trees": ("young_ender_tree", 6), "end/huge_ender_mushrooms": ("huge_ender_mushroom", 6), "end/star_quartz_spires": ("star_quartz_spire", 6),
}
#: Formen, die nur Setzlinge (oder andere Welten) brauchen
SAPLINGS = {"shadow/trees_forest": "shadow_tree", "shadow/tree_giant": "shadow_giant", "fae/glimmer_trees": "glimmer_tree", "fae/glimmer_giants": "glimmer_giant",
            "overworld/urmeer/kelpwood_tree": "kelpwood_tree", "overworld/urmeer/coralwood_tree": "coralwood_tree", "overworld/urmeer/pearlwood_tree": "pearlwood_tree",
            "overworld/urmeer/abysswood_tree": "abysswood_tree"}
#: Baum-Feature von Minecraft -> unsere Gestalt
VANILLA = {
    "oak_tree": "oak_tree", "fancy_oak_tree": "great_oak_tree", "birch_tree": "birch_tree", "super_birch_tree": "tall_birch_tree", "spruce_tree": "spruce_tree",
    "pine_tree": "pine_tree", "mega_spruce_tree": "spruce_giant", "mega_pine_tree": "pine_giant", "jungle_tree": "jungle_vine_tree", "undecorated_jungle_tree": "jungle_tree",
    "mega_jungle_tree": "jungle_vine_giant", "savanna_tree": "acacia_tree", "roofed_tree": "dark_oak_giant", "swamp_tree": "swamp_oak_tree", "cherry_tree": "cherry_tree",
    "oak_tree_with_vines": "oak_tree", "spruce_tree_with_vines": "spruce_tree", "roofed_tree_with_vines": "dark_oak_giant", "undecorated_jungle_tree_with_vines": "jungle_tree"}
_EARTH = ["grass_block", "dirt", "coarse_dirt", "dirt_with_roots", "podzol", "mycelium", "moss_block", "mud", "clay"]
_STONE = ["stone", "granite", "diorite", "andesite", "tuff", "calcite", "gravel", "sandstone", "red_sandstone", "hardened_clay", "packed_ice", "blue_ice", "ice", "snow",
          "powder_snow", "smooth_basalt"]
#: Fester, natürlicher Boden (Java: Kit.ground)
GROUND = [f"minecraft:{n}" for n in _EARTH + _STONE + ["sand", "red_sand", "orange_terracotta", "white_terracotta", "yellow_terracotta", "brown_terracotta", "red_terracotta",
                                                     "light_gray_terracotta", "pale_moss_block"]] + [
    K + n for n in "ash_block cinder_soil volcanic_rock rime_stone frozen_soil glacier_ice stormstone shale rubble peat glowing_moss burnt_soil red_earth cracked_red_earth bone_sand rust_rock".split()]
_WOODS = ("oak", "birch", "spruce", "jungle", "acacia", "dark_oak", "cherry", "mangrove", "pale_oak")
#: Was ein Baum von Minecraft durchdringen darf: Luft, Laub, Pflanzen, Holz und gewachsener Boden – nie, was jemand gebaut hat
WILD = ["minecraft:air", *(f"minecraft:{w}_leaves" for w in _WOODS), "minecraft:azalea_leaves", "minecraft:azalea_leaves_flowered", "minecraft:vine", *(f"minecraft:{n}" for n in (
    "short_grass fern tall_grass large_fern snow_layer leaf_litter bush firefly_bush deadbush water flowing_water waterlily seagrass reeds bamboo bamboo_sapling cocoa dandelion poppy "
    "blue_orchid allium azure_bluet red_tulip orange_tulip white_tulip pink_tulip oxeye_daisy cornflower lily_of_the_valley sunflower lilac rose_bush peony wildflowers pink_petals "
    "brown_mushroom red_mushroom sweet_berry_bush pumpkin melon_block bee_nest short_dry_grass tall_dry_grass cactus moss_carpet pale_moss_carpet hanging_roots").split()),
    *(f"minecraft:{w}_log" for w in _WOODS), *GROUND]
END_GROUND = ["minecraft:end_stone"] + [K + n for n in ("ender_moss", "chorus_moss", "ender_mycelium")]
SEABED = [f"minecraft:{n}" for n in ("sand", "gravel", "clay", "dirt", "stone", "granite", "diorite", "andesite", "mud", "tuff", "deepslate", "magma")]
WATER = ["minecraft:water", "minecraft:flowing_water"]
AIR = ["minecraft:air", "minecraft:snow_layer", "minecraft:short_grass", "minecraft:leaf_litter"]
#: Was einen ebenen Platz braucht: wie weit der Boden ringsum steigen und fallen darf, und in welchem Umkreis
LEVEL = {"fallen_trunk": (1, 1, 4), "bog_pool": (1, 1, 5), "oasis": (1, 1, 8), "quicksand": (1, 1, 4), "vent": (2, 2, 3), "fissure": (2, 2, 5), "grand_oak": (2, 2, 4),
         "ancient_tree": (2, 2, 3), "tree": (2, 3, 2)}
#: Das darf dabei nicht am Wasser liegen (das Meer ist auch eben: Eine Oase stand schon halb darin)
DRY = {"oasis", "quicksand", "fissure", "vent"}
#: Was in den Formen der Java-Mod nur auf dem Gelände liegt (siehe Landscape.uncovered)
COVER = re.compile(r"minecraft:(moss_carpet|pale_moss_carpet|short_grass|fern|dead_bush|short_dry_grass|tall_dry_grass|leaf_litter|snow)\b|kingdomsatwar:ash_layer\b")
#: Hohe Pflanzen von Minecraft
DOUBLE = ("minecraft:large_fern", "minecraft:tall_grass", "minecraft:rose_bush", "minecraft:lilac", "minecraft:peony", "minecraft:sunflower")
#: Höhe des Meeres; im Export liegt der Grund der hohen Felsnadeln 20 Blöcke darunter
SEA = 63


class Landscape:
    def __init__(self, world):
        self.world, self.ctx = world, world.ctx
        self.source = Source(GROWTH)
        self.kinds, self.files, self.ready = {}, 0, []
        #: Form -> wie viele Vorlagen und wo ihre Ecke liegt (für Bäume aus Setzlingen: blocks/trees.js)
        self.trees = {}
        #: Form -> [(Ecke, Feld, Muster)]: Was hier schon gebaut ist, stellt flora.py auch in die eigenen Welten
        self.built = {}

    # ------------------------------------------------------------------------------------------------ Vorlagen
    def shape(self, path: str, name: str, count: int, pit: dict | None = None) -> str:
        """Schreibt die Spielarten einer Form als Vorlagen und gibt das Feature zurück, das eine davon mit dem Fuß auf seine Stelle setzt. `pit`: die Angaben eines Treibsands."""
        if name in self.kinds:
            return self.kinds[name]
        found = []
        for n in range(6):
            sample = self.source.sample(f"feature/{path}_{n}")
            corner, cells = sample.merged()
            found.append((sample, corner, cells))
        # zuerst, was in einem Stück gewachsen ist (in Java schwebt hie und da eine abgerissene Spitze); von den Felsnadeln im Meer die mächtigen: Die dünnen sehen aus wie Schornsteine
        found.sort(key=lambda f: -(f[2] >= 0).sum() if name.endswith("sea_stacks") else _loose(*f))
        found, cover = self.uncovered(name, found[:count])
        if name == "badlands_spires":
            found = [_banded(n, *f) for n, f in enumerate(found)]
        if pit:
            found = [self.floored(*f, pit["floor"]) for f in found]
        low = self.templates(name, found)
        some = self.world.feature(f"{name}_any", "weighted_random_feature", {"features": [[self.world.feature(f"{name}_{n}", "structure_template_feature", {
            "structure_name": f"kaw:feature/{name}_{n}", "adjustment_radius": 0, "facing_direction": "south", "constraints": {}}), 1] for n in range(len(found))]})
        at = self.world.feature(f"{name}_at", "scatter_feature", {"places_feature": some, "distribution": {
            "iterations": 1, "coordinate_eval_order": "xzy", **{axis: int(v) for axis, v in zip("xyz", low)}}})
        dressed = [at, *([cover] if cover else []), *([self.skull(name, pit["skull_chance"])] if pit else [])]
        self.kinds[name] = self.world.feature(f"{name}_dressed", "aggregate_feature", {"features": dressed}) if len(dressed) > 1 else at
        return self.kinds[name]

    @staticmethod
    def floored(sample, corner, cells, floor) -> tuple:
        """Fester Grund unter jeder Säule Treibsand, damit niemand in eine Höhle hindurchsinkt."""
        cells = np.pad(cells, ((0, 0), (1, 0), (0, 0)), constant_values=-1)
        sample.data["palette"].append(floor)
        for x, z in np.argwhere((cells >= 0).any(1)):
            cells[x, np.argmax(cells[x, :, z] >= 0) - 1, z] = len(sample.data["palette"]) - 1
        return sample, np.subtract(corner, (0, 1, 0)), cells

    def skull(self, name: str, share: float) -> str:
        """Manchmal liegt am Rand ein Schädel: Wer genau hinsieht, ist gewarnt. (Sechs Versuche, neben dem Treibsand festen Boden zu finden.)"""
        block = self.world.block(f"{name}_skull_block", {"name": "minecraft:skeleton_skull", "states": {"facing_direction": 1}}, GROUND, AIR)
        floor = self.world.feature(f"{name}_skull_floor", "snap_to_surface_feature", {"feature_to_snap": block, "vertical_search_range": 3, "surface": "floor", "allow_air_placement": True,
                                                                                      "allow_underwater_placement": False})
        one = self.world.feature(f"{name}_skull_one", "scatter_feature", {"places_feature": floor, "distribution": {"iterations": 1, "x": _uniform(-5, 5), "y": 0, "z": _uniform(-5, 5)}})
        some = self.world.feature(f"{name}_skull_near", "aggregate_feature", {"early_out": "first_success", "features": [one] * 6})
        return self.world.feature(f"{name}_skull", "scatter_feature", {"places_feature": some, "distribution": {"iterations": 1, "scatter_chance": round(share * 100), "x": 0, "y": 0, "z": 0}})

    def uncovered(self, name: str, found: list) -> tuple:
        """Nimmt aus den Mustern, was nur auf dem Gelände liegt (Moosteppich am Stamm, Asche, Farn). In Java legt es sich auf den Boden jeder einzelnen Säule; in einer starren Vorlage
        schwebte es am Hang oder schnitte eine Kerbe in die Erde. Gibt die Muster ohne das zurück und dazu ein Beet, dessen Halme sich ihren Grund selbst suchen (oder None)."""
        bare, seen, reach = [], Counter(), []
        for sample, corner, cells in found:
            palette = sample.data["palette"]
            under = np.roll(cells, 1, 1)
            under[:, 0] = -1
            lies = np.isin(cells, [i for i, state in enumerate(palette) if COVER.match(state)]) & (under < 0)
            for x, y, z in np.argwhere(lies):
                seen[palette[cells[x, y, z]]] += 1
                reach.append(max(abs(int(x) + int(corner[0])), abs(int(z) + int(corner[2]))))
            bare.append((sample, corner, np.where(lies, -1, cells)))
        if not seen:
            return found, None
        choices = []
        for state, weight in seen.most_common(8):
            block = translate(self.ctx, state)
            choices.append(({"name": block.name, "states": block.states} if block.states else block.name, weight))
        return bare, self.scattered(f"{name}_cover", choices, round(sum(seen.values()) / len(found) * 1.2), max(2, sorted(reach)[len(reach) * 9 // 10]), GROUND, wet=False)

    def templates(self, name: str, found: list) -> tuple:
        """Schreibt die Spielarten [(Muster, Ecke, Feld)] einer Form und füllt sie so auf, dass der Fuß in jeder an derselben Stelle liegt. Gibt die Ecke zurück."""
        low = np.min([c for _, c, _ in found], axis=0)
        origin = tuple(int(v) for v in low)
        for n, (sample, corner, cells) in enumerate(found):
            pad = np.subtract(corner, low)
            whole = np.full(np.add(cells.shape, pad), -1, np.int32)
            whole[pad[0]:, pad[1]:, pad[2]:] = cells
            Mason(self.ctx, sample).structure(origin, whole).compact().write(self.ctx.bp / f"structures/kaw/feature/{name}_{n}.mcstructure")
            self.built.setdefault(name, []).append((origin, whole, sample))
            self.files += 1
        if name.endswith(("_tree", "_giant")):
            self.trees[name] = {"count": len(found), "at": list(origin)}
        return origin

    def grounded(self, name: str, places: str, soils: list, wet=False) -> str:
        """Setzt etwas nur auf passenden Boden."""
        return self.world.feature(name, "snap_to_surface_feature", {"feature_to_snap": places, "vertical_search_range": 2, "surface": "floor", "allow_air_placement": True,
                                                                     "allow_underwater_placement": wet, "allowed_surface_blocks": soils})

    def warm(self, name: str, places: str) -> str:
        """Nur, wo das Meer warm ist. In Java entscheidet die Temperatur, die kennt hier keine Regel; aber kalte und gemäßigte Meere haben einen Grund aus Kies, warme einen aus Sand.
        Findet sich ringsum Kies unter Wasser, ist die Kette am Ziel, und es wächst nichts (sonst stünden Palmen neben Fichten und Eisschollen)."""
        gravel = self.world.block("cold_sea_block", "minecraft:water", ["minecraft:gravel"], WATER)
        near = self.world.feature("cold_sea", "scatter_feature", {"places_feature": gravel, "distribution": {
            "iterations": 12, "coordinate_eval_order": "xzy", "x": _uniform(-15, 15), "z": _uniform(-15, 15), "y": f"{SEA_FLOOR} - v.originy"}})
        return self.world.feature(f"{name}_warm", "aggregate_feature", {"early_out": "first_success", "features": [near, places]})

    # ------------------------------------------------------------------------------------------------ Aus den Angaben der Java-Mod
    def add(self, path: str, biomes: list, region: str | None = None) -> None:
        """Ein Feature der Java-Mod (Pfad unter worldgen/placed_feature) in diesen Biomen (im End: in dieser Gegend)."""
        placed = self.world.placed[path]
        source = placed["feature"]
        source = source.split(":")[1] if isinstance(source, str) else path
        java = self.world.java.get(source)
        name = re.sub(r"^(overworld_standard_|overworld_)", "", path.replace("/", "_"))
        if java is None:      # ein Feature von Minecraft (Gras, Eichen …): siehe plants()
            return
        kind = java["type"].split(":")[1]
        spots = self.spots(placed["placement"])
        if region:
            spots["iterations"] = f"{OUTER_END} ? ({spots['iterations']}) : 0"
        step = "surface_pass"
        if source in SHAPES or kind in ("boulder", "spire", "fallen_trunk", "ice_spike", "fissure", "vent", "bog_pool", "oasis", "quicksand", "sea_stack", "vent_field"):
            shape, count = SHAPES.get(source, (name, 4))
            at = self.shape(source, shape, count, java if kind == "quicksand" else None)
            if kind == "sea_stack":      # steht fest auf dem Grund und ragt immer gleich weit aus dem Wasser
                depth = f"q.heightmap(v.worldx, v.worldz) - {SEA_FLOOR}"
                self.world.rule(name + "_rule", at, biomes, "before_surface_pass", {**spots, "y": f"({depth}) > 3 && ({depth}) < 22 ? {SEA - 20} : -999"})
                return
            wet = kind == "vent_field"
            if name == "badlands_spires":    # (in Java jeder vierte Chunk: Es standen überall welche)
                spots["scatter_chance"] = _one_in(6)
            level = LEVEL.get(kind) or (LEVEL["ancient_tree"] if "ancient" in shape else LEVEL.get(shape) or LEVEL["tree"] if kind.endswith(("tree", "oak", "palm")) else None)
            soils = SEABED if wet else END_GROUND if path.startswith("end/") else GROUND
            places = self.grounded(name, at, soils, wet)
            if shape == "palm":
                places = self.warm(name, places)
            spots["y"] = _only(SEA_FLOOR, ("", f"{SURFACE} - {SEA_FLOOR} > 14")) if wet else _only(spots["y"], _level(level, kind in DRY), _region(region))
            if kind in ("bog_pool", "oasis", "fissure", "quicksand"):
                step = "before_surface_pass"
            self.world.rule(name + "_rule", places, biomes, step, spots)
            return
        build = getattr(self, "_" + kind, None)
        if build is None:
            self.ctx.warn(f"Landschaft: {path} ({kind}) fehlt noch")
            return
        spots["y"] = _only(spots["y"], _region(region))
        build(name, java, placed["placement"], biomes, spots)

    def spots(self, placement: list) -> dict:
        """Wie oft und wo im Chunk (rarity_filter, count, noise_threshold_count, heightmap)."""
        out = {"iterations": 1, "coordinate_eval_order": "xzy", "x": _uniform(0, 16), "z": _uniform(0, 16), "y": SURFACE}
        first = True
        for p in placement:
            kind = p["type"].split(":")[-1]
            if kind == "rarity_filter":
                out["scatter_chance"] = _one_in(p["chance"])
            elif kind == "count" and first:
                n = p["count"]
                out["iterations"] = n if isinstance(n, int) else f"math.random_integer({n['min_inclusive']}, {n['max_inclusive']})"
            elif kind == "noise_threshold_count":
                out["iterations"] = f"q.noise(v.originx / 200.0, v.originz / 200.0) < {p['noise_level']} ? {p['below_noise']} : {p['above_noise']}"
            elif kind == "noise_based_count":
                f, r = p["noise_factor"], p["noise_to_count_ratio"]
                out["iterations"] = f"math.max(0, math.ceil(q.noise(v.originx / {f}, v.originz / {f}) * {r}))"
            elif kind == "surface_water_depth_filter":
                deep = p["max_water_depth"]
                out["y"] = SEA_FLOOR if deep >= 64 else f"({SURFACE} - {SEA_FLOOR}) <= {deep} ? {SEA_FLOOR} : -999"
            elif kind == "heightmap" and "FLOOR" in p["heightmap"] and out["y"] == SURFACE:
                out["y"] = SEA_FLOOR
            first = first and kind not in ("in_square", "heightmap")
        return out

    # ------------------------------------------------------------------------------------------------ Einzelne Blöcke in Grüppchen
    def blocks(self, provider: dict) -> list:
        """Ein Block-Vorschlag von Java -> [[(Block, Gewicht) …]]; mehrere Listen: je Grüppchen gilt eine davon."""
        kind = provider.get("type", "").split(":")[-1]
        if kind == "weighted":
            return [[(self.block(e["data"]), e["weight"]) for e in provider["entries"]]]
        if kind == "noise":
            return [[(self.block(s), 1)] for s in provider["states"]]
        return [[(self.block(provider.get("state", provider)), 1)]]

    def block(self, state) -> dict:
        if isinstance(state, str):
            state = {"id": state}
        props = state.get("properties", state.get("Properties", {}))
        full = state.get("id") or state["Name"]
        if full in DOUBLE:
            props = {"half": "lower", **props}
        text = full + ("[" + ",".join(f"{k}={v}" for k, v in props.items()) + "]" if props else "")
        b = translate(self.ctx, text)
        return {"name": b.name, "states": b.states} if b.states else b.name

    def _simple_block(self, name, java, placement, biomes, spots) -> None:
        choices = self.blocks(java["to_place"])
        kinds = [p["type"].split(":")[-1] for p in placement]
        offset = placement[kinds.index("offset")]
        tries = [p["count"] for p in placement if p["type"].endswith(":count")][-1]
        soils = END_GROUND if name.startswith("end_") else GROUND + ["minecraft:end_stone"]
        groups = {}
        for i, blocks in enumerate(choices):
            key = str(blocks)
            if key in groups:
                groups[key][1] += 1
                continue
            end = f"_{i}" if len(choices) > 1 else ""
            one = self.standing(f"{name}{end}", blocks, soils)
            groups[key] = [self.world.patch(f"{name}{end}_patch", one, tries, offset["x"]["max"], offset["y"]["max"]), 1]
        places = next(iter(groups.values()))[0] if len(groups) == 1 else self.world.feature(name, "weighted_random_feature", {"features": list(groups.values())})
        self.world.rule(name + "_rule", places, biomes, "after_surface_pass", spots)

    def standing(self, name: str, blocks: list, soils: list) -> str:
        """Ein Block aus der Auswahl; hohe Pflanzen bekommen gleich ihre obere Hälfte."""
        tall = [(b, w) for b, w in blocks if isinstance(b, dict) and b["name"] in DOUBLE]
        low = [(b, w) for b, w in blocks if (b, w) not in tall]
        parts = [[self.world.block(f"{name}_block", low if len(low) > 1 else low[0][0], soils, AIR), sum(w for _, w in low)]] if low else []
        for i, (block, weight) in enumerate(tall):
            foot = self.world.block(f"{name}_tall_{i}_foot", block, soils, AIR)
            top = self.world.block(f"{name}_tall_{i}_top", {"name": block["name"], "states": {"upper_block_bit": True}}, [block["name"]], ["minecraft:air"])
            above = self.world.feature(f"{name}_tall_{i}_above", "scatter_feature", {"places_feature": top, "distribution": {"iterations": 1, "x": 0, "y": 1, "z": 0}})
            parts.append([self.world.feature(f"{name}_tall_{i}", "sequence_feature", {"features": [foot, above]}), weight])
        return parts[0][0] if len(parts) == 1 else self.world.feature(f"{name}_one", "weighted_random_feature", {"features": parts})

    def scattered(self, name: str, choices: list, tries: int, reach: int, soils: list, wet=None, more: dict | None = None, high=0) -> str:
        """Ein Beet aus einzelnen Blöcken auf dem Grund. `wet`: True nur unter Wasser, False nur an Luft, None beides."""
        places = []
        for i, (block, weight) in enumerate(choices):
            replaces = WATER if wet else AIR if wet is False else WATER + AIR
            places.append([self.world.block(f"{name}_{i}", block, soils, replaces, **(more or {})), weight])
        some = places[0][0] if len(places) == 1 else self.world.feature(f"{name}_one", "weighted_random_feature", {"features": places})
        floor = self.world.feature(f"{name}_floor", "snap_to_surface_feature", {"feature_to_snap": some, "vertical_search_range": 3 + high, "surface": "floor",
                                                                                "allow_air_placement": wet is not True, "allow_underwater_placement": wet is not False})
        bell = {"distribution": "gaussian", "extent": [-reach, reach]}
        return self.world.feature(f"{name}_bed", "scatter_feature", {"places_feature": floor, "distribution": {"iterations": tries, "coordinate_eval_order": "xzy",
                                                                                                                 "x": bell, "z": bell, "y": 0}})

    # ------------------------------------------------------------------------------------------------ Was dem Gelände folgt
    def _dune(self, name, java, placement, biomes, spots) -> None:
        """Verwehungen: in der Mitte höher, zum Rand hin flach."""
        layer = java["layer"]["id"] if isinstance(java["layer"], dict) else java["layer"]
        ash = layer.startswith(MOD)
        height = lambda n: {"name": layer, "states": {"kaw:layers": n}} if ash else {"name": "minecraft:snow_layer", "states": {"height": n - 1, "covered_bit": False}}  # noqa: E731
        wide = round(java["radius"])
        rings = [self.scattered(f"{name}_{n}", [(height(n), 1)], tries, reach, GROUND, wet=False)
                 for n, tries, reach in ((3, 5, max(1, wide // 3)), (2, 14, max(2, wide * 2 // 3)), (1, 30, wide + 1))]
        # der hohe Kern zuerst; die flachen Schichten legen sich nur dorthin, wo noch frei ist
        self.world.rule(name + "_rule", self.world.feature(name, "aggregate_feature", {"features": rings}), biomes, "final_pass", spots)

    def _reed_bed(self, name, java, placement, biomes, spots) -> None:
        """Schilf im knietiefen Wasser und am Ufer direkt daneben."""
        full, states = bedrock_state(self.ctx, java.get("block", K + "reeds"), {"half": "lower"})
        both = self.world.feature(f"{name}_one", "multi_block_feature", {"places_block": {"name": full, "states": states}, "may_replace": ["minecraft:air", *WATER, "minecraft:short_grass"],
                                                                         "enforce_placement_rules": False}, "1.26.50")
        soils = [f"minecraft:{n}" for n in _EARTH + ["sand", "gravel"]] + [K + "peat"]
        shore = self.world.feature(name, "scatter_feature", {"places_feature": self.world.feature(f"{name}_floor", "snap_to_surface_feature", {
            "feature_to_snap": both, "vertical_search_range": 3, "surface": "floor", "allow_air_placement": True, "allow_underwater_placement": True, "allowed_surface_blocks": soils}),
            "distribution": {"iterations": java["tries"], "coordinate_eval_order": "xzy", "x": _uniform(-7, 7), "z": _uniform(-7, 7),
                             "y": f"math.abs({SEA_FLOOR} - {SEA}) <= 1 ? {SEA_FLOOR} - v.originy : -999"}})
        spots["y"] = SEA        # die Mitte darf überall liegen, auch auf dem tiefen Grund eines Flusses: Ob es passt, prüft jeder Halm für sich
        self.world.rule(name + "_rule", shore, biomes, "after_surface_pass", spots)

    def _icicles(self, name, java, placement, biomes, spots) -> None:
        """Eiszapfen unter Felsdächern nahe der Oberfläche."""
        full, states = bedrock_state(self.ctx, K + "icicle", {})
        one = self.world.block(f"{name}_block", {"name": full, "states": states} if states else full, None, ["minecraft:air"],
                               ["minecraft:stone", "minecraft:packed_ice", "minecraft:snow", "minecraft:ice", K + "rime_stone", K + "frozen_soil", K + "glacier_ice"])
        roof = self.world.feature(name, "snap_to_surface_feature", {"feature_to_snap": one, "vertical_search_range": 12, "surface": "ceiling", "allow_air_placement": True,
                                                                     "allow_underwater_placement": False})
        spots["iterations"], spots["y"] = java["tries"], f"{SURFACE} - math.random_integer(2, 14)"
        self.world.rule(name + "_rule", roof, biomes, "after_surface_pass", spots)

    def column(self, name: str, body, head, above_water: int) -> str:
        """Eine Säule vom Grund bis knapp unter die Wasseroberfläche. (Die Rankpflanzen-Features von Bedrock setzen bei eigenen Blöcken nur die Spitze.)"""
        # (vom Fuß aus gezählt: für „q.above_top_solid“ wäre schon der erste gesetzte Stängel fester Grund; ausgelassene Stellen liegen bei −999)
        top = f"(v.originy < -64 ? -1 : q.heightmap(v.originx, v.originz) - v.originy - {above_water})"
        parts = []
        for part, block in (("stem", body), ("tip", head)):
            one = self.world.feature(f"{name}_{part}_block", "single_block_feature", {"places_block": block, "enforce_placement_rules": False, "enforce_survivability_rules": False,
                                                                                       "may_replace": WATER})
            parts.append(self.world.feature(f"{name}_{part}", "scatter_feature", {"places_feature": one, "distribution": {
                "iterations": f"math.max(0, {top})" if part == "stem" else 1, "x": 0, "z": 0,
                "y": {"distribution": "fixed_grid", "extent": [0, 63], "step_size": 1, "grid_offset": 0} if part == "stem" else f"{top} > 1 ? {top} : -999"}}))
        return self.world.feature(name, "aggregate_feature", {"features": parts})

    def _kelp_forest(self, name, java, placement, biomes, spots) -> None:
        """Tangwald: Riesentang und Seetang vom Grund bis knapp unter die Oberfläche, in der Mitte dichter, dazwischen Seegras."""
        # ausgewachsen (Alter 25): Wüchse er noch, änderte sich in jedem Tangwald jede Sekunde ein Block, und das Gerät zeichnete den Chunk jedes Mal neu
        head, states = bedrock_state(self.ctx, K + "giant_kelp", {"age": "25"})
        kelp = {"name": "minecraft:kelp", "states": {"kelp_age": 25}}
        kinds = [[self.column(f"{name}_giant_{n}", K + "giant_kelp_plant", {"name": head, "states": states}, n), round(java["giant_share"] * 50)] for n in (2, 3)]
        kinds += [[self.column(f"{name}_kelp_{n}", kelp, kelp, n), round((1 - java["giant_share"]) * 25)] for n in (3, 4, 5, 7)]
        some = self.world.feature(f"{name}_one", "weighted_random_feature", {"features": kinds})
        bell = {"distribution": "gaussian", "extent": [-10, 10]}
        # („q.above_top_solid“ taugt hier nicht für die Höhe: Nach jedem Stängel stimmt sie an der gespiegelten Stelle des Chunks – x und z vertauscht –
        # nicht mehr, und es bliebe nur eine schwebende Spitze. Darum sucht sich jede Säule den Grund selbst.)
        floor = self.world.feature(f"{name}_floor", "snap_to_surface_feature", {"feature_to_snap": some, "vertical_search_range": 9, "surface": "floor",
                                                                                 "allow_air_placement": False, "allow_underwater_placement": True, "allowed_surface_blocks": SEABED})
        stems = self.world.feature(f"{name}_stems", "scatter_feature", {"places_feature": floor, "distribution": {
            "iterations": 110, "coordinate_eval_order": "xzy", "x": bell, "z": bell, "y": 0}})
        grass = self.scattered(f"{name}_grass", [("minecraft:seagrass", 1)], 60, 10, SEABED, wet=True)
        self.world.rule(name + "_rule", self.world.feature(name, "aggregate_feature", {"features": [stems, grass]}), biomes, "after_surface_pass", spots)

    def _anemone_garden(self, name, java, placement, biomes, spots) -> None:
        """Anemonengärten: je Garten eine Farbe, dazu Seegurken und Seegras."""
        gardens = [[self.scattered(f"{name}_{color}", [(K + f"{color}_sea_anemone", 8), ("minecraft:seagrass", 3), (_pickles(2), 1)], 52, 7, SEABED, wet=True, high=2), 1]
                   for color in ("purple", "red", "green", "orange")]
        self.world.rule(name + "_rule", self.world.feature(name, "weighted_random_feature", {"features": gardens}), biomes, "after_surface_pass", spots)

    def _glow_field(self, name, java, placement, biomes, spots) -> None:
        bed = self.scattered(name, [(K + "glow_algae", 23), (K + "glow_coral", 1), (_pickles(3), 1)], 80, 8, SEABED, wet=True, high=2)
        spots["y"] = f"{SURFACE} - {SEA_FLOOR} > 12 ? {SEA_FLOOR} : -999"
        self.world.rule(name + "_rule", bed, biomes, "after_surface_pass", spots)

    def _shell_bed(self, name, java, placement, biomes, spots) -> None:
        shells = [({"name": K + kind, "states": bedrock_state(self.ctx, K + kind, {"shells": str(n)})[1]}, weight) for kind in ("cockle_shells", "scallop_shells", "whelk_shells")
                  for n, weight in ((1, 6), (2, 3), (3, 1))]
        bed = self.scattered(name, shells, 18, 6, ["minecraft:sand", "minecraft:gravel"], more={"randomize_rotation": True})
        self.world.rule(name + "_rule", bed, biomes, "after_surface_pass", spots)

    def _reef(self, name, java, placement, biomes, spots) -> None:
        """Kleine Riffe in den Lagunen: Korallen, Fächer, Seegurken, Leuchtkorallen."""
        kinds = ("tube", "brain", "bubble", "fire", "horn")
        choices = [(f"minecraft:{k}_coral", 7) for k in kinds] + [(f"minecraft:{k}_coral_fan", 5) for k in kinds] + [(f"minecraft:{k}_coral_block", 1) for k in kinds]
        bed = self.scattered(name, choices + [(_pickles(2), 12), (K + "glow_coral", 12)], 28, 5,
                             ["minecraft:sand", "minecraft:gravel", *(f"minecraft:{k}_coral_block" for k in kinds)], wet=True, high=1)
        spots["y"] = f"({SURFACE} - {SEA_FLOOR}) >= 1 && ({SURFACE} - {SEA_FLOOR}) <= 6 ? {SEA_FLOOR} : -999"
        self.world.rule(name + "_rule", bed, biomes, "after_surface_pass", spots)

    # ------------------------------------------------------------------------------------------------ Gewöhnliches Grün für die eigenen Biome
    def plants(self) -> None:
        """Gras, Farn, Büsche und Bäume von Minecraft: In Java erben die eigenen Biome sie von ihren Verwandten, hier brauchen sie eigene Regeln."""
        tall = lambda n: (n, 1)  # noqa: E731
        green = {      # Name -> (Biom, [(Block, Gewicht)], wie oft je Chunk, Versuche, Umkreis)
            "ash_grass": ("ash_fields", [tall("minecraft:deadbush")], 2, 4, 6), "storm_grass": ("storm_coast", [tall("minecraft:short_grass")], 1, 32, 7),
            "primeval_grass": ("primeval_forest", [("minecraft:short_grass", 3), ("minecraft:fern", 1)], 2, 32, 7),
            "primeval_litter": ("primeval_forest", [({"name": "minecraft:leaf_litter", "states": {"growth": n}}, 1) for n in range(4)], 2, 32, 7),
            "primeval_mushrooms": ("primeval_forest", [("minecraft:brown_mushroom", 2), ("minecraft:red_mushroom", 1)], "math.random(0, 1) < 0.25 ? 1 : 0", 20, 7),
            "gorge_grass": ("rock_gorges", [("minecraft:short_grass", 4), ("minecraft:short_dry_grass", 2), ("minecraft:tall_dry_grass", 1)], 5, 32, 7),
            "moor_grass": ("mist_moor", [("minecraft:short_grass", 4), ("minecraft:fern", 1)], 5, 32, 7), "moor_bush": ("mist_moor", [tall("minecraft:deadbush")], 1, 4, 6),
            "moor_mushrooms": ("mist_moor", [("minecraft:brown_mushroom", 1), ("minecraft:red_mushroom", 1)], "math.random(0, 1) < 0.3 ? 1 : 0", 20, 7),
            "moor_orchids": ("mist_moor", [tall("minecraft:blue_orchid")], "math.random(0, 1) < 0.1 ? 1 : 0", 30, 6),
            "meadow_wildflowers": ("royal_meadows", [({"name": "minecraft:wildflowers", "states": {"growth": n}}, 1) for n in range(4)], 1, 48, 7),
            "primeval_bushes": ("primeval_forest", [tall("minecraft:bush")], "math.random(0, 1) < 0.25 ? 1 : 0", 24, 5),
            "primeval_fireflies": ("primeval_forest", [tall("minecraft:firefly_bush")], "math.random(0, 1) < 0.4 ? 1 : 0", 8, 5),
            "ash_dry_grass": ("ash_fields", [("minecraft:short_dry_grass", 1), ("minecraft:tall_dry_grass", 1)], "math.random(0, 1) < 0.33 ? 1 : 0", 64, 6),
        }
        for name, (biome, blocks, count, tries, reach) in green.items():
            one = self.world.block(f"{name}_block", blocks if len(blocks) > 1 else blocks[0][0], GROUND, ["minecraft:air"])
            self.world.rule(name + "_rule", self.world.patch(name, one, tries, reach), where("kaw:" + biome), "final_pass",
                            {"iterations": count, "coordinate_eval_order": "xzy", "x": _uniform(0, 16), "z": _uniform(0, 16), "y": SURFACE})
        # hohes Gras auf den Königsauen (mit seiner oberen Hälfte)
        self.world.rule("meadow_tall_grass_rule", self.world.patch("meadow_tall_grass", self.standing("meadow_tall_grass", [("minecraft:short_grass", 1), (self.block("minecraft:tall_grass"), 2)], GROUND),
                                                                   24, 7), where("kaw:royal_meadows"), "final_pass",
                        {"iterations": 3, "coordinate_eval_order": "xzy", "x": _uniform(0, 16), "z": _uniform(0, 16), "y": SURFACE})
        # Seegurken in den Lagunen
        self.world.rule("coral_coast_pickles_rule", self.scattered("coral_coast_pickles", [(_pickles(n), 5 - n) for n in (1, 2, 3, 4)], 16, 7, SEABED, wet=True, high=2), where("kaw:coral_coast"),
                        "final_pass", {"iterations": 1, "scatter_chance": _one_in(6), "coordinate_eval_order": "xzy", "x": _uniform(0, 16), "z": _uniform(0, 16), "y": SEA_FLOOR})
        # Seerosen und Seegras im Moor, Seegras in den Lagunen
        lily = self.world.block("moor_lily_block", "minecraft:waterlily", WATER, ["minecraft:air"])
        self.world.rule("moor_lily_rule", self.world.patch("moor_lily", lily, 10, 7, 0), where("kaw:mist_moor"), "final_pass",
                        {"iterations": 4, "coordinate_eval_order": "xzy", "x": _uniform(0, 16), "z": _uniform(0, 16), "y": SURFACE})
        for name, biome, tries in (("moor_seagrass", "mist_moor", 24), ("coral_coast_seagrass", "coral_coast", 34)):
            self.world.rule(name + "_rule", self.scattered(name, [("minecraft:seagrass", 1)], tries, 8, SEABED + [K + "peat"], wet=True), where("kaw:" + biome), "final_pass",
                            {"iterations": 1, "coordinate_eval_order": "xzy", "x": _uniform(0, 16), "z": _uniform(0, 16), "y": SEA_FLOOR})
        # Bäume: junge Eichen als Haine und Birken auf den Königsauen, junge Eichen im Urhain
        for name, shape, biome, count in (("meadow_groves", "young_oak", "royal_meadows", "q.noise(v.originx / 200.0, v.originz / 200.0) < 0.5 ? 0 : 3"),
                                          ("meadow_birches", "young_birch", "royal_meadows", "math.random(0, 1) < 0.17 ? 1 : 0"),
                                          ("primeval_oaks", "young_oak", "primeval_forest", 1)):
            path, _n = next((p, v[1]) for p, v in SHAPES.items() if v[0] == shape)
            self.world.rule(name + "_rule", self.grounded(name, self.shape(path, shape, _n), GROUND), where("kaw:" + biome), "surface_pass",
                            {"iterations": count, "coordinate_eval_order": "xzy", "x": _uniform(0, 16), "z": _uniform(0, 16), "y": _only(SURFACE, _level(LEVEL["tree"]))})

    # ------------------------------------------------------------------------------------------------ Das End
    def end(self) -> None:
        """Bedrock erlaubt im End keine eigenen Biome. Darum teilt hier ein Rauschen die äußeren Inseln in die Gegenden der Java-Mod (gleiche Anteile):
        Enderwald und an den Rändern Perlenhain (35 %), Chorusdickicht (25 %), Sternquarzklüfte und Enderpilzwald (je 15 %); 10 % bleiben Minecraft."""
        here = where("the_end")
        for path, region in (("ender_trees", "forest"), ("young_ender_trees", "forest"), ("ender_ferns", "forest"), ("ender_bells", "forest"),
                             ("grove_ender_trees", "grove"), ("grove_young_ender_trees", "grove"), ("ender_bells_meadow", "grove"), ("ender_ferns_sparse", "sparse"),
                             ("star_quartz_spires", "quartz"), ("star_quartz_clusters", "quartz"), ("huge_ender_mushrooms", "fungal"), ("ender_shrooms", "fungal")):
            self.add("end/" + path, here, region)
        self.chorus(here)
        # der Boden: jede Säule einmal, in weichen Flecken – erst nach den Pflanzen, unter Bäumen bleibt der Endstein
        for name, block, cover, region in (("ender_moss", "ender_moss", 0.88, "forest"), ("ender_moss_sparse", "ender_moss", 0.68, "grove"),
                                           ("chorus_moss", "chorus_moss", 0.78, "chorus"), ("ender_mycelium", "ender_mycelium", 0.86, "fungal")):
            one = self.world.feature(f"end_{name}_block", "single_block_feature", {"places_block": K + block, "enforce_placement_rules": False,
                                                                                    "enforce_survivability_rules": False, "may_replace": ["minecraft:end_stone"]})
            edge = round((1 - 2 * cover) * 0.8, 2)
            grid = lambda: {"distribution": "fixed_grid", "extent": [0, 15], "step_size": 1, "grid_offset": 0}  # noqa: E731
            row = self.world.feature(f"end_{name}", "scatter_feature", {"places_feature": one, "distribution": {
                "iterations": 16, "coordinate_eval_order": "zxy", "z": grid(), "x": 0,
                "y": _only(f"{SURFACE} - 1 - v.originy", _region(region), ("", f"q.noise(v.worldx / 12.0, v.worldz / 12.0) > {edge}"))}})
            self.world.rule(f"end_{name}_rule", row, here, "final_pass", {"iterations": f"{OUTER_END} ? 16 : 0", "coordinate_eval_order": "xzy", "x": grid(), "z": 0, "y": 0})

    def chorus(self, biomes: list) -> None:
        """Dichter Chorus: sechs gewachsene Pflanzen als Vorlagen, 5 bis 9 je Chunk."""
        choices = []
        for n in range(6):
            Structure(*_chorus_plant(random.Random(f"chorus {n}"))).write(self.ctx.bp / f"structures/kaw/feature/chorus_{n}.mcstructure")
            self.files += 1
            choices.append([self.world.feature(f"chorus_{n}", "structure_template_feature", {
                "structure_name": f"kaw:feature/chorus_{n}", "adjustment_radius": 0, "facing_direction": "south", "constraints": {}}), 1])
        at = self.world.feature("chorus_at", "scatter_feature", {"places_feature": self.world.feature("chorus_any", "weighted_random_feature", {"features": choices}),
                                                                   "distribution": {"iterations": 1, "x": -CHORUS_REACH, "y": 0, "z": -CHORUS_REACH}})
        self.world.rule("end_dense_chorus_rule", self.grounded("end_dense_chorus", at, END_GROUND), biomes, "surface_pass", {
            "iterations": f"{OUTER_END} ? math.random_integer(5, 9) : 0", "coordinate_eval_order": "xzy", "x": _uniform(0, 16), "z": _uniform(0, 16),
            "y": _only(SURFACE, _region("chorus"))})

    # ------------------------------------------------------------------------------------------------ Die Bäume von Minecraft
    def forests(self) -> None:
        """Eiche, Birke, Fichte … in neuer Gestalt (trees.py). Minecraft baut seine Bäume aus eigenen Features, und ein Paket darf sie unter demselben Namen
        ersetzen: So stehen unsere in allen Wäldern, wo sonst die von Minecraft stünden. (Setzlinge pflegt blocks/saplings.js: Dort achtet das Script auf Häuser.)"""
        for name in [*trees.KINDS, *(n for n in trees.DRESSED if n not in trees.KINDS)]:
            self.templates(name, [(t, *t.merged()) for t in (trees.grow(name, n) for n in range(6))])
        for name in dict.fromkeys([*VANILLA.values(), "pale_oak_giant"]):
            some = self.world.feature(f"{name}_any", "weighted_random_feature", {"features": [[self.world.feature(f"{name}_{n}", "structure_template_feature", {
                "structure_name": f"kaw:feature/{name}_{n}", "adjustment_radius": 0, "facing_direction": "south",
                "constraints": {"block_intersection": {"block_allowlist": WILD}}}), 1] for n in range(6)]})
            self.world.feature(f"{name}_at", "scatter_feature", {"places_feature": some, "distribution": {
                "iterations": 1, "coordinate_eval_order": "xzy", **dict(zip("xyz", self.trees[name]["at"]))}})
        # im Nebelmoor stehen einzelne Blasseichen (Java: mist_moor/pale_oaks, jeder dritte Chunk); die Akazien der Felsschluchten bringt das Merkmal „savanna“ mit
        self.world.rule("mist_moor_pale_oaks_rule", self.grounded("mist_moor_pale_oaks", f"{K}pale_oak_giant_at", GROUND), where("kaw:mist_moor"), "surface_pass", {
            "iterations": 1, "scatter_chance": _one_in(3), "coordinate_eval_order": "xzy", "x": _uniform(0, 16), "z": _uniform(0, 16), "y": _only(SURFACE, _level(LEVEL["tree"]))})
        # unter den Riesenfichten liegt Podsol
        soil = [f"minecraft:{n}" for n in _EARTH] + ["minecraft:farmland"]
        podzol = self.world.block("giant_podzol_block", "minecraft:podzol", replaces=["minecraft:grass_block", "minecraft:dirt", "minecraft:coarse_dirt"])
        below = self.world.feature("giant_podzol_below", "scatter_feature", {"places_feature": podzol, "distribution": {"iterations": 1, "x": 0, "y": -1, "z": 0}})
        self.world.feature("giant_podzol", "scatter_feature", {"places_feature": self.grounded("giant_podzol_spot", below, soil), "distribution": {
            "iterations": 60, "coordinate_eval_order": "xzy", "x": _triangle(-4, 5), "y": 0, "z": _triangle(-4, 5)}})
        for java, name in VANILLA.items():
            tree = {"feature_to_snap": f"{K}{name}_at", "vertical_search_range": 2, "surface": "floor", "allow_air_placement": True,
                    "allow_underwater_placement": java == "swamp_tree", "allowed_surface_blocks": soil}
            kind = "snap_to_surface_feature"
            if name in ("spruce_giant", "pine_giant"):
                tree = {"early_out": "first_failure", "features": [self.world.feature(f"{name}_stands", kind, tree), f"{K}giant_podzol"]}
                kind = "aggregate_feature"
            self.ctx.write("bp", f"features/{java}_feature.json", {"format_version": "1.21.40", f"minecraft:{kind}": {
                "description": {"identifier": f"minecraft:{java}_feature"}, **tree}})

    # ------------------------------------------------------------------------------------------------ Alles zusammen
    def run(self) -> None:
        for biome in OWN:
            steps = self.ctx.data("worldgen/biome")[biome]["features"]
            for path in (f.split(":")[1] for step in steps for f in ([step] if isinstance(step, str) else step) if f.startswith(MOD + ":overworld/")):
                self.add(path, where("kaw:" + biome))
        for path, biomes in STANDARD.items():
            self.add(_ + path, where(*biomes.split()))
        self.plants()
        NewLands(self).run()
        self.end()
        for path, name in SAPLINGS.items():
            self.ready.append(self.shape(path, name, 6))
        self.forests()
        ready = self.world.feature("bereit", "aggregate_feature", {"features": self.ready})
        self.world.rule("bereit_rule", ready, [{"test": "has_biome_tag", "operator": "==", "value": "kaw_nirgends"}], "surface_pass", {"iterations": 0, "x": 0, "y": 0, "z": 0})
        self.ctx.report(f"{len(self.kinds)} Formen in {self.files} Vorlagen")


def _only(y: str, *conditions) -> str:
    """Diese Höhe, wenn alles zutrifft – sonst weit unter der Welt. Eine Bedingung: (Zwischenwerte „t.x = …;“, Ausdruck)."""
    conditions = [c for c in conditions if c]
    if not conditions:
        return y
    before, test = "".join(b for b, _ in conditions), " && ".join(f"({c})" for _, c in conditions)
    return f"{before}return {test} ? ({y}) : -999;" if before else f"{test} ? ({y}) : -999"


def _level(flat: tuple | None, dry=False) -> tuple | None:
    """Das Gelände ist eben genug: (so viel darf es ringsum steigen, so viel fallen, in dieser Entfernung); `dry`: und nirgends steht Wasser.
    (Das Höhenfilter-Feature von Bedrock hält eigene Blöcke für Luft und taugt darum in eigenen Biomen nicht.)"""
    if not flat:
        return None
    up, down, reach = flat
    sides = "".join(f"t.{n} = q.heightmap(v.worldx + {dx}, v.worldz + {dz}) - t.h; " for n, dx, dz in (("a", reach, 0), ("b", -reach, 0), ("c", 0, reach), ("d", 0, -reach)))
    test = f"math.max(math.max(t.a, t.b), math.max(t.c, t.d)) <= {up} && math.min(math.min(t.a, t.b), math.min(t.c, t.d)) >= {-down}"
    if dry:
        test += "".join(f" && q.heightmap(v.worldx + {dx}, v.worldz + {dz}) <= q.above_top_solid(v.worldx + {dx}, v.worldz + {dz})" for dx, dz in ((reach, 0), (-reach, 0), (0, reach), (0, -reach)))
    return f"t.h = {SURFACE}; {sides}", test


def _region(name: str | None) -> tuple | None:
    """Liegt die Stelle in dieser Gegend des End? Die Grenzen folgen dem Rauschen, nicht den Chunks."""
    if not name:
        return None
    ender, chorus = "t.n > 0.22", "t.n < -0.39"
    rest = f"!({ender}) && !({chorus})"
    quartz = f"{rest} && t.m > 0.19"
    here = {"forest": f"{ender} && !t.e", "grove": f"{ender} && t.e", "chorus": chorus, "quartz": quartz, "fungal": f"{rest} && t.m < -0.2",
            "sparse": f"({ender} && t.e) || {chorus} || ({quartz})"}[name]
    before = "t.n = q.noise(v.worldx / 900.0, v.worldz / 900.0); "
    if "t.m" in here:
        before += "t.m = q.noise(v.worldx / 900.0 + 37.5, v.worldz / 900.0 + 91.3); "
    if "t.e" in here:      # am Rand einer Insel fällt der Boden in der Nähe ab
        before += "t.e = " + " || ".join(f"q.heightmap(v.worldx + {dx}, v.worldz + {dz}) < 50" for dx, dz in ((14, 0), (-14, 0), (0, 14), (0, -14))) + "; "
    return before, here


#: Wie weit ein Chorus sich höchstens vom Stamm entfernt
CHORUS_REACH = 5


def _chorus_plant(dice: random.Random) -> tuple:
    """Ein gewachsener Chorus: ein Stängel, der sich bis zu viermal verzweigt; an jedem Ende eine verblühte Knospe. -> (Blöcke, Palette)"""
    sides, r = ((1, 0), (0, 1), (-1, 0), (0, -1)), CHORUS_REACH
    stems, buds = {(0, 0, 0)}, set()

    def free(x, y, z, came=None):
        around = [(x + dx, y, z + dz) for dx, dz in sides] + [(x, y + 1, z)]
        return max(abs(x), abs(z)) <= r and not any(p in stems or p in buds for p in [(x, y, z), *(p for p in around if p != came)])

    def grow(x, y, z, depth):
        for _step in range(dice.randint(1, 4) + (depth == 0)):
            if not free(x, y + 1, z, (x, y, z)):
                break
            y += 1
            stems.add((x, y, z))
        arms = 0
        if depth < 4:
            for dx, dz in dice.sample(sides, dice.randint(0, 3) + (depth == 0)):
                at = (x + dx, y, z + dz)
                if free(*at, (x, y, z)) and (at[0], y - 1, at[2]) not in stems:
                    stems.add(at)
                    grow(*at, depth + 1)
                    arms += 1
        if not arms:
            stems.discard((x, y, z))
            buds.add((x, y, z))

    grow(0, 0, 0, 0)
    high = max(y for _x, y, _z in stems | buds) + 1
    blocks, palette = np.full((2 * r + 1, high, 2 * r + 1), -1, np.int32), {}
    for x, y, z in stems | buds:
        if (x, y, z) in buds:
            key = ("minecraft:chorus_flower", (("age", 5),))
        else:
            near = {"west": (x - 1, y, z), "east": (x + 1, y, z), "north": (x, y, z - 1), "south": (x, y, z + 1), "up": (x, y + 1, z), "down": (x, y - 1, z)}
            key = ("minecraft:chorus_plant", tuple((f"minecraft:connection_{side}", at in stems or at in buds or (side == "down" and y == 0))
                                                   for side, at in sorted(near.items())))
        blocks[x + r, y, z + r] = palette.setdefault(key, len(palette))
    return blocks, list(palette)


def _banded(n: int, sample, corner: tuple, cells: np.ndarray) -> tuple:
    """Die Nadeln im Tafelland in den Farben seiner Schichten. (In Java wechseln Orange und Weiß in gleichen Ringen: Das sah aus wie ein Leitkegel.)"""
    dice, bands, palette = random.Random(f"bands {n}"), [], sample.data["palette"]
    while len(bands) < cells.shape[1]:
        color = dice.choices(("terracotta", "orange_terracotta", "brown_terracotta", "red_terracotta", "yellow_terracotta", "light_gray_terracotta"), (8, 4, 2, 2, 1, 1))[0]
        if not bands or bands[-1] != color:
            bands += [color] * dice.choice((1, 1, 2, 3))
    blocks = {(int(x + corner[0]), int(y + corner[1]), int(z + corner[2])): f"minecraft:{bands[y]}" if palette[cells[x, y, z]].endswith("_terracotta") else palette[cells[x, y, z]]
              for x, y, z in np.argwhere(cells >= 0)}
    painted = trees.Tree(f"banded_{n}", blocks)
    return painted, *painted.merged()


def _loose(sample, corner: tuple, cells: np.ndarray) -> int:
    """Wie viele Blöcke hängen nicht (auch nicht über Eck) mit dem zusammen, was am Boden steht?"""
    air = [i for i, state in enumerate(sample.data["palette"]) if state.startswith("minecraft:air")]
    full = (cells >= 0) & ~np.isin(cells, air)
    joined = np.zeros(np.add(full.shape, 2), bool)
    whole = np.pad(full, 1)
    foot = max(0, 1 - corner[1]) + 1
    joined[:, :foot + 1] = whole[:, :foot + 1]
    while True:
        wide = joined.copy()
        for axis in range(3):
            wide |= np.roll(wide, 1, axis) | np.roll(wide, -1, axis)
        wide &= whole
        if (wide == joined).all():
            return int(whole.sum() - joined.sum())
        joined = wide


def _pickles(n: int) -> dict:
    return {"name": "minecraft:sea_pickle", "states": {"cluster_count": n - 1, "dead_bit": False}}
