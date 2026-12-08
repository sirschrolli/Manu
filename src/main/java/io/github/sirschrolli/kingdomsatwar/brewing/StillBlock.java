package io.github.sirschrolli.kingdomsatwar.brewing;

import io.github.sirschrolli.kingdomsatwar.registry.Brewery;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Die Brennblase (seit 2.2): ein Kupferkessel mit Helm und Schwanenhals, der wie der Braukessel über Feuer gehört. Man gießt
 * vergorene Getränke hinein (die Flasche bleibt in der Hand) – aus je zwei wird ein Brand: aus Bier Kornbrand, aus Wein
 * Weinbrand, aus Most und Beerenwein Obstler, aus Met Bärenfang, aus Zuckerrohrwein Rum. Den Brand füllt man mit einer
 * Glasflasche ab. Mischen lässt sie sich nicht.
 */
public class StillBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    /** Brennt sie gerade (für den Tropfen am Auslauf)? */
    public static final BooleanProperty RUNNING = BooleanProperty.create("running");
    /** Sitzt sie auf einem Lagerfeuer? Dann steht sie neun Pixel tiefer, mitten in den Flammen. */
    public static final BooleanProperty LOW = BrewKettleBlock.LOW;
    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 15, 14);
    private static final VoxelShape SHAPE_LOW = Block.box(2, -9, 2, 14, 6.5, 14);

    public StillBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(RUNNING, false).setValue(LOW, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, RUNNING, LOW);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(LOW, BrewKettleBlock.onCampfire(context.getLevel().getBlockState(context.getClickedPos().below())));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level, net.minecraft.world.level.ScheduledTickAccess ticks,
            BlockPos pos, Direction direction, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        return direction == Direction.DOWN ? state.setValue(LOW, BrewKettleBlock.onCampfire(neighbourState)) : state;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(LOW) ? SHAPE_LOW : SHAPE;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StillBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != Brewery.STILL_ENTITY.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> {
            if (lvl instanceof ServerLevel server && be instanceof StillBlockEntity still) {
                still.serverTick(server);
            }
        };
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hitResult) {
        if (level.getBlockEntity(pos) instanceof StillBlockEntity still) {
            return still.use(stack, player, hand);
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof StillBlockEntity still) {
            player.sendOverlayMessage(still.status());
        }
        return InteractionResult.SUCCESS;
    }

    /** Beim Brennen dampft der Helm, und am Auslauf tropft der Brand. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(RUNNING)) {
            return;
        }
        Direction facing = state.getValue(FACING);
        double low = state.getValue(LOW) ? -0.56 : 0.0;
        if (random.nextInt(3) == 0) {
            Direction left = facing.getCounterClockWise();
            level.addParticle(ParticleTypes.WHITE_SMOKE, pos.getX() + 0.5 + left.getStepX() * 0.12, pos.getY() + low + 0.95,
                    pos.getZ() + 0.5 + left.getStepZ() * 0.12, 0.0, 0.02, 0.0);
        }
        if (random.nextInt(4) == 0) {
            // der Auslauf vorn unten am Kühlfass (rechts, von vorn gesehen)
            Direction right = facing.getClockWise();
            double x = pos.getX() + 0.5 + facing.getStepX() * 0.28 + right.getStepX() * 0.33;
            double z = pos.getZ() + 0.5 + facing.getStepZ() * 0.28 + right.getStepZ() * 0.33;
            level.addParticle(ParticleTypes.DRIPPING_DRIPSTONE_WATER, x, pos.getY() + low + 0.08, z, 0.0, 0.0, 0.0);
        }
    }
}
