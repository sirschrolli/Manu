"""Wo Bauwerke stehen: aus den Platzierungsregeln der Java-Mod (worldgen/structure_set, worldgen/structure, Biom-Merkmale) wird je Welt und Biom
eine Losliste für `scripts/world/plan.js`.

In Java liegt jede Art auf ihrem eigenen Raster, und ein Wächter (StructureSpacing) hält sie auseinander. Auf Bedrock teilen sich alle Arten ein
Raster aus Feldern von 256 Blöcken: höchstens ein Bauwerk je Feld, immer ganz darin – so steht nie eines im anderen, und niemand muss Nachbarn
fragen. Wie oft ein Feld bebaut ist und womit, folgt dem, was in Java wirklich steht (gezählt: dichte.py)."""
from __future__ import annotations

import json

from .common import MOD
from .dichte import Density
from .worldbiomes import NAMES

#: Kantenlänge eines Feldes
CELL = 256
_OCEAN = ["frozen_ocean", "ocean", "cold_ocean", "lukewarm_ocean", "warm_ocean"]
_DEEP = ["deep_frozen_ocean", "deep_cold_ocean", "deep_ocean", "deep_lukewarm_ocean"]
_JUNGLE, _BADLANDS = ["bamboo_jungle", "jungle", "sparse_jungle"], ["badlands", "eroded_badlands", "wooded_badlands"]
_TAIGA = ["taiga", "snowy_taiga", "old_growth_pine_taiga", "old_growth_spruce_taiga"]
_FOREST = ["forest", "flower_forest", "birch_forest", "old_growth_birch_forest", "dappled_forest", "dark_forest", "pale_garden", "grove"]
_SAVANNA = ["savanna", "savanna_plateau", "windswept_savanna"]
_NETHER = ["nether_wastes", "soul_sand_valley", "crimson_forest", "warped_forest", "basalt_deltas"]
#: Biom-Merkmale von Minecraft (samt den eigenen Biomen, die die Mod dort einträgt)
VANILLA = {
    "is_badlands": _BADLANDS, "is_beach": ["kaw:coral_coast", "beach", "snowy_beach"], "is_deep_ocean": _DEEP, "is_ocean": _OCEAN + _DEEP,
    "is_forest": ["kaw:primeval_forest", *_FOREST], "is_jungle": _JUNGLE, "is_taiga": _TAIGA, "is_savanna": ["kaw:rock_gorges", *_SAVANNA],
    "is_nether": _NETHER,
    "is_overworld": [*(f"kaw:{n}" for n in ("ash_fields", "frost_peaks", "storm_coast", "primeval_forest", "rock_gorges", "coral_coast", "royal_meadows",
                                            "mist_moor", "dragon_graveyard", "wisteria_vale")),
                     "mushroom_fields", *_OCEAN, *_DEEP, "stony_shore", "swamp", "mangrove_swamp", "snowy_slopes", "snowy_plains", "snowy_beach",
                     "windswept_gravelly_hills", "windswept_hills", "windswept_forest", *_TAIGA, "plains", "meadow", "beach", *_FOREST, *_SAVANNA, *_JUNGLE,
                     *_BADLANDS, "desert", "jagged_peaks", "stony_peaks", "frozen_river", "river", "ice_spikes", "sunflower_plains", "cherry_grove",
                     "frozen_peaks", "dripstone_caves", "lush_caves", "sulfur_caves", "deep_dark"],
}
#: Was mit der Seeseite zum Wasser zeigen muss: Das kann der Weltgenerator nicht, der Bauhof stellt es an die Wasserkante – an Stränden und Küsten
SHORE, STRAND = ("pirate_bay", "smuggler_cove"), ("beach", "coast")
#: So oft wird in einem Feld mit Strand eine Bucht versucht, je Art. (In Java steht auf 256 km² eine Schmugglerbucht oder zwei, eine Piratenbucht auf tausend: Der Strand ist fast
#: überall zu schmal. Je Quadratkilometer Strand zu rechnen, führte bei einem so schmalen Streifen zu nichts; darum eine auf etwa zwanzig Quadratkilometer Land und Meer.)
COVES = {"smuggler_cove": 0.03, "pirate_bay": 0.02}
#: Tief im Fels: Sie stören niemanden an der Oberfläche und haben ihr eigenes Los; dazu die Höhe ihres Bodens (von, bis), wie in Java
DEEP = {"brood_grotto": (-48, -9), "dwarf_hall": (-52, -15), "troll_den": (-36, -3), "trial_arena": (-40, -20), "silent_cathedral": (-43, -34),
        "crystal_grotto": (-30, 10), "forgotten_vault": (-30, 10)}
