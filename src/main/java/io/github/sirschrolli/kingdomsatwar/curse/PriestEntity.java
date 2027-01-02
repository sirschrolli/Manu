package io.github.sirschrolli.kingdomsatwar.curse;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownNames;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.EnumSet;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Der Priester (seit 3.6.3): steht in der Kapelle eines Dorfs vor dem Pult und löst Flüche ({@link Curses#visit}) – hält man ihm ein
 * verfluchtes Stück hin oder trägt eine gebundene Rüstung, hebt er die Hände, und der Fluch fährt aus. Er verlässt seinen Platz nicht,
 * lässt sich nicht verletzen und hilft keinem Vampir. Im Stehen hält er die Hände gefaltet.
 *
 * <p>Drei Gesichter: ein alter Priester mit grauem Bart, ein junger und eine Priesterin.
 */
public class PriestEntity extends PathfinderMob implements io.github.sirschrolli.kingdomsatwar.entity.villager.Townsfolk {
    /** Anzahl der Gesichter (das letzte ist eine Frau). */
    public static final int VARIANTS = 3;
    /** So lange hält er die Hände erhoben, wenn er einen Fluch löst (Takte). */
    public static final int BLESS_TICKS = 50;

    private static final EntityDataAccessor<Byte> DATA_VARIANT = SynchedEntityData.defineId(PriestEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> DATA_BLESSING = SynchedEntityData.defineId(PriestEntity.class, EntityDataSerializers.BOOLEAN);

    private String personName = "";
    private @Nullable BlockPos home;
    /** Wohin er schaut, wenn niemand bei ihm ist (zur Tür der Kapelle); NaN: kein Blick vorgegeben. */
    private float homeYaw = Float.NaN;
    private int blessTicks;
    private @Nullable LivingEntity blessed;

    public PriestEntity(EntityType<? extends PriestEntity> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FOLLOW_RANGE, 12.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new ReturnHomeGoal());
        this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8.0f, 0.5f));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_VARIANT, (byte) 0);
        builder.define(DATA_BLESSING, false);
    }

    // =====================================================================================
    // Gesicht, Name, Platz
    // =====================================================================================

    public int getVariant() {
        return Mth.clamp(this.entityData.get(DATA_VARIANT), 0, VARIANTS - 1);
    }

    @Override
    public String trade() {
        return "priest";
    }

    /** Im Stehen faltet er die Hände; löst er einen Fluch, hebt er sie. */
    @Override
    public @Nullable String posture() {
        return this.isBlessing() ? "segnet" : "betet";
    }

    @Override
    public boolean isFeminine() {
        return this.getVariant() == VARIANTS - 1;
    }

    public static Identifier texture(int variant) {
        return KingdomsAtWar.id("textures/entity/priest/priest_" + (Mth.clamp(variant, 0, VARIANTS - 1) + 1) + ".png");
    }

    public Identifier texture() {
        return texture(this.getVariant());
    }

    /** „Priester Anselm“, „Priesterin Hilda“. */
    public MutableComponent title() {
        return Component.translatable(this.isFeminine() ? "entity.kingdomsatwar.priest.titled_female" : "entity.kingdomsatwar.priest.titled",
                this.personName.isEmpty() ? "?" : this.personName);
    }

    /** Stellt ihn auf (Gesicht, Name, Platz) – beim Erzeugen eines Dorfs oder aus dem Spawn-Ei. */
    public void setup(int variant, String name, BlockPos home) {
        this.entityData.set(DATA_VARIANT, (byte) Mth.clamp(variant, 0, VARIANTS - 1));
        this.personName = name;
        this.home = home.immutable();
        this.setCustomName(this.title().withStyle(ChatFormatting.GOLD));
    }

    public @Nullable BlockPos home() {
        return this.home;
    }

    /** Wohin er schaut, wenn niemand bei ihm ist (Grad wie {@link #getYRot()}). */
    public void setHomeYaw(float yaw) {
        this.homeYaw = yaw;
    }

    public float homeYaw() {
        return this.homeYaw;
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData data) {
        if (this.personName.isEmpty()) {
            int variant = this.random.nextInt(VARIANTS);
            this.setup(variant, TownNames.citizen(this.random, variant == VARIANTS - 1), this.blockPosition());
        }
        return super.finalizeSpawn(level, difficulty, reason, data);
    }

    // =====================================================================================
    // Flüche lösen
    // =====================================================================================

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.is(Items.NAME_TAG) || stack.getItem() instanceof SpawnEggItem || !this.isAlive() || hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer server) {
            this.getLookControl().setLookAt(player, 30.0f, 30.0f);
            Curses.visit(server, this);
        }
        return InteractionResult.SUCCESS;
    }

    /** Er hebt die Hände über den, dessen Fluch er löst (meist ein Spieler): der Fluch fährt aus. */
    public void bless(LivingEntity target) {
        this.blessed = target;
        this.blessTicks = BLESS_TICKS;
        this.entityData.set(DATA_BLESSING, true);
        this.getLookControl().setLookAt(target, 30.0f, 30.0f);
    }

    /** Hebt er gerade die Hände? (für das Modell) */
    public boolean isBlessing() {
        return this.entityData.get(DATA_BLESSING);
    }

    /** Ein Kopfschütteln (zu wenig Münzen, kein Fluch, ein Vampir). */
    public void refuse(Player player) {
        this.getLookControl().setLookAt(player, 30.0f, 30.0f);
        this.playSound(ModSounds.humanNo(this.isFeminine()), 0.8f, this.getVoicePitch());
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            // während er einen Fluch löst: kleine Lichtsterne über seinen erhobenen Händen
            if (this.isBlessing() && this.random.nextInt(2) == 0) {
                double yaw = Math.toRadians(this.yBodyRot);
                double hx = this.getX() - Math.sin(yaw) * 0.3;
                double hz = this.getZ() + Math.cos(yaw) * 0.3;
                double side = this.random.nextBoolean() ? 0.38 : -0.38;
                this.level().addParticle(ParticleTypes.WAX_OFF, hx - Math.cos(yaw) * side, this.getY() + 2.05 + this.random.nextDouble() * 0.3,
                        hz - Math.sin(yaw) * side, 0.0, 0.0, 0.0);
            }
            return;
        }
        // wenn niemand in der Nähe ist, schaut er wieder zur Tür
        if (this.blessTicks == 0 && !Float.isNaN(this.homeYaw) && this.tickCount % 10 == 0 && this.level().getNearestPlayer(this, 6.0) == null) {
            double rad = Math.toRadians(this.homeYaw);
            this.getLookControl().setLookAt(this.getX() - Math.sin(rad) * 4.0, this.getEyeY(), this.getZ() + Math.cos(rad) * 4.0, 10.0f, 10.0f);
        }
        if (this.blessTicks > 0) {
            this.blessTicks--;
            if (this.blessed != null && this.blessed.isAlive()) {
                this.getLookControl().setLookAt(this.blessed, 30.0f, 30.0f);
            }
            if (this.blessTicks == 0) {
                this.entityData.set(DATA_BLESSING, false);
                this.blessed = null;
            }
        }
    }

    // =====================================================================================
    // Unverwundbar, bleibt
    // =====================================================================================

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.isCreativePlayer() || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurtServer(level, source, amount);
        }
        if (source.getEntity() instanceof Player player) {
            this.refuse(player);
        }
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceSquared) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.human(this.isFeminine()).hurt().get();
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return ModSounds.human(this.isFeminine()).death().get();
    }

    /** Eine ruhige, tiefe Stimme (seit 4.0.4 eine eigene Männer- oder Frauenstimme, etwas tiefer gestimmt). */
    @Override
    public float getVoicePitch() {
        return (this.isFeminine() ? 0.95f : 0.9f) + this.random.nextFloat() * 0.06f;
    }

    // =====================================================================================
    // Speichern
    // =====================================================================================

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Variant", this.getVariant());
        output.putString("PersonName", this.personName);
        if (this.home != null) {
            output.store("Home", BlockPos.CODEC, this.home);
        }
        if (!Float.isNaN(this.homeYaw)) {
            output.putFloat("HomeYaw", this.homeYaw);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(DATA_VARIANT, (byte) Mth.clamp(input.getIntOr("Variant", 0), 0, VARIANTS - 1));
        this.personName = input.getStringOr("PersonName", "");
        this.home = input.read("Home", BlockPos.CODEC).orElse(null);
        this.homeYaw = input.getFloatOr("HomeYaw", Float.NaN);
    }

    /** Zurück an seinen Platz vor dem Pult, wenn ihn jemand fortgeschoben hat. */
    private final class ReturnHomeGoal extends Goal {
        ReturnHomeGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            BlockPos home = PriestEntity.this.home;
            return home != null && !PriestEntity.this.blockPosition().closerThan(home, 1.2);
        }

        @Override
        public boolean canContinueToUse() {
            return !PriestEntity.this.navigation.isDone();
        }

        @Override
        public void start() {
            BlockPos home = PriestEntity.this.home;
            if (home != null) {
                PriestEntity.this.navigation.moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0.7);
            }
        }
    }
}
