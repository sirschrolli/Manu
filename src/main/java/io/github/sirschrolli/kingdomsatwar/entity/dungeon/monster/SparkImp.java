package io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.entity.monster.MonsterShot;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Funkenkobold (Schmiede): klein, flink, feuerfest. Er hält Abstand und wirft Funken, die in Brand setzen; kommt man ihm zu nahe, springt
 * er mit einem Satz zurück. Stirbt er, zerstiebt er in einem Funkenregen.
 */
public class SparkImp extends DungeonMonster {
    private static final List<Skill> SKILLS = List.of(
            new Skill("spark", 30, 2.0, 14.0, 8, 4, true, true, (self, level, target) -> ((SparkImp) self).spark(level, target)),
            new Skill("hop_back", 60, 0.0, 3.0, 2, 8, false, false, (self, level, target) -> ((SparkImp) self).hop(target)));

    public SparkImp(EntityType<? extends SparkImp> type, Level level) {
        super(type, level);
        this.xpReward = 8;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 14.0)
                .add(Attributes.MOVEMENT_SPEED, 0.33)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.FOLLOW_RANGE, 28.0)
                .add(Attributes.STEP_HEIGHT, 1.0);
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
    protected void registerOwnGoals() {
        this.goalSelector.addGoal(3, new KeepDistanceGoal(this, 4.0, 10.0, 1.1));
    }

    /** Ein Funke, gerade und schnell. */
    void spark(ServerLevel level, LivingEntity target) {
        Vec3 hand = this.position().add(0.0, this.getBbHeight() * 0.7, 0.0).add(this.toward(target).scale(0.4));
        Vec3 aim = target.getEyePosition().subtract(0.0, 0.5, 0.0).subtract(hand);
        Vec3 v = aim.normalize().scale(1.05).add(0.0, aim.length() * 0.008, 0.0);
        MonsterShot.shoot(level, this, MonsterShot.Kind.SPARK, hand, v, 3.0f);
        this.playSound(SoundEvents.FIRECHARGE_USE, 0.8f, 1.6f + this.random.nextFloat() * 0.2f);
    }

    /** Ein Satz zurück, weg vom Ziel. */
    void hop(LivingEntity target) {
        Vec3 away = this.toward(target).scale(-1.0);
        float turn = (this.random.nextFloat() - 0.5f) * 1.2f;
        Vec3 dir = away.yRot(turn);
        this.setDeltaMovement(dir.x * 0.8, 0.45, dir.z * 0.8);
        this.needsSync = true;
        this.playSound(ModSounds.SPARK_IMP.ambient().get(), 0.8f, 1.15f);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        // die Funkenquaste an seinem Schwanz sprüht
        if (this.level().isClientSide() && this.random.nextInt(3) == 0) {
            float yaw = this.yBodyRot * Mth.DEG_TO_RAD;
            double bx = Mth.sin(yaw) * 0.45;
            double bz = -Mth.cos(yaw) * 0.45;
            this.level().addParticle(ParticleTypes.SMALL_FLAME, this.getX() + bx, this.getY() + 0.95, this.getZ() + bz, 0.0, 0.01, 0.0);
        }
    }

    @Override
    protected void tickDeath() {
        super.tickDeath();
        if (this.deathTime == 2 && this.level().isClientSide()) {
            for (int k = 0; k < 24; k++) {
                this.level().addParticle(ParticleTypes.FLAME, this.getX(), this.getY(0.5), this.getZ(), (this.random.nextDouble() - 0.5) * 0.3,
                        this.random.nextDouble() * 0.3, (this.random.nextDouble() - 0.5) * 0.3);
            }
        }
    }

    /** Seine eigene Stimme (seit 4.0.3): ein boshaftes Kichern, Funken; im Tod verzischt er. */
    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.SPARK_IMP.ambient().get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.SPARK_IMP.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.SPARK_IMP.death().get();
    }

    @Override
    public float getVoicePitch() {
        return 0.92f + this.random.nextFloat() * 0.16f;
    }
}
