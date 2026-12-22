package io.github.sirschrolli.kingdomsatwar.advancement;

import static io.github.sirschrolli.kingdomsatwar.advancement.Make.icon;
import static io.github.sirschrolli.kingdomsatwar.advancement.Make.reach;

import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Goal;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Group;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Tab;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Words;
import io.github.sirschrolli.kingdomsatwar.hero.HeroSkill;
import io.github.sirschrolli.kingdomsatwar.magic.Spell;
import io.github.sirschrolli.kingdomsatwar.story.Chapter;
import java.util.function.Supplier;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.network.chat.Component;
import net.minecraft.stats.Stats;

/** Meilensteine: der Heldenweg, die Geschichte, Zauberei, Ruf und Aufträge – und was ein langes Leben sonst hinterlässt. */
final class MilestoneTab {
    private MilestoneTab() {}

    static void fill(Tab tab) {
        story(tab);
        hero(tab);
        branches(tab);
        magic(tab);
        renown(tab);
        life(tab);
        workshops(tab);
        curiosities(tab);
        collection(tab);
    }

    // =====================================================================================
    // Die Geschichte
    // =====================================================================================

    private static void chapter(Group group, Chapter chapter, String icon) {
        group.add("chapter_" + chapter.id(), icon(icon), chapter == Chapter.END ? AdvancementType.CHALLENGE : AdvancementType.TASK,
                Words.pattern("story.title", (Supplier<Component>) () -> Component.translatable(chapter.titleKey())), Words.pattern("story.description"),
                new Goal.Reach(Meters.chapter(chapter), 1));
    }

    private static void story(Tab tab) {
        Group story = tab.group("story", icon("chronicle"), "The Chronicle", "Die Chronik", "Reach every chapter of the story",
                "Erreiche jedes Kapitel der Geschichte");
        chapter(story, Chapter.CHRONICLE, "chronicle");
        chapter(story, Chapter.DRAGON_1, "fire_dragon_scale");
        chapter(story, Chapter.DRAGON_2, "ice_dragon_scale");
        chapter(story, Chapter.DRAGON_3, "lightning_dragon_scale");
        chapter(story, Chapter.DRAGON_4, "nature_dragon_scale");
        chapter(story, Chapter.DRAGON_5, "earth_dragon_scale");
        chapter(story, Chapter.DRAGON_6, "water_dragon_scale");
        chapter(story, Chapter.SEAL, "ender_eye");
        chapter(story, Chapter.NYXAR, "night_crystal_shard");
        chapter(story, Chapter.CROWN, "golden_helmet");
        chapter(story, Chapter.VOID, "void_shard");
        chapter(story, Chapter.ABYSS, "world_spear");
        chapter(story, Chapter.CREATOR, "creator_spark");
        chapter(story, Chapter.END, "written_book");
    }

    // =====================================================================================
    // Der Held
    // =====================================================================================

    private static void hero(Tab tab) {
        Group hero = tab.group("hero", icon("experience_bottle"), "The Making of a Hero", "Wie man ein Held wird", "Climb to the very top",
                "Steig bis ganz nach oben");
        reach(hero, "level", "experience_bottle", Meters.LEVEL, "Reach hero level %s", "Erreiche die Heldenstufe %s", 5, "Promising", "Vielversprechend", 10,
                "Adventurer", "Abenteurer", 25, "Known in Every Tavern", "In jeder Schenke bekannt", 50, "Champion", "Recke", 100, "Hero of the Kingdoms",
                "Held der Königreiche", 200, "Larger Than Life", "Überlebensgroß", 350, "Half a Legend", "Schon fast Legende", 500, "Name in the Stars",
                "Name in den Sternen");
        reach(hero, "hearts", "heart_crystal", Meters.HEARTS, "Absorb %s heart crystals", "Nimm %s Herzkristalle in dich auf", 5, "Strong Heart", "Starkes Herz",
                20, "Lionheart", "Löwenherz", 50, "Unbreakable Heart", "Unzerbrechliches Herz");
        reach(hero, "mana", "mana_crystal", Meters.MANA, "Absorb %s mana crystals", "Nimm %s Manakristalle in dich auf", 5, "Tingling Fingers",
                "Kribbeln in den Fingern", 20, "Inner Light", "Inneres Licht", 50, "Bottomless Well", "Unerschöpfliche Quelle");
    }

