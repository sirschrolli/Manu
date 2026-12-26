"""Erze nur für Bedrock und was daraus wird: Zinn und Bronze, Titan, Rubin, Saphir, Runenerz und Drachenfossil – mit Blöcken, Laternen und Ziegeln.

Höhe und Häufigkeit stehen in VEINS, im Format der Java-Mod (worldgen/feature, placed_feature, biome_modifier); worldgen.py setzt sie wie alle anderen, und
ores.py halbiert sie danach wie alle anderen. Die Ausrüstung daraus steht in dazu_kampf.py, die Bilder malt dazu_art.py."""
from __future__ import annotations

import json

from . import dazu_art
from .common import MOD

EVERYWHERE = "#minecraft:is_overworld"
BADLANDS, SEAS = "#minecraft:is_badlands", "#minecraft:is_ocean"
GRAVEYARD, VALE = f"{MOD}:dragon_graveyard", f"{MOD}:wisteria_vale"
STONE, DEEP = "minecraft:stone_ore_replaceables", "minecraft:deepslate_ore_replaceables"
#: Ader -> (Erz, Größe, Anteil, der nicht an Höhlenwänden liegt, Versuche je Chunk, tiefster und höchster Punkt, Verteilung, wo)
VEINS = {
    "ore_tin": ("tin_ore", 8, 0, 10, -16, 96, "trapezoid", [EVERYWHERE]),
    "ore_titanium": ("titanium_ore", 8, 0, 4, -48, 24, "trapezoid", [EVERYWHERE]),
    "ore_ruby": ("ruby_ore", 5, 0.5, 5, -64, 16, "trapezoid", [EVERYWHERE]),
    "ore_sapphire": ("sapphire_ore", 5, 0.5, 5, -64, 16, "trapezoid", [EVERYWHERE]),
    "ore_ruby_rich": ("ruby_ore", 5, 0, 4, -48, 48, "uniform", [BADLANDS, GRAVEYARD]),
    "ore_sapphire_rich": ("sapphire_ore", 5, 0, 4, -64, 24, "uniform", [SEAS, VALE]),
    # in den beiden neuen Landschaften etwas mehr, und was es nur dort gibt
    "ore_tin_lands": ("tin_ore", 8, 0, 3, -16, 80, "uniform", [GRAVEYARD, VALE]),
    "ore_titanium_lands": ("titanium_ore", 8, 0, 2, -48, 24, "uniform", [GRAVEYARD, VALE]),
    "ore_rune": ("rune_ore", 5, 0, 9, 0, 80, "uniform", [VALE]),
    "ore_fossil": ("dragon_fossil", 6, 0, 9, 20, 90, "uniform", [GRAVEYARD]),
}
#: Fossilien liegen nie so tief wie Tiefenschiefer, dafür auch im Rostfels
OTHER_ROCK = {"dragon_fossil": ("rust_dragon_fossil", "rust_rock")}
#: Heldenerfahrung wie bei den Edelsteinen (hero.py) und Erfahrungskugeln je Erz (magic.py)
#: Wo etwas zu finden ist, für die Texte der Erfolge
WHERE = [("wisteria", "im Blauregental", "in the Wisteria Vale"), ("graveyard", "auf dem Drachenfriedhof", "in the Dragon Graveyard")]
PRECIOUS = ("ruby", "sapphire", "rune")
ORBS = {"tin_ore": (0, 1), "titanium_ore": (1, 3), "ruby_ore": (3, 7), "sapphire_ore": (3, 7), "rune_ore": (2, 5), "dragon_fossil": (2, 5), "rust_dragon_fossil": (2, 5)}


def fill(d) -> None:
    dazu_art.draw(d.image)
    for key, de, en in WHERE:
        d.text(f"advancements.kingdomsatwar.where.{key}", de, en)
    metals(d)
    gems(d)
    runes(d)
    fossils(d)
    for name, vein in VEINS.items():
        place(d, name, *vein)


class Row:
    """Legt Dinge im Kreativ-Reiter der Reihe nach hintereinander."""

    def __init__(self, d, start: str):
        self.d, self.last = d, start

    def __call__(self, old: str, new: str, de: str, en: str, **more) -> None:
        self.d.copy(old, new, de, en, after=self.last, **more)
        self.last = new


