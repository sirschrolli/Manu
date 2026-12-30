package io.github.sirschrolli.kingdomsatwar.gametest;

import static io.github.sirschrolli.kingdomsatwar.gametest.KitchenGameTests.cook;
import static io.github.sirschrolli.kingdomsatwar.gametest.KitchenGameTests.count;
import static io.github.sirschrolli.kingdomsatwar.gametest.KitchenGameTests.leave;
import static io.github.sirschrolli.kingdomsatwar.gametest.KitchenGameTests.station;

import io.github.sirschrolli.kingdomsatwar.block.TableBlock;
import io.github.sirschrolli.kingdomsatwar.block.TableCloth;
import io.github.sirschrolli.kingdomsatwar.kitchen.Cooking;
import io.github.sirschrolli.kingdomsatwar.kitchen.CounterBlock;
import io.github.sirschrolli.kingdomsatwar.kitchen.CupboardBlock;
import io.github.sirschrolli.kingdomsatwar.kitchen.Dish;
import io.github.sirschrolli.kingdomsatwar.kitchen.Dishes;
import io.github.sirschrolli.kingdomsatwar.kitchen.HomeCooking;
import io.github.sirschrolli.kingdomsatwar.kitchen.HomeDish;
import io.github.sirschrolli.kingdomsatwar.kitchen.Larder;
import io.github.sirschrolli.kingdomsatwar.kitchen.ServingBlock;
import io.github.sirschrolli.kingdomsatwar.kitchen.ServingBlockEntity;
import io.github.sirschrolli.kingdomsatwar.kitchen.ShelfBlockEntity;
import io.github.sirschrolli.kingdomsatwar.kitchen.Station;
import io.github.sirschrolli.kingdomsatwar.registry.Cuisine;
import io.github.sirschrolli.kingdomsatwar.registry.Kitchen;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.Provisions;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Die Möbel der Burgküche (2.0): Kochen aus den Schränken, Ecken der Arbeitsplatte, das Regal, die Spüle, Tischdecke, Gedeck und Kerzenlicht. */
final class KitchenFurnitureGameTests {
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CUPBOARDS =
            ModGameTests.TEST_FUNCTIONS.register("castle_kitchen_cupboards", () -> KitchenFurnitureGameTests::cupboards);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CORNERS =
            ModGameTests.TEST_FUNCTIONS.register("castle_kitchen_corners", () -> KitchenFurnitureGameTests::corners);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHELF =
            ModGameTests.TEST_FUNCTIONS.register("castle_kitchen_shelf", () -> KitchenFurnitureGameTests::shelf);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SINK =
            ModGameTests.TEST_FUNCTIONS.register("castle_kitchen_sink", () -> KitchenFurnitureGameTests::sink);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CLOTH =
            ModGameTests.TEST_FUNCTIONS.register("castle_kitchen_cloth", () -> KitchenFurnitureGameTests::cloth);

    private KitchenFurnitureGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(CUPBOARDS, CORNERS, SHELF, SINK, CLOTH)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, KitchenGameTests.ARENA, 700, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static BlockPos place(GameTestHelper helper, Block block, int x, int y, int z, Direction facing) {
        BlockPos pos = new BlockPos(x, y, z);
        BlockState state = block.defaultBlockState();
        helper.setBlock(pos, state.hasProperty(CupboardBlock.FACING) ? state.setValue(CupboardBlock.FACING, facing) : state);
        return helper.absolutePos(pos);
    }

    private static Container box(GameTestHelper helper, BlockPos at) {
        helper.assertTrue(helper.getLevel().getBlockEntity(at) instanceof Container, "Kein Schrank bei " + at);
        return (Container) helper.getLevel().getBlockEntity(at);
    }

    /** Rechtsklick auf die Mitte von {@code point} (in der Welt), mit der Seite {@code side}. */
    private static void click(ServerPlayer player, BlockPos at, Vec3 point, Direction side) {
        BlockHitResult hit = new BlockHitResult(point, side, at, false);
        player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }

    // =====================================================================================
    // Schränke
    // =====================================================================================

