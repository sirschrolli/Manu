package io.github.sirschrolli.kingdomsatwar.entity.hunt;

import io.github.sirschrolli.kingdomsatwar.entity.miniboss.MiniBossCore;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ein Geisterreiter der Wilden Jagd (3.5.2) – der Wilde Jäger selbst ({@link WildHuntsmanEntity}) oder einer seiner Reiter
 * ({@link GhostRiderEntity}). Ross und Reiter sind ein Wesen: Es reitet durch die Luft, ohne Schwere, durch Laub und Fels hindurch,
 * kennt keinen Fallschaden und keinen Blitz. Beim Erscheinen wird es langsam sichtbar; wenn die Jagd weiterzieht, steigt es auf
 * und verblasst.
 */
public abstract class SpectralRider extends Monster {
    /** Haltung (für das Aussehen): nichts, Sturmritt (Spieß gesenkt), Wurf (Spieß gen Himmel), Horn, Mitreißen (nach unten greifen). */
    public static final byte POSE_NONE = 0, POSE_CHARGE = 1, POSE_THROW = 2, POSE_HORN = 3, POSE_SNATCH = 4;
    public static final byte EVENT_SWING = 124;
    /** So lange steigt ein Reiter auf und verblasst, wenn die Jagd weiterzieht. */
    public static final int LEAVE_TICKS = 40;
    private static final EntityDataAccessor<Byte> DATA_POSE = SynchedEntityData.defineId(SpectralRider.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> DATA_LEAVING = SynchedEntityData.defineId(SpectralRider.class, EntityDataSerializers.BOOLEAN);

    /** Ein Stoß mit dem Spieß (für das Aussehen). */
    public final AnimationState swingAnimation = new AnimationState();
    // im Client: Haltung, Galopp, Neigung, Sichtbarkeit
    private float poseAmount;
    private float poseAmountO;
    private byte lastPose;
    private float gallop;
    private float gallopO;
    private float pitch;
    private float pitchO;
    private float fade;
    private float fadeO;
    // auf dem Server
    private int leaving = -1;
    /** Aus dem Spielstand geladen (die Jagd von damals ist vorbei). */
    protected boolean fromDisk;

    protected SpectralRider(EntityType<? extends SpectralRider> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_POSE, POSE_NONE);
        builder.define(DATA_LEAVING, false);
    }

    public byte riderPose() {
        return this.entityData.get(DATA_POSE);
    }

    protected void setRiderPose(byte pose) {
        this.entityData.set(DATA_POSE, pose);
    }

    /** Zieht es gerade davon (steigt auf und verblasst)? */
    public boolean isLeaving() {
        return this.entityData.get(DATA_LEAVING);
    }

    // =====================================================================================
    // Geisterflug
    // =====================================================================================

