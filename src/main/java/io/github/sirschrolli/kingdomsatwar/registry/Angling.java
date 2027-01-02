package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.fishing.AnglerTrophyBlock;
import io.github.sirschrolli.kingdomsatwar.fishing.FishingContest;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * Der Angelwettbewerb (seit 3.7.8, {@link FishingContest}): die drei Angelpokale – Gold für den Sieger, Silber und Bronze für den Zweiten
 * und Dritten. Es gibt sie nur als Preis.
 */
public final class Angling {
    private Angling() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    public static final DeferredBlock<AnglerTrophyBlock> GOLD_TROPHY = trophy("gold_angler_trophy", MapColor.GOLD, Rarity.RARE);
    public static final DeferredBlock<AnglerTrophyBlock> SILVER_TROPHY = trophy("silver_angler_trophy", MapColor.METAL, Rarity.UNCOMMON);
    public static final DeferredBlock<AnglerTrophyBlock> BRONZE_TROPHY = trophy("bronze_angler_trophy", MapColor.COLOR_ORANGE, Rarity.COMMON);

    /** Die drei Pokale: Gold, Silber, Bronze. */
    public static List<DeferredBlock<AnglerTrophyBlock>> trophies() {
        return List.of(GOLD_TROPHY, SILVER_TROPHY, BRONZE_TROPHY);
    }

    private static DeferredBlock<AnglerTrophyBlock> trophy(String name, MapColor color, Rarity rarity) {
        return ModBlocks.blockWithItem(name, AnglerTrophyBlock::new,
                p -> p.mapColor(color).strength(1.0f, 6.0f).sound(SoundType.METAL).noOcclusion(),
                p -> p.rarity(rarity).stacksTo(16).component(DataComponents.LORE, ModItems.lore("angler_trophy", 1)), FishingItems.TAB);
    }
}
