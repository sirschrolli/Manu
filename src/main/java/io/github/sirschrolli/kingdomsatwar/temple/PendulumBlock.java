package io.github.sirschrolli.kingdomsatwar.temple;

import io.github.sirschrolli.kingdomsatwar.registry.TempleGear;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.redstone.Orientation;
import org.jspecify.annotations.Nullable;

/**
 * Das Pendelbeil (seit 3.3.0): ein Deckenstein mit einem Bronzelager, an dem eine eiserne Stange mit einer sichelförmigen Klinge hängt.
 * Sie schwingt unablässig quer über den Gang ({@link #AXIS} ist die Richtung des Schwungs); wen sie streift, den verletzt sie und stößt
 * ihn zur Seite. Ihre Länge ({@link #LENGTH}) richtet sich beim Setzen nach dem Platz darunter. Mit Redstone-Strom steht sie still.
 */
public class PendulumBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    public static final IntegerProperty LENGTH = IntegerProperty.create("length", 2, 7);
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    public PendulumBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(AXIS, Direction.Axis.X).setValue(LENGTH, 4).setValue(POWERED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, LENGTH, POWERED);
    }

    /** Quer zum Blick (über den Gang, in dem man steht), so lang, wie unten Platz ist (bis knapp über den Boden). */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        int free = 0;
        while (free < 8 && level.getBlockState(pos.below(free + 1)).getCollisionShape(level, pos.below(free + 1)).isEmpty()) {
            free++;
        }
        int length = Math.max(2, Math.min(7, free - 1));
        return this.defaultBlockState().setValue(AXIS, context.getHorizontalDirection().getClockWise().getAxis()).setValue(LENGTH, length)
                .setValue(POWERED, level.hasNeighborSignal(pos));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        if (rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90) {
            return state.setValue(AXIS, state.getValue(AXIS) == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X);
        }
        return state;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean movedByPiston) {
        if (level instanceof ServerLevel) {
            boolean signal = level.hasNeighborSignal(pos);
            if (signal != state.getValue(POWERED)) {
                level.setBlock(pos, state.setValue(POWERED, signal), Block.UPDATE_CLIENTS);
            }
        }
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PendulumBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != TempleGear.PENDULUM_ENTITY.get()) {
            return null;
        }
        if (level.isClientSide()) {
            return (lvl, pos, st, be) -> PendulumBlockEntity.clientTick(lvl, pos, st);
        }
        return (lvl, pos, st, be) -> {
            if (lvl instanceof ServerLevel server) {
                PendulumBlockEntity.serverTick(server, pos, st);
            }
        };
    }
}
