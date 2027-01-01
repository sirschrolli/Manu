package io.github.sirschrolli.kingdomsatwar.advancement;

import static io.github.sirschrolli.kingdomsatwar.advancement.Make.icon;
import static io.github.sirschrolli.kingdomsatwar.advancement.Make.reach;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Goal;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Group;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Tab;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Words;
import io.github.sirschrolli.kingdomsatwar.command.KawPlaces;
import java.util.function.Supplier;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.stats.Stats;

/** Entdecker: die Bauwerke und Landschaften aller Welten, die weiten Wege, die Höhen und Tiefen. */
final class ExplorerTab {
    private static final Goal GRANTED = new Goal.Granted();

    private ExplorerTab() {}

    static void fill(Tab tab) {
        places(tab);
        lands(tab);
        arenas(tab);
        journeys(tab);
    }

    // =====================================================================================
    // Bauwerke
    // =====================================================================================

    private static void place(Group group, String site, String icon, Where where) {
        KawPlaces.Site place = KawPlaces.site(site);
        if (place == null || place.structure() == null) {
            throw new IllegalArgumentException("Kein Bauwerk: " + site);
        }
        group.add("place_" + site, icon(icon), AdvancementType.TASK, Words.pattern("place.title", (Supplier<Component>) place::name),
                Words.pattern("place.description", (Supplier<Component>) where::text), new Goal.Place(place.structure()));
    }

    /** Eine Lichtung des Feenreichs: kein Bauwerk, ihre Lage folgt aus dem Startwert der Welt ({@code Feats#travel} schaut nach). */
    private static void glade(Group group, String site, String icon, Where where) {
        group.add("place_" + site, icon(icon), AdvancementType.TASK, Words.pattern("place.title", (Supplier<Component>) Make.site(site)::name),
                Words.pattern("place.description", (Supplier<Component>) where::text), GRANTED);
    }

