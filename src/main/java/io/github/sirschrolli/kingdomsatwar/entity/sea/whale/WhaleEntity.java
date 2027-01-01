package io.github.sirschrolli.kingdomsatwar.entity.sea.whale;

import io.github.sirschrolli.kingdomsatwar.entity.sea.SeaCreatures;
import io.github.sirschrolli.kingdomsatwar.entity.sea.SharkEntity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.entity.animal.fish.AbstractFish;
import net.minecraft.world.entity.animal.fish.WaterAnimal;
import net.minecraft.world.entity.animal.squid.Squid;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import org.jspecify.annotations.Nullable;

/**
 * Ein Wal (seit 2.0, seine Wahl in der vierten Fragerunde: „Meer: nur Wale“). Er zieht in weiten, trägen Bögen durchs Meer, taucht alle paar Minuten auf, bläst,
 * lässt sich eine Weile tragen und verschwindet mit erhobener Fluke wieder in der Tiefe. Dazwischen springt er, schlägt mit der Fluke, winkt mit der Flosse,
 * singt oder reckt den Kopf aus dem Wasser – jede Art auf ihre Weise ({@link WhaleKind}).
 *
 * <p>Gelenkt wird er von hier aus ganz ohne Wegsuche: Ein so großes Tier dreht langsam, schwimmt immer dorthin, wohin es schaut, und fühlt mit ein paar
 * Strahlen voraus, ob dort noch Meer ist. Wohin der Leib zeigt (steil hinauf beim Sprung, auf der Seite beim Winken), steht in {@link #pitch} und {@link #roll}.
 */
public class WhaleEntity extends WaterAnimal {
    /** Was er sich gerade vorgenommen hat. */
    private enum Plan { CRUISE, RISE, SURFACE, DIVE, RUN_UP, AIR, SING, SPY, HUNT, FLEE, FENCE, HOLE }

    /** Im Sprung fällt er langsamer als ein Stein: So wirkt er so schwer, wie er ist. */
    public static final double AIR_GRAVITY = 0.03;
    private static final byte EVENT_BLOW = 90;
    private static final byte EVENT_CRASH = 91;
    private static final byte EVENT_SLAP = 92;
    private static final byte EVENT_WAVE = 93;
    private static final byte EVENT_LEAP = 94;
    /** Unten die Bewegung, darüber ein Zähler (damit dieselbe zweimal hintereinander neu beginnt). */
    private static final EntityDataAccessor<Integer> DATA_ACT = SynchedEntityData.defineId(WhaleEntity.class, EntityDataSerializers.INT);

    /** Gischt und Schaum (nur auf dem Bildschirm; trägt der Client ein). */
    public static WhaleShow show = WhaleShow.NONE;

    public final WhaleKind kind;
    private final WhalePart[] zones;
    private float zoneScale = 1.0f;

    // ---- Server
    private Plan plan = Plan.CRUISE;
    private int planTicks;
    private int actTicks;
    /** So lange hält die Luft noch. */
    private int breath;
    private int blowsLeft;
    private int blowWait;
    private int breachWait;
    private int songWait;
    private int huntWait;
    private int showsLeft;
    private int nextPhrase;
    private double speed;
    private float yawRate;
    private float pitchRate;
    private @Nullable Vec3 goal;
    private int goalTicks;
    private @Nullable Vec3 home;
    private double surface = Double.NaN;
    private double leapFrom;
    private double leapSpeed;
    private boolean crashed;
    private float dodgeYaw;
    private int dodgeTicks;
    private int dry;
    private @Nullable Vec3 danger;
    /** Das Atemloch im Eis (seine Mitte an der Oberfläche). */
    private @Nullable Vec3 hole;
    private @Nullable LivingEntity prey;
    private @Nullable WhaleEntity leader;
    private @Nullable WhaleEntity mate;
    private final BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();

    // ---- Client (weich nachgeführt)
    private int actStart;
    private float pitch;
    private float pitchO;
    private float roll;
    private float rollO;
    private float bend;
    private float bendO;
    private float beat;
    private float beatO;

    public WhaleEntity(EntityType<? extends WhaleEntity> type, Level level, WhaleKind kind) {
        super(type, level);
        this.kind = kind;
        this.zones = new WhalePart[kind.zones.length];
        for (int i = 0; i < this.zones.length; i++) {
            this.zones[i] = new WhalePart(this, kind.zones[i][0], kind.zones[i][1]);
        }
        this.breath = this.breathTime(0.5f);
        this.breachWait = 700 + this.random.nextInt(2400);
        this.songWait = 400 + this.random.nextInt(2400);
        this.huntWait = 200 + this.random.nextInt(600);
        this.speed = kind.cruise * 0.6;
        // Blick und Neigung lenkt er selbst (sonst setzte die gewöhnliche Steuerung die Neigung jeden Tick zurück)
        this.lookControl = new LookControl(this) {
            @Override
            public void tick() {
            }
        };
    }

