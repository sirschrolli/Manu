package io.github.sirschrolli.kingdomsatwar.entity.dragon;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonBreed;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonCharacter;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import io.github.sirschrolli.kingdomsatwar.entity.boss.BossAnims;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.wild.WildDragon;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.wild.WildLifeGoal;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ein Drache. Wächst in fünf Stufen ({@link DragonStage}), kann ab Stufe 3 fliegen und Odem speien
 * und ab Stufe 4 geritten werden. Gezähmte Drachen folgen ihrem Besitzer und verteidigen ihn.
 *
 * <p>Steuerung für Besitzer: Rechtsklick = aufsitzen (ab Stufe 4), Schleichen + Rechtsklick = Befehl
 * wechseln (Folgen → Sitzen → Umherstreifen). Füttern mit Drachenfutter heilt und lässt schneller wachsen. Mit dem
 * Drachenhorn schickt der Herr seine Drachen in den Krieg (siehe {@link DragonWar}): Sie fliegen dann Sturzangriffe
 * mit ihrem Odem.
 */
public class DragonEntity extends TamableAnimal implements net.minecraft.world.entity.HasCustomInventoryScreen {
    private static final Identifier STAGE_MODIFIER = KingdomsAtWar.id("dragon_stage");
    private static final Identifier CHARACTER_MODIFIER = KingdomsAtWar.id("dragon_character");
    private static final EntityDataAccessor<Integer> DATA_STAGE = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_FLYING = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_BREATH = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> DATA_MODE = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.BYTE);

    public static final int MODE_FOLLOW = 0;
    public static final int MODE_SIT = 1;
    public static final int MODE_WANDER = 2;
    private static final int BREATH_DURATION = 44;
    /** So lange holt er Luft, bevor der Odem kommt (im Flug nur kurz). */
    private static final int BREATH_LEAD = 8;
    private static final int BREATH_LEAD_AIR = 3;
    /** Seine Launen ({@code BossAnims.MOOD_*}) als Bewegungen und wie lange jede dauert (tools/wesen/drache_clips.py). */
    private static final String[] MOODS = {"ruhe", "schnauben", "schuetteln", "schwanzzucken", "strecken", "umsehen", "gaehnen"};
    private static final int[] MOOD_LASTS = {0, 34, 40, 30, 70, 80, 56};
    private static final int ROAR_LASTS = 50;
    private static final int LIFT_LASTS = 18;
    private static final int LAND_LASTS = 16;
    /** Eigene Entity-Ereignisse (weit oberhalb der von Minecraft benutzten Nummern). */
    private static final byte EVENT_ROAR = 110;
    private static final EntityDataAccessor<Boolean> DATA_BAGS = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.BOOLEAN);
    /** Wohin der Odem gerade geht (Richtung), damit Kopf und Strahl auf dem Bildschirm dorthin zeigen. */
    private static final EntityDataAccessor<org.joml.Vector3fc> DATA_AIM = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.VECTOR3);
    /** Auf wessen Schulter der Zwergdrache sitzt: Nummer des Spielers + 1, positiv rechts, negativ links (0: auf keiner). */
    private static final EntityDataAccessor<Integer> DATA_PERCH = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.INT);
    /** Das Banner am Mast hinter dem Sattel (leer: keins). */
    private static final EntityDataAccessor<ItemStack> DATA_BANNER = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.ITEM_STACK);
    /** Seine Farbe: Nummer des Farbstoffs + 1 (0: so, wie er geschlüpft ist). */
    private static final EntityDataAccessor<Byte> DATA_DYE = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.BYTE);
    /** Narben und Ringe (siehe {@link DragonMarks}). */
    private static final EntityDataAccessor<Integer> DATA_MARKS = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.INT);
    /** Gehört er keinem Spieler: wild, Reittier eines Reichs, im Schlaf, etwas in den Klauen (Schalter, siehe {@link WildDragon}). */
    private static final EntityDataAccessor<Byte> DATA_FERAL = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.BYTE);
    /** Mit wem er in der Luft verkrallt ist: Nummer des anderen + 1 (0: mit keinem; siehe {@link DragonGrapple}). */
    private static final EntityDataAccessor<Integer> DATA_LOCK = SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.INT);
    /** So viele Stapel passen in die Satteltaschen. */
    public static final int BAG_SLOTS = 27;

    private static final byte EVENT_BITE = 111;
    /** Biss mit Richtung: 112 tief hinab … 114 geradeaus … 116 hoch hinauf. */
    private static final byte EVENT_BITE_AIMED = 114;
    /** Womit ein Kunststück beginnt: 121 bis 124 (siehe {@link DragonStunt}). */
    static final byte EVENT_STUNT = 121;
    /** Prankenhieb und Schwanzhieb, je links und rechts: 117 bis 120. */
    private static final byte EVENT_BLOW = 117;
    private static final String[] BLOWS = {"pranke_l", "pranke_r", "schwanz_l", "schwanz_r"};
    /** Wie lange ein Hieb dauert und nach wie vielen Ticks er trifft (Biss, Pranke, Schwanz) – wie in tools/wesen/drache_clips.py. */
    private static final int[] BLOW_LASTS = {14, 20, 28};
    private static final int[] BLOW_LANDS = {5, 9, 13};

    // Animationen (Client)
    public final AnimationState roarAnimation = new AnimationState();
    public final AnimationState biteAnimation = new AnimationState();
    /** Wohin der letzte Biss ging: -1 hinab, 0 geradeaus, 1 hinauf (Client). */
    public float biteDip;
    /** Welcher Hieb gerade läuft (Name seiner Bewegung; {@code null}: ein Biss) und wie lange er dauert (Client). */
    private @Nullable String blow;
    private int blowLasts = BLOW_LASTS[0];
    /** Holt er zum Hieb aus: womit (0 Biss, 1 Pranke, 2 Schwanz), wen er meint und in wie vielen Ticks es trifft (Server). */
    private int blowKind;
    private int blowIn;
    private @Nullable LivingEntity blowTarget;
    /** Sitzt jemand auf ihm, legen sich die Stacheln zwischen den Schultern an (0 bis 1, weich; Client). */
    public float mountBlend;
    public float mountBlendO;
    public float flapPhase;
    public float flapPhaseO;
    /** 0 = am Boden (Flügel angelegt), 1 = in der Luft – weich, damit Abheben und Landen fließen. */
    public float airBlend;
    public float airBlendO;
    /** 0 = stehend, 1 = sitzend (weich). */
    public float sitBlend;
    public float sitBlendO;
    /** 0 = wach, 1 = eingerollt schlafend (weich); {@code calm}: so viele Ticks war nichts mehr los. */
    public float sleepBlend;
    public float sleepBlendO;
    /** Wie benommen er am Boden liegt. */
    public float dazeBlend;
    public float dazeBlendO;
    private int calm;
    /** Schräglage im Kurvenflug (Grad, geglättet). */
    public float bank;
    public float bankO;
    /** Steigen (positiv) oder Sinken im Flug (Grad, geglättet). */
    public float flightPitch;
    public float flightPitchO;
    /** Zurückgelegter Weg in Schrittfolgen ({@link DragonGait}): der Gang passt immer zur Geschwindigkeit. */
    public float stride;
    public float strideO;
    /** Wie kräftig der Drache gerade schreitet (0 = steht, 1 = Galopp; geglättet). */
    public float strideSpeed;
    public float strideSpeedO;
    /** Wann er zuletzt abhob oder aufsetzte (nur Client). */
    private int liftedAt = -1000;
    private int landedAt = -1000;
    private boolean wasFlying;
    /** Beginn des laufenden Odems (Spieltick des Wesens). */
    public int breathStart;
    private boolean wasBreathing;
    /** Laune in ruhigen Momenten ({@code BossAnims.MOOD_*}), ihr Beginn und ihre Richtung (±1). */
    public int idleEvent;
    public int idleEventStart;
    public float idleSide = 1.0f;
    private int nextIdleEvent = 80;

    private final DragonBreed breed;
    private final DragonType dragonType;
    /** Was in den Satteltaschen steckt (nur auf dem Server; gezeigt wird es im Drachenfenster). */
    private final net.minecraft.world.SimpleContainer bags = new net.minecraft.world.SimpleContainer(BAG_SLOTS);
    private int growth;
    /** Befehl, der gilt, sobald niemand mehr auf ihm sitzt (−1: keiner). */
    private int wish = -1;
    private int breathCooldown;
    private int flightTicks;
    private int groundTicks;
    private int roarCooldown = 200;
    private @Nullable Vec3 breathDirection;
    private @Nullable MoveControl groundMoveControl;
    private @Nullable DragonFlyControl flyingMoveControl;
    private @Nullable PathNavigation groundNavigation;
    private @Nullable PathNavigation flyingNavigation;
    /** Kriegsbefehl (Drachenhorn): das Ziel des Angriffs bzw. der Ort des Luftangriffs, sein Umkreis und bis wann er gilt. */
    private java.util.@Nullable UUID warTarget;
    private @Nullable BlockPos strikeAt;
    /** Beim Luftangriff schon angegriffene Gegner (Kennungen): erst kommen die anderen dran. */
    private final java.util.Set<Integer> struck = new java.util.HashSet<>();
    private double strikeRadius = DragonWar.STRIKE_RADIUS;
    private long orderUntil;
    /** Seit wann bei einem Luftangriff kein Gegner mehr zu sehen war. */
    private int strikeIdle;
    /** Unter diesem Anteil am Leben scheut ein Schlüpfling bzw. ein Jungdrache den Kampf, und erst ab {@code SHY_UNTIL} stellt er sich wieder. */
    private static final float SHY_HATCHLING = 0.75f;
    private static final float SHY_JUVENILE = 0.6f;
    private static final float SHY_UNTIL = 0.85f;
    private boolean shy;
    /** Was er seinem Wesen nach von selbst tut. */
    private final DragonTraits traits = new DragonTraits(this);
    /** Was man ihm ansieht: Narben und Ringe. */
    private final DragonMarks marks = new DragonMarks(this);
    /** Kunststücke, Eilflug und Puste. */
    private final DragonFlight flight = new DragonFlight(this);
    /** Sein Leben ohne Herrn: der Schlaf auf dem Gold, die Raubzüge (nur bei wilden). */
    private final WildDragon wild = new WildDragon(this);
    /** Das Knäuel in der Luft, in dem er gerade steckt, und wie lange er danach keins mehr beginnt (nur auf dem Server). */
    @Nullable DragonGrapple grapple;
    int grappleRest;
    /** So lange (Ticks) liegt er noch benommen am Boden. */
    private int stunned;
    /** 0 = fliegt gerade, 1 = steil aufgerichtet, in einen anderen verkrallt (weich; Client). */
    public float lockBlend;
    public float lockBlendO;
    /** Möchte der Zwergdrache (wieder) auf die Schulter? */
    private boolean wantsPerch;
    /** Wen er von dort oben anstarrt, und ab wann er wieder faucht. */
    private @Nullable LivingEntity stare;
    int warnAgain;

    public DragonEntity(EntityType<? extends DragonEntity> type, Level level, DragonBreed breed) {
        super(type, level);
        this.breed = breed;
        this.dragonType = breed.element();
        this.moveControl = new DragonWalkControl(this);
        this.groundMoveControl = this.moveControl;
        this.flyingMoveControl = new DragonFlyControl(this);
        this.groundNavigation = this.navigation;
        FlyingPathNavigation flying = new FlyingPathNavigation(this, level);
        flying.setCanFloat(true);
        flying.setCanOpenDoors(false);
        this.flyingNavigation = flying;
        this.applyStage(DragonStage.HATCHLING, false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return net.minecraft.world.entity.animal.Animal.createAnimalAttributes()
                .add(Attributes.MAX_HEALTH, 16.0)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.FLYING_SPEED, 0.32)
                .add(Attributes.ATTACK_DAMAGE, 2.0)
                .add(Attributes.ARMOR, 0.0)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.STEP_HEIGHT, 1.1)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.4)
                .add(Attributes.CAMERA_DISTANCE, 4.0);
    }

    // =====================================================================================
    // Daten
    // =====================================================================================

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_STAGE, DragonStage.HATCHLING.number());
        builder.define(DATA_FLYING, false);
        builder.define(DATA_BREATH, 0);
        builder.define(DATA_MODE, (byte) MODE_FOLLOW);
        builder.define(DATA_BAGS, false);
        builder.define(DATA_AIM, new org.joml.Vector3f(0.0f, 0.0f, 1.0f));
        builder.define(DATA_PERCH, 0);
        builder.define(DATA_MARKS, 0);
        builder.define(DATA_BANNER, ItemStack.EMPTY);
        builder.define(DATA_DYE, (byte) 0);
        builder.define(DATA_FERAL, (byte) 0);
        builder.define(DATA_LOCK, 0);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("DragonStage", this.getStage().number());
        output.putInt("DragonGrowth", this.growth);
        this.marks.save(output);
        if (!this.banner().isEmpty()) {
            output.store("DragonBanner", ItemStack.CODEC, this.banner());
        }
        if (this.dye() != null) {
            output.store("DragonDye", DyeColor.CODEC, this.dye());
        }
        if (this.isMount()) {
            output.putBoolean("DragonMount", true);
        }
        output.putInt("DragonMode", this.getMode());
        output.putBoolean("DragonFlying", this.isFlying());
        if (this.wantsPerch) {
            output.putBoolean("DragonPerch", true);
        }
        if (this.hasBags()) {
            output.putBoolean("DragonBags", true);
            net.minecraft.world.ContainerHelper.saveAllItems(output.child("DragonLuggage"), this.bags.getItems());
        }
        if (this.warTarget != null) {
            output.store("WarTarget", net.minecraft.core.UUIDUtil.CODEC, this.warTarget);
        }
        if (this.strikeAt != null) {
            output.store("StrikeAt", BlockPos.CODEC, this.strikeAt);
            output.putDouble("StrikeRadius", this.strikeRadius);
        }
        if (this.warTarget != null || this.strikeAt != null) {
            output.putLong("OrderUntil", this.orderUntil);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.applyStage(DragonStage.byNumber(input.getIntOr("DragonStage", 1)), false);
        this.growth = input.getIntOr("DragonGrowth", 0);
        if (input.getBooleanOr("DragonMount", false)) {
            float health = this.getHealth();
            this.wild.become(WildDragon.MOUNT);
            this.setHealth(health);
        }
        this.marks.load(input);
        this.showMarks();
        this.entityData.set(DATA_BANNER, input.read("DragonBanner", ItemStack.CODEC).orElse(ItemStack.EMPTY));
        this.dye(input.read("DragonDye", DyeColor.CODEC).orElse(null));
        this.setMode(input.getIntOr("DragonMode", MODE_FOLLOW));
        this.setFlying(input.getBooleanOr("DragonFlying", false) && this.canFly());
        this.wantsPerch = input.getBooleanOr("DragonPerch", false);
        this.entityData.set(DATA_BAGS, input.getBooleanOr("DragonBags", false));
        this.bags.clearContent();
        if (this.hasBags()) {
            net.minecraft.world.ContainerHelper.loadAllItems(input.childOrEmpty("DragonLuggage"), this.bags.getItems());
        }
        this.warTarget = input.read("WarTarget", net.minecraft.core.UUIDUtil.CODEC).orElse(null);
        this.strikeAt = input.read("StrikeAt", BlockPos.CODEC).orElse(null);
        this.strikeRadius = input.getDoubleOr("StrikeRadius", DragonWar.STRIKE_RADIUS);
        this.orderUntil = input.getLongOr("OrderUntil", 0L);
    }

    /** Sein Element: Stimme, Schuppen und (bei den sechs der Geschichte) der Odem. */
    public DragonType getDragonType() {
        return dragonType;
    }

    /** Seine Art: Aussehen, Größe, Kraft. */
    public DragonBreed getBreed() {
        return this.breed;
    }

    // (das Spiel fragt manches schon, bevor die Art feststeht)

    /** Was er ist, wenn er keinem Spieler gehört (Schalter aus {@link WildDragon}; 0: ein gewöhnlicher Drache). */
    public int feral() {
        return this.entityData.get(DATA_FERAL);
    }

    public void feral(int flags) {
        this.entityData.set(DATA_FERAL, (byte) flags);
    }

    /** Wild oder im Dienst eines Reichs: Niemand kann ihn zähmen (wilde werden auch nie gespeichert: Ihr Hort ruft sie). */
    public boolean isFeral() {
        return (this.feral() & (WildDragon.WILD | WildDragon.MOUNT)) != 0;
    }

    public boolean isWild() {
        return (this.feral() & WildDragon.WILD) != 0;
    }

    /** Trägt er einen Drachenreiter der Reiche? */
    public boolean isMount() {
        return (this.feral() & WildDragon.MOUNT) != 0;
    }

    /** Schläft er wirklich (nicht nur zum Schein, wie ein zahmer, der bleiben soll)? */
    public boolean isAsleep() {
        return (this.feral() & WildDragon.ASLEEP) != 0;
    }

    /** Hält er jemanden in den Klauen? */
    public boolean grips() {
        return (this.feral() & WildDragon.GRIPS) != 0;
    }

    public WildDragon wild() {
        return this.wild;
    }

    /** Ist er in der Luft mit einem anderen verkrallt? */
    public boolean isLocked() {
        return this.entityData.get(DATA_LOCK) > 0;
    }

    void lock(@Nullable DragonGrapple with, @Nullable DragonEntity other) {
        this.grapple = with;
        this.entityData.set(DATA_LOCK, other == null ? 0 : other.getId() + 1);
        this.getNavigation().stop();
    }

    /** Ein Biss aus der Nähe (der Kopf schnellt vor; den Schaden rechnet, wer ihn ruft). */
    void snap(ServerLevel level, DragonEntity other) {
        this.showBite(level, other);
    }

    /** Er stürzt ab und liegt eine Weile benommen da. */
    public void stun(int ticks) {
        this.stunned = ticks;
        this.entityData.set(DATA_LOCK, -1);
        this.setFlying(false);
    }

    public boolean isStunned() {
        return this.entityData.get(DATA_LOCK) < 0;
    }

    /** Verkrallt oder benommen: Er tut gerade nichts von selbst (und hört auch nicht auf seinen Reiter). */
    boolean helpless() {
        return this.entityData.get(DATA_LOCK) != 0;
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || this.helpless();
    }

    /** Trägt er jemanden, der ihn lenkt? (Wer in den Klauen hängt oder für ein Reich auf ihm reitet, zählt nicht.) */
    public boolean ridden() {
        return this.isVehicle() && !this.isFeral();
    }

    @Override
    public boolean shouldBeSaved() {
        return !this.isWild() && super.shouldBeSaved();
    }

    @Override
    protected int getBaseExperienceReward(ServerLevel level) {
        return this.isWild() ? this.wild.experience() : super.getBaseExperienceReward(level);
    }

    @Override
    public void die(DamageSource source) {
        if (this.isFeral() && !this.isRemoved() && !this.dead && this.level() instanceof ServerLevel level) {
            this.wild.fallen(level);
        }
        super.die(source);
    }

    /** Größe in diesem Alter (1: ein ausgewachsener Elementdrache). */
    public float size() {
        return this.breed == null ? this.getStage().scale() : this.breed.size(this.getStage());
    }

    public boolean canFly() {
        return this.breed == null ? this.getStage().canFly() : this.breed.canFly(this.getStage());
    }

    public boolean rideable() {
        return this.breed == null ? this.getStage().rideable() : this.breed.rideable(this.getStage());
    }

    public boolean canBreathe() {
        return this.breed == null ? this.getStage().canBreathe() : this.breed.canBreathe(this.getStage());
    }

    public DragonStage getStage() {
        return DragonStage.byNumber(this.entityData.get(DATA_STAGE));
    }

    public boolean isFlying() {
        return this.entityData.get(DATA_FLYING);
    }

    public boolean isBreathing() {
        return this.entityData.get(DATA_BREATH) > 0;
    }

    /** Kommt der Odem gerade aus dem Maul (er holt nicht mehr nur Luft)? */
    public boolean breathes() {
        int left = this.entityData.get(DATA_BREATH);
        return left > 0 && BREATH_DURATION - left >= (this.isFlying() ? BREATH_LEAD_AIR : BREATH_LEAD);
    }

    public org.joml.Vector3fc breathAim() {
        return this.entityData.get(DATA_AIM);
    }

    public int getMode() {
        return this.entityData.get(DATA_MODE);
    }

    public void setMode(int mode) {
        this.entityData.set(DATA_MODE, (byte) Mth.clamp(mode, 0, 2));
        this.setOrderedToSit(mode == MODE_SIT);
    }

    /** Ein Befehl aus dem Drachenfenster: Trägt er gerade jemanden, gilt er, sobald der abgestiegen ist. */
    public void command(int mode) {
        if (this.isVehicle()) {
            this.wish = Mth.clamp(mode, 0, 2);
            return;
        }
        this.setMode(mode);
        this.navigation.stop();
        this.setTarget(null);
    }

    /** Welcher Befehl gilt oder gleich gelten wird. */
    public int wishedMode() {
        return this.wish >= 0 ? this.wish : this.getMode();
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (passenger instanceof net.minecraft.server.level.ServerPlayer player) {
            if (this.isFeral()) {
                DragonLeap.dropped(player, this);
            } else {
                DragonLeap.begin(player, this);
            }
        }
        if (this.wish >= 0 && !this.isVehicle() && !this.level().isClientSide()) {
            int mode = this.wish;
            this.wish = -1;
            this.setMode(mode);
        }
    }

    // =====================================================================================
    // Der Zwergdrache auf der Schulter (siehe Perch)
    // =====================================================================================

    public boolean isPerched() {
        return this.entityData.get(DATA_PERCH) != 0;
    }

    /** Auf wessen Schulter er sitzt. */
    public @Nullable LivingEntity perchedOn() {
        int id = this.entityData.get(DATA_PERCH);
        return id != 0 && this.level().getEntity(Math.abs(id) - 1) instanceof net.minecraft.world.entity.Avatar owner ? owner : null;
    }

    public boolean perchRight() {
        return this.entityData.get(DATA_PERCH) > 0;
    }

    void setPerch(@Nullable LivingEntity owner, boolean right) {
        this.entityData.set(DATA_PERCH, owner == null ? 0 : (owner.getId() + 1) * (right ? 1 : -1));
        this.stare = null;
        if (owner != null) {
            this.wantsPerch = true;
            this.setFlying(false);
            this.setMode(MODE_FOLLOW);
            this.navigation.stop();
            this.clearFire();
        }
    }

    boolean wantsPerch() {
        return this.wantsPerch;
    }

    void wantsPerch(boolean wish) {
        this.wantsPerch = wish;
    }

    void stareAt(@Nullable LivingEntity target) {
        this.stare = target;
    }

    @Override
    public boolean isPushable() {
        return !this.isPerched() && !this.isFeral() && super.isPushable();
    }

    @Override
    protected void pushEntities() {
        if (!this.isPerched()) {
            super.pushEntities();
        }
    }

    /** Oben auf der Schulter ist er niemandem im Weg: nicht seinem Herrn beim Zielen, nicht Pfeilen. */
    @Override
    public boolean isPickable() {
        return !this.isPerched() && super.isPickable();
    }

    @Override
    public boolean canBeSeenAsEnemy() {
        return !this.isPerched() && super.canBeSeenAsEnemy();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return !(this.isPerched() && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY))
                && super.hurtServer(level, source, this.wild.hurt(level, source, damage));
    }

    /** Die Inventartaste öffnet auf seinem Rücken das Drachenfenster. */
    @Override
    public void openCustomInventoryScreen(Player player) {
        if (player instanceof net.minecraft.server.level.ServerPlayer server && !this.isFeral()) {
            DragonMenu.open(server, this);
        }
    }

    /** Wachstum bis zur nächsten Stufe (0..1). */
    public float getGrowthProgress() {
        DragonStage stage = this.getStage();
        return stage.isLast() ? 1.0f : Mth.clamp((float) this.growth / stage.growthTicks(), 0.0f, 1.0f);
    }

    // =====================================================================================
    // Wachstum
    // =====================================================================================

    /** Setzt die Wachstumsstufe und passt Größe, Leben, Schaden und Rüstung an. */
    public void applyStage(DragonStage stage, boolean effects) {
        this.entityData.set(DATA_STAGE, stage.number());
        setStageModifier(Attributes.SCALE, this.breed.size(stage) - 1.0);
        setStageModifier(Attributes.MAX_HEALTH, this.breed.health(stage) - 16.0);
        setStageModifier(Attributes.ATTACK_DAMAGE, this.breed.attack(stage) - 2.0);
        setStageModifier(Attributes.ARMOR, this.breed.armor(stage));
        setStageModifier(Attributes.CAMERA_DISTANCE, stage.cameraDistance() - 4.0);
        setStageModifier(Attributes.FLYING_SPEED, stage.number() >= 4 ? 0.12 : 0.0);
        DragonCharacter character = this.character();
        this.setModifier(Attributes.MAX_HEALTH, CHARACTER_MODIFIER, character.health() - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        this.setModifier(Attributes.ATTACK_DAMAGE, CHARACTER_MODIFIER, character.attack() - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        this.setModifier(Attributes.FLYING_SPEED, CHARACTER_MODIFIER, character.flight() - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        this.setModifier(Attributes.ARMOR, CHARACTER_MODIFIER, character.armor(), AttributeModifier.Operation.ADD_VALUE);
        this.refreshDimensions();
        if (effects) {
            this.setHealth(this.getMaxHealth());
        } else if (this.getHealth() > this.getMaxHealth()) {
            this.setHealth(this.getMaxHealth());
        }
        if (!this.breed.canFly(stage) && this.isFlying()) {
            this.setFlying(false);
        }
    }

    private void setStageModifier(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, double amount) {
        this.setModifier(attribute, STAGE_MODIFIER, amount, AttributeModifier.Operation.ADD_VALUE);
    }

    private void setModifier(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, Identifier id, double amount,
            AttributeModifier.Operation operation) {
        AttributeInstance instance = this.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        instance.removeModifier(id);
        if (Math.abs(amount) > 1.0e-6) {
            instance.addPermanentModifier(new AttributeModifier(id, amount, operation));
        }
    }

    /** Sein Wesen (mutig, sanft, verspielt …): steht mit seiner Kennung fest. */
    public DragonCharacter character() {
        return DragonCharacter.of(this.getUUID());
    }

    public DragonMarks marks() {
        return this.marks;
    }

    public DragonFlight flight() {
        return this.flight;
    }

    /** Er schaut sofort dorthin (nach einer Kehre), ohne sich erst noch hinzudrehen. */
    void face(float yaw) {
        this.setYRot(yaw);
        this.yRotO = yaw;
        this.yBodyRot = yaw;
        this.yBodyRotO = yaw;
        this.yHeadRot = yaw;
        this.yHeadRotO = yaw;
    }

    void showMarks() {
        this.entityData.set(DATA_MARKS, this.marks.packed());
    }

    /** Wie viele Narben er trägt (0–3). */
    public int scars() {
        return DragonMarks.scars(this.entityData.get(DATA_MARKS));
    }

    /** Wie viele Ringe er am Schwanz trägt (0–5), für jeden Boss, bei dessen Fall er dabei war, einen. */
    public int rings() {
        return DragonMarks.rings(this.entityData.get(DATA_MARKS));
    }

    /** (für Tests) Er tut gleich wieder, was seinem Wesen entspricht, statt zu warten. */
    public void wakeTraits() {
        this.traits.ready();
    }

    /** Lässt den Drachen wachsen (z. B. durch Füttern). */
    public void addGrowth(int ticks) {
        DragonStage stage = this.getStage();
        if (stage.isLast()) {
            return;
        }
        this.growth += ticks;
        if (this.growth >= stage.growthTicks()) {
            this.growth = 0;
            this.growUp(stage.next());
        }
    }

    private void growUp(DragonStage next) {
        this.applyStage(next, true);
        if (this.level() instanceof ServerLevel level) {
            this.playSound(ModSounds.DRAGON_GROW.get(), 1.5f, this.getVoicePitch());
            level.sendParticles(this.dragonType.particle(), this.getX(), this.getY() + this.getBbHeight() * 0.6, this.getZ(),
                    40, this.getBbWidth() * 0.5, this.getBbHeight() * 0.4, this.getBbWidth() * 0.5, 0.05);
            // Beim Wachsen fallen alte Schuppen ab
            int scales = 1 + this.random.nextInt(next.number());
            this.spawnAtLocation(level, new ItemStack(ModItems.DRAGON_SCALES.get(this.dragonType).get(), scales));
            if (this.getOwner() instanceof Player owner) {
                owner.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dragon_grew", this.getDisplayName(),
                        Component.translatable(next.translationKey())).withStyle(ChatFormatting.GOLD));
            }
            this.roar();
        }
    }

    // =====================================================================================
    // Fliegen
    // =====================================================================================

    public void setFlying(boolean flying) {
        if (flying == this.isFlying() && this.flyingNavigation != null) {
            if (!this.level().isClientSide()) {
                this.updateMovementMode(flying);
            }
            return;
        }
        this.entityData.set(DATA_FLYING, flying);
        if (!this.level().isClientSide()) {
            this.updateMovementMode(flying);
        }
    }

    private void updateMovementMode(boolean flying) {
        if (this.flyingMoveControl == null) {
            return;
        }
        this.setNoGravity(flying);
        this.moveControl = flying ? this.flyingMoveControl : this.groundMoveControl;
        PathNavigation wanted = flying ? this.flyingNavigation : this.groundNavigation;
        if (this.navigation != wanted) {
            this.navigation.stop();
            this.navigation = wanted;
        }
        this.flightTicks = 0;
        this.groundTicks = 0;
    }

    /** Hebt ab (falls die Stufe fliegen kann). */
    public void takeOff() {
        if (this.canFly() && !this.isFlying() && !this.isInSittingPose()) {
            this.setFlying(true);
            this.setDeltaMovement(this.getDeltaMovement().add(0.0, 0.5, 0.0));
            this.playSound(ModSounds.DRAGON_FLAP.get(), 1.2f, this.getVoicePitch());
        }
    }

    @Override
    public void travel(Vec3 input) {
        if (this.isPerched()) {
            return;                                                                    // (er hält sich fest, siehe Perch)
        }
        if (this.isLocked()) {
            // im Knäuel bewegt ihn der Kreisel, nicht sein eigener Wille
            this.move(net.minecraft.world.entity.MoverType.SELF, this.getDeltaMovement());
            this.calculateEntityAnimation(true);
            return;
        }
        if (this.isFlying()) {
            Vec3 way = this.flight.way();
            if (way != null) {
                // im Kunststück folgt er seiner Bahn; stößt er an, ist es vorbei
                this.setDeltaMovement(way);
                this.move(net.minecraft.world.entity.MoverType.SELF, way);
                if (this.horizontalCollision || this.verticalCollision) {
                    this.flight.stop();
                }
                this.calculateEntityAnimation(true);
                return;
            }
            float speed = (float) this.getAttributeValue(Attributes.FLYING_SPEED) * this.flight.pace();
            // ohne Reiter fliegt er gemächlicher (sonst schösse er mit fast dreißig Blöcken je Sekunde in weiten Bögen umher)
            this.travelFlying(input, speed * (this.ridden() ? 1.0f : this.isFeral() ? 0.42f : 0.36f));
            this.calculateEntityAnimation(true);
        } else {
            super.travel(input);
        }
    }

    @Override
    public boolean causeFallDamage(double fallDistance, float damageModifier, DamageSource source) {
        return this.getStage().number() >= 2 ? false : super.causeFallDamage(fallDistance, damageModifier, source);
    }

    @Override
    protected void checkFallDamage(double ya, boolean onGround, BlockState onState, BlockPos pos) {
        if (!this.isFlying()) {
            super.checkFallDamage(ya, onGround, onState, pos);
        }
    }

    @Override
    public boolean isFlyingVehicle() {
        return this.isFlying();
    }

    // =====================================================================================
    // Reiten
    // =====================================================================================

    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        if (this.isFeral() || this.helpless()) {
            return null;                                                               // (weder die Beute noch der Drachenreiter eines Reichs lenkt ihn)
        }
        return this.getFirstPassenger() instanceof Player player && this.isOwnedBy(player) ? player : super.getControllingPassenger();
    }

    @Override
    protected Vec3 getRiddenInput(Player controller, Vec3 selfInput) {
        float strafe = controller.xxa * 0.6f;
        if (this.isFlying()) {
            float forward = 0.0f;
            float up = 0.0f;
            if (controller.zza != 0.0f) {
                float pitch = controller.getXRot() * Mth.DEG_TO_RAD;
                forward = Mth.cos(pitch);
                up = -Mth.sin(pitch);
                if (controller.zza < 0.0f) {
                    forward *= -0.4f;
                    up *= -0.4f;
                }
            }
            if (io.github.sirschrolli.kingdomsatwar.entity.RiderInput.jumping(controller)) {
                up += 0.6f;
            }
            return new Vec3(strafe, up, forward).scale(4.2);
        }
        float forward = controller.zza;
        if (forward <= 0.0f) {
            forward *= 0.35f;
        }
        return new Vec3(strafe, 0.0, forward);
    }

    @Override
    protected void tickRidden(Player controller, Vec3 riddenInput) {
        super.tickRidden(controller, riddenInput);
        this.flight.steer(controller);
        if (this.flight.loops()) {
            // im Überschlag hält er seine Richtung
            this.setRot(this.flight.heading(), 0.0f);
            this.yRotO = this.yBodyRot = this.yHeadRot = this.flight.heading();
            return;
        }
        Vec2 rotation = new Vec2(controller.getXRot() * 0.5f, controller.getYRot());
        float yRot = this.getYRot();
        yRot += Mth.wrapDegrees(rotation.y - yRot) * (this.isFlying() ? 0.12f : 0.25f);
        this.setRot(yRot, this.isFlying() ? rotation.x : 0.0f);
        this.yRotO = this.yBodyRot = this.yHeadRot = yRot;
        // abheben: auf dem Client sofort, auf dem Server, sobald der Client den Sprung meldet (dort ist der Drache dann oft schon in
        // der Luft – darum ohne „am Boden“), damit beide Seiten wissen, dass er fliegt
        if (!this.isFlying() && io.github.sirschrolli.kingdomsatwar.entity.RiderInput.jumping(controller)
                && (this.onGround() || !this.level().isClientSide())) {
            this.takeOff();
        }
    }

    @Override
    protected float getRiddenSpeed(Player controller) {
        return (float) this.getAttributeValue(Attributes.MOVEMENT_SPEED) * 1.1f;
    }

    /**
     * Wo der {@code index}-te Reiter sitzt (Blöcke für einen ausgewachsenen Drachen, der nach Süden schaut): auf den Schultern zwischen Hals und Flügeln; wer
     * mitfliegt, sitzt dahinter. Auf dem Bildschirm geht der Sitz mit dem Leib mit (client/dragon/DragonRiders).
     */
    public Vec3 seat(int index) {
        if (this.isSaddled()) {
            return index > 0 ? new Vec3(0.0, 3.10, 0.40) : new Vec3(0.0, 3.03, 1.14);
        }
        return index > 0 ? new Vec3(0.0, 2.80, 0.52) : new Vec3(0.0, 2.74, this.getPassengers().size() > 1 ? 1.34 : 1.18);
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        if (this.grips()) {
            // in den Klauen: Kopf und Schultern stecken zwischen den Krallen, der Rest hängt herab
            return new Vec3(0.0, 0.55, 0.35).scale(scale).yRot(-this.yBodyRot * Mth.DEG_TO_RAD).add(0.0, 0.6 - passenger.getBbHeight(), 0.0);
        }
        return this.seat(this.getPassengers().indexOf(passenger)).scale(scale).yRot(-this.yBodyRot * Mth.DEG_TO_RAD);
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        if (this.isFeral()) {
            return passenger.position();
        }
        Vec3 side = new Vec3(this.getBbWidth() * 0.6 + 0.6, 0.0, 0.0).yRot(-this.yBodyRot * Mth.DEG_TO_RAD);
        return this.position().add(side);
    }

    /** Platz für zwei: auf einem Uralten immer, sonst mit dem Drachensattel. */
    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return this.getPassengers().size() < (this.isSaddled() || this.getStage() == DragonStage.ELDER ? 2 : 1);
    }

    // =====================================================================================
    // Satteltaschen
    // =====================================================================================

    public boolean hasBags() {
        return this.entityData.get(DATA_BAGS);
    }

    public net.minecraft.world.SimpleContainer bags() {
        return this.bags;
    }

    /** Hängt ihm Satteltaschen um (nur mit Sattel). */
    public boolean attachBags() {
        if (this.hasBags() || !this.isSaddled()) {
            return false;
        }
        this.entityData.set(DATA_BAGS, true);
        this.playSound(SoundEvents.DONKEY_CHEST, 1.0f, 0.9f);
        return true;
    }

    /** Legt ihm Panzer oder Sattel an (oder ab, wenn {@code stack} leer ist); was er trägt, fällt bei seinem Tod heraus. */
    void wear(EquipmentSlot slot, ItemStack stack) {
        if (stack.isEmpty()) {
            this.setItemSlot(slot, ItemStack.EMPTY);
        } else {
            this.setItemSlotAndDropWhenKilled(slot, stack);
        }
    }

    /** Nimmt die (leeren) Taschen ab, ohne sie fallen zu lassen. */
    void takeBags() {
        this.entityData.set(DATA_BAGS, false);
        this.playSound(SoundEvents.DONKEY_CHEST, 0.8f, 0.7f);
    }

    /** In welcher Farbe man ihn gefärbt hat ({@code null}: gar nicht). */
    public @Nullable DyeColor dye() {
        int dye = this.entityData.get(DATA_DYE);
        return dye <= 0 ? null : DyeColor.byId(dye - 1);
    }

    public void dye(@Nullable DyeColor color) {
        this.entityData.set(DATA_DYE, (byte) (color == null ? 0 : color.getId() + 1));
    }

    /** So viel Farbstoff braucht es für alle seine Schuppen: je älter, desto mehr. */
    public int dyeNeeded() {
        return this.breed == DragonBreed.PYGMY ? 1 : this.getStage().number() + (this.getStage().number() >= 4 ? 1 : 0);
    }

    /** Das Banner am Mast hinter dem Sattel (leer: keins). */
    public ItemStack banner() {
        return this.entityData.get(DATA_BANNER);
    }

    /** Steckt ein Banner an den Sattel ({@code stack} bleibt unberührt); das bisherige kommt zurück. */
    public ItemStack fly(ItemStack stack) {
        ItemStack old = this.banner();
        this.entityData.set(DATA_BANNER, stack.copyWithCount(1));
        this.playSound(SoundEvents.WOOL_PLACE, 1.0f, 1.0f);
        return old;
    }

    /** Nimmt das Banner ab und lässt es fallen. */
    public void dropBanner(ServerLevel level) {
        if (!this.banner().isEmpty()) {
            ItemStack old = this.banner();
            this.entityData.set(DATA_BANNER, ItemStack.EMPTY);
            this.spawnAtLocation(level, old);
        }
    }

    /** Nimmt die Taschen ab: Sie selbst und alles darin liegt danach neben ihm. */
    public void dropBags(ServerLevel level) {
        if (!this.hasBags()) {
            return;
        }
        this.entityData.set(DATA_BAGS, false);
        this.spawnAtLocation(level, new ItemStack(ModItems.DRAGON_SADDLEBAGS.get()));
        for (ItemStack stack : this.bags.removeAllItems()) {
            this.spawnAtLocation(level, stack);
        }
    }

    // =====================================================================================
    // Odem
    // =====================================================================================

    /** Startet einen Odem-Angriff in Blickrichtung (bzw. Richtung {@code direction}). */
    public boolean startBreath(@Nullable Vec3 direction) {
        if (!this.canBreathe() || this.breathCooldown > 0 || this.isBreathing()) {
            return false;
        }
        this.breathDirection = direction;
        this.entityData.set(DATA_AIM, (direction != null ? direction : this.getLookAngle()).toVector3f());
        this.entityData.set(DATA_BREATH, BREATH_DURATION);
        // im Kriegsflug holt er schneller wieder Luft (ein Sturzflug dauert kaum länger als der Odem)
        this.breathCooldown = BREATH_DURATION + (this.onWarOrder() ? 12 : this.character() == DragonCharacter.FIERCE ? 36 : 52);
        this.playSound(ModSounds.DRAGON_BREATH.get(this.dragonType).get(), 2.0f, this.getVoicePitch());
        return true;
    }

    private void tickBreath(ServerLevel level) {
        int left = this.entityData.get(DATA_BREATH);
        if (left <= 0) {
            return;
        }
        this.entityData.set(DATA_BREATH, left - 1);
        if (BREATH_DURATION - left < (this.isFlying() ? BREATH_LEAD_AIR : BREATH_LEAD)) {
            return;                                                                    // er holt noch Luft
        }
        Vec3 dir = this.breathDirection != null ? this.breathDirection : this.getLookAngle();
        if (this.getTarget() != null && this.getControllingPassenger() == null) {
            dir = this.getTarget().getEyePosition().subtract(this.headPosition()).normalize();
        } else if (this.getControllingPassenger() instanceof Player rider) {
            dir = rider.getLookAngle();
        }
        this.entityData.set(DATA_AIM, dir.normalize().toVector3f());
        DragonBreath.tick(level, this, this.headPosition(), dir.normalize(), left);
    }

    /** Lage des Mauls (für Odem, Biss und Partikel): Der Hals reicht weit nach vorn; speit er, streckt er ihn, im Flug liegt er fast gerade (gemessen an den Bewegungen). */
    public Vec3 headPosition() {
        float scale = this.size();
        Vec3 forward = Vec3.directionFromRotation(0, this.yBodyRot);
        double ahead = 5.0;
        double up = 3.9;
        if (this.isFlying()) {
            boolean hovers = this.getDeltaMovement().horizontalDistanceSqr() < 0.02 * scale;
            ahead = hovers ? 5.0 : 5.8;
            up = hovers ? 4.4 : 3.0;
        } else if (this.isBreathing()) {
            ahead = 5.9;
            up = 2.8;
        } else if (this.isInSittingPose()) {
            ahead = 4.7;
            up = 4.1;
        }
        return this.position().add(forward.scale(ahead * scale)).add(0, up * scale, 0);
    }

    /** Wo {@code target} vom Drachen aus steht: vor ihm (negativ: hinter ihm), neben ihm (positiv: links), je der nächste Punkt; in Blöcken seiner Größe. */
    private Vec2 bearing(LivingEntity target) {
        float scale = this.size();
        Vec3 ahead = Vec3.directionFromRotation(0, this.yBodyRot);
        Vec3 to = target.position().subtract(this.position());
        double half = target.getBbWidth() * 0.5;
        double front = to.x * ahead.x + to.z * ahead.z;
        double left = to.x * ahead.z - to.z * ahead.x;
        front = Math.signum(front) * Math.max(0.0, Math.abs(front) - (Math.abs(front) > 4.0 * scale ? half : 0.0));
        left = Math.signum(left) * Math.max(0.0, Math.abs(left) - half);
        return new Vec2((float) (front / scale), (float) (left / scale));
    }

    /** Steht {@code target} so, dass er es von unten bis {@code up} (Blöcke seiner Größe) erreicht? */
    private boolean inHeight(LivingEntity target, double down, double up) {
        float scale = this.size();
        return target.getY() - this.getY() < up * scale && target.getY() + target.getBbHeight() - this.getY() > -down * scale - 0.3;
    }

    /** Erreicht das Maul {@code target} (vor dem Drachen, vom Boden bis hoch über seinen Kopf)? */
    public boolean canBite(LivingEntity target) {
        if (this.breed == DragonBreed.PYGMY) {
            return this.getBoundingBox().inflate(0.35).intersects(target.getBoundingBox());
        }
        if (this.isFlying()) {
            Vec3 mouth = this.headPosition();
            float scale = this.size();
            return target.getBoundingBox().distanceToSqr(mouth) < Math.pow(2.3 * scale + 0.5, 2) || this.isWithinMeleeAttackRange(target);
        }
        Vec2 at = this.bearing(target);
        return at.x > 2.9f && at.x < 6.7f && Math.abs(at.y) < 1.6f && this.inHeight(target, 1.4, 6.8);
    }

    /** Womit er {@code target} am Boden erreicht: 0 Biss, 1 Pranke, 2 Schwanz, −1 gar nicht. */
    private int blowFor(LivingEntity target) {
        if (this.canBite(target)) {
            return 0;
        }
        Vec2 at = this.bearing(target);
        if (at.x > -0.2f && at.x < 4.4f && Math.abs(at.y) < 2.5f && this.inHeight(target, 1.2, 3.0)) {
            return 1;
        }
        return at.x <= 0.6f && at.x > -6.6f && Math.abs(at.y) < 4.2f && this.inHeight(target, 0.8, 2.4) ? 2 : -1;
    }

    /**
     * Holt gegen {@code target} aus: Vor ihm beißt er zu, was dicht vor seiner Brust steht, trifft die Pranke, was hinter ihm steht, der Schwanz. Getroffen wird erst,
     * wenn die Bewegung dort ankommt; wer rechtzeitig wegspringt, entgeht dem Hieb. Gibt zurück, wie lange er danach braucht (Ticks; 0: nicht erreichbar).
     */
    public int strike(ServerLevel level, LivingEntity target) {
        int kind = this.isFlying() ? (this.canBite(target) ? 0 : -1) : this.blowFor(target);
        if (kind < 0 || this.blowIn > 0) {
            return 0;
        }
        if (this.isFlying()) {
            this.doHurtTarget(level, target);                                          // im Vorbeiflug bleibt keine Zeit
            return 20;
        }
        if (kind == 0) {
            this.showBite(level, target);
        } else {
            int side = this.bearing(target).y >= 0.0f ? 0 : 1;
            level.broadcastEntityEvent(this, (byte) (EVENT_BLOW + (kind - 1) * 2 + side));
            this.playSound(ModSounds.DRAGON_BITE.get(), 0.8f, this.getVoicePitch() * 0.8f);
        }
        this.blowKind = kind;
        this.blowIn = BLOW_LANDS[kind];
        this.blowTarget = target;
        return BLOW_LASTS[kind] + 6;
    }

    private void tickBlow(ServerLevel level) {
        if (this.blowIn <= 0 || --this.blowIn > 0) {
            return;
        }
        LivingEntity target = this.blowTarget;
        this.blowTarget = null;
        if (target == null || !target.isAlive() || target.level() != level) {
            return;
        }
        if (this.blowKind == 2) {
            // der Schwanz fegt alles um, was ihm feind ist und dort steht
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(6.5 * this.size(), 1.5, 6.5 * this.size()))) {
                if (e != this && (e == target || DragonWar.isEnemy(this, e)) && this.blowFor(e) == 2) {
                    this.land(level, e, 1.1);
                }
            }
        } else if (this.blowFor(target) == this.blowKind || this.blowKind == 1 && this.bearing(target).x > 0.0f && this.blowFor(target) == 0) {
            this.land(level, target, this.blowKind == 1 ? 0.5 : 0.0);
        }
    }

    private void land(ServerLevel level, LivingEntity target, double push) {
        if (super.doHurtTarget(level, target) && push > 0.0) {
            target.knockback(push * (0.6 + 0.4 * this.size()), this.getX() - target.getX(), this.getZ() - target.getZ(),
                    this.damageSources().mobAttack(this), 1.0f);
        }
    }

    public int getBreathTicks() {
        return this.entityData.get(DATA_BREATH);
    }

    // =====================================================================================
    // Krieg (Drachenhorn)
    // =====================================================================================

    /** Angriff auf {@code target}: aufsteigen und im Sturzflug mit dem Odem herabstoßen. */
    public void orderAttack(LivingEntity target) {
        this.prepareForWar();
        this.warTarget = target.getUUID();
        this.strikeAt = null;
        this.orderUntil = this.level().getGameTime() + DragonWar.ATTACK_TICKS;
        this.setTarget(target);
    }

    /** Luftangriff auf den Ort {@code at}: über ihm kreisen und auf jeden Gegner im Umkreis {@code radius} herabstoßen. */
    public void orderStrike(BlockPos at, double radius, int ticks) {
        this.prepareForWar();
        this.warTarget = null;
        this.strikeAt = at.immutable();
        this.strikeRadius = radius;
        this.strikeIdle = 0;
        this.struck.clear();
        this.orderUntil = this.level().getGameTime() + ticks;
        this.setTarget(null);
    }

    private void prepareForWar() {
        this.setMode(MODE_FOLLOW);
        this.setOrderedToSit(false);
        this.setInSittingPose(false);
        this.takeOff();
    }

    /** Zurück zum Herrn (Befehl aufgehoben). */
    public void recall() {
        this.warTarget = null;
        this.strikeAt = null;
        this.setTarget(null);
        this.getNavigation().stop();
    }

    /** Hat der Drache einen Kriegsbefehl? */
    public boolean onWarOrder() {
        return this.warTarget != null || this.strikeAt != null;
    }

    /**
     * Luftangriff: nach jedem Sturzflug ein anderes Ziel im Umkreis – zuerst die, die noch keinen Sturzflug abbekommen haben,
     * dann wieder von vorn (so trifft der Odem alle Gegner dort nach und nach; bis 1.12.1 wählte er zufällig unter den
     * anderen und konnte zwischen zweien hin- und herpendeln, während der dritte verschont blieb).
     */
    void nextStrikeTarget() {
        if (this.strikeAt == null || !(this.level() instanceof ServerLevel level)) {
            return;
        }
        Vec3 center = Vec3.atBottomCenterOf(this.strikeAt);
        LivingEntity current = this.getTarget();
        if (current != null) {
            this.struck.add(current.getId());
        }
        List<LivingEntity> enemies = level.getEntitiesOfClass(LivingEntity.class,
                new net.minecraft.world.phys.AABB(center, center).inflate(this.strikeRadius, this.strikeRadius * 0.75, this.strikeRadius),
                e -> e != current && DragonWar.isEnemy(this, e) && !DragonWar.isAsleep(e)
                        && e.distanceToSqr(center) < this.strikeRadius * this.strikeRadius);
        List<LivingEntity> fresh = enemies.stream().filter(e -> !this.struck.contains(e.getId())).toList();
        if (fresh.isEmpty() && !enemies.isEmpty()) {
            // alle haben schon einen abbekommen: die nächste Runde
            this.struck.clear();
            if (current != null) {
                this.struck.add(current.getId());
            }
            fresh = enemies;
        }
        if (!fresh.isEmpty()) {
            this.setTarget(fresh.get(this.random.nextInt(fresh.size())));
        }
    }

    /** Ort des Luftangriffs ({@code null}: keiner). */
    public @Nullable BlockPos strikePos() {
        return this.strikeAt;
    }

    public double strikeRadius() {
        return this.strikeRadius;
    }

    /**
     * Kriegsbefehle verwalten: abgelaufen, schwer verwundet (Rückzug), das Ziel gefallen (dann die Gegner gleich daneben),
     * beim Luftangriff zu lange kein Gegner mehr da (Rückkehr).
     */
    private void tickWarOrders(ServerLevel level) {
        if (!this.onWarOrder()) {
            return;
        }
        if (!DragonWar.canFight(this) || level.getGameTime() > this.orderUntil) {
            this.recall();
            return;
        }
        if (this.getHealth() < this.getMaxHealth() * DragonWar.RETREAT_HEALTH && !this.isFeral()) {
            this.recall();
            this.roar();
            if (this.getOwner() instanceof net.minecraft.server.level.ServerPlayer owner) {
                owner.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dragon_retreat", this.getDisplayName())
                        .withStyle(ChatFormatting.RED));
            }
            return;
        }
        if (this.warTarget != null) {
            Entity target = level.getEntity(this.warTarget);
            if (target instanceof LivingEntity living && living.isAlive() && !DragonWar.isCaptive(living)) {
                if (this.getTarget() != living) {
                    this.setTarget(living);
                }
                return;
            }
            // gefallen (oder er hat sich ergeben): die Gegner gleich daneben – sonst Sieg und zurück
            Vec3 where = target != null ? target.position() : this.position();
            LivingEntity next = DragonWar.nearestEnemy(level, this, where, 16.0);
            if (next != null) {
                this.warTarget = next.getUUID();
                this.setTarget(next);
            } else {
                this.recall();
                this.roar();
            }
            return;
        }
        if ((this.tickCount + this.getId()) % 10 == 0) {
            Vec3 center = Vec3.atBottomCenterOf(this.strikeAt);
            LivingEntity target = this.getTarget();
            boolean valid = target != null && target.isAlive() && DragonWar.isEnemy(this, target)
                    && target.distanceToSqr(center) < Math.pow(this.strikeRadius + 8.0, 2);
            if (!valid) {
                LivingEntity next = DragonWar.nearestEnemy(level, this, center, this.strikeRadius);
                this.setTarget(next);
                valid = next != null;
            }
            this.strikeIdle = valid ? 0 : this.strikeIdle + 10;
            if (this.strikeIdle > DragonWar.IDLE_TICKS) {
                this.recall();
            }
        }
    }

    // =====================================================================================
    // Ticks
    // =====================================================================================

    @Override
    public void tick() {
        super.tick();
        this.flight.tick();
        if (this.level().isClientSide()) {
            this.clientAnimTick();
        }
    }

    /**
     * Alles, was nur fürs Aussehen zählt (nur auf dem Client): Flügelschlag, weiche Übergänge zwischen Boden und Luft,
     * Stehen und Sitzen, Schräglage in Kurven, Schritte und kleine Launen in ruhigen Momenten.
     */
    private void clientAnimTick() {
        boolean flying = this.isFlying();
        if (flying != this.wasFlying) {
            this.wasFlying = flying;
            if (this.tickCount > 5) {
                if (flying) {
                    this.liftedAt = this.tickCount;
                } else {
                    this.landedAt = this.tickCount;
                }
            }
        }
        float scale = this.size();
        double dx = this.getX() - this.xo;
        double dy = this.getY() - this.yo;
        double dz = this.getZ() - this.zo;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float turn = Mth.wrapDegrees(this.yBodyRot - this.yBodyRotO);

        // Steigen und Sinken, Schräglage in Kurven
        this.flightPitchO = this.flightPitch;
        float pitch = flying && !this.flight.loops() ? (float) Mth.clamp(Math.atan2(dy, Math.max(horizontal, 0.08)) * Mth.RAD_TO_DEG, -40.0, 35.0) : 0.0f;
        this.flightPitch += (pitch - this.flightPitch) * 0.15f;
        this.bankO = this.bank;
        float bankWanted = flying ? Mth.clamp(-turn * 4.0f, -32.0f, 32.0f) : 0.0f;
        this.bank += (bankWanted - this.bank) * 0.12f;

        // Flügelschlag: kräftig beim Steigen und Schweben, im Sinkflug gleitet der Drache
        this.flapPhaseO = this.flapPhase;
        boolean gliding = this.flightPitch < -8.0f;
        boolean small = this.breed == DragonBreed.PYGMY;                                // (kleine Flügel schlagen schneller und leiser)
        float phase = Mth.positiveModulo(this.flapPhase, Mth.TWO_PI);
        this.flapPhase += (flying ? (gliding ? 0.07f : 0.3f) : 0.0f) * (small ? 1.9f : 1.0f);
        if (flying && !gliding && phase < Mth.HALF_PI && phase + this.flapPhase - this.flapPhaseO >= Mth.HALF_PI) {
            this.level().playLocalSound(this.getX(), this.getY(), this.getZ(), ModSounds.DRAGON_FLAP.get(), this.getSoundSource(),
                    small ? 0.18f : 0.6f + scale * 0.6f, this.getVoicePitch(), false);
        }

        // Abheben und Landen, Hinsetzen und Aufstehen fließen ineinander
        this.airBlendO = this.airBlend;
        this.airBlend = Mth.approach(this.airBlend, flying ? 1.0f : 0.0f, 0.075f);
        this.lockBlendO = this.lockBlend;
        this.lockBlend = Mth.approach(this.lockBlend, this.isLocked() ? 1.0f : 0.0f, 0.12f);
        this.sleepBlendO = this.sleepBlend;
        this.sleepBlend = Mth.approach(this.sleepBlend, this.dozes() ? 1.0f : 0.0f, this.isWild() && !this.isAsleep() ? 0.09f : 0.025f);
        if (this.isAsleep() && this.tickCount < 3) {
            this.sleepBlend = this.sleepBlendO = 1.0f;                                 // (er lag schon da)
            this.sitBlend = 1.0f;
        }
        this.dazeBlendO = this.dazeBlend;
        this.dazeBlend = Mth.approach(this.dazeBlend, this.isStunned() ? 1.0f : 0.0f, this.isStunned() ? 0.16f : 0.05f);
        this.sitBlendO = this.sitBlend;
        this.sitBlend = Mth.approach(this.sitBlend, this.isInSittingPose() || this.isPerched() ? 1.0f : 0.0f, this.isPerched() ? 0.12f : 0.06f);
        this.mountBlendO = this.mountBlend;
        this.mountBlend = Mth.approach(this.mountBlend, this.isVehicle() && !this.grips() ? 1.0f : 0.0f, 0.10f);

        // Schritte: der Weg in Schrittfolgen (beim Drehen auf der Stelle treten die Füße mit)
        float moved = flying || this.isPassenger() || this.isPerched() ? 0.0f
                : (float) horizontal + Math.abs(turn) * Mth.DEG_TO_RAD * 0.5f * scale;
        this.strideSpeedO = this.strideSpeed;
        this.strideSpeed += (Mth.clamp(moved / (0.26f * scale), 0.0f, 1.0f) - this.strideSpeed) * 0.3f;
        this.strideO = this.stride;
        this.stride += moved / DragonGait.length(scale, this.strideSpeed);

        boolean breathing = this.isBreathing();
        if (breathing && !this.wasBreathing) {
            this.breathStart = this.tickCount;
        }
        this.wasBreathing = breathing;
        this.tickMood();
    }

    /**
     * Was er gerade tut, als Name seiner Bewegung (tools/wesen/drache_clips.py); {@code null}: nichts Besonderes. Nur auf dem Client; gelegt wird es über
     * Stehen, Gehen und Fliegen.
     */
    public @Nullable String act() {
        if (this.isBreathing()) {
            return "odem";
        }
        if (this.since(this.roarAnimation, 0.0f) < ROAR_LASTS) {
            return "bruellen";
        }
        if (this.since(this.biteAnimation, 0.0f) < this.blowLasts) {
            return this.blow != null ? this.blow : this.biteDip < -0.4f ? "biss_tief" : this.biteDip > 0.4f ? "biss_hoch" : "biss";
        }
        if (this.tickCount - this.landedAt < LAND_LASTS) {
            return "aufsetzen";
        }
        if (this.tickCount - this.liftedAt < LIFT_LASTS) {
            return "abheben";
        }
        return this.idleEvent == BossAnims.MOOD_NONE ? null : MOODS[this.idleEvent];
    }

    /** Seit wie vielen Ticks {@link #act()} schon läuft. */
    public float actTime(float partialTicks) {
        String act = this.act();
        if (act == null) {
            return 0.0f;
        }
        return switch (act) {
            case "odem" -> this.tickCount - this.breathStart + partialTicks + (this.isFlying() ? BREATH_LEAD - BREATH_LEAD_AIR : 0);
            case "bruellen" -> this.since(this.roarAnimation, partialTicks);
            case "biss", "biss_tief", "biss_hoch", "pranke_l", "pranke_r", "schwanz_l", "schwanz_r" -> this.since(this.biteAnimation, partialTicks);
            case "aufsetzen" -> this.tickCount - this.landedAt + partialTicks;
            case "abheben" -> this.tickCount - this.liftedAt + partialTicks;
            default -> this.tickCount - this.idleEventStart + partialTicks;
        };
    }

    private float since(AnimationState state, float partialTicks) {
        return state.isStarted() ? state.getTimeInMillis(this.tickCount + partialTicks) / 50.0f : Float.MAX_VALUE;
    }

    /**
     * Schläft er gerade? Wer bleiben soll, rollt sich ein, sobald es Nacht wird – der gemütliche auch am Tag, wenn eine Weile nichts los war –, und hebt den Kopf, wenn jemand dicht
     * an ihn herantritt oder ihm etwas geschieht. (Nur zu sehen: Auf dem Server sitzt er einfach.)
     */
    private boolean dozes() {
        if (this.isFeral()) {
            return this.isAsleep();
        }
        boolean still = this.isInSittingPose() && !this.isPerched() && !this.isVehicle() && !this.isFlying() && this.hurtTime == 0 && !this.isDeadOrDying() && !this.isBreathing()
                && this.since(this.roarAnimation, 0.0f) >= ROAR_LASTS;
        double near = 2.5 + this.getBbWidth() * 0.5;
        if (!still || this.tickCount % 10 == 0 && this.level().getNearestPlayer(this, near) != null) {
            this.calm = 0;
        } else {
            this.calm++;
        }
        return this.calm > (this.level().isDarkOutside() ? 160 : this.character() == DragonCharacter.LAZY ? 900 : Integer.MAX_VALUE);
    }

    /** (für Vorführungen, auf dem Bildschirm) Als wäre lange nichts los gewesen. */
    public void lull() {
        this.calm = 100000;
    }

    /** Launen in ruhigen Momenten: Schnauben, Kopfschütteln, Schwanzschlagen, Flügel strecken, Umsehen, Gähnen. */
    private void tickMood() {
        int mood = this.idleEvent;
        if (mood != BossAnims.MOOD_NONE && this.tickCount - this.idleEventStart > MOOD_LASTS[mood]) {
            this.idleEvent = BossAnims.MOOD_NONE;
        }
        boolean roaring = this.since(this.roarAnimation, 0.0f) < ROAR_LASTS;
        boolean biting = this.since(this.biteAnimation, 0.0f) < this.blowLasts;
        if (this.isBreathing() || this.isDeadOrDying() || roaring || biting) {
            this.idleEvent = BossAnims.MOOD_NONE;
            return;
        }
        if (this.idleEvent == BossAnims.MOOD_NONE && this.tickCount >= this.nextIdleEvent && this.sleepBlend < 0.05f) {
            int[] choices;
            if (this.isFlying()) {
                choices = new int[] {BossAnims.MOOD_GLANCE, BossAnims.MOOD_SHAKE, BossAnims.MOOD_SNORT};
            } else if (this.isVehicle()) {
                // mit Reiter: nichts, was den Blick vom Weg nimmt
                choices = new int[] {BossAnims.MOOD_SNORT, BossAnims.MOOD_SHAKE, BossAnims.MOOD_TAIL_FLICK};
            } else if (this.isPerched()) {
                choices = new int[] {BossAnims.MOOD_GLANCE, BossAnims.MOOD_GLANCE, BossAnims.MOOD_YAWN, BossAnims.MOOD_SHAKE};
            } else if (this.isInSittingPose()) {
                choices = new int[] {BossAnims.MOOD_GLANCE, BossAnims.MOOD_GLANCE, BossAnims.MOOD_YAWN, BossAnims.MOOD_TAIL_FLICK,
                        BossAnims.MOOD_SNORT, BossAnims.MOOD_SHRUG};
            } else {
                choices = new int[] {BossAnims.MOOD_SNORT, BossAnims.MOOD_SNORT, BossAnims.MOOD_SHAKE, BossAnims.MOOD_TAIL_FLICK,
                        BossAnims.MOOD_TAIL_FLICK, BossAnims.MOOD_SHRUG, BossAnims.MOOD_GLANCE, BossAnims.MOOD_GLANCE,
                        BossAnims.MOOD_YAWN};
            }
            this.idleEvent = choices[this.random.nextInt(choices.length)];
            if (!this.isVehicle() && !this.isFlying() && this.random.nextInt(5) < 2) {
                this.idleEvent = DragonTraits.favourite(this.character());
            }
            this.idleEventStart = this.tickCount;
            this.idleSide = this.random.nextBoolean() ? 1.0f : -1.0f;
            this.nextIdleEvent = this.tickCount + MOOD_LASTS[this.idleEvent] + 60 + this.random.nextInt(160);
        }
        if (this.idleEvent == BossAnims.MOOD_SNORT && this.tickCount - this.idleEventStart == 9) {
            this.snortParticles();
        }
    }

    /** Rauch (und ein Hauch des Elements) aus den Nüstern beim Schnauben. */
    private void snortParticles() {
        float scale = this.size();
        Vec3 mouth = this.headPosition();
        Vec3 dir = Vec3.directionFromRotation(15.0f, this.yHeadRot);
        net.minecraft.core.particles.ParticleOptions element = switch (this.dragonType) {
            case FIRE -> net.minecraft.core.particles.ParticleTypes.SMALL_FLAME;
            case ICE -> net.minecraft.core.particles.ParticleTypes.SNOWFLAKE;
            case LIGHTNING -> net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK;
            case NATURE -> net.minecraft.core.particles.ParticleTypes.SPORE_BLOSSOM_AIR;
            case WATER -> net.minecraft.core.particles.ParticleTypes.SPLASH;
            default -> net.minecraft.core.particles.ParticleTypes.WHITE_ASH;
        };
        for (int i = 0; i < 5; i++) {
            double spread = 0.08 * scale;
            double speed = (0.05 + this.random.nextDouble() * 0.05) * (0.6 + scale * 0.6);
            this.level().addParticle(net.minecraft.core.particles.ParticleTypes.SMOKE,
                    mouth.x + (this.random.nextDouble() - 0.5) * spread, mouth.y + (this.random.nextDouble() - 0.5) * spread,
                    mouth.z + (this.random.nextDouble() - 0.5) * spread, dir.x * speed, dir.y * speed + 0.01, dir.z * speed);
        }
        this.level().addParticle(element, mouth.x, mouth.y, mouth.z, dir.x * 0.06, dir.y * 0.06 + 0.02, dir.z * 0.06);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        if (this.breathCooldown > 0) {
            this.breathCooldown--;
        }
        if (this.grappleRest > 0) {
            this.grappleRest--;
        }
        if (this.stunned > 0) {
            if ((this.onGround() || this.isInWater()) && this.stunned-- == 50) {
                this.wild.slam(level, false);
            }
            if (this.stunned == 0) {
                this.entityData.set(DATA_LOCK, 0);
            }
        }
        if (this.grapple != null) {
            this.grapple.tick(level, this);
        }
        if (this.isPerched()) {
            Perch.tick(level, this);
        }
        this.tickBreath(level);
        this.tickBlow(level);
        if (!this.isSaddled()) {
            this.dropBags(level);
            this.dropBanner(level);
        }
        this.tickWarOrders(level);
        this.tickCourage();
        if (this.isFeral()) {
            this.wild.tick(level);
            if (this.isRemoved()) {
                return;
            }
        } else {
            this.traits.tick(level);
        }
        this.marks.tick();
        if (!this.getStage().isLast() && this.tickCount % 20 == 0) {
            this.addGrowth(20);
        }
        if ((this.tickCount + this.getId()) % 40 == 0) {
            DragonRoost.rest(level, this);
        }
        if (this.isFlying() && !this.ridden() && !this.onWarOrder() && this.getTarget() == null && this.flyingMoveControl != null) {
            // ohne Flugziel bleibt er nicht in der Luft stehen (kurz über dem Boden schwebend, mit schlagenden Flügeln):
            // er sinkt sanft und landet
            int idle = this.tickCount - this.flyingMoveControl.lastMoveTick;
            double above = this.getY() - this.groundAt(this.getX(), this.getZ());
            if (idle > 3) {
                // ohne Ziel nicht weitergleiten (sonst triebe er noch Blöcke weit, etwa in seinen Herrn hinein)
                Vec3 v = this.getDeltaMovement();
                this.setDeltaMovement(v.x * 0.72, v.y, v.z * 0.72);
            }
            if (idle > 6 && (above < 6.0 || idle > 40)) {
                Vec3 v = this.getDeltaMovement();
                this.setDeltaMovement(v.x, Math.max(v.y - 0.04, -0.35), v.z);
            }
        }
        if (this.isFlying()) {
            this.flightTicks++;
            boolean riderWantsUp = this.getControllingPassenger() instanceof Player p && io.github.sirschrolli.kingdomsatwar.entity.RiderInput.jumping(p);
            if (this.onGround() && !riderWantsUp && this.flightTicks > 20) {
                this.groundTicks++;
                if (this.groundTicks > 5) {
                    this.setFlying(false);
                }
            } else {
                this.groundTicks = 0;
            }
            if (this.isInSittingPose()) {
                this.setFlying(false);
            }
        }
        if (--this.roarCooldown <= 0) {
            boolean proud = this.character() == DragonCharacter.PROUD;
            this.roarCooldown = (proud ? 400 : 600) + this.random.nextInt(proud ? 800 : 1200);
            if (this.getStage().number() >= 3 && this.getTarget() == null && !this.isVehicle() && !this.isPerched() && !this.isAsleep()
                    && this.random.nextInt(proud ? 2 : 3) == 0) {
                this.roar();
            }
        }
    }

    /**
     * Ein Junges ging bis zuletzt auf jedes Ungeheuer los, das seinen Herrn angriff: Ein einziger Zombie brachte einen Schlüpfling
     * um. Seit 1.1 scheut es verletzt den Kampf und weicht aus – der Schlüpfling schon nach dem ersten Hieb –, bis sein Herr es
     * gefüttert hat oder es wächst.
     */
    private void tickCourage() {
        float share = this.getHealth() / this.getMaxHealth();
        if (!this.isTame() || this.getStage().number() > 2 || this.shy && share >= SHY_UNTIL) {
            this.shy = false;
        } else if (!this.shy && share < (this.getStage() == DragonStage.HATCHLING ? SHY_HATCHLING : SHY_JUVENILE) * (this.character() == DragonCharacter.BRAVE ? 0.6f : 1.0f)) {
            this.shy = true;
            this.setTarget(null);
            this.navigation.stop();
            if (this.isAlive() && this.getOwner() instanceof net.minecraft.server.level.ServerPlayer owner) {
                owner.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dragon_shy", this.getDisplayName())
                        .withStyle(ChatFormatting.YELLOW));
            }
        }
    }

    /** Ein verletztes Junges nimmt sich keinen Gegner vor. */
    @Override
    public void setTarget(@Nullable LivingEntity target) {
        super.setTarget(this.shy || this.isFeral() && this.wild.stubborn() ? null : target);
    }

    /** Brüllen mit Animation. */
    public void roar() {
        this.level().broadcastEntityEvent(this, EVENT_ROAR);
        this.playSound(ModSounds.dragon(this.dragonType).roar(), this.breed == DragonBreed.PYGMY ? 0.4f : 1.0f + this.size(), this.getVoicePitch());
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == EVENT_ROAR) {
            this.roarAnimation.start(this.tickCount);
        } else if (id == EVENT_BITE || id >= EVENT_BITE_AIMED - 2 && id <= EVENT_BITE_AIMED + 2) {
            this.biteDip = id == EVENT_BITE ? 0.0f : (id - EVENT_BITE_AIMED) / 2.0f;
            this.blow = null;
            this.blowLasts = BLOW_LASTS[0];
            this.biteAnimation.start(this.tickCount);
        } else if (id >= EVENT_BLOW && id < EVENT_BLOW + BLOWS.length) {
            this.blow = BLOWS[id - EVENT_BLOW];
            this.blowLasts = BLOW_LASTS[1 + (id - EVENT_BLOW) / 2];
            this.biteAnimation.start(this.tickCount);
        } else if (id >= EVENT_STUNT && id < EVENT_STUNT + DragonStunt.values().length) {
            this.flight.show(DragonStunt.values()[id - EVENT_STUNT]);
        } else {
            super.handleEntityEvent(id);
        }
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        this.showBite(level, target);
        return super.doHurtTarget(level, target);
    }

    /** Der Kopf schnellt dorthin, wo das Ziel ist: hinab zu kleinen Gegnern, hinauf zu fliegenden. */
    private void showBite(ServerLevel level, Entity target) {
        double middle = this.isFlying() ? 3.0 : 2.6;                                    // (so hoch beißt er geradeaus)
        double dy = target.getBoundingBox().getCenter().y - this.getY() - middle * this.size();
        int aim = (int) Math.round(Mth.clamp(dy / (1.6 * this.size()), -1.0, 1.0) * 2.0);
        level.broadcastEntityEvent(this, (byte) (EVENT_BITE_AIMED + aim));
        this.playSound(ModSounds.DRAGON_BITE.get(), 1.0f, this.getVoicePitch());
    }

    // =====================================================================================
    // Interaktion
    // =====================================================================================

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (this.isFeral()) {
            return InteractionResult.PASS;
        }
        ItemStack stack = player.getItemInHand(hand);
        boolean owner = this.isTame() && this.isOwnedBy(player);
        // Uralt und unverletzt hat er nichts mehr vom Fressen: Dann gilt der Klick mit Fleisch in der Hand wie der mit leerer Hand
        // (aufsitzen, geduckt der Befehl) – bis 1.0 verschlang er es, statt seinen Herrn aufsitzen zu lassen
        boolean greedy = this.character() == DragonCharacter.GREEDY;
        boolean gold = greedy && owner && stack.is(net.minecraft.world.item.Items.GOLD_INGOT) && !(this.getBodyArmorItem().isDamaged() && this.getBodyArmorItem().isValidRepairItem(stack));
        boolean food = this.isFood(stack) || gold;
        boolean hungry = !this.isTame() || !this.getStage().isLast() || this.getHealth() < this.getMaxHealth();

        if (food && hungry) {
            if (!this.level().isClientSide()) {
                // ein Drache ohne Herrn (aus alten Welten) schließt sich dem an, der ihn füttert
                if (!this.isTame()) {
                    this.bondWith(player);
                }
                boolean dragonFood = stack.is(ModItems.DRAGON_FOOD.get());
                this.heal(this.getMaxHealth() * (dragonFood ? 0.25f : gold ? 0.12f : 0.08f));
                this.addGrowth((dragonFood ? 3000 : gold ? 1200 : 600) * (greedy ? 5 : 4) / 4);
                this.playSound(ModSounds.DRAGON_EAT.get(), 1.0f, this.getVoicePitch());
                ((ServerLevel) this.level()).sendParticles(net.minecraft.core.particles.ParticleTypes.HEART, this.getX(),
                        this.getY() + this.getBbHeight(), this.getZ(), 3, 0.3, 0.2, 0.3, 0.0);
                stack.consume(1, player);
            }
            return InteractionResult.SUCCESS;
        }

        // Wilde Schlüpflinge lassen sich (selten) mit Edelsteinen zähmen
        if (!this.isTame() && this.getStage().number() <= 2 && stack.is(ModItems.GEMSTONE.get())) {
            if (!this.level().isClientSide()) {
                stack.consume(1, player);
                if (this.random.nextInt(4) == 0) {
                    this.tame(player);
                    this.setMode(MODE_FOLLOW);
                    this.level().broadcastEntityEvent(this, (byte) 7);
                } else {
                    this.level().broadcastEntityEvent(this, (byte) 6);
                }
            }
            return InteractionResult.SUCCESS;
        }

        // wer mitfliegen darf, steigt hinter seinem Herrn auf
        if (!owner && !player.isSecondaryUseActive() && this.getControllingPassenger() instanceof Player pilot && pilot != player
                && this.canAddPassenger(player) && !DragonWar.isEnemy(this, player)) {
            if (!this.level().isClientSide()) {
                player.startRiding(this);
            }
            return InteractionResult.SUCCESS;
        }

        // Panzer und Sattel anlegen (nur ausgewachsene, gezähmte Drachen) oder den Panzer mit dem Werkstoff ausbessern
        if (owner && stack.has(DataComponents.EQUIPPABLE) && (stack.get(DataComponents.EQUIPPABLE).slot() == EquipmentSlot.BODY
                || stack.get(DataComponents.EQUIPPABLE).slot() == EquipmentSlot.SADDLE)) {
            EquipmentSlot slot = stack.get(DataComponents.EQUIPPABLE).slot();
            if (!this.isEquippableInSlot(stack, slot)) {
                if (!this.level().isClientSide()) {
                    boolean saddle = slot == EquipmentSlot.SADDLE;
                    player.sendOverlayMessage(Component.translatable(saddle && this.rideable() ? "message.kingdomsatwar.dragon_saddle_wrong"
                            : saddle ? "message.kingdomsatwar.dragon_saddle_too_young" : "message.kingdomsatwar.dragon_armor_too_young", this.getDisplayName()));
                }
                return InteractionResult.FAIL;
            }
            if (this.getItemBySlot(slot).isEmpty()) {
                if (!this.level().isClientSide()) {
                    this.setItemSlotAndDropWhenKilled(slot, stack.copyWithCount(1));
                    stack.consume(1, player);
                }
                return InteractionResult.SUCCESS;
            }
        }
        // färben: Farbstoff auf die Schuppen, ein Eimer Wasser wäscht alles wieder ab
        DyeColor color = stack.getItem() instanceof net.minecraft.world.item.DyeItem ? stack.get(DataComponents.DYE) : null;
        if (owner && color != null && color != this.dye()) {
            if (this.level() instanceof ServerLevel level) {
                int needed = this.dyeNeeded();
                if (stack.getCount() < needed && !player.hasInfiniteMaterials()) {
                    player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dragon_dye_more", this.getDisplayName(), needed));
                } else {
                    stack.consume(needed, player);
                    this.dye(color);
                    this.playSound(SoundEvents.DYE_USE, 1.0f, 0.8f);
                    level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(color.getTextureDiffuseColor() & 0xFFFFFF, 2.0f), this.getX(),
                            this.getY() + this.getBbHeight() * 0.6, this.getZ(), 40, this.getBbWidth() * 0.5, this.getBbHeight() * 0.35, this.getBbWidth() * 0.5, 0.0);
                }
            }
            return InteractionResult.SUCCESS;
        }
        if (owner && this.dye() != null && stack.is(net.minecraft.world.item.Items.WATER_BUCKET)) {
            if (this.level() instanceof ServerLevel level) {
                this.dye((DyeColor) null);
                player.setItemInHand(hand, net.minecraft.world.item.ItemUtils.createFilledResult(stack, player, new ItemStack(net.minecraft.world.item.Items.BUCKET)));
                this.playSound(SoundEvents.BUCKET_EMPTY, 1.0f, 1.0f);
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.SPLASH, this.getX(), this.getY() + this.getBbHeight() * 0.8, this.getZ(),
                        60, this.getBbWidth() * 0.5, this.getBbHeight() * 0.3, this.getBbWidth() * 0.5, 0.1);
            }
            return InteractionResult.SUCCESS;
        }
        // sein Wappen: ein Banner an den Mast hinter dem Sattel (wer schon eins hat, tauscht)
        if (owner && stack.getItem() instanceof net.minecraft.world.item.BannerItem && this.rideable()) {
            if (!this.level().isClientSide()) {
                if (this.isSaddled()) {
                    ItemStack old = this.fly(stack);
                    stack.consume(1, player);
                    if (!old.isEmpty()) {
                        player.getInventory().placeItemBackInInventory(old, net.minecraft.util.Prediction.SERVER_ONLY);
                    }
                } else {
                    player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dragon_banner_needs_saddle", this.getDisplayName()));
                }
            }
            return InteractionResult.SUCCESS;
        }
        if (owner && stack.is(ModItems.DRAGON_SADDLEBAGS.get()) && !this.hasBags()) {
            if (!this.level().isClientSide()) {
                if (this.attachBags()) {
                    stack.consume(1, player);
                } else {
                    player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dragon_bags_need_saddle", this.getDisplayName()));
                }
            }
            return InteractionResult.SUCCESS;
        }
        // die Schere löst zuerst das Banner, dann die Taschen, dann (wie bei jedem Tier) Panzer und Sattel
        if ((this.hasBags() || !this.banner().isEmpty()) && stack.is(net.minecraft.world.item.Items.SHEARS) && this.canShearEquipment(player)) {
            if (this.level() instanceof ServerLevel level) {
                if (this.banner().isEmpty()) {
                    this.dropBags(level);
                } else {
                    this.dropBanner(level);
                }
                stack.hurtAndBreak(1, player, hand.asEquipmentSlot());
                this.playSound(SoundEvents.SHEARS_SNIP, 1.0f, 1.0f);
            }
            return InteractionResult.SUCCESS;
        }
        ItemStack armor = this.getBodyArmorItem();
        if (owner && armor.isDamaged() && armor.isValidRepairItem(stack)) {
            if (!this.level().isClientSide()) {
                armor.setDamageValue(Math.max(0, armor.getDamageValue() - armor.getMaxDamage() / 4));
                stack.consume(1, player);
                this.playSound(SoundEvents.ANVIL_USE, 0.6f, 1.2f);
            }
            return InteractionResult.SUCCESS;
        }

        if (owner && stack.isEmpty() && this.breed == DragonBreed.PYGMY && !player.isSecondaryUseActive()) {
            if (!this.level().isClientSide() && Perch.climb(this, player)) {
                player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.pygmy_perch", this.getDisplayName()));
            }
            return InteractionResult.SUCCESS;
        }
        if (owner && stack.isEmpty() && !this.rideable() && !player.isSecondaryUseActive()) {
            // zum Reiten noch zu jung: ein Blick ins Drachenfenster
            if (!this.level().isClientSide()) {
                this.openCustomInventoryScreen(player);
            }
            return InteractionResult.SUCCESS;
        }
        if (owner && (stack.isEmpty() || food)) {
            if (player.isSecondaryUseActive()) {
                if (!this.level().isClientSide()) {
                    int mode = (this.getMode() + 1) % 3;
                    this.setMode(mode);
                    this.navigation.stop();
                    this.setTarget(null);
                    player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dragon_mode." + mode, this.getDisplayName()));
                }
                return InteractionResult.SUCCESS;
            }
            if (this.rideable() && !this.isVehicle()) {
                if (!this.level().isClientSide()) {
                    this.setMode(MODE_FOLLOW);
                    player.startRiding(this);
                    player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dragon_ride_hint",
                            Component.keybind("key.jump"), Component.keybind("key.kingdomsatwar.dragon_breath"),
                            Component.keybind("key.inventory"), Component.keybind("key.sneak")));
                }
                return InteractionResult.SUCCESS;
            }
        }
        return super.mobInteract(player, hand);
    }

    // =====================================================================================
    // Drachenpanzer (Körper-Platz)
    // =====================================================================================

    @Override
    public boolean canUseSlot(EquipmentSlot slot) {
        return slot == EquipmentSlot.BODY || slot == EquipmentSlot.SADDLE ? (this.isTame() || this.isMount()) && this.rideable() : super.canUseSlot(slot);
    }

    /** Nur der Besitzer kann den Panzer mit einer Schere abnehmen. */
    @Override
    protected boolean canShearEquipment(Player player) {
        return this.isOwnedBy(player) && !this.isVehicle();
    }

    /** Treffer nutzen den Panzer ab. */
    @Override
    protected void hurtArmor(DamageSource source, float damage) {
        this.doHurtEquipment(source, damage, EquipmentSlot.BODY);
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return stack.is(ModItems.DRAGON_FOOD.get()) || stack.is(ItemTags.MEAT) || stack.is(ItemTags.FISHES);
    }

    @Override
    public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        return null;
    }

    @Override
    public boolean canMate(net.minecraft.world.entity.animal.Animal other) {
        return false;
    }

    @Override
    public boolean canFallInLove() {
        return false;
    }

    // =====================================================================================
    // KI
    // =====================================================================================

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(0, new PerchGoal(this));
        this.goalSelector.addGoal(1, new SitWhenOrderedToGoal(this));
        this.goalSelector.addGoal(1, new WarFlightGoal(this));
        // seit 0.87 ein eigener Kampf am Boden und in der Luft (Biss und Odem) statt des Nahkampfs von Minecraft, der
        // für einen so großen, fliegenden Gegner keinen Weg fand
        this.goalSelector.addGoal(2, new FightGoal(this));
        // seit 1.1: Ein verletztes Junges weicht Ungeheuern aus (siehe tickCourage)
        this.goalSelector.addGoal(2, new AvoidEntityGoal<net.minecraft.world.entity.Mob>(this, net.minecraft.world.entity.Mob.class,
                e -> e instanceof net.minecraft.world.entity.monster.Enemy, 9.0f, 1.2, 1.4, e -> true) {
            @Override
            public boolean canUse() {
                return DragonEntity.this.shy && super.canUse();
            }
        });
        // seit 2.0: das Leben eines wilden Drachen zwischen den Kämpfen
        this.goalSelector.addGoal(3, new WildLifeGoal(this));
        this.goalSelector.addGoal(4, new FollowOwnerGoal(this));
        this.goalSelector.addGoal(6, new FlyAroundGoal(this) {
            @Override
            public boolean canUse() {
                return !DragonEntity.this.isFeral() && super.canUse();
            }
        });
        // im Kampf schlendert und gafft der Drache nicht herum
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.8) {
            @Override
            public boolean canUse() {
                return DragonEntity.this.getTarget() == null && !DragonEntity.this.isFeral() && super.canUse();
            }
        });
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 10.0f) {
            @Override
            public boolean canUse() {
                return DragonEntity.this.getTarget() == null && !DragonEntity.this.isAsleep() && super.canUse();
            }
        });
        this.goalSelector.addGoal(9, new RandomLookAroundGoal(this) {
            @Override
            public boolean canUse() {
                return DragonEntity.this.getTarget() == null && !DragonEntity.this.isAsleep() && super.canUse();
            }
        });
        // Drachen sind friedlich: Sie verteidigen ihren Herrn und sich selbst, greifen aber nie von sich aus Spieler an – nur die wilden
        // (seit 2.0) dulden niemanden an ihrem Hort (siehe WildDragon)
        this.targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
        this.targetSelector.addGoal(3, new HurtByTargetGoal(this).setAlertOthers());
        // Wache: Monster, die es auf den Herrn oder den Drachen abgesehen haben, stellt er, bevor sie zuschlagen
        this.targetSelector.addGoal(4, new GuardGoal(this));
    }

    /** Wache: nur Monster, die den Herrn oder den Drachen gerade angreifen (nie Spieler). */
    public static class GuardGoal extends net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<net.minecraft.world.entity.Mob> {
        GuardGoal(DragonEntity dragon) {
            super(dragon, net.minecraft.world.entity.Mob.class, 10, false, false, (target, level) -> dragon.threatens(target));
        }
    }

    /** Bedroht {@code target} den Herrn oder den Drachen (ein Monster, das sie gerade angreift)? */
    private boolean threatens(LivingEntity target) {
        if (!this.isTame() || this.getMode() != MODE_FOLLOW || this.isInSittingPose() || this.onWarOrder()
                || !(target instanceof net.minecraft.world.entity.monster.Enemy) || !(target instanceof net.minecraft.world.entity.Mob mob)) {
            return false;
        }
        LivingEntity owner = this.getOwner();
        LivingEntity aim = mob.getTarget();
        return aim != null && (aim == this || aim == owner) && (owner == null || target.distanceToSqr(owner) < 20.0 * 20.0);
    }

    /**
     * Abstand, den der Drache zu seinem Herrn hält (Mitte zu Mitte): Hals und Schwanz reichen weit über den Rumpf hinaus –
     * näher heran, und der Kopf stünde im Herrn oder der Schwanz fegte über ihn.
     */
    double keepDistance() {
        return this.breed == DragonBreed.PYGMY ? 1.2 : 2.0 + this.getBbWidth() + 3.4 * this.size();
    }

    /** Wie weit der Drache in einem Tick höchstens wendet (Grad): je größer, desto gemächlicher, in der Luft weiter ausholend. */
    float maxTurn(boolean flying) {
        float scale = this.size();
        return flying ? Mth.clamp(13.0f / scale, 8.0f, 30.0f) : Mth.clamp(24.0f / scale, 14.0f, 45.0f);
    }

    /**
     * Höhe des Bodens (oder Wassers) an einer Stelle. Die Höhenkarte kennt nur das oberste Dach: In Höhlen, Hallen und im Nether
     * flog der Drache im Kampf darum an die Decke und kam nicht mehr herab. Seit 1.1 zählt unter einem Dach der Boden darunter.
     */
    public double groundAt(double x, double z) {
        int top = this.level().getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
        if (top <= this.getY() + 1.0) {
            return top;
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(this.getY() + 0.5), Mth.floor(z));
        if (this.blocksFlight(pos)) {
            // auf seiner Höhe steht Fels: ein Hang, über den er hinweg muss – unter der Decke des Nethers nur bis zur nächsten Lücke
            for (int i = 0; i < 48 && this.level().dimensionType().hasCeiling(); i++) {
                if (!this.blocksFlight(pos.move(0, 1, 0))) {
                    return pos.getY();
                }
            }
            return top;
        }
        for (int i = 0; i < 48; i++) {
            if (this.blocksFlight(pos.move(0, -1, 0))) {
                return pos.getY() + 1.0;
            }
        }
        return pos.getY();
    }

    /** Zählt dieser Block für die Höhenkarte (fest oder flüssig)? */
    private boolean blocksFlight(BlockPos pos) {
        return Heightmap.Types.MOTION_BLOCKING.isOpaque().test(this.level().getBlockState(pos));
    }

    /** Begrenzt die Drehung seit {@code before} auf {@code max} Grad. */
    static void limitTurn(net.minecraft.world.entity.Mob mob, float before, float max) {
        float d = Mth.wrapDegrees(mob.getYRot() - before);
        if (Math.abs(d) > max) {
            mob.setYRot(before + Math.copySign(max, d));
        }
    }

    /** Laufen mit gemächlichem Wenden: Ein großer Drache reißt nicht in einem Tick herum, in engen Kurven bremst er. */
    static class DragonWalkControl extends MoveControl {
        private final DragonEntity dragon;

        DragonWalkControl(DragonEntity dragon) {
            super(dragon);
            this.dragon = dragon;
        }

        @Override
        public void tick() {
            float before = this.dragon.getYRot();
            boolean moving = this.operation == Operation.MOVE_TO;
            super.tick();
            if (moving && !this.dragon.ridden()) {
                float wanted = Mth.wrapDegrees(this.dragon.getYRot() - before);
                float max = this.dragon.maxTurn(false);
                if (Math.abs(wanted) > max) {
                    limitTurn(this.dragon, before, max);
                    if (Math.abs(wanted) > 60.0f) {
                        this.dragon.setSpeed(this.dragon.getSpeed() * 0.35f);
                    }
                }
            }
        }
    }

    /** Fliegen mit weiten Kurven; merkt sich, wann der Drache zuletzt ein Flugziel hatte (sonst landet er). */
    static class DragonFlyControl extends FlyingMoveControl<DragonEntity> {
        private final DragonEntity dragon;
        int lastMoveTick = -1000;

        DragonFlyControl(DragonEntity dragon) {
            super(dragon, 10, false);
            this.dragon = dragon;
        }

        @Override
        public void tick() {
            float before = this.dragon.getYRot();
            boolean moving = this.operation == Operation.MOVE_TO;
            double dist = Math.sqrt(this.dragon.distanceToSqr(this.wantedX, this.wantedY, this.wantedZ));
            super.tick();
            if (moving) {
                this.lastMoveTick = this.dragon.tickCount;
                if (!this.dragon.ridden()) {
                    limitTurn(this.dragon, before, this.dragon.maxTurn(true));
                    // nah am Ziel abbremsen (statt darüber hinwegzuschießen und in großem Bogen zurückzukommen)
                    float brake = (float) Mth.clamp(dist / 7.0, 0.18, 1.0);
                    if (brake < 1.0f) {
                        this.dragon.setSpeed(this.dragon.getSpeed() * brake);
                        this.dragon.setYya(this.dragon.yya * brake);
                    }
                }
            }
        }
    }

    /** Nie den eigenen Herrn, seine Tiere, seine Soldaten oder andere Verbündete angreifen (auch nicht nach einem Versehen). */
    @Override
    public boolean canAttack(LivingEntity target) {
        if (this.isTame() && DragonBreath.isAlly(this, target)) {
            return false;
        }
        return super.canAttack(target);
    }

    /** Einem Spieler gehören (Schlüpfen, Spawn-Ei, Füttern): folgt ihm ab sofort. */
    public void bondWith(Player player) {
        this.tame(player);
        this.setMode(MODE_FOLLOW);
        this.setTarget(null);
        this.navigation.stop();
        this.level().broadcastEntityEvent(this, (byte) 7);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData groupData) {
        if (reason == EntitySpawnReason.SPAWN_ITEM_USE || reason == EntitySpawnReason.COMMAND) {
            this.applyStage(DragonStage.HATCHLING, true);
        }
        // Aus dem Spawn-Ei: Der Schlüpfling gehört dem, der das Ei benutzt hat (dem nächsten Spieler daneben)
        if (reason == EntitySpawnReason.SPAWN_ITEM_USE || reason == EntitySpawnReason.DISPENSER) {
            Player player = level.getNearestPlayer(this.getX(), this.getY(), this.getZ(), 12.0, false);
            if (player != null && !player.isSpectator()) {
                this.bondWith(player);
            }
        }
        return super.finalizeSpawn(level, difficulty, reason, groupData);
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return false;
    }

    // =====================================================================================
    // Geräusche
    // =====================================================================================

    /** Seit 4.0.5 klingt jeder Drache nach seinem Element (der Schlüpfling zirpt noch, wie alle Kleinen). */
    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        if (this.isAsleep()) {
            return null;                                                               // (er schnarcht, siehe WildDragon)
        }
        return this.getStage().number() <= 2 ? ModSounds.DRAGON_BABY_AMBIENT.get() : ModSounds.dragon(this.dragonType).ambient();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.dragon(this.dragonType).hurt();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.dragon(this.dragonType).death();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        if (this.getStage().number() >= 3) {
            this.playSound(ModSounds.DRAGON_STEP.get(), 0.4f * this.size(), this.getVoicePitch());
        } else {
            super.playStepSound(pos, state);
        }
    }

    @Override
    public float getVoicePitch() {
        float own = switch (this.getStage()) {
            case HATCHLING -> 1.7f;
            case JUVENILE -> 1.4f;
            case ADOLESCENT -> 1.15f;
            case ADULT -> 0.95f;
            case ELDER -> 0.8f;
        };
        return Mth.clamp(own * this.breed.pitch() + (this.random.nextFloat() - 0.5f) * 0.1f, 0.5f, 2.0f);
    }

    @Override
    protected float getSoundVolume() {
        return this.breed == DragonBreed.PYGMY ? 0.4f : 0.6f + this.size() * 0.6f;
    }

    @Override
    public int getAmbientSoundInterval() {
        return this.isPerched() ? 1200 : 240;                                          // (dicht am Ohr piept er nur selten)
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        this.dropBags(level);
        this.dropBanner(level);
        int count = this.breed == DragonBreed.PYGMY ? 1 : this.getStage().number() * 2 + this.random.nextInt(3);
        this.spawnAtLocation(level, new ItemStack(ModItems.DRAGON_SCALES.get(this.dragonType).get(), count));
        this.wild.spoils(level);
    }

    // =====================================================================================
    // Ziele (Goals)
    // =====================================================================================

    /** Auf der Schulter: hält still und schaut, wohin sein Herr schaut – oder auf das, was sich anschleicht. */
    static class PerchGoal extends Goal {
        private final DragonEntity dragon;

        PerchGoal(DragonEntity dragon) {
            this.dragon = dragon;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return this.dragon.isPerched();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity stare = this.dragon.stare;
            LivingEntity owner = this.dragon.perchedOn();
            if (stare != null && stare.isAlive()) {
                this.dragon.getLookControl().setLookAt(stare, 40.0f, 40.0f);
            } else if (owner != null) {
                Vec3 at = this.dragon.getEyePosition().add(owner.getLookAngle().scale(8.0));
                this.dragon.getLookControl().setLookAt(at.x, at.y, at.z, 12.0f, 40.0f);
            }
        }
    }

    /** Folgt dem Besitzer – zu Fuß oder fliegend, wenn er weit weg oder hoch oben ist. */
    static class FollowOwnerGoal extends Goal {
        private final DragonEntity dragon;
        private @Nullable LivingEntity owner;
        private int recalc;

        FollowOwnerGoal(DragonEntity dragon) {
            this.dragon = dragon;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity owner = this.dragon.getOwner();
            if (owner == null || owner.isSpectator() || this.dragon.unableToMoveToOwner() || this.dragon.getMode() != MODE_FOLLOW) {
                return false;
            }
            if (!this.climbs(owner) && this.dragon.distanceToSqr(owner) < sq(this.dragon.keepDistance() + 2.5)) {
                return false;
            }
            this.owner = owner;
            return true;
        }

        /** Will er hinauf auf die Schulter, und ist dort Platz? */
        private boolean climbs(@Nullable LivingEntity owner) {
            return owner != null && this.dragon.wantsPerch() && Perch.carries(owner) && Perch.on(owner) == null;
        }

        /** Hin zur Schulter; nah genug, springt er hinauf. */
        private void climb(LivingEntity owner) {
            Vec3 at = owner.position().add(0.0, 1.4 * owner.getScale(), 0.0);
            double dist = this.dragon.position().distanceTo(at);
            if (dist < Perch.REACH) {
                Perch.climb(this.dragon, owner);
            } else if (dist > 40.0) {
                this.dragon.tryToTeleportToOwner();
            } else if (this.dragon.canFly()) {
                if (!this.dragon.isFlying()) {
                    this.dragon.takeOff();
                }
                this.dragon.getMoveControl().setWantedPosition(at.x, at.y + 0.3, at.z, 1.1);
            } else if (--this.recalc <= 0) {
                this.recalc = this.adjustedTickDelay(10);
                this.dragon.getNavigation().moveTo(owner, 1.2);
            }
        }

        @Override
        public boolean canContinueToUse() {
            return this.owner != null && !this.dragon.unableToMoveToOwner() && this.dragon.getMode() == MODE_FOLLOW
                    && (this.climbs(this.owner) || this.dragon.distanceToSqr(this.owner) > sq(this.dragon.keepDistance()));
        }

        @Override
        public void start() {
            this.recalc = 0;
        }

        @Override
        public void stop() {
            this.owner = null;
            this.dragon.getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (this.owner == null) {
                return;
            }
            this.dragon.getLookControl().setLookAt(this.owner, 10.0f, this.dragon.getMaxHeadXRot());
            if (this.climbs(this.owner)) {
                this.climb(this.owner);
                return;
            }
            double dist = this.dragon.distanceToSqr(this.owner);
            // (auf kurzen Beinen kommt ein Zwergdrache nicht mit: Er fliegt lieber)
            boolean farOrHigh = dist > (this.dragon.getBreed() == DragonBreed.PYGMY ? 16.0 : 14 * 14) || this.owner.getY() - this.dragon.getY() > 4;
            if (farOrHigh && this.dragon.canFly() && !this.dragon.isFlying()) {
                this.dragon.takeOff();
            }
            if (dist > 40 * 40) {
                this.dragon.tryToTeleportToOwner();
                return;
            }
            if (this.dragon.isFlying()) {
                // in der Luft jeden Tick nachsteuern (sonst ruckt der Flug); nah beim Herrn, der am Boden steht, landet er
                // neben ihm statt über ihm zu schweben
                double flat = this.owner.position().subtract(this.dragon.position()).horizontalDistance();
                boolean ownerGrounded = this.owner.onGround() || this.owner.getY() - this.dragon.groundAt(this.owner.getX(), this.owner.getZ()) < 0.6;
                double up = flat > 12.0 ? 3.0 : ownerGrounded && flat < 10.0 ? -0.5 : 1.5;
                // neben dem Herrn landen, nicht auf ihm: mit Abstand (der Hals reicht weit nach vorn)
                Vec3 away = flat > 1.0 ? this.dragon.position().subtract(this.owner.position()).multiply(1, 0, 1).normalize()
                        : Vec3.directionFromRotation(0.0f, this.dragon.getYRot() + 90.0f);
                Vec3 side = away.scale(this.dragon.keepDistance() + 1.0);
                Vec3 target = this.owner.position().add(side).add(0, up, 0);
                this.dragon.getMoveControl().setWantedPosition(target.x, target.y, target.z, flat > 12.0 ? 1.2 : 0.8);
            } else if (--this.recalc <= 0) {
                this.recalc = this.adjustedTickDelay(10);
                this.dragon.getNavigation().moveTo(this.owner, 1.1);
            }
        }
    }

    /** Ab und zu eine Runde durch die Luft fliegen (wilde oder umherstreifende Drachen). */
    static class FlyAroundGoal extends Goal {
        private final DragonEntity dragon;
        private @Nullable Vec3 target;
        private int ticks;

        FlyAroundGoal(DragonEntity dragon) {
            this.dragon = dragon;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (!this.dragon.canFly() || this.dragon.isInSittingPose() || this.dragon.isVehicle()
                    || this.dragon.getTarget() != null) {
                return false;
            }
            boolean free = !this.dragon.isTame() || this.dragon.getMode() == MODE_WANDER;
            return free && this.dragon.getRandom().nextInt(this.dragon.isFlying() ? 20 : 400) == 0;
        }

        @Override
        public void start() {
            this.ticks = 0;
            this.dragon.takeOff();
            this.pickTarget();
        }

        private void pickTarget() {
            var rnd = this.dragon.getRandom();
            double angle = rnd.nextDouble() * Math.PI * 2;
            double radius = 8 + rnd.nextDouble() * 16;
            double x = this.dragon.getX() + Math.cos(angle) * radius;
            double z = this.dragon.getZ() + Math.sin(angle) * radius;
            double y = this.dragon.groundAt(x, z) + 6 + rnd.nextDouble() * 10;
            this.target = new Vec3(x, y, z);
        }

        @Override
        public boolean canContinueToUse() {
            return this.dragon.isFlying() && this.ticks < 600 && !this.dragon.isInSittingPose() && this.dragon.getTarget() == null
                    && !this.dragon.isVehicle();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            this.ticks++;
            if (this.target == null || this.dragon.position().distanceToSqr(this.target) < 9) {
                if (this.ticks > 300) {
                    // Landen: Ziel auf den Boden legen
                    this.target = new Vec3(this.dragon.getX(), this.dragon.groundAt(this.dragon.getX(), this.dragon.getZ()), this.dragon.getZ());
                } else {
                    this.pickTarget();
                }
            }
            this.dragon.getMoveControl().setWantedPosition(this.target.x, this.target.y, this.target.z, 1.0);
        }
    }

    /**
     * Kriegsflug: Anflug in der Höhe (gut zwölf Blöcke über dem Ziel, seitlich versetzt), dann der Sturzflug mit Brüllen,
     * im Vorbeiflug der Odem auf das Ziel, danach wieder hinauf und herum für den nächsten Anflug. Ohne Ziel kreist der
     * Drache über dem Ort des Luftangriffs.
     */
    static class WarFlightGoal extends Goal {
        private static final int APPROACH = 0;
        private static final int DIVE = 1;
        private static final int CLIMB = 2;
        private final DragonEntity dragon;
        private int phase;
        private int phaseTicks;
        private double side = 1.0;
        private float orbit;
        private int roarCooldown;
        /** Wohin der Drache nach dem Sturzflug steigt (einmal festgelegt, nicht mitwandernd). */
        private @Nullable Vec3 climb;
        /** Wo der Sturzflug endet (hinter dem Ziel). */
        private @Nullable Vec3 diveEnd;

        WarFlightGoal(DragonEntity dragon) {
            this.dragon = dragon;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return this.dragon.onWarOrder() && DragonWar.canFight(this.dragon) && !this.dragon.isInSittingPose();
        }

        @Override
        public boolean canContinueToUse() {
            return this.canUse();
        }

        @Override
        public void start() {
            this.dragon.takeOff();
            this.phase = APPROACH;
            this.phaseTicks = 0;
            this.side = this.dragon.getRandom().nextBoolean() ? 1.0 : -1.0;
            this.orbit = this.dragon.getRandom().nextFloat() * Mth.TWO_PI;
        }

        @Override
        public void stop() {
            this.dragon.getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        private void phase(int phase) {
            this.phase = phase;
            this.phaseTicks = 0;
        }

        private void flyTo(double x, double y, double z, double speed) {
            this.dragon.getMoveControl().setWantedPosition(x, Math.max(y, this.dragon.groundAt(x, z) + 2.5), z, speed);
        }

        @Override
        public void tick() {
            DragonEntity d = this.dragon;
            if (d.helpless()) {
                return;
            }
            if (d.getTarget() instanceof DragonEntity foe && d.isFlying() && foe.isFlying() && d.tickCount % 5 == 0 && d.getRandom().nextInt(4) == 0 && DragonGrapple.begin(d, foe)) {
                return;
            }
            if (!d.isFlying()) {
                d.takeOff();
            }
            if (this.roarCooldown > 0) {
                this.roarCooldown--;
            }
            this.phaseTicks++;
            LivingEntity target = d.getTarget();
            if (target == null || !target.isAlive()) {
                // über dem Ort des Luftangriffs kreisen (oder auf der Stelle, bis das nächste Ziel feststeht)
                Vec3 c = d.strikePos() != null ? Vec3.atBottomCenterOf(d.strikePos()) : d.position();
                this.orbit += 0.045f;
                double r = 12.0 + d.size() * 2.0;
                double x = c.x + Mth.cos(this.orbit) * r;
                double z = c.z + Mth.sin(this.orbit) * r;
                this.flyTo(x, d.groundAt(c.x, c.z) + 15.0, z, 1.0);
                this.phase(APPROACH);
                return;
            }
            Vec3 t = target.position();
            Vec3 flat = new Vec3(d.getX() - t.x, 0.0, d.getZ() - t.z);
            double horizontal = Math.max(0.1, flat.length());
            Vec3 away = flat.scale(1.0 / horizontal);
            double height = d.getY() - t.y;
            double range = d.getStage().breathRange();
            switch (this.phase) {
                case APPROACH -> {
                    // seitlich versetzt hinauf, gut zehn Blöcke über dem Ziel und sechzehn davor
                    Vec3 offset = away.yRot((float) (this.side * 0.5));
                    Vec3 p = t.add(offset.scale(16.0)).add(0.0, 10.0 + d.size() * 2.0, 0.0);
                    this.flyTo(p.x, p.y, p.z, 1.2);
                    d.getLookControl().setLookAt(target, 10.0f, 30.0f);
                    boolean placed = height > 7.0 && horizontal > 9.0 && horizontal < 22.0;
                    if (placed || d.position().distanceToSqr(p) < 6.0 * 6.0 || this.phaseTicks > 140) {
                        this.phase(DIVE);
                        this.diveEnd = null;
                        if (this.roarCooldown <= 0) {
                            d.roar();
                            this.roarCooldown = 200;
                        }
                    }
                }
                case DIVE -> {
                    // im Sturzflug herab und knapp über das Ziel hinweg (der Endpunkt steht fest, sobald der Drache nah ist –
                    // sonst pendelte er über dem Ziel hin und her); während er speit, gleitet er langsamer
                    boolean close = d.distanceTo(target) < range + 3.0;
                    if (this.diveEnd == null || !close) {
                        this.diveEnd = t.add(away.scale(-9.0)).add(0.0, 3.0 + d.size(), 0.0);
                    }
                    Vec3 p = this.diveEnd;
                    this.flyTo(p.x, p.y, p.z, d.isBreathing() ? 0.8 : 1.5);
                    d.getLookControl().setLookAt(target, 30.0f, 60.0f);
                    Vec3 toTarget = target.getEyePosition().subtract(d.headPosition()).normalize();
                    Vec3 heading = Vec3.directionFromRotation(0.0f, d.getYRot());
                    if (!d.isBreathing() && d.distanceTo(target) < range + 6.0
                            && heading.dot(new Vec3(toTarget.x, 0.0, toTarget.z).normalize()) > 0.3) {
                        d.startBreath(toTarget);
                    }
                    boolean moving = d.getDeltaMovement().x * (t.x - d.getX()) + d.getDeltaMovement().z * (t.z - d.getZ()) < 0.0;
                    boolean passed = horizontal > 5.0 && moving && this.phaseTicks > 12 || d.position().distanceToSqr(p) < 3.0 * 3.0;
                    if (passed && !d.isBreathing() || this.phaseTicks > 100) {
                        this.phase(CLIMB);
                        this.side = -this.side;
                        Vec3 forward = Vec3.directionFromRotation(0.0f, d.getYRot());
                        this.climb = d.position().add(forward.scale(12.0)).add(0.0, 8.0, 0.0);
                        d.nextStrikeTarget();
                    }
                }
                default -> {
                    // ein Stück weiter und hinauf, dann wenden
                    Vec3 c = this.climb != null ? this.climb : d.position().add(0.0, 6.0, 0.0);
                    this.flyTo(c.x, c.y, c.z, 1.3);
                    if (d.position().distanceToSqr(c) < 4.0 * 4.0 || this.phaseTicks > 40) {
                        this.phase(APPROACH);
                    }
                }
            }
        }
    }

    /**
     * Kampf aus eigenem Antrieb (den Herrn verteidigen, ihm helfen, sich wehren): am Boden hingehen und beißen, dazu der
     * Odem. Ist das Ziel zu hoch (es fliegt, steht auf einer Säule), findet der Drache keinen Weg, steckt er fest – oder
     * fliegt er schon –, kämpft er aus der Luft: Er kreist um das Ziel und speit, stößt herab und beißt, steigt wieder auf.
     *
     * <p>Ein wilder Drache wechselt von selbst: eine Weile am Boden, dann hinauf und zwei, drei Sturzflüge, dann setzt er mit einem Schlag wieder auf. Ab und zu
     * greift er im Sturzflug zu, trägt sein Opfer hinauf und lässt es fallen.
     */
    static class FightGoal extends Goal {
        private static final int CIRCLE = 0;
        private static final int SWOOP = 1;
        private static final int CARRY = 2;
        private static final int LAND = 3;
        /** So hoch trägt er, wen er gepackt hat. */
        private static final double CARRIES = 14.0;
        private final DragonEntity dragon;
        private boolean air;
        private int phase;
        private int phaseTicks;
        private int recalc;
        private int biteCooldown;
        private int noPath;
        private int stuck;
        private float orbit;
        private Vec3 lastPos = Vec3.ZERO;
        /** Wie oft er seit dem Abheben herabgestoßen ist. */
        private int passes;
        /** Greift er diesmal zu, und wohin (steht das fest, kann man ihm noch ausweichen)? */
        private boolean grabs;
        private @Nullable Vec3 aim;
        /** Hat er schon Anlauf genommen und sich zu ihm umgedreht, und wie lange stößt er seitdem herab? */
        private boolean lined;
        private int dive;

        FightGoal(DragonEntity dragon) {
            this.dragon = dragon;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
        }

        private static boolean valid(@Nullable LivingEntity target) {
            return target != null && target.isAlive() && !(target instanceof Player p && (p.isCreative() || p.isSpectator()));
        }

        @Override
        public boolean canUse() {
            DragonEntity d = this.dragon;
            return valid(d.getTarget()) && !d.onWarOrder() && !d.ridden() && !d.isInSittingPose() && !d.isOrderedToSit() && !d.isStunned();
        }

        @Override
        public boolean canContinueToUse() {
            double most = this.dragon.isFeral() ? 72.0 : 48.0;
            return this.canUse() && this.dragon.distanceToSqr(this.dragon.getTarget()) < most * most;
        }

        @Override
        public void start() {
            this.air = this.dragon.isFlying() || this.dragon.getBreed() == DragonBreed.PYGMY && this.dragon.canFly();
            this.phase = CIRCLE;
            this.phaseTicks = 0;
            this.recalc = 0;
            this.noPath = 0;
            this.stuck = 0;
            this.passes = 0;
            this.grabs = false;
            this.lastPos = this.dragon.position();
            LivingEntity target = this.dragon.getTarget();
            this.orbit = target == null ? 0.0f
                    : (float) Mth.atan2(this.dragon.getZ() - target.getZ(), this.dragon.getX() - target.getX());
        }

        @Override
        public void stop() {
            this.dragon.getNavigation().stop();
            if (this.dragon.grips()) {
                this.dragon.wild().release();
            }
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            DragonEntity d = this.dragon;
            LivingEntity target = d.getTarget();
            if (target == null) {
                return;
            }
            if (this.biteCooldown > 0) {
                this.biteCooldown--;
            }
            if (d.helpless()) {
                return;
            }
            // (wer auf einem Drachen reitet, für den steht sein Drache ein)
            DragonEntity foe = target instanceof DragonEntity other ? other : target.getVehicle() instanceof DragonEntity mount && !mount.grips() ? mount : null;
            if (foe != null && foe != d && d.isFlying() && foe.isFlying() && d.tickCount % 5 == 0 && d.getRandom().nextInt(4) == 0 && DragonGrapple.begin(d, foe)) {
                return;
            }
            this.phaseTicks++;
            if (this.phase == CARRY) {
                this.carry(target);
                return;
            }
            d.getLookControl().setLookAt(target, 30.0f, 40.0f);
            double dist = d.distanceTo(target);
            boolean canFly = d.canFly();
            double lift = target.getY() - d.groundAt(target.getX(), target.getZ());
            boolean high = lift > 2.5 || target.getY() - d.getY() > 4.0;
            if (!this.air && canFly && (high || this.noPath >= 3 || this.stuck >= 40 || d.isWild() && d.level() instanceof ServerLevel sky && d.wild().rises(sky))) {
                // zu hoch, kein Weg oder festgefahren: hinauf und aus der Luft weiterkämpfen
                this.air = true;
                this.passes = 0;
                this.phase(CIRCLE);
                d.getNavigation().stop();
                d.takeOff();
            }
            if (this.air && !canFly) {
                this.air = false;
            }
            if (this.air) {
                if (!d.isFlying()) {
                    d.takeOff();
                }
                this.air(target);
            } else {
                this.ground(target, dist);
            }
            if (this.phase == SWOOP && this.grabs) {
                return;                                                                        // (jetzt gelten nur die Klauen: Ein Biss vorweg, und er drehte wieder ab)
            }
            this.breathe(target, dist);
            this.bite(target);
        }

        private void phase(int phase) {
            this.phase = phase;
            this.phaseTicks = 0;
        }

        /** Am Boden: hingehen (mit Weg), nah am Ziel stehen bleiben und sich ihm zuwenden. */
        private void ground(LivingEntity target, double dist) {
            DragonEntity d = this.dragon;
            // so weit heran, dass das Ziel vor dem Maul steht (nicht unter dem Hals)
            double reach = 5.4 * d.size() + target.getBbWidth() * 0.5 + 0.2;
            if (--this.recalc <= 0) {
                this.recalc = 5;
                if (dist > reach && !d.canBite(target)) {
                    boolean ok = d.getNavigation().moveTo(target, 1.2);
                    net.minecraft.world.level.pathfinder.Path path = d.getNavigation().getPath();
                    this.noPath = ok && path != null && path.canReach() ? 0 : this.noPath + 1;
                    this.stuck = d.position().distanceToSqr(this.lastPos) < 0.25 * 0.25 ? this.stuck + 5 : 0;
                } else {
                    d.getNavigation().stop();
                    this.noPath = 0;
                    this.stuck = 0;
                }
                this.lastPos = d.position();
            }
            double flat = target.position().subtract(d.position()).horizontalDistance();
            if (flat < 1.9 * d.size() && d.onGround()) {
                // das Ziel steht unter dem Hals: ein, zwei Schritte zurück, damit es wieder vor dem Maul ist
                d.getNavigation().stop();
                d.getMoveControl().strafe(-0.55f, 0.0f);
            }
            if (dist <= reach + 1.5 || d.getNavigation().isDone()) {
                // dem Ziel zuwenden (der Odem kommt aus dem Maul)
                Vec3 to = target.position().subtract(d.position());
                float yaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90.0f;
                float body = Mth.approachDegrees(d.getYRot(), yaw, d.maxTurn(false));
                d.setYRot(body);
                d.yBodyRot = body;
            }
        }

        /** In der Luft: um das Ziel kreisen (und speien), dann herabstoßen und beißen, wieder hinauf. */
        private void air(LivingEntity target) {
            DragonEntity d = this.dragon;
            Vec3 t = target.position();
            float scale = d.size();
            if (this.phase == LAND) {
                this.land(target);
            } else if (this.phase == CIRCLE) {
                this.orbit += 0.045f;
                boolean small = d.breed == DragonBreed.PYGMY;                           // (der Kleine bleibt dran und sticht immer wieder zu)
                double r = small ? 2.4 : 6.0 + 4.0 * scale;
                double h = small ? 1.9 : 3.5 + 2.5 * scale;
                // der Punkt auf dem Kreis ein Stück voraus: so fliegt er den Kreis entlang, statt einem Punkt nachzujagen
                double x = t.x + Mth.cos(this.orbit + 0.6f) * r;
                double z = t.z + Mth.sin(this.orbit + 0.6f) * r;
                this.flyTo(x, Math.max(t.y, d.groundAt(x, z)) + h, z, 1.1);
                boolean breathed = d.breathCooldown > 0 && !d.isBreathing();
                if (this.phaseTicks > 30 && breathed || this.phaseTicks > (small ? 22 : 70)) {
                    if (d.isWild() && this.passes >= (d.wild().furious() ? 3 : 2) && lands(target)) {
                        this.phase(LAND);
                        return;
                    }
                    this.phase(SWOOP);
                    this.grabs = d.wild().wantsGrip(target);
                    this.aim = null;
                    this.lined = false;
                    this.dive = 0;
                }
            } else if (this.grabs) {
                this.grab(target);
            } else {
                // herab: auf Kopfhöhe des Ziels
                this.flyTo(t.x, t.y + target.getBbHeight() * 0.4, t.z, 1.4);
                if (this.phaseTicks > 60) {
                    this.climb(target);
                }
            }
        }

        /**
         * Anlauf: Aus dem Kreis heraus flöge er an ihm vorbei. Also erst ein Stück hinaus, dann wendet er, brüllt (wer das hört, springt besser zur Seite) und kommt
         * in gerader Linie.
         */
        private boolean lineUp(LivingEntity target) {
            DragonEntity d = this.dragon;
            Vec3 flat = target.position().subtract(d.position()).multiply(1.0, 0.0, 1.0);
            double away = flat.length();
            Vec3 to = away < 0.5 ? Vec3.directionFromRotation(0.0f, d.getYRot()) : flat.scale(1.0 / away);
            double start = 12.0 + 5.0 * d.size();
            float off = Math.abs(Mth.wrapDegrees((float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90.0f - d.getYRot()));
            if (this.dive == 0 && away < start && this.phaseTicks < 60) {
                this.flyTo(target.getX() - to.x * (start + 8.0), target.getY() + 5.0 + 2.0 * d.size(), target.getZ() - to.z * (start + 8.0), 1.35);
                return false;
            }
            this.dive = 1;                                                                         // (weit genug weg: umdrehen)
            if (off > 16.0f && this.phaseTicks < 100) {
                d.getMoveControl().setWantedPosition(d.getX() + to.x * 4.0, d.getY(), d.getZ() + to.z * 4.0, 0.7);
                return false;
            }
            d.roar();
            return true;
        }

        /** Mit offenen Klauen herab: Schon aus gut zehn Blöcken steht fest, wohin – wer dann zur Seite rennt, entkommt. */
        private void grab(LivingEntity target) {
            DragonEntity d = this.dragon;
            if (!this.lined) {
                this.lined = this.lineUp(target);
                return;
            }
            this.dive++;
            double far = d.position().distanceTo(target.position());
            if (this.aim == null && far < 9.0 + 5.0 * d.size()) {
                Vec3 way = target.position().subtract(d.position()).multiply(1.0, 0.0, 1.0).normalize();
                this.aim = target.position().add(way.scale(2.0));
            }
            Vec3 to = this.aim != null ? this.aim : target.position();
            d.getMoveControl().setWantedPosition(to.x, to.y + 0.4, to.z, 1.3);
            // von den Klauen bis an den Leib des Opfers: Er streift über es hinweg und greift von oben zu
            double gap = Math.sqrt(target.getBoundingBox().distanceToSqr(d.position().add(0.0, 0.2, 0.0)));
            if (gap < 1.15 * d.size() + 0.3 && d.level() instanceof ServerLevel level && d.wild().grip(level, target, true)) {
                this.phase(d.grips() ? CARRY : CIRCLE);
                this.grabs = false;
                this.passes++;
                return;
            }
            if (this.dive > 55 || this.aim != null && d.position().distanceToSqr(this.aim) < 1.6 * 1.6) {
                this.grabs = false;
                this.climb(target);
            }
        }

        /** Hinauf mit dem Opfer; oben öffnet er die Klauen. */
        private void carry(LivingEntity target) {
            DragonEntity d = this.dragon;
            if (!d.grips()) {
                this.climb(target);
                return;
            }
            Vec3 ahead = Vec3.directionFromRotation(0.0f, d.getYRot());
            double ground = d.groundAt(d.getX(), d.getZ());
            d.getMoveControl().setWantedPosition(d.getX() + ahead.x * 7.0, d.getY() + 9.0, d.getZ() + ahead.z * 7.0, 1.3);
            if (this.phaseTicks > 14 && (d.getY() - ground > CARRIES || this.phaseTicks > 80)) {
                d.wild().release();
                d.roar();
                this.climb(target);
            }
        }

        /** Kann er bei diesem Ziel landen (es steht am Boden, unter freiem Himmel)? */
        private boolean lands(LivingEntity target) {
            return target.getY() - this.dragon.groundAt(target.getX(), target.getZ()) < 2.0 && target.level().canSeeSky(target.blockPosition().above(2));
        }

        /** Er setzt vor dem Ziel auf, dass die Erde bebt; dann geht es am Boden weiter. */
        private void land(LivingEntity target) {
            DragonEntity d = this.dragon;
            Vec3 back = d.position().subtract(target.position()).multiply(1.0, 0.0, 1.0);
            back = back.lengthSqr() < 0.01 ? new Vec3(1.0, 0.0, 0.0) : back.normalize();
            Vec3 to = target.position().add(back.scale(4.4 * d.size()));
            double ground = d.groundAt(to.x, to.z);
            d.getMoveControl().setWantedPosition(to.x, ground, to.z, 1.4);
            boolean down = d.onGround() || d.getY() - d.groundAt(d.getX(), d.getZ()) < 0.9;
            if (down && this.phaseTicks > 8 || this.phaseTicks > 90) {
                d.setFlying(false);
                this.air = false;
                this.passes = 0;
                this.recalc = 0;
                this.noPath = 0;
                this.stuck = 0;
                this.phase(CIRCLE);
                if (down && d.level() instanceof ServerLevel level) {
                    d.wild().slam(level, true);
                }
            }
        }

        private void climb(LivingEntity target) {
            this.passes++;
            this.phase(CIRCLE);
            this.orbit = (float) Mth.atan2(this.dragon.getZ() - target.getZ(), this.dragon.getX() - target.getX());
        }

        private void flyTo(double x, double y, double z, double speed) {
            double floor = this.dragon.groundAt(x, z) + 1.2;
            this.dragon.getMoveControl().setWantedPosition(x, Math.max(y, floor), z, speed);
        }

        /** Der Odem, wenn das Ziel in Reichweite und vor dem Maul ist. */
        private void breathe(LivingEntity target, double dist) {
            DragonEntity d = this.dragon;
            if (!d.canBreathe() || d.breathCooldown > 0 || d.isBreathing()) {
                return;
            }
            // das Maul ist weit vorn: Wer dicht vor seiner Brust steht, ist vor dem Odem sicher (nicht vor der Pranke)
            double near = d.isFlying() ? 2.5 : 5.9 * d.size() + 0.6;
            double reach = d.getStage().breathRange() + 4.0 * d.size();
            if (dist < near || dist > reach || !d.hasLineOfSight(target)) {
                return;
            }
            Vec3 to = target.getEyePosition().subtract(d.headPosition());
            Vec3 heading = Vec3.directionFromRotation(0.0f, d.yBodyRot);
            Vec3 flat = new Vec3(to.x, 0.0, to.z);
            // am Boden muss er sich zuwenden; im Flug dreht er den Hals weit zur Seite
            if (flat.lengthSqr() > 1.0e-4 && heading.dot(flat.normalize()) < (this.air ? 0.1 : 0.45)) {
                return;
            }
            if (d.getRandom().nextInt(5) == 0) {
                d.startBreath(to.normalize());
            }
        }

        /** Der Biss, wenn das Ziel in Reichweite ist. */
        private void bite(LivingEntity target) {
            DragonEntity d = this.dragon;
            if (this.biteCooldown > 0 || d.isBreathing() || !(d.level() instanceof ServerLevel level)) {
                return;
            }
            if (!d.getSensing().hasLineOfSight(target)) {
                return;
            }
            int busy = d.strike(level, target);
            if (busy > 0) {
                this.biteCooldown = busy;
                if (this.air && this.phase == SWOOP) {
                    this.climb(target);
                }
            }
        }
    }

    private static double sq(double v) {
        return v * v;
    }

    /** Alle Drachen in der Nähe (für Tests und Befehle). */
    public static List<DragonEntity> nearby(Level level, Vec3 center, double radius) {
        return level.getEntitiesOfClass(DragonEntity.class, new net.minecraft.world.phys.AABB(center, center).inflate(radius));
    }
}
