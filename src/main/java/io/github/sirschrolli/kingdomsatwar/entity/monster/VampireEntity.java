package io.github.sirschrolli.kingdomsatwar.entity.monster;

import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.rules.WorldModes;
import io.github.sirschrolli.kingdomsatwar.vampire.Vampirism;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FleeSunGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RestrictSunGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Vampir (seit 2.0, nur im Vampir-Modus): ein bleicher Edelmann in schwarzem Mantel mit hohem, blutrot gefüttertem Kragen,
 * glühend roten Augen und Fangzähnen. Er jagt nachts – Spieler, Dorfbewohner und Soldaten, nie aber seinesgleichen (einen
 * Spieler, der selbst Vampir ist, lässt er in Ruhe). Er beißt: jeder Biss stillt die Hälfte des Schadens als Leben. Ist sein
 * Opfer einige Schritte entfernt, löst er sich in Schatten und Fledermausflügel auf und taucht <b>hinter</b> ihm wieder auf
 * (Schattenschritt) – und beißt sofort zu. Die Sonne verbrennt ihn, also meidet er sie; Bann (Smite) trifft ihn wie alle
 * Untoten. Wen er tötet, der kehrt als Vampir zurück (siehe {@link Vampirism}).
 */
public class VampireEntity extends Monster {
    public static final byte EVENT_BITE = 70;
    public static final byte EVENT_VANISH = 71;
    public static final byte EVENT_APPEAR = 72;
    /** So viel des Schadens stillt ein Biss als Leben. */
    public static final float BITE_HEAL = 0.5f;
    /** So lange (Ticks) dauert das Verschwinden vor dem Schattenschritt. */
    public static final int VANISH_TICKS = 8;

    public final AnimationState biteAnimation = new AnimationState();
    public final AnimationState vanishAnimation = new AnimationState();
    public final AnimationState appearAnimation = new AnimationState();
    private int stepCooldown = 60;
    private int vanishTicks;
    private int ambushTicks;
    private @Nullable Vec3 stepTo;

