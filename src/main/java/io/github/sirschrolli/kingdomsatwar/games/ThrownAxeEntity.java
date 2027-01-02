package io.github.sirschrolli.kingdomsatwar.games;

import io.github.sirschrolli.kingdomsatwar.registry.ArenaGames;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Eine der beiden Äxte der Nordfrau im Flug (seit 2.0): in weitem Bogen an ihrem Gegner vorbei und zurück in ihre Hand. Sie kann zweimal treffen, auf dem Hinweg und auf dem Rückweg. */
public class ThrownAxeEntity extends Entity {
    private static final EntityDataAccessor<Boolean> DATA_RIGHT = SynchedEntityData.defineId(ThrownAxeEntity.class, EntityDataSerializers.BOOLEAN);

    private @Nullable GladiatorEntity owner;
    private Vec3 from = Vec3.ZERO;
    private Vec3 far = Vec3.ZERO;
    private int flight = 20;
    private final Set<UUID> out = new HashSet<>();
    private final Set<UUID> back = new HashSet<>();

    public ThrownAxeEntity(EntityType<? extends ThrownAxeEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    /** {@code ticks}: dann ist sie wieder da. */
    static void hurl(ServerLevel level, GladiatorEntity owner, LivingEntity target, boolean right, int ticks) {
        ThrownAxeEntity axe = new ThrownAxeEntity(ArenaGames.THROWN_AXE.get(), level);
        axe.owner = owner;
        axe.entityData.set(DATA_RIGHT, right);
        axe.from = axe.hand();
        Vec3 dir = target.position().subtract(owner.position()).multiply(1.0, 0.0, 1.0);
        double reach = Math.clamp(dir.length() + 2.5, 5.0, 15.0);
        Vec3 wish = axe.from.add(dir.normalize().scale(reach)).add(0.0, target.getY() - owner.getY() - 0.1, 0.0);
        HitResult wall = level.clip(new ClipContext(axe.from, wish, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
        axe.far = wall.getType() == HitResult.Type.MISS ? wish : wall.getLocation().subtract(dir.normalize().scale(0.5));
        axe.flight = Math.max(8, ticks);
        axe.snapTo(axe.from.x, axe.from.y, axe.from.z, owner.getYRot(), 0.0f);
        level.addFreshEntity(axe);
    }

    private Vec3 hand() {
        float yaw = this.owner.getYRot() * Mth.DEG_TO_RAD;
        double side = this.entityData.get(DATA_RIGHT) ? -0.55 : 0.55;
        return this.owner.position().add(-Mth.sin(yaw) * 0.7 + Mth.cos(yaw) * side, 1.35, Mth.cos(yaw) * 0.7 + Mth.sin(yaw) * side);
    }

    public boolean right() {
        return this.entityData.get(DATA_RIGHT);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_RIGHT, true);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        if (this.owner == null || this.owner.isRemoved() || this.tickCount > this.flight) {
            this.discard();
            return;
        }
        float u = this.tickCount / (float) this.flight;
        boolean leaving = u < 0.5f;
        Vec3 home = leaving ? this.from : this.hand();
        float k = leaving ? u * 2.0f : 2.0f - u * 2.0f;
        k = Mth.sin(k * Mth.HALF_PI);                                                          // (am weitesten Punkt wird sie langsam)
        Vec3 dir = this.far.subtract(home).multiply(1.0, 0.0, 1.0);
        dir = dir.lengthSqr() < 1.0e-3 ? new Vec3(0.0, 0.0, 1.0) : dir.normalize();
        double arc = Mth.sin(k * Mth.PI) * (leaving ? 1.5 : -1.5) * (this.right() ? -1.0 : 1.0);
        Vec3 at = home.lerp(this.far, k).add(-dir.z * arc, 0.0, dir.x * arc);
        this.setPos(at.x, at.y, at.z);
        if (this.tickCount % 4 == 1) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 0.35f, 0.8f + this.random.nextFloat() * 0.2f);
        }
        Set<UUID> met = leaving ? this.out : this.back;
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(0.6, 0.7, 0.6), who -> who.isAlive() && Arenas.opposes(this.owner, who))) {
            if (met.add(victim.getUUID())) {
                Vec3 push = leaving ? dir : dir.scale(-1.0);
                this.owner.swordplay().strike(level, victim, 0.75f, push, 0.25);
            }
        }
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
