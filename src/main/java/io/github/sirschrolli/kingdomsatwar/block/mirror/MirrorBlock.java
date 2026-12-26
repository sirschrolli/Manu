package io.github.sirschrolli.kingdomsatwar.block.mirror;

import io.github.sirschrolli.kingdomsatwar.mirror.MirrorWorlds;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Ein Spiegel, zwei Blöcke hoch (seit 3.2.2), in einem goldenen Rahmen auf kleinen Füßen.
 *
 * <ul>
 *   <li><b>Der alte Spiegel</b> steht sehr selten irgendwo in der Welt. Wer hineinblickt (Rechtsklick), tritt durch ihn in sein
 *   Spiegelreich ({@link MirrorWorlds}). Solange er heil ist, lässt er sich nicht abbauen. Hat jemand den Schatz dahinter gehoben
 *   und kommt zurück, zerspringt er – dann ist er nur noch ein Spiegel mit Sprung, den man abbauen kann (er gibt Scherben).</li>
 *   <li><b>Der Rückspiegel</b> steht im Spiegelreich und zeigt die Heimat: Wer hineinblickt, kehrt zurück, woher er kam.</li>
 * </ul>
 */
public class MirrorBlock extends HorizontalDirectionalBlock {
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    public static final BooleanProperty CRACKED = BooleanProperty.create("cracked");

    /** Die untere Hälfte mit dem Fuß, die obere bis zum Aufsatz – die Vorderseite nach Norden (für die anderen gedreht). */
    private static final Map<Direction, VoxelShape> LOWER = Shapes.rotateHorizontal(
            Shapes.or(Block.box(1, 0, 5, 15, 2, 11), Block.box(2, 2, 6.5, 14, 16, 9.5)));
    private static final Map<Direction, VoxelShape> UPPER = Shapes.rotateHorizontal(Block.box(2, 0, 6.5, 14, 15, 9.5));

    private final boolean homeward;

    /**
     * @param homeward der Rückspiegel des Spiegelreichs (zeigt die Heimat, zerspringt nie)
     */
    public MirrorBlock(boolean homeward, Properties properties) {
        super(properties);
        this.homeward = homeward;
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, DoubleBlockHalf.LOWER)
                .setValue(CRACKED, false));
    }

    public boolean homeward() {
        return this.homeward;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALF, CRACKED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (state.getValue(HALF) == DoubleBlockHalf.LOWER ? LOWER : UPPER).get(state.getValue(FACING));
    }

    /** Die untere Hälfte des Spiegels, zu dem dieser Block gehört. */
    public static BlockPos lower(BlockState state, BlockPos pos) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
    }

    /** Nur ein Spiegel mit Sprung lässt sich abbauen (der heile ist mit seinem Reich verbunden). */
    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter getter, BlockPos pos) {
        if (!state.getValue(CRACKED) && !player.isCreative()) {
            return 0.0f;
        }
        return super.getDestroyProgress(state, player, getter, pos);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.PASS;
        }
        BlockPos lower = lower(state, pos);
        if (this.homeward) {
            MirrorWorlds.leave(serverPlayer);
        } else if (state.getValue(CRACKED)) {
            serverPlayer.sendOverlayMessage(Component.translatable("message.kingdomsatwar.mirror.cracked").withStyle(ChatFormatting.GRAY));
        } else {
            MirrorWorlds.enter(serverPlayer, serverLevel, lower);
        }
        return InteractionResult.SUCCESS;
    }

    /** Ein heiler Spiegel glitzert: ab und zu ein Lichtfunke vor dem Glas. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(CRACKED) || random.nextInt(this.homeward ? 3 : 5) != 0) {
            return;
        }
        Direction facing = state.getValue(FACING);
        double x = pos.getX() + 0.5 + facing.getStepX() * 0.18 + (random.nextDouble() - 0.5) * (facing.getAxis() == Direction.Axis.X ? 0.0 : 0.6);
        double z = pos.getZ() + 0.5 + facing.getStepZ() * 0.18 + (random.nextDouble() - 0.5) * (facing.getAxis() == Direction.Axis.Z ? 0.0 : 0.6);
        double y = pos.getY() + 0.15 + random.nextDouble() * 0.8;
        level.addParticle(this.homeward ? ParticleTypes.WAX_ON : ParticleTypes.END_ROD, x, y, z, 0.0, 0.004, 0.0);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        Level level = context.getLevel();
        if (pos.getY() >= level.getMaxY() || !level.getBlockState(pos.above()).canBeReplaced(context)) {
            return null;
        }
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.@Nullable LivingEntity placer,
            net.minecraft.world.item.ItemStack stack) {
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
    }

    /** Fällt eine Hälfte, fällt die andere mit (im Kreativmodus ohne Beute, wie bei Türen). */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && player.preventsBlockDrops() && state.getValue(HALF) == DoubleBlockHalf.UPPER) {
            BlockPos below = pos.below();
            BlockState lowerState = level.getBlockState(below);
            if (lowerState.is(this) && lowerState.getValue(HALF) == DoubleBlockHalf.LOWER) {
                level.setBlock(below, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                level.levelEvent(player, LevelEvent.PARTICLES_AND_SOUND_DESTROY_BLOCK, below, Block.getId(lowerState));
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        DoubleBlockHalf half = state.getValue(HALF);
        if (direction.getAxis() == Direction.Axis.Y && (half == DoubleBlockHalf.LOWER) == (direction == Direction.UP)) {
            if (!neighbor.is(this) || neighbor.getValue(HALF) == half) {
                return Blocks.AIR.defaultBlockState();
            }
            // zerspringt eine Hälfte, zerspringt die andere mit
            return state.setValue(CRACKED, neighbor.getValue(CRACKED));
        }
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighbor, random);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    /** Lässt einen Spiegel (beide Hälften) zerspringen – mit Klirren und Splittern. */
    public static void crack(ServerLevel level, BlockPos lower) {
        BlockState state = level.getBlockState(lower);
        if (!(state.getBlock() instanceof MirrorBlock) || state.getValue(CRACKED)) {
            return;
        }
        level.setBlock(lower, state.setValue(CRACKED, true), Block.UPDATE_ALL);
        BlockState upper = level.getBlockState(lower.above());
        if (upper.getBlock() instanceof MirrorBlock) {
            level.setBlock(lower.above(), upper.setValue(CRACKED, true), Block.UPDATE_ALL);
        }
        level.levelEvent(LevelEvent.PARTICLES_AND_SOUND_DESTROY_BLOCK, lower.above(), Block.getId(Blocks.GLASS.defaultBlockState()));
    }
}
