package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.ShroomWalker;
import io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.SporePuffer;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.fungal.PuffballBlock;
import io.github.sirschrolli.kingdomsatwar.registry.FungalGear;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Die Pilzhöhle (3.3.5): Der Riesenbovist braucht festen Boden, pufft jedem ringsum Sporen ins Gesicht (danach liegt er schlaff, bis er
 * nachwächst), fängt einen Sturz weich ab und gibt mit Behutsamkeit sich selbst. Der Sporenbovist hinterlässt Sporenwolken – beim Puffen
 * und wenn er stirbt –, und seine Sporen schaden ihm nicht. Der Schreitpilz hält sein Ziel mit Wurzeln fest und wächst auf Myzel nach.
 */
final class FungalGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PUFFBALL =
            ModGameTests.TEST_FUNCTIONS.register("fungal_puffball", () -> FungalGameTests::puffball);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PUFFER =
            ModGameTests.TEST_FUNCTIONS.register("fungal_puffer", () -> FungalGameTests::puffer);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WALKER =
            ModGameTests.TEST_FUNCTIONS.register("fungal_walker", () -> FungalGameTests::walker);

    private FungalGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(PUFFBALL, PUFFER, WALKER)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 400, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    /** Ein Boden (y = 0), darüber frei; keine Wesen außer Spielern. */
    private static void floor(GameTestHelper helper, Block ground, int height) {
        for (int x = 0; x <= 8; x++) {
            for (int z = 0; z <= 8; z++) {
                helper.setBlock(new BlockPos(x, 0, z), ground);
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

    // =====================================================================================
    // der Riesenbovist
    // =====================================================================================

    private static void puffball(GameTestHelper helper) {
        floor(helper, Blocks.STONE, 5);
        ServerLevel level = helper.getLevel();
        List<String> problems = new ArrayList<>();
        Block block = FungalGear.PUFFBALL.get();
        BlockPos ball = new BlockPos(4, 1, 4);
        helper.setBlock(ball, block.defaultBlockState());
        // ein zweiter verliert seinen Boden: Er zerfällt
        BlockPos loose = new BlockPos(1, 1, 7);
        helper.setBlock(loose, block.defaultBlockState());
        helper.setBlock(loose.below(), Blocks.AIR);
        if (!helper.getBlockState(loose).isAir()) {
            problems.add("Ein Bovist ohne Boden blieb stehen");
        }
        // die Beute: mit Behutsamkeit er selbst, sonst nie
        BlockState plump = block.defaultBlockState();
        BlockPos at = helper.absolutePos(ball);
        ItemStack careful = new ItemStack(Items.IRON_SHOVEL);
        careful.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1);
        if (Block.getDrops(plump, level, at, null, null, careful).stream().noneMatch(s -> s.is(block.asItem()))) {
            problems.add("Mit Behutsamkeit gibt der Bovist sich nicht selbst");
        }
        for (int k = 0; k < 20; k++) {
            if (Block.getDrops(plump, level, at, null).stream().anyMatch(s -> s.is(block.asItem()))) {
                problems.add("Ohne Behutsamkeit gibt der Bovist sich selbst");
                break;
            }
        }

        ServerPlayer hero = MageGameTests.survivalPlayer(helper, "Pilzstupser", new EmbeddedChannel[1], 0);
        DungeonGameTests.vulnerable(hero);
        DungeonGameTests.teleport(hero, helper.absolutePos(new BlockPos(6, 1, 4)));
        Runnable cleanup = () -> level.getServer().getPlayerList().remove(hero);
        try {
            // er pufft: der Spieler zwei Blöcke daneben bekommt die Sporen ab, der Bovist liegt schlaff
            if (!PuffballBlock.puff(level, at, helper.getBlockState(ball))) {
                problems.add("Der Bovist pufft nicht");
            }
            if (!helper.getBlockState(ball).getValue(PuffballBlock.PUFFED)) {
                problems.add("Nach dem Puff ist der Bovist nicht schlaff");
            }
            if (!hero.hasEffect(MobEffects.NAUSEA)) {
                problems.add("Die Sporen machen dem Spieler daneben nicht übel");
            }
            if (PuffballBlock.puff(level, at, helper.getBlockState(ball))) {
                problems.add("Ein schlaffer Bovist pufft gleich noch einmal");
            }
            // ein Sturz aus zehn Blöcken: weich wie auf Heu
            hero.setHealth(20.0f);
            block.fallOn(level, helper.getBlockState(ball), at, hero, 10.0);
            float lost = 20.0f - hero.getHealth();
            if (lost > 3.0f) {
                problems.add(String.format(Locale.ROOT, "Ein Sturz auf den Bovist kostet %.1f Leben", lost));
            }
        } catch (RuntimeException e) {
            cleanup.run();
            throw e;
        }
        // nach einer Weile bläht er sich wieder auf
        helper.runAfterDelay(PuffballBlock.REGROW_TICKS + 20, () -> {
            BlockState state = helper.getBlockState(ball);
            if (!state.is(block) || state.getValue(PuffballBlock.PUFFED)) {
                problems.add("Der Bovist wächst nicht nach (" + state + ")");
            }
            cleanup.run();
            finish(helper, problems);
        });
    }

    // =====================================================================================
    // der Sporenbovist
    // =====================================================================================

    private static void puffer(GameTestHelper helper) {
        floor(helper, Blocks.STONE, 5);
        ServerLevel level = helper.getLevel();
        List<String> problems = new ArrayList<>();
        SporePuffer puffer = (SporePuffer) helper.spawn(ModEntities.SPORE_PUFFER.get(), new BlockPos(2, 1, 4));
        puffer.setPersistenceRequired();
        Mob target = helper.spawnWithNoFreeWill(ModEntities.SOLDIERS.get(SoldierType.KNIGHT).get(), new BlockPos(5, 1, 4));
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400.0);
        target.setHealth(400.0f);
        AABB around = new AABB(helper.absolutePos(new BlockPos(4, 1, 4))).inflate(8.0);
        helper.runAfterDelay(2, () -> {
            puffer.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1));
            puffer.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 100, 0));
            if (puffer.hasEffect(MobEffects.POISON) || puffer.hasEffect(MobEffects.NAUSEA)) {
                problems.add("Gift oder Übelkeit wirken auf den Sporenbovist");
            }
            puffer.resetCooldowns();
            puffer.force(0, target);
        });
        helper.runAfterDelay(40, () -> {
            List<AreaEffectCloud> clouds = level.getEntitiesOfClass(AreaEffectCloud.class, around, c -> c.getOwner() == puffer);
            if (clouds.isEmpty()) {
                problems.add("Die Sporenwolke blieb aus");
            }
            clouds.forEach(Entity::discard);
            // er stirbt: ein letzter Puff
            puffer.hurtServer(level, level.damageSources().generic(), 1000.0f);
        });
        helper.runAfterDelay(48, () -> {
            if (level.getEntitiesOfClass(AreaEffectCloud.class, around).isEmpty()) {
                problems.add("Stirbt der Sporenbovist, bleibt keine Sporenwolke");
            }
            level.getEntitiesOfClass(AreaEffectCloud.class, around).forEach(Entity::discard);
            puffer.discard();
            target.discard();
            finish(helper, problems);
        });
    }

    // =====================================================================================
    // der Schreitpilz
    // =====================================================================================

    private static void walker(GameTestHelper helper) {
        floor(helper, Blocks.MYCELIUM, 5);
        ServerLevel level = helper.getLevel();
        List<String> problems = new ArrayList<>();
        ShroomWalker walker = (ShroomWalker) helper.spawn(ModEntities.SHROOM_WALKER.get(), new BlockPos(1, 1, 4));
        walker.setPersistenceRequired();
        Mob target = helper.spawnWithNoFreeWill(ModEntities.SOLDIERS.get(SoldierType.KNIGHT).get(), new BlockPos(7, 1, 4));
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400.0);
        target.setHealth(400.0f);
        // ein zweiter, ohne Willen, angeschlagen auf dem Myzel: er wächst nach
        ShroomWalker sore = (ShroomWalker) helper.spawnWithNoFreeWill(ModEntities.SHROOM_WALKER.get(), new BlockPos(4, 1, 1));
        sore.setHealth(20.0f);
        helper.runAfterDelay(2, () -> {
            walker.resetCooldowns();
            walker.force(1, target);
        });
        helper.runAfterDelay(30, () -> {
            MobEffectInstance slow = target.getEffect(MobEffects.SLOWNESS);
            if (slow == null || slow.getAmplifier() < 4) {
                problems.add("Die Wurzeln halten das Ziel nicht fest (" + slow + ")");
            }
            if (target.getHealth() >= 400.0f) {
                problems.add("Die Wurzeln schürfen nicht");
            }
        });
        helper.runAfterDelay(100, () -> {
            if (sore.getHealth() < 21.0f) {
                problems.add(String.format(Locale.ROOT, "Auf Myzel wächst der Schreitpilz nicht nach (%.1f Leben)", sore.getHealth()));
            }
            walker.discard();
            sore.discard();
            target.discard();
            finish(helper, problems);
        });
    }
}
