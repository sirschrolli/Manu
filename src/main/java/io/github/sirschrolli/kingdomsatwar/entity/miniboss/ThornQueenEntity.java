package io.github.sirschrolli.kingdomsatwar.entity.miniboss;

import io.github.sirschrolli.kingdomsatwar.entity.fae.ThornWightEntity;
import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModParticles;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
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
 * Die Dornenkönigin (seit 2.0): Herrin des Dornenschlosses – hochgewachsen wie die Dornwichte, aber aus dunkelroter
 * Rosenranke, mit einer goldenen Dornenkrone und einer Maske aus bleichem Porzellan, durch deren Augen rosiges Licht
 * glüht. Sie wacht oben im Thronsaal vor ihrem Thron aus Dornen. Ihre Künste:
 * <ul>
 *     <li><b>Rankenpfad</b> – ein Riss läuft auf das Ziel zu, aus dem Dornenranken peitschen (Gift);</li>
 *     <li><b>Rosenblüten</b> – riesige Blüten wachsen rings um das Ziel und stoßen ihre Sporen aus;</li>
 *     <li><b>Dornenkerker</b> – ein Kreis unter dem Ziel: wer nicht hinaustritt, hängt in den Ranken;</li>
 *     <li><b>Dornensalve</b> – zwei Salven aus Dornen, kurz nacheinander;</li>
 *     <li><b>Hofstaat</b> (nur in Rage) – zwei Dornwichte treten aus den Rosen.</li>
 * </ul>
 */
public class ThornQueenEntity extends ThornWightEntity implements MiniBoss {
    public static final float MAX_HEALTH = 175.0f;
    public static final float SCALE = 1.35f;
    public static final int ROSE = 0xE0457B;
    private static final EntityDataAccessor<Boolean> DATA_AWAKE = SynchedEntityData.defineId(ThornQueenEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ENRAGED = SynchedEntityData.defineId(ThornQueenEntity.class, EntityDataSerializers.BOOLEAN);

    private final MiniBossCore core;

    public ThornQueenEntity(EntityType<? extends ThornQueenEntity> type, Level level) {
        super(type, level);
        this.refreshDimensions();
        this.xpReward = 120;
        this.setPersistenceRequired();
        RealmArts.OnHit poison = RealmArts.OnHit.effect(MobEffects.POISON, 60, 1);
        // seit 4.0.2 mit der Stimme der Dornwichte (erst hier, wenn die Klänge sicher angemeldet sind)
        RealmArts.Look thorns = new RealmArts.Look(ROSE, new DustParticleOptions(ROSE, 1.2f), ModSounds.THORN_WIGHT.hurt().get(),
                SoundEvents.SWEET_BERRY_BUSH_BREAK, 0.8f);
        RealmArts.Look bloom = new RealmArts.Look(0xFF7AB0, ParticleTypes.CHERRY_LEAVES, ModSounds.THORN_WIGHT.ambient().get(),
                SoundEvents.BIG_DRIPLEAF_TILT_DOWN, 0.85f);
        this.core = new MiniBossCore(this, BossEvent.BossBarColor.PINK)
                .special(new RealmArts.Rift("vines", this, thorns, SpellFxEntity.Kind.VINE, ROSE, 0.9f, 7, 8.0f, 4, 120, 40, false, poison))
                .special(new RealmArts.Barrage("roses", this, bloom, SpellFxEntity.Kind.FLOWER, 3, 4.0, 2.0, 26, 7.0f, 4, 130, 40, false,
                        poison.and(RealmArts.OnHit.effect(MobEffects.SLOWNESS, 40, 1))))
                .special(new RealmArts.Bind("bramble", this, thorns, SpellFxEntity.Kind.VINE, 18, 50, 4.0f, 3, 150, 50, false, poison))
                .special(new Volley())
                .special(new RealmArts.Summon("court", this, thorns, ModEntities.THORN_WIGHT::get, 2, 3, 26, 3, 320, 80, true, minion -> {}));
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
                .add(Attributes.STEP_HEIGHT, 1.1)
                .add(Attributes.SCALE, SCALE);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.1, true) {
            @Override
            public boolean canUse() {
                return ThornQueenEntity.this.isAwake() && super.canUse();
            }
        });
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0f));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true) {
            @Override
            public boolean canUse() {
                return ThornQueenEntity.this.isAwake() && super.canUse();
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
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData data) {
        this.setCanPickUpLoot(false);
        return data;
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        this.core.tick(level);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide() && this.isAwake() && this.random.nextInt(this.isEnraged() ? 2 : 5) == 0) {
            this.level().addParticle(ParticleTypes.CHERRY_LEAVES, this.getRandomX(0.8), this.getY(0.5 + this.random.nextDouble() * 0.5),
                    this.getRandomZ(0.8), 0.0, -0.02, 0.0);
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
        return 0.85f + this.random.nextFloat() * 0.08f;
    }

    @Override
    public void onWake(ServerLevel level, @Nullable LivingEntity cause) {
        this.core.sound(ModSounds.THORN_WIGHT.death().get(), 2.6f, 0.8f);
        this.core.sound(SoundEvents.SWEET_BERRY_BUSH_BREAK, 2.0f, 0.5f);
        level.sendParticles(ParticleTypes.CHERRY_LEAVES, this.getX(), this.getY(0.6), this.getZ(), 60, 1.0, 1.2, 1.0, 0.02);
        level.sendParticles(ModParticles.FAE_SPARK.get(), this.getX(), this.getY(0.6), this.getZ(), 40, 1.0, 1.2, 1.0, 0.05);
    }

    @Override
    public void onEnrage(ServerLevel level) {
        this.core.sound(ModSounds.THORN_WIGHT.hurt().get(), 2.6f, 0.7f);
        level.sendParticles(new DustParticleOptions(ROSE, 1.6f), this.getX(), this.getY(0.5), this.getZ(), 90, 1.0, 1.2, 1.0, 0.05);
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

    /** Dornensalve: sie holt aus (wie die Dornwichte), dann zwei Salven aus je drei Dornen. */
    final class Volley extends MiniSpecial {
        Volley() {
            super("volley", 26, 4);
        }

        @Override
        public boolean ready(LivingEntity target, double distance) {
            return distance > 4.0 && distance < 20.0 && ThornQueenEntity.this.hasLineOfSight(target);
        }

        @Override
        public void start(ServerLevel level, LivingEntity target) {
            level.broadcastEntityEvent(ThornQueenEntity.this, EVENT_VOLLEY);
            ThornQueenEntity.this.core.sound(ModSounds.THORN_WIGHT.ambient().get(), 2.0f, 0.85f);
        }

        @Override
        public void tick(ServerLevel level, LivingEntity target, int t) {
            ThornQueenEntity queen = ThornQueenEntity.this;
            queen.getLookControl().setLookAt(target, 30.0f, 30.0f);
            if (t == 10 || t == 18) {
                queen.volley(level, target);
                if (t == 10) {
                    level.broadcastEntityEvent(queen, EVENT_VOLLEY);
                }
            }
        }

        @Override
        public int recharge(RandomSource random) {
            return 90 + random.nextInt(40);
        }
    }
}
