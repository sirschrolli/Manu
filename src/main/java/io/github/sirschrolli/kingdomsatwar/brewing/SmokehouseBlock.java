package io.github.sirschrolli.kingdomsatwar.brewing;

import io.github.sirschrolli.kingdomsatwar.registry.Pantry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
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
 * Die Räucherkammer (seit 2.2): ein verrußtes Holzhäuschen mit Lamellentür, Satteldach und Schornstein. Über einem brennenden
 * Lagerfeuer (sie steht dann auf kurzen Stelzen über den Flammen) räuchert sie, was an ihren Stangen hängt: Rind, Hammel, Huhn, Kaninchen und Wild
 * zu Rauchfleisch, Schwein zu Räucherschinken, Kabeljau zu Räucherfisch, Lachs zu Räucherlachs, rohe Wurst zu Räucherwurst.
 * Neun Plätze; jedes Stück braucht seine Zeit, ein großer Stapel länger. Aus dem Schornstein quillt der Rauch.
 */
public class SmokehouseBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty LOW = BrewKettleBlock.LOW;
    /** Räuchert sie gerade (Rauch quillt oben heraus)? */
    public static final BooleanProperty SMOKING = BooleanProperty.create("smoking");
    private static final VoxelShape SHAPE = Block.box(0.5, 0, 0.5, 15.5, 16, 15.5);
    private static final VoxelShape SHAPE_LOW = Block.box(0.5, -2, 0.5, 15.5, 16, 15.5);

    public SmokehouseBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LOW, false).setValue(SMOKING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LOW, SMOKING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(LOW, BrewKettleBlock.onCampfire(context.getLevel().getBlockState(context.getClickedPos().below())));
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        return direction == Direction.DOWN ? state.setValue(LOW, BrewKettleBlock.onCampfire(neighbourState)) : state;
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
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(LOW) ? SHAPE_LOW : SHAPE;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SmokehouseBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != Pantry.SMOKEHOUSE_ENTITY.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> {
            if (lvl instanceof ServerLevel server && be instanceof SmokehouseBlockEntity smokehouse) {
                smokehouse.serverTick(server);
            }
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof SmokehouseBlockEntity smokehouse) {
            player.openMenu(smokehouse);
            level.playSound(null, pos, SoundEvents.WOODEN_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.6f, 0.8f);
        }
        return InteractionResult.SUCCESS;
    }

    /** Rauch quillt oben heraus und durch die Latten. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(SMOKING)) {
            return;
        }
        // aus dem Schornstein auf dem First
        if (random.nextInt(2) == 0) {
            level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.12, pos.getY() + 1.45,
                    pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.12, 0.0, 0.03, 0.0);
        }
        if (random.nextInt(5) == 0) {
            Direction facing = state.getValue(FACING);
            level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.5 + facing.getStepX() * 0.5 + (random.nextDouble() - 0.5) * 0.6,
                    pos.getY() + 0.3 + random.nextDouble() * 0.6, pos.getZ() + 0.5 + facing.getStepZ() * 0.5 + (random.nextDouble() - 0.5) * 0.6,
                    0.0, 0.01, 0.0);
        }
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return AbstractContainerMenu.getRedstoneSignalFromBlockEntity(level.getBlockEntity(pos));
    }
}
