package io.github.sirschrolli.kingdomsatwar.advancement;

import static io.github.sirschrolli.kingdomsatwar.advancement.Make.breakIn;
import static io.github.sirschrolli.kingdomsatwar.advancement.Make.breed;
import static io.github.sirschrolli.kingdomsatwar.advancement.Make.faced;
import static io.github.sirschrolli.kingdomsatwar.advancement.Make.icon;
import static io.github.sirschrolli.kingdomsatwar.advancement.Make.met;
import static io.github.sirschrolli.kingdomsatwar.advancement.Make.ride;
import static io.github.sirschrolli.kingdomsatwar.advancement.Make.seen;
import static io.github.sirschrolli.kingdomsatwar.advancement.Make.tame;

import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Group;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Tab;

/** Das Bestiarium: jedes Wesen einmal aus der Nähe gesehen, jedem Boss gegenübergestanden, gezähmt, gezüchtet, geritten. */
final class BestiaryTab {
    private BestiaryTab() {}

    static void fill(Tab tab) {
        animals(tab);
        waters(tab);
        folk(tab);
        night(tab);
        worlds(tab);
        dungeons(tab);
        bosses(tab);
        friends(tab);
    }

    // =====================================================================================
    // Tiere
    // =====================================================================================

    private static void animals(Tab tab) {
        Group farm = tab.group("farm", icon("wheat"), "Down on the Farm", "Auf dem Hof", "Get to know every farm animal", "Lerne jedes Tier des Hofes kennen");
        seen(farm, "cattle", Where.FARM, "wheat");
        seen(farm, "pig", Where.FARM, "carrot");
        seen(farm, "sheep", Where.FARM, "wheat");
        seen(farm, "chicken", Where.FARM, "egg");
        seen(farm, "goat", Where.HILLS, "wheat");
        seen(farm, "hare", Where.MEADOW, "carrot");
        seen(farm, "horse", Where.MEADOW, "saddle");
        seen(farm, "donkey", Where.MEADOW, "chest");
        seen(farm, "mule", Where.CROSSBREED, "chest");
        seen(farm, "llama", Where.HILLS, "hay_block");
        seen(farm, "camel", Where.DESERT, "cactus");
        seen(farm, "cat", Where.VILLAGE, "cod");

        Group forest = tab.group("forest", icon("oak_sapling"), "Field and Forest", "Wald und Flur", "Watch every animal of the woods and meadows",
                "Beobachte jedes Tier in Wald und Flur");
        seen(forest, "wolf", Where.FOREST, "bone");
        seen(forest, "fox", Where.NORTH, "sweet_berries");
        seen(forest, "bear", Where.FOREST, "honey_bottle");
        seen(forest, "wildcat", Where.FOREST, "cod");
        seen(forest, "deer", Where.FOREST, "venison");
        seen(forest, "wild_boar", Where.FOREST, "porkchop");
        seen(forest, "truffle_pig", Where.FOREST, "truffle");
        seen(forest, "primeval_elk", Where.PRIMEVAL, "leather");
        seen(forest, "bloodhound", Where.NORTH, "bone");
        seen(forest, "panda", Where.JUNGLE, "bamboo");
        seen(forest, "frog", Where.SWAMP, "slime_ball");
        seen(forest, "tadpole", Where.SWAMP, "tadpole_bucket");

        Group far = tab.group("far", icon("spyglass"), "Off the Beaten Track", "Abseits der Wege", "Meet the rare animals of distant lands",
                "Begegne den seltenen Tieren ferner Gegenden");
        seen(far, "armadillo", Where.SAVANNA, "armadillo_scute");
        seen(far, "sniffer", Where.SNIFFER_EGG, "torchflower_seeds");
        seen(far, "snow_leopard", Where.PEAKS, "mutton");
        seen(far, "mammoth", Where.SNOW, "leather");
        seen(far, "centaur", Where.SAVANNA, "bow");
        seen(far, "ember_salamander", Where.ASH, "magma_cream");

        Group wings = tab.group("wings", icon("feather"), "On the Wing", "Auf Schwingen", "Spot everything that flies", "Entdecke alles, was fliegt");
        seen(wings, "owl", Where.FOREST, "feather");
        seen(wings, "raven", Where.NORTH, "feather");
        seen(wings, "parrot", Where.JUNGLE, "cocoa_beans");
        seen(wings, "carrier_pigeon", Where.MEADOW, "wheat_seeds");
        seen(wings, "storm_gull", Where.COAST, "feather");
        seen(wings, "goose", Where.RIVER, "feather");
        seen(wings, "flamingo", Where.CORAL, "feather");
        seen(wings, "bat", Where.CAVES, "stone");
        seen(wings, "bee", Where.FLOWERS, "honeycomb");
        seen(wings, "butterfly", Where.FLOWERS, "dandelion");
        seen(wings, "griffin", Where.GORGES, "rabbit");
        seen(wings, "happy_ghast", Where.DRIED_GHAST, "ghast_tear");

        Group brood = tab.group("dragon_brood", icon("fire_dragon_egg"), "Wings of the Elements", "Schwingen der Elemente",
                "See a tame dragon of every element", "Sieh einen zahmen Drachen jedes Elements");
        seen(brood, "fire_dragon", Where.DRAGON_EGG, "fire_dragon_egg");
        seen(brood, "ice_dragon", Where.DRAGON_EGG, "ice_dragon_egg");
        seen(brood, "lightning_dragon", Where.DRAGON_EGG, "lightning_dragon_egg");
        seen(brood, "nature_dragon", Where.DRAGON_EGG, "nature_dragon_egg");
        seen(brood, "earth_dragon", Where.DRAGON_EGG, "earth_dragon_egg");
        seen(brood, "water_dragon", Where.DRAGON_EGG, "water_dragon_egg");
    }

