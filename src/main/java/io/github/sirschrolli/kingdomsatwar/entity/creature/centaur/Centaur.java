package io.github.sirschrolli.kingdomsatwar.entity.creature.centaur;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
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
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.BowItem;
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
import net.neoforged.neoforge.common.Tags;
import org.jspecify.annotations.Nullable;

/**
 * Der Zentaur (3.4.6): das Reitervolk der Steppen – unten ein Steppenpferd, oben ein Mensch mit Bogen, in Trupps von drei oder vier
 * in den Savannen. Zentauren sind friedlich zu den Menschen, aber sie jagen die Monster, die nachts über die Steppe ziehen: Sie
 * reiten im Kreis um ihr Ziel und schießen im Galopp, und wer ihnen zu nahe kommt, den treten sie mit den Vorderhufen.
 * <p>
 * Wer einen von ihnen angreift, hat den ganzen Trupp gegen sich (einer bläst das Horn). Wer ihnen dagegen eine goldene Karotte
 * schenkt, wird ein Freund des Trupps: Dann schießen sie auf alles, was ihn angreift, und auf die Monster, mit denen er kämpft – bis er
 * selbst die Hand gegen einen von ihnen erhebt.
 * <p>
 * Ein Trupp hat einen Anführer (der zuerst Erschienene oder, wenn er fällt, ein anderer): Er reitet hin und wieder weit hinaus über die
 * Steppe, die anderen folgen ihm im Galopp.
 */
public class Centaur extends PathfinderMob implements RangedAttackMob {
    /** Die Gestalten: Fuchs, Rappe, Schimmel, Falbe, Schecke (die Bilder in derselben Reihenfolge). */
    public static final int VARIANTS = 5;
    /** Die Gestalten der Frauen (die Stimme ist etwas höher). */
    private static final int[] FEMALE = {1, 3};
    /** Aufbäumen und mit den Vorderhufen treten. */
    public static final byte EVENT_KICK = 108;
    /** Herzen: ein Freund des Trupps. */
    public static final byte EVENT_FRIEND = 109;
    /** Wie weit der Trupp reicht (Freundschaft, Hilfe, Anführer). */
    public static final double BAND_RANGE = 24.0;
    /** Wie nah ein Feind sein muss, damit er ihn tritt. */
    public static final double KICK_REACH = 3.0;
    public static final int KICK_COOLDOWN = 50;
    /** Pause zwischen zwei Schüssen (nach dem Spannen). */
    public static final int SHOT_INTERVAL = 30;
    /** Bis wohin sie Monster jagen. */
    public static final double HUNT_RANGE = 20.0;
    private static final EntityDataAccessor<Integer> DATA_VARIANT = SynchedEntityData.defineId(Centaur.class, EntityDataSerializers.INT);

    public final AnimationState kickAnimation = new AnimationState();
    private final Set<UUID> friends = new HashSet<>();
    private boolean leader;
    private int kickCooldown;
    private int kickDelay;
    private @Nullable LivingEntity kickTarget;
    private int hornCooldown;

