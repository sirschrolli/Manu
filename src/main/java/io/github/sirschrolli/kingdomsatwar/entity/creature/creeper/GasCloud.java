package io.github.sirschrolli.kingdomsatwar.entity.creature.creeper;

import io.github.sirschrolli.kingdomsatwar.entity.combat.Fight;
import io.github.sirschrolli.kingdomsatwar.registry.CreeperEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Eine Wolke Faulgas (seit 2.0): Der Sumpfkriecher bläst sie aus, sie treibt auf sein Ziel zu, brennt in der Lunge – und entzündet sich nach anderthalb
 * Sekunden. Wer sie kommen sieht, geht einfach hinaus.
 */
public class GasCloud extends Entity {
    /** So lange (Ticks) treibt sie, bis sie zündet; so lange leuchtet sie dann noch. */
    public static final int DRIFTS = 34;
    public static final int FLASHES = 8;
    public static final double REACH = 2.7;
    private @Nullable LivingEntity owner;
    private float damage;

    public GasCloud(EntityType<? extends GasCloud> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public static GasCloud breathe(ServerLevel level, LivingEntity owner, Vec3 at, Vec3 drift, float damage) {
        GasCloud cloud = new GasCloud(CreeperEntities.GAS_CLOUD.get(), level);
        cloud.snapTo(at.x, at.y, at.z, level.getRandom().nextFloat() * 360.0f, 0.0f);
        cloud.setDeltaMovement(drift);
        cloud.owner = owner;
        cloud.damage = damage;
        level.addFreshEntity(cloud);
        return cloud;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    public void tick() {
        super.tick();
        Vec3 drift = this.getDeltaMovement();
        if (this.tickCount < DRIFTS) {
            this.setPos(this.position().add(drift));
            this.setDeltaMovement(drift.scale(0.93));
        }
        if (!(this.level() instanceof ServerLevel level)) {
            CreeperEffects.smell(this);
            return;
        }
        if (this.tickCount < DRIFTS) {
            if (this.tickCount % 10 == 5) {
                for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(this.position(), this.position()).inflate(1.7),
                        e -> e.isAlive() && !(e instanceof Enemy) && Fight.valid(e) != null)) {
                    victim.addEffect(new MobEffectInstance(MobEffects.POISON, 40, 0, false, true), this.owner);
                }
            }
            if (this.tickCount > DRIFTS - 10 && this.tickCount % 3 == 0) {
                level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.FLINTANDSTEEL_USE, SoundSource.HOSTILE, 0.6f, 1.6f);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY(), this.getZ(), 6, 0.6, 0.4, 0.6, 0.05);
            }
        } else if (this.tickCount == DRIFTS) {
            Vec3 at = this.position();
            Detonation.of(level, this, at, REACH, this.damage).owner(this.owner).knock(0.55).go();
            level.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 70, 0.9, 0.6, 0.9, 0.09);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.4, at.z, 16, 0.8, 0.5, 0.8, 0.03);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(REACH - 0.5), e -> e.isAlive() && !(e instanceof Enemy) && Fight.valid(e) != null)) {
                victim.igniteForSeconds(3.0f);
            }
        } else if (this.tickCount >= DRIFTS + FLASHES) {
            this.discard();
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {}

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {}
}
