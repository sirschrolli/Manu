package io.github.sirschrolli.kingdomsatwar.fishing;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Ein Angelpokal (seit 3.7.8, vom {@link FishingContest Angelwettbewerb}): ein Pokal aus Gold, Silber oder Bronze mit zwei Henkeln auf
 * einem Sockel aus dunklem Holz, aus dem Kelch springt ein Fisch. Vorn am Sockel ein Schild; der Pokal blickt beim Aufstellen zum Spieler.
 */
public class AnglerTrophyBlock extends HorizontalDirectionalBlock {
    private static final VoxelShape SHAPE = Shapes.or(Block.box(3.0, 0.0, 3.0, 13.0, 3.5, 13.0), Block.box(6.5, 3.5, 6.5, 9.5, 8.0, 9.5),
            Block.box(4.25, 8.0, 4.25, 11.75, 13.25, 11.75));

    public AnglerTrophyBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
