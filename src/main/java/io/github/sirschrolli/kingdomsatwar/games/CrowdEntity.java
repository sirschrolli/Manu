package io.github.sirschrolli.kingdomsatwar.games;

import io.github.sirschrolli.kingdomsatwar.registry.ArenaGames;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Die Menge auf den Rängen der Großen Arena (seit 2.0): ein einziges Wesen in der Mitte des Kampfplatzes; gezeichnet werden daraus bis zu {@link #MOST} Zuschauer, jeder mit eigenem
 * Gesicht, eigenen Kleidern und eigenem Gemüt ({@code client/renderer/games/CrowdRenderer}). Der Server sagt nur, wie voll es ist, wie ihnen zumute ist und wohin sie schauen.
 */
public class CrowdEntity extends Entity {
    /** So viele kommen höchstens. */
    public static final int MOST = 400;

    /** Wie ihnen gerade zumute ist, und wie lange das anhält (Ticks). */
    public enum Mood {
        CALM(0), CLAP(90), CHEER(86), WAVE(150), BOO(76), GASP(36), STOMP(220);

        public final int lasts;

        Mood(int lasts) {
            this.lasts = lasts;
        }

        public static Mood of(int ordinal) {
            return values()[Mth.clamp(ordinal, 0, values().length - 1)];
        }
    }

    private static final EntityDataAccessor<Byte> DATA_TURN = SynchedEntityData.defineId(CrowdEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> DATA_COUNT = SynchedEntityData.defineId(CrowdEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> DATA_MOOD = SynchedEntityData.defineId(CrowdEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Long> DATA_SINCE = SynchedEntityData.defineId(CrowdEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> DATA_FOCUS = SynchedEntityData.defineId(CrowdEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FAVOUR = SynchedEntityData.defineId(CrowdEntity.class, EntityDataSerializers.INT);

    /** Auf dem Bildschirm: wie hell es auf jedem Platz ist (reihum nachgesehen), und wie voll es gerade aussieht (sie kommen und gehen nach und nach). */
    private int[] lights = new int[0];
    private int lit;
    private float shown;
    private float shownWas;
    private Vec3 gaze = Vec3.ZERO;
    private Vec3 gazeWas = Vec3.ZERO;

    public CrowdEntity(EntityType<? extends CrowdEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_TURN, (byte) 0);
        builder.define(DATA_COUNT, 0);
        builder.define(DATA_MOOD, (byte) 0);
        builder.define(DATA_SINCE, 0L);
        builder.define(DATA_FOCUS, -1);
        builder.define(DATA_FAVOUR, -1);
    }

    /** Die Gunst der Menge (0 bis 100; −1: Gerade kämpft niemand, der sie gewinnen könnte). Auf dem Bildschirm zeigt sie {@code FavourHud}. */
    public void favour(int favour) {
        this.entityData.set(DATA_FAVOUR, favour);
    }

    public int favour() {
        return this.entityData.get(DATA_FAVOUR);
    }

    /** Die Menge um diese Mitte ({@code middle}: der mittlere Block auf dem Sand). */
    public static CrowdEntity gather(ServerLevel level, BlockPos middle, Rotation rotation, int count) {
        CrowdEntity crowd = new CrowdEntity(ArenaGames.CROWD.get(), level);
        crowd.snapTo(middle.getX() + 0.5, middle.getY(), middle.getZ() + 0.5, 0.0f, 0.0f);
        crowd.entityData.set(DATA_TURN, (byte) ArenaPlan.quarters(rotation));
        crowd.entityData.set(DATA_SINCE, level.getGameTime() - 1_000L);
        crowd.fill(count);
        level.addFreshEntity(crowd);
        return crowd;
    }

    public void fill(int count) {
        this.entityData.set(DATA_COUNT, Mth.clamp(count, 0, MOST));
    }

    public int count() {
        return this.entityData.get(DATA_COUNT);
    }

    public Rotation rotation() {
        return Rotation.values()[this.entityData.get(DATA_TURN) & 3];
    }

    public Mood mood() {
        return Mood.of(this.entityData.get(DATA_MOOD));
    }

    /** Seit wann (Ticks). */
    public float since(float partial) {
        return this.level().getGameTime() - this.entityData.get(DATA_SINCE) + partial;
    }

    /** Ist gerade etwas los auf den Rängen? */
    public boolean stirred() {
        return this.mood() != Mood.CALM && this.since(0.0f) < this.mood().lasts * 0.7f;
    }

    /** Wohin alle schauen ({@code null}: jeder, wohin er will). */
    public void watch(@Nullable Entity who) {
        int id = who == null ? -1 : who.getId();
        if (this.entityData.get(DATA_FOCUS) != id) {
            this.entityData.set(DATA_FOCUS, id);
        }
    }

    /** Die Menge tut etwas: mit dem passenden Klang, je voller, desto lauter. */
    public void react(Mood mood, float loud) {
        if (!(this.level() instanceof ServerLevel level) || this.count() == 0) {
            return;
        }
        this.entityData.set(DATA_MOOD, (byte) mood.ordinal());
        this.entityData.set(DATA_SINCE, level.getGameTime());
        SoundEvent sound = switch (mood) {
            case CALM -> null;
            case CLAP -> ArenaGames.CROWD_CLAP.get();
            case CHEER, WAVE -> ArenaGames.CROWD_CHEER.get();
            case BOO -> ArenaGames.CROWD_BOO.get();
            case GASP -> ArenaGames.CROWD_GASP.get();
            case STOMP -> ArenaGames.CROWD_STOMP.get();
        };
        if (sound != null) {
            level.playSound(null, this.getX(), this.getY() + 5.0, this.getZ(), sound, SoundSource.NEUTRAL, loud * (0.35f + 0.65f * this.count() / MOST) * 3.0f, 0.96f + this.random.nextFloat() * 0.08f);
        }
    }

    // =====================================================================================
    // Auf dem Bildschirm
    // =====================================================================================

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide()) {
            return;
        }
        int seats = ArenaPlan.seats().size();
        if (this.lights.length != seats) {
            this.lights = new int[seats];
            java.util.Arrays.fill(this.lights, LightCoordsUtil.getLightCoords(this.level(), this.blockPosition().above(6)));
            this.shown = this.count();
            this.shownWas = this.shown;
        }
        for (int i = 0; i < 24; i++) {
            this.lit = (this.lit + 1) % seats;
            ArenaPlan.Seat seat = ArenaPlan.seats().get(this.lit);
            Vec3 off = ArenaPlan.turn(this.rotation(), seat.x(), seat.z());
            this.lights[this.lit] = LightCoordsUtil.getLightCoords(this.level(), BlockPos.containing(this.getX() + off.x, this.getY() + seat.y() + 0.5, this.getZ() + off.z));
        }
        this.shownWas = this.shown;
        this.shown += Mth.clamp(this.count() - this.shown, -2.0f, 2.0f);
        Entity focus = this.level().getEntity(this.entityData.get(DATA_FOCUS));
        Vec3 to = focus == null ? new Vec3(0.0, 0.6, 0.0) : focus.position().subtract(this.position()).add(0.0, focus.getBbHeight() * 0.6, 0.0);
        this.gazeWas = this.gaze;
        this.gaze = this.gaze.lerp(to, 0.18);
    }

    public int light(int seat) {
        return seat < this.lights.length ? this.lights[seat] : 0;
    }

    /** Wie viele gerade zu sehen sind. */
    public float shown(float partial) {
        return Mth.lerp(partial, this.shownWas, this.shown);
    }

    /** Wohin sie schauen, von der Mitte aus. */
    public Vec3 gaze(float partial) {
        return this.gazeWas.lerp(this.gaze, partial);
    }

    public AABB stands() {
        return new AABB(this.position(), this.position()).inflate(28.0, 0.0, 28.0).expandTowards(0.0, 16.0, 0.0);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 112.0 * 112.0;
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