    // =====================================================================================
    // Gewässer
    // =====================================================================================

    private static void waters(Tab tab) {
        Group water = tab.group("water", icon("heart_of_the_sea"), "Beneath the Waves", "Unter den Wellen", "Meet every creature of the waters",
                "Begegne jedem Wesen der Gewässer");
        seen(water, "cod", Where.SEA, "cod");
        seen(water, "salmon", Where.RIVER, "salmon");
        seen(water, "pufferfish", Where.WARM_SEA, "pufferfish");
        seen(water, "tropical_fish", Where.WARM_SEA, "tropical_fish");
        seen(water, "axolotl", Where.CAVES, "axolotl_bucket");
        seen(water, "turtle", Where.COAST, "turtle_scute");
        seen(water, "squid", Where.SEA, "ink_sac");
        seen(water, "glow_squid", Where.DEEP_SEA, "glow_ink_sac");
        seen(water, "dolphin", Where.WARM_SEA, "cod");
        seen(water, "nautilus", Where.SEA, "nautilus_shell");
        seen(water, "giant_turtle", Where.WARM_SEA, "turtle_scute");
        seen(water, "manta_ray", Where.WARM_SEA, "cod");
        seen(water, "humpback_whale", Where.SEA, "nautilus_shell");
        seen(water, "sperm_whale", Where.DEEP_SEA, "ink_sac");
        seen(water, "blue_whale", Where.DEEP_SEA, "heart_of_the_sea");
        seen(water, "orca", Where.COLD_SEA, "salmon");
        seen(water, "narwhal", Where.ICE_SEA, "blue_ice");
        seen(water, "glow_jellyfish", Where.SEA, "glow_jelly");
        seen(water, "giant_crab", Where.COAST, "crab_claw");
        seen(water, "shark", Where.WARM_SEA, "shark_tooth");
        seen(water, "anglerfish", Where.DEEP_SEA, "angler_lure");
        seen(water, "gulper", Where.DEEP_SEA, "gulper_spawn_egg");
        seen(water, "storm_eel", Where.DEEP_SEA, "storm_eel_spawn_egg");
        seen(water, "mermaid", Where.URMEER, "pearl");
        seen(water, "triton", Where.URMEER, "trident");
    }

    // =====================================================================================
    // Leute
    // =====================================================================================

