"""Wo welche eigene Art von selbst erscheint: bp/spawn_rules/*.json und die Nachprüfung im Script (scripts/data/spawns.js, mobs/arrival.js).

Welche Art in welchem Biom, mit welchem Gewicht und in welchem Rudel, steht in der Java-Mod (worldgen/biome, neoforge/biome_modifier) und wird hier
gelesen. Die Bedingungen – Boden, Licht, Höhe, Obergrenze – stehen dort im Quelltext (`check…SpawnRules`); hier stehen sie in SPECIES. Eine Aussicht
(„nur jedes vierte Mal“) steckt im Gewicht. Was eine Regel von Bedrock nicht fragen kann (Mond, Lavasee, weite Umgebung), prüft das Script nach dem
Erscheinen: Jedes Rudel löst dafür das Ereignis `kingdomsatwar:natural` aus (gemessen auf 1.26.71: `herd.event` tut es, `minecraft:spawn_event` nicht).

Arten, die es in Minecraft gibt (Rind, Wiedergänger, Gerippe …), behalten die Regeln des Spiels – nichts erscheint doppelt. Zwei Regeln des Spiels
ersetzen wir: Eisbär und Ozelot heißen bei uns Bär und Wildkatze.

Die eigenen Welten haben in Bedrock nur ein Biom; welche Gegend wo liegt, weiß nur das Script, das ihr Land baut. Dort setzt darum mobs/realms.js die
Wesen, nach denselben Listen (LANDS) und Bedingungen (NEEDS)."""
from __future__ import annotations

import json
from pathlib import Path

from .common import MOD
from .siterules import VANILLA
from .worldbiomes import NAMES, OWN

FORMAT = "1.26.70"
#: Biom-Merkmale, die nur hier gebraucht werden (die übrigen: siterules.VANILLA)
TAGS = {
    "is_mountain": ["meadow", "frozen_peaks", "jagged_peaks", "stony_peaks", "snowy_slopes", "cherry_grove", "kaw:frost_peaks"],
    "is_hill": ["windswept_hills", "windswept_forest", "windswept_gravelly_hills"], "is_river": ["river", "frozen_river"],
    "c:is_plains": ["plains", "sunflower_plains", "kaw:royal_meadows"], "c:is_desert": ["desert"], "c:is_swamp": ["swamp", "mangrove_swamp", "kaw:mist_moor"],
}
#: Woran man ein Biom erkennt („!“ = hat dieses Merkmal nicht); alle anderen tragen ihren eigenen Namen als Merkmal
MARKS = {
    "bamboo_jungle": "bamboo", "beach": "beach !cold !stone !kaw_coral_coast", "birch_forest": "birch !mutated", "birch_forest_mutated": "birch mutated",
    "cold_beach": "beach cold", "cold_ocean": "ocean cold !deep", "cold_taiga": "taiga cold", "deep_cold_ocean": "ocean deep cold",
    "deep_frozen_ocean": "ocean deep frozen", "deep_lukewarm_ocean": "ocean deep lukewarm", "deep_ocean": "ocean deep !cold !frozen !lukewarm !warm",
    "extreme_hills": "extreme_hills !forest !mutated", "extreme_hills_mutated": "extreme_hills mutated !forest", "extreme_hills_plus_trees": "extreme_hills forest",
    "forest": "oak_forest", "frozen_ocean": "ocean frozen !deep", "frozen_river": "river frozen", "ice_plains": "ice_plains !mutated",
    "ice_plains_spikes": "ice_plains mutated", "jungle": "jungle !bamboo !edge", "jungle_edge": "jungle edge", "lukewarm_ocean": "ocean lukewarm !deep",
    "mega_taiga": "mega !mutated", "redwood_taiga_mutated": "mega mutated", "mesa": "mesa !plateau !mutated", "mesa_bryce": "mesa mutated",
    "mesa_plateau_stone": "mesa plateau", "mushroom_island": "mooshroom_island", "ocean": "ocean !deep !cold !frozen !lukewarm !warm", "plains": "plains !mutated",
    "sunflower_plains": "plains mutated", "river": "river !frozen", "roofed_forest": "roofed", "savanna": "savanna !plateau !mutated", "savanna_mutated": "savanna mutated",
    "savanna_plateau": "savanna plateau", "stone_beach": "beach stone !kaw_storm_coast", "stony_peaks": "mountains !frozen !cold !meadow !cherry_grove",
    "swampland": "swamp", "taiga": "taiga !cold !mega", "warm_ocean": "ocean warm !deep", "hell": "nether_wastes",
}
#: Kommt eine Art fast überall in der Oberwelt vor, genügt ein Merkmal
EVERYWHERE = 60

