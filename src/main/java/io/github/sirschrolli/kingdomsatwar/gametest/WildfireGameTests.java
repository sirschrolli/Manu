package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.Wildfire;
import io.github.sirschrolli.kingdomsatwar.season.Season;
import io.github.sirschrolli.kingdomsatwar.season.Seasons;
import io.github.sirschrolli.kingdomsatwar.wildfire.BurntSoilBlock;
import io.github.sirschrolli.kingdomsatwar.wildfire.ForestFires;
import io.github.sirschrolli.kingdomsatwar.wildfire.WildfireBlock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests des Waldbrands (3.7.4): was brennt (gewachsenes Laub, Stämme, Unterholz – nicht gesetztes Laub, kein Gebautes und nichts in seiner
 * Nähe), die Hitzetage (nur im Sommer, etwa zwei je Sommer, fest nach dem Samen), der Blitz (in einen Wipfel: es brennt; in Stein: nicht),
 * das Löschen (ausschlagen und Wasser zählen für die Brandwache), der Brandboden (Weidenröschen, dann wieder Gras) – und ein ganzer Wald,
 * fern der anderen Tests gebaut: Er brennt, Stämme verkohlen, der Boden verbrennt, aber das Haus darin, die Hecke davor und der Baum
 * außerhalb des Brandes bleiben, und gewöhnliches Feuer entsteht nirgends.
 */
