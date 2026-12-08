package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.clockwork.SpringPlateBlock;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * Das Uhrwerk (seit 3.3.6): die Sprungfeder, die jeden, der auf sie tritt, hoch in die Luft schleudert – auch zum Selberbauen. (Die
 * Wände und Böden baut das Uhrwerk aus Kupfer, der Uhrturmbronze, den Uhrwerk- und Zifferblattblöcken aus {@link ClockTower}.)
 */
public final class ClockworkGear {
    private ClockworkGear() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    /** Sprungfeder: schleudert hoch in die Luft und fängt Fallende ab. */
    public static final DeferredBlock<SpringPlateBlock> SPRING_PLATE = ModBlocks.blockWithItem("spring_plate", SpringPlateBlock::new,
            p -> p.mapColor(MapColor.GOLD).strength(1.5f, 6.0f).sound(SoundType.COPPER).noOcclusion().pushReaction(PushReaction.POPPED)
                    .isValidSpawn((state, level, pos, type) -> false),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("spring_plate", 2)), ModBlocks.BUILDING_TAB);
}
