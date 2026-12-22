package io.github.sirschrolli.kingdomsatwar.knight;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.registry.Knights;
import java.util.Collection;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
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
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Eine geworfene Wurfwaffe (seit 2.5.0): fliegt (Messer und Beil überschlagen sich dabei, die Bola wirbelt flach), trifft einmal und
 * fällt dann zu Boden, oder sie bleibt in einem Block stecken – dort kann man sie wieder aufheben. Beim Treffer zerbricht sie
 * manchmal. Die Bola wickelt sich um die Beine: Wer getroffen ist, kommt ein paar Sekunden kaum vom Fleck (Reittiere auch); dann
 * fällt sie ab (oder reißt). An Wänden bleibt sie nicht hängen, sie prallt ab.
 */
public class ThrownWeaponEntity extends AbstractArrow {
    private static final EntityDataAccessor<Byte> DATA_KIND = SynchedEntityData.defineId(ThrownWeaponEntity.class, EntityDataSerializers.BYTE);
    /** Um wen sich die Bola gewickelt hat (Nummer des Wesens, sonst -1). */
    private static final EntityDataAccessor<Integer> DATA_WRAPPED = SynchedEntityData.defineId(ThrownWeaponEntity.class, EntityDataSerializers.INT);
    /** Der Frostspeer (sonst sähe ihn der Client als hölzernen Wurfspeer fliegen: er kennt nur die Art, nicht den Gegenstand). */
    private static final EntityDataAccessor<Boolean> DATA_FROST = SynchedEntityData.defineId(ThrownWeaponEntity.class, EntityDataSerializers.BOOLEAN);
    /** So lange hält die Bola fest (Ticks). */
    public static final int BOLA_TICKS = 80;
    /** Aus so großer Entfernung (Blöcke) ist ein Treffer mit dem Wurfmesser „ins Schwarze“. */
    public static final double BULLSEYE = 20.0;

    private float power = 1.0f;
    private boolean dealtDamage;
    private @Nullable Vec3 thrownFrom;
    private int wrapTicks;

    public ThrownWeaponEntity(EntityType<? extends ThrownWeaponEntity> type, Level level) {
        super(type, level);
    }