    public Centaur(EntityType<? extends Centaur> type, Level level) {
        super(type, level);
        this.xpReward = 8;
        // der Bogen gehört zu ihm (auch ohne Spawn-Ei und Befehl); fällt selten mit der Beute
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 40.0)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.ATTACK_KNOCKBACK, 1.2)
                .add(Attributes.ARMOR, 4.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.4)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.TEMPT_RANGE, 10.0)
                .add(Attributes.STEP_HEIGHT, 1.1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_VARIANT, 0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new HorseArcherGoal());
        this.goalSelector.addGoal(2, new TemptGoal(this, 1.0, stack -> stack.is(Items.GOLDEN_CARROT), false));
        this.goalSelector.addGoal(3, new RideOutGoal());
        this.goalSelector.addGoal(4, new FollowBandGoal());
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10.0f));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, Centaur.class) {
            /** Einer bläst das Horn, und der Trupp hilft (die Zentauren schießen nicht aufeinander). */
            @Override
            public void start() {
                super.start();
                Centaur.this.soundHorn();
            }
        }.setAlertOthers());
        this.targetSelector.addGoal(2, new DefendFriendGoal());
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false,
                (target, level) -> this.isPrey(target)));
    }

    // ------------------------------------------------------------------ Gestalt

    public int getVariant() {
        return this.entityData.get(DATA_VARIANT);
    }

    public void setVariant(int variant) {
        this.entityData.set(DATA_VARIANT, Mth.clamp(variant, 0, VARIANTS - 1));
    }

    public boolean isFemale() {
        int variant = this.getVariant();
        for (int f : FEMALE) {
            if (f == variant) {
                return true;
            }
        }
        return false;
    }

    public boolean isLeader() {
        return this.leader;
    }

    public void setLeader(boolean leader) {
        this.leader = leader;
    }

    public boolean isHoldingBow() {
        return this.isHolding(stack -> stack.getItem() instanceof BowItem);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData groupData) {
        this.setVariant(this.random.nextInt(VARIANTS));
        // der Erste eines Trupps führt ihn an
        if (groupData == null) {
            this.leader = true;
            groupData = new BandData();
        }
        return super.finalizeSpawn(level, difficulty, reason, groupData);
    }

    /** Ein Trupp, der zusammen erscheint (nur der Erste wird Anführer). */
    static final class BandData implements SpawnGroupData {
    }

    /** In der Steppe: auf Gras, im Hellen. */
    public static boolean checkCentaurSpawnRules(EntityType<Centaur> type, LevelAccessor level, EntitySpawnReason reason, BlockPos pos,
            RandomSource random) {
        return level.getBlockState(pos.below()).is(BlockTags.ANIMALS_SPAWNABLE_ON) && level.getRawBrightness(pos, 0) > 8;
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return false;
    }

    /** Ein Volk, kein Vieh: an die Leine lässt sich kein Zentaur legen. */
    @Override
    public boolean canBeLeashed() {
        return false;
    }

    /** Der Mensch dreht sich weit in der Hüfte: schießt auch zur Seite, während das Pferd geradeaus läuft. */
    @Override
    public int getMaxHeadYRot() {
        return 105;
    }

    @Override
    public int getHeadRotSpeed() {
        return 20;
    }

    // ------------------------------------------------------------------ Freunde

    public boolean isFriend(@Nullable Entity entity) {
        return entity instanceof Player player && this.friends.contains(player.getUUID());
    }

    public Set<UUID> friends() {
        return this.friends;
    }

    /** Zentauren sind einander Verbündete, ebenso ihre Freunde – auf sie zielen sie nie. */
    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        return other instanceof Centaur || this.isFriend(other) || super.considersEntityAsAlly(other);
    }

    /** Der Trupp um diesen Zentauren (er selbst eingeschlossen). */
    public List<Centaur> band() {
        return this.level().getEntitiesOfClass(Centaur.class, this.getBoundingBox().inflate(BAND_RANGE, 8.0, BAND_RANGE), Entity::isAlive);
    }

    /** Eine goldene Karotte: Der ganze Trupp nimmt den Schenkenden als Freund auf. */
    public void befriend(ServerLevel level, Player player) {
        for (Centaur centaur : this.band()) {
            centaur.friends.add(player.getUUID());
            if (centaur.getTarget() == player) {
                centaur.setTarget(null);
            }
            level.broadcastEntityEvent(centaur, EVENT_FRIEND);
        }
        this.playSound(ModSounds.CENTAUR_GIFT.get(), 1.2f, this.getVoicePitch());
        if (player instanceof ServerPlayer serverPlayer) {
            Achievements.grant(serverPlayer, "adventure/centaur_friend");
        }
    }

    /** Wer einen von ihnen schlägt, ist kein Freund mehr – für den ganzen Trupp. */
    public void betrayedBy(Player player) {
        for (Centaur centaur : this.level().getEntitiesOfClass(Centaur.class, this.getBoundingBox().inflate(BAND_RANGE * 1.5, 12.0,
                BAND_RANGE * 1.5))) {
            centaur.friends.remove(player.getUUID());
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.is(Items.GOLDEN_CARROT) && this.getTarget() != player) {
            if (this.level() instanceof ServerLevel level) {
                stack.consume(1, player);
                this.befriend(level, player);
            }
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    // ------------------------------------------------------------------ Kampf

    /** Monster, die über die Steppe ziehen (keine neutralen wie Endermen, keine Bosse, nichts im Wasser). */
    private boolean isPrey(LivingEntity target) {
        return target instanceof Enemy && !(target instanceof NeutralMob) && !(target instanceof Centaur)
                && !target.typeHolder().is(Tags.EntityTypes.BOSSES) && !target.isInWater()
                && target.distanceToSqr(this) < HUNT_RANGE * HUNT_RANGE;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (source.getEntity() instanceof Player player && this.isFriend(player)) {
            this.betrayedBy(player);
        }
        return super.hurtServer(level, source, damage);
    }

    /** Das Horn: der Trupp ist im Kampf (nicht öfter als alle zehn Sekunden). */
    public void soundHorn() {
        if (this.hornCooldown <= 0) {
            this.hornCooldown = 200;
            this.playSound(ModSounds.CENTAUR_HORN.get(), 3.0f, 0.95f + this.random.nextFloat() * 0.1f);
        }
    }

    @Override
    public void performRangedAttack(LivingEntity target, float power) {
        if (!(this.level() instanceof ServerLevel level) || this.allyInLineOfFire(target)) {
            return;
        }
        ItemStack bow = this.getItemInHand(ProjectileUtil.getWeaponHoldingHand(this, item -> item instanceof BowItem));
        ItemStack arrowStack = new ItemStack(Items.ARROW);
        AbstractArrow arrow = io.github.sirschrolli.kingdomsatwar.entity.combat.Quiver.arrow(this, arrowStack, power, bow);
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        // vorhalten: dorthin, wo das Ziel sein wird, wenn der Pfeil ankommt
        double flight = this.distanceTo(target) / 2.2;
        double dx = target.getX() + (target.getX() - target.xo) * flight - this.getX();
        double dy = target.getY(0.3333) - arrow.getY();
        double dz = target.getZ() + (target.getZ() - target.zo) * flight - this.getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        Projectile.spawnProjectileUsingShoot(arrow, level, arrowStack, dx, dy + horizontal * 0.2, dz, 1.8f,
                14 - level.getDifficulty().getId() * 4);
        this.playSound(SoundEvents.ARROW_SHOOT, 1.0f, 1.0f / (this.getRandom().nextFloat() * 0.4f + 0.8f));
    }

    /** Steht ein anderer Zentaur oder ein Freund in der Schusslinie? Dann lieber nicht schießen. */
    private boolean allyInLineOfFire(LivingEntity target) {
        Vec3 from = this.getEyePosition();
        Vec3 to = target.getBoundingBox().getCenter();
        AABB box = new AABB(from, to).inflate(1.0);
        for (LivingEntity other : this.level().getEntitiesOfClass(LivingEntity.class, box, e -> e != this && e != target && this.isAlliedTo(e))) {
            if (other.getBoundingBox().inflate(0.3).clip(from, to).isPresent()) {
                return true;
            }
        }
        return false;
    }

    /** Aufbäumen; einen Augenblick später schlagen die Vorderhufe zu. */
    public void kick(LivingEntity target) {
        if (this.level() instanceof ServerLevel level && this.kickCooldown <= 0 && this.kickDelay <= 0) {
            this.kickTarget = target;
            this.kickDelay = 7;
            this.kickCooldown = KICK_COOLDOWN;
            this.getNavigation().stop();
            this.getLookControl().setLookAt(target, 60.0f, 30.0f);
            level.broadcastEntityEvent(this, EVENT_KICK);
            this.playSound(SoundEvents.HORSE_ANGRY, 1.1f, this.isFemale() ? 1.15f : 0.95f);
        }
    }

    public boolean isKicking() {
        return this.kickDelay > 0;
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.kickCooldown > 0) {
            this.kickCooldown--;
        }
        if (this.hornCooldown > 0) {
            this.hornCooldown--;
        }
        if (this.kickDelay > 0 && --this.kickDelay == 0) {
            LivingEntity target = this.kickTarget;
            this.kickTarget = null;
            if (target != null && target.isAlive() && this.distanceTo(target) < KICK_REACH + 1.0) {
                this.doHurtTarget(level, target);
            }
        }
        // ohne Anführer in der Nähe übernimmt der Älteste des Trupps
        if (!this.leader && this.tickCount % 100 == 37) {
            List<Centaur> band = this.band();
            boolean led = band.stream().anyMatch(Centaur::isLeader);
            if (!led && band.stream().allMatch(c -> c == this || c.getId() > this.getId())) {
                this.leader = true;
            }
        }
    }

    @Override
    public boolean killedEntity(ServerLevel level, LivingEntity victim, DamageSource source) {
        // Rückendeckung: ein Monster, das es auf einen Freund abgesehen hatte
        if (victim instanceof Mob mob && mob.getTarget() instanceof ServerPlayer player && this.isFriend(player)) {
            Achievements.grant(player, "adventure/centaur_rescue");
        }
        return super.killedEntity(level, victim, source);
    }

    @Override
    public void handleEntityEvent(byte id) {
        switch (id) {
            case EVENT_KICK -> this.kickAnimation.start(this.tickCount);
            case EVENT_FRIEND -> {
                for (int i = 0; i < 6; i++) {
                    this.level().addParticle(ParticleTypes.HEART, this.getRandomX(0.8), this.getY() + 2.2 + this.random.nextDouble() * 0.4,
                            this.getRandomZ(0.8), 0.0, 0.05, 0.0);
                }
            }
            default -> super.handleEntityEvent(id);
        }
    }

    // ------------------------------------------------------------------ Speichern

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Variant", this.getVariant());
        output.putBoolean("Leader", this.leader);
        if (!this.friends.isEmpty()) {
            output.store("Friends", UUIDUtil.CODEC.listOf(), new ArrayList<>(this.friends));
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setVariant(input.getIntOr("Variant", 0));
        this.leader = input.getBooleanOr("Leader", false);
        this.friends.clear();
        input.read("Friends", UUIDUtil.CODEC.listOf()).ifPresent(this.friends::addAll);
    }

    // ------------------------------------------------------------------ Geräusche

    /** Seit 4.0.0 hört man große Wesen weiter: einen Zentauren auf gut 20 Blöcke. */
    @Override
    protected float getSoundVolume() {
        return 1.3f;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return ModSounds.CENTAUR_AMBIENT.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 240;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.CENTAUR_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.CENTAUR_DEATH.get();
    }

    @Override
    public float getVoicePitch() {
        return (this.isFemale() ? 1.18f : 0.95f) + (this.random.nextFloat() - 0.5f) * 0.08f;
    }

    /** Hufschlag wie beim Pferd: im Schritt leise, im Galopp schwer. */
    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        if (state.liquid()) {
            return;
        }
        boolean gallop = this.getDeltaMovement().horizontalDistanceSqr() > 0.04;
        this.playSound(gallop ? SoundEvents.HORSE_GALLOP : SoundEvents.HORSE_STEP, gallop ? 0.3f : 0.18f, 1.0f);
    }

    // ------------------------------------------------------------------ Ziele

    /**
     * Bogenschütze zu Pferd: reitet in einem weiten Kreis um das Ziel (etwa elf Blöcke) und schießt im Galopp – der Mensch dreht sich
     * dabei in der Hüfte nach dem Ziel. Ist es nicht zu sehen oder zu weit weg, reitet er näher; kommt es zu nah, tritt er zu.
     */
    final class HorseArcherGoal extends Goal {
        private int seeTime;
        private int attackTime = 10;
        private int repath;
        private boolean clockwise;

        HorseArcherGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = Centaur.this.getTarget();
            return target != null && target.isAlive() && Centaur.this.isHoldingBow();
        }

        @Override
        public void start() {
            Centaur.this.setAggressive(true);
            this.clockwise = Centaur.this.random.nextBoolean();
            this.repath = 0;
            this.seeTime = 0;
        }

        @Override
        public void stop() {
            Centaur.this.setAggressive(false);
            Centaur.this.stopUsingItem();
            Centaur.this.getNavigation().stop();
            this.seeTime = 0;
            this.attackTime = 10;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            Centaur centaur = Centaur.this;
            LivingEntity target = centaur.getTarget();
            if (target == null) {
                return;
            }
            double dist = centaur.distanceTo(target);
            boolean see = centaur.getSensing().hasLineOfSight(target);
            this.seeTime = see ? Math.max(1, this.seeTime + 1) : Math.min(-1, this.seeTime - 1);
            centaur.getLookControl().setLookAt(target, 30.0f, 30.0f);

            if (dist < KICK_REACH) {
                centaur.kick(target);
            }
            if (!centaur.isKicking() && (--this.repath <= 0 || centaur.getNavigation().isDone())) {
                this.repath = 8 + centaur.random.nextInt(8);
                if (centaur.random.nextInt(10) == 0) {
                    this.clockwise = !this.clockwise;
                }
                if (!see || dist > 24.0) {
                    centaur.getNavigation().moveTo(target, 1.3);
                } else {
                    // ein Punkt auf dem Kreis um das Ziel, ein Stück weiter in Reitrichtung
                    double angle = Math.atan2(centaur.getZ() - target.getZ(), centaur.getX() - target.getX())
                            + (this.clockwise ? 0.75 : -0.75);
                    double radius = 11.0;
                    double x = target.getX() + Math.cos(angle) * radius;
                    double z = target.getZ() + Math.sin(angle) * radius;
                    if (!centaur.getNavigation().moveTo(x, target.getY(), z, dist < 6.0 ? 1.4 : 1.2)) {
                        this.clockwise = !this.clockwise;
                    }
                }
            }

            if (centaur.isUsingItem()) {
                if (!see && this.seeTime < -60) {
                    centaur.stopUsingItem();
                } else if (see) {
                    int pull = centaur.getTicksUsingItem();
                    if (pull >= 20) {
                        centaur.stopUsingItem();
                        centaur.performRangedAttack(target, BowItem.getPowerForTime(pull));
                        this.attackTime = SHOT_INTERVAL;
                    }
                }
            } else if (--this.attackTime <= 0 && this.seeTime >= -60 && dist < 26.0 && !centaur.isKicking()) {
                centaur.startUsingItem(ProjectileUtil.getWeaponHoldingHand(centaur, item -> item instanceof BowItem));
            }
        }
    }

    /** Wer einen Freund angreift oder von ihm angegriffen wird (nur Monster und andere Wesen, nie Spieler), auf den schießen sie. */
    final class DefendFriendGoal extends TargetGoal {
        private @Nullable LivingEntity candidate;

        DefendFriendGoal() {
            super(Centaur.this, false);
            this.setFlags(EnumSet.of(Goal.Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            if (Centaur.this.friends.isEmpty() || Centaur.this.tickCount % 5 != 0) {
                return false;
            }
            for (Player player : Centaur.this.level().getEntitiesOfClass(Player.class, Centaur.this.getBoundingBox().inflate(BAND_RANGE),
                    Centaur.this::isFriend)) {
                LivingEntity attacker = player.getLastHurtByMob();
                if (this.valid(attacker) && player.tickCount - player.getLastHurtByMobTimestamp() < 100) {
                    this.candidate = attacker;
                    return true;
                }
                LivingEntity victim = player.getLastHurtMob();
                if (victim instanceof Enemy && this.valid(victim) && player.tickCount - player.getLastHurtMobTimestamp() < 100) {
                    this.candidate = victim;
                    return true;
                }
            }
            return false;
        }

        private boolean valid(@Nullable LivingEntity entity) {
            return entity != null && entity.isAlive() && !(entity instanceof Player) && !Centaur.this.isAlliedTo(entity)
                    && !entity.typeHolder().is(Tags.EntityTypes.BOSSES) && this.canAttack(entity, TargetingConditions.DEFAULT);
        }

        @Override
        public void start() {
            Centaur.this.setTarget(this.candidate);
            super.start();
        }
    }

    /** Beim Trupp bleiben: dem Anführer nach (oder zur Mitte des Trupps), im Galopp, wenn er weit voraus ist. */
    final class FollowBandGoal extends Goal {
        private @Nullable Vec3 spot;
        private double speed;
        private int check;

        FollowBandGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            Centaur self = Centaur.this;
            if (self.getTarget() != null || self.leader || --this.check > 0) {
                return false;
            }
            this.check = 10 + self.random.nextInt(10);
            List<Centaur> band = self.level().getEntitiesOfClass(Centaur.class, self.getBoundingBox().inflate(40.0, 10.0, 40.0),
                    c -> c != self && c.isAlive());
            if (band.isEmpty()) {
                return false;
            }
            Vec3 center = null;
            for (Centaur c : band) {
                if (c.leader && (center == null || self.distanceToSqr(c) < self.distanceToSqr(center))) {
                    center = c.position();
                }
            }
            if (center == null) {
                double x = 0;
                double y = 0;
                double z = 0;
                for (Centaur c : band) {
                    x += c.getX();
                    y += c.getY();
                    z += c.getZ();
                }
                center = new Vec3(x / band.size(), y / band.size(), z / band.size());
            }
            double d = self.distanceToSqr(center);
            if (d < 7.0 * 7.0) {
                return false;
            }
            this.speed = d > 16.0 * 16.0 ? 1.5 : 1.1;
            this.spot = center.add((self.random.nextDouble() - 0.5) * 8.0, 0.0, (self.random.nextDouble() - 0.5) * 8.0);
            return true;
        }

        @Override
        public void start() {
            if (this.spot != null) {
                Centaur.this.getNavigation().moveTo(this.spot.x, this.spot.y, this.spot.z, this.speed);
            }
        }

        @Override
        public boolean canContinueToUse() {
            return !Centaur.this.getNavigation().isDone() && Centaur.this.getTarget() == null;
        }
    }

    /**
     * Der Anführer reitet hin und wieder weit hinaus über die Steppe – die anderen folgen ihm. Auch auf Befehl ({@link #rideOut}), dann
     * jeder, der ihn bekommt.
     */
    final class RideOutGoal extends Goal {
        private @Nullable Vec3 goal;
        private double speed;
        private int rest = 300;

        RideOutGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            Centaur self = Centaur.this;
            if (self.getTarget() != null) {
                return false;
            }
            if (self.rideGoal != null) {
                // erst auf festem Boden lässt sich ein Weg finden (gleich nach dem Erscheinen noch nicht)
                this.goal = self.rideGoal;
                this.speed = self.rideSpeed;
                return self.onGround();
            }
            if (!self.leader) {
                return false;
            }
            if (this.rest > 0) {
                this.rest--;
                return false;
            }
            this.goal = LandRandomPos.getPos(self, 28, 6);
            this.speed = 1.45;
            this.rest = 400 + self.random.nextInt(600);
            return this.goal != null;
        }

        @Override
        public void start() {
            Centaur self = Centaur.this;
            boolean moving = this.goal != null && self.getNavigation().moveTo(this.goal.x, this.goal.y, this.goal.z, this.speed);
            if (this.goal != null && this.goal == self.rideGoal && (moving || ++self.rideTries > 20)) {
                self.rideGoal = null;
                self.rideTries = 0;
            }
        }

        @Override
        public boolean canContinueToUse() {
            return !Centaur.this.getNavigation().isDone() && Centaur.this.getTarget() == null;
        }
    }

    private @Nullable Vec3 rideGoal;
    private double rideSpeed;
    private int rideTries;

    /** Losreiten zu einem Ziel (für Vorführung und Spieltests; im Spiel tut es der Anführer von selbst). */
    public void rideOut(Vec3 goal, double speed) {
        this.rideGoal = goal;
        this.rideSpeed = speed;
    }
}
