package io.github.sirschrolli.kingdomsatwar.magpie;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.arena.StagePlan;
import io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Elstern (seit 2.0). Am Baum sitzen sie auf den Ästen, fliegen von einem zum anderen und steigen auf, wenn jemand kommt; im Kampf zerfällt ihre Anführerin in einen Schwarm von ihnen und steht
 * woanders wieder auf. Gezeichnet, keine Tiere: Was sie am Baum tun, rechnet das Spiel jedes Spielers für sich, der Schwarm folgt allein aus der Zeit.
 */
public class FlockEntity extends Entity {
    /** So viele wohnen auf dem Baum, und so viele sind ein Schwarm. */
    public static final int TREE = 16;
    public static final int SWARM = 18;
    private static final EntityDataAccessor<Integer> DATA_TICKS = SynchedEntityData.defineId(FlockEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Vector3fc> DATA_WAY = SynchedEntityData.defineId(FlockEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Long> DATA_START = SynchedEntityData.defineId(FlockEntity.class, EntityDataSerializers.LONG);
    /** Ihr Schackern (eine echte Elster, siehe CREDITS). */
    private static final SoundEvent CALL = SoundEvent.createVariableRangeEvent(KingdomsAtWar.id("ambient.spot.bird_magpie"));

    /** Ein Vogel am Baum, auf dem Bildschirm. */
    public static final class Bird {
        public Vec3 at = Vec3.ZERO;
        public Vec3 was = Vec3.ZERO;
        private Vec3 speed = Vec3.ZERO;
        public float yaw;
        public float yawWas;
        public float pitch;
        public float pitchWas;
        /** Wo im Flügelschlag er ist (Bogenmaß), und wie kräftig er schlägt. */
        public float flap;
        public float flapWas;
        public float beat = 1.0f;
        public boolean sits = true;
        int perch;
        int wait;
        int scared;
        private float round;
    }

    private final List<Bird> birds = new ArrayList<>();
    private static List<Vec3> perches;

    public FlockEntity(EntityType<? extends FlockEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_TICKS, 0);
        builder.define(DATA_WAY, new Vector3f());
        builder.define(DATA_START, 0L);
    }

    /** Die Vögel auf dem Baum, der auf diesem Erdblock steht. */
    static FlockEntity tree(ServerLevel level, net.minecraft.core.BlockPos root) {
        FlockEntity flock = new FlockEntity(MagpieGuild.FLOCK.get(), level);
        flock.snapTo(root.getX() + 0.5, root.getY(), root.getZ() + 0.5, 0.0f, 0.0f);
        level.addFreshEntity(flock);
        return flock;
    }

    /** Ein Schwarm von hier nach dort, in so vielen Ticks. */
    static FlockEntity swarm(ServerLevel level, Vec3 from, Vec3 to, int ticks) {
        FlockEntity flock = new FlockEntity(MagpieGuild.FLOCK.get(), level);
        flock.snapTo(from.x, from.y, from.z, 0.0f, 0.0f);
        flock.entityData.set(DATA_TICKS, Math.max(4, ticks));
        flock.entityData.set(DATA_WAY, to.subtract(from).toVector3f());
        flock.entityData.set(DATA_START, level.getGameTime());
        level.addFreshEntity(flock);
        return flock;
    }

    /** Ist er ein Schwarm (oder sind es die Vögel am Baum)? */
    public boolean swarms() {
        return this.entityData.get(DATA_TICKS) > 0;
    }

    public List<Bird> birds() {
        return this.birds;
    }

    // =====================================================================================
    // Der Schwarm
    // =====================================================================================

    /** Seit wann er fliegt (Ticks). */
    public float flies(float partial) {
        return this.level().getGameTime() - this.entityData.get(DATA_START) + partial;
    }

    private static float noise(int i, int k) {
        int h = (i * 73_856_093 ^ k * 19_349_663) * 0x45D9F3B;
        h ^= h >>> 15;
        return (h & 0xFFFF) / 65_535.0f;
    }

    /** Wo der Vogel {@code i} zur Zeit {@code t} ist: Sie stieben auseinander, kreisen umeinander und kommen am Ziel wieder zusammen. */
    public Vec3 swarmed(int i, float t) {
        float ticks = this.entityData.get(DATA_TICKS);
        float late = noise(i, 1) * ticks * 0.22f;
        float u = Mth.clamp((t - late) / (ticks * 0.78f), 0.0f, 1.0f);
        float k = u * u * (3.0f - 2.0f * u);
        Vector3fc w = this.entityData.get(DATA_WAY);
        Vec3 way = new Vec3(w.x(), w.y(), w.z());
        Vec3 ahead = way.multiply(1.0, 0.0, 1.0);
        ahead = ahead.lengthSqr() < 0.01 ? new Vec3(0.0, 0.0, 1.0) : ahead.normalize();
        Vec3 aside = new Vec3(-ahead.z, 0.0, ahead.x);
        double wide = Math.sin(u * Math.PI) * (0.9 + 1.5 * noise(i, 2));
        double a = noise(i, 3) * Math.PI * 2.0 + u * (4.5 + 3.0 * noise(i, 4)) * (i % 2 == 0 ? 1.0 : -1.0);
        double body = 0.35 + 1.25 * noise(i, 5);                                                  // aus dieser Höhe ihres Leibes löst er sich
        return this.position().add(way.scale(k)).add(aside.scale(Math.cos(a) * wide + (noise(i, 6) - 0.5) * 0.5)).add(ahead.scale((noise(i, 7) - 0.5) * 0.5 + Math.sin(a * 0.7) * wide * 0.3))
                .add(0.0, body + Math.sin(a) * wide * 0.62 + Math.sin(u * Math.PI) * 0.9, 0.0);
    }

    /** Wie groß er dabei ist (0 bis 1). */
    public float size(int i, float t) {
        float ticks = this.entityData.get(DATA_TICKS);
        float late = noise(i, 1) * ticks * 0.22f;
        float since = t - late;
        float left = ticks + 3.0f + 4.0f * noise(i, 8) - t;
        return Mth.clamp(Math.min(since / 3.0f + 0.25f, left / 3.5f), 0.0f, 1.0f);
    }

    // =====================================================================================
    // Am Baum
    // =====================================================================================

    /** Wo man auf den Ästen sitzen kann (vom Fuß des Baums aus): aus dem Bauplan gelesen. */
    private static List<Vec3> perches() {
        if (perches == null) {
            StagePlan plan = StagePlan.of(Nest.PLAN);
            List<Vec3> found = new ArrayList<>();
            RandomSource random = RandomSource.create(7L);
            for (int tries = 0; tries < 12_000 && found.size() < 72; tries++) {
                int x = random.nextInt(41) - 20;
                int z = random.nextInt(41) - 20;
                int y = 9 + random.nextInt(32);
                if (wood(plan.at(x, y, z)) && plan.at(x, y + 1, z).isAir() && plan.at(x, y + 2, z).isAir()) {
                    Vec3 at = new Vec3(x, y + 1.0, z);
                    if (found.stream().allMatch(other -> other.distanceToSqr(at) > 6.0)) {
                        found.add(at);
                    }
                }
            }
            perches = List.copyOf(found);
        }
        return perches;
    }

    private static boolean wood(BlockState state) {
        return state.is(Blocks.STRIPPED_PALE_OAK_WOOD) || state.is(Blocks.PALE_OAK_WOOD) || state.is(Blocks.MANGROVE_ROOTS) || state.is(Blocks.DARK_OAK_WOOD);
    }

    /** Ein freier Platz (oder irgendeiner). */
    private int free() {
        int count = perches().size();
        for (int i = 0; i < 12; i++) {
            int perch = this.random.nextInt(count);
            if (this.birds.stream().noneMatch(bird -> bird.perch == perch) && wood(this.level().getBlockState(net.minecraft.core.BlockPos.containing(this.position().add(perches().get(perch)).add(0.0, -0.5, 0.0))))) {
                return perch;
            }
        }
        return this.random.nextInt(count);
    }

    private Vec3 perch(Bird bird) {
        return this.position().add(perches().get(bird.perch));
    }

    private void treeTick() {
        if (perches().isEmpty()) {
            return;
        }
        while (this.birds.size() < TREE) {
            Bird bird = new Bird();
            bird.perch = this.free();
            bird.at = this.perch(bird);
            bird.was = bird.at;
            bird.yaw = this.random.nextFloat() * 360.0f;
            bird.yawWas = bird.yaw;
            bird.wait = 60 + this.random.nextInt(500);
            bird.round = this.random.nextFloat() * Mth.TWO_PI;
            this.birds.add(bird);
        }
        Player near = this.tickCount % 5 == 0 ? this.level().getNearestPlayer(this.getX(), this.getY(), this.getZ(), 48.0, false) : null;
        if (this.tickCount % 5 == 0 && this.random.nextInt(70) == 0 && near != null) {
            this.call(this.birds.get(this.random.nextInt(this.birds.size())), 0.7f);
        }
        for (Bird bird : this.birds) {
            bird.was = bird.at;
            bird.yawWas = bird.yaw;
            bird.pitchWas = bird.pitch;
            bird.flapWas = bird.flap;
            boolean startled = near != null && bird.scared == 0 && !near.isCrouching() && near.distanceToSqr(this.getX(), near.getY(), this.getZ()) < 12.0 * 12.0
                    && near.getEyePosition().distanceToSqr(bird.at) < 23.0 * 23.0 && near.getY() > this.getY() - 3.0;
            if (bird.sits) {
                if (startled && this.random.nextInt(3) == 0) {
                    this.off(bird, 200 + this.random.nextInt(180));
                } else if (--bird.wait <= 0) {
                    int does = this.random.nextInt(8);
                    if (does < 3) {
                        this.off(bird, 0);
                        bird.perch = this.free();
                    } else if (does == 3) {
                        this.off(bird, 160 + this.random.nextInt(240));                        // einfach so eine Runde um die Krone
                    } else {
                        bird.yaw += (this.random.nextFloat() - 0.5f) * 150.0f;                 // er hüpft herum und sieht woanders hin
                        bird.yawWas = bird.yaw;
                        bird.was = bird.at.add(0.0, 0.14, 0.0);
                        bird.wait = 60 + this.random.nextInt(400);
                    }
                }
                bird.pitch = Mth.lerp(0.3f, bird.pitch, this.random.nextInt(40) == 0 ? 14.0f : 0.0f);
                continue;
            }
            this.fly(bird);
        }
    }

    private void call(Bird bird, float loud) {
        this.level().playLocalSound(bird.at.x, bird.at.y, bird.at.z, CALL, SoundSource.NEUTRAL, loud, 0.95f + this.random.nextFloat() * 0.12f, false);
    }

    private void off(Bird bird, int scared) {
        bird.sits = false;
        bird.scared = scared;
        bird.speed = new Vec3(this.random.nextDouble() - 0.5, 0.35, this.random.nextDouble() - 0.5).scale(0.5);
        bird.wait = 0;
        if (scared > 0 && this.random.nextInt(4) == 0) {
            this.call(bird, 1.0f);
        }
    }

    private void fly(Bird bird) {
        Vec3 goal;
        if (bird.scared > 0) {
            // er kreist über der Krone, bis es wieder ruhig ist
            bird.scared--;
            bird.round += 0.045f;
            double wide = 11.0 + 5.0 * Math.sin(bird.round * 0.37 + bird.perch);
            goal = this.position().add(Math.cos(bird.round) * wide, 30.0 + 6.0 * Math.sin(bird.round * 0.61 + bird.perch * 1.7), Math.sin(bird.round) * wide);
            if (bird.scared == 0) {
                bird.perch = this.free();
            }
        } else {
            goal = this.perch(bird);
        }
        Vec3 to = goal.subtract(bird.at);
        double far = to.length();
        if (bird.scared == 0 && far < 0.55) {
            bird.at = goal;
            bird.speed = Vec3.ZERO;
            bird.sits = true;
            bird.wait = 80 + this.random.nextInt(500);
            bird.pitch = 0.0f;
            return;
        }
        double fast = bird.scared > 0 ? 0.52 : Mth.clamp(far * 0.16, 0.12, 0.42);
        Vec3 want = to.normalize().scale(fast).add(0.0, bird.scared == 0 && far > 3.0 ? 0.05 : 0.0, 0.0);
        bird.speed = bird.speed.scale(0.84).add(want.scale(0.16));
        bird.at = bird.at.add(bird.speed);
        double along = bird.speed.horizontalDistance();
        if (along > 0.01) {
            float yaw = (float) (Mth.atan2(bird.speed.z, bird.speed.x) * Mth.RAD_TO_DEG) - 90.0f;
            bird.yaw += Mth.clamp(Mth.wrapDegrees(yaw - bird.yaw), -18.0f, 18.0f);
        }
        float pitch = (float) -(Mth.atan2(bird.speed.y, Math.max(0.05, along)) * Mth.RAD_TO_DEG);
        bird.pitch = Mth.lerp(0.25f, bird.pitch, Mth.clamp(pitch, -50.0f, 40.0f));
        // Elstern schlagen kräftig und gleiten dann ein Stück
        boolean glides = Math.floorMod(this.tickCount + bird.perch * 13, 46) > 33 && bird.speed.y < 0.06 && far > 3.0;
        bird.beat = Mth.lerp(0.25f, bird.beat, glides ? 0.12f : 1.0f);
        bird.flap += 0.95f * (0.55f + 0.45f * bird.beat);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            if (!this.swarms()) {
                this.treeTick();
            }
        } else if (this.swarms() ? this.flies(0.0f) > this.entityData.get(DATA_TICKS) + 12 : this.tickCount % 40 == 13 && !Nest.knows(this)) {
            this.discard();
        }
    }

    /** So groß ist, was von ihnen zu sehen ist. */
    public AABB seen() {
        if (this.swarms()) {
            Vector3fc way = this.entityData.get(DATA_WAY);
            return new AABB(this.position(), this.position().add(way.x(), way.y(), way.z())).inflate(4.0);
        }
        return new AABB(this.position(), this.position()).inflate(24.0, 0.0, 24.0).expandTowards(0.0, 48.0, 0.0);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 128.0 * 128.0;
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
