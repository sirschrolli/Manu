package io.github.sirschrolli.kingdomsatwar.trade;

import io.github.sirschrolli.kingdomsatwar.registry.Trade;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Der Kartentisch (seit 2.3.1): ein schwerer Tisch aus dunkler Eiche, darauf eine große Landkarte, Zirkel, Tintenfass mit Feder,
 * ein Kompass und gerollte Karten. Wer ihn aufstellt, dem gehört er. Im Fenster liegt die Karte der Gegend – gut 8000 Blöcke weit, mit
 * allen Dörfern ringsum –, und von hier schickt man Handelskarawanen in die Dörfer (siehe {@link MapTableBlockEntity}). Solange
 * eine unterwegs ist, lässt sich der Tisch nicht abbauen.
 */
public class MapTableBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    /** Platte und vier Beine (die Dinge auf der Platte sind flach genug, um darüber hinwegzusehen). */
    private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 12, 0, 16, 15.5, 16), Block.box(1, 0, 1, 4, 12, 4), Block.box(12, 0, 1, 15, 12, 4),
            Block.box(1, 0, 12, 4, 12, 15), Block.box(12, 0, 12, 15, 12, 15));

    public MapTableBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    /** Die Seite mit Tintenfass und Kompass zeigt zum Spieler. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        if (!level.isClientSide() && by instanceof Player player && level.getBlockEntity(pos) instanceof MapTableBlockEntity table) {
            table.setOwner(player);
        }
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
        return SHAPE;
    }

    /** Ist die Karawane unterwegs, hält der Tisch (sie fände sonst nicht zurück). */
    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof MapTableBlockEntity table && table.away()) {
            return 0.0f;
        }
        return super.getDestroyProgress(state, player, level, pos);
    }

    @Override
    protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof MapTableBlockEntity table && table.away() && !player.isCreative()) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.map_table.anchored").withStyle(ChatFormatting.GOLD));
        }
        super.attack(state, level, pos, player);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MapTableBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != Trade.MAP_TABLE_ENTITY.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> {
            if (lvl instanceof ServerLevel server && be instanceof MapTableBlockEntity table) {
                table.serverTick(server);
            }
        };
    }

    /** Rechtsklick: Der Besitzer beugt sich über die Karte; andere erfahren, wem der Tisch gehört. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(level.getBlockEntity(pos) instanceof MapTableBlockEntity table)) {
            return InteractionResult.PASS;
        }
        if (!table.mayOpen(player)) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.map_table.foreign", table.ownerName())
                    .withStyle(ChatFormatting.GOLD));
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer server) {
            table.claimIfUnowned(server);
            server.openMenu(table);
            table.opened(server);
            level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.9f, 0.9f);
        }
        return InteractionResult.SUCCESS;
    }
}
