package io.github.sirschrolli.kingdomsatwar.datagen;

/**
 * Untertitel der eigenen Stimmen (seit 4.0.2): je Wesen Ruhe, Schmerz, Tod und Schritt
 * („subtitles.kingdomsatwar.entity.&lt;wesen&gt;.ambient“, „.hurt“, „.death“, „.step“).
 */
final class VoiceLang {
    private VoiceLang() {}

    /** name, Name (en), Name (de), Ruhe (en), Ruhe (de), Schritt (en), Schritt (de). */
    private static final String[][] WESEN = {
            {"spiderling", "Spiderling", "Spinnling", "Spiderling chitters", "Spinnling klappert", "Spiderling scuttles", "Spinnling krabbelt"},
            {"web_weaver", "Web Weaver", "Weberin", "Web Weaver hisses", "Weberin zischt", "Web Weaver scuttles", "Weberin krabbelt"},
            {"spider_knight", "Spider Knight", "Spinnenritter", "Spider Knight rasps", "Spinnenritter schnarrt", "Spider Knight scuttles",
                    "Spinnenritter krabbelt"},
            {"brood_mother", "Brood Mother", "Brutmutter", "Brood Mother hisses", "Brutmutter zischt", "Brood Mother scuttles",
                    "Brutmutter krabbelt"},
            {"spider_queen", "Spider Queen", "Spinnenkönigin", "Spider Queen rasps", "Spinnenkönigin schnarrt", "Spider Queen scuttles",
                    "Spinnenkönigin krabbelt"},
            {"crypt_king", "Crypt King", "Gruftkönig", "Crypt King breathes", "Gruftkönig raunt", "Crypt King walks", "Gruftkönig schreitet"},
            {"chain_lord", "Chain Lord", "Kettenfürst", "Chains rattle", "Ketten klirren", "Chain Lord walks", "Kettenfürst schreitet"},
            {"grave_warden", "Grave Warden", "Grabwächter", "Grave Warden rumbles", "Grabwächter grollt", "Grave Warden stomps",
                    "Grabwächter stampft"},
            {"bone_caller", "Bone Caller", "Knochenrufer", "Bone Caller whispers", "Knochenrufer raunt", "Bone Caller walks",
                    "Knochenrufer geht"},
            {"crypt_crawler", "Crypt Crawler", "Gruftkriecher", "Crypt Crawler gurgles", "Gruftkriecher gurgelt", "Crypt Crawler drags itself",
                    "Gruftkriecher schleppt sich"},
            {"thorn_wight", "Thorn Wight", "Dornwicht", "Thorn Wight creaks", "Dornwicht knarrt", "Thorn Wight walks", "Dornwicht schreitet"},
            {"mycelium_mother", "Mycelium Mother", "Myzelmutter", "Mycelium Mother breathes", "Myzelmutter atmet", "Mycelium Mother squelches",
                    "Myzelmutter schmatzt"},
            {"fungal_colossus", "Fungal Colossus", "Pilzkoloss", "Fungal Colossus groans", "Pilzkoloss ächzt", "Fungal Colossus stomps",
                    "Pilzkoloss stampft"},
            {"shroom_walker", "Shroom Walker", "Schreitpilz", "Shroom Walker squeaks", "Schreitpilz quietscht", "Shroom Walker squelches",
                    "Schreitpilz schmatzt"},
            {"spore_puffer", "Spore Puffer", "Sporenbovist", "Spore Puffer puffs", "Sporenbovist pufft", "Spore Puffer hops",
                    "Sporenbovist hüpft"},
            {"gear_roller", "Gear Roller", "Zahnradroller", "Gear Roller ticks", "Zahnradroller tickt", "Gear Roller rolls",
                    "Zahnradroller rollt"},
            {"clockwork_soldier", "Clockwork Soldier", "Aufziehsoldat", "Clockwork Soldier winds up", "Aufziehsoldat zieht sich auf",
                    "Clockwork Soldier clanks", "Aufziehsoldat stapft"},
            {"brass_sentinel", "Brass Sentinel", "Messingwächter", "Brass Sentinel whirs", "Messingwächter schnurrt", "Brass Sentinel stomps",
                    "Messingwächter stampft"},
            {"slag_golem", "Slag Golem", "Schlackengolem", "Slag Golem bubbles", "Schlackengolem blubbert", "Slag Golem stomps",
                    "Schlackengolem stampft"},
            {"rune_warden", "Rune Warden", "Runenwächter", "Rune Warden hums", "Runenwächter summt", "Rune Warden stomps", "Runenwächter stampft"},
            {"hammer_thrall", "Hammer Thrall", "Hammerknecht", "Hammer Thrall grunts", "Hammerknecht grunzt", "Hammer Thrall walks",
                    "Hammerknecht stapft"},
            {"gorrak", "Gorrak", "Gorrak", "Gorrak grunts", "Gorrak grunzt", "Gorrak stomps", "Gorrak stampft"},
            {"dungeon_master", "Manuel", "Manuel", "Manuel chuckles", "Manuel schmunzelt", "", ""},
            // seit 4.0.3: Wildnis, Wüste und Meer (was fliegt oder schwebt, hat keinen eigenen Schritt)
            {"minotaur", "Asterion", "Asterion", "Asterion snorts", "Asterion schnaubt", "Hooves stomp", "Hufe stampfen"},
            {"sand_pharaoh", "Sand Pharaoh", "Sandpharao", "Sand Pharaoh rasps", "Sandpharao raunt", "Sand Pharaoh shuffles",
                    "Sandpharao schlurft"},
            {"sand_wraith", "Sand Wraith", "Sandgeist", "Sand Wraith whispers", "Sandgeist flüstert", "Sand trickles", "Sand rieselt"},
            {"scarab", "Scarab", "Skarabäus", "Scarab clicks", "Skarabäus klickt", "Scarab skitters", "Skarabäus krabbelt"},
            {"jackal_warden", "Jackal Warden", "Schakalwächter", "Jackal Warden pants and snarls", "Schakalwächter hechelt und faucht",
                    "Jackal Warden pads", "Schakalwächter schleicht"},
            {"ice_spider", "Ice Spider", "Eisspinne", "Ice Spider hisses", "Eisspinne zischt", "Ice Spider scuttles", "Eisspinne krabbelt"},
            {"frost_spirit", "Frost Spirit", "Frostgeist", "Frost Spirit breathes", "Frostgeist haucht", "", ""},
            {"frost_tortoise", "Frost Tortoise", "Frostpanzer", "Frost Tortoise hisses", "Frostpanzer zischt", "Frost Tortoise stomps",
                    "Frostpanzer stapft"},
            {"coral_golem", "Coral Golem", "Korallengolem", "Coral Golem rumbles", "Korallengolem brummt", "Coral Golem stomps",
                    "Korallengolem stampft"},
            {"shell_warrior", "Shell Warrior", "Muschelkrieger", "Shell Warrior gurgles", "Muschelkrieger gurgelt", "Shell Warrior splashes",
                    "Muschelkrieger patscht"},
            {"deep_eel", "Deep Eel", "Tiefenaal", "Deep Eel hisses", "Tiefenaal zischt", "Deep Eel slithers", "Tiefenaal gleitet"},
            {"silt_kraken", "Silt Kraken", "Schlickkrake", "Silt Kraken squelches", "Schlickkrake schmatzt", "Suckers pop", "Saugnäpfe ploppen"},
            {"moon_moth", "Moon Moth", "Mondfalter", "Moon Moth flutters", "Mondfalter flattert", "", ""},
            {"night_wing", "Night Wing", "Nachtschwinge", "Night Wing screeches", "Nachtschwinge kreischt", "", ""},
            {"soot_wing", "Soot Wing", "Rußschwinge", "Soot Wing squeaks", "Rußschwinge fiept", "", ""},
            {"spark_imp", "Spark Imp", "Funkenkobold", "Spark Imp giggles", "Funkenkobold kichert", "", ""},
            {"vineling", "Vineling", "Rankling", "Vineling rustles", "Rankling raschelt", "Vineling scurries", "Rankling huscht"},
            {"crystal_crawler", "Crystal Crawler", "Kristallkriecher", "Crystal Crawler clicks", "Kristallkriecher klickt",
                    "Crystal Crawler scuttles", "Kristallkriecher krabbelt"},
            {"chorus_warden", "Chorus Warden", "Gartenhüter", "Chorus Warden murmurs", "Gartenhüter raunt", "Chorus Warden walks",
                    "Gartenhüter schreitet"},
            // seine Ruhe (Zirpen) hat schon einen Untertitel von der Sternenweberin
            {"star_spiderling", "Star Spiderling", "Sternspinnling", "", "", "Star Spiderling scuttles", "Sternspinnling krabbelt"},
            // seit 4.0.4: Menschen und Wesen der Nacht (Soldaten und Banditen haben ihre Untertitel schon seit langem)
            {"human_male", "Man", "Mann", "Man murmurs", "Mann murmelt", "", ""},
            {"human_female", "Woman", "Frau", "Woman murmurs", "Frau murmelt", "", ""},
            {"vampire", "Vampire", "Vampir", "Vampire chuckles softly", "Vampir lacht leise", "", ""},
            {"necromancer", "Malachor", "Malachor", "Malachor mutters", "Malachor raunt", "", ""},
            {"shadow_archivist", "Shadow Archivist", "Schattenarchivar", "Shadow Archivist whispers", "Schattenarchivar flüstert", "", ""},
            {"shade_stalker", "Shade Stalker", "Schattenpirscher", "Shade Stalker breathes", "Schattenpirscher atmet", "", ""},
            {"wailing_spirit", "Wailing Spirit", "Klagegeist", "Wailing Spirit moans", "Klagegeist klagt", "", ""},
            {"ghost_captain", "Captain Blacktide", "Kapitän Schwarzflut", "Captain Blacktide gurgles", "Kapitän Schwarzflut gurgelt",
                    "Wet boots stomp", "Nasse Stiefel stapfen"},
            {"umbrer", "Umbran", "Umbrer", "Umbran whispers", "Umbrer flüstert", "", ""},
            {"goblin", "Goblin", "Goblin", "Goblin chatters", "Goblin schnattert", "", ""},
            // seit 4.0.5: die Drachen nach ihrem Element (Schritt und Schwingen bleiben die gemeinsamen)
            {"fire_dragon", "Fire Dragon", "Feuerdrache", "Fire Dragon growls", "Feuerdrache knurrt", "", ""},
            {"ice_dragon", "Ice Dragon", "Eisdrache", "Ice Dragon hisses", "Eisdrache faucht", "", ""},
            {"lightning_dragon", "Lightning Dragon", "Blitzdrache", "Lightning Dragon growls", "Blitzdrache knurrt", "", ""},
            {"nature_dragon", "Nature Dragon", "Naturdrache", "Nature Dragon rumbles", "Naturdrache brummt", "", ""},
            {"earth_dragon", "Earth Dragon", "Erddrache", "Earth Dragon growls", "Erddrache grollt", "", ""},
            {"water_dragon", "Water Dragon", "Wasserdrache", "Water Dragon gurgles", "Wasserdrache gurgelt", "", ""},
            {"shadow_dragon", "Nyxar", "Nyxar", "Nyxar breathes", "Nyxar haucht", "", ""},
            // seit 4.0.6: die Erzmagier
            {"fire_mage", "Ignatius", "Ignatius", "Ignatius murmurs", "Ignatius raunt", "", ""},
            {"ice_mage", "Isolde", "Isolde", "Isolde murmurs", "Isolde raunt", "", ""},
            {"lightning_mage", "Fulgor", "Fulgor", "Fulgor murmurs", "Fulgor raunt", "", ""},
            {"nature_mage", "Sylvana", "Sylvana", "Sylvana murmurs", "Sylvana raunt", "", ""},
            {"earth_mage", "Gorvan", "Gorvan", "Gorvan murmurs", "Gorvan raunt", "", ""},
            {"water_mage", "Marena", "Marena", "Marena murmurs", "Marena raunt", "", ""},
    };

