package io.github.sirschrolli.kingdomsatwar.entity.creature.zombie;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Fight;
import io.github.sirschrolli.kingdomsatwar.registry.ZombieEntities;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Hände aus dem Boden (seit 2.0): Ein Zombie hat die Arme in die Erde gerammt, und unter seinem Opfer greift etwas nach den Füßen. Erst bröckelt der
 * Boden – wer dann beiseitegeht, entkommt. Wen sie packen, den halten sie fest, bis man auf sie einschlägt, der Zombie aufhört oder ihre Zeit um ist.
 */
public class GraveHands extends Entity {
    /** So lange (Ticks) bröckelt der Boden, so lange halten sie, so lange sinken sie wieder ein. */
    public static final int WARNS = 13;
    public static final int HOLDS = 46;
    public static final int SINKS = 9;
    public static final double REACH = 1.25;
    /** So viel halten sie aus. */
    public static final float HEALTH = 9.0f;
    private static final float DAMAGE = 1.0f;
    private static final Identifier HOLD = KingdomsAtWar.id("grave_hands");
    private static final EntityDataAccessor<Integer> DATA_LOOK = SynchedEntityData.defineId(GraveHands.class, EntityDataSerializers.INT);
    /** Alter, in dem sie zu sinken beginnen (0: noch nicht). */
    private static final EntityDataAccessor<Integer> DATA_SINKS = SynchedEntityData.defineId(GraveHands.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SHAKE = SynchedEntityData.defineId(GraveHands.class, EntityDataSerializers.INT);

    private @Nullable LivingEntity owner;
    private float health = HEALTH;
    private final List<LivingEntity> held = new ArrayList<>();

    public GraveHands(EntityType<? extends GraveHands> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    /** Sie brechen gleich dort aus dem Boden. */
    public static GraveHands rise(ServerLevel level, LivingEntity owner, Vec3 at) {
        GraveHands hands = new GraveHands(ZombieEntities.GRAVE_HANDS.get(), level);
        Vec3 ground = BilePuddle.floor(level, at);
        hands.snapTo(ground.x, ground.y, ground.z, level.getRandom().nextFloat() * 360.0f, 0.0f);
        hands.owner = owner;
        if (owner instanceof Shambler shambler) {
            hands.entityData.set(DATA_LOOK, shambler.limbs().kind().ordinal() | shambler.limbs().look() << 4);
        }
        level.addFreshEntity(hands);
        return hands;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_LOOK, 0);
        builder.define(DATA_SINKS, 0);
        builder.define(DATA_SHAKE, 0);
    }

    public Shambler.LimbLook look() {
        int look = this.entityData.get(DATA_LOOK);
        return new Shambler.LimbLook(Shambler.Kind.byId(look & 15), look >>> 4);
    }

    /** Wie weit sie aus der Erde ragen (0 bis 1). */
    public float height(float partialTicks) {
        float t = this.tickCount + partialTicks;
        float up = Mth.clamp((t - WARNS) / 4.0f, 0.0f, 1.0f);
        up = 1.0f - (1.0f - up) * (1.0f - up) * (1.0f - up);
        int sinks = this.entityData.get(DATA_SINKS);
        return sinks == 0 ? up : up * (1.0f - Mth.clamp((t - sinks) / SINKS, 0.0f, 1.0f));
    }

    /** Wie sehr sie zugreifen (0: gespreizt, 1: zu). */
    public float grip(float partialTicks) {
        return Mth.clamp((this.tickCount + partialTicks - WARNS - 4.0f) / 4.0f, 0.0f, 1.0f);
    }

    public float shake(float partialTicks) {
        return Math.max(0.0f, this.entityData.get(DATA_SHAKE) - partialTicks) / 6.0f;
    }

    public boolean sinks() {
        return this.entityData.get(DATA_SINKS) > 0;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        int shake = this.entityData.get(DATA_SHAKE);
        if (shake > 0) {
            this.entityData.set(DATA_SHAKE, shake - 1);
        }
        int age = this.tickCount;
        if (this.sinks()) {
            if (age >= this.entityData.get(DATA_SINKS) + SINKS) {
                this.discard();
            }
            return;
        }
        if (age <= WARNS) {
            if (age % 2 == 0) {
                this.crumble(level, 7, 0.55);
            }
            if (age % 5 == 1) {
                level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 1.0f, 0.55f + age * 0.02f);
            }
            if (age == WARNS) {
                this.burst(level);
            }
            return;
        }
        if (age <= WARNS + 3 && this.held.isEmpty()) {
            this.grab(level);                                                     // wer im ersten Augenblick noch hineinläuft, den fassen sie auch
        }
        this.held.removeIf(victim -> {
            boolean lost = !victim.isAlive() || victim.isRemoved() || victim.level() != level || victim.distanceToSqr(this) > 2.6 * 2.6;
            if (lost) {
                release(victim);
            }
            return lost;
        });
        for (LivingEntity victim : this.held) {
            hold(victim);
            if ((age - WARNS) % 12 == 6) {
                victim.hurtServer(level, this.owner != null ? this.damageSources().mobAttack(this.owner) : this.damageSources().magic(), DAMAGE);
            }
        }
        boolean alone = this.owner == null || !this.owner.isAlive() || this.owner.isRemoved();
        if (alone || age >= WARNS + (this.held.isEmpty() ? 16 : HOLDS)) {
            this.sink();
        }
    }

