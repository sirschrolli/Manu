package io.github.sirschrolli.kingdomsatwar.entity.creature.trufflepig;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.pig.PigSoundVariant;
import net.minecraft.world.entity.animal.pig.PigSoundVariants;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Das Trüffelschwein (3.4.7): ein schlankes Waldschwein mit langem Rüssel, das unter den Bäumen nach Trüffeln schnüffelt. In den
 * Wäldern lebt es wild – dann frisst es die Trüffel, die es ausgräbt, selbst. Mit Pilzen (braunen Champignons) lässt es sich zähmen:
 * Dann trägt es ein rotes Geschirr mit Glöckchen, folgt seinem Herrn (oder bleibt sitzen, wenn er es will) und gräbt alle paar
 * Minuten an einem Baum eine Trüffel aus, die es ihm überlässt – eine edle Zutat, auf dem Markt teuer und im Trüffelragout ein
 * Festessen.
 * <p>
 * Trüffel wachsen nur an Bäumen: an der Wurzel eines Stamms, über dem Laub hängt, im Gras, in der Erde, im Podsol oder im Moos.
 * Wo es gegraben hat, bleibt Wurzelerde zurück.
 */
public class TrufflePig extends TamableAnimal {
    /** Die Gestalten: rotbraun, schwarz, gefleckt (die Bilder in derselben Reihenfolge). */
    public static final int VARIANTS = 3;
    /** Es hebt den Rüssel und schnüffelt. */
    public static final byte EVENT_SNIFF = 110;
    /** Es hat eine Trüffel gefunden (Freudensprung, Erdkrumen). */
    public static final byte EVENT_FOUND = 111;
    public static final int TAME_CHANCE = 3;
    /** Wie weit es nach Bäumen sucht. */
    public static final int SEARCH_RANGE = 10;
    /** So lange gräbt es. */
    public static final int DIG_TICKS = 50;
    private static final EntityDataAccessor<Integer> DATA_VARIANT = SynchedEntityData.defineId(TrufflePig.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_DIGGING = SynchedEntityData.defineId(TrufflePig.class, EntityDataSerializers.BOOLEAN);

    public final AnimationState sniffAnimation = new AnimationState();
    public final AnimationState foundAnimation = new AnimationState();
    /** Bis zur nächsten Suche (Ticks). */
    private int truffleCooldown;
    private int sniffCooldown;

    public TrufflePig(EntityType<? extends TrufflePig> type, Level level) {
        super(type, level);
        this.truffleCooldown = 600 + this.random.nextInt(1200);
        this.sniffCooldown = 100 + this.random.nextInt(200);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createAnimalAttributes()
                .add(Attributes.MAX_HEALTH, 14.0)
                .add(Attributes.MOVEMENT_SPEED, 0.26)
                .add(Attributes.TEMPT_RANGE, 10.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_VARIANT, 0);
        builder.define(DATA_DIGGING, false);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new PanicGoal(this, 1.35));
        this.goalSelector.addGoal(2, new SitWhenOrderedToGoal(this));
        this.goalSelector.addGoal(3, new TruffleHuntGoal());
        this.goalSelector.addGoal(4, new BreedGoal(this, 1.0));
        this.goalSelector.addGoal(5, new TemptGoal(this, 1.2, TrufflePig::isPigFood, false));
        this.goalSelector.addGoal(6, new FollowOwnerGoal(this, 1.15, 8.0f, 2.5f));
        this.goalSelector.addGoal(7, new FollowParentGoal(this, 1.1));
        this.goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 1.0));
        this.goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, 6.0f));
        this.goalSelector.addGoal(10, new RandomLookAroundGoal(this));
    }

    // ------------------------------------------------------------------ Gestalt, Futter, Zähmen

    public int getVariant() {
        return this.entityData.get(DATA_VARIANT);
    }

    public void setVariant(int variant) {
        this.entityData.set(DATA_VARIANT, Mth.clamp(variant, 0, VARIANTS - 1));
    }

    public boolean isDigging() {
        return this.entityData.get(DATA_DIGGING);
    }

    /** Wühlt es gerade (sonst setzt das nur die Trüffelsuche; öffentlich für die Vorführung)? */
    public void setDigging(boolean digging) {
        this.entityData.set(DATA_DIGGING, digging);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData groupData) {
        this.setVariant(this.random.nextInt(VARIANTS));
        return super.finalizeSpawn(level, difficulty, reason, groupData);
    }

    /** Pilze: braune Champignons locken, zähmen und füttern es. */
    public static boolean isPigFood(ItemStack stack) {
        return stack.is(Items.BROWN_MUSHROOM);
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return isPigFood(stack);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!this.isTame() && !this.isBaby() && this.isFood(stack)) {
            if (this.level() instanceof ServerLevel) {
                this.usePlayerItem(player, hand, stack);
                if (this.random.nextInt(TAME_CHANCE) == 0 && !net.neoforged.neoforge.event.EventHooks.onAnimalTame(this, player)) {
                    this.tame(player);
                    this.navigation.stop();
                    this.setOrderedToSit(false);
                    this.level().broadcastEntityEvent(this, (byte) 7);
                } else {
                    this.level().broadcastEntityEvent(this, (byte) 6);
                }
                this.playSound(this.pigSounds().ambientSound().value(), 1.0f, 1.2f);
            }
            return InteractionResult.SUCCESS;
        }
        if (this.isTame() && this.isOwnedBy(player) && stack.isEmpty() && !this.isBaby()) {
            // mit leerer Hand: sitzen bleiben – oder wieder mitkommen
            if (this.level() instanceof ServerLevel) {
                this.setOrderedToSit(!this.isOrderedToSit());
                this.jumping = false;
                this.navigation.stop();
            }
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    @Override
    public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        TrufflePig baby = Legends.TRUFFLE_PIG.get().create(level, EntitySpawnReason.BREEDING);
        if (baby != null) {
            baby.setVariant(this.random.nextBoolean() || !(partner instanceof TrufflePig other) ? this.getVariant() : other.getVariant());
            if (this.isTame()) {
                baby.setOwnerReference(this.getOwnerReference());
                baby.setTame(true, true);
            }
        }
        return baby;
    }

    /** In den Wäldern: auf Gras, im Hellen. */
    public static boolean checkTrufflePigSpawnRules(EntityType<TrufflePig> type, LevelAccessor level, EntitySpawnReason reason, BlockPos pos,
            RandomSource random) {
        return level.getBlockState(pos.below()).is(BlockTags.ANIMALS_SPAWNABLE_ON) && level.getRawBrightness(pos, 0) > 8;
    }

    // ------------------------------------------------------------------ Trüffel

    /** Für Spieltests und die Vorführung: gleich wieder suchen. */
    public void sniffOut() {
        this.truffleCooldown = 0;
    }

    public int truffleCooldown() {
        return this.truffleCooldown;
    }

    /** Kann an dieser Stelle eine Trüffel wachsen? Erde neben der Wurzel eines Baums (Stamm darüber, Laub über dem Stamm). */
    public static boolean isTruffleGround(Level level, BlockPos ground) {
        BlockState state = level.getBlockState(ground);
        if (!isSoil(state) || state.is(Blocks.ROOTED_DIRT)) {
            return false;
        }
        BlockState above = level.getBlockState(ground.above());
        if (!above.isAir() && !above.canBeReplaced()) {
            return false;
        }
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos trunk = ground.above().relative(dir);
            if (level.getBlockState(trunk).is(BlockTags.LOGS) && isSoil(level.getBlockState(trunk.below())) && hasCrown(level, trunk)) {
                return true;
            }
        }
        return false;
    }

    /** Waldboden: Erde, Gras, Podsol, Myzel oder Moos (seit 26.x gehört Gras nicht mehr zum Tag „dirt“). */
    private static boolean isSoil(BlockState state) {
        return state.is(BlockTags.DIRT) || state.is(BlockTags.GRASS_BLOCKS) || state.is(BlockTags.MOSS_BLOCKS);
    }

    /** Hängt über dem Stamm Laub (ein Baum, kein Haus aus Stämmen)? */
    private static boolean hasCrown(Level level, BlockPos trunk) {
        BlockPos.MutableBlockPos cursor = trunk.mutable();
        for (int i = 1; i <= 14; i++) {
            cursor.move(Direction.UP);
            BlockState state = level.getBlockState(cursor);
            if (state.is(BlockTags.LEAVES)) {
                return true;
            }
            if (!state.is(BlockTags.LOGS) && !state.isAir()) {
                return false;
            }
        }
        return false;
    }

    /** Eine Stelle für die nächste Trüffel in der Nähe (oder keine). */
    private @Nullable BlockPos findTruffleSpot() {
        BlockPos origin = this.blockPosition();
        List<BlockPos> spots = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-SEARCH_RANGE, -4, -SEARCH_RANGE), origin.offset(SEARCH_RANGE, 3, SEARCH_RANGE))) {
            if (isTruffleGround(this.level(), pos)) {
                spots.add(pos.immutable());
            }
        }
        return spots.isEmpty() ? null : spots.get(this.random.nextInt(spots.size()));
    }

    /** Die Trüffel ist gefunden: zahm überlässt es sie seinem Herrn, wild frisst es sie selbst. Zurück bleibt Wurzelerde. */
    private void unearth(ServerLevel level, BlockPos ground) {
        BlockState state = level.getBlockState(ground);
        level.levelEvent(2001, ground, Block.getId(state));
        if (isSoil(state) && net.neoforged.neoforge.event.EventHooks.canEntityGrief(level, this)) {
            level.setBlock(ground, Blocks.ROOTED_DIRT.defaultBlockState(), Block.UPDATE_ALL);
        }
        level.broadcastEntityEvent(this, EVENT_FOUND);
        this.playSound(ModSounds.TRUFFLE_PIG_FIND.get(), 1.0f, this.getVoicePitch());
        if (this.isTame()) {
            int count = this.random.nextInt(6) == 0 ? 2 : 1;
            ItemEntity item = new ItemEntity(level, ground.getX() + 0.5, ground.getY() + 1.1, ground.getZ() + 0.5,
                    new ItemStack(Legends.TRUFFLE.get(), count));
            item.setDeltaMovement((this.random.nextDouble() - 0.5) * 0.1, 0.25, (this.random.nextDouble() - 0.5) * 0.1);
            item.setDefaultPickUpDelay();
            level.addFreshEntity(item);
            if (this.getOwner() instanceof ServerPlayer owner && owner.distanceToSqr(this) < 32.0 * 32.0) {
                Achievements.grant(owner, "adventure/truffle_find");
            }
        } else {
            this.playSound(SoundEvents.GENERIC_EAT.value(), 0.8f, 1.0f);   // wild frisst es sie selbst
        }
        this.truffleCooldown = this.isTame() ? 2400 + this.random.nextInt(2400) : 4000 + this.random.nextInt(4000);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.truffleCooldown > 0) {
            this.truffleCooldown--;
        }
        // ab und zu hebt es den Rüssel und schnüffelt
        if (--this.sniffCooldown <= 0) {
            this.sniffCooldown = 160 + this.random.nextInt(240);
            if (!this.isDigging() && !this.isInSittingPose()) {
                level.broadcastEntityEvent(this, EVENT_SNIFF);
                this.playSound(ModSounds.TRUFFLE_PIG_SNIFF.get(), 0.7f, this.getVoicePitch());
            }
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide() && this.isDigging() && this.tickCount % 3 == 0) {
            // Erdkrumen fliegen vor dem Rüssel
            Vec3 nose = this.position().add(Vec3.directionFromRotation(0.0f, this.yBodyRot).scale(0.9));
            BlockState ground = this.level().getBlockState(BlockPos.containing(nose.x, this.getY() - 0.5, nose.z));
            if (!ground.isAir()) {
                for (int i = 0; i < 3; i++) {
                    this.level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), nose.x + (this.random.nextDouble() - 0.5) * 0.4,
                            this.getY() + 0.1, nose.z + (this.random.nextDouble() - 0.5) * 0.4, 0.0, 0.2, 0.0);
                }
            }
        }
    }

    @Override
    public void handleEntityEvent(byte id) {
        switch (id) {
            case EVENT_SNIFF -> this.sniffAnimation.start(this.tickCount);
            case EVENT_FOUND -> this.foundAnimation.start(this.tickCount);
            default -> super.handleEntityEvent(id);
        }
    }

    // ------------------------------------------------------------------ Speichern

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Variant", this.getVariant());
        output.putInt("TruffleCooldown", this.truffleCooldown);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setVariant(input.getIntOr("Variant", 0));
        this.truffleCooldown = input.getIntOr("TruffleCooldown", 1200);
    }

    // ------------------------------------------------------------------ Geräusche

    /** Die Stimme eines gewöhnlichen Schweins (die Ferkel quieken heller). */
    private PigSoundVariant.PigSoundSet pigSounds() {
        PigSoundVariant voice = SoundEvents.PIG_SOUNDS.get(PigSoundVariants.SoundSet.CLASSIC);
        return this.isBaby() ? voice.babySounds() : voice.adultSounds();
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.pigSounds().ambientSound().value();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return this.pigSounds().hurtSound().value();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return this.pigSounds().deathSound().value();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(this.pigSounds().stepSound().value(), 0.15f, 1.0f);
    }

    @Override
    public float getVoicePitch() {
        return this.isBaby() ? 1.4f : 0.88f + (this.random.nextFloat() - 0.5f) * 0.1f;
    }

    // ------------------------------------------------------------------ Ziele

    /**
     * Trüffelsuche: Ist die Zeit um und steht ein Baum in der Nähe, läuft es mit dem Rüssel am Boden zu dessen Wurzel, wühlt dort ein
     * paar Sekunden und gräbt die Trüffel aus. Sitzt es auf Befehl, wartet es.
     */
    final class TruffleHuntGoal extends Goal {
        private @Nullable BlockPos spot;
        private int digging;
        private int time;

        TruffleHuntGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            TrufflePig pig = TrufflePig.this;
            if (pig.truffleCooldown > 0 || pig.isBaby() || pig.isOrderedToSit() || pig.isPassenger() || !pig.onGround() || pig.isPanicking()) {
                return false;
            }
            this.spot = pig.findTruffleSpot();
            if (this.spot == null) {
                pig.truffleCooldown = 400;                        // hier wächst nichts: in einer Weile noch einmal suchen
                return false;
            }
            return true;
        }

        @Override
        public void start() {
            this.digging = 0;
            this.time = 0;
            TrufflePig pig = TrufflePig.this;
            if (this.spot != null) {
                pig.getNavigation().moveTo(this.spot.getX() + 0.5, this.spot.getY() + 1.0, this.spot.getZ() + 0.5, 1.15);
                pig.level().broadcastEntityEvent(pig, EVENT_SNIFF);
                pig.playSound(ModSounds.TRUFFLE_PIG_SNIFF.get(), 0.9f, pig.getVoicePitch());
            }
        }

        @Override
        public boolean canContinueToUse() {
            return this.spot != null && this.time < 400 && !TrufflePig.this.isOrderedToSit() && !TrufflePig.this.isPanicking();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            TrufflePig pig = TrufflePig.this;
            this.time++;
            if (this.spot == null) {
                return;
            }
            Vec3 center = Vec3.atBottomCenterOf(this.spot.above());
            pig.getLookControl().setLookAt(center.x, center.y - 0.5, center.z, 30.0f, 60.0f);
            if (this.digging == 0) {
                if (pig.position().distanceToSqr(center) < 1.3 * 1.3 || pig.getNavigation().isDone() && pig.position().distanceToSqr(center) < 2.5 * 2.5) {
                    this.digging = 1;
                    pig.getNavigation().stop();
                    pig.setDigging(true);
                } else if (pig.getNavigation().isDone()) {
                    pig.getNavigation().moveTo(center.x, center.y, center.z, 1.15);
                    if (this.time > 200) {
                        pig.truffleCooldown = 300;                // nicht zu erreichen: in einer Weile woanders suchen
                        this.spot = null;
                    }
                }
                return;
            }
            this.digging++;
            if (this.digging % 12 == 2) {
                pig.playSound(ModSounds.TRUFFLE_PIG_DIG.get(), 0.8f, 0.9f + pig.random.nextFloat() * 0.2f);
            }
            if (this.digging >= DIG_TICKS && pig.level() instanceof ServerLevel level) {
                if (isTruffleGround(level, this.spot)) {
                    pig.unearth(level, this.spot);
                } else {
                    pig.truffleCooldown = 200;
                }
                this.spot = null;
            }
        }

        @Override
        public void stop() {
            TrufflePig.this.setDigging(false);
            if (this.spot != null && TrufflePig.this.truffleCooldown <= 0) {
                TrufflePig.this.truffleCooldown = 300;           // abgebrochen: bald noch einmal
            }
            this.spot = null;
        }
    }
}
