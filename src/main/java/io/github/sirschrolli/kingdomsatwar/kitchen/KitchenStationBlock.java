package io.github.sirschrolli.kingdomsatwar.kitchen;

import io.github.sirschrolli.kingdomsatwar.registry.Kitchen;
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
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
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
 * Eine Kochstelle der großen Küche (1.0 Beta 9; seit 2.0 gehören die zwölf Tische der Burgküche dazu): Ein Klick öffnet die Küche dieser Stelle; solange jemand am Feuer
 * kocht, brennt es, und was er kocht, sieht jeder auf dem Tisch ({@link KitchenStationBlockEntity}). Am großen Kessel rührt mit, wer dazukommt.
 */
public class KitchenStationBlock extends HorizontalDirectionalBlock implements EntityBlock, Larder.Cupboard {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    /** So lange brennt das Feuer nach dem Beginn eines Kochgangs mindestens (Ticks). */
    public static final int BURN_TICKS = 30 * 20;

    private final Station station;
    private final Map<Direction, VoxelShape> shapes;

    public KitchenStationBlock(Station station, Properties properties) {
        super(properties);
        this.station = station;
        this.shapes = Shapes.rotateHorizontal(shape(station));
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    public Station station() {
        return this.station;
    }

    /** Die Umrisse mit der Vorderseite nach Norden. */
    private static VoxelShape shape(Station station) {
        return switch (station) {
            case STOVE -> Shapes.or(Block.box(0, 0, 0, 16, 14.25, 16), Block.box(1, 14, 7, 8, 19, 14), Block.box(8, 14, 2, 15, 16, 9), Block.box(10.5, 14, 11.5, 14.5, 23, 15.5));
            case OVEN -> Shapes.or(Block.box(0, 0, 0, 16, 4.7, 16), Block.box(1, 4.7, 1.5, 15, 10.5, 15.5), Block.box(3, 10.5, 4, 13, 13.5, 13.5), Block.box(6, 13.5, 7.5, 10, 17, 11.5));
            case BOARD -> Shapes.or(Block.box(1, 0, 3, 15, 1.5, 13), Block.box(2, 1.5, 4, 14, 3, 12));
            case GRILL -> Block.box(0, 0, 0, 16, 13, 16);
            case CAULDRON -> Shapes.or(Block.box(1, 0, 1, 15, 4, 15), Shapes.join(Block.box(0.5, 4, 0.5, 15.5, 15.4, 15.5), Block.box(2, 12, 2, 14, 16, 14), net.minecraft.world.phys.shapes.BooleanOp.ONLY_FIRST));
            case STONE_OVEN -> Shapes.or(Block.box(0, 0, 0, 16, 7, 16), Block.box(0.5, 7, 1.5, 15.5, 13, 15.5), Block.box(2.5, 13, 3, 13.5, 16, 15), Block.box(5.5, 16, 8.5, 10.5, 22.4, 13.5));
            case SPIT -> Shapes.or(Block.box(0, 0, 0, 16, 3.4, 16), Block.box(0, 3.4, 7, 1.2, 14.6, 9), Block.box(14.8, 3.4, 7, 16, 14.6, 9));
            case DOUGH_TABLE -> Block.box(0, 0, 0, 16, 14, 16);
            case MILL -> Shapes.or(Block.box(0, 9, 0, 16, 10.8, 16), Block.box(3, 10.8, 3.6, 14.8, 15.6, 14.4), leg(0.2, 0.2), leg(13.8, 0.2), leg(0.2, 13.8), leg(13.8, 13.8));
            case CHURN -> Shapes.or(Block.box(6.4, 0, 2, 15.6, 13.4, 11.2), Block.box(0.2, 0, 4.8, 7.4, 2, 15.2), Block.box(2.8, 2, 5, 4.8, 16, 15.4));
            case FISH_TABLE -> Shapes.or(Block.box(0.1, 11.2, 0.3, 15.9, 13.8, 15.7), leg(0.2, 0.4), leg(13.8, 0.4), leg(0.2, 13.6), leg(13.8, 13.6));
            case CONFECTIONERY -> Shapes.or(Block.box(0, 10.6, 0, 16, 14.1, 16), leg(0.2, 0.2), leg(13.8, 0.2), leg(0.2, 13.8), leg(13.8, 13.8));
            case COOLING_BARREL -> Block.box(1, 0, 1, 15, 14.6, 15);
            case JUICE_PRESS -> Shapes.or(Block.box(0, 0, 1, 16, 3, 15), Block.box(3.4, 3, 3.4, 12.6, 11, 12.6), Block.box(0.6, 3, 6.6, 2.8, 16, 9.4), Block.box(13.2, 3, 6.6, 15.4, 16, 9.4));
            case HERB_TABLE -> Shapes.or(Block.box(0, 9, 0, 16, 10.8, 16), Block.box(4, 10.8, 4, 12, 17, 12), Block.box(0, 10.8, 13.6, 16, 16, 15.8), leg(0.2, 0.2), leg(13.8, 0.2), leg(0.2, 13.8),
                    leg(13.8, 13.8));
        };
    }

    private static VoxelShape leg(double x, double z) {
        return Block.box(x, 0, z, x + 2, 11.2, z + 2);
    }

    /** Das Licht der Kochstelle: Am Feuer leuchtet es, solange es brennt; Glut und Kohlenbecken glimmen immer ein wenig. */
    public static int light(BlockState state) {
        Station station = state.getBlock() instanceof KitchenStationBlock block ? block.station : Station.BOARD;
        if (state.getValue(LIT)) {
            return station == Station.HERB_TABLE ? 9 : 13;
        }
        return station == Station.GRILL || station == Station.STONE_OVEN || station == Station.SPIT || station == Station.CAULDRON ? 7 : 0;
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
        return this.shapes.get(state.getValue(FACING));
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
        if (player instanceof ServerPlayer server && (this.station != Station.CAULDRON || !Cooking.stir(server, pos))) {
            Cooking.open(server, pos, this.station);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hitResult) {
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    // =====================================================================================
    // Was darauf liegt
    // =====================================================================================

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new KitchenStationBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != Kitchen.STATION_ENTITY.get()) {
            return null;
        }
        return level.isClientSide() ? (l, p, s, e) -> KitchenStationBlockEntity.clientTick(l, p, s, (KitchenStationBlockEntity) e)
                : (l, p, s, e) -> KitchenStationBlockEntity.serverTick(l, p, s, (KitchenStationBlockEntity) e);
    }

    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int data) {
        return level.getBlockEntity(pos) instanceof KitchenStationBlockEntity table && table.triggerEvent(id, data);
    }

