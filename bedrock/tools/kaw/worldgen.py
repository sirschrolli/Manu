"""Was in der Oberwelt, im Nether und im End wächst und im Gestein steckt: Erze, Blumen, wilde Feldfrüchte, Kristalle, eigene Biome.

Quelle sind die Dateien der Java-Mod (worldgen/feature, worldgen/placed_feature, neoforge/biome_modifier). Bedrock teilt anders auf: Ein „feature“
sagt, was gesetzt wird, eine „feature_rule“, in welchem Biom, wie oft und wo im Chunk. Die Zahlen sind dieselben wie in Java."""
from __future__ import annotations

import re

from . import blockbehaviour, dazu_erze, worldbiomes
from .blockstates import bedrock_state
from .common import MOD
from .worldbiomes import where

FORMAT = "1.21.40"
#: Gestein, in dem Erze stecken (Merkmale von Java -> Blöcke)
ROCKS = {
    "minecraft:stone_ore_replaceables": ["minecraft:stone", "minecraft:granite", "minecraft:diorite", "minecraft:andesite"],
    "minecraft:deepslate_ore_replaceables": ["minecraft:deepslate"],
}
#: So viele Blöcke setzt eine Ader dieser Größe im Schnitt (mit dem Verfahren von Java 6.000-mal nachgerechnet; auf dem Server ebenso gezählt)
VEINS = {3: 0.45, 4: 1.99, 5: 3.15}
#: Worauf die Blumen und Feldfrüchte wild wachsen
SOIL = ["minecraft:grass_block", "minecraft:dirt", "minecraft:coarse_dirt", "minecraft:dirt_with_roots", "minecraft:podzol", "minecraft:mycelium",
        "minecraft:moss_block", "minecraft:mud"]
SOILS = {"fire_lily": SOIL + ["minecraft:sand", "minecraft:red_sand", f"{MOD}:ash_block", f"{MOD}:cinder_soil", f"{MOD}:volcanic_rock"],
         "frost_flower": SOIL + ["minecraft:snow", f"{MOD}:frozen_soil"], "float_berry_bush": ["minecraft:end_stone", f"{MOD}:ender_moss"],
         "pearl_onion_bush": ["minecraft:end_stone", f"{MOD}:ender_moss"], "rice": SOIL + ["minecraft:clay", "minecraft:sand", "minecraft:gravel", f"{MOD}:peat"],
         "ember_peppers": ["minecraft:soul_soil", "minecraft:soul_sand"], "fire_fig_bush": ["minecraft:netherrack", "minecraft:crimson_nylium", "minecraft:warped_nylium"],
         "ash_leek_bush": ["minecraft:soul_soil", "minecraft:soul_sand", "minecraft:netherrack", "minecraft:basalt", "minecraft:blackstone"]}
#: Biome der eigenen Welten: die bekommen ihre Pflanzen dort, wo die Welten gebaut werden
ELSEWHERE = ("shadow", "glimmer", "soul_marsh", "void_", "abyss_", "urmeer_", "fae_", "thornwild", "pearl_grove")
#: Das End der äußeren Inseln: weiter als 900 Blöcke von der Mitte
OUTER_END = "(v.originx * v.originx + v.originz * v.originz) > 810000"


