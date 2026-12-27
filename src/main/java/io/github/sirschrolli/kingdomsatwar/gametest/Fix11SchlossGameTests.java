package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.Locks;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.sky.BloodMoon;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Tests zu Version 1.1: seltenere Blutmondsplitter, das Leere verzauberte Buch, das Fassschloss. */
final class Fix11SchlossGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARDS =
            ModGameTests.TEST_FUNCTIONS.register("fix11_blood_moon_shards", () -> Fix11SchlossGameTests::shards);

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MENDING_COPY =
            ModGameTests.TEST_FUNCTIONS.register("fix11_mending_copy", () -> Fix11SchlossGameTests::mendingCopy);

    private Fix11SchlossGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(SHARDS, MENDING_COPY)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    /** Ein Splitter ist selten, aber zu finden: Für das Amulett (vier Stück) genügen ein paar hundert Monster. */
    private static void shards(GameTestHelper helper) {
        helper.assertTrue(BloodMoon.SHARD_CHANCE > 0.005f && BloodMoon.SHARD_CHANCE < 0.025f, "Blutmondsplitter: " + BloodMoon.SHARD_CHANCE);
        helper.succeed();
    }

    // =====================================================================================
    // Reparatur verdoppeln
    // =====================================================================================

    /** Ein verzaubertes Buch mit genau diesen Verzauberungen (je Stufe 1). */
    @SafeVarargs
    private static ItemStack book(ServerLevel level, ResourceKey<Enchantment>... enchantments) {
        ItemEnchantments.Mutable stored = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        for (ResourceKey<Enchantment> enchantment : enchantments) {
            stored.set(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(enchantment), 1);
        }
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        book.set(DataComponents.STORED_ENCHANTMENTS, stored.toImmutable());
        return book;
    }

    /** Neun Felder: {@code above} oben in der Mitte, {@code middle} in der Mitte, sonst überall {@code around}. */
    private static CraftingInput grid(ItemStack above, ItemStack middle, ItemStack around) {
        List<ItemStack> slots = new ArrayList<>();
        for (int slot = 0; slot < 9; slot++) {
            slots.add(slot == 1 ? above.copy() : slot == 4 ? middle.copy() : around.copy());
        }
        return CraftingInput.of(3, 3, slots);
    }

    private static Optional<RecipeHolder<CraftingRecipe>> recipe(ServerLevel level, CraftingInput input) {
        return level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level);
    }

    /** Buch in acht Goldmünzen = leeres verzaubertes Buch; damit entsteht ein zweites Buch mit Reparatur, und das erste bleibt liegen. */
    private static void mendingCopy(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemStack gold = new ItemStack(ModItems.GOLD_COIN.get());
        CraftingInput coins = grid(gold, new ItemStack(Items.BOOK), gold);
        ItemStack blank = recipe(level, coins).map(r -> r.value().assemble(coins)).orElse(ItemStack.EMPTY);
        helper.assertTrue(blank.is(Locks.BLANK_ENCHANTED_BOOK.get()) && blank.getCount() == 1, "Buch in acht Goldmünzen ergibt " + blank);

        ItemStack mending = book(level, Enchantments.MENDING);
        ItemStack bottle = new ItemStack(Items.EXPERIENCE_BOTTLE);
        CraftingInput copy = grid(mending, blank, bottle);
        var found = recipe(level, copy);
        helper.assertTrue(found.isPresent(), "Reparatur lässt sich nicht abschreiben");
        ItemStack made = found.get().value().assemble(copy);
        helper.assertTrue(made.getCount() == 1 && ItemStack.isSameItemSameComponents(made, mending), "Heraus kommt " + made);
        var left = found.get().value().getRemainingItems(copy);
        for (int slot = 0; slot < 9; slot++) {
            boolean original = slot == 1;
            helper.assertTrue(original ? ItemStack.isSameItemSameComponents(left.get(slot), mending) : left.get(slot).isEmpty(),
                    "Feld " + slot + " danach: " + left.get(slot));
        }

        helper.assertTrue(recipe(level, grid(book(level, Enchantments.SHARPNESS), blank, bottle)).isEmpty(), "Schärfe lässt sich abschreiben");
        helper.assertTrue(recipe(level, grid(book(level, Enchantments.MENDING, Enchantments.UNBREAKING), blank, bottle)).isEmpty(),
                "Ein Buch mit Reparatur und Haltbarkeit lässt sich abschreiben");
        helper.assertTrue(recipe(level, grid(mending, new ItemStack(Items.BOOK), bottle)).isEmpty(), "Es geht auch mit einem gewöhnlichen Buch");
        helper.succeed();
    }
}
