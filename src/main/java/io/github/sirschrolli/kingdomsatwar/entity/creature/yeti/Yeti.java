package io.github.sirschrolli.kingdomsatwar.entity.creature.yeti;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.registry.ModTags;
import io.github.sirschrolli.kingdomsatwar.world.snowstorm.Snowstorm;
import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Der Yeti (seit 3.4.3): der Schneemensch der Gletscher – ein gebeugter, zottiger Riese mit langen Armen, der auf den Frostgipfeln, den
 * Eis- und Zackengipfeln, an den verschneiten Hängen und bei den Eiszapfen haust. Sonst nur nachts und selten, im Schneesturm
 * ({@link Snowstorm}) aber auch am Tag, und dann ist er schneller. Er lebt allein – nie zwei nahe beieinander.
 *
 * <p>Wen er sieht, den warnt er zuerst: Er richtet sich auf, trommelt sich auf die Brust und brüllt ({@link RoarGoal}). Dann kommt er –
 * und aus der Ferne reißt er einen Brocken Eis aus dem Boden, stemmt ihn über den Kopf und schleudert ihn im Bogen ({@link ThrowGoal},
 * {@link IceChunk}): Wer getroffen wird, nimmt Schaden, wird langsamer und friert. Ganz nah schlägt er mit beiden Fäusten zu. Die Kälte
 * kann ihm nichts anhaben (er friert nicht und sinkt im Pulverschnee nicht ein), Feuer aber setzt ihm doppelt zu – fast.
 */
public class Yeti extends Monster {
    public static final byte EVENT_ROAR = 101;
    public static final byte EVENT_SLAM = 102;
    public static final byte EVENT_GRAB = 103;
    public static final byte EVENT_THROW = 104;
    /** So lange brüllt er und trommelt sich auf die Brust (Ticks). */
    public static final int ROAR_TICKS = 44;
    /** Der Wurf: bücken (nach {@link #RIP} Ticks reißt er den Brocken heraus), aufrichten und zielen, werfen ({@link #RELEASE}), nachsehen. */
    public static final int RIP = 8;
    public static final int RELEASE = 26;
    public static final int THROW_END = 36;
    /** Wie nah (Blöcke) er mindestens und höchstens sein muss, um zu werfen. */
    public static final double THROW_MIN = 6.0;
    public static final double THROW_MAX = 24.0;
    /** Der Schaden seines Eisbrockens. */
    public static final float CHUNK_DAMAGE = 7.0f;
    /** Im Schneesturm ein Viertel schneller. */
    public static final Identifier STORM_SPEED = KingdomsAtWar.id("yeti_storm");
    public static final double STORM_BONUS = 0.25;
    /** So viel mehr Schaden nimmt er von Feuer. */
    public static final float FIRE_WEAKNESS = 1.5f;
    private static final EntityDataAccessor<Boolean> DATA_HOLDING = SynchedEntityData.defineId(Yeti.class, EntityDataSerializers.BOOLEAN);

    public final AnimationState roarAnimation = new AnimationState();
    public final AnimationState slamAnimation = new AnimationState();
    public final AnimationState grabAnimation = new AnimationState();
    public final AnimationState throwAnimation = new AnimationState();
    private int throwCooldown;
    private int roarCooldown;
    private @Nullable UUID warned;

