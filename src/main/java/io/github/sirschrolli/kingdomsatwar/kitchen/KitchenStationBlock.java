package io.github.sirschrolli.kingdomsatwar.kitchen;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Eine Kochstelle der großen Küche (1.0 Beta 9): der Küchenherd (Ziegel und Eisen, oben Topf und Pfanne, unten die Feuertür), der
 * Backofen (eine Ziegelkuppel mit Feuermaul und Kamin) oder das Schneidebrett (mit Messer, Kräutern und Salz). Ein Klick öffnet die
 * Küche dieser Stelle; solange jemand an Herd oder Ofen kocht, brennt das Feuer.
 */
public class KitchenStationBlock extends HorizontalDirectionalBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    /** So lange brennt das Feuer nach dem Beginn eines Kochgangs mindestens (Ticks). */
    public static final int BURN_TICKS = 30 * 20;

    private static final Map<Direction, VoxelShape> STOVE = Shapes.rotateHorizontal(Shapes.or(Block.box(0, 0, 1, 16, 14, 16),
            Block.box(2, 14, 3, 8, 19, 9), Block.box(9, 14, 4, 15, 16, 10)));
    private static final Map<Direction, VoxelShape> OVEN = Shapes.rotateHorizontal(Shapes.or(Block.box(0, 0, 0, 16, 4, 16),
            Block.box(0.5, 4, 0.5, 15.5, 9, 15.5), Block.box(1.5, 9, 0.5, 14.5, 12, 14.5), Block.box(3, 12, 0.5, 13, 14, 13),
            Block.box(5, 14, 6.5, 11, 15, 11), Block.box(10, 12, 10, 12.5, 19, 12.5)));
    private static final Map<Direction, VoxelShape> BOARD = Shapes.rotateHorizontal(Shapes.or(Block.box(1, 0, 3, 15, 1.5, 13),
            Block.box(2, 1.5, 4, 14, 3, 12)));

    private final Station station;

    public KitchenStationBlock(Station station, Properties properties) {
        super(properties);
        this.station = station;
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    public Station station() {
        return this.station;
    }

    /** Das Licht der Kochstelle: Herd und Ofen leuchten, solange sie brennen. */
    public static int light(BlockState state) {
        return state.getValue(LIT) ? 13 : 0;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Map<Direction, VoxelShape> shapes = switch (this.station) {
            case STOVE -> STOVE;
            case OVEN -> OVEN;
            case BOARD -> BOARD;
        };
        return shapes.get(state.getValue(FACING));
    }

    /** Das Brett braucht etwas Festes darunter (wie ein Teppich). */
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return this.station != Station.BOARD || !level.isEmptyBlock(pos.below());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighborPos, BlockState neighborState, RandomSource random) {
        return direction == Direction.DOWN && !this.canSurvive(state, level, pos) ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()
                : super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (player instanceof ServerPlayer server) {
            Cooking.open(server, pos, this.station);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hitResult) {
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    /** Das Feuer brennt (Herd und Ofen) – bis {@link #BURN_TICKS} vorbei sind und niemand mehr kocht. */
    public static void kindle(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof KitchenStationBlock block && block.station != Station.BOARD) {
            if (!state.getValue(LIT)) {
                level.setBlock(pos, state.setValue(LIT, true), Block.UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.5f, 1.3f);
            }
            level.scheduleTick(pos, block, BURN_TICKS);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) {
            return;
        }
        if (Cooking.busy(level, pos)) {
            level.scheduleTick(pos, this, 100);
            return;
        }
        level.setBlock(pos, state.setValue(LIT, false), Block.UPDATE_ALL);
    }

    /** Brennt es, knistert das Feuer: am Herd dampft der Topf, am Ofen raucht der Kamin. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) {
            return;
        }
        Direction facing = state.getValue(FACING);
        double x = pos.getX() + 0.5;
        double y = pos.getY();
        double z = pos.getZ() + 0.5;
        // die Feuertür (Herd) oder das Feuermaul (Ofen) zeigt nach vorn
        double fx = x + facing.getStepX() * 0.52;
        double fz = z + facing.getStepZ() * 0.52;
        if (random.nextInt(8) == 0) {
            level.playLocalSound(x, y + 0.4, z, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 0.8f, 1.0f, false);
        }
        if (this.station == Station.STOVE) {
            if (random.nextInt(3) == 0) {
                level.addParticle(ParticleTypes.SMALL_FLAME, fx + (random.nextDouble() - 0.5) * 0.3, y + 0.25, fz + (random.nextDouble() - 0.5) * 0.3,
                        0.0, 0.0, 0.0);
            }
            // Dampf aus dem Topf (hinten links, vom Herd aus gesehen)
            Direction left = facing.getCounterClockWise();
            double px = x - facing.getStepX() * 0.12 + left.getStepX() * 0.19;
            double pz = z - facing.getStepZ() * 0.12 + left.getStepZ() * 0.19;
            if (random.nextInt(2) == 0) {
                level.addParticle(ParticleTypes.WHITE_SMOKE, px + (random.nextDouble() - 0.5) * 0.2, y + 1.2, pz + (random.nextDouble() - 0.5) * 0.2,
                        0.0, 0.02, 0.0);
            }
        } else if (this.station == Station.OVEN) {
            if (random.nextInt(2) == 0) {
                // im Feuermaul, knapp vor der Glut
                level.addParticle(ParticleTypes.FLAME, x + facing.getStepX() * 0.39 + (random.nextDouble() - 0.5) * 0.25, y + 0.33,
                        z + facing.getStepZ() * 0.39 + (random.nextDouble() - 0.5) * 0.25, 0.0, 0.0, 0.0);
            }
            // Rauch aus dem Kamin (hinten rechts)
            Direction right = facing.getClockWise();
            double cx = x - facing.getStepX() * 0.2 + right.getStepX() * 0.2;
            double cz = z - facing.getStepZ() * 0.2 + right.getStepZ() * 0.2;
            if (random.nextInt(2) == 0) {
                level.addParticle(ParticleTypes.SMOKE, cx, y + 1.3, cz, 0.0, 0.04, 0.0);
            }
        }
    }
}
