package io.github.sirschrolli.kingdomsatwar.entity.creature.zombie;

import io.github.sirschrolli.kingdomsatwar.entity.combat.Fight;
import io.github.sirschrolli.kingdomsatwar.registry.ZombieEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Eine Pfütze aus Galle (seit 2.0): Ein Zombie hat sie erbrochen. Wer darin steht, kommt kaum voran, und sie ätzt. Nach ein paar Sekunden trocknet
 * sie ein. Den Untoten macht sie nichts aus.
 */
public class BilePuddle extends Entity {
    public static final float RADIUS = 1.7f;
    public static final int LIFE = 150;
    /** So lange (Ticks) breitet sie sich aus, so lange trocknet sie ein. */
    public static final int SPREADS = 9;
    public static final int DRIES = 26;
    private static final float DAMAGE = 1.5f;
    private static final EntityDataAccessor<Integer> DATA_COLOR = SynchedEntityData.defineId(BilePuddle.class, EntityDataSerializers.INT);
    private @Nullable LivingEntity owner;

    public BilePuddle(EntityType<? extends BilePuddle> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public static BilePuddle spill(ServerLevel level, LivingEntity owner, Vec3 at, int color) {
        BilePuddle puddle = new BilePuddle(ZombieEntities.BILE_PUDDLE.get(), level);
        Vec3 ground = floor(level, at);
        puddle.snapTo(ground.x, ground.y, ground.z, level.getRandom().nextFloat() * 360.0f, 0.0f);
        puddle.owner = owner;
        puddle.entityData.set(DATA_COLOR, color);
        level.addFreshEntity(puddle);
        return puddle;
    }

    /** Der Boden unter diesem Ort (höchstens fünf Blöcke tiefer). */
    static Vec3 floor(Level level, Vec3 at) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(at.x, at.y + 0.6, at.z).mutable();
        for (int i = 0; i < 6; i++) {
            BlockPos under = pos.below();
            BlockState below = level.getBlockState(under);
            if (!below.getCollisionShape(level, under).isEmpty()) {
                return new Vec3(at.x, under.getY() + below.getCollisionShape(level, under).max(Direction.Axis.Y), at.z);
            }
            pos.move(Direction.DOWN);
        }
        return at;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_COLOR, Shambler.Kind.REVENANT.bile);
    }

    public int color() {
        return this.entityData.get(DATA_COLOR);
    }

    /** Wie weit sie gerade reicht (Anteil am ganzen Umkreis). */
    public float spread(float partialTicks) {
        float t = this.tickCount + partialTicks;
        float in = Mth.clamp(t / SPREADS, 0.0f, 1.0f);
        return 1.0f - (1.0f - in) * (1.0f - in);
    }

    /** Wie deckend sie noch ist: Am Ende trocknet sie ein. */
    public float strength(float partialTicks) {
        return Mth.clamp((LIFE - this.tickCount - partialTicks) / DRIES, 0.0f, 1.0f);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            if (this.random.nextInt(4) == 0 && this.tickCount < LIFE - DRIES) {
                double a = this.random.nextDouble() * Mth.TWO_PI;
                double r = Math.sqrt(this.random.nextDouble()) * RADIUS * this.spread(0.0f) * 0.9;
                this.level().addParticle(new DustParticleOptions(this.color(), 0.8f), this.getX() + Math.cos(a) * r, this.getY() + 0.06, this.getZ() + Math.sin(a) * r, 0.0, 0.02, 0.0);
            }
            return;
        }
        if (this.tickCount >= LIFE) {
            this.discard();
            return;
        }
        if (this.tickCount % 5 != 0 || this.tickCount > LIFE - DRIES / 2) {
            return;
        }
        double reach = RADIUS * this.spread(0.0f);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(this.position(), this.position()).inflate(RADIUS + 0.4, 0.6, RADIUS + 0.4),
                e -> e.isAlive() && !(e instanceof Enemy) && Fight.valid(e) != null)) {
            double dx = victim.getX() - this.getX();
            double dz = victim.getZ() - this.getZ();
            if (dx * dx + dz * dz > (reach + 0.2) * (reach + 0.2)) {
                continue;
            }
            victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 2, false, true), this.owner);
            if (this.tickCount % 20 == 0) {
                Entity source = this.owner != null && this.owner.isAlive() ? this.owner : null;
                victim.hurtServer(level, source == null ? this.damageSources().magic() : this.damageSources().indirectMagic(this, source), DAMAGE);
            }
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
