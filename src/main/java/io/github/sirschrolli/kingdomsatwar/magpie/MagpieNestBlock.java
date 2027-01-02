package io.github.sirschrolli.kingdomsatwar.magpie;

import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Ein Elsternnest (seit 2.0): zwei Eier, und daneben, was die Vögel gefunden haben. Was glänzt, darf man nehmen; nach ein paar Tagen liegt wieder etwas darin. */
public class MagpieNestBlock extends Block {
    /** Ob etwas zu holen ist. */
    public static final BooleanProperty FULL = BooleanProperty.create("full");
    private static final VoxelShape SHAPE = Block.box(1.0, 0.0, 1.0, 15.0, 6.5, 15.0);

    public MagpieNestBlock(BlockBehaviour.Properties properties) {
        super(properties.randomTicks());
        this.registerDefaultState(this.stateDefinition.any().setValue(FULL, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FULL);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!state.getValue(FULL)) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server && player instanceof ServerPlayer who) {
            server.setBlock(pos, state.setValue(FULL, false), Block.UPDATE_ALL);
            Coins.give(who, 2 + server.getRandom().nextInt(8));
            server.playSound(null, pos, ModSounds.RAVEN_FLAP.get(), SoundSource.NEUTRAL, 0.7f, 1.2f);
            server.playSound(null, pos, SoundEvents.ARMOR_EQUIP_GOLD.value(), SoundSource.PLAYERS, 0.6f, 1.4f);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(FULL) && random.nextInt(60) == 0) {
            level.setBlock(pos, state.setValue(FULL, true), Block.UPDATE_CLIENTS);
        }
    }
}