    private static void folk(Tab tab) {
        Group folk = tab.group("folk", icon("emerald"), "People You Meet", "Leute von unterwegs", "Get to know the folk of these worlds",
                "Lerne die Leute dieser Welten kennen");
        met(folk, "villager", Where.VILLAGE, "bread");
        met(folk, "citizen", Where.SETTLEMENT, "bell");
        met(folk, "wandering_trader", Where.ROADS, "emerald");
        met(folk, "trader_llama", Where.ROADS, "lead");
        met(folk, "guild_herald", Where.VILLAGE, "chronicle");
        met(folk, "priest", Where.VILLAGE, "candle");
        met(folk, "traveler", Where.INN, "cloak");
        met(folk, "caravan_leader", Where.ROADS, "chest");
        met(folk, "wanderer", Where.CAMPFIRE, "campfire");
        met(folk, "archaeologist", Where.DIG, "brush");
        met(folk, "fortune_teller", Where.TENT, "tarot_star");
        met(folk, "tourney_knight", Where.TOURNEY, "knight_lance");
        met(folk, "realm_envoy", Where.COURT, "charter");
        met(folk, "goblin_trader", Where.DUNGEON_ROOMS, "gold_coin");
        met(folk, "dungeon_trader", Where.VILLAGE_EDGE, "vault_key");
        met(folk, "umbrer", Where.SHADOW, "night_crystal_shard");
        met(folk, "umbrer_guard", Where.SHADOW, "nightsteel_sword");
        met(folk, "allay", Where.CAPTIVE, "amethyst_shard");
        met(folk, "village_ghost", Where.GHOSTS, "soul_lantern");

        Group golems = tab.group("golems", icon("iron_block"), "Built by Hand", "Von Hand gebaut", "Bring every golem to life", "Erwecke jeden Golem zum Leben");
        seen(golems, "iron_golem", Where.VILLAGE, "iron_block");
        seen(golems, "snow_golem", Where.HANDMADE, "snow_block");
        seen(golems, "copper_golem", Where.HANDMADE, "copper_block");
    }

    // =====================================================================================
    // Die Nacht
    // =====================================================================================

