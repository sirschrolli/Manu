package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.brewing.Brew;
import io.github.sirschrolli.kingdomsatwar.brewing.BrewKettleBlock;
import io.github.sirschrolli.kingdomsatwar.brewing.BrewKettleBlockEntity;
import io.github.sirschrolli.kingdomsatwar.brewing.Drinks;
import io.github.sirschrolli.kingdomsatwar.brewing.FermentingBarrelBlock;
import io.github.sirschrolli.kingdomsatwar.brewing.FermentingBarrelBlockEntity;
import io.github.sirschrolli.kingdomsatwar.brewing.StillBlock;
import io.github.sirschrolli.kingdomsatwar.brewing.StillBlockEntity;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Die Brauerei und Brennerei (seit 2.2): Im {@link BrewKettleBlock Braukessel} kocht über dem Feuer ein Sud aus Gerste und
 * Hopfen, Weizen, Honig, Trauben, Äpfeln, Beeren oder Zuckerrohr; im {@link FermentingBarrelBlock Gärfass} gärt er in einem
 * Spieltag zu Bier, Wein, Most oder Met, und in der {@link StillBlock Brennblase} wird daraus ein Brand. Jede Flasche hat eine
 * Güte von einem bis fünf Sternen – je genauer das Rezept und die Kochzeit, desto besser, und Weine und Brände reifen im Fass
 * nach. Wie viel man verträgt, rechnet {@link Drinks}.
 */
public final class Brewery {
    private Brewery() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    // ---------------------------------------------------------------- Blöcke

    public static final DeferredBlock<BrewKettleBlock> BREW_KETTLE = ModBlocks.blockWithItem("brew_kettle", BrewKettleBlock::new,
            p -> p.mapColor(MapColor.COLOR_ORANGE).strength(2.0f, 6.0f).requiresCorrectToolForDrops().sound(SoundType.COPPER).noOcclusion(),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("brew_kettle", 3)), ModItems.FARMING_TAB);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BrewKettleBlockEntity>> BREW_KETTLE_ENTITY =
            ModBlockEntities.BLOCK_ENTITIES.register("brew_kettle", () -> new BlockEntityType<>(BrewKettleBlockEntity::new, BREW_KETTLE.get()));

    public static final DeferredBlock<FermentingBarrelBlock> FERMENTING_BARREL = ModBlocks.blockWithItem("fermenting_barrel", FermentingBarrelBlock::new,
            p -> p.mapColor(MapColor.WOOD).strength(2.5f).sound(SoundType.WOOD).noOcclusion(),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("fermenting_barrel", 2)), ModItems.FARMING_TAB);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FermentingBarrelBlockEntity>> FERMENTING_BARREL_ENTITY =
            ModBlockEntities.BLOCK_ENTITIES.register("fermenting_barrel",
                    () -> new BlockEntityType<>(FermentingBarrelBlockEntity::new, FERMENTING_BARREL.get()));

    public static final DeferredBlock<StillBlock> STILL = ModBlocks.blockWithItem("still", StillBlock::new,
            p -> p.mapColor(MapColor.COLOR_ORANGE).strength(2.0f, 6.0f).requiresCorrectToolForDrops().sound(SoundType.COPPER).noOcclusion(),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("still", 2)), ModItems.FARMING_TAB);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StillBlockEntity>> STILL_ENTITY =
            ModBlockEntities.BLOCK_ENTITIES.register("still", () -> new BlockEntityType<>(StillBlockEntity::new, STILL.get()));

    // ---------------------------------------------------------------- Zutaten und Sud

    /** Geröstete Gerste: dunkel und würzig – für Dunkelbier (Gerste im Ofen, im Räucherofen oder über dem Lagerfeuer). */
    public static final DeferredItem<Item> ROASTED_BARLEY = add(ModItems.ITEMS.registerSimpleItem("roasted_barley",
            p -> p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM)));
    /** Der Sud aus dem Braukessel: was er ist und wie gut, steht an der Flasche; im Gärfass wird er zum Getränk. */
    public static final DeferredItem<Item> BREW_MUST = add(ModItems.ITEMS.registerSimpleItem("brew_must",
            p -> p.stacksTo(16).component(DataComponents.LORE, ModItems.lore("brew_must", 1))));

    // ---------------------------------------------------------------- Getränke (Bier, Ale, Wein und Met stehen in ModItems)

    public static final DeferredItem<Item> WHEAT_BEER = drink("wheat_beer", 3, 0.3f);
    public static final DeferredItem<Item> DARK_BEER = drink("dark_beer", 4, 0.4f);
    public static final DeferredItem<Item> CIDER = drink("cider", 3, 0.3f);
    public static final DeferredItem<Item> BERRY_WINE = drink("berry_wine", 2, 0.4f);
    public static final DeferredItem<Item> CANE_WINE = drink("cane_wine", 2, 0.3f);

    // ---------------------------------------------------------------- Brände (der Rum steht in der Küche der Welten)

    public static final DeferredItem<Item> GRAIN_SPIRIT = drink("grain_spirit", 1, 0.1f);
    public static final DeferredItem<Item> BRANDY = drink("brandy", 1, 0.2f);
    public static final DeferredItem<Item> FRUIT_SPIRIT = drink("fruit_spirit", 1, 0.1f);
    public static final DeferredItem<Item> HONEY_SPIRIT = drink("honey_spirit", 2, 0.2f);

    /** Die neuen Getränke und Brände (für Modelle, Texte und Tests). */
    public static List<DeferredItem<Item>> drinks() {
        return List.of(WHEAT_BEER, DARK_BEER, CIDER, BERRY_WINE, CANE_WINE, GRAIN_SPIRIT, BRANDY, FRUIT_SPIRIT, HONEY_SPIRIT);
    }

    private static <T extends Item> DeferredItem<T> add(DeferredItem<T> item) {
        ModItems.FARMING_TAB.add(item);
        return item;
    }

    /** Ein Getränk in der Flasche mit seinen Wirkungen bei drei Sternen; die Flasche bleibt. */
    private static DeferredItem<Item> drink(String name, int nutrition, float saturation) {
        FoodProperties food = new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation).alwaysEdible().build();
        return add(ModItems.ITEMS.registerSimpleItem(name, p -> p.food(food, Brew.consumable(new Drinks.Drink(0, Drinks.effects(name)), 3))
                .usingConvertsTo(Items.GLASS_BOTTLE).stacksTo(16).component(DataComponents.LORE, ModItems.lore(name, 1))));
    }
}
