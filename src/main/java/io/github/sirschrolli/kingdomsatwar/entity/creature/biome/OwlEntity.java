package io.github.sirschrolli.kingdomsatwar.entity.creature.biome;

import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

/**
 * Eule (2.5.4): der Uhu in den Wäldern und die Schneeeule in den verschneiten Ebenen. Bei Tag sitzt sie still – am liebsten oben in
 * einem Baum – und döst mit geschlossenen Augen; erst in der Dämmerung erwacht sie, zieht lautlos ihre Kreise und ruft „Uhu“. Wer
 * aufrecht näher kommt, vor dem fliegt sie auf (auch aus dem Schlaf).
 *
 * <p><b>Zähmen:</b> Geduckt herangeschlichen, nimmt sie <b>rohes Kaninchen</b> – etwa jeder fünfte Bissen macht sie zur Gefährtin.
 * <b>Die Nachtwache:</b> Bei Nacht sieht ihr Herr mit ihren Augen – in ihrer Nähe (16 Blöcke) hat er <b>Nachtsicht</b>. Und sie jagt
 * die Phantome, die ihn in der Nacht heimsuchen, und schlägt jeden mit den Fängen, mit dem er kämpft.
 */
public class OwlEntity extends CompanionBird {
    /** Zwei Arten: der Uhu und die Schneeeule. */
    public static final int VARIANTS = 2;
    public static final int SNOWY = 1;
    /** So nah muss ihr Herr bei Nacht sein, damit er mit ihren Augen sieht. */
    public static final double WATCH_RANGE = 16.0;
    /** So lange hält die Nachtsicht (Takte; wird laufend erneuert, darum flackert sie nie). */
    public static final int NIGHT_VISION_TICKS = 420;

    private static final EntityDataAccessor<Boolean> DATA_DOZING = SynchedEntityData.defineId(OwlEntity.class, EntityDataSerializers.BOOLEAN);

