package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.clockwork.SpringPlateBlock;
import io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.ClockworkSoldier;
import io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.GearRoller;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.ClockworkGear;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Das Uhrwerk (3.3.6): Die Sprungfeder schleudert, wer auf sie tritt, hoch und voran (wer schleicht, nicht), fängt einen Sturz ab und ist
 * nach einer Weile wieder gespannt. Der Aufziehsoldat läuft irgendwann ab – dann steht er still und nimmt mehr Schaden –, bis der
 * Schlüssel ihn wieder aufgezogen hat. Der Zahnradroller rollt sein Ziel um und lähmt mit seinen Funken, wer ihm zu nahe kommt.
 */
final class ClockworkGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SPRING =
            ModGameTests.TEST_FUNCTIONS.register("clockwork_spring_plate", () -> ClockworkGameTests::spring);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SOLDIER =
            ModGameTests.TEST_FUNCTIONS.register("clockwork_soldier", () -> ClockworkGameTests::soldier);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ROLLER =
            ModGameTests.TEST_FUNCTIONS.register("clockwork_roller", () -> ClockworkGameTests::roller);

    private ClockworkGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(SPRING, SOLDIER, ROLLER)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 400, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    /** Ein Boden aus Stein (y = 0), darüber frei; keine Wesen außer Spielern. */
    private static void floor(GameTestHelper helper, int height) {
        for (int x = 0; x <= 8; x++) {
            for (int z = 0; z <= 8; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
                for (int y = 1; y <= height; y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }
        for (Entity e : helper.getLevel().getEntities((Entity) null, new AABB(helper.absolutePos(BlockPos.ZERO)).expandTowards(9.0, 9.0, 9.0),
                e -> !(e instanceof ServerPlayer))) {
            e.discard();
        }
    }

    private static void finish(GameTestHelper helper, List<String> problems) {
        if (problems.isEmpty()) {
            helper.succeed();
        } else {
            helper.fail(String.join("; ", problems));
        }
    }

    /** Ein Ritter ohne eigenen Willen, der viel aushält (als Ziel). */
    private static Mob dummy(GameTestHelper helper, BlockPos at) {
        Mob target = helper.spawnWithNoFreeWill(ModEntities.SOLDIERS.get(SoldierType.KNIGHT).get(), at);
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400.0);
        target.setHealth(400.0f);
        return target;
    }

    // =====================================================================================
    // die Sprungfeder
    // =====================================================================================

    private static void spring(GameTestHelper helper) {
        floor(helper, 12);
        ServerLevel level = helper.getLevel();
        List<String> problems = new ArrayList<>();
        Block block = ClockworkGear.SPRING_PLATE.get();
        BlockPos plate = new BlockPos(4, 1, 4);
        helper.setBlock(plate, block.defaultBlockState());
        // ohne festen Boden hält sie sich nicht
        BlockPos loose = new BlockPos(1, 1, 7);
        helper.setBlock(loose, block.defaultBlockState());
        helper.setBlock(loose.below(), Blocks.AIR);
        if (!helper.getBlockState(loose).isAir()) {
            problems.add("Eine Sprungfeder ohne Boden blieb liegen");
        }

        ServerPlayer hero = MageGameTests.survivalPlayer(helper, "Federspringer", new EmbeddedChannel[1], 0);
        DungeonGameTests.vulnerable(hero);
        DungeonGameTests.teleport(hero, helper.absolutePos(new BlockPos(6, 1, 6)));
        Runnable cleanup = () -> level.getServer().getPlayerList().remove(hero);
        try {
            // wer schleicht oder fliegt, den schleudert sie nicht
            hero.setShiftKeyDown(true);
            if (SpringPlateBlock.launches(hero)) {
                problems.add("Die Sprungfeder schleudert auch, wer schleicht");
            }
            hero.setShiftKeyDown(false);
            if (!SpringPlateBlock.launches(hero)) {
                problems.add("Die Sprungfeder schleudert einen Spieler nicht");
            }
            // ein Sturz aus zwölf Blöcken: abgefangen
            hero.setHealth(20.0f);
            block.fallOn(level, helper.getBlockState(plate), helper.absolutePos(plate), hero, 12.0);
            float lost = 20.0f - hero.getHealth();
            if (lost > 0.01f) {
                problems.add(String.format(Locale.ROOT, "Ein Sturz auf die Sprungfeder kostet %.1f Leben", lost));
            }
        } catch (RuntimeException e) {
            cleanup.run();
            throw e;
        }
        cleanup.run();

        // ein Ritter fällt auf die Feder: Sie schleudert ihn hoch, steht dann hoch und ist nach einer Weile wieder gespannt
        Mob knight = helper.spawn(ModEntities.SOLDIERS.get(SoldierType.KNIGHT).get(), new BlockPos(4, 2, 4));
        knight.setPersistenceRequired();
        double floorY = helper.absolutePos(plate).getY();
        double[] highest = {knight.getY()};
        boolean[] sprung = {false};
        for (int t = 1; t <= 30; t++) {
            helper.runAfterDelay(t, () -> {
                highest[0] = Math.max(highest[0], knight.getY());
                sprung[0] |= helper.getBlockState(plate).is(block) && helper.getBlockState(plate).getValue(SpringPlateBlock.SPRUNG);
            });
        }
        helper.runAfterDelay(31, () -> {
            if (highest[0] - floorY < 2.5) {
                problems.add(String.format(Locale.ROOT, "Die Sprungfeder schleudert den Ritter nur %.1f Blöcke hoch", highest[0] - floorY));
            }
            if (!sprung[0]) {
                problems.add("Die Sprungfeder steht nach dem Sprung nicht hoch");
            }
            knight.discard();
        });
        helper.runAfterDelay(31 + SpringPlateBlock.RELOAD_TICKS + 10, () -> {
            if (!helper.getBlockState(plate).is(block) || helper.getBlockState(plate).getValue(SpringPlateBlock.SPRUNG)) {
                problems.add("Die Sprungfeder spannt sich nicht wieder (" + helper.getBlockState(plate) + ")");
            }
            finish(helper, problems);
        });
    }

    // =====================================================================================
    // der Aufziehsoldat
    // =====================================================================================

    private static void soldier(GameTestHelper helper) {
        floor(helper, 5);
        ServerLevel level = helper.getLevel();
        List<String> problems = new ArrayList<>();
        ClockworkSoldier soldier = (ClockworkSoldier) helper.spawn(ModEntities.CLOCKWORK_SOLDIER.get(), new BlockPos(2, 1, 4));
        soldier.setPersistenceRequired();
        // ein zweiter, ohne Willen, zum Vergleich: so viel nimmt er, wenn er nicht abgelaufen ist
        ClockworkSoldier wound = (ClockworkSoldier) helper.spawnWithNoFreeWill(ModEntities.CLOCKWORK_SOLDIER.get(), new BlockPos(2, 1, 1));
        Mob target = dummy(helper, new BlockPos(7, 1, 4));
        helper.runAfterDelay(2, () -> {
            soldier.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1));
            if (soldier.hasEffect(MobEffects.POISON)) {
                problems.add("Gift wirkt auf den Aufziehsoldaten");
            }
            soldier.resetCooldowns();
            soldier.force(2, target);
        });
        float[] normal = {0.0f};
        float[] ranDown = {0.0f};
        helper.runAfterDelay(10, () -> {
            if (!soldier.runningDown()) {
                problems.add("Der Aufziehsoldat läuft nicht ab");
            }
            float before = wound.getHealth();
            wound.hurtServer(level, level.damageSources().magic(), 8.0f);
            normal[0] = before - wound.getHealth();
            before = soldier.getHealth();
            soldier.hurtServer(level, level.damageSources().magic(), 8.0f);
            ranDown[0] = before - soldier.getHealth();
            if (ranDown[0] < normal[0] * ClockworkSoldier.RUN_DOWN_DAMAGE - 0.1f) {
                problems.add(String.format(Locale.ROOT, "Abgelaufen nimmt der Aufziehsoldat nicht mehr Schaden (%.1f statt %.1f)", ranDown[0],
                        normal[0]));
            }
        });
        helper.runAfterDelay(14 + ClockworkSoldier.RUN_DOWN_TICKS, () -> {
            if (soldier.runningDown()) {
                problems.add("Der Aufziehsoldat wird nicht wieder aufgezogen");
            }
            soldier.discard();
            wound.discard();
            target.discard();
            finish(helper, problems);
        });
    }

    // =====================================================================================
    // der Zahnradroller
    // =====================================================================================

    private static void roller(GameTestHelper helper) {
        floor(helper, 5);
        List<String> problems = new ArrayList<>();
        // einer rollt von weitem an …
        GearRoller roller = (GearRoller) helper.spawn(ModEntities.GEAR_ROLLER.get(), new BlockPos(1, 1, 5));
        roller.setPersistenceRequired();
        Mob target = dummy(helper, new BlockPos(7, 1, 5));
        // … ein anderer schlägt Funken, und wer ihm zu nahe steht, ist gelähmt
        GearRoller sparker = (GearRoller) helper.spawn(ModEntities.GEAR_ROLLER.get(), new BlockPos(1, 1, 1));
        sparker.setPersistenceRequired();
        Mob near = dummy(helper, new BlockPos(3, 1, 1));
        boolean[] rolled = {false};
        helper.runAfterDelay(2, () -> {
            roller.resetCooldowns();
            roller.force(0, target);
            sparker.resetCooldowns();
            sparker.force(1, near);
        });
        for (int t = 3; t <= 50; t++) {
            helper.runAfterDelay(t, () -> rolled[0] |= roller.rolling());
        }
        helper.runAfterDelay(30, () -> {
            MobEffectInstance slow = near.getEffect(MobEffects.SLOWNESS);
            if (slow == null || slow.getAmplifier() < 2) {
                problems.add("Der Funkenschlag lähmt nicht (" + slow + ")");
            }
            if (near.getHealth() >= 400.0f) {
                problems.add("Der Funkenschlag schadet nicht");
            }
        });
        helper.runAfterDelay(60, () -> {
            if (!rolled[0]) {
                problems.add("Der Zahnradroller rollt nicht an");
            }
            if (target.getHealth() >= 400.0f) {
                problems.add(String.format(Locale.ROOT, "Der Zahnradroller rollt sein Ziel nicht um (Roller bei %.1f, Ziel bei %.1f)", roller.getX(),
                        target.getX()));
            }
            roller.discard();
            sparker.discard();
            target.discard();
            near.discard();
            finish(helper, problems);
        });
    }
}