# ------------------------------------------------------------------------------------------------------------------------------ Boden
_M, _K = "minecraft:", f"{MOD}:"


def _blocks(space, names):
    return [space + n for n in names.split()]


GRASS = _blocks(_M, "grass_block") + _blocks(_K, "shadow_grass glimmer_moss fae_grass fae_moss")
DIRT = GRASS + _blocks(_M, "dirt coarse_dirt podzol mycelium dirt_with_roots moss_block pale_moss_block mud muddy_mangrove_roots") \
    + _blocks(_K, "burnt_soil cinder_soil frozen_soil peat shadow_soil fae_soil red_earth cracked_red_earth")
SAND = _blocks(_M, "sand red_sand") + _blocks(_K, "shadow_sand abyssal_sand bone_sand")
SNOW = _blocks(_M, "snow snow_layer powder_snow")
STONE = _blocks(_M, "stone granite diorite andesite tuff deepslate gravel") + _blocks(_K, "volcanic_rock rime_stone shale stormstone shadow_stone deep_shadow_stone faestone rust_rock")
ICE = _blocks(_M, "ice packed_ice blue_ice frosted_ice") + _blocks(_K, "glacier_ice")
CLAY = [_M + "hardened_clay", *(f"{_M}{c}_terracotta" for c in ("white", "orange", "yellow", "brown", "red", "light_gray"))]
ASH = _blocks(_K, "ash_block") + _blocks(_M, "magma basalt smooth_basalt blackstone")

DARK, BRIGHT, ANY = (0, 7), (7, 15), None
SURFACE, UNDER, BOTH, WATER, LAVA = ["surface"], ["underground"], ["surface", "underground"], ["surface", "underwater"], ["underground", "lava"]
SEA = 63

