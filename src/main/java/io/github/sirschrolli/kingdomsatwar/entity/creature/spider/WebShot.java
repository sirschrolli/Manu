package io.github.sirschrolli.kingdomsatwar.entity.creature.spider;

import io.github.sirschrolli.kingdomsatwar.entity.combat.Fight;
import io.github.sirschrolli.kingdomsatwar.registry.SpiderEntities;
import net.minecraft.core.particles.BlockParticleOption;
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
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Was Spinnen werfen (seit 2.0): der Fangball der Schneespinne (kalt; wo er aufschlägt, bleibt ein klebriger Fleck), das Fangnetz der Wespenspinne (es breitet
 * sich im Flug aus) und die Seide der Schwarzen Witwe, die ihr Opfer einspinnt. Ein erhobener Schild fängt alles ab.
 */
public class WebShot extends Entity {
    public enum Kind {
        FROST, NET, COCOON;

        private static final Kind[] ALL = values();
    }

    private static final double GRAVITY = 0.04;
    private static final int LIFE = 60;
    private static final EntityDataAccessor<Integer> DATA_KIND = SynchedEntityData.defineId(WebShot.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_OWNER = SynchedEntityData.defineId(WebShot.class, EntityDataSerializers.INT);

    private @Nullable LivingEntity owner;
    private float damage;
    private int holds = 70;

    public WebShot(EntityType<? extends WebShot> type, Level level) {
        super(type, level);
    }

    public static WebShot create(ServerLevel level, LivingEntity owner, Kind kind, Vec3 from, Vec3 speed, float damage, int holds) {
        WebShot shot = new WebShot(SpiderEntities.WEB_SHOT.get(), level);
        shot.entityData.set(DATA_KIND, kind.ordinal());
        shot.entityData.set(DATA_OWNER, owner.getId());
        shot.owner = owner;
        shot.damage = damage;
        shot.holds = holds;
        shot.setPos(from.x, from.y, from.z);
        shot.setDeltaMovement(speed);
        shot.aim(speed);
        level.addFreshEntity(shot);
        return shot;
    }

    /** Im Bogen auf {@code to} zu. */
    public static WebShot lob(ServerLevel level, LivingEntity owner, Kind kind, Vec3 from, Vec3 to, double speed, float damage, int holds) {
        Vec3 d = to.subtract(from);
        int ticks = Math.clamp((int) Math.round(d.length() / speed), 3, 30);
        return create(level, owner, kind, from, new Vec3(d.x / ticks, d.y / ticks + GRAVITY * (ticks - 1) / 2.0, d.z / ticks), damage, holds);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_KIND, 0);
        builder.define(DATA_OWNER, 0);
    }

    /** Den Flug rechnet nur der Server; die Zuschauer gleiten ihm einen Hauch hinterher. */
    @Override
    protected InterpolationHandler createInterpolationHandler() {
        return LinearInterpolationHandler.create(this, 2);
    }

    public Kind kind() {
        return Kind.ALL[Mth.clamp(this.entityData.get(DATA_KIND), 0, Kind.ALL.length - 1)];
    }

    /** Wer es geworfen hat (auch auf dem Bildschirm). */
    public @Nullable Entity thrower() {
        return this.owner != null ? this.owner : this.level().getEntity(this.entityData.get(DATA_OWNER));
    }

    private void aim(Vec3 speed) {
        this.setYRot((float) (Mth.atan2(speed.x, speed.z) * Mth.RAD_TO_DEG));
        this.setXRot((float) (Mth.atan2(speed.y, speed.horizontalDistance()) * Mth.RAD_TO_DEG));
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            if (this.kind() == Kind.FROST && this.random.nextInt(2) == 0) {
                this.level().addParticle(ParticleTypes.SNOWFLAKE, this.getX(), this.getY() + 0.15, this.getZ(), 0.0, 0.0, 0.0);
            }
            return;
        }
        if (this.tickCount > LIFE) {
            this.discard();
            return;
        }
        Vec3 speed = this.getDeltaMovement();
        double wide = this.kind() == Kind.NET ? 0.55 : 0.25;
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().expandTowards(speed).inflate(wide),
                e -> e != this.owner && e.isAlive() && Fight.valid(e) != null && !(e instanceof Enemy) && !(e instanceof SilkWalker) && (this.owner == null || !this.owner.isAlliedTo(e)))) {
            this.strike(level, victim);
            return;
        }
        this.move(MoverType.SELF, speed);
        if (this.horizontalCollision || this.verticalCollision) {
            this.splat(level);
            return;
        }
        this.setDeltaMovement(speed.x, speed.y - GRAVITY, speed.z);
        this.aim(this.getDeltaMovement());
    }

    private void strike(ServerLevel level, LivingEntity victim) {
        if (victim.isBlocking() && shields(victim, this.position())) {
            level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.HOSTILE, 1.0f, 1.0f);
            this.bits(level, 14);
            this.discard();
            return;
        }
        if (this.damage > 0.0f) {
            victim.hurtServer(level, this.damageSources().mobProjectile(this, this.owner), this.damage);
        }
        switch (this.kind()) {
            case FROST -> {
                Webbing.wrap(victim, Webbed.Kind.FROST, this.holds, this.owner);
                if (victim.canFreeze()) {
                    victim.setTicksFrozen(Math.min(victim.getTicksRequiredToFreeze() + 80, victim.getTicksFrozen() + 130));
                }
                level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 0.6f, 1.6f);
                WebPatch.lay(level, victim.position(), true, 1.1f, 140);
            }
            case NET -> Webbing.wrap(victim, Webbed.Kind.NET, this.holds, this.owner);
            case COCOON -> Webbing.wrap(victim, Webbed.Kind.COCOON, this.holds, this.owner);
        }
        this.bits(level, 20);
        this.discard();
    }

    /** Hält er den Schild in diese Richtung? */
    static boolean shields(LivingEntity victim, Vec3 from) {
        Vec3 to = from.subtract(victim.position()).multiply(1.0, 0.0, 1.0);
        return to.lengthSqr() < 0.01 || victim.getViewVector(1.0f).multiply(1.0, 0.0, 1.0).normalize().dot(to.normalize()) > 0.1;
    }

    /** Daneben: Es klatscht an die Wand oder auf den Boden. */
    private void splat(ServerLevel level) {
        this.bits(level, 14);
        level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.SLIME_SQUISH_SMALL, SoundSource.HOSTILE, 0.8f, 0.8f);
        if (this.verticalCollision && this.getDeltaMovement().y < 0.0) {
            WebPatch.lay(level, this.position(), this.kind() == Kind.FROST, this.kind() == Kind.COCOON ? 0.8f : 1.25f, 140);
        }
        this.discard();
    }

    private void bits(ServerLevel level, int count) {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBWEB.defaultBlockState()), this.getX(), this.getY() + 0.1, this.getZ(), count, 0.25, 0.2, 0.25, 0.08);
        if (this.kind() == Kind.FROST) {
            level.sendParticles(ParticleTypes.SNOWFLAKE, this.getX(), this.getY() + 0.1, this.getZ(), count, 0.3, 0.25, 0.3, 0.05);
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
