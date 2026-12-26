package io.github.sirschrolli.kingdomsatwar.entity.miniboss;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * Die Herren des Uhrwerks (seit 3.3.6) – der Messingwächter und der Uhrmacher. Wie die Herren des Sandgrabs ({@link TombBossEntity}: der
 * Client erfährt, welche Kunst gerade läuft und wann zugeschlagen wird); dazu kennt ein Uhrwerk kein Gift, und wach steigt hin und
 * wieder Dampf aus ihren Ventilen.
 */
public abstract class ClockworkBossEntity extends TombBossEntity {
    protected ClockworkBossEntity(EntityType<? extends ClockworkBossEntity> type, Level level, BossEvent.BossBarColor color) {
        super(type, level, color);
    }

    /** Wo der Dampf austritt (Anteil der Höhe). */
    protected double steamHeight() {
        return 0.85;
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        // (ein Uhrwerk kennt kein Gift und keine Übelkeit)
        return !effect.is(MobEffects.POISON) && !effect.is(MobEffects.NAUSEA) && super.canBeAffected(effect);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide() && this.isAwake() && this.random.nextInt(this.isEnraged() ? 4 : 9) == 0) {
            this.level().addParticle(ParticleTypes.CLOUD, this.getRandomX(0.6), this.getY(this.steamHeight()), this.getRandomZ(0.6), 0.0, 0.06,
                    0.0);
        }
    }
}