def place(d, name: str, ore: str, size: int, hidden: float, count: int, low: int, high: int, spread: str, biomes: list) -> None:
    targets = [{"state": f"{MOD}:{ore}", "target": {"predicate_type": "minecraft:tag_match", "tag": STONE}}]
    if ore in OTHER_ROCK:
        there, rock = OTHER_ROCK[ore]
        targets.append({"state": f"{MOD}:{there}", "target": {"predicate_type": "minecraft:block_match", "block": f"{MOD}:{rock}"}})
    else:
        targets.append({"state": f"{MOD}:deepslate_{ore}", "target": {"predicate_type": "minecraft:tag_match", "tag": DEEP}})
    d.json(f"data/{MOD}/worldgen/feature/{name}.json", {"type": "minecraft:ore", "discard_chance_on_air_exposure": hidden, "size": size, "targets": targets})
    d.json(f"data/{MOD}/worldgen/placed_feature/{name}.json", {"feature": f"{MOD}:{name}", "placement": [
        {"type": "minecraft:count", "count": count}, {"type": "minecraft:in_square"},
        {"type": "minecraft:height_range", "height": {"type": f"minecraft:{spread}", "max_inclusive": {"absolute": high}, "min_inclusive": {"absolute": low}}},
        {"type": "minecraft:biome"}]})
    d.json(f"data/{MOD}/neoforge/biome_modifier/add_{name}.json", {"type": "neoforge:add_features", "biomes": biomes if len(biomes) > 1 else biomes[0],
                                                                   "features": f"{MOD}:{name}", "step": "underground_ores"})


def deed(d, name: str, title: str, where: str | None = None) -> None:
    """Ein Erfolg im Reiter „Rüstkammer“: „mine_…“ (Erz abgebaut) oder „item_…“ (im Besitz)."""
    mine = name.startswith("mine_")
    kind = "mine" if mine else "find" if where else "own"
    text = {"translate": f"advancements.kingdomsatwar.{kind}.description", "with": [{"translate": f"advancements.kingdomsatwar.where.{where}"}]} if where else {
        "translate": "advancements.kingdomsatwar.own.metal"}
    d.json(f"data/{MOD}/advancement/armoury/{name}.json", {
        "parent": f"{MOD}:armoury/{'ores' if mine else 'metals'}", "criteria": {"done": {"trigger": "minecraft:impossible"}}, "display": {
            "announce_to_chat": False, "description": text, "icon": {"id": f"{MOD}:{title.split('.')[-1]}"},
            "title": {"translate": f"advancements.kingdomsatwar.{kind}.title", "with": [{"translate": title}]}},
        "requirements": [["done"]], "sends_telemetry_event": True})


