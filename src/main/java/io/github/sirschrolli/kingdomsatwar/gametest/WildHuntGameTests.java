package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.hunt.WildHuntsmanEntity;
import io.github.sirschrolli.kingdomsatwar.sky.WildHunt;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der Wilden Jagd (3.5.2): Wer offen dasteht, den wittert die vorbeiziehende Jagd (der Jäger erwacht, sein Wild ist der
 * Spieler); wer sich duckt, über den zieht sie hinweg. Unter einem Dach verliert sie nach einer Weile die Spur; eine Jagd, die mit
 * dem Sturm kam, zieht ohne Sturm davon; mit dem Jäger vergeht sein Gefolge; das Jagdhorn ruft zwei Hunde. Die Künste (Sturmritt,
 * Blitzspieß, Mitreißen) prüfen die Tests der Mini-Bosse.
 */
final class WildHuntGameTests {
    private static final Identifier TOWN = KingdomsAtWar.id("test_town");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NOTICE =
            ModGameTests.TEST_FUNCTIONS.register("wild_hunt_notice", () -> WildHuntGameTests::notice);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DUCK =
            ModGameTests.TEST_FUNCTIONS.register("wild_hunt_duck", () -> WildHuntGameTests::duck);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COVER =
            ModGameTests.TEST_FUNCTIONS.register("wild_hunt_cover", () -> WildHuntGameTests::cover);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WEATHER =
            ModGameTests.TEST_FUNCTIONS.register("wild_hunt_weather", () -> WildHuntGameTests::weather);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FALLEN =
            ModGameTests.TEST_FUNCTIONS.register("wild_hunt_fallen", () -> WildHuntGameTests::fallen);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HORN =
            ModGameTests.TEST_FUNCTIONS.register("wild_hunt_horn", () -> WildHuntGameTests::horn);

