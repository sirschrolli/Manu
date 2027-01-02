package io.github.sirschrolli.kingdomsatwar.knight;

import io.github.sirschrolli.kingdomsatwar.registry.Knights;
import io.github.sirschrolli.kingdomsatwar.registry.ModEquipment;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.AttackRange;
import net.minecraft.world.item.component.DyedItemColor;

/**
 * Die Ritterlanze (seit 2.5.2): ein langer Schaft aus Eschenholz mit stählerner Spitze und Brechscheibe vor dem Griff. Man legt
 * sie ein wie einen Speer (Taste halten) – getroffen wird mit der Wucht, mit der man anreitet: im Galopp gewaltig, zu Fuß kaum
 * (unter {@value #MIN_CHARGE} Blöcken je Sekunde gar nicht). Wer im Sattel sitzt, fliegt hinaus (ab {@value #UNHORSE} Blöcken je
 * Sekunde, leichter als mit jedem Speer). Gefärbt trägt sie einen Wimpel und eine Spirale um den Schaft in dieser Farbe.
 */
public final class KnightLance {
    private KnightLance() {}

    /** Erst ab dieser Geschwindigkeit (Blöcke je Sekunde, gegenüber dem Ziel) trifft die eingelegte Lanze: schneller als zu Fuß. */
    public static final float MIN_CHARGE = 7.5f;
    /** Ab dieser eigenen Geschwindigkeit hebt sie Reiter aus dem Sattel (Speere von Minecraft: 10 bis 14). */
    public static final float UNHORSE = 8.0f;
    /** Schaden je Block und Sekunde (Speere von Minecraft: 0,7 bis 1,2). */
    public static final float FORCE = 1.3f;

    /**
     * Wie ein Speer: langsam im Stoß (1,3 Sekunden), eingelegt nach gut einer halben Sekunde bereit; Reiter heben bis 4 Sekunden,
     * zurückstoßen bis 7, treffen bis 12 Sekunden nach dem Einlegen. Länger als ein Speer: trifft auf 2,5 bis 5,5 Blöcke.
     */
    public static Item.Properties properties() {
        return new Item.Properties()
                .spear(ModEquipment.STEEL_TOOLS, 1.3f, FORCE, 0.55f, 4.0f, UNHORSE, 7.0f, 5.5f, 12.0f, MIN_CHARGE)
                .component(DataComponents.ATTACK_RANGE, new AttackRange(2.5f, 5.5f, 2.5f, 7.5f, 0.25f, 0.5f));
    }

    public static boolean is(ItemStack stack) {
        return stack.is(Knights.KNIGHT_LANCE.get());
    }

    /** Die Farbe des Wimpels (RGB) – oder -1, wenn das keine gefärbte Ritterlanze ist. */
    public static int pennant(ItemStack stack) {
        if (stack.isEmpty() || !is(stack)) {
            return -1;
        }
        DyedItemColor dyed = stack.get(DataComponents.DYED_COLOR);
        return dyed == null ? -1 : dyed.rgb() & 0xFFFFFF;
    }

    /** Eine Ritterlanze mit Wimpel in der Farbe {@code rgb}. */
    public static ItemStack withPennant(int rgb) {
        ItemStack stack = new ItemStack(Knights.KNIGHT_LANCE.get());
        stack.set(DataComponents.DYED_COLOR, new DyedItemColor(rgb & 0xFFFFFF));
        return stack;
    }
}
