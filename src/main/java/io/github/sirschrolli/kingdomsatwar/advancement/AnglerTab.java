package io.github.sirschrolli.kingdomsatwar.advancement;

import static io.github.sirschrolli.kingdomsatwar.advancement.Make.icon;
import static io.github.sirschrolli.kingdomsatwar.advancement.Make.items;
import static io.github.sirschrolli.kingdomsatwar.advancement.Make.once;
import static io.github.sirschrolli.kingdomsatwar.advancement.Make.owns;
import static io.github.sirschrolli.kingdomsatwar.advancement.Make.reach;
import static io.github.sirschrolli.kingdomsatwar.advancement.Make.trophy;

import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Goal;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Group;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Tab;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Words;
import io.github.sirschrolli.kingdomsatwar.fishing.FishSpecies.Chapter;
import io.github.sirschrolli.kingdomsatwar.fishing.FishSpecies.Rarity;
import io.github.sirschrolli.kingdomsatwar.fishing.Habitat;
import java.util.function.Supplier;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.network.chat.Component;

/** Der Angler: jedes Gewässer aller Welten, die Kapitel des Fischbuchs, seltene und riesige Fische, die Ruten. */
final class AnglerTab {
    private AnglerTab() {}

    static void fill(Tab tab) {
        waters(tab);
        fiery(tab);
        book(tab);
        catches(tab);
        tackle(tab);
    }

    /** Ein Fisch aus diesem Gewässer. */
    private static void water(Group group, Habitat habitat, String icon, String en, String de) {
        group.add("water_" + habitat.name().toLowerCase(java.util.Locale.ROOT), icon(icon), AdvancementType.TASK, Words.of(en, de),
                Words.pattern("fish.water", (Supplier<Component>) () -> Component.translatable(habitat.key())), new Goal.Reach(Meters.fish(habitat), 1));
    }

    private static void waters(Tab tab) {
        Group sweet = tab.group("sweet_water", icon("salmon"), "Sweet Water", "Süßwasser", "Catch a fish in every kind of river, lake and pond",
                "Fang in jeder Art von Fluss, See und Teich einen Fisch");
        water(sweet, Habitat.FRESH, "salmon", "Village Pond", "Dorfteich");
        water(sweet, Habitat.FRESH_COLD, "snowball", "Ice Fishing", "Eisangeln");
        water(sweet, Habitat.FRESH_WARM, "bamboo", "Mind Your Fingers", "Finger weg vom Wasser");
        water(sweet, Habitat.MOUNTAIN, "stone", "Mountain Stream", "Am Gebirgsbach");
        water(sweet, Habitat.SWAMP, "lily_pad", "Muddy Waters", "Im Trüben fischen");
        water(sweet, Habitat.DRY, "cactus", "Desert Oasis", "Wüstenoase");
        water(sweet, Habitat.BLOSSOM, "cherry_sapling", "Petals on the Water", "Blütenblätter auf dem Wasser");
        water(sweet, Habitat.DARK, "dark_oak_sapling", "Where the Sun Never Shines", "Wo die Sonne nicht hinscheint");
        water(sweet, Habitat.MUSHROOM, "red_mushroom", "Mushroom Soup", "Pilzsuppe");
        water(sweet, Habitat.CAVE, "pointed_dripstone", "Blind Catch", "Blinder Fang");
        water(sweet, Habitat.SCULK, "sculk", "Quiet, It Can Hear You", "Leise, es hört dich");
        Group salt = tab.group("salt_water", icon("cod"), "Salt Water", "Salzwasser", "Catch a fish in every sea", "Fang in jedem Meer einen Fisch");
        water(salt, Habitat.SALT, "cod", "Sea Breeze", "Seeluft");
        water(salt, Habitat.SALT_WARM, "tropical_fish", "Colourful Catch", "Bunter Fang");
        water(salt, Habitat.SALT_COLD, "blue_ice", "Cold Hands", "Klamme Finger");
        water(salt, Habitat.DEEP, "glow_ink_sac", "Up from the Deep", "Aus der Tiefe geholt");
    }

