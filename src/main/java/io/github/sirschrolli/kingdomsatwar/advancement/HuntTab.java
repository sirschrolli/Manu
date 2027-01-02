package io.github.sirschrolli.kingdomsatwar.advancement;

import static io.github.sirschrolli.kingdomsatwar.advancement.Make.entities;
import static io.github.sirschrolli.kingdomsatwar.advancement.Make.hunter;
import static io.github.sirschrolli.kingdomsatwar.advancement.Make.icon;
import static io.github.sirschrolli.kingdomsatwar.advancement.Make.kill;
import static io.github.sirschrolli.kingdomsatwar.advancement.Make.reach;

import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Goal;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Group;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Tab;
import net.minecraft.stats.Stats;

/** Die Jagd: jeden Feind zum ersten Mal besiegt, die häufigen auch fünfundzwanzig-, hundert- und fünfhundertmal, dazu die Kunststücke. */
final class HuntTab {
    private static final Goal GRANTED = new Goal.Granted();

    private HuntTab() {}

    static void fill(Tab tab) {
        first(tab);
        tiers(tab);
        totals(tab);
        feats(tab);
    }

    // =====================================================================================
    // Zum ersten Mal
    // =====================================================================================

    private static void first(Tab tab) {
        Group dead = tab.group("undead", icon("bone"), "Rest in Peace", "Ruhet in Frieden", "Defeat every kind of undead", "Besiege jede Art von Untoten");
        kill(dead, "zombie", Where.NIGHT, "rotten_flesh");
        kill(dead, "husk", Where.DESERT, "rotten_flesh");
        kill(dead, "drowned", Where.SEA, "trident");
        kill(dead, "zombie_villager", Where.NIGHT, "rotten_flesh");
        kill(dead, "skeleton", Where.NIGHT, "bone");
        kill(dead, "stray", Where.SNOW, "bone");
        kill(dead, "bogged", Where.SWAMP, "bone");
        kill(dead, "parched", Where.DESERT, "bone");
        kill(dead, "phantom", Where.SLEEPLESS, "phantom_membrane");
        kill(dead, "zombie_nautilus", Where.SEA, "nautilus_shell");
        kill(dead, "ghost_hound", Where.HUNT, "bone");
        kill(dead, "ghost_rider", Where.HUNT, "iron_sword");

        Group crawling = tab.group("vermin", icon("spider_eye"), "Pest Control", "Kammerjäger", "Defeat everything that crawls",
                "Besiege alles, was kriecht und schleicht");
        kill(crawling, "creeper", Where.NIGHT, "gunpowder");
        kill(crawling, "spider", Where.NIGHT, "string");
        kill(crawling, "cave_spider", Where.SULFUR, "spider_eye");
        kill(crawling, "silverfish", Where.INFESTED, "stone");
        kill(crawling, "slime", Where.SWAMP, "slime_ball");
        kill(crawling, "sulfur_cube", Where.SULFUR, "gunpowder");
        kill(crawling, "witch", Where.SWAMP, "glass_bottle");
        kill(crawling, "guardian", Where.GUARDED, "prismarine_shard");
        kill(crawling, "breeze", Where.ARENA, "breeze_rod");
        kill(crawling, "mire_shambler", Where.SWAMP, "bog_heart");
        kill(crawling, "mire_snapper", Where.SWAMP, "venom_fang");
        kill(crawling, "shark", Where.WARM_SEA, "shark_tooth");
        kill(crawling, "anglerfish", Where.DEEP_SEA, "angler_lure");
        kill(crawling, "giant_crab", Where.COAST, "crab_claw");

        Group legends = tab.group("monsters", icon("silver_arrow"), "Monster Slayer", "Ungeheuer", "Defeat the monsters of legend",
                "Besiege die Ungeheuer der Sagen");
        kill(legends, "werewolf", Where.FOREST, "werewolf_claw");
        kill(legends, "vampire", Where.NIGHT, "blood_vial");
        kill(legends, "cave_troll", Where.CAVES, "troll_club");
        kill(legends, "lindworm", Where.HILLS, "bone");
        kill(legends, "basilisk", Where.DRIPSTONE, "basilisk_eye");
        kill(legends, "yeti", Where.PEAKS, "snowball");
        kill(legends, "kobold", Where.CAVES, "gold_nugget");
        kill(legends, "mimic", Where.CHEST, "chest");
        kill(legends, "mirror_image", Where.MIRROR, "mirror_shard");

        Group outlaws = tab.group("lawless", icon("shackles"), "Law and Order", "Recht und Ordnung", "Defeat every kind of outlaw",
                "Besiege jede Art von Gesetzlosen");
        kill(outlaws, "bandit", Where.BANDITS, "iron_sword");
        kill(outlaws, "bandit_archer", Where.BANDITS, "bow");
        kill(outlaws, "bandit_captain", Where.BANDITS, "captain_ring");
        kill(outlaws, "pirate", Where.PIRATES, "cutlass");
        kill(outlaws, "pirate_captain", Where.PIRATES, "pirate_treasure_map");
        kill(outlaws, "pillager", Where.PATROLS, "crossbow");
        kill(outlaws, "vindicator", Where.RAVENROCK, "iron_axe");
        kill(outlaws, "evoker", Where.RAVENROCK, "totem_of_undying");
        kill(outlaws, "vex", Where.RAVENROCK, "iron_sword");

        Group war = tab.group("war", icon("white_banner"), "War of the Banners", "Krieg der Banner", "Defeat warriors of every rank of the hostile realms",
                "Besiege Krieger jeden Ranges der feindlichen Reiche");
        kill(war, "realm_footman", Where.CASTLES, "steel_sword");
        kill(war, "realm_archer", Where.CASTLES, "bow");
        kill(war, "realm_crossbowman", Where.CASTLES, "crossbow");
        kill(war, "realm_knight", Where.CASTLES, "steel_helmet");
        kill(war, "realm_captain", Where.CASTLES, "steel_halberd");
        kill(war, "realm_lord", Where.CASTLES, "gemstone_crown");

        // die Truppen der Reiche (2.0)
        Group host = tab.group("host", icon("realm_captain_spawn_egg"), "Broken Ranks", "Reihen gebrochen",
                "Defeat every kind of troop the realms lead into the field", "Besiege jede Truppe, die die Reiche ins Feld führen");
        kill(host, "realm_pikeman", Where.CASTLES, "steel_halberd");
        kill(host, "realm_halberdier", Where.CASTLES, "steel_halberd");
        kill(host, "realm_longbowman", Where.CASTLES, "bow");
        kill(host, "realm_guard", Where.CASTLES, "steel_helmet");
        kill(host, "realm_bannerman", Where.CASTLES, "white_banner");
        kill(host, "realm_drummer", Where.CASTLES, "stick");
        kill(host, "realm_healer", Where.CASTLES, "sweet_berries");
        kill(host, "realm_hound", Where.CASTLES, "bone");
        kill(host, "realm_greatsword", Where.HOSTS, "steel_sword");
        kill(host, "realm_berserker", Where.HOSTS, "steel_axe");
        kill(host, "realm_pavisier", Where.HOSTS, "crossbow");
        kill(host, "realm_firepot", Where.HOSTS, "fire_charge");
        kill(host, "realm_battlemage", Where.HOSTS, "aetherit_staff");
        kill(host, "realm_assassin", Where.HOSTS, "iron_sword");
        kill(host, "realm_dragonhunter", Where.HOSTS, "ballista_bolt");
        kill(host, "realm_lancer", Where.HOSTS, "knight_lance");
        kill(host, "realm_horse_archer", Where.HOSTS, "bow");
        kill(host, "realm_scout", Where.HOSTS, "spyglass");
        kill(host, "realm_chariot", Where.HOSTS, "saddle");
        kill(host, "realm_dragon_rider", Where.HOSTS, "dragon_saddle");

        Group nether = tab.group("embers", icon("blaze_powder"), "Playing with Fire", "Spiel mit dem Feuer", "Defeat every monster of the Nether",
                "Besiege jedes Ungeheuer des Nethers");
        kill(nether, "piglin", Where.NETHER, "gold_ingot");
        kill(nether, "piglin_brute", Where.NETHER_GOLD, "golden_axe");
        kill(nether, "zombified_piglin", Where.NETHER, "gold_nugget");
        kill(nether, "hoglin", Where.NETHER, "porkchop");
        kill(nether, "zoglin", Where.ASTRAY, "rotten_flesh");
        kill(nether, "ghast", Where.NETHER, "ghast_tear");
        kill(nether, "blaze", Where.NETHER_FORT, "blaze_rod");
        kill(nether, "magma_cube", Where.NETHER, "magma_cream");
        kill(nether, "wither_skeleton", Where.NETHER_FORT, "wither_skeleton_skull");
        kill(nether, "ember_wyrm", Where.NETHER_LAVA, "ember_scale");
        kill(nether, "ash_wraith", Where.NETHER, "ash_veil");

        Group beyond = tab.group("strangers", icon("void_shard"), "Strangers from Other Worlds", "Fremde aus anderen Welten",
                "Defeat the monsters of the End, the Shadow World, the Fae Realm, the Void and the Abyss",
                "Besiege die Ungeheuer des Ends, der Schattenwelt, des Feenreichs, der Leere und des Abgrunds");
        kill(beyond, "enderman", Where.END, "ender_pearl");
        kill(beyond, "endermite", Where.END, "ender_pearl");
        kill(beyond, "shulker", Where.END, "shulker_shell");
        kill(beyond, "chorus_maw", Where.END, "chorus_fruit");
        kill(beyond, "rift_hound", Where.END, "bone");
        kill(beyond, "shade_stalker", Where.SHADOW, "shadow_essence");
        kill(beyond, "crystal_crawler", Where.SHADOW, "night_crystal_shard");
        kill(beyond, "night_wing", Where.SHADOW, "leather");
        kill(beyond, "thorn_wight", Where.FAE, "sweet_berries");
        kill(beyond, "void_maw", Where.VOID, "void_shard");
        kill(beyond, "shard_warden", Where.ABYSS, "abyssite_shard");
        kill(beyond, "distortling", Where.ABYSS, "abyssite_shard");
        kill(beyond, "seraphling", Where.CREATION, "feather");

        Group deep = tab.group("dungeon_foes", icon("iron_door"), "Dungeon Delver", "Kerkerkriecher", "Defeat the monsters of all eight kinds of dungeons",
                "Besiege die Ungeheuer aller acht Arten von Dungeons");
        kill(deep, "grave_warden", Where.CRYPT, "iron_sword");
        kill(deep, "crypt_crawler", Where.CRYPT, "bone");
        kill(deep, "bone_caller", Where.CRYPT, "bone");
        kill(deep, "wailing_spirit", Where.CRYPT, "soul_ash");
        kill(deep, "slag_golem", Where.FORGE, "magma_block");
        kill(deep, "spark_imp", Where.FORGE, "blaze_powder");
        kill(deep, "hammer_thrall", Where.FORGE, "iron_ingot");
        kill(deep, "soot_wing", Where.FORGE, "coal");
        kill(deep, "frost_spirit", Where.ICE_VAULT, "snowball");
        kill(deep, "ice_spider", Where.ICE_VAULT, "string");
        kill(deep, "rime_wolf", Where.ICE_VAULT, "bone");
        kill(deep, "frost_tortoise", Where.ICE_VAULT, "blue_ice");
        kill(deep, "shell_warrior", Where.SUNKEN, "nautilus_shell");
        kill(deep, "deep_eel", Where.SUNKEN, "cod");
        kill(deep, "coral_golem", Where.SUNKEN, "tube_coral_block");
        kill(deep, "silt_kraken", Where.SUNKEN, "ink_sac");
        kill(deep, "scarab", Where.TOMB, "gold_nugget");
        kill(deep, "sand_wraith", Where.TOMB, "sand");
        kill(deep, "spiderling", Where.NEST, "string");
        kill(deep, "web_weaver", Where.NEST, "cobweb");
        kill(deep, "spore_puffer", Where.FUNGAL, "brown_mushroom");
        kill(deep, "shroom_walker", Where.FUNGAL, "red_mushroom");
        kill(deep, "clockwork_soldier", Where.CLOCKWORK, "clock");
        kill(deep, "gear_roller", Where.CLOCKWORK, "copper_ingot");
    }

