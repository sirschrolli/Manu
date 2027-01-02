package io.github.sirschrolli.kingdomsatwar.entity.creature.zombie;

import io.github.sirschrolli.kingdomsatwar.entity.combat.Fight;
import io.github.sirschrolli.kingdomsatwar.registry.ZombieEntities;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ein abgefallenes Glied eines Zombies (seit 2.0): Arm, Bein oder Kopf, in den Farben seines Besitzers. Es fliegt, prallt einmal auf, bleibt eine Weile
 * liegen und zerfällt. Den Arm, den sich ein Zombie selbst ausreißt, wirft er – dann trifft er auch.
 */
public class SeveredLimb extends Entity {
    /** Die Reihenfolge geht übers Netz – nur hinten anhängen. */
    public enum Part {
        RIGHT_ARM, LEFT_ARM, RIGHT_LEG, LEFT_LEG, HEAD;

        public static Part byId(int id) {
            Part[] all = values();
            return id >= 0 && id < all.length ? all[id] : LEFT_ARM;
        }
    }

    /** So lange (Ticks) liegt es da, die letzten davon versinkt es. */
    public static final int LIFE = 170;
    public static final int SINKS = 24;
    private static final double GRAVITY = 0.05;
    /** Art, Teil und Gestalt in einer Zahl: vier Bits, vier Bits, der Rest. */
    private static final EntityDataAccessor<Integer> DATA_SOURCE = SynchedEntityData.defineId(SeveredLimb.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_SCALE = SynchedEntityData.defineId(SeveredLimb.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_LIES = SynchedEntityData.defineId(SeveredLimb.class, EntityDataSerializers.BOOLEAN);

    private @Nullable LivingEntity thrower;
    private float damage;
    private int bounces;
    /** Drehung im Flug (Grad), nur fürs Bild. */
    private float spin;
    private float spinO;

    public SeveredLimb(EntityType<? extends SeveredLimb> type, Level level) {
        super(type, level);
    }

    private static @Nullable SeveredLimb create(ServerLevel level, LivingEntity owner, Part part, Vec3 at, Vec3 speed) {
        if (!(owner instanceof Shambler shambler)) {
            return null;
        }
        SeveredLimb limb = new SeveredLimb(ZombieEntities.SEVERED_LIMB.get(), level);
        Shambler.LimbLook look = shambler.limbs();
        limb.entityData.set(DATA_SOURCE, look.kind().ordinal() | part.ordinal() << 4 | look.look() << 8);
        limb.entityData.set(DATA_SCALE, owner.getScale());
        limb.snapTo(at.x, at.y, at.z, owner.yBodyRot, 0.0f);
        limb.setDeltaMovement(speed);
        return limb;
    }

    /** Es fällt ihm ab und fliegt in Richtung {@code away} davon. */
    public static void drop(ServerLevel level, LivingEntity owner, Part part, Vec3 away) {
        float yaw = owner.yBodyRot;
        Vec3 left = Vec3.directionFromRotation(0.0f, yaw - 90.0f);
        double side = switch (part) {
            case RIGHT_ARM -> -0.38;
            case LEFT_ARM -> 0.38;
            case RIGHT_LEG -> -0.14;
            case LEFT_LEG -> 0.14;
            case HEAD -> 0.0;
        };
        double height = switch (part) {
            case RIGHT_ARM, LEFT_ARM -> 1.1;
            case RIGHT_LEG, LEFT_LEG -> 0.35;
            case HEAD -> 1.6;
        };
        double scale = owner.getScale();
        Vec3 at = owner.position().add(left.scale(side * scale)).add(0.0, height * scale, 0.0);
        double push = 0.12 + level.getRandom().nextDouble() * 0.08;
        Vec3 speed = away.scale(push).add(left.scale(Math.signum(side) * (0.06 + level.getRandom().nextDouble() * 0.05)))
                .add(0.0, part == Part.HEAD ? 0.32 : height < 1.0 ? 0.14 : 0.24, 0.0);
        SeveredLimb limb = create(level, owner, part, at, speed);
        if (limb != null) {
            level.addFreshEntity(limb);
        }
    }

    /** Er wirft seinen eigenen Arm: im Bogen auf {@code to} zu. */
    public static @Nullable SeveredLimb hurl(ServerLevel level, LivingEntity owner, Vec3 from, Vec3 to, float damage) {
        double flat = to.subtract(from).horizontalDistance();
        int ticks = Math.clamp((int) Math.round(flat / 0.95), 6, 22);
        Vec3 d = to.subtract(from);
        // (jeder Tick: erst die Bewegung, dann die Schwerkraft)
        Vec3 speed = new Vec3(d.x / ticks, d.y / ticks + GRAVITY * (ticks - 1) / 2.0, d.z / ticks);
        SeveredLimb limb = create(level, owner, Part.LEFT_ARM, from, speed);
        if (limb != null) {
            limb.thrower = owner;
            limb.damage = damage;
            level.addFreshEntity(limb);
        }
        return limb;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_SOURCE, 0);
        builder.define(DATA_SCALE, 1.0f);
        builder.define(DATA_LIES, false);
    }

    /** Den Flug rechnet nur der Server; die Zuschauer gleiten ihm einen Hauch hinterher. */
    @Override
    protected InterpolationHandler createInterpolationHandler() {
        return LinearInterpolationHandler.create(this, 2);
    }

    public Shambler.LimbLook look() {
        int source = this.entityData.get(DATA_SOURCE);
        return new Shambler.LimbLook(Shambler.Kind.byId(source & 15), source >>> 8);
    }

    public Part part() {
        return Part.byId(this.entityData.get(DATA_SOURCE) >>> 4 & 15);
    }

    public float limbScale() {
        return this.entityData.get(DATA_SCALE);
    }

    /** Liegt es schon? */
    public boolean lies() {
        return this.entityData.get(DATA_LIES);
    }

    public float spin(float partialTicks) {
        return this.spinO + (this.spin - this.spinO) * partialTicks;
    }

    @Override
    public void tick() {
        super.tick();
        this.spinO = this.spin;
        if (!(this.level() instanceof ServerLevel level)) {
            if (!this.lies()) {
                this.spin += 9.0f + (float) this.position().distanceTo(new Vec3(this.xo, this.yo, this.zo)) * 34.0f;
            }
            return;
        }
        if (!this.lies()) {
            this.fly(level);
        } else if (!this.level().noCollision(this, this.getBoundingBox().move(0.0, -0.06, 0.0))) {
            this.setDeltaMovement(Vec3.ZERO);
        } else {
            this.entityData.set(DATA_LIES, false);                                // der Boden unter ihm ist fort
        }
        if (this.tickCount >= LIFE) {
            this.discard();
        }
    }

    private void fly(ServerLevel level) {
        if (this.damage > 0.0f) {
            this.strike(level, this.getDeltaMovement());
        }
        Vec3 speed = this.getDeltaMovement();
        this.move(MoverType.SELF, speed);
        boolean wet = this.isInWater();
        if (this.onGround()) {
            this.damage = 0.0f;
            if (this.bounces++ == 0 && speed.y < -0.16) {
                this.setDeltaMovement(speed.x * 0.45, -speed.y * 0.32, speed.z * 0.45);
                level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.SLIME_SQUISH_SMALL, SoundSource.HOSTILE, 0.6f, 0.6f);
            } else {
                this.setDeltaMovement(Vec3.ZERO);
                this.entityData.set(DATA_LIES, true);
            }
            return;
        }
        if (this.horizontalCollision) {
            this.damage = 0.0f;
            speed = new Vec3(speed.x * -0.2, speed.y, speed.z * -0.2);
        }
        this.setDeltaMovement(speed.x * (wet ? 0.8 : 1.0), (speed.y - (wet ? 0.01 : GRAVITY)) * (wet ? 0.8 : 1.0), speed.z * (wet ? 0.8 : 1.0));
    }

    private void strike(ServerLevel level, Vec3 speed) {
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().expandTowards(speed).inflate(0.28),
                e -> e != this.thrower && e.isAlive() && Fight.valid(e) != null && !(e instanceof Enemy) && (this.thrower == null || !this.thrower.isAlliedTo(e)))) {
            victim.hurtServer(level, this.damageSources().mobProjectile(this, this.thrower), this.damage);
            this.damage = 0.0f;
            this.setDeltaMovement(speed.x * -0.18, 0.18, speed.z * -0.18);
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, Items.ROTTEN_FLESH), this.getX(), this.getY(), this.getZ(), 10, 0.15, 0.15, 0.15, 0.08);
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.HOSTILE, 1.0f, 0.7f);
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.SLIME_SQUISH, SoundSource.HOSTILE, 0.8f, 0.7f);
            return;
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {}

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {}
}