    private static void night(Tab tab) {
        Group dead = tab.group("dead", icon("bone"), "The Restless Dead", "Die ruhelosen Toten", "Look every kind of undead in the eye",
                "Sieh jeder Art von Untoten ins Auge");
        seen(dead, "zombie", Where.NIGHT, "rotten_flesh");
        seen(dead, "husk", Where.DESERT, "rotten_flesh");
        seen(dead, "drowned", Where.SEA, "trident");
        seen(dead, "zombie_villager", Where.NIGHT, "rotten_flesh");
        seen(dead, "skeleton", Where.NIGHT, "bone");
        seen(dead, "stray", Where.SNOW, "bone");
        seen(dead, "bogged", Where.SWAMP, "bone");
        seen(dead, "parched", Where.DESERT, "bone");
        seen(dead, "phantom", Where.SLEEPLESS, "phantom_membrane");
        seen(dead, "skeleton_horse", Where.THUNDER, "bone");
        seen(dead, "zombie_horse", Where.NIGHT, "rotten_flesh");
        seen(dead, "camel_husk", Where.DESERT, "rotten_flesh");

        Group creeping = tab.group("creeping", icon("spider_eye"), "Things That Crawl", "Was da kriecht", "Face everything that crawls in the dark",
                "Begegne allem, was im Dunkeln kriecht");
        seen(creeping, "creeper", Where.NIGHT, "gunpowder");
        seen(creeping, "spider", Where.NIGHT, "string");
        seen(creeping, "cave_spider", Where.SULFUR, "spider_eye");
        seen(creeping, "silverfish", Where.INFESTED, "stone");
        seen(creeping, "slime", Where.SWAMP, "slime_ball");
        seen(creeping, "sulfur_cube", Where.SULFUR, "gunpowder");
        seen(creeping, "witch", Where.SWAMP, "glass_bottle");
        seen(creeping, "guardian", Where.GUARDED, "prismarine_shard");
        seen(creeping, "breeze", Where.ARENA, "breeze_rod");
        seen(creeping, "creaking", Where.PALE, "resin_clump");
        seen(creeping, "mire_shambler", Where.SWAMP, "bog_heart");
        seen(creeping, "mire_snapper", Where.SWAMP, "venom_fang");

        Group legends = tab.group("legends", icon("writable_book"), "Creatures of Legend", "Kreaturen der Sagen", "Find out which legends are true",
                "Finde heraus, welche Sagen wahr sind");
        seen(legends, "werewolf", Where.FOREST, "werewolf_claw");
        seen(legends, "vampire", Where.NIGHT, "blood_vial");
        seen(legends, "cave_troll", Where.CAVES, "troll_club");
        seen(legends, "lindworm", Where.HILLS, "bone");
        seen(legends, "basilisk", Where.DRIPSTONE, "basilisk_eye");
        seen(legends, "yeti", Where.PEAKS, "snowball");
        seen(legends, "kobold", Where.CAVES, "gold_nugget");
        seen(legends, "mimic", Where.CHEST, "chest");
        seen(legends, "mirror_image", Where.MIRROR, "mirror_shard");
        seen(legends, "will_o_wisp", Where.SWAMP, "wisp_dust");
        seen(legends, "zombie_nautilus", Where.SEA, "nautilus_shell");
        seen(legends, "ghost_hound", Where.HUNT, "bone");
        seen(legends, "ghost_rider", Where.HUNT, "iron_sword");

        Group outlaws = tab.group("outlaws", icon("iron_sword"), "Rough Company", "Raues Volk", "Meet bandits, pirates, marauders and the realms' warriors",
                "Begegne Banditen, Piraten, Wegelagerern und den Kriegern der Reiche");
        seen(outlaws, "bandit", Where.BANDITS, "iron_sword");
        seen(outlaws, "bandit_archer", Where.BANDITS, "bow");
        seen(outlaws, "bandit_captain", Where.BANDITS, "captain_ring");
        seen(outlaws, "pirate", Where.PIRATES, "cutlass");
        seen(outlaws, "pirate_captain", Where.PIRATES, "pirate_treasure_map");
        seen(outlaws, "pillager", Where.PATROLS, "crossbow");
        seen(outlaws, "vindicator", Where.RAVENROCK, "iron_axe");
        seen(outlaws, "evoker", Where.RAVENROCK, "totem_of_undying");
        seen(outlaws, "vex", Where.RAVENROCK, "iron_sword");
        seen(outlaws, "realm_footman", Where.CASTLES, "steel_sword");
        seen(outlaws, "realm_archer", Where.CASTLES, "bow");
        seen(outlaws, "realm_crossbowman", Where.CASTLES, "crossbow");
        seen(outlaws, "realm_knight", Where.CASTLES, "steel_helmet");
        seen(outlaws, "realm_captain", Where.CASTLES, "steel_halberd");
        seen(outlaws, "realm_lord", Where.CASTLES, "gemstone_crown");
        seen(outlaws, "warhorse", Where.TOURNEY, "steel_barding");

        // die Truppen der Reiche (2.0)
        Group hosts = tab.group("hosts", icon("realm_bannerman_spawn_egg"), "The Hosts of the Realms", "Die Heere der Reiche",
                "Meet every kind of troop the realms lead into the field", "Begegne jeder Truppe, die die Reiche ins Feld führen");
        seen(hosts, "realm_pikeman", Where.CASTLES, "steel_halberd");
        seen(hosts, "realm_halberdier", Where.CASTLES, "steel_halberd");
        seen(hosts, "realm_longbowman", Where.CASTLES, "bow");
        seen(hosts, "realm_guard", Where.CASTLES, "steel_helmet");
        seen(hosts, "realm_bannerman", Where.CASTLES, "white_banner");
        seen(hosts, "realm_drummer", Where.CASTLES, "stick");
        seen(hosts, "realm_healer", Where.CASTLES, "sweet_berries");
        seen(hosts, "realm_hound", Where.CASTLES, "bone");
        seen(hosts, "realm_greatsword", Where.HOSTS, "steel_sword");
        seen(hosts, "realm_berserker", Where.HOSTS, "steel_axe");
        seen(hosts, "realm_pavisier", Where.HOSTS, "crossbow");
        seen(hosts, "realm_firepot", Where.HOSTS, "fire_charge");
        seen(hosts, "realm_battlemage", Where.HOSTS, "aetherit_staff");
        seen(hosts, "realm_assassin", Where.HOSTS, "iron_sword");
        seen(hosts, "realm_dragonhunter", Where.HOSTS, "ballista_bolt");
        seen(hosts, "realm_lancer", Where.HOSTS, "knight_lance");
        seen(hosts, "realm_horse_archer", Where.HOSTS, "bow");
        seen(hosts, "realm_scout", Where.HOSTS, "spyglass");
        seen(hosts, "realm_chariot", Where.HOSTS, "saddle");
        seen(hosts, "realm_dragon_rider", Where.HOSTS, "dragon_saddle");
    }

