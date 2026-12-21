#!/usr/bin/env python3
"""
Plastische Modelle aus Gegenstandsbildern ("Relief", seit 0.80).

Ein flaches Bild (16 x 16) wird zu einem Körper mit Tiefe: Jedes sichtbare Pixel wird ein Quader, und je weiter es vom Rand
der Form entfernt ist, desto dicker ist er – der Rand bleibt ein Pixel stark (wie bei den Gegenständen von Minecraft), die
Mitte wölbt sich bis zu vier Pixel. So liegt ein Totem wie ein geschnitztes Götzenbild in der Hand und ein Apfel wie eine
Frucht, statt wie ein Stück Papier. Vorder- und Rückseite zeigen das Bild (hinten gespiegelt, wie bei Minecraft), die Kanten
und Stufen die Farbe des jeweiligen Randpixels.

Gleich dicke Pixel werden zu möglichst großen Rechtecken zusammengefasst; Seitenflächen entstehen nur, wo wirklich eine
Kante frei liegt. Das Modell erbt von "minecraft:item/generated" (oder "item/handheld") – also dieselbe Haltung in Hand, am
Boden und im Rahmen – und ersetzt nur die Gestalt. Im Inventar bleibt das flache Bild (siehe ModModelProvider.relief).

Aufruf:  python3 tools/relief_models.py            schreibt alle Modelle nach src/main/resources/.../models/item/relief/
         python3 tools/relief_models.py --check    prüft nur (Zahl der Quader)
"""
from __future__ import annotations

import json
import os
import sys

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TEXTURES = os.path.join(ROOT, "src/main/resources/assets/kingdomsatwar/textures")
MODELS = os.path.join(ROOT, "src/main/resources/assets/kingdomsatwar/models/item/relief")

