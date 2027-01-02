package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.sky.BloodMoon;
import io.github.sirschrolli.kingdomsatwar.sky.Eclipse;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der Sonnenfinsternis (3.7.0): wann (nur an Neumondtagen, etwa jeder vierte, nie mit dem Blutmond), ihr Lauf (symmetrisch, das Licht
 * sinkt erst gegen Ende), die Welt in ihr (Himmelslicht wie nachts, Untote brennen nicht, Sterne, draußen dunkel – nur in der Oberwelt),
 * kein Schlaf, und die erwachenden Monster.
 */
final class EclipseGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");
    /** Ein Tag ohne geplante Finsternis (kein Neumondtag), an dem die Tests eine herbeirufen. */
    private static final long DAY = 1001L;

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SCHEDULE =
            ModGameTests.TEST_FUNCTIONS.register("eclipse_schedule", () -> EclipseGameTests::schedule);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CURVE =
            ModGameTests.TEST_FUNCTIONS.register("eclipse_curve", () -> EclipseGameTests::curve);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORLD =
            ModGameTests.TEST_FUNCTIONS.register("eclipse_world", () -> EclipseGameTests::world);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> AWAKEN =
            ModGameTests.TEST_FUNCTIONS.register("eclipse_awaken", () -> EclipseGameTests::awaken);

    private EclipseGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(SCHEDULE, CURVE, WORLD, AWAKEN)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
            }
        }
    }

    private static void leave(ServerPlayer player) {
        if (player.level().getServer().getPlayerList().getPlayer(player.getUUID()) != null) {
            player.level().getServer().getPlayerList().remove(player);
        }
    }

    /** Die Finsternis an Tag {@link #DAY} zur Tageszeit {@code time} – und die Werte der Welt neu gelesen. */
    private static void at(ServerLevel level, long time) {
        Eclipse.testClock = DAY * 24000L + 1000L;
        Eclipse.force(level, true);
        Eclipse.testClock = DAY * 24000L + time;
        level.environmentAttributes().invalidateTickCache();
        level.updateSkyBrightness();
    }

    /** Alles wie vorher (die anderen Tests sehen keine Finsternis). */
    private static void restore(ServerLevel level) {
        Eclipse.reset();
        level.environmentAttributes().invalidateTickCache();
        level.updateSkyBrightness();
    }

    private static boolean near(float a, float b) {
        return Math.abs(a - b) < 0.02f;
    }

    // =====================================================================================

    /** Nur an Neumondtagen, nicht in den ersten zehn Tagen, etwa jeder vierte – und nie am selben Tag wie ein Blutmond. */
    private static void schedule(GameTestHelper helper) {
        int newMoons = 0;
        int eclipses = 0;
        for (long seed = 0; seed < 120; seed++) {
            long s = seed * 0x9E3779B97F4A7C15L + 17L;
            for (long day = 0; day < 1600; day++) {
                boolean eclipse = Eclipse.scheduled(s, day);
                if (eclipse && (Math.floorMod(day, 8L) != 4L || day < Eclipse.FIRST_DAY)) {
                    helper.fail("Finsternis an Tag " + day + " (kein Neumond oder zu früh)");
                    return;
                }
                if (eclipse && BloodMoon.scheduled(s, day)) {
                    helper.fail("Finsternis und Blutmond an Tag " + day);
                    return;
                }
                if (Math.floorMod(day, 8L) == 4L && day >= Eclipse.FIRST_DAY) {
                    newMoons++;
                    if (eclipse) {
                        eclipses++;
                    }
                }
            }
        }
        float share = eclipses / (float) newMoons;
        helper.assertTrue(share > 0.2f && share < 0.3f, "Anteil der Neumondtage mit Finsternis: " + share);
        helper.succeed();
    }

    /** Der Lauf: vorher und nachher nichts, symmetrisch um elf Uhr, eine Stunde ganz verdeckt, das Licht sinkt erst gegen Ende. */
    private static void curve(GameTestHelper helper) {
        helper.assertTrue(Eclipse.coverage(3000L) == 0.0f && Eclipse.coverage(7000L) == 0.0f && Eclipse.coverage(18000L) == 0.0f,
                "Finsternis außerhalb ihrer Zeit");
        helper.assertTrue(near(Eclipse.coverage(3800L), 0.5f) && near(Eclipse.coverage(6200L), 0.5f), "Falsch zur Hälfte verdeckt");
        for (long t = Eclipse.TOTAL_START; t < Eclipse.TOTAL_END; t += 100L) {
            helper.assertTrue(Eclipse.coverage(t) == 1.0f && Eclipse.darkness(t) == 1.0f, "Nicht ganz verdeckt um " + t);
        }
        for (long d = 0; d <= 2000L; d += 50L) {
            helper.assertTrue(near(Eclipse.coverage(5000L - d), Eclipse.coverage(5000L + d)), "Nicht symmetrisch: " + d);
        }
        helper.assertTrue(Eclipse.darkness(3800L) < 0.08f && Eclipse.darkness(4300L) > 0.6f, "Das Licht sinkt falsch: "
                + Eclipse.darkness(3800L) + "/" + Eclipse.darkness(4300L));
        // am nächsten Tag zur selben Zeit wieder (die Tageszeit zählt, nicht die Uhr)
        helper.assertTrue(Eclipse.coverage(24000L + 5000L) == 1.0f, "Die Tageszeit zählt nicht");
        helper.succeed();
    }

    /** Die Welt in der Finsternis: Himmelslicht wie nachts, Sterne, keine brennenden Untoten, draußen dunkel – nur in der Oberwelt. */
    private static void world(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        floor(helper);
        ServerPlayer player = BiomeBeastGameTests.survivor(helper, new BlockPos(4, 1, 4), 0.0f);
        helper.runAfterDelay(2, () -> {
            try {
                EnvironmentAttributeSystem env = level.environmentAttributes();
                Vec3 pos = Vec3.atCenterOf(helper.absolutePos(new BlockPos(4, 1, 4)));
                // vorher (am Morgen desselben Tages): wie immer
                at(level, 2000L);
                float light = env.getDimensionValue(EnvironmentAttributes.SKY_LIGHT_LEVEL);
                boolean burn = env.getValue(EnvironmentAttributes.MONSTERS_BURN, pos, null);
                helper.assertTrue(Eclipse.coverage(level) == 0.0f, "Am Morgen ist schon Finsternis");
                // halb verdeckt: noch fast so hell
                at(level, 3800L);
                helper.assertTrue(env.getDimensionValue(EnvironmentAttributes.SKY_LIGHT_LEVEL) > light * 0.9f, "Halb verdeckt ist es schon dunkel");
                helper.assertTrue(env.getValue(EnvironmentAttributes.MONSTERS_BURN, pos, null) == burn, "Halb verdeckt brennen Untote anders");
                // ganz verdeckt: Himmelslicht wie nachts, Sterne, keine brennenden Untoten, draußen dunkel
                at(level, 5000L);
                float dark = env.getDimensionValue(EnvironmentAttributes.SKY_LIGHT_LEVEL);
                helper.assertTrue(near(dark, light * 4.0f / 15.0f), "Himmelslicht in der Finsternis: " + dark + " statt " + light * 4.0f / 15.0f);
                helper.assertFalse(env.getValue(EnvironmentAttributes.MONSTERS_BURN, pos, null), "Untote brennen in der Finsternis");
                helper.assertTrue(env.getValue(EnvironmentAttributes.STAR_BRIGHTNESS, pos, null) >= 0.4f, "Keine Sterne in der Finsternis");
                helper.assertTrue(level.isDarkOutside(), "Draußen ist es in der Finsternis nicht dunkel");
                // niemand legt sich schlafen
                CanPlayerSleepEvent sleep = NeoForge.EVENT_BUS.post(new CanPlayerSleepEvent(player, player.blockPosition(), null));
                helper.assertTrue(sleep.getProblem() != null, "In der Finsternis kann man schlafen");
                // nur die Oberwelt
                ServerLevel nether = level.getServer().getLevel(Level.NETHER);
                helper.assertTrue(nether == null || Eclipse.coverage(nether) == 0.0f, "Finsternis im Nether");
                // danach wieder wie vorher
                at(level, 7000L);
                helper.assertTrue(near(env.getDimensionValue(EnvironmentAttributes.SKY_LIGHT_LEVEL), light), "Nach der Finsternis bleibt es dunkel");
                helper.succeed();
            } finally {
                restore(level);
                leave(player);
            }
        });
    }

    /** Die Monster erwachen: um einen Spieler erscheinen im Dunkeln der Finsternis Monster (nicht auf friedlich). */
    private static void awaken(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        floor(helper);
        ServerPlayer player = BiomeBeastGameTests.survivor(helper, new BlockPos(4, 1, 4), 0.0f);
        helper.runAfterDelay(2, () -> {
            AABB around = player.getBoundingBox().inflate(40.0, 24.0, 40.0);
            List<Entity> before = level.getEntities((Entity) null, around, e -> true);
            int monstersBefore = level.getEntitiesOfClass(Monster.class, player.getBoundingBox().inflate(36.0, 20.0, 36.0)).size();
            try {
                at(level, 5000L);
                int spawned = Eclipse.awaken(level, player, 3);
                boolean can = level.isSpawningMonsters() && level.getDifficulty() != Difficulty.PEACEFUL && monstersBefore < 8;
                helper.assertTrue(can || spawned == 0, "Monster erwachen, wo keine erscheinen dürfen: " + spawned);
                for (Monster monster : level.getEntitiesOfClass(Monster.class, around)) {
                    if (!before.contains(monster)) {
                        double distance = Math.sqrt(monster.distanceToSqr(player.getX(), monster.getY(), player.getZ()));
                        helper.assertTrue(distance > 15.0 && distance < 33.0, "Ein Monster erwacht zu nah oder zu fern: " + distance);
                    }
                }
                helper.succeed();
            } finally {
                // was erwacht ist (samt Reittieren und allem, was es mitbrachte), verschwindet sofort wieder – die anderen Tests
                // sollen davon nichts merken
                for (Entity entity : level.getEntities((Entity) null, around, e -> !(e instanceof Player))) {
                    if (!before.contains(entity)) {
                        entity.discard();
                    }
                }
                restore(level);
                leave(player);
            }
        });
    }
}
