package io.github.sirschrolli.kingdomsatwar.entity.creator;

import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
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

/**
 * Was um Schrollis Hof treibt (seit 2.0): die Weltenschlange, die in weitem Bogen um ihn kreist, Augen, groß wie Burgen, die am Himmel auf- und zugehen, ferne Welten und die Räder des
 * Himmels. Es steht unsichtbar in der Mitte des Hofs, tut niemandem etwas und wird nicht gespeichert; gezeichnet wird alles von CreatorVistaRenderer. Die Wege stehen hier, weil auch
 * die Klänge von dort kommen, wo man die Ungeheuer sieht.
 */
public class CreatorVistaEntity extends Entity {
    /** So lang (Blöcke) ist ein Glied der Schlange, und so viele hat sie. */
    public static final double LINK = 7.6;
    public static final int LINKS = 68;
    /** So lange (Ticks) ruft sie, mit offenem Maul. */
    public static final int CALL = 110;
    private static final double RING = 152.0;
    /** So schnell (Blöcke je Tick) stößt sie über den Hof; so lange (Ticks) braucht sie, um vorher unter ihm zu verschwinden und danach wieder aufzusteigen. */
    public static final double DIVE_SPEED = 6.4;
    public static final int SINK = 34;
    /** Wo ihr Kopf beim Stoß beginnt (Blöcke vor der Stelle, an der sie den Boden streift): tief unter dem Rand. */
    private static final double DIVE_FROM = -236.0;
    /** So lange dauert der ganze Stoß, bis auch ihr Schwanz fort ist. */
    public static final int DIVE = SINK + (int) ((DIVE_FROM * -2.0 + LINK * (LINKS + 2)) / DIVE_SPEED);
    private static final EntityDataAccessor<Byte> DATA_FORM = SynchedEntityData.defineId(CreatorVistaEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Long> DATA_DIVE = SynchedEntityData.defineId(CreatorVistaEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Float> DATA_DIVE_YAW = SynchedEntityData.defineId(CreatorVistaEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Vector3fc> DATA_DIVE_AT = SynchedEntityData.defineId(CreatorVistaEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Boolean> DATA_STARING = SynchedEntityData.defineId(CreatorVistaEntity.class, EntityDataSerializers.BOOLEAN);

    /** Ein Auge am Himmel: Richtung (Grad, 0 Osten, 90 Süden), Höhe über dem Horizont (Grad), halbe Breite (Blöcke), wann es dran ist. */
    public record Eye(float yaw, float up, float wide, float phase) {
        /** Die Richtung zu ihm, von der Mitte des Hofs aus. */
        public Vec3 direction() {
            double a = this.yaw * Mth.DEG_TO_RAD;
            double h = this.up * Mth.DEG_TO_RAD;
            return new Vec3(Math.cos(a) * Math.cos(h), Math.sin(h), Math.sin(a) * Math.cos(h));
        }
    }

    /** So weit fort sind die Augen. */
    public static final double EYES_FAR = 196.0;
    private static final Eye[][] EYES = {
            {new Eye(62, 46, 30, 0.1f), new Eye(205, 54, 36, 0.55f)},
            {new Eye(20, 40, 44, 0.0f), new Eye(95, 30, 30, 0.3f), new Eye(160, 48, 50, 0.62f), new Eye(232, 26, 32, 0.15f), new Eye(305, 52, 40, 0.8f)},
            {new Eye(48, 42, 46, 0.2f), new Eye(140, 52, 40, 0.7f), new Eye(215, 34, 52, 0.45f)},
            {new Eye(12, 38, 46, 0.0f), new Eye(58, 58, 34, 0.35f), new Eye(104, 30, 52, 0.6f), new Eye(150, 52, 40, 0.15f), new Eye(198, 34, 56, 0.85f), new Eye(238, 60, 36, 0.5f), new Eye(318, 48, 48, 0.25f)}};

    /** Die Augen über dieser Bühne (1 – 4). */
    public static Eye[] eyes(int form) {
        return EYES[Mth.clamp(form, 1, 4) - 1];
    }

    private int orphaned;
    // nur im Client
    private int callAt = 260;
    private int callStart = -10_000;
    private int gazeAt = 420;
    private float stareO;
    private float stare;

    public CreatorVistaEntity(EntityType<? extends CreatorVistaEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    static CreatorVistaEntity create(ServerLevel level, Vec3 center, int form) {
        CreatorVistaEntity vista = new CreatorVistaEntity(ModEntities.CREATOR_VISTA.get(), level);
        vista.entityData.set(DATA_FORM, (byte) form);
        vista.setPos(center.x, center.y, center.z);
        level.addFreshEntity(vista);
        return vista;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_FORM, (byte) 1);
        builder.define(DATA_DIVE, Long.MIN_VALUE / 2);
        builder.define(DATA_DIVE_YAW, 0.0f);
        builder.define(DATA_DIVE_AT, new Vector3f());
        builder.define(DATA_STARING, false);
    }

    /** Welche Bühne es umgibt (1 der Hof, 2 das Firmament, 3 das Herz der Sonne, 4 das All). */
    public int form() {
        return Mth.clamp(this.entityData.get(DATA_FORM), 1, 4);
    }

    void form(int form) {
        this.entityData.set(DATA_FORM, (byte) form);
    }

    /** Reißen alle Augen auf und starren herab? */
    public boolean staring() {
        return this.entityData.get(DATA_STARING);
    }

    void stare(boolean on) {
        this.entityData.set(DATA_STARING, on);
    }

    /** … wie weit schon (nur im Client, 0 – 1). */
    public float stare(float partialTicks) {
        return Mth.lerp(partialTicks, this.stareO, this.stare);
    }

    // ------------------------------------------------------------------ der Stoß der Schlange

    /** Die Schlange taucht unter den Hof und stößt quer über ihn hinweg: {@code at} (von der Mitte aus) streift sie, in Richtung {@code yaw} (Grad wie ein Blick). */
    void dive(Vec3 at, float yaw) {
        this.entityData.set(DATA_DIVE_AT, new Vector3f((float) at.x, (float) at.y, (float) at.z));
        this.entityData.set(DATA_DIVE_YAW, yaw);
        this.entityData.set(DATA_DIVE, this.level().getGameTime());
    }

    /** Ticks seit Beginn des Stoßes ({@code time}: Spielzeit samt Bruchteil); negativ: Sie kreist wie immer. */
    public float diving(float partialTicks) {
        long since = this.level().getGameTime() - this.entityData.get(DATA_DIVE);
        return since < 0 || since > DIVE + SINK ? -1.0f : since + partialTicks;
    }

    /** Wo ihr Kopf beim Stoß gerade ist: Blöcke vor (negativ) oder hinter der Stelle, die sie streift. */
    public static double diveHead(float since) {
        return DIVE_FROM + (since - SINK) * DIVE_SPEED;
    }

    /** Ihr Leib beim Stoß, von der Mitte des Hofs aus; {@code s}: Blöcke vor oder hinter der Stelle, die sie streift. Aus der Tiefe über den Rand, herab, und wieder hinaus. */
    public Vec3 dive(double s) {
        Vector3fc at = this.entityData.get(DATA_DIVE_AT);
        double r = this.entityData.get(DATA_DIVE_YAW) * Mth.DEG_TO_RAD;
        double far = Math.abs(s);
        // (gut dreißig Blöcke vor und hinter der Stelle liegt sie fast auf dem Boden auf)
        double high = far < 96.0 ? 34.0 * smooth((far - 14.0) / 82.0) : 34.0 - 230.0 * Math.pow((far - 96.0) / 130.0, 1.6);
        return new Vec3(at.x() - Math.sin(r) * s, at.y() + 4.6 + high, at.z() + Math.cos(r) * s);
    }

    private static double smooth(double u) {
        u = Mth.clamp(u, 0.0, 1.0);
        return u * u * (3.0 - 2.0 * u);
    }

    /** So tief (Blöcke) ist die kreisende Schlange gerade abgesunken. */
    private static double sunk(float since) {
        if (since < 0.0f) {
            return 0.0;
        }
        return 190.0 * (since < SINK ? smooth(since / SINK) : smooth((DIVE + SINK - since) / SINK));
    }

    /** Wo der Leib der Schlange {@code back} Blöcke hinter ihrem Kopf ist, von der Mitte des Hofs aus: auf ihrer Bahn oder mitten im Stoß ({@code since}, siehe {@link #diving}). */
    public Vec3 body(double back, float time, float since) {
        if (since >= SINK && since < DIVE) {
            return this.dive(diveHead(since) - back);
        }
        return serpent(back, time).subtract(0.0, sunk(since), 0.0);
    }

    /** Wo der Leib der Schlange {@code back} Blöcke hinter ihrem Kopf ist, von der Mitte des Hofs aus. */
    public static Vec3 serpent(double back, float time) {
        double a = time * 0.0021 - back / RING;
        double r = RING + 9.0 * Math.sin(2.0 * a + 1.3) + 3.4 * Math.sin(back * 0.055 - time * 0.05);
        // (meist über den Mauern: Die des Hofs sind bis zu siebzig Blöcke hoch)
        double h = 66.0 + 44.0 * Math.sin(2.0 * a - 0.6) + 13.0 * Math.sin(5.0 * a) + 3.6 * Math.sin(back * 0.05 - time * 0.043);
        return new Vec3(Math.cos(a) * r, h, Math.sin(a) * r);
    }

    /** Wie weit ihr Maul offen ist (0 – 1). */
    public float mouth(float time, float since) {
        if (since >= SINK && since < DIVE) {
            return 1.0f;
        }
        float t = time - this.callStart;
        float call = t < 0.0f || t > CALL ? 0.0f : Mth.clamp(t / 16.0f, 0.0f, 1.0f) * Mth.clamp((CALL - t) / 26.0f, 0.0f, 1.0f);
        return Math.max(call, 0.06f + 0.05f * Mth.sin(time * 0.04f));
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel level) {
            if (this.tickCount % 40 == 0) {
                boolean alone = level.getEntitiesOfClass(SchrolliEntity.class, this.getBoundingBox().inflate(160.0), s -> s.real() && !s.isRemoved()).isEmpty();
                this.orphaned = alone ? this.orphaned + 1 : 0;
                if (this.orphaned > 8) {
                    this.discard();
                }
            }
            return;
        }
        this.stareO = this.stare;
        this.stare = Mth.clamp(this.stare + (this.staring() ? 0.09f : -0.06f), 0.0f, 1.0f);
        if (this.tickCount >= this.callAt && this.diving(0.0f) < 0.0f) {
            this.callStart = this.tickCount;
            this.callAt = this.tickCount + 620 + this.random.nextInt(520);
            Vec3 head = this.position().add(serpent(0.0, this.tickCount));
            this.level().playLocalSound(head.x, head.y, head.z, ModSounds.SCHROLLI_SERPENT.get(), SoundSource.HOSTILE, 9.0f, 0.92f + this.random.nextFloat() * 0.14f, false);
        }
        if (this.tickCount >= this.gazeAt) {
            this.gazeAt = this.tickCount + 700 + this.random.nextInt(700);
            double a = this.random.nextDouble() * Math.PI * 2.0;
            this.level().playLocalSound(this.getX() + Math.cos(a) * 150.0, this.getY() + 80.0, this.getZ() + Math.sin(a) * 150.0, ModSounds.SCHROLLI_GAZE.get(), SoundSource.HOSTILE, 7.0f,
                    0.9f + this.random.nextFloat() * 0.2f, false);
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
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
