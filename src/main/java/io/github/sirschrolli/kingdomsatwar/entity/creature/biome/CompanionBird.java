package io.github.sirschrolli.kingdomsatwar.entity.creature.biome;

import io.github.sirschrolli.kingdomsatwar.entity.creature.Companions;
import java.util.EnumSet;
import net.minecraft.ChatFormatting;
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
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ein kleiner Vogel, der sich zähmen lässt und seinen Herrn begleitet (2.5.4: Rabe und Eule). Wild ist er scheu: Wer aufrecht
 * näher kommt, vor dem fliegt er auf. Wer sich geduckt nähert, kann ihm sein Lieblingsfutter reichen – meist frisst er nur, selten
 * nimmt er den Spender als Herrn an. Gezähmt fliegt er seinem Herrn nach und landet neben ihm, sitzt auf Befehl (Rechtsklick mit
 * leerer Hand), frisst ihm aus der Hand, wenn er verletzt ist, und fliegt jeden an, mit dem sein Herr kämpft.
 */
public abstract class CompanionBird extends SoaringBird {
    public static final byte EVENT_CALL = 100;
    public static final byte EVENT_PECK = 101;

    private static final EntityDataAccessor<Integer> DATA_VARIANT = SynchedEntityData.defineId(CompanionBird.class, EntityDataSerializers.INT);

    public final AnimationState callAnimation = new AnimationState();
    public final AnimationState peckAnimation = new AnimationState();
    private int attackCooldown;

    protected CompanionBird(EntityType<? extends CompanionBird> type, Level level) {
        super(type, level);
    }

    // ------------------------------------------------------------------ Eigenschaften der Art

    /** Damit lässt er sich zähmen (und heilen). */
    protected abstract boolean isTamingFood(ItemStack stack);

    /** Einer von so vielen Bissen zähmt ihn. */
    protected int tameChance() {
        return 5;
    }

    /** So nah darf man ihm (aufrecht) kommen, bevor er auffliegt. */
    protected double fleeDistance() {
        return 5.0;
    }

    /** Wie viele Arten (Färbungen) es gibt. */
    public abstract int variants();

    /** Sein Ruf. */
    protected abstract SoundEvent callSound();

    /** Der Name der Art in den Texten ("raven", "owl"). */
    protected abstract String speciesKey();

    /** Leben wild und gezähmt. */
    protected abstract double wildHealth();

    protected abstract double tameHealth();

