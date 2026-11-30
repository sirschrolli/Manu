package io.github.sirschrolli.kingdomsatwar.registry;

import java.util.function.Supplier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.registries.DeferredItem;

/** Himmel und Jahreszeiten (seit 2.4.0): der Blutmondsplitter. */
public final class Sky {
    private Sky() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    /** Ein Splitter des Blutmonds: manchmal die Beute eines Monsters, das in einer Blutmondnacht erschien. */
    public static final DeferredItem<Item> BLOOD_MOON_SHARD = tab(ModItems.ITEMS.registerItem("blood_moon_shard", Item::new,
            () -> new Item.Properties().rarity(Rarity.UNCOMMON).component(net.minecraft.core.component.DataComponents.LORE,
                    ModItems.lore("blood_moon_shard", 2))));

    private static <T extends Supplier<? extends ItemLike>> T tab(T entry) {
        ModItems.RESOURCE_TAB.add(entry);
        return entry;
    }
}
