package io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;

/**
 * Tiefenaal (Versunken): ein langer Aal, an Land schlängelnd, im Wasser blitzschnell (er taucht, statt aufzutreiben). Aus ein paar
 * Blöcken schnellt er vor und beißt; ringsum entlädt er einen Stromschlag – wer dabei im Wasser steht, den trifft er doppelt so hart.
 */
public class DeepEel extends DungeonMonster {
    public static final double SHOCK_RADIUS = 3.5;
    private static final List<Skill> SKILLS = List.of(
            new Skill("shock", 120, 0.0, 4.0, 16, 10, false, true, (self, level, target) -> ((DeepEel) self).shock(level)),
            new Skill("lunge", 60, 2.5, 6.0, 8, 12, true, true, (self, level, target) -> ((DeepEel) self).lunge(target)));
    private int lungeTicks;

    public DeepEel(EntityType<? extends DeepEel> type, Level level) {
        super(type, level);
        this.xpReward = 10;
        this.setPathfindingMalus(PathType.WATER, 0.0f);
        this.moveControl = new SmoothSwimmingMoveControl<>(this, 85, 10, 0.12f, 0.7f, false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 22.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(Attributes.ARMOR, 2.0)
                .add(Attributes.FOLLOW_RANGE, 28.0);
    }

    @Override
    protected List<Skill> skills() {
        return SKILLS;
    }

    @Override
    protected boolean floats() {
        return false;
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new AmphibiousPathNavigation(this, level);
    }

    @Override
    protected void travelInWater(Vec3 input, double baseGravity, boolean isFalling, double oldY) {
        // im Wasser frei in alle Richtungen, mit wenig Widerstand
        this.moveRelative(this.getSpeed(), input);
        this.move(MoverType.SELF, this.getDeltaMovement());
        this.setDeltaMovement(this.getDeltaMovement().scale(0.9));
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    /** Stromschlag ringsum; im Wasser doppelt. */
    void shock(ServerLevel level) {
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(SHOCK_RADIUS, 2.0, SHOCK_RADIUS),
                e -> this.foe(e) && e.distanceTo(this) <= SHOCK_RADIUS + 0.5)) {
            float damage = entity.isInWater() ? 10.0f : 5.0f;
            if (entity.hurtServer(level, this.damageSources().indirectMagic(this, this), damage)) {
                entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1), this);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, entity.getX(), entity.getY(0.5), entity.getZ(), 14, 0.3, 0.5, 0.3, 0.2);
            }
        }
        for (int k = 0; k < 28; k++) {
            double angle = k * Math.PI / 14.0;
            double r = 0.8 + this.random.nextDouble() * SHOCK_RADIUS;
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX() + Math.cos(angle) * r, this.getY() + 0.3 + this.random.nextDouble() * 0.6,
                    this.getZ() + Math.sin(angle) * r, 2, 0.1, 0.1, 0.1, 0.3);
        }
        this.playSound(SoundEvents.LIGHTNING_BOLT_IMPACT, 0.8f, 1.6f);
        this.playSound(SoundEvents.GUARDIAN_ATTACK, 1.2f, 1.4f);
    }

    /** Vorschnellen: flach und schnell. */
    void lunge(LivingEntity target) {
        Vec3 to = target.position().subtract(this.position());
        Vec3 dir = to.lengthSqr() < 1.0e-4 ? this.toward(target) : to.normalize();
        double y = this.isInWater() ? dir.y * 0.9 : 0.2;
        this.setDeltaMovement(new Vec3(dir.x, 0.0, dir.z).normalize().scale(this.isInWater() ? 1.1 : 0.85).add(0.0, y, 0.0));
        this.needsSync = true;
        this.lungeTicks = 14;
        this.playSound(ModSounds.DEEP_EEL.hurt().get(), 1.2f, 1.1f);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.lungeTicks > 0 && this.level() instanceof ServerLevel level) {
            this.lungeTicks--;
            LivingEntity target = this.getTarget();
            if (target != null && target.isAlive() && this.getBoundingBox().inflate(0.5).intersects(target.getBoundingBox())) {
                this.lungeTicks = 0;
                if (target.hurtServer(level, this.damageSources().mobAttack(this), (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE) + 1.0f)) {
                    level.broadcastEntityEvent(this, EVENT_ATTACK);
                }
            }
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide() && this.random.nextInt(this.isInWater() ? 3 : 10) == 0) {
            this.level().addParticle(this.isInWater() ? ParticleTypes.BUBBLE : ParticleTypes.ELECTRIC_SPARK, this.getRandomX(0.8),
                    this.getY() + this.random.nextDouble() * 0.4, this.getRandomZ(0.8), 0.0, 0.02, 0.0);
        }
    }

    /** Seine eigene Stimme (seit 4.0.3): Zischen, ein nasses Gleiten, Blasen. */
    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.DEEP_EEL.ambient().get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.DEEP_EEL.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.DEEP_EEL.death().get();
    }

    @Override
    public float getVoicePitch() {
        return 0.95f + this.random.nextFloat() * 0.1f;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(ModSounds.DEEP_EEL.step().get(), 0.3f, 1.0f);
    }
}
