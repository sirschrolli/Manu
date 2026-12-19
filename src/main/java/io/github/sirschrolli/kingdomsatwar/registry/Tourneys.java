package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.tourney.TiltBlock;
import io.github.sirschrolli.kingdomsatwar.tourney.TourneyBoardBlock;
import io.github.sirschrolli.kingdomsatwar.tourney.TourneyBoardBlockEntity;
import io.github.sirschrolli.kingdomsatwar.tourney.TourneyKnightEntity;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Ritterturniere (seit 3.0.5): die {@link TiltBlock Turnierschranke}, die {@link TourneyBoardBlock Turniertafel} mit ihrem
 * Blockobjekt, das das Turnier führt, und der {@link TourneyKnightEntity Turnierritter}.
 */
public final class Tourneys {
    private Tourneys() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    public static final DeferredBlock<TiltBlock> TILT = ModBlocks.blockWithItem("tilt", TiltBlock::new,
            p -> p.mapColor(MapColor.COLOR_RED).instrument(NoteBlockInstrument.BASS).strength(1.5f, 3.0f).sound(SoundType.WOOD)
                    .noOcclusion().ignitedByLava(),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("tilt", 2)), ModBlocks.KINGDOM_TAB);

    public static final DeferredBlock<TourneyBoardBlock> TOURNEY_BOARD = ModBlocks.blockWithItem("tourney_board", TourneyBoardBlock::new,
            p -> p.mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASS).strength(2.0f, 3.0f).sound(SoundType.WOOD)
                    .noOcclusion().ignitedByLava(),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("tourney_board", 2)), ModBlocks.KINGDOM_TAB);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TourneyBoardBlockEntity>> TOURNEY_BOARD_ENTITY =
            ModBlockEntities.BLOCK_ENTITIES.register("tourney_board",
                    () -> new BlockEntityType<>(TourneyBoardBlockEntity::new, TOURNEY_BOARD.get()));

    public static final DeferredHolder<EntityType<?>, EntityType<TourneyKnightEntity>> TOURNEY_KNIGHT = ModEntities.ENTITIES.registerEntityType(
            "tourney_knight", TourneyKnightEntity::new, MobCategory.MISC,
            builder -> builder.sized(0.6f, 1.95f).eyeHeight(1.62f).ridingOffset(-0.7f).noLootTable().clientTrackingRange(10));
}
