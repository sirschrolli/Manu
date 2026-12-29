package io.github.sirschrolli.kingdomsatwar.entity.realm.troop;

import io.github.sirschrolli.kingdomsatwar.registry.TroopEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Ein brennender Feuertopf (seit 2.0): Er fliegt im Bogen, zerspringt, wo er aufschlägt, und hinterlässt eine Lache aus Feuer
 * ({@link FirePoolEntity}). Blöcke setzt er nie in Brand; die eigenen Leute des Werfers trifft er nicht.
 */
public class FirePotEntity extends Projectile {
    private static final double GRAVITY = 0.05;
    private float damage = 5.0f;

    public FirePotEntity(EntityType<? extends FirePotEntity> type, Level level) {
        super(type, level);
    }

    public static FirePotEntity toss(ServerLevel level, LivingEntity owner, Vec3 from, Vec3 velocity, float damage) {
        FirePotEntity pot = new FirePotEntity(TroopEntities.FIRE_POT.get(), level);
        pot.setOwner(owner);
        pot.damage = damage;
        pot.setPos(from.x, from.y, from.z);
        pot.setDeltaMovement(velocity);
        level.addFreshEntity(pot);
        return pot;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel level) {
            HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
            if (hit.getType() != HitResult.Type.MISS) {
                Vec3 at = hit.getLocation();
                this.setPos(at.x, at.y, at.z);
                this.burst(level, at);
                return;
            }
            if (this.tickCount > 160 || this.isInWater()) {
                level.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY(), this.getZ(), 8, 0.2, 0.2, 0.2, 0.02);
                this.discard();
                return;
            }
        } else {
            this.level().addParticle(ParticleTypes.FLAME, this.getX(), this.getY() + 0.25, this.getZ(), 0.0, 0.01, 0.0);
            this.level().addParticle(ParticleTypes.SMOKE, this.getX(), this.getY() + 0.3, this.getZ(), 0.0, 0.02, 0.0);
        }
        Vec3 v = this.getDeltaMovement();
        this.setPos(this.getX() + v.x, this.getY() + v.y, this.getZ() + v.z);
        this.setDeltaMovement(v.x * 0.99, v.y * 0.99 - GRAVITY, v.z * 0.99);
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && entity instanceof LivingEntity living && FirePoolEntity.harms(this.getOwner(), living);
    }

    private void burst(ServerLevel level, Vec3 at) {
        level.playSound(null, at.x, at.y, at.z, SoundEvents.DECORATED_POT_SHATTER, SoundSource.HOSTILE, 1.2f, 0.9f);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRECHARGE_USE, SoundSource.HOSTILE, 1.0f, 0.8f);
        level.sendParticles(ParticleTypes.FLAME, at.x, at.y + 0.2, at.z, 40, 0.7, 0.3, 0.7, 0.08);
        level.sendParticles(ParticleTypes.LAVA, at.x, at.y + 0.2, at.z, 8, 0.4, 0.1, 0.4, 0.0);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(2.0, 1.4, 2.0), e -> FirePoolEntity.harms(this.getOwner(), e))) {
            if (victim.hurtServer(level, this.damageSources().thrown(this, this.getOwner()), this.damage)) {
                victim.igniteForTicks(60);
            }
        }
        FirePoolEntity.spill(level, this.getOwner() instanceof LivingEntity owner ? owner : null, at, 1.9f, 90, this.damage * 0.35f);
        this.discard();
    }

    @Override
    public boolean hurtServer(ServerLevel level, net.minecraft.world.damagesource.DamageSource source, float amount) {
        return false;
    }
}