    private static void fiery(Tab tab) {
        Group fire = tab.group("strange_waters", icon("lava_bucket"), "Not Really Water", "Nicht gerade Wasser",
                "Catch a fish where nobody would look for one", "Fang einen Fisch, wo niemand einen sucht");
        water(fire, Habitat.LAVA, "lava_bucket", "Already Cooked?", "Schon gar?");
        water(fire, Habitat.LAVA_CRIMSON, "crimson_fungus", "Red on Red", "Rot in Rot");
        water(fire, Habitat.LAVA_WARPED, "warped_fungus", "A Warped Tale", "Verworrenes Anglerlatein");
        water(fire, Habitat.LAVA_SOUL, "soul_sand", "Soul Fisher", "Seelenfischer");
        water(fire, Habitat.LAVA_BASALT, "basalt", "Between Black Pillars", "Zwischen schwarzen Säulen");
        water(fire, Habitat.END, "end_stone", "Fishing at the End", "Angeln am Ende");
        water(fire, Habitat.VOID, "void_shard", "Fish out of Nothing", "Ein Fisch aus dem Nichts");
        water(fire, Habitat.FAE, "fae_berries", "Fairy Tale Catch", "Märchenhafter Fang");
        water(fire, Habitat.SHADOW, "night_crystal_shard", "Night Fishing", "Nachtangeln");
        water(fire, Habitat.ABYSS, "sculk_catalyst", "The Abyss Bites Back", "Der Abgrund beißt an");
    }

    /** Das Fischbuch, Kapitel für Kapitel: eine Handvoll Arten, dann viele. */
    private static void chapter(Group group, Chapter chapter, String icon, int few, int many) {
        Supplier<Component> name = () -> Component.translatable(chapter.key());
        String id = chapter.name().toLowerCase(java.util.Locale.ROOT);
        group.add("chapter_" + id + "_" + few, icon(icon), AdvancementType.TASK, Words.pattern("fish.chapter1.title", name),
                few == 1 ? Words.pattern("fish.chapter.first", name) : Words.pattern("fish.chapter.description", few, name),
                new Goal.Reach(Meters.fish(chapter), few));
        group.add("chapter_" + id + "_" + many, icon(icon), AdvancementType.GOAL, Words.pattern("fish.chapter2.title", name),
                Words.pattern("fish.chapter.description", many, name), new Goal.Reach(Meters.fish(chapter), many));
    }

    private static void book(Tab tab) {
        Group book = tab.group("fish_book", icon("book"), "The Fish Book", "Das Fischbuch", "Fill every chapter of the fish book",
                "Fülle jedes Kapitel des Fischbuchs");
        chapter(book, Chapter.RIVERS, "salmon", 10, 50);
        chapter(book, Chapter.SEA, "cod", 10, 50);
        chapter(book, Chapter.DEEP, "glow_ink_sac", 5, 30);
        chapter(book, Chapter.CAVES, "pointed_dripstone", 5, 30);
        chapter(book, Chapter.NETHER, "magma_block", 5, 30);
        chapter(book, Chapter.END, "end_stone", 5, 30);
        chapter(book, Chapter.FAE, "fae_berries", 5, 30);
        chapter(book, Chapter.SHADOW, "night_crystal_shard", 5, 30);
        chapter(book, Chapter.ABYSS, "sculk_catalyst", 5, 30);
        chapter(book, Chapter.LEGENDS, "nether_star", 1, 5);
    }

