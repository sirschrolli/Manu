package io.github.sirschrolli.kingdomsatwar.entity.boss.iridia;

import io.github.sirschrolli.kingdomsatwar.registry.Iridia;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Ein Dorn der Raupe, lang wie ein Speer: fliegt flach davon, bleibt im Boden stecken und zerfällt. Ein Schild hält ihn auf. */
public class GlassBristleEntity extends Entity {
    private static final double GRAVITY = 0.012;
    private static final int LIFE = 46;
    /** So lange steckt er. */
    private static final int STANDS = 40;
    private static final float DAMAGE = 7.0f;

    private @Nullable IridiaEntity owner;
    private int stuck;

    public GlassBristleEntity(EntityType<? extends GlassBristleEntity> type, Level level) {
        super(type, level);
    }

    static void shoot(ServerLevel level, IridiaEntity owner, Vec3 from, Vec3 speed) {
        GlassBristleEntity bristle = new GlassBristleEntity(Iridia.BRISTLE.get(), level);
        bristle.owner = owner;
        bristle.setPos(from.x, from.y, from.z);
        bristle.setDeltaMovement(speed);
        bristle.aim(speed);
        level.addFreshEntity(bristle);
    }

    private void aim(Vec3 speed) {
        this.setYRot((float) (Mth.atan2(speed.x, speed.z) * Mth.RAD_TO_DEG));
        this.setXRot((float) (Mth.atan2(speed.y, speed.horizontalDistance()) * Mth.RAD_TO_DEG));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected InterpolationHandler createInterpolationHandler() {
        return LinearInterpolationHandler.create(this, 2);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        if (this.stuck > 0) {
            if (++this.stuck > STANDS) {
                this.crumble(level);
            }
            return;
        }
        if (this.tickCount > LIFE) {
            this.crumble(level);
            return;
        }
        Vec3 speed = this.getDeltaMovement();
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().expandTowards(speed).inflate(0.2), e -> e != this.owner && IridiaEntity.fair(e)
                && !(e instanceof GlassFlitterEntity))) {
            Vec3 to = speed.multiply(-1.0, 0.0, -1.0).normalize();
            if (victim.isBlocking() && victim.getViewVector(1.0f).multiply(1.0, 0.0, 1.0).normalize().dot(to) > 0.1) {
                level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.HOSTILE, 1.0f, 1.1f);
            } else {
                victim.hurtServer(level, this.damageSources().mobProjectile(this, this.owner), DAMAGE);
            }
            this.crumble(level);
            return;
        }
        this.move(MoverType.SELF, speed);
        if (this.horizontalCollision || this.verticalCollision) {
            this.stuck = 1;
            this.setDeltaMovement(Vec3.ZERO);
            level.playSound(null, this.getX(), this.getY(), this.getZ(), Iridia.BRISTLE_HIT.get(), SoundSource.HOSTILE, 0.5f, 0.9f + this.random.nextFloat() * 0.3f);
            return;
        }
        this.setDeltaMovement(speed.x, speed.y - GRAVITY, speed.z);
        this.aim(this.getDeltaMovement());
    }

    private void crumble(ServerLevel level) {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.BLACK).defaultBlockState()), this.getX(), this.getY(), this.getZ(), 8, 0.3, 0.1, 0.3, 0.05);
        this.discard();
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