final class WildfireGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FUEL =
            ModGameTests.TEST_FUNCTIONS.register("wildfire_fuel", () -> WildfireGameTests::fuel);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HEAT =
            ModGameTests.TEST_FUNCTIONS.register("wildfire_heat_days", () -> WildfireGameTests::heat);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STRIKE =
            ModGameTests.TEST_FUNCTIONS.register("wildfire_strike", () -> WildfireGameTests::strike);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DOUSE =
            ModGameTests.TEST_FUNCTIONS.register("wildfire_douse", () -> WildfireGameTests::douse);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REGROWTH =
            ModGameTests.TEST_FUNCTIONS.register("wildfire_regrowth", () -> WildfireGameTests::regrowth);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FOREST =
            ModGameTests.TEST_FUNCTIONS.register("wildfire_forest", () -> WildfireGameTests::forest);

    private WildfireGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(FUEL, HEAT, STRIKE, DOUSE, REGROWTH)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
        event.registerTest(FOREST.getId(), new FunctionGameTestInstance(FOREST.key(),
                new TestData<>(environment, Level.OVERWORLD, ARENA, 400, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static BlockState leaves(boolean persistent) {
        return Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, persistent).setValue(LeavesBlock.DISTANCE, 1);
    }

    /** Eine Eiche: ein Stamm, oben eine Krone aus gewachsenem Laub (zwei Ringe, darüber ein kleiner). */
    private static void oak(ServerLevel level, BlockPos base, int height) {
        for (int y = 0; y < height; y++) {
            level.setBlock(base.above(y), Blocks.OAK_LOG.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        for (int y = height - 2; y <= height; y++) {
            int r = y == height ? 1 : 2;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.abs(dx) == r && Math.abs(dz) == r && r > 1) {
                        continue;
                    }
                    BlockPos p = base.offset(dx, y, dz);
                    if (level.getBlockState(p).isAir()) {
                        level.setBlock(p, leaves(false), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    private static void leave(ServerPlayer player) {
        if (player.level().getServer().getPlayerList().getPlayer(player.getUUID()) != null) {
            player.level().getServer().getPlayerList().remove(player);
        }
    }

    private static boolean done(ServerPlayer player, String path) {
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(KingdomsAtWar.id(path));
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    // =====================================================================================

    /**
     * Was brennt: gewachsenes Laub, Unterholz und der Stamm eines Baums (auf Gras, oder ein Ast neben Laub) – gesetztes Laub nicht, ein
     * Stamm auf Stein ohne Laub nicht, und nichts, wo Bretter in der Nähe sind.
     */
    private static void fuel(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
            }
        }
        helper.setBlock(1, 0, 1, Blocks.GRASS_BLOCK);
        helper.setBlock(1, 1, 1, Blocks.OAK_LOG);                 // ein Stamm auf Gras
        helper.setBlock(1, 1, 4, Blocks.OAK_LOG);                 // ein Pfosten auf Stein
        helper.setBlock(1, 2, 7, Blocks.OAK_LOG);                 // ein Ast …
        helper.setBlock(1, 3, 7, leaves(false));                  // … mit Laub daran
        helper.setBlock(3, 1, 1, leaves(false));
        helper.setBlock(3, 1, 4, leaves(true));
        helper.setBlock(3, 1, 7, Blocks.SHORT_GRASS);
        ForestFires.forgetShelter();
        List<String> problems = new ArrayList<>();
        java.util.function.BiConsumer<BlockPos, Boolean> expect = (rel, burns) -> {
            BlockPos abs = helper.absolutePos(rel);
            if (ForestFires.fuel(level, abs, level.getBlockState(abs)) != burns) {
                problems.add(level.getBlockState(abs).getBlock() + (burns ? " brennt nicht" : " brennt"));
            }
        };
        // (ohne Bretter in der Nähe)
        expect.accept(new BlockPos(1, 1, 1), true);
        expect.accept(new BlockPos(1, 1, 4), false);
        expect.accept(new BlockPos(1, 2, 7), true);
        expect.accept(new BlockPos(3, 1, 1), true);
        expect.accept(new BlockPos(3, 1, 4), false);
        expect.accept(new BlockPos(3, 1, 7), true);
        helper.assertTrue(problems.isEmpty(), "Was brennt: " + problems);
        helper.assertTrue(ForestFires.burnable(Blocks.OAK_LEAVES.defaultBlockState()) && !ForestFires.burnable(Blocks.OAK_PLANKS.defaultBlockState())
                && !ForestFires.burnable(Blocks.STONE.defaultBlockState()), "Was ein Feuer zeichnet");
        helper.assertTrue(Wildfire.WILDFIRE.get().defaultBlockState().is(net.minecraft.tags.BlockTags.FIRE), "Das Waldfeuer ist kein Feuer");
        // ein Haus schützt, was um es herum wächst: neben Brettern brennt nichts (danach neu nachsehen – vorhin war hier noch nichts gebaut)
        helper.setBlock(6, 1, 6, Blocks.OAK_PLANKS);
        helper.setBlock(7, 1, 4, leaves(false));
        ForestFires.forgetShelter();
        BlockPos leaf = helper.absolutePos(new BlockPos(7, 1, 4));
        helper.assertTrue(ForestFires.sheltered(level, leaf) && !ForestFires.fuel(level, leaf, level.getBlockState(leaf)), "Laub neben Brettern brennt");
        helper.succeed();
    }

    /** Hitzetage: nur im Sommer, im Schnitt jeder vierte Sommertag, fast jeden Sommer mindestens einer; derselbe Samen gibt dieselben Tage. */
    private static void heat(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        int summers = 0;
        int days = 0;
        int withHeat = 0;
        for (long seed : new long[] {1L, 42L, -7L, helper.getLevel().getSeed()}) {
            for (long year = 0; year < 40; year++) {
                int count = 0;
                for (long day = year * 4L * Seasons.days(); day < (year + 1) * 4L * Seasons.days(); day++) {
                    boolean hot = ForestFires.heatDay(seed, day);
                    if (hot != ForestFires.heatDay(seed, day)) {
                        problems.add("Tag " + day + " ist nicht immer gleich");
                    }
                    if (hot && Seasons.of(day) != Season.SUMMER) {
                        problems.add("Hitzetag im " + Seasons.of(day) + " (Tag " + day + ")");
                    }
                    if (hot) {
                        count++;
                    }
                }
                summers++;
                days += count;
                if (count > 0) {
                    withHeat++;
                }
            }
        }
        double average = days / (double) summers;
        helper.assertTrue(problems.isEmpty(), "Hitzetage: " + problems.subList(0, Math.min(3, problems.size())));
        helper.assertTrue(average > Seasons.days() * 0.18 && average < Seasons.days() * 0.32, "Im Schnitt " + average + " Hitzetage je Sommer");
        helper.assertTrue(withHeat > summers * 0.75, "Nur " + withHeat + " von " + summers + " Sommern mit Hitzetag");
        int same = 0;
        for (long day = 0; day < 400; day++) {
            if (ForestFires.heatDay(3L, day) == ForestFires.heatDay(4L, day)) {
                same++;
            }
        }
        helper.assertTrue(same < 400, "Zwei Welten, dieselben Hitzetage");
        // auf dem Testserver keine Jahreszeiten – also kein Hitzegewitter von selbst
        helper.assertFalse(ForestFires.storming(helper.getLevel()), "Ein Hitzegewitter auf dem Testserver");
        helper.succeed();
    }

    /** Der Blitz: in einen Wipfel – es brennt, ein Brand beginnt; in Stein – nichts brennt. */
    private static void strike(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
            }
        }
        helper.setBlock(4, 0, 4, Blocks.GRASS_BLOCK);
        oak(level, helper.absolutePos(new BlockPos(4, 1, 4)), 3);
        BlockPos top = helper.absolutePos(new BlockPos(4, 4, 4));
        ForestFires.forgetShelter();
        helper.assertTrue(ForestFires.leaves(level.getBlockState(top)), "Kein Wipfel: " + level.getBlockState(top));
        ForestFires.strikeAt(level, top);
        try {
            helper.assertTrue(level.getBlockState(top.above()).is(Wildfire.WILDFIRE.get()), "Der Wipfel brennt nicht: " + level.getBlockState(top.above()));
            helper.assertTrue(ForestFires.covered(level, top.above()), "Kein Brand um den Einschlag");
            helper.assertFalse(level.getBlockState(top.above()).is(Blocks.FIRE), "Gewöhnliches Feuer");
            BlockPos stone = helper.absolutePos(new BlockPos(1, 0, 1));
            ForestFires.strikeAt(level, stone);
            helper.assertTrue(level.getBlockState(stone.above()).isAir(), "Stein brennt: " + level.getBlockState(stone.above()));
        } finally {
            level.setBlock(top.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            ForestFires.forget(top);
        }
        helper.succeed();
    }

    /** Löschen: neunzehn Flammen ausgeschlagen und eine mit Wasser – das ist die Brandwache. */
    private static void douse(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
            }
        }
        ServerPlayer player = BiomeBeastGameTests.survivor(helper, new BlockPos(2, 1, 2), 0.0f);
        helper.runAfterDelay(2, () -> {
            try {
                WildfireBlock fire = Wildfire.WILDFIRE.get();
                BlockPos at = helper.absolutePos(new BlockPos(5, 1, 5));
                level.setBlock(at, fire.defaultBlockState(), Block.UPDATE_ALL);
                helper.assertTrue(level.getBlockState(at).is(fire), "Die Flamme hält nicht auf Stein");
                for (int k = 0; k < ForestFires.FIREFIGHTER - 1; k++) {
                    fire.playerWillDestroy(level, at, level.getBlockState(at), player);
                }
                helper.assertFalse(done(player, "adventure/firefighter"), "Brandwache schon nach neunzehn");
                level.setBlock(at, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
                helper.assertTrue(done(player, "adventure/firefighter"), "Wasser zählt nicht für die Brandwache");
                level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                helper.succeed();
            } finally {
                leave(player);
            }
        });
    }

    /** Der Brandboden erholt sich: Weidenröschen blühen darauf, dann wird er wieder zu Gras; unter einer Flamme geschieht nichts. */
    private static void regrowth(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
            }
        }
        List<BlockPos> soil = new ArrayList<>();
        for (int x = 1; x <= 3; x++) {
            for (int z = 1; z <= 3; z++) {
                helper.setBlock(x, 1, z, Wildfire.BURNT_SOIL.get());
                soil.add(helper.absolutePos(new BlockPos(x, 1, z)));
            }
        }
        // einer brennt noch
        helper.setBlock(6, 1, 6, Wildfire.BURNT_SOIL.get());
        helper.setBlock(6, 2, 6, Wildfire.WILDFIRE.get());
        BlockPos burning = helper.absolutePos(new BlockPos(6, 1, 6));
        RandomSource random = RandomSource.create(5L);
        boolean bloomed = false;
        for (int round = 0; round < 400; round++) {
            for (BlockPos p : soil) {
                if (level.getBlockState(p).is(Wildfire.BURNT_SOIL.get())) {
                    BurntSoilBlock.regrow(level, p, random);
                }
                bloomed |= level.getBlockState(p.above()).is(ModBlocks.FIREWEED.get());
            }
            BurntSoilBlock.regrow(level, burning, random);
        }
        int grass = 0;
        for (BlockPos p : soil) {
            if (level.getBlockState(p).is(Blocks.GRASS_BLOCK)) {
                grass++;
            }
        }
        helper.assertTrue(bloomed, "Kein Weidenröschen auf dem Brandboden");
        helper.assertTrue(grass >= 5, "Nur " + grass + " von 9 wieder Gras");
        helper.assertTrue(level.getBlockState(burning).is(Wildfire.BURNT_SOIL.get()) && level.getBlockState(burning.above()).is(Wildfire.WILDFIRE.get()),
                "Unter der Flamme wächst etwas: " + level.getBlockState(burning.above()));
        // auf Brandboden hält das Weidenröschen (er zählt als Erde)
        helper.setBlock(6, 1, 2, Wildfire.BURNT_SOIL.get());
        helper.assertTrue(ModBlocks.FIREWEED.get().defaultBlockState().canSurvive(level, helper.absolutePos(new BlockPos(6, 2, 2))),
                "Das Weidenröschen hält nicht auf Brandboden");
        level.setBlock(burning.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        helper.succeed();
    }

    /**
     * Ein Wald fern der anderen Tests: neun Eichen auf einer Wiese mit Unterholz, nah daran ein Haus aus Brettern (mit einem Eckpfosten aus
     * Stamm, Fenster und Dach) und eine gesetzte Hecke, weit draußen eine einzelne Eiche. Der Blitz fährt in den mittleren Baum; das Feuer
     * läuft (viele Schritte auf einmal): Das Laub verbrennt, Stämme verkohlen, der Boden wird zu Brandboden – das Haus, die Hecke und der
     * Baum außerhalb des Brandes bleiben, gewöhnliches Feuer gibt es nirgends, und der Zeuge am Rand hat den Erfolg.
     */
    private static void forest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos o = new BlockPos(96_000, 120, -96_000);
        int reach = 46;
        List<long[]> forced = new ArrayList<>();
        for (int cx = (o.getX() - reach - 8) >> 4; cx <= (o.getX() + reach + 8) >> 4; cx++) {
            for (int cz = (o.getZ() - reach - 8) >> 4; cz <= (o.getZ() + reach + 8) >> 4; cz++) {
                if (level.setChunkForced(cx, cz, true)) {
                    forced.add(new long[] {cx, cz});
                }
                level.getChunk(cx, cz);
            }
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                for (int dy = -3; dy <= 12; dy++) {
                    pos.set(o.getX() + dx, o.getY() + dy, o.getZ() + dz);
                    level.setBlock(pos, dy >= 0 ? Blocks.AIR.defaultBlockState() : dy == -1 ? Blocks.GRASS_BLOCK.defaultBlockState()
                            : Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
                // Unterholz: ums Wäldchen dicht, sonst nur ein Streifen nach Osten (fern vom Haus, zum einzelnen Baum hin)
                boolean grove = Math.abs(dx) <= 13 && Math.abs(dz) <= 13;
                boolean strip = dx > 0 && dz >= 4 && dz <= 8;
                if ((grove || strip) && Math.floorMod(dx * 5 + dz * 7, 3) != 0) {
                    level.setBlock(new BlockPos(o.getX() + dx, o.getY(), o.getZ() + dz), Blocks.SHORT_GRASS.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                oak(level, o.offset(i * 7, 0, j * 7), 5);
            }
        }
        BlockPos far = o.offset(38, 0, 6);
        oak(level, far, 5);
        // das Haus (Bretter, ein Eckpfosten aus Stamm, Fenster, Dach) und davor eine gesetzte Hecke
        Map<BlockPos, BlockState> house = new HashMap<>();
        for (int x = 16; x <= 20; x++) {
            for (int z = -10; z <= -6; z++) {
                for (int y = 0; y <= 3; y++) {
                    boolean wall = x == 16 || x == 20 || z == -10 || z == -6;
                    BlockState state = y == 3 ? Blocks.OAK_PLANKS.defaultBlockState()
                            : x == 16 && z == -10 ? Blocks.OAK_LOG.defaultBlockState()
                            : wall && y == 1 && x == 20 && z == -8 ? Blocks.GLASS.defaultBlockState()
                            : wall ? Blocks.OAK_PLANKS.defaultBlockState() : Blocks.AIR.defaultBlockState();
                    BlockPos p = o.offset(x, y, z);
                    level.setBlock(p, state, Block.UPDATE_CLIENTS);
                    house.put(p, state);
                }
            }
        }
        for (int z = -9; z <= -7; z++) {
            BlockPos p = o.offset(14, 0, z);
            level.setBlock(p, leaves(true), Block.UPDATE_CLIENTS);
            house.put(p, leaves(true));
        }
        ForestFires.forgetShelter();
        int leavesBefore = count(level, o, 13, Blocks.OAK_LEAVES);
        int logsBefore = count(level, o, 13, Blocks.OAK_LOG);
        // der Zeuge am Rand der Wiese (unverwundbar)
        ServerPlayer witness = helper.makeMockServerPlayerInLevel();
        witness.setPermanentlyInvulnerable(true);
        witness.teleportTo(level, o.getX() + 0.5, o.getY(), o.getZ() - 40.5, java.util.Set.of(), 0.0f, 0.0f, true);
        BlockPos crown = o.offset(0, 5, 0);
        List<String> problems = new ArrayList<>();
        BoundingBox site = new BoundingBox(o.getX() - reach, o.getY() - 4, o.getZ() - reach, o.getX() + reach, o.getY() + 14, o.getZ() + reach);
        RandomSource random = RandomSource.create(42L);
        if (!ForestFires.leaves(level.getBlockState(crown))) {
            problems.add("kein Wipfel bei " + crown + ": " + level.getBlockState(crown));
        }
        ForestFires.strikeAt(level, crown);
        // das Feuer: in acht Takten je 60 Schritte aller Flammen
        for (int k = 1; k <= 8; k++) {
            helper.runAfterDelay(k, () -> run(level, site, random, 60));
        }
        helper.runAfterDelay(30, () -> {
            try {
                int leavesAfter = count(level, o, 13, Blocks.OAK_LEAVES);
                int logsAfter = count(level, o, 13, Blocks.OAK_LOG);
                int charred = count(level, o, 13, ModBlocks.CHARRED_LOG.get());
                int burnt = count(level, o, 30, Wildfire.BURNT_SOIL.get());
                KingdomsAtWar.LOGGER.info("[Waldbrand] Laub {} -> {}, Stämme {} -> {} (verkohlt {}), Brandboden {}", leavesBefore, leavesAfter,
                        logsBefore, logsAfter, charred, burnt);
                if (leavesAfter > leavesBefore / 5) {
                    problems.add("vom Laub sind noch " + leavesAfter + " von " + leavesBefore + " übrig");
                }
                if (charred < logsBefore / 4) {
                    problems.add("nur " + charred + " von " + logsBefore + " Stämmen verkohlt (" + logsAfter + " unversehrt)");
                }
                if (burnt < 20) {
                    problems.add("nur " + burnt + " Brandboden");
                }
                for (Map.Entry<BlockPos, BlockState> block : house.entrySet()) {
                    // (gleicher Block – die Hecke rechnet ihren Abstand zum Stamm neu, das ist kein Schaden)
                    if (!level.getBlockState(block.getKey()).is(block.getValue().getBlock())) {
                        problems.add("am Haus ist " + block.getValue().getBlock() + " bei " + block.getKey() + " jetzt " + level.getBlockState(block.getKey()));
                        break;
                    }
                }
                if (count(level, far, 3, Blocks.OAK_LEAVES) < 20 || count(level, far, 3, Blocks.OAK_LOG) < 5) {
                    problems.add("der Baum außerhalb des Brandes brennt");
                }
                if (count(level, o, reach, Blocks.FIRE) > 0) {
                    problems.add("gewöhnliches Feuer");
                }
                if (!done(witness, "adventure/wildfire")) {
                    problems.add("der Zeuge hat den Erfolg nicht");
                }
            } finally {
                leave(witness);
                for (BlockPos p : BlockPos.betweenClosed(site.minX(), site.minY(), site.minZ(), site.maxX(), site.maxY(), site.maxZ())) {
                    if (level.getBlockState(p).is(Wildfire.WILDFIRE.get())) {
                        level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
                ForestFires.forget(crown);
                for (long[] c : forced) {
                    level.setChunkForced((int) c[0], (int) c[1], false);
                }
            }
            helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
            helper.succeed();
        });
    }

    /** {@code steps} Schritte aller Flammen in diesem Gebiet (schneller, als das Spiel sie von selbst gehen ließe). */
    private static void run(ServerLevel level, BoundingBox site, RandomSource random, int steps) {
        WildfireBlock fire = Wildfire.WILDFIRE.get();
        for (int step = 0; step < steps; step++) {
            for (long packed : ForestFires.active()) {
                BlockPos p = BlockPos.of(packed);
                if (!site.isInside(p)) {
                    continue;
                }
                BlockState state = level.getBlockState(p);
                if (state.is(fire)) {
                    fire.step(state, level, p, random);
                }
            }
        }
    }

    private static int count(ServerLevel level, BlockPos center, int radius, Block block) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(center.getX() - radius, center.getY() - 2, center.getZ() - radius, center.getX() + radius,
                center.getY() + 10, center.getZ() + radius)) {
            if (level.getBlockState(p).is(block)) {
                n++;
            }
        }
        return n;
    }
}
