"""Ausrüstung nur für Bedrock: Bronze (vor Eisen), Titan (vor Diamant, leicht), Rubinklinge, Saphirspeer und sechs Schmuckstücke – mit Rezepten, Beute,
Händlern und Erfolgen. Bilder malt dazu_kampf_art.py, die 3D-Formen baut dazu_kampf_form.py, die Fähigkeiten stehen in bp/scripts/gear/gems.js.

Zahlen wie in Java: Der Schaden eines Hiebs ist die Zahl hier plus eins (die Faust)."""
from __future__ import annotations

import copy
import json

from PIL import Image

from . import dazu_kampf_art as art
from . import dazu_kampf_form as form
from .common import MOD

OWN = f"{MOD}:"
#: Satz -> Rang der Werkzeuge (was sie nicht schaffen), Tempo beim Abbau, Haltbarkeit, Verzauberbarkeit, Schaden und Schlagtempo je Stück, Rüstung je Teil,
#: Härte, Haltbarkeit der Rüstung (mal 11, 16, 15, 13), Verzauberbarkeit der Rüstung, Zuschläge je Teil
SETS = {
    "bronze": {"de": "Bronze", "en": "Bronze", "rank": "stone", "speed": 5.5, "uses": 200, "magic": 16, "rarity": "common",
               "hits": {"sword": (4.5, -2.4), "axe": (6.5, -3.15), "pickaxe": (2.5, -2.8), "shovel": (2.5, -3.0), "hoe": (0.0, -1.5)},
               "armor": (2, 5, 4, 1), "tough": 0.0, "plates": 13, "armor_magic": 12, "extra": []},
    "titanium": {"de": "Titan", "en": "Titanium", "rank": "iron", "speed": 7.5, "uses": 900, "magic": 14, "rarity": "uncommon",
                 "hits": {"sword": (5.5, -2.25), "axe": (8.0, -2.95), "pickaxe": (3.5, -2.7), "shovel": (3.5, -2.9), "hoe": (0.0, 0.0)},
                 "armor": (3, 6, 5, 3), "tough": 0.5, "plates": 36, "armor_magic": 11, "extra": [("movement_speed", 0.03, "add_multiplied_base")]},
}
TOOLS = {"sword": ("schwert", "Sword"), "axe": ("axt", "Axe"), "pickaxe": ("spitzhacke", "Pickaxe"), "shovel": ("schaufel", "Shovel"), "hoe": ("hacke", "Hoe")}
PIECES = {"helmet": ("helm", "Helmet", "head", 11), "chestplate": ("harnisch", "Chestplate", "chest", 16), "leggings": ("beinschutz", "Leggings", "legs", 15),
          "boots": ("stiefel", "Boots", "feet", 13)}
#: Schmuck: Name -> (Platz, deutsch, englisch, Seltenheit, Werte, Beschreibung)
JEWELS = {
    "ruby_ring": ("ring", "Rubinring", "Ruby Ring", "uncommon", {"melee": 0.08, "burning_time": -0.25},
                  ("Der Stein nimmt die Glut auf, bevor sie die Haut erreicht.", "The stone drinks the embers before they reach the skin.")),
    "sapphire_ring": ("ring", "Saphirring", "Sapphire Ring", "uncommon", {"mana": 30.0},
                      ("In seiner Tiefe ist Platz für mehr, als man ihm ansieht.", "Its depths hold more than meets the eye.")),
    "ruby_amulet": ("necklace", "Rubinamulett", "Ruby Amulet", "uncommon", {"max_health": 4.0},
                    ("Schlägt leise mit, wie ein zweites Herz.", "Beats softly along, like a second heart.")),
    "sapphire_amulet": ("necklace", "Saphiramulett", "Sapphire Amulet", "uncommon", {"mana_regen": 0.2},
                        ("Wie eine Quelle, die nie ganz versiegt.", "Like a spring that never quite runs dry.")),
    "rune_bracelet": ("bracelet", "Runenarmreif", "Rune Bracelet", "rare", {"spell": 0.06},
                      ("Die Zeichen glimmen auf, kurz bevor ein Zauber gelingt.", "The signs light up just before a spell succeeds.")),
    "dragon_tooth_necklace": ("necklace", "Drachenzahnkette", "Dragon Tooth Necklace", "rare", {"dragon": 0.08, "luck": 1.0},
                              ("Drachen erkennen den Zahn – und zögern einen Herzschlag lang.", "Dragons know the tooth – and hesitate for a heartbeat.")),
}
#: Werte, die es am Zubehör der Java-Mod nicht gibt: Name -> (Art der Anzeige, deutsch, englisch)
STATS = {"melee": ("percent", "%s %% Nahkampfschaden", "%s%% Melee Damage"), "mana": ("number", "%s Mana", "%s Mana"), "mana_regen": ("percent", "%s %% Manaerholung", "%s%% Mana Regeneration"),
         "spell": ("percent", "%s %% Zauberschaden", "%s%% Spell Damage"), "dragon": ("percent", "%s %% Schaden an Drachen", "%s%% Damage to Dragons")}
