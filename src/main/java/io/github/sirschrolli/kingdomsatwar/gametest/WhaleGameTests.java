package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.entity.sea.whale.WhaleAct;
import io.github.sirschrolli.kingdomsatwar.entity.sea.whale.WhaleEntity;
import io.github.sirschrolli.kingdomsatwar.entity.sea.whale.WhaleKind;
import io.github.sirschrolli.kingdomsatwar.registry.Whales;
import java.util.EnumSet;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Die Wale (seit 2.0): jede Art hat ihre Gestalt und ihr Meer, sie holen Luft, springen und finden zurück ins Wasser, Schwertwale halten zusammen, Narwale brechen das Eis. */
final class WhaleGameTests {
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KINDS = test("whale_kinds", WhaleGameTests::kinds);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BREATH = test("whale_breath", WhaleGameTests::breath);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BREACH = test("whale_breach", WhaleGameTests::breach);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> POD = test("whale_pod", WhaleGameTests::pod);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ICE = test("whale_ice", WhaleGameTests::ice);

    private WhaleGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> run) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> run);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        TownGameTests.own(event, KINDS, "whale_kinds", 40);
        TownGameTests.own(event, BREATH, "whale_breath", 2100);
        TownGameTests.own(event, BREACH, "whale_breach", 1000);
        TownGameTests.own(event, POD, "whale_pod", 400);
        TownGameTests.own(event, ICE, "whale_ice", 1700);
    }

    /** Ein tiefes Becken in der Testfläche; gibt die Höhe der Oberfläche (über dem obersten Wasserblock) zurück. */
    private static double basin(GameTestHelper helper, boolean ice) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        int ground = TownGameTests.ground(helper);
        for (int x = 2; x < 47; x++) {                                                        // (die Ecke bleibt Boden: daran misst TownGameTests, was der Boden ist)
            for (int z = 2; z < 47; z++) {
                for (int y = ground - 13; y < ground; y++) {
                    BlockState state = ice && y == ground - 1 ? Blocks.ICE.defaultBlockState() : Blocks.WATER.defaultBlockState();
                    level.setBlock(helper.absolutePos(new BlockPos(x, y, z)), state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
            }
        }
        return helper.absolutePos(new BlockPos(0, ground, 0)).getY();
    }

    private static void drain(GameTestHelper helper, WhaleEntity... whales) {
        for (WhaleEntity whale : whales) {
            whale.discard();
        }
        TownGameTests.clearArea(helper);
    }

    private static WhaleEntity whale(GameTestHelper helper, WhaleKind kind, double x, double down, double z, float yaw) {
        ServerLevel level = helper.getLevel();
        WhaleEntity whale = Whales.type(kind).create(level, EntitySpawnReason.COMMAND);
        Vec3 at = helper.absoluteVec(new Vec3(x, TownGameTests.ground(helper) - down - kind.height * 0.5, z));
        whale.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        whale.finalizeSpawn(level, level.getCurrentDifficultyAt(whale.blockPosition()), EntitySpawnReason.COMMAND, null);
        whale.grow(1.0f);
        whale.setPersistenceRequired();
        level.addFreshEntity(whale);
        return whale;
    }

    /** Gestalt, Eigenschaften, Spawn-Ei und Beute-Tabelle je Art; wer wo lebt. */
    private static void kinds(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (WhaleKind kind : WhaleKind.values()) {
            helper.assertTrue(WhaleGameTests.class.getResource("/assets/kingdomsatwar/beast/wal_" + kind.shape + ".beast") != null, kind + " ohne Gestalt");
            for (int i = 0; i < 3; i++) {
                helper.assertTrue(WhaleGameTests.class.getResource("/assets/kingdomsatwar/textures/entity/beast/wal_" + kind.shape + "_" + i + ".png") != null, kind + " ohne Haut " + i);
            }
            WhaleEntity whale = Whales.type(kind).create(level, EntitySpawnReason.COMMAND);
            helper.assertTrue(whale != null && whale.kind == kind && whale.getMaxHealth() == (float) kind.health, kind + ": falsch angelegt");
            helper.assertTrue(whale.getParts().length == kind.zones.length, kind + ": Trefferzonen fehlen");
            helper.assertTrue(Whales.eggs().get(kind) != null, kind + " ohne Ei");
        }
        var biomes = level.registryAccess().lookupOrThrow(Registries.BIOME);
        RandomSource random = RandomSource.create(7L);
        record Sea(ResourceKey<Biome> biome, int water, EnumSet<WhaleKind> who) {}
        for (Sea sea : new Sea[] {
                new Sea(Biomes.FROZEN_OCEAN, 14, EnumSet.of(WhaleKind.NARWHAL, WhaleKind.ORCA)),
                new Sea(Biomes.WARM_OCEAN, 14, EnumSet.of(WhaleKind.HUMPBACK, WhaleKind.ORCA)),
                new Sea(Biomes.DEEP_OCEAN, 30, EnumSet.of(WhaleKind.HUMPBACK, WhaleKind.SPERM, WhaleKind.BLUE, WhaleKind.ORCA)),
                new Sea(Biomes.OCEAN, 5, EnumSet.noneOf(WhaleKind.class)),
                new Sea(Biomes.PLAINS, 30, EnumSet.noneOf(WhaleKind.class))}) {
            EnumSet<WhaleKind> seen = EnumSet.noneOf(WhaleKind.class);
            for (int i = 0; i < 400; i++) {
                WhaleKind kind = WhaleKind.pick(biomes.getOrThrow(sea.biome()), sea.water(), random);
                if (kind != null) {
                    seen.add(kind);
                }
            }
            helper.assertTrue(seen.equals(sea.who()), sea.biome().identifier() + ": " + seen + " statt " + sea.who());
        }
        helper.succeed();
    }

    /** Ein Buckelwal taucht auf, ruht mit dem Rücken über Wasser, bläst mehrmals und taucht wieder ab. */
    private static void breath(GameTestHelper helper) {
        double top = basin(helper, false);
        WhaleEntity whale = whale(helper, WhaleKind.HUMPBACK, 24.0, 7.0, 10.0, 0.0f);
        int[] blows = new int[1];
        boolean[] before = new boolean[1];
        helper.runAfterDelay(20, () -> helper.assertTrue(whale.perform(helper.getLevel(), WhaleAct.BLOW), "Er will nicht auftauchen"));
        helper.onEachTick(() -> {
            boolean now = whale.act() == WhaleAct.BLOW;
            if (now && !before[0]) {
                blows[0]++;
            }
            before[0] = now;
        });
        ModGameTests.await(helper, () -> blows[0] >= 2 && whale.isResting(), 800,
                () -> "Er bläst nicht (" + blows[0] + "-mal, Mitte " + (whale.center().y - top) + " unter der Oberfläche)", () -> {
                    helper.assertTrue(whale.center().y < top && whale.center().y > top - 1.6, "Er liegt falsch im Wasser: " + (whale.center().y - top));
                    helper.assertTrue(whale.getHealth() >= whale.getMaxHealth() - 0.01f, "Er leidet im Wasser");
                    ModGameTests.await(helper, () -> !whale.isResting() && whale.center().y < top - 2.5, 1100,
                            () -> "Er taucht nicht ab (" + (whale.center().y - top) + "): " + whale.describe(), () -> {
                                drain(helper, whale);
                                helper.succeed();
                            });
                });
    }

    /** Ein Schwertwal springt ganz aus dem Wasser und landet wieder darin. */
    private static void breach(GameTestHelper helper) {
        double top = basin(helper, false);
        WhaleEntity whale = whale(helper, WhaleKind.ORCA, 24.0, 7.0, 8.0, 0.0f);
        double[] high = {-99.0};
        helper.onEachTick(() -> high[0] = Math.max(high[0], whale.center().y - top));
        helper.runAfterDelay(20, () -> helper.assertTrue(whale.perform(helper.getLevel(), WhaleAct.BREACH), "Er will nicht springen"));
        ModGameTests.await(helper, () -> high[0] > 1.5 && !whale.isLeaping() && whale.isInWater(), 700,
                () -> "Kein Sprung: höchstens " + high[0] + " über dem Wasser, in der Luft " + whale.isLeaping(), () -> {
                    helper.assertTrue(whale.getHealth() >= whale.getMaxHealth() - 0.01f, "Der Sprung tut ihm weh");
                    helper.assertTrue(high[0] < 7.0, "Er fliegt davon: " + high[0]);
                    drain(helper, whale);
                    helper.succeed();
                });
    }

    /** Wer einen Schwertwal angreift (auch am Schwanz), hat das ganze Rudel gegen sich; ein Narwal flieht. */
    private static void pod(GameTestHelper helper) {
        basin(helper, false);
        ServerLevel level = helper.getLevel();
        WhaleEntity one = whale(helper, WhaleKind.ORCA, 16.0, 6.0, 20.0, 0.0f);
        WhaleEntity two = whale(helper, WhaleKind.ORCA, 30.0, 6.0, 20.0, 0.0f);
        WhaleEntity shy = whale(helper, WhaleKind.NARWHAL, 24.0, 5.0, 34.0, 180.0f);
        ServerPlayer player = Fix11WesenGameTests.player(helper, "Walfaenger", helper.absoluteVec(new Vec3(16.0, TownGameTests.ground(helper) - 6.0, 13.0)), 0.0f);
        helper.runAfterDelay(10, () -> {
            float health = one.getHealth();
            helper.assertTrue(one.getParts()[2].hurtServer(level, level.damageSources().playerAttack(player), 4.0f), "Der Schwanz ist nicht zu treffen");
            helper.assertTrue(one.getHealth() < health, "Der Treffer am Schwanz zählt nicht");
            helper.assertTrue(one.prey() == player && two.prey() == player, "Das Rudel hält nicht zusammen");
            shy.hurtServer(level, level.damageSources().playerAttack(player), 2.0f);
            helper.assertTrue(shy.prey() == null, "Der Narwal greift an");
            double far = shy.distanceTo(player);
            helper.runAfterDelay(80, () -> {
                helper.assertTrue(shy.distanceTo(player) > far - 1.0, "Der Narwal flieht nicht: " + far + " -> " + shy.distanceTo(player));
                Fix11WesenGameTests.leave(player);
                drain(helper, one, two, shy);
                helper.succeed();
            });
        });
    }

    /** Unter dem Eis bricht sich der Narwal ein Atemloch. */
    private static void ice(GameTestHelper helper) {
        double top = basin(helper, true);
        WhaleEntity whale = whale(helper, WhaleKind.NARWHAL, 24.0, 7.0, 12.0, 0.0f);
        whale.holdBreath(20);
        ModGameTests.await(helper, () -> whale.isResting() && whale.getXRot() < -70.0f && whale.center().y > top - 1.6, 600, () -> "Er kommt nicht an die Luft (" + (whale.center().y - top) + "): " + whale.describe() + ", Ort "
                + helper.relativePos(whale.blockPosition()) + ", darüber " + helper.getLevel().getBlockState(net.minecraft.core.BlockPos.containing(whale.getX(), top - 0.5, whale.getZ()))
                + ", darf " + helper.getLevel().getGameRules().get(net.minecraft.world.level.gamerules.GameRules.MOB_GRIEFING), () -> {
            int holes = 0;
            int ground = TownGameTests.ground(helper);
            for (int x = 1; x < 47; x++) {
                for (int z = 1; z < 47; z++) {
                    holes += helper.getBlockState(new BlockPos(x, ground - 1, z)).is(Blocks.WATER) ? 1 : 0;
                }
            }
            helper.assertTrue(holes == 9, "Atemloch aus " + holes + " Blöcken");
            ModGameTests.await(helper, () -> !whale.isResting() && whale.center().y < top - 2.5, 900, () -> "Er taucht nicht wieder ab: " + whale.describe(), () -> {
                drain(helper, whale);
                helper.succeed();
            });
        });
    }
}
