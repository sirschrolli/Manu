package io.github.sirschrolli.kingdomsatwar.temple;

import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.redstone.Orientation;
import org.jspecify.annotations.Nullable;

/**
 * Die Felsenfalle (seit 3.3.0): ein Deckenstein mit einer runden Klappe, dahinter ruht ein Felsen. Löst sie aus (eine Fallenplatte in
 * der Nähe, Redstone oder das genommene Idol), rumpelt es kurz – dann fällt der {@link RollingBoulderEntity Felsen} heraus und rollt in
 * die Richtung, in die die Falle zeigt. Nach {@link #REARM} Ticks liegt ein neuer Felsen bereit.
 */
public class BoulderTrapBlock extends HorizontalDirectionalBlock {
    public static final EnumProperty<Charge> CHARGE = EnumProperty.create("charge", Charge.class);
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    public static final int REARM = 600;

    public enum Charge implements StringRepresentable {
        ARMED, PRIMED, EMPTY;

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    public BoulderTrapBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(CHARGE, Charge.ARMED)
                .setValue(POWERED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, CHARGE, POWERED);
    }

    /** Der Felsen rollt dorthin, wohin man beim Setzen blickt. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean movedByPiston) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        boolean signal = level.hasNeighborSignal(pos);
        if (signal != state.getValue(POWERED)) {
            BlockState next = state.setValue(POWERED, signal);
            level.setBlock(pos, next, Block.UPDATE_CLIENTS);
            if (signal) {
                release(server, pos, next, 6);
            }
        }
    }

    /** Löst die Falle aus: nach {@code delay} Ticks fällt der Felsen. Ist sie leer oder schon ausgelöst, geschieht nichts. */
    public static boolean release(ServerLevel level, BlockPos pos, BlockState state, int delay) {
        if (!(state.getBlock() instanceof BoulderTrapBlock) || state.getValue(CHARGE) != Charge.ARMED) {
            return false;
        }
        level.setBlock(pos, state.setValue(CHARGE, Charge.PRIMED), Block.UPDATE_CLIENTS);
        level.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 1.2f, 0.4f);
        level.playSound(null, pos, SoundEvents.DEEPSLATE_BREAK, SoundSource.BLOCKS, 1.0f, 0.5f);
        level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState()), pos.getX() + 0.5,
                pos.getY() - 0.05, pos.getZ() + 0.5, 20, 0.6, 0.0, 0.6, 0.0);
        level.scheduleTick(pos, state.getBlock(), Math.max(1, delay));
        return true;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        switch (state.getValue(CHARGE)) {
            case PRIMED -> {
                RollingBoulderEntity boulder = RollingBoulderEntity.drop(level, pos, state.getValue(FACING));
                level.setBlock(pos, state.setValue(CHARGE, boulder != null ? Charge.EMPTY : Charge.ARMED), Block.UPDATE_CLIENTS);
                if (boulder != null) {
                    level.scheduleTick(pos, this, REARM);
                }
            }
            case EMPTY -> {
                level.setBlock(pos, state.setValue(CHARGE, Charge.ARMED), Block.UPDATE_CLIENTS);
                level.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.6f, 0.5f);
            }
            case ARMED -> {
            }
        }
    }
}
