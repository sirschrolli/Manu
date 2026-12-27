package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.season.Seasons;
import io.github.sirschrolli.kingdomsatwar.season.Thaw;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests zu den Wünschen für Version 1.1, was die Welt angeht: Tauwetter. Sie stellen den Tag der Jahreszeiten und laufen darum in einem
 * eigenen Durchgang.
 */
final class Fix11WeltGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> THAW =
            ModGameTests.TEST_FUNCTIONS.register("fix11_thaw", () -> Fix11WeltGameTests::thaw);

    private Fix11WeltGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(KingdomsAtWar.id("fix11_welt"));
        for (var test : List.of(THAW)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    private static Biome biome(ServerLevel level, ResourceKey<Biome> key) {
        return level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(key).value();
    }

    /** Lässt die Säulen von {@code size} mal {@code size} Blöcken einmal tauen, als läge dort {@code biome}. Gibt zurück, an wie vielen etwas geschmolzen ist. */
    private static int thaw(GameTestHelper helper, int size, boolean all, Biome biome) {
        int melted = 0;
        for (int x = 0; x < size; x++) {
            for (int z = 0; z < size; z++) {
                BlockPos at = helper.absolutePos(new BlockPos(x, 0, z));
                melted += Thaw.column(helper.getLevel(), helper.getLevel().getChunkAt(at), at.getX(), at.getZ(), all, biome) ? 1 : 0;
            }
        }
        return melted;
    }

    private static int count(GameTestHelper helper, int size, Block block) {
        int count = 0;
        for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, size - 1, 8, size - 1)) {
            count += helper.getBlockState(pos).is(block) ? 1 : 0;
        }
        return count;
    }

    /**
     * Ist der Winter vorbei, ist ein frisch geladenes Stück Land auf einen Schlag frei: hoher Schnee, Schnee unter Laub, der Teich – und das
     * Gras darunter ist wieder grün. Schneeblöcke, Packeis, Blaueis und ein gebauter Eisblock bleiben, im Winter und im ewigen Schnee bleibt
     * alles. Was beim Tauen schon geladen ist, schmilzt nach und nach, aber binnen zehn Minuten.
     */
    private static void thaw(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Biome plains = biome(level, Biomes.PLAINS);
        int size = 9;
        for (int x = 0; x < size; x++) {
            for (int z = 0; z < size; z++) {
                helper.setBlock(x, 0, z, Blocks.GRASS_BLOCK.defaultBlockState().setValue(BlockStateProperties.SNOWY, true));
                helper.setBlock(x, 1, z, Blocks.SNOW);
            }
        }
        helper.setBlock(1, 1, 1, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 8));
        // ein Teich, zugefroren und verschneit
        for (int x = 5; x < 8; x++) {
            helper.setBlock(x, 0, 5, Blocks.ICE);
        }
        // Schnee unter einem Baum
        helper.setBlock(3, 5, 3, Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
        // was bleibt: ein gebauter Eisblock und das Eis, das nie schmilzt
        for (Block block : List.of(Blocks.ICE, Blocks.PACKED_ICE, Blocks.BLUE_ICE, Blocks.SNOW_BLOCK)) {
            int x = 1 + List.of(Blocks.ICE, Blocks.PACKED_ICE, Blocks.BLUE_ICE, Blocks.SNOW_BLOCK).indexOf(block) * 2;
            helper.setBlock(x, 1, 7, Blocks.STONE);
            helper.setBlock(x, 2, 7, block);
        }
        int snow = count(helper, size, Blocks.SNOW);
        try {
            Seasons.test(Seasons.DAYS * 3 + 1);
            helper.assertTrue(thaw(helper, size, true, plains) == 0, "Im Winter taut es");
            Seasons.test(Seasons.DAYS * 4 + 1);
            helper.assertTrue(thaw(helper, size, true, biome(level, Biomes.SNOWY_PLAINS)) == 0, "Der ewige Schnee taut");
            helper.assertTrue(thaw(helper, size, true, biome(level, Biomes.DESERT)) == 0, "Es taut, wo es keine Jahreszeiten gibt");
            thaw(helper, size, true, plains);
            helper.assertTrue(count(helper, size, Blocks.SNOW) == 0, "Es liegt noch Schnee: " + count(helper, size, Blocks.SNOW) + " von " + snow);
            helper.assertTrue(count(helper, size, Blocks.WATER) == 3, "Der Teich ist nicht aufgetaut: " + count(helper, size, Blocks.WATER) + " von 3");
            helper.assertFalse(helper.getBlockState(new BlockPos(3, 0, 3)).getValue(BlockStateProperties.SNOWY), "Unter dem Baum ist das Gras noch verschneit");
            helper.assertFalse(helper.getBlockState(new BlockPos(1, 0, 1)).getValue(BlockStateProperties.SNOWY), "Das Gras ist noch verschneit");
            helper.assertTrue(count(helper, size, Blocks.ICE) == 1 && count(helper, size, Blocks.PACKED_ICE) == 1 && count(helper, size, Blocks.BLUE_ICE) == 1
                    && count(helper, size, Blocks.SNOW_BLOCK) == 1, "Gebautes Eis, Packeis, Blaueis oder ein Schneeblock ist geschmolzen");

            // nach und nach: alle zehn Sekunden kommt jede Säule einmal dran
            for (int x = 0; x < size; x++) {
                for (int z = 0; z < 5; z++) {
                    helper.setBlock(x, 1, z, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1 + x % 3));
                }
            }
            for (int i = 0; i < 6; i++) {
                thaw(helper, size, false, plains);
            }
            int left = count(helper, size, Blocks.SNOW);
            helper.assertTrue(left > 5 && left < 45, "Nach einer Minute liegen noch " + left + " von 45");
            for (int i = 6; i < 60; i++) {
                thaw(helper, size, false, plains);
            }
            left = count(helper, size, Blocks.SNOW);
            helper.assertTrue(left <= 4, "Nach zehn Minuten liegen noch " + left + " von 45");
        } finally {
            Seasons.reset();
        }
        for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, size - 1, 5, size - 1)) {
            helper.setBlock(pos, Blocks.AIR);
        }
        helper.succeed();
    }
}
