package io.github.sirschrolli.kingdomsatwar.magpie;

import io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Was im Nest der Elstern steht (seit 2.0): der Sessel, der Würfeltisch, die Bude des Hehlers, Hängematten und eine Zielscheibe. Nicht gespeichert: {@link Nest} stellt es auf, solange jemand in der Nähe ist. */
public class DenPropEntity extends Entity {
    /** Die Stücke: ihr Modell (tools/kueche/diebe.py), wie viel größer sie im Spiel stehen, und wie breit, tief und hoch das ist, was im Weg steht (0: nichts). */
    public enum Piece {
        THRONE("den_throne", 1.0f, 1.5, 1.1, 1.2), DICE("den_dice", 1.0f, 1.0, 1.0, 0.95), STALL("den_stall", 1.12f, 2.4, 0.9, 1.05), HAMMOCK("den_hammock", 1.24f, 0.0, 0.0, 0.0),
        TARGET("den_target", 1.0f, 0.0, 0.0, 0.0);

        public final String model;
        public final float scale;
        final double wide;
        final double deep;
        final double high;

        Piece(String model, float scale, double wide, double deep, double high) {
            this.model = model;
            this.scale = scale;
            this.wide = wide;
            this.deep = deep;
            this.high = high;
        }

        static Piece of(int number) {
            return values()[Math.floorMod(number, values().length)];
        }
    }

    private static final EntityDataAccessor<Byte> DATA_PIECE = SynchedEntityData.defineId(DenPropEntity.class, EntityDataSerializers.BYTE);

    public DenPropEntity(EntityType<? extends DenPropEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_PIECE, (byte) 0);
    }

    /** {@code yaw}: wohin die Vorderseite schaut. */
    static DenPropEntity place(ServerLevel level, Piece piece, Vec3 at, float yaw) {
        DenPropEntity prop = new DenPropEntity(MagpieGuild.PROP.get(), level);
        prop.entityData.set(DATA_PIECE, (byte) piece.ordinal());
        prop.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        prop.setBoundingBox(prop.makeBoundingBox());
        level.addFreshEntity(prop);
        return prop;
    }

    public Piece piece() {
        return Piece.of(this.entityData.get(DATA_PIECE));
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (key.equals(DATA_PIECE)) {
            this.setBoundingBox(this.makeBoundingBox());
        }
    }

    @Override
    protected AABB makeBoundingBox(Vec3 at) {
        Piece piece = this.entityData == null ? Piece.DICE : this.piece();
        if (piece.high <= 0.0) {
            return new AABB(at.x - 0.1, at.y, at.z - 0.1, at.x + 0.1, at.y + 0.1, at.z + 0.1);
        }
        boolean along = Math.abs(Math.sin(Math.toRadians(this.getYRot()))) > 0.7;
        double x = (along ? piece.deep : piece.wide) / 2.0;
        double z = (along ? piece.wide : piece.deep) / 2.0;
        return new AABB(at.x - x, at.y, at.z - z, at.x + x, at.y + piece.high, at.z + z);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide() && this.tickCount % 40 == 21 && !Nest.knows(this)) {
            this.discard();
        }
    }

    /** Durch Tisch und Bude geht niemand hindurch (die Diebe wissen, wo sie stehen). */
    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) {
        return this.piece().high > 0.0 && other instanceof Player;
    }

    @Override
    public boolean isPushable() {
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
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 64.0 * 64.0;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {}

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {}
}