    /** Die Symbole sind die der Äste im Talentbaum (dort hängen sie an einem Stapel, den es bei der Datengenerierung noch nicht gibt). */
    private static void branch(Group group, HeroSkill.Branch branch, String icon, String en, String de) {
        group.add("branch_" + branch.getSerializedName(), icon(icon), AdvancementType.GOAL, Words.of(en, de),
                Words.pattern("branch.description", (Supplier<Component>) () -> Component.translatable(branch.translationKey())),
                new Goal.Reach(Meters.branch(branch), 1));
    }

    private static void branches(Tab tab) {
        Group tree = tab.group("branches", icon("oak_sapling"), "Every Branch of the Tree", "Jeder Ast des Baums", "Complete every branch of the talent tree",
                "Vollende jeden Ast des Talentbaums");
        branch(tree, HeroSkill.Branch.WARRIOR, "iron_sword", "Born to Fight", "Zum Kämpfen geboren");
        branch(tree, HeroSkill.Branch.GUARDIAN, "shield", "The Wall", "Der Fels in der Brandung");
        branch(tree, HeroSkill.Branch.RANGER, "bow", "One with the Woods", "Eins mit dem Wald");
        branch(tree, HeroSkill.Branch.RUNEKNIGHT, "chainmail_helmet", "Steel and Signs", "Stahl und Zeichen");
        branch(tree, HeroSkill.Branch.STORMCALLER, "lightning_rod", "Eye of the Storm", "Auge des Sturms");
        branch(tree, HeroSkill.Branch.MYSTIC, "mana_crystal", "Beyond the Veil", "Hinter dem Schleier");
        branch(tree, HeroSkill.Branch.STARGAZER, "spyglass", "Written in the Stars", "Es steht in den Sternen");
        branch(tree, HeroSkill.Branch.FORTUNE, "rabbit_foot", "Fortune Favours the Bold", "Das Glück ist mit den Mutigen");
        branch(tree, HeroSkill.Branch.ALCHEMIST, "brewing_stand", "The Perfect Mixture", "Die perfekte Mischung");
        branch(tree, HeroSkill.Branch.ENCHANTER, "enchanting_table", "A Way with Words", "Magie des Wortes");
        branch(tree, HeroSkill.Branch.SMITH, "anvil", "Forged in Fire", "Im Feuer geschmiedet");
        branch(tree, HeroSkill.Branch.MINER, "iron_pickaxe", "Heart of the Mountain", "Herz des Berges");
        branch(tree, HeroSkill.Branch.WOODCUTTER, "iron_axe", "Rings of a Tree", "Jahresringe");
        branch(tree, HeroSkill.Branch.COOK, "smoker", "Salt of the Earth", "Das Salz in der Suppe");
        branch(tree, HeroSkill.Branch.HERDSMAN, "lead", "Shepherd's Crook", "Hüter der Herde");
        branch(tree, HeroSkill.Branch.FARMER, "iron_hoe", "Golden Harvest", "Goldene Ernte");
        branch(tree, HeroSkill.Branch.DRUID, "oak_sapling", "Whisper of the Leaves", "Flüstern der Blätter");
        branch(tree, HeroSkill.Branch.ANGLER, "fishing_rod", "Patience Is Everything", "Geduld ist alles");
        branch(tree, HeroSkill.Branch.TAMER, "bone", "Speaks with Beasts", "Spricht mit den Tieren");
        branch(tree, HeroSkill.Branch.HUNTER, "crossbow", "Never Loses a Trail", "Verliert keine Fährte");
    }

    // =====================================================================================
    // Zauberei
    // =====================================================================================

    private static void spell(Group group, Spell spell, String icon) {
        Supplier<Component> name = () -> Component.translatable("spell.kingdomsatwar." + spell.id());
        group.add("spell_" + spell.id(), icon(icon), AdvancementType.TASK, Words.pattern("spell.title", name), Words.pattern("spell.description"),
                new Goal.Reach(Meters.spell(spell), 1));
    }

    private static void magic(Tab tab) {
        Group magic = tab.group("sorcery", icon("aetherit_staff"), "Student of the Arcane", "Schüler der Magie", "Learn every spell and master the staff",
                "Lerne jeden Zauber und meistere den Stab");
        spell(magic, Spell.FIRE, "fire_spell_tablet");
        spell(magic, Spell.ICE, "ice_spell_tablet");
        spell(magic, Spell.LIGHTNING, "lightning_spell_tablet");
        spell(magic, Spell.NATURE, "nature_spell_tablet");
        spell(magic, Spell.EARTH, "earth_spell_tablet");
        spell(magic, Spell.WATER, "water_spell_tablet");
        staff(magic, 2, "adept", "amethyst_shard", AdvancementType.TASK);
        staff(magic, 3, "mage", "lapis_lazuli", AdvancementType.TASK);
        staff(magic, 4, "magister", "ender_pearl", AdvancementType.GOAL);
        staff(magic, 5, "archmage", "nether_star", AdvancementType.GOAL);
        staff(magic, 6, "aetherlord", "dragon_breath", AdvancementType.CHALLENGE);
    }

