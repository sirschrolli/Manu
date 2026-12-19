package io.github.sirschrolli.kingdomsatwar.trade;

import io.github.sirschrolli.kingdomsatwar.brewing.Brew;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading;
import io.github.sirschrolli.kingdomsatwar.registry.Brewery;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.registry.Pantry;
import io.github.sirschrolli.kingdomsatwar.rules.Hardness;
import io.github.sirschrolli.kingdomsatwar.tailoring.GarmentItem;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import org.jspecify.annotations.Nullable;

/**
 * Was Waren auf dem Markt bringen (seit 2.3): ein Posten ({@link Lot}) – so viele Stück für so viel Bronze. Die Preise sind die
 * der Dorfbewohner, die einem dieselbe Ware abkaufen (20 Weizen 5 Bronze, 6 Leder 8, 18 Wolle 8 …); Speisen und Getränke, die
 * man selbst macht, bringen ein wenig mehr als ihre Zutaten, Getränke mit mehr Sternen mehr. Wie beim Handel mit den Bewohnern
 * zahlt der Markt unter voller Härte nur 70 %. Erze, Barren, Edelsteine, Waffen und Rüstungen gibt es auf dem Markt nicht – die
 * kaufen Schmied und Händler.
 */
public final class MarketPrices {
    /** Ein Posten: so viele Stück für so viel Bronze (vor der Härte). */
    public record Lot(int count, int bronze) {
        /** Bronze je Stück. */
        public double unit() {
            return this.bronze / (double) this.count;
        }
    }

    /** Was eine Speise ohne eigenen Preis je Sättigungspunkt bringt (Bronze je Stück, vor der Härte). */
    static final double FOOD_PER_NUTRITION = 0.15;
    /** Speisen, die der Markt nicht nimmt (zu kostbar, zu giftig oder nicht von hier). */
    private static final java.util.Set<Item> EXCLUDED = java.util.Set.of(Items.GOLDEN_APPLE, Items.ENCHANTED_GOLDEN_APPLE, Items.CHORUS_FRUIT,
            Items.POISONOUS_POTATO, Items.SUSPICIOUS_STEW, Items.PUFFERFISH);

    private static @Nullable Map<Item, Lot> ITEMS;
    private static final List<Map.Entry<TagKey<Item>, Lot>> TAGS = List.of(
            Map.entry(ItemTags.WOOL, new Lot(18, 8)),
            Map.entry(ItemTags.LOGS, new Lot(16, 6)),
            Map.entry(ItemTags.PLANKS, new Lot(48, 6)),
            Map.entry(ItemTags.WOOL_CARPETS, new Lot(24, 6)));

    private MarketPrices() {}

