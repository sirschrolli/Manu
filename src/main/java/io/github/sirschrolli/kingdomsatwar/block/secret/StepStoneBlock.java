package io.github.sirschrolli.kingdomsatwar.block.secret;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.redstone.Orientation;
import org.jspecify.annotations.Nullable;

/**
 * Ein Stufenstein (seit 3.2.3): sieht aus wie ein Steinziegel in der Wand. Auf einen verborgenen Schalter hin (oder mit Redstone)
 * schiebt er eine Stufe aus der Wand – nach vorn, wohin er beim Setzen blickte. Stufensteine, die schräg übereinander in derselben Wand
 * sitzen, bilden eine Treppe: Sie fährt Stufe für Stufe von unten nach oben heraus (und von oben nach unten wieder hinein), und jede
 * Stufe steigt zur nächsten hin an.
 */
public class StepStoneBlock extends HorizontalDirectionalBlock implements SecretMechanism {
    public static final BooleanProperty EXTENDED = BlockStateProperties.EXTENDED;
    /** Soll die Stufe heraus (sie folgt, sobald ihr Takt kommt)? */
    public static final BooleanProperty WANTED = BooleanProperty.create("wanted");
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    /** So viele Stufen hat eine Treppe höchstens. */
    public static final int CHAIN = 24;
    /** Ticks zwischen zwei Stufen. */
    public static final int DELAY = 4;

    private final Supplier<? extends Block> step;

    public StepStoneBlock(Supplier<? extends Block> step, Properties properties) {
        super(properties);
        this.step = step;
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(EXTENDED, false)
                .setValue(WANTED, false).setValue(POWERED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, EXTENDED, WANTED, POWERED);
    }

