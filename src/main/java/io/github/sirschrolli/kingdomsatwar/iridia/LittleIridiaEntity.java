package io.github.sirschrolli.kingdomsatwar.iridia;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.entity.Owners;
import io.github.sirschrolli.kingdomsatwar.registry.Iridia;
import io.github.sirschrolli.kingdomsatwar.registry.ModParticles;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Die kleine Raupe (Beute Iridias, 2.0): Sie gehört dem, der das Ei hinlegt. Als Raupe kriecht sie ihm nach und frisst Blätter und Blüten aus seiner Hand; hat sie genug, verpuppt sie sich, und nach
 * ein paar Minuten schlüpft sein eigener Falter, in den Farben, die er ihr zu fressen gab. Der Falter fliegt mit, setzt sich auf seinen Kopf, wenn er eine Weile stillsteht, lässt über Beeten
 * Blütenstaub fallen – und fängt ihn auf, wenn er tief stürzt. Stirbt sie, bleibt sie als Gegenstand zurück, mit allem, was sie schon ist.
 */
public class LittleIridiaEntity extends TamableAnimal {
    /** So lange (Ticks) braucht sie für einen Bissen im Bauch. */
    private static final int DIGESTS = 600;
    /** So lange schläft sie als Puppe. */
    public static final int SLEEPS = 6000;
    /** Ab dieser Fallhöhe fängt der Falter seinen Herrn auf; so lange ruht er danach. */
    private static final double CATCHES = 6.0;
    private static final int RESTS = 600;
    private static final int POLLEN = 300;