# ------------------------------------------------------------------------------------------------------------------------------ Arten
#: pool: Vorrat, aus dem gelost wird · where: wo · light: Helligkeit · on: Boden · high: Höhe von, bis · limit: höchstens so viele in der Gegend ·
#: chance: Aussicht (steckt im Gewicht) · check: was das Script nachprüft · snow: auch auf Schnee · wide: höchstens so viele im Umkreis von 256 Blöcken
_ANIMAL = {"pool": "animal", "where": SURFACE, "light": BRIGHT, "on": GRASS, "snow": True}
_MONSTER = {"pool": "monster", "where": SURFACE, "light": DARK}
_FISH = {"pool": "water_animal", "where": WATER}
SPECIES = {
    # Oberwelt: Monster
    "bandit": {**_MONSTER, "limit": 4}, "bandit_archer": {**_MONSTER, "limit": 3},
    "werewolf": {**_MONSTER, "limit": 1, "check": {"moon": 0.5}},
    "mire_shambler": {**_MONSTER, "limit": 2},
    "yeti": {**_MONSTER, "on": SNOW + ICE + STONE, "limit": 1, "chance": 1 / 8},
    "lindworm": {**_MONSTER, "limit": 1, "chance": 1 / 6, "check": {"alone": 64}},
    "cave_troll": {**_MONSTER, "where": UNDER, "high": (-64, 31), "limit": 1, "check": {"alone": 32}},
    "kobold": {**_MONSTER, "where": UNDER, "high": (-64, 40), "limit": 3, "chance": 1 / 2},
    "mimic": {**_MONSTER, "where": UNDER, "high": (-64, 50), "limit": 1, "chance": 1 / 5, "check": {"alone": 48}},
    "basilisk": {**_MONSTER, "where": UNDER, "high": (-64, 39), "limit": 1, "chance": 1 / 4, "check": {"alone": 64}},
    # Nur in Bedrock: Auf dem Drachenfriedhof gehen nachts die um, die in Java in Gruft und Sandgrab hausen (dazu_land.py)
    "bone_caller": {**_MONSTER, "limit": 1, "chance": 1 / 2}, "scarab": {**_MONSTER, "limit": 4},
    # Oberwelt: Tiere
    "deer": {**_ANIMAL, "limit": 5}, "wild_boar": {**_ANIMAL, "limit": 5}, "bear": {**_ANIMAL, "on": GRASS + ICE, "limit": 2},
    "wildcat": {**_ANIMAL, "limit": 2}, "goose": {**_ANIMAL, "limit": 6}, "truffle_pig": {**_ANIMAL, "limit": 2}, "centaur": {**_ANIMAL, "limit": 5},
    "bloodhound": {**_ANIMAL, "on": GRASS + _blocks(_M, "podzol coarse_dirt"), "limit": 2}, "mammoth": {**_ANIMAL, "on": DIRT, "limit": 4},
    "primeval_elk": {**_ANIMAL, "on": DIRT, "limit": 4}, "raven": {**_ANIMAL, "on": DIRT + STONE, "limit": 4}, "owl": {**_ANIMAL, "on": DIRT, "light": ANY, "limit": 2},
    "snow_leopard": {**_ANIMAL, "on": DIRT + STONE + ICE, "limit": 2}, "griffin": {**_ANIMAL, "on": DIRT + STONE + SAND + CLAY, "limit": 2},
    "carrier_pigeon": {**_ANIMAL, "on": DIRT + SAND + STONE, "limit": 4}, "storm_gull": {**_ANIMAL, "on": GRASS + SAND + STONE, "limit": 6},
    "flamingo": {**_ANIMAL, "on": DIRT + SAND, "snow": False, "limit": 8}, "mire_snapper": {**_ANIMAL, "on": DIRT + SAND + _blocks(_M, "clay gravel"), "light": ANY, "limit": 2},
    "ember_salamander": {**_ANIMAL, "on": DIRT + STONE + ASH, "light": ANY, "limit": 3},
    "giant_crab": {**_ANIMAL, "on": SAND + STONE + _blocks(_M, "mud"), "light": ANY, "high": (SEA - 8, SEA + 4), "limit": 4, "snow": False},
    "butterfly": {**_ANIMAL, "pool": "ambient", "light": (9, 15), "limit": 6, "snow": False},
    "will_o_wisp": {"pool": "ambient", "where": SURFACE, "light": DARK, "limit": 4, "chance": 1 / 3},
    # Meer
    "giant_turtle": {**_FISH, "high": (SEA - 25, SEA - 2), "limit": 1}, "manta_ray": {**_FISH, "high": (SEA - 29, SEA - 4), "limit": 2},
    "shark": {**_FISH, "high": (SEA - 31, SEA - 4), "limit": 2}, "glow_jellyfish": {**_FISH, "high": (SEA - 28, SEA - 2), "limit": 8},
    "anglerfish": {"pool": "monster", "where": WATER, "light": (0, 5), "high": (-64, SEA - 20), "limit": 2, "wide": 6},
    # Nether und End
    "ash_wraith": {"pool": "monster", "where": UNDER, "limit": 3}, "ember_wyrm": {"pool": "monster", "where": LAVA, "limit": 2, "check": {"lava": 60}},
    "chorus_maw": {"pool": "monster", "where": SURFACE, "on": _blocks(_M, "end_stone"), "limit": 3, "check": {"outer": True}},
    "rift_hound": {"pool": "monster", "where": SURFACE, "limit": 4, "check": {"outer": True}},
    # Feenreich, Schattenwelt, Leere, Abgrund (setzt das Script)
    "fairy": {"pool": "ambient", "where": SURFACE, "on": DIRT, "limit": 6}, "fae_wisp": {"pool": "ambient", "where": SURFACE, "on": DIRT, "limit": 6, "chance": 1 / 3},
    "mushroomling": {**_ANIMAL, "on": DIRT, "light": ANY, "limit": 5}, "thorn_wight": {"pool": "monster", "where": BOTH, "limit": 3, "wide": 8, "chance": 1 / 2},
    "moon_stag": {**_ANIMAL, "light": ANY, "limit": 5}, "glimmer_moth": {"pool": "ambient", "where": SURFACE, "high": (56, 320), "limit": 6},
    "shade_stalker": {"pool": "monster", "where": BOTH, "light": DARK, "limit": 4, "wide": 12}, "crystal_crawler": {"pool": "monster", "where": BOTH, "light": DARK, "limit": 4, "wide": 12},
    "night_wing": {"pool": "monster", "where": SURFACE, "limit": 3, "wide": 6, "chance": 1 / 3}, "night_ram": {"pool": "monster", "where": SURFACE, "light": DARK, "limit": 2},
    "soul_heron": {"pool": "monster", "where": SURFACE, "light": DARK, "limit": 1, "check": {"water": 4}},
    "distortling": {"pool": "monster", "where": BOTH, "light": DARK, "limit": 4, "wide": 12}, "shard_warden": {"pool": "monster", "where": BOTH, "limit": 2, "wide": 4, "chance": 1 / 3},
    "void_maw": {"pool": "monster", "where": SURFACE, "high": (21, 320), "limit": 2, "wide": 4, "chance": 1 / 3}, "star_ray": {"pool": "ambient", "where": SURFACE, "high": (21, 320), "limit": 4},
}
#: Erscheint nur durch Scripts: Vampire im Vampir-Modus, Piraten an ihren Schiffen; Steppengreife wie in Java nur in ihrer Welt
BY_SCRIPT = {"vampire", "pirate"}
#: Bauwerke, deren Bewohner ein anderes Thema nachts umgehen lässt (Vampirdorf: Ereignisse)
ELSEWHERE = {"village_vampire"}
#: Wilde Arten des Spiels, an deren Stelle unsere treten – und wo das Spiel sie in Java erscheinen lässt: (Gewicht, mindestens, höchstens): Biome
REPLACED = {"polar_bear": "animal", "ocelot": "animal"}
SWAPPED = {"bear": {(1, 1, 2): ["snowy_plains", "ice_spikes", "frozen_ocean", "deep_frozen_ocean"]}, "wildcat": {(2, 1, 3): ["jungle"], (2, 1, 1): ["bamboo_jungle"]}}
#: Tiere des Spiels, die in der Java-Mod in mehr Biomen leben (Feldhasen auf den Ebenen, Ziegen auf steinigen Gipfeln, Wüstenfüchse, Trampeltiere in den
#: Tafelbergen): Für sie gilt eine neue Regel an Stelle der des Spiels. `also`: wo das Spiel sie ohnehin erscheinen lässt und die Java-Mod es nicht nennt
WIDER = {
    "goat": {**_ANIMAL, "id": "goat", "on": GRASS + STONE + ICE, "limit": 4},
    "hare": {**_ANIMAL, "id": "rabbit", "on": GRASS + SAND, "limit": 4},
    "fox": {**_ANIMAL, "id": "fox", "on": GRASS + _blocks(_M, "podzol coarse_dirt") + SAND + CLAY, "limit": 4,
            "also": {(8, 2, 4): ["taiga", "snowy_taiga", "old_growth_pine_taiga", "old_growth_spruce_taiga"], (4, 2, 4): ["grove", "dappled_forest"]}},
    "camel": {**_ANIMAL, "id": "camel", "on": SAND + CLAY + GRASS, "snow": False, "limit": 1, "also": {(1, 1, 1): ["desert"]}},
}
NATURAL = f"{MOD}:natural"
#: Eigene Biome im End: Bedrock kennt dort nur eins, was in ihnen erscheint, erscheint überall auf den äußeren Inseln
END = {"ender_forest", "chorus_thicket", "pearl_grove", "star_quartz_rifts", "ender_mushroom_woods"}
#: Gruppen der Java-Mod -> Vorrat, aus dem das Script lost
POOLS = {"monster": "monster", "creature": "animal", "ambient": "ambient", "water_creature": "water", "water_ambient": "shoal", "underground_water_creature": "water"}
#: Arten des Spiels, die in den eigenen Welten umgehen
GUESTS = {
    **{n: {"light": DARK, "limit": 5} for n in ("zombie", "skeleton", "spider", "enderman")}, "blaze": {"limit": 3}, "wither_skeleton": {"limit": 3},
    "ghast": {"where": "air", "limit": 1}, "rabbit": {"on": DIRT, "limit": 5}, "fox": {"on": DIRT, "limit": 3}, "frog": {"on": DIRT, "limit": 4}, "turtle": {"on": SAND, "limit": 3},
    **{n: {"where": "water", "limit": 8} for n in ("tropicalfish", "cod", "salmon")}, "pufferfish": {"where": "water", "limit": 3}, "dolphin": {"where": "water", "limit": 3},
    "squid": {"where": "water", "limit": 4}, "glow_squid": {"where": "water", "limit": 4},
}
#: Diese schweben, wo sie erscheinen
FLOATING = {"night_wing", "void_maw", "star_ray", "glimmer_moth"}


