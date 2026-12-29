package io.github.sirschrolli.kingdomsatwar.entity.realm;

import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmRaids;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Der Streitwagen (seit 2.0): zwei Rosse, ein Lenker und ein Schütze. Die Rosse steigen, dann rollt er an, durch den Feind hindurch und in
 * weitem Bogen zurück: Was vor die Hufe kommt, wird überrannt, was zu nah an den Rädern steht, trifft die Sensen. Er kann nicht auf der
 * Stelle wenden – wer zur Seite tritt, hinter ihm bleibt oder ihn zwischen Bäume und Häuser lockt, ist im Vorteil. Fällt der Lenker,
 * greift der Schütze nach den Zügeln; fallen beide, gehen die Rosse durch, bis der Wagen bricht. Bricht er vorher, kämpfen die beiden zu
 * Fuß weiter.
 */
public class WarChariotEntity extends RealmWarriorEntity {
    /** Die Rosse steigen (fürs Bild, siehe {@link #showAct}): Gleich fährt er an. */
    public static final int REAR = 0;
    private static final int REAR_TIME = 18;
    /** Höchstes Tempo (Blöcke je Tick) und wie schnell er es erreicht. */
    private static final double TOP = 0.46;
    private static final double GAIN = 0.022;
    /** So viel Grad je Tick dreht er höchstens (im vollen Lauf weniger). */
    private static final float TURN = 5.2f;
    /** Ab diesem Tempo überrennt er. */
    private static final double RUSH = 0.2;
    /** So lange (Ticks) ist einer, den er getroffen hat, vor dem nächsten Treffer sicher. */
    private static final int AGAIN = 16;
    /** So lange (Ticks) gehen die Rosse durch, wenn keiner mehr die Zügel hält. */
    private static final int BOLT = 110;
    /** Wo die beiden stehen: so weit hinter der Mitte, so weit seitlich, so hoch (Blöcke). */
    private static final double DRIVER_BACK = 1.03;
    private static final double ARCHER_BACK = 1.36;
    private static final double DECK_SIDE = 0.28;
    private static final double DECK_HIGH = 0.96;

    private double pace;
    private final Map<UUID, Integer> struck = new HashMap<>();
    private int stuck;
    private int sequence;
    /** Seine Leute steigen im ersten Augenblick auf (nicht schon beim Erschaffen: So kommen sie mit, wer immer ihn in die Welt setzt). */
    private boolean crewless;
    private boolean manned;
    private int bolting;
    private int overrun;
    /** Für das Bild: wie weit die Räder schon gerollt sind (Blöcke). */
    private double rolled;
    private double rolledBefore;

    public WarChariotEntity(EntityType<? extends RealmWarriorEntity> type, Level level) {
        super(type, level, WarriorRole.CHARIOT);
        var step = this.getAttribute(Attributes.STEP_HEIGHT);
        if (step != null) {
            step.setBaseValue(1.1);
        }
        if (!level.isClientSide()) {
            // er sucht keinen Weg wie ein Mann: Er fährt
            this.goalSelector.removeAllGoals(goal -> true);
            this.goalSelector.addGoal(0, new FloatGoal(this));
            this.goalSelector.addGoal(2, new Drive());
        }
    }