# =================================================================================================================== Metalle
def metals(d) -> None:
    ores, things = Row(d, "mithril_block"), Row(d, "mithril_nugget")
    plain = {"minecraft:beacon_payment_items": False, f"{MOD}:mithril_tool_materials": False}
    for name, de, en, hard, colour, lore in (
            ("tin", "Zinn", "Tin", 3.0, "#c4c0ab", ("Mit Kupfer verschmolzen wird daraus Bronze", "Melted together with copper it becomes bronze")),
            ("titanium", "Titan", "Titanium", 4.0, "#8a93ad", ("Leicht wie Holz, hart wie Stahl", "Light as wood, hard as steel"))):
        swap = {"mithril": name}
        soft = {"minecraft:needs_iron_tool": False, "minecraft:needs_stone_tool": True} if name == "tin" else {}
        ores("mithril_ore", f"{name}_ore", f"{de}erz", f"{en} Ore", swap=swap, block={"hardness": hard}, tags=soft)
        ores("deepslate_mithril_ore", f"deepslate_{name}_ore", f"Tiefenschiefer-{de}erz", f"Deepslate {en} Ore", swap=swap, block={"hardness": hard + 1.5}, tags=soft)
        ores("mithril_block", f"{name}_block", f"{de}block", f"Block of {en}", swap=swap, block={"map_color": colour, "sound": {"pitch": 1.0}}, tags=soft)
        things("raw_mithril", f"raw_{name}", f"Roh{de.lower()}", f"Raw {en}", swap=swap, item=COMMON)
        things("mithril_ingot", f"{name}_ingot", f"{de}barren", f"{en} Ingot", swap=swap, item=COMMON, lore=[lore], tags=plain)
        family = {f"{p}{o}{s}": f"{p}{n}{s}" for o, n in (("mithril", name),) for p, s in (("", "_ore"), ("deepslate_", "_ore"), ("raw_", ""), ("", "_ingot"), ("", "_block"))}
        d.recipes(family, swap)
    ores("steel_block", "bronze_block", "Bronzeblock", "Block of Bronze", swap={"steel": "bronze"}, block={"map_color": "#b9793a"})
    things("steel_ingot", "bronze_ingot", "Bronzebarren", "Bronze Ingot", swap={"steel": "bronze"}, lore=[("Drei Teile Kupfer, ein Teil Zinn", "Three parts copper, one part tin")],
           tags={"minecraft:beacon_payment_items": False, f"{MOD}:repairs_morning_star": False, f"{MOD}:repairs_steel_armor": False, f"{MOD}:steel_tool_materials": False})
    d.recipes({"steel_ingot": "bronze_ingot", "steel_block": "bronze_block"}, {"steel": "bronze"})
    d.recipe("bronze_ingot", {"type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": ["minecraft:copper_ingot"] * 3 + [f"{MOD}:tin_ingot"],
                              "result": {"count": 4, "id": f"{MOD}:bronze_ingot"}}, unlock=["tin_ingot"])
    Row(d, "steel_lantern")("steel_lantern", "bronze_lantern", "Bronzelaterne", "Bronze Lantern", swap={"steel": "bronze"}, block={"map_color": "#b9793a"})
    d.recipe("bronze_lantern", {"type": "minecraft:crafting_shaped", "key": {"S": f"{MOD}:bronze_ingot", "T": "minecraft:torch"}, "pattern": [" S ", "STS", " S "],
                                "result": {"count": 2, "id": f"{MOD}:bronze_lantern"}}, unlock=["bronze_ingot"])


COMMON = {"components": {"minecraft:rarity": "common"}}


# =================================================================================================================== Edelsteine
def gems(d) -> None:
    ores, things = Row(d, "gemstone_block"), Row(d, "gemstone")
    first = Row(d, "deepslate_gemstone_ore")
    for name, de, en, colour, lore in (
            ("ruby", "Rubin", "Ruby", "#c2203a", ("Warm in der Hand, als käme er frisch aus der Glut", "Warm in the hand, as if fresh from the embers")),
            ("sapphire", "Saphir", "Sapphire", "#2a5ae0", ("Tief und klar wie das Meer, unter dem er wuchs", "Deep and clear as the sea it grew beneath"))):
        swap = {"gemstone": name}
        first("gemstone_ore", f"{name}_ore", f"{de}erz", f"{en} Ore", swap=swap)
        first("deepslate_gemstone_ore", f"deepslate_{name}_ore", f"Tiefenschiefer-{de}erz", f"Deepslate {en} Ore", swap=swap)
        ores("gemstone_block", f"{name}_block", f"{de}block", f"Block of {en}", swap=swap, block={"map_color": colour})
        things("gemstone", name, de, en, swap=swap, lore=[lore], tags={f"{MOD}:repairs_gemstone_crown": False})
        d.recipes({"gemstone": name, "gemstone_ore": f"{name}_ore", "deepslate_gemstone_ore": f"deepslate_{name}_ore", "gemstone_block": f"{name}_block"}, swap)
        deed(d, f"item_{name}", f"item.{MOD}.{name}", "underground")


