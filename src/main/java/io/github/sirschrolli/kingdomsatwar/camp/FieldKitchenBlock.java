package io.github.sirschrolli.kingdomsatwar.camp;

import io.github.sirschrolli.kingdomsatwar.economy.town.TownFood;
import io.github.sirschrolli.kingdomsatwar.registry.Camps;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.UseRemainder;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Die Feldküche (seit 3.0.6): ein eiserner Kessel am Galgen über einem kleinen Feuer. Was man an Essen hineingibt (ein Stück, mit
 * Schleichen den ganzen Stapel), kocht zu Eintopf – gezählt wird wie im Lager der Siedlung nach Nährwert, höchstens
 * {@value FieldKitchenBlockEntity#CAPACITY} (gut fünfzig Mahlzeiten). Mit einer Schüssel schöpft man sich einen Feldeintopf;
 * Soldaten in der Nähe essen morgens hier warm statt aus ihrem Gepäck ({@link Camp}).
 */
public class FieldKitchenBlock extends HorizontalDirectionalBlock implements EntityBlock {
    /** Ist Eintopf im Kessel (mindestens eine Mahlzeit)? */
    public static final BooleanProperty STEW = BooleanProperty.create("stew");
    /** Die Form mit dem Galgen quer (von West nach Ost): zwei Astgabeln, der Querbalken, der Kessel über dem Feuer im Steinkreis. */
    private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Shapes.or(
            Block.box(0.5, 0, 6.25, 2.5, 16, 9.75), Block.box(13.5, 0, 6.25, 15.5, 16, 9.75), Block.box(0.5, 14, 7.25, 15.5, 15.5, 8.75),
            Block.box(1.25, 0, 1.25, 14.75, 3.75, 14.75), Block.box(3, 3.75, 3, 13, 12.25, 13)));

    public FieldKitchenBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(STEW, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, STEW);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FieldKitchenBlockEntity(pos, state);
    }

    /** Essen hinein (mit Schleichen der ganze Stapel) – oder mit einer Schüssel einen Feldeintopf heraus. */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hitResult) {
        if (!(level.getBlockEntity(pos) instanceof FieldKitchenBlockEntity kitchen)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (stack.is(Items.BOWL)) {
            if (level instanceof ServerLevel server) {
                if (!kitchen.takeMeal()) {
                    player.sendOverlayMessage(Component.translatable("camp.kingdomsatwar.kitchen.empty").withStyle(ChatFormatting.RED));
                    return InteractionResult.SUCCESS_SERVER;
                }
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Camps.FIELD_STEW.get())));
                server.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.8f, 0.8f);
                player.sendOverlayMessage(stock(kitchen));
            }
            return InteractionResult.SUCCESS;
        }
        int nutrition = TownFood.nutrition(stack);
        if (nutrition <= 0 || stack.is(Camps.FIELD_STEW.get())) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (level instanceof ServerLevel server) {
            int taken = kitchen.add(nutrition, player.isShiftKeyDown() ? stack.getCount() : 1);
            if (taken <= 0) {
                player.sendOverlayMessage(Component.translatable("camp.kingdomsatwar.kitchen.full").withStyle(ChatFormatting.GOLD));
                return InteractionResult.SUCCESS_SERVER;
            }
            // Schüsseln (und was sonst vom Essen übrig bleibt) bekommt man zurück
            UseRemainder remainder = stack.get(DataComponents.USE_REMAINDER);
            ItemStack rest = remainder == null ? ItemStack.EMPTY : remainder.convertInto().create();
            if (!player.hasInfiniteMaterials()) {
                stack.shrink(taken);
                for (int i = 0; i < taken && !rest.isEmpty(); i++) {
                    player.getInventory().placeItemBackInInventory(rest.copy(), Prediction.SERVER_ONLY);
                }
            }
            server.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.5f, 1.3f);
            server.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.75, pos.getZ() + 0.5, 6, 0.15, 0.05, 0.15, 0.05);
            player.sendOverlayMessage(stock(kitchen));
        }
        return InteractionResult.SUCCESS;
    }

    /** Ohne etwas in der Hand: wie viel Eintopf im Kessel ist. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof FieldKitchenBlockEntity kitchen) {
            player.sendOverlayMessage(stock(kitchen));
        }
        return InteractionResult.SUCCESS;
    }

    private static Component stock(FieldKitchenBlockEntity kitchen) {
        int meals = kitchen.meals();
        return meals <= 0 ? Component.translatable("camp.kingdomsatwar.kitchen.empty").withStyle(ChatFormatting.RED)
                : Component.translatable("camp.kingdomsatwar.kitchen.stock", meals).withStyle(ChatFormatting.GOLD);
    }

    /** Das Feuer knistert, Rauch steigt auf; ist Eintopf im Kessel, dampft er und blubbert. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        double x = pos.getX() + 0.5;
        double y = pos.getY();
        double z = pos.getZ() + 0.5;
        if (random.nextInt(10) == 0) {
            level.playLocalSound(x, y + 0.3, z, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.5f + random.nextFloat() * 0.5f,
                    random.nextFloat() * 0.7f + 0.6f, false);
        }
        if (random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.SMALL_FLAME, x + (random.nextDouble() - 0.5) * 0.4, y + 0.2, z + (random.nextDouble() - 0.5) * 0.4,
                    0.0, 0.01, 0.0);
        }
        if (random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.SMOKE, x + (random.nextDouble() - 0.5) * 0.5, y + 0.35, z + (random.nextDouble() - 0.5) * 0.5,
                    0.0, 0.03, 0.0);
        }
        if (state.getValue(STEW)) {
            if (random.nextInt(2) == 0) {
                level.addParticle(ParticleTypes.WHITE_SMOKE, x + (random.nextDouble() - 0.5) * 0.3, y + 0.75, z + (random.nextDouble() - 0.5) * 0.3,
                        0.0, 0.02, 0.0);
            }
            if (random.nextInt(40) == 0) {
                level.playLocalSound(x, y + 0.7, z, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.BLOCKS, 0.4f, 0.7f + random.nextFloat() * 0.3f,
                        false);
            }
        }
    }
}
