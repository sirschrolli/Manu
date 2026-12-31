package io.github.sirschrolli.kingdomsatwar.entity.miniboss;

import io.github.sirschrolli.kingdomsatwar.entity.combat.Motion;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.Aftermath;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.CreeperClips;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.CreeperShot;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.RootSnare;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.PlantCreeper;
import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.ScreenShakePayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.HashSet;
import java.util.Set;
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
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Der Urkriecher (2.0): der Älteste seiner Art, ein gewöhnlicher Creeper, nur gut doppelt so groß – auf Kopf und Rücken wachsen ihm Moos, Bäumchen und Ranken
 * voller Lampensamen. Er schläft im Wald, und wer nicht genau hinsieht, hält ihn für einen Hügel. Geweckt stemmt er sich aus der Erde und kämpft mit dem ganzen
 * Wald:
 * <ul>
 *     <li><b>Erdstoß</b> – er bäumt sich auf (ein Warnkreis zeigt, wohin er fällt) und stampft; eine Welle läuft über den Boden, über die man springen kann;</li>
 *     <li><b>Wurzelwald</b> – er stemmt sich in die Erde, und unter jedem in der Nähe wölbt sie sich: Wer stehen bleibt, den halten Wurzeln fest;</li>
 *     <li><b>Samenregen</b> – er schüttelt die Lampensamen aus seiner Krone; sie springen auf, glühen und gehen hoch;</li>
 *     <li><b>Gebrüll</b> – es wirft alle zurück, und aus dem Boden ringsum brechen Waldkriecher.</li>
 * </ul>
 * <b>Holz brennt:</b> Feuer trifft ihn anderthalbfach, Äxte um ein Viertel härter. Auch er macht keinen einzigen Block kaputt.
 */
public class UrkriecherEntity extends Monster implements MiniBoss {
    public static final float MAX_HEALTH = 260.0f;
    public static final float STOMP_DAMAGE = 11.0f;
    public static final float WAVE_DAMAGE = 5.5f;
    public static final float SEED_DAMAGE = 6.0f;
    /** So weit läuft die Welle nach dem Erdstoß. */
    public static final double WAVE_REACH = 10.0;
    public static final float FIRE_FACTOR = 1.5f;
    public static final float AXE_FACTOR = 1.25f;
    /** So viel größer als ein gewöhnlicher Creeper wird er gezeichnet (sein Kasten passt dazu: siehe CreeperEntities). */
    public static final float GROWN = 2.15f;
    /** Bernstein – die Farbe seiner Augen und Lampensamen (Warnkreise, Bossleiste). */
    public static final int COLOR = 0xFFB03A;
    /** So lange (Ticks) fällt er, dann vergeht er. */
    public static final int FALLS = 96;
    private static final int TIME = 0xFFFFFF;

    /** Was er gerade tut, und welche Bewegung dazu gehört (siehe tools/wesen/creeper_clips.py). */
    public enum Act {
        NONE(null), SLEEP("tarn"), WAKE("auf"), STOMP("angriff"), ROOTS("wurzeln"), SEEDS("samen"), ROAR("bruellen");

        private static final Act[] ALL = values();
        public final @Nullable String clip;

        Act(@Nullable String clip) {
            this.clip = clip;
        }

        int ticks() {
            return CreeperClips.of("riese", this.clip == null ? "" : this.clip).ticks();
        }

        int at(String mark) {
            return CreeperClips.of("riese", this.clip == null ? "" : this.clip).at(mark);
        }
    }