    private static void staff(Group group, int rank, String id, String icon, AdvancementType type) {
        Supplier<Component> name = () -> Component.translatable("staff.kingdomsatwar.rank." + id);
        group.add("staff_" + id, icon(icon), type, Words.pattern("staff.title", name), Words.pattern("staff.description", name),
                new Goal.Reach(Meters.STAFF, rank));
    }

    // =====================================================================================
    // Ruf und Aufträge
    // =====================================================================================

    private static void renown(Tab tab) {
        Group fame = tab.group("renown", icon("writable_book"), "A Good Name", "Ein guter Name", "Make a name for yourself in the kingdoms",
                "Mach dir in den Königreichen einen Namen");
        reach(fame, "quests", "paper", Meters.QUESTS, "Complete %s quests", "Erfülle %s Aufträge", 5, "Always There to Help", "Immer hilfsbereit", 25,
                "Problem Solver", "Löst jedes Problem", 75, "Pillar of the Guild", "Stütze der Gilde", 200, "Is There Anything Left to Do?",
                "Gibt es noch etwas zu tun?");
        reach(fame, "reputation", "emerald", Meters.REPUTATION, "Earn %s points of reputation", "Verdiene dir %s Punkte Ansehen", 50, "Known", "Bekannt", 150,
                "Respected", "Geachtet", 350, "Honoured", "Geehrt", 650, "Celebrated", "Gefeiert", 1_000, "Legendary", "Legendär");
        reach(fame, "dungeons", "iron_door", Meter.tally("adventure/dungeon_boss"), "Clear %s dungeons", "Bezwinge %s Dungeons", 3, "Dungeon Crawler",
                "Dungeonläufer", 10, "Dungeon Conqueror", "Dungeonbezwinger", 30, "Afraid of Nothing Below", "Fürchtet nichts dort unten");
        reach(fame, "riddles", "map", Meter.tally("adventure/riddle_treasure"), "Solve %s riddle hunts", "Löse %s Rätseljagden", 3, "Sharp Mind",
                "Scharfer Verstand", 10, "Riddle Master", "Rätselmeister");
        reach(fame, "campfire", "campfire", Meter.tally("adventure/campfire_tale"), "Listen to %s campfire tales", "Hör dir %s Geschichten am Lagerfeuer an", 5,
                "Tell Me Another One", "Noch eine Geschichte!", 20, "Knows Them All by Heart", "Kennt sie alle auswendig");
        reach(fame, "curses", "soul_lantern", Meter.tally("adventure/curse_lifted"), "Have %s curses lifted", "Lass %s Flüche von dir nehmen", 3, "Back in the Light",
                "Zurück im Licht", 10, "Magnet for Curses", "Magnet für Flüche");
    }

    // =====================================================================================
    // Ein langes Leben
    // =====================================================================================

