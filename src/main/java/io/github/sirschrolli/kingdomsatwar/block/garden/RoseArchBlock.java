package io.github.sirschrolli.kingdomsatwar.block.garden;

import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Der Rosenbogen (seit 3.2.1): drei Blöcke hoch und einen breit – zwei Pfosten aus dunklem Holz, an denen Rosen hinaufranken,
 * oben der Bogen voller Laub und Blüten. Man geht zwischen den Pfosten hindurch; nebeneinander gesetzt werden mehrere Bögen zum
 * Laubengang. Fällt ein Teil, fällt der ganze Bogen (nur der unterste gibt den Bogen zurück).
 */
public class RoseArchBlock extends HorizontalDirectionalBlock {
    /** Welcher der drei Blöcke. */
    public enum Part implements StringRepresentable {
        LOWER, MIDDLE, UPPER;

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        /** Wie hoch der Teil über dem Fuß des Bogens steht. */
        public int height() {
            return this.ordinal();
        }
    }

    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);

    /**
     * Mit Blick nach Norden: der Bogen spannt sich in x, man geht in z hindurch. Man stößt sich nur am Holz der Pfosten (die Ranken
     * geben nach) – zwischen ihnen bleiben dreizehn Pixel, gut genug für Spieler und Bürger.
     */
    private static final VoxelShape POSTS = Shapes.or(Block.box(0, 0, 6.5, 1.5, 16, 9.5), Block.box(14.5, 0, 6.5, 16, 16, 9.5));
    private static final VoxelShape TOP = Shapes.or(Block.box(0, 0, 6.5, 1.5, 5, 9.5), Block.box(14.5, 0, 6.5, 16, 5, 9.5),
            Block.box(0, 4, 5, 16, 12, 11));
    private static final Map<Direction, VoxelShape> POST_SHAPES = Shapes.rotateHorizontal(POSTS);
    private static final Map<Direction, VoxelShape> TOP_SHAPES = Shapes.rotateHorizontal(TOP);

    public RoseArchBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, Part.LOWER));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (state.getValue(PART) == Part.UPPER ? TOP_SHAPES : POST_SHAPES).get(state.getValue(FACING));
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        Level level = context.getLevel();
        if (pos.getY() + 2 > level.getMaxY() || !level.getBlockState(pos.above()).canBeReplaced(context)
                || !level.getBlockState(pos.above(2)).canBeReplaced(context)) {
            return null;
        }
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        level.setBlock(pos.above(), state.setValue(PART, Part.MIDDLE), Block.UPDATE_ALL);
        level.setBlock(pos.above(2), state.setValue(PART, Part.UPPER), Block.UPDATE_ALL);
    }

    /** Im Kreativmodus fällt beim Abbau eines oberen Teils nichts heraus. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && player.preventsBlockDrops() && state.getValue(PART) != Part.LOWER) {
            BlockPos foot = pos.below(state.getValue(PART).height());
            BlockState lower = level.getBlockState(foot);
            if (lower.is(this) && lower.getValue(PART) == Part.LOWER) {
                level.setBlock(foot, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                level.levelEvent(player, LevelEvent.PARTICLES_AND_SOUND_DESTROY_BLOCK, foot, Block.getId(lower));
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        Part part = state.getValue(PART);
        if (direction == Direction.UP && part != Part.UPPER) {
            return neighbor.is(this) && neighbor.getValue(PART).height() == part.height() + 1 ? state : Blocks.AIR.defaultBlockState();
        }
        if (direction == Direction.DOWN && part != Part.LOWER) {
            return neighbor.is(this) && neighbor.getValue(PART).height() == part.height() - 1 ? state : Blocks.AIR.defaultBlockState();
        }
        if (direction == Direction.DOWN && !this.canSurvive(state, level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighbor, random);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Part part = state.getValue(PART);
        if (part != Part.LOWER) {
            BlockState below = level.getBlockState(pos.below());
            return below.is(this) && below.getValue(PART).height() == part.height() - 1;
        }
        return GardenDecorBlock.standsOn(level, pos);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return type == PathComputationType.LAND && state.getValue(PART) != Part.UPPER;
    }
}
