package io.github.sirschrolli.kingdomsatwar.festival.crown;

import io.github.sirschrolli.kingdomsatwar.registry.Crowning;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Die Krone auf ihrem Weg (seit 2.0): Sie hebt sich vom Kissen, schwebt vor dem Gesicht des Königs, steigt über sein Haupt und senkt sich darauf. Wo sie ist, folgt allein aus der Zeit. */
public class CrownFlightEntity extends Entity {
    private static final EntityDataAccessor<Integer> DATA_KING = SynchedEntityData.defineId(CrownFlightEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> DATA_START = SynchedEntityData.defineId(CrownFlightEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> DATA_TICKS = SynchedEntityData.defineId(CrownFlightEntity.class, EntityDataSerializers.INT);

    public CrownFlightEntity(EntityType<? extends CrownFlightEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_KING, 0);
        builder.define(DATA_START, 0L);
        builder.define(DATA_TICKS, 64);
    }

    static CrownFlightEntity rise(ServerLevel level, Vec3 from, Entity king, int ticks) {
        CrownFlightEntity crown = new CrownFlightEntity(Crowning.CROWN_FLIGHT.get(), level);
        crown.snapTo(from.x, from.y, from.z, 0.0f, 0.0f);
        crown.entityData.set(DATA_KING, king.getId());
        crown.entityData.set(DATA_START, level.getGameTime());
        crown.entityData.set(DATA_TICKS, ticks);
        level.addFreshEntity(crown);
        return crown;
    }

    public @Nullable Entity king() {
        return this.level().getEntity(this.entityData.get(DATA_KING));
    }

    /** Wie weit sie auf ihrem Weg ist (0 auf dem Kissen, 1 auf dem Haupt). */
    public float done(float partial) {
        return Mth.clamp((this.level().getGameTime() - this.entityData.get(DATA_START) + partial) / this.entityData.get(DATA_TICKS), 0.0f, 1.0f);
    }

    /** Ihr unterer Rand in der Welt. */
    public Vec3 place(float partial) {
        Entity king = this.king();
        Vec3 from = this.position();
        if (king == null) {
            return from;
        }
        Vec3 feet = king.getPosition(partial);
        Vec3 head = feet.add(0.0, king.getEyeHeight() + 0.17, 0.0);
        Vec3 out = from.subtract(head);
        double far = Math.max(0.01, out.horizontalDistance());
        // erst hinauf vor sein Gesicht, dort schwebt sie einen Augenblick, dann über den Kopf und herab
        Vec3 before = head.add(out.x / far * 1.35, 0.42, out.z / far * 1.35);
        Vec3 above = head.add(0.0, 0.72, 0.0);
        float u = this.done(partial);
        if (u < 0.46f) {
            float k = ease(u / 0.46f);
            return from.lerp(before, k).add(0.0, Math.sin(k * Math.PI) * 0.35, 0.0);
        }
        if (u < 0.60f) {
            return before.add(0.0, Math.sin((u - 0.46f) / 0.14f * Math.PI) * 0.05, 0.0);
        }
        if (u < 0.82f) {
            return before.lerp(above, ease((u - 0.60f) / 0.22f));
        }
        return above.lerp(head, ease((u - 0.82f) / 0.18f));
    }

    /** Goldstaub, der von der Krone rieselt (fein, denn der König sieht ihn aus nächster Nähe). */
    static final DustParticleOptions GLEAM = new DustParticleOptions(0xFFE08A, 0.45f);

    private static float ease(float t) {
        t = Mth.clamp(t, 0.0f, 1.0f);
        return t * t * (3.0f - 2.0f * t);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            Vec3 at = this.place(0.0f);
            double a = this.random.nextDouble() * Math.PI * 2.0;
            this.level().addParticle(GLEAM, at.x + Math.cos(a) * 0.38, at.y + 0.05 + this.random.nextDouble() * 0.3, at.z + Math.sin(a) * 0.38, 0.0, -0.01, 0.0);
        } else if (this.tickCount > this.entityData.get(DATA_TICKS) + 40) {
            this.discard();
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {}

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {}
}
