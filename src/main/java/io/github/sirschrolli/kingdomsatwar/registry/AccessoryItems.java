package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.accessory.Accessory;
import io.github.sirschrolli.kingdomsatwar.accessory.AccessoryItem;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Das Zubehör (seit 2.0): acht Ringe, sieben Amulette, sechs Armreife und fünf Gürtel, dazu die sieben Relikte der Hüter – je
 * ein Gegenstand (einzeln, nicht stapelbar), im Reiter der Ausrüstung.
 */
public final class AccessoryItems {
    private AccessoryItems() {}

    /** Lädt die Klasse (Registrierung der Gegenstände). */
    public static void init() {}

    private static final Map<Accessory, DeferredItem<AccessoryItem>> ITEMS_MUTABLE = new EnumMap<>(Accessory.class);
    public static final Map<Accessory, DeferredItem<AccessoryItem>> ITEMS = Collections.unmodifiableMap(ITEMS_MUTABLE);

    static {
        for (Accessory accessory : Accessory.values()) {
            DeferredItem<AccessoryItem> item = ModItems.ITEMS.registerItem(accessory.id(), p -> new AccessoryItem(accessory, p),
                    p -> {
                        Item.Properties properties = p.stacksTo(1).rarity(accessory.rarity());
                        return accessory == Accessory.EMBER_AMULET || accessory == Accessory.JAILER_BRACELET || accessory == Accessory.FORGE_HEART
                                ? properties.fireResistant() : properties;
                    });
            ITEMS_MUTABLE.put(accessory, item);
            ModItems.EQUIPMENT_TAB.add(item);
        }
    }

    public static AccessoryItem get(Accessory accessory) {
        return ITEMS.get(accessory).get();
    }
}