    // =====================================================================================
    // Jäger, Meisterjäger, Legende
    // =====================================================================================

    private static void tiers(Tab tab) {
        Group night = tab.group("night_hunter", icon("clock"), "Hunter of the Night", "Jäger der Nacht", "Become a legend against the creatures of the night",
                "Werde zur Legende gegen die Kreaturen der Nacht");
        hunter(night, "zombie", "rotten_flesh", 25, 100, 500);
        hunter(night, "skeleton", "bone", 25, 100, 500);
        hunter(night, "creeper", "gunpowder", 25, 100, 500);
        hunter(night, "spider", "string", 25, 100, 500);
        hunter(night, "drowned", "trident", 25, 100, 250);
        hunter(night, "husk", "rotten_flesh", 25, 100, 250);
        hunter(night, "stray", "bone", 25, 100, 250);
        hunter(night, "slime", "slime_ball", 25, 100, 250);
        hunter(night, "witch", "glass_bottle", 10, 50, 100);
        hunter(night, "phantom", "phantom_membrane", 10, 50, 100);

        Group law = tab.group("law_hunter", icon("wanted_poster"), "Wanted: Dead or Alive", "Tot oder lebendig", "Become a legend against outlaws and monsters",
                "Werde zur Legende gegen Gesetzlose und Ungeheuer");
        hunter(law, "bandit", "iron_sword", 25, 100, 250);
        hunter(law, "pirate", "cutlass", 25, 100, 250);
        hunter(law, "pillager", "crossbow", 25, 100, 250);
        hunter(law, "vindicator", "iron_axe", 10, 50, 100);
        hunter(law, "realm_footman", "steel_sword", 25, 100, 250);
        hunter(law, "werewolf", "werewolf_claw", 5, 25, 50);
        hunter(law, "vampire", "blood_vial", 5, 25, 50);
        hunter(law, "cave_troll", "troll_club", 5, 25, 50);

        Group worlds = tab.group("world_hunter", icon("ender_eye"), "Hunter of the Worlds", "Jäger der Welten", "Become a legend against the monsters of other worlds",
                "Werde zur Legende gegen die Ungeheuer der anderen Welten");
        hunter(worlds, "piglin", "gold_ingot", 25, 100, 250);
        hunter(worlds, "hoglin", "porkchop", 10, 50, 100);
        hunter(worlds, "blaze", "blaze_rod", 25, 100, 250);
        hunter(worlds, "ghast", "ghast_tear", 10, 50, 100);
        hunter(worlds, "magma_cube", "magma_cream", 25, 100, 250);
        hunter(worlds, "wither_skeleton", "wither_skeleton_skull", 25, 100, 250);
        hunter(worlds, "enderman", "ender_pearl", 25, 100, 500);
        hunter(worlds, "shulker", "shulker_shell", 10, 50, 100);
        hunter(worlds, "shade_stalker", "shadow_essence", 10, 50, 100);
        hunter(worlds, "void_maw", "void_shard", 10, 50, 100);
    }

