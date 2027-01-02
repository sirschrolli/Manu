"""Die Blöcke der beiden Landschaften, die es nur in Bedrock gibt: Blauregental (Holz, Laub in drei Farben, Blütenranken, Blütenteppich, Taliris) und
Drachenfriedhof (rote Erde, Knochensand, Rostfels, Drachenknochen, Horn, Reißzahn, Dorn, Knochenblüte, dürres Holz) – und was in den Biomen lebt.

Boden, Farben und Musik der Biome stehen in worldbiomes.py, was dort wächst und liegt, setzt newlands.py, die Bilder malt dazu_land_art.py."""
from __future__ import annotations

import json

from . import dazu_land_art
from .common import MOD
from .dazu_erze import Row

COLORS = {"violet": ("Violett", "Violet", "#8a68d2"), "white": ("Weiß", "White", "#e4ebf3"), "pink": ("Rosa", "Pink", "#dd6fa6")}
BONE = {"break": "minecraft:block.bone_block.break", "step": "minecraft:block.bone_block.step", "place": "minecraft:block.bone_block.place", "hit": "minecraft:block.bone_block.hit"}
CUBE = lambda name: {"parent": "minecraft:block/cube_all", "textures": {"all": f"{MOD}:block/{name}"}}  # noqa: E731
COLUMN = lambda name: {"parent": "minecraft:block/cube_column", "textures": {"end": f"{MOD}:block/{name}_top", "side": f"{MOD}:block/{name}_side"}}  # noqa: E731
#: Orte der Java-Mod (Merkmale der Biome), die in die Landschaft passen; dazu kommt, was überall in der Oberwelt stehen darf
SITES = {"dragon_graveyard": ("has_site/dig_site", "has_site/bandit_camp", "has_site/basilisk_well", "has_site/caravanserai", "has_site/barrow", "has_site/volcano", "has_fire_mage_tower"),
         "wisteria_vale": ("has_site/fortune_tent", "has_site/apiary", "has_site/mirror", "has_site/labyrinth", "has_site/expedition", "has_site/senn_hut", "has_nature_mage_tower",
                           "has_village/timber")}
WILD = {"dragon_graveyard": (), "wisteria_vale": ("wild_strawberries",)}
AXES = {"axis=x": {"x": 90, "y": 90}, "axis=y": {}, "axis=z": {"x": 90}}


def fill(d) -> None:
    dazu_land_art.draw(d.image)
    vale(d)
    graveyard(d)
    treasures(d)
    biomes(d)


def dark(d, name: str, light: int = 0) -> None:
    for look in d.blocks[f"{MOD}:{name}"]["looks"]:
        look["light"] = light


def drops(d, name: str, item: str | None = None) -> None:
    d.loot(name, [{"condition": {"type": "minecraft:survives_explosion"}, "entries": [{"type": "minecraft:item", "name": f"{MOD}:{item or name}"}], "rolls": 1}])