    private static void places(Tab tab) {
        Group roads = tab.group("roadside", icon("oak_door"), "By the Wayside", "Am Wegesrand", "Find every small place of the Overworld",
                "Finde jeden kleinen Ort der Oberwelt");
        place(roads, "sennhuette", "cheese", Where.HILLS);
        place(roads, "imkerei", "beehive", Where.FLOWERS);
        place(roads, "koehlerei", "charcoal", Where.FOREST);
        place(roads, "karawanserei", "red_carpet", Where.DESERT);
        place(roads, "raeuberlager", "campfire", Where.OVERWORLD);
        place(roads, "wachturm", "white_banner", Where.BORDERS);
        place(roads, "schmugglerhoehle", "barrel", Where.COAST);
        place(roads, "huenengrab", "mossy_cobblestone", Where.WOODS);
        place(roads, "duenenruine", "chiseled_sandstone", Where.DESERT);
        place(roads, "frostgrotte", "blue_ice", Where.SNOW);
        place(roads, "wasserstollen", "water_bucket", Where.UNDERGROUND);
        place(roads, "trollhoehle", "troll_club", Where.UNDERGROUND);
        place(roads, "glutpforte", "crying_obsidian", Where.OVERWORLD);

        Group villages = tab.group("villages", icon("bell"), "Village Life", "Von Dorf zu Dorf", "Visit a village of every kind", "Besuche ein Dorf jeder Bauart");
        place(villages, "fachwerkdorf", "oak_log", Where.MEADOW);
        place(villages, "nordisches_dorf", "spruce_log", Where.NORTH);
        place(villages, "lehmdorf", "terracotta", Where.DESERT);
        place(villages, "pfahldorf", "mangrove_log", Where.SWAMP);
        place(villages, "umbrerdorf", "night_crystal_shard", Where.SHADOW);

        Group secrets = tab.group("secrets", icon("chronicle"), "Places of Legend", "Sagenhafte Orte", "Find the places the chronicle speaks of",
                "Finde die Orte, von denen die Chronik erzählt");
        place(secrets, "siegelkreis", "lodestone", Where.OVERWORLD);
        place(secrets, "vulkankrater", "fire_dragon_scale", Where.COMPASS);
        place(secrets, "gletscherkessel", "ice_dragon_scale", Where.COMPASS);
        place(secrets, "sturmgipfel", "lightning_dragon_scale", Where.COMPASS);
        place(secrets, "uralter_hain", "nature_dragon_scale", Where.COMPASS);
        place(secrets, "felsschlucht", "earth_dragon_scale", Where.COMPASS);
        place(secrets, "versunkene_grotte", "water_dragon_scale", Where.COMPASS);
        place(secrets, "spiegel", "mirror_shard", Where.WOODS);
        place(secrets, "fehlerzone", "glitch_shard", Where.OVERWORLD);
        place(secrets, "stille_kathedrale", "tuning_fork", Where.DEEP_DARK);

        Group towers = tab.group("towers", icon("aetherit_staff"), "Six Towers", "Sechs Türme", "Find the towers of all six archmages",
                "Finde die Türme aller sechs Erzmagier");
        place(towers, "magierturm_feuer", "fire_spell_tablet", Where.HOT);
        place(towers, "magierturm_eis", "ice_spell_tablet", Where.SNOW);
        place(towers, "magierturm_blitz", "lightning_spell_tablet", Where.WINDY);
        place(towers, "magierturm_natur", "nature_spell_tablet", Where.FOREST);
        place(towers, "magierturm_erde", "earth_spell_tablet", Where.STEPPES);
        place(towers, "magierturm_wasser", "water_spell_tablet", Where.WETLANDS);

        Group sea = tab.group("seabed", icon("prismarine"), "What the Sea Keeps", "Was das Meer behält", "Find every place beneath and upon the seas",
                "Finde jeden Ort in und auf den Meeren");
        place(sea, "gezeitenschrein", "sea_lantern", Where.COAST);
        place(sea, "seedrachengebeine", "bone_block", Where.SEA);
        place(sea, "muschelfeld", "pearl", Where.SEA);
        place(sea, "korallenpalast", "brain_coral_block", Where.DEEP_SEA);
        place(sea, "atoll", "tide_horn", Where.SEA);
        place(sea, "krakenschlund", "kraken_fishing_rod", Where.URMEER);
        place(sea, "hexengrotte", "sea_witch_staff", Where.URMEER);
        place(sea, "fischerinsel", "fishing_rod", Where.URMEER);
        place(sea, "taucherglocke", "aquamarine_helmet", Where.URMEER);
        place(sea, "forscherkuppel", "tinted_glass", Where.URMEER);
        place(sea, "gezeitensaeulen", "prismarine_bricks", Where.URMEER);
        place(sea, "treibgutfloss", "oak_boat", Where.URMEER);

        Group nether = tab.group("nether_places", icon("nether_bricks"), "Down Below", "Drunten in der Glut", "Find every place of the Nether",
                "Finde jeden Ort des Nethers");
        place(nether, "aschenesse", "blackstone", Where.NETHER);
        place(nether, "hortfeste", "gold_block", Where.NETHER);
        place(nether, "riesengebeine", "bone_block", Where.NETHER);
        place(nether, "verlorene_pforte", "obsidian", Where.NETHER);
        place(nether, "flammenheiligtum", "fire_opal", Where.NETHER);
        place(nether, "glutkerker", "iron_bars", Where.NETHER);
        place(nether, "schreiterhof", "warped_fungus", Where.NETHER);
        place(nether, "warzenbrauerei", "nether_wart", Where.NETHER);
        place(nether, "seelenkapelle", "soul_lantern", Where.NETHER);
        place(nether, "goldmine", "raw_gold", Where.NETHER);
        place(nether, "zerbrochene_bruecke", "nether_brick_fence", Where.NETHER);

        Group end = tab.group("end_places", icon("end_stone_bricks"), "At the End of the World", "Am Rand der Welt", "Find every place of the End",
                "Finde jeden Ort des Ends");
        place(end, "sternwarte", "spyglass", Where.END);
        place(end, "phasenheiligtum", "phasit", Where.END);
        place(end, "luftschiffwrack", "elytra", Where.END);
        place(end, "chorusgarten", "chorus_flower", Where.END);
        place(end, "purpurwarte", "purpur_pillar", Where.END);
        place(end, "leerenangler", "star_fishing_rod", Where.END);
        place(end, "endsteinbruch", "end_stone", Where.END);
        place(end, "drachengrab", "dragon_head", Where.END);

        Group shadow = tab.group("shadow_places", icon("soul_torch"), "Lanterns in the Dark", "Laternen im Dunkel", "Find every place of the Shadow World",
                "Finde jeden Ort der Schattenwelt");
        place(shadow, "zitadelle", "shadow_heart", Where.SHADOW);
        place(shadow, "kristallmine", "night_crystal_shard", Where.SHADOW);
        place(shadow, "ruine_der_alten_welt", "mossy_stone_bricks", Where.SHADOW);
        place(shadow, "inselkloster", "candle", Where.SHADOW);
        place(shadow, "nachtkarawane", "wagon", Where.SHADOW);
        place(shadow, "mondbrunnen", "moonsilver_ingot", Where.SHADOW);
        place(shadow, "kraeuterhuette", "soul_berries", Where.SHADOW);
        place(shadow, "schattenbibliothek", "bookshelf", Where.SHADOW);
        place(shadow, "schwebende_einsiedelei", "shadow_plums", Where.SHADOW);
        place(shadow, "seelenpferch", "shepherd_crook", Where.SHADOW);

        Group fae = tab.group("fae_places", icon("fae_dust"), "Once upon a Time", "Es war einmal", "Find every place of the Fae Realm",
                "Finde jeden Ort des Feenreichs");
        place(fae, "dornenschloss", "rose_bracelet", Where.FAE);
        place(fae, "pilzteestube", "fae_tea", Where.FAE);
        place(fae, "seepavillon", "lily_pad", Where.FAE);
        place(fae, "lebkuchenhaus", "gingerbread", Where.FAE);
        place(fae, "kuerbiskutsche", "carved_pumpkin", Where.FAE);
        glade(fae, "mondhain", "fae_berries", Where.FAE);
        glade(fae, "mondsteinbruch", "moonstone", Where.FAE);
        glade(fae, "zauberbuehne", "mystic_top_hat", Where.FAE);

        Group nowhere = tab.group("nowhere", icon("star_shard"), "In the Middle of Nowhere", "Mitten im Nichts",
                "Find every place of the Void and the Abyss", "Finde jeden Ort der Leere und des Abgrunds");
        place(nowhere, "thron", "shattered_crown", Where.VOID);
        place(nowhere, "sternennetz", "cobweb", Where.VOID);
        place(nowhere, "leuchtfeuer", "beacon_ring", Where.VOID);
        place(nowhere, "weltenarchiv", "enchanted_book", Where.VOID);
        place(nowhere, "sternenfloss", "spruce_boat", Where.VOID);
        place(nowhere, "himmelstreppe", "quartz_stairs", Where.VOID);
        place(nowhere, "sternbrunnen", "star_shard", Where.VOID);
        place(nowhere, "gestrandetes_lager", "campfire", Where.VOID);
        place(nowhere, "schlund_der_welten", "world_spear", Where.ABYSS);
        place(nowhere, "uhrturm", "clock", Where.ABYSS);
        place(nowhere, "verkehrtes_haus", "oak_trapdoor", Where.ABYSS);
        place(nowhere, "pilgerrast", "pilgrim_ration", Where.ABYSS);
        place(nowhere, "glockenstuhl", "bell", Where.ABYSS);
        place(nowhere, "zerrissene_bruecke", "iron_chain", Where.ABYSS);
        place(nowhere, "schwebegarten", "flowering_azalea", Where.ABYSS);
    }

