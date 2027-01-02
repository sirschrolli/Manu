package io.github.sirschrolli.kingdomsatwar.entity.sea.deep;

import io.github.sirschrolli.kingdomsatwar.entity.sea.SeaCreatures;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import org.jspecify.annotations.Nullable;

/**
 * Was die beiden bösen Fische der Tiefe gemeinsam haben (seit 2.0): Sie schwimmen immer dorthin, wohin sie schauen, fühlen mit ein paar Strahlen voraus, ob dort
 * noch Wasser ist, suchen sich selbst ihre Beute und sind überall zu treffen, wo man sie sieht. Was sie mit der Beute machen, entscheidet jeder für sich.
 */
public abstract class DeepFishEntity extends Monster {
    /** Unten die Bewegung, darüber ein Zähler (damit dieselbe zweimal hintereinander neu beginnt). */
    private static final EntityDataAccessor<Integer> DATA_ACT = SynchedEntityData.defineId(DeepFishEntity.class, EntityDataSerializers.INT);
    private static final float[] TURNS = {0.0f, 35.0f, -35.0f, 70.0f, -70.0f, 110.0f, -110.0f, 160.0f, -160.0f};
    private static final float[] TILTS = {0.0f, -32.0f, 32.0f, -62.0f, 62.0f};

    /** Länge des Leibs in Blöcken. */
    public final float length;
    private final DeepFishPart[] zones;

    // ---- Server
    protected int actTicks;
    protected double speed;
    protected @Nullable LivingEntity prey;
    private float yawRate;
    private float pitchRate;
    private float dodgeYaw;
    private float dodgePitch;
    private int dodgeTicks;
    private int dry;
    private @Nullable Vec3 goal;
    private int goalTicks;
    private final BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();

    // ---- Client (weich nachgeführt)
    private int actStart;
    private float roll;
    private float rollO;
    private float bend;
    private float bendO;
    private float beat;
    private float beatO;