    public static AttributeSupplier.Builder createAttributes(WhaleKind kind) {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, kind.health)
                .add(Attributes.MOVEMENT_SPEED, 1.0)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.ATTACK_DAMAGE, kind == WhaleKind.ORCA ? 9.0 : 6.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ACT, 0);
    }

    // =====================================================================================
    // Was er gerade vorführt
    // =====================================================================================

    public WhaleAct act() {
        return WhaleAct.of(this.entityData.get(DATA_ACT) & 255);
    }

    private void act(WhaleAct act) {
        int count = this.entityData.get(DATA_ACT) >> 8;
        this.entityData.set(DATA_ACT, act.ordinal() | (count + 1 & 0xFFFF) << 8);
        this.actTicks = 0;
    }

    /** Ticks seit dem Beginn der Bewegung (für den Zeichner). */
    public float actTime(float partialTick) {
        return this.tickCount - this.actStart + partialTick;
    }

    /** Auf welche Seite er sich dabei dreht (jedes Mal anders). */
    private float side() {
        return ((this.entityData.get(DATA_ACT) >> 8 ^ this.getId()) & 1) == 0 ? 1.0f : -1.0f;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_ACT.equals(key)) {
            this.actStart = this.tickCount;
        }
    }

    /** Wie weit der Leib nach vorn geneigt ist (Grad, nach unten positiv). */
    public float pitch(float partialTick) {
        return Mth.lerp(partialTick, this.pitchO, this.pitch);
    }

    /** Wie weit er auf der Seite liegt (Grad). */
    public float roll(float partialTick) {
        return Mth.lerp(partialTick, this.rollO, this.roll);
    }

    /** Wie weit sich der Schwanz in der Kurve herumlegt (Grad). */
    public float bend(float partialTick) {
        return Mth.lerp(partialTick, this.bendO, this.bend);
    }

    /** Der wievielte Schlag der Fluke (mit Bruchteil). */
    public float beat(float partialTick) {
        return Mth.lerp(partialTick, this.beatO, this.beat);
    }

    public boolean isCalf() {
        return this.getScale() < 0.75f;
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

    /** Ein Punkt an seinem Leib: so weit vorn und oben von der Mitte (Blöcke, bei gewöhnlicher Größe). */
    public Vec3 point(double ahead, double up) {
        Vec3 f = Vec3.directionFromRotation(this.getXRot(), this.getYRot());
        Vec3 u = Vec3.directionFromRotation(this.getXRot() - 90.0f, this.getYRot());
        return this.center().add(f.scale(ahead * this.getScale())).add(u.scale(up * this.getScale()));
    }

    public Vec3 center() {
        return new Vec3(this.getX(), this.getY() + this.getBbHeight() * 0.5, this.getZ());
    }

    private void placeZones() {
        if (this.zoneScale != this.getScale()) {
            this.zoneScale = this.getScale();
            for (WhalePart zone : this.zones) {
                zone.refreshDimensions();
            }
        }
        for (WhalePart zone : this.zones) {
            Vec3 p = this.point(zone.ahead, 0.0);
            zone.setOldPosAndRot();
            zone.setPos(p.x, p.y - zone.getBbHeight() * 0.5, p.z);
        }
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    // =====================================================================================
    // Schwimmen
    // =====================================================================================

    /** Im Wasser trägt es ihn, im Sprung holt ihn die Schwerkraft zurück; gelenkt wird in {@link #customServerAiStep}. */
    @Override
    public void travel(Vec3 input) {
        Vec3 v = this.getDeltaMovement();
        this.move(MoverType.SELF, v);
        if (this.plan == Plan.AIR) {
            this.setDeltaMovement(v.x * 0.995, v.y - AIR_GRAVITY, v.z * 0.995);
        } else if (!this.isInWater()) {
            double slide = this.onGround() ? 0.6 : 0.98;
            this.setDeltaMovement(v.x * slide, v.y - 0.06, v.z * slide);
        } else if (this.isDeadOrDying()) {
            this.setDeltaMovement(v.x * 0.94, Math.max(-0.05, v.y * 0.9 - 0.004), v.z * 0.94);
        }
        this.calculateEntityAnimation(false);
    }

    @Override
    public void tick() {
        super.tick();
        this.placeZones();
        if (this.level().isClientSide()) {
            this.follow();
            show.follow(this);
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        this.planTicks++;
        this.breath--;
        this.breachWait--;
        this.songWait--;
        this.huntWait--;
        WhaleAct act = this.act();
        if (act != WhaleAct.NONE) {
            this.actTicks++;
            this.during(level, act);
            if (act.ticks > 0 && this.actTicks >= act.ticks) {
                this.act(WhaleAct.NONE);
            }
        }
        if (this.home == null) {
            this.home = this.position();
        }
        if (this.plan == Plan.AIR) {
            this.fly(level);
            return;
        }
        if (!this.isInWater()) {
            this.stranded(level);
            return;
        }
        this.dry = 0;
        if (this.tickCount % (this.plan == Plan.RISE || this.plan == Plan.RUN_UP ? 1 : 4) == 0 || Double.isNaN(this.surface)) {
            this.surface = this.findSurface(level);
        }
        if (this.tickCount % 40 == 0) {
            this.findLeader(level);
        }
        switch (this.plan) {
            case CRUISE -> this.cruise(level);
            case RISE -> this.rise(level);
            case SURFACE -> this.rest(level);
            case DIVE -> this.dive(level);
            case RUN_UP -> this.runUp(level);
            case SING -> this.sing(level);
            case SPY -> this.spy();
            case HUNT -> this.hunt(level);
            case FLEE -> this.flee(level);
            case FENCE -> this.fence(level);
            case HOLE -> this.breathe(level);
            case AIR -> { }
        }
    }

    private void plan(Plan plan) {
        this.plan = plan;
        this.planTicks = 0;
        this.goal = null;
    }

    private int breathTime(float share) {
        return (int) ((this.kind.breathMin + this.random.nextInt(this.kind.breathMax - this.kind.breathMin)) * share);
    }

    /** So hoch liegt die Oberfläche über ihm ({@link Double#NaN}: Eis oder Fels darüber). */
    private double findSurface(ServerLevel level) {
        for (int down = 0; down < 4; down++) {
            BlockPos pos = BlockPos.containing(this.getX(), this.center().y - down, this.getZ());
            if (SeaCreatures.isWater(level, pos)) {
                int y = SeaCreatures.surfaceAbove(level, pos, 64);
                return y == Integer.MIN_VALUE ? Double.NaN : y - 0.11;
            }
        }
        return Double.NaN;
    }

    /** So tief liegt seine Mitte, wenn er an der Oberfläche ruht: Der Rücken schaut ein Stück heraus. */
    private double restLevel() {
        return this.surface - this.getBbHeight() * 0.34;
    }

    /** Dreht sich träge dorthin und nimmt die Geschwindigkeit an; geschwommen wird immer nach vorn. */
    private void steer(float yaw, float pitch, double speed, float force) {
        float max = this.kind.turn * force / Math.max(0.5f, this.getScale());
        float turn = Mth.clamp(Mth.wrapDegrees(yaw - this.getYRot()) * 0.07f, -max, max);
        this.yawRate += Mth.clamp(turn - this.yawRate, -max * 0.10f, max * 0.10f);
        float lift = Mth.clamp((pitch - this.getXRot()) * 0.07f, -max * 0.9f, max * 0.9f);
        this.pitchRate += Mth.clamp(lift - this.pitchRate, -max * 0.12f, max * 0.12f);
        this.setYRot(this.getYRot() + this.yawRate);
        this.yBodyRot = this.getYRot();
        this.yHeadRot = this.getYRot();
        this.setXRot(Mth.clamp(this.getXRot() + this.pitchRate, -84.0f, 70.0f));
        this.speed += Mth.clamp(speed - this.speed, -0.012, 0.008 * force);
        this.setDeltaMovement(Vec3.directionFromRotation(this.getXRot(), this.getYRot()).scale(this.speed));
    }

    private static float yawTo(Vec3 d) {
        return -((float) Mth.atan2(d.x, d.z)) * Mth.RAD_TO_DEG;
    }

    private static float pitchTo(Vec3 d) {
        return (float) (-Mth.atan2(d.y, d.horizontalDistance()) * Mth.RAD_TO_DEG);
    }

    /** Schwimmt auf einen Ort zu – um Land und Untiefen herum, nicht über die Oberfläche hinaus und nicht in den Grund. */
    private void swimTo(ServerLevel level, Vec3 target, double speed, float force) {
        Vec3 c = this.center();
        Vec3 d = target.subtract(c);
        float yaw = yawTo(d);
        float pitch = Mth.clamp(pitchTo(d), -34.0f, 34.0f);
        // nicht an die Luft und nicht auf den Grund
        if (!Double.isNaN(this.surface)) {
            double under = this.surface - c.y - this.getBbHeight() * 0.9;
            if (under < 0.0) {
                pitch = Math.max(pitch, 7.0f);
            } else if (under < 3.0) {
                pitch = Math.max(pitch, (float) (-under * 9.0));
            }
        }
        int floor = SeaCreatures.depthBelow(level, BlockPos.containing(c), 8);
        if (floor < this.getBbHeight() * 0.5 + 1.0) {
            pitch = Math.min(pitch, -9.0f);
        } else if (floor < 6) {
            pitch = Math.min(pitch, 14.0f);
        }
        this.steer(this.dodge(level, yaw), pitch, speed, this.dodgeTicks > 0 ? force * 1.5f : force);
    }

    /** Ist voraus kein Meer mehr, sucht er sich die nächste offene Richtung. */
    private float dodge(ServerLevel level, float yaw) {
        if (this.dodgeTicks > 0) {
            this.dodgeTicks--;
        }
        if (this.tickCount % 5 == 0) {
            double reach = this.kind.length * 0.5 * this.getScale() + 7.0 + this.speed * 26.0;
            if (this.free(level, this.getYRot(), reach) < reach) {
                float best = this.getYRot() + 180.0f;
                double most = -1.0;
                for (float turn : new float[] {28.0f, -28.0f, 60.0f, -60.0f, 100.0f, -100.0f, 145.0f, -145.0f}) {
                    double room = this.free(level, this.getYRot() + turn, reach * 1.4) - Math.abs(turn) * 0.035
                            - Math.abs(Mth.wrapDegrees(this.getYRot() + turn - yaw)) * 0.01;
                    if (room > most) {
                        most = room;
                        best = this.getYRot() + turn;
                    }
                }
                this.dodgeYaw = best;
                this.dodgeTicks = 24;
                this.goal = null;
            }
        }
        return this.dodgeTicks > 0 ? this.dodgeYaw : yaw;
    }

    /** Wie weit in dieser Richtung noch Meer ist, tief genug für ihn. */
    private double free(ServerLevel level, float yaw, double reach) {
        Vec3 d = Vec3.directionFromRotation(Mth.clamp(this.getXRot(), -12.0f, 12.0f), yaw);
        Vec3 c = this.center();
        double y = Double.isNaN(this.surface) ? c.y : Math.min(c.y, this.surface - 0.6);
        int below = Math.max(1, Mth.ceil(this.getBbHeight() * 0.5) + 1);
        for (double s = this.kind.length * 0.3 * this.getScale(); s <= reach; s += 1.6) {
            this.probe.set(Mth.floor(c.x + d.x * s), Mth.floor(y + d.y * s * 0.5), Mth.floor(c.z + d.z * s));
            if (!level.isLoaded(this.probe)) {
                return s;
            }
            if (!SeaCreatures.isWater(level, this.probe)) {
                if (!level.getBlockState(this.probe).isAir() || this.probe.getY() < this.surface - 1.0) {
                    return s;
                }
                continue;
            }
            this.probe.move(0, -below, 0);
            if (!SeaCreatures.isWater(level, this.probe) && !SeaCreatures.isWater(level, this.probe.above())) {
                return s;
            }
        }
        return reach;
    }

    // =====================================================================================
    // Reisen
    // =====================================================================================

    private void cruise(ServerLevel level) {
        if (this.breath <= 0) {
            if (Double.isNaN(this.surface)) {
                this.underIce(level);
            } else {
                this.startRise(level);
                return;
            }
        }
        boolean adult = !this.isCalf();
        if (adult && this.kind == WhaleKind.ORCA && this.huntWait <= 0 && this.tickCount % 20 == 0 && this.findPrey(level)) {
            return;
        }
        if (adult && this.leader == null && this.kind.sings() && this.songWait <= 0 && this.breath > 700 && this.under() > 5.0) {
            this.startSong();
            return;
        }
        if (this.kind.leaps() && this.breachWait <= 0 && this.tickCount % 10 == 0 && this.canLeap(level)) {
            this.plan(Plan.RUN_UP);
            return;
        }
        WhaleEntity first = this.leader;
        if (first != null) {
            // im Verband: jeder hat seinen Platz neben und hinter dem ersten, ein Kalb schwimmt dicht an der Seite
            int seed = this.getUUID().hashCode();
            double side = adult ? ((seed & 1) == 0 ? 1.0 : -1.0) * (this.kind.width * 1.6 + (seed >>> 2 & 3) * 1.4) : this.kind.width * 1.15;
            double back = adult ? 1.5 + (seed >>> 5 & 7) * this.kind.length * 0.16 : 0.6;
            double up = adult ? ((seed >>> 9 & 7) - 3.5) * 0.6 : 0.4;
            Vec3 f = Vec3.directionFromRotation(0.0f, first.getYRot());
            Vec3 place = first.center().add(f.scale(6.0 - back)).add(-f.z * side, up, f.x * side);
            double far = place.subtract(this.center()).dot(f) - 6.0;
            double speed = this.kind.cruise * Mth.clamp(1.0 + far * 0.10, 0.55, 2.0);
            this.swimTo(level, place, speed, 1.2f);
            return;
        }
        if (this.goal == null || --this.goalTicks <= 0 || this.goal.distanceToSqr(this.center()) < 36.0) {
            this.pickGoal(level);
        }
        this.swimTo(level, this.goal, this.kind.cruise, 1.0f);
    }

    /** So tief unter der Oberfläche liegt seine Mitte. */
    private double under() {
        return Double.isNaN(this.surface) ? 20.0 : this.surface - this.center().y;
    }

    /** Das nächste Ziel: ein Stück voraus, im weiten Bogen, dort, wo das Meer tief genug ist. */
    private void pickGoal(ServerLevel level) {
        Vec3 c = this.center();
        boolean astray = this.home != null && c.subtract(this.home).horizontalDistanceSqr() > 110.0 * 110.0;
        float ahead = astray ? yawTo(this.home.subtract(c)) : this.getYRot();
        for (int i = 0; i < 16; i++) {
            float yaw = ahead + (this.random.nextFloat() - 0.5f) * (60.0f + i * 20.0f);
            double far = 24.0 + this.random.nextDouble() * 26.0;
            Vec3 f = Vec3.directionFromRotation(0.0f, yaw);
            double x = c.x + f.x * far;
            double z = c.z + f.z * far;
            BlockPos top = BlockPos.containing(x, Double.isNaN(this.surface) ? c.y : this.surface - 1.0, z);
            if (!level.isLoaded(top) || !SeaCreatures.isWater(level, top)) {
                continue;
            }
            int depth = SeaCreatures.depthBelow(level, top, 40);
            if (depth < this.kind.depth * 0.7) {
                continue;
            }
            double low = Math.min(depth - this.getBbHeight(), this.kind == WhaleKind.SPERM ? 34.0 : 18.0);
            double high = this.getBbHeight() * 1.2;
            this.goal = new Vec3(x, top.getY() - (high + this.random.nextDouble() * Math.max(0.0, low - high)), z);
            this.goalTicks = 260 + this.random.nextInt(200);
            return;
        }
        this.goal = c.add(Vec3.directionFromRotation(0.0f, this.getYRot() + 150.0f).scale(20.0));
        this.goalTicks = 120;
    }

    /** Der Erste im Verband: der ausgewachsene mit der kleinsten Kennung im weiten Umkreis ({@code null}: er selbst). */
    private void findLeader(ServerLevel level) {
        WhaleEntity first = null;
        WhaleEntity near = null;
        double best = Double.MAX_VALUE;
        for (WhaleEntity whale : level.getEntitiesOfClass(WhaleEntity.class, this.getBoundingBox().inflate(64.0, 40.0, 64.0))) {
            if (whale == this || whale.kind != this.kind || whale.isCalf() || !whale.isAlive()) {
                continue;
            }
            if (whale.getId() < this.getId() && (first == null || whale.getId() < first.getId())) {
                first = whale;
            }
            double d = whale.distanceToSqr(this);
            if (d < best) {
                best = d;
                near = whale;
            }
        }
        this.leader = this.isCalf() ? near : first;
    }

    /** Unter dem Eis: Ein Narwal bricht sich ein Loch, die anderen suchen weiter. */
    private void underIce(ServerLevel level) {
        if (this.kind != WhaleKind.NARWHAL || !level.getGameRules().get(GameRules.MOB_GRIEFING)) {
            this.breath = 60;
            return;
        }
        BlockPos.MutableBlockPos p = BlockPos.containing(this.center()).mutable();
        for (int i = 0; i < 40; i++) {
            if (!SeaCreatures.isWater(level, p)) {
                break;
            }
            p.move(0, 1, 0);
        }
        if (!level.getBlockState(p).is(Blocks.ICE) || !level.getBlockState(p.above()).isAir()) {
            this.breath = 60;
            return;
        }
        for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, 0, -1), p.offset(1, 0, 1))) {
            if (level.getBlockState(q).is(Blocks.ICE)) {
                level.levelEvent(2001, q, Block.getId(level.getBlockState(q)));
                level.setBlock(q, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        this.hole = new Vec3(p.getX() + 0.5, p.getY() + 0.89, p.getZ() + 0.5);
        this.plan(Plan.HOLE);
        this.blowsLeft = this.kind.blows + this.random.nextInt(2);
        this.blowWait = 20;
        this.act(WhaleAct.SPY);
    }

    /** Im Atemloch steht er aufrecht, der Stoßzahn ragt aus dem Eis; hat er genug Luft, sinkt er wieder hinab. */
    private void breathe(ServerLevel level) {
        Vec3 gap = this.hole;
        boolean done = this.blowsLeft <= 0 && this.blowWait <= 0;
        if (gap == null || this.planTicks > 1200 || done && this.blowWait < -44) {
            this.hole = null;
            this.speed = 0.0;
            this.act(WhaleAct.NONE);
            this.startDive();
            return;
        }
        Vec3 c = this.center();
        double want = gap.y - this.kind.length * this.getScale() * (done ? 0.9 : 0.16);
        Vec3 d = new Vec3(gap.x - c.x, want - c.y, gap.z - c.z);
        this.steer(this.getYRot() + 5.0f, done ? -12.0f : -84.0f, 0.0, 2.4f);
        this.setDeltaMovement(Mth.clamp(d.x * 0.06, -0.07, 0.07), Mth.clamp(d.y * 0.06, -0.08, 0.08), Mth.clamp(d.z * 0.06, -0.07, 0.07));
        if (done) {
            this.blowWait--;
        } else if (d.lengthSqr() < 0.6 && --this.blowWait <= 0 && this.blowsLeft > 0) {
            this.blowsLeft--;
            this.blowWait = this.blowsLeft > 0 ? 56 + this.random.nextInt(40) : 40;
            this.blow(level);
        }
    }

    private void blow(ServerLevel level) {
        level.broadcastEntityEvent(this, EVENT_BLOW);
        this.sound(WhaleSounds.BLOW.get(), this.kind == WhaleKind.BLUE ? 4.0f : this.kind == WhaleKind.NARWHAL ? 1.6f : 3.0f,
                (this.kind == WhaleKind.BLUE ? 0.8f : this.kind.length < 8.0f ? 1.3f : 1.0f) * (this.isCalf() ? 1.4f : 1.0f));
    }

    // =====================================================================================
    // Atmen
    // =====================================================================================

    private void startRise(ServerLevel level) {
        this.plan(Plan.RISE);
        // der ganze Verband holt Luft
        for (WhaleEntity whale : level.getEntitiesOfClass(WhaleEntity.class, this.getBoundingBox().inflate(40.0))) {
            if (whale != this && whale.kind == this.kind && whale.plan == Plan.CRUISE) {
                whale.breath = Math.min(whale.breath, 20 + whale.random.nextInt(120));
            }
        }
    }

    private void rise(ServerLevel level) {
        if (Double.isNaN(this.surface) || this.planTicks > 900) {
            this.breath = 80;
            this.plan(Plan.CRUISE);
            return;
        }
        double up = this.restLevel() - this.center().y;
        if (up < 0.35) {
            this.plan(Plan.SURFACE);
            this.blowsLeft = this.kind.blows + this.random.nextInt(2);
            this.blowWait = 6;
            return;
        }
        float pitch = (float) -Mth.clamp(up * 7.0, 4.0, 36.0);
        this.steer(this.dodge(level, this.getYRot()), pitch, this.kind.cruise * 1.1, 1.3f);
    }

    /** An der Oberfläche: langsam weiterziehen, blasen, vielleicht etwas vorführen, dann abtauchen. */
    private void rest(ServerLevel level) {
        if (Double.isNaN(this.surface)) {
            this.plan(Plan.DIVE);
            return;
        }
        WhaleAct act = this.act();
        boolean shows = act == WhaleAct.SLAP || act == WhaleAct.WAVE;
        this.hold(level, this.restLevel(), act == WhaleAct.SLAP ? 12.0f : 0.0f, this.kind.cruise * (shows ? 0.15 : 0.55));
        if (shows || --this.blowWait > 0) {
            return;
        }
        if (this.blowsLeft > 0) {
            this.blowsLeft--;
            this.blowWait = this.blowsLeft > 0 ? 62 + this.random.nextInt(46) : 50;
            this.act(WhaleAct.BLOW);
            this.blow(level);
            return;
        }
        if (this.showsLeft > 0) {
            this.showsLeft--;
            this.blowWait = 24;
            this.act(WhaleAct.SLAP);
            return;
        }
        float chance = this.random.nextFloat();
        if (this.blowWait < -400 || this.isCalf() && chance < 0.6f) {
            this.startDive();
        } else if (this.kind == WhaleKind.NARWHAL && chance < 0.45f && this.findMate(level)) {
            return;
        } else if (this.kind.spies() && chance < 0.55f) {
            this.plan(Plan.SPY);
            this.act(WhaleAct.SPY);
        } else if (this.kind == WhaleKind.HUMPBACK && chance < 0.28f) {
            this.act(WhaleAct.WAVE);
            this.blowWait = 120;
            this.blowsLeft = this.random.nextInt(2);
        } else if (this.kind != WhaleKind.NARWHAL && this.kind != WhaleKind.BLUE && chance > 0.84f) {
            this.showsLeft = 1 + this.random.nextInt(3);
        } else {
            this.startDive();
        }
    }

    /** Hält die Mitte auf dieser Höhe, das Wasser wiegt ihn. */
    private void hold(ServerLevel level, double height, float pitch, double speed) {
        this.steer(this.dodge(level, this.getYRot()), pitch, speed, 1.0f);
        double lift = Mth.clamp((height + Math.sin(this.tickCount * 0.045) * 0.10 - this.center().y) * 0.06, -0.06, 0.06);
        Vec3 v = this.getDeltaMovement();
        this.setDeltaMovement(v.x, lift, v.z);
    }

    private void startDive() {
        this.plan(Plan.DIVE);
        this.breath = this.breathTime(this.isCalf() ? 0.6f : 1.0f);
        if (this.kind.flukes()) {
            this.act(WhaleAct.DIVE);
        }
    }

    private void dive(ServerLevel level) {
        int floor = SeaCreatures.depthBelow(level, BlockPos.containing(this.center()), 24);
        boolean deep = floor < this.getBbHeight() + 2.5 || this.under() > (this.kind == WhaleKind.SPERM ? 26.0 : 11.0);
        if (this.planTicks > 50 && deep || this.planTicks > 320) {
            this.plan(Plan.CRUISE);
            return;
        }
        float steep = this.planTicks < 70 ? 46.0f : 24.0f;
        if (floor < 9) {
            steep = Math.min(steep, floor * 3.2f);
        }
        this.steer(this.dodge(level, this.getYRot()), steep, this.kind.cruise * 1.1, 1.5f);
    }

    // =====================================================================================
    // Der Sprung
    // =====================================================================================

    /** Genug Wasser unter ihm, offenes Meer voraus, kein Boot und kein Schwimmer, wo er landet. */
    private boolean canLeap(ServerLevel level) {
        if (Double.isNaN(this.surface)) {
            return false;
        }
        Vec3 c = this.center();
        int floor = SeaCreatures.depthBelow(level, BlockPos.containing(c), 24);
        if (this.under() + floor < this.kind.length * 0.62 * this.getScale() + 1.0) {
            this.breachWait = 300;                                                        // zu flach hier
            return false;
        }
        double reach = this.kind.length * 1.8 + 6.0;
        if (this.free(level, this.getYRot(), reach) < reach) {
            return false;
        }
        Vec3 f = Vec3.directionFromRotation(0.0f, this.getYRot());
        Vec3 land = new Vec3(c.x + f.x * this.kind.length, this.surface, c.z + f.z * this.kind.length);
        double wide = this.kind.length * 0.8;
        return level.getEntities(this, new net.minecraft.world.phys.AABB(land, land).inflate(wide, 3.0, wide),
                e -> e instanceof Player || e instanceof net.minecraft.world.entity.vehicle.boat.AbstractBoat).isEmpty();
    }

    /** So schnell muss er hinaus: Die Mitte steigt um gut die halbe Länge. */
    private double leapSpeed() {
        return Math.sqrt(2.0 * AIR_GRAVITY * this.kind.length * this.getScale() * (this.kind == WhaleKind.SPERM ? 0.56 : 0.66));
    }

    private void runUp(ServerLevel level) {
        if (Double.isNaN(this.surface) || this.planTicks > 420) {
            this.breachWait = 900;
            this.plan(Plan.CRUISE);
            return;
        }
        double size = this.kind.length * this.getScale();
        double under = this.under();
        int floor = SeaCreatures.depthBelow(level, BlockPos.containing(this.center()), 24);
        if (this.goal == null) {
            // erst tief genug hinab …
            if (under < size * 0.85 + 1.0 && floor > this.getBbHeight() + 1.0 && this.planTicks < 200) {
                this.steer(this.dodge(level, this.getYRot()), Math.min(38.0f, floor * 5.0f), this.kind.cruise * 1.2, 1.6f);
                return;
            }
            this.goal = this.center();
        }
        // … dann steil hinauf
        double quick = this.leapSpeed();
        this.steer(this.getYRot(), -70.0f, quick * 1.1, 3.4f);
        this.speed = Math.min(quick * 1.1, this.speed + quick * 0.03);
        if (this.getXRot() < -34.0f && under < size * 0.34) {
            Vec3 f = Vec3.directionFromRotation(0.0f, this.getYRot());
            this.leapSpeed = quick;
            this.leapFrom = this.surface;
            this.crashed = false;
            this.setDeltaMovement(f.x * 0.17, quick, f.z * 0.17);
            this.plan(Plan.AIR);
            this.act(WhaleAct.BREACH);
            level.broadcastEntityEvent(this, EVENT_LEAP);
            this.sound(WhaleSounds.LEAP.get(), 3.0f, this.kind.length < 8.0f ? 1.25f : 0.95f);
        }
    }

    /** In der Luft: Die Schwerkraft zieht, der Leib kippt langsam um, dann schlägt er auf. */
    private void fly(ServerLevel level) {
        Vec3 v = this.getDeltaMovement();
        double c = this.center().y;
        float lean = (float) (v.y / this.leapSpeed);
        float want = lean > 0.0f ? -28.0f - 42.0f * lean : -28.0f - 30.0f * lean;
        this.setXRot(Mth.approachDegrees(this.getXRot(), want, 3.2f));
        this.pitchRate = 0.0f;
        if (!this.crashed && v.y < 0.0 && c < this.leapFrom + this.getBbHeight() * 0.55) {
            this.crashed = true;
            this.crash(level);
        }
        if (v.y < 0.0 && c < this.leapFrom - this.getBbHeight() * 0.55 || this.planTicks > 140 || this.onGround()) {
            this.speed = this.kind.cruise * 0.8;
            this.setDeltaMovement(v.scale(0.4));
            this.plan(Plan.CRUISE);
            // manche springen gleich noch einmal
            this.breachWait = this.random.nextFloat() < (this.kind == WhaleKind.HUMPBACK ? 0.45f : 0.25f) ? 60 + this.random.nextInt(80)
                    : (this.kind == WhaleKind.HUMPBACK || this.kind == WhaleKind.ORCA ? 2400 : 5200) + this.random.nextInt(3600);
            for (WhaleEntity whale : level.getEntitiesOfClass(WhaleEntity.class, this.getBoundingBox().inflate(48.0))) {
                if (whale != this && whale.kind == this.kind && whale.random.nextInt(3) == 0) {
                    whale.breachWait = Math.min(whale.breachWait, 40 + whale.random.nextInt(160));      // einer macht es dem anderen nach
                }
            }
        }
    }

    /** Der Aufschlag: eine Wand aus Gischt und eine Welle, die Boote und Schwimmer fortträgt. */
    private void crash(ServerLevel level) {
        level.broadcastEntityEvent(this, EVENT_CRASH);
        this.sound(WhaleSounds.CRASH.get(), this.kind.length > 8.0f ? 6.0f : 3.5f, this.kind.length > 8.0f ? 0.95f : 1.25f);
        this.wave(level, this.center(), this.kind.length * 0.95 * this.getScale(), 0.055 * this.kind.length * this.getScale());
    }

    /** Eine Welle von hier aus: schiebt alles, was schwimmt, fort und hebt es an. */
    private void wave(ServerLevel level, Vec3 from, double radius, double force) {
        for (Entity e : level.getEntities(this, new net.minecraft.world.phys.AABB(from, from).inflate(radius, 4.0, radius),
                e -> !(e instanceof WhaleEntity) && !(e instanceof WhalePart) && !e.isSpectator())) {
            Vec3 d = e.position().subtract(from).multiply(1.0, 0.0, 1.0);
            double far = d.length();
            if (far > radius || !e.isInWater() && !(e instanceof net.minecraft.world.entity.vehicle.boat.AbstractBoat)) {
                continue;
            }
            double k = force * (1.0 - far / radius);
            Vec3 push = far < 0.01 ? Vec3.ZERO : d.scale(k / far);
            e.push(push.x, 0.10 + k * 0.35, push.z);
            e.needsSync = true;
        }
    }

    // =====================================================================================
    // Singen, spähen, fechten
    // =====================================================================================

    private void startSong() {
        this.plan(Plan.SING);
        this.nextPhrase = 20;
        this.act(WhaleAct.SING);
    }

    /** Strophe um Strophe, mit Atempausen dazwischen. */
    private void sing(ServerLevel level) {
        if (this.planTicks >= this.nextPhrase) {
            this.nextPhrase = this.planTicks + 110 + this.random.nextInt(60);
            this.sound(this.kind == WhaleKind.BLUE ? WhaleSounds.DEEP_SONG.get() : WhaleSounds.SONG.get(), 6.0f, 0.95f + this.random.nextFloat() * 0.1f);
            // wer ihn hört, antwortet bald
            for (WhaleEntity whale : level.getEntitiesOfClass(WhaleEntity.class, this.getBoundingBox().inflate(96.0))) {
                if (whale != this && whale.kind.sings()) {
                    whale.songWait = Math.min(whale.songWait, 120 + whale.random.nextInt(260));
                }
            }
        }
        if (this.planTicks > 900 || this.breath < 60) {
            this.songWait = 2400 + this.random.nextInt(4800);
            this.act(WhaleAct.NONE);
            this.plan(Plan.CRUISE);
            return;
        }
        // der Buckelwal hängt beim Singen mit dem Kopf nach unten im Wasser
        this.steer(this.getYRot(), this.kind == WhaleKind.HUMPBACK ? 30.0f : 2.0f, 0.004, 0.7f);
    }

    private void spy() {
        if (this.planTicks > 150 || Double.isNaN(this.surface)) {
            this.act(WhaleAct.NONE);
            this.startDive();
            return;
        }
        this.steer(this.getYRot() + 14.0f, this.planTicks > 125 ? -20.0f : -82.0f, 0.0, 1.9f);
        double want = this.surface - this.kind.length * this.getScale() * (this.planTicks > 120 ? 0.42 : 0.24);
        this.setDeltaMovement(0.0, Mth.clamp((want - this.center().y) * 0.07, -0.09, 0.09), 0.0);
    }

    /** Ein zweiter Narwal an der Oberfläche, der mitmacht. */
    private boolean findMate(ServerLevel level) {
        for (WhaleEntity whale : level.getEntitiesOfClass(WhaleEntity.class, this.getBoundingBox().inflate(18.0, 6.0, 18.0))) {
            if (whale != this && whale.kind == WhaleKind.NARWHAL && !whale.isCalf() && whale.isAlive() && (whale.plan == Plan.SURFACE || whale.plan == Plan.RISE)) {
                this.mate = whale;
                whale.mate = this;
                this.plan(Plan.FENCE);
                whale.plan(Plan.FENCE);
                return true;
            }
        }
        return false;
    }

    private void fence(ServerLevel level) {
        WhaleEntity other = this.mate;
        if (other == null || !other.isAlive() || other.plan != Plan.FENCE || this.planTicks > 620 || Double.isNaN(this.surface)) {
            this.mate = null;
            this.act(WhaleAct.NONE);
            this.startDive();
            return;
        }
        Vec3 d = other.center().subtract(this.center());
        double far = d.horizontalDistance();
        double want = this.kind.length * 1.45;
        float yaw = yawTo(d);
        boolean faces = Math.abs(Mth.wrapDegrees(yaw - this.getYRot())) < 14.0f;
        this.steer(yaw, 0.0f, faces ? Mth.clamp((far - want) * 0.03, -0.05, 0.10) : 0.02, 2.0f);
        double lift = Mth.clamp((this.restLevel() + 0.15 - this.center().y) * 0.06, -0.06, 0.06);
        Vec3 v = this.getDeltaMovement();
        this.setDeltaMovement(v.x, lift, v.z);
        if (faces && Math.abs(far - want) < 1.0 && this.act() == WhaleAct.NONE) {
            this.act(WhaleAct.FENCE);
            if (this.getId() < other.getId()) {
                this.sound(WhaleSounds.TUSK.get(), 1.4f, 0.95f + this.random.nextFloat() * 0.15f);
            }
        }
    }

    // =====================================================================================
    // Jagd, Flucht, Wehr
    // =====================================================================================

    private boolean findPrey(ServerLevel level) {
        LivingEntity best = null;
        double near = 20.0 * 20.0;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(20.0, 10.0, 20.0),
                e -> e.isAlive() && e.isInWater() && (e instanceof AbstractFish || e instanceof Squid || e instanceof SharkEntity))) {
            double d = e.distanceToSqr(this) * (e instanceof AbstractFish ? 1.6 : 1.0);
            if (d < near && this.hasLineOfSight(e)) {
                near = d;
                best = e;
            }
        }
        this.huntWait = 200;
        if (best == null) {
            return false;
        }
        this.startHunt(best);
        return true;
    }

    private void startHunt(LivingEntity prey) {
        this.prey = prey;
        this.plan(Plan.HUNT);
    }

    private void hunt(ServerLevel level) {
        LivingEntity target = this.prey;
        boolean foe = target instanceof Player;
        if (target == null || !target.isAlive() || target.level() != level || this.planTicks > (foe ? 500 : 300) || this.breath < -900 || target.distanceToSqr(this) > 48.0 * 48.0
                || target instanceof Player player && (player.isCreative() || player.isSpectator()) || !target.isInWater() && !target.isPassenger() && this.planTicks > 60) {
            this.prey = null;
            this.huntWait = 1400 + this.random.nextInt(2000);
            this.plan(Plan.CRUISE);
            return;
        }
        Vec3 at = target.getBoundingBox().getCenter().add(target.getDeltaMovement().scale(4.0));
        this.swimTo(level, at, this.kind.fast * (this.planTicks % 120 < 90 ? 1.0 : 0.6), 2.2f);
        Vec3 mouth = this.point(this.kind.length * 0.42, -0.1);
        if (this.act() == WhaleAct.NONE && mouth.distanceTo(target.getBoundingBox().getCenter()) < 2.1 + target.getBbWidth() * 0.5) {
            this.act(WhaleAct.BITE);
            this.sound(WhaleSounds.BITE.get(), 1.2f, 0.9f + this.random.nextFloat() * 0.2f);
        }
    }

    private void flee(ServerLevel level) {
        if (this.planTicks > 260 || this.danger == null) {
            this.danger = null;
            this.plan(Plan.CRUISE);
            return;
        }
        Vec3 away = this.center().subtract(this.danger).multiply(1.0, 0.0, 1.0);
        away = away.lengthSqr() < 1.0e-4 ? Vec3.directionFromRotation(0.0f, this.getYRot()) : away.normalize();
        this.swimTo(level, this.center().add(away.scale(24.0)).add(0.0, -6.0, 0.0), this.kind.fast, 2.0f);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hurt = super.hurtServer(level, source, amount);
        if (!hurt || !this.isAlive() || this.plan == Plan.AIR) {
            return hurt;
        }
        Entity attacker = source.getEntity();
        if (this.kind == WhaleKind.ORCA && attacker instanceof LivingEntity foe && !(foe instanceof WhaleEntity)) {
            // das ganze Rudel geht auf den los, der einen von ihnen angreift
            for (WhaleEntity whale : level.getEntitiesOfClass(WhaleEntity.class, this.getBoundingBox().inflate(40.0))) {
                if (whale.kind == this.kind && !whale.isCalf() && whale.plan != Plan.AIR) {
                    whale.startHunt(foe);
                }
            }
            return true;
        }
        if (attacker != null && !this.isCalf() && this.point(-this.kind.length * 0.42, 0.0).distanceTo(attacker.position()) < 4.5 && this.act() != WhaleAct.SLAP) {
            this.act(WhaleAct.SLAP);                                                      // wer hinter ihm schwimmt, bekommt die Fluke zu spüren
        }
        this.danger = attacker != null ? attacker.position() : this.center().add(this.getLookAngle());
        this.plan(Plan.FLEE);
        return true;
    }

    /** Was mitten in einer Bewegung geschieht. */
    private void during(ServerLevel level, WhaleAct act) {
        switch (act) {
            case SLAP -> {
                if (this.actTicks == WhaleAct.SLAP_HIT) {
                    Vec3 tail = this.point(-this.kind.length * 0.46, 0.0);
                    if (!Double.isNaN(this.surface) && this.surface - tail.y < 2.0) {
                        level.broadcastEntityEvent(this, EVENT_SLAP);
                        this.sound(WhaleSounds.SLAP.get(), 3.5f, this.kind.length < 8.0f ? 1.2f : 0.95f);
                        this.wave(level, tail, 5.0, 0.3);
                    }
                    for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(tail, tail).inflate(2.4),
                            e -> !(e instanceof WhaleEntity) && e.isAlive())) {
                        if (this.danger != null && e.hurtServer(level, this.damageSources().mobAttack(this), 6.0f)) {
                            Vec3 d = e.position().subtract(tail).normalize();
                            e.push(d.x * 0.9, 0.35, d.z * 0.9);
                            e.needsSync = true;
                        }
                    }
                }
            }
            case WAVE -> {
                if (this.actTicks == WhaleAct.WAVE_ONE || this.actTicks == WhaleAct.WAVE_TWO) {
                    level.broadcastEntityEvent(this, EVENT_WAVE);
                    this.sound(WhaleSounds.SLAP.get(), 2.6f, 1.15f);
                }
            }
            case BITE -> {
                LivingEntity target = this.prey;
                if (this.actTicks == WhaleAct.BITE_HIT && target != null && target.isAlive()
                        && this.point(this.kind.length * 0.42, 0.0).distanceTo(target.getBoundingBox().getCenter()) < 3.2 + target.getBbWidth() * 0.5) {
                    this.doHurtTarget(level, target);
                }
            }
            default -> { }
        }
    }

    // =====================================================================================
    // Gestrandet, Tod
    // =====================================================================================

    /** An Land: Er wirft sich dem Wasser entgegen und hält es lange aus. */
    private void stranded(ServerLevel level) {
        this.act(WhaleAct.NONE, false);
        this.setXRot(Mth.approachDegrees(this.getXRot(), 0.0f, 3.0f));
        this.speed = 0.0;
        if (++this.dry % 30 == 0 && this.onGround()) {
            Vec3 to = null;
            double best = Double.MAX_VALUE;
            for (BlockPos p : BlockPos.betweenClosed(this.blockPosition().offset(-14, -4, -14), this.blockPosition().offset(14, 1, 14))) {
                double d = p.distSqr(this.blockPosition());
                if (d < best && SeaCreatures.isWater(level, p) && SeaCreatures.isWater(level, p.below())) {
                    best = d;
                    to = Vec3.atCenterOf(p);
                }
            }
            Vec3 d = to == null ? Vec3.directionFromRotation(0.0f, this.getYRot()) : to.subtract(this.position()).multiply(1.0, 0.0, 1.0).normalize();
            this.setDeltaMovement(d.x * 0.34, 0.34, d.z * 0.34);
            this.setYRot(Mth.approachDegrees(this.getYRot(), yawTo(d), 20.0f));
            this.yBodyRot = this.getYRot();
            this.yHeadRot = this.getYRot();
            this.sound(WhaleSounds.SLAP.get(), 1.0f, 0.8f);
        }
        if (this.dry > 4800 && this.dry % 40 == 0) {
            this.hurtServer(level, this.damageSources().dryOut(), 4.0f);
        }
    }

    private void act(WhaleAct act, boolean again) {
        if (again || this.act() != act) {
            this.act(act);
        }
    }

    /** Wale atmen Luft: Draußen ersticken sie nicht wie ein Fisch (siehe {@link #stranded}). */
    @Override
    protected void handleAirSupply(ServerLevel level, int air) {
        this.setAirSupply(this.getMaxAirSupply());
    }

    /** Er sinkt langsam und löst sich erst dann auf. */
    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (this.deathTime >= 100 && !this.level().isClientSide() && !this.isRemoved()) {
            this.level().broadcastEntityEvent(this, (byte) 60);
            this.remove(Entity.RemovalReason.KILLED);
        }
    }

    // =====================================================================================
    // Auf dem Bildschirm
    // =====================================================================================

    /** Neigung, Lage, Kurve und Flossenschlag weich nachführen; Gischt und Blasen. */
    private void follow() {
        this.pitchO = this.pitch;
        this.rollO = this.roll;
        this.bendO = this.bend;
        this.beatO = this.beat;
        if (this.tickCount <= 2) {
            this.pitch = this.pitchO = this.getXRot();
        }
        double speed = Math.sqrt(this.distanceToSqr(this.xo, this.yo, this.zo));
        this.pitch += (this.getXRot() - this.pitch) * 0.3f;
        float turn = Mth.wrapDegrees(this.getYRot() - this.yRotO);
        this.bend += (Mth.clamp(-turn * 26.0f / this.kind.turn, -52.0f, 52.0f) - this.bend) * 0.09f;
        WhaleAct act = this.act();
        float t = this.actTime(0.0f);
        float want = switch (act) {
            case BREACH -> t < 7.0f ? 0.0f : t < 46.0f ? 128.0f * smooth((t - 7.0f) / 32.0f) : 0.0f;
            case WAVE -> t < 86.0f ? -76.0f : 0.0f;                                         // (die linke Flosse nach oben)
            default -> Mth.clamp(-turn * 9.0f / this.kind.turn, -20.0f, 20.0f);              // in die Kurve gelegt
        };
        if (act == WhaleAct.BREACH) {
            want *= this.side();
        }
        this.roll += (want - this.roll) * (act == WhaleAct.BREACH ? 0.35f : 0.11f);
        float rate = speed > 0.02 ? (float) Mth.clamp(0.5 + 0.5 * speed / this.kind.cruise, 0.55, 2.8) : 0.45f;
        this.beat += rate / (this.kind.beat * Mth.sqrt(Math.max(0.3f, this.getScale())));
        if (this.isInWater() && speed > 0.06 && this.random.nextInt(4) == 0) {
            Vec3 p = this.point((this.random.nextDouble() - 0.7) * this.kind.length * 0.6, this.kind.height * 0.5);
            boolean wet = this.level().getFluidState(BlockPos.containing(p)).isEmpty();
            this.level().addParticle(wet ? ParticleTypes.SPLASH : ParticleTypes.BUBBLE, p.x + (this.random.nextDouble() - 0.5) * this.kind.width, p.y,
                    p.z + (this.random.nextDouble() - 0.5) * this.kind.width, 0.0, 0.03, 0.0);
        }
        if (act == WhaleAct.BREACH && t < 44.0f) {
            // Wasser rinnt an ihm herab
            for (int i = 0; i < 7; i++) {
                Vec3 p = this.point((this.random.nextDouble() - 0.42) * this.kind.length, (this.random.nextDouble() - 0.5) * this.kind.height);
                this.level().addParticle(i < 5 ? ParticleTypes.FALLING_WATER : ParticleTypes.SPLASH, p.x + (this.random.nextDouble() - 0.5) * this.kind.width, p.y,
                        p.z + (this.random.nextDouble() - 0.5) * this.kind.width, 0.0, 0.0, 0.0);
            }
        }
    }

    private static float smooth(float x) {
        float k = Mth.clamp(x, 0.0f, 1.0f);
        return k * k * (3.0f - 2.0f * k);
    }

    @Override
    public void handleEntityEvent(byte id) {
        switch (id) {
            case EVENT_BLOW -> show.blow(this);
            case EVENT_CRASH -> show.crash(this, this.center(), this.kind.length * this.getScale());
            case EVENT_SLAP -> show.crash(this, this.point(-this.kind.length * 0.46, 0.0), this.kind.length * this.getScale() * 0.34);
            case EVENT_WAVE -> show.crash(this, this.point(this.kind.length * 0.16, 0.0).add(0.0, 0.4, 0.0), this.kind.length * this.getScale() * 0.30);
            case EVENT_LEAP -> show.leap(this);
            default -> super.handleEntityEvent(id);
        }
    }

    // =====================================================================================
    // Laute, Erscheinen, Speichern
    // =====================================================================================

    private void sound(SoundEvent sound, float volume, float pitch) {
        Vec3 c = this.center();
        this.level().playSound(null, c.x, c.y, c.z, sound, SoundSource.NEUTRAL, volume, pitch);
    }

    @Override
    public int getAmbientSoundInterval() {
        return 420;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return switch (this.kind) {
            case ORCA -> WhaleSounds.ORCA_CALL.get();
            case NARWHAL -> WhaleSounds.NARWHAL_CALL.get();
            case SPERM -> this.under() > 6.0 ? WhaleSounds.CLICKS.get() : null;
            default -> null;
        };
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return WhaleSounds.HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return WhaleSounds.DEATH.get();
    }

    @Override
    protected SoundEvent getSwimSound() {
        return SoundEvents.DOLPHIN_SWIM;
    }

    @Override
    protected float getSoundVolume() {
        return 2.6f;
    }

    @Override
    public float getVoicePitch() {
        return (this.isCalf() ? 1.45f : 1.0f) * (0.95f + this.random.nextFloat() * 0.1f);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData data) {
        this.grow(0.92f + this.random.nextFloat() * 0.16f);
        return super.finalizeSpawn(level, difficulty, reason, data);
    }

    /** So groß ist er (1: wie üblich; ein Kalb halb so groß). */
    public void grow(float size) {
        AttributeInstance scale = this.getAttribute(Attributes.SCALE);
        if (scale != null) {
            scale.setBaseValue(size);
        }
        if (size < 0.75f) {
            AttributeInstance health = this.getAttribute(Attributes.MAX_HEALTH);
            if (health != null) {
                health.setBaseValue(this.kind.health * 0.4);
            }
            this.setHealth(this.getMaxHealth());
        }
    }

    /** Erst weit draußen verschwindet er: Man soll ihm lange nachsehen können (aber noch dort, wo die Welt tickt, sonst bliebe er für immer stehen). */
    @Override
    public boolean removeWhenFarAway(double distance) {
        return distance > 140.0 * 140.0;
    }

    @Override
    public int getMaxHeadXRot() {
        return 1;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Breath", this.breath);
        output.putInt("BreachWait", this.breachWait);
        output.putInt("SongWait", this.songWait);
        if (this.home != null) {
            output.putDouble("HomeX", this.home.x);
            output.putDouble("HomeZ", this.home.z);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.breath = input.getIntOr("Breath", this.breath);
        this.breachWait = input.getIntOr("BreachWait", this.breachWait);
        this.songWait = input.getIntOr("SongWait", this.songWait);
        double x = input.getDoubleOr("HomeX", Double.NaN);
        if (!Double.isNaN(x)) {
            this.home = new Vec3(x, this.getY(), input.getDoubleOr("HomeZ", this.getZ()));
        }
    }

    // =====================================================================================
    // Vorführen und prüfen
    // =====================================================================================

    /** Auf Befehl (Kreativmodus, Vorführung, Tests): springen, blasen, singen … {@code false}: Das kann er nicht oder es geht hier nicht. */
    public boolean perform(ServerLevel level, WhaleAct act) {
        this.surface = this.findSurface(level);
        if (Double.isNaN(this.surface) || this.plan == Plan.AIR) {
            return false;
        }
        switch (act) {
            case BREACH -> {
                if (!this.kind.leaps()) {
                    return false;
                }
                this.plan(Plan.RUN_UP);
            }
            case BLOW -> this.breath = 0;
            case DIVE -> this.startDive();
            case SING -> {
                if (!this.kind.sings()) {
                    return false;
                }
                this.breath = Math.max(this.breath, 1200);
                this.startSong();
            }
            case SPY -> {
                if (!this.kind.spies()) {
                    return false;
                }
                this.plan(Plan.SPY);
                this.act(WhaleAct.SPY);
            }
            case SLAP, WAVE -> {
                if (act == WhaleAct.WAVE && this.kind != WhaleKind.HUMPBACK) {
                    return false;
                }
                this.plan(Plan.SURFACE);
                this.blowsLeft = 0;
                this.blowWait = 120;
                this.act(act);
            }
            case FENCE -> {
                return this.kind == WhaleKind.NARWHAL && this.findMate(level);
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    /** Was er vorhat (für die Meldungen der Tests). */
    public String describe() {
        return this.kind + " " + this.plan + " seit " + this.planTicks + ", Luft " + this.breath + ", Mitte " + String.format(java.util.Locale.ROOT, "%.2f", this.center().y)
                + ", Oberfläche " + this.surface + ", Neigung " + (int) this.getXRot() + ", Richtung " + (int) Mth.wrapDegrees(this.getYRot()) + ", Tempo "
                + String.format(java.util.Locale.ROOT, "%.3f", this.speed) + ", weicht aus " + this.dodgeTicks + ", " + this.act();
    }

    /** So lange (Ticks) hält die Luft noch. */
    public void holdBreath(int ticks) {
        this.breath = ticks;
    }

    /** Ist er gerade in der Luft? */
    public boolean isLeaping() {
        return this.plan == Plan.AIR;
    }

    /** Ruht er an der Oberfläche? */
    public boolean isResting() {
        return this.plan == Plan.SURFACE || this.plan == Plan.HOLE;
    }

    /** Wen er gerade jagt (oder gegen wen er sich wehrt). */
    public @Nullable LivingEntity prey() {
        return this.prey;
    }

    /** Alle Wale seines Verbands im Umkreis. */
    public List<WhaleEntity> pod() {
        return this.level().getEntitiesOfClass(WhaleEntity.class, this.getBoundingBox().inflate(64.0), w -> w.kind == this.kind && w.isAlive());
    }
}