    /** Die Erzmagier rufen ihre Zauber und beschwören (seit 4.0.6): name, Name (en), Name (de). */
    private static final String[][] ZAUBERN = {
            {"fire_mage", "Ignatius", "Ignatius"}, {"ice_mage", "Isolde", "Isolde"}, {"lightning_mage", "Fulgor", "Fulgor"},
            {"nature_mage", "Sylvana", "Sylvana"}, {"earth_mage", "Gorvan", "Gorvan"}, {"water_mage", "Marena", "Marena"},
            // seit 4.0.9: wer bis dahin mit der Stimme des Illager-Magiers zauberte
            {"necromancer", "Malachor", "Malachor"}, {"dungeon_master", "Manuel", "Manuel"}, {"bone_caller", "Bone Caller", "Knochenrufer"},
            {"sand_pharaoh", "Sand Pharaoh", "Sandpharao"}, {"shadow_archivist", "Shadow Archivist", "Schattenarchivar"},
    };

    /** Die Drachen brüllen (seit 4.0.5): name, Name (en), Name (de). */
    private static final String[][] BRUELLEN = {
            {"fire_dragon", "Fire Dragon", "Feuerdrache"}, {"ice_dragon", "Ice Dragon", "Eisdrache"},
            {"lightning_dragon", "Lightning Dragon", "Blitzdrache"}, {"nature_dragon", "Nature Dragon", "Naturdrache"},
            {"earth_dragon", "Earth Dragon", "Erddrache"}, {"water_dragon", "Water Dragon", "Wasserdrache"}, {"shadow_dragon", "Nyxar", "Nyxar"},
    };

