package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.creature.kobold.Kobold;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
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
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Tests zu Version 1.1, Wesen: Der Kobold rennt immer davon. */
final class Fix11WesenGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KOBOLD_RUN =
            ModGameTests.TEST_FUNCTIONS.register("fix11_kobold_run", () -> Fix11WesenGameTests::koboldRun);

    private Fix11WesenGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(KOBOLD_RUN)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 400, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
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

    /** Steinboden mit einer Mauer ringsum (zwei Blöcke hoch): Niemand läuft davon. */
    private static void yard(GameTestHelper helper) {
        for (int x = 0; x <= 8; x++) {
            for (int z = 0; z <= 8; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
                if (x == 0 || z == 0 || x == 8 || z == 8) {
                    helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                    helper.setBlock(new BlockPos(x, 2, z), Blocks.STONE);
                }
            }
        }
    }

    // =====================================================================================
    // Der Kobold
    // =====================================================================================

    /**
     * Er rennt davon, auch wenn ihn niemand ansieht, schleicht nicht und bleibt nicht stehen: In zehn Sekunden mit einem Spieler im selben
     * engen Hof ist er immer wieder unterwegs – und zuerst einmal fort von ihm. (Bis 1.0 kam er näher, sobald man wegschaute.)
     */
    private static void koboldRun(GameTestHelper helper) {
        yard(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper, "test-kobold-run", helper.absoluteVec(new Vec3(1.5, 1, 1.5)), 135.0f);     // er schaut in die Ecke
        player.getInventory().setItem(0, new ItemStack(Items.TORCH, 16));
        Kobold kobold = Legends.KOBOLD.get().create(level, EntitySpawnReason.SPAWN_ITEM_USE);
        Vec3 at = helper.absoluteVec(new Vec3(3.5, 1, 3.5));
        kobold.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        level.addFreshEntity(kobold);
        int[] seen = new int[3];        // Ticks, davon in Bewegung, davon geduckt
        double[] last = {at.x, at.z, 0.0};
        helper.onEachTick(() -> {
            if (kobold.isRemoved()) {
                return;
            }
            seen[0]++;
            double step = Math.hypot(kobold.getX() - last[0], kobold.getZ() - last[1]);
            seen[1] += step > 0.04 ? 1 : 0;
            seen[2] += kobold.isProwling() ? 1 : 0;
            last[0] = kobold.getX();
            last[1] = kobold.getZ();
            last[2] = Math.max(last[2], kobold.distanceTo(player));
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(last[2] > 5.5, "er rennt nicht fort (weiteste Entfernung " + last[2] + ")"))
                .thenWaitUntil(() -> helper.assertTrue(seen[0] >= 200, "zehn Sekunden sind noch nicht um"))
                .thenExecute(() -> {
                    helper.assertTrue(seen[1] > seen[0] * 0.4,"er bleibt stehen, obwohl jemand da ist (" + seen[1] + " von " + seen[0] + " Ticks in Bewegung)");
                    helper.assertTrue(seen[2] == 0, "er schleicht noch (" + seen[2] + " Ticks)");
                    kobold.discard();
                    leave(player);
                })
                .thenSucceed();
    }
}
