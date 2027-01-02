package io.github.sirschrolli.kingdomsatwar.entity.hunt;

import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ein Geisterhund der Wilden Jagd (3.5.2): fahl und halb durchscheinend, mit blutroten Ohren und glühenden Augen. Die Meute läuft
 * dem Zug voraus durch die Luft; auf der Jagd hetzt sie das Wild, kreist um es und fährt immer wieder heran, um zu beißen (der Biss
 * ist kalt und macht langsam). Wer unter einem Dach ist, den umkreist sie nur. Ohne den Jäger verweht sie. Keine Beute.
 */
public class GhostHoundEntity extends Monster {
    public static final float BITE_DAMAGE = 3.0f;
    public static final byte EVENT_BITE = 124;
    private static final EntityDataAccessor<Boolean> DATA_LEAVING = SynchedEntityData.defineId(GhostHoundEntity.class, EntityDataSerializers.BOOLEAN);

    public final AnimationState biteAnimation = new AnimationState();
    private @Nullable UUID leader;
    private int slot;
    private int missing;
    private int biteCooldown = 20;
    private int leaving = -1;
    private boolean fromDisk;
    // im Client
    private float gallop;
    private float gallopO;
    private float fade;
    private float fadeO;

    public GhostHoundEntity(EntityType<? extends GhostHoundEntity> type, Level level) {
        super(type, level);
        this.xpReward = 0;
        this.setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 16.0)
                .add(Attributes.ATTACK_DAMAGE, BITE_DAMAGE)
                .add(Attributes.MOVEMENT_SPEED, 0.35)
                .add(Attributes.FOLLOW_RANGE, 48.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_LEAVING, false);
    }

    /** Er läuft in der Meute dieses Jägers (an dieser Stelle im Zug). */
    public void follow(WildHuntsmanEntity huntsman, int slot) {
        this.leader = huntsman.getUUID();
        this.slot = slot;
    }

    public boolean isLeaving() {
        return this.entityData.get(DATA_LEAVING);
    }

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
        double dx = this.getX() - this.xo;
        double dz = this.getZ() - this.zo;
        this.gallopO = this.gallop;
        this.gallop = Mth.lerp(0.25f, this.gallop, (float) Math.min(1.0, Math.sqrt(dx * dx + dz * dz) / 0.35 + 0.2));
        this.fadeO = this.fade;
        this.fade = this.isLeaving() ? Math.max(0.0f, this.fade - 0.05f) : Math.min(1.0f, this.fade + 0.06f);
        if (this.fade > 0.3f && this.random.nextInt(4) == 0) {
            this.level().addParticle(net.minecraft.core.particles.ParticleTypes.WHITE_ASH, this.getRandomX(0.6), this.getY() + 0.2,
                    this.getRandomZ(0.6), 0.0, 0.0, 0.0);
        }
    }

    private @Nullable WildHuntsmanEntity leader(ServerLevel level) {
        return this.leader != null && level.getEntity(this.leader) instanceof WildHuntsmanEntity h ? h : null;
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.leaving >= 0) {
            if (++this.leaving > 24) {
                Spectral.vanish(level, this);
                return;
            }
            Vec3 ahead = Vec3.directionFromRotation(0.0f, this.getYRot()).scale(0.6).add(0.0, 0.35, 0.0);
            this.setDeltaMovement(this.getDeltaMovement().lerp(ahead, 0.25));
            Spectral.faceMotion(this);
            return;
        }
        if (this.biteCooldown > 0) {
            this.biteCooldown--;
        }
        WildHuntsmanEntity boss = this.leader(level);
        if (boss == null || boss.isLeavingHunt() || this.fromDisk) {
            if (boss != null || this.fromDisk || ++this.missing > 20) {
                this.leave();
            }
            this.setDeltaMovement(this.getDeltaMovement().scale(0.8));
            return;
        }
        this.missing = 0;
        LivingEntity prey = boss.phase() == WildHuntsmanEntity.PHASE_HUNT ? boss.quarry(level) : null;
        if (prey == null) {
            Spectral.steer(this, boss.formation(this.slot, true), 0.8, 0.3);
            Spectral.faceYaw(this, Mth.approachDegrees(this.getYRot(), boss.getYRot(), 12.0f));
            return;
        }
        this.setTarget(prey);
        if (!Spectral.underSky(prey)) {
            // unter einem Dach: die Meute kreist darüber und bellt
            float angle = this.tickCount * 0.08f + this.slot * 1.6f;
            Vec3 over = new Vec3(prey.getX() + Mth.cos(angle) * 3.0, Spectral.ground(level, prey.getX(), prey.getZ()) + 2.5,
                    prey.getZ() + Mth.sin(angle) * 3.0);
            Spectral.steer(this, over, 0.4, 0.2);
            Spectral.faceMotion(this);
            if (this.tickCount % 60 == this.slot * 7 % 60) {
                this.playSound(ModSounds.GHOST_HOUND_BAY.get(), 1.6f, this.getVoicePitch());
            }
            return;
        }
        // hetzen: kreisen, dann heranfahren und beißen
        float angle = this.tickCount * 0.06f + this.slot * 1.7f;
        double r = this.biteCooldown > 8 ? 3.5 : 0.4;
        Vec3 aim = prey.position().add(Mth.cos(angle) * r, 0.15, Mth.sin(angle) * r);
        Spectral.steer(this, aim, 0.48, 0.22);
        if (this.distanceToSqr(prey) < 9.0) {
            Spectral.faceTowards(this, prey.position(), 25.0f);
        } else {
            Spectral.faceMotion(this);
        }
        if (this.biteCooldown <= 0 && this.distanceTo(prey) < 1.8 && SpectralRider.prey(prey)) {
            level.broadcastEntityEvent(this, EVENT_BITE);
            if (prey.hurtServer(level, this.damageSources().mobAttack(this), (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE))) {
                prey.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 0), this);
            }
            level.playSound(null, this.getX(), this.getY(), this.getZ(), net.minecraft.sounds.SoundEvents.PHANTOM_BITE, SoundSource.HOSTILE,
                    1.0f, 0.8f);
            this.biteCooldown = 30 + this.random.nextInt(14);
        }
    }

    /** Die Meute verweht. */
    public void leave() {
        if (this.leaving < 0) {
            this.leaving = 0;
            this.entityData.set(DATA_LEAVING, true);
            this.setTarget(null);
        }
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == EVENT_BITE) {
            this.biteAnimation.start(this.tickCount);
        } else {
            super.handleEntityEvent(id);
        }
    }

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
    public boolean removeWhenFarAway(double distanceSqr) {
        return true;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.fromDisk = true;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return ModSounds.GHOST_HOUND_BAY.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 140;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.GHOST_HOUND_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.GHOST_HOUND_DEATH.get();
    }

    @Override
    protected float getSoundVolume() {
        return 1.4f;
    }

    public float gallop(float partialTick) {
        return Mth.lerp(partialTick, this.gallopO, this.gallop);
    }

    public float fade(float partialTick) {
        return Mth.lerp(partialTick, this.fadeO, this.fade);
    }
}