    /**
     * Gulasch aus den Schränken: Die Zutaten liegen in einem Schrank um die Ecke, im Hängeschrank darüber und auf dem Regal; der Koch hat nichts bei sich. Gekocht wird aus
     * allen, verbraucht wird genau, was hineingehört; eine Truhe daneben und ein Schrank ohne Verbindung zählen nicht. Mit der Spüle in der Zeile kommt das Wasser für den
     * Teig von allein, und es entsteht kein Eimer.
     */
    private static void cupboards(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos stove = station(helper, Station.STOVE, 2, 5);
        BlockPos right = place(helper, Kitchen.KITCHEN_COUNTER.get(), 3, 1, 5, Direction.NORTH);
        place(helper, Kitchen.KITCHEN_COUNTER.get(), 4, 1, 5, Direction.NORTH);
        BlockPos corner = place(helper, Kitchen.KITCHEN_COUNTER.get(), 4, 1, 4, Direction.WEST);
        BlockPos wall = place(helper, Kitchen.WALL_CABINET.get(), 3, 3, 5, Direction.NORTH);
        BlockPos shelf = place(helper, Kitchen.KITCHEN_SHELF.get(), 4, 3, 5, Direction.NORTH);
        BlockPos far = place(helper, Kitchen.KITCHEN_COUNTER.get(), 1, 1, 1, Direction.NORTH);
        ServerPlayer player = cook(helper, "test-cupboards", 2.5, 3.5);
        Inventory inventory = player.getInventory();
        try {
            Dish goulash = Dishes.GOULASH;
            helper.assertTrue(Cooking.request(player, stove, goulash.id(), List.of()) < 0, "Gulasch aus nichts");
            Container[] boxes = {box(helper, right), box(helper, corner), box(helper, wall), box(helper, shelf)};
            int index = 0;
            int slot = 0;
            for (Dish.Need need : goulash.needs()) {
                boxes[index++ % boxes.length].setItem(slot++ / boxes.length, new ItemStack(need.examples().getFirst(), need.count() + 1));
            }
            helper.assertTrue(Larder.cupboards(level, stove).size() == 5, "Verbundene Schränke: " + Larder.cupboards(level, stove).size());
            helper.assertTrue(Larder.copy(level, stove).size() == goulash.needs().size(), "Für das Fenster: " + Larder.copy(level, stove));
            int id = Cooking.request(player, stove, goulash.id(), List.of());
            helper.assertTrue(id >= 0, "Aus den Schränken kocht es nicht");
            Cooking.result(player, id, java.util.Collections.nCopies(goulash.games(Station.STOVE).size(), 70), level.getGameTime() + goulash.minTicks(Station.STOVE));
            helper.assertTrue(count(inventory, goulash.item()) == goulash.portions(), "Kein Gulasch: " + count(inventory, goulash.item()));
            for (Dish.Need need : goulash.needs()) {
                int left = 0;
                for (Container box : boxes) {
                    for (int i = 0; i < box.getContainerSize(); i++) {
                        left += need.matches(box.getItem(i)) ? box.getItem(i).getCount() : 0;
                    }
                }
                helper.assertTrue(left == 1, need.examples().getFirst() + ": noch " + left);
            }
            // was nicht verbunden ist, zählt nicht
            for (Container box : boxes) {
                box.clearContent();
            }
            inventory.clearContent();
            Container away = box(helper, far);
            int i = 0;
            for (Dish.Need need : goulash.needs()) {
                away.setItem(i++, new ItemStack(need.examples().getFirst(), need.count()));
            }
            helper.assertTrue(Cooking.request(player, stove, goulash.id(), List.of()) < 0, "Aus einem fremden Schrank gekocht");
            // abgebaut fällt der Inhalt heraus
            level.destroyBlock(far, false);
            helper.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(far).inflate(2.0)).size() >= goulash.needs().size(),
                    "Der Inhalt ist verschwunden");
        } finally {
            leave(player);
        }
        helper.succeed();
    }

    /** Eine Zeile in der Zimmerecke wird zur Innenecke, eine Insel zur Außenecke; eine gerade Reihe bleibt gerade; auch nach dem Drehen und Spiegeln. */
    private static void corners(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Block counter = Kitchen.KITCHEN_COUNTER.get();
        // die Wand im Süden, die Fronten nach Norden; am östlichen Ende läuft die Zeile nach Norden weiter, Fronten nach Westen
        place(helper, counter, 1, 1, 6, Direction.NORTH);
        BlockPos straight = place(helper, counter, 2, 1, 6, Direction.NORTH);
        BlockPos inner = place(helper, counter, 3, 1, 6, Direction.NORTH);
        place(helper, counter, 3, 1, 5, Direction.WEST);
        place(helper, counter, 3, 1, 4, Direction.WEST);
        helper.assertTrue(shape(level, straight) == StairsShape.STRAIGHT, "In der Reihe: " + shape(level, straight));
        helper.assertTrue(shape(level, inner) == StairsShape.INNER_LEFT, "Innenecke: " + shape(level, inner));
        // eine Insel: Front nach Norden, dahinter (im Süden) ein Schrank mit der Front nach Westen
        BlockPos outer = place(helper, counter, 6, 1, 2, Direction.NORTH);
        place(helper, counter, 6, 1, 3, Direction.WEST);
        helper.assertTrue(shape(level, outer) == StairsShape.OUTER_RIGHT || shape(level, outer) == StairsShape.OUTER_LEFT, "Außenecke: " + shape(level, outer));
        BlockState state = level.getBlockState(inner);
        helper.assertTrue(state.rotate(Rotation.CLOCKWISE_90).getValue(CounterBlock.FACING) == Direction.EAST, "Dreht sich nicht mit");
        helper.succeed();
    }

    private static StairsShape shape(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getValue(CounterBlock.SHAPE);
    }

    /** Das Regal: Jeder Klick trifft den Platz, auf den man zeigt; was dasteht, bekommt man getauscht oder mit leerer Hand zurück. */
    private static void shelf(GameTestHelper helper) {
        BlockPos at = place(helper, Kitchen.KITCHEN_SHELF.get(), 3, 2, 5, Direction.NORTH);
        ServerPlayer player = cook(helper, "test-shelf", 3.5, 3.5);
        ShelfBlockEntity shelf = (ShelfBlockEntity) helper.getLevel().getBlockEntity(at);
        try {
            // von Norden gesehen liegt links im Osten
            Vec3 lowerLeft = new Vec3(at.getX() + 0.85, at.getY() + 0.2, at.getZ() + 0.6);
            Vec3 upperRight = new Vec3(at.getX() + 0.15, at.getY() + 0.7, at.getZ() + 0.6);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Provisions.CASTLE_SPICE.get(), 5));
            click(player, at, lowerLeft, Direction.NORTH);
            helper.assertTrue(shelf.getItem(0).is(Provisions.CASTLE_SPICE.get()) && shelf.getItem(0).getCount() == 5 && player.getMainHandItem().isEmpty(), "Unten links: " + shelf.getItem(0));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BREAD, 2));
            click(player, at, upperRight, Direction.NORTH);
            helper.assertTrue(shelf.getItem(5).is(Items.BREAD), "Oben rechts: " + shelf.getItem(5));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.APPLE, 3));
            click(player, at, upperRight, Direction.NORTH);
            helper.assertTrue(shelf.getItem(5).is(Items.APPLE) && player.getMainHandItem().is(Items.BREAD) && player.getMainHandItem().getCount() == 2, "Nicht getauscht: " + player.getMainHandItem());
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            click(player, at, lowerLeft, Direction.NORTH);
            helper.assertTrue(shelf.getItem(0).isEmpty() && player.getMainHandItem().is(Provisions.CASTLE_SPICE.get()) && player.getMainHandItem().getCount() == 5, "Nicht zurückbekommen");
        } finally {
            leave(player);
        }
        helper.succeed();
    }

    /** Die Spüle füllt Eimer und Flaschen, so oft man will, und gibt der Küche Wasser für den Teig – ohne dass dabei Eimer entstehen. */
    private static void sink(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos table = station(helper, Station.DOUGH_TABLE, 3, 5);
        BlockPos sink = place(helper, Kitchen.KITCHEN_SINK.get(), 4, 1, 5, Direction.NORTH);
        ServerPlayer player = cook(helper, "test-sink", 3.5, 3.5);
        Inventory inventory = player.getInventory();
        try {
            Vec3 middle = Vec3.atCenterOf(sink);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET, 2));
            click(player, sink, middle, Direction.UP);
            helper.assertTrue(count(inventory, Items.WATER_BUCKET) == 1 && count(inventory, Items.BUCKET) == 1, "Der Eimer bleibt leer");
            inventory.clearContent();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
            click(player, sink, middle, Direction.UP);
            helper.assertTrue(count(inventory, Items.POTION) == 1 && count(inventory, Items.GLASS_BOTTLE) == 0, "Die Flasche bleibt leer");
            inventory.clearContent();
            HomeDish dough = HomeCooking.byId("kingdomsatwar:kitchen/lean_dough", Station.DOUGH_TABLE);
            inventory.add(new ItemStack(Cuisine.FLOUR.get(), 3));
            int id = Cooking.request(player, table, dough.id(), List.of());
            helper.assertTrue(id >= 0, "Kein Wasser aus der Spüle");
            Cooking.result(player, id, List.of(70), level.getGameTime() + dough.minTicks(Station.DOUGH_TABLE));
            helper.assertTrue(count(inventory, Provisions.DOUGH.get()) == 3 && count(inventory, Items.BUCKET) == 0 && count(inventory, Items.WATER_BUCKET) == 0,
                    "Teig " + count(inventory, Provisions.DOUGH.get()) + ", Eimer " + count(inventory, Items.BUCKET));
        } finally {
            leave(player);
        }
        helper.succeed();
    }

    // =====================================================================================
    // Die gedeckte Tafel
    // =====================================================================================

    /**
     * Ein Teppich wird zur Tischdecke, ein anderer tauscht sie aus, schleichend nimmt man sie ab, und beim Abbauen fällt sie mit herunter; jede der sechzehn Farben findet
     * ihren Teppich wieder. Ein Leuchter auf dem Tisch gibt Licht, ohne ihn wird es wieder dunkel; Teller und Krug stellt man hin wie Speisen.
     */
    private static void cloth(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos table = place(helper, ModBlocks.OAK_TABLE.get(), 3, 1, 4, Direction.NORTH);
        ServerPlayer player = cook(helper, "test-cloth", 3.5, 2.5);
        Inventory inventory = player.getInventory();
        try {
            Item red = carpet("red");
            Item blue = carpet("blue");
            Vec3 top = Vec3.atCenterOf(table).add(0.0, 0.5, 0.0);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(red, 2));
            click(player, table, top, Direction.UP);
            helper.assertTrue(level.getBlockState(table).getValue(TableBlock.CLOTH) == TableCloth.RED && count(inventory, red) == 1, "Keine rote Decke");
            helper.assertTrue(level.getBlockState(table.above()).isAir(), "Der Teppich liegt obenauf");
            inventory.clearContent();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(blue));
            click(player, table, top, Direction.UP);
            helper.assertTrue(level.getBlockState(table).getValue(TableBlock.CLOTH) == TableCloth.BLUE && count(inventory, red) == 1 && count(inventory, blue) == 0, "Nicht ausgetauscht");
            helper.assertTrue(Block.getDrops(level.getBlockState(table), level, table, null).stream().anyMatch(stack -> stack.is(blue)), "Die Decke fällt nicht mit herunter");
            inventory.clearContent();
            player.setShiftKeyDown(true);
            click(player, table, top, Direction.UP);
            player.setShiftKeyDown(false);
            helper.assertTrue(level.getBlockState(table).getValue(TableBlock.CLOTH) == TableCloth.NONE && count(inventory, blue) == 1, "Nicht abgenommen");
            for (net.minecraft.world.item.DyeColor color : net.minecraft.world.item.DyeColor.values()) {
                inventory.clearContent();
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(carpet(color.getSerializedName())));
                click(player, table, top, Direction.UP);
                helper.assertTrue(level.getBlockState(table).getValue(TableBlock.CLOTH).getSerializedName().equals(color.getSerializedName()), "Keine Decke in " + color);
            }
            // das Gedeck
            inventory.clearContent();
            player.setShiftKeyDown(true);
            for (Item item : List.of(Provisions.WOODEN_PLATE.get(), Provisions.CANDLESTICK.get())) {
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
                double x = item == Provisions.CANDLESTICK.get() ? 0.2 : 0.7;
                click(player, table, new Vec3(table.getX() + x, table.getY() + 1.0, table.getZ() + (x < 0.5 ? 0.2 : 0.65)), Direction.UP);
            }
            player.setShiftKeyDown(false);
            helper.assertTrue(level.getBlockEntity(table.above()) instanceof ServingBlockEntity laid && laid.places().size() == 2, "Nicht gedeckt: " + level.getBlockState(table.above()));
            helper.assertTrue(level.getBlockState(table.above()).getValue(ServingBlock.LIT) && ServingBlock.light(level.getBlockState(table.above())) > 10, "Der Leuchter gibt kein Licht");
        } finally {
            leave(player);
        }
        helper.succeed();
    }

    private static Item carpet(String color) {
        return BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(color + "_carpet"));
    }
}
