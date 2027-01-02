package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.smithing.ForgeQuality;
import io.github.sirschrolli.kingdomsatwar.smithing.SmithingAnvilBlock;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Das Schmieden (seit 2.2): Am {@link SmithingAnvilBlock Schmiedeamboss} schmiedet man Waffen, Werkzeuge und Rüstungen im Takt
 * – je genauer die fünf Schläge, desto besser die {@link ForgeQuality Güte}.
 */
public final class Smithing {
    private Smithing() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    public static final DeferredBlock<SmithingAnvilBlock> SMITHING_ANVIL = ModBlocks.blockWithItem("smithing_anvil", SmithingAnvilBlock::new,
            p -> p.mapColor(MapColor.METAL).strength(5.0f, 1200.0f).requiresCorrectToolForDrops().sound(SoundType.ANVIL).noOcclusion(),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("smithing_anvil", 3)), ModItems.EQUIPMENT_TAB);

    /** Die Schmiedegüte eines Stücks (1 solide … 4 legendär). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> FORGE_QUALITY =
            ModDataComponents.COMPONENTS.registerComponentType("forge_quality", builder -> builder
                    .persistent(com.mojang.serialization.Codec.intRange(0, ForgeQuality.values().length - 1))
                    .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT));
}
