package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.kitchen.HomeCooking;
import io.github.sirschrolli.kingdomsatwar.kitchen.HomeDish;
import io.github.sirschrolli.kingdomsatwar.kitchen.Station;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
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

    private Fix11KuecheGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(RECIPES)) {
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
            helper.assertTrue(ids.add(dish.id()), "Doppelt: " + dish.id());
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
        helper.assertTrue(HomeCooking.all().stream().filter(dish -> dish.result().is(Items.COOKED_BEEF)).count() == 1, "Steak steht mehrmals da");
        helper.assertTrue(HomeCooking.all().stream().filter(dish -> dish.result().is(Items.RABBIT_STEW)).count() == 1, "Kaninchenragout steht mehrmals da");
        // Umpacken geht weiter wie bisher, und was kein Essen ist, bleibt in der Werkbank
        for (String stays : List.of("dried_kelp", "honey_bottle", "sugar_from_sugar_cane", "charcoal")) {
            helper.assertTrue(manager.byKey(ResourceKey.create(Registries.RECIPE, Identifier.withDefaultNamespace(stays))).isPresent(), "Fehlt: " + stays);
        }
        helper.succeed();
    }

    private static void at(GameTestHelper helper, String id, Item item, Station station) {
        HomeDish dish = HomeCooking.byId(id);
        helper.assertTrue(dish != null && dish.result().is(item) && dish.station() == station, id + ": " + dish);
    }
}