# Gegenstand -> (Elternmodell, größte halbe Dicke in Pixeln, Zuwachs je Pixel Abstand vom Rand)
ITEMS: dict[str, tuple[str, float, float]] = {
    "totem_ember": ("minecraft:item/generated", 2.0, 0.5),
    "totem_frost": ("minecraft:item/generated", 2.0, 0.5),
    "totem_storm": ("minecraft:item/generated", 2.0, 0.5),
    "totem_stone": ("minecraft:item/generated", 2.5, 0.5),
    "totem_grove": ("minecraft:item/generated", 2.0, 0.5),
    "totem_tide": ("minecraft:item/generated", 2.0, 0.5),
    "totem_shadow": ("minecraft:item/generated", 2.0, 0.5),
    "totem_void": ("minecraft:item/generated", 2.0, 0.5),
    "totem_creator": ("minecraft:item/generated", 2.0, 0.5),
    "dragon_apple": ("minecraft:item/generated", 3.5, 0.75),
    "star_apple": ("minecraft:item/generated", 3.5, 0.75),
    "shadow_apple": ("minecraft:item/generated", 3.5, 0.75),
    "immortal_apple": ("minecraft:item/generated", 3.5, 0.75),
    # Fischbeutel (0.81): prall gefüllt
    "fish_bag": ("minecraft:item/generated", 3.0, 0.75),
    # die Rucksack-Erweiterung (2.0): eine pralle Bügeltasche (die Rucksäcke selbst haben echte 3D-Modelle,
    # siehe tools/backpack_models.py)
    "backpack_upgrade": ("minecraft:item/generated", 2.5, 0.75),
    # der Sternenbogen (0.99): ruhend und drei Stufen gespannt, gehalten wie der Bogen von Minecraft
    "star_bow": ("minecraft:item/bow", 0.75, 0.5),
    "star_bow_pulling_0": ("minecraft:item/bow", 0.75, 0.5),
    "star_bow_pulling_1": ("minecraft:item/bow", 0.75, 0.5),
    "star_bow_pulling_2": ("minecraft:item/bow", 0.75, 0.5),
    # die Wurfwaffen (2.5.0): gehalten wie Werkzeug, flach wie eine Klinge; die Bola wie ein Gegenstand. Den Wurfspeer hält man
    # wie die Speere von Minecraft – lang, nach einem eigenen Bild (32 x 32); beim Ausholen wie den Dreizack (javelin_throwing)
    "throwing_knife": ("minecraft:item/handheld", 0.75, 0.5),
    "throwing_axe": ("minecraft:item/handheld", 1.0, 0.5),
    "javelin": ("minecraft:item/handheld", 0.75, 0.5),
    "javelin_in_hand": ("minecraft:item/spear_in_hand", 0.75, 0.5),
    "bola": ("minecraft:item/generated", 1.5, 0.75),
    # die Stechpuppe (2.5.2): in der Hand wie ein Rüstungsständer, nur plastisch
    "quintain": ("minecraft:item/generated", 1.25, 0.5),
    # die Waffen der Dungeons (3.2.5): Gruftklinge und Gezeitenanker wie Schwerter, der Frostspeer wie der Wurfspeer
    "crypt_blade": ("minecraft:item/handheld", 0.75, 0.5),
    "tide_anchor": ("minecraft:item/handheld", 1.0, 0.5),
    "frost_spear": ("minecraft:item/handheld", 0.75, 0.5),
    "frost_spear_in_hand": ("minecraft:item/spear_in_hand", 0.75, 0.5),
    # die Waffen der Dungeonarten (3.2.7): Sichel, Hammer und Dolch wie Schwerter, der Raureifbogen wie der Sternenbogen
    "grave_sickle": ("minecraft:item/handheld", 0.75, 0.5),
    "ember_hammer": ("minecraft:item/handheld", 1.25, 0.5),
    "tide_dagger": ("minecraft:item/handheld", 0.75, 0.5),
    "rime_bow": ("minecraft:item/bow", 0.75, 0.5),
    "rime_bow_pulling_0": ("minecraft:item/bow", 0.75, 0.5),
    "rime_bow_pulling_1": ("minecraft:item/bow", 0.75, 0.5),
    "rime_bow_pulling_2": ("minecraft:item/bow", 0.75, 0.5),
    # die Meteorarmbrust (1.0 Beta 11): ruhend, drei Stufen gespannt, geladen – gehalten wie die Armbrust von Minecraft
    "meteor_crossbow": ("minecraft:item/crossbow", 0.75, 0.5),
    "meteor_crossbow_pulling_0": ("minecraft:item/crossbow", 0.75, 0.5),
    "meteor_crossbow_pulling_1": ("minecraft:item/crossbow", 0.75, 0.5),
    "meteor_crossbow_pulling_2": ("minecraft:item/crossbow", 0.75, 0.5),
    "meteor_crossbow_arrow": ("minecraft:item/crossbow", 0.75, 0.5),
    "meteor_crossbow_firework": ("minecraft:item/crossbow", 0.75, 0.5),
    # der Chepesch des Sandgrabs (3.3.3): wie ein Schwert
    "khopesh": ("minecraft:item/handheld", 0.75, 0.5),
    # der Giftzahn des Spinnennests (3.3.4): ein Dolch, wie ein Schwert
    "venom_fang": ("minecraft:item/handheld", 0.75, 0.5),
    # die Sporenkeule der Pilzhöhle (3.3.5): wie ein Schwert, der Pilzhut gewölbt
    "spore_club": ("minecraft:item/handheld", 1.0, 0.5),
    # der Aufziehschlüssel des Uhrwerks (3.3.6): wie ein Schwert, Bart und Zahnrad plastisch
    "wind_key": ("minecraft:item/handheld", 0.75, 0.5),
}
# Gegenstände mit eigener Haltung (siehe unten), die nicht wie Götzenbild oder Apfel in fremder Hand liegen
OWN_HOLD = {"throwing_knife", "throwing_axe", "javelin", "javelin_in_hand", "bola", "crypt_blade", "tide_anchor", "frost_spear",
            "frost_spear_in_hand", "grave_sickle", "ember_hammer", "tide_dagger", "khopesh", "venom_fang", "spore_club", "wind_key"}

