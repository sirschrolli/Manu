package io.github.sirschrolli.kingdomsatwar.knight;

import io.github.sirschrolli.kingdomsatwar.registry.ModTags;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;

/**
 * Rossharnische (seit 2.5.1): Kettenharnisch, Stahlharnisch und Mithrilharnisch. Färbt man einen (wie Lederrüstung, in der
 * Werkbank mit Farbstoff), trägt das Ross darüber eine Schabracke in dieser Farbe – Tuch mit goldenem Saum und Lilien, das bis über
 * die Knie fällt und im Gang schwingt; im Kessel wäscht man sie wieder ab.
 */
public final class Bardings {
    private Bardings() {}

    /** Die Farbe des eigenen Heeres: Blau (die Reiche tragen ihre eigenen Farben). */
    public static final int ARMY_BLUE = DyeColor.BLUE.getTextureDiffuseColor() & 0xFFFFFF;

    /** Die Farbe der Schabracke (RGB) – oder -1, wenn dieser Gegenstand kein gefärbter Rossharnisch der Mod ist. */
    public static int caparison(ItemStack stack) {
        if (stack.isEmpty() || !stack.is(ModTags.Items.BARDINGS)) {
            return -1;
        }
        DyedItemColor dyed = stack.get(DataComponents.DYED_COLOR);
        return dyed == null ? -1 : dyed.rgb() & 0xFFFFFF;
    }

    /** Ein Rossharnisch mit Schabracke in der Farbe {@code rgb}. */
    public static ItemStack caparisoned(Item barding, int rgb) {
        ItemStack stack = new ItemStack(barding);
        stack.set(DataComponents.DYED_COLOR, new DyedItemColor(rgb & 0xFFFFFF));
        return stack;
    }
}
