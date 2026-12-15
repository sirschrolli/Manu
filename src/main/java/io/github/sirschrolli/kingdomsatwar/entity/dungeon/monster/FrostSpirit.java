package io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.entity.monster.MonsterShot;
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
 * Frostgeist (Eis): ein schwebender Geist aus Eis, der Abstand hält. Er schleudert Eissplitter im Fächer (sie verlangsamen und lassen
 * frieren); kommt man ihm zu nahe, haucht er einen Frostatem, der vor ihm alles vereist.
 */
public class FrostSpirit extends DungeonMonster {
    public static final double BREATH_RANGE = 5.0;
    private static final List<Skill> SKILLS = List.of(
            new Skill("ice_shards", 45, 2.5, 16.0, 8, 8, true, true, (self, level, target) -> ((FrostSpirit) self).shards(level, target)),
            new Skill("frost_breath", 160, 0.0, BREATH_RANGE, 19, 30, true, true, (self, level, target) -> ((FrostSpirit) self).breath(level, 0)));
    private float orbit;

    public FrostSpirit(EntityType<? extends FrostSpirit> type, Level level) {
        super(type, level);
        this.xpReward = 12;
        this.moveControl = new FlyingMoveControl<>(this, 20, true);
        this.setNoGravity(true);
        this.orbit = this.random.nextFloat() * Mth.TWO_PI;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 24.0)
                .add(Attributes.FLYING_SPEED, 0.45)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.ARMOR, 4.0)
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
            if (this.tickCount % 80 == 0 || !this.getMoveControl().hasWanted()) {
                Vec3 p = this.position().add((this.random.nextDouble() - 0.5) * 10.0, (this.random.nextDouble() - 0.5) * 2.0,
                        (this.random.nextDouble() - 0.5) * 10.0);
                this.getMoveControl().setWantedPosition(p.x, p.y, p.z, 0.5);
            }
            return;
        }
        if (this.rooted()) {
            this.getMoveControl().setWantedPosition(this.getX(), this.getY(), this.getZ(), 0.0);
            return;
        }
        // er hält Abstand (etwa sechs Blöcke) und zieht langsam Kreise, eine Mannslänge über dem Boden
        double d = this.distanceTo(target);
        this.orbit += 0.025f;
        Vec3 away = this.position().subtract(target.position()).multiply(1.0, 0.0, 1.0);
        float base = away.lengthSqr() < 1.0e-4 ? this.orbit : (float) Math.atan2(away.z, away.x);
        float angle = base + 0.35f;
        double radius = d < 3.5 ? 7.0 : 6.0;
        Vec3 want = target.position().add(Mth.cos(angle) * radius, 1.6 + Mth.sin(this.tickCount * 0.05f) * 0.4, Mth.sin(angle) * radius);
        this.getMoveControl().setWantedPosition(want.x, want.y, want.z, d > 10.0 ? 1.0 : 0.75);
        this.getLookControl().setLookAt(target, 30.0f, 30.0f);
    }

    /** Eissplitter: drei im Fächer. */
    void shards(ServerLevel level, LivingEntity target) {
        Vec3 from = this.position().add(0.0, this.getBbHeight() * 0.7, 0.0).add(this.toward(target).scale(0.6));
        Vec3 aim = target.getEyePosition().subtract(0.0, 0.35, 0.0).subtract(from).normalize();
        for (int k = -1; k <= 1; k++) {
            Vec3 v = aim.yRot((float) Math.toRadians(k * 8.0)).scale(1.0);
            MonsterShot.shoot(level, this, MonsterShot.Kind.FROST, from, v, 3.0f);
        }
        this.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.5f, 0.6f);
        this.playSound(SoundEvents.GLASS_BREAK, 0.6f, 1.6f);
    }

    /** Frostatem: ein Kegel vor ihm, eine Weile lang (jeden dritten Tick). */
    void breath(ServerLevel level, int tick) {
        Vec3 look = this.getLookAngle();
        Vec3 mouth = this.position().add(0.0, this.getBbHeight() * 0.8, 0.0).add(look.scale(0.5));
        for (int k = 0; k < 6; k++) {
            double r = 0.5 + this.random.nextDouble() * BREATH_RANGE;
            Vec3 spread = new Vec3(this.random.nextGaussian(), this.random.nextGaussian(), this.random.nextGaussian()).scale(r * 0.16);
            Vec3 at = mouth.add(look.scale(r)).add(spread);
            level.sendParticles(ParticleTypes.SNOWFLAKE, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
            if (k % 2 == 0) {
                level.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 1, 0.05, 0.05, 0.05, 0.01);
            }
        }
        if (tick % 3 != 0) {
            return;
        }
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(BREATH_RANGE),
                e -> this.foe(e) && e.distanceTo(this) <= BREATH_RANGE + 0.5)) {
            Vec3 to = entity.position().add(0.0, entity.getBbHeight() * 0.5, 0.0).subtract(mouth);
            if (to.lengthSqr() > 1.0e-4 && to.normalize().dot(look) < Math.cos(Math.toRadians(32.0))) {
                continue;
            }
            if (entity.hurtServer(level, this.damageSources().freeze(), 1.5f)) {
                entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1), this);
                entity.setTicksFrozen(Math.min(entity.getTicksRequiredToFreeze() + 80, entity.getTicksFrozen() + 14));
            }
        }
        if (tick == 0) {
            this.playSound(ModSounds.FROST_SPIRIT.ambient().get(), 2.0f, 0.85f);
            this.playSound(SoundEvents.POWDER_SNOW_BREAK, 1.5f, 0.6f);
        }
    }

    @Override
    protected void channel(int index, ServerLevel level, LivingEntity target, int tick) {
        if (index == 1 && tick < 28) {
            this.breath(level, tick);
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide() && this.random.nextInt(3) == 0) {
            // Schnee rieselt von ihm herab
            this.level().addParticle(ParticleTypes.SNOWFLAKE, this.getRandomX(0.6), this.getY() + this.random.nextDouble() * 1.4,
                    this.getRandomZ(0.6), 0.0, -0.03, 0.0);
        }
    }

    @Override
    public boolean canFreeze() {
        return false;
    }

    @Override
    protected void checkFallDamage(double ya, boolean onGround, BlockState onState, BlockPos pos) {
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    /** Seine eigene Stimme (seit 4.0.3): ein kalter Hauch zwischen knisterndem Eis; im Tod zerspringt er. */
    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.FROST_SPIRIT.ambient().get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.FROST_SPIRIT.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.FROST_SPIRIT.death().get();
    }

    @Override
    public float getVoicePitch() {
        return 0.93f + this.random.nextFloat() * 0.14f;
    }
}
