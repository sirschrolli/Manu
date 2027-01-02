package io.github.sirschrolli.kingdomsatwar.entity.miniboss;

import io.github.sirschrolli.kingdomsatwar.entity.voidrealm.DistortlingEntity;
import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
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
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Der verzerrte Wärter (seit 2.0): Einst hielt er das Leuchtfeuer am Rand der Leere am Brennen; die Leere hat ihn verzerrt,
 * bis nur ein flackerndes Bruchstückwesen blieb – mit einer Laterne aus Leerenkristall, wo sein Herz war. Er wacht auf
 * der Plattform vor dem Turm, über dem Abgrund. Seine Künste:
 * <ul>
 *     <li><b>Rissprung</b> – er flackert und steht im Rücken seines Ziels, dann ein lähmender Hieb;</li>
 *     <li><b>Leuchtpfad</b> – ein Riss läuft auf das Ziel zu, aus dem Lichtsäulen schießen;</li>
 *     <li><b>Laternenblitz</b> – ein Warnkreis um ihn, dann ein Blitz, der blendet;</li>
 *     <li><b>Zerrbilder</b> (nur in Rage) – Zerrlinge lösen sich aus seinem Flackern.</li>
 * </ul>
 * Die Gestalt ist die des Zerrlings – nur größer, in den Farben des Leuchtfeuers; anders als die Zerrlinge springt er
 * getroffen nicht davon.
 */
public class VoidKeeperEntity extends DistortlingEntity implements MiniBoss {
    public static final float MAX_HEALTH = 175.0f;
    public static final float SCALE = 1.6f;
    public static final int LANTERN = 0xFFD27A;
    private static final EntityDataAccessor<Boolean> DATA_AWAKE = SynchedEntityData.defineId(VoidKeeperEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ENRAGED = SynchedEntityData.defineId(VoidKeeperEntity.class, EntityDataSerializers.BOOLEAN);
    private static final RealmArts.Look RIFT = new RealmArts.Look(0x5AF0FF, new DustColorTransitionOptions(0x5AF0FF, 0xFF5AE0, 1.2f),
            SoundEvents.AMETHYST_BLOCK_RESONATE, SoundEvents.ENDERMAN_TELEPORT, 0.6f);
    private static final RealmArts.Look LIGHT = new RealmArts.Look(LANTERN, ParticleTypes.END_ROD, SoundEvents.BEACON_ACTIVATE,
            SoundEvents.BEACON_POWER_SELECT, 0.8f);

    private final MiniBossCore core;

    public VoidKeeperEntity(EntityType<? extends VoidKeeperEntity> type, Level level) {
        super(type, level);
        this.refreshDimensions();
        this.xpReward = 120;
        this.setPersistenceRequired();
        this.core = new MiniBossCore(this, BossEvent.BossBarColor.BLUE)
                .special(new RealmArts.Blink("rift", this, RIFT, 9.0f, 5, 80, 40, false, RealmArts.OnHit.effect(MobEffects.SLOWNESS, 60, 2)))
                .special(new RealmArts.Rift("beacon", this, LIGHT, SpellFxEntity.Kind.PILLAR, LANTERN, 0.8f, 7, 8.0f, 4, 130, 40, false,
                        RealmArts.OnHit.NONE))
                .special(new RealmArts.Nova("flash", this, LIGHT, 5.5, 18, 7.0f, 0.8, 4, 120, 40, false,
                        RealmArts.OnHit.effect(MobEffects.BLINDNESS, 40, 0)))
                .special(new RealmArts.Summon("echoes", this, RIFT, ModEntities.DISTORTLING::get, 2, 3, 22, 3, 320, 80, true, minion -> {}));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ARMOR, 6.0)
                .add(Attributes.ARMOR_TOUGHNESS, 1.0)
                .add(Attributes.ATTACK_DAMAGE, 9.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
                .add(Attributes.STEP_HEIGHT, 1.0)
                .add(Attributes.SCALE, SCALE);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.1, true) {
            @Override
            public boolean canUse() {
                return VoidKeeperEntity.this.isAwake() && super.canUse();
            }
        });
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0f));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true) {
            @Override
            public boolean canUse() {
                return VoidKeeperEntity.this.isAwake() && super.canUse();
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
    protected boolean fleesWhenHurt() {
        return false;
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData data) {
        this.setCanPickUpLoot(false);
        return data;
    }

    /** Kein Springen wie die Zerrlinge – nur seine Künste. */
    @Override
    protected void customServerAiStep(ServerLevel level) {
        this.core.tick(level);
    }

    /** Ein Sprung durch den Raum hinterlässt sein Nachbild (wie bei den Zerrlingen). */
    @Override
    public void teleportTo(double x, double y, double z) {
        super.teleportTo(x, y, z);
        if (this.level() instanceof ServerLevel level) {
            level.broadcastEntityEvent(this, EVENT_BLINK);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide() && this.random.nextInt(this.isAwake() ? 3 : 8) == 0) {
            // das Licht seiner Laterne
            this.level().addParticle(ParticleTypes.END_ROD, this.getRandomX(0.4), this.getY(0.55 + this.random.nextDouble() * 0.2), this.getRandomZ(0.4),
                    0.0, 0.01, 0.0);
        }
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
    public float getVoicePitch() {
        return 0.6f + this.random.nextFloat() * 0.08f;
    }

    @Override
    public void onWake(ServerLevel level, @Nullable LivingEntity cause) {
        this.core.sound(SoundEvents.BEACON_ACTIVATE, 2.6f, 0.6f);
        this.core.sound(SoundEvents.AMETHYST_BLOCK_RESONATE, 2.0f, 0.5f);
        level.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY(0.6), this.getZ(), 60, 0.8, 1.2, 0.8, 0.05);
    }

    @Override
    public void onEnrage(ServerLevel level) {
        this.core.sound(SoundEvents.BEACON_DEACTIVATE, 2.4f, 0.5f);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, this.getX(), this.getY(0.5), this.getZ(), 90, 1.0, 1.2, 1.0, 0.1);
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
