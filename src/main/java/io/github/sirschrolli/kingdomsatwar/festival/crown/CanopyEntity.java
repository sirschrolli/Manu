package io.github.sirschrolli.kingdomsatwar.festival.crown;

import io.github.sirschrolli.kingdomsatwar.registry.Crowning;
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

/**
 * Der Himmel über dem König (seit 2.0): ein Dach aus Samt an vier Stangen, das mit ihm durch die Stadt wandert. Im Bild ist es genau dort, wo der König gerade ist – hinkte es ihm nach,
 * stieße er an die Stangen; seine Träger richten sich nach ihm.
 */
public class CanopyEntity extends Entity {
    public static final int BEARERS = 4;
    /** So weit (Blöcke) stehen die Stangen neben der Mitte. */
    public static final double HALF = 1.22;
    /** So weit ist die Hand mit der Stange zur Seite und nach vorn (die Bewegung „himmel“ in tools/entitygen/rulers/truppen_alltag.py). */
    private static final double HAND_SIDE = 6.8 / 16.0;
    private static final double HAND_FRONT = 7.6 / 16.0;
    private static final EntityDataAccessor<Integer> DATA_KING = SynchedEntityData.defineId(CanopyEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_TURN = SynchedEntityData.defineId(CanopyEntity.class, EntityDataSerializers.FLOAT);

    private float heading;
    private float headingOld;
    private double high;
    private double highOld;
    private @Nullable Vec3 last;
    private boolean set;

    public CanopyEntity(EntityType<? extends CanopyEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_KING, 0);
        builder.define(DATA_TURN, 0.0f);
    }

    static @Nullable CanopyEntity raise(ServerLevel level, Vec3 at, float yaw, Entity king) {
        CanopyEntity canopy = new CanopyEntity(Crowning.CANOPY.get(), level);
        canopy.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        canopy.entityData.set(DATA_TURN, yaw);
        canopy.heading = yaw;
        canopy.headingOld = yaw;
        canopy.high = at.y;
        canopy.highOld = at.y;
        canopy.set = true;
        level.addFreshEntity(canopy);
        return canopy;
    }

    boolean follows() {
        return this.entityData.get(DATA_KING) != 0;
    }

    void follow(Entity king) {
        this.entityData.set(DATA_KING, king.getId());
    }

    public @Nullable Entity king() {
        int id = this.entityData.get(DATA_KING);
        return id == 0 ? null : this.level().getEntity(id);
    }

    public float heading() {
        return this.heading;
    }

    public float heading(float partial) {
        return Mth.rotLerp(partial, this.headingOld, this.heading);
    }

    /** Die Mitte am Boden, so wie sie gerade zu sehen ist. */
    public Vec3 place(float partial) {
        Entity king = this.king();
        Vec3 at = king == null ? this.getPosition(partial) : king.getPosition(partial);
        return new Vec3(at.x, Mth.lerp(partial, this.highOld, this.high), at.z);
    }

    /** Reitet der König, tragen sie das Dach höher. */
    public float lift() {
        Entity king = this.king();
        return king != null && king.getVehicle() != null ? 0.85f : 0.0f;
    }

    /** Wo die Stange {@code i} steht (0 und 1 vorn, 2 und 3 hinten; gerade links). */
    public static Vec3 pole(Vec3 middle, float yaw, int i) {
        double a = Math.toRadians(yaw);
        Vec3 front = new Vec3(-Math.sin(a), 0.0, Math.cos(a));
        Vec3 right = new Vec3(-front.z, 0.0, front.x);
        return middle.add(front.scale(i < 2 ? HALF : -HALF)).add(right.scale(i % 2 == 0 ? -HALF : HALF));
    }

    /** Wo der Träger dieser Stange geht: außen, so dass sie durch seine Hand läuft. */
    public static Vec3 beside(Vec3 middle, float yaw, int i) {
        double a = Math.toRadians(yaw);
        Vec3 front = new Vec3(-Math.sin(a), 0.0, Math.cos(a));
        Vec3 right = new Vec3(-front.z, 0.0, front.x);
        return pole(middle, yaw, i).subtract(front.scale(HAND_FRONT)).add(right.scale(i % 2 == 0 ? -HAND_SIDE : HAND_SIDE));
    }

    Vec3 bearer(int i) {
        return beside(new Vec3(this.getX(), this.high, this.getZ()), this.heading, i);
    }

    @Override
    public void tick() {
        super.tick();
        Entity king = this.king();
        if (!this.set) {
            this.set = true;
            this.heading = this.entityData.get(DATA_TURN);
            this.high = this.getY();
        }
        this.headingOld = this.heading;
        this.highOld = this.high;
        if (king != null) {
            Vec3 at = king.position();
            if (this.last != null) {
                Vec3 way = at.subtract(this.last);
                double speed = way.horizontalDistance();
                if (speed > 0.035 && speed < 2.0) {
                    float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
                    this.heading = Mth.approachDegrees(this.heading, yaw, (float) Math.min(7.0, speed * 32.0));
                }
            }
            this.last = at;
            double ground = king.getRootVehicle().getY();
            this.high = Math.abs(ground - this.high) > 6.0 ? ground : this.high + (ground - this.high) * (king.onGround() || king.getVehicle() != null ? 0.42 : 0.12);
            if (!this.level().isClientSide()) {
                this.setPos(at.x, this.high, at.z);
            }
        } else {
            this.high = this.getY();
        }
        if (this.level() instanceof ServerLevel && this.tickCount % 40 == 21 && !Crownings.knows(this)) {
            this.discard();
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 128.0 * 128.0;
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
