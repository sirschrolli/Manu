package io.github.sirschrolli.kingdomsatwar.tourney;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Die Turnierschranke (seit 3.0.5): ein mannshohes Tuch in Rot und Weiß unter einem Holm aus Fichte – in einer geraden Reihe
 * gesetzt, trennt sie die beiden Bahnen der {@link Lists Schranken}. Sie richtet sich nach der Schranke daneben (sonst längs der
 * Blickrichtung); Rösser springen nicht darüber (wie über einen Zaun).
 */
public class TiltBlock extends Block {
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    private static final Map<Direction.Axis, VoxelShape> SHAPES = Map.of(
            Direction.Axis.X, Block.box(0, 0, 6.5, 16, 16, 9.5), Direction.Axis.Z, Block.box(6.5, 0, 0, 9.5, 16, 16));
    private static final Map<Direction.Axis, VoxelShape> COLLISION = Map.of(
            Direction.Axis.X, Block.box(0, 0, 6.5, 16, 24, 9.5), Direction.Axis.Z, Block.box(6.5, 0, 0, 9.5, 24, 16));

    public TiltBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(AXIS, Direction.Axis.X));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS);
    }

    /** Längs einer Schranke daneben, sonst in Blickrichtung. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockState next = level.getBlockState(pos.relative(direction));
            if (next.is(this) && next.getValue(AXIS) == direction.getAxis()) {
                return this.defaultBlockState().setValue(AXIS, direction.getAxis());
            }
        }
        return this.defaultBlockState().setValue(AXIS, context.getHorizontalDirection().getAxis());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(AXIS));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return COLLISION.get(state.getValue(AXIS));
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation) {
        return switch (rotation) {
            case CLOCKWISE_90, COUNTERCLOCKWISE_90 -> state.setValue(AXIS, state.getValue(AXIS) == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X);
            default -> state;
        };
    }
}
