package io.github.sirschrolli.kingdomsatwar.entity.creature.spider;

import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ein Junges der Wolfsspinne (seit 2.0): kaum so groß wie eine Hand. Reizt man die Mutter, springt ihre Brut ab und beißt, wen sie beißt; ist es vorbei, klettern
 * die Kleinen wieder auf ihren Rücken. Ohne die Mutter verkriechen sie sich bald. Gespeichert werden sie nicht.
 */
public class Broodling extends Monster implements SilkWalker {
    /** So lange (Ticks) beißen sie, dann wollen sie zurück; so lange leben sie höchstens. */
    public static final int BITES = 260;
    public static final int LIFE = 520;

    private @Nullable UUID mother;

    public Broodling(EntityType<? extends Broodling> type, Level level) {
        super(type, level);
        this.xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 2.0).add(Attributes.MOVEMENT_SPEED, 0.34).add(Attributes.ATTACK_DAMAGE, 1.0).add(Attributes.FOLLOW_RANGE, 20.0)
                .add(Attributes.STEP_HEIGHT, 1.0).add(Attributes.ATTACK_KNOCKBACK, 0.0);
    }

    /** Eines springt vom Rücken der Mutter ab. */
    public static Broodling leap(ServerLevel level, CrawlingSpider mother, Vec3 from, Vec3 speed, @Nullable LivingEntity prey) {
        Broodling small = io.github.sirschrolli.kingdomsatwar.registry.SpiderEntities.BROODLING.get().create(level, EntitySpawnReason.MOB_SUMMONED);
        small.mother = mother.getUUID();
        small.snapTo(from.x, from.y, from.z, level.getRandom().nextFloat() * 360.0f, 0.0f);
        small.setDeltaMovement(speed);
        if (prey != null) {
            small.setTarget(prey);
        }
        level.addFreshEntity(small);
        return small;
    }

    private @Nullable CrawlingSpider mother() {
        return this.mother != null && this.level() instanceof ServerLevel level && level.getEntity(this.mother) instanceof CrawlingSpider spider && spider.isAlive() ? spider : null;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new Return());
        this.goalSelector.addGoal(2, new LeapAtTargetGoal(this, 0.35f));
        this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.15, true));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0));
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new WallClimberNavigation(this, level);
    }

    @Override
    public boolean onClimbable() {
        return this.horizontalCollision;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(this.level() instanceof ServerLevel level) || !this.isAlive()) {
            return;
        }
        CrawlingSpider mother = this.mother();
        if (this.tickCount % 10 == 0 && this.getTarget() == null && this.tickCount < BITES && mother != null && mother.getTarget() != null) {
            this.setTarget(mother.getTarget());
        }
        if (this.tickCount > LIFE || mother == null && this.tickCount > BITES) {
            level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 0.1, this.getZ(), 3, 0.1, 0.05, 0.1, 0.01);
            this.discard();
        }
    }

    /** Will es zurück zur Mutter? */
    private boolean homesick() {
        return this.tickCount > BITES || this.tickCount > 80 && this.getTarget() == null;
    }

    /** Zurück auf den Rücken der Mutter. */
    private final class Return extends Goal {
        private int plan;

        Return() {
            this.setFlags(java.util.EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return Broodling.this.homesick() && Broodling.this.mother() != null;
        }

        @Override
        public void start() {
            Broodling.this.setTarget(null);
            this.plan = 0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            CrawlingSpider mother = Broodling.this.mother();
            if (mother == null) {
                return;
            }
            if (Broodling.this.distanceToSqr(mother) < 1.7 * 1.7) {
                mother.motor().mounts();
                Broodling.this.discard();
                return;
            }
            if (--this.plan <= 0) {
                this.plan = 8;
                Broodling.this.getNavigation().moveTo(mother, 1.25);
            }
        }
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void dropAllDeathLoot(ServerLevel level, DamageSource source) {}

    @Override
    public boolean shouldDropExperience() {
        return false;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SPIDER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SPIDER_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        if (this.random.nextInt(4) == 0) {
            this.playSound(SoundEvents.SPIDER_STEP, 0.05f, 1.9f);
        }
    }

    @Override
    public float getVoicePitch() {
        return 1.7f + this.random.nextFloat() * 0.3f;
    }

    @Override
    protected float getSoundVolume() {
        return 0.35f;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        return other instanceof SilkWalker || super.considersEntityAsAlly(other);
    }
}
