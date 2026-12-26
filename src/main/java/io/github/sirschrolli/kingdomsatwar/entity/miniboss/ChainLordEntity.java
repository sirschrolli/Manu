package io.github.sirschrolli.kingdomsatwar.entity.miniboss;

import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Der Kettenfürst (seit 2.0): Herr der Kettenfeste im Abgrund – ein Gerippe aus Chaosgestein-grauen Knochen, in schwere
 * Ketten gewickelt, in denen Weltnähte violett glühen, mit dem Streitkolben in der Faust. Er wacht oben im Bergfried vor
 * seinem Thron. Seine Künste:
 * <ul>
 *     <li><b>Kettenpeitsche</b> – ein Riss läuft auf das Ziel zu, aus dem Kettenspitzen brechen;</li>
 *     <li><b>Fesseln</b> – ein Kreis unter dem Ziel: wer nicht hinaustritt, liegt in Ketten;</li>
 *     <li><b>Kettenbeben</b> – ein Warnkreis um ihn, dann schlägt er den Boden, dass alles fortfliegt;</li>
 *     <li><b>Kettensog</b> (nur in Rage) – die Ketten ziehen alle zu ihm hin, dann ein Schlag.</li>
 * </ul>
 */
public class ChainLordEntity extends AbstractSkeleton implements MiniBoss {
    public static final float MAX_HEALTH = 185.0f;
    public static final float SCALE = 1.35f;
    public static final int CHAOS = 0xB04CFF;
    private static final EntityDataAccessor<Boolean> DATA_AWAKE = SynchedEntityData.defineId(ChainLordEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ENRAGED = SynchedEntityData.defineId(ChainLordEntity.class, EntityDataSerializers.BOOLEAN);
    private static final RealmArts.Look CHAIN = new RealmArts.Look(CHAOS, new DustParticleOptions(0x7A6A8E, 1.3f), SoundEvents.CHAIN_PLACE,
            SoundEvents.ANVIL_LAND, 0.6f);

    private final MiniBossCore core;

    public ChainLordEntity(EntityType<? extends ChainLordEntity> type, Level level) {
        super(type, level);
        this.refreshDimensions();
        this.xpReward = 120;
        this.setPersistenceRequired();
        // das Beben mit seiner eigenen Stimme (seit 4.0.2; erst hier, wenn die Klänge sicher angemeldet sind)
        RealmArts.Look quake = new RealmArts.Look(CHAOS, ParticleTypes.REVERSE_PORTAL, ModSounds.CHAIN_LORD.ambient().get(),
                SoundEvents.MACE_SMASH_GROUND_HEAVY, 0.85f);
        this.core = new MiniBossCore(this, BossEvent.BossBarColor.PURPLE)
                .special(new RealmArts.Rift("whip", this, CHAIN, SpellFxEntity.Kind.SPIKE, 0x4A4458, 0.8f, 6, 9.0f, 5, 110, 40, false,
                        RealmArts.OnHit.effect(MobEffects.SLOWNESS, 50, 1)))
                .special(new RealmArts.Bind("shackle", this, CHAIN, SpellFxEntity.Kind.PRISON, 18, 45, 5.0f, 4, 150, 50, false,
                        RealmArts.OnHit.effect(MobEffects.MINING_FATIGUE, 100, 1)))
                .special(new RealmArts.Nova("quake", this, quake, 5.0, 18, 10.0f, 1.1, 4, 120, 40, false, RealmArts.OnHit.NONE))
                .special(new RealmArts.Vortex("drag", this, CHAIN, 10.0, 18, 0.18, 9.0f, 4, 160, 40, true,
                        RealmArts.OnHit.effect(MobEffects.SLOWNESS, 60, 2)));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return AbstractSkeleton.createAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ARMOR, 12.0)
                .add(Attributes.ARMOR_TOUGHNESS, 2.0)
                .add(Attributes.ATTACK_DAMAGE, 10.0)
                .add(Attributes.MOVEMENT_SPEED, 0.26)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
                .add(Attributes.SCALE, SCALE);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.1, true) {
            @Override
            public boolean canUse() {
                return ChainLordEntity.this.isAwake() && super.canUse();
            }
        });
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0f));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true) {
            @Override
            public boolean canUse() {
                return ChainLordEntity.this.isAwake() && super.canUse();
            }
        });
    }

    /** Kein Bogen: er kämpft immer mit dem Streitkolben. */
    @Override
    public void reassessWeaponGoal() {}

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_AWAKE, false);
        builder.define(DATA_ENRAGED, false);
    }

    @Override
    public MiniBossCore miniBoss() {
        return this.core;
    }

    @Override
    public boolean isAwake() {
        return this.entityData.get(DATA_AWAKE);
    }

    @Override
    public void setAwake(boolean awake) {
        this.entityData.set(DATA_AWAKE, awake);
    }

    @Override
    public boolean isEnraged() {
        return this.entityData.get(DATA_ENRAGED);
    }

    @Override
    public void setEnraged(boolean enraged) {
        this.entityData.set(DATA_ENRAGED, enraged);
    }

    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.MACE));
        this.setDropChance(EquipmentSlot.MAINHAND, 0.0f);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData data) {
        this.populateDefaultEquipmentSlots(level.getRandom(), difficulty);
        this.setCanPickUpLoot(false);
        return data;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide() && this.isAwake() && this.random.nextInt(this.isEnraged() ? 2 : 5) == 0) {
            // die Weltnähte in seinen Ketten glühen
            this.level().addParticle(ParticleTypes.REVERSE_PORTAL, this.getRandomX(0.7), this.getY(0.2 + this.random.nextDouble() * 0.7),
                    this.getRandomZ(0.7), 0.0, 0.01, 0.0);
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        this.core.tick(level);
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hit = super.doHurtTarget(level, target);
        if (hit && target instanceof LivingEntity living) {
            this.core.sound(SoundEvents.CHAIN_PLACE, 1.4f, 0.5f);
            if (this.isEnraged()) {
                living.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.SLOWNESS, 40, 1), this);
            }
        }
        return hit;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        this.core.seenBy(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.core.unseenBy(player);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (this.level() instanceof ServerLevel level) {
            this.core.gone(level);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (this.level() instanceof ServerLevel level) {
            this.core.gone(level);
        }
        super.remove(reason);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        this.core.save(output);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.core.load(input);
    }

    @Override
    protected SoundEvent getStepSound() {
        return ModSounds.CHAIN_LORD.step().get();
    }

    @Override
    protected void playStepSound(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        this.playSound(this.getStepSound(), 0.7f, 1.0f);
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.isAwake() ? ModSounds.CHAIN_LORD.ambient().get() : null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.CHAIN_LORD.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.CHAIN_LORD.death().get();
    }

    @Override
    public float getVoicePitch() {
        return 0.94f + this.random.nextFloat() * 0.08f;
    }

    @Override
    public void onWake(ServerLevel level, @Nullable LivingEntity cause) {
        this.core.sound(SoundEvents.CHAIN_PLACE, 2.6f, 0.4f);
        this.core.sound(ModSounds.CHAIN_LORD.ambient().get(), 2.4f, 0.85f);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, this.getX(), this.getY(0.5), this.getZ(), 60, 0.8, 1.0, 0.8, 0.06);
    }

    @Override
    public void onEnrage(ServerLevel level) {
        this.core.sound(ModSounds.CHAIN_LORD.hurt().get(), 2.2f, 0.7f);
        this.core.sound(ModSounds.CHAIN_LORD.ambient().get(), 2.2f, 0.7f);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, this.getX(), this.getY(0.5), this.getZ(), 100, 1.0, 1.2, 1.0, 0.1);
        var speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.setBaseValue(0.3);
        }
    }

    @Override
    public void onSleep(ServerLevel level) {
        var speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.setBaseValue(0.26);
        }
    }
}