    @Override
    public void tick() {
        this.noPhysics = true;
        super.tick();
        this.noPhysics = false;
        this.setNoGravity(true);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!this.level().isClientSide()) {
            return;
        }
        byte pose = this.riderPose();
        this.poseAmountO = this.poseAmount;
        if (pose != POSE_NONE && pose != this.lastPose) {
            this.lastPose = pose;
            this.poseAmountO = this.poseAmount = Math.min(this.poseAmount, 0.3f);
        }
        this.poseAmount = pose == POSE_NONE ? Math.max(0.0f, this.poseAmount - 0.12f) : Math.min(1.0f, this.poseAmount + 0.18f);
        double dx = this.getX() - this.xo;
        double dy = this.getY() - this.yo;
        double dz = this.getZ() - this.zo;
        double h = Math.sqrt(dx * dx + dz * dz);
        this.gallopO = this.gallop;
        this.gallop = Mth.lerp(0.2f, this.gallop, (float) Math.min(1.0, h / 0.4 + 0.25));
        this.pitchO = this.pitch;
        float want = (float) Mth.clamp(Mth.atan2(dy, Math.max(h, 0.2)) * Mth.RAD_TO_DEG, -30.0, 30.0);
        this.pitch = Mth.lerp(0.15f, this.pitch, want);
        this.fadeO = this.fade;
        this.fade = this.isLeaving() ? Math.max(0.0f, this.fade - 1.2f / LEAVE_TICKS) : Math.min(1.0f, this.fade + 0.05f);
        if (this.fade > 0.3f) {
            Spectral.trail(this.level(), this, this.getBbWidth());
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.tickCount % 40 == 0 && this.getDeltaMovement().horizontalDistance() > 0.25 && !this.isLeaving()) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.WILD_HUNT_GALLOP.get(), SoundSource.HOSTILE, 1.3f,
                    0.9f + this.random.nextFloat() * 0.2f);
        }
    }

    /** Die Jagd zieht weiter: aufsteigen und verblassen (nach {@link #LEAVE_TICKS} ist der Reiter fort). */
    public void beginLeaving() {
        if (this.leaving >= 0) {
            return;
        }
        this.leaving = 0;
        this.entityData.set(DATA_LEAVING, true);
        this.setRiderPose(POSE_NONE);
        this.setTarget(null);
    }

    /** Während des Abzugs: steigt auf und fort; gibt {@code true} zurück, solange er abzieht. */
    protected boolean tickLeaving(ServerLevel level) {
        if (this.leaving < 0) {
            return false;
        }
        if (++this.leaving > LEAVE_TICKS) {
            Spectral.vanish(level, this);
            return true;
        }
        Vec3 ahead = Vec3.directionFromRotation(0.0f, this.getYRot()).scale(0.7).add(0.0, 0.4, 0.0);
        this.setDeltaMovement(this.getDeltaMovement().lerp(ahead, 0.2));
        Spectral.faceMotion(this);
        return true;
    }

    /** Ein Ziel der Jagd: wer kämpfen kann, keine Monster, nicht die Jagd selbst. */
    public static boolean prey(LivingEntity e) {
        if (!e.isAlive() || e.isSpectator() || e instanceof SpectralRider || e instanceof GhostHoundEntity) {
            return false;
        }
        if (e instanceof Player player) {
            return MiniBossCore.fighter(player);
        }
        return !(e instanceof Enemy);
    }

    /** Ein Sturz durch die Luft: trifft jeden (einmal), der im Weg ist. Gibt die Zahl der Getroffenen zurück. */
    protected int sweep(ServerLevel level, Set<UUID> hit, double reach, float damage, double knock) {
        AABB box = this.getBoundingBox().inflate(reach, reach * 0.6, reach);
        int n = 0;
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box, SpectralRider::prey)) {
            if (hit.add(victim.getUUID()) && victim.hurtServer(level, this.damageSources().mobAttack(this), damage)) {
                MiniBossCore.knock(victim, this.position(), knock, 0.45);
                n++;
            }
        }
        return n;
    }

    /** Ein Stoß mit dem Spieß. */
    protected boolean strike(ServerLevel level, LivingEntity victim, float damage) {
        level.broadcastEntityEvent(this, EVENT_SWING);
        level.playSound(null, this.getX(), this.getY(), this.getZ(), net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE,
                1.0f, 0.7f);
        if (victim.hurtServer(level, this.damageSources().mobAttack(this), damage)) {
            MiniBossCore.knock(victim, this.position(), 0.7, 0.3);
            return true;
        }
        return false;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == EVENT_SWING) {
            this.swingAnimation.start(this.tickCount);
        } else {
            super.handleEntityEvent(id);
        }
    }

    // =====================================================================================
    // Was Geistern nichts anhaben kann
    // =====================================================================================

    @Override
    public boolean causeFallDamage(double fallDistance, float damageModifier, DamageSource damageSource) {
        return false;
    }

    @Override
    protected void checkFallDamage(double ya, boolean onGround, BlockState onState, BlockPos pos) {}

    @Override
    public void thunderHit(ServerLevel level, LightningBolt bolt) {}

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void pushEntities() {}

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        return other instanceof SpectralRider || other instanceof GhostHoundEntity || super.considersEntityAsAlly(other);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.fromDisk = true;
    }

    // =====================================================================================
    // Klänge
    // =====================================================================================

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return ModSounds.WILD_HUNT_WAIL.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 160;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.WILD_HUNT_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.WILD_HUNT_DEATH.get();
    }

    @Override
    protected float getSoundVolume() {
        return 1.6f;
    }

    // =====================================================================================
    // Für das Aussehen (im Client)
    // =====================================================================================

    public byte shownPose() {
        return this.lastPose;
    }

    public float poseAmount(float partialTick) {
        return Mth.lerp(partialTick, this.poseAmountO, this.poseAmount);
    }

    public float gallop(float partialTick) {
        return Mth.lerp(partialTick, this.gallopO, this.gallop);
    }

    public float flightPitch(float partialTick) {
        return Mth.lerp(partialTick, this.pitchO, this.pitch);
    }

    public float fade(float partialTick) {
        return Mth.lerp(partialTick, this.fadeO, this.fade);
    }
}
