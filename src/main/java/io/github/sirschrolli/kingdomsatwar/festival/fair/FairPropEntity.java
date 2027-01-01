package io.github.sirschrolli.kingdomsatwar.festival.fair;

import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.EntityAttachments;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Ein Spiel auf dem Festplatz (seit 2.0). Gezeichnet wird es vom Spiel (an den Blöcken des Dorfs ändert sich nichts), gespielt wird es, indem man es anklickt oder draufhaut; die Regeln stehen in
 * {@link Fair} und den Klassen daneben. Nicht gespeichert: {@link Fair} stellt es auf, solange gefeiert wird.
 */
public class FairPropEntity extends Entity {
    private static final EntityDataAccessor<Byte> DATA_KIND = SynchedEntityData.defineId(FairPropEntity.class, EntityDataSerializers.BYTE);
    /** Wohin die Vorderseite schaut (Viertelkreise wie bei {@link Revel#ahead}). */
    private static final EntityDataAccessor<Byte> DATA_TURN = SynchedEntityData.defineId(FairPropEntity.class, EntityDataSerializers.BYTE);
    /** Was gerade zu sehen ist: beim Lukas, wie hoch es ging (in Tausendsteln), beim Wettessen, wie viele Bissen auf jedem Teller fehlen (je sechs Bit), beim Sackhüpfen der Stand. */
    private static final EntityDataAccessor<Integer> DATA_VALUE = SynchedEntityData.defineId(FairPropEntity.class, EntityDataSerializers.INT);
    /** Seit wann (Spielzeit der Welt). */
    private static final EntityDataAccessor<Long> DATA_SINCE = SynchedEntityData.defineId(FairPropEntity.class, EntityDataSerializers.LONG);

    public FairPropEntity(EntityType<? extends FairPropEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_KIND, (byte) 0);
        builder.define(DATA_TURN, (byte) 0);
        builder.define(DATA_VALUE, 0);
        builder.define(DATA_SINCE, -1L);
    }

    void become(FairProp kind, int turn) {
        this.entityData.set(DATA_KIND, (byte) kind.ordinal());
        this.entityData.set(DATA_TURN, (byte) Math.floorMod(turn, 4));
        this.setCustomName(kind == FairProp.PODIUM || kind.ball() ? null : Component.translatable("fair.kingdomsatwar." + kind.id()));
        this.refreshDimensions();
        this.setBoundingBox(this.makeBoundingBox());
    }

    /** Ein Stück vom Schmuck des Ballsaals. */
    public void stand(FairProp kind, int turn, int value) {
        this.become(kind, turn);
        this.show(value, -1L);
    }

    /** Der Name einer Bude steht über ihrem Dach, nicht mitten im Gesicht des Händlers. */
    @Override
    public EntityDimensions getDimensions(Pose pose) {
        EntityDimensions plain = super.getDimensions(pose);
        return this.entityData == null || !this.kind().market() ? plain
                : plain.withAttachments(EntityAttachments.builder().attach(EntityAttachment.NAME_TAG, 0.0f, 3.1f, 0.0f));
    }

    public FairProp kind() {
        return FairProp.of(this.entityData.get(DATA_KIND));
    }

    public int turn() {
        return this.entityData.get(DATA_TURN);
    }

    /** Wohin die Vorderseite schaut. */
    public Vec3 front() {
        return Revel.ahead(this.turn());
    }

    public int value() {
        return this.entityData.get(DATA_VALUE);
    }

    public long since() {
        return this.entityData.get(DATA_SINCE);
    }

    void show(int value, long since) {
        this.entityData.set(DATA_VALUE, value);
        this.entityData.set(DATA_SINCE, since);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (key.equals(DATA_KIND) || key.equals(DATA_TURN)) {
            this.refreshDimensions();
            this.setBoundingBox(this.makeBoundingBox());
        }
    }

    @Override
    protected AABB makeBoundingBox(Vec3 at) {
        FairProp kind = this.entityData == null ? FairProp.STRIKER : this.kind();
        boolean along = this.entityData != null && this.turn() % 2 != 0;
        double x = (along ? kind.boxDepth : kind.boxWidth) / 2.0;
        double z = (along ? kind.boxWidth : kind.boxDepth) / 2.0;
        return new AABB(at.x - x, at.y, at.z - z, at.x + x, at.y + kind.boxHeight, at.z + z);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel && this.tickCount % 40 == 21 && !(this.kind().ball() ? io.github.sirschrolli.kingdomsatwar.festival.ball.Balls.knows(this) : Fairs.knows(this))) {
            this.discard();                                                                    // (das Fest ist vorbei)
        }
    }

    @Override
    public boolean isPickable() {
        return !this.kind().ball();
    }

    /** Durch Tisch und Turm geht man nicht hindurch – durch eine Bude auch nicht; nur die Leute aus dem Dorf, die von ihr nichts wissen, sollen sich nicht daran festlaufen. */
    @Override
    public boolean canBeCollidedWith(@org.jspecify.annotations.Nullable Entity other) {
        FairProp kind = this.kind();
        return kind.market() || kind == FairProp.CANDLES ? other instanceof Player : kind == FairProp.STRIKER || kind == FairProp.PIES || kind == FairProp.PODIUM;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 at) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer server) {
            Fairs.click(server, this);
        }
        return InteractionResult.SUCCESS;
    }

    /** Draufhauen: Beim Lukas zählt das. */
    @Override
    public boolean skipAttackInteraction(Entity attacker) {
        if (attacker instanceof ServerPlayer player) {
            Fairs.hit(player, this);
        }
        return true;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96.0 * 96.0;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {}

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {}
}
