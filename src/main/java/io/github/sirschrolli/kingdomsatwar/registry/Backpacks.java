package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.backpack.BackpackItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Der Rucksack (seit 2.0) – ein Ziel für die ersten zehn, zwanzig Stunden:
 * <ul>
 *     <li><b>Verstärktes Leder</b> – Leder, mit Faden und einem Eisenbarren vernietet (zwei Stück je Rezept).</li>
 *     <li><b>Rucksack</b> – sechs verstärktes Leder, zwei Mithrilbarren (tief unten in der Oberwelt) und eine Truhe: 27 Plätze,
 *     immer dabei.</li>
 *     <li><b>Rucksack-Erweiterung</b> – Seesilber aus dem Urmeer, Chaoseisen aus dem Abgrund und verstärktes Leder.</li>
 *     <li><b>Großer Rucksack</b> – am Schmiedetisch: Erweiterung + Rucksack + verstärktes Leder. 54 Plätze; der Inhalt des
 *     alten Rucksacks bleibt drin.</li>
 * </ul>
 */
public final class Backpacks {
    private Backpacks() {}

    /** Lädt die Klasse (Registrierung der Gegenstände). */
    public static void init() {}

    public static final DeferredItem<Item> REINFORCED_LEATHER = ModItems.ITEMS.registerSimpleItem("reinforced_leather", p -> p);

    public static final DeferredItem<BackpackItem> BACKPACK = ModItems.ITEMS.registerItem("backpack", p -> new BackpackItem(3, p),
            p -> p.stacksTo(1).rarity(Rarity.UNCOMMON).component(DataComponents.CONTAINER, ItemContainerContents.EMPTY));

    public static final DeferredItem<Item> BACKPACK_UPGRADE = ModItems.ITEMS.registerSimpleItem("backpack_upgrade",
            p -> p.stacksTo(16).rarity(Rarity.UNCOMMON).component(DataComponents.LORE, ModItems.lore("backpack_upgrade", 2)));

    public static final DeferredItem<BackpackItem> LARGE_BACKPACK = ModItems.ITEMS.registerItem("large_backpack", p -> new BackpackItem(6, p),
            p -> p.stacksTo(1).rarity(Rarity.RARE).fireResistant().component(DataComponents.CONTAINER, ItemContainerContents.EMPTY));

    static {
        ModItems.RESOURCE_TAB.add(REINFORCED_LEATHER);
        ModItems.RESOURCE_TAB.add(BACKPACK_UPGRADE);
        ModItems.EQUIPMENT_TAB.add(BACKPACK);
        ModItems.EQUIPMENT_TAB.add(LARGE_BACKPACK);
    }
}
