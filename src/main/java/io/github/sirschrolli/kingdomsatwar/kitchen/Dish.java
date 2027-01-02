package io.github.sirschrolli.kingdomsatwar.kitchen;

import io.github.sirschrolli.kingdomsatwar.registry.Kitchen;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.registries.DeferredItem;
import org.jspecify.annotations.Nullable;

/**
 * Ein Gericht der großen Küche (1.0 Beta 9): woher es stammt, an welcher Kochstelle und mit welchen Minispielen es entsteht, was
 * hineinkommt, wie viele Portionen es gibt und was es bewirkt (in der Güte „einfach“ – bessere Güten rechnet {@link DishQuality}
 * hinzu). Alle Gerichte stehen in {@link Dishes}.
 */
public final class Dish implements Meal {
    /** Woher ein Gericht stammt (für die Gruppen im Fenster und den Fortschritt „Köche aller Welten“). */
    public enum World {
        OVERWORLD, NETHER, END, SHADOW, FAE, SEA, ABYSS, LEGEND;

        public String key() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        public String translationKey() {
            return "kitchen.kingdomsatwar.world." + this.key();
        }

        /** Die sieben Welten (ohne die Legenden). */
        public static List<World> realms() {
            return List.of(OVERWORLD, NETHER, END, SHADOW, FAE, SEA, ABYSS);
        }
    }

    /**
     * Worin es gereicht wird – Schüssel, Spieß und Flasche (seit 1.0 Beta 10, für die Getränke) bekommt man nach dem Essen oder
     * Trinken zurück (und braucht sie zum Kochen).
     */
    public enum Vessel {
        NONE, BOWL, STICK, BOTTLE,
        /** Der Holzkrug (2.0, für Most, Bier und Milch) und der Zinnkelch (für Wein und Kräutertrank). */
        MUG, GOBLET;

        /** Trinkt man daraus? */
        public boolean drink() {
            return this == BOTTLE || this == MUG || this == GOBLET;
        }
    }

    /** Eine Kochstelle, an der es geht, und die Minispiele dort (2.0; die erste ist die, an der es zu Hause ist). */
    public record Place(Station station, List<CookGame> games) {}

    /** Eine Zutat: einer dieser Gegenstände – oder ein roher Fisch einer Gruppe –, {@code count}-mal. */
    public record Need(List<Supplier<? extends ItemLike>> items, @Nullable FishGroup fish, @Nullable Ingredient ingredient, int count) {
        public Need(List<Supplier<? extends ItemLike>> items, @Nullable FishGroup fish, int count) {
            this(items, fish, null, count);
        }

        /** Eine Zutat aus einem Rezept der Werkbank oder des Ofens (seit 1.1, für die {@link HomeDish einfache Küche}). */
        public static Need of(Ingredient ingredient, int count) {
            return new Need(List.of(), null, ingredient, count);
        }

        public boolean matches(ItemStack stack) {
            if (stack.isEmpty()) {
                return false;
            }
            if (this.ingredient != null) {
                return this.ingredient.test(stack);
            }
            if (this.fish != null) {
                return this.fish.test(stack);
            }
            for (Supplier<? extends ItemLike> item : this.items) {
                if (stack.is(item.get().asItem())) {
                    return true;
                }
            }
            return false;
        }

        /** Was das Fenster für die Zutat zeigt (bei Fischen ein paar Arten der Gruppe, im Wechsel). */
        public List<Item> examples() {
            if (this.fish != null) {
                return this.fish.samples();
            }
            if (this.ingredient != null) {
                return this.ingredient.items().limit(24).map(Holder::value).toList();
            }
            List<Item> list = new ArrayList<>(this.items.size());
            for (Supplier<? extends ItemLike> item : this.items) {
                list.add(item.get().asItem());
            }
            return list;
        }
    }

    /** Eine Wirkung des Gerichts (in der Güte „einfach“). */
    public record Effect(Holder<MobEffect> effect, int seconds, int amplifier) {}

    private final String id;
    private final World world;
    private final List<Place> places;
    private final List<Need> needs;
    private final int portions;
    private final Vessel vessel;
    private final int nutrition;
    private final float saturation;
    private final List<Effect> effects;
    private final boolean sweet;
    private final int strong;
    private @Nullable DeferredItem<DishItem> item;

    Dish(String id, World world, List<Place> places, List<Need> needs, int portions, Vessel vessel, int nutrition,
            float saturation, List<Effect> effects, boolean sweet, int strong) {
        this.strong = strong;
        this.id = id;
        this.world = world;
        this.places = List.copyOf(places);
        this.sweet = sweet;
        this.needs = List.copyOf(needs);
        this.portions = portions;
        this.vessel = vessel;
        this.nutrition = nutrition;
        this.saturation = saturation;
        this.effects = List.copyOf(effects);
    }

    void bind(DeferredItem<DishItem> item) {
        this.item = item;
    }

    public String id() {
        return this.id;
    }

    public World world() {
        return this.world;
    }

    public Station station() {
        return this.places.get(0).station();
    }

    public List<CookGame> games() {
        return this.places.get(0).games();
    }

    /** Alle Kochstellen, an denen es geht (2.0). */
    public List<Place> places() {
        return this.places;
    }

