package io.github.sirschrolli.kingdomsatwar.festival.fair;

import io.github.sirschrolli.kingdomsatwar.court.CourtierEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * Ein Festgast (seit 2.0): Er tanzt im Reigen, spielt zum Tanz auf, jongliert, speit Feuer oder hüpft im Sack um die Wette. Was er gerade macht, steht in {@link #loop()}; beim Tanz rechnet das
 * Bild aus {@link #since()}, wo im Takt er ist. (Nicht gespeichert: Solange gefeiert wird, schickt {@link Fair} immer genug Leute.)
 */
public class RevellerEntity extends CourtierEntity {
    /** Die Haltung, die er beibehält (leer: keine); {@link #DANCE}: was die Choreografie gerade verlangt. */
    private static final EntityDataAccessor<String> DATA_LOOP = SynchedEntityData.defineId(RevellerEntity.class, EntityDataSerializers.STRING);
    /** Der erste Ton der Musik (Spielzeit der Welt). */
    private static final EntityDataAccessor<Long> DATA_SINCE = SynchedEntityData.defineId(RevellerEntity.class, EntityDataSerializers.LONG);
    /** Womit er spielt oder was er hält: ein Stück aus dem Kleiderschrank der Leute (leer: nichts). */
    private static final EntityDataAccessor<String> DATA_TOOL = SynchedEntityData.defineId(RevellerEntity.class, EntityDataSerializers.STRING);
    /** Beim Tanz: der Block in der Mitte des Kreises, und sein Platz darin (unten acht Bit; darüber, wie viele es sind – 0: Er tanzt nicht mit). */
    private static final EntityDataAccessor<BlockPos> DATA_RING = SynchedEntityData.defineId(RevellerEntity.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Integer> DATA_SLOT = SynchedEntityData.defineId(RevellerEntity.class, EntityDataSerializers.INT);
    public static final String DANCE = "tanz";
    /** Der Akrobat: Arme und Beine von sich gestreckt, {@link #WHEEL_TICKS} Ticks lang dreht er sich über die Hände (wohin, sagt {@link #slot()}: 1 nach rechts, 2 nach links). */
    public static final String WHEEL = "rad";
    public static final int WHEEL_TICKS = 26;
    /** Was er spielt, wenn die Musik beginnt (nur auf dem Server). */
    String part = "";

    public RevellerEntity(EntityType<? extends RevellerEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_LOOP, "");
        builder.define(DATA_SINCE, 0L);
        builder.define(DATA_TOOL, "");
        builder.define(DATA_RING, BlockPos.ZERO);
        builder.define(DATA_SLOT, 0);
    }

    public String loop() {
        return this.entityData.get(DATA_LOOP);
    }

    public long since() {
        return this.entityData.get(DATA_SINCE);
    }

    void loop(String loop, long since) {
        this.entityData.set(DATA_LOOP, loop);
        this.entityData.set(DATA_SINCE, since);
    }

    /** Die Mitte seines Kreises ({@code null}: Er gehört zu keinem). */
    public @Nullable Vec3 ring() {
        return this.count() == 0 ? null : Vec3.atBottomCenterOf(this.entityData.get(DATA_RING));
    }

    public int slot() {
        return this.entityData.get(DATA_SLOT) & 255;
    }

    public int count() {
        return this.entityData.get(DATA_SLOT) >> 8;
    }

    void ring(Vec3 center, int slot, int count) {
        this.entityData.set(DATA_RING, BlockPos.containing(center));
        this.entityData.set(DATA_SLOT, slot | count << 8);
    }

    /** Steht in {@link #slot()} bei einem Spielmann auf dem Jahrmarkt: Die Drehleier spielt schneller als die Musik zum Reigen. */
    public static final int LIVELY = 3;

    void lively() {
        this.entityData.set(DATA_SLOT, LIVELY);
    }

    /** In welche Richtung sein Rad rollt (1 nach rechts, −1 nach links). */
    void spin(int way) {
        this.entityData.set(DATA_SLOT, way > 0 ? 1 : 2);
    }

    public String tool() {
        return this.entityData.get(DATA_TOOL);
    }

    void tool(String tool) {
        this.entityData.set(DATA_TOOL, tool);
    }

    /** Er steht genau dort und schaut genau dorthin (im Tanz und im Wettlauf führt ihn das Fest, nicht sein eigener Kopf). */
    void lead(Vec3 to, float yaw) {
        this.setPos(to.x, to.y, to.z);
        this.setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
        this.setXRot(0.0f);
        this.setDeltaMovement(Vec3.ZERO);
    }

    /** Geführt: Seine eigenen Ziele ruhen so lange. */
    void led(boolean led) {
        if (led != this.isNoAi()) {
            this.setNoAi(led);
            this.send(null, 0.5);
            this.getNavigation().stop();
        }
    }

    @Override
    public @Nullable String posture() {
        String loop = this.loop();
        if (loop.isEmpty()) {
            return super.posture();
        }
        if (loop.equals(DANCE)) {
            return Choreography.figure(Choreography.beat(this.level().getGameTime() - this.since())).clip;
        }
        return loop;
    }

    /** Bleibt er in seiner Haltung, auch wenn er dabei von der Stelle kommt? */
    public boolean keeps() {
        return !this.loop().isEmpty();
    }

    /** Die Fackel brennt. */
    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide() && this.tool().equals("wt_torch") && this.tickCount % 3 == 0) {
            Vec3 ahead = Vec3.directionFromRotation(0.0f, this.yBodyRot);
            Vec3 at = this.position().add(ahead.scale(0.30)).add(-ahead.z * 0.72, 1.86, ahead.x * 0.72);
            this.level().addParticle(this.tickCount % 6 == 0 ? net.minecraft.core.particles.ParticleTypes.SMOKE : net.minecraft.core.particles.ParticleTypes.SMALL_FLAME, at.x, at.y, at.z, 0.0, 0.012, 0.0);
        }
    }

    @Override
    protected boolean wanted() {
        return Fairs.knows(this);
    }

    @Override
    protected boolean talk(ServerPlayer player) {
        return Fairs.talk(player, this);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer server && hand == InteractionHand.MAIN_HAND && this.level() instanceof ServerLevel) {
            boolean glad = Fairs.talk(server, this);
            this.playSound(glad ? ModSounds.humanYes(this.isFeminine()) : ModSounds.humanNo(this.isFeminine()), 0.8f, this.getVoicePitch());
        }
        return InteractionResult.SUCCESS;
    }
}