    private static void life(Tab tab) {
        Group life = tab.group("life", icon("clock"), "A Long Life", "Ein langes Leben", "Leave traces that last", "Hinterlass Spuren, die bleiben");
        reach(life, "hours", "clock", Meters.HOURS, "Spend %s hours in this world", "Verbring %s Stunden in dieser Welt", 1, "Just One More Minute",
                "Nur noch fünf Minuten", 10, "At Home Here", "Hier zu Hause", 50, "Local", "Alteingesessen", 100, "A Hundred Hours", "Hundert Stunden", 250,
                "Part of the Landscape", "Gehört zur Landschaft");
        reach(life, "alive", "golden_apple", Meters.DAYS_ALIVE, "Survive %s days in a row", "Überlebe %s Tage am Stück", 10, "Careful", "Umsichtig", 50, "Survivor",
                "Überlebenskünstler", 100, "Death Can Wait", "Der Tod kann warten");
        reach(life, "nights", "red_bed", Meters.NIGHTS, "Sleep in a bed %s times", "Schlaf %s Mal in einem Bett", 1, "Sweet Dreams, Hero", "Träum süß, Held", 25,
                "Eight Hours, Please", "Acht Stunden, bitte", 100, "Hibernation", "Winterschlaf");
        reach(life, "deaths", "bone", Meters.DEATHS, "Die %s times", "Stirb %s Mal", 1, "That Went Wrong", "Das ging schief", 10, "Once More from the Top",
                "Noch mal von vorn", 50, "Too Stubborn to Stay Down", "Zu stur zum Liegenbleiben");
        reach(life, "damage", "iron_sword", Meters.DAMAGE, "Deal %s damage in total", "Richte insgesamt %s Schaden an", 1_000, "Warmed Up", "Aufgewärmt", 25_000,
                "Force of Nature", "Naturgewalt", 250_000, "Walking Catastrophe", "Wandelnde Katastrophe");
        reach(life, "hurt", "red_dye", Meters.HURT, "Take %s damage in total", "Steck insgesamt %s Schaden ein", 1_000, "Tough as Leather", "Zäh wie Leder", 10_000,
                "Made of Iron", "Aus Eisen gemacht");
        reach(life, "blocked", "shield", Meters.BLOCKED, "Block %s damage with a shield", "Fang mit dem Schild %s Schaden ab", 100, "Behind the Shield",
                "Hinter dem Schild", 2_500, "Human Wall", "Lebende Mauer");
        reach(life, "chests", "chest", Meter.stat(Stats.OPEN_CHEST), "Open %s chests", "Öffne %s Truhen", 100, "What's Inside?", "Was ist wohl drin?", 1_000,
                "Where Did I Put It?", "Wo hab ich das nur hin?");
        reach(life, "bred", "wheat", Meter.stat(Stats.ANIMALS_BRED), "Raise %s young animals", "Zieh %s Jungtiere auf", 10, "Full Barn", "Voller Stall", 100,
                "Breeder", "Züchter", 500, "Noah's Little Helper", "Die Arche ist voll");
    }

    // =====================================================================================
    // Werkstätten und Kleinigkeiten
    // =====================================================================================

    private static void first(Group group, String name, String icon, net.minecraft.resources.Identifier stat, String en, String de, String enDesc, String deDesc) {
        group.task(name, icon(icon), new Goal.Reach(Meter.stat(stat), 1), en, de, enDesc, deDesc);
    }

    private static void workshops(Tab tab) {
        Group work = tab.group("workshops", icon("crafting_table"), "Every Bench in the House", "Jede Werkbank im Haus", "Use every kind of workstation",
                "Benutze jede Art von Werkstatt");
        first(work, "use_loom", "loom", Stats.INTERACT_WITH_LOOM, "Warp and Weft", "Kette und Schuss", "Use a loom", "Benutze einen Webstuhl");
        first(work, "use_stonecutter", "stonecutter", Stats.INTERACT_WITH_STONECUTTER, "Clean Cut", "Sauberer Schnitt", "Use a stonecutter",
                "Benutze eine Steinsäge");
        first(work, "use_grindstone", "grindstone", Stats.INTERACT_WITH_GRINDSTONE, "Sparks Fly", "Da fliegen Funken", "Use a grindstone",
                "Benutze einen Schleifstein");
        first(work, "use_cartography_table", "cartography_table", Stats.INTERACT_WITH_CARTOGRAPHY_TABLE, "Draw Me a World", "Zeichne mir eine Welt",
                "Use a cartography table", "Benutze einen Kartentisch");
        first(work, "use_anvil", "anvil", Stats.INTERACT_WITH_ANVIL, "Clang!", "Klong!", "Use an anvil", "Benutze einen Amboss");
        first(work, "use_blast_furnace", "blast_furnace", Stats.INTERACT_WITH_BLAST_FURNACE, "Twice as Hot", "Doppelt so heiß", "Use a blast furnace",
                "Benutze einen Schmelzofen");
        first(work, "use_smithing_table", "smithing_table", Stats.INTERACT_WITH_SMITHING_TABLE, "A Better Edge", "Der letzte Schliff", "Use a smithing table",
                "Benutze einen Schmiedetisch");
        first(work, "use_brewing_stand", "brewing_stand", Stats.INTERACT_WITH_BREWINGSTAND, "Bubble, Bubble", "Es brodelt und blubbert", "Use a brewing stand",
                "Benutze einen Braustand");
        first(work, "use_beacon", "beacon", Stats.INTERACT_WITH_BEACON, "Light over the Land", "Licht über dem Land", "Use a beacon",
                "Benutze ein Leuchtfeuer");
        first(work, "use_lectern", "lectern", Stats.INTERACT_WITH_LECTERN, "Story Time", "Vorlesestunde", "Use a lectern", "Benutze ein Lesepult");
        first(work, "use_shulker_box", "shulker_box", Stats.OPEN_SHULKER_BOX, "Bigger on the Inside", "Innen größer als außen", "Open a shulker box",
                "Öffne eine Shulkerkiste");
        first(work, "use_ender_chest", "ender_chest", Stats.OPEN_ENDERCHEST, "One Chest, Many Places", "Eine Truhe, viele Orte", "Open an ender chest",
                "Öffne eine Endertruhe");
    }

