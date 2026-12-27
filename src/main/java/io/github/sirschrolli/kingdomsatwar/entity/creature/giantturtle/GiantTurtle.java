package io.github.sirschrolli.kingdomsatwar.entity.creature.giantturtle;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.animal.nautilus.AbstractNautilus;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Die Riesenschildkröte (seit 3.4.5): eine gewaltige Meeresschildkröte der warmen Meere, gut drei Blöcke lang. Friedlich; wer sie
 * angreift, vor dem zieht sie Kopf und Flossen in den Panzer ({@link #isHiding()}) – dann prallt fast alles an ihr ab – und schwimmt
 * danach eilig davon. An Land kriecht sie langsam und sucht das nächste Wasser.
 *
 * <p>Zähmen mit Seegras oder Seetang (jedes Mal eine Chance von eins zu fünf). Gezähmt trägt sie einen Sattel mit zwei Plätzen. Wer auf
 * ihr reitet, lenkt mit dem Blick: Sie taucht, wohin man schaut, und solange man auf ihr sitzt, geht einem unter Wasser die Luft nicht
 * aus (der Atem des Nautilus, für beide Reiter). Die Sprungtaste gibt einen kräftigen Flossenschlag (wie beim Nautilus, von dem sie das
 * Reiten unter Wasser erbt).
 */
public class GiantTurtle extends AbstractNautilus {
    public static final byte EVENT_HIDE = 107;
    /** Jedes Futter zähmt sie mit dieser Chance (eins zu …). */
    public static final int TAME_CHANCE = 5;
    /** So lange (Ticks) bleibt sie im Panzer. */
    public static final int HIDE_TICKS = 100;
    /** So viel des Schadens kommt durch den Panzer, wenn sie sich versteckt. */
    public static final float HIDE_DAMAGE = 0.3f;
    /** So tief unter dem Meeresspiegel, auf ihr reitend, gibt es den Erfolg „Abgetaucht“. */
    public static final int DIVE_DEPTH = 20;
    private static final EntityDataAccessor<Boolean> DATA_HIDING = SynchedEntityData.defineId(GiantTurtle.class, EntityDataSerializers.BOOLEAN);

    private int hideTicks;

    public GiantTurtle(EntityType<? extends GiantTurtle> type, Level level) {
        super(type, level);
        // im Wasser gleitet sie, an Land kriecht sie (langsam)
        this.moveControl = new SmoothSwimmingMoveControl<>(this, 85, 10, 0.014f, 0.05f, true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return AbstractNautilus.createAttributes()
                .add(Attributes.MAX_HEALTH, 60.0)
                .add(Attributes.MOVEMENT_SPEED, 1.15)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.ARMOR_TOUGHNESS, 2.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_HIDING, false);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new AmphibiousPathNavigation(this, level);
    }

    @Override
    public float getWalkTargetValue(BlockPos pos, LevelReader level) {
        return level.getFluidState(pos).is(FluidTags.WATER) ? 10.0f : 0.0f;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new HideGoal());
        this.goalSelector.addGoal(1, new PanicGoal(this, 1.8));
        this.goalSelector.addGoal(2, new BreedGoal(this, 1.0));
        this.goalSelector.addGoal(3, new TemptGoal(this, 1.2, GiantTurtle::isTurtleFood, false));
        this.goalSelector.addGoal(4, new ReturnToWaterGoal());
        this.goalSelector.addGoal(5, new RandomSwimmingGoal(this, 1.0, 40));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0f));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    // ------------------------------------------------------------------ Futter und Zähmen

    public static boolean isTurtleFood(ItemStack stack) {
        return stack.is(Items.SEAGRASS) || stack.is(Items.KELP);
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return isTurtleFood(stack);
    }

    /** Wild: Seegras oder Seetang zähmen sie (bis 1.0 eins zu {@link #TAME_CHANCE}, seit 1.1 siehe {@code Taming}); sonst wie der Nautilus. */
    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!this.isBaby() && !this.isTame() && this.isFood(stack)) {
            if (!(this.level() instanceof ServerLevel)) {
                return InteractionResult.SUCCESS;
            }
            this.usePlayerItem(player, hand, stack);
            if (io.github.sirschrolli.kingdomsatwar.entity.creature.Taming.wins(this, player, TAME_CHANCE)) {
                this.tame(player);
                this.navigation.stop();
                this.level().broadcastEntityEvent(this, (byte) 7);
            } else {
                this.level().broadcastEntityEvent(this, (byte) 6);
            }
            this.playEatingSound();
            return InteractionResult.SUCCESS_SERVER;
        }
        return super.mobInteract(player, hand);
    }

    @Override
    public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        GiantTurtle baby = Legends.GIANT_TURTLE.get().create(level, EntitySpawnReason.BREEDING);
        if (baby != null && this.isTame()) {
            baby.setOwnerReference(this.getOwnerReference());
            baby.setTame(true, true);
        }
        return baby;
    }

    // ------------------------------------------------------------------ in den Panzer

    public boolean isHiding() {
        return this.entityData.get(DATA_HIDING);
    }

    public void setHiding(boolean hiding) {
        this.entityData.set(DATA_HIDING, hiding);
    }

    /** Kopf und Flossen in den Panzer: Sie bleibt liegen, und fast alles prallt an ihr ab. */
    public void hide() {
        if (this.level() instanceof ServerLevel level) {
            if (!this.isHiding()) {
                this.playSound(ModSounds.GIANT_TURTLE_HIDE.get(), 1.2f, 0.9f + this.random.nextFloat() * 0.15f);
                level.broadcastEntityEvent(this, EVENT_HIDE);
            }
            this.hideTicks = HIDE_TICKS;
            this.setHiding(true);
            this.navigation.stop();
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean shell = this.isHiding() && !source.is(DamageTypeTags.BYPASSES_ARMOR);
        boolean hurt = super.hurtServer(level, source, shell ? damage * HIDE_DAMAGE : damage);
        if (hurt && this.isAlive() && !this.isVehicle() && source.getEntity() != null) {
            this.hide();
        }
        return hurt;
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || this.isHiding();
    }

    // ------------------------------------------------------------------ Reiten: zwei Plätze, unter Wasser atmen beide

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return this.getPassengers().size() < (this.isSaddled() ? 2 : 1);
    }

    /** Die beiden Sitze auf dem Panzer: vorn und dahinter. */
    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        int index = Math.max(this.getPassengers().indexOf(passenger), 0);
        double forward = index == 0 ? 0.14 : -0.38;
        return new Vec3(0.0, 1.42 * scale, forward * scale).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
    }

    /** Im Wasser schnell, an Land kriecht sie. */
    @Override
    protected float getRiddenSpeed(Player controller) {
        float speed = (float) this.getAttributeValue(Attributes.MOVEMENT_SPEED);
        return this.isInWater() ? 0.034f * speed : 0.03f * speed;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        if (this.hideTicks > 0 && --this.hideTicks == 0) {
            this.setHiding(false);
        }
        if (this.isVehicle() && this.isHiding()) {
            this.hideTicks = 0;
            this.setHiding(false);
        }
        // der Atem des Nautilus für jeden Reiter (der erste bekommt ihn schon vom Nautilus)
        for (Entity passenger : this.getPassengers()) {
            if (passenger instanceof Player player && (!player.hasEffect(MobEffects.BREATH_OF_THE_NAUTILUS) || level.getGameTime() % 40L == 0L)) {
                player.addEffect(new MobEffectInstance(MobEffects.BREATH_OF_THE_NAUTILUS, 60, 0, true, true, true));
            }
        }
        if (this.tickCount % 20 == 0 && this.deepDown(level) && this.getFirstPassenger() instanceof ServerPlayer player) {
            Achievements.grant(player, "adventure/giant_turtle_dive");
        }
    }

    /** Tief genug unter dem Meeresspiegel für „Abgetaucht“? */
    public boolean deepDown(ServerLevel level) {
        return this.isUnderWater() && this.getY() < level.getSeaLevel() - DIVE_DEPTH;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == EVENT_HIDE) {
            for (int i = 0; i < 8; i++) {
                this.level().addParticle(this.isInWater() ? net.minecraft.core.particles.ParticleTypes.BUBBLE
                        : net.minecraft.core.particles.ParticleTypes.POOF, this.getRandomX(0.8), this.getY() + 0.6, this.getRandomZ(0.8), 0.0,
                        0.05, 0.0);
            }
            return;
        }
        super.handleEntityEvent(id);
    }

    // ------------------------------------------------------------------ Spawnen

    /** Im warmen Meer: im Wasser, zwei bis fünfundzwanzig Blöcke unter dem Meeresspiegel. */
    public static boolean checkGiantTurtleSpawnRules(EntityType<GiantTurtle> type, LevelAccessor level, EntitySpawnReason reason, BlockPos pos,
            RandomSource random) {
        if (EntitySpawnReason.isSpawner(reason)) {
            return true;
        }
        int sea = level.getSeaLevel();
        return pos.getY() <= sea - 2 && pos.getY() >= sea - 25 && level.getFluidState(pos).is(FluidTags.WATER)
                && level.getFluidState(pos.below()).is(FluidTags.WATER) && level.getBlockState(pos.above()).is(Blocks.WATER);
    }

    // ------------------------------------------------------------------ Geräusche

    /** Seit 4.0.0 hört man große Wesen weiter: eine ausgewachsene Riesenschildkröte auf gut 20 Blöcke. */
    @Override
    protected float getSoundVolume() {
        return this.isBaby() ? 1.0f : 1.3f;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.isBaby() ? null : ModSounds.GIANT_TURTLE_AMBIENT.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return this.isHiding() ? ModSounds.GIANT_TURTLE_HIDE.get() : ModSounds.GIANT_TURTLE_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.GIANT_TURTLE_DEATH.get();
    }

    @Override
    protected @Nullable SoundEvent getDashSound() {
        return ModSounds.GIANT_TURTLE_DASH.get();
    }

    @Override
    protected @Nullable SoundEvent getDashReadySound() {
        return ModSounds.GIANT_TURTLE_DASH_READY.get();
    }

    @Override
    protected void playEatingSound() {
        this.makeSound(ModSounds.GIANT_TURTLE_EAT.get());
    }

    @Override
    protected SoundEvent getSwimSound() {
        return ModSounds.GIANT_TURTLE_SWIM.get();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        if (!this.isInWater()) {
            this.playSound(ModSounds.GIANT_TURTLE_STEP.get(), 0.5f, 0.9f + this.random.nextFloat() * 0.15f);
        }
    }

    @Override
    public float getVoicePitch() {
        return this.isBaby() ? 1.5f : 0.9f + (this.random.nextFloat() - 0.5f) * 0.1f;
    }

    // ------------------------------------------------------------------ Ziele

    /** Im Panzer: liegen bleiben, nicht schauen, nicht schwimmen. */
    final class HideGoal extends Goal {
        HideGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return GiantTurtle.this.isHiding();
        }

        @Override
        public void start() {
            GiantTurtle.this.getNavigation().stop();
        }
    }

    /** Gestrandet: zurück ins nächste Wasser (bis zwölf Blöcke weit). */
    final class ReturnToWaterGoal extends Goal {
        private @Nullable BlockPos water;

        ReturnToWaterGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            GiantTurtle turtle = GiantTurtle.this;
            if (turtle.isInWater() || turtle.isVehicle() || turtle.isHiding() || turtle.isLeashed() || turtle.tickCount % 20 != 0) {
                return false;
            }
            this.water = null;
            BlockPos origin = turtle.blockPosition();
            for (BlockPos pos : BlockPos.withinManhattan(origin, 12)) {
                if (Math.abs(pos.getY() - origin.getY()) <= 3 && turtle.level().getFluidState(pos).is(FluidTags.WATER)) {
                    this.water = pos.immutable();
                    break;
                }
            }
            return this.water != null;
        }

        @Override
        public void start() {
            if (this.water != null) {
                GiantTurtle.this.getNavigation().moveTo(this.water.getX() + 0.5, this.water.getY(), this.water.getZ() + 0.5, 1.0);
            }
        }

        @Override
        public boolean canContinueToUse() {
            return !GiantTurtle.this.isInWater() && !GiantTurtle.this.getNavigation().isDone() && !GiantTurtle.this.isHiding();
        }
    }
}
