package io.github.sirschrolli.kingdomsatwar.dungeon.spoils;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Die Sporenkeule (Dungeonbeute der Pilzhöhle, seit 3.3.5): eine schwere Keule aus versteinertem Pilzstiel, der Kopf ein harter, roter
 * Hut mit weißen Tupfen, der Griff aus Wurzelholz mit Myzelfäden umwickelt. Langsam und wuchtig; wen sie trifft, den schwächen ihre Sporen
 * ({@link #WEAKNESS_TICKS}), und wer unter ihr fällt, dessen Sporen steigen als heilende Wolke auf: Der Träger bekommt {@link #HEAL_SELF}
 * Leben zurück, die Gefährten ringsum ({@link #HEAL_RADIUS} Blöcke) je {@link #HEAL_ALLIES}.
 */
public class SporeClubItem extends Item {
    public static final int WEAKNESS_TICKS = 80;
    public static final float HEAL_SELF = 3.0f;
    public static final float HEAL_ALLIES = 2.0f;
    public static final double HEAL_RADIUS = 6.0;
    public static final int SPORES = 0x9A7A4A;
    public static final int LIFE = 0x8AE07A;

    public SporeClubItem(Properties properties) {
        super(properties);
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        super.hurtEnemy(stack, target, attacker);
        if (!(target.level() instanceof ServerLevel level)) {
            return;
        }
        if (target.isAlive()) {
            target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, WEAKNESS_TICKS, 0), attacker);
            level.sendParticles(new DustParticleOptions(SPORES, 1.4f), target.getX(), target.getY(0.6), target.getZ(), 12, 0.3, 0.3, 0.3, 0.02);
            level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.MUD_HIT, SoundSource.PLAYERS, 0.7f, 0.8f);
            return;
        }
        // gefallen: seine Sporen heilen
        bloom(level, target, attacker);
    }

    /** Die heilende Sporenwolke, wo {@code fallen} fiel: Leben für den Träger und seine Gefährten ringsum. */
    public static void bloom(ServerLevel level, LivingEntity fallen, LivingEntity wielder) {
        level.sendParticles(new DustParticleOptions(LIFE, 1.6f), fallen.getX(), fallen.getY(0.5), fallen.getZ(), 30, 0.6, 0.5, 0.6, 0.03);
        level.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, fallen.getX(), fallen.getY(0.5), fallen.getZ(), 20, 0.8, 0.6, 0.8, 0.02);
        level.playSound(null, fallen.getX(), fallen.getY(), fallen.getZ(), SoundEvents.PUFFER_FISH_BLOW_OUT, SoundSource.PLAYERS, 0.9f, 1.3f);
        wielder.heal(HEAL_SELF);
        for (Player ally : level.getEntitiesOfClass(Player.class, wielder.getBoundingBox().inflate(HEAL_RADIUS),
                p -> p != wielder && p.isAlive() && !p.isSpectator() && p.distanceTo(wielder) <= HEAL_RADIUS)) {
            ally.heal(HEAL_ALLIES);
            level.sendParticles(new DustParticleOptions(LIFE, 1.0f), ally.getX(), ally.getY(0.6), ally.getZ(), 8, 0.3, 0.4, 0.3, 0.02);
        }
    }
}
