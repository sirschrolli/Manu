package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.kitchen.Cooking;
import io.github.sirschrolli.kingdomsatwar.kitchen.HomeCooking;
import io.github.sirschrolli.kingdomsatwar.kitchen.HomeDish;
import io.github.sirschrolli.kingdomsatwar.kitchen.Station;
import io.github.sirschrolli.kingdomsatwar.registry.Kitchen;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipePropertySet;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Tests zu Version 1.1: Essen gibt es nur noch an den Kochstellen – jedes, das es vorher in Werkbank und Ofen gab. */
final class Fix11KuecheGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");
    private static final Set<RecipeType<?>> PLACES = Set.of(RecipeType.CRAFTING, RecipeType.SMELTING, RecipeType.SMOKING, RecipeType.CAMPFIRE_COOKING,
            RecipeType.BLASTING);

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RECIPES =
            ModGameTests.TEST_FUNCTIONS.register("fix11_kitchen_recipes", () -> Fix11KuecheGameTests::recipes);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COOKING =
            ModGameTests.TEST_FUNCTIONS.register("fix11_kitchen_amounts", () -> Fix11KuecheGameTests::cooking);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PLACES_EMPTY =
            ModGameTests.TEST_FUNCTIONS.register("fix11_kitchen_furnaces", () -> Fix11KuecheGameTests::furnaces);

    private Fix11KuecheGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(RECIPES, COOKING, PLACES_EMPTY)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    private static ItemStack result(GameTestHelper helper, RecipeHolder<?> holder) {
        for (RecipeDisplay display : holder.value().display()) {
            ItemStack stack = display.result().resolveForFirstStack(SlotDisplayContext.fromLevel(helper.getLevel()));
            if (!stack.isEmpty()) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    /** Kein Rezept außerhalb der Kochstellen ergibt Essen (nur Umpacken bleibt), und jedes, das es gab, gibt es an einer Kochstelle. */
    private static void recipes(GameTestHelper helper) {
        var manager = helper.getLevel().getServer().getRecipeManager();
        for (RecipeHolder<?> holder : manager.getRecipes()) {
            if (!PLACES.contains(holder.value().getType()) || !HomeCooking.isFood(result(helper, holder))) {
                continue;
            }
            Set<Item> kinds = new HashSet<>();
            for (Ingredient part : holder.value().placementInfo().ingredients()) {
                part.items().map(Holder::value).filter(item -> item != Items.GLASS_BOTTLE).forEach(kinds::add);
            }
            helper.assertTrue(holder.value().getType() == RecipeType.CRAFTING && kinds.size() == 1, "Essen außerhalb der Kochstellen: " + holder.id().identifier());
        }
        helper.assertTrue(HomeCooking.moved().size() >= 100, "Nur " + HomeCooking.moved().size() + " Rezepte sind an die Kochstellen gewandert");
        for (RecipeHolder<?> holder : HomeCooking.moved()) {
            ItemStack made = result(helper, holder);
            boolean there = HomeCooking.all().stream().anyMatch(dish -> dish.portions() == made.getCount() && ItemStack.isSameItemSameComponents(dish.result(), made)
                    && holder.value().placementInfo().ingredients().stream().allMatch(part -> part.items().findFirst()
                            .map(item -> dish.needs().stream().anyMatch(need -> need.matches(new ItemStack(item)))).orElse(false)));
            helper.assertTrue(there, "An keiner Kochstelle: " + holder.id().identifier());
        }
        Set<String> ids = new HashSet<>();
        for (HomeDish dish : HomeCooking.all()) {
            helper.assertTrue(ids.add(dish.station() + " " + dish.id()), "Doppelt: " + dish.id() + " an " + dish.station());
            helper.assertTrue(!dish.needs().isEmpty() && dish.minTicks() > 0, "Unfertig: " + dish.id());
        }
        // Stichproben: wo man es sucht
        at(helper, "minecraft:cooked_beef", Items.COOKED_BEEF, Station.STOVE);
        at(helper, "minecraft:mushroom_stew", Items.MUSHROOM_STEW, Station.STOVE);
        at(helper, "minecraft:baked_potato", Items.BAKED_POTATO, Station.OVEN);
        at(helper, "minecraft:bread", Items.BREAD, Station.OVEN);
        at(helper, "minecraft:cake", Items.CAKE, Station.OVEN);
        at(helper, "minecraft:golden_apple", Items.GOLDEN_APPLE, Station.BOARD);
        // von Räucherofen und Lagerfeuer bleibt keines übrig, aus drei Kaninchenragouts wird eines
        // (seit 2.0 gibt es das Steak auch auf dem Grill und den Eintopf auch aus dem Kessel, an jeder Kochstelle aber nur einmal)
        for (Station station : Station.values()) {
            helper.assertTrue(HomeCooking.all().stream().filter(dish -> dish.station() == station && dish.result().is(Items.COOKED_BEEF)).count() <= 1, "Steak steht mehrmals da: " + station);
            helper.assertTrue(HomeCooking.all().stream().filter(dish -> dish.station() == station && dish.result().is(Items.RABBIT_STEW)).count() <= 1,
                    "Kaninchenragout steht mehrmals da: " + station);
        }
        helper.assertTrue(HomeCooking.byId("minecraft:cooked_beef", Station.GRILL) != null, "Kein Steak vom Grill");
        helper.assertTrue(HomeCooking.byId("minecraft:rabbit_stew", Station.CAULDRON) != null
                || HomeCooking.all().stream().anyMatch(dish -> dish.station() == Station.CAULDRON && dish.result().is(Items.RABBIT_STEW)), "Kein Kaninchenragout aus dem Kessel");
        // Umpacken geht weiter wie bisher, und was kein Essen ist, bleibt in der Werkbank
        for (String stays : List.of("dried_kelp", "honey_bottle", "sugar_from_sugar_cane", "charcoal")) {
            helper.assertTrue(manager.byKey(ResourceKey.create(Registries.RECIPE, Identifier.withDefaultNamespace(stays))).isPresent(), "Fehlt: " + stays);
        }
        helper.succeed();
    }

    /**
     * Steaks auf Vorrat: Die Menge reicht nur so weit wie das Fleisch. Gut gebraten kommt alles heraus, misslungen drei von vieren, meisterhaft
     * eins von acht mehr; ein einzelnes geht nie verloren, und goldene Äpfel vermehren sich nicht. Zu schnell oder abgebrochen kostet nichts.
     * Drei Suppen verbrauchen drei Schüsseln (gleich welche Pilze), vom Kuchen kommen die Eimer leer zurück.
     */
    private static void cooking(GameTestHelper helper) {
        long start = helper.getLevel().getGameTime();
        BlockPos stove = KitchenGameTests.station(helper, Station.STOVE, 3, 4);
        BlockPos oven = KitchenGameTests.station(helper, Station.OVEN, 5, 4);
        ServerPlayer player = KitchenGameTests.cook(helper, "test-home-cook", 3.5, 2.5);
        Inventory inventory = player.getInventory();
        try {
            HomeDish steak = HomeCooking.byId("minecraft:cooked_beef");
            inventory.add(new ItemStack(Items.BEEF, 40));
            helper.assertTrue(Cooking.most(player, steak) == 40, "Höchstens " + Cooking.most(player, steak) + " statt 40 Steaks");
            helper.assertTrue(Cooking.request(player, stove, steak.id(), List.of(), 41) < 0, "Mehr Steaks als Fleisch");
            helper.assertTrue(Cooking.request(player, oven, steak.id(), List.of(), 1) < 0, "Steak im Backofen");
            // zu schnell, und abgebrochen: Es kostet nichts
            int id = Cooking.request(player, stove, steak.id(), List.of(), 16);
            helper.assertTrue(id >= 0 && Cooking.result(player, id, List.of(100), start + 5) == null, "In einer Viertelsekunde gebraten");
            id = Cooking.request(player, stove, steak.id(), List.of(), 16);
            helper.assertTrue(Cooking.result(player, id, List.of(), start + 1000) == null && amount(inventory, Items.BEEF) == 40, "Abbrechen kostet Fleisch");
            fry(helper, player, stove, steak, 16, 60, 16);
            fry(helper, player, stove, steak, 8, 95, 9);
            fry(helper, player, stove, steak, 16, 0, 12);
            helper.assertTrue(amount(inventory, Items.BEEF) == 0, "Noch Fleisch da: " + amount(inventory, Items.BEEF));
            helper.assertTrue(HomeCooking.yield(steak, 1, 0) == 1, "Das einzige Steak ging verloren");
            helper.assertTrue(HomeCooking.yield(HomeCooking.byId("minecraft:golden_apple"), 64, 100) == 64, "Goldene Äpfel vermehren sich");
            inventory.clearContent();
            inventory.add(new ItemStack(Items.BROWN_MUSHROOM, 4));
            inventory.add(new ItemStack(Items.RED_MUSHROOM, 2));
            inventory.add(new ItemStack(Items.BOWL, 4));
            fry(helper, player, stove, HomeCooking.byId("minecraft:mushroom_stew"), 3, 60, 3);
            helper.assertTrue(amount(inventory, Items.BOWL) == 1 && amount(inventory, Items.BROWN_MUSHROOM) + amount(inventory, Items.RED_MUSHROOM) == 0,
                    "Falsch verbraucht: Schüsseln " + amount(inventory, Items.BOWL));
            inventory.clearContent();
            for (int i = 0; i < 3; i++) {
                inventory.add(new ItemStack(Items.MILK_BUCKET));
            }
            inventory.add(new ItemStack(Items.SUGAR, 2));
            inventory.add(new ItemStack(Items.EGG));
            inventory.add(new ItemStack(Items.WHEAT, 3));
            fry(helper, player, oven, HomeCooking.byId("minecraft:cake"), 1, 60, 1);
            helper.assertTrue(amount(inventory, Items.BUCKET) == 3, "Leere Eimer: " + amount(inventory, Items.BUCKET));
        } finally {
            KitchenGameTests.leave(player);
        }
        helper.succeed();
    }

    /** Kocht {@code loads} Ladungen mit {@code score} Punkten; es sollen genau {@code expected} Stück dazukommen. */
    private static void fry(GameTestHelper helper, ServerPlayer player, BlockPos pos, HomeDish dish, int loads, int score, int expected) {
        Item item = dish.result().getItem();
        int before = amount(player.getInventory(), item);
        int id = Cooking.request(player, pos, dish.id(), List.of(), loads);
        helper.assertTrue(id >= 0, "Kocht nicht: " + dish.id() + " ×" + loads);
        Cooking.result(player, id, List.of(score), helper.getLevel().getGameTime() + dish.minTicks());
        int got = amount(player.getInventory(), item) - before;
        helper.assertTrue(got == expected, dish.id() + " ×" + loads + " mit " + score + " Punkten: " + got + " statt " + expected);
    }

    private static int amount(Inventory inventory, Item item) {
        return KitchenGameTests.count(inventory, item);
    }

    /** Öfen und Lagerfeuer nehmen kein Essen mehr an, Erz weiterhin; Küchenherd und Backofen baut man aus dem, was der erste Tag hergibt. */
    private static void furnaces(GameTestHelper helper) {
        var recipes = helper.getLevel().recipeAccess();
        for (var place : List.of(RecipePropertySet.FURNACE_INPUT, RecipePropertySet.SMOKER_INPUT, RecipePropertySet.CAMPFIRE_INPUT)) {
            for (Item raw : List.of(Items.BEEF, Items.COD, Items.POTATO, Items.KELP)) {
                helper.assertFalse(recipes.propertySet(place).test(new ItemStack(raw)), place.identifier() + " nimmt noch " + raw);
            }
        }
        helper.assertTrue(recipes.propertySet(RecipePropertySet.FURNACE_INPUT).test(new ItemStack(Items.RAW_IRON)), "Der Ofen schmilzt kein Eisen mehr");
        ItemStack stone = new ItemStack(Items.COBBLESTONE);
        ItemStack log = new ItemStack(Items.OAK_LOG);
        crafts(helper, List.of(stone, stone, stone, stone, new ItemStack(Items.FURNACE), stone, log, log, log), Station.STOVE);
        crafts(helper, List.of(stone, stone, stone, stone, new ItemStack(Items.CAMPFIRE), stone, stone, stone, stone), Station.OVEN);
        helper.succeed();
    }

    private static void crafts(GameTestHelper helper, List<ItemStack> grid, Station station) {
        CraftingInput input = CraftingInput.of(3, 3, grid);
        ItemStack made = helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
                .map(holder -> holder.value().assemble(input)).orElse(ItemStack.EMPTY);
        helper.assertTrue(made.is(Kitchen.block(station).asItem()), station + ": " + made);
    }

    private static void at(GameTestHelper helper, String id, Item item, Station station) {
        HomeDish dish = HomeCooking.byId(id);
        helper.assertTrue(dish != null && dish.result().is(item) && dish.station() == station, id + ": " + dish);
    }
}
