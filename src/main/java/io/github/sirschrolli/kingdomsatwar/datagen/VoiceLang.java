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
    };

    static void register(HeroLang.Text text) {
        for (String[] w : WESEN) {
            String p = "subtitles.kingdomsatwar.entity." + w[0] + ".";
            text.add(p + "ambient", w[3], w[4]);
            text.add(p + "hurt", w[1] + " hurts", w[2] + " nimmt Schaden");
            text.add(p + "death", w[1] + " dies", w[2] + " stirbt");
            if (!w[5].isEmpty()) {     // Menschen (Manuel) haben keinen eigenen Schritt: er klingt nach dem Boden
                text.add(p + "step", w[5], w[6]);
            }
        }
        text.add("subtitles.kingdomsatwar.entity.dungeon_master.laugh", "Manuel laughs", "Manuel lacht");
    }
}