    /** Die Stufe kommt dorthin heraus, wo der Spieler beim Setzen stand. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public boolean opened(BlockState state) {
        return state.getValue(WANTED);
    }

    @Override
    public void operate(ServerLevel level, BlockPos pos, BlockState state, boolean open) {
        this.schedule(level, chain(level, pos), open, null);
    }

    /** Die Stufensteine derselben Wand, die mit diesem eine Treppe bilden (schräg, neben- oder übereinander). */
    public static List<BlockPos> chain(Level level, BlockPos start) {
        BlockState first = level.getBlockState(start);
        List<BlockPos> chain = new ArrayList<>();
        if (!(first.getBlock() instanceof StepStoneBlock)) {
            return chain;
        }
        Direction facing = first.getValue(FACING);
        Direction side = facing.getClockWise();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start.immutable());
        seen.add(start.immutable());
        while (!queue.isEmpty() && chain.size() < CHAIN) {
            BlockPos pos = queue.poll();
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof StepStoneBlock) || state.getValue(FACING) != facing) {
                continue;
            }
            chain.add(pos);
            for (int dy = -1; dy <= 1; dy++) {
                for (int ds = -1; ds <= 1; ds++) {
                    BlockPos next = pos.relative(side, ds).above(dy);
                    if ((dy != 0 || ds != 0) && seen.add(next)) {
                        queue.add(next);
                    }
                }
            }
        }
        return chain;
    }

    /** Setzt das Ziel der ganzen Treppe und lässt die Stufen nacheinander folgen (hinaus von unten, hinein von oben). */
    private void schedule(ServerLevel level, List<BlockPos> chain, boolean open, @Nullable Boolean powered) {
        List<BlockPos> order = new ArrayList<>(chain);
        Comparator<BlockPos> upward = Comparator.comparingInt(BlockPos::getY);
        order.sort(open ? upward : upward.reversed());
        for (int i = 0; i < order.size(); i++) {
            BlockPos pos = order.get(i);
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof StepStoneBlock)) {
                continue;
            }
            BlockState next = state.setValue(WANTED, open);
            if (powered != null) {
                next = next.setValue(POWERED, powered);
            }
            if (next != state) {
                level.setBlock(pos, next, Block.UPDATE_CLIENTS);
            }
            level.scheduleTick(pos, this, 1 + i * DELAY);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(WANTED) && !state.getValue(EXTENDED)) {
            this.extend(level, pos, state);
        } else if (!state.getValue(WANTED) && state.getValue(EXTENDED)) {
            this.retract(level, pos, state);
        }
    }

    private void extend(ServerLevel level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(FACING);
        BlockPos out = pos.relative(facing);
        BlockState there = level.getBlockState(out);
        if (!there.canBeReplaced() || there.getBlock() instanceof SecretStepBlock) {
            return;     // da steht etwas im Weg
        }
        BlockState step = this.step.get().defaultBlockState().setValue(StairBlock.FACING, climb(level, pos, facing))
                .setValue(StairBlock.HALF, Half.BOTTOM).setValue(StairBlock.WATERLOGGED, there.getFluidState().is(Fluids.WATER));
        level.setBlock(out, step, Block.UPDATE_ALL);
        level.setBlock(pos, state.setValue(EXTENDED, true), Block.UPDATE_CLIENTS);
        level.playSound(null, out, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.45f, 0.65f + level.getRandom().nextFloat() * 0.1f);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE_BRICKS.defaultBlockState()), out.getX() + 0.5,
                out.getY() + 0.3, out.getZ() + 0.5, 8, 0.3, 0.2, 0.3, 0.05);
    }

    private void retract(ServerLevel level, BlockPos pos, BlockState state) {
        BlockPos out = pos.relative(state.getValue(FACING));
        BlockState there = level.getBlockState(out);
        if (there.getBlock() instanceof SecretStepBlock) {
            level.setBlock(out, there.getFluidState().createLegacyBlock(), Block.UPDATE_ALL);
            level.playSound(null, out, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.45f, 0.65f + level.getRandom().nextFloat() * 0.1f);
        }
        level.setBlock(pos, state.setValue(EXTENDED, false), Block.UPDATE_CLIENTS);
    }

    /** Wohin die Stufe ansteigt: zum Stufenstein schräg darüber hin, vom schräg darunter weg – eine einzelne Stufe zur Wand hin. */
    public static Direction climb(Level level, BlockPos pos, Direction facing) {
        Direction left = facing.getCounterClockWise();
        Direction right = facing.getClockWise();
        if (isStepStone(level, pos.above().relative(left), facing)) {
            return left;
        }
        if (isStepStone(level, pos.above().relative(right), facing)) {
            return right;
        }
        if (isStepStone(level, pos.below().relative(left), facing)) {
            return right;
        }
        if (isStepStone(level, pos.below().relative(right), facing)) {
            return left;
        }
        return facing.getOpposite();
    }

    private static boolean isStepStone(Level level, BlockPos pos, Direction facing) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof StepStoneBlock && state.getValue(FACING) == facing;
    }

    /** Wird der Stein abgebaut, verschwindet auch seine Stufe. */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        if (state.getValue(EXTENDED)) {
            BlockPos out = pos.relative(state.getValue(FACING));
            BlockState there = level.getBlockState(out);
            if (there.getBlock() instanceof SecretStepBlock) {
                level.setBlock(out, there.getFluidState().createLegacyBlock(), Block.UPDATE_ALL);
            }
        }
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
    }

    /** Redstone fährt die Treppe aus, solange einer ihrer Steine Strom hat. */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean movedByPiston) {
        if (!(level instanceof ServerLevel server) || block instanceof StepStoneBlock || block instanceof SecretStepBlock) {
            return;
        }
        List<BlockPos> chain = chain(level, pos);
        boolean signal = false;
        for (BlockPos p : chain) {
            if (level.hasNeighborSignal(p)) {
                signal = true;
                break;
            }
        }
        if (signal != state.getValue(POWERED)) {
            this.schedule(server, chain, signal, signal);
        }
    }
}