# Seit 0.88: die übrigen Gegenstände, die man in die Hand nimmt – Barren, Steine, Schuppen, Monsterteile, Runen, Münzen,
# Essen und Trinken, Hörner, Kronen, Laternen … (nicht: Fische, Spawn-Eier, Pflanzen, Saatgut, Bausätze, Pläne und Papier).
# Gruppe -> (größte halbe Dicke, Zuwachs je Pixel Abstand vom Rand), dann die Gegenstände der Gruppe.
GROUPS: dict[tuple[float, float], list[str]] = {
    (1.25, 0.5): [  # Barren und Erze: kantig, gleichmäßig dick
        "abyssite_ingot", "moonsilver_ingot", "nightsteel_ingot", "steel_ingot", "raw_moonsilver", "raw_nightsteel", "steel_blend",
        "sky_iron_ingot", "raw_sky_iron",
        "draconium", "konterit", "carbon", "wyvernit", "aetherit", "moonsilver_nugget", "reinforced_handle", "siege_stone",
        # die Erze von 2.0
        "raw_mithril", "mithril_ingot", "mithril_nugget", "raw_sea_silver", "sea_silver_ingot", "raw_chaos_iron", "chaos_iron_ingot", "salt",
        # Meteoreisen (2.4.2)
        "raw_meteoric_iron", "meteoric_iron_ingot",
    ],
    (1.5, 0.5): [   # Steine, Kristalle, Splitter
        "gemstone", "abyssite_shard", "star_shard", "void_shard", "glitch_shard", "night_crystal_shard", "soul_crystal", "moonstone", "aquamarine", "dusk_quartz",
        "chronit", "fire_opal", "phasit", "echo_crystal", "mana_crystal", "heart_crystal", "rose_quartz",
        "molten_glob", "shadow_heart", "bog_heart", "aether_core", "shadow_essence", "creator_spark",
        "earth_seal_shard", "fire_seal_shard", "ice_seal_shard", "lightning_seal_shard", "nature_seal_shard", "water_seal_shard",
        "blood_moon_shard",
        # Manuels Würfel (3.2.8): ein Zwanzigseiter, in fremder Hand aufrecht vor sich, die Zahl nach vorn
        "master_die",
        # der Edelstein der Krone der alten Könige (3.3.9)
        "crown_gem",
        # die Vulkanasche (3.7.1): ein Häufchen mit einem Keimling
        "volcanic_ash",
    ],
    (1.0, 0.5): [   # flache Dinge: Schuppen, Münzen, Runen, Tafeln, Muscheln
        "earth_dragon_scale", "fire_dragon_scale", "ice_dragon_scale", "lightning_dragon_scale", "nature_dragon_scale",
        "water_dragon_scale", "ember_scale", "bronze_coin", "silver_coin", "gold_coin",
        "earth_rune", "fire_rune", "ice_rune", "lightning_rune", "nature_rune", "water_rune",
        "earth_spell_tablet", "fire_spell_tablet", "ice_spell_tablet", "lightning_spell_tablet", "nature_spell_tablet",
        "water_spell_tablet", "creator_halo", "creator_rings",
        # die Archäologie (3.3.9): die alte Münze und die Tontafel
        "ancient_coin", "clay_tablet",
        "reinforced_leather",
    ],
    (1.75, 0.5): [  # Essen und Trinken
        "apple_pie", "bread_roll", "cooked_crab_meat", "cooked_venison", "crab_meat", "dusk_bread", "garlic_bread", "meat_pie",
        "venison", "ale", "mead", "wine", "vegetable_stew", "dragon_food",
        # die Küche der Welten (2.0)
        "flour", "cheese", "cheese_spaetzle", "pretzel", "raw_sausage", "sausage", "rum", "ember_chili", "fungus_skewer", "hardtack",
        "chorus_jam", "dusk_porridge", "soul_berry_pie", "star_candy", "upside_down_cake", "pilgrim_ration", "fish_soup", "fish_roll",
        "gingerbread", "fae_tea", "glimmer_cupcake",
        # die Feldfrüchte der Welten (2.0)
        "rice_pudding", "sushi", "sea_grape_salad", "float_berry_tart", "roasted_shadow_tuber", "shadow_tuber_stew", "starfruit_juice",
        "chaos_bean_stew", "fae_pancakes", "sea_grapes", "float_berries", "chaos_beans", "fae_berries",
        # mit Salz (2.0)
        "salted_fish", "cured_meat", "salted_potatoes",
        # die Leckereien der Dorffeste (2.4.3)
        "may_punch", "stick_bread", "candy_apple", "candied_almonds",
        # das Trüffelragout (3.4.7)
        "truffle_ragout",
        # die große Küche (1.0 Beta 9): die einundsechzig Gerichte aus allen Welten
        "river_fish_soup", "fish_meuniere", "salt_crusted_fish", "seafood_stew", "mussels_in_wine", "seafood_skewer", "sushi_platter",
        "deep_sea_glow_soup", "cave_fish_pan", "fish_cakes", "smoked_fish_salad", "fish_pie", "pickled_fish", "goulash", "potato_soup",
        "onion_soup", "fried_potatoes", "schnitzel", "pancakes", "venison_ragout", "truffle_risotto", "cabbage_rolls", "roast_chicken",
        "roast_pork", "farmhouse_bread", "onion_tart", "apple_strudel", "cheesecake", "honey_cake", "farmers_salad", "bread_platter",
        "fruit_salad", "ember_fish_stew", "grilled_lava_fish", "nether_fungus_pan", "ember_bread", "fire_fish_tartare", "star_sushi",
        "chorus_gratin", "float_berry_compote", "starfruit_salad", "void_fish_pan", "ender_shroom_soup", "shadow_fish_stew",
        "soul_berry_pancakes", "tuber_gratin", "shadow_fish_carpaccio", "fae_fish_blossom_butter", "fae_berry_cold_soup", "moon_cake",
        "blossom_salad", "fae_fish_pie", "primal_fish_pot", "crab_cakes", "primal_sashimi", "primal_paella", "kelp_wraps",
        "abyss_fish_ragout", "fried_abyss_fish", "chaos_bean_bake", "royal_fish_feast",
        # noch mehr Essen (1.0 Beta 10): die neuen Früchte und die fünfzig neuen Gerichte, Süßes und Getränke
        "strawberries", "mint", "fire_figs", "ash_leek", "star_anise", "pearl_onions", "shadow_plums", "fae_almonds", "sugar_caps",
        "sea_lettuce", "sea_asparagus", "tangleroot", "glow_pears",
        "roast_lamb_mint", "herb_quark_potatoes", "bratwurst_sauerkraut", "tarte_flambee", "strawberry_cake", "kaiserschmarrn", "mint_tea",
        "strawberry_milk", "hoglin_roast_figs", "ash_leek_soup", "inferno_skewer", "nether_wart_risotto", "fire_fig_tart", "fig_punch",
        "blaze_caramels", "pearl_onion_stew", "glazed_pearl_onions", "star_anise_chicken", "void_fish_curry", "star_anise_cookies",
        "chorus_lemonade", "star_punch", "moon_squash_soup", "stuffed_moon_squash", "umbrer_stew", "duskgrain_flatbread",
        "shadow_plum_dumplings", "shadow_plum_cake", "shadow_tea", "almond_crusted_fae_fish", "sugar_cap_omelette", "fae_garden_skewer",
        "sugar_cap_soup", "marzipan", "almond_milk", "sugar_cap_gugelhupf", "kelp_soup", "shellfish_sea_asparagus", "fish_in_sea_lettuce",
        "crab_salad", "pearl_pudding", "sea_salt_caramels", "kelp_tea", "tangleroot_stew", "root_bread", "pears_beans_bacon",
        "abyss_fish_tangleroot", "pear_helene", "glow_pear_juice", "tangleroot_cake",
    ],
    (2.0, 0.6): [   # Rundes: Gemüse und Früchte
        "cabbage", "tomato", "moth_cocoon", "ember_pepper", "shadow_tuber", "starfruit",
        # das Basiliskenauge (3.4.0): eine Kugel, in fremder Hand aufrecht vor sich, die Pupille nach vorn
        "basilisk_eye",
        # die Trüffel (3.4.7): eine runzlige Knolle
        "truffle",
        # der Mondkürbis (1.0 Beta 10)
        "moon_squash",
    ],
    (1.25, 0.45): [  # Gerät und Schmuck
        "ember_fang", "werewolf_claw", "crab_claw", "shark_tooth", "bog_root", "dragon_horn", "tide_horn", "gemstone_crown",
        "shattered_crown", "rift_key", "angler_lure",
        "chronicle",
        # die Beute der Dungeons (3.2.5): Schlüssel, Glocke, Schriftrolle, Trophäen, Schätze
        "vault_key", "soul_chime", "return_scroll", "crypt_king_trophy", "rune_warden_trophy", "troll_father_trophy",
        "ghost_captain_trophy", "golden_chalice", "jeweled_crown", "gem_casket",
        # die Krone der alten Könige und drei ihrer Bruchstücke (3.3.9)
        "ancient_crown", "crown_circlet", "crown_spike", "crown_lily",
    ],
}
# das Zubehör (2.0): Ringe, Amulette, Armreife, Gürtel – Schmuck, gleichmäßig dünn
ACCESSORIES = [
    "strength_ring", "life_ring", "swiftness_ring", "warding_ring", "miner_ring", "fortune_ring", "reach_ring", "vampire_ring",
    "ember_amulet", "tide_amulet", "moon_amulet", "heart_amulet", "summit_amulet", "feather_amulet", "chaos_amulet", "blood_moon_amulet",
    "force_bracelet", "steadfast_bracelet", "bulwark_bracelet", "quick_bracelet", "magnet_bracelet", "thorn_bracelet",
    "traveler_belt", "power_belt", "leaper_belt", "swimmer_belt", "vitality_belt",
    # die Relikte der Hüter der Wunder
    "jailer_bracelet", "chorus_ring", "archivist_amulet", "beacon_ring", "chain_belt", "captain_amulet", "rose_bracelet",
    # das Zubehör der Dungeons (3.2.5), seit 3.2.7 je Dungeonart ein Kleinod
    "trap_finder_amulet", "mirror_ring", "truth_talisman", "deathwatch_ring", "forge_heart", "frost_heart", "abyss_pearl",
    # das Kleinod des Sandgrabs (3.3.3)
    "scarab_amulet",
    # das Kleinod des Spinnennests (3.3.4)
    "weaver_ring",
    # das Kleinod der Pilzhöhle (3.3.5)
    "mycel_amulet",
    # das Kleinod des Uhrwerks (3.3.6)
    "pocket_watch",
    # mehr Zubehör (1.0 Beta 11): Meteoreisen und je Welt Ringe, Amulette, Armreife und Gürtel (siehe tools/jewelry_textures.py)
    "meteor_ring", "meteor_amulet",
    "hewer_ring", "fencer_amulet", "hunter_bracelet", "ranger_belt", "crown_jewel_ring", "knight_amulet", "raven_signet",
    "jade_ring", "amber_amulet", "silver_bracelet", "merchant_belt",
    "cinder_ring", "ghast_amulet", "magma_bracelet", "strider_belt", "fortress_ring", "quartz_amulet", "glutsmith_bracelet",
    "shulker_ring", "ender_amulet", "phasit_bracelet", "hover_belt", "star_shard_ring", "purpur_amulet", "phasmor_ring",
    "dew_ring", "moth_amulet", "rose_quartz_bracelet", "pixie_belt", "glimmer_ring", "elder_amulet", "moth_queen_bracelet",
    "dusk_ring", "umbra_amulet", "soul_bracelet", "nightsteel_belt", "wisp_ring", "abyssite_amulet", "shepherd_ring",
    "sky_iron_ring", "void_amulet", "comet_bracelet", "orbit_belt", "nebula_ring", "starlight_amulet", "star_weaver_bracelet",
    "chaos_ring", "hourglass_amulet", "rift_bracelet", "chronit_belt", "paradox_ring", "abyss_eye_amulet", "hour_warden_belt",
    "coral_ring", "nautilus_amulet", "pearl_bracelet", "crab_belt", "undertow_ring", "leviathan_amulet", "sea_witch_bracelet",
]
GROUPS |= {
    (1.0, 0.45): ACCESSORIES,
}
for (_half, _slope), _names in GROUPS.items():
    for _name in _names:
        ITEMS.setdefault(_name, ("minecraft:item/generated", _half, _slope))