#: Was es nur einmal gibt oder nach eigenen Regeln steht, würfelt nicht mit
ALONE = {"dragon_lairs", "realm_castles", "realm_towers", "seal_circle", "sunken_atoll", "kraken_maw", "shadow_citadel", "void_throne", "world_eater_hoard",
         *(f"{e}_dragon_lair" for e in ("fire", "ice", "lightning", "nature", "earth", "water"))}


#: Was in Java an die Stelle von Bauwerken Minecrafts tritt (deren Raster überschreibt die Mod): Art -> Lose je Feld
INSTEAD = {"starwatch": 256 / 30 ** 2, "ash_forge": 256 / 40 ** 2 * 0.4, "hortfeste": 256 / 40 ** 2 * 0.6, "lost_gate": 256 / 40 ** 2, "giant_bones": 0.6}
#: Lichtungen des Feenreichs: Abstand ihres Rasters in Chunks
CLEARINGS = {"mondhain": 32, "mystik_stage": 36, "moonstone_quarry": 32}
#: Ebenso die Burgruinen der Oberwelt: Abstand ihres Rasters in Chunks, Biome (Merkmal „has_castle_ruins“)
RUINS = {"castle_ruin": (58, ["minecraft:plains", "minecraft:sunflower_plains", "minecraft:meadow", f"{MOD}:royal_meadows", "#minecraft:is_forest", "#minecraft:is_taiga"])}


