package io.github.sirschrolli.kingdomsatwar.entity.sea.deep;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Gelähmt vom Stromschlag des Blitzaals (seit 2.0): Die Glieder gehorchen nicht, auch im Wasser kommt man kaum vom Fleck. Andere Wesen bremst der Server;
 * was den eigenen Spieler angeht (er bewegt sich auf seinem Bildschirm selbst), macht {@code client.sea.DeepSeaClient}.
 */
public class Paralysis extends MobEffect {
    /** So viel bleibt je Tick von der Bewegung übrig. */
    public static final double DRAG = 0.62;

    public Paralysis(int color) {
        super(MobEffectCategory.HARMFUL, color);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int tickCount, int amplifier) {
        return true;
    }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity mob, int amplifier) {
        if (!(mob instanceof Player)) {
            mob.setDeltaMovement(mob.getDeltaMovement().multiply(DRAG, mob.isInWater() ? DRAG : 1.0, DRAG));
        }
        if (mob.tickCount % 4 == 0) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, mob.getX(), mob.getY(0.5), mob.getZ(), 3, mob.getBbWidth() * 0.5, mob.getBbHeight() * 0.35,
                    mob.getBbWidth() * 0.5, 0.05);
        }
        return true;
    }
}
