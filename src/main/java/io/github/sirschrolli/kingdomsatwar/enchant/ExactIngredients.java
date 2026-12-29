package io.github.sirschrolli.kingdomsatwar.enchant;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;

/**
 * Das Rezeptbuch achtet in Minecraft nur auf den Gegenstand, nicht darauf, was in ihm steckt. Für „Reparatur abschreiben“ hielt es
 * deshalb jedes verzauberte Buch für das richtige: Es zeigte das Rezept als machbar und legte dann etwa ein Buch mit Schutz III ins
 * Feld – heraus kam nichts. Bei Zutaten, die mehr verlangen als den Gegenstand, zählt hier nur noch, was wirklich passt.
 */
public final class ExactIngredients {
    /** Server: die strengen Zutaten des Rezepts, das gerade ausgelegt wird (je Thread: Zu Hause rechnet der Client im selben Programm). */
    private static final ThreadLocal<List<Ingredient>> PLACING = new ThreadLocal<>();
    /** Client: was der Spieler bei sich und im Feld hat. */
    private static Supplier<List<ItemStack>> atHand = List::of;

    private ExactIngredients() {}

    private static List<Ingredient> strict(List<Ingredient> ingredients) {
        return ingredients.stream().filter(ingredient -> !ingredient.isSimple()).toList();
    }

    /** Legt ein Rezept aus dem Rezeptbuch ins Feld; genommen wird dabei nur, was {@link #fits} erlaubt. */
    public static <T> T placing(Recipe<?> recipe, Supplier<T> place) {
        List<Ingredient> strict = strict(recipe.placementInfo().ingredients());
        if (strict.isEmpty()) {
            return place.get();
        }
        PLACING.set(strict);
        try {
            return place.get();
        } finally {
            PLACING.remove();
        }
    }

    /** Darf dieser Stapel für das Rezept genommen werden, das gerade ausgelegt wird? (Sonst, wenn keines ausgelegt wird: ja.) */
    public static boolean fits(ItemStack stack) {
        List<Ingredient> strict = PLACING.get();
        if (strict == null) {
            return true;
        }
        boolean meant = false;
        for (Ingredient ingredient : strict) {
            if (ingredient.test(stack)) {
                return true;
            }
            meant |= ingredient.items().anyMatch(item -> stack.is(item));
        }
        return !meant;
    }

    /** Womit der Client vergleicht. */
    public static void atHand(Supplier<List<ItemStack>> view) {
        atHand = view;
    }

    /** Rezeptbuch: Hat der Spieler für jede strenge Zutat wirklich etwas Passendes? */
    public static boolean available(Optional<List<Ingredient>> needs) {
        return available(needs, atHand);
    }

    public static boolean available(Optional<List<Ingredient>> needs, Supplier<List<ItemStack>> view) {
        List<Ingredient> strict = needs.map(ExactIngredients::strict).orElse(List.of());
        if (strict.isEmpty()) {
            return true;
        }
        List<ItemStack> here = view.get();
        return strict.stream().allMatch(ingredient -> here.stream().anyMatch(ingredient::test));
    }
}
