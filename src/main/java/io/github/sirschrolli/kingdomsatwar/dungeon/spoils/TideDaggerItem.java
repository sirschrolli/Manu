package io.github.sirschrolli.kingdomsatwar.dungeon.spoils;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Der Gezeitendolch (Dungeonbeute des versunkenen Tempels, seit 3.2.7): eine kurze Klinge aus Meersilber, die Parierstange eine
 * Welle aus grüner Bronze, der Knauf eine Perle. Schnell wie kein Schwert; von hinten trifft er um drei Viertel härter, und wer im
 * Wasser oder im Regen steht, sticht mit ihm noch {@link #WET_BONUS} Schaden mehr.
 */
public class TideDaggerItem extends Item {
    /** So viel härter trifft der Stich von hinten (Faktor). */
    public static final float BACKSTAB = 1.75f;
    /** So viel mehr Schaden im Wasser oder im Regen. */
    public static final float WET_BONUS = 3.0f;

    public TideDaggerItem(Properties properties) {
        super(properties);
    }

    /** Steht der Angreifer hinter dem Ziel (in seinem Rücken)? */
    public static boolean behind(Entity attacker, Entity target) {
        float yaw = target instanceof LivingEntity living ? living.yBodyRot : target.getYRot();
        Vec3 facing = Vec3.directionFromRotation(0.0f, yaw);
        Vec3 toAttacker = attacker.position().subtract(target.position()).multiply(1.0, 0.0, 1.0);
        if (toAttacker.lengthSqr() < 1.0E-4) {
            return false;
        }
        return facing.dot(toAttacker.normalize()) < -0.35;
    }

    @Override
    public float getAttackDamageBonus(Entity target, float damage, DamageSource source) {
        float bonus = 0.0f;
        if (source.getEntity() instanceof LivingEntity attacker) {
            if (behind(attacker, target)) {
                bonus += damage * (BACKSTAB - 1.0f);
            }
            if (attacker.isInWaterOrRain()) {
                bonus += WET_BONUS;
            }
        }
        return bonus;
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        super.hurtEnemy(stack, target, attacker);
        if (!(target.level() instanceof ServerLevel level)) {
            return;
        }
        if (attacker.isInWaterOrRain()) {
            level.sendParticles(ParticleTypes.BUBBLE_POP, target.getX(), target.getY(0.6), target.getZ(), 8, 0.25, 0.3, 0.25, 0.05);
            level.sendParticles(ParticleTypes.SPLASH, target.getX(), target.getY(0.6), target.getZ(), 10, 0.3, 0.3, 0.3, 0.1);
        }
        if (behind(attacker, target)) {
            level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.6), target.getZ(), 10, 0.25, 0.3, 0.25, 0.2);
            level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 0.8f, 1.5f);
        }
    }
}