    // =====================================================================================
    // Die Besatzung
    // =====================================================================================

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor access, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData group) {
        SpawnGroupData out = super.finalizeSpawn(access, difficulty, reason, group);
        this.crewless = this.getPassengers().isEmpty();
        return out;
    }

    /** Lenker und Schütze steigen auf. */
    private void board(ServerLevel level) {
        this.crewless = false;
        for (WarriorRole role : new WarriorRole[] {WarriorRole.FOOTMAN, this.random.nextInt(3) == 0 ? WarriorRole.LONGBOWMAN : WarriorRole.ARCHER}) {
            RealmWarriorEntity man = ModEntities.REALM_WARRIORS.get(role).get().create(level, EntitySpawnReason.JOCKEY);
            if (man == null) {
                continue;
            }
            man.setRealm(this.realm());
            man.snapTo(this.getX(), this.getY() + DECK_HIGH, this.getZ(), this.getYRot(), 0.0f);
            man.finalizeSpawn(level, level.getCurrentDifficultyAt(this.blockPosition()), EntitySpawnReason.JOCKEY, null);
            man.setRealm(this.realm());
            man.setPersistenceRequired();
            if (this.raid() != null && this.raidGoal() != null) {
                man.joinRaid(this.raid(), this.raidGoal());
            }
            level.addFreshEntity(man);
            man.startRiding(this, true, false);
            if (this.raid() != null) {
                RealmRaids.enlist(level, this.raid(), man);
            }
            man.setTarget(this.getTarget());
        }
        this.manned = !this.getPassengers().isEmpty();
    }

    /** Wer die Zügel hält ({@code null}: keiner). */
    public @Nullable RealmWarriorEntity driver() {
        return this.getFirstPassenger() instanceof RealmWarriorEntity man && man.isAlive() ? man : null;
    }

    private void crew(Consumer<RealmWarriorEntity> what) {
        for (Entity passenger : this.getPassengers()) {
            if (passenger instanceof RealmWarriorEntity man) {
                what.accept(man);
            }
        }
    }

    @Override
    public void setRealm(Realm realm) {
        super.setRealm(realm);
        this.crew(man -> man.setRealm(realm));
    }

    @Override
    public void joinRaid(UUID raid, BlockPos goal) {
        super.joinRaid(raid, goal);
        this.crew(man -> man.joinRaid(raid, goal));
    }

    @Override
    public void setRaidGoal(BlockPos goal) {
        super.setRaidGoal(goal);
        this.crew(man -> man.setRaidGoal(goal));
    }

    @Override
    public void goHome(BlockPos home) {
        super.goHome(home);
        this.crew(man -> man.goHome(home));
    }

    @Override
    public void confine(double radius) {
        super.confine(radius);
        this.crew(man -> man.confine(radius));
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        super.setTarget(target);
        LivingEntity now = this.getTarget();
        if (now != null) {
            this.crew(man -> {
                if (man.getTarget() == null) {
                    man.setTarget(now);
                }
            });
        }
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return this.getPassengers().size() < 2 && passenger instanceof RealmWarriorEntity;
    }

    /** Die Rosse lenkt {@link Drive}, nicht Minecraft (sonst dächte der Wagen nicht mehr selbst). */
    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return null;
    }

    /** Der Lenker steht links vorn, der Schütze rechts hinter ihm. */
    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        boolean driver = this.getPassengers().indexOf(passenger) == 0;
        Vec3 forward = this.ahead();
        Vec3 left = new Vec3(forward.z, 0.0, -forward.x);
        Vec3 at = this.position().add(forward.scale(driver ? -DRIVER_BACK : -ARCHER_BACK)).add(left.scale(driver ? DECK_SIDE : -DECK_SIDE));
        move.accept(passenger, at.x, this.getY() + DECK_HIGH, at.z);
        if (driver && passenger instanceof LivingEntity man) {
            man.setYRot(this.getYRot());
            man.setYBodyRot(this.getYRot());
            man.setYHeadRot(this.getYRot());
        }
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        return this.position().add(this.ahead().scale(-1.9)).add(0.0, 0.3, 0.0);
    }

    private Vec3 ahead() {
        float yaw = this.getYRot() * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(yaw), 0.0, Mth.cos(yaw));
    }

    /** Wagen und Rosse stehen immer, wie sie fahren. */
    @Override
    protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override
            public void clientTick() {
                WarChariotEntity.this.yBodyRot = WarChariotEntity.this.getYRot();
                WarChariotEntity.this.yHeadRot = WarChariotEntity.this.getYRot();
            }
        };
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Crewless", this.crewless);
        output.putBoolean("Manned", this.manned);
        output.putInt("Bolting", this.bolting);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.crewless = input.getBooleanOr("Crewless", false);
        this.manned = input.getBooleanOr("Manned", false);
        this.bolting = input.getIntOr("Bolting", 0);
    }

    // =====================================================================================
    // Fahren
    // =====================================================================================

    /** Er rollt nur, wohin die Rosse ihn ziehen. */
    @Override
    public void travel(Vec3 input) {
        super.travel(Vec3.ZERO);
    }

    @Override
    public void tick() {
        if (this.crewless && this.isAlive() && this.level() instanceof ServerLevel level) {
            this.board(level);
        }
        super.tick();
        Vec3 forward = this.ahead();
        double went = (this.getX() - this.xo) * forward.x + (this.getZ() - this.zo) * forward.z;
        this.rolledBefore = this.rolled;
        this.rolled += Mth.clamp(went, -1.0, 1.0);
        if (this.level() instanceof ServerLevel level) {
            if (this.isAlive()) {
                this.roll(level);
            }
        } else if (went > 0.2) {
            BlockState ground = this.level().getBlockState(this.blockPosition().below());
            if (!ground.isAir()) {
                for (int side = -1; side <= 1; side += 2) {
                    Vec3 wheel = this.position().add(forward.scale(-1.0)).add(new Vec3(forward.z, 0.0, -forward.x).scale(side * 0.95));
                    this.level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), wheel.x, this.getY() + 0.1, wheel.z, -forward.x * 0.1, 0.12, -forward.z * 0.1);
                }
            }
        }
    }

    private void roll(ServerLevel level) {
        this.struck.values().removeIf(until -> until < this.tickCount);
        if (this.pace > RUSH) {
            this.trample(level);
        }
        if (this.pace > 0.1 && this.tickCount % (this.pace > 0.3 ? 5 : 8) == 0) {
            this.playSound(SoundEvents.HORSE_GALLOP, 0.8f, 0.85f + this.random.nextFloat() * 0.2f);
        }
        if (this.pace > 0.06 && this.tickCount % 17 == 0) {
            this.playSound(ModSounds.CHARIOT_ROLL.get(), (float) (0.6 + this.pace * 1.6), (float) (0.78 + this.pace * 0.55));
        }
        if (this.actNumber() == REAR) {
            if (this.tickCount == this.rearUntil - 4 && this.driver() != null) {
                this.playSound(ModSounds.CHARIOT_REINS.get(), 1.2f, 0.95f + this.random.nextFloat() * 0.1f);
            }
            if (this.tickCount >= this.rearUntil) {
                this.showAct(0);
            }
        }
        // hält keiner mehr die Zügel, gehen die Rosse durch, bis der Wagen bricht (der Sieg gilt dem, der zuletzt traf)
        if (!this.manned || this.driver() != null) {
            this.bolting = 0;
        } else if (++this.bolting > BOLT) {
            this.hurtServer(level, this.getLastHurtByPlayer() instanceof Player player ? this.damageSources().playerAttack(player) : this.damageSources().generic(), Float.MAX_VALUE);
        }
    }

    private int rearUntil;

    /** Die Rosse steigen: ein Augenblick, in dem man aus dem Weg gehen kann. */
    private void rear() {
        this.sequence = this.sequence + 1 & 0xFFFF;
        this.rearUntil = this.tickCount + REAR_TIME;
        this.showAct(REAR + 1 | this.sequence << 8);
        this.playSound(SoundEvents.HORSE_ANGRY, 1.6f, 0.9f);
    }

    /** Wie weit die Räder gerollt sind (Blöcke, fürs Bild). */
    public double rolled(float partialTicks) {
        return Mth.lerp(partialTicks, this.rolledBefore, this.rolled);
    }

    /** Wie schnell sie gerade rollen (Blöcke je Tick, fürs Bild). */
    public float rollSpeed() {
        return (float) (this.rolled - this.rolledBefore);
    }

    /** Wen die Rosse überrennen und wen die Sensen treffen. */
    private void trample(ServerLevel level) {
        Vec3 forward = this.ahead();
        Vec3 side = new Vec3(forward.z, 0.0, -forward.x);
        AABB reach = this.getBoundingBox().inflate(2.2, 0.4, 2.2);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, reach, e -> e != this && e.isAlive() && e.getVehicle() != this && this.wounds(e))) {
            if (this.struck.containsKey(victim.getUUID()) || !this.mayReach(victim)) {
                continue;
            }
            Vec3 off = victim.position().subtract(this.position());
            double along = off.x * forward.x + off.z * forward.z;
            double beside = off.x * side.x + off.z * side.z;
            double half = victim.getBbWidth() * 0.5;
            boolean hooves = along > -0.4 && along < 2.1 + half && Math.abs(beside) < 0.95 + half;
            boolean scythe = along > -1.8 && along < -0.2 && Math.abs(beside) >= 0.7 && Math.abs(beside) < 2.0 + half && Math.abs(off.y) < 1.4;
            if (!hooves && !scythe) {
                continue;
            }
            this.struck.put(victim.getUUID(), this.tickCount + AGAIN);
            float power = (float) (this.getAttributeValue(Attributes.ATTACK_DAMAGE) * (scythe ? 1.15 : 0.85 + this.pace));
            boolean hurt = victim.hurtServer(level, this.damageSources().mobAttack(this), power);
            // die Hufe werfen ihn zur Seite, die Sensen reißen ihn mit
            Vec3 push = hooves ? forward.scale(0.7).add(side.scale((beside >= 0.0 ? 1.0 : -1.0) * 0.8)) : forward.scale(0.45);
            victim.push(push.x * this.pace * 1.7, hurt ? 0.28 : 0.10, push.z * this.pace * 1.7);
            victim.needsSync = true;
            if (hurt) {
                this.overrun++;
                level.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY(0.5), victim.getZ(), 8, 0.3, 0.3, 0.3, 0.2);
                this.playSound(scythe ? ModSounds.CHARIOT_SCYTHE.get() : SoundEvents.RAVAGER_ATTACK, 1.2f, scythe ? 1.0f : 1.1f);
            }
            // ein schwerer Leib oder ein Schild bremst ihn
            this.pace *= victim.getBbWidth() > 1.4f || victim.isBlocking() ? 0.45 : 0.86;
        }
    }

    /** Trifft er den? Nur Feinde (und wen er gerade jagt). */
    private boolean wounds(LivingEntity victim) {
        if (victim instanceof RealmWarriorEntity other) {
            return !this.sidesWith(other) && (other == this.getTarget() || other.getTarget() == this
                    || this.getTarget() instanceof RealmWarriorEntity foe && foe.realm() == other.realm());
        }
        return victim == this.getTarget() || this.isIntruder(victim);
    }

    /**
     * Die Fahrt: Die Rosse steigen, dann Anlauf, durch den Feind hindurch, ausrollen, in weitem Bogen wenden, wieder von vorn. Vor Wänden,
     * Bäumen, Wasser und Abgründen lenkt er aus; ohne Gegner folgt er dem Heer.
     */
    private final class Drive extends Goal {
        private @Nullable Vec3 aim;
        private int time;
        private boolean charging;
        private int side = 1;
        private float drift;
        /** So lange steht er schon (Ticks); wer lange genug stand, dessen Rosse steigen vor dem Anlauf. */
        private int rested = 40;

        Drive() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return true;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            getNavigation().stop();
            LivingEntity target = getTarget();
            this.time++;
            if (manned && driver() == null) {
                // durchgegangen: immer geradeaus, mal hierhin, mal dorthin
                this.drift += (getRandom().nextFloat() - 0.5f) * 1.6f;
                this.drift *= 0.94f;
                pace = Math.min(TOP, pace + GAIN);
                float yaw = this.free(getYRot() + this.drift * 3.0f, 4.0) ? getYRot() + this.drift * 3.0f : this.steer(position().add(ahead().scale(12.0)));
                this.drive(yaw);
                return;
            }
            if (actNumber() == REAR) {
                pace = Math.max(0.0, pace - GAIN * 3.0);
                this.drive(target == null ? getYRot() : yawTo(target.position()));
                return;
            }
            Vec3 to = null;
            double want = 0.0;
            if (target != null && target.isAlive()) {
                if (pace < 0.05 && this.rested > 30) {
                    this.aim = null;
                    this.charging = false;
                    this.rested = 0;
                    rear();
                    return;
                }
                to = this.battle(target);
                want = TOP;
            } else {
                this.aim = null;
                BlockPos goal = raidGoal();
                if (raid() != null && goal != null && !blockPosition().closerThan(goal, 7.0)) {
                    to = Vec3.atBottomCenterOf(goal);
                    want = TOP * 0.5;                                                        // im Schritt des Heers
                }
            }
            this.rested = pace < 0.05 ? this.rested + 1 : 0;
            if (to == null) {
                pace = Math.max(0.0, pace - GAIN * 2.0);
                this.drive(getYRot());
                return;
            }
            float yaw = this.steer(to);
            float turn = Math.abs(Mth.wrapDegrees(yaw - getYRot()));
            want *= turn > 70.0f ? 0.45 : turn > 35.0f ? 0.7 : 1.0;
            pace = pace < want ? Math.min(want, pace + GAIN) : Math.max(want, pace - GAIN * 1.6);
            this.drive(yaw);
        }

        private float yawTo(Vec3 to) {
            return (float) (Mth.atan2(to.z - getZ(), to.x - getX()) * Mth.RAD_TO_DEG) - 90.0f;
        }

        /** Wohin er im Kampf fährt: durch den Gegner hindurch und darüber hinaus, dann im Bogen zurück. */
        private Vec3 battle(LivingEntity target) {
            double distance = Math.sqrt(distanceToSqr(target.getX(), getY(), target.getZ()));
            Vec3 way = target.position().subtract(position()).multiply(1.0, 0.0, 1.0);
            way = way.lengthSqr() < 0.01 ? ahead() : way.normalize();
            if (this.aim == null || this.time > 130 || this.aim.subtract(position()).horizontalDistance() < 3.0) {
                this.time = 0;
                this.charging = !this.charging && distance > 8.0;
                if (this.charging) {
                    this.aim = target.position().add(way.scale(13.0));
                } else {
                    this.side = getRandom().nextInt(4) == 0 ? -this.side : this.side;
                    this.aim = target.position().add(ahead().yRot(this.side * 0.9f).scale(16.0));
                }
            }
            if (this.charging && distance > 6.0) {
                // im Anlauf hält er auf ihn zu; auf den letzten Metern kann er nicht mehr nachlenken – wer dann zur Seite tritt, ist vorbei
                this.aim = target.position().add(way.scale(13.0));
            }
            return this.aim;
        }

        /** Die Richtung, in der es am ehesten zum Ziel geht, ohne irgendwo anzustoßen. */
        private float steer(Vec3 to) {
            float straight = this.yawTo(to);
            float ease = getYRot() + Mth.clamp(Mth.wrapDegrees(straight - getYRot()), -30.0f, 30.0f);
            if (this.free(ease, 5.0)) {
                return straight;
            }
            float best = getYRot() + 180.0f;
            float cost = Float.MAX_VALUE;
            for (int k = 0; k <= 8; k++) {
                for (int s = -1; s <= 1; s += 2) {
                    float yaw = getYRot() + s * k * 20.0f;
                    if (!this.free(yaw, 5.0)) {
                        continue;
                    }
                    float c = Math.abs(Mth.wrapDegrees(straight - yaw)) + k * 6.0f;
                    if (c < cost) {
                        cost = c;
                        best = yaw;
                    }
                }
            }
            return best;
        }

        /** Ist der Weg dorthin breit und eben genug? */
        private boolean free(float yaw, double length) {
            float a = yaw * Mth.DEG_TO_RAD;
            Vec3 way = new Vec3(-Mth.sin(a), 0.0, Mth.cos(a));
            Vec3 across = new Vec3(way.z, 0.0, -way.x);
            boolean wet = isInWater();
            int before = Mth.floor(getY() + 0.1);
            for (double d = 1.6; d <= length; d += 1.0) {
                int next = before;
                for (int s = -1; s <= 1; s++) {
                    Vec3 at = position().add(way.scale(d)).add(across.scale(s * 1.1));
                    int x = Mth.floor(at.x);
                    int z = Mth.floor(at.z);
                    int y = level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                    BlockPos ground = new BlockPos(x, y - 1, z);
                    BlockState floor = level().getBlockState(ground);
                    if (Math.abs(y - before) > 1 || !wet && !floor.getFluidState().isEmpty() || floor.getCollisionShape(level(), ground).max(Direction.Axis.Y) > 1.0
                            || level().getBlockState(ground.above()).is(Blocks.FIRE)) {
                        return false;
                    }
                    if (s == 0) {
                        next = y;
                    }
                }
                before = next;
            }
            return true;
        }

        private void drive(float yaw) {
            float most = TURN * (float) (1.25 - pace / TOP * 0.6);
            if (Math.abs(pace) > 0.03 || Math.abs(Mth.wrapDegrees(yaw - getYRot())) > 8.0f) {
                setYRot(Mth.approachDegrees(getYRot(), yaw, Math.abs(pace) > 0.03 ? most : 1.8f));
            }
            setYBodyRot(getYRot());
            setYHeadRot(getYRot());
            stuck = horizontalCollision && pace > 0.08 ? stuck + 1 : Math.max(0, stuck - 1);
            if (stuck > 12) {
                pace = -0.14;                                                               // ein Stück zurück, dann in eine andere Richtung
                this.side = -this.side;
                this.aim = null;
                stuck = 0;
            }
            Vec3 way = ahead().scale(pace);
            setDeltaMovement(way.x, getDeltaMovement().y, way.z);
        }
    }

    /** Wie schnell er gerade ist (Blöcke je Tick). */
    public double pace() {
        return this.pace;
    }

    /** Wie viele Hufe und Sensen schon getroffen haben. */
    public int overrun() {
        return this.overrun;
    }

    // =====================================================================================
    // Bruch
    // =====================================================================================

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (this.level() instanceof ServerLevel level && this.deathTime == 1) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SPRUCE_PLANKS.defaultBlockState()), this.getX(), this.getY() + 1.0, this.getZ(), 90, 1.1, 0.7, 1.1, 0.15);
            level.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 0.6, this.getZ(), 24, 1.2, 0.4, 1.2, 0.03);
            level.playSound(null, this.blockPosition(), ModSounds.CHARIOT_CRASH.get(), this.getSoundSource(), 1.8f, 1.0f);
            this.ejectPassengers();
        }
        if (this.deathTime >= 40 && !this.level().isClientSide() && !this.isRemoved()) {
            this.level().broadcastEntityEvent(this, (byte) 60);
            this.remove(RemovalReason.KILLED);
        }
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return SoundEvents.HORSE_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return this.random.nextBoolean() ? SoundEvents.HORSE_HURT : SoundEvents.WOOD_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.HORSE_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {}

    @Override
    public boolean causeFallDamage(double height, float factor, DamageSource source) {
        return super.causeFallDamage(Math.max(0.0, height - 2.0), factor, source);
    }
}