# Aus eigener Sicht wären die dicken Gegenstände sonst klobig: etwas kleiner und tiefer in der Hand (Minecraft: 0.68)
_FIRST_PERSON = {
    "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1.13, 2.8, 1.13], "scale": [0.58, 0.58, 0.58]},
    "firstperson_lefthand": {"rotation": [0, 90, -25], "translation": [1.13, 2.8, 1.13], "scale": [0.58, 0.58, 0.58]},
}


def held(rotation, translation, scale) -> dict:
    """Haltung in der Hand eines anderen (dritte Person); die linke Hand spiegelt Minecraft selbst."""
    return {"thirdperson_righthand": {"rotation": list(rotation), "translation": list(translation), "scale": [scale, scale, scale]}}


# In der Hand eines anderen liegen flache Gegenstände bei Minecraft waagerecht (Spitze nach vorn). Ein Götzenbild hält man
# aufrecht vor sich, das Gesicht nach vorn; einen Apfel ebenso, nur kleiner. (Eigene Sicht, Boden und Rahmen erbt das Modell.)
TOTEM_HELD = held((78, 0, 0), (0, 3.5, 1.5), 0.6)
APPLE_HELD = held((75, 0, 0), (0, 2.5, 0.5), 0.45)
# (Der Sternenbogen bekommt keine eigene Haltung: Er erbt die des Bogens von Minecraft – früher hielt man ihn in fremder
# Hand wie einen Apfel, klein und aufrecht vor der Brust.)
DISPLAY: dict[str, dict] = {name: (TOTEM_HELD if name.startswith("totem_") else APPLE_HELD) for name in ITEMS
                            if not name.startswith(("star_bow", "rime_bow", "meteor_crossbow")) and name not in OWN_HOLD}