WORN_AT = {"ring": "strength_ring", "necklace": "moon_amulet", "bracelet": "force_bracelet"}


def fill(d) -> None:
    pictures(d)
    last = "steel_boots"
    for name, row in SETS.items():
        last = suit(d, name, row, last)
    specials(d)
    jewels(d)
    recipes(d)
    loot(d)


def pictures(d) -> None:
    for name in art.TOOLS:
        d.image(f"item/{name}", art.tool(name))
        HANDS[name], plain, glow = form.model(name)
        d.image(f"item/{name}_model", plain)
        d.image(f"item/{name}_model_glow", glow)
    for name in art.SUITS:
        d.image(f"item/{name}", art.suit(name))
    for name in art.JEWELS:
        d.image(f"item/{name}", art.jewel(name))
    for name, (outer, inner) in art.worn().items():
        d.image(f"entity/equipment/humanoid/{name}", outer)
        d.image(f"entity/equipment/humanoid_leggings/{name}", inner)
        sheet = form.parts_sheet(name)
        d.image(f"entity/equipment_parts/{name}", sheet)
        d.image(f"entity/equipment_parts/{name}_glow", Image.new("RGBA", sheet.size))


#: Name -> das Modell für die Hand
HANDS = {}


def held(d, name: str) -> None:
    d.json(f"assets/{MOD}/models/item/{name}_in_hand.json", HANDS[name])


def hit(damage: float, speed: float) -> list:
    return [{"type": "minecraft:attack_damage", "id": "minecraft:base_attack_damage", "amount": damage, "operation": "add_value", "slot": "mainhand"},
            {"type": "minecraft:attack_speed", "id": "minecraft:base_attack_speed", "amount": speed, "operation": "add_value", "slot": "mainhand"}]


def deed(d, name: str, folder: str, words: dict) -> None:
    """Ein Erfolg der Rüstkammer nach dem Muster eines vorhandenen: `words` ersetzt ganze Wörter."""
    d.json(f"data/{MOD}/advancement/armoury/{name}.json", d.mover(words)(d.read(f"data/{MOD}/advancement/armoury/{folder}.json")))


# ------------------------------------------------------------------------------------------------ Bronze und Titan
def suit(d, name: str, row: dict, last: str) -> str:
    swap, metal = {"steel": name}, f"{name}_ingot"
    d.tag(f"{MOD}:{name}_tool_materials", metal)
    d.tag(f"{MOD}:repairs_{name}_armor", metal)
    for tool, (de, en) in TOOLS.items():
        new, old = f"{name}_{tool}", f"steel_{tool}"
        parts = {"minecraft:max_damage": row["uses"], "minecraft:enchantable": {"value": row["magic"]}, "minecraft:attribute_modifiers": hit(*row["hits"][tool]),
                 "minecraft:rarity": row["rarity"]}
        if tool != "sword":
            rules = json.loads(json.dumps(d.java["items"][OWN + old]["components"]["minecraft:tool"]).replace("incorrect_for_iron_tool", f"incorrect_for_{row['rank']}_tool"))
            for rule in rules["rules"]:
                if "speed" in rule:
                    rule["speed"] = row["speed"]
            parts["minecraft:tool"] = rules
        d.copy(old, new, row["de"] + de, f"{row['en']} {en}", swap=swap, item={"components": parts}, after=last)
        held(d, new)
        last = new
    if name == "bronze":
        last = spear(d, "bronze_spear", "Bronzespeer", "Bronze Spear", 1.5, 18, 0.9, (12, 64, 8.5, 150, 238), row, last)
    else:
        d.copy("nightsteel_dagger", "titanium_dagger", "Titandolch", "Titanium Dagger", swap={"nightsteel": name}, after=last, item={"components": {
            "minecraft:max_damage": row["uses"], "minecraft:enchantable": {"value": row["magic"]}, "minecraft:attribute_modifiers": hit(3.5, -1.4),
            "minecraft:rarity": row["rarity"], "minecraft:lore": []}}, lore=[("Leicht und schnell: zwei Stiche, wo ein Schwert einmal schlägt", "Light and quick: two stabs for every swing of a sword")])
        held(d, "titanium_dagger")
        last = "titanium_dagger"
    lore = {"bronze": None, "titanium": [("Leicht: je Teil +3 % Tempo", "Light: +3% speed per piece"),
                                         ("Voller Satz: weiche Landung – Stürze schaden nur halb so viel", "Full set: soft landing – falls hurt only half as much")]}[name]
    for (piece, (de, en, slot, share)), points in zip(PIECES.items(), row["armor"]):
        new, mark = f"{name}_{piece}", f"minecraft:armor.{piece}"
        more = [("armor", float(points), "add_value")] + ([("armor_toughness", row["tough"], "add_value")] if row["tough"] else []) + row["extra"]
        d.copy(f"steel_{piece}", new, row["de"] + de, f"{row['en']} {en}", swap=swap, after=last, lore=lore, item={"components": {
            "minecraft:max_damage": row["plates"] * share, "minecraft:enchantable": {"value": row["armor_magic"]}, "minecraft:rarity": row["rarity"],
            "minecraft:attribute_modifiers": [{"type": f"minecraft:{kind}", "id": mark, "amount": amount, "operation": how, "slot": slot} for kind, amount, how in more]}})
        last = new
    deed(d, f"suit_{name}", "suit_steel", {"steel": name, "steel_chestplate": f"{name}_chestplate", "suit_steel": f"suit_{name}"})
    d.text(f"advancements.{MOD}.armoury.suit_{name}.title", *{"bronze": ("Wie in alter Zeit", "Like the Days of Old"), "titanium": ("Leicht gerüstet", "Travelling Light")}[name])
    return last


