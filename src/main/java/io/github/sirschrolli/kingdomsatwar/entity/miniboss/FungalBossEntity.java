package io.github.sirschrolli.kingdomsatwar.entity.miniboss;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * Die Herren der Pilzhöhle (seit 3.3.5) – der Pilzkoloss und die Myzelmutter. Wie die Herren des Sandgrabs ({@link TombBossEntity}: der
 * Client erfährt, welche Kunst gerade läuft und wann zugeschlagen wird); dazu schaden ihnen Sporen und Gift nicht, und wach rieseln
 * Sporen von ihnen herab.
 */
public abstract class FungalBossEntity extends TombBossEntity {
    protected FungalBossEntity(EntityType<? extends FungalBossEntity> type, Level level, BossEvent.BossBarColor color) {
        super(type, level, color);
    }

    /** Die Farbe der Sporen, die von ihm rieseln. */
    protected abstract int sporeColor();

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        // (Pilzen schaden Sporen und Gift nicht)
        return !effect.is(MobEffects.POISON) && !effect.is(MobEffects.NAUSEA) && super.canBeAffected(effect);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide() && this.isAwake() && this.random.nextInt(3) == 0) {
            this.level().addParticle(new DustParticleOptions(this.sporeColor(), 1.0f), this.getRandomX(1.0),
                    this.getY(0.5 + this.random.nextDouble() * 0.5), this.getRandomZ(1.0), 0.0, -0.02, 0.0);
        }
    }
}
