package io.github.sirschrolli.kingdomsatwar.accessory;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.backpack.BackpackItem;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Die Zubehörplätze (seit 2.0): Rücken (der Rucksack), zwei Amulette, zwei Ringe, zwei Armreife und ein Gürtel – und seit 2.2
 * die Kleidung aus der Schneiderei: Kapuze, Wappenrock und Umhang. Die Nummern sind die Plätze in {@link Worn} und im
 * Zubehörfenster.
 */
public enum AccessorySlot {
    BACK("back", 0, 1),
    NECKLACE("necklace", 1, 2),
    RING("ring", 3, 2),
    BRACELET("bracelet", 5, 2),
    BELT("belt", 7, 1),
    HOOD("hood", 8, 1),
    TABARD("tabard", 9, 1),
    CLOAK("cloak", 10, 1);

    /** Zahl aller Plätze. */
    public static final int SIZE = 11;

    private final String name;
    private final int first;
    private final int count;

    AccessorySlot(String name, int first, int count) {
        this.name = name;
        this.first = first;
        this.count = count;
    }

    public String id() {
        return this.name;
    }

    /** Der erste Platz dieser Art. */
    public int first() {
        return this.first;
    }

    /** Wie viele Plätze dieser Art es gibt. */
    public int count() {
        return this.count;
    }

    public boolean contains(int index) {
        return index >= this.first && index < this.first + this.count;
    }

    /** Die Art eines Platzes. */
    public static AccessorySlot of(int index) {
        for (AccessorySlot slot : values()) {
            if (slot.contains(index)) {
                return slot;
            }
        }
        throw new IllegalArgumentException("Kein Zubehörplatz: " + index);
    }

    /** Wohin ein Gegenstand gehört (null: nirgends). */
    public static @Nullable AccessorySlot of(ItemStack stack) {
        if (stack.getItem() instanceof BackpackItem) {
            return BACK;
        }
        if (stack.getItem() instanceof io.github.sirschrolli.kingdomsatwar.tailoring.GarmentItem garment) {
            return garment.garment().slot();
        }
        if (stack.getItem() instanceof io.github.sirschrolli.kingdomsatwar.festival.crown.RoyalMantleItem) {
            return CLOAK;
        }
        return stack.getItem() instanceof AccessoryItem item ? item.accessory().slot() : null;
    }

    /** Darf das auf einen Platz dieser Art? */
    public boolean accepts(ItemStack stack) {
        return !stack.isEmpty() && of(stack) == this;
    }

    /** Das Bild des leeren Platzes ({@code textures/gui/sprites/container/slot/accessory_<art>.png}). */
    public Identifier icon() {
        return KingdomsAtWar.id("container/slot/accessory_" + this.name);
    }

    /** Name des Platzes (für den Tooltip über einem leeren Platz). */
    public String translationKey() {
        return "accessory.kingdomsatwar.slot." + this.name;
    }
}