    public VampireEntity(EntityType<? extends VampireEntity> type, Level level) {
        super(type, level);
        this.xpReward = 14;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 34.0)
                .add(Attributes.MOVEMENT_SPEED, 0.31)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.ARMOR, 3.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.2)
                .add(Attributes.FOLLOW_RANGE, 36.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        // er meidet die Sonne – und brennt er, flieht er in den Schatten
        this.goalSelector.addGoal(1, new RestrictSunGoal(this));
        this.goalSelector.addGoal(2, new FleeSunGoal(this, 1.2));
        this.goalSelector.addGoal(3, new ShadowStepGoal(this));
        this.goalSelector.addGoal(4, new MeleeAttackGoal(this, 1.15, false));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12.0f));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, VampireEntity.class));
        // seinesgleichen jagt er nicht
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true, (target, level) -> !Vampirism.isVampire(target)));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, false));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerEntity.class, false));
        this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, SoldierEntity.class, true));
    }

    @Override
    public @Nullable LivingEntity getTarget() {
        LivingEntity target = super.getTarget();
        // wer inzwischen selbst Vampir ist, ist kein Opfer mehr (es sei denn, er hat ihn angegriffen)
        if (target != null && Vampirism.isVampire(target) && this.getLastHurtByMob() != target) {
            return null;
        }
        return target;
    }

    /** Seinesgleichen stört er nicht im Sarg. */
    @Override
    public boolean isPreventingPlayerRest(ServerLevel level, Player player) {
        return !Vampirism.isVampire(player) && super.isPreventingPlayerRest(level, player);
    }

    /** Verschwindet er gerade (vor dem Schattenschritt)? */
    public boolean isVanishing() {
        return this.vanishTicks > 0;
    }

    /** Für Tests und die Vorführung: sofort ein Schattenschritt hinter dieses Ziel. */
    public boolean forceShadowStep(LivingEntity target) {
        Vec3 spot = this.behind(target);
        if (spot == null) {
            return false;
        }
        this.stepTo = spot;
        this.vanishTicks = 1;
        this.level().broadcastEntityEvent(this, EVENT_VANISH);
        return true;
    }

    /** Für die Vorführung: das Beißen. */
    public void forceBite() {
        this.level().broadcastEntityEvent(this, EVENT_BITE);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.stepCooldown > 0) {
            this.stepCooldown--;
        }
        // der Schattenschritt: erst löst er sich auf, dann steht er hinter dem Opfer
        if (this.vanishTicks > 0) {
            this.getNavigation().stop();
            this.vanishTicks--;
            if (this.random.nextInt(2) == 0) {
                level.sendParticles(ParticleTypes.SQUID_INK, this.getX(), this.getY(0.6), this.getZ(), 3, 0.3, 0.5, 0.3, 0.01);
            }
            if (this.vanishTicks == 0 && this.stepTo != null) {
                this.arrive(level, this.stepTo);
                this.stepTo = null;
            }
        }
        // gleich nach dem Schattenschritt beißt er zu
        if (this.ambushTicks > 0 && --this.ambushTicks == 0) {
            LivingEntity target = this.getTarget();
            if (target != null && target.isAlive() && this.distanceToSqr(target) < 6.25) {
                this.lookAt(target, 360.0f, 30.0f);
                this.doHurtTarget(level, target);
            }
        }
    }

    private void arrive(ServerLevel level, Vec3 to) {
        Vec3 from = this.position();
        smoke(level, from);
        level.playSound(null, from.x, from.y, from.z, SoundEvents.BAT_TAKEOFF, SoundSource.HOSTILE, 1.0f, 0.75f);
        this.teleportTo(to.x, to.y, to.z);
        LivingEntity target = this.getTarget();
        if (target != null) {
            this.lookAt(target, 360.0f, 90.0f);
            this.setYHeadRot(this.getYRot());
            this.setYBodyRot(this.getYRot());
        }
        smoke(level, to);
        level.playSound(null, to.x, to.y, to.z, SoundEvents.PHANTOM_FLAP, SoundSource.HOSTILE, 1.2f, 0.6f);
        level.broadcastEntityEvent(this, EVENT_APPEAR);
        this.ambushTicks = 6;
        this.stepCooldown = 140 + this.random.nextInt(100);
    }

    private static void smoke(ServerLevel level, Vec3 at) {
        level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 1.0, at.z, 16, 0.35, 0.6, 0.35, 0.02);
        level.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y + 1.0, at.z, 18, 0.4, 0.7, 0.4, 0.04);
        level.sendParticles(new DustParticleOptions(0x8A0A1A, 1.2f), at.x, at.y + 1.0, at.z, 14, 0.4, 0.7, 0.4, 0.0);
    }

    /** Ein freier Platz hinter dem Ziel (oder seitlich dahinter), auf festem Grund; {@code null}, wenn keiner frei ist. */
    @Nullable Vec3 behind(LivingEntity target) {
        Level level = this.level();
        float yaw = target.getYRot() * Mth.DEG_TO_RAD;
        Vec3 back = new Vec3(Mth.sin(yaw), 0.0, -Mth.cos(yaw));            // entgegen der Blickrichtung
        for (float turn : new float[] {0.0f, 0.6f, -0.6f, 1.2f, -1.2f}) {
            double cos = Math.cos(turn);
            double sin = Math.sin(turn);
            Vec3 dir = new Vec3(back.x * cos - back.z * sin, 0.0, back.x * sin + back.z * cos);
            for (double dist : new double[] {1.6, 2.4}) {
                double x = target.getX() + dir.x * dist;
                double z = target.getZ() + dir.z * dist;
                for (int dy : new int[] {0, 1, -1}) {
                    BlockPos feet = BlockPos.containing(x, target.getY() + dy, z);
                    BlockPos below = feet.below();
                    BlockState ground = level.getBlockState(below);
                    if (ground.getCollisionShape(level, below).isEmpty() || !ground.isFaceSturdy(level, below, Direction.UP)) {
                        continue;
                    }
                    Vec3 spot = new Vec3(x, feet.getY(), z);
                    AABB box = this.getDimensions(this.getPose()).makeBoundingBox(spot);
                    if (level.noCollision(this, box) && !level.containsAnyLiquid(box)) {
                        return spot;
                    }
                }
            }
        }
        return null;
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        level.broadcastEntityEvent(this, EVENT_BITE);
        float before = target instanceof LivingEntity living ? living.getHealth() : 0.0f;
        boolean hit = super.doHurtTarget(level, target);
        if (hit && target instanceof LivingEntity living) {
            // der Biss stillt seinen Durst
            float dealt = Math.max(0.0f, before - living.getHealth());
            this.heal(dealt * BITE_HEAL);
            level.sendParticles(new DustParticleOptions(0x9A0A1E, 1.0f), living.getX(), living.getY(0.75), living.getZ(), 8, 0.2, 0.25, 0.2, 0.0);
            this.playSound(SoundEvents.GENERIC_DRINK.value(), 0.6f, 0.7f);
        }
        return hit;
    }

    @Override
    public void handleEntityEvent(byte id) {
        switch (id) {
            case EVENT_BITE -> this.biteAnimation.start(this.tickCount);
            case EVENT_VANISH -> {
                this.vanishAnimation.start(this.tickCount);
                this.vanishTicks = VANISH_TICKS;
            }
            case EVENT_APPEAR -> {
                this.vanishAnimation.stop();
                this.vanishTicks = 0;
                this.appearAnimation.start(this.tickCount);
            }
            default -> super.handleEntityEvent(id);
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide()) {
            if (this.vanishTicks > 0) {
                this.vanishTicks--;
            }
            // nachts zieht ein feiner roter Dunst um ihn
            if (this.level().isDarkOutside() && this.random.nextInt(14) == 0) {
                this.level().addParticle(new DustParticleOptions(0x6A0A14, 0.6f), this.getRandomX(0.6), this.getRandomY(), this.getRandomZ(0.6), 0.0, 0.01, 0.0);
            }
        }
    }

    /** Nur im Vampir-Modus, nachts (oder aus einem Spawner). */
    public static boolean checkVampireSpawnRules(EntityType<? extends Monster> type, ServerLevelAccessor level, EntitySpawnReason reason,
            BlockPos pos, RandomSource random) {
        if (!Monster.checkMonsterSpawnRules(type, level, reason, pos, random)) {
            return false;
        }
        if (EntitySpawnReason.isSpawner(reason)) {
            return true;
        }
        Level world = level.getLevel();
        return WorldModes.vampire(world) && world.isDarkOutside();
    }

    // ------------------------------------------------------------------ Geräusche (die eines Edelmanns, der keiner mehr ist)

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return SoundEvents.ILLUSIONER_AMBIENT;
    }

    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * 0.8f;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.EVOKER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ILLUSIONER_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 0.12f, 1.4f);
        super.playStepSound(pos, state);
    }

    // ------------------------------------------------------------------ Ziele

    /** Ist das Opfer vier bis 16 Blöcke entfernt, löst er sich auf und tritt hinter ihm aus dem Schatten. */
    private static final class ShadowStepGoal extends Goal {
        private final VampireEntity vampire;

        ShadowStepGoal(VampireEntity vampire) {
            this.vampire = vampire;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.vampire.getTarget();
            if (target == null || !target.isAlive() || this.vampire.stepCooldown > 0 || this.vampire.vanishTicks > 0) {
                return false;
            }
            double d = this.vampire.distanceToSqr(target);
            return d > 16.0 && d < 256.0 && this.vampire.hasLineOfSight(target) && this.vampire.random.nextInt(8) == 0;
        }

        @Override
        public void start() {
            LivingEntity target = this.vampire.getTarget();
            if (target == null) {
                return;
            }
            Vec3 spot = this.vampire.behind(target);
            if (spot == null) {
                this.vampire.stepCooldown = 40;
                return;
            }
            this.vampire.stepTo = spot;
            this.vampire.vanishTicks = VANISH_TICKS;
            this.vampire.level().broadcastEntityEvent(this.vampire, EVENT_VANISH);
            this.vampire.playSound(SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1.0f, 0.7f);
        }

        @Override
        public boolean canContinueToUse() {
            return this.vampire.vanishTicks > 0;
        }

        @Override
        public void tick() {
            this.vampire.getNavigation().stop();
        }
    }
}
