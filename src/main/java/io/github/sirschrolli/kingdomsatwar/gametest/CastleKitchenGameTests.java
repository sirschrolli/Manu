package io.github.sirschrolli.kingdomsatwar.gametest;

import static io.github.sirschrolli.kingdomsatwar.gametest.KitchenGameTests.cook;
import static io.github.sirschrolli.kingdomsatwar.gametest.KitchenGameTests.count;
import static io.github.sirschrolli.kingdomsatwar.gametest.KitchenGameTests.leave;
import static io.github.sirschrolli.kingdomsatwar.gametest.KitchenGameTests.station;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.kitchen.Cooking;
import io.github.sirschrolli.kingdomsatwar.kitchen.Dish;
import io.github.sirschrolli.kingdomsatwar.kitchen.DishQuality;
import io.github.sirschrolli.kingdomsatwar.kitchen.Dishes;
import io.github.sirschrolli.kingdomsatwar.kitchen.HomeCooking;
import io.github.sirschrolli.kingdomsatwar.kitchen.HomeDish;
import io.github.sirschrolli.kingdomsatwar.kitchen.KitchenParts;
import io.github.sirschrolli.kingdomsatwar.kitchen.KitchenStationBlockEntity;
import io.github.sirschrolli.kingdomsatwar.kitchen.Meal;
import io.github.sirschrolli.kingdomsatwar.kitchen.Station;
import io.github.sirschrolli.kingdomsatwar.registry.Cuisine;
import io.github.sirschrolli.kingdomsatwar.registry.Provisions;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Die Burgküche (2.0): die fünfzehn Kochtische, was darauf liegt, Gewürz, Mitrühren am Kessel, die Vorräte und die neuen Feldfrüchte. */
final class CastleKitchenGameTests {
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TABLES =
            ModGameTests.TEST_FUNCTIONS.register("castle_kitchen_tables", () -> CastleKitchenGameTests::tables);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SPICE =
            ModGameTests.TEST_FUNCTIONS.register("castle_kitchen_spice", () -> CastleKitchenGameTests::spice);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STIR =
            ModGameTests.TEST_FUNCTIONS.register("castle_kitchen_stir", () -> CastleKitchenGameTests::stir);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PROVISIONS =
            ModGameTests.TEST_FUNCTIONS.register("castle_kitchen_provisions", () -> CastleKitchenGameTests::provisions);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CROPS =
            ModGameTests.TEST_FUNCTIONS.register("castle_kitchen_crops", () -> CastleKitchenGameTests::crops);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DRINKS =
            ModGameTests.TEST_FUNCTIONS.register("castle_kitchen_drinks", () -> CastleKitchenGameTests::drinks);

    private CastleKitchenGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(TABLES, SPICE, STIR, PROVISIONS, CROPS, DRINKS)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, KitchenGameTests.ARENA, 700, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Genau die Zutaten für eine Ladung. */
    private static void stock(Inventory inventory, Meal meal) {
        inventory.clearContent();
        for (Dish.Need need : meal.needs()) {
            for (int i = 0; i < need.count(); i++) {
                inventory.add(new ItemStack(need.examples().getFirst()));
            }
        }
    }

    private static List<Integer> scores(Meal meal, Station station, int points) {
        return Collections.nCopies(meal.games(station).size(), points);
    }

    private static boolean done(ServerPlayer player, String path) {
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(KingdomsAtWar.id(path));
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    private static int total(Inventory inventory) {
        int n = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            n += inventory.getItem(i).getCount();
        }
        return n;
    }

    // =====================================================================================
    // Die Tische
    // =====================================================================================

