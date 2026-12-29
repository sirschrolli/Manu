package io.github.sirschrolli.kingdomsatwar.entity.realm.ruler;

import io.github.sirschrolli.kingdomsatwar.registry.RulerEntities;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Morwens geworfene Rabensense (seit 2.0): Sie kreist flach über den Boden, fliegt eine weite Schleife um ihr Ziel und kehrt in ihre Hand
 * zurück. Auf dem Hinweg und auf dem Rückweg trifft sie jeden, der im Weg steht, je einmal; wer sich duckt oder springt, dem fliegt sie
 * nicht davon – ausweichen muss man zur Seite.
 */
public class ThrownScytheEntity extends Entity {
    private static final float DAMAGE = 12.0f;
    private @Nullable UUID owner;
    private Vec3 from = Vec3.ZERO;
    private Vec3 ahead = Vec3.ZERO;
    private Vec3 side = Vec3.ZERO;
    private int life = 22;
    private final Map<UUID, Integer> hit = new HashMap<>();

    public ThrownScytheEntity(EntityType<? extends ThrownScytheEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    /** Sie wirft die Sense: eine Schleife durch ihr Ziel, nach {@code ticks} Ticks ist sie zurück. */
    public static void hurl(RealmLordEntity lord, ServerLevel level, int ticks) {
        ThrownScytheEntity scythe = new ThrownScytheEntity(RulerEntities.THROWN_SCYTHE.get(), level);
        LivingEntity target = lord.getTarget();
        Vec3 dir = target == null ? lord.forward() : lord.toward(target.position());
        double far = target == null ? 9.0 : Mth.clamp(lord.flat(target) + 2.2, 6.0, 15.0);
        scythe.owner = lord.getUUID();
        scythe.from = lord.position().add(0.0, 1.05, 0.0);
        scythe.ahead = dir.scale(far);
        scythe.side = new Vec3(dir.z, 0.0, -dir.x).scale(far * 0.22 * (level.getRandom().nextBoolean() ? 1.0 : -1.0));
        scythe.life = ticks;
        if (target != null) {
            scythe.ahead = scythe.ahead.add(0.0, Mth.clamp(target.getY() - lord.getY(), -3.0, 3.0), 0.0);
        }
        Vec3 p = scythe.point(0);
        scythe.snapTo(p.x, p.y, p.z, 0.0f, 0.0f);
        level.addFreshEntity(scythe);
        level.playSound(null, p.x, p.y, p.z, SoundEvents.TRIDENT_THROW, SoundSource.HOSTILE, 2.0f, 0.6f);
    }

    /** Wo sie nach so vielen Ticks ist: hinaus auf der einen Seite, zurück auf der anderen – zurück zu ihr, wo immer sie steht. */
    private Vec3 point(int tick) {
        double u = Mth.clamp(tick / (double) this.life, 0.0, 1.0);
        double out = Math.sin(Math.PI * Math.pow(u, 0.86));
        double across = Math.sin(2.0 * Math.PI * u);
        Vec3 p = this.from.add(this.ahead.scale(out)).add(this.side.scale(across));
        if (u > 0.5 && this.level() instanceof ServerLevel level && this.owner != null && level.getEntity(this.owner) instanceof RealmLordEntity lord) {
            Vec3 home = lord.position().add(lord.forward().scale(0.9)).add(0.0, 1.4, 0.0);
            double k = (u - 0.5) * 2.0;
            p = p.add(home.subtract(this.from).scale(k * k));
        }
        return p;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        if (this.tickCount > this.life || this.owner == null || !(level.getEntity(this.owner) instanceof RealmLordEntity lord) || !lord.isAlive()) {
            this.discard();
            return;
        }
        Vec3 p = this.point(this.tickCount);
        this.setDeltaMovement(p.subtract(this.position()));
        this.setPos(p.x, p.y, p.z);
        this.needsSync = true;
        if (this.tickCount % 3 == 0) {
            level.playSound(null, p.x, p.y, p.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.1f, 0.65f);
        }
        int leg = this.tickCount * 2 < this.life ? 1 : 2;
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(p, p).inflate(1.7, 1.1, 1.7), lord::canStrike)) {
            if (this.hit.getOrDefault(victim.getUUID(), 0) >= leg) {
                continue;
            }
            this.hit.put(victim.getUUID(), leg);
            Vec3 v = this.getDeltaMovement().multiply(1.0, 0.0, 1.0);
            lord.strike(level, victim, DAMAGE, v.lengthSqr() < 1.0e-4 ? Vec3.ZERO : v.normalize(), 0.5, 0.18);
            level.playSound(null, p.x, p.y, p.z, SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.HOSTILE, 1.4f, 0.6f);
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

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
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96.0 * 96.0;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {}

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {}
}