# Der Fischbeutel ist prall: In der eigenen Hand säße er sonst zu groß im Bild – etwas kleiner und tiefer, in beiden Händen.
DISPLAY["fish_bag"] = dict(held((75, 0, 0), (0, 2.5, 0.5), 0.5), **{
    "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1.13, 2.4, 1.13], "scale": [0.54, 0.54, 0.54]},
    "firstperson_lefthand": {"rotation": [0, 90, -25], "translation": [1.13, 2.4, 1.13], "scale": [0.54, 0.54, 0.54]},
})
# Die Bügeltasche: in fremder Hand wie der Fischbeutel (aufrecht, die Vorderseite nach vorn); aus eigener Sicht kleiner,
# weiter weg und etwas zur Seite gedreht.
for _bag in ("backpack_upgrade",):
    DISPLAY[_bag] = dict(held((75, 0, 0), (0, 2.5, 0.5), 0.5), **{
        "firstperson_righthand": {"rotation": [0, -70, 16], "translation": [1.6, 2.0, -1.4], "scale": [0.44, 0.44, 0.44]},
        "firstperson_lefthand": {"rotation": [0, 70, -16], "translation": [1.6, 2.0, -1.4], "scale": [0.44, 0.44, 0.44]},
    })


for _names in GROUPS.values():
    for _name in _names:
        DISPLAY[_name] = {**DISPLAY.get(_name, {}), **_FIRST_PERSON}