    /**
     * An jedem der fünfzehn Tische wird eines seiner Gerichte gekocht: Der Tisch zeigt die Zutaten (ohne Geschirr), danach das Gericht, und wird von selbst wieder leer;
     * am Drehspieß steckt der passende Braten, und wer an allen gekocht hat, bekommt den Erfolg. An einem fremden Tisch geht es nicht. Alles, was es auf dem Tisch zu
     * sehen gibt, hat ein Modell.
     */
    private static void tables(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = cook(helper, "test-castle-cook", 3.5, 2.5);
        Inventory inventory = player.getInventory();
        BlockPos pos = null;
        try {
            for (Station station : Station.values()) {
                pos = station(helper, station, 3, 4);
                helper.assertTrue(level.getBlockEntity(pos) instanceof KitchenStationBlockEntity, "Der Tisch " + station + " hat keinen Inhalt");
                KitchenStationBlockEntity table = (KitchenStationBlockEntity) level.getBlockEntity(pos);
                helper.assertTrue(table.station() == station && table.phase() == KitchenStationBlockEntity.Phase.IDLE, "Der Tisch " + station + " ist nicht leer");
                Meal meal = Dishes.of(station).isEmpty() ? HomeCooking.of(station).getFirst() : Dishes.of(station).getFirst();
                stock(inventory, meal);
                int id = Cooking.request(player, pos, meal.id(), List.of());
                helper.assertTrue(id >= 0, "An " + station + " kocht nichts: " + meal.id());
                helper.assertTrue(table.phase() == KitchenStationBlockEntity.Phase.COOKING && !table.lying().isEmpty() && ItemStack.isSameItem(table.made(), meal.icon()),
                        "An " + station + " sieht man nichts: " + table.lying() + " → " + table.made());
                helper.assertTrue(table.lying().stream().noneMatch(stack -> stack.is(Items.BOWL) || stack.is(Items.STICK) || stack.is(Provisions.WOODEN_MUG.get())),
                        "Geschirr liegt auf " + station);
                helper.assertTrue(station != Station.SPIT || table.roast().startsWith("spit_"), "Am Spieß steckt nichts: " + table.roast());
                Cooking.result(player, id, scores(meal, station, 85), level.getGameTime() + meal.minTicks(station));
                Item made = meal.icon().getItem();
                helper.assertTrue(count(inventory, made) >= meal.portions(), "An " + station + " kam nichts heraus: " + meal.id() + " (" + count(inventory, made) + ")");
                helper.assertTrue(table.phase() == KitchenStationBlockEntity.Phase.SERVED, "Das Gericht steht nicht auf " + station);
                // was hier nicht hingehört
                Dish wrong = station == Station.BOARD ? Dishes.GOULASH : Dishes.FARMERS_SALAD;
                stock(inventory, wrong);
                helper.assertTrue(Cooking.request(player, pos, wrong.id(), List.of()) < 0, wrong.id() + " an " + station);
            }
            helper.assertTrue(done(player, "kingdoms/every_station"), "Kein Erfolg für alle Tische");
            // jeder Braten, der an den Spieß kommt, hat sein Bild
            List<String> problems = new ArrayList<>();
            for (Dish dish : Dishes.of(Station.SPIT)) {
                if (KitchenParts.roast(dish).isEmpty()) {
                    problems.add(dish.id());
                }
            }
            helper.assertTrue(problems.isEmpty(), "Ohne Braten: " + problems);
        } finally {
            leave(player);
        }
        BlockPos last = pos;
        helper.runAfterDelay(KitchenStationBlockEntity.SHOW + 20, () -> {
            helper.assertTrue(level.getBlockEntity(last) instanceof KitchenStationBlockEntity table && table.phase() == KitchenStationBlockEntity.Phase.IDLE, "Der Tisch wird nicht leer");
            helper.succeed();
        });
    }

    /** Eine Prise aus der Mühle: zehn Punkte mehr, eine Prise weniger, das falsche Gewürz hilft nicht, und einfache Kost würzt man nicht. */
    private static void spice(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos stove = station(helper, Station.STOVE, 3, 4);
        ServerPlayer player = cook(helper, "test-castle-spice", 3.5, 2.5);
        Inventory inventory = player.getInventory();
        try {
            Dish goulash = Dishes.GOULASH;
            // 62 Punkte sind gut, mit Gewürz werden es 72: köstlich
            int plain = DishQuality.of(62).ordinal();
            int better = DishQuality.of(72).ordinal();
            helper.assertTrue(better > plain, "Zehn Punkte machen keinen Unterschied");
            stock(inventory, goulash);
            inventory.add(new ItemStack(Provisions.GINGERBREAD_SPICE.get()));
            helper.assertTrue(Cooking.request(player, stove, goulash.id(), List.of(), 1, true) < 0, "Lebkuchengewürz im Gulasch");
            inventory.add(new ItemStack(Provisions.CASTLE_SPICE.get(), 2));
            int id = Cooking.request(player, stove, goulash.id(), List.of(), 1, true);
            helper.assertTrue(id >= 0, "Mit Gewürz kocht es nicht");
            DishQuality quality = Cooking.result(player, id, scores(goulash, Station.STOVE, 62), level.getGameTime() + goulash.minTicks(Station.STOVE));
            helper.assertTrue(quality == DishQuality.of(72), "Mit Gewürz: " + quality);
            helper.assertTrue(count(inventory, Provisions.CASTLE_SPICE.get()) == 1 && count(inventory, Provisions.GINGERBREAD_SPICE.get()) == 1, "Falsch gewürzt");
            helper.assertTrue(done(player, "kingdoms/well_seasoned"), "Kein Erfolg für das Würzen");
            stock(inventory, goulash);
            id = Cooking.request(player, stove, goulash.id(), List.of());
            quality = Cooking.result(player, id, scores(goulash, Station.STOVE, 62), level.getGameTime() + goulash.minTicks(Station.STOVE));
            helper.assertTrue(quality == DishQuality.of(62), "Ohne Gewürz: " + quality);
            helper.assertTrue(Cooking.spice(HomeCooking.byId("minecraft:cooked_beef")) == null, "Ein Steak wird gewürzt");
        } finally {
            leave(player);
        }
        helper.succeed();
    }

