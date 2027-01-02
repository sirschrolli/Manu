package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.nest.CocoonBlock;
import io.github.sirschrolli.kingdomsatwar.nest.SpiderEggsBlock;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * Das Spinnennest (seit 3.3.4): die Seide der Spinnen – der Seidenblock, aus dem die Seidengrotten gewoben sind –, die Spinneneier,
 * aus denen Spinnlinge schlüpfen, wenn man ihnen zu nahe kommt, und die Kokons, in denen die Spinnen ihre Beute aufbewahren. Alle auch
 * zum Selberbauen.
 */
public final class NestGear {
    private NestGear() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    /** Seidenblock: dicht gewobene Spinnenseide, weich wie Wolle (aus neun Fäden). */
    public static final DeferredBlock<Block> SILK_BLOCK = ModBlocks.blockWithItem("silk_block", Block::new,
            p -> p.mapColor(MapColor.WOOL).instrument(NoteBlockInstrument.GUITAR).strength(0.8f).sound(SoundType.WOOL).ignitedByLava(),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("silk_block", 1)), ModBlocks.BUILDING_TAB);

    /** Spinneneier: schlüpfen, wenn ein Spieler zu nahe kommt. */
    public static final DeferredBlock<SpiderEggsBlock> SPIDER_EGGS = ModBlocks.blockWithItem("spider_eggs", SpiderEggsBlock::new,
            p -> p.mapColor(MapColor.TERRACOTTA_WHITE).strength(0.3f).sound(SoundType.FROGSPAWN).noOcclusion().pushReaction(PushReaction.POPPED)
                    .isValidSpawn((state, level, pos, type) -> false),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("spider_eggs", 2)), ModBlocks.BUILDING_TAB);

    /** Kokon: hängend oder liegend, mit dem, was vom Opfer blieb. */
    public static final DeferredBlock<CocoonBlock> SILK_COCOON = ModBlocks.blockWithItem("silk_cocoon", CocoonBlock::new,
            p -> p.mapColor(MapColor.WOOL).strength(0.5f).sound(SoundType.WOOL).noOcclusion().ignitedByLava().pushReaction(PushReaction.POPPED)
                    .isValidSpawn((state, level, pos, type) -> false),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("silk_cocoon", 2)), ModBlocks.BUILDING_TAB);
}
