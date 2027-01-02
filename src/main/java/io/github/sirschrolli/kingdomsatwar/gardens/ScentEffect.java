package io.github.sirschrolli.kingdomsatwar.gardens;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/** Blütenduft (seit 2.0): alle fünf Sekunden ein halbes Herz, auf der zweiten Stufe alle drei – aber nicht, solange man gerade erst getroffen wurde. */
public class ScentEffect extends MobEffect {
    /** So lange nach einem Treffer wirkt er nicht (Ticks). */
    private static final int WOUNDED = 100;

    public ScentEffect(int color) {
        super(MobEffectCategory.BENEFICIAL, color);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int tickCount, int amplification) {
        return tickCount % (amplification > 0 ? 60 : 100) == 0;
    }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity mob, int amplification) {
        boolean wounded = mob.getLastHurtByMob() != null && mob.tickCount - mob.getLastHurtByMobTimestamp() < WOUNDED;
        if (!wounded && mob.getHealth() < mob.getMaxHealth()) {
            mob.heal(1.0f);
        }
        return true;
    }
}
