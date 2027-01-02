package io.github.sirschrolli.kingdomsatwar.block.garden;


import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Blütenranken (seit 2.0): hängen an einer Wand oder an der Ranke über ihnen herab, so lang man will; das unterste Stück läuft aus ({@link #END}). Man kann daran hinaufklettern.
 * {@code FACING} zeigt von der Wand weg.
 */
public class BlossomVineBlock extends HorizontalDirectionalBlock {

    /** Hängt darunter nichts mehr? */
    public static final BooleanProperty END = BooleanProperty.create("end");
    private static final VoxelShape NORTH = Block.box(0.0, 0.0, 12.0, 16.0, 16.0, 16.0);
    private static final VoxelShape SOUTH = Block.box(0.0, 0.0, 0.0, 16.0, 16.0, 4.0);
    private static final VoxelShape WEST = Block.box(12.0, 0.0, 0.0, 16.0, 16.0, 16.0);
    private static final VoxelShape EAST = Block.box(0.0, 0.0, 0.0, 4.0, 16.0, 16.0);

    public BlossomVineBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(END, true));
    }


    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, END);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            case EAST -> EAST;
            default -> NORTH;
        };
    }

    private boolean goesOn(BlockState state, BlockState other) {
        return other.is(this) && other.getValue(FACING) == state.getValue(FACING);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        BlockPos wall = pos.relative(facing.getOpposite());
        return level.getBlockState(wall).isFaceSturdy(level, wall, facing) || this.goesOn(state, level.getBlockState(pos.above()));
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        LevelReader level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        // an eine Ranke darüber schließt man einfach an
        BlockState above = level.getBlockState(pos.above());
        if (above.is(this)) {
            return this.ended(above.setValue(END, true), level, pos);
        }
        for (Direction look : context.getNearestLookingDirections()) {
            if (look.getAxis().isHorizontal()) {
                BlockState state = this.defaultBlockState().setValue(FACING, look.getOpposite());
                if (state.canSurvive(level, pos)) {
                    return this.ended(state, level, pos);
                }
            }
        }
        return null;
    }

    private BlockState ended(BlockState state, LevelReader level, BlockPos pos) {
        return state.setValue(END, !this.goesOn(state, level.getBlockState(pos.below())));
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighbor,
            RandomSource random) {
        if (!state.canSurvive(level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return direction == Direction.DOWN ? this.ended(state, level, pos) : super.updateShape(state, level, ticks, pos, direction, neighborPos, neighbor, random);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return true;
    }
}
