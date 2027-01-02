package io.github.sirschrolli.kingdomsatwar.entity.miniboss;

import io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.BoneCaller;
import io.github.sirschrolli.kingdomsatwar.entity.monster.MonsterShot;
import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModParticles;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Malachor, der Nekromant (3.5.0): ein Totenbeschwörer, halb schon selbst ein Toter, der mitten auf dem Totenacker
 * ({@link io.github.sirschrolli.kingdomsatwar.worldgen.site.Graveyard}) vor der Gruft steht und schläft, über seinen Stab gebeugt.
 * Wer ihn weckt, gegen den erhebt sich der ganze Friedhof. Er hält Abstand und zaubert; kommt man ihm zu nahe, schlägt er mit dem Stab
 * zu oder ist mit einem Schritt durch die Schatten fort. Seine Künste:
 * <ul>
 *     <li><b>Totenruf</b> – Grünes Feuer flackert über den Gräbern rings um sein Ziel, dann wühlen sich dort Tote heraus (Gerippe mit
 *     Bögen und Wiedergänger, alte Helme auf dem Kopf);</li>
 *     <li><b>Seelenblitz</b> – drei Kugeln aus grünem Totenfeuer nacheinander, sie lassen verdorren und schwächen;</li>
 *     <li><b>Griff der Toten</b> – ein Warnkreis unter dem Ziel, dann brechen Knochenhände aus dem Boden und halten fest;</li>
 *     <li><b>Schattenschritt</b> – wer ihm auf den Leib rückt, dem entgleitet er in grünem Rauch, einige Schritte weiter;</li>
 *     <li><b>Seelenernte</b> (nur in Rage) – er schwebt, reißt seinen Dienern die Seelen aus und heilt sich an ihnen.</li>
 * </ul>
 * Mit ihm vergehen seine Diener. Er ist ein Mini-Boss (eigene Bossleiste, Rage, Heimkehr), aber nicht in {@code c:bosses}.
 */
