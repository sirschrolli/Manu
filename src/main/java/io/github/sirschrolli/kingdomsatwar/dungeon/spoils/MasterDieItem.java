package io.github.sirschrolli.kingdomsatwar.dungeon.spoils;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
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
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Manuels Würfel (seit 3.2.8): der leuchtende Zwanzigseiter des Dungeon Masters – nur er lässt ihn fallen, und nur, wer einen Dungeon
 * auf die höchste Stufe gestellt und ihn am Ende besiegt hat. Wer ihn wirft (rechte Maustaste), dem fällt eine Zahl:
 * <ul>
 *     <li>1 – ein Patzer: kurz langsam und schwach;</li>
 *     <li>2 bis 9 – ein kleiner Segen (Tempo, Eile, Sprungkraft oder Nachtsicht);</li>
 *     <li>10 bis 19 – ein guter Segen (Stärke, Widerstand, Regeneration, schneller Schritt oder Absorption);</li>
 *     <li>20 – kritisch: Stärke II, Widerstand und Regeneration II.</li>
 * </ul>
 * Danach braucht er fünf Minuten, bis er wieder fällt.
 */
public class MasterDieItem extends Item {
    public static final int COOLDOWN = 6000;
    private static final DustParticleOptions VIOLET = new DustParticleOptions(0xB07CFF, 1.2f);
    private static final DustParticleOptions GOLD = new DustParticleOptions(0xFFD35A, 1.2f);

    public MasterDieItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server && player instanceof ServerPlayer serverPlayer) {
            roll(server, serverPlayer, 1 + server.getRandom().nextInt(20));
            player.getCooldowns().addCooldown(stack, COOLDOWN);
        }
        player.swing(hand, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
        return InteractionResult.SUCCESS;
    }

    /** Die Zahl {@code roll} (1–20) ist gefallen: was sie bringt. */
    public static void roll(ServerLevel level, ServerPlayer player, int roll) {
        RandomSource random = level.getRandom();
        for (int k = 0; k < 3; k++) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BONE_BLOCK_HIT, SoundSource.PLAYERS, 0.8f, 1.4f + k * 0.15f);
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 1.0f,
                0.5f + roll * 0.05f);
        Component effect;
        if (roll <= 1) {
            player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 200, 0));
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 0));
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 1.0f, 0.8f);
            level.sendParticles(ParticleTypes.SMOKE, player.getX(), player.getY(1.0), player.getZ(), 20, 0.3, 0.5, 0.3, 0.02);
            effect = Component.translatable("message.kingdomsatwar.master_die.fumble").withStyle(ChatFormatting.GRAY);
        } else if (roll >= 20) {
            player.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 600, 1));
            player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 600, 0));
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1));
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0f, 0.8f);
            level.sendParticles(GOLD, player.getX(), player.getY(1.0), player.getZ(), 50, 0.5, 0.8, 0.5, 0.05);
            level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY(1.0), player.getZ(), 30, 0.4, 0.6, 0.4, 0.3);
            effect = Component.translatable("message.kingdomsatwar.master_die.crit").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        } else {
            boolean good = roll >= 10;
            Holder<MobEffect> what;
            int ticks;
            int amp = 0;
            if (good) {
                int pick = random.nextInt(5);
                what = switch (pick) {
                    case 0 -> MobEffects.STRENGTH;
                    case 1 -> MobEffects.RESISTANCE;
                    case 2 -> MobEffects.REGENERATION;
                    case 3 -> MobEffects.SPEED;
                    default -> MobEffects.ABSORPTION;
                };
                ticks = what == MobEffects.REGENERATION ? 300 : 900;
                if (what == MobEffects.SPEED) {
                    amp = 1;
                }
            } else {
                int pick = random.nextInt(4);
                what = switch (pick) {
                    case 0 -> MobEffects.SPEED;
                    case 1 -> MobEffects.HASTE;
                    case 2 -> MobEffects.JUMP_BOOST;
                    default -> MobEffects.NIGHT_VISION;
                };
                ticks = what == MobEffects.NIGHT_VISION ? 2400 : 1200;
            }
            player.addEffect(new MobEffectInstance(what, ticks, amp));
            level.sendParticles(VIOLET, player.getX(), player.getY(1.0), player.getZ(), good ? 30 : 16, 0.4, 0.6, 0.4, 0.03);
            effect = Component.translatable(what.value().getDescriptionId()).withStyle(good ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.AQUA);
        }
        ChatFormatting color = roll == 20 ? ChatFormatting.GOLD : roll == 1 ? ChatFormatting.GRAY : roll >= 10 ? ChatFormatting.LIGHT_PURPLE
                : ChatFormatting.WHITE;
        player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.master_die.roll",
                Component.literal(String.valueOf(roll)).withStyle(color, ChatFormatting.BOLD), effect));
    }
}