def spear(d, name: str, de: str, en: str, damage: float, ticks: int, force: float, charge: tuple, row: dict, last: str, lore=None) -> str:
    """Ein Speer wie die von Minecraft: `ticks` dauert ein Stoß; `charge` ist der Anlauf – Verzögerung, wie lange er vom Pferd wirft (und ab welchem Tempo), wie
    lange er zurückstößt und wie lange er verletzt."""
    delay, throw, pace, push, wound = charge
    d.tabs.setdefault(f"{MOD}:equipment", []).append([OWN + last, OWN + name])
    d.copy("tide_spear", name, de, en, tab=False, lore=lore or [], item={"class": ["kaw.item.SpearItem"], "components": {
        "minecraft:max_damage": row["uses"], "minecraft:enchantable": {"value": row["magic"]}, "minecraft:rarity": row["rarity"], "minecraft:attribute_modifiers": hit(damage, round(20 / ticks - 4, 3)),
        "minecraft:attack_animation": {"duration": ticks}, "minecraft:repairable": {"items": f"#{MOD}:{name.split('_')[0]}_tool_materials"},
        "minecraft:kinetic_weapon": {"delay_ticks": delay, "damage_multiplier": force, "dismount_conditions": {"max_duration_ticks": throw, "min_speed": pace},
                                     "knockback_conditions": {"max_duration_ticks": push}, "damage_conditions": {"max_duration_ticks": wound}}}})
    held(d, name)
    return name


# ------------------------------------------------------------------------------------------------ Rubinklinge und Saphirspeer
def specials(d) -> None:
    d.copy("ember_fang_blade", "ruby_blade", "Rubinklinge", "Ruby Blade", after="flame_whip", item={"class": ["kaw.item.RubyBladeItem"], "components": {
        "minecraft:max_damage": 1200, "minecraft:enchantable": {"value": 16}, "minecraft:rarity": "rare", "minecraft:attribute_modifiers": hit(6.5, -2.4),
        "minecraft:repairable": {"items": f"#{MOD}:ruby_tool_materials"}, "minecraft:damage_resistant": {"types": "#minecraft:is_fire"}}},
        lore=[("Aus einem einzigen Rubin geschliffen, in Gold gefasst", "Cut from a single ruby, set in gold"),
              ("Treffer setzen kurz in Brand", "Hits briefly set foes ablaze"),
              ("Benutzen: Glutstoß – eine Welle aus Hitze fegt alles vor dir zurück", "Use: ember blast – a wave of heat hurls back everything before you")])
    held(d, "ruby_blade")
    d.tag(f"{MOD}:ruby_tool_materials", "ruby")
    row = {"uses": 1200, "magic": 15, "rarity": "rare"}
    spear(d, "sapphire_spear", "Saphirspeer", "Sapphire Spear", 3.0, 21, 1.075, (10, 60, 7.5, 130, 200), row, "ruby_blade", lore=[
        ("In seiner Spitze steht die Flut still", "In its tip the tide stands still"),
        ("Jeder Treffer gibt 4 Mana zurück", "Every hit restores 4 mana"),
        ("Benutzen: Wasserschild – fängt 6 Schaden ab, dann ruht er 15 Sekunden", "Use: water shield – absorbs 6 damage, then rests for 15 seconds")])
    d.tag(f"{MOD}:sapphire_tool_materials", "sapphire")


