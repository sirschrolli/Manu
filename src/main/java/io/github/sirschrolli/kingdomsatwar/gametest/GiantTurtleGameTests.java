package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.creature.giantturtle.GiantTurtle;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Die Riesenschildkröte (3.4.5): Mit Seegras zu zähmen (jedes Mal eine Chance), gesattelt trägt sie zwei Reiter, und beide atmen unter
 * Wasser (der Atem des Nautilus). Wer sie angreift, vor dem zieht sie sich in den Panzer zurück – dann prallt fast alles ab –, und nach
 * einer Weile kommt sie wieder heraus. Sie lebt in den warmen Meeren; auf ihr tief abzutauchen bringt den Erfolg „Abgetaucht“.
 */
final class GiantTurtleGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TAME =
            ModGameTests.TEST_FUNCTIONS.register("giant_turtle_tame", () -> GiantTurtleGameTests::tame);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RIDE =
            ModGameTests.TEST_FUNCTIONS.register("giant_turtle_ride", () -> GiantTurtleGameTests::ride);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HIDE =
            ModGameTests.TEST_FUNCTIONS.register("giant_turtle_hide", () -> GiantTurtleGameTests::hide);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAS =
            ModGameTests.TEST_FUNCTIONS.register("giant_turtle_seas", () -> GiantTurtleGameTests::seas);

    private GiantTurtleGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(TAME, RIDE, HIDE, SEAS)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 400, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Ein Becken: Steinboden, Glasrand, Wasser bis zur vierten Schicht. */
    private static void pool(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
                boolean rim = x == 0 || z == 0 || x == 8 || z == 8;
                for (int y = 1; y <= 4; y++) {
                    helper.setBlock(x, y, z, rim ? Blocks.GLASS : Blocks.WATER);
                }
            }
        }
    }

    private static ServerPlayer player(GameTestHelper helper, String name, Vec3 at) {
        ServerPlayer player = MageGameTests.survivalPlayer(helper, name, new io.netty.channel.embedded.EmbeddedChannel[1], 0);
        player.connection.markClientLoaded();
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.teleportTo(player.level(), at.x, at.y, at.z, java.util.Set.of(), 0.0f, 0.0f, true);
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

    private static GiantTurtle turtle(GameTestHelper helper, Vec3 rel) {
        ServerLevel level = helper.getLevel();
        GiantTurtle turtle = Legends.GIANT_TURTLE.get().create(level, EntitySpawnReason.SPAWN_ITEM_USE);
        Vec3 at = helper.absoluteVec(rel);
        turtle.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        turtle.setYHeadRot(0.0f);
        turtle.setYBodyRot(0.0f);
        turtle.setPersistenceRequired();
        level.addFreshEntity(turtle);
        return turtle;
    }

    private static boolean done(ServerPlayer player, String path) {
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(KingdomsAtWar.id(path));
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    // =====================================================================================
    // Tests
    // =====================================================================================

    /** Mit Seegras gefüttert, wird sie irgendwann zahm (jedes Mal eine Chance) – das Seegras wird gegessen, der Erfolg kommt. */
    private static void tame(GameTestHelper helper) {
        pool(helper);
        GiantTurtle turtle = turtle(helper, new Vec3(4.5, 1.2, 4.5));
        turtle.setNoAi(true);
        ServerPlayer player = player(helper, "test-turtle-tamer", helper.absoluteVec(new Vec3(4.5, 5, 0.5)));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SEAGRASS, 64));
        helper.assertTrue(turtle.isFood(new ItemStack(Items.KELP)), "Seetang ist kein Futter");
        helper.assertTrue(!turtle.isFood(new ItemStack(Items.COD)), "Kabeljau ist Futter");
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            int fed = 0;
            while (!turtle.isTame() && fed < 80) {
                turtle.interact(player, InteractionHand.MAIN_HAND, turtle.position());
                fed++;
            }
            helper.assertTrue(turtle.isTame(), "Auch nach " + fed + " Bündeln Seegras ist sie nicht zahm");
            helper.assertTrue(turtle.isOwnedBy(player), "Sie gehört nicht dem, der sie gezähmt hat");
            helper.assertTrue(player.getMainHandItem().getCount() == 64 - fed, "Das Seegras wird nicht gegessen");
            helper.assertTrue(done(player, "adventure/giant_turtle"), "Kein Erfolg „Panzerfahrt“");
            leave(player);
            turtle.discard();
        }).thenSucceed();
    }

    /** Gesattelt: zwei Reiter (der zweite hinter dem ersten), kein dritter – und unter Wasser bekommen beide den Atem des Nautilus. */
    private static void ride(GameTestHelper helper) {
        pool(helper);
        GiantTurtle turtle = turtle(helper, new Vec3(4.5, 1.2, 4.5));
        turtle.setNoAi(true);
        ServerPlayer first = player(helper, "test-turtle-1", helper.absoluteVec(new Vec3(4.5, 5, 0.5)));
        ServerPlayer second = player(helper, "test-turtle-2", helper.absoluteVec(new Vec3(4.5, 5, 8.5)));
        ServerPlayer third = player(helper, "test-turtle-3", helper.absoluteVec(new Vec3(0.5, 5, 4.5)));
        turtle.tame(first);
        turtle.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            turtle.interact(first, InteractionHand.MAIN_HAND, first.position());
            turtle.interact(second, InteractionHand.MAIN_HAND, second.position());
            turtle.interact(third, InteractionHand.MAIN_HAND, third.position());
            helper.assertTrue(first.getVehicle() == turtle, "Der erste Reiter kommt nicht hinauf");
            helper.assertTrue(second.getVehicle() == turtle, "Der zweite Reiter kommt nicht hinauf");
            helper.assertTrue(third.getVehicle() == null, "Auch ein dritter Reiter findet Platz");
            helper.assertTrue(turtle.getControllingPassenger() == first, "Der erste Reiter lenkt nicht");
        }).thenIdle(4).thenExecute(() -> {
            helper.assertTrue(second.getZ() < first.getZ() - 0.3, "Der zweite Reiter sitzt nicht hinter dem ersten");
            helper.assertTrue(first.hasEffect(MobEffects.BREATH_OF_THE_NAUTILUS), "Der erste Reiter atmet nicht unter Wasser");
            helper.assertTrue(second.hasEffect(MobEffects.BREATH_OF_THE_NAUTILUS), "Der zweite Reiter atmet nicht unter Wasser");
            // tief genug unter dem Meeresspiegel? Dann kommt „Abgetaucht“ (sonst darf er nicht kommen)
            ServerLevel level = helper.getLevel();
            boolean deep = turtle.deepDown(level);
            KingdomsAtWar.LOGGER.info("[Test] Riesenschildkröte: y {} Meeresspiegel {} tief {}", turtle.getY(), level.getSeaLevel(), deep);
            helper.assertTrue(!done(second, "adventure/giant_turtle_dive"), "„Abgetaucht“ auch für den, der nicht lenkt");
        }).thenWaitUntil(() -> {
            if (turtle.deepDown(helper.getLevel())) {
                helper.assertTrue(done(first, "adventure/giant_turtle_dive"), "Kein Erfolg „Abgetaucht“");
            }
        }).thenExecute(() -> {
            for (ServerPlayer player : List.of(first, second, third)) {
                player.stopRiding();
                leave(player);
            }
            turtle.discard();
        }).thenSucceed();
    }

    /** Angegriffen zieht sie sich in den Panzer – der nächste Schlag richtet viel weniger aus – und kommt nach einer Weile heraus. */
    private static void hide(GameTestHelper helper) {
        pool(helper);
        ServerLevel level = helper.getLevel();
        GiantTurtle turtle = turtle(helper, new Vec3(4.5, 1.2, 4.5));
        ServerPlayer player = player(helper, "test-turtle-hunter", helper.absoluteVec(new Vec3(4.5, 5, 0.5)));
        float[] first = new float[1];
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            float before = turtle.getHealth();
            turtle.hurtServer(level, level.damageSources().playerAttack(player), 10.0f);
            first[0] = before - turtle.getHealth();
            helper.assertTrue(first[0] > 0.0f, "Der Schlag trifft nicht");
            helper.assertTrue(turtle.isHiding(), "Sie zieht sich nicht in den Panzer zurück");
        }).thenIdle(25).thenExecute(() -> {
            helper.assertTrue(turtle.isHiding(), "Sie kommt zu früh wieder heraus");
            float before = turtle.getHealth();
            turtle.hurtServer(level, level.damageSources().playerAttack(player), 10.0f);
            float second = before - turtle.getHealth();
            helper.assertTrue(second < first[0] * 0.5f, "Der Panzer schützt nicht: " + first[0] + " / " + second);
        }).thenWaitUntil(() -> helper.assertTrue(!turtle.isHiding(), "Sie bleibt im Panzer")).thenExecute(() -> {
            leave(player);
            turtle.discard();
        }).thenSucceed();
    }

    /** In den warmen und lauen Meeren schwimmen sie (als Wasserwesen); Spawn-Ei und Beute ohne Herzkristalle. */
    private static void seas(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(Legends.GIANT_TURTLE.get().getCategory() == MobCategory.WATER_CREATURE, "Falsche Gruppe");
        for (ResourceKey<Biome> key : List.of(Biomes.WARM_OCEAN, Biomes.LUKEWARM_OCEAN, Biomes.DEEP_LUKEWARM_OCEAN)) {
            Biome biome = level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(key).value();
            MobSpawnSettings spawns = biome.getAttributes().applyModifier(EnvironmentAttributes.NATURAL_MOB_SPAWNS, MobSpawnSettings.EMPTY);
            helper.assertTrue(spawns.getMobsToSpawn(MobCategory.WATER_CREATURE).unwrap().stream()
                    .anyMatch(entry -> entry.value().type() == Legends.GIANT_TURTLE.get()), key.identifier() + " ohne Riesenschildkröten");
        }
        helper.assertTrue(Legends.GIANT_TURTLE_SPAWN_EGG.get() != null, "Kein Spawn-Ei");
        helper.succeed();
    }
}
