package io.github.sirschrolli.kingdomsatwar.block.end;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Der Setzling des Enderholzes (2.0): wurzelt im Moos des Endes, auf Endstein und gewöhnlicher Erde und wächst auch ohne Licht
 * (im Ende ist es immer dunkel) – etwa einmal in sieben Zufallsticks eine Stufe, wie andere Setzlinge im Licht.
 */
public class EndSaplingBlock extends SaplingBlock {
    public EndSaplingBlock(TreeGrower treeGrower, Properties properties) {
        super(treeGrower, properties);
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return EndPlantBlock.soil(state);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.isAreaLoaded(pos, 1) && random.nextInt(7) == 0) {
            this.advanceTree(level, pos, state, random);
        }
    }
}
