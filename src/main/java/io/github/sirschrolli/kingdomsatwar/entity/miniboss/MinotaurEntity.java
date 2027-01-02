package io.github.sirschrolli.kingdomsatwar.entity.miniboss;

import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Asterion, der Minotaurus (seit 3.1.1): der Herr des Labyrinths – ein Stiermensch, fast drei Blöcke groß, mit hellen,
 * geschwungenen Hörnern, glühend roten Augen, einem goldenen Ring in den Nüstern und der Labrys, der Doppelaxt. Er schläft
 * kniend in der Arena in der Mitte des Irrgartens, bis jemand naht. Er kennt drei Künste und eine vierte in Rage:
 * <ul>
 *     <li><b>Stiersturm</b> – er scharrt mit dem Huf und senkt die Hörner, eine rote Spur zeigt, wohin; dann stürmt er geradeaus
 *     los. Wen er erwischt, den schleudert er davon. Wer ausweicht, lässt ihn gegen eine Mauer rennen: Dann steht er
 *     betäubt da, und jeder Hieb trifft ihn härter;</li>
 *     <li><b>Labryswirbel</b> – er hebt die Doppelaxt und wirbelt sie um sich, während er auf sein Ziel zustapft;</li>
 *     <li><b>Hufschlag</b> – ein Warnkreis, er reißt den Huf hoch und stampft: Ein Bebenring läuft über den Boden – wer nicht
 *     darüber springt, wird getroffen;</li>
 *     <li><b>Gebrüll</b> (nur in Rage, in der er auch schneller wird) – wer nahe steht, wird langsam und schwach.</li>
 * </ul>
 * Er ist ein Mini-Boss (eigene Bossleiste, Rage, Heimkehr), aber nicht in {@code c:bosses}.
 */