    // =====================================================================================
    // Die anderen Welten
    // =====================================================================================

    private static void worlds(Tab tab) {
        Group nether = tab.group("nether", icon("netherrack"), "Children of the Fire", "Kinder des Feuers", "Meet every creature of the Nether",
                "Begegne jedem Wesen des Nethers");
        seen(nether, "piglin", Where.NETHER, "gold_ingot");
        seen(nether, "piglin_brute", Where.NETHER_GOLD, "golden_axe");
        seen(nether, "zombified_piglin", Where.NETHER, "gold_nugget");
        seen(nether, "hoglin", Where.NETHER, "porkchop");
        seen(nether, "zoglin", Where.ASTRAY, "rotten_flesh");
        seen(nether, "strider", Where.NETHER_LAVA, "warped_fungus");
        seen(nether, "ghast", Where.NETHER, "ghast_tear");
        seen(nether, "blaze", Where.NETHER_FORT, "blaze_rod");
        seen(nether, "magma_cube", Where.NETHER, "magma_cream");
        seen(nether, "wither_skeleton", Where.NETHER_FORT, "wither_skeleton_skull");
        seen(nether, "ember_wyrm", Where.NETHER_LAVA, "ember_scale");
        seen(nether, "ash_wraith", Where.NETHER, "ash_veil");

        Group dusk = tab.group("dusk", icon("night_crystal_shard"), "In Moonlight and Mist", "In Mondlicht und Nebel",
                "Meet the creatures of the Shadow World and the Fae Realm", "Begegne den Wesen der Schattenwelt und des Feenreichs");
        seen(dusk, "shade_stalker", Where.SHADOW, "shadow_essence");
        seen(dusk, "crystal_crawler", Where.SHADOW, "night_crystal_shard");
        seen(dusk, "night_wing", Where.SHADOW, "leather");
        seen(dusk, "night_ram", Where.SHADOW, "mutton");
        seen(dusk, "soul_heron", Where.SHADOW, "feather");
        seen(dusk, "moon_stag", Where.SHADOW, "soul_berries");
        seen(dusk, "glimmer_moth", Where.SHADOW, "glowstone_dust");
        seen(dusk, "fairy", Where.FAE, "fae_dust");
        seen(dusk, "fae_wisp", Where.FAE, "wisp_dust");
        seen(dusk, "mushroomling", Where.FAE, "red_mushroom");
        seen(dusk, "thorn_wight", Where.FAE, "sweet_berries");
        seen(dusk, "moon_moth", Where.MOTHS, "fae_dust");

        Group beyond = tab.group("beyond", icon("ender_eye"), "From Beyond", "Von jenseits", "Meet the creatures of the End, the Void and the Abyss",
                "Begegne den Wesen des Ends, der Leere und des Abgrunds");
        seen(beyond, "enderman", Where.END, "ender_pearl");
        seen(beyond, "endermite", Where.END, "ender_pearl");
        seen(beyond, "shulker", Where.END, "shulker_shell");
        seen(beyond, "chorus_maw", Where.END, "chorus_fruit");
        seen(beyond, "rift_hound", Where.END, "bone");
        seen(beyond, "void_maw", Where.VOID, "void_shard");
        seen(beyond, "star_ray", Where.VOID, "star_shard");
        seen(beyond, "star_spiderling", Where.WEAVER, "string");
        seen(beyond, "shard_warden", Where.ABYSS, "abyssite_shard");
        seen(beyond, "distortling", Where.ABYSS, "abyssite_shard");
        seen(beyond, "seraphling", Where.CREATION, "feather");
    }

