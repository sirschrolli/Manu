package io.github.sirschrolli.kingdomsatwar.block.dungeon;

import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Der Opferaltar (seit 3.3.1): ein schwerer Altar aus dunklem Stein, in der Mulde obenauf Blut. Wer mit leerer Hand davortritt, gibt drei
 * Herzen (ein Blutopfer); wer Gold, einen Smaragd oder eine Goldmünze darbringt, gibt das; ein Diamant, Netherit oder ein Herzkristall ist
 * ein großes Opfer. Der Altar nimmt einmal und gibt dafür einen Segen für drei Minuten – Stärke und Widerstand (beim großen Opfer mehr);
 * danach ist die Mulde trocken.
 */
public class SacrificeAltarBlock extends Block {
    /** Ist noch Blut in der Mulde (dann nimmt der Altar ein Opfer)? */
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    /** Was ein Blutopfer kostet (drei Herzen). */
    public static final float BLOOD = 6.0f;
    /** Wie lange der Segen hält (drei Minuten). */
    public static final int BLESSING = 20 * 180;

    private static final VoxelShape SHAPE = Shapes.or(Block.box(1.0, 0.0, 1.0, 15.0, 10.0, 15.0), Block.box(0.0, 10.0, 0.0, 16.0, 13.0, 16.0));
    private static final DustParticleOptions RED = new DustParticleOptions(0x9A0A1E, 1.2f);

    /** Was ein Opfer wert ist. */
    public enum Offer {
        /** Kein Opfer (der Gegenstand taugt nicht). */
        NONE,
        /** Drei Herzen. */
        BLOOD,
        /** Gold, ein Smaragd, eine Goldmünze. */
        GOLD,
        /** Ein Diamant, Netherit, ein Herzkristall. */
        GREAT
    }

    public SacrificeAltarBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(LIT, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** Was dieser Gegenstand als Opfer wert ist (leere Hand: ein Blutopfer). */
    public static Offer value(ItemStack stack) {
        if (stack.isEmpty()) {
            return Offer.BLOOD;
        }
        if (stack.is(Items.DIAMOND) || stack.is(Items.NETHERITE_INGOT) || stack.is(Items.NETHERITE_SCRAP) || stack.is(ModItems.HEART_CRYSTAL.get())) {
            return Offer.GREAT;
        }
        if (stack.is(Items.GOLD_INGOT) || stack.is(Items.EMERALD) || stack.is(ModItems.GOLD_COIN.get())) {
            return Offer.GOLD;
        }
        return Offer.NONE;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (value(stack) == Offer.NONE) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (level instanceof ServerLevel server && player instanceof ServerPlayer user) {
            offer(server, pos, state, user, stack);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server && player instanceof ServerPlayer user) {
            offer(server, pos, state, user, ItemStack.EMPTY);
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * Ein Opfer: Nimmt der Altar es an (noch Blut in der Mulde, das Opfer taugt, beim Blutopfer mehr als drei Herzen übrig), kostet es den
     * Gegenstand oder die drei Herzen, und der Segen kommt. Gibt zurück, was angenommen wurde ({@link Offer#NONE}: nichts).
     */
    public static Offer offer(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player, ItemStack stack) {
        if (!state.getValue(LIT)) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon.altar_spent").withStyle(ChatFormatting.GRAY));
            return Offer.NONE;
        }
        Offer offer = value(stack);
        if (offer == Offer.NONE) {
            return Offer.NONE;
        }
        if (offer == Offer.BLOOD) {
            if (player.getHealth() <= BLOOD + 1.0f) {
                player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon.altar_weak").withStyle(ChatFormatting.GRAY));
                return Offer.NONE;
            }
            player.hurtServer(level, level.damageSources().magic(), BLOOD);
        } else if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        boolean great = offer == Offer.GREAT;
        player.addEffect(new MobEffectInstance(MobEffects.STRENGTH, BLESSING, great ? 1 : 0));
        player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, BLESSING, 0));
        if (great) {
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 20 * 30, 0));
        }
        level.setBlock(pos, state.setValue(LIT, false), Block.UPDATE_ALL);
        player.sendOverlayMessage(Component.translatable(great ? "message.kingdomsatwar.dungeon.altar_great" : "message.kingdomsatwar.dungeon.altar_blessed")
                .withStyle(ChatFormatting.DARK_RED));
        level.playSound(null, pos, SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.BLOCKS, 0.8f, 0.7f);
        level.playSound(null, pos, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.7f, 0.6f);
        level.sendParticles(RED, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 40, 0.4, 0.5, 0.4, 0.0);
        level.sendParticles(ParticleTypes.SOUL, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 12, 0.3, 0.4, 0.3, 0.02);
        return offer;
    }

    /** Aus dem frischen Blut steigt ab und zu ein roter Hauch. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(LIT) && random.nextInt(4) == 0) {
            level.addParticle(RED, pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + 0.85, pos.getZ() + 0.3 + random.nextDouble() * 0.4,
                    0.0, 0.02, 0.0);
        }
    }
}
