package io.github.sirschrolli.kingdomsatwar.economy.town;

import io.github.sirschrolli.kingdomsatwar.registry.BuildingSet;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Ein anderer Anstrich für einen fertigen Entwurf (seit 1.0 Beta 17): Welcher Block durch welchen ersetzt wird – Ausrichtung und Form bleiben.
 * So wird aus dem roten Dach ein schwarzes, aus weißem Fachwerk ockerfarbener Putz, und mit {@link PlanBuilder#mirrored()} steht das Haus
 * auch noch spiegelverkehrt da: In einer Siedlung sieht dann kaum ein Haus aus wie das nächste.
 */
final class Paint {
    private final Map<Block, Block> swaps = new HashMap<>();

    /** Ein Entwurf in einem anderen Anstrich, wahlweise gespiegelt. */
    static Consumer<PlanBuilder> variant(Consumer<PlanBuilder> design, boolean mirrored, Paint paint) {
        return b -> {
            design.accept(b);
            b.paint(paint);
            if (mirrored) {
                b.mirrored();
            }
        };
    }

    Paint swap(Block from, Block to) {
        this.swaps.put(from, to);
        return this;
    }

    /** Ein ganzer Baustoff-Satz (Block, Treppe, Stufe, Mauer). */
    Paint set(BuildingSet from, BuildingSet to) {
        this.swap(from.base().get(), to.base().get()).swap(from.stairs().get(), to.stairs().get()).swap(from.slab().get(), to.slab().get());
        if (from.wall() != null && to.wall() != null) {
            this.swap(from.wall().get(), to.wall().get());
        }
        return this;
    }

    /** Viele Blöcke durch denselben ersetzen. */
    Paint all(Block to, Block... from) {
        for (Block block : from) {
            this.swap(block, to);
        }
        return this;
    }

    /** Alle Gefache des hellen Fachwerks durch glatten Putz ersetzen (die Balken davor bleiben). */
    Paint plaster(BuildingSet plaster) {
        return this.frames(plaster.base().get());
    }

    /** Alle Gefache des hellen Fachwerks durch einen anderen Stoff ersetzen (Putz, Bretter, Ziegel). */
    Paint frames(Block to) {
        return this.all(to, ModBlocks.TIMBER_FRAME.get(), ModBlocks.TIMBER_FRAME_DIAGONAL.get(), ModBlocks.TIMBER_FRAME_CROSS.get());
    }

    /** Alles aus Fichte in einer anderen Holzart. */
    Paint spruceTo(Block planks, Block stairs, Block slab, Block log, Block fence, Block gate, Block door, Block trapdoor) {
        return this.swap(Blocks.SPRUCE_PLANKS, planks).swap(Blocks.SPRUCE_STAIRS, stairs).swap(Blocks.SPRUCE_SLAB, slab)
                .swap(Blocks.STRIPPED_SPRUCE_LOG, log).swap(Blocks.SPRUCE_FENCE, fence).swap(Blocks.SPRUCE_FENCE_GATE, gate)
                .swap(Blocks.SPRUCE_DOOR, door).swap(Blocks.SPRUCE_TRAPDOOR, trapdoor);
    }

    /** Helles Fachwerk → aschgraues Fachwerk zwischen fast schwarzen Balken. */
    Paint darkFrames() {
        return this.swap(ModBlocks.TIMBER_FRAME.get(), ModBlocks.DARK_TIMBER_FRAME.get())
                .swap(ModBlocks.TIMBER_FRAME_DIAGONAL.get(), ModBlocks.DARK_TIMBER_FRAME_DIAGONAL.get())
                .swap(ModBlocks.TIMBER_FRAME_CROSS.get(), ModBlocks.DARK_TIMBER_FRAME_CROSS.get())
                .swap(ModBlocks.TIMBER_BEAM.get(), Blocks.STRIPPED_DARK_OAK_LOG);
    }

    /** Fichte an Ortgang, Knaggen, Pfosten und Zäunen → dunkle Eiche (die Dielen im Haus bleiben Fichte). */
    Paint spruceToDark() {
        return this.swap(Blocks.SPRUCE_STAIRS, Blocks.DARK_OAK_STAIRS).swap(Blocks.STRIPPED_SPRUCE_LOG, Blocks.STRIPPED_DARK_OAK_LOG)
                .swap(Blocks.SPRUCE_FENCE, Blocks.DARK_OAK_FENCE).swap(Blocks.SPRUCE_FENCE_GATE, Blocks.DARK_OAK_FENCE_GATE)
                .swap(Blocks.SPRUCE_SLAB, Blocks.DARK_OAK_SLAB).swap(Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_PLANKS)
                .swap(Blocks.SPRUCE_DOOR, Blocks.DARK_OAK_DOOR).swap(Blocks.SPRUCE_TRAPDOOR, Blocks.DARK_OAK_TRAPDOOR);
    }

    /** Dunkle Eiche an Ortgang und Knaggen → Fichte. */
    Paint darkToSpruce() {
        return this.swap(Blocks.DARK_OAK_STAIRS, Blocks.SPRUCE_STAIRS).swap(Blocks.DARK_OAK_PLANKS, Blocks.SPRUCE_PLANKS)
                .swap(Blocks.DARK_OAK_SLAB, Blocks.SPRUCE_SLAB);
    }

    /** Ziegel an Schornstein und Kamin → Feldstein. */
    Paint bricksToStone() {
        return this.swap(Blocks.BRICKS, ModBlocks.ROUGH_FIELDSTONE.base().get()).swap(Blocks.GRANITE, Blocks.COBBLESTONE)
                .swap(Blocks.BRICK_STAIRS, ModBlocks.ROUGH_FIELDSTONE.stairs().get());
    }

    /** Heller Kalkstein → Ziegel. */
    Paint limeToBrick() {
        return this.swap(ModBlocks.LIMESTONE_BRICKS.base().get(), Blocks.BRICKS).swap(Blocks.CALCITE, Blocks.BRICKS)
                .swap(ModBlocks.HEWN_SANDSTONE.base().get(), Blocks.GRANITE).swap(ModBlocks.LIMESTONE_BRICKS.stairs().get(), Blocks.BRICK_STAIRS)
                .swap(ModBlocks.LIMESTONE_BRICKS.slab().get(), Blocks.BRICK_SLAB);
    }

    /** Verwittertes Mauerwerk → heller Kalkstein. */
    Paint weatheredToLime() {
        return this.set(ModBlocks.WEATHERED_STONE_BRICKS, ModBlocks.LIMESTONE_BRICKS)
                .swap(Blocks.STONE_BRICKS, ModBlocks.LIMESTONE_BRICKS.base().get()).swap(Blocks.CRACKED_STONE_BRICKS, Blocks.CALCITE)
                .swap(Blocks.ANDESITE, ModBlocks.HEWN_SANDSTONE.base().get());
    }

    Paint shutters() {
        return this.swap(ModBlocks.GREEN_SHUTTERS.get(), ModBlocks.RED_SHUTTERS.get()).swap(ModBlocks.RED_SHUTTERS.get(), ModBlocks.GREEN_SHUTTERS.get());
    }

    BlockState apply(BlockState state) {
        Block to = this.swaps.get(state.getBlock());
        return to == null ? state : to.withPropertiesOf(state);
    }
}