    private static void dungeons(Tab tab) {
        Group deep = tab.group("dungeon_dwellers", icon("skeleton_skull"), "Dwellers of the Deep", "Bewohner der Tiefe",
                "Meet the inhabitants of all eight kinds of dungeons", "Begegne den Bewohnern aller acht Arten von Dungeons");
        seen(deep, "grave_warden", Where.CRYPT, "iron_sword");
        seen(deep, "crypt_crawler", Where.CRYPT, "bone");
        seen(deep, "bone_caller", Where.CRYPT, "bone");
        seen(deep, "wailing_spirit", Where.CRYPT, "soul_ash");
        seen(deep, "slag_golem", Where.FORGE, "magma_block");
        seen(deep, "spark_imp", Where.FORGE, "blaze_powder");
        seen(deep, "hammer_thrall", Where.FORGE, "iron_ingot");
        seen(deep, "soot_wing", Where.FORGE, "coal");
        seen(deep, "frost_spirit", Where.ICE_VAULT, "snowball");
        seen(deep, "ice_spider", Where.ICE_VAULT, "string");
        seen(deep, "rime_wolf", Where.ICE_VAULT, "bone");
        seen(deep, "frost_tortoise", Where.ICE_VAULT, "blue_ice");
        seen(deep, "shell_warrior", Where.SUNKEN, "nautilus_shell");
        seen(deep, "deep_eel", Where.SUNKEN, "cod");
        seen(deep, "coral_golem", Where.SUNKEN, "tube_coral_block");
        seen(deep, "silt_kraken", Where.SUNKEN, "ink_sac");
        seen(deep, "scarab", Where.TOMB, "gold_nugget");
        seen(deep, "sand_wraith", Where.TOMB, "sand");
        seen(deep, "spiderling", Where.NEST, "string");
        seen(deep, "web_weaver", Where.NEST, "cobweb");
        seen(deep, "spore_puffer", Where.FUNGAL, "brown_mushroom");
        seen(deep, "shroom_walker", Where.FUNGAL, "red_mushroom");
        seen(deep, "clockwork_soldier", Where.CLOCKWORK, "clock");
        seen(deep, "gear_roller", Where.CLOCKWORK, "copper_ingot");
    }

    // =====================================================================================
    // Auge in Auge mit den Bossen
    // =====================================================================================

