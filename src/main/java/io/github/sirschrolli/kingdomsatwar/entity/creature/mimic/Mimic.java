package io.github.sirschrolli.kingdomsatwar.entity.creature.mimic;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWorlds;
import io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SpoilsEvents;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.ContainerUser;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Die Mimik (seit 3.4.1): eine Truhe, die beißt. Sie steht still wie jede andere Truhe, in einem Bauwerk genau dort, wo eine stand
 * ({@link MimicLairs}; bis 1.1.3 auch in Höhlen), und in Dungeons wird jede dritte Truhe, die das Truhenmonster verflucht hat, zu einer. Wer sie öffnen will oder zu lange neben ihr steht, den beißt sie:
 * Der Deckel springt auf, darunter Zähne, eine lange Zunge und zwei gelbe Augen, und auf vier krummen Beinen rennt sie ihm nach. Findet
 * sie eine Weile niemanden mehr, kehrt sie an ihren Platz zurück (seit 1.1.6; vorher setzte sie sich hin, wo sie gerade war, auch mitten in
 * einer Höhle), genau ausgerichtet, und ist wieder eine Truhe. Verraten tut sie sich nur selten: Ab und zu hebt sich ihr Deckel einen Spalt
 * mit leisem Knarren – und wer den Talisman der Wahrheit trägt, sieht es zwischen Deckel und Kasten rot schimmern.
 *
 * <p>Wer mit Gold in der Hand kommt, den beißt sie nicht: Sie frisst es (seit 1.1 im Mittel neun Goldbarren), und ist sie satt, wird
 * sie zahm. Dann folgt sie als Truhe auf Beinen, trägt 27 Gegenstände (Rechtsklick), wartet auf Schleichen und Rechtsklick als Truhe
 * und beißt, wen ihr Herr bekämpft – und jeden Fremden, der in sie hineingreifen will.
 */
