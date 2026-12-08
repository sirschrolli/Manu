package io.github.sirschrolli.kingdomsatwar.dungeon.spoils;

import io.github.sirschrolli.kingdomsatwar.registry.DungeonSpoils;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.phys.Vec3;

/**
 * Der Aufziehschlüssel (Dungeonbeute des Uhrwerks, seit 3.3.6): ein Schlüssel aus Messing, so lang wie ein Schwert – der Griff ein Ring
 * mit zwei Flügeln, der Schaft vierkantig, der Bart ein Zahnrad. Jeder Treffer zieht ihn ein Stück auf (man hört es klicken, jedes Mal
 * höher); beim {@link #WINDS}. Treffer schnellt die Feder los: Der Schlag trifft mit {@link #BONUS} Schaden mehr, schleudert den Gegner fort
 * und lähmt ihn kurz. Dann ist die Feder wieder leer.
 */
public class WindKeyItem extends Item {
    /** Der wievielte Treffer losschnellt. */
    public static final int WINDS = 4;
    /** So viel Schaden mehr trifft der losschnellende Schlag. */
    public static final float BONUS = 6.0f;
    public static final int SLOW_TICKS = 40;

    public WindKeyItem(Properties properties) {
        super(properties);
    }

    /** Wie weit er aufgezogen ist (0 bis {@link #WINDS} − 1). */
    public static int wound(ItemStack stack) {
        return stack.getOrDefault(DungeonSpoils.WIND, 0);
    }

    /** Ist er so weit aufgezogen, dass der nächste Treffer losschnellt? */
    public static boolean ready(ItemStack stack) {
        return wound(stack) >= WINDS - 1;
    }

    @Override
    public float getAttackDamageBonus(Entity victim, float damage, DamageSource source) {
        if (source.getDirectEntity() instanceof LivingEntity attacker) {
            ItemStack stack = attacker.getWeaponItem();
            if (stack.getItem() == this && ready(stack)) {
                return BONUS;
            }
        }
        return 0.0f;
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        super.hurtEnemy(stack, target, attacker);
        if (!(target.level() instanceof ServerLevel level)) {
            return;
        }
        int wound = wound(stack);
        if (wound < WINDS - 1) {
            // ein Stück weiter aufgezogen
            stack.set(DungeonSpoils.WIND, wound + 1);
            level.playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(), SoundEvents.CROSSBOW_LOADING_MIDDLE.value(), SoundSource.PLAYERS,
                    0.6f, 1.0f + wound * 0.25f);
            return;
        }
        // die Feder schnellt los
        stack.set(DungeonSpoils.WIND, 0);
        Vec3 away = target.position().subtract(attacker.position()).multiply(1.0, 0.0, 1.0);
        if (away.lengthSqr() > 1.0e-4) {
            away = away.normalize();
            target.push(away.x * 1.1, 0.35, away.z * 1.1);
            target.needsSync = true;
        }
        if (target.isAlive()) {
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SLOW_TICKS, 2), attacker);
        }
        level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.6), target.getZ(), 20, 0.4, 0.4, 0.4, 0.3);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY(0.6), target.getZ(), 10, 0.3, 0.3, 0.3, 0.1);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, 1.0f, 0.8f);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 1.0f, 0.6f);
    }
}
