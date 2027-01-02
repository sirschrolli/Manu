package io.github.sirschrolli.kingdomsatwar.entity.creature.pigeon;

import io.github.sirschrolli.kingdomsatwar.entity.creature.biome.CompanionBird;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Die Brieftaube (3.4.9): rundliche Tauben in drei Färbungen (blaugrau, weiß, rotgehämmert), die in kleinen Trupps auf den Ebenen und
 * Wiesen picken, gurren und mit klatschenden Flügeln auffliegen. Wer sich geduckt nähert, kann ihnen <b>Körner</b> reichen; etwa jede
 * dritte nimmt den Spender als Herrn an (sie trägt dann einen blauen Fußring).
 *
 * <p><b>Die Post:</b> Mit einem Brief (Papier, Buch, beschriebenes Buch, Karte) oder einem Bündel in der Hand rechtsklickt der Herr
 * seine Taube und wählt einen Mitspieler ({@link PigeonPost}). Sie nimmt das Stück ans Bein – den Brief im Messingröhrchen, das Bündel
 * im Lederbeutel –, steigt auf und fliegt davon. Je weiter der Weg, desto länger ist sie unterwegs; beim Empfänger flattert sie heran,
 * gibt ihm die Post und fliegt heim. Ist der Empfänger nicht da, wartet sie (höchstens einen Tag) und bringt die Post dann zurück.
 * Unterwegs ist sie unverwundbar und wird nicht gespeichert – die Reise selbst steht in der Taubenpost der Welt.
 */
public class CarrierPigeon extends CompanionBird {
    /** Drei Färbungen: blaugrau, weiß, braun (rotgehämmert). */
    public static final int VARIANTS = 3;
    /** Was sie am Bein trägt. */
    public static final int CARGO_NONE = 0;
    public static final int CARGO_LETTER = 1;
    public static final int CARGO_PACKAGE = 2;
    /** So lange (Takte) steigt sie beim Abflug auf, bevor sie außer Sicht ist. */
    public static final int DEPART_TICKS = 50;
    /** So lange (Takte) sucht sie im Anflug ihren Empfänger, dann setzt sie sich einfach zu ihm. */
    public static final int ARRIVE_TICKS = 400;

    private static final EntityDataAccessor<Integer> DATA_CARGO = SynchedEntityData.defineId(CarrierPigeon.class, EntityDataSerializers.INT);

    /** Unterwegs: nichts; abfliegen (danach verschwindet sie); anfliegen (zum Empfänger oder heim zu ihrem Herrn). */
    public enum Errand { NONE, DEPART, ARRIVE }

    private Errand errand = Errand.NONE;
    /** Die Nummer ihrer Reise in der Taubenpost (−1: keine). */
    private int flight = -1;
    /** Zu wem sie anfliegt. */
    private @Nullable UUID goal;
    /** Wohin sie abfliegt (waagrecht, Länge 1). */
    private @Nullable Vec3 heading;
    private int errandTicks;