# ------------------------------------------------------------------------------------------------ Schmuck
def shown(kind: str, value: float) -> dict:
    """Eine Zeile des Tooltips, geschrieben wie bei den Teilen der Java-Mod."""
    share = kind in ("burning_time",) or STATS.get(kind, ("",))[0] == "percent"
    number = value * 100 if share else value / 2 if kind == "max_health" else value
    return {"text": " ", "extra": [{"translate": f"accessory.{MOD}.stat.{kind}", "with": [f"{number:+g}"]}], "color": "blue"}


def jewels(d) -> None:
    for kind, (_, de, en) in STATS.items():
        d.text(f"accessory.{MOD}.stat.{kind}", de, en)
    last = "vitality_belt"
    for name, (slot, de, en, rarity, stats, lore) in JEWELS.items():
        old = WORN_AT[slot]
        d.copy(old, name, de, en, after=last, item={"components": {"minecraft:rarity": rarity}}, tooltip=[
            {"translate": f"lore.{MOD}.{name}.1", "color": "gray", "italic": True}, "", {"translate": f"accessory.{MOD}.worn_as.{slot}", "color": "gray"},
            *(shown(*s) for s in stats.items()), {"translate": f"accessory.{MOD}.hint", "with": [{"keybind": f"key.{MOD}.accessories"}], "color": "dark_gray"}])
        d.text(f"lore.{MOD}.{name}.1", *lore)
        deed(d, f"jewel_{name}", f"jewel_{old}", {old: name})
        last = name


# ------------------------------------------------------------------------------------------------ Rezepte
def craft(d, result: str, pattern: list, unlock: str, category="equipment", **key) -> None:
    full = lambda i: i if ":" in i else OWN + i  # noqa: E731
    d.recipe(result, {"type": "minecraft:crafting_shaped", "category": category, "key": {k: full(v) for k, v in key.items()}, "pattern": pattern,
                      "result": {"id": OWN + result}}, unlock=[unlock])


def recipes(d) -> None:
    stick, leather = "minecraft:stick", "minecraft:leather"
    # Bronze: so einfach wie Stein und Eisen
    m = {"M": "bronze_ingot"}
    for name, pattern in {"sword": ["M", "M", "S"], "axe": ["MM", "MS", " S"], "pickaxe": ["MMM", " S ", " S "], "shovel": ["M", "S", "S"], "hoe": ["MM", " S", " S"],
                          "spear": ["  M", " S ", "S  "]}.items():
        craft(d, f"bronze_{name}", pattern, "bronze_ingot", S=stick, **m)
    for name, pattern in {"helmet": ["MMM", "M M"], "chestplate": ["M M", "MMM", "MMM"], "leggings": ["MMM", "M M", "M M"], "boots": ["M M", "M M"]}.items():
        craft(d, f"bronze_{name}", pattern, "bronze_ingot", **m)
    # Titan: wie Stahl mit verstärktem Griff, die Rüstung mit Leder gefüttert
    for name in (*TOOLS, *PIECES):
        d.recipe(f"titanium_{name}", json.loads(d.mover({"steel": "titanium"})(d.read(f"data/{MOD}/recipe/steel_{name}.json"))), unlock=["titanium_ingot"])
    craft(d, "titanium_dagger", ["N", "L"], "titanium_ingot", N="titanium_ingot", L=leather)
    # Die beiden besonderen Waffen wachsen aus denen darunter
    craft(d, "ruby_blade", [" R ", "RBR", "GTG"], "ruby", R="ruby", B="ruby_block", G="minecraft:gold_ingot", T="titanium_sword")
    craft(d, "sapphire_spear", [" R ", "RBR", "ITI"], "sapphire", R="sapphire", B="sapphire_block", I="titanium_ingot", T="bronze_spear")
    ring, chain = [" G ", "B B", " B "], ["K K", " S ", " G "]
    craft(d, "ruby_ring", ring, "ruby", G="ruby", B="minecraft:gold_ingot")
    craft(d, "sapphire_ring", ring, "sapphire", G="sapphire", B="titanium_ingot")
    craft(d, "ruby_amulet", chain, "ruby", G="ruby", S="minecraft:gold_block", K="minecraft:iron_chain")
    craft(d, "sapphire_amulet", chain, "sapphire", G="sapphire", S="titanium_ingot", K="minecraft:iron_chain")
    craft(d, "rune_bracelet", ["RBR", "B B"], "rune_shard", R="rune_shard", B="titanium_ingot")
    craft(d, "dragon_tooth_necklace", ["L L", "FBF", " T "], "fossil_tooth", L=leather, F="fossil_bone", B="bronze_ingot", T="fossil_tooth")