    // =====================================================================================
    // Landschaften
    // =====================================================================================

    private static void land(Group group, String biome, String icon, Words description) {
        Identifier id = biome.startsWith("*") ? KingdomsAtWar.id(biome.substring(1)) : Identifier.withDefaultNamespace(biome);
        group.add("land_" + id.getPath(), icon(icon), AdvancementType.TASK,
                Words.pattern("land.title", (Supplier<Component>) () -> Component.translatable(id.toLanguageKey("biome"))), description,
                new Goal.Land(ResourceKey.create(Registries.BIOME, id)));
    }

    /** {@code rows}: Landschaft, Symbol, Landschaft, Symbol … (mit Stern: eine der Mod). */
    private static void lands(Group group, Words description, String... rows) {
        for (int i = 0; i < rows.length; i += 2) {
            land(group, rows[i], rows[i + 1], description);
        }
    }

    private static void lands(Group group, String... rows) {
        lands(group, Words.pattern("land.description"), rows);
    }

    private static void lands(Group group, Where where, String... rows) {
        lands(group, Words.pattern("land.lies", (Supplier<Component>) where::text), rows);
    }

    private static void lands(Tab tab) {
        lands(tab.group("green_lands", icon("grass_block"), "Green Country", "Grünes Land", "Walk through every meadow and forest of the Overworld",
                "Durchwandere jede Wiese und jeden Wald der Oberwelt"),
                "plains", "short_grass", "sunflower_plains", "sunflower", "meadow", "cornflower", "cherry_grove", "cherry_sapling", "flower_forest",
                "allium", "forest", "oak_sapling", "birch_forest", "birch_sapling", "old_growth_birch_forest", "birch_log", "dappled_forest",
                "oak_leaves", "dark_forest", "dark_oak_sapling", "pale_garden", "pale_oak_sapling", "jungle", "jungle_sapling", "sparse_jungle", "melon",
                "bamboo_jungle", "bamboo", "savanna", "acacia_sapling", "swamp", "lily_pad", "mangrove_swamp", "mangrove_propagule", "mushroom_fields",
                "mycelium");
        lands(tab.group("rough_lands", icon("snow_block"), "Rough Country", "Raues Land", "Brave every mountain, desert and icy waste of the Overworld",
                "Trotze jedem Berg, jeder Wüste und jeder Eisöde der Oberwelt"),
                "taiga", "spruce_sapling", "old_growth_pine_taiga", "podzol", "old_growth_spruce_taiga", "spruce_log", "snowy_taiga", "sweet_berries",
                "snowy_plains", "snowball", "ice_spikes", "packed_ice", "grove", "powder_snow_bucket", "snowy_slopes", "snow_block", "jagged_peaks",
                "ice", "stony_peaks", "calcite", "windswept_hills", "stone", "windswept_gravelly_hills", "gravel", "windswept_forest", "coarse_dirt",
                "desert", "cactus", "badlands", "red_sand", "eroded_badlands", "orange_terracotta", "wooded_badlands", "dead_bush");
        lands(tab.group("waters", icon("water_bucket"), "All the Waters", "Alle Wasser", "Visit every coast and every sea of the Overworld",
                "Bereise jede Küste und jedes Meer der Oberwelt"),
                "river", "sugar_cane", "frozen_river", "ice", "beach", "sand", "snowy_beach", "snowball", "ocean", "kelp", "deep_ocean", "prismarine",
                "warm_ocean", "brain_coral", "lukewarm_ocean", "seagrass", "deep_lukewarm_ocean", "sea_pickle", "cold_ocean", "cod", "deep_cold_ocean",
                "salmon", "frozen_ocean", "blue_ice", "deep_frozen_ocean", "packed_ice");
        Group own = tab.group("own_lands", icon("filled_map"), "Lands of the Kingdoms", "Länder der Königreiche", "See the lands that exist nowhere else",
                "Sieh die Länder, die es nirgends sonst gibt");
        lands(own, "*royal_meadows", "crown_lily", "*primeval_forest", "moss_block", "*mist_moor", "fern", "*rock_gorges", "cobblestone", "*storm_coast",
                "lightning_rod", "*coral_coast", "fire_coral", "*frost_peaks", "ice_chunk", "*ash_fields", "volcanic_ash");
        // diese sechs gibt es nur rings um die Nester der Drachen
        lands(own, Where.COMPASS, "*ashlands", "magma_block", "*frostbasin", "blue_ice", "*storm_cliffs", "lightning_dragon_scale", "*ancient_grove", "oak_log",
                "*rugged_wilds", "pointed_dripstone", "*abyssal_grotto", "sea_lantern");
        Group under = tab.group("under_lands", icon("pointed_dripstone"), "Under the Earth", "Unter der Erde", "Climb down into every world of caves",
                "Steig hinab in jede Höhlenwelt");
        lands(under, Where.UNDERGROUND, "lush_caves", "glow_berries", "dripstone_caves", "dripstone_block", "sulfur_caves", "gunpowder", "deep_dark", "sculk");
        lands(under, Words.pattern("land.dungeon"), "*dungeon_crypt", "skeleton_skull", "*dungeon_forge", "anvil", "*dungeon_ice", "ice", "*dungeon_sunken",
                "prismarine_bricks", "*dungeon_tomb", "sandstone", "*dungeon_nest", "cobweb", "*dungeon_fungal", "brown_mushroom_block", "*dungeon_clockwork",
                "clock");
        Group far = tab.group("far_lands", icon("ender_eye"), "Fire and Emptiness", "Feuer und Leere", "Cross every land of the Nether, the End, the Void and "
                + "the Abyss", "Durchquere jede Landschaft des Nethers, des Ends, der Leere und des Abgrunds");
        lands(far, Where.NETHER, "nether_wastes", "netherrack", "crimson_forest", "crimson_fungus", "warped_forest", "warped_fungus", "soul_sand_valley",
                "soul_sand", "basalt_deltas", "basalt");
        lands(far, Where.END, "the_end", "end_stone", "end_highlands", "chorus_flower", "end_midlands", "chorus_fruit", "end_barrens", "end_stone_bricks",
                "small_end_islands", "ender_pearl", "*ender_forest", "ender_eye", "*pearl_grove", "pearl", "*chorus_thicket", "popped_chorus_fruit",
                "*star_quartz_rifts", "quartz", "*ender_mushroom_woods", "purple_dye");
        lands(far, Where.VOID, "*void_expanse", "black_concrete", "*void_ruins", "chiseled_deepslate", "*void_crystal_forest", "amethyst_cluster",
                "*void_shard_cliffs", "void_shard", "*void_stardust_fields", "star_shard", "*void_world_remnants", "dirt");
        lands(far, Where.ABYSS, "*abyss_seam", "string", "*abyss_ember_falls", "lava_bucket", "*abyss_fractured_lands", "cracked_stone_bricks",
                "*abyss_shadow_chasm", "shadow_essence", "*abyss_star_wreck", "raw_sky_iron");
        Group dream = tab.group("dream_lands", icon("glow_berries"), "Dream Countries", "Traumländer", "Walk through every land of the Shadow World, the Fae "
                + "Realm and the Primordial Sea", "Durchwandere jede Landschaft der Schattenwelt, des Feenreichs und des Urmeers");
        lands(dream, Where.SHADOW, "*shadow_forest", "shadow_plums", "*pale_wastes", "bone_meal", "*crystal_chasms", "night_crystal_shard", "*soul_marsh",
                "soul_berries", "*shadow_peaks", "raw_nightsteel", "*glimmer_meadows", "glowstone_dust", "*abyssal_sea", "abyss_pearl", "*floating_isles",
                "feather", "*shadow_depths", "deepslate");
        lands(dream, Where.FAE, "*glimmerwood", "fae_berries", "*fae_meadows", "pink_petals", "*fae_mushroom_grove", "red_mushroom_block", "*moonlit_lakes",
                "moonstone", "*thornwild", "rose_bush");
        lands(dream, Where.URMEER, "*urmeer_isles", "sand", "*urmeer_reef", "tube_coral", "*urmeer_deep", "aquamarine", "*urmeer_trench", "angler_lure",
                "*urmeer_kelp_forest", "kelp", "*urmeer_glow_depths", "glow_jelly", "*urmeer_coral_garden", "horn_coral", "*urmeer_pearl_grounds", "pearl",
                "*urmeer_high_sea", "heart_of_the_sea", "*urmeer_vent_fields", "giant_tube_worms", "*urmeer_bone_fields", "bone_coral",
                "*urmeer_lantern_gardens", "glow_bell", "*urmeer_crystal_chasm", "deep_crystal_cluster");
    }