    // ------------------------------------------------------------------ Zustand

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_VARIANT, 0);
    }

    public int getVariant() {
        return this.entityData.get(DATA_VARIANT);
    }

    public void setVariant(int variant) {
        this.entityData.set(DATA_VARIANT, Mth.clamp(variant, 0, this.variants() - 1));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Variant", this.getVariant());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setVariant(input.getIntOr("Variant", 0));
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new SitWhenOrderedToGoal(this));
        this.goalSelector.addGoal(2, new FleeGoal());
        this.goalSelector.addGoal(3, new HarassGoal());
        this.goalSelector.addGoal(4, new SettleGoal());
        this.goalSelector.addGoal(5, new LandGoal());
        this.goalSelector.addGoal(6, new AccompanyGoal());
        this.goalSelector.addGoal(7, new SoarGoal());
        this.goalSelector.addGoal(8, new TakeOffGoal());
        this.goalSelector.addGoal(9, new OnGround(new PeckGoal()));
        this.goalSelector.addGoal(10, new OnGround(new WaterAvoidingRandomStrollGoal(this, 0.8)));
        this.goalSelector.addGoal(11, new OnGround(new LookAtPlayerGoal(this, Player.class, 8.0f)));
        this.goalSelector.addGoal(12, new OnGround(new RandomLookAroundGoal(this)));
        this.targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
        this.targetSelector.addGoal(3, new HurtByTargetGoal(this) {
            @Override
            public boolean canUse() {
                return CompanionBird.this.isTame() && super.canUse();
            }
        });
    }

    // ------------------------------------------------------------------ Takt

    @Override
    public void aiStep() {
        super.aiStep();
        if (!this.level().isClientSide() && this.attackCooldown > 0) {
            this.attackCooldown--;
        }
    }

    @Override
    public void handleEntityEvent(byte id) {
        switch (id) {
            case EVENT_CALL -> this.callAnimation.start(this.tickCount);
            case EVENT_PECK -> this.peckAnimation.start(this.tickCount);
            default -> super.handleEntityEvent(id);
        }
    }

    /** Ein Ruf (mit Bewegung). */
    public void call() {
        this.playSound(this.callSound(), this.getSoundVolume() + 0.3f, this.getVoicePitch());
        this.level().broadcastEntityEvent(this, EVENT_CALL);
    }

    @Override
    public void playAmbientSound() {
        super.playAmbientSound();
        if (this.level() instanceof ServerLevel level) {
            level.broadcastEntityEvent(this, EVENT_CALL);
        }
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hit = super.doHurtTarget(level, target);
        level.broadcastEntityEvent(this, EVENT_PECK);
        return hit;
    }

    /** Gezähmt fliegt er nicht davon, wenn man ihn trifft (er wehrt sich). */
    @Override
    protected boolean shouldFleeUpward() {
        return !this.isTame();
    }

    // =====================================================================================
    // Zähmen
    // =====================================================================================

    /** Futter heilt ihn nur; gepaart werden diese Vögel nicht (jeder will einzeln gezähmt sein). */
    @Override
    public boolean isFood(ItemStack stack) {
        return false;
    }

    @Override
    public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        return null;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!this.isTame()) {
            if (this.isTamingFood(stack) && !this.isBaby()) {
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
        if (this.isTamingFood(stack) && this.getHealth() < this.getMaxHealth()) {
            if (this.level() instanceof ServerLevel level) {
                ItemStack bite = stack.copyWithCount(1);
                stack.consume(1, player);
                this.heal(4.0f);
                this.eatFromHand(level, bite);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.isEmpty()) {
            if (!this.level().isClientSide()) {
                this.setOrderedToSit(!this.isOrderedToSit());
                this.jumping = false;
                this.navigation.stop();
                this.setTarget(null);
            }
            return InteractionResult.SUCCESS.withoutItem();
        }
        return super.mobInteract(player, hand);
    }

    /** Wer aufrecht kommt, vor dem fliegt er auf; wer sich duckt, dem frisst er aus der Hand – und nimmt ihn selten an. */
    private void offerFood(ServerLevel level, Player player, ItemStack stack) {
        if (!player.isDiscrete()) {
            this.call();
            if (!this.isFlying()) {
                this.takeOff();
            }
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar." + this.speciesKey() + ".shy").withStyle(ChatFormatting.GRAY));
            return;
        }
        ItemStack bite = stack.copyWithCount(1);
        stack.consume(1, player);
        this.eatFromHand(level, bite);
        if (this.random.nextInt(this.tameChance()) == 0 && !net.neoforged.neoforge.event.EventHooks.onAnimalTame(this, player)) {
            this.tame(player);
            this.navigation.stop();
            this.setTarget(null);
            this.setOrderedToSit(!this.isFlying());
            level.broadcastEntityEvent(this, (byte) 7);
            Companions.welcome(player, this);
            if (player instanceof ServerPlayer server) {
                server.sendSystemMessage(Component.translatable("message.kingdomsatwar." + this.speciesKey() + ".tamed_hint")
                        .withStyle(ChatFormatting.GRAY));
            }
        } else {
            level.broadcastEntityEvent(this, (byte) 6);
        }
    }

    private void eatFromHand(ServerLevel level, ItemStack bite) {
        Vec3 beak = this.getEyePosition().add(Vec3.directionFromRotation(0.0f, this.yBodyRot).scale(0.3));
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, bite.getItem()), beak.x, beak.y, beak.z, 5, 0.08, 0.05, 0.08, 0.04);
        level.broadcastEntityEvent(this, EVENT_PECK);
        this.playSound(this.callSound(), 0.5f, this.getVoicePitch() * 1.2f);
    }

    @Override
    protected void applyTamingSideEffects() {
        var health = this.getAttribute(Attributes.MAX_HEALTH);
        if (health == null) {
            return;
        }
        health.setBaseValue(this.isTame() ? this.tameHealth() : this.wildHealth());
        if (this.isTame()) {
            this.setHealth((float) this.tameHealth());
        }
    }

    @Override
    public boolean wantsToAttack(LivingEntity target, LivingEntity owner) {
        return Companions.wantsToAttack(target, owner);
    }

    @Override
    protected boolean canFlyToOwner() {
        return true;
    }

    // =====================================================================================
    // Ziele
    // =====================================================================================

    /** Wild: flieht vor Spielern, die aufrecht näher kommen. */
    final class FleeGoal extends Goal {
        @Override
        public boolean canUse() {
            CompanionBird bird = CompanionBird.this;
            if (bird.isTame() || bird.isFlying() || bird.busy || bird.isBaby()) {
                return false;
            }
            Player player = bird.level().getNearestPlayer(bird, bird.fleeDistance());
            return player != null && !player.isDiscrete() && !player.isSpectator() && !player.isCreative();
        }

        @Override
        public void start() {
            CompanionBird.this.takeOff();
            CompanionBird.this.call();
        }

        @Override
        public boolean canContinueToUse() {
            return false;
        }
    }

    /** Fliegt den an, mit dem sein Herr kämpft (oder der ihn angreift): heran, zuhacken, ein Stück fort, wieder heran. */
    final class HarassGoal extends Goal {
        private int retreat;

        HarassGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            CompanionBird bird = CompanionBird.this;
            LivingEntity target = bird.getTarget();
            return bird.isTame() && !bird.isOrderedToSit() && !bird.isBaby() && target != null && target.isAlive() && bird.canAttack(target);
        }

        @Override
        public boolean canContinueToUse() {
            CompanionBird bird = CompanionBird.this;
            LivingEntity target = bird.getTarget();
            return target != null && target.isAlive() && bird.canAttack(target) && !bird.isOrderedToSit() && bird.distanceToSqr(target) < 32.0 * 32.0
                    && !(target instanceof Player p && (p.isCreative() || p.isSpectator()));
        }

        @Override
        public void start() {
            CompanionBird bird = CompanionBird.this;
            bird.busy = true;
            this.retreat = 0;
            if (!bird.isFlying()) {
                bird.takeOff();
            }
            bird.call();
        }

        @Override
        public void stop() {
            CompanionBird bird = CompanionBird.this;
            bird.busy = false;
            LivingEntity target = bird.getTarget();
            if (target != null && !target.isAlive()) {
                bird.setTarget(null);
            }
            if (bird.isFlying()) {
                bird.setAnchor(bird.position());
            }
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            CompanionBird bird = CompanionBird.this;
            LivingEntity target = bird.getTarget();
            if (target == null) {
                return;
            }
            if (!bird.isFlying()) {
                bird.takeOff();
            }
            bird.getLookControl().setLookAt(target);
            Vec3 head = new Vec3(target.getX(), target.getY() + target.getBbHeight() * 0.85, target.getZ());
            if (this.retreat > 0) {
                // ein Stück fort und hoch, dann wieder heran
                this.retreat--;
                Vec3 away = bird.position().subtract(head).multiply(1, 0, 1);
                away = away.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : away.normalize();
                bird.flyTo(head.x + away.x * 3.0, head.y + 1.6, head.z + away.z * 3.0, 1.2);
                return;
            }
            bird.flyTo(head.x, head.y, head.z, 1.5);
            double reach = bird.getBbWidth() * 0.5 + target.getBbWidth() * 0.5 + 0.7;
            if (bird.distanceToSqr(head) < reach * reach && bird.attackCooldown <= 0 && bird.level() instanceof ServerLevel level) {
                bird.doHurtTarget(level, target);
                bird.attackCooldown = 25;
                this.retreat = 14;
            }
        }
    }

    /** Am Boden: pickt hier und da. */
    final class PeckGoal extends Goal {
        private int ticks;

        PeckGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            CompanionBird bird = CompanionBird.this;
            return bird.onGround() && !bird.isInSittingPose() && bird.random.nextInt(reducedTickDelay(200)) == 0;
        }

        @Override
        public void start() {
            this.ticks = 20 + CompanionBird.this.random.nextInt(30);
            CompanionBird.this.getNavigation().stop();
        }

        @Override
        public boolean canContinueToUse() {
            return this.ticks > 0;
        }

        @Override
        public void tick() {
            if (--this.ticks % 10 == 0 && this.ticks > 0) {
                CompanionBird.this.level().broadcastEntityEvent(CompanionBird.this, EVENT_PECK);
            }
        }
    }
}