class Biomes:
    """Löst Biom-Merkmale der Java-Mod auf."""

    def __init__(self, ctx):
        self.tags = ctx.data("tags/worldgen/biome")

    def names(self, value) -> list:
        if isinstance(value, list):
            return list(dict.fromkeys(b for v in value for b in self.names(v)))
        if isinstance(value, dict):
            value = value["id"]
        if not value.startswith("#"):
            space, _, name = value.rpartition(":")
            return [f"kaw:{name}" if space in ("kaw", MOD) else name]
        space, _, name = value[1:].partition(":")
        if space == MOD:
            return self.names(self.tags[name]["values"])
        return TAGS.get(f"{space}:{name}" if space == "c" else name) or VANILLA[name]


BEDROCK = json.loads((Path(__file__).parent / "vanilla_ids.json").read_text(encoding="utf-8"))


def identifier(java: str) -> str:
    """Kennung in Bedrock: Arten, die es im Spiel gibt, heißen dort wie dort."""
    kind = java.split(":")[1]
    return java if kind in SPECIES else BEDROCK.get(kind, java)


def herd(entry: dict) -> tuple:
    count = entry.get("count", 1)
    return (count, count) if isinstance(count, (int, float)) else (int(count["min_inclusive"]), int(count["max_inclusive"]))


