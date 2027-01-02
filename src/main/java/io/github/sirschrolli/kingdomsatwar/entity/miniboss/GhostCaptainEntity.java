package io.github.sirschrolli.kingdomsatwar.entity.miniboss;

import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.zombie.Drowned;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Kapitän Schwarzflut, der Geisterkapitän (seit 2.0): Er ging mit seiner Galeone unter und hat sie nie verlassen – eine
 * Wasserleiche im zerschlissenen Kapitänsrock mit Goldlitzen, unter dem Dreispitz Tang, mit dem Säbel in der Hand. Er
 * wartet in seiner Kajüte im Heck. Er schwimmt wie alle Wasserleichen. Seine Künste:
 * <ul>
 *     <li><b>Kanonade</b> – Warnkreise rings um sein Ziel, dann schlagen Kugeln ein;</li>
 *     <li><b>Entern</b> – er gleitet durchs Wasser in den Rücken seines Ziels, dann ein Hieb;</li>
 *     <li><b>Alle Mann!</b> – zwei Matrosen seiner Mannschaft erheben sich vom Grund;</li>
 *     <li><b>Mahlstrom</b> (nur in Rage) – ein Sog zieht alle zu ihm, dann ein Stoß.</li>
 * </ul>
 */
public class GhostCaptainEntity extends Drowned implements MiniBoss {
    public static final float MAX_HEALTH = 180.0f;
    public static final float SCALE = 1.3f;
    public static final int TIDE = 0x2FD0C8;
    private static final EntityDataAccessor<Boolean> DATA_AWAKE = SynchedEntityData.defineId(GhostCaptainEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ENRAGED = SynchedEntityData.defineId(GhostCaptainEntity.class, EntityDataSerializers.BOOLEAN);

    private final MiniBossCore core;

    public GhostCaptainEntity(EntityType<? extends GhostCaptainEntity> type, Level level) {
        super(type, level);
        this.refreshDimensions();
        this.xpReward = 120;
        this.setPersistenceRequired();
        // er holt seit 4.0.9 mit seinem eigenen Gurgeln aus (bis dahin das eines Ertrunkenen); erst hier, wenn die Klänge sicher
        // angemeldet sind
        RealmArts.Look cannon = new RealmArts.Look(0xFF8A3A, ParticleTypes.BUBBLE_COLUMN_UP, ModSounds.GHOST_CAPTAIN.ambient().get(),
                SoundEvents.GENERIC_EXPLODE.value(), 0.85f);
        RealmArts.Look sea = new RealmArts.Look(TIDE, ParticleTypes.BUBBLE, ModSounds.GHOST_CAPTAIN.ambient().get(),
                SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.8f);
        this.core = new MiniBossCore(this, BossEvent.BossBarColor.BLUE)
                .special(new RealmArts.Barrage("cannonade", this, cannon, SpellFxEntity.Kind.SHOCKWAVE, 4, 4.5, 2.0, 24, 8.0f, 5, 110, 40, false,
                        (level1, boss, victim) -> MiniBossCore.knock(victim, victim.position().add(boss.getRandom().nextDouble() - 0.5, 0.0,
                                boss.getRandom().nextDouble() - 0.5), 0.6, 0.4)))
                .special(new RealmArts.Blink("board", this, sea, 9.0f, 4, 90, 40, false, RealmArts.OnHit.effect(MobEffects.SLOWNESS, 50, 1)))
                .special(new RealmArts.Summon("crew", this, sea, ModEntities.DROWNED::get, 2, 4, 26, 3, 340, 80, false, minion -> {}))
                .special(new RealmArts.Vortex("maelstrom", this, sea, 10.0, 20, 0.2, 9.0f, 4, 160, 40, true,
                        RealmArts.OnHit.effect(MobEffects.SLOWNESS, 60, 2)));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Zombie.createAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.ARMOR_TOUGHNESS, 1.0)
                .add(Attributes.ATTACK_DAMAGE, 9.0)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.7)
                .add(Attributes.SPAWN_REINFORCEMENTS_CHANCE, 0.0)
                .add(Attributes.SCALE, SCALE);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.1, true) {
            @Override
            public boolean canUse() {
                return GhostCaptainEntity.this.isAwake() && super.canUse();
            }
        });
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0f));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true) {
            @Override
            public boolean canUse() {
                return GhostCaptainEntity.this.isAwake() && super.canUse();
            }
        });
    }

    @Override
    protected void addBehaviourGoals() {}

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
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        this.setDropChance(EquipmentSlot.MAINHAND, 0.0f);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData data) {
        this.setBaby(false);
        this.populateDefaultEquipmentSlots(level.getRandom(), difficulty);
        this.setCanPickUpLoot(false);
        return data;
    }

    /** Auch an Land und bei Tag ist er ein Gegner (die Wasserleichen der Mannschaft sind wählerischer). */
    @Override
    public boolean okTarget(@Nullable LivingEntity target) {
        return target != null;
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        this.core.tick(level);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide() && this.random.nextInt(this.isAwake() ? 3 : 8) == 0) {
            this.level().addParticle(this.isInWater() ? ParticleTypes.BUBBLE : ParticleTypes.DRIPPING_WATER, this.getRandomX(0.6),
                    this.getY(0.3 + this.random.nextDouble() * 0.7), this.getRandomZ(0.6), 0.0, 0.02, 0.0);
        }
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hit = super.doHurtTarget(level, target);
        if (hit && this.isEnraged() && target instanceof LivingEntity living) {
            living.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.MINING_FATIGUE, 80, 1), this);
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

    // seit 4.0.4 eine eigene Stimme: ein gurgelndes Grollen, ein Seemannsruf, schwere nasse Stiefel – statt der des Ertrunkenen

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.isAwake() ? ModSounds.GHOST_CAPTAIN.ambient().get() : null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.GHOST_CAPTAIN.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.GHOST_CAPTAIN.death().get();
    }

    @Override
    protected SoundEvent getStepSound() {
        return ModSounds.GHOST_CAPTAIN.step().get();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(this.getStepSound(), 0.5f, 1.0f);
    }

    @Override
    public float getVoicePitch() {
        return 0.96f + this.random.nextFloat() * 0.08f;
    }

    @Override
    public void onWake(ServerLevel level, @Nullable LivingEntity cause) {
        this.core.sound(ModSounds.GHOST_CAPTAIN.ambient().get(), 2.6f, 0.92f);
        this.core.sound(SoundEvents.BELL_BLOCK, 2.0f, 0.5f);
        level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, this.getX(), this.getY(0.3), this.getZ(), 60, 1.0, 0.5, 1.0, 0.1);
    }

    @Override
    public void onEnrage(ServerLevel level) {
        this.core.sound(ModSounds.GHOST_CAPTAIN.hurt().get(), 2.4f, 0.85f);
        this.core.sound(ModSounds.GHOST_CAPTAIN.ambient().get(), 1.8f, 0.75f);     // (bis 4.0.8 der Große Wächter)
        level.sendParticles(ParticleTypes.BUBBLE, this.getX(), this.getY(0.5), this.getZ(), 120, 1.2, 1.2, 1.2, 0.2);
        var speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.setBaseValue(0.31);
        }
    }

    @Override
    public void onSleep(ServerLevel level) {
        var speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.setBaseValue(0.27);
        }
    }
}
