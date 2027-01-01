package io.github.sirschrolli.kingdomsatwar.entity.sea.deep;

import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import io.github.sirschrolli.kingdomsatwar.entity.SpawnCrowd;
import io.github.sirschrolli.kingdomsatwar.entity.sea.SeaCreatures;
import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import io.github.sirschrolli.kingdomsatwar.registry.DeepFish;
import io.github.sirschrolli.kingdomsatwar.registry.ModDamageTypes;
import io.github.sirschrolli.kingdomsatwar.registry.ModEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Der Blitzaal (seit 2.0, seine Wahl: „Fisch mit Stromschlägen“): vier Blöcke lang, schnell und neugierig. Er umkreist einen Schwimmer, ringelt sich dann gut eine
 * Sekunde lang ein – der Blitz an seinen Flanken flackert immer schneller – und entlädt sich: Wer im Wasser zu nah ist, bekommt einen Schlag und ist kurz
 * gelähmt. Wer rechtzeitig Abstand nimmt oder aus dem Wasser kommt, bleibt verschont.
 */
public class StormEelEntity extends DeepFishEntity {
    private enum Plan { ROAM, HUNT, CHARGE, FLEE }

    /** So weit (Blöcke) springt der Strom im Wasser über. */
    public static final double SHOCK_RANGE = 5.5;
    public static final float SHOCK_DAMAGE = 8.0f;
    private static final int BITE_HIT = 7;

    private Plan plan = Plan.ROAM;
    private int planTicks;
    private int chargeWait;
    private int biteWait;
    private double circle;
    private int side = 1;