# =================================================================================================================== Runen
def runes(d) -> None:
    swap = {"aetherit": "rune"}
    ores = Row(d, "deepslate_aetherit_ore")
    ores("aetherit_ore", "rune_ore", "Runenerz", "Rune Ore", swap=swap)
    ores("deepslate_aetherit_ore", "deepslate_rune_ore", "Tiefenschiefer-Runenerz", "Deepslate Rune Ore", swap=swap)
    d.copy("aetherit", "rune_shard", "Runensplitter", "Rune Shard", after="aetherit", tags={"c:gems/aetherit": False, "c:gems/rune": True},
           lore=[("Summt leise, wenn man ihn ans Ohr hält", "Hums softly when held to the ear")])
    for ore in ("rune_ore", "deepslate_rune_ore"):
        d.loot(ore, silky(ore, "rune_shard", 2, 4))
        for way, ticks in (("smelting", 200), ("blasting", 100)):
            d.recipe(f"rune_shard_from_{way}_{ore}", {"type": f"minecraft:{way}", "cookingtime": ticks, "experience": 1.0, "group": "rune_shard", "ingredient": f"{MOD}:{ore}",
                                                      "result": {"id": f"{MOD}:rune_shard"}}, unlock=[ore])
    deed(d, "mine_rune_ore", f"block.{MOD}.rune_ore", "wisteria")
    deed(d, "item_rune_shard", f"item.{MOD}.rune_shard", "wisteria")
    # Die Ziegel leuchten nur schwach, die Laterne so hell wie jede andere
    d.copy("aetherit_block", "rune_bricks", "Runenziegel", "Rune Bricks", after="mossy_medieval_stone_bricks", tags={"c:storage_blocks/aetherit": False, "minecraft:beacon_base_blocks": False},
           swap={"aetherit_block_glow": "rune_bricks_glow"}, block={"hardness": 2.5, "resistance": 8.0, "map_color": "#5b6280", "sound": {
               "break": "minecraft:block.deepslate_bricks.break", "step": "minecraft:block.deepslate_bricks.step", "place": "minecraft:block.deepslate_bricks.place",
               "hit": "minecraft:block.deepslate_bricks.hit"}})
    d.recipe("rune_bricks", {"type": "minecraft:crafting_shapeless", "category": "building", "ingredients": ["minecraft:polished_deepslate"] * 4 + [f"{MOD}:rune_shard"],
                             "result": {"count": 4, "id": f"{MOD}:rune_bricks"}}, unlock=["rune_shard"])
    d.copy("aetherit_lantern", "rune_lantern", "Runenlaterne", "Rune Lantern", swap=swap, after="aetherit_lantern", block={"map_color": "#5b6280"})
    d.recipe("rune_lantern", {"type": "minecraft:crafting_shaped", "key": {"R": f"{MOD}:rune_shard", "N": "minecraft:iron_nugget"}, "pattern": ["NNN", "NRN", "NNN"],
                              "result": {"id": f"{MOD}:rune_lantern"}}, unlock=["rune_shard"])


def silky(block: str, drop: str, low: int, high: int) -> list:
    """Behutsam abgebaut fällt der Block selbst, sonst `drop` (mit Glück mehr)."""
    count = [{"type": "minecraft:set_count", "count": {"type": "minecraft:uniform", "max": high, "min": low}}] if high > 1 else []
    return [{"rolls": 1, "entries": [{"type": "minecraft:alternatives", "children": [
        {"type": "minecraft:item", "condition": "minecraft:tool/can_silk_touch", "name": f"{MOD}:{block}"},
        {"type": "minecraft:item", "name": f"{MOD}:{drop}", "modifier": [*count, {"type": "minecraft:apply_bonus", "enchantment": "minecraft:fortune", "formula": "minecraft:ore_drops"},
                                                                       {"type": "minecraft:explosion_decay"}]}]}]}]