    private static final EntityDataAccessor<Integer> DATA_STAGE = SynchedEntityData.defineId(LittleIridiaEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_GROWTH = SynchedEntityData.defineId(LittleIridiaEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_TINT = SynchedEntityData.defineId(LittleIridiaEntity.class, EntityDataSerializers.INT);
    /** 0: nichts Besonderes, 1: frisst, 2: sitzt auf dem Kopf, 3: trägt ihren Herrn. */
    private static final EntityDataAccessor<Integer> DATA_DOES = SynchedEntityData.defineId(LittleIridiaEntity.class, EntityDataSerializers.INT);
    public static final int EATS = 1;
    public static final int PERCHES = 2;
    public static final int CARRIES = 3;

    private LittleIridia data = LittleIridia.NEW.at(LittleIridia.CATERPILLAR, 0L);
    private int digest;
    private int chews;
    private int rests;
    private int pollen = POLLEN;
    private int carried;
    private int still;
    private Vec3 speed = Vec3.ZERO;
    private Vec3 ownerWas = Vec3.ZERO;
    private boolean dropped;

    public LittleIridiaEntity(EntityType<? extends LittleIridiaEntity> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return net.minecraft.world.entity.animal.Animal.createAnimalAttributes().add(Attributes.MAX_HEALTH, 24.0).add(Attributes.MOVEMENT_SPEED, 0.26).add(Attributes.FOLLOW_RANGE, 24.0)
                .add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.SAFE_FALL_DISTANCE, 40.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new SitWhenOrderedToGoal(this));
        this.goalSelector.addGoal(2, new FollowOwnerGoal(this, 1.15, 5.0f, 2.2f) {
            @Override
            public boolean canUse() {
                return LittleIridiaEntity.this.stage() == LittleIridia.CATERPILLAR && super.canUse();
            }
        });
        this.goalSelector.addGoal(3, new RandomStrollGoal(this, 0.7, 90) {
            @Override
            public boolean canUse() {
                return LittleIridiaEntity.this.stage() == LittleIridia.CATERPILLAR && super.canUse();
            }
        });
        this.goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 6.0f));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_STAGE, LittleIridia.CATERPILLAR);
        builder.define(DATA_GROWTH, 0);
        builder.define(DATA_TINT, 4);
        builder.define(DATA_DOES, 0);
    }

    // =====================================================================================
    // Was sie ist
    // =====================================================================================

    public int stage() {
        return Mth.clamp(this.entityData.get(DATA_STAGE), LittleIridia.CATERPILLAR, LittleIridia.BUTTERFLY);
    }

    /** Wie groß sie schon ist (0 bis 1). */
    public float grown() {
        return Mth.clamp(this.entityData.get(DATA_GROWTH) / (float) LittleIridia.GROWN, 0.0f, 1.0f);
    }

    public int tint() {
        return Mth.clamp(this.entityData.get(DATA_TINT), 0, LittleIridia.TINTS.size() - 1);
    }

    public int does() {
        return this.entityData.get(DATA_DOES);
    }

    private void does(int what) {
        if (this.does() != what) {
            this.entityData.set(DATA_DOES, what);
        }
    }

    public LittleIridia data() {
        return this.data;
    }

    /** Nimmt diese Gestalt an. */
    public void become(LittleIridia next) {
        LittleIridia now = next.stage() == LittleIridia.EGG ? next.at(LittleIridia.CATERPILLAR, 0L) : next;
        this.data = now;
        this.entityData.set(DATA_STAGE, now.stage());
        this.entityData.set(DATA_GROWTH, now.growth());
        this.entityData.set(DATA_TINT, now.tint());
        this.setNoGravity(now.stage() == LittleIridia.BUTTERFLY);
        this.refreshDimensions();
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_STAGE.equals(key) || DATA_GROWTH.equals(key)) {
            this.refreshDimensions();
        }
    }

    @Override
    public EntityDimensions getDefaultDimensions(Pose pose) {
        return switch (this.stage()) {
            case LittleIridia.CHRYSALIS -> EntityDimensions.scalable(0.5f, 1.05f).withEyeHeight(0.6f);
            case LittleIridia.BUTTERFLY -> EntityDimensions.scalable(0.7f, 0.55f).withEyeHeight(0.3f);
            default -> EntityDimensions.scalable(0.45f + 0.30f * this.grown(), 0.28f + 0.22f * this.grown()).withEyeHeight(0.2f + 0.16f * this.grown());
        };
    }

    @Override
    protected Component getTypeName() {
        return Component.translatable("entity.kingdomsatwar.little_iridia." + switch (this.stage()) {
            case LittleIridia.CHRYSALIS -> "chrysalis";
            case LittleIridia.BUTTERFLY -> "butterfly";
            default -> "caterpillar";
        });
    }

    // =====================================================================================
    // Fressen, sitzen, mitnehmen
    // =====================================================================================

    @Override
    public boolean isFood(ItemStack stack) {
        return LittleIridia.food(stack) >= 0;
    }

    @Override
    public boolean canFallInLove() {
        return false;
    }

    @Override
    public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        return null;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!this.isOwnedBy(player)) {
            return InteractionResult.PASS;
        }
        int kind = LittleIridia.food(stack);
        if (kind >= 0) {
            if (this.stage() == LittleIridia.CATERPILLAR) {
                if (this.level() instanceof ServerLevel level) {
                    this.feed(level, player, stack, kind);
                }
                return InteractionResult.SUCCESS;
            }
            if (this.stage() == LittleIridia.BUTTERFLY && this.getHealth() < this.getMaxHealth()) {
                if (this.level() instanceof ServerLevel level) {
                    stack.consume(1, player);
                    this.heal(6.0f);
                    level.sendParticles(ParticleTypes.HEART, this.getX(), this.getY(1.2), this.getZ(), 3, 0.2, 0.2, 0.2, 0.0);
                }
                return InteractionResult.SUCCESS;
            }
        }
        if (hand == InteractionHand.MAIN_HAND && stack.isEmpty() && player.isSecondaryUseActive()) {
            if (this.level() instanceof ServerLevel level) {
                this.playSound(Iridia.LITTLE_CHIRP.get(), 0.6f, 1.3f);
                level.sendParticles(ModParticles.FAE_SPARK.get(), this.getX(), this.getY(0.5), this.getZ(), 10, 0.3, 0.2, 0.3, 0.02);
                player.setItemInHand(hand, this.asItem());
                this.discard();
            }
            return InteractionResult.SUCCESS;
        }
        if (this.stage() != LittleIridia.CHRYSALIS && kind < 0) {
            if (!this.level().isClientSide()) {
                this.setOrderedToSit(!this.isOrderedToSit());
                this.getNavigation().stop();
                this.does(0);
                this.say(player, this.isOrderedToSit() ? "waits" : "follows");
            }
            return InteractionResult.SUCCESS.withoutItem();
        }
        return InteractionResult.PASS;
    }

    private void say(@Nullable Player player, String what, Object... args) {
        if (player != null) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.little_iridia." + what, args).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }

    /** Sie frisst aus der Hand. Gibt zurück, ob sie noch etwas hineinbekam. */
    public boolean feed(ServerLevel level, @Nullable Player player, ItemStack stack, int kind) {
        if (this.data.belly() >= LittleIridia.FULL) {
            this.say(player, "full");
            return false;
        }
        if (this.chews > 0) {
            return false;
        }
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, stack.getItem()), this.getX(), this.getY(0.6), this.getZ(), 9, 0.14, 0.08, 0.14, 0.05);
        stack.consume(1, player);
        this.chews = 16;
        this.does(EATS);
        this.playSound(Iridia.LITTLE_MUNCH.get(), 0.8f, 0.9f + this.random.nextFloat() * 0.25f);
        this.heal(2.0f);
        this.become(this.data.fed(kind));
        if (this.data.growth() >= LittleIridia.GROWN) {
            this.pupate(level);
            this.say(player, "chrysalis");
        } else if (this.data.belly() >= LittleIridia.FULL) {
            this.say(player, "full");
        }
        return true;
    }

    private void pupate(ServerLevel level) {
        this.become(this.data.at(LittleIridia.CHRYSALIS, level.getGameTime()));
        this.getNavigation().stop();
        this.setOrderedToSit(true);
        this.setInSittingPose(true);
        this.does(0);
        this.playSound(Iridia.SPIN.get(), 0.35f, 1.9f);
        level.sendParticles(ParticleTypes.WAX_OFF, this.getX(), this.getY(0.5), this.getZ(), 14, 0.25, 0.4, 0.25, 0.4);
    }

    private void hatch(ServerLevel level) {
        this.become(this.data.at(LittleIridia.BUTTERFLY, level.getGameTime()));
        this.setOrderedToSit(false);
        this.setInSittingPose(false);
        this.speed = new Vec3(0.0, 0.18, 0.0);
        this.playSound(Iridia.UNFOLD.get(), 0.35f, 1.8f);
        level.sendParticles(ModParticles.FAE_SPARK.get(), this.getX(), this.getY(0.5), this.getZ(), 40, 0.5, 0.4, 0.5, 0.05);
        level.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY(0.5), this.getZ(), 14, 0.3, 0.4, 0.3, 0.05);
        if (this.getOwner() instanceof ServerPlayer owner) {
            owner.sendSystemMessage(Component.translatable("message.kingdomsatwar.little_iridia.hatched", Component.translatable("color.kingdomsatwar.little_iridia." + LittleIridia.TINTS.get(this.tint())))
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
            Achievements.grant(owner, "kingdoms/little_iridia");
        }
    }

    /** Für Prüfungen und Vorführungen: Sie kaut nicht mehr. */
    public void rest() {
        this.chews = 0;
        this.does(0);
    }

    /** Für Prüfungen und Vorführungen: Alles ist verdaut. */
    public void digestAll() {
        while (this.data.belly() > 0) {
            this.data = this.data.hungrier();
        }
    }

    /** Für Prüfungen und Vorführungen: Es ist Zeit für Blütenstaub. */
    public void pollenNow() {
        this.pollen = 0;
    }

    /** Sie als Gegenstand, mit allem, was sie ist. */
    public ItemStack asItem() {
        ItemStack stack = this.data.dress(new ItemStack(Iridia.LITTLE.get()));
        if (this.hasCustomName()) {
            stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, this.getCustomName());
        }
        return stack;
    }

    // =====================================================================================
    // Jeder Tick
    // =====================================================================================

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.chews > 0 && --this.chews == 0 && this.does() == EATS) {
            this.does(0);
        }
        this.rests = Math.max(0, this.rests - 1);
        switch (this.stage()) {
            case LittleIridia.CATERPILLAR -> {
                if (this.data.belly() > 0 && ++this.digest >= DIGESTS) {
                    this.digest = 0;
                    this.data = this.data.hungrier();
                }
            }
            case LittleIridia.CHRYSALIS -> {
                if (level.getGameTime() - this.data.since() >= SLEEPS || level.getGameTime() < this.data.since()) {
                    this.hatch(level);
                }
            }
            default -> this.fly(level);
        }
    }

    @Override
    public void travel(Vec3 input) {
        if (this.stage() == LittleIridia.BUTTERFLY) {
            if (this.does() != PERCHES && this.does() != CARRIES) {
                this.move(MoverType.SELF, this.getDeltaMovement());
            }
            this.calculateEntityAnimation(false);
        } else {
            super.travel(input);
        }
    }

    /** Der Falter: bei seinem Herrn, auf seinem Kopf, unter seinen Armen. */
    private void fly(ServerLevel level) {
        LivingEntity owner = Owners.here(this);
        if (owner != null && this.carry(level, owner)) {
            return;
        }
        if (this.isOrderedToSit()) {                                                           // er setzt sich, wo er ist
            this.does(0);
            this.speed = this.onGround() ? Vec3.ZERO : this.speed.scale(0.7).add(0.0, -0.02, 0.0);
            this.setDeltaMovement(this.speed);
            return;
        }
        if (--this.pollen <= 0) {
            this.pollen = POLLEN;
            this.pollinate(level);
        }
        float own = this.getId() * 1.7f;
        Vec3 sway = new Vec3(Mth.sin(this.tickCount * 0.21f + own), Mth.sin(this.tickCount * 0.33f + own) * 1.3, Mth.cos(this.tickCount * 0.17f + own)).scale(0.035);
        if (owner == null) {
            this.does(0);
            this.speed = this.speed.scale(0.9).add(sway.scale(0.5)).add(0.0, this.level().noCollision(this, this.getBoundingBox().move(0.0, -1.2, 0.0)) ? -0.01 : 0.02, 0.0);
            this.steer();
            return;
        }
        if (owner.distanceToSqr(this) > 20.0 * 20.0) {
            this.setPos(owner.getX(), owner.getY() + owner.getBbHeight() + 0.6, owner.getZ());
            this.speed = Vec3.ZERO;
        }
        boolean moves = owner.position().distanceToSqr(this.ownerWas) > 1.0e-3;
        this.ownerWas = owner.position();
        this.still = moves ? 0 : this.still + 1;
        Vec3 head = crown(owner);
        if (this.does() == PERCHES) {
            if (this.still == 0) {
                this.does(0);
                this.speed = new Vec3(0.0, 0.22, 0.0);
            } else {
                this.setPos(head.x, head.y, head.z);
                this.setYRot(owner.getYHeadRot());
                this.setDeltaMovement(Vec3.ZERO);
                return;
            }
        }
        Vec3 goal;
        if (this.still > 90) {
            goal = head;
            if (this.position().distanceToSqr(head) < 0.10) {
                this.does(PERCHES);
                this.speed = Vec3.ZERO;
                return;
            }
        } else {
            double a = this.tickCount * 0.045 + own;
            goal = head.add(Math.cos(a) * 1.5, 0.35 + 0.35 * Math.sin(this.tickCount * 0.07 + own), Math.sin(a) * 1.5);
        }
        Vec3 want = goal.subtract(this.position()).scale(0.16);
        double most = owner.distanceToSqr(this) > 36.0 ? 0.95 : 0.42;
        if (want.length() > most) {
            want = want.normalize().scale(most);
        }
        this.speed = this.speed.add(want.subtract(this.speed).scale(0.22)).add(this.still > 90 ? Vec3.ZERO : sway);
        this.steer();
    }

    private void steer() {
        this.setDeltaMovement(this.speed);
        if (this.speed.horizontalDistanceSqr() > 4.0e-4) {
            float yaw = (float) (-Mth.atan2(this.speed.x, this.speed.z) * Mth.RAD_TO_DEG);
            this.setYRot(Mth.rotLerp(0.25f, this.getYRot(), yaw));
            this.yBodyRot = this.getYRot();
            this.yHeadRot = this.getYRot();
        }
    }

    /** Der Platz auf seinem Kopf. */
    private static Vec3 crown(LivingEntity owner) {
        return new Vec3(owner.getX(), owner.getY() + owner.getBbHeight() * 1.03, owner.getZ());
    }

    /** Fällt sein Herr tief, packt er ihn und trägt ihn sanft hinab. Gibt zurück, ob er gerade trägt. */
    private boolean carry(ServerLevel level, LivingEntity owner) {
        boolean flies = owner.isFallFlying() || owner instanceof Player p && p.getAbilities().flying;
        if (this.does() != CARRIES) {
            if (this.rests > 0 || flies || owner.onGround() || owner.fallDistance < CATCHES || owner.isInWater() || owner.distanceToSqr(this) > 64.0 * 64.0 || this.isOrderedToSit()) {
                return false;
            }
            this.does(CARRIES);
            this.carried = 0;
            this.playSound(Iridia.SWARM_LIFT.get(), 0.5f, 1.7f);
            level.sendParticles(ModParticles.FAE_SPARK.get(), owner.getX(), owner.getY(0.9), owner.getZ(), 24, 0.6, 0.5, 0.6, 0.05);
        }
        if (++this.carried > 300 || flies || owner.onGround() && this.carried > 3 || owner.isInWater()) {
            this.does(0);
            this.rests = RESTS;
            this.speed = new Vec3(0.0, 0.2, 0.0);
            return false;
        }
        owner.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 14, 0, true, false, false), this);
        owner.resetFallDistance();
        Vec3 head = crown(owner);
        this.setPos(head.x, head.y + 0.35, head.z);
        this.setYRot(owner.getYRot());
        this.setDeltaMovement(Vec3.ZERO);
        return true;
    }

    /** Blütenstaub: Eine Pflanze unter ihm wächst ein Stück. */
    private void pollinate(ServerLevel level) {
        List<BlockPos> beds = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(this.blockPosition().offset(-4, -4, -4), this.blockPosition().offset(4, 1, 4))) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof CropBlock crop && !crop.isMaxAge(state)) {
                beds.add(pos.immutable());
            }
        }
        if (beds.isEmpty()) {
            return;
        }
        BlockPos pos = beds.get(this.random.nextInt(beds.size()));
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof CropBlock crop) {
            level.setBlock(pos, crop.getStateForAge(Math.min(crop.getMaxAge(), crop.getAge(state) + 1)), 2);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.0);
            level.sendParticles(ModParticles.FAE_SPARK.get(), pos.getX() + 0.5, pos.getY() + 1.4, pos.getZ() + 0.5, 8, 0.2, 0.5, 0.2, 0.01);
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide() && this.stage() == LittleIridia.BUTTERFLY && this.random.nextInt(this.does() == CARRIES ? 2 : 16) == 0) {
            this.level().addParticle(ModParticles.FAE_SPARK.get(), this.getRandomX(0.8), this.getRandomY(), this.getRandomZ(0.8), 0.0, -0.01, 0.0);
        }
    }

    // =====================================================================================
    // Schaden, Tod, Speichern
    // =====================================================================================

    /** Kein Spieler verletzt sie, auch nicht aus Versehen; als Puppe geschieht ihr gar nichts. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean absolute = source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY);
        if (!absolute && (source.getEntity() instanceof Player || this.stage() == LittleIridia.CHRYSALIS || this.does() == PERCHES || this.does() == CARRIES
                || source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL) || source.is(net.minecraft.tags.DamageTypeTags.IS_FALL))) {
            return false;
        }
        return super.hurtServer(level, source, amount);
    }

    @Override
    public void die(DamageSource source) {
        if (!this.dropped && this.isTame() && this.level() instanceof ServerLevel level) {
            this.dropped = true;
            LittleIridia kept = this.data;
            ItemEntity item = new ItemEntity(level, this.getX(), this.getY() + 0.3, this.getZ(), kept.dress(new ItemStack(Iridia.LITTLE.get())));
            item.setUnlimitedLifetime();
            item.setInvulnerable(true);
            level.addFreshEntity(item);
        }
        super.die(source);
    }

    /** Ins Nichts fällt sie nicht: Sie ist wieder bei ihrem Herrn. */
    @Override
    protected void onBelowWorld() {
        LivingEntity owner = Owners.here(this);
        if (owner != null && owner.getY() > this.level().getMinY()) {
            this.setPos(owner.getX(), owner.getY() + 0.2, owner.getZ());
            this.setDeltaMovement(Vec3.ZERO);
            this.resetFallDistance();
        } else {
            super.onBelowWorld();
        }
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return this.stage() == LittleIridia.CATERPILLAR && super.causeFallDamage(distance, multiplier, source);
    }

    @Override
    public boolean isPushable() {
        return this.stage() == LittleIridia.CATERPILLAR && super.isPushable();
    }

    @Override
    protected void doPush(Entity entity) {
        if (this.stage() == LittleIridia.CATERPILLAR) {
            super.doPush(entity);
        }
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.store("Iridia", LittleIridia.CODEC, this.data);
        output.putInt("Rests", this.rests);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.become(input.read("Iridia", LittleIridia.CODEC).orElse(this.data));
        this.rests = input.getIntOr("Rests", 0);
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.stage() == LittleIridia.CHRYSALIS ? null : this.stage() == LittleIridia.BUTTERFLY ? Iridia.LITTLE_CHIME.get() : Iridia.LITTLE_CHIRP.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 320;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return Iridia.LITTLE_CHIRP.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return Iridia.FLITTER_BREAK.get();
    }

    @Override
    protected float getSoundVolume() {
        return 0.5f;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
    }
}
