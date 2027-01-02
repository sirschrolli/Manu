package io.github.sirschrolli.kingdomsatwar.dungeon.spoils;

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
import org.jspecify.annotations.Nullable;

/**
 * Ein Schatz aus den Dungeons (seit 3.2.5) zum Aufstellen: der Goldkelch, die Juwelenkrone, die Edelsteinschatulle. Wer sie nicht
 * behalten will, verkauft sie teuer an den Händler am Markt.
 */
public class TreasureBlock extends HorizontalDirectionalBlock {
    /** Welcher Schatz – und sein Umriss. */
    public enum Kind {
        CHALICE(Shapes.or(Block.column(6.0, 0.0, 1.0), Block.column(2.0, 1.0, 5.0), Block.column(6.0, 5.0, 10.0))),
        CROWN(Block.column(10.0, 0.0, 7.0)),
        CASKET(Block.box(3.0, 0.0, 4.0, 13.0, 7.0, 12.0));

        final VoxelShape shape;

        Kind(VoxelShape shape) {
            this.shape = shape;
        }
    }

    private final Kind kind;

    public TreasureBlock(Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.SOUTH));
    }

    public Kind kind() {
        return this.kind;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (this.kind == Kind.CASKET && state.getValue(FACING).getAxis() == Direction.Axis.X) {
            return Block.box(4.0, 0.0, 3.0, 12.0, 7.0, 13.0);
        }
        return this.kind.shape;
    }
}