# Das Basiliskenauge (3.4.0) füllt sein Bild ganz aus: Aus eigener Sicht säße die Kugel sonst groß und halb abgeschnitten am
# Bildrand – kleiner, weiter weg und die Pupille etwas zum Betrachter gedreht (wie die Bügeltasche).
DISPLAY["basilisk_eye"] = {**DISPLAY["basilisk_eye"], **{
    "firstperson_righthand": {"rotation": [0, -70, 16], "translation": [1.2, 2.6, -1.6], "scale": [0.38, 0.38, 0.38]},
    "firstperson_lefthand": {"rotation": [0, 70, -16], "translation": [1.2, 2.6, -1.6], "scale": [0.38, 0.38, 0.38]},
}}

# Das Seelenglöckchen (3.2.5) ist unten breit: Aus eigener Sicht säße es sonst groß am Bildrand und die Seelenflamme darunter
# fiele aus dem Bild – kleiner, höher und aufrechter, wie man eine Handglocke hält.
DISPLAY["soul_chime"] = {**DISPLAY["soul_chime"], **{
    "firstperson_righthand": {"rotation": [0, -90, 12], "translation": [1.13, 3.4, 1.13], "scale": [0.48, 0.48, 0.48]},
    "firstperson_lefthand": {"rotation": [0, 90, -12], "translation": [1.13, 3.4, 1.13], "scale": [0.48, 0.48, 0.48]},
}}


def hands(view: str, rotation, translation, scale, mirror: bool = False) -> dict:
    """Haltung in beiden Händen (view: "firstperson" oder "thirdperson"). Ohne mirror liegt der Gegenstand in der
    linken Hand wie bei Werkzeug von Minecraft (dieselbe Drehung, Minecraft spiegelt nur die Lage); mit mirror gespiegelt
    (wie flache Gegenstände)."""
    scale = list(scale) if isinstance(scale, (list, tuple)) else [scale, scale, scale]
    right = {"rotation": list(rotation), "translation": list(translation), "scale": scale}
    out = {f"{view}_righthand": right}
    if not mirror:
        rx, ry, rz = rotation
        out[f"{view}_lefthand"] = {"rotation": [rx, -ry, -rz], "translation": list(translation), "scale": scale}
    return out


# Die Wurfwaffen (2.5.0). Das Wurfmesser ist kein Schwert: in beiden Ansichten kleiner, der Griff bleibt in der Faust
# (nachgerechnet: die Faust sitzt, wo Minecraft den Griff eines Schwerts hinlegt). Das Wurfbeil etwas kleiner als eine Axt.
DISPLAY["throwing_knife"] = {**hands("firstperson", (0, -90, 25), (1.13, 3.0, 0.83), 0.5),
                             **hands("thirdperson", (0, -90, 55), (0, 2.78, 0.71), 0.6)}
DISPLAY["throwing_axe"] = {**hands("firstperson", (0, -90, 25), (1.13, 2.72, 0.96), 0.6),
                           **hands("thirdperson", (0, -90, 55), (0, 3.37, 0.61), 0.75)}
