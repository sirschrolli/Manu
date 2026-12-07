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
 * hineinwirft (mit der Münze in der Hand benutzen), den segnet er oder verflucht ihn – halb und halb (seit 3.3.2): ein Segen (ein guter
 * Trank, volle Gesundheit oder ein Geschenk) oder ein Fluch (Schwäche, Langsamkeit, Gift, Hunger, Finsternis – oder sein Zorn: ein
 * Ertrunkener steigt herauf). Die Münze ändert nichts an den Aussichten, nur macht eine wertvollere den Segen stärker. Drei Wünsche,
 * dann ist er versiegt.
 */
public class WishingWellBlock extends Block {
    /** Wie viele Wünsche der Brunnen noch erfüllt. */
    public static final IntegerProperty WISHES = IntegerProperty.create("wishes", 0, 3);

    private static final VoxelShape SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 11.0, 16.0);

    /** Was ein Wunsch bringt. */
    public enum Wish {
        /** Keine Münze, oder der Brunnen ist versiegt. */
        NONE,
        /** Ein Segen: Regeneration, Schnelligkeit, Glück, Nachtsicht, Absorption oder Stärke. */
        BLESSING,
        /** Volle Gesundheit und satt. */
        HEALING,
        /** Ein Geschenk: zwei Münzen derselben Art und ein Edelstein. */
        GIFT,
        /** Ein Fluch: Schwäche, Langsamkeit, Gift, Hunger oder Finsternis. */
        CURSE,
        /** Der Brunnen zürnt: ein Ertrunkener steigt herauf. */
        WRATH;

        /** Ist es ein Segen (sonst ein Fluch)? */
        public boolean good() {
            return this == BLESSING || this == HEALING || this == GIFT;
        }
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

    /** Wie viel stärker eine Münze den Segen macht: Bronze gar nicht, Silber etwas (länger), Gold mehr (auch eine Stufe höher). */
    static int worth(ItemStack coin) {
        return coin.is(ModItems.GOLD_COIN.get()) ? 2 : coin.is(ModItems.SILVER_COIN.get()) ? 1 : 0;
    }

    /** Ein Wunsch mit einer Münze: Der Brunnen nimmt sie – und segnet oder verflucht, halb und halb. Gibt zurück, was geschah. */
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
        int worth = worth(coin);
        if (!player.getAbilities().instabuild) {
            coin.shrink(1);
        }
        level.setBlock(pos, state.setValue(WISHES, wishes - 1), Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.6f, 1.4f);
        level.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.75, pos.getZ() + 0.5, 20, 0.25, 0.05, 0.25, 0.1);
        // halb und halb: Segen (Trank, Heilung, Geschenk) oder Fluch (ein böser Trank, selten sein Zorn)
        Wish wish;
        if (random.nextBoolean()) {
            int k = random.nextInt(3);
            wish = k == 0 ? Wish.BLESSING : k == 1 ? Wish.HEALING : Wish.GIFT;
        } else {
            wish = random.nextInt(4) == 0 ? Wish.WRATH : Wish.CURSE;
        }
        float longer = 1.0f + 0.5f * worth;
        int stronger = worth >= 2 ? 1 : 0;
        switch (wish) {
            case CURSE -> {
                MobEffectInstance[] curses = {new MobEffectInstance(MobEffects.WEAKNESS, 20 * 60, 0),
                        new MobEffectInstance(MobEffects.SLOWNESS, 20 * 45, 1), new MobEffectInstance(MobEffects.POISON, 20 * 8, 0),
                        new MobEffectInstance(MobEffects.HUNGER, 20 * 30, 1), new MobEffectInstance(MobEffects.DARKNESS, 20 * 20, 0)};
                player.addEffect(curses[random.nextInt(curses.length)]);
                level.playSound(null, pos, SoundEvents.WITCH_CELEBRATE, SoundSource.BLOCKS, 0.8f, 0.8f);
                level.sendParticles(ParticleTypes.SQUID_INK, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 12, 0.3, 0.1, 0.3, 0.02);
            }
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
                MobEffectInstance[] blessings = {new MobEffectInstance(MobEffects.REGENERATION, (int) (20 * 30 * longer), stronger),
                        new MobEffectInstance(MobEffects.SPEED, (int) (20 * 120 * longer), stronger),
                        new MobEffectInstance(MobEffects.LUCK, (int) (20 * 300 * longer), stronger),
                        new MobEffectInstance(MobEffects.NIGHT_VISION, (int) (20 * 180 * longer), 0),
                        new MobEffectInstance(MobEffects.ABSORPTION, (int) (20 * 120 * longer), 1 + stronger),
                        new MobEffectInstance(MobEffects.STRENGTH, (int) (20 * 90 * longer), stronger)};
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
                give(player, new ItemStack(worth >= 2 && random.nextInt(3) == 0 ? Items.DIAMOND : random.nextBoolean() ? Items.EMERALD
                        : Items.GOLD_INGOT));
                level.playSound(null, pos, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 1.0f, 1.3f);
            }
            default -> { }
        }
        String key = switch (wish) {
            case WRATH -> "message.kingdomsatwar.dungeon.well_wrath";
            case CURSE -> "message.kingdomsatwar.dungeon.well_curse";
            case BLESSING -> "message.kingdomsatwar.dungeon.well_blessing";
            case HEALING -> "message.kingdomsatwar.dungeon.well_healing";
            default -> "message.kingdomsatwar.dungeon.well_gift";
        };
        player.sendOverlayMessage(Component.translatable(key).withStyle(wish.good() ? ChatFormatting.AQUA : ChatFormatting.DARK_PURPLE));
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
