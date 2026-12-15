package io.github.sirschrolli.kingdomsatwar.entity.miniboss;

import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import io.github.sirschrolli.kingdomsatwar.registry.CastleGear;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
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
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Gorrak, der Kerkermeister (seit 2.0): ein riesiger Borstenhüne mit verrußter Lederschürze, Ketten über den Schultern und
 * dem Morgenstern, der in der Halle unter dem Glutkerker über seine Gefangenen wacht. Seine Künste:
 * <ul>
 *     <li><b>Kettenzug</b> – Ketten rasseln, ein Sog zieht alle zu ihm hin, dann ein Schlag;</li>
 *     <li><b>Glutstampfer</b> – ein Warnkreis um ihn, dann bricht Glut aus dem Boden und setzt in Brand;</li>
 *     <li><b>Gefangenenruf</b> – zwei Moderborstlinge brechen aus ihren Zellen;</li>
 *     <li><b>Brandschneise</b> (nur in Rage) – ein Riss läuft auf das Ziel zu, aus dem Feuersäulen schießen.</li>
 * </ul>
 * Die Gestalt kommt vom Borstenhünen (das Gehirn des Vorbilds schläft: er kämpft mit eigenen Absichten).
 */
public class GorrakEntity extends PiglinBrute implements MiniBoss {
    public static final float MAX_HEALTH = 190.0f;
    public static final float SCALE = 1.45f;
    public static final int EMBER = 0xFF7A1C;
    private static final EntityDataAccessor<Boolean> DATA_AWAKE = SynchedEntityData.defineId(GorrakEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ENRAGED = SynchedEntityData.defineId(GorrakEntity.class, EntityDataSerializers.BOOLEAN);
    private static final RealmArts.Look CHAINS = new RealmArts.Look(0xB0B0B8, new DustParticleOptions(0x6E6E78, 1.3f), SoundEvents.CHAIN_PLACE,
            SoundEvents.MACE_SMASH_GROUND, 0.6f);

    private final MiniBossCore core;

    public GorrakEntity(EntityType<? extends GorrakEntity> type, Level level) {
        super(type, level);
        this.refreshDimensions();
        this.xpReward = 120;
        this.setPersistenceRequired();
        this.setImmuneToZombification(true);
        // die Glut mit seiner eigenen Stimme (seit 4.0.2; erst hier, wenn die Klänge sicher angemeldet sind)
        RealmArts.Look glut = new RealmArts.Look(EMBER, ParticleTypes.FLAME, ModSounds.GORRAK.hurt().get(), SoundEvents.GENERIC_EXPLODE.value(), 0.85f);
        this.core = new MiniBossCore(this, BossEvent.BossBarColor.RED)
                .special(new RealmArts.Vortex("chain", this, CHAINS, 9.0, 18, 0.17, 9.0f, 4, 150, 50, false,
                        RealmArts.OnHit.effect(MobEffects.SLOWNESS, 60, 1)))
                .special(new RealmArts.Nova("stomp", this, glut, 5.0, 18, 9.0f, 0.9, 5, 110, 40, false, RealmArts.OnHit.fire(4)))
                .special(new RealmArts.Summon("prisoners", this, glut, ModEntities.ZOMBIFIED_PIGLIN::get, 2, 4, 26, 3, 360, 80, false, minion -> {}))
                .special(new RealmArts.Rift("brand", this, glut, SpellFxEntity.Kind.PILLAR, EMBER, 0.9f, 7, 8.0f, 4, 150, 40, true,
                        RealmArts.OnHit.fire(5)));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PiglinBrute.createAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ARMOR, 10.0)
                .add(Attributes.ARMOR_TOUGHNESS, 2.0)
                .add(Attributes.ATTACK_DAMAGE, 10.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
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
                return GorrakEntity.this.isAwake() && super.canUse();
            }
        });
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0f));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true) {
            @Override
            public boolean canUse() {
                return GorrakEntity.this.isAwake() && super.canUse();
            }
        });
    }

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
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(CastleGear.MORNING_STAR.get()));
        this.setDropChance(EquipmentSlot.MAINHAND, 0.08f);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData data) {
        this.populateDefaultEquipmentSlots(level.getRandom(), difficulty);
        this.setCanPickUpLoot(false);
        return data;
    }

    /**
     * Sein Ziel wie bei gewöhnlichen Wesen: Der Borstenhüne fragt sonst sein Gehirn nach dem Ziel – das schweigt bei Gorrak,
     * und ohne Ziel bliebe er wach, aber reglos stehen.
     */
    @Override
    public @Nullable LivingEntity getTarget() {
        return this.asValidTarget(this.getTargetUnchecked());
    }

    /** Das Gehirn des Borstenhünen bleibt still (er wird auch nie zum Moderborstling): nur die eigenen Absichten und Künste. */
    @Override
    protected void customServerAiStep(ServerLevel level) {
        this.core.tick(level);
    }

    @Override
    public boolean isConverting() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide() && this.isAwake() && this.random.nextInt(this.isEnraged() ? 2 : 6) == 0) {
            // Glut sprüht von den Ketten
            this.level().addParticle(this.isEnraged() ? ParticleTypes.FLAME : ParticleTypes.SMALL_FLAME, this.getRandomX(0.7),
                    this.getY(0.3 + this.random.nextDouble() * 0.6), this.getRandomZ(0.7), 0.0, 0.02, 0.0);
        }
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hit = super.doHurtTarget(level, target);
        if (hit && target instanceof LivingEntity living) {
            this.core.sound(SoundEvents.CHAIN_PLACE, 1.2f, 0.6f);
            if (this.isEnraged()) {
                living.igniteForSeconds(3.0f);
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
    protected @Nullable SoundEvent getAmbientSound() {
        return this.isAwake() ? ModSounds.GORRAK.ambient().get() : null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.GORRAK.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.GORRAK.death().get();
    }

    @Override
    protected void playStepSound(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        this.playSound(ModSounds.GORRAK.step().get(), 0.8f, 1.0f);
    }

    @Override
    protected void playAngrySound() {
        this.makeSound(ModSounds.GORRAK.hurt().get());
    }

    @Override
    public float getVoicePitch() {
        return 0.94f + this.random.nextFloat() * 0.08f;
    }

    @Override
    public void onWake(ServerLevel level, @Nullable LivingEntity cause) {
        this.core.sound(ModSounds.GORRAK.hurt().get(), 2.6f, 0.8f);
        this.core.sound(SoundEvents.CHAIN_PLACE, 2.0f, 0.5f);
        level.sendParticles(ParticleTypes.LAVA, this.getX(), this.getY(0.5), this.getZ(), 16, 0.8, 0.6, 0.8, 0.0);
        level.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY(0.2), this.getZ(), 50, 1.4, 0.2, 1.4, 0.03);
    }

    @Override
    public void onEnrage(ServerLevel level) {
        this.core.sound(ModSounds.GORRAK.hurt().get(), 2.4f, 0.7f);
        level.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY(0.5), this.getZ(), 80, 1.0, 1.0, 1.0, 0.08);
        var speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.setBaseValue(0.34);
        }
    }

    @Override
    public void onSleep(ServerLevel level) {
        var speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.setBaseValue(0.3);
        }
    }
}
