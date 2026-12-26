package io.github.sirschrolli.kingdomsatwar.datagen;

/**
 * Texte zu den Gegnern der Dungeons (3.2.11): ihre Namen und Spawn-Eier, der Name eines Champions und die Meldung, wenn einer fällt.
 */
final class DungeonMonsterLang {
    private DungeonMonsterLang() {}

    static void register(HeroLang.Text text) {
        monster(text, "grave_warden", "Grave Warden", "Grabwächter");
        monster(text, "crypt_crawler", "Crypt Crawler", "Gruftkriecher");
        monster(text, "bone_caller", "Bone Caller", "Knochenrufer");
        monster(text, "wailing_spirit", "Wailing Spirit", "Klagegeist");
        monster(text, "slag_golem", "Slag Golem", "Schlackengolem");
        monster(text, "spark_imp", "Spark Imp", "Funkenkobold");
        monster(text, "hammer_thrall", "Hammer Thrall", "Hammerknecht");
        monster(text, "soot_wing", "Soot Wing", "Rußschwinge");
        monster(text, "frost_spirit", "Frost Spirit", "Frostgeist");
        monster(text, "ice_spider", "Ice Spider", "Eisspinne");
        monster(text, "rime_wolf", "Rime Wolf", "Raureifwolf");
        monster(text, "frost_tortoise", "Frost Tortoise", "Frostpanzer");
        monster(text, "shell_warrior", "Shell Warrior", "Muschelkrieger");
        monster(text, "deep_eel", "Deep Eel", "Tiefenaal");
        monster(text, "coral_golem", "Coral Golem", "Korallengolem");
        monster(text, "silt_kraken", "Silt Kraken", "Schlickkrake");
        monster(text, "scarab", "Scarab", "Skarabäus");
        monster(text, "sand_wraith", "Sand Wraith", "Sandgeist");
        // die Herren des Sandgrabs (3.3.3): Wächter und Endgegner
        monster(text, "jackal_warden", "Jackal Warden", "Schakalwächter");
        monster(text, "sand_pharaoh", "Sand Pharaoh", "Sandpharao");
        // das Spinnennest (3.3.4): Spinnlinge und Weberinnen, der Spinnenritter als Wächter, die Spinnenkönigin als Endgegnerin
        monster(text, "spiderling", "Spiderling", "Spinnling");
        monster(text, "web_weaver", "Web Weaver", "Weberin");
        monster(text, "spider_knight", "Spider Knight", "Spinnenritter");
        monster(text, "spider_queen", "Spider Queen", "Spinnenkönigin");
        // die Pilzhöhle (3.3.5): Sporenboviste und Schreitpilze, der Pilzkoloss als Wächter, die Myzelmutter als Endgegnerin
        monster(text, "spore_puffer", "Spore Puffer", "Sporenbovist");
        monster(text, "shroom_walker", "Shroom Walker", "Schreitpilz");
        monster(text, "fungal_colossus", "Fungal Colossus", "Pilzkoloss");
        monster(text, "mycelium_mother", "Mycelium Mother", "Myzelmutter");
        // das Uhrwerk (3.3.6): Aufziehsoldaten und Zahnradroller, der Messingwächter als Wächter, der Uhrmacher als Endgegner
        monster(text, "clockwork_soldier", "Clockwork Soldier", "Aufziehsoldat");
        monster(text, "gear_roller", "Gear Roller", "Zahnradroller");
        monster(text, "brass_sentinel", "Brass Sentinel", "Messingwächter");
        monster(text, "clockmaker", "Clockmaker", "Uhrmacher");

        // die Champions
        text.add("entity.kingdomsatwar.champion", "%s Champion", "%s (Champion)");
        text.add("message.kingdomsatwar.dungeon.champion_slain", "A champion has fallen: %s", "Ein Champion ist gefallen: %s");
    }

    private static void monster(HeroLang.Text text, String id, String english, String deutsch) {
        text.add("entity.kingdomsatwar." + id, english, deutsch);
        text.add("item.kingdomsatwar." + id + "_spawn_egg", english + " Spawn Egg", deutsch + "-Spawn-Ei");
    }
}
