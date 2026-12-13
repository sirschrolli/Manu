package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.creature.yeti.Yeti;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import java.util.List;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Der Yeti (3.4.3): Wen er sieht, den warnt er brüllend und bewirft ihn dann aus der Ferne mit einem Eisbrocken – wer getroffen wird,
 * nimmt Schaden, wird langsamer und friert. Er selbst friert nicht, sinkt im Pulverschnee nicht ein, und Feuer setzt ihm anderthalbfach zu.
 * Wirft ein Spieler einen seiner Eisbrocken zurück, trifft er ihn – und bekommt den Erfolg „Zurück an den Absender“.
 */
final class YetiGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> THROW =
            ModGameTests.TEST_FUNCTIONS.register("yeti_throw", () -> YetiGameTests::hurl);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COLD =
            ModGameTests.TEST_FUNCTIONS.register("yeti_cold", () -> YetiGameTests::cold);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RETURN =
            ModGameTests.TEST_FUNCTIONS.register("yeti_return", () -> YetiGameTests::giveBack);

    private YetiGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(THROW, COLD, RETURN)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 500, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static ServerPlayer player(GameTestHelper helper, String name, Vec3 at, float yaw) {
        ServerPlayer player = MageGameTests.survivalPlayer(helper, name, new io.netty.channel.embedded.EmbeddedChannel[1], 0);
        player.connection.markClientLoaded();
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.teleportTo(player.level(), at.x, at.y, at.z, java.util.Set.of(), yaw, 0.0f, true);
        player.setHealth(player.getMaxHealth());
        player.getInventory().clearContent();
        player.level().getChunkSource().move(player);
        return player;
    }

    private static void leave(ServerPlayer player) {
        if (player.level().getServer().getPlayerList().getPlayer(player.getUUID()) != null) {
            player.level().getServer().getPlayerList().remove(player);
        }
    }

    private static Yeti yeti(GameTestHelper helper, Vec3 rel, float yaw) {
        ServerLevel level = helper.getLevel();
        Yeti yeti = Legends.YETI.get().create(level, EntitySpawnReason.SPAWN_ITEM_USE);
        Vec3 at = helper.absoluteVec(rel);
        yeti.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        yeti.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(at)), EntitySpawnReason.SPAWN_ITEM_USE, null);
        level.addFreshEntity(yeti);
        return yeti;
    }

    // =====================================================================================
    // Tests
    // =====================================================================================

    /** Aus der Ferne: Er brüllt, reißt einen Eisbrocken heraus und wirft – der Spieler nimmt Schaden, wird langsamer und friert. */
    private static void hurl(GameTestHelper helper) {
        ServerPlayer player = player(helper, "test-yeti-target", helper.absoluteVec(new Vec3(7.5, 1, 7.5)), 135.0f);
        Yeti yeti = yeti(helper, new Vec3(1.5, 1, 1.5), -45.0f);
        yeti.setTarget(player);
        helper.succeedWhen(() -> {
            helper.assertTrue(yeti.warned(player), "Er warnt den Spieler nicht (kein Brüllen)");
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "Kein Eisbrocken trifft den Spieler");
            helper.assertTrue(player.hasEffect(MobEffects.SLOWNESS), "Der Getroffene wird nicht langsamer");
            helper.assertTrue(player.getTicksFrozen() > 0, "Der Getroffene friert nicht");
            helper.assertTrue(!yeti.isHolding(), "Er hält noch einen Brocken über dem Kopf");
            yeti.discard();
            leave(player);
        });
    }

    /** Die Kälte kann ihm nichts: Er steht auf Pulverschnee, ohne einzusinken, und friert nicht; Feuer setzt ihm anderthalbfach zu. */
    private static void cold(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 2; x <= 6; x++) {
            for (int z = 2; z <= 6; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.POWDER_SNOW);
            }
        }
        Yeti yeti = yeti(helper, new Vec3(4.5, 2, 4.5), 0.0f);
        yeti.setNoAi(true);
        helper.assertTrue(!yeti.canFreeze(), "Er kann frieren");
        helper.startSequence().thenIdle(40).thenExecute(() -> {
            helper.assertTrue(yeti.getY() >= helper.absoluteVec(new Vec3(0, 2, 0)).y - 0.05, "Er sinkt im Pulverschnee ein: " + yeti.getY());
            helper.assertTrue(yeti.getTicksFrozen() == 0, "Er friert im Schnee");
            float before = yeti.getHealth();
            yeti.hurtServer(level, level.damageSources().onFire(), 4.0f);
            helper.assertTrue(Math.abs(before - yeti.getHealth() - 4.0f * Yeti.FIRE_WEAKNESS) < 0.01f,
                    "Feuer setzt ihm nicht anderthalbfach zu: " + (before - yeti.getHealth()));
            yeti.discard();
        }).thenSucceed();
    }

    /** Ein Spieler wirft einen Eisbrocken des Yetis zurück: Er trifft, der Yeti wird langsamer – und der Erfolg kommt. */
    private static void giveBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Yeti yeti = yeti(helper, new Vec3(6.5, 1, 4.5), 90.0f);
        yeti.setNoAi(true);
        ServerPlayer player = player(helper, "test-yeti-return", helper.absoluteVec(new Vec3(1.5, 1, 4.5)), -90.0f);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Legends.ICE_CHUNK_ITEM.get(), 2));
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            player.getMainHandItem().use(level, player, InteractionHand.MAIN_HAND);
            helper.assertTrue(player.getMainHandItem().getCount() == 1, "Der Wurf verbraucht keinen Eisbrocken");
        }).thenWaitUntil(() -> helper.assertTrue(yeti.getHealth() < yeti.getMaxHealth(), "Der Eisbrocken trifft den Yeti nicht"))
                .thenExecute(() -> {
                    helper.assertTrue(yeti.hasEffect(MobEffects.SLOWNESS), "Der Yeti wird nicht langsamer");
                    AdvancementHolder back = level.getServer().getAdvancements().get(KingdomsAtWar.id("adventure/yeti_return"));
                    helper.assertTrue(back != null && player.getAdvancements().getOrStartProgress(back).isDone(),
                            "Kein Erfolg „Zurück an den Absender“");
                    yeti.discard();
                    leave(player);
                }).thenSucceed();
    }
}
