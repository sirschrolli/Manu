package io.github.sirschrolli.kingdomsatwar.block.secret;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * Ein verborgener Schalter (seit 3.2.3): ein Kerzenleuchter, ein Fackelhalter oder ein lockeres Buch im Regal – nichts, was man für
 * einen Schalter hielte. Zieht man daran (Rechtsklick), neigt er sich kurz und bewegt alle geheimen Mechanismen im Umkreis
 * ({@link SecretMechanisms}): Ist einer zu, gehen alle auf; stehen alle offen, schließen sie sich.
 */
public abstract class SecretSwitchBlock extends HorizontalDirectionalBlock {
    public static final BooleanProperty PULLED = BooleanProperty.create("pulled");
    /** So lange bleibt er geneigt (Ticks). */
    public static final int PULL_TICKS = 20;

    protected SecretSwitchBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, net.minecraft.core.Direction.NORTH).setValue(PULLED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PULLED);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (state.getValue(PULLED)) {
            return InteractionResult.CONSUME;
        }
        if (level instanceof ServerLevel server) {
            pull(server, pos, state, player instanceof ServerPlayer serverPlayer ? serverPlayer : null);
        }
        return InteractionResult.SUCCESS;
    }

    /** Zieht den Schalter (auch für Tests und Vorführungen). */
    public static SecretMechanisms.Result pull(ServerLevel level, BlockPos pos, BlockState state, @Nullable ServerPlayer player) {
        if (!(state.getBlock() instanceof SecretSwitchBlock block) || state.getValue(PULLED)) {
            return SecretMechanisms.Result.NOTHING;
        }
        level.setBlock(pos, state.setValue(PULLED, true), Block.UPDATE_ALL);
        level.scheduleTick(pos, block, PULL_TICKS);
        block.pullSound(level, pos, true);
        level.gameEvent(player, GameEvent.BLOCK_ACTIVATE, pos);
        SecretMechanisms.Result result = SecretMechanisms.trigger(level, pos);
        if (result == SecretMechanisms.Result.OPENED && player != null) {
            io.github.sirschrolli.kingdomsatwar.advancement.Achievements.grant(player, "adventure/secret_passage");
        }
        return result;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(PULLED)) {
            level.setBlock(pos, state.setValue(PULLED, false), Block.UPDATE_ALL);
            this.pullSound(level, pos, false);
        }
    }

    /** Der Klang beim Ziehen und beim Zurückschnappen. */
    protected abstract void pullSound(ServerLevel level, BlockPos pos, boolean pulled);
}
