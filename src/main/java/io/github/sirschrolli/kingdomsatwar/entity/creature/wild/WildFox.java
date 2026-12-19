package io.github.sirschrolli.kingdomsatwar.entity.creature.wild;

import io.github.sirschrolli.kingdomsatwar.entity.ReplacesVanilla;
import io.github.sirschrolli.kingdomsatwar.entity.creature.Companions;
import io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmAnimals;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.EnumSet;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.fish.AbstractFish;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Fuchs – ersetzt den Vanilla-Fuchs. Rotfuchs in Taiga und Wäldern (selten als Silberfuchs), Polarfuchs im Schnee,
 * Wüstenfuchs (Fennek) mit riesigen Ohren in Wüste und Tafelbergen. Schläft tagsüber, lauert, springt auf Beute,
 * trägt Dinge im Maul, pflückt Beeren und vertraut seinen Züchtern – alles wie bei Vanilla.
 *
 * <p><b>Zähmen (2.5.4):</b> Wer sich geduckt heranschleicht, kann einem erwachsenen Fuchs ein <b>rohes Hühnchen</b> reichen – etwa
 * jedes fünfte macht ihn zum Gefährten (aufrecht kommt man ohnehin nicht nahe genug heran). Gezähmt vertraut er seinem Herrn wie ein
 * Fuchs seinem Züchter, folgt ihm, sitzt auf Befehl (Rechtsklick mit leerer Hand), verteidigt ihn und fällt an, wen sein Herr
 * angreift – aber er lässt dessen Hühner in Ruhe. <b>Der Spürfuchs:</b> Hin und wieder (alle fünf bis zehn Minuten) schnüffelt er
 * am Boden, gräbt etwas aus und bringt es seinem Herrn – meist Kleinkram, selten etwas Glänzendes.
 */
public class WildFox extends Fox implements ReplacesVanilla, OwnableEntity {
    public enum Breed implements FarmAnimals.Breed { ROT, POLAR, WUESTE, SILBER }

    /** Etwa jedes so-vielte Hühnchen zähmt ihn. */
    public static final int TAME_CHANCE = 5;
    /** Gezähmt hält er mehr aus. */
    public static final double TAME_HEALTH = 20.0;
    /** So oft (Takte) gräbt er etwas aus: zwischen MIN und MIN + SPREAD. */
    public static final int FIND_MIN = 6000;
    public static final int FIND_SPREAD = 6000;

    private static final EntityDataAccessor<Integer> DATA_BREED =
            SynchedEntityData.defineId(WildFox.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Optional<EntityReference<LivingEntity>>> DATA_OWNER =
            SynchedEntityData.defineId(WildFox.class, EntityDataSerializers.OPTIONAL_LIVING_ENTITY_REFERENCE);

    private boolean orderedToSit;
    /** Takte bis zum nächsten Fund. */
    private int findTicks = FIND_MIN;
    /** So lange hebt er nichts auf (das Mitgebrachte gehört seinem Herrn). */
    private int pickupPause;

    public WildFox(EntityType<? extends WildFox> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Fox.createAttributes();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_BREED, 0);
        builder.define(DATA_OWNER, Optional.empty());
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        // gezähmt: sitzen auf Befehl, dem Herrn folgen, ihm Funde bringen, mit ihm kämpfen
        this.goalSelector.addGoal(1, new SitGoal());
        this.goalSelector.addGoal(6, new FollowOwnerGoal());
        this.goalSelector.addGoal(6, new FindGoal());
        this.targetSelector.addGoal(2, new AssistOwnerGoal());
    }

    public Breed getBreed() {
        return FarmAnimals.byId(Breed.values(), this.entityData.get(DATA_BREED));
    }

    public void setBreed(Breed breed) {
        this.entityData.set(DATA_BREED, breed.ordinal());
    }

