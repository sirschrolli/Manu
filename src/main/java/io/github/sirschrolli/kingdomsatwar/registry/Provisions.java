package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.block.ModCropBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import org.jspecify.annotations.Nullable;

/**
 * Die Vorräte der Burgküche (2.0): was an Mühle, Butterfass und Teigtisch entsteht und dann in die Gerichte kommt – Rahm, Butter, Quark, Schmalz, Teig und die beiden
 * Gewürze –, die rohe Gans, Holzkrug und Zinnkelch (sie bleiben nach dem Trinken) und drei neue Feldfrüchte: Erbsen, Linsen und Hirse.
 *
 * <p>Eine eigene Klasse, weil die Gerichte ({@code kitchen.Dishes}) sie beim Laden brauchen; {@link Kitchen} braucht umgekehrt die Gerichte.
 */
public final class Provisions {
    private Provisions() {}

    /** Was im Kreativ-Tab „Küche“ zwischen den Tischen und den Gerichten steht. */
    static final List<Supplier<? extends ItemLike>> TAB = new ArrayList<>();

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    // ---------------------------------------------------------------- Milch und Teig

    /** Rahm: von der Milch abgeschöpft. */
    public static final DeferredItem<Item> CREAM = food("cream", 2, 0.4f);
    /** Butter: aus Rahm gestampft. */
    public static final DeferredItem<Item> BUTTER = food("butter", 2, 0.5f);
    /** Quark: dick gewordene Milch. */
    public static final DeferredItem<Item> CURD = food("curd", 3, 0.5f);
    /** Schmalz: ausgelassener Speck. */
    public static final DeferredItem<Item> LARD = food("lard", 2, 0.6f);
    /** Teig: geknetet und gegangen – roh schmeckt er nicht. */
    public static final DeferredItem<Item> DOUGH = food("dough", 1, 0.1f);

    // ---------------------------------------------------------------- Gewürze

    /** Burggewürz: macht jedes herzhafte Gericht besser. */
    public static final DeferredItem<Item> CASTLE_SPICE = item("castle_spice", p -> p.component(DataComponents.LORE, ModItems.lore("castle_spice", 1)));
    /** Lebkuchengewürz: für Süßes und Getränke. */
    public static final DeferredItem<Item> GINGERBREAD_SPICE = item("gingerbread_spice", p -> p.component(DataComponents.LORE, ModItems.lore("gingerbread_spice", 1)));

    // ---------------------------------------------------------------- Fleisch und Gefäße

    /** Rohe Gans: von den wilden Gänsen. */
    public static final DeferredItem<Item> RAW_GOOSE = food("raw_goose", 2, 0.3f);
    /** Holzkrug: für Most, Bier und Milch. */
    public static final DeferredItem<Item> WOODEN_MUG = item("wooden_mug", p -> p.component(DataComponents.LORE, ModItems.lore("wooden_mug", 1)));
    /** Zinnkelch: für Würzwein und Kräutertrank. */
    public static final DeferredItem<Item> PEWTER_GOBLET = item("pewter_goblet", p -> p.component(DataComponents.LORE, ModItems.lore("pewter_goblet", 1)));

    // ---------------------------------------------------------------- Zum Tischdecken (hinstellen wie die Speisen: schleichen und rechts klicken)

    /** Holzteller mit Löffel und Messer. */
    public static final DeferredItem<Item> WOODEN_PLATE = item("wooden_plate", p -> p.component(DataComponents.LORE, ModItems.lore("wooden_plate", 1)));
    /** Zinnteller mit Goldrand. */
    public static final DeferredItem<Item> PEWTER_PLATE = item("pewter_plate", p -> p.component(DataComponents.LORE, ModItems.lore("pewter_plate", 1)));
    /** Dreiarmiger Leuchter: Auf dem Tisch gibt er Licht. */
    public static final DeferredItem<Item> CANDLESTICK = item("candlestick", p -> p.component(DataComponents.LORE, ModItems.lore("candlestick", 1)));

    // ---------------------------------------------------------------- Feldfrüchte (die Frucht ist zugleich der Samen)

    public static final DeferredBlock<ModCropBlock> PEA_PLANT = crop("pea_plant", () -> Provisions.PEAS.get());
    public static final DeferredItem<BlockItem> PEAS = plantable("peas", PEA_PLANT, new FoodProperties.Builder().nutrition(1).saturationModifier(0.4f).build());
    public static final DeferredBlock<ModCropBlock> LENTIL_PLANT = crop("lentil_plant", () -> Provisions.LENTILS.get());
    /** Linsen: roh nicht essbar, gekocht machen sie lange satt. */
    public static final DeferredItem<BlockItem> LENTILS = plantable("lentils", LENTIL_PLANT, null);
    public static final DeferredBlock<ModCropBlock> MILLET_PLANT = crop("millet_plant", () -> Provisions.MILLET.get());
    /** Hirse: für den Brei am Morgen. */
    public static final DeferredItem<BlockItem> MILLET = plantable("millet", MILLET_PLANT, null);

    /** Gehört es zum gedeckten Tisch (Teller, Leuchter)? Das nimmt man nur schleichend wieder mit. */
    public static boolean tableware(net.minecraft.world.item.ItemStack stack) {
        return stack.is(WOODEN_PLATE.get()) || stack.is(PEWTER_PLATE.get()) || stack.is(CANDLESTICK.get());
    }

    /** Die drei neuen Feldfrüchte (für Modelle, Beute und Tests). */
    public static List<DeferredBlock<ModCropBlock>> crops() {
        return List.of(PEA_PLANT, LENTIL_PLANT, MILLET_PLANT);
    }

    /** Alles, was kein Gericht ist (für Modelle, Texte und Tests). */
    public static List<DeferredItem<? extends Item>> all() {
        return List.of(CREAM, BUTTER, CURD, LARD, DOUGH, CASTLE_SPICE, GINGERBREAD_SPICE, RAW_GOOSE, WOODEN_MUG, PEWTER_GOBLET, WOODEN_PLATE, PEWTER_PLATE, CANDLESTICK, PEAS,
                LENTILS, MILLET);
    }

    private static DeferredBlock<ModCropBlock> crop(String name, Supplier<? extends ItemLike> seed) {
        return ModBlocks.BLOCKS.registerBlock(name, p -> new ModCropBlock(seed, p),
                p -> p.mapColor(MapColor.PLANT).noCollision().randomTicks().instabreak().sound(SoundType.CROP).pushReaction(PushReaction.POPPED));
    }

    private static DeferredItem<BlockItem> plantable(String name, DeferredBlock<ModCropBlock> plant, @Nullable FoodProperties food) {
        DeferredItem<BlockItem> item = ModItems.ITEMS.registerItem(name, p -> new BlockItem(plant.get(), p), () -> {
            Item.Properties properties = new Item.Properties().useItemDescriptionPrefix().compostable(ContextIntProviders.COMPOSTABLE_MEDIUM);
            return food == null ? properties : properties.food(food);
        });
        TAB.add(item);
        return item;
    }

    private static DeferredItem<Item> food(String name, int nutrition, float saturation) {
        return item(name, p -> p.food(new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation).build()));
    }

    private static DeferredItem<Item> item(String name, UnaryOperator<Item.Properties> properties) {
        DeferredItem<Item> item = ModItems.ITEMS.registerSimpleItem(name, properties);
        TAB.add(item);
        return item;
    }
}
