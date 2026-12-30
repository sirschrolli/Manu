package io.github.sirschrolli.kingdomsatwar.entity.creature.creeper;

import io.github.sirschrolli.kingdomsatwar.entity.combat.Fight;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.PlantCreeper;
import io.github.sirschrolli.kingdomsatwar.registry.CreeperEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Was Kriecher werfen (seit 2.0): der Sprengsamen des Dschungelkriechers – er fliegt im Bogen, springt einmal auf, glüht und geht hoch –, die Stacheln des
 * Wüstenkriechers und die Lampensamen, die der Urkriecher aus seiner Krone schüttelt. Mauern und Boden nehmen keinen Schaden.
 */
public class CreeperShot extends Entity {
    public enum Kind {
        SEED, SPINE, LAMP;

        private static final Kind[] ALL = values();
    }

    /** So lange (Ticks) glüht ein Samen noch, wenn er liegt. */
    public static final int GLOWS = 16;
    private static final double GRAVITY = 0.045;
    private static final int LIFE = 120;

    private static final EntityDataAccessor<Integer> DATA_KIND = SynchedEntityData.defineId(CreeperShot.class, EntityDataSerializers.INT);
    /** Alter, in dem er zu glühen begann (0: fliegt noch). */
    private static final EntityDataAccessor<Integer> DATA_GLOWS = SynchedEntityData.defineId(CreeperShot.class, EntityDataSerializers.INT);

    private @Nullable LivingEntity thrower;
    private float damage;
    private double reach = 2.6;
    private int bounces;

    public CreeperShot(EntityType<? extends CreeperShot> type, Level level) {
        super(type, level);
    }

    private static CreeperShot create(ServerLevel level, LivingEntity thrower, Kind kind, Vec3 from, Vec3 speed, float damage) {
        CreeperShot shot = new CreeperShot(CreeperEntities.CREEPER_SHOT.get(), level);
        shot.entityData.set(DATA_KIND, kind.ordinal());
        shot.thrower = thrower;
        shot.damage = damage;
        shot.setPos(from.x, from.y, from.z);
        shot.setDeltaMovement(speed);
        shot.aim(speed);
        shot.setNoGravity(kind == Kind.SPINE);
        return shot;
    }

    /** Ein Samen, im Bogen auf {@code to} zu; er explodiert mit so viel Schaden im Umkreis {@code reach}. */
    public static CreeperShot lob(ServerLevel level, LivingEntity thrower, Kind kind, Vec3 from, Vec3 to, float damage, double reach) {
        Vec3 d = to.subtract(from);
        int ticks = Math.clamp((int) Math.round(d.horizontalDistance() / 0.62), 11, 34);
        Vec3 speed = new Vec3(d.x / ticks, d.y / ticks + GRAVITY * (ticks - 1) / 2.0, d.z / ticks);
        CreeperShot shot = create(level, thrower, kind, from, speed, damage);
        shot.reach = reach;
        level.addFreshEntity(shot);
        return shot;
    }

