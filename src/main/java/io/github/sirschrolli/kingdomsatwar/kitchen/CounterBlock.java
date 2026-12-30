package io.github.sirschrolli.kingdomsatwar.kitchen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.phys.shapes.Shapes;
import org.jspecify.annotations.Nullable;

/**
 * Der Küchenschrank mit Arbeitsplatte (2.0): Nebeneinander gestellt wird daraus eine durchgehende Zeile, und sie läuft – wie Treppen – von selbst um die Ecke, innen wie
 * außen. Auf die Platte passen Schneidebrett und Geschirr, dahinter sind siebenundzwanzig Plätze für Vorräte.
 */
public class CounterBlock extends CupboardBlock {
    /** Gerade, Innenecke oder Außenecke; links und rechts wie bei Treppen, deren hohe Seite an der Wand steht. */
    public static final EnumProperty<StairsShape> SHAPE = BlockStateProperties.STAIRS_SHAPE;

    public CounterBlock(Properties properties) {
        super(Shapes.block(), SoundEvents.BARREL_OPEN, properties);
        this.registerDefaultState(this.defaultBlockState().setValue(SHAPE, StairsShape.STRAIGHT));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SHAPE);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return state == null ? null : state.setValue(SHAPE, shape(state, context.getLevel(), context.getClickedPos()));
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        return direction.getAxis().isHorizontal() ? state.setValue(SHAPE, shape(state, level, pos))
                : super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbourState, random);
    }

    /** Dieselbe Regel wie bei Treppen: Steht vorn oder hinten einer quer, wird daraus eine Ecke. */
    static StairsShape shape(BlockState state, BlockGetter level, BlockPos pos) {
        Direction back = state.getValue(FACING).getOpposite();
        BlockState behind = level.getBlockState(pos.relative(back));
        if (behind.getBlock() instanceof CounterBlock) {
            Direction other = behind.getValue(FACING).getOpposite();
            if (other.getAxis() != back.getAxis() && free(state, level, pos, other.getOpposite())) {
                return other == back.getCounterClockWise() ? StairsShape.OUTER_LEFT : StairsShape.OUTER_RIGHT;
            }
        }
        BlockState before = level.getBlockState(pos.relative(back.getOpposite()));
        if (before.getBlock() instanceof CounterBlock) {
            Direction other = before.getValue(FACING).getOpposite();
            if (other.getAxis() != back.getAxis() && free(state, level, pos, other)) {
                return other == back.getCounterClockWise() ? StairsShape.INNER_LEFT : StairsShape.INNER_RIGHT;
            }
        }
        return StairsShape.STRAIGHT;
    }

    private static boolean free(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        BlockState next = level.getBlockState(pos.relative(side));
        return !(next.getBlock() instanceof CounterBlock) || next.getValue(FACING) != state.getValue(FACING);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        StairsShape other = switch (state.getValue(SHAPE)) {
            case INNER_LEFT -> StairsShape.INNER_RIGHT;
            case INNER_RIGHT -> StairsShape.INNER_LEFT;
            case OUTER_LEFT -> StairsShape.OUTER_RIGHT;
            case OUTER_RIGHT -> StairsShape.OUTER_LEFT;
            case STRAIGHT -> StairsShape.STRAIGHT;
        };
        return super.mirror(state, mirror).setValue(SHAPE, mirror == Mirror.NONE ? state.getValue(SHAPE) : other);
    }
}
