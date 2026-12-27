package io.github.sirschrolli.kingdomsatwar.kitchen;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Was an einer Kochstelle entsteht (seit 1.1): ein Gericht der großen Küche ({@link Dish}) oder ein einfaches ({@link HomeDish}). */
public sealed interface Meal permits Dish, HomeDish {
    /** Bei Gerichten der großen Küche ihr Name („goulash“), bei einfachen die Kennung des Rezepts („minecraft:cooked_beef“). */
    String id();

    Station station();

    List<CookGame> games();

    List<Dish.Need> needs();

    /** So viele Stück gibt eine Ladung. */
    int portions();

    /** So lange dauert das Kochen mindestens (Ticks) – schneller kann niemand spielen. */
    int minTicks();

    /** Wie es aussieht (für Listen und die Bühne der Minispiele). */
    ItemStack icon();

    Component title();
}
