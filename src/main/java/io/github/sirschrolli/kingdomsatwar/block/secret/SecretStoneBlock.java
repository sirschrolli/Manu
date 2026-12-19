package io.github.sirschrolli.kingdomsatwar.block.secret;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Ein Geheimstein (seit 3.2.3): sieht aus wie das Mauerwerk ringsum (Steinziegel, bemooste Steinziegel, Tiefenschieferziegel oder
 * Ziegel). Geheimsteine, die aneinanderstoßen, bilden ein Gefüge – eine Geheimtür –, das sich auf einen verborgenen Schalter hin (oder
 * mit Redstone) als Ganzes öffnet: Die Steine gleiten mit Knirschen und Staub fort, wo sie waren, ist der Weg frei.
 */
public class SecretStoneBlock extends Block implements SecretMechanism {
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    /** So viele Steine hat ein Gefüge höchstens. */
    public static final int GROUP = 32;

    /** Das Mauerwerk, wie das der Stein aussieht (für den Staub). */
    private final Block look;

    public SecretStoneBlock(Block look, Properties properties) {
        super(properties);
        this.look = look;
        this.registerDefaultState(this.stateDefinition.any().setValue(OPEN, false).setValue(POWERED, false));
    }

    public Block look() {
        return this.look;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OPEN, POWERED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(OPEN) ? Shapes.empty() : Shapes.block();
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return state.getValue(OPEN) && type != PathComputationType.WATER;
    }

    @Override
    public boolean opened(BlockState state) {
        return state.getValue(OPEN);
    }

    @Override
    public void operate(ServerLevel level, BlockPos pos, BlockState state, boolean open) {
        move(level, group(level, pos), open, null);
    }

    /** Die Geheimsteine, die mit diesem zusammenhängen (er selbst zuerst). */
    public static List<BlockPos> group(Level level, BlockPos start) {
        List<BlockPos> group = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start.immutable());
        seen.add(start.immutable());
        while (!queue.isEmpty() && group.size() < GROUP) {
            BlockPos pos = queue.poll();
            if (!(level.getBlockState(pos).getBlock() instanceof SecretStoneBlock)) {
                continue;
            }
            group.add(pos);
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.relative(direction);
                if (seen.add(next)) {
                    queue.add(next);
                }
            }
        }
        return group;
    }

    /** Öffnet oder schließt das Gefüge (mit {@code powered} auch den Redstone-Zustand). */
    private static void move(ServerLevel level, List<BlockPos> group, boolean open, @Nullable Boolean powered) {
        boolean moved = false;
        for (BlockPos pos : group) {
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof SecretStoneBlock stone)) {
                continue;
            }
            BlockState next = state.setValue(OPEN, open);
            if (powered != null) {
                next = next.setValue(POWERED, powered);
            }
            if (next != state) {
                level.setBlock(pos, next, Block.UPDATE_ALL);
                if (state.getValue(OPEN) != open) {
                    moved = true;
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, stone.look.defaultBlockState()), pos.getX() + 0.5,
                            pos.getY() + 0.5, pos.getZ() + 0.5, 14, 0.3, 0.35, 0.3, 0.05);
                }
            }
        }
        if (moved && !group.isEmpty()) {
            BlockPos first = group.getFirst();
            level.playSound(null, first, open ? SoundEvents.PISTON_CONTRACT : SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.7f, 0.5f);
            level.playSound(null, first, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.5f, 0.6f);
        }
    }

    /** Redstone öffnet das Gefüge, solange einer seiner Steine Strom hat. */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean movedByPiston) {
        if (!(level instanceof ServerLevel server) || block instanceof SecretStoneBlock) {
            return;
        }
        List<BlockPos> group = group(level, pos);
        boolean signal = false;
        for (BlockPos p : group) {
            if (level.hasNeighborSignal(p)) {
                signal = true;
                break;
            }
        }
        if (signal != state.getValue(POWERED)) {
            move(server, group, signal, signal);
        }
    }
}