    // =====================================================================================
    // Das Feuer
    // =====================================================================================

    /** Das Feuer brennt – bis {@link #BURN_TICKS} vorbei sind und niemand mehr kocht. */
    public static void kindle(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof KitchenStationBlock block && block.station.fire()) {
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

    /** Brennt es, knistert das Feuer: Am Herd dampft der Topf, aus den Kaminen steigt Rauch, am Kessel züngelt es. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) {
            return;
        }
        Direction facing = state.getValue(FACING);
        double x = pos.getX() + 0.5;
        double y = pos.getY();
        double z = pos.getZ() + 0.5;
        double fx = facing.getStepX();
        double fz = facing.getStepZ();
        // (von vorn gesehen rechts)
        double rx = facing.getCounterClockWise().getStepX();
        double rz = facing.getCounterClockWise().getStepZ();
        if (random.nextInt(8) == 0) {
            level.playLocalSound(x, y + 0.4, z, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 0.8f, 1.0f, false);
        }
        switch (this.station) {
            case STOVE -> {
                if (random.nextInt(3) == 0) {
                    level.addParticle(ParticleTypes.SMALL_FLAME, x + fx * 0.54 + jitter(random, 0.3), y + 0.3, z + fz * 0.54 + jitter(random, 0.3), 0.0, 0.0, 0.0);
                }
                if (random.nextInt(2) == 0) {
                    // Dampf aus dem Topf (hinten rechts) und Rauch aus dem Rohr (hinten links)
                    level.addParticle(ParticleTypes.WHITE_SMOKE, x - fx * 0.18 + rx * 0.21 + jitter(random, 0.2), y + 1.22, z - fz * 0.18 + rz * 0.21 + jitter(random, 0.2), 0.0, 0.02, 0.0);
                }
                if (random.nextInt(4) == 0) {
                    level.addParticle(ParticleTypes.SMOKE, x - fx * 0.34 - rx * 0.29, y + 1.48, z - fz * 0.34 - rz * 0.29, 0.0, 0.03, 0.0);
                }
            }
            case OVEN -> {
                if (random.nextInt(2) == 0) {
                    level.addParticle(ParticleTypes.FLAME, x + fx * 0.3 + jitter(random, 0.25), y + 0.38, z + fz * 0.3 + jitter(random, 0.25), 0.0, 0.0, 0.0);
                    level.addParticle(ParticleTypes.SMOKE, x - fx * 0.1, y + 1.08, z - fz * 0.1, 0.0, 0.04, 0.0);
                }
            }
            case STONE_OVEN -> {
                if (random.nextInt(2) == 0) {
                    level.addParticle(ParticleTypes.FLAME, x + fx * 0.22 + jitter(random, 0.35), y + 0.55, z + fz * 0.22 + jitter(random, 0.35), 0.0, 0.004, 0.0);
                    level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, x - fx * 0.17, y + 1.45, z - fz * 0.17, jitter(random, 0.01), 0.05, jitter(random, 0.01));
                }
            }
            case CAULDRON -> {
                if (random.nextInt(2) == 0) {
                    double w = random.nextDouble() * Math.PI * 2.0;
                    level.addParticle(ParticleTypes.FLAME, x + Math.cos(w) * 0.42, y + 0.14, z + Math.sin(w) * 0.42, 0.0, 0.01, 0.0);
                }
            }
            case GRILL -> {
                if (random.nextInt(4) == 0) {
                    level.addParticle(ParticleTypes.LAVA, x + jitter(random, 0.6), y + 0.74, z + jitter(random, 0.6), 0.0, 0.0, 0.0);
                }
            }
            case SPIT -> {
                if (random.nextInt(2) == 0) {
                    level.addParticle(ParticleTypes.FLAME, x + jitter(random, 0.6), y + 0.22, z + jitter(random, 0.6), 0.0, 0.02, 0.0);
                    level.addParticle(ParticleTypes.SMOKE, x + jitter(random, 0.6), y + 0.5, z + jitter(random, 0.6), 0.0, 0.04, 0.0);
                }
            }
            case HERB_TABLE -> {
                if (random.nextInt(3) == 0) {
                    level.addParticle(ParticleTypes.WHITE_SMOKE, x + jitter(random, 0.2), y + 1.35, z + jitter(random, 0.2), 0.0, 0.03, 0.0);
                }
            }
            default -> {
            }
        }
    }

    private static double jitter(RandomSource random, double width) {
        return (random.nextDouble() - 0.5) * width;
    }
}