def sites(ctx) -> dict:
    """{Bauwerk: {Vorrat: [[Kennung, Gewicht, mindestens, höchstens]]}} – wer an einem Bauwerk umgeht (in Java: spawn_overrides). Eine leere Liste: niemand."""
    out = {}
    for name, structure in ctx.data("worldgen/structure").items():
        for group, rule in structure.get("spawn_overrides", {}).items():
            if group in ("monster", "creature") and name not in ELSEWHERE:
                out.setdefault(name, {})[POOLS[group]] = [[identifier(e["type"]), e["weight"], *herd(e)] for e in rule["spawns"]]
    return out


def occurrences(ctx) -> tuple:
    """({Art: {(Gewicht, mindestens, höchstens): [Biome]}}, {Gegend: {Vorrat: [[Kennung, Gewicht, mindestens, höchstens]]}}) – was in den Biomen der
    Oberwelt, des Nethers und des Ends erscheint, und was in den Gegenden der eigenen Welten."""
    biomes, found, lands = Biomes(ctx), {}, {}

    def add(entry, pool, names):
        kind, low, high = entry["type"].split(":")[1], *herd(entry)
        for name in names() if kind in SPECIES or kind in WIDER else ():
            if name.startswith("kaw:") and name[4:] not in OWN:
                continue
            slot = found.setdefault(kind, {}).setdefault((entry["weight"], low, high), [])
            if name not in slot:
                slot.append(name)
        if pool:                    # eine Gegend: auch die Arten des Spiels
            row = [identifier(entry["type"]), round(entry["weight"] * SPECIES.get(kind, {}).get("chance", 1), 2), low, high]
            for name in names():
                if name.startswith("kaw:") and name[4:] not in OWN and name[4:] not in END and row not in lands.setdefault(name[4:], {}).setdefault(pool, []):
                    lands[name[4:]][pool].append(row)

    for name, change in ctx.data("neoforge/biome_modifier").items():
        if change.get("type") in ("neoforge:add_spawns", f"{MOD}:add_spawns_in_category"):
            entries = change["spawners"]
            for entry in entries if isinstance(entries, list) else [entries]:
                add(entry, None, lambda: biomes.names(change["biomes"]))
    for name, biome in ctx.data("worldgen/biome").items():
        rule = biome.get("attributes", {}).get("minecraft:gameplay/natural_mob_spawns", {})
        lists = rule.get("argument", rule).get("spawns_by_category", {})
        for group, entries in lists.items():
            for entry in entries:
                add(entry, POOLS.get(group), lambda: [f"kaw:{name}"])
    for kind, slots in {**SWAPPED, **{name: kind["also"] for name, kind in WIDER.items() if "also" in kind}}.items():
        for slot, names in slots.items():
            places = found.setdefault(kind, {}).setdefault(slot, [])
            places += [name for name in names if name not in places]
    return found, lands


