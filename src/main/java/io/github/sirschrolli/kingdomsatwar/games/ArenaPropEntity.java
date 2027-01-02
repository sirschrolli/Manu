package io.github.sirschrolli.kingdomsatwar.games;

import io.github.sirschrolli.kingdomsatwar.registry.ArenaGames;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Was sich in der Großen Arena bewegt (seit 2.0): die beiden Gittertore, deren Flügel aufschwingen, und der Gong, den jeder schlagen darf. Gezeichnet von {@code ArenaPropRenderer}. */
public class ArenaPropEntity extends Entity {
    /** Ein Stück: sein Modell, wie groß es gezeichnet wird, und bei den Toren, wie weit die Angeln von der Mitte stehen. */
    public enum Piece {
        GONG("arena_gong", 1.2f, 0.0f), DEN("arena_fluegel", 1.5f, 1.5f), GATE("arena_torfluegel", 2.1f, 2.5f);

        public final String model;
        public final float scale;
        public final float half;

        Piece(String model, float scale, float half) {
            this.model = model;
            this.scale = scale;
            this.half = half;
        }
    }

    private static final EntityDataAccessor<Byte> DATA_PIECE = SynchedEntityData.defineId(ArenaPropEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> DATA_OPEN = SynchedEntityData.defineId(ArenaPropEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_RUNG = SynchedEntityData.defineId(ArenaPropEntity.class, EntityDataSerializers.INT);

    private float swing;
    private float swingWas;
    /** Seit wann der Gong schwingt (Ticks), auf dem Bildschirm. */
    private int rang = -1000;
    private long quiet;

    public ArenaPropEntity(EntityType<? extends ArenaPropEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_PIECE, (byte) 0);
        builder.define(DATA_OPEN, false);
        builder.define(DATA_RUNG, 0);
    }

    static ArenaPropEntity place(ServerLevel level, Piece piece, Vec3 at, float yaw, boolean open) {
        ArenaPropEntity prop = new ArenaPropEntity(ArenaGames.PROP.get(), level);
        prop.entityData.set(DATA_PIECE, (byte) piece.ordinal());
        prop.entityData.set(DATA_OPEN, open);
        prop.swing = prop.swingWas = open ? 1.0f : 0.0f;
        prop.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        prop.setBoundingBox(prop.makeBoundingBox());
        level.addFreshEntity(prop);
        return prop;
    }

    public Piece piece() {
        return Piece.values()[Mth.clamp(this.entityData.get(DATA_PIECE), 0, Piece.values().length - 1)];
    }

    public void open(boolean open) {
        this.entityData.set(DATA_OPEN, open);
    }

    public boolean isOpen() {
        return this.entityData.get(DATA_OPEN);
    }

    /** Wie weit das Tor offen steht (0 bis 1). */
    public float swing(float partial) {
        return Mth.lerp(partial, this.swingWas, this.swing);
    }

    /** Wie lange der letzte Schlag her ist (Ticks). */
    public float sinceRung(float partial) {
        return this.tickCount - this.rang + partial;
    }

    /** Der Gong wird geschlagen. */
    public void ring() {
        this.entityData.set(DATA_RUNG, this.entityData.get(DATA_RUNG) + 1);
        this.level().playSound(null, this.getX(), this.getY() + 1.2, this.getZ(), ArenaGames.GONG.get(), SoundSource.NEUTRAL, 4.0f, 1.0f);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_RUNG.equals(key)) {
            this.rang = this.entityData.get(DATA_RUNG) == 0 ? -1000 : this.tickCount;
        } else if (DATA_PIECE.equals(key)) {
            this.setBoundingBox(this.makeBoundingBox());
        }
    }

    @Override
    protected AABB makeBoundingBox(Vec3 at) {
        if (this.entityData == null || this.piece() != Piece.GONG) {
            return new AABB(at.x - 0.1, at.y, at.z - 0.1, at.x + 0.1, at.y + 0.2, at.z + 0.1);
        }
        boolean along = Math.abs(Math.sin(Math.toRadians(this.getYRot()))) > 0.7;
        double x = along ? 0.35 : 1.2;
        double z = along ? 1.2 : 0.35;
        return new AABB(at.x - x, at.y, at.z - z, at.x + x, at.y + 2.3, at.z + z);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.tickCount <= 1) {
            this.swing = this.isOpen() ? 1.0f : 0.0f;                                          // (wer gerade erst dazukommt, sieht das Tor, wie es steht)
        }
        this.swingWas = this.swing;
        this.swing = Mth.clamp(this.swing + (this.isOpen() ? 0.045f : -0.16f), 0.0f, 1.0f);
    }

    /** Wer will, darf den Gong schlagen: Die Leute mögen das. */
    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 at) {
        if (this.piece() != Piece.GONG || hand != InteractionHand.MAIN_HAND) {
            return super.interact(player, hand, at);
        }
        if (this.level() instanceof ServerLevel level && level.getGameTime() >= this.quiet) {
            this.quiet = level.getGameTime() + 50L;
            this.ring();
            Arenas.rung(level, this);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean isPickable() {
        return this.piece() == Piece.GONG;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean canBeCollidedWith(@org.jspecify.annotations.Nullable Entity other) {
        return this.piece() == Piece.GONG;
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
