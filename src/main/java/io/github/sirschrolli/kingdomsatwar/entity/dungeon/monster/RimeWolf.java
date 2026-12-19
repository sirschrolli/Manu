package io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster;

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
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.wolf.WolfSoundVariant;
import net.minecraft.world.entity.animal.wolf.WolfSoundVariants;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Raureifwolf (Eis): ein großer Eiswolf, der im Rudel jagt (zwei, drei zusammen). Sein Heulen stachelt das Rudel an (schneller und
 * stärker); aus ein paar Blöcken springt er sein Opfer an, und sein Biss lässt frieren.
 */
public class RimeWolf extends DungeonMonster {
    public static final double HOWL_RADIUS = 12.0;
    private static final List<Skill> SKILLS = List.of(
            new Skill("howl", 300, 0.0, 16.0, 10, 26, false, true, (self, level, target) -> ((RimeWolf) self).howl(level)),
            new Skill("lunge", 70, 3.0, 7.0, 7, 16, true, true, (self, level, target) -> ((RimeWolf) self).lunge(target)));
    private int leapTicks;

    public RimeWolf(EntityType<? extends RimeWolf> type, Level level) {
        super(type, level);
        this.xpReward = 8;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.34)
                .add(Attributes.ATTACK_DAMAGE, 4.0)
                .add(Attributes.ARMOR, 2.0)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected List<Skill> skills() {
        return SKILLS;
    }

    @Override
    protected double chaseSpeed() {
        return 1.15;
    }

    @Override
    protected boolean ready(int index, LivingEntity target) {
        // geheult wird nur im Rudel (oder wenn er schon verletzt ist)
        if (index == 0 && this.level() instanceof ServerLevel level) {
            return this.getHealth() < this.getMaxHealth() * 0.7f
                    || level.getEntitiesOfClass(RimeWolf.class, this.getBoundingBox().inflate(HOWL_RADIUS), w -> w != this && w.isAlive()).size() > 0;
        }
        return true;
    }

    /** Heulen: das Rudel ringsum wird schneller und stärker. */
    void howl(ServerLevel level) {
        for (RimeWolf wolf : level.getEntitiesOfClass(RimeWolf.class, this.getBoundingBox().inflate(HOWL_RADIUS), LivingEntity::isAlive)) {
            wolf.addEffect(new MobEffectInstance(MobEffects.SPEED, 160, 0), this);
            wolf.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 160, 0), this);
            level.sendParticles(ParticleTypes.SNOWFLAKE, wolf.getX(), wolf.getY(0.8), wolf.getZ(), 10, 0.4, 0.3, 0.4, 0.02);
        }
        for (int k = 0; k < 24; k++) {
            double angle = k * Math.PI / 12.0;
            level.sendParticles(ParticleTypes.SNOWFLAKE, this.getX() + Math.cos(angle) * 1.5, this.getY(0.9), this.getZ() + Math.sin(angle) * 1.5, 1,
                    Math.cos(angle) * 0.2, 0.05, Math.sin(angle) * 0.2, 0.1);
        }
        WolfSoundVariant.WolfSoundSet sounds = sounds();
        this.playSound(sounds.whineSound().value(), 3.0f, 0.45f);
        this.playSound(sounds.growlSound().value(), 2.0f, 0.6f);
    }

    /** Ansprung: flach und weit, auf das Ziel zu. */
    void lunge(LivingEntity target) {
        Vec3 to = target.position().subtract(this.position());
        Vec3 flat = new Vec3(to.x, 0.0, to.z);
        double d = flat.length();
        Vec3 dir = d < 1.0e-3 ? Vec3.ZERO : flat.scale(1.0 / d);
        this.setDeltaMovement(dir.scale(Math.min(1.2, 0.4 + d * 0.14)).add(0.0, 0.38 + Math.max(0.0, to.y) * 0.08, 0.0));
        this.needsSync = true;
        this.leapTicks = 18;
        this.playSound(sounds().growlSound().value(), 1.4f, 0.8f);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.leapTicks > 0 && this.level() instanceof ServerLevel level) {
            this.leapTicks--;
            LivingEntity target = this.getTarget();
            if (target != null && target.isAlive() && this.getBoundingBox().inflate(0.3).intersects(target.getBoundingBox())) {
                this.leapTicks = 0;
                if (target.hurtServer(level, this.damageSources().mobAttack(this), (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE) + 1.0f)) {
                    this.onMeleeHit(level, target);
                    target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1), this);
                    level.broadcastEntityEvent(this, EVENT_ATTACK);
                }
            }
        }
    }

    @Override
    protected void onMeleeHit(ServerLevel level, LivingEntity target) {
        target.setTicksFrozen(Math.min(target.getTicksRequiredToFreeze() + 40, target.getTicksFrozen() + 45));
        level.sendParticles(ParticleTypes.SNOWFLAKE, target.getX(), target.getY(0.6), target.getZ(), 6, 0.25, 0.25, 0.25, 0.02);
    }

    private static WolfSoundVariant.WolfSoundSet sounds() {
        return SoundEvents.WOLF_SOUNDS.get(WolfSoundVariants.SoundSet.BIG).adultSounds();
    }

    @Override
    public boolean canFreeze() {
        return false;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide() && this.random.nextInt(8) == 0) {
            // kalter Atem
            Vec3 look = this.getLookAngle();
            this.level().addParticle(ParticleTypes.SNOWFLAKE, this.getX() + look.x * 0.9, this.getY(0.75), this.getZ() + look.z * 0.9,
                    look.x * 0.02, 0.0, look.z * 0.02);
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return this.getTarget() != null ? sounds().growlSound().value() : sounds().ambientSound().value();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return sounds().hurtSound().value();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return sounds().deathSound().value();
    }

    @Override
    public float getVoicePitch() {
        return 0.75f + this.random.nextFloat() * 0.1f;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(sounds().stepSound().value(), 0.2f, 0.9f);
    }
}