    /** Ein Stachel, geradeaus. */
    public static CreeperShot spine(ServerLevel level, LivingEntity thrower, Vec3 from, Vec3 direction, double speed, float damage) {
        CreeperShot shot = create(level, thrower, Kind.SPINE, from, direction.normalize().scale(speed), damage);
        level.addFreshEntity(shot);
        return shot;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_KIND, 0);
        builder.define(DATA_GLOWS, 0);
    }

    /** Den Flug rechnet nur der Server; die Zuschauer gleiten ihm einen Hauch hinterher. */
    @Override
    protected InterpolationHandler createInterpolationHandler() {
        return LinearInterpolationHandler.create(this, 2);
    }

    public Kind kind() {
        return Kind.ALL[Mth.clamp(this.entityData.get(DATA_KIND), 0, Kind.ALL.length - 1)];
    }

    /** Wie lange (Ticks) er schon glüht, bevor er hochgeht (kleiner 0: noch gar nicht). */
    public float glows(float partialTicks) {
        int since = this.entityData.get(DATA_GLOWS);
        return since == 0 ? -1.0f : this.tickCount - since + partialTicks;
    }

    private void aim(Vec3 speed) {
        this.setYRot((float) (Mth.atan2(speed.x, speed.z) * Mth.RAD_TO_DEG));
        this.setXRot((float) (Mth.atan2(speed.y, speed.horizontalDistance()) * Mth.RAD_TO_DEG));
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            CreeperEffects.trail(this);
            return;
        }
        if (this.tickCount > LIFE) {
            this.discard();
            return;
        }
        if (this.kind() == Kind.SPINE) {
            this.dart(level);
        } else {
            this.roll(level);
        }
    }

    // ---- Stachel

    private void dart(ServerLevel level) {
        Vec3 speed = this.getDeltaMovement();
        LivingEntity victim = this.meets(level, speed, 0.22);
        if (victim != null) {
            victim.hurtServer(level, this.damageSources().mobProjectile(this, this.thrower), this.damage);
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ARROW_HIT, SoundSource.HOSTILE, 0.7f, 1.5f);
            this.discard();
            return;
        }
        this.move(MoverType.SELF, speed);
        if (this.horizontalCollision || this.verticalCollision || this.tickCount > 40) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ARROW_HIT, SoundSource.HOSTILE, 0.35f, 1.8f);
            this.discard();
            return;
        }
        this.setDeltaMovement(speed.x, speed.y - 0.008, speed.z);
        this.aim(this.getDeltaMovement());
    }

    private @Nullable LivingEntity meets(ServerLevel level, Vec3 speed, double wide) {
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().expandTowards(speed).inflate(wide),
                e -> e != this.thrower && e.isAlive() && Fight.valid(e) != null && !(e instanceof Enemy) && (this.thrower == null || !this.thrower.isAlliedTo(e)))) {
            return victim;
        }
        return null;
    }

    // ---- Samen

    private void roll(ServerLevel level) {
        int glowing = this.entityData.get(DATA_GLOWS);
        Vec3 speed = this.getDeltaMovement();
        if (glowing == 0 && this.tickCount > 2 && this.meets(level, speed, 0.25) != null) {
            this.burst(level);
            return;
        }
        this.move(MoverType.SELF, speed);
        if (this.isInWater()) {
            speed = speed.scale(0.8);
        }
        if (this.onGround() || this.verticalCollision) {
            if (this.bounces++ == 0) {
                this.setDeltaMovement(speed.x * 0.4, Math.abs(speed.y) * 0.42, speed.z * 0.4);
                this.entityData.set(DATA_GLOWS, this.tickCount);
                level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.CREEPER_PRIMED, SoundSource.HOSTILE, 0.9f, 1.5f);
            } else {
                this.setDeltaMovement(speed.x * 0.55, 0.0, speed.z * 0.55);
            }
        } else {
            if (this.horizontalCollision) {
                speed = new Vec3(speed.x * -0.3, speed.y, speed.z * -0.3);
            }
            this.setDeltaMovement(speed.x, speed.y - GRAVITY, speed.z);
        }
        if (glowing > 0 && this.tickCount - glowing >= GLOWS) {
            this.burst(level);
        }
    }

    private void burst(ServerLevel level) {
        Vec3 at = this.position().add(0.0, 0.25, 0.0);
        Detonation.of(level, this, at, this.reach, this.damage).owner(this.thrower).knock(0.7).go();
        level.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 24, 0.3, 0.3, 0.3, 0.12);
        CreeperEffects.splash(level, at, this.kind() == Kind.LAMP ? 0xFFC83A : 0xE8C83A, 40, this.reach * 0.35);
        if (this.kind() == Kind.SEED) {
            Aftermath.leave(level, PlantCreeper.Look.DSCHUNGEL, this.position(), 0.42f, 90);
        }
        this.discard();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        // wer einen Samen trifft, schlägt ihn weg
        if (this.kind() == Kind.SPINE || this.isRemoved() || !(source.getEntity() instanceof LivingEntity hitter) || hitter instanceof Enemy) {
            return false;
        }
        Vec3 away = hitter.getViewVector(1.0f).multiply(1.0, 0.0, 1.0).normalize();
        this.setDeltaMovement(away.x * 0.75, 0.32, away.z * 0.75);
        level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.HOSTILE, 0.8f, 1.3f);
        return true;
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved() && this.kind() != Kind.SPINE;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {}

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {}
}