    /** Am großen Kessel rührt ein Freund mit: nicht schneller als im Takt, nicht allein, und wer genug geholfen hat, bekommt seinen Teil. */
    private static void stir(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos cauldron = station(helper, Station.CAULDRON, 3, 4);
        ServerPlayer player = cook(helper, "test-castle-stir-a", 3.5, 2.5);
        ServerPlayer friend = cook(helper, "test-castle-stir-b", 4.5, 2.5);
        Dish soup = Dishes.PEA_SOUP;
        helper.assertFalse(Cooking.stir(friend, cauldron), "Im leeren Kessel gerührt");
        stock(player.getInventory(), soup);
        int id = Cooking.request(player, cauldron, soup.id(), List.of());
        helper.assertTrue(id >= 0, "Der Kessel kocht nicht");
        helper.assertFalse(Cooking.stir(player, cauldron), "Der Koch rührt bei sich selbst mit");
        helper.assertTrue(Cooking.stir(friend, cauldron) && Cooking.stir(friend, cauldron) && Cooking.stirs(player, friend) == 1, "Schneller als im Takt gerührt: " + Cooking.stirs(player, friend));
        for (int i = 1; i < Cooking.STIRS; i++) {
            helper.runAfterDelay(12L * i, () -> Cooking.stir(friend, cauldron));
        }
        helper.runAfterDelay(12L * Cooking.STIRS + 4, () -> {
            helper.assertTrue(Cooking.stirs(player, friend) == Cooking.STIRS, "Mitgerührt: " + Cooking.stirs(player, friend));
            DishQuality quality = Cooking.result(player, id, scores(soup, Station.CAULDRON, 80), level.getGameTime() + soup.minTicks(Station.CAULDRON));
            helper.assertTrue(quality != null && count(player.getInventory(), soup.item()) == soup.portions(), "Die Suppe misslang: " + quality);
            helper.assertTrue(count(friend.getInventory(), soup.item()) == 1, "Der Helfer bekam " + count(friend.getInventory(), soup.item()));
            helper.assertTrue(done(friend, "kingdoms/stirred_together") && done(player, "kingdoms/stirred_together"), "Kein Erfolg für beide");
            leave(player);
            leave(friend);
            helper.succeed();
        });
    }

    // =====================================================================================
    // Vorräte und Felder
    // =====================================================================================

    /** Mühle, Butterfass und Teigtisch: aus einem Korn zwei Mehl, aus dem Eimer Milch Rahm (der Eimer bleibt), daraus Butter; Teig, Gewürz und Schmalz. */
    private static void provisions(GameTestHelper helper) {
        ServerPlayer player = cook(helper, "test-castle-stores", 3.5, 2.5);
        try {
            make(helper, player, Station.MILL, "flour", Cuisine.FLOUR.get(), 2);
            make(helper, player, Station.MILL, "castle_spice", Provisions.CASTLE_SPICE.get(), 3);
            make(helper, player, Station.MILL, "gingerbread_spice", Provisions.GINGERBREAD_SPICE.get(), 3);
            make(helper, player, Station.CHURN, "cream", Provisions.CREAM.get(), 2);
            helper.assertTrue(count(player.getInventory(), Items.BUCKET) == 1, "Der Eimer ist fort");
            make(helper, player, Station.CHURN, "butter", Provisions.BUTTER.get(), 1);
            make(helper, player, Station.CHURN, "curd", Provisions.CURD.get(), 2);
            make(helper, player, Station.CHURN, "curd_cheese", Cuisine.CHEESE.get(), 2);
            make(helper, player, Station.DOUGH_TABLE, "dough", Provisions.DOUGH.get(), 2);
            make(helper, player, Station.STOVE, "lard", Provisions.LARD.get(), 2);
        } finally {
            leave(player);
        }
        // was man anderswo kocht, geht auch hier: Steak vom Grill, Brot aus dem Steinofen, Eintopf aus dem Kessel
        helper.assertTrue(HomeCooking.byId("minecraft:cooked_beef", Station.GRILL) != null && HomeCooking.byId("minecraft:bread", Station.STONE_OVEN) != null
                && HomeCooking.byId("minecraft:mushroom_stew", Station.CAULDRON) != null && HomeCooking.byId("minecraft:cooked_chicken", Station.SPIT) != null, "Einfache Kost fehlt an den neuen Tischen");
        helper.succeed();
    }