    // =====================================================================================
    // Kampfwelten
    // =====================================================================================

    private static void arena(Group group, String dimension, String icon, String enDesc, String deDesc) {
        group.add("arena_" + dimension, icon(icon), AdvancementType.TASK,
                Words.pattern("land.title", (Supplier<Component>) () -> Component.translatable("dimension.kingdomsatwar." + dimension)),
                Words.of(enDesc, deDesc), new Goal.Land(ResourceKey.create(Registries.BIOME, KingdomsAtWar.id(dimension))));
    }

    private static void arenas(Tab tab) {
        Group arenas = tab.group("arenas", icon("end_crystal"), "Where Fates Are Decided", "Wo Schicksale sich entscheiden",
                "Set foot in every battle dimension", "Betritt jede Kampfdimension");
        arena(arenas, "arcane_sphere", "aether_core", "Be pulled into the sphere of the archmages", "Lass dich in die Sphäre der Erzmagier ziehen");
        arena(arenas, "ember_forge", "forge_heart", "Face the ember smith in his forge", "Stell dich dem Glutschmied in seiner Schmiede");
        arena(arenas, "star_canopy", "star_lance", "Follow the star rider to her sky", "Folge der Sternenreiterin in ihren Himmel");
        arena(arenas, "moon_stage", "mystic_top_hat", "Step onto the stage of the fae magician", "Betritt die Bühne der Feen-Zauberkünstlerin");
        arena(arenas, "error_space", "glitch_shard", "Fall out of the world where it is broken", "Fall aus der Welt, wo sie kaputt ist");
        arena(arenas, "throne_realm", "shattered_crown", "Kneel before no king", "Knie vor keinem König");
        arena(arenas, "world_maw", "world_spear", "Be swallowed by the World Eater", "Lass dich vom Weltenfresser verschlingen");
        arena(arenas, "creation", "creator_spark", "Stand before the Creator", "Steh vor dem Schöpfer");
        land(arenas, "*mirror_realm", "mirror_shard", Words.of("Meet yourself on the other side of an old mirror", "Triff dich selbst auf der anderen Seite eines alten Spiegels"));
    }

