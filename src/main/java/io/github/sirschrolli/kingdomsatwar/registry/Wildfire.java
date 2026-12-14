package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.wildfire.BurntSoilBlock;
import io.github.sirschrolli.kingdomsatwar.wildfire.WildfireBlock;
import java.util.function.UnaryOperator;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * Der Waldbrand (seit 3.7.4): das Waldfeuer, das ein Blitz im trockenen Sommer entzündet (es frisst nur gewachsene Bäume, Laub und
 * Unterholz – nie Gebautes), und der Brandboden, den es zurücklässt (aus ihm wächst neues Leben). Das Weidenröschen, das als Erstes darauf
 * blüht, steht bei den Zierblumen ({@link ModBlocks#FIREWEED}).
 */
public final class Wildfire {
    private Wildfire() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    /** Das Waldfeuer: brennt wie Feuer (gleich hell, gleich heiß), greift aber nur auf Bäume, Laub und Unterholz über. */
    public static final DeferredBlock<WildfireBlock> WILDFIRE = ModBlocks.BLOCKS.registerBlock("wildfire", WildfireBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.FIRE).replaceable().noCollision().instabreak().lightLevel(state -> 15)
                    .sound(SoundType.WOOL).pushReaction(PushReaction.POPPED).noLootTable());

    /** Brandboden: verkohlte Erde unter Asche – nach einer Weile blüht das Weidenröschen darauf, dann wächst wieder Gras. */
    public static final DeferredBlock<BurntSoilBlock> BURNT_SOIL = ModBlocks.blockWithItem("burnt_soil", BurntSoilBlock::new,
            p -> p.mapColor(MapColor.TERRACOTTA_BLACK).strength(0.6f).sound(SoundType.ROOTED_DIRT).randomTicks(),
            UnaryOperator.identity(), ModBlocks.NATURE_TAB);
}