    private static void bosses(Tab tab) {
        Group dragons = tab.group("dragons", icon("dragon_compass"), "Before the Dragons", "Vor den Drachen", "Stand before every elemental dragon and Nyxar",
                "Steh vor jedem Elementardrachen und vor Nyxar");
        faced(dragons, "fire_dragon_boss", "vulkankrater", "fire_dragon_scale");
        faced(dragons, "ice_dragon_boss", "gletscherkessel", "ice_dragon_scale");
        faced(dragons, "lightning_dragon_boss", "sturmgipfel", "lightning_dragon_scale");
        faced(dragons, "nature_dragon_boss", "uralter_hain", "nature_dragon_scale");
        faced(dragons, "earth_dragon_boss", "felsschlucht", "earth_dragon_scale");
        faced(dragons, "water_dragon_boss", "versunkene_grotte", "water_dragon_scale");
        faced(dragons, "shadow_dragon_boss", "zitadelle", "shadow_heart");
        seen(dragons, "vineling", Where.VERDANTIS, "vine");

        Group mages = tab.group("mages", icon("aetherit_staff"), "The Circle of Archmages", "Der Kreis der Erzmagier", "Stand before all six archmages",
                "Steh vor allen sechs Erzmagiern");
        faced(mages, "fire_mage", "magierturm_feuer", "fire_spell_tablet");
        faced(mages, "ice_mage", "magierturm_eis", "ice_spell_tablet");
        faced(mages, "lightning_mage", "magierturm_blitz", "lightning_spell_tablet");
        faced(mages, "nature_mage", "magierturm_natur", "nature_spell_tablet");
        faced(mages, "earth_mage", "magierturm_erde", "earth_spell_tablet");
        faced(mages, "water_mage", "magierturm_wasser", "water_spell_tablet");

        Group great = tab.group("great", icon("netherite_sword"), "Eye to Eye", "Auge in Auge", "Stand before the great bosses of all worlds",
                "Steh vor den großen Bossen aller Welten");
        faced(great, "robber_knight", "raubritterburg", "morning_star");
        faced(great, "quetzara", "schlangentempel", "quetzal_feather");
        faced(great, "minotaur", "labyrinth", "labrys");
        faced(great, "cyclops", "zyklopeninsel", "bone");
        faced(great, "necromancer", "totenacker", "soul_scythe");
        faced(great, "wild_huntsman", Where.HUNT, "bow");
        faced(great, "urkriecher", Where.FOREST, "oak_sapling");
        faced(great, "ventor", "pruefungsarena", "storm_trident");
        faced(great, "sordin", "stille_kathedrale", "tuning_fork");
        faced(great, "warden", Where.DEEP_DARK, "sculk_shrieker");
        faced(great, "elder_guardian", "korallenpalast", "prismarine_shard");
        faced(great, "reef_colossus", "atoll", "tide_spear");
        faced(great, "anni_troll", "fehlerzone", "glitch_shard");
        faced(great, "glutschmied", "aschenesse", "glut_spear");
        faced(great, "ignara", "flammenheiligtum", "flame_whip");
        faced(great, "wither", Where.SUMMONED, "nether_star");
        faced(great, "minecraft:ender_dragon", Where.END, "dragon_egg");
        faced(great, "asteria", "sternwarte", "star_lance");
        faced(great, "phasmor", "phasenheiligtum", "phase_blade");
        faced(great, "moth_queen", "mondhain", "fae_elytra");
        faced(great, "iridia", Where.BUTTERFLIES, "iridia_scale");
        faced(great, "miss_mystik", "zauberbuehne", "mystic_top_hat");
        faced(great, "stone_keeper", "mondsteinbruch", "keeper_maul");
        faced(great, "soul_shepherd", "seelenpferch", "shepherd_crook");
        faced(great, "kraken", "krakenschlund", "kraken_fishing_rod");
        faced(great, "sea_witch", "hexengrotte", "sea_witch_staff");
        faced(great, "star_weaver", "sternennetz", "star_bow");
        faced(great, "shattered_king", "thron", "shattered_crown");
        faced(great, "hour_warden", "uhrturm", "minute_hand");
        faced(great, "world_eater", "schlund_der_welten", "world_spear");
        faced(great, "schrolli", Where.CREATION, "creator_spark");

        Group keepers = tab.group("keepers", icon("chain_belt"), "Keepers of the Wonders", "Hüter der Wunder", "Stand before every mini boss",
                "Steh vor jedem Mini-Boss");
        faced(keepers, "crypt_king", "gruft", "bone");
        faced(keepers, "brood_mother", "brutgrotte", "cobweb");
        faced(keepers, "rune_warden", "zwergenhalle", "blank_rune_stone");
        faced(keepers, "troll_father", "trollhoehle", "troll_club");
        faced(keepers, "gorrak", "glutkerker", "jailer_bracelet");
        faced(keepers, "chorus_warden", "chorusgarten", "chorus_ring");
        faced(keepers, "shadow_archivist", "schattenbibliothek", "archivist_amulet");
        faced(keepers, "void_keeper", "leuchtfeuer", "beacon_ring");
        faced(keepers, "chain_lord", "kettenfeste", "chain_belt");
        faced(keepers, "ghost_captain", "galeone", "captain_amulet");
        faced(keepers, "thorn_queen", "dornenschloss", "rose_bracelet");
        faced(keepers, "jackal_warden", Where.TOMB, "khopesh");
        faced(keepers, "sand_pharaoh", Where.TOMB, "scarab_amulet");
        faced(keepers, "spider_knight", Where.NEST, "serpent_fang");
        faced(keepers, "spider_queen", Where.NEST, "weaver_ring");
        faced(keepers, "fungal_colossus", Where.FUNGAL, "spore_club");
        faced(keepers, "mycelium_mother", Where.FUNGAL, "mycel_amulet");
        faced(keepers, "brass_sentinel", Where.CLOCKWORK, "copper_block");
        faced(keepers, "clockmaker", Where.CLOCKWORK, "pocket_watch");
        faced(keepers, "dungeon_master", Where.DUNGEON, "master_die");
    }

    // =====================================================================================
    // Freunde mit vier Beinen (und mehr)
    // =====================================================================================