    private static final EntityDataAccessor<Boolean> DATA_AWAKE = SynchedEntityData.defineId(UrkriecherEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ENRAGED = SynchedEntityData.defineId(UrkriecherEntity.class, EntityDataSerializers.BOOLEAN);
    /** Unten die Nummer der Bewegung, darüber die Spielzeit, zu der sie begann. */
    private static final EntityDataAccessor<Integer> DATA_ACT = SynchedEntityData.defineId(UrkriecherEntity.class, EntityDataSerializers.INT);

    private final MiniBossCore core;
    /** So lange (Ticks) steht er noch auf. */
    private int rising;

    public UrkriecherEntity(EntityType<? extends UrkriecherEntity> type, Level level) {
        super(type, level);
        this.xpReward = 140;
        this.setPersistenceRequired();
        this.core = new MiniBossCore(this, BossEvent.BossBarColor.GREEN)
                .special(new Stomp())
                .special(new Roots())
                .special(new Seeds())
                .special(new Roar());
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.ARMOR_TOUGHNESS, 3.0)
                .add(Attributes.ATTACK_DAMAGE, STOMP_DAMAGE)
                .add(Attributes.MOVEMENT_SPEED, 0.23)
                .add(Attributes.FOLLOW_RANGE, 34.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.STEP_HEIGHT, 1.6)
                .add(Attributes.SAFE_FALL_DISTANCE, 9.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new Tramp(this));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 14.0f) {
            @Override
            public boolean canUse() {
                return UrkriecherEntity.this.free() && super.canUse();
            }
        });
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this) {
            @Override
            public boolean canUse() {
                return UrkriecherEntity.this.free() && super.canUse();
            }
        });
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true) {
            @Override
            public boolean canUse() {
                return UrkriecherEntity.this.isAwake() && super.canUse();
            }
        });
    }

    /** Wach, auf den Beinen und ohne besonderen Angriff? */
    boolean free() {
        return this.isAwake() && this.rising <= 0 && this.core.current() == null;
    }

    /** Hin zum Ziel – zuschlagen tut er nur mit seinen Künsten. */
    private static final class Tramp extends MeleeAttackGoal {
        private final UrkriecherEntity giant;

        Tramp(UrkriecherEntity giant) {
            super(giant, 1.0, true);
            this.giant = giant;
        }

        private boolean near() {
            LivingEntity target = this.giant.getTarget();
            return target != null && this.giant.distanceToSqr(target) < 3.6 * 3.6;
        }

        @Override
        public boolean canUse() {
            return this.giant.free() && !this.near() && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            return this.giant.free() && !this.near() && super.canContinueToUse();
        }

        @Override
        protected void checkAndPerformAttack(LivingEntity target) {
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_AWAKE, false);
        builder.define(DATA_ENRAGED, false);
        builder.define(DATA_ACT, Act.SLEEP.ordinal());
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
        if (awake == (this.act() == Act.SLEEP)) {
            this.play(awake ? Act.NONE : Act.SLEEP);
        }
    }

    @Override
    public boolean isEnraged() {
        return this.entityData.get(DATA_ENRAGED);
    }

    @Override
    public void setEnraged(boolean enraged) {
        this.entityData.set(DATA_ENRAGED, enraged);
    }

    // =====================================================================================
    // Bewegungen
    // =====================================================================================

    void play(Act act) {
        this.entityData.set(DATA_ACT, act.ordinal() | ((int) this.level().getGameTime() & TIME) << 8);
    }

    public Act act() {
        return Act.ALL[Mth.clamp(this.entityData.get(DATA_ACT) & 0xFF, 0, Act.ALL.length - 1)];
    }

    /** Wie lange (Ticks) die Bewegung schon läuft (für das Bild). */
    public float actTime(float partialTicks) {
        int start = this.entityData.get(DATA_ACT) >>> 8;
        int since = (int) this.level().getGameTime() - start & TIME;
        return (since > TIME - 200 ? 0 : since) + partialTicks;
    }

    private Vec3 forward() {
        return Vec3.directionFromRotation(0.0f, this.yBodyRot);
    }

    private void face(LivingEntity target) {
        float yaw = (float) (Mth.atan2(target.getZ() - this.getZ(), target.getX() - this.getX()) * Mth.RAD_TO_DEG) - 90.0f;
        yaw = Mth.approachDegrees(this.yBodyRot, yaw, 9.0f);
        this.setYRot(yaw);
        this.setYBodyRot(yaw);
        this.setYHeadRot(yaw);
    }

    // =====================================================================================
    // Ablauf
    // =====================================================================================

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.rising > 0) {
            this.rising--;
            this.core.hold(12);
            this.getNavigation().stop();
            if (this.rising % 3 == 0) {
                this.earth(level, this.position(), 34, 1.5, 0.18);
            }
            if (this.rising == 24) {
                this.core.sound(ModSounds.URKRIECHER_ROAR.get(), 2.6f, 0.95f);
                this.shake(level, 0.7f, 16);
            }
            if (this.rising == 0 && this.act() == Act.WAKE) {
                this.play(Act.NONE);
            }
        }
        this.core.tick(level);
    }

    /** Im Schlaf rührt ihn nichts: Er ist ein Hügel. */
    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.is(DamageTypeTags.IS_FIRE)) {
            amount *= FIRE_FACTOR;
        } else if (source.isDirect() && source.getEntity() instanceof LivingEntity attacker && attacker.getMainHandItem().is(ItemTags.AXES)) {
            amount *= AXE_FACTOR;
        }
        return super.hurtServer(level, source, amount);
    }

    /** Erde und Laub spritzen auf. */
    void earth(ServerLevel level, Vec3 at, int count, double wide, double speed) {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, this.ground(level, at)), at.x, at.y + 0.15, at.z, count, wide, 0.12, wide, speed);
    }

    private BlockState ground(ServerLevel level, Vec3 at) {
        BlockState state = level.getBlockState(BlockPos.containing(at.x, at.y - 0.2, at.z));
        return state.isAir() ? Blocks.ROOTED_DIRT.defaultBlockState() : state;
    }

    /** Die Erde bebt für alle in der Nähe. */
    void shake(ServerLevel level, float strength, int ticks) {
        for (ServerPlayer player : level.players()) {
            double far = player.distanceTo(this);
            if (far < 26.0) {
                ModNetwork.send(player, new ScreenShakePayload(strength * (float) (1.0 - far / 26.0), ticks));
            }
        }
    }

    @Override
    public void onWake(ServerLevel level, @Nullable LivingEntity cause) {
        this.play(Act.WAKE);
        this.rising = Act.WAKE.ticks();
        this.core.sound(ModSounds.URKRIECHER_WAKE.get(), 2.4f, 1.0f);
        this.shake(level, 0.45f, 26);
        this.earth(level, this.position(), 120, 1.8, 0.2);
        if (cause != null) {
            this.setLastHurtByMob(null);
        }
    }

    @Override
    public void onEnrage(ServerLevel level) {
        this.core.sound(ModSounds.URKRIECHER_ROAR.get(), 3.0f, 0.8f);
        this.shake(level, 0.8f, 18);
        level.sendParticles(ParticleTypes.ANGRY_VILLAGER, this.getX(), this.getY(0.95), this.getZ(), 8, 1.0, 0.4, 1.0, 0.0);
        speed(this, 0.27);
    }

    @Override
    public void onSleep(ServerLevel level) {
        speed(this, 0.23);
        this.rising = 0;
        this.play(Act.SLEEP);
    }

    private static void speed(LivingEntity mob, double value) {
        var speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.setBaseValue(value);
        }
    }

    /** Er sinkt in zwei Rucken zusammen und wird wieder zu dem, was er war: ein Hügel. */
    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (!(this.level() instanceof ServerLevel level) || this.isRemoved()) {
            return;
        }
        if (this.deathTime == 34 || this.deathTime == 60) {
            this.core.sound(ModSounds.URKRIECHER_STOMP.get(), 2.4f, this.deathTime == 60 ? 0.75f : 1.0f);
            this.earth(level, this.position(), 90, 1.8, 0.2);
            this.shake(level, this.deathTime == 60 ? 0.9f : 0.5f, 14);
        }
        if (this.deathTime >= FALLS) {
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, this.getX(), this.getY() + 0.6, this.getZ(), 26, 1.2, 0.5, 1.2, 0.02);
            this.earth(level, this.position().add(0.0, 0.8, 0.0), 160, 1.4, 0.15);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.OAK_LEAVES.defaultBlockState()), this.getX(), this.getY() + 1.4, this.getZ(), 120, 1.3, 0.7, 1.3, 0.1);
            this.remove(RemovalReason.KILLED);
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

    // =====================================================================================
    // Klänge
    // =====================================================================================

    /** Im Schlaf knarrt er nur ganz leise vor sich hin – daran kann man ihn erkennen. */
    @Override
    public void playAmbientSound() {
        this.playSound(ModSounds.URKRIECHER_AMBIENT.get(), this.isAwake() ? 1.6f : 0.35f, this.isAwake() ? this.getVoicePitch() : 0.7f);
    }

    @Override
    public int getAmbientSoundInterval() {
        return this.isAwake() ? 150 : 260;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.URKRIECHER_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.URKRIECHER_DEATH.get();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(ModSounds.URKRIECHER_STOMP.get(), 0.55f, 1.25f + this.random.nextFloat() * 0.15f);
    }

    @Override
    protected float getSoundVolume() {
        return 2.0f;
    }

    @Override
    public float getVoicePitch() {
        return 1.0f + (this.random.nextFloat() - 0.5f) * 0.1f;
    }

    // =====================================================================================
    // Künste
    // =====================================================================================

    private abstract class Art extends MiniSpecial {
        final Act act;

        Art(String id, Act act, int weight) {
            super(id, act.ticks(), weight);
            this.act = act;
        }

        @Override
        public void start(ServerLevel level, LivingEntity target) {
            UrkriecherEntity.this.play(this.act);
        }

        @Override
        public void stop(ServerLevel level) {
            if (UrkriecherEntity.this.act() == this.act) {
                UrkriecherEntity.this.play(Act.NONE);
            }
        }
    }

    /** Erdstoß: aufbäumen, fallen lassen; dann läuft eine Welle über den Boden. */
    final class Stomp extends Art {
        private Vec3 center = Vec3.ZERO;
        private final Set<Integer> hit = new HashSet<>();

        Stomp() {
            super("stomp", Act.STOMP, 7);
        }

        @Override
        public boolean ready(LivingEntity target, double distance) {
            return distance < 6.5 && Math.abs(target.getY() - UrkriecherEntity.this.getY()) < 3.5;
        }

        @Override
        public void start(ServerLevel level, LivingEntity target) {
            super.start(level, target);
            this.hit.clear();
            UrkriecherEntity.this.core.sound(ModSounds.URKRIECHER_AMBIENT.get(), 1.8f, 1.3f);
        }

        @Override
        public void tick(ServerLevel level, LivingEntity target, int t) {
            UrkriecherEntity giant = UrkriecherEntity.this;
            int falls = Act.STOMP.at("treffer");
            if (t < 9) {
                giant.face(target);                                                    // danach steht fest, wohin er fällt
            }
            if (t == 9) {
                this.center = Aftermath.floor(level, giant.position().add(giant.forward().scale(2.1)));
                SpellFxEntity.create(level, SpellFxEntity.Kind.CIRCLE, this.center.add(0.0, 0.04, 0.0), null, COLOR, falls - 9, 3.3f).spawn();
            }
            if (t == falls) {
                giant.core.sound(ModSounds.URKRIECHER_STOMP.get(), 2.8f, 0.9f);
                giant.earth(level, this.center, 170, 1.7, 0.28);
                level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, this.center.x, this.center.y + 0.2, this.center.z, 12, 1.2, 0.1, 1.2, 0.01);
                SpellFxEntity.create(level, SpellFxEntity.Kind.SHOCKWAVE, this.center.add(0.0, 0.05, 0.0), null, 0xC08A40, 14, 1.0f).param(0.6f).spawn();
                giant.shake(level, 0.9f, 12);
                for (LivingEntity victim : giant.core.foesAround(this.center, 3.3, 1.0, 3.0)) {
                    this.hit.add(victim.getId());
                    if (giant.core.hurt(level, victim, STOMP_DAMAGE)) {
                        MiniBossCore.knock(victim, giant.position(), 1.1, 0.55);
                    }
                }
                if (giant.isEnraged()) {
                    Aftermath.leave(level, PlantCreeper.Look.WALD, this.center, 0.9f, 110);
                }
            }
            // die Welle: Wer in der Luft ist, wenn sie vorbeiläuft, spürt nichts
            if (t > falls && t <= falls + 16) {
                double r = 3.3 + (WAVE_REACH - 3.3) * (t - falls) / 16.0;
                int spots = (int) (r * 5.0);
                for (int i = 0; i < spots; i++) {
                    double a = (i + giant.random.nextDouble()) / spots * Mth.TWO_PI;
                    Vec3 at = this.center.add(Math.cos(a) * r, 0.0, Math.sin(a) * r);
                    giant.earth(level, at, 2, 0.12, 0.16);
                }
                for (LivingEntity victim : giant.core.foesAround(this.center, r + 0.5, 1.2, 1.2)) {
                    double far = victim.position().subtract(this.center).horizontalDistance();
                    if (far < r - 0.9 || !victim.onGround() || !this.hit.add(victim.getId())) {
                        continue;
                    }
                    if (giant.core.hurt(level, victim, WAVE_DAMAGE)) {
                        MiniBossCore.knock(victim, this.center, 0.5, 0.45);
                    }
                }
            }
        }

        @Override
        public int recharge(RandomSource random) {
            return 34 + random.nextInt(24);
        }
    }

    /** Wurzelwald: Unter jedem in der Nähe brechen Wurzeln hervor – und noch ein paar daneben. */
    final class Roots extends Art {
        Roots() {
            super("roots", Act.ROOTS, 4);
        }

        @Override
        public boolean ready(LivingEntity target, double distance) {
            return distance > 3.0 && distance < 18.0;
        }

        @Override
        public void tick(ServerLevel level, LivingEntity target, int t) {
            UrkriecherEntity giant = UrkriecherEntity.this;
            int breaks = Act.ROOTS.at("treffer");
            if (t < 14) {
                giant.face(target);
            }
            if (t < breaks && t % 4 == 0) {
                giant.earth(level, giant.position(), 40, 1.6, 0.12);
                giant.core.sound(SoundEvents.ROOTED_DIRT_BREAK, 1.6f, 0.5f);
            }
            int waves = giant.isEnraged() ? 2 : 1;
            for (int w = 0; w < waves; w++) {
                if (t != breaks - RootSnare.WARNS / 2 + w * 16) {
                    continue;
                }
                for (LivingEntity victim : giant.core.foesAround(giant.position(), 18.0, 5.0, 5.0)) {
                    if (!(victim instanceof Player) && victim != target && victim.distanceToSqr(giant) > 100.0) {
                        continue;                                                      // nicht jede Kuh am Waldrand
                    }
                    Vec3 at = Motion.ahead(victim, 6.0);
                    RootSnare.rise(level, giant, at, 1.25f, 1.5f);
                    for (int i = 0; i < 3; i++) {
                        double a = giant.random.nextDouble() * Mth.TWO_PI;
                        double r = 2.2 + giant.random.nextDouble() * 2.6;
                        RootSnare.rise(level, giant, at.add(Math.cos(a) * r, 0.0, Math.sin(a) * r), 1.0f, 1.5f);
                    }
                }
            }
        }

        @Override
        public int recharge(RandomSource random) {
            return 170 + random.nextInt(60);
        }
    }

    /** Samenregen: Lampensamen fliegen aus der Krone, die ersten genau auf ihr Ziel, die anderen ringsum. */
    final class Seeds extends Art {
        private int thrown;

        Seeds() {
            super("seeds", Act.SEEDS, 4);
        }

        @Override
        public boolean ready(LivingEntity target, double distance) {
            return distance > 5.0 && distance < 26.0 && UrkriecherEntity.this.hasLineOfSight(target);
        }

        @Override
        public void start(ServerLevel level, LivingEntity target) {
            super.start(level, target);
            this.thrown = 0;
        }

        @Override
        public void tick(ServerLevel level, LivingEntity target, int t) {
            UrkriecherEntity giant = UrkriecherEntity.this;
            giant.face(target);
            int every = giant.isEnraged() ? 2 : 3;
            if (t < Act.SEEDS.at("los") || t > Act.SEEDS.at("ende") || (t - Act.SEEDS.at("los")) % every != 0) {
                return;
            }
            RandomSource random = giant.random;
            Vec3 from = giant.position().add((random.nextDouble() - 0.5) * 2.2, giant.getBbHeight() * (0.8 + 0.25 * random.nextDouble()), (random.nextDouble() - 0.5) * 2.2);
            double wide = this.thrown % 3 == 0 ? 0.6 : 5.0;
            double a = random.nextDouble() * Mth.TWO_PI;
            double r = Math.sqrt(random.nextDouble()) * wide;
            Vec3 to = Motion.ahead(target, 14.0).add(Math.cos(a) * r, 0.1, Math.sin(a) * r);
            CreeperShot.lob(level, giant, CreeperShot.Kind.LAMP, from, to, SEED_DAMAGE, 2.7);
            this.thrown++;
            giant.core.sound(SoundEvents.CAVE_VINES_PICK_BERRIES, 1.6f, 0.6f);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.OAK_LEAVES.defaultBlockState()), from.x, from.y, from.z, 14, 0.6, 0.4, 0.6, 0.08);
        }

        @Override
        public int recharge(RandomSource random) {
            return 130 + random.nextInt(60);
        }
    }

    /** Gebrüll: Es wirft alle zurück, und aus dem Boden brechen Waldkriecher. */
    final class Roar extends Art {
        Roar() {
            super("roar", Act.ROAR, 3);
        }

        @Override
        public boolean ready(LivingEntity target, double distance) {
            return distance < 20.0 && UrkriecherEntity.this.level() instanceof ServerLevel level && UrkriecherEntity.this.core.minionCount(level) == 0;
        }

        @Override
        public void tick(ServerLevel level, LivingEntity target, int t) {
            UrkriecherEntity giant = UrkriecherEntity.this;
            int roars = Act.ROAR.at("los");
            if (t < 16) {
                giant.face(target);
            }
            if (t == roars - 4) {
                giant.core.sound(ModSounds.URKRIECHER_ROAR.get(), 3.2f, 1.0f);
            }
            if (t == roars) {
                giant.shake(level, 0.8f, 24);
                for (LivingEntity victim : giant.core.foesAround(giant.position(), 10.0, 3.0, 5.0)) {
                    MiniBossCore.knock(victim, giant.position(), 1.5 * (1.15 - victim.distanceTo(giant) / 12.0), 0.35);
                    victim.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 90, 0, false, true), giant);
                }
                int count = giant.isEnraged() ? 3 : 2;
                for (int i = 0; i < count; i++) {
                    giant.call(level, target, i * Mth.TWO_PI / count + giant.random.nextFloat());
                }
            }
            if (t > roars && t < roars + 26 && t % 3 == 0) {
                Vec3 mouth = giant.position().add(giant.forward().scale(1.9)).add(0.0, giant.getBbHeight() * 0.72, 0.0);
                Vec3 out = giant.forward();
                for (int i = 0; i < 5; i++) {
                    level.sendParticles(ParticleTypes.CLOUD, mouth.x, mouth.y, mouth.z, 0, out.x + (giant.random.nextDouble() - 0.5) * 0.9, out.y + (giant.random.nextDouble() - 0.3) * 0.5,
                            out.z + (giant.random.nextDouble() - 0.5) * 0.9, 0.5);
                }
            }
            if (t == roars + 12) {
                giant.rouse(level, target);
            }
        }

        @Override
        public int recharge(RandomSource random) {
            return 460 + random.nextInt(160);
        }
    }

    /** Einer seiner Kleinen liegt hier schon in der Erde. */
    private void call(ServerLevel level, LivingEntity target, double angle) {
        PlantCreeper small = ModEntities.CREEPER.get().create(level, EntitySpawnReason.MOB_SUMMONED);
        if (small == null) {
            return;
        }
        small.setLook(PlantCreeper.Look.WALD);
        for (int i = 0; i < 8; i++) {
            double r = 4.0 + this.random.nextDouble() * 3.5;
            Vec3 at = Aftermath.floor(level, this.position().add(Math.cos(angle + i * 0.7) * r, 1.5, Math.sin(angle + i * 0.7) * r));
            if (Math.abs(at.y - this.getY()) < 4.0 && level.noCollision(small, small.getDimensions(small.getPose()).makeBoundingBox(at))) {
                small.snapTo(at.x, at.y, at.z, this.random.nextFloat() * 360.0f, 0.0f);
                small.setHealth(small.getMaxHealth() * 0.6f);
                level.addFreshEntity(small);
                small.motor().hide(true);
                this.core.addMinion(small);
                this.earth(level, at, 40, 0.5, 0.15);
                return;
            }
        }
    }

    private void rouse(ServerLevel level, LivingEntity target) {
        for (PlantCreeper small : level.getEntitiesOfClass(PlantCreeper.class, this.getBoundingBox().inflate(12.0), this.core::isMinion)) {
            small.motor().rise(target);
        }
    }
}
