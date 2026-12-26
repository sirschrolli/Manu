package io.github.sirschrolli.kingdomsatwar.entity.creature.mammoth;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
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
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.equine.AbstractChestedHorse;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Das Mammut (seit 3.4.4): ein Wollhaarmammut, gut drei Blöcke hoch, in Herden auf den verschneiten Ebenen, in der verschneiten Taiga,
 * in den Hainen der Berge und bei den Eiszapfen. Friedlich – wer aber eines angreift, den greift die ganze Herde an: Sie senken die
 * Stoßzähne, stürmen los und trampeln ihn nieder ({@link ChargeGoal}); die Kälber fliehen.
 *
 * <p>Zähmen wie ein Pferd (aufsitzen, bis es sich fügt; Futter macht es zahmer). Gezähmt trägt es einen Sattel mit zwei Plätzen – zwei
 * Reiter hintereinander – und mit einer Truhe Packtaschen für 15 Stapel. Es ist langsamer als ein Pferd, aber kaum aufzuhalten: Es
 * steigt anderthalb Blöcke hoch, friert nicht und läuft über Pulverschnee. Springen kann es nicht – die Sprungtaste lässt es stattdessen
 * losstürmen ({@link #executeRidersJump}): Was ihm an Feinden in den Weg kommt, trampelt es nieder.
 */
public class Mammoth extends AbstractChestedHorse {
    public static final byte EVENT_TRUMPET = 105;
    public static final byte EVENT_STOMP = 106;
    /** So lange (Ticks) dauert ein Ansturm, und so lange ist danach Pause. */
    public static final int STAMPEDE_TICKS = 20;
    public static final int STAMPEDE_COOLDOWN = 60;
    /** So viel schneller trägt es seinen Reiter im Ansturm. */
    private static final float STAMPEDE_SPEED = 1.8f;
    /** Der Schaden, wenn es jemanden niedertrampelt. */
    public static final float TRAMPLE_DAMAGE = 10.0f;
    /** So viele Feinde muss ein einziger Ansturm niedertrampeln für den Erfolg. */
    public static final int STAMPEDE_GOAL = 3;
    private static final float MIN_HEALTH = 64.0f;
    private static final float MAX_HEALTH = 76.0f;
    private static final double MIN_SPEED = 0.18;
    private static final double MAX_SPEED = 0.22;
    private static final EntityDataAccessor<Boolean> DATA_CHARGING = SynchedEntityData.defineId(Mammoth.class, EntityDataSerializers.BOOLEAN);

    public final AnimationState trumpetAnimation = new AnimationState();
    public final AnimationState stompAnimation = new AnimationState();
    private int stampede;
    private int stampedeCooldown;
    private int chargeCooldown;
    private final Set<UUID> trampled = new HashSet<>();

    public Mammoth(EntityType<? extends Mammoth> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createBaseChestedHorseAttributes()
                .add(Attributes.MAX_HEALTH, 70.0)
                .add(Attributes.MOVEMENT_SPEED, 0.2)
                .add(Attributes.JUMP_STRENGTH, 0.5)
                .add(Attributes.ATTACK_DAMAGE, TRAMPLE_DAMAGE)
                .add(Attributes.ATTACK_KNOCKBACK, 2.0)
                .add(Attributes.ARMOR, 4.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
                .add(Attributes.FOLLOW_RANGE, 24.0)
                .add(Attributes.STEP_HEIGHT, 1.5);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_CHARGING, false);
    }

    @Override
    protected void addBehaviourGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new ChargeGoal());
        // die Kälber fliehen, die Großen stellen sich
        this.goalSelector.addGoal(1, new PanicGoal(this, 1.5) {
            @Override
            public boolean canUse() {
                return Mammoth.this.isBaby() && super.canUse();
            }
        });
        this.goalSelector.addGoal(3, new TemptGoal(this, 1.2, stack -> stack.is(Items.HAY_BLOCK) || stack.is(Items.WHEAT)
                || stack.is(ItemTags.HORSE_TEMPT_ITEMS), false));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this) {
            @Override
            public boolean canUse() {
                return !Mammoth.this.isBaby() && !Mammoth.this.isTamed() && super.canUse();
            }

            /** Die Herde hilft – aber nur die wilden Großen, nicht die zahmen und nicht die Kälber. */
            @Override
            protected void alertOther(Mob other, LivingEntity target) {
                if (other instanceof Mammoth mammoth && !mammoth.isTamed() && !mammoth.isBaby()) {
                    super.alertOther(other, target);
                }
            }
        }.setAlertOthers());
    }

    @Override
    protected void randomizeAttributes(RandomSource random) {
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(MIN_HEALTH + random.nextFloat() * (MAX_HEALTH - MIN_HEALTH));
        this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(MIN_SPEED + random.nextDouble() * (MAX_SPEED - MIN_SPEED));
    }

    @Override
    protected void setOffspringAttributes(AgeableMob partner, AbstractHorse baby) {
        baby.getAttribute(Attributes.MAX_HEALTH).setBaseValue(createOffspringAttribute(this.getAttributeBaseValue(Attributes.MAX_HEALTH),
                partner.getAttributeBaseValue(Attributes.MAX_HEALTH), MIN_HEALTH, MAX_HEALTH, this.random));
        baby.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(createOffspringAttribute(
                this.getAttributeBaseValue(Attributes.MOVEMENT_SPEED), partner.getAttributeBaseValue(Attributes.MOVEMENT_SPEED), MIN_SPEED,
                MAX_SPEED, this.random));
    }

    // ------------------------------------------------------------------ Zustand

    /** Stürmt es gerade los (mit gesenkten Stoßzähnen)? */
    public boolean isCharging() {
        return this.entityData.get(DATA_CHARGING);
    }

    public void setCharging(boolean charging) {
        this.entityData.set(DATA_CHARGING, charging);
    }

    /**
     * Die Zeitgeber laufen auf beiden Seiten: Reitet ein Spieler, bewegt sein Client das Mammut (dort zählen Ansturm und Pause für Schub,
     * Tempo und den Sprungbalken), der Server trampelt nieder.
     */
    @Override
    public void tick() {
        super.tick();
        if (this.stampedeCooldown > 0) {
            this.stampedeCooldown--;
        }
        if (this.chargeCooldown > 0) {
            this.chargeCooldown--;
        }
        if (this.stampede > 0) {
            this.stampede--;
            if (this.level() instanceof ServerLevel level) {
                this.trample(level);
                if (this.stampede == 0) {
                    this.setCharging(false);
                }
            }
        }
        if (this.level().isClientSide() && this.isCharging() && this.onGround() && this.tickCount % 2 == 0) {
            BlockState below = this.level().getBlockState(this.blockPosition().below());
            if (!below.isAir()) {
                for (int i = 0; i < 3; i++) {
                    this.level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, below), this.getRandomX(0.8), this.getY() + 0.1,
                            this.getRandomZ(0.8), 0.0, 0.15, 0.0);
                }
            }
        }
    }

    @Override
    public void handleEntityEvent(byte id) {
        switch (id) {
            case EVENT_TRUMPET -> this.trumpetAnimation.start(this.tickCount);
            case EVENT_STOMP -> this.stompAnimation.start(this.tickCount);
            default -> super.handleEntityEvent(id);
        }
    }

    /** Es reckt den Rüssel und trompetet. */
    public void trumpet() {
        if (this.level() instanceof ServerLevel level) {
            level.broadcastEntityEvent(this, EVENT_TRUMPET);
            this.playSound(ModSounds.MAMMOTH_TRUMPET.get(), 2.2f, this.getVoicePitch());
        }
    }

    @Override
    public void playAmbientSound() {
        if (!this.isBaby() && this.random.nextInt(5) == 0) {
            this.trumpet();
            return;
        }
        super.playAmbientSound();
    }

    // ------------------------------------------------------------------ Reiten: zwei Plätze, kein Sprung, sondern ein Ansturm

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return this.getPassengers().size() < (this.isSaddled() ? 2 : 1);
    }

    /** Ein zweiter Reiter: Ist es gesattelt und sitzt schon jemand oben, steigt man hinter ihm auf (sonst wie beim Pferd). */
    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (this.isVehicle() && this.isSaddled() && !this.isBaby() && this.getPassengers().size() < 2 && !this.hasPassenger(player)
                && !player.isSecondaryUseActive()) {
            this.doPlayerRide(player);
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    /** Die beiden Sitze des Sattels: vorn hoch auf dem Buckel (von dort sieht der Reiter über den Kopf), dahinter etwas tiefer. */
    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        int index = Math.max(this.getPassengers().indexOf(passenger), 0);
        double forward = index == 0 ? 0.42 : -0.2;
        double height = index == 0 ? 3.2 : 2.98;
        return new Vec3(0.0, height * scale, forward * scale).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
    }

    @Override
    public void onPlayerJump(int jumpAmount) {
        if (this.isSaddled() && this.stampedeCooldown <= 0 && this.onGround()) {
            super.onPlayerJump(jumpAmount);
        }
    }

    @Override
    public int getJumpCooldown() {
        return this.stampedeCooldown;
    }

    @Override
    protected void playJumpSound() {
        this.playSound(ModSounds.MAMMOTH_TRUMPET.get(), 1.8f, this.getVoicePitch());
    }

    /** Im Ansturm geht es nur vorwärts – und schneller als sonst. */
    @Override
    protected Vec3 getRiddenInput(Player controller, Vec3 selfInput) {
        return this.stampede > 0 ? new Vec3(controller.xxa * 0.3f, 0.0, 1.0) : super.getRiddenInput(controller, selfInput);
    }

    @Override
    protected float getRiddenSpeed(Player controller) {
        float speed = super.getRiddenSpeed(controller);
        return this.stampede > 0 ? speed * STAMPEDE_SPEED : speed;
    }

    /** Statt zu springen stürmt es los (wo es bewegt wird – beim Reiter auf seinem Client): ein kräftiger Schub nach vorn. */
    @Override
    protected void executeRidersJump(float amount, Vec3 input) {
        this.rush(amount);
        net.neoforged.neoforge.common.CommonHooks.onLivingJump(this);
    }

    /** Der Server erfährt vom Ansturm des Reiters: Jetzt trampelt es nieder, was ihm in den Weg kommt. */
    @Override
    public void handleStartJump(int jumpScale) {
        if (this.stampedeCooldown <= 0) {
            this.startTrampling();
        }
    }

    /** Ein Ansturm mit der Kraft {@code amount} (0..1) – nach vorn, wohin es schaut (ohne Spieler am Zügel, etwa im Test). */
    public void stampede(float amount) {
        this.rush(amount);
        this.startTrampling();
    }

    private void rush(float amount) {
        Vec3 ahead = Vec3.directionFromRotation(0.0f, this.getYRot());
        double push = 7.0 * Math.max(0.35f, amount) * this.getAttributeValue(Attributes.MOVEMENT_SPEED) * this.getBlockSpeedFactor();
        this.addDeltaMovement(ahead.scale(push).add(0.0, 0.08, 0.0));
        this.stampede = STAMPEDE_TICKS;
        this.stampedeCooldown = STAMPEDE_COOLDOWN;
        this.setCharging(true);
        this.needsSync = true;
    }

    private void startTrampling() {
        if (this.level() instanceof ServerLevel level) {
            this.stampede = STAMPEDE_TICKS;
            this.stampedeCooldown = STAMPEDE_COOLDOWN;
            this.trampled.clear();
            this.setCharging(true);
            level.broadcastEntityEvent(this, EVENT_STOMP);
            this.playJumpSound();
        }
    }

    /** Wen es im Ansturm trifft: Feinde vor ihm (Monster und wer es oder seinen Reiter angreift), jeden einmal. */
    private void trample(ServerLevel level) {
        Vec3 ahead = Vec3.directionFromRotation(0.0f, this.getYRot());
        AABB front = this.getBoundingBox().inflate(0.5, 0.0, 0.5).move(ahead.x * 1.1, 0.0, ahead.z * 1.1);
        LivingEntity rider = this.getControllingPassenger();
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, front, e -> e.isAlive() && e != this && !this.hasPassenger(e)
                && this.isFoe(e, rider))) {
            if (!this.trampled.add(victim.getUUID())) {
                continue;
            }
            if (victim.hurtServer(level, this.damageSources().mobAttack(this), TRAMPLE_DAMAGE)) {
                Vec3 away = victim.position().subtract(this.position()).multiply(1.0, 0.0, 1.0).normalize();
                victim.push(away.x * 0.9 + ahead.x * 0.6, 0.7, away.z * 0.9 + ahead.z * 0.6);
                victim.needsSync = true;
            }
            this.stomp(level, victim.blockPosition());
            if (this.trampled.size() >= STAMPEDE_GOAL && rider instanceof ServerPlayer player) {
                Achievements.grant(player, "adventure/mammoth_stampede");
            }
        }
    }

    /** Feinde: Monster, und wer es selbst oder seinen Reiter gerade angreift – nie Spieler, nie andere Mammuts. */
    private boolean isFoe(LivingEntity entity, @Nullable LivingEntity rider) {
        if (entity instanceof Player || entity instanceof Mammoth) {
            return false;
        }
        if (entity instanceof Enemy) {
            return true;
        }
        return entity instanceof Mob mob && mob.getTarget() != null && (mob.getTarget() == this || mob.getTarget() == rider);
    }

    /** Der Boden bebt: Erdbrocken fliegen, ein dumpfer Schlag. */
    private void stomp(ServerLevel level, BlockPos at) {
        BlockState ground = level.getBlockState(at.below());
        if (!ground.isAir()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.getX() + 0.5, at.getY() + 0.2, at.getZ() + 0.5, 18,
                    0.5, 0.2, 0.5, 0.15);
        }
        this.playSound(ModSounds.MAMMOTH_STOMP.get(), 1.4f, 0.85f + this.random.nextFloat() * 0.15f);
    }

    // ------------------------------------------------------------------ der Ansturm der wilden Herde

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hit = super.doHurtTarget(level, target);
        if (hit && target instanceof LivingEntity living) {
            Vec3 push = living.position().subtract(this.position()).multiply(1.0, 0.0, 1.0).normalize();
            living.push(push.x * 1.1, 0.5, push.z * 1.1);
        }
        level.broadcastEntityEvent(this, EVENT_STOMP);
        this.stomp(level, target.blockPosition());
        return hit;
    }

    /** Eine Herde, die angegriffen wurde: Die Großen senken die Stoßzähne, stürmen auf den Angreifer los und trampeln ihn nieder. */
    final class ChargeGoal extends Goal {
        private int pathDelay;
        private int ticks;

        ChargeGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            Mammoth mammoth = Mammoth.this;
            LivingEntity target = mammoth.getTarget();
            return !mammoth.isBaby() && !mammoth.isTamed() && !mammoth.isVehicle() && target != null && target.isAlive()
                    && mammoth.chargeCooldown <= 0;
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity target = Mammoth.this.getTarget();
            return target != null && target.isAlive() && this.ticks < 200 && !Mammoth.this.isVehicle()
                    && Mammoth.this.distanceToSqr(target) < 28.0 * 28.0;
        }

        @Override
        public void start() {
            this.pathDelay = 0;
            this.ticks = 0;
            Mammoth.this.setCharging(true);
            Mammoth.this.trumpet();
        }

        @Override
        public void stop() {
            Mammoth.this.setCharging(false);
            Mammoth.this.getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            Mammoth mammoth = Mammoth.this;
            LivingEntity target = mammoth.getTarget();
            if (target == null) {
                return;
            }
            this.ticks++;
            mammoth.getLookControl().setLookAt(target, 30.0f, 30.0f);
            if (--this.pathDelay <= 0) {
                this.pathDelay = 5;
                mammoth.getNavigation().moveTo(target, 1.9);
            }
            double reach = mammoth.getBbWidth() * 0.5 + target.getBbWidth() * 0.5 + 0.9;
            if (mammoth.distanceToSqr(target) <= reach * reach) {
                mammoth.doHurtTarget((ServerLevel) mammoth.level(), target);
                mammoth.chargeCooldown = 50 + mammoth.getRandom().nextInt(30);
                Vec3 back = mammoth.position().subtract(target.position()).multiply(1.0, 0.0, 1.0).normalize().scale(0.3);
                mammoth.setDeltaMovement(mammoth.getDeltaMovement().add(back.x, 0.0, back.z));
                this.ticks = 200;
            }
        }
    }

    // ------------------------------------------------------------------ Futter, Zähmen, Junge

    @Override
    public boolean canMate(Animal partner) {
        return partner != this && partner instanceof Mammoth other && this.canParent() && other.canParent();
    }

    @Override
    public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        Mammoth calf = Legends.MAMMOTH.get().create(level, EntitySpawnReason.BREEDING);
        if (calf != null) {
            this.setOffspringAttributes(partner, calf);
        }
        return calf;
    }

    @Override
    public int getMaxTemper() {
        return 150;
    }

    @Override
    public int getInventoryColumns() {
        return this.hasChest() ? 5 : 0;
    }

    @Override
    protected boolean canPerformRearing() {
        return false;
    }

    @Override
    public boolean canFreeze() {
        return false;
    }

    /** Auf Schnee, Gras und Erde, wo es hell genug ist. */
    public static boolean checkMammothSpawnRules(EntityType<Mammoth> type, LevelAccessor level, EntitySpawnReason reason, BlockPos pos,
            RandomSource random) {
        BlockState below = level.getBlockState(pos.below());
        boolean ground = below.is(BlockTags.SNOW) || below.is(BlockTags.DIRT) || below.is(BlockTags.ANIMALS_SPAWNABLE_ON);
        return ground && (EntitySpawnReason.ignoresLightRequirements(reason) || level.getRawBrightness(pos, 0) > 8);
    }

    // ------------------------------------------------------------------ Geräusche

    /** Seit 4.0.0 hört man große Wesen weiter: ein ausgewachsenes Mammut auf gut 25 Blöcke (ein Kalb wie ein Pferd). */
    @Override
    protected float getSoundVolume() {
        return this.isBaby() ? 0.8f : 1.6f;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return ModSounds.MAMMOTH_AMBIENT.get();
    }

    @Override
    protected @Nullable SoundEvent getAngrySound() {
        return ModSounds.MAMMOTH_TRUMPET.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.MAMMOTH_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.MAMMOTH_DEATH.get();
    }

    @Override
    protected @Nullable SoundEvent getEatingSound() {
        return ModSounds.MAMMOTH_EAT.get();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(ModSounds.MAMMOTH_STEP.get(), 0.6f, 0.9f + this.random.nextFloat() * 0.15f);
    }

    @Override
    public float getVoicePitch() {
        return this.isBaby() ? 1.4f : 0.95f + (this.random.nextFloat() - 0.5f) * 0.1f;
    }
}
