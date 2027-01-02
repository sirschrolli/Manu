package io.github.sirschrolli.kingdomsatwar.entity.creator;

import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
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

/**
 * Ein Koloss am Rand von Schrollis Hof (seit 2.0): ein Wächter aus Stein, vierzig Blöcke hoch. Meist steht er still, beide Hände auf dem Knauf; erwacht er, glühen seine Augen und die
 * Risse im Stein, er hebt das Schwert und lässt es auf den Hof niederfahren. Wann und auf wen, entscheidet {@link CourtLife}.
 */
public class CreatorColossusEntity extends Entity {
    /** Ein halber Block und ein wenig mehr je Einheit des Modells (so reicht sein Schwert bis auf den Platz). */
    public static final float UNIT = 0.55f;
    /** Er hebt das Schwert, hält inne, schlägt zu (hier trifft es), zieht es zurück und steht wieder still. */
    public static final int WAKE = 16;
    public static final int RAISED = 42;
    public static final int FALL = 54;
    public static final int IMPACT = 61;
    public static final int LIFT = 88;
    public static final int STILL = 124;
    /** So weit vor ihm beginnt und endet, was die Klinge trifft (Blöcke). */
    public static final double NEAR = 17.0;
    public static final double FAR = 42.0;
    /** So weit (Grad) kann er sich nach links und rechts wenden. */
    public static final float TURN = 38.0f;

    private static final EntityDataAccessor<Byte> DATA_FORM = SynchedEntityData.defineId(CreatorColossusEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> DATA_STRIKE = SynchedEntityData.defineId(CreatorColossusEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_AIM = SynchedEntityData.defineId(CreatorColossusEntity.class, EntityDataSerializers.FLOAT);

    /** Seit wie vielen Ticks er zuschlägt (ab {@link #STILL} ruht er). */
    private int act = STILL;
    private int orphaned;

    public CreatorColossusEntity(EntityType<? extends CreatorColossusEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    static CreatorColossusEntity create(ServerLevel level, Vec3 at, float yaw, int form) {
        CreatorColossusEntity colossus = new CreatorColossusEntity(ModEntities.CREATOR_COLOSSUS.get(), level);
        colossus.entityData.set(DATA_FORM, (byte) form);
        colossus.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        level.addFreshEntity(colossus);
        return colossus;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_FORM, (byte) 1);
        builder.define(DATA_STRIKE, 0);
        builder.define(DATA_AIM, 0.0f);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_STRIKE.equals(key) && this.entityData.get(DATA_STRIKE) > 0) {
            this.act = 0;
        }
    }

    public int form() {
        return Mth.clamp(this.entityData.get(DATA_FORM), 1, 3);
    }

    /** Wie weit er sich gerade von seiner Blickrichtung fortwendet (Grad). */
    public float aim() {
        return this.entityData.get(DATA_AIM);
    }

    public int act() {
        return this.act;
    }

    public boolean resting() {
        return this.act >= STILL;
    }

    /** Er erwacht und schlägt dorthin, wohin {@code aim} (Grad von seiner Blickrichtung) weist. */
    void strike(float aim) {
        this.entityData.set(DATA_AIM, Mth.clamp(aim, -TURN, TURN));
        this.entityData.set(DATA_STRIKE, this.entityData.get(DATA_STRIKE) + 1);
        this.act = 0;
    }

    /** Waagrecht, wohin die Klinge fällt. */
    Vec3 blade() {
        return DivineFx.dir(this.getYRot() + this.aim());
    }

    @Override
    public void tick() {
        super.tick();
        if (this.act < STILL) {
            this.act++;
        }
        // (ohne Schöpfer vergeht er: nach einem Neustart etwa stellt CourtLife neue auf)
        if (this.level() instanceof ServerLevel level && this.tickCount % 40 == 0) {
            boolean alone = level.getEntitiesOfClass(SchrolliEntity.class, this.getBoundingBox().inflate(160.0), s -> s.real() && s.isAlive()).isEmpty();
            this.orphaned = alone ? this.orphaned + 1 : 0;
            if (this.orphaned > 5) {
                this.discard();
            }
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 320.0 * 320.0;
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
    public boolean isIgnoringBlockTriggers() {
        return true;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.discard();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {}
}