    private static void catches(Tab tab) {
        Group fish = tab.group("catches", icon("fish_bag"), "Fisherman's Tales", "Anglerlatein", "Turn every fisherman's tale into truth",
                "Mach aus jedem Anglerlatein die Wahrheit");
        reach(fish, "species", "book", Meters.FISH_SPECIES, "Catch %s different kinds of fish", "Fang %s verschiedene Fischarten", 10, "Beginner's Luck",
                "Anfängerglück", 50, "Hobby Angler", "Hobbyangler", 150, "Fish Expert", "Fischkenner", 400, "Professor of Fish", "Professor der Fische", 1_000,
                "A Thousand Scales", "Tausend Schuppen");
        reach(fish, "total", "cod", Meters.FISH_TOTAL, "Catch %s fish", "Fang %s Fische", 25, "Something's Biting", "Es beißt was an", 100, "Full Net",
                "Volles Netz", 500, "Feeds the Village", "Ernährt das ganze Dorf", 2_500, "The Sea Is Almost Empty", "Das Meer ist fast leer");
        once(fish, "treasures_1", "chest", Meters.FISH_TREASURES, "What's This?", "Was ist das denn?", "Haul a treasure chest from the water",
                "Hol eine Schatzkiste aus dem Wasser");
        reach(fish, "treasures", "chest", Meters.FISH_TREASURES, "Haul %s treasure chests from the water", "Hol %s Schatzkisten aus dem Wasser", 25,
                "Treasure on the Hook", "Schatz am Haken", 100, "Richer Than a Pirate", "Reicher als ein Pirat");
        reach(fish, "size", "spyglass", Meters.FISH_BEST, "Catch a fish of at least %s cm", "Fang einen Fisch von mindestens %s cm", 100, "This Big!",
                "So groß war der!", 250, "Bigger Than Me", "Größer als ich", 500, "Monster from the Deep", "Ungeheuer aus der Tiefe");
        rarity(fish, Rarity.RARE, "prismarine_crystals", 1, "Rare Guest", "Seltener Gast", 40, "Collector of Rarities", "Raritätensammler");
        rarity(fish, Rarity.EPIC, "amethyst_shard", 1, "The Stuff of Myths", "Stoff für Mythen", 25, "Myth Hunter", "Mythenjäger");
        rarity(fish, Rarity.LEGENDARY, "nether_star", 3, "Nobody Will Believe This", "Das glaubt dir keiner", 10, "Legend at the Water", "Legende am Wasser");
        once(fish, "perfect_1", "heart_of_the_sea", Meter.tally("fishing/perfect"), "Flawless", "Makellos", "Land a fish without a single slip",
                "Lande einen Fisch ohne einen einzigen Patzer");
        reach(fish, "perfect", "heart_of_the_sea", Meter.tally("fishing/perfect"), "Land %s fish without a single slip", "Lande %s Fische ohne einen einzigen Patzer",
                25, "Iron Wrist", "Ruhiges Handgelenk", 100, "One with the Line", "Eins mit der Schnur");
        reach(fish, "contests", "gold_angler_trophy", Meter.tally("adventure/fishing_contest"), "Win %s fishing contests", "Gewinne %s Angelwettbewerbe", 3,
                "Local Champion", "Lokalmatador", 10, "Undefeated at the Pond", "Ungeschlagen am Teich");
    }

    /** Eine Seltenheit: ein paar Arten davon, dann viele – beide mit eigenem Namen. */
    private static void rarity(Group group, Rarity rarity, String icon, int few, String fewEn, String fewDe, int many, String manyEn, String manyDe) {
        Supplier<Component> name = () -> Component.translatable(rarity.key());
        String id = rarity.name().toLowerCase(java.util.Locale.ROOT);
        group.add("rarity_" + id + "_" + few, icon(icon), AdvancementType.TASK, Words.of(fewEn, fewDe),
                few == 1 ? Words.pattern("fish.rarity.first", name) : Words.pattern("fish.rarity.description", few, name),
                new Goal.Reach(Meters.fish(rarity), few));
        group.add("rarity_" + id + "_" + many, icon(icon), rarity == Rarity.LEGENDARY ? AdvancementType.CHALLENGE : AdvancementType.GOAL,
                Words.of(manyEn, manyDe), Words.pattern("fish.rarity.description", many, name), new Goal.Reach(Meters.fish(rarity), many));
    }

    private static void tackle(Tab tab) {
        Group rods = tab.group("tackle", icon("dragon_fishing_rod"), "Good Tackle", "Gutes Angelzeug", "Own every rod and everything an angler needs",
                "Besitze jede Angel und alles, was ein Angler braucht");
        owns(rods, "gear", "fishing_rod iron_fishing_rod gold_fishing_rod dragon_fishing_rod shadow_fishing_rod glut_fishing_rod star_fishing_rod bait_worm bait_glow "
                + "fish_bag");
        trophy(rods, "kraken_fishing_rod", "kraken");
        rods.task("bronze_trophy", icon("bronze_angler_trophy"), new Goal.Holds(items("bronze_angler_trophy")), "On the Podium", "Auf dem Treppchen",
                "Win the bronze trophy of a fishing contest", "Gewinne die bronzene Trophäe eines Angelwettbewerbs");
        rods.task("silver_trophy", icon("silver_angler_trophy"), new Goal.Holds(items("silver_angler_trophy")), "Almost Won", "Fast gewonnen",
                "Win the silver trophy of a fishing contest", "Gewinne die silberne Trophäe eines Angelwettbewerbs");
        rods.goal("gold_trophy", icon("gold_angler_trophy"), new Goal.Holds(items("gold_angler_trophy")), "The One That Didn't Get Away",
                "Der ist nicht entwischt", "Win the golden trophy of a fishing contest", "Gewinne die goldene Trophäe eines Angelwettbewerbs");
    }
}