# =================================================================================================================== Fossilien
def fossils(d) -> None:
    faces = lambda base, special: {side: {"cullface": side, "texture": special.get(side, base)} for side in ("down", "east", "north", "south", "up", "west")}  # noqa: E731
    cube = {"from": [0, 0, 0], "to": [16, 16, 16]}
    d.json(f"assets/{MOD}/models/block/dragon_fossil.json", {"parent": "minecraft:block/block", "elements": [
        {"faces": faces("#base", {}), **cube}, {"faces": faces("#side", {"up": "#top", "down": "#top", "north": "#jaw"}), **cube}],
        "textures": {"base": "minecraft:block/stone", "particle": "minecraft:block/stone", **{k: f"{MOD}:block/dragon_fossil_{k}" for k in ("side", "top", "jaw")}}})
    d.copy("aetherit_ore", "dragon_fossil", "Drachenfossil", "Dragon Fossil", after="deepslate_aetherit_ore", swap={"aetherit": "dragon_fossil"}, block={"looks": [{
        "light": 0, "occludes": True, "shape": [[0, 0, 0, 16, 16, 16]], "collision": [[0, 0, 0, 16, 16, 16]]}]})
    # … und im Rostfels des Drachenfriedhofs (dazu_land.py)
    rusty = json.loads(d.read(f"assets/{MOD}/models/block/dragon_fossil.json"))
    rusty["textures"].update({"base": f"{MOD}:block/rust_rock", "particle": f"{MOD}:block/rust_rock"})
    d.shape("rust_dragon_fossil", rusty)
    d.copy("aetherit_ore", "rust_dragon_fossil", "Drachenfossil im Rostfels", "Rust Rock Dragon Fossil", after="dragon_fossil", swap={"aetherit": "dragon_fossil"}, deeds=False,
           block={"map_color": "#8d4734", "looks": [{"light": 0, "occludes": True, "shape": [[0, 0, 0, 16, 16, 16]], "collision": [[0, 0, 0, 16, 16, 16]]}]})
    tooth = {"type": "minecraft:item", "name": f"{MOD}:fossil_tooth", "condition": {
        "type": "minecraft:all_of", "terms": [{"type": "minecraft:inverted", "term": "minecraft:tool/can_silk_touch"}, {"type": "minecraft:random_chance", "chance": 0.08}]}}
    for ore in ("dragon_fossil", "rust_dragon_fossil"):
        d.loot(ore, [*silky(ore, "fossil_bone", 1, 2), {"rolls": 1, "entries": [tooth]}])
    deed(d, "mine_dragon_fossil", f"block.{MOD}.dragon_fossil", "graveyard")
    things = Row(d, "draconium")
    for name, de, en, lore in (("fossil_bone", "Fossiler Knochen", "Fossil Bone", ("Älter als jedes Königreich", "Older than any kingdom")),
                               ("fossil_tooth", "Fossiler Drachenzahn", "Fossil Dragon Tooth", ("Der Zahn eines Drachen aus der ersten Zeit", "The tooth of a dragon from the first age"))):
        things("aetherit", name, de, en, lore=[lore], tags={"c:gems/aetherit": False}, item={"components": {"minecraft:rarity": "uncommon" if "tooth" in name else "common"}})
        deed(d, f"item_{name}", f"item.{MOD}.{name}", "graveyard")
    d.recipe("bone_meal_from_fossil_bone", {"type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": [f"{MOD}:fossil_bone"],
                                            "result": {"count": 4, "id": "minecraft:bone_meal"}}, unlock=["fossil_bone"])
    swap, names = {"faestone_bricks": "fossil_bricks", "faestone_brick": "fossil_brick"}, {}
    walls = Row(d, "rune_bricks")
    for part, de, en in (("bricks", "Fossilziegel", "Fossil Bricks"), ("brick_stairs", "Fossilziegeltreppe", "Fossil Brick Stairs"),
                         ("brick_slab", "Fossilziegelstufe", "Fossil Brick Slab"), ("brick_wall", "Fossilziegelmauer", "Fossil Brick Wall")):
        names[f"faestone_{part}"] = f"fossil_{part}"
        walls(f"faestone_{part}", f"fossil_{part}", de, en, swap=swap, block={"map_color": "#cdb38b"})
    d.recipes(names, swap)
    d.recipe("fossil_bricks", {"type": "minecraft:crafting_shaped", "category": "building", "key": {"F": f"{MOD}:fossil_bone", "S": ["minecraft:sandstone", "minecraft:red_sandstone"]}, "pattern": ["FS", "SF"],
                               "result": {"count": 4, "id": f"{MOD}:fossil_bricks"}}, unlock=["fossil_bone"])