    // =====================================================================================
    // Alles zusammen
    // =====================================================================================

    private static void totals(Tab tab) {
        Group all = tab.group("tally", icon("netherite_sword"), "The Long Tally", "Die lange Strichliste", "Fill the whole tally", "Fülle die ganze Strichliste");
        reach(all, "kills", "iron_sword", Meter.stat(Stats.MOB_KILLS), "Defeat %s creatures in total", "Besiege insgesamt %s Wesen",
                50, "Blooded", "Feuertaufe", 250, "Seasoned Fighter", "Kampferprobt", 1_000, "Veteran", "Veteran", 2_500, "Terror of the Night",
                "Schrecken der Nacht", 5_000, "One-Person Army", "Ein Heer für sich", 10_000, "Living Storm", "Lebender Sturm", 15_000, "The Last One Standing",
                "Wer am Ende steht");
        reach(all, "bosses", "dragon_shield", Meters.BOSSES, "Defeat %s bosses", "Besiege %s Bosse", 5, "Giant Slayer", "Riesenbezwinger", 25,
                "Collector of Crowns", "Kronensammler", 100, "Nobody Left to Fear", "Niemand mehr zu fürchten");
        all.goal("undead_1000", icon("golden_apple"), new Goal.Kills(entities("zombie husk drowned zombie_villager skeleton stray bogged parched phantom "
                + "zombified_piglin wither_skeleton zoglin zombie_nautilus grave_warden crypt_crawler"), 1_000), "Gravedigger", "Totengräber",
                "Lay 1,000 undead to rest", "Bring 1.000 Untote zur Ruhe");
        all.goal("spiders_250", icon("cobweb"), new Goal.Kills(entities("spider cave_spider ice_spider spiderling web_weaver brood_mother spider_queen"), 250),
                "Arachnophobe No More", "Keine Angst vor acht Beinen", "Defeat 250 spiders of any kind", "Besiege 250 Spinnen aller Art");
        all.goal("nether_500", icon("fire_charge"), new Goal.Kills(entities("piglin piglin_brute zombified_piglin hoglin zoglin ghast blaze magma_cube "
                + "wither_skeleton ember_wyrm ash_wraith"), 500), "Hellfire Club", "Durchs Feuer gegangen", "Defeat 500 monsters of the Nether",
                "Besiege 500 Ungeheuer des Nethers");
        all.goal("dungeon_500", icon("iron_door"), new Goal.Kills(entities("grave_warden crypt_crawler bone_caller wailing_spirit slag_golem spark_imp "
                + "hammer_thrall soot_wing frost_spirit ice_spider rime_wolf frost_tortoise shell_warrior deep_eel coral_golem silt_kraken scarab sand_wraith "
                + "spiderling web_weaver spore_puffer shroom_walker clockwork_soldier gear_roller"), 500), "Master of the Dungeons", "Schrecken der Dungeons",
                "Defeat 500 monsters in dungeons", "Besiege 500 Ungeheuer in Dungeons");
        all.goal("realm_500", icon("white_banner"), new Goal.Kills(entities("realm_footman realm_archer realm_crossbowman realm_knight realm_captain realm_lord "
                + "realm_pikeman realm_greatsword realm_halberdier realm_berserker realm_longbowman realm_pavisier realm_firepot realm_healer realm_drummer "
                + "realm_bannerman realm_battlemage realm_assassin realm_guard realm_dragonhunter realm_lancer realm_horse_archer realm_scout"), 500), "Warlord", "Kriegsherr", "Defeat 500 warriors of the realms", "Besiege 500 Krieger der Reiche");
    }

