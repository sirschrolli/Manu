package io.github.sirschrolli.kingdomsatwar.war.honour;

import io.github.sirschrolli.kingdomsatwar.registry.Honour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * Eine Tafel des Ehrenmals (seit 2.0, Teil 10): Stein mit einer Bronzeplatte, in die die Namen der Gefallenen geschlagen sind. Die erste trägt die Überschrift, jede weitere führt die Liste
 * fort. Ein Klick öffnet das Buch der Gefallenen, mit einer Blume in der Hand legt man sie davor nieder.
 */
public class MemorialTabletBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Die wievielte Tafel (0: die mit der Überschrift). */
    public static final int PAGES = 16;
    public static final IntegerProperty PAGE = IntegerProperty.create("page", 0, PAGES - 1);

    public MemorialTabletBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PAGE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PAGE);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    /** Von Hand gesetzt führt sie die Tafeln in der Nähe fort. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        boolean[] taken = new boolean[PAGES];
        for (BlockPos pos : BlockPos.betweenClosed(context.getClickedPos().offset(-6, -4, -6), context.getClickedPos().offset(6, 4, 6))) {
            BlockState other = context.getLevel().getBlockState(pos);
            if (other.is(this)) {
                taken[other.getValue(PAGE)] = true;
            }
        }
        int page = 0;
        while (page < PAGES - 1 && taken[page]) {
            page++;
        }
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()).setValue(PAGE, page);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof Player player && level.getBlockEntity(pos) instanceof MemorialTabletBlockEntity tablet) {
            tablet.belongsTo(player.getUUID());
        }
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MemorialTabletBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level instanceof ServerLevel server ? createTickerHelper(type, Honour.MEMORIAL_TABLET_ENTITY.get(), (l, pos, s, tablet) -> tablet.tick(server)) : null;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(stack.getItem() instanceof BlockItem item) || !item.getBlock().defaultBlockState().is(BlockTags.FLOWERS)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof MemorialTabletBlockEntity tablet) {
            tablet.flower(server, stack);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof MemorialTabletBlockEntity tablet) {
            tablet.open(server);
        }
        return InteractionResult.SUCCESS;
    }
}