public class Mimic extends TamableAnimal {
    public static final byte EVENT_BITE = 123;
    public static final byte EVENT_PEEK = 124;
    public static final byte EVENT_MUNCH = 125;
    /** So lange (Ticks) muss jemand neben ihr stehen, bis sie zuschnappt. */
    public static final int LURE_TICKS = 40;
    /** So lange (Ticks) ohne Ziel, dann setzt sie sich wieder als Truhe hin – an ihrem Platz, wenn sie einen hat. */
    public static final int REST_TICKS = 160;
    /** So lange (Ticks) sucht sie den Weg zu ihrem Platz; danach steht sie dort, sobald niemand hinsieht. */
    public static final int STRAY_TICKS = 200;
    /** Jeder Goldbarren: bis 1.0 eins zu so vielen, dass sie zahm wird; seit 1.1 rechnet {@code Taming} daraus (im Mittel neun Barren). */
    public static final int TAME_CHANCE = 3;
    /** So viele Plätze hat sie in sich. */
    public static final int PACK_SIZE = 27;
    /** Wie hoch sie auf ihren Beinen steht (Pixel). */
    public static final float LIFT = 5.0f;
    private static final EntityDimensions CHEST = EntityDimensions.scalable(0.875f, 0.875f).withEyeHeight(0.6f);
    private static final EntityDimensions AWAKE = EntityDimensions.scalable(0.875f, 1.05f).withEyeHeight(0.85f);
    private static final DustParticleOptions SHIMMER = new DustParticleOptions(0xB01C22, 0.7f);
    private static final EntityDataAccessor<Boolean> DATA_DISGUISED = SynchedEntityData.defineId(Mimic.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_OPEN = SynchedEntityData.defineId(Mimic.class, EntityDataSerializers.BOOLEAN);

    /** Was sie in sich trägt, wenn sie zahm ist. */
    private final SimpleContainer pack = new SimpleContainer(PACK_SIZE) {
        @Override
        public boolean stillValid(Player player) {
            return Mimic.this.isAlive() && player.distanceToSqr(Mimic.this) < 8.0 * 8.0;
        }

        @Override
        public void startOpen(ContainerUser user) {
            Mimic.this.viewers++;
            Mimic.this.entityData.set(DATA_OPEN, true);
            Mimic.this.playSound(SoundEvents.CHEST_OPEN, 0.7f, 0.8f);
        }

        @Override
        public void stopOpen(ContainerUser user) {
            Mimic.this.viewers = Math.max(0, Mimic.this.viewers - 1);
            if (Mimic.this.viewers == 0) {
                Mimic.this.entityData.set(DATA_OPEN, false);
                Mimic.this.playSound(SoundEvents.CHEST_CLOSE, 0.7f, 0.8f);
            }
        }
    };
    private int viewers;
    private int lure;
    private int idle;
    private int calm;
    private int peekIn = 200;
    /** Die Beute der Truhe, die sie war (aus einem verfluchten Dungeon): Die gibt sie her, wenn sie stirbt. */
    private @Nullable ResourceKey<LootTable> belly;
    private long bellySeed;
    /** Ihr Platz: wo die Truhe stand, die sie ist, und nach welcher Seite sie sah. Nur dort ist sie eine Truhe (aus einem Ei: keiner). */
    private @Nullable BlockPos home;
    private float homeYaw;
    // im Client: wie weit der Deckel offen ist (0..1,15) und wie weit die Beine draußen sind (0..1)
    private float lid;
    private float lidO;
    private float legs;
    private float legsO;
    private int biteTicks;
    private int peekTicks;
    private int munchTicks;

    public Mimic(EntityType<? extends Mimic> type, Level level) {
        super(type, level);
        this.xpReward = 12;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return TamableAnimal.createAnimalAttributes()
                .add(Attributes.MAX_HEALTH, 40.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.ARMOR, 6.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.5)
                .add(Attributes.FOLLOW_RANGE, 20.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.3, true));
        this.goalSelector.addGoal(4, new FollowOwnerGoal(this, 1.2, 8.0f, 2.5f));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8) {
            @Override
            public boolean canUse() {
                return Mimic.this.isTame() && super.canUse();
            }
        });
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8.0f));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
        this.targetSelector.addGoal(3, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Player.class, true) {
            @Override
            public boolean canUse() {
                return !Mimic.this.isTame() && Mimic.this.calm <= 0 && super.canUse();
            }
        });
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_DISGUISED, true);
        builder.define(DATA_OPEN, false);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_DISGUISED.equals(accessor)) {
            this.refreshDimensions();
        }
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        return this.isDisguised() ? CHEST : AWAKE;
    }

    /** Steht sie gerade als Truhe da? */
    public boolean isDisguised() {
        return this.entityData.get(DATA_DISGUISED);
    }

    private void setDisguised(boolean disguised) {
        this.entityData.set(DATA_DISGUISED, disguised);
    }

    /** Ist ihr Inneres gerade offen (ein Herr schaut hinein)? */
    public boolean isPackOpen() {
        return this.entityData.get(DATA_OPEN);
    }

    public SimpleContainer pack() {
        return this.pack;
    }

    public @Nullable ResourceKey<LootTable> belly() {
        return this.belly;
    }

    public @Nullable BlockPos home() {
        return this.home;
    }

    // ------------------------------------------------------------------ als Truhe

    /** Als Truhe rührt sie sich nicht (und denkt nicht). */
    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || this.isDisguised();
    }

    /** Als Truhe ist sie fest wie ein Block: Man geht nicht hindurch und schiebt sie nicht. */
    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) {
        return this.isDisguised() && this.isAlive();
    }

    @Override
    public boolean isPushable() {
        return !this.isDisguised() && super.isPushable();
    }

    /** Sie setzt sich als Truhe hin: genau in die Mitte ihres Blocks, nach einer der vier Seiten gewandt, der Deckel zu. */
    public void settle() {
        float yaw = Math.round(this.getYRot() / 90.0f) * 90.0f;
        BlockPos pos = this.blockPosition();
        this.snapTo(pos.getX() + 0.5, this.getY(), pos.getZ() + 0.5, yaw, 0.0f);
        this.setYBodyRot(yaw);
        this.setYHeadRot(yaw);
        this.yBodyRotO = yaw;
        this.yHeadRotO = yaw;
        this.getNavigation().stop();
        this.setTarget(null);
        this.setAggressive(false);
        this.setDeltaMovement(0.0, Math.min(0.0, this.getDeltaMovement().y), 0.0);
        if (!this.isDisguised()) {
            this.setDisguised(true);
            this.playSound(SoundEvents.CHEST_CLOSE, 0.8f, 0.75f);
        }
        this.lure = 0;
        this.idle = 0;
    }

    /** Sie erwacht: Der Deckel springt auf, die Beine kommen hervor. */
    public void wake() {
        if (this.isDisguised()) {
            this.setDisguised(false);
            this.playSound(SoundEvents.CHEST_OPEN, 0.9f, 0.6f);
            this.playSound(ModSounds.MIMIC_ROAR.get(), 1.2f, 0.9f + this.random.nextFloat() * 0.2f);
        }
        this.lure = 0;
        this.idle = 0;
    }

    /** Sie schnappt nach {@code victim} (aus dem Stand, ohne Anlauf). */
    public void snap(ServerLevel level, LivingEntity victim) {
        if (!this.isTame()) {
            this.setTarget(victim);
        }
        this.getLookControl().setLookAt(victim);
        this.doHurtTarget(level, victim);
        if (victim instanceof ServerPlayer player) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon.mimic").withStyle(ChatFormatting.DARK_RED));
        }
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        level.broadcastEntityEvent(this, EVENT_BITE);
        this.playSound(ModSounds.MIMIC_CHOMP.get(), 1.1f, 0.9f + this.random.nextFloat() * 0.2f);
        return super.doHurtTarget(level, target);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(this.level() instanceof ServerLevel level) || !this.isAlive()) {
            return;
        }
        if (this.calm > 0) {
            this.calm--;
        }
        if (!this.isTame() && (level.getDifficulty() == Difficulty.PEACEFUL || this.belly != null && this.home == null && !this.adopt(level))) {
            this.restore(level);
            this.discard();
            return;
        }
        if (this.isDisguised()) {
            this.setDeltaMovement(0.0, Math.min(0.0, this.getDeltaMovement().y), 0.0);
            if (!this.isTame()) {
                this.lurk(level);
                this.betray(level);
            }
            return;
        }
        LivingEntity target = this.getTarget();
        if (target != null && target.isAlive()) {
            this.idle = 0;
        } else if (!this.isTame()) {
            if (++this.idle >= REST_TICKS) {
                this.rest(level);
            }
        } else if (this.isOrderedToSit() && ++this.idle >= 40 && this.stands()) {
            this.settle();                                  // (sie sollte warten – nach dem Biss setzt sie sich wieder als Truhe hin)
        }
    }

    /** Steht sie auf dem Trockenen und auf festem Boden? */
    private boolean stands() {
        return (this.onGround() || this.isNoAi()) && !this.isInWater();
    }

    /**
     * Niemand mehr da, dem sie nachrennt. Hat sie einen Platz, geht sie dorthin zurück und ist erst dort wieder eine Truhe; findet sie nicht hin,
     * steht sie dort, sobald niemand sie und den Platz sieht. Hat sie keinen (aus einem Ei oder Spawner), setzt sie sich hin, wo sie ist.
     */
    private void rest(ServerLevel level) {
        if (this.home == null) {
            if (this.stands()) {
                this.settle();
            }
            return;
        }
        int late = this.idle - REST_TICKS;
        if (late % 20 == 0 && level.isLoaded(this.home) && !fits(level, this.home)) {
            // (dort hat inzwischen jemand gebaut oder gegraben: gleich daneben)
            BlockPos beside = null;
            for (BlockPos pos : BlockPos.withinManhattan(this.home, 3)) {
                if (Math.abs(pos.getY() - this.home.getY()) <= 1 && fits(level, pos)) {
                    beside = pos.immutable();
                    break;
                }
            }
            if (beside == null) {
                return;
            }
            this.home = beside;
        }
        Vec3 place = Vec3.atBottomCenterOf(this.home);
        if (this.stands() && this.position().distanceToSqr(place) < 1.0) {
            this.settleHome(place);
        } else if (late % 20 == 0) {
            if (late >= STRAY_TICKS && level.isLoaded(this.home) && !MimicLairs.noticed(level, this.blockPosition()) && !MimicLairs.noticed(level, this.home)) {
                this.settleHome(place);
            } else {
                this.getNavigation().moveTo(this.getNavigation().createPath(this.home, 0), 1.0);
            }
        }
    }

    private void settleHome(Vec3 place) {
        this.snapTo(place.x, place.y, place.z, this.homeYaw, 0.0f);
        this.settle();
    }

    /** Könnte bei {@code pos} eine Truhe stehen: nichts im Weg, kein Wasser, fester Boden? */
    private static boolean fits(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && level.getFluidState(pos).isEmpty()
                && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    /**
     * Aus einer Welt von 1.1.4 oder 1.1.5: Sie weiß noch nicht, wo ihre Truhe stand. In einem Bauwerk oder Dungeon ist es dort, wo sie jetzt ist.
     * Steht sie in einem, in dem es keine Mimiken mehr gibt, wird sie wieder die Truhe; ist sie jemandem in eine Höhle nachgerannt und dort sitzen
     * geblieben, verschwindet sie ({@code false}).
     */
    private boolean adopt(ServerLevel level) {
        BlockPos pos = this.blockPosition();
        if (MimicLairs.within(level, pos) || DungeonWorlds.of(level.getServer()).at(this) != null) {
            this.home = pos;
            this.homeYaw = Math.round(this.getYRot() / 90.0f) * 90.0f;
            return true;
        }
        if (!MimicLairs.anywhere(level, pos)) {
            this.belly = null;
        }
        return false;
    }

    /**
     * Ein Rest aus den Höhlen von 1.1 bis 1.1.3 (oder aus einem Spawner): wild, aus keiner Truhe, von niemandem hingestellt, benannt oder festgehalten –
     * und leer (was jemand einer anvertraut hat, geht nie verloren)?
     */
    boolean leftover() {
        return !this.isTame() && this.belly == null && !this.isPersistenceRequired() && !this.hasCustomName() && !this.isPassenger()
                && this.getLeashData() == null && this.pack.isEmpty();
    }

    /** Eine wilde, die einen Platz hat, geht durch kein Portal. */
    @Override
    public boolean canUsePortal(boolean ignorePassenger) {
        return (this.isTame() || this.home == null) && super.canUsePortal(ignorePassenger);
    }

    /** Wer zu lange neben ihr steht (zwei Sekunden), den beißt sie. */
    private void lurk(ServerLevel level) {
        Predicate<Entity> prey = e -> e instanceof Player p && !p.isSpectator() && !p.isCreative() && Math.abs(p.getY() - this.getY()) < 1.6;
        Player near = level.getNearestPlayer(this.getX(), this.getY(), this.getZ(), 1.9, prey);
        if (near != null && this.calm <= 0) {
            if (++this.lure >= LURE_TICKS) {
                this.wake();
                this.snap(level, near);
            }
        } else {
            this.lure = Math.max(0, this.lure - 2);
        }
    }

    /**
     * Ab und zu verrät sie sich: Der Deckel hebt sich einen Spalt, mit leisem Knarren. Wer den Talisman der Wahrheit trägt, sieht es
     * außerdem immer wieder zwischen Deckel und Kasten rot schimmern.
     */
    private void betray(ServerLevel level) {
        if (--this.peekIn <= 0) {
            this.peekIn = 220 + this.random.nextInt(260);
            if (level.getNearestPlayer(this, 10.0) != null) {
                level.broadcastEntityEvent(this, EVENT_PEEK);
                this.playSound(ModSounds.MIMIC_CREAK.get(), 0.35f, 0.8f + this.random.nextFloat() * 0.15f);
            }
        }
        if (this.tickCount % 25 == 0) {
            Vec3 front = Vec3.directionFromRotation(0.0f, this.yBodyRot);
            Vec3 seam = this.position().add(front.x * 0.46, 0.57, front.z * 0.46);
            for (ServerPlayer player : level.players()) {
                if (player.distanceToSqr(this) < 14.0 * 14.0 && SpoilsEvents.truth(player)) {
                    level.sendParticles(player, SHIMMER, false, false, seam.x, seam.y, seam.z, 2, 0.22, 0.01, 0.22, 0.0);
                }
            }
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (this.isDisguised() && !this.isInvulnerableTo(level, source)) {
            if (this.isTame()) {
                this.setOrderedToSit(false);
            }
            this.wake();
            if (!this.isTame() && source.getEntity() instanceof LivingEntity attacker
                    && !(attacker instanceof Player player && (player.isCreative() || player.isSpectator()))) {
                this.setTarget(attacker);
            }
        }
        return super.hurtServer(level, source, amount);
    }

    // ------------------------------------------------------------------ Gold, Zähmen, ihr Inneres

    private static boolean isGold(ItemStack stack) {
        return stack.is(Items.GOLD_INGOT);
    }

    /** Sie wird nicht angelockt und vermehrt sich nicht. */
    @Override
    public boolean isFood(ItemStack stack) {
        return false;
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
        if (!(this.level() instanceof ServerLevel level)) {
            return isGold(stack) || this.isTame() || this.isDisguised() ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }
        if (isGold(stack) && (!this.isTame() || this.getHealth() < this.getMaxHealth())) {
            this.feed(level, player, stack);
            return InteractionResult.SUCCESS;
        }
        if (this.isTame()) {
            if (!this.isOwnedBy(player)) {
                // wer fremd ist und hineingreifen will, den beißt sie
                this.wake();
                this.snap(level, player);
                return InteractionResult.SUCCESS;
            }
            if (player.isSecondaryUseActive()) {
                boolean sit = !this.isOrderedToSit();
                this.setOrderedToSit(sit);
                if (sit) {
                    this.settle();
                } else {
                    this.wake();
                }
                return InteractionResult.SUCCESS;
            }
            player.openMenu(new SimpleMenuProvider((id, inventory, p) -> ChestMenu.threeRows(id, inventory, this.pack), this.getDisplayName()));
            return InteractionResult.SUCCESS;
        }
        if (this.isDisguised()) {
            // wer sie öffnen will, den beißt sie
            if (this.calm <= 0) {
                this.wake();
                this.snap(level, player);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    /** Ein Goldbarren: Sie kaut ihn (und beißt so lange nicht); wild wird sie vielleicht zahm, zahm heilt er sie. */
    private void feed(ServerLevel level, Player player, ItemStack stack) {
        stack.consume(1, player);
        this.calm = 60;
        this.lure = 0;
        level.broadcastEntityEvent(this, EVENT_MUNCH);
        this.playSound(ModSounds.MIMIC_MUNCH.get(), 1.0f, 0.9f + this.random.nextFloat() * 0.2f);
        if (this.isTame()) {
            this.heal(8.0f);
            level.broadcastEntityEvent(this, (byte) 7);
            return;
        }
        if (io.github.sirschrolli.kingdomsatwar.entity.creature.Taming.wins(this, player, TAME_CHANCE)) {
            this.tame(player);
            this.home = null;
            this.setOrderedToSit(false);
            this.wake();
            this.setTarget(null);
            this.setAggressive(false);
            this.getNavigation().stop();
            this.unpack(level, player);
            level.broadcastEntityEvent(this, (byte) 7);
            if (player instanceof ServerPlayer server) {
                Achievements.grant(server, "adventure/mimic_tame");
                server.sendSystemMessage(Component.translatable("message.kingdomsatwar.mimic.tamed").withStyle(ChatFormatting.GREEN));
                server.sendOverlayMessage(Component.translatable("message.kingdomsatwar.mimic.hint").withStyle(ChatFormatting.GRAY));
            }
        } else {
            level.broadcastEntityEvent(this, (byte) 6);
            if (this.getTarget() == player) {
                this.setTarget(null);
            }
        }
    }

    /** Wie ein Wolf: keine Creeper, Rüstungsständer, gezähmten Tiere, keine Spieler, die der Herr nicht angreifen darf. */
    @Override
    public boolean wantsToAttack(LivingEntity target, LivingEntity owner) {
        return io.github.sirschrolli.kingdomsatwar.entity.creature.Companions.wantsToAttack(target, owner);
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return !this.isTame() && this.belly == null;
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData groupData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, groupData);
        this.setYRot(90.0f * this.random.nextInt(4));
        this.settle();
        if (reason == EntitySpawnReason.SPAWN_ITEM_USE || reason == EntitySpawnReason.COMMAND || reason == EntitySpawnReason.DISPENSER) {
            this.setPersistenceRequired();                  // (die hat jemand mit Absicht hingestellt: Sie bleibt, siehe leftover)
        }
        return data;
    }

    // ------------------------------------------------------------------ aus einer Truhe

    /**
     * Die verfluchte Truhe bei {@code pos} wird zur Mimik: Die Truhe verschwindet (ihre Beute steckt nun in der Mimik und fällt, wenn
     * sie stirbt), an ihrer Stelle steht die Mimik, nach derselben Seite gewandt, erwacht und schnappt nach {@code victim}.
     */
    public static @Nullable Mimic rise(ServerLevel level, BlockPos pos, ChestBlockEntity chest, @Nullable LivingEntity victim) {
        Mimic mimic = lie(level, pos, chest);
        if (mimic == null) {
            return null;
        }
        mimic.wake();
        if (victim != null) {
            mimic.snap(level, victim);
        }
        return mimic;
    }

    /** Wie {@link #rise}, aber sie bleibt, was sie scheint: An der Stelle der Truhe steht eine, die genauso aussieht ({@link MimicLairs}). */
    static @Nullable Mimic lie(ServerLevel level, BlockPos pos, ChestBlockEntity chest) {
        Mimic mimic = Legends.MIMIC.get().create(level, EntitySpawnReason.TRIGGERED);
        if (mimic == null) {
            return null;
        }
        BlockState state = level.getBlockState(pos);
        Direction facing = state.hasProperty(ChestBlock.FACING) ? state.getValue(ChestBlock.FACING) : Direction.SOUTH;
        mimic.belly = chest.getLootTable();
        mimic.bellySeed = chest.getLootTableSeed();
        chest.setLootTable(null);
        chest.clearContent();
        level.removeBlock(pos, false);
        float yaw = facing.toYRot();
        mimic.home = pos.immutable();
        mimic.homeYaw = yaw;
        mimic.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0.0f);
        mimic.setYBodyRot(yaw);
        mimic.setYHeadRot(yaw);
        mimic.setPersistenceRequired();
        mimic.setOnGround(true);
        level.addFreshEntity(mimic);
        return mimic;
    }

    /** Im friedlichen Spiel gibt es sie nicht: Dann steht an ihrem Platz wieder die Truhe, die sie war, mit ihrer Beute. */
    private void restore(ServerLevel level) {
        boolean back = this.home != null && level.isLoaded(this.home);
        BlockPos pos = back ? this.home : this.blockPosition();
        if (this.belly == null || !level.getBlockState(pos).canBeReplaced()) {
            return;
        }
        level.setBlock(pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.fromYRot(back ? this.homeYaw : this.yBodyRot)),
                Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest) {
            chest.setLootTable(this.belly, this.bellySeed);
        }
        this.belly = null;
    }

    /** Gezähmt: Was in der Truhe war, die sie zu sein schien, liegt jetzt in ihr (was nicht hineinpasst, spuckt sie aus). */
    private void unpack(ServerLevel level, Player owner) {
        this.pour(level, owner, stack -> {
            ItemStack rest = this.pack.addItem(stack);
            if (!rest.isEmpty()) {
                this.spawnAtLocation(level, rest);
            }
        });
    }

    /** Würfelt die Beute der Truhe, die sie war – einmal. */
    private void pour(ServerLevel level, @Nullable Player taker, java.util.function.Consumer<ItemStack> out) {
        if (this.belly == null) {
            return;
        }
        LootTable table = level.getServer().reloadableRegistries().getLootTable(this.belly);
        LootParams.Builder builder = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, this.position());
        if (taker != null) {
            builder.withLuck(taker.getLuck()).withParameter(LootContextParams.THIS_ENTITY, taker);
        }
        this.belly = null;
        table.getRandomItems(builder.create(LootContextParamSets.CHEST), this.bellySeed, out);
    }

    // ------------------------------------------------------------------ Tod und Beute

    /** Die Beute der Truhe, die sie war – sonst was eine Mimik so im Bauch hat; eine zahme gibt nur her, was man ihr anvertraut hat. */
    @Override
    protected void dropFromLootTable(ServerLevel level, DamageSource source, boolean playerKilled) {
        if (this.isTame()) {
            return;
        }
        if (this.belly == null) {
            super.dropFromLootTable(level, source, playerKilled);
            return;
        }
        this.pour(level, this.getLastHurtByPlayer(), stack -> this.spawnAtLocation(level, stack));
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        Containers.dropContents(level, this, this.pack);
    }

    // ------------------------------------------------------------------ Spawnregeln

    /** Von selbst erscheint sie nirgends mehr (seit 1.1.4): Sie lauert nur, wo in einem Bauwerk eine Truhe stand ({@link MimicLairs}). */
    public static boolean checkMimicSpawnRules(EntityType<? extends Mob> type, ServerLevelAccessor level, EntitySpawnReason reason, BlockPos pos,
            RandomSource random) {
        return EntitySpawnReason.isSpawner(reason);
    }

    // ------------------------------------------------------------------ im Client

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide()) {
            return;
        }
        this.lidO = this.lid;
        this.legsO = this.legs;
        this.legs = Mth.approach(this.legs, this.isDisguised() ? 0.0f : 1.0f, 0.14f);
        float target;
        float speed = 0.12f;
        if (this.biteTicks > 0) {
            this.biteTicks--;
            target = this.biteTicks > 3 ? 1.15f : 0.0f;
            speed = 0.38f;
        } else if (this.isPackOpen()) {
            target = 1.0f;
        } else if (this.isDisguised()) {
            if (this.peekTicks > 0) {
                this.peekTicks--;
            }
            target = this.peekTicks > 0 ? 0.08f : 0.0f;
            speed = 0.03f;
        } else if (this.munchTicks > 0) {
            this.munchTicks--;
            target = this.munchTicks % 6 < 3 ? 0.4f : 0.04f;
            speed = 0.2f;
        } else if (this.isAggressive()) {
            target = 0.2f + 0.24f * (0.5f + 0.5f * Mth.sin(this.tickCount * 0.5f));
        } else {
            target = this.isTame() ? 0.1f : 0.22f;
        }
        this.lid = Mth.approach(this.lid, target, speed);
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == EVENT_BITE) {
            this.biteTicks = 8;
        } else if (id == EVENT_PEEK) {
            this.peekTicks = 24;
        } else if (id == EVENT_MUNCH) {
            this.munchTicks = 30;
            for (int i = 0; i < 6; i++) {
                this.level().addParticle(ParticleTypes.WAX_ON, this.getRandomX(0.5), this.getY(0.8), this.getRandomZ(0.5), 0.0, 0.05, 0.0);
            }
        } else {
            super.handleEntityEvent(id);
        }
    }

    /** Im Client: wie weit der Deckel offen ist (0 zu, 1 rechtwinklig auf, bis 1,15 beim Biss). */
    public float lid(float partialTicks) {
        return Mth.lerp(partialTicks, this.lidO, this.lid);
    }

    /** Im Client: wie weit die Beine heraus sind (0 eingezogen, 1 ganz). */
    public float legs(float partialTicks) {
        return Mth.lerp(partialTicks, this.legsO, this.legs);
    }

    // ------------------------------------------------------------------ Klänge

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.isDisguised() ? null : ModSounds.MIMIC_AMBIENT.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 220;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.MIMIC_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.MIMIC_DEATH.get();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(ModSounds.MIMIC_STEP.get(), 0.35f, 1.0f + this.random.nextFloat() * 0.2f);
    }

    // ------------------------------------------------------------------ Speichern

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Disguised", this.isDisguised());
        if (this.belly != null) {
            output.store("Belly", LootTable.KEY_CODEC, this.belly);
            output.putLong("BellySeed", this.bellySeed);
        }
        if (this.home != null) {
            output.store("Home", BlockPos.CODEC, this.home);
            output.putFloat("HomeYaw", this.homeYaw);
        }
        ContainerHelper.saveAllItems(output.child("Pack"), this.pack.getItems());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setDisguised(input.getBooleanOr("Disguised", true));
        this.belly = input.read("Belly", LootTable.KEY_CODEC).orElse(null);
        this.bellySeed = input.getLongOr("BellySeed", 0L);
        this.home = input.read("Home", BlockPos.CODEC).orElse(null);
        this.homeYaw = input.getFloatOr("HomeYaw", 0.0f);
        this.pack.clearContent();
        input.child("Pack").ifPresent(pack -> ContainerHelper.loadAllItems(pack, this.pack.getItems()));
    }
}
