package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.creature.mimic.Mimic;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Die Mimik (3.4.1): Als Truhe steht sie genau ausgerichtet, fest und reglos; wer zu lange neben ihr steht oder sie öffnen will, den
 * beißt sie, und sie erwacht. Findet sie niemanden mehr, setzt sie sich wieder als Truhe hin. Mit Gold wird sie zahm: dann folgt sie,
 * trägt Gegenstände (ihr Herr sieht hinein), wartet als Truhe und beißt Fremde. Eine verfluchte Truhe wird zur Mimik und gibt im Tod
 * deren Beute her; eine zahme nur, was man ihr anvertraut hat.
 */
final class MimicGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DISGUISE =
            ModGameTests.TEST_FUNCTIONS.register("mimic_disguise", () -> MimicGameTests::disguise);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BITE =
            ModGameTests.TEST_FUNCTIONS.register("mimic_bite", () -> MimicGameTests::bite);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REST =
            ModGameTests.TEST_FUNCTIONS.register("mimic_rest", () -> MimicGameTests::rest);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TAME =
            ModGameTests.TEST_FUNCTIONS.register("mimic_tame", () -> MimicGameTests::tame);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LOOT =
            ModGameTests.TEST_FUNCTIONS.register("mimic_loot", () -> MimicGameTests::loot);

    private MimicGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(DISGUISE, BITE, REST, TAME, LOOT)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 400, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Ein Testspieler im Überlebensmodus (der Testspieler von Minecraft ist immer im Kreativmodus – den beißt sie nicht). */
    private static ServerPlayer player(GameTestHelper helper, String name, Vec3 at, float yaw) {
        ServerPlayer player = MageGameTests.survivalPlayer(helper, name, new io.netty.channel.embedded.EmbeddedChannel[1], 0);
        player.connection.markClientLoaded();
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.teleportTo(player.level(), at.x, at.y, at.z, java.util.Set.of(), yaw, 0.0f, true);
        player.setHealth(player.getMaxHealth());
        player.level().getChunkSource().move(player);
        return player;
    }

    private static void leave(ServerPlayer player) {
        if (player.level().getServer().getPlayerList().getPlayer(player.getUUID()) != null) {
            player.level().getServer().getPlayerList().remove(player);
        }
    }

    /** Eine Mimik bei {@code rel}, so wie sie erscheint: als Truhe, genau ausgerichtet. */
    private static Mimic mimic(GameTestHelper helper, BlockPos rel) {
        ServerLevel level = helper.getLevel();
        Mimic mimic = Legends.MIMIC.get().create(level, EntitySpawnReason.SPAWN_ITEM_USE);
        BlockPos at = helper.absolutePos(rel);
        mimic.snapTo(at.getX() + 0.3, at.getY(), at.getZ() + 0.6, 37.0f, 0.0f);
        mimic.finalizeSpawn(level, level.getCurrentDifficultyAt(at), EntitySpawnReason.SPAWN_ITEM_USE, null);
        level.addFreshEntity(mimic);
        return mimic;
    }

    private static boolean centered(Mimic mimic) {
        double fx = mimic.getX() - Math.floor(mimic.getX());
        double fz = mimic.getZ() - Math.floor(mimic.getZ());
        return Math.abs(fx - 0.5) < 1.0E-3 && Math.abs(fz - 0.5) < 1.0E-3 && Math.abs(mimic.getYRot() % 90.0f) < 1.0E-3;
    }

    // =====================================================================================
    // Als Truhe
    // =====================================================================================

    /** Als Truhe steht sie genau in der Mitte ihres Blocks, fest und reglos; wer zwei Sekunden neben ihr steht, den beißt sie. */
    private static void disguise(GameTestHelper helper) {
        Mimic mimic = mimic(helper, new BlockPos(3, 1, 3));
        helper.assertTrue(mimic.isDisguised(), "Die Mimik erscheint nicht als Truhe");
        helper.assertTrue(centered(mimic), "Die Truhe steht nicht genau ausgerichtet: " + mimic.position() + " " + mimic.getYRot());
        helper.assertTrue(!mimic.isPushable() && mimic.canBeCollidedWith(null), "Die Truhe ist nicht fest wie ein Block");
        ServerPlayer player = player(helper, "test-mimic-lure", helper.absoluteVec(new Vec3(3.5, 1, 5.0)), 180.0f);
        Vec3 start = mimic.position();
        helper.startSequence().thenIdle(Mimic.LURE_TICKS / 2).thenExecute(() -> {
            helper.assertTrue(mimic.isDisguised(), "Die Mimik schnappt zu früh zu");
            // (waagrecht verglichen: dass sie sich anfangs auf den Boden setzt, zählt nicht)
            helper.assertTrue(mimic.position().multiply(1, 0, 1).distanceTo(start.multiply(1, 0, 1)) < 1.0E-3 && centered(mimic),
                    "Die Truhe rührt sich: " + start + " → " + mimic.position() + " " + mimic.getYRot());
        }).thenIdle(Mimic.LURE_TICKS).thenExecute(() -> {
            helper.assertTrue(!mimic.isDisguised(), "Wer neben ihr steht, den beißt sie nicht – sie bleibt Truhe");
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "Die Mimik beißt nicht zu");
            helper.assertTrue(mimic.getTarget() == player, "Die Mimik jagt den Gebissenen nicht");
            mimic.discard();
            leave(player);
        }).thenSucceed();
    }

    /** Wer sie öffnen will (Rechtsklick ohne Gold), den beißt sie, und sie erwacht. */
    private static void bite(GameTestHelper helper) {
        Mimic mimic = mimic(helper, new BlockPos(3, 1, 3));
        ServerPlayer player = player(helper, "test-mimic-bite", helper.absoluteVec(new Vec3(3.5, 1, 6.0)), 180.0f);
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            mimic.mobInteract(player, InteractionHand.MAIN_HAND);
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "Wer sie öffnen will, den beißt sie nicht");
            helper.assertTrue(!mimic.isDisguised() && mimic.getTarget() == player, "Nach dem Biss ist sie nicht wach");
            helper.assertTrue(!(player.containerMenu instanceof ChestMenu), "Die Mimik lässt sich öffnen wie eine Truhe");
            mimic.discard();
            leave(player);
        }).thenSucceed();
    }

    /** Ohne Ziel setzt sie sich nach einer Weile wieder als Truhe hin – genau ausgerichtet. */
    private static void rest(GameTestHelper helper) {
        Mimic mimic = mimic(helper, new BlockPos(4, 1, 4));
        mimic.setNoAi(true);                               // (sie soll niemanden aus den anderen Tests jagen)
        mimic.wake();
        mimic.snapTo(mimic.getX() + 0.27, mimic.getY(), mimic.getZ() - 0.19, 53.0f, 0.0f);
        helper.assertTrue(!mimic.isDisguised(), "Die Mimik erwacht nicht");
        helper.startSequence().thenIdle(Mimic.REST_TICKS + 10).thenExecute(() -> {
            helper.assertTrue(mimic.isDisguised(), "Ohne Ziel setzt sie sich nicht wieder als Truhe hin");
            helper.assertTrue(centered(mimic), "Die Truhe steht nicht genau ausgerichtet: " + mimic.position() + " " + mimic.getYRot());
            mimic.discard();
        }).thenSucceed();
    }

    // =====================================================================================
    // Zahm
    // =====================================================================================

    /**
     * Mit Gold in der Hand beißt sie nicht – sie frisst es und wird zahm. Dann sieht ihr Herr in sie hinein, lässt sie als Truhe warten
     * (Schleichen) und weiß sie bei sich; einen Fremden, der hineingreifen will, beißt sie.
     */
    private static void tame(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Mimic mimic = mimic(helper, new BlockPos(3, 1, 3));
        ServerPlayer owner = player(helper, "test-mimic-owner", helper.absoluteVec(new Vec3(3.5, 1, 6.0)), 180.0f);
        ServerPlayer stranger = player(helper, "test-mimic-stranger", helper.absoluteVec(new Vec3(6.0, 1, 3.5)), 90.0f);
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GOLD_INGOT, 64));
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            for (int i = 0; i < 64 && !mimic.isTame(); i++) {
                mimic.mobInteract(owner, InteractionHand.MAIN_HAND);
            }
            helper.assertTrue(owner.getHealth() >= owner.getMaxHealth(), "Wer Gold bringt, den beißt sie trotzdem");
            helper.assertTrue(mimic.isTame() && mimic.isOwnedBy(owner), "Mit Gold wird sie nicht zahm");
            helper.assertTrue(owner.getMainHandItem().getCount() < 64, "Sie frisst das Gold nicht");
            helper.assertTrue(!mimic.isDisguised(), "Zahm geworden bleibt sie Truhe");
            AdvancementHolder tamed = level.getServer().getAdvancements().get(KingdomsAtWar.id("adventure/mimic_tame"));
            helper.assertTrue(tamed != null && owner.getAdvancements().getOrStartProgress(tamed).isDone(), "Kein Erfolg „Frisst aus der Hand“");
            // ihr Herr sieht in sie hinein
            owner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            mimic.mobInteract(owner, InteractionHand.MAIN_HAND);
            helper.assertTrue(owner.containerMenu instanceof ChestMenu menu && menu.getContainer() == mimic.pack(),
                    "Ihr Herr kann nicht in sie hineinsehen");
            owner.closeContainer();
            // Schleichen und Rechtsklick: sie wartet als Truhe
            owner.setShiftKeyDown(true);
            mimic.mobInteract(owner, InteractionHand.MAIN_HAND);
            owner.setShiftKeyDown(false);
            helper.assertTrue(mimic.isOrderedToSit() && mimic.isDisguised() && centered(mimic), "Sie wartet nicht als Truhe");
            // ein Fremder will hineingreifen
            float before = stranger.getHealth();
            mimic.mobInteract(stranger, InteractionHand.MAIN_HAND);
            helper.assertTrue(stranger.getHealth() < before, "Einen Fremden beißt sie nicht");
            helper.assertTrue(!(stranger.containerMenu instanceof ChestMenu), "Ein Fremder sieht in sie hinein");
            helper.assertTrue(mimic.isTame() && mimic.isOwnedBy(owner) && owner.getHealth() >= owner.getMaxHealth(),
                    "Nach dem Biss ist sie nicht mehr zahm – oder beißt ihren Herrn");
            mimic.discard();
            leave(owner);
            leave(stranger);
        }).thenSucceed();
    }

    // =====================================================================================
    // Beute
    // =====================================================================================

    /** Eine verfluchte Truhe wird zur Mimik und gibt im Tod deren Beute her; eine zahme nur, was in ihr steckt. */
    private static void loot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(3, 1, 3));
        level.setBlock(at, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST), 3);
        ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(at);
        chest.setLootTable(BuiltInLootTables.SIMPLE_DUNGEON, 7L);
        Mimic risen = Mimic.rise(level, at, chest, null);
        helper.assertTrue(risen != null, "Aus der Truhe wird keine Mimik");
        helper.assertTrue(level.getBlockState(at).isAir(), "Die Truhe bleibt stehen");
        helper.assertTrue(!risen.isDisguised() && risen.belly() == BuiltInLootTables.SIMPLE_DUNGEON,
                "Die Mimik ist nicht wach oder hat die Beute der Truhe nicht");
        helper.assertTrue(Math.abs(risen.getYRot() - Direction.EAST.toYRot()) < 1.0E-3, "Die Mimik schaut nicht wie die Truhe");
        AABB around = new AABB(at).inflate(3.0);
        risen.setNoAi(true);
        risen.kill(level);
        List<ItemEntity> belly = level.getEntitiesOfClass(ItemEntity.class, around);
        helper.assertTrue(!belly.isEmpty(), "Die Mimik gibt die Beute der Truhe nicht her");
        belly.forEach(net.minecraft.world.entity.Entity::discard);
        // eine zahme: nur, was in ihr steckt
        Mimic tame = mimic(helper, new BlockPos(3, 1, 3));
        ServerPlayer owner = player(helper, "test-mimic-loot", helper.absoluteVec(new Vec3(3.5, 1, 6.0)), 180.0f);
        tame.tame(owner);
        tame.setNoAi(true);
        tame.pack().setItem(4, new ItemStack(Items.EMERALD, 3));
        tame.kill(level);
        List<ItemEntity> left = level.getEntitiesOfClass(ItemEntity.class, around);
        helper.assertTrue(left.size() == 1 && left.getFirst().getItem().is(Items.EMERALD) && left.getFirst().getItem().getCount() == 3,
                "Die zahme Mimik gibt etwas anderes her als ihr Inneres: " + left.stream().map(e -> e.getItem().toString()).toList());
        left.forEach(net.minecraft.world.entity.Entity::discard);
        leave(owner);
        helper.succeed();
    }
}
