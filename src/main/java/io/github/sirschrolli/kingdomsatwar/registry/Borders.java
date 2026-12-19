package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.block.BorderStoneBlock;
import io.github.sirschrolli.kingdomsatwar.block.entity.BorderStoneBlockEntity;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Land und Grenzen (seit 3.0.1): der {@link BorderStoneBlock Grenzstein} – die Reiche setzen ihn an ihre Grenzen, ein Spieler steckt
 * mit ihm das Land seiner Siedlung ab.
 */
public final class Borders {
    private Borders() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    public static final DeferredBlock<BorderStoneBlock> BORDER_STONE = ModBlocks.blockWithItem("border_stone", BorderStoneBlock::new,
            p -> p.mapColor(MapColor.STONE).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops().strength(2.5f, 9.0f)
                    .sound(SoundType.STONE).noOcclusion().pushReaction(PushReaction.IMMOVEABLE),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("border_stone", 2)), ModBlocks.KINGDOM_TAB);

    public static final DeferredHolder<net.minecraft.world.level.block.entity.BlockEntityType<?>, BlockEntityType<BorderStoneBlockEntity>>
            BORDER_STONE_ENTITY = ModBlockEntities.BLOCK_ENTITIES.register("border_stone",
                    () -> new BlockEntityType<>(BorderStoneBlockEntity::new, BORDER_STONE.get()));
}
