package io.github.sirschrolli.kingdomsatwar.iridia;

import io.github.sirschrolli.kingdomsatwar.entity.boss.iridia.GlassFlitterEntity;
import io.github.sirschrolli.kingdomsatwar.item.armory.ArmoryCombat;
import io.github.sirschrolli.kingdomsatwar.registry.Iridia;
import io.github.sirschrolli.kingdomsatwar.registry.ModParticles;
import io.github.sirschrolli.kingdomsatwar.rules.WeaponPower;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Ein Falter aus der Schuppenklinge: Er gaukelt zu seinem Gegner, schneidet ihn ein paarmal und fliegt davon; fällt der Gegner vorher, sucht er sich den nächsten. */
public class BladeFlitterEntity extends Entity {
    private static final EntityDataAccessor<Integer> DATA_TINT = SynchedEntityData.defineId(BladeFlitterEntity.class, EntityDataSerializers.INT);
    /** So lange (Ticks) bleibt er höchstens. */
    private static final int LIFE = 130;

    private @Nullable LivingEntity owner;
    private @Nullable LivingEntity target;
    private ItemStack weapon = ItemStack.EMPTY;
    private float damage;
    private int stings;
    private int away;
    private Vec3 speed = Vec3.ZERO;

    public BladeFlitterEntity(EntityType<? extends BladeFlitterEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    /** Hetzt einen Falter auf {@code target}: Er kommt aus {@code from}, fliegt zuerst mit {@code speed}, und jeder seiner {@code stings} Schnitte tut so weh. */
    public static BladeFlitterEntity send(ServerLevel level, LivingEntity owner, ItemStack weapon, @Nullable LivingEntity target, Vec3 from, Vec3 speed, float damage, int stings) {
        BladeFlitterEntity flitter = new BladeFlitterEntity(Iridia.BLADE_FLITTER.get(), level);
        flitter.owner = owner;
        flitter.target = target;
        flitter.weapon = weapon.copy();
        flitter.damage = damage;
        flitter.stings = stings;
        flitter.speed = speed;
        flitter.away = 4;
        flitter.entityData.set(DATA_TINT, level.getRandom().nextInt(GlassFlitterEntity.TINTS));
        flitter.setPos(from.x, from.y, from.z);
        level.addFreshEntity(flitter);
        return flitter;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_TINT, 0);
    }

    public int tint() {
        return Mth.clamp(this.entityData.get(DATA_TINT), 0, GlassFlitterEntity.TINTS - 1);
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
        if (this.owner == null || this.owner.isRemoved() || this.tickCount > LIFE || this.stings <= 0 && this.away <= 0) {
            level.sendParticles(ModParticles.FAE_SPARK.get(), this.getX(), this.getY() + 0.2, this.getZ(), 5, 0.15, 0.15, 0.15, 0.02);
            this.discard();
            return;
        }
        if (this.target == null || !this.target.isAlive() || this.target.level() != level || this.target.distanceToSqr(this) > 32.0 * 32.0) {
            this.target = this.stings > 0 && this.tickCount % 5 == 0 ? this.next(level) : this.target != null && this.target.isAlive() ? this.target : null;
        }
        float own = this.getId() * 1.7f;
        Vec3 sway = new Vec3(Mth.sin(this.tickCount * 0.41f + own), Mth.sin(this.tickCount * 0.57f + own) * 1.3, Mth.cos(this.tickCount * 0.37f + own)).scale(0.11);
        Vec3 want = new Vec3(0.0, 0.05, 0.0);
        if (this.away > 0) {
            this.away--;
            want = this.speed.scale(0.96).add(0.0, 0.02, 0.0);
        } else if (this.target != null) {
            Vec3 to = this.target.position().add(0.0, this.target.getBbHeight() * 0.6, 0.0).subtract(this.position());
            double d = Math.max(0.05, to.length());
            want = to.scale(Math.min(0.62, 0.25 + d * 0.06) / d);
            if (this.target.getBoundingBox().inflate(0.35).contains(this.position())) {
                this.cut(level, this.target);
                want = to.multiply(-1.0, 0.0, -1.0).normalize().scale(0.34).add(0.0, 0.16, 0.0);
                this.speed = want;
                this.away = 11 + this.random.nextInt(8);
            }
        }
        this.speed = this.speed.add(want.add(sway).subtract(this.speed).scale(0.26));
        this.setPos(this.position().add(this.speed));
        if (this.speed.horizontalDistanceSqr() > 1.0e-4) {
            this.setYRot(Mth.rotLerp(0.4f, this.getYRot(), (float) (-Mth.atan2(this.speed.x, this.speed.z) * Mth.RAD_TO_DEG)));
        }
    }

    private void cut(ServerLevel level, LivingEntity victim) {
        this.stings--;
        // der Schnitt kommt zu den Hieben dazu und nimmt ihnen nichts weg: Die kurze Unverwundbarkeit bleibt, wie sie war
        int shielded = victim.getInvulnerableTime();
        victim.setInvulnerableTime(0);
        DamageSource source = ArmoryCombat.source(level, this.owner);
        victim.hurtServer(level, source, WeaponPower.ability(level, this.weapon, victim, source, this.damage));
        victim.setInvulnerableTime(shielded);
        level.playSound(null, this.getX(), this.getY(), this.getZ(), Iridia.FLITTER_CUT.get(), SoundSource.PLAYERS, 0.45f, 1.2f + this.random.nextFloat() * 0.3f);
    }

    /** Auf wen Falter von selbst losgehen: Ungeheuer, wer es auf ihren Herrn abgesehen hat und wen er zuletzt schlug (nicht auf die Kuh daneben). */
    public static boolean foe(LivingEntity owner, LivingEntity e) {
        return ArmoryCombat.isEnemy(owner, e) && (e instanceof net.minecraft.world.entity.monster.Enemy || e instanceof net.minecraft.world.entity.Mob mob && mob.getTarget() == owner || owner.getLastHurtMob() == e);
    }

    private @Nullable LivingEntity next(ServerLevel level) {
        LivingEntity best = null;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(12.0, 6.0, 12.0), e -> foe(this.owner, e))) {
            if (best == null || e.distanceToSqr(this) < best.distanceToSqr(this)) {
                best = e;
            }
        }
        return best;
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
