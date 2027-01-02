package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.block.mirror.MirrorBlock;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Die Spiegelwelt (seit 3.2.2): der alte Spiegel (sehr selten in der Welt – hinter ihm das Spiegelreich), der Rückspiegel, das
 * Spiegelglas der Säle, die Spiegelscherbe und das Spawn-Ei des Spiegelbilds. Das Reich selbst: {@link
 * io.github.sirschrolli.kingdomsatwar.mirror.MirrorWorlds}.
 */
public final class Mirrors {
    private Mirrors() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    /** Der alte Spiegel: Rechtsklick führt in sein Spiegelreich. Heil unzerstörbar, mit Sprung gibt er Scherben. */
    public static final DeferredBlock<MirrorBlock> ANCIENT_MIRROR = ModBlocks.blockWithItem("ancient_mirror", p -> new MirrorBlock(false, p),
            p -> mirror(p).lightLevel(state -> state.getValue(MirrorBlock.CRACKED) ? 0 : 7),
            ip -> ip.rarity(Rarity.EPIC).component(DataComponents.LORE, ModItems.lore("ancient_mirror", 2)), ForgeBlocks.TAB);

    /** Der Rückspiegel im Spiegelreich: zeigt die Heimat; Rechtsklick führt zurück. */
    public static final DeferredBlock<MirrorBlock> RETURN_MIRROR = ModBlocks.blockWithItem("return_mirror", p -> new MirrorBlock(true, p),
            p -> mirror(p).lightLevel(state -> 9),
            ip -> ip.rarity(Rarity.RARE).component(DataComponents.LORE, ModItems.lore("return_mirror", 1)), ForgeBlocks.TAB);

    /** Spiegelglas: silbern glänzende Tafeln, aus denen die Säle des Spiegelreichs gebaut sind – leuchtet ganz leise. */
    public static final DeferredBlock<Block> MIRROR_GLASS = ModBlocks.blockWithItem("mirror_glass", Block::new,
            p -> p.mapColor(MapColor.QUARTZ).instrument(NoteBlockInstrument.HAT).strength(1.0f, 6.0f).sound(SoundType.GLASS)
                    .lightLevel(state -> 3).isValidSpawn((state, level, pos, type) -> false),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("mirror_glass", 1)), ModBlocks.BUILDING_TAB);

    /** Eine Spiegelscherbe: aus einem zersprungenen Spiegel oder aus dem Schatz des Spiegelreichs; vier ergeben Spiegelglas. */
    public static final DeferredItem<Item> MIRROR_SHARD = resource(ModItems.ITEMS.registerSimpleItem("mirror_shard",
            p -> p.rarity(Rarity.UNCOMMON).component(DataComponents.LORE, ModItems.lore("mirror_shard", 1))));

    /** Das Spawn-Ei des Spiegelbilds (es spiegelt den Spieler, der ihm am nächsten steht). */
    public static final DeferredItem<SpawnEggItem> MIRROR_IMAGE_SPAWN_EGG = legend(ModItems.ITEMS.registerItem("mirror_image_spawn_egg",
            SpawnEggItem::new, p -> p.spawnEgg(ModEntities.MIRROR_IMAGE.get())));

    private static BlockBehaviour.Properties mirror(BlockBehaviour.Properties p) {
        return p.mapColor(MapColor.GOLD).instrument(NoteBlockInstrument.CHIME).strength(2.0f, 3600000.0f).sound(SoundType.GLASS).noOcclusion()
                .pushReaction(PushReaction.IMMOVEABLE).isValidSpawn((state, level, pos, type) -> false);
    }

    private static <T extends Item> DeferredItem<T> legend(DeferredItem<T> item) {
        ForgeBlocks.TAB.add(item);
        return item;
    }

    private static <T extends Item> DeferredItem<T> resource(DeferredItem<T> item) {
        ModItems.RESOURCE_TAB.add(item);
        return item;
    }
}
