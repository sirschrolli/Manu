package io.github.sirschrolli.kingdomsatwar.sky;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.PositionPath;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ein fallender Meteorit (seit 2.4.2): eine glühende Kugel aus Gestein, die schräg vom Himmel stürzt und einen Schweif aus
 * Feuer und Rauch hinter sich herzieht. Wo er ankommt, schlägt er ein (das löst {@link Meteorites} pünktlich aus) – dann bleibt
 * von ihm noch {@value #GLOW_TICKS} Ticks lang ein greller Lichtblitz, der sich ausbreitet und verlischt. Er hält sich an nichts
 * auf und lässt sich nicht aufhalten; gespeichert wird er nicht.
 */
public class MeteoriteEntity extends Entity {
    private static final EntityDataAccessor<Integer> DATA_SPIN = SynchedEntityData.defineId(MeteoriteEntity.class, EntityDataSerializers.INT);
    /** Woher er fällt, wohin, wann er losfiel (Spielzeit) und wie lange er fällt – Server und Client rechnen daraus den Weg. */
    private static final EntityDataAccessor<org.joml.Vector3fc> DATA_FROM = SynchedEntityData.defineId(MeteoriteEntity.class,
            EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<BlockPos> DATA_TARGET = SynchedEntityData.defineId(MeteoriteEntity.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Long> DATA_BORN = SynchedEntityData.defineId(MeteoriteEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> DATA_FLIGHT = SynchedEntityData.defineId(MeteoriteEntity.class, EntityDataSerializers.INT);
    /** Wie lange er schon fällt (nach der Uhr des Servers, jeden Tick neu) – der Client zählt selbst weiter, holt aber nach. */
    private static final EntityDataAccessor<Integer> DATA_AGE = SynchedEntityData.defineId(MeteoriteEntity.class, EntityDataSerializers.INT);

    /** So lange leuchtet der Einschlag nach. */
    public static final int GLOW_TICKS = 20;

    private int age;

    public MeteoriteEntity(EntityType<? extends MeteoriteEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    /** Ein Meteorit, der in {@code ticks} Ticks von {@code from} nach {@code target} fällt. */
    public static MeteoriteEntity falling(ServerLevel level, Vec3 from, BlockPos target, int ticks) {
        MeteoriteEntity meteorite = new MeteoriteEntity(io.github.sirschrolli.kingdomsatwar.registry.Sky.METEORITE_ENTITY.get(), level);
        meteorite.snapTo(from.x, from.y, from.z, 0.0f, 0.0f);
        meteorite.entityData.set(DATA_FROM, new org.joml.Vector3f((float) from.x, (float) from.y, (float) from.z));
        meteorite.entityData.set(DATA_TARGET, target.immutable());
        meteorite.entityData.set(DATA_BORN, level.getGameTime());
        meteorite.entityData.set(DATA_FLIGHT, ticks);
        meteorite.entityData.set(DATA_SPIN, level.getRandom().nextInt(360));
        return meteorite;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_SPIN, 0);
        builder.define(DATA_FROM, new org.joml.Vector3f());
        builder.define(DATA_TARGET, BlockPos.ZERO);
        builder.define(DATA_BORN, 0L);
        builder.define(DATA_FLIGHT, 1);
        builder.define(DATA_AGE, 0);
    }

    /** Wie weit er sich gedreht hat (in Grad, für die Darstellung). */
    public float spin(float partialTicks) {
        return this.entityData.get(DATA_SPIN) + (this.tickCount + partialTicks) * 14.0f;
    }

    public BlockPos target() {
        return this.entityData.get(DATA_TARGET);
    }

    /** Wo er losfiel (hoch am Himmel). */
    public Vec3 start() {
        org.joml.Vector3fc from = this.entityData.get(DATA_FROM);
        return new Vec3(from.x(), from.y(), from.z());
    }

    /** Wie weit er schon gefallen ist: 0 beim Losfallen, 1 beim Einschlag. */
    public float progress() {
        return Math.min(1.0f, this.age / (float) this.flight());
    }

    /** Wie lange er fällt (in Ticks). */
    public int flight() {
        return Math.max(1, this.entityData.get(DATA_FLIGHT));
    }

    /**
     * Wie weit der Lichtblitz des Einschlags ist: unter 0 noch im Fall, 0 beim Einschlag, 1 verloschen – nach der Uhr des Servers
     * (dort schlägt er ein; der Client rechnet den Flug nur voraus).
     */
    public float impact(float partialTicks) {
        int age = this.level().isClientSide() ? this.entityData.get(DATA_AGE) : this.age;
        return Math.min(1.0f, (age + partialTicks - this.flight()) / GLOW_TICKS);
    }

    /** Wo er nach {@code age} Ticks Fall ist (auf geradem Weg vom Start zum Ziel). */
    Vec3 at(double age) {
        Vec3 start = this.start();
        double f = Math.max(0.0, Math.min(1.0, age / Math.max(1, this.entityData.get(DATA_FLIGHT))));
        return start.add(Vec3.atBottomCenterOf(this.target()).subtract(start).scale(f));
    }

    /**
     * Den Weg rechnet der Client selbst (aus Start, Ziel und Alter): Positionen vom Server übernimmt er nicht – so ruckelt nichts,
     * und er steht still, wenn das Spiel steht.
     */
    @Override
    protected InterpolationHandler createInterpolationHandler() {
        return new InterpolationHandler.NoOpInterpolationHandler() {
            @Override
            public boolean interpolateTo(@Nullable PositionPath position, float yRot, float xRot, boolean hasRotation) {
                return true;
            }
        };
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            this.age = Math.max(this.age + 1, this.entityData.get(DATA_AGE));
        } else {
            this.age = (int) (this.level().getGameTime() - this.entityData.get(DATA_BORN));
            this.entityData.set(DATA_AGE, this.age);
        }
        Vec3 from = this.position();
        Vec3 to = this.at(this.age);
        this.setPos(to);
        this.setDeltaMovement(to.subtract(from));
        if (this.level().isClientSide()) {
            if (this.age <= this.flight()) {
                this.trail(from, to.subtract(from));
            }
            return;
        }
        ServerLevel level = (ServerLevel) this.level();
        long age = this.age;
        if (age == 1) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.AMBIENT, 6.0f, 0.5f);
        }
        // den Einschlag selbst löst Meteorites aus (pünktlich, auch wenn dieser Teil der Welt gerade ruht)
        if (age > this.flight() + GLOW_TICKS + 2) {
            this.discard();
        }
    }

    /** Der Schweif: Feuer und glühende Funken entlang des Wegs dieses Ticks, dahinter eine Rauchfahne. */
    private void trail(Vec3 from, Vec3 motion) {
        Level level = this.level();
        for (int i = 0; i < 4; i++) {
            Vec3 at = from.add(motion.scale(i / 4.0));
            double spread = 0.35;
            level.addParticle(ParticleTypes.FLAME, at.x + (this.random.nextDouble() - 0.5) * spread, at.y + 0.6 + (this.random.nextDouble() - 0.5) * spread,
                    at.z + (this.random.nextDouble() - 0.5) * spread, 0.0, 0.02, 0.0);
        }

        if (this.random.nextInt(2) == 0) {
            level.addParticle(ParticleTypes.LAVA, this.getX(), this.getY() + 0.6, this.getZ(), 0.0, 0.0, 0.0);
        }
        level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, from.x, from.y + 0.6, from.z, 0.0, 0.01, 0.0);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 400.0 * 400.0;
    }

    @Override
    public boolean isOnFire() {
        return true;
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
