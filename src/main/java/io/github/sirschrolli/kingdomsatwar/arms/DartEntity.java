package io.github.sirschrolli.kingdomsatwar.arms;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.registry.HeroArms;
import java.util.Collection;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ein Blaspfeil im Flug (seit 2.0). Er trifft einmal und ist dann verbraucht; im Holz bleibt er stecken und lässt sich wieder aufheben. Ein Schlafpfeil tut nicht weh:
 * Der Getroffene merkt nicht einmal, wer geschossen hat ({@link Slumber}).
 */
public class DartEntity extends AbstractArrow {
    private static final EntityDataAccessor<Byte> DATA_KIND = SynchedEntityData.defineId(DartEntity.class, EntityDataSerializers.BYTE);
    public static final int POISON_TICKS = 140;

    private boolean spent;

    public DartEntity(EntityType<? extends DartEntity> type, Level level) {
        super(type, level);
    }

    public DartEntity(Level level, LivingEntity owner, ItemStack pickup, @Nullable ItemStack weapon, DartItem.Kind kind) {
        super(HeroArms.DART.get(), owner, level, pickup, weapon);
        this.entityData.set(DATA_KIND, (byte) kind.ordinal());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_KIND, (byte) 0);
    }

    public DartItem.Kind kind() {
        return DartItem.Kind.byId(this.entityData.get(DATA_KIND));
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(switch (this.kind()) {
            case PLAIN -> HeroArms.BLOW_DART.get();
            case POISON -> HeroArms.POISON_DART.get();
            case SLEEP -> HeroArms.SLEEP_DART.get();
        });
    }

    @Override
    protected double getDefaultGravity() {
        return 0.035;
    }

    /** Der Schuss ist lautlos: Kein Wesen (und kein Sculk) hört ihn. */
    @Override
    public void gameEvent(Holder<GameEvent> event, @Nullable Entity source) {
        if (!event.is(GameEvent.PROJECTILE_SHOOT)) {
            super.gameEvent(event, source);
        }
    }

    @Override
    protected @Nullable EntityHitResult findHitEntity(Vec3 from, Vec3 to) {
        return this.spent ? null : super.findHitEntity(from, to);
    }

    @Override
    protected Collection<EntityHitResult> findHitEntities(Vec3 from, Vec3 to) {
        EntityHitResult hit = this.findHitEntity(from, to);
        return hit != null ? List.of(hit) : List.of();
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        Entity target = result.getEntity();
        Entity owner = this.getOwner();
        DartItem.Kind kind = this.kind();
        this.spent = true;
        if (kind == DartItem.Kind.SLEEP && target instanceof LivingEntity sleeper) {
            if (this.level() instanceof ServerLevel level && Slumber.put(level, sleeper, owner instanceof LivingEntity living ? living : null)
                    && owner instanceof ServerPlayer player) {
                Achievements.grant(player, "kingdoms/slumber");
            }
            this.stuck();
            return;
        }
        float strength = (float) Math.min(1.0, this.getDeltaMovement().length() / (BlowgunItem.SPEED * 0.9));
        DamageSource source = this.damageSources().thrown(this, owner == null ? this : owner);
        if (owner instanceof LivingEntity living) {
            living.setLastHurtMob(target);
        }
        if (target.hurtOrSimulate(source, kind.damage * Math.max(0.4f, strength)) && target instanceof LivingEntity victim && this.level() instanceof ServerLevel level) {
            if (kind == DartItem.Kind.POISON) {
                victim.addEffect(new MobEffectInstance(MobEffects.POISON, POISON_TICKS, 1), owner);
                level.sendParticles(ParticleTypes.ITEM_SLIME, victim.getX(), victim.getY(0.6), victim.getZ(), 6, 0.2, 0.2, 0.2, 0.02);
            }
            this.stuck();
        } else {
            this.deflect(ProjectileDeflection.REVERSE, target, this.owner, false, new Vec3(0.02, 0.15, 0.02));
        }
    }

    private void stuck() {
        this.playSound(SoundEvents.ARROW_HIT, 0.5f, 1.9f);
        if (!this.level().isClientSide()) {
            this.discard();
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (this.isInGround()) {
            this.spent = true;
        } else if (this.level().isClientSide() && this.kind() != DartItem.Kind.PLAIN && this.tickCount % 2 == 0) {
            this.level().addParticle(this.kind() == DartItem.Kind.POISON ? ParticleTypes.ITEM_SLIME : ParticleTypes.WITCH, this.getX(), this.getY(), this.getZ(), 0.0, 0.0, 0.0);
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putByte("Kind", this.entityData.get(DATA_KIND));
        output.putBoolean("Spent", this.spent);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(DATA_KIND, input.getByteOr("Kind", (byte) 0));
        this.spent = input.getBooleanOr("Spent", false);
    }
}
