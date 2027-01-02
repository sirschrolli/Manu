package io.github.sirschrolli.kingdomsatwar.entity.creature.biome;

import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * Rabe (2.5.4): Kolkraben und Nebelkrähen in den dunklen Wäldern, Taigas und windigen Höhen – in kleinen Trupps, die über die Wipfel
 * ziehen, auf dem Boden umherhüpfen und picken und krächzen. Scheu: Wer aufrecht näher kommt, vor dem fliegen sie auf.
 *
 * <p><b>Zähmen:</b> Raben lieben Glänzendes – wer sich geduckt nähert, kann einem ein <b>Goldklümpchen</b> reichen; etwa jedes fünfte
 * macht ihn zu seinem Freund. <b>Der Späher:</b> Ein gezähmter Rabe hält Ausschau – kommen Monster auf zwanzig Blöcke an seinen Herrn
 * heran, krächzt er und lässt sie ein paar Sekunden aufleuchten (auch durch Wände), alle {@value #SCOUT_INTERVAL} Takte von Neuem.
 * Mit wem sein Herr kämpft, den hackt er.
 */
public class RavenEntity extends CompanionBird {
    /** Zwei Arten: der Kolkrabe und die Nebelkrähe. */
    public static final int VARIANTS = 2;
    /** So weit um seinen Herrn hält er Ausschau. */
    public static final double SCOUT_RANGE = 20.0;
    /** So oft (Takte) sieht er sich um; so lange leuchten die Monster. */
    public static final int SCOUT_INTERVAL = 100;
    public static final int MARK_TICKS = 120;
    /** Höchstens so viele Monster auf einmal. */
    public static final int MARK_MAX = 6;

    private int scoutTicks;

    public RavenEntity(EntityType<? extends RavenEntity> type, Level level) {
        super(type, level);
        this.scoutTicks = 40 + level.getRandom().nextInt(SCOUT_INTERVAL);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createAnimalAttributes()
                .add(Attributes.MAX_HEALTH, 6.0)
                .add(Attributes.MOVEMENT_SPEED, 0.24)
                .add(Attributes.FLYING_SPEED, 0.45)
                .add(Attributes.ATTACK_DAMAGE, 2.0)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    // ------------------------------------------------------------------ Art

    @Override
    protected boolean isTamingFood(ItemStack stack) {
        return stack.is(Items.GOLD_NUGGET);
    }

    @Override
    public int variants() {
        return VARIANTS;
    }

    @Override
    protected SoundEvent callSound() {
        return ModSounds.RAVEN_CAW.get();
    }

    @Override
    protected String speciesKey() {
        return "raven";
    }

    @Override
    protected double wildHealth() {
        return 6.0;
    }

    @Override
    protected double tameHealth() {
        return 12.0;
    }

    @Override
    protected double cruiseSpeed() {
        return 0.42;
    }

    @Override
    protected double soarRadius() {
        return 9.0;
    }

    @Override
    protected double soarHeight() {
        return 10.0;
    }

    @Override
    protected int newAirBudget() {
        return 200 + this.random.nextInt(500);
    }

    @Override
    protected int newGroundBudget() {
        return 400 + this.random.nextInt(1000);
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
        return 2.2;
    }

    /** Auf festem Boden, Ästen und Zäunen (auch im Laub der Wipfel). */
    @Override
    protected boolean isGoodLandingSpot(BlockPos pos, BlockState ground) {
        return ground.isFaceSturdy(this.level(), pos.below(), Direction.UP) || ground.is(BlockTags.LEAVES) || ground.is(BlockTags.FENCES);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData groupData) {
        // in den kalten Gegenden die Nebelkrähe seltener, sonst fast nur der Kolkrabe
        this.setVariant(this.random.nextFloat() < 0.8f ? 0 : 1);
        this.anchor = this.position();
        return super.finalizeSpawn(level, difficulty, reason, groupData);
    }

    // ------------------------------------------------------------------ Der Späher

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level() instanceof ServerLevel level && this.isTame() && --this.scoutTicks <= 0) {
            this.scoutTicks = SCOUT_INTERVAL;
            this.scout(level);
        }
    }

    /** Hält Ausschau: Monster nahe seinem Herrn leuchten auf; neue kündigt er mit einem Krächzen an. Gibt die Zahl der Markierten zurück. */
    public int scout(ServerLevel level) {
        LivingEntity owner = this.presentOwner();
        if (owner == null || this.isOrderedToSit() || this.distanceTo(owner) > 32.0) {
            return 0;
        }
        List<Mob> foes = level.getEntitiesOfClass(Mob.class, new AABB(owner.blockPosition()).inflate(SCOUT_RANGE),
                m -> m instanceof Enemy && m.isAlive() && !m.isInvisible() && m.distanceToSqr(owner) <= SCOUT_RANGE * SCOUT_RANGE
                        && !(m instanceof net.minecraft.world.entity.OwnableEntity own && own.getOwnerReference() != null));
        foes.sort(Comparator.comparingDouble(m -> m.distanceToSqr(owner)));
        boolean fresh = false;
        int marked = 0;
        for (Mob foe : foes) {
            if (marked >= MARK_MAX) {
                break;
            }
            fresh |= !foe.hasEffect(MobEffects.GLOWING);
            foe.addEffect(new MobEffectInstance(MobEffects.GLOWING, MARK_TICKS, 0, false, false), this);
            marked++;
        }
        if (fresh) {
            this.getLookControl().setLookAt(foes.getFirst());
            this.call();
        }
        return marked;
    }

    // ------------------------------------------------------------------ Auftreten

    /** Auf Erde, Gras, Schnee und Stein, wo es hell ist. */
    public static boolean checkRavenSpawnRules(EntityType<RavenEntity> type, LevelAccessor level, EntitySpawnReason reason, BlockPos pos,
            RandomSource random) {
        BlockState below = level.getBlockState(pos.below());
        boolean ground = below.is(BlockTags.ANIMALS_SPAWNABLE_ON) || below.is(BlockTags.DIRT) || below.is(BlockTags.SNOW)
                || below.is(BlockTags.BASE_STONE_OVERWORLD);
        return ground && (EntitySpawnReason.ignoresLightRequirements(reason) || level.getRawBrightness(pos, 0) > 8);
    }

    // ------------------------------------------------------------------ Geräusche

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return ModSounds.RAVEN_CAW.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 220;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.RAVEN_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.RAVEN_DEATH.get();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
    }

    @Override
    protected void onTakeOff() {
        this.playSound(ModSounds.RAVEN_FLAP.get(), 0.7f, 0.95f + this.random.nextFloat() * 0.2f);
    }
}