public class NecromancerEntity extends Monster implements MiniBoss {
    public static final float MAX_HEALTH = 180.0f;
    public static final float SCALE = 1.15f;
    /** So viele Tote lässt er höchstens zugleich wandeln (in Rage mehr), und so viele ruft er auf einmal. */
    public static final int MAX_DEAD = 5;
    public static final int MAX_DEAD_ENRAGED = 7;
    public static final float BOLT_DAMAGE = 6.0f;
    public static final float GRASP_DAMAGE = 7.0f;
    public static final double GRASP_RADIUS = 2.2;
    public static final int GRASP_WINDUP = 18;
    /** So viel heilt ihn jede Seele, die er erntet. */
    public static final float HARVEST_HEAL = 8.0f;
    /** So lange (Ticks) wühlt sich ein Toter aus dem Grab, und so tief liegt er zu Beginn. */
    public static final int RISE_TICKS = 20;
    public static final double RISE_DEPTH = 1.7;
    /** Wie weit die Gräber reichen, aus denen er ruft. */
    public static final double GRAVE_REACH = 18.0;
    public static final int GREEN = 0x5CFF7A;
    public static final int BONE = 0xE8E0C8;
    /** Haltung (für das Aussehen). */
    public static final byte POSE_NONE = 0, POSE_RAISE = 1, POSE_CAST = 2, POSE_GRASP = 3, POSE_BLINK = 4, POSE_HARVEST = 5;
    public static final byte EVENT_STRIKE = 123;
    private static final EntityDataAccessor<Boolean> DATA_AWAKE = SynchedEntityData.defineId(NecromancerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ENRAGED = SynchedEntityData.defineId(NecromancerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Byte> DATA_POSE = SynchedEntityData.defineId(NecromancerEntity.class, EntityDataSerializers.BYTE);

    private final MiniBossCore core;
    /** Die Gräber seines Friedhofs (das Bauwerk trägt sie ein; ohne sie ruft er die Toten aus dem Boden rings um sein Ziel). */
    private final List<BlockPos> graves = new ArrayList<>();
    /** Hieb mit dem Stab (für das Aussehen). */
    public final AnimationState strikeAnimation = new AnimationState();
    /** Im Client: Haltung (eingenommen 0..1). */
    private float poseAmount;
    private float poseAmountO;
    private byte lastPose;

    public NecromancerEntity(EntityType<? extends NecromancerEntity> type, Level level) {
        super(type, level);
        // die Größe (SCALE) steht schon in den Grundwerten – der Rahmen wächst aber erst, wenn man ihn neu bemisst
        this.refreshDimensions();
        this.xpReward = 120;
        this.setPersistenceRequired();
        this.core = new MiniBossCore(this, BossEvent.BossBarColor.GREEN)
                .special(new RaiseDead())
                .special(new SoulBolt())
                .special(new GraveGrasp())
                .special(new ShadowStep())
                .special(new SoulHarvest());
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ARMOR, 6.0)
                .add(Attributes.ARMOR_TOUGHNESS, 1.0)
                .add(Attributes.ATTACK_DAMAGE, 7.0)
                .add(Attributes.ATTACK_KNOCKBACK, 0.8)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
                .add(Attributes.SCALE, SCALE);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new KeepDistanceGoal());
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0f) {
            @Override
            public boolean canUse() {
                return NecromancerEntity.this.isAwake() && super.canUse();
            }
        });
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this) {
            @Override
            public boolean canUse() {
                return NecromancerEntity.this.isAwake() && super.canUse();
            }
        });
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true) {
            @Override
            public boolean canUse() {
                return NecromancerEntity.this.isAwake() && super.canUse();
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

    public byte castPose() {
        return this.entityData.get(DATA_POSE);
    }

    void setCastPose(byte pose) {
        this.entityData.set(DATA_POSE, pose);
    }

    /** Zaubert er gerade (dann läuft er nicht herum und schlägt nicht mit dem Stab)? */
    boolean busy() {
        return this.castPose() != POSE_NONE;
    }

    /** Im Client: die Haltung, die gerade eingenommen wird oder abklingt. */
    public byte shownPose() {
        return this.lastPose;
    }

    public float poseAmount(float partialTick) {
        return Mth.lerp(partialTick, this.poseAmountO, this.poseAmount);
    }

    /** Die Gräber seines Friedhofs (Weltkoordinaten: der Block, aus dem ein Toter steigt). */
    public List<BlockPos> graves() {
        return this.graves;
    }

    public void setGraves(List<BlockPos> graves) {
        this.graves.clear();
        for (BlockPos g : graves) {
            this.graves.add(g.immutable());
        }
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData data) {
        this.setCanPickUpLoot(false);
        return data;
    }

    /** Im Kampf nicht mit seinen eigenen Toten (sie gehören zu ihm). */
    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        return this.core.isMinion(other) || super.considersEntityAsAlly(other);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!this.level().isClientSide()) {
            return;
        }
        byte pose = this.castPose();
        this.poseAmountO = this.poseAmount;
        if (pose != POSE_NONE && pose != this.lastPose) {
            this.lastPose = pose;
            this.poseAmountO = this.poseAmount = Math.min(this.poseAmount, 0.3f);
        }
        float goal = pose == POSE_NONE ? 0.0f : 1.0f;
        float step = pose == POSE_BLINK ? 0.35f : 0.14f;
        this.poseAmount = goal > this.poseAmount ? Math.min(goal, this.poseAmount + step) : Math.max(goal, this.poseAmount - 0.1f);
        // das Totenfeuer auf dem Stab (im Schlaf nur ein Glimmen), um ihn in Rage grüne Funken
        if (this.isAwake() || this.random.nextInt(3) == 0) {
            Vec3 tip = this.staffTip();
            this.level().addParticle(ModParticles.NECRO_FLAME.get(), tip.x + (this.random.nextDouble() - 0.5) * 0.12, tip.y,
                    tip.z + (this.random.nextDouble() - 0.5) * 0.12, 0.0, 0.015, 0.0);
        }
        if (this.isAwake() && this.random.nextInt(this.isEnraged() ? 2 : 6) == 0) {
            this.level().addParticle(new DustParticleOptions(GREEN, 0.9f), this.getRandomX(0.7), this.getY(0.1 + this.random.nextDouble() * 0.8),
                    this.getRandomZ(0.7), 0.0, 0.01, 0.0);
        }
        if (pose == POSE_HARVEST && this.random.nextInt(2) == 0) {
            this.level().addParticle(ParticleTypes.SOUL, this.getRandomX(1.2), this.getY(0.2), this.getRandomZ(1.2), 0.0, 0.04, 0.0);
        }
    }

    /** Die Spitze seines Stabs, wo das Feuer brennt (ungefähr: rechts vor ihm, über seinem Kopf). */
    public Vec3 staffTip() {
        float yaw = this.yBodyRot * Mth.DEG_TO_RAD;
        double s = this.getScale();
        Vec3 forward = new Vec3(-Mth.sin(yaw), 0.0, Mth.cos(yaw));
        Vec3 right = new Vec3(-Mth.cos(yaw), 0.0, -Mth.sin(yaw));
        return this.position().add(right.scale(0.36 * s)).add(forward.scale(0.4 * s)).add(0.0, 2.35 * s, 0.0);
    }

    /** Seine linke Hand, die Knochenhand (vor ihm, in Brusthöhe) – von dort fliegen die Seelenblitze. */
    Vec3 hand() {
        float yaw = this.yBodyRot * Mth.DEG_TO_RAD;
        double s = this.getScale();
        Vec3 forward = new Vec3(-Mth.sin(yaw), 0.0, Mth.cos(yaw));
        Vec3 right = new Vec3(-Mth.cos(yaw), 0.0, -Mth.sin(yaw));
        return this.position().add(right.scale(-0.3 * s)).add(forward.scale(0.75 * s)).add(0.0, 1.3 * s, 0.0);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        this.core.tick(level);
        if (this.core.current() == null && this.castPose() != POSE_NONE) {
            this.setCastPose(POSE_NONE);
        }
    }

    /** Ein Hieb mit dem Stab (wer ihm zu nahe kommt). */
    void strike(ServerLevel level, LivingEntity target) {
        level.broadcastEntityEvent(this, EVENT_STRIKE);
        this.core.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 0.7f);
        if (this.doHurtTarget(level, target)) {
            MiniBossCore.knock(target, this.position(), 0.7, 0.25);
            if (this.isEnraged()) {
                target.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0), this);
            }
        }
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == EVENT_STRIKE) {
            this.strikeAnimation.start(this.tickCount);
        } else {
            super.handleEntityEvent(id);
        }
    }

    /** Seine eigenen Toten können ihm nichts anhaben (ein verirrter Pfeil eines Gerippes). */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.getEntity() instanceof Mob mob && this.core.isMinion(mob)) {
            return false;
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

    /** Sein Tod: die Toten sinken zurück, und über den Gräbern steigen die Seelen auf. */
    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (this.level() instanceof ServerLevel level) {
            this.core.gone(level);
            for (BlockPos g : this.graves) {
                if (g.distSqr(this.blockPosition()) < 40 * 40) {
                    level.sendParticles(ParticleTypes.SOUL, g.getX() + 0.5, g.getY() + 0.4, g.getZ() + 0.5, 3, 0.25, 0.2, 0.25, 0.03);
                }
            }
            level.sendParticles(ModParticles.NECRO_FLAME.get(), this.getX(), this.getY(0.5), this.getZ(), 40, 0.5, 0.8, 0.5, 0.04);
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
        if (!this.graves.isEmpty()) {
            output.store("Graves", BlockPos.CODEC.listOf(), List.copyOf(this.graves));
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.core.load(input);
        this.graves.clear();
        input.read("Graves", BlockPos.CODEC.listOf()).ifPresent(this.graves::addAll);
    }

    /** Seit 4.0.4 Malachors eigene Stimme: ein tiefes Raunen, ein kaltes Lachen – statt der Stimme des Magiers der Illager. */
    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.isAwake() ? ModSounds.NECROMANCER.ambient().get() : null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.NECROMANCER.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.NECROMANCER.death().get();
    }

    @Override
    public float getVoicePitch() {
        return 1.0f + (this.random.nextFloat() - 0.5f) * 0.06f;
    }

    /** Er erwacht: ein kaltes Lachen, das Feuer auf dem Stab lodert auf, grüner Rauch steigt von den Gräbern. */
    @Override
    public void onWake(ServerLevel level, @Nullable LivingEntity cause) {
        this.core.sound(ModSounds.NECROMANCER_LAUGH.get(), 2.2f, 1.0f);
        this.core.sound(SoundEvents.SOUL_ESCAPE.value(), 2.0f, 0.6f);
        Vec3 tip = this.staffTip();
        level.sendParticles(ModParticles.NECRO_FLAME.get(), tip.x, tip.y, tip.z, 20, 0.15, 0.2, 0.15, 0.03);
        level.sendParticles(ParticleTypes.SOUL, this.getX(), this.getY(0.6), this.getZ(), 16, 0.5, 0.8, 0.5, 0.03);
        for (BlockPos g : this.graves) {
            if (g.distSqr(this.blockPosition()) < GRAVE_REACH * GRAVE_REACH && this.random.nextInt(2) == 0) {
                level.sendParticles(ModParticles.NECRO_FLAME.get(), g.getX() + 0.5, g.getY() + 0.1, g.getZ() + 0.5, 4, 0.3, 0.05, 0.3, 0.01);
            }
        }
    }

    /** Er gerät in Rage: das Seelenlicht in seiner Brust lodert, er wird schneller und erntet bald die Seelen seiner Toten. */
    @Override
    public void onEnrage(ServerLevel level) {
        this.core.sound(ModSounds.NECROMANCER.ambient().get(), 2.0f, 0.85f);
        this.core.sound(ModSounds.NECROMANCER_LAUGH.get(), 2.4f, 0.9f);
        level.sendParticles(ModParticles.NECRO_FLAME.get(), this.getX(), this.getY(0.6), this.getZ(), 50, 0.7, 0.9, 0.7, 0.05);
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
        this.setCastPose(POSE_NONE);
    }

    // =====================================================================================
    // Bewegung: Abstand halten
    // =====================================================================================

    /**
     * Er hält Abstand: zu weit weg oder ohne Sicht geht er näher heran, zu nah weicht er zurück, dazwischen steht er und zaubert.
     * Wer ihm dennoch auf den Leib rückt, bekommt den Stab zu spüren.
     */
    final class KeepDistanceGoal extends Goal {
        private int strikeCooldown;
        private int repath;

        KeepDistanceGoal() {
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = NecromancerEntity.this.getTarget();
            return NecromancerEntity.this.isAwake() && target != null && target.isAlive();
        }

        @Override
        public boolean canContinueToUse() {
            return this.canUse();
        }

        @Override
        public void start() {
            this.repath = 0;
        }

        @Override
        public void stop() {
            NecromancerEntity.this.getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            NecromancerEntity self = NecromancerEntity.this;
            LivingEntity target = self.getTarget();
            if (target == null) {
                return;
            }
            self.getLookControl().setLookAt(target, 30.0f, 30.0f);
            if (this.strikeCooldown > 0) {
                this.strikeCooldown--;
            }
            if (self.busy()) {
                self.getNavigation().stop();
                return;
            }
            double d = self.distanceTo(target);
            if (d < 2.4 + self.getBbWidth() * 0.5 && this.strikeCooldown <= 0 && self.level() instanceof ServerLevel level) {
                self.strike(level, target);
                this.strikeCooldown = 30;
            }
            if (--this.repath > 0) {
                return;
            }
            this.repath = 10;
            boolean sees = self.getSensing().hasLineOfSight(target);
            if (d > 13.0 || !sees) {
                self.getNavigation().moveTo(target, 1.0);
            } else if (d < 5.5) {
                Vec3 away = DefaultRandomPos.getPosAway(self, 8, 4, target.position());
                if (away != null) {
                    self.getNavigation().moveTo(away.x, away.y, away.z, 1.15);
                }
            } else {
                self.getNavigation().stop();
            }
        }
    }

    // =====================================================================================
    // Künste
    // =====================================================================================

    /** Ein Toter, der sich gerade aus dem Grab wühlt: wo er am Ende steht. */
    private record Rising(Mob dead, Vec3 at) {}

    /**
     * Totenruf: grünes Feuer flackert über drei (in Rage vier) Gräbern nahe seinem Ziel, dann wühlen sich dort Tote heraus – erst
     * der Kopf, dann der Leib –, und sie gehen gleich auf sein Ziel los. Ohne Gräber ruft er sie aus dem Boden rings um das Ziel.
     */
    final class RaiseDead extends MiniSpecial {
        static final int CALL = 24;
        private final List<Vec3> spots = new ArrayList<>();
        private final List<Rising> rising = new ArrayList<>();

        RaiseDead() {
            super("raise", CALL + RISE_TICKS + 10, 4);
        }

        @Override
        public boolean ready(LivingEntity target, double distance) {
            NecromancerEntity self = NecromancerEntity.this;
            return self.level() instanceof ServerLevel level && self.core.minionCount(level) <= self.maxDead() - 2;
        }

        @Override
        public void start(ServerLevel level, LivingEntity target) {
            NecromancerEntity self = NecromancerEntity.this;
            self.setCastPose(POSE_RAISE);
            // seit 4.0.9 mit seiner eigenen Stimme (bis dahin die des Illager-Magiers)
            self.core.sound(ModSounds.NECROMANCER_CHANT.get(), 2.0f, 1.0f);
            self.core.sound(SoundEvents.SOUL_ESCAPE.value(), 2.0f, 0.5f);
            SpellFxEntity.create(level, SpellFxEntity.Kind.CAST_CIRCLE, self.position().add(0.0, 0.03, 0.0), null, GREEN, CALL + 6, 1.8f)
                    .param(1.0f).spawn();
            this.rising.clear();
            this.spots.clear();
            int n = Math.min(self.isEnraged() ? 4 : 3, self.maxDead() - self.core.minionCount(level));
            this.spots.addAll(self.graveSpots(level, target, n));
            for (Vec3 s : this.spots) {
                SpellFxEntity.create(level, SpellFxEntity.Kind.CIRCLE, s.add(0.0, 0.03, 0.0), null, GREEN, CALL, 0.9f).spawn();
            }
        }

        @Override
        public void tick(ServerLevel level, LivingEntity target, int t) {
            NecromancerEntity self = NecromancerEntity.this;
            if (t < CALL) {
                if (t % 2 == 0) {
                    for (Vec3 s : this.spots) {
                        level.sendParticles(ModParticles.NECRO_FLAME.get(), s.x, s.y + 0.15, s.z, 2, 0.3, 0.05, 0.3, 0.02);
                        BlockState under = level.getBlockState(BlockPos.containing(s).below());
                        if (!under.isAir() && t % 6 == 0) {
                            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under), s.x, s.y + 0.1, s.z, 6, 0.3, 0.05, 0.3, 0.08);
                        }
                    }
                }
                if (t % 8 == 4 && !this.spots.isEmpty()) {
                    Vec3 s = this.spots.get(self.random.nextInt(this.spots.size()));
                    level.playSound(null, s.x, s.y, s.z, SoundEvents.ROOTED_DIRT_BREAK, net.minecraft.sounds.SoundSource.HOSTILE, 1.2f, 0.6f);
                }
                return;
            }
            if (t == CALL) {
                for (int i = 0; i < this.spots.size(); i++) {
                    Vec3 s = this.spots.get(i);
                    Mob dead = self.summon(level, s, i % 3 == 1, target);
                    if (dead != null) {
                        this.rising.add(new Rising(dead, s));
                    }
                }
                self.core.sound(SoundEvents.ZOMBIE_VILLAGER_CURE, 1.0f, 0.5f);
                return;
            }
            int k = t - CALL;
            if (k <= RISE_TICKS) {
                for (Rising r : this.rising) {
                    if (!r.dead().isAlive()) {
                        continue;
                    }
                    double y = r.at().y - RISE_DEPTH * (1.0 - (double) k / RISE_TICKS);
                    r.dead().setPos(r.at().x, y, r.at().z);
                    r.dead().setDeltaMovement(Vec3.ZERO);
                    if (k % 3 == 0) {
                        BlockState under = level.getBlockState(BlockPos.containing(r.at()).below());
                        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under.isAir() ? Blocks.COARSE_DIRT.defaultBlockState() : under),
                                r.at().x, r.at().y + 0.1, r.at().z, 8, 0.35, 0.1, 0.35, 0.1);
                    }
                }
                if (k == RISE_TICKS) {
                    this.release(target);
                }
            }
        }

        @Override
        public void stop(ServerLevel level) {
            this.release(null);
        }

        /** Die Toten sind heraus: sie stehen auf ihrem Grab und gehen los. */
        private void release(@Nullable LivingEntity target) {
            for (Rising r : this.rising) {
                Mob dead = r.dead();
                if (!dead.isAlive()) {
                    continue;
                }
                dead.setPos(r.at().x, r.at().y, r.at().z);
                dead.noPhysics = false;
                dead.setNoGravity(false);
                dead.setPermanentlyInvulnerable(false);
                dead.setNoAi(false);
                if (target != null && target.isAlive()) {
                    dead.setTarget(target);
                }
            }
            this.rising.clear();
        }

        @Override
        public int recharge(RandomSource random) {
            return 300 + random.nextInt(80);
        }
    }

    /** Seelenblitz: drei Kugeln aus grünem Totenfeuer nacheinander, aus der Knochenhand. */
    final class SoulBolt extends MiniSpecial {
        SoulBolt() {
            super("bolt", 32, 5);
        }

        @Override
        public boolean ready(LivingEntity target, double distance) {
            return distance > 3.5 && distance < 22.0 && NecromancerEntity.this.hasLineOfSight(target);
        }

        @Override
        public void start(ServerLevel level, LivingEntity target) {
            NecromancerEntity.this.setCastPose(POSE_CAST);
            NecromancerEntity.this.core.sound(ModSounds.NECROMANCER_CAST.get(), 1.8f, 1.0f);
        }

        @Override
        public void tick(ServerLevel level, LivingEntity target, int t) {
            NecromancerEntity self = NecromancerEntity.this;
            self.getLookControl().setLookAt(target, 30.0f, 30.0f);
            self.setYBodyRot(self.getYHeadRot());
            Vec3 from = self.hand();
            if (t < 12 && t % 2 == 0) {
                level.sendParticles(ModParticles.NECRO_FLAME.get(), from.x, from.y, from.z, 2, 0.1, 0.1, 0.1, 0.01);
            }
            if (t == 12 || t == 18 || t == 24) {
                // er zielt ein wenig voraus, wohin das Ziel läuft
                Vec3 aim = target.position().add(0.0, target.getBbHeight() * 0.55, 0.0).add(target.getDeltaMovement().multiply(6.0, 0.0, 6.0));
                Vec3 dir = aim.subtract(from).normalize();
                MonsterShot.shoot(level, self, MonsterShot.Kind.NECRO, from.add(dir.scale(0.3)), dir.scale(0.85),
                        self.isEnraged() ? BOLT_DAMAGE + 1.0f : BOLT_DAMAGE);
                // (der Zauberruf kam schon beim Ausholen – jeder Blitz nur mit dem Seufzen der Seelen)
                self.core.sound(SoundEvents.SOUL_ESCAPE.value(), 1.6f, 1.1f + t * 0.01f);
            }
        }

        @Override
        public int recharge(RandomSource random) {
            return 50 + random.nextInt(30);
        }
    }

    /** Griff der Toten: ein Warnkreis unter dem Ziel, dann brechen Knochenhände aus dem Boden – sie treffen und halten fest. */
    final class GraveGrasp extends MiniSpecial {
        private Vec3 spot = Vec3.ZERO;

        GraveGrasp() {
            super("grasp", GRASP_WINDUP + 14, 4);
        }

        @Override
        public boolean ready(LivingEntity target, double distance) {
            return distance < 20.0 && target.onGround();
        }

        @Override
        public void start(ServerLevel level, LivingEntity target) {
            NecromancerEntity self = NecromancerEntity.this;
            self.setCastPose(POSE_GRASP);
            this.spot = target.position();
            SpellFxEntity.create(level, SpellFxEntity.Kind.CIRCLE, this.spot.add(0.0, 0.03, 0.0), null, GREEN, GRASP_WINDUP, (float) GRASP_RADIUS)
                    .spawn();
            self.core.sound(ModSounds.NECROMANCER_CAST.get(), 1.6f, 0.9f);
            level.playSound(null, this.spot.x, this.spot.y, this.spot.z, SoundEvents.WARDEN_DIG, net.minecraft.sounds.SoundSource.HOSTILE, 1.0f, 1.3f);
        }

        @Override
        public void tick(ServerLevel level, LivingEntity target, int t) {
            NecromancerEntity self = NecromancerEntity.this;
            if (t < GRASP_WINDUP) {
                if (t % 3 == 0) {
                    BlockState under = level.getBlockState(BlockPos.containing(this.spot).below());
                    if (!under.isAir()) {
                        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under), this.spot.x, this.spot.y + 0.1, this.spot.z, 6,
                                GRASP_RADIUS * 0.4, 0.05, GRASP_RADIUS * 0.4, 0.06);
                    }
                    level.sendParticles(ModParticles.NECRO_FLAME.get(), this.spot.x, this.spot.y + 0.1, this.spot.z, 3, GRASP_RADIUS * 0.4, 0.05,
                            GRASP_RADIUS * 0.4, 0.01);
                }
                return;
            }
            if (t == GRASP_WINDUP) {
                // fünf Knochenhände: eine in der Mitte, vier im Kreis
                for (int i = 0; i < 5; i++) {
                    double a = i * Math.PI * 2.0 / 4.0 + 0.4;
                    double r = i == 4 ? 0.0 : 1.1;
                    Vec3 at = this.spot.add(Math.cos(a) * r, 0.0, Math.sin(a) * r);
                    Vec3 g = CryptKingEntity.floor(level, at.add(0.0, 1.0, 0.0));
                    if (g != null) {
                        SpellFxEntity.create(level, SpellFxEntity.Kind.SPIKE, g, null, BONE, 22, i == 4 ? 0.9f : 0.7f).spawn();
                    }
                }
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState()), this.spot.x, this.spot.y + 0.4,
                        this.spot.z, 20, 0.6, 0.3, 0.6, 0.1);
                level.playSound(null, this.spot.x, this.spot.y, this.spot.z, SoundEvents.BONE_BLOCK_BREAK, net.minecraft.sounds.SoundSource.HOSTILE,
                        1.6f, 0.6f);
                level.playSound(null, this.spot.x, this.spot.y, this.spot.z, SoundEvents.EVOKER_FANGS_ATTACK, net.minecraft.sounds.SoundSource.HOSTILE,
                        1.2f, 0.7f);
                for (LivingEntity victim : self.core.foesAround(this.spot, GRASP_RADIUS, 1.0, 2.5)) {
                    if (self.core.hurt(level, victim, GRASP_DAMAGE)) {
                        victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 45, 4), self);
                        victim.setDeltaMovement(victim.getDeltaMovement().multiply(0.0, 1.0, 0.0));
                        victim.needsSync = true;
                    }
                }
            }
        }

        @Override
        public int recharge(RandomSource random) {
            return 140 + random.nextInt(40);
        }
    }

    /** Schattenschritt: wer ihm auf den Leib rückt, dem entgleitet er in grünem Rauch – einige Schritte weiter steht er wieder. */
    final class ShadowStep extends MiniSpecial {
        static final int VANISH = 6;

        ShadowStep() {
            super("blink", 14, 6);
        }

        @Override
        public boolean ready(LivingEntity target, double distance) {
            return distance < 4.5;
        }

        @Override
        public void start(ServerLevel level, LivingEntity target) {
            NecromancerEntity self = NecromancerEntity.this;
            self.setCastPose(POSE_BLINK);
            self.core.sound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.6f, 0.6f);
        }

        @Override
        public void tick(ServerLevel level, LivingEntity target, int t) {
            NecromancerEntity self = NecromancerEntity.this;
            if (t < VANISH) {
                level.sendParticles(ModParticles.NECRO_FLAME.get(), self.getX(), self.getY(0.5), self.getZ(), 4, 0.35, 0.6, 0.35, 0.02);
                return;
            }
            if (t == VANISH) {
                Vec3 to = self.stepAway(level, target);
                if (to == null) {
                    return;
                }
                level.sendParticles(ParticleTypes.LARGE_SMOKE, self.getX(), self.getY(0.5), self.getZ(), 14, 0.35, 0.6, 0.35, 0.02);
                level.sendParticles(ParticleTypes.SOUL, self.getX(), self.getY(0.5), self.getZ(), 8, 0.3, 0.5, 0.3, 0.03);
                self.teleportTo(to.x, to.y, to.z);
                self.getNavigation().stop();
                level.sendParticles(ModParticles.NECRO_FLAME.get(), to.x, to.y + 1.0, to.z, 24, 0.4, 0.8, 0.4, 0.03);
                level.playSound(null, to.x, to.y, to.z, SoundEvents.ENDERMAN_TELEPORT, net.minecraft.sounds.SoundSource.HOSTILE, 1.0f, 0.5f);
            }
        }

        @Override
        public int recharge(RandomSource random) {
            return 100 + random.nextInt(40);
        }
    }

    /** Seelenernte (nur in Rage): er schwebt, reißt seinen Toten die Seelen aus (sie zerfallen) und heilt sich an ihnen. */
    final class SoulHarvest extends MiniSpecial {
        static final int REAP = 30;
        private final List<Mob> victims = new ArrayList<>();

        SoulHarvest() {
            super("harvest", REAP + 12, 3);
        }

        @Override
        public boolean enragedOnly() {
            return true;
        }

        @Override
        public boolean ready(LivingEntity target, double distance) {
            NecromancerEntity self = NecromancerEntity.this;
            return self.level() instanceof ServerLevel level && self.core.minionCount(level) >= 2;
        }

        @Override
        public void start(ServerLevel level, LivingEntity target) {
            NecromancerEntity self = NecromancerEntity.this;
            self.setCastPose(POSE_HARVEST);
            this.victims.clear();
            this.victims.addAll(level.getEntitiesOfClass(Mob.class, self.getBoundingBox().inflate(24.0), self.core::isMinion));
            // er raunt die Beschwörung (seit 4.0.4 mit seiner eigenen Stimme statt der des Withers)
            self.core.sound(ModSounds.NECROMANCER.ambient().get(), 2.0f, 0.9f);
            self.core.sound(SoundEvents.SOUL_ESCAPE.value(), 2.0f, 0.4f);
        }

        @Override
        public void tick(ServerLevel level, LivingEntity target, int t) {
            NecromancerEntity self = NecromancerEntity.this;
            Vec3 chest = self.position().add(0.0, self.getBbHeight() * 0.6, 0.0);
            if (t < REAP) {
                for (Mob m : this.victims) {
                    if (!m.isAlive()) {
                        continue;
                    }
                    // gebannt: sie stehen still, während ihnen die Seele entweicht
                    m.setNoAi(true);
                    m.getNavigation().stop();
                    // ein Strom aus Seelenfeuer von ihm zum Nekromanten (die Flammen fliegen zu ihm hin)
                    Vec3 from = m.position().add(0.0, m.getBbHeight() * 0.65, 0.0);
                    Vec3 dir = chest.subtract(from);
                    double len = Math.max(0.5, dir.length());
                    Vec3 v = dir.scale(1.0 / len);
                    for (int k = 0; k < 2; k++) {
                        double f = self.random.nextDouble() * 0.85;
                        Vec3 p = from.lerp(chest, f);
                        level.sendParticles(ModParticles.NECRO_FLAME.get(), p.x, p.y, p.z, 0, v.x, v.y + 0.05, v.z, 0.35);
                    }
                    if (t % 3 == 0) {
                        level.sendParticles(ParticleTypes.SOUL, from.x, from.y, from.z, 0, v.x, v.y + 0.1, v.z, 0.25);
                    }
                }
                return;
            }
            if (t == REAP) {
                int reaped = 0;
                for (Mob m : this.victims) {
                    if (!m.isAlive()) {
                        continue;
                    }
                    level.sendParticles(ParticleTypes.SOUL, m.getX(), m.getY(0.6), m.getZ(), 10, 0.3, 0.5, 0.3, 0.05);
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState()), m.getX(), m.getY(0.4),
                            m.getZ(), 12, 0.3, 0.5, 0.3, 0.1);
                    m.discard();
                    reaped++;
                }
                if (reaped > 0) {
                    self.heal(HARVEST_HEAL * reaped);
                    level.sendParticles(ModParticles.NECRO_FLAME.get(), chest.x, chest.y, chest.z, 20 + reaped * 6, 0.5, 0.7, 0.5, 0.05);
                    self.core.sound(SoundEvents.ZOMBIE_VILLAGER_CURE, 1.2f, 0.7f);
                }
                this.victims.clear();
            }
        }

        /** Bricht die Ernte ab, gehen die Gebannten wieder los. */
        @Override
        public void stop(ServerLevel level) {
            for (Mob m : this.victims) {
                if (m.isAlive()) {
                    m.setNoAi(false);
                }
            }
            this.victims.clear();
        }

        @Override
        public int recharge(RandomSource random) {
            return 360 + random.nextInt(60);
        }
    }

    // =====================================================================================
    // Werkzeuge
    // =====================================================================================

    int maxDead() {
        return this.isEnraged() ? MAX_DEAD_ENRAGED : MAX_DEAD;
    }

    /**
     * Wo die Toten aufsteigen: Gräber seines Friedhofs nahe dem Ziel (nicht unter seinen Füßen, frei, in seiner Reichweite); fehlen
     * welche, Stellen im Boden rings um das Ziel.
     */
    List<Vec3> graveSpots(ServerLevel level, LivingEntity target, int n) {
        List<BlockPos> pool = new ArrayList<>();
        for (BlockPos g : this.graves) {
            double toTarget = g.distToCenterSqr(target.position());
            if (g.distToCenterSqr(this.position()) < GRAVE_REACH * GRAVE_REACH && toTarget > 2.5 * 2.5 && toTarget < 13.0 * 13.0
                    && this.free(level, g)) {
                pool.add(g);
            }
        }
        pool.sort(Comparator.comparingDouble(g -> g.distToCenterSqr(target.position())));
        List<BlockPos> near = new ArrayList<>(pool.subList(0, Math.min(pool.size(), Math.max(n + 3, 6))));
        net.minecraft.util.Util.shuffle(near, this.random);
        List<Vec3> spots = new ArrayList<>();
        for (BlockPos g : near) {
            if (spots.size() >= n) {
                break;
            }
            spots.add(Vec3.atBottomCenterOf(g));
        }
        for (int i = 0; i < n * 6 && spots.size() < n; i++) {
            double a = this.random.nextDouble() * Math.PI * 2.0;
            double r = 3.0 + this.random.nextDouble() * 3.0;
            Vec3 at = CryptKingEntity.floor(level, new Vec3(target.getX() + Math.cos(a) * r, target.getY() + 1.0, target.getZ() + Math.sin(a) * r));
            if (at != null && spots.stream().noneMatch(s -> s.distanceToSqr(at) < 2.0)) {
                spots.add(at);
            }
        }
        return spots;
    }

    /** Ist über dem Grab Platz für einen Toten (zwei Blöcke frei, niemand steht darauf)? */
    private boolean free(ServerLevel level, BlockPos g) {
        return level.getBlockState(g).getCollisionShape(level, g).isEmpty() && level.getBlockState(g.above()).getCollisionShape(level, g.above()).isEmpty()
                && level.getEntitiesOfClass(LivingEntity.class, new AABB(g).expandTowards(0.0, 1.0, 0.0)).isEmpty();
    }

    /**
     * Ein Toter steigt aus dem Grab: ein Gerippe mit Bogen oder ein Wiedergänger, mit einem alten Helm (gegen die Sonne); er lässt
     * nichts fallen und gibt keine Erfahrung. Zuerst liegt er noch in der Erde (unverwundbar, reglos), bis {@link RaiseDead} ihn
     * herausgehoben hat.
     */
    @Nullable Mob summon(ServerLevel level, Vec3 at, boolean bones, @Nullable LivingEntity target) {
        Mob dead = (bones ? ModEntities.SKELETON.get() : ModEntities.ZOMBIE.get()).create(level, EntitySpawnReason.MOB_SUMMONED);
        if (dead == null) {
            return null;
        }
        float yaw = target != null ? (float) (Mth.atan2(target.getZ() - at.z, target.getX() - at.x) * Mth.RAD_TO_DEG) - 90.0f
                : this.random.nextFloat() * 360.0f;
        dead.snapTo(at.x, at.y - RISE_DEPTH, at.z, yaw, 0.0f);
        dead.setYHeadRot(yaw);
        dead.setYBodyRot(yaw);
        dead.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(at)), EntitySpawnReason.MOB_SUMMONED,
                dead instanceof Zombie ? new Zombie.ZombieGroupData(false, false) : null);
        ItemStack helmet = new ItemStack(switch (this.random.nextInt(4)) {
            case 0 -> Items.IRON_HELMET;
            case 1 -> Items.LEATHER_HELMET;
            default -> Items.CHAINMAIL_HELMET;
        });
        helmet.setDamageValue(helmet.getMaxDamage() / 2 + this.random.nextInt(Math.max(1, helmet.getMaxDamage() / 3)));
        dead.setItemSlot(EquipmentSlot.HEAD, helmet);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            dead.setDropChance(slot, 0.0f);
        }
        dead.setCanPickUpLoot(false);
        dead.addTag(BoneCaller.SUMMON_TAG);
        if (dead instanceof net.minecraft.world.entity.monster.skeleton.AbstractSkeleton skeleton) {
            skeleton.reassessWeaponGoal();
        }
        // noch in der Erde: reglos, ohne Schwere, ohne zu ersticken, unverwundbar
        dead.setNoAi(true);
        dead.noPhysics = true;
        dead.setNoGravity(true);
        dead.setPermanentlyInvulnerable(true);
        level.addFreshEntity(dead);
        this.core.addMinion(dead);
        level.sendParticles(ParticleTypes.SOUL, at.x, at.y + 0.3, at.z, 8, 0.3, 0.3, 0.3, 0.04);
        return dead;
    }

    /** Wohin er mit dem Schattenschritt geht: sieben bis zwölf Blöcke vom Ziel, auf festem Boden, nicht zu weit von daheim. */
    @Nullable Vec3 stepAway(ServerLevel level, LivingEntity target) {
        BlockPos home = this.core.home() != null ? this.core.home() : this.blockPosition();
        Vec3 best = null;
        double bestScore = -1.0;
        for (int i = 0; i < 24; i++) {
            double a = this.random.nextDouble() * Math.PI * 2.0;
            double r = 7.0 + this.random.nextDouble() * 5.0;
            Vec3 at = CryptKingEntity.floor(level, new Vec3(target.getX() + Math.cos(a) * r, target.getY() + 2.0, target.getZ() + Math.sin(a) * r));
            if (at == null || home.distToCenterSqr(at) > 22.0 * 22.0) {
                continue;
            }
            AABB box = this.getDimensions(this.getPose()).makeBoundingBox(at);
            if (!level.noCollision(this, box) || level.containsAnyLiquid(box)) {
                continue;
            }
            double score = at.distanceToSqr(target.position()) - home.distToCenterSqr(at) * 0.2;
            if (score > bestScore) {
                bestScore = score;
                best = at;
            }
        }
        return best;
    }
}