    // =====================================================================================
    // Kunststücke
    // =====================================================================================

    private static void feats(Tab tab) {
        Group feats = tab.group("feats", icon("target"), "Feats of Arms", "Kunststücke", "Master every feat", "Beherrsche jedes Kunststück");
        feats.task("fist", icon("leather"), GRANTED, "Bare Knuckles", "Mit bloßen Händen", "Defeat a monster with your bare hands",
                "Besiege ein Ungeheuer mit bloßen Händen");
        feats.task("arrow", icon("bow"), GRANTED, "First Arrow", "Der erste Pfeil", "Defeat a monster with an arrow", "Besiege ein Ungeheuer mit einem Pfeil");
        feats.goal("long_shot", icon("spyglass"), GRANTED, "Eagle Eye", "Adlerauge", "Defeat a monster with a shot from 40 blocks away",
                "Besiege ein Ungeheuer mit einem Schuss aus 40 Blöcken Entfernung");
        feats.challenge("sniper", icon("crossbow"), GRANTED, "Beyond the Horizon", "Hinter dem Horizont", "Defeat a monster with a shot from 80 blocks away",
                "Besiege ein Ungeheuer mit einem Schuss aus 80 Blöcken Entfernung");
        feats.task("thrown", icon("javelin"), GRANTED, "Let It Fly", "Wurfgewaltig", "Defeat a monster with a thrown weapon",
                "Besiege ein Ungeheuer mit einer geworfenen Waffe");
        feats.task("spell", icon("aetherit_staff"), GRANTED, "Word of Power", "Wort der Macht", "Defeat a monster with a spell",
                "Besiege ein Ungeheuer mit einem Zauber");
        feats.task("fire", icon("flint_and_steel"), GRANTED, "Well Done", "Gut durchgebraten", "Defeat a burning monster", "Besiege ein brennendes Ungeheuer");
        feats.task("fall", icon("feather"), GRANTED, "Mind the Edge", "Vorsicht, Kante", "Knock a monster to its death", "Stoß ein Ungeheuer in den Tod");
        feats.goal("saddle", icon("saddle"), GRANTED, "Cavalry Charge", "Reiterangriff", "Defeat a monster from the saddle", "Besiege ein Ungeheuer aus dem Sattel");
        feats.goal("gliding", icon("elytra"), GRANTED, "Death from Above", "Tod von oben", "Defeat a monster while gliding", "Besiege ein Ungeheuer im Gleitflug");
        feats.goal("diving", icon("trident"), GRANTED, "Underwater Duel", "Zweikampf unter Wasser", "Defeat a monster while both of you are under water",
                "Besiege ein Ungeheuer, während ihr beide unter Wasser seid");
        feats.goal("last_heart", icon("heart_crystal"), GRANTED, "By a Thread", "Am seidenen Faden", "Defeat a monster with less than one heart left",
                "Besiege ein Ungeheuer, wenn dir weniger als ein Herz bleibt");
        feats.goal("triple", icon("iron_axe"), GRANTED, "Three at a Blow", "Drei auf einen Streich", "Defeat three monsters within one second",
                "Besiege drei Ungeheuer innerhalb einer Sekunde");
        feats.challenge("rampage", icon("netherite_axe"), GRANTED, "Rampage", "Im Rausch", "Defeat ten monsters within ten seconds",
                "Besiege zehn Ungeheuer innerhalb von zehn Sekunden");
        feats.goal("full_moon", icon("moon_amulet"), GRANTED, "By the Light of the Moon", "Bei Vollmond", "Defeat a werewolf under the full moon",
                "Besiege einen Werwolf bei Vollmond");
        feats.goal("own_medicine", icon("skeleton_skull"), GRANTED, "Own Medicine", "Die eigene Medizin", "Defeat a skeleton with an arrow",
                "Besiege ein Gerippe mit einem Pfeil");
        feats.goal("big_hit", icon("draconium_warhammer"), GRANTED, "One Mighty Blow", "Ein gewaltiger Hieb", "Deal 50 damage with a single blow",
                "Richte mit einem einzigen Hieb 50 Schaden an");
        feats.challenge("huge_hit", icon("ember_hammer"), GRANTED, "The Earth Trembles", "Die Erde bebt", "Deal 150 damage with a single blow",
                "Richte mit einem einzigen Hieb 150 Schaden an");
        feats.goal("companion", icon("bone"), GRANTED, "Good Boy", "Braver Junge", "Let one of your tamed animals defeat a monster",
                "Lass eines deiner zahmen Tiere ein Ungeheuer besiegen");
        feats.goal("soldier", icon("steel_sword"), GRANTED, "Leading the Charge", "In vorderster Reihe", "Let one of your soldiers defeat a monster",
                "Lass einen deiner Soldaten ein Ungeheuer besiegen");
        feats.challenge("naked_boss", icon("leather_boots"), GRANTED, "The Emperor's New Clothes", "Des Kaisers neue Kleider", "Defeat a boss without wearing armour",
                "Besiege einen Boss, ohne eine Rüstung zu tragen");
        feats.challenge("untouched_boss", icon("diamond_chestplate"), GRANTED, "Not a Scratch", "Kein Kratzer",
                "Defeat a boss without being hit by it even once", "Besiege einen Boss, ohne ein einziges Mal von ihm getroffen zu werden");
        reach(feats, "damage", "blaze_powder", Meters.DAMAGE, "Deal %s damage in total", "Richte insgesamt %s Schaden an", 5_000, "Hard Hitter",
                "Harter Schläger", 50_000, "Wrecking Ball", "Abrissbirne", 250_000, "Force of Nature", "Naturgewalt");
        reach(feats, "blocked", "shield", Meters.BLOCKED, "Block %s damage with a shield", "Fang mit dem Schild %s Schaden ab", 100, "Shield Up", "Schild hoch",
                2_500, "Living Wall", "Lebende Mauer", 10_000, "Unbreakable", "Unbeugsam");
        reach(feats, "hurt", "red_dye", Meters.HURT, "Take %s damage in total", "Steck insgesamt %s Schaden ein", 1_000, "Tough as Leather", "Zäh wie Leder",
                10_000, "Made of Iron", "Aus Eisen gemacht");
    }
}
