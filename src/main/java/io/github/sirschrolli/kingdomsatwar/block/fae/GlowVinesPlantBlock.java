package io.github.sirschrolli.kingdomsatwar.block.fae;

import io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.GrowingPlantBodyBlock;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Leuchtranke (Stängel): die Glieder über der Spitze. */
public class GlowVinesPlantBlock extends GrowingPlantBodyBlock {
    private static final VoxelShape SHAPE = Block.column(14.0, 0.0, 16.0);

    public GlowVinesPlantBlock(BlockBehaviour.Properties properties) {
        super(properties, Direction.DOWN, SHAPE, false);
    }

    @Override
    protected GrowingPlantHeadBlock getHeadBlock() {
        return FaeBlocks.GLOW_VINES.get();
    }

    /** Hängt auch an Laub (aus den Kronen der Bäume) – Vanilla verlangt eine feste Unterseite, die Laub nicht hat. */
    @Override
    protected boolean canSurvive(net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.core.BlockPos pos) {
        return level.getBlockState(pos.above()).is(net.minecraft.tags.BlockTags.LEAVES) || super.canSurvive(state, level, pos);
    }
}
