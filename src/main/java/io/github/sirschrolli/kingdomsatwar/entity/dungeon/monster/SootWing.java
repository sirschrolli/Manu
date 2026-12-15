package io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Rußschwinge (Schmiede): eine große Fledermaus aus den Schloten, feuerfest. Sie kreist über ihrer Beute und beißt zu, wenn sie nahe
 * genug ist; von weiter weg stürzt sie sich herab – wen sie trifft, dem bläst sie Ruß in die Augen, und ihre glühenden Flügel sengen.
 */
public class SootWing extends DungeonMonster {
    private static final List<Skill> SKILLS = List.of(
            new Skill("dive", 70, 3.0, 12.0, 10, 16, true, false, (self, level, target) -> ((SootWing) self).dive(target)));
    private float orbit;
    private int diveTicks;
    private int biteCooldown;

    public SootWing(EntityType<? extends SootWing> type, Level level) {
        super(type, level);
        this.xpReward = 8;
        this.moveControl = new FlyingMoveControl<>(this, 20, true);
        this.setNoGravity(true);
        this.orbit = this.random.nextFloat() * Mth.TWO_PI;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 16.0)
                .add(Attributes.FLYING_SPEED, 0.5)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 4.0)
                .add(Attributes.FOLLOW_RANGE, 28.0);
    }

    @Override
    protected List<Skill> skills() {
        return SKILLS;
    }

    @Override
    protected boolean melee() {
        return false;
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation navigation = new FlyingPathNavigation(this, level);
        navigation.setCanOpenDoors(false);
        navigation.setCanFloat(true);
        return navigation;
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.biteCooldown > 0) {
            this.biteCooldown--;
        }
        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive()) {
            if (this.tickCount % 60 == 0 || !this.getMoveControl().hasWanted()) {
                Vec3 p = this.position().add((this.random.nextDouble() - 0.5) * 12.0, (this.random.nextDouble() - 0.4) * 3.0,
                        (this.random.nextDouble() - 0.5) * 12.0);
                this.getMoveControl().setWantedPosition(p.x, p.y, p.z, 0.6);
            }
            return;
        }
        if (this.diveTicks > 0) {
            this.diveTicks--;
            if (this.getBoundingBox().inflate(0.4).intersects(target.getBoundingBox())) {
                this.diveTicks = 0;
                if (target.hurtServer(level, this.damageSources().mobAttack(this), 5.0f)) {
                    target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0), this);
                    target.igniteForSeconds(2.0f);
                    level.sendParticles(ParticleTypes.LARGE_SMOKE, target.getX(), target.getEyeY(), target.getZ(), 12, 0.3, 0.2, 0.3, 0.02);
                    level.broadcastEntityEvent(this, EVENT_ATTACK);
                }
                // nach dem Treffer wieder hinauf
                this.setDeltaMovement(this.getDeltaMovement().scale(-0.4).add(0.0, 0.5, 0.0));
            }
            return;
        }
        if (this.busy()) {
            return;
        }
        // sie kreist über ihrer Beute, zwei, drei Blöcke über dem Kopf, und beißt, wenn sie nahe genug ist
        this.orbit += 0.05f;
        double d = this.distanceTo(target);
        double radius = 3.0 + Mth.sin(this.tickCount * 0.03f);
        Vec3 want = target.position().add(Mth.cos(this.orbit) * radius, 2.6 + Mth.sin(this.tickCount * 0.07f) * 0.6, Mth.sin(this.orbit) * radius);
        if (this.biteCooldown == 0 && d < 3.0) {
            want = target.getEyePosition();
        }
        this.getMoveControl().setWantedPosition(want.x, want.y, want.z, 1.0);
        this.getLookControl().setLookAt(target, 30.0f, 30.0f);
        if (this.biteCooldown == 0 && d < 1.7) {
            this.biteCooldown = 30;
            this.doHurtTarget(level, target);
        }
    }

    /** Sturzflug: geradewegs auf das Ziel. */
    void dive(LivingEntity target) {
        Vec3 to = target.getEyePosition().subtract(0.0, 0.3, 0.0).subtract(this.position());
        this.setDeltaMovement(to.normalize().scale(Math.min(1.4, 0.6 + to.length() * 0.08)));
        this.needsSync = true;
        this.diveTicks = 20;
        this.playSound(SoundEvents.PHANTOM_SWOOP, 1.2f, 1.4f);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide() && this.random.nextInt(4) == 0) {
            // Asche rieselt von den Flügeln
            this.level().addParticle(this.random.nextInt(4) == 0 ? ParticleTypes.SMALL_FLAME : ParticleTypes.ASH, this.getRandomX(1.2),
                    this.getY(0.4), this.getRandomZ(1.2), 0.0, -0.02, 0.0);
        }
    }

    @Override
    protected void checkFallDamage(double ya, boolean onGround, BlockState onState, BlockPos pos) {
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    /** Ihre eigene Stimme (seit 4.0.3): Fiepen, raschelnde Flughäute, knisternde Glut. */
    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.SOOT_WING.ambient().get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.SOOT_WING.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.SOOT_WING.death().get();
    }

    @Override
    public float getVoicePitch() {
        return 0.95f + this.random.nextFloat() * 0.1f;
    }
}
