package io.github.sirschrolli.kingdomsatwar.entity.boss.iridia;

import io.github.sirschrolli.kingdomsatwar.registry.Iridia;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Hunderte Falter: Erst kreisen sie am Boden um ihr Opfer (jetzt schnell hinaus aus dem Kreis!), dann schlagen sie zu, heben alles darin in die Höhe – und lassen es fallen.
 * Gezeichnet werden sie aus der Zeit allein (client/renderer/iridia/LiftSwarmRenderer).
 */
public class LiftSwarmEntity extends Entity {
    /** So lange sammeln sie sich … */
    public static final int GATHERS = 30;
    /** … so lange heben sie … */
    public static final int LIFTS = 30;
    /** … so lange fliegen sie auseinander. */
    public static final int SCATTERS = 30;
    public static final double RADIUS = 3.3;
    private static final double RISE = 0.47;
    /** Der Tick, in dem sie losließen (0: noch nicht). */
    private static final EntityDataAccessor<Integer> DATA_LOOSE = SynchedEntityData.defineId(LiftSwarmEntity.class, EntityDataSerializers.INT);
    /** Holt sie jemanden auf die Wiese (sonst heben sie nur)? */
    private static final EntityDataAccessor<Boolean> DATA_CALL = SynchedEntityData.defineId(LiftSwarmEntity.class, EntityDataSerializers.BOOLEAN);

    private @Nullable IridiaEntity owner;
    private @Nullable LivingEntity prey;
    private final List<LivingEntity> held = new ArrayList<>();

    public LiftSwarmEntity(EntityType<? extends LiftSwarmEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    static void gather(ServerLevel level, IridiaEntity owner, LivingEntity prey) {
        LiftSwarmEntity swarm = new LiftSwarmEntity(Iridia.SWARM.get(), level);
        swarm.owner = owner;
        swarm.prey = prey;
        swarm.setPos(prey.getX(), prey.getY(), prey.getZ());
        level.addFreshEntity(swarm);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_LOOSE, 0);
        builder.define(DATA_CALL, false);
    }

    /** Sie sammeln sich um jemanden, den Iridia auf ihre Wiese holt, und bleiben bei ihm, bis er fort ist. */
    public static LiftSwarmEntity call(ServerLevel level, LivingEntity whom) {
        LiftSwarmEntity swarm = new LiftSwarmEntity(Iridia.SWARM.get(), level);
        swarm.prey = whom;
        swarm.entityData.set(DATA_CALL, true);
        swarm.setPos(whom.getX(), whom.getY(), whom.getZ());
        level.addFreshEntity(swarm);
        return swarm;
    }

    public boolean calling() {
        return this.entityData.get(DATA_CALL);
    }

    @Override
    protected InterpolationHandler createInterpolationHandler() {
        return LinearInterpolationHandler.create(this, 2);
    }

    /** Wann sie losließen (in ihren Ticks; 0: noch nicht). */
    public int loose() {
        return this.entityData.get(DATA_LOOSE);
    }

    /** Sie lassen los und fliegen auseinander. */
    public void scatter() {
        if (this.loose() == 0) {
            this.entityData.set(DATA_LOOSE, Math.max(1, this.tickCount));
        }
        this.held.clear();
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        int t = this.tickCount;
        if (this.loose() > 0) {
            if (t > this.loose() + SCATTERS) {
                this.discard();
            }
            return;
        }
        if (this.calling()) {
            if (this.prey == null || !this.prey.isAlive() || this.prey.level() != level || t > 200) {
                this.scatter();
                return;
            }
            this.setPos(this.prey.getX(), this.prey.getY(), this.prey.getZ());
            return;
        }
        if (this.owner == null || this.owner.isRemoved() || this.owner.isDeadOrDying()) {
            this.scatter();
            return;
        }
        if (t == 2) {
            level.playSound(null, this.getX(), this.getY() + 1.0, this.getZ(), Iridia.SWARM_GATHER.get(), SoundSource.HOSTILE, 2.4f, 1.0f);
        }
        if (t <= GATHERS) {
            if (this.prey != null && this.prey.isAlive() && t < GATHERS - 10) {                     // sie folgen ihm, aber langsamer, als er laufen kann
                Vec3 to = this.prey.position().subtract(this.position()).multiply(1.0, 0.0, 1.0);
                Vec3 step = to.length() < 0.12 ? to : to.normalize().scale(0.12);
                double y = this.prey.onGround() ? Mth.lerp(0.3, this.getY(), this.prey.getY()) : this.getY();
                this.setPos(this.getX() + step.x, y, this.getZ() + step.z);
            }
            if (t == GATHERS) {
                this.grab(level);
            }
            return;
        }
        if (this.held.isEmpty() && t > GATHERS + 6 || t > GATHERS + LIFTS) {
            if (!this.held.isEmpty()) {
                level.playSound(null, this.getX(), this.getY() + 1.0, this.getZ(), Iridia.SWARM_DROP.get(), SoundSource.HOSTILE, 2.2f, 1.0f);
            }
            this.scatter();
            return;
        }
        this.setPos(this.getX(), this.getY() + (this.held.isEmpty() ? 0.1 : RISE), this.getZ());
        this.held.removeIf(e -> !IridiaEntity.fair(e) || e.level() != level || e.distanceToSqr(this) > 90.0);
        for (LivingEntity victim : this.held) {
            Vec3 in = this.position().add(0.0, 0.6, 0.0).subtract(victim.position());
            victim.setDeltaMovement(in.x * 0.25, RISE + Mth.clamp(in.y * 0.2, -0.2, 0.3), in.z * 0.25);
            victim.needsSync = true;
            victim.resetFallDistance();
            if (t % 8 == 0) {
                victim.hurtServer(level, this.damageSources().mobAttack(this.owner), 1.5f);
            }
        }
    }

    private void grab(ServerLevel level) {
        level.playSound(null, this.getX(), this.getY() + 1.0, this.getZ(), Iridia.SWARM_LIFT.get(), SoundSource.HOSTILE, 3.0f, 1.0f);
        level.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 0.2, this.getZ(), 26, RADIUS * 0.5, 0.1, RADIUS * 0.5, 0.05);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(this.position(), this.position()).inflate(RADIUS, 2.5, RADIUS),
                e -> e != this.owner && IridiaEntity.fair(e) && !(e instanceof GlassFlitterEntity))) {
            if (victim.position().subtract(this.position()).horizontalDistance() < RADIUS) {
                victim.stopRiding();
                this.held.add(victim);
            }
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