# =================================================================================================================== Blauregental
def vale(d) -> None:
    swap = {"glimmerwood": "wisteria"}
    row = Row(d, "glow_vines")
    names = {}
    for part, de, en in (("log", "Blauregenstamm", "Wisteria Log"), ("wood", "Blauregenholz", "Wisteria Wood"), ("stripped_log", "Entrindeter Blauregenstamm", "Stripped Wisteria Log"),
                         ("stripped_wood", "Entrindetes Blauregenholz", "Stripped Wisteria Wood"), ("planks", "Blauregenbretter", "Wisteria Planks"),
                         ("plank_stairs", "Blauregentreppe", "Wisteria Stairs"), ("plank_slab", "Blauregenstufe", "Wisteria Slab"), ("fence", "Blauregenzaun", "Wisteria Fence"),
                         ("fence_gate", "Blauregenzauntor", "Wisteria Fence Gate"), ("door", "Blauregentür", "Wisteria Door"), ("trapdoor", "Blauregenfalltür", "Wisteria Trapdoor"),
                         ("sapling", "Blauregensetzling", "Wisteria Sapling")):
        old, new = (f"stripped_{w}_{part[9:]}" if part.startswith("stripped_") else f"{w}_{part}" for w in ("glimmerwood", "wisteria"))
        names[old] = new
        bark = part in ("log", "wood")
        row(old, new, de, en, swap=swap, block={"map_color": "#76656e" if bark else "#8a68d2" if part == "sapling" else "#a387ab"})
        dark(d, new)
    d.recipes(names, swap)
    d.copy("potted_glimmerwood_sapling", "potted_wisteria_sapling", "Eingetopfter Blauregensetzling", "Potted Wisteria Sapling", swap=swap, tab=False)
    dark(d, "potted_wisteria_sapling")
    for color, (de, en, shade) in COLORS.items():
        leaves, vines, plant, petals = (f"{color}_wisteria_{part}" for part in ("leaves", "vines", "vines_plant", "petals"))
        row("rose_glimmer_leaves", leaves, f"{de}er Blauregen", f"{en} Wisteria", swap=swap, block={"map_color": shade})
        row("glimmer_vines", vines, f"{de}e Blütentraube", f"{en} Wisteria Blossoms", swap={"glimmer_vines_plant": plant}, block={"map_color": shade})
        d.copy("glimmer_vines_plant", plant, f"{de}e Blütentraube", f"{en} Wisteria Blossoms", swap={"glimmer_vines": vines}, block={"map_color": shade}, tab=False)
        for name in (leaves, vines, plant):
            dark(d, name)
        d.shape(petals, {"parent": "minecraft:block/block", "ambientocclusion": False, "textures": {"petals": f"{MOD}:block/{petals}", "particle": f"{MOD}:block/{petals}"}, "elements": [
            {"from": [0, 0.3, 0], "to": [16, 0.3, 16], "faces": {side: {"texture": "#petals", "uv": [0, 0, 16, 16]} for side in ("up", "down")}}]}, item="flat")
        row("grove_bell", petals, f"{de}er Blütenteppich", f"{en} Petal Carpet", loot=False, deeds=False, tags={"minecraft:small_flowers": False}, block={
            "class": ["net.minecraft.world.level.block.FlowerBedBlock"], "map_color": shade, "looks": [{"light": 0, "occludes": False, "shape": [[0, 0, 0, 16, 1, 16]], "collision": []}]})
        drops(d, petals)
        d.recipe(petals, {"type": "minecraft:crafting_shaped", "category": "misc", "key": {"V": f"{MOD}:{vines}"}, "pattern": ["VV"], "result": {"count": 6, "id": f"{MOD}:{petals}"}},
                 unlock=[vines])
        dye = {"violet": "purple", "white": "white", "pink": "pink"}[color]
        d.recipe(f"{dye}_dye_from_{vines}", {"type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": [f"{MOD}:{vines}"], "result": {"id": f"minecraft:{dye}_dye"}},
                 unlock=[vines])
    row("grove_bell", "vale_iris", "Taliris", "Vale Iris", block={"map_color": "#6470dc"})
    d.copy("potted_grove_bell", "potted_vale_iris", "Eingetopfte Taliris", "Potted Vale Iris", swap={"grove_bell": "vale_iris"}, tab=False)
    d.recipe("blue_dye_from_vale_iris", {"type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": [f"{MOD}:vale_iris"], "result": {"id": "minecraft:blue_dye"}},
             unlock=["vale_iris"])


