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
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Der Marktstand (seit 2.3): eine Theke mit Tuch, Kisten und Fass, darüber auf vier Pfosten eine gestreifte Markise – zwei
 * Blöcke hoch. Wer ihn aufstellt, dem gehört er: In die Auslage (neun Plätze) legt er Waren, und solange es Tag ist und
 * Dorfbewohner oder Bürger in der Nähe sind, kommt dann und wann einer vorbei und kauft einen Posten (siehe
 * {@link MarketStallBlockEntity}). Mit Farbstoff färbt man die Markise um.
 */
public class MarketStallBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    public static final EnumProperty<DyeColor> COLOR = EnumProperty.create("color", DyeColor.class);

    /** Die Theke unten: der ganze Block bis zur Tischplatte (die Kisten dahinter reichen nicht höher). */
    private static final VoxelShape COUNTER = Block.box(0, 0, 0, 16, 12.5, 16);
    /** Oben die Markise und die vier Pfosten (Blick nach Norden; gedreht nach {@link #FACING}). */
    private static final VoxelShape[] CANOPY = new VoxelShape[4];

    static {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VoxelShape posts = Shapes.or(rotated(facing, 0.5, 0, 0.5, 2, 9, 2), rotated(facing, 14, 0, 0.5, 15.5, 9, 2),
                    rotated(facing, 0.5, 0, 14, 2, 14, 15.5), rotated(facing, 14, 0, 14, 15.5, 14, 15.5));
            CANOPY[facing.get2DDataValue()] = Shapes.or(posts, rotated(facing, 0, 8, 0, 16, 12, 6), rotated(facing, 0, 10, 6, 16, 14, 11),
                    rotated(facing, 0, 12, 11, 16, 16, 16));
        }
    }

    public MarketStallBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, DoubleBlockHalf.LOWER)
                .setValue(COLOR, DyeColor.RED));
    }

    /** Ein Quader im Blick nach Norden, gedreht nach {@code facing}. */
    private static VoxelShape rotated(Direction facing, double x1, double y1, double z1, double x2, double y2, double z2) {
        return switch (facing) {
            case SOUTH -> Block.box(16 - x2, y1, 16 - z2, 16 - x1, y2, 16 - z1);
            case EAST -> Block.box(16 - z2, y1, x1, 16 - z1, y2, x2);
            case WEST -> Block.box(z1, y1, 16 - x2, z2, y2, 16 - x1);
            default -> Block.box(x1, y1, z1, x2, y2, z2);
        };
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALF, COLOR);
    }

    // =====================================================================================
    // Aufstellen, zwei Hälften, Abbauen
    // =====================================================================================

    /** Die Vorderseite (wo die Kunden stehen) zeigt zum Spieler; darüber muss Platz für die Markise sein. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        Level level = context.getLevel();
        if (pos.getY() >= level.getMaxY() || !level.getBlockState(pos.above()).canBeReplaced(context)) {
            return null;
        }
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
        if (!level.isClientSide() && by instanceof Player player && level.getBlockEntity(pos) instanceof MarketStallBlockEntity stall) {
            stall.setOwner(player);
        }
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        DoubleBlockHalf half = state.getValue(HALF);
        if (direction.getAxis() == Direction.Axis.Y && (half == DoubleBlockHalf.LOWER) == (direction == Direction.UP)) {
            // die andere Hälfte fehlt: dann auch diese fort; ihre Farbe und Richtung folgen der anderen
            if (!neighbourState.is(this) || neighbourState.getValue(HALF) == half) {
                return Blocks.AIR.defaultBlockState();
            }
            return state.setValue(FACING, neighbourState.getValue(FACING)).setValue(COLOR, neighbourState.getValue(COLOR));
        }
        if (half == DoubleBlockHalf.LOWER && direction == Direction.DOWN && !state.canSurvive(level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbourState, random);
    }

    /** Im Kreativmodus fällt beim Abbau der oberen Hälfte nichts heraus (wie bei Türen). */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && player.preventsBlockDrops() && state.getValue(HALF) == DoubleBlockHalf.UPPER) {
            BlockPos below = pos.below();
            BlockState lower = level.getBlockState(below);
            if (lower.is(this) && lower.getValue(HALF) == DoubleBlockHalf.LOWER) {
                if (level.getBlockEntity(below) instanceof MarketStallBlockEntity stall) {
                    stall.clearContent();
                }
                level.setBlock(below, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                level.levelEvent(player, 2001, below, Block.getId(lower));
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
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
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? COUNTER : CANOPY[state.getValue(FACING).get2DDataValue()];
    }

    // =====================================================================================
    // Inhalt
    // =====================================================================================

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new MarketStallBlockEntity(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != Trade.MARKET_STALL_ENTITY.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> {
            if (lvl instanceof ServerLevel server && be instanceof MarketStallBlockEntity stall) {
                stall.serverTick(server);
            }
        };
    }

    /** Der Inhalt liegt in der unteren Hälfte (die obere ist nur die Markise). */
    public static BlockPos lower(BlockState state, BlockPos pos) {
        return state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
    }

    /** Mit Farbstoff in der Hand: die Markise umfärben (beide Hälften). */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        DyeColor color = stack.getItem() instanceof DyeItem ? stack.get(net.minecraft.core.component.DataComponents.DYE) : null;
        if (color == null || state.getValue(COLOR) == color) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!level.isClientSide()) {
            BlockPos lower = lower(state, pos);
            BlockState lowerState = level.getBlockState(lower);
            level.setBlock(lower, lowerState.setValue(COLOR, color), Block.UPDATE_ALL);
            BlockState upperState = level.getBlockState(lower.above());
            if (upperState.is(this)) {
                level.setBlock(lower.above(), upperState.setValue(COLOR, color), Block.UPDATE_ALL);
            }
            level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1.0f, 1.0f);
            stack.consume(1, player);
        }
        return InteractionResult.SUCCESS;
    }

    /** Rechtsklick: der Besitzer öffnet seinen Stand; andere erfahren, wem er gehört. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(level.getBlockEntity(lower(state, pos)) instanceof MarketStallBlockEntity stall)) {
            return InteractionResult.PASS;
        }
        if (!stall.mayOpen(player)) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.market_stall.foreign", stall.ownerName())
                    .withStyle(ChatFormatting.GOLD));
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer server) {
            stall.claimIfUnowned(server);
            server.openMenu(stall);
            level.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.7f, 1.1f);
        }
        return InteractionResult.SUCCESS;
    }
}