    private static void friends(Tab tab) {
        Group tame = tab.group("tamed", icon("lead"), "A Friend for Life", "Freunde fürs Leben", "Tame every animal that can be tamed",
                "Zähme jedes Tier, das sich zähmen lässt");
        tame(tame, "wolf", "bone");
        tame(tame, "cat", "cod");
        tame(tame, "parrot", "wheat_seeds");
        breakIn(tame, "horse", "saddle");
        breakIn(tame, "donkey", "saddle");
        breakIn(tame, "mule", "saddle");
        breakIn(tame, "llama", "lead");
        tame(tame, "fox", "chicken");
        tame(tame, "raven", "gold_nugget");
        tame(tame, "owl", "rabbit");
        tame(tame, "carrier_pigeon", "wheat_seeds");
        tame(tame, "griffin", "rabbit");
        breakIn(tame, "primeval_elk", "saddle");
        breakIn(tame, "mammoth", "saddle");
        tame(tame, "snow_leopard", "mutton");
        tame(tame, "ember_salamander", "magma_cream");
        tame(tame, "mushroomling", "red_mushroom");
        tame(tame, "bloodhound", "beef");
        tame(tame, "truffle_pig", "brown_mushroom");
        tame(tame, "nautilus", "pufferfish");
        tame(tame, "giant_turtle", "seagrass");
        tame(tame, "star_ray", "void_bloom");
        tame(tame, "mimic", "gold_ingot");

        Group young = tab.group("offspring", icon("egg"), "Pitter-Patter", "Trippelschritte", "Raise young of every kind",
                "Zieh von jeder Art Nachwuchs auf");
        breed(young, "cattle", "wheat");
        breed(young, "pig", "carrot");
        breed(young, "sheep", "wheat");
        breed(young, "chicken", "wheat_seeds");
        breed(young, "goat", "wheat");
        breed(young, "hare", "carrot");
        breed(young, "horse", "golden_carrot");
        breed(young, "donkey", "golden_apple");
        breed(young, "llama", "hay_block");
        breed(young, "camel", "cactus");
        breed(young, "wolf", "beef");
        breed(young, "cat", "salmon");
        breed(young, "wildcat", "cod");
        breed(young, "fox", "sweet_berries");
        breed(young, "bee", "dandelion");
        breed(young, "panda", "bamboo");
        breed(young, "turtle", "seagrass");
        breed(young, "frog", "slime_ball");
        breed(young, "armadillo", "spider_eye");
        breed(young, "axolotl", "tropical_fish_bucket");
        breed(young, "sniffer", "torchflower_seeds");
        breed(young, "strider", "warped_fungus");
        breed(young, "hoglin", "crimson_fungus");
        breed(young, "deer", "apple");
        breed(young, "primeval_elk", "golden_carrot");
        breed(young, "mammoth", "golden_carrot");
        breed(young, "goose", "beetroot_seeds");
        breed(young, "wild_boar", "potato");
        breed(young, "truffle_pig", "brown_mushroom");
        breed(young, "giant_crab", "kelp");
        breed(young, "nautilus", "pufferfish");
        breed(young, "giant_turtle", "seagrass");
        breed(young, "moon_stag", "soul_berries");
        breed(young, "snow_leopard", "mutton");
        breed(young, "ember_salamander", "magma_cream");
        breed(young, "griffin", "rabbit");
        breed(young, "bloodhound", "porkchop");

        Group saddle = tab.group("saddle", icon("saddle"), "In Every Saddle", "In jedem Sattel", "Ride every animal that carries you",
                "Reite auf jedem Tier, das dich trägt");
        ride(saddle, "horse", "saddle");
        ride(saddle, "donkey", "saddle");
        ride(saddle, "mule", "saddle");
        ride(saddle, "pig", "carrot_on_a_stick");
        ride(saddle, "camel", "saddle");
        ride(saddle, "strider", "warped_fungus_on_a_stick");
        ride(saddle, "skeleton_horse", "saddle");
        ride(saddle, "zombie_horse", "saddle");
        ride(saddle, "primeval_elk", "saddle");
        ride(saddle, "mammoth", "saddle");
        ride(saddle, "griffin", "saddle");
        ride(saddle, "nautilus", "saddle");
        ride(saddle, "giant_turtle", "saddle");
        ride(saddle, "happy_ghast", "white_harness");
        ride(saddle, "star_ray", "star_shard");
        saddle.challenge("ride_far", icon("golden_horse_armor"), new Catalogue.Goal.Reach(Meters.RIDDEN, 50_000), "Horse Whisperer", "Pferdeflüsterer",
                "Travel 50,000 blocks on the back of animals", "Leg auf dem Rücken von Tieren 50.000 Blöcke zurück");
    }
}
