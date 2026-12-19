package io.github.sirschrolli.kingdomsatwar.block.end;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Eine Pflanze des Endes (2.0): Enderfarn und Enderglocke – sie wurzeln im Moos, auf Endstein und gewöhnlicher Erde. */
public class EndPlantBlock extends VegetationBlock {
    private static final VoxelShape SHAPE = net.minecraft.world.level.block.Block.column(12.0, 0.0, 13.0);

    public EndPlantBlock(Properties properties) {
        super(properties);
    }

    /** Worauf Pflanzen und Setzlinge des Endes wachsen. */
    public static boolean soil(BlockState state) {
        return state.getBlock() instanceof EndMossBlock || state.is(Blocks.END_STONE) || state.is(BlockTags.DIRT)
                || state.is(Blocks.FARMLAND);
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return soil(state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE.move(state.getOffset(pos));
    }
}
