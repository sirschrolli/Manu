package io.github.sirschrolli.kingdomsatwar.world.ambience;

import static io.github.sirschrolli.kingdomsatwar.world.ambience.Voices.*;

import io.github.sirschrolli.kingdomsatwar.abyss.AbyssBiomes;
import io.github.sirschrolli.kingdomsatwar.arena.ArcaneSphere;
import io.github.sirschrolli.kingdomsatwar.arena.BossArenaKind;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.end.EndRealms;
import io.github.sirschrolli.kingdomsatwar.fae.FaeBiomes;
import io.github.sirschrolli.kingdomsatwar.mirror.MirrorRealm;
import io.github.sirschrolli.kingdomsatwar.shadow.ShadowBiomes;
import io.github.sirschrolli.kingdomsatwar.urmeer.UrmeerBiomes;
import io.github.sirschrolli.kingdomsatwar.voidrealm.VoidBiomes;
import io.github.sirschrolli.kingdomsatwar.world.ambience.AmbienceProfile.Builder;
import io.github.sirschrolli.kingdomsatwar.worldgen.ModBiomes;
import io.github.sirschrolli.kingdomsatwar.worldgen.overworld.OverworldBiomes;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import org.jspecify.annotations.Nullable;

/**
 * Die Klangwelten der Biome – der eigenen und der von Minecraft, jedes mit eigenen Stimmen.
 *
 * <p>Seit 2.0 aus echten Aufnahmen: ringsum Wind, Grillen, Frösche, ein ferner Vogelchor ({@code ambient.loop.*}); darin einzelne Tiere, die in
 * echten Bäumen, am echten Ufer oder an Blumen sitzen ({@link Voices}, {@link Habitat}) und sich nach Tageszeit, Jahreszeit und Wetter richten
 * ({@link When}). Wasserfälle, Bäche, Brandung, Lava, Feuer und Regen kommen nicht von hier, sondern von dort, wo sie wirklich sind
 * ({@code client.ambience}). Unter der Erde gilt die Gegend darüber ({@link CaveFlavor}).
 */
public final class AmbienceProfiles {
    private static final Map<ResourceKey<Biome>, AmbienceProfile> PROFILES = new HashMap<>();
    /** Klangwelten nach Merkmalen, für Biome ohne eigene (siehe {@link #of(Holder)}). */
    private static final Map<String, AmbienceProfile> FALLBACKS = new HashMap<>();
    /** Unter Wasser: je Gewässer eine Klangwelt. */
    private static final Map<Waters, AmbienceProfile> UNDER = new EnumMap<>(Waters.class);
    /** Orte, die etwas zu ihrem Biom dazutun. */
    private static final Map<Landmark, AmbienceProfile> PLACES = new EnumMap<>(Landmark.class);
    /** Was in jedem Wasser dazukommt, je tiefer man taucht (ihr Anteil: {@link Waters#gloom}). */
    private static final AmbienceProfile GLOOM = build(b -> b.everywhere("deep_water", 0.78f, 1.0f)
            .voice(PRESSURE, 1.6f).voice(WHALE_DEEP.at(Habitat.BELOW, 14, 40), 0.25f).voice(WAIL.at(Habitat.HORIZON, 30, 70), 0.25f).voice(RUMBLE.loud(0.7f), 0.3f)
            .cave(CaveFlavor.NONE));

    static {
        meadowsAndForests();
        coldLands();
        dryLands();
        wetLands();
        waters();
        caves();
        ownLands();
        nests();
        shadowWorld();
        theVoid();
        faeRealm();
        abyss();
        urmeer();
        underWater();
        landmarks();
        theEnd();
        theNether();
        dungeons();
        arenas();
        fallbacks();
    }

    private AmbienceProfiles() {}

    /** Die Klangwelt eines Bioms (null: keine eigene). */
    public static @Nullable AmbienceProfile of(ResourceKey<Biome> biome) {
        return PROFILES.get(biome);
    }

    /**
     * Die Klangwelt eines Bioms – und für Biome ohne eigene (fremde Mods, künftige Biome) eine passende nach seinen Merkmalen: Wald,
     * Nadelwald, Meer, Fluss, Strand, Gebirge, Trockenland, Nether, End oder Grasland.
     */
    public static AmbienceProfile of(Holder<Biome> biome) {
        AmbienceProfile own = biome.unwrapKey().map(PROFILES::get).orElse(null);
        return own != null ? own : FALLBACKS.get(kind(biome));
    }

