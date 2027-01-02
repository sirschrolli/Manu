package io.github.sirschrolli.kingdomsatwar.entity.miniboss;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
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
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Polyphem, der Zyklop (3.5.1): ein einäugiger Riese, der auf einer einsamen Insel im Meer haust
 * ({@link io.github.sirschrolli.kingdomsatwar.worldgen.site.CyclopsIsle}). In seiner Höhle sitzt er bei seiner Herde am Feuer und
 * schläft, die Keule neben sich. Geweckt kämpft er mit der Keule und mit Felsen:
 * <ul>
 *     <li><b>Felswurf</b> – er reißt einen Brocken aus dem Boden, stemmt ihn mit der Linken hoch und schleudert ihn im Bogen;</li>
 *     <li><b>Keulenschlag</b> – er holt weit über den Kopf aus (ein Warnkreis zeigt, wo die Keule fällt) und schmettert sie in den
 *     Boden, dass Risse laufen;</li>
 *     <li><b>Zupacken</b> – er greift sich, wer ihm zu nahe kommt, hebt ihn vor sein Auge, drückt zu und schleudert ihn fort;</li>
 *     <li><b>Felsregen</b> (nur in Rage) – er stampft und hämmert auf den Boden, und rings um sein Ziel stürzen Felsen herab (ihre
 *     Schatten zeigen, wo).</li>
 * </ul>
 * <b>Sein Auge</b> ist seine Schwäche: Ein Pfeil, ein Dreizack oder ein Schneeball von vorn ins Auge, ein Hieb ins Gesicht (von einem
 * Felsen herab oder aus seiner Faust) – und er ist {@link #BLIND_TICKS geblendet}: Er lässt fallen, was er hält, presst die Hand aufs
 * Auge, taumelt brüllend umher und schlägt blind um sich. Solange er nichts sieht, trifft ihn jeder Schlag doppelt. Danach ist er
 * eine Weile auf der Hut. Er ist ein Mini-Boss (eigene Bossleiste, Rage, Heimkehr), aber nicht in {@code c:bosses}.
 */
public class CyclopsEntity extends Monster implements MiniBoss {
    public static final float MAX_HEALTH = 240.0f;
    public static final float BOULDER_DAMAGE = 12.0f;
    /** So lange stemmt er den Brocken, ehe er ihn wirft. */
    public static final int LIFT = 24;
    public static final float SMASH_DAMAGE = 13.0f;
    public static final int SMASH_WINDUP = 20;
    /** Wo die Keule aufschlägt (vor ihm) und wie weit der Schlag dort reicht. */
    public static final double SMASH_AHEAD = 3.2;
    public static final double SMASH_RADIUS = 2.2;
    public static final float GRAB_DAMAGE = 5.0f;
    /** Zupacken: bei {@link #GRAB_CATCH} greift er zu, hält bis {@link #GRAB_THROW} und wirft dann. */
    public static final int GRAB_CATCH = 10;
    public static final int GRAB_THROW = 56;
    public static final float ROCK_DAMAGE = 7.0f;
    /** So lange ist er geblendet, und so lange danach (zusätzlich) lässt er sich nicht noch einmal blenden. */
    public static final int BLIND_TICKS = 140;
    public static final int BLIND_GUARD = 300;
    /** So viel mehr Schaden nimmt er, solange er nichts sieht. */
    public static final float BLIND_FACTOR = 2.0f;
    /** Bernstein – die Farbe seines Auges (Warnkreise, Bossleiste). */
    public static final int COLOR = 0xF0B040;
    /** Haltung (für das Aussehen): nichts, Brocken stemmen, Wurf, Keule über dem Kopf, Zugreifen, Halten, Stampfen. */
    public static final byte POSE_NONE = 0, POSE_LIFT = 1, POSE_THROW = 2, POSE_SMASH = 3, POSE_GRAB = 4, POSE_HOLD = 5, POSE_STOMP = 6;
    public static final byte EVENT_SWING = 124;
    public static final byte EVENT_SMASH = 125;
    private static final EntityDataAccessor<Boolean> DATA_AWAKE = SynchedEntityData.defineId(CyclopsEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ENRAGED = SynchedEntityData.defineId(CyclopsEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_BLIND = SynchedEntityData.defineId(CyclopsEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Byte> DATA_POSE = SynchedEntityData.defineId(CyclopsEntity.class, EntityDataSerializers.BYTE);

    private final MiniBossCore core;
    /** Ein Hieb mit der Keule, und der Schlag in den Boden (für das Aussehen). */
    public final AnimationState swingAnimation = new AnimationState();
    public final AnimationState smashAnimation = new AnimationState();
    /** Im Client: Haltung (eingenommen 0..1), wie weit die Hand auf dem Auge liegt, wie weit das Lid zu ist, und wie weit er sitzt. */
    private float poseAmount;
    private float poseAmountO;
    private byte lastPose;
    private float blindAmount;
    private float blindAmountO;
    private float lid;
    private float lidO;
    private int blink;
    private float sit = 1.0f;
    private float sitO = 1.0f;
    /** Auf dem Server: wie lange er noch nichts sieht, wie lange er auf der Hut ist, wen er gerade in der Faust hält. */
    private int blindTicks;
    private int guard;
    private @Nullable UUID held;
    private int stumble;

    public CyclopsEntity(EntityType<? extends CyclopsEntity> type, Level level) {
        super(type, level);
        this.xpReward = 120;
        this.setPersistenceRequired();
        this.core = new MiniBossCore(this, BossEvent.BossBarColor.YELLOW)
                .special(new Boulder())
                .special(new Smash())
                .special(new Grab())
                .special(new Rockfall());
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ARMOR, 6.0)
                .add(Attributes.ARMOR_TOUGHNESS, 2.0)
                .add(Attributes.ATTACK_DAMAGE, 12.0)
                .add(Attributes.ATTACK_KNOCKBACK, 1.6)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.9)
                .add(Attributes.STEP_HEIGHT, 1.5)
                .add(Attributes.SAFE_FALL_DISTANCE, 6.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true) {
            @Override
            public boolean canUse() {
                return CyclopsEntity.this.canFight() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return CyclopsEntity.this.canFight() && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0f) {
            @Override
            public boolean canUse() {
                return CyclopsEntity.this.isAwake() && !CyclopsEntity.this.isBlind() && super.canUse();
            }
        });
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this) {
            @Override
            public boolean canUse() {
                return CyclopsEntity.this.isAwake() && !CyclopsEntity.this.isBlind() && super.canUse();
            }
        });
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true) {
            @Override
            public boolean canUse() {
                return CyclopsEntity.this.isAwake() && super.canUse();
            }
        });
    }

    /** Kann er gerade mit der Keule zuschlagen (wach, sehend, ohne besonderen Angriff)? */
    boolean canFight() {
        return this.isAwake() && !this.isBlind() && this.core.current() == null;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_AWAKE, false);
        builder.define(DATA_ENRAGED, false);
        builder.define(DATA_BLIND, false);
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

    /** Ist er geblendet (auch auf dem Client bekannt)? */
    public boolean isBlind() {
        return this.entityData.get(DATA_BLIND);
    }

    public byte cyclopsPose() {
        return this.entityData.get(DATA_POSE);
    }

    void setCyclopsPose(byte pose) {
        this.entityData.set(DATA_POSE, pose);
    }

    /** Nur im Bild, für Schrollis Abbild aus Licht (seit 2.0): 0 er steht, 1 er stampft, 2 er hebt die Keule, 3 er schlägt zu. */
    public void mime(int act) {
        this.entityData.set(DATA_AWAKE, true);
        this.entityData.set(DATA_POSE, act == 0 ? POSE_NONE : act == 1 ? POSE_STOMP : act == 2 ? POSE_LIFT : POSE_SMASH);
    }

    /** Im Client: die Haltung, die gerade eingenommen wird oder abklingt. */
    public byte shownPose() {
        return this.lastPose;
    }

    public float poseAmount(float partialTick) {
        return Mth.lerp(partialTick, this.poseAmountO, this.poseAmount);
    }

    /** Im Client: wie weit die Hand auf dem Auge liegt (geblendet). */
    public float blindAmount(float partialTick) {
        return Mth.lerp(partialTick, this.blindAmountO, this.blindAmount);
    }

    /** Im Client: wie weit das Lid geschlossen ist (Schlaf, Blendung, Blinzeln). */
    public float lidAmount(float partialTick) {
        return Mth.lerp(partialTick, this.lidO, this.lid);
    }

    /** Im Client: wie weit er sitzt (im Schlaf an die Höhlenwand gelehnt; beim Erwachen steht er auf). */
    public float sitAmount(float partialTick) {
        return Mth.lerp(partialTick, this.sitO, this.sit);
    }

    /** Wer gerade in seiner Faust steckt (nur auf dem Server). */
    public @Nullable LivingEntity heldVictim() {
        return this.held != null && this.level() instanceof ServerLevel level && level.getEntity(this.held) instanceof LivingEntity e && e.isAlive()
                ? e : null;
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData data) {
        this.setCanPickUpLoot(false);
        return data;
    }

    // =====================================================================================
    // Lage am Leib (für Wurf, Griff und Auge)
    // =====================================================================================

    private Vec3 forward() {
        float yaw = this.yBodyRot * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(yaw), 0.0, Mth.cos(yaw));
    }

    /** Seine linke Seite (waagerecht). */
    private Vec3 left() {
        float yaw = this.yBodyRot * Mth.DEG_TO_RAD;
        return new Vec3(Mth.cos(yaw), 0.0, Mth.sin(yaw));
    }

    /** Sein Auge (mitten in der Stirn, vorn am Kopf). */
    public Vec3 eyePoint() {
        return this.position().add(this.forward().scale(0.8)).add(0.0, 3.38, 0.0);
    }

    /** Wo er den Brocken hält: in der hoch erhobenen Linken (der Boden des Brockens). */
    Vec3 boulderHold() {
        return this.position().add(this.left().scale(0.62)).add(this.forward().scale(0.1)).add(0.0, 4.25, 0.0);
    }

    /** Wo er hält, wen er gepackt hat: vor seinem Auge (die Augen des Opfers auf der Höhe seines Auges). */
    Vec3 holdPoint(LivingEntity victim) {
        return this.position().add(this.forward().scale(1.9)).add(this.left().scale(0.12)).add(0.0, 3.38 - victim.getEyeHeight(), 0.0);
    }

    /** Mit der Keule reicht er weiter als andere. */
    @Override
    public boolean isWithinMeleeAttackRange(LivingEntity target) {
        return this.getAttackBoundingBox(1.7).intersects(target.getHitbox());
    }

    // =====================================================================================
    // Ablauf
    // =====================================================================================

    @Override
    public void aiStep() {
        super.aiStep();
        if (!this.level().isClientSide()) {
            return;
        }
        byte pose = this.cyclopsPose();
        this.poseAmountO = this.poseAmount;
        if (pose != POSE_NONE && pose != this.lastPose) {
            this.lastPose = pose;
            this.poseAmountO = this.poseAmount = pose == POSE_THROW || pose == POSE_HOLD ? this.poseAmount : Math.min(this.poseAmount, 0.3f);
        }
        float goal = pose == POSE_NONE ? 0.0f : 1.0f;
        float step = pose == POSE_THROW ? 0.5f : pose == POSE_GRAB ? 0.22f : 0.14f;
        this.poseAmount = goal > this.poseAmount ? Math.min(goal, this.poseAmount + step) : Math.max(goal, this.poseAmount - 0.12f);
        boolean blind = this.isBlind();
        this.blindAmountO = this.blindAmount;
        this.blindAmount = blind ? Math.min(1.0f, this.blindAmount + 0.25f) : Math.max(0.0f, this.blindAmount - 0.08f);
        this.sitO = this.sit;
        this.sit = this.isAwake() ? Math.max(0.0f, this.sit - 0.05f) : Math.min(1.0f, this.sit + 0.05f);
        // das Lid: zu im Schlaf und geblendet, sonst blinzelt er hin und wieder
        this.lidO = this.lid;
        if (this.blink > 0) {
            this.blink--;
        } else if (this.random.nextInt(90) == 0) {
            this.blink = 5;
        }
        float lidGoal = !this.isAwake() || blind ? 1.0f : this.blink > 0 ? 1.0f : 0.0f;
        this.lid = lidGoal > this.lid ? Math.min(lidGoal, this.lid + 0.45f) : Math.max(lidGoal, this.lid - 0.3f);
        if (blind && this.random.nextInt(3) == 0) {
            // Tränen aus dem geschlossenen Auge
            Vec3 eye = this.eyePoint().add(this.forward().scale(0.1));
            this.level().addParticle(ParticleTypes.FALLING_WATER, eye.x + (this.random.nextDouble() - 0.5) * 0.4, eye.y - 0.2,
                    eye.z + (this.random.nextDouble() - 0.5) * 0.4, 0.0, 0.0, 0.0);
        }
        if (!this.isAwake() && this.random.nextInt(40) == 0) {
            // im Schlaf: ein Hauch über dem Bart
            Vec3 mouth = this.position().add(this.forward().scale(0.9)).add(0.0, 1.9, 0.0);
            this.level().addParticle(ParticleTypes.CLOUD, mouth.x, mouth.y, mouth.z, 0.0, 0.02, 0.0);
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.guard > 0) {
            this.guard--;
        }
        if (this.blindTicks > 0) {
            this.tickBlind(level);
        }
        this.core.tick(level);
        if (this.core.current() == null && this.cyclopsPose() != POSE_NONE) {
            this.setCyclopsPose(POSE_NONE);
        }
    }

    // =====================================================================================
    // Das Auge
    // =====================================================================================

    /** Wird er davon ins Auge getroffen? Ein Geschoss, das vorn in Augenhöhe einschlägt, oder ein Hieb von dort, wo sein Auge ist. */
    boolean hitsEye(DamageSource source) {
        Vec3 eye = this.eyePoint();
        Vec3 forward = this.forward();
        if (source.getDirectEntity() instanceof Projectile shot) {
            Vec3 from = shot.position();
            Vec3 to = from.add(shot.getDeltaMovement());
            Vec3 at = this.getBoundingBox().inflate(0.3).clip(from, to).orElse(from);
            Vec3 rel = at.subtract(this.position());
            boolean front = rel.x * forward.x + rel.z * forward.z > 0.25;
            boolean towards = shot.getDeltaMovement().dot(forward) < 0.0;
            return front && towards && Math.abs(at.y - eye.y) < 0.6;
        }
        if (source.getEntity() instanceof LivingEntity attacker && source.getDirectEntity() == attacker) {
            if (this.held != null && this.held.equals(attacker.getUUID())) {
                return true;                                    // aus seiner Faust heraus mitten ins Auge
            }
            Vec3 rel = attacker.position().subtract(this.position());
            boolean front = rel.x * forward.x + rel.z * forward.z > 0.6;
            return front && Math.abs(attacker.getEyeY() - eye.y) < 0.9;
        }
        return false;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean eye = this.isAwake() && !this.isBlind() && this.guard <= 0 && this.hitsEye(source);
        if (this.isBlind()) {
            amount *= BLIND_FACTOR;
        }
        boolean hurt = super.hurtServer(level, source, amount);
        if (eye && this.isAlive()) {
            this.blind(level, source.getEntity());
        }
        return hurt;
    }

    /** Geblendet: er lässt fallen, was er hält, bricht ab, was er tut, und brüllt. */
    public void blind(ServerLevel level, @Nullable Entity cause) {
        this.blindTicks = BLIND_TICKS;
        this.guard = BLIND_TICKS + BLIND_GUARD;
        this.entityData.set(DATA_BLIND, true);
        this.release(false);
        this.core.interrupt(level);
        this.setCyclopsPose(POSE_NONE);
        this.getNavigation().stop();
        this.stumble = 8;
        this.core.sound(ModSounds.CYCLOPS_BLIND.get(), 3.0f, 1.0f);
        Vec3 eye = this.eyePoint();
        level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, eye.x, eye.y, eye.z, 6, 0.2, 0.2, 0.2, 0.1);
        level.sendParticles(ParticleTypes.SPLASH, eye.x, eye.y, eye.z, 12, 0.25, 0.15, 0.25, 0.1);
        if (cause instanceof ServerPlayer player) {
            Achievements.grant(player, "adventure/nobody");
        }
    }

    /** Blind: er taumelt umher, schlägt um sich und brüllt; danach sieht er wieder (und ist eine Weile auf der Hut). */
    private void tickBlind(ServerLevel level) {
        this.core.hold(5);
        if (--this.blindTicks <= 0) {
            this.entityData.set(DATA_BLIND, false);
            this.core.sound(ModSounds.CYCLOPS_ROAR.get(), 2.5f, 1.1f);
            return;
        }
        if (--this.stumble <= 0) {
            this.stumble = 20 + this.random.nextInt(16);
            BlockPos home = this.core.home();
            double a = this.random.nextDouble() * Math.PI * 2.0;
            double r = 2.5 + this.random.nextDouble() * 3.0;
            double x = this.getX() + Math.cos(a) * r;
            double z = this.getZ() + Math.sin(a) * r;
            if (home != null && home.distToCenterSqr(x, home.getY(), z) > 14 * 14) {
                x = home.getX() + 0.5 + (this.random.nextDouble() - 0.5) * 6.0;
                z = home.getZ() + 0.5 + (this.random.nextDouble() - 0.5) * 6.0;
            }
            this.getNavigation().moveTo(x, this.getY(), z, 0.7);
        }
        if (this.blindTicks % 32 == 16) {
            this.flail(level);
        }
        if (this.blindTicks % 45 == 20) {
            this.core.sound(ModSounds.CYCLOPS_HURT.get(), 2.2f, 0.8f + this.random.nextFloat() * 0.2f);
        }
    }

    /** Blind schlägt er mit der Keule um sich: wer vor ihm steht, wird getroffen. */
    private void flail(ServerLevel level) {
        level.broadcastEntityEvent(this, EVENT_SWING);
        this.core.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.6f, 0.5f);
        Vec3 c = this.position().add(this.forward().scale(1.6));
        for (LivingEntity victim : this.core.foesAround(c, 2.0, 0.5, 3.0)) {
            if (this.core.hurt(level, victim, (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.8f)) {
                MiniBossCore.knock(victim, this.position(), 1.0, 0.35);
            }
        }
    }

    // =====================================================================================
    // Nahkampf, Griff
    // =====================================================================================

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        if (!this.canFight()) {
            return false;
        }
        level.broadcastEntityEvent(this, EVENT_SWING);
        this.core.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.4f, 0.55f);
        boolean hit = super.doHurtTarget(level, target);
        if (hit && target instanceof LivingEntity victim) {
            MiniBossCore.knock(victim, this.position(), 0.9, 0.35);
        }
        return hit;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == EVENT_SWING) {
            this.swingAnimation.start(this.tickCount);
        } else if (id == EVENT_SMASH) {
            this.smashAnimation.start(this.tickCount);
        } else {
            super.handleEntityEvent(id);
        }
    }

    /** Lässt los, wen er hält ({@code fling}: fortschleudern, sonst fallen lassen). */
    void release(boolean fling) {
        LivingEntity victim = this.heldVictim();
        this.held = null;
        if (victim == null) {
            return;
        }
        if (fling) {
            Vec3 away = this.forward().yRot((this.random.nextBoolean() ? 1.0f : -1.0f) * 0.7f).scale(1.35);
            victim.setDeltaMovement(away.x, 0.75, away.z);
        } else {
            victim.setDeltaMovement(0.0, 0.0, 0.0);
        }
        victim.fallDistance = 0.0f;
        victim.needsSync = true;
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
        this.release(false);
        super.die(source);
        if (this.level() instanceof ServerLevel level) {
            this.core.gone(level);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (this.level() instanceof ServerLevel level) {
            this.release(false);
            this.core.gone(level);
        }
        super.remove(reason);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        this.core.save(output);
        output.putInt("Guard", this.guard);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.core.load(input);
        this.guard = input.getIntOr("Guard", 0);
    }

    // =====================================================================================
    // Klänge
    // =====================================================================================

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.isAwake() ? ModSounds.CYCLOPS_AMBIENT.get() : ModSounds.CYCLOPS_SNORE.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return this.isAwake() ? 160 : 70;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.CYCLOPS_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.CYCLOPS_DEATH.get();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(ModSounds.CYCLOPS_STEP.get(), 0.9f, 1.0f);
    }

    @Override
    protected float getSoundVolume() {
        return 2.0f;
    }

    @Override
    public float getVoicePitch() {
        return 1.0f + (this.random.nextFloat() - 0.5f) * 0.08f;
    }

    /** Er erwacht: er reißt das Auge auf, stemmt sich hoch und brüllt, dass es über die Insel hallt. */
    @Override
    public void onWake(ServerLevel level, @Nullable LivingEntity cause) {
        this.core.sound(ModSounds.CYCLOPS_ROAR.get(), 3.0f, 1.0f);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, this.getX(), this.getY(0.1), this.getZ(), 8, 0.6, 0.1, 0.6, 0.01);
    }

    @Override
    public void onEnrage(ServerLevel level) {
        this.core.sound(ModSounds.CYCLOPS_ROAR.get(), 3.0f, 0.85f);
        level.sendParticles(ParticleTypes.ANGRY_VILLAGER, this.getX(), this.getY(0.95), this.getZ(), 6, 0.6, 0.3, 0.6, 0.0);
        var speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.setBaseValue(0.29);
        }
    }

    @Override
    public void onSleep(ServerLevel level) {
        var speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.setBaseValue(0.25);
        }
        this.release(false);
        this.blindTicks = 0;
        this.guard = 0;
        this.entityData.set(DATA_BLIND, false);
        this.setCyclopsPose(POSE_NONE);
    }

    /** Welcher Block als Brocken aus dem Boden gerissen wird: Stein bleibt Stein, sonst bemooster Bruchstein. */
    BlockState rockFrom(ServerLevel level) {
        BlockState floor = level.getBlockState(this.blockPosition().below());
        if (floor.is(BlockTags.BASE_STONE_OVERWORLD) || floor.is(Blocks.COBBLESTONE) || floor.is(Blocks.MOSSY_COBBLESTONE)) {
            return floor.getBlock().defaultBlockState();
        }
        return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
    }

    /** Staub, wo die Keule oder die Faust aufschlägt. */
    static void dust(ServerLevel level, Vec3 at, int count) {
        BlockState ground = level.getBlockState(BlockPos.containing(at).below());
        if (!ground.isAir()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, at.y + 0.2, at.z, count * 10, 1.0, 0.15, 1.0, 0.2);
        }
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y + 0.2, at.z, count, 0.8, 0.1, 0.8, 0.01);
    }

    // =====================================================================================
    // Künste
    // =====================================================================================

    /** Felswurf: einen Brocken aus dem Boden reißen, mit der Linken hochstemmen und schleudern. */
    final class Boulder extends MiniSpecial {
        private @Nullable TrollBoulderEntity rock;

        Boulder() {
            super("boulder", LIFT + 12, 5);
        }

        @Override
        public boolean ready(LivingEntity target, double distance) {
            return distance > 5.0 && distance < 26.0 && CyclopsEntity.this.hasLineOfSight(target);
        }

        @Override
        public void start(ServerLevel level, LivingEntity target) {
            CyclopsEntity cyclops = CyclopsEntity.this;
            cyclops.setCyclopsPose(POSE_LIFT);
            BlockState block = cyclops.rockFrom(level);
            this.rock = new TrollBoulderEntity(level, cyclops, block);
            this.rock.setDamage(BOULDER_DAMAGE);
            this.rock.setSplit(cyclops.isEnraged());
            level.addFreshEntity(this.rock);
            Vec3 at = cyclops.position().add(cyclops.left().scale(0.8));
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, block), at.x, at.y + 0.2, at.z, 40, 0.6, 0.2, 0.6, 0.2);
            cyclops.core.sound(SoundEvents.STONE_BREAK, 2.0f, 0.5f);
            cyclops.core.sound(ModSounds.CYCLOPS_THROW.get(), 1.6f, 0.8f);
        }

        @Override
        public void tick(ServerLevel level, LivingEntity target, int t) {
            CyclopsEntity cyclops = CyclopsEntity.this;
            cyclops.getLookControl().setLookAt(target, 30.0f, 30.0f);
            cyclops.setYBodyRot(cyclops.getYHeadRot());
            if (t == LIFT) {
                cyclops.setCyclopsPose(POSE_THROW);
            }
            if (t == LIFT && this.rock != null && this.rock.isAlive()) {
                // dorthin, wo das Ziel gleich sein wird
                Vec3 aim = target.position().add(target.getDeltaMovement().multiply(8.0, 0.0, 8.0));
                this.rock.lob(aim, 1.2);
                cyclops.core.sound(ModSounds.CYCLOPS_THROW.get(), 2.2f, 1.0f);
                cyclops.core.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 2.0f, 0.4f);
                this.rock = null;
            }
        }

        @Override
        public void stop(ServerLevel level) {
            if (this.rock != null && this.rock.isAlive() && this.rock.isHeld()) {
                this.rock.shatter(level);
            }
            this.rock = null;
        }

        @Override
        public int recharge(RandomSource random) {
            return 90 + random.nextInt(40);
        }
    }

    /** Keulenschlag: weit über den Kopf ausholen (ein Warnkreis zeigt, wo die Keule fällt), dann in den Boden schmettern. */
    final class Smash extends MiniSpecial {
        private Vec3 impact = Vec3.ZERO;
        private float yaw;

        Smash() {
            super("smash", SMASH_WINDUP + 16, 5);
        }

        @Override
        public boolean ready(LivingEntity target, double distance) {
            return distance < SMASH_AHEAD + SMASH_RADIUS + 0.5;
        }

        @Override
        public void start(ServerLevel level, LivingEntity target) {
            CyclopsEntity cyclops = CyclopsEntity.this;
            cyclops.setCyclopsPose(POSE_SMASH);
            // er dreht sich zum Ziel – dann steht fest, wohin die Keule fällt (wer zur Seite springt, entkommt)
            this.yaw = (float) (Mth.atan2(target.getZ() - cyclops.getZ(), target.getX() - cyclops.getX()) * Mth.RAD_TO_DEG) - 90.0f;
            cyclops.setYRot(this.yaw);
            cyclops.setYBodyRot(this.yaw);
            cyclops.setYHeadRot(this.yaw);
            Vec3 dir = Vec3.directionFromRotation(0.0f, this.yaw);
            this.impact = cyclops.position().add(dir.scale(SMASH_AHEAD));
            SpellFxEntity.create(level, SpellFxEntity.Kind.CIRCLE, this.impact.add(0.0, 0.03, 0.0), null, COLOR, SMASH_WINDUP, (float) SMASH_RADIUS)
                    .spawn();
            cyclops.core.sound(ModSounds.CYCLOPS_THROW.get(), 1.8f, 0.7f);
        }

        @Override
        public void tick(ServerLevel level, LivingEntity target, int t) {
            CyclopsEntity cyclops = CyclopsEntity.this;
            cyclops.setYBodyRot(this.yaw);
            cyclops.setYHeadRot(this.yaw);
            if (t == SMASH_WINDUP - 6) {
                // die Keule fällt in 0,3 s (siehe CyclopsRenderer) – genau mit dem Ende des Warnkreises
                level.broadcastEntityEvent(cyclops, EVENT_SMASH);
            }
            if (t != SMASH_WINDUP) {
                return;
            }
            Vec3 c = this.impact;
            SpellFxEntity.create(level, SpellFxEntity.Kind.SHOCKWAVE, c.add(0.0, 0.05, 0.0), null, COLOR, 12, 0.8f).param(0.35f).spawn();
            for (int i = -1; i <= 1; i++) {
                Vec3 dir = Vec3.directionFromRotation(0.0f, this.yaw + i * 32.0f);
                SpellFxEntity.create(level, SpellFxEntity.Kind.FISSURE, c.add(dir.scale(0.8)).add(0.0, 0.03, 0.0), null, 0xC08A40, 30, 0.6f)
                        .param(0.0f).end(c.add(dir.scale(4.5))).spawn();
            }
            cyclops.core.sound(ModSounds.TROLL_SMASH.get(), 2.6f, 0.55f);
            cyclops.core.sound(SoundEvents.GENERIC_EXPLODE.value(), 1.4f, 0.5f);
            dust(level, c, 6);
            for (LivingEntity victim : cyclops.core.foesAround(c, SMASH_RADIUS, 1.0, 2.5)) {
                if (cyclops.core.hurt(level, victim, SMASH_DAMAGE)) {
                    MiniBossCore.knock(victim, c, 0.6, 0.75);
                    victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1), cyclops);
                }
            }
        }

        @Override
        public int recharge(RandomSource random) {
            return 70 + random.nextInt(40);
        }
    }

    /** Zupacken: er greift sich, wer ihm zu nahe ist, hebt ihn vor sein Auge, drückt zweimal zu und schleudert ihn fort. */
    final class Grab extends MiniSpecial {
        private boolean missed;

        Grab() {
            super("grab", GRAB_THROW + 10, 4);
        }

        /** Greift er daneben, ist der Griff schnell vorbei. */
        @Override
        public int duration() {
            return this.missed ? GRAB_CATCH + 12 : super.duration();
        }

        @Override
        public boolean ready(LivingEntity target, double distance) {
            return distance < 4.2 && target.getY() < CyclopsEntity.this.getY() + 2.0 && !target.isPassenger();
        }

        @Override
        public void start(ServerLevel level, LivingEntity target) {
            this.missed = false;
            CyclopsEntity.this.setCyclopsPose(POSE_GRAB);
            CyclopsEntity.this.core.sound(ModSounds.CYCLOPS_AMBIENT.get(), 2.0f, 1.2f);
        }

        @Override
        public void tick(ServerLevel level, LivingEntity target, int t) {
            CyclopsEntity cyclops = CyclopsEntity.this;
            if (t < GRAB_CATCH) {
                cyclops.getLookControl().setLookAt(target, 40.0f, 40.0f);
                cyclops.setYBodyRot(cyclops.getYHeadRot());
                return;
            }
            if (t == GRAB_CATCH) {
                Vec3 reach = cyclops.position().add(cyclops.forward().scale(1.9)).add(0.0, 1.0, 0.0);
                LivingEntity caught = null;
                double best = 2.8 * 2.8;
                for (LivingEntity e : cyclops.core.foesAround(reach, 2.4, 1.5, 2.5)) {
                    double d = e.position().add(0.0, e.getBbHeight() * 0.5, 0.0).distanceToSqr(reach);
                    if (d < best && !e.isPassenger() && e.getBbHeight() < 2.6) {
                        best = d;
                        caught = e;
                    }
                }
                if (caught == null) {
                    this.missed = true;
                    cyclops.core.sound(SoundEvents.PLAYER_ATTACK_NODAMAGE, 1.6f, 0.5f);
                    return;
                }
                cyclops.held = caught.getUUID();
                cyclops.setCyclopsPose(POSE_HOLD);
                cyclops.core.hurt(level, caught, GRAB_DAMAGE * 0.6f);
                cyclops.core.sound(ModSounds.CYCLOPS_AMBIENT.get(), 2.4f, 0.9f);
            }
            LivingEntity victim = cyclops.heldVictim();
            if (victim == null) {
                if (t > GRAB_CATCH && cyclops.held != null) {
                    cyclops.held = null;
                    this.missed = true;
                }
                return;
            }
            if (t < GRAB_THROW) {
                Vec3 at = cyclops.holdPoint(victim);
                victim.teleportTo(at.x, at.y, at.z);
                victim.setDeltaMovement(Vec3.ZERO);
                victim.fallDistance = 0.0f;
                victim.needsSync = true;
                if (t == GRAB_CATCH + 16 || t == GRAB_CATCH + 32) {
                    if (cyclops.core.hurt(level, victim, GRAB_DAMAGE)) {
                        level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, at.x, at.y + victim.getBbHeight() * 0.5, at.z, 3, 0.2, 0.2, 0.2, 0.1);
                    }
                    cyclops.core.sound(SoundEvents.PLAYER_HURT_SWEET_BERRY_BUSH, 1.6f, 0.5f);
                }
            } else if (t == GRAB_THROW) {
                cyclops.core.sound(ModSounds.CYCLOPS_THROW.get(), 2.2f, 1.1f);
                cyclops.release(true);
                cyclops.setCyclopsPose(POSE_THROW);
            }
        }

        @Override
        public void stop(ServerLevel level) {
            CyclopsEntity.this.release(false);
        }

        @Override
        public int recharge(RandomSource random) {
            return 150 + random.nextInt(60);
        }
    }

    /** Felsregen (nur in Rage): er stampft und hämmert auf den Boden – rings um sein Ziel stürzen Felsen herab. */
    final class Rockfall extends MiniSpecial {
        private final Vec3[] spots = new Vec3[5];

        Rockfall() {
            super("rockfall", 44, 3);
        }

        @Override
        public boolean enragedOnly() {
            return true;
        }

        @Override
        public boolean ready(LivingEntity target, double distance) {
            return distance < 20.0;
        }

        @Override
        public void start(ServerLevel level, LivingEntity target) {
            CyclopsEntity cyclops = CyclopsEntity.this;
            cyclops.setCyclopsPose(POSE_STOMP);
            cyclops.core.sound(ModSounds.CYCLOPS_ROAR.get(), 2.6f, 0.9f);
            RandomSource random = cyclops.getRandom();
            for (int i = 0; i < this.spots.length; i++) {
                double a = i * Math.PI * 2.0 / this.spots.length + random.nextDouble() * 0.6;
                double r = i == 0 ? 0.0 : 1.8 + random.nextDouble() * 2.4;
                Vec3 at = target.position().add(Math.cos(a) * r, 0.0, Math.sin(a) * r);
                BlockPos ground = BlockPos.containing(at);
                for (int dy = 2; dy >= -4; dy--) {
                    if (!level.getBlockState(ground.above(dy)).isAir() && level.getBlockState(ground.above(dy + 1)).isAir()) {
                        at = new Vec3(at.x, ground.getY() + dy + 1, at.z);
                        break;
                    }
                }
                this.spots[i] = at;
                SpellFxEntity.create(level, SpellFxEntity.Kind.CIRCLE, at.add(0.0, 0.03, 0.0), null, COLOR, 30 + i * 2, 1.4f).spawn();
            }
        }

        @Override
        public void tick(ServerLevel level, LivingEntity target, int t) {
            CyclopsEntity cyclops = CyclopsEntity.this;
            if (t == 8 || t == 16) {
                level.broadcastEntityEvent(cyclops, EVENT_SMASH);
            }
            if (t == 12 || t == 20) {
                Vec3 c = cyclops.position().add(cyclops.forward().scale(1.4));
                SpellFxEntity.create(level, SpellFxEntity.Kind.SHOCKWAVE, c.add(0.0, 0.05, 0.0), null, COLOR, 10, 0.8f).param(0.4f).spawn();
                cyclops.core.sound(ModSounds.TROLL_SMASH.get(), 2.2f, 0.6f);
                dust(level, c, 4);
            }
            int i = t - 10;
            if (i >= 0 && i < this.spots.length * 2 && i % 2 == 0 && this.spots[i / 2] != null) {
                Vec3 at = this.spots[i / 2];
                TrollBoulderEntity.drop(level, cyclops, at.add(0.0, 9.0, 0.0), cyclops.rockFrom(level), ROCK_DAMAGE);
            }
        }

        @Override
        public int recharge(RandomSource random) {
            return 200 + random.nextInt(60);
        }
    }

    /** Für Tests: blendet ihn sofort (wie ein Pfeil ins Auge). */
    public void blindForTest(ServerLevel level) {
        this.blind(level, null);
    }

    /** Für Tests: wie lange er noch auf der Hut ist. */
    public int guardTicks() {
        return this.guard;
    }

    /** Für Tests und Vorführungen: wen er hält (UUID), oder null. */
    public @Nullable UUID heldId() {
        return this.held;
    }
}
