package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.season.Season;
import io.github.sirschrolli.kingdomsatwar.season.Seasons;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der Jahreszeiten (2.4.1): der Kalender, das Klima (Schnee in den gemäßigten Landschaften nur im Winter, nie auf dem Meer
 * und in der Wüste), die Farben (Herbstlaub, goldene Birken), die Felder (im Winter draußen die Hälfte) und das Tauwetter. Die
 * Tests stellen den Tag der Jahreszeiten und laufen darum in einem eigenen Durchgang.
 */
final class SeasonGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CALENDAR =
            ModGameTests.TEST_FUNCTIONS.register("season_calendar", () -> SeasonGameTests::calendar);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CLIMATE =
            ModGameTests.TEST_FUNCTIONS.register("season_climate", () -> SeasonGameTests::climate);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CROPS =
            ModGameTests.TEST_FUNCTIONS.register("season_crops", () -> SeasonGameTests::crops);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> THAW =
            ModGameTests.TEST_FUNCTIONS.register("season_thaw", () -> SeasonGameTests::thaw);

    private SeasonGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(KingdomsAtWar.id("seasons"));
        for (var test : List.of(CALENDAR, CLIMATE, CROPS, THAW)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    /** Vier gleich lange Jahreszeiten, mit dem Frühling am ersten Tag; danach von vorn. */
    private static void calendar(GameTestHelper helper) {
        Season[] expected = {Season.SPRING, Season.SUMMER, Season.AUTUMN, Season.WINTER};
        for (long day = 0; day < Seasons.days() * 12; day++) {
            Season season = Seasons.of(day);
            helper.assertTrue(season == expected[(int) (day / Seasons.days()) % 4], "Tag " + day + ": " + season);
            helper.assertTrue(Seasons.dayOf(day) == day % Seasons.days(), "Tag " + day + " der Jahreszeit");
        }
        helper.assertTrue(Seasons.of(-1) == Season.WINTER, "Vor dem ersten Tag ist Winter");
        helper.assertTrue(Season.byCommand("herbst") == Season.AUTUMN && Season.byCommand("fruehling") == Season.SPRING
                && Season.byCommand("WINTER") == Season.WINTER && Season.byCommand("mai") == null, "Die Namen im Befehl");
        helper.assertTrue(Season.WINTER.next() == Season.SPRING && Season.SPRING.previous() == Season.WINTER, "Der Kreislauf");
        helper.succeed();
    }

    private static Biome biome(ServerLevel level, ResourceKey<Biome> key) {
        return level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(key).value();
    }

    /**
     * Im Winter schneit es auf der Ebene, im Wald und am Fluss statt zu regnen – im Sommer nicht; auf dem Meer, im Dschungel und in
     * der Wüste nie; in der verschneiten Ebene immer. Im Herbst schneit es schon in der Taiga. Das Laub ist im Herbst rot bis
     * golden, im Sommer grün; die Birken sind im Herbst golden.
     */
    private static void climate(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int sea = level.getSeaLevel();
        BlockPos at = new BlockPos(0, sea + 1, 0);
        Biome plains = biome(level, Biomes.PLAINS);
        Biome forest = biome(level, Biomes.FOREST);
        Biome river = biome(level, Biomes.RIVER);
        Biome taiga = biome(level, Biomes.TAIGA);
        Biome ocean = biome(level, Biomes.OCEAN);
        Biome jungle = biome(level, Biomes.JUNGLE);
        Biome desert = biome(level, Biomes.DESERT);
        Biome snowy = biome(level, Biomes.SNOWY_PLAINS);
        Biome coral = level.registryAccess().lookupOrThrow(Registries.BIOME)
                .getOrThrow(ResourceKey.create(Registries.BIOME, KingdomsAtWar.id("coral_coast"))).value();
        try {
            Seasons.test(Seasons.days() * 3 + 2);
            helper.assertTrue(Seasons.climate() == Season.WINTER, "Kein Winter");
            helper.assertTrue(plains.coldEnoughToSnow(at, sea) && forest.coldEnoughToSnow(at, sea) && river.coldEnoughToSnow(at, sea),
                    "Im Winter schneit es nicht auf Ebene, Wald und Fluss");
            helper.assertFalse(ocean.coldEnoughToSnow(at, sea) || jungle.coldEnoughToSnow(at, sea) || desert.coldEnoughToSnow(at, sea)
                    || coral.coldEnoughToSnow(at, sea), "Im Winter schneit es auf dem Meer, im Dschungel, in der Wüste oder an der Korallenküste");
            Seasons.test(Seasons.days() + Seasons.turnDays());
            helper.assertFalse(plains.coldEnoughToSnow(at, sea) || forest.coldEnoughToSnow(at, sea) || taiga.coldEnoughToSnow(at, sea),
                    "Im Sommer schneit es");
            helper.assertTrue(snowy.coldEnoughToSnow(at, sea), "In der verschneiten Ebene taut es im Sommer");
            int summer = forest.getFoliageColor();
            int jungleSummer = jungle.getFoliageColor();
            Seasons.test(Seasons.days() * 2 + Seasons.turnDays());
            helper.assertTrue(taiga.coldEnoughToSnow(at, sea) && !plains.coldEnoughToSnow(at, sea), "Im Herbst schneit es nicht (nur) in der Taiga");
            int autumn = forest.getFoliageColor();
            helper.assertTrue(red(autumn) > green(autumn) && red(autumn) > red(summer) + 60, String.format("Das Herbstlaub ist nicht bunt: %06X (Sommer %06X)",
                    autumn & 0xFFFFFF, summer & 0xFFFFFF));
            helper.assertTrue(jungle.getFoliageColor() == jungleSummer, "Der Dschungel färbt sich");
            int birch = Seasons.birch(-8345771);
            helper.assertTrue(red(birch) > green(birch) - 20 && red(birch) > red(-8345771) + 60, String.format("Die Birken sind im Herbst nicht golden: %06X",
                    birch & 0xFFFFFF));
            // in den ersten Tagen färbt es sich nach und nach
            Seasons.test(Seasons.days() * 2);
            int early = forest.getFoliageColor();
            helper.assertTrue(red(early) > red(summer) && red(early) < red(autumn), "Das Laub färbt sich nicht nach und nach");
        } finally {
            Seasons.reset();
        }
        helper.assertFalse(plains.coldEnoughToSnow(at, sea), "Nach dem Test bleibt es kalt");
        helper.succeed();
    }

    private static int red(int color) {
        return color >> 16 & 0xFF;
    }

    private static int green(int color) {
        return color >> 8 & 0xFF;
    }

    /** Im Winter wächst draußen die Hälfte, unter Dach alles; im Frühling etwas mehr, im Sommer wie immer. */
    private static void crops(GameTestHelper helper) {
        RandomSource random = RandomSource.create(42L);
        int n = 4000;
        int stopped = 0;
        int indoors = 0;
        int spring = 0;
        int summer = 0;
        for (int i = 0; i < n; i++) {
            if (Seasons.growth(Season.WINTER, true, random) == CropGrowEvent.Pre.Result.DO_NOT_GROW) {
                stopped++;
            }
            if (Seasons.growth(Season.WINTER, false, random) != CropGrowEvent.Pre.Result.DEFAULT) {
                indoors++;
            }
            if (Seasons.growth(Season.SPRING, true, random) == CropGrowEvent.Pre.Result.GROW) {
                spring++;
            }
            if (Seasons.growth(Season.SUMMER, true, random) != CropGrowEvent.Pre.Result.DEFAULT) {
                summer++;
            }
        }
        helper.assertTrue(Math.abs(stopped / (double) n - 0.5) < 0.05, "Im Winter wächst draußen nicht die Hälfte: " + stopped);
        helper.assertTrue(indoors == 0, "Unter Dach wächst im Winter weniger");
        helper.assertTrue(spring > n * 0.02 && spring < n * 0.07, "Im Frühling wächst es nicht etwas schneller: " + spring);
        helper.assertTrue(summer == 0, "Im Sommer wächst es anders");
        helper.succeed();
    }

    /** Schmilzt an dieser Stelle etwas, wenn sie (bis es so weit ist) oft genug an die Reihe kommt? */
    private static boolean melts(ServerLevel level, BlockPos top, Biome biome) {
        for (int i = 0; i < 400; i++) {
            if (io.github.sirschrolli.kingdomsatwar.season.Thaw.spot(level, level.getChunkAt(top), top, false, biome)) {
                return true;
            }
        }
        return false;
    }

    /** Im Frühling schmilzt Schnee Schicht um Schicht und Eis wird wieder Wasser; im Winter nicht. */
    private static void thaw(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
            }
        }
        helper.setBlock(2, 1, 2, Blocks.STONE);
        helper.setBlock(2, 2, 2, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 2));
        // gefrorenes Wasser liegt in einer Mulde (ein Eisblock, der frei steht, ist gebaut und bleibt)
        for (BlockPos pos : BlockPos.betweenClosed(5, 1, 5, 7, 1, 7)) {
            helper.setBlock(pos, pos.getX() == 6 && pos.getZ() == 6 ? Blocks.ICE : Blocks.STONE);
        }
        BlockPos snow = helper.absolutePos(new BlockPos(2, 2, 2));
        BlockPos above = helper.absolutePos(new BlockPos(6, 2, 6));
        // die Testwelt ist Wüste (dort taut nichts, es friert ja auch nichts) – getaut wird wie auf der Ebene
        Biome plains = biome(level, Biomes.PLAINS);
        Biome desert = biome(level, Biomes.DESERT);
        try {
            Seasons.test(Seasons.days() * 3 + 1);
            helper.assertFalse(melts(level, snow, plains) || melts(level, above, plains), "Im Winter taut es");
            Seasons.test(Seasons.days() * 4 + 1);
            helper.assertFalse(melts(level, snow, desert), "In der Wüste (ohne Jahreszeiten) taut es");
            helper.assertTrue(melts(level, snow, plains), "Der Schnee schmilzt nicht");
            helper.assertTrue(level.getBlockState(snow).is(Blocks.SNOW) && level.getBlockState(snow).getValue(SnowLayerBlock.LAYERS) == 1,
                    "Der Schnee schmilzt nicht Schicht um Schicht");
            melts(level, snow, plains);
            helper.assertTrue(level.getBlockState(snow).isAir(), "Die letzte Schicht bleibt liegen");
            helper.assertTrue(melts(level, above, plains), "Das Eis schmilzt nicht");
            helper.assertTrue(level.getFluidState(above.below()).isSource(), "Aus dem Eis wird kein Wasser");
        } finally {
            Seasons.reset();
        }
        for (int x = 0; x < 9; x++) {
            for (int y = 1; y < 4; y++) {
                for (int z = 0; z < 9; z++) {
                    helper.setBlock(x, y, z, Blocks.AIR);
                }
            }
        }
        helper.succeed();
    }
}
