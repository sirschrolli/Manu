package io.github.sirschrolli.kingdomsatwar.glass;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Ein Buntglasfenster (seit 3.2.14): eine dünne Scheibe mitten im Block, gerade wie eine Glasscheibe ohne Anschlüsse. Muster,
 * Grund- und Motivfarbe stehen im Blockzustand – so färbt das Spiel die beiden getönten Schichten ohne Blockobjekt, und der
 * Gegenstand trägt sie als {@code block_state} (siehe {@link StainedWindowItem}). Nebeneinander gesetzte Fenster verschmelzen
 * an ihren Kanten zu einer Fläche.
 */
public class StainedWindowBlock extends Block implements SimpleWaterloggedBlock {
    /** Entlang welcher Achse die Scheibe läuft (X: sie schaut nach Norden und Süden). */
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    public static final EnumProperty<WindowPattern> PATTERN = EnumProperty.create("pattern", WindowPattern.class);
    public static final EnumProperty<DyeColor> GROUND = EnumProperty.create("ground", DyeColor.class);
    public static final EnumProperty<DyeColor> FIGURE = EnumProperty.create("figure", DyeColor.class);
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    private static final VoxelShape SHAPE_X = Block.box(0, 0, 7, 16, 16, 9);
    private static final VoxelShape SHAPE_Z = Block.box(7, 0, 0, 9, 16, 16);

    public StainedWindowBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(AXIS, Direction.Axis.X).setValue(PATTERN, WindowPattern.ROSE)
                .setValue(GROUND, WindowPattern.ROSE.ground()).setValue(FIGURE, WindowPattern.ROSE.figure()).setValue(WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, PATTERN, GROUND, FIGURE, WATERLOGGED);
    }

    /** Das Fenster in Muster und Farben (die Scheibe läuft entlang {@code axis}). */
    public BlockState with(WindowPattern pattern, DyeColor ground, DyeColor figure, Direction.Axis axis) {
        return this.defaultBlockState().setValue(PATTERN, pattern).setValue(GROUND, ground).setValue(FIGURE, figure).setValue(AXIS, axis);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // die Scheibe steht quer zur Blickrichtung: man schaut auf das Bild
        Direction.Axis axis = context.getHorizontalDirection().getAxis() == Direction.Axis.Z ? Direction.Axis.X : Direction.Axis.Z;
        boolean water = context.getLevel().getFluidState(context.getClickedPos()).is(Fluids.WATER);
        return this.defaultBlockState().setValue(AXIS, axis).setValue(WATERLOGGED, water);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(AXIS) == Direction.Axis.X ? SHAPE_X : SHAPE_Z;
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0f;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return !state.getValue(WATERLOGGED);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    /** Zwei Fenster derselben Flucht: die Kanten dazwischen bleiben unsichtbar, die Scheiben gehen ineinander über. */
    @Override
    protected boolean skipRendering(BlockState state, BlockState neighbor, Direction direction) {
        if (neighbor.getBlock() instanceof StainedWindowBlock && neighbor.getValue(AXIS) == state.getValue(AXIS)
                && (direction.getAxis() == state.getValue(AXIS) || direction.getAxis() == Direction.Axis.Y)) {
            return true;
        }
        return super.skipRendering(state, neighbor, direction);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return switch (rotation) {
            case CLOCKWISE_90, COUNTERCLOCKWISE_90 -> state.setValue(AXIS,
                    state.getValue(AXIS) == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X);
            default -> state;
        };
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighborPos, BlockState neighborState, RandomSource random) {
        if (state.getValue(WATERLOGGED)) {
            ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return StainedWindowItem.of(state.getValue(PATTERN), state.getValue(GROUND), state.getValue(FIGURE), 1);
    }
}
