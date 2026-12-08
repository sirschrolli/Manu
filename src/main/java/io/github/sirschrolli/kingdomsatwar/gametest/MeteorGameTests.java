package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.item.sky.MeteorBladeItem;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.Sky;
import io.github.sirschrolli.kingdomsatwar.season.Season;
import io.github.sirschrolli.kingdomsatwar.season.Seasons;
import io.github.sirschrolli.kingdomsatwar.sky.BloodMoon;
import io.github.sirschrolli.kingdomsatwar.sky.Meteorites;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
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
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der Sternschnuppen und Meteoriten (2.4.2): wie oft Sternschnuppen fallen (je Jahreszeit, nie unter dem Blutmond), wo ein
 * Meteorit einschlagen darf, wie der Krater aussieht, was der Meteorit hergibt, der fallende Meteorit von oben bis zum Krater
 * und die Druckwelle der Meteorklinge. In einem eigenen Durchgang (die Tests stellen die Uhr der Sternschnuppen).
 */
final class MeteorGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");
    private static final Identifier TOWN = KingdomsAtWar.id("test_town");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SCHEDULE =
            ModGameTests.TEST_FUNCTIONS.register("meteor_schedule", () -> MeteorGameTests::schedule);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRATER =
            ModGameTests.TEST_FUNCTIONS.register("meteor_crater", () -> MeteorGameTests::crater);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FALL =
            ModGameTests.TEST_FUNCTIONS.register("meteor_fall", () -> MeteorGameTests::fall);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DROPS =
            ModGameTests.TEST_FUNCTIONS.register("meteor_drops", () -> MeteorGameTests::drops);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHOCK =
            ModGameTests.TEST_FUNCTIONS.register("meteor_blade_shock", () -> MeteorGameTests::shock);

    private MeteorGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(KingdomsAtWar.id("meteors"));
        for (var test : List.of(SCHEDULE, DROPS, SHOCK)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
        for (var test : List.of(CRATER, FALL)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, TOWN, 300, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    /** Im Sommer fast jede dritte Nacht, im Frühling und Herbst seltener, im Winter kaum; nie unter dem Blutmond, nie zu Beginn. */
    private static void schedule(GameTestHelper helper) {
        long seed = 987654321L;
        Map<Season, int[]> counts = new EnumMap<>(Season.class);
        for (long day = 0; day < 32 * 400; day++) {
            boolean shower = Meteorites.scheduled(seed, day);
            helper.assertTrue(shower == Meteorites.scheduled(seed, day), "Die Sternschnuppen wechseln");
            helper.assertFalse(shower && (day < Meteorites.FIRST_DAY || BloodMoon.scheduled(seed, day)),
                    "Sternschnuppen am Anfang oder unter dem Blutmond: Tag " + day);
            int[] c = counts.computeIfAbsent(Seasons.of(day), s -> new int[2]);
            c[0]++;
            if (shower) {
                c[1]++;
            }
        }
        for (Season season : Season.values()) {
            int[] c = counts.get(season);
            double share = c[1] / (double) c[0];
            double expected = Meteorites.chance(season);
            helper.assertTrue(Math.abs(share - expected) < 0.04 + expected * 0.15, "Im " + season + " " + share + " statt " + expected);
        }
        helper.assertTrue(Meteorites.night(13000L) && Meteorites.night(22799L) && !Meteorites.night(22800L) && !Meteorites.night(12999L),
                "Die Nacht der Sternschnuppen");
        ServerLevel level = helper.getLevel();
        try {
            long day = 40;
            while (Meteorites.scheduled(level.getSeed(), day) || BloodMoon.scheduled(level.getSeed(), day)) {
                day++;
            }
            Meteorites.testClock = day * 24000L + 18000L;
            BloodMoon.testClock = Meteorites.testClock;
            helper.assertFalse(Meteorites.active(level), "Sternschnuppen in einer gewöhnlichen Nacht");
            Meteorites.force(level, true);
            helper.assertTrue(level.isRaining() || Meteorites.active(level), "Die herbeigerufenen Sternschnuppen fallen nicht");
            Meteorites.testClock = day * 24000L + 6000L;
            BloodMoon.testClock = Meteorites.testClock;
            helper.assertFalse(Meteorites.active(level), "Sternschnuppen am Tag");
            Meteorites.force(level, false);
        } finally {
            Meteorites.reset();
            BloodMoon.reset();
        }
        helper.succeed();
    }

    /** Ein Stück natürliches Land in der Mitte des Testgeländes: Erde, oben Gras; darüber frei. Gibt die Luft über der Mitte zurück. */
    private static BlockPos land(GameTestHelper helper) {
        for (int x = 12; x <= 36; x++) {
            for (int z = 12; z <= 36; z++) {
                for (int y = 1; y <= 8; y++) {
                    helper.setBlock(x, y, z, y == 8 ? Blocks.GRASS_BLOCK : Blocks.DIRT);
                }
                for (int y = 9; y <= 16; y++) {
                    helper.setBlock(x, y, z, Blocks.AIR);
                }
            }
        }
        return helper.absolutePos(new BlockPos(24, 9, 24));
    }

    private static void clear(GameTestHelper helper) {
        for (int x = 12; x <= 36; x++) {
            for (int z = 12; z <= 36; z++) {
                for (int y = 1; y <= 16; y++) {
                    helper.setBlock(x, y, z, Blocks.AIR);
                }
            }
        }
    }

    /**
     * Auf freiem, natürlichem Land schlägt er ein: eine Mulde, ringsum ein Wall, in der Mitte drei bis fünf Blöcke Meteorit; wo
     * etwas Gebautes in der Nähe ist, nicht.
     */
    private static void crater(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos top = land(helper);
        helper.assertTrue(Meteorites.site(level, top), "Das freie Land taugt nicht für einen Einschlag");
        List<BlockPos> core = Meteorites.crater(level, top, RandomSource.create(5L));
        helper.assertTrue(core.size() >= 3 && core.size() <= 5, "Meteorit aus " + core.size() + " Blöcken");
        for (BlockPos pos : core) {
            helper.assertTrue(level.getBlockState(pos).is(Sky.METEORITE.get()), "Kein Meteorit bei " + pos);
            helper.assertTrue(pos.getY() < top.getY(), "Der Meteorit liegt nicht in der Mulde: " + pos);
        }
        int ejecta = 0;
        int dug = 0;
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                double r = Math.sqrt(dx * dx + dz * dz);
                BlockState ground = level.getBlockState(top.offset(dx, -1, dz));
                BlockState above = level.getBlockState(top.offset(dx, 0, dz));
                if (r > 4.0 && r <= 5.6 && !above.isAir()) {
                    ejecta++;
                }
                if (r <= 3.0 && !ground.is(Blocks.GRASS_BLOCK)) {
                    dug++;
                }
            }
        }
        helper.assertTrue(ejecta >= 10, "Kein Wall um den Krater: " + ejecta);
        helper.assertTrue(dug >= 25, "Keine Mulde: " + dug);
        // mit etwas Gebautem daneben schlägt hier keiner ein
        land(helper);
        helper.setBlock(27, 9, 24, Blocks.OAK_PLANKS);
        helper.assertFalse(Meteorites.site(level, top), "Ein Meteorit schlägt neben einem Bau ein");
        land(helper);
        helper.setBlock(26, 8, 24, Blocks.WATER);
        helper.assertFalse(Meteorites.site(level, top), "Ein Meteorit schlägt ins Wasser");
        clear(helper);
        helper.succeed();
    }

    /** Der fallende Meteorit kommt an und hinterlässt den Krater mit dem Meteoriten. */
    private static void fall(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos top = land(helper);
        Meteorites.fall(level, top, RandomSource.create(9L));
        // 70 Ticks Fall, dann leuchtet der Einschlag noch nach
        helper.runAfterDelay(70 + io.github.sirschrolli.kingdomsatwar.sky.MeteoriteEntity.GLOW_TICKS + 8, () -> {
            int meteorite = 0;
            for (BlockPos pos : BlockPos.betweenClosed(top.offset(-3, -6, -3), top.offset(3, 2, 3))) {
                if (level.getBlockState(pos).is(Sky.METEORITE.get())) {
                    meteorite++;
                }
            }
            helper.assertTrue(meteorite >= 3, "Der Meteorit ist nicht eingeschlagen: " + meteorite + " Blöcke");
            helper.assertTrue(level.getEntitiesOfClass(io.github.sirschrolli.kingdomsatwar.sky.MeteoriteEntity.class,
                    new net.minecraft.world.phys.AABB(top).inflate(200.0)).isEmpty(), "Der Meteorit fliegt weiter");
            clear(helper);
            helper.succeed();
        });
    }

    /** Nur mit Eisen (oder besser) abzubauen; dann bleibt ein Brocken Meteoreisen. */
    private static void drops(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(4, 1, 4, Sky.METEORITE.get());
        BlockPos pos = helper.absolutePos(new BlockPos(4, 1, 4));
        BlockState state = level.getBlockState(pos);
        ItemStack iron = new ItemStack(Items.IRON_PICKAXE);
        helper.assertTrue(iron.isCorrectToolForDrops(state), "Mit Eisen lässt er sich nicht abbauen");
        helper.assertFalse(new ItemStack(Items.STONE_PICKAXE).isCorrectToolForDrops(state), "Mit Stein lässt er sich abbauen");
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        List<ItemStack> drops = Block.getDrops(state, level, pos, null, player, iron);
        helper.assertTrue(drops.size() == 1 && drops.get(0).is(Sky.RAW_METEORIC_IRON.get()) && drops.get(0).getCount() == 1,
                "Der Meteorit gibt nicht einen Brocken Meteoreisen: " + drops);
        helper.assertTrue(state.getLightEmission() > 0, "Der Meteorit glüht nicht");
        helper.setBlock(4, 1, 4, Blocks.AIR);
        helper.succeed();
    }

    /** Die Druckwelle: trifft, was um das Ziel steht – nicht, was weiter weg ist. */
    private static void shock(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
            }
        }
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Mob target = helper.spawn(ModEntities.ZOMBIE.get(), new BlockPos(4, 1, 4));
        Mob near = helper.spawn(ModEntities.ZOMBIE.get(), new BlockPos(5, 1, 5));
        Mob also = helper.spawn(ModEntities.ZOMBIE.get(), new BlockPos(3, 1, 4));
        Mob far = helper.spawn(ModEntities.ZOMBIE.get(), new BlockPos(8, 1, 8));
        for (Mob mob : List.of(target, near, also, far)) {
            mob.setNoAi(true);
        }
        float before = near.getHealth();
        int hit = MeteorBladeItem.shock(level, player, target);
        helper.assertTrue(hit == 2, "Die Druckwelle trifft " + hit + " statt 2");
        helper.assertTrue(near.getHealth() < before && also.getHealth() < before, "Die Druckwelle schadet nicht");
        helper.assertTrue(Math.abs(far.getHealth() - far.getMaxHealth()) < 1.0e-3, "Die Druckwelle trifft zu weit");
        for (Mob mob : List.of(target, near, also, far)) {
            mob.discard();
        }
        helper.succeed();
    }
}