    public static Breed breedFor(Holder<Biome> biome, RandomSource random) {
        if (WildAnimals.snowy(biome)) {
            return FarmAnimals.pick(random, 85, 15) == 0 ? Breed.POLAR : Breed.ROT;
        }
        if (WildAnimals.desert(biome) || WildAnimals.badlands(biome)) {
            return Breed.WUESTE;
        }
        if (WildAnimals.taiga(biome)) {
            return FarmAnimals.pick(random, 90, 10) == 0 ? Breed.ROT : Breed.SILBER;
        }
        return FarmAnimals.pick(random, 96, 4) == 0 ? Breed.ROT : Breed.SILBER;
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData groupData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, groupData);
        this.setBreed(breedFor(level.getBiome(this.blockPosition()), WildAnimals.herd(this.blockPosition(), 37)));
        return data;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("Breed", this.getBreed().id());
        EntityReference.store(this.getOwnerReference(), output, "Owner");
        output.putBoolean("OrderedToSit", this.orderedToSit);
        output.putInt("FindTicks", this.findTicks);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setBreed(FarmAnimals.byName(Breed.values(), input.getStringOr("Breed", "rot"), Breed.ROT));
        EntityReference<LivingEntity> owner = EntityReference.readWithOldOwnerConversion(input, "Owner", this.level());
        this.entityData.set(DATA_OWNER, Optional.ofNullable(owner));
        this.orderedToSit = input.getBooleanOr("OrderedToSit", false);
        this.findTicks = input.getIntOr("FindTicks", FIND_MIN);
        this.applyTameHealth();
    }

    @Override
    public @Nullable WildFox getBreedOffspring(ServerLevel level, AgeableMob partner) {
        WildFox kit = ModEntities.FOX.get().create(level, EntitySpawnReason.BREEDING);
        if (kit != null) {
            Breed other = partner instanceof WildFox fox ? fox.getBreed() : this.getBreed();
            kit.setBreed(FarmAnimals.inherit(this.random, this.getBreed(), other, breedFor(level.getBiome(this.blockPosition()), this.random)));
            // die Jungen gezähmter Füchse gehören demselben Herrn
            if (this.isTame()) {
                kit.entityData.set(DATA_OWNER, Optional.ofNullable(this.getOwnerReference()));
                kit.setPersistenceRequired();
                kit.applyTameHealth();
            }
        }
        return kit;
    }

    // =====================================================================================
    // Gezähmt (2.5.4)
    // =====================================================================================

    @Override
    public @Nullable EntityReference<LivingEntity> getOwnerReference() {
        return this.entityData.get(DATA_OWNER).orElse(null);
    }

    public boolean isTame() {
        return this.getOwnerReference() != null;
    }

    public boolean isOwnedBy(LivingEntity entity) {
        EntityReference<LivingEntity> owner = this.getOwnerReference();
        return owner != null && owner.matches(entity);
    }

    public boolean isOrderedToSit() {
        return this.orderedToSit;
    }

    public void setOrderedToSit(boolean sit) {
        this.orderedToSit = sit;
        this.setSitting(sit);
        if (sit) {
            this.getNavigation().stop();
            this.setTarget(null);
        }
    }

    /** Sein Herr in der Nähe (dieselbe Welt, lebendig, kein Zuschauer). */
    public @Nullable LivingEntity presentOwner() {
        LivingEntity owner = this.getOwner();
        return owner != null && owner.isAlive() && !owner.isSpectator() && owner.level() == this.level() ? owner : null;
    }

    /** Gehört fortan dem Spieler und vertraut ihm (wie einem Züchter) – ohne Fortschritt, ohne Befehl. */
    public void setOwner(Player player) {
        this.entityData.set(DATA_OWNER, Optional.of(EntityReference.of(player)));
        // der Vanilla-Fuchs vertraut, wem er beim Schlüpfen aus dem Ei „gehört“ – derselbe Weg macht den Herrn vertraut
        this.onOffspringSpawnedFromEgg(player, this);
        this.setPersistenceRequired();
        this.applyTameHealth();
    }

    /** Zähmt ihn: er gehört dem Spieler, vertraut ihm und setzt sich erst einmal hin. */
    public void tame(Player player) {
        this.setOwner(player);
        this.setHealth(this.getMaxHealth());
        this.setOrderedToSit(true);
        this.findTicks = FIND_MIN / 2 + this.random.nextInt(FIND_SPREAD);
        if (player instanceof ServerPlayer server) {
            CriteriaTriggers.TAME_ANIMAL.trigger(server, this);
        }
    }

    private void applyTameHealth() {
        var health = this.getAttribute(Attributes.MAX_HEALTH);
        if (health != null && this.isTame() && health.getBaseValue() < TAME_HEALTH) {
            health.setBaseValue(TAME_HEALTH);
        }
    }

    /** Ein rohes Hühnchen: damit zähmt (und heilt) man ihn. */
    public static boolean isTreat(ItemStack stack) {
        return stack.is(Items.CHICKEN);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (this.isTame()) {
            if (this.isOwnedBy(player)) {
                if (isTreat(stack) && this.getHealth() < this.getMaxHealth()) {
                    if (this.level() instanceof ServerLevel level) {
                        ItemStack bite = stack.copyWithCount(1);
                        stack.consume(1, player);
                        this.heal(4.0f);
                        this.eatTreat(level, bite);
                    }
                    return InteractionResult.SUCCESS;
                }
                if (stack.isEmpty() && hand == InteractionHand.MAIN_HAND) {
                    if (!this.level().isClientSide()) {
                        this.setOrderedToSit(!this.orderedToSit);
                    }
                    return InteractionResult.SUCCESS.withoutItem();
                }
            }
            return super.mobInteract(player, hand);
        }
        if (isTreat(stack) && !this.isBaby()) {
            if (this.level() instanceof ServerLevel level) {
                this.offerTreat(level, player, stack);
            }
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    /** Wer aufrecht kommt, vor dem scheut er; wer sich duckt, dem frisst er aus der Hand – und nimmt ihn selten an. */
    private void offerTreat(ServerLevel level, Player player, ItemStack stack) {
        if (!player.isDiscrete()) {
            this.playSound(SoundEvents.FOX_AGGRO, 0.8f, 1.2f);
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.fox.shy").withStyle(ChatFormatting.GRAY));
            return;
        }
        ItemStack bite = stack.copyWithCount(1);
        stack.consume(1, player);
        this.eatTreat(level, bite);
        if (this.random.nextInt(TAME_CHANCE) == 0 && !net.neoforged.neoforge.event.EventHooks.onAnimalTame(this, player)) {
            this.tame(player);
            level.sendParticles(ParticleTypes.HEART, this.getX(), this.getY() + 0.6, this.getZ(), 7, 0.3, 0.25, 0.3, 0.02);
            Companions.welcome(player, this);
            if (player instanceof ServerPlayer server) {
                server.sendSystemMessage(Component.translatable("message.kingdomsatwar.fox.tamed_hint").withStyle(ChatFormatting.GRAY));
            }
        } else {
            level.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY() + 0.6, this.getZ(), 7, 0.3, 0.25, 0.3, 0.02);
        }
    }

    private void eatTreat(ServerLevel level, ItemStack bite) {
        Vec3 mouth = this.getEyePosition().add(Vec3.directionFromRotation(0.0f, this.yBodyRot).scale(0.35));
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, bite.getItem()), mouth.x, mouth.y, mouth.z, 6, 0.08, 0.05, 0.08, 0.04);
        this.playSound(SoundEvents.FOX_EAT, 1.0f, 1.0f);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level() instanceof ServerLevel && this.isTame()) {
            if (this.findTicks > 0 && !this.orderedToSit) {
                this.findTicks--;
            }
            if (this.pickupPause > 0) {
                this.pickupPause--;
            }
        }
    }

    /** Gezähmt lässt er die Hühner und Kaninchen (und Fische) in Ruhe – es sei denn, sein Herr kämpft mit ihnen. */
    @Override
    public void setTarget(@Nullable LivingEntity target) {
        if (target != null && this.isTame() && (target instanceof Animal || target instanceof AbstractFish)) {
            LivingEntity owner = this.getOwner();
            if (owner == null || owner.getLastHurtMob() != target && owner.getLastHurtByMob() != target) {
                return;
            }
        }
        super.setTarget(target);
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return !this.isOwnedBy(target) && super.canAttack(target);
    }

    @Override
    protected boolean considersEntityAsAlly(Entity entity) {
        if (this.isTame()) {
            LivingEntity owner = this.getOwner();
            if (entity == owner) {
                return true;
            }
            if (owner != null) {
                return owner.isAlliedTo(entity);
            }
        }
        return super.considersEntityAsAlly(entity);
    }

    @Override
    public boolean wantsToPickUp(ServerLevel level, ItemStack stack) {
        return this.pickupPause <= 0 && super.wantsToPickUp(level, stack);
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return !this.isTame() && super.removeWhenFarAway(distSqr);
    }

    @Override
    public void die(DamageSource source) {
        Component message = this.getCombatTracker().getDeathMessage();
        super.die(source);
        if (this.dead && this.level() instanceof ServerLevel level && level.getGameRules().get(GameRules.SHOW_DEATH_MESSAGES)
                && this.getOwner() instanceof ServerPlayer owner) {
            owner.sendSystemMessage(message);
        }
    }

    // ------------------------------------------------------------------ Funde

    /** Was er ausgräbt: meist Kleinkram, selten etwas Glänzendes (Gewichte). */
    private static final Item[] FINDS = {Items.BONE, Items.STICK, Items.FEATHER, Items.RABBIT_HIDE, Items.STRING, Items.FLINT,
            Items.LEATHER, Items.BROWN_MUSHROOM, Items.RED_MUSHROOM, Items.EGG, Items.RABBIT_FOOT, Items.GOLD_NUGGET};
    private static final int[] FIND_WEIGHTS = {18, 14, 14, 12, 10, 8, 6, 6, 4, 4, 2, 2};

    /** Ein Fund aus der Liste (gewichtet). */
    public static ItemStack rollFind(RandomSource random) {
        int total = 0;
        for (int w : FIND_WEIGHTS) {
            total += w;
        }
        int roll = random.nextInt(total);
        for (int i = 0; i < FINDS.length; i++) {
            roll -= FIND_WEIGHTS[i];
            if (roll < 0) {
                return new ItemStack(FINDS[i]);
            }
        }
        return new ItemStack(Items.STICK);
    }

    /** Hier kann er graben: Erde, Gras, Moos, Schlamm, Sand, Schnee, Kies, Laub. */
    private static boolean diggable(BlockState ground) {
        return ground.is(BlockTags.SUBSTRATE_OVERWORLD) || ground.is(BlockTags.SAND) || ground.is(BlockTags.SNOW)
                || ground.is(BlockTags.LEAVES) || ground.is(net.minecraft.world.level.block.Blocks.GRAVEL);
    }

    /** Für Tests und die Vorführung: gleich graben. */
    public void findSoon() {
        this.findTicks = 0;
    }

    /** Spuckt das Mitgebrachte vor seinem Herrn aus. */
    private void present(LivingEntity owner) {
        ItemStack stack = this.getItemBySlot(EquipmentSlot.MAINHAND);
        if (stack.isEmpty()) {
            return;
        }
        this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        Vec3 mouth = this.getEyePosition().add(Vec3.directionFromRotation(0.0f, this.yBodyRot).scale(0.3));
        ItemEntity item = new ItemEntity(this.level(), mouth.x, mouth.y - 0.1, mouth.z, stack);
        Vec3 toward = owner.position().subtract(mouth).multiply(1, 0, 1);
        toward = toward.lengthSqr() < 1.0e-4 ? Vec3.ZERO : toward.normalize().scale(0.12);
        item.setDeltaMovement(toward.x, 0.18, toward.z);
        item.setPickUpDelay(10);
        item.setThrower(this);
        this.level().addFreshEntity(item);
        this.playSound(SoundEvents.FOX_SPIT, 1.0f, 1.0f);
        this.pickupPause = 200;
        if (owner instanceof ServerPlayer server) {
            server.sendOverlayMessage(Component.translatable("message.kingdomsatwar.fox.find", this.getDisplayName(), stack.getHoverName())
                    .withStyle(ChatFormatting.GOLD));
        }
    }

    // =====================================================================================
    // Ziele (nur gezähmt)
    // =====================================================================================

    /** Sitzt auf Befehl (und bleibt sitzen). */
    final class SitGoal extends Goal {
        SitGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.JUMP, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return WildFox.this.orderedToSit && WildFox.this.isTame() && !WildFox.this.isInWater() && WildFox.this.onGround();
        }

        @Override
        public boolean canContinueToUse() {
            return WildFox.this.orderedToSit && !WildFox.this.isInWater();
        }

        @Override
        public void start() {
            WildFox.this.getNavigation().stop();
        }

        @Override
        public void tick() {
            if (!WildFox.this.isSitting() && !WildFox.this.isSleeping()) {
                WildFox.this.setSitting(true);
            }
        }

        @Override
        public void stop() {
            WildFox.this.setSitting(false);
        }
    }

    /** Folgt seinem Herrn (weckt ihn auch aus dem Schlaf); ist der zu weit fort, springt er zu ihm. */
    final class FollowOwnerGoal extends Goal {
        private static final double START = 10.0;
        private static final double STOP = 3.0;
        private static final double TELEPORT = 16.0;
        private @Nullable LivingEntity owner;
        private int recalc;

        FollowOwnerGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            WildFox fox = WildFox.this;
            LivingEntity owner = fox.presentOwner();
            if (owner == null || fox.orderedToSit || fox.isPassenger() || fox.isLeashed()) {
                return false;
            }
            double d = fox.distanceToSqr(owner);
            if (d < START * START || fox.getTarget() != null && d < TELEPORT * TELEPORT * 2.25) {
                return false;
            }
            this.owner = owner;
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            WildFox fox = WildFox.this;
            return this.owner != null && this.owner.isAlive() && !fox.orderedToSit && !fox.getNavigation().isDone()
                    && fox.distanceToSqr(this.owner) > STOP * STOP;
        }

        @Override
        public void start() {
            this.recalc = 0;
            WildFox.this.setSitting(false);
        }

        @Override
        public void stop() {
            this.owner = null;
            WildFox.this.getNavigation().stop();
        }

        @Override
        public void tick() {
            WildFox fox = WildFox.this;
            if (this.owner == null) {
                return;
            }
            fox.getLookControl().setLookAt(this.owner, 10.0f, fox.getMaxHeadXRot());
            if (--this.recalc > 0) {
                return;
            }
            this.recalc = this.adjustedTickDelay(10);
            if (fox.distanceToSqr(this.owner) >= TELEPORT * TELEPORT) {
                fox.teleportNear(this.owner.blockPosition());
            } else {
                fox.getNavigation().moveTo(this.owner, 1.3);
            }
        }
    }

    /** Wie ein gezähmter Wolf: ein paar Versuche rund um den Herrn, nur auf begehbaren Boden. */
    void teleportNear(BlockPos around) {
        for (int attempt = 0; attempt < 10; attempt++) {
            int dx = this.random.nextIntBetweenInclusive(-3, 3);
            int dz = this.random.nextIntBetweenInclusive(-3, 3);
            if (Math.abs(dx) < 2 && Math.abs(dz) < 2) {
                continue;
            }
            BlockPos pos = around.offset(dx, this.random.nextIntBetweenInclusive(-1, 1), dz);
            if (WalkNodeEvaluator.getPathTypeStatic(this, pos) != PathType.WALKABLE) {
                continue;
            }
            if (!this.level().noCollision(this, this.getBoundingBox().move(pos.subtract(this.blockPosition())))) {
                continue;
            }
            this.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, this.getYRot(), this.getXRot());
            this.getNavigation().stop();
            return;
        }
    }

    /** Der Spürfuchs: schnüffelt, gräbt etwas aus und bringt es seinem Herrn. */
    final class FindGoal extends Goal {
        private static final int DIG = 40;
        private int ticks;
        private boolean carrying;

        FindGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            WildFox fox = WildFox.this;
            LivingEntity owner = fox.presentOwner();
            return fox.findTicks <= 0 && owner != null && !fox.orderedToSit && fox.onGround() && !fox.isInWater() && fox.getTarget() == null
                    && fox.getItemBySlot(EquipmentSlot.MAINHAND).isEmpty() && fox.distanceToSqr(owner) < 12.0 * 12.0
                    && diggable(fox.level().getBlockState(fox.blockPosition().below()));
        }

        @Override
        public boolean canContinueToUse() {
            WildFox fox = WildFox.this;
            return this.ticks > 0 && fox.presentOwner() != null && !fox.orderedToSit && fox.getTarget() == null
                    && (!this.carrying || !fox.getItemBySlot(EquipmentSlot.MAINHAND).isEmpty());
        }

        @Override
        public void start() {
            WildFox fox = WildFox.this;
            this.ticks = DIG;
            this.carrying = false;
            fox.getNavigation().stop();
            fox.setSitting(false);
            fox.playSound(SoundEvents.FOX_SNIFF, 1.0f, 1.0f);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            WildFox fox = WildFox.this;
            LivingEntity owner = fox.presentOwner();
            if (owner == null || !(fox.level() instanceof ServerLevel level)) {
                return;
            }
            this.ticks--;
            if (!this.carrying) {
                // schnüffeln und scharren: die Nase am Boden, Erdbrocken fliegen
                BlockPos below = fox.blockPosition().below();
                BlockState ground = level.getBlockState(below);
                Vec3 nose = fox.position().add(Vec3.directionFromRotation(0.0f, fox.yBodyRot).scale(0.45));
                fox.getLookControl().setLookAt(nose.x, fox.getY() - 0.6, nose.z);
                if (this.ticks % 4 == 0) {
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), nose.x, fox.getY() + 0.05, nose.z, 4, 0.12, 0.02, 0.12, 0.1);
                }
                if (this.ticks % 12 == 0) {
                    fox.playSound(ground.getSoundType(level, below, fox).getHitSound(), 0.6f, 0.9f);
                }
                if (this.ticks <= 0) {
                    ItemStack find = rollFind(fox.random);
                    fox.setItemSlot(EquipmentSlot.MAINHAND, find);
                    fox.setGuaranteedDrop(EquipmentSlot.MAINHAND);
                    fox.playSound(SoundEvents.FOX_SNIFF, 1.0f, 1.3f);
                    this.carrying = true;
                    this.ticks = 400;
                }
                return;
            }
            // zum Herrn tragen und vor ihm ausspucken
            fox.getLookControl().setLookAt(owner, 10.0f, fox.getMaxHeadXRot());
            if (fox.distanceToSqr(owner) < 2.2 * 2.2) {
                fox.getNavigation().stop();
                fox.present(owner);
                this.ticks = 0;
            } else if (this.ticks % 10 == 0) {
                fox.getNavigation().moveTo(owner, 1.25);
            }
        }

        @Override
        public void stop() {
            WildFox fox = WildFox.this;
            fox.findTicks = FIND_MIN + fox.random.nextInt(FIND_SPREAD);
            fox.getNavigation().stop();
            // nicht angekommen: dann legt er es eben hier ab
            if (this.carrying && !fox.getItemBySlot(EquipmentSlot.MAINHAND).isEmpty()) {
                ItemStack stack = fox.getItemBySlot(EquipmentSlot.MAINHAND);
                fox.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                fox.spawnAtLocation((ServerLevel) fox.level(), stack);
                fox.pickupPause = 200;
            }
            this.carrying = false;
        }
    }

    /** Fällt an, was sein Herr angreift (wie ein gezähmter Wolf). */
    final class AssistOwnerGoal extends TargetGoal {
        private @Nullable LivingEntity ownerTarget;
        private int timestamp;

        AssistOwnerGoal() {
            super(WildFox.this, false);
            this.setFlags(EnumSet.of(Goal.Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            WildFox fox = WildFox.this;
            LivingEntity owner = fox.presentOwner();
            if (owner == null || fox.orderedToSit) {
                return false;
            }
            this.ownerTarget = owner.getLastHurtMob();
            return owner.getLastHurtMobTimestamp() != this.timestamp && this.ownerTarget != null
                    && this.canAttack(this.ownerTarget, TargetingConditions.DEFAULT) && Companions.wantsToAttack(this.ownerTarget, owner);
        }

        @Override
        public void start() {
            LivingEntity owner = WildFox.this.getOwner();
            this.mob.setTarget(this.ownerTarget);
            if (owner != null) {
                this.timestamp = owner.getLastHurtMobTimestamp();
            }
            super.start();
        }
    }

    /** Wie der Vanilla-Fuchs: Beerensträucher bremsen nicht … */
    @Override
    public void makeStuckInBlock(BlockState state, Vec3 speedMultiplier) {
        if (!WildAnimals.ignoresBush(state)) {
            super.makeStuckInBlock(state, speedMultiplier);
        }
    }

    /** … und stechen nicht. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return !WildAnimals.isBushDamage(source) && super.hurtServer(level, source, damage);
    }

    @Override
    protected Component getTypeName() {
        return FarmAnimals.typeName(this.getType(), this.getBreed());
    }
}