    private static Map<Item, Lot> items() {
        if (ITEMS == null) {
            Map<Item, Lot> map = new HashMap<>();
            // vom Feld
            put(map, Items.WHEAT, 20, 5);
            put(map, Items.POTATO, 24, 5);
            put(map, Items.CARROT, 22, 5);
            put(map, Items.BEETROOT, 15, 5);
            put(map, Items.PUMPKIN, 6, 6);
            put(map, Items.MELON, 4, 6);
            put(map, Items.MELON_SLICE, 32, 6);
            put(map, Items.SUGAR_CANE, 24, 5);
            put(map, Items.SUGAR, 10, 6);
            put(map, Items.APPLE, 12, 6);
            put(map, Items.SWEET_BERRIES, 10, 8);
            put(map, Items.GLOW_BERRIES, 10, 8);
            put(map, Items.COCOA_BEANS, 12, 6);
            put(map, Items.HAY_BLOCK, 3, 6);
            put(map, ModItems.BARLEY.get(), 16, 6);
            put(map, ModItems.HOPS.get(), 16, 6);
            put(map, ModItems.GRAPES.get(), 16, 6);
            put(map, ModItems.TOMATO.get(), 16, 6);
            put(map, ModItems.CABBAGE.get(), 16, 6);
            put(map, ModItems.ONION.get(), 16, 6);
            put(map, ModItems.GARLIC.get(), 16, 6);
            // vom Hof
            put(map, Items.EGG, 12, 6);
            put(map, Items.HONEY_BOTTLE, 4, 8);
            put(map, Items.HONEYCOMB, 6, 6);
            put(map, Items.LEATHER, 6, 8);
            put(map, Items.RABBIT_HIDE, 9, 8);
            put(map, Items.FEATHER, 24, 8);
            put(map, Items.STRING, 20, 8);
            // Fleisch und Fisch, roh
            put(map, Items.BEEF, 10, 8);
            put(map, Items.PORKCHOP, 7, 8);
            put(map, Items.MUTTON, 7, 8);
            put(map, Items.CHICKEN, 14, 8);
            put(map, Items.RABBIT, 4, 8);
            put(map, ModItems.VENISON.get(), 6, 8);
            put(map, Items.COD, 15, 8);
            put(map, Items.SALMON, 13, 9);
            put(map, Items.TROPICAL_FISH, 6, 8);
            put(map, Items.DRIED_KELP_BLOCK, 10, 8);
            put(map, Items.ROTTEN_FLESH, 32, 8);
            put(map, Items.SPIDER_EYE, 8, 6);
            // aus Küche und Backstube: etwas mehr als die Zutaten
            put(map, Items.BREAD, 6, 6);
            put(map, Items.BAKED_POTATO, 8, 6);
            put(map, Items.COOKIE, 16, 5);
            put(map, Items.PUMPKIN_PIE, 3, 6);
            put(map, Items.COOKED_BEEF, 6, 8);
            put(map, Items.COOKED_PORKCHOP, 6, 8);
            put(map, Items.COOKED_MUTTON, 6, 7);
            put(map, Items.COOKED_CHICKEN, 8, 7);
            put(map, Items.COOKED_RABBIT, 4, 5);
            put(map, Items.COOKED_COD, 10, 8);
            put(map, Items.COOKED_SALMON, 9, 8);
            // die Trüffel (3.4.7): eine edle Zutat, teuer; das Ragout bringt etwas mehr als seine Zutaten
            put(map, io.github.sirschrolli.kingdomsatwar.registry.Legends.TRUFFLE.get(), 2, 5);
            put(map, io.github.sirschrolli.kingdomsatwar.registry.Legends.TRUFFLE_RAGOUT.get(), 1, 4);
            // Baustoffe und Rohes aus der Werkstatt
            put(map, Items.COBBLESTONE, 32, 4);
            put(map, Items.STONE, 20, 8);
            put(map, Items.GRANITE, 16, 8);
            put(map, Items.DIORITE, 16, 8);
            put(map, Items.ANDESITE, 16, 8);
            put(map, Items.CLAY_BALL, 10, 8);
            put(map, Items.STICK, 32, 6);
            put(map, Items.FLINT, 26, 8);
            put(map, Items.COAL, 15, 8);
            put(map, Items.CHARCOAL, 15, 8);
            put(map, Items.PAPER, 24, 8);
            put(map, Items.BOOK, 4, 8);
            put(map, Items.INK_SAC, 5, 8);
            put(map, Items.GLASS_BOTTLE, 9, 8);
            put(map, Items.BONE, 16, 6);
            // Getränke der Wirtin und der Brauerei: je Flasche (drei Sterne; mehr Sterne bringen mehr)
            put(map, ModItems.ALE.get(), 1, 3);
            put(map, ModItems.WINE.get(), 1, 4);
            put(map, ModItems.MEAD.get(), 1, 5);
            for (var drink : List.of(Brewery.WHEAT_BEER, Brewery.DARK_BEER, Brewery.CIDER)) {
                put(map, drink.get(), 1, 3);
            }
            for (var drink : List.of(Brewery.BERRY_WINE, Brewery.CANE_WINE)) {
                put(map, drink.get(), 1, 4);
            }
            for (var drink : List.of(Brewery.GRAIN_SPIRIT, Brewery.BRANDY, Brewery.FRUIT_SPIRIT, Brewery.HONEY_SPIRIT)) {
                put(map, drink.get(), 1, 5);
            }
            // aus der Räucherkammer und dem Einmachglas
            for (var smoked : List.of(Pantry.SMOKED_MEAT, Pantry.SMOKED_HAM, Pantry.SMOKED_FISH, Pantry.SMOKED_SALMON, Pantry.SMOKED_SAUSAGE)) {
                put(map, smoked.get(), 4, 5);
            }
            for (var jar : Pantry.jars()) {
                put(map, jar.get(), 2, 4);
            }
            ITEMS = map;
        }
        return ITEMS;
    }