    public CarrierPigeon(EntityType<? extends CarrierPigeon> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createAnimalAttributes()
                .add(Attributes.MAX_HEALTH, 6.0)
                .add(Attributes.MOVEMENT_SPEED, 0.22)
                .add(Attributes.FLYING_SPEED, 0.5)
                .add(Attributes.ATTACK_DAMAGE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    // ------------------------------------------------------------------ Art

    @Override
    protected boolean isTamingFood(ItemStack stack) {
        return stack.is(ItemTags.PARROT_FOOD);
    }

    @Override
    protected int tameChance() {
        return 3;
    }

    /** Tauben sind wenig scheu: erst wer ganz nah herankommt, vor dem flattern sie auf. */
    @Override
    protected double fleeDistance() {
        return 3.0;
    }

    @Override
    public int variants() {
        return VARIANTS;
    }

    @Override
    protected SoundEvent callSound() {
        return ModSounds.PIGEON_COO.get();
    }

    @Override
    protected String speciesKey() {
        return "carrier_pigeon";
    }

    @Override
    protected double wildHealth() {
        return 6.0;
    }

    @Override
    protected double tameHealth() {
        return 10.0;
    }

    @Override
    protected double cruiseSpeed() {
        return 0.5;
    }

    @Override
    protected double soarRadius() {
        return 7.0;
    }

    @Override
    protected double soarHeight() {
        return 8.0;
    }

    @Override
    protected int newAirBudget() {
        return 160 + this.random.nextInt(360);
    }

    /** Tauben sind lieber am Boden und picken. */
    @Override
    protected int newGroundBudget() {
        return 500 + this.random.nextInt(1200);
    }

    @Override
    protected double followDistance() {
        return 4.0;
    }

    @Override
    protected double flightDistance() {
        return 10.0;
    }

    @Override
    protected double landingDistance() {
        return 1.8;
    }

    @Override
    protected double circleRadius() {
        return 2.4;
    }

    /** Auf festem Boden, Dächern, Zäunen und Mauern – nicht im Laub. */
    @Override
    protected boolean isGoodLandingSpot(BlockPos pos, BlockState ground) {
        return ground.isFaceSturdy(this.level(), pos.below(), Direction.UP) || ground.is(BlockTags.FENCES) || ground.is(BlockTags.WALLS);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData groupData) {
        // meist die blaugraue, oft die rotgehämmerte, selten die weiße
        float roll = this.random.nextFloat();
        this.setVariant(roll < 0.6f ? 0 : roll < 0.85f ? 2 : 1);
        this.anchor = this.position();
        return super.finalizeSpawn(level, difficulty, reason, groupData);
    }

    /** Eine Taube kämpft nicht: Mit wem ihr Herr streitet, kümmert sie nicht. */
    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(0, new ErrandGoal());
        this.targetSelector.removeAllGoals(goal -> true);
    }

    @Override
    public boolean wantsToAttack(LivingEntity target, LivingEntity owner) {
        return false;
    }

    /** Getroffen flattert sie auf, auch gezähmt. */
    @Override
    protected boolean shouldFleeUpward() {
        return !this.onErrand();
    }

    // ------------------------------------------------------------------ Zustand

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_CARGO, CARGO_NONE);
    }

    /** Was sie gerade am Bein trägt ({@link #CARGO_NONE}, {@link #CARGO_LETTER}, {@link #CARGO_PACKAGE}). */
    public int cargoKind() {
        return this.entityData.get(DATA_CARGO);
    }

    /** Was sie am Bein trägt (die Taubenpost setzt es; auch für die Vorführung). */
    public void setCargoKind(int kind) {
        this.entityData.set(DATA_CARGO, kind);
    }

    public boolean onErrand() {
        return this.errand != Errand.NONE;
    }

    public Errand errand() {
        return this.errand;
    }

    /** Die Nummer ihrer Reise in der Taubenpost (−1: keine). */
    public int flight() {
        return this.flight;
    }

    /** Zu wem sie gerade anfliegt (oder null). */
    public @Nullable UUID goal() {
        return this.goal;
    }

    /** Abflug: steigt auf und fliegt in Richtung {@code toward} (oder geradeaus) davon; nach {@link #DEPART_TICKS} ist sie fort. */
    void depart(int flight, @Nullable Vec3 toward, int cargo) {
        this.errand = Errand.DEPART;
        this.flight = flight;
        this.goal = null;
        Vec3 flat = toward == null ? Vec3.ZERO : new Vec3(toward.x, 0.0, toward.z);
        this.heading = flat.lengthSqr() < 1.0e-4 ? Vec3.directionFromRotation(0.0f, this.getYRot()) : flat.normalize();
        this.errandTicks = 0;
        this.setCargoKind(cargo);
        this.setOrderedToSit(false);
        this.setInSittingPose(false);
        this.getNavigation().stop();
        this.noPhysics = true;
        if (!this.isFlying()) {
            this.takeOff();
        }
    }

    /** Anflug: flattert zu {@code target} (dem Empfänger oder ihrem Herrn) heran. */
    void approach(int flight, UUID target, int cargo) {
        this.errand = Errand.ARRIVE;
        this.flight = flight;
        this.goal = target;
        this.heading = null;
        this.errandTicks = 0;
        this.setCargoKind(cargo);
        this.noPhysics = true;
        this.setFlying(true);
    }

    /** Wieder daheim: eine gewöhnliche Taube ihres Herrn. */
    void endErrand() {
        this.errand = Errand.NONE;
        this.flight = -1;
        this.goal = null;
        this.heading = null;
        this.errandTicks = 0;
        this.setCargoKind(CARGO_NONE);
        this.noPhysics = false;
    }

    /** Unterwegs wird sie nicht gespeichert: Die Reise steht in der Taubenpost, die Taube selbst ist nur zu sehen. */
    @Override
    public boolean shouldBeSaved() {
        return !this.onErrand() && super.shouldBeSaved();
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return this.onErrand() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || super.isInvulnerableTo(level, source);
    }

    @Override
    public boolean isPushable() {
        return !this.onErrand() && super.isPushable();
    }

    @Override
    public void die(DamageSource source) {
        // nur mit Gewalt (/kill): Die Post fällt herab, die Reise ist zu Ende
        if (this.onErrand() && this.level() instanceof ServerLevel level) {
            PigeonPost.lost(level, this);
        }
        super.die(source);
    }

    // ------------------------------------------------------------------ Rechtsklick

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (this.onErrand()) {
            return InteractionResult.PASS;
        }
        ItemStack stack = player.getItemInHand(hand);
        if (this.isTame() && this.isOwnedBy(player) && !this.isBaby() && PigeonPost.isMail(stack)) {
            if (player instanceof ServerPlayer server && this.level() instanceof ServerLevel level) {
                PigeonPost.offer(level, server, this, hand);
            }
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    // ------------------------------------------------------------------ Auftreten

    /** Auf Gras, Erde, Sand und Stein, wo es hell ist. */
    public static boolean checkPigeonSpawnRules(EntityType<CarrierPigeon> type, LevelAccessor level, EntitySpawnReason reason, BlockPos pos,
            RandomSource random) {
        BlockState below = level.getBlockState(pos.below());
        boolean ground = below.is(BlockTags.ANIMALS_SPAWNABLE_ON) || below.is(BlockTags.SUBSTRATE_OVERWORLD) || below.is(BlockTags.SAND)
                || below.is(BlockTags.BASE_STONE_OVERWORLD);
        return ground && (EntitySpawnReason.ignoresLightRequirements(reason) || level.getRawBrightness(pos, 0) > 8);
    }

    // ------------------------------------------------------------------ Geräusche

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return ModSounds.PIGEON_COO.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 260;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.PIGEON_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.PIGEON_DEATH.get();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
    }

    /** Beim Auffliegen klatschen die Flügel über dem Rücken zusammen. */
    @Override
    protected void onTakeOff() {
        this.playSound(ModSounds.PIGEON_FLAP.get(), 0.8f, 0.95f + this.random.nextFloat() * 0.15f);
    }

    // =====================================================================================
    // Unterwegs
    // =====================================================================================

    /** Wo sie beim Empfänger einschwebt: vor ihm in Brusthöhe, ein wenig zur Seite. */
    static Vec3 perch(Player target) {
        Vec3 look = Vec3.directionFromRotation(0.0f, target.getYRot());
        Vec3 side = new Vec3(-look.z, 0.0, look.x);
        return target.position().add(look.x * 1.1 + side.x * 0.35, target.getBbHeight() * 0.62, look.z * 1.1 + side.z * 0.35);
    }

    /** Unterwegs lenkt sie selbst: nichts sonst darf sie aufhalten. */
    final class ErrandGoal extends Goal {
        ErrandGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return CarrierPigeon.this.onErrand();
        }

        @Override
        public boolean canContinueToUse() {
            return CarrierPigeon.this.onErrand();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            CarrierPigeon pigeon = CarrierPigeon.this;
            if (!(pigeon.level() instanceof ServerLevel level)) {
                return;
            }
            pigeon.errandTicks++;
            if (!pigeon.isFlying()) {
                pigeon.setFlying(true);
            }
            if (pigeon.errand == Errand.DEPART) {
                // erst steil hinauf, dann weit fort
                Vec3 h = pigeon.heading == null ? Vec3.directionFromRotation(0.0f, pigeon.getYRot()) : pigeon.heading;
                double climb = pigeon.errandTicks < 14 ? 1.3 : 0.5;
                pigeon.flyTo(pigeon.getX() + h.x * 6.0, pigeon.getY() + climb * 6.0, pigeon.getZ() + h.z * 6.0, 1.8);
                // fort ist sie nach einer Weile – oder schon kurz bevor sie die Gegend verlässt, in der sich etwas regt (sonst hinge sie
                // dort erstarrt in der Luft)
                Vec3 ahead = pigeon.position().add(pigeon.getDeltaMovement().scale(4.0));
                if (pigeon.errandTicks > DEPART_TICKS || !level.isPositionEntityTicking(BlockPos.containing(ahead))) {
                    pigeon.discard();
                }
                return;
            }
            // Anflug: zum Empfänger (oder heim); ist er fort, kehrt sie in die Taubenpost zurück (die schickt sie später wieder)
            Player target = pigeon.goal == null ? null : level.getPlayerByUUID(pigeon.goal);
            if (target == null || !target.isAlive() || target.isSpectator()) {
                pigeon.discard();
                return;
            }
            Vec3 aim = perch(target);
            pigeon.getLookControl().setLookAt(target, 30.0f, 30.0f);
            double dist = pigeon.position().distanceTo(aim);
            pigeon.flyTo(aim.x, aim.y, aim.z, dist > 6.0 ? 1.7 : 0.9);
            if (dist < 0.9 || pigeon.errandTicks > ARRIVE_TICKS) {
                if (dist >= 0.9) {
                    pigeon.snapTo(aim.x, aim.y, aim.z, pigeon.getYRot(), 0.0f);
                }
                pigeon.setDeltaMovement(Vec3.ZERO);
                PigeonPost.reached(level, pigeon, target);
            }
        }
    }
}