class World:
    def __init__(self, ctx):
        self.ctx, self.features, self.rules = ctx, 0, 0
        self.placed = ctx.data("worldgen/placed_feature")
        self.java = ctx.data("worldgen/feature")

    # ------------------------------------------------------------------------------------------------ Schreiben
    def feature(self, name: str, kind: str, body: dict, version=FORMAT) -> str:
        """Schreibt ein Feature und gibt seine Kennung zurück."""
        full = f"{MOD}:{name}"
        self.ctx.write("bp", f"features/{name}.json", {"format_version": version, f"minecraft:{kind}": {"description": {"identifier": full}, **body}})
        self.features += 1
        return full

    def rule(self, name: str, places: str, biomes: list, step: str, distribution: dict) -> None:
        """Eine Regel. Kommt in ihren Biomen auch eines mit eigenem Boden vor (OWN_GROUND), bekommt dieses eine eigene Fassung, die nach der Höhe anders fragt."""
        ours, rest = [], biomes
        if "q.heightmap(" in str(distribution):
            choices = biomes[0]["any_of"] if len(biomes) == 1 and "any_of" in biomes[0] else biomes
            ours = [c for c in choices if str(c.get("value", "")).removeprefix("kaw_") in OWN_GROUND]
            rest = [c for c in choices if c not in ours]
        for part, end, spots in ((rest, "", distribution), (ours, "_own" if rest else "", own_ground(distribution))):
            if not part:
                continue
            full = name + end
            self.ctx.write("bp", f"feature_rules/{full}.json", {"format_version": FORMAT, "minecraft:feature_rules": {
                "description": {"identifier": f"{MOD}:{full}", "places_feature": places},
                "conditions": {"placement_pass": step, "minecraft:biome_filter": part if len(part) == 1 or part is biomes else [{"any_of": part}]}, "distribution": spots}})
            self.rules += 1

    def block(self, name: str, blocks, on=None, replaces=None, above=None, **more) -> str:
        """Ein einzelner Block, der auf einem bestimmten Boden steht. `blocks`: Kennung oder [(Block, Gewicht) …]."""
        if isinstance(blocks, list):
            blocks = [{"block": b, "weight": w} for b, w in blocks]
        body = {"places_block": blocks, "enforce_placement_rules": False, "enforce_survivability_rules": False, "may_replace": replaces or ["minecraft:air"], **more}
        if on or above:
            body["may_attach_to"] = {**({"bottom": on} if on else {}), **({"top": above} if above else {})}
        return self.feature(name, "single_block_feature", body)

    def patch(self, name: str, places: str, tries: int, spread: int, high: int = 2) -> str:
        """Ein Grüppchen rund um eine Stelle, zur Mitte hin dichter (wie OffsetPlacement.ofTriangle)."""
        return self.feature(name, "scatter_feature", {"places_feature": places, "distribution": {
            "iterations": tries, "coordinate_eval_order": "xzy", "x": _triangle(-spread, spread), "z": _triangle(-spread, spread), "y": _triangle(-high, high) if high else 0}})

    # ------------------------------------------------------------------------------------------------ Erze
    def ore(self, name: str, biomes: list, only: str | None = None, step="underground_pass") -> None:
        java, placement = self.java[name], {p["type"].split(":")[1]: p for p in self.placed[name]["placement"]}
        rules = []
        for target in java["targets"]:
            wanted = target["target"]
            rocks = ROCKS[wanted["tag"]] if "tag" in wanted else [wanted["block"]]
            state = target["state"] if isinstance(target["state"], str) else target["state"]["Name"]
            rules.append({"places_block": state, "may_replace": rocks})
        vein = self.feature(name, "ore_feature", {"count": java["size"], "replace_rules": rules})
        hidden = java.get("discard_chance_on_air_exposure", 0)
        if hidden:
            # Java lässt an Höhlenwänden einen Teil der Erze weg. Hier: So viele Adern liegen ganz verborgen im Gestein.
            singles = [self.feature(f"{name}_hidden_{i}", "single_block_feature", {
                "places_block": r["places_block"], "enforce_placement_rules": False, "enforce_survivability_rules": False, "may_replace": r["may_replace"],
                "may_not_attach_to": {"all": ["minecraft:air", "minecraft:water", "minecraft:lava"]}}) for i, r in enumerate(rules)]
            both = singles[0] if len(singles) == 1 else self.feature(f"{name}_hidden", "aggregate_feature", {"features": singles})
            wanted = VEINS[java["size"]]
            tries = 1 if wanted < 1 else round(wanted / 0.85)      # ein Teil der Versuche trifft denselben Block
            deep = self.feature(f"{name}_hidden_vein", "scatter_feature", {"places_feature": both, "distribution": {
                "iterations": tries, "scatter_chance": min(100, round(wanted / (tries * (0.85 if tries > 1 else 1)) * 100)),
                **{axis: _uniform(-1, 1) for axis in "xyz"}}})
            vein = self.feature(f"{name}_mixed", "weighted_random_feature", {"features": [[vein, round((1 - hidden) * 100)], [deep, round(hidden * 100)]]})
        height = placement["height_range"]["height"]
        low, high = height["min_inclusive"]["absolute"], height["max_inclusive"]["absolute"]
        count = placement["count"]["count"]
        self.rule(name + "_rule", vein, biomes, step, {
            "iterations": f"{only} ? {count} : 0" if only else count, "coordinate_eval_order": "xzy", "x": _uniform(0, 16), "z": _uniform(0, 16),
            "y": _triangle(low, high) if height["type"].endswith("trapezoid") else _uniform(low, high)})

    def ores(self) -> None:
        for name in ("ore_carbon", "ore_gemstone", "ore_konterit", "ore_aetherit", "ore_draconium", "ore_wyvernit", "ore_mithril", "ore_rock_salt", *dazu_erze.VEINS):
            biomes = self.biomes_of(name)
            self.ore(name, where(*([biomes] if isinstance(biomes, str) else biomes)))
        self.ore("ore_echo_crystal", where("deep_dark"))
        self.ore("ore_fire_opal", where("nether"))
        self.ore("ore_phasit", where("the_end"), OUTER_END)

    def biomes_of(self, name: str):
        """Wo die Java-Mod ein Feature einsetzt (Biom-Modifikator): ein Merkmal oder eine Liste."""
        return self.ctx.data("neoforge/biome_modifier")["add_" + name]["biomes"]

    # ------------------------------------------------------------------------------------------------ Blumen, Feldfrüchte, Kristalle
    def flowers(self) -> None:
        for flower in ("lavender", "garden_rose", "fire_lily", "frost_flower", "moonflower"):
            name = f"flower_{flower}"
            p = self.placed[name]["placement"]
            one = self.block(name + "_block", f"{MOD}:{flower}", SOILS.get(flower, SOIL), ["minecraft:air", "minecraft:snow_layer"])
            self.rule(name + "_rule", self.patch(name, one, p[4]["count"], p[5]["x"]["max"]), where(self.biomes_of(name)), "after_surface_pass",
                      {"iterations": 1, "scatter_chance": _one_in(p[0]["chance"]), "coordinate_eval_order": "xzy",
                       "x": _uniform(0, 16), "z": _uniform(0, 16), "y": SURFACE})

    def crops(self) -> None:
        """Wilde Feldfrüchte: halb oder ganz reif."""
        for name, java in self.java.items():
            if not name.startswith("wild_"):
                continue
            biomes = self.biomes_of(name)
            biomes = [b for b in ([biomes] if isinstance(biomes, str) else biomes) if not b.split(":")[1].startswith(ELSEWHERE)]
            if not biomes:
                continue
            p = self.placed[name]["placement"]
            kinds = {q["type"].split(":")[1]: q for q in p}
            plant, ages = java["to_place"]["source"]["id"], java["to_place"]["values"]
            low, high = ages["min_inclusive"], ages["max_inclusive"]
            block = plant.split(":")[1]
            blocks = []
            for age in range(low, high + 1):
                full, states = bedrock_state(self.ctx, plant, {"age": str(age)})
                blocks.append(({"name": full, "states": states}, 1))
            tries = next(q["count"] for q in reversed(p) if q["type"].endswith(":count"))
            spread = kinds["offset"]["x"]["max"]
            nether = "count_on_every_layer" in kinds
            shallow = block == "rice"
            one = self.block(name + "_block", blocks, SOILS.get(block, SOIL), ["minecraft:water"] if shallow else ["minecraft:air", "minecraft:snow_layer"],
                             above=["minecraft:air"] if shallow else None)
            group = self.patch(name, one, tries, spread, 1 if shallow else 2)
            spots = {"scatter_chance": _one_in(kinds["rarity_filter"]["chance"]), "coordinate_eval_order": "xzy",
                     "x": _uniform(0, 16), "z": _uniform(0, 16)}
            if nether:      # auf jeder Ebene der Unterwelt: von mehreren Höhen aus nach dem Boden suchen (jede vierte findet einen; mit fünf Versuchen so viele wie in Java)
                snap = self.feature(name + "_floor", "snap_to_surface_feature", {
                    "feature_to_snap": group, "vertical_search_range": 20, "surface": "floor", "allow_air_placement": True, "allow_underwater_placement": False})
                self.rule(name + "_rule", snap, where(*biomes), "after_surface_pass", {"iterations": 5, **spots, "y": _uniform(34, 118)})
                continue
            if "the_end" in {worldbiomes.bedrock_biome(b).split(":")[1] for b in biomes}:
                self.rule(name + "_rule", group, where("the_end"), "after_surface_pass", {"iterations": f"{OUTER_END} ? 1 : 0", **spots, "y": SURFACE})
                continue
            self.rule(name + "_rule", group, where(*biomes), "after_surface_pass", {"iterations": 1, **spots, "y": SEA_FLOOR if shallow else SURFACE})

    def crystals(self) -> None:
        """Herz- und Manakristalle auf Höhlenböden: in jedem sechsten Chunk ein Versuch – Herzkristalle sind nie sicher."""
        for name in ("heart_crystals", "mana_crystals"):
            p = {q["type"].split(":")[1]: q for q in self.placed[name]["placement"]}
            one = self.block(name + "_block", self.java[name]["crystal"], ["minecraft:stone", "minecraft:deepslate", "minecraft:granite", "minecraft:diorite", "minecraft:andesite",
                                                       "minecraft:tuff", "minecraft:dirt", "minecraft:gravel", "minecraft:dripstone_block", "minecraft:moss_block",
                                                       "minecraft:calcite", "minecraft:smooth_basalt", "minecraft:clay"])
            snap = self.feature(name, "snap_to_surface_feature", {"feature_to_snap": one, "vertical_search_range": self.java[name]["search"], "surface": "floor",
                                                                   "allow_air_placement": True, "allow_underwater_placement": False})
            height = p["height_range"]["height"]
            self.rule(name + "_rule", snap, where("overworld"), "after_surface_pass", {
                "iterations": 1, "scatter_chance": _one_in(p["rarity_filter"]["chance"]), "coordinate_eval_order": "xzy",
                "x": _uniform(0, 16), "z": _uniform(0, 16), "y": _uniform(height["min_inclusive"]["absolute"], height["max_inclusive"]["absolute"])})