    public OwlEntity(EntityType<? extends OwlEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createAnimalAttributes()
                .add(Attributes.MAX_HEALTH, 8.0)
                .add(Attributes.MOVEMENT_SPEED, 0.2)
                .add(Attributes.FLYING_SPEED, 0.45)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_DOZING, false);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        // gezähmt jagt sie bei Nacht die Phantome (auf die ihr Herr meist keinen Pfeil mehr übrig hat)
        this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Phantom.class, 10, false, false,
                (target, level) -> OwlEntity.this.watching()));
    }

    // ------------------------------------------------------------------ Art

    @Override
    protected boolean isTamingFood(ItemStack stack) {
        return stack.is(Items.RABBIT);
    }

    @Override
    public int variants() {
        return VARIANTS;
    }

    @Override
    protected SoundEvent callSound() {
        return ModSounds.OWL_HOOT.get();
    }

    @Override
    protected String speciesKey() {
        return "owl";
    }

    @Override
    protected double wildHealth() {
        return 8.0;
    }

    @Override
    protected double tameHealth() {
        return 16.0;
    }

    @Override
    protected double fleeDistance() {
        return 4.0;
    }

    @Override
    protected double cruiseSpeed() {
        return 0.38;
    }

    @Override
    protected double soarRadius() {
        return 12.0;
    }

    @Override
    protected double soarHeight() {
        return 8.0;
    }

    @Override
    protected int newAirBudget() {
        return 400 + this.random.nextInt(600);
    }

    @Override
    protected int newGroundBudget() {
        return 300 + this.random.nextInt(600);
    }

    @Override
    protected double followDistance() {
        return 5.0;
    }

    @Override
    protected double flightDistance() {
        return 10.0;
    }

    @Override
    protected double landingDistance() {
        return 1.6;
    }

    @Override
    protected double circleRadius() {
        return 2.4;
    }

    /** Am liebsten oben in den Bäumen. */
    @Override
    protected Heightmap.Types landingHeightmap() {
        return Heightmap.Types.MOTION_BLOCKING;
    }

    @Override
    protected boolean isGoodLandingSpot(BlockPos pos, BlockState ground) {
        return ground.is(BlockTags.LEAVES) || ground.is(BlockTags.LOGS) || ground.is(BlockTags.FENCES)
                || ground.isFaceSturdy(this.level(), pos.below(), Direction.UP);
    }

    @Override
    protected double landingScore(BlockPos pos, BlockState ground) {
        // in den Wipfeln lieber als auf dem Boden
        return super.landingScore(pos, ground) + (ground.is(BlockTags.LEAVES) || ground.is(BlockTags.LOGS) ? 4.0 : 0.0);
    }

    /** Den Kopf dreht sie weit herum, ehe sie sich ganz umwendet. */
    @Override
    public int getMaxHeadYRot() {
        return 135;
    }

    // ------------------------------------------------------------------ Tag und Nacht

    /** Döst (bei Tag auf ihrem Sitz; die Augen geschlossen). */
    public boolean isDozing() {
        return this.entityData.get(DATA_DOZING);
    }

    public void setDozing(boolean dozing) {
        this.entityData.set(DATA_DOZING, dozing);
    }

    /** Ist es draußen hell (bei Tag)? */
    private boolean daytime() {
        return this.level().isBrightOutside();
    }

    /** Gezähmt, bei Nacht, mit ihrem Herrn in der Nähe: die Nachtwache. */
    public boolean watching() {
        return this.watching(!this.daytime());
    }

    private boolean watching(boolean night) {
        LivingEntity owner = this.presentOwner();
        return night && this.isTame() && owner != null && this.distanceTo(owner) <= WATCH_RANGE;
    }

    /**
     * Die Nachtwache: Bei Nacht sieht ihr Herr mit ihren Augen (Nachtsicht, laufend erneuert, darum flackert sie nie). Gibt zurück,
     * ob sie gewacht hat; {@code night} gibt die Tageszeit vor (so prüfen es die Tests, ohne an der Uhr der Welt zu drehen).
     */
    public boolean keepWatch(boolean night) {
        if (!this.watching(night) || !(this.getOwner() instanceof Player owner)) {
            return false;
        }
        owner.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, NIGHT_VISION_TICKS, 0, true, false, true), this);
        return true;
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData groupData) {
        boolean snow = level.getBiome(this.blockPosition()).value().coldEnoughToSnow(this.blockPosition(), level.getSeaLevel());
        this.setVariant(snow ? SNOWY : 0);
        this.anchor = this.position();
        return super.finalizeSpawn(level, difficulty, reason, groupData);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        boolean day = this.daytime();
        if (!this.isTame() && day) {
            // bei Tag: landen und sitzen bleiben (es sei denn, jemand scheucht sie auf)
            if (this.isFlying() && !this.busy) {
                this.airBudget = Math.min(this.airBudget, this.airTicks + 40);
            } else if (!this.isFlying()) {
                this.groundBudget = Math.max(this.groundBudget, this.groundTicks + 200);
            }
        }
        boolean dozing = day && !this.isFlying() && this.getTarget() == null && (!this.isTame() || this.isInSittingPose());
        if (dozing != this.isDozing()) {
            this.setDozing(dozing);
        }
        if (this.tickCount % 40 == 0) {
            this.keepWatch(!day);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt) {
            this.setDozing(false);
        }
        return hurt;
    }

    /** Bei Tag ruft sie nicht (sie döst). */
    @Override
    public void playAmbientSound() {
        if (!this.isDozing()) {
            super.playAmbientSound();
        }
    }

    // ------------------------------------------------------------------ Auftreten

    /** Im Wald (auf Gras, Erde, Laub) und in den verschneiten Ebenen. */
    public static boolean checkOwlSpawnRules(EntityType<OwlEntity> type, LevelAccessor level, EntitySpawnReason reason, BlockPos pos,
            RandomSource random) {
        BlockState below = level.getBlockState(pos.below());
        return below.is(BlockTags.ANIMALS_SPAWNABLE_ON) || below.is(BlockTags.DIRT) || below.is(BlockTags.SNOW) || below.is(BlockTags.LEAVES);
    }

    // ------------------------------------------------------------------ Geräusche

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return ModSounds.OWL_HOOT.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 300;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.OWL_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.OWL_DEATH.get();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
    }

    @Override
    protected void onTakeOff() {
        // fast lautlos
        this.playSound(ModSounds.OWL_FLAP.get(), 0.25f, 0.9f + this.random.nextFloat() * 0.2f);
    }
}
