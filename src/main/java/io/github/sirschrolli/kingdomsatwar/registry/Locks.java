package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.enchant.CopyingRecipe;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Wünsche zu 1.1: das Leere verzauberte Buch, auf das man „Reparatur“ abschreibt, und das Fassschloss (was es kann, steht in
 * {@link io.github.sirschrolli.kingdomsatwar.lock.BarrelLocks}).
 */
public final class Locks {
    private Locks() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    public static final DeferredRegister<RecipeSerializer<?>> RECIPES = DeferredRegister.create(Registries.RECIPE_SERIALIZER, KingdomsAtWar.MODID);

    /** Ein Rezept, bei dem die Vorlage liegen bleibt ({@link CopyingRecipe}). */
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<CopyingRecipe>> COPYING = RECIPES.register("crafting_copying",
            () -> CopyingRecipe.SERIALIZER);

    /** Leeres verzaubertes Buch: ein Buch in acht Goldmünzen – darauf schreibt man ein Buch mit „Reparatur“ ab. */
    public static final DeferredItem<Item> BLANK_ENCHANTED_BOOK = add(ModItems.ITEMS.registerSimpleItem("blank_enchanted_book",
            p -> p.stacksTo(16).rarity(Rarity.UNCOMMON).component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true)
                    .component(DataComponents.LORE, ModItems.lore("blank_enchanted_book", 2))));

    /** Fassschloss: verschließt ein Fass von Minecraft mit vier Ziffern. */
    public static final DeferredItem<Item> BARREL_LOCK = add(ModItems.ITEMS.registerSimpleItem("barrel_lock",
            p -> p.stacksTo(16).component(DataComponents.LORE, ModItems.lore("barrel_lock", 2))));

    private static DeferredItem<Item> add(DeferredItem<Item> item) {
        ModItems.KINGDOM_TAB.add(item);
        return item;
    }
}
