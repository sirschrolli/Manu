package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.creature.biome.EmberSalamanderEntity;
import io.github.sirschrolli.kingdomsatwar.entity.fae.MushroomlingEntity;
import io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayList;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der zähmbaren Begleiter (2.0): Der Glutsalamander lässt sich mit Magmacreme zähmen, setzt sich danach und steht auf
 * Befehl wieder auf; der Fortschritt „Treuer Gefährte“ kommt dabei. Der Pilzling lässt sich mit einem Pilz zähmen und heilt
 * seinen schwer verwundeten Herrn (Regeneration) und dessen anderen Begleiter.
 */
final class CompanionGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");
    private static final List<DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>>> TESTS = new ArrayList<>();

    static {
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register("companion_salamander", () -> CompanionGameTests::salamander));
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register("companion_mushroomling", () -> CompanionGameTests::mushroomling));
    }

    private CompanionGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : TESTS) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 300, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    @SuppressWarnings("removal")
    private static ServerPlayer player(GameTestHelper helper, Vec3 at) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.snapTo(helper.absoluteVec(at));
        return player;
    }

    /** Füttert, bis das Tier zahm ist (jeder Bissen zähmt mit einem Drittel). */
    private static void tame(GameTestHelper helper, ServerPlayer player, TamableAnimal animal, ItemStack food) {
        for (int i = 0; i < 60 && !animal.isTame(); i++) {
            player.setItemInHand(InteractionHand.MAIN_HAND, food.copy());
            animal.interact(player, InteractionHand.MAIN_HAND, animal.position());
        }
        helper.assertTrue(animal.isTame() && animal.isOwnedBy(player), "Das Tier lässt sich nicht zähmen");
    }

    private static void salamander(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        EmberSalamanderEntity salamander = helper.spawn(BiomeBeasts.EMBER_SALAMANDER.get(), new BlockPos(4, 1, 4));
        ServerPlayer player = player(helper, new Vec3(4.5, 1, 6.5));
        try {
            tame(helper, player, salamander, new ItemStack(Items.MAGMA_CREAM));
            helper.assertTrue(salamander.isOrderedToSit(), "Der gezähmte Salamander setzt sich nicht");
            // ohne Futter in der Hand: aufstehen, und noch einmal: hinsetzen
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            salamander.interact(player, InteractionHand.MAIN_HAND, salamander.position());
            helper.assertTrue(!salamander.isOrderedToSit(), "Der Salamander steht auf Befehl nicht auf");
            salamander.interact(player, InteractionHand.MAIN_HAND, salamander.position());
            helper.assertTrue(salamander.isOrderedToSit(), "Der Salamander setzt sich auf Befehl nicht");
            // der Fortschritt „Treuer Gefährte“
            var holder = level.getServer().getAdvancements().get(KingdomsAtWar.id("adventure/companion"));
            helper.assertTrue(holder != null && player.getAdvancements().getOrStartProgress(holder).isDone(),
                    "Der Fortschritt für den ersten Begleiter fehlt");
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    private static void mushroomling(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MushroomlingEntity mushroomling = helper.spawn(ModEntities.MUSHROOMLING.get(), new BlockPos(3, 1, 4));
        EmberSalamanderEntity salamander = helper.spawn(BiomeBeasts.EMBER_SALAMANDER.get(), new BlockPos(6, 1, 4));
        ServerPlayer player = player(helper, new Vec3(4.5, 1, 6.5));
        tame(helper, player, mushroomling, new ItemStack(Items.RED_MUSHROOM));
        tame(helper, player, salamander, new ItemStack(Items.MAGMA_CREAM));
        // der Herr schwer verwundet, der Salamander auch
        player.setHealth(player.getMaxHealth() * 0.4f);
        salamander.setHealth(salamander.getMaxHealth() * 0.4f);
        float before = salamander.getHealth();
        helper.runAfterDelay(140, () -> {
            try {
                helper.assertTrue(player.hasEffect(MobEffects.REGENERATION), "Der Pilzling heilt seinen Herrn nicht");
                helper.assertTrue(salamander.getHealth() >= before + 3.9f, "Der Pilzling heilt den anderen Begleiter nicht: "
                        + before + " → " + salamander.getHealth());
            } finally {
                level.getServer().getPlayerList().remove(player);
            }
            helper.succeed();
        });
    }
}
