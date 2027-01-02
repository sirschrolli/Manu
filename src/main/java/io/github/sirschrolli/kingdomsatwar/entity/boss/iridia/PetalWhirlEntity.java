package io.github.sirschrolli.kingdomsatwar.entity.boss.iridia;

import io.github.sirschrolli.kingdomsatwar.arena.GiantMeadow;
import io.github.sirschrolli.kingdomsatwar.registry.Iridia;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ein Wirbelsturm voller messerscharfer Blütenblätter: jagt ihrem Gegner nach, reißt ihn mit und zerschneidet ihn. An allem Harten (Helm, Münze, Ring, Eichel) zerfällt er.
 * Gezeichnet wird er aus der Zeit allein (client/renderer/iridia/PetalWhirlRenderer).
 */
public class PetalWhirlEntity extends Entity {
    public static final int LIFE = 190;
    /** So lange wächst er, so lange vergeht er. */
    public static final int GROWS = 14;
    public static final int FADES = 20;
    public static final double RADIUS = 3.1;
    public static final double HEIGHT = 11.0;
    /** Wann er vergeht (in seinen Ticks; 0: noch nicht). */
    private static final EntityDataAccessor<Integer> DATA_END = SynchedEntityData.defineId(PetalWhirlEntity.class, EntityDataSerializers.INT);

    private @Nullable IridiaEntity owner;
    private @Nullable LivingEntity prey;
    private Vec3 speed = Vec3.ZERO;
    private float worn;

    public PetalWhirlEntity(EntityType<? extends PetalWhirlEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    static void release(ServerLevel level, IridiaEntity owner, Vec3 at, @Nullable LivingEntity prey) {
        PetalWhirlEntity whirl = new PetalWhirlEntity(Iridia.WHIRL.get(), level);
        whirl.owner = owner;
        whirl.prey = prey;
        whirl.setPos(at.x, at.y, at.z);
        level.addFreshEntity(whirl);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_END, 0);
    }

    @Override
    protected InterpolationHandler createInterpolationHandler() {
        return LinearInterpolationHandler.create(this, 2);
    }

    /** Wie groß er gerade ist (0 bis 1). */
    public float grown(float partialTick) {
        float t = this.tickCount + partialTick;
        int end = this.entityData.get(DATA_END);
        float in = Mth.clamp(t / GROWS, 0.0f, 1.0f);
        float out = end > 0 ? Mth.clamp((end + FADES - t) / FADES, 0.0f, 1.0f) : 1.0f;
        return in * (2.0f - in) * out;
    }

    /** Er beginnt zu vergehen. */
    public void fade() {
        if (this.entityData.get(DATA_END) == 0) {
            this.entityData.set(DATA_END, Math.max(1, this.tickCount));
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        int end = this.entityData.get(DATA_END);
        if (end > 0) {
            if (this.tickCount > end + FADES) {
                this.discard();
            }
            return;
        }
        if (this.tickCount > LIFE || this.owner == null || this.owner.isRemoved()) {
            this.fade();
            return;
        }
        if (this.tickCount % 18 == 1) {
            level.playSound(null, this.getX(), this.getY() + 2.0, this.getZ(), Iridia.WHIRL_LOOP.get(), SoundSource.HOSTILE, 1.5f, 0.95f + this.random.nextFloat() * 0.1f);
        }
        this.drift();
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(this.position(), this.position()).inflate(RADIUS, 0.0, RADIUS).expandTowards(0.0, HEIGHT - 2.0, 0.0),
                e -> e != this.owner && IridiaEntity.fair(e) && !(e instanceof GlassFlitterEntity))) {
            Vec3 in = this.position().subtract(victim.position()).multiply(1.0, 0.0, 1.0);
            double d = in.length();
            if (d > RADIUS) {
                continue;
            }
            Vec3 dir = d < 0.05 ? new Vec3(1.0, 0.0, 0.0) : in.scale(1.0 / d);
            // im Kreis herum, ein wenig zur Mitte, langsam hinauf
            double up = victim.getY() - this.getY() < 5.0 ? 0.16 : -0.02;
            victim.setDeltaMovement(new Vec3(-dir.z * 0.34 + dir.x * 0.10 + this.speed.x * 0.7, up, dir.x * 0.34 + dir.z * 0.10 + this.speed.z * 0.7));
            victim.needsSync = true;
            victim.resetFallDistance();
            if (this.tickCount % 10 == 0) {
                victim.hurtServer(level, this.damageSources().mobAttack(this.owner), 4.0f);
                level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), Iridia.FLITTER_CUT.get(), SoundSource.HOSTILE, 0.9f, 0.7f + this.random.nextFloat() * 0.3f);
            }
        }
    }

    private void drift() {
        Vec3 want = Vec3.ZERO;
        if (this.prey != null && this.prey.isAlive()) {
            Vec3 to = this.prey.position().subtract(this.position()).multiply(1.0, 0.0, 1.0);
            // er schlingert: Wer quer zu ihm läuft, entkommt
            float sway = Mth.sin(this.tickCount * 0.085f + this.getId()) * 0.7f;
            want = to.lengthSqr() < 0.3 ? Vec3.ZERO : to.normalize().yRot(sway).scale(Math.min(0.25, 0.10 + this.tickCount * 0.002));
        }
        this.speed = this.speed.add(want.subtract(this.speed).scale(0.07));
        double x = this.getX() + this.speed.x;
        double z = this.getZ() + this.speed.z;
        double y = this.getY();
        if (this.owner != null && this.owner.lairPos() != null) {
            Vec3 m = this.owner.middle();
            double dx = x - m.x;
            double dz = z - m.z;
            if (GiantMeadow.hit(dx, dz, 1.2) != null) {
                this.worn += 1.0f;
                x = this.getX();
                z = this.getZ();
                if (this.worn > 22.0f) {
                    this.fade();
                }
            }
            y = Mth.lerp(0.2, y, m.y + GiantMeadow.ground(dx, dz));
        }
        this.setPos(x, y, z);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