    private static void put(Map<Item, Lot> map, ItemLike item, int count, int bronze) {
        map.put(item.asItem(), new Lot(count, bronze));
    }

    /**
     * Der Posten für diese Ware (oder {@code null}: auf dem Markt nicht zu verkaufen). Speisen ohne eigenen Preis bringen je
     * Sättigungspunkt {@value #FOOD_PER_NUTRITION} Bronze (Posten zu vier); Kleidung aus der Schneiderei je Stück 4 Bronze.
     */
    public static @Nullable Lot lot(ItemStack stack) {
        if (stack.isEmpty() || stack.isDamaged() || stack.isEnchanted()) {
            return null;
        }
        Item item = stack.getItem();
        Lot lot = items().get(item);
        if (lot != null) {
            return lot;
        }
        for (Map.Entry<TagKey<Item>, Lot> entry : TAGS) {
            if (stack.is(entry.getKey())) {
                return entry.getValue();
            }
        }
        if (item instanceof GarmentItem) {
            return new Lot(1, 4);
        }
        FoodProperties food = stack.get(DataComponents.FOOD);
        if (food != null && food.nutrition() > 0 && !EXCLUDED.contains(item)) {
            int count = stack.getMaxStackSize() >= 4 ? 4 : 1;
            int bronze = (int) Math.max(1, Math.round(food.nutrition() * FOOD_PER_NUTRITION * count));
            return new Lot(count, bronze);
        }
        return null;
    }

    /** Die Warengruppen (seit 2.3.1): Danach fragen die Dörfer – was gerade gesucht ist, bringt einer Karawane mehr. */
    public enum Category {
        GRAIN, PRODUCE, MEAT, FISH, DRINK, CLOTH, BUILDING, PANTRY;

