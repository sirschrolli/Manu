package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.block.WagonWheelBlock;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Die Abenteuer (seit 3.1): was zu den Questreihen gehört – die Schatulle der Karawane, die der Hauptmann einer Bande bei sich trägt,
 * und das Wagenrad (bei der überfallenen Karawane, zum Bauen).
 */
public final class Adventures {
    private Adventures() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    /** Die Schatulle der Karawane: das Diebesgut, das der Hauptmann der Bande bei sich trug – zurück zum Gildenherold damit. */
    public static final DeferredItem<Item> CARAVAN_CASKET = add(ModItems.ITEMS.registerSimpleItem("caravan_casket",
            p -> p.stacksTo(1).rarity(Rarity.UNCOMMON).component(DataComponents.LORE, ModItems.lore("caravan_casket", 2))));

    /** Ein Wagenrad: liegt, lehnt oder hängt. */
    public static final DeferredBlock<WagonWheelBlock> WAGON_WHEEL = ModBlocks.blockWithItem("wagon_wheel", WagonWheelBlock::new,
            p -> p.mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASS).strength(1.5f).sound(SoundType.WOOD).noOcclusion().ignitedByLava(),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("wagon_wheel", 1)), ModBlocks.KINGDOM_TAB);

    private static DeferredItem<Item> add(DeferredItem<Item> item) {
        ModItems.KINGDOM_TAB.add(item);
        return item;
    }
}