    // =====================================================================================
    // Weite Wege
    // =====================================================================================

    private static void journeys(Tab tab) {
        Group ways = tab.group("journeys", icon("leather_boots"), "Many Miles", "Viele Meilen", "Master every kind of journey", "Meistere jede Art zu reisen");
        reach(ways, "walk", "leather_boots", Meters.WALKED, "Travel %s blocks on foot", "Leg %s Blöcke zu Fuß zurück", 10_000, "Rambler", "Spaziergänger",
                100_000, "Pilgrim", "Pilger", 500_000, "To the End of the World", "Bis ans Ende der Welt");
        reach(ways, "ride", "saddle", Meters.RIDDEN, "Ride %s blocks", "Reite %s Blöcke", 1_000, "Giddy-up!", "Hüa!", 10_000, "Rider", "Reitersmann", 100_000,
                "Born in the Saddle", "Im Sattel geboren");
        reach(ways, "fly", "elytra", Meter.blocks("aviate", Stats.AVIATE_ONE_CM), "Glide %s blocks", "Gleite %s Blöcke weit", 1_000, "Take-Off", "Abgehoben",
                25_000, "Free as a Bird", "Frei wie ein Vogel", 250_000, "Ruler of the Winds", "Herr der Winde");
        reach(ways, "swim", "turtle_helmet", Meters.SWUM, "Swim %s blocks", "Schwimm %s Blöcke", 500, "First Strokes", "Seepferdchen", 5_000, "Water Rat",
                "Wasserratte", 25_000, "Half a Fish", "Halb Fisch, halb Mensch");
        reach(ways, "boat", "oak_boat", Meter.blocks("boat", Stats.BOAT_ONE_CM), "Row %s blocks", "Rudere %s Blöcke", 1_000, "Ahoy!", "Ahoi!", 25_000, "Helmsman",
                "Steuermann", 100_000, "Circumnavigator", "Weltumsegler");
        reach(ways, "minecart", "minecart", Meter.blocks("minecart", Stats.MINECART_ONE_CM), "Travel %s blocks by minecart", "Fahr %s Blöcke mit der Lore", 500,
                "All Aboard!", "Einsteigen, bitte!", 10_000, "Stationmaster", "Bahnhofsvorsteher");
        reach(ways, "climb", "ladder", Meter.blocks("climb", Stats.CLIMB_ONE_CM), "Climb %s blocks", "Klettere %s Blöcke", 500, "Steeplejack", "Turmsteiger",
                5_000, "Spider Hands", "Spinnenfinger");
        reach(ways, "sneak", "string", Meter.blocks("sneak", Stats.CROUCH_ONE_CM), "Sneak %s blocks", "Schleich %s Blöcke", 1_000, "On Tiptoe",
                "Auf Zehenspitzen", 10_000, "Shadow Walker", "Schattengänger");
        reach(ways, "fall", "feather", Meter.blocks("fall", Stats.FALL_ONE_CM), "Fall %s blocks in total", "Fall insgesamt %s Blöcke tief", 1_000,
                "Gravity Works", "Die Schwerkraft wirkt", 10_000, "Still Alive", "Immer noch am Leben");
        reach(ways, "jump", "rabbit_foot", Meter.stat(Stats.JUMP), "Jump %s times", "Spring %s Mal", 1_000, "Hop, Skip and Jump", "Hüpfer", 25_000,
                "Spring in Your Step", "Sprungfedern unter den Füßen");
        ways.goal("height", icon("white_wool"), GRANTED, "Head in the Clouds", "Kopf in den Wolken", "Be higher than 250 blocks up in the Overworld",
                "Sei in der Oberwelt auf mehr als 250 Blöcken Höhe");
        ways.goal("bottom", icon("bedrock"), GRANTED, "Rock Bottom", "Ganz unten", "Reach the lowest layer of the Overworld",
                "Erreiche die unterste Schicht der Oberwelt");
        ways.goal("far_out", icon("compass"), GRANTED, "Far from Home", "Fern der Heimat", "Travel 10,000 blocks away from the spawn point",
                "Entfern dich 10.000 Blöcke vom Startpunkt der Welt");
        ways.challenge("very_far", icon("recovery_compass"), GRANTED, "Edge of the Map", "Am Rand der Karte", "Travel 50,000 blocks away from the spawn point",
                "Entfern dich 50.000 Blöcke vom Startpunkt der Welt");
        ways.goal("free_fall", icon("slime_block"), GRANTED, "Leap of Faith", "Sprung ins Ungewisse", "Survive a fall of 60 blocks",
                "Überlebe einen Sturz aus 60 Blöcken Höhe");
        ways.goal("deep_dive", icon("prismarine_crystals"), GRANTED, "Down to the Seabed", "Bis auf den Meeresgrund", "Dive 25 blocks below the surface of the sea",
                "Tauch 25 Blöcke unter den Meeresspiegel");
        reach(ways, "biomes", "filled_map", Meters.LANDS, "Discover %s different landscapes", "Entdecke %s verschiedene Landschaften", 10, "Curious", "Neugierig", 40,
                "Globetrotter", "Weltenbummler", 90, "Cartographer of the Worlds", "Kartograf der Welten");
        reach(ways, "places", "lodestone", Meters.PLACES, "Discover %s different places", "Entdecke %s verschiedene Orte", 10, "Off the Road", "Abseits der Straße",
                40, "Treasure Hunter", "Schatzsucher", 80, "Nothing Left Unseen", "Nichts bleibt verborgen");
    }
}
