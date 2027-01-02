package io.github.sirschrolli.kingdomsatwar.entity.creature.creeper;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Fight;
import io.github.sirschrolli.kingdomsatwar.registry.CreeperEntities;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Wurzelgriff (seit 2.0): Unter den Füßen wölbt sich die Erde – wer dann beiseitetritt, entkommt. Einen Augenblick später schnellen Wurzeln heraus und halten
 * jeden fest, der noch dasteht, bis man auf sie einschlägt oder ihre Kraft nachlässt.
 */
public class RootSnare extends Entity {
    /** So lange (Ticks) wölbt sich der Boden, so lange packen sie zu, so lange halten sie, so lange brauchen sie zurück in die Erde. */
    public static final int WARNS = 13;
    public static final int GRABS = 10;
    public static final int HOLDS = 58;
    public static final int SINKS = 10;
    public static final double REACH = 1.2;
    private static final Identifier HOLD = KingdomsAtWar.id("root_snare");
    /** Alter, in dem sie loslassen (0: noch nicht). */
    private static final EntityDataAccessor<Integer> DATA_SINKS = SynchedEntityData.defineId(RootSnare.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_SIZE = SynchedEntityData.defineId(RootSnare.class, EntityDataSerializers.FLOAT);

    private @Nullable LivingEntity owner;
    private float health = 12.0f;
    private float squeeze = 1.0f;
    private final List<LivingEntity> held = new ArrayList<>();

    public RootSnare(EntityType<? extends RootSnare> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    /** Sie brechen gleich dort aus dem Boden ({@code squeeze}: so viel Schaden je halbe Sekunde). */
    public static RootSnare rise(ServerLevel level, LivingEntity owner, Vec3 at, float size, float squeeze) {
        RootSnare snare = new RootSnare(CreeperEntities.ROOT_SNARE.get(), level);
        Vec3 ground = Aftermath.floor(level, at);
        snare.snapTo(ground.x, ground.y, ground.z, level.getRandom().nextFloat() * 360.0f, 0.0f);
        snare.owner = owner;
        snare.squeeze = squeeze;
        snare.entityData.set(DATA_SIZE, size);
        level.addFreshEntity(snare);
        return snare;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_SINKS, 0);
        builder.define(DATA_SIZE, 1.0f);
    }

    public float size() {
        return this.entityData.get(DATA_SIZE);
    }

    /** Wann (Alter) sie loslassen (0: noch nicht). */
    public int sinksAt() {
        return this.entityData.get(DATA_SINKS);
    }

    public boolean holds(LivingEntity victim) {
        return this.held.contains(victim);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        int age = this.tickCount;
        if (this.sinksAt() > 0) {
            if (age >= this.sinksAt() + SINKS) {
                this.discard();
            }
            return;
        }
        if (age < WARNS) {
            if (age % 2 == 0) {
                this.crumble(level, 7, 0.5);
            }
            if (age % 5 == 1) {
                level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 1.0f, 0.6f + age * 0.02f);
            }
            return;
        }
        if (age == WARNS) {
            this.crumble(level, 32, 0.7);
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 1.5f, 0.5f);
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.WOOD_BREAK, SoundSource.HOSTILE, 1.2f, 0.6f);
        }
        if (age <= WARNS + 4) {
            this.grab(level);
        }
        this.held.removeIf(victim -> {
            boolean lost = !victim.isAlive() || victim.isRemoved() || victim.level() != level || victim.distanceToSqr(this) > 7.0;
            if (lost) {
                release(victim);
            }
            return lost;
        });
        for (LivingEntity victim : this.held) {
            hold(victim);
            if ((age - WARNS) % 10 == 5) {
                victim.hurtServer(level, this.owner != null ? this.damageSources().mobAttack(this.owner) : this.damageSources().cactus(), this.squeeze);
            }
        }
        boolean alone = this.owner == null || !this.owner.isAlive() || this.owner.isRemoved();
        if (alone || age >= WARNS + (this.held.isEmpty() ? 18 : HOLDS)) {
            this.sink();
        }
    }

    private void grab(ServerLevel level) {
        double reach = REACH * this.size();
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(this.position(), this.position()).inflate(reach + 0.5, 0.9, reach + 0.5),
                e -> e.isAlive() && !(e instanceof Enemy) && Fight.valid(e) != null && (this.owner == null || !this.owner.isAlliedTo(e)))) {
            double dx = victim.getX() - this.getX();
            double dz = victim.getZ() - this.getZ();
            if (dx * dx + dz * dz > reach * reach || victim.isPassenger() || this.held.contains(victim)) {
                continue;
            }
            this.held.add(victim);
            hold(victim);
            victim.setDeltaMovement(0.0, Math.min(0.0, victim.getDeltaMovement().y), 0.0);
            victim.needsSync = true;
        }
    }

    private void sink() {
        this.freeAll();
        this.entityData.set(DATA_SINKS, Math.max(1, this.tickCount));
    }

    private void crumble(ServerLevel level, int count, double spread) {
        BlockState below = level.getBlockState(BlockPos.containing(this.getX(), this.getY() - 0.2, this.getZ()));
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, below.isAir() ? Blocks.DIRT.defaultBlockState() : below), this.getX(), this.getY() + 0.1, this.getZ(), count, spread,
                0.06, spread, 0.08);
    }

    // ---- Festhalten

    private static void hold(LivingEntity victim) {
        modify(victim, Attributes.MOVEMENT_SPEED, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        modify(victim, Attributes.JUMP_STRENGTH, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        modify(victim, Attributes.KNOCKBACK_RESISTANCE, 1.0, AttributeModifier.Operation.ADD_VALUE);             // (der Griff soll niemanden wegstoßen)
    }

    private static void release(LivingEntity victim) {
        for (Holder<Attribute> attribute : List.of(Attributes.MOVEMENT_SPEED, Attributes.JUMP_STRENGTH, Attributes.KNOCKBACK_RESISTANCE)) {
            modify(victim, attribute, 0.0, AttributeModifier.Operation.ADD_VALUE);
        }
    }

    private static void modify(LivingEntity victim, Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation) {
        AttributeInstance instance = victim.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        if (amount == 0.0) {
            instance.removeModifier(HOLD);
        } else if (instance.getModifier(HOLD) == null) {
            instance.addTransientModifier(new AttributeModifier(HOLD, amount, operation));
        }
    }

    private void freeAll() {
        this.held.forEach(RootSnare::release);
        this.held.clear();
    }

    /** Wer auf die Wurzeln einschlägt, kommt los. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (this.isRemoved() || this.sinksAt() > 0 || this.tickCount < WARNS || source.getEntity() instanceof Enemy) {
            return false;
        }
        this.health -= amount;
        level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.WOOD_HIT, SoundSource.HOSTILE, 1.0f, 0.8f);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.OAK_WOOD.defaultBlockState()), this.getX(), this.getY() + 0.5, this.getZ(), 10, 0.35, 0.25, 0.35, 0.06);
        if (this.health <= 0.0f) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.WOOD_BREAK, SoundSource.HOSTILE, 1.3f, 0.7f);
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
        return !this.isRemoved() && this.sinksAt() == 0 && this.tickCount >= WARNS;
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
