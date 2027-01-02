package io.github.sirschrolli.kingdomsatwar.entity.boss.iridia;

import io.github.sirschrolli.kingdomsatwar.registry.Iridia;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Ein Falter mit gläsernen Flügeln aus Iridias Gefolge: gaukelt heran, schneidet im Vorbeiflug, dreht ab und kommt wieder. Ein Hieb genügt, und er zerspringt. */
public class GlassFlitterEntity extends Monster {
    /** So lange lebt er. */
    private static final int LIFE = 560;
    public static final int TINTS = 5;
    private static final int[] SHARDS = {0xFF5A9A, 0x4AA8FF, 0x3AE0C0, 0xFFC94A, 0xB06AFF};
    private static final EntityDataAccessor<Integer> DATA_TINT = SynchedEntityData.defineId(GlassFlitterEntity.class, EntityDataSerializers.INT);

    private int away;
    private int age;
    private Vec3 speed = Vec3.ZERO;

    public GlassFlitterEntity(EntityType<? extends GlassFlitterEntity> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
        this.noPhysics = true;
        this.xpReward = 1;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 4.0).add(Attributes.ATTACK_DAMAGE, 3.0).add(Attributes.FOLLOW_RANGE, 64.0);
    }

    /** Ein Falter löst sich bei {@code at}. */
    public static @Nullable GlassFlitterEntity release(ServerLevel level, IridiaEntity queen, Vec3 at) {
        GlassFlitterEntity flitter = Iridia.FLITTER.get().create(level, EntitySpawnReason.MOB_SUMMONED);
        if (flitter == null) {
            return null;
        }
        flitter.snapTo(at.x, at.y, at.z, queen.getRandom().nextFloat() * 360.0f, 0.0f);
        flitter.entityData.set(DATA_TINT, queen.getRandom().nextInt(TINTS));
        flitter.setTarget(queen.getTarget());
        level.addFreshEntity(flitter);
        return flitter;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_TINT, 0);
    }

    public int tint() {
        return Mth.clamp(this.entityData.get(DATA_TINT), 0, TINTS - 1);
    }

    @Override
    public void travel(Vec3 input) {
        this.move(MoverType.SELF, this.getDeltaMovement());
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (++this.age > LIFE) {
            this.scatter(level);
            return;
        }
        LivingEntity prey = this.getTarget();
        if (prey == null || !IridiaEntity.fair(prey)) {
            ServerPlayer best = null;
            for (ServerPlayer player : level.players()) {
                if (IridiaEntity.fair(player) && player.distanceToSqr(this) < 4096.0 && (best == null || player.distanceToSqr(this) < best.distanceToSqr(this))) {
                    best = player;
                }
            }
            this.setTarget(prey = best);
        }
        // gaukeln: jeder auf seine Weise
        float own = this.getId() * 1.7f;
        Vec3 sway = new Vec3(Mth.sin(this.age * 0.31f + own), Mth.sin(this.age * 0.47f + own * 2.0f) * 1.2, Mth.cos(this.age * 0.27f + own)).scale(0.10);
        Vec3 want = Vec3.ZERO;
        if (prey != null) {
            Vec3 to = prey.position().add(0.0, prey.getBbHeight() * 0.65, 0.0).subtract(this.position());
            if (this.away > 0) {
                this.away--;
                want = to.multiply(-1.0, 0.0, -1.0).normalize().scale(0.26).add(0.0, 0.10, 0.0);
            } else {
                double d = to.length();
                want = to.scale(1.0 / Math.max(0.1, d)).scale(d < 5.0 ? 0.42 : 0.30);
                if (d < 1.0) {
                    if (prey.hurtServer(level, this.damageSources().mobAttack(this), 3.0f)) {
                        level.playSound(null, this.getX(), this.getY(), this.getZ(), Iridia.FLITTER_CUT.get(), SoundSource.HOSTILE, 0.8f, 0.9f + this.random.nextFloat() * 0.3f);
                    }
                    this.away = 26 + this.random.nextInt(16);
                }
            }
        }
        this.speed = this.speed.add(want.add(sway).subtract(this.speed).scale(0.2));
        this.setDeltaMovement(this.speed);
        if (this.speed.horizontalDistanceSqr() > 1.0e-4) {
            float yaw = (float) (-Mth.atan2(this.speed.x, this.speed.z) * Mth.RAD_TO_DEG);
            this.setYRot(Mth.rotLerp(0.3f, this.getYRot(), yaw));
            this.yBodyRot = this.getYRot();
            this.yHeadRot = this.getYRot();
        }
    }

    /** Er zerspringt in Splitter. */
    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (this.level() instanceof ServerLevel level) {
            this.shards(level, 14);
            level.playSound(null, this.getX(), this.getY(), this.getZ(), Iridia.FLITTER_BREAK.get(), SoundSource.HOSTILE, 1.0f, 0.9f + this.random.nextFloat() * 0.3f);
            this.discard();
        }
    }

    private void shards(ServerLevel level, int count) {
        level.sendParticles(ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, 0xFF000000 | SHARDS[this.tint()]), this.getX(), this.getY() + 0.3, this.getZ(), count, 0.25, 0.25, 0.25, 0.1);
    }

    /** Er fliegt davon (der Kampf ist vorbei). */
    public void scatter(ServerLevel level) {
        this.shards(level, 5);
        this.discard();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {
    }

    @Override
    protected void pushEntities() {
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return true;
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void checkFallDamage(double ya, boolean onGround, BlockState onState, BlockPos pos) {
    }

    @Override
    protected boolean shouldDropLoot(ServerLevel level) {
        return false;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return null;
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return null;
    }

    /** Spieler können ihn auch im Vorbeiflug treffen (er ist klein). */
    @Override
    public float getPickRadius() {
        return 0.35f;
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return target instanceof Player && super.canAttack(target);
    }
}