        public String translationKey() {
            return "trade.kingdomsatwar.category." + this.name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private static @Nullable Map<Item, Category> CATEGORIES;

    /** Zu welcher Warengruppe eine Ware gehört (oder {@code null}, wenn der Markt sie nicht nimmt). */
    public static @Nullable Category category(ItemStack stack) {
        if (!sellable(stack)) {
            return null;
        }
        if (CATEGORIES == null) {
            Map<Item, Category> map = new HashMap<>();
            for (ItemLike item : List.<ItemLike>of(Items.WHEAT, Items.BREAD, Items.HAY_BLOCK, Items.COOKIE, ModItems.BARLEY.get(), ModItems.HOPS.get())) {
                map.put(item.asItem(), Category.GRAIN);
            }
            for (ItemLike item : List.<ItemLike>of(Items.POTATO, Items.BAKED_POTATO, Items.CARROT, Items.BEETROOT, Items.PUMPKIN, Items.PUMPKIN_PIE,
                    Items.MELON, Items.MELON_SLICE, Items.SUGAR_CANE, Items.SUGAR, Items.APPLE, Items.SWEET_BERRIES, Items.GLOW_BERRIES,
                    Items.COCOA_BEANS, Items.EGG, ModItems.TOMATO.get(), ModItems.CABBAGE.get(), ModItems.ONION.get(), ModItems.GARLIC.get(),
                    ModItems.GRAPES.get())) {
                map.put(item.asItem(), Category.PRODUCE);
            }
            for (ItemLike item : List.<ItemLike>of(Items.BEEF, Items.PORKCHOP, Items.MUTTON, Items.CHICKEN, Items.RABBIT, ModItems.VENISON.get(),
                    Items.COOKED_BEEF, Items.COOKED_PORKCHOP, Items.COOKED_MUTTON, Items.COOKED_CHICKEN, Items.COOKED_RABBIT, Items.ROTTEN_FLESH,
                    Items.SPIDER_EYE)) {
                map.put(item.asItem(), Category.MEAT);
            }
            for (ItemLike item : List.<ItemLike>of(Items.COD, Items.SALMON, Items.TROPICAL_FISH, Items.COOKED_COD, Items.COOKED_SALMON,
                    Items.DRIED_KELP_BLOCK)) {
                map.put(item.asItem(), Category.FISH);
            }
            for (ItemLike item : List.<ItemLike>of(ModItems.ALE.get(), ModItems.WINE.get(), ModItems.MEAD.get(), Items.HONEY_BOTTLE, Items.HONEYCOMB)) {
                map.put(item.asItem(), Category.DRINK);
            }
            for (var drink : Brewery.drinks()) {
                map.put(drink.get(), Category.DRINK);
            }
            for (ItemLike item : List.<ItemLike>of(Items.LEATHER, Items.RABBIT_HIDE, Items.STRING, Items.FEATHER, Items.PAPER, Items.BOOK,
                    Items.INK_SAC)) {
                map.put(item.asItem(), Category.CLOTH);
            }
            for (ItemLike item : List.<ItemLike>of(Items.COBBLESTONE, Items.STONE, Items.GRANITE, Items.DIORITE, Items.ANDESITE, Items.CLAY_BALL,
                    Items.STICK, Items.FLINT, Items.COAL, Items.CHARCOAL, Items.BONE, Items.GLASS_BOTTLE)) {
                map.put(item.asItem(), Category.BUILDING);
            }
            CATEGORIES = map;
        }
        Category category = CATEGORIES.get(stack.getItem());
        if (category != null) {
            return category;
        }
        if (stack.is(ItemTags.WOOL) || stack.is(ItemTags.WOOL_CARPETS) || stack.getItem() instanceof GarmentItem) {
            return Category.CLOTH;
        }
        if (stack.is(ItemTags.LOGS) || stack.is(ItemTags.PLANKS)) {
            return Category.BUILDING;
        }
        // Geräuchertes, Eingemachtes und alle übrigen Speisen
        return Category.PANTRY;
    }

    /** Lässt sich das auf dem Markt verkaufen? */
    public static boolean sellable(ItemStack stack) {
        return lot(stack) != null;
    }

    /** Was {@code count} Stück dieser Ware bringen (Bronze, mit Bruchteilen; Getränke nach ihren Sternen, unter Härte 70 %). */
    public static double value(ItemStack stack, int count, @Nullable MinecraftServer server) {
        return value(stack, count, Hardness.active(server));
    }

    /** Wie {@link #value(ItemStack, int, MinecraftServer)}; {@code hard}: unter voller Härte (im Spiel immer, nur nicht in Tests). */
    public static double value(ItemStack stack, int count, boolean hard) {
        Lot lot = lot(stack);
        if (lot == null || count <= 0) {
            return 0.0;
        }
        double value = lot.unit() * count * quality(stack);
        return hard ? value * Trading.HARD_SELL : value;
    }

    /** Getränke mit Sternen: drei Sterne sind der Preis, jeder Stern mehr oder weniger ein Drittel. */
    static double quality(ItemStack stack) {
        if (stack.has(io.github.sirschrolli.kingdomsatwar.registry.ModDataComponents.BREW.get())) {
            return Math.max(1, Brew.quality(stack)) / 3.0;
        }
        return 1.0;
    }
}
