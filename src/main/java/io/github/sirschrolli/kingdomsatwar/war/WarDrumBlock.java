package io.github.sirschrolli.kingdomsatwar.war;

import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** Die Kriegstrommel (seit 2.0, Teil 10): aufstellen und schlagen – die eigenen Soldaten in der Nähe fassen Mut, halten stand und sind eine Weile schneller. */
public class WarDrumBlock extends HorizontalDirectionalBlock {
    /** Klingt sie gerade noch? Dann hört man keinen neuen Schlag heraus. */
    public static final BooleanProperty SOUNDS = BooleanProperty.create("sounds");
    private static final VoxelShape SHAPE = Block.box(1.0, 0.0, 1.0, 15.0, 13.0, 15.0);
    /** So weit hört man sie (Blöcke), so lange klingt sie nach und so lange wirkt sie (Ticks). */
    public static final double REACH = 28.0;
    private static final int ROLL = 30;
    private static final int HOLDS = 400;

    public WarDrumBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(SOUNDS, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SOUNDS);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (level instanceof ServerLevel server && !state.getValue(SOUNDS)) {
            beat(server, pos, state, player);
        }
        return InteractionResult.SUCCESS;
    }

    /** Ein Wirbel. Gibt zurück, wie viele Soldaten ihn gehört haben. */
    public static int beat(ServerLevel level, BlockPos pos, BlockState state, Player player) {
        level.setBlock(pos, state.setValue(SOUNDS, true), Block.UPDATE_ALL);
        level.scheduleTick(pos, state.getBlock(), ROLL);
        level.playSound(null, pos, ModSounds.TROOP_DRUM_ROLL.get(), SoundSource.PLAYERS, 3.0f, 0.95f + level.getRandom().nextFloat() * 0.1f);
        level.sendParticles(ParticleTypes.NOTE, pos.getX() + 0.5, pos.getY() + 1.15, pos.getZ() + 0.5, 4, 0.3, 0.12, 0.3, 1.0);
        int heard = Courage.drum(level, player, net.minecraft.world.phys.Vec3.atCenterOf(pos), REACH, HOLDS);
        if (heard > 0) {
            player.sendOverlayMessage(Component.translatable("courage.kingdomsatwar.drummed", heard).withStyle(ChatFormatting.GOLD));
        }
        return heard;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(SOUNDS)) {
            level.setBlock(pos, state.setValue(SOUNDS, false), Block.UPDATE_ALL);
        }
    }
}