#: Der erste freie Block über dem Gelände (über dem Wasser) – und über dem Grund (unter dem Wasser)
SURFACE = "q.heightmap(v.worldx, v.worldz)"
#: Landschaften, deren Boden aus unseren Blöcken besteht. „q.heightmap“ zählt eigene Blöcke nicht mit und liegt dort bis zu siebzehn Blöcke zu tief (gemessen auf 1.26.71);
#: „q.above_top_solid“ zählt sie. Nur stimmt diese, sobald etwas gesetzt ist, an der gespiegelten Stelle des Chunks nicht mehr – darum gilt sie nur hier.
OWN_GROUND = {"ash_fields", "frost_peaks", "storm_coast", "dragon_graveyard"}


def own_ground(value):
    """Alle Fragen nach der Höhe in einer Angabe so stellen, dass auch unser Boden zählt."""
    if isinstance(value, dict):
        return {k: own_ground(v) for k, v in value.items()}
    if isinstance(value, str):
        return re.sub(r"(?<!math\.max\()q\.heightmap\(([^()]*)\)", r"math.max(q.heightmap(\1), q.above_top_solid(\1))", value)
    return value


SEA_FLOOR = "q.above_top_solid(v.worldx, v.worldz)"


def _one_in(n: int) -> float:
    """Einmal in n Fällen, in Prozent. (Als Bruch geschrieben hängt der nächste Würfel daran: Bei „1 von 4“ käme aus vier Spielarten immer die erste.)"""
    return round(100 / n, 3)


def _uniform(low, high) -> dict:
    return {"distribution": "uniform", "extent": [low, high]}


def _triangle(low, high) -> dict:
    return {"distribution": "triangle", "extent": [low, high]}


def run(ctx) -> None:
    world = World(ctx)
    world.ores()
    world.flowers()
    world.crops()
    world.crystals()
    worldbiomes.write(ctx)
    from . import flora
    from .landscape import Landscape
    land = Landscape(world)
    land.run()
    blockbehaviour.write(ctx, land.trees)
    flora.write(ctx, land)
    ctx.report(f"{world.features} Features, {world.rules} Regeln")