# =================================================================================================================== Drachenfriedhof
def graveyard(d) -> None:
    row = Row(d, "cinder_soil")
    for name, de, en, colour, hard in (("red_earth", "Rote Erde", "Red Earth", "#a5472f", 0.5), ("cracked_red_earth", "Rissige rote Erde", "Cracked Red Earth", "#b3583b", 0.6),
                                       ("bone_sand", "Knochensand", "Bone Sand", "#d3ba8d", 0.5)):
        d.shape(name, CUBE(name))
        sand = {"sound": {k: f"minecraft:block.sand.{k}" for k in ("break", "step", "place", "hit")}} if name == "bone_sand" else {}
        row("cinder_soil", name, de, en, block={"map_color": colour, "hardness": hard, "resistance": hard, **sand})
    for name in ("red_earth", "cracked_red_earth"):
        d.recipe(f"terracotta_from_{name}", {"type": "minecraft:smelting", "cookingtime": 200, "experience": 0.1, "ingredient": f"{MOD}:{name}", "result": {"id": "minecraft:terracotta"}},
                 unlock=[name])
    d.recipe("bone_meal_from_bone_sand", {"type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": [f"{MOD}:bone_sand"] * 2, "result": {"id": "minecraft:bone_meal"}},
             unlock=["bone_sand"])
    # Fels und Ziegel daraus
    d.shape("rust_rock", CUBE("rust_rock"))
    row("faestone", "rust_rock", "Rostfels", "Rust Rock", block={"map_color": "#8d4734", "hardness": 1.6})
    names, swap = {}, {"faestone_bricks": "rust_rock_bricks", "faestone_brick": "rust_rock_brick", "faestone": "rust_rock"}
    for part, de, en in (("bricks", "Rostfelsziegel", "Rust Rock Bricks"), ("brick_stairs", "Rostfelsziegeltreppe", "Rust Rock Brick Stairs"),
                         ("brick_slab", "Rostfelsziegelstufe", "Rust Rock Brick Slab"), ("brick_wall", "Rostfelsziegelmauer", "Rust Rock Brick Wall")):
        names[f"faestone_{part}"] = f"rust_rock_{part}"
        row(f"faestone_{part}", f"rust_rock_{part}", de, en, swap=swap, block={"map_color": "#8d4734"})
    d.recipes({"faestone": "rust_rock", **names}, swap)
    # Knochen
    d.shape("dragon_bone_block", COLUMN("dragon_bone_block"), states=AXES)
    row("astral_pillar", "dragon_bone_block", "Drachenknochen", "Dragon Bone", block={"map_color": "#e6d3aa", "hardness": 2.0, "sound": BONE},
        lore=[("Was von den ersten Drachen übrig blieb", "What remains of the first dragons")])
    names, swap = {}, {"faestone_bricks": "dragon_bone_block", "faestone_brick": "dragon_bone"}
    for part, de, en in (("stairs", "Drachenknochentreppe", "Dragon Bone Stairs"), ("slab", "Drachenknochenstufe", "Dragon Bone Slab"), ("wall", "Drachenknochenmauer", "Dragon Bone Wall")):
        names[f"faestone_brick_{part}"] = f"dragon_bone_{part}"
        row(f"faestone_brick_{part}", f"dragon_bone_{part}", de, en, swap=swap, block={"map_color": "#e6d3aa", "hardness": 2.0, "sound": BONE})
    d.recipes({"faestone_bricks": "dragon_bone_block", **names}, swap)
    d.recipe("bone_meal_from_dragon_bone_block", {"type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": [f"{MOD}:dragon_bone_block"],
                                                  "result": {"count": 9, "id": "minecraft:bone_meal"}}, unlock=["dragon_bone_block"])
    d.recipe("dragon_bone_block", {"type": "minecraft:crafting_shapeless", "category": "building", "ingredients": ["minecraft:bone_block"] * 4 + [f"{MOD}:fossil_bone"],
                                   "result": {"count": 4, "id": f"{MOD}:dragon_bone_block"}}, unlock=["fossil_bone"])
    d.shape("petrified_horn", COLUMN("petrified_horn"), states=AXES)
    row("astral_pillar", "petrified_horn", "Versteinertes Horn", "Petrified Horn", block={"map_color": "#46362d", "hardness": 2.5, "sound": BONE})
    fang(d, row)
    # Was dort wächst
    d.shape("withered_log", COLUMN("withered_log"), states=AXES)
    row("charred_log", "withered_log", "Dürrer Stamm", "Withered Log", block={"map_color": "#6e5a4c", "burns": True})
    row("glimmerwood_fence", "withered_fence", "Dürrholzzaun", "Withered Fence", swap={"glimmerwood_planks": "withered_log_side", "glimmerwood": "withered"},
        block={"map_color": "#6e5a4c"})
    dark(d, "withered_fence")
    d.recipe("withered_fence", {"type": "minecraft:crafting_shaped", "category": "misc", "key": {"W": f"{MOD}:withered_log", "#": "minecraft:stick"}, "pattern": ["W#W", "W#W"],
                                "result": {"count": 6, "id": f"{MOD}:withered_fence"}}, unlock=["withered_log"])
    d.recipe("stick_from_withered_log", {"type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": [f"{MOD}:withered_log"], "result": {"count": 6, "id": "minecraft:stick"}},
             unlock=["withered_log"])
    row("bramble", "dragon_thorn", "Drachendorn", "Dragon Thorn", block={"map_color": "#6e2430"})
    row("fire_lily", "bone_bloom", "Knochenblüte", "Bone Bloom", block={"map_color": "#f4e8c9"})
    dark(d, "bone_bloom", 6)
    d.copy("potted_fire_lily", "potted_bone_bloom", "Eingetopfte Knochenblüte", "Potted Bone Bloom", swap={"fire_lily": "bone_bloom"}, tab=False)
    dark(d, "potted_bone_bloom", 6)
    d.recipe("orange_dye_from_bone_bloom", {"type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": [f"{MOD}:bone_bloom"], "result": {"id": "minecraft:orange_dye"}},
             unlock=["bone_bloom"])