def test(tag: str) -> dict:
    return {"test": "has_biome_tag", "operator": "!=" if tag[0] == "!" else "==", "value": tag.lstrip("!")}


def where(names) -> dict:
    """Bedingung für minecraft:biome_filter: eines dieser Biome."""
    if len(names) > EVERYWHERE:
        return {"all_of": [test("overworld"), test("!mooshroom_island")]}
    choices = []
    for name in names:
        if name.startswith("kaw:"):
            tests = [test(f"kaw_{name[4:]}")]
        else:
            short = NAMES.get(name, name)
            tests = [test(t) for t in MARKS.get(short, short).split()]
        choice = tests[0] if len(tests) == 1 else {"all_of": tests}
        if choice not in choices:
            choices.append(choice)
    return choices[0] if len(choices) == 1 else {"any_of": choices}


def condition(kind: dict, weight: int, low: int, high: int, names: list) -> dict:
    out = {f"minecraft:spawns_{'on_surface' if w == 'surface' else w}": {} for w in kind["where"]}
    if "on" in kind:
        out["minecraft:spawns_on_block_filter"] = [*kind["on"], *(SNOW if kind.get("snow") else [])]
    if kind.get("light"):
        dark = kind["light"][0] == 0
        out["minecraft:brightness_filter"] = {"min": kind["light"][0], "max": kind["light"][1], "adjust_for_weather": dark}
    if kind["pool"] == "monster":
        out["minecraft:difficulty_filter"] = {"min": "easy", "max": "hard"}
    if "high" in kind:
        out["minecraft:height_filter"] = {"min": kind["high"][0], "max": kind["high"][1]}
    out["minecraft:weight"] = {"default": weight}
    out["minecraft:herd"] = {"min_size": low, "max_size": high, "event": NATURAL, "event_skip_count": 0}
    out["minecraft:density_limit"] = {"surface": kind["limit"] if "surface" in kind["where"] else 0, "underground": kind["limit"] if "underground" in kind["where"] else 0}
    out["minecraft:biome_filter"] = where(names)
    return out


def rule(identifier: str, pool: str, conditions: list) -> dict:
    return {"format_version": FORMAT, "minecraft:spawn_rules": {"description": {"identifier": identifier, "population_control": pool}, **({"conditions": conditions} if conditions else {})}}


def greet(ctx, name: str) -> None:
    """Gibt einem Wesen das Ereignis, an dem das Script erkennt, dass es von selbst erschienen ist. (Es tut selbst nichts: Was sonst beim Erscheinen
    geschieht – `minecraft:entity_spawned` –, löst das Spiel zusätzlich aus.)"""
    entity = json.loads((ctx.bp / f"entities/{name}.json").read_text(encoding="utf-8"))
    entity["minecraft:entity"].setdefault("events", {})[NATURAL] = {}
    ctx.rewrite("bp", f"entities/{name}.json", entity)


#: Bodenarten, wie sie das Script kennt
GROUNDS = {"grass": GRASS, "soil": DIRT, "sand": SAND, "shore": SAND + STONE + _blocks(_M, "mud"), "end": _blocks(_M, "end_stone"), "snow": SNOW + ICE + STONE}