    @Override
    public boolean at(Station station) {
        for (Place place : this.places) {
            if (place.station() == station) {
                return true;
            }
        }
        return false;
    }

    @Override
    public List<CookGame> games(Station station) {
        for (Place place : this.places) {
            if (place.station() == station) {
                return place.games();
            }
        }
        return this.games();
    }

    @Override
    public int most(Station station) {
        return station.most();
    }

    /** Wie stark ein Getränk ist (0: ohne Alkohol; sonst wie in {@code brewing.Drinks} – davon wird man beschwipst). */
    public int strong() {
        return this.strong;
    }

    /** Süß oder ein Getränk (2.0): Dann verfeinert man es mit Lebkuchengewürz statt mit Burggewürz. */
    public boolean sweet() {
        return this.sweet;
    }

    public List<Need> needs() {
        return this.needs;
    }

    /** Die Fischzutaten (in der Reihenfolge der Zutaten). */
    public List<Need> fishNeeds() {
        return this.needs.stream().filter(need -> need.fish() != null).toList();
    }

    public int portions() {
        return this.portions;
    }

    public Vessel vessel() {
        return this.vessel;
    }

    public int nutrition() {
        return this.nutrition;
    }

    public float saturation() {
        return this.saturation;
    }

    public List<Effect> effects() {
        return this.effects;
    }

    public DishItem item() {
        if (this.item == null) {
            throw new IllegalStateException("Gericht ohne Gegenstand: " + this.id);
        }
        return this.item.get();
    }

    public DeferredItem<DishItem> holder() {
        if (this.item == null) {
            throw new IllegalStateException("Gericht ohne Gegenstand: " + this.id);
        }
        return this.item;
    }

    public String translationKey() {
        return "item.kingdomsatwar." + this.id;
    }

    @Override
    public ItemStack icon() {
        return this.item().getDefaultInstance();
    }

    @Override
    public Component title() {
        return Component.translatable(this.translationKey());
    }

    /** Wie lange das Kochen ungefähr dauert (Sekunden, alle Spiele zusammen). */
    public float seconds() {
        float sum = 0.0f;
        for (CookGame game : this.games()) {
            sum += game.seconds;
        }
        return sum;
    }

    /** So lange dauert das Kochen mindestens (Ticks) – schneller kann niemand spielen. */
    public int minTicks() {
        return this.minTicks(this.station());
    }

    @Override
    public int minTicks(Station station) {
        float sum = 0.0f;
        for (CookGame game : this.games(station)) {
            sum += game.minSeconds;
        }
        return Math.round(sum * 20.0f);
    }

    // =====================================================================================
    // Güte
    // =====================================================================================

    /** Nährwert und Sättigung in dieser Güte (Getränke trinkt man auch satt). */
    public FoodProperties food(DishQuality quality) {
        FoodProperties.Builder builder = new FoodProperties.Builder().nutrition(this.nutrition + quality.nutrition)
                .saturationModifier(Math.min(1.6f, this.saturation * quality.saturation));
        return (this.vessel.drink() ? builder.alwaysEdible() : builder).build();
    }

    /**
     * Die Wirkungen in dieser Güte: länger, und meisterhaft die erste eine Stufe stärker – aber nur von I auf II (was schon II ist,
     * bleibt II; sonst wäre ein Festmahl stärker als ein verzauberter Goldapfel).
     */
    public List<MobEffectInstance> effectInstances(DishQuality quality) {
        List<MobEffectInstance> list = new ArrayList<>(this.effects.size());
        for (int i = 0; i < this.effects.size(); i++) {
            Effect effect = this.effects.get(i);
            int amplifier = i == 0 ? Math.min(Math.max(effect.amplifier(), 1), effect.amplifier() + quality.amplifier) : effect.amplifier();
            list.add(new MobEffectInstance(effect.effect(), Math.round(effect.seconds() * 20 * quality.duration), amplifier));
        }
        return list;
    }

    /** Wie man es isst (anderthalb Sekunden) oder trinkt (wie einen Trank), dann wirkt es. */
    public Consumable consumable(DishQuality quality) {
        Consumable.Builder builder = switch (this.vessel) {
            case BOTTLE, MUG, GOBLET -> Consumables.defaultDrink();
            case BOWL -> Consumables.defaultFood().consumeSeconds(1.6f);
            default -> Consumables.defaultFood().consumeSeconds(1.4f);
        };
        List<MobEffectInstance> list = this.effectInstances(quality);
        if (!list.isEmpty()) {
            builder.onConsume(new ApplyStatusEffectsConsumeEffect(list));
        }
        return builder.build();
    }

    /** {@code count} Portionen in dieser Güte (einfach ohne Angabe – so stapeln sie sich mit denen aus dem Kreativ-Tab). */
    public ItemStack make(DishQuality quality, int count) {
        ItemStack stack = new ItemStack(this.item(), count);
        if (quality != DishQuality.SIMPLE) {
            stack.set(Kitchen.DISH_QUALITY.get(), quality.ordinal());
            stack.set(DataComponents.FOOD, this.food(quality));
            stack.set(DataComponents.CONSUMABLE, this.consumable(quality));
        }
        return stack;
    }
}
