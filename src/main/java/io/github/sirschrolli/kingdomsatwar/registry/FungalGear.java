package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.fungal.GlowcapBlock;
import io.github.sirschrolli.kingdomsatwar.fungal.PuffballBlock;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * Die Pilzhöhlen (seit 3.3.5): der Leuchtpilz, der dort statt Fackeln brennt, und der Riesenbovist, der jedem, der ihn anstößt, eine
 * Wolke Sporen ins Gesicht pufft. Beide auch zum Selberbauen.
 */
public final class FungalGear {
    private FungalGear() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    /** Leuchtpilz: ein kleiner Pilz mit türkis leuchtendem Hut (Licht 12), wächst auf jedem festen Boden. */
    public static final DeferredBlock<GlowcapBlock> GLOWCAP = ModBlocks.blockWithItem("glowcap", GlowcapBlock::new,
            p -> p.mapColor(MapColor.COLOR_CYAN).noCollision().instabreak().sound(SoundType.FUNGUS).lightLevel(state -> 12)
                    .pushReaction(PushReaction.POPPED),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("glowcap", 2)), ModBlocks.BUILDING_TAB);

    /** Riesenbovist: pufft Sporen, wenn man ihn anstößt, und wächst wieder nach. */
    public static final DeferredBlock<PuffballBlock> PUFFBALL = ModBlocks.blockWithItem("puffball", PuffballBlock::new,
            p -> p.mapColor(MapColor.TERRACOTTA_WHITE).strength(0.4f).sound(SoundType.WART_BLOCK).noOcclusion()
                    .pushReaction(PushReaction.POPPED).isValidSpawn((state, level, pos, type) -> false),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("puffball", 2)), ModBlocks.BUILDING_TAB);
}
