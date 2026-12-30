package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.kitchen.DishQuality;
import io.github.sirschrolli.kingdomsatwar.kitchen.Dishes;
import io.github.sirschrolli.kingdomsatwar.kitchen.Served;
import io.github.sirschrolli.kingdomsatwar.kitchen.ServingBlockEntity;
import io.github.sirschrolli.kingdomsatwar.kitchen.ServingEvents;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.jspecify.annotations.Nullable;

/**
 * Der gedeckte Tisch (2.0): Speisen hinstellen und wieder mitnehmen, vom Tisch essen (so lange wie aus der Hand, die Schüssel bleibt stehen), große Platten Stück
 * für Stück teilen – und dass jede Speise ihr Bild und ihre Modelle hat.
 */
final class ServingGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TABLE =
            ModGameTests.TEST_FUNCTIONS.register("serving_table", () -> ServingGameTests::table);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> EATING =
            ModGameTests.TEST_FUNCTIONS.register("serving_eating", () -> ServingGameTests::eating);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARED =
            ModGameTests.TEST_FUNCTIONS.register("serving_shared", () -> ServingGameTests::shared);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LOOKS =
            ModGameTests.TEST_FUNCTIONS.register("serving_looks", () -> ServingGameTests::looks);

    private ServingGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(TABLE, EATING, SHARED, LOOKS)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 600, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    /** Ein Tisch an dieser Stelle; gibt die Stelle darüber in der Welt zurück. */
    private static BlockPos oak(GameTestHelper helper, int x, int z) {
        helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE.defaultBlockState());
        helper.setBlock(new BlockPos(x, 1, z), ModBlocks.OAK_TABLE.get().defaultBlockState());
        helper.setBlock(new BlockPos(x, 2, z), Blocks.AIR.defaultBlockState());
        return helper.absolutePos(new BlockPos(x, 2, z));
    }

    private static @Nullable ServingBlockEntity laid(GameTestHelper helper, BlockPos pos) {
        return helper.getLevel().getBlockEntity(pos) instanceof ServingBlockEntity table ? table : null;
    }

    /** Ein Rechtsklick auf diese Stelle (Bildpunkte im Block), {@code sneaking}: schleichend. */
    private static void click(ServerPlayer player, BlockPos pos, double px, double pz, boolean sneaking) {
        player.setShiftKeyDown(sneaking);
        Vec3 at = new Vec3(pos.getX() + px / 16.0, pos.getY() + 0.05, pos.getZ() + pz / 16.0);
        player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(at, Direction.UP, pos, false));
        player.setShiftKeyDown(false);
    }

    private static boolean set(ServerPlayer player, ItemStack stack, BlockPos table, double px, double pz) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        Vec3 at = new Vec3(table.getX() + px / 16.0, table.getY(), table.getZ() + pz / 16.0);
        return ServingEvents.place(player, stack, table.below(), Direction.UP, at);
    }

    /** Hinstellen, dazustellen, kein Platz mehr, mitnehmen, abräumen; was man pflanzt, wird gepflanzt; rohe Zutaten stellt man nicht hin. */
    private static void table(GameTestHelper helper) {
        BlockPos pos = oak(helper, 3, 3);
        ServerPlayer player = KitchenGameTests.cook(helper, "test-table", 3.5, 1.5);
        ItemStack stew = Dishes.GOULASH.make(DishQuality.GOOD, 2);
        // der ganze Weg: schleichen und rechts klicken auf die Tischplatte
        player.setItemInHand(InteractionHand.MAIN_HAND, stew);
        click(player, pos.below(), 5, 5, true);
        ServingBlockEntity table = laid(helper, pos);
        helper.assertTrue(table != null && table.places().size() == 1, "Der Eintopf steht nicht auf dem Tisch");
        helper.assertTrue(player.getMainHandItem().getCount() == 1, "Es fehlt nicht genau eine Portion: " + player.getMainHandItem());
        helper.assertTrue(DishQuality.of(table.places().get(0).stack()) == DishQuality.GOOD, "Die Güte ging verloren");
        helper.assertTrue(set(player, new ItemStack(ModItems.ALE.get()), pos, 13, 13), "Kein Platz für das Ale");
        helper.assertTrue(table.places().size() == 2, "Das Ale steht nicht dabei");
        helper.assertTrue(!set(player, new ItemStack(Dishes.ROYAL_FISH_FEAST.item()), pos, 8, 8), "Eine große Platte passt neben Eintopf und Ale");
        helper.assertTrue(!ServingEvents.placeable(new ItemStack(Items.EGG)) && !ServingEvents.placeable(new ItemStack(Items.WHEAT)) && ServingEvents.placeable(new ItemStack(Items.APPLE)),
                "Eier und Weizen stellt man nicht hin, einen Apfel schon");
        // Karotten auf Ackerboden werden gepflanzt, nicht hingestellt
        helper.setBlock(new BlockPos(6, 1, 3), Blocks.FARMLAND.defaultBlockState());
        helper.setBlock(new BlockPos(6, 2, 3), Blocks.AIR.defaultBlockState());
        helper.assertTrue(!set(player, new ItemStack(Items.CARROT, 3), helper.absolutePos(new BlockPos(6, 2, 3)), 8, 8), "Karotten stehen auf dem Acker");
        // mitnehmen: schleichen mit leeren Händen
        player.getInventory().clearContent();
        click(player, pos, table.places().get(1).x(), table.places().get(1).z(), true);
        helper.assertTrue(KitchenGameTests.count(player.getInventory(), ModItems.ALE.get()) == 1 && table.places().size() == 1, "Das Ale kam nicht zurück");
        click(player, pos, table.places().get(0).x(), table.places().get(0).z(), true);
        helper.assertTrue(helper.getLevel().getBlockState(pos).isAir(), "Der leere Tisch ist nicht abgeräumt");
        // Tisch weg: das Essen fällt herunter
        helper.assertTrue(set(player, new ItemStack(Items.APPLE), pos, 8, 8), "Der Apfel steht nicht");
        helper.getLevel().setBlockAndUpdate(pos.below(), Blocks.AIR.defaultBlockState());
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(helper.getLevel().getBlockState(pos).isAir(), "Der Apfel schwebt");
            helper.assertItemEntityPresent(Items.APPLE);
            KitchenGameTests.leave(player);
            helper.succeed();
        });
    }

    /** Vom Tisch essen: ein Klick genügt nicht, gehalten so lange wie aus der Hand; satt geht nicht; die leere Schüssel bleibt stehen und lässt sich nehmen. */
    private static void eating(GameTestHelper helper) {
        BlockPos pos = oak(helper, 3, 3);
        ServerPlayer player = KitchenGameTests.cook(helper, "test-eating", 3.5, 1.5);
        helper.assertTrue(set(player, Dishes.GOULASH.make(DishQuality.SIMPLE, 1), pos, 8, 8), "Der Eintopf steht nicht");
        player.getInventory().clearContent();
        player.getFoodData().setFoodLevel(20);
        click(player, pos, 8, 8, false);
        ServingBlockEntity table = laid(helper, pos);
        helper.assertTrue(table != null && table.places().size() == 1, "Satt gegessen");
        player.getFoodData().setFoodLevel(4);
        int[] clicks = {0};
        helper.onEachTick(() -> {
            if (helper.getTick() % 4 == 0 && clicks[0] < 14) {
                clicks[0]++;
                click(player, pos, 8, 8, false);
                if (clicks[0] == 3) {
                    helper.assertTrue(player.getFoodData().getFoodLevel() == 4, "Nach drei Klicks schon gegessen");
                }
            }
        });
        helper.runAfterDelay(70, () -> {
            int food = player.getFoodData().getFoodLevel();
            helper.assertTrue(food == Math.min(20, 4 + Dishes.GOULASH.nutrition()), "Gesättigt auf " + food);
            ServingBlockEntity left = laid(helper, pos);
            helper.assertTrue(left != null && left.places().size() == 1 && left.places().get(0).stack().is(Items.BOWL), "Die leere Schüssel steht nicht mehr da");
            click(player, pos, 8, 8, false);
            helper.assertTrue(KitchenGameTests.count(player.getInventory(), Items.BOWL) == 1 && helper.getLevel().getBlockState(pos).isAir(), "Die Schüssel lässt sich nicht nehmen");
            KitchenGameTests.leave(player);
            helper.succeed();
        });
    }

    /** Eine große Platte: jedes Stück sättigt halb, die Wirkung bekommt jeder einmal; angeschnitten nimmt sie niemand mit; danach ist sie weg. */
    private static void shared(GameTestHelper helper) {
        BlockPos pos = oak(helper, 3, 3);
        ServerPlayer first = KitchenGameTests.cook(helper, "test-share-a", 3.5, 1.5);
        ServerPlayer second = KitchenGameTests.cook(helper, "test-share-b", 4.5, 1.5);
        ItemStack cake = Dishes.CHEESECAKE.make(DishQuality.SIMPLE, 1);
        Served served = Served.of(cake);
        helper.assertTrue(served != null && served.pieces() == 4, "Der Käsekuchen hat nicht vier Stücke: " + served);
        FoodProperties food = cake.get(DataComponents.FOOD);
        int piece = ServingBlockEntity.share(food).nutrition();
        helper.assertTrue(set(first, cake, pos, 8, 8), "Der Kuchen steht nicht");
        first.getInventory().clearContent();
        first.getFoodData().setFoodLevel(2);
        second.getFoodData().setFoodLevel(2);
        helper.onEachTick(() -> {
            long t = helper.getTick();
            if (t % 4 == 0 && t < 60) {
                click(first, pos, 8, 8, false);
                click(second, pos, 8, 8, false);
            }
        });
        helper.runAfterDelay(66, () -> {
            helper.assertTrue(first.getFoodData().getFoodLevel() == 2 + piece && second.getFoodData().getFoodLevel() == 2 + piece,
                    "Ein Stück sättigt " + piece + ", nicht " + (first.getFoodData().getFoodLevel() - 2) + " und " + (second.getFoodData().getFoodLevel() - 2));
            ServingBlockEntity table = laid(helper, pos);
            helper.assertTrue(table != null && table.places().get(0).eaten() == 2, "Es fehlen nicht zwei Stücke");
            click(first, pos, 8, 8, true);
            helper.assertTrue(table.places().size() == 1 && KitchenGameTests.count(first.getInventory(), Dishes.CHEESECAKE.item()) == 0, "Ein angeschnittener Kuchen ließ sich einpacken");
            KitchenGameTests.leave(first);
            KitchenGameTests.leave(second);
            helper.succeed();
        });
    }

    /** Jede Speise der Tabelle, die es gibt, hat ihr Bild, ihr Modell (und die angeschnittenen) – und der Gegenstand zeigt sie auch. */
    private static void looks(GameTestHelper helper) {
        List<String> missing = new ArrayList<>();
        int found = 0;
        for (Served served : Served.all()) {
            Item item = BuiltInRegistries.ITEM.getValue(served.id());
            if (item == Items.AIR) {
                continue;
            }
            found++;
            String name = served.id().getPath();
            String definition = read("/assets/" + served.id().getNamespace() + "/items/" + name + ".json");
            if (definition == null || !definition.contains("kingdomsatwar:item/kitchen/" + name + "\"")) {
                missing.add(served.id() + ": zeigt sein 3D-Modell nicht");
            }
            for (int i = 0; i < Math.max(1, served.pieces()); i++) {
                String file = i == 0 ? name : name + "_eaten_" + i;
                if (read("/assets/kingdomsatwar/models/item/kitchen/" + file + ".json") == null
                        || ServingGameTests.class.getResource("/assets/kingdomsatwar/textures/item/kitchen/" + file + ".png") == null) {
                    missing.add(served.id() + ": " + file + " fehlt");
                }
                if (i > 0 && definition != null && !definition.contains("item/kitchen/" + file + "\"")) {
                    missing.add(served.id() + ": zeigt " + file + " nicht");
                }
            }
        }
        for (var dish : Dishes.all()) {
            if (Served.of(dish.item()) == null) {
                missing.add(dish.id() + ": steht nicht in der Tabelle");
            }
        }
        for (Item item : BuiltInRegistries.ITEM) {
            Identifier id = BuiltInRegistries.ITEM.getKey(item);
            if (id.getNamespace().equals("minecraft") && new ItemStack(item).has(DataComponents.FOOD) && !id.getPath().endsWith("_bucket") && Served.of(item) == null) {
                missing.add(id + ": Essen von Minecraft ohne neues Bild");
            }
        }
        helper.assertTrue(missing.isEmpty(), missing.size() + " Mängel: " + String.join("; ", missing.subList(0, Math.min(12, missing.size()))));
        helper.assertTrue(found >= 260, "Nur " + found + " Speisen");
        helper.succeed();
    }

    private static @Nullable String read(String path) {
        try (InputStream in = ServingGameTests.class.getResourceAsStream(path)) {
            return in == null ? null : new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return null;
        }
    }
}