def fang(d, row) -> None:
    """Ein Reißzahn, so groß wie ein Block: vier Stücke, die nach oben schmaler werden und sich leicht neigen. Er hält an jeder Seite."""
    steps = [(3, 0, 3, 13, 4, 13), (4, 4, 4, 12, 9, 12), (5, 9, 5.5, 11, 13, 11.5), (6.5, 13, 7.5, 9.5, 16, 10.5)]
    elements = []
    for x0, y0, z0, x1, y1, z1 in steps:
        uv = [x0, 16 - y1, x1, 16 - y0]
        elements.append({"from": [x0, y0, z0], "to": [x1, y1, z1], "faces": {
            **{side: {"texture": "#fang", "uv": uv} for side in ("north", "south", "east", "west")}, "up": {"texture": "#fang", "uv": [x0, 1, x1, 1 + (z1 - z0) * 0.4]},
            "down": {"texture": "#fang", "uv": [x0, 13, x1, 15]}}})
    model = {"parent": "minecraft:block/block", "textures": {"fang": f"{MOD}:block/dragon_fang", "particle": f"{MOD}:block/dragon_fang"}, "elements": elements}
    turns = {"up": {}, "down": {"x": 180}, "north": {"x": 90}, "south": {"x": 90, "y": 180}, "west": {"x": 90, "y": 270}, "east": {"x": 90, "y": 90}}
    d.shape("dragon_fang", model, states={f"facing={side}": turn for side, turn in turns.items()})
    row("star_quartz_cluster", "dragon_fang", "Reißzahn", "Dragon Fang", loot=False, deeds=False, block={"map_color": "#f4e8c9", "hardness": 1.5, "sound": BONE})
    dark(d, "dragon_fang")
    drops(d, "dragon_fang")
    d.recipe("dragon_fang", {"type": "minecraft:crafting_shapeless", "category": "building", "ingredients": [f"{MOD}:fossil_tooth", f"{MOD}:dragon_bone_block"],
                             "result": {"count": 4, "id": f"{MOD}:dragon_fang"}}, unlock=["fossil_tooth"])


# =================================================================================================================== Was dort zu finden ist
def treasures(d) -> None:
    """Die Truhe unter den Rippen des liegenden Drachen, Fundstellen zum Pinseln und das Fass in der Laube – karg wie an den anderen kleinen Orten."""
    def entry(name: str, weight: int, low=1, high=1) -> dict:
        count = {"modifier": {"type": "minecraft:set_count", "count": {"type": "minecraft:uniform", "max": high, "min": low}}} if high > 1 else {}
        return {"type": "minecraft:item", "name": name if ":" in name else f"{MOD}:{name}", "weight": weight, **count}

    crystals = {"rolls": 1, "entries": [entry("heart_crystal", 2), entry("mana_crystal", 3), {"type": "minecraft:empty", "weight": 95}]}
    coins = lambda low, high: {"rolls": 1, "entries": [entry("bronze_coin", 1, low, high)]}  # noqa: E731
    some = lambda low, high, *entries: {"rolls": {"type": "minecraft:uniform", "min": low, "max": high}, "entries": list(entries)}  # noqa: E731
    table = lambda path, kind, *pools: d.json(f"data/{MOD}/loot_table/{path}.json", {  # noqa: E731
        "type": f"minecraft:{kind}", "pools": list(pools), "random_sequence": f"{MOD}:{path}"})
    table("chests/site/dragon_graveyard", "chest", crystals, coins(2, 8), some(
        2, 4, entry("fossil_bone", 8, 1, 3), entry("minecraft:bone", 6, 2, 6), entry("minecraft:gold_nugget", 5, 3, 8), entry("tin_ingot", 4, 1, 3), entry("raw_titanium", 3, 1, 2),
        entry("minecraft:candle", 3, 1, 3), entry("minecraft:leather", 3, 1, 3), entry("ruby", 2)),
        {"rolls": 1, "entries": [entry("fossil_tooth", 1), {"type": "minecraft:empty", "weight": 3}]})
    table("chests/site/vale_arbor", "chest", crystals, coins(0, 5), some(
        2, 4, entry("rune_shard", 5, 1, 2), entry("minecraft:honey_bottle", 5, 1, 2), entry("minecraft:candle", 4, 1, 3), entry("lavender", 4, 1, 3), entry("gingerbread", 3, 1, 3),
        entry("mead", 2), entry("minecraft:string", 3, 1, 4), entry("violet_wisteria_petals", 3, 4, 8), entry("minecraft:book", 2), entry("sapphire", 1)))
    table("archaeology/dragon_graveyard", "archaeology", {"rolls": 1, "entries": [
        entry("fossil_bone", 9), entry("minecraft:bone", 6), entry("minecraft:gold_nugget", 4), entry("minecraft:flint", 3), entry("fossil_tooth", 2), entry("ancient_coin", 2),
        entry("raw_titanium", 2), entry("ruby", 1)]})


