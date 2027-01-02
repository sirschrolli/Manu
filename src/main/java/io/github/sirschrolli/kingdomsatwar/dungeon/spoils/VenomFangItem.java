package io.github.sirschrolli.kingdomsatwar.dungeon.spoils;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Der Giftzahn (Dungeonbeute des Spinnennests, seit 3.3.4): ein Dolch aus dem Fangzahn einer Riesenspinne – die Klinge schwarz mit
 * violettem Schimmer, in ihrer Rinne glänzt grünes Gift, der Griff mit Seide umwickelt, im Knauf ein bernsteinfarbenes Spinnenauge.
 * Schnell wie ein Dolch; jeder Stich vergiftet ({@link #POISON_TICKS} Ticks), und wer schon Gift im Blut hat, den trifft er um
 * {@link #VENOM_BONUS} härter.
 */
public class VenomFangItem extends Item {
    /** So lange (Ticks) wirkt das Gift eines Stichs. */
    public static final int POISON_TICKS = 80;
    /** So viel mehr Schaden gegen Vergiftete. */
    public static final float VENOM_BONUS = 2.0f;
    public static final int VENOM = 0x7AC943;

    public VenomFangItem(Properties properties) {
        super(properties);
    }

    @Override
    public float getAttackDamageBonus(Entity target, float damage, DamageSource source) {
        return target instanceof LivingEntity living && living.hasEffect(MobEffects.POISON) ? VENOM_BONUS : 0.0f;
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        super.hurtEnemy(stack, target, attacker);
        target.addEffect(new MobEffectInstance(MobEffects.POISON, POISON_TICKS, 0), attacker);
        if (target.level() instanceof ServerLevel level) {
            level.sendParticles(new DustParticleOptions(VENOM, 1.0f), target.getX(), target.getY(0.6), target.getZ(), 8, 0.25, 0.3, 0.25, 0.02);
            level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.SLIME_SQUISH_SMALL, SoundSource.PLAYERS, 0.6f, 1.4f);
        }
    }
}
