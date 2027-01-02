package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.backpack.BackpackContainer;
import io.github.sirschrolli.kingdomsatwar.backpack.BackpackMenu;
import io.github.sirschrolli.kingdomsatwar.registry.Backpacks;
import io.github.sirschrolli.kingdomsatwar.registry.Minerals;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests des Rucksacks (2.0): Der Inhalt steckt im Gegenstand und überlebt das Neuladen; Rucksäcke und Shulkerkisten passen nicht
 * hinein (und ein Rucksack in keine Shulkerkiste); das Fenster lässt den Rucksack in der Hand, wo er ist; verbrennt er, fällt der
 * Inhalt heraus; die Rezepte stimmen, und der Schmiedetisch macht daraus den großen Rucksack – mit allem, was darin war.
 */
final class BackpackGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");
    private static final List<DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>>> TESTS = new ArrayList<>();

    static {
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register("backpack_contents", () -> BackpackGameTests::contents));
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register("backpack_menu", () -> BackpackGameTests::menu));
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register("backpack_recipes", () -> BackpackGameTests::recipes));
    }

    private BackpackGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : TESTS) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    private static void contents(GameTestHelper helper) {
        ItemStack bag = new ItemStack(Backpacks.BACKPACK.get());
        BackpackContainer container = new BackpackContainer(bag, 3);
        helper.assertTrue(container.getContainerSize() == 27, "Der Rucksack hat " + container.getContainerSize() + " Plätze statt 27");
        container.setItem(0, new ItemStack(Items.COBBLESTONE, 16));
        container.setItem(26, new ItemStack(Items.DIAMOND, 3));
        BackpackContainer again = new BackpackContainer(bag, 3);
        helper.assertTrue(again.getItem(0).is(Items.COBBLESTONE) && again.getItem(0).getCount() == 16 && again.getItem(26).is(Items.DIAMOND)
                && again.getItem(26).getCount() == 3, "Der Inhalt steckt nicht im Rucksack: " + again.getItems());
        helper.assertTrue(new BackpackContainer(new ItemStack(Backpacks.LARGE_BACKPACK.get()), 6).getContainerSize() == 54,
                "Der große Rucksack hat keine 54 Plätze");
        // was hinein darf
        helper.assertTrue(BackpackContainer.allowed(new ItemStack(Items.DIRT)), "Erde darf nicht in den Rucksack");
        helper.assertTrue(BackpackContainer.allowed(new ItemStack(Items.BUNDLE)), "Ein Bündel darf nicht in den Rucksack");
        helper.assertFalse(BackpackContainer.allowed(new ItemStack(Items.SHULKER_BOX)), "Eine Shulkerkiste passt in den Rucksack");
        helper.assertFalse(BackpackContainer.allowed(new ItemStack(Backpacks.BACKPACK.get())), "Ein Rucksack passt in den Rucksack");
        helper.assertFalse(BackpackContainer.allowed(new ItemStack(Backpacks.LARGE_BACKPACK.get())), "Ein großer Rucksack passt in den Rucksack");
        helper.assertFalse(new ItemStack(Backpacks.BACKPACK.get()).canFitInsideContainerItems(), "Ein Rucksack passt in eine Shulkerkiste");
        // verbrennt der Rucksack, fällt der Inhalt heraus
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        ItemEntity burning = new ItemEntity(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, bag);
        level.addFreshEntity(burning);
        burning.getItem().onDestroyed(burning);
        burning.discard();
        AABB area = new AABB(pos).inflate(3.0);
        int diamonds = level.getEntitiesOfClass(ItemEntity.class, area).stream().filter(e -> e.getItem().is(Items.DIAMOND))
                .mapToInt(e -> e.getItem().getCount()).sum();
        int stone = level.getEntitiesOfClass(ItemEntity.class, area).stream().filter(e -> e.getItem().is(Items.COBBLESTONE))
                .mapToInt(e -> e.getItem().getCount()).sum();
        helper.assertTrue(diamonds == 3 && stone == 16, "Verbrannter Rucksack: " + diamonds + " Diamanten, " + stone + " Bruchstein am Boden");
        level.getEntitiesOfClass(ItemEntity.class, area).forEach(ItemEntity::discard);
        helper.succeed();
    }

    private static void menu(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        int selected = 2;
        player.getInventory().setSelectedSlot(selected);
        ItemStack bag = new ItemStack(Backpacks.BACKPACK.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, bag);
        BackpackMenu menu = new BackpackMenu(1, player.getInventory(), bag, InteractionHand.MAIN_HAND, selected, 3);
        helper.assertTrue(menu.stillValid(player), "Das Fenster gilt nicht, obwohl der Rucksack in der Hand liegt");
        helper.assertFalse(menu.getSlot(0).mayPlace(new ItemStack(Items.SHULKER_BOX)), "Das Fach nimmt eine Shulkerkiste");
        helper.assertFalse(menu.getSlot(5).mayPlace(new ItemStack(Backpacks.LARGE_BACKPACK.get())), "Das Fach nimmt einen Rucksack");
        helper.assertTrue(menu.getSlot(5).mayPlace(new ItemStack(Items.TORCH)), "Das Fach nimmt keine Fackel");
        int held = 27 + 27 + selected;
        helper.assertTrue(menu.getSlot(held).getItem() == bag, "Der Platz des Rucksacks im Fenster ist falsch");
        helper.assertFalse(menu.getSlot(held).mayPickup(player), "Der Rucksack lässt sich im eigenen Fenster aufheben");
        // Bruchstein aus dem Inventar (Platz 9 = Fenster 27) mit Umschalt-Klick hinein
        player.getInventory().setItem(9, new ItemStack(Items.COBBLESTONE, 10));
        menu.clicked(27, 0, ContainerInput.QUICK_MOVE, player);
        BackpackContainer stored = new BackpackContainer(bag, 3);
        helper.assertTrue(stored.getItem(0).is(Items.COBBLESTONE) && stored.getItem(0).getCount() == 10,
                "Umschalt-Klick legt den Bruchstein nicht in den Rucksack: " + stored.getItems());
        // eine Shulkerkiste bleibt draußen
        player.getInventory().setItem(10, new ItemStack(Items.SHULKER_BOX));
        menu.clicked(28, 0, ContainerInput.QUICK_MOVE, player);
        helper.assertTrue(player.getInventory().getItem(10).is(Items.SHULKER_BOX), "Die Shulkerkiste ist im Rucksack gelandet");
        // der Rucksack selbst bleibt in der Hand: Klicken, Umschalt-Klick, Zifferntaste, Werfen
        menu.clicked(held, 0, ContainerInput.PICKUP, player);
        menu.clicked(held, 0, ContainerInput.QUICK_MOVE, player);
        menu.clicked(3, selected, ContainerInput.SWAP, player);
        menu.clicked(held, 1, ContainerInput.THROW, player);
        helper.assertTrue(player.getMainHandItem() == bag && menu.getCarried().isEmpty(), "Der Rucksack hat seinen Platz verlassen");
        helper.assertTrue(menu.stillValid(player), "Das Fenster hat sich geschlossen");
        // liegt der Rucksack nicht mehr in der Hand, gilt das Fenster nicht mehr
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.assertFalse(menu.stillValid(player), "Das Fenster bleibt offen, obwohl der Rucksack weg ist");
        helper.succeed();
    }

    private static ItemStack craft(GameTestHelper helper, List<ItemStack> grid) {
        CraftingInput input = CraftingInput.of(3, 3, grid);
        return helper.getLevel().getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
                .map(holder -> holder.value().assemble(input)).orElse(ItemStack.EMPTY);
    }

    private static List<ItemStack> grid(Item... items) {
        List<ItemStack> grid = new ArrayList<>();
        for (Item item : items) {
            grid.add(new ItemStack(item));
        }
        return grid;
    }

    private static void recipes(GameTestHelper helper) {
        Item s = Items.STRING;
        Item l = Items.LEATHER;
        ItemStack leather = craft(helper, grid(s, l, s, l, Items.IRON_INGOT, l, s, l, s));
        helper.assertTrue(leather.is(Backpacks.REINFORCED_LEATHER.get()) && leather.getCount() == 2, "Verstärktes Leder: " + leather);
        Item r = Backpacks.REINFORCED_LEATHER.get();
        Item m = Minerals.MITHRIL_INGOT.get();
        ItemStack bag = craft(helper, grid(r, m, r, r, Items.CHEST, r, r, m, r));
        helper.assertTrue(bag.is(Backpacks.BACKPACK.get()), "Rucksack: " + bag);
        helper.assertTrue(craft(helper, grid(r, Items.IRON_INGOT, r, r, Items.CHEST, r, r, Items.IRON_INGOT, r)).isEmpty(),
                "Der Rucksack geht auch ohne Mithril");
        Item silver = Minerals.SEA_SILVER_INGOT.get();
        Item chaos = Minerals.CHAOS_IRON_INGOT.get();
        ItemStack upgrade = craft(helper, grid(silver, chaos, silver, chaos, r, chaos, silver, chaos, silver));
        helper.assertTrue(upgrade.is(Backpacks.BACKPACK_UPGRADE.get()), "Rucksack-Erweiterung: " + upgrade);
        // Schmiedetisch: der Inhalt bleibt
        BackpackContainer packed = new BackpackContainer(bag, 3);
        packed.setItem(0, new ItemStack(Items.DIAMOND, 5));
        packed.setItem(26, new ItemStack(Items.DIRT, 64));
        SmithingRecipeInput input = new SmithingRecipeInput(upgrade, bag, new ItemStack(r));
        ItemStack large = helper.getLevel().getServer().getRecipeManager().getRecipeFor(RecipeType.SMITHING, input, helper.getLevel())
                .map(holder -> holder.value().assemble(input)).orElse(ItemStack.EMPTY);
        helper.assertTrue(large.is(Backpacks.LARGE_BACKPACK.get()), "Schmiedetisch ergibt " + large + " statt des großen Rucksacks");
        BackpackContainer moved = new BackpackContainer(large, 6);
        helper.assertTrue(moved.getItem(0).is(Items.DIAMOND) && moved.getItem(0).getCount() == 5 && moved.getItem(26).is(Items.DIRT)
                && moved.getItem(26).getCount() == 64, "Der Inhalt ist beim Schmieden verloren gegangen: " + moved.getItems());
        helper.succeed();
    }
}