    public ThrownWeaponEntity(Level level, LivingEntity owner, ItemStack stack, ThrowingWeaponItem.Kind kind, float power) {
        super(Knights.THROWN_WEAPON.get(), owner, level, stack, null);
        this.entityData.set(DATA_KIND, (byte) kind.ordinal());
        this.entityData.set(DATA_FROST, this.weapon().getItem() instanceof io.github.sirschrolli.kingdomsatwar.dungeon.spoils.FrostSpearItem);
        this.power = power;
        this.thrownFrom = owner.position();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_KIND, (byte) 0);
        builder.define(DATA_WRAPPED, -1);
        builder.define(DATA_FROST, false);
    }

    /** Steckt sie (in einem Block)? */
    public boolean stuck() {
        return this.isInGround();
    }

    /** Um wen sich die Bola gerade gewickelt hat (oder null). */
    public @Nullable LivingEntity wrapped() {
        int id = this.entityData.get(DATA_WRAPPED);
        return id >= 0 && this.level().getEntity(id) instanceof LivingEntity victim ? victim : null;
    }

    /** Die Bola um die Beine von {@code victim} wickeln: Sie hängt dort, bis sie abfällt. */
    void wrap(LivingEntity victim) {
        this.entityData.set(DATA_WRAPPED, victim.getId());
        this.wrapTicks = 0;
        this.setDeltaMovement(Vec3.ZERO);
        this.followLegs(victim);
    }

    /** Wo die Bola hängt: an den Beinen, etwa auf Kniehöhe. */
    public static Vec3 legs(LivingEntity victim, float partialTicks) {
        return victim.getPosition(partialTicks).add(0.0, Math.min(0.45, victim.getBbHeight() * 0.25), 0.0);
    }

    private void followLegs(LivingEntity victim) {
        Vec3 at = legs(victim, 1.0f);
        this.setPos(at.x, at.y, at.z);
    }

    public ThrowingWeaponItem.Kind kind() {
        return ThrowingWeaponItem.Kind.byId(this.entityData.get(DATA_KIND));
    }

    /** Die Waffe, wie sie gezeichnet wird (und wieder aufgehoben). */
    public ItemStack weapon() {
        ItemStack stack = this.getPickupItemStackOrigin();
        return stack.isEmpty() ? this.getDefaultPickupItem() : stack;
    }

    /** Ist es der Frostspeer aus den Dungeons? (Auch der Client weiß es und zeichnet ihn im Flug – nicht den hölzernen Wurfspeer.) */
    public boolean frost() {
        return this.entityData.get(DATA_FROST);
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(Knights.weapon(this.kind()).get());
    }

    @Override
    protected double getDefaultGravity() {
        return this.kind().gravity;
    }

    @Override
    public void tick() {
        if (this.entityData.get(DATA_WRAPPED) >= 0) {
            // um die Beine gewickelt: Sie geht mit, wohin der Gefesselte (kaum) kommt – bis sie abfällt
            LivingEntity victim = this.wrapped();
            boolean holds = victim != null && victim.isAlive() && (this.level().isClientSide() || ++this.wrapTicks < BOLA_TICKS);
            if (holds) {
                this.followLegs(victim);
                this.setDeltaMovement(Vec3.ZERO);
                return;
            }
            if (this.level() instanceof ServerLevel level) {
                this.unwrap(level);
                if (this.isRemoved()) {
                    return;
                }
            }
        }
        if (this.isInGround()) {
            this.dealtDamage = true;
        }
        super.tick();
    }

    /** Die Bola fällt ab – oder reißt dabei. */
    private void unwrap(ServerLevel level) {
        this.entityData.set(DATA_WRAPPED, -1);
        if (this.pickup != Pickup.CREATIVE_ONLY && this.random.nextFloat() < this.kind().breakChance) {
            this.shatter(level);
            return;
        }
        this.setDeltaMovement((this.random.nextDouble() - 0.5) * 0.1, 0.08, (this.random.nextDouble() - 0.5) * 0.1);
        this.needsSync = true;
    }

    /** Zerbricht: ein paar Splitter, ein Knacken, fort. */
    private void shatter(ServerLevel level) {
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, this.weapon().getItem()), this.getX(), this.getY(), this.getZ(), 8,
                0.1, 0.1, 0.1, 0.08);
        this.playSound(SoundEvents.ITEM_BREAK.value(), 0.8f, 1.1f);
        this.discard();
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        if (this.kind() == ThrowingWeaponItem.Kind.BOLA && result.getDirection() != Direction.UP) {
            // die Bola bleibt nicht an einer Wand (oder unter der Decke) hängen: Sie prallt ab und fällt
            Vec3 motion = this.getDeltaMovement();
            Vec3 normal = result.getDirection().getUnitVec3();
            Vec3 bounce = motion.subtract(normal.scale(2.0 * motion.dot(normal))).scale(0.25);
            Vec3 at = result.getLocation().add(normal.scale(0.06));
            this.setPos(at.x, at.y, at.z);
            this.setDeltaMovement(bounce);
            this.playSound(this.getDefaultHitGroundSoundEvent(), 0.6f, 1.2f);
            return;
        }
        super.onHitBlock(result);
    }

    @Override
    protected @Nullable EntityHitResult findHitEntity(Vec3 from, Vec3 to) {
        return this.dealtDamage ? null : super.findHitEntity(from, to);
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
        ThrowingWeaponItem.Kind kind = this.kind();
        DamageSource source = this.damageSources().thrown(this, owner == null ? this : owner);
        float damage = kind.damage * (kind.charged() ? this.power : 1.0f);
        this.dealtDamage = true;
        if (owner instanceof LivingEntity living) {
            living.setLastHurtMob(target);
        }
        boolean hurt = target.hurtOrSimulate(source, damage);
        if (hurt && target instanceof LivingEntity victim && this.level() instanceof ServerLevel) {
            this.doKnockback(victim, source);
            if (kind == ThrowingWeaponItem.Kind.AXE) {
                Vec3 push = this.getDeltaMovement().multiply(1.0, 0.0, 1.0).normalize().scale(0.45);
                victim.push(push.x, 0.12, push.z);
            }
            this.doPostHurtEffects(victim);
            // der Frostspeer aus den Dungeons (seit 3.2.5): verlangsamt, jeder dritte Treffer friert ein
            if (this.frost() && this.level() instanceof ServerLevel level) {
                io.github.sirschrolli.kingdomsatwar.dungeon.spoils.FrostSpearItem.chill(level, victim);
            }
            if (owner instanceof ServerPlayer player) {
                Achievements.grant(player, "kingdoms/thrown");
                if (kind == ThrowingWeaponItem.Kind.KNIFE && this.thrownFrom != null && this.thrownFrom.distanceTo(target.position()) >= BULLSEYE) {
                    Achievements.grant(player, "kingdoms/bullseye");
                }
            }
            if (kind == ThrowingWeaponItem.Kind.BOLA) {
                // die Bola wickelt sich um die Beine und bleibt dort hängen (reißen kann sie erst, wenn sie abfällt)
                entangle(victim);
                this.playSound(this.hitSound(), 1.0f, 1.1f);
                this.wrap(victim);
                return;
            }
        }
        if (target.projectileReceivesSideEffectsOnHit(hurt)) {
            this.playSound(this.hitSound(), 1.0f, 1.1f);
            // manchmal zerbricht sie dabei (der Frostspeer nie)
            if (this.level() instanceof ServerLevel level && this.pickup != Pickup.CREATIVE_ONLY && !this.frost()
                    && this.random.nextFloat() < kind.breakChance) {
                this.shatter(level);
                return;
            }
            // sonst prallt sie ab und fällt zu Boden
            this.deflect(ProjectileDeflection.REVERSE, target, this.owner, false, new Vec3(0.02, 0.2, 0.02));
        }
    }

    /** Die Bola wickelt sich um die Beine: einige Sekunden fast kein Vorankommen; ein Reiter verliert sein Tier nicht, aber es steht. */
    static void entangle(LivingEntity victim) {
        victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, BOLA_TICKS, 4, false, true, true));
        if (victim.getVehicle() instanceof LivingEntity mount) {
            mount.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, BOLA_TICKS, 4, false, true, true));
        }
        victim.setDeltaMovement(victim.getDeltaMovement().multiply(0.1, 1.0, 0.1));
        victim.needsSync = true;
    }

    private SoundEvent hitSound() {
        return switch (this.kind()) {
            case JAVELIN -> SoundEvents.TRIDENT_HIT;
            case BOLA -> SoundEvents.WOOL_HIT;
            default -> SoundEvents.ARROW_HIT;
        };
    }

    @Override
    protected SoundEvent getDefaultHitGroundSoundEvent() {
        return switch (this.kind()) {
            case JAVELIN -> SoundEvents.TRIDENT_HIT_GROUND;
            case BOLA -> SoundEvents.WOOL_PLACE;
            default -> SoundEvents.ARROW_HIT;
        };
    }

    @Override
    protected float getWaterInertia() {
        return 0.6f;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Kind", this.kind().ordinal());
        output.putFloat("Power", this.power);
        output.putBoolean("DealtDamage", this.dealtDamage);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(DATA_KIND, (byte) input.getIntOr("Kind", 0));
        this.entityData.set(DATA_FROST, this.weapon().getItem() instanceof io.github.sirschrolli.kingdomsatwar.dungeon.spoils.FrostSpearItem);
        this.power = input.getFloatOr("Power", 1.0f);
        this.dealtDamage = input.getBooleanOr("DealtDamage", false);
    }
}
