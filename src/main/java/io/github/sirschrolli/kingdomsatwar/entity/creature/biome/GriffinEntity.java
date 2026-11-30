package io.github.sirschrolli.kingdomsatwar.entity.creature.biome;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.entity.RiderInput;
import io.github.sirschrolli.kingdomsatwar.entity.creature.Companions;
import io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.Comparator;
import java.util.EnumSet;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Greif der Felsschluchten (0.85). Er kreist hoch über den Schluchten und landet am liebsten auf den höchsten Felsnadeln;
 * dort sitzt er aufrecht wie ein Wappentier, die Schwingen angelegt. Hat er Hunger, stößt er aus der Höhe auf Hasen,
 * Hühner und Gürteltiere herab – die Fänge voran – und frisst die Beute, sobald er wieder gelandet ist. Menschen lässt er in
 * Ruhe, solange man ihn nicht angreift; wer es tut, den greift er immer wieder im Sturzflug an, am Boden mit den Krallen.
 * Wer ihm beim Ruhen zu nahe kommt, den warnt er mit einem Schrei. Er nimmt keinen Fallschaden.
 *
 * <p><b>Zähmen (seit 2.5.3):</b> Wer sich ihm geduckt nähert, kann ihm rohes Kaninchen- oder Hühnerfleisch reichen – meist frisst er
 * nur, selten ({@value #TAME_CHANCE}) nimmt er den Spender an. Wer aufrecht kommt, vor dem scheut er und fliegt auf. Ein gezähmter Greif
 * bleibt bei seinem Herrn: Er geht neben ihm her, fliegt ihm nach, wenn er weit fort ist, landet wieder neben ihm, sitzt auf Befehl
 * und stößt auf jeden herab, mit dem sein Herr kämpft. Mit einem <b>Sattel</b> trägt er ihn: am Boden wie ein Pferd, mit der
 * Sprungtaste hebt er ab und steigt; in der Luft fliegt er, wohin der Reiter schaut. Steil hinab wird es ein <b>Sturzflug</b>, und wen
 * er dabei trifft, den schlägt er mit den Fängen. Zwei gezähmte Greife, mit Fleisch gefüttert, bekommen ein Junges.
 */
public class GriffinEntity extends SoaringBird {
    public static final byte EVENT_SCREECH = 100;
    public static final byte EVENT_STRIKE = 101;
    public static final byte EVENT_SWIPE = 102;
    public static final byte EVENT_EAT = 103;
    /** Zwei Arten: der goldene Greif mit weißem Kopf und der Rostgreif der roten Schluchten. */
    public static final int VARIANTS = 2;
    /** So lange (Takte) ist er nach einer Mahlzeit satt. */
    public static final int FULL_TICKS = 4800;
    /** Schaden des Sturzflugs im Verhältnis zum Prankenhieb. */
    public static final float DIVE_FACTOR = 1.25f;
    /** Leben eines wilden und eines gezähmten Greifen. */
    public static final double WILD_HEALTH = 40.0;
    public static final double TAME_HEALTH = 50.0;
    /** Einer von so vielen Bissen zähmt ihn. */
    public static final int TAME_CHANCE = 6;
    /** Beschleunigung in der Luft mit Reiter (Blöcke je Takt²): gut zwanzig Blöcke je Sekunde, im Sturz mehr. */
    public static final float RIDDEN_FLY_ACCEL = 0.1f;
    /** Ein Sturzflug mit Reiter: so schnell sinkend und so schnell insgesamt (Blöcke je Takt). */
    public static final double DIVE_SINK = 0.45;
    public static final double DIVE_SPEED = 0.75;
    /** So lange (Takte) nach einem Zugriff aus dem Sturzflug, bis er wieder zuschlagen kann. */
    public static final int DIVE_COOLDOWN = 16;
    /** So hoch über dem Boden ist man „hoch zu Greif“. */
    public static final int HIGH_FLIGHT = 30;
    /** Der Sitz: so hoch über dem Boden und so weit hinter der Mitte (Blöcke). */
    public static final double SEAT_HEIGHT = 1.225;
    public static final double SEAT_BACK = 0.34;

    private static final EntityDataAccessor<Integer> DATA_VARIANT = SynchedEntityData.defineId(GriffinEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_DIVING = SynchedEntityData.defineId(GriffinEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_RESTING = SynchedEntityData.defineId(GriffinEntity.class,
            EntityDataSerializers.BOOLEAN);

    public final AnimationState screechAnimation = new AnimationState();
    public final AnimationState strikeAnimation = new AnimationState();
    public final AnimationState swipeAnimation = new AnimationState();
    public final AnimationState eatAnimation = new AnimationState();
    private int fullTicks;
    private int eatTicks;
    /** Hat Beute geschlagen und frisst, sobald er gelandet ist. */
    private boolean mealPending;
    /** Mit Reiter: wo er im letzten Takt war (daraus die Geschwindigkeit – die Bewegung macht der Client des Reiters). */
    private @Nullable Vec3 riddenFrom;
    /** Mit Reiter im Sturzflug (setzt das Zeichen „stürzt“, das sonst der Angriff aus der Luft setzt). */
    private boolean riddenDive;
    private int strikeCooldown;

    public GriffinEntity(EntityType<? extends GriffinEntity> type, Level level) {
        super(type, level);
        this.fullTicks = 600 + level.getRandom().nextInt(2400);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createAnimalAttributes()
                .add(Attributes.MAX_HEALTH, WILD_HEALTH)
                .add(Attributes.MOVEMENT_SPEED, 0.26)
                .add(Attributes.FLYING_SPEED, 0.6)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.ARMOR, 2.0)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.4)
                .add(Attributes.STEP_HEIGHT, 1.0)
                // im Sattel: die Kamera ein Stück weiter fort (die Schwingen sind fast fünf Blöcke breit)
                .add(Attributes.CAMERA_DISTANCE, 5.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_VARIANT, 0);
        builder.define(DATA_DIVING, false);
        builder.define(DATA_RESTING, false);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new SitWhenOrderedToGoal(this));
        this.goalSelector.addGoal(2, new StrikeGoal());
        this.goalSelector.addGoal(3, new OnGround(new MeleeAttackGoal(this, 1.25, true)));
        this.goalSelector.addGoal(4, new EatGoal());
        this.goalSelector.addGoal(5, new SettleGoal());
        this.goalSelector.addGoal(5, new LandGoal());
        this.goalSelector.addGoal(6, new AccompanyGoal());
        this.goalSelector.addGoal(7, new SoarGoal());
        this.goalSelector.addGoal(8, new TakeOffGoal());
        this.goalSelector.addGoal(9, new OnGround(new RestGoal()));
        this.goalSelector.addGoal(10, new OnGround(new WaterAvoidingRandomStrollGoal(this, 0.7, 0.001f) {
            {
                this.setInterval(240);
            }
        }));
        this.goalSelector.addGoal(11, new OnGround(new LookAtPlayerGoal(this, Player.class, 12.0f)));
        this.goalSelector.addGoal(12, new OnGround(new RandomLookAroundGoal(this)));
        this.targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
        this.targetSelector.addGoal(3, new HurtByTargetGoal(this));
        // auf der Jagd: Hasen, Hühner und Gürteltiere, wenn er hungrig ist (nur wild – ein gezähmter jagt, wen sein Herr bekämpft)
        this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Animal.class, 20, true, false,
                (target, level) -> isPrey(target)) {
            @Override
            public boolean canUse() {
                return !GriffinEntity.this.isTame() && GriffinEntity.this.fullTicks <= 0 && !GriffinEntity.this.mealPending && super.canUse();
            }
        });
    }

    /** Beute: Hasen, Hühner und Gürteltiere (auch die eigenen der Mod). */
    public static boolean isPrey(LivingEntity target) {
        return target instanceof Rabbit || target instanceof Chicken || target instanceof Armadillo;
    }

    // ------------------------------------------------------------------ Art und Flug

    @Override
    protected double cruiseSpeed() {
        return 0.5;
    }

    @Override
    protected double soarRadius() {
        return 20.0;
    }

    @Override
    protected double soarHeight() {
        return 16.0;
    }

    @Override
    protected int newAirBudget() {
        return 600 + this.random.nextInt(1200);
    }

    @Override
    protected int newGroundBudget() {
        return 900 + this.random.nextInt(2400);
    }

    @Override
    protected int landingSearchRadius() {
        return 24;
    }

    @Override
    protected boolean isGoodLandingSpot(BlockPos pos, BlockState ground) {
        if (ground.is(BlockTags.LEAVES) || !ground.isFaceSturdy(this.level(), pos.below(), Direction.UP) || !this.level().canSeeSky(pos)) {
            return false;
        }
        // Platz für den großen Leib
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = 0; dy <= 1; dy++) {
                    BlockState s = this.level().getBlockState(pos.offset(dx, dy, dz));
                    if (!s.isAir() && !s.canBeReplaced()) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    @Override
    protected double landingScore(BlockPos pos, BlockState ground) {
        // so hoch wie möglich: Felsnadeln, Grate, Klippenränder
        return super.landingScore(pos, ground) + pos.getY() * 0.8;
    }

    @Override
    protected boolean shouldFleeUpward() {
        return false;
    }

    // ------------------------------------------------------------------ Zustand

    public int getVariant() {
        return this.entityData.get(DATA_VARIANT);
    }

    public void setVariant(int variant) {
        this.entityData.set(DATA_VARIANT, Mth.clamp(variant, 0, VARIANTS - 1));
    }

    /** Im Sturzflug (Schwingen zurückgelegt, Fänge bereit). */
    public boolean isDiving() {
        return this.entityData.get(DATA_DIVING);
    }

    public void setDiving(boolean diving) {
        this.entityData.set(DATA_DIVING, diving);
    }

    /** Sitzt aufrecht und ruht (auf seinem Felsen). */
    public boolean isResting() {
        return this.entityData.get(DATA_RESTING);
    }

    public void setResting(boolean resting) {
        this.entityData.set(DATA_RESTING, resting);
    }

    public boolean isHungry() {
        return this.fullTicks <= 0;
    }

    /** Für Tests und die Vorführung: hungrig (oder satt) machen. */
    public void setHungry(boolean hungry) {
        this.fullTicks = hungry ? 0 : FULL_TICKS;
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData groupData) {
        this.setVariant(this.random.nextFloat() < 0.7f ? 0 : 1);
        this.anchor = this.position();
        return super.finalizeSpawn(level, difficulty, reason, groupData);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Variant", this.getVariant());
        output.putInt("FullTicks", this.fullTicks);
        output.putBoolean("Resting", this.isResting());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setVariant(input.getIntOr("Variant", 0));
        this.fullTicks = input.getIntOr("FullTicks", 0);
        this.setResting(input.getBooleanOr("Resting", false));
    }

    @Override
    public void setFlying(boolean flying) {
        super.setFlying(flying);
        if (flying) {
            this.setResting(false);
            this.setInSittingPose(false);
        } else {
            this.setDiving(false);
        }
    }

    // ------------------------------------------------------------------ Takt

    @Override
    public void tick() {
        super.tick();
        // in der Luft schlägt er beim Steigen hörbar mit den Schwingen
        if (this.level().isClientSide() && this.isFlying() && !this.isInWater() && this.getY() - this.yo > 0.04
                && (this.tickCount + this.getId()) % 18 == 0) {
            this.level().playLocalSound(this.getX(), this.getY(), this.getZ(), ModSounds.GRIFFIN_WINGS.get(), this.getSoundSource(),
                    this.isVehicle() ? 0.9f : 0.6f, 0.95f + this.random.nextFloat() * 0.1f, false);
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide()) {
            return;
        }
        if (this.fullTicks > 0) {
            this.fullTicks--;
        }
        if (this.strikeCooldown > 0) {
            this.strikeCooldown--;
        }
        if (this.eatTicks > 0) {
            this.eatTicks--;
            if (this.eatTicks % 14 == 0 && this.level() instanceof ServerLevel level) {
                Vec3 beak = this.position().add(Vec3.directionFromRotation(0.0f, this.yBodyRot).scale(1.3)).add(0.0, 0.25, 0.0);
                level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, Items.CHICKEN), beak.x, beak.y, beak.z, 5, 0.15, 0.05, 0.15, 0.04);
                this.playSound(ModSounds.GRIFFIN_GROWL.get(), 0.6f, 1.3f + this.random.nextFloat() * 0.2f);
            }
        }
        // nach dem Schlagen der Beute: landen und fressen
        if (this.mealPending && !this.isVehicle()) {
            if (this.isFlying()) {
                this.airBudget = Math.min(this.airBudget, this.airTicks + 20);
            } else if (this.onGround()) {
                this.mealPending = false;
                this.eatTicks = 70;
                this.heal(this.getMaxHealth() * 0.5f);
                this.level().broadcastEntityEvent(this, EVENT_EAT);
            }
        }
        if (this.getControllingPassenger() instanceof ServerPlayer rider) {
            this.tickRiddenOnServer(rider);
        } else {
            this.riddenFrom = null;
            if (this.riddenDive) {
                this.riddenDive = false;
                this.setDiving(false);
            }
        }
    }

    @Override
    public void handleEntityEvent(byte id) {
        switch (id) {
            case EVENT_SCREECH -> this.screechAnimation.start(this.tickCount);
            case EVENT_STRIKE -> this.strikeAnimation.start(this.tickCount);
            case EVENT_SWIPE -> this.swipeAnimation.start(this.tickCount);
            case EVENT_EAT -> this.eatAnimation.start(this.tickCount);
            default -> super.handleEntityEvent(id);
        }
    }

    /** Ein Schrei (mit erhobenem Kopf und gelüpften Schwingen). */
    public void screech() {
        this.playSound(ModSounds.GRIFFIN_SCREECH.get(), 2.0f, 0.9f + this.random.nextFloat() * 0.2f);
        this.level().broadcastEntityEvent(this, EVENT_SCREECH);
    }

    @Override
    public void playAmbientSound() {
        super.playAmbientSound();
        if (this.isFlying() && this.level() instanceof ServerLevel level) {
            level.broadcastEntityEvent(this, EVENT_SCREECH);
        }
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hit = super.doHurtTarget(level, target);
        level.broadcastEntityEvent(this, EVENT_SWIPE);
        this.playSound(ModSounds.GRIFFIN_STRIKE.get(), 1.0f, 1.0f + this.random.nextFloat() * 0.15f);
        return hit;
    }

    /** Der Treffer am Ende des Sturzflugs: die Fänge voran, mit Wucht. */
    void diveStrike(ServerLevel level, LivingEntity target) {
        float damage = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE) * DIVE_FACTOR;
        DamageSource source = this.damageSources().mobAttack(this);
        if (target.hurtServer(level, source, damage)) {
            Vec3 push = this.getDeltaMovement().multiply(1, 0, 1);
            if (push.lengthSqr() > 1.0e-4) {
                push = push.normalize();
                target.knockback(0.7, -push.x, -push.z, source, damage);
            }
        }
        level.broadcastEntityEvent(this, EVENT_STRIKE);
        this.playSound(ModSounds.GRIFFIN_STRIKE.get(), 1.4f, 0.85f + this.random.nextFloat() * 0.15f);
    }

    @Override
    public boolean killedEntity(ServerLevel level, LivingEntity entity, DamageSource source) {
        if (isPrey(entity)) {
            this.fullTicks = FULL_TICKS + this.random.nextInt(FULL_TICKS);
            this.mealPending = true;
            this.setTarget(null);
        }
        return super.killedEntity(level, entity, source);
    }

    @Override
    protected void onTakeOff() {
        this.setResting(false);
        this.playSound(ModSounds.GRIFFIN_WINGS.get(), 1.4f, 0.9f + this.random.nextFloat() * 0.15f);
    }

    // =====================================================================================
    // Zähmen, Füttern, Junge (2.5.3)
    // =====================================================================================

    /** Rohes Kaninchen- und Hühnerfleisch – das Fleisch seiner Beute. */
    @Override
    public boolean isFood(ItemStack stack) {
        return stack.is(Items.RABBIT) || stack.is(Items.CHICKEN);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!this.isTame()) {
            if (this.isFood(stack)) {
                if (this.level() instanceof ServerLevel level) {
                    this.offerFood(level, player, stack);
                }
                return InteractionResult.SUCCESS;
            }
            return super.mobInteract(player, hand);
        }
        if (!this.isOwnedBy(player)) {
            return super.mobInteract(player, hand);
        }
        if (this.isFood(stack) && this.getHealth() < this.getMaxHealth()) {
            if (this.level() instanceof ServerLevel level) {
                stack.consume(1, player);
                this.heal(6.0f);
                this.eatFromHand(level);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.isEmpty()) {
            if (!player.isSecondaryUseActive() && this.isSaddled() && !this.isBaby() && !this.isVehicle()) {
                if (!this.level().isClientSide()) {
                    this.mount(player);
                }
                return InteractionResult.SUCCESS;
            }
            if (!this.level().isClientSide()) {
                this.setOrderedToSit(!this.isOrderedToSit());
                this.jumping = false;
                this.navigation.stop();
                this.setTarget(null);
            }
            return InteractionResult.SUCCESS.withoutItem();
        }
        if (stack.is(Items.SADDLE) && this.isBaby()) {
            if (!this.level().isClientSide()) {
                player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.griffin.too_young", this.getDisplayName())
                        .withStyle(ChatFormatting.GRAY));
            }
            return InteractionResult.FAIL;
        }
        // Sattel (legt er selbst an), Schere (nimmt ihn ab), Futter zum Paaren, Leine …
        return super.mobInteract(player, hand);
    }

    /**
     * Ein wilder Greif und ein Stück Fleisch: Wer aufrecht kommt, vor dem scheut er (ein Schrei, und er fliegt auf); wer sich duckt,
     * dem frisst er aus der Hand – und nimmt ihn selten als seinen Herrn an.
     */
    private void offerFood(ServerLevel level, Player player, ItemStack stack) {
        if (this.getTarget() == player) {
            this.screech();
            return;
        }
        if (!player.isDiscrete()) {
            this.screech();
            if (!this.isBaby() && !this.isFlying()) {
                this.takeOff();
            }
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.griffin.shy").withStyle(ChatFormatting.GRAY));
            return;
        }
        stack.consume(1, player);
        this.eatFromHand(level);
        if (this.random.nextInt(TAME_CHANCE) == 0 && !net.neoforged.neoforge.event.EventHooks.onAnimalTame(this, player)) {
            this.tame(player);
            this.navigation.stop();
            this.setTarget(null);
            this.setResting(false);
            this.setOrderedToSit(!this.isFlying());
            level.broadcastEntityEvent(this, (byte) 7);
            Companions.welcome(player, this);
            if (player instanceof ServerPlayer server) {
                server.sendSystemMessage(Component.translatable("message.kingdomsatwar.griffin.tamed_hint").withStyle(ChatFormatting.GRAY));
            }
        } else {
            level.broadcastEntityEvent(this, (byte) 6);
        }
    }

    /** Ein Bissen aus der Hand: Fleischfetzen und ein zufriedenes Grollen. */
    private void eatFromHand(ServerLevel level) {
        Vec3 beak = this.position().add(Vec3.directionFromRotation(0.0f, this.yBodyRot).scale(1.1)).add(0.0, 1.3, 0.0);
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, Items.RABBIT), beak.x, beak.y, beak.z, 6, 0.12, 0.08, 0.12, 0.05);
        this.playSound(ModSounds.GRIFFIN_GROWL.get(), 0.8f, 1.25f + this.random.nextFloat() * 0.15f);
        level.broadcastEntityEvent(this, EVENT_EAT);
    }

    @Override
    protected void applyTamingSideEffects() {
        AttributeInstance health = this.getAttribute(Attributes.MAX_HEALTH);
        if (health == null) {
            return;
        }
        if (this.isTame()) {
            health.setBaseValue(TAME_HEALTH);
            this.setHealth((float) TAME_HEALTH);
            this.setResting(false);
        } else {
            health.setBaseValue(WILD_HEALTH);
        }
    }

    @Override
    public boolean wantsToAttack(LivingEntity target, LivingEntity owner) {
        return Companions.wantsToAttack(target, owner);
    }

    @Override
    protected boolean canFlyToOwner() {
        return !this.isBaby();
    }

    @Override
    public boolean canMate(Animal other) {
        return other != this && other instanceof GriffinEntity griffin && this.isTame() && griffin.isTame() && this.isInLove()
                && griffin.isInLove() && !this.isInSittingPose() && !griffin.isInSittingPose();
    }

    @Override
    public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        GriffinEntity chick = BiomeBeasts.GRIFFIN.get().create(level, EntitySpawnReason.BREEDING);
        if (chick != null) {
            chick.setVariant(this.random.nextBoolean() || !(partner instanceof GriffinEntity other) ? this.getVariant() : other.getVariant());
            if (this.getOwnerReference() != null) {
                chick.setOwnerReference(this.getOwnerReference());
                chick.setTame(true, true);
            }
        }
        return chick;
    }

    // =====================================================================================
    // Sattel und Reiter (2.5.3)
    // =====================================================================================

    /** Den Sattel trägt nur ein ausgewachsener, gezähmter Greif. */
    @Override
    public boolean canUseSlot(EquipmentSlot slot) {
        return slot == EquipmentSlot.SADDLE ? this.isAlive() && this.isTame() && !this.isBaby() : super.canUseSlot(slot);
    }

    @Override
    protected boolean canDispenserEquipIntoSlot(EquipmentSlot slot) {
        return slot == EquipmentSlot.SADDLE ? this.isTame() : super.canDispenserEquipIntoSlot(slot);
    }

    /** Der Herr steigt auf (und erfährt, wie man ihn lenkt). */
    private void mount(Player player) {
        this.setOrderedToSit(false);
        this.setInSittingPose(false);
        this.setResting(false);
        this.navigation.stop();
        this.setTarget(null);
        player.setYRot(this.getYRot());
        player.setXRot(this.getXRot());
        if (player.startRiding(this)) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.griffin.ride_hint", Component.keybind("key.jump"),
                    Component.keybind("key.forward"), Component.keybind("key.sneak")));
        }
    }

    /** Lenken kann ihn nur sein Herr, nur mit Sattel – und (wie bei den Tieren von Minecraft) nicht, wenn er ohne eigenen Willen ist. */
    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return !this.isNoAi() && this.getFirstPassenger() instanceof Player player && this.isOwnedBy(player) && this.isSaddled() ? player
                : super.getControllingPassenger();
    }

    /** Der Reiter sitzt in seiner Richtung (wendet nur den Kopf). */
    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction moveFunction) {
        super.positionRider(passenger, moveFunction);
        if (passenger instanceof LivingEntity rider) {
            rider.yBodyRot = this.yBodyRot;
        }
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return this.getPassengers().isEmpty();
    }

    @Override
    public boolean isFlyingVehicle() {
        return this.isFlying();
    }

    @Override
    protected void addPassenger(Entity passenger) {
        super.addPassenger(passenger);
        this.setTarget(null);
        this.navigation.stop();
    }

    /** Auf dem Sattel hinter den Schultern, zwischen den Schwingen. */
    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        return new Vec3(0.0, SEAT_HEIGHT * scale, -SEAT_BACK * scale).yRot(-this.yBodyRot * Mth.DEG_TO_RAD);
    }

    /** Absteigen neben ihm (rechts oder links), sonst obenauf. */
    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        for (float side : new float[] {90.0f, -90.0f}) {
            Vec3 dir = getCollisionHorizontalEscapeVector(this.getBbWidth(), passenger.getBbWidth(), this.getYRot() + side);
            Vec3 spot = DismountHelper.findSafeDismountLocation(passenger.getType(), this.level(),
                    BlockPos.containing(this.getX() + dir.x, this.getY() + 0.1, this.getZ() + dir.z), true);
            if (spot != null) {
                return spot;
            }
        }
        return super.getDismountLocationForPassenger(passenger);
    }

    /**
     * Was der Reiter will: in der Luft dorthin, wohin er schaut (vorwärts), die Sprungtaste steigt, rückwärts bremst; am Boden wie
     * ein Pferd.
     */
    @Override
    protected Vec3 getRiddenInput(Player controller, Vec3 selfInput) {
        if (this.isFlying()) {
            float forward = 0.0f;
            float up = 0.0f;
            if (controller.zza > 0.0f) {
                float pitch = controller.getXRot() * Mth.DEG_TO_RAD;
                forward = Mth.cos(pitch);
                up = -Mth.sin(pitch);
            } else if (controller.zza < 0.0f) {
                forward = -0.3f;
            }
            if (RiderInput.jumping(controller)) {
                up += 0.45f;
            }
            return new Vec3(controller.xxa * 0.35f, up, forward);
        }
        float forward = controller.zza <= 0.0f ? controller.zza * 0.35f : controller.zza;
        return new Vec3(controller.xxa * 0.5f, 0.0, forward);
    }

    @Override
    protected float getRiddenSpeed(Player controller) {
        return (float) this.getAttributeValue(Attributes.MOVEMENT_SPEED);
    }

    @Override
    protected void tickRidden(Player controller, Vec3 riddenInput) {
        super.tickRidden(controller, riddenInput);
        // er dreht sich dorthin, wohin der Reiter schaut – in der Luft in weitem Bogen
        float yRot = this.getYRot() + Mth.wrapDegrees(controller.getYRot() - this.getYRot()) * (this.isFlying() ? 0.14f : 0.35f);
        this.setRot(yRot, this.isFlying() ? controller.getXRot() * 0.5f : 0.0f);
        this.yRotO = this.yBodyRot = this.yHeadRot = yRot;
        // der erste Schlag beim Abheben gleich auf dem Client (ob er fliegt, entscheidet der Server, sobald er den Sprung erfährt)
        if (this.level().isClientSide() && !this.isFlying() && this.onGround() && RiderInput.jumping(controller)) {
            Vec3 v = this.getDeltaMovement();
            this.setDeltaMovement(v.x, 0.62, v.z);
        }
    }

    /** Mit Reiter: abheben und landen, der Sturzflug und der Zugriff (die Bewegung selbst macht der Client des Reiters). */
    private void tickRiddenOnServer(ServerPlayer rider) {
        boolean jump = RiderInput.jumping(rider);
        if (!this.isFlying()) {
            if (jump && !this.isBaby()) {
                this.takeOff();
            }
        } else if (this.onGround() && !jump && this.airTicks > 10) {
            this.land();
        }
        Vec3 here = this.position();
        Vec3 v = this.riddenFrom == null ? Vec3.ZERO : here.subtract(this.riddenFrom);
        this.riddenFrom = here;
        boolean dive = this.isFlying() && v.y < -DIVE_SINK && v.length() > DIVE_SPEED;
        if (dive != this.riddenDive) {
            this.riddenDive = dive;
            this.setDiving(dive);
        }
        if (dive && this.strikeCooldown <= 0 && this.level() instanceof ServerLevel level) {
            AABB reach = this.getBoundingBox().inflate(0.6).expandTowards(v);
            LivingEntity victim = level.getEntitiesOfClass(LivingEntity.class, reach, e -> e != this && e != rider && this.isFoeOf(e, rider))
                    .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
            if (victim != null) {
                this.riddenStrike(level, rider, victim, v);
            }
        }
        if (this.isFlying() && this.tickCount % 20 == 0 && this.getY() - this.groundY(this.getX(), this.getZ()) >= HIGH_FLIGHT) {
            Achievements.grant(rider, "adventure/griffin_flight");
        }
    }

    /**
     * Wen er im Sturzflug mit Reiter packt: Monster, seine Beute, wen der Reiter zuletzt getroffen hat oder wer es auf ihn abgesehen
     * hat, und Spieler, wenn der Reiter sie angreifen darf – nie Dorfbewohner, Wachen, zahme Tiere oder Rüstungsständer.
     */
    private boolean isFoeOf(LivingEntity e, ServerPlayer rider) {
        if (!e.isAlive() || e.isSpectator() || this.isAlliedTo(e) || e.isPassengerOfSameVehicle(rider) || !Companions.wantsToAttack(e, rider)) {
            return false;
        }
        if (e instanceof Player player) {
            return !player.isCreative() && rider.canHarmPlayer(player);
        }
        return e instanceof net.minecraft.world.entity.monster.Enemy || isPrey(e) || e == rider.getLastHurtMob()
                || e instanceof net.minecraft.world.entity.Mob mob && mob.getTarget() == rider;
    }

    /** Der Zugriff aus dem Sturzflug mit Reiter: je schneller, desto härter, und der Getroffene fliegt in Flugrichtung fort. */
    private void riddenStrike(ServerLevel level, ServerPlayer rider, LivingEntity victim, Vec3 v) {
        float speed = (float) Mth.clamp(v.length() / DIVE_SPEED, 1.0, 1.6);
        float damage = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE) * DIVE_FACTOR * speed;
        DamageSource source = this.damageSources().mobAttack(this);
        if (victim.hurtServer(level, source, damage)) {
            Vec3 flat = v.multiply(1, 0, 1);
            if (flat.lengthSqr() > 1.0e-4) {
                flat = flat.normalize();
                victim.knockback(0.9, -flat.x, -flat.z, source, damage);
            }
            Achievements.grant(rider, "adventure/griffin_dive");
        }
        this.strikeCooldown = DIVE_COOLDOWN;
        level.broadcastEntityEvent(this, EVENT_STRIKE);
        this.playSound(ModSounds.GRIFFIN_STRIKE.get(), 1.5f, 0.85f + this.random.nextFloat() * 0.15f);
        this.screech();
    }

    /**
     * Fliegen mit Reiter (dort, wo die Bewegung berechnet wird – beim Reiter): Schub in Blickrichtung, die Sprungtaste hebt, ohne
     * Eingabe gleitet er langsam tiefer; steil hinab hilft die Schwere mit.
     */
    @Override
    public void travel(Vec3 input) {
        if (this.isFlying() && !this.isInWater() && this.getControllingPassenger() instanceof Player) {
            boolean steering = input.lengthSqr() > 1.0e-4;
            this.moveRelative(RIDDEN_FLY_ACCEL, input);
            Vec3 v = this.getDeltaMovement();
            if (!steering) {
                v = v.add(0.0, -0.012, 0.0);
            } else if (input.y < -0.5) {
                v = v.add(0.0, input.y * 0.03, 0.0);
            }
            this.setDeltaMovement(v);
            this.move(MoverType.SELF, this.getDeltaMovement());
            v = this.getDeltaMovement();
            double vertical = Math.abs(input.y) > 0.05 ? 0.91 : 0.82;
            this.setDeltaMovement(v.x * 0.91, v.y * vertical, v.z * 0.91);
            this.calculateEntityAnimation(true);
            return;
        }
        super.travel(input);
    }

    // ------------------------------------------------------------------ Auftreten

    /** Auf festem Fels und trockenem Boden unter freiem Himmel, wo es hell ist. */
    public static boolean checkGriffinSpawnRules(EntityType<GriffinEntity> type, LevelAccessor level, EntitySpawnReason reason, BlockPos pos,
            RandomSource random) {
        BlockState below = level.getBlockState(pos.below());
        boolean ground = below.is(BlockTags.BASE_STONE_OVERWORLD) || below.is(BlockTags.TERRACOTTA) || below.is(BlockTags.DIRT)
                || below.is(BlockTags.SAND) || below.is(BlockTags.ANIMALS_SPAWNABLE_ON);
        return ground && (EntitySpawnReason.ignoresLightRequirements(reason) || level.getRawBrightness(pos, 0) > 8 && level.canSeeSky(pos));
    }

    // ------------------------------------------------------------------ Geräusche

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.isFlying() ? ModSounds.GRIFFIN_SCREECH.get() : ModSounds.GRIFFIN_GROWL.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 320;
    }

    @Override
    protected float getSoundVolume() {
        return this.isFlying() ? 2.2f : 1.0f;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.GRIFFIN_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.GRIFFIN_DEATH.get();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(ModSounds.GRIFFIN_STEP.get(), 0.4f, 1.0f);
    }

    // =====================================================================================
    // Ziele
    // =====================================================================================

    /** Der Herr, wenn er da ist (lebt, in derselben Welt, kein Zuschauer). */
    private @Nullable LivingEntity presentOwner() {
        LivingEntity owner = this.getOwner();
        return owner != null && owner.isAlive() && !owner.isSpectator() && owner.level() == this.level() ? owner : null;
    }

    /** Ist der Herr in der Luft (Elytren, Kreativflug, auf einem fliegenden Reittier)? */
    private static boolean aloft(LivingEntity owner) {
        if (owner.onGround() || owner.isInWater()) {
            return false;
        }
        return owner.isFallFlying() || owner instanceof Player p && p.getAbilities().flying
                || owner.getVehicle() != null && owner.getVehicle().isFlyingVehicle();
    }

    /**
     * Angriff aus der Luft: über dem Ziel kreisen und Höhe gewinnen, dann im Sturzflug hinab – Schwingen zurück, Fänge
     * voran –, zuschlagen und wieder aufsteigen; das so lange, bis das Ziel erledigt oder entkommen ist.
     */
    final class StrikeGoal extends Goal {
        private static final int CLIMB = 0;
        private static final int DIVE = 1;
        private static final int RECOVER = 2;
        private int phase;
        private int phaseTicks;
        private int ticks;
        private double angle;

        StrikeGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            GriffinEntity griffin = GriffinEntity.this;
            LivingEntity target = griffin.getTarget();
            if (target == null || !target.isAlive() || griffin.eatTicks > 0 || !griffin.canAttack(target) || griffin.isBaby()) {
                return false;
            }
            // Beute schlägt er immer aus der Luft; Gegner am Boden nur, wenn sie weiter weg sind (sonst die Krallen)
            return griffin.isFlying() || isPrey(target) || griffin.distanceToSqr(target) > 5.0 * 5.0;
        }

        @Override
        public boolean canContinueToUse() {
            GriffinEntity griffin = GriffinEntity.this;
            LivingEntity target = griffin.getTarget();
            return target != null && target.isAlive() && griffin.canAttack(target) && this.ticks < 1200
                    && griffin.distanceToSqr(target) < 48.0 * 48.0 && !(target instanceof Player p && (p.isCreative() || p.isSpectator()));
        }

        @Override
        public void start() {
            GriffinEntity griffin = GriffinEntity.this;
            griffin.busy = true;
            griffin.setResting(false);
            this.ticks = 0;
            this.phase = CLIMB;
            this.phaseTicks = 0;
            LivingEntity target = griffin.getTarget();
            this.angle = target == null ? 0.0 : Math.atan2(griffin.getZ() - target.getZ(), griffin.getX() - target.getX());
            if (!griffin.isFlying()) {
                griffin.takeOff();
            }
            if (target instanceof Player) {
                griffin.screech();
            }
        }

        @Override
        public void stop() {
            GriffinEntity griffin = GriffinEntity.this;
            griffin.busy = false;
            griffin.setDiving(false);
            LivingEntity target = griffin.getTarget();
            if (target != null && !target.isAlive()) {
                griffin.setTarget(null);
            }
            if (griffin.isFlying()) {
                griffin.setAnchor(griffin.position());
            }
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            GriffinEntity griffin = GriffinEntity.this;
            LivingEntity target = griffin.getTarget();
            if (target == null) {
                return;
            }
            this.ticks++;
            this.phaseTicks++;
            if (!griffin.isFlying()) {
                griffin.takeOff();
            }
            switch (this.phase) {
                case CLIMB -> {
                    // eng über dem Ziel kreisen, bis er hoch genug ist
                    this.angle += 0.07;
                    double x = target.getX() + Math.cos(this.angle) * 3.5;
                    double z = target.getZ() + Math.sin(this.angle) * 3.5;
                    double y = Math.max(target.getY() + 9.0, griffin.groundY(x, z) + 4.0);
                    griffin.flyTo(x, y, z, 1.15);
                    if (this.phaseTicks > 30 && griffin.getY() - target.getY() > 5.0 && griffin.hasLineOfSight(target)) {
                        this.switchTo(DIVE);
                        griffin.setDiving(true);
                        griffin.screech();
                    }
                }
                case DIVE -> {
                    griffin.flyTo(target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(), 2.6);
                    griffin.getLookControl().setLookAt(target);
                    double reach = griffin.getBbWidth() * 0.5 + target.getBbWidth() * 0.5 + 0.9;
                    if (griffin.distanceToSqr(target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ()) < reach * reach) {
                        griffin.diveStrike((ServerLevel) griffin.level(), target);
                        this.recover(griffin);
                    } else if (this.phaseTicks > 60 || griffin.verticalCollisionBelow || griffin.onGround()) {
                        this.recover(griffin);                                // verfehlt
                    }
                }
                default -> {
                    // wieder hinauf, ein Stück weg vom Ziel
                    Vec3 away = griffin.position().subtract(target.position()).multiply(1, 0, 1);
                    away = away.lengthSqr() < 1.0e-4 ? Vec3.directionFromRotation(0.0f, griffin.getYRot()) : away.normalize();
                    griffin.flyTo(griffin.getX() + away.x * 6.0, target.getY() + 8.0, griffin.getZ() + away.z * 6.0, 1.2);
                    if (this.phaseTicks > 34) {
                        this.switchTo(CLIMB);
                        this.angle = Math.atan2(griffin.getZ() - target.getZ(), griffin.getX() - target.getX());
                    }
                }
            }
        }

        private void recover(GriffinEntity griffin) {
            griffin.setDiving(false);
            griffin.setDeltaMovement(griffin.getDeltaMovement().multiply(0.6, 0.0, 0.6).add(0.0, 0.45, 0.0));
            griffin.playSound(ModSounds.GRIFFIN_WINGS.get(), 1.4f, 0.9f);
            this.switchTo(RECOVER);
        }

        private void switchTo(int phase) {
            this.phase = phase;
            this.phaseTicks = 0;
        }
    }

    /** Nach der Jagd: am Boden fressen (Kopf tief, reißen). */
    final class EatGoal extends Goal {
        EatGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return GriffinEntity.this.eatTicks > 0 && !GriffinEntity.this.isFlying();
        }

        @Override
        public void start() {
            GriffinEntity.this.busy = true;
            GriffinEntity.this.getNavigation().stop();
        }

        @Override
        public void stop() {
            GriffinEntity.this.busy = false;
        }
    }

    /** Wild: sitzt aufrecht und ruht; wer ihm zu nahe kommt, den warnt er mit einem Schrei (und steht auf). */
    final class RestGoal extends Goal {
        private int ticks;

        RestGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            GriffinEntity griffin = GriffinEntity.this;
            return !griffin.isTame() && griffin.getTarget() == null && griffin.onGround() && !griffin.isInWater()
                    && griffin.getRandom().nextInt(reducedTickDelay(300)) == 0 && this.intruder() == null;
        }

        private @Nullable Player intruder() {
            GriffinEntity griffin = GriffinEntity.this;
            Player player = griffin.level().getNearestPlayer(griffin, 7.0);
            return player != null && !player.isDiscrete() && !player.isSpectator() && !player.isCreative() ? player : null;
        }

        @Override
        public void start() {
            this.ticks = 300 + GriffinEntity.this.getRandom().nextInt(900);
            GriffinEntity.this.getNavigation().stop();
            GriffinEntity.this.setResting(true);
        }

        @Override
        public boolean canContinueToUse() {
            GriffinEntity griffin = GriffinEntity.this;
            return this.ticks > 0 && !griffin.isTame() && griffin.getTarget() == null && griffin.onGround() && !griffin.isFlying();
        }

        @Override
        public void tick() {
            this.ticks--;
            Player intruder = this.intruder();
            if (intruder != null) {
                GriffinEntity.this.getLookControl().setLookAt(intruder);
                GriffinEntity.this.screech();
                this.ticks = 0;
            }
        }

        @Override
        public void stop() {
            GriffinEntity.this.setResting(false);
        }
    }

    /**
     * Gezähmt: bleibt bei seinem Herrn. Ist er nah, geht er neben ihm her; ist er weit fort, hoch über ihm oder selbst in der Luft,
     * fliegt er ihm nach und kreist über ihm – und landet wieder neben ihm, sobald der Herr steht. Ist er sehr weit fort, kommt er
     * nach (wie ein Wolf).
     */
    final class AccompanyGoal extends Goal {
        private double angle;
        private int repath;

        AccompanyGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            GriffinEntity griffin = GriffinEntity.this;
            if (!griffin.isTame() || griffin.isOrderedToSit() || griffin.isVehicle() || griffin.isPassenger() || griffin.busy
                    || griffin.eatTicks > 0 || griffin.isLeashed()) {
                return false;
            }
            LivingEntity owner = griffin.presentOwner();
            return owner != null && (griffin.isFlying() || griffin.distanceTo(owner) > 6.0);
        }

        @Override
        public boolean canContinueToUse() {
            GriffinEntity griffin = GriffinEntity.this;
            LivingEntity owner = griffin.presentOwner();
            return owner != null && griffin.isTame() && !griffin.isOrderedToSit() && !griffin.isVehicle() && !griffin.busy
                    && !griffin.isLeashed() && (griffin.isFlying() || griffin.distanceTo(owner) > 3.0);
        }

        @Override
        public void start() {
            GriffinEntity griffin = GriffinEntity.this;
            LivingEntity owner = griffin.presentOwner();
            this.angle = owner == null ? 0.0 : Math.atan2(griffin.getZ() - owner.getZ(), griffin.getX() - owner.getX());
            this.repath = 0;
        }

        @Override
        public void stop() {
            GriffinEntity.this.getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            GriffinEntity griffin = GriffinEntity.this;
            LivingEntity owner = griffin.presentOwner();
            if (owner == null) {
                return;
            }
            griffin.getLookControl().setLookAt(owner, 10.0f, griffin.getMaxHeadXRot());
            double dist = griffin.distanceTo(owner);
            boolean ownerAloft = aloft(owner);
            if (dist > 48.0) {
                griffin.tryToTeleportToOwner();
                return;
            }
            if (!griffin.isFlying()) {
                boolean far = dist > 14.0 || ownerAloft || owner.getY() - griffin.getY() > 4.0;
                if (far && !griffin.isBaby()) {
                    griffin.takeOff();
                    return;
                }
                if (far && dist > 14.0) {
                    griffin.tryToTeleportToOwner();
                    return;
                }
                if (--this.repath <= 0) {
                    this.repath = 10;
                    griffin.getNavigation().moveTo(owner, dist > 9.0 ? 1.3 : 1.0);
                }
                return;
            }
            if (!ownerAloft && dist < 9.0) {
                // neben ihm landen
                double tx = owner.getX() + Math.cos(this.angle) * 2.6;
                double tz = owner.getZ() + Math.sin(this.angle) * 2.6;
                griffin.flyTo(tx, griffin.groundY(tx, tz) + 0.05, tz, 0.6);
                if (griffin.onGround() || griffin.verticalCollisionBelow) {
                    griffin.land();
                }
                return;
            }
            // hinterher, und über ihm kreisen
            this.angle += 0.06;
            double radius = ownerAloft ? 4.5 : 3.0;
            double tx = owner.getX() + Math.cos(this.angle) * radius;
            double tz = owner.getZ() + Math.sin(this.angle) * radius;
            double ty = Math.max(owner.getY() + (ownerAloft ? 1.0 : 4.0), griffin.groundY(tx, tz) + 2.0);
            griffin.flyTo(tx, ty, tz, dist > 16.0 ? 1.8 : 1.1);
        }
    }

    /** Gezähmt in der Luft, aber zum Sitzen geschickt (oder der Herr ist fort): hinab und landen. */
    final class SettleGoal extends Goal {
        SettleGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            GriffinEntity griffin = GriffinEntity.this;
            return griffin.isTame() && griffin.isFlying() && !griffin.isVehicle() && !griffin.busy
                    && (griffin.isOrderedToSit() || griffin.presentOwner() == null);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            GriffinEntity griffin = GriffinEntity.this;
            griffin.flyTo(griffin.getX(), griffin.groundY(griffin.getX(), griffin.getZ()) + 0.05, griffin.getZ(), 0.5);
            if (griffin.onGround() || griffin.verticalCollisionBelow || griffin.isInWater()) {
                griffin.land();
            }
        }
    }
}