    private WildHuntGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(NOTICE, DUCK, COVER, WEATHER, FALLEN, HORN)) {
            int ticks = test == COVER ? 500 : 400;
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, TOWN, ticks, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Ein ebener Steinboden mit viel Luft darüber (die Jagd reitet hoch). */
    private static void arena(GameTestHelper helper) {
        for (int x = 2; x <= 45; x++) {
            for (int z = 2; z <= 45; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
                for (int y = 1; y <= 14; y++) {
                    helper.setBlock(x, y, z, Blocks.AIR);
                }
            }
        }
        helper.getLevel().getServer().setDifficulty(Difficulty.HARD, true);
    }

    /**
     * Ein Spieler mitten auf dem Platz (wirklich im Überleben – der Test-Spieler des Frameworks gilt als kreativ). Unverwundbar darf
     * er nicht sein (dann ist er kein Ziel); Widerstand V hält jeden Schaden ab.
     */
    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = BiomeBeastGameTests.survivor(helper, new BlockPos(24, 1, 24), 0.0f);
        player.setGameMode(GameType.SURVIVAL);
        player.getAbilities().invulnerable = false;
        player.getAbilities().flying = false;
        player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 2000, 4));
        return player;
    }

    private static void leave(ServerPlayer player) {
        if (player.level().getServer().getPlayerList().getPlayer(player.getUUID()) != null) {
            player.level().getServer().getPlayerList().remove(player);
        }
    }

    /** Die Jagd zieht von Westen nach Osten über den Platz, gut neun Blöcke hoch. */
    private static WildHuntsmanEntity hunt(GameTestHelper helper, boolean storm, int riders, int hounds) {
        Vec3 from = helper.absoluteVec(new Vec3(4.5, 10.0, 24.5));
        Vec3 to = helper.absoluteVec(new Vec3(44.5, 10.0, 24.5));
        WildHuntsmanEntity hunt = WildHunt.spawn(helper.getLevel(), from, to, storm, riders, hounds);
        helper.assertTrue(hunt != null, "keine Jagd");
        return hunt;
    }

    /** Räumt die Jagd fort (Jäger und Gefolge). */
    private static void clear(ServerLevel level, WildHuntsmanEntity hunt) {
        for (UUID id : new ArrayList<>(hunt.followers())) {
            Entity e = level.getEntity(id);
            if (e != null) {
                e.discard();
            }
        }
        hunt.discard();
    }

    // =====================================================================================

    /** Wer offen dasteht, den wittert die Jagd: der Jäger erwacht, sein Wild ist der Spieler. */
    private static void notice(GameTestHelper helper) {
        arena(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper);
        WildHuntsmanEntity hunt = hunt(helper, false, 1, 1);
        ModGameTests.await(helper, () -> hunt.phase() == WildHuntsmanEntity.PHASE_HUNT, 160,
                () -> "die Jagd wittert den Spieler nicht (Phase " + hunt.phase() + ", bei " + hunt.position() + ")", () -> {
                    helper.assertTrue(hunt.isAwake(), "der Jäger ist nicht erwacht");
                    helper.assertTrue(hunt.quarry(level) == player, "sein Wild ist nicht der Spieler");
                    helper.assertTrue(hunt.getTarget() == player, "er zielt nicht auf den Spieler (Ziel " + hunt.getTargetUnchecked()
                            + ", Fähigkeiten unverwundbar=" + player.getAbilities().invulnerable + ")");
                    clear(level, hunt);
                    leave(player);
                    helper.succeed();
                });
    }

    /** Wer sich duckt, über den zieht die Jagd hinweg und zieht davon. */
    private static void duck(GameTestHelper helper) {
        arena(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper);
        player.setShiftKeyDown(true);
        player.setPose(Pose.CROUCHING);
        WildHuntsmanEntity hunt = hunt(helper, false, 1, 1);
        boolean[] woke = {false};
        helper.onEachTick(() -> {
            player.setShiftKeyDown(true);
            player.setPose(Pose.CROUCHING);
            woke[0] |= hunt.isAwake() || hunt.phase() == WildHuntsmanEntity.PHASE_HUNT;
        });
        ModGameTests.await(helper, () -> hunt.phase() == WildHuntsmanEntity.PHASE_LEAVE || !hunt.isAlive(), 200,
                () -> "die Jagd zieht nicht weiter (Phase " + hunt.phase() + ", bei " + hunt.position() + ")", () -> {
                    helper.assertFalse(woke[0], "die Jagd hat den geduckten Spieler gewittert");
                    clear(level, hunt);
                    leave(player);
                    helper.succeed();
                });
    }

    /** Unter einem Dach verliert die Jagd nach einer Weile die Spur und zieht davon. */
    private static void cover(GameTestHelper helper) {
        arena(helper);
        ServerLevel level = helper.getLevel();
        for (int x = 21; x <= 27; x++) {
            for (int z = 21; z <= 27; z++) {
                helper.setBlock(x, 4, z, Blocks.OAK_PLANKS);
            }
        }
        ServerPlayer player = player(helper);
        WildHuntsmanEntity hunt = hunt(helper, false, 0, 1);
        int[] hunting = {0};
        helper.runAfterDelay(3, () -> {
            hunt.notice(level, player);
            helper.assertTrue(hunt.phase() == WildHuntsmanEntity.PHASE_HUNT, "die Jagd beginnt nicht");
            helper.onEachTick(() -> {
                if (hunt.phase() == WildHuntsmanEntity.PHASE_HUNT) {
                    hunting[0]++;
                }
            });
            ModGameTests.await(helper, () -> hunt.phase() == WildHuntsmanEntity.PHASE_LEAVE || !hunt.isAlive(),
                    WildHuntsmanEntity.COVER_LIMIT + 80, () -> "die Jagd verliert die Spur nicht (unter Dach seit " + hunt.coverTicks() + ")", () -> {
                        helper.assertTrue(hunting[0] >= WildHuntsmanEntity.COVER_LIMIT - 10, "die Jagd gibt zu früh auf (nach "
                                + hunting[0] + " Ticks)");
                        helper.assertFalse(hunt.isAwake(), "die Bossleiste bleibt");
                        clear(level, hunt);
                        leave(player);
                        helper.succeed();
                    });
        });
    }

    /** Eine Jagd, die mit dem Sturm kam, zieht davon, wenn kein Sturm (oder keine Nacht) ist. */
    private static void weather(GameTestHelper helper) {
        arena(helper);
        ServerLevel level = helper.getLevel();
        if (WildHunt.stormNight(level)) {
            helper.succeed();                      // ausgerechnet Gewitternacht: nichts zu prüfen
            return;
        }
        WildHuntsmanEntity hunt = hunt(helper, true, 1, 1);
        ModGameTests.await(helper, () -> hunt.phase() == WildHuntsmanEntity.PHASE_LEAVE || !hunt.isAlive(), 20,
                () -> "die Jagd bleibt ohne Sturm (Phase " + hunt.phase() + ")", () -> ModGameTests.await(helper, () -> !hunt.isAlive(),
                        80, () -> "der Jäger verblasst nicht", () -> {
                            clear(level, hunt);
                            helper.succeed();
                        }));
    }

    /** Fällt der Jäger, vergeht sein Gefolge. */
    private static void fallen(GameTestHelper helper) {
        arena(helper);
        ServerLevel level = helper.getLevel();
        WildHuntsmanEntity hunt = hunt(helper, false, 2, 2);
        List<UUID> followers = new ArrayList<>(hunt.followers());
        helper.assertTrue(followers.size() == 4, "das Gefolge fehlt: " + followers.size());
        helper.runAfterDelay(5, () -> {
            hunt.kill(level);
            ModGameTests.await(helper, () -> followers.stream().noneMatch(id -> level.getEntity(id) instanceof Entity e && e.isAlive()), 100,
                    () -> "das Gefolge bleibt ohne den Jäger", helper::succeed);
        });
    }

    /** Das Jagdhorn ruft zwei Hunde zur Meute. */
    private static void horn(GameTestHelper helper) {
        arena(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper);
        WildHuntsmanEntity hunt = hunt(helper, false, 0, 0);
        helper.runAfterDelay(3, () -> {
            hunt.notice(level, player);
            hunt.miniBoss().hold(400);
            helper.assertTrue(hunt.miniBoss().force(level, "horn", player), "kein Jagdhorn");
            ModGameTests.await(helper, () -> hunt.hounds(level) >= 2, 40, () -> "das Horn ruft keine Hunde (" + hunt.hounds(level) + ")", () -> {
                clear(level, hunt);
                leave(player);
                helper.succeed();
            });
        });
    }
}