    public Yeti(EntityType<? extends Yeti> type, Level level) {
        super(type, level);
        this.xpReward = 25;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 60.0)
                .add(Attributes.MOVEMENT_SPEED, 0.26)
                .add(Attributes.ATTACK_DAMAGE, 8.0)
                .add(Attributes.ATTACK_KNOCKBACK, 1.2)
                .add(Attributes.ARMOR, 4.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new RoarGoal(this));
        this.goalSelector.addGoal(2, new ThrowGoal(this));
        this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.2, true));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0f));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, SoldierEntity.class, true));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_HOLDING, false);
    }

    /** Hält er gerade einen Eisbrocken über dem Kopf? */
    public boolean isHolding() {
        return this.entityData.get(DATA_HOLDING);
    }

    public void setHolding(boolean holding) {
        this.entityData.set(DATA_HOLDING, holding);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        if (this.throwCooldown > 0) {
            this.throwCooldown--;
        }
        if (this.roarCooldown > 0) {
            this.roarCooldown--;
        }
        if (this.tickCount % 20 == 3) {
            this.storm(Snowstorm.at(level, this.blockPosition()));
        }
    }

    /** Im Schneesturm ist er in seinem Element: ein Viertel schneller. */
    private void storm(boolean storm) {
        AttributeInstance speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) {
            return;
        }
        boolean fast = speed.hasModifier(STORM_SPEED);
        if (storm && !fast) {
            speed.addTransientModifier(new AttributeModifier(STORM_SPEED, STORM_BONUS, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        } else if (!storm && fast) {
            speed.removeModifier(STORM_SPEED);
        }
    }

    /** Ist er im Schneesturm schneller (für die Spieltests)? */
    public boolean isStormSpeed() {
        AttributeInstance speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
        return speed != null && speed.hasModifier(STORM_SPEED);
    }

    // ------------------------------------------------------------------ Kälte und Feuer

    @Override
    public boolean canFreeze() {
        return false;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.is(DamageTypeTags.IS_FIRE)) {
            amount *= FIRE_WEAKNESS;
        }
        return super.hurtServer(level, source, amount);
    }

    // ------------------------------------------------------------------ Schläge

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        level.broadcastEntityEvent(this, EVENT_SLAM);
        this.playSound(ModSounds.YETI_THROW.get(), 1.0f, 0.75f + this.random.nextFloat() * 0.1f);
        return super.doHurtTarget(level, target);
    }

    @Override
    public void handleEntityEvent(byte id) {
        switch (id) {
            case EVENT_ROAR -> this.roarAnimation.start(this.tickCount);
            case EVENT_SLAM -> this.slamAnimation.start(this.tickCount);
            case EVENT_GRAB -> this.grabAnimation.start(this.tickCount);
            case EVENT_THROW -> this.throwAnimation.start(this.tickCount);
            default -> super.handleEntityEvent(id);
        }
    }

    /** Hat er {@code entity} schon brüllend gewarnt? */
    public boolean warned(Entity entity) {
        return entity.getUUID().equals(this.warned);
    }

    /** Brüllt und trommelt sich auf die Brust (für die Vorführung). */
    public void roar(ServerLevel level) {
        level.broadcastEntityEvent(this, EVENT_ROAR);
        this.playSound(ModSounds.YETI_ROAR.get(), 3.0f, this.getVoicePitch());
        this.roarCooldown = 400;
    }

    /** Reißt einen Eisbrocken aus dem Boden und stemmt ihn über den Kopf. */
    public IceChunk rip(ServerLevel level) {
        IceChunk chunk = new IceChunk(level, this);
        level.addFreshEntity(chunk);
        this.setHolding(true);
        BlockPos below = this.blockPosition().below();
        BlockState ground = level.getBlockState(below);
        if (!ground.isAir()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), this.getX(), this.getY() + 0.1, this.getZ(), 30, 0.6, 0.1,
                    0.6, 0.15);
        }
        level.sendParticles(ParticleTypes.SNOWFLAKE, this.getX(), this.getY() + 0.3, this.getZ(), 14, 0.6, 0.2, 0.6, 0.05);
        this.playSound(SoundEvents.GLASS_BREAK, 1.0f, 0.5f);
        return chunk;
    }

    /** Schleudert den Brocken im Bogen nach {@code to}: je weiter, desto kräftiger. */
    public void hurl(ServerLevel level, IceChunk chunk, Vec3 to) {
        double flat = Math.sqrt(chunk.distanceToSqr(to.x, chunk.getY(), to.z));
        chunk.lob(to, Mth.clamp(0.78 + flat * 0.03, 0.85, 1.45));
        this.setHolding(false);
        level.broadcastEntityEvent(this, EVENT_THROW);
        this.playSound(ModSounds.YETI_THROW.get(), 1.6f, this.getVoicePitch());
    }

    // ------------------------------------------------------------------ Spawnregeln

    /**
     * Unter freiem Himmel auf Schnee, Eis oder Fels, nie zwei Yetis in 64 Blöcken. Im Schneesturm auch am Tag (jeder dritte Versuch),
     * sonst nur im Dunkeln und selten (jeder achte).
     */
    public static boolean checkYetiSpawnRules(EntityType<? extends Monster> type, ServerLevelAccessor level, EntitySpawnReason reason,
            BlockPos pos, RandomSource random) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            return false;
        }
        if (EntitySpawnReason.isSpawner(reason)) {
            return Monster.checkMonsterSpawnRules(type, level, reason, pos, random);
        }
        if (!level.canSeeSky(pos) || !level.getBlockState(pos.below()).is(ModTags.Blocks.YETI_GROUND)
                || !level.getEntitiesOfClass(Yeti.class, new AABB(pos).inflate(64.0)).isEmpty()) {
            return false;
        }
        if (Snowstorm.at(level.getLevel(), pos)) {
            return random.nextInt(3) == 0 && Mob.checkMobSpawnRules(type, level, reason, pos, random);
        }
        return random.nextInt(8) == 0 && Monster.checkMonsterSpawnRules(type, level, reason, pos, random);
    }

    // ------------------------------------------------------------------ Klänge

    /** Seit 4.0.0 hört man große Wesen weiter: den Yeti auf gut 20 Blöcke. */
    @Override
    protected float getSoundVolume() {
        return 1.3f;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return ModSounds.YETI_AMBIENT.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 200;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.YETI_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.YETI_DEATH.get();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        super.playStepSound(pos, state);
        this.playSound(ModSounds.YETI_STEP.get(), 0.7f, 0.9f + this.random.nextFloat() * 0.15f);
    }

    @Override
    public float getVoicePitch() {
        return 0.9f + (this.random.nextFloat() - 0.5f) * 0.1f;
    }

    // ------------------------------------------------------------------ Ziele

    /** Wen er zum ersten Mal sieht, den warnt er: aufrichten, auf die Brust trommeln, brüllen. */
    static final class RoarGoal extends Goal {
        private final Yeti yeti;
        private int ticks;

        RoarGoal(Yeti yeti) {
            this.yeti = yeti;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.yeti.getTarget();
            return this.yeti.roarCooldown <= 0 && target != null && target.isAlive() && !target.getUUID().equals(this.yeti.warned)
                    && this.yeti.distanceToSqr(target) > 4.5 * 4.5 && this.yeti.hasLineOfSight(target);
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity target = this.yeti.getTarget();
            return this.ticks < ROAR_TICKS && target != null && target.isAlive();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            this.ticks = 0;
            this.yeti.getNavigation().stop();
            LivingEntity target = this.yeti.getTarget();
            if (target != null) {
                this.yeti.warned = target.getUUID();
            }
            if (this.yeti.level() instanceof ServerLevel level) {
                this.yeti.roar(level);
            }
        }

        @Override
        public void tick() {
            this.ticks++;
            LivingEntity target = this.yeti.getTarget();
            if (target != null) {
                this.yeti.getLookControl().setLookAt(target, 30.0f, 30.0f);
            }
            // bei jedem Schlag auf die Brust stiebt der Schnee aus dem Fell
            if (this.ticks >= 10 && this.ticks <= 34 && this.ticks % 6 == 4 && this.yeti.level() instanceof ServerLevel level) {
                level.sendParticles(ParticleTypes.SNOWFLAKE, this.yeti.getX(), this.yeti.getY(0.72), this.yeti.getZ(), 10, 0.5, 0.3, 0.5, 0.04);
            }
        }
    }

    /** Aus der Ferne: einen Brocken Eis aus dem Boden reißen, über den Kopf stemmen, zielen – und im Bogen schleudern. */
    static final class ThrowGoal extends Goal {
        private final Yeti yeti;
        private int ticks;
        private @Nullable IceChunk chunk;

        ThrowGoal(Yeti yeti) {
            this.yeti = yeti;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.yeti.getTarget();
            if (this.yeti.throwCooldown > 0 || target == null || !target.isAlive() || !this.yeti.onGround()) {
                return false;
            }
            double distance = this.yeti.distanceTo(target);
            return distance >= THROW_MIN && distance <= THROW_MAX && this.yeti.hasLineOfSight(target);
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity target = this.yeti.getTarget();
            return this.ticks < THROW_END && (this.ticks >= RELEASE || target != null && target.isAlive());
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            this.ticks = 0;
            this.chunk = null;
            this.yeti.getNavigation().stop();
            this.yeti.level().broadcastEntityEvent(this.yeti, EVENT_GRAB);
        }

        @Override
        public void tick() {
            this.ticks++;
            LivingEntity target = this.yeti.getTarget();
            if (target != null) {
                this.yeti.getLookControl().setLookAt(target, 30.0f, 30.0f);
            }
            if (!(this.yeti.level() instanceof ServerLevel level)) {
                return;
            }
            if (this.ticks == RIP) {
                this.chunk = this.yeti.rip(level);
            } else if (this.ticks == RELEASE) {
                IceChunk held = this.chunk;
                this.chunk = null;
                if (held != null && held.isAlive() && target != null) {
                    this.yeti.hurl(level, held, target.position().add(0.0, 0.2, 0.0));
                } else {
                    if (held != null && held.isAlive()) {
                        held.shatter(level);
                    }
                    this.yeti.setHolding(false);
                }
            }
        }

        @Override
        public void stop() {
            IceChunk held = this.chunk;
            this.chunk = null;
            if (held != null && held.isAlive() && held.isHeld() && this.yeti.level() instanceof ServerLevel level) {
                held.shatter(level);
            }
            this.yeti.setHolding(false);
            this.yeti.throwCooldown = 50 + this.yeti.getRandom().nextInt(50);
        }
    }
}