    private static String kind(Holder<Biome> biome) {
        if (biome.is(BiomeTags.IS_NETHER)) {
            return "nether";
        }
        if (biome.is(BiomeTags.IS_END)) {
            return "end";
        }
        if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_DEEP_OCEAN)) {
            return "sea";
        }
        if (biome.is(BiomeTags.IS_RIVER)) {
            return "river";
        }
        if (biome.is(BiomeTags.IS_BEACH)) {
            return "beach";
        }
        if (biome.is(BiomeTags.IS_TAIGA)) {
            return "conifers";
        }
        if (biome.is(BiomeTags.IS_JUNGLE)) {
            return "jungle";
        }
        if (biome.is(BiomeTags.IS_FOREST)) {
            return "woodland";
        }
        if (biome.is(BiomeTags.IS_MOUNTAIN) || biome.is(BiomeTags.IS_HILL)) {
            return "peaks";
        }
        if (biome.is(BiomeTags.IS_BADLANDS) || biome.is(BiomeTags.IS_SAVANNA)) {
            return "dry";
        }
        return "grassland";
    }

    public static Map<String, AmbienceProfile> fallbackProfiles() {
        return Collections.unmodifiableMap(FALLBACKS);
    }

    public static Map<ResourceKey<Biome>, AmbienceProfile> all() {
        return Map.copyOf(PROFILES);
    }

    /** Die Biome von Minecraft mit eigener Klangwelt: alle. */
    public static final List<ResourceKey<Biome>> STANDARD = List.of(Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS, Biomes.MEADOW, Biomes.FOREST,
            Biomes.FLOWER_FOREST, Biomes.BIRCH_FOREST, Biomes.OLD_GROWTH_BIRCH_FOREST, Biomes.DAPPLED_FOREST, Biomes.DARK_FOREST, Biomes.PALE_GARDEN,
            Biomes.CHERRY_GROVE, Biomes.TAIGA, Biomes.OLD_GROWTH_PINE_TAIGA, Biomes.OLD_GROWTH_SPRUCE_TAIGA, Biomes.SNOWY_TAIGA,
            Biomes.SNOWY_PLAINS, Biomes.ICE_SPIKES, Biomes.SNOWY_SLOPES, Biomes.GROVE, Biomes.JAGGED_PEAKS, Biomes.FROZEN_PEAKS,
            Biomes.STONY_PEAKS, Biomes.WINDSWEPT_HILLS, Biomes.WINDSWEPT_GRAVELLY_HILLS, Biomes.WINDSWEPT_FOREST, Biomes.DESERT,
            Biomes.SAVANNA, Biomes.SAVANNA_PLATEAU, Biomes.WINDSWEPT_SAVANNA, Biomes.BADLANDS, Biomes.WOODED_BADLANDS,
            Biomes.ERODED_BADLANDS, Biomes.JUNGLE, Biomes.SPARSE_JUNGLE, Biomes.BAMBOO_JUNGLE, Biomes.SWAMP, Biomes.MANGROVE_SWAMP,
            Biomes.RIVER, Biomes.FROZEN_RIVER, Biomes.BEACH, Biomes.SNOWY_BEACH, Biomes.STONY_SHORE, Biomes.WARM_OCEAN,
            Biomes.LUKEWARM_OCEAN, Biomes.DEEP_LUKEWARM_OCEAN, Biomes.OCEAN, Biomes.DEEP_OCEAN, Biomes.COLD_OCEAN,
            Biomes.DEEP_COLD_OCEAN, Biomes.FROZEN_OCEAN, Biomes.DEEP_FROZEN_OCEAN, Biomes.MUSHROOM_FIELDS, Biomes.DRIPSTONE_CAVES,
            Biomes.LUSH_CAVES, Biomes.SULFUR_CAVES, Biomes.DEEP_DARK, Biomes.NETHER_WASTES, Biomes.SOUL_SAND_VALLEY, Biomes.CRIMSON_FOREST,
            Biomes.WARPED_FOREST, Biomes.BASALT_DELTAS);

    /** Das End, mit den Landschaften der Mod. */
    public static final List<ResourceKey<Biome>> EXTRA = List.of(Biomes.THE_END, Biomes.END_HIGHLANDS, Biomes.END_MIDLANDS,
            Biomes.SMALL_END_ISLANDS, Biomes.END_BARRENS, EndRealms.ENDER_FOREST, EndRealms.PEARL_GROVE, EndRealms.CHORUS_THICKET,
            EndRealms.STAR_QUARTZ_RIFTS, EndRealms.ENDER_MUSHROOM_WOODS);

    private static void put(ResourceKey<Biome> biome, Consumer<Builder> land) {
        PROFILES.put(biome, build(land));
    }

    private static AmbienceProfile build(Consumer<Builder> land) {
        Builder builder = AmbienceProfile.builder();
        land.accept(builder);
        return builder.build();
    }

    // =====================================================================================
    // Bausteine
    // =====================================================================================

    /** Laubwald: das große Vogelkonzert am Morgen, Spechte am Tag, Eulen in der Nacht. */
    private static void woodland(Builder b) {
        b.wind("wind_leaves", 0.55f)
                .air("birds_far", 0.33f, When.SONG)
                .air("crickets_night", 0.4f, When.CRICKETS)
                .voice(BLACKBIRD, 0.8f).voice(SONGTHRUSH, 0.6f).voice(ROBIN, 0.6f).voice(CHAFFINCH, 0.7f).voice(TIT, 0.7f)
                .voice(WOODPECKER, 0.35f).voice(CUCKOO, 0.18f).voice(JAY, 0.15f).voice(CROW, 0.2f)
                .voice(OWL, 0.6f).voice(FOX, 0.12f)
                .voice(LEAVES, 1.6f).voice(DRY_LEAVES, 1.2f).voice(CREAK, 0.4f).voice(UNDERGROWTH, 0.4f).voice(SQUIRREL, 0.2f)
                .voice(BIRD_PASS, 0.35f).voice(BAT_PASS, 0.3f).voice(GEESE_PASS, 0.12f)
                .cave(CaveFlavor.ROOTS);
    }

    /** Offenes Grasland: Wind streicht durchs Gras, Heuschrecken am Tag, Grillen am Abend. */
    private static void grassland(Builder b) {
        b.wind("wind_grass", 0.6f)
                .air("crickets_field", 0.5f, When.SUNNY)
                .air("crickets_night", 0.6f, When.CRICKETS)
                .voice(GRASS_WIND, 1.4f).voice(GRASSHOPPER, 1.0f).voice(CRICKET, 1.0f)
                .voice(WHITETHROAT, 0.4f).voice(CROW, 0.3f).voice(ROOKS, 0.2f)
                .voice(OWL_PERCHED, 0.35f).voice(FOX, 0.2f).voice(BAT_PASS, 0.4f).voice(UNDERGROWTH, 0.3f).voice(WOLVES, 0.08f)
                .voice(BEE_PASS, 0.4f).voice(BUMBLEBEE_PASS, 0.4f).voice(BIRD_PASS, 0.3f).voice(SWARM_PASS, 0.2f).voice(BEETLE_PASS, 0.25f).voice(GEESE_PASS, 0.2f)
                .cave(CaveFlavor.PLAIN);
    }

    /** Nadelwald: dunkler, stiller; Raben, Spechte, Eichhörnchen, nachts Eulen und Wölfe. */
    private static void conifers(Builder b) {
        b.wind("wind_leaves", 0.65f)
                .air("birds_far", 0.19f, When.SONG)
                .air("crickets_night", 0.2f, When.CRICKETS)
                .voice(RAVEN, 0.45f).voice(WOODPECKER, 0.5f).voice(TIT, 0.6f).voice(WREN, 0.5f).voice(ROBIN, 0.4f).voice(SQUIRREL, 0.4f).voice(JAY, 0.2f)
                .voice(OWL, 0.7f).voice(WOLVES, 0.3f).voice(FOX, 0.2f)
                .voice(CREAK, 0.8f).voice(TWIG, 0.4f).voice(UNDERGROWTH, 0.35f).voice(SNOW_SLIDE, 0.7f).voice(DRY_LEAVES, 0.3f)
                .voice(BIRD_PASS, 0.25f).voice(GEESE_PASS, 0.12f)
                .cave(CaveFlavor.ROOTS);
    }

    /** Verschneites Land: Der Wind singt, wenig regt sich, nachts die Wölfe. */
    private static void snow(Builder b) {
        b.wind("wind_snow", 0.7f)
                .voice(WOLVES, 0.35f).voice(RAVEN, 0.35f).voice(ICE_CRACK, 0.4f).voice(ICE_ANYWHERE, 0.3f)
                .cave(CaveFlavor.ICE);
    }

    /** Hoch oben: heulender Wind, Dohlen, rollende Steine. */
    private static void peaks(Builder b) {
        b.wind("wind_howl", 0.65f)
                .wind("wind_rocks", 0.4f)
                .voice(CHOUGH, 0.5f).voice(RAVEN, 0.2f).voice(GOAT, 0.25f).voice(PEBBLES, 0.8f).voice(PEBBLES_ANYWHERE, 0.2f).voice(ROCKFALL, 0.15f)
                .cave(CaveFlavor.MOUNTAIN);
    }

    /** Offenes Meer: Wellen am Boot, Seewind, ein paar Möwen, in der Tiefe die Wale. */
    private static void sea(Builder b) {
        b.wind("wind_sea", 0.6f)
                .voice(GULL, 0.35f).voice(GULL_PASS, 0.2f).voice(LAPPING, 1.0f).voice(FISH, 0.4f)
                .cave(CaveFlavor.SEA);
    }

    /** Dschungel: Es lärmt am Tag und erst recht in der Nacht. */
    private static void jungle(Builder b) {
        b.wind("wind_leaves", 0.3f)
                .air("jungle_far", 0.7f, When.BY_DAY)
                .air("cicadas", 0.45f, When.CICADAS)
                .air("crickets_warm", 0.65f, When.CRICKETS)
                .voice(JUNGLE_BIRD, 1.0f).voice(PARROTS, 0.8f).voice(MONKEYS, 0.4f).voice(CICADA, 0.6f)
                .voice(TREE_FROG, 1.0f).voice(JAGUAR, 0.15f).voice(SNAKE, 0.15f).voice(LEAVES, 1.2f).voice(UNDERGROWTH, 0.6f).voice(FIREFLIES, 0.4f)
                .voice(FLY_PASS, 0.4f).voice(BIRD_PASS, 0.4f).voice(BEETLE_PASS, 0.4f).voice(BAT_PASS, 0.3f)
                .cave(CaveFlavor.JUNGLE);
    }

    /** Savanne: Heuschrecken, Wind im trockenen Gras, nachts Löwen und Hyänen. */
    private static void savanna(Builder b) {
        b.wind("wind_grass", 0.5f)
                .air("crickets_field", 0.6f, When.SUNNY)
                .air("crickets_warm", 0.5f, When.CRICKETS)
                .voice(GRASS_WIND, 1.6f).voice(GRASSHOPPER, 1.2f).voice(CRICKET, 0.8f).voice(BRUSH, 0.6f)
                .voice(STARLINGS, 0.5f).voice(DOVE, 0.4f).voice(QUAIL, 0.5f).voice(VULTURE, 0.2f)
                .voice(LION, 0.25f).voice(HYENA, 0.35f).voice(ELEPHANT, 0.08f)
                .voice(FLY_PASS, 0.5f).voice(BIRD_PASS, 0.3f).voice(BEETLE_PASS, 0.3f)
                .cave(CaveFlavor.DRY);
    }

    /** Tafelberge: trockener Wind um die Felsen, Kojoten, Klapperschlangen, rollende Steine. */
    private static void badlands(Builder b) {
        b.wind("wind_desert", 0.5f)
                .wind("wind_rocks", 0.45f)
                .air("crickets_field", 0.25f, When.CRICKETS)
                .voice(PEBBLES_ANYWHERE, 0.9f).voice(SAND, 0.6f).voice(BRUSH, 0.4f).voice(ROCKFALL, 0.12f)
                .voice(RATTLESNAKE, 0.3f).voice(VULTURE, 0.35f).voice(RAVEN, 0.2f).voice(COYOTES, 0.4f)
                .voice(FLY_PASS, 0.2f)
                .cave(CaveFlavor.MESA);
    }

    // =====================================================================================
    // Die Oberwelt von Minecraft
    // =====================================================================================

    private static void meadowsAndForests() {
        put(Biomes.PLAINS, b -> {
            grassland(b);
            b.voice(CHAFFINCH, 0.25f).voice(STARLINGS, 0.35f).voice(CUCKOO, 0.12f).voice(PIPIT, 0.4f);
        });
        // Sonnenblumen: Hummeln und Bienen den ganzen Sommer, Wachteln im Gras
        put(Biomes.SUNFLOWER_PLAINS, b -> {
            grassland(b);
            b.instead(BEE_PASS, 1.6f).instead(BUMBLEBEE_PASS, 1.6f).air("bees", 0.35f, When.SUNNY).voice(QUAIL, 0.6f).voice(STARLINGS, 0.3f)
                    .instead(GRASSHOPPER, 1.6f);
        });
        // Bergwiese: Pieper, Bienen, Ziegen in den Hängen darüber
        put(Biomes.MEADOW, b -> {
            grassland(b);
            b.without(ROOKS).without(CROW).voice(PIPIT, 0.9f).voice(REDSTART, 0.3f).voice(GOAT, 0.25f).voice(CHOUGH, 0.2f).voice(CUCKOO, 0.2f)
                    .instead(BEE_PASS, 1.4f).instead(BUMBLEBEE_PASS, 1.4f).air("bees", 0.3f, When.SUNNY);
        });
        put(Biomes.FOREST, b -> {
            woodland(b);
            b.voice(DOVE, 0.35f).voice(GREEN_WOODPECKER, 0.2f);
        });
        // Birken: Der Zilpzalp ruft seinen Namen, leichter Wind in kleinen Blättern
        put(Biomes.BIRCH_FOREST, b -> {
            woodland(b);
            b.without(JAY).without(SONGTHRUSH).voice(CHIFFCHAFF, 1.2f).voice(MAGPIE, 0.25f).instead(TIT, 1.0f);
        });
        put(Biomes.OLD_GROWTH_BIRCH_FOREST, b -> {
            woodland(b);
            b.voice(CHIFFCHAFF, 0.8f).voice(WREN, 0.6f).voice(GREEN_WOODPECKER, 0.35f).instead(WOODPECKER, 0.6f).instead(CREAK, 0.8f);
        });
        // Pappelwald: Pappellaub rauscht schon beim kleinsten Hauch, dazwischen flötet es, ein Grünspecht lacht
        put(Biomes.DAPPLED_FOREST, b -> {
            woodland(b);
            b.wind("wind_light", 0.35f).instead(LEAVES, 3.4f).voice(WOODTHRUSH, 0.7f).voice(GREEN_WOODPECKER, 0.4f).voice(CHIFFCHAFF, 0.4f).voice(DOVE, 0.4f)
                    .voice(STARLINGS, 0.25f).instead(DRY_LEAVES, 1.8f).without(SONGTHRUSH);
        });
        // Blumenwald: Mönchsgrasmücke und kleine Sänger, überall summt es
        put(Biomes.FLOWER_FOREST, b -> {
            woodland(b);
            b.without(JAY).without(CROW).voice(BLACKCAP, 0.9f).voice(CANARY, 0.7f).voice(BEE_PASS, 1.4f).voice(BUMBLEBEE_PASS, 1.4f).air("bees", 0.35f, When.SUNNY);
        });
        // Dunkler Wald: Raben, Häher, viele Eulen; es knarrt, es raschelt, und nicht immer war es ein Tier
        put(Biomes.DARK_FOREST, b -> b.wind("wind_leaves", 0.4f)
                .air("birds_far", 0.11f, When.SONG)
                .air("crickets_night", 0.25f, When.CRICKETS)
                .voice(RAVEN, 0.6f).voice(JAY, 0.4f).voice(WOODPECKER, 0.4f).voice(WREN, 0.4f).voice(WOODTHRUSH, 0.3f)
                .voice(OWL, 1.3f).voice(WOLVES, 0.25f).voice(FOX, 0.25f)
                .voice(CREAK, 1.3f).voice(TWIG, 1.0f).voice(UNDERGROWTH, 1.0f).voice(DRY_LEAVES, 0.8f).voice(LEAVES, 0.8f).voice(BAT_PASS, 0.7f)
                .cave(CaveFlavor.ROOTS));
        // Blasser Garten: kein Vogel, keine Grille – nur Moos, das sich regt, und Holz, das knarrt
        // fast still, aber nicht stumm: nachts liegt etwas Tiefes in der Luft
        put(Biomes.PALE_GARDEN, b -> b.wind("wind_light", 0.5f)
                .air("cave_dread", 0.3f, When.BY_NIGHT)
                .voice(PALE_MOSS, 1.8f).voice(EYEBLOSSOM.when(When.BY_NIGHT), 1.6f).voice(CREAK, 1.3f).voice(GROT_CREAK.when(When.BY_NIGHT), 0.4f)
                .voice(WHISPER.when(When.BY_NIGHT), 0.35f).voice(STRINGS.when(When.BY_NIGHT), 0.12f)
                .cave(CaveFlavor.PALE));
        put(Biomes.CHERRY_GROVE, b -> b.wind("wind_light", 0.55f)
                .air("birds_far", 0.28f, When.SONG)
                .air("crickets_night", 0.4f, When.CRICKETS)
                .voice(CANARY, 1.1f).voice(TIT, 0.7f).voice(BLACKCAP, 0.6f).voice(CUCKOO, 0.3f).voice(DOVE, 0.3f).voice(ROBIN, 0.5f)
                .voice(LEAVES, 1.8f).voice(BEE_PASS, 1.4f).voice(BUMBLEBEE_PASS, 1.0f).air("bees", 0.3f, When.SUNNY).voice(OWL, 0.3f).voice(BIRD_PASS, 0.5f)
                .cave(CaveFlavor.ROOTS));
        put(Biomes.TAIGA, AmbienceProfiles::conifers);
        // Alter Kiefernwald: hohe Stämme, die im Wind ächzen
        put(Biomes.OLD_GROWTH_PINE_TAIGA, b -> {
            conifers(b);
            b.instead(CREAK, 1.6f).instead(RAVEN, 0.7f).instead(WOODPECKER, 0.8f).voice(GREEN_WOODPECKER, 0.2f).instead(WOLVES, 0.45f);
        });
        // Alter Fichtenwald: Moos schluckt alles; Zaunkönig, Drossel, Eichhörnchen
        put(Biomes.OLD_GROWTH_SPRUCE_TAIGA, b -> {
            conifers(b);
            b.instead(WREN, 1.0f).voice(SONGTHRUSH, 0.4f).instead(SQUIRREL, 0.8f).instead(OWL, 1.0f).voice(CROW, 0.2f);
        });
    }

    private static void coldLands() {
        put(Biomes.SNOWY_TAIGA, b -> {
            snow(b);
            b.voice(SNOW_SLIDE, 1.4f).voice(CREAK, 0.8f).voice(TIT, 0.25f).voice(WOODPECKER, 0.2f).voice(OWL, 0.5f).voice(FOX, 0.25f).instead(RAVEN, 0.4f);
        });
        put(Biomes.SNOWY_PLAINS, b -> {
            snow(b);
            b.voice(CROW, 0.4f).voice(FOX, 0.35f).instead(WOLVES, 0.5f).voice(OWL_PERCHED, 0.3f).voice(MAGPIE, 0.2f).voice(GEESE_PASS, 0.2f).voice(UNDERGROWTH, 0.4f);
        });
        // Eisstacheln: Das Eis singt
        put(Biomes.ICE_SPIKES, b -> {
            snow(b);
            b.wind("wind_howl", 0.35f).instead(ICE_CRACK, 1.0f).voice(ICE_GROAN, 0.7f).voice(ICE_SONG, 0.9f).without(RAVEN);
        });
        // Schneehänge: Dohlen, Ziegen, in der Ferne geht eine Lawine ab
        put(Biomes.SNOWY_SLOPES, b -> {
            snow(b);
            b.wind("wind_howl", 0.4f).voice(CHOUGH, 0.5f).voice(GOAT, 0.35f).voice(AVALANCHE, 0.15f);
        });
        put(Biomes.GROVE, b -> {
            snow(b);
            b.voice(SNOW_SLIDE, 1.8f).voice(TIT, 0.3f).voice(CREAK, 0.7f).voice(OWL, 0.4f).voice(GOAT, 0.15f).voice(AVALANCHE, 0.08f);
        });
        put(Biomes.JAGGED_PEAKS, b -> {
            peaks(b);
            b.wind("wind_snow", 0.4f).voice(AVALANCHE, 0.25f).voice(ICE_ANYWHERE, 0.2f);
        });
        put(Biomes.FROZEN_PEAKS, b -> {
            peaks(b);
            b.wind("wind_snow", 0.4f).without(PEBBLES).voice(ICE_CRACK, 1.0f).voice(ICE_GROAN, 0.8f).voice(ICE_SONG, 0.4f).voice(AVALANCHE, 0.15f).cave(CaveFlavor.ICE);
        });
        put(Biomes.STONY_PEAKS, b -> {
            peaks(b);
            b.voice(REDSTART, 0.5f).voice(VULTURE, 0.2f).instead(PEBBLES, 1.3f).instead(GOAT, 0.4f);
        });
        put(Biomes.WINDSWEPT_HILLS, b -> b.wind("wind_rocks", 0.6f)
                .wind("wind_grass", 0.4f)
                .air("crickets_night", 0.25f, When.CRICKETS)
                .voice(RAVEN, 0.4f).voice(PIPIT, 0.6f).voice(REDSTART, 0.4f).voice(GOAT, 0.35f).voice(PEBBLES, 0.8f).voice(GRASS_WIND, 0.8f)
                .voice(WOLVES, 0.25f).voice(GEESE_PASS, 0.15f)
                .cave(CaveFlavor.MOUNTAIN));
        put(Biomes.WINDSWEPT_GRAVELLY_HILLS, b -> b.wind("wind_rocks", 0.75f)
                .voice(PEBBLES_ANYWHERE, 1.8f).voice(ROCKFALL, 0.3f).voice(REDSTART, 0.6f).voice(CHOUGH, 0.25f).voice(RAVEN, 0.35f).voice(GOAT, 0.3f).voice(WOLVES, 0.2f)
                .cave(CaveFlavor.MOUNTAIN));
        put(Biomes.WINDSWEPT_FOREST, b -> {
            conifers(b);
            b.wind("wind_rocks", 0.5f).instead(CREAK, 1.6f).instead(JAY, 0.4f).voice(PEBBLES, 0.4f).cave(CaveFlavor.MOUNTAIN);
        });
    }

    private static void dryLands() {
        // Wüste: Sand wandert, Geier und Klapperschlangen am Tag, Kojoten in der Nacht
        put(Biomes.DESERT, b -> b.wind("wind_desert", 0.65f)
                .air("crickets_field", 0.3f, When.CRICKETS)
                .voice(SAND, 1.8f).voice(BRUSH, 0.9f).voice(VULTURE, 0.35f).voice(RATTLESNAKE, 0.35f).voice(COYOTES, 0.45f).voice(FLY_PASS, 0.3f).voice(BEETLE_PASS, 0.3f)
                .cave(CaveFlavor.SAND));
        put(Biomes.SAVANNA, AmbienceProfiles::savanna);
        put(Biomes.SAVANNA_PLATEAU, b -> {
            savanna(b);
            b.wind("wind_rocks", 0.3f).instead(VULTURE, 0.5f).instead(HYENA, 0.5f).instead(ELEPHANT, 0.14f).without(QUAIL);
        });
        put(Biomes.WINDSWEPT_SAVANNA, b -> {
            savanna(b);
            b.wind("wind_rocks", 0.55f).voice(PEBBLES, 0.9f).voice(ROCKFALL, 0.12f).instead(LION, 0.35f).instead(VULTURE, 0.4f).cave(CaveFlavor.MOUNTAIN);
        });
        put(Biomes.BADLANDS, AmbienceProfiles::badlands);
        put(Biomes.WOODED_BADLANDS, b -> {
            badlands(b);
            b.voice(JAY, 0.5f).voice(WOODPECKER, 0.35f).voice(CREAK, 0.4f).voice(CARDINAL, 0.5f).voice(CICADA, 0.5f).air("cicadas", 0.25f, When.CICADAS);
        });
        put(Biomes.ERODED_BADLANDS, b -> {
            badlands(b);
            b.wind("wind_howl", 0.35f).instead(PEBBLES_ANYWHERE, 1.6f).instead(ROCKFALL, 0.35f).instead(COYOTES, 0.55f);
        });
    }

    private static void wetLands() {
        put(Biomes.JUNGLE, AmbienceProfiles::jungle);
        put(Biomes.SPARSE_JUNGLE, b -> {
            jungle(b);
            b.instead(MONKEYS, 0.2f).instead(JUNGLE_BIRD, 0.6f).voice(PEACOCK, 0.35f).voice(GRASS_WIND, 0.6f).voice(DOVE, 0.3f);
        });
        // Bambus klappert und rauscht, Pfauen schreien
        put(Biomes.BAMBOO_JUNGLE, b -> {
            jungle(b);
            b.wind("wind_bamboo", 0.7f).voice(PEACOCK, 0.6f).instead(MONKEYS, 0.6f).voice(CREAK, 0.6f).instead(PARROTS, 0.4f);
        });
        put(Biomes.SWAMP, b -> b.wind("wind_light", 0.35f)
                .air("frogs_deep", 0.75f, When.FROGS)
                .air("crickets_night", 0.4f, When.CRICKETS)
                .air("flies", 0.3f, When.SUNNY)
                .voice(FROG, 1.2f).voice(WATER_FROGS, 0.8f).voice(TOAD, 0.6f).voice(BOG, 1.2f).voice(PLOP, 0.6f)
                .voice(REEDBUNTING, 0.6f).voice(DUCK, 0.4f).voice(RAVEN, 0.3f).voice(OWL, 0.5f).voice(CREAK, 0.4f).voice(FIREFLIES, 0.8f)
                .voice(FLY_PASS, 0.7f).voice(BAT_PASS, 0.4f).voice(BEETLE_PASS, 0.3f)
                .cave(CaveFlavor.MUD));
        put(Biomes.MANGROVE_SWAMP, b -> b.wind("wind_leaves", 0.3f)
                .air("frogs", 0.65f, When.FROGS)
                .air("cicadas", 0.35f, When.CICADAS)
                .air("crickets_warm", 0.45f, When.CRICKETS)
                .voice(TREE_FROG, 1.0f).voice(WATER_FROGS, 0.5f).voice(BOG, 0.8f).voice(PLOP, 0.9f).voice(FISH, 0.5f).voice(LAPPING, 0.8f)
                .voice(JUNGLE_BIRD, 0.5f).voice(DUCK, 0.2f).voice(CREAK, 0.6f).voice(FLY_PASS, 0.7f).voice(FIREFLIES, 0.8f).voice(BAT_PASS, 0.3f)
                .cave(CaveFlavor.MUD));
        // Pilzinsel: Hier wohnt kein Vogel; es ploppt und blubbert, und ringsum ist Meer
        put(Biomes.MUSHROOM_FIELDS, b -> b.wind("wind_light", 0.4f)
                .wind("wind_sea", 0.25f)
                .voice(BOG_GROUND, 1.6f).voice(PLOP, 0.4f).voice(EYEBLOSSOM, 0.4f).voice(GULL, 0.2f).voice(LAPPING, 0.6f).voice(BEETLE_PASS, 0.4f)
                .cave(CaveFlavor.FUNGAL));
    }

    private static void waters() {
        put(Biomes.RIVER, b -> b.wind("wind_light", 0.35f)
                .air("birds_far", 0.19f, When.SONG)
                .air("crickets_night", 0.4f, When.CRICKETS)
                .voice(REEDBUNTING, 0.7f).voice(WREN, 0.4f).voice(BLACKCAP, 0.3f).voice(DUCK, 0.7f).voice(FISH, 0.8f).voice(FROG, 0.9f).voice(WATER_FROGS, 0.5f)
                .voice(LAPPING, 0.8f).voice(PLOP, 0.4f).voice(OWL, 0.2f).voice(FLY_PASS, 0.4f).voice(BIRD_PASS, 0.4f).voice(BAT_PASS, 0.5f).voice(GEESE_PASS, 0.15f)
                .cave(CaveFlavor.PLAIN));
        put(Biomes.FROZEN_RIVER, b -> b.wind("wind_snow", 0.5f)
                .voice(ICE_SONG, 0.8f).voice(ICE_CRACK, 0.8f).voice(ICE_GROAN, 0.5f).voice(RAVEN, 0.2f).voice(WOLVES, 0.3f)
                .cave(CaveFlavor.ICE));
        put(Biomes.BEACH, b -> b.wind("wind_sea", 0.5f)
                .air("gulls_far", 0.5f, When.SHORE)
                .voice(GULL, 0.8f).voice(GULL_PERCHED, 0.4f).voice(GULL_PASS, 0.5f).voice(LAPPING, 1.0f).voice(TURTLE, 0.4f).voice(DOLPHINS, 0.12f)
                .voice(SAND, 0.7f).voice(FISH, 0.5f).voice(DUCK, 0.2f).voice(CRICKET, 0.4f)
                .cave(CaveFlavor.SEA));
        put(Biomes.SNOWY_BEACH, b -> b.wind("wind_sea", 0.45f)
                .wind("wind_snow", 0.4f)
                .voice(SEALS, 0.6f).voice(GULL, 0.4f).voice(GULL_PASS, 0.2f).voice(ICE_CRACK, 0.5f).voice(ICE_GROAN, 0.3f).voice(LAPPING, 0.6f)
                .cave(CaveFlavor.SEA));
        put(Biomes.STONY_SHORE, b -> b.wind("wind_sea", 0.55f)
                .wind("wind_rocks", 0.35f)
                .air("gulls_far", 0.6f, When.SHORE)
                .voice(GULL, 0.8f).voice(GULL_PERCHED, 0.8f).voice(GULL_PASS, 0.4f).voice(SEALS, 0.15f).voice(PEBBLES, 0.6f).voice(LAPPING, 0.8f).voice(GROT_WAVE, 0.4f)
                .cave(CaveFlavor.SEA));
        put(Biomes.WARM_OCEAN, b -> {
            sea(b);
            b.voice(DOLPHINS, 0.7f).voice(TURTLE, 0.15f).voice(BUBBLES, 0.4f).instead(FISH, 0.8f);
        });
        put(Biomes.LUKEWARM_OCEAN, b -> {
            sea(b);
            b.voice(DOLPHINS, 0.6f).instead(FISH, 0.6f);
        });
        put(Biomes.DEEP_LUKEWARM_OCEAN, b -> {
            sea(b);
            b.voice(DOLPHINS, 0.5f).voice(WHALE, 0.25f);
        });
        put(Biomes.OCEAN, b -> {
            sea(b);
            b.voice(DOLPHINS, 0.3f).voice(WHALE, 0.12f);
        });
        put(Biomes.DEEP_OCEAN, b -> {
            sea(b);
            b.voice(DOLPHINS, 0.2f).voice(WHALE, 0.4f).voice(WHALE_DEEP, 0.2f).instead(GULL, 0.15f);
        });
        put(Biomes.COLD_OCEAN, b -> {
            sea(b);
            b.wind("wind_howl", 0.3f).voice(SEALS, 0.3f).voice(WHALE, 0.2f).instead(GULL, 0.25f);
        });
        put(Biomes.DEEP_COLD_OCEAN, b -> {
            sea(b);
            b.wind("wind_howl", 0.35f).voice(WHALE, 0.45f).voice(WHALE_DEEP, 0.2f).instead(GULL, 0.12f);
        });
        // Zugefrorenes Meer: Schollen ächzen aneinander, Robben bellen auf dem Eis
        put(Biomes.FROZEN_OCEAN, b -> b.wind("wind_snow", 0.55f)
                .wind("wind_sea", 0.3f)
                .voice(SEALS_ICE, 0.7f).voice(ICE_GROAN, 0.9f).voice(ICE_CRACK, 0.6f).voice(ICE_SONG, 0.5f).voice(LAPPING, 0.6f).voice(WHALE, 0.2f)
                .cave(CaveFlavor.SEA));
        put(Biomes.DEEP_FROZEN_OCEAN, b -> b.wind("wind_snow", 0.55f)
                .wind("wind_howl", 0.35f)
                .voice(SEALS_ICE, 0.3f).voice(ICE_GROAN, 1.1f).voice(ICE_SONG, 0.6f).voice(LAPPING, 0.6f).voice(WHALE, 0.5f).voice(WHALE_DEEP, 0.25f)
                .cave(CaveFlavor.SEA));
    }

    /** Höhlenbiome: Draußen gibt es sie nicht; was dort klingt, steht in {@link CaveFlavor}. Der Hauch gilt für offene Schächte. */
    private static void caves() {
        put(Biomes.DRIPSTONE_CAVES, b -> b.wind("wind_light", 0.2f).voice(DRIP, 1.0f).voice(PEBBLES_ANYWHERE.at(Habitat.ANY, 6, 24), 0.4f).cave(CaveFlavor.DRIPSTONE));
        put(Biomes.LUSH_CAVES, b -> b.wind("wind_light", 0.2f).voice(DRIP, 0.8f).voice(TREE_FROG, 0.4f).cave(CaveFlavor.LUSH));
        put(Biomes.SULFUR_CAVES, b -> b.wind("wind_light", 0.2f).voice(STEAM.at(Habitat.ANY, 5, 22), 0.6f).voice(DRIP, 0.5f).cave(CaveFlavor.SULFUR));
        put(Biomes.DEEP_DARK, b -> b.wind("wind_light", 0.1f).voice(DRIP, 0.4f).voice(WAIL, 0.1f).cave(CaveFlavor.DEEP_DARK));
    }

    // =====================================================================================
    // Eigene Biome der Oberwelt
    // =====================================================================================

    private static void ownLands() {
        // Aschefelder: trockener Wind, Glutspalten fauchen, Fels bröckelt, aus der Tiefe grollt es, Raben
        put(OverworldBiomes.ASH_FIELDS, b -> b.wind("wind_desert", 0.5f)
                .wind("wind_rocks", 0.3f)
                .voice(STEAM, 1.2f).voice(BASALT, 0.9f).voice(RUMBLE, 0.4f).voice(LAVA_GLUG, 0.3f).voice(RAVEN, 0.45f).voice(VULTURE, 0.3f).voice(PEBBLES_ANYWHERE, 0.5f)
                .cave(CaveFlavor.EMBER));
        // Frostgipfel: heulender Sturm, Gletscher arbeiten, Lawinen, Wölfe
        put(OverworldBiomes.FROST_PEAKS, b -> b.wind("wind_howl", 0.7f)
                .wind("wind_snow", 0.5f)
                .voice(ICE_CRACK, 1.0f).voice(ICE_GROAN, 0.9f).voice(ICE_SONG, 0.4f).voice(ICE_ANYWHERE, 0.3f).voice(AVALANCHE, 0.25f).voice(CHOUGH, 0.3f).voice(WOLVES, 0.35f)
                .cave(CaveFlavor.ICE));
        // Sturmküste: Seewind, Möwen, Donner über dem Meer
        put(OverworldBiomes.STORM_COAST, b -> b.wind("wind_sea", 0.75f)
                .wind("wind_howl", 0.4f)
                .air("gulls_far", 0.6f, When.SHORE)
                .voice(GULL, 1.2f).voice(GULL_PASS, 0.5f).voice(SEALS, 0.3f).voice(THUNDER, 0.8f).voice(LAPPING, 0.8f).voice(GROT_WAVE, 0.4f).voice(PEBBLES, 0.4f)
                .cave(CaveFlavor.SEA));
        // Urhain: uralte Bäume, Drosseln und Spechte, nachts viele Eulen
        put(OverworldBiomes.PRIMEVAL_FOREST, b -> {
            woodland(b);
            b.voice(WOODTHRUSH, 1.0f).voice(WREN, 0.6f).instead(WOODPECKER, 0.7f).voice(GREEN_WOODPECKER, 0.35f).instead(CREAK, 1.2f).instead(OWL, 1.0f)
                    .voice(WOLVES, 0.25f).voice(FIREFLIES, 0.6f);
        });
        // Felsschluchten: Wind in den Wänden, Rotschwanz, Dohlen, rollende Steine
        put(OverworldBiomes.ROCK_GORGES, b -> b.wind("wind_rocks", 0.65f)
                .air("crickets_field", 0.35f, When.CRICKETS)
                .voice(REDSTART, 0.7f).voice(CHOUGH, 0.5f).voice(RAVEN, 0.3f).voice(VULTURE, 0.3f).voice(PEBBLES_ANYWHERE, 1.2f).voice(ROCKFALL, 0.35f).voice(BRUSH, 0.5f)
                .voice(GRASS_WIND, 0.6f).voice(GOAT, 0.2f).voice(WOLVES, 0.25f).voice(COYOTES, 0.2f)
                .cave(CaveFlavor.MOUNTAIN));
        // Korallenküste: Palmen, Papageien, Möwen, Delfine, in der Nacht Grillen
        put(OverworldBiomes.CORAL_COAST, b -> b.wind("wind_sea", 0.4f)
                .air("crickets_warm", 0.4f, When.CRICKETS)
                .air("gulls_far", 0.35f, When.SHORE)
                .voice(PARROTS, 0.8f).voice(CANARY, 0.5f).voice(GULL, 0.7f).voice(DOLPHINS, 0.5f).voice(TURTLE, 0.4f).voice(LAPPING, 1.0f).voice(FISH, 0.6f).voice(CICADA, 0.4f)
                .cave(CaveFlavor.SEA));
        // Königsauen: Bienen, Finken, Kuckuck, Pfauen im Gras; abends Grillen und Glühwürmchen
        put(OverworldBiomes.ROYAL_MEADOWS, b -> {
            grassland(b);
            b.without(ROOKS).air("birds_far", 0.22f, When.SONG).air("bees", 0.35f, When.SUNNY).voice(CHAFFINCH, 0.6f).voice(BLACKBIRD, 0.5f).voice(CANARY, 0.5f)
                    .voice(CUCKOO, 0.3f).voice(PEACOCK, 0.35f).voice(DOVE, 0.4f).instead(BEE_PASS, 1.4f).instead(BUMBLEBEE_PASS, 1.2f).voice(FIREFLIES, 0.8f);
        });
        // Nebelmoor: hohler Wind, gluckernder Torf, Kröten, Rohrammern, ziehende Gänse
        put(OverworldBiomes.MIST_MOOR, b -> b.wind("wind_light", 0.4f)
                .wind("wind_howl", 0.2f)
                .air("frogs_deep", 0.6f, When.FROGS)
                .air("crickets_night", 0.25f, When.CRICKETS)
                .voice(TOAD, 1.0f).voice(FROG, 0.7f).voice(BOG, 1.4f).voice(BOG_GROUND, 0.5f).voice(REEDBUNTING, 0.8f).voice(RAVEN, 0.5f).voice(ROOKS, 0.2f).voice(DUCK, 0.4f)
                .voice(OWL_PERCHED, 0.5f).voice(WOLVES, 0.25f).instead(GEESE_PASS, 0.5f).voice(FLY_PASS, 0.4f).voice(WHISPER.when(When.BY_NIGHT), 0.12f)
                .cave(CaveFlavor.MUD));
    }

    // =====================================================================================
    // Drachennester
    // =====================================================================================

    private static void nests() {
        put(ModBiomes.ASHLANDS, b -> b.wind("wind_desert", 0.45f)
                .everywhere("earth_rumble", 0.3f, 0.6f)
                .voice(LAVA_GLUG, 1.4f).voice(STEAM, 1.4f).voice(BASALT, 1.2f).voice(RUMBLE, 0.7f).voice(DRAGON_FAR, 0.35f).voice(DRAGON_PASS, 0.3f)
                .cave(CaveFlavor.EMBER));
        put(ModBiomes.FROSTBASIN, b -> b.wind("wind_howl", 0.6f)
                .wind("wind_snow", 0.5f)
                .voice(ICE_CRACK, 1.2f).voice(ICE_GROAN, 1.0f).voice(ICE_SONG, 0.6f).voice(AVALANCHE, 0.25f).voice(WOLVES, 0.25f).voice(DRAGON_FAR, 0.3f).voice(DRAGON_PASS, 0.25f)
                .cave(CaveFlavor.ICE));
        put(ModBiomes.RUGGED_WILDS, b -> b.wind("wind_rocks", 0.65f)
                .everywhere("earth_rumble", 0.35f, 0.6f)
                .voice(PEBBLES_ANYWHERE, 1.4f).voice(ROCKFALL, 0.4f).voice(RUMBLE, 0.4f).voice(VULTURE, 0.4f).voice(RAVEN, 0.3f).voice(GRASS_WIND, 0.6f).voice(DRAGON_FAR, 0.3f)
                .voice(DRAGON_PASS, 0.3f)
                .cave(CaveFlavor.MOUNTAIN));
        put(ModBiomes.ANCIENT_GROVE, b -> b.everywhere("fae_air", 0.22f, 0.0f, 0.0f, When.BY_DAY)
                .everywhere("fae_night", 0.25f, 0.0f, 0.0f, When.BY_NIGHT)
                .wind("wind_leaves", 0.45f)
                .air("birds_far", 0.22f, When.SONG)
                .voice(WOODTHRUSH, 1.0f).voice(BLACKBIRD, 0.5f).voice(WOODPECKER, 0.4f).voice(FAE_BIRD, 0.3f).voice(CREAK, 1.0f).voice(LEAVES, 1.4f).voice(OWL, 0.9f)
                .voice(SPARKLE, 0.6f).voice(FIREFLIES, 1.0f).voice(DRAGON_FAR, 0.25f).voice(DRAGON_PASS, 0.25f)
                .cave(CaveFlavor.ROOTS));
        put(ModBiomes.STORM_CLIFFS, b -> b.wind("wind_howl", 0.75f)
                .wind("wind_sea", 0.4f)
                .everywhere("storm_charge", 0.28f, 0.0f)
                .voice(THUNDER, 1.6f).voice(ZAP, 0.6f).voice(GULL, 0.3f).voice(PEBBLES, 0.5f).voice(DRAGON_FAR, 0.35f).voice(DRAGON_PASS, 0.35f)
                .cave(CaveFlavor.MOUNTAIN));
        put(ModBiomes.ABYSSAL_GROTTO, b -> b.everywhere("sunken_air", 0.59f, 1.0f)
                .voice(DRIP, 4.0f).voice(GROT_WAVE, 1.2f).voice(WHALE, 0.4f).voice(WHALE_DEEP, 0.3f).voice(BOG, 0.4f).voice(WAIL, 0.15f).voice(DRAGON_FAR, 0.25f)
                .cave(CaveFlavor.SEA));
    }

    // =====================================================================================
    // Schattenwelt
    // =====================================================================================

    /** Die Schattenwelt: Nichts klingt, wie es sollte. Lieder laufen rückwärts, etwas ruft, und niemand antwortet. */
    private static void shadowWorld() {
        put(ShadowBiomes.SHADOW_FOREST, b -> b.everywhere("shadow_forest", 0.65f, 0.5f)
                .everywhere("whispers", 0.16f, 0.4f)
                .wind("wind_leaves", 0.25f)
                .voice(SHADOW_CALL, 0.5f).voice(SHADOW_OWL, 0.6f).voice(SHADOW_RAVEN, 0.6f).voice(PALE_MOSS, 0.9f).voice(WARPED_CREAK, 0.6f).voice(GROT_CREAK, 0.6f)
                .voice(UNDERGROWTH, 0.6f).voice(WHISPER, 0.4f).voice(REVERSE_SONG, 0.25f)
                .cave(CaveFlavor.SHADOW));
        put(ShadowBiomes.PALE_WASTES, b -> b.everywhere("shadow_wastes", 0.72f, 0.4f)
                .wind("wind_howl", 0.35f)
                .voice(WOLVES.when(When.ALWAYS), 0.35f).voice(SHADOW_RAVEN, 0.35f).voice(SHADOW_CALL, 0.4f).voice(RUMBLE, 0.3f).voice(SOUL_VOICES, 0.4f).voice(BONES, 0.4f)
                .voice(WAIL, 0.25f).voice(GIANT_BREATH, 0.08f)
                .cave(CaveFlavor.SHADOW));
        put(ShadowBiomes.CRYSTAL_CHASMS, b -> b.everywhere("shadow_crystal", 0.65f, 0.7f)
                .wind("wind_rocks", 0.3f)
                .voice(CRYSTAL, 1.2f).voice(AMETHYST, 0.7f).voice(PEBBLES_ANYWHERE, 0.7f).voice(ROCKFALL, 0.2f).voice(ROCK_GRIND, 0.3f).voice(WAIL, 0.25f).voice(REVERSE_SONG, 0.25f)
                .cave(CaveFlavor.CRYSTAL));
        put(ShadowBiomes.SOUL_MARSH, b -> b.everywhere("shadow_marsh", 0.65f, 0.4f)
                .everywhere("soul_air", 0.25f, 0.3f)
                .air("frogs_deep", 0.3f, When.ALWAYS)
                .voice(SOUL_WAIL, 0.6f).voice(SOUL_VOICES, 0.7f).voice(SOUL_WHISPER, 0.7f).voice(BOG, 1.2f).voice(BOG_GROUND, 0.8f).voice(TOAD.when(When.ALWAYS).pitched(0.8f), 0.6f)
                .voice(FLY_PASS.when(When.ALWAYS), 0.4f)
                .cave(CaveFlavor.SHADOW));
        put(ShadowBiomes.SHADOW_PEAKS, b -> b.everywhere("shadow_peaks", 0.72f, 0.15f, 0.8f, When.ALWAYS)
                .wind("wind_howl", 0.4f)
                .voice(WOLVES.when(When.ALWAYS), 0.45f).voice(SHADOW_RAVEN, 0.5f).voice(SHADOW_CALL, 0.4f).voice(PEBBLES_ANYWHERE, 0.8f).voice(ROCKFALL, 0.25f)
                .voice(BIG_WINGS_PASS, 0.35f).voice(DRAGON_FAR, 0.15f)
                .cave(CaveFlavor.SHADOW));
        put(ShadowBiomes.GLIMMER_MEADOWS, b -> b.everywhere("shadow_glimmer", 0.65f, 0.4f)
                .air("crickets_night", 0.25f, When.ALWAYS)
                .voice(SPARKLE, 1.2f).voice(CHIMES, 0.5f).voice(BIRD_PASS.when(When.ALWAYS), 0.6f).voice(SHADOW_OWL, 0.3f).voice(FIREFLIES.when(When.ALWAYS), 1.0f)
                .voice(BEETLE_PASS.when(When.ALWAYS), 0.5f).voice(REVERSE_SONG, 0.2f)
                .cave(CaveFlavor.SHADOW));
        put(ShadowBiomes.ABYSSAL_SEA, b -> b.everywhere("shadow_sea", 0.72f, 0.4f)
                .wind("wind_sea", 0.3f)
                .voice(WHALE_SONG.pitched(0.7f), 0.5f).voice(WHALE_DEEP, 0.3f).voice(WAIL, 0.3f).voice(LAPPING, 0.8f).voice(SUNKEN_SONG.at(Habitat.HORIZON, 30, 70), 0.25f)
                .cave(CaveFlavor.SEA));
        put(ShadowBiomes.FLOATING_ISLES, b -> b.everywhere("shadow_isles", 0.65f, 0.35f)
                .wind("wind_howl", 0.35f)
                .voice(BIG_WINGS_PASS, 0.6f).voice(DRAGON_PASS, 0.25f).voice(CRYSTAL, 0.5f).voice(SHADOW_CALL, 0.4f).voice(SHADOW_RAVEN, 0.4f).voice(ROCK_GRIND, 0.5f)
                .cave(CaveFlavor.SHADOW));
        put(ShadowBiomes.SHADOW_DEPTHS, b -> b.everywhere("shadow_depths", 0.72f, 1.0f)
                .everywhere("whispers", 0.18f, 1.0f)
                .voice(DRIP, 2.0f).voice(WAIL, 0.4f).voice(WHISPER, 0.5f).voice(SOUL_VOICES, 0.5f).voice(BONES, 0.4f).voice(RUMBLE, 0.3f)
                .cave(CaveFlavor.SHADOW));
    }

    // =====================================================================================
    // Die Leere
    // =====================================================================================

    /** Die Leere: das schwebende Dröhnen des Nichts; treibende Felsen schaben, etwas singt rückwärts, Sternenrochen ziehen vorbei. */
    private static void theVoid() {
        put(VoidBiomes.EXPANSE, b -> b.everywhere("void_hum", 0.65f, 0.7f)
                .everywhere("void_wind", 0.5f, 0.15f)
                .voice(STAR_SONG, 0.9f).voice(VOID_SONG, 0.6f).voice(ROCK_GRIND, 1.0f).voice(SPARKLE, 0.8f).voice(REVERSE_SONG, 0.5f).voice(WHISPER, 0.3f)
                .cave(CaveFlavor.VOID));
        put(VoidBiomes.CRYSTAL_FOREST, b -> b.everywhere("void_hum", 0.45f, 0.5f)
                .everywhere("void_crystal", 0.6f, 0.6f)
                .voice(CRYSTAL, 2.0f).voice(AMETHYST, 1.0f).voice(CHIMES, 0.7f).voice(GLITCH, 0.4f).voice(STAR_SONG, 0.5f)
                .cave(CaveFlavor.CRYSTAL));
        put(VoidBiomes.WEIGHTLESS_RUINS, b -> b.everywhere("void_hum", 0.45f, 0.5f)
                .everywhere("void_ruins", 0.6f, 0.7f)
                .everywhere("void_wind", 0.2f, 0.1f)
                .voice(VOID_CHOIR, 0.4f).voice(REVERSE_SONG, 0.35f).voice(ROCK_GRIND, 0.9f).voice(BELL, 0.2f).voice(WHISPER, 0.4f).voice(PEBBLES_ANYWHERE, 0.4f)
                .cave(CaveFlavor.VOID));
        put(VoidBiomes.STARDUST_FIELDS, b -> b.everywhere("void_hum", 0.45f, 0.5f)
                .everywhere("void_stardust", 0.6f, 0.5f)
                .voice(SPARKLE, 1.8f).voice(CHIMES, 0.8f).voice(STAR_SONG, 0.8f).voice(BIG_WINGS_PASS, 0.4f)
                .cave(CaveFlavor.VOID));
        put(VoidBiomes.SHARD_CLIFFS, b -> b.everywhere("void_hum", 0.5f, 0.6f)
                .everywhere("void_wind", 0.6f, 0.15f)
                .everywhere("void_crystal", 0.25f, 0.3f)
                .voice(SHARDS, 1.0f).voice(CRYSTAL, 1.0f).voice(ROCK_GRIND, 1.0f).voice(PEBBLES_ANYWHERE, 0.8f).voice(WAIL, 0.35f)
                .cave(CaveFlavor.VOID));
        put(VoidBiomes.WORLD_REMNANTS, b -> b.everywhere("void_hum", 0.45f, 0.5f)
                .everywhere("void_remnants", 0.6f, 0.6f)
                // Nachhall verlorener Welten: Vögel, Glocken und Kinderspiel einer Uhr, die es nicht mehr gibt
                .voice(FAE_BIRD_ANYWHERE.pitched(0.8f), 0.4f).voice(BELL, 0.25f).voice(CLOCK, 0.4f).voice(GLITCH, 0.5f).voice(VOID_CHOIR, 0.2f).voice(REVERSE_SONG, 0.5f)
                .cave(CaveFlavor.VOID));
    }

    // =====================================================================================
    // Das Feenreich
    // =====================================================================================

    /** Das Feenreich: Feenvögel antworten einander, Glöckchen im Wind, Bienen – nachts singt es zwischen den Bäumen; in der Dornenwildnis flüstert es. */
    private static void faeRealm() {
        put(FaeBiomes.FAE_MEADOWS, b -> {
            faeAir(b, 0.4f);
            b.wind("wind_grass", 0.35f)
                    .air("bees", 0.3f, When.BY_DAY)
                    .voice(FAE_BIRD, 1.0f).voice(FAE_BIRD_ANYWHERE, 0.4f).voice(CANARY.when(When.BY_DAY), 0.5f).voice(CHIMES, 0.6f).voice(SPARKLE, 0.8f).voice(GRASS_WIND, 0.8f)
                    .voice(BEE_PASS.when(When.BY_DAY), 0.9f).voice(BUMBLEBEE_PASS.when(When.BY_DAY), 0.9f).voice(BIRD_PASS.when(When.ALWAYS), 0.4f)
                    .voice(FIREFLIES.when(When.BY_NIGHT), 1.0f);
        });
        put(FaeBiomes.GLIMMERWOOD, b -> {
            faeAir(b, 0.45f);
            b.wind("wind_leaves", 0.35f)
                    .voice(FAE_BIRD, 1.4f).voice(WOODTHRUSH.when(When.ALWAYS), 0.5f).voice(LEAVES, 1.2f).voice(SPARKLE, 1.0f).voice(CHIMES, 0.6f).voice(FIREFLIES.when(When.ALWAYS), 0.8f)
                    .voice(CREAK, 0.4f).voice(CRYSTAL, 0.4f).voice(FAE_SINGER, 0.5f);
        });
        put(FaeBiomes.MUSHROOM_GROVE, b -> {
            faeAir(b, 0.3f);
            b.everywhere("shadow_glimmer", 0.2f, 0.3f)
                    .voice(DRIP, 1.6f).voice(BOG_GROUND, 1.0f).voice(SPARKLE, 1.2f).voice(EYEBLOSSOM, 0.7f).voice(AMETHYST, 0.5f).voice(TREE_FROG.when(When.ALWAYS), 0.5f)
                    .voice(FIREFLIES.when(When.ALWAYS), 1.0f);
        });
        put(FaeBiomes.MOONLIT_LAKES, b -> {
            faeAir(b, 0.35f);
            b.wind("wind_light", 0.3f)
                    .air("frogs", 0.35f, When.ALWAYS)
                    .voice(FROG.when(When.ALWAYS), 1.0f).voice(WATER_FROGS.when(When.ALWAYS), 0.5f).voice(LAPPING, 1.0f).voice(FISH, 0.8f).voice(FAE_BIRD_ANYWHERE, 0.6f)
                    .voice(DUCK.when(When.ALWAYS), 0.3f).voice(CHIMES, 0.5f).voice(SPARKLE, 0.7f);
        });
        put(FaeBiomes.THORNWILD, b -> b.everywhere("whispers", 0.16f, 0.3f)
                .everywhere("fae_night", 0.2f, 0.2f)
                .wind("wind_rocks", 0.3f)
                .voice(TWIG, 1.2f).voice(UNDERGROWTH, 1.0f).voice(CREAK, 1.0f).voice(RAVEN.when(When.ALWAYS), 0.6f).voice(OWL.when(When.ALWAYS), 0.4f).voice(WHISPER, 0.3f)
                .voice(SNAKE.when(When.ALWAYS), 0.3f)
                .cave(CaveFlavor.FAE));
    }

    /** Was im Feenreich in der Luft liegt: am Tag Harfen und ferne Vögel, bei Nacht Grillen und ein Hauch Gesang. */
    private static void faeAir(Builder b, float volume) {
        b.everywhere("fae_air", volume, 0.1f, 0.0f, When.BY_DAY).everywhere("fae_night", volume, 0.1f, 0.0f, When.BY_NIGHT).cave(CaveFlavor.FAE);
    }

    // =====================================================================================
    // Der Abgrund
    // =====================================================================================

    /** Der Abgrund: Unter allem liegt das schiefe Dröhnen des Chaos, die Welt reißt weiter auf; je Biom klingt nach, woher seine Trümmer stammen. */
    private static void abyss() {
        put(AbyssBiomes.FRACTURED_LANDS, b -> b.everywhere("abyss_chaos", 0.65f, 0.6f)
                .wind("wind_howl", 0.35f)
                .voice(WORLD_TEAR, 0.5f).voice(ROCK_GRIND, 0.7f).voice(ROCKFALL, 0.4f).voice(PEBBLES_ANYWHERE, 0.5f).voice(SHARDS, 0.4f).voice(SHADOW_RAVEN, 0.3f).voice(REVERSE_SONG, 0.25f)
                .cave(CaveFlavor.VOID));
        put(AbyssBiomes.EMBER_FALLS, b -> b.everywhere("abyss_chaos", 0.52f, 0.5f)
                .everywhere("forge_air", 0.3f, 0.5f)
                .voice(WORLD_TEAR, 0.5f).voice(STEAM, 0.8f).voice(LAVA_GLUG, 1.2f).voice(BASALT, 0.7f).voice(RUMBLE, 0.6f).voice(NETHER_SCREAM, 0.3f)
                .cave(CaveFlavor.EMBER));
        put(AbyssBiomes.STAR_WRECK, b -> b.everywhere("abyss_chaos", 0.52f, 0.5f)
                .everywhere("void_crystal", 0.25f, 0.4f)
                .voice(WORLD_TEAR, 0.4f).voice(SHARDS, 0.9f).voice(CRYSTAL, 0.8f).voice(GLITCH, 0.4f).voice(STAR_SONG, 0.3f).voice(REVERSE_SONG, 0.3f)
                .cave(CaveFlavor.VOID));
        put(AbyssBiomes.SHADOW_CHASM, b -> b.everywhere("abyss_chaos", 0.45f, 0.5f)
                .everywhere("shadow_depths", 0.45f, 0.6f)
                .everywhere("whispers", 0.16f, 0.4f)
                .voice(WORLD_TEAR, 0.4f).voice(SHADOW_CALL, 0.4f).voice(SHADOW_OWL, 0.4f).voice(SOUL_VOICES, 0.6f).voice(WAIL, 0.5f).voice(WHISPER, 0.4f)
                .cave(CaveFlavor.SHADOW));
        put(AbyssBiomes.THE_SEAM, b -> b.everywhere("abyss_chaos", 0.9f, 0.7f)
                .everywhere("error_air", 0.15f, 0.3f)
                .voice(WORLD_TEAR, 0.9f).voice(ZAP, 0.8f).voice(GLITCH, 0.6f).voice(RUMBLE, 0.5f).voice(VOID_CHOIR, 0.25f).voice(STRINGS, 0.25f).voice(WHISPER, 0.4f)
                .cave(CaveFlavor.VOID));
    }

    // =====================================================================================
    // Das Urmeer
    // =====================================================================================

    /** Das Urmeer: Seewind, Wale, Delfine, Möwen am Tag; über den Gräben ruft etwas aus der Tiefe. */
    private static void urmeer() {
        put(UrmeerBiomes.DEEP, b -> {
            sea(b);
            b.voice(DOLPHINS, 0.4f).voice(WHALE_SONG, 0.5f).voice(WHALE_DEEP, 0.3f);
        });
        put(UrmeerBiomes.REEF, b -> {
            sea(b);
            b.instead(GULL, 0.7f).voice(DOLPHINS, 0.8f).voice(TURTLE, 0.3f).voice(BUBBLES, 0.6f).instead(FISH, 1.0f);
        });
        put(UrmeerBiomes.TRENCH, b -> {
            sea(b);
            b.without(GULL).without(GULL_PASS).wind("wind_howl", 0.3f).everywhere("deep_water", 0.45f, 0.5f).voice(WHALE_SONG.pitched(0.8f), 0.5f).voice(WHALE_DEEP, 0.4f)
                    .voice(WAIL, 0.3f).voice(RUMBLE, 0.2f);
        });
        put(UrmeerBiomes.ISLES, b -> b.wind("wind_sea", 0.6f)
                .wind("wind_howl", 0.35f)
                .air("gulls_far", 0.6f, When.SHORE)
                .voice(GULL, 1.0f).voice(GULL_PERCHED, 0.6f).voice(GULL_PASS, 0.4f).voice(SEALS, 0.3f).voice(PEBBLES, 0.6f).voice(THUNDER, 0.3f).voice(LAPPING, 0.8f)
                .voice(GROT_WAVE, 0.4f)
                .cave(CaveFlavor.SEA));
        put(UrmeerBiomes.KELP_FOREST, b -> {
            sea(b);
            b.voice(DOLPHINS, 0.6f).voice(SEALS, 0.2f).voice(WHALE_SONG, 0.3f).voice(PLOP, 0.6f);
        });
        put(UrmeerBiomes.CORAL_GARDEN, b -> {
            sea(b);
            b.instead(GULL, 0.5f).voice(DOLPHINS, 0.7f).voice(TURTLE, 0.4f).voice(BUBBLES, 0.8f).instead(FISH, 0.9f);
        });
        put(UrmeerBiomes.PEARL_GROUNDS, b -> {
            sea(b);
            b.voice(DOLPHINS, 0.6f).voice(WHALE_SONG, 0.35f).voice(CHIMES, 0.3f);
        });
        // (die Landschaften ganz unten hört nur, wer taucht: siehe underWater; hier steht, was ein Ohr an der Luft dort hörte – in einer Glocke zum Beispiel)
        put(UrmeerBiomes.HIGH_SEA, b -> {
            sea(b);
            b.without(GULL_PASS).voice(DOLPHINS, 0.3f).voice(WHALE_SONG, 0.7f).voice(WHALE_DEEP, 0.5f).voice(LEVIATHAN, 0.12f);
        });
        put(UrmeerBiomes.VENT_FIELDS, b -> b.everywhere("vent_field", 0.5f, 0.6f).voice(VENT_BURST, 0.8f).voice(DEEP_CRACK, 0.3f));
        put(UrmeerBiomes.BONE_FIELDS, b -> b.everywhere("bone_water", 0.5f, 0.6f).voice(BONE_KNOCK, 0.8f).voice(DEEP_HEART, 0.3f));
        put(UrmeerBiomes.LANTERN_GARDENS, b -> b.everywhere("lantern_water", 0.5f, 0.6f).voice(LANTERN_CHIME, 0.8f).voice(LEVIATHAN, 0.2f));
        put(UrmeerBiomes.CRYSTAL_CHASM, b -> b.everywhere("crystal_water", 0.5f, 0.6f).voice(CRYSTAL_SONG, 0.8f).voice(DEEP_CRACK, 0.4f));
        put(UrmeerBiomes.GLOW_DEPTHS, b -> {
            sea(b);
            b.without(GULL).without(GULL_PASS).everywhere("deep_water", 0.39f, 0.5f).voice(WHALE_SONG, 0.4f).voice(WHALE_DEEP, 0.5f).voice(WAIL, 0.25f).voice(CRYSTAL, 0.3f);
        });
    }

    // =====================================================================================
    // Unter Wasser (seit 2.0 Vorschau 8)
    // =====================================================================================

    /** Unter Wasser: oben hell und lebendig, unten dunkel und bedrohlich; jedes Gewässer anders. Regen, Boote, Riffe und Ruinen kommen von dort, wo sie sind. */
    private static void underWater() {
        under(Waters.SEA, b -> b.everywhere("under_sea", 0.72f, 1.0f)
                .voice(WHALE_SONG, 0.6f).voice(DOLPHIN_PASS, 0.35f).voice(FISH_PASS, 1.0f).voice(DIVE_BUBBLES, 1.0f));
        under(Waters.REEF, b -> b.everywhere("under_sea", 0.52f, 1.0f)
                .voice(DOLPHIN_PASS, 0.7f).voice(FISH_PASS, 2.4f).voice(DIVE_BUBBLES, 1.8f).voice(WHALE_SONG, 0.25f).voice(PEBBLE_ROLL, 0.4f));
        under(Waters.ICE, b -> b.everywhere("under_sea", 0.52f, 1.0f)
                .everywhere("ice_air", 0.4f, 1.0f)
                .voice(ICE_OVERHEAD, 1.6f).voice(ICE_SONG_OVERHEAD, 0.8f).voice(ICE_GROAN_OVERHEAD, 0.8f).voice(WHALE_SONG, 0.4f).voice(SEALS_ICE.at(Habitat.SURFACE, 20, 60), 0.2f)
                .voice(FISH_PASS, 0.5f));
        under(Waters.RIVER, b -> b.everywhere("river_under", 0.91f, 1.0f)
                .voice(PEBBLE_ROLL, 2.6f).voice(FISH_PASS, 1.0f).voice(DIVE_BUBBLES, 1.4f));
        under(Waters.SWAMP, b -> b.everywhere("swamp_under", 0.78f, 1.0f)
                .voice(MUD_BELOW, 2.4f).voice(GURGLE_BELOW, 0.8f).voice(FROGS_OVERHEAD, 0.9f).voice(DIVE_BUBBLES, 1.6f).voice(FISH_PASS, 0.4f));
        under(Waters.LAKE, b -> b.everywhere("under_sea", 0.45f, 1.0f)
                .voice(DIVE_BUBBLES, 1.2f).voice(FISH_PASS, 0.8f).voice(PEBBLE_ROLL, 0.5f).voice(DRIPS_OVERHEAD, 0.4f));
        under(Waters.CAVE, b -> b.everywhere("sunken_air", 0.72f, 1.0f)
                .voice(DRIPS_OVERHEAD, 2.6f).voice(GURGLE_BELOW, 1.0f).voice(PRESSURE, 0.8f).voice(DIVE_BUBBLES, 0.8f).voice(PEBBLE_ROLL, 0.5f));
        under(Waters.TWILIGHT, b -> b.everywhere("deep_pressure", 0.62f, 1.0f)
                .everywhere("under_sea", 0.30f, 1.0f)
                .voice(DEEP_GROAN, 1.0f).voice(LEVIATHAN, 0.5f).voice(LEVIATHAN_ANSWER, 0.35f).voice(WHALE_SONG.pitched(0.8f), 0.3f).voice(PRESSURE, 0.7f)
                .voice(FISH_PASS, 0.4f).voice(DIVE_BUBBLES, 0.5f).voice(DEEP_WHISPER, 0.15f));
        under(Waters.VENTS, b -> b.everywhere("vent_field", 0.78f, 1.0f)
                .everywhere("deep_pressure", 0.40f, 1.0f)
                .voice(VENT_BURST, 2.0f).voice(VENT_BUBBLES, 2.4f).voice(DEEP_CRACK, 0.8f).voice(DEEP_GROAN, 0.5f).voice(LEVIATHAN, 0.3f));
        under(Waters.BONES, b -> b.everywhere("bone_water", 0.72f, 1.0f)
                .everywhere("deep_pressure", 0.45f, 1.0f)
                .voice(BONE_KNOCK, 1.4f).voice(DEEP_WHISPER, 1.0f).voice(DEEP_HEART, 0.9f).voice(LEVIATHAN, 0.7f).voice(LEVIATHAN_ANSWER, 0.5f).voice(DEEP_GROAN, 0.4f));
        under(Waters.LANTERNS, b -> b.everywhere("lantern_water", 0.72f, 1.0f)
                .everywhere("deep_pressure", 0.30f, 1.0f)
                .voice(LANTERN_CHIME, 1.8f).voice(FISH_PASS, 0.9f).voice(DIVE_BUBBLES, 0.8f).voice(LEVIATHAN_ANSWER, 0.4f).voice(DEEP_GROAN, 0.3f));
        under(Waters.CRYSTALS, b -> b.everywhere("crystal_water", 0.72f, 1.0f)
                .everywhere("deep_pressure", 0.42f, 1.0f)
                .voice(CRYSTAL_SONG, 1.7f).voice(DEEP_CRACK, 1.2f).voice(DEEP_GROAN, 0.7f).voice(DEEP_WHISPER, 0.3f).voice(LEVIATHAN, 0.4f));
        under(Waters.DARK, b -> b.everywhere("shadow_depths", 0.65f, 1.0f)
                .everywhere("under_sea", 0.39f, 1.0f)
                .voice(WHALE_SONG.pitched(0.62f), 0.4f).voice(PRESSURE, 0.8f).voice(SOUL_VOICES, 0.4f).voice(SUNKEN_SONG, 0.4f));
    }

    private static void under(Waters water, Consumer<Builder> land) {
        UNDER.put(water, build(b -> {
            b.cave(CaveFlavor.NONE);
            land.accept(b);
        }));
    }

    /** Wie es in diesem Gewässer klingt. */
    public static AmbienceProfile under(Waters water) {
        return UNDER.get(water);
    }

    /** Was die Tiefe dazutut. */
    public static AmbienceProfile gloom() {
        return GLOOM;
    }

    // =====================================================================================
    // Orte mit eigenem Klang
    // =====================================================================================

    private static void landmarks() {
        PLACES.put(Landmark.FORTRESS, build(b -> b.everywhere("forge_air", 0.4f, 0.9f)
                .voice(CHAIN, 1.6f).voice(HAMMER, 0.5f).voice(NETHER_SCREAM, 0.4f).voice(BONES.at(Habitat.ANY, 8, 26), 0.5f).voice(STEAM.at(Habitat.ANY, 6, 24), 0.5f)
                .cave(CaveFlavor.NONE)));
        PLACES.put(Landmark.BASTION, build(b -> b.everywhere("forge_air", 0.3f, 0.9f)
                .voice(PIGLIN_DRUM, 1.1f).voice(PIGLIN_GRUNT, 1.6f).voice(CHAIN, 0.9f).voice(HAMMER, 0.7f)
                .cave(CaveFlavor.NONE)));
        PLACES.put(Landmark.END_CITY, build(b -> b.everywhere("purpur_hum", 0.5f, 1.0f)
                .voice(PURPUR_CHIME, 1.6f).voice(SHULKER_CLACK, 1.3f).voice(END_CHATTER, 0.2f)
                .cave(CaveFlavor.NONE)));
        // Riff und Ruine: Dort spielt es client/ambience/Diving genau an den Korallen und Mauern
        PLACES.put(Landmark.REEF, build(b -> b.voice(FISH_PASS, 1.0f).cave(CaveFlavor.NONE)));
        PLACES.put(Landmark.RUIN, build(b -> b.voice(GURGLE_BELOW, 0.4f).cave(CaveFlavor.NONE)));
    }

    /** Was dieser Ort zu seinem Biom dazutut. */
    public static AmbienceProfile place(Landmark mark) {
        return PLACES.get(mark);
    }

    // =====================================================================================
    // Das End und der Nether
    // =====================================================================================

    private static void end(Builder b) {
        b.everywhere("void_hum", 0.6f, 0.6f)
                .everywhere("void_wind", 0.5f, 0.15f)
                .voice(END_CALL, 0.7f).voice(END_CHATTER, 0.7f).voice(VOID_SONG, 0.3f).voice(STAR_SONG, 0.5f).voice(ROCK_GRIND, 0.9f)
                .cave(CaveFlavor.VOID);
    }

    private static void theEnd() {
        put(Biomes.THE_END, b -> {
            end(b);
            b.voice(DRAGON_FAR, 0.2f).voice(WAIL, 0.15f);
        });
        put(Biomes.END_HIGHLANDS, b -> {
            end(b);
            b.voice(CRYSTAL, 0.4f).voice(PURPUR_CHIME.at(Habitat.HORIZON, 24, 50), 0.25f);
        });
        put(Biomes.END_MIDLANDS, b -> {
            end(b);
            b.voice(PEBBLES_ANYWHERE, 0.4f).voice(SPARKLE, 0.4f);
        });
        put(Biomes.SMALL_END_ISLANDS, b -> {
            end(b);
            b.instead(ROCK_GRIND, 1.4f).instead(VOID_SONG, 0.6f).voice(ROCKFALL, 0.3f);
        });
        put(Biomes.END_BARRENS, b -> {
            end(b);
            b.instead(END_CALL, 0.45f).voice(WAIL, 0.3f).voice(PEBBLES_ANYWHERE, 0.5f);
        });
        put(EndRealms.ENDER_FOREST, b -> {
            end(b);
            b.voice(GROT_CREAK, 0.7f).voice(PALE_MOSS, 0.7f).voice(SHADOW_OWL, 0.4f).voice(WARPED_CREAK, 0.6f);
        });
        put(EndRealms.PEARL_GROVE, b -> {
            end(b);
            b.voice(CHIMES, 0.8f).voice(FAE_BIRD.pitched(0.75f), 0.5f).voice(SPARKLE, 0.8f);
        });
        put(EndRealms.CHORUS_THICKET, b -> {
            end(b);
            b.voice(CREAK.pitched(1.3f).at(Habitat.ANY, 6, 24), 0.8f).voice(BIG_WINGS_PASS, 0.3f).voice(PALE_MOSS, 0.5f);
        });
        put(EndRealms.STAR_QUARTZ_RIFTS, b -> {
            end(b);
            b.everywhere("void_crystal", 0.3f, 0.5f).voice(CRYSTAL, 1.2f).voice(AMETHYST, 0.5f).voice(SHARDS, 0.4f).instead(ROCK_GRIND, 0.7f);
        });
        put(EndRealms.ENDER_MUSHROOM_WOODS, b -> {
            end(b);
            b.voice(BOG_GROUND, 1.0f).voice(DRIP, 0.6f).voice(EYEBLOSSOM, 0.6f).voice(SPARKLE, 0.5f);
        });
    }

    /**
     * Der Nether: Minecrafts eigene Klangschleifen bleiben, stehen seit 2.0 aber ringsum in der Welt ({@code client/sound/OpenAir}); dazu kommen Stimmen
     * mit einem Ort und alles, was im Fels lebt ({@link CaveFlavor#NETHER}).
     */
    private static void theNether() {
        put(Biomes.NETHER_WASTES, b -> b.everywhere("earth_rumble", 0.35f, 1.0f)
                .voice(LAVA_GLUG, 1.4f).voice(NETHER_GROAN, 0.3f).voice(NETHER_SCREAM, 0.3f).voice(RUMBLE, 0.4f).voice(STEAM, 0.5f).voice(ROCKFALL, 0.2f)
                .cave(CaveFlavor.NETHER));
        put(Biomes.SOUL_SAND_VALLEY, b -> b.everywhere("soul_air", 0.55f, 1.0f)
                .voice(WAIL, 0.4f).voice(SOUL_WAIL, 0.5f).voice(SOUL_WHISPER, 1.0f).voice(BONES, 0.6f).voice(SAND.at(Habitat.ANY, 4, 18), 0.8f).voice(NETHER_GROAN, 0.2f)
                .cave(CaveFlavor.SOULS));
        put(Biomes.CRIMSON_FOREST, b -> b.everywhere("nest_air", 0.2f, 1.0f)
                .voice(GROT_CREAK, 0.8f).voice(NETHER_GROAN, 0.5f).voice(SCUTTLE, 0.7f).voice(UNDERGROWTH.at(Habitat.ANY, 6, 20), 0.6f).voice(LAVA_GLUG, 0.5f)
                .voice(FLY_PASS.when(When.ALWAYS), 0.5f)
                .cave(CaveFlavor.CRIMSON));
        put(Biomes.WARPED_FOREST, b -> b.everywhere("void_wind", 0.3f, 1.0f)
                .voice(END_CALL, 0.4f).voice(WARPED_CREAK, 0.8f).voice(GROT_CREAK, 0.4f).voice(BOG_GROUND, 0.6f).voice(VOID_SONG, 0.25f).voice(SPARKLE, 0.3f)
                .cave(CaveFlavor.WARPED));
        put(Biomes.BASALT_DELTAS, b -> b.wind("wind_rocks", 0.35f)
                .everywhere("earth_rumble", 0.4f, 1.0f)
                .voice(BASALT, 1.4f).voice(LAVA_GLUG, 1.4f).voice(STEAM, 1.0f).voice(RUMBLE, 0.6f).voice(NETHER_CRACK, 0.4f)
                .cave(CaveFlavor.DELTAS));
    }

    // =====================================================================================
    // Kampfdimensionen und Dungeons
    // =====================================================================================

    private static void dungeons() {
        // Die Welten der Dungeons: Was dort lebt, scharrt und tickt, steht in CaveFlavor; hier nur, was in der Luft liegt, und ein paar eigene Stimmen
        put(DungeonTheme.CRYPT.biome(), b -> b.everywhere("crypt_air", 0.5f, 1.0f)
                .voice(DRIP, 1.4f).voice(WAIL.at(Habitat.ANY, 16, 40), 0.2f).voice(BELL, 0.12f).cave(CaveFlavor.CRYPT));
        put(DungeonTheme.FORGE.biome(), b -> b.everywhere("forge_air", 0.5f, 1.0f)
                .voice(LAVA_GLUG, 1.4f).voice(BASALT, 0.4f).voice(RUMBLE, 0.4f).cave(CaveFlavor.FORGE));
        put(DungeonTheme.ICE.biome(), b -> b.everywhere("ice_air", 0.5f, 1.0f)
                .voice(ICE_CRACK.at(Habitat.ANY, 6, 24), 1.2f).voice(ICE_SONG.at(Habitat.ANY, 8, 28), 0.5f).cave(CaveFlavor.FROST));
        put(DungeonTheme.SUNKEN.biome(), b -> b.everywhere("sunken_air", 0.72f, 1.0f)
                .voice(DRIP, 1.4f).voice(GROT_WAVE, 1.0f).voice(WHALE, 0.15f).voice(GROT_CREAK, 0.3f).cave(CaveFlavor.SUNKEN));
        put(DungeonTheme.TOMB.biome(), b -> b.everywhere("tomb_air", 0.5f, 1.0f)
                .voice(SAND.at(Habitat.ANY, 4, 18), 1.6f).voice(WAIL.at(Habitat.ANY, 16, 40), 0.2f).cave(CaveFlavor.BURIED));
        put(DungeonTheme.NEST.biome(), b -> b.everywhere("nest_air", 0.5f, 1.0f)
                .voice(SCUTTLE, 1.4f).voice(DRIP, 0.8f).voice(GROT_CREAK, 0.4f).cave(CaveFlavor.WEBS));
        put(DungeonTheme.FUNGAL.biome(), b -> b.everywhere("fungal_air", 0.5f, 1.0f)
                .voice(BOG_GROUND, 0.8f).voice(SPARKLE, 0.5f).voice(TREE_FROG.when(When.ALWAYS).at(Habitat.ANY, 6, 20), 0.4f).cave(CaveFlavor.SPORES));
        put(DungeonTheme.CLOCKWORK.biome(), b -> b.everywhere("clock_air", 0.5f, 1.0f)
                .voice(CLOCK, 2.0f).voice(ROCK_GRIND, 0.4f).voice(BELL, 0.12f).cave(CaveFlavor.GEARS));
    }

    /** Die Kampfdimensionen: jede ganz eigen, aber leise – und je weniger Leben der Boss noch hat, desto wilder ({@code BiomeAmbience}). */
    private static void arenas() {
        put(ArcaneSphere.BIOME, b -> b.everywhere("void_crystal", 0.45f, 1.0f).everywhere("void_hum", 0.25f, 1.0f)
                .voice(SPARKLE, 0.8f).voice(CHIMES, 0.4f).voice(CRYSTAL, 0.8f).voice(AMETHYST, 0.4f).cave(CaveFlavor.NONE));
        put(MirrorRealm.BIOME, b -> b.everywhere("purpur_hum", 0.3f, 1.0f)
                .voice(SPARKLE, 0.5f).voice(CRYSTAL, 0.8f).voice(REVERSE_SONG, 0.5f).voice(CHIMES, 0.3f).cave(CaveFlavor.NONE));
        put(BossArenaKind.MYSTIK.biome(), b -> b.everywhere("fae_night", 0.5f, 1.0f).wind("wind_light", 0.3f)
                .voice(SPARKLE, 0.8f).voice(CHIMES, 0.5f).voice(FAE_SINGER.when(When.ALWAYS).at(Habitat.HORIZON, 20, 50), 0.8f).voice(FIREFLIES.when(When.ALWAYS), 0.6f).cave(CaveFlavor.NONE));
        put(BossArenaKind.MALLEUS.biome(), b -> b.everywhere("forge_air", 0.6f, 1.0f)
                .voice(LAVA_GLUG, 1.4f).voice(STEAM, 1.0f).voice(HAMMER, 0.7f).voice(CHAIN, 0.6f).voice(NETHER_CRACK, 0.6f).voice(EMBERS, 0.8f).cave(CaveFlavor.NONE));
        put(BossArenaKind.ASTERIA.biome(), b -> b.everywhere("void_stardust", 0.55f, 1.0f).everywhere("void_hum", 0.25f, 1.0f)
                .voice(STAR_SONG, 0.9f).voice(SPARKLE, 0.8f).voice(PURPUR_CHIME, 0.4f).cave(CaveFlavor.NONE));
        put(BossArenaKind.ANNI.biome(), b -> b.everywhere("error_air", 0.5f, 1.0f)
                .voice(GLITCH, 1.6f).voice(ZAP, 0.9f).voice(REVERSE_SONG, 0.3f).cave(CaveFlavor.NONE));
        put(BossArenaKind.KING.biome(), b -> b.everywhere("void_ruins", 0.55f, 1.0f).everywhere("void_hum", 0.25f, 1.0f)
                .voice(VOID_CHOIR, 0.6f).voice(ROCK_GRIND, 0.5f).voice(CHAIN.at(Habitat.HORIZON, 24, 50), 0.5f).voice(BELL, 0.3f).voice(WHISPER, 0.3f).cave(CaveFlavor.NONE));
        put(BossArenaKind.WORLD_EATER.biome(), b -> b.everywhere("maw_air", 0.6f, 1.0f).everywhere("abyss_chaos", 0.39f, 1.0f)
                .voice(WORLD_TEAR, 0.7f).voice(HEARTBEAT, 1.4f).voice(GIANT_BREATH, 0.5f).voice(ROCK_GRIND, 0.5f).cave(CaveFlavor.NONE));
        put(BossArenaKind.CREATOR.biome(), b -> b.everywhere("creation_air", 0.55f, 1.0f).wind("wind_light", 0.25f)
                .voice(VOID_CHOIR.pitched(1.25f), 0.5f).voice(STAR_SONG, 0.4f).voice(SPARKLE, 0.8f).voice(CHIMES, 0.6f).cave(CaveFlavor.NONE));
        // die Riesenwiese (2.0): Wer klein ist wie ein Käfer, hört alles tief und gewaltig – Hummeln brummen wie Motoren, Heuschrecken sägen wie Maschinen, und der Wind geht durch Halme,
        // die hoch sind wie Türme
        put(BossArenaKind.IRIDIA.biome(), b -> b.everywhere("wind_grass", 0.55f, 1.0f).everywhere("wind_leaves", 0.20f, 1.0f).everywhere("bees", 0.16f, 1.0f)
                .voice(GRASS_WIND.pitched(0.62f).at(Habitat.HORIZON, 14, 46), 2.4f)
                .voice(BUMBLEBEE_PASS.pitched(0.58f).when(When.ALWAYS).at(Habitat.SKY, 18, 40), 1.6f)
                .voice(BEE_PASS.pitched(0.62f).when(When.ALWAYS).at(Habitat.SKY, 18, 40), 1.0f)
                .voice(GRASSHOPPER.pitched(0.55f).when(When.ALWAYS).at(Habitat.HORIZON, 22, 52), 1.5f)
                .voice(BEETLE_PASS.pitched(0.6f).when(When.ALWAYS).at(Habitat.HORIZON, 20, 44), 0.6f)
                .voice(CHIMES.pitched(0.8f).at(Habitat.HORIZON, 18, 46), 0.4f).cave(CaveFlavor.NONE));
    }

    private static void fallbacks() {
        FALLBACKS.put("woodland", build(AmbienceProfiles::woodland));
        FALLBACKS.put("grassland", build(AmbienceProfiles::grassland));
        FALLBACKS.put("conifers", build(AmbienceProfiles::conifers));
        FALLBACKS.put("jungle", build(AmbienceProfiles::jungle));
        FALLBACKS.put("sea", build(AmbienceProfiles::sea));
        FALLBACKS.put("river", PROFILES.get(Biomes.RIVER));
        FALLBACKS.put("beach", PROFILES.get(Biomes.BEACH));
        FALLBACKS.put("peaks", build(AmbienceProfiles::peaks));
        FALLBACKS.put("dry", build(AmbienceProfiles::savanna));
        FALLBACKS.put("end", build(AmbienceProfiles::end));
        FALLBACKS.put("nether", PROFILES.get(Biomes.NETHER_WASTES));
    }
}
