package io.github.sirschrolli.kingdomsatwar.entity.creature.creeper;

import io.github.sirschrolli.kingdomsatwar.entity.combat.Fight;
import io.github.sirschrolli.kingdomsatwar.registry.CreeperEntities;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Das Tangseil des Küstenkriechers (seit 2.0): Es schnellt auf sein Opfer zu; trifft es, zieht er es mit zwei kräftigen Rucken zu sich heran. Es reißt, wenn man
 * ihn kräftig trifft, wenn etwas dazwischengerät oder nach gut einer Sekunde.
 */
public class KelpRope extends Entity {
    /** So schnell (Blöcke je Tick) fliegt die Kralle. */
    public static final double SPEED = 1.5;
    public static final int PULLS = 26;
    private static final EntityDataAccessor<Integer> DATA_OWNER = SynchedEntityData.defineId(KelpRope.class, EntityDataSerializers.INT);
    /** Wen sie gepackt hat (0: noch niemanden). */
    private static final EntityDataAccessor<Integer> DATA_HELD = SynchedEntityData.defineId(KelpRope.class, EntityDataSerializers.INT);

    private @Nullable LivingEntity owner;
    private @Nullable LivingEntity held;
    private double range = 12.0;
    private int since;

    public KelpRope(EntityType<? extends KelpRope> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public static KelpRope cast(ServerLevel level, LivingEntity owner, Vec3 from, Vec3 to) {
        KelpRope rope = new KelpRope(CreeperEntities.KELP_ROPE.get(), level);
        rope.owner = owner;
        rope.entityData.set(DATA_OWNER, owner.getId());
        rope.setPos(from.x, from.y, from.z);
        rope.setDeltaMovement(to.subtract(from).normalize().scale(SPEED));
        level.addFreshEntity(rope);
        return rope;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_OWNER, 0);
        builder.define(DATA_HELD, 0);
    }

    /** Wer es geworfen hat (auch auf dem Bildschirm). */
    public @Nullable Entity thrower() {
        return this.owner != null ? this.owner : this.level().getEntity(this.entityData.get(DATA_OWNER));
    }

    public @Nullable Entity caught() {
        int id = this.entityData.get(DATA_HELD);
        return id == 0 ? null : this.level().getEntity(id);
    }

    public boolean holds(LivingEntity victim) {
        return this.held == victim;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            Entity caught = this.caught();
            if (caught == null) {
                this.setPos(this.position().add(this.getDeltaMovement()));
            }
            return;
        }
        if (this.owner == null || !this.owner.isAlive() || this.owner.isRemoved()) {
            this.discard();
            return;
        }
        if (this.held == null) {
            this.fly(level, this.owner);
        } else {
            this.pull(level, this.owner, this.held);
        }
    }

    private void fly(ServerLevel level, LivingEntity owner) {
        Vec3 step = this.getDeltaMovement();
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().expandTowards(step).inflate(0.45),
                e -> e != owner && e.isAlive() && Fight.valid(e) != null && !owner.isAlliedTo(e) && !(e instanceof net.minecraft.world.entity.monster.Enemy))) {
            if (victim.isBlocking()) {
                level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.HOSTILE, 1.0f, 1.1f);
                this.discard();
                return;
            }
            this.held = victim;
            this.entityData.set(DATA_HELD, victim.getId());
            victim.hurtServer(level, this.damageSources().mobProjectile(this, owner), 2.0f);
            victim.stopRiding();
            level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.SLIME_SQUISH, SoundSource.HOSTILE, 1.1f, 0.7f);
            return;
        }
        this.setPos(this.position().add(step));
        if (this.position().distanceTo(owner.position()) > this.range || !level.noCollision(this, this.getBoundingBox())) {
            this.discard();
        }
    }

    private void pull(ServerLevel level, LivingEntity owner, LivingEntity victim) {
        this.since++;
        this.setPos(victim.getX(), victim.getY() + victim.getBbHeight() * 0.55, victim.getZ());
        double far = victim.distanceTo(owner);
        if (this.since > PULLS || !victim.isAlive() || victim.isRemoved() || victim.level() != level || far < 1.9 || far > this.range + 3.0 || !owner.hasLineOfSight(victim)) {
            this.discard();
            return;
        }
        // zwei Rucke, dazwischen lässt es nach
        double tug = this.since % 13 < 6 ? 0.34 : 0.06;
        double hold = 1.0 - 0.8 * victim.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        Vec3 in = owner.position().subtract(victim.position()).multiply(1.0, 0.0, 1.0).normalize().scale(tug * Math.max(0.1, hold));
        victim.push(in.x, victim.onGround() && this.since % 13 == 0 ? 0.24 * Math.max(0.1, hold) : 0.02, in.z);
        victim.needsSync = true;
        if (this.since % 13 == 1) {
            level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.LEAD_TIED, SoundSource.HOSTILE, 1.0f, 0.7f);
        }
        if (this.since % 4 == 0) {
            level.sendParticles(ParticleTypes.SPLASH, victim.getX(), victim.getY() + 0.8, victim.getZ(), 5, 0.25, 0.3, 0.25, 0.05);
        }
    }

    /** Es reißt (jemand hat den Kriecher kräftig getroffen). */
    public void snap() {
        this.discard();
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
