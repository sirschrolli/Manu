package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.brewing.SmokehouseBlock;
import io.github.sirschrolli.kingdomsatwar.brewing.SmokehouseBlockEntity;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import org.jspecify.annotations.Nullable;

/**
 * Räucherei und Vorrat (seit 2.2): In der {@link SmokehouseBlock Räucherkammer} über dem Lagerfeuer werden Fleisch, Fisch und
 * Wurst langsam geräuchert – nahrhafter als gebraten. In Einmachgläsern legt man Gemüse, Obst und Fisch ein (mit Essig, Salz
 * oder Zucker); der Essig gärt im Gärfass aus gepanschtem Sud. Der Rollmops vertreibt den Kater, und eingelegter Knoblauch hält
 * Vampire fern.
 */
public final class Pantry {
    private Pantry() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    // ---------------------------------------------------------------- die Räucherkammer

    public static final DeferredBlock<SmokehouseBlock> SMOKEHOUSE = ModBlocks.blockWithItem("smokehouse", SmokehouseBlock::new,
            p -> p.mapColor(MapColor.COLOR_BROWN).strength(2.5f).sound(SoundType.WOOD).noOcclusion(),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("smokehouse", 3)), ModItems.FARMING_TAB);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SmokehouseBlockEntity>> SMOKEHOUSE_ENTITY =
            ModBlockEntities.BLOCK_ENTITIES.register("smokehouse", () -> new BlockEntityType<>(SmokehouseBlockEntity::new, SMOKEHOUSE.get()));

    // ---------------------------------------------------------------- Geräuchertes

    /** Rauchfleisch: aus Rind, Hammel, Huhn, Kaninchen und Wild. */
    public static final DeferredItem<Item> SMOKED_MEAT = food("smoked_meat", 9, 1.0f);
    public static final DeferredItem<Item> SMOKED_HAM = food("smoked_ham", 9, 1.0f);
    public static final DeferredItem<Item> SMOKED_FISH = food("smoked_fish", 6, 0.9f);
    public static final DeferredItem<Item> SMOKED_SALMON = food("smoked_salmon", 7, 1.0f);
    public static final DeferredItem<Item> SMOKED_SAUSAGE = food("smoked_sausage", 8, 1.0f);

    // ---------------------------------------------------------------- Einmachglas, Essig, Eingemachtes

    public static final DeferredItem<Item> GLASS_JAR = add(ModItems.ITEMS.registerSimpleItem("glass_jar", UnaryOperator.identity()));
    /** Essig: gärt im Gärfass aus gepanschtem Sud; beim Einlegen bleibt die Flasche übrig. */
    public static final DeferredItem<Item> VINEGAR = add(ModItems.ITEMS.registerSimpleItem("vinegar",
            p -> p.stacksTo(16).craftRemainder(Items.GLASS_BOTTLE).component(DataComponents.LORE, ModItems.lore("vinegar", 1))));

    public static final DeferredItem<Item> SAUERKRAUT = jarred("sauerkraut", 6, 0.8f, new MobEffectInstance(MobEffects.REGENERATION, 100, 0));
    public static final DeferredItem<Item> PICKLED_BEETS = jarred("pickled_beets", 5, 0.7f, new MobEffectInstance(MobEffects.HASTE, 900, 0));
    public static final DeferredItem<Item> PICKLED_ONIONS = jarred("pickled_onions", 4, 0.6f, new MobEffectInstance(MobEffects.NIGHT_VISION, 1200, 0));
    public static final DeferredItem<Item> PICKLED_GARLIC = jarred("pickled_garlic", 4, 0.6f,
            new MobEffectInstance(ModEffects.GARLIC_BREATH, 3600, 0));
    public static final DeferredItem<Item> APPLE_SAUCE = jarred("apple_sauce", 6, 1.0f, null);
    public static final DeferredItem<Item> PRESERVED_BERRIES = jarred("preserved_berries", 4, 0.6f, new MobEffectInstance(MobEffects.ABSORPTION, 1200, 0));
    /** Rollmops: eingelegter Hering mit Zwiebel – vertreibt den Kater (siehe {@code brewing.Drinks}). */
    public static final DeferredItem<Item> ROLLMOPS = jarred("rollmops", 6, 0.8f, new MobEffectInstance(MobEffects.WATER_BREATHING, 600, 0));

    /** Was die Räucherkammer aus einem rohen Stück macht (oder nichts). */
    public static @Nullable Item smoked(Item raw) {
        if (SMOKED == null) {
            Map<Item, Item> map = new HashMap<>();
            for (Item meat : List.of(Items.BEEF, Items.MUTTON, Items.CHICKEN, Items.RABBIT, ModItems.VENISON.get())) {
                map.put(meat, SMOKED_MEAT.get());
            }
            map.put(Items.PORKCHOP, SMOKED_HAM.get());
            map.put(Items.COD, SMOKED_FISH.get());
            map.put(Items.SALMON, SMOKED_SALMON.get());
            map.put(Cuisine.RAW_SAUSAGE.get(), SMOKED_SAUSAGE.get());
            SMOKED = map;
        }
        return SMOKED.get(raw);
    }

    private static @Nullable Map<Item, Item> SMOKED;

    /** Das Geräucherte und das Eingemachte (für Modelle, Texte und Tests). */
    public static List<DeferredItem<Item>> foods() {
        return List.of(SMOKED_MEAT, SMOKED_HAM, SMOKED_FISH, SMOKED_SALMON, SMOKED_SAUSAGE, SAUERKRAUT, PICKLED_BEETS, PICKLED_ONIONS,
                PICKLED_GARLIC, APPLE_SAUCE, PRESERVED_BERRIES, ROLLMOPS);
    }

    public static List<DeferredItem<Item>> jars() {
        return List.of(SAUERKRAUT, PICKLED_BEETS, PICKLED_ONIONS, PICKLED_GARLIC, APPLE_SAUCE, PRESERVED_BERRIES, ROLLMOPS);
    }

    private static <T extends Item> DeferredItem<T> add(DeferredItem<T> item) {
        ModItems.FARMING_TAB.add(item);
        return item;
    }

    /** Geräuchertes: nahrhafter als gebraten, ganz ohne Wirkung. */
    private static DeferredItem<Item> food(String name, int nutrition, float saturation) {
        return add(ModItems.ITEMS.registerSimpleItem(name, p -> p.food(new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation)
                .build()).component(DataComponents.LORE, ModItems.lore(name, 1))));
    }

    /** Eingemachtes im Glas: das Glas bleibt; mit {@code effect} eine Wirkung. */
    private static DeferredItem<Item> jarred(String name, int nutrition, float saturation, @Nullable MobEffectInstance effect) {
        Consumable.Builder consumable = Consumables.defaultFood().consumeSeconds(1.6f);
        if (effect != null) {
            consumable.onConsume(new ApplyStatusEffectsConsumeEffect(effect));
        }
        Consumable built = consumable.build();
        return add(ModItems.ITEMS.registerSimpleItem(name, p -> p.food(new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation)
                .build(), built).usingConvertsTo(GLASS_JAR.get()).stacksTo(16).component(DataComponents.LORE, ModItems.lore(name, 1))));
    }
}