# ------------------------------------------------------------------------------------------------ Truhen
#: Liegt das eine in einer Truhe, liegt dort nun auch das andere: (Vorbild, neu, Anteil seines Gewichts). Bronze ersetzt nichts, Titan bleibt selten.
FOUND = [("iron_sword", "bronze_sword", .5), ("iron_sword", "bronze_spear", .34), ("iron_axe", "bronze_axe", .5), ("iron_helmet", "bronze_helmet", .5), ("iron_chestplate", "bronze_chestplate", .5),
         ("iron_leggings", "bronze_leggings", .5), ("iron_boots", "bronze_boots", .5), ("steel_sword", "titanium_sword", .34), ("steel_sword", "titanium_dagger", .34),
         ("steel_axe", "titanium_axe", .5), ("steel_helmet", "titanium_helmet", .34), ("steel_chestplate", "titanium_chestplate", .34),
         ("strength_ring", "ruby_ring", 1), ("strength_ring", "sapphire_ring", 1), ("life_ring", "ruby_amulet", 1), ("life_ring", "sapphire_amulet", 1)]


def loot(d) -> None:
    for folder in ("chests", "gameplay"):
        for path, text in d._all(f"data/{MOD}/loot_table/{folder}").items():
            if not any(f':{old}"' in text for old, *_ in FOUND):
                continue
            table, touched = json.loads(text), False
            for pool in table.get("pools", []):
                have = {str(e.get("name", "")).split(":")[-1]: e for e in pool["entries"]}
                for old, new, share in FOUND:
                    if old in have and new not in have:
                        entry = copy.deepcopy(have[old])
                        entry["name"] = OWN + new
                        entry["weight"] = max(1, round(entry.get("weight", 1) * share))
                        pool["entries"].append(entry)
                        touched = True
            if touched:
                d.json(path, table)


# ------------------------------------------------------------------------------------------------ Händler
#: Wer was anbietet: Art des Händlers -> [(kauft er statt zu verkaufen?, Ding, Anzahl, Bronzemünzen)] (Eisenschwert 18, Stahlschwert 40)
OFFERS = {
    "citizen/smith": [(False, "bronze_sword", 1, 14), (False, "titanium_sword", 1, 90), (False, "titanium_dagger", 1, 65), (True, "tin_ingot", 4, 7), (True, "titanium_ingot", 1, 9)],
    "villager/weaponsmith": [(False, "bronze_sword", 1, 14), (False, "bronze_spear", 1, 14), (False, "bronze_axe", 1, 16), (True, "tin_ingot", 4, 7)],
    "villager/toolsmith": [(False, "bronze_pickaxe", 1, 18), (False, "bronze_shovel", 1, 9), (True, "tin_ingot", 4, 7), (True, "titanium_ingot", 1, 9)],
    "villager/armorer": [(False, "bronze_helmet", 1, 14), (False, "bronze_chestplate", 1, 30), (False, "bronze_leggings", 1, 24), (False, "bronze_boots", 1, 11),
                         (False, "titanium_chestplate", 1, 190), (True, "titanium_ingot", 1, 9)],
    "citizen/merchant": [(False, "sapphire_ring", 1, 170), (True, "ruby", 1, 14), (True, "sapphire", 1, 14)],
}


def deal(offers: dict) -> None:
    """Hängt die Angebote an die Listen aus Java (town.py)."""
    for who, rows in OFFERS.items():
        group, name = who.split("/")
        found = offers[group].get(name)
        if found is None:
            raise SystemExit(f"dazu_kampf: Händler {who} gibt es nicht")
        new = [{"give": {"id": OWN + thing, "count": count}, "giveCoins": 0, "get": None, "getCoins": coins} if buys else
               {"give": None, "giveCoins": coins, "get": {"id": OWN + thing, "count": count}, "getCoins": 0} for buys, thing, count, coins in rows]
        for variant in ([found] if group == "citizen" else found):
            variant += new
