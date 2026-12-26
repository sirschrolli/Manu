package io.github.sirschrolli.kingdomsatwar.entity.creature.bloodhound;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.bounty.Gang;
import io.github.sirschrolli.kingdomsatwar.bounty.Gangs;
import io.github.sirschrolli.kingdomsatwar.bounty.Wanted;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Bounty;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.EnumSet;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.wolf.WolfSoundVariant;
import net.minecraft.world.entity.animal.wolf.WolfSoundVariants;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Der Bluthund (3.4.8): ein großer Spürhund mit Hängeohren und Lefzen, der allein oder zu zweit durch die Taigas streift. Mit rohem
 * Fleisch lässt er sich zähmen; dann trägt er ein Halsband, folgt seinem Herrn (oder bleibt sitzen), wehrt ab, was ihn angreift, und
 * stellt Banditen. Hält ihm sein Herr einen <b>Steckbrief</b> hin, nimmt er die Witterung auf und folgt der Fährte der Bande bis ins
 * Lager: Mit der Nase am Boden läuft er voraus, wartet, wenn der Herr zurückbleibt, und schlägt am Lager mit tiefem Geläut an.
 */
public class Bloodhound extends TamableAnimal {
    /** Die Gestalten: schwarzloh, leberloh, rot (die Bilder in derselben Reihenfolge). */
    public static final int VARIANTS = 3;
    /** Er schnüffelt (am Steckbrief oder mit der Nase am Boden). */
    public static final byte EVENT_SNIFF = 112;
    /** Er schlägt an: das tiefe Geläut am Ende der Fährte. */
    public static final byte EVENT_BAY = 113;
    public static final int TAME_CHANCE = 4;
    /** So nah am Lager (Blöcke, waagrecht) ist die Fährte zu Ende. */
    public static final int ARRIVE = 18;
    /** So weit läuft er seinem Herrn voraus, dann wartet er auf ihn. */
    public static final int LEAD = 16;
    /** Ist der Herr weiter fort, sucht er nicht weiter (er folgt ihm). */
    public static final int LOST = 48;
    /** So weit (Blöcke) läuft er auf einmal die Fährte entlang. */
    static final int STRIDE = 14;
    private static final EntityDataAccessor<Integer> DATA_VARIANT = SynchedEntityData.defineId(Bloodhound.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_TRAILING = SynchedEntityData.defineId(Bloodhound.class, EntityDataSerializers.BOOLEAN);
    /** Die Farbe der Fährte: rostrote Krümel am Boden. */
    private static final DustParticleOptions SCENT = new DustParticleOptions(0xA0442E, 0.8f);

    public final AnimationState sniffAnimation = new AnimationState();
    public final AnimationState bayAnimation = new AnimationState();
    /** Die Bande, deren Fährte er verfolgt (−1: keine), und wo ihr Lager liegt. */
    private int trailGang = -1;
    private @Nullable BlockPos trailCamp;

    public Bloodhound(EntityType<? extends Bloodhound> type, Level level) {
        super(type, level);
        this.setTame(false, false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createAnimalAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.TEMPT_RANGE, 10.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_VARIANT, 0);
        builder.define(DATA_TRAILING, false);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new TamableAnimalPanicGoal(1.5, DamageTypeTags.PANIC_ENVIRONMENTAL_CAUSES));
        this.goalSelector.addGoal(2, new SitWhenOrderedToGoal(this));
        this.goalSelector.addGoal(3, new LeapAtTargetGoal(this, 0.4f));
        this.goalSelector.addGoal(4, new MeleeAttackGoal(this, 1.2, true));
        this.goalSelector.addGoal(5, new TrailGoal());
        this.goalSelector.addGoal(6, new FollowOwnerGoal(this, 1.0, 10.0f, 2.0f));
        this.goalSelector.addGoal(7, new BreedGoal(this, 1.0));
        this.goalSelector.addGoal(8, new TemptGoal(this, 1.1, Bloodhound::isMeat, false));
        this.goalSelector.addGoal(9, new WaterAvoidingRandomStrollGoal(this, 0.9));
        this.goalSelector.addGoal(10, new LookAtPlayerGoal(this, Player.class, 8.0f));
        this.goalSelector.addGoal(10, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
        this.targetSelector.addGoal(3, new HurtByTargetGoal(this));
        // zahm stellt er Banditen (nicht die gefangenen)
        this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, BanditEntity.class, 10, true, false,
                (target, level) -> this.isTame() && !this.isOrderedToSit() && target instanceof BanditEntity bandit && !bandit.isCaptive()));
    }

    // ------------------------------------------------------------------ Gestalt, Futter, Zähmen

    public int getVariant() {
        return this.entityData.get(DATA_VARIANT);
    }

    public void setVariant(int variant) {
        this.entityData.set(DATA_VARIANT, Mth.clamp(variant, 0, VARIANTS - 1));
    }

    /** Folgt er gerade einer Fährte (die Nase am Boden)? */
    public boolean isTrailing() {
        return this.entityData.get(DATA_TRAILING);
    }

    /** Öffentlich für die Vorführung: die Nase am Boden. */
    public void setTrailing(boolean trailing) {
        this.entityData.set(DATA_TRAILING, trailing);
    }

    /** Die Bande, deren Fährte er verfolgt (−1: keine). */
    public int trailGang() {
        return this.trailGang;
    }

    public @Nullable BlockPos trailCamp() {
        return this.trailCamp;
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData groupData) {
        this.setVariant(this.random.nextInt(VARIANTS));
        return super.finalizeSpawn(level, difficulty, reason, groupData);
    }

    /** Fleisch: lockt ihn, zähmt ihn (roh oder gebraten, aber kein verdorbenes) und heilt ihn. */
    public static boolean isMeat(ItemStack stack) {
        return stack.is(ItemTags.MEAT) && !stack.is(Items.ROTTEN_FLESH);
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return isMeat(stack);
    }

    @Override
    protected void applyTamingSideEffects() {
        if (this.isTame()) {
            this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(32.0);
            this.setHealth(32.0f);
        } else {
            this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20.0);
        }
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (this.isTame()) {
            if (this.isOwnedBy(player) && stack.has(Bounty.WANTED.get()) && !this.isBaby()) {
                if (player instanceof ServerPlayer owner) {
                    this.takeScent(owner, stack);
                }
                return InteractionResult.SUCCESS;
            }
            if (this.isFood(stack) && this.getHealth() < this.getMaxHealth()) {
                if (this.level() instanceof ServerLevel) {
                    var food = stack.get(net.minecraft.core.component.DataComponents.FOOD);
                    this.heal(2.0f * (food != null ? food.nutrition() : 2));
                    stack.consume(1, player);
                    this.playSound(SoundEvents.GENERIC_EAT.value(), 0.8f, 0.9f);
                }
                return InteractionResult.SUCCESS;
            }
            InteractionResult result = super.mobInteract(player, hand);
            if (!result.consumesAction() && this.isOwnedBy(player)) {
                this.setOrderedToSit(!this.isOrderedToSit());
                this.jumping = false;
                this.navigation.stop();
                this.setTarget(null);
                return InteractionResult.SUCCESS.withoutItem();
            }
            return result;
        }
        if (!this.isBaby() && this.isFood(stack)) {
            if (this.level() instanceof ServerLevel) {
                stack.consume(1, player);
                if (this.random.nextInt(TAME_CHANCE) == 0 && !net.neoforged.neoforge.event.EventHooks.onAnimalTame(this, player)) {
                    this.tame(player);
                    this.navigation.stop();
                    this.setTarget(null);
                    this.setOrderedToSit(true);
                    this.level().broadcastEntityEvent(this, (byte) 7);
                } else {
                    this.level().broadcastEntityEvent(this, (byte) 6);
                }
            }
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    @Override
    public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        Bloodhound puppy = Legends.BLOODHOUND.get().create(level, EntitySpawnReason.BREEDING);
        if (puppy != null) {
            puppy.setVariant(this.random.nextBoolean() || !(partner instanceof Bloodhound other) ? this.getVariant() : other.getVariant());
            if (this.isTame()) {
                puppy.setOwnerReference(this.getOwnerReference());
                puppy.setTame(true, true);
            }
        }
        return puppy;
    }

    @Override
    public boolean canMate(Animal other) {
        return other != this && other instanceof Bloodhound hound && this.isTame() && hound.isTame() && this.isInLove() && hound.isInLove()
                && !this.isInSittingPose() && !hound.isInSittingPose();
    }

    @Override
    public boolean wantsToAttack(LivingEntity target, LivingEntity owner) {
        if (target instanceof Creeper || target instanceof ArmorStand) {
            return false;
        }
        if (target instanceof Player victim && owner instanceof Player master && !master.canHarmPlayer(victim)) {
            return false;
        }
        return !(target instanceof TamableAnimal animal && animal.isTame());
    }

    /** In den Taigas: auf Gras, Podsol oder Schnee, im Hellen. */
    public static boolean checkBloodhoundSpawnRules(EntityType<Bloodhound> type, LevelAccessor level, EntitySpawnReason reason, BlockPos pos,
            RandomSource random) {
        BlockState below = level.getBlockState(pos.below());
        return (below.is(BlockTags.ANIMALS_SPAWNABLE_ON) || below.is(BlockTags.GRASS_BLOCKS) || below.is(BlockTags.SNOW))
                && level.getRawBrightness(pos, 0) > 8;
    }

    // ------------------------------------------------------------------ die Fährte

    /** Ist die Jagd auf diese Bande noch offen (das Lager wartet oder steht, der Hauptmann ist frei)? */
    private static boolean hunted(@Nullable Gang gang) {
        return gang != null && (gang.state() == Gang.WAITING || gang.state() == Gang.CAMPED);
    }

    /**
     * Der Herr hält ihm einen Steckbrief hin: Er schnüffelt daran und nimmt die Fährte der Bande auf – oder winselt, wenn sie kalt ist
     * (die Bande ist zerschlagen, der Hauptmann gefangen, das Kopfgeld ausgezahlt).
     */
    public void takeScent(ServerPlayer owner, ItemStack poster) {
        Wanted wanted = poster.get(Bounty.WANTED.get());
        ServerLevel level = (ServerLevel) this.level();
        this.getLookControl().setLookAt(owner);
        level.broadcastEntityEvent(this, EVENT_SNIFF);
        this.playSound(ModSounds.BLOODHOUND_SNIFF.get(), 1.0f, this.getVoicePitch());
        Gang gang = wanted == null || wanted.done() ? null : Gangs.of(level.getServer()).get(wanted.gang());
        if (!hunted(gang) || level.dimension() != Level.OVERWORLD) {
            this.playSound(this.wolfSounds().whineSound().value(), 1.0f, this.getVoicePitch());
            owner.sendOverlayMessage(Component.translatable("message.kingdomsatwar.bloodhound.cold", this.getDisplayName())
                    .withStyle(ChatFormatting.GRAY));
            return;
        }
        this.trailGang = gang.id();
        this.trailCamp = gang.camp();
        this.setOrderedToSit(false);
        this.setInSittingPose(false);
        this.setTrailing(true);
        this.playSound(this.wolfSounds().ambientSound().value(), 1.2f, this.getVoicePitch());
        owner.sendOverlayMessage(Component.translatable("message.kingdomsatwar.bloodhound.trail", this.getDisplayName(), gang.name())
                .withStyle(ChatFormatting.GOLD));
        Achievements.grant(owner, "adventure/bloodhound_trail");
    }

    /** Die Fährte ist zu Ende: am Lager (Geläut) oder kalt geworden (Winseln). */
    private void endTrail(boolean found) {
        if (found) {
            this.level().broadcastEntityEvent(this, EVENT_BAY);
            this.playSound(ModSounds.BLOODHOUND_BAY.get(), 2.5f, this.getVoicePitch());
            if (this.getOwner() instanceof ServerPlayer owner && owner.distanceToSqr(this) < (double) LOST * LOST) {
                owner.sendOverlayMessage(Component.translatable("message.kingdomsatwar.bloodhound.found", this.getDisplayName())
                        .withStyle(ChatFormatting.GOLD));
                Achievements.grant(owner, "adventure/bloodhound_camp");
            }
        } else {
            this.playSound(this.wolfSounds().whineSound().value(), 1.0f, this.getVoicePitch());
        }
        this.trailGang = -1;
        this.trailCamp = null;
        this.setTrailing(false);
    }

    /** Wie weit (waagrecht) ist es bis zum Lager? */
    public double campDistance() {
        if (this.trailCamp == null) {
            return Double.MAX_VALUE;
        }
        double dx = this.trailCamp.getX() + 0.5 - this.getX();
        double dz = this.trailCamp.getZ() + 0.5 - this.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide() && this.isTrailing() && this.tickCount % 4 == 0 && this.getDeltaMovement().horizontalDistanceSqr() > 1.0e-3) {
            // die Fährte: rostrote Krümel, wo er schnüffelnd entlangläuft
            Vec3 nose = this.position().add(Vec3.directionFromRotation(0.0f, this.yBodyRot).scale(0.7));
            this.level().addParticle(SCENT, nose.x + (this.random.nextDouble() - 0.5) * 0.3, this.getY() + 0.08,
                    nose.z + (this.random.nextDouble() - 0.5) * 0.3, 0.0, 0.0, 0.0);
        }
    }

    @Override
    public void handleEntityEvent(byte id) {
        switch (id) {
            case EVENT_SNIFF -> this.sniffAnimation.start(this.tickCount);
            case EVENT_BAY -> this.bayAnimation.start(this.tickCount);
            default -> super.handleEntityEvent(id);
        }
    }

    // ------------------------------------------------------------------ Speichern

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Variant", this.getVariant());
        output.putInt("TrailGang", this.trailGang);
        if (this.trailCamp != null) {
            output.store("TrailCamp", BlockPos.CODEC, this.trailCamp);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setVariant(input.getIntOr("Variant", 0));
        this.trailGang = input.getIntOr("TrailGang", -1);
        this.trailCamp = input.read("TrailCamp", BlockPos.CODEC).orElse(null);
        this.setTrailing(this.trailCamp != null && this.trailGang >= 0);
    }

    // ------------------------------------------------------------------ Geräusche: die Stimme eines großen Wolfs, nur tiefer

    private WolfSoundVariant.WolfSoundSet wolfSounds() {
        WolfSoundVariant voice = SoundEvents.WOLF_SOUNDS.get(WolfSoundVariants.SoundSet.BIG);
        return this.isBaby() ? voice.babySounds() : voice.adultSounds();
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        if (this.isTrailing()) {
            return ModSounds.BLOODHOUND_SNIFF.get();
        }
        if (this.random.nextInt(3) == 0) {
            return this.isTame() && this.getHealth() < this.getMaxHealth() * 0.4f ? this.wolfSounds().whineSound().value()
                    : this.wolfSounds().pantSound().value();
        }
        return this.wolfSounds().ambientSound().value();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return this.wolfSounds().hurtSound().value();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return this.wolfSounds().deathSound().value();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(this.wolfSounds().stepSound().value(), 0.15f, 1.0f);
    }

    @Override
    public float getVoicePitch() {
        return this.isBaby() ? 1.3f : 0.82f + (this.random.nextFloat() - 0.5f) * 0.08f;
    }

    // ------------------------------------------------------------------ Ziele

    /**
     * Die Fährte: Mit der Nase am Boden läuft er Stück für Stück (je {@link #STRIDE} Blöcke) in Richtung des Lagers – findet er dort
     * keinen Weg, versucht er es schräg daneben. Bleibt der Herr mehr als {@link #LEAD} Blöcke zurück, wartet er und bellt nach ihm. Am
     * Lager schlägt er an. Alle fünf Sekunden schaut er nach, wo das Lager jetzt liegt (es entsteht erst, wenn jemand nahe kommt) und ob
     * die Jagd noch offen ist.
     */
    final class TrailGoal extends Goal {
        private int recalc;
        private int sniffIn;
        private int barkIn;
        private int check;

        TrailGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            Bloodhound hound = Bloodhound.this;
            if (!hound.isTame() || hound.trailCamp == null || hound.isOrderedToSit() || hound.isBaby() || hound.isPassenger()
                    || hound.getTarget() != null) {
                return false;
            }
            LivingEntity owner = hound.getOwner();
            return owner != null && owner.isAlive() && owner.level() == hound.level() && hound.distanceToSqr(owner) < (double) LOST * LOST;
        }

        @Override
        public boolean canContinueToUse() {
            return this.canUse();
        }

        @Override
        public void start() {
            this.recalc = 0;
            this.sniffIn = 20;
            this.barkIn = 40;
            this.check = 0;
        }

        @Override
        public void stop() {
            Bloodhound.this.getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            Bloodhound hound = Bloodhound.this;
            if (!(hound.level() instanceof ServerLevel level) || hound.trailCamp == null) {
                return;
            }
            if (--this.check <= 0) {
                this.check = 100;
                Gang gang = Gangs.of(level.getServer()).get(hound.trailGang);
                if (!hunted(gang)) {
                    hound.endTrail(false);
                    return;
                }
                hound.trailCamp = gang.camp();
            }
            if (hound.campDistance() < ARRIVE) {
                hound.getNavigation().stop();
                hound.endTrail(true);
                return;
            }
            LivingEntity owner = hound.getOwner();
            if (owner != null && hound.distanceToSqr(owner) > (double) LEAD * LEAD) {
                // der Herr ist zurückgeblieben: warten und nach ihm bellen
                hound.getNavigation().stop();
                hound.getLookControl().setLookAt(owner, 30.0f, 30.0f);
                if (--this.barkIn <= 0) {
                    this.barkIn = 50 + hound.random.nextInt(30);
                    hound.playSound(hound.wolfSounds().ambientSound().value(), 1.2f, hound.getVoicePitch());
                }
                this.recalc = 0;
                return;
            }
            if (--this.recalc <= 0 || hound.getNavigation().isDone()) {
                this.recalc = 40;
                this.stride(level);
            }
            if (--this.sniffIn <= 0) {
                this.sniffIn = 50 + hound.random.nextInt(40);
                level.broadcastEntityEvent(hound, EVENT_SNIFF);
            }
        }

        /** Das nächste Stück der Fährte: geradeaus zum Lager, sonst schräg daneben (35° oder 70°), sonst einfach los. */
        private void stride(ServerLevel level) {
            Bloodhound hound = Bloodhound.this;
            BlockPos camp = hound.trailCamp;
            double dx = camp.getX() + 0.5 - hound.getX();
            double dz = camp.getZ() + 0.5 - hound.getZ();
            double distance = Math.sqrt(dx * dx + dz * dz);
            double step = Math.min(STRIDE, distance);
            double heading = Math.atan2(dz, dx);
            BlockPos fallback = null;
            for (double turn : new double[] {0.0, 35.0, -35.0, 70.0, -70.0}) {
                double a = heading + Math.toRadians(turn);
                int x = Mth.floor(hound.getX() + Math.cos(a) * step);
                int z = Mth.floor(hound.getZ() + Math.sin(a) * step);
                BlockPos target = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
                if (fallback == null) {
                    fallback = target;
                }
                Path path = hound.getNavigation().createPath(target, 1);
                if (path != null && path.canReach()) {
                    hound.getNavigation().moveTo(path, 1.2);
                    return;
                }
            }
            hound.getNavigation().moveTo(fallback.getX() + 0.5, fallback.getY(), fallback.getZ() + 0.5, 1.2);
        }
    }
}