    private static void curiosities(Tab tab) {
        Group fun = tab.group("curiosities", icon("jukebox"), "Little Pleasures", "Kleine Freuden", "Enjoy the little things in life",
                "Genieß die kleinen Dinge des Lebens");
        first(fun, "record", "music_disc_cat", Stats.PLAY_RECORD, "Turn It Up", "Musik an", "Play a music disc", "Spiel eine Schallplatte ab");
        first(fun, "noteblock", "note_block", Stats.TUNE_NOTEBLOCK, "Perfect Pitch", "Das absolute Gehör", "Tune a note block", "Stimm einen Notenblock");
        first(fun, "bell", "bell", Stats.BELL_RING, "Ding Dong", "Bim, bam", "Ring a bell", "Läute eine Glocke");
        first(fun, "flower", "flower_pot", Stats.POT_FLOWER, "Spring on the Windowsill", "Frühling auf der Fensterbank", "Put a plant into a flower pot",
                "Setz eine Pflanze in einen Blumentopf");
        first(fun, "target", "target", Stats.TARGET_HIT, "On Target", "Volltreffer", "Hit a target block", "Triff einen Zielblock");
        first(fun, "banner", "white_banner", Stats.CLEAN_BANNER, "Fresh Colours", "Frisch gewaschen", "Wash a banner in a cauldron",
                "Wasch ein Banner in einem Kessel");
        first(fun, "trapped_chest", "trapped_chest", Stats.TRIGGER_TRAPPED_CHEST, "It's a Trap", "Reingefallen", "Open a trapped chest", "Öffne eine Redstonetruhe");
        first(fun, "straw_bed", "hay_block", Stats.SLEEP_IN_STRAW_BED, "Bed of Straw", "Auf Stroh gebettet", "Sleep in a straw bed",
                "Schlaf in einem Strohbett");
        reach(fun, "bells", "bell", Meter.stat(Stats.BELL_RING), "Ring bells %s times", "Läute %s Mal eine Glocke", 100, "The Neighbours Love You",
                "Die Nachbarn lieben dich");
        reach(fun, "tarot", "book", Meter.tally("adventure/tarot"), "Have your fortune told %s times", "Lass dir %s Mal die Karten legen", 7, "What Will Tomorrow Bring?",
                "Was bringt der Morgen?");
        reach(fun, "inn", "red_bed", Meter.tally("adventure/inn_rest"), "Spend %s nights in an inn", "Übernachte %s Mal in einer Herberge", 5, "Regular Guest",
                "Stammgast");
        reach(fun, "traps", "tripwire_hook", Meter.tally("adventure/trapper"), "Take %s catches from your traps", "Nimm %s Mal Beute aus deinen Fallen", 10,
                "Patient Hunter", "Geduldiger Jäger");
        reach(fun, "truffles", "truffle", Meter.tally("adventure/truffle_find"), "Let your truffle pig find %s truffles",
                "Lass dein Trüffelschwein %s Trüffel finden", 10, "A Nose for Riches", "Ein Riecher für Reichtum");
    }

    // =====================================================================================
    // Fortschritte über Fortschritte
    // =====================================================================================

    private static void collection(Tab tab) {
        Group all = tab.group("collection", icon("nether_star"), "Never Enough", "Nie genug", "Collect more advancements than anyone else",
                "Sammle mehr Fortschritte als jeder andere");
        reach(all, "advancements", "nether_star", Meters.ADVANCEMENTS, "Earn %s advancements of the kingdoms", "Verdiene %s Fortschritte der Königreiche", 25,
                "Getting Started", "Es geht los", 100, "Collector", "Sammler", 250, "Ambitious", "Ehrgeizig", 500, "Halfway to Madness", "Halb verrückt", 750,
                "Unstoppable", "Nicht aufzuhalten", 1_000, "The Thousand", "Die Tausend", 1_250, "Almost Everything", "Fast alles");
        reach(all, "branches_done", "oak_sapling", Meters.BRANCHES, "Complete %s branches of the talent tree", "Vollende %s Äste des Talentbaums", 3, "Many Talents",
                "Viele Talente", 10, "Good at Everything", "Kann einfach alles");
    }
}
