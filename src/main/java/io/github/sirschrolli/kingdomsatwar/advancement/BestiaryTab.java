package io.github.sirschrolli.kingdomsatwar.advancement;

import static io.github.sirschrolli.kingdomsatwar.advancement.Make.breed;
import static io.github.sirschrolli.kingdomsatwar.advancement.Make.faced;
import static io.github.sirschrolli.kingdomsatwar.advancement.Make.icon;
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
        seen(farm, "mule", Where.FARM, "chest");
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
        seen(far, "sniffer", Where.LUSH, "torchflower_seeds");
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
        seen(wings, "happy_ghast", Where.NETHER, "ghast_tear");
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
        seen(water, "axolotl", Where.LUSH, "axolotl_bucket");
        seen(water, "turtle", Where.COAST, "turtle_scute");
        seen(water, "squid", Where.SEA, "ink_sac");
        seen(water, "glow_squid", Where.DEEP_SEA, "glow_ink_sac");
        seen(water, "dolphin", Where.WARM_SEA, "cod");
        seen(water, "nautilus", Where.SEA, "nautilus_shell");
        seen(water, "giant_turtle", Where.WARM_SEA, "turtle_scute");
        seen(water, "manta_ray", Where.WARM_SEA, "cod");
        seen(water, "glow_jellyfish", Where.SEA, "glow_jelly");
        seen(water, "giant_crab", Where.COAST, "crab_claw");
        seen(water, "shark", Where.WARM_SEA, "shark_tooth");
        seen(water, "anglerfish", Where.DEEP_SEA, "angler_lure");
        seen(water, "mermaid", Where.URMEER, "pearl");
        seen(water, "triton", Where.URMEER, "trident");
    }

    // =====================================================================================
    // Leute
    // =====================================================================================

    private static void folk(Tab tab) {
        Group folk = tab.group("folk", icon("emerald"), "People You Meet", "Leute von unterwegs", "Get to know the folk of these worlds",
                "Lerne die Leute dieser Welten kennen");
        seen(folk, "villager", Where.VILLAGE, "bread");
        seen(folk, "wandering_trader", Where.ROADS, "emerald");
        seen(folk, "trader_llama", Where.ROADS, "lead");
        seen(folk, "guild_herald", Where.VILLAGE, "chronicle");
        seen(folk, "priest", Where.VILLAGE, "candle");
        seen(folk, "traveler", Where.INN, "cloak");
        seen(folk, "caravan_leader", Where.ROADS, "chest");
        seen(folk, "wanderer", Where.CAMPFIRE, "campfire");
        seen(folk, "archaeologist", Where.DIG, "brush");
        seen(folk, "fortune_teller", Where.TENT, "tarot_star");
        seen(folk, "tourney_knight", Where.TOURNEY, "knight_lance");
        seen(folk, "realm_envoy", Where.COURT, "charter");
        seen(folk, "goblin_trader", Where.FAE, "gold_coin");
        seen(folk, "dungeon_trader", Where.DUNGEON, "vault_key");
        seen(folk, "umbrer", Where.SHADOW, "night_crystal_shard");
        seen(folk, "umbrer_guard", Where.SHADOW, "nightsteel_sword");
        seen(folk, "allay", Where.RAIDS, "amethyst_shard");
        seen(folk, "village_ghost", Where.GHOSTS, "soul_lantern");

        Group golems = tab.group("golems", icon("iron_block"), "Built by Hand", "Von Hand gebaut", "Bring every golem to life", "Erwecke jeden Golem zum Leben");
        seen(golems, "iron_golem", Where.VILLAGE, "iron_block");
        seen(golems, "snow_golem", Where.TOWN, "snow_block");
        seen(golems, "copper_golem", Where.TOWN, "copper_block");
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
        seen(creeping, "cave_spider", Where.CAVES, "spider_eye");
        seen(creeping, "silverfish", Where.UNDERGROUND, "stone");
        seen(creeping, "slime", Where.SWAMP, "slime_ball");
        seen(creeping, "sulfur_cube", Where.SULFUR, "gunpowder");
        seen(creeping, "witch", Where.SWAMP, "glass_bottle");
        seen(creeping, "guardian", Where.MONUMENT, "prismarine_shard");
        seen(creeping, "breeze", Where.CHAMBERS, "breeze_rod");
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
        seen(legends, "will_o_wisp", Where.SWAMP, "wisp_dust");
        seen(legends, "zombie_nautilus", Where.SEA, "nautilus_shell");
        seen(legends, "ghost_hound", Where.HUNT, "bone");
        seen(legends, "ghost_rider", Where.HUNT, "iron_sword");

        Group outlaws = tab.group("outlaws", icon("iron_sword"), "Swords for Hire", "Raues Volk", "Meet bandits, pirates, marauders and the realms' warriors",
                "Begegne Banditen, Piraten, Wegelagerern und den Kriegern der Reiche");
        seen(outlaws, "bandit", Where.BANDITS, "iron_sword");
        seen(outlaws, "bandit_archer", Where.BANDITS, "bow");
        seen(outlaws, "bandit_captain", Where.BANDITS, "captain_ring");
        seen(outlaws, "pirate", Where.PIRATES, "cutlass");
        seen(outlaws, "pirate_captain", Where.PIRATES, "pirate_treasure_map");
        seen(outlaws, "pillager", Where.RAIDS, "crossbow");
        seen(outlaws, "vindicator", Where.RAIDS, "iron_axe");
        seen(outlaws, "evoker", Where.RAIDS, "totem_of_undying");
        seen(outlaws, "vex", Where.RAIDS, "iron_sword");
        seen(outlaws, "ravager", Where.RAIDS, "saddle");
        seen(outlaws, "realm_footman", Where.CASTLES, "steel_sword");
        seen(outlaws, "realm_archer", Where.CASTLES, "bow");
        seen(outlaws, "realm_crossbowman", Where.CASTLES, "crossbow");
        seen(outlaws, "realm_knight", Where.CASTLES, "steel_helmet");
        seen(outlaws, "realm_captain", Where.CASTLES, "steel_halberd");
        seen(outlaws, "realm_lord", Where.CASTLES, "gemstone_crown");
    }

    // =====================================================================================
    // Die anderen Welten
    // =====================================================================================

    private static void worlds(Tab tab) {
        Group nether = tab.group("nether", icon("netherrack"), "Children of the Fire", "Kinder des Feuers", "Meet every creature of the Nether",
                "Begegne jedem Wesen des Nethers");
        seen(nether, "piglin", Where.NETHER, "gold_ingot");
        seen(nether, "piglin_brute", Where.NETHER, "golden_axe");
        seen(nether, "zombified_piglin", Where.NETHER, "gold_nugget");
        seen(nether, "hoglin", Where.NETHER, "porkchop");
        seen(nether, "zoglin", Where.NETHER, "rotten_flesh");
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
        seen(dusk, "moon_moth", Where.FAE, "fae_dust");

        Group beyond = tab.group("beyond", icon("ender_eye"), "From Beyond", "Von jenseits", "Meet the creatures of the End, the Void and the Abyss",
                "Begegne den Wesen des Ends, der Leere und des Abgrunds");
        seen(beyond, "enderman", Where.END, "ender_pearl");
        seen(beyond, "endermite", Where.END, "ender_pearl");
        seen(beyond, "shulker", Where.END, "shulker_shell");
        seen(beyond, "chorus_maw", Where.END, "chorus_fruit");
        seen(beyond, "rift_hound", Where.END, "bone");
        seen(beyond, "void_maw", Where.VOID, "void_shard");
        seen(beyond, "star_ray", Where.VOID, "star_shard");
        seen(beyond, "shard_warden", Where.ABYSS, "abyssite_shard");
        seen(beyond, "distortling", Where.ABYSS, "abyssite_shard");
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
        faced(dragons, "fire_dragon_boss", Where.LAIR, "fire_dragon_scale");
        faced(dragons, "ice_dragon_boss", Where.LAIR, "ice_dragon_scale");
        faced(dragons, "lightning_dragon_boss", Where.LAIR, "lightning_dragon_scale");
        faced(dragons, "nature_dragon_boss", Where.LAIR, "nature_dragon_scale");
        faced(dragons, "earth_dragon_boss", Where.LAIR, "earth_dragon_scale");
        faced(dragons, "water_dragon_boss", Where.LAIR, "water_dragon_scale");
        faced(dragons, "shadow_dragon_boss", Where.SHADOW, "shadow_heart");

        Group mages = tab.group("mages", icon("aetherit_staff"), "The Circle of Archmages", "Der Kreis der Erzmagier", "Stand before all six archmages",
                "Steh vor allen sechs Erzmagiern");
        faced(mages, "fire_mage", Where.TOWER, "fire_spell_tablet");
        faced(mages, "ice_mage", Where.TOWER, "ice_spell_tablet");
        faced(mages, "lightning_mage", Where.TOWER, "lightning_spell_tablet");
        faced(mages, "nature_mage", Where.TOWER, "nature_spell_tablet");
        faced(mages, "earth_mage", Where.TOWER, "earth_spell_tablet");
        faced(mages, "water_mage", Where.TOWER, "water_spell_tablet");

        Group great = tab.group("great", icon("netherite_sword"), "Eye to Eye", "Auge in Auge", "Stand before the great bosses of all worlds",
                "Steh vor den großen Bossen aller Welten");
        faced(great, "robber_knight", Where.OVERWORLD, "morning_star");
        faced(great, "quetzara", Where.JUNGLE, "quetzal_feather");
        faced(great, "minotaur", Where.OVERWORLD, "labrys");
        faced(great, "cyclops", Where.SEA, "bone");
        faced(great, "necromancer", Where.OVERWORLD, "soul_scythe");
        faced(great, "wild_huntsman", Where.HUNT, "bow");
        faced(great, "ventor", Where.UNDERGROUND, "storm_trident");
        faced(great, "sordin", Where.DEEP_DARK, "tuning_fork");
        faced(great, "warden", Where.DEEP_DARK, "sculk_shrieker");
        faced(great, "elder_guardian", Where.MONUMENT, "prismarine_shard");
        faced(great, "reef_colossus", Where.SEA, "tide_spear");
        faced(great, "anni_troll", Where.OVERWORLD, "glitch_shard");
        faced(great, "glutschmied", Where.NETHER, "glut_spear");
        faced(great, "ignara", Where.NETHER, "flame_whip");
        faced(great, "wither", Where.NETHER, "nether_star");
        faced(great, "minecraft:ender_dragon", Where.END, "dragon_egg");
        faced(great, "asteria", Where.END, "star_lance");
        faced(great, "phasmor", Where.END, "phase_blade");
        faced(great, "moth_queen", Where.FAE, "fae_elytra");
        faced(great, "miss_mystik", Where.FAE, "mystic_top_hat");
        faced(great, "stone_keeper", Where.FAE, "keeper_maul");
        faced(great, "soul_shepherd", Where.SHADOW, "shepherd_crook");
        faced(great, "kraken", Where.URMEER, "kraken_fishing_rod");
        faced(great, "sea_witch", Where.URMEER, "sea_witch_staff");
        faced(great, "star_weaver", Where.VOID, "star_bow");
        faced(great, "shattered_king", Where.VOID, "shattered_crown");
        faced(great, "hour_warden", Where.ABYSS, "minute_hand");
        faced(great, "world_eater", Where.ABYSS, "world_spear");

        Group keepers = tab.group("keepers", icon("chain_belt"), "Keepers of the Wonders", "Hüter der Wunder", "Stand before every mini boss",
                "Steh vor jedem Mini-Boss");
        faced(keepers, "crypt_king", Where.UNDERGROUND, "bone");
        faced(keepers, "brood_mother", Where.UNDERGROUND, "cobweb");
        faced(keepers, "rune_warden", Where.UNDERGROUND, "blank_rune_stone");
        faced(keepers, "troll_father", Where.UNDERGROUND, "troll_club");
        faced(keepers, "gorrak", Where.NETHER, "jailer_bracelet");
        faced(keepers, "chorus_warden", Where.END, "chorus_ring");
        faced(keepers, "shadow_archivist", Where.SHADOW, "archivist_amulet");
        faced(keepers, "void_keeper", Where.VOID, "beacon_ring");
        faced(keepers, "chain_lord", Where.ABYSS, "chain_belt");
        faced(keepers, "ghost_captain", Where.URMEER, "captain_amulet");
        faced(keepers, "thorn_queen", Where.FAE, "rose_bracelet");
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
        tame(tame, "horse", "saddle");
        tame(tame, "donkey", "chest");
        tame(tame, "mule", "golden_carrot");
        tame(tame, "llama", "hay_block");
        tame(tame, "fox", "chicken");
        tame(tame, "raven", "gold_nugget");
        tame(tame, "owl", "rabbit");
        tame(tame, "carrier_pigeon", "beetroot_seeds");
        tame(tame, "griffin", "rabbit_foot");
        tame(tame, "snow_leopard", "mutton");
        tame(tame, "ember_salamander", "magma_cream");
        tame(tame, "mushroomling", "red_mushroom");
        tame(tame, "bloodhound", "beef");
        tame(tame, "truffle_pig", "truffle");
        tame(tame, "giant_turtle", "seagrass");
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
        breed(young, "primeval_elk", "glow_berries");
        breed(young, "goose", "beetroot_seeds");
        breed(young, "wild_boar", "potato");
        breed(young, "giant_crab", "kelp");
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
        ride(saddle, "camel", "cactus");
        ride(saddle, "strider", "warped_fungus_on_a_stick");
        ride(saddle, "skeleton_horse", "bone");
        ride(saddle, "zombie_horse", "rotten_flesh");
        ride(saddle, "nautilus", "nautilus_shell");
        ride(saddle, "happy_ghast", "white_harness");
        ride(saddle, "mammoth", "chest");
        ride(saddle, "giant_turtle", "turtle_scute");
        saddle.challenge("ride_far", icon("golden_horse_armor"), new Catalogue.Goal.Reach(Meters.RIDDEN, 50_000), "Horse Whisperer", "Pferdeflüsterer",
                "Travel 50,000 blocks on the back of animals", "Leg auf dem Rücken von Tieren 50.000 Blöcke zurück");
    }
}
