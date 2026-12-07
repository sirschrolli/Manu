package io.github.sirschrolli.kingdomsatwar.block.dungeon;

import io.github.sirschrolli.kingdomsatwar.item.CoinItem;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Der Wunschbrunnen (seit 3.3.1): das Becken in der Mitte eines Brunnens, tiefes Wasser, auf dem Grund glänzen Münzen. Wer eine Münze
 * hineinwirft (mit der Münze in der Hand benutzen), dem erfüllt er vielleicht einen Wunsch: ein Segen, Heilung, ein Geschenk – oder
 * nichts, und selten zürnt er. Je wertvoller die Münze, desto besser die Aussichten. Drei Wünsche, dann ist er versiegt.
 */
public class WishingWellBlock extends Block {
    /** Wie viele Wünsche der Brunnen noch erfüllt. */
    public static final IntegerProperty WISHES = IntegerProperty.create("wishes", 0, 3);

    private static final VoxelShape SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 11.0, 16.0);

    /** Was ein Wunsch bringt. */
    public enum Wish {
        /** Keine Münze, oder der Brunnen ist versiegt. */
        NONE,
        /** Die Münze versinkt – nichts geschieht. */
        NOTHING,
        /** Ein Segen: Regeneration, Schnelligkeit, Glück, Nachtsicht oder Absorption. */
        BLESSING,
        /** Volle Gesundheit und satt. */
        HEALING,
        /** Ein Geschenk: zwei Münzen derselben Art und ein Edelstein. */
        GIFT,
        /** Der Brunnen zürnt: ein Ertrunkener steigt herauf. */
        WRATH
    }

    public WishingWellBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(WISHES, 3));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WISHES);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (!(stack.getItem() instanceof CoinItem)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (level instanceof ServerLevel server && player instanceof ServerPlayer user) {
            wish(server, pos, state, user, stack, server.getRandom());
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer user) {
            user.sendOverlayMessage(Component.translatable(state.getValue(WISHES) > 0 ? "message.kingdomsatwar.dungeon.well_hint"
                    : "message.kingdomsatwar.dungeon.well_dry").withStyle(ChatFormatting.GRAY));
        }
        return InteractionResult.SUCCESS;
    }

    /** Wie viel eine Münze den Aussichten hinzufügt: Bronze nichts, Silber etwas, Gold mehr. */
    static int bonus(ItemStack coin) {
        return coin.is(ModItems.GOLD_COIN.get()) ? 20 : coin.is(ModItems.SILVER_COIN.get()) ? 10 : 0;
    }

    /** Ein Wunsch mit einer Münze: Der Brunnen nimmt sie und würfelt (Zufall {@code random}). Gibt zurück, was geschah. */
    public static Wish wish(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player, ItemStack coin, RandomSource random) {
        int wishes = state.getValue(WISHES);
        if (wishes <= 0) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon.well_dry").withStyle(ChatFormatting.GRAY));
            return Wish.NONE;
        }
        if (!(coin.getItem() instanceof CoinItem)) {
            return Wish.NONE;
        }
        Item kind = coin.getItem();
        int roll = random.nextInt(100) + bonus(coin);
        if (!player.getAbilities().instabuild) {
            coin.shrink(1);
        }
        level.setBlock(pos, state.setValue(WISHES, wishes - 1), Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.6f, 1.4f);
        level.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.75, pos.getZ() + 0.5, 20, 0.25, 0.05, 0.25, 0.1);
        Wish wish = roll < 8 ? Wish.WRATH : roll < 38 ? Wish.NOTHING : roll < 63 ? Wish.BLESSING : roll < 85 ? Wish.HEALING : Wish.GIFT;
        switch (wish) {
            case WRATH -> {
                Mob mob = io.github.sirschrolli.kingdomsatwar.registry.ModEntities.DROWNED.get().create(level, EntitySpawnReason.MOB_SUMMONED);
                if (mob != null) {
                    mob.snapTo(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, random.nextFloat() * 360.0f, 0.0f);
                    mob.setTarget(player);
                    level.addFreshEntity(mob);
                }
                level.playSound(null, pos, SoundEvents.DROWNED_AMBIENT_WATER, SoundSource.HOSTILE, 1.0f, 0.7f);
            }
            case BLESSING -> {
                MobEffectInstance[] blessings = {new MobEffectInstance(MobEffects.REGENERATION, 20 * 30, 0),
                        new MobEffectInstance(MobEffects.SPEED, 20 * 120, 0), new MobEffectInstance(MobEffects.LUCK, 20 * 300, 0),
                        new MobEffectInstance(MobEffects.NIGHT_VISION, 20 * 180, 0), new MobEffectInstance(MobEffects.ABSORPTION, 20 * 120, 1)};
                player.addEffect(blessings[random.nextInt(blessings.length)]);
                level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0f, 1.2f);
            }
            case HEALING -> {
                player.setHealth(player.getMaxHealth());
                player.getFoodData().eat(20, 1.0f);
                level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.0f, 1.0f);
                level.sendParticles(ParticleTypes.HEART, player.getX(), player.getY() + 1.6, player.getZ(), 5, 0.4, 0.3, 0.4, 0.0);
            }
            case GIFT -> {
                give(player, new ItemStack(kind, 2));
                give(player, new ItemStack(roll >= 110 ? Items.DIAMOND : random.nextBoolean() ? Items.EMERALD : Items.GOLD_INGOT));
                level.playSound(null, pos, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 1.0f, 1.3f);
            }
            default -> level.playSound(null, pos, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.BLOCKS, 0.8f, 0.8f);
        }
        String key = switch (wish) {
            case WRATH -> "message.kingdomsatwar.dungeon.well_wrath";
            case BLESSING -> "message.kingdomsatwar.dungeon.well_blessing";
            case HEALING -> "message.kingdomsatwar.dungeon.well_healing";
            case GIFT -> "message.kingdomsatwar.dungeon.well_gift";
            default -> "message.kingdomsatwar.dungeon.well_nothing";
        };
        player.sendOverlayMessage(Component.translatable(key).withStyle(wish == Wish.WRATH ? ChatFormatting.DARK_AQUA : ChatFormatting.AQUA));
        return wish;
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.spawnAtLocation((ServerLevel) player.level(), stack);
        }
    }

    /** Solange er Wünsche erfüllt, steigen Bläschen auf. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(WISHES) > 0 && random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.BUBBLE_POP, pos.getX() + 0.2 + random.nextDouble() * 0.6, pos.getY() + 0.7,
                    pos.getZ() + 0.2 + random.nextDouble() * 0.6, 0.0, 0.01, 0.0);
        }
    }
}