def needs(name: str) -> dict:
    """Was das Script prüft, bevor es eine Art in einer eigenen Welt setzt."""
    kind = SPECIES.get(name) or GUESTS[name]
    where_ = kind.get("where")
    place = "air" if name in FLOATING else where_ if isinstance(where_, str) else "water" if "underwater" in (where_ or ()) else "ground"
    out = {"where": place, "limit": kind["limit"]}
    if "on" in kind:
        out["on"] = next(k for k, blocks in GROUNDS.items() if blocks == kind["on"])
    if kind.get("light") and kind["light"][0] == 0:
        out["dark"] = kind["light"][1]
    if "wide" in kind:
        out["wide"] = kind["wide"]
    if "high" in kind:              # im Wasser und am Ufer zählt der Abstand zum Meeresspiegel (nicht jedes Meer liegt gleich hoch)
        low, high = kind["high"]
        out.update({"deep": [SEA - high, SEA - low]} if place == "water" or kind.get("on") == GROUNDS["shore"] else {"high": [low, high]})
    if "water" in kind.get("check", {}):
        out["shore"] = kind["check"]["water"]
    return out


def table(name: str, about: str, values: dict) -> str:
    lines = ",\n".join(f"  {json.dumps(k)}: {json.dumps(v)}" for k, v in values.items())
    return f"/** {about} */\nexport const {name} = {{\n{lines}\n}};\n"


def run(ctx):
    found, lands = occurrences(ctx)
    checks, rules = {}, 0
    for name, kind in SPECIES.items():
        if not (ctx.bp / f"entities/{name}.json").exists():
            ctx.warn(f"Verhalten fehlt: {name}")
            continue
        slots = {slot: names for slot, names in found.get(name, {}).items() if names}
        if not slots:
            continue                # nur in den eigenen Welten
        conditions = [condition(kind, max(1, round(weight * kind.get("chance", 1))), low, high, names) for (weight, low, high), names in slots.items()]
        ctx.write("bp", f"spawn_rules/{name}.json", rule(f"{MOD}:{name}", kind["pool"], conditions))
        greet(ctx, name)
        check = {**kind.get("check", {}), **({"wide": kind["wide"]} if "wide" in kind else {})}
        if check:
            checks[f"{MOD}:{name}"] = check
        rules += len(conditions)
    for name, kind in WIDER.items():
        conditions = [condition(kind, *slot, names) for slot, names in found.get(name, {}).items() if names]
        for c in conditions:                # (sie gehen niemanden etwas an: kein Ereignis)
            c["minecraft:herd"] = {k: v for k, v in c["minecraft:herd"].items() if not k.startswith("event")}
        ctx.write("bp", f"spawn_rules/{kind['id']}.json", rule(f"minecraft:{kind['id']}", kind["pool"], conditions))
        rules += len(conditions)
    for name, pool in REPLACED.items():
        ctx.write("bp", f"spawn_rules/{name}.json", rule(f"minecraft:{name}", pool, []))
    guests = dict.fromkeys(row[0] for pools in lands.values() for rows in pools.values() for row in rows)
    for name in [*SPECIES, *guests]:
        if name in SPECIES and name not in found and f"{MOD}:{name}" not in guests:
            ctx.warn(f"erscheint in der Java-Mod nirgends von selbst: {name}")
    ctx.write("bp", "scripts/data/spawns.js", "// Erzeugt von tools/kaw/spawns.py aus den Biomen der Java-Mod.\n"
              + table("CHECKS", "Was nach dem natürlichen Erscheinen noch zu prüfen ist (mobs/arrival.js)", checks)
              + table("LANDS", "Gegend einer eigenen Welt -> Vorrat -> [Kennung, Gewicht, mindestens, höchstens] (mobs/realms.js)", lands)
              + table("SITES", "Bauwerk -> Vorrat -> wer dort umgeht; eine leere Liste: niemand (mobs/haunts.js)", sites(ctx))
              + table("NEEDS", "Was eine Art dort braucht: wo (ground, air, water), Boden (GROUNDS), höchstens so hell, Höhe oder Tiefe unter dem Meeresspiegel, Obergrenzen nah und fern",
                      {i: needs(i.split(":")[1]) for i in guests})
              + table("GROUNDS", "Bodenarten", GROUNDS))
    ctx.report(f"{len(SPECIES)} Arten, {rules} Regeln, {len(checks)} mit Nachprüfung, {len(lands)} Gegenden der eigenen Welten")
