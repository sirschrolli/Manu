package io.github.sirschrolli.kingdomsatwar.entity.creator;

import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * Was Schrolli im Kampf aus Licht und Welten formt (seit 2.0, siehe SchrolliWonders): seine riesigen Hände, die Weltkugel, wenn er sie über den Hof rollen lässt, und die
 * Abbilder alter Bosse. Bewegt werden sie von der Kunst, die sie schuf ({@link #onTick}); hier steht nur, was das Bild wissen muss.
 */
public class CreatorWorkEntity extends Entity implements CreatorGrip.Holder {
    public enum Kind {
        HAND_LEFT, HAND_RIGHT, WORLD, ECHO,
        /** Eine Welt auf ihrer Bahn um die Mitte ({@code what}: welche, 1 bis 4). */
        PLANET
    }

    /** Wie eine Hand ihre Finger hält. */
    public enum Fingers {
        OPEN, FLAT, GRIP, FIST
    }

    private static final EntityDataAccessor<Byte> DATA_KIND = SynchedEntityData.defineId(CreatorWorkEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> DATA_FORM = SynchedEntityData.defineId(CreatorWorkEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> DATA_FINGERS = SynchedEntityData.defineId(CreatorWorkEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Float> DATA_SIZE = SynchedEntityData.defineId(CreatorWorkEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_GONE = SynchedEntityData.defineId(CreatorWorkEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Vector3fc> DATA_TURN = SynchedEntityData.defineId(CreatorWorkEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<String> DATA_WHAT = SynchedEntityData.defineId(CreatorWorkEntity.class, EntityDataSerializers.STRING);
    /** So lange (Ticks) vergeht es, ehe es fort ist. */
    private static final int FADE = 8;

    private @Nullable Consumer<CreatorWorkEntity> onTick;
    private @Nullable SchrolliEntity maker;
    private int left = 400;
    private int gone = -1;
    private boolean letsGo;
    private float grip;
    // für die Kunst, die es führt: wem es folgt, wohin es fällt, auf welcher Seite es steht, welches es ist
    @Nullable UUID follow;
    @Nullable Vec3 aim;
    int side;
    @Nullable String role;
    // nur im Client: weich nachgeführt
    public float sizeO;
    public float size;
    public float curlO;
    public float curl;
    public float spreadO;
    public float spread;
    public float fadeO = 0.0f;
    public float fade = 0.0f;
    public final Quaternionf turnO = new Quaternionf();
    public final Quaternionf turn = new Quaternionf();

    public CreatorWorkEntity(EntityType<? extends CreatorWorkEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    static CreatorWorkEntity create(ServerLevel level, SchrolliEntity maker, Kind kind, Vec3 at, float size, int life) {
        CreatorWorkEntity work = new CreatorWorkEntity(ModEntities.CREATOR_WORK.get(), level);
        work.entityData.set(DATA_KIND, (byte) kind.ordinal());
        work.entityData.set(DATA_FORM, (byte) maker.phase());
        work.entityData.set(DATA_SIZE, size);
        work.maker = maker;
        work.left = life;
        work.setPos(at.x, at.y, at.z);
        return work;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_KIND, (byte) 0);
        builder.define(DATA_FORM, (byte) 1);
        builder.define(DATA_FINGERS, (byte) 0);
        builder.define(DATA_SIZE, 1.0f);
        builder.define(DATA_GONE, false);
        builder.define(DATA_TURN, new Vector3f());
        builder.define(DATA_WHAT, "");
    }

    @Override
    protected InterpolationHandler createInterpolationHandler() {
        return LinearInterpolationHandler.create(this, 2);
    }

    // ------------------------------------------------------------------ Werte

    public Kind kind() {
        return Kind.values()[Mth.clamp(this.entityData.get(DATA_KIND), 0, Kind.values().length - 1)];
    }

    /** Die Gestalt, die es schuf (1 bis 4): danach richten sich die Farben. */
    public int form() {
        return Mth.clamp(this.entityData.get(DATA_FORM), 1, 4);
    }

    public Fingers fingers() {
        return Fingers.values()[Mth.clamp(this.entityData.get(DATA_FINGERS), 0, Fingers.values().length - 1)];
    }

    void fingers(Fingers fingers) {
        this.entityData.set(DATA_FINGERS, (byte) fingers.ordinal());
    }

    /** Größe: bei der Hand ihre Länge, bei der Welt ihr Halbmesser, bei einem Abbild der Maßstab (Blöcke). */
    public float wantedSize() {
        return this.entityData.get(DATA_SIZE);
    }

    void size(float size) {
        this.entityData.set(DATA_SIZE, size);
    }

    /** Neigung, Richtung und Kippung einer Hand (Grad). */
    public Vector3fc angles() {
        return this.entityData.get(DATA_TURN);
    }

    void angles(float pitch, float yaw, float roll) {
        this.entityData.set(DATA_TURN, new Vector3f(pitch, yaw, roll));
    }

    /** Welches Wesen das Abbild zeigt (Kennung seiner Art). */
    public String what() {
        return this.entityData.get(DATA_WHAT);
    }

    CreatorWorkEntity what(String id) {
        this.entityData.set(DATA_WHAT, id);
        return this;
    }

    public boolean isGone() {
        return this.entityData.get(DATA_GONE);
    }

    @Nullable SchrolliEntity maker() {
        return this.maker;
    }

    CreatorWorkEntity onTick(Consumer<CreatorWorkEntity> action) {
        this.onTick = action;
        return this;
    }

    CreatorWorkEntity spawn() {
        this.level().addFreshEntity(this);
        return this;
    }

    /** Es vergeht in Licht. */
    void fadeOut() {
        if (this.gone < 0) {
            this.gone = FADE;
            this.entityData.set(DATA_GONE, true);
            this.ejectHeld();
        }
    }

    // ------------------------------------------------------------------ Takt

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            this.follow();
            return;
        }
        if (this.gone >= 0) {
            if (--this.gone < 0) {
                this.discard();
            }
            return;
        }
        if (this.maker == null || this.maker.isRemoved() || !this.maker.isAlive() || this.maker.attack.shift() || --this.left <= 0) {
            this.fadeOut();
            return;
        }
        if (this.onTick != null) {
            this.onTick.accept(this);
        }
    }

    /** Im Client: Größe, Finger und Drehung gehen weich ihrem Ziel nach; eine rollende Welt dreht sich nach ihrem Weg. */
    private void follow() {
        this.sizeO = this.size;
        this.curlO = this.curl;
        this.spreadO = this.spread;
        this.fadeO = this.fade;
        this.turnO.set(this.turn);
        boolean first = this.tickCount <= 1;
        Kind kind = this.kind();
        boolean round = kind == Kind.WORLD || kind == Kind.PLANET;
        this.size += (this.wantedSize() - this.size) * (first ? round ? 1.0f : 0.25f : 0.22f);
        this.fade = Mth.clamp(this.fade + (this.isGone() ? -1.0f / FADE : 0.16f), 0.0f, 1.0f);
        Fingers fingers = this.fingers();
        float curl = fingers == Fingers.FIST ? 1.0f : fingers == Fingers.GRIP ? 0.62f : fingers == Fingers.OPEN ? 0.12f : 0.0f;
        float spread = fingers == Fingers.OPEN ? 1.0f : fingers == Fingers.GRIP ? 0.5f : 0.0f;
        this.curl += (curl - this.curl) * 0.45f;
        this.spread += (spread - this.spread) * 0.35f;
        if (round) {
            Vec3 way = this.position().subtract(this.xo, this.yo, this.zo).multiply(1.0, 0.0, 1.0);
            float far = (float) way.length();
            if (far > 1.0e-3f) {
                // um die Achse quer zum Weg: unten bleibt sie am Boden haften
                Quaternionf step = new Quaternionf().rotationAxis(far / Math.max(0.5f, this.size), (float) (way.z / far), 0.0f, (float) (-way.x / far));
                this.turn.premul(step);
            } else {
                this.turn.premul(new Quaternionf().rotationY(0.03f));
            }
        } else {
            Vector3fc a = this.angles();
            Quaternionf want = new Quaternionf().rotationYXZ(-a.y() * Mth.DEG_TO_RAD, a.x() * Mth.DEG_TO_RAD, a.z() * Mth.DEG_TO_RAD);
            if (first) {
                this.turn.set(want);
                this.turnO.set(want);
            } else {
                this.turn.slerp(want, 0.45f);
            }
        }
    }

    // ------------------------------------------------------------------ Wen eine Hand hält

    private void ejectHeld() {
        if (this.getFirstPassenger() instanceof LivingEntity held) {
            this.loose(held);
        }
    }

    boolean seize(LivingEntity victim) {
        victim.stopRiding();
        this.grip = 0.0f;
        return victim.startRiding(this, true, true);
    }

    @Nullable LivingEntity held() {
        return this.getFirstPassenger() instanceof LivingEntity e ? e : null;
    }

    @Override
    public void loose(LivingEntity victim) {
        this.letsGo = true;
        victim.stopRiding();
        this.letsGo = false;
        victim.fallDistance = 0.0;
    }

    /** Wer die Schleichtaste hält, windet sich nach gut einer halben Sekunde heraus. */
    @Override
    public boolean holdsOn(Entity passenger) {
        if (this.letsGo || this.gone >= 0 || this.isRemoved() || !passenger.isAlive()) {
            return false;
        }
        this.grip += 1.0f;
        return this.grip < 14.0f;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return this.getPassengers().isEmpty() && (this.kind() == Kind.HAND_LEFT || this.kind() == Kind.HAND_RIGHT);
    }

    /** In der Faust: Kopf und Schultern schauen heraus. */
    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        return SchrolliWonders.grasp(this.wantedSize(), this.angles().y()).add(0.0, 0.6 - passenger.getBbHeight() * 0.5, 0.0);
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        return passenger.position();
    }

    @Override
    public boolean shouldRiderSit() {
        return false;
    }

    // ------------------------------------------------------------------ sonst

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 200.0 * 200.0;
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
    public boolean isPushable() {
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

    /** Sie vergehen mit dem Kampf und werden nie gespeichert. */
    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.discard();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}