public class MinotaurEntity extends Monster implements MiniBoss {
    public static final float MAX_HEALTH = 230.0f;
    public static final float CHARGE_DAMAGE = 15.0f;
    /** Scharren (die Spur liegt ab {@link #CHARGE_LOCK} fest), dann höchstens so lange Lauf, dann betäubt (wenn er aufprallt). */
    public static final int CHARGE_WINDUP = 26;
    public static final int CHARGE_LOCK = 16;
    public static final int CHARGE_RUN = 30;
    public static final double CHARGE_SPEED = 0.82;
    public static final int STUN = 60;
    /** So viel härter trifft ihn jeder Hieb, solange er betäubt ist. */
    public static final float STUN_FACTOR = 1.5f;
    public static final float WHIRL_DAMAGE = 8.0f;
    public static final double WHIRL_RADIUS = 3.4;
    public static final int WHIRL_WINDUP = 12;
    public static final int WHIRL_TIME = 40;
    public static final float STOMP_DAMAGE = 9.0f;
    public static final double STOMP_RADIUS = 7.0;
    public static final int STOMP_WINDUP = 20;
    public static final int ROAR_TIME = 34;
    public static final int COLOR = 0xC23A22;
    /** Haltung (für das Aussehen). */
    public static final byte POSE_NONE = 0, POSE_PAW = 1, POSE_CHARGE = 2, POSE_STUN = 3, POSE_RAISE = 4, POSE_WHIRL = 5, POSE_REAR = 6,
            POSE_SLAM = 7, POSE_ROAR = 8;
    public static final byte EVENT_CHOP = 123;
    private static final EntityDataAccessor<Boolean> DATA_AWAKE = SynchedEntityData.defineId(MinotaurEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ENRAGED = SynchedEntityData.defineId(MinotaurEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Byte> DATA_POSE = SynchedEntityData.defineId(MinotaurEntity.class, EntityDataSerializers.BYTE);

    private final MiniBossCore core;
    /** Hieb mit der Labrys (für das Aussehen). */
    public final AnimationState chopAnimation = new AnimationState();
    /** Im Client: Haltung (eingenommen 0..1) und Drehung im Wirbel (Grad). */
    private float poseAmount;
    private float poseAmountO;
    private byte lastPose;
    private float spin;
    private float spinO;

    public MinotaurEntity(EntityType<? extends MinotaurEntity> type, Level level) {
        super(type, level);
        this.xpReward = 120;
        this.setPersistenceRequired();
        this.core = new MiniBossCore(this, BossEvent.BossBarColor.RED)
                .special(new Charge())
                .special(new Whirl())
                .special(new Stomp())
                .special(new Roar());
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.ARMOR_TOUGHNESS, 2.0)
                .add(Attributes.ATTACK_DAMAGE, 13.0)
                .add(Attributes.ATTACK_KNOCKBACK, 1.5)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.9)
                .add(Attributes.STEP_HEIGHT, 1.1);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true) {
            @Override
            public boolean canUse() {
                return MinotaurEntity.this.isAwake() && !MinotaurEntity.this.busy() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !MinotaurEntity.this.busy() && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0f) {
            @Override
            public boolean canUse() {
                return MinotaurEntity.this.isAwake() && super.canUse();
            }
        });
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this) {
            @Override
            public boolean canUse() {
                return MinotaurEntity.this.isAwake() && super.canUse();
            }
        });
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true) {
            @Override
            public boolean canUse() {
                return MinotaurEntity.this.isAwake() && super.canUse();
            }
        });
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_AWAKE, false);
        builder.define(DATA_ENRAGED, false);
        builder.define(DATA_POSE, POSE_NONE);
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

    public byte bullPose() {
        return this.entityData.get(DATA_POSE);
    }

    void setBullPose(byte pose) {
        this.entityData.set(DATA_POSE, pose);
    }

    /** Nur im Bild, für Schrollis Abbild aus Licht (seit 2.0): 0 er steht, 1 er stürmt, 2 er hebt die Axt, 3 er schlägt zu. */
    public void mime(int act) {
        this.entityData.set(DATA_AWAKE, true);
        this.entityData.set(DATA_POSE, act == 0 ? POSE_NONE : act == 1 ? POSE_CHARGE : act == 2 ? POSE_RAISE : POSE_SLAM);
    }

    /** Ist er betäubt (gegen eine Mauer gerannt)? */
    public boolean isStunned() {
        return this.bullPose() == POSE_STUN;
    }

    /** Scharrt, stürmt, ist betäubt, hebt die Axt, stampft oder brüllt er – dann haut er nicht nebenbei zu. */
    boolean busy() {
        byte pose = this.bullPose();
        return pose != POSE_NONE && pose != POSE_WHIRL;
    }

    /** Im Client: die Haltung, die gerade eingenommen wird oder abklingt. */
    public byte shownPose() {
        return this.lastPose;
    }

    public float poseAmount(float partialTick) {
        return Mth.lerp(partialTick, this.poseAmountO, this.poseAmount);
    }

    /** Im Client: Drehung im Labryswirbel (Grad). */
    public float spin(float partialTick) {
        return Mth.lerp(partialTick, this.spinO, this.spin);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData data) {
        return data;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!this.level().isClientSide()) {
            return;
        }
        byte pose = this.bullPose();
        this.poseAmountO = this.poseAmount;
        if (pose != POSE_NONE && pose != this.lastPose) {
            this.lastPose = pose;
            // Sturm, Aufschlag und Hufschlag setzen sofort ein, alles andere wird weich eingenommen
            boolean snap = pose == POSE_CHARGE || pose == POSE_SLAM || pose == POSE_STUN;
            this.poseAmountO = this.poseAmount = snap ? Math.max(this.poseAmount, 0.6f) : Math.min(this.poseAmount, 0.3f);
        }
        float goal = pose == POSE_NONE ? 0.0f : 1.0f;
        float step = pose == POSE_SLAM || pose == POSE_CHARGE ? 0.5f : 0.15f;
        this.poseAmount = goal > this.poseAmount ? Math.min(goal, this.poseAmount + step) : Math.max(goal, this.poseAmount - 0.1f);
        this.spinO = this.spin;
        if (pose == POSE_WHIRL) {
            this.spin += 36.0f;
        } else if (this.spin != 0.0f) {
            // auslaufen bis zur nächsten vollen Drehung
            float rest = 360.0f - Mth.positiveModulo(this.spin, 360.0f);
            float step2 = Math.min(rest, 24.0f);
            this.spin += step2;
            if (rest <= 24.0f) {
                this.spin = 0.0f;
                this.spinO = 0.0f;
            }
        }
        if (pose == POSE_STUN) {
            // Sterne kreisen um den Kopf: zwei helle Funken je Tick auf einem Ring, dazu hin und wieder ein Stoß
            double a = this.tickCount * 0.6;
            double top = this.getY() + this.getBbHeight() + 0.15;
            for (int k = 0; k < 2; k++) {
                double b = a + k * Math.PI;
                this.level().addParticle(ParticleTypes.WAX_OFF, this.getX() + Math.cos(b) * 0.75, top, this.getZ() + Math.sin(b) * 0.75, 0.0, 0.0,
                        0.0);
            }
            if (this.random.nextInt(3) == 0) {
                this.level().addParticle(ParticleTypes.CRIT, this.getX() + Math.cos(a) * 0.7, top - 0.05, this.getZ() + Math.sin(a) * 0.7, 0.0,
                        0.02, 0.0);
            }
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        this.core.tick(level);
        if (this.core.current() == null && this.bullPose() != POSE_NONE) {
            this.setBullPose(POSE_NONE);
        }
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        if (this.busy() || this.bullPose() == POSE_WHIRL) {
            return false;
        }
        level.broadcastEntityEvent(this, EVENT_CHOP);
        this.core.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.4f, 0.55f);
        boolean hit = super.doHurtTarget(level, target);
        if (hit && target instanceof LivingEntity living) {
            living.push(0.0, 0.3, 0.0);
        }
        return hit;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == EVENT_CHOP) {
            this.chopAnimation.start(this.tickCount);
        } else {
            super.handleEntityEvent(id);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (this.isStunned() && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            amount *= STUN_FACTOR;
        }
        return super.hurtServer(level, source, amount);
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

    /** Seit 4.0.0 hört man große Wesen weiter: Asterion auf gut 25 Blöcke. */
    @Override
    protected float getSoundVolume() {
        return 1.6f;
    }

    /** Seine eigene Stimme (seit 4.0.3): Schnauben und Stierbrüllen, im Schlaf ein Schnarchen. */
    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.isAwake() ? ModSounds.MINOTAUR.ambient().get() : ModSounds.MINOTAUR_SNORE.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.MINOTAUR.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.MINOTAUR.death().get();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(ModSounds.MINOTAUR.step().get(), 0.6f, 1.0f);
    }

    @Override
    public float getVoicePitch() {
        return 1.0f + (this.random.nextFloat() - 0.5f) * 0.08f;
    }

    @Override
    public void onWake(ServerLevel level, @Nullable LivingEntity cause) {
        this.core.sound(ModSounds.MINOTAUR_ROAR.get(), 2.5f, 1.0f);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, this.getX(), this.getY(0.85), this.getZ(), 8, 0.3, 0.1, 0.3, 0.01);
    }

    /** Er gerät in Rage: Schnauben und roter Dunst, er wird schneller (gleich darauf brüllt er meist). */
    @Override
    public void onEnrage(ServerLevel level) {
        this.core.sound(ModSounds.MINOTAUR_ROAR.get(), 3.0f, 0.85f);
        level.sendParticles(new DustParticleOptions(COLOR, 1.6f), this.getX(), this.getEyeY(), this.getZ(), 30, 0.8, 0.5, 0.8, 0.0);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, this.getX(), this.getEyeY(), this.getZ(), 6, 0.2, 0.1, 0.2, 0.04);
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
        this.setBullPose(POSE_NONE);
    }

    // =====================================================================================
    // Künste
    // =====================================================================================

    /**
     * Stiersturm: scharren (die rote Spur zeigt, wohin), dann geradeaus los. Wen er erwischt, den schleudert er davon; rennt er
     * gegen eine Mauer, steht er betäubt da.
     */
    final class Charge extends MiniSpecial {
        private final IntSet hit = new IntOpenHashSet();
        private Vec3 dir = Vec3.ZERO;
        private int stunnedAt = -1;
        private boolean done;

        Charge() {
            super("charge", CHARGE_WINDUP + CHARGE_RUN + STUN, 6);
        }

        @Override
        public boolean roots() {
            return false;
        }

        @Override
        public boolean ready(LivingEntity target, double distance) {
            MinotaurEntity bull = MinotaurEntity.this;
            return distance > 5.0 && distance < 22.0 && bull.onGround() && Math.abs(target.getY() - bull.getY()) < 2.5 && bull.hasLineOfSight(target);
        }

        @Override
        public void start(ServerLevel level, LivingEntity target) {
            this.hit.clear();
            this.stunnedAt = -1;
            this.done = false;
            this.dir = flat(target.position().subtract(MinotaurEntity.this.position()));
            MinotaurEntity.this.setBullPose(POSE_PAW);
            MinotaurEntity.this.core.sound(ModSounds.MINOTAUR.ambient().get(), 2.2f, 1.0f);
        }

        @Override
        public void tick(ServerLevel level, LivingEntity target, int t) {
            MinotaurEntity bull = MinotaurEntity.this;
            if (this.done) {
                return;                                          // vorbei: er kämpft wieder wie sonst
            }
            if (t < CHARGE_WINDUP) {
                bull.getNavigation().stop();
                if (t < CHARGE_LOCK) {
                    this.dir = flat(target.position().subtract(bull.position()));
                }
                face(bull, this.dir);
                if (t % 4 == 0) {
                    // er scharrt: Staub unter dem Huf, ein Schnauben
                    BlockState ground = level.getBlockState(bull.getBlockPosBelowThatAffectsMyMovement());
                    if (!ground.isAir()) {
                        Vec3 hoof = bull.position().add(this.dir.scale(0.6));
                        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), hoof.x, hoof.y + 0.1, hoof.z, 8, 0.25, 0.05, 0.25,
                                0.1);
                    }
                    if (t % 8 == 0) {
                        bull.core.sound(ModSounds.MINOTAUR.step().get(), 1.2f, 0.9f);
                    }
                }
                if (t == CHARGE_WINDUP - 10) {
                    bull.core.sound(ModSounds.MINOTAUR.hurt().get(), 2.2f, 0.8f);
                    level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, bull.getX() + this.dir.x * 1.2, bull.getEyeY() - 0.3,
                            bull.getZ() + this.dir.z * 1.2, 4, 0.1, 0.05, 0.1, 0.03);
                }
                // die rote Spur: wohin er gleich stürmt (fest ab CHARGE_LOCK, dann dichter) – bis zur Mauer, an der er zerschellt
                if (t % 2 == 0) {
                    boolean locked = t >= CHARGE_LOCK;
                    DustParticleOptions dust = new DustParticleOptions(COLOR, locked ? 2.4f : 1.5f);
                    for (double d = 1.2; d < 18.0; d += locked ? 0.6 : 1.2) {
                        Vec3 p = bull.position().add(this.dir.scale(d));
                        if (blocked(level, p)) {
                            break;
                        }
                        level.sendParticles(dust, p.x, p.y + 0.12, p.z, locked ? 2 : 1, 0.18, 0.0, 0.18, 0.0);
                    }
                }
                return;
            }
            if (t == CHARGE_WINDUP) {
                bull.setBullPose(POSE_CHARGE);
                bull.core.sound(ModSounds.MINOTAUR_ROAR.get(), 2.5f, 1.05f);
            }
            if (this.stunnedAt >= 0) {
                // betäubt: er taumelt, die Sterne kreisen
                bull.getNavigation().stop();
                bull.setDeltaMovement(bull.getDeltaMovement().multiply(0.5, 1.0, 0.5));
                if (t - this.stunnedAt >= STUN) {
                    bull.setBullPose(POSE_NONE);
                    this.done = true;
                }
                return;
            }
            if (t >= CHARGE_WINDUP + CHARGE_RUN) {
                // ins Leere gerannt: er bremst und kämpft weiter
                bull.setBullPose(POSE_NONE);
                this.done = true;
                return;
            }
            bull.getNavigation().stop();
            face(bull, this.dir);
            Vec3 v = bull.getDeltaMovement();
            bull.setDeltaMovement(this.dir.x * CHARGE_SPEED, v.y, this.dir.z * CHARGE_SPEED);
            bull.needsSync = true;
            if (t % 3 == 0) {
                BlockState ground = level.getBlockState(bull.getBlockPosBelowThatAffectsMyMovement());
                if (!ground.isAir()) {
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), bull.getX(), bull.getY() + 0.1, bull.getZ(), 10, 0.5, 0.05,
                            0.5, 0.15);
                }
                bull.core.sound(ModSounds.MINOTAUR.step().get(), 1.6f, 1.0f);
            }
            for (LivingEntity victim : bull.core.foes(bull.getBoundingBox().inflate(0.7, 0.2, 0.7))) {
                if (this.hit.add(victim.getId()) && bull.core.hurt(level, victim, CHARGE_DAMAGE)) {
                    MiniBossCore.knock(victim, bull.position().subtract(this.dir), 1.6, 0.6);
                    bull.core.sound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 2.0f, 0.6f);
                }
            }
            if (t > CHARGE_WINDUP + 2 && bull.horizontalCollision) {
                this.crash(level);
                this.stunnedAt = t;
            }
        }

        /** Gegen die Mauer: es kracht, Steine splittern, er steht betäubt. */
        private void crash(ServerLevel level) {
            MinotaurEntity bull = MinotaurEntity.this;
            bull.setBullPose(POSE_STUN);
            bull.setDeltaMovement(this.dir.scale(-0.25).add(0.0, 0.2, 0.0));
            bull.needsSync = true;
            Vec3 front = bull.position().add(this.dir.scale(bull.getBbWidth() * 0.5 + 0.3)).add(0.0, 1.4, 0.0);
            BlockState wall = level.getBlockState(BlockPos.containing(front));
            if (!wall.isAir()) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, wall), front.x, front.y, front.z, 40, 0.4, 0.6, 0.4, 0.2);
            }
            level.sendParticles(ParticleTypes.CRIT, front.x, front.y + 0.6, front.z, 20, 0.4, 0.4, 0.4, 0.3);
            bull.core.sound(SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 2.2f, 0.5f);
            bull.core.sound(SoundEvents.ANVIL_LAND, 1.2f, 0.6f);
            bull.core.sound(ModSounds.MINOTAUR.hurt().get(), 2.0f, 0.75f);
        }

        @Override
        public void stop(ServerLevel level) {
            if (MinotaurEntity.this.bullPose() == POSE_PAW || MinotaurEntity.this.bullPose() == POSE_CHARGE
                    || MinotaurEntity.this.bullPose() == POSE_STUN) {
                MinotaurEntity.this.setBullPose(POSE_NONE);
            }
        }

        @Override
        public int recharge(RandomSource random) {
            return 120 + random.nextInt(50);
        }
    }

    /** Labryswirbel: die Doppelaxt hoch, dann wirbelt er sie um sich und stapft dabei auf sein Ziel zu. */
    final class Whirl extends MiniSpecial {
        private final IntSet hit = new IntOpenHashSet();

        Whirl() {
            super("whirl", WHIRL_WINDUP + WHIRL_TIME + 10, 4);
        }

        @Override
        public boolean roots() {
            return false;
        }

        @Override
        public boolean ready(LivingEntity target, double distance) {
            return distance < 5.0;
        }

        @Override
        public void start(ServerLevel level, LivingEntity target) {
            MinotaurEntity.this.setBullPose(POSE_RAISE);
            MinotaurEntity.this.core.sound(ModSounds.MINOTAUR.hurt().get(), 2.0f, 0.9f);
        }

        @Override
        public void tick(ServerLevel level, LivingEntity target, int t) {
            MinotaurEntity bull = MinotaurEntity.this;
            if (t < WHIRL_WINDUP) {
                bull.getNavigation().stop();
                bull.getLookControl().setLookAt(target, 30.0f, 30.0f);
                return;
            }
            if (t == WHIRL_WINDUP) {
                bull.setBullPose(POSE_WHIRL);
            }
            if (t >= WHIRL_WINDUP + WHIRL_TIME) {
                // danach ist ihm kurz schwindlig
                bull.setBullPose(POSE_NONE);
                bull.getNavigation().stop();
                if (t == WHIRL_WINDUP + WHIRL_TIME) {
                    level.sendParticles(ParticleTypes.CRIT, bull.getX(), bull.getY(1.05), bull.getZ(), 10, 0.5, 0.1, 0.5, 0.05);
                }
                return;
            }
            if (t % 10 == 0) {
                bull.getNavigation().moveTo(target, 0.7);
            }
            if ((t - WHIRL_WINDUP) % 8 == 0) {
                this.hit.clear();
                bull.core.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.8f, 0.55f);
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, bull.getX(), bull.getY(0.5), bull.getZ(), 3, WHIRL_RADIUS * 0.4, 0.2, WHIRL_RADIUS * 0.4,
                        0.0);
            }
            for (LivingEntity victim : bull.core.foesAround(bull.position(), WHIRL_RADIUS, 0.5, 3.5)) {
                if (this.hit.add(victim.getId()) && bull.core.hurt(level, victim, WHIRL_DAMAGE)) {
                    MiniBossCore.knock(victim, bull.position(), 0.9, 0.3);
                }
            }
        }

        @Override
        public void stop(ServerLevel level) {
            MinotaurEntity.this.setBullPose(POSE_NONE);
        }

        @Override
        public int recharge(RandomSource random) {
            return 130 + random.nextInt(50);
        }
    }

    /** Hufschlag: ein Warnkreis, er reißt den Huf hoch und stampft – ein Bebenring läuft über den Boden (darüber springen!). */
    final class Stomp extends MiniSpecial {
        Stomp() {
            super("stomp", STOMP_WINDUP + 16, 4);
        }

        @Override
        public boolean ready(LivingEntity target, double distance) {
            return distance < STOMP_RADIUS && MinotaurEntity.this.onGround();
        }

        @Override
        public void start(ServerLevel level, LivingEntity target) {
            MinotaurEntity bull = MinotaurEntity.this;
            bull.setBullPose(POSE_REAR);
            SpellFxEntity.create(level, SpellFxEntity.Kind.CIRCLE, bull.position().add(0.0, 0.03, 0.0), null, COLOR, STOMP_WINDUP, (float) STOMP_RADIUS)
                    .spawn();
            bull.core.sound(ModSounds.MINOTAUR.ambient().get(), 2.0f, 0.9f);
        }

        @Override
        public void tick(ServerLevel level, LivingEntity target, int t) {
            MinotaurEntity bull = MinotaurEntity.this;
            bull.getLookControl().setLookAt(target, 30.0f, 30.0f);
            if (t == STOMP_WINDUP - 3) {
                bull.setBullPose(POSE_SLAM);
            }
            if (t != STOMP_WINDUP) {
                return;
            }
            Vec3 c = bull.position();
            SpellFxEntity.create(level, SpellFxEntity.Kind.SHOCKWAVE, c.add(0.0, 0.05, 0.0), null, COLOR, 14, 1.0f).param(0.45f).spawn();
            BlockState ground = level.getBlockState(bull.getBlockPosBelowThatAffectsMyMovement());
            if (!ground.isAir()) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), c.x, c.y + 0.2, c.z, 80, STOMP_RADIUS * 0.45, 0.2,
                        STOMP_RADIUS * 0.45, 0.25);
            }
            bull.core.sound(SoundEvents.GENERIC_EXPLODE.value(), 1.6f, 0.5f);
            bull.core.sound(ModSounds.MINOTAUR.step().get(), 2.5f, 0.75f);
            // nur wer am Boden steht (wer springt, bleibt verschont)
            for (LivingEntity victim : bull.core.foesAround(c, STOMP_RADIUS, 1.0, 1.0)) {
                if (!victim.onGround()) {
                    continue;
                }
                if (bull.core.hurt(level, victim, STOMP_DAMAGE)) {
                    MiniBossCore.knock(victim, c, 0.6, 0.6);
                    victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1), bull);
                }
            }
        }

        @Override
        public void stop(ServerLevel level) {
            MinotaurEntity.this.setBullPose(POSE_NONE);
        }

        @Override
        public int recharge(RandomSource random) {
            return 100 + random.nextInt(40);
        }
    }

    /** Gebrüll (nur in Rage): Kopf in den Nacken – wer nahe steht, wird langsam und schwach und weicht zurück. */
    final class Roar extends MiniSpecial {
        static final int SHOUT = 10;

        Roar() {
            super("roar", ROAR_TIME, 5);
        }

        @Override
        public boolean enragedOnly() {
            return true;
        }

        @Override
        public boolean ready(LivingEntity target, double distance) {
            return distance < 12.0;
        }

        @Override
        public void start(ServerLevel level, LivingEntity target) {
            MinotaurEntity.this.setBullPose(POSE_ROAR);
            MinotaurEntity.this.core.sound(ModSounds.MINOTAUR.ambient().get(), 2.2f, 0.95f);
        }

        @Override
        public void tick(ServerLevel level, LivingEntity target, int t) {
            MinotaurEntity bull = MinotaurEntity.this;
            if (t != SHOUT) {
                return;
            }
            bull.core.sound(ModSounds.MINOTAUR_ROAR.get(), 3.0f, 0.85f);
            Vec3 c = bull.position();
            SpellFxEntity.create(level, SpellFxEntity.Kind.ECHO, c.add(0.0, 0.1, 0.0), null, COLOR, 18, 1.2f).param(0.55f).spawn();
            level.sendParticles(new DustParticleOptions(COLOR, 1.6f), bull.getX(), bull.getEyeY(), bull.getZ(), 30, 0.8, 0.5, 0.8, 0.0);
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, bull.getX(), bull.getEyeY(), bull.getZ(), 6, 0.2, 0.1, 0.2, 0.04);
            for (LivingEntity victim : bull.core.foesAround(c, 10.0, 2.0, 4.0)) {
                victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 1), bull);
                victim.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0), bull);
                MiniBossCore.knock(victim, c, 0.45, 0.12);
            }
        }

        @Override
        public void stop(ServerLevel level) {
            MinotaurEntity.this.setBullPose(POSE_NONE);
        }

        @Override
        public int recharge(RandomSource random) {
            return 220 + random.nextInt(60);
        }
    }

    /** Steht dort eine Mauer (in Hüft- oder Kopfhöhe), gegen die er rennen würde? */
    private static boolean blocked(ServerLevel level, Vec3 p) {
        for (double h : new double[] {0.6, 1.8}) {
            BlockPos pos = BlockPos.containing(p.x, p.y + h, p.z);
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && level.getBlockState(pos).isSolid()) {
                return true;
            }
        }
        return false;
    }

    /** Waagerecht und auf Länge 1 (oder in Blickrichtung, wenn das Ziel genau über oder unter ihm steht). */
    private Vec3 flat(Vec3 v) {
        Vec3 h = new Vec3(v.x, 0.0, v.z);
        return h.lengthSqr() < 1.0e-4 ? Vec3.directionFromRotation(0.0f, this.getYRot()) : h.normalize();
    }

    /** Dreht ihn ganz in diese Richtung (Körper, Kopf, Blick). */
    private static void face(MinotaurEntity bull, Vec3 dir) {
        float yaw = (float) (Mth.atan2(dir.z, dir.x) * Mth.RAD_TO_DEG) - 90.0f;
        bull.setYRot(yaw);
        bull.setYHeadRot(yaw);
        bull.setYBodyRot(yaw);
    }
}
