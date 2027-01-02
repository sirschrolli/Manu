package io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.entity.monster.MonsterShot;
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
 * Schlickkrake (Versunken): ein kleiner Krake, an Land wie im Wasser zu Hause. Er hält ein paar Blöcke Abstand und spritzt Tinte (sie
 * blendet); kommt man ihm nicht nahe genug, greift er mit seinen Armen zu und zieht sein Opfer heran.
 */
public class SiltKraken extends DungeonMonster {
    private static final List<Skill> SKILLS = List.of(
            new Skill("ink", 70, 3.0, 10.0, 10, 6, true, true, (self, level, target) -> ((SiltKraken) self).ink(level, target)),
            new Skill("tentacle_grab", 120, 2.0, 7.0, 10, 14, true, true, (self, level, target) -> ((SiltKraken) self).grab(level, target)));

    public SiltKraken(EntityType<? extends SiltKraken> type, Level level) {
        super(type, level);
        this.xpReward = 8;
        this.setPathfindingMalus(PathType.WATER, 0.0f);
        this.moveControl = new SmoothSwimmingMoveControl<>(this, 85, 10, 0.1f, 0.6f, false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.26)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.FOLLOW_RANGE, 24.0);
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
    protected void registerOwnGoals() {
        this.goalSelector.addGoal(3, new KeepDistanceGoal(this, 3.0, 7.0, 1.0));
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new AmphibiousPathNavigation(this, level);
    }

    @Override
    protected void travelInWater(Vec3 input, double baseGravity, boolean isFalling, double oldY) {
        this.moveRelative(this.getSpeed(), input);
        this.move(MoverType.SELF, this.getDeltaMovement());
        this.setDeltaMovement(this.getDeltaMovement().scale(0.88));
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    /** Tinte: ein Batzen, der blendet. */
    void ink(ServerLevel level, LivingEntity target) {
        Vec3 from = this.position().add(0.0, this.getBbHeight() * 0.5, 0.0).add(this.toward(target).scale(0.5));
        Vec3 to = target.getEyePosition().subtract(0.0, 0.2, 0.0);
        int ticks = (int) Math.max(8, this.distanceTo(target) * 1.5);
        MonsterShot.shoot(level, this, MonsterShot.Kind.INK, from, MonsterShot.lob(from, to, ticks, 0.03), 2.0f);
        level.sendParticles(ParticleTypes.SQUID_INK, from.x, from.y, from.z, 10, 0.2, 0.2, 0.2, 0.05);
        this.playSound(SoundEvents.SQUID_SQUIRT, 1.2f, 0.8f);
    }

    /** Griff: die Arme schnellen vor, packen und ziehen heran. */
    void grab(ServerLevel level, LivingEntity target) {
        if (this.distanceTo(target) > 7.5 || !this.hasLineOfSight(target)) {
            return;
        }
        Vec3 from = this.position().add(0.0, 0.4, 0.0);
        Vec3 at = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
        for (int k = 0; k <= 12; k++) {
            Vec3 p = from.lerp(at, k / 12.0);
            level.sendParticles(ParticleTypes.SQUID_INK, p.x, p.y, p.z, 1, 0.02, 0.02, 0.02, 0.0);
        }
        if (target.hurtServer(level, this.damageSources().mobAttack(this), 3.0f)) {
            Vec3 pull = this.position().subtract(target.position()).multiply(1.0, 0.0, 1.0);
            double d = pull.length();
            if (d > 1.0e-3) {
                pull = pull.scale(Math.min(1.2, 0.35 + d * 0.12) / d);
                target.push(pull.x, 0.25, pull.z);
                target.needsSync = true;
            }
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1), this);
        }
        this.playSound(SoundEvents.SLIME_ATTACK, 1.0f, 0.6f);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide() && this.isInWater() && this.random.nextInt(4) == 0) {
            this.level().addParticle(ParticleTypes.BUBBLE, this.getRandomX(0.6), this.getY() + 0.8, this.getRandomZ(0.6), 0.0, 0.03, 0.0);
        }
    }

    /** Seine eigene Stimme (seit 4.0.3): Schmatzen und das „Plopp“ seiner Saugnäpfe. */
    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.SILT_KRAKEN.ambient().get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.SILT_KRAKEN.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.SILT_KRAKEN.death().get();
    }

    @Override
    public float getVoicePitch() {
        return 0.93f + this.random.nextFloat() * 0.14f;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(ModSounds.SILT_KRAKEN.step().get(), 0.3f, 1.0f);
    }
}
