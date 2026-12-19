package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.block.jail.JailLedgerBlock;
import io.github.sirschrolli.kingdomsatwar.block.jail.PrisonBunkBlock;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Kerker und Lösegeld (seit 3.2.4): die Fesseln für Banditen, die sich ergeben haben, das Pult des Kerkermeisters (dort gibt man sie ab
 * und entscheidet über Lösegeld oder Kopfgeld) und die Pritsche, auf der ein Gefangener sitzt. Die Regeln: {@link
 * io.github.sirschrolli.kingdomsatwar.bounty.Jail}.
 */
public final class Jails {
    private Jails() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    /** Fesseln: zwei eiserne Schellen an einer Kette. */
    public static final DeferredItem<Item> SHACKLES = shackles();

    /** Das Pult des Kerkermeisters: ein Schreibpult mit dem aufgeschlagenen Kerkerbuch und dem Schlüsselbund. */
    public static final DeferredBlock<JailLedgerBlock> JAIL_LEDGER = ModBlocks.blockWithItem("jail_ledger", JailLedgerBlock::new,
            p -> p.mapColor(MapColor.COLOR_BROWN).instrument(NoteBlockInstrument.BASS).strength(2.0f, 3.0f).sound(SoundType.WOOD).noOcclusion()
                    .ignitedByLava(),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("jail_ledger", 2)), ModItems.KINGDOM_TAB);

    /** Die Pritsche: ein niedriges Brettergestell mit Stroh – hier sitzt ein Gefangener (oder wer sich sonst setzt). */
    public static final DeferredBlock<PrisonBunkBlock> PRISON_BUNK = ModBlocks.blockWithItem("prison_bunk", PrisonBunkBlock::new,
            p -> p.mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASS).strength(1.5f, 3.0f).sound(SoundType.WOOD).noOcclusion()
                    .ignitedByLava(),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("prison_bunk", 2)), ModItems.KINGDOM_TAB);

    private static DeferredItem<Item> shackles() {
        DeferredItem<Item> item = ModItems.ITEMS.registerItem("shackles", Item::new,
                p -> p.stacksTo(16).component(DataComponents.LORE, ModItems.lore("shackles", 2)));
        ModItems.KINGDOM_TAB.add(item);
        return item;
    }
}