    private void burst(ServerLevel level) {
        this.crumble(level, 34, 0.75);
        level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.HOSTILE, 0.7f, 0.6f);
        level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 1.4f, 0.5f);
        this.grab(level);
    }

    private void grab(ServerLevel level) {
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(this.position(), this.position()).inflate(REACH + 0.5, 0.9, REACH + 0.5),
                e -> e.isAlive() && !(e instanceof Enemy) && Fight.valid(e) != null && (this.owner == null || !this.owner.isAlliedTo(e)))) {
            double dx = victim.getX() - this.getX();
            double dz = victim.getZ() - this.getZ();
            if (dx * dx + dz * dz > REACH * REACH || victim.isPassenger() || this.held.contains(victim)) {
                continue;
            }
            this.held.add(victim);
            hold(victim);
            victim.setDeltaMovement(0.0, Math.min(0.0, victim.getDeltaMovement().y), 0.0);
            victim.needsSync = true;
            level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.SLIME_SQUISH, SoundSource.HOSTILE, 1.0f, 0.5f);
        }
    }

    private void sink() {
        this.freeAll();
        this.entityData.set(DATA_SINKS, Math.max(1, this.tickCount));
    }

    /** Bröckelnde Erde aus dem, was hier am Boden liegt. */
    private void crumble(ServerLevel level, int count, double spread) {
        BlockState below = level.getBlockState(BlockPos.containing(this.getX(), this.getY() - 0.2, this.getZ()));
        if (!below.isAir()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, below), this.getX(), this.getY() + 0.1, this.getZ(), count, spread, 0.06, spread, 0.08);
        }
    }

    // ---- Festhalten

    private static void hold(LivingEntity victim) {
        modify(victim, Attributes.MOVEMENT_SPEED, -1.0);
        modify(victim, Attributes.JUMP_STRENGTH, -1.0);
    }

    private static void release(LivingEntity victim) {
        modify(victim, Attributes.MOVEMENT_SPEED, 0.0);
        modify(victim, Attributes.JUMP_STRENGTH, 0.0);
    }

    private static void modify(LivingEntity victim, Holder<Attribute> attribute, double amount) {
        AttributeInstance instance = victim.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        if (amount == 0.0) {
            instance.removeModifier(HOLD);
        } else if (instance.getModifier(HOLD) == null) {
            instance.addTransientModifier(new AttributeModifier(HOLD, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    private void freeAll() {
        this.held.forEach(GraveHands::release);
        this.held.clear();
    }

    /** Hält sie gerade jemanden fest? */
    public boolean holds(LivingEntity victim) {
        return this.held.contains(victim);
    }

    /** Wer auf die Hände einschlägt, kommt los. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (this.isRemoved() || this.sinks() || this.tickCount < WARNS || source.getEntity() instanceof Enemy) {
            return false;
        }
        this.health -= amount;
        this.entityData.set(DATA_SHAKE, 6);
        level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.HOSTILE, 0.5f, 1.3f);
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, Items.ROTTEN_FLESH), this.getX(), this.getY() + 0.5, this.getZ(), 8, 0.3, 0.2, 0.3, 0.06);
        if (this.health <= 0.0f) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.BONE_BLOCK_BREAK, SoundSource.HOSTILE, 1.2f, 0.7f);
            this.sink();
        }
        return true;
    }

    @Override
    public void remove(RemovalReason reason) {
        this.freeAll();
        super.remove(reason);
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved() && !this.sinks() && this.tickCount >= WARNS;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {}

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {}
}
