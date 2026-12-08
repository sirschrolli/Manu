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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Der Kobold (3.4.2): Er holt sich die Fackeln, an die er herankommt (eine hoch an der Wand nicht), schlägt offenliegendes Erz heraus
 * (zurück bleibt Stein oder Tiefenschiefer, das Erz steckt in seinem Sack) und greift einem Spieler, der ihm den Rücken zukehrt, in die
 * Tasche – solange der ihn ansieht, nicht. Stirbt er, fällt alles aus seinem Sack; mit Beute verschwindet er nicht von selbst.
 */
final class KoboldGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TORCH =
            ModGameTests.TEST_FUNCTIONS.register("kobold_torch", () -> KoboldGameTests::torch);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORE =
            ModGameTests.TEST_FUNCTIONS.register("kobold_ore", () -> KoboldGameTests::ore);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PICKPOCKET =
            ModGameTests.TEST_FUNCTIONS.register("kobold_pickpocket", () -> KoboldGameTests::pickpocket);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WATCH =
            ModGameTests.TEST_FUNCTIONS.register("kobold_watch", () -> KoboldGameTests::watch);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LOOT =
            ModGameTests.TEST_FUNCTIONS.register("kobold_loot", () -> KoboldGameTests::loot);

    private KoboldGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(TORCH, ORE, PICKPOCKET, WATCH, LOOT)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 700, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Ein Testspieler im Überlebensmodus (der Testspieler von Minecraft ist immer im Kreativmodus – den bestiehlt er nicht). */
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

    private static Kobold kobold(GameTestHelper helper, BlockPos rel) {
        ServerLevel level = helper.getLevel();
        Kobold kobold = Legends.KOBOLD.get().create(level, EntitySpawnReason.SPAWN_ITEM_USE);
        BlockPos at = helper.absolutePos(rel);
        kobold.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0f, 0.0f);
        kobold.finalizeSpawn(level, level.getCurrentDifficultyAt(at), EntitySpawnReason.SPAWN_ITEM_USE, null);
        level.addFreshEntity(kobold);
        return kobold;
    }

    /** Eine Mauer rings um die Arena (zwei Blöcke hoch), damit niemand davonläuft. */
    private static void walls(GameTestHelper helper) {
        for (int i = 0; i <= 8; i++) {
            for (int y = 1; y <= 2; y++) {
                helper.setBlock(new BlockPos(i, y, 0), Blocks.STONE);
                helper.setBlock(new BlockPos(i, y, 8), Blocks.STONE);
                helper.setBlock(new BlockPos(0, y, i), Blocks.STONE);
                helper.setBlock(new BlockPos(8, y, i), Blocks.STONE);
            }
        }
    }

    private static int count(ItemStack[] stacks, Item item) {
        int n = 0;
        for (ItemStack stack : stacks) {
            if (stack.is(item)) {
                n += stack.getCount();
            }
        }
        return n;
    }

    private static int sack(Kobold kobold, Item item) {
        return count(kobold.sack().getItems().toArray(new ItemStack[0]), item);
    }

    private static int pocket(ServerPlayer player, Item item) {
        int n = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(item)) {
                n += stack.getCount();
            }
        }
        return n;
    }

    // =====================================================================================
    // Fackeln und Erz
    // =====================================================================================

    /** Die Fackel auf dem Boden holt er sich (und trägt sie in der Hand); die hoch oben auf dem Pfeiler erreicht er nicht. */
    private static void torch(GameTestHelper helper) {
        walls(helper);
        helper.setBlock(new BlockPos(6, 1, 3), Blocks.TORCH);
        for (int y = 1; y <= 3; y++) {
            helper.setBlock(new BlockPos(6, y, 6), Blocks.STONE);
        }
        helper.setBlock(new BlockPos(6, 4, 6), Blocks.SOUL_TORCH);
        Kobold kobold = kobold(helper, new BlockPos(2, 1, 4));
        helper.succeedWhen(() -> {
            helper.assertBlockPresent(Blocks.AIR, new BlockPos(6, 1, 3));
            helper.assertTrue(sack(kobold, Items.TORCH) == 1, "Die Fackel steckt nicht in seinem Sack");
            helper.assertTrue(kobold.torchKind() == Kobold.TORCH_FIRE, "Er trägt die gestohlene Fackel nicht in der Hand");
            helper.assertBlockPresent(Blocks.SOUL_TORCH, new BlockPos(6, 4, 6));
            helper.assertTrue(kobold.isAlive() && kobold.requiresCustomPersistence(), "Mit Beute würde er verschwinden");
            kobold.discard();
        });
    }

    /** Offenliegendes Erz schlägt er heraus: Eisenerz wird Stein, Tiefenschiefer-Eisenerz Tiefenschiefer, das rohe Eisen ist im Sack. */
    private static void ore(GameTestHelper helper) {
        walls(helper);
        helper.setBlock(new BlockPos(6, 1, 3), Blocks.IRON_ORE);
        helper.setBlock(new BlockPos(6, 1, 6), Blocks.DEEPSLATE_IRON_ORE);
        Kobold kobold = kobold(helper, new BlockPos(2, 1, 4));
        helper.succeedWhen(() -> {
            helper.assertBlockPresent(Blocks.STONE, new BlockPos(6, 1, 3));
            helper.assertBlockPresent(Blocks.DEEPSLATE, new BlockPos(6, 1, 6));
            helper.assertTrue(sack(kobold, Items.RAW_IRON) >= 2, "Das rohe Eisen steckt nicht in seinem Sack: " + kobold.sack());
            helper.assertTrue(!kobold.isDigging(), "Er gräbt weiter, obwohl das Erz heraus ist");
            kobold.discard();
        });
    }

    // =====================================================================================
    // Taschendiebstahl
    // =====================================================================================

    /** Wer ihm den Rücken zukehrt, dem schleicht er nach und greift ihm in die Tasche – dann rennt er davon. */
    private static void pickpocket(GameTestHelper helper) {
        walls(helper);
        ServerPlayer player = player(helper, "test-kobold-pocket", helper.absoluteVec(new Vec3(6.5, 1, 4.5)), -90.0f);
        player.getInventory().setItem(0, new ItemStack(Items.TORCH, 16));
        Kobold kobold = kobold(helper, new BlockPos(2, 1, 4));
        helper.assertTrue(!kobold.isWatchedBy(player), "Er gilt als gesehen, obwohl der Spieler wegschaut");
        helper.succeedWhen(() -> {
            int left = pocket(player, Items.TORCH);
            helper.assertTrue(left < 16, "Er greift dem Spieler nicht in die Tasche");
            helper.assertTrue(left >= 10 && sack(kobold, Items.TORCH) == 16 - left,
                    "Er stiehlt zu viel oder es landet nicht in seinem Sack: " + left + " / " + kobold.sack());
            helper.assertTrue(kobold.shuns(player), "Nach dem Diebstahl läuft er nicht davon");
            kobold.discard();
            leave(player);
        });
    }

    /** Solange der Spieler ihn ansieht, stiehlt er nicht („Ochs am Berg“); kaum schaut er weg, greift der Kobold zu. */
    private static void watch(GameTestHelper helper) {
        walls(helper);
        ServerPlayer player = player(helper, "test-kobold-watch", helper.absoluteVec(new Vec3(6.5, 1, 4.5)), 90.0f);
        player.getInventory().setItem(0, new ItemStack(Items.RAW_GOLD, 8));
        Kobold kobold = kobold(helper, new BlockPos(2, 1, 4));
        helper.assertTrue(kobold.isWatchedBy(player), "Er gilt nicht als gesehen, obwohl der Spieler zu ihm hinschaut");
        helper.startSequence().thenIdle(120).thenExecute(() -> {
            helper.assertTrue(pocket(player, Items.RAW_GOLD) == 8, "Er stiehlt, obwohl der Spieler ihn ansieht");
            player.setYRot(-90.0f);
            player.setYHeadRot(-90.0f);
        }).thenWaitUntil(() -> helper.assertTrue(pocket(player, Items.RAW_GOLD) < 8, "Er stiehlt nicht, als der Spieler wegschaut"))
                .thenExecute(() -> {
                    helper.assertTrue(sack(kobold, Items.RAW_GOLD) == 8 - pocket(player, Items.RAW_GOLD), "Das Gold ist nicht in seinem Sack");
                    kobold.discard();
                    leave(player);
                }).thenSucceed();
    }

    // =====================================================================================
    // Beute
    // =====================================================================================

    /** Stirbt er, fällt alles aus seinem Sack; ohne Beute darf er verschwinden, mit Beute nicht. */
    private static void loot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Kobold kobold = kobold(helper, new BlockPos(4, 1, 4));
        kobold.setNoAi(true);
        helper.assertTrue(!kobold.requiresCustomPersistence(), "Ohne Beute verschwindet er nie");
        kobold.stash(new ItemStack(Items.TORCH, 5));
        kobold.stash(new ItemStack(Items.RAW_COPPER, 3));
        helper.assertTrue(kobold.lootCount() == 8 && kobold.torchKind() == Kobold.TORCH_FIRE, "Der Sack zählt falsch: " + kobold.lootCount());
        helper.assertTrue(kobold.requiresCustomPersistence(), "Mit Beute verschwindet er");
        AABB around = new AABB(helper.absolutePos(new BlockPos(4, 1, 4))).inflate(3.0);
        kobold.kill(level);
        List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, around);
        ItemStack[] stacks = drops.stream().map(ItemEntity::getItem).toArray(ItemStack[]::new);
        helper.assertTrue(count(stacks, Items.TORCH) == 5 && count(stacks, Items.RAW_COPPER) == 3,
                "Aus seinem Sack fällt nicht alles heraus: " + drops.stream().map(e -> e.getItem().toString()).toList());
        drops.forEach(net.minecraft.world.entity.Entity::discard);
        helper.succeed();
    }
}