    private static void make(GameTestHelper helper, ServerPlayer player, Station station, String name, Item item, int expected) {
        BlockPos pos = station(helper, station, 3, 4);
        HomeDish dish = HomeCooking.byId("kingdomsatwar:kitchen/" + name, station);
        helper.assertTrue(dish != null, "Gibt es nicht: " + name + " an " + station);
        stock(player.getInventory(), dish);
        int before = count(player.getInventory(), item);
        int id = Cooking.request(player, pos, dish.id(), List.of());
        helper.assertTrue(id >= 0, "Geht nicht: " + name);
        Cooking.result(player, id, scores(dish, station, 70), helper.getLevel().getGameTime() + dish.minTicks(station));
        int got = count(player.getInventory(), item) - before;
        helper.assertTrue(got == expected, name + ": " + got + " statt " + expected);
    }

    /** Erbsen, Linsen und Hirse: Man sät die Frucht auf Ackerland, reif gibt es mehr davon, und im Gras findet man die ersten. */
    private static void crops(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = cook(helper, "test-castle-farmer", 3.5, 2.5);
        List<String> problems = new ArrayList<>();
        try {
            int x = 1;
            for (var crop : Provisions.crops()) {
                BlockPos field = new BlockPos(x, 0, 4);
                x += 2;
                helper.setBlock(field, Blocks.FARMLAND.defaultBlockState());
                BlockPos at = helper.absolutePos(field.above());
                ItemStack seed = new ItemStack(crop.get().asItem());
                if (!(crop.get().asItem() instanceof net.minecraft.world.item.BlockItem)) {
                    problems.add(crop.getId() + ": keine Saat");
                    continue;
                }
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, seed);
                seed.useOn(new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
                        new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(at.below()).add(0.0, 0.5, 0.0), net.minecraft.core.Direction.UP, at.below(), false)));
                if (!level.getBlockState(at).is(crop.get())) {
                    problems.add(crop.getId() + ": nicht gesät");
                    continue;
                }
                level.setBlockAndUpdate(at, crop.get().getStateForAge(CropBlock.MAX_AGE));
                int fruit = net.minecraft.world.level.block.Block.getDrops(level.getBlockState(at), level, at, null).stream().mapToInt(ItemStack::getCount).sum();
                if (fruit < 1) {
                    problems.add(crop.getId() + ": reif " + fruit);
                }
            }
        } finally {
            leave(player);
        }
        helper.assertTrue(problems.isEmpty(), "Feldfrüchte: " + problems);
        helper.succeed();
    }

    /** Aus Holzkrug und Zinnkelch: Nach dem Trinken bleibt das Gefäß, auch wenn man satt ist; Most macht nicht betrunken, Starkbier schon. */
    private static void drinks(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        int drinks = 0;
        for (Dish dish : Dishes.all()) {
            if (dish.vessel() != Dish.Vessel.MUG && dish.vessel() != Dish.Vessel.GOBLET) {
                continue;
            }
            drinks++;
            Item vessel = dish.vessel() == Dish.Vessel.MUG ? Provisions.WOODEN_MUG.get() : Provisions.PEWTER_GOBLET.get();
            if (dish.needs().stream().noneMatch(need -> need.matches(new ItemStack(vessel)))) {
                problems.add(dish.id() + ": braucht kein Gefäß");
            }
            var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            ItemStack left = dish.make(DishQuality.GOOD, 1).finishUsingItem(helper.getLevel(), player);
            if (!left.is(vessel)) {
                problems.add(dish.id() + ": danach " + left);
            }
        }
        helper.assertTrue(problems.isEmpty() && drinks == 10, "Getränke (" + drinks + "): " + problems);
        helper.assertTrue(Dishes.STRONG_BEER.strong() > 0 && Dishes.APPLE_MUST.strong() == 0, "Most ist stärker als Starkbier");
        helper.assertTrue(total(helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL).getInventory()) == 0, "Der Testspieler hat Gepäck");
        helper.succeed();
    }
}
