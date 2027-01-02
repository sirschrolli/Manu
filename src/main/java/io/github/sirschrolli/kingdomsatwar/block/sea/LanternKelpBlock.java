package io.github.sirschrolli.kingdomsatwar.block.sea;

import io.github.sirschrolli.kingdomsatwar.registry.DeepBlocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.KelpBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Laternentang (Spitze, seit 2.0): eine Ranke, die ohne Sonne wächst, weil sie ihr eigenes Licht mitbringt. Wächst wie Seetang; an jedem vierten Glied geht eine
 * Laterne auf.
 */
public class LanternKelpBlock extends KelpBlock {
    /** An jedem wievielten Glied eine Laterne hängt. */
    public static final int EVERY = 4;

    public LanternKelpBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected Block getBodyBlock() {
        return DeepBlocks.LANTERN_KELP_PLANT.get();
    }

    @Override
    protected BlockState updateBodyAfterConvertedFromHead(BlockState headState, BlockState bodyState) {
        return bodyState.setValue(LanternKelpPlantBlock.LAMP, headState.getValue(AGE) % EVERY == 2);
    }
}
