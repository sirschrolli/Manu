package io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster;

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
 * Klagegeist (Gruft): der Geist einer Frau, die um ihre Toten klagt – fahl, halb durchsichtig, eine Handbreit über dem Boden
 * schwebend. Ihr Klageschrei legt Finsternis über alle ringsum, lähmt und schwächt; wen sie berührt, dem saugt sie das Leben aus und
 * heilt sich daran.
 */
public class WailingSpirit extends DungeonMonster {
    public static final double WAIL_RADIUS = 10.0;
    private static final List<Skill> SKILLS = List.of(
            new Skill("wail", 220, 0.0, WAIL_RADIUS, 20, 12, true, true, (self, level, target) -> ((WailingSpirit) self).wail(level)),
            new Skill("drain", 50, 0.0, 2.6, 8, 8, false, true, (self, level, target) -> ((WailingSpirit) self).drain(level, target)));
    private float orbit;

    public WailingSpirit(EntityType<? extends WailingSpirit> type, Level level) {
        super(type, level);
        this.xpReward = 12;
        this.moveControl = new FlyingMoveControl<>(this, 20, true);
        this.setNoGravity(true);
        this.orbit = this.random.nextFloat() * Mth.TWO_PI;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 24.0)
                .add(Attributes.FLYING_SPEED, 0.4)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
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
        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive()) {
            // ohne Ziel schwebt sie langsam umher, knapp über dem Boden
            if (this.tickCount % 80 == 0 || !this.getMoveControl().hasWanted()) {
                Vec3 p = this.position().add((this.random.nextDouble() - 0.5) * 10.0, 0.0, (this.random.nextDouble() - 0.5) * 10.0);
                this.getMoveControl().setWantedPosition(p.x, this.ground(level, p) + 0.4, p.z, 0.5);
            }
            return;
        }
        if (this.rooted()) {
            this.getMoveControl().setWantedPosition(this.getX(), this.getY(), this.getZ(), 0.0);
            return;
        }
        // sie gleitet auf ihr Ziel zu und kreist eng um es, in Brusthöhe
        this.orbit += 0.04f;
        double d = this.distanceTo(target);
        double radius = d > 6.0 ? 0.0 : 1.4;
        Vec3 want = target.position().add(Mth.cos(this.orbit) * radius, 0.4, Mth.sin(this.orbit) * radius);
        this.getMoveControl().setWantedPosition(want.x, want.y, want.z, d > 6.0 ? 1.0 : 0.7);
        this.getLookControl().setLookAt(target, 30.0f, 30.0f);
    }

    private double ground(ServerLevel level, Vec3 p) {
        BlockPos pos = BlockPos.containing(p.x, this.getY() + 1.0, p.z);
        for (int k = 0; k < 6; k++) {
            if (!level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty()) {
                return pos.getY();
            }
            pos = pos.below();
        }
        return this.getY();
    }

    /** Klageschrei: Finsternis, Lähmung und Schwäche für alle ringsum. */
    void wail(ServerLevel level) {
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(WAIL_RADIUS),
                e -> this.foe(e) && e.distanceTo(this) <= WAIL_RADIUS)) {
            entity.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 120, 0), this);
            entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 1), this);
            entity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0), this);
        }
        for (int k = 0; k < 3; k++) {
            level.sendParticles(ParticleTypes.SCULK_SOUL, this.getX(), this.getY(0.8), this.getZ(), 12, 0.6 + k * 0.8, 0.4, 0.6 + k * 0.8, 0.02);
        }
        level.sendParticles(ParticleTypes.SONIC_BOOM, this.getX(), this.getY(0.8), this.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
        this.playSound(io.github.sirschrolli.kingdomsatwar.registry.ModSounds.WAILING_SPIRIT_WAIL.get(), 2.2f, 1.0f);
        this.playSound(SoundEvents.SOUL_ESCAPE.value(), 1.6f, 0.6f);
    }

    /** Lebensentzug: ein kalter Griff, der ihr das Leben des Opfers zuführt. */
    void drain(ServerLevel level, LivingEntity target) {
        if (this.distanceTo(target) > 3.2) {
            return;
        }
        if (target.hurtServer(level, this.damageSources().indirectMagic(this, this), 4.0f)) {
            this.heal(4.0f);
            Vec3 from = target.position().add(0.0, target.getBbHeight() * 0.6, 0.0);
            Vec3 to = this.position().add(0.0, this.getBbHeight() * 0.6, 0.0);
            for (int k = 0; k < 10; k++) {
                Vec3 at = from.lerp(to, k / 10.0);
                level.sendParticles(ParticleTypes.SOUL, at.x, at.y, at.z, 1, 0.05, 0.05, 0.05, 0.0);
            }
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 0), this);
        }
        this.playSound(SoundEvents.SOUL_ESCAPE.value(), 1.2f, 1.2f);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide() && this.random.nextInt(3) == 0) {
            // ein Hauch, der von ihrem Saum herabsinkt
            this.level().addParticle(ParticleTypes.WHITE_ASH, this.getRandomX(0.5), this.getY() + 0.2, this.getRandomZ(0.5), 0.0, -0.02, 0.0);
        }
    }

    @Override
    protected void checkFallDamage(double ya, boolean onGround, BlockState onState, BlockPos pos) {
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    /** Seit 4.0.4 eine eigene Stimme: leises Klagen und Seufzen, ein gehauchtes „ooh“ – statt der Laute der Plagegeister. */
    @Override
    protected SoundEvent getAmbientSound() {
        return io.github.sirschrolli.kingdomsatwar.registry.ModSounds.WAILING_SPIRIT.ambient().get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return io.github.sirschrolli.kingdomsatwar.registry.ModSounds.WAILING_SPIRIT.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return io.github.sirschrolli.kingdomsatwar.registry.ModSounds.WAILING_SPIRIT.death().get();
    }

    @Override
    public float getVoicePitch() {
        return 0.96f + this.random.nextFloat() * 0.08f;
    }
}
