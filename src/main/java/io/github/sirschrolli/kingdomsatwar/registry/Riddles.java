package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.riddle.RiddleHunt;
import io.github.sirschrolli.kingdomsatwar.riddle.RiddleMapItem;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Die Rätsel-Schatzsuche (seit 2.6.0): die {@link RiddleMapItem Rätselkarte}, was auf ihr steht, und der Rätselstein, der an den
 * Wahrzeichen den Weg weiterweist.
 */
public final class Riddles {
    private Riddles() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    /** Was auf einer Rätselkarte steht (fehlt, solange sie noch niemand gelesen hat). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<RiddleHunt>> HUNT = ModDataComponents.COMPONENTS.registerComponentType(
            "riddle_hunt", builder -> builder.persistent(RiddleHunt.CODEC).networkSynchronized(RiddleHunt.STREAM_CODEC));

    public static final DeferredItem<RiddleMapItem> RIDDLE_MAP = ModItems.ITEMS.registerItem("riddle_map", RiddleMapItem::new,
            () -> new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));

    /** Ein grauer Stein mit eingemeißelter Spirale – an jedem Wahrzeichen einer Rätselkarte. */
    public static final DeferredBlock<Block> RIDDLE_STONE = ModBlocks.blockWithItem("riddle_stone", Block::new,
            p -> p.mapColor(MapColor.STONE).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops().strength(2.0f, 6.0f)
                    .sound(SoundType.STONE),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("riddle_stone", 1)), ModBlocks.BUILDING_TAB);

    static {
        ModItems.KINGDOM_TAB.add(RIDDLE_MAP);
    }
}
