package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.world.expedition.ExpeditionLeg;
import io.github.sirschrolli.kingdomsatwar.world.expedition.ExpeditionNoteItem;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Die verschollene Expedition (seit 3.3.10): das Kartenblatt des Kartografen Aldric Weißdorn, das in jedem Lager seiner Expedition
 * liegt und – entziffert – zum nächsten Lager führt.
 */
public final class Expeditions {
    private Expeditions() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    /** Zu welcher Spur und welchem Lager ein Kartenblatt gehört. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ExpeditionLeg>> LEG = ModDataComponents.COMPONENTS.registerComponentType(
            "expedition_leg", builder -> builder.persistent(ExpeditionLeg.CODEC).networkSynchronized(ExpeditionLeg.STREAM_CODEC));

    /** Aldrics Kartenblatt: eine Skizze des Weges zum nächsten Lager – mit Rechtsklick entziffert, wird es eine Karte. */
    public static final DeferredItem<ExpeditionNoteItem> EXPEDITION_NOTE = ModItems.ITEMS.registerItem("expedition_note", ExpeditionNoteItem::new,
            p -> p.stacksTo(1).rarity(Rarity.UNCOMMON).component(DataComponents.LORE, ModItems.lore("expedition_note", 1)));

    static {
        ModItems.KINGDOM_TAB.add(EXPEDITION_NOTE);
    }
}
