package io.github.sirschrolli.kingdomsatwar.kitchen;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Das Küchenregal (2.0): zwei Bretter an der Wand. Mit Rechtsklick stellt man hin, was man in der Hand hat – genau dort, wohin man zeigt –, und mit leerer Hand nimmt man
 * es wieder herunter. Töpfe, Brote, Krüge und Gewürze stehen als kleine 3D-Dinge da ({@code client/kitchen/ShelfRenderer}).
 */
public class ShelfBlock extends Block implements EntityBlock, Larder.Cupboard {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Shapes.or(Block.box(0, 1.4, 9, 16, 3.4, 16), Block.box(0, 8.8, 9, 16, 10.8, 16),
            Block.box(0, 0, 14.6, 16, 15, 16)));

    public ShelfBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction side = context.getClickedFace();
        return this.defaultBlockState().setValue(FACING, side.getAxis().isHorizontal() ? side : context.getHorizontalDirection().getOpposite());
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
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ShelfBlockEntity(pos, state);
    }

    /** Der Platz, auf den gezeigt wird: unten 0 bis 2, oben 3 bis 5, jeweils von links nach rechts (von vorn gesehen). */
    public static int slot(BlockState state, BlockPos pos, Vec3 hit) {
        Direction right = state.getValue(FACING).getCounterClockWise();
        double x = hit.x - pos.getX() - 0.5;
        double z = hit.z - pos.getZ() - 0.5;
        double along = Math.clamp(0.5 + x * right.getStepX() + z * right.getStepZ(), 0.0, 0.999);
        return (int) (along * ShelfBlockEntity.COLUMNS) + (hit.y - pos.getY() > 0.53 ? ShelfBlockEntity.COLUMNS : 0);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty() || hand != InteractionHand.MAIN_HAND || !(level.getBlockEntity(pos) instanceof ShelfBlockEntity shelf)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        int slot = slot(state, pos, hit.getLocation());
        ItemStack there = shelf.getItem(slot);
        if (!level.isClientSide()) {
            if (there.isEmpty()) {
                shelf.setItem(slot, player.hasInfiniteMaterials() ? stack.copy() : stack.split(stack.getCount()));
            } else if (ItemStack.isSameItemSameComponents(there, stack) && there.getCount() < there.getMaxStackSize()) {
                int more = Math.min(stack.getCount(), there.getMaxStackSize() - there.getCount());
                shelf.setItem(slot, there.copyWithCount(there.getCount() + more));
                stack.consume(more, player);
            } else {
                // getauscht: was dastand, kommt in die Hand
                ItemStack mine = stack.copy();
                shelf.setItem(slot, mine);
                player.setItemInHand(hand, there.copy());
            }
            level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.8f, 0.9f);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof ShelfBlockEntity shelf)) {
            return InteractionResult.PASS;
        }
        int slot = slot(state, pos, hit.getLocation());
        if (shelf.getItem(slot).isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            ItemStack taken = shelf.removeItemNoUpdate(slot);
            if (player.getMainHandItem().isEmpty()) {
                player.setItemInHand(InteractionHand.MAIN_HAND, taken);
            } else {
                player.getInventory().placeItemBackInInventory(taken, net.minecraft.util.Prediction.SERVER_ONLY);
            }
            level.playSound(null, pos, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.8f, 0.9f);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return AbstractContainerMenu.getRedstoneSignalFromBlockEntity(level.getBlockEntity(pos));
    }
}
