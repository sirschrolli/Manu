package io.github.sirschrolli.kingdomsatwar.kitchen;

import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/**
 * Welche Gerichte man kochen kann (seit 1.0 Beta 11, beim Testen gewünscht: „die Rezepte soll man kaufen oder finden müssen“). Von
 * Anfang an kann man ein paar Grundgerichte der Oberwelt ({@link #STARTERS}, je Kochstelle zwei oder drei); jedes andere lernt man aus
 * einer Rezeptkarte ({@link RecipeCardItem}) – zu kaufen beim Wirt und bei den Händlern der anderen Welten, zu finden in den Truhen der
 * Bauwerke jeder Welt. Was einer gelernt hat, können alle auf dieser Welt kochen (gespeichert an der Oberwelt). Im Kreativmodus kann
 * man alles.
 */
public final class KitchenRecipes {
    /** Die Grundgerichte: von Anfang an bekannt. */
    public static final Set<String> STARTERS = Set.of(
            // Herd
            "potato_soup", "fried_potatoes", "pancakes",
            // Ofen
            "farmhouse_bread", "roast_chicken",
            // Brett
            "farmers_salad", "fruit_salad",
            // die Tische der Burgküche (2.0): je Tisch eines, damit man gleich anfangen kann
            "sausage_roll", "pea_soup", "rye_loaf", "spit_lamb", "bread_dumplings", "buttermilk", "honey_waffles", "apple_must", "herb_tea");

    private KitchenRecipes() {}

    /** Alle Gerichte, die man auf dieser Welt kochen kann (Grundgerichte und gelernte), als Kennungen. */
    public static Set<String> known(MinecraftServer server) {
        Set<String> all = new LinkedHashSet<>(STARTERS);
        all.addAll(server.overworld().getData(ModAttachments.KITCHEN_RECIPES));
        return all;
    }

    /** Kann man {@code dish} auf dieser Welt kochen? */
    public static boolean knows(MinecraftServer server, Dish dish) {
        return STARTERS.contains(dish.id()) || server.overworld().getData(ModAttachments.KITCHEN_RECIPES).contains(dish.id());
    }

    /** Für Spieltests: Diese Spieler können alles – ohne das Wissen der Welt zu ändern, das sich alle Tests teilen. */
    private static final Set<java.util.UUID> CHEFS = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** Für Spieltests: {@code player} kann alles kochen. */
    public static void chef(Player player) {
        CHEFS.add(player.getUUID());
    }

    /** Darf {@code player} {@code dish} kochen (bekannt – oder im Kreativmodus)? */
    public static boolean mayCook(Player player, Dish dish) {
        MinecraftServer server = player.level().getServer();
        return player.isCreative() || CHEFS.contains(player.getUUID()) || server == null || knows(server, dish);
    }

    /** Lernt {@code dish} für alle auf dieser Welt. {@code true}, wenn es neu war. */
    public static boolean learn(MinecraftServer server, Dish dish) {
        if (knows(server, dish)) {
            return false;
        }
        List<String> known = new ArrayList<>(server.overworld().getData(ModAttachments.KITCHEN_RECIPES));
        known.add(dish.id());
        server.overworld().setData(ModAttachments.KITCHEN_RECIPES, List.copyOf(known));
        return true;
    }

    /** Für Tests und Vorführungen: Man kann alles. */
    public static void learnAll(MinecraftServer server) {
        List<String> known = new ArrayList<>();
        for (Dish dish : Dishes.all()) {
            if (!STARTERS.contains(dish.id())) {
                known.add(dish.id());
            }
        }
        server.overworld().setData(ModAttachments.KITCHEN_RECIPES, List.copyOf(known));
    }

    /** Für Tests: Man kann wieder nur die Grundgerichte. */
    public static void forgetAll(MinecraftServer server) {
        server.overworld().setData(ModAttachments.KITCHEN_RECIPES, List.of());
    }

    /**
     * Ein Rezept dieser Welt, das man noch nicht kennt – zufällig (sonst irgendeines dieser Welt, damit man es weitergeben kann); {@code null},
     * wenn die Welt keine Gerichte hat.
     */
    public static @Nullable Dish pick(MinecraftServer server, Dish.World world, net.minecraft.util.RandomSource random) {
        List<Dish> unknown = new ArrayList<>();
        List<Dish> any = new ArrayList<>();
        for (Dish dish : Dishes.all()) {
            if (dish.world() == world && !STARTERS.contains(dish.id())) {
                any.add(dish);
                if (!knows(server, dish)) {
                    unknown.add(dish);
                }
            }
        }
        List<Dish> from = !unknown.isEmpty() ? unknown : any;
        return from.isEmpty() ? null : from.get(random.nextInt(from.size()));
    }
}