class Rules:
    def __init__(self, ctx, sites: dict):
        self.ctx, self.sites = ctx, sites
        self.sets, self.structures = ctx.data("worldgen/structure_set"), ctx.data("worldgen/structure")
        self.tags = ctx.data("tags/worldgen/biome")

    def biomes(self, value) -> list:
        """Alle Biome, die ein Eintrag meint, mit Namen von Bedrock."""
        if isinstance(value, list):
            return list(dict.fromkeys(b for v in value for b in self.biomes(v)))
        if isinstance(value, dict):
            value = value["id"]
        if value.startswith("#"):
            space, _, name = value[1:].partition(":")
            if space == MOD:
                return self.biomes(self.tags[name]["values"])
            if space == "minecraft":
                return [_name(b) for b in VANILLA[name]]
            return []               # (Merkmale anderer Mods, in Java freiwillig)
        return [_name(value)]

    def lots(self):
        """[(Art, Biom, Lose je Feld)] – aus allen Rastern, bei gemischten Rastern nach Gewicht geteilt. (Wie oft wirklich etwas steht: dichte.py)"""
        out = []
        for name, entry in self.sets.items():
            place = entry["placement"]
            if name in ALONE:
                continue
            if name == "fallen_star":
                each = 0.02         # (Ringe wie die Festungen: drei im ersten, zwischen 1.300 und 2.800 Blöcken)
            else:
                each = CELL ** 2 / 256 * place.get("frequency", 1) / place["spacing"] ** 2
            kinds = []
            for s in entry["structures"]:
                kind = s["structure"].split(":")[1]
                if kind not in self.sites:
                    self.ctx.warn(f"Bauwerk ohne Muster: {kind}")
                    continue
                kinds.append((kind, s["weight"], self.biomes(self.structures[kind]["biomes"])))
            for biome in dict.fromkeys(b for k in kinds for b in k[2]):
                here = [(k, w) for k, w, list_ in kinds if biome in list_]
                total = sum(w for _, w in here)
                out += [(k, biome, each * w / total) for k, w in here]
        for kind, each in INSTEAD.items():
            if kind in self.sites:
                out += [(kind, biome, each) for biome in self.biomes(self.structures[kind]["biomes"])]
        # die großen Lichtungen des Feenreichs sind in Java Merkmale der Landschaft mit eigenem Raster
        for kind, spacing in CLEARINGS.items():
            if kind in self.sites:
                biomes = [b for b, j in self.ctx.data("worldgen/biome").items() if f"{MOD}:fae/{kind}" in str(j.get("features"))]
                out += [(kind, f"{MOD}:{b}", CELL ** 2 / 256 / spacing ** 2) for b in biomes]
        for kind, (spacing, biomes) in RUINS.items():
            if kind in self.sites:
                out += [(kind, biome, CELL ** 2 / 256 / spacing ** 2) for biome in self.biomes(biomes)]
        return out

    def table(self) -> dict:
        """{Welt: {"biomes": {Biom: [Wahrscheinlichkeit, [Art, Gewicht, …]]}, "deep": {…}, "shore": {…}}}"""
        density = Density(self)
        out: dict = {world: {"biomes": density.chances(world), "deep": {}, "shore": {}} for world in ("nether", "end", "shadow", "fae", "void", "abyss", "urmeer")}
        # (was der Generator setzt, steht in seiner eigenen Tabelle, puzzle.py; hier bleiben davon die Landschaften, nach denen climate.js fragt)
        found: dict = {"biomes": {}, "deep": {}, "shore": {}}
        for kind, biome, each in self.lots():
            layer = "deep" if kind in DEEP else "shore" if kind in SHORE else "biomes"
            if self.sites[kind]["world"] != "overworld" or biome.startswith(f"{MOD}:urmeer_") or (layer == "shore" and not biome.endswith(STRAND)):
                continue
            row = found[layer].setdefault(biome, [sum(COVES.values()) if layer == "shore" else 1, []])
            row[1] += [kind, round(COVES[kind] * 1000) if layer == "shore" else max(1, round(each * 1000))]
        return {"overworld": found, **out}

    def homes(self) -> dict:
        """{Art: [Biome]} – für die Suche nach dem nächsten Bauwerk einer Art, samt allem, was nach eigenen Regeln steht."""
        out: dict = {}
        for kind, biome, _ in self.lots():
            out.setdefault(kind, []).append(biome)
        for name in sorted(ALONE - {"dragon_lairs", "realm_towers"}):
            entry = self.sets[name]
            place, kind = entry["placement"], entry["structures"][0]["structure"].split(":")[1]
            out[kind] = self.biomes(place.get("biomes") or self.structures[kind]["biomes"])
        return out

    def alone(self) -> dict:
        """{Art: [Mindestabstand, Höchstabstand vom Ursprung, Javas Salz]}"""
        return {self.sets[n]["structures"][0]["structure"].split(":")[1]: [self.sets[n]["placement"][key] for key in ("min_distance", "max_distance", "salt")]
                for n in sorted(ALONE - {"dragon_lairs", "realm_towers"})}


def write(ctx, sites: dict) -> Rules:
    rules = Rules(ctx, sites)
    density = Density(rules)
    out = {"worlds": rules.table(), "homes": rules.homes(), "alone": rules.alone(), "depths": DEEP, "apart": {**density.apart("nether"), **density.apart("end")}}
    ctx.write("bp", "scripts/world/generated/rules.js", "// Umgewandelt aus der Java-Mod (tools/kaw/siterules.py) – nicht von Hand ändern.\n"
              f"export const RULES = {json.dumps(out, separators=(',', ':'))};\n")
    return rules


def _name(java: str) -> str:
    space, _, name = java.rpartition(":")
    return f"{MOD}:{name}" if space in ("kaw", MOD) else "minecraft:" + NAMES.get(name, name)