    public StormEelEntity(EntityType<? extends StormEelEntity> type, Level level) {
        super(type, level, 4.2f, new float[][] {{1.4f, 0.8f}, {-1.3f, 0.7f}});
        this.xpReward = 12;
        this.chargeWait = 40 + this.random.nextInt(60);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 44.0)
                .add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(Attributes.MOVEMENT_SPEED, 1.0)
                .add(Attributes.FOLLOW_RANGE, 24.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.3);
    }

    @Override
    protected double notice() {
        return 17.0;
    }

    private void plan(Plan plan) {
        this.plan = plan;
        this.planTicks = 0;
        this.forgetWay();
    }

    @Override
    protected void think(ServerLevel level, DeepAct act) {
        this.planTicks++;
        this.chargeWait--;
        this.biteWait--;
        switch (this.plan) {
            case ROAM -> {
                if (this.prey != null) {
                    this.side = this.random.nextBoolean() ? 1 : -1;
                    Vec3 d = this.position().subtract(this.prey.position());
                    this.circle = Math.atan2(d.z, d.x);
                    this.plan(Plan.HUNT);
                } else {
                    if (act == DeepAct.HUNT) {
                        this.act(DeepAct.NONE);
                    }
                    this.roam(level, 0.13, false);
                }
            }
            case HUNT -> this.hunt(level, act);
            case CHARGE -> this.charge(level, act);
            case FLEE -> this.flee(level, act);
        }
    }

    /** Er umkreist den Schwimmer in immer engeren Bögen, schnappt im Vorbeischwimmen und ringelt sich ein, sobald er nah genug ist. */
    private void hunt(ServerLevel level, DeepAct act) {
        LivingEntity prey = this.prey;
        if (prey == null) {
            this.plan(Plan.ROAM);
            return;
        }
        double far = this.center().distanceTo(this.middle(prey));
        if (this.chargeWait <= 0 && far < 3.9 && act != DeepAct.BITE) {
            this.plan(Plan.CHARGE);
            this.act(DeepAct.CHARGE);
            this.playSound(DeepFish.STORM_EEL_CHARGE.get(), 1.8f, 0.95f + this.random.nextFloat() * 0.1f);
            return;
        }
        if (act == DeepAct.BITE) {
            if (this.actTicks == BITE_HIT && this.mouth().distanceTo(this.middle(prey)) < 1.9) {
                this.doHurtTarget(level, prey);
                this.playSound(DeepFish.STORM_EEL_BITE.get(), 0.9f, 0.9f + this.random.nextFloat() * 0.2f);
            }
        } else if (act != DeepAct.HUNT) {
            this.act(DeepAct.HUNT);
        } else if (this.biteWait <= 0 && this.mouth().distanceTo(this.middle(prey)) < 1.7) {
            this.act(DeepAct.BITE);
            this.biteWait = 34;
        }
        this.circle += this.side * 0.055;
        double r = this.chargeWait <= 0 ? 1.5 : Mth.clamp(6.5 - this.planTicks * 0.02, 3.0, 6.5);
        Vec3 to = this.biteWait <= 0 && this.planTicks % 90 > 55 ? this.middle(prey)
                : this.middle(prey).add(Math.cos(this.circle) * r, Math.sin(this.circle * 1.7) * 1.2, Math.sin(this.circle) * r);
        this.swimTo(level, to, far > 8.0 ? 0.30 : 0.23, 7.0f);
    }

    /** Geringelt steht er im Wasser; am Ende springt der Strom über. */
    private void charge(ServerLevel level, DeepAct act) {
        this.hover(this.prey == null ? null : this.middle(this.prey), 2.0f);
        if (act == DeepAct.CHARGE) {
            if (this.prey != null) {
                // (er treibt ein wenig mit)
                this.setDeltaMovement(this.getDeltaMovement().add(this.middle(this.prey).subtract(this.center()).normalize().scale(0.012)));
            }
            if (this.actTicks % 3 == 0) {
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY(0.5), this.getZ(), 2 + this.actTicks / 5, 0.7, 0.4, 0.7, 0.05);
            }
            if (this.actTicks >= DeepAct.CHARGE.ticks - 1) {
                this.act(DeepAct.DISCHARGE);
            }
        } else if (act == DeepAct.DISCHARGE) {
            if (this.actTicks == DeepAct.SHOCK) {
                this.shock(level);
            }
        } else {
            this.chargeWait = 190 + this.random.nextInt(120);
            this.plan(Plan.FLEE);
        }
    }

    /** Ein Schlag, der durchs Wasser springt: Bögen zu allen, die er trifft, und ein paar ins Leere. */
    public void shock(ServerLevel level) {
        Vec3 c = this.center();
        this.playSound(DeepFish.STORM_EEL_SHOCK.get(), 2.6f, 0.95f + this.random.nextFloat() * 0.1f);
        int ticks = switch (level.getDifficulty()) {
            case EASY -> 22;
            case HARD -> 40;
            default -> 30;
        };
        DamageSource source = level.damageSources().source(ModDamageTypes.EEL_SHOCK, this, this);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(SHOCK_RANGE), e -> e != this && this.reaches(e))) {
            Vec3 m = this.middle(e);
            if (m.distanceTo(c) > SHOCK_RANGE + e.getBbWidth() * 0.5) {
                continue;
            }
            this.arc(level, c, m, 0.20f);
            if (e.hurtServer(level, source, SHOCK_DAMAGE)) {
                e.addEffect(new MobEffectInstance(ModEffects.PARALYZED, ticks, 0, false, true, true), this);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, m.x, m.y, m.z, 16, e.getBbWidth() * 0.5, e.getBbHeight() * 0.35, e.getBbWidth() * 0.5, 0.1);
            }
        }
        for (int i = 0; i < 7; i++) {
            Vec3 d = new Vec3(this.random.nextGaussian(), this.random.nextGaussian() * 0.7, this.random.nextGaussian());
            this.arc(level, c, c.add(d.normalize().scale(2.6 + this.random.nextDouble() * (SHOCK_RANGE - 2.6))), 0.12f);
        }
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 50, 1.8, 1.4, 1.8, 0.25);
        level.sendParticles(ParticleTypes.BUBBLE, c.x, c.y, c.z, 40, 1.6, 1.2, 1.6, 0.15);
    }

    private void arc(ServerLevel level, Vec3 from, Vec3 to, float width) {
        SpellFxEntity.create(level, SpellFxEntity.Kind.ARC, from, DragonType.LIGHTNING, 0x8FE8FF, 7, width).end(to).spawn();
    }

    /** Nur wer im Wasser ist, leitet den Strom weiter (andere Blitzaale kitzelt er). */
    private boolean reaches(LivingEntity e) {
        return e.isAlive() && e.isInWater() && !(e instanceof StormEelEntity) && !e.isInvulnerable() && !e.isSpectator();
    }

    /** Nach dem Schlag ist er leer und hält Abstand. */
    private void flee(ServerLevel level, DeepAct act) {
        LivingEntity prey = this.prey;
        if (act == DeepAct.HUNT) {
            this.act(DeepAct.NONE);
        }
        if (prey == null || this.planTicks > 75) {
            this.plan(Plan.ROAM);
            return;
        }
        Vec3 away = this.center().subtract(this.middle(prey));
        away = away.lengthSqr() < 1.0e-3 ? this.ahead() : away.normalize();
        this.swimTo(level, this.center().add(away.scale(9.0)), 0.32, 7.0f);
    }

    /** Wer ihn packt, bekommt den Schlag früher. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hit = super.hurtServer(level, source, damage);
        if (hit) {
            this.chargeWait = Math.min(this.chargeWait, 50);
        }
        return hit;
    }

    // =====================================================================================
    // Laichen und Laute
    // =====================================================================================

    public static boolean checkSpawnRules(EntityType<? extends Mob> type, ServerLevelAccessor level, EntitySpawnReason reason, BlockPos pos, RandomSource random) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            return false;
        }
        if (EntitySpawnReason.isSpawner(reason)) {
            return true;
        }
        return pos.getY() <= level.getSeaLevel() - 14 && level.getRawBrightness(pos, 0) <= 8 && SeaCreatures.openWater(level, pos)
                && SpawnCrowd.room(level, StormEelEntity.class, pos, 32.0, 2, 7);
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return DeepFish.STORM_EEL_AMBIENT.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 260;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return DeepFish.STORM_EEL_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return DeepFish.STORM_EEL_DEATH.get();
    }
}