# =================================================================================================================== Die Biome, wie die Java-Mod sie beschriebe
def biomes(d) -> None:
    """Klima, Farben und wer dort lebt – spawns.py, skies.py und ambience.py lesen es wie bei den acht anderen."""
    beast = lambda name, weight, low, high, space=MOD: {"type": f"{space}:{name}", "weight": weight, "count": {  # noqa: E731
        "type": "minecraft:uniform", "min_inclusive": low, "max_inclusive": high}}
    for name, de, en, like, look, spawns in (
            ("dragon_graveyard", "Drachenfriedhof", "Dragon Graveyard", "ash_fields", {"water": "#6e5a4e", "grass": "#a8763f", "leaves": "#8f6238"}, {
                "creature": [beast("raven", 10, 2, 4), beast("ember_salamander", 8, 1, 2), beast("rabbit", 6, 2, 3, "minecraft"), beast("fox", 4, 1, 2, "minecraft"), beast("griffin", 1, 1, 1)],
                "monster": [beast("bone_caller", 14, 1, 1), beast("scarab", 16, 2, 3), beast("bandit", 8, 1, 2), beast("lindworm", 3, 1, 1)], "ambient": [beast("bat", 10, 2, 4, "minecraft")]}),
            ("wisteria_vale", "Blauregental", "Wisteria Vale", "royal_meadows", {"water": "#4fa8d8", "grass": "#7cc668", "leaves": "#6ab452"}, {
                "creature": [beast("deer", 12, 2, 4), beast("rabbit", 10, 2, 4, "minecraft"), beast("fox", 6, 1, 3, "minecraft"), beast("owl", 6, 1, 2), beast("goose", 8, 2, 4)],
                "monster": [beast("werewolf", 2, 1, 1)], "ambient": [beast("butterfly", 30, 3, 5), beast("will_o_wisp", 6, 1, 2)]})):
        biome = json.loads(d.read(f"data/{MOD}/worldgen/biome/{like}.json"))
        biome["features"] = []
        rule = biome["attributes"]["minecraft:gameplay/natural_mob_spawns"]
        rule.get("argument", rule)["spawns_by_category"] = spawns
        biome["effects"].update({"water_color": look["water"], "grass_color": look["grass"], "foliage_color": look["leaves"], "dry_foliage_color": look["leaves"]})
        d.json(f"data/{MOD}/worldgen/biome/{name}.json", biome)
        d.text(f"biome.{MOD}.{name}", de, en)
        icon = {"dragon_graveyard": "fossil_tooth", "wisteria_vale": "violet_wisteria_vines"}[name]
        d.json(f"data/{MOD}/advancement/explorer/land_{name}.json", {
            "parent": f"{MOD}:explorer/own_lands", "criteria": {"done": {"trigger": "minecraft:impossible"}}, "display": {
                "announce_to_chat": False, "description": {"translate": f"advancements.{MOD}.land.description"}, "icon": {"id": f"{MOD}:{icon}"},
                "title": {"translate": f"advancements.{MOD}.land.title", "with": [{"translate": f"biome.{MOD}.{name}"}]}}, "requirements": [["done"]], "sends_telemetry_event": True})
        # Welche Orte dort stehen dürfen, und was dort wild wächst
        for site in SITES[name]:
            d.tag(f"{MOD}:{site}", name, kind="worldgen/biome")
        for wild in WILD[name]:
            path = f"data/{MOD}/neoforge/biome_modifier/add_{wild}.json"
            d.change(path, lambda rule: {**rule, "biomes": [*([rule["biomes"]] if isinstance(rule["biomes"], str) else rule["biomes"]), f"{MOD}:{name}"]})  # noqa: B023