    /** Wer außerdem zustimmt und ablehnt (seit 4.0.4): name, Name (en), Name (de). */
    private static final String[][] HAENDLER = {
            {"human_male", "Man", "Mann"},
            {"human_female", "Woman", "Frau"},
            {"umbrer", "Umbran", "Umbrer"},
            {"goblin", "Goblin", "Goblin"},
    };

    static void register(HeroLang.Text text) {
        for (String[] w : WESEN) {
            String p = "subtitles.kingdomsatwar.entity." + w[0] + ".";
            if (!w[3].isEmpty()) {
                text.add(p + "ambient", w[3], w[4]);
            }
            text.add(p + "hurt", w[1] + " hurts", w[2] + " nimmt Schaden");
            text.add(p + "death", w[1] + " dies", w[2] + " stirbt");
            if (!w[5].isEmpty()) {     // Menschen (Manuel) und was fliegt haben keinen eigenen Schritt
                text.add(p + "step", w[5], w[6]);
            }
        }
        text.add("subtitles.kingdomsatwar.entity.dungeon_master.laugh", "Manuel laughs", "Manuel lacht");
        text.add("subtitles.kingdomsatwar.entity.minotaur.roar", "Asterion bellows", "Asterion brüllt");
        text.add("subtitles.kingdomsatwar.entity.minotaur.snore", "Asterion snores", "Asterion schnarcht");
        text.add("subtitles.kingdomsatwar.entity.jackal_warden.howl", "Jackal Warden howls", "Schakalwächter heult");
        text.add("subtitles.kingdomsatwar.entity.chorus_warden.scream", "Chorus Warden screams", "Gartenhüter schreit");
        // 4.0.4
        for (String[] h : HAENDLER) {
            String p = "subtitles.kingdomsatwar.entity." + h[0] + ".";
            text.add(p + "yes", h[1] + " agrees", h[2] + " stimmt zu");
            text.add(p + "no", h[1] + " disagrees", h[2] + " lehnt ab");
        }
        text.add("subtitles.kingdomsatwar.entity.necromancer.laugh", "Malachor laughs", "Malachor lacht");
        text.add("subtitles.kingdomsatwar.entity.wailing_spirit.wail", "Wailing Spirit wails", "Klagegeist schreit");
        text.add("subtitles.kingdomsatwar.entity.village_ghost.ambient", "Ghost sighs", "Geist seufzt");
        text.add("subtitles.kingdomsatwar.entity.mirror_image.hurt", "Mirror Image cracks", "Spiegelbild bekommt einen Riss");
        text.add("subtitles.kingdomsatwar.entity.mirror_image.death", "Mirror Image shatters", "Spiegelbild zerspringt");
        // 4.0.5
        for (String[] b : BRUELLEN) {
            text.add("subtitles.kingdomsatwar.entity." + b[0] + ".roar", b[1] + " roars", b[2] + " brüllt");
        }
        // 4.0.6
        for (String[] z : ZAUBERN) {
            String p = "subtitles.kingdomsatwar.entity." + z[0] + ".";
            text.add(p + "cast", z[1] + " shouts a spell", z[2] + " ruft einen Zauber");
            text.add(p + "chant", z[1] + " chants", z[2] + " beschwört");
        }
        text.add("subtitles.kingdomsatwar.entity.soldier.warcry", "Warrior shouts a battle cry", "Krieger stößt einen Kampfschrei aus");
        // 4.0.9
        text.add("subtitles.kingdomsatwar.entity.crypt_king.chant", "Crypt King chants", "Gruftkönig beschwört");
    }
}