    /** @param zones Trefferzonen außer der Mitte: wie weit vorn (Blöcke), wie groß */
    protected DeepFishEntity(EntityType<? extends DeepFishEntity> type, Level level, float length, float[][] zones) {
        super(type, level);
        this.length = length;
        this.zones = new DeepFishPart[zones.length];
        for (int i = 0; i < zones.length; i++) {
            this.zones[i] = new DeepFishPart(this, zones[i][0], zones[i][1]);
        }
        // Blick und Neigung lenkt er selbst (sonst setzte die gewöhnliche Steuerung die Neigung jeden Tick zurück)
        this.lookControl = new LookControl(this) {
            @Override
            public void tick() {
            }
        };
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ACT, 0);
    }

    // =====================================================================================
    // Was er gerade vorführt
    // =====================================================================================

    public DeepAct act() {
        return DeepAct.of(this.entityData.get(DATA_ACT) & 255);
    }

    protected void act(DeepAct act) {
        int count = this.entityData.get(DATA_ACT) >> 8;
        this.entityData.set(DATA_ACT, act.ordinal() | (count + 1 & 0xFFFF) << 8);
        this.actTicks = 0;
    }

    /** Wie {@link #act}, aber nur, wenn er es nicht schon tut. */
    protected void keep(DeepAct act) {
        if (this.act() != act) {
            this.act(act);
        }
    }

    /** Ticks seit dem Beginn der Bewegung (für den Zeichner). */
    public float actTime(float partialTick) {
        return this.tickCount - this.actStart + partialTick;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_ACT.equals(key)) {
            this.actStart = this.tickCount;
        }
    }

    /** Wie weit er sich in die Kurve legt (Grad). */
    public float roll(float partialTick) {
        return Mth.lerp(partialTick, this.rollO, this.roll);
    }

    /** Wie weit sich der Schwanz in der Kurve herumlegt (Grad). */
    public float bend(float partialTick) {
        return Mth.lerp(partialTick, this.bendO, this.bend);
    }

    /** Der wievielte Schlag des Schwanzes (mit Bruchteil). */
    public float beat(float partialTick) {
        return Mth.lerp(partialTick, this.beatO, this.beat);
    }

    // =====================================================================================
    // Trefferzonen
    // =====================================================================================

    @Override
    public boolean isMultipartEntity() {
        return true;
    }

    @Override
    public PartEntity<?>[] getParts() {
        return this.zones;
    }

    @Override
    public void recreateFromPacket(ClientboundAddEntityPacket packet) {
        super.recreateFromPacket(packet);
        for (int i = 0; i < this.zones.length; i++) {
            this.zones[i].setId(i + packet.getId() + 1);
        }
    }

    public Vec3 center() {
        return new Vec3(this.getX(), this.getY() + this.getBbHeight() * 0.5, this.getZ());
    }

    /** Wohin er zeigt. */
    public Vec3 ahead() {
        return Vec3.directionFromRotation(this.getXRot(), this.getYRot());
    }

    /** Ein Punkt auf seiner Längsachse: so weit vor der Mitte (Blöcke). */
    public Vec3 point(double far) {
        return this.center().add(this.ahead().scale(far * this.getScale()));
    }

    /** Die Spitze des Mauls. */
    public Vec3 mouth() {
        return this.point(this.length * 0.40);
    }

    private void placeZones() {
        for (DeepFishPart zone : this.zones) {
            Vec3 p = this.point(zone.ahead);
            zone.setOldPosAndRot();
            zone.setPos(p.x, p.y - zone.getBbHeight() * 0.5, p.z);
        }
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    // =====================================================================================
    // Im Wasser
    // =====================================================================================

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    /** Im Wasser trägt es ihn; gelenkt wird in {@link #customServerAiStep}. */
    @Override
    public void travel(Vec3 input) {
        Vec3 v = this.getDeltaMovement();
        this.move(MoverType.SELF, v);
        if (!this.isInWater()) {
            double slide = this.onGround() ? 0.6 : 0.98;
            this.setDeltaMovement(v.x * slide, v.y - 0.06, v.z * slide);
        } else if (this.isDeadOrDying()) {
            this.setDeltaMovement(v.x * 0.92, Math.max(-0.05, v.y * 0.9 - 0.004), v.z * 0.92);
        } else {
            this.setDeltaMovement(v.scale(0.96));
        }
        this.calculateEntityAnimation(false);
    }

    @Override
    public void tick() {
        super.tick();
        this.placeZones();
        if (this.level().isClientSide()) {
            this.follow();
        }
    }

    /** Auf dem Bildschirm: der Schwanz schlägt so schnell, wie er schwimmt; in der Kurve legt er sich herum. */
    private void follow() {
        float turn = Mth.wrapDegrees(this.getYRot() - this.yRotO);
        this.bendO = this.bend;
        this.bend += (Mth.clamp(-turn * 9.0f, -34.0f, 34.0f) - this.bend) * 0.22f;
        this.rollO = this.roll;
        this.roll += (Mth.clamp(turn * 5.0f, -28.0f, 28.0f) - this.roll) * 0.15f;
        double way = this.position().distanceTo(new Vec3(this.xo, this.yo, this.zo));
        this.beatO = this.beat;
        this.beat += (float) Math.min(0.16, 0.006 + way * 2.4 / this.length);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        DeepAct act = this.act();
        if (act != DeepAct.NONE) {
            this.actTicks++;
        }
        if (!this.isInWater()) {
            this.stranded(level);
            return;
        }
        this.dry = 0;
        if (this.tickCount % 10 == 0) {
            this.seek(level);
        }
        this.think(level, act);
        if (act.ticks > 0 && this.act() == act && this.actTicks >= act.ticks) {
            this.finished(level, act);
            if (this.act() == act && this.actTicks >= act.ticks) {
                this.act(DeepAct.NONE);
            }
        }
    }

    /** Ein Tick im Wasser. */
    protected abstract void think(ServerLevel level, DeepAct act);

    /** Die Bewegung ist zu Ende. */
    protected void finished(ServerLevel level, DeepAct act) {
    }

    /** An Land zappelt er zurück ins Wasser – oder erstickt. */
    private void stranded(ServerLevel level) {
        this.keep(DeepAct.NONE);
        if (this.onGround() && this.random.nextInt(8) == 0) {
            float yaw = this.random.nextFloat() * 360.0f;
            Vec3 f = Vec3.directionFromRotation(0.0f, yaw).scale(0.16);
            this.setDeltaMovement(f.x, 0.3, f.z);
            this.setYRot(yaw);
            this.yBodyRot = yaw;
            this.yHeadRot = yaw;
        }
        if (++this.dry > 200 && this.dry % 20 == 0) {
            this.hurtServer(level, this.damageSources().drown(), 2.0f);
        }
    }

    // =====================================================================================
    // Beute
    // =====================================================================================

    /** So weit (Blöcke) bemerkt er jemanden. */
    protected abstract double notice();

    protected boolean edible(LivingEntity e) {
        return e.isAlive() && e.isInWater() && !(e instanceof DeepFishEntity) && !e.isInvulnerable() && this.canAttack(e)
                && !(e instanceof Player p && (p.isCreative() || p.isSpectator()));
    }

    /** Behält seine Beute im Auge oder sucht sich den nächsten Schwimmer; wer ihn verletzt hat, geht vor. */
    private void seek(ServerLevel level) {
        double range = this.notice();
        LivingEntity foe = this.getLastHurtByMob();
        if (foe != null && this.edible(foe) && this.distanceToSqr(foe) < range * range * 2.2) {
            this.prey = foe;
            return;
        }
        LivingEntity now = this.prey;
        if (now != null && this.edible(now) && this.distanceToSqr(now) < range * range * 2.0 && (this.tickCount % 40 != 0 || this.sees(now))) {
            return;
        }
        this.prey = null;
        double best = range * range;
        for (Player player : level.players()) {
            double d = this.distanceToSqr(player);
            // (wer ein Licht bei sich hat oder schnell schwimmt, fällt früher auf; wer still hält, später)
            double k = player.isSprinting() || player.isSwimming() ? 1.0 : 0.7;
            if (d < best * k && this.edible(player) && this.sees(player)) {
                best = d;
                this.prey = player;
            }
        }
        this.setTarget(this.prey);
    }

    /** Hetzt ihn auf jemanden (für Vorführung und Prüfung; von selbst jagt er nur Spieler und wer ihn verletzt). */
    public void hunt(LivingEntity prey) {
        this.prey = prey;
    }

    protected boolean sees(LivingEntity e) {
        return this.getSensing().hasLineOfSight(e);
    }

    protected Vec3 middle(LivingEntity e) {
        return e.position().add(0.0, e.getBbHeight() * 0.5, 0.0);
    }

    // =====================================================================================
    // Schwimmen
    // =====================================================================================

    protected static float yawTo(Vec3 d) {
        return -((float) Mth.atan2(d.x, d.z)) * Mth.RAD_TO_DEG;
    }

    protected static float pitchTo(Vec3 d) {
        return (float) (-Mth.atan2(d.y, d.horizontalDistance()) * Mth.RAD_TO_DEG);
    }

    /** Wie weit (Grad) er noch an diesem Ort vorbeischaut. */
    protected float off(Vec3 target) {
        Vec3 d = target.subtract(this.center());
        return (float) Math.toDegrees(Math.acos(Mth.clamp(this.ahead().dot(d.normalize()), -1.0, 1.0)));
    }

    /** Dreht sich dorthin (höchstens {@code turn} Grad je Tick) und schwimmt nach vorn. */
    protected void steer(float yaw, float pitch, double speed, float turn) {
        float dy = Mth.clamp(Mth.wrapDegrees(yaw - this.getYRot()) * 0.24f, -turn, turn);
        this.yawRate += Mth.clamp(dy - this.yawRate, -turn * 0.3f, turn * 0.3f);
        float dp = Mth.clamp((pitch - this.getXRot()) * 0.24f, -turn, turn);
        this.pitchRate += Mth.clamp(dp - this.pitchRate, -turn * 0.3f, turn * 0.3f);
        this.setYRot(this.getYRot() + this.yawRate);
        this.yBodyRot = this.getYRot();
        this.yHeadRot = this.getYRot();
        this.setXRot(Mth.clamp(this.getXRot() + this.pitchRate, -72.0f, 72.0f));
        this.speed += Mth.clamp(speed - this.speed, -0.035, 0.03);
        this.setDeltaMovement(this.getDeltaMovement().scale(0.62).add(this.ahead().scale(this.speed * 0.38)));
    }

    /** Steht im Wasser und wendet sich dabei einem Ort zu. */
    protected void hover(@Nullable Vec3 face, float turn) {
        float yaw = this.getYRot();
        float pitch = 0.0f;
        if (face != null) {
            Vec3 d = face.subtract(this.center());
            yaw = yawTo(d);
            pitch = Mth.clamp(pitchTo(d), -55.0f, 55.0f);
        }
        this.steer(yaw, pitch, 0.0, turn);
        Vec3 v = this.getDeltaMovement();
        this.setDeltaMovement(v.x * 0.8, v.y * 0.8 + Math.sin(this.tickCount * 0.05) * 0.0012, v.z * 0.8);
    }

    /** Schwimmt auf einen Ort zu, um Fels herum. */
    protected void swimTo(ServerLevel level, Vec3 target, double speed, float turn) {
        Vec3 d = target.subtract(this.center());
        float yaw = yawTo(d);
        float pitch = Mth.clamp(pitchTo(d), -65.0f, 65.0f);
        if (this.dodgeTicks > 0) {
            this.dodgeTicks--;
            yaw = this.dodgeYaw;
            pitch = this.dodgePitch;
        } else if (this.tickCount % 4 == 0) {
            double want = Math.min(d.length(), this.length * 0.4 + 4.0 + speed * 14.0);
            if (this.room(level, yaw, pitch, want) < want) {
                double most = -99.0;
                double reach = this.length * 0.5 + 9.0;
                for (float a : TURNS) {
                    for (float b : TILTS) {
                        float y = yaw + a;
                        float p = Mth.clamp(pitch + b, -70.0f, 70.0f);
                        double room = this.room(level, y, p, reach) - Math.abs(a) * 0.05 - Math.abs(b) * 0.05;
                        if (room > most) {
                            most = room;
                            this.dodgeYaw = y;
                            this.dodgePitch = p;
                        }
                    }
                }
                this.dodgeTicks = 14;
                this.goalTicks -= 30;
                yaw = this.dodgeYaw;
                pitch = this.dodgePitch;
            }
        }
        this.steer(yaw, pitch, speed, this.dodgeTicks > 0 ? turn * 1.5f : turn);
    }

    /** Wie weit in dieser Richtung noch Wasser ist. */
    protected double room(ServerLevel level, float yaw, float pitch, double reach) {
        Vec3 f = Vec3.directionFromRotation(pitch, yaw);
        Vec3 c = this.center();
        double half = this.getBbHeight() * 0.55;
        for (double s = this.getBbWidth() * 0.5; s <= reach; s += 1.0) {
            double y = c.y + f.y * s;
            this.probe.set(Mth.floor(c.x + f.x * s), Mth.floor(y - half), Mth.floor(c.z + f.z * s));
            if (!level.isLoaded(this.probe) || !SeaCreatures.isWater(level, this.probe)) {
                return s;
            }
            this.probe.setY(Mth.floor(y + half));
            if (!SeaCreatures.isWater(level, this.probe)) {
                return s;
            }
        }
        return reach;
    }

    /** Zieht ruhig umher: ein Stück weiter, in der Nähe des Grunds ({@code low}) oder irgendwo im offenen Wasser. */
    protected void roam(ServerLevel level, double speed, boolean low) {
        Vec3 c = this.center();
        if (this.goal == null || --this.goalTicks <= 0 || this.goal.distanceToSqr(c) < 9.0 + this.length) {
            this.goalTicks = 160 + this.random.nextInt(160);
            this.goal = null;
            for (int i = 0; i < 12 && this.goal == null; i++) {
                float yaw = this.getYRot() + (this.random.nextFloat() - 0.5f) * (90.0f + i * 20.0f);
                double far = 10.0 + this.random.nextDouble() * 16.0;
                Vec3 f = Vec3.directionFromRotation(0.0f, yaw);
                BlockPos at = BlockPos.containing(c.x + f.x * far, c.y + (this.random.nextDouble() - 0.5) * 10.0, c.z + f.z * far);
                if (!level.isLoaded(at) || !SeaCreatures.isWater(level, at)) {
                    continue;
                }
                int under = SeaCreatures.depthBelow(level, at, 24);
                double y = low ? at.getY() - Math.max(0.0, under - 2.0 - this.random.nextDouble() * 3.0) : at.getY();
                this.goal = new Vec3(at.getX() + 0.5, y + 0.5, at.getZ() + 0.5);
            }
            if (this.goal == null) {
                this.goal = c.add(Vec3.directionFromRotation(0.0f, this.getYRot() + 150.0f).scale(8.0));
            }
        }
        this.swimTo(level, this.goal, speed, 2.4f);
    }

    protected void forgetWay() {
        this.goal = null;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hit = super.hurtServer(level, source, damage);
        if (hit && source.getEntity() instanceof LivingEntity foe && this.edible(foe)) {
            this.prey = foe;
        }
        return hit;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return true;
    }

    @Override
    public int getMaxHeadXRot() {
        return 1;
    }

    @Override
    public int getMaxHeadYRot() {
        return 1;
    }
}
