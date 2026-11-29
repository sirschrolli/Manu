package io.github.sirschrolli.kingdomsatwar.brewing;

import io.github.sirschrolli.kingdomsatwar.registry.Brewery;
import io.github.sirschrolli.kingdomsatwar.registry.Cuisine;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import org.jspecify.annotations.Nullable;

/**
 * Was im Braukessel gebraut wird (seit 2.2): die Zutaten für einen Kessel (drei Flaschen), wie lange der Sud kochen soll, welche
 * Farbe er hat, zu welchem Getränk er im Gärfass gärt und zu welchem Brand die Brennblase dieses Getränk brennt. Getränke, die im
 * Fass {@link #ages() reifen}, werden mit der Zeit besser.
 */
public enum BrewKind implements StringRepresentable {
    ALE(0xD9A23A, 900, Family.GRAIN, false, () -> ModItems.ALE.get(), ing(() -> ModItems.BARLEY.get(), 4), ing(() -> ModItems.HOPS.get(), 1)),
    WHEAT_BEER(0xEFD27A, 800, Family.GRAIN, false, () -> Brewery.WHEAT_BEER.get(), ing(() -> Items.WHEAT, 4), ing(() -> ModItems.HOPS.get(), 1)),
    DARK_BEER(0x5A3218, 1200, Family.GRAIN, false, () -> Brewery.DARK_BEER.get(), ing(() -> ModItems.BARLEY.get(), 2),
            ing(() -> Brewery.ROASTED_BARLEY.get(), 2), ing(() -> ModItems.HOPS.get(), 1)),
    MEAD(0xF0B640, 600, Family.HONEY, true, () -> ModItems.MEAD.get(), ing(() -> Items.HONEY_BOTTLE, 2)),
    WINE(0x8E1530, 500, Family.WINE, true, () -> ModItems.WINE.get(), ing(() -> ModItems.GRAPES.get(), 6)),
    CIDER(0xE0A040, 600, Family.FRUIT, false, () -> Brewery.CIDER.get(), ing(() -> Items.APPLE, 4)),
    BERRY_WINE(0xC0204A, 500, Family.FRUIT, true, () -> Brewery.BERRY_WINE.get(), ing(() -> Items.SWEET_BERRIES, 8)),
    CANE_WINE(0xC8D07A, 1000, Family.CANE, false, () -> Brewery.CANE_WINE.get(), ing(() -> Items.SUGAR_CANE, 6));

    /** Wofür die Brennblase ein Getränk brennt: aus Bier Kornbrand, aus Wein Weinbrand, aus Obstwein Obstler, aus Met Bärenfang, aus Zuckerrohrwein Rum. */
    public enum Family {
        GRAIN(() -> Brewery.GRAIN_SPIRIT.get()),
        WINE(() -> Brewery.BRANDY.get()),
        FRUIT(() -> Brewery.FRUIT_SPIRIT.get()),
        HONEY(() -> Brewery.HONEY_SPIRIT.get()),
        CANE(() -> Cuisine.RUM.get());

        private final Supplier<Item> spirit;

        Family(Supplier<Item> spirit) {
            this.spirit = spirit;
        }

        /** Der Brand dieser Familie. */
        public Item spirit() {
            return this.spirit.get();
        }
    }

    /** Eine Zutat und wie viel davon in einen Kessel gehört. */
    public record Ingredient(Supplier<? extends ItemLike> item, int count) {
        public Item asItem() {
            return this.item.get().asItem();
        }
    }

    private final int color;
    private final int cookTicks;
    private final Family family;
    private final boolean ages;
    private final Supplier<Item> drink;
    private final Ingredient[] ingredients;

    BrewKind(int color, int cookTicks, Family family, boolean ages, Supplier<Item> drink, Ingredient... ingredients) {
        this.color = color;
        this.cookTicks = cookTicks;
        this.family = family;
        this.ages = ages;
        this.drink = drink;
        this.ingredients = ingredients;
    }

    private static Ingredient ing(Supplier<? extends ItemLike> item, int count) {
        return new Ingredient(item, count);
    }

    @Override
    public String getSerializedName() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    /** Farbe des Suds (im Kessel und in der Flasche). */
    public int color() {
        return this.color;
    }

    /** So lange (Ticks) soll der Sud kochen. */
    public int cookTicks() {
        return this.cookTicks;
    }

    public Family family() {
        return this.family;
    }

    /** Wird das Getränk im Gärfass mit der Zeit besser (Weine, Met)? */
    public boolean ages() {
        return this.ages;
    }

    /** Das Getränk, zu dem der Sud im Gärfass gärt. */
    public Item drink() {
        return this.drink.get();
    }

    /** Die Zutaten für einen Kessel (in der Reihenfolge, in der man sie nennt). */
    public Map<Item, Integer> recipe() {
        Map<Item, Integer> out = new LinkedHashMap<>();
        for (Ingredient ingredient : this.ingredients) {
            out.put(ingredient.asItem(), ingredient.count());
        }
        return out;
    }

    /** Der Sud, dessen Zutaten genau diese Sorten sind (oder keiner). */
    public static @Nullable BrewKind exact(java.util.Set<Item> types) {
        for (BrewKind kind : values()) {
            if (kind.recipe().keySet().equals(types)) {
                return kind;
            }
        }
        return null;
    }

    /** Der erste Sud, zu dem diese Sorten noch werden können (alle gehören hinein), oder keiner. */
    public static @Nullable BrewKind candidate(java.util.Set<Item> types) {
        BrewKind exact = exact(types);
        if (exact != null) {
            return exact;
        }
        for (BrewKind kind : values()) {
            if (kind.recipe().keySet().containsAll(types)) {
                return kind;
            }
        }
        return null;
    }

    /** Ist das eine Zutat irgendeines Suds? */
    public static boolean isIngredient(Item item) {
        for (BrewKind kind : values()) {
            if (kind.recipe().containsKey(item)) {
                return true;
            }
        }
        return false;
    }

    /** Das Getränk, aus dem ein Brand werden kann – zu welcher Familie gehört es (oder keiner)? */
    public static @Nullable BrewKind ofDrink(Item item) {
        for (BrewKind kind : values()) {
            if (kind.drink() == item) {
                return kind;
            }
        }
        return null;
    }

    public static BrewKind byName(String name) {
        for (BrewKind kind : values()) {
            if (kind.getSerializedName().equals(name)) {
                return kind;
            }
        }
        return ALE;
    }
}
