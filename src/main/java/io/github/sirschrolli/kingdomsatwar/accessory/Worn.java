package io.github.sirschrolli.kingdomsatwar.accessory;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

/**
 * Was ein Spieler an Zubehör trägt (seit 2.0): acht Plätze (siehe {@link AccessorySlot}). Unveränderlich – jede Änderung ist
 * ein neues {@code Worn} (so merkt die Anlage, dass sie neu verschickt werden muss).
 *
 * <p>Gespeichert wird jeder belegte Platz mit seinem Gegenstand. Verschickt wird es an alle, die den Spieler sehen (der
 * Rucksack soll auf seinem Rücken sichtbar sein) – aber ohne den Inhalt des Rucksacks: Was darin ist, geht nur den Träger an,
 * und sein Fenster bekommt es ohnehin über das Menü.
 */
public record Worn(List<ItemStack> stacks) {
    public static final Worn EMPTY = new Worn(Collections.nCopies(AccessorySlot.SIZE, ItemStack.EMPTY));

    /** Ein belegter Platz (für das Speichern). */
    private record Entry(int slot, ItemStack stack) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(0, AccessorySlot.SIZE - 1).fieldOf("slot").forGetter(Entry::slot),
                ItemStack.CODEC.fieldOf("item").forGetter(Entry::stack)
        ).apply(i, Entry::new));
    }

    public static final Codec<Worn> CODEC = Entry.CODEC.listOf().xmap(Worn::fromEntries, Worn::entries);

    public static final StreamCodec<RegistryFriendlyByteBuf, Worn> STREAM_CODEC = ItemStack.OPTIONAL_STREAM_CODEC
            .apply(ByteBufCodecs.list(AccessorySlot.SIZE))
            .map(Worn::new, worn -> worn.stacks().stream().map(Worn::withoutContents).toList());

    public Worn {
        List<ItemStack> list = new ArrayList<>(AccessorySlot.SIZE);
        for (int i = 0; i < AccessorySlot.SIZE; i++) {
            ItemStack stack = i < stacks.size() ? stacks.get(i) : ItemStack.EMPTY;
            list.add(stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack);
        }
        stacks = Collections.unmodifiableList(list);
    }

    private static Worn fromEntries(List<Entry> entries) {
        List<ItemStack> list = new ArrayList<>(Collections.nCopies(AccessorySlot.SIZE, ItemStack.EMPTY));
        for (Entry entry : entries) {
            list.set(entry.slot(), entry.stack());
        }
        return new Worn(list);
    }

    private List<Entry> entries() {
        List<Entry> out = new ArrayList<>();
        for (int i = 0; i < AccessorySlot.SIZE; i++) {
            if (!this.stacks.get(i).isEmpty()) {
                out.add(new Entry(i, this.stacks.get(i)));
            }
        }
        return out;
    }

    /** Ein Rucksack wird ohne Inhalt verschickt (die anderen sehen nur, dass er da ist). */
    private static ItemStack withoutContents(ItemStack stack) {
        if (stack.isEmpty() || !stack.has(DataComponents.CONTAINER)) {
            return stack;
        }
        ItemStack copy = stack.copy();
        copy.set(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        return copy;
    }

    public ItemStack get(int slot) {
        return this.stacks.get(slot);
    }

    /** Dasselbe mit einem anderen Gegenstand auf Platz {@code slot}. */
    public Worn with(int slot, ItemStack stack) {
        List<ItemStack> list = new ArrayList<>(this.stacks);
        list.set(slot, stack);
        return new Worn(list);
    }

    public boolean isEmpty() {
        for (ItemStack stack : this.stacks) {
            if (!stack.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** Welche verschiedenen Zubehörteile getragen werden (gleiche nur einmal). */
    public Set<Accessory> active() {
        return active(this.stacks);
    }

    /** Welche verschiedenen Zubehörteile in diesen Gegenständen stecken. */
    public static Set<Accessory> active(Iterable<ItemStack> stacks) {
        Set<Accessory> out = EnumSet.noneOf(Accessory.class);
        for (ItemStack stack : stacks) {
            if (stack.getItem() instanceof AccessoryItem item) {
                out.add(item.accessory());
            }
        }
        return out;
    }

    /** Die Summe aller Wirkungen (jedes Teil einmal), in der Reihenfolge von {@link AccessoryStat}. */
    public Map<AccessoryStat, Double> totals() {
        return totals(this.active());
    }

    public static Map<AccessoryStat, Double> totals(Set<Accessory> active) {
        EnumMap<AccessoryStat, Double> out = new EnumMap<>(AccessoryStat.class);
        for (Accessory accessory : active) {
            accessory.stats().forEach((stat, value) -> out.merge(stat, value, Double::sum));
        }
        return out;
    }

    /** Wie stark eine Wirkung insgesamt ist (0: gar nicht). */
    public double total(AccessoryStat stat) {
        double sum = 0.0;
        for (Accessory accessory : this.active()) {
            sum += accessory.stats().getOrDefault(stat, 0.0);
        }
        return sum;
    }
}
