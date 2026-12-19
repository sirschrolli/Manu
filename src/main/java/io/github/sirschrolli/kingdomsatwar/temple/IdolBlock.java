package io.github.sirschrolli.kingdomsatwar.temple;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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

/**
 * Das goldene Idol (seit 3.3.0): eine kleine goldene Gestalt mit Lapisaugen und einem Rubin auf der Brust, die auf dem Altar der
 * Schatzkammer steht. Wer sie nimmt (ein Zug genügt), hält sie in der Hand – und der Tempel erwacht ({@link TempleTraps#idolTaken}):
 * Das Tor hinter einem schließt sich, ein Felsen bricht aus der Wand. Selbst aufgestellt ist es nur Zierde ({@link #ARMED} aus).
 */
public class IdolBlock extends HorizontalDirectionalBlock {
    /** Steht es noch an seinem Platz im Tempel (dann weckt es ihn)? */
    public static final BooleanProperty ARMED = BooleanProperty.create("armed");
    private static final VoxelShape SHAPE = Block.box(4.0, 0.0, 4.0, 12.0, 13.0, 12.0);

    public IdolBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ARMED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ARMED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server) {
            server.removeBlock(pos, false);
            ItemStack idol = new ItemStack(this);
            if (!player.getInventory().add(idol)) {
                Block.popResource(server, pos, idol);
            }
            server.playSound(null, pos, SoundEvents.ARMOR_EQUIP_GOLD.value(), SoundSource.BLOCKS, 0.8f, 0.8f);
            if (state.getValue(ARMED)) {
                TempleTraps.idolTaken(server, pos, player);
                if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
                    io.github.sirschrolli.kingdomsatwar.advancement.Achievements.grant(serverPlayer, "adventure/golden_idol");
                }
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel server && state.getValue(ARMED)) {
            TempleTraps.idolTaken(server, pos, player);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }
}