# Die Bola hängt in fremder Hand am oberen Gewicht aus der Faust, die beiden anderen baumeln darunter, die Vorderseite nach vorn;
# aus eigener Sicht zeigt sie sich schräg von vorn, unten rechts im Bild.
DISPLAY["bola"] = {**hands("thirdperson", (-90, 0, 180), (0.27, 1.0, -3.03), 0.55, mirror=True),
                   **hands("firstperson", (0, -38, 10), (0.3, 4.0, -0.5), 0.5, mirror=True)}
# Beim Ausholen (javelin_throwing, erbt das Modell von javelin_in_hand): über der Schulter, die Spitze nach vorn – aus eigener Sicht
# genau wie der Dreizack von Minecraft (dieselbe Lage der Spitze), in fremder Hand im hoch erhobenen Arm, die Spitze voraus.
THROWING = {
    "javelin_throwing": ("kingdomsatwar:item/relief/javelin_in_hand", {
        **hands("firstperson", (0, -90, -20), (5.0, -1.77, 0.93), (1.36, 1.36, 0.68)),
        **hands("thirdperson", (-170, 90, -45), (0, -6.13, 1.27), (1.7, 1.7, 0.85)),
    }),
    # der Frostspeer (3.2.5) wird ausgeholt wie der Wurfspeer
    "frost_spear_throwing": ("kingdomsatwar:item/relief/frost_spear_in_hand", {
        **hands("firstperson", (0, -90, -20), (5.0, -1.77, 0.93), (1.36, 1.36, 0.68)),
        **hands("thirdperson", (-170, 90, -45), (0, -6.13, 1.27), (1.7, 1.7, 0.85)),
    }),
}

# Schmuck ist klein: in fremder Hand wie ein Apfel (aufrecht, etwas kleiner), aus eigener Sicht kleiner und höher – ganz im Bild
for _name in ACCESSORIES:
    DISPLAY[_name] = dict(held((75, 0, 0), (0, 2.5, 0.5), 0.42), **{
        "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [0.0, 5.0, 1.13], "scale": [0.42, 0.42, 0.42]},
        "firstperson_lefthand": {"rotation": [0, 90, -25], "translation": [0.0, 5.0, 1.13], "scale": [0.42, 0.42, 0.42]},
    })


