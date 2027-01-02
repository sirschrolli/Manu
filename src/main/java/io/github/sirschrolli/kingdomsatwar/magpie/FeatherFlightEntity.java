package io.github.sirschrolli.kingdomsatwar.magpie;

import io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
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
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** Die Feder auf ihrem Weg (seit 2.0): Ein Windstoß hebt sie aus der Hand, sie fliegt ein Stück in die Richtung des Nests, dort dreht sie sich noch einmal und sinkt. Wo sie ist, folgt allein aus der Zeit. */
public class FeatherFlightEntity extends Entity {
    /** So lange (Ticks) ist sie unterwegs. */
    public static final int LASTS = 74;
    private static final EntityDataAccessor<Vector3fc> DATA_WAY = SynchedEntityData.defineId(FeatherFlightEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Long> DATA_START = SynchedEntityData.defineId(FeatherFlightEntity.class, EntityDataSerializers.LONG);
    private static final DustParticleOptions GLEAM = new DustParticleOptions(0x7FD2F0, 0.9f);
    private static final DustParticleOptions WHITE = new DustParticleOptions(0xF2FAFF, 0.6f);

    public FeatherFlightEntity(EntityType<? extends FeatherFlightEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_WAY, new Vector3f(0.0f, 0.0f, 1.0f));
        builder.define(DATA_START, 0L);
    }

    /** {@code way}: von hier aus dorthin. */
    static FeatherFlightEntity rise(ServerLevel level, Vec3 from, Vec3 way) {
        FeatherFlightEntity feather = new FeatherFlightEntity(MagpieGuild.FEATHER_FLIGHT.get(), level);
        feather.snapTo(from.x, from.y, from.z, 0.0f, 0.0f);
        feather.entityData.set(DATA_WAY, way.toVector3f());
        feather.entityData.set(DATA_START, level.getGameTime());
        level.addFreshEntity(feather);
        return feather;
    }

    public Vec3 way() {
        Vector3fc way = this.entityData.get(DATA_WAY);
        return new Vec3(way.x(), way.y(), way.z());
    }

    /** Wie weit sie ist (0 bis 1). */
    public float done(float partial) {
        return Mth.clamp((this.level().getGameTime() - this.entityData.get(DATA_START) + partial) / LASTS, 0.0f, 1.0f);
    }

    /** Wo sie gerade ist. */
    public Vec3 place(float partial) {
        float u = this.done(partial);
        Vec3 way = this.way();
        Vec3 aside = new Vec3(-way.z, 0.0, way.x).normalize();
        float far = ease(Math.min(1.0f, u / 0.72f));
        double up = Math.sin(Math.min(1.0, u / 0.4) * Math.PI * 0.5) * 3.4 - Math.max(0.0, u - 0.72) / 0.28 * 2.4;
        double weave = Math.sin(u * 11.0) * 0.45 * (1.0 - u * 0.5) * Math.min(1.0, u * 6.0);
        return this.position().add(way.scale(far)).add(aside.scale(weave)).add(0.0, up + Math.sin(u * 17.0) * 0.10, 0.0);
    }

    private static float ease(float t) {
        return t * t * (3.0f - 2.0f * t);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            // (erst ein Stück weit weg, sonst fliegt einem der Glanz ins Auge) Die hellen Funken bleiben eine Weile in der Luft stehen und zeigen den Weg
            if (this.done(0.0f) < 0.97f && this.tickCount > 9) {
                Vec3 at = this.place(0.0f);
                this.level().addParticle(this.tickCount % 3 == 0 ? WHITE : GLEAM, at.x + (this.random.nextDouble() - 0.5) * 0.2, at.y + 0.1 + this.random.nextDouble() * 0.2, at.z + (this.random.nextDouble() - 0.5) * 0.2, 0.0, -0.01, 0.0);
                if (this.tickCount % 2 == 0) {
                    this.level().addParticle(ParticleTypes.END_ROD, at.x, at.y + 0.15, at.z, 0.0, 0.0, 0.0);
                }
            }
        } else if (this.tickCount > LASTS + 4) {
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
