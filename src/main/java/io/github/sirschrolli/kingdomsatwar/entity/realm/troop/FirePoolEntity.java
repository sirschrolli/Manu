package io.github.sirschrolli.kingdomsatwar.entity.realm.troop;

import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.registry.TroopEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Eine Lache aus brennendem Öl (seit 2.0): Sie brennt ein paar Sekunden, und wer darin steht, brennt mit. Sie ist kein Block, zündet nichts
 * an und verschwindet wieder. Die Flammen zeichnet jeder Zuschauer selbst.
 */
public class FirePoolEntity extends Entity {
    private static final EntityDataAccessor<Float> DATA_RADIUS = SynchedEntityData.defineId(FirePoolEntity.class, EntityDataSerializers.FLOAT);
    private int life = 80;
    private float damage = 2.0f;
    private @Nullable LivingEntity owner;

    public FirePoolEntity(EntityType<? extends FirePoolEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public static void spill(ServerLevel level, @Nullable LivingEntity owner, Vec3 at, float radius, int life, float damage) {
        FirePoolEntity pool = new FirePoolEntity(TroopEntities.FIRE_POOL.get(), level);
        Vec3 ground = floor(level, at);
        pool.setPos(ground.x, ground.y, ground.z);
        pool.owner = owner;
        pool.life = life;
        pool.damage = damage;
        pool.entityData.set(DATA_RADIUS, radius);
        level.addFreshEntity(pool);
    }

    private static Vec3 floor(Level level, Vec3 at) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(at.x, at.y + 0.6, at.z).mutable();
        for (int i = 0; i < 6; i++) {
            BlockState below = level.getBlockState(pos.below());
            if (!below.getCollisionShape(level, pos.below()).isEmpty()) {
                return new Vec3(at.x, pos.getY() - 1 + below.getCollisionShape(level, pos.below()).max(Direction.Axis.Y), at.z);
            }
            pos.move(Direction.DOWN);
        }
        return at;
    }

    /** Trifft das Feuer dieses Werfers das Wesen? Die eigenen Leute nicht, Spieler im Kreativmodus auch nicht. */
    static boolean harms(@Nullable Entity owner, LivingEntity victim) {
        if (victim == owner || !victim.isAlive() || victim instanceof Player player && (player.isCreative() || player.isSpectator())) {
            return false;
        }
        if (owner instanceof RealmWarriorEntity warrior && warrior.fighter() != null) {
            return warrior.fighter().canStrike(victim);
        }
        return true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_RADIUS, 1.8f);
    }

    @Override
    public void tick() {
        super.tick();
        float radius = this.entityData.get(DATA_RADIUS);
        if (!(this.level() instanceof ServerLevel level)) {
            for (int i = 0; i < 5; i++) {
                double a = this.random.nextDouble() * Mth.TWO_PI;
                double r = Math.sqrt(this.random.nextDouble()) * radius;
                this.level().addParticle(this.random.nextInt(7) == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.FLAME, this.getX() + Math.cos(a) * r, this.getY() + 0.08,
                        this.getZ() + Math.sin(a) * r, 0.0, 0.025 + this.random.nextDouble() * 0.03, 0.0);
            }
            return;
        }
        if (this.tickCount % 22 == 1) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.FIRE_AMBIENT, SoundSource.HOSTILE, 1.0f, 0.9f + this.random.nextFloat() * 0.2f);
        }
        if (this.tickCount % 10 == 5) {
            Entity source = this.owner != null && this.owner.isAlive() ? this.owner : null;
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(this.position(), this.position()).inflate(radius + 0.4, 1.0, radius + 0.4), e -> harms(source, e))) {
                double dx = victim.getX() - this.getX();
                double dz = victim.getZ() - this.getZ();
                if (dx * dx + dz * dz < radius * radius && victim.hurtServer(level, source == null ? this.damageSources().onFire() : this.damageSources().indirectMagic(this, source), this.damage)) {
                    victim.igniteForTicks(40);
                }
            }
        }
        if (this.tickCount >= this.life || this.isInWater()) {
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