def distance(mask: set[tuple[int, int]]) -> dict[tuple[int, int], float]:
    """Abstand jedes Pixels zum Rand der Form (Randpixel = 1; Chamfer 3-4)."""
    inf = 10 ** 6
    d = {p: inf for p in mask}
    for (x, y) in mask:
        if any((x + dx, y + dy) not in mask for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
            d[(x, y)] = 3
    changed = True
    while changed:
        changed = False
        for (x, y) in mask:
            best = d[(x, y)]
            for dx, dy, c in ((1, 0, 3), (-1, 0, 3), (0, 1, 3), (0, -1, 3), (1, 1, 4), (-1, -1, 4), (1, -1, 4), (-1, 1, 4)):
                q = (x + dx, y + dy)
                if q in d and d[q] + c < best:
                    best = d[q] + c
            if best < d[(x, y)]:
                d[(x, y)] = best
                changed = True
    return {p: v / 3.0 for p, v in d.items()}


def halves(img: Image.Image, max_half: float, slope: float) -> dict[tuple[int, int], float]:
    """Halbe Dicke je sichtbarem Pixel (in Pixeln, auf halbe Pixel gerundet)."""
    px = img.load()
    mask = {(x, y) for y in range(img.height) for x in range(img.width) if px[x, y][3] > 24}
    dist = distance(mask)
    out = {}
    for p, d in dist.items():
        half = min(max_half, 0.5 + (d - 1.0) * slope)
        out[p] = max(0.5, round(half * 2.0) / 2.0)
    return out


def rectangles(depth: dict[tuple[int, int], float]) -> list[tuple[int, int, int, int, float]]:
    """Fasst gleich dicke Pixel zu Rechtecken zusammen: (x0, y0, x1, y1, halbe Dicke), x1/y1 ausschließlich."""
    seen: set[tuple[int, int]] = set()
    out = []
    for (x, y) in sorted(depth, key=lambda p: (p[1], p[0])):
        if (x, y) in seen:
            continue
        h = depth[(x, y)]
        x1 = x
        while (x1, y) in depth and (x1, y) not in seen and depth[(x1, y)] == h:
            x1 += 1
        y1 = y + 1
        while all((xx, y1) in depth and (xx, y1) not in seen and depth[(xx, y1)] == h for xx in range(x, x1)):
            y1 += 1
        for yy in range(y, y1):
            for xx in range(x, x1):
                seen.add((xx, yy))
        out.append((x, y, x1, y1, h))
    return out


def model(name: str, img: Image.Image, parent: str, max_half: float, slope: float) -> dict:
    depth = halves(img, max_half, slope)
    scale = 16.0 / img.width  # Bildpixel -> Modelleinheiten (und UV)
    elements = []
    for (x0, y0, x1, y1, h) in rectangles(depth):
        def lower(pts) -> bool:
            """Liegt an dieser Seite irgendwo eine Kante frei (Nachbar fehlt oder ist dünner)?"""
            return any(depth.get(p, 0.0) < h for p in pts)

        u0, v0, u1, v1 = x0 * scale, y0 * scale, x1 * scale, y1 * scale
        faces = {
            "south": {"uv": [u0, v0, u1, v1], "texture": "#layer0"},
            "north": {"uv": [u1, v0, u0, v1], "texture": "#layer0"},
        }
        if lower([(x0 - 1, y) for y in range(y0, y1)]):
            faces["west"] = {"uv": [u0, v0, u0 + scale, v1], "texture": "#layer0"}
        if lower([(x1, y) for y in range(y0, y1)]):
            faces["east"] = {"uv": [u1 - scale, v0, u1, v1], "texture": "#layer0"}
        if lower([(x, y0 - 1) for x in range(x0, x1)]):
            faces["up"] = {"uv": [u0, v0, u1, v0 + scale], "texture": "#layer0"}
        if lower([(x, y1) for x in range(x0, x1)]):
            faces["down"] = {"uv": [u0, v1 - scale, u1, v1], "texture": "#layer0"}
        # die Dicke in Modelleinheiten wie bei einem Bild von 16 x 16 (sonst wären feiner gemalte Bilder dünner)
        elements.append({
            "from": [x0 * scale, 16.0 - y1 * scale, 8.0 - h],
            "to": [x1 * scale, 16.0 - y0 * scale, 8.0 + h],
            "faces": faces,
        })
    texture = f"kingdomsatwar:item/{name}"
    out = {"parent": parent, "textures": {"layer0": texture, "particle": texture}}
    if name in DISPLAY:
        out["display"] = DISPLAY[name]
    out["elements"] = elements
    return out


def build() -> dict[str, dict]:
    out = {}
    for name, (parent, max_half, slope) in ITEMS.items():
        img = Image.open(os.path.join(TEXTURES, "item", name + ".png")).convert("RGBA")
        out[name] = model(name, img, parent, max_half, slope)
    return out


JAVA = os.path.join(ROOT, "src/main/java/io/github/sirschrolli/kingdomsatwar/datagen/ReliefNames.java")


def java() -> str:
    names = sorted(ITEMS)
    lines = ["package io.github.sirschrolli.kingdomsatwar.datagen;", "", "import java.util.Set;", "", "/**",
             " * Die Gegenstände mit plastischem Modell (item/relief/&lt;name&gt;): im Inventar das Bild, sonst das Modell.",
             " *", " * <p>ERZEUGT von tools/relief_models.py – nicht von Hand ändern.", " */", "final class ReliefNames {",
             "    private ReliefNames() {}", "", "    static final Set<String> NAMES = Set.of("]
    for i, n in enumerate(names):
        lines.append(f'            "{n}"' + ("," if i < len(names) - 1 else ");"))
    lines.append("}")
    return "\n".join(lines) + "\n"


def main() -> None:
    models = build()
    for name, data in models.items():
        print(f"{name:22s} {len(data['elements']):3d} Quader")
    if "--check" in sys.argv:
        return
    os.makedirs(MODELS, exist_ok=True)
    with open(JAVA, "w", encoding="utf-8") as f:
        f.write(java())
    for name, data in models.items():
        with open(os.path.join(MODELS, name + ".json"), "w", encoding="utf-8") as f:
            json.dump(data, f, separators=(",", ":"))
            f.write("\n")
    # Haltungen, die nur die Lage ändern (die Gestalt erben sie)
    for name, (parent, display) in THROWING.items():
        with open(os.path.join(MODELS, name + ".json"), "w", encoding="utf-8") as f:
            json.dump({"parent": parent, "display": display}, f, separators=(",", ":"))
            f.write("\n")


if __name__ == "__main__":
    main()
