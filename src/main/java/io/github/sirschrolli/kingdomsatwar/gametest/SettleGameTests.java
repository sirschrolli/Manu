package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.worldgen.Settle;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests des Aufräumens nach dem Bauen (2.0, {@link Settle}): Auf einem Bauplatz hoch über der Arena (so groß wie sie) liegt, was ein Bauwerk haltlos zurücklassen kann – Gras auf Stein, Ranken in der Luft, Flechten mit einer leeren
 * Seite, Pilze auf Dielen und in der Sonne, Leitern ohne Wand, Laternen auf halben Stufen, schwebender Chorus – und daneben
 * dasselbe mit Halt. Nach dem Aufräumen ist nur noch das Haltlose fort.
 */
final class SettleGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");
    private static final List<DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>>> TESTS = new ArrayList<>();
    /** Ohne Nachbar-Updates setzen – wie die Weltgenerierung (sonst fiele das Haltlose schon beim Setzen ab). */
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    static {
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register("settle_plants", () -> SettleGameTests::plants));
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register("settle_mushrooms", () -> SettleGameTests::mushrooms));
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register("settle_hooks", () -> SettleGameTests::hooks));
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register("settle_chorus", () -> SettleGameTests::chorus));
    }

    private SettleGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : TESTS) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 100, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    /** Der Bauplatz: 9 × 9 Säulen über der Arena (für das Aufräumen ein „Chunk“ mit Rand und Nachbarn ringsum). */
    private static BoundingBox site(GameTestHelper helper, int height) {
        BlockPos o = helper.absolutePos(new BlockPos(0, height, 0));
        return new BoundingBox(o.getX(), o.getY() - 4, o.getZ(), o.getX() + 8, o.getY() + 12, o.getZ() + 8);
    }

    /** Ein Punkt auf dem Bauplatz: (x, dy, z) über der Ecke, dy = 0 ist die Bodenschicht. */
    private static BlockPos at(BoundingBox box, int x, int dy, int z) {
        return new BlockPos(box.minX() + x, box.minY() + 4 + dy, box.minZ() + z);
    }

    private static void set(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, FLAGS);
    }

    private static void set(ServerLevel level, BlockPos pos, Block block) {
        set(level, pos, block.defaultBlockState());
    }

    private static void clear(ServerLevel level, BoundingBox box) {
        for (BlockPos pos : BlockPos.betweenClosed(box.minX() - 2, box.minY(), box.minZ() - 2, box.maxX() + 2, box.maxY(), box.maxZ() + 2)) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
        }
    }

    private static boolean is(ServerLevel level, BlockPos pos, Block block) {
        return level.getBlockState(pos).is(block);
    }

    /** Gras auf Stein, Ranken in der Luft, eine Flechte mit einer leeren Seite, Schnee über Luft – und dasselbe mit Halt. */
    private static void plants(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BoundingBox box = site(helper, 40);
        try {
            set(level, at(box, 1, 0, 1), Blocks.STONE);
            set(level, at(box, 1, 1, 1), Blocks.SHORT_GRASS);
            set(level, at(box, 3, 0, 1), Blocks.GRASS_BLOCK);
            set(level, at(box, 3, 1, 1), Blocks.POPPY);
            // eine Ranke frei in der Luft und eine unter einem Stein
            for (int x : new int[] {5, 7}) {
                for (int dy = 3; dy <= 5; dy++) {
                    set(level, at(box, x, dy, 1), Blocks.CAVE_VINES_PLANT);
                }
                set(level, at(box, x, 2, 1), Blocks.CAVE_VINES);
            }
            set(level, at(box, 7, 6, 1), Blocks.STONE);
            // eine Flechte an einem Stein (Westen) und ins Leere (Osten)
            set(level, at(box, 1, 1, 4), Blocks.STONE);
            set(level, at(box, 2, 1, 4), Blocks.GLOW_LICHEN.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(Direction.WEST), true)
                    .setValue(MultifaceBlock.getFaceProperty(Direction.EAST), true));
            // Schnee über Luft und auf Stein
            set(level, at(box, 4, 4, 6), Blocks.SNOW);
            set(level, at(box, 6, 0, 6), Blocks.STONE);
            set(level, at(box, 6, 1, 6), Blocks.SNOW);

            Settle.run(level, box, box.minY(), box.maxY(), Set.of());

            helper.assertTrue(is(level, at(box, 1, 1, 1), Blocks.AIR), "Gras auf Stein steht noch");
            helper.assertTrue(is(level, at(box, 3, 1, 1), Blocks.POPPY), "Mohn auf Gras ist fort");
            for (int dy = 2; dy <= 5; dy++) {
                helper.assertTrue(is(level, at(box, 5, dy, 1), Blocks.AIR), "die freie Ranke hängt noch (Höhe " + dy + ")");
                helper.assertTrue(!is(level, at(box, 7, dy, 1), Blocks.AIR), "die Ranke unter dem Stein ist fort (Höhe " + dy + ")");
            }
            BlockState lichen = level.getBlockState(at(box, 2, 1, 4));
            helper.assertTrue(lichen.is(Blocks.GLOW_LICHEN) && MultifaceBlock.hasFace(lichen, Direction.WEST)
                    && !MultifaceBlock.hasFace(lichen, Direction.EAST), "Flechte: " + lichen);
            helper.assertTrue(is(level, at(box, 4, 4, 6), Blocks.AIR), "Schnee über Luft liegt noch");
            helper.assertTrue(is(level, at(box, 6, 1, 6), Blocks.SNOW), "Schnee auf Stein ist fort");
        } finally {
            clear(level, box);
        }
        helper.succeed();
    }

    /**
     * Pilze: auf Dielen im Dunkeln fort, auf Erde im Dunkeln bleibt er, auf Erde in der Sonne fort, auf Podsol in der Sonne
     * bleibt er, neben einer Laterne fort.
     */
    private static void mushrooms(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BoundingBox box = site(helper, 60);
        try {
            // ein Dach über dem dunklen Teil (x 0..6, ganz in z)
            for (int x = 0; x <= 6; x++) {
                for (int z = 0; z <= 8; z++) {
                    set(level, at(box, x, 3, z), Blocks.STONE);
                }
            }
            set(level, at(box, 2, 0, 1), Blocks.OAK_PLANKS);
            set(level, at(box, 2, 1, 1), Blocks.BROWN_MUSHROOM);
            set(level, at(box, 2, 0, 3), Blocks.DIRT);
            set(level, at(box, 2, 1, 3), Blocks.BROWN_MUSHROOM);
            set(level, at(box, 7, 0, 2), Blocks.DIRT);
            set(level, at(box, 7, 1, 2), Blocks.RED_MUSHROOM);
            set(level, at(box, 7, 0, 6), Blocks.PODZOL);
            set(level, at(box, 7, 1, 6), Blocks.RED_MUSHROOM);
            // im Dunkeln, aber neben einer Laterne
            set(level, at(box, 3, 0, 6), Blocks.DIRT);
            set(level, at(box, 3, 1, 6), Blocks.BROWN_MUSHROOM);
            set(level, at(box, 4, 0, 6), Blocks.STONE);
            set(level, at(box, 4, 1, 6), Blocks.LANTERN);

            Settle.run(level, box, box.minY(), box.maxY(), Set.of());

            helper.assertTrue(is(level, at(box, 2, 1, 1), Blocks.AIR), "Pilz auf Dielen steht noch");
            helper.assertTrue(is(level, at(box, 2, 1, 3), Blocks.BROWN_MUSHROOM), "Pilz auf Erde im Dunkeln ist fort");
            helper.assertTrue(is(level, at(box, 7, 1, 2), Blocks.AIR), "Pilz in der Sonne steht noch");
            helper.assertTrue(is(level, at(box, 7, 1, 6), Blocks.RED_MUSHROOM), "Pilz auf Podsol ist fort");
            helper.assertTrue(is(level, at(box, 3, 1, 6), Blocks.AIR), "Pilz neben der Laterne steht noch");
        } finally {
            clear(level, box);
        }
        helper.succeed();
    }

    /**
     * Was seitlich hängt oder steht: Einer Leiter ohne Wand wird die Wand ergänzt; eine Druse in der Luft, Kakao ohne Stamm
     * und eine Laterne auf einer halben Stufe fallen; eine Laterne an der Kette bleibt; die Flechte des Nachbarn, die an
     * einem Block dieses Bauplatzes hing, verliert ihren Halt – eine Flechte des Nachbarn an dessen eigenem Block nicht.
     */
    private static void hooks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BoundingBox box = site(helper, 80);
        try {
            // die Leiter blickt nach Süden, ihre Wand (Norden) fehlt; darüber steht die Wand aus Ziegeln
            set(level, at(box, 1, 2, 2), Blocks.BRICKS);
            set(level, at(box, 1, 1, 3), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
            set(level, at(box, 3, 1, 3), Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP));
            set(level, at(box, 5, 1, 3), Blocks.COCOA.defaultBlockState().setValue(CocoaBlock.FACING, Direction.NORTH));
            set(level, at(box, 7, 0, 3), Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
            set(level, at(box, 7, 1, 3), Blocks.LANTERN);
            set(level, at(box, 3, 4, 6), Blocks.STONE);
            set(level, at(box, 3, 3, 6), Blocks.IRON_CHAIN);
            set(level, at(box, 3, 2, 6), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            // beim westlichen Nachbarn (x = −1): eine Flechte am Rand dieses Bauplatzes (Osten, dort ist Luft) und eine an seinem
            // eigenen Block (Westen, x = −2, dort ist auch Luft – aber das gehört dem Nachbarn)
            set(level, at(box, -1, 1, 4), Blocks.GLOW_LICHEN.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(Direction.EAST), true));
            set(level, at(box, -1, 1, 6), Blocks.GLOW_LICHEN.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(Direction.WEST), true));

            Settle.run(level, box, box.minY(), box.maxY(), Set.of());

            helper.assertTrue(is(level, at(box, 1, 1, 3), Blocks.LADDER) && is(level, at(box, 1, 1, 2), Blocks.BRICKS),
                    "Leiter: " + level.getBlockState(at(box, 1, 1, 3)) + ", Wand: " + level.getBlockState(at(box, 1, 1, 2)));
            helper.assertTrue(is(level, at(box, 3, 1, 3), Blocks.AIR), "die Druse schwebt noch");
            helper.assertTrue(is(level, at(box, 5, 1, 3), Blocks.AIR), "Kakao ohne Stamm hängt noch");
            helper.assertTrue(is(level, at(box, 7, 1, 3), Blocks.AIR), "die Laterne auf der halben Stufe steht noch");
            helper.assertTrue(is(level, at(box, 3, 2, 6), Blocks.LANTERN), "die Laterne an der Kette ist fort");
            helper.assertTrue(is(level, at(box, -1, 1, 4), Blocks.AIR), "die Flechte am Rand des Bauplatzes hängt noch");
            helper.assertTrue(is(level, at(box, -1, 1, 6), Blocks.GLOW_LICHEN), "die Flechte des Nachbarn ist fort");
        } finally {
            clear(level, box);
        }
        helper.succeed();
    }

    /** Chorus: auf Endstein bleibt er, schwebend verschwindet das ganze Gewächs – außer das Bauwerk hat es selbst gepflanzt. */
    private static void chorus(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BoundingBox box = site(helper, 100);
        try {
            set(level, at(box, 1, 0, 4), Blocks.END_STONE);
            set(level, at(box, 1, 1, 4), Blocks.CHORUS_PLANT);
            set(level, at(box, 1, 2, 4), Blocks.CHORUS_PLANT);
            set(level, at(box, 1, 3, 4), Blocks.CHORUS_FLOWER);
            set(level, at(box, 4, 2, 4), Blocks.CHORUS_PLANT);
            set(level, at(box, 4, 3, 4), Blocks.CHORUS_PLANT);
            set(level, at(box, 5, 3, 4), Blocks.CHORUS_FLOWER);
            set(level, at(box, 7, 2, 4), Blocks.CHORUS_PLANT);
            set(level, at(box, 7, 3, 4), Blocks.CHORUS_FLOWER);

            Settle.run(level, box, box.minY(), box.maxY(), Set.of(at(box, 7, 2, 4)));

            helper.assertTrue(is(level, at(box, 1, 1, 4), Blocks.CHORUS_PLANT) && is(level, at(box, 1, 3, 4), Blocks.CHORUS_FLOWER),
                    "der Chorus auf Endstein ist fort");
            helper.assertTrue(is(level, at(box, 4, 2, 4), Blocks.AIR) && is(level, at(box, 4, 3, 4), Blocks.AIR)
                    && is(level, at(box, 5, 3, 4), Blocks.AIR), "der schwebende Chorus ist noch da");
            helper.assertTrue(is(level, at(box, 7, 2, 4), Blocks.CHORUS_PLANT) && is(level, at(box, 7, 3, 4), Blocks.CHORUS_FLOWER),
                    "der Chorus des Bauwerks ist fort");
        } finally {
            clear(level, box);
        }
        helper.succeed();
    }
}
