package io.github.sirschrolli.kingdomsatwar.kitchen;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Was an einer Kochstelle entsteht (seit 1.1): ein Gericht der großen Küche ({@link Dish}) oder ein einfaches ({@link HomeDish}). */
public sealed interface Meal permits Dish, HomeDish {
    /** Bei Gerichten der großen Küche ihr Name („goulash“), bei einfachen die Kennung des Rezepts („minecraft:cooked_beef“). */
    String id();

    /** Die Kochstelle, an der es zu Hause ist. */
    Station station();

    /** Geht es auch an dieser Kochstelle (2.0: den Spieß brät man in der Pfanne oder auf dem Grill)? */
    default boolean at(Station station) {
        return this.station() == station;
    }

    /** Die Minispiele an seiner eigenen Kochstelle. */
    List<CookGame> games();

    /** Die Minispiele an dieser Kochstelle. */
    default List<CookGame> games(Station station) {
        return this.games();
    }

    List<Dish.Need> needs();

    /** So viele Stück gibt eine Ladung. */
    int portions();

    /** So viele Ladungen gehen an dieser Kochstelle höchstens auf einmal. */
    int most(Station station);

    /** So lange dauert das Kochen mindestens (Ticks) – schneller kann niemand spielen. */
    int minTicks();

    /** Wie {@link #minTicks()}, an dieser Kochstelle. */
    default int minTicks(Station station) {
        return this.minTicks();
    }

    /** Wie es aussieht (für Listen und die Bühne der Minispiele). */
    ItemStack icon();

    Component title();
}
