package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.Sky;
import io.github.sirschrolli.kingdomsatwar.sky.BloodMoon;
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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests des Blutmonds (2.4.0): wann er kommt (Vollmond, jeder dritte im Schnitt, nicht in der ersten Woche), wann er am Himmel
 * steht, dass er sich herbeirufen lässt, dass er Monster stärkt (einmal) und dass nur gestärkte Monster Splitter fallen lassen. Die
 * Tests stellen die Uhr des Blutmonds und laufen darum in einem eigenen Durchgang.
 */
final class BloodMoonGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SCHEDULE =
            ModGameTests.TEST_FUNCTIONS.register("blood_moon_schedule", () -> BloodMoonGameTests::schedule);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> EMPOWER =
            ModGameTests.TEST_FUNCTIONS.register("blood_moon_empower", () -> BloodMoonGameTests::empower);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARDS =
            ModGameTests.TEST_FUNCTIONS.register("blood_moon_shards", () -> BloodMoonGameTests::shards);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SLEEPERS =
            ModGameTests.TEST_FUNCTIONS.register("blood_moon_sleepers", () -> BloodMoonGameTests::sleepers);

    private BloodMoonGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(KingdomsAtWar.id("blood_moon"));
        for (var test : List.of(SCHEDULE, EMPOWER, SHARDS, SLEEPERS)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
            }
        }
    }

    /**
     * Nur bei Vollmond (jeder achte Tag), frühestens am achten Tag, im Schnitt jeder dritte Vollmond, immer gleich für dieselbe Welt;
     * am Himmel vom Einbruch der Nacht bis zur Morgendämmerung. Geplant oder herbeigerufen – nur nachts und nur in der Oberwelt.
     */
    private static void schedule(GameTestHelper helper) {
        BloodMoon.reset();
        long seed = 1234567L;
        int full = 0;
        int blood = 0;
        for (long day = 0; day < 8 * 3000; day++) {
            boolean b = BloodMoon.scheduled(seed, day);
            helper.assertTrue(!b || day % 8 == 0 && day >= BloodMoon.FIRST_DAY, "Blutmond ohne Vollmond oder in der ersten Woche: Tag " + day);
            helper.assertTrue(b == BloodMoon.scheduled(seed, day), "Der Blutmond wechselt");
            if (day % 8 == 0 && day >= BloodMoon.FIRST_DAY) {
                full++;
                if (b) {
                    blood++;
                }
            }
        }
        double share = blood / (double) full;
        helper.assertTrue(share > 0.27 && share < 0.40, "Nicht jeder dritte Vollmond: " + share);
        helper.assertTrue(BloodMoon.night(12600L) && BloodMoon.night(18000L) && BloodMoon.night(23399L) && !BloodMoon.night(12599L)
                && !BloodMoon.night(23400L) && !BloodMoon.night(6000L) && BloodMoon.night(24000L * 9 + 20000L), "Die Nacht des Blutmonds");
        // in dieser Welt: eine Blutmondnacht und ein gewöhnlicher Vollmond
        ServerLevel level = helper.getLevel();
        long blood8 = -1;
        long plain8 = -1;
        for (long day = 8; day < 8 * 200 && (blood8 < 0 || plain8 < 0); day += 8) {
            if (BloodMoon.scheduled(level.getSeed(), day)) {
                blood8 = blood8 < 0 ? day : blood8;
            } else {
                plain8 = plain8 < 0 ? day : plain8;
            }
        }
        helper.assertTrue(blood8 > 0 && plain8 > 0, "Keine Blutmondnacht in 200 Vollmonden");
        try {
            BloodMoon.testClock = blood8 * 24000L + 18000L;
            helper.assertTrue(BloodMoon.active(level), "In der Blutmondnacht scheint er nicht");
            BloodMoon.testClock = blood8 * 24000L + 6000L;
            helper.assertFalse(BloodMoon.active(level), "Der Blutmond scheint am Tag");
            BloodMoon.testClock = plain8 * 24000L + 18000L;
            helper.assertFalse(BloodMoon.active(level), "Jeder Vollmond ist ein Blutmond");
            BloodMoon.force(level, true);
            helper.assertTrue(BloodMoon.active(level), "Der herbeigerufene Blutmond scheint nicht");
            BloodMoon.force(level, false);
            helper.assertFalse(BloodMoon.active(level), "Der Blutmond lässt sich nicht fortschicken");
            ServerLevel nether = level.getServer().getLevel(Level.NETHER);
            BloodMoon.testClock = blood8 * 24000L + 18000L;
            helper.assertTrue(nether == null || !BloodMoon.active(nether), "Der Blutmond scheint im Nether");
        } finally {
            BloodMoon.reset();
        }
        helper.succeed();
    }

    /** Ein Monster des Blutmonds: 40 % mehr Leben (voll), ein Viertel mehr Schaden, das Schlagwort – und nur einmal. */
    private static void empower(GameTestHelper helper) {
        floor(helper);
        Mob zombie = helper.spawn(ModEntities.ZOMBIE.get(), new BlockPos(4, 1, 4));
        double health = zombie.getAttributeBaseValue(Attributes.MAX_HEALTH);
        double damage = zombie.getAttributeValue(Attributes.ATTACK_DAMAGE);
        BloodMoon.empower(zombie);
        BloodMoon.empower(zombie);
        helper.assertTrue(Math.abs(zombie.getMaxHealth() - health * 1.4) < 1.0e-3, "Leben: " + zombie.getMaxHealth() + " statt " + health * 1.4);
        helper.assertTrue(Math.abs(zombie.getHealth() - zombie.getMaxHealth()) < 1.0e-3, "Nicht mit vollem Leben");
        helper.assertTrue(zombie.getAttributeValue(Attributes.ATTACK_DAMAGE) > damage * 1.2, "Kein stärkerer Schaden");
        helper.assertTrue(zombie.entityTags().contains(BloodMoon.TAG), "Ohne Schlagwort");
        zombie.discard();
        helper.succeed();
    }

    /**
     * Niemand heißt niemand (seit 3.2.1): Ein Dorfbewohner, der nachts im Bett liegt, schläft weiter – bis der Blutmond aufgeht; dann
     * steht er auf, und solange er scheint, legt sich keiner hin.
     */
    private static void sleepers(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        helper.setTime(18000);
        BlockPos head = new BlockPos(4, 1, 4);
        net.minecraft.world.level.block.state.BlockState bed = Blocks.BED.red().defaultBlockState()
                .setValue(net.minecraft.world.level.block.BedBlock.FACING, net.minecraft.core.Direction.NORTH);
        helper.setBlock(head, bed.setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD));
        helper.setBlock(head.south(), bed.setValue(net.minecraft.world.level.block.BedBlock.PART,
                net.minecraft.world.level.block.state.properties.BedPart.FOOT));
        Mob villager = helper.spawn(ModEntities.VILLAGER.get(), new BlockPos(6, 1, 6));
        villager.setNoAi(true);
        villager.startSleeping(helper.absolutePos(head));
        long blood = -1;
        for (long day = 8; day < 8 * 200 && blood < 0; day += 8) {
            if (BloodMoon.scheduled(level.getSeed(), day)) {
                blood = day;
            }
        }
        long night = blood * 24000L + 18000L;
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(villager.isSleeping(), "Der Dorfbewohner steht ohne Blutmond auf");
            helper.assertFalse(BloodMoon.sleepless(level), "Schon ohne Blutmond darf keiner schlafen");
            BloodMoon.testClock = night;
            helper.assertTrue(BloodMoon.sleepless(level), "Unter dem Blutmond darf man sich noch hinlegen");
        });
        helper.runAfterDelay(16, () -> {
            try {
                helper.assertFalse(villager.isSleeping(), "Der Dorfbewohner schläft unter dem Blutmond weiter");
            } finally {
                BloodMoon.reset();
            }
            villager.discard();
            helper.succeed();
        });
    }

    /** Nur ein Monster des Blutmonds, das ein Spieler besiegt, lässt den Splitter fallen. */
    private static void shards(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BloodMoon.testShardChance = 1.0f;
        try {
            Mob plain = helper.spawn(ModEntities.ZOMBIE.get(), new BlockPos(2, 1, 2));
            Mob empowered = helper.spawn(ModEntities.ZOMBIE.get(), new BlockPos(6, 1, 6));
            BloodMoon.empower(empowered);
            Mob alone = helper.spawn(ModEntities.ZOMBIE.get(), new BlockPos(6, 1, 2));
            BloodMoon.empower(alone);
            plain.hurtServer(level, level.damageSources().playerAttack(player), 1000.0f);
            empowered.hurtServer(level, level.damageSources().playerAttack(player), 1000.0f);
            alone.hurtServer(level, level.damageSources().generic(), 1000.0f);
        } finally {
            BloodMoon.testShardChance = -1.0f;
        }
        helper.runAfterDelay(2, () -> {
            AABB arena = new AABB(helper.absolutePos(BlockPos.ZERO)).expandTowards(9, 6, 9);
            List<ItemEntity> shards = level.getEntitiesOfClass(ItemEntity.class, arena, item -> item.getItem().is(Sky.BLOOD_MOON_SHARD.get()));
            helper.assertTrue(shards.size() == 1, "Splitter: " + shards.size() + " statt 1");
            helper.assertTrue(shards.get(0).distanceToSqr(helper.absoluteVec(new net.minecraft.world.phys.Vec3(6.5, 1, 6.5))) < 4.0,
                    "Der Splitter fiel nicht beim gestärkten Monster");
            for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, arena)) {
                item.discard();
            }
            helper.succeed();
        });
    }
}
