package io.github.sirschrolli.kingdomsatwar.kitchen;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Die Spüle (2.0): ein Steinbecken mit Handpumpe. Eimer und Flaschen füllt man daran, so oft man will, und die Kochstellen der Küche holen sich von hier das Wasser für den
 * Teig ({@link Larder}).
 */
public class SinkBlock extends Block implements Larder.Cupboard {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Shapes.or(Block.box(0, 0, 0, 16, 16, 16), Block.box(6, 16, 12.6, 10, 23.4, 15.8)));

    public SinkBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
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
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack filled = stack.is(Items.BUCKET) ? new ItemStack(Items.WATER_BUCKET) : stack.is(Items.GLASS_BOTTLE) ? PotionContents.createItemStack(Items.POTION, Potions.WATER) : ItemStack.EMPTY;
        if (filled.isEmpty()) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!level.isClientSide()) {
            player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, filled));
            this.pump(level, pos, stack.is(Items.BUCKET) || filled.is(Items.WATER_BUCKET));
        }
        return InteractionResult.SUCCESS;
    }

    /** Ohne etwas in der Hand: Man wäscht sich – es plätschert, und wer brennt, ist gelöscht. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            player.clearFire();
            this.pump(level, pos, false);
        }
        return InteractionResult.SUCCESS;
    }

    private void pump(Level level, BlockPos pos, boolean bucket) {
        level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.4f, 0.6f);
        level.playSound(null, pos, bucket ? SoundEvents.BUCKET_FILL : SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.8f, 1.0f);
        if (level instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.92, pos.getZ() + 0.5, 10, 0.2, 0.02, 0.2, 0.0);
        }
    }

    /** Ab und zu fällt ein Tropfen aus dem Hahn. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(12) == 0) {
            Direction facing = state.getValue(FACING);
            level.addParticle(ParticleTypes.FALLING_WATER, pos.getX() + 0.5 - facing.getStepX() * 0.1, pos.getY() + 1.12, pos.getZ() + 0.5 - facing.getStepZ() * 0.1, 0.0, 0.0, 0.0);
        }
    }

    /** Eine Wasserflasche ist eine Wasserflasche (für die Tests). */
    static boolean water(ItemStack stack) {
        return stack.is(Items.WATER_BUCKET) || stack.is(Items.POTION) && stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER);
    }
}
